package maingUI;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import resources.GeneralConfig;

public class SecureWipeTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static Path write(File dir, String name, String text) throws Exception {
		dir.mkdirs();
		return Files.write(new File(dir, name).toPath(), text.getBytes(StandardCharsets.UTF_8));
	}

	@Test
	public void removesTheWholeTree() throws Exception {
		File root = tmp.newFolder("root");
		write(root, "a.txt", "secret");
		write(new File(root, "deep/er"), "b.txt", "secret too");
		assertEquals(0, SecureWipe.wipe(root.toPath()));
		assertFalse(root.exists());
	}

	@Test
	public void aMissingFolderIsFine() throws Exception {
		assertEquals(0, SecureWipe.wipe(new File(tmp.getRoot(), "nope").toPath()));
	}

	@Test
	public void theContentIsGoneBeforeTheFileIs() throws Exception {
		File root = tmp.newFolder("root");
		Path file = write(root, "a.txt", "very secret content");
		// a second name of the same data shows what is left of it
		Path witness = Files.createLink(new File(tmp.getRoot(), "witness").toPath(), file);
		assertEquals(0, SecureWipe.wipe(root.toPath()));
		assertEquals(0, Files.size(witness));
	}

	@Test
	public void aJunctionIsRemovedAndItsTargetIsNotTouched() throws Exception {
		Assume.assumeTrue(System.getProperty("os.name").startsWith("Windows"));
		File outside = tmp.newFolder("outside");
		Path precious = write(outside, "keep.txt", "do not touch");
		File root = tmp.newFolder("root");
		File junction = new File(root, "link");
		Process p = new ProcessBuilder("cmd", "/c", "mklink", "/J", junction.getAbsolutePath(), outside.getAbsolutePath())
				.redirectErrorStream(true).redirectOutput(tmp.newFile()).start();
		Assume.assumeTrue(p.waitFor() == 0);
		assertEquals(0, SecureWipe.wipe(root.toPath()));
		assertFalse(root.exists());
		assertEquals("do not touch", new String(Files.readAllBytes(precious), StandardCharsets.UTF_8));
	}

	@Test
	public void decryptedFilesNeverGoOnTheDesktopOrInTheAppFolder() {
		assertFalse(GeneralConfig.TEMP_DECRIPTED_ROOT_PATH.contains("Desktop"));
		assertTrue(GeneralConfig.privateDataDir("C:\\Users\\x\\AppData\\Local", "C:\\Users\\x").contains("AppData"));
		assertTrue(GeneralConfig.privateDataDir(null, "/home/x").contains(".screept"));
		assertTrue(GeneralConfig.privateDataDir("  ", "/home/x").contains(".screept"));
	}
}
