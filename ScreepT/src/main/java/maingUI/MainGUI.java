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

import java.awt.Dialog.ModalExclusionType;
import java.awt.Dimension;
import java.awt.GraphicsDevice;
import java.awt.Image;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.SystemColor;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.imageio.ImageIO;
import javax.swing.AbstractAction;
import javax.swing.ImageIcon;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.apache.commons.io.FilenameUtils;
import org.ini4j.Wini;

import com.minhasKamal.ultimateCalculator.CalculatorMainApp;

import gui.commons.dialogutils.JOptionHelperExtended;
import gui.commons.dialogutils.NativeFileChooser;
import gui.commons.frameutils.utils.GuiUtilsExtended;
import gui.commons.guistyle.GUIStyelSettingsExtended;
import gui.commons.guistyle.scale.UiScaleManager;
import gui.commons.handlers.AlwaysOnTopManager;
import gui.commons.handlers.EscapeToCloseHandler;
import gui.commons.jmenu.CustomJmenuItem;
import gui.texteditor.commons.logsearch.LogSearchFrame;
import initializer.configs.arch.InitOwner;
import initializer.configs.impl.INItializer;
import os.commons.utils.SysUtils;
import resources.GeneralConfig;
import resources.IconsPathConfigurator;
import resources.ImagesPathConfigurator;
import screept.crypter.util.ScreeptUtils;
import screept.general.utils.WindowCreator;
import screept.gui.frames.GeneralOptionsFrame;
import screept.gui.frames.GraphicPreferencesFrame;
import screept.gui.frames.LanguageDialog;
import screept.gui.panels.ConfigurationManagerPanel;
import screept.gui.panels.CrypterPanel;
import screept.gui.panels.MatrixHomePanel;
import screept.gui.panels.TextEditor;
import screept.gui.panels.quicknotes.QuickNotesDrawer;
import screept.gui.utils.MenuHoverOpener;
import screept.gui.utils.filedialog.FilesAndDirectoriesManagerGUI;
import screept.gui.utils.filedialog.INIfileChoosER;
import screept.launcher.gui.utils.LauncherLoaderFrame;
import various.common.light.files.FileVarious;
import various.common.light.gui.ComponentResizer;
import various.common.light.gui.GuiUtils;
import various.common.light.gui.ScreenMemory;
import various.common.light.i18n.I18n;
import various.common.light.sounds.StartupJingle;

/**
 * The main window of ScreepT: home page, menu bar and the module shown inside it (text editor, crypter, configuration
 * manager).
 * <p>
 * Start: {@link #mainApplicationGeneral(INItializer)} (called by {@link MainGuiGeneralAppStarter}) builds the window, then
 * restores the last module, the look and feel and the update checks. The menu entries are built here and do their work in
 * {@link MenuActions}; the menu bar layout is in {@link MainGuiParent}. The configuration autosave is
 * {@link AutosaveService}.
 */
public class MainGUI extends MainGuiParent {

	/** Main application object */
	public static MainGUI mainAPP;

	public static JOptionHelperExtended dialogHelper;

	/** Files of the downloaded update (jar, manifest, folder), installed when ScreepT closes */
	static File[] updatesDownloaded = new File[3];

	/** True while the exit question is shown: a second close request does not ask again */
	public static boolean alreadyAskingForClose = false;

	/** Re-fits the current panel once the frame size settles (e.g. moved to a monitor of different size) */
	private static final Timer resizeDefaultsTimer = new Timer(200, e -> {
		if (MainGUI.mainAPP != null) {
			MainGUI.mainAPP.resizeMainFrameDefaults();
		}
	});

	public AtomicBoolean isOnHomePage = new AtomicBoolean(true);
	public AtomicBoolean isUpdating = new AtomicBoolean(false);

	/** Full screen and custom modes, depending on the loaded panel */
	public AtomicBoolean isImmersiveModeOn = new AtomicBoolean();
	public AtomicBoolean isFullScreen = new AtomicBoolean(false);

	public WindowCreator windowCreator;

	/** Animated home page (code rain drawing the logo) */
	private MatrixHomePanel homePanel;

	private final MenuActions actions = new MenuActions(this);

	/** Last folder used by "uppercase first letter of the names" */
	private String lastDirUsed;

	/** Windows full screen: the size to go back to */
	private Dimension preFullScreenSize;
	/** Linux full screen: the screen taken (null when not in full screen) and how the window was before */
	private GraphicsDevice fullScreenDevice;
	private int preFullScreenState;
	private Rectangle preFullScreenBounds;

	// ====================================================================== START

	/**
	 * Builds the main window and starts ScreepT (once: a second call does nothing).
	 *
	 * @return true when ScreepT is running
	 */
	public static boolean mainApplicationGeneral(INItializer currentConf) {
		if (mainAppRunning) {
			return true;
		}

		currentConfiguration = currentConf;
		LauncherLoaderFrame loader = MainGuiGeneralAppStarter.loaderGraphics;
		dialogHelper = new JOptionHelperExtended(loader);
		MainGuiUtils.askNameAtStartIfNotDefined(loader);
		loader.toFront();

		try {
			now = new Date();
			mainAppRunning = true;

			loader.update("Initializing graphics... ", 18);
			logger.info("Initializing main GUI-start");
			MainGUI window = new MainGUI();
			mainFrameScreept.setVisible(true);
			mainFrameScreept.setEnabled(true);
			mainGuiUtils = new MainGuiUtils(window);
			mainGuiManager = new MainGuiManager(mainGuiUtils);
			logger.info("Main GUI initialized correctly.");

			loader.update("Starting autosave modules... ", 65);
			AutosaveService.start();
			installFrameListeners();

			if (currentConfiguration.getGenOpt().isStartupSound()) {
				StartupJingle.play(currentConfiguration.getGenOpt().getGeneralVolume());
			}

			SwingUtilities.invokeLater(() -> {
				loader.update("Updating GUI style...", 75, 0);
				GUIStyelSettingsExtended.updateThemeByName(currentConfiguration.getGuiOpt().getPreferredThemeName());
				applyPreferredStyle();
				EscapeToCloseHandler.install(mainFrameScreept);
				AlwaysOnTopManager.install(mainFrameScreept);
				mainFrameScreept.toFront();
				mainFrameScreept.requestFocus();
				ScreenMemory.maximizeOnLastScreen(mainFrameScreept);
				dialogHelper.setLastKnownLocation(mainFrameScreept.getLocation());
			});

			loader.update("Resetting last viewed panel: " + currentConfiguration.getGenOpt().getLastPanelOpened() + " ...", 80, 0);
			SwingUtilities.invokeLater(() -> {
				restoreLastPanel();
				loader.update("Restoring Gui Elements From configuration...", 99, 0);
				updateGuiFromCurrConfig();
				SwingUtilities.invokeLater(MainGuiUtils::startSignalListener);
				// off the EDT: it waits before looking for updates
				GuiUtilsExtended.launchThreadSafeSwing(() -> completeStart(window, loader));
			});

		} catch (Exception e) {
			logger.error("Exception happened!", e);
		}
		return mainAppRunning;
	}

	/** The window remembers where it is (dialogs open there, next start opens there) and refits its panel when resized */
	private static void installFrameListeners() {
		mainFrameScreept.addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent windowEvent) {
				MainGuiManager.askForExit();
			}
		});

		mainFrameScreept.addComponentListener(new ComponentAdapter() {
			@Override
			public void componentMoved(ComponentEvent e) {
				SwingUtilities.invokeLater(MainGUI::rememberMovedLocation);
			}

			@Override
			public void componentResized(ComponentEvent e) {
				SwingUtilities.invokeLater(() -> {
					dialogHelper.setLastKnownLocation(mainFrameScreept.getLocation());
					ScreenMemory.remember(mainFrameScreept);
				});
				// panel sizes are computed from the frame bounds: refresh them once the resize settles
				resizeDefaultsTimer.setRepeats(false);
				resizeDefaultsTimer.restart();
			}

			@Override
			public void componentShown(ComponentEvent e) {
				SwingUtilities.invokeLater(() -> dialogHelper.setLastKnownLocation(mainFrameScreept.getLocation()));
			}
		});
	}

	private static void rememberMovedLocation() {
		Point location = mainFrameScreept.getLocation();
		dialogHelper.setLastKnownLocation(location);
		currentConfiguration.getGenOpt().setLastKnownPositionX(location.x);
		currentConfiguration.getGenOpt().setLastKnownPositionY(location.y);
		ScreenMemory.remember(mainFrameScreept);
		currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "dividerFileTreePosX",
				currentConfiguration.getTextEditorOpt().getDividerFileTreePosX());
		currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "dividerBottomPosRatio",
				String.valueOf(currentConfiguration.getTextEditorOpt().getDividerBottomPosRatio()));
		// the frame can be moved while starting up, before the text editor panel exists
		if (textEditorPanel != null && textEditorPanel.dialogHelper != null) {
			textEditorPanel.dialogHelper.setLastKnownLocation(location);
		}
		if (ScreeptUtils.dialogHelper != null) {
			ScreeptUtils.dialogHelper.setLastKnownLocation(location);
		}
	}

	/** Files passed at start open in the text editor; otherwise the module used last is shown again */
	private static void restoreLastPanel() {
		File[] arguments = MainGuiGeneralAppStarter.argumentsFiles;
		Class<?> lastOpened = currentConfiguration.getGenOpt().getLastPanelOpened();
		if ((arguments != null && arguments.length != 0) || lastOpened.equals(TextEditor.class)) {
			mainGuiUtils.startTextEditor(true);
		} else if (lastOpened.equals(CrypterPanel.class)) {
			mainGuiUtils.startCrypterPanel(true);
		} else if (lastOpened.equals(ConfigurationManagerPanel.class)) {
			mainGuiUtils.startConfigManagerPanel(true);
		}
	}

	/** Last step of the start (off the EDT): closes the loader, welcomes a new user and looks for updates if asked to */
	private static void completeStart(MainGUI window, LauncherLoaderFrame loader) {
		loader.update("Welcome to ScreepT", 100, 0);
		window.startTitleUpdater();
		GuiUtils.forceToFront(mainFrameScreept, mainFrameScreept);

		if (currentConfiguration.getGenOpt().isFirstAccess()) {
			MainGuiUtils.welcomeMethodFirstTime();
		}
		checkUpdatesAtStart();

		currentConfiguration.getGenOpt().setFirstAccess(false);
		currentConfiguration.writeSingleValue(INItializer.GEN_OPT, "firstAccess", false);
	}

	/** Software first, then plugins (not when a new version is already waiting to be installed) */
	private static void checkUpdatesAtStart() {
		boolean softwareCheck = currentConfiguration.getGenOpt().isAutomaticUpdateOn();
		boolean pluginCheck = currentConfiguration.getGenOpt().isAutomaticPluginUpdateOn();
		if (!softwareCheck && !pluginCheck) {
			return;
		}
		try {
			Thread.sleep(GeneralConfig.UPDATES_AUTOCHECK_DELAY);
			if (softwareCheck) {
				startAndWait(MainGuiUtils.lookForUpdates(true));
			}
			if (pluginCheck && !MainGuiGeneralAppStarter.updatesManager.updatesReadyToInstall.get()) {
				startAndWait(MainGuiUtils.lookForPluginUpdates(true));
			}
		} catch (Exception e) {
			logger.warn("Cannot wait " + GeneralConfig.UPDATES_AUTOCHECK_DELAY + " ms to check for updates", e);
		}
		GuiUtils.giveFocusToComponent(mainFrameScreept);
	}

	private static void startAndWait(Thread thread) throws InterruptedException {
		thread.start();
		thread.join();
	}

	// ====================================================================== WINDOW

	/** Creates the window and its menu entries (called by {@link #mainApplicationGeneral(INItializer)}) */
	public MainGUI() {
		super();
		windowCreator = new WindowCreator(this);
		mainAPP = this;
		lastDirUsed = currentConfiguration.getFileOpt().getLastSrcFolderPath();

		initialize();
		logger.info("## GUI components started");

		try {
			SW_ICON = ImageIO.read(new File(ImagesPathConfigurator.MAIN_APP_ICON));
			mainFrameScreept.setIconImage(SW_ICON);
		} catch (IOException e) {
			logger.error("Cannot read the window icon", e);
		}
	}

	private void initialize() {
		MainGuiGeneralAppStarter.loaderGraphics.update("Initializing screen properties...", 30);
		menuSize = currentConfiguration.getGuiOpt().getMenuFontSize();
		subMenuSize = menuSize - 2;

		createFrame();
		setBackgroundImage();

		MainGuiGeneralAppStarter.loaderGraphics.update("Defining handlers...", 40);
		createWindowEntries();
		createConfigurationEntries();
		createLogAndFolderEntries();
		createFileSystemEntries();
		createToolEntries();
		createHelpAndUpdateEntries();
		createModuleEntries();

		MainGuiGeneralAppStarter.loaderGraphics.update("Adding ActionHandlers...", 50);
		installFrameHandlers();

		MainGuiGeneralAppStarter.loaderGraphics.update("Structuring menu...", 60);
		structureMenuBar();
		// menus (also the nested ones) open on hover, without a click
		MenuHoverOpener.install(menuBar);
		disableUnsupportedEntries();

		// the user guide is read in the background: it opens at once when asked
		SwingUtilities.invokeLater(() -> windowCreator.newTutorialFrame(false));

		mainFrameScreept.requestFocus();
		logger.debug("MainGui instance initialized");
	}

	private void createFrame() {
		mainFrameScreept = new JFrame();
		mainFrameScreept.setEnabled(false);
		mainFrameScreept.setModalExclusionType(ModalExclusionType.TOOLKIT_EXCLUDE);
		mainFrameScreept.getContentPane().setBackground(SystemColor.windowText);
		// open directly on the last used monitor, so the frame does not flash on the primary one
		ScreenMemory.centerOnLastScreen(mainFrameScreept, 1500, 850);
		mainFrameScreept.setMinimumSize(MainGuiGeneralAppStarter.minimumSize);
		mainFrameScreept.addMouseListener(new ComponentResizer());
		mainFrameScreept.setJMenuBar(menuBar);
		mainFrameScreept.setExtendedState(JFrame.MAXIMIZED_BOTH);
		mainFrameScreept.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		dialogHelper = new JOptionHelperExtended(mainFrameScreept);
	}

	/** Panel refit on every change of the frame, menus closed when the mouse leaves them, keyboard shortcuts */
	private void installFrameHandlers() {
		mainFrameScreept.addComponentListener(new ComponentAdapter() {
			@Override
			public void componentShown(ComponentEvent e) {
				refitLater();
			}

			@Override
			public void componentResized(ComponentEvent e) {
				refitLater();
			}

			@Override
			public void componentMoved(ComponentEvent e) {
				refitLater();
			}

			@Override
			public void componentHidden(ComponentEvent e) {
				refitLater();
			}
		});
		mainFrameScreept.addMouseMotionListener(new MouseMotionAdapter() {
			@Override
			public void mouseMoved(MouseEvent e) {
				MenuSelectionManager.defaultManager().clearSelectedPath();
			}
		});
		KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(new MainGuiShortcutsListener(this));
	}

	private void refitLater() {
		SwingUtilities.invokeLater(this::resizeMainFrameDefaults);
	}

	// ====================================================================== MENU ENTRIES

	/** A menu entry; the text can be empty when the menu bar sets it later (icon-only entries) */
	@SuppressWarnings("serial")
	private static CustomJmenuItem item(String text, ActionListener action) {
		return new CustomJmenuItem(new AbstractAction(text) {
			@Override
			public void actionPerformed(ActionEvent e) {
				action.actionPerformed(e);
			}
		});
	}

	private static CustomJmenuItem item(String text, Runnable action) {
		return item(text, e -> action.run());
	}

	/** Language, pin on top, top-right toggles of the current module, resources, restart, exit, Windows context menu */
	private void createWindowEntries() {
		mntmLanguage = item("", () -> LanguageDialog.open(getMainFrame(), currentConfiguration));
		mntmPinApplicationOnTop = item("", () -> actions.togglePinOnTop(mntmPinApplicationOnTop));

		// top-right toggles, from right to left: the current module sets what they do
		for (int i = 0; i < 3; i++) {
			toggleTopRightActions.add(() -> {
			});
			final int index = i;
			mntmTopRightToggles.add(item("", () -> toggleTopRightActions.get(index).doOnClick()));
		}

		mntmOptimizeResourcesUsage = item("", () -> actions.optimizeResources(mntmOptimizeResourcesUsage));

		AtomicBoolean restarting = new AtomicBoolean();
		mntmRestart = item(I18n.t("app.restart"), MenuActions.once(restarting, () -> MainGuiManager.restartApplication(false)));
		mntmRestartAsAdmin = item(I18n.t("app.restart_as_administrator"), MenuActions.once(restarting, () -> MainGuiManager.restartApplication(true)));
		mntmExit = item(I18n.t("common.exit"), MenuActions.once(MainGuiManager::askForExit));

		mntmAddToWindowsContextmenu = item(I18n.t("app.add_to_windows_context_menu_after"), actions::addToWindowsContextMenu);
		mntmRemoveFromWindowsContextmenu = item(I18n.t("app.remove_from_windows_file_right_click"), actions::removeFromWindowsContextMenu);

		mntmFullScreenMode = item(I18n.t("app.full_screen_mode"), actions::toggleFullScreen);
		mntmImmersiveMode = item(I18n.t("app.switch_immersive_mode_on_off_press"), () -> mainGuiUtils.immersiveModeToggle());
	}

	/** Load, import, save, export, reload and reset of the configuration (ini files) and of the panels */
	private void createConfigurationEntries() {
		mntmloadPrjSub = item(I18n.t("app.load_custom_configuration"), MenuActions.once(() -> {
			INIfileChoosER.readNLoadIniFile(currentConfiguration, GeneralConfig.DEFAULT_INI_FOLDER);
			updateGuiFromCurrConfig();
		}));
		mntmImportFromOtherScreepTPrjSub = item(I18n.t("app.load_configuration_from_other_installation"),
				MenuActions.once(() -> INIfileChoosER.loadDefaultsFromOtherInstallation(false)));
		mntmSaveCurrent = item(I18n.t("app.save_current_configuration"),
				MenuActions.once(() -> INIfileChoosER.saveCurrentConf(currentConfiguration, mainFrameScreept)));
		mntmExportPrjSub = item(I18n.t("app.export_current_configuration"),
				MenuActions.once(() -> INIfileChoosER.exportIniFile(currentConfiguration, (JLabel) null)));
		mntmReloadPrjSub = item(I18n.t("app.reload_configuration"), MenuActions.once(actions::reloadDefaultConfiguration));
		mntmSaveCurrentAs = item(I18n.t("app.save_current_configuration_as_default"), MenuActions.once(actions::saveCurrentAsDefault));
		mntmloadSrcrYptDefaultConf = item(I18n.t("app.reset_original_configuration"), MenuActions.once(actions::resetOriginalConfiguration));

		mntmResetAllPanels = item(I18n.t("app.reset_all_panels"), () -> actions.resetPanel(null, "all panels", "Reset all panels?"));
		mntmResetTextEditor = item(I18n.t("app.reset_text_editor"), () -> actions.resetPanel(TextEditor.class, "File Editor", "Reset TextEditor?"));
		mntmResetCrypterPanel = item(I18n.t("app.reset_creept"), () -> actions.resetPanel(CrypterPanel.class, "Crypter", "Reset Crypter?"));
		mntmResetConfigManager = item(I18n.t("app.reset_configuration_manager"),
				() -> actions.resetPanel(ConfigurationManagerPanel.class, "Configuration Manager", "Reset Conf. Manager?"));
	}

	private void createLogAndFolderEntries() {
		mntmExportLog = item(I18n.t("app.export_event_log"), MenuActions.once(() -> mainGuiManager.exportLogs()));
		mntmEraseLogs = item(I18n.t("app.erase_logs"), MenuActions.once(actions::eraseLogs));
		mntmViewTempFolder = item(I18n.t("app.open_screept_temp_folder"),
				() -> GuiUtilsExtended.openInFileSystem(GeneralConfig.F_USER_PERSONAL_DIR_SCREEPT_FOLDER_VERSION));
		mntmOpenInstallationFolder = item(I18n.t("app.open_current_installation_folder"), actions::openInstallationFolder);
	}

	/** Bulk operations on folders */
	private void createFileSystemEntries() {
		mntmTouppercaseDirectory = item(I18n.t("app.uppercase_first_letter_files_directories"),
				MenuActions.once(() -> lastDirUsed = FilesAndDirectoriesManagerGUI.renameFirstLetterDirNames(mainFrameScreept, lastDirUsed)));
		mntmDeleteDirectoryContentByExtension = item(I18n.t("app.delete_directory_s_content_by_extension"),
				MenuActions.once(() -> FilesAndDirectoriesManagerGUI.deleteContentByExtension(mainFrameScreept, currentConfiguration)));
		mntmDeleteDirectoryAllContentRecursive = item(I18n.t("app.delete_directory_s_content_all_except"),
				MenuActions.once(() -> FilesAndDirectoriesManagerGUI.deleteAllContent(mainFrameScreept, currentConfiguration)));
		mntmEmptyDirectoryRecursive = item(I18n.t("app.empty_all_content_doesn_t_delete"),
				MenuActions.once(() -> FilesAndDirectoriesManagerGUI.deleteOnlyFilesInFolder(mainFrameScreept, currentConfiguration)));
		mntmMakeDirsFromPath = item(I18n.t("app.create_directory_from_string_path"),
				MenuActions.once(() -> FilesAndDirectoriesManagerGUI.makeDirsFromPath(mainFrameScreept, currentConfiguration)));
		mntmCopyDirStructure = item(I18n.t("app.copy_directory_structure_copy_folders_not"),
				MenuActions.once(() -> FilesAndDirectoriesManagerGUI.copyDirStructure(mainFrameScreept, currentConfiguration)));
	}

	/** Entries that open a tool in its own window */
	private void createToolEntries() {
		mntmCustomizeUIView = item(I18n.t("app.customize_graphics"), () -> windowCreator.newGraphicPreferencesFrame());
		mntmGenOpt = item(I18n.t("app.general_options"), () -> windowCreator.newGeneralOptionsFrame());
		// the launcher in "settings only" mode: its options (Java, memory, log level, hide at start...) without leaving ScreepT
		mntmLauncherSettings = item(I18n.t("app.launcher_settings"), MainGuiManager::openLauncherSettings);
		mntmThemeEditor = item(I18n.t("app.color_theme_editor"), () -> windowCreator.newSchemeManager());

		mntmgenerateKeyImageSub = item(I18n.t("app.generate_key_image"), () -> windowCreator.newKeyGenFrame());
		mntmgenerateKeyPswSub = item(I18n.t("app.generate_password"), () -> windowCreator.newGeneratePassordFrame(null));
		mntmViewKeyDictionary = item(I18n.t("app.view_key_dictionary"), () -> windowCreator.newKeyDIctionaryFrame());
		mntmTxtEditorImpExpCryptedWkspc = item(I18n.t("app.import_export_crypted_workspace"), () -> windowCreator.newImportExportCryptWorkspace());

		mntmFileSearch = item(I18n.t("app.search_text_into_files"), () -> windowCreator.fileContentSearch());
		mntmFileContentSearch = item(I18n.t("app.file_content_search"), () -> windowCreator.fileContentSearch());
		mntmFileQuickSearch = item(I18n.t("app.file_name_quick_search"), () -> mainGuiUtils.openQuickSearchIntoWorkspace());
		mntmLogSearch = item(I18n.t("common.logsearch"), () -> LogSearchFrame.open(getMainFrame(), null));

		mntmnetInfo = item(I18n.t("common.network_info"), () -> windowCreator.newNetInfoFrame());
		mntmhwInfo = item(I18n.t("app.system_info"), () -> windowCreator.newHwInfoFrame());
		mntmHashChecker = item(I18n.t("app.file_hash_checker"), () -> windowCreator.newHashChecker());
		mntmClipboardStandalone = item(I18n.t("app.clipboard_tool"), () -> windowCreator.newClipboardFrame());
		mntmCalculator = item(I18n.t("app.calculator"), () -> CalculatorMainApp.getInstance(getMainFrame()));
		mntmShellStandalone = item(I18n.t("app.system_console"), () -> windowCreator.newShellFrame(true));
		mntmColorPicker = item(I18n.t("app.color_picker"), () -> windowCreator.newColorPickerFrame());
		mntmImageViewer = item(I18n.t("common.image_studio"), actions::openImageStudio);
		// right-side drawer: to-do list with autosave
		mntmQuickNotes = item(I18n.t("app.quick_notes"), () -> QuickNotesDrawer.getInstance(getMainFrame()).toggle());
	}

	private void createHelpAndUpdateEntries() {
		mntmAboutScreept = item(I18n.t("app.about_screept"), () -> windowCreator.newAboutSectionFrame());
		mntmLicenseScreept = item(I18n.t("app.license_screept"), () -> windowCreator.newLicenseFrame(false, false));
		mntmChangeLog = item(I18n.t("app.what_s_new_changelog"), () -> windowCreator.newChangeLogFrame());
		mntmUserDocumentation = item(I18n.t("app.user_guide"), () -> windowCreator.newTutorialFrame(true));
		mntmViewWebsite = item(I18n.t("app.visit_website"), () -> SysUtils.openUrlInBrowser("https://" + GeneralConfig.WEBSITE));

		mntmLookForUpdates = item(I18n.t("app.check_for_software_updates"), () -> MainGuiUtils.lookForUpdates(false).start());
		mntmUpdateAllPlugins = item(I18n.t("app.update_all_plugins"), () -> MainGuiUtils.lookForPluginUpdates(false).start());
		mntmLookForPlugins = item(I18n.t("app.install_plugins"), actions::openPluginManager);
	}

	/** Entries that show a module inside the main window */
	private void createModuleEntries() {
		mntmCreepter = item(I18n.t("app.creepter_module_crypt_and_decrypt_files"), () -> mainGuiUtils.startCrypterPanel(false));
		mntmInspectCurrentConfiguration = item(I18n.t("app.configuration_manager_module"), () -> mainGuiUtils.startConfigManagerPanel(false));
		mntmTextEditor = item(I18n.t("app.text_editor_module"), () -> mainGuiUtils.startTextEditor(false));
		mntmReturnToWelcome = item(I18n.t("app.return_to_welcome_page"), this::showHomePage);
	}

	/** Hardware info needs a JVM it supports and its tool installed */
	private void disableUnsupportedEntries() {
		if (!MainGuiUtils.checkJavaVersionMaxCompatibility()) {
			mntmhwInfo.setEnabled(false);
			mntmhwInfo.setToolTipText("This option is unsupported with current JVM version (" + currentJvmVersion
					+ "). Run with version under Max JVM version supported to use this functionality (Max allowed: "
					+ GeneralConfig.MAX_JVM_COMPLETE_COMPATIBILITY + ")");
		} else if (!MainGuiGeneralAppStarter.hwInfoAvailable) {
			mntmhwInfo.setEnabled(false);
			mntmhwInfo.setToolTipText(I18n.t("app.hardware_info_tool_not_found_in"));
		}
	}

	// ====================================================================== HOME PAGE AND WINDOW MODES

	/** Back to the home page; it is also what the next start shows */
	private void showHomePage() {
		isOnHomePage.set(true);
		setBackgroundImage();
		setTopRightTogglesEnabled(false);
		currentConfiguration.getGenOpt().setLastPanelOpened(MainGUI.class);
		currentConfiguration.writeSingleValue(INItializer.GEN_OPT, "lastPanelOpened", MainGUI.class.getCanonicalName());
	}

	public void setFullScreenEnabled(boolean enable) {
		if (SysUtils.getOsInfoLazy().isLinux()) {
			setLinuxFullScreen(enable);
		} else if (enable) {
			mainFrameScreept.dispose();
			preFullScreenSize = GuiUtilsExtended.makeFullScreen(mainFrameScreept);
			mainFrameScreept.setSize(preFullScreenSize);
			mainFrameScreept.setMinimumSize(GuiUtilsExtended.getScreenSize(mainFrameScreept));
			mainFrameScreept.setLocationRelativeTo(mainFrameScreept);
			mainFrameScreept.setVisible(true);
			isFullScreen.set(true);
			mntmFullScreenMode.setIcon(new ImageIcon(IconsPathConfigurator.ICON_LESS));
		} else {
			if (preFullScreenSize == null) {
				preFullScreenSize = GuiUtilsExtended.getScreenSize(mainFrameScreept);
			}
			mainFrameScreept.dispose();
			mainFrameScreept.setUndecorated(false);
			mainFrameScreept.setLocationRelativeTo(mainFrameScreept);
			mainFrameScreept.setSize(preFullScreenSize);
			mainFrameScreept.setVisible(true);
			isFullScreen.set(false);
			menuBar.setVisible(true);
			mntmFullScreenMode.setIcon(new ImageIcon(IconsPathConfigurator.ICON_EXPAND));
		}
		resizeMainFrameDefaults();
	}

	/**
	 * On Linux the window is never destroyed and created again (it did not come back): the window manager is asked to show
	 * the same one in full screen.
	 */
	private void setLinuxFullScreen(boolean enable) {
		if (enable && fullScreenDevice == null) {
			preFullScreenState = mainFrameScreept.getExtendedState();
			preFullScreenBounds = mainFrameScreept.getBounds();
			GraphicsDevice device = mainFrameScreept.getGraphicsConfiguration().getDevice();
			logger.info("Linux full screen: supported=" + device.isFullScreenSupported() + ", session="
					+ System.getenv("XDG_SESSION_TYPE") + ", desktop=" + System.getenv("XDG_CURRENT_DESKTOP"));
			try {
				device.setFullScreenWindow(mainFrameScreept);
				fullScreenDevice = device;
			} catch (Throwable e) {
				// whatever happens the window must stay visible
				logger.error("Cannot enter full screen", e);
				device.setFullScreenWindow(null);
				mainFrameScreept.setVisible(true);
				menuBar.setVisible(true);
				return;
			}
		} else if (!enable && fullScreenDevice != null) {
			fullScreenDevice.setFullScreenWindow(null);
			fullScreenDevice = null;
			if ((preFullScreenState & JFrame.MAXIMIZED_BOTH) == JFrame.MAXIMIZED_BOTH) {
				mainFrameScreept.setExtendedState(preFullScreenState);
			} else {
				mainFrameScreept.setBounds(preFullScreenBounds);
			}
		}
		isFullScreen.set(enable);
		if (!enable) {
			menuBar.setVisible(true);
		}
		mntmFullScreenMode.setIcon(new ImageIcon(enable ? IconsPathConfigurator.ICON_LESS : IconsPathConfigurator.ICON_EXPAND));
	}

	/** Minimum size and layout of the module shown (text editor and crypter have their own) */
	public void resizeMainFrameDefaults() {
		mainFrameScreept.setMinimumSize(MainGuiGeneralAppStarter.minimumSize);
		Object shown = mainFrameScreept.getContentPane().getComponent(0);
		if (shown instanceof TextEditor) {
			mainFrameScreept.setMinimumSize(MainGuiGeneralAppStarter.minimumSizeTextEditor);
			textEditorPanel.textEditorUtils.resizeFrameToDefault(mainAPP);
		} else if (shown instanceof CrypterPanel) {
			mainFrameScreept.setMinimumSize(MainGuiGeneralAppStarter.minimumSizeCrypter);
			crypterPanel.resizeFrameToDefault(mainAPP);
		}
	}

	public void readBackgroundImage() throws IOException {
		// kept at full size: MatrixHomePanel fits it to the window
		APPLICATION_MAIN_BCKG_IMAGE = ImageIO.read(new File(ImagesPathConfigurator.IMAGE_LOGO_AM_MAIN));

		BufferedImage screeptImageDnD = ImageIO.read(new File(ImagesPathConfigurator.IMAGE_BCKG_DRAGNDROP));
		SCREEPT_BACKGROUND_DRAGNDROP_IMAGE = screeptImageDnD.getScaledInstance(screeptImageDnD.getWidth(),
				screeptImageDnD.getHeight(), Image.SCALE_SMOOTH);
	}

	/** Replays the code rain of the home page (no effect when another section is shown) */
	public void replayHomeAnimation() {
		if (homePanel != null && homePanel.isShowing()) {
			homePanel.replay();
		}
	}

	/** Shows the home page: an animated "terminal" background, a code rain that draws the home image */
	public void setBackgroundImage() {
		try {
			if (APPLICATION_MAIN_BCKG_IMAGE == null) {
				readBackgroundImage();
			}
			homePanel = new MatrixHomePanel(APPLICATION_MAIN_BCKG_IMAGE);
			JPanel contentPane = (JPanel) mainFrameScreept.getContentPane();
			contentPane.removeAll();
			contentPane.add(homePanel);
			contentPane.revalidate();
			contentPane.repaint();
		} catch (IOException e) {
			logger.error("Cannot read the home page image", e);
		}
	}

	// ====================================================================== CONFIGURATION AND UTILITIES

	/** Asks where to export the log (a zip file); null if cancelled or not valid */
	public static File fileLogWriteDialog(JFrame parent) {
		now = new Date();
		String defName = "ScreepT_Execution_Log_" + new SimpleDateFormat("yyyy_MM_dd_@_HH-mm-ss").format(now) + ".zip";

		JFileChooser fileChooser = new NativeFileChooser();
		fileChooser.setDialogTitle("Export Log File");
		fileChooser.setSelectedFile(new File(defName));
		fileChooser.setCurrentDirectory(new File(currentConfiguration.getFileOpt().getLastDstFolderPath()));
		if (fileChooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
			return null; // cancelled by user
		}

		File selectedFile = FileVarious.uniqueJavaObjFile(FileVarious.changeExtension(fileChooser.getSelectedFile(), ".zip"));
		if (selectedFile == null || !FilenameUtils.getExtension(selectedFile.getName()).equalsIgnoreCase("zip")) {
			dialogHelper.error(I18n.t("app.please_specify_a_valid_zip_file"), "Wrong File format");
			return null;
		}
		currentConfiguration.getFileOpt().setLastDstFolderPath(selectedFile.getAbsolutePath());
		return selectedFile;
	}

	/** Refreshes every open module and options window from the current configuration, then the look and feel */
	public static void updateGuiFromCurrConfig() {
		if (textEditorPanel != null && mainGuiUtils.isTextEditorActive(false)) {
			textEditorPanel.initGuiFromConfig(true, true);
		}
		if (crypterPanel != null && mainGuiUtils.isCrypterActive(false)) {
			crypterPanel.initGuiFromConfig();
		}
		if (configManagerPanel != null && mainGuiUtils.isConfManagerActive(false)) {
			configManagerPanel.initGuiFromConfig();
		}
		if (GraphicPreferencesFrame.singletonInstance != null && GraphicPreferencesFrame.singletonInstance.isVisible()) {
			GraphicPreferencesFrame.singletonInstance.initGuiFromConfig();
		}
		if (GeneralOptionsFrame.singletonInstance != null && GeneralOptionsFrame.singletonInstance.isVisible()) {
			GeneralOptionsFrame.singletonInstance.initGuiFromConfig();
		}
		if (textEditorPanel != null) {
			textEditorPanel.getCurrentTabEditor().applyStyleToTabs();
		}
		applyPreferredStyle();
		GUIStyelSettingsExtended.applyNimbusSize(null, currentConfiguration.getGuiOpt().nimbusSize);
	}

	/** Look and feel and UI scale chosen in the configuration */
	private static void applyPreferredStyle() {
		String style = currentConfiguration.getGuiOpt().getPreferredStyle();
		int nimbusSize = currentConfiguration.getGuiOpt().nimbusSize;
		if (!GUIStyelSettingsExtended.isNimbus(style)) {
			GUIStyelSettingsExtended.setStyle(style, nimbusSize);
		} else if (GUIStyelSettingsExtended.isDarkNimbus(currentConfiguration.getGuiOpt())) {
			GUIStyelSettingsExtended.setDarkNimbus(nimbusSize);
		} else {
			GUIStyelSettingsExtended.setLightNimbus(nimbusSize);
		}
		UiScaleManager.apply(currentConfiguration.getGuiOpt());
	}

	public CrypterPanel getPanelCrypter() {
		return crypterPanel;
	}

	public static void setPanelCrypter(CrypterPanel panelCrypter) {
		crypterPanel = panelCrypter;
	}

	/** The current configuration, or the default ini when ScreepT has not loaded one yet */
	public static InitOwner getCurrentConfInterface() {
		return () -> {
			try {
				return (currentConfiguration != null) ? currentConfiguration : new INItializer(new Wini(new File(GeneralConfig.DEFAULT_INI)));
			} catch (IOException e) {
				return new INItializer();
			}
		};
	}
}
