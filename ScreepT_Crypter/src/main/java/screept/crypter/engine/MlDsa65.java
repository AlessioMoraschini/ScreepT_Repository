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

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

/**
 * ML-DSA-65 (FIPS 204, "Dilithium"): a signature that a quantum computer is not known to break. Written here from the standard,
 * with no library, like {@link MlKem768}; checked against the official NIST test vectors but not audited by anybody else.
 * Plain (not constant time) integer code: fine for signing events of a chat, not for hostile shared hardware.
 */
public final class MlDsa65 {

	public static final int PUBLIC_KEY_BYTES = 1952;
	public static final int SECRET_KEY_BYTES = 4032;
	public static final int SIGNATURE_BYTES = 3309;

	private static final int Q = 8380417;
	private static final int N = 256;
	private static final int K = 6;
	private static final int L = 5;
	private static final int ETA = 4;
	private static final int TAU = 49;
	private static final int BETA = TAU * ETA;
	private static final int OMEGA = 55;
	private static final int D = 13;
	private static final int GAMMA1 = 1 << 19;
	private static final int GAMMA2 = (Q - 1) / 32;
	private static final int C_TILDE = 48;
	private static final int N_INV = 8347681;
	private static final SecureRandom RANDOM = new SecureRandom();
	private static final int[] ZETAS = new int[N];

	static {
		for (int k = 0; k < N; k++) {
			ZETAS[k] = (int) power(1753, Integer.reverse(k) >>> 24);
		}
	}

	private MlDsa65() {
	}

	// ------------------------------------------------------------------------------------------ public

	/** {pk, sk} of a new random key pair */
	public static byte[][] generate() {
		byte[] seed = new byte[32];
		RANDOM.nextBytes(seed);
		return keyPair(seed);
	}

	/** {pk, sk} from a 32 byte seed (the "xi" of the standard) */
	public static byte[][] keyPair(byte[] seed) {
		byte[] expanded = Keccak.shake256(128, seed, new byte[] { K, L });
		byte[] rho = Arrays.copyOfRange(expanded, 0, 32);
		byte[] rhoPrime = Arrays.copyOfRange(expanded, 32, 96);
		byte[] key = Arrays.copyOfRange(expanded, 96, 128);
		int[][][] a = expandA(rho);
		int[][] s1 = new int[L][];
		int[][] s2 = new int[K][];
		for (int r = 0; r < L; r++) {
			s1[r] = boundedPoly(rhoPrime, r);
		}
		for (int r = 0; r < K; r++) {
			s2[r] = boundedPoly(rhoPrime, r + L);
		}
		int[][] s1Hat = ntt(s1);
		byte[] pk = new byte[PUBLIC_KEY_BYTES];
		System.arraycopy(rho, 0, pk, 0, 32);
		int[][] t0 = new int[K][];
		for (int i = 0; i < K; i++) {
			int[] t = invNtt(multiplyRow(a[i], s1Hat));
			int[] t1 = new int[N];
			t0[i] = new int[N];
			for (int j = 0; j < N; j++) {
				int v = add(t[j], s2[i][j]);
				int low = v & 8191;
				if (low > 4096) {
					low -= 8192;
				}
				t0[i][j] = low;
				t1[j] = (v - low) >> D;
			}
			pack(t1, 10, pk, 32 + i * 320);
		}
		byte[] tr = Keccak.shake256(64, pk);
		byte[] sk = new byte[SECRET_KEY_BYTES];
		System.arraycopy(rho, 0, sk, 0, 32);
		System.arraycopy(key, 0, sk, 32, 32);
		System.arraycopy(tr, 0, sk, 64, 64);
		int at = 128;
		for (int r = 0; r < L; r++) {
			packShifted(s1[r], ETA, 4, sk, at);
			at += 128;
		}
		for (int r = 0; r < K; r++) {
			packShifted(s2[r], ETA, 4, sk, at);
			at += 128;
		}
		for (int r = 0; r < K; r++) {
			packShifted(t0[r], 1 << (D - 1), 13, sk, at);
			at += 416;
		}
		return new byte[][] { pk, sk };
	}

	/** Signs {@code message} (hedged: fresh randomness every time). {@code context}: up to 255 bytes that the verifier must give too */
	public static byte[] sign(byte[] secretKey, byte[] message, byte[] context) {
		byte[] rnd = new byte[32];
		RANDOM.nextBytes(rnd);
		return sign(secretKey, message, context, rnd);
	}

	static byte[] sign(byte[] sk, byte[] message, byte[] context, byte[] rnd) {
		if (sk.length != SECRET_KEY_BYTES) {
			throw new IllegalArgumentException("Bad secret key");
		}
		byte[] rho = Arrays.copyOfRange(sk, 0, 32);
		byte[] key = Arrays.copyOfRange(sk, 32, 64);
		byte[] tr = Arrays.copyOfRange(sk, 64, 128);
		int[][] s1 = new int[L][N];
		int[][] s2 = new int[K][N];
		int[][] t0 = new int[K][N];
		int at = 128;
		for (int r = 0; r < L; r++) {
			unpackShifted(sk, at, ETA, 4, s1[r]);
			at += 128;
		}
		for (int r = 0; r < K; r++) {
			unpackShifted(sk, at, ETA, 4, s2[r]);
			at += 128;
		}
		for (int r = 0; r < K; r++) {
			unpackShifted(sk, at, 1 << (D - 1), 13, t0[r]);
			at += 416;
		}
		int[][] s1Hat = ntt(s1);
		int[][] s2Hat = ntt(s2);
		int[][] t0Hat = ntt(t0);
		int[][][] a = expandA(rho);
		byte[] mu = Keccak.shake256(64, tr, wrap(message, context));
		byte[] rhoSecond = Keccak.shake256(64, key, rnd, mu);
		int kappa = 0;
		while (true) {
			int[][] y = new int[L][];
			for (int r = 0; r < L; r++) {
				y[r] = maskPoly(rhoSecond, kappa + r);
			}
			kappa += L;
			int[][] yHat = ntt(y);
			int[][] w = new int[K][];
			int[][] w1 = new int[K][N];
			for (int i = 0; i < K; i++) {
				w[i] = invNtt(multiplyRow(a[i], yHat));
				for (int j = 0; j < N; j++) {
					w1[i][j] = highBits(w[i][j]);
				}
			}
			byte[] cTilde = Keccak.shake256(C_TILDE, mu, w1Encode(w1));
			int[] cHat = ntt(sampleInBall(cTilde));
			int[][] z = new int[L][N];
			boolean reject = false;
			for (int r = 0; r < L && !reject; r++) {
				int[] cs1 = invNtt(pointwise(cHat, s1Hat[r]));
				for (int j = 0; j < N; j++) {
					z[r][j] = add(y[r][j], cs1[j]);
				}
				reject = norm(z[r]) >= GAMMA1 - BETA;
			}
			if (reject) {
				continue;
			}
			int[][] wMinusCs2 = new int[K][N];
			for (int i = 0; i < K && !reject; i++) {
				int[] cs2 = invNtt(pointwise(cHat, s2Hat[i]));
				int low = 0;
				for (int j = 0; j < N; j++) {
					wMinusCs2[i][j] = sub(w[i][j], cs2[j]);
					low = Math.max(low, Math.abs(lowBits(wMinusCs2[i][j])));
				}
				reject = low >= GAMMA2 - BETA;
			}
			if (reject) {
				continue;
			}
			boolean[][] hint = new boolean[K][N];
			int ones = 0;
			for (int i = 0; i < K && !reject; i++) {
				int[] ct0 = invNtt(pointwise(cHat, t0Hat[i]));
				if (norm(ct0) >= GAMMA2) {
					reject = true;
					break;
				}
				for (int j = 0; j < N; j++) {
					// r = w - cs2 + ct0 and r + z = w - cs2 with z = -ct0: a hint if the high bits differ
					int r = add(wMinusCs2[i][j], ct0[j]);
					if (highBits(r) != highBits(wMinusCs2[i][j])) {
						hint[i][j] = true;
						ones++;
					}
				}
			}
			if (reject || ones > OMEGA) {
				continue;
			}
			byte[] sig = new byte[SIGNATURE_BYTES];
			System.arraycopy(cTilde, 0, sig, 0, C_TILDE);
			for (int r = 0; r < L; r++) {
				packShifted(centered(z[r]), GAMMA1 - 1, 20, sig, C_TILDE + r * 640);
			}
			int index = 0;
			int base = C_TILDE + L * 640;
			for (int i = 0; i < K; i++) {
				for (int j = 0; j < N; j++) {
					if (hint[i][j]) {
						sig[base + index++] = (byte) j;
					}
				}
				sig[base + OMEGA + i] = (byte) index;
			}
			return sig;
		}
	}

	public static boolean verify(byte[] pk, byte[] message, byte[] context, byte[] sig) {
		if (pk == null || sig == null || pk.length != PUBLIC_KEY_BYTES || sig.length != SIGNATURE_BYTES || context.length > 255) {
			return false;
		}
		int[][] z = new int[L][N];
		for (int r = 0; r < L; r++) {
			unpackShifted(sig, C_TILDE + r * 640, GAMMA1 - 1, 20, z[r]);
			for (int j = 0; j < N; j++) {
				if (Math.abs(z[r][j]) >= GAMMA1 - BETA) {
					return false;
				}
			}
		}
		boolean[][] hint = new boolean[K][N];
		if (!unpackHint(sig, C_TILDE + L * 640, hint)) {
			return false;
		}
		byte[] rho = Arrays.copyOfRange(pk, 0, 32);
		int[][][] a = expandA(rho);
		byte[] tr = Keccak.shake256(64, pk);
		byte[] mu = Keccak.shake256(64, tr, wrap(message, context));
		int[] cHat = ntt(sampleInBall(Arrays.copyOf(sig, C_TILDE)));
		int[][] zHat = ntt(modQ(z));
		int[][] w1 = new int[K][N];
		int[] t1 = new int[N];
		for (int i = 0; i < K; i++) {
			unpack(pk, 32 + i * 320, 10, t1);
			int[] scaled = new int[N];
			for (int j = 0; j < N; j++) {
				scaled[j] = (int) (((long) t1[j] << D) % Q);
			}
			int[] row = multiplyRow(a[i], zHat);
			int[] ct = pointwise(cHat, ntt(scaled));
			int[] approx = new int[N];
			for (int j = 0; j < N; j++) {
				approx[j] = sub(row[j], ct[j]);
			}
			approx = invNtt(approx);
			for (int j = 0; j < N; j++) {
				w1[i][j] = useHint(hint[i][j], approx[j]);
			}
		}
		byte[] expected = Keccak.shake256(C_TILDE, mu, w1Encode(w1));
		return MessageDigest.isEqual(expected, Arrays.copyOf(sig, C_TILDE));
	}

	/** The message the standard signs for the "pure" interface: 0, length of the context, context, message */
	private static byte[] wrap(byte[] message, byte[] context) {
		if (context.length > 255) {
			throw new IllegalArgumentException("Context too long");
		}
		byte[] out = new byte[2 + context.length + message.length];
		out[1] = (byte) context.length;
		System.arraycopy(context, 0, out, 2, context.length);
		System.arraycopy(message, 0, out, 2 + context.length, message.length);
		return out;
	}

	// ------------------------------------------------------------------------------------------ sampling

	private static int[][][] expandA(byte[] rho) {
		int[][][] a = new int[K][L][];
		for (int r = 0; r < K; r++) {
			for (int s = 0; s < L; s++) {
				a[r][s] = uniformPoly(rho, s, r);
			}
		}
		return a;
	}

	/** Coefficients already in the NTT domain: the standard samples them there */
	private static int[] uniformPoly(byte[] rho, int s, int r) {
		Keccak xof = Keccak.shake128().absorb(rho).absorb(new byte[] { (byte) s, (byte) r });
		int[] out = new int[N];
		byte[] b = new byte[3];
		int n = 0;
		while (n < N) {
			xof.squeeze(b);
			int v = (b[0] & 0xff) | ((b[1] & 0xff) << 8) | ((b[2] & 0x7f) << 16);
			if (v < Q) {
				out[n++] = v;
			}
		}
		return out;
	}

	private static int[] boundedPoly(byte[] rhoPrime, int index) {
		Keccak xof = Keccak.shake256().absorb(rhoPrime).absorb(new byte[] { (byte) index, (byte) (index >>> 8) });
		int[] out = new int[N];
		byte[] b = new byte[1];
		int n = 0;
		while (n < N) {
			xof.squeeze(b);
			int z = b[0] & 0xff;
			int lo = z & 15;
			int hi = z >>> 4;
			if (lo < 9) {
				out[n++] = modOf(ETA - lo);
			}
			if (hi < 9 && n < N) {
				out[n++] = modOf(ETA - hi);
			}
		}
		return out;
	}

	private static int[] maskPoly(byte[] rhoSecond, int index) {
		byte[] v = Keccak.shake256(640, rhoSecond, new byte[] { (byte) index, (byte) (index >>> 8) });
		int[] out = new int[N];
		unpackShifted(v, 0, GAMMA1 - 1, 20, out);
		return modQ(out);
	}

	private static int[] sampleInBall(byte[] seed) {
		Keccak xof = Keccak.shake256().absorb(seed);
		byte[] sign = new byte[8];
		xof.squeeze(sign);
		long bits = 0;
		for (int i = 0; i < 8; i++) {
			bits |= (sign[i] & 0xffL) << (8 * i);
		}
		int[] c = new int[N];
		byte[] one = new byte[1];
		for (int i = N - TAU; i < N; i++) {
			int j;
			do {
				xof.squeeze(one);
				j = one[0] & 0xff;
			} while (j > i);
			c[i] = c[j];
			c[j] = (bits & 1) == 0 ? 1 : Q - 1;
			bits >>>= 1;
		}
		return c;
	}

	// ------------------------------------------------------------------------------------------ rounding

	private static int highBits(int r) {
		return decompose(r)[1];
	}

	private static int lowBits(int r) {
		return decompose(r)[0];
	}

	/** {low, high} with r = high * 2 * gamma2 + low */
	private static int[] decompose(int r) {
		int low = r % (2 * GAMMA2);
		if (low > GAMMA2) {
			low -= 2 * GAMMA2;
		}
		if (r - low == Q - 1) {
			return new int[] { low - 1, 0 };
		}
		return new int[] { low, (r - low) / (2 * GAMMA2) };
	}

	private static int useHint(boolean hint, int r) {
		int[] d = decompose(r);
		if (!hint) {
			return d[1];
		}
		return d[0] > 0 ? (d[1] + 1) & 15 : (d[1] - 1) & 15;
	}

	private static byte[] w1Encode(int[][] w1) {
		byte[] out = new byte[K * 128];
		for (int i = 0; i < K; i++) {
			pack(w1[i], 4, out, i * 128);
		}
		return out;
	}

	private static boolean unpackHint(byte[] sig, int base, boolean[][] hint) {
		int index = 0;
		for (int i = 0; i < K; i++) {
			int end = sig[base + OMEGA + i] & 0xff;
			if (end < index || end > OMEGA) {
				return false;
			}
			int first = index;
			while (index < end) {
				if (index > first && (sig[base + index - 1] & 0xff) >= (sig[base + index] & 0xff)) {
					return false;
				}
				hint[i][sig[base + index] & 0xff] = true;
				index++;
			}
		}
		for (int i = index; i < OMEGA; i++) {
			if (sig[base + i] != 0) {
				return false;
			}
		}
		return true;
	}

	// ------------------------------------------------------------------------------------------ packing

	/** Little endian bit packing of values in [0, 2^bits) */
	private static void pack(int[] values, int bits, byte[] out, int offset) {
		long acc = 0;
		int have = 0;
		int pos = offset;
		for (int v : values) {
			acc |= (long) v << have;
			have += bits;
			while (have >= 8) {
				out[pos++] = (byte) acc;
				acc >>>= 8;
				have -= 8;
			}
		}
	}

	private static void unpack(byte[] in, int offset, int bits, int[] values) {
		long acc = 0;
		int have = 0;
		int pos = offset;
		int mask = (1 << bits) - 1;
		for (int i = 0; i < values.length; i++) {
			while (have < bits) {
				acc |= (long) (in[pos++] & 0xff) << have;
				have += 8;
			}
			values[i] = (int) (acc & mask);
			acc >>>= bits;
			have -= bits;
		}
	}

	/** Packs b - w with b = upper: for coefficients in [-lower, upper]; {@code poly} may be mod q or centered */
	private static void packShifted(int[] poly, int upper, int bits, byte[] out, int offset) {
		int[] shifted = new int[N];
		for (int j = 0; j < N; j++) {
			int c = poly[j] > Q / 2 ? poly[j] - Q : poly[j];
			shifted[j] = upperOf(upper, bits) - c;
		}
		pack(shifted, bits, out, offset);
	}

	private static void unpackShifted(byte[] in, int offset, int lower, int bits, int[] out) {
		unpack(in, offset, bits, out);
		int upper = upperOf(lower, bits);
		for (int j = 0; j < N; j++) {
			out[j] = upper - out[j];
		}
		if (bits != 20) { // secrets are used in the NTT domain (mod q); z and the masks stay centered for the norm checks
			for (int j = 0; j < N; j++) {
				out[j] = modOf(out[j]);
			}
		}
	}

	/** b of BitPack(w, a, b): eta for secrets (a = b = eta), 2^12 for t0, gamma1 for masks and z */
	private static int upperOf(int a, int bits) {
		return bits == 13 ? 1 << (D - 1) : bits == 20 ? GAMMA1 : a;
	}

	private static int[] centered(int[] poly) {
		int[] out = new int[N];
		for (int j = 0; j < N; j++) {
			out[j] = poly[j] > Q / 2 ? poly[j] - Q : poly[j];
		}
		return out;
	}

	private static int[][] modQ(int[][] polys) {
		int[][] out = new int[polys.length][N];
		for (int i = 0; i < polys.length; i++) {
			out[i] = modQ(polys[i]);
		}
		return out;
	}

	private static int[] modQ(int[] poly) {
		int[] out = new int[N];
		for (int j = 0; j < N; j++) {
			out[j] = modOf(poly[j]);
		}
		return out;
	}

	// ------------------------------------------------------------------------------------------ ring arithmetic

	private static int modOf(int a) {
		int r = a % Q;
		return r < 0 ? r + Q : r;
	}

	private static int add(int a, int b) {
		int r = a + b;
		return r >= Q ? r - Q : r;
	}

	private static int sub(int a, int b) {
		int r = a - b;
		return r < 0 ? r + Q : r;
	}

	/** Largest absolute value of the coefficients seen as numbers in (-q/2, q/2] */
	private static int norm(int[] poly) {
		int max = 0;
		for (int v : poly) {
			int c = v > Q / 2 ? Q - v : v;
			max = Math.max(max, Math.abs(c));
		}
		return max;
	}

	private static long power(long base, int exponent) {
		long result = 1;
		long b = base % Q;
		int e = exponent;
		while (e > 0) {
			if ((e & 1) == 1) {
				result = result * b % Q;
			}
			b = b * b % Q;
			e >>= 1;
		}
		return result;
	}

	private static int[] pointwise(int[] a, int[] b) {
		int[] out = new int[N];
		for (int j = 0; j < N; j++) {
			out[j] = (int) ((long) a[j] * b[j] % Q);
		}
		return out;
	}

	/** Sum over the row of A times the vector, all in the NTT domain */
	private static int[] multiplyRow(int[][] row, int[][] vector) {
		int[] sum = new int[N];
		for (int s = 0; s < L; s++) {
			for (int j = 0; j < N; j++) {
				sum[j] = (int) ((sum[j] + (long) row[s][j] * vector[s][j]) % Q);
			}
		}
		return sum;
	}

	private static int[][] ntt(int[][] polys) {
		int[][] out = new int[polys.length][];
		for (int i = 0; i < polys.length; i++) {
			out[i] = ntt(polys[i]);
		}
		return out;
	}

	private static int[] ntt(int[] poly) {
		int[] w = poly.clone();
		int m = 0;
		for (int len = 128; len >= 1; len >>= 1) {
			for (int start = 0; start < N; start += 2 * len) {
				long z = ZETAS[++m];
				for (int j = start; j < start + len; j++) {
					int t = (int) (z * w[j + len] % Q);
					w[j + len] = sub(w[j], t);
					w[j] = add(w[j], t);
				}
			}
		}
		return w;
	}

	private static int[] invNtt(int[] poly) {
		int[] w = poly.clone();
		int m = N;
		for (int len = 1; len < N; len <<= 1) {
			for (int start = 0; start < N; start += 2 * len) {
				long z = Q - ZETAS[--m];
				for (int j = start; j < start + len; j++) {
					int t = w[j];
					w[j] = add(t, w[j + len]);
					w[j + len] = (int) (z * sub(t, w[j + len]) % Q);
				}
			}
		}
		for (int j = 0; j < N; j++) {
			w[j] = (int) ((long) N_INV * w[j] % Q);
		}
		return w;
	}
}
