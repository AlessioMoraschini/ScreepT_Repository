package gui.texteditor.commons.om;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import javax.swing.SwingUtilities;

import org.junit.Test;

public class MultiCaretTest {

	private interface Body {
		void run() throws Exception;
	}

	/** The caret follows the edits only on the event thread, where the editor runs */
	private static void onEdt(final Body body) throws Exception {
		final Throwable[] failure = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				body.run();
			} catch (Throwable e) {
				failure[0] = e;
			}
		});
		if (failure[0] instanceof Exception) {
			throw (Exception) failure[0];
		}
		if (failure[0] instanceof Error) {
			throw (Error) failure[0];
		}
	}

	private static ColumnTextArea newArea(String text) {
		ColumnTextArea area = new ColumnTextArea(false);
		area.setText(text);
		area.setCaretPosition(0);
		return area;
	}

	@Test
	public void typingAndDeletingHappenAtEveryCaret() throws Exception {
		onEdt(() -> {
			ColumnTextArea area = newArea("one\ntwo\nthree");
			area.multiCaret.toggleAt(4);
			area.multiCaret.toggleAt(8);
			assertEquals(3, area.multiCaret.count());

			area.replaceSelection("X");
			area.replaceSelection("Y");
			assertEquals("XYone\nXYtwo\nXYthree", area.getText());
			assertTrue(area.multiCaret.hasExtras());

			// Backspace: the document removes the character before the caret
			area.getDocument().remove(area.getCaretPosition() - 1, 1);
			assertEquals("Xone\nXtwo\nXthree", area.getText());

			// Delete: the character after the caret
			area.getDocument().remove(area.getCaretPosition(), 1);
			assertEquals("Xne\nXwo\nXhree", area.getText());
		});
	}

	/** The main caret and another one in the same place typed twice */
	@Test
	public void caretsThatMeetBecomeOne() throws Exception {
		onEdt(() -> {
			ColumnTextArea area = newArea("ab");
			area.setCaretPosition(1);
			area.multiCaret.toggleAt(2);
			area.getDocument().remove(0, 1);
			assertEquals("", area.getText());
			assertEquals(1, area.multiCaret.count());
			area.replaceSelection("x");
			assertEquals("x", area.getText());
		});
	}

	@Test
	public void newlineIsInsertedAtEveryCaret() throws Exception {
		onEdt(() -> {
			ColumnTextArea area = newArea("a\nb");
			area.multiCaret.toggleAt(2);
			area.replaceSelection("-\n");
			assertEquals("-\na\n-\nb", area.getText());
		});
	}

	@Test
	public void changesNotMadeAtTheCaretResetToOneCaret() throws Exception {
		final ColumnTextArea area = newArea("one\ntwo");
		onEdt(() -> {
			area.multiCaret.toggleAt(4);
			assertTrue(area.multiCaret.hasExtras());
			area.getDocument().insertString(area.getDocument().getLength(), "!", null);
		});
		SwingUtilities.invokeAndWait(() -> { });
		assertFalse(area.multiCaret.hasExtras());
		assertEquals("one\ntwo!", area.getText());
	}

	@Test
	public void selectNextOccurrenceMakesSeveralSelectionsAndTypingReplacesThemAll() throws Exception {
		onEdt(() -> {
			ColumnTextArea area = newArea("foo bar foo baz foo");
			area.setCaretPosition(1);
			assertTrue(area.multiCaret.selectNext()); // the word under the caret
			assertEquals("foo", area.getSelectedText());
			assertFalse(area.multiCaret.hasExtras());
			assertTrue(area.multiCaret.selectNext());
			assertTrue(area.multiCaret.selectNext());
			assertEquals(3, area.multiCaret.count());
			assertEquals(16, area.getSelectionStart());
			assertFalse("nothing left to add", area.multiCaret.selectNext());

			area.replaceSelection("X");
			assertEquals("X bar X baz X", area.getText());
			area.replaceSelection("Y");
			assertEquals("XY bar XY baz XY", area.getText());
		});
	}

	@Test
	public void selectNextOccurrenceSkipsPartsOfBiggerWordsWhenStartedFromAWord() throws Exception {
		onEdt(() -> {
			ColumnTextArea area = newArea("foo foobar foo");
			area.setCaretPosition(1);
			area.multiCaret.selectNext();
			area.multiCaret.selectNext();
			assertEquals(11, area.getSelectionStart());
			area.replaceSelection("Z");
			assertEquals("Z foobar Z", area.getText());
		});
	}

	@Test
	public void aSelectionMadeByHandMatchesAnywhere() throws Exception {
		onEdt(() -> {
			ColumnTextArea area = newArea("ab abab");
			area.select(0, 2);
			area.multiCaret.selectNext();
			area.multiCaret.selectNext();
			area.multiCaret.selectNext();
			assertEquals(3, area.multiCaret.count());
			area.replaceSelection("");
			assertEquals(" ", area.getText());
		});
	}

	@Test
	public void deletingSelectionsRemovesThemAll() throws Exception {
		onEdt(() -> {
			ColumnTextArea area = newArea("foo - foo");
			area.setCaretPosition(0);
			area.multiCaret.selectNext();
			area.multiCaret.selectNext();
			area.replaceSelection(null);
			assertEquals(" - ", area.getText());
			assertTrue(area.multiCaret.hasExtras());
		});
	}

	@Test
	public void escapeLeavesOnlyTheMainSelection() throws Exception {
		onEdt(() -> {
			ColumnTextArea area = newArea("ab ab");
			area.setCaretPosition(0);
			area.multiCaret.selectNext();
			area.multiCaret.selectNext();
			assertTrue(area.multiCaret.hasExtras());
			area.multiCaret.clear();
			assertFalse(area.multiCaret.hasExtras());
			area.replaceSelection("Q");
			assertEquals("ab Q", area.getText());
		});
	}

	@Test
	public void numbersAreInsertedAtEveryCaret() throws Exception {
		onEdt(() -> {
			ColumnTextArea area = newArea("a\nb\nc");
			area.multiCaret.toggleAt(2);
			area.multiCaret.toggleAt(4);
			assertTrue(area.multiCaret.insertSequence(new gui.texteditor.commons.utils.SequenceNumbers(1, 1, 1, 10, false)));
			assertEquals("1a\n2b\n3c", area.getText());
			area.replaceSelection("-");
			assertEquals("1-a\n2-b\n3-c", area.getText());
		});
	}

	@Test
	public void clickingTheSameOffsetRemovesTheCaret() throws Exception {
		onEdt(() -> {
			ColumnTextArea area = newArea("one\ntwo");
			area.multiCaret.toggleAt(4);
			area.multiCaret.toggleAt(4);
			assertFalse(area.multiCaret.hasExtras());
			area.replaceSelection("Z");
			assertEquals("Zone\ntwo", area.getText());
		});
	}
}
