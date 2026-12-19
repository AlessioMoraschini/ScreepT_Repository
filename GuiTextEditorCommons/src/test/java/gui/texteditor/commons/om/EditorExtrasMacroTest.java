/**
 * Copyright (C) 2019-2020 AM-Design-Development - (Alessio Moraschini)
 * Licensed under the Apache License, Version 2.0
 */
package gui.texteditor.commons.om;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.event.ActionEvent;

import javax.swing.SwingUtilities;
import javax.swing.text.DefaultEditorKit;

import org.fife.ui.rtextarea.RTextArea;
import org.junit.Before;
import org.junit.Test;

/** The macro as the user drives it (Ctrl+F9 record, edit, Ctrl+F9 stop, F9 play), without any window */
public class EditorExtrasMacroTest {

	@Before
	public void undoLimit() {
		ColumnTextArea.UNDO_LIMIT = 4000;
	}

	private static void type(ColumnTextArea area, String letter) {
		area.getActionMap().get(DefaultEditorKit.defaultKeyTypedAction)
				.actionPerformed(new ActionEvent(area, ActionEvent.ACTION_PERFORMED, letter));
	}

	private static void act(ColumnTextArea area, String action) {
		area.getActionMap().get(action).actionPerformed(new ActionEvent(area, ActionEvent.ACTION_PERFORMED, ""));
	}

	@Test
	public void recordedTypingBackspaceAndNewLinePlayAgainAtTheCaret() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			ColumnTextArea area = new ColumnTextArea(false);
			EditorExtras.installKeys(area);
			area.setText("");

			assertFalse(EditorExtras.isRecording());
			EditorExtras.toggleMacro(area); // Ctrl+F9
			assertTrue(EditorExtras.isRecording());
			type(area, "a");
			type(area, "b");
			type(area, "c");
			act(area, DefaultEditorKit.deletePrevCharAction);
			act(area, DefaultEditorKit.insertBreakAction);
			EditorExtras.toggleMacro(area); // Ctrl+F9 again
			assertFalse(EditorExtras.isRecording());
			assertTrue(EditorExtras.hasMacro());
			assertEquals("ab\n", area.getText().replace("\r\n", "\n"));

			EditorExtras.playMacro(area); // F9
			assertEquals("ab\nab\n", area.getText().replace("\r\n", "\n"));
			EditorExtras.playMacro(area);
			assertEquals("ab\nab\nab\n", area.getText().replace("\r\n", "\n"));
		});
	}

	@Test
	public void playingWhileRecordingStopsTheRecordingFirst() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			ColumnTextArea area = new ColumnTextArea(false);
			EditorExtras.installKeys(area);
			area.setText("");
			EditorExtras.toggleMacro(area);
			type(area, "z");
			EditorExtras.playMacro(area); // stops the recording, then plays what was recorded
			assertFalse(RTextArea.isRecordingMacro());
			assertEquals("zz", area.getText());
		});
	}
}
