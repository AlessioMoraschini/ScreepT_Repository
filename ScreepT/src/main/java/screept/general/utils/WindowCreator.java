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
package screept.general.utils;

import various.common.light.i18n.I18n;

import maingUI.AppContext;
import java.awt.Color;
import java.awt.Dialog;
import java.io.File;
import java.io.IOException;
import java.util.List;

import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import org.apache.log4j.Logger;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;

import gui.commons.frameutils.frame.ClipboardFrame;
import gui.commons.frameutils.frame.ColorPickerFrame;
import gui.commons.frameutils.frame.GeneratePasswordFrame;
import gui.commons.frameutils.frame.HashCheckerFrame;
import gui.commons.help.GuideHelp;
import gui.commons.frameutils.frame.ShellFrame;
import gui.commons.frameutils.frame.arch.ParentFrame;
import gui.commons.frameutils.frame.panels.ShellReadWritePanel;
import gui.commons.frameutils.utils.GuiUtilsExtended;
import gui.texteditor.commons.SchemeManagerGui;
import gui.texteditor.commons.filesearch.FileSearchActions;
import gui.texteditor.commons.filesearch.content.FileContentSearchDialog;
import gui.texteditor.commons.om.themes.ThemesWrapper;
import gui.texteditor.commons.utils.RsyntaxUtils;
import hw.commons.main.HwInfoFrame;
import initializer.configs.impl.INItializer;
import maingUI.MainGUI;
import maingUI.MainGuiGeneralAppStarter;
import maingUI.MainGuiManager;
import network.NetworkUtils;
import network.main.NetInfoFrame;
import os.commons.utils.SysUtils;
import resources.GeneralConfig;
import resources.IconsPathConfigurator;
import screept.gui.frames.AboutSectionFrame;
import screept.gui.frames.ChangeLogFrame;
import screept.gui.frames.GeneralOptionsFrame;
import screept.gui.frames.GraphicPreferencesFrame;
import screept.gui.frames.ImportExportWorkspcCryptFrame;
import screept.gui.frames.KeyDictionaryFrame;
import screept.gui.frames.KeyGenFrame;
import screept.gui.frames.TutorialFrame;
import various.common.light.files.om.FileNamed;
import various.common.light.files.om.SearchResult;
import various.common.light.gui.GuiUtils;
import various.common.light.gui.LightLicenseViewer;
import various.common.light.gui.LightLicenseViewer.UserLicenseChoice;
import various.common.light.gui.ScreepTGuiFactory;
import various.common.light.gui.UpdateProgressPanel;
import various.common.light.gui.dialogs.msg.JOptionHelper;
import various.common.light.om.LimitedConcurrentList;

public class WindowCreator {
	static Logger logger = Logger.getLogger(WindowCreator.class);

	MainGUI mainApplication;

	private final AppContext ctx;

	public WindowCreator(MainGUI mainApplication) {
		this(mainApplication, AppContext.live());
	}

	/** With an explicit application context (tests can pass a fake) */
	public WindowCreator(MainGUI mainApplication, AppContext ctx) {
		this.mainApplication = mainApplication;
		this.ctx = ctx;
		// the "?" buttons of every module read the guide from here (the guide belongs to this module)
		GuideHelp.init(() -> new File[] { TutorialFrame.guideFile(), new File(GeneralConfig.SCREEPT_TUTORIAL_HTML_PATH) },
				anchor -> SwingUtilities.invokeLater(() -> newTutorialFrame(true, anchor)));
	}

	public SchemeManagerGui newSchemeManager() {
		boolean alreadyOpen = SchemeManagerGui.isOpen();
		SchemeManagerGui schemeManager = SchemeManagerGui.getInstance(
				new File(
					GeneralConfig.THEMES_FOLDER_CUSTOM),
					new File(GeneralConfig.THEMES_FOLDER_DEFAULT),
					ctx.config().getTextEditorOpt().font);

		schemeManager.updateIcons(
				new ImageIcon(IconsPathConfigurator.ICON_PAINT_PALETTE),
				new ImageIcon(IconsPathConfigurator.ICON_RELOAD2),
				new ImageIcon(IconsPathConfigurator.ICON_FILE_SAVE),
				new ImageIcon(IconsPathConfigurator.ICON_FILE_SAVE_AS)
		);

		if (!alreadyOpen) {
			// on the theme in use: closing applies the selected one, and only looking must not change it
			schemeManager.openOn(ThemesWrapper.getFromListByPath(ctx.config().getTextEditorOpt().getSelectedTheme(), knownThemes()).path);
			schemeManager.setCloseAction(() -> {
				GeneralConfig.refreshThemes();
				if(ctx.textEditor() != null && ctx.textEditor().subHeaderPanel != null) {
					String wanted = schemeManager.isOtherSchemeChosen() ? schemeManager.getSelectedColorSchemeObj().schemeSource.getAbsolutePath()
							: ctx.config().getTextEditorOpt().getSelectedTheme();
					ctx.textEditor().subHeaderPanel.initComboStyleScheme();
					ctx.textEditor().subHeaderPanel.comboStylesScheme
							.setSelectedItem(ThemesWrapper.getFromListByPath(wanted, ctx.textEditor().subHeaderPanel.themeList));
					ctx.textEditor().textEditorUtils.applySelectedTheme(true);
				}
			});
		}

		schemeManager.setAlwaysOnTop(true);
		schemeManager.setLocationRelativeTo(mainApplication.getMainFrame());

		return schemeManager;
	}

	private static java.util.Vector<ThemesWrapper> knownThemes() {
		try {
			return ThemesWrapper.getDefaultAndCustomWrappers();
		} catch (java.io.IOException e) {
			return ThemesWrapper.getDefaultWrappers();
		}
	}

	public HashCheckerFrame newHashChecker() {

		File targetFile = (ctx.textEditor() != null) ? ctx.textEditor().getCurrentTabEditor().loadedTabObj.loadedFile : null;
		HashCheckerFrame hashCheckerFrame = HashCheckerFrame.getInstance(
				targetFile, mainApplication.getMainFrame(), ctx.config().getTextEditorOpt());

		commonGraphicInitAlwaysOnTop(hashCheckerFrame, "File Hash Checker - ", true);

		return hashCheckerFrame;
	}

	/** The File Hash checker window on a given file (from the file tree) */
	public HashCheckerFrame newHashChecker(File file) {
		HashCheckerFrame hashCheckerFrame = HashCheckerFrame.getInstance(
				file, mainApplication.getMainFrame(), ctx.config().getTextEditorOpt());
		if (file != null) {
			hashCheckerFrame.loadFile(file, true);
		}
		commonGraphicInitAlwaysOnTop(hashCheckerFrame, "File Hash Checker - ", true);
		return hashCheckerFrame;
	}

	public ClipboardFrame newClipboardFrame() {

		ClipboardFrame clipboardFrame = ClipboardFrame.getInstance(
				mainApplication.getMainFrame(), ctx.config().getTextEditorOpt());
		commonGraphicInitAlwaysOnTop(clipboardFrame, "Clipboard Frame - ", true);

		return clipboardFrame;
	}

	private File getLastValidFileFromList(LimitedConcurrentList<FileNamed> list) {
		for(int i = list.getList().size() - 1; i >= 0; i--) {
			FileNamed curr = list.getList().get(i);
			if(curr != null && curr.mFile != null && curr.mFile.exists())
				return curr.mFile;
		}

		return null;
	}

	private void addNWriteLastShellFrameFileToConfig(File toAdd) {

		if(toAdd == null)
			return;

		try {
			ctx.config().getTextEditorOpt().getLastOpenedShellFrameFiles()
				.addLast(new FileNamed(toAdd.getCanonicalPath()));
			ctx.config().writeSingleValue(
					INItializer.TEXT_EDITOR_OPT, "lastOpenedShellFiles",
					ctx.config().getTextEditorOpt().getLastOpenedShellFrameFiles().toQuotedString(";"));
		} catch (IOException e) {
			logger.error("Cannot update last shell file opened in configuration", e);
		}
	}

	public ShellFrame newShellFrame(boolean dark) {
		File lastValid = getLastValidFileFromList(ctx.config().getTextEditorOpt().getLastOpenedShellFrameFiles());

		ShellFrame shellFrame = ShellFrame.getInstance(
				getDarkTextArea(),
				mainApplication.getMainFrame(),
				true,
				lastValid);

		shellFrame.payloadPanel.fileChooser = MainGuiGeneralAppStarter.fileDialogHelper;

		shellFrame.setCloseAction(() -> {
			addNWriteLastShellFrameFileToConfig(shellFrame.getLoadedFile());
			return true;
		});

		((ShellReadWritePanel)shellFrame.payloadPanel).setAfterLoadAction(() -> {
			addNWriteLastShellFrameFileToConfig(shellFrame.getLoadedFile());
		});

		((ShellReadWritePanel)shellFrame.payloadPanel).setAfterSaveAction(() -> {
			addNWriteLastShellFrameFileToConfig(shellFrame.getLoadedFile());
		});

		if(dark)
			((ShellReadWritePanel)shellFrame.payloadPanel).darker();

		bindInteractiveMode((ShellReadWritePanel)shellFrame.payloadPanel);

		commonGraphicInit(shellFrame, "Shell Frame - ", true);

		return shellFrame;
	}

	/** Interactive (terminal) mode of the shell panels: starts from the saved setting and keeps it updated in memory (written to the ini on exit) */
	private void bindInteractiveMode(ShellReadWritePanel panel) {
		panel.setInteractiveMode(ctx.config().getTextEditorOpt().isShellInteractive());
		panel.setOnInteractiveChanged(interactive -> ctx.config().getTextEditorOpt().setShellInteractive(interactive));
	}

	public RSyntaxTextArea getDarkTextArea() {
		RSyntaxTextArea txtArea = new RSyntaxTextArea();
		txtArea.setCurrentLineHighlightColor(Color.DARK_GRAY.darker());
		txtArea.setSelectedTextColor(Color.DARK_GRAY);
		txtArea.setSelectionColor(Color.DARK_GRAY);
		txtArea.setFont(ScreepTGuiFactory.DEFAULT_TEXT_AREA_FONT.deriveFont(GeneralConfig.SHELL_PANEL_FONT_SIZE));
		RsyntaxUtils.setFont(txtArea, ScreepTGuiFactory.DEFAULT_TEXT_AREA_FONT.deriveFont(GeneralConfig.SHELL_PANEL_FONT_SIZE));
		return txtArea;
	}

	public ShellReadWritePanel getShellPanel(boolean dark) {
		File preloadFile = getLastValidFileFromList(ctx.config().getTextEditorOpt().getLastOpenedShellFrameFiles());
		ShellReadWritePanel panel = new ShellReadWritePanel(80000, mainApplication.getMainFrame(), getDarkTextArea());
		panel.darker();
		bindInteractiveMode(panel);

		panel.fileChooser = MainGuiGeneralAppStarter.fileDialogHelper;

		if(preloadFile != null && preloadFile.isFile() && preloadFile.exists())
			panel.loadAction(preloadFile).run();

		panel.setSyncAction(() -> {
			if(ctx.navigator().isTextEditorActive(false))
				ctx.textEditor().textEditorUtils.updateBottomDividerLocation();
		});

		panel.setAfterLoadAction(() -> {
			addNWriteLastShellFrameFileToConfig(panel.loadedFile);
		});

		panel.setAfterSaveAction(() -> {
			addNWriteLastShellFrameFileToConfig(panel.loadedFile);
		});

		if(dark)
			panel.darker();

		panel.pinToTopButton.setEnabled(false);
		panel.pinToTopButton.setVisible(false);

		return panel;
	}

	public ColorPickerFrame newColorPickerFrame() {

		ColorPickerFrame colorPickerFrame = ColorPickerFrame.getInstance(mainApplication.getMainFrame());
		commonGraphicInitAlwaysOnTop(colorPickerFrame, "Color Picker - ", true);

		return colorPickerFrame;
	}

	public GeneratePasswordFrame newGeneratePasswordFrame(Integer passordSizeNullable) {

		GeneratePasswordFrame panelPswKeyGen = GeneratePasswordFrame.getInstance(mainApplication.getMainFrame());

		commonGraphicInit(panelPswKeyGen, "Generate Password - ", true);

		if (passordSizeNullable == null) {
			panelPswKeyGen.unforceLentgh(20);
		} else {
			panelPswKeyGen.forceLentgh(passordSizeNullable);
		}

		return panelPswKeyGen;
	}

	public ImportExportWorkspcCryptFrame newImportExportCryptWorkspace() {

		ImportExportWorkspcCryptFrame panelImportExportTxtEditor = ImportExportWorkspcCryptFrame.getInstance(
				ctx.config().getTextEditorOpt(), ctx.textEditor());

		commonGraphicInit(panelImportExportTxtEditor, "Import/Export crypted Workspace - ", true);

		panelImportExportTxtEditor.setState(java.awt.Frame.NORMAL);
		panelImportExportTxtEditor.syncWithCurrentWOrkspace();

		return panelImportExportTxtEditor;
	}

	public KeyGenFrame newKeyGenFrame() {

		KeyGenFrame panelKeyGen = KeyGenFrame.getInstance(ctx.config());

		commonGraphicInit(panelKeyGen, "IMG Generator - ", true);

    	return panelKeyGen;
	}

	public KeyDictionaryFrame newKeyDictionaryFrame() {

		KeyDictionaryFrame panelKeyDict = KeyDictionaryFrame.getInstance(ctx.config());

		commonGraphicInit(panelKeyDict, "Key Image Vault - ", true);

    	return panelKeyDict;
	}

	public GraphicPreferencesFrame newGraphicPreferencesFrame() {

		GraphicPreferencesFrame panelGuiOptions = GraphicPreferencesFrame.getInstance(ctx.config());

		commonGraphicInitAlwaysOnTop(panelGuiOptions, "Customize UI and Tools - ", true);

		return panelGuiOptions;
	}

	public GeneralOptionsFrame newGeneralOptionsFrame() {

		GeneralOptionsFrame panelGeneralOptions = GeneralOptionsFrame.getInstance(ctx.config());

		commonGraphicInitAlwaysOnTop(panelGeneralOptions, "Generic Options - ", true);

		GuiUtilsExtended.centerComponent(panelGeneralOptions);

		return panelGeneralOptions;
	}

	public void newNetInfoFrame() {

		// the progress dialog is shown on the EDT, while adapters are retrieved in the background: the loader stays alive
		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				UpdateProgressPanel prog = new UpdateProgressPanel(false);
				prog.setLocationRelativeTo(ctx.frame());
				prog.getPb().setIndeterminate(true);
				prog.getLabel().setText("Loading Network informations...");
				prog.getPb().setString(I18n.t("misc.loading") + "...");

				new Thread(new Runnable() {
					@Override
					public void run() {
						NetworkUtils preloaded = null;
						if (NetInfoFrame.singletonInstance == null) {
							try {
								preloaded = new NetworkUtils();
							} catch (Exception e) {
								logger.error("Cannot retrieve network adapters", e);
							}
						}
						final NetworkUtils netUtils = preloaded;
						SwingUtilities.invokeLater(new Runnable() {
							@Override
							public void run() {
								try {
									NetInfoFrame panelNetInfo = NetInfoFrame.getInstance(netUtils);
									panelNetInfo.setResizable(true);
									commonGraphicInitAlwaysOnTop(panelNetInfo, "Network info - ", true);
								} finally {
									prog.forceClose();
								}
							}
						});
					}
				}, "NetInfo-loader").start();
			}
		});
	}

	public FileContentSearchDialog fileContentSearch(List<File> preloadedSourceFiles) {
		FileContentSearchDialog searchDialog = fileContentSearch();
		searchDialog.setSelectedFiles(preloadedSourceFiles);
		return searchDialog;
	}

	public FileContentSearchDialog fileContentSearch() {

		FileContentSearchDialog searchDialog = FileContentSearchDialog.getLazyInstance((JFrame)null, new FileSearchActions() {

			@Override
			public void resultView(SearchResult searchResult, int viewLine) {

				ctx.navigator().openFilesInTextEditor(new File[] {searchResult.ownerFile}, ()->{
					SwingUtilities.invokeLater(()->{
						try {
							JTextArea textArea = ctx.textEditor().getCurrentTabEditor().loadedTabObj.textArea;
							GuiUtils.giveFocusToComponent(textArea);
							int lineCaretOffset = textArea.getLineStartOffset(viewLine-1);
							textArea.setSelectionStart(lineCaretOffset + searchResult.resultLines.get(viewLine).get(0).start);
							textArea.setSelectionEnd(lineCaretOffset + searchResult.resultLines.get(viewLine).get(0).end);
						} catch (Exception e) {
							logger.warn("Cannot select current result into loaded textArea", e);
						}
					});
				});
			}

		});

		searchDialog.setIconImage(new ImageIcon(IconsPathConfigurator.ICON_FILE_SEARCH).getImage());
		searchDialog.setOptions(ctx.config().getFileOpt(), true);
		searchDialog.setVisible(true);
		commonGraphicInit(searchDialog, null);
		return searchDialog;
	}

	public void newHwInfoFrame() {

		GuiUtilsExtended.launchThreadSafeSwing(new Runnable() {
			@Override
			public void run() {
				UpdateProgressPanel prog = new UpdateProgressPanel(false);
				prog.setLocationRelativeTo(ctx.frame());
				prog.getPb().setIndeterminate(true);
				prog.getLabel().setText("Loading System informations...");
				prog.getPb().setString(I18n.t("misc.loading") + "...");

				try {
					final HwInfoFrame panelHwInfo = HwInfoFrame.getInstance();
					SwingUtilities.invokeLater(new Runnable() {
						@Override
						public void run() {
							// fits its content (scroll bars if the screen is not enough) and opens on the monitor of the application
							panelHwInfo.setTitle("Hardware info - " + GeneralConfig.APPLICATION_NAME);
							panelHwInfo.showOnAppScreen(ctx.frame());
						}
					});
				} catch (Throwable e) {
					logger.error("Cannot open the hardware info window", e);
					prog.forceClose();
					new JOptionHelper(ctx.frame()).error(I18n.fmt("msg.cannot_read_hw_info", e));
				} finally {
					prog.forceClose();
				}
			}
		});
	}

	public AboutSectionFrame newAboutSectionFrame() {

		AboutSectionFrame panelAbout = AboutSectionFrame.getInstance(mainApplication);

		commonGraphicInit(panelAbout, "About - ", true);

		panelAbout.setResizable(false);

		return panelAbout;
	}

	public LightLicenseViewer newLicenseFrame(boolean mandatoryDeclineAcceptOptions, boolean closeOnDecline, boolean... visibleFlags) {
		return newLicenseFrame(GeneralConfig.LICENSE_FILE, mandatoryDeclineAcceptOptions, closeOnDecline, visibleFlags);
	}

	public LightLicenseViewer newLicenseFrame(File licenseHtml, boolean mandatoryDeclineAcceptOptions, boolean exitOnDecline, boolean... visibleFlags) {

		LightLicenseViewer licenseViewer;

		if (mandatoryDeclineAcceptOptions) {
			LightLicenseViewer.mandatoryChoice = true;
			UserLicenseChoice choice;
			do{
				licenseViewer = LightLicenseViewer.getInstance(
						licenseHtml,
						"You must accept the terms of use before you start using ScreepT",
						"Terms of use acceptance",
						visibleFlags);
				choice = licenseViewer.userChoice;
				if(choice.equals(UserLicenseChoice.REJECTED)) {
					if (new JOptionHelper(null).yesOrNo(I18n.t("msg.terms_not_accepted_stop_q"))) {
						if (exitOnDecline) {
							MainGuiManager.closeApplication(1);
						} else {
							return licenseViewer;
						}
					}
				}else {
					GeneralConfig.licenseProperties.saveCommentedProperty("LICENSE_ACCEPTED", String.valueOf(true));
				}

			} while(choice.equals(UserLicenseChoice.REJECTED));
		} else {

			LightLicenseViewer.mandatoryChoice = false;
			licenseViewer = LightLicenseViewer.getInstance(GeneralConfig.LICENSE_FILE, "Here are the license and the terms of use", "ScreepT - License and terms of use");
		}

		return licenseViewer;
	}

	public TutorialFrame newTutorialFrame(boolean visible) {
		return newTutorialFrame(visible, null);
	}

	/** The guide, scrolled to the section with this id (null: from the top) */
	public TutorialFrame newTutorialFrame(boolean visible, String anchor) {

		boolean unsupported = false;

		try {
			TutorialFrame opened = TutorialFrame.singletonInstance;
			if (visible && opened != null && opened.isShowing()) {
				if (anchor != null) {
					opened.openAt(anchor);
				}
				bringBack(opened);
				return opened;
			}
			TutorialFrame tutorialFrame = new TutorialFrame();

			if(!SysUtils.getOsInfoLazy().isLinux() && visible) {
				tutorialFrame.reloadHtml();
				commonGraphicInit(tutorialFrame, "Documentation - ", true);
				tutorialFrame.setResizable(true);
				if (anchor != null) {
					tutorialFrame.openAt(anchor);
				}
			}

			return tutorialFrame;
		} catch (Throwable e) {

			unsupported = true;
			logger.error("Unsupported internal html viewer" + TutorialFrame.class, e);
			return null;

		} finally {
			// no JavaFX (e.g. OpenJDK, Java 11+) or Linux: the default browser renders the guide with full HTML and search
			if ((SysUtils.getOsInfoLazy().isLinux() || unsupported) && visible) {
				File htmlTutorialFile = TutorialFrame.guideFile();
				SysUtils.openUrlInBrowserOrdered(htmlTutorialFile.toURI().toString() + (anchor == null ? "" : "#" + anchor));
			}
		}
	}

	public ChangeLogFrame newChangeLogFrame() {

		ChangeLogFrame panelChangeLog = ChangeLogFrame.getInstance(GeneralConfig.CHANGE_LOG_FILE);

		commonGraphicInit(panelChangeLog, "ChangeLog - ", true);

		panelChangeLog.setResizable(true);

		return panelChangeLog;
	}

	// COMMONS INITIALIZATION METHODS //

	/** "Color Picker - " in the current language: the application name after it is not part of the text to translate */
	static String translated(String title) {
		String name = title.trim();
		return name.endsWith("-") ? I18n.tr(name.substring(0, name.length() - 1).trim()) + " - " : I18n.tr(name);
	}

	public void commonGraphicInit(final Dialog newFrame, String title) {


		if(title != null)
			newFrame.setTitle(translated(title) + " " + GeneralConfig.APPLICATION_NAME);

		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				newFrame.setLocationRelativeTo(mainApplication.getMainFrame());
				newFrame.setVisible(true);
			}
		});
	}

	public void commonGraphicInit(final ParentFrame newFrame, String title, boolean autoExtend) {


		newFrame.setMinimumSize(newFrame.getMinimumDimension());
		newFrame.setPreferredSize(newFrame.getDefaultDimension());

		newFrame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		newFrame.setTitle(translated(title) + GeneralConfig.APPLICATION_NAME);

		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
//				if (autoExtend) {
//					GuiUtils.extendFramesAndMoveToTop(mainApplication.getMainFrame(), newFrame, JFrame.MAXIMIZED_BOTH);
//				}
				GuiUtils.centerComponent(newFrame, newFrame.getDefaultDimension());
				newFrame.setLocationRelativeTo(mainApplication.getMainFrame());
				newFrame.setVisible(true);
				bringBack(newFrame);
			}
		});
	}

	/** A window opened before and minimized comes back: showing it again is not enough */
	static void bringBack(java.awt.Frame frame) {
		frame.setExtendedState(frame.getExtendedState() & ~java.awt.Frame.ICONIFIED);
		frame.toFront();
	}

	public void commonGraphicInitAlwaysOnTop(ParentFrame newFrame, String title, boolean autoExtend) {
		newFrame.setAlwaysOnTop(true);
		commonGraphicInit(newFrame, title, autoExtend);
	}
}
