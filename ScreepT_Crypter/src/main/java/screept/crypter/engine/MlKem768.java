/*******************************************************************************
 * Copyright (c) 2026 AM-Design-Development
 *******************************************************************************/
package screept.crypter.engine;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

/**
 * ML-KEM-768, the post-quantum key encapsulation mechanism of NIST FIPS 203, in pure Java. Checked against the official
 * NIST ACVP test vectors (see MlKem768Test).
 * <p>
 * Never used alone: {@link Recipients} always combines it with X25519, so a mistake here does not make a file weaker
 * than one sealed with X25519 only. The arithmetic avoids divisions and branches on secret values, but nobody has
 * measured what the JVM makes of it: no constant-time claim.
 */
final class MlKem768 {

	static final int SEED_BYTES = 64;
	static final int PUBLIC_KEY_BYTES = 1184;
	static final int CIPHERTEXT_BYTES = 1088;
	static final int SECRET_BYTES = 32;

	private static final int N = 256;
	private static final int Q = 3329;
	private static final int K = 3;
	private static final int DU = 10;
	private static final int DV = 4;
	private static final int POLY_BYTES = 384;
	private static final int PKE_SECRET_BYTES = K * POLY_BYTES;
	static final int DECAPS_KEY_BYTES = PKE_SECRET_BYTES + PUBLIC_KEY_BYTES + 64;

	private static final int[] ZETAS = new int[128];
	private static final int[] GAMMAS = new int[128];
	static {
		for (int i = 0; i < 128; i++) {
			int reversed = Integer.reverse(i) >>> 25;
			ZETAS[i] = power(17, reversed);
			GAMMAS[i] = power(17, 2 * reversed + 1);
		}
	}

	private static final SecureRandom RANDOM = new SecureRandom();

	private MlKem768() {
	}

	/** Ciphertext and the secret it carries. */
	static final class Encapsulation {
		final byte[] ciphertext;
		final byte[] secret;

		Encapsulation(byte[] ciphertext, byte[] secret) {
			this.ciphertext = ciphertext;
			this.secret = secret;
		}
	}

	static byte[] newSeed() {
		byte[] seed = new byte[SEED_BYTES];
		RANDOM.nextBytes(seed);
		return seed;
	}

	/** The public (encapsulation) key that belongs to a 64 byte seed (d followed by z). */
	static byte[] publicKey(byte[] seed) {
		byte[] dk = decapsulationKey(seed);
		byte[] ek = Arrays.copyOfRange(dk, PKE_SECRET_BYTES, PKE_SECRET_BYTES + PUBLIC_KEY_BYTES);
		Arrays.fill(dk, (byte) 0);
		return ek;
	}

	/** ML-KEM.KeyGen_internal: the full decapsulation key, which contains the public key. */
	static byte[] decapsulationKey(byte[] seed) {
		if (seed.length != SEED_BYTES) {
			throw new IllegalArgumentException("The seed is 64 bytes");
		}
		byte[] g = Keccak.sha3_512(Arrays.copyOf(seed, 32), new byte[] { K });
		byte[] rho = Arrays.copyOf(g, 32), sigma = Arrays.copyOfRange(g, 32, 64);
		int[][] s = new int[K][], e = new int[K][];
		int counter = 0;
		for (int i = 0; i < K; i++) {
			s[i] = ntt(noise(sigma, counter++));
		}
		for (int i = 0; i < K; i++) {
			e[i] = ntt(noise(sigma, counter++));
		}
		byte[] dk = new byte[DECAPS_KEY_BYTES];
		byte[] ek = new byte[PUBLIC_KEY_BYTES];
		for (int i = 0; i < K; i++) {
			int[] t = e[i];
			for (int j = 0; j < K; j++) {
				multiplyAdd(t, sample(rho, j, i), s[j]);
			}
			encode(t, 12, ek, i * POLY_BYTES);
			encode(s[i], 12, dk, i * POLY_BYTES);
		}
		System.arraycopy(rho, 0, ek, PKE_SECRET_BYTES, 32);
		System.arraycopy(ek, 0, dk, PKE_SECRET_BYTES, PUBLIC_KEY_BYTES);
		System.arraycopy(Keccak.sha3_256(ek), 0, dk, PKE_SECRET_BYTES + PUBLIC_KEY_BYTES, 32);
		System.arraycopy(seed, 32, dk, DECAPS_KEY_BYTES - 32, 32);
		Arrays.fill(g, (byte) 0);
		Arrays.fill(sigma, (byte) 0);
		for (int[] poly : s) {
			Arrays.fill(poly, 0);
		}
		return dk;
	}

	/** The input check of FIPS 203 for a public key: right length, every coefficient below q. */
	static boolean isValidPublicKey(byte[] ek) {
		if (ek == null || ek.length != PUBLIC_KEY_BYTES) {
			return false;
		}
		for (int i = 0; i < PKE_SECRET_BYTES; i += 3) {
			int a = (ek[i] & 0xff) | (ek[i + 1] & 0x0f) << 8, b = (ek[i + 1] & 0xf0) >> 4 | (ek[i + 2] & 0xff) << 4;
			if (a >= Q || b >= Q) {
				return false;
			}
		}
		return true;
	}

	static Encapsulation encapsulate(byte[] ek) throws CryptoException {
		byte[] m = new byte[32];
		RANDOM.nextBytes(m);
		try {
			return encapsulate(ek, m);
		} finally {
			Arrays.fill(m, (byte) 0);
		}
	}

	/** ML-KEM.Encaps_internal; the randomness is a parameter only for the test vectors. */
	static Encapsulation encapsulate(byte[] ek, byte[] m) throws CryptoException {
		if (!isValidPublicKey(ek)) {
			throw new CryptoException("Invalid public key");
		}
		byte[] g = Keccak.sha3_512(m, Keccak.sha3_256(ek));
		byte[] r = Arrays.copyOfRange(g, 32, 64);
		Encapsulation out = new Encapsulation(encrypt(ek, m, r), Arrays.copyOf(g, 32));
		Arrays.fill(g, (byte) 0);
		Arrays.fill(r, (byte) 0);
		return out;
	}

	/**
	 * ML-KEM.Decaps_internal. A ciphertext that was not made for this key, or was modified, gives an unrelated secret
	 * instead of an error (implicit rejection).
	 */
	static byte[] decapsulate(byte[] dk, byte[] ciphertext) {
		if (dk.length != DECAPS_KEY_BYTES || ciphertext.length != CIPHERTEXT_BYTES) {
			throw new IllegalArgumentException("Wrong key or ciphertext length");
		}
		byte[] ek = Arrays.copyOfRange(dk, PKE_SECRET_BYTES, PKE_SECRET_BYTES + PUBLIC_KEY_BYTES);
		byte[] h = Arrays.copyOfRange(dk, PKE_SECRET_BYTES + PUBLIC_KEY_BYTES, DECAPS_KEY_BYTES - 32);
		byte[] z = Arrays.copyOfRange(dk, DECAPS_KEY_BYTES - 32, DECAPS_KEY_BYTES);
		byte[] m = decrypt(dk, ciphertext);
		byte[] g = Keccak.sha3_512(m, h);
		byte[] r = Arrays.copyOfRange(g, 32, 64);
		byte[] rejected = Keccak.shake256(32, z, ciphertext);
		byte[] again = encrypt(ek, m, r);
		int keep = MessageDigest.isEqual(again, ciphertext) ? 0xff : 0;
		byte[] secret = new byte[32];
		for (int i = 0; i < 32; i++) {
			secret[i] = (byte) ((g[i] & keep) | (rejected[i] & ~keep));
		}
		for (byte[] b : new byte[][] { z, m, g, r, rejected, again }) {
			Arrays.fill(b, (byte) 0);
		}
		return secret;
	}

	private static byte[] encrypt(byte[] ek, byte[] m, byte[] r) {
		byte[] rho = Arrays.copyOfRange(ek, PKE_SECRET_BYTES, PUBLIC_KEY_BYTES);
		int[][] y = new int[K][];
		int counter = 0;
		for (int i = 0; i < K; i++) {
			y[i] = ntt(noise(r, counter++));
		}
		byte[] c = new byte[CIPHERTEXT_BYTES];
		for (int i = 0; i < K; i++) {
			int[] u = new int[N];
			for (int j = 0; j < K; j++) {
				multiplyAdd(u, sample(rho, i, j), y[j]); // the transpose of the matrix of key generation
			}
			inverseNtt(u);
			int[] e1 = noise(r, counter++);
			for (int n = 0; n < N; n++) {
				u[n] = compress(reduce(u[n] + e1[n]), DU);
			}
			encode(u, DU, c, i * 32 * DU);
		}
		int[] v = new int[N];
		for (int j = 0; j < K; j++) {
			multiplyAdd(v, decode(ek, j * POLY_BYTES, 12), y[j]);
		}
		inverseNtt(v);
		int[] e2 = noise(r, counter);
		for (int n = 0; n < N; n++) {
			int bit = (m[n >>> 3] >>> (n & 7)) & 1;
			v[n] = compress(reduce(v[n] + e2[n] + (-bit & ((Q + 1) / 2))), DV);
		}
		encode(v, DV, c, K * 32 * DU);
		for (int[] poly : y) {
			Arrays.fill(poly, 0);
		}
		return c;
	}

	private static byte[] decrypt(byte[] dk, byte[] c) {
		int[] product = new int[N];
		for (int j = 0; j < K; j++) {
			int[] u = decode(c, j * 32 * DU, DU);
			for (int n = 0; n < N; n++) {
				u[n] = decompress(u[n], DU);
			}
			int[] s = decode(dk, j * POLY_BYTES, 12);
			multiplyAdd(product, s, ntt(u));
			Arrays.fill(s, 0);
		}
		inverseNtt(product);
		int[] v = decode(c, K * 32 * DU, DV);
		byte[] m = new byte[32];
		for (int n = 0; n < N; n++) {
			m[n >>> 3] |= compress(reduce(decompress(v[n], DV) - product[n] + Q), 1) << (n & 7);
		}
		Arrays.fill(product, 0);
		return m;
	}

	/** x mod q for 0 <= x < 2^31, without a division. */
	private static int reduce(long x) {
		int r = (int) (x - ((x * 20642678L) >>> 36) * Q) - Q;
		r += (r >> 31) & Q;
		return r;
	}

	/** round(2^d / q * x) mod 2^d, with the division done as a multiplication (exact over this range). */
	private static int compress(int x, int d) {
		return (int) ((((long) (x << d) + Q / 2) * 10321340L) >>> 35) & ((1 << d) - 1);
	}

	private static int decompress(int y, int d) {
		return (y * Q + (1 << (d - 1))) >>> d;
	}

	private static int[] ntt(int[] f) {
		int k = 1;
		for (int len = 128; len >= 2; len >>= 1) {
			for (int start = 0; start < N; start += 2 * len) {
				int zeta = ZETAS[k++];
				for (int j = start; j < start + len; j++) {
					int t = reduce(zeta * f[j + len]);
					f[j + len] = reduce(f[j] - t + Q);
					f[j] = reduce(f[j] + t);
				}
			}
		}
		return f;
	}

	private static void inverseNtt(int[] f) {
		int k = 127;
		for (int len = 2; len <= 128; len <<= 1) {
			for (int start = 0; start < N; start += 2 * len) {
				int zeta = ZETAS[k--];
				for (int j = start; j < start + len; j++) {
					int t = f[j];
					f[j] = reduce(t + f[j + len]);
					f[j + len] = reduce(zeta * (f[j + len] - t + Q));
				}
			}
		}
		for (int n = 0; n < N; n++) {
			f[n] = reduce(f[n] * 3303); // 128^-1 mod q
		}
	}

	/** sum += a * b, all three in the NTT domain. */
	private static void multiplyAdd(int[] sum, int[] a, int[] b) {
		for (int i = 0; i < 128; i++) {
			int a0 = a[2 * i], a1 = a[2 * i + 1], b0 = b[2 * i], b1 = b[2 * i + 1];
			sum[2 * i] = reduce(sum[2 * i] + a0 * b0 + reduce(a1 * b1) * GAMMAS[i]);
			sum[2 * i + 1] = reduce(sum[2 * i + 1] + a0 * b1 + a1 * b0);
		}
	}

	/** One entry of the public matrix, in the NTT domain, by rejection sampling on SHAKE128(rho, first, second). */
	private static int[] sample(byte[] rho, int first, int second) {
		Keccak xof = Keccak.shake128().absorb(rho).absorb(new byte[] { (byte) first, (byte) second });
		int[] out = new int[N];
		byte[] block = new byte[168];
		int n = 0;
		while (n < N) {
			xof.squeeze(block);
			for (int i = 0; i < block.length && n < N; i += 3) {
				int d1 = (block[i] & 0xff) | (block[i + 1] & 0x0f) << 8, d2 = (block[i + 1] & 0xf0) >> 4 | (block[i + 2] & 0xff) << 4;
				if (d1 < Q) {
					out[n++] = d1;
				}
				if (d2 < Q && n < N) {
					out[n++] = d2;
				}
			}
		}
		return out;
	}

	/** A polynomial with small coefficients (centered binomial, eta = 2) from PRF(seed, counter). */
	private static int[] noise(byte[] seed, int counter) {
		byte[] bytes = Keccak.shake256(128, seed, new byte[] { (byte) counter });
		int[] out = new int[N];
		for (int n = 0; n < N; n++) {
			int nibble = bytes[n >>> 1] >>> ((n & 1) << 2);
			int x = (nibble & 1) + ((nibble >>> 1) & 1) - ((nibble >>> 2) & 1) - ((nibble >>> 3) & 1);
			out[n] = x + ((x >> 31) & Q);
		}
		Arrays.fill(bytes, (byte) 0);
		return out;
	}

	private static void encode(int[] f, int d, byte[] out, int offset) {
		int buffer = 0, bits = 0;
		for (int n = 0; n < N; n++) {
			buffer |= f[n] << bits;
			for (bits += d; bits >= 8; bits -= 8) {
				out[offset++] = (byte) buffer;
				buffer >>>= 8;
			}
		}
	}

	private static int[] decode(byte[] in, int offset, int d) {
		int[] out = new int[N];
		int buffer = 0, bits = 0;
		for (int n = 0; n < N; n++) {
			for (; bits < d; bits += 8) {
				buffer |= (in[offset++] & 0xff) << bits;
			}
			int v = buffer & ((1 << d) - 1);
			out[n] = d == 12 ? reduce(v) : v;
			buffer >>>= d;
			bits -= d;
		}
		return out;
	}

	private static int power(int base, int exponent) {
		int out = 1;
		for (int i = 0; i < exponent; i++) {
			out = out * base % Q;
		}
		return out;
	}
}
