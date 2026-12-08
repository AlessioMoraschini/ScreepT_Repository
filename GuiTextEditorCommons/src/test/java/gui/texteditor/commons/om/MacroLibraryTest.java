/**
 * Copyright (C) 2019-2020 AM-Design-Development - (Alessio Moraschini)
 * Licensed under the Apache License, Version 2.0
 */
package gui.texteditor.commons.om;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.util.Arrays;

import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.text.DefaultEditorKit;

import org.fife.ui.rtextarea.Macro;
import org.fife.ui.rtextarea.RTextArea;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.texteditor.commons.om.EditorKeymap.Stroke;

public class MacroLibraryTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** Other tests in the same JVM may leave a limit of 0 (the configuration of the tab): no undo at all */
	@Before
	public void undoLimit() {
		ColumnTextArea.UNDO_LIMIT = 4000;
	}

	private interface Body {
		void run() throws Exception;
	}

	private static void onEdt(Body body) throws Exception {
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

	/** Records the typing of a letter on the area (the recorded macro is the current one) */
	private static Macro record(ColumnTextArea area, String letter) {
		RTextArea.beginRecordingMacro();
		area.getActionMap().get(DefaultEditorKit.defaultKeyTypedAction)
				.actionPerformed(new ActionEvent(area, ActionEvent.ACTION_PERFORMED, letter));
		RTextArea.endRecordingMacro();
		return RTextArea.getCurrentMacro();
	}

	@Test
	public void aSavedMacroPlaysManyTimesAndUndoesInOneStep() throws Exception {
		final MacroLibrary library = new MacroLibrary(new File(tmp.getRoot(), "macros"));
		onEdt(() -> {
			ColumnTextArea area = new ColumnTextArea(false);
			area.setText("");
			Macro typed = record(area, "X");
			assertEquals("X", area.getText());
			assertTrue(library.save("type x", typed));
			assertEquals(Arrays.asList("type x"), library.names());
			assertTrue(library.exists("type x"));

			area.setText("");
			assertTrue(library.play(area, "type x", 3));
			assertEquals("XXX", area.getText());
			area.undoLastAction();
			assertEquals("the whole run is one step for undo", "", area.getText());

			assertFalse("a macro that does not exist", library.play(area, "nope", 1));
		});
	}

	@Test
	public void theKeyPlaysTheMacroAndFollowsChanges() throws Exception {
		final MacroLibrary library = new MacroLibrary(new File(tmp.getRoot(), "macros"));
		onEdt(() -> {
			ColumnTextArea area = new ColumnTextArea(false);
			area.setText("");
			library.save("a", record(area, "A"));
			library.save("b", record(area, "B"));
			library.register(area);

			Stroke f8 = new Stroke(KeyEvent.VK_F8, false, false, false);
			Stroke f7 = new Stroke(KeyEvent.VK_F7, false, false, false);
			library.setKey("a", f8);
			assertEquals("screept.macro:a", area.getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_F8, 0)));
			assertEquals(f8, library.keys().get("a"));

			// keys of the other actions, of the other macros and plain letters cannot be taken
			assertEquals("keys.err_in_use", library.conflict("b", new Stroke(KeyEvent.VK_F9, false, false, false), null));
			assertEquals("keys.err_in_use", library.conflict("b", f8, null));
			assertEquals("keys.err_needs_modifier", library.conflict("b", new Stroke(KeyEvent.VK_A, false, false, false), null));
			assertNull(library.conflict("a", f8, null));
			assertNull(library.conflict("b", f7, null));

			area.setText("");
			area.getActionMap().get("screept.macro:a").actionPerformed(new ActionEvent(area, ActionEvent.ACTION_PERFORMED, ""));
			assertEquals("A", area.getText());

			// another key replaces the first one
			library.setKey("a", f7);
			assertNull(area.getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_F8, 0)));
			assertEquals("screept.macro:a", area.getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_F7, 0)));

			// deleting the macro frees its key
			library.delete("a");
			assertNull(area.getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_F7, 0)));
			assertTrue(library.keys().isEmpty());
			assertEquals(Arrays.asList("b"), library.names());
		});
	}

	@Test
	public void namesMustBeUsableAsFileNames() {
		assertEquals("my macro", MacroLibrary.cleanName("  my macro "));
		assertNull(MacroLibrary.cleanName(""));
		assertNull(MacroLibrary.cleanName("a/b"));
		assertNull(MacroLibrary.cleanName("..."));
		assertNull(MacroLibrary.cleanName("x:y"));
	}
}
