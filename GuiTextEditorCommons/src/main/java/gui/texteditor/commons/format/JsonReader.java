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
import java.util.regex.Pattern;

import gui.texteditor.commons.format.DataCheck.Problem;
import various.common.light.i18n.I18n;

/** Reads a JSON text as RFC 8259 says, without recursion (any depth), and explains the first thing that is wrong */
final class JsonReader {

	private static final Pattern NUMBER = Pattern.compile("-?(?:0|[1-9]\\d*)(?:\\.\\d+)?(?:[eE][+-]?\\d+)?");

	private final String s;
	/** Comments and a comma before the closing bracket are accepted (jsonc) */
	private final boolean relaxed;
	private int pos;
	private boolean commentRead;
	/** Offsets of the brackets still open */
	private final Deque<Integer> open = new ArrayDeque<Integer>();

	@SuppressWarnings("serial")
	private static final class Wrong extends RuntimeException {
		final int offset;

		Wrong(int offset, String message) {
			super(message, null, false, false);
			this.offset = offset;
		}
	}

	private JsonReader(String s, boolean relaxed) {
		this.s = s;
		this.relaxed = relaxed;
	}

	static Problem check(String text, boolean relaxed) {
		try {
			new JsonReader(text, relaxed).read();
			return null;
		} catch (Wrong e) {
			return new Problem(text, e.offset, e.getMessage());
		}
	}

	/**
	 * For a text still being written: many .json files have comments on purpose (tsconfig, settings of the editors) and are read as jsonc,
	 * in the others a comma before the closing bracket is the most common mistake.
	 */
	static Problem checkWhileWriting(String text) {
		Problem strict = check(text, false);
		if (strict == null) {
			return null;
		}
		JsonReader reader = new JsonReader(text, true);
		try {
			reader.read();
			return reader.commentRead ? null : strict;
		} catch (Wrong e) {
			return reader.commentRead ? new Problem(text, e.offset, e.getMessage()) : strict;
		}
	}

	/** Without spaces and comments out of the strings; the text must be valid */
	static String minify(String text) {
		StringBuilder out = new StringBuilder(text.length());
		int i = 0;
		while (i < text.length()) {
			char c = text.charAt(i);
			if (c == '"') {
				int end = i + 1;
				while (text.charAt(end) != '"') {
					end += text.charAt(end) == '\\' ? 2 : 1;
				}
				out.append(text, i, end + 1);
				i = end + 1;
			} else if (c == '/' && text.charAt(i + 1) == '/') {
				int end = text.indexOf('\n', i);
				i = end < 0 ? text.length() : end;
			} else if (c == '/') {
				i = text.indexOf("*/", i + 2) + 2;
			} else {
				if (!isSpace(c) && c != '\uFEFF') {
					if ((c == '}' || c == ']') && out.length() > 0 && out.charAt(out.length() - 1) == ',') {
						out.setLength(out.length() - 1); // last comma, only in jsonc
					}
					out.append(c);
				}
				i++;
			}
		}
		return out.toString();
	}

	private void read() {
		if (s.startsWith("\uFEFF")) {
			pos = 1;
		}
		skip();
		if (pos >= s.length()) {
			throw wrong(pos, "datacheck.empty");
		}
		value();
		while (!open.isEmpty()) {
			skip();
			char bracket = s.charAt(open.peek());
			char closing = bracket == '{' ? '}' : ']';
			if (pos >= s.length()) {
				throw new Wrong(open.peek(), I18n.fmt("datacheck.json.never_closed", String.valueOf(bracket)));
			}
			char c = s.charAt(pos);
			if (c == closing) {
				open.pop();
				pos++;
			} else if (c == ',') {
				int comma = pos++;
				skip();
				if (pos < s.length() && (s.charAt(pos) == '}' || s.charAt(pos) == ']')) {
					if (!relaxed) {
						throw wrong(comma, "datacheck.json.last_comma");
					}
				} else {
					item(bracket);
				}
			} else {
				throw new Wrong(pos, I18n.fmt("datacheck.json.expected_comma", String.valueOf(closing), shown()));
			}
		}
		skip();
		if (pos < s.length()) {
			throw new Wrong(pos, I18n.fmt("datacheck.json.after_end", shown()));
		}
	}

	private void item(char bracket) {
		if (bracket == '{') {
			if (pos >= s.length() || s.charAt(pos) != '"') {
				throw new Wrong(pos, I18n.fmt("datacheck.json.key", shown()));
			}
			string();
			skip();
			if (pos >= s.length() || s.charAt(pos) != ':') {
				throw new Wrong(pos, I18n.fmt("datacheck.json.colon", shown()));
			}
			pos++;
			skip();
		}
		value();
	}

	/** A value; of an object or a list only the start and the first item, read() goes on */
	private void value() {
		while (true) {
			if (pos >= s.length()) {
				throw new Wrong(pos, I18n.fmt("datacheck.json.value", shown()));
			}
			char c = s.charAt(pos);
			if (c == '"') {
				string();
				return;
			}
			if (c != '{' && c != '[') {
				literal();
				return;
			}
			open.push(pos++);
			skip();
			if (pos < s.length() && s.charAt(pos) == (c == '{' ? '}' : ']') || pos >= s.length()) {
				return; // empty, or never closed: read() sees it
			}
			if (c == '{') {
				item(c);
				return;
			}
		}
	}

	private void literal() {
		int start = pos;
		while (pos < s.length() && "{}[],:\"/".indexOf(s.charAt(pos)) < 0 && !Character.isWhitespace(s.charAt(pos))) {
			pos++;
		}
		String word = s.substring(start, pos);
		if (word.equals("true") || word.equals("false") || word.equals("null") || NUMBER.matcher(word).matches()) {
			return;
		}
		pos = start;
		if (word.startsWith("'")) {
			throw wrong(start, "datacheck.json.single_quotes");
		}
		if (word.isEmpty()) {
			throw new Wrong(start, I18n.fmt("datacheck.json.value", shown()));
		}
		boolean number = word.matches("[-+.]?\\d.*");
		throw new Wrong(start, I18n.fmt(number ? "datacheck.json.number" : "datacheck.json.word", word.length() > 30 ? word.substring(0, 30) + "..." : word));
	}

	private void string() {
		int start = pos++;
		while (true) {
			if (pos >= s.length() || s.charAt(pos) == '\n' || s.charAt(pos) == '\r') {
				throw wrong(start, "datacheck.json.string_not_closed");
			}
			char c = s.charAt(pos);
			if (c == '"') {
				pos++;
				return;
			}
			if (c < ' ') {
				throw wrong(pos, "datacheck.json.control");
			}
			if (c == '\\') {
				char next = pos + 1 < s.length() ? s.charAt(pos + 1) : ' ';
				boolean unicode = next == 'u' && pos + 6 <= s.length() && s.substring(pos + 2, pos + 6).matches("[0-9a-fA-F]{4}");
				if (!unicode && "\"\\/bfnrt".indexOf(next) < 0) {
					throw new Wrong(pos, I18n.fmt("datacheck.json.escape", "\\" + next));
				}
				pos += unicode ? 6 : 2;
			} else {
				pos++;
			}
		}
	}

	private static boolean isSpace(char c) {
		return c == ' ' || c == '\t' || c == '\n' || c == '\r';
	}

	private void skip() {
		while (pos < s.length()) {
			if (isSpace(s.charAt(pos))) {
				pos++;
			} else if (s.startsWith("//", pos) || s.startsWith("/*", pos)) {
				if (!relaxed) {
					throw wrong(pos, "datacheck.json.comment");
				}
				commentRead = true;
				boolean line = s.charAt(pos + 1) == '/';
				int end = s.indexOf(line ? "\n" : "*/", pos + 2);
				if (end < 0 && !line) {
					throw wrong(pos, "datacheck.json.comment_not_closed");
				}
				pos = end < 0 ? s.length() : end + (line ? 1 : 2);
			} else {
				return;
			}
		}
	}

	/** What is found where something else was expected */
	private String shown() {
		return pos >= s.length() ? I18n.t("datacheck.json.end") : "\u201c" + s.charAt(pos) + "\u201d";
	}

	private static Wrong wrong(int offset, String id) {
		return new Wrong(offset, I18n.t(id));
	}
}
