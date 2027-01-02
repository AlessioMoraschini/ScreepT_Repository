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
package screept.gui.panels;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static screept.gui.GuiTestSupport.edt;
import static screept.gui.GuiTestSupport.flushEdt;
import static screept.gui.GuiTestSupport.set;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.Callable;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.commons.mouseutils.TreeFileMouseListenerBasicFileNamed;
import gui.texteditor.commons.om.TabTextEditorObject;
import gui.texteditor.commons.tabbededitor.CustomTabbedEditor;
import maingUI.MainGUI;
import maingUI.MainGuiUtils;
import plugin.api.AbstractPluginApplicationApi;
import screept.gui.GuiTestSupport;
import screept.gui.GuiTestSupport.Fixture;
import screept.gui.utils.tree.texteditor.TreeFileMouseListenerTxtEditor;
import various.common.light.utility.string.StringWorker.EOL;

/** What the user wrote is never lost: refused saves, tail, renames and moves, two panels. Only files of a temporary folder */
public class TextEditorKeepsTextGuiTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private Fixture fx;
	private TextEditor editor;
	private MainGuiUtils oldUtils;
	private String oldTempDir;
	private File folder;

	@Before
	public void open() throws Exception {
		Assume.assumeFalse("needs a display server (windows are never shown)", GraphicsEnvironment.isHeadless());
		Assume.assumeTrue(AbstractPluginApplicationApi.getAvailableProviders().isEmpty());
		oldTempDir = resources.GeneralConfig.TEMP_DIRECTORY;
		resources.GeneralConfig.TEMP_DIRECTORY = tmp.newFolder("apptemp").getAbsolutePath() + File.separator;
		fx = GuiTestSupport.open(tmp.newFolder("editor"));
		editor = edt((Callable<TextEditor>) () -> new TextEditor(fx.app, fx.conf));
		flushEdt();
		editor.dialogHelper = fx.dialogs;
		set(editor.textEditorUtils, "dialogHelper", fx.dialogs);
		set(editor.subHeaderPanel, "dialogHelper", fx.dialogs);
		set(editor.getCurrentTabEditor(), "dialogHelper", fx.dialogs);
		editor.mouseListenerTreeFilePanel.dialogHelper = fx.dialogs;
		((TreeFileMouseListenerBasicFileNamed) editor.mouseListenerTreeFilePanel).dialogHelper = fx.dialogs; // it has one of its own
		oldUtils = MainGUI.mainGuiUtils;
		MainGUI.mainGuiUtils = new MainGuiUtils(fx.app) {
			@Override
			public boolean isTextEditorActive(boolean withFocus) {
				return true;
			}
		};
		folder = tmp.newFolder("files");
	}

	@After
	public void close() throws Exception {
		MainGUI.mainGuiUtils = oldUtils;
		resources.GeneralConfig.TEMP_DIRECTORY = oldTempDir;
		if (fx != null) {
			fx.close();
		}
	}

	private CustomTabbedEditor tabs() {
		return editor.getCurrentTabEditor();
	}

	private TabTextEditorObject tab() {
		return tabs().loadedTabObj;
	}

	private File file(String name, String text) throws Exception {
		File file = new File(folder, name);
		file.getParentFile().mkdirs();
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private static String read(File file) throws Exception {
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
	}

	private TabTextEditorObject openFile(File file) throws Exception {
		edt(() -> tabs().loadFile(file, false));
		flushEdt();
		TabTextEditorObject tab = tabs().getAlreadyLoaded(file);
		assertNotNull("not open: " + file, tab);
		return tab;
	}

	private void type(TabTextEditorObject tab, String text) throws Exception {
		edt(() -> tab.textArea.insert(text, 0));
		flushEdt();
	}

	private void select(File file) throws Exception {
		TreeFileMouseListenerTxtEditor tree = editor.mouseListenerTreeFilePanel;
		edt(() -> tree.selectedNode = new various.common.light.files.om.FileNamed(file));
	}

	/** Moves the tab as a drag to the other panel does */
	private void toOtherPanel(TabTextEditorObject tab) throws Exception {
		Method open = editor.tabSplit.getClass().getDeclaredMethod("openSecondPanel");
		open.setAccessible(true);
		Method move = editor.tabSplit.getClass().getDeclaredMethod("moveTab", CustomTabbedEditor.class, int.class, CustomTabbedEditor.class);
		move.setAccessible(true);
		edt(() -> {
			try {
				CustomTabbedEditor second = editor.tabbedEditorsList.size() > 1 ? editor.tabbedEditorsList.get(1) : (CustomTabbedEditor) open.invoke(editor.tabSplit);
				set(second, "dialogHelper", fx.dialogs);
				move.invoke(editor.tabSplit, editor.tabbedEditorsList.get(0), editor.tabbedEditorsList.get(0).indexOfTab(tab), second);
			} catch (Exception e) {
				throw new AssertionError(e);
			}
		});
		flushEdt();
		flushEdt();
	}

	// ------------------------------------------------------------------ tail

	@Test
	public void tailDoesNotStartWhenTheTextCouldNotBeSaved() throws Exception {
		File log = file("app.log", "one\n");
		TabTextEditorObject tab = openFile(log);
		type(tab, "mine ");
		assertTrue(tab.unsaved);
		fx.dialogs.answers.add(true); // save it
		edt(() -> tab.encrypted = new FailingBinding());
		edt(() -> editor.subHeaderPanel.btnTailMode.doClick(0));
		flushEdt();
		assertFalse(tab.getTailMode().get());
		assertTrue("the text is still to be saved", tab.unsaved);
		assertEquals("mine one\n", tab.textArea.getText());
		assertTrue(tab.textArea.isEditable());
	}

	private static final class FailingBinding implements gui.texteditor.commons.encrypted.EncryptedFileSupport.Binding {
		@Override
		public void write(String text, File target) throws java.io.IOException {
			throw new java.io.IOException("disk full");
		}

		@Override
		public String describe() {
			return "";
		}

		@Override
		public void close() {
			// nothing to wipe
		}
	}

	// ------------------------------------------------------------------ move and rename

	@Test
	public void movingAFileWhereItAlreadyIsKeepsIt() throws Exception {
		File f = file("a.txt", "precious");
		TabTextEditorObject tab = openFile(f);
		select(folder);
		fx.dialogs.answers.add(true); // move it
		fx.dialogs.answers.add(true); // overwrite
		edt(() -> editor.mouseListenerTreeFilePanel.moveHereCurrentItem.getActionListeners()[0].actionPerformed(null));
		flushEdt();
		assertTrue(f.isFile());
		assertEquals("precious", read(f));
		assertEquals(f, tab.loadedFile);
	}

	@Test
	public void movingAndNotOverwritingLeavesBothFiles() throws Exception {
		File f = file("a.txt", "mine");
		File other = file("sub/a.txt", "other");
		TabTextEditorObject tab = openFile(f);
		select(other.getParentFile());
		fx.dialogs.answers.add(true); // move it
		fx.dialogs.answers.add(false); // do not overwrite
		edt(() -> editor.mouseListenerTreeFilePanel.moveHereCurrentItem.getActionListeners()[0].actionPerformed(null));
		flushEdt();
		assertEquals("mine", read(f));
		assertEquals("other", read(other));
		assertEquals(1, other.getParentFile().list().length);
		assertEquals(f, tab.loadedFile);
	}

	@Test
	public void renamingAndNotOverwritingLeavesBothFiles() throws Exception {
		File f = file("a.txt", "mine");
		File other = file("b.txt", "other");
		TabTextEditorObject tab = openFile(f);
		fx.dialogs.answers.add(false);
		assertFalse(edt(() -> editor.textEditorUtils.renameFile(f, "b.txt", false)));
		flushEdt();
		assertEquals("mine", read(f));
		assertEquals("other", read(other));
		assertEquals(2, folder.list().length);
		assertEquals(f, tab.loadedFile);
	}

	@Test
	public void renamingAFileOpenInTheOtherPanelMovesItsTab() throws Exception {
		File f = file("a.txt", "mine");
		openFile(file("first.txt", "1"));
		TabTextEditorObject tab = openFile(f);
		toOtherPanel(tab);
		TabTextEditorObject moved = editor.tabbedEditorsList.get(1).getAlreadyLoaded(f);
		assertNotNull(moved);
		editor.currentTabbedEditorSelected = 0;
		assertTrue(edt(() -> editor.textEditorUtils.renameFile(f, "c.txt", false)));
		flushEdt();
		assertEquals("c.txt", moved.loadedFile.getName());
	}

	@Test
	public void renamingOverAFileOpenInATabIsRefused() throws Exception {
		File f = file("a.txt", "mine");
		File other = file("b.txt", "other");
		openFile(f);
		TabTextEditorObject second = openFile(other);
		type(second, "not saved ");
		fx.dialogs.answers.add(true); // overwrite
		edt(() -> editor.textEditorUtils.renameFile(f, "b.txt", false));
		flushEdt();
		int onB = 0;
		for (TabTextEditorObject t : tabs().loadedList.getList()) {
			onB += other.equals(t.loadedFile) ? 1 : 0;
		}
		assertEquals("two tabs on one file", 1, onB);
		assertEquals("not saved other", second.textArea.getText());
	}

	// ------------------------------------------------------------------ file tree

	private javax.swing.JTree showInTree(File child) throws Exception {
		edt(() -> editor.textEditorUtils.refreshTreeFromFolder(folder, true));
		flushEdt();
		javax.swing.JTree tree = editor.leftFileTree;
		edt(() -> {
			tree.setSize(400, 400);
			tree.expandRow(0);
			tree.clearSelection();
		});
		flushEdt();
		return tree;
	}

	private static int rowOf(javax.swing.JTree tree, File file) {
		for (int row = 0; row < tree.getRowCount(); row++) {
			if (file.equals(((various.common.light.files.om.FileNamed) tree.getPathForRow(row).getLastPathComponent()).mFile)) {
				return row;
			}
		}
		throw new AssertionError("not in the tree: " + file);
	}

	private void rightPress(javax.swing.JTree tree, File file) throws Exception {
		edt(() -> {
			java.awt.Rectangle r = tree.getRowBounds(rowOf(tree, file));
			java.awt.event.MouseEvent press = new java.awt.event.MouseEvent(tree, java.awt.event.MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(),
					java.awt.event.InputEvent.BUTTON3_DOWN_MASK, r.x + 5, r.y + 2, 1, false, java.awt.event.MouseEvent.BUTTON3);
			for (java.awt.event.MouseListener l : tree.getMouseListeners()) {
				l.mousePressed(press);
			}
		});
	}

	@Test
	public void theMenuWorksOnTheFileClicked() throws Exception {
		File a = file("a.txt", "a");
		File b = file("b.txt", "b");
		File sub = new File(folder, "sub");
		assertTrue(sub.mkdir());
		javax.swing.JTree tree = showInTree(a);
		edt(() -> tree.setSelectionRow(rowOf(tree, a)));
		rightPress(tree, sub);
		assertFalse("a folder cannot be renamed here", editor.mouseListenerTreeFilePanel.itemRename.isEnabled());
		rightPress(tree, b);
		assertTrue(editor.mouseListenerTreeFilePanel.itemRename.isEnabled());
		fx.dialogs.answers.add(true);
		edt(() -> editor.mouseListenerTreeFilePanel.getDeleteActionListener().actionPerformed(null));
		flushEdt();
		assertTrue("not clicked", a.exists());
		assertFalse(b.exists());
	}

	@Test
	public void withoutSelectionNothingHappens() throws Exception {
		File a = file("a.txt", "a");
		javax.swing.JTree tree = showInTree(a);
		edt(() -> {
			tree.clearSelection();
			editor.mouseListenerTreeFilePanel.getDeleteActionListener().actionPerformed(null);
			editor.mouseListenerTreeFilePanel.getNewFolderActionListener().actionPerformed(null);
			editor.mouseListenerTreeFilePanel.itemRename.getActionListeners()[0].actionPerformed(null);
		});
		assertTrue(a.exists());
		assertEquals(1, folder.list().length);
	}

	@Test
	public void aNewFileGetsTheExtensionOfTheLanguage() throws Exception {
		showInTree(file("a.txt", "a"));
		select(folder);
		edt(() -> editor.subHeaderPanel.comboFileFormat.setSelectedItem(gui.texteditor.commons.om.SupportedFileTextEditor.CPLUSPLUS));
		flushEdt();
		fx.dialogs.inputs.add("main");
		edt(() -> editor.mouseListenerTreeFilePanel.getItemNewFile().getActionListeners()[0].actionPerformed(null));
		flushEdt();
		assertTrue(java.util.Arrays.toString(folder.list()), new File(folder, "main.cpp").isFile());
	}

	// ------------------------------------------------------------------ saves

	@Test
	public void aSaveThatFailsIsTold() throws Exception {
		TabTextEditorObject tab = openFile(file("a.txt", "a"));
		type(tab, "b");
		edt(() -> tab.encrypted = new FailingBinding());
		edt(() -> editor.subHeaderPanel.btnSaveTextFile.doClick(0));
		flushEdt();
		assertEquals(1, fx.dialogs.errors());
		assertTrue(tab.unsaved);
	}

	/** With a legacy encoding in the preferences every other character of a draft became a question mark */
	@Test
	public void aDraftKeepsEveryCharacter() throws Exception {
		String before = System.getProperty("file.encoding");
		System.setProperty("file.encoding", "windows-1252");
		try {
			TabTextEditorObject tab = edt(() -> tabs().addTab(null));
			type(tab, "\u4e2d\u6587 \u20AC citt\u00E0 \uD83D\uDE00\nend");
			tab.tempFile = tmp.newFile("draft.txt");
			edt(() -> tab.saveTempFile());
			fx.conf.getTextEditorOpt().getOpenedFileList().clear();
			fx.conf.getTextEditorOpt().getOpenedTempFileList().clear();
			fx.conf.getTextEditorOpt().getOpenedTempFileList().add(tab.tempFile.getAbsolutePath());
			TextEditor next = edt((Callable<TextEditor>) () -> new TextEditor(fx.app, fx.conf));
			flushEdt();
			assertEquals(tab.textArea.getText(), next.getCurrentTabEditor().loadedTabObj.textArea.getText());
			assertEquals(1, next.getCurrentTabEditor().loadedList.getSize());
		} finally {
			System.setProperty("file.encoding", before);
		}
	}

	/** Only the first 512 KB were looked at, and a text without accents was taken for the encoding of the preferences */
	@Test
	public void aDraftIsReadAsItWasWritten() throws Exception {
		String before = System.getProperty("file.encoding");
		try {
			String big = new String(bigAscii("perch\u00e9 \u20AC", "UTF-8"), "UTF-8");
			String[][] cases = { { "windows-1252", big, "UTF-8" }, { "UTF-16", "plain", "UTF-8" }, { "ISO-8859-2", "\u0141\u00f3d\u017a", "ISO-8859-2" } };
			for (String[] c : cases) {
				System.setProperty("file.encoding", c[0]);
				File draft = tmp.newFile("draft-" + c[0] + ".txt");
				Files.write(draft.toPath(), c[1].getBytes(c[2]));
				fx.conf.getTextEditorOpt().getOpenedFileList().clear();
				fx.conf.getTextEditorOpt().getOpenedTempFileList().clear();
				fx.conf.getTextEditorOpt().getOpenedTempFileList().add(draft.getAbsolutePath());
				TextEditor next = edt((Callable<TextEditor>) () -> new TextEditor(fx.app, fx.conf));
				flushEdt();
				assertTrue(c[0], c[1].equals(next.getCurrentTabEditor().loadedTabObj.textArea.getText()));
			}
		} finally {
			System.setProperty("file.encoding", before);
		}
	}

	/** After a crash it came back also as a text never saved */
	@Test
	public void aDraftSavedInAFileIsNoLongerADraft() throws Exception {
		TabTextEditorObject tab = edt(() -> tabs().addTab(null));
		type(tab, "my draft");
		File draft = tmp.newFile("draft.txt");
		edt(() -> tab.tempFile = draft);
		File target = tmp.newFile("target.txt");
		edt(() -> tabs().followSavedFile(tab, target));
		assertFalse(draft.exists());
		assertEquals(target, tab.loadedFile);
	}

	// ------------------------------------------------------------------ line ends and encodings

	private static byte[] bigAscii(String end, String encoding) throws Exception {
		StringBuilder text = new StringBuilder();
		for (int i = 0; i < 20000; i++) {
			text.append("line number ").append(i).append(" of a long ascii text\n");
		}
		return text.append(end).toString().getBytes(encoding);
	}

	/** Only its first 512 KB are looked at to guess the encoding: the accents after them were lost at the first save */
	@Test
	public void aBigAnsiFileWithALateAccentIsSavedAsItWas() throws Exception {
		File f = new File(folder, "big.log");
		byte[] bytes = bigAscii("citt\u00E0 \u20AC\n", "windows-1252");
		Files.write(f.toPath(), bytes);
		TabTextEditorObject tab = openFile(f);
		assertEquals("windows-1252", tab.encoding);
		assertTrue(tab.textArea.getText().endsWith("citt\u00E0 \u20AC\n"));
		assertFalse(tab.unsaved);
		type(tab, "x");
		assertTrue(edt(() -> tabs().saveTab(tab)));
		byte[] saved = Files.readAllBytes(f.toPath());
		assertEquals(bytes.length + 1, saved.length);
		org.junit.Assert.assertArrayEquals(bytes, java.util.Arrays.copyOfRange(saved, 1, saved.length));
	}

	/** Each reload left two copies of the text in the undo: a followed log filled the memory */
	@Test
	public void reloadsOfAFollowedFileAreNotKeptInTheUndo() throws Exception {
		File f = new File(folder, "follow.log");
		Files.write(f.toPath(), "one\n".getBytes("UTF-8"));
		TabTextEditorObject tab = openFile(f);
		edt(() -> tabs().reloadCurrentTab(false));
		assertTrue("a normal reload can be undone", edt(() -> tab.textArea.canUndo()));
		tab.getTailMode().set(true);
		Files.write(f.toPath(), "one\ntwo\n".getBytes("UTF-8"));
		edt(() -> tabs().reloadCurrentTab(false));
		assertEquals("one\ntwo\n", tab.textArea.getText());
		assertFalse(edt(() -> tab.textArea.canUndo()));
		assertFalse(tab.unsaved);
	}

	/** The same file in two tabs: the save of one undid the other */
	@Test
	public void aFileOpenInTheOtherPanelIsShownThere() throws Exception {
		File f = new File(folder, "shared.txt");
		Files.write(f.toPath(), "shared".getBytes("UTF-8"));
		TabTextEditorObject tab = openFile(f);
		edt(() -> tabs().addTab(null));
		toOtherPanel(tab);
		edt(() -> editor.tabbedEditorsList.get(0).loadFile(f));
		flushEdt();
		assertNull(editor.tabbedEditorsList.get(0).getAlreadyLoaded(f));
		assertEquals(1, editor.currentTabbedEditorSelected);
		assertEquals(f, tabs().loadedTabObj.loadedFile);
	}

	/** A save of a tab in the background (or with the check of the files off) wrote over the work of another program without a word */
	@Test
	public void aSaveOverAFileChangedOutsideAsks() throws Exception {
		File f = new File(folder, "both.txt");
		Files.write(f.toPath(), "start".getBytes("UTF-8"));
		TabTextEditorObject tab = openFile(f);
		type(tab, "x");
		edt(() -> tabs().addTab(null));
		flushEdt();
		Files.write(f.toPath(), "written by somebody else".getBytes("UTF-8"));
		fx.dialogs.answers.add(false);
		assertFalse(edt(() -> tabs().saveTab(tab)));
		assertEquals("written by somebody else", new String(Files.readAllBytes(f.toPath()), "UTF-8"));
		assertTrue(tab.unsaved);
		fx.dialogs.answers.add(true);
		assertTrue(edt(() -> tabs().saveTab(tab)));
		assertEquals("xstart", new String(Files.readAllBytes(f.toPath()), "UTF-8"));
		assertTrue("only once", edt(() -> tabs().saveTab(tab)));
	}

	@Test
	public void mixedLineEndsAreTold() throws Exception {
		File f = new File(folder, "plain.txt");
		Files.write(f.toPath(), "a\r\nb\r\n".getBytes("UTF-8"));
		openFile(f);
		assertFalse(tabs().loadedTabObj.mixedLineEnds);
		File mixed = new File(folder, "mixed.txt");
		Files.write(mixed.toPath(), "a\r\nb\nc\r\n".getBytes("UTF-8"));
		openFile(mixed);
		assertTrue(tabs().loadedTabObj.mixedLineEnds);
	}

	@Test
	public void bytesThatCannotBeReadAreNotLostWithoutAsking() throws Exception {
		fx.conf.getTextEditorOpt().autoDetectEncoding = false; // always the encoding of the preferences
		File f = new File(folder, "ansi.txt");
		byte[] bytes = "citt\u00E0".getBytes("windows-1252");
		Files.write(f.toPath(), bytes);
		TabTextEditorObject tab = openFile(f);
		type(tab, "x");
		fx.dialogs.answers.add(false);
		assertFalse(edt(() -> tabs().saveTab(tab)));
		org.junit.Assert.assertArrayEquals(bytes, Files.readAllBytes(f.toPath()));
		assertTrue(tab.unsaved);
		fx.dialogs.answers.add(true);
		assertTrue(edt(() -> tabs().saveTab(tab)));
		assertTrue("asked once", edt(() -> tabs().saveTab(tab)));
	}

	/** Windows: the text after the part that another program keeps locked was missing, and a save cut the file */
	@Test
	public void aFileLockedInPartIsNotOpenedCut() throws Exception {
		Assume.assumeTrue(System.getProperty("os.name").startsWith("Windows"));
		File f = new File(folder, "locked.log");
		Files.write(f.toPath(), bigAscii("end", "UTF-8"));
		try (java.nio.channels.FileChannel channel = java.nio.channels.FileChannel.open(f.toPath(), java.nio.file.StandardOpenOption.READ, java.nio.file.StandardOpenOption.WRITE);
				java.nio.channels.FileLock lock = channel.lock(300000, 10, false)) {
			edt(() -> tabs().loadFile(f, false));
			flushEdt();
			assertNull(tabs().getAlreadyLoaded(f));
			assertEquals(1, fx.dialogs.errors());
		}
	}

	@Test
	public void theChosenLineEndIsAChangeToSave() throws Exception {
		File f = file("a.txt", "one\ntwo\n");
		TabTextEditorObject tab = openFile(f);
		assertEquals(EOL.LF, tab.eol);
		Method replace = TabTextEditorObject.class.getDeclaredMethod("getReplaceEol", EOL.class, boolean.class);
		replace.setAccessible(true);
		edt(() -> {
			try {
				((javax.swing.Action) replace.invoke(tab, EOL.CRLF, false)).actionPerformed(null);
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
		flushEdt();
		assertTrue(tab.unsaved);
		edt(() -> tabs().saveTab(tab));
		assertEquals("one\r\ntwo\r\n", read(f));
		assertFalse(tab.unsaved);
	}

	@Test
	public void undoBackToTheFileIsSavedInEveryEncoding() throws Exception {
		for (String encoding : new String[] { "UTF-8", "windows-1252", "UTF-16LE" }) {
			File f = new File(folder, encoding + ".txt");
			Files.write(f.toPath(), ((encoding.startsWith("UTF-16") ? "\uFEFF" : "") + "citt\u00E0\r\nper\u00F2").getBytes(encoding));
			TabTextEditorObject tab = openFile(f);
			edt(() -> {
				tab.textArea.beginAtomicEdit();
				tab.textArea.insert("x", 0);
				tab.textArea.endAtomicEdit();
			});
			flushEdt();
			assertTrue(encoding, tab.unsaved);
			assertTrue(encoding, edt(() -> editor.textEditorUtils.checkCurrentFileIsUnsaved()));
			edt(() -> tab.textArea.undoLastAction());
			edt(() -> editor.textEditorUtils.updateCurrentUnsavedFromFileRead());
			flushEdt();
			assertFalse(encoding + " (" + tab.encoding + ")", tab.unsaved);
		}
	}

	@Test
	public void undoDoesNotForgetAnEncodingChosen() throws Exception {
		File f = file("a.txt", "one\ntwo");
		TabTextEditorObject tab = openFile(f);
		edt(() -> {
			tab.encoding = "UTF-16LE";
			tab.encodingConverted = true;
			tab.unsaved = true;
			editor.textEditorUtils.updateCurrentUnsavedFromFileRead();
		});
		assertTrue(tab.unsaved);
	}

	// ------------------------------------------------------------------ two panels

	@Test
	public void aTextWithoutFileGoesToTheOtherPanel() throws Exception {
		TabTextEditorObject tab = edt(() -> tabs().addTab(null));
		type(tab, "my draft");
		File draft = tmp.newFile("draft.txt");
		tab.tempFile = draft;
		assertTrue(tab.unsaved);
		toOtherPanel(tab);
		CustomTabbedEditor second = editor.tabbedEditorsList.get(1);
		assertEquals(1, second.loadedList.getSize());
		TabTextEditorObject moved = second.loadedList.getList().get(0);
		assertEquals("my draft", moved.textArea.getText());
		assertTrue(moved.unsaved);
		assertNull(moved.loadedFile);
		assertEquals(draft, moved.tempFile);
		assertTrue("closing the first tab does not delete it", draft.isFile());
	}

	@Test
	public void closingAsksWithTheNameOfTheFile() throws Exception {
		TabTextEditorObject tab = openFile(file("budget.txt", "1"));
		type(tab, "2");
		fx.dialogs.answers.add(null);
		assertFalse(edt(() -> editor.askSave(tabs().indexOfTab(tab))));
		assertTrue(fx.dialogs.questions.toString(), fx.dialogs.questions.get(0).contains("budget.txt"));
	}

	/** The area was not editable, but Enter and the text tools changed the text of the log all the same, and a save would put it on the disk */
	@Test
	public void theTextOfAFollowedFileCannotBeChanged() throws Exception {
		File log = file("app.log", "one two\nthree  \n");
		TabTextEditorObject tab = openFile(log);
		edt(() -> tabs().removeTab(0)); // the empty one of the start
		flushEdt();
		type(tab, "x"); // something to undo, already saved
		assertTrue(edt((Callable<Boolean>) () -> tabs().saveTab(tab)));
		edt(() -> editor.subHeaderPanel.btnTailMode.doClick(0));
		flushEdt();
		assertTrue(tab.getTailMode().get());
		String text = tab.textArea.getText();
		edt(() -> {
			tab.textArea.selectAll();
			tab.textArea.getActionMap().get(javax.swing.text.DefaultEditorKit.insertBreakAction)
				.actionPerformed(new java.awt.event.ActionEvent(tab.textArea, java.awt.event.ActionEvent.ACTION_PERFORMED, "\n"));
			tab.getUppercaseListener().actionPerformed(null);
			editor.subHeaderPanel.btnBase64Encode.doClick(0);
			editor.subHeaderPanel.btnRemoveSpaces.doClick(0);
			editor.subHeaderPanel.btnUndo.doClick(0);
			tab.textArea.undoLastAction();
			tab.textArea.replaceSelection("a template");
			tab.textArea.replaceRange("a template", 0, 3);
			// paste and drop, without the clipboard of the system
			tab.textArea.getTransferHandler().importData(new javax.swing.TransferHandler.TransferSupport(tab.textArea, new java.awt.datatransfer.StringSelection("pasted")));
		});
		gui.texteditor.commons.om.MacroLibrary macros = new gui.texteditor.commons.om.MacroLibrary(new File(folder, "macros"));
		edt(() -> {
			org.fife.ui.rtextarea.RTextArea.beginRecordingMacro();
			tab.textArea.getActionMap().get(javax.swing.text.DefaultEditorKit.defaultKeyTypedAction)
				.actionPerformed(new java.awt.event.ActionEvent(tab.textArea, java.awt.event.ActionEvent.ACTION_PERFORMED, "z"));
			org.fife.ui.rtextarea.RTextArea.endRecordingMacro();
			try {
				macros.save("m", org.fife.ui.rtextarea.RTextArea.getCurrentMacro());
			} catch (java.io.IOException e) {
				throw new AssertionError(e);
			}
			macros.play(tab.textArea, "m", 2);
			try {
				java.lang.reflect.Method rectangle = tab.textArea.getClass().getDeclaredMethod("applyRectangle", int.class, int.class, int.class, int.class);
				rectangle.setAccessible(true);
				tab.textArea.setSize(600, 300); // never shown: without a size there are no positions
				rectangle.invoke(tab.textArea, 0, 1, 2, 20);
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
			assertTrue(tab.textArea.hasRectangle());
			tab.textArea.rectangularPaste("much longer than the lines of the log");
			tab.textArea.rectangularDelete(true);
		});
		flushEdt();
		assertEquals(text, tab.textArea.getText());
		assertFalse(tab.unsaved);

		Files.write(log.toPath(), "four\n".getBytes(StandardCharsets.UTF_8), java.nio.file.StandardOpenOption.APPEND);
		edt(() -> tabs().reloadCurrentTab(false));
		flushEdt();
		assertEquals(text + "four\n", tab.textArea.getText());
		edt(() -> {
			tab.getUppercaseListener().actionPerformed(null);
			editor.subHeaderPanel.btnUndo.doClick(0);
		});
		flushEdt();
		assertEquals("also after the reading", text + "four\n", tab.textArea.getText());
		assertFalse(tab.unsaved);

		edt(() -> tabs().removeAllTabs(true));
		flushEdt();
		assertEquals("", tab().textArea.getText());
		type(tab(), "new text");
		assertEquals("the tab left is for a new text", "new text", tab().textArea.getText());
		assertTrue(tab().textArea.isEditable());
	}

	/** The tabs of the second panel stayed as they were */
	@Test
	public void spacesAreShownInBothPanels() throws Exception {
		openFile(file("first.txt", "a b"));
		java.lang.reflect.Method open = editor.tabSplit.getClass().getDeclaredMethod("openSecondPanel");
		open.setAccessible(true);
		gui.texteditor.commons.tabbededitor.CustomTabbedEditor second = edt(
				(Callable<gui.texteditor.commons.tabbededitor.CustomTabbedEditor>) () -> (gui.texteditor.commons.tabbededitor.CustomTabbedEditor) open.invoke(editor.tabSplit));
		second.dialogHelper = fx.dialogs;
		TabTextEditorObject other = edt((Callable<TabTextEditorObject>) () -> second.addTab(null));
		flushEdt();
		java.lang.reflect.Method toggle = editor.subHeaderPanel.getClass().getDeclaredMethod("toggleInvisibleCharacters", boolean.class);
		toggle.setAccessible(true);
		boolean before = other.textArea.isWhitespaceVisible();
		try {
			edt((Callable<Object>) () -> toggle.invoke(editor.subHeaderPanel, true));
			assertEquals(!before, other.textArea.isWhitespaceVisible());
			assertEquals(!before, tab().textArea.isWhitespaceVisible());
		} finally {
			edt((Callable<Object>) () -> toggle.invoke(editor.subHeaderPanel, true));
			edt(() -> second.removeAllTabs(true));
			flushEdt();
		}
	}

	/** Closing an old ANSI file in the only tab: the next text was written in ANSI too, with its line ends */
	@Test
	public void theEmptiedTabForgetsHowTheClosedFileWasWritten() throws Exception {
		File ansi = new File(folder, "old.txt");
		Files.write(ansi.toPath(), "perch\u00E9\n".getBytes("windows-1252"));
		assertEquals("windows-1252", openFile(ansi).encoding);
		edt(() -> tabs().removeTab(0)); // the empty one of the start
		edt(() -> tabs().removeAllTabs(true));
		flushEdt();
		assertEquals(null, tab().encoding);
		assertEquals(null, tab().eol);
		assertEquals(null, tab().diskStamp);
	}

	/** The draft of a text saved encrypted stayed on the disk in plain form, and the same file could be bound to two tabs */
	@Test
	public void savingEncryptedDeletesTheDraftAndFollowsTheFile() throws Exception {
		File open = file("open.txt", "x");
		openFile(open);
		TabTextEditorObject tab = edt((Callable<TabTextEditorObject>) () -> tabs().addTab(null));
		flushEdt();
		type(tab, "secret");
		File draft = file("draft.txt", "secret");
		File target = new File(folder, "secret.scp2");
		File[] chosen = { open };
		Object encrypted = new screept.gui.utils.texteditor.EncryptedFilesScreepT(null, () -> false) {
			@Override
			public Binding newBinding(String name) {
				return new Binding() {
					@Override
					public void write(String text, File to) throws java.io.IOException {
						Files.write(to.toPath(), new byte[] { 1 });
					}

					@Override
					public String describe() {
						return "test";
					}

					@Override
					public void close() {
						// nothing to wipe
					}
				};
			}
		};
		edt(() -> tab.tempFile = draft);
		set(tabs().tabEditorManager, "encryptedFiles", encrypted);
		gui.commons.dialogutils.GenericFileChooserDialog before = maingUI.MainGuiGeneralAppStarter.fileDialogHelper;
		maingUI.MainGuiGeneralAppStarter.fileDialogHelper = new gui.commons.dialogutils.GenericFileChooserDialog(fx.conf) {
			@Override
			public File fileWrite(javax.swing.JFrame parent, String name, File dir, gui.commons.dialogutils.ExtensionFileFilter[] filters) {
				return chosen[0];
			}
		};
		try {
			javax.swing.JButton save = (javax.swing.JButton) screept.gui.GuiTestSupport.get(editor.headerPanel, "btnSaveEncrypted");
			edt(() -> save.doClick(0));
			flushEdt();
			assertEquals("another tab has it", "x", read(open));
			assertEquals(1, fx.dialogs.warnings());
			assertTrue(draft.isFile());

			chosen[0] = target;
			edt(() -> save.doClick(0));
			flushEdt();
		} finally {
			maingUI.MainGuiGeneralAppStarter.fileDialogHelper = before;
		}
		assertEquals(1, target.length());
		assertEquals(target, tab.loadedFile);
		assertFalse(tab.unsaved);
		assertFalse("in plain form", draft.exists());
		assertTrue(fx.conf.getTextEditorOpt().lastOpenedFiles.toString().contains("secret.scp2"));
	}

	/** The last tab is emptied and used again: a new text written there is not the file closed before */
	@Test
	public void aNewTextInTheLastTabIsNotAskedWithTheNameOfTheClosedFile() throws Exception {
		openFile(file("closed.txt", "1"));
		edt(() -> tabs().removeTab(0)); // the empty one of the start
		edt(() -> tabs().removeAllTabs(true));
		flushEdt();
		type(tab(), "new");
		fx.dialogs.answers.add(null);
		assertFalse(edt(() -> editor.askSave(0)));
		assertFalse(fx.dialogs.questions.toString(), fx.dialogs.questions.get(0).contains("closed.txt"));
	}

	/** With a \r in the document what is typed at the end of the line goes after it, and the line is saved as two */
	@Test
	public void decodedBase64HasTheLineEndsOfTheDocument() throws Exception {
		TabTextEditorObject tab = openFile(file("b64.txt", "YQ0KYg0=")); // a CR LF b CR
		edt(() -> editor.subHeaderPanel.convertBase64(false));
		flushEdt();
		assertEquals("a\nb\n", tab.textArea.getText());
	}

	/** Who writes a log can be in the middle of a letter: the rest of the text must not change its encoding for that */
	@Test
	public void aLetterWrittenInPartDoesNotChangeTheEncodingOfAFollowedFile() throws Exception {
		File log = file("half.log", "gi\u00e0\n");
		TabTextEditorObject tab = openFile(log);
		tab.getTailMode().set(true);
		byte[] whole = "gi\u00e0\nperch\u00e9".getBytes(StandardCharsets.UTF_8);
		Files.write(log.toPath(), java.util.Arrays.copyOf(whole, whole.length - 1));
		edt(() -> tabs().reloadCurrentTab(false));
		assertTrue(tab.textArea.getText(), tab.textArea.getText().startsWith("gi\u00e0\nperch"));
		Files.write(log.toPath(), whole);
		edt(() -> tabs().reloadCurrentTab(false));
		assertEquals("gi\u00e0\nperch\u00e9", tab.textArea.getText());
		Files.write(log.toPath(), "gi\u00e0\nperch\u00e9 no".getBytes("windows-1252"));
		edt(() -> tabs().reloadCurrentTab(false));
		assertEquals("really another encoding", "gi\u00e0\nperch\u00e9 no", tab.textArea.getText());
	}

	/** The question about the bytes that could not be read follows the tab */
	@Test
	public void unreadableBytesAreAskedAlsoInTheOtherPanel() throws Exception {
		File f = new File(folder, "bytes.txt");
		Files.write(f.toPath(), "gi\u00e0 ".getBytes("windows-1252"));
		TabTextEditorObject tab = openFile(f);
		tab.forcedEncoding = "UTF-8"; // chosen by hand, and wrong
		edt(() -> tabs().reloadCurrentTab(false));
		assertTrue(tab.unreadableBytes);
		type(tab, "x");
		edt(() -> tabs().addTab(null));
		toOtherPanel(tab);
		TabTextEditorObject moved = editor.tabbedEditorsList.get(1).getAlreadyLoaded(f);
		assertTrue(moved.unreadableBytes);
	}
}
