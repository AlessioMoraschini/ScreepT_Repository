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
import static screept.gui.GuiTestSupport.edt;
import static screept.gui.GuiTestSupport.flushEdt;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Vector;
import java.util.concurrent.Callable;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import initializer.configs.impl.om.TextEditorOption;
import plugin.api.AbstractPluginApplicationApi;
import screept.gui.GuiTestSupport;
import various.common.light.files.om.FileNamed;
import various.common.light.i18n.I18n;

/** The workspace and an open file are on a disk that is mounted after the start of ScreepT, as Google Drive does ("subst" makes the disk) */
public class TextEditorLateDiskTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private GuiTestSupport.Fixture fx;
	private String letter;

	@Before
	public void open() throws Exception {
		Assume.assumeFalse("needs a display server (windows are never shown)", GraphicsEnvironment.isHeadless());
		Assume.assumeTrue("disks with a letter", File.separatorChar == '\\');
		Assume.assumeTrue(AbstractPluginApplicationApi.getAvailableProviders().isEmpty());
		for (char c = 'Z'; c > 'H' && letter == null; c--) {
			letter = new File(c + ":\\").exists() ? null : c + ":";
		}
		fx = GuiTestSupport.open(tmp.newFolder("editor"));
	}

	@After
	public void close() throws Exception {
		if (fx != null) {
			subst("/d");
			fx.close();
		}
	}

	private int subst(String argument) throws Exception {
		return new ProcessBuilder("subst", letter, argument).redirectErrorStream(true).redirectOutput(tmp.newFile()).start().waitFor();
	}

	@Test
	public void theWorkspaceAndTheFilesOpenWhenTheDiskArrives() throws Exception {
		File disk = tmp.newFolder("disk");
		assertTrue(new File(disk, "My Drive/Work").mkdirs());
		Files.write(new File(disk, "My Drive/Work/a.txt").toPath(), "text".getBytes("UTF-8"));
		final String workspace = letter + "\\My Drive\\Work";
		final String file = workspace + "\\a.txt";

		TextEditorOption options = fx.conf.getTextEditorOpt();
		options.defaultWorkspacePath = workspace;
		options.workspaceViewSelected = true;
		options.getOpenedFileList().clear();
		options.getOpenedFileList().add(file);
		options.lastSelectedWorkspaces.setList(new Vector<FileNamed>(Arrays.asList(new FileNamed(workspace))));
		final TextEditor editor = edt(new Callable<TextEditor>() {
			@Override
			public TextEditor call() throws Exception {
				return new TextEditor(fx.app, fx.conf);
			}
		});
		flushEdt();
		assertEquals("kept for the next start", Arrays.asList(file), editor.awayFiles());
		assertEquals(workspace, options.defaultWorkspacePath);
		assertEquals(1, options.lastSelectedWorkspaces.getList().size());
		edt(new Runnable() {
			@Override
			public void run() {
				editor.textEditorUtils.refreshTreeFromWorkspace(new File(workspace)); // no window to choose another one
			}
		});
		assertEquals(I18n.t("tree.waiting_disk"), editor.dynLblCurrentDir.getText());

		assertEquals(0, subst(disk.getAbsolutePath()));
		for (int i = 0; i < 100 && !editor.awayFiles().isEmpty(); i++) {
			Thread.sleep(100);
			flushEdt();
		}
		flushEdt();
		assertTrue("the file came back", editor.awayFiles().isEmpty());
		boolean open = false;
		for (gui.texteditor.commons.om.TabTextEditorObject tab : editor.getCurrentTabEditor().loadedList.getList()) {
			open |= tab.loadedFile != null && tab.loadedFile.equals(new File(file));
		}
		assertTrue(open);
		assertEquals(new File(workspace), ((FileNamed) editor.leftFileTree.getModel().getRoot()).getFile());
	}
}
