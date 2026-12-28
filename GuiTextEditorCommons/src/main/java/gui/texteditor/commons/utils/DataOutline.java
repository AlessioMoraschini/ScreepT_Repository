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
package gui.texteditor.commons.utils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.fife.ui.rsyntaxtextarea.SyntaxConstants;

import gui.texteditor.commons.utils.SymbolOutline.Kind;
import gui.texteditor.commons.utils.SymbolOutline.Symbol;

/** Structure of JSON (keys) and XML/HTML (elements), also when the text is not valid: it lists what it can read */
final class DataOutline {

	/** Deeper levels would only repeat the text */
	private static final int JSON_LEVELS = 3;
	private static final int XML_LEVELS = 4;

	private static final Pattern MARKUP = Pattern.compile("<!--.*?(?:-->|\\z)|<!\\[CDATA\\[.*?(?:\\]\\]>|\\z)|<\\?.*?(?:\\?>|\\z)|<(/?)([A-Za-z_][\\w:.-]*)((?:[^<>\"']|\"[^\"]*+\"|'[^']*+')*+)>", Pattern.DOTALL);
	private static final Pattern NAMING_ATTRIBUTE = Pattern.compile("\\b(id|name|key)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')", Pattern.CASE_INSENSITIVE);

	private static final Set<String> VOID_TAGS = new HashSet<String>(Arrays.asList(
			"area", "base", "br", "col", "embed", "hr", "img", "input", "link", "meta", "param", "source", "track", "wbr"));
	private static final Set<String> HTML_SECTIONS = new HashSet<String>(Arrays.asList(
			"head", "body", "header", "main", "nav", "section", "article", "aside", "footer", "form", "table", "script", "style", "template",
			"h1", "h2", "h3", "h4", "h5", "h6"));

	private DataOutline() {
	}

	static boolean supports(String syntax) {
		return isJson(syntax) || SyntaxConstants.SYNTAX_STYLE_XML.equals(syntax) || SyntaxConstants.SYNTAX_STYLE_HTML.equals(syntax);
	}

	private static boolean isJson(String syntax) {
		return SyntaxConstants.SYNTAX_STYLE_JSON.equals(syntax) || SyntaxConstants.SYNTAX_STYLE_JSON_WITH_COMMENTS.equals(syntax);
	}

	static List<Symbol> scan(String text, String syntax, int max) {
		return isJson(syntax) ? json(text, max) : markup(text, SyntaxConstants.SYNTAX_STYLE_HTML.equals(syntax), max);
	}

	private static List<Symbol> json(String text, int max) {
		List<Symbol> result = new ArrayList<Symbol>();
		int line = 0;
		int depth = 0;
		int length = text.length();
		for (int i = 0; i < length && result.size() < max; i++) {
			char c = text.charAt(i);
			if (c == '\n') {
				line++;
			} else if (c == '{' || c == '[') {
				depth++;
			} else if (c == '}' || c == ']') {
				depth = Math.max(0, depth - 1);
			} else if (c == '/' && i + 1 < length && text.charAt(i + 1) == '/') {
				int end = text.indexOf('\n', i);
				i = end < 0 ? length : end - 1;
			} else if (c == '"') {
				int end = i + 1;
				while (end < length && text.charAt(end) != '"' && text.charAt(end) != '\n') {
					end += text.charAt(end) == '\\' ? 2 : 1;
				}
				if (end >= length) {
					break;
				}
				if (text.charAt(end) == '\n') { // never closed: the line is lost, not the rest
					i = end - 1;
					continue;
				}
				int next = end + 1;
				while (next < length && (text.charAt(next) == ' ' || text.charAt(next) == '\t')) {
					next++;
				}
				if (depth > 0 && depth <= JSON_LEVELS && next < length && text.charAt(next) == ':') {
					String key = SymbolOutline.shorten(text.substring(i + 1, end));
					next++;
					while (next < length && Character.isWhitespace(text.charAt(next))) {
						next++;
					}
					boolean container = next < length && (text.charAt(next) == '{' || text.charAt(next) == '[');
					result.add(new Symbol(line, key, key, container ? Kind.TYPE : Kind.DATA, depth - 1));
				}
				i = end;
			}
		}
		return result;
	}

	private static List<Symbol> markup(String text, boolean html, int max) {
		List<Symbol> result = new ArrayList<Symbol>();
		Matcher m = MARKUP.matcher(text);
		int line = 0;
		int counted = 0;
		int depth = 0;
		int from = 0;
		while (result.size() < max && m.find(from)) {
			from = m.end();
			String tag = m.group(2);
			if (tag == null) {
				continue; // comment, CDATA or declaration
			}
			String lower = html ? tag.toLowerCase(Locale.ROOT) : tag;
			if (!m.group(1).isEmpty()) {
				if (!html || !VOID_TAGS.contains(lower)) {
					depth = Math.max(0, depth - 1);
				}
				continue;
			}
			while (counted < m.start()) {
				if (text.charAt(counted++) == '\n') {
					line++;
				}
			}
			Matcher naming = NAMING_ATTRIBUTE.matcher(m.group(3));
			String id = naming.find() ? (naming.group(2) != null ? naming.group(2) : naming.group(3)) : null;
			boolean shown = html ? HTML_SECTIONS.contains(lower) || (id != null && naming.group(1).equalsIgnoreCase("id")) : depth < XML_LEVELS;
			if (shown) {
				String label = SymbolOutline.shorten(id == null || id.isEmpty() ? tag : tag + "  " + id);
				result.add(new Symbol(line, label, label, depth == 0 ? Kind.TYPE : Kind.DATA, Math.min(depth, 12)));
			}
			boolean closed = m.group(3).endsWith("/") || (html && VOID_TAGS.contains(lower));
			if (html && !closed && (lower.equals("script") || lower.equals("style"))) {
				// what is inside is not markup
				Matcher end = Pattern.compile("</" + lower + "\\s*>", Pattern.CASE_INSENSITIVE).matcher(text);
				from = end.find(from) ? end.end() : text.length();
			} else if (!closed) {
				depth++;
			}
			if (from >= text.length()) {
				break;
			}
		}
		return result;
	}
}
