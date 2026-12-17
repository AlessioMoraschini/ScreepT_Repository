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
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Random;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** What must never happen to the files of the user, and the shortcuts taken for speed. */
public class FileCrypterSafetyTest {

	@Rule
	public final TemporaryFolder tmp = new TemporaryFolder();

	private static CryptoProfile fast() {
		return CryptoProfile.of(KdfAlgorithm.PBKDF2_SHA256, 1000, CipherAlgorithm.AES_256_GCM);
	}

	private static char[] pw(String s) {
		return s.toCharArray();
	}

	private static File write(File f, String text) throws Exception {
		f.getParentFile().mkdirs();
		Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
		return f;
	}

	private static String read(File f) throws Exception {
		return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
	}

	private static byte[] random(int n) {
		byte[] b = new byte[n];
		new Random(11).nextBytes(b);
		return b;
	}

	@Test
	public void wrongPasswordOnAZipLeavesTheExistingFileAlone() throws Exception {
		File dir = tmp.getRoot();
		File original = write(new File(dir, "notes.txt"), "my only copy");
		File zip = FileCrypter.encrypt(original, dir, pw("right"), fast(), FileCrypter.OutputMode.ZIP_OF_ENCRYPTED_FILES);
		try {
			FileCrypter.decrypt(zip, dir, pw("wrong"));
			fail();
		} catch (CryptoException expected) {
			// wrong password
		}
		assertEquals("my only copy", read(original));
		assertEquals(2, dir.list().length); // the file and the zip, no leftovers
	}

	@Test
	public void decryptingAZipNeverOverwrites() throws Exception {
		File dir = tmp.getRoot();
		File original = write(new File(dir, "notes.txt"), "old");
		File zip = FileCrypter.encrypt(original, dir, pw("pw"), fast(), FileCrypter.OutputMode.ZIP_OF_ENCRYPTED_FILES);
		write(original, "newer");
		FileCrypter.decrypt(zip, dir, pw("pw"));
		assertEquals("newer", read(original));
		assertEquals("old", read(new File(dir, "notes (1).txt")));
	}

	@Test
	public void aFolderIsNeverEncryptedIntoItself() throws Exception {
		File src = tmp.newFolder("folder");
		write(new File(src, "a.txt"), "a");
		for (FileCrypter.OutputMode mode : FileCrypter.OutputMode.values()) {
			for (File dest : new File[] { src, new File(src, "out") }) {
				try {
					FileCrypter.encrypt(src, dest, pw("pw"), fast(), mode);
					fail(mode + " -> " + dest);
				} catch (CryptoException expected) {
					// refused before anything is written
				}
			}
		}
		assertArrayEquals(new String[] { "a.txt" }, src.list());
	}

	@Test
	public void aFolderIsNeverDecryptedIntoItself() throws Exception {
		File src = tmp.newFolder("folder");
		write(new File(src, "a.txt"), "a");
		File enc = FileCrypter.encrypt(src, tmp.newFolder("enc"), pw("pw"), fast(), FileCrypter.OutputMode.PER_FILE_TREE);
		try {
			FileCrypter.decrypt(enc, new File(enc, "out"), pw("pw"));
			fail();
		} catch (CryptoException expected) {
			assertArrayEquals(new String[] { "a.txt.scpt" }, enc.list());
		}
	}

	@Test
	public void theFilesOfARunShareTheSaltAndNeverTheNoncePrefix() throws Exception {
		File src = tmp.newFolder("many");
		for (int i = 0; i < 40; i++) {
			write(new File(src, i + ".txt"), "same content");
		}
		File enc = FileCrypter.encrypt(src, tmp.newFolder("enc"), pw("pw"), fast(), FileCrypter.OutputMode.PER_FILE_TREE);
		java.util.Set<String> salts = new java.util.HashSet<String>();
		java.util.Set<String> prefixes = new java.util.HashSet<String>();
		for (File f : enc.listFiles()) {
			byte[] bytes = Files.readAllBytes(f.toPath());
			salts.add(Arrays.toString(Arrays.copyOfRange(bytes, 13, 29)));
			prefixes.add(Arrays.toString(Arrays.copyOfRange(bytes, 29, 37)));
			// every file still opens on its own
			assertEquals("same content", new String(CryptoEngine.decrypt(bytes, pw("pw")), StandardCharsets.UTF_8));
		}
		assertEquals(1, salts.size());
		assertEquals(40, prefixes.size());
	}

	@Test
	public void manyChunksComeBackInOrder() throws Exception {
		CryptoProfile small = new CryptoProfile(KdfAlgorithm.PBKDF2_SHA256, 1000, 10,
				Arrays.asList(CipherAlgorithm.AES_256_GCM, CipherAlgorithm.CHACHA20_POLY1305));
		for (int size : new int[] { 0, 1023, 1024, 8 * 1024, 8 * 1024 + 1, 9 * 1024, 77777 }) {
			byte[] plain = random(size);
			assertArrayEquals("size " + size, plain, CryptoEngine.decrypt(CryptoEngine.encrypt(plain, pw("pw"), small), pw("pw")));
		}
	}

	@Test
	public void nothingAfterADamagedChunkIsReleased() throws Exception {
		CryptoProfile small = new CryptoProfile(KdfAlgorithm.PBKDF2_SHA256, 1000, 10, Arrays.asList(CipherAlgorithm.AES_256_GCM));
		byte[] plain = random(20 * 1024 + 5);
		byte[] enc = CryptoEngine.encrypt(plain, pw("pw"), small);
		int header = enc.length - (20 * (1024 + 16) + 5 + 16);
		byte[] damaged = enc.clone();
		damaged[header + 3 * (1024 + 16) + 10] ^= 1;
		java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
		try {
			CryptoEngine.decrypt(new java.io.ByteArrayInputStream(damaged), out, pw("pw"));
			fail();
		} catch (CryptoException expected) {
			assertArrayEquals(Arrays.copyOf(plain, 3 * 1024), out.toByteArray());
		}
	}

	@Test
	public void aFileCutBetweenTwoChunksIsRefused() throws Exception {
		CryptoProfile small = new CryptoProfile(KdfAlgorithm.PBKDF2_SHA256, 1000, 10, Arrays.asList(CipherAlgorithm.AES_256_GCM));
		byte[] enc = CryptoEngine.encrypt(random(20 * 1024 + 5), pw("pw"), small);
		int header = enc.length - (20 * (1024 + 16) + 5 + 16);
		for (int chunks : new int[] { 1, 7, 8, 16, 20 }) {
			try {
				CryptoEngine.decrypt(Arrays.copyOf(enc, header + chunks * (1024 + 16)), pw("pw"));
				fail("cut after " + chunks);
			} catch (CryptoException expected) {
				// truncated
			}
		}
	}
}
