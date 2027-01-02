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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import javax.swing.SwingUtilities;
import javax.swing.Timer;

import gui.texteditor.commons.om.TabTextEditorObject;
import gui.texteditor.commons.tabbededitor.CustomTabbedEditor;
import initializer.configs.impl.INItializer;
import resources.GeneralConfig;
import screept.gui.panels.TextEditor;
import various.common.light.utility.log.SafeLogger;

/**
 * The list of the open files was written only at the exit: after a crash or a power cut the tabs of the session before came back.
 * Now it is written also a moment after a tab is opened, closed or moved. The exit still writes its own, see
 * {@link MainGuiManager#backupOpenedFilesInConfig()}.
 */
final class OpenTabsKeeper {

	private static final SafeLogger logger = new SafeLogger(OpenTabsKeeper.class);

	/** Looking costs nothing (only the names in memory): the disk is written only when the list changed */
	static final int PERIOD_MS = 2000;

	private static OpenTabsKeeper instance;

	private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "open-tabs-keeper");
		t.setDaemon(true);
		return t;
	});
	private final Timer timer = new Timer(PERIOD_MS, e -> tick());
	/** Changing tab is frequent: the one in front is written when it stays there for some rounds (or with the list) */
	static final int FRONT_ROUNDS = 4;
	/** The disk can be busy (antivirus, OneDrive): a failed write is done again after some rounds, not for ever on a folder that is read only */
	static final int RETRY_ROUNDS = 5;
	static final int MAX_FAILURES = 5;

	/** Files of the first panel and of the second one, as they were written the last time */
	private List<List<String>> known;
	private String knownFront;
	private String lastFront;
	private int frontRounds;
	private boolean failed;
	private int failures;
	private int roundsAfterFailure;

	/** On the EDT, when the tabs of the last session are open */
	static void start() {
		if (instance == null) {
			instance = new OpenTabsKeeper();
			instance.timer.start();
		}
	}

	/** ScreepT is closing and every question was answered: the exit writes the list, and nothing older may come after it */
	static void finish() {
		if (instance != null) {
			instance.end();
		}
	}

	void end() {
		timer.stop();
		writer.shutdown();
		try {
			writer.awaitTermination(5, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private void tick() {
		try {
			if (AppContext.live().textEditor() != null) {
				keep(AppContext.live().textEditor(), AppContext.live().config());
			}
		} catch (RuntimeException e) {
			logger.error("Cannot keep the list of the open files", e);
		}
	}

	/** On the EDT; whether a file still exists is not looked at here (a network disk can be slow): the start does it */
	void keep(TextEditor editor, INItializer config) {
		if (editor.isPreloading || writer.isShutdown()) {
			return;
		}
		List<String> first = new ArrayList<>();
		List<String> second = new ArrayList<>();
		for (CustomTabbedEditor panel : editor.tabbedEditorsList) {
			if (panel.alreadyLoading) {
				return; // tabs are being added: the next time
			}
			for (TabTextEditorObject tab : panel.loadedList.getList()) {
				if (tab.loadedFile != null && !GeneralConfig.isTempDecrypted(tab.loadedFile)) {
					(panel == editor.tabbedEditorsList.get(0) ? first : second).add(tab.loadedFile.getAbsolutePath());
				}
			}
		}
		editor.addKeptForLater(first, second);
		List<List<String>> now = Arrays.asList(first, second);

		TabTextEditorObject tab = editor.tabbedEditorsList.get(0).loadedTabObj;
		String front = tab == null || tab.loadedFile == null || GeneralConfig.isTempDecrypted(tab.loadedFile) ? null : tab.loadedFile.getAbsolutePath();
		if (front != null) {
			config.getTextEditorOpt().setSelectedAtStart(front); // a full save (autosave, preferences) writes this one
		}
		frontRounds = Objects.equals(front, lastFront) ? frontRounds + 1 : 0;
		lastFront = front;
		boolean frontChanged = front != null && !front.equals(knownFront) && frontRounds >= FRONT_ROUNDS && failures < MAX_FAILURES;
		boolean again = failed && failures < MAX_FAILURES && ++roundsAfterFailure >= RETRY_ROUNDS;
		if (now.equals(known) && !frontChanged && !again) {
			return;
		}
		known = now;
		knownFront = front != null ? front : knownFront;
		failed = false;
		writer.execute(() -> {
			boolean ok = write(config, first, second, front);
			SwingUtilities.invokeLater(() -> {
				failed = !ok;
				failures = ok ? 0 : failures + 1;
				roundsAfterFailure = 0;
			});
		});
	}

	private static boolean write(INItializer config, List<String> first, List<String> second, String front) {
		try {
			return config.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "secondPanelFilesAtStart", config.listToString(second))
					&& config.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "loadedFilesAtStart", config.listToString(first))
					&& (front == null || config.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "selectedFileAtStart", front));
		} catch (RuntimeException e) {
			logger.error("Cannot write the list of the open files", e);
			return false;
		}
	}
}
