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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import javax.swing.JTextArea;

import org.fife.ui.rtextarea.SearchContext;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** An expression that would block the window for ever is refused, the others run */
public class RegexGuardTest {

	private long limit;

	@Before
	public void shortLimit() {
		limit = RegexGuard.limitMillis;
		RegexGuard.limitMillis = 300;
	}

	@After
	public void limitBack() {
		RegexGuard.limitMillis = limit;
	}

	private static String repeat(char c, int times) {
		char[] chars = new char[times];
		Arrays.fill(chars, c);
		return new String(chars);
	}

	private static SearchContext context(String text, boolean regex, boolean forward) {
		SearchContext context = new SearchContext(text);
		context.setRegularExpression(regex);
		context.setSearchForward(forward);
		context.setMarkAll(false);
		return context;
	}

	private static boolean runs(String text, int caret, SearchContext context, boolean all) {
		JTextArea area = new JTextArea(text);
		area.setCaretPosition(caret);
		return RegexGuard.canRun(area, context, all);
	}

	@Test(timeout = 20000)
	public void endlessExpressionsAreRefused() {
		String heavy = repeat('a', 60);
		assertFalse(runs(heavy, 0, context("(a*)*b", true, true), false));
		assertFalse(runs("ab\n" + heavy, 0, context("(a*)*b", true, true), true));
		assertFalse("after the caret", runs("ab\n" + heavy, 2, context("(a*)*b", true, true), false));
		assertFalse("before the caret", runs("ab\n" + heavy + "\n", 64, context("(a*)*b", true, false), false));
		assertFalse("too deep", runs(repeat('a', 3000000), 0, context("(a|c)*b", true, true), false));
	}

	@Test
	public void theOthersRun() {
		assertTrue(runs("one two", 7, context("o|(x", true, true), true)); // not valid: the editor tells it
		assertTrue(runs(repeat('a', 60), 0, context("(a*)*b", false, true), true));
		assertTrue(runs("one two", 7, context("o", true, true), false));
		assertTrue(runs("one two", 0, context("o", true, false), false));
		assertTrue(runs("one two\n\n", 3, context("^", true, false), true));
		assertTrue(runs("", 0, context(".*", true, true), true));
	}
}
