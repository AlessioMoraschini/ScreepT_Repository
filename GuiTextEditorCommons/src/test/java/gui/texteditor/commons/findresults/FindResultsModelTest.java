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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.regex.Pattern;

import org.junit.Test;

public class FindResultsModelTest {

	private static FindResultsModel.Group group(String text, String search) {
		return new FindResultsModel.Group("k", "file", text, TextFinder.find(text, Pattern.compile(Pattern.quote(search)), false, 1000, () -> false));
	}

	private static String repeat(char c, int times) {
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < times; i++) {
			b.append(c);
		}
		return b.toString();
	}

	private static String marked(FindResultsModel.Snippet s) {
		return s.text.substring(s.from, s.to);
	}

	@Test
	public void linesAndPositions() {
		FindResultsModel.Group g = group("x one\ny\n\tx two x\n", "x");
		assertEquals(3, g.count());
		assertEquals(0, g.line(0));
		assertEquals(2, g.line(1));
		assertEquals(2, g.line(2));
		assertEquals(" x two x", g.snippet(2).text);
		assertEquals("x", marked(g.snippet(2)));
		assertEquals(7, g.snippet(2).from);
	}

	@Test
	public void aLineUpTo300IsWhole() {
		String line = repeat('a', 149) + "KEY" + repeat('b', 148);
		assertEquals(line, group(line, "KEY").snippet(0).text);
	}

	@Test
	public void aLongerLineIsCutAroundTheMatch() {
		String line = repeat('a', 400) + "KEY" + repeat('b', 400);
		FindResultsModel.Snippet s = group("before\n" + line + "\nafter", "KEY").snippet(0);
		assertEquals("\u2026" + repeat('a', 150) + "KEY" + repeat('b', 150) + "\u2026", s.text);
		assertEquals("KEY", marked(s));
		s = group("KEY" + repeat('b', 400), "KEY").snippet(0);
		assertEquals("KEY" + repeat('b', 150) + "\u2026", s.text);
		assertEquals("KEY", marked(s));
	}

	@Test
	public void theCutNeverSplitsACharacterInTwo() {
		String smile = "\uD83D\uDE00";
		String line = repeat('a', 100) + smile + repeat('a', 149) + "KEY" + repeat('b', 149) + smile + repeat('b', 100);
		String shown = group(line, "KEY").snippet(0).text;
		for (int i = 0; i < shown.length(); i++) {
			if (Character.isHighSurrogate(shown.charAt(i))) {
				assertTrue(Character.isLowSurrogate(shown.charAt(++i)));
			} else {
				assertFalse(Character.isLowSurrogate(shown.charAt(i)));
			}
		}
	}

	@Test
	public void aMatchOverMoreLinesMarksTheFirst() {
		FindResultsModel.Snippet s = new FindResultsModel.Group("k", "f", "ab\ncd", new int[] { 1, 4 }).snippet(0);
		assertEquals("ab", s.text);
		assertEquals("b", marked(s));
	}

	@Test
	public void filesCloseAndOpen() {
		FindResultsModel model = new FindResultsModel();
		model.add(group("x x", "x"));
		model.add(group("x x x", "x"));
		assertEquals(7, model.getSize());
		assertEquals(-1, model.matchOf(3));
		assertEquals(1, model.groupOf(3));
		model.setCollapsed(0, true);
		assertEquals(5, model.getSize());
		assertEquals(1, model.groupOf(1));
		assertEquals(0, model.matchOf(2));
		model.setAllCollapsed(true);
		assertEquals(2, model.getSize());
		model.setAllCollapsed(false);
		assertEquals(7, model.getSize());
		model.clear();
		assertEquals(0, model.getSize());
	}
}
