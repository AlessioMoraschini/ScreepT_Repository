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

/** Re-indents from the words that open and close blocks (and brackets, for Batch and Lua tables) */
final class KeywordIndenter {
	private final String indent;
	private final Set<String> openers;
	private final Set<String> closers;
	private final Set<String> middles;
	private final boolean ignoreCase;
	private final boolean visualBasic;
	private final String lineComment;
	private final boolean brackets;
	/** Strings on several lines and here-documents, where the language has them */
	private final MultilineText texts;
	private final boolean shell;
	private final boolean batch;
	private int depth;

	KeywordIndenter(String ext, String indent) {
		this.indent = indent;
		switch (ext) {
		case "lua":
			openers = set("function", "do", "then", "repeat");
			closers = set("end", "until");
			middles = set("else", "elseif");
			lineComment = "--";
			brackets = true;
			ignoreCase = false;
			break;
		case "sh":
			openers = set("then", "do", "{", "in");
			closers = set("fi", "done", "}", "esac");
			middles = set("else", "elif");
			lineComment = "#";
			brackets = false;
			ignoreCase = false;
			break;
		case "bat": case "cmd":
			openers = set();
			closers = set();
			middles = set();
			lineComment = "rem ";
			brackets = true;
			ignoreCase = true;
			break;
		case "dpr": case "pas":
			openers = set("begin", "repeat", "record", "try", "case");
			closers = set("end", "until");
			middles = set("except", "finally");
			lineComment = "//";
			brackets = false;
			ignoreCase = true;
			break;
		default: // vb
			openers = set();
			closers = set();
			middles = set("else", "elseif", "catch", "finally", "case");
			lineComment = "'";
			brackets = false;
			ignoreCase = true;
		}
		this.visualBasic = ext.equals("vb");
		this.shell = ext.equals("sh");
		this.batch = ext.equals("bat") || ext.equals("cmd");
		this.texts = shell || visualBasic || ext.equals("lua") ? new MultilineText(ext) : null;
	}

	private static Set<String> set(String... words) {
		return new HashSet<String>(Arrays.asList(words));
	}

	List<String> indent(List<String> lines) {
		List<String> out = new ArrayList<String>();
		for (String raw : lines) {
			String t = raw.trim();
			String code = t;
			if (texts != null) {
				boolean data = texts.holds(raw);
				code = texts.scan(raw).trim();
				if (data) {
					CodeFormatter.append(out, raw); // written by the user inside a string: it stays as it is
					depth = Math.max(0, depth + change(words(code)));
					continue;
				}
			}
			if (t.isEmpty()) {
				out.add("");
				continue;
			}
			List<String> words = words(code);
			int change = visualBasic ? vbChange(t) : change(words);
			String first = words.isEmpty() ? "" : words.get(0);
			int level = depth;
			if (closers.contains(first) || middles.contains(first) || (visualBasic && vbCloses(t)) || (brackets && t.startsWith(")"))
					|| brackets && t.startsWith("}")) {
				level--;
			}
			out.add(repeat(indent, Math.max(0, level)) + (batch || texts != null && texts.holds(" ") ? raw.substring(raw.indexOf(t)) : t));
			depth = Math.max(0, depth + change);
		}
		return out;
	}

	/** Words of the code of a line (no strings, no comment), lower case where the language ignores it */
	private List<String> words(String line) {
		List<String> words = new ArrayList<String>();
		String lower = ignoreCase ? line.toLowerCase(Locale.ROOT) : line;
		String marker = lineComment.trim();
		boolean wholeLineComment = lineComment.endsWith(" ") ? lower.equals(marker) || lower.startsWith(lineComment) || lower.startsWith("::")
				: lower.startsWith(marker);
		if (wholeLineComment) {
			return words;
		}
		String code = line.replaceAll("\"([^\"\\\\]|\\\\.)*\"|'([^'\\\\]|\\\\.)*'", "\"\"");
		int comment = code.indexOf(lineComment);
		if (comment >= 0 && !lineComment.endsWith(" ")) {
			code = code.substring(0, comment);
		}
		if (shell) {
			return shellWords(code);
		}
		for (String w : code.split("[^A-Za-z0-9_{}()]+|(?=[{}()])|(?<=[{}()])")) {
			if (!w.isEmpty()) {
				words.add(ignoreCase ? w.toLowerCase(Locale.ROOT) : w);
			}
		}
		return words;
	}

	/** Only where a command begins: "echo done" closes nothing */
	private List<String> shellWords(String code) {
		List<String> words = new ArrayList<String>();
		for (String command : code.split("[;&|()]+")) {
			String[] parts = command.trim().split("\\s+");
			int i = 0;
			while (i < parts.length && (openers.contains(parts[i]) && !parts[i].equals("in") || closers.contains(parts[i]) || middles.contains(parts[i])
					|| parts[i].matches("if|while|until|!|time"))) {
				words.add(parts[i++]);
			}
			String last = parts[parts.length - 1];
			if (i < parts.length && parts[i].equals("case")) {
				words.add("case");
				words.addAll(Arrays.asList(parts).subList(i + 1, parts.length).contains("in") ? Arrays.asList("in") : new ArrayList<String>());
			} else if (i < parts.length && parts[i].equals("function") && last.equals("{")) {
				words.add("{");
			}
		}
		return words;
	}

	private int change(List<String> words) {
		int change = 0;
		for (int i = 0; i < words.size(); i++) {
			String w = words.get(i);
			if (openers.contains(w)) {
				// Bash: "in" opens only a case; Lua: "do" of a for/while
				if (w.equals("in") && !words.contains("case")) {
					continue;
				}
				change++;
			} else if (closers.contains(w)) {
				change--;
			} else if (w.equals("elseif") || w.equals("elif")) {
				change--; // its own "then" opens again
			} else if (brackets && (w.equals("(") || w.equals("{"))) {
				change++;
			} else if (brackets && (w.equals(")") || w.equals("}"))) {
				change--;
			}
		}
		return change;
	}

	private static final String VB_BLOCK = "(sub|function|property|class|module|namespace|structure|enum|interface|with|try|using|synclock|select|get|set|operator|event)";

	private static boolean vbCloses(String line) {
		String l = line.toLowerCase(Locale.ROOT);
		return l.matches("end\\s+" + VB_BLOCK + "\\b.*|end\\s+if\\b.*|next\\b.*|loop\\b.*|wend\\b.*");
	}

	private static int vbChange(String line) {
		String l = line.toLowerCase(Locale.ROOT).replaceAll("\"[^\"]*\"", "\"\"").replaceAll("'.*$", "").trim();
		if (vbCloses(l)) {
			return l.startsWith("end select") ? -2 : -1;
		}
		String noModifiers = l.replaceAll("^((public|private|protected|friend|shared|overrides|overridable|mustoverride|notoverridable|overloads|partial|static|readonly|default|async|iterator)\\s+)+", "");
		if (noModifiers.matches("if\\b.*\\bthen") || noModifiers.matches("(for|do|while)\\b.*") || noModifiers.matches("select\\s+case\\b.*")
				|| noModifiers.matches(VB_BLOCK + "\\b.*") && !noModifiers.matches("(sub|function)\\b.*=.*") && !l.contains(" declare ")) {
			return noModifiers.startsWith("select") ? 2 : 1; // the cases of a select go one level deeper
		}
		return 0;
	}
}
