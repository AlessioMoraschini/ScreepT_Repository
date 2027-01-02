package complete.fof;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import screept.crypter.impl.manager.CryptoMode;
import screept.crypter.impl.manager.ScreeptManagerFileOrFolder;

/** The legacy modes, there and back on a file bigger than their buffers. Every test has its own folders and makes what it opens */
public class ScreepTTestNewStandAlone {

	private static final File SOURCE = new File("TEST_FILES/Source_medium.txt"), KEY_IMAGE = new File("TEST_FILES/PROVA_1.png");

	@Rule
	public final TemporaryFolder tmp = new TemporaryFolder();

	@Before
	public void progressWindowNeedsAScreen() {
		Assume.assumeFalse(java.awt.GraphicsEnvironment.isHeadless());
	}

	@Test
	public void onlyAES() throws Exception {
		thereAndBack(CryptoMode.ONLY_AES, null);
	}

	@Test
	public void onlyKeyImage() throws Exception {
		thereAndBack(CryptoMode.ONLY_STEG, KEY_IMAGE);
	}

	@Test
	public void complete() throws Exception {
		thereAndBack(CryptoMode.COMPLETE, KEY_IMAGE);
	}

	@Test
	public void aMissingSourceSaysItsName() throws Exception {
		ScreeptManagerFileOrFolder manager = manager();
		assertFalse(manager.decrYpt(CryptoMode.ONLY_AES, new File(tmp.getRoot(), "gone.txt"), tmp.newFolder("out"), password(), null, false).resultOK);
		assertTrue(manager.getOutputStats(), manager.getOutputStats().contains("gone.txt"));
	}

	private void thereAndBack(CryptoMode mode, File keyImage) throws Exception {
		File coded = tmp.newFolder("coded"), plain = tmp.newFolder("plain");
		assertTrue(manager().crYpt(mode, SOURCE, coded, password(), keyImage, false).resultOK);
		File result = only(coded);
		assertFalse(result.isFile() && result.length() == SOURCE.length());

		assertTrue(manager().decrYpt(mode, result, plain, password(), keyImage, false).resultOK);
		File back = only(plain);
		assertArrayEquals(Files.readAllBytes(SOURCE.toPath()), Files.readAllBytes(back.toPath()));
	}

	private ScreeptManagerFileOrFolder manager() throws Exception {
		ScreeptManagerFileOrFolder manager = new ScreeptManagerFileOrFolder(null, null, false);
		manager.setHashed(false);
		manager.setTempFolderInternalPath(tmp.newFolder().getPath() + "/");
		return manager;
	}

	private static char[] password() {
		return "ciaosonoalessio".toCharArray();
	}

	private static File only(File folder) {
		File[] files = folder.listFiles();
		assertEquals(java.util.Arrays.toString(files), 1, files.length);
		return files[0];
	}
}
