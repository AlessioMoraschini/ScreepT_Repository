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

		TextEditor editor = GuiTestSupport.edt(() -> new TextEditor(fx.app, fx.conf));

		boolean open = false;
		for (TabTextEditorObject tab : editor.getCurrentTabEditor().loadedList.getList()) {
			open |= tab.textArea.getText().trim().equals("my draft");
		}
		assertTrue(open);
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

		TextEditor editor = GuiTestSupport.edt(() -> new TextEditor(fx.app, fx.conf));

		java.util.List<String> open = new java.util.ArrayList<>();
		for (TabTextEditorObject tab : editor.getCurrentTabEditor().loadedList.getList()) {
			open.add(tab.loadedFile.getAbsolutePath());
		}
		assertEquals(java.util.Arrays.asList(twice, other), open);
	}
}
