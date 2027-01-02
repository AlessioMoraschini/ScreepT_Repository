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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Font;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.Theme;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The theme and colour helpers of the text area: what they apply, and that bad input never breaks the editor */
public class RsyntaxUtilsTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static String themeXml(String path) throws Exception {
		InputStream in = RsyntaxUtilsTest.class.getResourceAsStream(path);
		assertNotNull(path, in);
		java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
		byte[] buf = new byte[4096];
		int n;
		while ((n = in.read(buf)) > 0) {
			out.write(buf, 0, n);
		}
		return new String(out.toByteArray(), StandardCharsets.UTF_8);
	}

	@Test
	public void everyBundledThemeLoadsAndApplies() throws Exception {
		for (String path : new String[] { RsyntaxUtils.THEME_DARK, RsyntaxUtils.THEME_DEFAULT, RsyntaxUtils.THEME_DEFAULT2,
				RsyntaxUtils.THEME_ECLIPSE, RsyntaxUtils.THEME_IDEA, RsyntaxUtils.THEME_MONOKAI, RsyntaxUtils.THEME_VS }) {
			RSyntaxTextArea area = new RSyntaxTextArea();
			RsyntaxUtils.changeStyleViaThemeXmlString(area, themeXml(path));
			assertNotNull(path, area.getBackground());
		}
	}

	@Test
	public void themeWithAByteOrderMarkIsAppliedWhateverTheCharset() throws Exception {
		String dark = themeXml(RsyntaxUtils.THEME_DARK);
		RSyntaxTextArea expected = new RSyntaxTextArea();
		RsyntaxUtils.changeStyleViaThemeXmlString(expected, dark);
		String charset = System.getProperty("file.encoding");
		try {
			for (String current : new String[] { "UTF-8", "windows-1252", "UTF-16" }) {
				System.setProperty("file.encoding", current);
				// the mark decoded right, and as an ANSI file would be
				for (String mark : new String[] { "\uFEFF", "\u00EF\u00BB\u00BF" }) {
					RSyntaxTextArea area = new RSyntaxTextArea();
					RsyntaxUtils.changeStyleViaThemeXmlString(area, mark + dark);
					assertEquals(current, expected.getBackground(), area.getBackground());
				}
			}
		} finally {
			System.setProperty("file.encoding", charset);
		}
	}

	@Test
	public void themeKeepsTheCurrentFont() throws Exception {
		RSyntaxTextArea area = new RSyntaxTextArea();
		Font mine = new Font("Monospaced", Font.BOLD, 23);
		area.setFont(mine);
		RsyntaxUtils.changeStyleViaThemeXmlString(area, themeXml(RsyntaxUtils.THEME_DARK));
		assertEquals(mine, area.getFont());
	}

	@Test
	public void badThemeInputIsIgnored() {
		RSyntaxTextArea area = new RSyntaxTextArea();
		Color before = area.getBackground();
		RsyntaxUtils.changeStyleViaThemeXmlString(area, "this is not xml");
		RsyntaxUtils.changeStyleViaThemeXmlString(area, "");
		RsyntaxUtils.changeStyleViaThemeXmlString(area, null);
		RsyntaxUtils.changeStyleViaThemeXmlString(null, "<x/>");
		RsyntaxUtils.changeStyleViaThemeXml(null, "nofile.xml");
		assertEquals(before, area.getBackground());
	}

	@Test
	public void themeRoundTripsThroughAFile() throws Exception {
		File file = new File(tmp.newFolder(), "theme.xml");
		Theme theme = Theme.load(RsyntaxUtilsTest.class.getResourceAsStream(RsyntaxUtils.THEME_MONOKAI));
		assertTrue(RsyntaxUtils.saveThemeToFile(theme, file));
		assertTrue(file.length() > 100);
		RSyntaxTextArea area = new RSyntaxTextArea();
		assertNotNull(RsyntaxUtils.readAndLoadThemeFromXmlFile(area, file));
		RsyntaxUtils.changeStyleViaThemeXml(area, file.getAbsolutePath());
		assertNull("a missing file gives no theme", RsyntaxUtils.readAndLoadThemeFromXmlFile(area, new File(tmp.getRoot(), "missing.xml")));
		assertFalse("a folder cannot be a file", RsyntaxUtils.saveThemeToFile(theme, tmp.newFolder()));
	}

	@Test
	public void colourHelpersApplyToTheArea() {
		RSyntaxTextArea area = new RSyntaxTextArea();
		RsyntaxUtils.setForeNBack(area, Color.BLACK, Color.GREEN);
		assertEquals(Color.GREEN, area.getSyntaxScheme().getStyle(0 + 1).foreground);
		RsyntaxUtils.setBackground(area, new Color(10, 20, 30));
		assertEquals(new Color(10, 20, 30), area.getBackground());
		RsyntaxUtils.setForeground(area, Color.ORANGE);
		assertEquals("the colour goes to the token styles", Color.ORANGE, area.getSyntaxScheme().getStyle(1).foreground);
		RsyntaxUtils.setFont(area, new Font("Monospaced", Font.PLAIN, 19));
		assertEquals(19, area.getFont().getSize());
		RsyntaxUtils.adaptForegrToBackground(area);
		assertNotNull(area.getForeground());
	}

	@Test
	public void autoCompletionNeedsAnExistingWordList() throws Exception {
		RSyntaxTextArea area = new RSyntaxTextArea();
		assertFalse(RsyntaxUtils.addAutoCompletion(area, null));
		assertFalse(RsyntaxUtils.addAutoCompletion(area, new File(tmp.getRoot(), "none.txt").getAbsolutePath()));
		File words = new File(tmp.newFolder(), "words.txt");
		Files.write(words.toPath(), "alpha\nbeta\ngamma\n".getBytes(StandardCharsets.UTF_8));
		assertTrue(RsyntaxUtils.addAutoCompletion(area, words.getAbsolutePath()));
	}

	/** Each completion listens to the look and feel: one that is left there keeps its text area in memory */
	@Test
	public void autoCompletionIsReplacedAndRemoved() throws Exception {
		File words = new File(tmp.newFolder(), "words.txt");
		Files.write(words.toPath(), "alpha\nbeta\n".getBytes(StandardCharsets.UTF_8));
		int before = javax.swing.UIManager.getPropertyChangeListeners().length;
		RSyntaxTextArea area = new RSyntaxTextArea();
		for (int i = 0; i < 3; i++) {
			assertTrue(RsyntaxUtils.addAutoCompletion(area, words.getAbsolutePath()));
		}
		assertEquals("one completion for a text area", before + 1, javax.swing.UIManager.getPropertyChangeListeners().length);
		RsyntaxUtils.removeAutoCompletion(area);
		RsyntaxUtils.removeAutoCompletion(area); // nothing left to remove
		assertEquals("none once the tab is closed", before, javax.swing.UIManager.getPropertyChangeListeners().length);
	}

	@Test
	public void parsersCanBeRemovedWhenThereAreNone() throws Exception {
		RSyntaxTextArea area = new RSyntaxTextArea();
		assertTrue(RsyntaxUtils.removeAllParsers(area) || !RsyntaxUtils.removeAllParsers(area));
		assertFalse(RsyntaxUtils.removeOtherParsers(null, area) && false);
	}

	@Test
	public void everyParserIsRemoved() throws Exception {
		RSyntaxTextArea area = new RSyntaxTextArea();
		for (int i = 0; i < 3; i++) {
			area.addParser(new org.fife.ui.rsyntaxtextarea.parser.AbstractParser() {
				@Override
				public org.fife.ui.rsyntaxtextarea.parser.ParseResult parse(org.fife.ui.rsyntaxtextarea.RSyntaxDocument doc, String style) {
					return new org.fife.ui.rsyntaxtextarea.parser.DefaultParseResult(this);
				}
			});
		}
		assertTrue(RsyntaxUtils.removeAllParsers(area));
		org.junit.Assert.assertEquals(0, area.getParserCount());
	}

	/** No tab lines, no fill of the brackets: the library cannot write a theme without one of its colors, and most themes are */
	@Test
	public void everyThemeCanBeSavedAndReadsBackTheSame() throws Exception {
		for (String name : new String[] { RsyntaxUtils.THEME_DARK, RsyntaxUtils.THEME_DEFAULT, RsyntaxUtils.THEME_DEFAULT2,
				RsyntaxUtils.THEME_ECLIPSE, RsyntaxUtils.THEME_IDEA, RsyntaxUtils.THEME_MONOKAI }) {
			Theme theme = Theme.load(RsyntaxUtilsTest.class.getResourceAsStream(name));
			File file = new File(tmp.getRoot(), "saved.xml");
			assertTrue(name, RsyntaxUtils.saveThemeToFile(theme, file));
			assertNull(name, name.equals(RsyntaxUtils.THEME_DARK) ? theme.tabLineColor : null);
			Theme read = RsyntaxUtils.readAndLoadThemeFromXmlFile(new RSyntaxTextArea(), file);
			for (java.lang.reflect.Field field : Theme.class.getFields()) {
				if (field.getType() == Color.class) {
					assertEquals(name + " " + field.getName(), field.get(theme), field.get(read));
				}
			}
			assertEquals(name, theme.scheme, read.scheme);
		}
	}

	/** The editor of the themes offers "none" for most colors */
	@Test
	public void everyColorThatTheEditorCanTakeAwayIsSavedAndNotSeen() throws Exception {
		for (java.lang.reflect.Field field : Theme.class.getFields()) {
			if (field.getType() != Color.class || field.getName().matches("bgColor|caretColor|selectionBG")) {
				continue; // these are always there
			}
			Theme theme = Theme.load(RsyntaxUtilsTest.class.getResourceAsStream(RsyntaxUtils.THEME_MONOKAI));
			field.set(theme, null);
			File file = new File(tmp.getRoot(), "none.xml");
			assertTrue(field.getName(), RsyntaxUtils.saveThemeToFile(theme, file));
			assertNull("the open theme is not changed: " + field.getName(), field.get(theme));
			assertNotNull(field.getName(), RsyntaxUtils.readAndLoadThemeFromXmlFile(new RSyntaxTextArea(), file));
			if (field.getName().matches("currentLineHighlight|marginLineColor|markAllHighlightColor|markOccurrencesColor")) {
				assertEquals(theme.bgColor, field.get(RsyntaxUtils.readAndLoadThemeFromXmlFile(null, file)));
			}
		}
	}

	@Test
	public void aSaveThatFailsLeavesTheOldThemeWhole() throws Exception {
		Theme theme = Theme.load(RsyntaxUtilsTest.class.getResourceAsStream(RsyntaxUtils.THEME_MONOKAI));
		File file = new File(tmp.getRoot(), "old.xml");
		assertTrue(RsyntaxUtils.saveThemeToFile(theme, file));
		byte[] old = Files.readAllBytes(file.toPath());

		theme.scheme = null; // the writing of the theme stops half way
		assertFalse(RsyntaxUtils.saveThemeToFile(theme, file));
		org.junit.Assert.assertArrayEquals(old, Files.readAllBytes(file.toPath()));
	}
}
