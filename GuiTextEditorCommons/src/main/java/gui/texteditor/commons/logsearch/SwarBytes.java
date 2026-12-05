/**
 *
 * =========================================================================================
 *  Copyright (C) 2019-2026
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
package gui.texteditor.commons.logsearch;

import java.nio.ByteOrder;

/**
 * Byte scanning 8 bytes at a time (SWAR: one 64 bit word holds 8 byte lanes): line ends, line counts, ASCII checks and the
 * search of a literal over a whole piece of the file, without looking at the lines one by one. Words are read with unchecked
 * array reads when the JVM allows it (Java 8 to 21), otherwise composed byte by byte (same results, slower). Callers always stay
 * inside the filled part of the array.
 */
final class SwarBytes {

	private static final long ONES = 0x0101010101010101L;
	private static final long HIGHS = 0x8080808080808080L;
	private static final long NLS = 0x0A0A0A0A0A0A0A0AL;
	private static final long LOW7 = 0x7F7F7F7F7F7F7F7FL;

	private static final sun.misc.Unsafe UNSAFE;
	private static final long BASE;
	static {
		sun.misc.Unsafe unsafe = null;
		long base = 0;
		try {
			if (ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN && !Boolean.getBoolean("screept.logsearch.noUnsafe")) {
				java.lang.reflect.Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
				f.setAccessible(true);
				unsafe = (sun.misc.Unsafe) f.get(null);
				base = unsafe.arrayBaseOffset(byte[].class);
				// self check: the word read must be the bytes written, little endian
				byte[] probe = { 1, 2, 3, 4, 5, 6, 7, 8 };
				if (unsafe.getLong(probe, base) != 0x0807060504030201L) {
					unsafe = null;
				}
			}
		} catch (Throwable e) {
			unsafe = null; // not available on this JVM: words are composed from the bytes
		}
		UNSAFE = unsafe;
		BASE = base;
	}

	private SwarBytes() {
	}

	/** 8 bytes at {@code i}, little endian ({@code i + 8 <= filled length}) */
	static long word(byte[] d, int i) {
		if (UNSAFE != null) {
			return UNSAFE.getLong(d, BASE + i);
		}
		return (d[i] & 0xFFL) | (d[i + 1] & 0xFFL) << 8 | (d[i + 2] & 0xFFL) << 16 | (d[i + 3] & 0xFFL) << 24 | (d[i + 4] & 0xFFL) << 32
				| (d[i + 5] & 0xFFL) << 40 | (d[i + 6] & 0xFFL) << 48 | (d[i + 7] & 0xFFL) << 56;
	}

	/** First line feed in {@code [from, to)}, or -1 */
	static int indexOfNewline(byte[] d, int from, int to) {
		int i = from;
		for (; i + 8 <= to; i += 8) {
			long x = word(d, i) ^ NLS;
			long t = (x - ONES) & ~x & HIGHS; // the lowest flagged lane is always a real zero
			if (t != 0) {
				return i + (Long.numberOfTrailingZeros(t) >>> 3);
			}
		}
		for (; i < to; i++) {
			if (d[i] == '\n') {
				return i;
			}
		}
		return -1;
	}

	/** Start of the line that holds position {@code pos}, not before {@code floor} */
	static int lineStart(byte[] d, int floor, int pos) {
		int i = pos;
		while (i > floor && d[i - 1] != '\n') {
			i--;
		}
		return i;
	}

	/** Exact count of line feeds in {@code [from, to)}: one counter per byte lane, 32 bytes per step, folded every 255 steps */
	static int countNewlines(byte[] d, int from, int to) {
		long total = 0;
		int i = from;
		while (i + 32 <= to) {
			long acc = 0;
			int stop = Math.min(to - 31, i + 255 * 32);
			for (; i < stop; i += 32) {
				long a0 = word(d, i) ^ NLS, a1 = word(d, i + 8) ^ NLS, a2 = word(d, i + 16) ^ NLS, a3 = word(d, i + 24) ^ NLS;
				acc += ((~(((a0 & LOW7) + LOW7) | a0) & HIGHS) >>> 7) + ((~(((a1 & LOW7) + LOW7) | a1) & HIGHS) >>> 7)
						+ ((~(((a2 & LOW7) + LOW7) | a2) & HIGHS) >>> 7) + ((~(((a3 & LOW7) + LOW7) | a3) & HIGHS) >>> 7);
			}
			// every lane holds up to 4 * 255: summed in 16 bit lanes
			total += ((acc & 0x00FF00FF00FF00FFL) + ((acc >>> 8) & 0x00FF00FF00FF00FFL)) * 0x0001000100010001L >>> 48;
		}
		for (; i < to; i++) {
			if (d[i] == '\n') {
				total++;
			}
		}
		return (int) total;
	}

	/** True when every byte of {@code [from, to)} is ASCII */
	static boolean isAscii(byte[] d, int from, int to) {
		int i = from;
		long or = 0;
		for (; i + 8 <= to; i += 8) {
			or |= word(d, i);
		}
		for (; i < to; i++) {
			or |= d[i];
		}
		return (or & HIGHS) == 0;
	}

	/** How common a byte is in ordinary text and logs (higher = more common): used to pick the rarest anchors */
	private static int commonness(int b) {
		if (b >= 128) {
			return 3;
		}
		char c = Character.toLowerCase((char) b);
		int idx = " etaoinsrhldcumfpgwybvkxjqz".indexOf(c);
		if (idx >= 0) {
			return 27 - idx;
		}
		return c >= '0' && c <= '9' ? 14 : c < 32 ? 5 : 10;
	}

	/**
	 * Finds a literal anywhere in a piece of the file: one or two of its bytes (the rarest ones) are looked for 8 positions per
	 * word, 32 per step, then the whole literal is verified. Letters fold to lower case when the case does not matter. One instance
	 * per thread: the anchors are chosen again from the bytes of the first piece it sees.
	 */
	static final class Finder {
		private final byte[] lo;
		private final byte[] up;
		private final boolean matchCase;
		private int k1;
		private int k2;
		private long p1;
		private long m1;
		private long p2;
		private long m2;
		/** Literal of 8 bytes or more: its first 8 bytes compared in one go */
		private boolean head8;
		private long headLo;
		private long headMask;
		private boolean sampled;

		/** @param needle the literal, already in lower case when the case does not matter (ASCII) */
		Finder(byte[] needle, boolean matchCase) {
			this.matchCase = matchCase;
			lo = needle.clone();
			up = needle.clone();
			for (int i = 0; i < up.length; i++) {
				if (!matchCase && lo[i] >= 'a' && lo[i] <= 'z') {
					up[i] = (byte) (lo[i] - 32);
				}
			}
			plan(null, 0);
			if (lo.length >= 8) {
				head8 = true;
				for (int i = 7; i >= 0; i--) {
					headLo = (headLo << 8) | (lo[i] & 0xFFL);
					headMask = (headMask << 8) | (isFoldable(i) ? 0x20L : 0L);
				}
			}
		}

		private boolean isFoldable(int k) {
			return !matchCase && lo[k] >= 'a' && lo[k] <= 'z';
		}

		private void plan(int[] hist, int total) {
			int n = lo.length;
			double[] freq = new double[n];
			for (int i = 0; i < n; i++) {
				int l = lo[i] & 0xFF;
				int u = up[i] & 0xFF;
				freq[i] = hist != null && total > 0 ? (double) (hist[l] + (u != l ? hist[u] : 0)) / total : commonness(l) / 100.0;
			}
			int r1 = 0;
			for (int i = 1; i < n; i++) {
				if (freq[i] < freq[r1]) {
					r1 = i;
				}
			}
			int r2 = -1;
			if (n > 1 && (hist == null || freq[r1] >= 0.003)) {
				// second anchor: next rarest, preferably not adjacent (neighbouring bytes often come together)
				double best = Double.MAX_VALUE;
				for (int j = 0; j < n; j++) {
					if (j != r1) {
						double f = freq[j] * (Math.abs(j - r1) >= 2 ? 1.0 : 3.0);
						if (f < best) {
							best = f;
							r2 = j;
						}
					}
				}
			}
			if (r2 >= 0 && r2 < r1) {
				int t = r1;
				r1 = r2;
				r2 = t;
			}
			k1 = r1;
			p1 = (lo[r1] & 0xFFL) * ONES;
			m1 = isFoldable(r1) ? 0x20L * ONES : 0L;
			k2 = r2;
			p2 = r2 >= 0 ? (lo[r2] & 0xFFL) * ONES : p1;
			m2 = r2 < 0 ? m1 : isFoldable(r2) ? 0x20L * ONES : 0L; // no anchor 2: the same as anchor 1
		}

		/** The first piece tells which bytes are rare in this file: the anchors are chosen again from a sample of it, once */
		void sample(byte[] d, int len) {
			if (sampled || len < 4096) {
				return;
			}
			sampled = true;
			int[] hist = new int[256];
			int n = Math.min(len, 64 * 1024);
			for (int i = 0; i < n; i++) {
				hist[d[i] & 0xFF]++;
			}
			plan(hist, n);
		}

		/** First position {@code >= from} where the literal starts inside {@code d[0, len)}, or -1 */
		int indexOf(byte[] d, int from, int len) {
			final int sMax = len - lo.length;
			int s = from;
			if (sMax < s) {
				return -1;
			}
			final int a = k1;
			final long pa = p1;
			final long ma = m1;
			if (k2 < 0) {
				for (; s + 31 <= sMax; s += 32) {
					long t0 = cand1(word(d, s + a), pa, ma);
					long t1 = cand1(word(d, s + 8 + a), pa, ma);
					long t2 = cand1(word(d, s + 16 + a), pa, ma);
					long t3 = cand1(word(d, s + 24 + a), pa, ma);
					if ((t0 | t1 | t2 | t3) != 0) {
						int found = firstVerified(d, s, t0);
						if (found < 0) {
							found = firstVerified(d, s + 8, t1);
						}
						if (found < 0) {
							found = firstVerified(d, s + 16, t2);
						}
						if (found < 0) {
							found = firstVerified(d, s + 24, t3);
						}
						if (found >= 0) {
							return found;
						}
					}
				}
			} else {
				final int b = k2;
				final long pb = p2;
				final long mb = m2;
				for (; s + 31 <= sMax; s += 32) {
					long t0 = cand(word(d, s + a), word(d, s + b), pa, ma, pb, mb);
					long t1 = cand(word(d, s + 8 + a), word(d, s + 8 + b), pa, ma, pb, mb);
					long t2 = cand(word(d, s + 16 + a), word(d, s + 16 + b), pa, ma, pb, mb);
					long t3 = cand(word(d, s + 24 + a), word(d, s + 24 + b), pa, ma, pb, mb);
					if ((t0 | t1 | t2 | t3) != 0) {
						int found = firstVerified(d, s, t0);
						if (found < 0) {
							found = firstVerified(d, s + 8, t1);
						}
						if (found < 0) {
							found = firstVerified(d, s + 16, t2);
						}
						if (found < 0) {
							found = firstVerified(d, s + 24, t3);
						}
						if (found >= 0) {
							return found;
						}
					}
				}
			}
			final int b = k2 < 0 ? k1 : k2;
			for (; s + 7 <= sMax; s += 8) {
				int found = firstVerified(d, s, cand(word(d, s + a), word(d, s + b), pa, ma, p2, m2));
				if (found >= 0) {
					return found;
				}
			}
			for (; s <= sMax; s++) {
				if (verifyAt(d, s)) {
					return s;
				}
			}
			return -1;
		}

		private static long cand1(long w, long p, long m) {
			long x = (w | m) ^ p;
			return (x - ONES) & ~x & HIGHS;
		}

		/** High bit of every lane where both anchors match (a lane after a borrow may be a false candidate: the check sorts it out) */
		private static long cand(long w1, long w2, long p1, long m1, long p2, long m2) {
			long x1 = (w1 | m1) ^ p1;
			long x2 = (w2 | m2) ^ p2;
			return (x1 - ONES) & ~x1 & (x2 - ONES) & ~x2 & HIGHS;
		}

		private int firstVerified(byte[] d, int s, long t) {
			while (t != 0) {
				int start = s + (Long.numberOfTrailingZeros(t) >>> 3);
				if (verifyAt(d, start)) {
					return start;
				}
				t &= t - 1;
			}
			return -1;
		}

		private boolean verifyAt(byte[] d, int pos) {
			int j = 0;
			if (head8) {
				if (((word(d, pos) | headMask) ^ headLo) != 0) {
					return false;
				}
				j = 8;
			}
			final byte[] l = lo;
			final byte[] u = up;
			for (; j < l.length; j++) {
				byte c = d[pos + j];
				if (c != l[j] && c != u[j]) {
					return false;
				}
			}
			return true;
		}
	}
}
