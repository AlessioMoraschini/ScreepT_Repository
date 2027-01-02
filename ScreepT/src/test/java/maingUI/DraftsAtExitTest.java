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

import java.awt.Component;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.commons.dialogutils.JOptionHelperExtended;
import gui.texteditor.commons.encrypted.EncryptedFileSupport;
import gui.texteditor.commons.om.ColumnTextArea;
import gui.texteditor.commons.om.TabTextEditorObject;
import gui.texteditor.commons.tabbededitor.CustomTabbedEditor;
import initializer.configs.impl.INItializer;
import plugin.api.AbstractPluginApplicationApi;
import resources.GeneralConfig;
import screept.gui.panels.TextEditor;
import screept.gui.utils.filedialog.INIfileChoosER;
import screept.gui.utils.texteditor.DraftFiles;
import screept.plugins.ScreepTApplicationApi;
import various.common.light.om.LimitedConcurrentList;

/** The texts typed in a tab and never saved: the exit puts them aside without asking, so the next start must find them */
public class DraftsAtExitTest {

	private static final long DAY = 24L * 3600 * 1000;

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static sun.misc.Unsafe unsafe;
	private final FakeAppContext ctx = new FakeAppContext();
	private final List<AbstractPluginApplicationApi> oldProviders = new ArrayList<>();
	private AppContext oldContext;
	private String oldRoot;
	private String oldIni;
	private File ini;
	private File folder;
	private int questions;
	/** Of the question before closing: null = cancel */
	private Boolean answer;

	@Before
	public void open() throws Exception {
		Field u = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
		u.setAccessible(true);
		unsafe = (sun.misc.Unsafe) u.get(null);
		oldProviders.addAll(providers());
		providers().clear();
		providers().add(raw(ScreepTApplicationApi.class));
		oldContext = UnsavedWorkGuard.ctx;
		oldRoot = GeneralConfig.USER_PERSONAL_DIR_SCREEPT_ROOT_FOLDER;
		oldIni = GeneralConfig.DEFAULT_INI;
		GeneralConfig.USER_PERSONAL_DIR_SCREEPT_ROOT_FOLDER = tmp.getRoot().getAbsolutePath() + "/shared/";
		folder = new File(tmp.getRoot(), "shared/COMMON_DATA/DRAFTS");
		ini = settings("CONFIG.ini");
		GeneralConfig.DEFAULT_INI = ini.getAbsolutePath();
		UnsavedWorkGuard.ctx = ctx;
		ctx.app = raw(MainGUI.class);
		ctx.dialogs = new JOptionHelperExtended(null) {
			@Override
			public Boolean askYorNPrecond(String title, String msg, Component parent, boolean precondition) {
				questions += precondition ? 1 : 0;
				return precondition ? answer : Boolean.FALSE;
			}
		};
	}

	@After
	public void close() throws Exception {
		ini.setWritable(true);
		UnsavedWorkGuard.ctx = oldContext;
		GeneralConfig.USER_PERSONAL_DIR_SCREEPT_ROOT_FOLDER = oldRoot;
		GeneralConfig.DEFAULT_INI = oldIni;
		providers().clear();
		providers().addAll(oldProviders);
	}

	@Test
	public void aDraftComesBackAtTheNextStart() throws Exception {
		use(ini, draft("my notes"));
		assertTrue(UnsavedWorkGuard.askUnsavedTextFiles());
		assertEquals(0, questions);
		assertEquals(Arrays.asList("my notes"), nextStart(ini));
		assertEquals(1, onDisk().size());
	}

	/** Its settings file is not the one the next start reads: the draft was not opened, and deleted */
	@Test
	public void aDraftComesBackAlsoWithAnotherSettingsFileInUse() throws Exception {
		use(ini, draft("my notes"));
		assertTrue(INIfileChoosER.loadIniIntoTarget(ctx.config, settings("mine.ini")));
		assertTrue(UnsavedWorkGuard.askUnsavedTextFiles());
		assertEquals(Arrays.asList("my notes"), nextStart(ini));
		assertEquals(1, onDisk().size());
	}

	/** A protected USB stick: nobody would know at the next start that the draft is there */
	@Test
	public void withSettingsThatCannotBeWrittenTheQuestionComes() throws Exception {
		use(ini, draft("my notes"));
		assertTrue(ini.setReadOnly());
		assertFalse("cancelled", UnsavedWorkGuard.askUnsavedTextFiles());
		assertEquals(1, questions);

		answer = Boolean.FALSE;
		assertTrue(UnsavedWorkGuard.askUnsavedTextFiles());
		nextStart(ini);
		assertEquals("still there, whatever was answered", 1, onDisk().size());
	}

	/** A full disk, or a folder that refuses files: the text is only in the tab */
	@Test
	public void aDraftThatCannotBeWrittenIsAskedFor() throws Exception {
		assertTrue(folder.getParentFile().mkdirs());
		Files.write(folder.toPath(), new byte[0]); // a file where the folder should be
		use(ini, draft("my notes"));
		assertFalse("cancelled", UnsavedWorkGuard.askUnsavedTextFiles());
		assertEquals(1, questions);
	}

	/** Two folders with ScreepT (an old version, a USB stick) put their drafts in the same place */
	@Test
	public void anotherCopyOfScreeptDoesNotDeleteTheDrafts() throws Exception {
		use(ini, draft("my notes"));
		assertTrue(UnsavedWorkGuard.askUnsavedTextFiles());
		File other = settings("other.ini");
		GeneralConfig.DEFAULT_INI = other.getAbsolutePath();
		assertEquals(Collections.emptyList(), nextStart(other));
		GeneralConfig.DEFAULT_INI = ini.getAbsolutePath();
		assertEquals(Arrays.asList("my notes"), nextStart(ini));
	}

	/** Open together on the same settings: the last one that closed wrote only its own drafts */
	@Test
	public void twoScreeptsOpenTogetherKeepTheDraftsOfBoth() throws Exception {
		TextEditor second = editor(draft("of the second"));
		use(ini, draft("of the first"));
		assertTrue(UnsavedWorkGuard.askUnsavedTextFiles());
		ctx.config = read(ini);
		ctx.textEditor = second;
		clean(second);
		assertTrue(UnsavedWorkGuard.askUnsavedTextFiles());
		List<String> back = nextStart(ini);
		Collections.sort(back);
		assertEquals(Arrays.asList("of the first", "of the second"), back);
	}

	/** The autosave, the preferences and the exit write all the settings: the list must still be the one of the drafts */
	@Test
	public void savingAllTheSettingsKeepsTheList() throws Exception {
		use(ini, draft("my notes"));
		assertTrue(UnsavedWorkGuard.askUnsavedTextFiles());
		ctx.config.getTextEditorOpt().getOpenedTempFileList().clear(); // as after the start
		ctx.config.writeCurrentConfigIniFile();
		use(ini); // it did not open
		ctx.config.getTextEditorOpt().getOpenedTempFileList().clear();
		ctx.config.writeCurrentConfigIniFile();
		assertTrue(UnsavedWorkGuard.askUnsavedTextFiles());
		assertEquals(Arrays.asList("my notes"), nextStart(ini));
	}

	/** The second one read the settings before the first one closed, and then writes them all */
	@Test
	public void anotherScreeptThatSavesAllItsSettingsKeepsTheList() throws Exception {
		INItializer second = read(ini);
		use(ini, draft("my notes"));
		assertTrue(UnsavedWorkGuard.askUnsavedTextFiles());
		second.writeCurrentConfigIniFile();
		assertEquals(Arrays.asList("my notes"), nextStart(ini));
	}

	/** Refused (too big) or failed: it is in the list, and not in a tab */
	@Test
	public void aDraftThatDidNotOpenIsNeitherDeletedNorForgotten() throws Exception {
		use(ini, draft("my notes"));
		assertTrue(UnsavedWorkGuard.askUnsavedTextFiles());
		assertTrue(onDisk().get(0).setLastModified(System.currentTimeMillis() - 40 * DAY));

		use(ini, draft("new text"));
		clean(ctx.textEditor);
		assertTrue(UnsavedWorkGuard.askUnsavedTextFiles());
		List<String> back = nextStart(ini);
		Collections.sort(back);
		assertEquals(Arrays.asList("my notes", "new text"), back);
	}

	/** Nobody knows whose they are: the list of another ScreepT can have them, and the clock can be wrong */
	@Test
	public void aDraftOfNobodyIsNeverDeleted() throws Exception {
		File oldFolder = new File(folder.getParentFile(), "TXT");
		for (File dir : new File[] { folder, oldFolder }) {
			assertTrue(dir.mkdirs());
			File old = new File(dir, "old.txt");
			Files.write(old.toPath(), "text".getBytes("UTF-8"));
			assertTrue(old.setLastModified(946684800000L));
		}
		clean(editor());
		assertEquals(1, onDisk().size());
		assertEquals(1, oldFolder.list().length);
	}

	/** Copy B knows only its own list: the draft of copy A, not started for a month, was lost */
	@Test
	public void anotherCopyKeepsTheDraftsOfAMonthAgo() throws Exception {
		use(ini, draft("my notes"));
		assertTrue(UnsavedWorkGuard.askUnsavedTextFiles());
		assertTrue(onDisk().get(0).setLastModified(System.currentTimeMillis() - 31 * DAY));
		File other = settings("other.ini");
		GeneralConfig.DEFAULT_INI = other.getAbsolutePath();
		nextStart(other);
		GeneralConfig.DEFAULT_INI = ini.getAbsolutePath();
		assertEquals(Arrays.asList("my notes"), nextStart(ini));
	}

	/** Up to 0.9.136 the start empties the folder TXT of all that is not in its own tabs */
	@Test
	public void newDraftsAreNotWhereTheOldVersionsDelete() throws Exception {
		use(ini, draft("my notes"));
		assertTrue(UnsavedWorkGuard.askUnsavedTextFiles());
		String[] old = new File(folder.getParentFile(), "TXT").list();
		assertTrue(old == null || old.length == 0);
		assertEquals(1, onDisk().size());
	}

	/** A draft of an old version, with new work: an old version in another folder would delete it */
	@Test
	public void anOldDraftGoesInTheNewFolder() throws Exception {
		File old = oldDraft("old");
		TabTextEditorObject tab = reopened(old);
		tab.textArea.setText("old and new");
		closeWith(tab);
		assertFalse(old.exists());
		assertEquals(1, onDisk().size());
		assertEquals(Arrays.asList(onDisk().get(0).getCanonicalPath()), read(ini).getTextEditorOpt().getOpenedTempFileList());
		assertEquals(Arrays.asList("old and new"), nextStart(ini));
		assertEquals(0, questions);
	}

	/** The list still has the old file: it must be there at the next start */
	@Test
	public void anOldDraftStaysUntilTheListIsWritten() throws Exception {
		File old = oldDraft("old");
		TabTextEditorObject tab = reopened(old);
		tab.textArea.setText("old and new");
		use(ini, tab);
		assertTrue(ini.setReadOnly());
		assertFalse("cancelled", UnsavedWorkGuard.askUnsavedTextFiles());
		assertEquals("old", new String(Files.readAllBytes(old.toPath()), "UTF-8"));

		assertTrue(ini.setWritable(true));
		assertTrue(UnsavedWorkGuard.askUnsavedTextFiles());
		assertFalse(old.exists());
		assertEquals(Arrays.asList("old and new"), nextStart(ini));
	}

	/** Another ScreepT wrote there after this one read it */
	@Test
	public void anOldDraftWrittenByAnotherScreeptIsNotDeleted() throws Exception {
		File old = oldDraft("old");
		TabTextEditorObject tab = reopened(old);
		Files.write(old.toPath(), "of the other".getBytes("UTF-8"));
		closeWith(tab);
		assertTrue(old.isFile());
		List<String> back = nextStart(ini);
		Collections.sort(back);
		assertEquals(Arrays.asList("of the other", "old"), back);
	}

	/** Nothing is written in the new folder: the old text stays where it is, and the question comes */
	@Test
	public void anOldDraftStaysWhenTheNewOneCannotBeWritten() throws Exception {
		File old = oldDraft("old");
		TabTextEditorObject tab = reopened(old);
		tab.textArea.setText("old and new");
		Files.write(folder.toPath(), new byte[0]); // a file where the folder should be
		use(ini, tab);
		assertFalse("cancelled", UnsavedWorkGuard.askUnsavedTextFiles());
		assertEquals(1, questions);
		assertEquals("old", new String(Files.readAllBytes(old.toPath()), "UTF-8"));
		assertEquals(old, tab.tempFile);
	}

	/** Over 5 MB only the date was looked at: written again by the first, the second one made a copy, and so on: 2, 4, 8 */
	@Test
	public void aBigDraftInTwoScreeptsDoesNotMultiply() throws Exception {
		char[] big = new char[6 * 1024 * 1024];
		Arrays.fill(big, 'x');
		closeWith(draft(new String(big)));
		for (int round = 0; round < 2; round++) {
			File file = onDisk().get(0);
			assertTrue(file.setLastModified(System.currentTimeMillis() - 60000));
			TabTextEditorObject first = reopened(file);
			TabTextEditorObject second = reopened(file);
			closeWith(first);
			closeWith(second);
			assertEquals("round " + round, 1, onDisk().size());
		}
	}

	/** The second ScreepT opened the same list: closing last, it wrote the old text over an hour of work */
	@Test
	public void theSameDraftInTwoScreeptsKeepsBothTexts() throws Exception {
		TabTextEditorObject[] same = sameDraftTwice();
		same[0].textArea.setText("v0 and an hour of work");
		closeWith(same[0]);
		closeWith(same[1]);
		List<String> back = nextStart(ini);
		Collections.sort(back);
		assertEquals(Arrays.asList("v0", "v0 and an hour of work"), back);
		assertEquals(0, questions);
	}

	/** Emptied, saved in a file or closed in one: the other one wrote its own text there */
	@Test
	public void aDraftWrittenByAnotherScreeptIsNotDeleted() throws Exception {
		for (int how = 0; how < 3; how++) {
			TabTextEditorObject[] same = sameDraftTwice();
			same[0].textArea.setText("work " + how);
			closeWith(same[0]);
			TabTextEditorObject second = same[1];
			if (how == 0) {
				second.textArea.setText("");
			} else if (how == 1) {
				second.loadedFile = tmp.newFile("saved.txt");
				second.unsaved = false;
			} else {
				second.deleteTempFile(); // the tab is closed
				second = draft("");
			}
			closeWith(second);
			assertEquals(Arrays.asList("work " + how), nextStart(ini));
			use(ini, same[0]);
			same[0].textArea.setText("");
			assertTrue(UnsavedWorkGuard.askUnsavedTextFiles());
			assertEquals("its own one goes away", 0, onDisk().size());
		}
	}

	/** Windows closes two of them together: each one read the list before the other wrote it */
	@Test
	public void twoThatCloseAtTheSameMomentAreBothInTheList() throws Exception {
		assertTrue(folder.mkdirs());
		for (int i = 0; i < 15; i++) {
			List<File> drafts = Arrays.asList(new File(folder, "a" + i), new File(folder, "b" + i));
			java.util.concurrent.CyclicBarrier together = new java.util.concurrent.CyclicBarrier(2);
			List<Thread> threads = new ArrayList<>();
			for (File draft : drafts) {
				assertTrue(draft.createNewFile());
				INItializer config = read(ini);
				threads.add(new Thread(() -> {
					try {
						together.await();
					} catch (Exception e) {
						return;
					}
					DraftFiles.remember(config, Arrays.asList(draft), Arrays.asList(draft));
				}));
			}
			for (Thread t : threads) {
				t.start();
			}
			for (Thread t : threads) {
				t.join();
			}
			assertTrue("round " + i, read(ini).getTextEditorOpt().getOpenedTempFileList().size() == 2);
			for (File draft : drafts) {
				assertTrue(draft.delete());
			}
		}
	}

	/** One that hangs with the lock, or a lock left by a crash: the exit goes on */
	@Test
	public void aLockNeverStopsTheExit() throws Exception {
		assertTrue(folder.getParentFile().mkdirs());
		File lock = new File(folder.getParentFile(), "drafts.lock");
		assertTrue(lock.createNewFile()); // left there: nobody holds it
		use(ini, draft("one"));
		assertTrue(UnsavedWorkGuard.askUnsavedTextFiles());
		try (java.io.RandomAccessFile other = new java.io.RandomAccessFile(lock, "rw"); java.nio.channels.FileLock held = other.getChannel().lock()) {
			use(ini, draft("two"));
			long start = System.nanoTime();
			assertTrue(UnsavedWorkGuard.askUnsavedTextFiles());
			long ms = (System.nanoTime() - start) / 1000000;
			assertTrue("waited " + ms, ms < 6000);
		}
		List<String> back = nextStart(ini);
		Collections.sort(back);
		assertEquals(Arrays.asList("one", "two"), back);
	}

	/** Saved in a file, or emptied: in plain form, they would stay there and come back as if they were lost */
	@Test
	public void whatIsNoLongerADraftIsDeletedAtTheExit() throws Exception {
		TabTextEditorObject saved = draft("saved");
		TabTextEditorObject emptied = draft("emptied");
		saved.saveTempFile();
		emptied.saveTempFile();
		saved.loadedFile = tmp.newFile("saved.txt");
		saved.unsaved = false;
		emptied.textArea.setText("");
		use(ini, saved, emptied);
		assertTrue(UnsavedWorkGuard.askUnsavedTextFiles());
		assertEquals(0, questions);
		assertEquals(Collections.emptyList(), onDisk());
		assertEquals(Collections.emptyList(), nextStart(ini));
	}

	@Test
	public void aClosedTabDeletesItsDraft() throws Exception {
		TabTextEditorObject tab = draft("not wanted");
		tab.saveTempFile();
		use(ini, tab);
		java.lang.reflect.Method dispose = CustomTabbedEditor.class.getDeclaredMethod("disposeTab", TabTextEditorObject.class);
		dispose.setAccessible(true);
		dispose.invoke(ctx.textEditor.tabbedEditorsList.get(0), tab);
		assertEquals(Collections.emptyList(), onDisk());
	}

	/** What was decrypted is never among the drafts: it is not written there, and its own folder is emptied at once */
	@Test
	public void nothingDecryptedStaysAmongTheDrafts() throws Exception {
		TabTextEditorObject secret = draft("secret");
		secret.encrypted = (EncryptedFileSupport.Binding) java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),
				new Class<?>[] { EncryptedFileSupport.Binding.class }, (proxy, method, args) -> null);
		use(ini, secret);
		answer = Boolean.FALSE;
		assertTrue(UnsavedWorkGuard.askUnsavedTextFiles());
		assertEquals(1, questions);
		assertEquals(Collections.emptyList(), onDisk());
		assertFalse(GeneralConfig.TEMP_DECRIPTED_ROOT.getCanonicalPath().startsWith(new File(oldRoot, "COMMON_DATA/TXT").getCanonicalPath()));
	}

	// ------------------------------------------------------------------ a ScreepT without windows

	private File settings(String name) throws IOException {
		File file = tmp.newFile(name);
		Files.write(file.toPath(), "[TEXT_EDITOR]\nautosaveTempFiles = true\n".getBytes("UTF-8"));
		return file;
	}

	private static INItializer read(File file) throws IOException {
		INItializer config = new INItializer(INItializer.open(file));
		config.readConfigIniFile();
		return config;
	}

	private void use(File settings, TabTextEditorObject... tabs) throws Exception {
		ctx.config = read(settings);
		ctx.textEditor = editor(tabs);
	}

	/** Opens the drafts of the list as the start does, then cleans; the texts that came back */
	private List<String> nextStart(File settings) throws Exception {
		List<String> texts = new ArrayList<>();
		List<TabTextEditorObject> tabs = new ArrayList<>();
		for (String path : read(settings).getTextEditorOpt().getOpenedTempFileList()) {
			if (new File(path).isFile()) {
				TabTextEditorObject tab = reopened(new File(path));
				texts.add(tab.textArea.getText());
				tabs.add(tab);
			}
		}
		clean(editor(tabs.toArray(new TabTextEditorObject[0])));
		return texts;
	}

	/** As the start opens it */
	private static TabTextEditorObject reopened(File file) throws Exception {
		TabTextEditorObject tab = draft(new String(Files.readAllBytes(file.toPath()), "UTF-8"));
		tab.tempFile = file;
		tab.tempFileStamp = gui.texteditor.commons.om.DiskStamp.ofAnySize(file);
		return tab;
	}

	/** Where the versions up to 0.9.136 put it, and in the list */
	private File oldDraft(String text) throws IOException {
		File old = new File(folder.getParentFile(), "TXT/tempFile.txt").getCanonicalFile();
		assertTrue(old.getParentFile().mkdirs());
		Files.write(old.toPath(), text.getBytes("UTF-8"));
		assertTrue(read(ini).writeSingleValue(INItializer.TEXT_EDITOR_OPT, "loadedTempFilesAtStart", old.getPath()));
		return old;
	}

	/** The tabs of two ScreepT that started on the same list */
	private TabTextEditorObject[] sameDraftTwice() throws Exception {
		closeWith(draft("v0"));
		File file = new File(read(ini).getTextEditorOpt().getOpenedTempFileList().get(0));
		return new TabTextEditorObject[] { reopened(file), reopened(file) };
	}

	private void closeWith(TabTextEditorObject tab) throws Exception {
		use(ini, tab);
		assertTrue(UnsavedWorkGuard.askUnsavedTextFiles());
	}

	private static void clean(TextEditor editor) {
		editor.startDraftsCheckThread(0, false);
	}

	private List<File> onDisk() {
		File[] files = folder.listFiles();
		return files == null ? new ArrayList<File>() : Arrays.asList(files);
	}

	private static TabTextEditorObject draft(String text) throws Exception {
		TabTextEditorObject tab = raw(TabTextEditorObject.class);
		tab.textArea = new ColumnTextArea(false);
		tab.textArea.setText(text);
		tab.unsaved = true;
		return tab;
	}

	private static TextEditor editor(TabTextEditorObject... tabs) throws Exception {
		CustomTabbedEditor panel = raw(CustomTabbedEditor.class);
		panel.loadedList = new LimitedConcurrentList<>(Integer.MAX_VALUE);
		panel.loadedList.getList().addAll(Arrays.asList(tabs));
		TextEditor editor = raw(TextEditor.class);
		editor.tabbedEditorsList = new ArrayList<>(Arrays.asList(panel));
		editor.currentTextEditor = editor;
		return editor;
	}

	/** The constructors of these classes build their windows */
	private static <T> T raw(Class<T> type) throws InstantiationException {
		return type.cast(unsafe.allocateInstance(type));
	}

	@SuppressWarnings("unchecked")
	private static Collection<AbstractPluginApplicationApi> providers() throws Exception {
		Field field = AbstractPluginApplicationApi.class.getDeclaredField("availableProviders");
		field.setAccessible(true);
		return (Collection<AbstractPluginApplicationApi>) field.get(null);
	}
}
