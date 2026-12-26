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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Formatter of the file editor for every language ScreepT highlights, with no library.
 * <ul>
 * <li>brace languages (Java, C family, JS/TS, CSS, Go, PHP...) and Lisp: indentation from the brackets, case labels,
 * braceless if/for/while, operator continuation lines; strings, comments and multi-line strings never touched;</li>
 * <li>JSON: pretty printed (one value per line), re-indented as a brace language when it is not strict JSON;</li>
 * <li>XML family: pretty printed, one element per line, short text elements on one line;</li>
 * <li>HTML/JSP: block tags on their own lines, indentation from the tags; pre/textarea untouched, script/style
 * formatted as code;</li>
 * <li>SQL and PL/SQL: one clause per line, AND/OR and the select list indented, sub-queries nested, blocks indented;</li>
 * <li>keyword languages (Lua, Bash, Batch, Visual Basic, Delphi): indentation from their block words;</li>
 * <li>indentation-sensitive or free text (Python, YAML, Markdown, properties...): only the cleanup.</li>
 * </ul>
 * Every language gets the cleanup: no trailing spaces or tabs, at most one blank line in a row, no blank lines at the start.
 */
public final class CodeFormatter {

	/** How a language is formatted */
	public enum Family {
		BRACES, JSON, XML, HTML, SQL, KEYWORDS, PLAIN
	}

	private CodeFormatter() {
	}

	// ------------------------------------------------------------------ entry points

	/** The family of an extension ("java", ".java", "Java"...); unknown ones get the cleanup only */
	public static Family familyOf(String extension) {
		String ext = normalize(extension);
		switch (ext) {
		case "java": case "c": case "h": case "cpp": case "cs": case "css": case "d": case "go": case "groovy": case "js":
		case "ts": case "php": case "pl": case "scala": case "kt": case "rs": case "swift": case "clj": case "lisp":
		case "jsonc":
			return Family.BRACES;
		case "json":
			return Family.JSON;
		case "xml": case "xsd": case "wsdl": case "dtd": case "svg": case "xsl": case "pom":
			return Family.XML;
		case "html": case "htm": case "jsp": case "xhtml":
			return Family.HTML;
		case "sql":
			return Family.SQL;
		case "lua": case "sh": case "bat": case "cmd": case "vb": case "dpr": case "pas":
			return Family.KEYWORDS;
		default:
			return Family.PLAIN;
		}
	}

	/**
	 * Formats a whole text.
	 * @param extension language of the text (file extension)
	 * @param indent    one level of indentation: a tab or some spaces
	 */
	public static String format(String text, String extension, String indent) {
		String ext = normalize(extension);
		String source = text.replace("\r\n", "\n").replace('\r', '\n');
		List<String> lines;
		switch (familyOf(ext)) {
		case BRACES:
			lines = new BraceIndenter(ext, indent).indent(split(source));
			break;
		case JSON:
			String pretty = JsonPrinter.print(source, indent);
			lines = pretty != null ? split(pretty) : new BraceIndenter("jsonc", indent).indent(split(source));
			break;
		case XML:
			lines = MarkupFormatter.xml(source, indent);
			if (lines == null) {
				return source;
			}
			break;
		case HTML:
			lines = MarkupFormatter.html(source, indent);
			break;
		case SQL:
			lines = SqlFormatter.format(source, indent);
			break;
		case KEYWORDS:
			lines = new KeywordIndenter(ext, indent).indent(split(source));
			break;
		default:
			lines = split(source);
		}
		return cleanup(lines, ext.equals("md"), source.endsWith("\n"));
	}

	/**
	 * Formats only some whole lines of a text (the selection): the block keeps the indentation of its first line.
	 * @return the formatted lines, to put in place of the original ones
	 */
	public static String formatBlock(String block, String extension, String indent) {
		String source = block.replace("\r\n", "\n");
		String base = "";
		for (String line : split(source)) {
			if (!line.trim().isEmpty()) {
				base = line.substring(0, line.length() - line.replaceAll("^[ \t]+", "").length());
				break;
			}
		}
		if (familyOf(normalize(extension)) == Family.XML) {
			// the indentation goes before the elements, never inside a text on several lines
			List<String> lines = MarkupFormatter.xml(source, indent);
			if (lines == null) {
				return source;
			}
			for (int i = 0; i < lines.size(); i++) {
				lines.set(i, base + lines.get(i));
			}
			return cleanup(lines, false, source.endsWith("\n"));
		}
		String formatted = format(source, extension, indent);
		if (base.isEmpty() || familyOf(extension) == Family.PLAIN) {
			return formatted;
		}
		StringBuilder out = new StringBuilder();
		for (String line : split(formatted)) {
			if (out.length() > 0) {
				out.append('\n');
			}
			out.append(line.isEmpty() ? line : base + line);
		}
		if (formatted.endsWith("\n")) {
			out.append('\n');
		}
		return out.toString();
	}

	// ------------------------------------------------------------------ helpers

	private static String normalize(String extension) {
		String ext = extension == null ? "" : extension.trim().toLowerCase(Locale.ROOT);
		return ext.startsWith(".") ? ext.substring(1) : ext;
	}

	static List<String> split(String text) {
		List<String> lines = new ArrayList<String>(Arrays.asList(text.split("\n", -1)));
		if (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) {
			lines.remove(lines.size() - 1);
		}
		return lines;
	}

	static String repeat(String indent, int times) {
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < times; i++) {
			b.append(indent);
		}
		return b.toString();
	}

	/** No trailing spaces (Markdown keeps its two-space line break), one blank line at most, none at the start */
	static String cleanup(List<String> lines, boolean markdown, boolean finalNewline) {
		StringBuilder out = new StringBuilder();
		boolean previousBlank = true;
		for (String line : lines) {
			String trimmed = line.replaceAll("[ \t]+$", "");
			if (markdown && line.endsWith("  ") && !trimmed.isEmpty()) {
				trimmed += "  ";
			}
			boolean blank = trimmed.isEmpty();
			if (blank && previousBlank) {
				continue;
			}
			out.append(trimmed).append('\n');
			previousBlank = blank;
		}
		while (out.length() > 0 && out.charAt(out.length() - 1) == '\n' && (out.length() == 1 || out.charAt(out.length() - 2) == '\n')) {
			out.setLength(out.length() - 1); // blank lines at the end
		}
		if (!finalNewline && out.length() > 0 && out.charAt(out.length() - 1) == '\n') {
			out.setLength(out.length() - 1);
		}
		return out.toString();
	}
}
