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

import static gui.texteditor.commons.format.CodeFormatter.repeat;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Re-indents from the brackets that are not in strings or comments; the lines stay as they are */
final class BraceIndenter {
	private final String indent;
	private final String[] lineComments;
	private final boolean preprocessorAtColumnZero;
	private final boolean caseLabels;
	private final boolean templateStrings;
	private final boolean blockComments;

	/** Open brackets, innermost last */
	private final Deque<Character> open = new ArrayDeque<Character>();

	private boolean inBlockComment;
	/** Inside a string that goes on to the next line (template literal, raw string, text block): kept as it is */
	private String openString;
	private boolean braceless;

	BraceIndenter(String ext, String indent) {
		this.indent = indent;
		switch (ext) {
		case "css":
			lineComments = new String[0]; // url(http://...) is not a comment
			break;
		case "pl":
			lineComments = new String[] { "#" };
			break;
		case "php":
			lineComments = new String[] { "//", "#" };
			break;
		case "clj": case "lisp":
			lineComments = new String[] { ";" };
			break;
		default:
			lineComments = new String[] { "//" };
		}
		preprocessorAtColumnZero = ext.equals("c") || ext.equals("h") || ext.equals("cpp");
		caseLabels = !ext.equals("css") && !ext.equals("clj") && !ext.equals("lisp") && !ext.startsWith("json");
		blockComments = !ext.equals("clj") && !ext.equals("lisp");
		templateStrings = ext.equals("js") || ext.equals("ts") || ext.equals("go") || ext.equals("java") || ext.equals("scala")
				|| ext.equals("kt") || ext.equals("groovy");
	}

	List<String> indent(List<String> lines) {
		List<String> out = new ArrayList<String>();
		for (String raw : lines) {
			String t = raw.trim();
			if (openString != null) {
				out.add(raw); // the content of a multi-line string is data
				scan(raw);
				continue;
			}
			if (inBlockComment) {
				out.add(t.isEmpty() ? "" : repeat(indent, open.size()) + (t.startsWith("*") ? " " + t : t));
				scan(raw);
				continue;
			}
			if (t.isEmpty()) {
				out.add("");
				continue;
			}
			if (preprocessorAtColumnZero && t.startsWith("#")) {
				out.add(t);
				continue;
			}
			int depth = Math.max(0, open.size() - leadingClosers(t));
			// case labels at the level of their switch (Eclipse style), the statements at the level of the block
			int level = caseLabels && isCaseLabel(t) ? Math.max(0, depth - 1) : depth;
			if (braceless && !t.startsWith("{")) {
				level++;
			}
			if (isContinuation(t)) {
				level++;
			}
			out.add(repeat(indent, level) + t);
			String code = scan(raw);
			braceless = isBracelessHeader(code.trim());
		}
		return out;
	}

	private static boolean isCaseLabel(String t) {
		return t.matches("case\\b.*:.*|default\\s*:.*");
	}

	private static boolean isContinuation(String t) {
		return (t.startsWith(".") && !t.startsWith("..")) || t.startsWith("&&") || t.startsWith("||") || t.startsWith("? ")
				|| (t.startsWith(": ") && !t.startsWith("::")) || t.startsWith("+ ");
	}

	private static boolean isBracelessHeader(String code) {
		return code.matches("(\\}\\s*)?(if|else\\s+if|for|foreach|while)\\s*\\(.*\\)") || code.matches("(\\}\\s*)?(else|do)");
	}

	private static int leadingClosers(String t) {
		int count = 0;
		for (int i = 0; i < t.length(); i++) {
			char c = t.charAt(i);
			if (c == '}' || c == ')' || c == ']') {
				count++;
			} else if (c != ' ' && c != '\t') {
				break;
			}
		}
		return count;
	}

	/** Follows brackets, strings and comments of a line; returns the code of the line without its trailing comment */
	private String scan(String line) {
		StringBuilder code = new StringBuilder();
		int i = 0;
		int n = line.length();
		while (i < n) {
			if (openString != null) {
				int end = line.indexOf(openString, i);
				if (end < 0) {
					return code.toString();
				}
				i = end + openString.length();
				openString = null;
				continue;
			}
			if (inBlockComment) {
				int end = line.indexOf("*/", i);
				if (end < 0) {
					return code.toString();
				}
				i = end + 2;
				inBlockComment = false;
				continue;
			}
			char c = line.charAt(i);
			if (blockComments && line.startsWith("/*", i)) {
				inBlockComment = true;
				i += 2;
				continue;
			}
			if (startsLineComment(line, i)) {
				return code.toString();
			}
			if (templateStrings && line.startsWith("\"\"\"", i)) {
				int end = line.indexOf("\"\"\"", i + 3);
				if (end < 0) {
					openString = "\"\"\"";
					return code.toString();
				}
				i = end + 3;
				continue;
			}
			if (c == '"' || c == '\'' || (c == '`' && templateStrings)) {
				int end = closingQuote(line, i + 1, c);
				if (end < 0 && c == '`') {
					openString = "`"; // goes on to the next line
					return code.toString();
				}
				if (end < 0) {
					code.append(c); // a lone quote (Rust lifetime, apostrophe): not a string
					i++;
					continue;
				}
				code.append(line, i, end + 1);
				i = end + 1;
				continue;
			}
			if (c == '{' || c == '(' || c == '[') {
				open.push(c);
			} else if ((c == '}' || c == ')' || c == ']') && !open.isEmpty()) {
				open.pop();
			}
			code.append(c);
			i++;
		}
		return code.toString();
	}

	private boolean startsLineComment(String line, int i) {
		for (String marker : lineComments) {
			if (line.startsWith(marker, i) && !(marker.equals("//") && i > 0 && line.charAt(i - 1) == ':')) {
				return true;
			}
		}
		return false;
	}

	private static int closingQuote(String line, int from, char quote) {
		for (int i = from; i < line.length(); i++) {
			char c = line.charAt(i);
			if (c == '\\') {
				i++;
			} else if (c == quote) {
				return i;
			}
		}
		return -1;
	}
}
