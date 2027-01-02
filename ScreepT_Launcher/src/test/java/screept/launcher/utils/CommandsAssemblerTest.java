package screept.launcher.utils;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import os.commons.utils.SysUtils;
import resources.GeneralConfig;

public class CommandsAssemblerTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** ScreepT with its own Java, in a folder with one of these names, did not start */
	@Test
	public void theStarterOfWindowsFindsAJavaInAFolderWithSigns() throws Exception {
		Assume.assumeTrue(File.separatorChar == '\\');
		ArrayList<String> before = GeneralConfig.BATCH_LAUNCHER_ADDED_INSTRUCTIONS;
		GeneralConfig.BATCH_LAUNCHER_ADDED_INSTRUCTIONS = new ArrayList<String>(Arrays.asList("@echo off"));
		StringBuilder notFound = new StringBuilder();
		try {
			for (String name : new String[] { "plain", "a & b", "%TEMP%", "100% sure" }) {
				File bin = tmp.newFolder(name);
				Files.write(new File(bin, "probe.cmd").toPath(), "@echo REACHED".getBytes());
				CommandsAssembler commands = new CommandsAssembler(null);
				commands.addPathCommand(bin.getPath());
				Files.write(new File(tmp.getRoot(), "start.bat").toPath(), commands.getCombinedCommandList().replace("exit 0", "call probe").getBytes(SysUtils.consoleEncoding()));
				Process run = new ProcessBuilder("cmd", "/c", ".\\start.bat").directory(tmp.getRoot()).redirectErrorStream(true).start();
				String output = SysUtils.readProcessOutput(run.getInputStream());
				if (!output.contains("REACHED")) {
					notFound.append(name).append("; ");
				}
			}
		} finally {
			GeneralConfig.BATCH_LAUNCHER_ADDED_INSTRUCTIONS = before;
		}
		assertEquals("", notFound.toString());
	}
}
