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
package gui.texteditor.commons.format;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Follows the texts that go on for several lines (here-documents, long strings, fenced or indented blocks) in the languages read line by
 * line: their lines are data, a space more or a blank line less would change them.
 */
final class MultilineText {

	private static final Pattern SH_HEREDOC = Pattern.compile("<<(-?)\\s*(?:\\\\?([\\w.-]+)|'([^']+)'|\"([^\"]+)\")");
	private static final Pattern PHP_HEREDOC = Pattern.compile("<<<[ \t]*[\"']?([A-Za-z_]\\w*)[\"']?[ \t]*$");
	private static final Pattern PERL_HEREDOC = Pattern.compile("<<(~?)(?:([A-Za-z_]\\w*)|'([^']*)'|\"([^\"]*)\")");
	private static final Pattern LUA_LONG = Pattern.compile("\\[(=*)\\[");
	private static final Pattern YAML_BLOCK = Pattern.compile("(^|[:\\-]\\s+|\\s)[|>][+\\-0-9]{0,2}\\s*(#.*)?$");
	private static final Pattern RUBY_HEREDOC = Pattern.compile("<<([~-]?)(?:([A-Z_]\\w*)|'([^']*)'|\"([^\"]*)\")");
	/** q{...}, qq(...) of Perl: the letter cannot be the name of a variable or the key of a hash */
	private static final Pattern PERL_QUOTE = Pattern.compile("(?<![\\w$@%&{>-])q[qxw]?\\s*([\\[{(<|!~])");
	private static final Pattern FENCE = Pattern.compile("^\\s*(?:>\\s*)*(`{3,}|~{3,})");

	private final String ext;
	private final boolean tripleQuotes;

	/** What closes the open text: a mark inside a line, or a whole line for the here-documents */
	private String mark;
	private final Deque<String> heredocs = new ArrayDeque<String>();
	private int yamlIndent = -1;
	/** Brackets open in the text of Perl that {@link #mark} closes */
	private int perlDepth;

	MultilineText(String ext) {
		this.ext = ext.equals("yaml") ? "yml" : ext.equals("markdown") ? "md" : ext.equals("psm1") ? "ps1" : ext;
		this.tripleQuotes = ext.equals("py") || ext.equals("toml") || ext.equals("dart");
	}

	/** True when this line belongs to a text begun before: it must stay as it is */
	boolean holds(String line) {
		if (yamlIndent >= 0) {
			if (line.trim().isEmpty() || indentOf(line) > yamlIndent) {
				return true;
			}
			yamlIndent = -1;
		}
		return mark != null || !heredocs.isEmpty();
	}

	/** Reads a line and returns its code: no comment, the strings are empty, nothing of the texts that go on */
	String scan(String line) {
		if (!heredocs.isEmpty()) {
			String end = heredocs.peek();
			boolean indented = end.charAt(0) == '-';
			String name = end.substring(1);
			boolean closed = ext.equals("php") ? line.trim().matches(Pattern.quote(name) + "\\b.*") : (indented ? line.trim() : line).equals(name);
			if (closed) {
				heredocs.poll();
			}
			return "";
		}
		switch (ext) {
		case "sh": case "lua": case "py": case "toml": case "dart":
			return scanQuotes(line);
		case "php":
			Matcher php = PHP_HEREDOC.matcher(line);
			if (php.find()) {
				heredocs.add("-" + php.group(1));
			}
			return line;
		case "pl":
			if ("=cut".equals(mark)) {
				mark = line.startsWith("=cut") ? null : mark;
				return "";
			} else if (mark != null) {
				int end = perlEnd(line, 0);
				return end < 0 ? "" : line.substring(end);
			} else if (line.matches("=[a-zA-Z].*")) {
				mark = "=cut";
			} else if (!line.trim().startsWith("#")) {
				heredocs(PERL_HEREDOC, line);
				Matcher quote = PERL_QUOTE.matcher(line);
				for (int from = 0; quote.find(from) && !inString(line, quote.start());) {
					int pair = "[{(<".indexOf(quote.group(1));
					mark = pair < 0 ? quote.group(1) : "]})>".substring(pair, pair + 1);
					perlDepth = 1;
					from = perlEnd(line, quote.end());
					if (from < 0) {
						return line.substring(0, quote.start());
					}
				}
			}
			return line;
		case "rb":
			if (mark != null) {
				mark = line.startsWith("=end") ? null : mark;
			} else if (line.startsWith("=begin")) {
				mark = "=end";
			} else if (!line.trim().startsWith("#")) {
				heredocs(RUBY_HEREDOC, line);
			}
			return line;
		case "ps1":
			if (mark != null) {
				mark = line.startsWith(mark) ? null : mark;
			} else if (line.matches(".*@[\"']\\s*")) {
				mark = line.trim().endsWith("\"") ? "\"@" : "'@";
			}
			return line;
		case "vb":
			for (int i = 0; i < line.length() && (mark != null || line.charAt(i) != '\''); i++) {
				if (line.charAt(i) == '"') {
					mark = mark == null ? "\"" : null; // a doubled one closes and opens again
				}
			}
			return line;
		case "md":
			Matcher fence = FENCE.matcher(line);
			if (fence.find()) {
				if (mark == null) {
					mark = fence.group(1);
				} else if (fence.group(1).startsWith(mark)) {
					mark = null;
				}
			}
			return line;
		case "yml":
			boolean inside = mark != null;
			yamlQuotes(line);
			if (yamlIndent < 0 && !inside && mark == null && !line.trim().startsWith("#") && YAML_BLOCK.matcher(line).find()) {
				yamlIndent = indentOf(line);
			}
			return line;
		default:
			return line;
		}
	}

	/** Where the text of Perl ends, after its mark; -1 when it goes on */
	private int perlEnd(String line, int from) {
		int pair = "]})>".indexOf(mark);
		for (int i = from; i < line.length(); i++) {
			char c = line.charAt(i);
			if (c == '\\') {
				i++;
			} else if (pair >= 0 && c == "[{(<".charAt(pair)) {
				perlDepth++;
			} else if (c == mark.charAt(0) && --perlDepth == 0) {
				mark = null;
				return i + 1;
			}
		}
		return -1;
	}

	/** In a string or in a comment */
	private static boolean inString(String line, int at) {
		char quote = 0;
		for (int i = 0; i < at; i++) {
			char c = line.charAt(i);
			if (c == '\\') {
				i++;
			} else if (quote != 0) {
				quote = c == quote ? 0 : quote;
			} else if (c == '"' || c == '\'') {
				quote = c;
			} else if (c == '#' && (i == 0 || Character.isWhitespace(line.charAt(i - 1)))) {
				return true;
			}
		}
		return quote != 0;
	}

	/** A value between quotes can go on for several lines; elsewhere a quote is a letter like the others */
	private void yamlQuotes(String line) {
		int i = 0;
		while (i < line.length()) {
			if (mark != null) {
				int end = closing(line, i);
				if (end < 0) {
					return;
				}
				i = end + 1;
				if (mark.equals("'") && i < line.length() && line.charAt(i) == '\'') {
					i++; // doubled: it is in the text
				} else {
					mark = null;
				}
				continue;
			}
			char c = line.charAt(i);
			if (c == '#' && (i == 0 || Character.isWhitespace(line.charAt(i - 1)))) {
				return;
			}
			if (c == '"' || c == '\'') {
				int before = i - 1;
				while (before >= 0 && Character.isWhitespace(line.charAt(before))) {
					before--;
				}
				if (before < 0 || ",[{".indexOf(line.charAt(before)) >= 0 || before < i - 1 && ":-?".indexOf(line.charAt(before)) >= 0) {
					mark = String.valueOf(c);
				}
			}
			i++;
		}
	}

	private void heredocs(Pattern pattern, String code) {
		Matcher m = pattern.matcher(code);
		while (m.find()) {
			if (m.start() > 0 && code.charAt(m.start() - 1) == '<' || code.startsWith("<<<", m.start())) {
				continue; // a here-string: on this line
			}
			String name = m.group(2) != null ? m.group(2) : m.group(3) != null ? m.group(3) : m.group(4);
			heredocs.add((!m.group(1).isEmpty() ? "-" : " ") + name);
		}
	}

	private String scanQuotes(String line) {
		StringBuilder code = new StringBuilder();
		StringBuilder whole = new StringBuilder(); // with the names between quotes, for the here-documents
		int i = 0;
		while (i < line.length()) {
			if (mark != null) {
				int end = closing(line, i);
				if (end < 0) {
					break;
				}
				whole.append(line, i, end + mark.length());
				i = end + mark.length();
				mark = null;
				code.append("\"\"");
				continue;
			}
			char c = line.charAt(i);
			if (ext.equals("lua")) {
				boolean comment = line.startsWith("--", i);
				Matcher m = LUA_LONG.matcher(line);
				if ((comment || c == '[') && m.find(comment ? i + 2 : i) && m.start() == (comment ? i + 2 : i)) {
					mark = "]" + m.group(1) + "]";
					i = m.end();
					continue;
				}
				if (comment) {
					break;
				}
			} else if (c == '#' && (ext.equals("py") || i == 0 || " \t;(".indexOf(line.charAt(i - 1)) >= 0)) {
				break;
			}
			if (tripleQuotes && (line.startsWith("\"\"\"", i) || line.startsWith("'''", i))) {
				mark = line.substring(i, i + 3);
				i += 3;
			} else if (c == '"' || c == '\'') {
				mark = String.valueOf(c);
				if (!ext.equals("sh") && closing(line, i + 1) < 0) {
					mark = null; // these languages close it on the same line
					code.append(c);
				}
				whole.append(c);
				i++;
			} else if (c == '\\' && i + 1 < line.length()) {
				code.append(line, i, i + 2);
				whole.append(line, i, i + 2);
				i += 2;
			} else {
				code.append(c);
				whole.append(c);
				i++;
			}
		}
		if (ext.equals("sh")) {
			if (code.indexOf("((") < 0) { // in an arithmetic expression it is a shift
				heredocs(SH_HEREDOC, whole.toString());
			}
		}
		return code.toString();
	}

	private int closing(String line, int from) {
		boolean escapes = !mark.startsWith("]") && !((ext.equals("sh") || ext.equals("yml")) && mark.equals("'"));
		for (int i = from; i < line.length(); i++) {
			if (escapes && line.charAt(i) == '\\') {
				i++;
			} else if (line.startsWith(mark, i)) {
				return i;
			}
		}
		return -1;
	}

	private static int indentOf(String line) {
		int n = 0;
		while (n < line.length() && line.charAt(n) == ' ') {
			n++;
		}
		return n;
	}
}
