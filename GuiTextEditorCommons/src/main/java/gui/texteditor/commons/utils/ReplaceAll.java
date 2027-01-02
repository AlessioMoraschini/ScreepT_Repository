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
package gui.texteditor.commons.utils;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.text.AbstractDocument;
import javax.swing.text.BadLocationException;

import org.fife.ui.rsyntaxtextarea.DocumentRange;
import org.fife.ui.rtextarea.RTextArea;
import org.fife.ui.rtextarea.SearchContext;
import org.fife.ui.rtextarea.SearchEngine;
import org.fife.ui.rtextarea.SearchResult;

import gui.texteditor.commons.findresults.TextFinder;
import gui.texteditor.commons.om.Bookmarks;

/**
 * "Replace all" of the editor. The one of the library copies and reads the rest of the document again at every match: some thousands of them
 * in a file of 1 MB took minutes, with the window blocked.
 */
public final class ReplaceAll {

	/** Over this number one edit for each match takes seconds */
	private static final int MANY = 10000;

	private ReplaceAll() {
	}

	/**
	 * One step for undo; the caret goes after the last replacement, or stays where it is when nothing is found.
	 * @throws IndexOutOfBoundsException | IllegalArgumentException when the replacement is not valid: the text is not changed
	 */
	public static SearchResult run(RTextArea area, SearchContext context) {
		if (context.getMarkAll()) {
			area.clearMarkAllHighlights();
		}
		Pattern pattern = TextFinder.toPattern(context);
		if (pattern == null) {
			return new SearchResult();
		}
		String text = area.getText();
		boolean words = TextFinder.checksWords(context);
		String plain = context.getReplaceWith() == null ? "" : context.getReplaceWith();
		List<int[]> matches = new ArrayList<int[]>();
		List<String> replacements = new ArrayList<String>();
		int grown = 0;
		Matcher m = pattern.matcher(text);
		boolean more = m.find();
		while (more) {
			if (words && !TextFinder.isWholeWord(text, m.start(), m.end())) {
				more = m.start() < text.length() && m.find(m.start() + 1); // a whole word may start inside the rejected match
				continue;
			}
			String replacement = context.isRegularExpression() ? SearchEngine.getReplacementText(m, plain) : plain;
			matches.add(new int[] { m.start(), m.end() });
			replacements.add(replacement);
			grown += replacement.length() - (m.end() - m.start());
			more = m.find();
		}
		if (matches.isEmpty()) {
			return new SearchResult();
		}

		int last = matches.size() - 1;
		int end = matches.get(last)[1] + grown;
		AbstractDocument document = (AbstractDocument) area.getDocument();
		area.beginAtomicEdit();
		try {
			if (matches.size() > MANY) {
				inOneEdit(area, document, text, matches, replacements);
			} else {
				for (int i = last; i >= 0; i--) { // from the end: the positions before it stay good
					int[] match = matches.get(i);
					document.replace(match[0], match[1] - match[0], replacements.get(i), null);
				}
			}
		} catch (BadLocationException e) {
			throw new IllegalStateException(e);
		} finally {
			area.endAtomicEdit();
		}
		area.setCaretPosition(end);
		return new SearchResult(new DocumentRange(end - replacements.get(last).length(), end), matches.size(), 0);
	}

	/** From the first match to the last one. The bookmarks in the middle would all fall at the start: they are put back on their lines */
	private static void inOneEdit(RTextArea area, AbstractDocument document, String text, List<int[]> matches, List<String> replacements)
			throws BadLocationException {
		List<Integer> bookmarks = Bookmarks.lines(area);
		int[] starts = new int[bookmarks.size()]; // of the lines with a bookmark, then where they go
		for (int i = 0; i < starts.length; i++) {
			starts[i] = area.getLineStartOffset(bookmarks.get(i));
		}
		int from = matches.get(0)[0];
		int copied = from;
		int next = 0;
		StringBuilder changed = new StringBuilder();
		for (int i = 0; i < matches.size(); i++) {
			int[] match = matches.get(i);
			for (; next < starts.length && starts[next] <= match[0]; next++) {
				starts[next] += from + changed.length() - copied;
			}
			changed.append(text, copied, match[0]).append(replacements.get(i));
			copied = match[1];
		}
		for (; next < starts.length; next++) {
			starts[next] += from + changed.length() - copied;
		}
		document.replace(from, copied - from, changed.toString(), null);
		if (starts.length > 0) {
			List<Integer> lines = new ArrayList<Integer>();
			for (int start : starts) {
				lines.add(area.getLineOfOffset(Math.max(0, Math.min(document.getLength(), start))));
			}
			Bookmarks.restore(area, lines);
		}
	}
}
