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
import java.awt.Window;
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
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.apache.log4j.Logger;
import screept.general.utils.ToggleAction;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.apache.commons.io.FilenameUtils;
import org.ini4j.Wini;


import gui.commons.dialogutils.JOptionHelperExtended;
import gui.commons.dialogutils.NativeFileChooser;
import gui.commons.frameutils.utils.GuiUtilsExtended;
import gui.commons.guistyle.GUIStyleSettingsExtended;
import gui.commons.guistyle.scale.UiScaleManager;
import gui.commons.handlers.AlwaysOnTopManager;
import gui.commons.handlers.ElevatedFileDrop;
import gui.commons.handlers.EscapeToCloseHandler;
import initializer.configs.arch.InitOwner;
import initializer.configs.impl.INItializer;
import os.commons.utils.SysUtils;
import resources.GeneralConfig;
import resources.IconsPathConfigurator;
import resources.ImagesPathConfigurator;
import screept.general.utils.WindowCreator;
import screept.gui.frames.GeneralOptionsFrame;
import screept.gui.frames.GraphicPreferencesFrame;
import screept.gui.panels.ConfigurationManagerPanel;
import screept.gui.panels.CrypterPanel;
import screept.gui.panels.MatrixHomePanel;
import screept.gui.panels.TextEditor;
import screept.gui.utils.MenuHoverOpener;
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
 * {@link MenuActions}; the menu bar is {@link MainMenuBar}. The configuration autosave is
 * {@link AutosaveService}.
 */
public class MainGUI {
	// mainGUI logger
	static Logger logger = Logger.getLogger(MainGUI.class);

	public static Date now;
	static public JFrame mainFrameScreept;
	public static INItializer currentConfiguration;
	public static List<ToggleAction> toggleTopRightActions = new ArrayList<>();
	public static Image APPLICATION_MAIN_BCKG_IMAGE;
	public static Image SCREEPT_BACKGROUND_DRAGNDROP_IMAGE;
	public static Image SW_ICON;
	public static String BASE_TITLE;
	public static String currentJvmVersion = "";
	volatile public static boolean mainAppRunning = false;
	public static TextEditor textEditorPanel;
	public static CrypterPanel crypterPanel;
	public static ConfigurationManagerPanel configManagerPanel;
	public static MainGuiUtils mainGuiUtils;
	public static MainGuiManager mainGuiManager;

	/** The menu bar (composition: MainGUI is not a menu bar) */
	public final MainMenuBar menu = new MainMenuBar();

	public JFrame getMainFrame() {
		return mainFrameScreept;
	}


	/** Main application object */
	public static MainGUI mainAPP;

	public static JOptionHelperExtended dialogHelper;

	/** The shared dialog helper (tests swap {@link #dialogHelper}); never null, parentless before the main frame exists */
	public static JOptionHelperExtended dialogs() {
		JOptionHelperExtended helper = dialogHelper;
		return helper != null ? helper : new JOptionHelperExtended(null);
	}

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
	String lastDirUsed;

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
		StartupDialogs.askNameAtStartIfNotDefined(loader);
		loader.toFront();

		try {
			now = new Date();
			mainAppRunning = true;

			loader.update("Initializing graphics... ", 18);
			logger.info("Initializing main GUI-start");
			MainGUI window = new MainGUI();
			// shown only when ready (showReady): no small or unstyled frame while loading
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
				GUIStyleSettingsExtended.updateThemeByName(currentConfiguration.getGuiOpt().getPreferredThemeName());
				applyPreferredStyle();
				EscapeToCloseHandler.install(mainFrameScreept);
				AlwaysOnTopManager.install(mainFrameScreept);
				ElevatedFileDrop.install();
			});

			loader.update("Resetting last viewed panel: " + currentConfiguration.getGenOpt().getLastPanelOpened() + " ...", 80, 0);
			SwingUtilities.invokeLater(() -> {
				try {
					restoreLastPanel();
				} catch (RuntimeException | OutOfMemoryError e) { // the window must always come: without it ScreepT cannot even be closed
					logger.error("Cannot show again the last panel, home page instead", e);
					window.showHomePage();
				}
				loader.update("Restoring Gui Elements From configuration...", 99, 0);
				try {
					updateGuiFromCurrConfig();
				} catch (RuntimeException e) {
					logger.error("Cannot apply the configuration to the window", e);
				}
				SwingUtilities.invokeLater(SignalFileListener::startSignalListener);
				// the loader closes once the frame has faded in; completeStart runs off the EDT (it waits before looking for updates)
				showReady(loader, () -> completeStart(window, loader));
			});

		} catch (Exception e) {
			logger.error("Exception happened!", e);
		}
		return mainAppRunning;
	}

	/** Shows the frame already styled, with its panel, maximized on the last used monitor, fading in over the loader */
	private static void showReady(Window fadingOut, Runnable whenShown) {
		ScreenMemory.centerOnLastScreen(mainFrameScreept);
		mainFrameScreept.setExtendedState(JFrame.MAXIMIZED_BOTH);
		// dark from the first instant (the native window is cleared with this colour before Swing paints)
		mainFrameScreept.setBackground(mainFrameScreept.getContentPane().getBackground());
		mainFrameScreept.validate();
		// transparent until painted, then a short fade: no small white window growing (Windows open animation)
		screept.general.utils.WindowTransitions.showFadingIn(mainFrameScreept, fadingOut, 180, whenShown);
		if (System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).startsWith("linux")) {
			// X11 applies the state only to a shown window
			ScreenMemory.maximizeOnLastScreen(mainFrameScreept);
		}
		mainFrameScreept.toFront();
		mainFrameScreept.requestFocus();
		dialogHelper.setLastKnownLocation(mainFrameScreept.getLocation());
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
	}

	/** Files passed at start open in the text editor; otherwise the module used last is shown again */
	private static void restoreLastPanel() {
		File[] arguments = MainGuiGeneralAppStarter.argumentsFiles;
		Class<?> lastOpened = currentConfiguration.getGenOpt().getLastPanelOpened();
		// built before the window is shown (showReady comes after): the home page does not flash up and freeze
		mainGuiUtils.startInline(() -> {
			if ((arguments != null && arguments.length != 0) || lastOpened.equals(TextEditor.class)) {
				mainGuiUtils.startTextEditor(true);
			} else if (lastOpened.equals(CrypterPanel.class)) {
				mainGuiUtils.startCrypterPanel(true);
			} else if (lastOpened.equals(ConfigurationManagerPanel.class)) {
				mainGuiUtils.startConfigManagerPanel(true);
			}
		});
	}

	private static volatile boolean startCompleted;
	private static volatile boolean firstStartEver;

	/** True once the welcome question and the update checks of the start are over */
	static boolean isStartCompleted() {
		return startCompleted;
	}

	/** True if this run is the first one of the installation; meaningful once {@link #isStartCompleted()} */
	static boolean isFirstStartEver() {
		return firstStartEver;
	}

	/** Last step of the start (off the EDT): closes the loader, welcomes a new user and looks for updates if asked to */
	private static void completeStart(MainGUI window, LauncherLoaderFrame loader) {
		loader.update("Welcome to ScreepT", 100, 0);
		window.menu.startTitleUpdater();
		GuiUtils.forceToFront(mainFrameScreept, mainFrameScreept);
		// separate process: Ctrl+Shift+Alt+F4 x4 kills ScreepT even when it is frozen (started with the look and feel in use)
		screept.watchdog.KillWatchdogLauncher.start();
		warmUpWindows();

		firstStartEver = currentConfiguration.getGenOpt().isFirstAccess();
		try {
			if (firstStartEver) {
				StartupDialogs.welcomeMethodFirstTime();
			}
			checkUpdatesAtStart();

			currentConfiguration.getGenOpt().setFirstAccess(false);
			currentConfiguration.writeSingleValue(INItializer.GEN_OPT, "firstAccess", false);
		} finally {
			startCompleted = true;
		}
		if (!firstStartEver) { // else after the welcome
			screept.gui.hints.HintCenter.start(AppContext.live().navigator().sectionInFront());
		}
	}

	/**
	 * The first opening of the editor, of the preferences and of the tools was slow only because their classes were still to be
	 * loaded, with the interface blocked. Read now, off the EDT, as the list of the system fonts needed by the guide.
	 */
	private static void warmUpWindows() {
		Thread warmUp = new Thread(() -> {
			try {
				Thread.sleep(700);
				various.common.light.startup.ClassPreloader.loadNow("/startup/window_classes.txt", MainGUI.class);
				java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().getAllFonts();
				screept.general.utils.IdleMemoryTrim.runOnce();
				screept.general.utils.IdleMemoryTrim.keepLow(() -> {
					javax.swing.JFrame frame = AppContext.live().frame();
					return frame != null && (frame.getExtendedState() & java.awt.Frame.ICONIFIED) != 0;
				});
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}, "windows-warm-up");
		warmUp.setDaemon(true);
		warmUp.setPriority(Thread.MIN_PRIORITY);
		warmUp.start();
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
				startAndWait(UpdateChecker.lookForUpdates(true));
			}
			if (pluginCheck && !MainGuiGeneralAppStarter.updatesManager.updatesReadyToInstall.get()) {
				startAndWait(UpdateChecker.lookForPluginUpdates(true));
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
		menu.menuSize = currentConfiguration.getGuiOpt().getMenuFontSize();
		menu.subMenuSize = menu.menuSize - 2;

		createFrame();
		setBackgroundImage();

		MainGuiGeneralAppStarter.loaderGraphics.update("Defining handlers...", 40);
		menu.createEntries(this, actions);
		if (homePanel != null) {
			homePanel.setQuickActions(menu.homeActions());
		}

		MainGuiGeneralAppStarter.loaderGraphics.update("Adding ActionHandlers...", 50);
		installFrameHandlers();

		MainGuiGeneralAppStarter.loaderGraphics.update("Structuring menu...", 60);
		menu.structureMenuBar();
		// menus (also the nested ones) open on hover, without a click
		MenuHoverOpener.install(menu.menuBar);
		menu.disableUnsupportedEntries();
		try {
			screept.gui.hints.HintCenter.install(AppContext.live());
		} catch (RuntimeException e) {
			logger.warn("Hints not available", e); // never a reason not to start
		}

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
		mainFrameScreept.setJMenuBar(menu.menuBar);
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

	// ====================================================================== HOME PAGE AND WINDOW MODES

	/** Back to the home page; it is also what the next start shows */
	void showHomePage() {
		isOnHomePage.set(true);
		setBackgroundImage();
		menu.setTopRightTogglesEnabled(false);
		screept.gui.hints.HintCenter.enter(screept.gui.hints.HintCenter.HOME);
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
			menu.mntmFullScreenMode.setIcon(new ImageIcon(IconsPathConfigurator.ICON_LESS));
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
			menu.menuBar.setVisible(true);
			menu.mntmFullScreenMode.setIcon(new ImageIcon(IconsPathConfigurator.ICON_EXPAND));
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
				menu.menuBar.setVisible(true);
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
			menu.menuBar.setVisible(true);
		}
		menu.mntmFullScreenMode.setIcon(new ImageIcon(enable ? IconsPathConfigurator.ICON_LESS : IconsPathConfigurator.ICON_EXPAND));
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
			if (menu.mntmNewFile != null) { // at the start the page comes before the menus
				homePanel.setQuickActions(menu.homeActions());
			}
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

		File selectedFile = FileVarious.uniqueJavaObjFile(FileVarious.withExtension(fileChooser.getSelectedFile(), ".zip"));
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
		GUIStyleSettingsExtended.applyNimbusSize(null, currentConfiguration.getGuiOpt().nimbusSize);
	}

	/** Look and feel and UI scale chosen in the configuration */
	private static void applyPreferredStyle() {
		String style = currentConfiguration.getGuiOpt().getPreferredStyle();
		int nimbusSize = currentConfiguration.getGuiOpt().nimbusSize;
		if (!GUIStyleSettingsExtended.isNimbus(style)) {
			GUIStyleSettingsExtended.setStyle(style, nimbusSize);
		} else if (GUIStyleSettingsExtended.isDarkNimbus(currentConfiguration.getGuiOpt())) {
			GUIStyleSettingsExtended.setDarkNimbus(nimbusSize);
		} else {
			GUIStyleSettingsExtended.setLightNimbus(nimbusSize);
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
