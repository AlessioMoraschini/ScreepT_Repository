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
		System.setProperty("screept.searchhistory.dir", tmp.newFolder("history").getAbsolutePath());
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
				assertEquals("the history stays", 1, editor.searchResults.tabs().getTabCount());
				assertTrue("the map the search opened goes with the panel", !editor.textEditorUtils.isMiniTextAreaActive());

				editor.textEditorUtils.showSearchResults(context, false);
			}
		});
		settle();

		edt(new Runnable() {
			@Override
			public void run() {
				assertEquals(1, editor.searchResults.panel().model().groups().size());
				assertEquals(2, editor.searchResults.tabs().getTabCount());
			}
		});
		for (int i = 0; i < 100 && !editor.searchResults.tabs().isUnloaded(0); i++) {
			settle();
		}

		edt(new Runnable() {
			@Override
			public void run() {
				assertTrue("the older search waits on disk", editor.searchResults.tabs().isUnloaded(0));
				editor.searchResults.tabs().setSelectedIndex(0);
				FindResultsModel model = editor.searchResults.panel().model();
				assertEquals("read back", 3, model.groups().size());
				JList<?> list = list(editor.searchResults.panel());
				list.setSelectedIndex(1);
				list.getActionMap().get("find-open").actionPerformed(null);
			}
		});
		settle();

		edt(new Runnable() {
			@Override
			public void run() {
				TabTextEditorObject current = editor.getCurrentTabEditor().loadedTabObj;
				assertEquals("a click in an old search goes to its match", lazy, current.loadedFile);
				assertEquals("needle", current.textArea.getSelectedText());

				// another document comes to front: its search does not take the tab of the first
				editor.getCurrentTabEditor().loadFile(first);
			}
		});
		settle();

		edt(new Runnable() {
			@Override
			public void run() {
				assertEquals(first, editor.getCurrentTabEditor().loadedTabObj.loadedFile);
				editor.textEditorUtils.showSearchResults(context, false);
				assertEquals(3, editor.searchResults.tabs().getTabCount());
				editor.textEditorUtils.showSearchResults(context, false);
				assertEquals("same document, same tab", 3, editor.searchResults.tabs().getTabCount());

				editor.textEditorUtils.setBottomDividerActive(true, false);
				assertTrue("the console takes its place back", !editor.searchResults.isShowing());
				assertTrue("and the map of the search closes", !editor.textEditorUtils.isMiniTextAreaActive());
			}
		});
		settle();

		edt(new Runnable() {
			@Override
			public void run() {
				assertTrue("the right pane is gone", !editor.splitPaneTreetabsAndRightToggle.getRightComponent().isVisible());
				assertTrue("the map button is up", !editor.subHeaderPanel.toggleBtnMap.isSelected());
				editor.textEditorUtils.showSearchResults(context, false);
			}
		});
		settle();

		// the user closes the map the search opened and opens it again: now it is theirs
		toggleMap();
		toggleMap();
		edt(new Runnable() {
			@Override
			public void run() {
				assertTrue(editor.textEditorUtils.isMiniTextAreaActive());
				editor.searchResults.close();
				assertTrue("a map opened by the user stays", editor.textEditorUtils.isMiniTextAreaActive());
				editor.textEditorUtils.showSearchResults(context, false);
			}
		});
		settle();

		edt(new Runnable() {
			@Override
			public void run() {
				editor.searchResults.close();
				assertTrue("open before the search: it stays", editor.textEditorUtils.isMiniTextAreaActive());
			}
		});

		// closed by the user: the next search opens it, and takes it away again
		toggleMap();
		edt(new Runnable() {
			@Override
			public void run() {
				editor.textEditorUtils.showSearchResults(context, false);
			}
		});
		settle();
		edt(new Runnable() {
			@Override
			public void run() {
				assertTrue(editor.textEditorUtils.isMiniTextAreaActive());
				editor.searchResults.close();
				assertTrue(!editor.textEditorUtils.isMiniTextAreaActive());
			}
		});

		// the search window of Ctrl+F: however it goes away, the map it had opened goes with it
		for (final boolean cross : new boolean[] { false, true }) {
			openSearchWindow();
			edt(new Runnable() {
				@Override
				public void run() {
					editor.textEditorUtils.showSearchMarks(context);
				}
			});
			settle();
			edt(new Runnable() {
				@Override
				public void run() {
					assertTrue("the search opens the map", editor.textEditorUtils.isMiniTextAreaActive());
					java.awt.Window window = (java.awt.Window) editor.subHeaderPanel.replaceDialog;
					if (cross) {
						window.dispatchEvent(new java.awt.event.WindowEvent(window, java.awt.event.WindowEvent.WINDOW_CLOSING));
					} else {
						window.setVisible(false);
					}
					assertTrue("and closes it with its window", !editor.textEditorUtils.isMiniTextAreaActive());
				}
			});
			settle();
		}

		toggleMap();
		openSearchWindow();
		edt(new Runnable() {
			@Override
			public void run() {
				editor.textEditorUtils.showSearchMarks(context);
				editor.subHeaderPanel.replaceDialog.setVisible(false);
				assertTrue("opened by the user: it stays", editor.textEditorUtils.isMiniTextAreaActive());
			}
		});
	}

	private static void openSearchWindow() throws Exception {
		edt(new Runnable() {
			@Override
			public void run() {
				editor.subHeaderPanel.btnFindText.doClick();
			}
		});
		settle();
		settle();
	}

	private static void toggleMap() throws Exception {
		edt(new Runnable() {
			@Override
			public void run() {
				editor.subHeaderPanel.toggleBtnMap.doClick();
			}
		});
		settle();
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
