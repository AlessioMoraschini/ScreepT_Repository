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
package gui.texteditor.commons.findresults;

import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.AbstractListModel;

/**
 * The results as a tree of two levels (file, match) flattened for a list: nothing is created for a match until its row is
 * painted. A row is a file header or a match of an open file; the element of the list is the row number itself.
 */
public final class FindResultsModel extends AbstractListModel<Integer> {

	private static final long serialVersionUID = 1L;

	/** A line longer than this is cut around the match */
	static final int LONG_LINE = 300;
	static final int AROUND = 150;

	/** The matches of one document, over a snapshot of its text */
	public static final class Group {
		private static final int STRIDE = 5;

		public final Object key;
		public final String title;
		private final String text;
		/** For every match: start, end, line, start of the line, end of the line (positions in {@link #text}) */
		private final int[] data;
		/** Read back from a file: where every match was in the document, and the matched texts not kept in {@link #text} */
		private final int[] origin;
		private final String[] extra;
		private boolean collapsed;

		/** @param matches couples start, end in ascending order, as {@link TextFinder#find} gives them */
		public Group(Object key, String title, String text, int[] matches) {
			this.key = key;
			this.title = title;
			this.text = text;
			origin = null;
			extra = null;
			data = new int[matches.length / 2 * STRIDE];
			int line = 0;
			int lineStart = 0;
			int lineEnd = lineEnd(text, 0);
			for (int i = 0, at = 0; i < matches.length; i += 2) {
				int start = matches[i];
				while (start > lineEnd) {
					line++;
					lineStart = lineEnd + 1;
					lineEnd = lineEnd(text, lineStart); // once for each line, however many matches it has
				}
				data[at++] = start;
				data[at++] = matches[i + 1];
				data[at++] = line;
				data[at++] = lineStart;
				data[at++] = lineEnd;
			}
		}

		private Group(Object key, String title, String text, int[] data, int[] origin, String[] extra) {
			this.key = key;
			this.title = title;
			this.text = text;
			this.data = data;
			this.origin = origin;
			this.extra = extra;
		}

		private static int lineEnd(String text, int from) {
			int end = text.indexOf('\n', from);
			return end < 0 ? text.length() : end;
		}

		public int count() {
			return data.length / STRIDE;
		}

		public int start(int match) {
			return origin != null ? origin[match] : data[match * STRIDE];
		}

		public int end(int match) {
			return start(match) + data[match * STRIDE + 1] - data[match * STRIDE];
		}

		/** Line of the match, the first is 0 */
		public int line(int match) {
			return data[match * STRIDE + 2];
		}

		/** The text that matched, as it was when the search ran (of a very long one read back from a file, its first part) */
		public String matched(int match) {
			return extra != null && extra[match] != null ? extra[match] : text.substring(data[match * STRIDE], data[match * STRIDE + 1]);
		}

		public boolean isCollapsed() {
			return collapsed;
		}

		/** The row of a match: the whole line, or 150 characters on each side of the match when the line is longer than 300 */
		Snippet snippet(int match) {
			int lineStart = data[match * STRIDE + 3];
			int lineEnd = data[match * STRIDE + 4];
			int start = data[match * STRIDE];
			int matchEnd = Math.max(start, Math.min(data[match * STRIDE + 1], lineEnd));
			int from = lineStart;
			int to = lineEnd;
			if (lineEnd - lineStart > LONG_LINE) {
				from = Math.max(lineStart, start - AROUND);
				to = Math.min(lineEnd, Math.min(matchEnd, start + LONG_LINE) + AROUND);
				if (from > lineStart && Character.isLowSurrogate(text.charAt(from))) {
					from++;
				}
				if (to < lineEnd && Character.isLowSurrogate(text.charAt(to))) {
					to++;
				}
			}
			String before = from > lineStart ? "\u2026" : "";
			String shown = before + text.substring(from, to).replace('\t', ' ').replace('\r', ' ') + (to < lineEnd ? "\u2026" : "");
			int markFrom = before.length() + Math.max(0, start - from);
			int markTo = before.length() + Math.max(0, Math.min(matchEnd, to) - from);
			return new Snippet(shown, Math.min(markFrom, shown.length()), Math.max(Math.min(markFrom, shown.length()), Math.min(markTo, shown.length())));
		}

		/**
		 * Writes what is needed to show the results again: only the shown part of the lines with a match, not the whole
		 * document
		 */
		void write(DataOutput out) throws IOException {
			out.writeUTF(title.length() > 4000 ? title.substring(0, 4000) : title);
			int count = count();
			writeNumber(out, count);
			StringBuilder packed = new StringBuilder();
			int[] stored = new int[count * STRIDE];
			boolean[] inside = new boolean[count];
			for (int first = 0, next; first < count; first = next) {
				// the matches of one line whose shown parts touch share one piece of text
				int lineStart = data[first * STRIDE + 3];
				int lineEnd = data[first * STRIDE + 4];
				int from = shownFrom(first);
				int to = shownTo(first);
				for (next = first + 1; next < count && data[next * STRIDE + 2] == data[first * STRIDE + 2] && shownFrom(next) <= to; next++) {
					to = Math.max(to, shownTo(next));
				}
				int base = packed.length();
				packed.append(from > lineStart ? "\u2026" : "");
				int textAt = packed.length();
				packed.append(text, from, to).append(to < lineEnd ? "\u2026" : "");
				for (int m = first; m < next; m++) {
					int at = textAt + data[m * STRIDE] - from;
					stored[m * STRIDE] = at;
					stored[m * STRIDE + 1] = at + data[m * STRIDE + 1] - data[m * STRIDE];
					stored[m * STRIDE + 2] = data[m * STRIDE + 2];
					stored[m * STRIDE + 3] = base;
					stored[m * STRIDE + 4] = packed.length();
					inside[m] = data[m * STRIDE + 1] <= to;
				}
			}
			writeText(out, packed);
			int lastStart = 0;
			int lastAt = 0;
			int lastLine = 0;
			for (int m = 0; m < count; m++) {
				int at = stored[m * STRIDE];
				writeNumber(out, start(m) - lastStart);
				writeNumber(out, stored[m * STRIDE + 1] - at);
				writeNumber(out, stored[m * STRIDE + 2] - lastLine);
				writeNumber(out, at - lastAt);
				writeNumber(out, at - stored[m * STRIDE + 3]);
				writeNumber(out, stored[m * STRIDE + 4] - stored[m * STRIDE + 3]);
				out.writeBoolean(inside[m]);
				if (!inside[m]) { // runs over more lines or is very long: kept apart, up to a limit
					String matched = matched(m);
					writeText(out, matched.substring(0, Math.min(matched.length(), MAX_KEPT_MATCH)));
				}
				lastStart = start(m);
				lastAt = at;
				lastLine = stored[m * STRIDE + 2];
			}
		}

		/** Reads what {@link #write} wrote: the matches, their lines and where they were are the same */
		static Group read(DataInput in, Object key) throws IOException {
			String title = in.readUTF();
			int count = readNumber(in);
			String text = readText(in);
			int[] data = new int[count * STRIDE];
			int[] origin = new int[count];
			String[] extra = new String[count];
			int start = 0;
			int at = 0;
			int line = 0;
			for (int m = 0; m < count; m++) {
				start += readNumber(in);
				int length = readNumber(in);
				line += readNumber(in);
				at += readNumber(in);
				int lineStart = at - readNumber(in);
				origin[m] = start;
				data[m * STRIDE] = at;
				data[m * STRIDE + 1] = at + length;
				data[m * STRIDE + 2] = line;
				data[m * STRIDE + 3] = lineStart;
				data[m * STRIDE + 4] = lineStart + readNumber(in);
				if (!in.readBoolean()) {
					extra[m] = readText(in);
				}
			}
			return new Group(key, title, text, data, origin, extra);
		}

		/** First character of the line that {@link #snippet} shows for a match */
		private int shownFrom(int match) {
			int lineStart = data[match * STRIDE + 3];
			if (data[match * STRIDE + 4] - lineStart <= LONG_LINE) {
				return lineStart;
			}
			int from = Math.max(lineStart, data[match * STRIDE] - AROUND);
			return from > lineStart && Character.isLowSurrogate(text.charAt(from)) ? from + 1 : from;
		}

		/** After the last character of the line that {@link #snippet} shows for a match */
		private int shownTo(int match) {
			int lineEnd = data[match * STRIDE + 4];
			if (lineEnd - data[match * STRIDE + 3] <= LONG_LINE) {
				return lineEnd;
			}
			int start = data[match * STRIDE];
			int matchEnd = Math.max(start, Math.min(data[match * STRIDE + 1], lineEnd));
			int to = Math.min(lineEnd, Math.min(matchEnd, start + LONG_LINE) + AROUND);
			return to < lineEnd && Character.isLowSurrogate(text.charAt(to)) ? to + 1 : to;
		}

		/** Longest row of the group, in characters: the list is as wide as that, without measuring every row */
		int widestRow() {
			int widest = 0;
			for (int i = 0; i < data.length; i += STRIDE) {
				widest = Math.max(widest, Math.min(data[i + 4] - data[i + 3], 2 * AROUND + LONG_LINE + 2));
			}
			return widest;
		}
	}

	/** Kept of a matched text that is not all in the shown line: enough to see that the document did not change */
	private static final int MAX_KEPT_MATCH = 1000;

	/** Small numbers take one byte */
	private static void writeNumber(DataOutput out, int value) throws IOException {
		while ((value & ~0x7F) != 0) {
			out.writeByte(value & 0x7F | 0x80);
			value >>>= 7;
		}
		out.writeByte(value);
	}

	private static int readNumber(DataInput in) throws IOException {
		int value = 0;
		for (int shift = 0;; shift += 7) {
			int read = in.readUnsignedByte();
			value |= (read & 0x7F) << shift;
			if (read < 0x80) {
				return value;
			}
		}
	}

	/** Char by char: any length, and half of a surrogate pair stays what it is */
	private static void writeText(DataOutput out, CharSequence text) throws IOException {
		writeNumber(out, text.length());
		for (int i = 0; i < text.length(); i++) {
			out.writeChar(text.charAt(i));
		}
	}

	private static String readText(DataInput in) throws IOException {
		char[] text = new char[readNumber(in)];
		for (int i = 0; i < text.length; i++) {
			text[i] = in.readChar();
		}
		return new String(text);
	}

	static final class Snippet {
		final String text;
		final int from;
		final int to;

		Snippet(String text, int from, int to) {
			this.text = text;
			this.from = from;
			this.to = to;
		}
	}

	private final List<Group> groups = new ArrayList<Group>();
	/** Row of the header of every group */
	private int[] headers = new int[16];
	private int size;

	@Override
	public int getSize() {
		return size;
	}

	@Override
	public Integer getElementAt(int row) {
		return row;
	}

	public List<Group> groups() {
		return groups;
	}

	void add(Group group) {
		if (groups.size() == headers.length) {
			headers = Arrays.copyOf(headers, headers.length * 2);
		}
		int first = size;
		headers[groups.size()] = first;
		groups.add(group);
		size += rows(group);
		fireIntervalAdded(this, first, size - 1);
	}

	void clear() {
		int old = size;
		groups.clear();
		size = 0;
		if (old > 0) {
			fireIntervalRemoved(this, 0, old - 1);
		}
	}

	private static int rows(Group group) {
		return 1 + (group.collapsed ? 0 : group.count());
	}

	/** Index of the group a row belongs to */
	int groupOf(int row) {
		int at = Arrays.binarySearch(headers, 0, groups.size(), row);
		return at >= 0 ? at : -at - 2;
	}

	/** Match of a row inside its group, -1 for the header of the file */
	int matchOf(int row) {
		return row - headers[groupOf(row)] - 1;
	}

	int headerRow(int group) {
		return headers[group];
	}

	void setCollapsed(int index, boolean collapsed) {
		Group group = groups.get(index);
		if (group.collapsed == collapsed) {
			return;
		}
		group.collapsed = collapsed;
		reindex();
		int first = headers[index] + 1;
		if (collapsed) {
			fireIntervalRemoved(this, first, first + group.count() - 1);
		} else {
			fireIntervalAdded(this, first, first + group.count() - 1);
		}
		fireContentsChanged(this, headers[index], headers[index]);
	}

	void setAllCollapsed(boolean collapsed) {
		int old = size;
		for (Group group : groups) {
			group.collapsed = collapsed;
		}
		reindex();
		if (old > size) {
			fireIntervalRemoved(this, size, old - 1);
		} else if (size > old) {
			fireIntervalAdded(this, old, size - 1);
		}
		if (size > 0) {
			fireContentsChanged(this, 0, size - 1);
		}
	}

	private void reindex() {
		size = 0;
		for (int i = 0; i < groups.size(); i++) {
			headers[i] = size;
			size += rows(groups.get(i));
		}
	}
}
