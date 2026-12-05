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

import java.awt.event.ActionListener;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import org.apache.commons.io.FileUtils;
import org.apache.log4j.Logger;
import org.ini4j.Ini;
import org.ini4j.Wini;

import gui.commons.dialogutils.JOptionHelperExtended;
import gui.commons.frameutils.frame.ImageViewerFrame;
import gui.commons.frameutils.utils.GuiUtilsExtended;
import gui.commons.handlers.AlwaysOnTopManager;
import initializer.configs.impl.INItializer;
import resources.GeneralConfig;
import resources.IconsPathConfigurator;
import resources.ImagesPathConfigurator;
import screept.general.utils.OpenWithContextMenu;
import screept.gui.panels.TextEditor;
import updater.module.gui.PluginManagerGUI;
import updater.module.plugins.PluginManager;
import various.common.light.files.FileVarious;
import various.common.light.i18n.I18n;
import various.common.light.utility.manipulation.ConversionUtils;

/**
 * What the entries of the main menu do, when it is more than one call: configuration files, logs, resources, Windows
 * context menu, plugin manager, window modes. {@link MainGUI} only builds the entries and points them here.
 */
final class MenuActions {

	private static final Logger LOGGER = Logger.getLogger(MenuActions.class);

	private static final String RESET_QUESTION = "Are you sure to reset %s? All unsaved work will be lost.";

	private final MainGUI gui;
	/** Open plugin manager window (one at a time) */
	private PluginManagerGUI pluginManagerGUI;

	MenuActions(MainGUI gui) {
		this.gui = gui;
	}

	private static JOptionHelperExtended dialogs() {
		return MainGUI.dialogHelper;
	}

	private static INItializer conf() {
		return MainGUI.currentConfiguration;
	}

	private static JFrame frame() {
		return MainGUI.mainFrameScreept;
	}

	/**
	 * The action does not start again while it is still running: its dialogs pump the events, so a second click on the same
	 * entry could enter it twice.
	 */
	static ActionListener once(Runnable action) {
		return once(new AtomicBoolean(), action);
	}

	/** Like {@link #once(Runnable)}, with a guard shared by more entries (e.g. restart and restart as administrator) */
	static ActionListener once(AtomicBoolean running, Runnable action) {
		return e -> {
			if (running.compareAndSet(false, true)) {
				try {
					action.run();
				} finally {
					running.set(false);
				}
			}
		};
	}

	// ------------------------------------------------------------------ window

	/** Keeps the window over the others, or stops it; the entry shows the current state */
	void togglePinOnTop(JMenuItem entry) {
		JFrame mainFrame = gui.getMainFrame();
		boolean pin = !mainFrame.isAlwaysOnTop();
		if (pin && !mainFrame.isAlwaysOnTopSupported()) {
			LOGGER.warn("User tried to set Always on top, but it seems it's not supported in this device!");
			dialogs().warn(I18n.t("common.it_seems_that_always_on_top"), "\"Always on top\" not supported");
		}
		mainFrame.setAlwaysOnTop(pin);
		AlwaysOnTopManager.setPinned(pin);
		entry.setIcon(new ImageIcon(pin ? IconsPathConfigurator.ICON_PIN_GREEN : IconsPathConfigurator.ICON_PIN_RED));
		entry.setToolTipText(I18n.t(pin ? "common.disable_always_on_top_over_other" : "common.enable_always_on_top_over_other"));
	}

	void toggleFullScreen() {
		SwingUtilities.invokeLater(() -> {
			// not isUndecorated(): on Linux the window keeps its decorations
			gui.setFullScreenEnabled(!gui.isFullScreen.get());

			TextEditor editor = MainGUI.textEditorPanel;
			if (editor != null && editor.textEditorUtils != null) {
				// the text area adapts to the new size; the scroll pane needs a nudge to follow it
				editor.initGuiFromConfig(false, true);
				JScrollPane target = editor.mainScrollPane;
				GuiUtilsExtended.scrollJScrollPane(target, true);
				editor.textEditorUtils.resizeFrameToDefault(gui);
			}
		});
	}

	/** Drops the panels not shown and asks the JVM to give back their memory */
	void optimizeResources(JMenuItem entry) {
		entry.setEnabled(false);
		SwingUtilities.invokeLater(() -> {
			try {
				Boolean cleanResult = MainGUI.mainGuiUtils.deReferenceUnusedPanels();
				Thread.sleep(400);
				String msg = "Cleaning skipped as requested.";
				if (cleanResult != null) {
					System.gc();
					System.runFinalization();
					if (cleanResult) {
						msg = "ScreepT's Resources usage optimized.";
					} else {
						msg = MainGUI.mainGuiUtils.isTextEditorKeptForWork() ? I18n.t("app.resources_text_editor_kept")
								: "Resources usage was already optimized, but I've done my best to improve it ;)";
					}
				}
				dialogs().info(msg);
			} catch (Exception e) {
				String errorMessage = "Cannot optimize ScreepT's resources usage, something has gone wrong!";
				LOGGER.error(errorMessage, e);
				dialogs().warn(errorMessage, "Cannot clean resources");
			} finally {
				entry.setEnabled(true);
			}
		});
	}

	/** Asks before resetting a panel; null resets all of them */
	void resetPanel(Class<?> panel, String panelName, String title) {
		if (dialogs().yesOrNo(String.format(RESET_QUESTION, panelName), title)) {
			MainGUI.mainGuiUtils.resetPanel(panel, frame());
		}
	}

	// ------------------------------------------------------------------ Windows context menu

	void addToWindowsContextMenu() {
		File[] starters = OpenWithContextMenu.availableStarters();
		if (starters.length == 0) {
			dialogs().error(I18n.t("app.neither_screept_exe_nor_screept_bat"));
			return;
		}
		// starters = [exe, bat] when both exist
		File chosen = starters[0];
		if (starters.length > 1) {
			Object[] options = { "ScreepT.bat (works everywhere)", "ScreepT.exe", "Cancel" };
			int choice = JOptionPane.showOptionDialog(frame(),
					"Which starter should the right click menu use?\n\n"
							+ "ScreepT.bat works on every PC, but shows a minimized console window.\n"
							+ "ScreepT.exe has no console window, but on some company PCs it is blocked.",
					"Add to Windows context menu", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
			if (choice != 0 && choice != 1) {
				return; // cancelled by user
			}
			chosen = (choice == 0) ? starters[1] : starters[0];
		}
		report(OpenWithContextMenu.register(chosen), "Cannot add it to the context menu:\n");
	}

	void removeFromWindowsContextMenu() {
		report(OpenWithContextMenu.unregister(), "Cannot remove it from the context menu:\n");
	}

	private static void report(OpenWithContextMenu.Result result, String failure) {
		if (result.ok) {
			dialogs().info(result.message);
		} else {
			LOGGER.error(failure + result.message);
			dialogs().error(failure + result.message);
		}
	}

	// ------------------------------------------------------------------ configuration files

	/** Back to the default ini, as it is on disk now (unsaved changes are lost) */
	void reloadDefaultConfiguration() {
		if (!dialogs().yesOrNo("Really want to load default config(unsaved changes will be lost)? ", "Warning - Reload INI default config?")) {
			return; // cancelled by user
		}
		try {
			bindTo(new File(GeneralConfig.DEFAULT_INI));
		} catch (IOException e) {
			LOGGER.error("Cannot open the default configuration", e);
			dialogs().error("Error opening: " + GeneralConfig.DEFAULT_INI + " -> maybe it does not exist?", "An error occurred");
			return;
		}
		reloadAndTell();
	}

	/** The current settings become the default ini */
	void saveCurrentAsDefault() {
		if (!dialogs().yesOrNo(I18n.t("app.really_want_to_overwrite_default_configurati"), "Warning - Overwrite default configuration?")) {
			return; // cancelled by user: the configuration stays bound to its own file
		}
		try {
			bindTo(new File(GeneralConfig.DEFAULT_INI));
		} catch (IOException e) {
			LOGGER.error("Cannot open the default configuration", e);
			dialogs().error("Error opening: " + GeneralConfig.DEFAULT_INI + " -> maybe it does not exist?", "An error occurred");
			return;
		}
		conf().writeCurrentConfigIniFile();
		dialogs().info("File " + conf().getIniFile().getFile().getAbsolutePath() + " saved!", "File saved");
	}

	/** The default ini is replaced by the one ScreepT was shipped with */
	void resetOriginalConfiguration() {
		if (!dialogs().yesOrNo("Really want to Reset standard ScreepT configuration? Unsaved changes will be lost! ",
				"Warning - Reset INI standard config?")) {
			return; // cancelled by user
		}
		try {
			FileUtils.copyFile(new File(GeneralConfig.BACKUP_INI), new File(GeneralConfig.DEFAULT_INI));
			bindTo(new File(GeneralConfig.DEFAULT_INI));
		} catch (IOException e) {
			LOGGER.error("Cannot reset the standard configuration", e);
			dialogs().error("Error resetting standard configuration: it does not exist or IO error occurred, retry later!", (String) null);
			return;
		}
		MainGuiUtils.welcomeMethodFirstTime();
		reloadAndTell();
	}

	private static void bindTo(File ini) throws IOException {
		conf().setIniReadFile(new Ini(ini));
		conf().setIniFile(new Wini(ini));
	}

	private static void reloadAndTell() {
		conf().readConfigIniFile();
		MainGUI.updateGuiFromCurrConfig();
		dialogs().info("File '" + conf().getIniFile().getFile().getName() + "' loaded!", "File loaded");
	}

	// ------------------------------------------------------------------ logs and folders

	void eraseLogs() {
		String size = ConversionUtils.coolFileSize(new File(GeneralConfig.LOG_PATH).length());
		String msg = "<html>Are you sure you to want to erase your logs? <br/> If you want you can click 'no' option and backup them, go under 'help submenu' [ Total size: "
				+ size + "]</html>";
		if (!dialogs().yesOrNo(msg, "Erase Logs content?")) {
			LOGGER.debug("Logs not deleted :: skipped by user.");
			dialogs().info(I18n.t("app.logs_not_deleted_as_you_asked"), "Logs not deleted");
			return;
		}
		if (FileVarious.clearFileContent(GeneralConfig.LOG_PATH) && FileVarious.clearFileContent(GeneralConfig.LOG_LAUNCHER_PATH)) {
			LOGGER.debug("Files deleted");
			dialogs().info(I18n.t("app.logs_deleted_as_you_asked"), "Logs deleted");
		} else {
			LOGGER.error("Files not deleted :: An error occurred :(");
			dialogs().error(I18n.t("app.something_went_wrong_some_files_may"), (String) null);
		}
	}

	/** The installation root: the folder containing the Application one (opened itself, explorer /select would show its parent) */
	void openInstallationFolder() {
		File applicationDir = new File(GeneralConfig.CURRENT_EXECUTION_DIR).getAbsoluteFile();
		File installationDir = applicationDir.getParentFile() != null ? applicationDir.getParentFile() : applicationDir;
		GuiUtilsExtended.openWithSystemDefault(installationDir);
	}

	/** Image Studio with the last image viewed, or the logo the first time */
	void openImageStudio() {
		File image = ImageViewerFrame.history.isEmpty() ? new File(ImagesPathConfigurator.IMAGE_LOGO_AM_MAIN) : ImageViewerFrame.history.getLast();
		ImageViewerFrame.loadIntoLastExistingInstance(image);
	}

	// ------------------------------------------------------------------ plugins

	/** Reads the plugins on the server (off the EDT), then opens the plugin manager or brings it to front */
	void openPluginManager() {
		new Thread(() -> {
			try {
				MainGuiGeneralAppStarter.pluginManager.discoverLatestPlugins();
				if (pluginManagerGUI == null || !PluginManagerGUI.active) {
					pluginManagerGUI = new PluginManagerGUI(gui.getMainFrame(), MainGuiGeneralAppStarter.pluginManager, () -> {
					});
					pluginManagerGUI.setAfterExitAction(MenuActions::askRestartForPendingPlugins);
					GuiUtilsExtended.setFrameIcon(IconsPathConfigurator.ICON_PLUGINS, pluginManagerGUI);
				} else {
					pluginManagerGUI.toFront();
				}
				pluginManagerGUI.setVisible(true);
			} catch (Throwable e) {
				String errorMsg = "Cannot load Plugin Manager: " + (e instanceof TimeoutException ? "server is unreachable!" : "an error occurred :(");
				dialogs().error(errorMsg, "An error occurred");
				LOGGER.error(errorMsg, e);
			}
		}, "plugin-manager").start();
	}

	private static void askRestartForPendingPlugins() {
		boolean pending = MainGuiManager.hasPendingPluginsToDelete(true) || !PluginManager.pluginsFreshlyInstalled.isEmpty();
		if (pending && dialogs().yesOrNo("A restart is required to apply changes, restart now?")) {
			MainGuiManager.restartApplication(false);
		}
	}
}
