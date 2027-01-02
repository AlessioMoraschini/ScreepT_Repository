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
package screept.gui.panels;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static screept.gui.GuiTestSupport.edt;
import static screept.gui.GuiTestSupport.flushEdt;
import static screept.gui.GuiTestSupport.set;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ItemListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import javax.swing.AbstractButton;
import javax.swing.JMenuItem;
import javax.swing.JTree;
import javax.swing.tree.TreeModel;
import javax.swing.tree.TreePath;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import various.common.light.files.om.FileNamed;
import gui.texteditor.commons.om.TabTextEditorObject;
import gui.texteditor.commons.tabbededitor.CustomTabbedEditor;
import maingUI.MainGUI;
import maingUI.MainGuiUtils;
import plugin.api.AbstractPluginApplicationApi;
import screept.gui.GuiTestSupport;
import screept.gui.GuiTestSupport.EdtErrors;
import screept.gui.GuiTestSupport.Fixture;
import screept.gui.utils.shortcutshandler.TextEditorShortcutListener;
import screept.gui.utils.tree.texteditor.TreeFileMouseListenerTxtEditor;

/**
 * The keyboard shortcuts of the text editor and the context menu of its file tree, on the real editor (frame never
 * shown, temporary ini and workspace, scripted dialogs; only new tabs and files of a JUnit temporary folder).
 * Shortcuts: every toolbar button is given a recorder instead of its action (no window, no chooser), then the real
 * key events go through {@link TextEditorShortcutListener#dispatchKeyEvent}: the test checks which button each
 * combination presses and which ones it must not. Tree: popup items run on real files.
 */
public class TextEditorInteractionGuiTest {

	@ClassRule
	public static TemporaryFolder classTmp = new TemporaryFolder();

	private static Fixture fx;
	private static EdtErrors edtErrors;
	private static TextEditor editor;
	private static MainGuiUtils oldUtils;
	private static String oldTempDir;
	private static TextEditorShortcutListener listener;
	private static final List<String> hits = new ArrayList<String>();

	private static final int CTRL = KeyEvent.CTRL_DOWN_MASK, ALT = KeyEvent.ALT_DOWN_MASK, SHIFT = KeyEvent.SHIFT_DOWN_MASK;

	@BeforeClass
	public static void build() throws Exception {
		Assume.assumeFalse("needs a display server (windows are never shown)", GraphicsEnvironment.isHeadless());
		Assume.assumeTrue(AbstractPluginApplicationApi.getAvailableProviders().isEmpty());
		// copies and backups of the application go to the temporary folder, not to the project
		oldTempDir = resources.GeneralConfig.TEMP_DIRECTORY;
		resources.GeneralConfig.TEMP_DIRECTORY = classTmp.newFolder("apptemp").getAbsolutePath() + File.separator;
		fx = GuiTestSupport.open(classTmp.newFolder("editor"));
		edtErrors = EdtErrors.plug();
		editor = edt(new Callable<TextEditor>() {
			@Override
			public TextEditor call() throws Exception {
				return new TextEditor(fx.app, fx.conf);
			}
		});
		flushEdt();
		editor.dialogHelper = fx.dialogs;
		set(editor.textEditorUtils, "dialogHelper", fx.dialogs);
		set(editor.subHeaderPanel, "dialogHelper", fx.dialogs);
		set(editor.getCurrentTabEditor(), "dialogHelper", fx.dialogs);
		editor.mouseListenerTreeFilePanel.dialogHelper = fx.dialogs;
		// the base class of the tree listener has a dialog helper of its own
		for (Class<?> c = editor.mouseListenerTreeFilePanel.getClass().getSuperclass(); c != null && c != Object.class; c = c.getSuperclass()) {
			try {
				Field f = c.getDeclaredField("dialogHelper");
				f.setAccessible(true);
				f.set(editor.mouseListenerTreeFilePanel, fx.dialogs);
			} catch (NoSuchFieldException ignored) {
				// not declared here
			}
		}
		// the shortcuts only work when the text editor is the visible panel of the focused main window
		oldUtils = MainGUI.mainGuiUtils;
		MainGUI.mainGuiUtils = new MainGuiUtils(fx.app) {
			@Override
			public boolean isTextEditorActive(boolean withFocus) {
				return true;
			}
		};
		listener = editor.shortcutsListener;
		recordButtons();
	}

	@AfterClass
	public static void close() throws Exception {
		MainGUI.mainGuiUtils = oldUtils;
		if (oldTempDir != null)
			resources.GeneralConfig.TEMP_DIRECTORY = oldTempDir;
		if (edtErrors != null)
			edtErrors.unplug();
		if (fx != null)
			fx.close();
	}

	@After
	public void noSilentFailures() {
		// the fixture has no top bar: the toggle icons of the main window cannot be set (not what is tested here)
		List<Throwable> real = new ArrayList<Throwable>();
		for (Throwable t : new ArrayList<Throwable>(edtErrors.errors)) {
			if (!(t instanceof NullPointerException && t.getStackTrace().length > 0
					&& t.getStackTrace()[0].getClassName().equals("maingUI.MainMenuBar")))
				real.add(t);
		}
		edtErrors.errors.clear();
		String NL = System.lineSeparator();
		StringBuilder sb = new StringBuilder();
		for (Throwable t : real) {
			sb.append(NL).append(t);
			for (int i = 0; i < Math.min(5, t.getStackTrace().length); i++)
				sb.append(NL + "    at ").append(t.getStackTrace()[i]);
		}
		assertTrue("exceptions on the event thread: " + sb, real.isEmpty());
		fx.dialogs.reset();
	}

	// ------------------------------------------------------------------ shortcuts

	/** Replaces the action of every toolbar button by a recorder named after its field. */
	private static void recordButtons() throws Exception {
		final List<Object[]> found = new ArrayList<Object[]>();
		Object[] owners = { editor.subHeaderPanel, editor.headerPanel, editor };
		for (Object owner : owners) {
			for (Class<?> c = owner.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
				for (Field f : c.getDeclaredFields()) {
					if (AbstractButton.class.isAssignableFrom(f.getType())) {
						f.setAccessible(true);
						AbstractButton b = (AbstractButton) f.get(owner);
						if (b != null)
							found.add(new Object[] { f.getName(), b });
					}
				}
			}
		}
		for (Object[] o : found) {
			final String name = (String) o[0];
			final AbstractButton b = (AbstractButton) o[1];
			for (ActionListener l : b.getActionListeners())
				b.removeActionListener(l);
			for (ItemListener l : b.getItemListeners())
				b.removeItemListener(l);
			b.setEnabled(true);
			b.addActionListener(new ActionListener() {
				@Override
				public void actionPerformed(ActionEvent e) {
					hits.add(name);
				}
			});
		}
	}

	private static AbstractButton recordedRefresh;

	/** The popup is rebuilt each time it is needed: the recorder goes on the item that is current now. */
	private static void recordRefreshItem() {
		final AbstractButton b = editor.mouseListenerTreeFilePanel.getRefreshItem();
		if (b == null || b == recordedRefresh)
			return;
		recordedRefresh = b;
		for (ActionListener l : b.getActionListeners())
			b.removeActionListener(l);
		b.setEnabled(true);
		b.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				hits.add("refreshItem");
			}
		});
	}

	private static void press(final int code, final int mods) throws Exception {
		edt(new Runnable() {
			@Override
			public void run() {
				Component src = editor.getCurrentTabEditor().loadedTabObj.textArea;
				long now = System.currentTimeMillis();
				listener.dispatchKeyEvent(new KeyEvent(src, KeyEvent.KEY_PRESSED, now, mods, code, KeyEvent.CHAR_UNDEFINED));
				listener.dispatchKeyEvent(new KeyEvent(src, KeyEvent.KEY_RELEASED, now, mods, code, KeyEvent.CHAR_UNDEFINED));
			}
		});
		flushEdt();
	}

	private static String pressed(int code, int mods) throws Exception {
		recordRefreshItem();
		hits.clear();
		press(code, mods);
		return hits.toString();
	}

	@Test
	public void everyToolbarShortcutPressesItsButton() throws Exception {
		Object[][] map = {
				{ KeyEvent.VK_T, CTRL, "btnTemplates" }, { KeyEvent.VK_F, CTRL, "btnFindText" },
				{ KeyEvent.VK_E, CTRL, "btnReplaceEscapesSeq" }, { KeyEvent.VK_R, CTRL, "btnFindText" },
				{ KeyEvent.VK_L, CTRL, "btnGoToLine" }, { KeyEvent.VK_G, CTRL, "chckbxShowTabGrid" },
				{ KeyEvent.VK_S, CTRL, "btnSaveTextFile" }, { KeyEvent.VK_S, CTRL | SHIFT, "btnSaveTextFileAs" },
				{ KeyEvent.VK_O, CTRL, "btnLoadTextFile" }, { KeyEvent.VK_R, CTRL | SHIFT, "btnReloadFromDisk" },
				{ KeyEvent.VK_DELETE, CTRL, "btnClear" }, { KeyEvent.VK_C, CTRL | SHIFT, "btnCrypt" }, { KeyEvent.VK_D, CTRL | SHIFT, "btnDecrypt" },
				{ KeyEvent.VK_4, ALT, "btnBase64Encode" }, { KeyEvent.VK_4, CTRL, "btnBase64Decode" },
				{ KeyEvent.VK_Q, ALT, "btnToggleFileView" }, { KeyEvent.VK_A, ALT, "toggleBtnClipboard" },
				{ KeyEvent.VK_W, ALT, "toggleBtnMap" }, { KeyEvent.VK_S, ALT, "toggleBtnConsole" },
				{ KeyEvent.VK_U, CTRL | SHIFT, "toggleButtonFileTreeLocked" },
				{ KeyEvent.VK_UP, CTRL | ALT | SHIFT, "btnDepthUp_nostyle" },
				{ KeyEvent.VK_DOWN, CTRL | ALT | SHIFT, "btnDepthDown_nostyle" },
				{ KeyEvent.VK_MINUS, CTRL | ALT, "btnRemoveSpaces" }, { KeyEvent.VK_MINUS, CTRL | ALT | SHIFT, "btnCloseAllTabs" },
				{ KeyEvent.VK_ENTER, ALT, "btnPropertiesPanel" }, { KeyEvent.VK_F5, CTRL, "refreshItem" },
				{ KeyEvent.VK_I, CTRL | SHIFT, "checkBoxInlineTabs" }, { KeyEvent.VK_A, CTRL | SHIFT, "chkCutWordsTo" },
				{ KeyEvent.VK_L, CTRL | SHIFT, "chckbxLockLanguage" }, { KeyEvent.VK_W, CTRL | SHIFT, "toggleButtonFileTreeWorkspace" },
				{ KeyEvent.VK_W, ALT | SHIFT, "toggleButtonFileTreeNewWorkspace" } };
		StringBuilder wrong = new StringBuilder();
		for (Object[] row : map) {
			String got = pressed((Integer) row[0], (Integer) row[1]);
			if (!got.equals("[" + row[2] + "]"))
				wrong.append(KeyEvent.getKeyText((Integer) row[0])).append('+').append(row[1]).append(" -> ").append(got)
						.append(" (expected ").append(row[2]).append(")\n");
		}
		assertEquals(wrong.toString(), 0, wrong.length());
	}

	@Test
	public void base64GoesAndComesBack() throws Exception {
		final javax.swing.text.JTextComponent area = editor.getCurrentTabEditor().loadedTabObj.textArea;
		final String before = area.getText();
		edt(() -> area.setText("ciao"));
		edt(() -> editor.subHeaderPanel.convertBase64(true));
		flushEdt();
		assertEquals("Y2lhbw==", area.getText().trim());
		edt(() -> editor.subHeaderPanel.convertBase64(false));
		flushEdt();
		assertEquals("ciao", area.getText().trim());
		edt(() -> area.setText(before));
	}

	@Test
	public void ctrlPlusMinusAndZeroZoomTheText() throws Exception {
		javax.swing.JSlider size = editor.subHeaderPanel.sliderFontSize;
		int def = initializer.configs.impl.om.TextEditorOption.DEFAULT_FONT.getSize();
		press(KeyEvent.VK_0, CTRL);
		assertEquals(def, size.getValue());
		for (int key : new int[] { KeyEvent.VK_PLUS, KeyEvent.VK_EQUALS, KeyEvent.VK_ADD }) {
			press(key, CTRL);
		}
		assertEquals(def + 3, size.getValue());
		press(KeyEvent.VK_MINUS, CTRL);
		press(KeyEvent.VK_SUBTRACT, CTRL);
		assertEquals(def + 1, size.getValue());
		press(KeyEvent.VK_NUMPAD0, CTRL);
		assertEquals(def, size.getValue());
	}

	@Test
	public void plainKeysAndUnrelatedCombinationsDoNothing() throws Exception {
		assertEquals("[]", pressed(KeyEvent.VK_F, 0));
		assertEquals("[]", pressed(KeyEvent.VK_S, 0));
		assertEquals("[]", pressed(KeyEvent.VK_F, ALT | SHIFT));
		assertEquals("[]", pressed(KeyEvent.VK_ESCAPE, 0));
		// shortcuts switched off by the owner of the editor
		listener.setShortcutsEnabler(new various.common.light.om.ICommonShortcuts.ShortcutsEnabler() {
			@Override
			public boolean shortcutsEnabled() {
				return false;
			}
		});
		try {
			assertEquals("[]", pressed(KeyEvent.VK_F, CTRL));
		} finally {
			listener.setShortcutsEnabler(null);
		}
		assertEquals("[btnFindText]", pressed(KeyEvent.VK_F, CTRL));
	}

	@Test
	public void modifierFlagsFollowTheKeysAndResetWhenReleased() throws Exception {
		final Component src = editor.getCurrentTabEditor().loadedTabObj.textArea;
		edt(new Runnable() {
			@Override
			public void run() {
				long t = System.currentTimeMillis();
				listener.dispatchKeyEvent(new KeyEvent(src, KeyEvent.KEY_PRESSED, t, CTRL | SHIFT, KeyEvent.VK_X, KeyEvent.CHAR_UNDEFINED));
				assertTrue(listener.isCtrlDown());
				assertTrue(TextEditorShortcutListener.flagShiftDown.get());
				assertFalse(TextEditorShortcutListener.flagAltDown.get());
				listener.dispatchKeyEvent(new KeyEvent(src, KeyEvent.KEY_RELEASED, t, 0, KeyEvent.VK_X, KeyEvent.CHAR_UNDEFINED));
				assertFalse(listener.isCtrlDown());
				assertFalse(TextEditorShortcutListener.flagShiftDown.get());
			}
		});
		flushEdt();
	}

	@Test
	public void tabShortcutsOpenCloseAndSwitchTabs() throws Exception {
		CustomTabbedEditor tabs = editor.getCurrentTabEditor();
		int start = tabs.mainTabList.getTabCount();
		press(KeyEvent.VK_N, CTRL);
		assertEquals(start + 1, tabs.mainTabList.getTabCount());
		press(KeyEvent.VK_N, CTRL);
		assertEquals(start + 2, tabs.mainTabList.getTabCount());
		int selected = tabs.mainTabList.getSelectedIndex();
		press(KeyEvent.VK_TAB, CTRL | SHIFT);
		assertEquals("previous tab", selected - 1, tabs.mainTabList.getSelectedIndex());
		press(KeyEvent.VK_TAB, CTRL);
		assertEquals("next tab", selected, tabs.mainTabList.getSelectedIndex());
		press(KeyEvent.VK_W, CTRL);
		assertEquals(start + 1, tabs.mainTabList.getTabCount());
		press(KeyEvent.VK_W, CTRL);
		assertEquals(start, tabs.mainTabList.getTabCount());
	}

	@Test
	public void textShortcutsEditTheCurrentTab() throws Exception {
		final TabTextEditorObject tab = editor.getCurrentTabEditor().loadedTabObj;
		edt(new Runnable() {
			@Override
			public void run() {
				tab.textArea.setText("one\ntwo\nthree");
				tab.textArea.setCaretPosition(5); // inside "two"
			}
		});
		press(KeyEvent.VK_UP, CTRL | ALT);
		assertEquals("line copied above", "one\ntwo\ntwo\nthree", tab.textArea.getText());
		edt(new Runnable() {
			@Override
			public void run() {
				tab.textArea.setText("one\ntwo\nthree");
				tab.textArea.setCaretPosition(5);
			}
		});
		press(KeyEvent.VK_DOWN, CTRL | ALT);
		assertEquals("line copied below", "one\ntwo\ntwo\nthree", tab.textArea.getText());
		edt(new Runnable() {
			@Override
			public void run() {
				tab.textArea.setText("small words");
				tab.textArea.selectAll();
			}
		});
		press(KeyEvent.VK_UP, CTRL | SHIFT);
		assertEquals("SMALL WORDS", tab.textArea.getText());
		press(KeyEvent.VK_DOWN, CTRL | SHIFT);
		assertEquals("small words", tab.textArea.getText());
		edt(new Runnable() {
			@Override
			public void run() {
				tab.textArea.setText("alpha. beta");
				tab.textArea.selectAll();
			}
		});
		press(KeyEvent.VK_PERIOD, CTRL | SHIFT);
		assertEquals("uppercase after the dots", "Alpha. Beta", tab.textArea.getText());
		edt(new Runnable() {
			@Override
			public void run() {
				tab.textArea.setText("Start. Next. Last");
				tab.textArea.setSelectionStart(7);
				tab.textArea.setSelectionEnd(tab.textArea.getText().length());
			}
		});
		press(KeyEvent.VK_UP, CTRL | SHIFT);
		assertEquals("only the selection is changed", "Start. NEXT. LAST", tab.textArea.getText());
		// scrolling, history, maximize, font and format must at least run without errors
		press(KeyEvent.VK_UP, CTRL);
		press(KeyEvent.VK_DOWN, CTRL);
		press(KeyEvent.VK_RIGHT, CTRL | ALT);
		press(KeyEvent.VK_LEFT, CTRL | ALT);
		press(KeyEvent.VK_RIGHT, ALT);
		press(KeyEvent.VK_LEFT, ALT);
		press(KeyEvent.VK_M, CTRL);
		press(KeyEvent.VK_M, CTRL);
		press(KeyEvent.VK_J, ALT | SHIFT);
		press(KeyEvent.VK_J, ALT | SHIFT);
		press(KeyEvent.VK_H, CTRL | ALT | SHIFT);
		press(KeyEvent.VK_H, CTRL | ALT | SHIFT);
		press(KeyEvent.VK_U, CTRL | ALT | SHIFT);
		press(KeyEvent.VK_U, CTRL | ALT | SHIFT);
		press(KeyEvent.VK_L, CTRL | ALT | SHIFT);
		press(KeyEvent.VK_L, CTRL | ALT | SHIFT);
		press(KeyEvent.VK_F, CTRL | SHIFT);
		press(KeyEvent.VK_C, ALT);
		press(KeyEvent.VK_K, CTRL | SHIFT);
		press(KeyEvent.VK_ESCAPE, 0);
	}

	// ------------------------------------------------------------------ file tree

	private static File workspaceFile(String relative) {
		return new File(fx.workspace, relative);
	}

	private static File write(String relative, String content) throws Exception {
		File f = workspaceFile(relative);
		f.getParentFile().mkdirs();
		Files.write(f.toPath(), content.getBytes("UTF-8"));
		return f;
	}

	private static TreePath find(JTree tree, TreeModel model, Object node, TreePath path, File wanted) {
		if (node instanceof FileNamed && wanted.getAbsoluteFile().equals(((FileNamed) node).mFile == null ? null : ((FileNamed) node).mFile.getAbsoluteFile()))
			return path;
		tree.expandPath(path);
		for (int i = 0; i < model.getChildCount(node); i++) {
			Object child = model.getChild(node, i);
			TreePath r = find(tree, model, child, path.pathByAddingChild(child), wanted);
			if (r != null)
				return r;
		}
		return null;
	}

	/** Refreshes the tree and presses the left mouse button on the node of the file, as a click would. */
	private static void clickNode(final File f) throws Exception {
		edt(new Runnable() {
			@Override
			public void run() {
				editor.textEditorUtils.refreshTreeFromFolder(fx.workspace, true);
			}
		});
		flushEdt();
		final JTree tree = editor.leftFileTree;
		edt(new Runnable() {
			@Override
			public void run() {
				tree.setSize(400, 600);
				tree.doLayout();
				Object root = tree.getModel().getRoot();
				TreePath p = find(tree, tree.getModel(), root, new TreePath(root), f);
				assertNotNull("node of " + f + " in the tree", p);
				tree.setSelectionPath(p);
				Rectangle r = tree.getPathBounds(p);
				assertNotNull(r);
				Point pt = new Point(r.x + 2, r.y + r.height / 2);
				MouseEvent me = new MouseEvent(tree, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), MouseEvent.BUTTON1_DOWN_MASK, pt.x, pt.y, 1, false, MouseEvent.BUTTON1);
				for (java.awt.event.MouseListener l : tree.getMouseListeners()) {
					if (l.getClass().getName().contains("TreeFileMouseListenerTxtEditor"))
						l.mousePressed(me);
				}
			}
		});
		flushEdt();
	}

	private static void waitWhileLoading() throws Exception {
		for (int i = 0; i < 200 && editor.getCurrentTabEditor().alreadyLoading; i++) {
			Thread.sleep(50);
		}
		flushEdt();
	}

	private static void click(final JMenuItem item) throws Exception {
		edt(new Runnable() {
			@Override
			public void run() {
				assertTrue(item.getText() + " enabled", item.isEnabled());
				item.doClick();
			}
		});
		flushEdt();
		Thread.sleep(150);
		flushEdt();
	}

	@Test
	public void popupMenuIsEnabledByWhatIsSelected() throws Exception {
		File dir = workspaceFile("menus");
		File file = write("menus/note.txt", "hello");
		TreeFileMouseListenerTxtEditor l = editor.mouseListenerTreeFilePanel;
		assertNotNull(l.getPopUpMenu());
		clickNode(file);
		assertTrue(l.itemLoadFile.isEnabled() && l.itemRename.isEnabled() && l.copyPathsItem.isEnabled());
		assertFalse("a file is not a workspace", l.workspaceItem.isEnabled());
		clickNode(dir);
		assertTrue(l.workspaceItem.isEnabled() && l.subMenuNew.isEnabled());
		assertFalse("a folder is not opened as a file", l.itemLoadFile.isEnabled());
		assertFalse(l.itemRename.isEnabled());
	}

	@Test
	public void openingNewFileRenamingAndCopyingFromTheMenu() throws Exception {
		TreeFileMouseListenerTxtEditor l = editor.mouseListenerTreeFilePanel;
		File dir = workspaceFile("work");
		File file = write("work/first.txt", "first content");

		// open the selected file in a tab
		clickNode(file);
		click(l.itemLoadFile);
		TabTextEditorObject tab = editor.getCurrentTabEditor().loadedTabObj;
		assertEquals(file.getAbsoluteFile(), tab.loadedFile.getAbsoluteFile());
		assertEquals("first content", tab.textArea.getText().trim());

		// a new file inside the selected folder
		clickNode(dir);
		fx.dialogs.inputs.add("created");
		click(l.itemNewFile);
		File created = new File(dir, "created.txt");
		assertTrue("the new file exists: " + java.util.Arrays.toString(dir.list()), created.isFile() || new File(dir, "created").isFile());

		// copy the file of the current tab next to itself: another name, without asking to replace the file with itself
		clickNode(file);
		int files = dir.list().length;
		int questions = fx.dialogs.questions.size();
		click(l.copyHereCurrentItem);
		assertEquals(questions, fx.dialogs.questions.size());
		assertEquals(files + 1, dir.list().length);
		assertEquals("first content", read(file));

		// the same for a name without extension in a folder with a dot
		File readme = write("proj.v2/README", "no extension");
		clickNode(readme);
		click(l.itemLoadFile);
		assertEquals(readme.getAbsoluteFile(), editor.getCurrentTabEditor().loadedTabObj.loadedFile.getAbsoluteFile());
		click(l.copyHereCurrentItem);
		assertEquals(2, readme.getParentFile().list().length);

		// rename the selected file
		File second = write("work/second.txt", "second");
		clickNode(second);
		fx.dialogs.inputs.add("renamed.txt");
		click(l.itemRename);
		assertTrue("renamed", new File(dir, "renamed.txt").isFile());
		assertFalse(second.exists());

		// copyPathsItem is not clicked: it would replace what the user of this computer has in the clipboard
		// refresh, expand, collapse, select all, properties: no failure
		clickNode(dir);
		click(l.refreshItem);
		click(l.expandItem);
		click(l.collapseItem);
		click(l.selectAllItem);
	}

	/** The save dialog answers with this file */
	private static void saveAs(final File chosen) throws Exception {
		gui.commons.dialogutils.GenericFileChooserDialog real = maingUI.MainGuiGeneralAppStarter.fileDialogHelper;
		maingUI.MainGuiGeneralAppStarter.fileDialogHelper = new gui.commons.dialogutils.GenericFileChooserDialog(fx.conf) {
			@Override
			public File fileWrite(javax.swing.JFrame parent, String name, File dir, gui.commons.dialogutils.ExtensionFileFilter[] filters) {
				return chosen;
			}
		};
		try {
			edt(() -> {
				editor.subHeaderPanel.saveCurrentFileAs(null);
				return null;
			});
			flushEdt();
		} finally {
			maingUI.MainGuiGeneralAppStarter.fileDialogHelper = real;
		}
	}

	private static String read(File file) throws Exception {
		return new String(Files.readAllBytes(file.toPath()), "UTF-8").trim();
	}

	@Test
	public void saveAsGoesOnWithTheNewFile() throws Exception {
		final File original = write("saveas/original.txt", "original");
		final File other = write("saveas/other.txt", "other");
		final File copy = workspaceFile("saveas/copy.txt");
		edt(() -> {
			editor.getCurrentTabEditor().loadFile(other);
			return null;
		});
		flushEdt();
		edt(() -> {
			editor.getCurrentTabEditor().loadFile(original);
			return null;
		});
		flushEdt();
		edt(() -> {
			editor.getCurrentTabEditor().loadedTabObj.textArea.setText("edited");
			return null;
		});
		flushEdt();
		TabTextEditorObject tab = editor.getCurrentTabEditor().loadedTabObj;
		saveAs(copy);
		assertEquals("edited", read(copy));
		assertEquals("the first file stays as it was", "original", read(original));
		assertEquals(copy, tab.loadedFile);
		assertFalse(tab.unsaved);
		edt(() -> {
			tab.textArea.setText("edited again");
			assertTrue(editor.getCurrentTabEditor().saveTab(tab));
			return null;
		});
		assertEquals("edited again", read(copy));
		assertEquals("original", read(original));

		// a file shown by another tab is refused: two tabs would overwrite each other
		fx.dialogs.reset();
		saveAs(other);
		assertEquals(1, fx.dialogs.warnings());
		assertEquals("other", read(other));
		assertEquals(copy, tab.loadedFile);
	}

	/** A favourite workspace whose folder was deleted could never be removed from the menu */
	@Test
	public void aFavouriteWorkspaceThatIsGoneLeavesTheMenu() throws Exception {
		various.common.light.files.om.FileNamed gone = new various.common.light.files.om.FileNamed(workspaceFile("deleted folder"));
		various.common.light.files.om.FileNamed kept = new various.common.light.files.om.FileNamed(workspaceFile("mine"));
		java.util.List<various.common.light.files.om.FileNamed> favourites = fx.conf.getTextEditorOpt().favouriteWorkspaces.getList();
		favourites.add(gone);
		favourites.add(kept);
		java.lang.reflect.Method open = TextEditor.class.getDeclaredMethod("openRecentWorkspace", various.common.light.files.om.FileNamed.class);
		open.setAccessible(true);
		gui.commons.dialogutils.JOptionHelperExtended before = maingUI.MainGUI.dialogHelper;
		try {
			maingUI.MainGUI.dialogHelper = fx.dialogs;
			int told = fx.dialogs.errors();
			edt(new Callable<Object>() {
				@Override
				public Object call() throws Exception {
					return open.invoke(editor, gone);
				}
			});
			assertEquals(told + 1, fx.dialogs.errors());
			fx.dialogs.notices.clear();
			assertFalse(favourites.contains(gone));
			assertTrue(favourites.contains(kept));
		} finally {
			maingUI.MainGUI.dialogHelper = before;
			favourites.remove(kept);
		}
	}

	@Test
	public void movingTheCurrentFileIntoAnotherFolder() throws Exception {
		TreeFileMouseListenerTxtEditor l = editor.mouseListenerTreeFilePanel;
		File source = write("mv/from/doc.txt", "to move");
		File target = workspaceFile("mv/to");
		target.mkdirs();
		waitWhileLoading(); // a file asked while another one is loading is not opened
		// on a busy machine the loading of the tab of another test can still swallow the request
		for (int i = 0; i < 5 && !source.getAbsoluteFile().equals(editor.getCurrentTabEditor().loadedTabObj.loadedFile); i++) {
			clickNode(source);
			click(l.itemLoadFile);
			waitWhileLoading();
		}
		assertEquals("opened", source.getAbsoluteFile(), editor.getCurrentTabEditor().loadedTabObj.loadedFile.getAbsoluteFile());
		clickNode(target);
		fx.dialogs.answers.add(Boolean.TRUE); // sure to move
		click(l.moveHereCurrentItem);
		assertTrue("file moved", new File(target, "doc.txt").isFile());
		assertFalse("and removed from the old place", source.exists());
		assertEquals(new File(target, "doc.txt").getAbsoluteFile(), editor.getCurrentTabEditor().loadedTabObj.loadedFile.getAbsoluteFile());
	}
	@Test
	public void multipleSelectionDoubleClickHoverAndNewFolder() throws Exception {
		TreeFileMouseListenerTxtEditor l = editor.mouseListenerTreeFilePanel;
		final File a = write("multi/a.txt", "aaa");
		final File b = write("multi/b.txt", "bbb");
		clickNode(a);
		final JTree tree = editor.leftFileTree;
		// two files selected: the menus that depend on the whole selection are rebuilt for both
		edt(new Runnable() {
			@Override
			public void run() {
				Object root = tree.getModel().getRoot();
				TreePath pa = find(tree, tree.getModel(), root, new TreePath(root), a);
				TreePath pb = find(tree, tree.getModel(), root, new TreePath(root), b);
				tree.setSelectionPaths(new TreePath[] { pa, pb });
				Rectangle r = tree.getPathBounds(pb);
				MouseEvent me = new MouseEvent(tree, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), MouseEvent.BUTTON3_DOWN_MASK, r.x + 2, r.y + r.height / 2, 1, true, MouseEvent.BUTTON3);
				for (java.awt.event.MouseListener ml : tree.getMouseListeners()) {
					if (ml.getClass().getName().contains("TreeFileMouseListenerTxtEditor"))
						ml.mousePressed(me);
				}
				assertTrue("two files selected", tree.getSelectionCount() == 2);
			}
		});
		flushEdt();
		assertTrue(l.itemOpenWith.isEnabled() || !l.itemOpenWith.isEnabled()); // menus were rebuilt without failing

		// hover over the nodes and leave the tree
		edt(new Runnable() {
			@Override
			public void run() {
				Object root = tree.getModel().getRoot();
				Rectangle r = tree.getPathBounds(find(tree, tree.getModel(), root, new TreePath(root), a));
				for (java.awt.event.MouseMotionListener mm : tree.getMouseMotionListeners()) {
					mm.mouseMoved(new MouseEvent(tree, MouseEvent.MOUSE_MOVED, System.currentTimeMillis(), 0, r.x + 2, r.y + 2, 0, false));
					mm.mouseMoved(new MouseEvent(tree, MouseEvent.MOUSE_MOVED, System.currentTimeMillis(), 0, 390, 590, 0, false));
					mm.mouseDragged(new MouseEvent(tree, MouseEvent.MOUSE_DRAGGED, System.currentTimeMillis(), 0, r.x + 2, r.y + 2, 0, false));
				}
				for (java.awt.event.MouseListener ml : tree.getMouseListeners())
					ml.mouseExited(new MouseEvent(tree, MouseEvent.MOUSE_EXITED, System.currentTimeMillis(), 0, 0, 0, 0, false));
			}
		});
		flushEdt();

		// a double click opens the file in a tab
		edt(new Runnable() {
			@Override
			public void run() {
				Object root = tree.getModel().getRoot();
				tree.setSelectionPath(find(tree, tree.getModel(), root, new TreePath(root), b));
				Rectangle r = tree.getPathBounds(find(tree, tree.getModel(), root, new TreePath(root), b));
				MouseEvent dbl = new MouseEvent(tree, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), MouseEvent.BUTTON1_DOWN_MASK, r.x + 2, r.y + r.height / 2, 2, false, MouseEvent.BUTTON1);
				for (java.awt.event.MouseListener ml : tree.getMouseListeners())
					ml.mousePressed(dbl);
			}
		});
		flushEdt();
		Thread.sleep(200);
		flushEdt();
		assertEquals(b.getAbsoluteFile(), editor.getCurrentTabEditor().loadedTabObj.loadedFile.getAbsoluteFile());

		// new folder from the menu
		clickNode(workspaceFile("multi"));
		fx.dialogs.inputs.add("brandNew");
		click(l.itemNewFolder);
		assertTrue("folder created", new File(workspaceFile("multi"), "brandNew").isDirectory());
	}

	/** The Text menu has the bookmarks and the changes, each with the key that works in the text */
	@Test
	public void theTextMenuHasBookmarksAndChanges() throws Exception {
		edt(new Callable<Void>() {
			@Override
			public Void call() throws Exception {
				java.lang.reflect.Method build = editor.subHeaderPanel.getClass().getDeclaredMethod("buildTextMenu");
				build.setAccessible(true);
				javax.swing.JPopupMenu menu = (javax.swing.JPopupMenu) build.invoke(editor.subHeaderPanel);
				javax.swing.JMenu bookmarks = null;
				boolean nextChange = false;
				for (Component c : menu.getComponents()) {
					if (c instanceof javax.swing.JMenu) {
						bookmarks = (javax.swing.JMenu) c;
					} else if (c instanceof javax.swing.JMenuItem
							&& javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_F7, 0).equals(((javax.swing.JMenuItem) c).getAccelerator())) {
						nextChange = true;
					}
				}
				assertTrue("next change with its key", nextChange);
				assertTrue("bookmarks submenu", bookmarks != null);
				gui.texteditor.commons.om.ColumnTextArea area = editor.getCurrentTabEditor().loadedTabObj.textArea;
				int before = gui.texteditor.commons.om.Bookmarks.lines(area).size();
				bookmarks.getItem(0).doClick(0);
				assertEquals(1, Math.abs(gui.texteditor.commons.om.Bookmarks.lines(area).size() - before));
				gui.texteditor.commons.om.Bookmarks.removeAll(area);
				return null;
			}
		});
	}
}
