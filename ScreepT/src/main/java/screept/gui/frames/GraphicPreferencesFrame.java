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
package screept.gui.frames;

import gui.commons.help.GuideAnchors;
import maingUI.AppContext;
import various.common.light.i18n.I18n;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowEvent;
import java.io.File;
import java.util.Map;
import java.util.ArrayList;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import gui.texteditor.commons.TextEditTooltips;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.ListCellRenderer;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UIManager.LookAndFeelInfo;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;

import org.apache.log4j.Logger;

import com.jgoodies.looks.plastic.PlasticTheme;

import gui.commons.frameutils.frame.arch.ParentFrame;
import gui.commons.frameutils.utils.GuiUtilsExtended;
import gui.commons.handlers.AlwaysOnTopManager;
import gui.commons.guistyle.GUIStyleSettingsExtended;
import gui.commons.guistyle.LookAndFeelInfoCustom;
import gui.commons.guistyle.scale.UiScaleCustomDialog;
import gui.commons.guistyle.scale.UiScaleManager;
import gui.commons.panel.options.OptionSection;
import gui.commons.panel.options.OptionsHeader;
import gui.commons.panel.options.OptionHelp;
import gui.commons.panel.options.OptionsPanel;
import gui.texteditor.commons.om.TabTextEditorObject;
import initializer.configs.impl.om.SpeechOption;
import screept.gui.speech.SpeechSettings;
import screept.gui.utils.filedialog.INIfileChoosER;
import gui.texteditor.commons.utils.RsyntaxUtils;
import gui.texteditor.commons.utils.panels.ClipboardPanel;
import gui.texteditor.commons.utils.panels.arch.TogglePanelTextArea;
import initializer.configs.impl.INItializer;
import initializer.configs.impl.om.GuiOption;
import initializer.configs.impl.om.TextEditorOption;
import initializer.configs.impl.om.UiSizePreset;
import maingUI.MainGUI;
import net.miginfocom.swing.MigLayout;
import resources.GeneralConfig;
import resources.IconsPathConfigurator;
import screept.gui.panels.TextEditor;
import various.common.light.files.om.FileNamed;
import various.common.light.gui.Fonts;
import various.common.light.gui.GuiUtils;

public class GraphicPreferencesFrame extends ParentFrame {
	private static final long serialVersionUID = 6658781789560743187L;

	public static GraphicPreferencesFrame singletonInstance = null;

	// initialize Logger
	// GraphicPreferencesFrame logger
	static Logger logger = Logger.getLogger(GraphicPreferencesFrame.class);

	public static Font CHECKBOX_FONT = new Font("SansSerif", Font.PLAIN, 15);

	private static final int MAX_SCREEN_PERCENT = 90;

	// default values
	private String BACKUP_PREFERRED_STYLE;
	private String BACKUP_PREFERRED_THEME_NAME;
	private int BACKUP_MENU_FONT_SIZE;
	private int BACKUP_LOG_PANEL_FONT_SIZE;
	private boolean BACKUP_DARK_THEME;
	private int BACKUP_NIMBUS_SIZE;
	private final GuiOption BACKUP_UI_SIZE = new GuiOption();

	// DETAIL
	private boolean BACKUP_TXTAREA_ANTIALIASED;
	private boolean BACKUP_TXTAREA_AUTO_INDENT;
	private boolean BACKUP_TXTAREA_ANIMATE_BRACKETS;
	private boolean BACKUP_TXTAREA_HIGHLIGHT_BRACKET_PAIRS;
	private boolean BACKUP_TXTAREA_BRACKET_MATCHING;
	private boolean BACKUP_TXTAREA_SHOW_WHITESPACES;
	private boolean BACKUP_TXTAREA_CLEAR_WHITESP_LINES;
	private boolean BACKUP_TXTAREA_CLOSE_CURLY_BRACE;
	private boolean BACKUP_TXTAREA_CLOSE_MARKUP_TAG;
	private boolean BACKUP_TXTAREA_CODE_FOLDING;
	private boolean BACKUP_TXTAREA_CURR_LINE_HIGHLIGHT;
	private boolean BACKUP_TXTAREA_FRACT_FONT_METRICS;
	private boolean BACKUP_TXTAREA_HIGLIGHT_2ND_LANG;
	private boolean BACKUP_TXTAREA_HYPERLINKS;
	private boolean BACKUP_TXTAREA_MARK_OCCURRENCES;
	private boolean BACKUP_TXTAREA_PAINT_MARK_OCCURRENCES;
	private boolean BACKUP_TXTAREA_ROUND_SEL_EDGES;
	private boolean BACKUP_TXTAREA_FOCUSABLE_TIPS;
	private boolean BACKUP_TXTAREA_TABSPACES_EMULATED;
	private boolean BACKUP_TXTAREA_SHOW_BRACKETS_POPUP;
	private boolean BACKUP_TXTAREA_SHOW_EOL_DELIM;
	private boolean BACKUP_TXTAREA_AUTOCHECK_CHANGES;
	private boolean BACKUP_SYNC_CLIPBOARD_STYLE;
	private boolean BACKUP_AUTOSAVE_TEMP_FILES;
	private String BACKUP_TXTAREA_SPECCLCHECKER_DICT;
	private int BACKUP_INTERLINE;
	private int BACKUP_MAX_FILE_SIZE_MB;

	private INItializer currentConfiguration;

	private TextEditor currentEditor;

	// GUI elements
	private final JFrame thisFrame;
	private OptionsPanel optionsPanel;
	private SpeechSettings speechSettings;
	private OptionSection speechSection;
	private final SpeechOption BACKUP_SPEECH = new SpeechOption();

	private JSlider sliderMenuSize;
	private JSlider sliderLogSize;
	private ArrayList<PlasticTheme> themes;
	private JComboBox<PlasticTheme> comboTheme;
	private JComboBox<LookAndFeelInfoCustom> comboStyleLaF;
	/** The controls are being filled from the configuration: nothing was chosen by the user */
	private boolean showingSaved;
	private JComboBox<FileNamed> comboSpellcheckerDictionary;

	private JButton btnDiscard;
	private JButton btnUseSettings;
	private JButton btnSaveConf;
	private JButton btnResetValues;
	private JSpinner spinnerMenuSize;
	private JSpinner spinnerLogSize;
	private JSpinner spinnerNimbusSize;
	private JComboBox<UiSizePreset> comboUiSize;
	private JButton btnUiSizeCustomize;
	private boolean updatingUiSizeCombo;

	private JCheckBox chckbxDarklight;

	private JCheckBox chckBoxAntiAliasingON;
	private JCheckBox chckbxAutoindentation;
	private JCheckBox chckbxAnimateBrackets;
	private JCheckBox chckbxBracketsMatching;
	private JCheckBox chckbxHightlightBracketPairs;
	private JCheckBox chckbxShowWhitespaces;
	private JCheckBox chckbxClearWhitespaceLines;
	private JCheckBox chckbxCloseCurlybraces;
	private JCheckBox chckbxCloseMarkuptags;
	private JCheckBox chckbxFocusableTips;
	private JCheckBox chckbxCodeFolding;
	private JCheckBox chckbxFadeHighlight;
	private JCheckBox chckbxAllowFractionalFonts;
	private JCheckBox chckbxHighlightndLanguages;
	private JCheckBox chckbxHyperlinksEnabled;
	private JCheckBox chckbxMarkOccurrencesPaintBorder;
	private JCheckBox checkBoxMarkOccurrences;
	private JCheckBox chckbxRoundSelectionEdges;
	private JCheckBox chckbxEmulatedTabsWith;
	private JCheckBox chckbxMarkEOL;
	private JCheckBox chckbxShowBracket;
	private JCheckBox chckbxAutoCheckFiles;
	private JCheckBox chckbxSyncClipboardStyle;

	private JComboBox<String> comboEditorFontFamily;
	private JSpinner spinnerEditorFontSize;
	private boolean updatingEditorFont;
	private Font BACKUP_EDITOR_FONT;

	private JSpinner spinnerInterline;
	private JSpinner spinnerMaxFileSize;
	private JSpinner spinnerEditorMargin;
	private JSlider sliderEditorMargin;
	private JSlider sliderInterline;
	private JPanel panelSpacing;
	private JCheckBox chckbxInlineTabs;
	private JCheckBox chckbxLazyTabs;
	/** Encoding of the text files (fixed one, or the fallback of the automatic detection) and the switch of the detection */
	private javax.swing.JComboBox<String> comboEncoding;
	private JCheckBox chckbxAutoEncoding;
	private JCheckBox chckbxCheckData;
	private String BACKUP_ENCODING;
	private boolean BACKUP_AUTO_ENCODING;
	private boolean BACKUP_CHECK_DATA;
	private JCheckBox chckbxAdaptTextWidth;
	private boolean BACKUP_ADAPT_TEXT_WIDTH;
	private int BACKUP_EDITOR_MARGIN;
	private boolean BACKUP_INLINE_TABS;
	private boolean BACKUP_LAZY_TABS;
	private boolean updatingMargin;
	private JCheckBox checkBoxAutosaveTempFiles;
	private JPanel footerPanel;

	public GraphicPreferencesFrame(INItializer currentConf) {

		isActive.set(true);

		thisFrame = this;

		singletonInstance = this;

		currentEditor = AppContext.live().textEditor();

		logger.info(this.getClass().getName() + " Starting...");

		currentConfiguration = currentConf;

		AlwaysOnTopManager.keepAboveApplication(this);
		this.setResizable(true);
		this.setMinimumSize(new Dimension(860, 460));

		GuiUtilsExtended.setFrameIcon(IconsPathConfigurator.ICON_GUI_OPT, this);
		setLocationRelativeTo(AppContext.live().frame());

		updateBackup(currentConfiguration);

		logger.debug("Backup Initialized.");

		setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		speechSettings = new SpeechSettings(currentConfiguration, dialogHelper, () -> AppContext.live().app().menu.getMntmLookForPlugins().doClick());
		createControls();
		createFooter();
		buildLayout();
		// long languages: the buttons are never cut
		this.setMinimumSize(new Dimension(Math.max(860, footerPanel.getPreferredSize().width + 40), 460));

		addHandlers();

		initGuiFromConfig();

		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				GuiUtils.launchRunnable(()->{
					GuiUtils.giveFocusToComponent(thisFrame);
				}, true, true, true);
			}
		});
	}

	/*
	 * VIEW CONSTRUCTION: option controls (models and listeners are bound in addHandlers/updateGUI),
	 * footer buttons, then the presentation (sections, search). The data model is never touched here.
	 */

	private void createControls() {

		comboStyleLaF = new JComboBox<LookAndFeelInfoCustom>(GUIStyleSettingsExtended.getLookAndFeelList());
		comboStyleLaF.setMaximumRowCount(10);

		themes = GUIStyleSettingsExtended.getPlasticThemes();
		comboTheme = new JComboBox<PlasticTheme>(themes.toArray(new PlasticTheme[themes.size()]));
		comboTheme.setRenderer(new ThemeCellRenderer());
		comboTheme.setMaximumRowCount(10);

		comboUiSize = new JComboBox<UiSizePreset>(UiSizePreset.values());
		comboUiSize.setToolTipText(I18n.t("app.fonts_and_graphic_elements_size_custom"));
		btnUiSizeCustomize = new JButton(I18n.t("app.customize"));
		btnUiSizeCustomize.setToolTipText(I18n.t("gp.show_or_set_font_family_and"));

		spinnerMenuSize = new JSpinner(new SpinnerNumberModel(12, 5, 24, 1));
		sliderMenuSize = new JSlider(5, 24);
		spinnerLogSize = new JSpinner(new SpinnerNumberModel(12, 5, 30, 1));
		sliderLogSize = new JSlider(5, 30);

		spinnerNimbusSize = new JSpinner(new SpinnerNumberModel(0, 0, 2, 1));
		spinnerNimbusSize.setValue(currentConfiguration.getGuiOpt().nimbusSize);
		chckbxDarklight = newCheckBox(I18n.t("app.nimbus_dark_theme"));

		comboEditorFontFamily = new JComboBox<String>(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
		comboEditorFontFamily.setMaximumRowCount(20);
		comboEditorFontFamily.setToolTipText(I18n.t("app.text_editor_font_a_monospaced_one"));
		spinnerEditorFontSize = new JSpinner(new SpinnerNumberModel(16, 4, 100, 1));

		spinnerInterline = new JSpinner(new SpinnerNumberModel(0, 0, 20, 1));
		spinnerMaxFileSize = new JSpinner(new SpinnerNumberModel(100, 1, 100000, 10));
		spinnerMaxFileSize.setToolTipText(I18n.t("gp.files_bigger_than_this_mb_are"));
		spinnerEditorMargin = new JSpinner(new SpinnerNumberModel(0, 0, 100, 1));
		spinnerEditorMargin.setToolTipText(I18n.t("app.space_between_the_border_of_the"));
		sliderEditorMargin = new JSlider(0, 100, 0);
		sliderInterline = new JSlider(0, 20, 0);
		panelSpacing = createSpacingPanel();
		chckbxInlineTabs = newCheckBox(I18n.t("app.inline_tabs_one_scrolling_line"));
		chckbxAdaptTextWidth = newCheckBox(I18n.t("app.adapt_text_width_word_wrap"));
		chckbxLazyTabs = newCheckBox(I18n.t("app.lazy_tab_loading"));
		comboEncoding = new javax.swing.JComboBox<String>(various.common.light.utility.string.ListCharsets.getCharsets());
		comboEncoding.setMaximumRowCount(20);
		comboEncoding.setToolTipText(I18n.t("app.choose_general_application_charset_to_use"));
		chckbxAutoEncoding = newCheckBox(I18n.t("app.detect_encoding_automatically"));
		chckbxAutoEncoding.setToolTipText(I18n.t("app.detect_encoding_tip"));
		chckbxAdaptTextWidth.setToolTipText(TextEditTooltips.tooltipCutWordsTo);
		chckbxInlineTabs.setToolTipText("[Ctrl + Shift + I] If selected the tabs of the file editor are on one line, else they are organized in rows and always visible");
		comboSpellcheckerDictionary = new JComboBox<FileNamed>(RsyntaxUtils.getSpellCheckerDIctionaries());

		chckbxCheckData = newCheckBox(I18n.t("datacheck.option"));
		chckbxAutoindentation = newCheckBox(I18n.t("app.auto_indentation"));
		chckbxCloseCurlybraces = newCheckBox(I18n.t("app.close_curly_braces"));
		chckbxCloseMarkuptags = newCheckBox(I18n.t("app.close_markup_tags"));
		chckbxEmulatedTabsWith = newCheckBox(I18n.t("app.emulated_tabs_with_spaces"));
		chckbxClearWhitespaceLines = newCheckBox(I18n.t("app.clear_whitespace_lines"));
		checkBoxAutosaveTempFiles = newCheckBox(I18n.t("app.autosave_temp_files"));
		chckbxAutoCheckFiles = newCheckBox(I18n.t("app.auto_check_for_file_changes"));
		chckbxSyncClipboardStyle = newCheckBox(I18n.t("app.sync_clipboard_style"));

		chckBoxAntiAliasingON = newCheckBox(I18n.t("app.antialiasing_enabled"));
		chckbxAllowFractionalFonts = newCheckBox(I18n.t("app.allow_fractional_fonts"));
		chckbxCodeFolding = newCheckBox(I18n.t("app.code_folding"));
		chckbxFadeHighlight = newCheckBox(I18n.t("app.fade_highlight"));
		chckbxHighlightndLanguages = newCheckBox(I18n.t("app.highlight_2nd_languages"));
		chckbxShowWhitespaces = newCheckBox(I18n.t("app.show_whitespaces_and_empty_lines"));
		chckbxMarkEOL = newCheckBox(I18n.t("app.mark_end_of_line"));
		chckbxRoundSelectionEdges = newCheckBox(I18n.t("app.round_selection_edges"));
		chckbxHyperlinksEnabled = newCheckBox(I18n.t("app.hyperlinks_enabled"));
		chckbxFocusableTips = newCheckBox(I18n.t("app.focusable_tips"));

		chckbxBracketsMatching = newCheckBox(I18n.t("app.brackets_matching"));
		chckbxAnimateBrackets = newCheckBox(I18n.t("app.animate_brackets"));
		chckbxHightlightBracketPairs = newCheckBox(I18n.t("app.paint_matched_bracket_pairs"));
		chckbxShowBracket = newCheckBox(I18n.t("app.show_bracket_popup"));
		checkBoxMarkOccurrences = newCheckBox(I18n.t("app.mark_occurrences"));
		chckbxMarkOccurrencesPaintBorder = newCheckBox(I18n.t("app.paint_occurrences_border"));

		for (JComponent control : new JComponent[] { comboStyleLaF, comboTheme, comboUiSize, btnUiSizeCustomize,
				comboEditorFontFamily, comboSpellcheckerDictionary, sliderMenuSize, sliderLogSize }) {
			control.setCursor(GuiUtilsExtended.CURSOR_HAND);
		}
	}

	private JCheckBox newCheckBox(String text) {
		JCheckBox checkBox = new JCheckBox(text);
		checkBox.setOpaque(false);
		checkBox.setCursor(GuiUtilsExtended.CURSOR_HAND);
		return checkBox;
	}

	private void createFooter() {
		btnResetValues = newFooterButton(I18n.t("app.reset_initial_values"), new Color(240, 230, 140));
		btnSaveConf = newFooterButton(I18n.t("app.save_values"), new Color(169, 169, 169));
		btnUseSettings = newFooterButton(I18n.t("gui.apply"), new Color(169, 169, 169));
		btnDiscard = newFooterButton(I18n.t("common.discard"), new Color(205, 92, 92));

		footerPanel = new JPanel(new MigLayout("insets 10 18 12 18", "[][grow][][][]"));
		footerPanel.add(btnResetValues, "cell 0 0");
		footerPanel.add(btnSaveConf, "cell 2 0, wmin pref"); // with big fonts the first button gives the room
		footerPanel.add(btnUseSettings, "cell 3 0, wmin pref");
		footerPanel.add(btnDiscard, "cell 4 0, wmin pref");

		OptionHelp.attach(I18n.t("app.reset_initial_values"), I18n.t("app.brings_every_option_of_this_window"), btnResetValues);
		OptionHelp.attach(I18n.t("app.save_values"), I18n.t("app.closes_the_window_keeps_the_current"), btnSaveConf);
		OptionHelp.attach(I18n.t("gui.apply"), I18n.t("app.closes_the_window_and_uses_the"), btnUseSettings);
		OptionHelp.attach(I18n.t("common.discard"), I18n.t("app.closes_the_window_and_drops_every"), btnDiscard);
	}

	private JButton newFooterButton(String text, Color background) {
		JButton button = new JButton(text);
		button.setMinimumSize(new Dimension(30, 35));
		button.setCursor(GuiUtilsExtended.CURSOR_HAND);
		button.setFont(UiScaleManager.derived(button.getFont()).deriveFont(Font.BOLD, button.getFont().getSize2D() + 2f));
		button.setForeground(Color.BLACK);
		button.setBackground(background);
		return button;
	}

	/** Presentation only: searchable sections around the option controls */
	private void buildLayout() {

		optionsPanel = new OptionsPanel();
		Map<String, String> help = OptionDescriptions.graphic();
		SpeechSettings.describe(help);
		optionsPanel.setHelpTexts(help);
		optionsPanel.addSection(I18n.t("app.appearance"), I18n.t("app.look_and_feel_theme_and_interface"))
				.addRow(I18n.t("app.gui_style"), comboStyleLaF)
				.addRow(I18n.t("common.theme"), comboTheme)
				.addRow(I18n.t("app.interface_size"), comboUiSize, btnUiSizeCustomize)
				.addRow(I18n.t("app.menu_font_size"), spinnerMenuSize, sliderMenuSize)
				.addRow(I18n.t("app.log_font_size"), spinnerLogSize, sliderLogSize)
				.addRow(I18n.t("app.nimbus_size_variant"), spinnerNimbusSize)
				.addCheckBoxes(chckbxDarklight);
		OptionSection textEditor = optionsPanel.addSection(I18n.t("common.text_editor"), I18n.t("app.font_line_spacing_and_spellchecker"))
				.addRow(I18n.t("common.font"), comboEditorFontFamily, spinnerEditorFontSize)
				.addRow(I18n.t("app.margin_and_interline"), panelSpacing)
				.addRow(I18n.t("app.max_file_size_mb"), spinnerMaxFileSize)
				.addRow(I18n.t("app.spellchecker_dictionary"), comboSpellcheckerDictionary)
				.addRow(I18n.t("app.viewers"), createViewerAssociationsButton())
				.addRow(I18n.t("app.encoding"), comboEncoding, chckbxAutoEncoding);
		textEditor.addSubsection(I18n.t("common.editing"), I18n.t("app.typing_helpers_tabs_and_files"))
				.addCheckBoxes(chckbxAutoindentation, chckbxCloseCurlybraces, chckbxCloseMarkuptags, chckbxEmulatedTabsWith,
						chckbxClearWhitespaceLines, checkBoxAutosaveTempFiles, chckbxAutoCheckFiles, chckbxSyncClipboardStyle, chckbxLazyTabs);
		textEditor.addSubsection(I18n.t("app.display"), I18n.t("app.how_text_is_rendered_and_highlighted"))
				.addCheckBoxes(chckBoxAntiAliasingON, chckbxAllowFractionalFonts, chckbxCodeFolding, chckbxFadeHighlight,
						chckbxCheckData, chckbxHighlightndLanguages, chckbxShowWhitespaces, chckbxMarkEOL, chckbxRoundSelectionEdges,
						chckbxHyperlinksEnabled, chckbxFocusableTips, chckbxInlineTabs, chckbxAdaptTextWidth);
		textEditor.addSubsection(I18n.t("app.brackets_and_occurrences"), null)
				.addCheckBoxes(chckbxBracketsMatching, chckbxAnimateBrackets, chckbxHightlightBracketPairs, chckbxShowBracket,
						checkBoxMarkOccurrences, chckbxMarkOccurrencesPaintBorder);
		speechSection = speechSettings.addTo(optionsPanel);

		getContentPane().setLayout(new MigLayout("fill, insets 0, gap 0", "[grow,fill]", "[][grow,fill][]"));
		getContentPane().add(createHeader(), "growx, wrap");
		getContentPane().add(optionsPanel.withTree(), "grow, wrap");
		getContentPane().add(footerPanel, "growx, hmin pref");
	}

	/** Opens the dialog that chooses the viewer (text editor, image studio, LogSearch, HTML...) of each extension */
	private javax.swing.JButton createViewerAssociationsButton() {
		javax.swing.JButton button = new javax.swing.JButton(I18n.t("app.viewer_associations"));
		button.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
		button.addActionListener(e -> new gui.commons.tabs.ViewerAssociationsDialog(this, serialized -> {
			currentConfiguration.getTextEditorOpt().viewerAssociations = serialized;
			currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "viewerAssociations", serialized);
		}).setVisible(true));
		return button;
	}

	private JPanel createHeader() {
		return new OptionsHeader(I18n.t("app.graphic_preferences"), optionsPanel, this).withHelp(GuideAnchors.PREFS_GRAPHICS);
	}

	/** Builds the editor font from the controls and applies it live (backup/restore handle discard) */
	private void applyEditorFont() {
		Font current = currentConfiguration.getTextEditorOpt().getFont();
		Font font = new Font((String) comboEditorFontFamily.getSelectedItem(), current.getStyle(), (Integer) spinnerEditorFontSize.getValue());
		currentConfiguration.getTextEditorOpt().setFont(font);
		refreshEditorFont(font);
	}

	/** Margin and interline side by side, each with a slider and a spinner that follow each other */
	private JPanel createSpacingPanel() {
		JPanel panel = new JPanel(new MigLayout("insets 0, gap 8", "[][60:130:150][74:pref]16[][60:130:150][74:pref]"));
		panel.setOpaque(false);
		sliderEditorMargin.setOpaque(false);
		sliderInterline.setOpaque(false);
		sliderEditorMargin.setToolTipText(I18n.t("app.space_between_the_border_of_the"));
		sliderInterline.setToolTipText(I18n.t("app.extra_space_between_the_lines_of"));

		panel.add(new JLabel(I18n.t("app.margin")));
		panel.add(sliderEditorMargin);
		panel.add(spinnerEditorMargin);
		panel.add(new JLabel(I18n.t("app.interline")));
		panel.add(sliderInterline);
		panel.add(spinnerInterline);

		// slider and spinner of each pair follow each other (equal values raise no event, so there is no loop)
		sliderEditorMargin.addChangeListener(e -> spinnerEditorMargin.setValue(sliderEditorMargin.getValue()));
		spinnerEditorMargin.addChangeListener(e -> sliderEditorMargin.setValue((int) spinnerEditorMargin.getValue()));
		sliderInterline.addChangeListener(e -> spinnerInterline.setValue(sliderInterline.getValue()));
		spinnerInterline.addChangeListener(e -> sliderInterline.setValue((int) spinnerInterline.getValue()));
		return panel;
	}

	/** Margin of the editor text areas: stored in the configuration and shown live in the open editor */
	private void applyEditorMargin(int margin) {
		currentConfiguration.getTextEditorOpt().setMargin(margin);
		if (currentEditor != null) {
			try {
				currentEditor.subHeaderPanel.slider_margin.setValue(margin);
			} catch (Exception e) {
				logger.warn("Cannot refresh text editor margin", e);
			}
		}
	}

	/** Tabs of the editor on one scrolling line or in rows: stored in the configuration and shown live in the open editor */
	private void applyInlineTabs(boolean inline) {
		currentConfiguration.getTextEditorOpt().inlinedTabs = inline;
		if (currentEditor != null) {
			try {
				currentEditor.headerPanel.checkBoxInlineTabs.setSelected(inline);
				currentEditor.headerPanel.doInlinedCheck();
			} catch (Exception e) {
				logger.warn("Cannot refresh text editor tabs layout", e);
			}
		}
	}

	/** Word wrap of the editor: stored in the configuration and shown live in the open editor (its checkbox does the work) */
	private void applyAdaptTextWidth(boolean adapt) {
		currentConfiguration.getTextEditorOpt().breaklineActive = adapt;
		if (currentEditor != null) {
			try {
				if (currentEditor.headerPanel.chkCutWordsTo.isSelected() != adapt) {
					currentEditor.headerPanel.chkCutWordsTo.doClick(0);
				}
			} catch (Exception e) {
				logger.warn("Cannot refresh text editor word wrap", e);
			}
		}
	}

	/** Applies the font to every open tab and to the editor toolbar size slider */
	private void refreshEditorFont(Font font) {
		if (currentEditor == null) {
			return;
		}
		try {
			for (TabTextEditorObject tab : currentEditor.getCurrentTabEditor().loadedList.getList()) {
				tab.textArea.setFont(font);
			}
			currentEditor.subHeaderPanel.sliderFontSize.setValue(font.getSize());
		} catch (Exception e) {
			logger.warn("Cannot refresh text editor font", e);
		}
	}

	private void addHandlers() {

		// default close operation(same as reset)
		addWindowListener(new java.awt.event.WindowAdapter() {
			@Override
			public void windowClosing(java.awt.event.WindowEvent windowEvent) {

				logger.debug("Closing GUI_Preferences");

				// reset INItializer reference currentConf too
				resetConfigValues(currentConfiguration);

//				antialiasingApply(currentConfiguration.getTextEditorOpt().antialiasedTxtArea);
//				if (currentEditor != null) {
//					currentEditor.initGuiFromConfig(true, true);
//				}
				logger.debug("Closing " + getClass().getName() + " - Configuration resetted: \n" + currentConfiguration.toStringa());

				isActive.set(false);

				SwingUtilities.invokeLater(new Runnable() {
					@Override
					public void run() {
						try {
							PlasticTheme themeFound = GUIStyleSettingsExtended.getPlasticThemeByName(currentConfiguration.getGuiOpt().getPreferredThemeName(), themes);
							if (themeFound != null) {
								GUIStyleSettingsExtended.currentTheme = themeFound;
							}
							GUIStyleSettingsExtended.setStyle(currentConfiguration.getGuiOpt().getPreferredStyle(), currentConfiguration.getGuiOpt().nimbusSize);
						} catch (Exception e1) {

							PlasticTheme themeFound = GUIStyleSettingsExtended.getPlasticThemeByName(BACKUP_PREFERRED_THEME_NAME, themes);
							if (themeFound != null) {
								GUIStyleSettingsExtended.currentTheme = themeFound;
							}
							GUIStyleSettingsExtended.setStyle(BACKUP_PREFERRED_STYLE, currentConfiguration.getGuiOpt().nimbusSize);
							currentConfiguration.getGuiOpt().setPreferredStyle(BACKUP_PREFERRED_STYLE);
							currentConfiguration.getGuiOpt().setPreferredThemeName(BACKUP_PREFERRED_THEME_NAME);
							dialogHelper.error(I18n.t("app.sorry_something_went_wrong"), e1.getClass().getName());
							logger.error("Exception happened!", e1);
						} finally {
							GUIStyleSettingsExtended.updateAllWindowsLaf();
							if (currentEditor != null) {
								currentEditor.initGuiFromConfig(true, true);
							}
							UiScaleManager.apply(currentConfiguration.getGuiOpt());
						refreshEditorFont(currentConfiguration.getTextEditorOpt().getFont());

							singletonInstance = null;
						}

						SwingUtilities.invokeLater(new Runnable() {
							@Override
							public void run() {
								MainGUI.updateGuiFromCurrConfig();
							}
						});
					}
				});

				dispose();
				// the look applied above would register them again, and a closed window would stay in memory for good
				getRootPane().resetKeyboardActions();
			}
		});

		// DARK GUI HANDLER
		chckbxDarklight.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				if (!chckbxDarklight.isSelected()) {
					boolean res = !GUIStyleSettingsExtended.setLightNimbus(currentConfiguration.getGuiOpt().nimbusSize);
					currentConfiguration.getGuiOpt().setDarkGuiNimbus(res);
				} else {
					boolean res = GUIStyleSettingsExtended.setDarkNimbus(currentConfiguration.getGuiOpt().nimbusSize);
					currentConfiguration.getGuiOpt().setDarkGuiNimbus(res);
				}
				styleChanged();
			}
		});

		// ANTIALIASING SELECTOR HANDLER
		chckBoxAntiAliasingON.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				boolean antialiasing = chckBoxAntiAliasingON.isSelected();
				currentConfiguration.getTextEditorOpt().antialiasedTxtArea = antialiasing;
				antialiasingApply(antialiasing);
			}
		});

	//////////////// TEXT AREA DETAIL ///////////////////////

		// TXTAREA_AUTO_INDENT SELECTOR HANDLER
		chckbxAutoindentation.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().autoIndentEnabled = chckbxAutoindentation.isSelected();
			}
		});

		// TXTAREA_ANIMATE_BRACKETS SELECTOR HANDLER
		chckbxAnimateBrackets.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().animateBracketMatching = chckbxAnimateBrackets.isSelected();
			}
		});

		// TXTAREA_PRINT MATHED PAIRS OF BRACKETS SELECTOR HANDLER
		chckbxHightlightBracketPairs.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().paintMatchedBracketPair = chckbxHightlightBracketPairs.isSelected();
			}
		});

		// TXTAREA_SHOW WHITESPACES SELECTOR HANDLER
		chckbxShowWhitespaces.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().whiteSpaceVisible = chckbxShowWhitespaces.isSelected();
			}
		});

		// TXTAREA_BRACKET_MATCHING SELECTOR HANDLER
		chckbxBracketsMatching.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().bracketMatchingEnabled = chckbxBracketsMatching.isSelected();
			}
		});

		// clearWspaces SELECTOR HANDLER
		chckbxClearWhitespaceLines.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().clearWhitespaceLinesEnabled = chckbxClearWhitespaceLines.isSelected();
			}
		});

		// closeCurlyBraces SELECTOR HANDLER
		chckbxCloseCurlybraces.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().closeCurlyBraces = chckbxCloseCurlybraces.isSelected();
			}
		});

		// closeCurlyBraces SELECTOR HANDLER
		chckbxCloseMarkuptags.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().closeMarkupTags = chckbxCloseMarkuptags.isSelected();
			}
		});

		// codeFoldingEnabled SELECTOR HANDLER
		chckbxCodeFolding.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().codeFoldingEnabled = chckbxCodeFolding.isSelected();
			}
		});

		// fadeCurrentLineHighlight SELECTOR HANDLER
		chckbxFadeHighlight.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().fadeCurrentLineHighlight = chckbxFadeHighlight.isSelected();
			}
		});

		// fractionalFontMetricsEnabled SELECTOR HANDLER
		chckbxAllowFractionalFonts.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().fractionalFontMetricsEnabled = chckbxAllowFractionalFonts.isSelected();
			}
		});

		// highlightSecondaryLanguages SELECTOR HANDLER
		chckbxHighlightndLanguages.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().highlightSecondaryLanguages = chckbxHighlightndLanguages.isSelected();
			}
		});

		// hyperLinksEnabled SELECTOR HANDLER
		chckbxHyperlinksEnabled.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().hyperLinksEnabled = chckbxHyperlinksEnabled.isSelected();
			}
		});

		// markOccurrences SELECTOR HANDLER
		checkBoxMarkOccurrences.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().markOccurrences = checkBoxMarkOccurrences.isSelected();
			}
		});

		// paint border markOccurrences SELECTOR HANDLER
		chckbxMarkOccurrencesPaintBorder.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().paintMarkOccurrencesBorder = chckbxMarkOccurrencesPaintBorder.isSelected();
			}
		});

		// roundedSelectionEdges SELECTOR HANDLER
		chckbxRoundSelectionEdges.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().roundedSelectionEdges = chckbxRoundSelectionEdges.isSelected();
			}
		});

		// useFocusableTips SELECTOR HANDLER
		chckbxFocusableTips.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().useFocusableTips = chckbxFocusableTips.isSelected();
			}
		});

		// tabSpacesEmulated SELECTOR HANDLER
		chckbxEmulatedTabsWith.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().tabSpacesEmulated = chckbxEmulatedTabsWith.isSelected();
			}
		});

		// showBracketsPopup SELECTOR HANDLER
		chckbxShowBracket.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().showBracketsPopup = chckbxShowBracket.isSelected();
			}
		});

		// markEndOfLine SELECTOR HANDLER
		chckbxMarkEOL.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().markEndOfLine = chckbxMarkEOL.isSelected();
			}
		});

		// chckbxAutoCheckFiles for modifications/deletes SELECTOR HANDLER
		chckbxAutoCheckFiles.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getGenOpt().setTxtEditorFileMonitorActive(chckbxAutoCheckFiles.isSelected());
			}
		});

		// chckbxSyncClipboardStyle for sync cliboard style with current SELECTOR HANDLER
		chckbxSyncClipboardStyle.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().setClipboardSyncStyle(chckbxSyncClipboardStyle.isSelected());
				syncRightPaneCustomOptions();
			}
		});

		checkBoxAutosaveTempFiles.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				currentConfiguration.getTextEditorOpt().setAutosaveTempFiles(checkBoxAutosaveTempFiles.isSelected());
			}
		});

		// END TXT AREA DETAIL //

		// COMBO STYLE HANDLER
		comboStyleLaF.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				styleChanged();
			}
		});

		comboTheme.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				try {
					GUIStyleSettingsExtended.currentTheme = (PlasticTheme)comboTheme.getSelectedItem();
				} catch (Exception e1) {
					logger.warn("Canot update current selected theme", e1);
				}
				styleChanged();
			}
		});

		// Preferred spellcheckker dictionary
		comboSpellcheckerDictionary.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				try {
					FileNamed selected = (FileNamed) comboSpellcheckerDictionary.getSelectedItem();
					currentConfiguration.getTextEditorOpt().setPrefDictspellChecker(GeneralConfig.SPELLCHECKER_DICT_FOLDER+selected.mFile.getName());
				} catch (Exception e2) {
					logger.error("Combo preferred spellcheck dictionary clicked: Error saving current preferred in: "+currentConfiguration.getIniFile().getFile().getAbsolutePath());
				}
			}
		});

		spinnerEditorMargin.addChangeListener(e -> {
			if (!updatingMargin) {
				applyEditorMargin((int) spinnerEditorMargin.getValue());
			}
		});
		chckbxInlineTabs.addActionListener(e -> applyInlineTabs(chckbxInlineTabs.isSelected()));
		// read at the next start: nothing to show live
		chckbxLazyTabs.addActionListener(e -> currentConfiguration.getTextEditorOpt().lazyTabLoading = chckbxLazyTabs.isSelected());
		// the files opened from now on are read with it (the open tabs keep the encoding they were read with)
		comboEncoding.addActionListener(e -> {
			String charset = (String) comboEncoding.getSelectedItem();
			if (charset != null) {
				currentConfiguration.getGenOpt().setCharset(charset);
				System.setProperty("file.encoding", charset);
			}
		});
		chckbxCheckData.addActionListener(e -> {
			currentConfiguration.getTextEditorOpt().checkDataFiles = chckbxCheckData.isSelected();
			gui.texteditor.commons.format.DataParser.setActive(chckbxCheckData.isSelected());
		});
		chckbxAutoEncoding.addActionListener(e -> currentConfiguration.getTextEditorOpt().autoDetectEncoding = chckbxAutoEncoding.isSelected());
		chckbxAdaptTextWidth.addActionListener(e -> applyAdaptTextWidth(chckbxAdaptTextWidth.isSelected()));

		spinnerInterline.addChangeListener((e) -> {
			currentConfiguration.getTextEditorOpt().setInterline((int)spinnerInterline.getValue());
		});
		spinnerMaxFileSize.addChangeListener(e -> currentConfiguration.getTextEditorOpt().setMaxFileSizeMb((int) spinnerMaxFileSize.getValue()));

		// RESET BUTTON HANDLER
		btnResetValues.addActionListener(new ActionListener() {

			// action fired when user reset initial values saved in backup values
			@Override
			public void actionPerformed(ActionEvent e) {

				currentEditor = AppContext.live().textEditor();

				logger.debug("Starting reset of GUI_Preferences");

				// reset INItializer reference currentConf too
				resetConfigValues(currentConfiguration);

				// reset gui (sliders changement will trigger jtextfield, see action listener)
				updateGUI(true);

//				GUIStyleSettings.updateAllWindowsLaf();

				if (currentEditor != null) {
					currentEditor.getCurrentTabEditor().applyStyleToTabs();
				}

				logger.debug("Configuration resetted: \n" + currentConfiguration.toStringa());
			}
		});

		// SAVE CONFIG BUTTON HANDLER
		btnSaveConf.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {

				boolean chosenOption = dialogHelper.yesOrNo(
						I18n.t("gp.are_you_sure_you_want_to") + currentConfiguration.getIniFile().getFile().getPath()
								+ I18n.t("gp.only_gui_options"),
						I18n.t("msg.overwrite_configuration"));
				if (chosenOption) {

					// write single values to file ini associated to currentConf
					writeValuesToConfFile(currentConfiguration);
					if (!INIfileChoosER.checkStored(currentConfiguration, dialogHelper)) {
						return;
					}

					// update BACKUP_VALUES as the new ones
					updateBackup(currentConfiguration);

					updateGUI(true);

					dialogHelper.info( I18n.t("gp.graphic_interface_settings_saved_changes_wil"), "Saved!");
					if (currentEditor != null) {
						currentEditor.textEditorUtils.resetDividerColor();
						currentEditor.getCurrentTabEditor().applyStyleToTabs();
					}
					logger.debug("Configuration saved: \n" + currentConfiguration.toStringa());

					// dispose();
					dispatchEvent(new WindowEvent(thisFrame, WindowEvent.WINDOW_CLOSING));


				} else {
					// cancelled by user: no message needed
					if (currentEditor != null) {
						currentEditor.textEditorUtils.resetDividerColor();
						currentEditor.getCurrentTabEditor().applyStyleToTabs();
					}
				}

			}
		});

		// DISCARD BUTTON HANDLER
		btnDiscard.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {

				logger.debug("DISCARD => Closing GUI_Preferences");

				// reset current values
				resetConfigValues(currentConfiguration);

				// reset gui (sliders changement will trigger jtextfield, see action listener)
				updateGUI(true);

				logger.debug("Configuration resetted: \n" + currentConfiguration.toStringa());

				// dispose();
				dispatchEvent(new WindowEvent(thisFrame, WindowEvent.WINDOW_CLOSING));
			}
		});

		// USE SETTINGS BUTTON HANDLER
		btnUseSettings.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {

				// update (locally)BACKUP_VALUES as the new ones
				updateBackup(currentConfiguration);

				updateGUI(true);

				// close and apply new values without saving
				dispatchEvent(new WindowEvent(thisFrame, WindowEvent.WINDOW_CLOSING));
			}
		});

		// TEXT EDITOR FONT HANDLERS (applied live, like the other options)
		comboEditorFontFamily.addActionListener(e -> {
			if (!updatingEditorFont) {
				applyEditorFont();
			}
		});
		spinnerEditorFontSize.addChangeListener(e -> {
			if (!updatingEditorFont) {
				applyEditorFont();
			}
		});

		// INTERFACE SIZE HANDLERS: preset sets its default values, Custom keeps current ones (preview applied live)
		comboUiSize.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				if (updatingUiSizeCombo) {
					return;
				}
				UiSizePreset preset = (UiSizePreset) comboUiSize.getSelectedItem();
				if (preset == UiSizePreset.CUSTOM) {
					openUiSizeCustomDialog();
				} else {
					currentConfiguration.getGuiOpt().applyUiSizePreset(preset);
					UiScaleManager.apply(currentConfiguration.getGuiOpt());
				}
			}
		});

		btnUiSizeCustomize.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				openUiSizeCustomDialog();
			}
		});

		/** SPINNER HANDLERS **/

		// MENU SIZE HANDLER
		spinnerMenuSize.addChangeListener(new ChangeListener() {

			@Override
			public void stateChanged(ChangeEvent e) {
				currentConfiguration.getGuiOpt().setMenuFontSize((int) spinnerMenuSize.getValue());
				sliderMenuSize.setValue((int) spinnerMenuSize.getValue());
			}
		});

		spinnerLogSize.addChangeListener(new ChangeListener() {

			@Override
			public void stateChanged(ChangeEvent e) {
				currentConfiguration.getGuiOpt().setLogFontSize((int) spinnerLogSize.getValue());
				sliderLogSize.setValue((int) spinnerLogSize.getValue());
			}
		});

		spinnerNimbusSize.addChangeListener(new ChangeListener() {
			@Override
			public void stateChanged(ChangeEvent e) {
				currentConfiguration.getGuiOpt().setNimbusSize((int) spinnerNimbusSize.getValue());
				GUIStyleSettingsExtended.applyNimbusSize(null, (int) spinnerNimbusSize.getValue());
//				currentEditor.initGuiFromConfig(true, true);
				SwingUtilities.invokeLater(new Runnable() {
					@Override
					public void run() {
						MainGUI.updateGuiFromCurrConfig();
					}
				});
			}
		});

		sliderLogSize.addChangeListener(new ChangeListener() {

			@Override
			public void stateChanged(ChangeEvent e) {
				spinnerLogSize.setValue(sliderLogSize.getValue());
			}
		});

		sliderMenuSize.addChangeListener(new ChangeListener() {

			@Override
			public void stateChanged(ChangeEvent e) {
				spinnerMenuSize.setValue(sliderMenuSize.getValue());
			}
		});
	}

	private void openUiSizeCustomDialog() {
		GuiOption guiOpt = currentConfiguration.getGuiOpt();
		new UiScaleCustomDialog(thisFrame, guiOpt, () -> {
			selectUiSizePreset(guiOpt.getUiSizePreset());
			UiScaleManager.apply(guiOpt);
		}).setVisible(true);
		selectUiSizePreset(guiOpt.getUiSizePreset());
	}

	private void selectUiSizePreset(UiSizePreset preset) {
		updatingUiSizeCombo = true;
		comboUiSize.setSelectedItem(preset);
		updatingUiSizeCombo = false;
	}

	private boolean writeValuesToConfFile(INItializer currentConf) {

		currentConf.writeGuiOptions();
		currentConf.writeTxtEditOptions();
		currentConf.writeSpeechOptions();
		currentConf.store();
		currentConf.writeSingleValue(INItializer.GUI_OPT, "darkGuiNimbus", currentConfiguration.getGuiOpt().isDarkGuiNimbus());
		currentConf.writeSingleValue(INItializer.GEN_OPT, "charset", currentConfiguration.getGenOpt().getCharset());
		currentConf.writeSingleValue(INItializer.GEN_OPT, "txtEditorFileMonitorActive", currentConfiguration.getGenOpt().isTxtEditorFileMonitorActive());

		return true;
	}

	/**
	 * Update this panel elements, and also general graphics according to config
	 **/
	private void selectEncoding(String charset) {
		for (int i = 0; i < comboEncoding.getItemCount(); i++) {
			if (comboEncoding.getItemAt(i).equalsIgnoreCase(charset)) {
				comboEncoding.setSelectedIndex(i);
				return;
			}
		}
	}

	private void updateGUI(boolean forceGuiRefresh) {
		speechSettings.refresh();
		TextEditorOption txtOpt = currentConfiguration.getTextEditorOpt();
		GuiOption guiOpt = currentConfiguration.getGuiOpt();

		spinnerNimbusSize.setValue(guiOpt.nimbusSize);
		sliderMenuSize.setValue(guiOpt.getMenuFontSize());
		spinnerMenuSize.setValue(guiOpt.getMenuFontSize());
		sliderLogSize.setValue(guiOpt.getLogFontSize());
		spinnerLogSize.setValue(guiOpt.getLogFontSize());
		updateComboLaFGUI(guiOpt.getPreferredStyle());
		updateComboLaFGUITheme(guiOpt.getPreferredThemeName());
		chckbxDarklight.setSelected(guiOpt.isDarkGuiNimbus());
		selectUiSizePreset(guiOpt.getUiSizePreset());
		UiScaleManager.apply(guiOpt);

		updatingEditorFont = true;
		comboEditorFontFamily.setSelectedItem(txtOpt.getFont().getFamily());
		spinnerEditorFontSize.setValue(txtOpt.getFont().getSize());
		updatingEditorFont = false;

		updatingMargin = true;
		spinnerEditorMargin.setValue(txtOpt.getMargin());
		updatingMargin = false;
		chckbxInlineTabs.setSelected(txtOpt.isInlinedTabs());
		chckbxLazyTabs.setSelected(txtOpt.lazyTabLoading);
		selectEncoding(currentConfiguration.getGenOpt().getCharset());
		chckbxAutoEncoding.setSelected(txtOpt.autoDetectEncoding);
		chckbxCheckData.setSelected(txtOpt.checkDataFiles);
		chckbxAdaptTextWidth.setSelected(txtOpt.isBreaklineActive());

		// TEXT AREA
		chckBoxAntiAliasingON.setSelected(txtOpt.antialiasedTxtArea);
		chckbxAllowFractionalFonts.setSelected(txtOpt.fractionalFontMetricsEnabled);
		chckbxAnimateBrackets.setSelected(txtOpt.animateBracketMatching);
		chckbxHightlightBracketPairs.setSelected(txtOpt.paintMatchedBracketPair);
		chckbxAutoindentation.setSelected(txtOpt.autoIndentEnabled);
		chckbxBracketsMatching.setSelected(txtOpt.bracketMatchingEnabled);
		chckbxClearWhitespaceLines.setSelected(txtOpt.clearWhitespaceLinesEnabled);
		chckbxShowWhitespaces.setSelected(txtOpt.whiteSpaceVisible);
		chckbxCloseCurlybraces.setSelected(txtOpt.closeCurlyBraces);
		chckbxCloseMarkuptags.setSelected(txtOpt.closeMarkupTags);
		chckbxCodeFolding.setSelected(txtOpt.codeFoldingEnabled);
		chckbxFadeHighlight.setSelected(txtOpt.fadeCurrentLineHighlight);
		chckbxFocusableTips.setSelected(txtOpt.useFocusableTips);
		chckbxHighlightndLanguages.setSelected(txtOpt.highlightSecondaryLanguages);
		chckbxHyperlinksEnabled.setSelected(txtOpt.hyperLinksEnabled);
		checkBoxMarkOccurrences.setSelected(txtOpt.markOccurrences);
		chckbxMarkOccurrencesPaintBorder.setSelected(txtOpt.paintMarkOccurrencesBorder);
		chckbxRoundSelectionEdges.setSelected(txtOpt.roundedSelectionEdges);
		chckbxEmulatedTabsWith.setSelected(txtOpt.tabSpacesEmulated);
		chckbxMarkEOL.setSelected(txtOpt.markEndOfLine);
		chckbxShowBracket.setSelected(txtOpt.showBracketsPopup);
		chckbxAutoCheckFiles.setSelected(currentConfiguration.getGenOpt().isTxtEditorFileMonitorActive());
		chckbxSyncClipboardStyle.setSelected(txtOpt.clipboardSyncStyle);
		checkBoxAutosaveTempFiles.setSelected(currentConfiguration.getTextEditorOpt().isAutosaveTempFiles());
		spinnerInterline.setValue(txtOpt.getInterline());
		spinnerMaxFileSize.setValue(txtOpt.getMaxFileSizeMb());
		refreshTextEditorArea();
		syncRightPaneCustomOptions();


		for (int i = 0; i < comboSpellcheckerDictionary.getItemCount(); i++) {
			FileNamed currentEl = comboSpellcheckerDictionary.getItemAt(i);

			if (currentEl.mFile.getAbsoluteFile().equals(new File(txtOpt.prefDictspellChecker).getAbsoluteFile())) {
				comboSpellcheckerDictionary.setSelectedItem(currentEl);
				break;
			}
		}

		GUIStyleSettingsExtended.applyNimbusSize(null, (int) spinnerNimbusSize.getValue());

		antialiasingApply(currentConfiguration.getTextEditorOpt().antialiasedTxtArea);
	}

	private void refreshTextEditorArea() {
		if (currentEditor == null) {
			return; // preferences opened before the editor
		}
		try {
			currentEditor.getCurrentTabEditor().loadedTabObj.textArea.repaint();
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	private void syncRightPaneCustomOptions() {
		if (currentEditor != null) {
			TogglePanelTextArea rightPane = currentEditor.textEditorUtils.getTypedIRightPanel();
			if (rightPane != null && rightPane instanceof ClipboardPanel) {
				((ClipboardPanel) rightPane).sync();
			}
		}
	}

	/**
	 * Refresh backups with current values from config
	 */
	private void updateBackup(INItializer currentConf) {

		TextEditorOption txtOpt = currentConf.getTextEditorOpt();
		GuiOption guiOpt = currentConf.getGuiOpt();

		BACKUP_SPEECH.copyFrom(currentConf.getSpeechOpt());

		// initialize default values (by value)
		BACKUP_MENU_FONT_SIZE = guiOpt.getMenuFontSize();
		BACKUP_LOG_PANEL_FONT_SIZE = guiOpt.getLogFontSize();
		BACKUP_PREFERRED_STYLE = new String(guiOpt.getPreferredStyle());
		BACKUP_PREFERRED_THEME_NAME = guiOpt.getPreferredThemeName();
		BACKUP_DARK_THEME = guiOpt.isDarkGuiNimbus();
		BACKUP_NIMBUS_SIZE = guiOpt.getNimbusSize();
		BACKUP_UI_SIZE.copyUiSizeFrom(guiOpt);
		BACKUP_EDITOR_FONT = txtOpt.getFont();

		// detail backup
		BACKUP_TXTAREA_ANTIALIASED = txtOpt.isAntialiasedTxtArea();
		BACKUP_TXTAREA_ANIMATE_BRACKETS = txtOpt.animateBracketMatching;
		BACKUP_TXTAREA_AUTO_INDENT = txtOpt.autoIndentEnabled;
		BACKUP_TXTAREA_HIGHLIGHT_BRACKET_PAIRS = txtOpt.paintMatchedBracketPair;
		BACKUP_TXTAREA_BRACKET_MATCHING = txtOpt.bracketMatchingEnabled;
		BACKUP_TXTAREA_SHOW_WHITESPACES = txtOpt.whiteSpaceVisible;
		BACKUP_TXTAREA_CLEAR_WHITESP_LINES = txtOpt.clearWhitespaceLinesEnabled;
		BACKUP_TXTAREA_CLOSE_CURLY_BRACE = txtOpt.closeCurlyBraces;
		BACKUP_TXTAREA_CLOSE_MARKUP_TAG = txtOpt.closeMarkupTags;
		BACKUP_TXTAREA_CODE_FOLDING = txtOpt.codeFoldingEnabled;
		BACKUP_TXTAREA_CURR_LINE_HIGHLIGHT = txtOpt.fadeCurrentLineHighlight;
		BACKUP_TXTAREA_FRACT_FONT_METRICS = txtOpt.fractionalFontMetricsEnabled;
		BACKUP_TXTAREA_HIGLIGHT_2ND_LANG = txtOpt.highlightSecondaryLanguages;
		BACKUP_TXTAREA_HYPERLINKS = txtOpt.hyperLinksEnabled;
		BACKUP_TXTAREA_MARK_OCCURRENCES = txtOpt.markOccurrences;
		BACKUP_TXTAREA_PAINT_MARK_OCCURRENCES = txtOpt.paintMarkOccurrencesBorder;
		BACKUP_TXTAREA_ROUND_SEL_EDGES = txtOpt.roundedSelectionEdges;
		BACKUP_TXTAREA_FOCUSABLE_TIPS = txtOpt.useFocusableTips;
		BACKUP_TXTAREA_TABSPACES_EMULATED = txtOpt.tabSpacesEmulated;
		BACKUP_TXTAREA_SHOW_BRACKETS_POPUP = txtOpt.showBracketsPopup;
		BACKUP_TXTAREA_SHOW_EOL_DELIM = txtOpt.markEndOfLine;
		BACKUP_TXTAREA_SPECCLCHECKER_DICT = txtOpt.getPrefDictspellChecker();
		BACKUP_INTERLINE = txtOpt.getInterline();
		BACKUP_MAX_FILE_SIZE_MB = txtOpt.getMaxFileSizeMb();
		BACKUP_EDITOR_MARGIN = txtOpt.getMargin();
		BACKUP_INLINE_TABS = txtOpt.isInlinedTabs();
		BACKUP_LAZY_TABS = txtOpt.lazyTabLoading;
		BACKUP_ENCODING = currentConf.getGenOpt().getCharset();
		BACKUP_AUTO_ENCODING = txtOpt.autoDetectEncoding;
		BACKUP_CHECK_DATA = txtOpt.checkDataFiles;
		BACKUP_ADAPT_TEXT_WIDTH = txtOpt.isBreaklineActive();
		BACKUP_SYNC_CLIPBOARD_STYLE = txtOpt.clipboardSyncStyle;
		BACKUP_AUTOSAVE_TEMP_FILES = txtOpt.autosaveTempFiles;
		BACKUP_TXTAREA_AUTOCHECK_CHANGES = currentConf.getGenOpt().isTxtEditorFileMonitorActive();
	}

	/**
	 * Reset current configuration from backup values
	 * @param currentConf
	 */
	private void resetConfigValues(INItializer currentConf) {
		TextEditorOption txtOpt = currentConf.getTextEditorOpt();
		GuiOption guiOpt = currentConf.getGuiOpt();

		currentConf.getSpeechOpt().copyFrom(BACKUP_SPEECH);
		guiOpt.setPreferredStyle(BACKUP_PREFERRED_STYLE);
		guiOpt.setPreferredThemeName(BACKUP_PREFERRED_THEME_NAME);
		guiOpt.setMenuFontSize(BACKUP_MENU_FONT_SIZE);
		guiOpt.setLogFontSize(BACKUP_LOG_PANEL_FONT_SIZE);
		guiOpt.setDarkGuiNimbus(BACKUP_DARK_THEME);
		guiOpt.setNimbusSize(BACKUP_NIMBUS_SIZE);
		guiOpt.copyUiSizeFrom(BACKUP_UI_SIZE);
		txtOpt.setFont(BACKUP_EDITOR_FONT);

		txtOpt.setAntialiasedTxtArea(BACKUP_TXTAREA_ANTIALIASED);
		txtOpt.setAnimateBracketMatching(BACKUP_TXTAREA_ANIMATE_BRACKETS);
		txtOpt.setPaintMatchedBracketPair(BACKUP_TXTAREA_HIGHLIGHT_BRACKET_PAIRS);
		txtOpt.setAutoIndentEnabled(BACKUP_TXTAREA_AUTO_INDENT);
		txtOpt.setBracketMatchingEnabled(BACKUP_TXTAREA_BRACKET_MATCHING);
		txtOpt.setClearWhitespaceLinesEnabled(BACKUP_TXTAREA_CLEAR_WHITESP_LINES);
		txtOpt.setWhiteSpaceVisible(BACKUP_TXTAREA_SHOW_WHITESPACES);
		txtOpt.setCloseCurlyBraces(BACKUP_TXTAREA_CLOSE_CURLY_BRACE);
		txtOpt.setCloseMarkupTags(BACKUP_TXTAREA_CLOSE_MARKUP_TAG);
		txtOpt.setCodeFoldingEnabled(BACKUP_TXTAREA_CODE_FOLDING);
		txtOpt.setFadeCurrentLineHighlight(BACKUP_TXTAREA_CURR_LINE_HIGHLIGHT);
		txtOpt.setFractionalFontMetricsEnabled(BACKUP_TXTAREA_FRACT_FONT_METRICS);
		txtOpt.setHighlightSecondaryLanguages(BACKUP_TXTAREA_HIGLIGHT_2ND_LANG);
		txtOpt.setHyperLinksEnabled(BACKUP_TXTAREA_HYPERLINKS);
		txtOpt.setMarkOccurrences(BACKUP_TXTAREA_MARK_OCCURRENCES);
		txtOpt.setPaintMarkOccurrencesBorder(BACKUP_TXTAREA_PAINT_MARK_OCCURRENCES);
		txtOpt.setRoundedSelectionEdges(BACKUP_TXTAREA_ROUND_SEL_EDGES);
		txtOpt.setUseFocusableTips(BACKUP_TXTAREA_FOCUSABLE_TIPS);
		txtOpt.setTabSpacesEmulated(BACKUP_TXTAREA_TABSPACES_EMULATED);
		txtOpt.setMarkEndOfLine(BACKUP_TXTAREA_SHOW_EOL_DELIM);
		txtOpt.setShowBracketsPopup(BACKUP_TXTAREA_SHOW_BRACKETS_POPUP);
		txtOpt.setPrefDictspellChecker(BACKUP_TXTAREA_SPECCLCHECKER_DICT);
		txtOpt.setInterline(BACKUP_INTERLINE);
		txtOpt.setMaxFileSizeMb(BACKUP_MAX_FILE_SIZE_MB);
		applyEditorMargin(BACKUP_EDITOR_MARGIN);
		applyInlineTabs(BACKUP_INLINE_TABS);
		txtOpt.lazyTabLoading = BACKUP_LAZY_TABS;
		currentConf.getGenOpt().setCharset(BACKUP_ENCODING);
		System.setProperty("file.encoding", BACKUP_ENCODING);
		txtOpt.autoDetectEncoding = BACKUP_AUTO_ENCODING;
		txtOpt.checkDataFiles = BACKUP_CHECK_DATA;
		gui.texteditor.commons.format.DataParser.setActive(BACKUP_CHECK_DATA);
		applyAdaptTextWidth(BACKUP_ADAPT_TEXT_WIDTH);
		txtOpt.setClipboardSyncStyle(BACKUP_SYNC_CLIPBOARD_STYLE);
		txtOpt.setAutosaveTempFiles(BACKUP_AUTOSAVE_TEMP_FILES);
		currentConf.getGenOpt().setTxtEditorFileMonitorActive(BACKUP_TXTAREA_AUTOCHECK_CHANGES);
	}


	public void updateMenuAndLogFontSize(JFrame jframe) {
		GuiOption guiOpt = currentConfiguration.getGuiOpt();

		// use the same font as main gui but change font size
		UIManager.put("MenuBar.font", Fonts.of("Segoe UI", Font.BOLD, guiOpt.getMenuFontSize()));
		UIManager.put("Menu.font", Fonts.of("Segoe UI", Font.BOLD, guiOpt.getMenuFontSize()));
//		GUIStyleSettings.updateAllWindowsLaf();

	}

	private void updateComboLaFGUI(String value) {

		for (int i = 0; i < comboStyleLaF.getItemCount(); i++) {
			String currentScanString = ((LookAndFeelInfo) comboStyleLaF.getItemAt(i)).getClassName();
			if (currentScanString.indexOf(value) > -1) {
				comboStyleLaF.setSelectedIndex(i);
				break;
			}
		}
	}

	private void updateComboLaFGUITheme(String themeName) {

		for (int i = 0; i < comboTheme.getItemCount(); i++) {
			try {
				PlasticTheme currentTheme = (comboTheme.getItemAt(i));
				if (currentTheme.getName().equalsIgnoreCase(themeName)) {
					comboTheme.setSelectedIndex(i);
					break;
				}
			} catch (Exception e) {
				logger.warn("Canot update current selected theme", e);
			}
		}
	}

	public void initGuiFromConfig() {
		showingSaved = true;
		try {
			updateGUI(false);
		} finally {
			showingSaved = false;
		}
		LookAndFeelInfoCustom laf = (LookAndFeelInfoCustom) comboStyleLaF.getSelectedItem();
		styleBasedThemesSelectorToggle(laf);
		styleBasedDarkNimbusToggle(laf);
		styleBasedSizeNimbusToggle(laf);
	}

	/** Applies the style chosen by the user; the one already in use, just shown in the controls, has nothing to change */
	private void styleChanged() {
		if (!showingSaved) {
			SwingUtilities.invokeLater(styleChangedRunnable());
		}
	}

	private void antialiasingApply(boolean antialiasing) {
		try {
			if (currentEditor != null) {
				currentEditor.getCurrentTabEditor().loadedTabObj.textArea.setAntiAliasingEnabled(antialiasing);
			}
		} catch (Exception e1) {
			logger.warn("Error while preiewing antialising effect on textarea", e1);
		}
	}

	private Runnable styleChangedRunnable() {
		return new Runnable() {

			@Override
			public void run() {
				try {
					LookAndFeelInfoCustom laf = (LookAndFeelInfoCustom) comboStyleLaF.getSelectedItem();
					styleBasedThemesSelectorToggle(laf);
					styleBasedDarkNimbusToggle(laf);
					styleBasedSizeNimbusToggle(laf);
					currentConfiguration.getGuiOpt().setPreferredStyle(laf.getClassName());
					try {
						currentConfiguration.getGuiOpt().setPreferredThemeName(((PlasticTheme)comboTheme.getSelectedItem()).getName());
					} catch (Exception e) {
						logger.warn("Canot update current selected theme", e);
					}
					GUIStyleSettingsExtended.updateThemeByName(currentConfiguration.getGuiOpt().getPreferredThemeName());
					GUIStyleSettingsExtended.setStyle(laf.getClassName(), currentConfiguration.getGuiOpt().nimbusSize);
					GUIStyleSettingsExtended.applyNimbusSize(null, currentConfiguration.getGuiOpt().nimbusSize);

				} catch (Exception e1) {

					GUIStyleSettingsExtended.updateThemeByName(BACKUP_PREFERRED_THEME_NAME);
					GUIStyleSettingsExtended.setStyle(BACKUP_PREFERRED_STYLE, currentConfiguration.getGuiOpt().nimbusSize);
					currentConfiguration.getGuiOpt().setPreferredStyle(BACKUP_PREFERRED_STYLE);
					currentConfiguration.getGuiOpt().setPreferredThemeName(BACKUP_PREFERRED_THEME_NAME);
					dialogHelper.error(I18n.t("app.sorry_something_went_wrong"), e1.getClass().getName());
					logger.error("Exception happened!", e1);
				} finally {
					GUIStyleSettingsExtended.updateAllWindowsLaf();
					if (currentEditor != null) {
						currentEditor.initGuiFromConfig(true, true);
					}
					// the LAF switch can push this window behind the main one
					SwingUtilities.invokeLater(thisFrame::toFront);
				}
			}
		};
	}

	private void styleBasedThemesSelectorToggle(LookAndFeelInfoCustom laf) {
		if(laf.isJGoodiesThemed() || laf.isMetal()) {
			comboTheme.setEnabled(true);
		} else {
			comboTheme.setEnabled(false);
		}
	}

	private void styleBasedDarkNimbusToggle(LookAndFeelInfoCustom laf) {
		if(laf.isNimbus()) {
			chckbxDarklight.setEnabled(true);
		} else {
			chckbxDarklight.setEnabled(false);
		}
	}

	private void styleBasedSizeNimbusToggle(LookAndFeelInfoCustom laf) {
		if(laf.isNimbus()) {
			spinnerNimbusSize.setEnabled(true);
		} else {
			spinnerNimbusSize.setEnabled(false);
		}
	}

	@Override
	/** Fits all the options without scrolling, up to 90% of the main window monitor (maximize stays available) */
	public Dimension getDefaultDimension() {

		return OptionsPanel.fitWindowSize(this, getMinimumDimension(), MAX_SCREEN_PERCENT,
				AppContext.live().frame() != null ? AppContext.live().frame() : this);
	}

	@Override
	public Dimension getMinimumDimension() {
		return new Dimension(860, 460);
	}

	/** Opens the window (or brings it to front) at the options of the speech */
	public static void openSpeech() {
		GraphicPreferencesFrame frame = AppContext.live().app().windowCreator.newGraphicPreferencesFrame();
		frame.optionsPanel.select(frame.speechSection);
	}

	public static GraphicPreferencesFrame getInstance(INItializer currentConf) {
		return singletonInstance == null ? new GraphicPreferencesFrame(currentConf) : singletonInstance;
	}

}

class ThemeCellRenderer implements ListCellRenderer<Object> {
	protected DefaultListCellRenderer defaultRenderer = new DefaultListCellRenderer();

	static Logger logger = Logger.getLogger(ThemeCellRenderer.class);

	@Override
	public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
		JLabel renderer = (JLabel) defaultRenderer.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
		if (value instanceof PlasticTheme) {
			try {
				PlasticTheme plasticValue = (PlasticTheme)value;
				renderer.setText(plasticValue.getName());
			} catch (Exception e) {
				logger.warn("Canot update current selected theme", e);
			}
			renderer.setFont(GeneralConfig.BUTTON_DEFAULT_FONT);
		}
		return renderer;
	}
}
