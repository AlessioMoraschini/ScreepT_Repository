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
import static org.junit.Assert.assertTrue;
import static screept.gui.GuiTestSupport.edt;
import static screept.gui.GuiTestSupport.flushEdt;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.Callable;

import javax.swing.JList;

import org.fife.ui.rtextarea.SearchContext;
import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.texteditor.commons.findresults.FindResultsModel;
import gui.texteditor.commons.om.TabTextEditorObject;
import gui.texteditor.commons.tabbededitor.CustomTabbedEditor;
import gui.texteditor.commons.utils.panels.MapTextAreaPanel;
import plugin.api.AbstractPluginApplicationApi;
import screept.gui.GuiTestSupport;
import screept.gui.GuiTestSupport.Fixture;

/** "Search and Replace in Current File" with "Show results in panel", on the real editor (frame never shown) */
public class SearchResultsGuiTest {

	@ClassRule
	public static TemporaryFolder tmp = new TemporaryFolder();

	private static Fixture fx;
	private static TextEditor editor;
	private static String oldTempDir;

	@BeforeClass
	public static void build() throws Exception {
		Assume.assumeFalse("needs a display server (windows are never shown)", GraphicsEnvironment.isHeadless());
		Assume.assumeTrue(AbstractPluginApplicationApi.getAvailableProviders().isEmpty());
		oldTempDir = resources.GeneralConfig.TEMP_DIRECTORY;
		resources.GeneralConfig.TEMP_DIRECTORY = tmp.newFolder("apptemp").getAbsolutePath() + File.separator;
		fx = GuiTestSupport.open(tmp.newFolder("editor"));
		editor = edt(new Callable<TextEditor>() {
			@Override
			public TextEditor call() throws Exception {
				return new TextEditor(fx.app, fx.conf);
			}
		});
		flushEdt();
	}

	@AfterClass
	public static void close() throws Exception {
		if (oldTempDir != null)
			resources.GeneralConfig.TEMP_DIRECTORY = oldTempDir;
		if (fx != null)
			fx.close();
	}

	private static void settle() throws Exception {
		for (int i = 0; i < 4; i++) {
			flushEdt();
			Thread.sleep(100);
		}
	}

	private static JList<?> list(Container in) {
		for (Component c : in.getComponents()) {
			if (c instanceof JList) {
				return (JList<?>) c;
			}
			if (c instanceof Container) {
				JList<?> found = list((Container) c);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	@Test
	public void resultsInThePanelForEveryTabAndJumpToAMatch() throws Exception {
		final File first = tmp.newFile("first.txt");
		Files.write(first.toPath(), "a needle here\r\nnothing\r\nneedle again\r\n".getBytes(StandardCharsets.UTF_8));
		final File second = tmp.newFile("second.txt");
		Files.write(second.toPath(), "x\r\ny needle\r\n".getBytes(StandardCharsets.UTF_8));
		final File lazy = tmp.newFile("lazy.txt");
		Files.write(lazy.toPath(), "one\r\ntwo\r\nlazy needle\r\n".getBytes(StandardCharsets.UTF_8));
		edt(new Runnable() {
			@Override
			public void run() {
				CustomTabbedEditor tabs = editor.getCurrentTabEditor();
				tabs.loadFile(first);
				tabs.loadFile(second);
				tabs.addLazyTab(lazy, null);
			}
		});
		settle();

		final SearchContext context = new SearchContext("needle");
		context.setMarkAll(true);
		edt(new Runnable() {
			@Override
			public void run() {
				editor.textEditorUtils.showSearchResults(context, true);
			}
		});
		settle();

		edt(new Runnable() {
			@Override
			public void run() {
				FindResultsModel model = editor.searchResults.panel().model();
				assertTrue(editor.searchResults.isShowing());
				assertEquals(3, model.groups().size());
				assertEquals(4, model.groups().get(0).count() + model.groups().get(1).count() + model.groups().get(2).count());
				assertTrue("the lazy tab is read, not loaded", tabOf(lazy).isLazyPending());
				assertTrue("the map opens", editor.textEditorUtils.isMiniTextAreaActive());
				assertEquals(1, MapTextAreaPanel.singletonInstance.getTxtAreaMiniMap().getMarkAllHighlightRanges().size());
				// the match of the lazy tab, first of the tabs with matches
				JList<?> list = list(editor.searchResults.panel());
				assertTrue(model.groups().get(0).title.startsWith("lazy.txt"));
				list.setSelectedIndex(1);
				list.getActionMap().get("find-open").actionPerformed(null);
			}
		});
		settle();

		edt(new Runnable() {
			@Override
			public void run() {
				TabTextEditorObject current = editor.getCurrentTabEditor().loadedTabObj;
				assertEquals(lazy, current.loadedFile);
				assertEquals("needle", current.textArea.getSelectedText());
				assertEquals(13, current.textArea.getSelectionStart());

				editor.textEditorUtils.showSearchMarks(null);
				assertEquals(0, MapTextAreaPanel.singletonInstance.getTxtAreaMiniMap().getMarkAllHighlightRanges().size());

				editor.searchResults.close();
				assertTrue(!editor.searchResults.isShowing());
				assertEquals("closed results are forgotten", 0, editor.searchResults.panel().model().getSize());

				editor.textEditorUtils.showSearchResults(context, false);
			}
		});
		settle();

		edt(new Runnable() {
			@Override
			public void run() {
				assertEquals(1, editor.searchResults.panel().model().groups().size());
				editor.textEditorUtils.setBottomDividerActive(true, false);
				assertTrue("the console takes its place back", !editor.searchResults.isShowing());
			}
		});
	}

	private static TabTextEditorObject tabOf(File file) {
		for (TabTextEditorObject tab : editor.getCurrentTabEditor().loadedList.getList()) {
			if (file.equals(tab.loadedFile)) {
				return tab;
			}
		}
		return null;
	}
}
