package maingUI;

import various.common.light.utility.OwnJava;
import various.common.light.i18n.I18n;
import java.awt.Window;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import javax.swing.JFrame;

import org.apache.log4j.Level;

import gui.commons.dialogutils.JOptionHelperExtended;
import gui.texteditor.commons.om.TabTextEditorObject;
import gui.texteditor.commons.tabbededitor.CustomTabbedEditor;
import gui.texteditor.commons.utils.panels.ClipboardPanel;
import gui.texteditor.commons.utils.panels.arch.PanelType;
import hw.commons.main.HwInfoFrame;
import initializer.configs.impl.INItializer;
import main.MainStandAloneUpdater;
import mainlauncher.ScreepTLauncher;
import network.main.NetInfoFrame;
import os.commons.om.OSinfo;
import os.commons.utils.SysUtils;
import resources.GeneralConfig;
import screept.general.utils.AdminStarter;
import screept.general.utils.EmergencyKillHook;
import screept.general.utils.LauncherIniOptions;
import screept.general.utils.ScreepTLoggerUtils;
import screept.gui.frames.RestartLauncherDialog;
import screept.gui.panels.CrypterPanel;
import screept.gui.panels.TextEditor;
import updater.module.plugins.PluginManager;
import various.common.light.files.CustomFileFilters;
import various.common.light.files.FileVarious;
import various.common.light.files.FileWorker;
import various.common.light.files.ZipWorker;
import various.common.light.utility.log.SafeLogger;

public class MainGuiManager {

	// MainGuiManager logger
	static SafeLogger logger = new SafeLogger(MainGuiManager.class);

	private static String nativeLauncherPath = new OSinfo().isWindows()
			? ScreepTLauncher.BATCH_LAUNCHER_NAME
			: ScreepTLauncher.BASH_LAUNCHER_NAME;

	private static final String LAUNCHER_JAR = "ScreepT_Launcher.jar";

	MainGuiUtils mainGuiUtils;

	private final AppContext ctx;

	public MainGuiManager(MainGuiUtils mainGuiUtils) {
		this(mainGuiUtils, AppContext.live());
	}

	/** With an explicit application context (tests can pass a fake) */
	public MainGuiManager(MainGuiUtils mainGuiUtils, AppContext ctx) {
		this.mainGuiUtils = mainGuiUtils;
		this.ctx = ctx;
	}

	public static void restartApplication(boolean administrator) {

		// the administrator prompt is of Windows only: elsewhere (shortcut, options) it is a normal restart
		final boolean asAdmin = administrator && SysUtils.getOsInfoLazy().isWindows();

		// Updates or plugins waiting for a restart keep their own procedure: no question about the launcher in that case
		boolean pendingChanges = hasPendingUpdatesOrPlugins();
		Boolean launcherHidden = pendingChanges ? null : LauncherIniOptions.isLauncherHidden();
		boolean viaLauncher = false;
		boolean launcherByDefault = false;
		boolean launcherOnce = false;

		if (launcherHidden != null && launcherHidden.booleanValue()) {
			// "Hide launcher at start" is on: ask if the launcher must be shown on this restart
			RestartLauncherDialog.Result answer = RestartLauncherDialog.ask(AppContext.live().frame(), asAdmin);
			if (answer.choice == RestartLauncherDialog.Choice.CANCEL) {
				return;
			}
			viaLauncher = answer.choice == RestartLauncherDialog.Choice.LAUNCHER;
			if (viaLauncher) {
				// "Keep as default" writes "hide launcher" = false in the launcher ini (as Generic Options does),
				// otherwise the launcher is asked to show itself just for the next start
				launcherByDefault = answer.keepAsDefault;
				launcherOnce = !answer.keepAsDefault;
			}
		} else {
			if(!MainGUI.dialogHelper.yesOrNo(I18n.fmt(asAdmin ? "launcher.as_administrator" : "launcher.restart", GeneralConfig.APPLICATION_SHORT_NAME) + " ?")) {
				return;
			}
			// launcher not hidden by configuration: the restart goes through it, without further questions
			viaLauncher = launcherHidden != null;
		}

		try {
			File launcherNativeFile = new File(nativeLauncherPath);
			if (launcherNativeFile.exists()) {

				// as administrator: ScreepT.bat if present (the exe can be blocked on company PCs); checked before closing anything
				File adminStarter = asAdmin ? AdminStarter.chooseStarter() : null;
				if (asAdmin && adminStarter == null) {
					String errorMsg = I18n.t("app.cannot_restart_as_administrator_neither_scre");
					MainGUI.dialogHelper.error(errorMsg);
					logger.error(errorMsg);
					return;
				}

				logger.info("Restart requested: restarting application...");

				if (!closeApplication(999)) {
					logger.info("Restart cancelled: the user wants to stay");
					return;
				}
				if (launcherByDefault) {
					LauncherIniOptions.setLauncherHidden(false);
				} else if (launcherOnce) {
					LauncherIniOptions.setShowLauncherOnce(true);
				}

				// If there are updates to install then restart has already been triggered
				if(MainGuiGeneralAppStarter.updatesManager.updatesReadyToInstall.get() && MainGUI.updatesDownloaded != null)
					System.exit(0);

				Start first = asAdmin ? () -> AdminStarter.startAsAdministrator(adminStarter)
						: viaLauncher ? MainGuiManager::startThroughStarter : () -> launchScript(nativeLauncherPath);
				if (!startWithOneOf(first, MainGuiManager::startLauncherJar)) {
					MainGUI.dialogHelper.error(I18n.fmt("launcher.cannot_start_application", LAUNCHER_JAR));
				}

				logger.info("\n [RESTART REQUESTED - adminMode="+asAdmin+" - launcher="+viaLauncher+"] \n\n" + ScreepTLoggerUtils.getExitString(GeneralConfig.APPLICATION_NAME, true));

				System.exit(0);

			} else {
				String errorMsg = I18n.t("mgr.cannot_restart") + GeneralConfig.APPLICATION_NAME + I18n.t("mgr.native_launcher_not_found");
				MainGUI.dialogHelper.error(errorMsg);
				logger.error(errorMsg);
			}
		} catch (Exception e) {
			logger.error("Cannot restart application: an error occurred", e);
		}
	}

	/** True when updates are waiting to be installed or plugins to be installed/updated/removed at the next start */
	private static boolean hasPendingUpdatesOrPlugins() {
		try {
			boolean updates = MainGuiGeneralAppStarter.updatesManager != null
					&& MainGuiGeneralAppStarter.updatesManager.updatesReadyToInstall.get()
					&& MainGUI.updatesDownloaded != null;
			ArrayList<String> toDelete = PluginManager.installedPluginProperties.getStringList(PluginManager.installedPluginPendingDeleteListKey, ";");
			ArrayList<String> toUpdate = PluginManager.installedPluginProperties.getStringList(PluginManager.installedPluginPendingUpdateListKey, ";");
			return updates
					|| (toDelete != null && !toDelete.isEmpty())
					|| (toUpdate != null && !toUpdate.isEmpty())
					|| !PluginManager.pluginsFreshlyInstalled.isEmpty();
		} catch (Throwable t) {
			// in doubt the restart keeps its usual procedure
			return true;
		}
	}

	/** A way to start ScreepT again; it throws when the system refuses it (a company PC can forbid PowerShell, scripts or programs) */
	interface Start {
		void run() throws java.io.IOException;
	}

	/** Everything is closed by now: without another way the user would stay with a window that only looks alive. @return false if none worked */
	static boolean startWithOneOf(Start... ways) {
		for (Start way : ways) {
			try {
				way.run();
				return true;
			} catch (Exception e) {
				logger.error("ScreepT could not be started this way", e);
			}
		}
		return false;
	}

	private static void launchScript(String path) throws java.io.IOException {
		if (SysUtils.launchBatchOrBash(path, false) == null) {
			throw new java.io.IOException("Cannot run " + path);
		}
	}

	/** Starts ScreepT again through its starter (ScreepT.bat / ScreepT.sh), so the launcher decides what to show */
	private static void startThroughStarter() throws java.io.IOException {
		if (new OSinfo().isWindows()) {
			File starter = AdminStarter.chooseStarter();
			if (starter != null) {
				AdminStarter.startNormally(starter);
				return;
			}
		} else {
			File shellStarter = new File(GeneralConfig.MAIN_APP_PARENT_DIR, "ScreepT.sh");
			if (shellStarter.isFile()) {
				launchScript(shellStarter.getAbsolutePath());
				return;
			}
		}
		startLauncherJar();
	}

	public void exportLogs() {
		logger.debug(" => User started logs exporting procedure.");
		boolean choice = true;
		if(MainGuiGeneralAppStarter.LOG_LEVEL_AT_START.equals(Level.OFF)) {
			String msg =  I18n.t("mgr.logger_is_disabled_you_won_t");
			choice = MainGUI.dialogHelper.yesOrNo(msg, I18n.t("mgr.export_logs_even_if_disabled"));
		}

		if (choice) {

			// show input dialog to select the file(gives null in case of no file selected)
			File selected = MainGUI.fileLogWriteDialog(ctx.frame());
			if (selected != null) {
				logger.info("\n\n##################################################\n\n" + new Date().toString()
				 		+ "\n\nBuild N°: " + GeneralConfig.BUILD_INCREMENTAL_NUMBER + "\n\n"
						+ "Build HASH: " + GeneralConfig.BUILD_COMMIT_HASH + "\n\n"
						+ "\n\n" + GeneralConfig.APPLICATION_NAME + " EXPORT!\n\n"
						+ "##################################################\n\n");

				// Create unique temporary folder
				File tempFolder = FileVarious.uniqueJavaObjFile(new File(GeneralConfig.TEMP_DIRECTORY + "LOG_EXPORT_TEMP"));
				tempFolder.mkdir();

				// Copy logs into it
				File copiedMainLog = FileWorker.copyFileIntoDir(new File(GeneralConfig.LOG_PATH), tempFolder, true, GeneralConfig.TEMP_DIRECTORY);
				File copiedLauncherLog = FileWorker.copyFileIntoDir(new File(GeneralConfig.LOG_LAUNCHER_PATH), tempFolder, false, GeneralConfig.TEMP_DIRECTORY);
				for(File f : getUpdaterLogs())
					FileWorker.copyFileIntoDir(f, tempFolder, false, GeneralConfig.TEMP_DIRECTORY);

				// Create a zip of temp folder and put it into selected destination
				File zipped = ZipWorker.zipFolderToFile(tempFolder.getAbsolutePath(), selected, true, true);
				boolean copied = copiedMainLog != null && copiedLauncherLog != null;
				if (copied && zipped != null && zipped.exists()) {
					MainGUI.dialogHelper.info(I18n.t("crypter.file_correctly_saved_in") + zipped, I18n.t("mgr.log_file_exported"));
					logger.info("File :" + GeneralConfig.LOG_PATH + " Exported, exportFile: " + zipped);
				} else {
					MainGUI.dialogHelper.error(I18n.t("mgr.file_not_saved") + zipped +I18n.t("mgr.some_error_occurred"), (String)null);
					logger.error("File not saved, some error occurred :( ");
				}

				// Delete temporary folder
				FileWorker.deleteDirContentInclRoot(tempFolder);
			}
		}
	}

	public List<File> getUpdaterLogs() {
		File mainUpdaterLogs = new File(GeneralConfig.CURRENT_EXECUTION_DIR);
		File[] logs = mainUpdaterLogs.listFiles(CustomFileFilters.customTypeFilter(CustomFileFilters.FILE_ONLY, ".log", true));
		List<File> filtered = new ArrayList<>();
		if(logs != null) {
			for(File log : logs) {
				if(log.getName().contains(MainStandAloneUpdater.UPDATER_LOG_FILE_NAME))
					filtered.add(log);
			}
		}

		return filtered;
	}

	/**
	 * Close application doing a check and backup of all unsaved data.
	 * If exit code is 999 then all will be done without effectively exit the program, delegating the exit call to the invoker
	 * @param exitCode
	 * @return false when the user preferred to stay: nothing was closed
	 */
	public static boolean closeApplication(int exitCode) {

		logger.info("\n\n => Starting exit procedure...\n\n");

		INItializer currentConfiguration = AppContext.live().config();
		JFrame mainFrameScreept = AppContext.live().app().getMainFrame();

		// Remember general options
		// Window position
		currentConfiguration.writeSingleValue(INItializer.GEN_OPT, "lastKnownPositionX", String.valueOf(currentConfiguration.getGenOpt().getLastKnownPositionX()));
		currentConfiguration.writeSingleValue(INItializer.GEN_OPT, "lastKnownPositionY", String.valueOf(currentConfiguration.getGenOpt().getLastKnownPositionY()));

		// Remember splitPanel dividers position - TEXT Editor
		currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "dividerRightPanePosX", currentConfiguration.getTextEditorOpt().getDividerRightPanePosX());
		currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "dividerFileTreePosX", currentConfiguration.getTextEditorOpt().getDividerFileTreePosX());
		currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "dividerBottomPosRatio", String.valueOf(currentConfiguration.getTextEditorOpt().getDividerBottomPosRatio()));
		
//		DEFAULT_FILE_TREE_ANCESTOR_LEVEL
		GeneralConfig.resourcesFilePathsMappings.saveCommentedProperty("DEFAULT_FILE_TREE_ANCESTOR_LEVEL", String.valueOf(GeneralConfig.DEFAULT_FILE_TREE_ANCESTOR_LEVEL));

		// CHECK UNSAVED TEXT EDITOR FILES
		if(!UnsavedWorkGuard.askUnsavedTextFiles()) {
			mainFrameScreept.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
			mainFrameScreept.setAlwaysOnTop(false);
			return false;
		}

		if (staysForChangedTempFiles() || !gui.commons.frameutils.frame.ImageViewerFrame.confirmUnsavedImages()
				|| !gui.commons.office.OfficeViewer.confirmUnsavedTables()
				|| !gui.texteditor.commons.SchemeManagerGui.confirmUnsavedTheme()
				|| !gui.commons.frameutils.frame.arch.ParentFrame.confirmOpenFrames()
				|| !screept.gui.vault.VaultFrame.confirmUnsavedEntry()
				|| !screept.gui.chat.LinkChatFrame.confirmAppExit()) {
			mainFrameScreept.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
			mainFrameScreept.setAlwaysOnTop(false);
			return false;
		}

		// if controls are passed then start real application closing routine
		mainFrameScreept.setAlwaysOnTop(true);
		OpenTabsKeeper.finish();

		// the secure chats the user chose to keep are written (encrypted) before anything closes
		try {
			screept.gui.chat.LinkChatFrame.saveOnAppExit();
		} catch (RuntimeException e) {
			logger.error("Cannot save the secure chat", e);
		}

		MainGuiManager.closeOpenBlockingFrames();

		MainGUI.now = new Date();

	    // if autosave is on save before quit
	    if(currentConfiguration.getFileOpt().isFlagAutosave()) {
			try {
				currentConfiguration.writeCurrentConfigIniFile();
				logger.info(" => AUTOSAVE ON: file saved before exiting ["
						+ currentConfiguration.getIniFile().getFile().getAbsolutePath() + "]");
			} catch (Exception e) {
				logger.error("Exception happened!", e);
			}
		}else {
			logger.info("\n => Autosave OFF -> configuration saving skipped");
		}

	  	// the interactive shell setting is saved on exit also when autosave is off
	  	try {
	  		currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "shellInteractive",
	  				String.valueOf(currentConfiguration.getTextEditorOpt().isShellInteractive()));
	  	} catch (Exception e) {
	  		logger.error("Cannot save the shell interactive setting", e);
	  	}

	  	// SAVE CURRENTLY OPENED FILES reference only (in text-editor)
	  	MainGuiManager.backupOpenedFilesInConfig();

	  	MainGuiManager.runTempFilesErasers();
	  	CrashRecovery.finish();

		MainGUI.mainAppRunning = false;

		logger.info(ScreepTLoggerUtils.getExitString(GeneralConfig.APPLICATION_NAME, true));


		MainGuiGeneralAppStarter.deleteSignalFileForExternalJars();

		// Check and launch eventual pending updates
		MainGuiManager.checkUpdatesWaitingForInstall();

		boolean hasPendingPlugins = hasPendingPluginsToDelete(true) || !PluginManager.pluginsFreshlyInstalled.isEmpty();

		logger.info("Exit procedure completed succesfully, now software will shut down");

		if(hasPendingPlugins) {
			logger.info("Pending plugins to delete found, restarting from launcher...");
			restartFromLauncher();
		}

		if (hasPendingPlugins || exitCode != 999) {
			EmergencyKillHook.uninstall();
			System.exit(exitCode);
		}
		return true;
	}

	public static void killApplication(int exitCode) {
		logger.warn("\n\n => Starting kill procedure...\n\n");

		JFrame mainFrameScreept = AppContext.live().app().getMainFrame();

		if (mainFrameScreept != null) {
			// if controls are passed then start real application closing routine
			mainFrameScreept.setAlwaysOnTop(false);
		}

		MainGuiManager.closeOpenBlockingFrames();

		runTempFilesErasers();

		MainGUI.mainAppRunning = false;

		logger.info(ScreepTLoggerUtils.getExitString(GeneralConfig.APPLICATION_NAME, true));


		MainGuiGeneralAppStarter.deleteSignalFileForExternalJars();

		logger.info("Kill procedure completed succesfully, now software will shut down");

		System.exit(exitCode);
	}

	public static void runTempFilesErasers() {
	 	// START ERASING TEMP DECRYPTED IF THERE ARE SOME
	  	Thread tempEraser = new Thread(TempFilesCleanup.tempFilesEraser());
	  	tempEraser.start();

	  	// START ERASING CREEPT TEMP DECRYPTED IF THERE ARE SOME
	  	Thread tempCreeptEraser = new Thread(TempFilesCleanup.tempDecryptedEraser());
	  	tempCreeptEraser.start();

		String msg = I18n.t("mgr.deleting_temp_files_and_folders");

		try {
			logger.info(msg + "please wait!");
			tempEraser.join();
			tempCreeptEraser.join();
			logger.info(msg + "COMPLETED :)");

		} catch (InterruptedException e) {
			logger.error("Some error occurred deleting temporary Decrypted files");
		}
	}

	/** The list as it is written on disk: see {@link GeneralConfig#isTempDecrypted} */
	private static List<String> withoutDecrypted(List<String> paths) {
		List<String> toWrite = new ArrayList<String>(paths);
		toWrite.removeIf(path -> GeneralConfig.isTempDecrypted(new File(path)));
		return toWrite;
	}

	static void backupOpenedFilesInConfig() {

		TextEditor initTxtWriter = AppContext.live().textEditor();
		INItializer currentConfiguration = AppContext.live().config();

		if (initTxtWriter != null) {
			CustomTabbedEditor currentTabEditor = initTxtWriter.getCurrentTabEditor();

			// save list of non null and existing files in tabs
			currentConfiguration.getTextEditorOpt().getOpenedFileList().clear();
			// the files of the first panel, and apart the ones of the second panel (empty = only one panel)
			java.util.ArrayList<String> secondPanelFiles = new java.util.ArrayList<String>();
			for (int panelIndex = 0; panelIndex < initTxtWriter.tabbedEditorsList.size(); panelIndex++) {
				for (TabTextEditorObject currentObj : initTxtWriter.tabbedEditorsList.get(panelIndex).loadedList.getList()) {
					if (currentObj.loadedFile != null && currentObj.loadedFile.exists()) {
						(panelIndex == 0 ? currentConfiguration.getTextEditorOpt().getOpenedFileList() : secondPanelFiles)
								.add(currentObj.loadedFile.getAbsolutePath());
					}
				}
			}
			// files on a disk that is not back yet, or that did not open: they are tried again at the next start
			initTxtWriter.addKeptForLater(currentConfiguration.getTextEditorOpt().getOpenedFileList(), secondPanelFiles);
			currentConfiguration.getTextEditorOpt().setSecondPanelFileList(secondPanelFiles);
			currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "secondPanelFilesAtStart",
					currentConfiguration.listToString(withoutDecrypted(secondPanelFiles)));
			currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "loadedFilesAtStart",
					currentConfiguration.listToString(withoutDecrypted(currentConfiguration.getTextEditorOpt().getOpenedFileList())));

			// pinned tabs (only the ones with a file) come back pinned at the next start
			currentTabEditor.persistPinnedTabs();
			currentTabEditor.persistViewerTabs();

			initTxtWriter.updateOpenedFilesCaretPositionMap(true);

			// the tab in front in the first panel, if its file exists (the second panel opens its last one)
			TabTextEditorObject front = initTxtWriter.tabbedEditorsList.get(0).loadedTabObj;
			if (front != null && front.loadedFile != null
					&& currentConfiguration.getTextEditorOpt().openedFileList.contains(front.loadedFile.getAbsolutePath())) {
				if (!GeneralConfig.isTempDecrypted(front.loadedFile)) {
					currentConfiguration.getTextEditorOpt().setSelectedAtStart(front.loadedFile.getAbsolutePath()); // a full save writes this one
					currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "selectedFileAtStart", front.loadedFile.getAbsolutePath());
				}
			}

			// update clipboard if exists
			if(initTxtWriter != null && initTxtWriter.textEditorUtils.getTypeOfRightPanel().equals(PanelType.CLIPBOARD_PANEL)) {
				// save only current cause others are already saved once user selected items
				((ClipboardPanel)initTxtWriter.rightModulePanel).saveCurrClipboardSilent();
			}
		}

		logger.info("\n => Opened files in textEditor added to configuration");
	}

	/** The temporary decrypted files are wiped at the exit: whoever changed them can go back and encrypt or copy them. @return true to stay in ScreepT */
	static boolean staysForChangedTempFiles() {
		CrypterPanel crypter = AppContext.live().crypter();
		List<File> changed = crypter == null ? Collections.<File>emptyList() : crypter.tempDecrypted.changed();
		if (changed.isEmpty()) {
			return false;
		}
		StringBuilder names = new StringBuilder();
		for (File file : changed.subList(0, Math.min(changed.size(), 10))) {
			names.append("\n  - ").append(file.getName());
		}
		if (changed.size() > 10) {
			names.append("\n  ... +").append(changed.size() - 10);
		}
		if (!MainGUI.dialogHelper.yesOrNo(I18n.fmt("mgr.there_are_files_changed_after_decrypt", names), I18n.t("mgr.temp_files_changed_title"))) {
			return false;
		}
		MainMenuBar.mntmCreepter.doClick(0);
		for (File file : changed) {
			crypter.addNewSourceFile(file); // ready to be encrypted again
		}
		return true;
	}

	public static void closeOpenBlockingFrames(){
		logger.info("\n => Closing blocking frames");

		if(MainGuiGeneralAppStarter.hwInfoAvailable && HwInfoFrame.singletonInstance != null) {
			HwInfoFrame.singletonInstance.dispose();
		}

		if(NetInfoFrame.singletonInstance != null) {
			NetInfoFrame.singletonInstance.dispose();
		}

		if(AppContext.live().textEditor() != null && AppContext.live().textEditor().subHeaderPanel != null) {
			if(AppContext.live().textEditor().subHeaderPanel.propertiesFrame != null) {
				AppContext.live().textEditor().subHeaderPanel.propertiesFrame.dispose();
			}
		}

		logger.info("\n => Blocking frames closed");
	}

	public static void askForExit() {

		if(MainGUI.alreadyAskingForClose) {
			return;
		}

		MainGUI.alreadyAskingForClose = true;

		try {
			// null when ScreepT is not the program in front (exit asked from the tray icon)
			Window activeWindow = javax.swing.FocusManager.getCurrentManager().getActiveWindow();

			AppContext.live().app().getMainFrame().setVisible(true);
			MainGUI.dialogHelper.setParentComponent(AppContext.live().app().getMainFrame());
			if (MainGUI.dialogHelper.showYNDialog(I18n.t("mgr.really_want_to_exit"), I18n.t("mgr.exit_program"), JOptionHelperExtended.YES_OR_NO)) {
				AppContext.live().app().getMainFrame().setAlwaysOnTop(true);
				closeApplication(0);
			} else {
				AppContext.live().app().getMainFrame().setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
				if (activeWindow != null) {
					activeWindow.toFront();
					activeWindow.requestFocus();
				}
			}
		} finally {
			// otherwise after an error the application could not be closed any more
			MainGUI.alreadyAskingForClose = false;
		}
	}

	public static boolean hasPendingPluginsToDelete(boolean checkAlsoToUpdate) {
		ArrayList<String> strPluginFilesList = PluginManager.installedPluginProperties.getStringList(PluginManager.installedPluginPendingDeleteListKey, ";");
		boolean updatesOk = true;
		if (checkAlsoToUpdate) {
			ArrayList<String> strPluginUpdateList = PluginManager.installedPluginProperties.getStringList(PluginManager.installedPluginPendingUpdateListKey,";");
			updatesOk = strPluginUpdateList != null && !strPluginUpdateList.isEmpty();
		}
		return updatesOk || (strPluginFilesList != null && !strPluginFilesList.isEmpty());
	}

	public static void restartFromLauncher() {
		startWithOneOf(MainGuiManager::startLauncherJar);
	}

	private static void startLauncherJar() throws java.io.IOException {
		OwnJava.start("-Dsun.java2d.ddscale=false", "-Dsun.java2d.noddraw=true", "-Dsun.java2d.uiScale=1", "-Dfile.encoding=utf8", "-Xmx256m", "-Xms128m", "-jar",
				LAUNCHER_JAR);
		logger.info("ScreepT Launcher jar application launched!");
	}

	private static Process launcherSettingsProcess;

	/**
	 * Opens the launcher in "settings only" mode (it cannot start ScreepT): the launch options can be changed from the
	 * application, and apply from the next start. Only one such window at a time.
	 */
	public static void openLauncherSettings() {
		try {
			if (launcherSettingsProcess != null && launcherSettingsProcess.isAlive()) {
				logger.info("Launcher settings already open");
				return;
			}
			File launcherJar = new File("ScreepT_Launcher.jar");
			if (!launcherJar.isFile()) {
				javax.swing.JOptionPane.showMessageDialog(AppContext.live().frame(), "ScreepT_Launcher.jar was not found in the application folder.",
						I18n.t("app.launcher_settings"), javax.swing.JOptionPane.WARNING_MESSAGE);
				return;
			}
			boolean windows = File.separatorChar == '\\';
			String java = System.getProperty("java.home") + File.separator + "bin" + File.separator + (windows ? "javaw.exe" : "java");
			if (!new File(java).isFile()) {
				java = "java";
			}
			logger.info("Opening the launcher in settings-only mode ...");
			// the output of the launcher goes to a file: nobody reads the pipes of the child, and when they fill up (the launcher
			// writes a lot while it lists the Javas) the launcher freezes
			File log = new File(System.getProperty("java.io.tmpdir"), "screept_launcher_settings.log");
			ProcessBuilder builder = new ProcessBuilder(java, "-Dsun.java2d.ddscale=false", "-Dsun.java2d.noddraw=true", "-Dsun.java2d.uiScale=1",
					"-Dfile.encoding=utf8", "-Xmx256m", "-Xms128m", "-jar", launcherJar.getName(), "--settings-only");
			builder.redirectErrorStream(true);
			builder.redirectOutput(ProcessBuilder.Redirect.to(log));
			builder.redirectInput(ProcessBuilder.Redirect.from(new File(windows ? "NUL" : "/dev/null")));
			launcherSettingsProcess = builder.start();
		} catch (Exception e) {
			logger.error("Cannot open the launcher settings, an error occurred!", e);
		}
	}

	public static void checkUpdatesWaitingForInstall() {
		try {
			if (MainGuiGeneralAppStarter.updatesManager.updatesReadyToInstall.get()) {
				logger.info("Updates detected, starting updater jar application...");
				if(MainGUI.updatesDownloaded != null) {
					String updater = MainGUI.updatesDownloaded[0].getName();
					String folder = MainGUI.updatesDownloaded[1].getParentFile().getName() + File.separator + MainGUI.updatesDownloaded[1].getName();
					logger.info("Updating with the downloaded files: " + updater + ", " + folder + ", " + MainGUI.updatesDownloaded[2].getName());
					OwnJava.start("-jar", updater, updater, folder, MainGUI.updatesDownloaded[2].getName());
					logger.info("Updater jar application launched!");
				}else {
					logger.error("MainGUI.updatesDownloaded is null!");
				}
			}
		} catch (Exception e) {
			logger.error("Cannot start update procedure, an error occurred!", e);
		}
	}

}
