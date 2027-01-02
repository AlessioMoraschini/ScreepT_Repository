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
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.file.Files;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.texteditor.commons.om.TabTextEditorObject;
import plugin.api.AbstractPluginApplicationApi;
import screept.gui.GuiTestSupport;

/** The files of the last session: one that cannot be opened stops neither the others nor the start */
public class TextEditorRestoreTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private GuiTestSupport.Fixture fx;

	@Before
	public void open() throws Exception {
		Assume.assumeFalse("needs a display server (windows are never shown)", GraphicsEnvironment.isHeadless());
		Assume.assumeTrue(AbstractPluginApplicationApi.getAvailableProviders().isEmpty());
		fx = GuiTestSupport.open(tmp.newFolder("editor"));
	}

	@After
	public void close() throws Exception {
		if (fx != null) {
			fx.close();
		}
	}

	@Test
	public void aFileThatFailsDoesNotStopTheOthers() throws Exception {
		File good = tmp.newFile("draft.txt");
		Files.write(good.toPath(), "my draft".getBytes("UTF-8"));
		fx.conf.getTextEditorOpt().getOpenedFileList().clear();
		fx.conf.getTextEditorOpt().getOpenedTempFileList().clear();
		fx.conf.getTextEditorOpt().getOpenedTempFileList().add(null); // whatever goes wrong with a file
		fx.conf.getTextEditorOpt().getOpenedTempFileList().add(good.getAbsolutePath());

		TextEditor editor = fx.textEditor();

		boolean open = false;
		for (TabTextEditorObject tab : editor.getCurrentTabEditor().loadedList.getList()) {
			open |= tab.textArea.getText().trim().equals("my draft");
		}
		assertTrue(open);
	}

	/** In use by another program: the tab opened without text, and the exit wrote it over the draft */
	@Test
	public void aDraftThatCannotBeReadIsNotOpenedEmpty() throws Exception {
		Assume.assumeTrue("only Windows refuses to read it", System.getProperty("os.name").startsWith("Windows"));
		File draft = tmp.newFile("draft.txt");
		Files.write(draft.toPath(), "my draft".getBytes("UTF-8"));
		fx.conf.getTextEditorOpt().getOpenedFileList().clear();
		fx.conf.getTextEditorOpt().getOpenedTempFileList().clear();
		fx.conf.getTextEditorOpt().getOpenedTempFileList().add(draft.getAbsolutePath());
		TextEditor editor;
		try (java.io.RandomAccessFile other = new java.io.RandomAccessFile(draft, "rw"); java.nio.channels.FileLock lock = other.getChannel().lock()) {
			editor = fx.textEditor();
		}
		for (TabTextEditorObject tab : editor.getCurrentTabEditor().loadedList.getList()) {
			assertEquals(null, tab.tempFile);
		}
		assertEquals("my draft", new String(Files.readAllBytes(draft.toPath()), "UTF-8"));
	}

	/** One wrong word in the settings, and no editor at all */
	@Test
	public void theEditorStartsWithAWrongLanguageInTheSettings() throws Exception {
		fx.conf.getTextEditorOpt().preferredSyntaxIfNotSync = "NOT_A_TYPE";
		fx.conf.getTextEditorOpt().defaultAutoSyntaxSync = false;
		TextEditor editor = fx.textEditor();
		assertEquals(gui.texteditor.commons.om.SupportedFileTextEditor.TXT, editor.subHeaderPanel.getCurrentFileType());
	}

	/** An empty line is the folder in use: a question (is a folder to be opened as text?) stopped the start */
	@Test
	public void aFolderInTheListsIsNotOpened() throws Exception {
		File good = tmp.newFile("good.txt");
		java.util.List<String> files = fx.conf.getTextEditorOpt().getOpenedFileList();
		files.clear();
		files.addAll(java.util.Arrays.asList(tmp.newFolder("old.txt").getAbsolutePath(), good.getAbsolutePath()));
		fx.conf.getTextEditorOpt().getOpenedTempFileList().clear();
		fx.conf.getTextEditorOpt().getOpenedTempFileList().add(tmp.newFolder("draft.txt").getAbsolutePath());

		TextEditor editor = fx.textEditor();

		assertEquals(1, editor.getCurrentTabEditor().loadedList.getSize());
		assertEquals(good.getAbsolutePath(), editor.getCurrentTabEditor().loadedList.getList().get(0).loadedFile.getAbsolutePath());
	}

	/** Open as text and in a viewer when it was closed: two equal text tabs, and the save of one would undo the other */
	@Test
	public void aFileOpenInTwoTabsComesBackOnce() throws Exception {
		String twice = tmp.newFile("twice.txt").getAbsolutePath();
		String other = tmp.newFile("other.txt").getAbsolutePath();
		java.util.List<String> files = fx.conf.getTextEditorOpt().getOpenedFileList();
		files.clear();
		fx.conf.getTextEditorOpt().getOpenedTempFileList().clear();
		files.addAll(java.util.Arrays.asList(twice, other, twice));

		TextEditor editor = fx.textEditor();

		java.util.List<String> open = new java.util.ArrayList<>();
		for (TabTextEditorObject tab : editor.getCurrentTabEditor().loadedList.getList()) {
			open.add(tab.loadedFile.getAbsolutePath());
		}
		assertEquals(java.util.Arrays.asList(twice, other), open);
	}

	/** The carets were written only for the panel in use, and the second panel came back without its pins, or not at all when the first had no file */
	@Test
	public void theSecondPanelComesBackWithPinsAndCarets() throws Exception {
		File left = tmp.newFile("left.txt");
		File right = tmp.newFile("right.txt");
		File pinned = tmp.newFile("pinned.txt");
		for (File f : new File[] { left, right, pinned }) {
			Files.write(f.toPath(), "0123456789".getBytes("UTF-8"));
		}
		fx.conf.getTextEditorOpt().getOpenedTempFileList().clear();
		fx.conf.getTextEditorOpt().getOpenedFileList().clear();
		fx.conf.getTextEditorOpt().getOpenedFileList().add(left.getAbsolutePath());
		fx.conf.getTextEditorOpt().setSecondPanelFileList(new java.util.ArrayList<>(java.util.Arrays.asList(right.getAbsolutePath(), pinned.getAbsolutePath())));
		fx.conf.getTextEditorOpt().setPinnedFileList(new java.util.ArrayList<>(java.util.Arrays.asList(pinned.getAbsolutePath())));

		TextEditor editor = fx.textEditor();
		assertEquals(2, editor.tabbedEditorsList.size());
		java.util.List<TabTextEditorObject> second = editor.tabbedEditorsList.get(1).loadedList.getList();
		assertEquals(2, second.size());
		assertEquals(pinned.getAbsolutePath(), second.get(0).loadedFile.getAbsolutePath());
		assertTrue(second.get(0).pinned);

		java.util.Map<String, String> carets = GuiTestSupport.edt(() -> {
			editor.tabbedEditorsList.get(0).loadedTabObj.textArea.setCaretPosition(3);
			editor.tabbedEditorsList.get(1).mainTabList.setSelectedIndex(1);
			editor.tabbedEditorsList.get(1).mainTabList.setSelectedIndex(0);
			second.get(0).textArea.setCaretPosition(7);
			return editor.updateOpenedFilesCaretPositionMap(false);
		});
		assertEquals("3", carets.get(left.getAbsolutePath()));
		assertEquals("7", carets.get(pinned.getAbsolutePath()));

		fx.conf.getTextEditorOpt().getOpenedFileList().clear(); // the first panel had only a new document
		TextEditor again = fx.textEditor();
		assertEquals(2, again.tabbedEditorsList.size());
		assertEquals(2, again.tabbedEditorsList.get(1).loadedList.getSize());
	}

	/** They left the list for good: an encrypted file, and the files of the second panel when their disk was not there at the start */
	@Test
	public void filesThatDoNotOpenStayForTheNextStart() throws Exception {
		File good = tmp.newFile("good.txt");
		File encrypted = tmp.newFile("encrypted.txt");
		Files.write(encrypted.toPath(), java.util.Arrays.copyOf(screept.crypter.engine.CryptoEngine.MAGIC, 200));
		File encryptedRight = tmp.newFile("encryptedRight.txt");
		Files.write(encryptedRight.toPath(), Files.readAllBytes(encrypted.toPath()));
		File deleted = new File(tmp.getRoot(), "deleted.txt");
		String away = new File(File.separatorChar == '\\' ? "Q:\\stick\\away.txt" : "/media/nobody/stick/away.txt").getAbsolutePath();
		Assume.assumeTrue(various.common.light.files.DriveFinder.isAway(new File(away)));
		fx.conf.getTextEditorOpt().getOpenedTempFileList().clear();
		java.util.List<String> files = fx.conf.getTextEditorOpt().getOpenedFileList();
		files.clear();
		files.addAll(java.util.Arrays.asList(encrypted.getAbsolutePath(), deleted.getAbsolutePath(), good.getAbsolutePath()));
		fx.conf.getTextEditorOpt().setSecondPanelFileList(new java.util.ArrayList<>(java.util.Arrays.asList(away, encryptedRight.getAbsolutePath())));

		TextEditor editor = fx.textEditor();

		assertEquals("nothing to show in the second panel", 1, editor.tabbedEditorsList.size());
		java.util.List<String> first = new java.util.ArrayList<>(java.util.Arrays.asList(good.getAbsolutePath()));
		java.util.List<String> second = new java.util.ArrayList<>();
		GuiTestSupport.edt(() -> {
			editor.addKeptForLater(first, second);
			return null;
		});
		assertEquals(java.util.Arrays.asList(good.getAbsolutePath(), encrypted.getAbsolutePath()), first);
		assertEquals(java.util.Arrays.asList(away, encryptedRight.getAbsolutePath()), second);

		// opened by the user and then closed: it is not kept any more
		Files.write(encrypted.toPath(), "text".getBytes("UTF-8"));
		first.clear();
		second.clear();
		GuiTestSupport.edt(() -> {
			editor.getCurrentTabEditor().loadFile(encrypted);
			return null;
		});
		GuiTestSupport.edt(() -> { // closed at once, before anyone looks at the tabs
			assertEquals(encrypted, editor.getCurrentTabEditor().loadedTabObj.loadedFile);
			editor.getCurrentTabEditor().removeTab(editor.getCurrentTabEditor().mainTabList.getSelectedIndex());
			editor.addKeptForLater(first, second);
			return null;
		});
		assertTrue(first.isEmpty());
		assertEquals(2, second.size());
	}
}
