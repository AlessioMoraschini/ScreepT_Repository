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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;

import org.ini4j.Wini;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import resources.GeneralConfig;

/** ScreepT writes single options in the ini of the launcher: the others, the jar to start above all, must stay */
public class LauncherIniOptionsTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private String before;
	private File ini;

	@Before
	public void useATemporaryIni() throws Exception {
		before = GeneralConfig.DEFAULT_LAUNCHER_INI_PATH;
		ini = new File(tmp.getRoot(), "LAUNCHER.ini");
		GeneralConfig.DEFAULT_LAUNCHER_INI_PATH = ini.getPath();
	}

	@After
	public void putBack() {
		GeneralConfig.DEFAULT_LAUNCHER_INI_PATH = before;
	}

	@Test
	public void oneOptionIsWrittenAndTheOthersStay() throws Exception {
		Files.write(ini.toPath(), "[OTHER]\njarToLaunch = ScreepT_9.9.9.jar\npath = C:\\Java 8\\bin\n".getBytes("UTF-8"));
		assertEquals("no option yet", "", LauncherIniOptions.getMemoryArgs());
		assertFalse(LauncherIniOptions.isLauncherHidden());

		assertTrue(LauncherIniOptions.setMemoryArgs("-Xmx2048m -Xms512m"));
		assertTrue(LauncherIniOptions.setLauncherHidden(true));
		assertTrue(LauncherIniOptions.setShowLauncherOnce(true));

		assertEquals("-Xmx2048m -Xms512m", LauncherIniOptions.getMemoryArgs());
		assertTrue(LauncherIniOptions.isLauncherHidden());
		Wini read = new Wini(ini);
		assertEquals("ScreepT_9.9.9.jar", read.get("OTHER", "jarToLaunch"));
		assertEquals("C:\\Java 8\\bin", read.get("OTHER", "path"));
		assertEquals("nothing left beside", 1, tmp.getRoot().list().length);
	}

	@Test
	public void withoutTheFileNothingIsInvented() {
		assertNull(LauncherIniOptions.isLauncherHidden());
		assertNull(LauncherIniOptions.getMemoryArgs());
		assertFalse(LauncherIniOptions.setMemoryArgs("-Xmx1g"));
		assertFalse(LauncherIniOptions.setLauncherHidden(true));
		assertFalse("the launcher creates it, complete", ini.exists());
	}

	@Test
	public void aFileThatCannotBeWrittenIsToldAndStays() throws Exception {
		byte[] content = "[OTHER]\njarToLaunch = a.jar\n".getBytes("UTF-8");
		Files.write(ini.toPath(), content);
		assertTrue(ini.setWritable(false));
		try {
			assertFalse(LauncherIniOptions.setMemoryArgs("-Xmx1g"));
			org.junit.Assert.assertArrayEquals(content, Files.readAllBytes(ini.toPath()));
		} finally {
			ini.setWritable(true);
		}
	}
}
