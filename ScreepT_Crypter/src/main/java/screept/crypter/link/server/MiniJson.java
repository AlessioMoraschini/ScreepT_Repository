/**
 *
 * =========================================================================================
 *  Copyright (C) 2019-2020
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
package screept.crypter.link.server;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The little JSON the server protocol needs, without a library: objects become {@code Map<String,Object>}, arrays
 * {@code List<Object>}, numbers {@code Long} (or {@code Double}), plus String, Boolean and null. {@link #quote} writes a
 * string with everything outside plain ASCII escaped, so the text reaches the server byte for byte.
 */
final class MiniJson {

	private static final int MAX_DEPTH = 16;

	private final String s;
	private int pos;
	private int escape;

	private MiniJson(String s) {
		this.s = s;
		this.escape = s.indexOf('\\');
	}

	static Object parse(String text) throws IOException {
		MiniJson p = new MiniJson(text);
		p.skip();
		Object value = p.value(0);
		p.skip();
		if (p.pos != text.length()) {
			throw new IOException("Bad JSON: trailing data");
		}
		return value;
	}

	@SuppressWarnings("unchecked")
	static Map<String, Object> parseObject(String text) throws IOException {
		Object o = parse(text);
		if (!(o instanceof Map)) {
			throw new IOException("Bad JSON: an object was expected");
		}
		return (Map<String, Object>) o;
	}

	static String quote(String text) {
		StringBuilder b = new StringBuilder(text.length() + 2).append('"');
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			switch (c) {
			case '"':
				b.append("\\\"");
				break;
			case '\\':
				b.append("\\\\");
				break;
			case '\n':
				b.append("\\n");
				break;
			case '\r':
				b.append("\\r");
				break;
			case '\t':
				b.append("\\t");
				break;
			default:
				if (c < 0x20 || c > 0x7e) {
					b.append(String.format("\\u%04x", (int) c));
				} else {
					b.append(c);
				}
			}
		}
		return b.append('"').toString();
	}

	private void skip() {
		while (pos < s.length() && " \t\r\n".indexOf(s.charAt(pos)) >= 0) {
			pos++;
		}
	}

	private IOException bad(String why) {
		return new IOException("Bad JSON at " + pos + ": " + why);
	}

	private Object value(int depth) throws IOException {
		if (depth > MAX_DEPTH) {
			throw bad("too deep");
		}
		if (pos >= s.length()) {
			throw bad("unexpected end");
		}
		char c = s.charAt(pos);
		if (c == '{') {
			return object(depth);
		}
		if (c == '[') {
			return array(depth);
		}
		if (c == '"') {
			return string();
		}
		if (s.startsWith("true", pos)) {
			pos += 4;
			return Boolean.TRUE;
		}
		if (s.startsWith("false", pos)) {
			pos += 5;
			return Boolean.FALSE;
		}
		if (s.startsWith("null", pos)) {
			pos += 4;
			return null;
		}
		return number();
	}

	private Map<String, Object> object(int depth) throws IOException {
		Map<String, Object> map = new LinkedHashMap<String, Object>();
		pos++;
		skip();
		if (pos < s.length() && s.charAt(pos) == '}') {
			pos++;
			return map;
		}
		while (true) {
			skip();
			if (pos >= s.length() || s.charAt(pos) != '"') {
				throw bad("a key was expected");
			}
			String key = string();
			skip();
			if (pos >= s.length() || s.charAt(pos) != ':') {
				throw bad("':' was expected");
			}
			pos++;
			skip();
			map.put(key, value(depth + 1));
			skip();
			if (pos >= s.length()) {
				throw bad("unexpected end");
			}
			char c = s.charAt(pos++);
			if (c == '}') {
				return map;
			}
			if (c != ',') {
				throw bad("',' or '}' was expected");
			}
		}
	}

	private List<Object> array(int depth) throws IOException {
		List<Object> list = new ArrayList<Object>();
		pos++;
		skip();
		if (pos < s.length() && s.charAt(pos) == ']') {
			pos++;
			return list;
		}
		while (true) {
			skip();
			list.add(value(depth + 1));
			skip();
			if (pos >= s.length()) {
				throw bad("unexpected end");
			}
			char c = s.charAt(pos++);
			if (c == ']') {
				return list;
			}
			if (c != ',') {
				throw bad("',' or ']' was expected");
			}
		}
	}

	/** Where the next backslash is, looked for once: a file in an answer has none, and it is read in one go */
	private int nextEscape() {
		if (escape >= 0 && escape < pos) {
			escape = s.indexOf('\\', pos);
		}
		return escape;
	}

	private String string() throws IOException {
		pos++;
		int quote = s.indexOf('"', pos);
		int slash = nextEscape();
		if (quote >= 0 && (slash < 0 || slash > quote)) {
			String plain = s.substring(pos, quote);
			pos = quote + 1;
			return plain;
		}
		StringBuilder b = new StringBuilder();
		while (true) {
			if (pos >= s.length()) {
				throw bad("unterminated string");
			}
			char c = s.charAt(pos++);
			if (c == '"') {
				return b.toString();
			}
			if (c != '\\') {
				b.append(c);
				continue;
			}
			if (pos >= s.length()) {
				throw bad("unterminated escape");
			}
			char e = s.charAt(pos++);
			switch (e) {
			case '"':
			case '\\':
			case '/':
				b.append(e);
				break;
			case 'b':
				b.append('\b');
				break;
			case 'f':
				b.append('\f');
				break;
			case 'n':
				b.append('\n');
				break;
			case 'r':
				b.append('\r');
				break;
			case 't':
				b.append('\t');
				break;
			case 'u':
				if (pos + 4 > s.length()) {
					throw bad("short \\u escape");
				}
				try {
					b.append((char) Integer.parseInt(s.substring(pos, pos + 4), 16));
				} catch (NumberFormatException ex) {
					throw bad("bad \\u escape");
				}
				pos += 4;
				break;
			default:
				throw bad("bad escape");
			}
		}
	}

	private Object number() throws IOException {
		int start = pos;
		while (pos < s.length() && "+-0123456789.eE".indexOf(s.charAt(pos)) >= 0) {
			pos++;
		}
		String n = s.substring(start, pos);
		if (n.isEmpty()) {
			throw bad("a value was expected");
		}
		try {
			if (n.indexOf('.') >= 0 || n.indexOf('e') >= 0 || n.indexOf('E') >= 0) {
				return Double.valueOf(n);
			}
			return Long.valueOf(n);
		} catch (NumberFormatException e) {
			throw bad("bad number");
		}
	}
}
