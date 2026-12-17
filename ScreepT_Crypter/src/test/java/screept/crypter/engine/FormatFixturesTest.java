/*******************************************************************************
 * Copyright (c) 2026 AM-Design-Development
 *******************************************************************************/
package screept.crypter.engine;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.nio.file.Files;

import javax.imageio.ImageIO;

import org.junit.Test;

/**
 * Files written once by ScreepT 0.9.118 and kept as they are. Round-trip tests change together with the code; these
 * fail if a change to the key combiner, the envelope or the picture salt would leave users unable to open their files.
 */
public class FormatFixturesTest {

	private static final File DIR = new File("src/test/resources/scp2-0.9.118");
	private static final char[] PASSWORD = "fixture-password".toCharArray();

	@Test(timeout = 60000)
	public void postQuantumFileOpensWithItsIdentity() throws Exception {
		Identity id = Identity.load(new File(DIR, "identity.scptkey"), PASSWORD.clone());
		byte[] plain = CryptoEngine.decrypt(Files.readAllBytes(new File(DIR, "message.scp2").toPath()), CryptoKey.of(new char[0]).withIdentity(id));
		assertEquals("sealed with X25519 + ML-KEM-768", new String(plain, "UTF-8"));
	}

	@Test(timeout = 60000)
	public void pictureWithItsOwnSaltStillOpens() throws Exception {
		byte[] plain = StegoPicture.reveal(ImageIO.read(new File(DIR, "picture.png")), PASSWORD.clone());
		assertEquals("hidden with a per-picture salt", new String(plain, "UTF-8"));
	}

	// Files of format version 2, frozen: header, key commitment and set entries must keep reading them as they are.
	private static final File V2 = new File("src/test/resources/scp2-v2");

	@org.junit.Rule
	public org.junit.rules.TemporaryFolder tmp = new org.junit.rules.TemporaryFolder();

	private File open(String path, CryptoKey key) throws Exception {
		FolderReport report = new FolderReport();
		File out = FileCrypter.decrypt(new File(V2, path), tmp.newFolder(), key, report);
		org.junit.Assert.assertTrue(path, report.clean());
		return out;
	}

	private static String text(File f) throws Exception {
		return new String(Files.readAllBytes(f.toPath()), "UTF-8");
	}

	@Test(timeout = 60000)
	public void version2PasswordFile() throws Exception {
		assertEquals("format version 2", text(open("password/note.txt.scpt", CryptoKey.of(PASSWORD.clone()))));
	}

	@Test(timeout = 60000)
	public void version2KeyImageFile() throws Exception {
		File image = new File("src/test/resources/compat/0.9.102/key.png");
		assertEquals("format version 2", text(open("keyimage/note.txt.scpt", CryptoKey.of(PASSWORD.clone(), image))));
	}

	@Test(timeout = 60000)
	public void version2PublicKeyFile() throws Exception {
		Identity id = Identity.load(new File(DIR, "identity.scptkey"), PASSWORD.clone());
		assertEquals("format version 2", text(open("public/note.txt.scpt", CryptoKey.of(new char[0]).withIdentity(id))));
	}

	@Test(timeout = 60000)
	public void version2FolderFileByFile() throws Exception {
		File out = open("tree/docs", CryptoKey.of(PASSWORD.clone()));
		assertEquals("first file of the set", text(new File(out, "one.txt")));
		assertEquals("second file of the set", text(new File(out, "sub/two.txt")));
	}

	@Test(timeout = 60000)
	public void version2ZipOfFiles() throws Exception {
		File out = open("zip/docs.zip", CryptoKey.of(PASSWORD.clone()));
		assertEquals("second file of the set", text(new File(out, "docs/sub/two.txt")));
	}
}
