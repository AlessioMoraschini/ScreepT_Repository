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

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.regex.Pattern;

import javax.swing.SwingUtilities;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rtextarea.SearchContext;
import org.fife.ui.rtextarea.SearchEngine;
import org.junit.Test;

public class TextFinderTest {

	private static final String TEXT = "Alpha beta alpha\nALPHA alphabet _alpha_ 1alpha alpha1\n\nbeta.alpha(x) a.b aXb\n"
			+ "alpha-alpha alpha\n  indented alpha\nalpha"
			+ "\nperch\u00e9 PERCH\u00c9 perch\u00e9no \u00e8 \u00c8 citt\u00e0 \uD83D\uDE00alpha\uD83D\uDE00 \u00e9alpha";

	private static SearchContext context(String text, boolean matchCase, boolean wholeWord, boolean regex) {
		SearchContext c = new SearchContext(text);
		c.setMatchCase(matchCase);
		c.setWholeWord(wholeWord);
		c.setRegularExpression(regex);
		c.setMarkAll(true);
		return c;
	}

	private static int[] find(String text, SearchContext c) {
		return TextFinder.find(text, TextFinder.toPattern(c), TextFinder.checksWords(c), 100000, () -> false);
	}

	/** The panel must list what the editor highlights */
	@Test
	public void sameMatchesAsTheEditor() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			String[] searches = { "alpha", "Alpha", "beta", "a", "a.b", "^alpha", "alpha$", "^\\s*indented", "alpha|beta",
					"a\\w+", "\\balpha\\b", "x*", "-", "(x)", "perch\u00e9", "\u00e8", "citt\u00e0", "\uD83D\uDE00", "perch." };
			RSyntaxTextArea area = new RSyntaxTextArea(TEXT);
			for (String search : searches) {
				for (int options = 0; options < 8; options++) {
					boolean regex = (options & 4) != 0;
					if (!regex && (search.startsWith("^") || search.contains("\\") || search.contains("*"))) {
						continue;
					}
					SearchContext c = context(search, (options & 1) != 0, (options & 2) != 0, regex);
					if (TextFinder.toPattern(c) == null) {
						continue;
					}
					int expected = SearchEngine.markAll(area, c).getMarkedCount();
					assertEquals(search + " options " + options, expected, find(TEXT, c).length / 2);
				}
			}
		});
	}

	@Test
	public void badOrEmptyExpressionHasNoPattern() {
		assertNull(TextFinder.toPattern(context("(", false, false, true)));
		assertNull(TextFinder.toPattern(context("", false, false, false)));
	}

	@Test
	public void stopsAtTheLimit() {
		assertArrayEquals(new int[] { 0, 1, 1, 2 }, TextFinder.find("aaaa", Pattern.compile("a"), false, 2, () -> false));
	}

	@Test(timeout = 20000)
	public void aSlowExpressionCanBeStopped() {
		StringBuilder text = new StringBuilder();
		for (int i = 0; i < 40000; i++) {
			text.append('a');
		}
		long start = System.currentTimeMillis();
		int[] found = TextFinder.find(text, Pattern.compile("a*a*a*b"), false, 10, () -> System.currentTimeMillis() - start > 200);
		assertEquals(0, found.length);
		assertTrue(System.currentTimeMillis() - start < 10000);
	}
}
