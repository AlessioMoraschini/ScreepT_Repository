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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import java.util.Random;
import java.util.TreeMap;

import javax.imageio.ImageIO;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import screept.crypter.impl.manager.CryptoMode;
import screept.crypter.impl.manager.ScreeptManagerFileOrFolder;

/**
 * Files encrypted by earlier versions must still open: {@code src/test/resources/compat/<version>} holds the
 * plain files, the key image, an identity and what every mode produced with that version. This test decrypts
 * all of them with the current code.
 * <p>
 * The fixtures are written once per format generation, never again for the same version:
 * {@code mvn -o test -Dtest=CompatibilityFixturesTest -Dcompat.generate=true} (legacy modes open their progress
 * window: run it where windows are allowed).
 */
public class CompatibilityFixturesTest {

	private static final String VERSION = "0.9.102";
	private static final char[] PSW = "a password with more than sixteen characters".toCharArray();

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** One fixture: which input was encrypted with which mode and options */
	private static final class Case {
		final String name;
		final CryptoMode mode;
		final String input;
		boolean keyImage;
		boolean shuffle;
		boolean recipients;
		boolean cover;
		FileCrypter.OutputMode outputMode;
		CryptoProfile profile;

		Case(String name, CryptoMode mode, String input) {
			this.name = name;
			this.mode = mode;
			this.input = input;
		}
	}

	private static List<Case> cases() {
		List<Case> all = new ArrayList<Case>();
		for (CryptoMode mode : new CryptoMode[] {CryptoMode.SECURE_256, CryptoMode.SECURE_128, CryptoMode.SECURE_MAX, CryptoMode.SECURE_ULTRA}) {
			all.add(new Case(mode.name() + "_file", mode, "data.bin"));
		}
		all.add(new Case("SECURE_256_folder", CryptoMode.SECURE_256, "docs"));
		all.add(new Case("SECURE_256_empty", CryptoMode.SECURE_256, "empty.txt"));
		Case keyImage = new Case("SECURE_KEYIMAGE_file", CryptoMode.SECURE_KEYIMAGE, "note.txt");
		keyImage.keyImage = true;
		all.add(keyImage);
		Case pub = new Case("SECURE_PUBLIC_file", CryptoMode.SECURE_PUBLIC, "note.txt");
		pub.recipients = true;
		all.add(pub);
		Case cover = new Case("SECURE_256_in_picture", CryptoMode.SECURE_256, "small.txt");
		cover.cover = true;
		all.add(cover);
		Case tree = new Case("SECURE_128_per_file_tree", CryptoMode.SECURE_128, "docs");
		tree.outputMode = FileCrypter.OutputMode.PER_FILE_TREE;
		all.add(tree);
		Case zip = new Case("SECURE_128_zip_of_files", CryptoMode.SECURE_128, "docs");
		zip.outputMode = FileCrypter.OutputMode.ZIP_OF_ENCRYPTED_FILES;
		all.add(zip);
		Case custom = new Case("CUSTOM_pbkdf2_shuffle_chacha_aes128", CryptoMode.CUSTOM, "data.bin");
		custom.profile = CryptoProfile.of(KdfAlgorithm.PBKDF2_SHA512, KdfAlgorithm.PBKDF2_SHA512.defaultCost,
				CipherAlgorithm.SHUFFLE, CipherAlgorithm.CHACHA20_POLY1305, CipherAlgorithm.AES_128_GCM);
		all.add(custom);
		Case custom2 = new Case("CUSTOM_pbkdf2sha256_aes256", CryptoMode.CUSTOM, "note.txt");
		custom2.profile = CryptoProfile.of(KdfAlgorithm.PBKDF2_SHA256, KdfAlgorithm.PBKDF2_SHA256.defaultCost, CipherAlgorithm.AES_256_GCM);
		all.add(custom2);

		all.add(new Case("ONLY_AES_file", CryptoMode.ONLY_AES, "data.bin"));
		Case shuffled = new Case("ONLY_AES_file_shuffle", CryptoMode.ONLY_AES, "data.bin");
		shuffled.shuffle = true;
		all.add(shuffled);
		all.add(new Case("ONLY_AES_folder", CryptoMode.ONLY_AES, "docs"));
		Case complete = new Case("COMPLETE_file", CryptoMode.COMPLETE, "note.txt");
		complete.keyImage = true;
		all.add(complete);
		Case steg = new Case("ONLY_STEG_file", CryptoMode.ONLY_STEG, "note.txt");
		steg.keyImage = true;
		all.add(steg);
		return all;
	}

	private static File root() {
		return new File("src/test/resources/compat/" + VERSION);
	}

	// ------------------------------------------------------------------ verification

	@Test
	public void everyFileEncryptedByAnEarlierVersionStillDecrypts() throws Exception {
		File root = root();
		assertTrue("fixtures missing: " + root.getAbsolutePath(), new File(root, "plain").isDirectory());
		List<String> failures = new ArrayList<String>();
		for (Case c : cases()) {
			try {
				File decrypted = decrypt(root, c, PSW.clone(), null);
				assertSameTree(new File(root, "plain/" + c.input), decrypted);
			} catch (Throwable e) {
				failures.add(c.name + ": " + e);
			}
		}
		assertEquals("fixtures that no longer decrypt", Collections.emptyList(), failures);
	}

	@Test
	public void earlierFilesRefuseAWrongPassword() throws Exception {
		File root = root();
		for (Case c : cases()) {
			if (c.recipients || c.mode == CryptoMode.ONLY_STEG) {
				continue; // identity: covered by the identity test; key image only: no password at all
			}
			boolean opened;
			try {
				File out = decrypt(root, c, "not the right password at all".toCharArray(), null);
				opened = out.exists() && sameTree(new File(root, "plain/" + c.input), out);
			} catch (Throwable e) {
				opened = false;
			}
			assertFalse(c.name + " opened with a wrong password", opened);
		}
	}

	@Test
	public void earlierKeyImageFilesRefuseAnotherPicture() throws Exception {
		File root = root();
		for (Case c : cases()) {
			if (!c.keyImage) {
				continue;
			}
			boolean opened;
			try {
				File out = decrypt(root, c, PSW.clone(), new File(root, "cover.png"));
				opened = out.exists() && sameTree(new File(root, "plain/" + c.input), out);
			} catch (Throwable e) {
				opened = false;
			}
			assertFalse(c.name + " opened with another key image", opened);
		}
	}

	@Test
	public void earlierIdentityAndTextStillOpen() throws Exception {
		File root = root();
		Identity id = Identity.load(new File(root, "identity.key"), PSW.clone());
		assertEquals(read(new File(root, "identity.pub")).trim(), id.publicKeyText());

		String encryptedText = read(new File(root, "text_standard.txt"));
		assertTrue(TextCrypter.containsEncrypted(encryptedText));
		assertEquals(read(new File(root, "plain/note.txt")), TextCrypter.decrypt(encryptedText, CryptoKey.of(PSW.clone())));
	}

	/** Decrypts the fixture of {@code c}; {@code keyImage} null = the right one, when the case uses one */
	private File decrypt(File root, Case c, char[] password, File keyImage) throws Exception {
		File encrypted = single(new File(root, "encrypted/" + c.name));
		ScreeptManagerFileOrFolder manager = new ScreeptManagerFileOrFolder(null, null, false);
		if (c.recipients) {
			manager.setIdentityFile(new File(root, "identity.key"));
		}
		File out = tmp.newFolder();
		File picture = keyImage != null ? keyImage : new File(root, "key.png");
		manager.decrYpt(c.mode, encrypted, out, password, c.keyImage ? picture : null, c.shuffle);
		return new File(out, c.input);
	}

	// ------------------------------------------------------------------ generation (once per version)

	@Test
	public void generateFixtures() throws Exception {
		assumeTrue(Boolean.getBoolean("compat.generate"));
		File root = root();
		assertFalse("fixtures of " + VERSION + " already exist: never regenerate them", root.exists());
		File plain = new File(root, "plain");
		writePlainFiles(plain);
		writeKeyImage(new File(root, "key.png"), 64, 7);
		writeKeyImage(new File(root, "cover.png"), 128, 11);

		Identity id = Identity.generate();
		id.save(new File(root, "identity.key"), PSW.clone());
		write(new File(root, "identity.pub"), id.publicKeyText());
		write(new File(root, "text_standard.txt"),
				TextCrypter.encrypt(read(new File(plain, "note.txt")), CryptoKey.of(PSW.clone()), CryptoProfile.standard()));

		Properties index = new Properties();
		for (Case c : cases()) {
			ScreeptManagerFileOrFolder manager = new ScreeptManagerFileOrFolder(null, null, false);
			if (c.recipients) {
				manager.setRecipients(Collections.singletonList(id.publicKey()));
			}
			if (c.cover) {
				manager.setCoverPicture(new File(root, "cover.png"));
			}
			if (c.outputMode != null) {
				manager.setOutputMode(c.outputMode);
			}
			manager.setProfileOverride(c.profile);
			File out = new File(root, "encrypted/" + c.name);
			out.mkdirs();
			boolean ok = manager.crYpt(c.mode, new File(plain, c.input), out, PSW.clone(), c.keyImage ? new File(root, "key.png") : null, c.shuffle).resultOK;
			assertTrue(c.name + ": " + manager.getOutputStats(), ok);
			index.setProperty(c.name, single(out).getName());
		}
		try (OutputStream os = new FileOutputStream(new File(root, "index.properties"))) {
			index.store(os, "file produced by every case with ScreepT " + VERSION);
		}
	}

	private static void writePlainFiles(File plain) throws IOException {
		new File(plain, "docs/sub").mkdirs();
		StringBuilder note = new StringBuilder();
		for (int i = 0; i < 40; i++) {
			note.append("Riga ").append(i).append(": àèìòù € ñ 漢字 - the quick brown fox\r\n");
		}
		write(new File(plain, "note.txt"), note.toString());
		byte[] data = new byte[70_000]; // more than one engine chunk
		new Random(42).nextBytes(data);
		Files.write(new File(plain, "data.bin").toPath(), data);
		Files.write(new File(plain, "empty.txt").toPath(), new byte[0]);
		write(new File(plain, "small.txt"), "small enough to hide in a 128x128 cover picture\n");
		write(new File(plain, "docs/readme.txt"), "top level file\n");
		byte[] small = new byte[5_000];
		new Random(3).nextBytes(small);
		Files.write(new File(plain, "docs/sub/a.bin").toPath(), small);
		Files.write(new File(plain, "docs/sub/empty.dat").toPath(), new byte[0]);
	}

	private static void writeKeyImage(File file, int size, long seed) throws IOException {
		BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
		Random random = new Random(seed);
		for (int y = 0; y < img.getHeight(); y++) {
			for (int x = 0; x < img.getWidth(); x++) {
				img.setRGB(x, y, random.nextInt(0xFFFFFF));
			}
		}
		ImageIO.write(img, "png", file);
	}

	// ------------------------------------------------------------------ helpers

	private static File single(File dir) {
		File[] children = dir.listFiles();
		assertTrue(dir + " must contain exactly one output", children != null && children.length == 1);
		return children[0];
	}

	private static void assertSameTree(File expected, File actual) throws IOException {
		assertEquals(listTree(expected), listTree(actual));
	}

	private static boolean sameTree(File expected, File actual) throws IOException {
		return listTree(expected).equals(listTree(actual));
	}

	/** Relative path -> content (hex of the bytes, "<dir>" for folders) */
	private static TreeMap<String, String> listTree(File base) throws IOException {
		TreeMap<String, String> tree = new TreeMap<String, String>();
		addTree(base, "", tree);
		return tree;
	}

	private static void addTree(File file, String path, TreeMap<String, String> tree) throws IOException {
		if (file.isDirectory()) {
			tree.put(path + "/", "<dir>");
			File[] children = file.listFiles();
			if (children != null) {
				for (File child : children) {
					addTree(child, path + "/" + child.getName(), tree);
				}
			}
		} else if (file.isFile()) {
			byte[] bytes = Files.readAllBytes(file.toPath());
			tree.put(path, bytes.length + ":" + java.util.Arrays.hashCode(bytes));
		} else {
			tree.put(path, "<missing>");
		}
	}

	private static String read(File file) throws IOException {
		try (InputStream in = new FileInputStream(file)) {
			return new String(readAll(in), StandardCharsets.UTF_8);
		}
	}

	private static byte[] readAll(InputStream in) throws IOException {
		java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
		byte[] buffer = new byte[8192];
		int n;
		while ((n = in.read(buffer)) > 0) {
			out.write(buffer, 0, n);
		}
		return out.toByteArray();
	}

	private static void write(File file, String text) throws IOException {
		file.getParentFile().mkdirs();
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
	}

}
