package cli;

import static org.junit.Assert.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Which jar "scpt" runs: the one of the launcher settings, not the last one by name. With small jars that print their own name */
public class ScptStarterJarTest {

	private static final boolean WINDOWS = File.separatorChar == '\\';

	@Rule
	public final TemporaryFolder tmp = new TemporaryFolder();

	private byte[] program;
	private File root;

	@Before
	public void installation() throws Exception {
		JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
		Assume.assumeNotNull(compiler);
		File source = new File(tmp.newFolder("src"), "Scpt.java");
		Files.write(source.toPath(), ("package various.common.light.cli; public class Scpt { public static void main(String[] a) throws Exception {"
				+ " System.out.print(new java.io.File(Scpt.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getName() + \"|\" + String.join(\",\", a)); } }")
						.getBytes(StandardCharsets.US_ASCII));
		assertEquals(0, compiler.run(null, null, null, "-d", source.getParent(), source.getPath()));
		program = Files.readAllBytes(new File(source.getParentFile(), "various/common/light/cli/Scpt.class").toPath());
		root = new File(tmp.getRoot(), "a & b ^ (c)' caff\u00e8");
		File bin = new File(root, "bin");
		Assume.assumeTrue(bin.mkdirs());
		for (String name : new String[] { "scpt", "scpt.bat" }) {
			Files.copy(new File("ROOT_DIR_APP_FILES/bin", name).toPath(), new File(bin, name).toPath());
		}
		new File(root, "Application/LAUNCHER").mkdirs();
		for (String version : new String[] { "0.9.99", "0.9.136", "0.9.137", "Launcher" }) {
			jar("ScreepT_" + version + ".jar");
		}
	}

	private void jar(String name) throws Exception {
		try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(new File(root, "Application/" + name).toPath()))) {
			out.putNextEntry(new JarEntry("various/common/light/cli/Scpt.class"));
			out.write(program);
		}
	}

	private void ini(String text) throws Exception {
		Files.write(new File(root, "Application/LAUNCHER/Launcher_Configuration.ini").toPath(), text.getBytes(StandardCharsets.UTF_8));
	}

	private String scpt(String argument) throws Exception {
		ProcessBuilder builder = WINDOWS ? new ProcessBuilder("cmd", "/c", ".\\scpt.bat", argument) : new ProcessBuilder("sh", "./scpt", argument);
		// not together with the output: Java writes there "Picked up JAVA_TOOL_OPTIONS" when that variable is set
		builder.directory(new File(root, "bin")).redirectError(new File(tmp.getRoot(), "errors.txt")).environment().put("JAVA_HOME", System.getProperty("java.home"));
		builder.environment().remove("JAVA_TOOL_OPTIONS"); // Java writes a line of its own about it
		builder.environment().remove("_JAVA_OPTIONS");
		Process process = builder.start();
		process.getOutputStream().close();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] buffer = new byte[4096];
		try (InputStream in = process.getInputStream()) {
			for (int n; (n = in.read(buffer)) > 0;) {
				out.write(buffer, 0, n);
			}
		}
		process.waitFor();
		return out.toString("UTF-8").trim();
	}

	@Test
	public void theJarOfTheLauncherSettingsIsTheOneThatRuns() throws Exception {
		jar("ScreepT_9.9.9.jar");
		for (String line : new String[] { "jarToLaunch = ScreepT_0.9.136.jar\n", "jarToLaunch=ScreepT_0.9.136.jar\r\n", "jarToLaunch = \"ScreepT_0.9.136.jar\"\r\n", "jarToLaunch = ScreepT_0.9.136.jar" }) {
			ini("# a & b | \"c\" %PATH% ^\n[APPLICATION_OPTIONS]\n" + line);
			assertEquals(line, "ScreepT_0.9.136.jar|a b", scpt("a b"));
		}
	}

	@Test
	public void withoutSettingsTheHighestVersionRuns() throws Exception {
		assertEquals("no file", "ScreepT_0.9.137.jar|x", scpt("x"));
		ini("[APPLICATION_OPTIONS]\njarToLaunch = ScreepT_0.9.138.jar\n");
		assertEquals("a jar that is not there", "ScreepT_0.9.137.jar|x", scpt("x"));
		jar("ScreepT_1.0.jar");
		jar("ScreepT_0.10.2.jar");
		assertEquals("ScreepT_1.0.jar|x", scpt("x"));
	}
}
