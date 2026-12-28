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
package screept.gui.panels.subpanels.texteditor;

import maingUI.AppContext;
import screept.gui.speech.SpeechBar;
import various.common.light.i18n.I18n;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.util.Vector;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.UnaryOperator;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.AbstractButton;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComponent;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.border.MatteBorder;
import javax.swing.text.AbstractDocument;
import javax.swing.text.BadLocationException;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JToggleButton;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;

import org.apache.log4j.Logger;
import org.fife.rsta.ui.GoToDialog;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;

import com.minhasKamal.ultimateCalculator.CalculatorMainApp;

import gui.commons.dialogutils.JOptionHelperExtended;
import gui.commons.frameutils.frame.EscapeReplacerFrame;
import gui.commons.frameutils.frame.FilePropertiesFrame;
import gui.commons.frameutils.utils.GuiUtilsExtended;
import gui.commons.guistyle.scale.UiScaleManager;
import gui.commons.textarea.om.TextLineNumber;
import gui.texteditor.commons.TextEditTooltips;
import gui.texteditor.commons.dialogs.ReplaceDialogFork;
import gui.texteditor.commons.diff.DiskCompare;
import gui.texteditor.commons.om.SupportedFileTextEditor;
import gui.texteditor.commons.om.TabTextEditorObject;
import gui.texteditor.commons.om.themes.Themes;
import gui.texteditor.commons.om.themes.ThemesWrapper;
import gui.texteditor.commons.utils.RsyntaxUtils;
import gui.texteditor.commons.tabbededitor.CustomTabbedEditor;
import gui.texteditor.commons.utils.ZoomAnchor;
import various.common.light.files.om.FileNamed;
import gui.texteditor.commons.utils.panels.arch.PanelType;
import initializer.configs.impl.INItializer;
import initializer.configs.impl.om.TextEditorOption;
import maingUI.MainGUI;
import maingUI.MainGuiGeneralAppStarter;
import multimedia.conversion.gui.ImageSelector2TextFrame;
import multimedia.conversion.gui.PdfSelector2TextFrame;
import com.formdev.flatlaf.util.UIScale;
import os.commons.utils.SysUtils;
import resources.GeneralConfig;
import screept.gui.hints.HintCenter;
import screept.gui.panels.quicknotes.QuickNotesDrawer;
import resources.IconsPathConfigurator;
import screept.gui.panels.TextEditor;
import screept.gui.panels.subpanels.texteditor.toolbar.EditorIcons;
import gui.commons.panel.WrapRowLayout;
import javax.swing.BorderFactory;
import screept.gui.panels.subpanels.texteditor.toolbar.TextTransforms;
import screept.gui.panels.subpanels.texteditor.toolbar.ToolbarComponents;
import screept.gui.panels.subpanels.texteditor.toolbar.ToolbarStyle;
import screept.gui.utils.texteditor.TextEditorUtils;
import various.common.light.files.FileVarious;
import various.common.light.gui.GuiUtils;
import various.common.light.gui.RXTextUtilities;
import various.common.light.gui.dialogs.font.JFontChooserExtended;
import various.common.light.gui.dialogs.msg.JOptionHelper;
import various.common.light.om.SelectionDtoFull;
import various.common.light.utility.manipulation.EncodingUtils;
import various.common.light.utility.string.StringWorker;
import various.common.light.utility.string.StringWorker.EOL;

/**
 * This panel will contain all buttons to do actions into textEditor, in order to have small and separated module to use into GUI
 * @author Alessio Moraschini
 *
 */
public class TextEditorSubHeadButtonsPanel extends JPanel{
	private static final long serialVersionUID = 5481362170538925466L;

	// TextEditorSubHeadButtonsPanel logger creation
	static Logger logger = Logger.getLogger(TextEditorSubHeadButtonsPanel.class);

	// COLORS DEFAULT DEFINITIONS
	final Color DEFAULT_BCKG_COL;
	final Color DEFAULT_FORE_COL;

	// GENERAL FIELDS //
	public TextEditor parent;
	public TextEditorUtils textEditorUtils;
	public INItializer currentConfiguration;
	public MainGUI mainApplication;

	// SUB-HEADER COMPONENTS

	public JCheckBox chckbxShowTabGrid;
	public JCheckBox chckbxLockLanguage;

	public JLabel lblSIZE;
	public JLabel lblMargin;
	public JLabel lBLMargin;
	public JLabel lblFontSize;
	public JLabel labelTabSize;

	public JButton btnFindText;
	public JButton btnReplaceEscapesSeq;
	public JButton btnGoToLine;
	/** What the functions can do on the tab in front */
	private TabTools tabTools = TabTools.TEXT;
	public JButton btntTextFormat;
	public JButton btnLoadTextFile;
	public JButton btnSaveTextFileAs;
	public JButton btnSaveTextFile;
	public JButton btnCloseAllTabs;
	public JButton btnReloadFromDisk;
	/** Compare of the tab with its saved file in JMeld: shown only with the Code Comparator plugin */
	public JButton btnCompareWithSaved;
	public JButton btnSpeak;
	public JButton btnDictate;
	public JButton btnOpenInScreepT;

	public JToggleButton btnTailMode;
	public JButton btnFullscreen;
	public JButton btnParseImageText;
	public JButton btnParsePdfText;
	public JButton btnFontChooser;
	public JButton btnTemplates;
	private JButton btnNextHistory;
	private JButton btnPrevHistory;
//	public JButton btnDefaultOpt;
	public JButton btnUndo;
	public JButton btnClear;
	public JButton btnRedo;
	public JButton btnQuickFileSearch;
	public JButton btnImpExpCryptedWorkspace;
	public JButton btnNewTab;
	public JButton btnRemoveSpaces;
	public JButton btnRemoveWord;
	public JButton btnViewInExplorer;
	public JButton btnViewInCmd;
	public JButton btnPropertiesPanel;
	public JButton btnCalculator;
	public JButton btnColorSampler;
	private JButton btnThemeEditor;
	public JButton btnBase64Conversion;
	public JButton btnBase64Encode;
	public JButton btnBase64Decode;

	public JToggleButton btnToggleFileView;
	public JToggleButton toggleBtnMap;
	public JToggleButton toggleBtnStructure;
	public JToggleButton toggleBtnClipboard;
	public JToggleButton toggleBtnConsole;
	public JToggleButton toggleButtonSpellCheck;
	public JToggleButton toggleButtonQuickNotes;

	public JSpinner tabSizeSpinner;

	public JComboBox<SupportedFileTextEditor> comboFileFormat;
	public JComboBox<ThemesWrapper> comboStylesScheme;
	public Vector<ThemesWrapper> themeList = new Vector<ThemesWrapper>();

	public JSlider sliderFontSize;
	public JSlider slider_margin;

	// DIALOGS AND JFRAMES
	public ReplaceDialogFork replaceDialog;
	public GoToDialog goToLineDialog;
	public EscapeReplacerFrame escapeReplacerPanel;
	public ImageSelector2TextFrame imageParserBox;
	public PdfSelector2TextFrame pdfParserBox;
	public TextLineNumber lineNumberPanel;
	public FilePropertiesFrame propertiesFrame;
	public CalculatorMainApp calculatorFrame;
	public Thread calculatorMainThread;


	public JOptionHelperExtended dialogHelper;

	TextEditorSubHeadButtonsPanel thisHeaderRef;
	private JButton btnFileContentSearch;
	public JButton btnCopyPath;

	private String lastRemovedWord = "";

	/************************
	*	Main subHeader CONSTRUCTOR
	************************/
	public TextEditorSubHeadButtonsPanel(TextEditor parent) {
		logger.info(this.getClass().getName() + " Starting...");

		putClientProperty(UiScaleManager.CATEGORY_PROPERTY, UiScaleManager.Category.TOOLBAR);
		setBackground(Color.DARK_GRAY);

		thisHeaderRef = this;
		this.parent = parent;
		this.textEditorUtils = parent.textEditorUtils;
		this.currentConfiguration = parent.currentConfiguration;
		this.mainApplication = parent.mainApplication;
		dialogHelper = new JOptionHelperExtended(this.parent);

		DEFAULT_BCKG_COL = currentConfiguration.getTextEditorOpt().backCol;
		DEFAULT_FORE_COL = currentConfiguration.getTextEditorOpt().foreCol;

		// TOOLBAR: groups on one row, wrapped on more rows when the window is narrow.
		// All the public buttons stay: shortcuts and other classes use them; the ones without a place in the row live in the menus.
		setBorder(BorderFactory.createCompoundBorder(new MatteBorder(0, 0, 1, 0, ToolbarStyle.LINE),
				BorderFactory.createEmptyBorder(UIScale.scale(4), UIScale.scale(6), UIScale.scale(4), UIScale.scale(6))));
		setBackground(ToolbarStyle.BACKGROUND);
		setLayout(new WrapRowLayout(UIScale.scale(1), UIScale.scale(2)));
		final JPanel strip = this;

		// FILE
		btnNewTab = new ToolbarComponents.Button(EditorIcons.Kind.NEW_FILE, TextEditTooltips.tooltipNewEmptyTab);
		btnLoadTextFile = new ToolbarComponents.Button(EditorIcons.Kind.OPEN, TextEditTooltips.tooltipLoadTextFile);
		btnSaveTextFile = new ToolbarComponents.Button(EditorIcons.Kind.SAVE, TextEditTooltips.tooltipSaveTextFile);
		btnSaveTextFileAs = new ToolbarComponents.Button(EditorIcons.Kind.SAVE_AS, TextEditTooltips.tooltipSaveTextFileAs);
		btnReloadFromDisk = new ToolbarComponents.Button(EditorIcons.Kind.RELOAD, TextEditTooltips.tooltipReloadFromDisk);
		btnCloseAllTabs = new ToolbarComponents.Button(EditorIcons.Kind.CLOSE_ALL, TextEditTooltips.tooltipRemoveAllDocs);
		addGroup(strip, btnNewTab, btnLoadTextFile, btnSaveTextFile, btnSaveTextFileAs, btnReloadFromDisk, btnCloseAllTabs);

		// EDIT
		btnUndo = new ToolbarComponents.Button(EditorIcons.Kind.UNDO, TextEditTooltips.tooltipUndo);
		btnRedo = new ToolbarComponents.Button(EditorIcons.Kind.REDO, TextEditTooltips.tooltipRedo);
		btnPrevHistory = new ToolbarComponents.Button(EditorIcons.Kind.BACK, TextEditTooltips.tooltipHistoryPrev);
		btnNextHistory = new ToolbarComponents.Button(EditorIcons.Kind.FORWARD, TextEditTooltips.tooltipHistoryNext);
		addGroup(strip, btnUndo, btnRedo, btnPrevHistory, btnNextHistory);

		// FIND
		btnFindText = new ToolbarComponents.Button(EditorIcons.Kind.SEARCH, TextEditTooltips.tooltipFindText);
		btnGoToLine = new ToolbarComponents.Button(EditorIcons.Kind.GOTO, TextEditTooltips.tooltipGoToLine);
		btnFileContentSearch = new ToolbarComponents.Button(EditorIcons.Kind.SEARCH_FILES, TextEditTooltips.tooltipFileContentSearch);
		btnQuickFileSearch = new ToolbarComponents.Button(EditorIcons.Kind.QUICK_OPEN, TextEditTooltips.tooltipQuickFileSearch);
		addGroup(strip, btnFindText, btnGoToLine, btnFileContentSearch, btnQuickFileSearch);

		// TEXT
		btntTextFormat = new ToolbarComponents.Button(EditorIcons.Kind.FORMAT, TextEditTooltips.tooltipFormatCode);
		btnTemplates = new ToolbarComponents.Button(EditorIcons.Kind.TEMPLATE, TextEditTooltips.tooltipTemplatesPanel);
		btnBase64Conversion = new ToolbarComponents.MenuButton(EditorIcons.Kind.BASE64, null, I18n.t("toolbar.base64_tip"), this::buildBase64Menu);
		ToolbarComponents.MenuButton textMenu = new ToolbarComponents.MenuButton(EditorIcons.Kind.TEXT, I18n.t("toolbar.text"), I18n.t("toolbar.text_tip"), this::buildTextMenu);
		addGroup(strip, btntTextFormat, btnTemplates, btnBase64Conversion, textMenu);

		// PANELS (on/off)
		btnToggleFileView = new ToolbarComponents.Toggle(EditorIcons.Kind.SIDEBAR, TextEditTooltips.tooltipFileViewBtn);
		toggleBtnMap = new ToolbarComponents.Toggle(EditorIcons.Kind.MAP, TextEditTooltips.tooltipMapViewBtn);
		toggleBtnStructure = new ToolbarComponents.Toggle(EditorIcons.Kind.STRUCTURE, I18n.t("structure.toggle_tip"));
		toggleBtnStructure.setSelected(currentConfiguration.getTextEditorOpt().structureViewActive);
		toggleBtnStructure.addActionListener(e -> parent.structurePane.toggle());
		toggleBtnClipboard = new ToolbarComponents.Toggle(EditorIcons.Kind.CLIPBOARD, TextEditTooltips.tooltipClipboardViewBtn);
		toggleBtnConsole = new ToolbarComponents.Toggle(EditorIcons.Kind.TERMINAL, TextEditTooltips.tooltipConsoleView);
		toggleBtnConsole.setSelected(currentConfiguration.getTextEditorOpt().bottomViewActive);
		// QUICK NOTES drawer ON/OFF (same as Ctrl+Alt+N), the state follows the drawer whoever opens it
		toggleButtonQuickNotes = new ToolbarComponents.Toggle(EditorIcons.Kind.NOTE, I18n.t("app.show_hide_the_quick_notes_ctrl"));
		toggleButtonQuickNotes.addActionListener(e -> QuickNotesDrawer.getInstance(AppContext.live().frame()).toggle());
		QuickNotesDrawer.addOpenListener(open -> SwingUtilities.invokeLater(() -> toggleButtonQuickNotes.setSelected(open)));
		toggleButtonSpellCheck = new ToolbarComponents.Toggle(EditorIcons.Kind.SPELL, TextEditTooltips.tooltipSpellChecker);
		addGroup(strip, btnToggleFileView, toggleBtnStructure, toggleBtnMap, toggleBtnClipboard, toggleBtnConsole, toggleButtonQuickNotes, toggleButtonSpellCheck);

		// CURRENT FILE
		btnViewInExplorer = new ToolbarComponents.Button(EditorIcons.Kind.FOLDER_OPEN, TextEditTooltips.tooltipViewInSysExplorer);
		btnViewInCmd = new ToolbarComponents.Button(EditorIcons.Kind.TERMINAL, TextEditTooltips.tooltipViewInCommandLine);
		btnCopyPath = new ToolbarComponents.Button(EditorIcons.Kind.COPY, I18n.t("toolbar.copy_path_tip"));
		btnPropertiesPanel = new ToolbarComponents.Button(EditorIcons.Kind.INFO, TextEditTooltips.tooltipViewPropertiesCurrFile);
		// TAIL (eye): follows the file as it grows, on/off for the current tab
		btnTailMode = new ToolbarComponents.Toggle(EditorIcons.Kind.TAIL, TextEditTooltips.tooltipTailMode);
		// FULL SCREEN of the viewer in front (PDF, Markdown...): enabled only on those tabs, F11 does the same
		btnFullscreen = new ToolbarComponents.Button(EditorIcons.Kind.FULLSCREEN, I18n.t("toolbar.fullscreen_tip"));
		btnFullscreen.setEnabled(false);
		btnFullscreen.addActionListener(e -> toggleViewerFullscreen());
		btnCompareWithSaved = new ToolbarComponents.Button(EditorIcons.Kind.COMPARE, I18n.t("editor.compare_with_saved_tip"));
		btnCompareWithSaved.setVisible(DiskCompare.isAvailable());
		btnCompareWithSaved.addActionListener(e -> compareWithSaved());
		addGroup(strip, btnViewInExplorer, btnViewInCmd, btnCopyPath, btnPropertiesPanel, btnTailMode, btnFullscreen, btnCompareWithSaved);

		// VOICE: read aloud and dictate (also in the Tools menu)
		btnSpeak = new ToolbarComponents.Button(EditorIcons.Kind.SPEAK, I18n.t("speech.read_tip"));
		btnDictate = new ToolbarComponents.Button(EditorIcons.Kind.MICROPHONE, I18n.t("speech.dictate_tip"));
		parent.speechBar.light(btnSpeak, true, EditorIcons.of(EditorIcons.Kind.SPEAK, ToolbarStyle.ICON_SIZE, SpeechBar.ACTIVE));
		parent.speechBar.light(btnDictate, false, EditorIcons.of(EditorIcons.Kind.MICROPHONE, ToolbarStyle.ICON_SIZE, SpeechBar.ACTIVE));
		addGroup(strip, btnSpeak, btnDictate);

		// TOOLS and VIEW menus
		ToolbarComponents.MenuButton toolsMenu = new ToolbarComponents.MenuButton(EditorIcons.Kind.TOOLS, I18n.t("toolbar.tools"), I18n.t("toolbar.tools_tip"), this::buildToolsMenu);
		ToolbarComponents.MenuButton viewMenu = new ToolbarComponents.MenuButton(EditorIcons.Kind.VIEW, I18n.t("toolbar.view"), I18n.t("toolbar.view_tip"), this::buildViewMenu);
		addGroup(strip, toolsMenu, viewMenu);

		// functions reached from the menus: they keep their button (listeners, shortcuts) but are not in the row
		btnBase64Encode = menuOnlyButton(TextEditTooltips.tooltipCryptBase64);
		btnBase64Decode = menuOnlyButton(TextEditTooltips.tooltipDecryptBase64);
		btnClear = menuOnlyButton(TextEditTooltips.tooltipClearText);
		btnRemoveSpaces = menuOnlyButton(TextEditTooltips.tooltipRemoveSpaces);
		btnRemoveWord = menuOnlyButton(TextEditTooltips.tooltipRemoveContent);
		btnReplaceEscapesSeq = menuOnlyButton(TextEditTooltips.tooltipReplaceEscapes);
		btnParseImageText = menuOnlyButton(TextEditTooltips.tooltipParseImage);
		btnParsePdfText = menuOnlyButton(TextEditTooltips.tooltipParsePdfTxt);
		btnImpExpCryptedWorkspace = menuOnlyButton(TextEditTooltips.tooltipImpExpCryptedWorkspace);
		btnOpenInScreepT = menuOnlyButton(TextEditTooltips.tooltipOpenInScreept);
		btnCalculator = menuOnlyButton(TextEditTooltips.tooltipBtnCalculator);
		btnColorSampler = menuOnlyButton(TextEditTooltips.tooltipBtnColorSampler);
		btnFontChooser = menuOnlyButton(TextEditTooltips.tooltipFontChooser);
		// font is chosen in Graphic preferences (Text editor section)

		// glue: language and theme stay together on the right, also when they go to a new row
		JPanel glue = new JPanel();
		glue.setOpaque(false);
		glue.putClientProperty(WrapRowLayout.GROUP, true);
		glue.putClientProperty(WrapRowLayout.GROW, 0);
		strip.add(glue);

		// LANGUAGE and THEME
		comboFileFormat = new JComboBox<SupportedFileTextEditor>();
		comboFileFormat.setToolTipText(TextEditTooltips.tooltipComboFileFormat);
		comboFileFormat.setCursor(GuiUtilsExtended.CURSOR_HAND);
		comboFileFormat.setModel(new DefaultComboBoxModel<SupportedFileTextEditor>(SupportedFileTextEditor.values()));
		// the first of the list is Assembly: a new tab is plain text
		comboFileFormat.setSelectedItem(SupportedFileTextEditor.TXT);
		comboFileFormat.setFont(GeneralConfig.BUTTON_DEFAULT_FONT.deriveFont(10).deriveFont(Font.PLAIN));
		comboFileFormat.setMinimumSize(new Dimension(UIScale.scale(70), UIScale.scale(26)));
		comboFileFormat.setPreferredSize(new Dimension(UIScale.scale(112), UIScale.scale(26)));
		strip.add(comboFileFormat);

		chckbxLockLanguage = new JCheckBox(I18n.t("app.lock"));
		chckbxLockLanguage.setOpaque(false);
		chckbxLockLanguage.setContentAreaFilled(false); // FlatLaf fills it otherwise, opaque or not
		chckbxLockLanguage.setToolTipText(TextEditTooltips.tooltipChckbxLockLanguage);
		chckbxLockLanguage.setCursor(GuiUtilsExtended.CURSOR_HAND);
		chckbxLockLanguage.setIconTextGap(2);
		chckbxLockLanguage.setForeground(ToolbarStyle.ICON);
		chckbxLockLanguage.setFont(chckbxLockLanguage.getFont().deriveFont(Font.PLAIN));
		chckbxLockLanguage.setFocusable(false);
		strip.add(chckbxLockLanguage);
		ToolbarComponents.Separator themeSeparator = new ToolbarComponents.Separator();
		themeSeparator.putClientProperty(WrapRowLayout.SEPARATOR, null); // same group: no break here
		strip.add(themeSeparator);

		comboStylesScheme = new JComboBox<ThemesWrapper>();
		comboStylesScheme.setMinimumSize(new Dimension(UIScale.scale(70), UIScale.scale(26)));
		comboStylesScheme.setPreferredSize(new Dimension(UIScale.scale(132), UIScale.scale(26)));
		initComboStyleScheme();
		comboStylesScheme.setToolTipText(TextEditTooltips.tooltipComboStyleScheme);
		comboStylesScheme.setCursor(GuiUtilsExtended.CURSOR_HAND);
		comboStylesScheme.setFont(GeneralConfig.BUTTON_DEFAULT_FONT.deriveFont(10).deriveFont(Font.PLAIN));
		strip.add(comboStylesScheme);

		btnThemeEditor = new ToolbarComponents.Button(EditorIcons.Kind.PALETTE, TextEditTooltips.tooltipThemeEditor);
		strip.add(btnThemeEditor);

		// STATE HOLDERS: tab size, tab grid, margin and font size are set from the View menu and from the graphic preferences
		labelTabSize = new JLabel(I18n.t("app.tab_size"));
		tabSizeSpinner = new JSpinner();
		tabSizeSpinner.setToolTipText(TextEditTooltips.tooltipTabSize);
		tabSizeSpinner.setModel(new SpinnerNumberModel(currentConfiguration.getTextEditorOpt().getTabSize(), 1, 9, 1));

		chckbxShowTabGrid = new JCheckBox(I18n.t("app.show_tabs"));
		chckbxShowTabGrid.setToolTipText(TextEditTooltips.tooltipShowTabGrid);
		chckbxShowTabGrid.setSelected(currentConfiguration.getTextEditorOpt().isTabLineVisible());

		lblMargin = new JLabel("Margin: ");
		lBLMargin = new JLabel("12");
		lblFontSize = new JLabel("Size: ");
		lblFontSize.setToolTipText(TextEditTooltips.tooltipIncreaseTextSize);
		lblSIZE = new JLabel(String.valueOf(GeneralConfig.DEFAULT_FONT.getSize()) + " Px");
		lblSIZE.setToolTipText(TextEditTooltips.tooltipIncreaseTextSize);

		sliderFontSize = new JSlider(4, 100);
		sliderFontSize.setToolTipText(TextEditTooltips.tooltipIncreaseTextSize);
		sliderFontSize.setValue(currentConfiguration.getTextEditorOpt().getFont().getSize());

		slider_margin = new JSlider(0, 100, 0);

		addHandlers();
		watchFeatures();

		if(currentConfiguration.getTextEditorOpt().spellChecker) {
			// Initially not selected
			boolean last = toggleButtonSpellCheck.isSelected();
			toggleButtonSpellCheck.doClick(0);
			toggleButtonSpellCheck.setSelected(!last);
		}

		logger.info(this.getClass().getName() + ": ready!");
	}

	/** What the hints know of the editor: which functions are used, and how to open the ones they suggest */
	private void watchFeatures() {
		HintCenter.watch("find", btnFindText);
		HintCenter.watch("goto", btnGoToLine);
		HintCenter.watch("save", btnSaveTextFile);
		btnSaveTextFile.addActionListener(e -> HintCenter.used("file.editor"));
		HintCenter.watch("new.tab", btnNewTab);
		HintCenter.watch("open", btnLoadTextFile);
		HintCenter.watch("open.cmd", btnViewInCmd);
		HintCenter.watch("format", btntTextFormat);
		HintCenter.watch("templates", btnTemplates);
		HintCenter.watch("structure", toggleBtnStructure);
		HintCenter.watch("map", toggleBtnMap);
		HintCenter.watch("clipboard", toggleBtnClipboard);
		HintCenter.watch("console", toggleBtnConsole);
		HintCenter.action("symbols", () -> gui.texteditor.commons.om.EditorExtras.showSymbols(parent.getCurrentTabEditor().loadedTabObj.textArea));
		HintCenter.action("macros", () -> gui.texteditor.commons.om.EditorExtras.showMacros(parent.getCurrentTabEditor().loadedTabObj.textArea));
		HintCenter.action("shortcuts", this::showShortcuts);
	}

	private void showShortcuts() {
		HintCenter.used("shortcuts");
		gui.texteditor.commons.dialogs.ShortcutsDialog.show(parent.parentFrame, saved -> {
			currentConfiguration.getTextEditorOpt().customShortcuts = saved;
			currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "customShortcuts", saved);
		});
	}

	/** Adds a group of toolbar components to the strip, with a thin separator before it (except for the first group) */
	private static void addGroup(JPanel strip, JComponent... items) {
		if (strip.getComponentCount() > 0) {
			strip.add(new ToolbarComponents.Separator());
		}
		for (JComponent item : items) {
			strip.add(item);
		}
	}

	/** Aligns the tail toggle with the tail mode of the current tab */
	public void syncTailToggle() {
		TabTextEditorObject obj = parent.getCurrentTabEditor().loadedTabObj;
		if (obj != null) {
			btnTailMode.setSelected(obj.getTailMode().get());
		}
	}

	/** Button that is not in the toolbar row: it keeps its listeners (shortcuts, menu entries) */
	private static JButton menuOnlyButton(String tooltip) {
		JButton button = new JButton("");
		button.setToolTipText(tooltip);
		return button;
	}

	private JMenuItem menuItem(EditorIcons.Kind kind, String text, Runnable action) {
		JMenuItem item = new JMenuItem(text, EditorIcons.of(kind, 16));
		item.addActionListener(e -> action.run());
		return item;
	}

	/** Menu entry that runs a button (same listeners and shortcuts), enabled and described like the button */
	private JMenuItem buttonItem(EditorIcons.Kind kind, String text, AbstractButton target) {
		JMenuItem item = menuItem(kind, text, () -> target.doClick(0));
		item.setEnabled(target.isEnabled());
		item.setToolTipText(target.getToolTipText());
		return item;
	}

	private JCheckBoxMenuItem checkItem(EditorIcons.Kind kind, String text, boolean selected, Runnable action) {
		JCheckBoxMenuItem item = new JCheckBoxMenuItem(text, EditorIcons.of(kind, 16), selected);
		item.addActionListener(e -> action.run());
		return item;
	}

	/** Encodes in Base64, or decodes, the selected text (the whole text when nothing is selected) */
	public void convertBase64(boolean encode) {
		EncodingUtils encoding64 = new EncodingUtils();
		EncodingUtils.stringEncoding = currentConfiguration.getGenOpt().getCharset();

		SwingUtilities.invokeLater(() -> {
			RSyntaxTextArea textArea = parent.getCurrentTabEditor().loadedTabObj.textArea;
			textArea.setCursor(GuiUtilsExtended.CURSOR_WAIT);

			parent.getCurrentTabEditor().loadedTabObj.textArea.getUndoManager().beginInternalAtomicEdit();

			SelectionDtoFull dto = new SelectionDtoFull(textArea);
			String currEncoding = SysUtils.getCurrentSystemEncoding();
			try {
				String converted = "";

				if (encode) {
					// Convert only selection an inject in the place of current selection
					converted = encoding64.encodeBase64(dto.getSelectedOrAllText().getBytes(currEncoding));
				} else {
					converted = encoding64.decodeBase64(dto.getSelectedOrAllText());
				}

				if (dto.isSomethingSelected(false)) {
					dto.replaceSelection(converted, false, false);

				} else {
					dto.replaceAllText(converted, false);
				}

			} catch (Exception e1) {
				dialogHelper.error(I18n.t("app.something_has_gone_wrong"), "An Error Occurred");
				logger.error("An error occurred tryin' to convert using base64 (SelectedText = " + dto.isSomethingSelected(false));
			} finally {
				try {
					dto.applySelectionDTO(textArea);
				} catch (Exception e) {
					logger.error("Error with textarea selection reapply after base 64 conversion", e);
				}

				textEditorUtils.updateCurrentUnsavedFromFileRead();
				textArea.setCursor(GuiUtilsExtended.CURSOR_DEFAULT);

				parent.getCurrentTabEditor().revalidateFoldingPainted(textArea);
				parent.getCurrentTabEditor().loadedTabObj.textArea.getUndoManager().endInternalAtomicEdit();
			}
		});
	}

	/** "64" menu: the selection (or the whole text) to and from Base64 */
	private JPopupMenu buildBase64Menu() {
		JPopupMenu menu = new JPopupMenu();
		menu.add(buttonItem(EditorIcons.Kind.BASE64, I18n.t("toolbar.base64_encode"), btnBase64Encode));
		menu.add(buttonItem(EditorIcons.Kind.BASE64, I18n.t("toolbar.base64_decode"), btnBase64Decode));
		return menu;
	}

	/** "Text" menu: clean-up and transformations of the selection (or of the whole text when nothing is selected) */
	private JPopupMenu buildTextMenu() {
		JPopupMenu menu = new JPopupMenu();
		if (parent.isDataFile()) {
			menu.add(menuItem(EditorIcons.Kind.INFO, I18n.t("datacheck.menu_check"), parent::checkCurrentData));
			menu.add(buttonItem(EditorIcons.Kind.FORMAT, I18n.t("datacheck.menu_format"), btntTextFormat));
			menu.add(menuItem(EditorIcons.Kind.REMOVE_SPACES, I18n.t("datacheck.menu_minify"), parent::minifyCurrentData));
			menu.addSeparator();
		}
		menu.add(menuItem(EditorIcons.Kind.SORT, I18n.t("toolbar.sort_lines_az"), () -> transformText(t -> TextTransforms.sortLines(t, true))));
		menu.add(menuItem(EditorIcons.Kind.SORT, I18n.t("toolbar.sort_lines_za"), () -> transformText(t -> TextTransforms.sortLines(t, false))));
		menu.add(menuItem(EditorIcons.Kind.DEDUPE, I18n.t("toolbar.remove_duplicate_lines"), () -> transformText(TextTransforms::removeDuplicateLines)));
		menu.add(menuItem(EditorIcons.Kind.EMPTY_LINES, I18n.t("toolbar.remove_empty_lines"), () -> transformText(TextTransforms::removeEmptyLines)));
		menu.add(menuItem(EditorIcons.Kind.TRIM, I18n.t("toolbar.trim_trailing_spaces"), () -> transformText(TextTransforms::trimTrailingSpaces)));
		menu.addSeparator();
		menu.add(menuItem(EditorIcons.Kind.CASE, I18n.t("toolbar.uppercase"), () -> transformText(TextTransforms::toUpperCase)));
		menu.add(menuItem(EditorIcons.Kind.CASE, I18n.t("toolbar.lowercase"), () -> transformText(TextTransforms::toLowerCase)));
		menu.add(menuItem(EditorIcons.Kind.CASE, I18n.t("toolbar.title_case"), () -> transformText(TextTransforms::toTitleCase)));
		menu.addSeparator();
		menu.add(buttonItem(EditorIcons.Kind.REMOVE_SPACES, I18n.t("toolbar.remove_spaces"), btnRemoveSpaces));
		menu.add(buttonItem(EditorIcons.Kind.ERASE, I18n.t("toolbar.remove_content"), btnRemoveWord));
		menu.add(buttonItem(EditorIcons.Kind.ESCAPE, I18n.t("toolbar.replace_escapes"), btnReplaceEscapesSeq));
		menu.add(buttonItem(EditorIcons.Kind.TRASH, I18n.t("toolbar.clear_text"), btnClear));
		menu.addSeparator();
		menu.add(menuItem(EditorIcons.Kind.RELOAD, I18n.t(gui.texteditor.commons.om.EditorExtras.isRecording() ? "toolbar.macro_stop" : "toolbar.macro_record"),
				() -> gui.texteditor.commons.om.EditorExtras.toggleMacro(parent.getCurrentTabEditor().loadedTabObj.textArea)));
		JMenuItem playMacro = menuItem(EditorIcons.Kind.REDO, I18n.t("toolbar.macro_play"),
				() -> gui.texteditor.commons.om.EditorExtras.playMacro(parent.getCurrentTabEditor().loadedTabObj.textArea));
		playMacro.setEnabled(gui.texteditor.commons.om.EditorExtras.hasMacro());
		menu.add(playMacro);
		menu.add(menuItem(EditorIcons.Kind.TOOLS, I18n.t("toolbar.macros"),
				() -> gui.texteditor.commons.om.EditorExtras.showMacros(parent.getCurrentTabEditor().loadedTabObj.textArea)));
		menu.add(menuItem(EditorIcons.Kind.SEARCH, I18n.t("toolbar.select_next"),
				() -> parent.getCurrentTabEditor().loadedTabObj.textArea.multiCaret.selectNext()));
		menu.add(menuItem(EditorIcons.Kind.SORT, I18n.t("toolbar.insert_numbers"),
				() -> gui.texteditor.commons.om.EditorExtras.insertNumbers(parent.getCurrentTabEditor().loadedTabObj.textArea)));
		menu.add(menuItem(EditorIcons.Kind.GOTO, I18n.t("toolbar.go_to_symbol"),
				() -> gui.texteditor.commons.om.EditorExtras.showSymbols(parent.getCurrentTabEditor().loadedTabObj.textArea)));
		gui.texteditor.commons.om.TabTextEditorObject shownTab = parent.getCurrentTabEditor().loadedTabObj;
		menu.add(gui.texteditor.commons.om.Bookmarks.submenu(shownTab.textArea));
		menu.add(changeItem(EditorIcons.Kind.REDO, "changes.next", "change.next", () -> shownTab.diffGutter.goToChange(true)));
		menu.add(changeItem(EditorIcons.Kind.UNDO, "changes.previous", "change.prev", () -> shownTab.diffGutter.goToChange(false)));
		menu.add(menuItem(EditorIcons.Kind.TEXT, I18n.t("toolbar.user_languages"), () -> gui.texteditor.commons.dialogs.UserLanguagesDialog.show(parent.parentFrame, language -> {
			gui.texteditor.commons.om.TabTextEditorObject tab = parent.getCurrentTabEditor().loadedTabObj;
			tab.textArea.setSyntaxEditingStyle(gui.texteditor.commons.udl.UserLanguages.styleOf(language));
		})));
		menu.add(menuItem(EditorIcons.Kind.COPY, I18n.t("toolbar.print"),
				() -> gui.texteditor.commons.om.EditorExtras.print(parent.getCurrentTabEditor().loadedTabObj.textArea)));
		disableTextEntries(menu);
		menu.add(menuItem(EditorIcons.Kind.TOOLS, I18n.t("toolbar.keyboard_shortcuts"), this::showShortcuts));
		return menu;
	}

	private JMenuItem changeItem(EditorIcons.Kind kind, String textId, String keyId, Runnable action) {
		JMenuItem item = menuItem(kind, I18n.t(textId), action);
		item.setAccelerator(gui.texteditor.commons.om.EditorKeymap.current(keyId).toKeyStroke());
		return item;
	}

	/** On a viewer tab the entries that work on the text have nothing to work on */
private void disableTextEntries(JPopupMenu menu) {
	if (!tabTools.text) {
		for (java.awt.Component entry : menu.getComponents()) {
			entry.setEnabled(false);
		}
	}
}

/** "Tools" menu: the functions used less often (calculator, color sampler, conversions, workspace) */
	private JPopupMenu buildToolsMenu() {
		JPopupMenu menu = new JPopupMenu();
		menu.add(buttonItem(EditorIcons.Kind.CALCULATOR, I18n.t("toolbar.calculator"), btnCalculator));
		menu.add(buttonItem(EditorIcons.Kind.PICKER, I18n.t("toolbar.color_sampler"), btnColorSampler));
		menu.addSeparator();
		menu.add(buttonItem(EditorIcons.Kind.OCR, I18n.t("toolbar.image_to_text"), btnParseImageText));
		menu.add(buttonItem(EditorIcons.Kind.PDF, I18n.t("toolbar.pdf_to_text"), btnParsePdfText));
		boolean reading = parent.speechBar.isReading();
		boolean dictating = parent.speechBar.isDictating();
		JMenuItem speak = buttonItem(EditorIcons.Kind.SPEAK, I18n.t(reading ? "toolbar.stop_speaking" : "toolbar.speak"), btnSpeak);
		JMenuItem dictate = buttonItem(EditorIcons.Kind.MICROPHONE, I18n.t(dictating ? "speech.stop_dictating" : "speech.dictate"), btnDictate);
		speak.setIcon(EditorIcons.of(EditorIcons.Kind.SPEAK, 16, reading ? SpeechBar.ACTIVE : null));
		dictate.setIcon(EditorIcons.of(EditorIcons.Kind.MICROPHONE, 16, dictating ? SpeechBar.ACTIVE : null));
		menu.add(speak);
		menu.add(dictate);
		menu.addSeparator();
		menu.add(buttonItem(EditorIcons.Kind.LOCK, I18n.t("toolbar.crypted_workspace"), btnImpExpCryptedWorkspace));
		menu.add(buttonItem(EditorIcons.Kind.SCREEPT, I18n.t("toolbar.open_in_screept"), btnOpenInScreepT));
		return menu;
	}

	/** The zoom keeps still what the mouse points at, in any of the panels; null when it is elsewhere (then the line of the caret is centered) */
	private ZoomAnchor textUnderMouse() {
		for (CustomTabbedEditor panel : parent.tabbedEditorsList) {
			if (panel.loadedTabObj != null && !panel.loadedTabObj.isEmbeddedViewer()) {
				ZoomAnchor anchor = ZoomAnchor.underMouse(panel.loadedTabObj.textArea);
				if (anchor != null) {
					return anchor;
				}
			}
		}
		return null;
	}

	/** Changes the font size of the editor, within the limits of the slider */
	public void zoomBy(int points) {
		sliderFontSize.setValue(sliderFontSize.getValue() + points);
	}

	public void resetZoom() {
		sliderFontSize.setValue(TextEditorOption.DEFAULT_FONT.getSize());
	}

	/** "View" menu: how the text is shown (wrap, invisible characters, tab size, zoom) */
	private JPopupMenu buildViewMenu() {
		JPopupMenu menu = new JPopupMenu();
		final TextEditorOption options = currentConfiguration.getTextEditorOpt();
		menu.add(checkItem(EditorIcons.Kind.WRAP, I18n.t("toolbar.word_wrap"), parent.headerPanel.chkCutWordsTo.isSelected(), () -> parent.headerPanel.chkCutWordsTo.doClick(0)));
		menu.add(checkItem(EditorIcons.Kind.WHITESPACE, I18n.t("toolbar.show_whitespace"), options.whiteSpaceVisible, () -> toggleInvisibleCharacters(true)));
		menu.add(checkItem(EditorIcons.Kind.EOL, I18n.t("toolbar.show_line_ends"), options.markEndOfLine, () -> toggleInvisibleCharacters(false)));
		menu.add(checkItem(EditorIcons.Kind.TAB_SIZE, I18n.t("toolbar.show_tab_grid"), chckbxShowTabGrid.isSelected(), () -> chckbxShowTabGrid.doClick(0)));

		menu.add(checkItem(EditorIcons.Kind.STRUCTURE, I18n.t("structure.title"), options.structureViewActive, () -> toggleBtnStructure.doClick(0)));

		JMenu tabSizeMenu = new JMenu(I18n.t("toolbar.tab_size"));
		tabSizeMenu.setIcon(EditorIcons.of(EditorIcons.Kind.TAB_SIZE, 16));
		ButtonGroup group = new ButtonGroup();
		int currentTabSize = ((Number) tabSizeSpinner.getValue()).intValue();
		for (final int size : new int[] { 2, 3, 4, 6, 8 }) {
			JRadioButtonMenuItem radio = new JRadioButtonMenuItem(String.valueOf(size), size == currentTabSize);
			radio.addActionListener(e -> tabSizeSpinner.setValue(size));
			group.add(radio);
			tabSizeMenu.add(radio);
		}
		menu.add(tabSizeMenu);

		menu.addSeparator();
		menu.add(menuItem(EditorIcons.Kind.ZOOM_IN, I18n.t("toolbar.zoom_in"), () -> zoomBy(2)));
		menu.add(menuItem(EditorIcons.Kind.ZOOM_OUT, I18n.t("toolbar.zoom_out"), () -> zoomBy(-2)));
		menu.add(menuItem(EditorIcons.Kind.ZOOM_RESET, I18n.t("toolbar.zoom_reset"), this::resetZoom));
		disableTextEntries(menu);
		return menu;
	}

	/** Shows or hides spaces/tabs (whitespace = true) or the end of line marks, and remembers the choice */
	private void toggleInvisibleCharacters(boolean whitespace) {
		TextEditorOption options = currentConfiguration.getTextEditorOpt();
		if (whitespace) {
			options.whiteSpaceVisible = !options.whiteSpaceVisible;
			for (TabTextEditorObject tab : parent.getCurrentTabEditor().loadedList.getList()) {
				tab.textArea.setWhitespaceVisible(options.whiteSpaceVisible);
				tab.textArea.repaint();
			}
			currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "whiteSpaceVisible", String.valueOf(options.whiteSpaceVisible));
		} else {
			options.markEndOfLine = !options.markEndOfLine;
			for (TabTextEditorObject tab : parent.getCurrentTabEditor().loadedList.getList()) {
				tab.textArea.setEOLMarkersVisible(options.markEndOfLine);
				tab.textArea.repaint();
			}
			currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "markEndOfLine", String.valueOf(options.markEndOfLine));
		}
	}

	/** Applies a text transformation to the selection, or to the whole text when nothing is selected (one undo step) */
	private void transformText(UnaryOperator<String> operation) {
		HintCenter.used("text.transform");
		TabTextEditorObject loadedTabObj = parent.getCurrentTabEditor().loadedTabObj;
		RSyntaxTextArea textArea = loadedTabObj.textArea;
		int selectionStart = textArea.getSelectionStart();
		int selectionEnd = textArea.getSelectionEnd();
		boolean hasSelection = selectionEnd > selectionStart;
		String source = hasSelection ? textArea.getSelectedText() : textArea.getText();
		String result = operation.apply(source);
		if (result == null || result.equals(source)) {
			return;
		}

		loadedTabObj.textArea.getUndoManager().beginInternalAtomicEdit();
		try {
			AbstractDocument document = (AbstractDocument) textArea.getDocument();
			int caret = textArea.getCaretPosition();
			int from = hasSelection ? selectionStart : 0;
			int length = hasSelection ? selectionEnd - selectionStart : document.getLength();
			document.replace(from, length, result, null);
			if (hasSelection) {
				textArea.setSelectionStart(from);
				textArea.setSelectionEnd(from + result.length());
			} else {
				textArea.setCaretPosition(Math.min(caret, document.getLength()));
			}
		} catch (BadLocationException e) {
			logger.error("Cannot transform the text from the toolbar", e);
		} finally {
			loadedTabObj.textArea.getUndoManager().endInternalAtomicEdit();
			textEditorUtils.updateCurrentUnsavedFromFileRead();
			parent.getCurrentTabEditor().revalidateFoldingPainted(textArea);
		}
	}

	// Add action handlers (listeners) to gui elements (buttons, combo, spinners, textboxes, ecc...)
	private void addHandlers() {

		// COPY the path of the current file
		btnCopyPath.addActionListener(e -> {
			File currentFile = parent.getCurrentTabEditor().loadedTabObj.loadedFile;
			if (currentFile != null) {
				Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(currentFile.getAbsolutePath()), null);
			}
		});

		// TAB SIZE SELECTOR
		tabSizeSpinner.addChangeListener(e -> {
			parent.getCurrentTabEditor().loadedTabObj.textArea.setTabSize((int)tabSizeSpinner.getValue());
			currentConfiguration.getTextEditorOpt().setTabSize((int)tabSizeSpinner.getValue());
		});

		// PROPERTIES - CURRENT FILE
		btnPropertiesPanel.addActionListener(event -> {

			TabTextEditorObject loadedTabObj = parent.getCurrentTabEditor().loadedTabObj;

			if (propertiesFrame == null) {
				loadedTabObj.textArea.setCursor(GuiUtilsExtended.CURSOR_WAIT);
				SwingUtilities.invokeLater(() -> {
					try {
						if (loadedTabObj != null && loadedTabObj.loadedFile != null
								&& loadedTabObj.loadedFile.exists()) {
							propertiesFrame = new FilePropertiesFrame(loadedTabObj.loadedFile, true);
							propertiesFrame.setLocationRelativeTo(parent);
							propertiesFrame.setAlwaysOnTop(true);
							propertiesFrame.setTitle(loadedTabObj.loadedFile.getName());
							propertiesFrame.setVisible(true);
						}
					} catch (Exception e) {
						logger.error(e);
					}
					loadedTabObj.textArea.setCursor(GuiUtilsExtended.CURSOR_TEXT);
				});
			} else {
				if (!propertiesFrame.isActive()) {
					if (loadedTabObj.loadedFile != null && loadedTabObj.loadedFile.exists()) {
						propertiesFrame.refreshValues(loadedTabObj.loadedFile);
					}
					propertiesFrame.toFront();
					propertiesFrame.setVisible(true);
				} else {
					propertiesFrame.dispose();
					propertiesFrame = null;
				}
			}
		});

		// FILE VIEW
		btnToggleFileView.addActionListener(e -> {
			if (btnToggleFileView.isSelected()) {
				btnToggleFileView.setBackground(GeneralConfig.BUTTON_BCKG_COLOR_TXT_EDITOR_DARKER);
				currentConfiguration.getTextEditorOpt().fileTreeActive = true;
			} else {
				btnToggleFileView.setBackground(GeneralConfig.BUTTON_BCKG_COLOR_TXT_EDITOR);
				currentConfiguration.getTextEditorOpt().fileTreeActive = false;
			}
			parent.fileTreeShowOrHide(currentConfiguration.getTextEditorOpt());
			textEditorUtils.refreshTree(parent.getCurrentTabEditor().loadedTabObj.loadedFile, false);

		});

		// COPY TO CLIPBOARD KEEPING STYLE
		btnThemeEditor.addActionListener(e -> AppContext.live().app().windowCreator.newSchemeManager());

		// MAP VIEW
		toggleBtnMap.addActionListener(e -> {
			textEditorUtils.mapToggledByUser();
			SwingUtilities.invokeLater(() -> {
				if (!currentConfiguration.getTextEditorOpt().mapViewActive) {
					toggleBtnMap.setBackground(GeneralConfig.BUTTON_BCKG_COLOR_TXT_EDITOR_DARKER);
					currentConfiguration.getTextEditorOpt().mapViewActive = true;
					textEditorUtils.setRightPanelContent(PanelType.MAP_TXTAREA);

				} else {
					toggleBtnMap.setBackground(GeneralConfig.BUTTON_BCKG_COLOR_TXT_EDITOR.darker());
					currentConfiguration.getTextEditorOpt().mapViewActive = false;
				}
				currentConfiguration.getTextEditorOpt().clipboardViewActive = false;
				parent.rightPaneShowOrHide(true);

				if(currentConfiguration.getTextEditorOpt().mapViewActive)
					textEditorUtils.checkRightVisibleIfEnabled();
			});
		});

		// MAP VIEW
		toggleBtnConsole.addActionListener(e -> {
			SwingUtilities.invokeLater(() -> {
				if(!toggleBtnConsole.isSelected())
					textEditorUtils.saveBottomDividerLocation();

				textEditorUtils.setBottomDividerActive(toggleBtnConsole.isSelected(), true);
			});
		});

		// SPELLCHECKER ON/OFF
		toggleButtonSpellCheck.addActionListener(e -> {
			SwingUtilities.invokeLater(() -> {
				TabTextEditorObject loadedTabObj = parent.getCurrentTabEditor().loadedTabObj;

				if (toggleButtonSpellCheck.isSelected()) {
					loadedTabObj.updateSpellCheckerParser(currentConfiguration.getTextEditorOpt().prefDictspellChecker, true);
					currentConfiguration.getTextEditorOpt().spellChecker = true;
					currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "spellChecker", true);
					toggleButtonSpellCheck.setBackground(GeneralConfig.BUTTON_BCKG_COLOR_TXT_EDITOR_DARKER);
					showSpellCheckerLanguageMenu();

				} else {
					loadedTabObj.disableSpellChecker();
					currentConfiguration.getTextEditorOpt().spellChecker = false;
					currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "spellChecker", false);
					toggleButtonSpellCheck.setBackground(GeneralConfig.BUTTON_BCKG_COLOR_TXT_EDITOR);
				}
			});
		});

		// CLIPBOARD VIEW
		toggleBtnClipboard.addActionListener(e -> {
			SwingUtilities.invokeLater(() -> {
				if (!currentConfiguration.getTextEditorOpt().clipboardViewActive) {
					toggleBtnClipboard.setBackground(GeneralConfig.BUTTON_BCKG_COLOR_TXT_EDITOR_DARKER);
					currentConfiguration.getTextEditorOpt().clipboardViewActive = true;
					textEditorUtils.setRightPanelContent(PanelType.CLIPBOARD_PANEL);
				} else {
					toggleBtnClipboard.setBackground(GeneralConfig.BUTTON_BCKG_COLOR_TXT_EDITOR.darker());
					currentConfiguration.getTextEditorOpt().clipboardViewActive = false;
				}

				currentConfiguration.getTextEditorOpt().mapViewActive = false;
				parent.rightPaneShowOrHide(true);
				if(currentConfiguration.getTextEditorOpt().clipboardViewActive)
					textEditorUtils.checkRightVisibleIfEnabled();
			});
		});

		// OPEN IN SCREEPT CRYPTER
		btnOpenInScreepT.addActionListener(e -> {

			if (parent.getCurrentTabEditor().loadedTabObj.loadedFile != null && parent.getCurrentTabEditor().loadedTabObj.loadedFile.exists()) {
				parent.textEditorUtils.openCurrentFileInScreept();
			} else {
				dialogHelper.error(I18n.t("app.cannot_open_current_file_in_screept"), "Cannot open in screept");
			}

		});

		btnViewInCmd.addActionListener((e)->{
			File loadedFileParent = FileVarious.getParent(parent.getCurrentTabEditor().loadedTabObj.loadedFile);
			SysUtils.cdIntoCommandLine(loadedFileParent);
		});

		// OPEN CURRENT IN SYSTEM EXPLORER
		btnViewInExplorer.addActionListener((e) -> {
			File loadedFileParent = FileVarious.getParent(parent.getCurrentTabEditor().loadedTabObj.loadedFile);
			GuiUtilsExtended.openInFileSystem(loadedFileParent);
		});

		Runnable escapeLastaUpdater = () -> currentConfiguration.getTextEditorOpt().setLastEscapeLanguage(escapeReplacerPanel.getCurrentComboLang());

		// OPEN TEMPLATES PANEL
		btnReplaceEscapesSeq.addActionListener(e -> {
			SwingUtilities.invokeLater(() -> {
				if (!EscapeReplacerFrame.active) {

					escapeReplacerPanel = new EscapeReplacerFrame
					(
						mainApplication.getMainFrame(),
						parent.getCurrentTabEditor().loadedTabObj.textArea,
						btnReplaceEscapesSeq, escapeLastaUpdater
					);

					GuiUtilsExtended.centerComponent(escapeReplacerPanel, escapeReplacerPanel.getDefaultDimension());
					escapeReplacerPanel.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
					escapeReplacerPanel.initComboLang(currentConfiguration.getTextEditorOpt().getLastEscapeLanguage());
					escapeReplacerPanel.setAlwaysOnTop(true);
					escapeReplacerPanel.setVisible(true);
					escapeReplacerPanel.setTitle("Escape<->Special converter - " + GeneralConfig.APPLICATION_NAME);
					btnReplaceEscapesSeq.setEnabled(false);
				} else {
					escapeReplacerPanel.dispatchEvent(new WindowEvent(escapeReplacerPanel, WindowEvent.WINDOW_CLOSING));
				}
				escapeReplacerPanel.setLocationRelativeTo(parent.mainPanel);
			});
		});

		// CALCULATOR OPENER
		btnCalculator.addActionListener(e -> {
			SwingUtilities.invokeLater(() -> {
				if (calculatorFrame == null || !CalculatorMainApp.active) {
					calculatorMainThread = new CalculatorMainApp(AppContext.live().app().getMainFrame());
				}
			});
		});

		// COLOR SAMPLER
		btnColorSampler.addActionListener(e -> {
			SwingUtilities.invokeLater(() -> mainApplication.windowCreator.newColorPickerFrame());
		});

		// IMAGE PARSE INJECTOR
		btnParseImageText.addActionListener(e -> extractTextOfCurrentFile());

		// PDF PARSER INJECTOR
		btnParsePdfText.addActionListener(e -> extractTextOfCurrentFile());

		// SEARCH INTO FILE
		btnFileContentSearch.addActionListener((e)-> {
			mainApplication.windowCreator.fileContentSearch();
		});

		// SEARCH TEXT
		btnFindText.addActionListener(ev -> {
			SwingUtilities.invokeLater(() -> {
				textEditorUtils.addCurrentSelectionToLastSearched();

				if (replaceDialog == null) {
					replaceDialog = textEditorUtils.textAreaDialogs.getReplaceDialog(
							parent.parentFrame, null, textEditorUtils,"successAdvice", "errorAdvice");
					GuiUtilsExtended.setFrameIcon(IconsPathConfigurator.ICON_SEARCH, replaceDialog);
					// every match highlighted, in the text and in the document map
					replaceDialog.getSearchContext().setMarkAll(true);
					replaceDialog.enableFileSearch(textEditorUtils::showSearchResults);
					replaceDialog.onClose(textEditorUtils::closeMapOpenedBySearch);
					try {
						textEditorUtils.textAreaDialogs.setComboItems(
								replaceDialog, currentConfiguration.getTextEditorOpt().lastReplaceTerms.getList(), false);
						textEditorUtils.textAreaDialogs.setComboItems(
								replaceDialog, currentConfiguration.getTextEditorOpt().lastSearchTerms.getList(), true);
					} catch (IllegalArgumentException | IllegalAccessException e) {
						logger.error("Cannot update replace dialog combobox");
					}
					replaceDialog.addWindowListener(new java.awt.event.WindowAdapter() {
						@Override
						public void windowClosing(java.awt.event.WindowEvent windowEvent) {
							// Backup replaced
							currentConfiguration.getTextEditorOpt().lastReplaceTerms.addUniquesToTop(textEditorUtils.textAreaDialogs.replaceList.getList());
							currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "lastReplaceTerms", currentConfiguration.getTextEditorOpt().lastReplaceTerms.toCharSeparatedString(","));

							// Backup searched
							currentConfiguration.getTextEditorOpt().lastSearchTerms.addUniquesToTop(textEditorUtils.textAreaDialogs.searchList.getList());
							currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "lastSearchTerms", currentConfiguration.getTextEditorOpt().lastSearchTerms.toCharSeparatedString(","));

							replaceDialog.dispose();
						}
					});
				} else {
					replaceDialog.setVisible(true);
					replaceDialog.toFront();
					replaceDialog.requestFocus();
				}

				replaceDialog.setLocationRelativeTo(mainApplication.getMainFrame());
			});
		});

		// GOTO LINE
		btnGoToLine.addActionListener(e -> {
			TabTextEditorObject front = parent.getCurrentTabEditor().loadedTabObj;
			if (front.isEmbeddedViewer()) {
				front.viewer.goToLine();
				return;
			}
			SwingUtilities.invokeLater(() -> {
				if (goToLineDialog == null) {
					goToLineDialog = textEditorUtils.textAreaDialogs.getGoToLineDialog(parent.parentFrame);
				} else {
					goToLineDialog.dispatchEvent(new WindowEvent(mainApplication.getMainFrame(), WindowEvent.WINDOW_CLOSING));
					goToLineDialog = textEditorUtils.textAreaDialogs.getGoToLineDialog(parent.parentFrame);
				}
				goToLineDialog.setLocationRelativeTo(mainApplication.getMainFrame());
			});
		});

		// CONVERT TO/FROM base 64
		btnBase64Encode.addActionListener(event -> convertBase64(true));
		btnBase64Decode.addActionListener(event -> convertBase64(false));

		// VIEW/HIDE tab grids
		chckbxShowTabGrid.addActionListener(e -> {
			if (chckbxShowTabGrid.isSelected()) {
				currentConfiguration.getTextEditorOpt().setTabLineVisible(true);
				parent.getCurrentTabEditor().loadedTabObj.textArea.setPaintTabLines(true);
			} else {
				currentConfiguration.getTextEditorOpt().setTabLineVisible(false);
				parent.getCurrentTabEditor().loadedTabObj.textArea.setPaintTabLines(false);
			}
		});

		// PREV IN HISTORY
		btnPrevHistory.addActionListener(e -> parent.getCurrentTabEditor().goToPreviousInHistory());

		// NEXT IN HISTORY
		btnNextHistory.addActionListener(e -> parent.getCurrentTabEditor().goToNextInHistory());

		// BACKGROUND TEXT COLOR
//		btnBackgroundCol.addActionListener(new ActionListener() {
//			@Override
//			public void actionPerformed(ActionEvent e) {
//				btnBackgroundCol.setEnabled(false);
//				Color esit = new ColorDialogUtils().askForColor(parent.getCurrentTabEditor().loadedTabObj.textArea, false);
//				if (esit != null) {
//					currentConfiguration.getTextEditorOpt().setBackCol(esit);
//					RsyntaxUtils.setBackground(parent.getCurrentTabEditor().loadedTabObj.textArea, esit);
//				}
//				btnBackgroundCol.setEnabled(true);
//			}
//		});

		btnTailMode.addActionListener((e)->{
			TabTextEditorObject obj = parent.getCurrentTabEditor().loadedTabObj;
			boolean tailModeWasActive = obj.getTailMode().get();
			obj.setTailMode(new AtomicBoolean(!tailModeWasActive), ()->{
				if(!tailModeWasActive && (obj.unsaved || obj.loadedFile == null)) {
					int choiceY = dialogHelper.yesNoOrCanc(
							I18n.t("app.file_has_unsaved_changes_do_you"),
							"There are some unsaved files in file Editor, do you want to save them?");

					if(choiceY == JOptionHelper.CANC)
						return false;

					if(choiceY == JOptionHelper.NO) {
						parent.getCurrentTabEditor().reloadCurrentTab(false);
						textEditorUtils.refreshMessageAndTabTooltip("[File Reloaded]");
						textEditorUtils.syncMiniTextAreaContent();
					}

					if(choiceY == JOptionHelper.OK) {
						saveCurrentTabText();
					}
				}

				return true;
			});

			parent.getCurrentTabEditor().updateSavedLabelNTab(null);
			syncTailToggle(); // the change can be refused (cancelled, file missing)
		});
		// the toggle shows the tail state of the tab in front
		SwingUtilities.invokeLater(() -> parent.getCurrentTabEditor().mainTabList.addChangeListener(e -> SwingUtilities.invokeLater(this::syncTailToggle)));

		// FOREGROUND TEXT COLOR
		btnImpExpCryptedWorkspace.addActionListener(e -> AppContext.live().app().windowCreator.newImportExportCryptWorkspace());

		// FONT CHOOSER PANEL
		btnFontChooser.addActionListener(e -> {

			TabTextEditorObject loadedTabObj = parent.getCurrentTabEditor().loadedTabObj;

			btnFontChooser.setEnabled(false);

			Font chosenFont = currentConfiguration.getTextEditorOpt().getFont();
			JFontChooserExtended fontChooser = new JFontChooserExtended();
			fontChooser.setSelectedFont(chosenFont);
			int choice = fontChooser.showDialog(AppContext.live().app().getMainFrame());

			if (choice == JFontChooserExtended.OK_OPTION) {
				chosenFont = fontChooser.getSelectedFont();
				currentConfiguration.getTextEditorOpt().setFont(chosenFont);
				logger.info("Selected Font : " + chosenFont.toString());
				RsyntaxUtils.setFont(loadedTabObj.textArea, loadedTabObj.textArea.getFont());
				loadedTabObj.textArea.setFont(chosenFont);
				parent.getCurrentTabEditor().applyFontToOtherTabs(chosenFont);
				parent.applyFontToOtherPanels(chosenFont);
				sliderFontSize.setValue(loadedTabObj.textArea.getFont().getSize());
				lblSIZE.setText(String.valueOf(loadedTabObj.textArea.getFont().getSize()) + " Px");
			}

			btnFontChooser.setEnabled(true);
		});

		// TEXT AREA FORMATTER
		btntTextFormat.addActionListener(e -> parent.formatCurrentText());

		// SLIDER FONT CHANGED
		sliderFontSize.addChangeListener(e -> {

			final TabTextEditorObject loadedTabObj = parent.getCurrentTabEditor().loadedTabObj;

			loadedTabObj.textArea.setHighlightCurrentLine(true);

			SwingUtilities.invokeLater(() -> {

				Font font = loadedTabObj.textArea.getFont();
				font = new Font(font.getName(), font.getStyle(), sliderFontSize.getValue());
				ZoomAnchor underMouse = textUnderMouse();
				lblSIZE.setText(String.valueOf(loadedTabObj.textArea.getFont().getSize()) + " Px");
				currentConfiguration.getTextEditorOpt().setFont(font);
				loadedTabObj.textArea.setFont(font);
				parent.getCurrentTabEditor().applyFontToOtherTabs(font);
				parent.applyFontToOtherPanels(font);

				RsyntaxUtils.fitLineNumbers(loadedTabObj.textArea);

				if (underMouse != null) {
					underMouse.restore();
				} else {
					RXTextUtilities.centerLineFullInScrollPane(loadedTabObj.textArea);
				}

				GuiUtils.launchThreadSafeSwing(() -> {
					loadedTabObj.textArea.revalidate();
					loadedTabObj.textArea.setHighlightCurrentLine(true);
					loadedTabObj.textArea.repaint(500);
				});
			});
		});

		// READ ALOUD, DICTATE
		btnSpeak.addActionListener(e -> parent.speechBar.toggleReading(parent.getCurrentTabEditor().loadedTabObj.textArea));
		btnDictate.addActionListener(e -> parent.speechBar.toggleDictation(parent.getCurrentTabEditor().loadedTabObj.textArea));

		// UNDO LAST OPERATION ON TEXT
		btnUndo.addActionListener(e -> {
			if (parent.getCurrentTabEditor().loadedTabObj.isEmbeddedViewer()) {
				parent.getCurrentTabEditor().loadedTabObj.viewer.undo();
			} else if (parent.getCurrentTabEditor().loadedTabObj.textArea.canUndo()) {
				parent.getCurrentTabEditor().loadedTabObj.textArea.undoLastAction();
				textEditorUtils.updateCurrentUnsavedFromFileRead();
			}
		});

		// REDO LAST OPERATION ON TEXT
		btnRedo.addActionListener(e -> {

			if (parent.getCurrentTabEditor().loadedTabObj.isEmbeddedViewer()) {
				parent.getCurrentTabEditor().loadedTabObj.viewer.redo();
			} else if (parent.getCurrentTabEditor().loadedTabObj.textArea.canRedo()) {
				parent.getCurrentTabEditor().loadedTabObj.textArea.redoLastAction();
				textEditorUtils.updateCurrentUnsavedFromFileRead();
			}

		});

		// CLEAR TEXT AREA
		btnClear.addActionListener(e -> {

			if (dialogHelper.yesOrNo(I18n.t("app.clear_text"))) {
				parent.getCurrentTabEditor().loadedTabObj.textArea.setText("");
			}
		});

		// FILE FORMAT SELECTOR
		comboFileFormat.addActionListener(e -> {
			applyFileFormatSyntaxFull();
			currentConfiguration.getTextEditorOpt().setPreferredSyntaxIfNotSync(getCurrentFileType().toString());
			currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "preferredSyntaxIfNotSync", currentConfiguration.getTextEditorOpt().preferredSyntaxIfNotSync);
			GuiUtils.giveFocusToComponent(comboFileFormat);
			checkFormatterEnabled();
		});
		checkFormatterEnabled();

		//  LOCK/UNLOCK auto recognizer of file type and syntax
		chckbxLockLanguage.addActionListener(e -> {
			textEditorUtils.findRightSyntaxFromComboNSelect(parent.getCurrentTabEditor().loadedTabObj.loadedFile, !chckbxLockLanguage.isSelected());
			currentConfiguration.getTextEditorOpt().setDefaultAutoSyntaxSync(!chckbxLockLanguage.isSelected());
			currentConfiguration.getTextEditorOpt().setPreferredSyntaxIfNotSync(getCurrentFileType().toString());
			currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "preferredSyntaxIfNotSync", currentConfiguration.getTextEditorOpt().preferredSyntaxIfNotSync);
		});

		// style graphics
		comboStylesScheme.addActionListener(e -> {
			textEditorUtils.applySelectedTheme(false);
			GuiUtils.giveFocusToComponent(comboStylesScheme);
		});

		// OPEN TEMPLATES PANEL
		btnTemplates.addActionListener(e -> {
			if (parent.getCurrentTabEditor() != null) {
				parent.getCurrentTabEditor().loadedTabObj.openTemplates(false);
			}
		});

		// MARGIN TEXT AREA SELECTOR
		slider_margin.addChangeListener(e -> textEditorUtils.updateMargin());

		btnRemoveWord.addActionListener((e)->{
			TabTextEditorObject loadedTabObj = parent.getCurrentTabEditor().loadedTabObj;
			SelectionDtoFull dto = new SelectionDtoFull(loadedTabObj.textArea, loadedTabObj.loadedFile);
			loadedTabObj.textArea.getUndoManager().beginInternalAtomicEdit();

			String toRemove = dialogHelper.askForString(I18n.t("app.specify_the_word_you_want_to"), "Remove all word occurrences", StringWorker.nullToEmpty(lastRemovedWord));
			if(StringWorker.isEmptyNoTrim(toRemove)) {
				return;
			}

			lastRemovedWord = toRemove;

			dto = StringWorker.removeCharacterFromTxtArea(toRemove, dto);

			GuiUtils.launchRunnable(()->{
				try {
					loadedTabObj.textArea.getUndoManager().endInternalAtomicEdit();
					textEditorUtils.updateCurrentUnsavedFromFileRead();
					loadedTabObj.storeSelectionDto(true);
				} catch (Throwable e2) {
					logger.warn(e2);
				}
			}, false, true, true);
		});

		// REMOVE WHITE SPACES OR CHARACTER (CTRL PRESSED)
		btnRemoveSpaces.addActionListener((e) -> {
			TabTextEditorObject loadedTabObj = parent.getCurrentTabEditor().loadedTabObj;
			SelectionDtoFull dto = new SelectionDtoFull(loadedTabObj.textArea, loadedTabObj.loadedFile);

			loadedTabObj.textArea.getUndoManager().beginInternalAtomicEdit();
			dto = StringWorker.removeCharacterFromTxtArea(" ", dto);

			GuiUtils.launchRunnable(()->{
				try {
					loadedTabObj.textArea.getUndoManager().endInternalAtomicEdit();
					textEditorUtils.updateCurrentUnsavedFromFileRead();
					loadedTabObj.storeSelectionDto(true);
				} catch (Throwable e2) {
					logger.warn(e2);
				}
			}, false, true, true);
		});

		// QUICK FILE SEARCH
		btnQuickFileSearch.addActionListener(e -> AppContext.live().navigator().openQuickSearchIntoWorkspace());

		// SAVE TEXT FILE
		btnSaveTextFile.addActionListener(e -> saveCurrentTabText());

		// SAVE TEXT FILE AS
		btnSaveTextFileAs.addActionListener(e -> saveCurrentFileAs(null));

		// REMOVE ALL LOADED TABS
		btnCloseAllTabs.addActionListener(e -> startCloseAllTabsProcedure());

		// RELOAD INTO TEXT AREA FROM DISK
		btnReloadFromDisk.addActionListener(e -> {
			SwingUtilities.invokeLater(() -> {
				parent.getCurrentTabEditor().reloadCurrentTabFromDisk();
				textEditorUtils.refreshMessageAndTabTooltip("[File Reloaded]");
				textEditorUtils.syncMiniTextAreaContent();
			});
		});

		// LOAD TEXT FILE
		btnLoadTextFile.addActionListener(e -> {

			if (!parent.getCurrentTabEditor().alreadyLoading) {

				File source = MainGuiGeneralAppStarter.fileDialogHelper.fileRead(parent, SupportedFileTextEditor.getMultipleFileFilter());

				parent.getCurrentTabEditor().loadFile(source);
			}
		});

		// ADD NEW TAB
		btnNewTab.addActionListener(e -> parent.getCurrentTabEditor().addTab(null));

		enableDependenciesFunctions();
	}

	/** Reads the text of the image or PDF of the tab in front (in the background) and shows it in a new text tab */
	private void extractTextOfCurrentFile() {
		final TabTextEditorObject tab = parent.getCurrentTabEditor().loadedTabObj;
		if (tab == null || !tab.isEmbeddedViewer() || tab.viewer.getFile() == null) {
			return;
		}
		final File source = tab.viewer.getFile();
		btnParseImageText.setEnabled(false);
		btnParsePdfText.setEnabled(false);
		parent.parentFrame.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.WAIT_CURSOR));
		new javax.swing.SwingWorker<String, Void>() {
			@Override
			protected String doInBackground() throws Exception {
				return new multimedia.conversion.ImageToTextExtractor().readTextFromImage(source);
			}

			@Override
			protected void done() {
				parent.parentFrame.setCursor(java.awt.Cursor.getDefaultCursor());
				try {
					String text = get();
					TabTextEditorObject result = parent.getCurrentTabEditor().addTab(null);
					result.textArea.setText(text);
					result.textArea.setCaretPosition(0);
				} catch (Exception e) {
					logger.error("Cannot extract the text of " + source, e);
					dialogHelper.error(I18n.t("toolbar.text_extraction_failed") + " " + source.getName());
				} finally {
					enableDependenciesFunctions();
				}
			}
		}.execute();
	}

	private void saveCurrentTabText() {
		final TabTextEditorObject loadedTabObj = parent.getCurrentTabEditor().loadedTabObj;

		// integrated viewer (image...): it saves by itself, the empty text area must never be written over the file
		if (loadedTabObj.isEmbeddedViewer()) {
			loadedTabObj.viewer.save();
			parent.getCurrentTabEditor().updateSavedLabelNTab(null);
			return;
		}

		boolean done = false;
		if (loadedTabObj.loadedFile == null || !loadedTabObj.loadedFile.exists()) {
			saveCurrentFileAs(null);
			return;
		} else {
			try {
				String outString = StringWorker.normalizeStringToEol(loadedTabObj.textArea.getText(), parent.getCurrentTabEditor().eolFor(loadedTabObj));

				done = parent.getCurrentTabEditor().writeTabToFile(loadedTabObj, outString, loadedTabObj.loadedFile);
			} catch (Exception e1) {
				dialogHelper.error(I18n.t("common.error_saving_the_selected_file"));
				logger.error("Exception happened!", e1);
			}

			if (done) {
				loadedTabObj.unsaved = false;
				parent.getCurrentTabEditor().updateSavedLabelNTab(null);
				textEditorUtils.refreshMessageAndTabTooltip("[File saved]");

				SwingUtilities.invokeLater(() -> {
					// Clean memorized changes triggered by save
					logger.debug("Cleaning changes from tabbedPane history");
					parent.getCurrentTabEditor().changeMonManager.removePendingFiredChanges(loadedTabObj.loadedFile);
					logger.debug("Cleaned changes from tabbedPane history");
				});

			} else {
				textEditorUtils.errorAdvice("[Error - not saved]");
				parent.footerPanel.lblCurrentFile.setText("(*)" + loadedTabObj.loadedFile.getName());
				parent.footerPanel.lblCurrentFile.setForeground(Color.RED);
			}
			try {
				parent.footerPanel.lblCurrentFile.setToolTipText(loadedTabObj.loadedFile.getCanonicalPath());
			} catch (IOException e1) {
				logger.error(e1);
			}
		}
	}

	/** The formatter works on every language: enabled on every text tab */
	private void checkFormatterEnabled() {
		btntTextFormat.setEnabled(true);
		btntTextFormat.setToolTipText(TextEditTooltips.tooltipFormatCode);
	}

	public void saveCurrentFileAs(EOL lineSeparator) {
		TabTextEditorObject loadedTabObj = parent.getCurrentTabEditor().loadedTabObj;

		if (loadedTabObj.isEmbeddedViewer()) {
			loadedTabObj.viewer.saveAs();
			parent.getCurrentTabEditor().updateSavedLabelNTab(null);
			return;
		}
		boolean skipRefresh = true;

		if (!parent.getCurrentTabEditor().alreadySaving) {
			// update signal value
			parent.getCurrentTabEditor().alreadySaving = true;
			String exportNamePreset = (loadedTabObj.loadedFile != null && !loadedTabObj.loadedFile.getName().equals(""))?
					loadedTabObj.loadedFile.getName() : "NewFile" + getCurrentFileType().extension;
			exportNamePreset = FileVarious.ensureValidExtension(exportNamePreset, getCurrentFileType().extension);

			try {
				File currentParent = FileVarious.getParent(loadedTabObj.loadedFile);
				File selectedFile = MainGuiGeneralAppStarter.fileDialogHelper.fileWrite(
						parent.parentFrame, exportNamePreset, currentParent, SupportedFileTextEditor.getMultipleFileFilter());

				if (selectedFile != null) {
					skipRefresh = false;
					if (!loadedTabObj.isEncrypted()) {
						selectedFile = textEditorUtils.adaptFileExt(selectedFile); // an encrypted file keeps the name chosen by the user
					}

					String outString = StringWorker.normalizeStringToEol(loadedTabObj.textArea.getText(), lineSeparator == null ? parent.getCurrentTabEditor().eolFor(loadedTabObj) : lineSeparator);

					if (parent.getCurrentTabEditor().isOpenInAnotherTab(loadedTabObj, selectedFile)) {
						skipRefresh = true;
						dialogHelper.warn(I18n.fmt("editor.save_as_already_open", selectedFile.getName()), I18n.t("editor.save_as"));
						return;
					}
					boolean overwriteDeclined = selectedFile.exists()
							&& !dialogHelper.yesOrNo(I18n.fmt("app.file_x_exists_overwrite_it", selectedFile.getName()), I18n.t("common.overwrite"));
					if (overwriteDeclined) {
						skipRefresh = true; // cancelled by user
					} else if (parent.getCurrentTabEditor().writeTabToFile(loadedTabObj, outString, selectedFile)) {
						// same writer of a normal save: encoding of the tab, encrypted again for an encrypted one
						String msgOk = "File " + selectedFile.getName() + " successfully saved!";
						dialogHelper.info(msgOk, "File Saved!");

						// the next saves go to the new file
						final File savedFile = selectedFile;
						parent.getCurrentTabEditor().followSavedFile(loadedTabObj, savedFile);
						SwingUtilities.invokeLater(() -> {
							parent.getCurrentTabEditor().changeMonManager.removePendingFiredChanges(savedFile);
							parent.getCurrentTabEditor().tabRefreshAfterUpdate(); // as after a rename: the tools of the new kind of file
						});

						parent.footerPanel.lblCurrentFile.setText(loadedTabObj.loadedFile.getName());
						parent.footerPanel.lblCurrentFile.setToolTipText(loadedTabObj.loadedFile.getCanonicalPath());
						textEditorUtils.refreshMessageAndTabTooltip("[File saved]");
						currentConfiguration.getFileOpt().setLastDstFolderPath(FileVarious.getParentPath(loadedTabObj.loadedFile));
					} else {
						skipRefresh = true;
						textEditorUtils.errorAdvice("[Error - not saved]");
					}
				}

			} catch (IOException e1) {
				skipRefresh = true;
				textEditorUtils.errorAdvice("[Error Saving selected file]");
				dialogHelper.error(I18n.t("common.error_saving_the_selected_file"));
				logger.error("Exception happened!", e1);
			} finally {

				// update signal value
				parent.getCurrentTabEditor().alreadySaving = false;
			}
		}
		if (!skipRefresh) {
			textEditorUtils.refreshTree(loadedTabObj.loadedFile, true);
		}
	}

	public void applyFileFormatSyntaxFull() {
		TabTextEditorObject loadedTabObj = parent.getCurrentTabEditor().loadedTabObj;

		// backup unsaved to avoid changing saved info with theme change
		textEditorUtils.applyFileFormatFromCombo(false);

		if (currentConfiguration.getTextEditorOpt().spellChecker) {
			loadedTabObj.updateSpellCheckerParser(currentConfiguration.getTextEditorOpt().prefDictspellChecker, true);
		}else {
			loadedTabObj.disableSpellChecker();
		}

		parent.getCurrentTabEditor().updateSavedLabelNTab(null);

		if (!currentConfiguration.getTextEditorOpt().clipboardSyncStyle) {
			currentConfiguration.getTextEditorOpt().setPreferredSyntaxIfNotSync(((SupportedFileTextEditor) comboFileFormat.getSelectedItem()).toString());
			currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "preferredSyntaxIfNotSync",
					currentConfiguration.getTextEditorOpt().preferredSyntaxIfNotSync);
		}
	}

	/**
	 * Read default value from currentConfiguration file and apply read theme using it: NB current configuration in memory will be updated with it
	 */
	public void applyDefaultStyle() {
		try {
			String prefThemeFromFile = currentConfiguration.readFromFile(INItializer.TEXT_EDITOR_OPT, "preferredTheme");
			if (!StringWorker.trimToEmpty(prefThemeFromFile).equals("")) {
				comboStylesScheme.setSelectedItem(ThemesWrapper.getFromListByPath(prefThemeFromFile, themeList));
			}
		} catch (Exception e) {
			logger.error("Cannot set default theme from configuration file", e);
		}
	}

	/**
	 * Read default value from currentConfiguration file and apply syntax using it: NB current configuration in memory will be updated with it
	 */
	public void applyDefaultFileFormatSyntax() {
		try {
			String prefSyntaxFromConfigFile = currentConfiguration.readFromFile(INItializer.TEXT_EDITOR_OPT, "preferredTheme");
			if (!StringWorker.trimToEmpty(prefSyntaxFromConfigFile).equals("")) {
				applyFileFormatSyntaxFull();
			}
		} catch (Exception e) {
			logger.error("Cannot set default style from configuration file", e);
		}
	}

	/** The plugins may have been found, or installed, after this toolbar was made */
	@Override
	public void addNotify() {
		super.addNotify();
		enableDependenciesFunctions();
	}

	public void enableDependenciesFunctions() {
		String koMsg = " not found on this installation: update your libraries plugin to use this function!";
		enableDependency(btnSpeak, SpeechBar.isAvailable(), I18n.t("speech.read_tip"), I18n.t("speech.plugin_needed"));
		enableDependency(btnDictate, SpeechBar.isAvailable(), I18n.t("speech.dictate_tip"), I18n.t("speech.plugin_needed"));
		enableDependency(btnParseImageText, MainGuiGeneralAppStarter.tesseractAvailable, TextEditTooltips.tooltipParseImage, "Tesseract" + koMsg);
		enableDependency(btnParsePdfText, MainGuiGeneralAppStarter.tesseractAvailable, TextEditTooltips.tooltipParsePdfTxt, "Tesseract" + koMsg);
		// and they depend on what the tab in front shows
		btnSpeak.setEnabled(btnSpeak.isEnabled() && tabTools.text);
		btnDictate.setEnabled(btnDictate.isEnabled() && tabTools.text);
		btnParseImageText.setEnabled(btnParseImageText.isEnabled() && tabTools.imageToText);
		btnParsePdfText.setEnabled(btnParsePdfText.isEnabled() && tabTools.pdfToText);
	}

	/**
	 * Enables or disables the functions that work on the text of the current tab: a tab hosting a viewer that has no use for them
	 * (image, HTML, LogSearch...) shows them disabled, a text tab (or a viewer that supports them) gets them back.
	 */
	public void applyTabKind(TabTools tools) {
		tabTools = tools;
		javax.swing.JComponent[] textFunctions = {
				btnFindText, btnReplaceEscapesSeq, btnSpeak, btnDictate, btnFontChooser, btnTemplates, btnClear, btnRemoveSpaces, btnRemoveWord,
				btnBase64Conversion, btnBase64Encode, btnBase64Decode, btnOpenInScreepT, btnTailMode, toggleBtnMap, toggleBtnStructure, toggleButtonSpellCheck,
				tabSizeSpinner, comboFileFormat, comboStylesScheme, sliderFontSize, slider_margin, chckbxShowTabGrid, chckbxLockLanguage
		};
		for (javax.swing.JComponent component : textFunctions) {
			if (component != null) {
				component.setEnabled(tools.text);
			}
		}
		if (btnUndo != null) {
			btnUndo.setEnabled(tools.history);
			btnRedo.setEnabled(tools.history);
		}
		if (btnGoToLine != null) {
			btnGoToLine.setEnabled(tools.lineNumbers);
			btnGoToLine.setVisible(tools.lineNumbers);
		}
		enableDependenciesFunctions(); // speech and OCR depend on their libraries too
		if (tools.text) {
			checkFormatterEnabled();       // the formatter depends on the file type
		} else if (btntTextFormat != null) {
			btntTextFormat.setEnabled(false);
		}
	}

	/** Full screen button: enabled only when the tab in front holds a viewer that supports it */
	public void applyFullscreenAvailable(boolean available) {
		if (btnFullscreen != null) {
			btnFullscreen.setEnabled(available);
		}
	}

	/** Compare button: shown when the Code Comparator plugin is installed, enabled on text tabs that are not encrypted */
	public void applyCompareAvailable(TabTextEditorObject tab) {
		if (btnCompareWithSaved != null) {
			btnCompareWithSaved.setVisible(DiskCompare.isAvailable());
			btnCompareWithSaved.setEnabled(tab != null && !tab.isEmbeddedViewer() && !tab.isEncrypted());
		}
	}

	/** Opens JMeld with the saved file and the text of the current tab */
	private void compareWithSaved() {
		TabTextEditorObject tab = parent.getCurrentTabEditor().loadedTabObj;
		if (!DiskCompare.compare(tab)) {
			textEditorUtils.refreshMessageAndTabTooltip(I18n.t("editor.compare_with_saved_unavailable"));
		}
	}

	/** Full screen on/off for the viewer of the current tab (F11 and the toolbar button) */
	public void toggleViewerFullscreen() {
		TabTextEditorObject tab = parent.getCurrentTabEditor().loadedTabObj;
		if (tab != null) {
			tab.toggleFullscreen();
		}
	}

	private static void enableDependency(JButton target, boolean enable, String tooltipY, String tooltipN) {
			target.setEnabled(enable);
			target.setToolTipText(enable ? tooltipY : tooltipN);
	}

	/**
	 * Close all tabs asking to user dinamically, if cancel is pressed false will be returned
	 * @return
	 */
	public boolean startCloseAllTabsProcedure() {
		int askIfUnsaved = dialogHelper.yesNoOrCanc(I18n.t("app.do_you_want_to_be_asked"), "Close All Tabs");

		if(askIfUnsaved == JOptionHelperExtended.CANC)
			return false;

		if(askIfUnsaved == JOptionHelperExtended.OK) {
			parent.getCurrentTabEditor().removeAllTabs(true);

		}else if(askIfUnsaved == JOptionHelperExtended.NO){
			if (dialogHelper.yesOrNo(I18n.t("app.are_you_sure_to_remove_all"))) {
				parent.getCurrentTabEditor().removeAllTabs(false);
			}
		}

		return true;
	}

	public Vector<ThemesWrapper> initComboStyleScheme() {
		Vector<ThemesWrapper> wrappers = new Vector<ThemesWrapper>();
		try {
			wrappers = ThemesWrapper.getDefaultAndCustomWrappers();
			logger.info("\n\n !! Custom themes initialized from folder: " + GeneralConfig.THEMES_FOLDER_CUSTOM + "\n");
		} catch (IOException e1) {
			wrappers = ThemesWrapper.getDefaultWrappers();
			logger.error("Error retrieving themes, using defaults from "+GeneralConfig.THEMES_FOLDER_DEFAULT
					+"... custom folder with errors was: " + GeneralConfig.THEMES_FOLDER_CUSTOM);
		}
		comboStylesScheme.setModel(new DefaultComboBoxModel<ThemesWrapper>(wrappers));

		comboStylesScheme.setSelectedItem(Themes.getThemesWrapperFromName(currentConfiguration.getTextEditorOpt().selectedTheme, wrappers));
		comboStylesScheme.revalidate();
		comboStylesScheme.repaint();

		themeList = wrappers;

		return wrappers;
	}

	public void setComboFileFormatByIndex(SupportedFileTextEditor fileType) {
		for(int i = 0; i < comboFileFormat.getItemCount(); i++) {
			if(comboFileFormat.getItemAt(i).equals(fileType)) {
				comboFileFormat.setSelectedIndex(i);
			}
		}
	}

	public void initGuiFromConfig(boolean refreshTheme) {
		final TextEditorOption txtOptions = currentConfiguration.getTextEditorOpt();

		SwingUtilities.invokeLater(() -> {

			slider_margin.setValue(txtOptions.getMargin());
			sliderFontSize.setValue(txtOptions.getFont().getSize());
			// AUTO LANGUAGE SYNC
			chckbxLockLanguage.setSelected(!txtOptions.defaultAutoSyntaxSync);

			if (refreshTheme) {
				comboStylesScheme.setSelectedItem(ThemesWrapper.getFromListByPath(txtOptions.selectedTheme, themeList));
			}

			if(chckbxLockLanguage.isSelected()) {
				comboFileFormat.setSelectedItem(SupportedFileTextEditor.valueOf(currentConfiguration.getTextEditorOpt().preferredSyntaxIfNotSync));
			}

			textEditorUtils.updateMargin(); // SetValue does not trigger action itself

			parent.revalidate();
			parent.repaint();

			textEditorUtils.setFooterVisible(currentConfiguration.getTextEditorOpt().footerVisible);
			textEditorUtils.setHeaderVisibleLevel1(currentConfiguration.getTextEditorOpt().headerVisible);
			textEditorUtils.setHeaderVisibleLevel2(currentConfiguration.getTextEditorOpt().subHeaderVisible);

		});
	}

	public SupportedFileTextEditor getCurrentFileType() {
		return (SupportedFileTextEditor)comboFileFormat.getSelectedItem();
	}

	/** Pop-up with the available spellchecker languages, shown right after enabling the spellchecker. */
	private void showSpellCheckerLanguageMenu() {
		FileNamed[] dicts = RsyntaxUtils.getSpellCheckerDIctionaries();
		if (dicts == null || dicts.length < 2) {
			return;
		}

		String current = new File(currentConfiguration.getTextEditorOpt().prefDictspellChecker).getAbsolutePath();
		JPopupMenu menu = new JPopupMenu();
		ButtonGroup group = new ButtonGroup();

		for (FileNamed dict : dicts) {
			JRadioButtonMenuItem item = new JRadioButtonMenuItem(RsyntaxUtils.getDictionaryLanguage(dict.mFile));
			item.setSelected(dict.mFile.getAbsolutePath().equals(current));
			item.addActionListener(ev -> {
				String path = GeneralConfig.SPELLCHECKER_DICT_FOLDER + dict.mFile.getName();
				currentConfiguration.getTextEditorOpt().prefDictspellChecker = path;
				currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "prefDictspellChecker", path);
				parent.getCurrentTabEditor().loadedTabObj.updateSpellCheckerParser(path, true);
			});
			group.add(item);
			menu.add(item);
		}

		menu.show(toggleButtonSpellCheck, 0, toggleButtonSpellCheck.getHeight());
	}
}
