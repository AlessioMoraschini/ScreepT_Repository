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

import javax.swing.text.Segment;

import org.fife.ui.rsyntaxtextarea.AbstractTokenMaker;
import org.fife.ui.rsyntaxtextarea.Token;
import org.fife.ui.rsyntaxtextarea.TokenMap;
import org.fife.ui.rsyntaxtextarea.TokenTypes;

/**
 * Colors the text of a {@link UserLanguage}: keywords, types, numbers, strings (one line), comments (to the end of the line or
 * on several lines), separators and operators. Written by hand for what a definition can say, one line at a time.
 */
public final class UdlTokenMaker extends AbstractTokenMaker {

	private static final String SEPARATORS = "(){}[];,.:";

	private final UserLanguage language;

	public UdlTokenMaker(UserLanguage language) {
		this.language = language;
		this.wordsToHighlight = buildWords(); // the constructor of the parent runs before the language is known
	}

	private TokenMap buildWords() {
		TokenMap map = new TokenMap(language != null && !language.caseSensitive);
		if (language != null) {
			for (String w : language.types) {
				map.put(w, TokenTypes.DATA_TYPE);
			}
			for (String w : language.keywords) {
				map.put(w, TokenTypes.RESERVED_WORD); // a word in both groups is a keyword
			}
		}
		return map;
	}

	@Override
	public TokenMap getWordsToHighlight() {
		return language == null ? new TokenMap() : buildWords();
	}

	@Override
	public boolean getMarkOccurrencesOfTokenType(int type) {
		return type == TokenTypes.IDENTIFIER;
	}

	@Override
	public String[] getLineCommentStartAndEnd(int languageIndex) {
		if (!language.lineComment.isEmpty()) {
			return new String[] {language.lineComment, null};
		}
		if (!language.blockStart.isEmpty()) {
			return new String[] {language.blockStart, language.blockEnd};
		}
		return null;
	}

	@Override
	public Token getTokenList(Segment text, int initialTokenType, int startOffset) {
		resetTokenList();
		char[] array = text.array;
		int offset = text.offset;
		int end = offset + text.count;
		int shift = startOffset - offset; // from the position in the array to the position in the document
		int i = offset;
		boolean openComment = false;

		if (initialTokenType == TokenTypes.COMMENT_MULTILINE && !language.blockEnd.isEmpty()) {
			int close = indexOf(array, i, end, language.blockEnd);
			if (close < 0) {
				i = end;
				openComment = true;
				addToken(array, offset, end - 1, TokenTypes.COMMENT_MULTILINE, offset + shift); // also on an empty line: keeps the comment open
			} else {
				int last = close + language.blockEnd.length() - 1;
				addToken(array, offset, last, TokenTypes.COMMENT_MULTILINE, offset + shift);
				i = last + 1;
			}
		}

		while (i < end) {
			char c = array[i];
			int start = i;
			if (c == ' ' || c == '\t') {
				while (i < end && (array[i] == ' ' || array[i] == '\t')) {
					i++;
				}
				addToken(array, start, i - 1, TokenTypes.WHITESPACE, start + shift);
			} else if (!language.lineComment.isEmpty() && startsWith(array, i, end, language.lineComment)) {
				addToken(array, i, end - 1, TokenTypes.COMMENT_EOL, i + shift);
				i = end;
			} else if (!language.blockStart.isEmpty() && startsWith(array, i, end, language.blockStart)) {
				int close = indexOf(array, i + language.blockStart.length(), end, language.blockEnd);
				if (close < 0) {
					addToken(array, i, end - 1, TokenTypes.COMMENT_MULTILINE, i + shift);
					openComment = true;
					i = end;
				} else {
					i = close + language.blockEnd.length();
					addToken(array, start, i - 1, TokenTypes.COMMENT_MULTILINE, start + shift);
				}
			} else if (language.stringDelimiters.indexOf(c) >= 0) {
				i++;
				while (i < end && array[i] != c) {
					i += array[i] == '\\' && i + 1 < end ? 2 : 1;
				}
				i = Math.min(end, i + 1); // the closing delimiter (a string never goes on the next line)
				addToken(array, start, i - 1, TokenTypes.LITERAL_STRING_DOUBLE_QUOTE, start + shift);
			} else if (Character.isDigit(c)) {
				while (i < end && (Character.isLetterOrDigit(array[i]) || array[i] == '.' || array[i] == '_')) {
					i++;
				}
				addToken(array, start, i - 1, TokenTypes.LITERAL_NUMBER_DECIMAL_INT, start + shift);
			} else if (Character.isLetter(c) || c == '_' || c == '$') {
				while (i < end && (Character.isLetterOrDigit(array[i]) || array[i] == '_' || array[i] == '$')) {
					i++;
				}
				int type = wordsToHighlight.get(array, start, i - 1);
				addToken(array, start, i - 1, type == -1 ? TokenTypes.IDENTIFIER : type, start + shift);
			} else {
				i++;
				addToken(array, start, start, SEPARATORS.indexOf(c) >= 0 ? TokenTypes.SEPARATOR : TokenTypes.OPERATOR, start + shift);
			}
		}

		if (!openComment) {
			addNullToken();
		}
		return firstToken;
	}

	private static boolean startsWith(char[] array, int at, int end, String what) {
		if (at + what.length() > end) {
			return false;
		}
		for (int k = 0; k < what.length(); k++) {
			if (array[at + k] != what.charAt(k)) {
				return false;
			}
		}
		return true;
	}

	/** Position of the text in the array, or -1 */
	private static int indexOf(char[] array, int from, int end, String what) {
		for (int at = from; at + what.length() <= end; at++) {
			if (startsWith(array, at, end, what)) {
				return at;
			}
		}
		return -1;
	}
}
