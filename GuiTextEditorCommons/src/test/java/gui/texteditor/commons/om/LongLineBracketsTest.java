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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.EventQueue;
import java.awt.event.ActionEvent;
import java.lang.reflect.Field;
import java.util.concurrent.Callable;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.RSyntaxUtilities;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.junit.Before;
import org.junit.Test;

/** The matching bracket, in normal files and where looking for it stopped the window: 400 KB on one line took 10 seconds */
public class LongLineBracketsTest {

	private static final int FAST = 1000;
	private ColumnTextArea area;

	private static String json(int length) {
		StringBuilder text = new StringBuilder("[");
		while (text.length() < length) {
			text.append("{\"name\":\"x\",\"list\":[1,2,{\"a\":true}],\"text\":\"word\"},");
		}
		return text.append("0]").toString();
	}

	@Before
	public void area() throws Exception {
		EventQueue.invokeAndWait(() -> {
			area = new ColumnTextArea(false);
			area.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_JSON);
			area.setSize(600, 400);
		});
	}

	private void text(String text) throws Exception {
		EventQueue.invokeAndWait(() -> {
			area.setBracketMatchingEnabled(false);
			area.setText(text);
			area.setCaretPosition(0);
			area.setBracketMatchingEnabled(true);
		});
	}

	private static void fast(String what, Runnable action) throws Exception {
		long[] time = new long[1];
		EventQueue.invokeAndWait(() -> {
			long start = System.nanoTime();
			action.run();
			time[0] = (System.nanoTime() - start) / 1000000;
		});
		assertTrue(what + ": " + time[0] + " ms", time[0] < FAST);
	}

	private <T> T ask(Callable<T> question) throws Exception {
		Object[] answer = new Object[1];
		EventQueue.invokeAndWait(() -> {
			try {
				answer[0] = question.call();
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		});
		@SuppressWarnings("unchecked")
		T given = (T) answer[0];
		return given;
	}

	/** Where the library sees the other bracket, with the caret there; -1 if it does not */
	private int match(int caret) throws Exception {
		return ask(() -> {
			area.setCaretPosition(caret);
			return RSyntaxUtilities.getMatchingBracketPosition(area, null).y;
		});
	}

	private Object painted() throws Exception {
		Field match = RSyntaxTextArea.class.getDeclaredField("match");
		match.setAccessible(true);
		return ask(() -> match.get(area));
	}

	@Test(timeout = 90000)
	public void theEndOfALongLineDoesNotStopTheWindow() throws Exception {
		String text = json(400000);
		text(text);
		fast("caret at the end", () -> area.setCaretPosition(text.length()));
		assertEquals(text.length(), ask(() -> area.getCaretPosition()).intValue());
		fast("theme", () -> area.setSyntaxScheme(area.getSyntaxScheme()));
		fast("both brackets", () -> area.setPaintMatchedBracketPair(!area.getPaintMatchedBracketPair()));
		fast("typing a bracket", () -> area.getActionMap().get("RSTA.CloseCurlyBraceAction")
				.actionPerformed(new ActionEvent(area, ActionEvent.ACTION_PERFORMED, "}")));
		assertEquals(text + "}", ask(() -> area.getText()));
	}

	@Test(timeout = 90000)
	public void aFileOpenedWithTheCaretAtItsEnd() throws Exception {
		String text = json(400000);
		text(text); // the first time the colors of the line take a second or two, whatever the caret
		fast("text with the caret at the end", () -> area.setText(text));
	}

	@Test(timeout = 90000)
	public void theBracketBelowALongLine() throws Exception {
		String text = "[\n" + json(400000) + "\n]";
		text(text);
		fast("caret after the last bracket", () -> area.setCaretPosition(text.length()));
	}

	@Test(timeout = 90000)
	public void aBracketInsideATextDoesNotCount() throws Exception {
		String text = json(400000) + ",{\"text\":\"[[ not code\"}]";
		text(text);
		fast("caret after the last bracket", () -> area.setCaretPosition(text.length()));
	}

	@Test
	public void normalTextsAndNearBracketsAreMatched() throws Exception {
		String lines = json(400000).replace("},", "},\n");
		text(lines);
		assertEquals(0, match(lines.length()));
		assertEquals(lines.length() - 1, match(1));
		String line = json(400000);
		text(line);
		assertEquals(line.length() - 1, match(1));
		int close = line.indexOf("]", 300000), open = line.lastIndexOf("[", close);
		assertEquals(open, match(close + 1));
		assertEquals(close, match(open + 1));
	}

	@Test
	public void itGoesOffAndOnAndTheChoiceOfTheUserStays() throws Exception {
		String text = "[1]\n" + json(400000);
		text(text);
		for (int i = 0; i < 3; i++) {
			assertEquals(0, match(3));
			assertNotNull(painted());
			assertEquals(-1, match(text.length()));
			assertNull("the old pair stays painted", painted());
			assertTrue(ask(() -> area.isBracketMatchingEnabled()));
		}
		EventQueue.invokeAndWait(() -> area.setBracketMatchingEnabled(false));
		match(text.length());
		match(3);
		assertFalse(ask(() -> area.isBracketMatchingEnabled()));
	}
}
