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
package maingUI;

import various.common.light.i18n.I18n;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import gui.commons.frameutils.utils.GuiUtilsExtended;
import resources.GeneralConfig;
import screept.gui.panels.TextEditor;
import various.common.light.files.InstanceSignal;
import various.common.light.files.watcher.ChangeDTO;
import various.common.light.files.watcher.FileChangeMonitor;
import various.common.light.gui.GuiUtils;
import various.common.light.utility.log.SafeLogger;

/**
 * Single instance support: listens to the signal file written by a second launch and opens the files it asks for.
 */
public final class SignalFileListener {

	private static final SafeLogger logger = new SafeLogger(SignalFileListener.class);

	/** Application state; package tests may swap it for a fake */
	static AppContext ctx = AppContext.live();

	private SignalFileListener() {
	}

	/**
	 * Start thread with iterative check for externally signaled files to be opened in current instance
	 * (For now only textEditor is supported)
	 */
	public static void startSignalListener() {
		try {
			GuiUtilsExtended.launchThreadSafeSwing(new Runnable() {

				@Override
				public void run() {
					ArrayList<File> initialMonitoredList = new ArrayList<File>();
					initialMonitoredList.add(GeneralConfig.SCREEPT_ACTIVE_SIGNAL_FILE);
					FileChangeMonitor signalFileChangeMonitor = new FileChangeMonitor(GeneralConfig.SCREEPT_ACTIVE_SIGNAL_FILE.getParentFile(), initialMonitoredList);

					logger.info("startSignalListener Thread created and started!");

					// Only text editor managed for now - missing logic to distinguish file opener type
					while(MainGUI.mainAppRunning) {
						try {
							ChangeDTO changeDTO = signalFileChangeMonitor.checkForFile(GeneralConfig.SCREEPT_ACTIVE_SIGNAL_FILE);
							if(changeDTO.isChanged(GeneralConfig.SCREEPT_ACTIVE_SIGNAL_FILE)) {
								logger.info("Detected new files to load: loading into TextEditor...");
								loadFilesFromSignal(TextEditor.class);
								logger.info("Detected new files LOADED into TextEditor!");
							}
						} catch (Exception e) {
							logger.error("Cannot check for signal changes", e);
						}
						// outside of the check: an error that repeats must not turn this into a loop without pauses
						try {
							Thread.sleep(GeneralConfig.SIGNAL_LISTENER_PERIOD);
						} catch (InterruptedException e) {
							logger.error("Signal listener interrupted", e);
							return;
						}
					}
				}
			});
		} catch (Exception e) {
			logger.error("Cannot load files from signal, an error occurred :(", e);
		}
	}

	public static void loadFilesFromSignal(Class<?> targetFrameClass) {
		List<File> files;
		try {
			files = InstanceSignal.takeFiles(GeneralConfig.SCREEPT_ACTIVE_SIGNAL_FILE, GeneralConfig.SIGNAL_FILE_TO_LAUNCH_PROP_PREFIX);
		} catch (IOException e) {
			logger.error("Cannot read the files to open", e);
			return;
		}
		if (files.isEmpty()) {
			return; // the change was our own removal of the files already taken
		}
		for (File file : files) {
			loadFile(targetFrameClass, file);
		}

		GuiUtilsExtended.extendFramesAndMoveToTop(ctx.frame(), ctx.frame(), JFrame.MAXIMIZED_BOTH);
		ctx.frame().requestFocus();
		ctx.frame().toFront();
	}

	public static void loadFile(Class<?> targetFrameClass, File toLoad) {

		// TEXT EDITOR LOADING
		if(targetFrameClass.equals(TextEditor.class)) {
			logger.info("Loading " + toLoad + " into Text Editor...");

			ctx.navigator().startTextEditor(false);
			SwingUtilities.invokeLater(new Runnable() {
				@Override
				public void run() {
					try {
						ctx.textEditor().getCurrentTabEditor().loadFile(toLoad);
					} catch (Exception e) {
						logger.error("Cannot load file into text Editor: " + toLoad, e);
					}
				}
			});
		} else {
			ctx.dialogs().info(I18n.t("msg.file_type_opener_unsupported"), I18n.t("msg.file_type_opener_unsupported_title"));
		}
	}
}
