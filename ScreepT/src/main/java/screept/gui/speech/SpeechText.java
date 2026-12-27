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
package screept.gui.speech;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Cuts a text in the pieces to read one after the other */
final class SpeechText {

	/** A longer piece takes too long to prepare: it is cut at a pause */
	static final int MAX_PIECE = 280;
	/** About four hours of reading */
	static final int MAX_TEXT = 200_000;

	private SpeechText() {
	}

	/** Start and end of every piece. An end of line always ends the piece: titles and lists have no full stop. */
	static List<int[]> split(String text, Locale locale) {
		return split(text, locale, MAX_TEXT);
	}

	static List<int[]> split(String text, Locale locale, int most) {
		List<int[]> pieces = new ArrayList<int[]>();
		BreakIterator sentences = BreakIterator.getSentenceInstance(locale);
		int length = Math.min(text.length(), most);
		int lineStart = 0;
		while (lineStart < length) {
			int lineEnd = text.indexOf('\n', lineStart);
			if (lineEnd < 0 || lineEnd > length) {
				lineEnd = length;
			}
			// a single end of line inside a sentence is only the width of the text: the sentence goes on
			while (lineEnd < length && goesOn(text, lineStart, lineEnd)) {
				int next = text.indexOf('\n', lineEnd + 1);
				lineEnd = next < 0 || next > length ? length : next;
			}
			String line = text.substring(lineStart, lineEnd);
			sentences.setText(line);
			int start = sentences.first();
			for (int end = sentences.next(); end != BreakIterator.DONE; start = end, end = sentences.next()) {
				addPieces(text, lineStart + start, lineStart + end, pieces);
			}
			lineStart = lineEnd + 1;
		}
		return pieces;
	}

	private static boolean goesOn(String text, int start, int lineEnd) {
		int before = lineEnd - 1;
		while (before >= start && (text.charAt(before) == ' ' || text.charAt(before) == '\r')) {
			before--;
		}
		return lineEnd - text.lastIndexOf('\n', lineEnd - 1) > 40 && before >= start && lineEnd + 1 < text.length()
				&& (Character.isLetterOrDigit(text.charAt(before)) || text.charAt(before) == ',') && Character.isLowerCase(text.charAt(lineEnd + 1));
	}

	private static void addPieces(String text, int start, int end, List<int[]> pieces) {
		while (end - start > MAX_PIECE) {
			int cut = cut(text, start, start + MAX_PIECE);
			add(text, start, cut, pieces);
			start = cut;
		}
		add(text, start, end, pieces);
	}

	/** After the last comma or similar, else after the last space, never in the middle of a character */
	private static int cut(String text, int start, int limit) {
		int space = -1;
		for (int i = limit - 1; i > start + MAX_PIECE / 3; i--) {
			char c = text.charAt(i);
			if (";:,\u3001\uff0c\uff1b\uff1a".indexOf(c) >= 0) {
				return i + 1;
			}
			if (space < 0 && Character.isWhitespace(c)) {
				space = i + 1;
			}
		}
		return space > 0 ? space : Character.isLowSurrogate(text.charAt(limit)) ? limit - 1 : limit;
	}

	private static void add(String text, int start, int end, List<int[]> pieces) {
		while (start < end && Character.isWhitespace(text.charAt(start))) {
			start++;
		}
		while (end > start && Character.isWhitespace(text.charAt(end - 1))) {
			end--;
		}
		if (text.substring(start, end).codePoints().anyMatch(Character::isLetterOrDigit)) {
			pieces.add(new int[] { start, end });
		}
	}

	/** Without what is written for the eyes only: signs of Markdown, frames, the long part of the links */
	static String spoken(String piece) {
		return piece.replaceAll("https?://(?:www\\.)?([^/\\s)>]+)[^\\s)>]*", "$1").replaceAll("!?\\[([^\\]]*)\\]\\([^)]*\\)", "$1")
				.replaceAll("[*_#`~|<>=\\\\]+|-{2,}", " ").replaceAll("\\s+", " ").trim();
	}

	/** Index of the piece at the position, or of the first one after it; 0 when there is none after */
	static int indexAt(List<int[]> pieces, int position) {
		for (int i = 0; i < pieces.size(); i++) {
			if (pieces.get(i)[1] > position) {
				return i;
			}
		}
		return 0;
	}

	private static final String NOISE = "\\([^()]*\\)|\\[[^\\[\\]]*\\]|\uff08[^\uff08\uff09]*\uff09|\u3010[^\u3010\u3011]*\u3011"
			+ "|\\*[^*\\s][^*]*\\*|[\u266a\u266b]+";
	/** Not closed yet: the phrase is still being understood */
	private static final String NOISE_AT_THE_END = "[(\\[\uff08\u3010][^()\\[\\]\uff08\uff09\u3010\u3011]*$";

	/** Without the sounds that the model describes, as "(keyboard clicking)", "[Music]" or "*sighs*" */
	static String withoutNoises(String heard, boolean stillSpeaking) {
		String words = heard.replaceAll(NOISE, " ");
		if (stillSpeaking) {
			words = words.replaceAll(NOISE_AT_THE_END, " ");
		}
		if (words.equals(heard)) {
			return heard;
		}
		words = words.replaceAll("\\s+", " ").replaceAll(" (?=[,.;:!?\u2026])", "").replaceAll("^[\\s,.;:!?\u2026-]+", "").trim();
		return words.codePoints().anyMatch(Character::isLetterOrDigit) ? words : "";
	}

	/**
	 * With an end of line in place of each of those words, said alone or among others. The commas and the stops around them are only
	 * the pauses of the voice: they go away, except the stop that ends the sentence before.
	 *
	 * @param words separated by commas
	 */
	static String newLines(String heard, String words) {
		List<String> choices = new ArrayList<String>();
		for (String word : words.split("[,\uff0c\u3001]")) {
			if (!word.trim().isEmpty()) {
				choices.add(word.trim());
			}
		}
		if (choices.isEmpty()) {
			return heard;
		}
		choices.sort((a, b) -> b.length() - a.length()); // "vai a capo" before "a capo"
		StringBuilder any = new StringBuilder();
		for (String choice : choices) {
			StringBuilder one = new StringBuilder();
			for (String part : choice.split("\\s+")) {
				one.append(one.length() == 0 ? "" : "[\\s-]+").append(Pattern.quote(part));
			}
			// Chinese has no spaces between the words
			boolean spaced = !Character.isIdeographic(choice.codePointAt(0));
			any.append(any.length() == 0 ? "" : "|").append(spaced ? "(?<![\\p{L}\\p{N}])" + one + "(?![\\p{L}\\p{N}])" : one);
		}
		return Pattern.compile("[\\s,;\uff0c\uff1b\u3001]*(?:" + any + ")[\\s,.;:!?\u2026\uff0c\u3002\uff1b\u3001\uff01\uff1f]*", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
				.matcher(heard).replaceAll("\n");
	}

	/** A phrase that is over: the dots the model puts where the voice stops are not of the user */
	static String phrase(String heard) {
		return heard.trim().replaceAll("\\s*(\\.{2,}|\u2026)$", "");
	}

	/** What has to be written at the caret so that the dictated words do not stick to the ones already there */
	static String joined(String before, String dictated, String after, String language) {
		if (language.equals("zh") || dictated.isEmpty()) {
			return dictated;
		}
		boolean spaceBefore = !Character.isWhitespace(dictated.charAt(0)) && !before.isEmpty() && !Character.isWhitespace(before.charAt(before.length() - 1)) && "([{\"'\u00ab\u201c".indexOf(before.charAt(before.length() - 1)) < 0;
		boolean spaceAfter = !Character.isWhitespace(dictated.charAt(dictated.length() - 1)) && !after.isEmpty() && Character.isLetterOrDigit(after.charAt(0));
		return (spaceBefore ? " " : "") + dictated + (spaceAfter ? " " : "");
	}
}
