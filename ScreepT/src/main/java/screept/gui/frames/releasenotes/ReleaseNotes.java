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
package screept.gui.frames.releasenotes;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import various.common.light.i18n.I18n;

/**
 * Curated release notes read from CHANGELOG.md, written for users (not the git log).
 *
 * Format:
 * <pre>
 * ## 0.9.60 - 2026-10-27
 * &gt; One line highlight
 * ### New | Improved | Fixed
 * - item, **bold** and `code` are shown as plain text
 *   indented lines continue the previous item
 * </pre>
 */
public final class ReleaseNotes {

	private static final Pattern VERSION_LINE = Pattern.compile("^##\\s+v?(\\S+)(?:\\s+[-\u2013\u2014]\\s+(.+))?\\s*$");

	private static final Pattern LINK = Pattern.compile("\\[([^\\]]+)\\]\\((https?://[^)\\s]+)\\)");

	private ReleaseNotes() {
	}

	/** One released version */
	public static final class Release {
		public final String version;
		public final String date;
		private String highlight = "";
		private final Map<String, List<String>> sections = new LinkedHashMap<>();

		Release(String version, String date) {
			this.version = version;
			this.date = date == null ? "" : date.trim();
		}

		public String getHighlight() {
			return highlight;
		}

		/** Section title (New, Improved, Fixed...) to its items, in file order */
		public Map<String, List<String>> getSections() {
			return Collections.unmodifiableMap(sections);
		}
	}

	/**
	 * The notes in the language of the interface: every version found in {@code CHANGELOG_it.md} (beside
	 * {@code CHANGELOG.md}) takes the place of the English one, the others stay in English
	 */
	public static List<Release> read(File file) throws IOException {
		List<Release> releases = readAsWritten(file);
		File translation = new File(file.getParentFile(), file.getName().replaceFirst("\\.md$", "_" + I18n.getLanguage() + ".md"));
		if ("en".equals(I18n.getLanguage()) || !translation.isFile()) {
			return releases;
		}
		Map<String, Release> translated = new LinkedHashMap<>();
		for (Release release : readAsWritten(translation)) {
			translated.put(release.version, release);
		}
		releases.replaceAll(release -> translated.getOrDefault(release.version, release));
		return releases;
	}

	private static List<Release> readAsWritten(File file) throws IOException {
		return parse(Files.readAllLines(file.toPath(), StandardCharsets.UTF_8));
	}

	public static List<Release> parse(List<String> lines) {
		List<Release> releases = new ArrayList<>();
		Release current = null;
		List<String> items = null;
		for (String raw : lines) {
			String line = raw.replace("\uFEFF", "");
			String trimmed = line.trim();
			Matcher version = VERSION_LINE.matcher(trimmed);
			if (trimmed.startsWith("## ") && version.matches()) {
				current = new Release(version.group(1), version.group(2));
				releases.add(current);
				items = null;
			} else if (current == null || trimmed.isEmpty()) {
				continue;
			} else if (trimmed.startsWith("###")) {
				items = new ArrayList<>();
				current.sections.put(trimmed.replaceFirst("^#+", "").trim(), items);
			} else if (trimmed.startsWith(">")) {
				String text = plain(trimmed.substring(1).trim());
				current.highlight = current.highlight.isEmpty() ? text : current.highlight + " " + text;
			} else if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
				if (items == null) {
					items = new ArrayList<>();
					current.sections.put("Changes", items);
				}
				items.add(plain(trimmed.substring(2).trim()));
			} else if (items != null && !items.isEmpty() && Character.isWhitespace(line.charAt(0))) {
				int last = items.size() - 1;
				items.set(last, items.get(last) + " " + plain(trimmed));
			}
		}
		return releases;
	}

	/** Markdown emphasis and code marks removed, a link as "text (address)" */
	private static String plain(String text) {
		return LINK.matcher(text.replace("**", "").replace("`", "")).replaceAll("$1 ($2)");
	}
}
