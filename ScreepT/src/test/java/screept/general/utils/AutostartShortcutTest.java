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
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.Test;

public class AutostartShortcutTest {

	@Test
	public void linuxEntryIsInTheUserConfig() {
		File entry = AutostartShortcut.unixEntry(false);
		assertEquals("screept.desktop", entry.getName());
		assertEquals("autostart", entry.getParentFile().getName());
	}

	@Test
	public void macEntryIsALaunchAgentOfTheUser() {
		File entry = AutostartShortcut.unixEntry(true);
		assertTrue(entry.getPath().replace('\\', '/').endsWith("Library/LaunchAgents/com.am-design-development.screept.plist"));
	}

	@Test
	public void desktopEntryRunsTheStarterThroughShAndQuotesIt() {
		String entry = AutostartShortcut.desktopEntry(new File("/opt/my app/$x/ScreepT.sh"));
		assertTrue(entry.startsWith("[Desktop Entry]\n"));
		assertTrue(entry.contains("Exec=sh \""));
		assertTrue("the dollar is escaped", entry.contains("\\$x"));
		assertTrue(entry.contains("my app"));
		assertTrue(entry.contains("Terminal=false"));
		assertTrue(entry.contains("X-GNOME-Autostart-enabled=true"));
	}

	@Test
	public void launchAgentStartsTheStarterAtLoadAndEscapesXml() {
		String plist = AutostartShortcut.launchAgent(new File("/Apps/R&D <x>/ScreepT.sh"));
		assertTrue(plist.contains("<key>RunAtLoad</key>\n\t<true/>"));
		assertTrue(plist.contains("<string>/bin/sh</string>"));
		assertTrue(plist.contains("R&amp;D &lt;x&gt;"));
	}
}
