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

import gui.commons.office.OfficeViewer;

import gui.commons.cli.CliSetupDialog;
import gui.commons.help.GuideAnchors;
import gui.commons.help.GuideHelp;
import gui.commons.help.HelpIcon;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.JComponent;
import javax.swing.AbstractAction;
import javax.swing.Icon;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import com.minhasKamal.ultimateCalculator.CalculatorMainApp;
import gui.texteditor.commons.logsearch.LogSearchFrame;
import gui.texteditor.commons.diskusage.DiskUsageFrame;
import os.commons.utils.SysUtils;
import screept.gui.frames.GraphicPreferencesFrame;
import screept.gui.hints.HintCenter;
import screept.gui.panels.home.HomeTerminalSession;
import screept.gui.speech.SpeechStudioFrame;
import screept.gui.frames.LanguageDialog;
import screept.gui.panels.ConfigurationManagerPanel;
import screept.gui.panels.CrypterPanel;
import screept.gui.panels.quicknotes.QuickNotesDrawer;
import screept.gui.utils.filedialog.FilesAndDirectoriesManagerGUI;
import screept.gui.utils.filedialog.INIfileChoosER;
import various.common.light.i18n.I18n;
import static java.awt.Event.ALT_MASK;
import static various.common.light.gui.ShortcutKeys.MENU_MASK;
import static java.awt.Event.SHIFT_MASK;

import java.awt.Component;
import java.awt.ComponentOrientation;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.Vector;

import javax.swing.ImageIcon;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JSeparator;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;
import java.util.function.Supplier;
import javax.swing.UIManager;
import javax.swing.ToolTipManager;
import javax.swing.text.JTextComponent;

import org.apache.log4j.Logger;

import gui.commons.frameutils.utils.GuiUtilsExtended;
import gui.commons.jmenu.BrowserOpenerMenu;
import gui.commons.label.ResourceUsageLabel;
import gui.commons.label.JavaVersionLabel;
import gui.commons.jmenu.CustomJmenuItem;
import gui.texteditor.commons.om.TabTextEditorObject;
import gui.texteditor.commons.tabbededitor.CustomTabbedEditor;
import initializer.configs.impl.INItializer;
import os.commons.om.OSinfo;
import plugin.api.AbstractPluginApplicationApi.PluginType;
import plugin.external.arch.IPlugin;
import plugin.external.arch.IPluginParentExecutor.FunctionType;
import resources.GeneralConfig;
import multimedia.conversion.media.ui.MediaConverterFrame;
import multimedia.conversion.media.ui.MediaPlayerPanel;
import multimedia.conversion.speech.IPluginSpeech;
import resources.IconsPathConfigurator;
import screept.gui.panels.TextEditor;
import screept.gui.panels.home.HomeActions;
import screept.gui.panels.subpanels.texteditor.toolbar.EditorIcons;
import screept.gui.utils.BetaNotice;
import screept.plugins.ScreepTApplicationApi;
import various.common.light.files.DriveFinder;
import various.common.light.files.om.FileNamed;
import various.common.light.gui.Fonts;
import various.common.light.gui.GuiUtils;
import various.common.light.gui.MenuSetter;
import various.common.light.om.LimitedConcurrentList;
import screept.general.utils.ProcessRights;

/**
 * Menu bar of the main window: menus, items, top-right toggles, recent files/workspaces lists.
 * Owned by {@link MainGUI} (composition): MainGUI creates the items and wires the actions.
 */
public class MainMenuBar {

	// mainGUI logger
	static Logger logger = Logger.getLogger(MainMenuBar.class);

	// date used for log operations

	// the main frame for placing the content

	// this file is the abstraction of the current settings used by various sub-programs and application of this main_GUI.
	// if you need to get or set current configuration in volatile memory, then use pojo's mapped in this object, please.


	//////////////////////GENERAL STATIC ELEMENTS /////////////////////////
	////////////////////////////////////////////////////////////////////////


	// INITIALIZE FONTS BY TYPE
	Font menuBarFont;
	Font subMenuFont;
	Font menuItemFont;

	// AUTHOR AND GENERAL INFORMATIONS

	// STATIC MAIN IMAGES REFERENCES


	// JVM VERSION INIT

	// RUNNING FLAG

	// MENU ITEMS
	int menuSize;
	int subMenuSize;

	public JMenuBar menuBar;

	JMenu mnFile;
	JMenu mnPreferences;
	JMenu mnCryptoSteg;
	JMenu mnTextEditor;
		JMenu mnLastOpenedFile;
		JMenu mnLastWorkspaces;
		public JMenu menuStringActions;
		public BrowserOpenerMenu menuBrowserOpenerActions;

	JMenu mnVarious;
	JMenu mnFilesAndDirectories;
	JMenu mnConfiguration;
	JMenu mnPlugins;
		CustomJmenuItem mntmLookForPlugins;
		CustomJmenuItem mntmUpdateAllPlugins;
	JMenu mnHelp;
		JMenu mnrestartPanel;
		JMenu mnLogsAndFolders;
		JMenu mnWindowsRegistry;

			// Top-right elements
			JMenuItem mntmpadding = new JMenuItem();
			ResourceUsageLabel resourceUsageLabel = new ResourceUsageLabel();
			JavaVersionLabel javaVersionLabel = new JavaVersionLabel();
			List<JMenuItem> mntmTopRightToggles = new ArrayList<JMenuItem>();
			JMenuItem mntmpadding2 = new JMenuItem();
			JMenuItem mntmOptimizeResourcesUsage;
			JMenuItem mntmPinApplicationOnTop;
			JMenuItem mntmLanguage;
			JMenuItem mntmRights;
			JMenuItem mntmContextHelp;

	CustomJmenuItem mntmNewFile;
	CustomJmenuItem mntmOpenFile;
	CustomJmenuItem mntmSaveFile;
	CustomJmenuItem mntmSaveFileAs;
	static CustomJmenuItem mntmInspectCurrentConfiguration;
	CustomJmenuItem mntmloadPrjSub;
	CustomJmenuItem mntmImportFromOtherScreepTPrjSub;
	CustomJmenuItem mntmExportPrjSub;
	CustomJmenuItem mntmReloadPrjSub;
	CustomJmenuItem mntmSaveCurrent;
	CustomJmenuItem mntmSaveCurrentAs;
	CustomJmenuItem mntmloadSrcrYptDefaultConf;
	CustomJmenuItem mntmExit;
	CustomJmenuItem mntmRestart;
	CustomJmenuItem mntmRestartAsAdmin;
	CustomJmenuItem mntmUserDocumentation;
	CustomJmenuItem mntmTeachMe;
	CustomJmenuItem mntmCommandLine;
	CustomJmenuItem mntmGenOpt;
	CustomJmenuItem mntmLauncherSettings;
	CustomJmenuItem mntmCustomizeUIView;
	public CustomJmenuItem mntmFullScreenMode;
	public CustomJmenuItem mntmImmersiveMode;
	static CustomJmenuItem mntmCreepter;
	CustomJmenuItem mntmgenerateKeyPswSub;
	CustomJmenuItem mntmgenerateKeyImageSub;
	CustomJmenuItem mntmViewKeyDictionary;
	CustomJmenuItem mntmPasswordVault;
	CustomJmenuItem mntmOfficeViewer;
	static CustomJmenuItem mntmTextEditor;
	static CustomJmenuItem mntmFileSearch;
	public CustomJmenuItem mntmFileQuickSearch;
	public CustomJmenuItem mntmTxtEditorImpExpCryptedWkspc;
	static CustomJmenuItem mntmThemeEditor;
	CustomJmenuItem mntmnetInfo;
	CustomJmenuItem mntmhwInfo;
	CustomJmenuItem mntmHashChecker;
	CustomJmenuItem mntmColorPicker;
	CustomJmenuItem mntmClipboardStandalone;
	CustomJmenuItem mntmCalculator;
	CustomJmenuItem mntmQuickNotes;
	CustomJmenuItem mntmLinkChat;
	CustomJmenuItem mntmKeys;
	CustomJmenuItem mntmShellStandalone;
	CustomJmenuItem mntmFileContentSearch;
	CustomJmenuItem mntmLogSearch;
	CustomJmenuItem mntmDiskUsage;
	CustomJmenuItem mntmMediaPlayer;
	CustomJmenuItem mntmMediaConverter;
	CustomJmenuItem mntmImageViewer;
	CustomJmenuItem mntmTouppercaseDirectory;
	CustomJmenuItem mntmDeleteDirectoryContentByExtension;
	CustomJmenuItem mntmDeleteDirectoryAllContentRecursive;
	CustomJmenuItem mntmEmptyDirectoryRecursive;
	CustomJmenuItem mntmMakeDirsFromPath;
	CustomJmenuItem mntmCopyDirStructure;
	CustomJmenuItem mntmReturnToWelcome;
	CustomJmenuItem mntmAboutScreept;
	CustomJmenuItem mntmAuthenticity;
	CustomJmenuItem mntmLicenseScreept;
	CustomJmenuItem mntmChangeLog;
	CustomJmenuItem mntmExportLog;
	CustomJmenuItem mntmViewTempFolder;
	CustomJmenuItem mntmOpenInstallationFolder;
	CustomJmenuItem mntmEraseLogs;
	CustomJmenuItem mntmViewWebsite;
	CustomJmenuItem mntmPrivacy;
	CustomJmenuItem mntmLookForUpdates;
	CustomJmenuItem mntmResetAllPanels;
	CustomJmenuItem mntmResetTextEditor;
	CustomJmenuItem mntmResetConfigManager;
	CustomJmenuItem mntmResetCrypterPanel;
	CustomJmenuItem mntmAddToWindowsContextmenu;
	CustomJmenuItem mntmRemoveFromWindowsContextmenu;

	// PANELS THAT OPEN IN THE MAIN FRAME


	// PARENT CONSTRUCTOR
	private final AppContext ctx;

	public MainMenuBar() {
		this(AppContext.live());
	}

	/** With an explicit application context (tests can pass a fake) */
	public MainMenuBar(AppContext ctx) {
		// INIT MENU and MAIN-BAR SUMBMENUS
        menuBar = new ResponsiveMenuBar();
		menuBar.setOpaque(true);

		mnFile = new JMenu(I18n.t("common.file"));
			mnConfiguration = new JMenu(I18n.t("app.configuration_menu"));
		mnPreferences = new JMenu(I18n.t("app.preferences"));
		mnCryptoSteg = new JMenu("CreepT");
		mnTextEditor = new JMenu(I18n.t("app.text_editor"));
			mnLastWorkspaces = new JMenu(I18n.t("app.last_selected_workspaces"));
			mnLastOpenedFile = new JMenu(I18n.t("app.last_opened_files"));
			menuStringActions = new JMenu(I18n.t("common.text_transformation"));
			menuBrowserOpenerActions = new BrowserOpenerMenu("Open with browser", (Insets)null, (Font)null, () -> {
				try {
					return getSafeTextEditorCurrentTabObject().loadedFile.getCanonicalPath();
				} catch (IOException e1) {
					return null;
				}
			});

		mnVarious = new JMenu(I18n.t("app.various"));
			mnFilesAndDirectories = new JMenu(I18n.t("app.files_and_directories"));
		mnPlugins = new JMenu(I18n.t("common.plugins"));
		mnHelp = new JMenu(I18n.t("app.help"));
			mnLogsAndFolders = new JMenu(I18n.t("app.logs_and_folders"));
			mnrestartPanel = new JMenu(I18n.t("app.reset_panels"));
			mnWindowsRegistry = new JMenu(I18n.t("app.windows_contextual_menu_management"));

		// JMenuItems are initialized inside MainGUI Constructor, where they are linked to actions - See MainGUIParent for further details on items
		this.ctx = ctx;
	}

	/******************  BEGIN UTILITY METHODS  *****************************/

	/**
	 *  Updates the title displayed on top of main app window
	 */
	public void startTitleUpdater() {
		// TITLE UPDATER - Thread that refreshes every second the username of the title
		new Thread(new Runnable() {
			@Override
			public void run() {

				logger.info("## TITLE UPDATER started.");

				while (MainGUI.mainAppRunning) {

					MainGUI.BASE_TITLE = ProcessRights.current().titlePrefix() + I18n.fmt("ui.user_is_using_app", ctx.config().getGenOpt().getUserName(), GeneralConfig.APPLICATION_NAME);

					if(ctx.navigator().isTextEditorActive(false)) {
						ctx.frame().setTitle(MainGUI.BASE_TITLE + " - " + I18n.t("app.text_editor"));

					} else if(ctx.navigator().isCrypterActive(false)) {
						ctx.frame().setTitle(MainGUI.BASE_TITLE + " - Crypter");

					} else if(ctx.navigator().isConfManagerActive(false)) {
						ctx.frame().setTitle(MainGUI.BASE_TITLE + " - " + I18n.t("cfg.configuration_manager"));

					} else {
						ctx.frame().setTitle(MainGUI.BASE_TITLE);
					}
					try {
						Thread.sleep(GeneralConfig.TITLE_REFRESH_TIME);
					} catch (InterruptedException e) {
						ctx.frame().setTitle(GeneralConfig.APPLICATION_NAME+" - A.M. development");
					}
				}
			}
		}).start();
	}

	/** Size of the icons on the right of the bar, compared with their images */
	private static final double TOP_RIGHT_ICON_SCALE = 0.82;
	private static final int RIGHTS_TIP_MS = 60000;

	/******************  BEGIN MAIN MENU-BAR SETUP  *****************************/

	void sizeTopRightElement(JMenuItem topRightItem, Dimension dimension) {
		topRightItem.setMinimumSize(dimension);
		topRightItem.setPreferredSize(dimension);
		topRightItem.setMaximumSize(dimension);
		topRightItem.setOpaque(false);
		// whatever icon it gets, also later (pin, panels shown or hidden), is drawn a little smaller
		topRightItem.addPropertyChangeListener(AbstractButton.ICON_CHANGED_PROPERTY, e -> shrinkIcon(topRightItem));
		shrinkIcon(topRightItem);
	}

	private static void shrinkIcon(JMenuItem entry) {
		Icon icon = entry.getIcon();
		if (icon != null && !(icon instanceof SmallerIcon)) {
			entry.setIcon(new SmallerIcon(icon, TOP_RIGHT_ICON_SCALE));
		}
	}

	public void setTopRightTogglesEnabled(boolean visible) {
		for(JMenuItem toggle : mntmTopRightToggles)
			toggle.setVisible(visible);
	}

	public void setTopRightToggleVisible(boolean visible, int index) {
		if (index < mntmTopRightToggles.size())
			mntmTopRightToggles.get(index).setVisible(visible);
	}

	public void setTopRightToggleTooltip(String tooltip, int index) {
		if (index < mntmTopRightToggles.size())
			mntmTopRightToggles.get(index).setToolTipText(tooltip);
	}

	public void setTopRightToggleIcon(ImageIcon icon, int index) {
		if (index < mntmTopRightToggles.size())
			mntmTopRightToggles.get(index).setIcon(icon);
	}

	private void stylePaddings() {
		// prepare padding to right for pinApplication
		mntmpadding.setComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
		mntmpadding.setMaximumSize(new Dimension(5000, 20));
		mntmpadding.setMinimumSize(new Dimension(20, 20));
		mntmpadding.setEnabled(false);

		mntmpadding2.setComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT); // ONLY TO PAD RIGHT Pin On Top
		mntmpadding2.setMaximumSize(new Dimension(20, 20));
		mntmpadding2.setPreferredSize(new Dimension(20, 20));
		mntmpadding2.setMinimumSize(new Dimension(20, 20));
		mntmpadding2.setEnabled(false);
	}

	void structureMenuBar() {

		// CREATE MENU-BAR STRUCTURE
		Insets mainMargin = new Insets(4, 1, 4, 1);
		menuBar.setMargin(mainMargin);

		stylePaddings();

		for(JMenuItem toggle : mntmTopRightToggles)
			sizeTopRightElement(toggle, new Dimension(36, 25));

		sizeTopRightElement(mntmOptimizeResourcesUsage, new Dimension(36, 25));
		sizeTopRightElement(mntmRights, new Dimension(36, 25));
		sizeTopRightElement(mntmLanguage, new Dimension(36, 25));
		sizeTopRightElement(mntmPinApplicationOnTop, new Dimension(36, 25));
		sizeTopRightElement(mntmContextHelp, new Dimension(36, 25));


		Insets menuEntryMargin = new Insets(0, 0, 0, 8);
		menuBar.add(mnFile);
		mnFile.setMargin(menuEntryMargin);
		menuBar.add(mnPreferences);
		mnPreferences.setMargin(menuEntryMargin);
		menuBar.add(mnCryptoSteg);
		mnCryptoSteg.setMargin(menuEntryMargin);
		menuBar.add(mnTextEditor);
		mnTextEditor.setMargin(menuEntryMargin);
		menuBar.add(mnVarious);
		mnVarious.setMargin(menuEntryMargin);
		menuBar.add(mnPlugins);
		mnPlugins.setMargin(menuEntryMargin);
		menuBar.add(mnHelp);
		mnHelp.setMargin(menuEntryMargin);

		menuBar.add(mntmpadding);
		// live CPU/RAM usage, next to the global toggles
		menuBar.add(javaVersionLabel);
		menuBar.add(resourceUsageLabel);
		// narrow window: these go (and come back), the icons on the right stay
		((ResponsiveMenuBar) menuBar).setOptional(mntmpadding, resourceUsageLabel, javaVersionLabel);
		// pencil right next to the maximum memory of ScreepT (not of the PC): change it, saved in the launcher settings
		resourceUsageLabel.setMemoryEditAction(() -> screept.gui.frames.MemorySettingsDialog.show(ctx.frame()));

		for(int i = mntmTopRightToggles.size() - 1; i >= 0; i--) {
			menuBar.add(mntmTopRightToggles.get(i));
			mntmTopRightToggles.get(i).setMargin(menuEntryMargin);
		}

		menuBar.add(mntmpadding2);

		menuBar.add(mntmOptimizeResourcesUsage);
		mntmOptimizeResourcesUsage.setMargin(menuEntryMargin);
		menuBar.add(mntmRights);
		mntmRights.setMargin(menuEntryMargin);
		menuBar.add(mntmLanguage);
		mntmLanguage.setMargin(menuEntryMargin);
		menuBar.add(mntmPinApplicationOnTop);
		mntmPinApplicationOnTop.setMargin(menuEntryMargin);
		menuBar.add(mntmContextHelp);
		mntmContextHelp.setMargin(menuEntryMargin);

			// SUB-MENU
			mnFile.add(mntmNewFile);
			mnFile.add(mntmOpenFile);
			mnFile.add(new JSeparator());
			mnFile.add(mntmSaveFile);
			mnFile.add(mntmSaveFileAs);
			mnFile.add(new JSeparator());
			mnFile.add(mntmReturnToWelcome);
			mnFile.add(mntmRestart);
			if(new OSinfo().isWindows()) {
				mnFile.add(mntmRestartAsAdmin);
			}
			mnFile.add(new JSeparator());
			mnFile.add(mntmExit);
			// there is something to save only while the editor is shown
			onSelected(mnFile, () -> {
				boolean editing = ctx.navigator().isTextEditorActive(false);
				mntmSaveFile.setEnabled(editing);
				mntmSaveFileAs.setEnabled(editing);
			});

			mnPreferences.add(mntmCustomizeUIView);
			mnPreferences.add(mntmGenOpt);
			mnPreferences.add(mntmLauncherSettings);
			mnPreferences.add(mnConfiguration);
				mnConfiguration.add(mntmInspectCurrentConfiguration);
				mnConfiguration.add(new JSeparator());
				mnConfiguration.add(mntmReloadPrjSub);
				mnConfiguration.add(mntmloadPrjSub);
				mnConfiguration.add(mntmImportFromOtherScreepTPrjSub);
				mnConfiguration.add(mntmExportPrjSub);
				mnConfiguration.add(new JSeparator());
				mnConfiguration.add(mntmSaveCurrent);
				mnConfiguration.add(mntmSaveCurrentAs);
				mnConfiguration.add(new JSeparator());
				mnConfiguration.add(mntmloadSrcrYptDefaultConf);
			mnPreferences.add(new JSeparator());
			mnPreferences.add(mntmFullScreenMode);
			mnPreferences.add(mntmImmersiveMode);

			mnCryptoSteg.add(mntmCreepter);
			mnCryptoSteg.add(new JSeparator());
			mnCryptoSteg.add(mntmgenerateKeyPswSub);
			mnCryptoSteg.add(mntmgenerateKeyImageSub);
			mnCryptoSteg.add(mntmViewKeyDictionary);
			mnCryptoSteg.add(mntmKeys);
			mnCryptoSteg.add(mntmPasswordVault);

			mnTextEditor.add(mntmTextEditor);
			mnTextEditor.add(new JSeparator());
			mnTextEditor.add(mnLastWorkspaces);
			mnTextEditor.add(mnLastOpenedFile);
			mnTextEditor.add(new JSeparator());
			mnTextEditor.add(menuBrowserOpenerActions);
			mnTextEditor.add(menuStringActions);
			mnTextEditor.add(mntmFileSearch);
			mnTextEditor.add(mntmFileQuickSearch);
			mnTextEditor.add(mntmTxtEditorImpExpCryptedWkspc);
			mnTextEditor.add(mntmThemeEditor);

			mnVarious.add(mntmnetInfo);
			mnVarious.add(mntmhwInfo);
			mnVarious.add(new JSeparator());
			mnVarious.add(mntmHashChecker);
			mnVarious.add(mntmColorPicker);
			mnVarious.add(mntmClipboardStandalone);
			mnVarious.add(mntmCalculator);
			mnVarious.add(mntmQuickNotes);
			mnVarious.add(mntmLinkChat);
			mnVarious.add(mntmShellStandalone);
			mnVarious.add(mntmFileContentSearch);
			mnVarious.add(mntmLogSearch);
			mnVarious.add(mntmDiskUsage);
			mnVarious.add(mntmMediaPlayer);
			mnVarious.add(mntmMediaConverter);
			mnVarious.add(mntmImageViewer);
			mnVarious.add(mntmOfficeViewer);
				mnVarious.add(mnFilesAndDirectories);
				// SUB-MENU
				mnFilesAndDirectories.add(mntmTouppercaseDirectory);
				mnFilesAndDirectories.add(mntmMakeDirsFromPath);
				mnFilesAndDirectories.add(mntmCopyDirStructure);
				mnFilesAndDirectories.add(mntmDeleteDirectoryContentByExtension);
				mnFilesAndDirectories.add(mntmDeleteDirectoryAllContentRecursive);
				mnFilesAndDirectories.add(mntmEmptyDirectoryRecursive);

			mnPlugins.add(mntmLookForPlugins);
			mnPlugins.add(mntmUpdateAllPlugins);
			mnPlugins.add(new JSeparator());

			// learn
			mnHelp.add(mntmTeachMe);
			mnHelp.add(mntmUserDocumentation);
			mnHelp.add(mntmLicenseScreept);
			mnHelp.add(mntmChangeLog);
			mnHelp.add(mntmCommandLine);
			mnHelp.add(new JSeparator());
			// this copy
			mnHelp.add(mntmLookForUpdates);
			mnHelp.add(mntmAuthenticity);
			mnHelp.add(new JSeparator());
			// when something is wrong
			mnHelp.add(mnLogsAndFolders);
				mnLogsAndFolders.add(mntmExportLog);
				mnLogsAndFolders.add(mntmEraseLogs);
				mnLogsAndFolders.add(new JSeparator());
				mnLogsAndFolders.add(mntmOpenInstallationFolder);
				mnLogsAndFolders.add(mntmViewTempFolder);
			mnHelp.add(mnrestartPanel);
			if(new OSinfo().isWindows()) {
				mnHelp.add(mnWindowsRegistry);
					mnWindowsRegistry.add(mntmAddToWindowsContextmenu);
					mnWindowsRegistry.add(mntmRemoveFromWindowsContextmenu);
			}
			mnHelp.add(new JSeparator());
			// ScreepT
			mnHelp.add(mntmViewWebsite);
			mnHelp.add(mntmPrivacy);
			mnHelp.add(mntmAboutScreept);
				// SUB-MENU
				mnrestartPanel.add(mntmResetAllPanels);
				mnrestartPanel.add(mntmResetTextEditor);
				mnrestartPanel.add(mntmResetCrypterPanel);
				mnrestartPanel.add(mntmResetConfigManager);

			if (GeneralConfig.FLAG_THROW_ERROR_TEST_ON) {
				JMenuItem throwError = new JMenuItem("throw Error");
				throwError.setFont(new Font("Gadugi", Font.BOLD, subMenuSize));
				throwError.addActionListener(new ActionListener() {
					@Override
					public void actionPerformed(ActionEvent e) {
						throw new OutOfMemoryError("FLAG_THROW_ERROR_TEST_ON = true, Error thrown.");
					}
				});
				JMenuItem throwException = new JMenuItem("throw Exception");
				throwException.setFont(new Font("Gadugi", Font.BOLD, subMenuSize));
				throwException.addActionListener(new ActionListener() {
					@Override
					public void actionPerformed(ActionEvent e) {
						"".substring(2);
					}
				});

				mnHelp.add(throwError);
				mnHelp.add(throwException);
			}

		updateMenuFonts();

		addMenuIcons();

		addMenuShortcutsTips();

		addExtraHandlers();

		updateLastOpenedFiles(ctx.config().getTextEditorOpt().getLastOpenedFiles());
		updateLastOpenedWorkspaces(ctx.config().getTextEditorOpt().lastSelectedWorkspaces);

		menuBar.repaint();
	}

	private void styleTopRightElement(JMenuItem topRightElement) {
		topRightElement.setCursor(GuiUtilsExtended.CURSOR_HAND);
		topRightElement.setFont(menuBarFont);
		topRightElement.setAlignmentX(1);
		topRightElement.setComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
	}

	/**
	 * Method to update the font of main menu
	 *
	 * @param menuBarFont Font for main menuBar
	 * @param subMenuFont Font for sub menu containers
	 * @param menuItemFont Font for clickable items
	 */
	void updateMenuFonts() {

		this.menuBarFont = Fonts.of("Segoe UI", Font.BOLD, menuSize);
		this.subMenuFont = new Font("Gadugi", Font.BOLD, subMenuSize);
		this.menuItemFont = Fonts.of("Segoe UI", Font.PLAIN, subMenuSize);

		menuBar.setFont(menuBarFont);

		// MAIN MENU ENTRIES
		mnFile.setFont(menuBarFont);
		mnPreferences.setFont(menuBarFont);
		mnCryptoSteg.setFont(menuBarFont);
		mnTextEditor.setFont(menuBarFont);
		mnVarious.setFont(menuBarFont);
		mnPlugins.setFont(menuBarFont);
		mnHelp.setFont(menuBarFont);

		// ICON ON RIGHT OF BAR
		styleTopRightElement(mntmOptimizeResourcesUsage);
		styleTopRightElement(mntmRights);
		styleTopRightElement(mntmLanguage);
		styleTopRightElement(mntmPinApplicationOnTop);
		styleTopRightElement(mntmContextHelp);
		for(JMenuItem toggle : mntmTopRightToggles)
			styleTopRightElement(toggle);

		// SUBDIRECTORIES
		mnFilesAndDirectories.setFont(subMenuFont);
		mnConfiguration.setFont(subMenuFont);

		// FILE SECTION
		mntmInspectCurrentConfiguration.setFont(menuItemFont);
		mntmloadPrjSub.setFont(menuItemFont);
		mntmImportFromOtherScreepTPrjSub.setFont(menuItemFont);
		mntmExportPrjSub.setFont(menuItemFont);
		mntmReloadPrjSub.setFont(menuItemFont);
		mntmSaveCurrent.setFont(menuItemFont);
		mntmSaveCurrentAs.setFont(menuItemFont);
		mntmloadSrcrYptDefaultConf.setFont(menuItemFont);

		// PREFERENCES SECTION
		mntmCustomizeUIView.setFont(menuItemFont);
		mntmGenOpt.setFont(menuItemFont);
		mntmLauncherSettings.setFont(menuItemFont);
		mntmFullScreenMode.setFont(menuItemFont);
		mntmImmersiveMode.setFont(menuItemFont);

		// SCREEPT SECTION
		mntmCreepter.setFont(menuItemFont);
		mntmgenerateKeyPswSub.setFont(menuItemFont);
		mntmgenerateKeyImageSub.setFont(menuItemFont);
		mntmViewKeyDictionary.setFont(menuItemFont);
		mntmPasswordVault.setFont(menuItemFont);
		mntmOfficeViewer.setFont(menuItemFont);

		// TEXT EDITOR SECTION
		mntmTextEditor.setFont(menuItemFont);
		mnLastWorkspaces.setFont(subMenuFont);
		mnLastOpenedFile.setFont(subMenuFont);
		MenuSetter.setFont(menuBrowserOpenerActions, menuItemFont);
		menuBrowserOpenerActions.setFont(subMenuFont);
		menuStringActions.setFont(subMenuFont);
		mntmFileSearch.setFont(menuItemFont);
		mntmFileQuickSearch.setFont(menuItemFont);
		mntmTxtEditorImpExpCryptedWkspc.setFont(menuItemFont);
		mntmThemeEditor.setFont(menuItemFont);

		// VARIOUS SECTION
		mntmnetInfo.setFont(menuItemFont);
		mntmhwInfo.setFont(menuItemFont);
		mntmHashChecker.setFont(menuItemFont);
		mntmColorPicker.setFont(menuItemFont);
		mntmClipboardStandalone.setFont(menuItemFont);
		mntmCalculator.setFont(menuItemFont);
		mntmQuickNotes.setFont(menuItemFont);
		mntmLinkChat.setFont(menuItemFont);
		mntmKeys.setFont(menuItemFont);
		mntmShellStandalone.setFont(menuItemFont);
		mntmFileContentSearch.setFont(menuItemFont);
		mntmLogSearch.setFont(menuItemFont);
		mntmDiskUsage.setFont(menuItemFont);
		mntmMediaPlayer.setFont(menuItemFont);
		mntmMediaConverter.setFont(menuItemFont);

		// SUB -> CONVERSION UTILS SECTION
		mntmImageViewer.setFont(menuItemFont);

		// SUB-> FILES AND DIRECTORIES SECTION
		mntmTouppercaseDirectory.setFont(menuItemFont);
		mntmMakeDirsFromPath.setFont(menuItemFont);
		mntmCopyDirStructure.setFont(menuItemFont);
		mntmDeleteDirectoryContentByExtension.setFont(menuItemFont);
		mntmDeleteDirectoryAllContentRecursive.setFont(menuItemFont);
		mntmEmptyDirectoryRecursive.setFont(menuItemFont);

		// HELP SECTION
		mntmReturnToWelcome.setFont(menuItemFont);
		mntmViewWebsite.setFont(menuItemFont);
		mntmPrivacy.setFont(menuItemFont);
		mntmLookForUpdates.setFont(menuItemFont);
		mntmLookForPlugins.setFont(menuItemFont);
		mntmUpdateAllPlugins.setFont(menuItemFont);
		mntmAboutScreept.setFont(menuItemFont);
		mntmAuthenticity.setFont(menuItemFont);
		mntmLicenseScreept.setFont(menuItemFont);
		mntmChangeLog.setFont(menuItemFont);
		mntmExportLog.setFont(menuItemFont);
		mntmViewTempFolder.setFont(menuItemFont);
		mntmOpenInstallationFolder.setFont(menuItemFont);
		mntmEraseLogs.setFont(menuItemFont);
		mntmUserDocumentation.setFont(menuItemFont);
		mntmTeachMe.setFont(menuItemFont);
		mnLogsAndFolders.setFont(subMenuFont);
		mntmCommandLine.setFont(menuItemFont);
		mnWindowsRegistry.setFont(subMenuFont);
		mntmAddToWindowsContextmenu.setFont(menuItemFont);
		mntmRemoveFromWindowsContextmenu.setFont(menuItemFont);
		mnrestartPanel.setFont(subMenuFont);
		mntmResetAllPanels.setFont(menuItemFont);
		mntmResetTextEditor.setFont(menuItemFont);
		mntmResetCrypterPanel.setFont(menuItemFont);
		mntmResetConfigManager.setFont(menuItemFont);
		mntmRestart.setFont(menuItemFont);
		mntmRestartAsAdmin.setFont(menuItemFont);
		mntmExit.setFont(menuItemFont);
	}

	/** What a new user looks for first, offered by the home page: the same entries of the menus */
	List<HomeActions.Entry> homeActions() {
		return Arrays.asList(
				new HomeActions.Entry(I18n.t("home.write"), EditorIcons.Kind.NEW_FILE, mntmNewFile),
				new HomeActions.Entry(I18n.t("home.open"), EditorIcons.Kind.OPEN, mntmOpenFile),
				new HomeActions.Entry(I18n.t("home.search"), EditorIcons.Kind.SEARCH_FILES, mntmFileContentSearch),
				new HomeActions.Entry(I18n.t("home.encrypt"), EditorIcons.Kind.LOCK, mntmCreepter),
				new HomeActions.Entry(I18n.t("home.passwords"), EditorIcons.Kind.KEY, mntmPasswordVault),
				new HomeActions.Entry(I18n.t("home.chat"), EditorIcons.Kind.CHAT, mntmLinkChat),
				new HomeActions.Entry(I18n.t("home.guide"), EditorIcons.Kind.INFO, mntmUserDocumentation));
	}

	void addMenuIcons() {

		MenuSetter.setIconTextGap(menuBar, 15);

		mntmOptimizeResourcesUsage.setIcon(new ImageIcon(IconsPathConfigurator.ICON_CLEANUP));
		mntmOptimizeResourcesUsage.setToolTipText(
				GuiUtils.encapsulateInHtml(
						"Mark unused resources (RAM, CPU) for a cleanup. (It's suggested to avoid to do this frequently, because it can slow down the whole software)"
						+ "<br><b>NB:</b> remember that this won't force any memory or CPU cleanup, it only cleans unused internal objects references, improving application strength against out ot memory errors."
						+ "<br><u>If you want to modify the memory used by ScreepT</u> you can setup it in the launcher under max memory, min memory, and stack size (remembering that low values can cause application to not work well)."));

		mntmLanguage.setIcon(new gui.commons.frameutils.frame.arch.GlobeIcon(20, new java.awt.Color(86, 160, 240)));
		mntmLanguage.setToolTipText(I18n.t("app.select_language"));

		mntmPinApplicationOnTop.setIcon(new ImageIcon(IconsPathConfigurator.ICON_PIN_RED));
		mntmPinApplicationOnTop.setToolTipText(I18n.t("common.enable_always_on_top_over_other"));

		// file submenu
		mntmInspectCurrentConfiguration.setIcon(new ImageIcon(IconsPathConfigurator.ICON_CONF_MANAGER));
		mntmloadPrjSub.setIcon(new ImageIcon(IconsPathConfigurator.ICON_LOAD_CUSTOM_CONF));
		mntmImportFromOtherScreepTPrjSub.setIcon(new ImageIcon(IconsPathConfigurator.ICON_IMPORT_FROM_SCREEPT));
		mntmExportPrjSub.setIcon(new ImageIcon(IconsPathConfigurator.ICON_EXPORT_CONF));
		mntmReloadPrjSub.setIcon(new ImageIcon(IconsPathConfigurator.ICON_RELOAD_CONF));
		mntmSaveCurrent.setIcon(new ImageIcon(IconsPathConfigurator.ICON_SAVE_CONF));
		mntmSaveCurrentAs.setIcon(new ImageIcon(IconsPathConfigurator.ICON_SAVE_AS_DEFAULT_CONF));
		mntmloadSrcrYptDefaultConf.setIcon(new ImageIcon(IconsPathConfigurator.ICON_RESET_CONF));

		// preferences submenu
		mntmCustomizeUIView.setIcon(new ImageIcon(IconsPathConfigurator.ICON_GUI_OPT));
		mntmGenOpt.setIcon(new ImageIcon(IconsPathConfigurator.ICON_GEN_OPT));
		mntmLauncherSettings.setIcon(new ImageIcon(IconsPathConfigurator.ICON_LAUNCHER_SETTINGS));
		mntmFullScreenMode.setIcon(new ImageIcon(IconsPathConfigurator.ICON_EXPAND));
		mntmImmersiveMode.setIcon(new ImageIcon(IconsPathConfigurator.ICON_IMMERSIVE));

		// ScreepT submenu
		mntmCreepter.setIcon(new DarkReadyIcon(IconsPathConfigurator.ICON_SCREEPT));
		mntmgenerateKeyPswSub.setIcon(new ImageIcon(IconsPathConfigurator.ICON_KEYGEN_PSW));
		mntmgenerateKeyImageSub.setIcon(new ImageIcon(IconsPathConfigurator.ICON_KEYGEN));
		mntmViewKeyDictionary.setIcon(new ImageIcon(IconsPathConfigurator.ICON_KEY_DICT));
		mntmPasswordVault.setIcon(new ImageIcon(IconsPathConfigurator.ICON_PASSWORD_VAULT));
		mntmOfficeViewer.setIcon(new ImageIcon(IconsPathConfigurator.F_ICON_TXT));

		// TextEditor subMenu
		mntmTextEditor.setIcon(new ImageIcon(IconsPathConfigurator.ICON_TEXT_EDITOR));
		mnLastWorkspaces.setIconTextGap(15);
		mnLastWorkspaces.setIcon(new ImageIcon(IconsPathConfigurator.iconFolderPath));
		mnLastOpenedFile.setIconTextGap(15);
		mnLastOpenedFile.setIcon(new ImageIcon(IconsPathConfigurator.ICON_CLOCK));
		menuBrowserOpenerActions.setIcon(new ImageIcon(IconsPathConfigurator.ICON_NETWORK));
		menuStringActions.setIcon(new ImageIcon(IconsPathConfigurator.F_ICON_TXT));
		mntmFileSearch.setIcon(new ImageIcon(IconsPathConfigurator.ICON_FILE_SEARCH));
		mntmFileQuickSearch.setIcon(new ImageIcon(IconsPathConfigurator.ICON_SEARCH_TEXT));
		mntmTxtEditorImpExpCryptedWkspc.setIcon(new ImageIcon(IconsPathConfigurator.ICON_FOLDER_IMP_EXP));
		mntmThemeEditor.setIcon(new ImageIcon(IconsPathConfigurator.ICON_PAINT_PALETTE));

		// Various submenu
		mntmnetInfo.setIcon(new ImageIcon(IconsPathConfigurator.ICON_NET_INFO));
		mntmhwInfo.setIcon(new ImageIcon(IconsPathConfigurator.ICON_HW_INFO));
		mntmHashChecker.setIcon(new ImageIcon(IconsPathConfigurator.ICON_HASHING));
		mntmColorPicker.setIcon(new ImageIcon(IconsPathConfigurator.ICON_COLOR_SAMPLER));
		mntmClipboardStandalone.setIcon(new ImageIcon(IconsPathConfigurator.ICON_CLIPBOARD));
		mntmCalculator.setIcon(new ImageIcon(IconsPathConfigurator.ICON_CALCULATOR));
		mntmQuickNotes.setIcon(new ImageIcon(IconsPathConfigurator.ICON_CHECKMARK));
		mntmLinkChat.setIcon(screept.gui.chat.ChatIcon.icon(24));
		mntmKeys.setIcon(new ImageIcon(IconsPathConfigurator.ICON_KEYGEN_PSW));
		mntmShellStandalone.setIcon(new ImageIcon(IconsPathConfigurator.ICON_CONSOLE));
		mntmFileContentSearch.setIcon(new ImageIcon(IconsPathConfigurator.ICON_FILE_SEARCH));
		mntmLogSearch.setIcon(new ImageIcon(IconsPathConfigurator.ICON_LOOK_INFO));
		mntmDiskUsage.setIcon(new ImageIcon(IconsPathConfigurator.ICON_HW_INFO));
		mntmMediaPlayer.setIcon(new ImageIcon(IconsPathConfigurator.ICON_PLAY));
		mntmMediaConverter.setIcon(new ImageIcon(IconsPathConfigurator.F_ICON_VIDEO));
		mnFilesAndDirectories.setIcon(new ImageIcon(IconsPathConfigurator.ICON_FILE_N_DIR));

		mntmImageViewer.setIcon(new ImageIcon(IconsPathConfigurator.F_ICON_IMAGE));

		mntmTouppercaseDirectory.setIcon(new ImageIcon(IconsPathConfigurator.ICON_UPPERCASE_FIRST));
		mntmMakeDirsFromPath.setIcon(new ImageIcon(IconsPathConfigurator.ICON_CREATE_FOLDER));
		mntmDeleteDirectoryContentByExtension.setIcon(new ImageIcon(IconsPathConfigurator.ICON_DELETE_TARGETED));
		mntmDeleteDirectoryAllContentRecursive.setIcon(new ImageIcon(IconsPathConfigurator.ICON_DELETE_FOLDER));
		mntmEmptyDirectoryRecursive.setIcon(new ImageIcon(IconsPathConfigurator.ICON_DELETE_DIRS_ONLY));
		mntmCopyDirStructure.setIcon(new ImageIcon(IconsPathConfigurator.ICON_COPY_DIR_STRUCTURE));

		// Help submenu
		mntmAboutScreept.setIcon(new ImageIcon(IconsPathConfigurator.ICON_ABOUT));
		mntmAuthenticity.setIcon(new ImageIcon(IconsPathConfigurator.ICON_AUTHENTICITY));
		mntmLicenseScreept.setIcon(new ImageIcon(IconsPathConfigurator.ICON_LICENSE));
		mntmChangeLog.setIcon(new ImageIcon(IconsPathConfigurator.ICON_DIFFERENCES));
		mntmExportLog.setIcon(new ImageIcon(IconsPathConfigurator.ICON_EXPORT_LOG));
		mntmViewTempFolder.setIcon(new ImageIcon(IconsPathConfigurator.ICON_CLOCK));
		mntmOpenInstallationFolder.setIcon(new ImageIcon(IconsPathConfigurator.ICON_FOLDER_IMP_EXP));
		mntmEraseLogs.setIcon(new ImageIcon(IconsPathConfigurator.ICON_DELETE));
		mntmTeachMe.setIcon(EditorIcons.of(EditorIcons.Kind.QUICK_OPEN, 16));
		mntmUserDocumentation.setIcon(new ImageIcon(IconsPathConfigurator.ICON_USER_GUIDE));
		mntmCommandLine.setIcon(new HelpIcon(16));
		mntmReturnToWelcome.setIcon(new ImageIcon(IconsPathConfigurator.ICON_HOME_PAGE));
		mntmViewWebsite.setIcon(new ImageIcon(IconsPathConfigurator.ICON_WEBSITE));
		mntmLookForUpdates.setIcon(new ImageIcon(IconsPathConfigurator.ICON_UPDATES));
		mntmLookForPlugins.setIcon(new ImageIcon(IconsPathConfigurator.ICON_PLUGINS));
		mntmUpdateAllPlugins.setIcon(new ImageIcon(IconsPathConfigurator.ICON_UPDATES));

		MenuSetter.setIconTextGap(mnrestartPanel, 20);
		mnWindowsRegistry.setIcon(new ImageIcon(IconsPathConfigurator.ICON_CONSOLE));
		mnrestartPanel.setIcon(new ImageIcon(IconsPathConfigurator.ICON_RELOAD_CONF));
		mntmResetAllPanels.setIcon(new ImageIcon(IconsPathConfigurator.ICON_RELOAD_CONF));
		mntmResetTextEditor.setIcon(new ImageIcon(IconsPathConfigurator.ICON_TEXT_EDITOR));
		mntmResetCrypterPanel.setIcon(new ImageIcon(IconsPathConfigurator.ICON_CRYPT));
		mntmResetConfigManager.setIcon(new ImageIcon(IconsPathConfigurator.ICON_CONF_MANAGER));

		mntmRestartAsAdmin.setIcon(new ImageIcon(IconsPathConfigurator.ICON_RESTART));
		mntmRestart.setIcon(new ImageIcon(IconsPathConfigurator.ICON_RESTART));
		mntmExit.setIcon(new ImageIcon(IconsPathConfigurator.ICON_EXIT));
	}

	/**
	 * This method adds fake keyListeners (see customJmenuItem class in the overridden method setAccelerator)
	 *
	 * The real ones resides in the class "MainGuiShortcutsListener": those are the shortcuts used in screept
	 */
	void addMenuShortcutsTips() {

		// file submenu
		mntmOpenFile.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_O, MENU_MASK));
		mntmSaveFile.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_S, MENU_MASK));
		mntmSaveFileAs.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_S, MENU_MASK | SHIFT_MASK));
		mntmInspectCurrentConfiguration.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_1, ALT_MASK | SHIFT_MASK));
		mntmExportPrjSub.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_E, MENU_MASK | ALT_MASK | SHIFT_MASK));
		mntmloadPrjSub.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_O, MENU_MASK | ALT_MASK | SHIFT_MASK));
		mntmReloadPrjSub.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_R, MENU_MASK | ALT_MASK | SHIFT_MASK));
		mntmSaveCurrent.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_S, MENU_MASK | ALT_MASK | SHIFT_MASK));
		mntmSaveCurrentAs.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_W, MENU_MASK | ALT_MASK | SHIFT_MASK));
		mntmloadSrcrYptDefaultConf.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_D, MENU_MASK | ALT_MASK | SHIFT_MASK));

		// preferences submenu
		mntmGenOpt.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_2, ALT_MASK | SHIFT_MASK));
		mntmCustomizeUIView.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_3, ALT_MASK | SHIFT_MASK));
		mntmFullScreenMode.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_ENTER, ALT_MASK | SHIFT_MASK));
		mntmImmersiveMode.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_M, ALT_MASK | SHIFT_MASK));

		// ScreepT submenu
		mntmCreepter.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_S, ALT_MASK | SHIFT_MASK));
		mntmgenerateKeyPswSub.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_K, MENU_MASK | ALT_MASK | SHIFT_MASK));
		mntmgenerateKeyImageSub.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_K, ALT_MASK | SHIFT_MASK));
		mntmViewKeyDictionary.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_D, ALT_MASK | SHIFT_MASK));

		// Text editor sub-menu
		mntmTextEditor.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_T, ALT_MASK | SHIFT_MASK));
		mntmFileSearch.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_F, MENU_MASK | ALT_MASK));
		mntmFileQuickSearch.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_R, MENU_MASK | ALT_MASK));
		mntmTxtEditorImpExpCryptedWkspc.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_I, MENU_MASK | ALT_MASK | SHIFT_MASK));

		// Various submenu
		mntmnetInfo.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_N, ALT_MASK | SHIFT_MASK));
		mntmhwInfo.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_Y, ALT_MASK | SHIFT_MASK));
		mntmHashChecker.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_U, ALT_MASK | SHIFT_MASK));
		mntmColorPicker.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_P,MENU_MASK | ALT_MASK | SHIFT_MASK));
		mntmClipboardStandalone.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_P, ALT_MASK | SHIFT_MASK));
		mntmCalculator.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_C, ALT_MASK | MENU_MASK));
		mntmQuickNotes.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_N, ALT_MASK | MENU_MASK));
		mntmShellStandalone.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_S, ALT_MASK | MENU_MASK));
		mntmFileContentSearch.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_F, ALT_MASK | MENU_MASK));
		mntmLogSearch.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_L, ALT_MASK | MENU_MASK));
		mntmPasswordVault.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_V, ALT_MASK | SHIFT_MASK));
		mntmOfficeViewer.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_F, ALT_MASK | SHIFT_MASK));
		mntmMediaPlayer.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_A, ALT_MASK | SHIFT_MASK));
		mntmMediaConverter.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_B, ALT_MASK | SHIFT_MASK));
		mntmDiskUsage.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_G, ALT_MASK | SHIFT_MASK));
		mntmImageViewer.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_O, ALT_MASK | SHIFT_MASK));

			// Folder and files functions
			mntmTouppercaseDirectory.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_0, ALT_MASK | SHIFT_MASK));
			mntmMakeDirsFromPath.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_9, ALT_MASK | SHIFT_MASK));
			mntmCopyDirStructure.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_8, ALT_MASK | SHIFT_MASK));
			mntmDeleteDirectoryContentByExtension.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_7, ALT_MASK | SHIFT_MASK));
			mntmDeleteDirectoryAllContentRecursive.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_6, ALT_MASK | SHIFT_MASK));
			mntmEmptyDirectoryRecursive.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_5, ALT_MASK | SHIFT_MASK));

		// Help submenu
		mntmAboutScreept.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_PERIOD, ALT_MASK | SHIFT_MASK));
		mntmExportLog.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_E, ALT_MASK | SHIFT_MASK));
		mntmEraseLogs.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_DELETE, ALT_MASK | SHIFT_MASK));
		mntmReturnToWelcome.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_H, ALT_MASK | SHIFT_MASK));
		mntmViewWebsite.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_4, MENU_MASK | ALT_MASK | SHIFT_MASK));
		mntmLookForUpdates.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_5, MENU_MASK | ALT_MASK | SHIFT_MASK));
		mntmLookForPlugins.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_6, MENU_MASK | ALT_MASK | SHIFT_MASK));
		mntmUserDocumentation.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_Q, ALT_MASK | SHIFT_MASK));
			// Reset functions
			mntmResetAllPanels.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_0, MENU_MASK | ALT_MASK | SHIFT_MASK));
			mntmResetTextEditor.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_9, MENU_MASK | ALT_MASK | SHIFT_MASK));
			mntmResetCrypterPanel.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_8, MENU_MASK | ALT_MASK | SHIFT_MASK));
			mntmResetConfigManager.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_7, MENU_MASK | ALT_MASK | SHIFT_MASK));
		mntmRestart.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_F5, ALT_MASK));
		mntmRestartAsAdmin.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_F6, ALT_MASK));
		mntmExit.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_F4, ALT_MASK ));
	}

	public void addExtraHandlers() {
		mnLastOpenedFile.addMouseListener(new MouseAdapter() {

			@Override
			public void mouseEntered(MouseEvent e) {
				SwingUtilities.invokeLater(new Runnable() {
					@Override
					public void run() {
						updateLastOpenedFiles(ctx.config().getTextEditorOpt().lastOpenedFiles);
					}
				});
			}
		});

		menuStringActions.addMouseListener(new MouseAdapter() {

			@Override
			public void mouseEntered(MouseEvent e) {
				updateTxtEditorStringActions(menuStringActions);
			}
		});

		menuBrowserOpenerActions.addMouseListener(new MouseAdapter() {

			@Override
			public void mouseEntered(MouseEvent e) {
				MenuSetter.setSubItemsEnabled(menuBrowserOpenerActions, ctx.navigator().isTextEditorActive(false));
			}
		});

		// filled when the menu is selected, before its popup is shown: changing an open popup leaves it squeezed
		onSelected(mnLastWorkspaces, () -> updateLastOpenedWorkspaces(ctx.config().getTextEditorOpt().lastSelectedWorkspaces));
		onSelected(mnPlugins, () -> updateAvailablePlugins(pluginSource.get()));

	}

	/** Plugins listed in the menu (replaced by the tests) */
	Supplier<Set<IPlugin>> pluginSource = () -> ScreepTApplicationApi.getAvailablePlugins(PluginType.ROOT, false, true);

	private static void onSelected(JMenu menu, Runnable action) {
		menu.addMenuListener(new MenuListener() {

			@Override
			public void menuSelected(MenuEvent e) {
				action.run();
			}

			@Override
			public void menuDeselected(MenuEvent e) {
				// nothing to do
			}

			@Override
			public void menuCanceled(MenuEvent e) {
				// nothing to do
			}
		});
	}

	public void updateLastOpenedFiles(LimitedConcurrentList<FileNamed> lastOpenedLlist) {

		try {
			@SuppressWarnings("unchecked")
			Vector<FileNamed> valueCopy = (Vector<FileNamed>) lastOpenedLlist.getList().clone();
			Collections.reverse(valueCopy);
			mnLastOpenedFile.removeAll();
			for (FileNamed file : valueCopy) {
				if (file.mFile != null && (file.mFile.exists() || DriveFinder.isAway(file.mFile))) { // a disk not mounted yet comes back
					JMenuItem newOccurrence = I18n.userContent(new JMenuItem(file.toString()));
					newOccurrence.setFont(GeneralConfig.MENU_LASTFILES_FONT);
					try {
						newOccurrence.setToolTipText(file.getCanonicalAbsPath());
					} catch (Exception e) {
					}
					mnLastOpenedFile.add(newOccurrence);
					addListenerToJMenuItemLastOpenedTxtEditor(newOccurrence);
				}else {
					ctx.config().getTextEditorOpt().lastOpenedFiles.removeAllOccurrencesByEquals(file);
				}
			}

			ctx.config().writeSingleValue(INItializer.TEXT_EDITOR_OPT, "lastOpenedFiles", lastOpenedLlist.toQuotedString(","));

		} catch (Exception e) {
			logger.error("Error refreshing last opened files", e);
		}
	};

	public void updateLastOpenedWorkspaces(LimitedConcurrentList<FileNamed> lastWorkspacesLlist) {

		try {
			@SuppressWarnings("unchecked")
			Vector<FileNamed> valueCopy = (Vector<FileNamed>) lastWorkspacesLlist.getList().clone();
			Collections.reverse(valueCopy);
			mnLastWorkspaces.removeAll();
			for (FileNamed file : valueCopy) {
				if (file.mFile != null && (file.mFile.exists() || DriveFinder.isAway(file.mFile))) { // a disk not mounted yet comes back
					JMenuItem newOccurrence = I18n.userContent(new JMenuItem(file.toString()));
					newOccurrence.setFont(GeneralConfig.MENU_LASTFILES_FONT);
					try {
						newOccurrence.setToolTipText(file.getCanonicalAbsPath());
					} catch (Exception e) {
					}
					mnLastWorkspaces.add(newOccurrence);
					addListenerToJMenuItemLastWorkspaces(newOccurrence);
				}else if(file.mFile != null){
					ctx.config().getTextEditorOpt().lastSelectedWorkspaces.removeAllOccurrencesByEquals(file);
				}
			}

			ctx.config().writeSingleValue(INItializer.TEXT_EDITOR_OPT, "lastSelectedWorkspaces", lastWorkspacesLlist.toQuotedString(","));

		} catch (Exception e) {
			logger.error("Error refreshing last opened files", e);
		}
	};

	public void updateAvailablePlugins(Set<IPlugin> plugins) {

		try {

			mnPlugins.removeAll();

			mnPlugins.add(mntmLookForPlugins);
			mnPlugins.add(mntmUpdateAllPlugins);
			mnPlugins.add(new JSeparator());

			Iterator<IPlugin> iterator = plugins.iterator();
			while (iterator.hasNext()) {
				IPlugin plugin = iterator.next();
				// skipped here: the set is the cache of the plugins, it must not be changed
				if (plugin != null && (MainGuiGeneralAppStarter.tesseractAvailable || !"PDFReaderPlugin".equals(plugin.getClass().getSimpleName()))) {

					JMenu menu = plugin instanceof IPluginSpeech ? speechMenu(plugin) : ScreepTApplicationApi.getPluginsMenu(
									FunctionType.STANDALONE_STR_ARGS,
									()->{return MainGuiGeneralAppStarter.externalPluginAppProvider.getFilesToLoad(plugin);},
									plugin);

					if(menu != null && menu.getItemCount() > 0)
						mnPlugins.add(menu);
				}
			}
		} catch (Exception e) {
			logger.error("Error refreshing last opened files", e);
		}
	};

	/** The speech plugin has no window of its own: its entries work on the text editor, opened when it is not there */
	JMenu speechMenu(IPlugin plugin) {
		TextEditor editor = ctx.textEditor();
		boolean reading = editor != null && editor.speechBar.isReading();
		boolean dictating = editor != null && editor.speechBar.isDictating();
		JMenu menu = new JMenu(plugin.getPluginName());
		menu.add(speechItem(reading ? "toolbar.stop_speaking" : "toolbar.speak", "speech.read_tip", () -> ctx.navigator().whenTextEditorReady(
				() -> ctx.textEditor().speechBar.toggleReading(ctx.textEditor().getCurrentTabEditor().loadedTabObj.textArea))));
		menu.add(speechItem(dictating ? "speech.stop_dictating" : "speech.dictate", "speech.dictate_tip", () -> ctx.navigator().whenTextEditorReady(
				() -> ctx.textEditor().speechBar.toggleDictation(ctx.textEditor().getCurrentTabEditor().loadedTabObj.textArea))));
		menu.add(speechItem("speech_studio.menu", "speech_studio.menu_tip", this::openSpeechStudio));
		menu.add(speechItem("speech.settings", null, GraphicPreferencesFrame::openSpeech));
		menu.setFont(GeneralConfig.DEFAULT_POP_UP_MENUS_FONT);
		MenuSetter.setFont(menu, GeneralConfig.DEFAULT_POP_UP_MENUS_FONT);
		return menu;
	}

	private void openSpeechStudio() {
		SpeechStudioFrame.open(ctx.frame(), new SpeechStudioFrame.Host() {
			@Override
			public String editorText() {
				if (ctx.textEditor() == null) {
					return null;
				}
				JTextComponent area = ctx.textEditor().getCurrentTabEditor().loadedTabObj.textArea;
				return area.getSelectionEnd() > area.getSelectionStart() ? area.getSelectedText() : area.getText();
			}

			@Override
			public void openInEditor(String text) {
				ctx.navigator().whenTextEditorReady(() -> {
					CustomTabbedEditor tabs = ctx.textEditor().getCurrentTabEditor();
					if (!MenuActions.isBlank(tabs.loadedTabObj)) {
						tabs.addTab(null);
					}
					tabs.loadedTabObj.textArea.setText(text);
					tabs.loadedTabObj.textArea.setCaretPosition(0);
				});
			}

			@Override
			public void openPlugins() {
				getMntmLookForPlugins().doClick();
			}
		}, ctx.config().getSpeechOpt());
	}

	private static JMenuItem speechItem(String text, String tip, Runnable action) {
		JMenuItem item = new JMenuItem(I18n.t(text));
		item.setToolTipText(tip == null ? null : I18n.t(tip));
		item.addActionListener(e -> action.run());
		return item;
	}

	public void addListenerToJMenuItemLastOpenedTxtEditor(final JMenuItem target) {
		target.addActionListener(new ActionListener() {

			@Override
			public void actionPerformed(ActionEvent e) {
				if(target != null && !target.getToolTipText().equals("")) {

					// IF text editor not opened open it
					if(ctx.textEditor() == null || !ctx.textEditor().isVisible()) {
						mntmTextEditor.doClick(0);
					}

					// now load file from history
					SwingUtilities.invokeLater(new Runnable() {
						@Override
						public void run() {
							File toLoad = reachable(new File(target.getToolTipText()));
							if (toLoad == null) {
								return;
							} else if (toLoad.exists()) {
								ctx.textEditor().getCurrentTabEditor().loadFile(toLoad);
							} else {
								ctx.textEditor().dialogHelper.error(I18n.t("app.file_does_not_exist_anymore"), I18n.t("common.file_does_not_exist"));
								removeFromLastOpened(toLoad);
							}
						}
					});
				}
			}
		});
	}

	/** The file where its disk is now; null, after telling it, when the disk is not there at the moment */
	private File reachable(File saved) {
		File found = DriveFinder.find(saved);
		if (found == null && DriveFinder.isAway(saved)) {
			ctx.textEditor().dialogHelper.error(I18n.fmt("tree.disk_away", saved.getAbsolutePath()), I18n.t("tree.workspace_menu_tip"));
			return null;
		}
		return found == null ? saved : found;
	}

	public void addListenerToJMenuItemLastWorkspaces(final JMenuItem target) {
		target.addActionListener(new ActionListener() {

			@Override
			public void actionPerformed(ActionEvent e) {
				if(target != null && !target.getToolTipText().equals("")) {

					// IF text editor not opened open it
					if(ctx.textEditor() == null || !ctx.textEditor().isVisible()) {
						mntmTextEditor.doClick(0);
					}

					// now load file from history
					SwingUtilities.invokeLater(new Runnable() {
						@Override
						public void run() {
							File toLoad = reachable(new File(target.getToolTipText()));
							if (toLoad == null) {
								return;
							} else if (toLoad.exists() && toLoad.isDirectory()) {
								ctx.textEditor().setWorkspace(toLoad);
							} else {
								ctx.textEditor().dialogHelper.error(I18n.t("app.file_does_not_exist_anymore"), I18n.t("common.file_does_not_exist"));
								removeFromLastWorkspaces(toLoad);
							}
						}
					});
				}
			}
		});
	}

	public void setFolderAsWorkspace(File folder) {

		if(folder == null)
			return;

		// now load file from history
		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				if (!folder.exists()){
					ctx.textEditor().dialogHelper.error(I18n.t("app.folder_does_not_exist_anymore"), "Folder does not exist");

				} else if (!folder.isDirectory()){
					ctx.textEditor().dialogHelper.error(I18n.t("app.selection_is_not_a_folder"), I18n.t("app.selection_is_not_a_folder"));

				} else {
					ctx.textEditor().setWorkspace(folder);
				}
			}
		});
	}

	public void emptyLastOpenedSubMenuItems() {
		mnLastOpenedFile.removeAll();
	}

	public void emptyLastWorkspacesSubMenuItems() {
		mnLastWorkspaces.removeAll();
	}

	public JMenuItem isFileContained(File searchElem) {
		for(Component currentComponent : mnLastOpenedFile.getComponents()) {
			if(currentComponent instanceof JMenuItem) {
				try {
					if(searchElem.getCanonicalPath().equals(((JMenuItem) currentComponent).getToolTipText())){
						return (JMenuItem) currentComponent;
					}
				} catch (IOException e) {
				}
			}
		}

		return new JMenuItem();
	}

	public JMenuItem removeFromLastOpened(File searchElem) {
		for(Component currentComponent : mnLastOpenedFile.getComponents()) {
			if(currentComponent instanceof JMenuItem) {
				try {
					if(searchElem.getCanonicalPath().equals(((JMenuItem) currentComponent).getToolTipText())){
						mnLastOpenedFile.remove((JMenuItem)currentComponent);
						return (JMenuItem) currentComponent;
					}
				} catch (IOException e) {
				}
			}
		}

		return new JMenuItem();
	}

	public JMenuItem removeFromLastWorkspaces(File searchElem) {
		for(Component currentComponent : mnLastWorkspaces.getComponents()) {
			if(currentComponent instanceof JMenuItem) {
				try {
					if(searchElem.getCanonicalPath().equals(((JMenuItem) currentComponent).getToolTipText())){
						mnLastWorkspaces.remove((JMenuItem)currentComponent);
						return (JMenuItem) currentComponent;
					}
				} catch (IOException e) {
				}
			}
		}

		return new JMenuItem();
	}

	public boolean isFileContainedBool(File searchElem) {
		for(Component currentComponent : mnLastOpenedFile.getComponents()) {
			if(currentComponent instanceof JMenuItem) {
				try {
					if(searchElem.getCanonicalPath().equals(((JMenuItem) currentComponent).getToolTipText())){
						return true;
					}
				} catch (IOException e) {
				}
			}
		}

		return false;
	}

	void updateMenuAndLogFontSize(int fontSize){

		// use the same font as main gui but change font size
		UIManager.put("JMenuBar.font", Fonts.of("Segoe UI", Font.BOLD, fontSize ));
		UIManager.put("JMenu.font", Fonts.of("Segoe UI", Font.BOLD, fontSize ));
		UIManager.put("JMenuItem.font", Fonts.of("Segoe UI", Font.BOLD, fontSize-2 ));
	    SwingUtilities.updateComponentTreeUI(ctx.frame());
	}

	private void updateTxtEditorStringActions(JMenu stringActions) {
		stringActions.removeAll();

		TabTextEditorObject loadedTabObj = getSafeTextEditorCurrentTabObject();
		boolean enabled = loadedTabObj != null && ctx.navigator().isTextEditorActive(false);

		if(!enabled) {
			JMenuItem uppercaseItem = new JMenuItem(GuiUtils.encapsulateInHtml("<b>TT</b> - Uppercase all/selected text"));
			JMenuItem uppercaseFirstItem = new JMenuItem(GuiUtils.encapsulateInHtml("<b>Tt Tt</b> - Uppercase all/selected first word's letters"));
			JMenuItem uppercasePostDotsItem = new JMenuItem(GuiUtils.encapsulateInHtml("<b>.Tt</b> - Uppercase all/selected after significant brokers"));
			JMenuItem lowercasePostDotsItem = new JMenuItem(GuiUtils.encapsulateInHtml("<b>.tt</b> - Lowercase all/selected after significant brokers"));
			JMenuItem replaceTabsWithSpaces = new JMenuItem("Replace every tab with " + ctx.config().getTextEditorOpt().tabSize + " spaces");
			JMenuItem replaceSpacesWithTabs = new JMenuItem("Replace every " + ctx.config().getTextEditorOpt().tabSize + " spaces with a tab");

			stringActions.add(uppercaseItem);
			stringActions.add(uppercaseFirstItem);
			stringActions.add(uppercasePostDotsItem);
			stringActions.add(lowercasePostDotsItem);
			stringActions.add(replaceTabsWithSpaces);
			stringActions.add(replaceSpacesWithTabs);

			MenuSetter.setSubItemsCommonTooltip(menuStringActions, "Start file editor to use theese functions!");
		} else {
			loadedTabObj.enrichPopUpMenuStringActions(stringActions);
		}

		MenuSetter.setSubItemsEnabled(menuStringActions, enabled);
		MenuSetter.setFont(menuStringActions, menuItemFont);
	}

	private TabTextEditorObject getSafeTextEditorCurrentTabObject() {
		if(ctx.textEditor() != null) {
			return ctx.textEditor().getCurrentTabEditor().loadedTabObj;
		} else {
			return null;
		}
	}

	/******************  END MAIN MENU-BAR SETUP *****************************/

	// GETTERS //


	public JMenuItem getMntmInspectCurrentConfiguration() {
		return mntmInspectCurrentConfiguration;
	}

	public JMenuItem getMntmloadPrjSub() {
		return mntmloadPrjSub;
	}

	public CustomJmenuItem getMntmImportFromOtherScreepTPrjSub() {
		return mntmImportFromOtherScreepTPrjSub;
	}

	public JMenuItem getMntmExportPrjSub() {
		return mntmExportPrjSub;
	}

	public JMenuItem getMntmReloadPrjSub() {
		return mntmReloadPrjSub;
	}

	public JMenuItem getMntmSaveCurrentAs() {
		return mntmSaveCurrentAs;
	}

	public JMenuItem getMntmSaveCurrent() {
		return mntmSaveCurrent;
	}

	public void setMntmSaveCurrent(CustomJmenuItem mntmSaveCurrent) {
		this.mntmSaveCurrent = mntmSaveCurrent;
	}

	public JMenuItem getMntmloadSrcrYptDefaultConf() {
		return mntmloadSrcrYptDefaultConf;
	}

	public JMenuItem getMntmRestart() {
		return mntmRestart;
	}

	public JMenuItem getMntmExit() {
		return mntmExit;
	}

	public JMenuItem getMntmUserDocumentation() {
		return mntmUserDocumentation;
	}

	public JMenuItem getMntmGenOpt() {
		return mntmGenOpt;
	}

	public JMenuItem getMntmCustomizeUIView() {
		return mntmCustomizeUIView;
	}

	public JMenuItem getMntmCrypter() {
		return mntmCreepter;
	}

	public CustomJmenuItem getMntmgenerateKeyPswSub() {
		return mntmgenerateKeyPswSub;
	}

	public JMenuItem getMntmgenerateKeyImageSub() {
		return mntmgenerateKeyImageSub;
	}

	public JMenuItem getMntmViewKeyDictionary() {
		return mntmViewKeyDictionary;
	}

	public JMenuItem getMntmTextEditor() {
		return mntmTextEditor;
	}

	public static CustomJmenuItem getMntmThemeEditor() {
		return mntmThemeEditor;
	}

	public static CustomJmenuItem getMntmFileSearch() {
		return mntmFileSearch;
	}

	public static void setMntmFileSearch(CustomJmenuItem mntmFileSearch) {
		MainMenuBar.mntmFileSearch = mntmFileSearch;
	}

	public CustomJmenuItem getMntmTxtEditorImpExpCryptedWkspc() {
		return mntmTxtEditorImpExpCryptedWkspc;
	}

	public JMenuItem getMntmnetInfo() {
		return mntmnetInfo;
	}

	public JMenuItem getMntmhwInfo() {
		return mntmhwInfo;
	}

	public CustomJmenuItem getMntmColorPicker() {
		return mntmColorPicker;
	}

	public void setMntmColorPicker(CustomJmenuItem mntmColorPicker) {
		this.mntmColorPicker = mntmColorPicker;
	}

	public CustomJmenuItem getMntmClipboardStandalone() {
		return mntmClipboardStandalone;
	}

	public void setMntmClipboardStandalone(CustomJmenuItem mntmClipboardStandalone) {
		this.mntmClipboardStandalone = mntmClipboardStandalone;
	}

	public CustomJmenuItem getMntmHashChecker() {
		return mntmHashChecker;
	}

	public void setMntmHashChecker(CustomJmenuItem mntmHashChecker) {
		this.mntmHashChecker = mntmHashChecker;
	}

	public CustomJmenuItem getMntmImageViewer() {
		return mntmImageViewer;
	}


	public CustomJmenuItem getMntmViewWebsite() {
		return mntmViewWebsite;
	}

	public CustomJmenuItem getMntmLookForUpdates() {
		return mntmLookForUpdates;
	}

	public CustomJmenuItem getMntmLookForPlugins() {
		return mntmLookForPlugins;
	}

	public void setMntmLookForPlugins(CustomJmenuItem mntmLookForPlugins) {
		this.mntmLookForPlugins = mntmLookForPlugins;
	}

	public JMenuItem getMntmReturnToWelcome() {
		return mntmReturnToWelcome;
	}

	public JMenuItem getMntmAboutScreept() {
		return mntmAboutScreept;
	}

	public CustomJmenuItem getMntmLicenseScreept() {
		return mntmLicenseScreept;
	}

	public JMenuItem getMntmExportLog() {
		return mntmExportLog;
	}

	public CustomJmenuItem getMntmChangeLog() {
		return mntmChangeLog;
	}

	public JMenuItem getMntmTouppercaseDirectory() {
		return mntmTouppercaseDirectory;
	}

	public JMenuItem getMntmDeleteDirectoryAllContentRecursive() {
		return mntmDeleteDirectoryAllContentRecursive;
	}

	public JMenuItem getMntmMakeDirsFromPath() {
		return mntmMakeDirsFromPath;
	}

	public JMenuItem getMntmDeleteDirectoryContentByExtension() {
		return mntmDeleteDirectoryContentByExtension;
	}

	public JMenuItem getMntmResetAllPanels() {
		return mntmResetAllPanels;
	}

	public void setMntmResetAllPanels(CustomJmenuItem mntmResetAllPanels) {
		this.mntmResetAllPanels = mntmResetAllPanels;
	}

	public void setMntmReturnToWelcome(CustomJmenuItem mntmReturnToWelcome) {
		this.mntmReturnToWelcome = mntmReturnToWelcome;
	}

	public JMenuItem getMntmResetTextEditor() {
		return mntmResetTextEditor;
	}

	public JMenuItem getMntmResetConfigManager() {
		return mntmResetConfigManager;
	}

	public JMenuItem getMntmResetCrypterPanel() {
		return mntmResetCrypterPanel;
	}

	public CustomJmenuItem getMntmFullScreenMode() {
		return mntmFullScreenMode;
	}

	public CustomJmenuItem getMntmEraseLogs() {
		return mntmEraseLogs;
	}

	public CustomJmenuItem getMntmEmptyDirectoryRecursive() {
		return mntmEmptyDirectoryRecursive;
	}

	public CustomJmenuItem getMntmCopyDirStructure() {
		return mntmCopyDirStructure;
	}

	public int getNumberOfToggles() {
		return mntmTopRightToggles.size();
	}

	// ====================================================================== MENU ENTRIES

	/** The application the entries act on, and its menu actions: set by {@link #createEntries} */
	private MainGUI gui;
	private MenuActions actions;

	/** Creates every entry of the menu bar and links it to its action */
	void createEntries(MainGUI gui, MenuActions actions) {
		this.gui = gui;
		this.actions = actions;
		createWindowEntries();
		createConfigurationEntries();
		createLogAndFolderEntries();
		createFileSystemEntries();
		createToolEntries();
		createHelpAndUpdateEntries();
		createModuleEntries();
		watchFeatures();
	}

	/** What the hints know of the menus: which tools are used, and how to open the ones they suggest */
	private void watchFeatures() {
		HintCenter.watch("search.files", mntmFileContentSearch);
		HintCenter.watch("quick.open", mntmFileQuickSearch);
		HintCenter.watch("logsearch", mntmLogSearch);
		HintCenter.watch("quick.notes", mntmQuickNotes);
		HintCenter.watch("password", mntmgenerateKeyPswSub);
		HintCenter.watch("vault", mntmPasswordVault);
		HintCenter.watch("crypter", mntmCreepter);
		HintCenter.watch("system.info", mntmhwInfo);
		HintCenter.watch("disk.usage", mntmDiskUsage);
		HintCenter.watch("media.player", mntmMediaPlayer);
		HintCenter.watch("media.converter", mntmMediaConverter);
		HintCenter.watch("hash", mntmHashChecker);
		HintCenter.watch("cli", mntmCommandLine);
		HintCenter.watch("image.studio", mntmImageViewer);
		HintCenter.watch("look", mntmCustomizeUIView);
		HintCenter.watch("options", mntmGenOpt);
		HintCenter.watch("guide", mntmUserDocumentation);
		HintCenter.watch("chat", mntmLinkChat);
		HintCenter.watch("network", mntmnetInfo);
		HintCenter.watch("updates", mntmLookForPlugins);
		HintCenter.action("file.editor", () -> {
			HintCenter.used("file.editor");
			mntmTextEditor.doClick(0);
		});
		HintCenter.action("terminal", () -> {
			mntmReturnToWelcome.doClick(0);
			HomeTerminalSession.get().clearInput();
			HomeTerminalSession.get().insert("easter eggs");
			HomeTerminalSession.get().submit();
		});
	}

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

	/** The "?" of the main window: the guide of the page shown, also with F1 */
	private void createContextHelp() {
		Runnable open = () -> GuideHelp.open(ctx.frame(), currentPageAnchor());
		mntmContextHelp = item("", open);
		mntmContextHelp.setIcon(new HelpIcon(18));
		mntmContextHelp.setToolTipText(I18n.t("help.tooltip"));
		menuBar.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F1, 0), "pageHelp");
		menuBar.getActionMap().put("pageHelp", new javax.swing.AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(java.awt.event.ActionEvent e) {
				open.run();
			}
		});
	}

	/** Section of the guide about the page of the main window */
	String currentPageAnchor() {
		if (ctx.navigator().isTextEditorActive(false)) {
			return GuideAnchors.EDITOR;
		}
		if (ctx.navigator().isCrypterActive(false)) {
			return GuideAnchors.CRYPTER;
		}
		return ctx.navigator().isConfManagerActive(false) ? GuideAnchors.CONFIG_MANAGER : GuideAnchors.HOME;
	}

	/** Language, pin on top, top-right toggles of the current module, resources, restart, exit, Windows context menu */
	private void createWindowEntries() {
		mntmLanguage = item("", () -> LanguageDialog.open(gui.getMainFrame(), MainGUI.currentConfiguration));
		mntmPinApplicationOnTop = item("", () -> actions.togglePinOnTop(mntmPinApplicationOnTop));
		createContextHelp();

		// top-right toggles, from right to left: the current module sets what they do
		for (int i = 0; i < 3; i++) {
			MainGUI.toggleTopRightActions.add(() -> {
			});
			final int index = i;
			mntmTopRightToggles.add(item("", () -> MainGUI.toggleTopRightActions.get(index).doOnClick()));
		}

		mntmOptimizeResourcesUsage = item("", () -> actions.optimizeResources(mntmOptimizeResourcesUsage));

		AtomicBoolean restarting = new AtomicBoolean();
		createRights(restarting);
		mntmRestart = item(I18n.t("app.restart"), MenuActions.once(restarting, () -> MainGuiManager.restartApplication(false)));
		mntmRestartAsAdmin = item(I18n.t("app.restart_as_administrator"), MenuActions.once(restarting, () -> MainGuiManager.restartApplication(true)));
		mntmExit = item(I18n.t("common.exit"), MenuActions.once(MainGuiManager::askForExit));

		mntmAddToWindowsContextmenu = item(I18n.t("app.add_to_windows_context_menu_after"), actions::addToWindowsContextMenu);
		mntmRemoveFromWindowsContextmenu = item(I18n.t("app.remove_from_windows_file_right_click"), actions::removeFromWindowsContextMenu);

		mntmFullScreenMode = item(I18n.t("app.full_screen_mode"), actions::toggleFullScreen);
		mntmImmersiveMode = item(I18n.t("app.switch_immersive_mode_on_off_press"), () -> MainGUI.mainGuiUtils.immersiveModeToggle());
	}

	/** The shield: rights ScreepT runs with, what changes as administrator and how to switch */
	private void createRights(AtomicBoolean restarting) {
		ActionListener restart = MenuActions.once(restarting, () -> MainGuiManager.restartApplication(true));
		mntmRights = item("", e -> {
			ProcessRights rights = ProcessRights.current();
			if (rights.canBecomeAdministrator()) {
				restart.actionPerformed(e); // it asks for confirmation
			} else {
				MainGUI.dialogHelper.info(rights.description(), GeneralConfig.APPLICATION_SHORT_NAME);
			}
		});
		mntmRights.setIcon(new ShieldIcon(20, false));
		mntmRights.addMouseListener(new MouseAdapter() {
			private int usualDelay;

			@Override
			public void mouseEntered(MouseEvent e) {
				ToolTipManager tips = ToolTipManager.sharedInstance();
				usualDelay = tips.getDismissDelay();
				tips.setDismissDelay(RIGHTS_TIP_MS); // long to read
				if (mntmRights.getToolTipText() != null) {
					mntmRights.setToolTipText(ProcessRights.current().description()); // the language can have changed
				}
			}

			@Override
			public void mouseExited(MouseEvent e) {
				if (usualDelay > 0) {
					ToolTipManager.sharedInstance().setDismissDelay(usualDelay);
				}
			}
		});
		Thread reader = new Thread(() -> {
			ProcessRights rights = ProcessRights.current();
			SwingUtilities.invokeLater(() -> {
				mntmRights.setIcon(new ShieldIcon(20, rights.isElevated()));
				mntmRights.setToolTipText(rights.description());
			});
		}, "process-rights");
		reader.setDaemon(true);
		reader.start();
	}

	/** Load, import, save, export, reload and reset of the configuration (ini files) and of the panels */
	private void createConfigurationEntries() {
		mntmloadPrjSub = item(I18n.t("app.load_custom_configuration"), MenuActions.once(() -> {
			INIfileChoosER.readNLoadIniFile(MainGUI.currentConfiguration, GeneralConfig.DEFAULT_INI_FOLDER);
			MainGUI.updateGuiFromCurrConfig();
		}));
		mntmImportFromOtherScreepTPrjSub = item(I18n.t("app.load_configuration_from_other_installation"),
				MenuActions.once(() -> INIfileChoosER.loadDefaultsFromOtherInstallation(false)));
		mntmSaveCurrent = item(I18n.t("app.save_current_configuration"),
				MenuActions.once(() -> INIfileChoosER.saveCurrentConf(MainGUI.currentConfiguration, MainGUI.mainFrameScreept)));
		mntmExportPrjSub = item(I18n.t("app.export_current_configuration"),
				MenuActions.once(() -> INIfileChoosER.exportIniFile(MainGUI.currentConfiguration, (JLabel) null)));
		mntmReloadPrjSub = item(I18n.t("app.reload_configuration"), MenuActions.once(actions::reloadDefaultConfiguration));
		mntmSaveCurrentAs = item(I18n.t("app.save_current_configuration_as_default"), MenuActions.once(actions::saveCurrentAsDefault));
		mntmloadSrcrYptDefaultConf = item(I18n.t("app.reset_original_configuration"), MenuActions.once(actions::resetOriginalConfiguration));

		mntmResetAllPanels = item(I18n.t("app.reset_all_panels"), () -> actions.resetPanel(null, "Reset all panels?"));
		mntmResetTextEditor = item(I18n.t("app.reset_text_editor"), () -> actions.resetPanel(TextEditor.class, "Reset TextEditor?"));
		mntmResetCrypterPanel = item(I18n.t("app.reset_creept"), () -> actions.resetPanel(CrypterPanel.class, "Reset Crypter?"));
		mntmResetConfigManager = item(I18n.t("app.reset_configuration_manager"),
				() -> actions.resetPanel(ConfigurationManagerPanel.class, "Reset Conf. Manager?"));
	}

	private void createLogAndFolderEntries() {
		mntmExportLog = item(I18n.t("app.export_event_log"), MenuActions.once(() -> MainGUI.mainGuiManager.exportLogs()));
		mntmEraseLogs = item(I18n.t("app.erase_logs"), MenuActions.once(actions::eraseLogs));
		mntmViewTempFolder = item(I18n.t("app.open_screept_temp_folder"),
				() -> GuiUtilsExtended.openInFileSystem(GeneralConfig.F_USER_PERSONAL_DIR_SCREEPT_FOLDER_VERSION));
		mntmOpenInstallationFolder = item(I18n.t("app.open_current_installation_folder"), actions::openInstallationFolder);
	}

	/** Bulk operations on folders */
	private void createFileSystemEntries() {
		mntmTouppercaseDirectory = item(I18n.t("app.uppercase_first_letter_files_directories"),
				MenuActions.once(() -> gui.lastDirUsed = FilesAndDirectoriesManagerGUI.renameFirstLetterDirNames(MainGUI.mainFrameScreept, gui.lastDirUsed)));
		mntmDeleteDirectoryContentByExtension = item(I18n.t("app.delete_directory_s_content_by_extension"),
				MenuActions.once(() -> FilesAndDirectoriesManagerGUI.deleteContentByExtension(MainGUI.mainFrameScreept, MainGUI.currentConfiguration)));
		mntmDeleteDirectoryAllContentRecursive = item(I18n.t("app.delete_directory_s_content_all_except"),
				MenuActions.once(() -> FilesAndDirectoriesManagerGUI.deleteAllContent(MainGUI.mainFrameScreept, MainGUI.currentConfiguration)));
		mntmEmptyDirectoryRecursive = item(I18n.t("app.empty_all_content_doesn_t_delete"),
				MenuActions.once(() -> FilesAndDirectoriesManagerGUI.deleteOnlyFilesInFolder(MainGUI.mainFrameScreept, MainGUI.currentConfiguration)));
		mntmMakeDirsFromPath = item(I18n.t("app.create_directory_from_string_path"),
				MenuActions.once(() -> FilesAndDirectoriesManagerGUI.makeDirsFromPath(MainGUI.mainFrameScreept, MainGUI.currentConfiguration)));
		mntmCopyDirStructure = item(I18n.t("app.copy_directory_structure_copy_folders_not"),
				MenuActions.once(() -> FilesAndDirectoriesManagerGUI.copyDirStructure(MainGUI.mainFrameScreept, MainGUI.currentConfiguration)));
	}

	/** Entries that open a tool in its own window */
	private void createToolEntries() {
		mntmCustomizeUIView = item(I18n.t("app.customize_graphics"), () -> gui.windowCreator.newGraphicPreferencesFrame());
		mntmGenOpt = item(I18n.t("app.general_options"), () -> gui.windowCreator.newGeneralOptionsFrame());
		// the launcher in "settings only" mode: its options (Java, memory, log level, hide at start...) without leaving ScreepT
		mntmLauncherSettings = item(I18n.t("app.launcher_settings"), MainGuiManager::openLauncherSettings);
		MainMenuBar.mntmThemeEditor = item(I18n.t("app.color_theme_editor"), () -> gui.windowCreator.newSchemeManager());

		mntmgenerateKeyImageSub = item(I18n.t("app.generate_key_image"), () -> gui.windowCreator.newKeyGenFrame());
		mntmgenerateKeyPswSub = item(I18n.t("app.generate_password"), () -> gui.windowCreator.newGeneratePasswordFrame(null));
		mntmViewKeyDictionary = item(I18n.t("app.view_key_dictionary"), () -> gui.windowCreator.newKeyDictionaryFrame());
		mntmPasswordVault = item(I18n.t("vault.title"), () -> screept.gui.vault.VaultFrame.open(gui.getMainFrame()));
		mntmOfficeViewer = item(I18n.t("office.title"), () -> OfficeViewer.open(gui.getMainFrame(), null));
		mntmTxtEditorImpExpCryptedWkspc = item(I18n.t("app.import_export_crypted_workspace"), () -> gui.windowCreator.newImportExportCryptWorkspace());

		MainMenuBar.mntmFileSearch = item(I18n.t("app.search_text_into_files"), () -> gui.windowCreator.fileContentSearch());
		mntmFileContentSearch = item(I18n.t("app.file_content_search"), () -> gui.windowCreator.fileContentSearch());
		mntmFileQuickSearch = item(I18n.t("app.file_name_quick_search"), () -> MainGUI.mainGuiUtils.openQuickSearchIntoWorkspace());
		mntmLogSearch = item(I18n.t("common.logsearch"), () -> LogSearchFrame.open(gui.getMainFrame(), null));
		mntmDiskUsage = item(I18n.t("diskusage.title"), () -> DiskUsageFrame.open(gui.getMainFrame()));
		mntmMediaPlayer = item(I18n.t("media.player"), () -> MediaPlayerPanel.openWindow(gui.getMainFrame(), null));
		mntmMediaConverter = item(I18n.t("media.converter"), () -> MediaConverterFrame.open(gui.getMainFrame(), null));

		mntmnetInfo = item(I18n.t("common.network_info"), () -> gui.windowCreator.newNetInfoFrame());
		mntmhwInfo = item(I18n.t("app.system_info"), () -> gui.windowCreator.newHwInfoFrame());
		mntmHashChecker = item(I18n.t("app.file_hash_checker"), () -> gui.windowCreator.newHashChecker());
		mntmClipboardStandalone = item(I18n.t("app.clipboard_tool"), () -> gui.windowCreator.newClipboardFrame());
		mntmCalculator = item(I18n.t("app.calculator"), () -> CalculatorMainApp.getInstance(gui.getMainFrame()));
		mntmShellStandalone = item(I18n.t("app.system_console"), () -> gui.windowCreator.newShellFrame(true));
		mntmColorPicker = item(I18n.t("app.color_picker"), () -> gui.windowCreator.newColorPickerFrame());
		mntmImageViewer = item(I18n.t("common.image_studio"), actions::openImageStudio);
		// right-side drawer: to-do list with autosave
		mntmQuickNotes = item(I18n.t("app.quick_notes"), () -> QuickNotesDrawer.getInstance(gui.getMainFrame()).toggle());
		mntmKeys = item(I18n.t("app.keys_menu"), () -> {
			if (BetaNotice.CRYPTER.accept(gui.getMainFrame(), ctx.config())) {
				screept.gui.panels.crypter.KeysDialog.showStandalone(gui.getMainFrame());
			}
		});
		mntmLinkChat = item(I18n.t("app.link_chat"), () -> {
			if (!BetaNotice.CHAT.accept(gui.getMainFrame(), ctx.config())) {
				return;
			}
			screept.gui.chat.LinkChatFrame.open(gui.getMainFrame(), () -> ctx.config().getGenOpt().getChatAutosaveEvery());
			screept.gui.chat.LinkChatFrame.showGuideOnce(ctx.config());
		});
	}

	private void createHelpAndUpdateEntries() {
		mntmTeachMe = item(I18n.t("hints.menu"), HintCenter::teach);
		mntmAboutScreept = item(I18n.t("app.about_screept"), () -> gui.windowCreator.newAboutSectionFrame());
		mntmAuthenticity = item(I18n.t("auth.menu"), () -> screept.gui.frames.AuthenticityDialog.open(gui.getMainFrame()));
		mntmLicenseScreept = item(I18n.t("app.license_screept"), () -> gui.windowCreator.newLicenseFrame(false, false));
		mntmChangeLog = item(I18n.t("app.what_s_new_changelog"), () -> gui.windowCreator.newChangeLogFrame());
		mntmUserDocumentation = item(I18n.t("app.user_guide"), () -> gui.windowCreator.newTutorialFrame(true));
		mntmCommandLine = item(I18n.t("cli.title") + " (scpt)", () -> CliSetupDialog.open(ctx.frame()));
		mntmViewWebsite = item(I18n.t("app.visit_website"), () -> SysUtils.openUrlInBrowser("https://" + GeneralConfig.WEBSITE));
		mntmPrivacy = item(I18n.t("app.privacy_policy"), () -> SysUtils.openUrlInBrowser("https://" + GeneralConfig.WEBSITE + "/privacy/"));

		mntmLookForUpdates = item(I18n.t("app.check_for_software_updates"), () -> UpdateChecker.lookForUpdates(false).start());
		mntmUpdateAllPlugins = item(I18n.t("app.update_all_plugins"), () -> UpdateChecker.lookForPluginUpdates(false).start());
		mntmLookForPlugins = item(I18n.t("app.install_plugins"), actions::openPluginManager);
	}

	/** Entries that show a module inside the main window */
	private void createModuleEntries() {
		mntmNewFile = item(I18n.t("app.new_file"), actions::newFile);
		mntmOpenFile = item(I18n.t("app.open_file"), actions::openFile);
		mntmSaveFile = item(I18n.t("common.save"), () -> actions.saveFile(false));
		mntmSaveFileAs = item(I18n.t("editor.save_as"), () -> actions.saveFile(true));
		MainMenuBar.mntmCreepter = item(I18n.t("app.creepter_module_crypt_and_decrypt_files"), () -> MainGUI.mainGuiUtils.startCrypterPanel(false));
		MainMenuBar.mntmInspectCurrentConfiguration = item(I18n.t("app.configuration_manager_module"), () -> MainGUI.mainGuiUtils.startConfigManagerPanel(false));
		MainMenuBar.mntmTextEditor = item(I18n.t("app.text_editor_module"), () -> MainGUI.mainGuiUtils.startTextEditor(false));
		mntmReturnToWelcome = item(I18n.t("app.return_to_welcome_page"), gui::showHomePage);
	}

	/** Hardware info needs a JVM it supports and its tool installed */
	void disableUnsupportedEntries() {
		if (!StartupDialogs.checkJavaVersionMaxCompatibility()) {
			mntmhwInfo.setEnabled(false);
			mntmhwInfo.setToolTipText("This option is unsupported with current JVM version (" + MainGUI.currentJvmVersion
					+ "). Run with version under Max JVM version supported to use this functionality (Max allowed: "
					+ GeneralConfig.MAX_JVM_COMPLETE_COMPATIBILITY + ")");
		} else if (!MainGuiGeneralAppStarter.hwInfoAvailable) {
			mntmhwInfo.setEnabled(false);
			mntmhwInfo.setToolTipText(I18n.t("app.hardware_info_tool_not_found_in"));
		}
	}
}
