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
package gui.texteditor.commons.logsearch;

import java.util.function.ToIntFunction;

/**
 * Free text selection inside the lines of one list. Rows are rows of the list model, columns are offsets in the text as it is
 * displayed (every tab widened to {@link #TAB_SPACES} spaces). Pure logic: nothing here touches the window.
 */
final class TextSelection {

	static final int TAB_SPACES = 4;
	private static final String TAB = "    ";

	private int startRow = -1;
	private int startColumn;
	private int endRow = -1;
	private int endColumn;

	/** Selects what lies between two points, given in any order (the point the drag started from and the one it is at) */
	void select(int fromRow, int fromColumn, int toRow, int toColumn) {
		boolean forward = fromRow < toRow || fromRow == toRow && fromColumn <= toColumn;
		startRow = forward ? fromRow : toRow;
		startColumn = forward ? fromColumn : toColumn;
		endRow = forward ? toRow : fromRow;
		endColumn = forward ? toColumn : fromColumn;
	}

	void clear() {
		startRow = endRow = -1;
		startColumn = endColumn = 0;
	}

	boolean isEmpty() {
		return startRow < 0 || startRow == endRow && startColumn == endColumn;
	}

	int firstRow() {
		return startRow;
	}

	int lastRow() {
		return endRow;
	}

	/** Selected columns [from, to) of a row whose displayed text has that length, or null when the row is outside the selection */
	int[] span(int row, int length) {
		if (isEmpty() || row < startRow || row > endRow) {
			return null;
		}
		int from = row == startRow ? Math.min(startColumn, length) : 0;
		int to = row == endRow ? Math.min(endColumn, length) : length;
		return new int[] { from, Math.max(from, to) };
	}

	/** The part of a line of the file (as it is, with its tabs) that is selected in that row */
	String cut(int row, String raw) {
		int from = row == startRow ? rawIndex(raw, startColumn) : 0;
		int to = row == endRow ? rawIndex(raw, endColumn) : raw.length();
		return raw.substring(from, Math.max(from, to));
	}

	static String shown(String raw) {
		return raw.indexOf('\t') < 0 ? raw : raw.replace("\t", TAB);
	}

	/** Index in the line of the file of a column of the displayed text */
	static int rawIndex(String raw, int column) {
		int i = 0;
		for (int at = 0; i < raw.length() && at < column; i++) {
			at += raw.charAt(i) == '\t' ? TAB_SPACES : 1;
		}
		return i;
	}

	/** Column nearest to the horizontal position x, measured from the start of the text */
	static int column(String text, int x, ToIntFunction<String> width) {
		int low = 0;
		int high = text.length();
		while (low < high) { // first column whose right side is at x or after it
			int middle = (low + high) >>> 1;
			if (width.applyAsInt(text.substring(0, middle + 1)) < x) {
				low = middle + 1;
			} else {
				high = middle;
			}
		}
		if (low < text.length() && x - width.applyAsInt(text.substring(0, low)) > width.applyAsInt(text.substring(0, low + 1)) - x) {
			low++; // past the middle of the character: the caret goes after it
		}
		if (low > 0 && low < text.length() && Character.isLowSurrogate(text.charAt(low))) {
			low--; // never in the middle of a pair
		}
		return low;
	}

	/** Columns [from, to) of the word around a column (letters, digits, underscore); a single character anywhere else */
	static int[] wordAt(String text, int column) {
		if (text.isEmpty()) {
			return new int[] { 0, 0 };
		}
		int at = Math.max(0, Math.min(column, text.length() - 1));
		if (!isWord(text.charAt(at))) {
			if (at > 0 && isWord(text.charAt(at - 1))) {
				at--; // click on the right half of the last letter
			} else {
				return new int[] { at, at + 1 };
			}
		}
		int from = at;
		int to = at + 1;
		while (from > 0 && isWord(text.charAt(from - 1))) {
			from--;
		}
		while (to < text.length() && isWord(text.charAt(to))) {
			to++;
		}
		return new int[] { from, to };
	}

	private static boolean isWord(char c) {
		return Character.isLetterOrDigit(c) || c == '_';
	}
}
