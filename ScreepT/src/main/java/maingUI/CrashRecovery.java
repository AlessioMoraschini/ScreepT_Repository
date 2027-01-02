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

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import gui.texteditor.commons.om.TabTextEditorObject;
import gui.texteditor.commons.tabbededitor.CustomTabbedEditor;
import resources.GeneralConfig;
import screept.gui.panels.TextEditor;
import various.common.light.files.FileVarious;
import various.common.light.i18n.I18n;
import various.common.light.utility.log.SafeLogger;

/**
 * Every {@link #PERIOD_MS} the texts not saved yet are copied outside the application folder ({@link RecoveryStore}); after a crash
 * they come back at the next start, still to be saved: the files on disk are never touched. Encrypted tabs are left out, their
 * text is never written in plain form. Follows the option "autosave temp files".
 */
public final class CrashRecovery {

	private static final SafeLogger logger = new SafeLogger(CrashRecovery.class);

	static final int PERIOD_MS = 30_000;
	/** A bigger text would block the window at every copy */
	static final int MAX_CHARS = 30_000_000;

	/** What is known of a tab: a name for its copy, and if its text changed after the last one */
	private static final class Watched implements DocumentListener {
		final String id = java.util.UUID.randomUUID().toString();
		javax.swing.text.Document document;
		boolean dirty = true;
		/** Of the file, when its text began to differ from it; null = to be taken */
		String stamp;

		@Override
		public void insertUpdate(DocumentEvent e) {
			dirty = true;
		}

		@Override
		public void removeUpdate(DocumentEvent e) {
			dirty = true;
		}

		@Override
		public void changedUpdate(DocumentEvent e) {
			// colors, not text
		}
	}

	private static CrashRecovery instance;

	private final File root;
	private final RecoveryStore store;
	private final Map<TabTextEditorObject, Watched> watched = new WeakHashMap<>();
	private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "crash-recovery");
		t.setDaemon(true);
		return t;
	});
	private boolean somethingKept;
	/** Files that somebody else wrote after the copy: their recovered text is in a tab of its own */
	final List<File> changedFiles = new ArrayList<>();
	/** Of the writer thread: the last copy did not reach the disk */
	private boolean writeFailed;

	CrashRecovery(File root) {
		this.root = root;
		this.store = new RecoveryStore(root);
	}

	private static File defaultRoot() {
		return new File(GeneralConfig.USER_PERSONAL_DIR_SCREEPT_ROOT_FOLDER, "COMMON_DATA/RECOVERY");
	}

	/** To be called on the EDT when the editor is created: as soon as the tabs of the last session are open it does its work */
	static void startWith(TextEditor editor) {
		if (instance != null) {
			return;
		}
		Timer wait = new Timer(300, null);
		wait.addActionListener(e -> {
			if (!editor.isPreloading) {
				wait.stop();
				start(editor);
			}
		});
		wait.start();
	}

	/** Brings back what a crash left, then keeps the copies */
	private static void start(TextEditor editor) {
		if (instance == null) {
			instance = new CrashRecovery(defaultRoot());
			new Timer(PERIOD_MS, e -> instance.tick()).start();
			OpenTabsKeeper.start();
			int found = instance.restore(editor);
			if (found > 0) {
				StringBuilder text = new StringBuilder(I18n.fmt("recovery.text", found));
				for (File f : instance.changedFiles) {
					text.append("\n\n").append(I18n.fmt("recovery.file_changed", f.getName()));
				}
				SwingUtilities.invokeLater(() -> MainGUI.dialogHelper.info(text.toString(), I18n.t("recovery.title")));
			}
		}
	}

	/** ScreepT is closing and every question was answered: nothing to bring back at the next start */
	static void finish() {
		if (instance != null) {
			instance.end();
		}
	}

	void end() {
		writer.shutdown();
		try {
			writer.awaitTermination(5, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		store.close();
	}

	private void tick() {
		try {
			boolean on = AppContext.live().config().getTextEditorOpt().autosaveTempFiles;
			keep(on && AppContext.live().textEditor() != null ? UnsavedWorkGuard.allTabs() : new ArrayList<>());
		} catch (RuntimeException e) {
			logger.error("Cannot keep a copy of the texts not saved", e);
		}
	}

	/** On the EDT the texts that changed are only copied in memory; the disk is written by another thread */
	void keep(List<TabTextEditorObject> tabs) {
		List<RecoveryStore.Entry> entries = new ArrayList<>();
		List<Watched> written = new ArrayList<>();
		for (TabTextEditorObject tab : tabs) {
			if (!isToKeep(tab)) {
				Watched saved = watched.get(tab);
				if (saved != null) {
					saved.stamp = null; // the next changes start from the file as it is then
				}
				continue;
			}
			Watched w = watched.computeIfAbsent(tab, t -> new Watched());
			if (w.document != tab.textArea.getDocument()) {
				if (w.document != null) {
					w.document.removeDocumentListener(w);
				}
				w.document = tab.textArea.getDocument();
				w.document.addDocumentListener(w);
				w.dirty = true;
			}
			if (w.stamp == null) {
				w.stamp = RecoveryStore.stamp(tab.loadedFile);
			}
			entries.add(new RecoveryStore.Entry(w.id, tab.loadedFile, tab.tempFile, w.dirty ? tab.textArea.getText() : null, w.stamp));
			if (w.dirty) {
				w.dirty = false;
				written.add(w);
			}
		}
		if (entries.isEmpty() && !somethingKept || writer.isShutdown()) {
			return;
		}
		somethingKept = !entries.isEmpty();
		writer.execute(() -> {
			try {
				store.write(entries);
				writeFailed = false;
			} catch (IOException e) {
				writeFailed = true;
				logger.error("Cannot write the copy of the texts not saved", e);
				SwingUtilities.invokeLater(() -> written.forEach(w -> w.dirty = true)); // tried again at the next round
			}
		});
	}

	private static boolean isToKeep(TabTextEditorObject tab) {
		return tab.unsaved && !tab.isEmbeddedViewer() && tab.encrypted == null && tab.lazyLoader == null && UnsavedWorkGuard.hasText(tab)
				&& tab.textArea.getDocument().getLength() <= MAX_CHARS;
	}

	/** @return how many texts came back */
	int restore(TextEditor editor) {
		int count = 0;
		for (File folder : RecoveryStore.orphans(root)) {
			try {
				for (RecoveryStore.Entry e : RecoveryStore.read(folder)) {
					if (restore(panelOf(editor, e), e)) {
						count++;
					}
				}
			} catch (IOException | RuntimeException e) {
				logger.error("Cannot bring back the texts of " + folder, e);
				continue; // left on disk
			}
			keep(UnsavedWorkGuard.allTabs(editor)); // kept again as ours before the old copy goes away
			writer.execute(() -> {
				if (!writeFailed) {
					RecoveryStore.forget(folder);
				}
			});
		}
		return count;
	}

	private static boolean same(File a, File b) {
		return a != null && b != null && FileVarious.getCanonicalFileSafe(a.getPath()).equals(FileVarious.getCanonicalFileSafe(b.getPath()));
	}

	private static TabTextEditorObject tabOf(CustomTabbedEditor editor, RecoveryStore.Entry e) {
		TabTextEditorObject tab = null;
		for (TabTextEditorObject open : editor.loadedList.getList()) {
			if (e.file != null ? same(e.file, open.loadedFile) : same(e.temp, open.tempFile)) {
				tab = open;
			}
		}
		return tab;
	}

	/** The panel where the file is open (two tabs on one file would overwrite each other), else the one in use */
	private static CustomTabbedEditor panelOf(TextEditor editor, RecoveryStore.Entry e) {
		for (CustomTabbedEditor panel : editor.tabbedEditorsList) {
			if (tabOf(panel, e) != null) {
				return panel;
			}
		}
		return editor.getCurrentTabEditor();
	}

	private boolean restore(CustomTabbedEditor editor, RecoveryStore.Entry e) {
		TabTextEditorObject tab = tabOf(editor, e);
		boolean wasLoading = editor.alreadyLoading;
		editor.alreadyLoading = true;
		try {
			if (tab != null) {
				editor.loadLazyContent(editor.loadedList.getList().indexOf(tab));
			} else {
				tab = editor.addTab(e.file != null && e.file.isFile() ? e.file : null);
				if (tab != null && e.file != null && e.file.isFile()) {
					tab.loadedFile = e.file;
				}
			}
			if (tab == null || tab.isEmbeddedViewer()) {
				tab = editor.addTab(null); // the file cannot be shown as text now: its text comes back in a tab of its own
			}
			if (tab == null) {
				throw new IllegalStateException("no tab for the text of " + e.file);
			}
			if (e.text.equals(tab.textArea.getText())) {
				return false;
			}
			if (e.isFileChanged() && tab.loadedFile != null) { // saving the old text over it would lose what somebody else wrote
				tab = editor.addTab(null);
				if (tab == null) {
					throw new IllegalStateException("no tab for the text of " + e.file);
				}
				changedFiles.add(e.file);
			}
			tab.textArea.setText(e.text); // as an edit: undo shows the text of the file
			tab.textArea.setCaretPosition(0);
			tab.unsaved = true;
			editor.updateSavedLabelNTab(editor.loadedList.getList().indexOf(tab));
			return true;
		} finally {
			editor.alreadyLoading = wasLoading;
		}
	}
}
