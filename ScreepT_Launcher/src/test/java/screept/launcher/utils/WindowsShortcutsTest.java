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
package screept.launcher.utils;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import os.commons.utils.SysUtils;
import screept.launcher.utils.DesktopIntegration.Item;
import screept.launcher.utils.WindowsShortcuts.State;

/** Real shortcuts, in temporary folders only: the desktop and the Start menu of the user are never touched */
public class WindowsShortcutsTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void theCopyStartedByAShortcutIsRecognized() {
		String cmd = "C:\\Windows\\System32\\cmd.exe";
		assertEquals("C:\\My apps\\ScreepT", WindowsShortcuts.startedCopy(cmd, "/c \"\"C:\\My apps\\ScreepT\\ScreepT.bat\"\"", ""));
		assertEquals("D:\\a", WindowsShortcuts.startedCopy("D:\\a\\ScreepT_64.exe", "", ""));
		assertEquals("\\\\nas\\apps", WindowsShortcuts.startedCopy("\\\\nas\\apps\\screept.EXE", "", ""));
		assertEquals("C:\\s", WindowsShortcuts.startedCopy("C:\\java\\javaw.exe", "-jar C:\\s\\Application\\ScreepT_Launcher.jar", ""));
		assertEquals("C:\\s", WindowsShortcuts.startedCopy("C:\\java\\javaw.exe", "-jar ScreepT_Launcher.jar", "C:\\s\\Application"));
		assertNull(WindowsShortcuts.startedCopy("C:\\ScreepT\\notes.txt", "", "C:\\ScreepT"));
		assertNull(WindowsShortcuts.startedCopy("C:\\x\\NotScreepT.exe", "", ""));
		assertNull(WindowsShortcuts.startedCopy("C:\\x\\ScreepT.exe.txt", "", ""));
	}

	@Test
	public void oneShortcutForEachPlaceWhateverTheCopies() throws Exception {
		Assume.assumeTrue(SysUtils.getOsInfoLazy().isWindows());
		File desktop = tmp.newFolder("Desktop d'\u00e8");
		File programs = tmp.newFolder("Programs");
		File startup = new File(programs, "Startup");
		File group = new File(programs, "Tools");
		assertTrue(startup.mkdir() && group.mkdir());
		WindowsShortcuts first = copy("first l\u2019uno", "ScreepT.bat", desktop, programs, startup);
		WindowsShortcuts second = copy("second", "ScreepT.exe", desktop, programs, startup);

		assertEquals(State.MISSING, first.find().state(Item.DESKTOP_ICON));
		first.create(Item.DESKTOP_ICON);
		first.create(Item.PANEL);
		// the automatic start, one renamed and moved by the user, and a file that is not ours
		File link = new File(programs, "ScreepT.lnk");
		Files.copy(link.toPath(), new File(startup, "ScreepT.lnk").toPath());
		Files.copy(link.toPath(), new File(group, "Old one.lnk").toPath());
		Files.write(new File(programs, "ScreepT notes.txt").toPath(), new byte[1]);

		assertEquals(State.THIS_COPY, first.find().state(Item.DESKTOP_ICON));
		assertEquals(State.THIS_COPY, first.find().state(Item.PANEL));
		assertEquals(State.OTHER_COPY, second.find().state(Item.PANEL));
		assertEquals(new File(tmp.getRoot(), "first l\u2019uno").getCanonicalPath(), second.find().others(Item.PANEL));

		second.create(Item.PANEL);
		assertEquals(State.THIS_COPY, second.find().state(Item.PANEL));
		assertEquals("the desktop is another place", State.THIS_COPY, first.find().state(Item.DESKTOP_ICON));
		assertArrayEquals("the renamed one went", new String[0], group.list());
		assertArrayEquals("the automatic start stays", new String[] { "ScreepT.lnk" }, startup.list());

		first.remove(Item.PANEL);
		assertTrue("a copy removes only its own", link.isFile());
		second.remove(Item.PANEL);
		assertEquals(State.MISSING, first.find().state(Item.PANEL));
		assertTrue(new File(programs, "ScreepT notes.txt").isFile());
	}

	private WindowsShortcuts copy(String name, String starter, File desktop, File programs, File startup) throws Exception {
		File file = new File(tmp.newFolder(name), starter);
		assertTrue(file.createNewFile());
		return new WindowsShortcuts(file.getCanonicalFile(), expression(desktop), expression(programs), expression(startup));
	}

	private static String expression(File folder) throws Exception {
		return "'" + folder.getCanonicalPath().replace("'", "''") + "'";
	}
}
