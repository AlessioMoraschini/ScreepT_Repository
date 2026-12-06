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
package gui.texteditor.commons.templates;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Fills the variables of a template: ${cursor} (where the caret goes), ${selection} (the selected text: the template
 * wraps it), ${clipboard}, ${date}, ${time}, ${datetime}, ${file}, ${user}. "$${" writes a literal "${", unknown
 * variables stay as they are. Every new line of the template gets the indentation of the line where it is inserted.
 */
public final class TemplateExpander {

	public static final String[] VARIABLES = {"cursor", "selection", "clipboard", "date", "time", "datetime", "file", "user"};

	private TemplateExpander() {
	}

	/** What the variables are replaced with */
	public static final class Context {
		String selection = "";
		Supplier<String> clipboard = () -> "";
		String fileName = "";
		String indent = "";
		Date now = new Date();

		public Context selection(String value) {
			selection = value == null ? "" : value;
			return this;
		}

		public Context clipboard(Supplier<String> value) {
			clipboard = value == null ? () -> "" : value;
			return this;
		}

		public Context fileName(String value) {
			fileName = value == null ? "" : value;
			return this;
		}

		public Context indent(String value) {
			indent = value == null ? "" : value;
			return this;
		}

		public Context now(Date value) {
			now = value == null ? new Date() : value;
			return this;
		}
	}

	/** Expanded text and the caret position inside it */
	public static final class Result {
		public final String text;
		public final int caret;

		Result(String text, int caret) {
			this.text = text;
			this.caret = caret;
		}
	}

	public static boolean usesSelection(String template) {
		return template != null && template.toLowerCase(Locale.ROOT).contains("${selection}");
	}

	public static Result expand(String template, Context context) {
		String source = template == null ? "" : template;
		StringBuilder out = new StringBuilder(source.length() + 16);
		int caret = -1;
		int i = 0;
		while (i < source.length()) {
			char c = source.charAt(i);
			if (c == '$' && source.startsWith("$${", i)) {
				out.append("${");
				i += 3;
				continue;
			}
			if (c == '$' && source.startsWith("${", i)) {
				int close = source.indexOf('}', i + 2);
				String name = close < 0 ? "" : source.substring(i + 2, close).trim().toLowerCase(Locale.ROOT);
				if (name.equals("cursor")) {
					if (caret < 0) {
						caret = out.length();
					}
					i = close + 1;
					continue;
				}
				String value = close < 0 ? null : value(name, context);
				if (value != null) {
					out.append(value);
					i = close + 1;
					continue;
				}
			}
			out.append(c);
			if (c == '\n') {
				out.append(context.indent);
			}
			i++;
		}
		return new Result(out.toString(), caret < 0 ? out.length() : caret);
	}

	private static String value(String name, Context context) {
		switch (name) {
		case "selection":
			return context.selection;
		case "clipboard":
			String clip = context.clipboard.get();
			return clip == null ? "" : TemplateLibrary.normalize(clip);
		case "date":
			return new SimpleDateFormat("yyyy-MM-dd").format(context.now);
		case "time":
			return new SimpleDateFormat("HH:mm").format(context.now);
		case "datetime":
			return new SimpleDateFormat("yyyy-MM-dd HH:mm").format(context.now);
		case "file":
			return context.fileName;
		case "user":
			return System.getProperty("user.name", "");
		default:
			return null;
		}
	}

	/** Leading spaces and tabs of the line that contains the offset, up to the offset */
	public static String indentBefore(String lineUpToOffset) {
		int end = 0;
		while (end < lineUpToOffset.length() && (lineUpToOffset.charAt(end) == ' ' || lineUpToOffset.charAt(end) == '\t')) {
			end++;
		}
		return lineUpToOffset.substring(0, end);
	}
}
