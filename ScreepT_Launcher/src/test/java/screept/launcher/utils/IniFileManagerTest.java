package screept.launcher.utils;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import java.io.File;
import java.nio.file.Files;

import org.ini4j.Wini;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class IniFileManagerTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** Cut by a full disk or a crash it has no "jarToLaunch" any more, and ScreepT does not start */
	@Test
	public void theSettingsOfTheLauncherAreReplacedNotWrittenInPlace() throws Exception {
		File ini = tmp.newFile("Launcher_Configuration.ini"), link = new File(tmp.getRoot(), "link"); // the link changes too when the file is written in place
		Files.write(ini.toPath(), "[JVM_OPTIONS]\nmemoryArgs=-Xmx1g -Xms128m\n[APPLICATION_OPTIONS]\njarToLaunch=ScreepT_mine.jar\n".getBytes("UTF-8"));
		Files.createLink(link.toPath(), ini.toPath());
		byte[] before = Files.readAllBytes(link.toPath());

		new IniFileManager(ini.getPath()).initFromINIFile(); // the first start writes the new defaults

		assertEquals("true", new Wini(ini).get(IniFileManager.INI_JVM_OPT, "memoryDefaultMigrated"));
		assertEquals("ScreepT_mine.jar", new Wini(ini).get(IniFileManager.INI_APP_OPT, "jarToLaunch"));
		assertArrayEquals(before, Files.readAllBytes(link.toPath()));
	}

	/** At the first start after an update that was cut */
	@Test
	public void theJarToLaunchChangesAlone() throws Exception {
		File ini = tmp.newFile("cut.ini");
		Files.write(ini.toPath(), "[APPLICATION_OPTIONS]\njarToLaunch = ScreepT_0.9.136.jar\nscaleGuiPerc = 110\n".getBytes("UTF-8"));
		IniFileManager manager = new IniFileManager(ini.getPath());
		manager.setConfiguredJar("ScreepT_0.9.137.jar");
		assertEquals("ScreepT_0.9.137.jar", manager.configuredJar());
		assertEquals("110", new Wini(ini).get(IniFileManager.INI_APP_OPT, "scaleGuiPerc"));
	}
}
