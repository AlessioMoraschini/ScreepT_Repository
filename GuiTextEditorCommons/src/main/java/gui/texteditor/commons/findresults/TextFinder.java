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
package gui.texteditor.commons.findresults;

import java.util.Arrays;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import org.fife.ui.rtextarea.SearchContext;

/**
 * Finds every match of a search of the editor in a text, away from the screen. It gives the same matches that the editor
 * highlights: '^' and '$' work line by line, "whole word" means no letter or digit on the two sides (word boundaries with a regular expression), empty matches are skipped.
 */
public final class TextFinder {

	private TextFinder() {
	}

	/** Pattern of the search options, or null when the text is empty or not a valid regular expression */
	public static Pattern toPattern(SearchContext context) {
		String text = context.getSearchFor();
		if (text == null || text.isEmpty()) {
			return null;
		}
		int flags = Pattern.MULTILINE | (context.getMatchCase() ? 0 : Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
		if (context.isRegularExpression() && context.getWholeWord()) {
			text = "\\b" + text + "\\b"; // as the editor does with an expression
		}
		try {
			return Pattern.compile(context.isRegularExpression() ? text : Pattern.quote(text), flags);
		} catch (PatternSyntaxException e) {
			return null;
		}
	}

	/** True when the words around a match must be checked: an expression has that in its pattern already */
	public static boolean checksWords(SearchContext context) {
		return context.getWholeWord() && !context.isRegularExpression();
	}

	/** Matches as couples start, end. It ends early, with what it has, when stop says so (also inside a slow expression) */
	public static int[] find(CharSequence text, Pattern pattern, boolean wholeWord, int max, BooleanSupplier stop) {
		int[] found = new int[64];
		int size = 0;
		Matcher m = pattern.matcher(new Stoppable(text, stop));
		try {
			boolean more = m.find();
			while (more && size / 2 < max) {
				int start = m.start();
				int end = m.end();
				if (end > start && (!wholeWord || isWholeWord(text, start, end))) {
					if (size == found.length) {
						found = Arrays.copyOf(found, size * 2);
					}
					found[size++] = start;
					found[size++] = end;
					more = m.find();
				} else if (end > start) {
					more = start < text.length() && m.find(start + 1); // a whole word may start inside the rejected match
				} else {
					more = m.find();
				}
			}
		} catch (Stopped e) {
			// stopped by the user: what was found so far is good
		}
		return Arrays.copyOf(found, size);
	}

	private static boolean isWholeWord(CharSequence text, int start, int end) {
		return (start == 0 || !Character.isLetterOrDigit(text.charAt(start - 1)))
				&& (end >= text.length() || !Character.isLetterOrDigit(text.charAt(end)));
	}

	private static final class Stopped extends RuntimeException {
		private static final long serialVersionUID = 1L;
	}

	/** The regular expression engine reads the text through this: it is the only way to interrupt it */
	private static final class Stoppable implements CharSequence {
		private final CharSequence text;
		private final BooleanSupplier stop;
		private int reads;

		Stoppable(CharSequence text, BooleanSupplier stop) {
			this.text = text;
			this.stop = stop;
		}

		@Override
		public char charAt(int index) {
			if ((++reads & 0x3FFF) == 0 && stop.getAsBoolean()) {
				throw new Stopped();
			}
			return text.charAt(index);
		}

		@Override
		public int length() {
			return text.length();
		}

		@Override
		public CharSequence subSequence(int start, int end) {
			return text.subSequence(start, end);
		}

		@Override
		public String toString() {
			return text.toString();
		}
	}
}
