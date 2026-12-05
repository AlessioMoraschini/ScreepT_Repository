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
import java.awt.Component;
import java.awt.Frame;
import java.awt.KeyboardFocusManager;
import java.awt.event.ComponentListener;
import java.awt.event.KeyListener;
import java.awt.event.MouseListener;
import java.awt.event.MouseWheelListener;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeoutException;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.apache.commons.io.FileUtils;

import gui.commons.dialogutils.JOptionHelperExtended;
import gui.commons.frameutils.utils.GuiUtilsExtended;
import gui.commons.guistyle.GUIStyelSettingsExtended;
import gui.texteditor.commons.filesearch.name.FileNameSearchDialog;
import gui.texteditor.commons.om.TabTextEditorObject;
import gui.texteditor.commons.tabbededitor.CustomTabbedEditor;
import initializer.configs.impl.INItializer;
import initializer.configs.impl.om.GenericOption;
import initializer.configs.impl.om.TextEditorOption;
import resources.GeneralConfig;
import resources.SoundsConfigurator;
import resources.SoundsManagerExtended;
import screept.gui.panels.ConfigurationManagerPanel;
import screept.gui.utils.CrypterBetaNotice;
import screept.gui.panels.CrypterPanel;
import screept.gui.panels.TextEditor;
import updater.module.exception.UpdatesUnavailableException;
import various.common.light.files.FileVarious;
import various.common.light.files.FileWorker;
import various.common.light.files.watcher.ChangeDTO;
import various.common.light.files.watcher.FileChangeMonitor;
import various.common.light.gui.GuiUtils;
import various.common.light.gui.LightLicenseViewer;
import various.common.light.gui.LightLicenseViewer.UserLicenseChoice;
import various.common.light.network.utils.DownloadUtils;
import various.common.light.om.exception.ProgressBarInterruptedException;
import various.common.light.utility.hash.ChecksumHasher;
import various.common.light.utility.hash.HashingFunction;
import various.common.light.utility.log.SafeLogger;
import various.common.light.utility.properties.PropertiesManager;
import various.common.light.utility.string.StringWorker;
import various.common.light.utility.string.StringWorker.EOL;

public class MainGuiUtils {

	// MainGuiUtils logger
	static SafeLogger logger = new SafeLogger(MainGuiUtils.class);

	public MainGUI mainAppReference;

	private static JOptionHelperExtended dialogHelper = new JOptionHelperExtended(null);

	public MainGuiUtils(MainGUI mainApp) {
		mainAppReference = mainApp;
		dialogHelper = new JOptionHelperExtended(mainApp != null ? mainApp.getMainFrame() : null);
	}

	/**
	 * Downloads the updates (or the clean copy of the same version) and asks to restart to install them
	 */
	private static void downloadUpdatesAndAskRestart() {
		try {
			MainGUI.updatesDownloaded = MainGuiGeneralAppStarter.updatesManager.downloadAndExtractUpdates();
			MainGuiGeneralAppStarter.updatesManager.updatesReadyToInstall.set(true);
			boolean restartNow = dialogHelper.yesOrNo(
					I18n.t("app.screept_must_be_restarted_to_begin"), "Restart required");

			if (restartNow) {
				MainGuiManager.closeApplication(0);
			} else {
				dialogHelper.info(I18n.t("app.updates_will_be_installed_when_you"), "Update will start at close");
			}

		} catch (Exception e1) {
			// Error during download/extraction or user killed process
			if (!(e1 instanceof ProgressBarInterruptedException)) {
				String msg = "Cannot download updates, an error occurred";
				logger.error(msg, e1);
				dialogHelper.errorScroll(msg, "Error during download or unzipping", e1);

			} else if(e1 instanceof TimeoutException) {
				String message = "Server is unreachable!";
				dialogHelper.error(message, "An error occurred");
				logger.error(message, e1);

			} else if(e1 instanceof UpdatesUnavailableException) {
				dialogHelper.warn(e1.getMessage(), "Updates not found. It's possibile that they're being upgraded, retry again later.");
				logger.error(e1.getMessage(), e1);

			} else {
				dialogHelper.info("Process killed by user", "Process killed by user");
				logger.info("User has killed process" + e1.toString());
			}
		}
	}

	/** Disables the automatic check for software updates at start (the user ticked "don't show this again") */
	private static void disableAutomaticUpdateCheck() {
		MainGUI.currentConfiguration.getGenOpt().setAutomaticUpdateOn(false);
		MainGUI.currentConfiguration.writeSingleValue(INItializer.GEN_OPT, "automaticUpdateOn", false);
		logger.info("Automatic check for software updates disabled by the user from the update dialog.");
	}

	/** Disables the automatic check for plugin updates at start (the user ticked "don't show this again") */
	private static void disableAutomaticPluginUpdateCheck() {
		MainGUI.currentConfiguration.getGenOpt().setAutomaticPluginUpdateOn(false);
		MainGUI.currentConfiguration.writeSingleValue(INItializer.GEN_OPT, "automaticPluginUpdateOn", false);
		logger.info("Automatic check for plugin updates disabled by the user from the update dialog.");
	}

	/**
	 * Yes/No question with a "don't show this again" check box.
	 * @return {answer is yes, check box selected}
	 */
	public static boolean[] askWithDontShowAgain(String htmlMessage, String title, String checkBoxText, String checkBoxTip) {
		final boolean[] result = new boolean[] {false, false};
		Runnable ask = () -> {
			javax.swing.JCheckBox check = new javax.swing.JCheckBox(checkBoxText);
			check.setToolTipText(checkBoxTip);
			javax.swing.JPanel panel = new javax.swing.JPanel(new java.awt.BorderLayout(0, 12));
			panel.add(new javax.swing.JLabel(htmlMessage), java.awt.BorderLayout.CENTER);
			panel.add(check, java.awt.BorderLayout.SOUTH);
			int choice = javax.swing.JOptionPane.showConfirmDialog(MainGUI.mainFrameScreept, panel, title, javax.swing.JOptionPane.YES_NO_OPTION, javax.swing.JOptionPane.QUESTION_MESSAGE);
			result[0] = choice == javax.swing.JOptionPane.YES_OPTION;
			result[1] = check.isSelected();
		};
		try {
			if (SwingUtilities.isEventDispatchThread()) {
				ask.run();
			} else {
				SwingUtilities.invokeAndWait(ask);
			}
		} catch (Exception e) {
			logger.warn("Cannot show the question dialog", e);
		}
		return result;
	}

	private static final java.util.concurrent.atomic.AtomicBoolean pluginUpdateCheckRunning = new java.util.concurrent.atomic.AtomicBoolean(false);

	/**
	 * Looks for newer versions of the installed plugins and proposes to update them all.
	 * @param silent true: check done at start (no progress window, nothing shown when everything is up to date or the server is
	 * unreachable, and the dialog has the "don't show this again" check box that turns the automatic check off)
	 */
	public static Thread lookForPluginUpdates(final boolean silent) {
		return new Thread(new Runnable() {
			@Override
			public void run() {
				if (!pluginUpdateCheckRunning.compareAndSet(false, true)) {
					return;
				}
				try {
					java.util.ArrayList<updater.module.plugins.PluginDTO> updatable = MainGuiGeneralAppStarter.pluginManager.findUpdatablePlugins(!silent);
					// the updates that ask for a newer ScreepT are not offered: the user is told to update ScreepT first
					java.util.List<updater.module.plugins.PluginDTO> blocked = new java.util.ArrayList<>();
					for (java.util.Iterator<updater.module.plugins.PluginDTO> it = updatable.iterator(); it.hasNext();) {
						updater.module.plugins.PluginDTO candidate = it.next();
						if (updater.module.plugins.PluginManager.compatibilityProblem(candidate) != null) {
							blocked.add(candidate);
							it.remove();
						}
					}
					if (updatable.isEmpty()) {
						if (blocked.isEmpty()) {
							logger.info("All installed plugins are up to date.");
							if (!silent) {
								dialogHelper.info(I18n.t("app.all_plugins_up_to_date"), I18n.t("app.plugin_updates_title"));
							}
						} else {
							warnBlockedPluginUpdates(blocked);
						}
						return;
					}

					StringBuilder list = new StringBuilder();
					for (updater.module.plugins.PluginDTO plugin : updatable) {
						list.append("<li><b>").append(plugin.getName().replaceFirst("\\.[^.]+$", "")).append("</b>: ")
							.append(plugin.getInstalledVersion()).append(" &rarr; ").append(plugin.getLastVersion()).append("</li>");
					}
					SoundsManagerExtended.playSound(SoundsConfigurator.SOUND_PLING, null);
					String message = I18n.fmt("app.plugin_updates_found_message", updatable.size(), list);
					boolean update;
					if (silent) {
						boolean[] answer = askWithDontShowAgain(message, I18n.t("app.plugin_updates_title"), I18n.t("app.dont_show_again_plugins"), I18n.t("app.dont_show_again_plugins_tip"));
						update = answer[0];
						if (answer[1]) {
							disableAutomaticPluginUpdateCheck();
						}
					} else {
						update = dialogHelper.yesOrNo(message, I18n.t("app.plugin_updates_title"));
					}

					if (update) {
						int prepared = MainGuiGeneralAppStarter.pluginManager.updateAll(updatable);
						logger.info(prepared + " plugin update(s) prepared, they are installed at next start.");
						if (prepared > 0 && dialogHelper.yesOrNo(I18n.fmt("app.plugins_ready_restart_message", prepared), I18n.t("app.plugin_updates_title"))) {
							MainGuiManager.restartApplication(false);
						}
					}
					if (!blocked.isEmpty()) {
						warnBlockedPluginUpdates(blocked);
					}
				} catch (Throwable e) {
					logger.warn("Cannot check the plugin updates", e);
					if (!silent) {
						dialogHelper.error(I18n.t("app.cannot_check_plugin_updates"), I18n.t("app.plugin_updates_title"));
					}
				} finally {
					pluginUpdateCheckRunning.set(false);
				}
			}
		});
	}

	public static Thread lookForUpdates(final boolean silent) {
		dialogHelper.setAdvicesEnabled(!silent);

		return new Thread(new Runnable() {

			@Override
			public void run() {
				Frame activeWindowBeforeUpdates = GuiUtils.getTopFrame();

				if (!MainGUI.mainAPP.isUpdating.get()) {
					MainGUI.mainAPP.isUpdating.set(true);
					MainGUI.mainAPP.getMntmLookForUpdates().setEnabled(false);

					try {
						// Look for new versions...
						String newVersion = MainGuiGeneralAppStarter.updatesManager.lookForUpdates(silent);
						if (newVersion != null) {

							// If found ask to user what to do
							SoundsManagerExtended.playSound(SoundsConfigurator.SOUND_PLING, null);
							String updateMessage = I18n.fmt("app.update_found_message", newVersion);
							String updateTitle = I18n.fmt("app.update_found_title", newVersion);
							boolean downloadUpdates;
							if (silent) {
								// found by the automatic check at start: the user can turn it off from here
								boolean[] answer = askWithDontShowAgain(updateMessage, updateTitle, I18n.t("app.dont_show_again_updates"), I18n.t("app.dont_show_again_updates_tip"));
								downloadUpdates = answer[0];
								if (answer[1]) {
									disableAutomaticUpdateCheck();
								}
							} else {
								downloadUpdates = dialogHelper.yesOrNo(updateMessage, updateTitle);
							}
							if (downloadUpdates && checkNewLicense()) {
								downloadUpdatesAndAskRestart();
							} else {
								// User skipped updates pressing no or cancel
								logger.info("Update skipped, as requested from user.");
								MainGuiGeneralAppStarter.updatesManager.updatesReadyToInstall.set(false);
								MainGUI.mainFrameScreept.toFront();
							}
						} else {
							// If version == null means that sw is already updated
							if (MainGuiGeneralAppStarter.updatesManager.udpdatesReachable()) {
								logger.info("Nothing to download, current version is up to date :)");
								boolean reinstall = silent ? false : dialogHelper.yesOrNo(
										"<html>Nothing to download, current version is up to date :)<br><br>Do you want to reinstall it anyway from the server?<br>It replaces the application files with a clean copy, your settings and data are kept.</html>",
										"Already up to date");
								if (reinstall && checkNewLicense()) {
									logger.info("User asked to reinstall the current version from the server.");
									downloadUpdatesAndAskRestart();
								}
							}else {
								logger.error("Cannot retrieve remote update data, server is unreachable.");
								dialogHelper.error(I18n.t("app.cannot_retrieve_remote_update_data_server"), "Connection error");
							}
						}
					} catch (Exception e2) {
						// " main types of error: user killed process or general error during process
						if (e2 instanceof ProgressBarInterruptedException) {
							dialogHelper.info("Process killed by user", "Process killed by user");
							logger.info("User has killed process" + e2.toString());

						} else if(e2 instanceof TimeoutException) {
							String message = "Server is unreachable!";
							dialogHelper.error(message, "An error occurred");
							logger.error(message, e2);

						} else if(e2 instanceof UpdatesUnavailableException) {
							dialogHelper.warn(e2.getMessage(), "An error occurred");
							logger.error(e2.getMessage(), e2);

						} else {
							dialogHelper.error(I18n.t("app.cannot_read_updates_an_error_occurred"), "An error occurred!");
							logger.error("Cannot read updates, an error occurred :(", e2);
						}
					} catch (Throwable fatal) {
						// an Error (missing class, out of memory...) used to kill this thread and leave the menu item disabled for good
						logger.error("Unexpected failure while looking for updates", fatal);
					} finally {
						dialogHelper.setAdvicesEnabled(true);
						resetUpdateCheckGraphics();
					}
				}

				SwingUtilities.invokeLater(new Runnable() {
					@Override
					public void run() {
						activeWindowBeforeUpdates.setAutoRequestFocus(true);
						GuiUtils.giveFocusToComponent(activeWindowBeforeUpdates);
					}
				});
			}
		});
	}

	/** Gives the application and the "check for updates" menu item back, whatever happened during the check (always on the screen thread) */
	private static void resetUpdateCheckGraphics() {
		MainGUI.mainAPP.isUpdating.set(false);
		Runnable reset = () -> {
			MainGUI.mainFrameScreept.setEnabled(true);
			MainGUI.mainAPP.getMntmLookForUpdates().setEnabled(true);
		};
		if (SwingUtilities.isEventDispatchThread()) {
			reset.run();
		} else {
			SwingUtilities.invokeLater(reset);
		}
		logger.info("Update check finished: menu item enabled again.");
	}

	/** Plugin updates that need a newer ScreepT: listed, with the advice to update ScreepT from the Help menu */
	private static void warnBlockedPluginUpdates(java.util.List<updater.module.plugins.PluginDTO> blocked) {
		StringBuilder list = new StringBuilder();
		for (updater.module.plugins.PluginDTO plugin : blocked) {
			list.append("<li><b>").append(updater.module.plugins.PluginManager.displayName(plugin)).append("</b> ")
				.append(plugin.getLastVersion()).append(" (ScreepT ").append(plugin.getMinAppVersion()).append("+)</li>");
		}
		logger.info("Plugin updates not offered, they need a newer ScreepT: " + list);
		dialogHelper.showTypedOKDialog(I18n.fmt("app.plugin_updates_blocked_message", list, I18n.t("app.help"), updater.module.plugins.PluginManager.updateMenuName()),
				I18n.t("app.plugin_updates_title"), javax.swing.JOptionPane.WARNING_MESSAGE);
	}

	public static boolean checkNewLicense() {

		try {
			File newLicense = DownloadUtils.downloadFile(false, new URL(GeneralConfig.WEB_UPDATES_LICENSE_URL), GeneralConfig.TEMP_DIRECTORY+"tempNewLicense.html", null);

			if (!ChecksumHasher.equalsFilesChecksum(newLicense, GeneralConfig.LICENSE_FILE, HashingFunction.SHA512)) {
				LightLicenseViewer licenseViewer = MainGUI.mainAPP.windowCreator.newLicenseFrame(newLicense, true, false, new boolean[] {true, false, false});
				return UserLicenseChoice.ACCEPTED.equals(licenseViewer.userChoice);
			} else {
				return true;
			}
		} catch (Throwable e) {
			logger.error("An error occurred while comparing license!", e);
			return true;
		}
	}

	public <T> void immersiveModeToggle() {

		SwingUtilities.invokeLater(new Runnable() {

			@Override
			public void run() {
				// start correct panel
				if(isTextEditorActive(true)) {
					mainAppReference.mntmFullScreenMode.doClick();
					fullScreenToggleMenuBar();

				}else if(isTextEditorActive(true)) {
					MainGUI.textEditorPanel.textEditorUtils.toggleImmersiveMode();

				}else if(isCrypterActive(true)) {
					mainAppReference.mntmFullScreenMode.doClick();
					fullScreenToggleMenuBar();

				}else {
					mainAppReference.mntmFullScreenMode.doClick();
					fullScreenToggleMenuBar();
				}

			}
		});
	}

	public void fullScreenToggleMenuBar() {
		// Ensure menu bar visible when not full screen
		if (mainAppReference.isFullScreen.get() || !mainAppReference.menuBar.isVisible()) {
			mainAppReference.menuBar.setVisible(true);
			mainAppReference.isImmersiveModeOn.set(false);
		} else {
			mainAppReference.menuBar.setVisible(false);
			mainAppReference.isImmersiveModeOn.set(true);
		}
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
							Thread.sleep(GeneralConfig.SIGNAL_LISTENER_PERIOD);
						} catch (Exception e) {
							logger.error("Cannot wait timeout to check for signal changes", e);
						}
					}
				}
			});
		} catch (Exception e) {
			logger.error("Cannot load files from signal, an error occurred :(", e);
		}
	}

	public static void loadFilesFromSignal(Class<?> targetFrameClass) {
		PropertiesManager signalManager = new PropertiesManager(GeneralConfig.SCREEPT_ACTIVE_SIGNAL_PATH);
		boolean breakLoop = false;
		int i = 0;
		List<Integer> toDelete = new ArrayList<>();
		while(!breakLoop) {
			String target = signalManager.getProperty(GeneralConfig.SIGNAL_FILE_TO_LAUNCH_PROP_PREFIX + i);
			logger.info("Loading " + target + " into TextEditor...");

			breakLoop = target == null || "".equals(target.trim());

			File targetFile = new File(target);
			loadFile(targetFrameClass, targetFile);

			toDelete.add(i);

			i++;
		}

		// Disabled because of ping-pong with listener
//		GuiUtils.launchRunnable(()->{
//			signalManager.readFromFile();
//			for(int k = 0; k < toDelete.size(); k++) {
//				// Save on file only after having removed all
//				signalManager.removeProperty(GeneralConfig.SIGNAL_FILE_TO_LAUNCH_PROP_PREFIX + toDelete.get(k), k >= (toDelete.size() - 1));
//			}
//		}, true, false, false);

		GuiUtilsExtended.extendFramesAndMoveToTop(MainGUI.mainFrameScreept, MainGUI.mainFrameScreept, JFrame.MAXIMIZED_BOTH);
		MainGUI.mainFrameScreept.requestFocus();
		MainGUI.mainFrameScreept.toFront();
	}

	public static void loadFile(Class<?> targetFrameClass, File toLoad) {

		// TEXT EDITOR LOADING
		if(targetFrameClass.equals(TextEditor.class)) {
			logger.info("Loading " + toLoad + " into Text Editor...");

			MainGUI.mainGuiUtils.startTextEditor(false);
			SwingUtilities.invokeLater(new Runnable() {
				@Override
				public void run() {
					try {
						MainGUI.textEditorPanel.getCurrentTabEditor().loadFile(toLoad);
					} catch (Exception e) {
						logger.error("Cannot load file into text Editor: " + toLoad, e);
					}
				}
			});
		} else {
			dialogHelper.info("The file file-type-opener target is not yet supported.", "File type opener not supported");
		}
	}

	/**
	 * Use this function to reset panel to initial state
	 * @param <T>
	 * @param target if null all will be resetted, else use this to specify class to reset
	 */
	public <T> void resetPanel(Class<T>target, JFrame instance) {
		final boolean txtEditor, crypter, configuration, home;

		String targetStr = (target != null)? target.getName() : "All Panels";
		logger.info(" Starting reset -> " +targetStr);

		txtEditor = (instance.getContentPane().getComponent(0).equals(MainGUI.textEditorPanel))? true : false;
		crypter = (instance.getContentPane().getComponent(0).equals(MainGUI.crypterPanel))? true : false;
		configuration = (instance.getContentPane().getComponent(0).equals(MainGUI.configManagerPanel))? true : false;
		home = (!txtEditor && !crypter && !configuration)? true : false;

		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {

				// start correct panel
				if(ConfigurationManagerPanel.class.equals(target)) {
					startConfigManagerPanel(true);
				}else if(TextEditor.class.equals(target)) {
					startTextEditor(true);
				}else if(CrypterPanel.class.equals(target)) {
					startCrypterPanel(true);
				}else if(target == null) {
					startConfigManagerPanel(true);
					startCrypterPanel(true);
					startTextEditor(true);
				}

				// Now select last selected before refresh
				if (txtEditor) {
					mainAppReference.getMntmTextEditor().doClick();
				} else if (crypter) {
					mainAppReference.getMntmCrypter().doClick();
				} else if (configuration) {
					mainAppReference.getMntmInspectCurrentConfiguration().doClick();
				} else if (home) {
					mainAppReference.getMntmReturnToWelcome().doClick();
				}

				mainAppReference.menuBar.revalidate();
				mainAppReference.menuBar.repaint();
			}
		});


		logger.info("Reset finished [" +targetStr + "]");
	}

	public void startConfigManagerPanel(boolean forceStart) {

		mainAppReference.getMainFrame().setCursor(GuiUtilsExtended.CURSOR_WAIT);

		mainAppReference.isOnHomePage.set(false);

		// reset all listeners
		if (forceStart) {
			removeAllListeners(MainGUI.configManagerPanel);
		}

		if (MainGUI.configManagerPanel == null || forceStart) {
			SoundsManagerExtended.playSound(SoundsConfigurator.SOUND_POOL_SHOT, null);
			MainGUI.configManagerPanel = new ConfigurationManagerPanel(MainGUI.currentConfiguration, mainAppReference);
		}

		MainGUI.configManagerPanel.splitPane.setDividerLocation(300);
		MainGUI.configManagerPanel.textArea.revalidate();
		MainGUI.configManagerPanel.textArea.repaint();

		replaceMainPanel(MainGUI.configManagerPanel);

    	MainGUI.currentConfiguration.getGenOpt().setLastPanelOpened(ConfigurationManagerPanel.class);
    	MainGUI.currentConfiguration.writeSingleValue(INItializer.GEN_OPT, "lastPanelOpened", ConfigurationManagerPanel.class.getCanonicalName());

    	MainGUI.configManagerPanel.initGuiFromConfig();

    	resetMainAppCursor();

    	mainAppReference.getMainFrame().setCursor(GuiUtilsExtended.CURSOR_DEFAULT);
	}

	public boolean isOnHomePage(boolean withFocus) {
		return mainAppReference.isOnHomePage.get() && (!withFocus || isMainFrameFocused());
	}

	public boolean isTextEditorActive(boolean withFocus) {
		return getMainPanel().getComponent(0) instanceof TextEditor && (!withFocus || isMainFrameFocused());
	}
	public boolean isCrypterActive(boolean withFocus) {
		return getMainPanel().getComponent(0) instanceof CrypterPanel && (!withFocus || isMainFrameFocused());
	}
	public boolean isConfManagerActive(boolean withFocus) {
		return getMainPanel().getComponent(0) instanceof ConfigurationManagerPanel && (!withFocus || isMainFrameFocused());
	}

	/**
	 * True when the main frame is the active window. The focus owner alone is not enough: switching panel (e.g. back to the
	 * home page with a shortcut) removes the focused component, leaving the active frame with no focus owner until the user clicks.
	 */
	public boolean isMainFrameFocused() {
		JFrame mainFrame = mainAppReference.getMainFrame();
		return mainFrame.isActive() || GuiUtils.isFocusedOnTop(mainFrame);
	}

	public void updateTitleRightPart(String newSuffix) {
		String[] titleComponents = mainAppReference.getMainFrame().getTitle().split("-");
		String newTitle = "";
		int i = 0;
		for (i = 0; i < 2; i++) {
			newTitle += titleComponents[i] + " - ";
		}
		newTitle += newSuffix;
		mainAppReference.getMainFrame().setTitle(newTitle);
	}

	public void startCrypterPanel(final boolean forceStart) {

		mainAppReference.isOnHomePage.set(false);

		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				mainAppReference.getMainFrame().setCursor(GuiUtilsExtended.CURSOR_WAIT);

				// reset all listeners
				if (forceStart) {
					removeAllListeners(MainGUI.crypterPanel);
				}

				// reset shortcut listener
				if (forceStart && MainGUI.crypterPanel != null && MainGUI.crypterPanel.shortcutsListener != null) {
					KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(MainGUI.crypterPanel.shortcutsListener);
					removeAllListeners(MainGUI.crypterPanel);
				}

				if (MainGUI.crypterPanel == null || forceStart) {
					if(MainGUI.crypterPanel != null) {
						try {
							MainGUI.crypterPanel.finalize();
						} catch (Throwable e) {
							logger.warn("Can't finalize before to start text editor");
						}
					}
					SoundsManagerExtended.playSound(SoundsConfigurator.SOUND_POOL_SHOT, null);
					MainGUI.crypterPanel = new CrypterPanel(MainGUI.currentConfiguration, mainAppReference);
				}

				replaceMainPanel(MainGUI.crypterPanel);
				MainGUI.currentConfiguration.getGenOpt().setLastPanelOpened(CrypterPanel.class);
				MainGUI.currentConfiguration.writeSingleValue(INItializer.GEN_OPT, "lastPanelOpened", CrypterPanel.class.getCanonicalName());
				MainGUI.crypterPanel.initGuiFromConfig();

				resetMainAppCursor();

				// beta warning, unless the user asked not to see it again (not on a restart of the panel)
				if (!forceStart) {
					CrypterBetaNotice.showIfNeeded(mainAppReference.getMainFrame(), MainGUI.currentConfiguration);
				}
			}
		});
	}

	/**
	 * Runs the action on the EDT as soon as the text editor exists. Never waits on the EDT: the editor is created there
	 * ({@link #startTextEditor}), so a wait would block both forever.
	 */
	public void whenTextEditorLoaded(Runnable action) {
		whenTextEditorLoaded(action, 0);
	}

	private void whenTextEditorLoaded(Runnable action, int attempt) {
		SwingUtilities.invokeLater(() -> {
			if (MainGUI.textEditorPanel != null) {
				action.run();
			} else if (attempt < 1000) {
				whenTextEditorLoaded(action, attempt + 1);
			} else {
				logger.warn("Text editor not loaded, action not run");
			}
		});
	}

	public void startTextEditor(final boolean forceRestart) {

		mainAppReference.isOnHomePage.set(false);

		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				mainAppReference.getMainFrame().setCursor(GuiUtilsExtended.CURSOR_WAIT);

				// reset shortcut listener
				if (forceRestart && MainGUI.textEditorPanel != null && MainGUI.textEditorPanel.shortcutsListener != null) {
					KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(MainGUI.textEditorPanel.shortcutsListener);
					removeAllListeners(MainGUI.textEditorPanel);
				}
				if (MainGUI.textEditorPanel == null || forceRestart) {
					if(MainGUI.textEditorPanel != null) {
						try {
							MainGUI.textEditorPanel.finalize();
						} catch (Throwable e) {
							logger.warn("Can't finalize before to start text editor");
						}
					}
					SoundsManagerExtended.playSound(SoundsConfigurator.SOUND_POOL_SHOT, null);
					MainGUI.textEditorPanel = new TextEditor(mainAppReference, MainGUI.currentConfiguration, ()-> {return isTextEditorActive(true);});
				}
				SwingUtilities.invokeLater(new Runnable() {
					@Override
					public void run() {
						replaceMainPanel(MainGUI.textEditorPanel);
						MainGUI.textEditorPanel.initGuiFromConfig(true, true);
					}
				});

				mainAppReference.getMainFrame().setCursor(GuiUtilsExtended.CURSOR_DEFAULT);
				MainGUI.currentConfiguration.getGenOpt().setLastPanelOpened(TextEditor.class);
				MainGUI.currentConfiguration.writeSingleValue(INItializer.GEN_OPT, "lastPanelOpened", TextEditor.class.getCanonicalName());
			}
		});
	}

	public synchronized void openFilesInTextEditor(File[] filesToLoad, Runnable postOpenAction) {

		if(!MainGUI.mainGuiUtils.isTextEditorActive(false)) {
			MainGUI.mainGuiUtils.startTextEditor(MainGUI.textEditorPanel == null);
		}

		whenTextEditorLoaded(()->{
			MainGUI.textEditorPanel.getCurrentTabEditor().loadFiles(filesToLoad);

			SwingUtilities.invokeLater(()->{
				Runnable action = postOpenAction != null ? postOpenAction : () -> {};
				action.run();
			});
		});
	}

	public void openQuickSearchIntoWorkspace() {

		SwingUtilities.invokeLater(()->{
			// the dialog needs the configuration of the text editor: it is started first when it is not loaded yet
			if(MainGUI.textEditorPanel == null)
				startTextEditor(false);
			whenTextEditorLoaded(this::showQuickSearchDialog);
		});
	}

	private void showQuickSearchDialog() {
		FileNameSearchDialog dialog = new FileNameSearchDialog(
				MainGUI.mainAPP.getMainFrame(),
				MainGUI.textEditorPanel.currentConfiguration);
		dialog.setTitle("Search files by name - " + GeneralConfig.APPLICATION_NAME);
		dialog.setDoubleClickItemAction((file) ->{
			MainGUI.mainGuiUtils.openFilesInTextEditor(new File[] {file}, null);
		});

		dialog.setLocationRelativeTo(mainAppReference.getMainFrame());
		dialog.setVisible(true);
	}

	public JPanel getMainPanel() {
		return (JPanel) mainAppReference.getMainFrame().getContentPane();
	}

	public void replaceMainPanel(JPanel newMainPanel) {
		JPanel contentPane = getMainPanel();
		contentPane.removeAll();
    	contentPane.add(newMainPanel);
    	contentPane.revalidate();
    	contentPane.repaint();

    	// ENABLE/DISABLE TOP RIGH TOGGLES AND RESIZE CUSTOMIZED FOR PANEL
    	if(newMainPanel instanceof TextEditor) {
    		((TextEditor)newMainPanel).textEditorUtils.setupTogglesOnMainMenu(true);
    		mainAppReference.resizeMainFrameDefaults();

    	} else if(newMainPanel instanceof CrypterPanel) {
    		mainAppReference.setTopRightTogglesEnabled(false);
    		mainAppReference.resizeMainFrameDefaults();

    	} else {
    		mainAppReference.setTopRightTogglesEnabled(false);
    	}
	}

	public static Runnable tempDecryptedEraser() {
		return new Runnable() {

			@Override
			public void run() {
				File[] decryptedList = GeneralConfig.TEMP_DECRIPTED_ROOT.listFiles();
				if (decryptedList!= null && decryptedList.length!=0) {
					// while there are temp decripted delete them
					for (File temp : decryptedList) {
						logger.info("Deleting current temp file: " + temp);
						FileUtils.deleteQuietly(temp);
					}
				} else {
					logger.info("Nothing to delete!");
				}
				// now delete temp folder, and retry if something has not been deleted
				FileWorker.deleteDirContentInclRoot(GeneralConfig.TEMP_DECRIPTED_ROOT);
			}
		};
	}

	public static Runnable tempFilesEraser() {
		return new Runnable() {

			@Override
			public void run() {
				File[] tempFilesList = GeneralConfig.TEMP_DIRECTORY_FILE.listFiles();
				if (tempFilesList!= null && tempFilesList.length!=0) {
					// while there are temp decripted delete them
					for (File temp : tempFilesList) {
						logger.info("Deleting current temp file: " + temp);
						FileUtils.deleteQuietly(temp);
					}
				} else {
					logger.info("Nothing to delete!");
				}
				// now delete temp folder, and retry if something has not been deleted
				FileWorker.deleteDirContentRecursive(GeneralConfig.TEMP_DIRECTORY_FILE);
			}
		};
	}

	/**
	 * Use this to retrieve all panels thare are restartable using the method
	 * ResetPanel(String className) -> just use a class name from the given arrayList or ALL
	 * the reset all panels
	 * @return
	 */
	@Deprecated
	public static ArrayList<String> getResettablePanels() {
		ArrayList<String> resettablePanels = new ArrayList<String>();
		resettablePanels.add(TextEditor.class.getSimpleName());
		resettablePanels.add(CrypterPanel.class.getSimpleName());
		resettablePanels.add(ConfigurationManagerPanel.class.getSimpleName());
		return resettablePanels;
	}

	public void removeAllListeners(Component target) {
		if(target == null) {
			return;
		}
		ComponentListener[] listeners = target.getComponentListeners();
		for(ComponentListener listener : listeners) {
			target.removeComponentListener(listener);
		}

	}

	public void resetMainAppCursor() {
		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				mainAppReference.getMainFrame().setCursor(GuiUtilsExtended.CURSOR_DEFAULT);
			}
		});
	}

	public void refreshGUIlaf() {
		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				boolean isNimbus = GUIStyelSettingsExtended.isNimbus(MainGUI.currentConfiguration.getGuiOpt().getPreferredStyle());
				boolean isDarkNimbus = MainGUI.currentConfiguration.getGuiOpt().isDarkGuiNimbus();

				if(isNimbus) {
					if (isDarkNimbus) {
						GUIStyelSettingsExtended.setDarkNimbus(MainGUI.currentConfiguration.getGuiOpt().nimbusSize);
					}else {
						GUIStyelSettingsExtended.setLightNimbus(MainGUI.currentConfiguration.getGuiOpt().nimbusSize);
					}
				}else {
					GUIStyelSettingsExtended.setStyle(MainGUI.currentConfiguration.getGuiOpt().getPreferredStyle(), MainGUI.currentConfiguration.getGuiOpt().nimbusSize);
				}

				GUIStyelSettingsExtended.updateAllWindowsLaf();
			}
		});
	}

	public void removeKeyListeners(Component target) {
		if(target == null) {
			return;
		}
		KeyListener[] listeners = target.getKeyListeners();
		for(KeyListener listener : listeners) {
			target.removeKeyListener(listener);
		}
	}

	public void removeMouseListeners(Component target) {
		if(target == null) {
			return;
		}
		MouseListener[] listeners = target.getMouseListeners();
		for(MouseListener listener : listeners) {
			target.removeMouseListener(listener);
		}
	}

	public void removeMouseWheelListeners(Component target) {
		if(target == null) {
			return;
		}
		MouseWheelListener[] listeners = target.getMouseWheelListeners();
		for(MouseWheelListener listener : listeners) {
			target.removeMouseWheelListener(listener);
		}
	}

	public static void askNameAtStartIfNotDefined(JFrame parent) {
		INItializer currentConfiguration = MainGUI.getCurrentConfInterface().getInitializer();
		GenericOption genOpt = currentConfiguration.getGenOpt();
		if (genOpt.getUserName().equals("") || genOpt.getUserName().length() > 20) {
			logger.info("Current user input initialization: void user or lenght>20 detected!");
			genOpt.setUserName(askUsername(parent));
			currentConfiguration.writeSingleValue(INItializer.GEN_OPT, "userName", genOpt.getUserName());
			logger.info("Current userName: " + genOpt.getUserName());
		}
	}

	public static void welcomeMethodFirstTime() {

		EOL.defaultEol = EOL.getOsBasedEOL();
		MainGUI.currentConfiguration.getTextEditorOpt().setEol(EOL.defaultEol);

		GuiUtilsExtended.launchThreadSafeSwing(new Runnable() {
			@Override
			public void run() {

				// ASK FOR USERNAME IF NULL OR FIRST TIME
				INItializer currentConfiguration = MainGUI.getCurrentConfInterface().getInitializer();
				GenericOption genOpt = currentConfiguration.getGenOpt();
				if (genOpt.isFirstAccess()) {
					try {
						Thread.sleep(1400);
					} catch (InterruptedException e) {
						e.printStackTrace();
					}

					String msg = "<html>Hi " + genOpt.getUserName() + ", and welcome to " + GeneralConfig.APPLICATION_NAME
							+ "!<br/>I suggest you to take a look to documentation before to start, do you want to open it now?</html>";
					if (dialogHelper.showYNDialog(msg, "Welcome to " + GeneralConfig.APPLICATION_NAME, JOptionHelperExtended.QUESTION)) {
						MainGUI.mainAPP.windowCreator.newTutorialFrame(true);
					}
				}
				currentConfiguration.writeSingleValue(INItializer.GEN_OPT, "firstAccess", false);

			}
		});
	}

	public static String askUsername(JFrame parent) {
		INItializer currentConfiguration = MainGUI.getCurrentConfInterface().getInitializer();
		boolean end=false;
		String input="";
		do {
			input = new JOptionHelperExtended(parent).askForStringNullable("Please insert your name:", "Hi, what's your name? :)", "", new Object[]{"Confirm"});

			if (input != null && (input.equals("") || input.length() > 26)) {
				MainGUI.dialogHelper.warn(I18n.t("app.username_must_be_between_1_26"), "UserName length Error");
				logger.error("Error in user input, redo.");
			} else {
				input = (input == null) ? "U-Sir" : input;
				currentConfiguration.writeSingleValue(INItializer.GEN_OPT, "userName", input);
				currentConfiguration.getGenOpt().setUserName(input);
				end = true;
			}
		} while (!end);
		logger.info("Name selected and saved username: "+input);
		return input;
	}

	/** A tab without file and without text is the empty one every new editor starts with: it is not work to keep */
	private static boolean hasText(TabTextEditorObject tab) {
		return tab.textArea != null && !tab.textArea.getText().isEmpty();
	}

	/** True when the File Editor is not in view and still holds work (unsaved files, or text in an untitled tab) that blocks its cleanup */
	public boolean isTextEditorKeptForWork() {
		return MainGUI.textEditorPanel != null && !isTextEditorActive(false) && !isAllSavedInTextEditor();
	}

	public boolean isAllSavedInTextEditor() {
		if (MainGUI.textEditorPanel == null || MainGUI.textEditorPanel.getCurrentTabEditor() == null) {
			return true;
		}

		CustomTabbedEditor currentTabEditor = MainGUI.textEditorPanel.getCurrentTabEditor();

		boolean thereAreUnsaved;
		boolean atLeastOneTemp;

		thereAreUnsaved = false;
		atLeastOneTemp = false;
		for (TabTextEditorObject tabElement : allTabs()) {
			if (tabElement.unsaved) {
				thereAreUnsaved = true;
			}
			if (tabElement.loadedFile == null && hasText(tabElement)) {
				atLeastOneTemp = true;
			}
		}

		return !(thereAreUnsaved || atLeastOneTemp);
	}

	/**
	 * Check if panels that are currently loaded (!= null) can be de-referenced (if nothing to save is found, or no file to crypt currently loaded)
	 */
	public Boolean deReferenceUnusedPanels() {

		if(!MainGuiUtils.askUnsavedTextFiles())
			// If user presses cancel button do nothing
			return null;

		Boolean somethingCleaned = Boolean.FALSE;

		if(MainGUI.configManagerPanel != null && !isConfManagerActive(false)) {
			MainGUI.configManagerPanel = null;
			somethingCleaned = Boolean.TRUE;
		}

		if(MainGUI.crypterPanel != null && !isCrypterActive(false) && MainGUI.crypterPanel.panelVDragNDropPane.getAllNodes().length == 0) {
			try {
				MainGUI.crypterPanel.finalize();
			} catch (Throwable e) {
				logger.warn("Cannot finalize crypter panel", e);
			}
			MainGUI.crypterPanel = null;
			somethingCleaned = Boolean.TRUE;
		}

		if(MainGUI.textEditorPanel != null && !isTextEditorActive(false) && isAllSavedInTextEditor()) {
			try {
				MainGUI.textEditorPanel.finalize();
			} catch (Throwable e) {
				logger.warn("Cannot finalize text editor panel", e);
			}
			MainGUI.textEditorPanel = null;
			somethingCleaned = Boolean.TRUE;
		}

		return somethingCleaned;
	}

	/** Highest JVM (included) on which the plugins based on native libraries (hardware info...) are enabled: 21 is the last supported */
	private static final String MIN_JVM_LIMIT = "21.99.0";

	public static boolean checkJavaVersionMaxCompatibility() {
		MainGUI.currentJvmVersion = System.getProperty("java.version");

		String tempCompareJvmCurrent = StringWorker.keepOnlyDotsAndDigits(MainGUI.currentJvmVersion);
		// installations updated from old versions keep an old limit (1.9.0) in their mappings file: never go below the supported range (8..21)
		String limit = GeneralConfig.MAX_JVM_COMPLETE_COMPATIBILITY;
		try {
			if (limit == null || StringWorker.compareVersions(limit, MIN_JVM_LIMIT) < 0) {
				limit = MIN_JVM_LIMIT;
			}
		} catch (IllegalArgumentException e) {
			limit = MIN_JVM_LIMIT;
		}
		int compareRes = StringWorker.compareVersions(tempCompareJvmCurrent, limit);

		return compareRes != 1;
	}

	/**
	 * return false if not exit, true if has to exit;
	 * @return
	 */
	/** The tabs of every panel of the file editor (a second panel can be open beside the first) */
	private static List<TabTextEditorObject> allTabs() {
		List<TabTextEditorObject> all = new ArrayList<>();
		for (CustomTabbedEditor panel : MainGUI.textEditorPanel.tabbedEditorsList) {
			all.addAll(panel.loadedList.getList());
		}
		return all;
	}

	public static boolean askUnsavedTextFiles() {

		TextEditor initTxtWriter = MainGUI.textEditorPanel;
		if (initTxtWriter == null || initTxtWriter.getCurrentTabEditor() == null) {
			return true;
		}

		TextEditorOption txtOpt = MainGUI.currentConfiguration.getTextEditorOpt();

		CustomTabbedEditor currentTabEditor = initTxtWriter.getCurrentTabEditor();

		// integrated viewers (image studio...) with edits not saved: they ask by themselves
		for (TabTextEditorObject viewerTab : allTabs()) {
			if (viewerTab.isEmbeddedViewer() && viewerTab.viewer.isModified() && !viewerTab.viewer.confirmClose(currentTabEditor.mainTabList)) {
				return false;
			}
		}

		boolean askCondition = false;
		boolean atLeastOneTemp = false;
		List<File> tempFiles = new ArrayList<>();

		for (TabTextEditorObject tabElement : allTabs()) {
			if (tabElement.unsaved) {
				askCondition =
						askCondition ||
						tabElement.loadedFile != null ||
						(tabElement.tempFile != null &&	!txtOpt.isAutosaveTempFiles());
			}
			if (tabElement.loadedFile == null) {
				atLeastOneTemp = true;
				try {
					if(txtOpt.autosaveTempFiles && tabElement.unsaved) {
						File temp = tabElement.saveTempFile();
						tempFiles.add(temp);
						logger.debug("Temp file saved: " + temp);
					}
				} catch (IOException e) {
					logger.error("can't add to tempFiles : " + tabElement.tempFile, e);
				}
			}
		}

		Boolean choiceY = dialogHelper.askYorNPrecond(
				"Files unsaved in textEditor",
				"There are some unsaved files in file Editor, do you want to save them?",
				MainGUI.mainAPP.getMainFrame(),
				askCondition
		);

		if(choiceY == null) {
			// cancel -> don't exit
			return false;

		}else if(choiceY) {
			try {
				for (CustomTabbedEditor panel : MainGUI.textEditorPanel.tabbedEditorsList) {
					panel.saveAllUnsavedExisting();
				}
			} catch (IOException e) {
				logger.error("", e);
				if(!MainGUI.dialogHelper.yesOrNo(I18n.t("app.oooops_an_error_occurred_continue_anyway"))) {
					MainGUI.dialogHelper.error(I18n.t("app.procedure_aborted"), I18n.t("app.procedure_aborted"));
					MainGUI.mntmTextEditor.doClick();
					return false; // no -> don't exit after error
				}
			}
			if(atLeastOneTemp) {
				MainGUI.mntmTextEditor.doClick();
				for(TabTextEditorObject tabElement : allTabs()) {
					if(tabElement.unsaved && tabElement.loadedFile == null) {
						for (CustomTabbedEditor panel : MainGUI.textEditorPanel.tabbedEditorsList) {
							if (panel.loadedList.getList().contains(tabElement)) {
								MainGUI.textEditorPanel.currentTabbedEditorSelected = MainGUI.textEditorPanel.tabbedEditorsList.indexOf(panel);
								panel.mainTabList.setSelectedComponent(tabElement.currentScrollPane);
							}
						}
						MainGUI.textEditorPanel.subHeaderPanel.btnSaveTextFile.requestFocus();
						return false; // don't exit
					}
				}
			}
			return true;

		}else {

			MainGUI.currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "loadedTempFilesAtStart",
					MainGUI.currentConfiguration.listToString(FileVarious.filesToPathList(tempFiles)));

			return true;
		}
	}
}
