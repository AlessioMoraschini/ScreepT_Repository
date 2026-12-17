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

import gui.commons.dialogutils.JOptionHelperExtended;
import java.io.File;
import java.net.URL;
import resources.GeneralConfig;
import various.common.light.gui.LightLicenseViewer;
import various.common.light.gui.LightLicenseViewer.UserLicenseChoice;
import various.common.light.network.utils.DownloadUtils;
import various.common.light.utility.hash.ChecksumHasher;
import various.common.light.utility.hash.HashingFunction;
import various.common.light.i18n.I18n;
import java.awt.Frame;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeoutException;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import initializer.configs.impl.INItializer;
import updater.module.exception.UpdatesUnavailableException;
import various.common.light.gui.GuiUtils;
import various.common.light.om.exception.ProgressBarInterruptedException;
import various.common.light.utility.log.SafeLogger;

/**
 * Checks, downloads and announces application and plugin updates (and new license versions).
 */
public final class UpdateChecker {

	private static final SafeLogger logger = new SafeLogger(UpdateChecker.class);

	private static final java.util.concurrent.atomic.AtomicBoolean pluginUpdateCheckRunning = new java.util.concurrent.atomic.AtomicBoolean(false);

	/** Application state; package tests may swap it for a fake */
	static AppContext ctx = AppContext.live();

	/** Own dialogs: the silent check turns their advices off without muting the rest of the application */
	private static JOptionHelperExtended dialogs;

	private static synchronized JOptionHelperExtended dialogs() {
		if (dialogs == null) {
			dialogs = new JOptionHelperExtended(ctx.frame());
		}
		dialogs.setParentComponent(ctx.frame());
		return dialogs;
	}

	private UpdateChecker() {
	}

	/**
	 * Downloads the updates (or the clean copy of the same version) and asks to restart to install them
	 */
	private static void downloadUpdatesAndAskRestart() {
		try {
			MainGUI.updatesDownloaded = MainGuiGeneralAppStarter.updatesManager.downloadAndExtractUpdates();
			MainGuiGeneralAppStarter.updatesManager.updatesReadyToInstall.set(true);
			boolean restartNow = dialogs().yesOrNo(
					I18n.t("app.screept_must_be_restarted_to_begin"), "Restart required");

			if (restartNow) {
				MainGuiManager.closeApplication(0);
			} else {
				dialogs().info(I18n.t("app.updates_will_be_installed_when_you"), "Update will start at close");
			}

		} catch (Exception e1) {
			// Error during download/extraction or user killed process
			if (e1 instanceof ProgressBarInterruptedException) {
				dialogs().info(I18n.t("msg.process_killed"), I18n.t("msg.process_killed"));
				logger.info("User has killed process" + e1.toString());

			} else if(e1 instanceof TimeoutException) {
				String message = I18n.t("msg.server_unreachable");
				dialogs().error(message, I18n.t("common.an_error_occurred"));
				logger.error(message, e1);

			} else if(e1 instanceof UpdatesUnavailableException) {
				dialogs().warn(e1.getMessage(), "Updates not found. It's possibile that they're being upgraded, retry again later.");
				logger.error(e1.getMessage(), e1);

			} else {
				String msg = I18n.t("msg.cannot_download_updates");
				logger.error(msg, e1);
				dialogs().errorScroll(msg, I18n.t("msg.download_unzip_error"), e1);
			}
		}
	}

	/** Disables the automatic check for software updates at start (the user ticked "don't show this again") */
	private static void disableAutomaticUpdateCheck() {
		ctx.config().getGenOpt().setAutomaticUpdateOn(false);
		ctx.config().writeSingleValue(INItializer.GEN_OPT, "automaticUpdateOn", false);
		logger.info("Automatic check for software updates disabled by the user from the update dialog.");
	}

	/** Disables the automatic check for plugin updates at start (the user ticked "don't show this again") */
	private static void disableAutomaticPluginUpdateCheck() {
		ctx.config().getGenOpt().setAutomaticPluginUpdateOn(false);
		ctx.config().writeSingleValue(INItializer.GEN_OPT, "automaticPluginUpdateOn", false);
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
			int choice = javax.swing.JOptionPane.showConfirmDialog(ctx.frame(), panel, title, javax.swing.JOptionPane.YES_NO_OPTION, javax.swing.JOptionPane.QUESTION_MESSAGE);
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
								dialogs().info(I18n.t("app.all_plugins_up_to_date"), I18n.t("app.plugin_updates_title"));
							}
						} else {
							warnBlockedPluginUpdates(blocked);
						}
						return;
					}

					StringBuilder list = new StringBuilder();
					for (updater.module.plugins.PluginDTO plugin : updatable) {
						list.append("<li><b>").append(plugin.getName().replaceFirst("\\.[^.]+$", "")).append("</b>: ")
							.append(plugin.getInstalledVersion()).append(" &rarr; ").append(plugin.getLastVersion());
						String warnings = updater.module.plugins.PluginManager.warningsHtml(plugin, null);
						list.append(warnings.isEmpty() ? "" : "<br>" + warnings).append("</li>");
					}
					String message = I18n.fmt("app.plugin_updates_found_message", updatable.size(), list);
					boolean update;
					if (silent) {
						boolean[] answer = askWithDontShowAgain(message, I18n.t("app.plugin_updates_title"), I18n.t("app.dont_show_again_plugins"), I18n.t("app.dont_show_again_plugins_tip"));
						update = answer[0];
						if (answer[1]) {
							disableAutomaticPluginUpdateCheck();
						}
					} else {
						update = dialogs().yesOrNo(message, I18n.t("app.plugin_updates_title"));
					}

					if (update) {
						int prepared = MainGuiGeneralAppStarter.pluginManager.updateAll(updatable);
						logger.info(prepared + " plugin update(s) prepared, they are installed at next start.");
						if (prepared > 0 && dialogs().yesOrNo(I18n.fmt("app.plugins_ready_restart_message", prepared), I18n.t("app.plugin_updates_title"))) {
							MainGuiManager.restartApplication(false);
						}
					}
					if (!blocked.isEmpty()) {
						warnBlockedPluginUpdates(blocked);
					}
				} catch (Throwable e) {
					logger.warn("Cannot check the plugin updates", e);
					if (!silent) {
						dialogs().error(e instanceof updater.signing.UpdateSignatureException ? e.getMessage() : I18n.t("app.cannot_check_plugin_updates"), I18n.t("app.plugin_updates_title"));
					}
				} finally {
					pluginUpdateCheckRunning.set(false);
				}
			}
		});
	}

	public static Thread lookForUpdates(final boolean silent) {
		dialogs().setAdvicesEnabled(!silent);

		return new Thread(new Runnable() {

			@Override
			public void run() {
				Frame activeWindowBeforeUpdates = GuiUtils.getTopFrame();

				if (!ctx.app().isUpdating.get()) {
					ctx.app().isUpdating.set(true);
					ctx.app().menu.getMntmLookForUpdates().setEnabled(false);

					try {
						// Look for new versions...
						String newVersion = MainGuiGeneralAppStarter.updatesManager.lookForUpdates(silent);
						if (newVersion != null) {

							// If found ask to user what to do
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
								downloadUpdates = dialogs().yesOrNo(updateMessage, updateTitle);
							}
							if (downloadUpdates && checkNewLicense()) {
								downloadUpdatesAndAskRestart();
							} else {
								// User skipped updates pressing no or cancel
								logger.info("Update skipped, as requested from user.");
								MainGuiGeneralAppStarter.updatesManager.updatesReadyToInstall.set(false);
								ctx.frame().toFront();
							}
						} else {
							// If version == null means that sw is already updated
							if (MainGuiGeneralAppStarter.updatesManager.udpdatesReachable()) {
								logger.info("Nothing to download, current version is up to date :)");
								boolean reinstall = silent ? false : dialogs().yesOrNo(
										"<html>Nothing to download, current version is up to date :)<br><br>Do you want to reinstall it anyway from the server?<br>It replaces the application files with a clean copy, your settings and data are kept.</html>",
										"Already up to date");
								if (reinstall && checkNewLicense()) {
									logger.info("User asked to reinstall the current version from the server.");
									downloadUpdatesAndAskRestart();
								}
							}else {
								logger.error("Cannot retrieve remote update data, server is unreachable.");
								dialogs().error(I18n.t("app.cannot_retrieve_remote_update_data_server"), "Connection error");
							}
						}
					} catch (Exception e2) {
						// " main types of error: user killed process or general error during process
						if (e2 instanceof ProgressBarInterruptedException) {
							dialogs().info(I18n.t("msg.process_killed"), I18n.t("msg.process_killed"));
							logger.info("User has killed process" + e2.toString());

						} else if(e2 instanceof TimeoutException) {
							String message = I18n.t("msg.server_unreachable");
							dialogs().error(message, I18n.t("common.an_error_occurred"));
							logger.error(message, e2);

						} else if(e2 instanceof updater.signing.UpdateSignatureException) {
							dialogs().error(e2.getMessage(), I18n.t("sec.title"));
							logger.error(e2.getMessage(), e2);

						} else if(e2 instanceof UpdatesUnavailableException) {
							dialogs().warn(e2.getMessage(), "An error occurred");
							logger.error(e2.getMessage(), e2);

						} else {
							dialogs().error(I18n.t("app.cannot_read_updates_an_error_occurred"), "An error occurred!");
							logger.error("Cannot read updates, an error occurred :(", e2);
						}
					} catch (Throwable fatal) {
						// an Error (missing class, out of memory...) used to kill this thread and leave the menu item disabled for good
						logger.error("Unexpected failure while looking for updates", fatal);
					} finally {
						dialogs().setAdvicesEnabled(true);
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
		ctx.app().isUpdating.set(false);
		Runnable reset = () -> {
			ctx.frame().setEnabled(true);
			ctx.app().menu.getMntmLookForUpdates().setEnabled(true);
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
		dialogs().showTypedOKDialog(I18n.fmt("app.plugin_updates_blocked_message", list, I18n.t("app.help"), updater.module.plugins.PluginManager.updateMenuName()),
				I18n.t("app.plugin_updates_title"), javax.swing.JOptionPane.WARNING_MESSAGE);
	}

	public static boolean checkNewLicense() {

		try {
			File newLicense = DownloadUtils.downloadFile(false, new URL(GeneralConfig.WEB_UPDATES_LICENSE_URL), GeneralConfig.TEMP_DIRECTORY+"tempNewLicense.html", null);

			// nothing from the server is shown in our window unless the author signed it
			MainGuiGeneralAppStarter.updatesManager.requireSignedLicense(newLicense);
			if (!ChecksumHasher.equalsFilesChecksum(newLicense, GeneralConfig.LICENSE_FILE, HashingFunction.SHA512)) {
				LightLicenseViewer licenseViewer = ctx.app().windowCreator.newLicenseFrame(newLicense, true, false, new boolean[] {true, false, false});
				return UserLicenseChoice.ACCEPTED.equals(licenseViewer.userChoice);
			} else {
				return true;
			}
		} catch (updater.signing.UpdateSignatureException e) {
			logger.error("The license offered by the server is not the signed one", e);
			dialogs().error(e.getMessage(), I18n.t("sec.title"));
			return false;
		} catch (Throwable e) {
			logger.error("An error occurred while checking the license, the update is not started", e);
			dialogs().error(I18n.t("msg.cannot_download_updates"), I18n.t("sec.title"));
			return false;
		}
	}
}
