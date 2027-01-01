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
 *	 http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the
 * License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND,
 * either express or implied. See the License for the specific language governing permissions
 * and limitations under the License.
 */
package gui.texteditor.commons.logsearch;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.io.UnsupportedEncodingException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.PatternSyntaxException;

import various.common.light.cli.CliTool;

/**
 * {@code scpt log}: the engine of LogSearch (Ctrl+Alt+L) from the command line. One file, streamed from the disk, never loaded:
 * the words of the query, the level of the entry (a stack trace takes the level of its entry) and the dates narrow the lines.
 * Same classes as the window ({@link LogFileIndex}, {@link LogSearcher}, {@link LogQuery}), so the same lines are found.
 */
public class LogCliTool implements CliTool {

	static final String USAGE = String.join(System.lineSeparator(),
			"scpt log - search in a huge log file with the engine of LogSearch (the file is never loaded)",
			"",
			"USAGE",
			"  scpt log [options] FILE [QUERY...]",
			"  QUERY: words that must all be in the line (any order); \"a phrase\" in quotes; -word excludes the lines that have it.",
			"  No QUERY: every line (narrowed by --level and --from/--to). Options can go before or after FILE.",
			"",
			"WHAT TO MATCH",
			"  -e, --regex                QUERY is one regular expression (Java syntax)",
			"  -s, --match-case           exact case (default: any case, like the window)",
			"  -w, --word                 whole words only",
			"  -l, --level LEVEL          this level and the more severe: trace, debug, info, warn, error",
			"                             (the lines of a stack trace take the level of their entry)",
			"      --from DATE            from this day (YYYY-MM-DD), needs dated lines",
			"      --to DATE              up to this day, included",
			"",
			"OUTPUT",
			"  (default)                  the matching lines, as they are in the file",
			"  -n, --line-numbers         number:line",
			"  -c, --count                only how many lines match",
			"  -m, --max N                stop after N lines",
			"      --stats                about the file: lines, size, lines per level, first and last day (and the count of the query)",
			"  -h, --help                 this help",
			"",
			"EXAMPLES",
			"  scpt log app.log timeout                           lines with timeout, any case",
			"  scpt log app.log timeout -healthcheck \"conn reset\" all the words, but not healthcheck",
			"  scpt log -l error --from 2026-11-20 app.log        errors (and their stack traces) from that day on",
			"  scpt log -e -n -m 20 app.log \"Payment \\d+ failed\"  first 20 matches with the line number",
			"  scpt log --stats app.log                           what is in this file",
			"",
			"EXIT CODE",
			"  0 something found, 1 nothing found, 2 error",
			"");

	@Override
	public String name() {
		return "log";
	}

	@Override
	public String summary() {
		return "search in a huge log file: words, level, dates (the engine of LogSearch)";
	}

	@Override
	public int run(String[] args, OutputStream rawOut, PrintStream err) {
		ScanMode.useDefault();
		PrintStream out;
		try {
			out = new PrintStream(rawOut, false, "UTF-8");
		} catch (UnsupportedEncodingException e) {
			out = new PrintStream(rawOut, false);
		}
		try {
			return execute(args, out, err);
		} finally {
			out.flush();
		}
	}

	private static int execute(String[] args, PrintStream out, PrintStream err) {
		boolean regex = false, matchCase = false, word = false, numbers = false, count = false, stats = false;
		int minLevel = -1;
		long max = Long.MAX_VALUE;
		LocalDate from = null, to = null;
		List<String> positional = new ArrayList<String>();
		boolean literal = false;
		for (int i = 0; i < args.length; i++) {
			String a = args[i];
			if (literal || a.length() < 2 || a.charAt(0) != '-' || isNegativeWord(a, positional)) {
				positional.add(a);
			} else if ("--".equals(a)) {
				literal = true;
			} else if ("-h".equals(a) || "--help".equals(a)) {
				out.print(USAGE);
				return 0;
			} else if ("-e".equals(a) || "--regex".equals(a)) {
				regex = true;
			} else if ("-s".equals(a) || "--match-case".equals(a)) {
				matchCase = true;
			} else if ("-w".equals(a) || "--word".equals(a)) {
				word = true;
			} else if ("-n".equals(a) || "--line-numbers".equals(a)) {
				numbers = true;
			} else if ("-c".equals(a) || "--count".equals(a)) {
				count = true;
			} else if ("--stats".equals(a)) {
				stats = true;
			} else if ("-l".equals(a) || "--level".equals(a)) {
				if (++i >= args.length)
					return fail(err, a + " needs a level");
				minLevel = levelOf(args[i]);
				if (minLevel < 0)
					return fail(err, "unknown level \"" + args[i] + "\" (trace, debug, info, warn, error)");
			} else if ("-m".equals(a) || "--max".equals(a)) {
				if (++i >= args.length)
					return fail(err, a + " needs a number");
				try {
					max = Long.parseLong(args[i]);
				} catch (NumberFormatException e) {
					return fail(err, "not a number: " + args[i]);
				}
				if (max < 1)
					return fail(err, a + " must be at least 1");
			} else if ("--from".equals(a) || "--to".equals(a)) {
				if (++i >= args.length)
					return fail(err, a + " needs a date (YYYY-MM-DD)");
				try {
					LocalDate d = LocalDate.parse(args[i]);
					if ("--from".equals(a))
						from = d;
					else
						to = d;
				} catch (DateTimeParseException e) {
					return fail(err, "not a date (YYYY-MM-DD): " + args[i]);
				}
			} else {
				return fail(err, "unknown option " + a);
			}
		}
		if (positional.isEmpty())
			return fail(err, "which file?");
		File file = new File(positional.get(0));
		if (!file.isFile())
			return fail(err, file + ": not a file");

		String text = join(positional.subList(1, positional.size()), regex);
		LogQuery query;
		try {
			query = new LogQuery(text, regex, matchCase, word);
		} catch (PatternSyntaxException e) {
			return fail(err, "invalid regular expression: " + e.getDescription());
		}

		LogFileIndex index;
		try {
			index = new LogFileIndex(file);
		} catch (IOException e) {
			return fail(err, file + ": " + e.getMessage());
		}
		try {
			index.startIndexing();
			while (!index.isComplete())
				sleep(2);
			if (index.isPartial())
				return fail(err, file + ": not enough room in the temporary folder to read this UTF-16 file");
			if ((from != null || to != null) && !index.hasDates())
				return fail(err, "no dates found in the lines of this file: --from/--to cannot be used");

			int start = 0, end = index.lineCount();
			if (from != null || to != null) {
				int[] range = index.lineRange(from == null ? 0 : LogDates.fromDate(from), to == null ? 0 : LogDates.fromDate(to));
				start = range[0];
				end = range[1];
			}
			if (minLevel > 0 && !index.hasLevels())
				err.println("scpt log: no level words found in this file: --level keeps nothing");

			List<Integer> matches = null;
			long found = 0, printed = 0;
			if (!query.isEmpty()) {
				LogSearcher searcher = new LogSearcher(index, query);
				searcher.start();
				while (!searcher.isFinished())
					sleep(2);
				final LineSet set = searcher.results;
				int size = set.size();
				matches = new ArrayList<Integer>(Math.min(size, 1 << 16));
				for (int k = set.lowerBound(start); k < size; k++) {
					int line = set.get(k);
					if (line >= end)
						break;
					if (passes(index, line, minLevel))
						matches.add(line);
				}
				found = matches.size();
			} else {
				for (int line = start; line < end; line++)
					if (passes(index, line, minLevel))
						found++;
			}

			if (stats)
				printStats(index, query.isEmpty() ? -1 : found, err);
			if (count) {
				out.println(found);
			} else if (!stats || found > 0) {
				if (matches != null) {
					for (int k = 0; k < matches.size() && printed < max; k++, printed++)
						printLine(out, index, matches.get(k), numbers);
				} else if (!stats) {
					for (int line = start; line < end && printed < max; line++)
						if (passes(index, line, minLevel)) {
							printLine(out, index, line, numbers);
							printed++;
						}
				}
			}
			return found > 0 || (stats && query.isEmpty()) ? 0 : 1;
		} finally {
			index.close();
		}
	}

	/** A word that starts with a minus after the file is an excluded word of the query, not an option (unless it is one we know) */
	private static boolean isNegativeWord(String a, List<String> positional) {
		if (positional.isEmpty() || a.length() < 2 || a.charAt(1) == '-')
			return false;
		switch (a) {
		case "-e":
		case "-s":
		case "-w":
		case "-n":
		case "-c":
		case "-m":
		case "-l":
		case "-h":
			return false;
		default:
			return true;
		}
	}

	private static boolean passes(LogFileIndex index, int line, int minLevel) {
		if (minLevel <= 0)
			return true;
		int level = index.level(line);
		return level != LogLevel.NONE && level >= minLevel;
	}

	private static void printLine(PrintStream out, LogFileIndex index, int line, boolean numbers) {
		String text = index.line(line);
		if (text.length() >= 1000)
			text = index.lineFull(line);
		if (numbers)
			out.print((line + 1) + ":");
		out.println(text);
	}

	private static void printStats(LogFileIndex index, long matches, PrintStream err) {
		err.println("file:   " + index.file().getName());
		err.println("size:   " + index.length() + " bytes");
		err.println("lines:  " + index.lineCount());
		if (index.hasLevels()) {
			StringBuilder sb = new StringBuilder("levels:");
			for (int l = LogLevel.COUNT - 1; l >= 0; l--)
				sb.append(' ').append(LogLevel.NAMES[l]).append('=').append(index.levelCount(l));
			err.println(sb);
		}
		if (index.hasDates()) {
			int first = index.firstDay(), last = index.lastDay();
			if (first > 0 && last > 0)
				err.println("days:   " + LogDates.toDate(first) + " .. " + LogDates.toDate(last));
		}
		if (matches >= 0)
			err.println("match:  " + matches);
		err.flush();
	}

	/** The query: the words as they were typed (quoting is the shell's, the phrase stays in one argument) */
	private static String join(List<String> words, boolean regex) {
		StringBuilder sb = new StringBuilder();
		for (String w : words) {
			if (sb.length() > 0)
				sb.append(' ');
			if (!regex && w.indexOf(' ') >= 0 && w.indexOf('"') < 0) {
				boolean exclude = w.charAt(0) == '-';
				sb.append(exclude ? "-\"" + w.substring(1) : "\"" + w).append('"');
			} else {
				sb.append(w);
			}
		}
		return sb.toString();
	}

	static int levelOf(String name) {
		String n = name.toUpperCase(Locale.ROOT);
		if ("WARNING".equals(n))
			return LogLevel.WARN;
		for (int i = 0; i < LogLevel.NAMES.length; i++)
			if (LogLevel.NAMES[i].equals(n))
				return i;
		return -1;
	}

	private static void sleep(long ms) {
		try {
			Thread.sleep(ms);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("interrupted");
		}
	}

	private static int fail(PrintStream err, String message) {
		err.println("scpt log: " + message);
		err.println("Try scpt log --help");
		return 2;
	}
}
