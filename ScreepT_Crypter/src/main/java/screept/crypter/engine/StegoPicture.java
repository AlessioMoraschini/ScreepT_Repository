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

import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.BitSet;

/**
 * Steganography: hides already encrypted data in the least significant bits of a colour picture, which stays a
 * normal looking picture (saved as PNG, lossless).
 * <ul>
 * <li>Salt: every picture gets its own, made from a walk over the cover and from fresh random bytes. It is not written in
 * one place (that would leave a patch of altered values visible on smooth covers): bit n is the parity of the last bits of
 * all the colour values whose index is n modulo {@value #SALT_BITS}, so setting it moves at most one value, anywhere in
 * the picture. Reading it needs nothing: the receiver never needs the clean cover.</li>
 * <li>Keys: Argon2id(password, salt of the picture and its size) gives a position key and a whitening key, so without the
 * password nobody can tell where the bits are, and the extracted bits look random (no magic, no length in clear). Two
 * pictures made with the same password share nothing.</li>
 * <li>Positions: a keyed Fisher-Yates over all the R, G, B values; at most one bit every {@value #SLOTS_PER_BIT} values
 * (low payload makes statistical detection much harder).</li>
 * <li>Embedding by LSB matching: a value whose last bit is wrong moves randomly by +1 or -1 (never the plain LSB
 * replacement, which classic tests detect).</li>
 * </ul>
 * The data hidden is meant to be a SCP2 container: it carries its own authentication, so a wrong password, a picture
 * without hidden data or a picture changed afterwards (resized, saved as JPEG...) always ends in a clean error.
 * <p>
 * Pictures of the first format (v1, up to ScreepT 0.9.117: no salt, keys from password and size only) are still read. They
 * are never written any more: with a reused password they could be told apart from normal pictures.
 */
public final class StegoPicture {

	public static final int SLOTS_PER_BIT = 4;
	/** Biggest picture accepted (memory: one int per colour value). */
	public static final long MAX_PIXELS = 24_000_000L;
	/** Bits of the per picture salt, each one the parity of an interleaved group of colour values. */
	static final int SALT_BITS = 128;
	private static final int WALK_STEPS = 1 << 16;
	private static final int SALT_ATTEMPTS = 8;
	private static final byte[] MAGIC_V1 = { 'S', 'P', 'I', 'C' };
	private static final byte[] MAGIC = { 'S', 'P', 'I', '2' };
	private static final int FRAME_BYTES = MAGIC.length + 4;
	private static final int KDF_COST = Argon2.cost(16, 3, 4);
	private static final SecureRandom RANDOM = new SecureRandom();

	private StegoPicture() {
	}

	/** Bytes that a picture of this size can hide. */
	public static long capacity(int width, int height) {
		long slots = (long) width * height * 3;
		return slots < 4 * SALT_BITS ? 0 : Math.max(0, slots / SLOTS_PER_BIT / 8 - FRAME_BYTES);
	}

	/** A copy of the cover (as RGB, alpha dropped) with the data hidden in it. */
	public static BufferedImage hide(BufferedImage cover, byte[] data, char[] password) throws CryptoException {
		check(cover);
		int w = cover.getWidth(), h = cover.getHeight();
		if (data.length > capacity(w, h)) {
			throw new CryptoException("The picture can hide at most " + (capacity(w, h) / 1024) + " KB: choose a bigger picture or less data");
		}
		int[] rgb = cover.getRGB(0, 0, w, h, null, 0, w);
		for (int attempt = 0; attempt < SALT_ATTEMPTS; attempt++) {
			int[] work = rgb.clone();
			if (tryHide(work, w, h, data, password)) {
				BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
				out.setRGB(0, 0, w, h, work, 0, w);
				return out;
			}
		}
		throw new CryptoException("The picture is too small for this data: choose a bigger picture");
	}

	/** False if a salt bit could not be set because the data took every value of its group (only tiny, full pictures). */
	private static boolean tryHide(int[] rgb, int w, int h, byte[] data, char[] password) throws CryptoException {
		byte[] salt = newSalt(rgb, w, h);
		byte[][] keys = keys(password, w, h, salt);
		byte[] frame = new byte[FRAME_BYTES + data.length];
		try {
			System.arraycopy(MAGIC, 0, frame, 0, 4);
			frame[4] = (byte) (data.length >>> 24);
			frame[5] = (byte) (data.length >>> 16);
			frame[6] = (byte) (data.length >>> 8);
			frame[7] = (byte) data.length;
			System.arraycopy(data, 0, frame, FRAME_BYTES, data.length);
			ChaCha20Poly1305Layer.xor(keys[1], new byte[12], 0, frame, frame.length); // whitening
			int slots = w * h * 3;
			BitSet taken = new BitSet(slots);
			Positions pos = new Positions(keys[0], slots);
			for (int i = 0; i < frame.length * 8; i++) {
				int slot = pos.next();
				taken.set(slot);
				embed(rgb, slot, (frame[i >>> 3] >>> (7 - (i & 7))) & 1);
			}
			pos.wipe();
			return writeSalt(rgb, taken, salt);
		} finally {
			Arrays.fill(frame, (byte) 0);
			Arrays.fill(keys[0], (byte) 0);
			Arrays.fill(keys[1], (byte) 0);
		}
	}

	private static int lsb(int[] rgb, int slot) {
		return (rgb[slot / 3] >>> (16 - 8 * (slot % 3))) & 1;
	}

	private static byte[] readSalt(int[] rgb) {
		byte[] salt = new byte[SALT_BITS / 8];
		for (int slot = 0, n = rgb.length * 3; slot < n; slot++) {
			int bit = slot & (SALT_BITS - 1);
			salt[bit >>> 3] ^= lsb(rgb, slot) << (7 - (bit & 7));
		}
		return salt;
	}

	/** Fixes the parity of every group that does not match, moving one random value that holds no data. */
	private static boolean writeSalt(int[] rgb, BitSet taken, byte[] salt) {
		byte[] now = readSalt(rgb);
		int slots = rgb.length * 3;
		for (int bit = 0; bit < SALT_BITS; bit++) {
			if ((((now[bit >>> 3] ^ salt[bit >>> 3]) >>> (7 - (bit & 7))) & 1) == 0) {
				continue;
			}
			int size = (slots - bit + SALT_BITS - 1) / SALT_BITS;
			int from = RANDOM.nextInt(size), slot = -1;
			for (int k = 0; k < size && slot < 0; k++) {
				int candidate = bit + (from + k) % size * SALT_BITS;
				if (!taken.get(candidate)) {
					slot = candidate;
				}
			}
			if (slot < 0) {
				return false;
			}
			embed(rgb, slot, lsb(rgb, slot) ^ 1);
		}
		return true;
	}

	/** LSB matching: a colour value whose last bit is not the wanted one moves by one, up or down at random. */
	private static void embed(int[] rgb, int slot, int bit) {
		int px = slot / 3, shift = 16 - 8 * (slot % 3);
		int v = (rgb[px] >>> shift) & 0xff;
		if ((v & 1) != bit) {
			v = v == 0 ? 1 : v == 255 ? 254 : v + (RANDOM.nextBoolean() ? 1 : -1);
			rgb[px] = (rgb[px] & ~(0xff << shift)) | (v << shift);
		}
	}

	/**
	 * The salt of one picture: a walk over the cover where every pixel read decides where the next step lands, hashed
	 * together with fresh random bytes. The random bytes are what makes two pictures from the same cover unrelated.
	 */
	private static byte[] newSalt(int[] rgb, int w, int h) throws CryptoException {
		MessageDigest md = sha256();
		md.update("SCP2/stego/v2/salt".getBytes(StandardCharsets.US_ASCII));
		md.update(size(w, h));
		byte[] fresh = new byte[32];
		RANDOM.nextBytes(fresh);
		int n = rgb.length;
		int i = (int) ((((fresh[0] & 0x7fL) << 24) | ((fresh[1] & 0xff) << 16) | ((fresh[2] & 0xff) << 8) | (fresh[3] & 0xff)) % n);
		int acc = 0;
		for (int step = Math.min(n, WALK_STEPS); step > 0; step--) {
			int px = rgb[i] & 0xffffff;
			acc = Integer.rotateLeft(acc, 7) ^ px;
			md.update((byte) (acc >>> 16));
			md.update((byte) (acc >>> 8));
			md.update((byte) acc);
			int jump = ((acc ^ step) * 0x9E3779B1) >>> 1;
			i = (int) ((i + 1L + jump % n) % n);
		}
		md.update(fresh);
		return Arrays.copyOf(md.digest(), SALT_BITS / 8);
	}

	/** The hidden data; CryptoException if the password is wrong or the picture holds nothing. */
	public static byte[] reveal(BufferedImage img, char[] password) throws CryptoException {
		check(img);
		int w = img.getWidth(), h = img.getHeight();
		int[] rgb = img.getRGB(0, 0, w, h, null, 0, w);
		if (capacity(w, h) > 0) {
			byte[] data = tryReveal(rgb, w, h, keys(password, w, h, readSalt(rgb)), MAGIC);
			if (data != null) {
				return data;
			}
		}
		// nothing with a salt: it may be a picture made by an older ScreepT
		byte[] data = tryReveal(rgb, w, h, keys(password, w, h, null), MAGIC_V1);
		if (data == null) {
			throw new CryptoException("No hidden data found in this picture (or wrong password)");
		}
		return data;
	}

	/** The data behind these keys, or null if they are not the keys of this picture. Wipes the keys. */
	private static byte[] tryReveal(int[] rgb, int w, int h, byte[][] keys, byte[] magic) throws CryptoException {
		Positions pos = new Positions(keys[0], w * h * 3);
		try {
			if ((long) FRAME_BYTES * 8 > (long) w * h * 3) {
				return null;
			}
			byte[] frame = read(rgb, pos, FRAME_BYTES);
			ChaCha20Poly1305Layer.xor(keys[1], new byte[12], 0, frame, FRAME_BYTES);
			long len = ((frame[4] & 0xffL) << 24) | ((frame[5] & 0xff) << 16) | ((frame[6] & 0xff) << 8) | (frame[7] & 0xff);
			long max = (long) w * h * 3 / SLOTS_PER_BIT / 8 - FRAME_BYTES;
			if (!MessageDigest.isEqual(Arrays.copyOf(frame, 4), magic) || len > max) {
				return null;
			}
			// the whitening keystream is continuous: read the rest and decode the whole frame again
			byte[] all = new byte[(int) (FRAME_BYTES + len)];
			System.arraycopy(read(rgb, pos, (int) len), 0, all, FRAME_BYTES, (int) len);
			ChaCha20Poly1305Layer.xor(keys[1], new byte[12], 0, all, all.length);
			return Arrays.copyOfRange(all, FRAME_BYTES, all.length);
		} finally {
			pos.wipe();
			Arrays.fill(keys[0], (byte) 0);
			Arrays.fill(keys[1], (byte) 0);
		}
	}

	private static byte[] read(int[] rgb, Positions pos, int n) {
		byte[] out = new byte[n];
		for (int i = 0; i < n * 8; i++) {
			int slot = pos.next();
			int bit = (rgb[slot / 3] >>> (16 - 8 * (slot % 3))) & 1;
			out[i >>> 3] |= bit << (7 - (i & 7));
		}
		return out;
	}

	private static void check(BufferedImage img) throws CryptoException {
		if (img == null) {
			throw new CryptoException("The picture cannot be read");
		}
		if (img.getColorModel().getNumColorComponents() < 3) {
			throw new CryptoException("Use a colour picture (grey pictures would show the hidden data)");
		}
		if ((long) img.getWidth() * img.getHeight() > MAX_PIXELS) {
			throw new CryptoException("The picture is too big (at most " + MAX_PIXELS / 1000000 + " megapixels)");
		}
		if ((long) img.getWidth() * img.getHeight() * 3 * 4 > Runtime.getRuntime().maxMemory() / 3) {
			throw new CryptoException("Not enough memory for a picture this big");
		}
	}

	/**
	 * [position key, whitening key] from the password, the size of the picture and its salt; a null salt gives the keys of
	 * the v1 format, which had none.
	 */
	private static byte[][] keys(char[] password, int w, int h, byte[] pictureSalt) throws CryptoException {
		if (password == null || password.length == 0) {
			throw new CryptoException("The password is empty");
		}
		MessageDigest md = sha256();
		md.update((pictureSalt == null ? "SCP2/stego/v1" : "SCP2/stego/v2").getBytes(StandardCharsets.US_ASCII));
		md.update(size(w, h));
		if (pictureSalt != null) {
			md.update(pictureSalt);
		}
		byte[] m = KdfAlgorithm.ARGON2ID.derive(password, Arrays.copyOf(md.digest(), 16), KDF_COST, 64);
		byte[][] k = { Arrays.copyOf(m, 32), Arrays.copyOfRange(m, 32, 64) };
		Arrays.fill(m, (byte) 0);
		return k;
	}

	private static byte[] size(int w, int h) {
		return new byte[] { (byte) (w >>> 24), (byte) (w >>> 16), (byte) (w >>> 8), (byte) w, (byte) (h >>> 24), (byte) (h >>> 16),
				(byte) (h >>> 8), (byte) h };
	}

	private static MessageDigest sha256() throws CryptoException {
		try {
			return MessageDigest.getInstance("SHA-256");
		} catch (NoSuchAlgorithmException e) {
			throw new CryptoException("SHA-256 missing", e);
		}
	}

	/** Keyed partial Fisher-Yates over the colour values: every slot at most once, unpredictable without the key. */
	private static final class Positions {
		private final int[] perm;
		private final int[] state;
		private final int[] block = new int[16];
		private int used = 16;
		private int i = 0;

		Positions(byte[] key, int slots) {
			perm = new int[slots];
			for (int k = 0; k < perm.length; k++) {
				perm[k] = k;
			}
			state = ChaCha20Poly1305Layer.initState(key, new byte[12], 0);
		}

		int next() {
			int j = i + bounded(perm.length - i);
			int v = perm[j];
			perm[j] = perm[i];
			perm[i] = v;
			i++;
			return v;
		}

		private int bounded(int bound) {
			int bits, val;
			do {
				bits = nextInt() >>> 1;
				val = bits % bound;
			} while (bits - val + (bound - 1) < 0);
			return val;
		}

		private int nextInt() {
			if (used == 16) {
				ChaCha20Poly1305Layer.block(state, block);
				state[12]++;
				used = 0;
			}
			return block[used++];
		}

		void wipe() {
			Arrays.fill(perm, 0);
			Arrays.fill(state, 0);
			Arrays.fill(block, 0);
		}
	}
}
