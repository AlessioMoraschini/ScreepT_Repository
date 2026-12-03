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
package gui.texteditor.commons.filesearch.cli;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintStream;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import gui.texteditor.commons.filesearch.content.FileContentSearch;
import gui.texteditor.commons.filesearch.content.SearchPerformance;
import various.common.light.files.om.FileContentSearchDTO;
import various.common.light.files.om.SearchResult;

/**
 * Search in files from the command line, with the same engine as the Search in files window but without any window:
 * folders are walked while their files are searched, every core works and each file is printed as soon as it is done.
 * Output like ripgrep: path:line:column:text. Exit code 0 = found, 1 = not found, 2 = error.
 */
public final class SearchCli {

	static final String USAGE = String.join(System.lineSeparator(),
			"screept-search - search in files at full speed, with the engine of ScreepT's Search in files",
			"",
			"USAGE",
			"  screept-search [options] TEXT [PATH...]",
			"  Searches TEXT in every file under each PATH (default: the current folder) with every core of the PC.",
			"  Options can go before or after TEXT; after -- everything is TEXT or PATH (to search for \"-x\").",
			"",
			"WHAT TO MATCH",
			"  -i, --ignore-case          ignore upper/lower case (default: exact case)",
			"  -w, --word                 whole words only",
			"  -e, --regex                TEXT is a regular expression (Java syntax)",
			"",
			"WHICH FILES",
			"  -g, --glob FILTER          only the files whose path matches FILTER: * any text, ? one character;",
			"                             without folders it applies to the file name; !FILTER excludes; repeatable",
			"      --binary               search binary files too (skipped by default)",
			"",
			"OUTPUT",
			"  (default)                  path:line:column:text, one line per matching line",
			"  -c, --count                path:number of matching lines",
			"  -l, --files-with-matches   only the paths of the files with matches",
			"      --sort                 sorted by path (printed when the search ends)",
			"      --color / --no-color   colours for path, line number and matches",
			"      --stats                totals on the error stream: files, matches, time, speed",
			"",
			"SPEED",
			"  -j, --threads N            worker threads (default: every core)",
			"",
			"OTHER",
			"      --args-file FILE       read the arguments from FILE, one per line",
			"  -h, --help                 this help",
			"",
			"EXAMPLES",
			"  screept-search TODO src                       TODO in every file under src",
			"  screept-search -i -w order . -g \"*.java\"      the word order, any case, only in .java files",
			"  screept-search -e \"Payment \\d+ failed\" logs    a regular expression",
			"  screept-search -l timeout C:\\logs -g \"!*.zip\"  names of the files with timeout, zip files excluded",
			"  screept-search -c --stats error .              matching lines per file, then the totals",
			"",
			"EXIT CODE",
			"  0 something found, 1 nothing found, 2 error",
			"");

	/** Environment variable: file where each finished search appends its numbers (set by ScreepT for its terminal: speed monitor) */
	public static final String ENV_STATS_FILE = "SCREEPT_SEARCH_STATS";
	/** Environment variable: 1 = colours when the output is a console (set by ScreepT for its terminal) */
	public static final String ENV_COLOR = "SCREEPT_SEARCH_COLOR";

	private static final String C_PATH = "\u001b[35m", C_LINE = "\u001b[32m", C_MATCH = "\u001b[1;31m", C_DIM = "\u001b[90m", C_RESET = "\u001b[0m";

	private SearchCli() {
	}

	public static void main(String[] args) {
		System.exit(run(args, new FileOutputStream(FileDescriptor.out), System.err));
	}

	/** Options of a run, parsed from the arguments */
	static final class Options {
		String text;
		final List<String> paths = new ArrayList<>();
		final List<String> globs = new ArrayList<>();
		/** Filters given to the engine as they are (the ones of the Search in files window) */
		final List<String> engineFilters = new ArrayList<>();
		boolean ignoreCase, word, regex, binary, count, filesOnly, sort, color, stats, help, banner;
		/** --color or --no-color given: no automatic choice */
		boolean colorChosen;
		int threads;
		/** The arguments as given (args files expanded), for the banner */
		List<String> given = new ArrayList<>();

		static Options parse(String[] args) {
			args = expandArgsFiles(args);
			Options o = new Options();
			Collections.addAll(o.given, args);
			boolean onlyPositional = false;
			for (int i = 0; i < args.length; i++) {
				String a = args[i];
				if (!onlyPositional && a.equals("--")) {
					onlyPositional = true;
				} else if (!onlyPositional && a.startsWith("-") && a.length() > 1) {
					switch (a) {
					case "-i": case "--ignore-case": o.ignoreCase = true; break;
					case "-w": case "--word": o.word = true; break;
					case "-e": case "--regex": o.regex = true; break;
					case "--binary": o.binary = true; break;
					case "-c": case "--count": o.count = true; break;
					case "-l": case "--files-with-matches": o.filesOnly = true; break;
					case "--sort": o.sort = true; break;
					case "--color": o.color = true; o.colorChosen = true; break;
					case "--no-color": o.color = false; o.colorChosen = true; break;
					case "--banner": o.banner = true; break;
					case "--stats": o.stats = true; break;
					case "-h": case "--help": o.help = true; break;
					case "-g": case "--glob":
						o.globs.add(value(args, ++i, a));
						break;
					case "--engine-filter":
						o.engineFilters.add(value(args, ++i, a));
						break;
					case "-j": case "--threads":
						try {
							o.threads = Integer.parseInt(value(args, ++i, a));
						} catch (NumberFormatException e) {
							throw new IllegalArgumentException("the number of threads must be a number");
						}
						if (o.threads < 1)
							throw new IllegalArgumentException("the number of threads must be at least 1");
						break;
					default:
						throw new IllegalArgumentException("unknown option " + a);
					}
				} else if (o.text == null) {
					o.text = a;
				} else {
					o.paths.add(a);
				}
			}
			if (!o.help && (o.text == null || o.text.isEmpty()))
				throw new IllegalArgumentException("the text to search is missing");
			if (o.paths.isEmpty())
				o.paths.add(".");
			return o;
		}

		/** Every "--args-file FILE" is replaced by the lines of FILE (UTF-8, one argument per line, empty lines kept only inside) */
		static String[] expandArgsFiles(String[] args) {
			List<String> out = new ArrayList<>();
			for (int i = 0; i < args.length; i++) {
				if (args[i].equals("--args-file")) {
					String file = value(args, ++i, "--args-file");
					try {
						List<String> lines = java.nio.file.Files.readAllLines(new File(file).toPath(), StandardCharsets.UTF_8);
						while (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty())
							lines.remove(lines.size() - 1);
						if (!lines.isEmpty() && !lines.get(0).isEmpty() && lines.get(0).charAt(0) == '\uFEFF')
							lines.set(0, lines.get(0).substring(1));
						out.addAll(lines);
					} catch (IOException e) {
						throw new IllegalArgumentException("cannot read the arguments file " + file);
					}
				} else {
					out.add(args[i]);
				}
			}
			return out.toArray(new String[0]);
		}

		/** The command that runs this search again, as it can be typed (the banner and the args file are not shown) */
		String commandLine() {
			StringBuilder sb = new StringBuilder("screept-search");
			for (String a : given) {
				if (a.equals("--banner") || a.equals("--color") || a.equals("--no-color"))
					continue;
				sb.append(' ').append(quote(a));
			}
			return sb.toString();
		}

		private static String quote(String a) {
			if (!a.isEmpty() && a.matches("[\\w.,:/\\\\*?+=@%-]+"))
				return a;
			return "\"" + a.replace("\"", "\\\"") + "\"";
		}

		private static String value(String[] args, int i, String option) {
			if (i >= args.length)
				throw new IllegalArgumentException(option + " needs a value");
			return args[i];
		}

		/** The engine's filters: wildcards on the whole path, exclusions marked by its negation prefix */
		String[] engineFilters() {
			List<String> filters = new ArrayList<>();
			for (String g : globs) {
				String filter = g.trim();
				boolean exclude = filter.startsWith("!");
				if (exclude)
					filter = filter.substring(1).trim();
				// a filter without folders applies to the file name, wherever the file is
				if (!filter.isEmpty() && !filter.startsWith("*") && filter.indexOf('/') < 0 && filter.indexOf('\\') < 0)
					filter = "*/" + filter;
				filters.add(exclude ? FileContentSearch.NEGATION_FILTER + filter : filter);
			}
			filters.addAll(engineFilters);
			return filters.toArray(new String[0]);
		}
	}

	/**
	 * Arguments that run, from the command line, the same search as the Search in files window (same results).
	 * @param threads worker threads, 0 = every core
	 */
	public static List<String> argsFor(FileContentSearchDTO dto, List<File> sources, int threads) {
		List<String> args = new ArrayList<>();
		if (!dto.matchCase)
			args.add("-i");
		if (dto.wholeWord)
			args.add("-w");
		if (dto.regex)
			args.add("-e");
		if (dto.binariesIncluded)
			args.add("--binary");
		if (threads > 0) {
			args.add("-j");
			args.add(String.valueOf(threads));
		}
		if (dto.fileFilters != null) {
			for (String filter : dto.fileFilters) {
				if (filter != null && !FileContentSearch.removeExclusionFlag(filter).trim().isEmpty()) {
					args.add("--engine-filter");
					args.add(filter);
				}
			}
		}
		args.add("--");
		args.add(dto.searchString);
		for (File source : sources)
			args.add(source.getAbsolutePath());
		return args;
	}

	static int run(String[] args, OutputStream rawOut, PrintStream err) {
		silenceLogging();
		Options o;
		try {
			o = Options.parse(args);
		} catch (IllegalArgumentException e) {
			err.println("screept-search: " + e.getMessage());
			err.println("Try screept-search --help");
			return 2;
		}

		Writer out = new BufferedWriter(new OutputStreamWriter(rawOut, StandardCharsets.UTF_8), 1 << 20);
		try {
			if (o.help) {
				out.write(USAGE);
				out.flush();
				return 0;
			}

			List<File> roots = new ArrayList<>();
			for (String p : o.paths) {
				File f = new File(p);
				if (!f.exists()) {
					err.println("screept-search: " + p + ": no such file or folder");
					return 2;
				}
				roots.add(f);
			}

			FileContentSearchDTO dto = new FileContentSearchDTO(o.text, !o.ignoreCase, o.word, o.regex, o.binary, o.engineFilters());
			FileContentSearch engine;
			try {
				engine = new FileContentSearch(dto, roots, null);
			} catch (java.util.regex.PatternSyntaxException e) {
				err.println("screept-search: invalid regular expression: " + e.getDescription());
				return 2;
			}
			engine.setPerformance(SearchPerformance.MAXIMUM);
			engine.setResultLimit(Long.MAX_VALUE);

			if (!o.colorChosen)
				o.color = "1".equals(System.getenv(ENV_COLOR)) && System.console() != null;
			if (o.banner) {
				out.write(o.color ? C_DIM + "> " + o.commandLine() + C_RESET : "> " + o.commandLine());
				out.write(System.lineSeparator());
				out.flush();
			}

			Printer printer = new Printer(out, o);
			long start = System.nanoTime();
			FileContentSearch.StreamStats stats = engine.searchStreaming(printer::accept, o.threads);
			printer.finish();
			out.flush();
			long nanos = System.nanoTime() - start;
			double seconds = nanos / 1e9;
			if (stats.failures.isEmpty())
				appendStats(nanos, stats, engine.searchMethod(), o);
			for (String failure : stats.failures)
				err.println("screept-search: " + failure);

			if (o.stats) {
				err.println(String.format(java.util.Locale.ROOT,
						"%d matching lines (%d matches) in %d of %d files, %.1f MB in %.3f s (%.2f GB/s), %d threads",
						stats.matchingLines, stats.occurrences, stats.filesWithMatches, stats.filesScanned,
						stats.bytesScanned / 1e6, seconds, stats.bytesScanned / 1e9 / Math.max(seconds, 1e-9), stats.threads));
			}
			if (o.banner) {
				String hint = "screept-search --help: every option  -  Up arrow: change this search  -  exit: close";
				err.println(o.color ? C_DIM + hint + C_RESET : hint);
			}
			if (!stats.failures.isEmpty())
				return 2;
			return stats.filesWithMatches > 0 ? 0 : 1;

		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return 2;
		} catch (IOException e) {
			// the output was closed (for example by a pipe into head): nothing else to do
			return 2;
		}
	}

	/** One line per finished search in the file named by {@link #ENV_STATS_FILE}, if any: read by the speed monitor of ScreepT */
	private static void appendStats(long nanos, FileContentSearch.StreamStats s, int method, Options o) {
		String file = System.getenv(ENV_STATS_FILE);
		if (file == null || file.trim().isEmpty())
			return;
		String line = String.join(" ", "v1", String.valueOf(nanos), String.valueOf(s.bytesScanned), String.valueOf(s.filesScanned),
				String.valueOf(s.matchingLines), String.valueOf(method), String.valueOf(s.threads),
				o.regex ? "1" : "0", o.ignoreCase ? "0" : "1", o.word ? "1" : "0") + "\n";
		try {
			java.nio.file.Files.write(new File(file).toPath(), line.getBytes(StandardCharsets.UTF_8),
					java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
		} catch (IOException | RuntimeException e) {
			// the monitor misses one search: the search itself is done
		}
	}

	/** Writes each file as one block (files are completed by several threads at once) */
	static final class Printer {
		private final Writer out;
		private final Options o;
		private final List<SearchResult> kept;
		/** A big file arrives in several pieces: -l prints it once, -c adds the pieces up */
		private final java.util.Set<String> listed = java.util.concurrent.ConcurrentHashMap.newKeySet();
		private final java.util.concurrent.ConcurrentHashMap<String, Long> counts = new java.util.concurrent.ConcurrentHashMap<>();
		private volatile IOException failure;

		Printer(Writer out, Options o) {
			this.out = out;
			this.o = o;
			this.kept = o.sort ? Collections.synchronizedList(new ArrayList<>()) : null;
		}

		void accept(SearchResult result) {
			String key = result.ownerFile.getPath();
			if (o.count) {
				counts.merge(key, (long) result.resultLines.size(), Long::sum);
				return;
			}
			if (o.filesOnly && !listed.add(key))
				return;
			if (kept != null) {
				kept.add(result);
				return;
			}
			String block = format(result);
			synchronized (this) {
				if (failure != null)
					return;
				try {
					out.write(block);
				} catch (IOException e) {
					failure = e;
				}
			}
		}

		void finish() throws IOException {
			if (o.count) {
				List<String> paths = new ArrayList<>(counts.keySet());
				Collections.sort(paths);
				StringBuilder sb = new StringBuilder();
				for (String p : paths) {
					path(sb, p).append(':').append(counts.get(p)).append(System.lineSeparator());
					if (sb.length() > 1 << 16) {
						out.write(sb.toString());
						sb.setLength(0);
					}
				}
				out.write(sb.toString());
			}
			if (kept != null) {
				List<SearchResult> sorted = new ArrayList<>(kept);
				sorted.sort((a, b) -> a.ownerFile.getPath().compareTo(b.ownerFile.getPath()));
				for (SearchResult r : sorted)
					out.write(format(r));
			}
			if (failure != null)
				throw failure;
		}

		String format(SearchResult result) {
			String path = result.ownerFile.getPath();
			String nl = System.lineSeparator();
			StringBuilder sb = new StringBuilder(256);
			if (o.filesOnly) {
				path(sb, path).append(nl);
				return sb.toString();
			}
			if (o.count) {
				path(sb, path).append(':').append(result.resultLines.size()).append(nl);
				return sb.toString();
			}
			for (Map.Entry<Integer, ArrayList<SearchResult.Match>> line : result.resultLines.entrySet()) {
				List<SearchResult.Match> matches = line.getValue();
				String text = result.getLineMatchText(line.getKey());
				path(sb, path).append(':');
				if (o.color)
					sb.append(C_LINE).append(line.getKey()).append(C_RESET);
				else
					sb.append(line.getKey());
				sb.append(':').append(matches.get(0).start + 1).append(':');
				if (o.color)
					highlight(sb, text, matches);
				else
					sb.append(text);
				sb.append(nl);
			}
			return sb.toString();
		}

		private StringBuilder path(StringBuilder sb, String path) {
			return o.color ? sb.append(C_PATH).append(path).append(C_RESET) : sb.append(path);
		}

		/** Matches in red; overlapping ones are merged */
		private static void highlight(StringBuilder sb, String text, List<SearchResult.Match> matches) {
			int done = 0;
			for (SearchResult.Match m : matches) {
				int s = Math.max(Math.min(m.start, text.length()), done), e = Math.min(m.end, text.length());
				if (e <= s)
					continue;
				sb.append(text, done, s).append(C_MATCH).append(text, s, e).append(C_RESET);
				done = e;
			}
			sb.append(text, Math.min(done, text.length()), text.length());
		}
	}

	/** Logging goes nowhere: the output of a command line tool is only its results */
	private static void silenceLogging() {
		try {
			org.apache.log4j.Logger root = org.apache.log4j.Logger.getRootLogger();
			root.removeAllAppenders();
			root.addAppender(new org.apache.log4j.varia.NullAppender());
			root.setLevel(org.apache.log4j.Level.OFF);
		} catch (Throwable e) {
			// log4j not on the class path: nothing to silence
		}
	}
}
