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
package gui.texteditor.commons;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.lang.reflect.Field;

import javax.swing.SwingUtilities;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.Style;
import org.fife.ui.rsyntaxtextarea.SyntaxScheme;
import org.fife.ui.rsyntaxtextarea.Theme;
import org.fife.ui.rsyntaxtextarea.TokenTypes;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import gui.texteditor.commons.utils.RsyntaxUtils;
import various.common.light.gui.dialogs.color.ColorSelector;
import various.common.light.gui.dialogs.font.om.FontType;

/** The colour selectors of the theme editor: what they are made of, and that each one changes the right part of the text area */
public class TokensStyleHelpTest {

	private static final Color BACK = new Color(250, 240, 230);
	private static final int FIRST_TOKEN = TokensStyleHelp.otherSchemesProperties + TokensStyleHelp.secondaryLanguages;

	private RSyntaxTextArea area;
	private Theme theme;
	private ColorSelector[] selectors;

	@Before
	public void setUp() throws Exception {
		Assume.assumeFalse("needs a display server (windows are never shown)", GraphicsEnvironment.isHeadless());
		area = new RSyntaxTextArea();
		theme = Theme.load(TokensStyleHelpTest.class.getResourceAsStream(RsyntaxUtils.THEME_DARK));
		theme.apply(area);
		selectors = build(theme, area);
	}

	/** The selectors queue work on the event thread (never needed here): let it drain before touching anything */
	private static ColorSelector[] build(Theme theme, RSyntaxTextArea area) throws Exception {
		final ColorSelector[][] holder = new ColorSelector[1][];
		SwingUtilities.invokeAndWait(() -> holder[0] = TokensStyleHelp.getColorSelectors(theme, area, BACK));
		SwingUtilities.invokeAndWait(() -> { });
		return holder[0];
	}

	private ColorSelector byLabel(String label) {
		for (ColorSelector selector : selectors) {
			if (label.equals(selector.elementOm.elementLabel)) {
				return selector;
			}
		}
		throw new AssertionError("no selector " + label);
	}

	private static String[] tokenNames() {
		Field[] fields = TokenTypes.class.getFields();
		String[] names = new String[TokenTypes.DEFAULT_NUM_TOKEN_TYPES];
		for (int i = 0; i < names.length; i++) {
			names[i] = fields[i].getName();
		}
		return names;
	}

	@Test
	public void oneSelectorForEveryEditableThing() {
		assertEquals(TokenTypes.DEFAULT_NUM_TOKEN_TYPES + 8, TokensStyleHelp.schemeTokensNumber);
		assertEquals(TokensStyleHelp.schemeTokensNumber, selectors.length);
		for (int i = 0; i < selectors.length; i++) {
			assertNotNull("selector " + i, selectors[i]);
			assertEquals("same background everywhere", BACK, selectors[i].getBackground());
			assertNotNull(selectors[i].onValueChange);
		}
	}

	@Test
	public void leadingSelectorsAreSelectionHighlightBackgroundCaretAndTabLine() {
		String[] expected = { "SELECTION", "Line highlight Background", "Main background", "Caret Color", "TabLine Color",
				"SECONDARY_LANGUAGE_#0", "SECONDARY_LANGUAGE_#1", "SECONDARY_LANGUAGE_#2" };
		for (int i = 0; i < expected.length; i++) {
			assertEquals(expected[i], selectors[i].elementOm.elementLabel);
		}
		assertEquals(theme.selectionBG, selectors[0].elementOm.background);
		assertEquals(theme.currentLineHighlight, selectors[1].elementOm.background);
		assertEquals(theme.bgColor, selectors[2].elementOm.background);
		assertEquals(theme.caretColor, selectors[3].elementOm.foreground);
		assertTrue("selection is opaque when the theme has a selection background", selectors[0].isOpaqueBackground());
		assertTrue(selectors[1].isOpaqueBackground());
		assertFalse("the caret has no background", selectors[3].isOpaqueBackground());
	}

	@Test
	public void secondaryLanguageSelectorsStartFromTheThemeColors() {
		for (int i = 0; i < TokensStyleHelp.secondaryLanguages; i++) {
			Color expected = i < theme.secondaryLanguages.length ? theme.secondaryLanguages[i] : null;
			assertEquals(expected, byLabel("SECONDARY_LANGUAGE_#" + i).elementOm.background);
		}
	}

	@Test
	public void missingSecondaryLanguagesGiveEmptySelectors() throws Exception {
		theme.secondaryLanguages = new Color[] { Color.CYAN };
		ColorSelector[] built = build(theme, area);

		assertEquals(Color.CYAN, built[5].elementOm.background);
		assertNull(built[6].elementOm.background);
		assertNull(built[7].elementOm.background);
	}

	@Test
	public void tokenSelectorsMirrorTheSchemeStyleByStyle() {
		String[] names = tokenNames();
		SyntaxScheme scheme = area.getSyntaxScheme();
		for (int token = 0; token < names.length; token++) {
			ColorSelector selector = selectors[FIRST_TOKEN + token];
			Style style = scheme.getStyle(token);
			assertEquals(names[token], selector.elementOm.elementLabel);
			assertEquals(names[token], style.foreground, selector.elementOm.foreground);
			assertEquals(names[token], style.background, selector.elementOm.background);
			assertEquals(names[token], style.background != null, selector.isOpaqueBackground());
			assertEquals(names[token], FontType.fromFont(style.font), selector.fontType);
		}
	}

	@Test
	public void tokenNamesAreTheSameAsTheirStyleIndex() throws Exception {
		String[] names = tokenNames();
		for (int token = 0; token < names.length; token++) {
			assertEquals(names[token], token, TokensStyleHelp.getTokenIndexByName(names[token]));
		}
	}

	@Test
	public void tokenIndexByNameKnowsTheTokensAndFallsBackToZero() throws Exception {
		assertEquals(TokenTypes.RESERVED_WORD, TokensStyleHelp.getTokenIndexByName("RESERVED_WORD"));
		assertEquals(TokenTypes.COMMENT_EOL, TokensStyleHelp.getTokenIndexByName("COMMENT_EOL"));
		assertEquals(TokenTypes.ERROR_CHAR, TokensStyleHelp.getTokenIndexByName("ERROR_CHAR"));
		assertEquals(TokenTypes.NULL, TokensStyleHelp.getTokenIndexByName("NULL"));
		assertEquals("unknown name", 0, TokensStyleHelp.getTokenIndexByName("NOT_A_TOKEN"));
		assertEquals("case matters", 0, TokensStyleHelp.getTokenIndexByName("reserved_word"));
		assertEquals(0, TokensStyleHelp.getTokenIndexByName(""));
		assertEquals(TokenTypes.DEFAULT_NUM_TOKEN_TYPES, TokensStyleHelp.getTokenIndexByName("DEFAULT_NUM_TOKEN_TYPES"));
	}

	@Test
	public void changingATokenSelectorStylesThatTokenOnly() {
		ColorSelector selector = byLabel("RESERVED_WORD");
		Style other = area.getSyntaxScheme().getStyle(TokenTypes.COMMENT_EOL);
		Color otherForeground = other.foreground;
		selector.elementOm.foreground = Color.RED;
		selector.elementOm.background = Color.BLUE;
		selector.opaqueBackground = Boolean.TRUE;
		selector.fontType = FontType.Bold;

		selector.onValueChange.run();

		Style style = area.getSyntaxScheme().getStyle(TokenTypes.RESERVED_WORD);
		assertEquals(Color.RED, style.foreground);
		assertEquals(Color.BLUE, style.background);
		assertEquals(Font.BOLD, style.font.getStyle());
		assertEquals("another token is not touched", otherForeground, other.foreground);
	}

	@Test
	public void transparentTokenBackgroundIsRemoved() {
		ColorSelector selector = byLabel("COMMENT_EOL");
		area.getSyntaxScheme().getStyle(TokenTypes.COMMENT_EOL).font = area.getFont();
		selector.elementOm.background = Color.GREEN;
		selector.opaqueBackground = Boolean.TRUE;
		selector.onValueChange.run();
		assertEquals(Color.GREEN, area.getSyntaxScheme().getStyle(TokenTypes.COMMENT_EOL).background);

		selector.opaqueBackground = Boolean.FALSE;
		selector.fontType = FontType.Italic;
		selector.onValueChange.run();

		Style style = area.getSyntaxScheme().getStyle(TokenTypes.COMMENT_EOL);
		assertNull(style.background);
		assertEquals(Font.ITALIC, style.font.getStyle());
	}

	@Test
	public void fontTypeIsAppliedAlsoToStylesWithoutFont() {
		ColorSelector selector = byLabel("COMMENT_EOL");
		Style style = area.getSyntaxScheme().getStyle(TokenTypes.COMMENT_EOL);
		style.font = null;
		selector.fontType = FontType.Bold;

		selector.onValueChange.run();

		assertNotNull(style.font);
		assertEquals(Font.BOLD, style.font.getStyle());
	}

	@Test
	public void tokenChangeKeepsTheMargin() {
		Insets margin = new Insets(7, 8, 9, 10);
		area.setMargin(margin);

		byLabel("IDENTIFIER").onValueChange.run();

		assertEquals(margin, area.getMargin());
	}

	@Test
	public void selectionSelectorChangesTheSelectionBackground() {
		ColorSelector selector = byLabel("SELECTION");
		SyntaxScheme scheme = area.getSyntaxScheme();
		selector.elementOm.background = Color.ORANGE;
		selector.opaqueBackground = Boolean.TRUE;

		selector.onValueChange.run();

		assertEquals(Color.ORANGE, theme.selectionBG);
		assertEquals(Color.ORANGE, area.getSelectionColor());
		assertSame("the syntax scheme survives the theme re-apply", scheme, area.getSyntaxScheme());
	}

	@Test
	public void transparentSelectionFallsBackToTheMainBackground() {
		ColorSelector selector = byLabel("SELECTION");
		selector.elementOm.background = Color.ORANGE;
		selector.opaqueBackground = Boolean.FALSE;

		selector.onValueChange.run();

		assertEquals(theme.bgColor, theme.selectionBG);
		assertEquals(theme.bgColor, area.getSelectionColor());
	}

	@Test
	public void lineHighlightSelectorChangesTheCurrentLineColor() {
		ColorSelector selector = byLabel("Line highlight Background");
		selector.elementOm.background = new Color(1, 2, 3);

		selector.onValueChange.run();

		assertEquals(new Color(1, 2, 3), theme.currentLineHighlight);
		assertEquals(new Color(1, 2, 3), area.getCurrentLineHighlightColor());
	}

	@Test
	public void mainBackgroundSelectorChangesTheTextAreaBackground() {
		ColorSelector selector = byLabel("Main background");
		selector.elementOm.background = new Color(10, 20, 30);

		selector.onValueChange.run();

		assertEquals(new Color(10, 20, 30), theme.bgColor);
		assertEquals(new Color(10, 20, 30), area.getBackground());
	}

	@Test
	public void tabLineSelectorChangesTheTabLineColor() {
		ColorSelector selector = byLabel("TabLine Color");
		selector.elementOm.background = new Color(40, 50, 60);

		selector.onValueChange.run();

		assertEquals(new Color(40, 50, 60), theme.tabLineColor);
		assertEquals(new Color(40, 50, 60), area.getTabLineColor());
	}

	@Test
	public void caretSelectorChangesTheCaretColor() {
		ColorSelector selector = byLabel("Caret Color");
		selector.elementOm.foreground = Color.MAGENTA;

		selector.onValueChange.run();

		assertEquals(Color.MAGENTA, theme.caretColor);
		assertEquals(Color.MAGENTA, area.getCaretColor());
	}

	@Test
	public void secondaryLanguageSelectorsChangeTheirOwnBackgroundOnly() {
		for (int j = 0; j < TokensStyleHelp.secondaryLanguages; j++) {
			ColorSelector selector = byLabel("SECONDARY_LANGUAGE_#" + j);
			Color color = new Color(100 + j, 110 + j, 120 + j);
			selector.elementOm.background = color;

			selector.onValueChange.run();

			assertEquals(color, theme.secondaryLanguages[j]);
			assertEquals(color, area.getSecondaryLanguageBackground(j + 1));
		}
		assertEquals(new Color(100, 110, 120), area.getSecondaryLanguageBackground(1));
	}

	@Test
	public void selectorsWorkOnAThemeBuiltFromAPlainTextArea() throws Exception {
		RSyntaxTextArea plain = new RSyntaxTextArea();
		Theme plainTheme = new Theme(plain);
		ColorSelector[] built = build(plainTheme, plain);

		assertEquals(TokensStyleHelp.schemeTokensNumber, built.length);
		assertEquals(plainTheme.bgColor, built[2].elementOm.background);

		built[3].elementOm.foreground = Color.PINK;
		built[3].onValueChange.run();
		assertEquals(Color.PINK, plain.getCaretColor());
	}

	@Test
	public void secondaryLanguageChangeOutOfThemeRangeDoesNotBreakTheEditor() throws Exception {
		theme.secondaryLanguages = new Color[] { Color.CYAN };
		ColorSelector[] built = build(theme, area);
		built[7].elementOm.background = Color.YELLOW;

		// index 2 does not exist in the theme: the failure is logged, never thrown
		built[7].onValueChange.run();

		assertEquals(Color.CYAN, theme.secondaryLanguages[0]);
	}
}
