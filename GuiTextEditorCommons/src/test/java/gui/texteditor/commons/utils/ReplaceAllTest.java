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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Random;

import org.fife.ui.rtextarea.RTextArea;
import org.fife.ui.rtextarea.RTextScrollPane;
import org.fife.ui.rtextarea.SearchContext;
import org.fife.ui.rtextarea.SearchEngine;
import org.fife.ui.rtextarea.SearchResult;
import org.junit.Test;

import gui.texteditor.commons.om.Bookmarks;
import gui.texteditor.commons.om.ColumnTextArea;
import gui.texteditor.commons.om.EditorExtras;

public class ReplaceAllTest {

	@org.junit.Before
	public void undoIsOn() {
		gui.texteditor.commons.om.ColumnTextArea.UNDO_LIMIT = 4000; // another test of the same JVM may have left it at 0
	}

	private static SearchContext context(String find, String replace, boolean regex) {
		SearchContext context = new SearchContext(find);
		context.setReplaceWith(replace);
		context.setRegularExpression(regex);
		context.setMarkAll(false);
		return context;
	}

	private static String run(String text, SearchContext context) {
		RTextArea area = new RTextArea();
		area.setText(text);
		area.discardAllEdits();
		SearchResult result = ReplaceAll.run(area, context);
		String after = area.getText();
		if (result.getCount() > 0) {
			area.undoLastAction();
			assertEquals("one undo", text, area.getText());
		}
		return after;
	}

	@Test
	public void itGivesTheSameTextAsTheLibrary() {
		Random random = new Random(7);
		String[][] searches = { { "ab", "x" }, { "a", "aa" }, { "B", "" }, { "b a", "c\nc" }, { "a+", "<$0>", "r" }, { "(a)(b)", "$2$1", "r" },
				{ "[ab] ", "\\t", "r" }, { "\\n", ";", "r" }, { "b.b", "$", "" }, { "a(?=b)", "-", "r" } };
		for (int i = 0; i < 3000; i++) {
			StringBuilder text = new StringBuilder();
			for (int k = random.nextInt(25); k > 0; k--) {
				text.append("abAB \n\u00e8".charAt(random.nextInt(7)));
			}
			String[] s = searches[random.nextInt(searches.length)];
			SearchContext context = context(s[0], s[1], s.length > 2 && s[2].equals("r"));
			context.setMatchCase(random.nextBoolean());
			context.setWholeWord(!context.isRegularExpression() && random.nextBoolean());
			RTextArea library = new RTextArea();
			library.setText(text.toString());
			SearchResult expected = SearchEngine.replaceAll(library, context.clone());
			RTextArea mine = new RTextArea();
			mine.setText(text.toString());
			SearchResult result = ReplaceAll.run(mine, context);
			String what = "[" + text + "] " + context;
			assertEquals(what, library.getText(), mine.getText());
			assertEquals(what, expected.getCount(), result.getCount());
		}
	}

	@Test
	public void theCaretGoesAfterTheLastReplacement() {
		RTextArea area = new RTextArea();
		area.setText("one two one two");
		ReplaceAll.run(area, context("one", "three", false));
		assertEquals("three two three".length(), area.getCaretPosition());
	}

	/** Too many for one edit each: the text between them is written again, and the bookmarks are put back */
	@Test(timeout = 20000)
	public void someHundredThousandMatchesKeepTheBookmarks() {
		StringBuilder text = new StringBuilder();
		for (int i = 0; i < 100000; i++) {
			text.append("aba ").append(i % 10 == 9 ? "\n" : "");
		}
		ColumnTextArea area = new ColumnTextArea(false);
		RTextScrollPane scroll = new RTextScrollPane(area);
		area.setText(text.toString());
		area.discardAllEdits();
		EditorExtras.installBookmarks(scroll);
		Bookmarks.restore(area, Arrays.asList(0, 500, 9000));
		assertEquals(200000, ReplaceAll.run(area, context("a", "x\ny", false)).getCount());
		assertEquals(text.toString().replace("a", "x\ny"), area.getText());
		assertEquals(Arrays.asList(0, 500 * 21, 9000 * 21), Bookmarks.lines(area));
		area.undoLastAction();
		assertEquals(text.toString(), area.getText());
	}

	@Test
	public void theStartOfEveryLine() {
		assertEquals("> a\n> b\n", run("a\nb\n", context("^", "> ", true)));
		assertEquals("a;\nb;", run("a\nb", context("$", ";", true)));
		assertEquals("only the first one of the line", "Xaa\nXb", run("aaa\nab", context("^a", "X", true)));
	}

	@Test
	public void aWrongReplacementChangesNothing() {
		RTextArea area = new RTextArea();
		area.setText("a a a");
		try {
			ReplaceAll.run(area, context("a", "$5", true));
			fail("there is no group 5");
		} catch (IndexOutOfBoundsException e) {
			assertEquals("a a a", area.getText());
		}
		assertFalse(ReplaceAll.run(area, context("(", "x", true)).wasFound());
	}

	/** More than a minute before */
	@Test(timeout = 20000)
	public void manyMatchesInABigText() {
		StringBuilder text = new StringBuilder();
		for (int i = 0; i < 15000; i++) {
			text.append("class A").append(i).append(" { int f(int x) { return x + 1; } // comment\n}\n");
		}
		String after = run(text.toString(), context("1", "22", false));
		assertEquals(text.toString().replace("1", "22"), after);
	}
}
