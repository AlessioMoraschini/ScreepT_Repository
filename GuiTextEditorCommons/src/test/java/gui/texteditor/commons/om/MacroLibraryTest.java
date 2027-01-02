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

	/** A hard link shows if a file was written in place (it changes too, and a crash would have left it cut) or replaced when complete */
	@Test
	public void filesAreReplacedNotWrittenInPlace() throws Exception {
		final File folder = new File(tmp.getRoot(), "macros");
		final MacroLibrary library = new MacroLibrary(folder);
		onEdt(() -> {
			ColumnTextArea area = new ColumnTextArea(false);
			library.save("m", record(area, "X"));
			library.setKey("m", new EditorKeymap.Stroke(java.awt.event.KeyEvent.VK_F8, false, false, false));
			int files = folder.list().length;
			for (File file : folder.listFiles()) {
				java.nio.file.Files.createLink(new File(tmp.getRoot(), file.getName()).toPath(), file.toPath());
			}
			library.save("m", record(area, "Y"));
			library.setKey("m", new EditorKeymap.Stroke(java.awt.event.KeyEvent.VK_F9, false, false, false));
			for (File file : folder.listFiles()) {
				assertFalse(file.getName(), Arrays.equals(java.nio.file.Files.readAllBytes(file.toPath()),
						java.nio.file.Files.readAllBytes(new File(tmp.getRoot(), file.getName()).toPath())));
			}
			assertEquals("nothing left behind", files, folder.list().length);
			area.setText("");
			assertTrue(library.play(area, "m", 1));
			assertEquals("Y", area.getText());
		});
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
			Stroke f6 = new Stroke(KeyEvent.VK_F6, false, false, false);
			library.setKey("a", f8);
			assertEquals("screept.macro:a", area.getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_F8, 0)));
			assertEquals(f8, library.keys().get("a"));

			// keys of the other actions, of the other macros and plain letters cannot be taken
			assertEquals("keys.err_in_use", library.conflict("b", new Stroke(KeyEvent.VK_F9, false, false, false), null));
			assertEquals("keys.err_in_use", library.conflict("b", f8, null));
			assertEquals("keys.err_needs_modifier", library.conflict("b", new Stroke(KeyEvent.VK_A, false, false, false), null));
			assertNull(library.conflict("a", f8, null));
			assertNull(library.conflict("b", f6, null));

			area.setText("");
			area.getActionMap().get("screept.macro:a").actionPerformed(new ActionEvent(area, ActionEvent.ACTION_PERFORMED, ""));
			assertEquals("A", area.getText());

			// another key replaces the first one
			library.setKey("a", f6);
			assertNull(area.getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_F8, 0)));
			assertEquals("screept.macro:a", area.getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_F6, 0)));

			// deleting the macro frees its key
			library.delete("a");
			assertNull(area.getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_F6, 0)));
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

	/** The file of the keys filled with zeros by a crash: the next key cancelled the ones of all the other macros */
	@Test
	public void aDamagedFileOfTheKeysIsSetAside() throws Exception {
		onEdt(() -> {
			MacroLibrary library = new MacroLibrary(tmp.getRoot());
			library.save("a", record(new ColumnTextArea(false), "A"));
			java.io.File keys = new java.io.File(tmp.getRoot(), "shortcuts.properties");
			java.nio.file.Files.write(keys.toPath(), new byte[50]);
			library.setKey("a", new Stroke(KeyEvent.VK_F8, false, false, false));
			assertEquals(1, library.keys().size());
			assertEquals(1, tmp.getRoot().listFiles((d, n) -> n.startsWith("shortcuts.properties.unreadable-")).length);

			assertTrue(keys.delete() && keys.mkdir()); // cannot be read: nothing is written in its place, and it is told
			try {
				library.setKey("a", new Stroke(KeyEvent.VK_F6, false, false, false));
				org.junit.Assert.fail("the other keys would be lost");
			} catch (java.io.IOException expected) {
				assertTrue(keys.isDirectory());
			}
		});
	}

	/** Playing a saved macro took the place of the one just recorded and not saved yet */
	@Test
	public void theMacroJustRecordedStaysAfterASavedOneIsPlayed() throws Exception {
		onEdt(() -> {
			ColumnTextArea area = new ColumnTextArea(false);
			MacroLibrary library = new MacroLibrary(tmp.getRoot());
			library.save("a", record(area, "A"));
			Macro recorded = record(area, "B");
			assertTrue(library.play(area, "a", 2));
			org.junit.Assert.assertSame(recorded, RTextArea.getCurrentMacro());
		});
	}
}
