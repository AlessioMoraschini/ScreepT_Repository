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
package screept.crypter.engine;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.Random;

import javax.imageio.ImageIO;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import screept.crypter.impl.manager.CryptoMode;
import screept.crypter.impl.manager.ScreeptManagerFileOrFolder;
import screept.crypter.om.CrypterResultDTO;

/** The GUI facade when things go wrong: every failure returns false and says why, never a dialog nor an exception. */
public class FacadeEdgeCasesTest {

	private static final char[] PSW = "facade edge cases password".toCharArray();

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** advices disabled: a dialog would block the test */
	private static ScreeptManagerFileOrFolder facade() {
		return new ScreeptManagerFileOrFolder(null, null, false);
	}

	private File folderWith(String name, String... files) throws Exception {
		File dir = new File(tmp.newFolder(), name);
		dir.mkdirs();
		for (String f : files) {
			Files.write(new File(dir, f).toPath(), ("content of " + f).getBytes(StandardCharsets.UTF_8));
		}
		return dir;
	}

	private File picture(int size) throws Exception {
		BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
		Random r = new Random(size);
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				img.setRGB(x, y, r.nextInt(0xFFFFFF));
			}
		}
		File f = new File(tmp.newFolder(), "picture.png");
		ImageIO.write(img, "png", f);
		return f;
	}

	// ------------------------------------------------------------------ legacy modes

	@Test
	public void aFolderFailsIfAnyFileFailsNotOnlyTheLastOne() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		File docs = folderWith("docs", "a.txt", "c.txt");
		File enc = tmp.newFolder();
		assertTrue(facade().crYpt(CryptoMode.ONLY_AES, docs, enc, PSW.clone(), null, false).resultOK);
		File encDocs = new File(enc, "docs");
		assertTrue(encDocs.isDirectory());
		// a file that is not encrypted, in the middle: the last one still decrypts fine
		Files.write(new File(encDocs, "b.txt").toPath(), "plain text, never encrypted".getBytes(StandardCharsets.UTF_8));

		CrypterResultDTO r = facade().decrYpt(CryptoMode.ONLY_AES, encDocs, tmp.newFolder(), PSW.clone(), null, false);
		assertFalse("one broken file must fail the folder", r.resultOK);
	}

	@Test
	public void destinationInsideTheSourceFailsWithAHintAndNoDialog() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		File docs = folderWith("docs", "a.txt");
		File inside = new File(docs, "out");
		ScreeptManagerFileOrFolder f = facade();
		// before: a modal dialog even with advices disabled, the test would hang here
		CrypterResultDTO r = f.crYpt(CryptoMode.ONLY_AES, docs, inside, PSW.clone(), null, false);
		assertFalse(r.resultOK);
		assertTrue(f.getOutputStats(), f.getOutputStats().contains("destination cannot be inside the source"));
	}

	@Test
	public void keyImageModesNeedAPictureAndCompleteNeedsAPassword() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		File docs = folderWith("docs", "a.txt");
		for (CryptoMode mode : new CryptoMode[] {CryptoMode.ONLY_STEG, CryptoMode.COMPLETE}) {
			ScreeptManagerFileOrFolder f = facade();
			assertFalse(mode.name(), f.crYpt(mode, docs, tmp.newFolder(), PSW.clone(), null, false).resultOK);
			assertTrue(f.getOutputStats(), f.getOutputStats().contains("Missing key image"));
			assertFalse(mode.name(), f.decrYpt(mode, docs, tmp.newFolder(), PSW.clone(), null, false).resultOK);
		}
		ScreeptManagerFileOrFolder f = facade();
		assertFalse(f.crYpt(CryptoMode.COMPLETE, docs, tmp.newFolder(), new char[0], picture(32), false).resultOK);
		assertTrue(f.getOutputStats(), f.getOutputStats().contains("Missing AES key"));
	}

	@Test
	public void anExistingFolderIsNeverOverwritten() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		File docs = folderWith("docs", "a.txt");
		File enc = new File(tmp.newFolder(), "dotted.parent.folder");
		assertTrue(facade().crYpt(CryptoMode.ONLY_AES, docs, enc, PSW.clone(), null, false).resultOK);
		assertTrue(facade().crYpt(CryptoMode.ONLY_AES, docs, enc, PSW.clone(), null, false).resultOK);
		assertTrue(new File(enc, "docs/a.txt").isFile());
		assertTrue(new File(enc, "docs(1)/a.txt").isFile());
		assertEquals(2, enc.list().length);
	}

	@Test
	public void emptyFoldersSucceedAndAreKept() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		File docs = folderWith("docs");
		new File(docs, "empty").mkdir();
		File enc = tmp.newFolder();
		assertTrue(facade().crYpt(CryptoMode.ONLY_AES, docs, enc, PSW.clone(), null, false).resultOK);
		assertTrue(new File(enc, "docs/empty").isDirectory());
		File dec = tmp.newFolder();
		assertTrue(facade().decrYpt(CryptoMode.ONLY_AES, new File(enc, "docs"), dec, PSW.clone(), null, false).resultOK);
		assertTrue(new File(dec, "docs/empty").isDirectory());
	}

	@Test
	public void theTemporaryFolderCanBeChosen() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		File temp = tmp.newFolder("work");
		ScreeptManagerFileOrFolder f = facade();
		f.setTempFolderInternalPath(temp.getPath() + "/");
		assertEquals(temp.getPath() + "/", f.getTempFolderInternalPath());
		assertTrue(f.crYpt(CryptoMode.ONLY_AES, folderWith("docs", "a.txt"), tmp.newFolder(), PSW.clone(), null, false).resultOK);
		assertEquals(temp.getPath() + "/", f.getTempFolderInternalPath());
	}

	@Test
	public void legacyAesRefusesAnEmptyPassword() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		File note = new File(folderWith("in", "note.txt"), "note.txt");
		ScreeptManagerFileOrFolder empty = facade();
		assertFalse(empty.crYpt(CryptoMode.ONLY_AES, note, tmp.newFolder(), new char[0], null, false).resultOK);
		assertTrue(empty.getOutputStats(), empty.getOutputStats().contains("Missing AES key"));
		File enc = tmp.newFolder();
		assertTrue(facade().crYpt(CryptoMode.ONLY_AES, note, enc, PSW.clone(), null, false).resultOK);
		assertFalse(facade().decrYpt(CryptoMode.ONLY_AES, new File(enc, "note.txt"), tmp.newFolder(), new char[0], null, false).resultOK);
	}

	@Test
	public void writingIntoTheTemporaryFolderEmptiesItFirst() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		File temp = tmp.newFolder("temp");
		File junk = new File(temp, "old.tmp");
		Files.write(junk.toPath(), new byte[] {1, 2, 3});
		screept.crypter.impl.manager.ScreeptManager m = new screept.crypter.impl.manager.ScreeptManager(
				new screept.crypter.impl.aes.AesCipher(PSW.clone()));
		m.setProgressBarVisible(new java.util.concurrent.atomic.AtomicBoolean(false));
		m.TEMP_PATH = temp.getPath() + "/"; // setOutPath adds the slash
		m.setOutPath(temp.getPath());
		assertTrue(m.crypt(new File(folderWith("in", "note.txt"), "note.txt"), null));
		assertFalse("the temporary folder is emptied before writing", junk.exists());
		assertTrue(new File(temp, "note.txt").isFile());
		assertTrue(m.getOutputStats(), m.getOutputStats().contains("succesfully emptied"));
	}

	// ------------------------------------------------------------------ engine modes

	@Test
	public void publicKeysModeNeedsRecipientsAndTheIdentityToOpen() throws Exception {
		File note = new File(folderWith("in", "note.txt"), "note.txt");
		ScreeptManagerFileOrFolder f = facade();
		assertFalse(f.crYpt(CryptoMode.SECURE_PUBLIC, note, tmp.newFolder(), PSW.clone(), null, false).resultOK);
		assertTrue(f.getOutputStats(), f.getOutputStats().contains("No public key chosen"));

		Identity id = Identity.generate();
		File idFile = new File(tmp.newFolder(), "me.key");
		id.save(idFile, PSW.clone());
		File enc = tmp.newFolder();
		f.setRecipients(Collections.singletonList(id.publicKey()));
		assertTrue(f.getOutputStats(), f.crYpt(CryptoMode.SECURE_PUBLIC, note, enc, PSW.clone(), null, false).resultOK);
		File encrypted = new File(enc, "note.txt.scpt");

		ScreeptManagerFileOrFolder g = facade();
		assertFalse(g.decrYpt(CryptoMode.SECURE_256, encrypted, tmp.newFolder(), PSW.clone(), null, false).resultOK);
		assertTrue(g.getOutputStats(), g.getOutputStats().contains("create or restore your keys"));
		g.setIdentityFile(idFile);
		assertFalse("wrong password of the identity", g.decrYpt(CryptoMode.SECURE_256, encrypted, tmp.newFolder(), "wrong".toCharArray(), null, false).resultOK);
		File out = tmp.newFolder();
		assertTrue(g.getOutputStats(), g.decrYpt(CryptoMode.SECURE_256, encrypted, out, PSW.clone(), null, false).resultOK);
		assertArrayEquals(Files.readAllBytes(note.toPath()), Files.readAllBytes(new File(out, "note.txt").toPath()));
	}

	@Test
	public void aPictureWithoutHiddenDataDoesNotDecrypt() throws Exception {
		ScreeptManagerFileOrFolder f = facade();
		assertFalse(f.decrYpt(CryptoMode.SECURE_256, picture(32), tmp.newFolder(), PSW.clone(), null, false).resultOK);
		assertTrue(f.getOutputStats(), f.getOutputStats().startsWith("Decryption failed"));
	}

	@Test
	public void pollingTheStatsForgetsThem() throws Exception {
		File note = new File(folderWith("in", "note.txt"), "note.txt");
		ScreeptManagerFileOrFolder f = facade();
		assertTrue(f.crYpt(CryptoMode.SECURE_128, note, tmp.newFolder(), PSW.clone(), null, false).resultOK);
		assertEquals(f.getOutputStats(), f.getOpInfo());
		String stats = f.pollOutputStats();
		assertTrue(stats, stats.startsWith("Encrypted note.txt -> note.txt.scpt"));
		assertEquals("", f.getOutputStats());
		assertEquals("", f.pollOutputStats());
	}

	@Test
	public void theOutputModeIsKept() {
		ScreeptManagerFileOrFolder f = facade();
		assertEquals(FileCrypter.OutputMode.SINGLE_ENCRYPTED_ARCHIVE, f.getOutputMode());
		f.setOutputMode(FileCrypter.OutputMode.PER_FILE_TREE);
		assertEquals(FileCrypter.OutputMode.PER_FILE_TREE, f.getOutputMode());
		f.setTEMP_DECRIPTED_ROOT_PATH("x");
		assertEquals("x", f.getTEMP_DECRIPTED_ROOT_PATH());
		assertEquals(null, f.getGeneralProgress());
	}
}
