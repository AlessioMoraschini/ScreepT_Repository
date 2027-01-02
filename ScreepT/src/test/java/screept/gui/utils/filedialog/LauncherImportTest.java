package screept.gui.utils.filedialog;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.lang.reflect.Method;
import java.nio.file.Files;

import org.ini4j.Wini;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import resources.GeneralConfig;

/** "Import the configuration of another installation", the part of the launcher: whole, on two folders */
public class LauncherImportTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** The usual import, a new version that takes the options of the old one: it must go on starting its own jar */
	@Test
	public void theJarToStartStaysTheOneOfThisInstallation() throws Exception {
		File mine = launcherIni("new", "ScreepT_new.jar", "-Xmx1g"), old = launcherIni("old", "ScreepT_old.jar", "-Xmx3g");
		String before = GeneralConfig.DEFAULT_LAUNCHER_INI_PATH;
		GeneralConfig.DEFAULT_LAUNCHER_INI_PATH = mine.getPath();
		try {
			Method work = INIfileChoosER.class.getDeclaredMethod("importLauncherConfiguration", File.class);
			work.setAccessible(true);
			work.invoke(null, old.getParentFile().getParentFile());
		} finally {
			GeneralConfig.DEFAULT_LAUNCHER_INI_PATH = before;
		}
		assertEquals("-Xmx3g", new Wini(mine).get("JVM_OPTIONS", "memoryArgs"));
		assertEquals("ScreepT_new.jar", new Wini(mine).get("APPLICATION_OPTIONS", "jarToLaunch"));
	}

	/** The copy of an earlier import, or the one the user saved: nobody asked whether to replace it */
	@Test
	public void theImportedConfigurationGoesBesideTheSavedOneWithItsName() throws Exception {
		File saved = tmp.newFolder("INI_FILES"), other = new File(tmp.newFolder("other"), "CONFIG.ini");
		Files.write(new File(saved, "CONFIG.ini").toPath(), "mine".getBytes("UTF-8"));
		Files.write(other.toPath(), "other".getBytes("UTF-8"));
		String before = GeneralConfig.DEFAULT_INI_FOLDER;
		GeneralConfig.DEFAULT_INI_FOLDER = saved.getPath() + "/";
		try {
			INIfileChoosER.keepCopy(other);
		} finally {
			GeneralConfig.DEFAULT_INI_FOLDER = before;
		}
		assertEquals("mine", new String(Files.readAllBytes(new File(saved, "CONFIG.ini").toPath()), "UTF-8"));
		assertEquals("other", new String(Files.readAllBytes(new File(saved, "CONFIG(1).ini").toPath()), "UTF-8"));
	}

	private File launcherIni(String installation, String jar, String memory) throws Exception {
		File ini = new File(tmp.newFolder(installation, "LAUNCHER"), "Launcher_Configuration.ini");
		Files.write(ini.toPath(), ("[JVM_OPTIONS]\nmemoryArgs=" + memory + "\n[APPLICATION_OPTIONS]\njarToLaunch=" + jar + "\n").getBytes("UTF-8"));
		return ini;
	}
}
