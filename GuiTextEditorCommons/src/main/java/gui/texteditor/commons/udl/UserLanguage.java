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
package gui.texteditor.commons.udl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Properties;

/**
 * A language defined by the user: extensions, keywords (two groups: words and types), comments and strings. It is turned into
 * colors by the same theme as the other languages (keywords = reserved words, types = data types).
 */
public final class UserLanguage {

	public final String name;
	/** File extensions without the dot, lower case */
	public final List<String> extensions;
	public final boolean caseSensitive;
	/** Start of a comment up to the end of the line ("//", "#", ";"...), empty for none */
	public final String lineComment;
	/** Start and end of a comment on several lines ("/*" and "*&#47;"), empty for none */
	public final String blockStart;
	public final String blockEnd;
	/** Characters that open and close a string ("\"'") */
	public final String stringDelimiters;
	public final List<String> keywords;
	public final List<String> types;

	public UserLanguage(String name, List<String> extensions, boolean caseSensitive, String lineComment, String blockStart,
			String blockEnd, String stringDelimiters, List<String> keywords, List<String> types) {
		this.name = name.trim();
		this.extensions = Collections.unmodifiableList(cleanExtensions(extensions));
		this.caseSensitive = caseSensitive;
		this.lineComment = lineComment == null ? "" : lineComment.trim();
		boolean block = blockStart != null && !blockStart.trim().isEmpty() && blockEnd != null && !blockEnd.trim().isEmpty();
		this.blockStart = block ? blockStart.trim() : "";
		this.blockEnd = block ? blockEnd.trim() : "";
		this.stringDelimiters = stringDelimiters == null ? "" : stringDelimiters.replaceAll("\\s", "");
		this.keywords = Collections.unmodifiableList(words(keywords));
		this.types = Collections.unmodifiableList(words(types));
	}

	private static List<String> cleanExtensions(List<String> raw) {
		List<String> result = new ArrayList<String>();
		for (String e : raw) {
			String clean = e.trim().toLowerCase(Locale.ROOT);
			while (clean.startsWith(".") || clean.startsWith("*")) {
				clean = clean.substring(1);
			}
			if (!clean.isEmpty() && !result.contains(clean)) {
				result.add(clean);
			}
		}
		return result;
	}

	private static List<String> words(List<String> raw) {
		List<String> result = new ArrayList<String>();
		for (String w : raw) {
			String clean = w.trim();
			if (!clean.isEmpty() && !result.contains(clean)) {
				result.add(clean);
			}
		}
		return result;
	}

	/** Splits a text with words separated by spaces, commas or lines */
	public static List<String> split(String text) {
		List<String> list = new ArrayList<String>();
		if (text != null) {
			for (String w : text.split("[\\s,;]+")) {
				if (!w.isEmpty()) {
					list.add(w);
				}
			}
		}
		return list;
	}

	public static String join(List<String> words) {
		StringBuilder sb = new StringBuilder();
		for (String w : words) {
			sb.append(sb.length() > 0 ? " " : "").append(w);
		}
		return sb.toString();
	}

	public boolean hasExtension(String extension) {
		return extension != null && extensions.contains(extension.trim().toLowerCase(Locale.ROOT));
	}

	/** Name of the file where the language is stored: only letters, digits, dash and underscore of the name are kept */
	public String fileBaseName() {
		return name.replaceAll("[^\\p{L}\\p{N}_-]+", "_");
	}

	public Properties toProperties() {
		Properties p = new Properties();
		p.setProperty("name", name);
		p.setProperty("extensions", join(extensions));
		p.setProperty("caseSensitive", String.valueOf(caseSensitive));
		p.setProperty("lineComment", lineComment);
		p.setProperty("blockStart", blockStart);
		p.setProperty("blockEnd", blockEnd);
		p.setProperty("strings", stringDelimiters);
		p.setProperty("keywords", join(keywords));
		p.setProperty("types", join(types));
		return p;
	}

	/** Language stored in properties, or null when it has no name */
	public static UserLanguage fromProperties(Properties p) {
		String name = p.getProperty("name", "").trim();
		if (name.isEmpty()) {
			return null;
		}
		return new UserLanguage(name, split(p.getProperty("extensions")), !"false".equals(p.getProperty("caseSensitive")),
				p.getProperty("lineComment"), p.getProperty("blockStart"), p.getProperty("blockEnd"), p.getProperty("strings", ""),
				split(p.getProperty("keywords")), split(p.getProperty("types")));
	}
}
