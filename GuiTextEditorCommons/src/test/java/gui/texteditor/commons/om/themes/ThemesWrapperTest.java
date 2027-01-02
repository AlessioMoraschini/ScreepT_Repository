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
package gui.texteditor.commons.om.themes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.io.File;
import java.util.Vector;

import org.junit.Test;

/** The theme saved in the configuration is found again: relative or absolute path, and after ScreepT is moved (another folder, another drive letter) */
public class ThemesWrapperTest {

	private static Vector<ThemesWrapper> themes() {
		Vector<ThemesWrapper> themes = new Vector<ThemesWrapper>();
		themes.add(new ThemesWrapper(new File("Resources/themes/custom/Mine.xml").getAbsolutePath()));
		themes.add(new ThemesWrapper(new File("Resources/themes/custom/dark.xml").getAbsolutePath()));
		themes.add(new ThemesWrapper("Resources/themes/default/screept-dark.xml"));
		themes.add(new ThemesWrapper("Resources/themes/default/dark.xml"));
		themes.add(new ThemesWrapper(Themes.NONE));
		return themes;
	}

	private static String find(String path) {
		ThemesWrapper found = ThemesWrapper.getFromListByPath(path, themes());
		assertNotNull(found);
		return new File(found.path).getParentFile() == null ? found.path : new File(found.path).getParentFile().getName() + "/" + found.name;
	}

	@Test
	public void relativeAndAbsolutePathsAreTheSameTheme() {
		assertEquals("default/dark.xml", find("Resources/themes/default/dark.xml"));
		assertEquals("default/dark.xml", find(new File("Resources/themes/default/dark.xml").getAbsolutePath()));
		assertEquals("custom/Mine.xml", find("Resources/themes/custom/Mine.xml"));
	}

	@Test
	public void theThemeIsKeptWhenTheInstallationIsMoved() {
		assertEquals("custom/Mine.xml", find("E:/usb/ScreepT/Application/Resources/themes/custom/Mine.xml"));
		assertEquals("custom/dark.xml", find("/media/usb/ScreepT/Application/Resources/themes/custom/dark.xml"));
		assertEquals("default/dark.xml", find("/media/usb/ScreepT/Application/Resources/themes/default/dark.xml"));
	}

	@Test
	public void noThemeOrAnUnknownOneIsNoStyle() {
		assertEquals("NO_STYLE", find("NO_STYLE"));
		assertEquals("NO_STYLE", find("Resources/themes/custom/deleted.xml"));
		assertEquals("NO_STYLE", find(null));
	}
}
