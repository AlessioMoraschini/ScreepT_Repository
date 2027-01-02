/**
 *
 * =========================================================================================
 *  Copyright (C) 2019-2026
 *
 *  AM-Design-Development - (Alessio Moraschini)
 * =========================================================================================
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file
 * except in compliance with the License. You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the
 * License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND,
 * either express or implied. See the License for the specific language governing permissions
 * and limitations under the License.
 */
package gui.texteditor.commons.logsearch;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;

import gui.texteditor.commons.utils.StoppableText;
import various.common.light.files.EncodingDetector;
import various.common.light.utility.log.SafeLogger;

/**
 * One search over the file, streamed from the disk: the file is cut in big pieces that several threads scan at once, and the
 * matches come back in file order. Plain-text queries are matched on the raw bytes (no decoding, no allocation per line);
 * regular expressions run on the decoded line. Memory is a few MB of buffers plus the match bitmap, whatever the file size.
 * Matching lines are added to {@link #results} while the search runs; {@link #cancel()} stops it.
 */
final class LogSearcher {

	private static final SafeLogger logger = new SafeLogger(LogSearcher.class);

	/** Parts of a piece scanned at once by the automaton */
	private static final int LANES = 4;

	/** Bytes of a line that are matched by a regular expression (the displayed text is cut a lot earlier anyway) */
	private static final int MAX_MATCHED_BYTES = 1 << 20;

	final LineSet results = new LineSet();
	final LogQuery query;

	private final File file;
	/** Null when the file can be read at once */
	private final LogFileIndex index;
	private volatile long length;
	private final AtomicBoolean cancelled = new AtomicBoolean();
	private volatile boolean finished;
	private volatile long bytesRead;
	private volatile int linesScanned;

	LogSearcher(File file, LogQuery query) {
		this(file, null, query);
	}

	/** Search in the log of an index, also while its data are still being prepared */
	LogSearcher(LogFileIndex index, LogQuery query) {
		this(index.data(), index, query);
	}

	private LogSearcher(File file, LogFileIndex index, LogQuery query) {
		this.file = file;
		this.index = index;
		this.length = index == null ? file.length() : index.length();
		this.query = query;
	}

	void start() {
		Thread thread = new Thread(this::run, "LogSearch-search");
		thread.setDaemon(true);
		thread.start();
	}

	void cancel() {
		cancelled.set(true);
	}

	boolean isFinished() {
		return finished;
	}

	boolean isCancelled() {
		return cancelled.get();
	}

	double progress() {
		return length == 0 ? 1d : Math.min(1d, bytesRead / (double) length);
	}

	int linesScanned() {
		return linesScanned;
	}

	/** Result of one piece: the matching lines, numbered from the first line of the piece */
	private static final class Part {
		int lines;
		int[] matches = new int[64];
		int count;

		void add(int line) {
			if (count == matches.length) {
				matches = Arrays.copyOf(matches, count * 2);
			}
			matches[count++] = line;
		}
	}

	private void run() {
		runFrom(0L);
	}

	/**
	 * The file grew (append only): the part from the start of line {@code fromLine} (at byte {@code fromOffset}) is scanned again,
	 * the matches found before it stay. Call it when the search is finished.
	 */
	void extend(int fromLine, long fromOffset) {
		results.truncate(fromLine);
		linesScanned = fromLine;
		bytesRead = fromOffset;
		length = file.length();
		finished = false;
		Thread thread = new Thread(() -> runFrom(fromOffset), "LogSearch-search");
		thread.setDaemon(true);
		thread.start();
	}

	private void runFrom(long startOffset) {
		final long began = System.nanoTime();
		boolean completed = false;
		if (index != null) {
			index.awaitData();
			length = file.length();
		}
		try {
			final byte[][] anchors = query.anchors();
			ChunkScan.run(file, startOffset, () -> {
				final Scanner scanner = new Scanner(anchors);
				return (data, len, offset, unterminated) -> scanner.scan(data, len, unterminated);
			}, (partial, end) -> {
				Part part = (Part) partial;
				int base = linesScanned;
				results.addAll(base, part.matches, part.count);
				linesScanned = base + part.lines;
				bytesRead = end;
			}, cancelled);
			completed = true;
		} catch (IOException e) {
			// what was found so far stays valid
		} finally {
			if (!cancelled.get()) {
				bytesRead = length;
			}
			finished = true;
			// only whole searches that ran to the end tell something about the speed (not stopped ones, nor the growth of a followed file)
			if (completed && startOffset == 0 && !cancelled.get()) {
				try {
					SearchStats.record(new SearchStats.Sample(System.currentTimeMillis(), System.nanoTime() - began, length, linesScanned, results.size(),
							method(), ChunkScan.defaultWorkers(), query.kind));
				} catch (Throwable e) {
					// statistics must never disturb the search
				}
			}
		}
	}

	/** How the lines are matched, for the statistics */
	private int method() {
		if (query.bytesCapable()) {
			return SearchStats.MODE_BYTES;
		}
		if (query.program != null) {
			return SearchStats.MODE_AUTOMATON;
		}
		return query.hasPrefilter() ? SearchStats.MODE_PREFILTER : SearchStats.MODE_DECODE;
	}

	/**
	 * The matching of one worker thread. With a literal that every matching line must contain, the literal is searched on the
	 * whole piece 8 bytes at a time and only the lines that hold it are looked at (lines are counted 8 bytes at a time in the gaps);
	 * a regular expression without such a literal runs as an automaton over the piece, one table read per byte. Anything else
	 * (only excluded words, expressions the automaton does not handle, non-ASCII lines) is matched line by line as before: the
	 * matching lines are the same whatever the path.
	 */
	private final class Scanner {
		/** Literals of which a matching line has at least one, with where each was found last (-1: to look for) */
		private final SwarBytes.Finder[] finders;
		private final int[] nextHit;
		private final LineDfa.Dfa dfa;
		private final boolean bytes = query.bytesCapable();
		private final boolean prefiltered = query.hasPrefilter();
		private final LogQuery.Tester tester;
		private final AsciiChars ascii = new AsciiChars();
		/** The anchor found in a line is the whole verdict: the line is not tested again */
		private final boolean anchorDecides = query.anchorDecides();

		Scanner(byte[][] anchors) {
			finders = anchors == null ? null : new SwarBytes.Finder[anchors.length];
			nextHit = anchors == null ? null : new int[anchors.length];
			for (int i = 0; finders != null && i < finders.length; i++) {
				finders[i] = new SwarBytes.Finder(anchors[i], query.matchCase);
			}
			dfa = query.program == null ? null : new LineDfa.Dfa(query.program);
			tester = bytes ? null : query.tester();
		}

		Part scan(byte[] data, int len, boolean unterminated) {
			if (finders != null) {
				for (int i = 0; i < finders.length; i++) {
					finders[i].sample(data, len);
					nextHit[i] = -1;
				}
				return scanAnchored(data, len, unterminated);
			}
			if (dfa != null && !dfa.gaveUp) {
				return scanAutomaton(data, len, unterminated);
			}
			return scanLines(data, 0, len, unterminated, new Part(), 0);
		}

		/** Verdict on one line, {@code [from, to)} without its line end */
		private boolean lineMatches(byte[] data, int from, int to) {
			if (bytes) {
				return query.testBytes(data, from, to);
			}
			if (prefiltered && !query.passesPrefilter(data, from, to)) {
				return false;
			}
			int size = Math.min(to - from, MAX_MATCHED_BYTES);
			if (dfa != null && !dfa.gaveUp) {
				int verdict = dfa.matchLine(data, from, from + size);
				if (verdict >= 0) {
					return verdict == 1;
				}
			}
			try {
				if (SwarBytes.isAscii(data, from, from + size)) { // pure ASCII: no decoding, no allocation
					return tester.test(ascii.wrap(data, from, size));
				}
				return tester.test(new StoppableText(EncodingDetector.decode(data, from, size), cancelled::get));
			} catch (StackOverflowError e) { // only this line is lost, not the search
				logger.warn("A line of " + size + " bytes is too long for this expression");
				return false;
			}
		}

		/** First position {@code >= cur} where one of the literals starts, or -1 */
		private int nextAnchor(byte[] data, int cur, int len) {
			if (finders.length == 1) {
				return finders[0].indexOf(data, cur, len);
			}
			int best = -1;
			for (int i = 0; i < finders.length; i++) {
				int at = nextHit[i];
				if (at != Integer.MAX_VALUE && at < cur) { // not looked for yet, or found before the current position
					at = finders[i].indexOf(data, cur, len);
					nextHit[i] = at < 0 ? Integer.MAX_VALUE : at;
					at = nextHit[i];
				}
				if (at != Integer.MAX_VALUE && (best < 0 || at < best)) {
					best = at;
				}
			}
			return best;
		}

		private Part scanAnchored(byte[] data, int len, boolean unterminated) {
			Part part = new Part();
			int line = 0;
			int counted = 0; // line feeds before this position are counted in 'line'
			int cur = 0;
			while (cur < len) {
				int hit = nextAnchor(data, cur, len);
				if (hit < 0) {
					break;
				}
				int start = SwarBytes.lineStart(data, cur, hit);
				line += SwarBytes.countNewlines(data, counted, start);
				int nl = SwarBytes.indexOfNewline(data, hit, len);
				int end = nl < 0 ? len : nl;
				int contentEnd = end > start && data[end - 1] == '\r' ? end - 1 : end;
				if (anchorDecides || lineMatches(data, start, contentEnd)) {
					part.add(line);
				}
				line++;
				cur = end + 1;
				counted = cur;
			}
			return finish(part, data, counted, len, unterminated, line);
		}

		/**
		 * The automaton runs on {@link #LANES} parts of the piece at once (cut at line starts): every byte costs a table read that
		 * depends on the one before, so independent lanes let the CPU overlap them. Matches are noted as line starts, numbered at the end.
		 */
		private Part scanAutomaton(byte[] data, int len, boolean unterminated) {
			final int[] pos = new int[LANES];
			final int[] lim = new int[LANES];
			final int[] st = new int[LANES];
			final Part[] found = new Part[LANES];
			int from = 0;
			for (int j = 0; j < LANES; j++) {
				int to = len;
				if (j < LANES - 1) {
					int target = Math.max(from, (int) ((long) len * (j + 1) / LANES));
					int nl = target >= len ? -1 : SwarBytes.indexOfNewline(data, target, len);
					to = nl < 0 ? len : nl + 1;
				}
				pos[j] = from;
				lim[j] = to;
				st[j] = dfa.start;
				found[j] = new Part();
				from = to;
			}
			while (!dfa.gaveUp) {
				final int[] t = dfa.table;
				int s0 = st[0];
				int s1 = st[1];
				int s2 = st[2];
				int s3 = st[3];
				final int i0 = pos[0];
				final int i1 = pos[1];
				final int i2 = pos[2];
				final int i3 = pos[3];
				final int n = Math.min(Math.min(lim[0] - i0, lim[1] - i1), Math.min(lim[2] - i2, lim[3] - i3));
				if (n <= 0) {
					break;
				}
				int k = 0;
				for (; k < n; k++) {
					int c0 = t[(s0 << 8) | (data[i0 + k] & 0xFF)];
					int c1 = t[(s1 << 8) | (data[i1 + k] & 0xFF)];
					int c2 = t[(s2 << 8) | (data[i2 + k] & 0xFF)];
					int c3 = t[(s3 << 8) | (data[i3 + k] & 0xFF)];
					if ((c0 | c1 | c2 | c3) < 0) { // a lane needs attention: a match, a non-ASCII byte or a state to build
						break;
					}
					s0 = c0;
					s1 = c1;
					s2 = c2;
					s3 = c3;
				}
				st[0] = s0;
				st[1] = s1;
				st[2] = s2;
				st[3] = s3;
				pos[0] = i0 + k;
				pos[1] = i1 + k;
				pos[2] = i2 + k;
				pos[3] = i3 + k;
				if (k < n) {
					for (int j = 0; j < LANES && !dfa.gaveUp; j++) {
						stepLane(data, j, pos, lim, st, found[j]);
					}
				}
			}
			for (int j = 0; j < LANES; j++) { // the lanes that are not done go on alone
				while (pos[j] < lim[j] && !dfa.gaveUp) {
					stepLane(data, j, pos, lim, st, found[j]);
				}
				if (pos[j] < lim[j]) { // too many states: line by line with java.util.regex
					int line = SwarBytes.lineStart(data, 0, pos[j]);
					while (line < lim[j]) {
						int nl = SwarBytes.indexOfNewline(data, line, lim[j]);
						int end = nl < 0 ? lim[j] : nl;
						if (lineMatches(data, line, end > line && data[end - 1] == '\r' ? end - 1 : end)) {
							found[j].add(line);
						}
						line = end + 1;
					}
					pos[j] = lim[j];
				}
			}
			// line starts to line numbers, counting the line feeds in between
			Part part = new Part();
			int line = 0;
			int counted = 0;
			for (Part lane : found) {
				for (int h = 0; h < lane.count; h++) {
					line += SwarBytes.countNewlines(data, counted, lane.matches[h]);
					counted = lane.matches[h];
					part.add(line);
				}
			}
			part.lines = line + SwarBytes.countNewlines(data, counted, len) + (unterminated ? 1 : 0);
			return part;
		}

		/** One byte of a lane, or a whole line when something happens on it; matching lines are noted by their start */
		private void stepLane(byte[] data, int j, int[] pos, int[] lim, int[] st, Part found) {
			int i = pos[j];
			if (i >= lim[j]) {
				return;
			}
			int s = st[j];
			int b = data[i] & 0xFF;
			int code = dfa.table[(s << 8) | b];
			if (code == LineDfa.UNKNOWN) {
				code = dfa.step(s, b);
				if (dfa.gaveUp) {
					return;
				}
			}
			if (code >= 0) {
				st[j] = code;
				pos[j] = i + 1;
				return;
			}
			int start = SwarBytes.lineStart(data, 0, i);
			int nl = SwarBytes.indexOfNewline(data, i, lim[j]);
			int end = nl < 0 ? lim[j] : nl;
			int contentEnd = end > start && data[end - 1] == '\r' ? end - 1 : end;
			boolean hit;
			if (code == LineDfa.NON_ASCII) {
				hit = lineMatches(data, start, contentEnd);
			} else if (i >= contentEnd) { // the match needs the '\r' of the line end, which is not part of the line
				st[j] = LineDfa.Dfa.target(code);
				pos[j] = i + 1;
				return;
			} else {
				hit = i - start < MAX_MATCHED_BYTES; // the expression only sees the start of a giant line
			}
			if (hit) {
				found.add(start);
			}
			pos[j] = end + 1;
			st[j] = dfa.start;
		}

		/** Line by line from {@code from} (a line start); {@code line} = lines before it */
		private Part scanLines(byte[] data, int from, int len, boolean unterminated, Part part, int line) {
			int start = from;
			while (start < len) {
				int nl = SwarBytes.indexOfNewline(data, start, len);
				int end = nl < 0 ? len : nl;
				int contentEnd = end > start && data[end - 1] == '\r' ? end - 1 : end;
				if (lineMatches(data, start, contentEnd)) {
					part.add(line);
				}
				line++;
				start = end + 1;
			}
			part.lines = line;
			return part;
		}

		/** The lines after the last one looked at are only counted */
		private Part finish(Part part, byte[] data, int counted, int len, boolean unterminated, int line) {
			if (counted < len) {
				line += SwarBytes.countNewlines(data, counted, len) + (unterminated ? 1 : 0);
			}
			part.lines = line;
			return part;
		}
	}

	/** The bytes of an ASCII line seen as characters, reused from one line to the next. Stops like {@link StoppableText} */
	private final class AsciiChars implements CharSequence {
		private byte[] data;
		private int from;
		private int size;

		AsciiChars wrap(byte[] data, int from, int size) {
			this.data = data;
			this.from = from;
			this.size = size;
			return this;
		}

		@Override
		public int length() {
			return size;
		}

		@Override
		public char charAt(int index) {
			if ((index & 15) == 0 && cancelled.get()) { // no counter: this is read for every character of the file
				throw new StoppableText.Stopped();
			}
			return (char) data[from + index];
		}

		@Override
		public CharSequence subSequence(int start, int end) {
			return new String(data, from + start, end - start, StandardCharsets.ISO_8859_1);
		}

		@Override
		public String toString() {
			return new String(data, from, size, StandardCharsets.ISO_8859_1);
		}
	}
}
