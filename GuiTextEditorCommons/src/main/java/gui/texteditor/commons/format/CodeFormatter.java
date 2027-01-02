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

	/** Here a space or a tab at the end of a line is data */
	private static final List<String> UNTOUCHED = Arrays.asList("diff", "patch", "csv", "tsv", "tab");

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
		String source = text.replace("\r\n", "\n").replace('\r', '\n');
		List<String> lines = lines(source, normalize(extension), indent);
		return lines == null ? source : cleanup(lines, normalize(extension), source.endsWith("\n"));
	}

	/**
	 * The formatted lines; null when the text must stay as it is. The ones of a text written by the user (a long string, a here-document)
	 * start with a line end, see {@link #append}: they cannot be moved.
	 */
	static List<String> lines(String source, String ext, String indent) {
		if (UNTOUCHED.contains(ext)) {
			return null;
		}
		switch (familyOf(ext)) {
		case BRACES:
			return new BraceIndenter(ext, indent).indent(split(source));
		case JSON:
			String pretty = JsonPrinter.print(source, indent);
			return pretty != null ? split(pretty) : new BraceIndenter("jsonc", indent).indent(split(source));
		case XML:
			return MarkupFormatter.xml(source, indent);
		case HTML:
			return MarkupFormatter.html(source, indent);
		case SQL:
			return SqlFormatter.format(source, indent);
		case KEYWORDS:
			return new KeywordIndenter(ext, indent).indent(split(source));
		default:
			List<String> out = new ArrayList<String>();
			MultilineText texts = new MultilineText(ext);
			for (String line : split(source)) {
				if (texts.holds(line)) {
					append(out, line);
				} else {
					out.add(line);
				}
				texts.scan(line);
			}
			return out;
		}
	}

	/** Adds a line that belongs to the text begun in the one before */
	static void append(List<String> lines, String line) {
		lines.add("\n" + line);
	}

	/** Moves a line to the right, if it is not empty and can be moved */
	static String indented(String line, String base) {
		return line.isEmpty() || line.charAt(0) == '\n' ? line : base + line;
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
		String ext = normalize(extension);
		List<String> lines = lines(source, ext, indent);
		if (lines == null) {
			return source;
		}
		if (familyOf(ext) != Family.PLAIN) {
			for (int i = 0; i < lines.size(); i++) {
				lines.set(i, indented(lines.get(i), base));
			}
		}
		return cleanup(lines, ext, source.endsWith("\n"));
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

	private static String trimEnd(String line) {
		int end = line.length();
		while (end > 0 && (line.charAt(end - 1) == ' ' || line.charAt(end - 1) == '\t')) {
			end--;
		}
		return line.substring(0, end);
	}

	/** The blank lines before an indented line of Markdown can be in the middle of a piece of code */
	private static boolean codeAfter(List<String> lines, int i) {
		while (i < lines.size() && lines.get(i).trim().isEmpty()) {
			i++;
		}
		return i < lines.size() && (lines.get(i).startsWith("    ") || lines.get(i).startsWith("\t"));
	}

	/** No trailing spaces (Markdown keeps its two-space line break), one blank line at most, none at the start */
	static String cleanup(List<String> lines, String ext, boolean finalNewline) {
		boolean markdown = ext.equals("md") || ext.equals("markdown");
		boolean batch = ext.equals("bat") || ext.equals("cmd");
		StringBuilder out = new StringBuilder();
		boolean previousBlank = true;
		for (int i = 0; i < lines.size(); i++) {
			String line = lines.get(i);
			boolean data = line.startsWith("\n");
			if (data || i + 1 < lines.size() && lines.get(i + 1).startsWith("\n")) {
				out.append(line, data ? 1 : 0, line.length()).append('\n');
				previousBlank = false;
				continue;
			}
			String trimmed = trimEnd(line);
			if (markdown && line.endsWith("  ") && !trimmed.isEmpty()) {
				trimmed += "  ";
			}
			if (!trimmed.isEmpty() && (ext.equals("properties") || batch)) {
				trimmed = line; // the spaces at the end are part of the value
			}
			boolean blank = trimmed.isEmpty();
			if (blank && previousBlank && !(markdown && codeAfter(lines, i))) {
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
