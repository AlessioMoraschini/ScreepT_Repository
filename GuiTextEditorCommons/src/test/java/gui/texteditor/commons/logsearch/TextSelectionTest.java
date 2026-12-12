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
package gui.texteditor.commons.logsearch;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.prefs.Preferences;

import org.junit.Test;

/** Free text selection (columns, tabs, several lines, words) and the recent searches */
public class TextSelectionTest {

	@Test
	public void pointsInAnyOrderAndSeveralLines() {
		TextSelection s = new TextSelection();
		assertTrue(s.isEmpty());
		s.select(3, 2, 1, 4); // dragged upwards
		assertEquals(1, s.firstRow());
		assertEquals(3, s.lastRow());
		assertArrayEquals(new int[] { 4, 10 }, s.span(1, 10));
		assertArrayEquals(new int[] { 0, 10 }, s.span(2, 10));
		assertArrayEquals(new int[] { 0, 2 }, s.span(3, 10));
		assertNull(s.span(4, 10));
		s.select(1, 5, 1, 5);
		assertTrue(s.isEmpty());
		assertNull(s.span(1, 10));
	}

	@Test
	public void tabsAreCutFromTheLineAsItIsInTheFile() {
		String raw = "\tat a.b(c)";
		assertEquals("    at a.b(c)", TextSelection.shown(raw));
		TextSelection s = new TextSelection();
		s.select(0, 0, 0, 6);
		assertEquals("\tat", s.cut(0, raw));
		s.select(0, 4, 0, 99);
		assertEquals("at a.b(c)", s.cut(0, raw));
	}

	@Test
	public void columnUnderTheMouseAndWords() {
		java.util.function.ToIntFunction<String> width = t -> t.length() * 10;
		assertEquals(0, TextSelection.column("abcd", -30, width));
		assertEquals(1, TextSelection.column("abcd", 12, width));
		assertEquals(2, TextSelection.column("abcd", 17, width));
		assertEquals(4, TextSelection.column("abcd", 999, width));
		assertArrayEquals(new int[] { 4, 9 }, TextSelection.wordAt("job alice_1 x".replace("alice_1", "bob_1"), 5));
		assertArrayEquals(new int[] { 1, 2 }, TextSelection.wordAt("( )", 1));
		assertArrayEquals(new int[] { 0, 0 }, TextSelection.wordAt("", 3));
	}

	@Test
	public void recentSearchesNewestFirstAndBounded() throws Exception {
		Preferences node = Preferences.userRoot().node("screept/test-logsearch-history");
		try {
			SearchHistory history = new SearchHistory(node);
			history.add("  ");
			history.add("one");
			history.add("two");
			history.add("one");
			assertEquals(Arrays.asList("one", "two"), history.list());
			for (int i = 0; i < 30; i++) {
				history.add("s" + i);
			}
			assertEquals(SearchHistory.SIZE, history.list().size());
			assertEquals("s29", history.list().get(0));
			history.clear();
			assertTrue(history.list().isEmpty());
		} finally {
			node.removeNode();
		}
	}
}
