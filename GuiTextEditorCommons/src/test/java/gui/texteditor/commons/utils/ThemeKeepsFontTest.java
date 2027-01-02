/**
 *
 * =========================================================================================
 *  Copyright (C) 2019-2026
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
import static org.junit.Assert.assertNotEquals;

import java.awt.Font;
import java.util.concurrent.atomic.AtomicInteger;

import org.fife.ui.rsyntaxtextarea.Style;
import org.fife.ui.rsyntaxtextarea.Theme;
import org.fife.ui.rtextarea.RTextScrollPane;
import org.junit.Test;

import gui.texteditor.commons.om.ColumnTextArea;

/** A theme is applied at every change of tab: the font of the editor must not be set again, each time all the lines are measured */
public class ThemeKeepsFontTest {

	private static final String[] THEMES = { "dark", "default", "default-alt", "druid", "eclipse", "idea", "monokai", "vs" };

	private static ColumnTextArea area(Font font) {
		ColumnTextArea area = new ColumnTextArea(false);
		new RTextScrollPane(area);
		area.setFont(font);
		return area;
	}

	@Test
	public void theResultIsTheSameAsSettingTheFontAfterTheTheme() throws Exception {
		for (Font font : new Font[] { new Font(Font.MONOSPACED, Font.PLAIN, 13), new Font(Font.DIALOG, Font.BOLD, 21) }) {
			for (String name : THEMES) {
				String path = "/org/fife/ui/rsyntaxtextarea/themes/" + name + ".xml";
				ColumnTextArea expected = area(font);
				Theme.load(getClass().getResourceAsStream(path)).apply(expected);
				expected.setFont(font);
				ColumnTextArea area = area(font);
				AtomicInteger changes = new AtomicInteger();
				area.addPropertyChangeListener("font", e -> changes.incrementAndGet());

				RsyntaxUtils.changeStyleViaThemeXml(area, path);

				assertEquals(name, 0, changes.get());
				assertEquals(name, font, area.getFont());
				assertEquals(name, expected.getLineHeight(), area.getLineHeight());
				assertEquals(name, expected.getBackground(), area.getBackground());
				for (int i = 0; i < expected.getSyntaxScheme().getStyleCount(); i++) {
					Style a = expected.getSyntaxScheme().getStyle(i);
					Style b = area.getSyntaxScheme().getStyle(i);
					assertEquals(name + " " + i, a == null ? null : a.font, b == null ? null : b.font);
					assertEquals(name + " " + i, a, b);
				}
			}
		}
	}

	@Test
	public void theSpaceBetweenTheLinesIsAppliedWithTheSameFont() {
		int before = ColumnTextArea.INTERLINE;
		try {
			ColumnTextArea area = area(new Font(Font.DIALOG, Font.PLAIN, 14));
			int height = area.getLineHeight();
			ColumnTextArea.INTERLINE = before + 7;
			area.setFont(new Font(Font.DIALOG, Font.PLAIN, 14));
			assertEquals(height + 7, area.getLineHeight());
			area.setTabSize(3);
			assertEquals(3, area.getTabSize());
			assertNotEquals(0, height);
		} finally {
			ColumnTextArea.INTERLINE = before;
		}
	}
}
