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
package maingUI;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.texteditor.commons.om.TabTextEditorObject;
import plugin.api.AbstractPluginApplicationApi;
import screept.gui.GuiTestSupport;
import screept.gui.panels.TextEditor;

public class CrashRecoveryTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private GuiTestSupport.Fixture fx;
	private File root;

	@Before
	public void open() throws Exception {
		root = new File(tmp.getRoot(), "recovery");
	}

	@After
	public void close() throws Exception {
		if (fx != null) {
			fx.close();
		}
	}

	@Test
	public void aFolderInUseIsNotAnOrphan() throws Exception {
		RecoveryStore mine = new RecoveryStore(root);
		mine.write(Arrays.asList(new RecoveryStore.Entry("a", new File("C:/x/perch\u00e9.txt"), null, "one\ntwo \u6f22"),
				new RecoveryStore.Entry("b", null, null, "draft")));
		assertTrue("this ScreepT is still running", RecoveryStore.orphans(root).isEmpty());

		File crashed = new File(root, "crashed");
		Files.createDirectories(crashed.toPath());
		for (File f : root.listFiles()[0].equals(crashed) ? root.listFiles()[1].listFiles() : root.listFiles()[0].listFiles()) {
			if (!f.getName().equals("lock")) {
				Files.copy(f.toPath(), new File(crashed, f.getName()).toPath());
			}
		}
		assertEquals(Arrays.asList(crashed), RecoveryStore.orphans(root));
		List<RecoveryStore.Entry> back = RecoveryStore.read(crashed);
		assertEquals(2, back.size());
		assertEquals("one\ntwo \u6f22", back.get(0).text);
		assertEquals("perch\u00e9.txt", back.get(0).file.getName());
		assertEquals(null, back.get(1).file);

		mine.write(new ArrayList<>()); // everything was saved
		assertEquals("nothing is left", 1, root.listFiles().length);
	}

	@Test
	public void theTextsNotSavedComeBackAndTheFilesStayAsTheyWere() throws Exception {
		Assume.assumeFalse("needs a display server (windows are never shown)", GraphicsEnvironment.isHeadless());
		Assume.assumeTrue(AbstractPluginApplicationApi.getAvailableProviders().isEmpty());
		fx = GuiTestSupport.open(tmp.newFolder("editor"));
		File file = tmp.newFile("work.txt");
		Files.write(file.toPath(), "on disk".getBytes("UTF-8"));
		fx.conf.getTextEditorOpt().getOpenedFileList().clear();
		fx.conf.getTextEditorOpt().getOpenedTempFileList().clear();
		fx.conf.getTextEditorOpt().getOpenedFileList().add(file.getAbsolutePath());

		TextEditor before = GuiTestSupport.edt(() -> new TextEditor(fx.app, fx.conf));
		CrashRecovery crashed = new CrashRecovery(root);
		GuiTestSupport.edt(() -> {
			TabTextEditorObject saved = before.getCurrentTabEditor().addTab(null);
			saved.unsaved = false;
			TabTextEditorObject draft = before.getCurrentTabEditor().addTab(null);
			draft.textArea.setText("my draft");
			draft.unsaved = true;
			TabTextEditorObject work = tab(before, file);
			before.getCurrentTabEditor().loadLazyContent(before.getCurrentTabEditor().loadedList.getList().indexOf(work));
			work.textArea.setText("changed");
			work.unsaved = true;
			crashed.keep(UnsavedWorkGuard.allTabs(before));
			return null;
		});
		File folder = waitForIndex();
		Files.copy(new File(folder, "index.properties").toPath(), new File(tmp.newFolder("copy"), "index.properties").toPath());
		File orphan = new File(root, "orphan");
		Files.createDirectories(orphan.toPath());
		for (File f : folder.listFiles()) {
			if (!f.getName().equals("lock")) {
				Files.copy(f.toPath(), new File(orphan, f.getName()).toPath());
			}
		}
		crashed.end();
		assertFalse("a normal end leaves nothing", folder.exists());

		TextEditor after = GuiTestSupport.edt(() -> new TextEditor(fx.app, fx.conf));
		CrashRecovery next = new CrashRecovery(root);
		assertEquals(2, (int) GuiTestSupport.edt(() -> next.restore(after)));
		GuiTestSupport.edt(() -> {
			TabTextEditorObject work = tab(after, file);
			assertEquals("changed", work.textArea.getText());
			assertTrue(work.unsaved);
			int drafts = 0;
			for (TabTextEditorObject tab : UnsavedWorkGuard.allTabs(after)) {
				drafts += tab.loadedFile == null && tab.textArea.getText().equals("my draft") && tab.unsaved ? 1 : 0;
			}
			assertEquals(1, drafts);
			return null;
		});
		assertEquals("on disk", new String(Files.readAllBytes(file.toPath()), "UTF-8"));
		next.end();
		assertEquals("nothing comes back twice", 0, root.listFiles().length);
	}

	/** The file came back also in the first panel, in a second tab */
	@Test
	public void aFileOfTheSecondPanelComesBackThere() throws Exception {
		Assume.assumeFalse("needs a display server (windows are never shown)", GraphicsEnvironment.isHeadless());
		Assume.assumeTrue(AbstractPluginApplicationApi.getAvailableProviders().isEmpty());
		fx = GuiTestSupport.open(tmp.newFolder("editor"));
		File left = tmp.newFile("left.txt");
		File right = tmp.newFile("right.txt");
		fx.conf.getTextEditorOpt().getOpenedTempFileList().clear();
		fx.conf.getTextEditorOpt().getOpenedFileList().clear();
		fx.conf.getTextEditorOpt().getOpenedFileList().add(left.getAbsolutePath());
		fx.conf.getTextEditorOpt().setSecondPanelFileList(new ArrayList<>(Arrays.asList(right.getAbsolutePath())));
		File folder = new File(root, "crashed");
		Files.createDirectories(folder.toPath());
		java.util.Properties index = new java.util.Properties();
		index.setProperty("a.file", right.getAbsolutePath());
		index.setProperty("a.stamp", RecoveryStore.stamp(right));
		try (java.io.OutputStream out = Files.newOutputStream(new File(folder, "index.properties").toPath())) {
			index.store(out, null);
		}
		Files.write(new File(folder, "a.txt").toPath(), "not saved".getBytes("UTF-8"));

		TextEditor after = GuiTestSupport.edt(() -> new TextEditor(fx.app, fx.conf));
		CrashRecovery next = new CrashRecovery(root);
		assertEquals(1, (int) GuiTestSupport.edt(() -> next.restore(after)));
		assertEquals(1, after.tabbedEditorsList.get(0).loadedList.getSize());
		TabTextEditorObject tab = after.tabbedEditorsList.get(1).loadedList.getList().get(0);
		assertEquals("not saved", tab.textArea.getText());
		assertTrue(tab.unsaved);
		next.end();
	}

	/** The text kept is older than what another program wrote: saving it over that would lose the work of somebody */
	@Test
	public void aFileWrittenAfterTheCopyIsNotCovered() throws Exception {
		Assume.assumeFalse("needs a display server (windows are never shown)", GraphicsEnvironment.isHeadless());
		Assume.assumeTrue(AbstractPluginApplicationApi.getAvailableProviders().isEmpty());
		fx = GuiTestSupport.open(tmp.newFolder("editor"));
		File file = tmp.newFile("work.txt");
		Files.write(file.toPath(), "on disk".getBytes("UTF-8"));
		fx.conf.getTextEditorOpt().getOpenedFileList().clear();
		fx.conf.getTextEditorOpt().getOpenedTempFileList().clear();
		fx.conf.getTextEditorOpt().getOpenedFileList().add(file.getAbsolutePath());
		String stamp = RecoveryStore.stamp(file);
		File folder = new File(root, "crashed");
		Files.createDirectories(folder.toPath());
		java.util.Properties index = new java.util.Properties();
		index.setProperty("a.file", file.getAbsolutePath());
		index.setProperty("a.stamp", stamp);
		try (java.io.OutputStream out = Files.newOutputStream(new File(folder, "index.properties").toPath())) {
			index.store(out, null);
		}
		Files.write(new File(folder, "a.txt").toPath(), "my old text".getBytes("UTF-8"));
		assertFalse(RecoveryStore.read(folder).get(0).isFileChanged());
		Files.write(file.toPath(), "written later by somebody else".getBytes("UTF-8"));
		assertTrue(RecoveryStore.read(folder).get(0).isFileChanged());

		TextEditor after = GuiTestSupport.edt(() -> new TextEditor(fx.app, fx.conf));
		CrashRecovery next = new CrashRecovery(root);
		assertEquals(1, (int) GuiTestSupport.edt(() -> next.restore(after)));
		assertEquals(Arrays.asList(file), next.changedFiles);
		GuiTestSupport.edt(() -> {
			assertEquals("written later by somebody else", tab(after, file).textArea.getText());
			int mine = 0;
			for (TabTextEditorObject tab : UnsavedWorkGuard.allTabs(after)) {
				mine += tab.loadedFile == null && tab.textArea.getText().equals("my old text") && tab.unsaved ? 1 : 0;
			}
			assertEquals(1, mine);
			return null;
		});
		next.end();
	}

	private File waitForIndex() throws Exception {
		long end = System.currentTimeMillis() + 10000;
		while (System.currentTimeMillis() < end) {
			File[] folders = root.listFiles();
			if (folders != null && folders.length == 1 && new File(folders[0], "index.properties").isFile()) {
				return folders[0];
			}
			Thread.sleep(20);
		}
		throw new AssertionError("no copy written");
	}

	private static TabTextEditorObject tab(TextEditor editor, File file) {
		for (TabTextEditorObject tab : UnsavedWorkGuard.allTabs(editor)) {
			if (file.equals(tab.loadedFile)) {
				return tab;
			}
		}
		throw new AssertionError("not open: " + file);
	}
}
