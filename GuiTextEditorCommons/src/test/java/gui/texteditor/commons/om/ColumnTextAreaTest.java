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
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import javax.swing.JFrame;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.text.DefaultCaret;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.Highlighter;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TestRule;
import org.junit.runner.Description;
import org.junit.runners.model.Statement;

import resources.GeneralConfig;
import various.common.light.utility.string.StringWorker.EOL;

/**
 * The column (rectangular) text area: Notepad++ like block selection, typing / pasting / deleting on every line,
 * the clipboard guard and the tab guides. The area is laid out but never shown: positions come from modelToView,
 * so the tests do not depend on the font in use. Documents hold only \n line ends.
 */
public class ColumnTextAreaTest {

	private static final String EOLS = EOL.defaultEol.eol;
	private static final String GRID = "abcd\nefgh\nijkl";

	/**
	 * Every test runs on the event thread, like the code under test in the application: a text component edited from another thread
	 * gets its caret and selection corrected later by tasks queued on the event thread, which landed in the middle of a test when the
	 * computer was busy (a drag ended with the whole line selected, or with nothing selected).
	 */
	@Rule
	public final TestRule onTheEventThread = new TestRule() {
		@Override
		public Statement apply(final Statement base, Description description) {
			return new Statement() {
				@Override
				public void evaluate() throws Throwable {
					final Throwable[] failure = new Throwable[1];
					SwingUtilities.invokeAndWait(new Runnable() {
						@Override
						public void run() {
							try {
								base.evaluate();
							} catch (Throwable t) {
								failure[0] = t;
							}
						}
					});
					if (failure[0] != null) {
						throw failure[0];
					}
				}
			};
		}
	};

	@Before
	public void needsDisplay() {
		Assume.assumeFalse("needs a display server (windows are never shown)", GraphicsEnvironment.isHeadless());
		ColumnTextArea.UNDO_LIMIT = 4000; // another test of the same JVM may have left the limit of the tab configuration (0 = no undo)
	}

	/** A jump to a line out of view: its own bracket looked out of view too, and a popup with that line stayed over the window */
	@Test
	public void theBracketPopupIsNotForACaretOutOfView() throws Exception {
		StringBuilder text = new StringBuilder();
		for (int i = 0; i < 300; i++) {
			text.append("call(").append(i).append(");\n");
		}
		ColumnTextArea area = make(text.toString());
		JFrame window = new JFrame();
		try {
			window.add(new JScrollPane(area));
			window.setSize(500, 300);
			window.addNotify();
			window.validate();
			area.setShowMatchedBracketPopup(true);
			int last = area.getLineStartOffset(290);
			area.setCaretPosition(last);
			area.scrollRectToVisible(area.modelToView(last));
			assertTrue("the caret is in view", area.getShowMatchedBracketPopup());
			area.setCaretPosition(area.getLineEndOffset(19) - 2);
			assertFalse("the view has not followed the caret yet", area.getShowMatchedBracketPopup());
			area.scrollRectToVisible(area.modelToView(area.getCaretPosition()));
			assertTrue(area.getShowMatchedBracketPopup());
			area.setShowMatchedBracketPopup(false);
			assertFalse("the option still rules", area.getShowMatchedBracketPopup());
		} finally {
			window.dispose();
		}
	}

	// ------------------------------------------------------------------ helpers

	private static ColumnTextArea make(String text) {
		ColumnTextArea area = new ColumnTextArea(true);
		area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
		area.setTabSize(4);
		area.setText(text);
		area.setSize(800, 600);
		area.discardAllEdits();
		return area;
	}

	private static ColumnTextArea.ColumnSelectionCaret caret(ColumnTextArea area) {
		return (ColumnTextArea.ColumnSelectionCaret) area.getCaret();
	}

	private static int offset(ColumnTextArea area, int line, int column) throws Exception {
		return area.getLineStartOffset(line) + column;
	}

	/** x pixel of a column of a line (the line must be long enough) */
	private static int x(ColumnTextArea area, int line, int column) throws Exception {
		return area.modelToView(offset(area, line, column)).x;
	}

	private static int y(ColumnTextArea area, int line) throws Exception {
		return area.modelToView(area.getLineStartOffset(line)).y + 1;
	}

	/** the width the text area itself uses to turn a distance into padding spaces */
	private static int spaceWidth(ColumnTextArea area) {
		return area.getFontMetrics(area.getFont()).charWidth(' ');
	}

	/** x pixel that many spaces after the end of the first line (virtual space of the lines not longer than it) */
	private static int beyond(ColumnTextArea area, int spaces) throws Exception {
		int length = area.getLineEndOffset(0) - area.getLineStartOffset(0);
		if (area.getLineCount() > 1) {
			length--;
		}
		return x(area, 0, length) + spaces * spaceWidth(area);
	}

	/** Block selection by pixels, like an Alt drag */
	private static void selectPixels(ColumnTextArea area, int firstLine, int x1, int lastLine, int x2) throws Exception {
		caret(area).rectangularHighlight(new Point(x1, y(area, firstLine)), new Point(x2, y(area, lastLine)));
	}

	/** Block selection by columns of existing text */
	private static void selectBlock(ColumnTextArea area, int firstLine, int firstColumn, int lastLine, int lastColumn) throws Exception {
		selectPixels(area, firstLine, x(area, firstLine, firstColumn), lastLine, x(area, lastLine, lastColumn));
	}

	/** Several carets in a column (zero width block) */
	private static void caretColumn(ColumnTextArea area, int firstLine, int lastLine, int column) throws Exception {
		int x = x(area, firstLine, column);
		selectPixels(area, firstLine, x, lastLine, x);
	}

	private static MouseEvent mouse(Component source, int id, int x, int y, int clicks, int modifiers, int button) {
		return new MouseEvent(source, id, 0L, modifiers, x, y, clicks, false, button);
	}

	private static Object read(Object target, String field) throws Exception {
		Field f = ColumnTextArea.class.getDeclaredField(field);
		f.setAccessible(true);
		return f.get(target);
	}

	private static void write(Object target, String field, Object value) throws Exception {
		Field f = ColumnTextArea.class.getDeclaredField(field);
		f.setAccessible(true);
		f.set(target, value);
	}

	private static void runWithoutScroll(ColumnTextArea area, Runnable action) throws Exception {
		Method m = ColumnTextArea.class.getDeclaredMethod("runWithoutScroll", Runnable.class);
		m.setAccessible(true);
		m.invoke(area, action);
	}

	// ------------------------------------------------------------------ construction

	@Test
	public void rectangularModeIsTheDefaultAndSwitchesTheCaret() {
		ColumnTextArea area = new ColumnTextArea(true);
		assertTrue(area.isRectangularModeOn.get());
		assertTrue(area.getCaret() instanceof ColumnTextArea.ColumnSelectionCaret);
		assertEquals(GeneralConfig.DEF_CARET_BLINK_RATE, area.getCaret().getBlinkRate());

		area.setRectangularSelectionMode(false);
		assertFalse(area.isRectangularModeOn.get());
		assertFalse(area.getCaret() instanceof ColumnTextArea.ColumnSelectionCaret);
		assertTrue(area.getCaret() instanceof DefaultCaret);

		area.setRectangularSelectionMode(true);
		assertTrue(area.isRectangularModeOn.get());
		assertTrue(area.getCaret() instanceof ColumnTextArea.ColumnSelectionCaret);
	}

	@Test
	public void otherConstructorsBuildUsableAreas() {
		ColumnTextArea plain = new ColumnTextArea(false, null);
		assertFalse(plain.isRectangularModeOn.get());
		assertFalse(plain.getCaret() instanceof ColumnTextArea.ColumnSelectionCaret);

		ColumnTextArea sized = new ColumnTextArea(3, 40);
		assertEquals(3, sized.getRows());
		assertEquals(40, sized.getColumns());
		assertTrue(sized.getCaret() instanceof ColumnTextArea.ColumnSelectionCaret);
		assertEquals(GeneralConfig.DEF_CARET_BLINK_RATE, sized.getCaret().getBlinkRate());
	}

	@Test
	public void lineHeightIncludesTheInterline() {
		ColumnTextArea area = make("x");
		Font font = area.getFont();
		FontMetrics base = new JTextArea().getFontMetrics(font);
		FontMetrics metrics = area.getFontMetrics(font);
		assertEquals(base.getHeight() + ColumnTextArea.INTERLINE, metrics.getHeight());
		assertEquals(base.charWidth('a'), metrics.charWidth('a'));
	}

	@Test
	public void undoManagerHasTheLimitAndSurvivesDiscardKeepingTheHooks() {
		ColumnTextArea area = make("start");
		CustomUndoManager first = area.getUndoManager();
		assertNotNull(first);
		assertEquals(ColumnTextArea.UNDO_LIMIT, first.getLimit());
		Runnable beforeUndo = () -> { };
		Runnable beforeRedo = () -> { };
		Runnable afterUndo = () -> { };
		Runnable afterRedo = () -> { };
		first.setBeforeUndo(beforeUndo);
		first.setBeforeRedo(beforeRedo);
		first.setAfterUndo(afterUndo);
		first.setAfterRedo(afterRedo);

		area.discardAllEdits();

		CustomUndoManager second = area.getUndoManager();
		assertNotSame(first, second);
		assertEquals(ColumnTextArea.UNDO_LIMIT, second.getLimit());
		assertSame(beforeUndo, second.getBeforeUndo());
		assertSame(beforeRedo, second.getBeforeRedo());
		assertSame(afterUndo, second.getAfterUndo());
		assertSame(afterRedo, second.getAfterRedo());
		area.append("!");
		area.undoLastAction();
		assertEquals("start", area.getText());
	}

	// ------------------------------------------------------------------ block selection

	@Test
	public void noRectangleAtTheStart() throws Exception {
		ColumnTextArea area = make(GRID);
		assertFalse(area.hasRectangle());
		assertFalse(area.isCurrentSelectionRectangular());
		assertEquals(0, area.rectangularNumberOfSelectionRows());
		assertNull(area.getSelectedText());
		assertEquals(0, area.NumberOfSelectionRows());
	}

	@Test
	public void blockSelectionTakesTheSameColumnsOnEveryLine() throws Exception {
		ColumnTextArea area = make(GRID);

		selectBlock(area, 0, 1, 2, 3);

		assertTrue(area.hasRectangle());
		assertTrue(area.isCurrentSelectionRectangular());
		assertEquals(3, area.rectangularNumberOfSelectionRows());
		assertEquals(3, area.NumberOfSelectionRows());
		assertEquals("bc" + EOLS + "fg" + EOLS + "jk", area.getSelectedText());
		assertEquals("the text is untouched", GRID, area.getText());
	}

	@Test
	public void blockSelectionWorksInAnyDragDirection() throws Exception {
		ColumnTextArea area = make(GRID);
		// bottom right to top left: the points are normalized by the caller of the painter, the columns by the text area
		int x1 = x(area, 0, 1);
		int x2 = x(area, 0, 3);
		caret(area).rectangularHighlight(new Point(x2, y(area, 0)), new Point(x1, y(area, 2)));

		assertEquals("bc" + EOLS + "fg" + EOLS + "jk", area.getSelectedText());
	}

	@Test
	public void singleLineBlockIsNotMultiLine() throws Exception {
		ColumnTextArea area = make(GRID);

		selectBlock(area, 1, 1, 1, 3);

		assertTrue(area.hasRectangle());
		assertFalse(area.isCurrentSelectionRectangular());
		assertEquals("fg", area.getSelectedText());
		assertEquals(1, area.NumberOfSelectionRows());
	}

	@Test
	public void blockPastTheEndOfShortLinesTakesWhatIsThere() throws Exception {
		ColumnTextArea area = make("abcdef\nab\nabcdef");

		selectPixels(area, 0, x(area, 0, 1), 2, x(area, 0, 4));

		assertEquals("bcd" + EOLS + "b" + EOLS + "bcd", area.getSelectedText());
	}

	@Test
	public void blockWhollyInVirtualSpaceSelectsNothingButExists() throws Exception {
		ColumnTextArea area = make("ab\ncd");

		selectPixels(area, 0, beyond(area, 3), 1, beyond(area, 6));

		assertTrue(area.hasRectangle());
		assertEquals(EOLS, area.getSelectedText());
	}

	@Test
	public void clearRectangleKeepsOtherHighlights() throws Exception {
		ColumnTextArea area = make(GRID);
		selectBlock(area, 0, 1, 2, 3);
		area.getHighlighter().addHighlight(0, 1, new DefaultHighlighter.DefaultHighlightPainter(Color.RED));
		assertEquals(4, area.getHighlighter().getHighlights().length);

		area.clearRectangle();

		assertFalse(area.hasRectangle());
		assertEquals(1, area.getHighlighter().getHighlights().length);
		assertEquals(GRID, area.getText());
	}

	@Test
	public void newBlockReplacesAnyHighlightAndTheOldBlock() throws Exception {
		ColumnTextArea area = make(GRID);
		area.getHighlighter().addHighlight(0, 1, new DefaultHighlighter.DefaultHighlightPainter(Color.RED));
		selectBlock(area, 0, 0, 2, 1);
		selectBlock(area, 1, 2, 1, 4);

		assertEquals(1, area.getHighlighter().getHighlights().length);
		assertEquals("gh", area.getSelectedText());
	}

	@Test
	public void selectedTextFollowsTheOrdinarySelectionWhenNotInBlockMode() throws Exception {
		ColumnTextArea area = make(GRID);
		area.setRectangularSelectionMode(false);
		area.select(1, 8);
		assertEquals("bcd\nefg", area.getSelectedText());

		ColumnTextArea blockMode = make(GRID);
		blockMode.select(1, 3);
		assertEquals("a plain selection is the text between its ends", "bc", blockMode.getSelectedText());
	}

	@Test
	public void blockModeOffIgnoresBlockSelectionRequests() throws Exception {
		ColumnTextArea area = make(GRID);
		area.isRectangularModeOn.set(false);

		selectBlock(area, 0, 1, 2, 3);

		assertFalse(area.hasRectangle());
	}

	// ------------------------------------------------------------------ typing

	@Test
	public void typingReplacesTheBlockOnEveryLine() throws Exception {
		ColumnTextArea area = make(GRID);
		selectBlock(area, 0, 1, 2, 3);

		area.rectangularType("X");

		assertEquals("aXd\neXh\niXl", area.getText());
		assertTrue("a caret column is left after the typed text", area.hasRectangle());
		assertEquals("", area.getSelectedText().replace(EOLS, ""));
		area.rectangularType("Y");
		assertEquals("aXYd\neXYh\niXYl", area.getText());
	}

	@Test
	public void numbersGoOnEveryLineOfTheBlock() throws Exception {
		ColumnTextArea area = make(GRID);
		selectBlock(area, 0, 1, 2, 1);

		area.rectangularNumber(new gui.texteditor.commons.utils.SequenceNumbers(8, 1, 1, 10, true));

		assertEquals("a08bcd\ne09fgh\ni10jkl", area.getText());
	}

	@Test
	public void typingAtACaretColumnInsertsOnEveryLine() throws Exception {
		ColumnTextArea area = make(GRID);
		caretColumn(area, 0, 2, 2);

		area.rectangularType("--");

		assertEquals("ab--cd\nef--gh\nij--kl", area.getText());
	}

	@Test
	public void typingIsOneUndoStep() throws Exception {
		ColumnTextArea area = make(GRID);
		selectBlock(area, 0, 1, 2, 3);

		area.rectangularType("X");
		assertEquals("aXd\neXh\niXl", area.getText());
		area.undoLastAction();

		assertEquals(GRID, area.getText());
	}

	@Test
	public void typingPadsShortLinesWithSpaces() throws Exception {
		ColumnTextArea area = make("abcdef\nab\nabcdef");
		caretColumn(area, 0, 2, 4);

		area.rectangularType("Z");

		assertEquals("abcdZef\nab  Z\nabcdZef", area.getText());
	}

	@Test
	public void typingNothingNeverPadsShortLines() throws Exception {
		ColumnTextArea area = make("abcdef\nab\nabcdef");
		caretColumn(area, 0, 2, 4);

		area.rectangularType("");

		assertEquals("abcdef\nab\nabcdef", area.getText());
	}

	@Test
	public void typingInVirtualSpaceOnEveryLine() throws Exception {
		ColumnTextArea area = make("ab\ncd");
		selectPixels(area, 0, beyond(area, 3), 1, beyond(area, 3));

		area.rectangularType("X");

		assertEquals("ab   X\ncd   X", area.getText());
	}

	@Test
	public void typingKeepsTheTextOutsideAPartialBlock() throws Exception {
		ColumnTextArea area = make("abcdef\nab\nabcdef");
		selectPixels(area, 0, x(area, 0, 1), 2, x(area, 0, 4));

		area.rectangularType("-");

		assertEquals("a-ef\na-\na-ef", area.getText());
	}

	@Test
	public void typingWorksOnTheLastLineAndOnAnEmptyLastLine() throws Exception {
		ColumnTextArea area = make("ab\ncd\n");
		assertEquals(3, area.getLineCount());
		caretColumn(area, 0, 2, 1);

		area.rectangularType("X");

		assertEquals("aXb\ncXd\n X", area.getText());
	}

	@Test
	public void typingOnAnEmptyDocument() throws Exception {
		ColumnTextArea area = make("");
		selectPixels(area, 0, beyond(area, 2), 0, beyond(area, 2));

		area.rectangularType("X");
		assertEquals("  X", area.getText());

		ColumnTextArea untouched = make("");
		caretColumn(untouched, 0, 0, 0);
		untouched.rectangularType("");
		assertEquals("", untouched.getText());
	}

	@Test
	public void typingWithoutBlockDoesNothing() throws Exception {
		ColumnTextArea area = make(GRID);

		area.rectangularType("X");
		area.rectangularPaste("X");
		area.rectangularDelete(true);
		area.rectangularCut();

		assertEquals(GRID, area.getText());
		assertFalse(area.hasRectangle());
	}

	@Test
	public void blockCoversTabsAsOneCharacter() throws Exception {
		ColumnTextArea area = make("a\tb\nc\td");
		selectBlock(area, 0, 1, 1, 2);
		assertEquals("\t" + EOLS + "\t", area.getSelectedText());

		area.rectangularType("-");

		assertEquals("a-b\nc-d", area.getText());
	}

	@Test
	public void blockCanReplaceMultiByteCharacters() throws Exception {
		ColumnTextArea area = make("aé€b");
		selectBlock(area, 0, 1, 0, 3);
		assertEquals("é€", area.getSelectedText());

		area.rectangularType("-");

		assertEquals("a-b", area.getText());
	}

	@Test
	public void blockCanReplaceASurrogatePair() throws Exception {
		String smile = new String(Character.toChars(0x1F600));
		ColumnTextArea area = make("a" + smile + "b");
		selectBlock(area, 0, 1, 0, 3);
		assertEquals(smile, area.getSelectedText());

		area.rectangularType("-");

		assertEquals("a-b", area.getText());
	}

	@Test
	public void carriageReturnsOfAnImportedDocumentAreLeftAlone() throws Exception {
		ColumnTextArea area = make("ab\r\ncd\r\nef");
		selectBlock(area, 0, 0, 1, 1);

		area.rectangularType("Z");

		assertEquals("Zb\r\nZd\r\nef", area.getText());
	}

	// ------------------------------------------------------------------ paste

	/** The tests run on Java 8, where the internal classes are open: from Java 9 on they are not, and the block paste did nothing */
	@Test
	public void theTextAreaUsesNoInternalJavaClasses() throws Exception {
		java.io.ByteArrayOutputStream code = new java.io.ByteArrayOutputStream();
		try (java.io.InputStream in = ColumnTextArea.class.getResourceAsStream("ColumnTextArea.class")) {
			for (int b = in.read(); b >= 0; b = in.read()) {
				code.write(b);
			}
		}
		String constants = code.toString("ISO-8859-1");
		assertFalse(constants.contains("sun/swing/"));
		assertFalse(constants.contains("sun/awt/"));
	}

	@Test
	public void pastingABlockGoesOneLinePerRow() throws Exception {
		ColumnTextArea area = make(GRID);
		caretColumn(area, 0, 2, 1);

		area.rectangularPaste("1\n2\n3");

		assertEquals("a1bcd\ne2fgh\ni3jkl", area.getText());
	}

	@Test
	public void pastingFewerLinesThanRowsLeavesTheOthersEmpty() throws Exception {
		ColumnTextArea area = make(GRID);
		selectBlock(area, 0, 1, 2, 3);

		area.rectangularPaste("1\n2");

		assertEquals("a1d\ne2h\nil", area.getText());
	}

	@Test
	public void pastingMoreLinesThanRowsIgnoresTheExtra() throws Exception {
		ColumnTextArea area = make(GRID);
		caretColumn(area, 0, 1, 0);

		area.rectangularPaste("1\n2\n3\n4");

		assertEquals("1abcd\n2efgh\nijkl", area.getText());
	}

	@Test
	public void pastingOneLineRepeatsItOnEveryRowAndIgnoresTheTrailingBreak() throws Exception {
		ColumnTextArea area = make(GRID);
		caretColumn(area, 0, 2, 4);

		area.rectangularPaste("X\n");

		assertEquals("abcdX\nefghX\nijklX", area.getText());
	}

	@Test
	public void pastingCrlfTextSplitsOnBothLineEnds() throws Exception {
		ColumnTextArea area = make(GRID);
		caretColumn(area, 0, 2, 0);

		area.rectangularPaste("1\r\n2\r\n3\r\n");

		assertEquals("1abcd\n2efgh\n3ijkl", area.getText());
	}

	@Test
	public void pastingAnEmptyStringDeletesTheBlockAndNullIsIgnored() throws Exception {
		ColumnTextArea area = make(GRID);
		selectBlock(area, 0, 1, 2, 3);

		area.rectangularPaste(null);
		assertEquals(GRID, area.getText());
		area.rectangularPaste("");

		assertEquals("ad\neh\nil", area.getText());
	}

	@Test
	public void pastingAnInteriorBlankLineKeepsItsRow() throws Exception {
		ColumnTextArea area = make(GRID);
		caretColumn(area, 0, 2, 0);

		area.rectangularPaste("1\n\n3");

		assertEquals("1abcd\nefgh\n3ijkl", area.getText());
	}

	// ------------------------------------------------------------------ delete

	@Test
	public void deletingTheBlockRemovesItOnEveryLine() throws Exception {
		ColumnTextArea area = make(GRID);
		selectBlock(area, 0, 1, 2, 3);

		area.rectangularDelete(true);

		assertEquals("ad\neh\nil", area.getText());
		assertTrue(area.hasRectangle());
		area.rectangularType("Q");
		assertEquals("aQd\neQh\niQl", area.getText());
	}

	@Test
	public void backspaceAtACaretColumnRemovesOneCharacterBeforeIt() throws Exception {
		ColumnTextArea area = make(GRID);
		caretColumn(area, 0, 2, 2);

		area.rectangularDelete(true);
		assertEquals("acd\negh\nikl", area.getText());
		area.rectangularDelete(true);
		assertEquals("cd\ngh\nkl", area.getText());
		area.rectangularDelete(true);
		assertEquals("at the start of the lines there is nothing to remove", "cd\ngh\nkl", area.getText());
	}

	@Test
	public void deleteKeyAtACaretColumnRemovesOneCharacterAfterIt() throws Exception {
		ColumnTextArea area = make(GRID);
		caretColumn(area, 0, 2, 2);

		area.rectangularDelete(false);
		assertEquals("abd\nefh\nijl", area.getText());
		area.rectangularDelete(false);
		assertEquals("ab\nef\nij", area.getText());
		area.rectangularDelete(false);
		assertEquals("at the end of the lines there is nothing to remove", "ab\nef\nij", area.getText());
	}

	@Test
	public void deleteSkipsLinesShorterThanTheCaretColumn() throws Exception {
		ColumnTextArea area = make("abcdef\nab\nabcdef");
		caretColumn(area, 0, 2, 4);

		area.rectangularDelete(true);

		assertEquals("abcef\nab\nabcef", area.getText());
	}

	@Test
	public void deleteOnAnEmptyDocumentDoesNothing() throws Exception {
		ColumnTextArea area = make("");
		caretColumn(area, 0, 0, 0);

		area.rectangularDelete(true);
		area.rectangularDelete(false);

		assertEquals("", area.getText());
	}

	@Test
	public void deleteIsOneUndoStep() throws Exception {
		ColumnTextArea area = make(GRID);
		selectBlock(area, 0, 1, 2, 3);

		area.rectangularDelete(false);
		area.undoLastAction();

		assertEquals(GRID, area.getText());
	}

	@Test
	public void cutOfACaretColumnDoesNothing() throws Exception {
		ColumnTextArea area = make(GRID);
		caretColumn(area, 0, 2, 2);

		area.rectangularCut();

		assertEquals(GRID, area.getText());
	}

	// ------------------------------------------------------------------ old style helpers

	@Test
	public void movingTheBlockShiftsEveryLine() throws Exception {
		ColumnTextArea area = make(GRID);
		selectBlock(area, 0, 0, 2, 2);
		assertEquals("ab" + EOLS + "ef" + EOLS + "ij", area.getSelectedText());

		area.moveSelectionRectangle(1);

		assertEquals("bc" + EOLS + "fg" + EOLS + "jk", area.getSelectedText());
		assertEquals(3, area.rectangularNumberOfSelectionRows());
		area.moveSelectionRectangle(-1);
		assertEquals("ab" + EOLS + "ef" + EOLS + "ij", area.getSelectedText());
		assertEquals(GRID, area.getText());
	}

	@Test
	public void movingASingleLineBlockDoesNothing() throws Exception {
		ColumnTextArea area = make(GRID);
		selectBlock(area, 1, 1, 1, 3);

		area.moveSelectionRectangle(1);

		assertEquals("fg", area.getSelectedText());
	}

	@Test
	public void replacingTheSelectionRowByRow() throws Exception {
		ColumnTextArea area = make(GRID);
		selectBlock(area, 0, 1, 2, 3);

		String old = area.rectangularReplaceSelection("X");

		assertEquals("bc" + EOLS + "fg" + EOLS + "jk", old);
		assertEquals("aXd\neXh\niXl", area.getText());
		assertFalse(area.hasRectangle());
	}

	@Test
	public void replacingTheSelectionWithSeveralLinesGoesOnePerRow() throws Exception {
		ColumnTextArea area = make(GRID);
		selectBlock(area, 0, 1, 2, 3);

		area.rectangularReplaceSelection("1\n2");

		assertEquals("rows without a replacement line are blanked", "a1d\ne2h\ni  l", area.getText());
	}

	@Test
	public void replacingTheSelectionWithCrlfLines() throws Exception {
		ColumnTextArea area = make(GRID);
		selectBlock(area, 0, 1, 2, 3);

		area.rectangularReplaceSelection("1\r\n2\r\n3\r\n4");

		assertEquals("a1d\ne2h\ni3l", area.getText());
	}

	@Test
	public void replacingAnOrdinarySelectionInsertsTheReplacement() throws Exception {
		ColumnTextArea area = make("abcd");
		area.select(1, 3);

		area.rectangularReplaceSelection("X");

		assertEquals("aXd", area.getText());
	}

	@Test
	public void replacingWithoutSelectionIsHarmless() throws Exception {
		ColumnTextArea area = make("abcd");

		area.rectangularReplaceSelection("X");

		assertEquals("abcd", area.getText());
	}

	// ------------------------------------------------------------------ clipboard guard

	@Test
	public void guardIgnoresSelectionAndCaretChangesUntilItExpires() throws Exception {
		ColumnTextArea area = make("abcdef");
		area.setCaretPosition(0);
		write(area, "clipboardGuardUntil", System.currentTimeMillis() + 600000L);

		area.setCaretPosition(3);
		area.select(1, 4);
		area.setSelectionStart(2);
		area.setSelectionEnd(5);

		assertEquals(0, area.getCaretPosition());
		assertEquals(0, area.getSelectionStart());
		assertEquals(0, area.getSelectionEnd());

		write(area, "clipboardGuardUntil", 0L);
		area.select(1, 4);
		assertEquals(1, area.getSelectionStart());
		assertEquals(4, area.getSelectionEnd());
		area.setSelectionStart(2);
		assertEquals(2, area.getSelectionStart());
		area.setSelectionEnd(5);
		assertEquals(5, area.getSelectionEnd());
		area.setCaretPosition(6);
		assertEquals(6, area.getCaretPosition());
	}

	@Test
	public void guardDoesNotApplyToTheClipboardActionItself() throws Exception {
		ColumnTextArea area = make("abcdef");
		write(area, "clipboardGuardUntil", System.currentTimeMillis() + 600000L);
		write(area, "insideClipboardAction", Boolean.TRUE);

		area.select(1, 4);

		assertEquals(1, area.getSelectionStart());
		assertEquals(4, area.getSelectionEnd());
	}

	@Test
	public void clipboardActionInAScrollPaneArmsTheGuardAndKeepsTheInnerSelectionFree() throws Exception {
		ColumnTextArea area = make("abcdef\nghijkl");
		JScrollPane pane = new JScrollPane(area);
		pane.setSize(300, 100);
		pane.doLayout();
		pane.getViewport().setViewPosition(new Point(0, 0));
		final boolean[] selectedInside = { false, false };

		runWithoutScroll(area, () -> {
			area.select(1, 3);
			selectedInside[0] = area.getSelectionStart() == 1 && area.getSelectionEnd() == 3;
			try {
				runWithoutScroll(area, () -> { });
			} catch (Exception e) {
				throw new AssertionError(e);
			}
			area.select(2, 4); // still inside the outer action after the nested one
			selectedInside[1] = area.getSelectionStart() == 2 && area.getSelectionEnd() == 4;
		});

		assertTrue(selectedInside[0]);
		assertTrue(selectedInside[1]);
		assertEquals(Boolean.FALSE, read(area, "insideClipboardAction"));
		assertTrue((Long) read(area, "clipboardGuardUntil") > System.currentTimeMillis());
		area.select(0, 1);
		assertEquals("right after the action programmatic selections are ignored", 2, area.getSelectionStart());
		assertEquals(4, area.getSelectionEnd());
	}

	@Test
	public void clipboardActionWithoutScrollPaneArmsNoGuard() throws Exception {
		ColumnTextArea area = make("abcdef");

		runWithoutScroll(area, () -> area.select(1, 3));
		area.select(2, 5);

		assertEquals(2, area.getSelectionStart());
		assertEquals(5, area.getSelectionEnd());
		assertEquals(0L, read(area, "clipboardGuardUntil"));
	}

	// ------------------------------------------------------------------ tab guides

	@Test
	public void tabGuideColorStaysVisibleOnAnyTheme() {
		ColumnTextArea area = make("x");
		area.setBackground(Color.WHITE);
		area.setForeground(Color.BLACK);

		area.setTabLineColor(Color.GRAY);
		assertEquals("far enough from the background: kept", Color.GRAY, area.getTabLineColor());

		area.setTabLineColor(Color.WHITE);
		assertEquals("same as the background: a mix of text and background", new Color(165, 165, 165), area.getTabLineColor());

		area.setBackground(new Color(0, 0, 0));
		area.setForeground(new Color(200, 100, 50));
		area.setTabLineColor(new Color(10, 10, 10));
		assertEquals(new Color(70, 35, 17), area.getTabLineColor());
	}

	/** RSyntaxTextArea needs a graphics context while painting: the area goes in a frame that is made displayable, never shown */
	private static BufferedImage paint(ColumnTextArea area) {
		JFrame frame = new JFrame();
		try {
			frame.getContentPane().add(area);
			frame.setSize(900, 700);
			frame.addNotify();
			frame.validate();
			BufferedImage image = new BufferedImage(area.getWidth(), area.getHeight(), BufferedImage.TYPE_INT_RGB);
			java.awt.Graphics2D g = image.createGraphics();
			try {
				area.paint(g);
			} finally {
				g.dispose();
			}
			return image;
		} finally {
			frame.dispose();
		}
	}

	private static int rgb(Color c) {
		return c.getRGB() & 0xFFFFFF;
	}

	@Test
	public void tabGuidesAreDrawnAtEveryTabStopInsideTheIndent() throws Exception {
		ColumnTextArea area = make("\t\t\tx\nplain");
		area.setPaintTabLines(true);
		int tabWidth = area.getFontMetrics(area.getFont()).charWidth(' ') * area.getTabSize();
		Rectangle line = area.modelToView(0);
		int left = area.getInsets().left;
		int midY = line.y + line.height / 2;

		BufferedImage withGuides = paint(area);

		int guide = rgb(area.getTabLineColor());
		assertEquals(guide, withGuides.getRGB(left + tabWidth, midY) & 0xFFFFFF);
		assertEquals(guide, withGuides.getRGB(left + 2 * tabWidth, midY) & 0xFFFFFF);
		Rectangle plain = area.modelToView(area.getLineStartOffset(1));
		assertTrue("no guide on a line without indent", (withGuides.getRGB(left + tabWidth, plain.y + plain.height / 2) & 0xFFFFFF) != guide);

		area.setPaintTabLines(false);
		BufferedImage without = paint(area);
		assertTrue("no guide when tab lines are off", (without.getRGB(left + tabWidth, midY) & 0xFFFFFF) != guide);
	}

	@Test
	public void tabGuidesAlsoFollowSpaceIndent() throws Exception {
		ColumnTextArea area = make("        x");
		area.setPaintTabLines(true);
		int tabWidth = area.getFontMetrics(area.getFont()).charWidth(' ') * area.getTabSize();
		Rectangle line = area.modelToView(0);

		BufferedImage image = paint(area);

		assertEquals(rgb(area.getTabLineColor()), image.getRGB(area.getInsets().left + tabWidth, line.y + line.height / 2) & 0xFFFFFF);
	}

	// ------------------------------------------------------------------ painting of the block

	@Test
	public void blockIsPaintedAlsoBeyondTheLineEnds() throws Exception {
		ColumnTextArea area = make("ab\nab\nab");
		selectPixels(area, 0, beyond(area, 2), 2, beyond(area, 6));
		BufferedImage image = paint(area);

		for (int line = 0; line < 3; line++) {
			Rectangle r = area.modelToView(area.getLineStartOffset(line));
			assertEquals("line " + line, rgb(area.getSelectionColor()), image.getRGB(beyond(area, 4), r.y + 3) & 0xFFFFFF);
			assertTrue("outside the block", (image.getRGB(beyond(area, 8), r.y + 3) & 0xFFFFFF) != rgb(area.getSelectionColor()));
		}
	}

	@Test
	public void caretColumnIsPaintedWithTheCaretColor() throws Exception {
		ColumnTextArea area = make("ab\nab");
		area.setCaretColor(new Color(255, 0, 0));
		int caretX = beyond(area, 3);
		int[] tops = { area.modelToView(0).y + 3, area.modelToView(area.getLineStartOffset(1)).y + 3 };
		selectPixels(area, 0, caretX, 1, caretX);
		BufferedImage image = paint(area);

		for (int line = 0; line < 2; line++) {
			assertEquals("line " + line, 0xFF0000, image.getRGB(caretX, tops[line]) & 0xFFFFFF);
			assertEquals("two pixels wide", 0xFF0000, image.getRGB(caretX + 1, tops[line]) & 0xFFFFFF);
			assertTrue("only a caret", (image.getRGB(caretX + 4, tops[line]) & 0xFFFFFF) != 0xFF0000);
		}
	}

	// ------------------------------------------------------------------ mouse (caret)

	@Test
	public void clickRemovesTheBlockUnlessShiftOrRightButton() throws Exception {
		ColumnTextArea area = make(GRID);
		ColumnTextArea.ColumnSelectionCaret caret = caret(area);
		int px = x(area, 0, 1);
		int py = y(area, 0);

		selectBlock(area, 0, 1, 2, 3);
		caret.mouseClicked(mouse(area, MouseEvent.MOUSE_CLICKED, px, py, 1, InputEvent.BUTTON3_DOWN_MASK, MouseEvent.BUTTON3));
		assertTrue("a right click keeps the block", area.hasRectangle());

		caret.shiftDown = true;
		caret.mouseClicked(mouse(area, MouseEvent.MOUSE_CLICKED, px, py, 1, InputEvent.BUTTON1_DOWN_MASK, MouseEvent.BUTTON1));
		assertTrue("shift click keeps the block", area.hasRectangle());
		caret.shiftDown = false;

		area.isRectangularModeOn.set(false);
		caret.mouseClicked(mouse(area, MouseEvent.MOUSE_CLICKED, px, py, 1, InputEvent.BUTTON1_DOWN_MASK, MouseEvent.BUTTON1));
		assertTrue("not in block mode", area.hasRectangle());
		area.isRectangularModeOn.set(true);

		caret.mouseClicked(mouse(area, MouseEvent.MOUSE_CLICKED, px, py, 1, InputEvent.BUTTON1_DOWN_MASK, MouseEvent.BUTTON1));
		assertFalse(area.hasRectangle());
		assertEquals(0, area.getHighlighter().getHighlights().length);

		selectBlock(area, 0, 1, 2, 3);
		caret.mouseClicked(mouse(area, MouseEvent.MOUSE_CLICKED, px, py, 2, InputEvent.BUTTON1_DOWN_MASK, MouseEvent.BUTTON1));
		assertTrue("a double click is not a plain click", area.hasRectangle());
	}

	@Test
	public void doubleClickSelectsTheWordAndRemembersThePoint() throws Exception {
		ColumnTextArea area = make("foo bar baz");
		ColumnTextArea.ColumnSelectionCaret caret = caret(area);
		int px = x(area, 0, 5);
		int py = y(area, 0);

		caret.mousePressed(mouse(area, MouseEvent.MOUSE_PRESSED, px, py, 2, InputEvent.BUTTON1_DOWN_MASK, MouseEvent.BUTTON1));

		assertEquals(4, area.getSelectionStart());
		assertEquals(7, area.getSelectionEnd());
		assertEquals(new Point(px, py), caret.lastPoint);
		assertFalse(caret.altDown);
		assertFalse(caret.shiftDown);
	}

	@Test
	public void pressWithAltCtrlShiftIsRemembered() throws Exception {
		ColumnTextArea area = make("foo bar baz");
		ColumnTextArea.ColumnSelectionCaret caret = caret(area);
		int modifiers = InputEvent.BUTTON1_DOWN_MASK | InputEvent.ALT_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK;
		MouseEvent press = mouse(area, MouseEvent.MOUSE_PRESSED, x(area, 0, 2), y(area, 0), 3, modifiers, MouseEvent.BUTTON1);

		caret.mousePressed(press);

		assertTrue(caret.altDown);
		assertTrue(caret.shiftDown);
		assertEquals(various.common.light.gui.ShortcutKeys.isCtrlDown(press), caret.ctrlDown);
	}

	@Test
	public void releaseWithoutShiftRemembersTheCaretAsAnchor() throws Exception {
		ColumnTextArea area = make("foo bar baz");
		ColumnTextArea.ColumnSelectionCaret caret = caret(area);
		area.setCaretPosition(6);
		caret.moving = true;

		caret.mouseReleased(mouse(area, MouseEvent.MOUSE_RELEASED, 0, 0, 1, InputEvent.ALT_DOWN_MASK, MouseEvent.BUTTON1));

		assertFalse(caret.moving);
		assertTrue(caret.altDown);
		assertFalse(caret.shiftDown);
		assertEquals(6, area.lastStartPosition);
	}

	@Test
	public void releaseWithShiftSelectsFromTheAnchorToTheCaret() throws Exception {
		ColumnTextArea area = make("foo bar baz");
		ColumnTextArea.ColumnSelectionCaret caret = caret(area);
		area.lastStartPosition = 2;
		area.setCaretPosition(8);

		caret.mouseReleased(mouse(area, MouseEvent.MOUSE_RELEASED, 0, 0, 1, InputEvent.SHIFT_DOWN_MASK, MouseEvent.BUTTON1));

		assertTrue(caret.shiftDown);
		assertEquals(2, area.getSelectionStart());
		assertEquals(8, area.getSelectionEnd());
		assertEquals("the anchor stays", 2, area.lastStartPosition);

		area.lastStartPosition = 9;
		area.setCaretPosition(3);
		caret.mouseReleased(mouse(area, MouseEvent.MOUSE_RELEASED, 0, 0, 1, InputEvent.SHIFT_DOWN_MASK, MouseEvent.BUTTON1));

		assertEquals(3, area.getSelectionStart());
		assertEquals(9, area.getSelectionEnd());
	}

	@Test
	public void altDragDrawsTheBlock() throws Exception {
		ColumnTextArea area = make("abcdef\nghijkl\nmnopqr");
		ColumnTextArea.ColumnSelectionCaret caret = caret(area);
		caret.altDown = true;
		caret.lastPoint = new Point(x(area, 0, 1), y(area, 0));

		caret.moveCaret(mouse(area, MouseEvent.MOUSE_DRAGGED, x(area, 2, 3), y(area, 2), 1, InputEvent.BUTTON1_DOWN_MASK, MouseEvent.BUTTON1));

		assertTrue(caret.moving);
		assertEquals("bc" + EOLS + "hi" + EOLS + "no", area.getSelectedText());
		assertEquals(offset(area, 2, 3), area.getCaretPosition());
	}

	@Test
	public void altDragUpwardsAndLeftwardsDrawsTheSameBlock() throws Exception {
		ColumnTextArea area = make("abcdef\nghijkl\nmnopqr");
		ColumnTextArea.ColumnSelectionCaret caret = caret(area);
		caret.altDown = true;
		caret.lastPoint = new Point(x(area, 2, 3), y(area, 2));

		caret.moveCaret(mouse(area, MouseEvent.MOUSE_DRAGGED, x(area, 0, 1), y(area, 0), 1, InputEvent.BUTTON1_DOWN_MASK, MouseEvent.BUTTON1));

		assertEquals("bc" + EOLS + "hi" + EOLS + "no", area.getSelectedText());
	}

	@Test
	public void plainDragSelectsLinearly() throws Exception {
		ColumnTextArea area = make("abcdef\nghijkl");
		ColumnTextArea.ColumnSelectionCaret caret = caret(area);
		area.setCaretPosition(1);

		caret.moveCaret(mouse(area, MouseEvent.MOUSE_DRAGGED, x(area, 1, 2), y(area, 1), 1, InputEvent.BUTTON1_DOWN_MASK, MouseEvent.BUTTON1));

		assertTrue(caret.moving);
		assertFalse(area.hasRectangle());
		assertEquals(1, area.getSelectionStart());
		assertEquals(offset(area, 1, 2), area.getSelectionEnd());
	}

	@Test
	public void altDragOutsideBlockModeSelectsLinearly() throws Exception {
		ColumnTextArea area = make("abcdef\nghijkl");
		ColumnTextArea.ColumnSelectionCaret caret = caret(area);
		area.isRectangularModeOn.set(false);
		caret.altDown = true;
		area.setCaretPosition(1);

		caret.moveCaret(mouse(area, MouseEvent.MOUSE_DRAGGED, x(area, 1, 2), y(area, 1), 1, InputEvent.BUTTON1_DOWN_MASK, MouseEvent.BUTTON1));

		assertFalse(area.hasRectangle());
		assertEquals(offset(area, 1, 2), area.getSelectionEnd());
	}

	@Test
	public void selectionPainterIsTheCaretOne() {
		ColumnTextArea area = make("x");
		assertNotNull(caret(area).getCustomSelectionPainter());
	}

	@Test
	public void defaultHighlightOnOneLineGoesToTheLineEnd() throws Exception {
		ColumnTextArea area = make("abcdef\nghijkl\nmnopqr");
		ColumnTextArea.ColumnSelectionCaret caret = caret(area);
		Point start = new Point(x(area, 0, 2), y(area, 0));

		caret.defaultHighlight(start, new Point(x(area, 0, 4), y(area, 0)));

		Highlighter.Highlight[] highlights = area.getHighlighter().getHighlights();
		assertEquals(1, highlights.length);
		assertEquals(2, highlights[0].getStartOffset());
		assertEquals(area.getLineEndOffset(0) - 1, highlights[0].getEndOffset());
	}

	@Test
	public void defaultHighlightOnSeveralLinesStartsAtTheFirstPoint() throws Exception {
		ColumnTextArea area = make("abcdef\nghijkl\nmnopqr");
		ColumnTextArea.ColumnSelectionCaret caret = caret(area);

		caret.defaultHighlight(new Point(x(area, 0, 2), y(area, 0)), new Point(x(area, 2, 3), y(area, 2)));

		Highlighter.Highlight[] highlights = area.getHighlighter().getHighlights();
		assertTrue(highlights.length >= 2);
		assertEquals(2, highlights[0].getStartOffset());
		assertTrue(area.getSelectedText().startsWith("cdef"));
	}

	/** Global listeners keep what they listen for in memory: a closed tab must not leave its own behind */
	@Test
	public void shortcutsAreListenedOnlyInsideAWindow() throws Exception {
		int before = keyDispatchers();
		ColumnTextArea area = new ColumnTextArea(false);
		assertEquals("not in a window yet", before, keyDispatchers());
		for (int i = 0; i < 3; i++) {
			area.addNotify();
			assertEquals(before + 1, keyDispatchers());
			area.removeNotify();
			assertEquals("the tab was closed", before, keyDispatchers());
		}
	}

	private static int keyDispatchers() throws Exception {
		Method list = java.awt.KeyboardFocusManager.class.getDeclaredMethod("getKeyEventDispatchers");
		list.setAccessible(true);
		java.util.List<?> dispatchers = (java.util.List<?>) list.invoke(java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager());
		return dispatchers == null ? 0 : dispatchers.size();
	}
}
