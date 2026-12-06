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

import java.util.Locale;

/**
 * Filter of the templates palette. Every word of the query must be found in the name (as a piece, or as letters in
 * order: "hsm" finds "html social medium") or, with a low score, in the text of the template.
 */
public final class TemplateMatcher {

	public static final int NO_MATCH = -1;

	private TemplateMatcher() {
	}

	/** Higher is better; NO_MATCH when a word of the query is missing. An empty query matches everything with 0 */
	public static int score(String query, String name, String text) {
		String[] words = words(query);
		if (words.length == 0) {
			return 0;
		}
		String lowName = name.toLowerCase(Locale.ROOT);
		String lowText = null;
		int total = 0;
		for (String word : words) {
			int score = nameScore(word, lowName);
			if (score == NO_MATCH) {
				if (lowText == null) {
					lowText = text == null ? "" : text.toLowerCase(Locale.ROOT);
				}
				if (!lowText.contains(word)) {
					return NO_MATCH;
				}
				score = 10;
			}
			total += score;
		}
		return total - Math.min(lowName.length() / 8, 20);
	}

	/** Characters of the name matched by the query, for the highlight in the list */
	public static boolean[] highlights(String query, String name) {
		boolean[] marks = new boolean[name.length()];
		String lowName = name.toLowerCase(Locale.ROOT);
		for (String word : words(query)) {
			int index = lowName.indexOf(word);
			if (index >= 0) {
				for (int i = index; i < index + word.length(); i++) {
					marks[i] = true;
				}
				continue;
			}
			int[] positions = subsequence(word, lowName);
			if (positions != null) {
				for (int position : positions) {
					marks[position] = true;
				}
			}
		}
		return marks;
	}

	private static int nameScore(String word, String lowName) {
		int index = lowName.indexOf(word);
		if (index >= 0) {
			int bonus = index == 0 ? 150 : isWordStart(lowName, index) ? 80 : 0;
			return 300 + bonus - Math.min(index, 50);
		}
		int[] positions = subsequence(word, lowName);
		if (positions == null) {
			return NO_MATCH;
		}
		int score = 100;
		for (int i = 0; i < positions.length; i++) {
			if (isWordStart(lowName, positions[i])) {
				score += 12;
			}
			if (i > 0) {
				int gap = positions[i] - positions[i - 1] - 1;
				score += gap == 0 ? 6 : -Math.min(gap, 6);
			}
		}
		return Math.max(score, 20);
	}

	/** Positions of the letters of the word in order inside the name: on word starts when possible ("hsm"), else the first ones */
	private static int[] subsequence(String word, String lowName) {
		int[] onStarts = subsequence(word, lowName, true);
		return onStarts != null ? onStarts : subsequence(word, lowName, false);
	}

	private static int[] subsequence(String word, String lowName, boolean preferWordStarts) {
		int[] positions = new int[word.length()];
		int from = 0;
		for (int i = 0; i < word.length(); i++) {
			char c = word.charAt(i);
			int found = -1;
			for (int j = from; j < lowName.length(); j++) {
				if (lowName.charAt(j) != c) {
					continue;
				}
				if (!preferWordStarts || isWordStart(lowName, j)) {
					found = j;
					break;
				}
				if (found < 0) {
					found = j;
				}
			}
			if (found < 0) {
				return null;
			}
			positions[i] = found;
			from = found + 1;
		}
		return positions;
	}

	private static boolean isWordStart(String text, int index) {
		if (index == 0) {
			return true;
		}
		char previous = text.charAt(index - 1);
		return !Character.isLetterOrDigit(previous);
	}

	private static String[] words(String query) {
		String clean = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
		return clean.isEmpty() ? new String[0] : clean.split("\\s+");
	}
}
