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
package gui.texteditor.commons.utils;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.apache.commons.io.FileUtils;
import org.apache.log4j.Logger;
import org.fife.rsta.ui.RComboBoxModel;
import org.fife.rsta.ui.UIUtil;
import org.fife.rsta.ui.search.RegexAwareComboBox;
import org.fife.ui.autocomplete.AutoCompletion;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.Style;
import org.fife.ui.rsyntaxtextarea.SyntaxScheme;
import org.fife.ui.rsyntaxtextarea.Theme;
import org.fife.ui.rsyntaxtextarea.Token;
import org.fife.ui.rsyntaxtextarea.parser.Parser;
import org.fife.com.swabunga.spell.engine.SpellDictionary;
import org.fife.com.swabunga.spell.engine.SpellDictionaryHashMap;
import org.fife.ui.rsyntaxtextarea.spell.SpellingParser;

import gui.commons.utils.ImageWorkerExtended;
import resources.GeneralConfig;
import various.common.light.files.FileWorker;
import various.common.light.files.CustomFileFilters;
import various.common.light.files.FileVarious;
import various.common.light.files.om.FileNamed;
import various.common.light.gui.dialogs.msg.JOptionHelper;

public class RsyntaxUtils {

	/** First of the colors that stand for "not set" while a theme is written */
	private static final int NOT_SET = 0xFD01C0;
	/** The colors that a theme file can be without; only for the first one the whole element goes, it has nothing else */
	private static final List<String> OPTIONAL_COLORS = Arrays.asList("tabLineColor", "selectionFG", "matchedBracketBG", "currentLineNumberColor",
			"foldIndicatorArmedFG", "armedFoldBG");

	/** Client property of a text area: its word completion */
	private static final String AUTO_COMPLETION = "screept.autoCompletion";

	// RsyntaxUtils logger creation
	static Logger logger = Logger.getLogger(RsyntaxUtils.class);

	public static Color spellCheckerUnderlineCol = GeneralConfig.SPELL_CHECKER_UNDERLINE_COL;

	/** Words added by the user: with the private data, because the temp folder is emptied at every exit (tests change it) */
	public static String userDictionaryFolder = GeneralConfig.USER_PRIVATE_DATA_DIR + "SpellChecker/";

	public static final String THEME_DARK = "/org/fife/ui/rsyntaxtextarea/themes/dark.xml";
	public static final String THEME_DEFAULT = "/org/fife/ui/rsyntaxtextarea/themes/default.xml";
	public static final String THEME_DEFAULT2 = "/org/fife/ui/rsyntaxtextarea/themes/default-alt.xml";
	public static final String THEME_ECLIPSE = "/org/fife/ui/rsyntaxtextarea/themes/eclipse.xml";
	public static final String THEME_IDEA = "/org/fife/ui/rsyntaxtextarea/themes/idea.xml";
	public static final String THEME_MONOKAI = "/org/fife/ui/rsyntaxtextarea/themes/monokai.xml";
	public static final String THEME_VS = "/org/fife/ui/rsyntaxtextarea/themes/vs.xml";

	public static Theme readAndLoadThemeFromXmlFile(RSyntaxTextArea textArea, File themeFile) {
		logger.info("changeStyleViaThemeXml -> Starting import from xml file style definition: " + themeFile);

		FileInputStream inputStream = null;
		Theme theme = null;

		try {
			inputStream = new FileInputStream(themeFile);
			theme = Theme.load(inputStream);
			logger.info("changeStyleViaThemeXml (File) -> Style loaded from: " + themeFile);

			if (textArea != null) {
				theme.apply(textArea);
				logger.info("changeStyleViaThemeXml (File) -> Style applied to textArea");
			}
		} catch (Exception e) {
			logger.error("Cannot load file from xml definition: " + themeFile, e);
		} finally {
			try {
				inputStream.close();
			} catch (Exception e) {}
		}

		return theme;
	}

	/**
	 * {@link Theme#save} cannot write a color that is not set, and most themes have one (no tab lines, no fill of the brackets...). Where
	 * the format lets it be missing, it is written with a mark that is then taken away; elsewhere it becomes the color it lies on,
	 * which looks the same. The theme given is not changed.
	 */
	public static void writeTheme(Theme theme, OutputStream out) throws IOException {
		List<Field> notSet = new ArrayList<Field>();
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		String[] marks = new String[OPTIONAL_COLORS.size()];
		Color gutter = theme.gutterBackgroundColor == null ? theme.bgColor : theme.gutterBackgroundColor;
		try {
			for (Field field : Theme.class.getFields()) {
				if (field.getType() != Color.class || field.get(theme) != null) {
					continue;
				}
				notSet.add(field);
				int optional = OPTIONAL_COLORS.indexOf(field.getName());
				if (optional >= 0) {
					field.set(theme, new Color(NOT_SET + optional));
					marks[optional] = " \\w+=\"[#$]?" + Integer.toHexString(NOT_SET + optional) + "\"";
				} else if (field.getName().equals("hyperlinkFG")) {
					field.set(theme, theme.scheme.getStyle(Token.IDENTIFIER).foreground);
				} else {
					field.set(theme, field.getName().matches("(gutter|line|fold).*") ? gutter : theme.bgColor);
				}
			}
			theme.save(bytes);
		} catch (IllegalAccessException | RuntimeException e) {
			throw new IOException("Cannot write the theme", e);
		} finally {
			for (Field field : notSet) {
				try {
					field.set(theme, null);
				} catch (IllegalAccessException e) {
					throw new IllegalStateException(e);
				}
			}
		}
		String xml = new String(bytes.toByteArray(), StandardCharsets.ISO_8859_1); // one byte, one character: the rest stays as it is
		for (int i = 0; i < marks.length; i++) {
			if (marks[i] != null) {
				xml = xml.replaceAll(i == 0 ? "<tabLine" + marks[i] + "/>\\s*" : marks[i], "");
			}
		}
		out.write(xml.getBytes(StandardCharsets.ISO_8859_1));
	}

	public static boolean saveThemeToFile(Theme theme, File outputFile) {

		logger.info("Saving xml style to file: " + outputFile);

		boolean result = false;

		try {
			FileWorker.saveSafely(outputFile, out -> writeTheme(theme, out));
			result = true;
			logger.info("Xml style saved to to file: " + outputFile);

		} catch (Exception e) {
			logger.error("Cannot save theme to file: " + outputFile, e);
		}

		return result;
	}

	/** The theme with this font from the start: its own one, set and taken away, makes the area measure every line of the document twice */
	private static void applyWithFont(Theme theme, RSyntaxTextArea textArea, Font font) {
		SyntaxScheme scheme = theme.scheme;
		for (int i = 0; i < scheme.getStyleCount(); i++) { // as the area does when its font changes
			Style style = scheme.getStyle(i);
			if (style != null && style.font != null && style.font.getFamily().equals(theme.baseFont.getFamily())
					&& style.font.getSize2D() == theme.baseFont.getSize2D()) {
				style.font = font.deriveFont(style.font.getStyle());
			}
		}
		theme.baseFont = font;
		theme.apply(textArea);
	}

	private static void restoreFont(RSyntaxTextArea textArea, Font font) {
		if (!font.equals(textArea.getFont())) { // a theme applied only in part
			textArea.setFont(font);
		}
	}

	/** The line numbers follow the size of the text, smaller than it and never huge: the same after a theme, a zoom or a change of tab */
	public static void fitLineNumbers(RSyntaxTextArea textArea) {
		org.fife.ui.rtextarea.Gutter gutter = org.fife.ui.rsyntaxtextarea.RSyntaxUtilities.getGutter(textArea);
		if (gutter != null) {
			Font font = textArea.getFont();
			Font numbers = font.deriveFont((float) Math.max(6, Math.min(20, Math.round(font.getSize() * 0.72f))));
			if (!numbers.equals(gutter.getLineNumberFont())) {
				gutter.setLineNumberFont(numbers);
			}
		}
	}

	/**
	 * Changes the styles used by the editor via an XML file specification. This
	 * method is preferred because of its ease and modularity.
	 */
	public static void changeStyleViaThemeXml(RSyntaxTextArea textArea, String themeFilePath) {
		long startTime = System.currentTimeMillis();
		logger.info("changeStyleViaThemeXml -> Starting import from xml file style definition...");
		FileInputStream inputStream = null;
		if (textArea == null) {
			return;
		}
		Font backup = textArea.getFont();
		try {
			Theme theme;
			if (new File(themeFilePath).exists()) {
				inputStream = new FileInputStream(themeFilePath);
				theme = Theme.load(inputStream);
				applyWithFont(theme, textArea, backup);
			} else {
				theme = Theme.load(textArea.getClass().getResourceAsStream(themeFilePath));
				if (theme != null) {
					applyWithFont(theme, textArea, backup);
				}
			}
		} catch (Exception ioe) {
			logger.error(ioe);
			try {
				// fallback case
				Theme theme = Theme.load(textArea.getClass().getResourceAsStream(themeFilePath));
				if (theme != null) {
					theme.apply(textArea);
				}
			} catch (Exception e) {
				logger.error("Xml scheme definition not found at given address (" + themeFilePath + ")", ioe);
			}
		} finally {
			try {
				inputStream.close();
			} catch (Exception e) {}

			restoreFont(textArea, backup);
			fitLineNumbers(textArea); // the theme gives them a size of its own
			textArea.revalidate();
			logger.info("changeStyleViaThemeXml (File) -> Style applied in " + String.valueOf(System.currentTimeMillis() - startTime) + " ms");
		}

	}

	public static String askForStringComboNullable(Component parent, List<String> memorizedWords, String msg, String title) {

		JOptionHelper helper = new JOptionHelper(parent);

		GridBagLayout layout = new GridBagLayout();
		JPanel panel = new JPanel(layout);

		GridBagConstraints gbc1 = new GridBagConstraints();
		gbc1.gridy = 0;
		panel.add(helper.getLabelStyledText(msg), gbc1);

		GridBagConstraints gbc2 = new GridBagConstraints();
		gbc2.fill = GridBagConstraints.HORIZONTAL;
		gbc2.gridy = 1;
		RegexAwareComboBox<String> rCombo = new RegexAwareComboBox<>(new RComboBoxModel<>(), 200, false);
		rCombo.setFont(JOptionHelper.DEFAULT_FONT);
		for (String word : memorizedWords) {
			rCombo.addItem(word);
		}
		panel.add(rCombo, gbc2);
		if(!memorizedWords.isEmpty())
			rCombo.setSelectedIndex(0);

		int choice = JOptionPane.showConfirmDialog(null, panel, "select or type a value", JOptionPane.OK_CANCEL_OPTION);
		String text = UIUtil.getTextComponent(rCombo).getText();

		return choice == JOptionPane.OK_OPTION && !"".equals(text) ? text : null;
	}

	/**
	 * Changes the styles used by the editor via an XML String content
	 * specification. This method is preferred when string is already read from file
	 * and cached in memory, it grants a faster process.
	 */
	public static void changeStyleViaThemeXmlString(RSyntaxTextArea textArea, String sourceRawXml) {
		long startTime = System.currentTimeMillis();
		logger.info("changeStyleViaThemeXmlString -> Starting import from memory cached xml style...");
		InputStream inputStream = null;
		if (textArea == null || sourceRawXml == null || sourceRawXml.equals("")) {
			return;
		}
		Font backup = textArea.getFont();
		try {
			// before the declaration there can be a BOM, which the XML reader would refuse; the themes are UTF-8 whatever the charset in use
			inputStream = new ByteArrayInputStream(sourceRawXml.substring(Math.max(0, sourceRawXml.indexOf('<'))).getBytes(StandardCharsets.UTF_8));
			Theme theme = Theme.load(inputStream);
			applyWithFont(theme, textArea, backup);
		} catch (Exception ioe) {
			logger.error("An error occurred during read, closing streams", ioe);
		} finally {
			try {
				inputStream.close();
			} catch (Exception e) {
			}
			restoreFont(textArea, backup);
			fitLineNumbers(textArea); // the theme gives them a size of its own
			textArea.revalidate();
			logger.info("changeStyleViaThemeXmlString (Cached) -> Style applied in " + String.valueOf(System.currentTimeMillis() - startTime) + " ms");
		}

	}

	/**
	 * Takes the word completion away from a text area that is closed or gets another one. A completion listens to the look and feel
	 * until it is uninstalled: without this the area, its text and its tab stay in memory for the whole session.
	 */
	public static void removeAutoCompletion(RSyntaxTextArea textArea) {
		Object installed = textArea.getClientProperty(AUTO_COMPLETION);
		if (installed instanceof AutoCompletion) {
			((AutoCompletion) installed).uninstall();
		}
		textArea.putClientProperty(AUTO_COMPLETION, null);
	}

	public static boolean addAutoCompletion(RSyntaxTextArea textArea, String wordlistFilePath) {
		if (wordlistFilePath == null || !new File(wordlistFilePath).exists()) {
			logger.warn("File: " + wordlistFilePath + " is null or not existing, cannot add to autocomplete");
			return false;
		}

		File wordlist = new File(wordlistFilePath);
		if (textArea != null && wordlist.exists()) {
			removeAutoCompletion(textArea);
			AutoComplete autoComplete = new AutoComplete(textArea);
			autoComplete.installGrammar(wordlistFilePath);
			textArea.putClientProperty(AUTO_COMPLETION, autoComplete.ac);
			return true;
		} else {
			return false;
		}
	}

	public static boolean addAutoCompletionV2(RSyntaxTextArea textArea, String wordlistFilePath, String secondDictPath) {
		if (wordlistFilePath == null || !new File(wordlistFilePath).exists()) {
			logger.warn("File: " + wordlistFilePath + " is null or not existing, cannot add to autocomplete");
			return false;
		}

		if (!wordlistFilePath.toLowerCase().endsWith(".md")) {
			File rightExt = FileVarious.changeExtension(new File(wordlistFilePath), ".md");
			File destRightEx = FileVarious.uniqueJavaObjFile(new File(GeneralConfig.TEMP_DIRECTORY + rightExt.getName()));
			try {
				FileUtils.copyFile(new File(wordlistFilePath), destRightEx);
				wordlistFilePath = destRightEx.getAbsolutePath();
			} catch (IOException e) {
				logger.error("Error creating a temporary copy of user defined launguage");
			}
		}

		File wordlist = new File(wordlistFilePath);
		try {
			if (textArea != null && wordlist.exists()) {
				AutoComplete autoComplete = new AutoComplete(textArea);
				autoComplete.installGrammar(wordlistFilePath);
				autoComplete.installGrammar(secondDictPath);
				return true;
			} else {
				return false;
			}
		} catch (Exception e) {
			return false;
		}
	}

	/**
	 * Changes the styles used in the editor programmatically.
	 */
	public static void setForeNBack(RSyntaxTextArea textArea, Color backg, Color foregr) {

		SyntaxScheme scheme = textArea.getSyntaxScheme();

		Style style = scheme.getStyle(Token.PREPROCESSOR);
		style.background = backg;
		style.foreground = foregr;

		// Change a few things here and there.
		for (int i = 0; i <= 21; i++) {

			scheme.getStyle(i).background = backg;
			scheme.getStyle(i).foreground = foregr;
		}

		textArea.revalidate();

	}

	/**
	 * Changes the styles used in the editor programmatically.
	 */
	public static void setForeground(RSyntaxTextArea textArea, Color foregr) {

		SyntaxScheme scheme = textArea.getSyntaxScheme();

		Style style = scheme.getStyle(Token.PREPROCESSOR);
		style.foreground = foregr;

		// Change a few things here and there.
		for (int i = 0; i <= 25; i++) {

			scheme.getStyle(i).foreground = foregr;
		}

		textArea.setSyntaxScheme(scheme);
		textArea.revalidate();

	}

	/**
	 * Changes the styles used in the editor programmatically.
	 */
	public static void setBackground(RSyntaxTextArea textArea, Color backg) {

		SyntaxScheme scheme = textArea.getSyntaxScheme();

		textArea.setBackground(backg);

		// Change a few things here and there.
		for (Style currentStyle : scheme.getStyles()) {
			scheme.restoreDefaults(textArea.getFont());
			currentStyle.background = backg;
		}
		textArea.setSyntaxScheme(scheme);
		textArea.setCaretColor(ImageWorkerExtended.getComplimentColor(backg));
		textArea.revalidate();
		textArea.repaint();

	}

	/**
	 * Changes the styles used in the editor programmatically.
	 */
	public static void adaptForegrToBackground(RSyntaxTextArea textArea) {

		SyntaxScheme scheme = textArea.getSyntaxScheme();

		Style style = scheme.getStyle(Token.PREPROCESSOR);
		int lightnessBckgPerc = ImageWorkerExtended.getPercentOfLightness(textArea.getBackground());
		int lightnessForegrPerc = ImageWorkerExtended.getPercentOfLightness(textArea.getForeground());
		if ((Math.abs(lightnessBckgPerc - lightnessForegrPerc) < 30)) {
			if (lightnessBckgPerc < 50) {
				style.foreground = Color.WHITE;
			} else {
				style.foreground = Color.BLACK;
			}
		}

		textArea.revalidate();

	}

	/**
	 * Set the font for all token types.
	 *
	 * @param textArea
	 *            The text area to modify.
	 * @param font
	 *            The font to use.
	 */
	public static void setFont(RSyntaxTextArea textArea, Font font) {
		if (font != null) {
			SyntaxScheme ss = textArea.getSyntaxScheme();
			ss = (SyntaxScheme) ss.clone();
			for (int i = 0; i < ss.getStyleCount(); i++) {
				if (ss.getStyle(i) != null) {
					ss.getStyle(i).font = font;
				}
			}
			textArea.setSyntaxScheme(ss);
			textArea.setFont(font);
		}
	}

	// SPELL CHECKER FUNCTIONS
	private static final java.util.Map<String, SpellDictionary> SPELL_DICT_CACHE = new java.util.HashMap<String, SpellDictionary>();

	/** Loads (once, then cached) the dictionary: .zip = English (Jazzy), anything else = plain UTF-8 word list. */
	private static synchronized SpellDictionary loadSpellDictionary(String dictionaryPath) throws IOException {
		File file = new File(dictionaryPath);
		if (!file.isFile()) {
			file = new File(GeneralConfig.SPELLCHECKER_DICT_FOLDER + GeneralConfig.SPELLCHECKER_DEFAULT_DICT);
		}
		String key = file.getAbsolutePath();
		SpellDictionary dict = SPELL_DICT_CACHE.get(key);
		if (dict != null) {
			return dict;
		}

		if (file.getName().toLowerCase().endsWith(".zip")) {
			try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(file)) {
				SpellDictionaryHashMap map = null;
				for (String entryName : new String[] { "eng_com.dic", "color.dic" }) {
					java.util.zip.ZipEntry entry = zip.getEntry(entryName);
					if (entry == null) {
						continue;
					}
					try (java.io.Reader r = new java.io.InputStreamReader(zip.getInputStream(entry), "UTF-8")) {
						if (map == null) {
							map = new SpellDictionaryHashMap(r);
						} else {
							map.addDictionary(r);
						}
					}
				}
				if (map == null) {
					throw new IOException("No dictionary found in " + file);
				}
				dict = map;
			}
		} else {
			try (java.io.Reader r = new java.io.InputStreamReader(new java.io.FileInputStream(file), "UTF-8")) {
				dict = new ElisionSpellDictionary(r);
			}
		}

		// Only one dictionary stays in RAM (dictionaries must stay within ~2% of the allocated heap)
		SPELL_DICT_CACHE.clear();
		SPELL_DICT_CACHE.put(key, dict);
		return dict;
	}

	public static SpellingParser createSpellingParser(String dictionaryPath, RSyntaxTextArea textArea) throws IOException {

		SpellingParser parser = new ViewportSpellingParser(loadSpellDictionary(dictionaryPath), textArea);

		File userDict = checkUserDirExistance();
		parser.setUserDictionary(userDict);
		logger.info("User dictionary: " + userDict.getAbsolutePath());

		parser.setSquiggleUnderlineColor(spellCheckerUnderlineCol);

		return parser;
	}

	/** Loads the dictionary off the EDT, then adds the parser on the EDT if {@code stillValid} still holds. */
	public static void createNapplySpellingParserAsync(String dictionaryPath, RSyntaxTextArea textArea,
			java.util.function.BooleanSupplier stillValid, java.util.function.Consumer<SpellingParser> onApplied) {

		Thread t = new Thread(() -> {
			try {
				SpellingParser parser = createSpellingParser(dictionaryPath, textArea);
				SwingUtilities.invokeLater(() -> {
					if (stillValid.getAsBoolean()) {
						((ViewportSpellingParser) parser).attach();
						textArea.addParser(parser);
						onApplied.accept(parser);
						logger.info(dictionaryPath + " -> Parser Applied! ");
					}
				});
			} catch (Exception e) {
				logger.error("Error creating spellchecker parser: ", e);
			}
		}, "SpellChecker-loader");
		t.setDaemon(true);
		t.start();
	}

	public static String getDictionaryLanguage(File dict) {
		String n = dict.getName();
		int dot = n.lastIndexOf('.');
		n = dot > 0 ? n.substring(0, dot) : n;
		n = n.replace("_dic", "").replace('_', ' ').trim();
		return n.isEmpty() ? dict.getName() : Character.toUpperCase(n.charAt(0)) + n.substring(1);
	}

	public static void applySpellingParser(String dictionaryPath, RSyntaxTextArea textArea) throws IOException {

		SpellingParser parser = createSpellingParser(dictionaryPath, textArea);
		if (parser != null) {
			SwingUtilities.invokeLater(() -> {
				textArea.addParser(parser);
				logger.info(dictionaryPath + " -> Parser Applied! ");
			});
		}
	}

	public static void applySpellingParser(SpellingParser parser, RSyntaxTextArea textArea) throws IOException {

		if (parser != null) {
			SwingUtilities.invokeLater(() -> {
				textArea.addParser(parser);
				logger.info(parser.getUserDictionary().getAbsolutePath() + " -> Parser applied!");
			});
		}
	}

	public static void removeSpellingParser(SpellingParser parser, RSyntaxTextArea textArea) throws IOException {

		if (parser != null) {
			SwingUtilities.invokeLater(() -> {
				textArea.removeParser(parser);
				logger.info(parser.getUserDictionary().getAbsolutePath() + " -> Parser removed!");
			});
		}
	}

	public static boolean removeOtherParsers(Parser parser, RSyntaxTextArea textArea) {
		boolean removed = false;
		try {
			for (int i = 0; i < textArea.getParserCount(); i++) {
				Parser parserCurr = textArea.getParser(i);
				if (!parserCurr.equals(parser) && !(parserCurr instanceof gui.texteditor.commons.format.DataParser)) {
					textArea.removeParser(parserCurr);
					removed = true;
				}
			}
		} catch (Exception e) {
			logger.error("Error removing parser: ", e);
		}

		return removed;
	}

	public static boolean removeAllParsers(RSyntaxTextArea textArea) {
		boolean removed = false;
		try {
			for (int i = textArea.getParserCount() - 1; i >= 0; i--) {
				if (!(textArea.getParser(i) instanceof gui.texteditor.commons.format.DataParser)) { // not of the spell checker
					textArea.removeParser(textArea.getParser(i));
				}
			}
			removed = true;
		} catch (Exception e) {
			removed = false;
			logger.error("Error removing all parsers: ", e);
		}

		return removed;
	}

	public static File checkUserDirExistance() throws IOException {
		File userDict;
		try {
			userDict = new File(userDictionaryFolder, "spellDict_USER.txt");
			if (!userDict.exists()) {
				userDict.getParentFile().mkdirs(); // else the words added by the user end in a file never read again
				userDict.createNewFile();
			}
		} catch (Exception e) {
			logger.error("Cannot use user defined dictionary for user defined words, I'll use a new temporary file");
			return File.createTempFile(GeneralConfig.APPLICATION_NAME + GeneralConfig.APP_VERSION + "spellDict_USER", ".txt");
		}
		return userDict;
	}

	public static FileNamed[] getSpellCheckerDIctionaries() {
		File[] dictionaries = GeneralConfig.SPELLCHECKER_DICT_FOLER_FILE.listFiles(CustomFileFilters.customTypeFilter(CustomFileFilters.FILE_ONLY));
		if (dictionaries == null) {
			return new FileNamed[0]; // folder missing
		}
		FileNamed[] converted = new FileNamed[dictionaries.length];
		int i = 0;

		for (File currDict : dictionaries) {

			converted[i] = new FileNamed(currDict);
			i++;
		}

		return converted;
	}
}
