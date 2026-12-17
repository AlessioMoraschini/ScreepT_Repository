/*******************************************************************************
 * Copyright (c) 2026 AM-Design-Development
 *******************************************************************************/
package screept.crypter.engine;

import java.util.Arrays;

/**
 * The FIPS 202 functions needed by {@link MlKem768}: SHA3-256, SHA3-512, SHAKE128 and SHAKE256. Pure Java: Java 8 has
 * none of them. Absorb everything first, then squeeze as much as needed.
 */
final class Keccak {

	private static final long[] ROUND_CONSTANTS = { 0x0000000000000001L, 0x0000000000008082L, 0x800000000000808aL, 0x8000000080008000L,
			0x000000000000808bL, 0x0000000080000001L, 0x8000000080008081L, 0x8000000000008009L, 0x000000000000008aL, 0x0000000000000088L,
			0x0000000080008009L, 0x000000008000000aL, 0x000000008000808bL, 0x800000000000008bL, 0x8000000000008089L, 0x8000000000008003L,
			0x8000000000008002L, 0x8000000000000080L, 0x000000000000800aL, 0x800000008000000aL, 0x8000000080008081L, 0x8000000000008080L,
			0x0000000080000001L, 0x8000000080008008L };
	private static final int[] ROTATIONS = { 1, 3, 6, 10, 15, 21, 28, 36, 45, 55, 2, 14, 27, 41, 56, 8, 25, 43, 62, 18, 39, 61, 20, 44 };
	private static final int[] LANES = { 10, 7, 11, 17, 18, 3, 5, 16, 8, 21, 24, 4, 15, 23, 19, 13, 12, 2, 20, 14, 22, 9, 6, 1 };

	private final long[] state = new long[25];
	private final int rate;
	private final int padding;
	private int position;
	private boolean squeezing;

	private Keccak(int rate, int padding) {
		this.rate = rate;
		this.padding = padding;
	}

	static Keccak shake128() {
		return new Keccak(168, 0x1f);
	}

	static Keccak shake256() {
		return new Keccak(136, 0x1f);
	}

	static byte[] sha3_256(byte[]... parts) {
		return digest(new Keccak(136, 0x06), 32, parts);
	}

	static byte[] sha3_512(byte[]... parts) {
		return digest(new Keccak(72, 0x06), 64, parts);
	}

	static byte[] shake256(int length, byte[]... parts) {
		return digest(shake256(), length, parts);
	}

	private static byte[] digest(Keccak k, int length, byte[]... parts) {
		for (byte[] part : parts) {
			k.absorb(part);
		}
		byte[] out = new byte[length];
		k.squeeze(out);
		k.wipe();
		return out;
	}

	Keccak absorb(byte[] data) {
		if (squeezing) {
			throw new IllegalStateException("Already squeezing");
		}
		for (byte b : data) {
			state[position >>> 3] ^= (b & 0xffL) << ((position & 7) << 3);
			if (++position == rate) {
				permute(state);
				position = 0;
			}
		}
		return this;
	}

	void squeeze(byte[] out) {
		if (!squeezing) {
			state[position >>> 3] ^= (long) padding << ((position & 7) << 3);
			state[(rate - 1) >>> 3] ^= 0x80L << (((rate - 1) & 7) << 3);
			permute(state);
			position = 0;
			squeezing = true;
		}
		for (int i = 0; i < out.length; i++) {
			if (position == rate) {
				permute(state);
				position = 0;
			}
			out[i] = (byte) (state[position >>> 3] >>> ((position & 7) << 3));
			position++;
		}
	}

	void wipe() {
		Arrays.fill(state, 0L);
	}

	private static void permute(long[] a) {
		long c0, c1, c2, c3, c4, d;
		for (int round = 0; round < 24; round++) {
			c0 = a[0] ^ a[5] ^ a[10] ^ a[15] ^ a[20];
			c1 = a[1] ^ a[6] ^ a[11] ^ a[16] ^ a[21];
			c2 = a[2] ^ a[7] ^ a[12] ^ a[17] ^ a[22];
			c3 = a[3] ^ a[8] ^ a[13] ^ a[18] ^ a[23];
			c4 = a[4] ^ a[9] ^ a[14] ^ a[19] ^ a[24];
			d = c4 ^ Long.rotateLeft(c1, 1);
			a[0] ^= d; a[5] ^= d; a[10] ^= d; a[15] ^= d; a[20] ^= d;
			d = c0 ^ Long.rotateLeft(c2, 1);
			a[1] ^= d; a[6] ^= d; a[11] ^= d; a[16] ^= d; a[21] ^= d;
			d = c1 ^ Long.rotateLeft(c3, 1);
			a[2] ^= d; a[7] ^= d; a[12] ^= d; a[17] ^= d; a[22] ^= d;
			d = c2 ^ Long.rotateLeft(c4, 1);
			a[3] ^= d; a[8] ^= d; a[13] ^= d; a[18] ^= d; a[23] ^= d;
			d = c3 ^ Long.rotateLeft(c0, 1);
			a[4] ^= d; a[9] ^= d; a[14] ^= d; a[19] ^= d; a[24] ^= d;
			long current = a[1];
			for (int i = 0; i < 24; i++) {
				int lane = LANES[i];
				long next = a[lane];
				a[lane] = Long.rotateLeft(current, ROTATIONS[i]);
				current = next;
			}
			for (int y = 0; y < 25; y += 5) {
				c0 = a[y]; c1 = a[y + 1]; c2 = a[y + 2]; c3 = a[y + 3]; c4 = a[y + 4];
				a[y] = c0 ^ (~c1 & c2);
				a[y + 1] = c1 ^ (~c2 & c3);
				a[y + 2] = c2 ^ (~c3 & c4);
				a[y + 3] = c3 ^ (~c4 & c0);
				a[y + 4] = c4 ^ (~c0 & c1);
			}
			a[0] ^= ROUND_CONSTANTS[round];
		}
	}
}
