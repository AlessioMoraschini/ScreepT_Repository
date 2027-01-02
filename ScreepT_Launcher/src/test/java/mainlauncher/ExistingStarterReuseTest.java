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

	/** From a folder that cannot be written there is no starter: the launcher closed and nothing came up */
	@Test
	public void aStartWithoutStarterIsToldToTheUser() {
		String before = ScreepTLauncher.generatedNativeLauncherPath;
		File missing = new File(folder.getRoot(), "LauncherBatch.bat");
		ScreepTLauncher.generatedNativeLauncherPath = missing.getPath();
		try {
			String problem = ScreepTLauncher.startApplication(true);
			assertTrue(String.valueOf(problem), problem != null && problem.contains(missing.getAbsolutePath()));
		} finally {
			ScreepTLauncher.generatedNativeLauncherPath = before;
		}
	}

	/** A starter that cannot be replaced still starts the jar of before: it is an error, unless it is already the right one */
	@Test
	public void aStarterThatCannotBeReplacedIsUsedOnlyIfItIsTheRightOne() throws Exception {
		org.junit.Assume.assumeTrue(os.commons.utils.SysUtils.getOsInfoLazy().isWindows()); // elsewhere root writes anyway
		File starter = new File(folder.getRoot(), "LauncherBatch.bat");
		String before = ScreepTLauncher.generatedNativeLauncherPath;
		ScreepTLauncher.generatedNativeLauncherPath = starter.getPath();
		try {
			ScreepTLauncher.writeStarter("echo old", starter);
			assertTrue(ScreepTLauncher.starterReady);
			try (java.nio.channels.FileChannel other = java.nio.channels.FileChannel.open(starter.toPath(), java.nio.file.StandardOpenOption.READ,
					com.sun.nio.file.ExtendedOpenOption.NOSHARE_WRITE, com.sun.nio.file.ExtendedOpenOption.NOSHARE_DELETE)) {
				ScreepTLauncher.writeStarter("echo new", starter);
				assertFalse(ScreepTLauncher.starterReady);
				String problem = ScreepTLauncher.startApplication(true);
				assertTrue(String.valueOf(problem), problem != null && problem.contains(starter.getAbsolutePath()));
				ScreepTLauncher.writeStarter("echo old", starter);
				assertTrue("already right", ScreepTLauncher.starterReady);
			}
			assertTrue(starter.setReadOnly());
			ScreepTLauncher.writeStarter("echo old", starter);
			assertTrue("read only and right", ScreepTLauncher.starterReady);
		} finally {
			ScreepTLauncher.generatedNativeLauncherPath = before;
			ScreepTLauncher.starterReady = true;
		}
	}

	/** ScreepT with its own "jre" in a folder with any name: the starter must find that Java, and be recognized at the next start */
	@Test
	public void theStarterReachesAJavaInAFolderWithAnyName() throws Exception {
		boolean windows = os.commons.utils.SysUtils.getOsInfoLazy().isWindows();
		java.util.ArrayList<String> before = GeneralConfig.BATCH_LAUNCHER_ADDED_INSTRUCTIONS;
		GeneralConfig.BATCH_LAUNCHER_ADDED_INSTRUCTIONS = new java.util.ArrayList<String>(java.util.Arrays.asList("@echo off"));
		try {
			for (String name : new String[] { "plain", "a & b", "%TEMP%", "100% sure", "a^b", "wow!", "caff\u00e8", "(x) it's", "$HOME `id`" }) {
				File bin = new File(folder.getRoot(), name);
				assertTrue(bin.mkdir());
				assertTrue(new File(bin, windows ? "javaw.exe" : "java").createNewFile());
				java.nio.file.Files.write(new File(bin, windows ? "probe.cmd" : "probe").toPath(), (windows ? "@echo REACHED" : "#!/bin/sh\necho REACHED\n").getBytes());
				new File(bin, "probe").setExecutable(true);
				screept.launcher.utils.CommandsAssembler commands = new screept.launcher.utils.CommandsAssembler(null);
				commands.addPathCommand(bin.getPath());
				String text = commands.getCombinedCommandList().replace("exit 0", windows ? "call probe" : "probe");
				File starter = new File(folder.getRoot(), windows ? "start.bat" : "start.sh");
				java.nio.file.Files.write(starter.toPath(), text.getBytes(windows ? os.commons.utils.SysUtils.consoleEncoding() : "UTF-8"));
				Process run = (windows ? new ProcessBuilder("cmd", "/c", ".\\start.bat") : new ProcessBuilder("bash", "start.sh")).directory(folder.getRoot())
						.redirectErrorStream(true).start();
				String output = os.commons.utils.SysUtils.readProcessOutput(run.getInputStream());
				assertTrue(name + ": " + output, output.contains("REACHED"));
				assertTrue(name, ExistingStarterReuse.javaOfStarterExists(starter));
				assertTrue(new File(bin, windows ? "javaw.exe" : "java").delete());
				assertFalse(name + ": Java is gone", ExistingStarterReuse.javaOfStarterExists(starter));
			}
		} finally {
			GeneralConfig.BATCH_LAUNCHER_ADDED_INSTRUCTIONS = before;
		}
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
		assertFalse(GeneralConfig.getMainClasspath("x.jar").contains("NEW_PLUGIN"));
		assertTrue(new File(folder.getRoot(), "NEW_PLUGIN").mkdir());
		assertTrue(GeneralConfig.getMainClasspath("x.jar").contains("NEW_PLUGIN/*"));
	}

	/** After a cut update the jars of two versions are there: with "./*" Java took the first one, the old, whatever the settings said */
	@Test
	public void onlyTheJarToLaunchIsInTheClasspath() throws Exception {
		File mine = folder.newFile("ScreepT_0.9.137.jar");
		folder.newFile("ScreepT_0.9.136.jar");
		String classpath = GeneralConfig.getMainClasspath(mine.getPath());
		assertTrue(classpath, classpath.contains(mine.getPath()));
		assertFalse(classpath, classpath.contains("./*"));
		assertTrue(classpath, classpath.contains("./ScreepT_Launcher.jar"));
		assertTrue("the jar named in the settings is not there: as before", GeneralConfig.getMainClasspath("gone.jar").contains("./*"));
	}
}
