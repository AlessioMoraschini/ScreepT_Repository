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
package gui.texteditor.commons.utils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.fife.ui.rsyntaxtextarea.SyntaxConstants;

/**
 * Finds the functions, classes and titles of a text with line based patterns (no parser: fast and the same for every language,
 * it can miss unusual declarations or list a few false ones).
 */
public final class SymbolOutline {

	/** What a declaration is: it only decides how it is painted */
	public enum Kind {
		TYPE, FUNCTION, HEADING, DATA
	}

	/** A declaration found in the text */
	public static final class Symbol {
		/** 0 based line */
		public final int line;
		public final String label;
		/** The label without modifiers, return type and body: what the structure panel shows */
		public final String name;
		public final Kind kind;
		/** Nesting, 0 for the outer declarations */
		public final int level;

		Symbol(int line, String label, String name, Kind kind, int level) {
			this.line = line;
			this.label = label;
			this.name = name;
			this.kind = kind;
			this.level = level;
		}

		@Override
		public String toString() {
			return (line + 1) + "  " + label;
		}
	}

	private static final int MAX_LABEL = 110;
	private static final int MAX_SYMBOLS = 20000;
	/** Longer lines are data or minified code: no declaration to look for, and the patterns would be slow on them */
	private static final int MAX_LINE = 2000;
	private static final int MAX_LEVEL = 12;
	private static final int TAB_COLUMNS = 4;

	private static final String MODIFIERS = "(?:(?:public|private|protected|static|final|abstract|synchronized|native|default|override|virtual|inline|extern|async|unsafe|internal|sealed|partial|const|export|readonly)\\s+)*";

	/** Declarations of the C like languages: classes and methods/functions */
	private static final Pattern C_TYPE = Pattern.compile("^\\s*(?:@\\w+\\s+)*" + MODIFIERS + "(?:class|interface|enum|struct|record|trait|object|namespace|union)\\s+[\\w$]+.*$");
	private static final Pattern C_FUNCTION = Pattern.compile("^\\s*(?:@\\w+(?:\\([^)]*\\))?\\s+)*" + MODIFIERS + "(?:[\\w$<>\\[\\],.?:*&]+\\s+)+([\\w$~]+)\\s*\\([^;]*$");

	private static final Pattern JS = Pattern.compile("^\\s*(?:export\\s+)?(?:default\\s+)?(?:declare\\s+)?(?:abstract\\s+)?(?:async\\s+)?(?:function\\*?\\s+[\\w$]+|(?:class|interface|enum|namespace)\\s+[\\w$]+|(?:const|let|var)\\s+[\\w$]+\\s*=\\s*(?:async\\s*)?(?:function|\\([^)]*\\)\\s*=>|[\\w$]+\\s*=>)|(?:(?:public|private|protected|static|readonly|override|async|get|set)\\s+)*[\\w$]+\\s*\\([^)]*\\)\\s*(?::[^{=;]+)?\\{).*$");
	private static final Pattern FIRST_WORD = Pattern.compile("^\\s*([\\w$]+)");
	private static final Pattern LEADING_WORDS = Pattern.compile("^(?:(?:public|private|protected|static|final|abstract|synchronized|native|default|override|virtual|inline|extern|async|unsafe|internal|sealed|partial|const|let|var|export|declare|readonly|local|function\\*?|func|def|sub)\\s+|@\\w+(?:\\([^)]*\\))?\\s+)+");
	private static final Pattern TYPE_WORD = Pattern.compile("^(?:class|interface|enum|struct|record|trait|object|namespace|union|package|type)\\s.*", Pattern.CASE_INSENSITIVE);
	private static final Pattern PYTHON = Pattern.compile("^\\s*(?:async\\s+)?(?:def|class)\\s+\\w+.*$");
	private static final Pattern PHP = Pattern.compile("^\\s*(?:(?:public|private|protected|static|final|abstract)\\s+)*(?:function\\s+&?\\w+|class\\s+\\w+|interface\\s+\\w+|trait\\s+\\w+).*$");
	private static final Pattern GO = Pattern.compile("^(?:func|type)\\s+.*$");
	private static final Pattern LUA = Pattern.compile("^\\s*(?:local\\s+)?function\\s+[\\w.:]+.*$");
	private static final Pattern SQL = Pattern.compile("^\\s*create\\s+(?:or\\s+replace\\s+)?(?:function|procedure|package(?:\\s+body)?|trigger|view|table|type|index)\\s+.*$", Pattern.CASE_INSENSITIVE);
	private static final Pattern MARKDOWN = Pattern.compile("^#{1,6}\\s+\\S.*$");
	private static final Pattern BATCH = Pattern.compile("^:[\\w.-]+\\s*$");
	private static final Pattern SHELL = Pattern.compile("^\\s*(?:function\\s+[\\w.-]+|[\\w.-]+\\s*\\(\\s*\\))\\s*.*$");
	private static final Pattern INI = Pattern.compile("^\\s*\\[[^\\]]+\\]\\s*$");
	private static final Pattern PERL = Pattern.compile("^\\s*(?:sub|package)\\s+[\\w:]+.*$");
	private static final Pattern CSS = Pattern.compile("^[^\\s@/*][^{;]*\\{\\s*$");
	private static final Pattern LISP = Pattern.compile("^\\s*\\((?:defun|defmacro|defn|def|defvar|defparameter|defclass)\\s+.*$");
	private static final Pattern LATEX = Pattern.compile("^\\s*\\\\(?:part|chapter|section|subsection|subsubsection)\\*?\\{.*$");

	private static final Set<String> NOT_A_NAME = new HashSet<String>(Arrays.asList(
			"if", "for", "while", "switch", "catch", "return", "else", "new", "throw", "case", "do", "try", "synchronized", "sizeof", "typeof", "await", "yield", "delete", "using", "lock", "foreach"));
	private static final Set<String> NOT_A_TYPE = new HashSet<String>(Arrays.asList(
			"return", "else", "new", "throw", "case", "goto", "delete", "await", "yield", "typeof", "in", "of", "and", "or", "not"));

	private SymbolOutline() {
	}

	/** True when the type of text is one we know how to read */
	public static boolean supports(String syntax) {
		return patternOf(syntax) != null || isCLike(syntax) || DataOutline.supports(syntax);
	}

	public static List<Symbol> scan(String text, String syntax) {
		List<Symbol> result = new ArrayList<Symbol>();
		if (text == null || text.isEmpty()) {
			return result;
		}
		if (DataOutline.supports(syntax)) {
			return DataOutline.scan(text, syntax, MAX_SYMBOLS);
		}
		boolean cLike = isCLike(syntax);
		Pattern single = patternOf(syntax);
		Levels levels = new Levels();
		boolean js = single == JS;
		if (!cLike && single == null) {
			return result;
		}
		int line = 0;
		int start = 0;
		int length = text.length();
		boolean inBlockComment = false;
		while (start <= length && result.size() < MAX_SYMBOLS) {
			int end = text.indexOf('\n', start);
			if (end < 0) {
				end = length;
			}
			String raw = text.substring(start, end);
			if (raw.endsWith("\r")) {
				raw = raw.substring(0, raw.length() - 1);
			}
			if (cLike) {
				String trimmed = raw.trim();
				if (inBlockComment) {
					if (trimmed.contains("*/")) {
						inBlockComment = false;
					}
				} else if (trimmed.startsWith("/*") && !trimmed.contains("*/")) {
					inBlockComment = true;
				} else if (raw.length() <= MAX_LINE && matchesCLike(raw, trimmed)) {
					result.add(symbol(line, raw, trimmed, levels));
				}
			} else if (raw.length() <= MAX_LINE && single.matcher(raw).matches() && !(js && startsWithKeyword(raw))) {
				result.add(symbol(line, raw, raw.trim(), levels));
			}
			line++;
			start = end + 1;
		}
		return result;
	}

	/** "if (a) {" looks like a method of a class */
	private static boolean startsWithKeyword(String raw) {
		Matcher m = FIRST_WORD.matcher(raw);
		return m.find() && NOT_A_NAME.contains(m.group(1));
	}

	private static Symbol symbol(int line, String raw, String trimmed, Levels levels) {
		String label = shorten(trimmed);
		int hashes = 0;
		while (hashes < trimmed.length() && trimmed.charAt(hashes) == '#') {
			hashes++;
		}
		if (hashes > 0) {
			return new Symbol(line, label, label.substring(Math.min(hashes, label.length())).trim(), Kind.HEADING, levels.of(hashes));
		}
		String name = LEADING_WORDS.matcher(label).replaceFirst("");
		int level = levels.of(columns(raw));
		if (TYPE_WORD.matcher(name).matches()) {
			return new Symbol(line, label, name.replaceFirst("\\s+(?:extends|implements|throws)\\s.*$", ""), Kind.TYPE, level);
		}
		int open = name.indexOf('(');
		if (open > 0) {
			// "Map<String, Integer> find(int a)": the last word before the arguments is the name, unless it is an assignment
			String before = name.substring(0, open).trim();
			int space = before.indexOf('=') >= 0 ? -1 : before.lastIndexOf(' ');
			int close = name.indexOf(')', open);
			name = before.indexOf('=') >= 0 ? before.substring(0, before.indexOf('=')).trim()
					: before.substring(space + 1) + (close > 0 ? name.substring(open, close + 1) : name.substring(open));
			return new Symbol(line, label, name, Kind.FUNCTION, level);
		}
		return new Symbol(line, label, name, label.startsWith("\\") || label.startsWith("[") ? Kind.HEADING : Kind.FUNCTION, level);
	}

	private static int columns(String raw) {
		int columns = 0;
		for (int i = 0; i < raw.length(); i++) {
			char c = raw.charAt(i);
			if (c == '\t') {
				columns += TAB_COLUMNS;
			} else if (c == ' ') {
				columns++;
			} else {
				break;
			}
		}
		return columns;
	}

	/** Nesting from the indentation: a declaration is inside the last one that starts more to the left */
	private static final class Levels {
		private final java.util.ArrayDeque<Integer> open = new java.util.ArrayDeque<Integer>();

		int of(int depth) {
			while (!open.isEmpty() && open.peek() >= depth) {
				open.pop();
			}
			int level = Math.min(open.size(), MAX_LEVEL);
			open.push(depth);
			return level;
		}
	}

	private static boolean matchesCLike(String raw, String trimmed) {
		if (trimmed.isEmpty() || trimmed.startsWith("//") || trimmed.startsWith("*") || trimmed.startsWith("#") || trimmed.endsWith(";")) {
			return false;
		}
		if (C_TYPE.matcher(raw).matches()) {
			return true;
		}
		// "String name() { return name; }": only the declaration is looked at, not its body
		int body = raw.indexOf('{', raw.indexOf(')') + 1);
		String declaration = body > 0 && trimmed.endsWith("}") ? raw.substring(0, body) : raw;
		Matcher m = C_FUNCTION.matcher(declaration);
		if (!m.matches()) {
			return false;
		}
		if (NOT_A_NAME.contains(m.group(1))) {
			return false;
		}
		String firstToken = trimmed.split("\\s+", 2)[0];
		return !NOT_A_TYPE.contains(firstToken) && !declaration.contains("=");
	}

	static String shorten(String label) {
		String clean = label.replace('\t', ' ');
		if (clean.endsWith("{")) {
			clean = clean.substring(0, clean.length() - 1).trim();
		}
		return clean.length() > MAX_LABEL ? clean.substring(0, MAX_LABEL) + "..." : clean;
	}

	private static boolean isCLike(String syntax) {
		return SyntaxConstants.SYNTAX_STYLE_JAVA.equals(syntax) || SyntaxConstants.SYNTAX_STYLE_C.equals(syntax)
				|| SyntaxConstants.SYNTAX_STYLE_CPLUSPLUS.equals(syntax) || SyntaxConstants.SYNTAX_STYLE_CSHARP.equals(syntax)
				|| SyntaxConstants.SYNTAX_STYLE_GROOVY.equals(syntax) || SyntaxConstants.SYNTAX_STYLE_SCALA.equals(syntax)
				|| SyntaxConstants.SYNTAX_STYLE_D.equals(syntax) || SyntaxConstants.SYNTAX_STYLE_JSP.equals(syntax);
	}

	private static Pattern patternOf(String syntax) {
		if (syntax == null) {
			return null;
		}
		switch (syntax) {
			case SyntaxConstants.SYNTAX_STYLE_JAVASCRIPT:
			case SyntaxConstants.SYNTAX_STYLE_TYPESCRIPT:
				return JS;
			case SyntaxConstants.SYNTAX_STYLE_PYTHON:
				return PYTHON;
			case SyntaxConstants.SYNTAX_STYLE_PHP:
				return PHP;
			case SyntaxConstants.SYNTAX_STYLE_GO:
				return GO;
			case SyntaxConstants.SYNTAX_STYLE_LUA:
				return LUA;
			case SyntaxConstants.SYNTAX_STYLE_SQL:
				return SQL;
			case SyntaxConstants.SYNTAX_STYLE_MARKDOWN:
				return MARKDOWN;
			case SyntaxConstants.SYNTAX_STYLE_WINDOWS_BATCH:
				return BATCH;
			case SyntaxConstants.SYNTAX_STYLE_UNIX_SHELL:
				return SHELL;
			case SyntaxConstants.SYNTAX_STYLE_INI:
				return INI;
			case SyntaxConstants.SYNTAX_STYLE_PERL:
				return PERL;
			case SyntaxConstants.SYNTAX_STYLE_CSS:
				return CSS;
			case SyntaxConstants.SYNTAX_STYLE_LISP:
			case SyntaxConstants.SYNTAX_STYLE_CLOJURE:
				return LISP;
			case SyntaxConstants.SYNTAX_STYLE_LATEX:
				return LATEX;
			default:
				return null;
		}
	}
}
