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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.awt.GraphicsEnvironment;

import javax.swing.JComboBox;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.texteditor.commons.SchemeManagerGui;
import gui.texteditor.commons.om.themes.Themes;
import gui.texteditor.commons.om.themes.ThemesWrapper;
import maingUI.MainGUI;
import resources.GeneralConfig;
import screept.gui.GuiTestSupport;
import screept.gui.GuiTestSupport.Fixture;
import screept.gui.panels.TextEditor;

/** Opening and closing the theme editor only to look does not change the theme of the editor (it became the first of the list) */
public class ThemeEditorOpeningTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();
	private Fixture fixture;
	private TextEditor editor;
	private TextEditor before;

	@Before
	public void open() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		fixture = GuiTestSupport.open(tmp.newFolder());
		before = MainGUI.textEditorPanel;
		editor = GuiTestSupport.edt(() -> new TextEditor(fixture.app, fixture.conf));
		MainGUI.textEditorPanel = editor;
		GuiTestSupport.flushEdt();
	}

	@After
	public void close() throws Exception {
		if (fixture != null) {
			MainGUI.textEditorPanel = before;
			fixture.close();
		}
	}

	private String themeAfterALook(String path, String chosen) throws Exception {
		SchemeManagerGui window = GuiTestSupport.edt(() -> {
			editor.subHeaderPanel.comboStylesScheme.setSelectedItem(ThemesWrapper.getFromListByPath(path, editor.subHeaderPanel.themeList));
			return fixture.app.windowCreator.newSchemeManager();
		});
		GuiTestSupport.flushEdt();
		return GuiTestSupport.edt(() -> {
			JComboBox<?> schemes = (JComboBox<?>) GuiTestSupport.get(window, "comboScheme");
			for (int i = 0; chosen != null && i < schemes.getItemCount(); i++) {
				if (String.valueOf(schemes.getItemAt(i)).endsWith(chosen)) {
					schemes.setSelectedIndex(i);
				}
			}
			GuiTestSupport.set(window, "singletonInstance", null); // as its closing does
			window.getCloseAction().run();
			window.dispose();
			return ((ThemesWrapper) editor.subHeaderPanel.comboStylesScheme.getSelectedItem()).name;
		});
	}

	@Test
	public void lookingDoesNotChangeTheTheme() throws Exception {
		assertEquals("monokai.xml", themeAfterALook(Themes.MONOKAI.defaultPath, null));
		assertEquals("ScrYpT_Orange.xml", themeAfterALook(GeneralConfig.THEMES_FOLDER_CUSTOM + "ScrYpT_Orange.xml", null));
		assertEquals("NO_STYLE", themeAfterALook(Themes.NONE.defaultPath, null));
	}

	@Test
	public void theThemeChosenInItIsApplied() throws Exception {
		assertEquals("idea.xml", themeAfterALook(Themes.MONOKAI.defaultPath, "idea.xml"));
	}

	@Test
	public void theTextsKeptInMemoryAreTheOnesOfTheirOwnFile() {
		assertNotNull(GeneralConfig.cachedThemeContent("dark.xml", Themes.DARK.defaultPath));
		assertEquals(null, GeneralConfig.cachedThemeContent("dark.xml", GeneralConfig.THEMES_FOLDER_CUSTOM + "dark.xml"));
	}
}
