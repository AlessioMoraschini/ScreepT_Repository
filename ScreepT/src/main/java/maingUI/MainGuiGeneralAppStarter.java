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

import java.awt.Color;
import java.awt.Dialog.ModalityType;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.KeyboardFocusManager;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import javax.swing.ImageIcon;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;

import org.apache.commons.io.FileUtils;
import org.apache.log4j.Level;
import org.apache.log4j.LogManager;
import org.apache.log4j.PropertyConfigurator;
import org.ini4j.Wini;

import gui.commons.dialogutils.GenericFileChooserDialog;
import gui.commons.dialogutils.JOptionHelperExtended;
import gui.commons.frameutils.utils.GuiUtilsExtended;
import gui.commons.handlers.AWTExceptionHandler;
import gui.commons.imagestudio.ImageStudioTabImplementor;
import gui.commons.tabs.HtmlViewerTab;
import gui.commons.tabs.TabImplementors;
import gui.texteditor.commons.logsearch.LogSearchFrame;
import initializer.configs.impl.INItializer;
import plugin.api.AbstractPluginApplicationApi;
import plugin.api.AbstractPluginApplicationApi.PluginType;
import multimedia.conversion.speech.IPluginSpeech;
import multimedia.conversion.speech.SpeechEngines;
import plugin.external.arch.IPlugin;
import resources.GeneralConfig;
import resources.IconsPathConfigurator;
import resources.ImagesPathConfigurator;
import resources.SoundsConfigurator;
import screept.general.utils.DarkThemeMigration;
import screept.general.utils.EditorThemeInstaller;
import screept.general.utils.EmergencyKillHook;
import screept.general.utils.SafetyScreepTShortcutsListener;
import screept.general.utils.ScreepTLoggerUtils;
import screept.gui.frames.releasenotes.WhatsNewDialog;
import screept.gui.utils.dependencycheck.LibChecker;
import screept.launcher.gui.utils.LauncherLoaderFrame;
import screept.launcher.utils.IniFileManager;
import screept.plugins.ScreepTApplicationApi;
import screept.plugins.panel.PluginPanelBridge;
import updater.UpdatesManager;
import updater.module.gui.PluginManagerGUI;
import updater.module.plugins.PluginManager;
import various.common.light.files.FileVarious;
import various.common.light.files.FileWorker;
import various.common.light.gui.GuiUtils;
import various.common.light.gui.LightLicenseViewer;
import various.common.light.gui.LightLicenseViewer.UserLicenseChoice;
import various.common.light.gui.ScreenMemory;
import various.common.light.gui.WindowIcons;
import various.common.light.gui.WindowMargin;
import various.common.light.gui.dialogs.msg.JOptionHelper;
import various.common.light.i18n.I18n;
import various.common.light.network.proxy.ProxySettingsGUI;
import various.common.light.runtime.ParametricExceptionThread;
import various.common.light.utility.log.SafeLogger;
import various.common.light.utility.properties.PropertiesManager;
import various.common.light.utility.time.Benchmarker;

/**
 * Entry point of ScreepT (started by the launcher).
 * <p>
 * {@link #main(String[])} runs the start in phases, with the loader window showing the progress: terms of use, general
 * configuration and user configuration (in parallel with the plugin check and the formatter set up), logger, updates and
 * plugin managers, error handler, then the main window ({@link MainGUI#mainApplicationGeneral(INItializer)}) and the last
 * touches (tooltips, easter eggs, release notes). Any error during the start is shown and the user chooses whether to close.
 */
public class MainGuiGeneralAppStarter {

	public static final String MAIN_SIGNAL_PROPERTY = "MAIN_APP_IS_ACTIVE";

	static {
		// first of all: the rest of the start finds its classes and the native access already loaded
		various.common.light.startup.ClassPreloader.start("/startup/app_classes.txt", MainGuiGeneralAppStarter.class);
		gui.commons.guistyle.laf.LafWarmUp.start();
	}

	public static final Benchmarker SCREEPT_BENCHMARKER = new Benchmarker(true);
	static {
		SCREEPT_BENCHMARKER.start();
		SCREEPT_BENCHMARKER.registerEvent("Starting Application initializer [MainGuiGeneralAppStarter]...");
	}

	public static AbstractPluginApplicationApi externalPluginAppProvider;

	public static Level LOG_LEVEL_AT_START;

	static SafeLogger logger = new SafeLogger(MainGuiGeneralAppStarter.class);

	/** Window showing the progress of the start */
	public static LauncherLoaderFrame loaderGraphics;
	public static final Dimension screenSize = GuiUtilsExtended.getScreenSize();
	public static final Dimension minimumSize = new Dimension(880, 500);
	public static final Dimension minimumSizeTextEditor = new Dimension(1100, 600);
	public static final Dimension minimumSizeCrypter = new Dimension(1230, 750);

	/** Configuration of ScreepT, shared by all modules */
	private static INItializer currentConfiguration;
	/** Configuration of the launcher (log level) */
	protected static IniFileManager iniFileManager;

	/** Files passed on the command line: they open in the text editor */
	public static File[] argumentsFiles;

	public static AWTExceptionHandler mainThreadAwtErrorHandler;

	public static JOptionHelperExtended dialogHelper;
	public static GenericFileChooserDialog fileDialogHelper;

	public static UpdatesManager updatesManager;
	public static PluginManager pluginManager;

	/** Built-in plugins found at start */
	public static boolean tesseractAvailable;
	public static boolean jnetPcapAvailable;
	public static boolean hwInfoAvailable;

	public static EasterEggsInitializer easterEggInitializer;

	private static long startTime;

	/** Reads CONFIG.ini while the loading window is prepared (null result: it is read again, showing the problem) */
	private static volatile INItializer earlyConfiguration;
	private static final Thread configurationReader = new Thread(MainGuiGeneralAppStarter::readConfigurationEarly, "configuration-reader");

	public static void main(String[] args) {
		System.setProperty("sun.java2d.dpiaware", "true");
		startTime = System.currentTimeMillis();
		logger.setLoggerAvailable(false);
		configurationReader.start();
		various.common.light.gui.IsolatedHtmlKit.primeSwingLabels();
		installWindowIcons();

		logger.info("Starting MainGuiGeneralAppStarter.main(" + Arrays.deepToString(args) + ")");
		step("Main function entered");

		step("Start terms of use check");
		checkTermsOfUseStatus();

		step("Loader graphics initialization");
		loaderGraphics = new LauncherLoaderFrame("Loading ScreepT...", ImagesPathConfigurator.LAUNCHER_BACK_IMAGE_PATH, null);
		loaderGraphics.setIconImage(new ImageIcon(ImagesPathConfigurator.MAIN_APP_ICON).getImage());
		loaderGraphics.indeterminate(true, "Loading configuration");
		warmUpFonts();

		try {
			Thread libChecker = new Thread(MainGuiGeneralAppStarter::checkBuiltInPlugins);
			Thread configInitializer = new Thread(MainGuiGeneralAppStarter::loadUserConfiguration);
			Thread formatterInitializer = new Thread(GuiUtilsExtended::init);

			initGeneralConfiguration(libChecker, configInitializer, formatterInitializer);
			loaderGraphics.indeterminate(false);
			printElapsed("dialogHelper and GeneralConfig initialization finished");

			initLogger();
			startUpdatesAndPluginManagers();
			awaitIfAsync(configInitializer, "configuration loading");

			step("Starting Main AWT Exception handler");
			loaderGraphics.update("Starting Exception handler...", 8);
			installErrorHandler();

			step("Writing signal file for other instances");
			writeSignalFileForExternalJars();
			argumentsFiles = args.length > 0 ? FileVarious.getFileArrayFromStrings(args) : filesLeftByTheLauncher();
			SoundsConfigurator.DEFAULT_EFFECTS_VOLUME = currentConfiguration.getGenOpt().getGeneralVolume();
			fileDialogHelper = new GenericFileChooserDialog(currentConfiguration);
			printElapsed("Initial configuration completed");

			loaderGraphics.update("Initializing main application...", 15);
			step("Starting key listener");
			startSafeKeyBoardThreadListener();
			awaitIfAsync(libChecker, "plugin checker");

			launchMainWindow(formatterInitializer);
			completeStart();

		} catch (Throwable e) {
			reportStartFailure(e);
		}
	}

	// ====================================================================== PHASES OF THE START

	/**
	 * The first search of a font that is not installed makes Java read all the fonts of the system (about 0.2 s): done here in
	 * background, or the home page and the text editor would do it while building their window.
	 */
	private static void warmUpFonts() {
		Thread warmUp = new Thread(() -> {
			try {
				org.fife.ui.rtextarea.FontUtil.getDefaultMonospacedFont().getFamily();
				new Font("Consolas", Font.BOLD, 12).getFamily();
			} catch (Throwable e) {
				// only slower
			}
		}, "font-warm-up");
		warmUp.setDaemon(true);
		warmUp.start();
	}

	/** Every window gets an icon: its own when set, else the one registered here for its class, else the icon of ScreepT */
	private static void installWindowIcons() {
		WindowIcons.install(() -> ImagesPathConfigurator.MAIN_APP_ICON);
		WindowIcons.register("RestartLauncherDialog", () -> IconsPathConfigurator.ICON_RESTART);
		WindowIcons.register("CliSetupDialog", () -> IconsPathConfigurator.ICON_CONSOLE);
		WindowIcons.register("TeachDialog", () -> IconsPathConfigurator.ICON_ABOUT);
		WindowIcons.register("WelcomeDialog", () -> IconsPathConfigurator.ICON_ABOUT);
		WindowIcons.register("GuideHelpDialog", () -> IconsPathConfigurator.ICON_ABOUT);
		WindowIcons.register("KeysWindow", () -> IconsPathConfigurator.ICON_CONSOLE);
		WindowIcons.register("LanguageDialog", () -> IconsPathConfigurator.ICON_GEN_OPT);
		WindowIcons.register("OfficeViewer", () -> IconsPathConfigurator.F_ICON_TXT);
		WindowIcons.register("VaultFrame", () -> IconsPathConfigurator.ICON_PASSWORD_VAULT);
		WindowIcons.register("WhatsNewDialog", () -> IconsPathConfigurator.ICON_UPDATES);
		WindowIcons.register("TreeFilterRulesDialog", () -> IconsPathConfigurator.ICON_SEARCH);
		WindowIcons.register("LogSearchFrame", () -> IconsPathConfigurator.ICON_FILE_SEARCH);
		WindowIcons.register("DiskUsageFrame", () -> IconsPathConfigurator.ICON_HW_INFO);
		WindowIcons.register("MediaPlayerFrame", () -> IconsPathConfigurator.ICON_PLAY);
		WindowIcons.register("MediaConverterFrame", () -> IconsPathConfigurator.F_ICON_VIDEO);
		WindowIcons.register("SpeechStudioFrame", () -> IconsPathConfigurator.ICON_PLAY);
		WindowIcons.register("FfmpegDownloadDialog", () -> IconsPathConfigurator.ICON_PLAY);
		WindowIcons.register("SearchPerformanceDialog", () -> IconsPathConfigurator.ICON_FILE_SEARCH);
		WindowIcons.register("UiScaleCustomDialog", () -> GeneralConfig.RESOURCES_DIR + "Icons/Menu_Icons/graphics.png");
		WindowIcons.register("JFontChooserExtended", () -> IconsPathConfigurator.ICON_TEXT_COLOR);
	}

	/** Shows the terms of use until they are accepted (or the user gives up and ScreepT exits) */
	public static void checkTermsOfUseStatus() {
		if (GeneralConfig.LICENSE_ACCEPTED) {
			return;
		}
		UserLicenseChoice choice;
		Wini ini = null;
		try {
			ini = new Wini(new File(GeneralConfig.DEFAULT_INI));
			I18n.setLanguage(ini.get("GENERIC_OPTIONS", "language"));
		} catch (IOException e) {
			logger.warn("Cannot read the language", e);
		}
		LightLicenseViewer.offerLanguageChoice = true;
		do {
			LightLicenseViewer licenseViewer = new LightLicenseViewer(GeneralConfig.LICENSE_FILE,
					"You must accept the terms of use before you start using ScreepT", "Terms of use acceptance", new boolean[] { true, false, false });
			choice = licenseViewer.userChoice;
			if (choice.equals(UserLicenseChoice.REJECTED)) {
				if (new JOptionHelper(null).yesOrNo("You cannot use ScreepT without accepting License, wanna exit launch procedure?")) {
					System.exit(0);
				}
			} else {
				GeneralConfig.licenseProperties.saveCommentedProperty("LICENSE_ACCEPTED", String.valueOf(true));
			}
		} while (choice.equals(UserLicenseChoice.REJECTED));
		LightLicenseViewer.offerLanguageChoice = false;
		if (ini != null) {
			try {
				ini.put("GENERIC_OPTIONS", "language", I18n.getLanguage());
				ini.store();
			} catch (IOException e) {
				logger.warn("Cannot remember the language", e);
			}
		}
	}

	/** Internal properties, then the given modules (in parallel when GeneralConfig.ASYNC_MODULES_LOAD), dialogs and proxy */
	private static void initGeneralConfiguration(Thread... modules) throws Exception {
		try {
			printElapsed("Main Properties initialization started...");
			step("General config initialization started");
			GeneralConfig.initLazyGeneralConfig();
			step("General config initialization finished");
			printElapsed("Main Properties initialized!");

			startModules(modules);

			step("Dialog helpers initialization started");
			dialogHelper = new JOptionHelperExtended(null);
			JOptionHelperExtended.init();
			AWTExceptionHandler.init();
			step("Static helpers vars initialization completed");

			UIManager.put("Button.defaultButtonFollowsFocus", Boolean.TRUE);
			preloadNetworkConfiguration();
		} catch (Exception e) {
			dialogHelper.errorScroll("Cannot load internal configuration File: " + AWTExceptionHandler.ERROR_FILE_REASONS
					+ "resourcesFilePathsMappings.properties", "Cannot load configuration", e);
			throw e;
		}
	}

	/** Starts the modules: one after the other, or all together when GeneralConfig.ASYNC_MODULES_LOAD (see {@link #awaitIfAsync}) */
	private static void startModules(Thread... modules) {
		String mode = GeneralConfig.ASYNC_MODULES_LOAD ? "asyncronous" : "syncronous";
		for (Thread module : modules) {
			step("Starting " + mode + " module...");
			module.start();
			if (!GeneralConfig.ASYNC_MODULES_LOAD) {
				try {
					module.join();
				} catch (InterruptedException e) {
					logger.error("Interrupted thread!", e);
				}
			}
		}
	}

	/** Waits for a module started in parallel (already finished when the modules run one after the other) */
	private static void awaitIfAsync(Thread module, String what) throws InterruptedException {
		if (GeneralConfig.ASYNC_MODULES_LOAD) {
			step("Waiting async " + what + "...");
			module.join();
		}
	}

	private static void preloadNetworkConfiguration() {
		try {
			step("network config loading started");
			loaderGraphics.update("Preloading Network configuration", 1);
			ProxySettingsGUI.applySaved(GeneralConfig.DEF_PROXY_CONFIG_STRING);
			step("network config loading finished");
			logger.info("Network configuration applied");
		} catch (Exception e) {
			logger.info("An error occurred while preloading application's network settings");
		}
	}

	/** Module: built-in plugins available, and the list of installed plugins updated */
	private static void checkBuiltInPlugins() {
		try {
			tesseractAvailable = LibChecker.checkTesseract();
			jnetPcapAvailable = LibChecker.checkJnetPcap();
			hwInfoAvailable = LibChecker.checkHardwareInfoDependencies();
			updateInstalledPlugins();
		} catch (Exception e) {
			logger.warn("Cannot check avalaibility of plugins :(");
		}
	}

	private static void readConfigurationEarly() {
		try {
			if (!GeneralConfig.LICENSE_ACCEPTED) {
				return; // the language chosen with the license is written in the same file: read it after
			}
			// first the general values: the ones of the user replace them (e.g. the biggest file the editor opens)
			GeneralConfig.initLazyGeneralConfig();
			INItializer configuration = new INItializer(new Wini(new File(GeneralConfig.DEFAULT_INI)));
			configuration.readConfigIniFile();
			earlyConfiguration = configuration;
		} catch (Exception e) {
			logger.warn("Configuration not read in advance: " + e);
		}
	}

	/** Module: user configuration (CONFIG.ini) and what depends on it: language, window placement, themes, tab viewers */
	private static void loadUserConfiguration() {
		try {
			loaderGraphics.update("Initializing user configuration", 1);
			configurationReader.join();
			INItializer configuration = earlyConfiguration;
			if (configuration == null) {
				configuration = new INItializer(new Wini(new File(GeneralConfig.DEFAULT_INI)));
				configuration.readConfigIniFile();
			}
			currentConfiguration = configuration;
		} catch (IOException | InterruptedException e) {
			logger.error("Exception happened during loading of file [ " + GeneralConfig.RESOURCES_DIR + "CONFIG.ini]!", e);
			throw new RuntimeException(e);
		}
		// language of the interface (packs embedded in the application)
		I18n.setLanguage(currentConfiguration.getGenOpt().getLanguage());
		// every window opens 10% bigger than its content: texts of other languages are longer
		WindowMargin.install();
		// every window, plugins included, opens on the monitor of the main window
		ScreenMemory.keepWindowsOnMainScreen(() -> MainGUI.mainFrameScreept);
		// the first update to a version with the dark theme as default moves the user to it, once
		DarkThemeMigration.applyOnce(currentConfiguration);
		DarkThemeMigration.applySmallSizeOnce(currentConfiguration);
		// the ScreepT Dark editor theme must exist for everyone; the first start after the update gives it to the editor, once
		EditorThemeInstaller.ensureInstalled();
		DarkThemeMigration.applyEditorThemeOnce(currentConfiguration);
		DarkThemeMigration.restoreEditorFontOnce(currentConfiguration);
		registerTabViewers();
		System.setProperty("file.encoding", currentConfiguration.getGenOpt().getCharset());
	}

	/** Integrated viewers for the editor tabs, and the extension associations chosen by the user */
	private static void registerTabViewers() {
		TabImplementors.register(new ImageStudioTabImplementor());
		TabImplementors.register(new LogSearchFrame.Implementor());
		various.common.light.gui.PasswordPicker.register(new screept.gui.vault.VaultPicker());
		TabImplementors.register(new gui.commons.office.OfficeViewer.Implementor());
		TabImplementors.register(new HtmlViewerTab.Implementor());
		// plugins with panel mode (Markdown viewer, PDF viewer...) join the viewers at runtime, when the registry asks for them
		PluginPanelBridge.install(currentConfiguration);
		TabImplementors.loadOverrides(currentConfiguration.getTextEditorOpt().viewerAssociations);
		gui.texteditor.commons.om.EditorKeymap.load(currentConfiguration.getTextEditorOpt().customShortcuts);
	}

	/** Log level chosen in the launcher, written in the log4j properties and applied */
	private static void initLogger() throws Exception {
		try {
			iniFileManager = new IniFileManager(GeneralConfig.DEFAULT_LAUNCHER_INI_PATH);
			iniFileManager.initFromINIFile();
			LOG_LEVEL_AT_START = iniFileManager.logLevel;
			logger.info("Chosen log level: " + LOG_LEVEL_AT_START);
			if (Level.OFF.equals(LOG_LEVEL_AT_START)) {
				logger.warn("Logger disabled by user choice: nothing will be logged in this session.");
			}

			PropertiesManager loggerProps = new PropertiesManager(GeneralConfig.LOG_PROPERTIES_PATH);
			loggerProps.saveCommentedProperty("log4j.rootLogger", LOG_LEVEL_AT_START + ", FILE, console");
			step("Loading logger properties");
			PropertyConfigurator.configure(GeneralConfig.LOG_PROPERTIES_PATH);
			logger.setLoggerAvailable(true);
			logger.info(ScreepTLoggerUtils.getStartString(GeneralConfig.APPLICATION_NAME, true));
			LogManager.getRootLogger().setLevel(LOG_LEVEL_AT_START);
			printElapsed("Log properties loaded");
		} catch (Exception e) {
			logger.error("There was a critical error when trying to load Logger! Application cannot start.");
			dialogHelper.errorScroll("Critical error: Cannot load internal logging properties File: " + AWTExceptionHandler.ERROR_FILE_REASONS
					+ GeneralConfig.LOG_PROPERTIES_PATH, "Cannot load configuration", e);
			throw e;
		}
	}

	/** Updates and plugin managers: ScreepT starts also without them */
	private static void startUpdatesAndPluginManagers() {
		try {
			step("Loading updates manager");
			loaderGraphics.update("Starting updates manager...", 5);
			updatesManager = new UpdatesManager(new URL(GeneralConfig.WEB_UPDATES_MANIFEST_URL), GeneralConfig.APP_VERSION);
			PluginManager.currentAppVersion = GeneralConfig.APP_VERSION;
			updatesManager.emptyUpdatesDir();
			logger.info("Updates manager started!");
		} catch (Exception e) {
			logger.error("Cannot initialize Updates Manager :(", e);
		}

		try {
			step("Starting plugin manager");
			loaderGraphics.update("Starting plugin manager...", 6);
			pluginManager = new PluginManager();
			logger.info("Plugin manager started!");
		} catch (Exception e) {
			logger.error("Cannot initialize Plugin Manager :(", e);
		}
	}

	/** Errors not caught anywhere: AWT asks the user first, this runs when the user chooses to close */
	private static void installErrorHandler() {
		mainThreadAwtErrorHandler = new AWTExceptionHandler(new ParametricExceptionThread(() -> {
			try {
				handleError(true, new Throwable("\n\n  ----  MAIN APPLICATION ERROR DETECTED!   ----\n\n"));
			} catch (Exception e) {
				// closing anyway
			}
		}), MainGUI.getCurrentConfInterface());
		printElapsed("AWT error handler loaded");
	}

	private static void launchMainWindow(Thread formatterInitializer) throws Exception {
		step("Configurations loaded: Starting main Application");
		boolean mainAppRunning = MainGUI.mainApplicationGeneral(currentConfiguration);
		step("Application started");
		GuiUtils.forceToFront(MainGUI.mainAPP.getMainFrame());

		externalPluginAppProvider = AbstractPluginApplicationApi.registerProvider(new ScreepTApplicationApi());
		awaitIfAsync(formatterInitializer, "jsCodeFormatterInitializerThread");

		if (!mainAppRunning) {
			throw new Exception("Something has gone wrong during application start-up, please check the logs");
		}
	}

	/** Tooltips, easter eggs, focus and release notes, once the main window is up */
	private static void completeStart() {
		SwingUtilities.invokeLater(() -> {
			Font tooltipFont = (GeneralConfig.TOOLTIP_FONT == null) ? new Font("Segoe UI", Font.PLAIN, 14) : GeneralConfig.TOOLTIP_FONT;
			GuiUtils.setupTooltips(GeneralConfig.TOOLTIP_DELAY, GeneralConfig.TOOLTIP_TIMEOUT, GeneralConfig.TOOLTIP_RESHOW_DELAY, tooltipFont);
		});
		easterEggInitializer = new EasterEggsInitializer(MainGUI.mainGuiUtils);
		PluginManagerGUI.dialogHelper = dialogHelper;

		step("Application launched correctly!");
		logBenchmark();
		printElapsed("Launch completed");

		GuiUtils.giveFocusToComponent(MainGUI.mainFrameScreept);
		scheduleReleaseNotes();
	}

	/**
	 * Once per version, the notes of the running release: only when the update checks of the start are over (and not if they
	 * downloaded an update), not on the very first start (the welcome question is the only thing to see) and never over
	 * another dialog (it waits up to a minute for it).
	 */
	private static void scheduleReleaseNotes() {
		final int[] retries = { 0 };
		Timer timer = new Timer(1500, null);
		timer.addActionListener(e -> {
			if (!MainGUI.isStartCompleted() || MainGUI.mainAPP.isUpdating.get()) {
				timer.setInitialDelay(1000);
				timer.restart();
			} else if (MainGUI.isFirstStartEver()) {
				WhatsNewDialog.markSeen(GeneralConfig.APP_VERSION);
				timer.stop();
			} else if (updatesManager.updatesReadyToInstall.get()) {
				timer.stop(); // about to be replaced: the notes that matter are the ones of the next version
			} else if (WhatsNewDialog.otherModalDialogShowing() && ++retries[0] < 30) {
				timer.setInitialDelay(2000);
				timer.restart();
			} else {
				timer.stop();
				WhatsNewDialog.showIfNewVersion(MainGUI.mainFrameScreept, GeneralConfig.RELEASE_NOTES_FILE, GeneralConfig.APP_VERSION,
						() -> MainGUI.mainAPP.windowCreator.newChangeLogFrame());
			}
		});
		timer.setRepeats(false);
		timer.start();
	}

	/** The start failed: red loader, then the user is told and chooses whether to close */
	private static void reportStartFailure(Throwable e) {
		step("Error launching application");
		logBenchmark();
		printElapsed("Launch finished with errors" + Arrays.deepToString(e.getStackTrace()));
		loaderGraphics.setProgBarColor(Color.RED);
		try {
			Thread.sleep(200);
		} catch (InterruptedException interrupted) {
			Thread.currentThread().interrupt();
		}
		loaderGraphics.update("An error occurred during load :(", 100);
		handleError(false, e);
	}

	// ====================================================================== ERRORS

	/**
	 * Tells the user about an error and closes ScreepT (trying to save the work) if needed: always when forced, after asking
	 * for critical errors, after asking for the others only if the user wants to see them (general options).
	 */
	private static void handleError(boolean forceClose, Throwable t) {
		try {
			if (forceClose || ParametricExceptionThread.isCriticalError(t)) {
				logger.error(AWTExceptionHandler.CRITICAL_ERROR_MSG, t);
				if (!forceClose) {
					Object choice = dialogHelper.errorScroll(AWTExceptionHandler.CRITICAL_ERROR_MSG + AWTExceptionHandler.DIALOG_USER_ERR_INFO
							+ t.getClass().getCanonicalName(), "Critical Error", t, AWTExceptionHandler.options, JOptionHelperExtended.YES_OR_NO);
					if (!AWTExceptionHandler.options[0].equals(choice)) {
						return; // the user goes on
					}
				}
				try {
					logger.info(ScreepTLoggerUtils.getGeneralErrorExitMsg(GeneralConfig.APPLICATION_NAME, true));
				} catch (Exception e) {
					System.out.println("Cannot write to LOGS, maybe there is an error in LOG_properties file (or it does not exist).");
				}
				closeWithError();

			} else {
				logger.error("An Exception occurred: ", t);
				Object choice = AWTExceptionHandler.options[1]; // continue
				if (currentConfiguration.getGenOpt().isExceptionAdvicesEnabled()) {
					choice = new JOptionHelperExtended(null).warnScroll("An Exception occurred, but I'still here ;) \n\n"
							+ "(if you don't want to see this message you can disable it going to preferences->general options and deselecting the related checkbox)\n\n => PRESS \"Kill Application\" IF YOU WANT TO CLOSE, TRYING TO SAVE CURRENT WORK\n\n =>"
							+ AWTExceptionHandler.DIALOG_USER_ERR_INFO + t.getClass().getCanonicalName(),
							"An Exception Occurred", t, AWTExceptionHandler.options, JOptionHelperExtended.YES_OR_NO);
				}
				if (AWTExceptionHandler.options[0].equals(choice)) {
					closeWithError();
				}
			}
		} catch (Throwable e) {
			System.exit(1);
		}
	}

	/** Closes trying to save the work; exits anyway if that fails */
	private static void closeWithError() {
		try {
			MainGuiManager.closeApplication(1);
		} catch (Exception e) {
			System.exit(1);
		}
	}

	// ====================================================================== UTILITIES

	/**
	 * Signal file: while it exists ScreepT is running. External jars (and their threads) close when it is gone.
	 */
	private static void writeSignalFileForExternalJars() {
		try {
			GeneralConfig.SCREEPT_ACTIVE_SIGNAL_FILE.createNewFile();
			FileWorker.writeStringToFile(MAIN_SIGNAL_PROPERTY, GeneralConfig.SCREEPT_ACTIVE_SIGNAL_FILE, true);
			various.common.light.files.InstanceSignal.holdAlive(GeneralConfig.SCREEPT_ACTIVE_SIGNAL_FILE);
		} catch (Exception e) {
			logger.error("Error writing signal file [" + GeneralConfig.SCREEPT_ACTIVE_SIGNAL_FILE.getAbsolutePath() + "]");
		}
	}

	private static File[] filesLeftByTheLauncher() {
		try {
			return various.common.light.files.InstanceSignal
					.takeForStart(GeneralConfig.SCREEPT_ACTIVE_SIGNAL_FILE, GeneralConfig.SIGNAL_FILE_TO_LAUNCH_PROP_PREFIX).toArray(new File[0]);
		} catch (IOException e) {
			logger.error("Cannot read the files to open", e);
			return new File[0];
		}
	}

	/** Removes the signal file: ScreepT is closed */
	public static void deleteSignalFileForExternalJars() {
		FileUtils.deleteQuietly(GeneralConfig.SCREEPT_ACTIVE_SIGNAL_FILE);
	}

	private static final String SPEECH_PLUGIN_ZIP = "TextToSpeech.zip";
	/** The version 1 of the speech plugin, not used any more: still listed as installed, so its update is offered and removes it */
	private static final String OLD_SPEECH_PLUGIN_JAR = "Resources_ScreepT/lib/freetts-1.2.2.jar";

	/**
	 * Writes the list of installed plugins: the built-in ones found at start, then the plugins loaded (test plugins and
	 * built-in ones not available excluded).
	 */
	public static void updateInstalledPlugins() {
		List<String> installed = new ArrayList<>();
		List<String> unavailable = new ArrayList<>();
		addBuiltIn(tesseractAvailable, "Tesseract.zip", installed, unavailable);
		addBuiltIn(jnetPcapAvailable, "JnetPcap.zip", installed, unavailable);
		addBuiltIn(hwInfoAvailable, "HardwareInfo.zip", installed, unavailable);

		Set<IPlugin> plugins = ScreepTApplicationApi.getAvailablePlugins(PluginType.ROOT, false, false);
		if (plugins != null) {
			for (IPlugin plugin : plugins) {
				if (plugin instanceof IPluginSpeech) {
					SpeechEngines.register((IPluginSpeech) plugin);
				}
				if (!plugin.isTestPlugin() && !unavailable.contains(plugin.getPluginZipName())) {
					installed.add(plugin.getPluginZipName());
				}
			}
		}
		if (!installed.contains(SPEECH_PLUGIN_ZIP) && new File(OLD_SPEECH_PLUGIN_JAR).isFile()) {
			installed.add(SPEECH_PLUGIN_ZIP);
		}

		PluginManager.installedPluginProperties.savePropertyChecked(PluginManager.installedPluginPropsListKey,
				PropertiesManager.listToString(new ArrayList<>(installed), PluginManager.installedPluginPropsListSeparator));
	}

	private static void addBuiltIn(boolean available, String zipName, List<String> installed, List<String> unavailable) {
		(available ? installed : unavailable).add(zipName);
	}

	/** Separate key listener for emergency operations, like quitting ScreepT when it is stuck */
	public static void startSafeKeyBoardThreadListener() {
		EmergencyKillHook.install();
		new Thread(() -> KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(new SafetyScreepTShortcutsListener())).start();
	}

	private static void step(String event) {
		SCREEPT_BENCHMARKER.registerEvent(event);
	}

	private static void logBenchmark() {
		SCREEPT_BENCHMARKER.finalize();
		logger.debug("\n\n(ASYNC_MODULES_LOAD: " + GeneralConfig.ASYNC_MODULES_LOAD + ")\n\n############################\nSCREEPT_BENCHMARKER Analysys:\n\n"
				+ SCREEPT_BENCHMARKER.getSortedReportString() + "\n\n############################\n\n");
	}

	private static void printElapsed(String msg) {
		logger.info("\n\n [MAIN LOAD PROGRESS] => " + msg + " after " + (System.currentTimeMillis() - startTime)
				+ " ms (Total time from first executed line)\n");
	}
}
