package mainlauncher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import resources.GeneralConfig;
import screept.launcher.utils.IniFileManager;

public class ExistingStarterReuseTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private String pluginsBefore;
	private String iniBefore;
	private IniFileManager managerBefore;

	@Before
	public void useTemporaryPlugins() {
		pluginsBefore = GeneralConfig.EXTERNAL_PLUGINS;
		iniBefore = ScreepTLauncher.DEFAULT_INI_PATH;
		managerBefore = ScreepTLauncher.iniFileManager;
		GeneralConfig.EXTERNAL_PLUGINS = folder.getRoot().getPath() + "/";
		ScreepTLauncher.DEFAULT_INI_PATH = "missing.ini";
		ScreepTLauncher.iniFileManager = new IniFileManager("missing.ini");
	}

	@After
	public void restore() {
		GeneralConfig.EXTERNAL_PLUGINS = pluginsBefore;
		ScreepTLauncher.DEFAULT_INI_PATH = iniBefore;
		ScreepTLauncher.iniFileManager = managerBefore;
	}

	@Test
	public void aNewPluginFolderMakesTheStarterOutdated() {
		String before = ExistingStarterReuse.signature();
		assertEquals("nothing changed: the starter is reused", before, ExistingStarterReuse.signature());
		assertTrue(new File(folder.getRoot(), "NEW_PLUGIN").mkdir());
		assertNotEquals(before, ExistingStarterReuse.signature());
	}

	@Test
	public void theClasspathSeesAPluginInstalledAfterTheLauncherStarted() {
		assertFalse(GeneralConfig.getMainClasspath().contains("NEW_PLUGIN"));
		assertTrue(new File(folder.getRoot(), "NEW_PLUGIN").mkdir());
		assertTrue(GeneralConfig.getMainClasspath().contains("NEW_PLUGIN/*"));
	}
}
