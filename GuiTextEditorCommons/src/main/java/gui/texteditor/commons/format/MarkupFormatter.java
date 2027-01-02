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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class MarkupFormatter {
	private static final Set<String> VOID = new HashSet<String>(Arrays.asList("area", "base", "br", "col", "embed", "hr", "img",
			"input", "link", "meta", "param", "source", "track", "wbr", "!doctype"));
	private static final Set<String> BLOCK = new HashSet<String>(Arrays.asList("html", "head", "body", "div", "p", "ul", "ol", "li",
			"table", "thead", "tbody", "tfoot", "tr", "td", "th", "section", "header", "footer", "nav", "main", "article", "aside",
			"form", "fieldset", "select", "option", "h1", "h2", "h3", "h4", "h5", "h6", "meta", "link", "title", "script", "style",
			"br", "hr", "blockquote", "figure", "dl", "dt", "dd", "pre", "textarea", "iframe", "canvas", "video", "audio", "noscript"));
	/** Content kept as written (whitespace matters) */
	private static final Set<String> RAW = new HashSet<String>(Arrays.asList("pre", "textarea"));
	/** Content formatted as code */
	private static final Set<String> CODE = new HashSet<String>(Arrays.asList("script", "style"));

	private static final Pattern PRESERVE = Pattern.compile("\\sxml:space\\s*=\\s*[\"']preserve[\"']");

	/** A tag, a comment, a declaration or a piece of text */
	static final class Token {
		final String text;
		final boolean tag;
		Token(String text, boolean tag) {
			this.text = text;
			this.tag = tag;
		}
		String name() {
			String body = text.startsWith("</") ? text.substring(2) : text.substring(1);
			int end = 0;
			while (end < body.length() && !Character.isWhitespace(body.charAt(end)) && body.charAt(end) != '>' && body.charAt(end) != '/') {
				end++;
			}
			return body.substring(0, end).toLowerCase(Locale.ROOT);
		}
		boolean closing() {
			return text.startsWith("</");
		}
		boolean selfClosing() {
			return text.endsWith("/>") || text.startsWith("<!") || text.startsWith("<?") || text.startsWith("<%");
		}
	}

	static List<Token> tokens(String s) {
		return tokens(s, false);
	}

	/** In a page also the JSP blocks, and the content of script, style, pre and textarea, which is not markup */
	private static List<Token> tokens(String s, boolean html) {
		List<Token> tokens = new ArrayList<Token>();
		int i = 0;
		while (i < s.length()) {
			if (s.charAt(i) != '<' || html && i + 1 < s.length() && " =\t\n<0123456789".indexOf(s.charAt(i + 1)) >= 0) {
				int next = s.indexOf('<', i + 1);
				next = next < 0 ? s.length() : next;
				tokens.add(new Token(s.substring(i, next), false));
				i = next;
				continue;
			}
			int end;
			if (s.startsWith("<!--", i)) {
				end = endOf(s, "-->", i);
			} else if (s.startsWith("<![CDATA[", i)) {
				end = endOf(s, "]]>", i);
			} else if (html && s.startsWith("<%", i)) {
				end = endOf(s, "%>", i);
			} else if (s.startsWith("<?", i)) {
				end = endOf(s, "?>", i);
			} else {
				end = i + 1;
				char quote = 0;
				while (end < s.length() && (quote != 0 || s.charAt(end) != '>')) {
					if (html && s.startsWith("<%", end)) {
						end = endOf(s, "%>", end); // a JSP value inside the tag
						continue;
					}
					char c = s.charAt(end);
					quote = quote == 0 && (c == '"' || c == '\'') ? c : (c == quote ? 0 : quote);
					end++;
				}
				end = Math.min(s.length(), end + 1);
			}
			Token token = new Token(s.substring(i, end), true);
			tokens.add(token);
			i = end;
			if (html && !token.closing() && !token.selfClosing() && (RAW.contains(token.name()) || CODE.contains(token.name()))) {
				Matcher close = Pattern.compile("</" + token.name() + "[\\s>]", Pattern.CASE_INSENSITIVE).matcher(s);
				int to = close.find(i) ? close.start() : s.length();
				if (to > i) {
					tokens.add(new Token(s.substring(i, to), false));
				}
				i = to;
			}
		}
		return tokens;
	}

	private static int endOf(String s, String marker, int from) {
		int end = s.indexOf(marker, from);
		return end < 0 ? s.length() : end + marker.length();
	}

	/**
	 * For each opening tag whose content must stay as written (it has some text, or xml:space="preserve") the position of its closing
	 * tag, else 0. Null when a text is not inside a complete element (tags that do not match, a part of a document selected):
	 * nobody can say where it belongs, and moving it could change it.
	 */
	private static int[] untouchable(List<Token> tokens) {
		int[] closing = new int[tokens.size()];
		int[] open = new int[tokens.size() + 1];
		boolean[] text = new boolean[tokens.size() + 1];
		boolean[] data = new boolean[tokens.size() + 1];
		boolean[] elements = new boolean[tokens.size() + 1];
		int depth = 0;
		for (int i = 0; i < tokens.size(); i++) {
			Token t = tokens.get(i);
			if (!t.tag) {
				text[depth] |= !t.text.trim().isEmpty();
			} else if (t.text.startsWith("<![CDATA[")) {
				data[depth] = true;
			} else if (t.closing()) {
				if (depth == 0) {
					continue; // opened before the selected part
				}
				Token opening = tokens.get(open[depth]);
				if (!opening.name().equals(t.name())) {
					return null;
				}
				if (text[depth] || data[depth] && !elements[depth] || PRESERVE.matcher(opening.text).find()) {
					closing[open[depth]] = i;
				}
				depth--;
			} else if (!t.text.startsWith("<!") && !t.text.startsWith("<?")) {
				elements[depth] = true;
				if (!t.selfClosing()) {
					open[++depth] = i;
					text[depth] = false;
					data[depth] = false;
					elements[depth] = false;
				}
			}
		}
		for (; depth >= 0; depth--) {
			if (text[depth]) {
				return null;
			}
		}
		return closing;
	}

	/** One element per line, the ones with a text as they are written; null when the text must stay as it is. An item can have several lines */
	static List<String> xml(String source, String indent) {
		List<Token> tokens = tokens(source);
		int[] untouchable = untouchable(tokens);
		if (untouchable == null) {
			return null;
		}
		List<String> out = new ArrayList<String>();
		int depth = 0;
		for (int i = 0; i < tokens.size(); i++) {
			Token t = tokens.get(i);
			if (!t.tag) {
				continue; // only spaces between the tags
			} else if (t.closing()) {
				depth = Math.max(0, depth - 1);
				out.add(repeat(indent, depth) + t.text);
			} else if (t.text.startsWith("<![CDATA[")) {
				out.add(repeat(indent, depth) + t.text); // character data stays as written
			} else if (t.selfClosing() || t.text.startsWith("<!--")) {
				addMultiline(out, repeat(indent, depth), t.text);
			} else if (untouchable[i] > 0) {
				StringBuilder asWritten = new StringBuilder(repeat(indent, depth));
				for (int last = untouchable[i]; i < last; i++) {
					asWritten.append(tokens.get(i).text);
				}
				out.add(asWritten.append(tokens.get(i).text).toString());
			} else if (i + 2 < tokens.size() && !tokens.get(i + 1).tag && tokens.get(i + 2).closing() && tokens.get(i + 1).text.indexOf('\n') < 0) {
				out.add(repeat(indent, depth) + t.text + tokens.get(i + 1).text + tokens.get(i + 2).text); // its spaces are part of the value
				i += 2;
			} else if (i + 1 < tokens.size() && tokens.get(i + 1).closing()) {
				out.add(repeat(indent, depth) + t.text + tokens.get(i + 1).text);
				i++;
			} else {
				out.add(repeat(indent, depth) + t.text);
				depth++;
			}
		}
		return out;
	}

	/** Without the spaces between the elements; the ones that are part of a value stay. Null when the text must stay as it is */
	static String xmlMinified(String source) {
		List<Token> tokens = tokens(source);
		int[] untouchable = untouchable(tokens);
		if (untouchable == null) {
			return null;
		}
		StringBuilder out = new StringBuilder(source.length());
		for (int i = 0; i < tokens.size(); i++) {
			Token t = tokens.get(i);
			if (untouchable[i] > 0) {
				for (int last = untouchable[i]; i < last; i++) {
					out.append(tokens.get(i).text);
				}
				out.append(tokens.get(i).text);
			} else if (t.tag) {
				out.append(t.text);
			} else if (i > 0 && i + 1 < tokens.size() && tokens.get(i + 1).closing() && !tokens.get(i - 1).closing()
					&& !tokens.get(i - 1).selfClosing() && !tokens.get(i - 1).text.startsWith("<!")) {
				out.append(t.text); // the whole content of an element, also when it is only spaces
			}
		}
		return out.toString();
	}

	private static void addMultiline(List<String> out, String prefix, String text) {
		String[] lines = text.split("\n");
		out.add(prefix + lines[0].trim());
		for (int k = 1; k < lines.length; k++) {
			out.add(prefix + lines[k].trim());
		}
	}

	/** Block tags on their own lines, indentation from the tags; inline content flows as written */
	static List<String> html(String source, String indent) {
		List<Token> tokens = tokens(source, true);
		List<String> out = new ArrayList<String>();
		StringBuilder line = new StringBuilder();
		int depth = 0;
		int lineDepth = 0;
		for (int i = 0; i < tokens.size(); i++) {
			Token t = tokens.get(i);
			String name = t.tag ? t.name() : "";
			boolean block = t.tag && BLOCK.contains(name);
			if (t.tag && !t.closing() && (RAW.contains(name) || CODE.contains(name))) {
				// the element with its content, up to its closing tag
				int close = i + 1;
				StringBuilder content = new StringBuilder();
				while (close < tokens.size() && !(tokens.get(close).closing() && tokens.get(close).name().equals(name))) {
					content.append(tokens.get(close).text);
					close++;
				}
				flush(out, line, indent, lineDepth);
				String prefix = repeat(indent, depth);
				if (RAW.contains(name)) {
					out.add(prefix + t.text + content + (close < tokens.size() ? tokens.get(close).text : ""));
				} else {
					out.add(prefix + t.text);
					String code = content.toString().trim();
					if (!code.isEmpty()) {
						for (String codeLine : CodeFormatter.lines(code, name.equals("style") ? "css" : "js", indent)) {
							out.add(CodeFormatter.indented(codeLine, prefix + indent));
						}
					}
					if (close < tokens.size()) {
						out.add(prefix + tokens.get(close).text);
					}
				}
				i = close;
				lineDepth = depth;
				continue;
			}
			if (!t.tag) {
				String[] parts = t.text.split("\n", -1);
				for (int k = 0; k < parts.length; k++) {
					if (k > 0) {
						flush(out, line, indent, lineDepth);
						lineDepth = depth;
					}
					String part = collapse(parts[k]);
					if (line.length() == 0) {
						part = part.replaceAll("^ ", ""); // the spaces between words and inline tags stay
						lineDepth = depth;
					}
					line.append(part);
				}
				continue;
			}
			if (block || t.text.startsWith("<!--") || t.text.startsWith("<!")) {
				flush(out, line, indent, lineDepth);
			}
			if (t.closing()) {
				if (!VOID.contains(name)) {
					depth = Math.max(0, depth - 1);
				}
				if (line.length() == 0) {
					lineDepth = depth;
				}
				line.append(t.text);
			} else {
				if (line.length() == 0) {
					lineDepth = depth;
				}
				line.append(t.text);
				if (!t.selfClosing() && !VOID.contains(name)) {
					depth++;
				}
			}
			if (block) {
				// a block opening followed by its own short text and closing stays on one line
				boolean inlinePair = !t.closing() && i + 2 < tokens.size() && !tokens.get(i + 1).tag
						&& tokens.get(i + 1).text.indexOf('\n') < 0 && tokens.get(i + 2).closing() && tokens.get(i + 2).name().equals(name);
				if (inlinePair) {
					line.append(tokens.get(i + 1).text.trim()).append(tokens.get(i + 2).text);
					depth--;
					i += 2;
				}
				flush(out, line, indent, lineDepth);
			}
		}
		flush(out, line, indent, lineDepth);
		return out;
	}

	private static String collapse(String text) {
		return text.replaceAll("[ \t]+", " ");
	}

	private static void flush(List<String> out, StringBuilder line, String indent, int depth) {
		String text = line.toString().trim();
		if (!text.isEmpty()) {
			out.add(repeat(indent, depth) + text);
		}
		line.setLength(0);
	}
}
