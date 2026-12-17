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
import static org.junit.Assert.fail;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import javax.imageio.ImageIO;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import screept.crypter.impl.manager.CryptoMode;
import screept.crypter.impl.manager.ScreeptManagerFileOrFolder;

/**
 * Steganography: exact round trips, only +-1 changes in few values, nothing found without the right password, clean
 * errors when the picture was changed, and the whole Crypter path (file and folder hidden, PNG recognised by itself).
 */
public class StegoPictureTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static final char[] PSW = "stego-password 🖼".toCharArray();

	/** A photo-like picture: smooth gradients plus a little noise (and black and white areas, for the 0/255 edges). */
	static BufferedImage photo(int w, int h, int type, long seed) {
		BufferedImage img = new BufferedImage(w, h, type);
		Random r = new Random(seed);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int red = Math.min(255, Math.max(0, x * 255 / w + r.nextInt(7) - 3));
				int green = Math.min(255, Math.max(0, y * 255 / h + r.nextInt(7) - 3));
				int blue = (x + y) % 64 < 8 ? 0 : (x * y) % 97 < 5 ? 255 : 128 + r.nextInt(20);
				img.setRGB(x, y, 0xff000000 | red << 16 | green << 8 | blue);
			}
		}
		return img;
	}

	@Test(timeout = 120000)
	public void hiddenDataComesBackExactlyAndThePictureBarelyChanges() throws Exception {
		BufferedImage cover = photo(320, 240, BufferedImage.TYPE_INT_RGB, 1);
		long cap = StegoPicture.capacity(320, 240);
		assertEquals(320L * 240 * 3 / 4 / 8 - 8, cap);
		for (long size : new long[] { 0, 1, 100, 4096, cap }) {
			byte[] data = CrypterTortureTest.data((int) size, size);
			BufferedImage stego = StegoPicture.hide(cover, data, PSW.clone());
			// through a real PNG file, as the Crypter does
			File f = new File(tmp.getRoot(), "s" + size + ".png");
			ImageIO.write(stego, "png", f);
			assertArrayEquals("size " + size, data, StegoPicture.reveal(ImageIO.read(f), PSW.clone()));

			int changed = 0;
			for (int y = 0; y < 240; y++) {
				for (int x = 0; x < 320; x++) {
					int a = cover.getRGB(x, y), b = stego.getRGB(x, y);
					for (int s = 0; s < 24; s += 8) {
						int d = Math.abs(((a >>> s) & 0xff) - ((b >>> s) & 0xff));
						assertTrue("only +-1 changes", d <= 1);
						changed += d;
					}
				}
			}
			long bits = (size + 8) * 8 + StegoPicture.SALT_BITS;
			assertTrue("changed " + changed + " of " + bits + " bits", changed <= bits);
			if (size == cap) {
				// about half of the bits already match: far less than a full LSB replacement
				assertTrue(changed > bits * 0.4 && changed < bits * 0.6);
			}
		}
	}

	@Test(timeout = 60000)
	public void everyKindOfCoverWorks() throws Exception {
		for (int type : new int[] { BufferedImage.TYPE_INT_RGB, BufferedImage.TYPE_INT_ARGB, BufferedImage.TYPE_3BYTE_BGR, BufferedImage.TYPE_4BYTE_ABGR }) {
			BufferedImage cover = photo(97, 61, type, type);
			byte[] data = CrypterTortureTest.data(300, type);
			BufferedImage stego = StegoPicture.hide(cover, data, PSW.clone());
			File f = new File(tmp.getRoot(), "t" + type + ".png");
			ImageIO.write(stego, "png", f);
			assertArrayEquals("type " + type, data, StegoPicture.reveal(ImageIO.read(f), PSW.clone()));
		}
		// a JPEG photo as cover (decoded, then saved as PNG by the Crypter)
		File jpg = new File(tmp.getRoot(), "cover.jpg");
		ImageIO.write(photo(200, 150, BufferedImage.TYPE_INT_RGB, 7), "jpg", jpg);
		byte[] data = CrypterTortureTest.data(500, 8);
		File png = new File(tmp.getRoot(), "fromjpg.png");
		ImageIO.write(StegoPicture.hide(ImageIO.read(jpg), data, PSW.clone()), "png", png);
		assertArrayEquals(data, StegoPicture.reveal(ImageIO.read(png), PSW.clone()));
	}

	@Test(timeout = 60000)
	public void nothingIsFoundWithoutTheRightPassword() throws Exception {
		BufferedImage cover = photo(160, 120, BufferedImage.TYPE_INT_RGB, 2);
		BufferedImage stego = StegoPicture.hide(cover, CrypterTortureTest.data(1000, 1), PSW.clone());
		for (String wrong : new String[] { "stego-password", "x", new String(PSW).toUpperCase() }) {
			expectNothing(stego, wrong);
		}
		expectNothing(cover, new String(PSW)); // a normal picture holds nothing
		expectNothing(photo(160, 120, BufferedImage.TYPE_INT_RGB, 3), new String(PSW));
	}

	@Test(timeout = 60000)
	public void changedPicturesFailCleanly() throws Exception {
		BufferedImage cover = photo(200, 150, BufferedImage.TYPE_INT_RGB, 4);
		byte[] data = CrypterTortureTest.data(2000, 2);
		BufferedImage stego = StegoPicture.hide(cover, data, PSW.clone());
		// saved as JPEG
		File jpg = new File(tmp.getRoot(), "x.jpg");
		ImageIO.write(stego, "jpg", jpg);
		try {
			byte[] got = StegoPicture.reveal(ImageIO.read(jpg), PSW.clone());
			assertFalse("JPEG kept the data unchanged", java.util.Arrays.equals(got, data));
		} catch (CryptoException expected) {
			// usual outcome
		}
		// cropped by one column: other size, other keys
		expectNothing(stego.getSubimage(0, 0, 199, 150), new String(PSW));
		// a few pixels painted over: the hidden SCP2 data would be refused by its own authentication
		BufferedImage painted = ImageIO.read(write(stego, "p.png"));
		for (int x = 0; x < 200; x += 3) {
			painted.setRGB(x, 75, 0xffffff);
		}
		try {
			assertFalse(java.util.Arrays.equals(data, StegoPicture.reveal(painted, PSW.clone())));
		} catch (CryptoException expected) {
			// also fine
		}
	}

	@Test
	public void badCoversAndOversizedDataAreRefused() throws Exception {
		BufferedImage gray = new BufferedImage(100, 100, BufferedImage.TYPE_BYTE_GRAY);
		BufferedImage small = photo(20, 20, BufferedImage.TYPE_INT_RGB, 5);
		Object[][] cases = { { gray, new byte[10], PSW }, { small, new byte[(int) StegoPicture.capacity(20, 20) + 1], PSW },
				{ small, new byte[1], new char[0] }, { null, new byte[1], PSW } };
		for (Object[] c : cases) {
			try {
				StegoPicture.hide((BufferedImage) c[0], (byte[]) c[1], (char[]) c[2]);
				fail("accepted");
			} catch (CryptoException expected) {
				// ok
			}
		}
	}

	// ---------------------------------------------------------------- whole Crypter path

	@Test(timeout = 120000)
	public void filesAndFoldersHiddenInAPictureComeBackIdentical() throws Exception {
		File cover = write(photo(400, 300, BufferedImage.TYPE_INT_RGB, 6), "holiday.jpg.png");
		File file = new File(tmp.newFolder(), "secret notes.txt");
		Files.write(file.toPath(), "città, ñ, 日本\n".getBytes("UTF-8"));
		File folder = tmp.newFolder("my folder");
		Files.write(new File(folder, "a.bin").toPath(), CrypterTortureTest.data(3000, 1));
		new File(folder, "empty").mkdirs();
		new File(folder, "sub").mkdirs();
		Files.write(new File(folder, "sub/b.txt").toPath(), "b".getBytes("UTF-8"));
		for (CryptoProfile p : new CryptoProfile[] { CrypterTortureTest.profile(KdfAlgorithm.ARGON2ID, CipherAlgorithm.AES_256_GCM),
				CrypterTortureTest.profile(KdfAlgorithm.PBKDF2_SHA512, CipherAlgorithm.AES_256_GCM, CipherAlgorithm.CHACHA20_POLY1305,
						CipherAlgorithm.SHUFFLE) }) {
			for (File src : new File[] { file, folder }) {
				File out = FileCrypter.encryptIntoPicture(src, cover, tmp.newFolder(), CryptoKey.of(PSW.clone()), p);
				assertEquals("holiday.jpg.png", out.getName());
				assertTrue(FileCrypter.isPicture(out));
				assertEquals(null, FileCrypter.inspect(out)); // nothing tells it is a ScreepT file
				File dest = tmp.newFolder();
				File back = FileCrypter.decrypt(out, dest, CryptoKey.of(PSW.clone()));
				assertEquals(src.getName(), back.getName());
				LayerMatrixRoundTripTest.assertSameTree(src, back, false);
				assertEquals("only the result in the destination", 1, dest.list().length);

				File wrongDest = tmp.newFolder();
				try {
					FileCrypter.decrypt(out, wrongDest, CryptoKey.of("wrong".toCharArray()));
					fail("wrong password accepted");
				} catch (CryptoException expected) {
					// ok
				}
				assertEquals(0, wrongDest.list().length);
			}
		}
	}

	@Test(timeout = 60000)
	public void tooMuchDataAndPublicKeyModesAreRefusedBeforeWritingAnything() throws Exception {
		File cover = write(photo(40, 30, BufferedImage.TYPE_INT_RGB, 7), "tiny.png");
		File big = new File(tmp.newFolder(), "big.bin");
		Files.write(big.toPath(), CrypterTortureTest.data(5000, 3));
		File dest = tmp.newFolder();
		try {
			FileCrypter.encryptIntoPicture(big, cover, dest, CryptoKey.of(PSW.clone()), CryptoProfile.standard());
			fail("too much data accepted");
		} catch (CryptoException expected) {
			assertTrue(expected.getMessage().contains("at most"));
		}
		try {
			FileCrypter.encryptIntoPicture(big, cover, dest, CryptoKey.of(PSW.clone()), CryptoProfile.forRecipients());
			fail("public key mode accepted");
		} catch (CryptoException expected) {
			// ok
		}
		assertEquals(0, dest.list().length);
	}

	@Test(timeout = 120000)
	public void managerHidesAndFindsThePictureByItself() throws Exception {
		File cover = write(photo(300, 200, BufferedImage.TYPE_INT_RGB, 8), "cat.png");
		File src = new File(tmp.newFolder(), "diary.txt");
		Files.write(src.toPath(), "dear diary".getBytes("UTF-8"));
		ScreeptManagerFileOrFolder m = new ScreeptManagerFileOrFolder(null, null, false);
		m.setCoverPicture(cover);
		File encDir = tmp.newFolder();
		assertTrue(m.crYpt(CryptoMode.SECURE_256, src, encDir, PSW.clone(), null, false).resultOK);
		File png = new File(encDir, "cat.png");
		assertTrue(png.isFile());
		m.setCoverPicture(null);
		File out = tmp.newFolder();
		assertTrue(m.decrYpt(CryptoMode.SECURE_ULTRA, png, out, PSW.clone(), null, false).resultOK);
		assertEquals("dear diary", new String(Files.readAllBytes(new File(out, "diary.txt").toPath()), "UTF-8"));
		assertFalse(m.decrYpt(CryptoMode.SECURE_256, png, tmp.newFolder(), "nope".toCharArray(), null, false).resultOK);
	}

	@Test(timeout = 120000)
	public void bigDataIsSpreadOverCopiesOfThePictureAndComesBack() throws Exception {
		File cover = write(photo(300, 200, BufferedImage.TYPE_INT_RGB, 10), "sea.png");
		File src = new File(tmp.newFolder(), "movie.bin");
		Files.write(src.toPath(), CrypterTortureTest.data(20000, 5));
		CryptoProfile profile = CryptoProfile.standard();
		File copies = FileCrypter.encryptIntoPictures(src, cover, tmp.newFolder(), CryptoKey.of(PSW.clone()), profile, null);
		assertEquals("sea_hidden", copies.getName());
		int count = copies.list().length;
		assertTrue(count >= 4);
		assertTrue(FileCrypter.copiesFor(FileCrypter.estimateHiddenSize(src), StegoPicture.capacity(300, 200)) >= count);

		// from the folder, and from any single copy (names do not matter)
		assertTrue(new File(copies, "sea_0003.png").renameTo(new File(copies, "renamed.png")));
		for (File from : new File[] { copies, new File(copies, "renamed.png") }) {
			File dest = tmp.newFolder();
			File back = FileCrypter.decrypt(from, dest, CryptoKey.of(PSW.clone()));
			LayerMatrixRoundTripTest.assertSameTree(src, back, false);
			assertEquals("only the result in the destination", 1, dest.list().length);
		}

		// the manager: every copy selected, rebuilt once
		ScreeptManagerFileOrFolder m = new ScreeptManagerFileOrFolder(null, null, false);
		File out = tmp.newFolder();
		for (File copy : copies.listFiles()) {
			assertTrue(m.decrYpt(CryptoMode.SECURE_256, copy, out, PSW.clone(), null, false).resultOK);
		}
		assertEquals(1, out.list().length);

		assertTrue(new File(copies, "sea_0002.png").delete());
		File dest = tmp.newFolder();
		try {
			FileCrypter.decrypt(copies, dest, CryptoKey.of(PSW.clone()));
			fail("incomplete set accepted");
		} catch (CryptoException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("copy 2"));
		}
		assertEquals(0, dest.list().length);

		// stopping leaves nothing behind
		File stopped = tmp.newFolder();
		try {
			FileCrypter.encryptIntoPictures(src, cover, stopped, CryptoKey.of(PSW.clone()), profile, (i, n) -> i < 3);
			fail("stop ignored");
		} catch (CryptoException expected) {
			// ok
		}
		assertEquals(0, stopped.list().length);
	}

	/**
	 * The weakness of the v1 format: with the same password and size, the header bits of every picture were in the same
	 * places and never changed, so comparing enough pictures revealed them without the password.
	 */
	@Test(timeout = 120000)
	public void picturesWithTheSamePasswordAndSizeShareNoFixedBits() throws Exception {
		int w = 200, h = 150, pictures = 28;
		Random random = new Random(7);
		boolean[] constant = new boolean[w * h * 3];
		int[] first = new int[w * h * 3];
		java.util.Arrays.fill(constant, true);
		for (int n = 0; n < pictures; n++) {
			BufferedImage cover = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					cover.setRGB(x, y, random.nextInt());
				}
			}
			byte[] data = new byte[600];
			random.nextBytes(data);
			System.arraycopy("SCP2".getBytes("US-ASCII"), 0, data, 0, 4);
			int[] rgb = StegoPicture.hide(cover, data, PSW.clone()).getRGB(0, 0, w, h, null, 0, w);
			for (int s = 0; s < first.length; s++) {
				int bit = (rgb[s / 3] >>> (16 - 8 * (s % 3))) & 1;
				if (n == 0) {
					first[s] = bit;
				} else if (bit != first[s]) {
					constant[s] = false;
				}
			}
		}
		int fixed = 0;
		for (boolean b : constant) {
			if (b) {
				fixed++;
			}
		}
		// v1 gave 96; chance alone gives about 0.001
		assertTrue(fixed + " bits are the same in all the pictures", fixed < 4);
	}

	@Test(timeout = 60000)
	public void theSameCoverDataAndPasswordGiveADifferentSaltEveryTime() throws Exception {
		BufferedImage cover = photo(160, 120, BufferedImage.TYPE_INT_RGB, 11);
		java.util.Set<String> salts = new java.util.HashSet<String>();
		for (int n = 0; n < 8; n++) {
			int[] rgb = StegoPicture.hide(cover, CrypterTortureTest.data(200, 9), PSW.clone()).getRGB(0, 0, 160, 120, null, 0, 160);
			int[] parity = new int[StegoPicture.SALT_BITS];
			for (int s = 0; s < rgb.length * 3; s++) {
				parity[s % StegoPicture.SALT_BITS] ^= (rgb[s / 3] >>> (16 - 8 * (s % 3))) & 1;
			}
			String bits = java.util.Arrays.toString(parity);
			salts.add(bits);
		}
		assertEquals(8, salts.size());
	}

	/** Regression: the salt used to fill the first 128 values, a patch anyone could see on a flat cover. */
	@Test(timeout = 120000)
	public void aFlatCoverShowsNoAlteredPatchWhereAFixedSaltWouldBe() throws Exception {
		int w = 640, h = 480, altered = 0, runs = 12;
		for (int run = 0; run < runs; run++) {
			BufferedImage cover = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
			int[] white = new int[w * h];
			java.util.Arrays.fill(white, 0xffffff);
			cover.setRGB(0, 0, w, h, white, 0, w);
			BufferedImage out = StegoPicture.hide(cover, new byte[1500], PSW);
			for (int slot = 0; slot < 128; slot++) {
				int px = slot / 3;
				if (((out.getRGB(px % w, px / w) >>> (16 - 8 * (slot % 3))) & 0xff) != 255) {
					altered++;
				}
			}
		}
		// about 1 per picture with the data alone, about 64 per picture with a salt written there
		assertTrue("altered values in the first 128: " + altered, altered < runs * 8);
	}

	/** Pictures made before the salt existed: the fixtures were written by the code of ScreepT 0.9.117 */
	@Test(timeout = 120000)
	public void picturesMadeWithTheFirstFormatStillOpen() throws Exception {
		File fixtures = new File("src/test/resources/stego-v1");
		File single = FileCrypter.decrypt(new File(fixtures, "single.png"), tmp.newFolder(), CryptoKey.of("v1-password".toCharArray()));
		assertEquals("note.txt", single.getName());
		assertEquals("hidden with v1", new String(Files.readAllBytes(single.toPath()), "UTF-8"));
		File split = FileCrypter.decrypt(new File(fixtures, "split"), tmp.newFolder(), CryptoKey.of("v1-password".toCharArray()));
		byte[] expected = new byte[2400];
		for (int i = 0; i < expected.length; i++) {
			expected[i] = (byte) i;
		}
		assertArrayEquals(expected, Files.readAllBytes(split.toPath()));
	}

	@Test(timeout = 60000)
	public void hidingPlacesSpreadOverThePicture() throws Exception {
		BufferedImage cover = photo(256, 256, BufferedImage.TYPE_INT_RGB, 9);
		BufferedImage stego = StegoPicture.hide(cover, CrypterTortureTest.data(2000, 4), PSW.clone());
		Map<Integer, Integer> perBand = new TreeMap<Integer, Integer>();
		for (int y = 0; y < 256; y++) {
			for (int x = 0; x < 256; x++) {
				if (cover.getRGB(x, y) != stego.getRGB(x, y)) {
					perBand.merge(y / 32, 1, Integer::sum);
				}
			}
		}
		// 8 horizontal bands: every band has some changes and none has more than twice the average
		assertEquals(8, perBand.size());
		int total = 0;
		for (int v : perBand.values()) {
			total += v;
		}
		for (int v : perBand.values()) {
			assertTrue(perBand.toString(), v < total / 8 * 2);
		}
	}

	private File write(BufferedImage img, String name) throws Exception {
		File f = new File(tmp.getRoot(), name);
		ImageIO.write(img, "png", f);
		return f;
	}

	private static void expectNothing(BufferedImage img, String psw) {
		try {
			StegoPicture.reveal(img, psw.toCharArray());
			fail("data found with '" + psw + "'");
		} catch (CryptoException expected) {
			// ok
		}
	}
}
