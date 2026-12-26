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



/** Strict JSON pretty printer; null when the text is not JSON (comments, trailing commas, JS objects...) */
final class JsonPrinter {
	private final String s;
	private final String indent;
	private int pos;
	private final StringBuilder out = new StringBuilder();

	private JsonPrinter(String s, String indent) {
		this.s = s;
		this.indent = indent;
	}

	static String print(String text, String indent) {
		JsonPrinter p = new JsonPrinter(text, indent);
		try {
			p.skipSpace();
			if (p.pos >= text.length()) {
				return null;
			}
			p.value(0);
			p.skipSpace();
			return p.pos == text.length() ? p.out.append('\n').toString() : null;
		} catch (RuntimeException | StackOverflowError e) { // not valid, or thousands of levels: the text stays as it is
			return null;
		}
	}

	private void value(int depth) {
		skipSpace();
		char c = s.charAt(pos);
		if (c == '{' || c == '[') {
			container(depth, c, c == '{' ? '}' : ']');
		} else if (c == '"') {
			out.append(string());
		} else {
			int start = pos;
			while (pos < s.length() && "{}[],: \t\r\n".indexOf(s.charAt(pos)) < 0) {
				pos++;
			}
			String literal = s.substring(start, pos);
			if (!literal.matches("true|false|null|-?(0|[1-9]\\d*)(\\.\\d+)?([eE][+-]?\\d+)?")) {
				throw new IllegalArgumentException(literal);
			}
			out.append(literal);
		}
	}

	private void container(int depth, char openChar, char closeChar) {
		pos++;
		skipSpace();
		out.append(openChar);
		if (s.charAt(pos) == closeChar) {
			pos++;
			out.append(closeChar);
			return;
		}
		while (true) {
			out.append('\n').append(repeat(indent, depth + 1));
			if (openChar == '{') {
				skipSpace();
				if (s.charAt(pos) != '"') {
					throw new IllegalArgumentException("key");
				}
				out.append(string());
				skipSpace();
				expect(':');
				out.append(": ");
			}
			value(depth + 1);
			skipSpace();
			if (s.charAt(pos) == ',') {
				pos++;
				out.append(',');
				continue;
			}
			expect(closeChar);
			out.append('\n').append(repeat(indent, depth)).append(closeChar);
			return;
		}
	}

	private String string() {
		int start = pos++;
		while (s.charAt(pos) != '"') {
			pos += s.charAt(pos) == '\\' ? 2 : 1;
		}
		pos++;
		return s.substring(start, pos);
	}

	private void expect(char c) {
		if (s.charAt(pos) != c) {
			throw new IllegalArgumentException("expected " + c);
		}
		pos++;
	}

	private void skipSpace() {
		while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) {
			pos++;
		}
	}
}
