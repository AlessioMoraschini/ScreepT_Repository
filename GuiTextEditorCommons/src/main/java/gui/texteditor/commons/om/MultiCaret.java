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
package gui.texteditor.commons.om;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import javax.swing.SwingUtilities;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import javax.swing.text.DocumentFilter;

import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import gui.texteditor.commons.utils.SequenceNumbers;
import various.common.light.gui.ShortcutKeys;

/**
 * Several carets in the same text: Ctrl+Shift+click adds (or removes) one, Esc or a click removes them all. "Select next
 * occurrence" selects the word under the caret and then, at every call, the next occurrence of the selected text: the
 * occurrences become several selections.
 * What is typed, pasted, deleted (Backspace, Delete) or inserted by Enter happens at every caret (and replaces every selection),
 * and Left, Right, Up, Down, Home and End move them all. Selecting by hand, or any change that does not come from the carets
 * (undo, a transformation of the text), goes back to a single caret.
 */
public final class MultiCaret {

	private final ColumnTextArea area;
	/** Carets and selections other than the main one: start -> end (equal for a plain caret), sorted and not overlapping */
	private final TreeMap<Integer, Integer> extras = new TreeMap<Integer, Integer>();
	private final CaretFilter filter = new CaretFilter();
	/** True while the filter edits the document: those changes are ours, the others reset the carets */
	private boolean inFilter;
	private int previousDot;
	private int currentDot;
	private Document watched;
	/** A Ctrl+Shift+click is being turned into a caret */
	private boolean pendingToggle;
	/** Selection of the main caret made by "select next occurrence": it must not reset the other carets (-1 = none) */
	private int ownStart = -1;
	private int ownEnd = -1;
	/** The occurrences are searched as whole words (the first one was the word under the caret) */
	private boolean wholeWord;

	private final DocumentListener outsideChanges = new DocumentListener() {
		@Override
		public void insertUpdate(DocumentEvent e) {
			external();
		}

		@Override
		public void removeUpdate(DocumentEvent e) {
			external();
		}

		@Override
		public void changedUpdate(DocumentEvent e) {
			// style changes do not move anything
		}

		private void external() {
			if (!inFilter && !extras.isEmpty()) {
				SwingUtilities.invokeLater(() -> clear());
			}
		}
	};

	MultiCaret(ColumnTextArea area) {
		this.area = area;
		area.addCaretListener(e -> {
			previousDot = currentDot;
			currentDot = e.getDot();
			if (!extras.isEmpty() && !inFilter) {
				if (e.getDot() != e.getMark()) {
					if (!isOwn(e.getDot(), e.getMark())) {
						// selecting by hand: back to one caret (unless it is the click that adds a caret, handled when it runs)
						SwingUtilities.invokeLater(() -> {
							if (!pendingToggle && !isOwn(area.getSelectionStart(), area.getSelectionEnd())
									&& area.getSelectionStart() != area.getSelectionEnd()) {
								clear();
							}
						});
					}
				} else if (extras.remove(e.getDot()) != null) {
					area.repaint();
				}
			}
		});
		area.addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				if (!SwingUtilities.isLeftMouseButton(e)) {
					return;
				}
				if (ShortcutKeys.isCtrlDown(e) && e.isShiftDown() && !e.isAltDown()) {
					final int clicked = area.viewToModel(e.getPoint());
					pendingToggle = true;
					SwingUtilities.invokeLater(() -> {
						try {
							toggleAt(clicked);
						} finally {
							pendingToggle = false;
						}
					});
				} else if (!extras.isEmpty()) {
					clear();
				}
			}
		});
		area.addKeyListener(new KeyAdapter() {
			@Override
			public void keyPressed(KeyEvent e) {
				if (!extras.isEmpty()) {
					onKey(e);
				}
			}
		});
		area.addPropertyChangeListener("document", e -> {
			clear();
			watch();
		});
		watch();
	}

	private void watch() {
		if (watched != null) {
			watched.removeDocumentListener(outsideChanges);
		}
		watched = area.getDocument();
		watched.addDocumentListener(outsideChanges);
	}

	public boolean hasExtras() {
		return !extras.isEmpty();
	}

	public int count() {
		return extras.size() + 1;
	}

	private boolean isOwn(int a, int b) {
		return ownStart >= 0 && Math.min(a, b) == ownStart && Math.max(a, b) == ownEnd;
	}

	/** False when somebody else filters the document: it is not safe to edit at several places */
	private boolean canFilter() {
		if (!(area.getDocument() instanceof AbstractDocument)) {
			return false;
		}
		DocumentFilter other = ((AbstractDocument) area.getDocument()).getDocumentFilter();
		return other == null || other == filter;
	}

	/** Adds a caret at the offset (the main one stays where it is), or removes it when there is already one */
	public void toggleAt(int offset) {
		if (!canFilter()) {
			return;
		}
		// the click has already moved the main caret: the previous position is the real one
		int main = currentDot == offset ? previousDot : currentDot;
		int length = area.getDocument().getLength();
		offset = Math.max(0, Math.min(length, offset));
		if (offset == main) {
			return;
		}
		if (extras.remove(offset) == null) {
			extras.put(offset, offset);
		}
		if (area.getCaretPosition() != main) {
			area.setCaretPosition(main);
		}
		if (extras.isEmpty()) {
			clear();
		} else {
			((AbstractDocument) area.getDocument()).setDocumentFilter(filter);
		}
		area.repaint();
	}

	/**
	 * Without a selection selects the word under the caret; with one, adds the next occurrence of the selected text
	 * (the new one becomes the main selection and the view goes there). Returns false when there is nothing to add.
	 */
	public boolean selectNext() {
		if (!canFilter()) {
			return false;
		}
		String text = area.getText();
		int start = area.getSelectionStart();
		int end = area.getSelectionEnd();
		if (start == end) {
			int[] word = wordAt(text, area.getCaretPosition());
			if (word == null) {
				return false;
			}
			wholeWord = true;
			select(word[0], word[1]);
			return true;
		}
		if (extras.isEmpty() && !isOwn(start, end)) {
			wholeWord = false; // the user chose the text: any occurrence counts
		}
		String needle = text.substring(start, end);
		int found = findFree(text, needle, end, start, end);
		if (found < 0) {
			return false;
		}
		extras.put(start, end);
		((AbstractDocument) area.getDocument()).setDocumentFilter(filter);
		select(found, found + needle.length());
		area.repaint();
		return true;
	}

	private void select(int start, int end) {
		ownStart = start;
		ownEnd = end;
		area.select(start, end);
	}

	private static boolean isWordChar(char c) {
		return Character.isLetterOrDigit(c) || c == '_';
	}

	private static int[] wordAt(String text, int caret) {
		int s = Math.min(caret, text.length());
		int e = s;
		while (s > 0 && isWordChar(text.charAt(s - 1))) {
			s--;
		}
		while (e < text.length() && isWordChar(text.charAt(e))) {
			e++;
		}
		return s == e ? null : new int[] {s, e};
	}

	/** First occurrence of the needle after "from" (then from the start of the text) that is not already selected */
	private int findFree(String text, String needle, int from, int mainStart, int mainEnd) {
		int pos = from;
		for (int pass = 0; pass < 2; pass++) {
			int idx;
			while ((idx = text.indexOf(needle, pos)) >= 0) {
				if (pass == 1 && idx >= from) {
					break; // back where we started
				}
				if (isFree(text, idx, idx + needle.length(), mainStart, mainEnd)) {
					return idx;
				}
				pos = idx + 1;
			}
			pos = 0;
		}
		return -1;
	}

	private boolean isFree(String text, int start, int end, int mainStart, int mainEnd) {
		if (start < mainEnd && mainStart < end) {
			return false;
		}
		Map.Entry<Integer, Integer> before = extras.floorEntry(start);
		if (before != null && before.getValue() > start) {
			return false;
		}
		Integer next = extras.ceilingKey(start);
		if (next != null && next < end) {
			return false;
		}
		if (wholeWord) {
			if (start > 0 && isWordChar(text.charAt(start - 1))) {
				return false;
			}
			if (end < text.length() && isWordChar(text.charAt(end))) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Inserts a text at every caret, in the order of the text (the main one included), for the numbers of the column editor.
	 * The selections, if any, are replaced. Returns false when there are no other carets.
	 */
	public boolean insertSequence(SequenceNumbers numbers) {
		if (extras.isEmpty()) {
			return false;
		}
		int selStart = area.getSelectionStart();
		int selEnd = area.getSelectionEnd();
		List<int[]> list = new ArrayList<int[]>();
		for (Map.Entry<Integer, Integer> e : extras.entrySet()) {
			list.add(new int[] {e.getKey(), e.getValue()});
		}
		int[] mainRange = selEnd > selStart ? new int[] {selStart, selEnd} : new int[] {area.getCaretPosition(), area.getCaretPosition()};
		list.add(mainRange);
		Collections.sort(list, (a, b) -> Integer.compare(a[0], b[0]));
		String[] texts = numbers.texts(list.size());
		inFilter = true;
		area.beginAtomicEdit();
		try {
			replaceRanges(null, list.toArray(new int[0][]), list.indexOf(mainRange), texts, null);
		} catch (BadLocationException e) {
			clear();
		} finally {
			area.endAtomicEdit();
			inFilter = false;
			area.repaint();
		}
		return true;
	}

	public void clear() {
		extras.clear();
		ownStart = -1;
		ownEnd = -1;
		wholeWord = false;
		if (area.getDocument() instanceof AbstractDocument && ((AbstractDocument) area.getDocument()).getDocumentFilter() == filter) {
			((AbstractDocument) area.getDocument()).setDocumentFilter(null);
		}
		area.repaint();
	}

	void paint(Graphics g) {
		if (extras.isEmpty()) {
			return;
		}
		Color selection = area.getSelectionColor();
		Color highlight = new Color(selection.getRed(), selection.getGreen(), selection.getBlue(), 110);
		for (Map.Entry<Integer, Integer> range : extras.entrySet()) {
			try {
				if (range.getValue() > range.getKey()) {
					g.setColor(highlight);
					fillSelection(g, range.getKey(), range.getValue());
				}
				g.setColor(area.getCaretColor());
				Rectangle r = area.modelToView(range.getValue());
				if (r != null) {
					g.fillRect(r.x, r.y, 2, r.height);
				}
			} catch (BadLocationException e) {
				// the caret is gone with the text: dropped at the next change
			}
		}
	}

	private void fillSelection(Graphics g, int start, int end) throws BadLocationException {
		int firstLine = area.getLineOfOffset(start);
		int lastLine = area.getLineOfOffset(end);
		for (int line = firstLine; line <= lastLine; line++) {
			int from = Math.max(start, area.getLineStartOffset(line));
			int to = Math.min(end, area.getLineEndOffset(line) - (line == area.getLineCount() - 1 ? 0 : 1));
			Rectangle a = area.modelToView(from);
			Rectangle b = area.modelToView(to);
			if (a != null && b != null) {
				int right = line == lastLine ? b.x : Math.max(b.x, area.getWidth() - 2);
				g.fillRect(a.x, a.y, Math.max(2, right - a.x), a.height);
			}
		}
	}

	private void onKey(KeyEvent e) {
		int code = e.getKeyCode();
		if (code == KeyEvent.VK_ESCAPE) {
			clear();
			return;
		}
		boolean modifiers = e.isShiftDown() || e.isAltDown() || e.isMetaDown() || ShortcutKeys.isCtrlDown(e);
		boolean movement = code == KeyEvent.VK_LEFT || code == KeyEvent.VK_RIGHT || code == KeyEvent.VK_UP || code == KeyEvent.VK_DOWN
				|| code == KeyEvent.VK_HOME || code == KeyEvent.VK_END;
		if (code == KeyEvent.VK_PAGE_UP || code == KeyEvent.VK_PAGE_DOWN || (movement && modifiers)) {
			clear();
		} else if (movement) {
			move(code);
		}
	}

	private void move(int code) {
		try {
			int length = area.getDocument().getLength();
			TreeMap<Integer, Integer> moved = new TreeMap<Integer, Integer>();
			for (Map.Entry<Integer, Integer> range : extras.entrySet()) {
				int s = range.getKey();
				int c = range.getValue();
				boolean selected = c > s;
				int line = area.getLineOfOffset(c);
				int lineStart = area.getLineStartOffset(line);
				int target = c;
				switch (code) {
					case KeyEvent.VK_LEFT:
						target = selected ? s : Math.max(0, c - 1);
						break;
					case KeyEvent.VK_RIGHT:
						target = selected ? c : Math.min(length, c + 1);
						break;
					case KeyEvent.VK_HOME:
						int indent = indentEnd(lineStart, area.getLineEndOffset(line));
						target = c != indent ? indent : lineStart;
						break;
					case KeyEvent.VK_END:
						target = Math.min(length, area.getLineEndOffset(line) - (line == area.getLineCount() - 1 ? 0 : 1));
						break;
					default:
						int otherLine = code == KeyEvent.VK_UP ? line - 1 : line + 1;
						if (otherLine >= 0 && otherLine < area.getLineCount()) {
							int otherStart = area.getLineStartOffset(otherLine);
							int otherEnd = area.getLineEndOffset(otherLine) - (otherLine == area.getLineCount() - 1 ? 0 : 1);
							target = Math.min(otherEnd, otherStart + (c - lineStart));
						}
						break;
				}
				moved.put(target, target);
			}
			extras.clear();
			extras.putAll(moved);
			ownStart = -1; // the main selection collapses too
			ownEnd = -1;
			area.repaint();
		} catch (BadLocationException e1) {
			clear();
		}
	}

	private int indentEnd(int lineStart, int lineEnd) throws BadLocationException {
		int i = lineStart;
		String text = area.getText(lineStart, lineEnd - lineStart);
		while (i - lineStart < text.length() && (text.charAt(i - lineStart) == ' ' || text.charAt(i - lineStart) == '\t')) {
			i++;
		}
		return i;
	}

	/**
	 * Replaces each range [start, end) (sorted, not overlapping) with its text and leaves a caret after every one of them.
	 * @param mainIndex the range of the main caret: its caret is kept by the document, not by the extras
	 * @param fb the filter bypass, or null to edit through the document (the filter lets our own edits through)
	 */
	private void replaceRanges(DocumentFilter.FilterBypass fb, int[][] ranges, int mainIndex, String[] texts, AttributeSet attrs)
			throws BadLocationException {
		for (int i = ranges.length - 1; i >= 0; i--) {
			int len = ranges[i][1] - ranges[i][0];
			if (len == 0 && texts[i].isEmpty()) {
				continue;
			}
			if (fb != null) {
				fb.replace(ranges[i][0], len, texts[i], attrs);
			} else if (len > 0) {
				area.getDocument().remove(ranges[i][0], len);
				if (!texts[i].isEmpty()) {
					area.getDocument().insertString(ranges[i][0], texts[i], attrs);
				}
			} else {
				area.getDocument().insertString(ranges[i][0], texts[i], attrs);
			}
		}
		TreeMap<Integer, Integer> next = new TreeMap<Integer, Integer>();
		int delta = 0;
		int main = -1;
		for (int i = 0; i < ranges.length; i++) {
			int position = ranges[i][0] + delta + texts[i].length();
			delta += texts[i].length() - (ranges[i][1] - ranges[i][0]);
			if (i != mainIndex) {
				next.put(position, position);
			} else {
				main = position;
			}
		}
		next.remove(main); // two carets that meet become one: the next key would be typed twice there
		extras.clear();
		extras.putAll(next);
		ownStart = -1;
		ownEnd = -1;
	}

	/** Applies to every caret what the document gets at the main one */
	private final class CaretFilter extends DocumentFilter {

		@Override
		public void insertString(FilterBypass fb, int offset, String text, AttributeSet attr) throws BadLocationException {
			replace(fb, offset, 0, text, attr);
		}

		@Override
		public void remove(FilterBypass fb, int offset, int length) throws BadLocationException {
			replace(fb, offset, length, "", null);
		}

		@Override
		public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs) throws BadLocationException {
			String typed = text == null ? "" : text;
			if (inFilter || extras.isEmpty()) {
				super.replace(fb, offset, length, text, attrs);
				return;
			}
			int selStart = area.getSelectionStart();
			int selEnd = area.getSelectionEnd();
			boolean selection = selEnd > selStart;
			int main = area.getCaretPosition();
			List<int[]> ranges = new ArrayList<int[]>();
			int mainIndex = -1;
			String[] texts = null;
			if (selection && offset == selStart && length == selEnd - selStart) {
				// typing, pasting or deleting over the selections: each one is replaced
				for (Map.Entry<Integer, Integer> e : extras.entrySet()) {
					ranges.add(new int[] {e.getKey(), e.getValue()});
				}
				int[] mainRange = new int[] {selStart, selEnd};
				ranges.add(mainRange);
				Collections.sort(ranges, (a, b) -> Integer.compare(a[0], b[0]));
				mainIndex = ranges.indexOf(mainRange);
				texts = new String[ranges.size()];
				java.util.Arrays.fill(texts, typed);
			} else if (!selection && !hasSelections()) {
				boolean insertion = length == 0 && !typed.isEmpty() && offset == main;
				boolean removal = length > 0 && typed.isEmpty() && offset <= main && main <= offset + length;
				if (insertion) {
					for (int c : extras.keySet()) {
						ranges.add(new int[] {c, c});
					}
					int[] mainRange = new int[] {main, main};
					ranges.add(mainRange);
					Collections.sort(ranges, (a, b) -> Integer.compare(a[0], b[0]));
					mainIndex = ranges.indexOf(mainRange);
					texts = new String[ranges.size()];
					java.util.Arrays.fill(texts, typed);
				} else if (removal) {
					mainIndex = removalRanges(main, offset - main, length, ranges);
					texts = new String[ranges.size()];
					java.util.Arrays.fill(texts, "");
				}
			}
			if (texts == null) {
				SwingUtilities.invokeLater(() -> clear()); // not an edit at the carets (e.g. a part of a selection)
				super.replace(fb, offset, length, text, attrs);
				return;
			}
			inFilter = true;
			area.beginAtomicEdit();
			try {
				replaceRanges(fb, ranges.toArray(new int[0][]), mainIndex, texts, attrs);
			} finally {
				area.endAtomicEdit();
				inFilter = false;
				area.repaint();
			}
		}

		private boolean hasSelections() {
			for (Map.Entry<Integer, Integer> e : extras.entrySet()) {
				if (e.getValue() > e.getKey()) {
					return true;
				}
			}
			return false;
		}

		/**
		 * Ranges removed at the carets by Backspace (relativeStart -1... ) or Delete (0...), the ones on the right taken first
		 * @return the index of the main caret in the ranges
		 */
		private int removalRanges(int main, int relativeStart, int length, List<int[]> ranges) {
			List<Integer> all = new ArrayList<Integer>(extras.keySet());
			all.add(main);
			Collections.sort(all);
			int docLength = area.getDocument().getLength();
			int[][] result = new int[all.size()][];
			int limit = docLength; // ranges of the carets on the right are already taken
			for (int i = all.size() - 1; i >= 0; i--) {
				int start = Math.max(0, all.get(i) + relativeStart);
				int end = Math.min(limit, all.get(i) + relativeStart + length);
				if (end < start) {
					end = start;
				}
				result[i] = new int[] {start, end};
				limit = start;
			}
			for (int[] r : result) {
				ranges.add(r);
			}
			return all.indexOf(main);
		}
	}
}
