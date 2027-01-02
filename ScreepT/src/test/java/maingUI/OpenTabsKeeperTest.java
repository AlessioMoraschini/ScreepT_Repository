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
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.ini4j.Wini;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.texteditor.commons.tabbededitor.CustomTabbedEditor;
import initializer.configs.impl.INItializer;
import plugin.api.AbstractPluginApplicationApi;
import resources.GeneralConfig;
import screept.gui.GuiTestSupport;
import screept.gui.panels.TextEditor;

public class OpenTabsKeeperTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private GuiTestSupport.Fixture fx;
	private final OpenTabsKeeper keeper = new OpenTabsKeeper();

	@Before
	public void open() throws Exception {
		Assume.assumeFalse("needs a display server (windows are never shown)", GraphicsEnvironment.isHeadless());
		Assume.assumeTrue(AbstractPluginApplicationApi.getAvailableProviders().isEmpty());
		fx = GuiTestSupport.open(tmp.newFolder("editor"));
	}

	@After
	public void close() throws Exception {
		keeper.end();
		if (fx != null) {
			fx.close();
		}
	}

	/** What a ScreepT started now would read: nothing of the exit was done */
	private List<String> afterACrash() throws Exception {
		INItializer next = new INItializer();
		next.setIniFile(new Wini(fx.iniFile));
		next.setIniReadFile(new Wini(fx.iniFile));
		next.readConfigIniFile();
		return new ArrayList<>(next.getTextEditorOpt().getOpenedFileList());
	}

	private void waitFor(List<String> expected) throws Exception {
		for (long end = System.currentTimeMillis() + 5000; System.currentTimeMillis() < end && !expected.equals(afterACrash());) {
			Thread.sleep(50);
		}
		assertEquals(expected, afterACrash());
	}

	@Test
	public void theOpenFilesComeBackAfterACrash() throws Exception {
		File one = tmp.newFile("one, two.txt");
		File other = tmp.newFile("perch\u00e9.txt");
		TextEditor editor = fx.textEditor();
		CustomTabbedEditor tabs = editor.getCurrentTabEditor();
		GuiTestSupport.edt(() -> {
			editor.isPreloading = false;
			tabs.addTab(one);
			tabs.addTab(other);
			tabs.addTab(null);
			keeper.keep(editor, fx.conf);
			return null;
		});
		waitFor(Arrays.asList(one.getAbsolutePath(), other.getAbsolutePath()));

		GuiTestSupport.edt(() -> { // closed: it does not come back
			tabs.removeTab(tabs.loadedList.getList().indexOf(tabs.loadedList.getList().stream().filter(t -> one.equals(t.loadedFile)).findFirst().get()));
			keeper.keep(editor, fx.conf);
			return null;
		});
		waitFor(Collections.singletonList(other.getAbsolutePath()));
	}

	/** Without a change nothing is written; while the tabs are being opened again the list on the disk is still the good one */
	@Test
	public void nothingIsWrittenWithoutAChangeOrWhileStarting() throws Exception {
		File one = tmp.newFile("one.txt");
		TextEditor editor = fx.textEditor();
		GuiTestSupport.edt(() -> {
			editor.isPreloading = false;
			editor.getCurrentTabEditor().addTab(one);
			keeper.keep(editor, fx.conf);
			return null;
		});
		List<String> good = Collections.singletonList(one.getAbsolutePath());
		waitFor(good);
		Thread.sleep(200); // the other values of the same round
		fx.iniFile.setLastModified(1000000000000L);
		GuiTestSupport.edt(() -> {
			keeper.keep(editor, fx.conf);
			return null;
		});
		Thread.sleep(300);
		assertEquals(1000000000000L, fx.iniFile.lastModified());

		GuiTestSupport.edt(() -> {
			editor.getCurrentTabEditor().addTab(tmp.newFile("later.txt"));
			fx.iniFile.setLastModified(1000000000000L); // opening a file writes the list of the recent ones
			editor.isPreloading = true;
			keeper.keep(editor, fx.conf);
			editor.isPreloading = false;
			editor.getCurrentTabEditor().alreadyLoading = true;
			keeper.keep(editor, fx.conf);
			editor.getCurrentTabEditor().alreadyLoading = false;
			return null;
		});
		keeper.end();
		GuiTestSupport.edt(() -> {
			keeper.keep(editor, fx.conf); // closing: the exit writes its own
			return null;
		});
		assertEquals(good, afterACrash());
		assertEquals(1000000000000L, fx.iniFile.lastModified());
	}

	private String value(String name) throws Exception {
		return new Wini(fx.iniFile).get(INItializer.TEXT_EDITOR_OPT, name);
	}

	/** One look of the keeper, and what its writer said after it */
	private void round(TextEditor editor, INItializer config) throws Exception {
		GuiTestSupport.edt(() -> {
			keeper.keep(editor, config);
			return null;
		});
		Thread.sleep(150);
	}

	/** An antivirus or OneDrive holds the file for a moment; a folder that is read only must not fill the log for ever */
	@Test
	public void aFailedWriteIsDoneAgainButNotForEver() throws Exception {
		AtomicInteger toFail = new AtomicInteger(1);
		AtomicInteger writes = new AtomicInteger();
		INItializer config = new INItializer() {
			@Override
			public synchronized boolean writeSingleValue(String section, String name, String value) {
				writes.incrementAndGet();
				return toFail.getAndDecrement() <= 0;
			}
		};
		TextEditor editor = fx.textEditor();
		GuiTestSupport.edt(() -> {
			editor.isPreloading = false;
			return editor.getCurrentTabEditor().addTab(tmp.newFile("one.txt"));
		});
		round(editor, config);
		assertEquals("stops at the first failure", 1, writes.get());
		for (int i = 0; i < OpenTabsKeeper.RETRY_ROUNDS; i++) {
			round(editor, config);
		}
		assertEquals("all the values again", 4, writes.get());

		toFail.set(Integer.MAX_VALUE);
		writes.set(0);
		GuiTestSupport.edt(() -> editor.getCurrentTabEditor().addTab(tmp.newFile("two.txt")));
		for (int i = 0; i < OpenTabsKeeper.RETRY_ROUNDS * (OpenTabsKeeper.MAX_FAILURES + 2); i++) {
			round(editor, config);
		}
		assertEquals(OpenTabsKeeper.MAX_FAILURES, writes.get());
	}

	@Test
	public void theTabInFrontIsRememberedWhenItStaysThere() throws Exception {
		File one = tmp.newFile("one.txt");
		File two = tmp.newFile("two.txt");
		TextEditor editor = fx.textEditor();
		CustomTabbedEditor tabs = editor.getCurrentTabEditor();
		GuiTestSupport.edt(() -> {
			editor.isPreloading = false;
			tabs.addTab(one);
			return tabs.addTab(two);
		});
		round(editor, fx.conf);
		assertEquals(two.getAbsolutePath(), value("selectedFileAtStart"));

		GuiTestSupport.edt(() -> {
			tabs.mainTabList.setSelectedIndex(tabs.loadedList.getList().indexOf(tabs.getAlreadyLoaded(one)));
			return null;
		});
		round(editor, fx.conf);
		assertEquals("a quick look at another tab", two.getAbsolutePath(), value("selectedFileAtStart"));
		for (int i = 0; i < OpenTabsKeeper.FRONT_ROUNDS; i++) {
			round(editor, fx.conf);
		}
		assertEquals(one.getAbsolutePath(), value("selectedFileAtStart"));
	}

	/** It is wiped at the exit: its path would only tell what was decrypted */
	@Test
	public void aDecryptedTemporaryFileIsNotWritten() throws Exception {
		File before = GeneralConfig.TEMP_DECRIPTED_ROOT;
		GeneralConfig.TEMP_DECRIPTED_ROOT = tmp.newFolder("decrypted");
		try {
			File secret = new File(tmp.newFolder("decrypted", "sub"), "my_secret.txt");
			assertTrue(secret.createNewFile());
			File one = tmp.newFile("one.txt");
			TextEditor editor = fx.textEditor();
			GuiTestSupport.edt(() -> {
				editor.isPreloading = false;
				editor.getCurrentTabEditor().loadFile(one);
				editor.getCurrentTabEditor().loadFile(secret);
				return null;
			});
			GuiTestSupport.edt(() -> { // the files are opened after the event
				assertEquals(secret, editor.getCurrentTabEditor().loadedTabObj.loadedFile);
				editor.getCurrentTabEditor().loadedTabObj.pinned = true;
				editor.getCurrentTabEditor().persistPinnedTabs();
				editor.getCurrentTabEditor().persistViewerTabs();
				editor.updateOpenedFilesCaretPositionMap(true);
				return null;
			});
			round(editor, fx.conf);
			assertEquals(Collections.singletonList(one.getAbsolutePath()), afterACrash());
			assertFalse(new String(Files.readAllBytes(fx.iniFile.toPath()), "UTF-8").contains("my_secret"));
		} finally {
			GeneralConfig.TEMP_DECRIPTED_ROOT = before;
		}
	}

	/** The full save (autosave, preferences) writes what is in memory: it was the tab in front at the start */
	@Test
	public void aFullSaveKeepsTheTabInFront() throws Exception {
		File one = tmp.newFile("one.txt");
		TextEditor editor = fx.textEditor();
		GuiTestSupport.edt(() -> {
			fx.conf.getTextEditorOpt().setSelectedAtStart("of the start");
			editor.isPreloading = false;
			return editor.getCurrentTabEditor().addTab(one);
		});
		round(editor, fx.conf);
		fx.conf.writeCurrentConfigIniFile();
		assertEquals(one.getAbsolutePath(), value("selectedFileAtStart"));
	}

	/** "Reset text editor" opened again the files of the start: the ones opened since then disappeared */
	@Test
	public void aResetKeepsTheTabsOfNow() throws Exception {
		File one = tmp.newFile("one.txt");
		File two = tmp.newFile("two.txt");
		TextEditor editor = fx.textEditor();
		TextEditor before = MainGUI.textEditorPanel;
		try {
			GuiTestSupport.edt(() -> {
				MainGUI.textEditorPanel = editor;
				editor.isPreloading = false;
				editor.getCurrentTabEditor().addTab(one);
				editor.getCurrentTabEditor().addTab(two);
				assertTrue(new MainGuiUtils(null).keepTabsForReset());
				return null;
			});
		} finally {
			MainGUI.textEditorPanel = before;
		}
		List<File> open = new ArrayList<>();
		fx.textEditor().tabsOfAllPanels().forEach(tab -> open.add(tab.loadedFile));
		assertEquals(Arrays.asList(one, two), open);
	}
}
