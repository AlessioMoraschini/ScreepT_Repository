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
package mainlauncher;

import various.common.light.i18n.I18n;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.apache.log4j.PropertyConfigurator;

import os.commons.om.OSinfo;
import os.commons.utils.SysUtils;
import resources.GeneralConfig;
import various.common.light.gui.WindowIcons;
import resources.ImagesPathConfigurator;
import screept.launcher.gui.panels.CustomizeParametersPanel;
import screept.launcher.gui.panels.DependenciesManagerPanel;
import screept.launcher.gui.panels.LauncherMainPanel;
import screept.launcher.gui.utils.LauncherLoggerUtils;
import screept.launcher.utils.CommandsAssembler;
import screept.launcher.utils.IniFileManager;
import screept.launcher.utils.JvmHelper;
import screept.launcher.utils.om.DependencyLocalPath;
import screept.launcher.utils.om.DependencyModel;
import screept.launcher.utils.om.JvmArgumentsDTO;
import updater.module.plugins.PluginDTO;
import updater.module.plugins.PluginManager;
import various.common.light.files.FileVarious;
import various.common.light.files.FileWorker;
import various.common.light.files.InstanceSignal;
import various.common.light.gui.GuiUtils;
import screept.launcher.gui.utils.LauncherTheme;
import various.common.light.gui.LightLicenseViewer;
import various.common.light.gui.LightLicenseViewer.UserLicenseChoice;
import various.common.light.gui.UpdateProgressPanel;
import various.common.light.gui.dialogs.msg.JOptionHelper;
import various.common.light.utility.log.SafeLogger;
import various.common.light.utility.properties.PropertiesManager;
import various.common.light.utility.string.StringWorker;

/**
 *
 * @author Alessio Moraschini
 *
 *         This class represents a custom installer/launcher written in java,
 *         that runs specific OS commands to set dependencies, JVM version,
 *         path, and other options before to start a jar containing main APP.
 *
 *         To use this place the exported jar in same folder as main-jar
 *         application to run, including the given "LAUNCHER/" folder with
 *         sub-folders and files keeping names and structure.
 *
 *         => to run the application just customize GeneralConfig properties
 *         file with the name of main application jar.
 *
 *         => to customize launcher graphics just change the class of
 *         launcherMainFrame extending JFrame class with your own.
 *
 *         ENJOY :)
 *
 */
public class ScreepTLauncher {


	// ScreepTLauncher logger
	public static SafeLogger logger = new SafeLogger(ScreepTLauncher.class);

	// REGISTRY
	public static final String CMD_REGISTRY_ADD_OPEN_WITH = "--regAdd";
	public static final String CMD_REGISTRY_REMOVE_OPEN_WITH = "--regRemove";

	// Launcher files name
	public static final String BATCH_LAUNCHER_NAME = "LauncherBatch.bat";
	public static final String BASH_LAUNCHER_NAME = "./LauncherBash.sh";

	public static String generatedNativeLauncherPath = new OSinfo().isWindows() ? BATCH_LAUNCHER_NAME : BASH_LAUNCHER_NAME;

	public static String DEFAULT_INI_PATH;

	public static final String installedPluginPropsFileName = "Installed_plugins.properties";
	public static final String installedPluginPendingDeleteListKey = "PLUGINS_PENDING_DELETE_AT_START";
	public static PropertiesManager installedPluginProperties = new PropertiesManager(installedPluginPropsFileName);

	// jvm search fields default
	public static String JVM_ARGS;

	public static boolean ignoreWarnings = false;

	/** First argument that opens the launcher only to change its settings (from the application): no start of ScreepT */
	public static final String ARG_SETTINGS_ONLY = "--settings-only";
	/** True in "settings only" mode: the launcher cannot start ScreepT and leaves the running application alone */
	public static boolean settingsOnly = false;

	public static final String END_ARGS_SECTION = "###_END_SECTION";
	private final static String arch32OR64 = String.valueOf(SysUtils.findIf32or64());
	public static final Dimension screenSize = GuiUtils.getScreenSize();

	////////////////////////////////////// FIELDS
	////////////////////////////////////// //////////////////////////////////////

	public static OSinfo currentOS;
	public static CommandsAssembler commandsAssembler;
	public static JvmHelper jvmHelper;

	public static LauncherMainPanel launcherMainFrame;
	public static ScreepTLauncher LAUNCHER;

	public static String[] ARGS;
	public static File[] argumentsFiles;
	/** The application is started without the window of the launcher */
	private static boolean directStart = false;
	/** The files to open were left for the application, they must not be in the starter too */
	private static boolean filesLeftAside = false;

	public static IniFileManager iniFileManager;

	// ACTION LISTENERS - JVM
	public ActionListener actionLocManually_Jvm;
	public ActionListener actionDownNInstall_Jvm;

	// use this as flag to signal that something is not ok with dependencies
	public static boolean criticalDependenciesOK = false;
	public static boolean criticalJVMnotFound = false;
	public static ArrayList<DependencyModel> missingDependenciesList;

	/** The launcher speaks the language chosen in ScreepT (key language of the application INI); any problem: English */
	private static void applyInterfaceLanguage() {
		try {
			File appIni = new File(GeneralConfig.DEFAULT_INI);
			if (appIni.isFile()) {
				String language = new org.ini4j.Wini(appIni).get("GENERIC_OPTIONS", "language");
				if (language != null) {
					various.common.light.i18n.I18n.setLanguage(language);
				}
			}
		} catch (Exception e) {
			// English
		}
		various.common.light.gui.WindowMargin.install();
	}

	/** Language chosen in the launcher or on the license window: ScreepT starts with it */
	public static void rememberInterfaceLanguage() {
		try {
			File appIni = new File(GeneralConfig.DEFAULT_INI);
			if (appIni.isFile()) {
				org.ini4j.Wini ini = new org.ini4j.Wini(appIni);
				ini.put("GENERIC_OPTIONS", "language", various.common.light.i18n.I18n.getLanguage());
				FileWorker.saveSafely(appIni, ini::store);
			}
		} catch (Exception e) {
			logger.warn("Cannot remember the language", e);
		}
	}

	/** MAIN START POINT **/
	public static void main(String[] args) {

		// TEST error launch if first argument is err_test
		if (args.length > 0 && args[0].equals("err_test")) {
			System.exit(1);
		}

		if (args.length > 0 && ARG_SETTINGS_ONLY.equals(args[0])) {
			settingsOnly = true;
			args = new String[0];
		} else {
			StartupIntegrityDialog.begin();
		}

		logger.setLoggerAvailable(false);
		WindowIcons.install(() -> ImagesPathConfigurator.MAIN_APP_ICON);
		ARGS = args;
		logger.info("ARGS:" + StringWorker.strArray(ARGS));
		argumentsFiles = getFileArrayFromStrings(args);

		DEFAULT_INI_PATH = GeneralConfig.DEFAULT_LAUNCHER_INI_PATH;
		iniFileManager = new IniFileManager(DEFAULT_INI_PATH);
		currentOS = SysUtils.getOsInfoLazy();

		checkIfStandaloneCommand();

		if (!settingsOnly) {
			checkAlreadyRunning();
		}

		GeneralConfig.initLazyGeneralConfig();

		applyInterfaceLanguage();

		if (!settingsOnly) {
			StartupIntegrityDialog.checkOrExit();
		}

		// FAST START: with "hide launcher at start", or with files to open, the starter written by the last clean launch is reused, without building the launcher.
		// The full launcher (below) runs when the starter is missing or outdated, or the application does not come up.
		boolean iniRead = false;
		if (!settingsOnly && GeneralConfig.LICENSE_ACCEPTED) {
			iniFileManager.initFromINIFile();
			iniRead = true;
			directStart = ARGS.length != 0 || iniFileManager.isHiddenForThisStart();
			if (directStart) {
				try {
					startPendingPluginsCleanerThread();
					if (pendingPluginsRemoverThread != null) {
						pendingPluginsRemoverThread.join(5000);
					}
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
				if (leaveFilesForTheApplication()) {
					System.exit(0); // the application of another launcher is about to open them
				}
				if (ExistingStarterReuse.tryFastStart(!iniFileManager.viewShellAfterStart)) {
					System.exit(0);
				}
				directStart = !ExistingStarterReuse.fastStartFailed;
			}
		}

		// a window is needed: its classes and the native access are loaded in background meanwhile
		if (!directStart) {
			various.common.light.startup.ClassPreloader.start("/startup/launcher_classes.txt", ScreepTLauncher.class);
			gui.commons.guistyle.laf.LafWarmUp.start();
		}

		if (!iniRead) {
			iniFileManager.initFromINIFile();
		}
		// a direct start shows nothing: the only loading window is the one of the application
		if (!directStart) {
			prepareWindows();
		}

		// SHOW LICENSE IF MARKED AS UNACCEPTED
		if (!GeneralConfig.LICENSE_ACCEPTED) {

			LightLicenseViewer licenseViewer;
			UserLicenseChoice choice;
			do {
				LightLicenseViewer.offerLanguageChoice = true;
				licenseViewer = new LightLicenseViewer(
						GeneralConfig.LICENSE_FILE,
						I18n.t("launcher.you_must_accept_this_eula_before"),
						I18n.t("launcher.license_acceptance"),
						new boolean[] {true, false, false});
				choice = licenseViewer.userChoice;
				if (choice.equals(UserLicenseChoice.REJECTED)) {
					if (new JOptionHelper(null).yesOrNo(I18n.t("launcher.you_cannot_use_screept_without_accepting"))) {
						System.exit(0);
					}
				} else {
					GeneralConfig.licenseProperties.saveCommentedProperty("LICENSE_ACCEPTED", String.valueOf(true));
				}

			} while (choice.equals(UserLicenseChoice.REJECTED));
			rememberInterfaceLanguage();
		}

		// Initialize logger properties -> FIRST THING TO DO
		logger.setLoggerAvailable(true);
		PropertyConfigurator.configure(GeneralConfig.LAUNCHER_LOG_PROPS_PATH);
		appLogStart();

		if (!settingsOnly) {
			startPendingPluginsCleanerThread();
		}

		JVM_ARGS = " -Djava.library.path=\"./" + GeneralConfig.RESOURCES_DIR + "lib" + File.pathSeparator + "\"";

		start();

	}// end main

	/** Look of the windows of the launcher: not needed by a direct start, unless something goes wrong */
	private static void prepareWindows() {
		LauncherTheme.apply();
		GuiUtils.setupTooltips(500, 30000, new Font("Segoe UI", Font.PLAIN, 17));
	}

	/** The files to open wait for the application beside its signal file: written in the starter, it could not be reused */
	private static boolean leaveFilesForTheApplication() {
		if (argumentsFiles.length == 0) {
			return false;
		}
		try {
			boolean alreadyStarting = InstanceSignal.leaveForStart(GeneralConfig.SCREEPT_ACTIVE_SIGNAL_FILE, GeneralConfig.SIGNAL_FILE_TO_LAUNCH_PROP_PREFIX,
					argumentsFiles);
			filesLeftAside = true;
			return alreadyStarting;
		} catch (IOException e) {
			logger.error("The files go in the starter", e);
			return false;
		}
	}

	/** The start needs the window of the launcher after all: its files, and the ones added by other launchers, go in the starter */
	private static void takeBackTheFiles() {
		filesLeftAside = false;
		try {
			java.util.List<File> left = InstanceSignal.takeForStart(GeneralConfig.SCREEPT_ACTIVE_SIGNAL_FILE, GeneralConfig.SIGNAL_FILE_TO_LAUNCH_PROP_PREFIX);
			if (!left.isEmpty()) {
				argumentsFiles = left.toArray(new File[0]);
			}
		} catch (IOException e) {
			logger.error("Only the files of this launcher will be opened", e);
		}
	}

	public static File[] getFileArrayFromStrings(String[] filePaths) {
		try {
			File[] argumentsFiles = new File[filePaths.length];
			int j = 0;
			for (String s : filePaths) {
				if (!END_ARGS_SECTION.equals(s)) {
					argumentsFiles[j] = FileVarious.fileOfArgument(s);
				} else {
					break;
				}
				j++;
			}
			return argumentsFiles;

		} catch (Exception e) {
			return new File[0];
		}
	}

	public static void start() {
		try {
			EventQueue.invokeLater(new Runnable() {

				@Override
				public void run() {

					// init launcher and GUI
					LAUNCHER = new ScreepTLauncher();

				} // end run method
			}); // end invokeLater
		} catch (RuntimeException e) {
			logger.error("   =>  Exception catched during launch!\n\n", e);
		}
	}

	// CONSTRUCTOR
	public ScreepTLauncher() {

		jvmHelper = new JvmHelper(IniFileManager.MAX_JRE_VERSION, IniFileManager.MIN_JRE_VERSION);
		// Java chosen by hand in a previous start, unless another one was preferred later
		File manualJvm = new File(iniFileManager.manualPathJvm);
		if (!iniFileManager.manualPathJvm.isEmpty() && iniFileManager.manualPathJvm.equals(iniFileManager.preferredJvm) && manualJvm.isDirectory()) {
			jvmHelper.manualPath_Jvm = manualJvm.getAbsolutePath();
		}
		commandsAssembler = new CommandsAssembler(jvmHelper);

		defineActionListeners();

		analyzeBeforeLauncher();

		// if there aren't blocking problems and direct launch configured or args are
		// present -> launch directly
		// NB incompatible jvm is potential blocking cause for medium user, so by
		// default when jvm is "warning" launcher panel will be prompted
		if (directStart && !JvmHelper.warningJVM && criticalDependenciesOK) {

			appLogEnd();

			// the starter just generated depends on no file: next time it can be reused directly
			if (starterReady && (ARGS.length == 0 || filesLeftAside)) {
				ExistingStarterReuse.markVerified();
			}

			String problem = startApplication(!ScreepTLauncher.iniFileManager.viewShellAfterStart);
			if (problem == null) {
				try {
					Thread.sleep(1000);
				} catch (InterruptedException e) {
					e.printStackTrace();
				}

				System.exit(0);
			}
			prepareWindows();
			new JOptionHelper(null).error(problem);
		}

		if (directStart) { // something to tell the user after all
			prepareWindows();
			directStart = false;
		}
		if (filesLeftAside) { // who knows when the start button will be pressed: the files go in the starter
			takeBackTheFiles();
			analyzeBeforeLauncher();
		}

		// GUI launcher initialization
		launcherMainFrame = new LauncherMainPanel("ScreepT Launcher", this);

		if (JvmHelper.warningJVM && !settingsOnly) {
			SwingUtilities.invokeLater(new Runnable() {
				@Override
				public void run() {
					launcherMainFrame.customizerPanel = new CustomizeParametersPanel(I18n.t("launcher.customize_start_options"), launcherMainFrame.LAUNCHER_GUI);
					launcherMainFrame.customizerPanel.setVisible(true);
					launcherMainFrame.customizerPanel.setAlwaysOnTop(true);
					launcherMainFrame.customizerPanel.requestFocus();
					launcherMainFrame.customizerPanel.toFront();
				}
			});
		}

		launcherMainFrame.setVisible(true);
		launcherMainFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		launcherMainFrame.addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(java.awt.event.WindowEvent windowEvent) {
				appLogEnd();
				System.exit(0);
			}
		});
		// IF PROBLEMS WITH DEPENDENCIES LIST CONTAINS SOME ELEMENTS
		if (!settingsOnly && missingDependenciesList.size() != 0 && (iniFileManager.showInstallOptions && !criticalDependenciesOK)) {
			launcherMainFrame.missingDependenciesPanel = new DependenciesManagerPanel(I18n.t("launcher.check_missing_dependencies"), launcherMainFrame);
			launcherMainFrame.missingDependenciesPanel.setVisible(true);
			launcherMainFrame.missingDependenciesPanel.requestFocus();
			logger.info("Missing dependencies detected, opening installer panel");
		}
		logger.info(this.getClass().getName() + " Loaded");

	}

	/**
	 * Analyze JVM and dependencies, preparing arguments and options to create the
	 * executable file (bat/sh) to launch the main java application.
	 */
	public void analyzeBeforeLauncher() {
		logger.info("Started to analyze before launch");

		// ENSURE OLD COMMANDS ARE DELETED
		commandsAssembler.emptyCommandsList();
		missingDependenciesList = new ArrayList<DependencyModel>();

		// RETRIEVE BEST MACTHING JVM ON CURRENT OS
		String javaPath = jvmHelper.retrieveCorrectJVMS(ignoreWarnings);
		if (javaPath.equals(JvmHelper.NOT_FOUND_JVM)) {
			addToMissingDependenciesJVM(true);
		} else {
			addToMissingDependenciesJVM(false);
		}

		// ADD PATH UPDATE COMMAND FOR RIGHT TIPE SH/BAT
		commandsAssembler.addPathCommand(javaPath);

		// ADD COMMANDS TO AUTO INSTALL BUNDLED DEPENDENCIES
		addInstallDependenciesCommand();

		JvmArgumentsDTO dto = new JvmArgumentsDTO(iniFileManager.JVM_MEMORY_OPTIONS, iniFileManager.JVM_STACK_SIZE, iniFileManager.MAIN_JAR_FILE,
				iniFileManager.GUI_SCALE_ARG_VALUE, JVM_ARGS, ARGS);
		dto.JVM_GC_OPTIONS = iniFileManager.JVM_GC_OPTIONS;

		// ADD LAUNCH COMMAND WITH GIVEN ARGUMENTS FROM CONFIGURATION (parsed .ini)
		commandsAssembler.addLaunchCommand(dto, filesLeftAside ? new File[0] : argumentsFiles, iniFileManager.viewShellAfterStart);

		try {
			String combinedCommands = commandsAssembler.getCombinedCommandList();
			generatedNativeLauncherPath = writeInitBatShAndGetPath(combinedCommands);
		} catch (Throwable e) {
			starterReady = false;
			logger.error("Error detected while launching application", e);
		}

		logger.info("Launch command generated:\n\n" + commandsAssembler.getCombinedCommandList() + "\n\n");
	}

	/**
	 * Runs the starter written by {@link #analyzeBeforeLauncher()}.
	 *
	 * @return null if it was started, otherwise what to tell the user: a launcher that just closes would leave him with nothing
	 */
	public static String startApplication(boolean hiddenShell) {
		File starter = new File(generatedNativeLauncherPath).getAbsoluteFile();
		if (!starterReady || !starter.isFile()) { // ScreepT in a folder that cannot be written
			return I18n.fmt("launcher.cannot_write_starter", starter);
		}
		return SysUtils.launchBatchOrBash(generatedNativeLauncherPath, hiddenShell) != null ? null : I18n.fmt("launcher.cannot_start_application", starter);
	}

	/**
	 * This method adds to missing dependencies JVM with references to
	 * download/install it
	 */
	public void addToMissingDependenciesJVM(boolean critical) {
		String localPathWinInstaller = DependencyModel.INSTALLERS_PATH + arch32OR64 + "/JRE-1.8-installer/jre-1.8u201.exe";
		String localPathLinInstaller = "";
		String localPathMacInstaller = "";
		DependencyLocalPath pathsLocalInstaller = new DependencyLocalPath(localPathWinInstaller, localPathLinInstaller, localPathMacInstaller);

		String javaMsg = critical ? I18n.t("launcher.compatible_java_jvm_not_found") : I18n.t("launcher.java_interpreter");
		DependencyModel javaDependency = new DependencyModel(javaMsg, I18n.t("launcher.dep_solution"), critical, JvmHelper.JVM_URL_INSTALL, pathsLocalInstaller,
				actionDownNInstall_Jvm, actionLocManually_Jvm);
		missingDependenciesList.add(javaDependency);

		criticalJVMnotFound = critical;
	}

	/**
	 * Writes the commands added to commandList in a batch/bash file, according to
	 * current OS.
	 *
	 * @param commandList
	 * @return the path of written file
	 * @throws IOException
	 */
	private static String writeInitBatShAndGetPath(String commandList) throws IOException {

		String initFilePath = (currentOS.isWindows()) ? BATCH_LAUNCHER_NAME : BASH_LAUNCHER_NAME;
		logger.info("Creating launcher file : " + initFilePath);

		// write commands to build bash/batch starter file
		writeStarter(commandList, new File(initFilePath));
		logger.info(starterReady ? I18n.t("launcher.write_completed_correctly") : I18n.t("launcher.write_not_succeded_for_some_error"));

		return initFilePath;
	}

	/** False when the starter on disk is not the one just made: it can start another version, or with other options */
	static boolean starterReady = true;

	static void writeStarter(String commands, File starter) {
		boolean accents = !java.nio.charset.StandardCharsets.US_ASCII.newEncoder().canEncode(commands);
		String encoding = SysUtils.getOsInfoLazy().isWindows() && accents ? SysUtils.consoleEncoding() : System.getProperty("file.encoding");
		starterReady = false;
		try {
			starterReady = FileWorker.writeStringToFileEncoded(commands, starter, true, encoding);
		} catch (IOException e) {
			logger.error("Cannot write " + starter, e);
			try { // a folder that is read only, where nothing has changed
				starterReady = starter.isFile() && java.util.Arrays.equals(java.nio.file.Files.readAllBytes(starter.toPath()), commands.getBytes(encoding));
			} catch (IOException unreadable) {
				logger.error("Cannot read " + starter, unreadable);
			}
		}
	}

	/**
	 * run commands to check if dependencies software is installed, and to
	 * eventually install it.
	 */
	private void addInstallDependenciesCommand() {
		// TODO
		criticalDependenciesOK = !criticalJVMnotFound;
	}

	public void defineActionListeners() {
		actionLocManually_Jvm = new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				String msg = I18n.t("launcher.specify_bin_folder_of_a_supported") + IniFileManager.MIN_JRE_VERSION + I18n.t("launcher.version")
						+ IniFileManager.MAX_JRE_VERSION + ")";

				File tempManualJvm = FileVarious.directoRead(launcherMainFrame, msg, new File(GeneralConfig.USER_PERSONAL_DIR));

				if (tempManualJvm != null && tempManualJvm.exists()) {
					jvmHelper.manualPath_Jvm = tempManualJvm.getAbsolutePath();
					ScreepTLauncher.iniFileManager.manualPathJvm = jvmHelper.manualPath_Jvm;
					if (jvmHelper.isOKManualJVM()) {
						ScreepTLauncher.iniFileManager.preferredJvm = jvmHelper.manualPath_Jvm;
						rememberManualJvm(jvmHelper.manualPath_Jvm);
					}
				}
			}
		};
	}

	private static void rememberManualJvm(String binFolder) {
		try {
			iniFileManager.writeValueToIniConfiguration(IniFileManager.INI_JVM_OPT, "manualPathJvm", binFolder);
			iniFileManager.writeValueToIniConfiguration(IniFileManager.INI_JVM_OPT, "preferredJvm", binFolder);
		} catch (Exception e) {
			logger.error("Cannot remember the Java chosen by hand", e);
		}
	}

	private static void appLogStart() {
		logger.debug(LauncherLoggerUtils.getStartString("ScreepT - Launcher", true));
	}

	private static void appLogEnd() {
		logger.debug(LauncherLoggerUtils.getExitString("ScreepT - Launcher", true));
	}

	/** Time budget (ms) shared by all the pending files that are still in use by the previous execution */
	private static final long PENDING_DELETE_RETRY_BUDGET_MS = 12000;
	private static long pendingDeleteDeadline = 0;

	private static boolean deleteWithRetries(File file) {
		if (pendingDeleteDeadline == 0) {
			pendingDeleteDeadline = System.currentTimeMillis() + PENDING_DELETE_RETRY_BUDGET_MS;
		}
		while (true) {
			if (!file.exists() || file.delete()) {
				return true;
			}
			if (System.currentTimeMillis() >= pendingDeleteDeadline) {
				return false;
			}
			try {
				Thread.sleep(250);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				return false;
			}
		}
	}

	/** True if the file is in the list of files of a plugin that is currently installed */
	private static boolean isFileOfInstalledPlugin(File file) {
		try {
			File canonical = file.getCanonicalFile();
			for (String pluginName : installedPluginProperties.getStringList(PluginManager.installedPluginPropsListKey, PluginManager.installedPluginPropsListSeparator)) {
				for (String relative : installedPluginProperties.getStringList(pluginName, PluginManager.installedPluginPropsListSeparator)) {
					if (new File(relative).getCanonicalFile().equals(canonical)) {
						return true;
					}
				}
			}
		} catch (Exception e) {
			logger.warn("Cannot check if " + file + " belongs to an installed plugin", e);
		}
		return false;
	}

	/** The thread removing the files left to delete by the last execution (joined by the fast start) */
	public static volatile Thread pendingPluginsRemoverThread;

	public static void startPendingPluginsCleanerThread() {
		// a previous pass may have installed plugins: saving the values read before it would bring back the old list
		installedPluginProperties.readFromFile();
		final ArrayList<File> pendingDeletes = installedPluginProperties.getFileList(installedPluginPendingDeleteListKey, ";", true);
		Thread pendingPluginsRemover = new Thread(new Runnable() {
			@Override
			public void run() {
				logger.info("Starting removal of pending files to delete from last execution...");
				ArrayList<File> removedFiles = new ArrayList<>();
				boolean allDeleted = true;
				if (pendingDeletes.isEmpty()) {
					logger.info("startPendingDeletesCleanerThread: nothing to delete :)");
				} else {
					for (File pending : pendingDeletes) {
						boolean deleted = false;
						try {
							logger.info("Deleting pending file to be deleted: " + pending);
							if (isFileOfInstalledPlugin(pending)) {
								// old entry: the file belongs to a plugin that is installed now, it must not be deleted
								logger.warn(pending + " belongs to an installed plugin: it is kept and only removed from the pending list");
								deleted = true;
							} else {
								// the previous execution may still be closing and keep the file in use for a moment
								deleted = deleteWithRetries(pending);
								logger.info(pending + (deleted ? " deleted succesfully!" : " cannot be deleted (in use?)"));
							}
						} catch (Exception e) {
							logger.error("An error occurred, cannot delete current pending file to delete: " + pending, e);
						}

						if(deleted || !pending.exists())
							removedFiles.add(pending);

						allDeleted = allDeleted && deleted;
					}
				}

				int deletedN = 0;
				int totalN = pendingDeletes.size();
				for (int i = 0; i < pendingDeletes.size(); i++) {
					File pending = pendingDeletes.get(i);
					logger.info("Deleting pending file to be deleted: " + pending);
					if(FileVarious.containedInList(removedFiles, pending) && FileVarious.removeFileFromListByCanonicalEquals(pendingDeletes, pending)) {
						logger.info(pending + " removed from installed list!");
						deletedN++;
					} else {
						logger.info(pending + " cannot be removed from installed list because it seems not to be contained in it!");
					}
				}

				if(allDeleted || pendingDeletes.isEmpty() || deletedN == totalN) {
					logger.info("All pending deletes for plugins have been succesfully removed :)");
					installedPluginProperties.removeProperty(installedPluginPendingDeleteListKey);
				} else {
					logger.warn("Some pending plugins to be deleted have not been deleted!");
					installedPluginProperties.savePropertyChecked(
							installedPluginPendingDeleteListKey,
							PropertiesManager.listToString(FileVarious.filesToPathList(pendingDeletes), ";"));
				}

				// delete updater.jar if present in application directory
				File oldUpdater = new File("updater.jar");
				if (oldUpdater.exists()) {
					try {
						logger.info("Found old updater.jar: it will be deleted now...");
						oldUpdater.delete();
						logger.info("updater.jar -> deleted succesfully.");

					} catch (Exception e) {
						logger.error("Cannot delete old updater.jar file", e);
					}
				}

				for (File old : updater.signing.StartupCheck.leftoverJars(new File("").getAbsoluteFile(), iniFileManager.configuredJar())) {
					logger.info("Jar of a previous version: " + old + " -> deleted: " + old.delete());
				}

				try {
					FileWorker.deleteDirContentRecursive(new File(GeneralConfig.PLUGINS_DIR));
					logger.info("PLUGINS folder cleaned");
				} catch (Exception e) {
					logger.error("Cannot clean PLUGINS folder", e);
				}
			}
		});

		pendingPluginsRemoverThread = pendingPluginsRemover;
		pendingPluginsRemover.start();

		if (!pendingDeletes.isEmpty()) {
			logger.info("Waiting for plugins remover to finish...");
			UpdateProgressPanel progPanel = new UpdateProgressPanel(false);
			logger.debug("Progress panel created");
			progPanel.setUndefinedDuration();
			logger.debug("Progress panel undefined duration");
			progPanel.update(50, I18n.t("launcher.waiting_for_pending_plugins_removal"), false);
			if (pendingPluginsRemover.isAlive()) {
				logger.debug("Progress panel updated, joining remover thread...");
				try {
					pendingPluginsRemover.join();
				} catch (InterruptedException e) {
					logger.warn("Can't wait for pluginRemover thread", e);
				}
			}
			logger.debug("Closing progress updater");
			progPanel.update(100, "Completed", false);
			logger.debug("Progress updater closed!");
		}

		PluginManager manager = new PluginManager();
		ArrayList<String> updatedList = new ArrayList<>();
		ArrayList<String> toUpdate = manager.getPendingPluginUpdates();
		if(toUpdate.isEmpty()) {
			logger.info("No plugins to update, prooceding with async pending deletes removal");
			return;
		}

		try {
			applySavedProxy();

			ArrayList<PluginDTO> pluginsListFromWeb = manager.discoverLatestPlugins();

			for(PluginDTO dto : pluginsListFromWeb) {
				if(toUpdate.contains(dto.getName())) {
					logger.info("Installing " + dto.getName() + " - Version " + dto.lastVersion);
					PluginDTO downloadedDto = manager.downloadPlugin(dto);
					try {
						manager.installPlugin(downloadedDto);
					} catch (updater.module.plugins.PluginVerificationException e) {
						// only this plugin is refused: the other pending updates go on
						logger.error(e.getMessage());
						new JOptionHelper(null).error(e.getMessage());
						manager.removeFromPendingPluginUpdate(dto.getName());
						continue;
					}
					manager.updateCache(downloadedDto);
					updatedList.add(downloadedDto.getName());
				}
			}
			if (!updatedList.isEmpty()) {
				new JOptionHelper(null).info(I18n.t("launcher.pending_plugin_updates_have_been_installed") + Arrays.deepToString(updatedList.toArray(new String[0])));
			}
		} catch (Throwable e) {
			logger.error("Cannot update pending plugins installations! Try to launch Application and manually reinstall them", e);
			new JOptionHelper(null).error(I18n.t("launcher.cannot_update_pending_plugins_installations"));
		}
		// the plugins not installed (no network, server down) stay pending: their old files are already gone, the next start tries again
	}

	// Do other operations such as modify registry or stuff like this
	// Only windows options
	public static void checkIfStandaloneCommand() {
		if (ARGS == null || ARGS.length <= 0 || !currentOS.isWindows())
			return;

		boolean oldLogger = logger.isLoggerAvailable();

		StringBuilder builder = new StringBuilder();
		boolean skipStart = false;

		if (ARGS[0].trim().equals(CMD_REGISTRY_ADD_OPEN_WITH)) {

			logger.info(CMD_REGISTRY_ADD_OPEN_WITH + " triggered!");

			skipStart = true;
			builder.append(SysUtils.getRegistryAddString("HKEY_CLASSES_ROOT\\*\\shell\\Open With " + GeneralConfig.APPLICATION_SHORT_NAME, "icon",
					FileVarious.getCanonicalPathSafe(GeneralConfig.MAIN_APP_OS_DEPENDENT_LAUNCHER)));

			builder.append(" && ")
					.append(SysUtils.getRegistryAddStringVal("HKEY_CLASSES_ROOT\\*\\shell\\Open With " + GeneralConfig.APPLICATION_SHORT_NAME + "\\command",
							FileVarious.getCanonicalPathSafe(GeneralConfig.MAIN_APP_OS_DEPENDENT_LAUNCHER), "^%1"));

		} else if (ARGS[0].trim().equals(CMD_REGISTRY_REMOVE_OPEN_WITH)) {
			logger.info(CMD_REGISTRY_REMOVE_OPEN_WITH + " triggered!");
			skipStart = true;
			builder.append(SysUtils.getPathRemoveString("HKEY_CLASSES_ROOT\\*\\shell\\Open With " + GeneralConfig.APPLICATION_SHORT_NAME));
		}

		if (skipStart) {
			try {
				logger.info("Launching command\n\n >> " + builder.toString() + "\n\n");
				Process proc = SysUtils.launchCommand(builder.toString());
				logger.error(SysUtils.readProcessOutput(proc.getErrorStream()));
				logger.info("registry written correctly!");

			} catch (Throwable e) {
				logger.error("Error while writing to registry.", e);
				System.exit(1);

			} finally {
				System.exit(0);
			}
		}

		logger.setLoggerAvailable(oldLogger);
	}

	/** The launcher downloads too: behind a proxy it needs the settings the application applies at its start */
	private static void applySavedProxy() {
		try {
			various.common.light.network.proxy.ProxySettingsGUI.applySaved(GeneralConfig.DEF_PROXY_CONFIG_STRING);
		} catch (Exception e) {
			logger.warn("Cannot apply the saved network settings", e);
		}
	}

	/**
	 * Check if there is already an instance running, and in that case show a
	 * message to inform user or open the file into runnig instance
	 */
	public static void checkAlreadyRunning() {
		boolean alreadyRunning = GeneralConfig.SCREEPT_ACTIVE_SIGNAL_FILE != null && InstanceSignal.isRunning(GeneralConfig.SCREEPT_ACTIVE_SIGNAL_FILE);
		if (alreadyRunning) {

			boolean runNewInstance = false;

			if (argumentsFiles != null && argumentsFiles.length > 0) {
				try {
					InstanceSignal.sendFiles(GeneralConfig.SCREEPT_ACTIVE_SIGNAL_FILE, GeneralConfig.SIGNAL_FILE_TO_LAUNCH_PROP_PREFIX, argumentsFiles);
				} catch (IOException e) {
					logger.error("{}", e);
				}
			} else {
				// the first window of this start: nothing else has set its language and look yet
				GeneralConfig.initLazyGeneralConfig();
				applyInterfaceLanguage();
				LauncherTheme.apply();
				String advice = I18n.t("launcher.it_seems_there_is_already_a") + GeneralConfig.APPLICATION_NAME
						+ I18n.t("launcher.if_this_message_is_not_due");
				runNewInstance = new JOptionHelper(null).yesOrNo(advice, I18n.t("launcher.screept_already_running"));
			}

			if (!runNewInstance) {
				System.exit(0);
			}
		}
	}
}
