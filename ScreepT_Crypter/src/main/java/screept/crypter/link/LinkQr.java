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
package screept.crypter.link;

import java.nio.charset.StandardCharsets;

/**
 * QR Code generator (ISO/IEC 18004), byte mode and error correction level M only, versions 1 to 40: enough to show an
 * invite. Generation only, no dependency. The result is a square of modules ({@code true} = dark) without quiet zone.
 */
public final class LinkQr {

	private static final int MIN_VERSION = 1;
	private static final int MAX_VERSION = 40;
	private static final int FORMAT_BITS_M = 0;
	private static final int PENALTY_N1 = 3;
	private static final int PENALTY_N2 = 3;
	private static final int PENALTY_N3 = 40;
	private static final int PENALTY_N4 = 10;

	/** Error correction codewords per block, level M, by version (index 0 unused). */
	private static final int[] ECC_PER_BLOCK = { -1, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26, 30, 22, 22, 24, 24, 28, 28, 26, 26, 26,
			26, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28 };
	/** Number of error correction blocks, level M, by version (index 0 unused). */
	private static final int[] BLOCKS = { -1, 1, 1, 1, 2, 2, 4, 4, 4, 5, 5, 5, 8, 9, 9, 10, 10, 11, 13, 14, 16, 17, 17, 18, 20, 21, 23,
			25, 26, 28, 29, 31, 33, 35, 37, 38, 40, 43, 45, 47, 49 };

	private LinkQr() {
	}

	/** The QR code of a text, smallest version that fits and the mask with the lowest penalty. */
	public static boolean[][] encode(String text) {
		return encode(text.getBytes(StandardCharsets.UTF_8), -1);
	}

	/** {@code mask} 0..7, or -1 to choose the best one. */
	static boolean[][] encode(byte[] data, int mask) {
		int version = MIN_VERSION;
		while (capacityBytes(version) < data.length) {
			if (++version > MAX_VERSION) {
				throw new IllegalArgumentException("Text too long for a QR code");
			}
		}
		return encode(data, version, mask);
	}

	static boolean[][] encode(byte[] data, int version, int mask) {
		if (capacityBytes(version) < data.length) {
			throw new IllegalArgumentException("Text too long for version " + version);
		}
		byte[] codewords = addEccAndInterleave(dataCodewords(data, version), version);
		int size = version * 4 + 17;
		boolean[][] modules = new boolean[size][size];
		boolean[][] isFunction = new boolean[size][size];
		drawFunctionPatterns(modules, isFunction, version);
		drawCodewords(modules, isFunction, codewords);
		if (mask < 0) {
			int best = Integer.MAX_VALUE;
			for (int m = 0; m < 8; m++) {
				applyMask(modules, isFunction, m);
				drawFormatBits(modules, isFunction, m);
				int penalty = penalty(modules);
				if (penalty < best) {
					best = penalty;
					mask = m;
				}
				applyMask(modules, isFunction, m);
			}
		}
		applyMask(modules, isFunction, mask);
		drawFormatBits(modules, isFunction, mask);
		return modules;
	}

	/** The version a text needs. */
	public static int versionFor(String text) {
		int n = text.getBytes(StandardCharsets.UTF_8).length;
		for (int v = MIN_VERSION; v <= MAX_VERSION; v++) {
			if (capacityBytes(v) >= n) {
				return v;
			}
		}
		throw new IllegalArgumentException("Text too long for a QR code");
	}

	static int capacityBytes(int version) {
		int bits = dataCodewordCount(version) * 8 - 4 - (version <= 9 ? 8 : 16);
		return bits / 8;
	}

	// ------------------------------------------------------------------------------------------------ data

	private static int rawModules(int version) {
		int result = (16 * version + 128) * version + 64;
		if (version >= 2) {
			int align = version / 7 + 2;
			result -= (25 * align - 10) * align - 55;
			if (version >= 7) {
				result -= 36;
			}
		}
		return result;
	}

	private static int dataCodewordCount(int version) {
		return rawModules(version) / 8 - ECC_PER_BLOCK[version] * BLOCKS[version];
	}

	private static byte[] dataCodewords(byte[] data, int version) {
		int capacity = dataCodewordCount(version);
		int countBits = version <= 9 ? 8 : 16;
		byte[] out = new byte[capacity];
		int[] pos = { 0 };
		appendBits(out, pos, 4, 4); // byte mode
		appendBits(out, pos, data.length, countBits);
		for (byte b : data) {
			appendBits(out, pos, b & 0xff, 8);
		}
		int terminator = Math.min(4, capacity * 8 - pos[0]);
		pos[0] += terminator;
		pos[0] = (pos[0] + 7) / 8 * 8;
		for (int pad = 0xEC; pos[0] < capacity * 8; pad ^= 0xEC ^ 0x11) {
			appendBits(out, pos, pad, 8);
		}
		return out;
	}

	private static void appendBits(byte[] out, int[] pos, int value, int count) {
		for (int i = count - 1; i >= 0; i--) {
			if (((value >>> i) & 1) != 0) {
				out[pos[0] >>> 3] |= 1 << (7 - (pos[0] & 7));
			}
			pos[0]++;
		}
	}

	private static byte[] addEccAndInterleave(byte[] data, int version) {
		int blocks = BLOCKS[version];
		int eccLen = ECC_PER_BLOCK[version];
		int raw = rawModules(version) / 8;
		int shortBlocks = blocks - raw % blocks;
		int shortLen = raw / blocks;
		byte[][] dataBlocks = new byte[blocks][];
		byte[][] eccBlocks = new byte[blocks][];
		byte[] divisor = reedSolomonDivisor(eccLen);
		for (int i = 0, k = 0; i < blocks; i++) {
			int len = shortLen - eccLen + (i < shortBlocks ? 0 : 1);
			byte[] block = new byte[len];
			System.arraycopy(data, k, block, 0, len);
			k += len;
			dataBlocks[i] = block;
			eccBlocks[i] = reedSolomonRemainder(block, divisor);
		}
		byte[] result = new byte[raw];
		int at = 0;
		for (int i = 0; i < shortLen - eccLen + 1; i++) {
			for (int j = 0; j < blocks; j++) {
				if (i < dataBlocks[j].length) {
					result[at++] = dataBlocks[j][i];
				}
			}
		}
		for (int i = 0; i < eccLen; i++) {
			for (int j = 0; j < blocks; j++) {
				result[at++] = eccBlocks[j][i];
			}
		}
		return result;
	}

	private static byte[] reedSolomonDivisor(int degree) {
		byte[] result = new byte[degree];
		result[degree - 1] = 1;
		int root = 1;
		for (int i = 0; i < degree; i++) {
			for (int j = 0; j < result.length; j++) {
				result[j] = (byte) multiply(result[j] & 0xff, root);
				if (j + 1 < result.length) {
					result[j] ^= result[j + 1];
				}
			}
			root = multiply(root, 0x02);
		}
		return result;
	}

	private static byte[] reedSolomonRemainder(byte[] data, byte[] divisor) {
		byte[] result = new byte[divisor.length];
		for (byte b : data) {
			int factor = (b ^ result[0]) & 0xff;
			System.arraycopy(result, 1, result, 0, result.length - 1);
			result[result.length - 1] = 0;
			for (int i = 0; i < result.length; i++) {
				result[i] ^= multiply(divisor[i] & 0xff, factor);
			}
		}
		return result;
	}

	/** Product in GF(2^8) with the QR polynomial 0x11D. */
	private static int multiply(int x, int y) {
		int z = 0;
		for (int i = 7; i >= 0; i--) {
			z = (z << 1) ^ ((z >>> 7) * 0x11D);
			z ^= ((y >>> i) & 1) * x;
		}
		return z;
	}

	// ---------------------------------------------------------------------------------------------- drawing

	private static void set(boolean[][] modules, boolean[][] isFunction, int x, int y, boolean dark) {
		modules[y][x] = dark;
		isFunction[y][x] = true;
	}

	private static void drawFunctionPatterns(boolean[][] modules, boolean[][] isFunction, int version) {
		int size = modules.length;
		for (int i = 0; i < size; i++) {
			set(modules, isFunction, 6, i, i % 2 == 0);
			set(modules, isFunction, i, 6, i % 2 == 0);
		}
		drawFinder(modules, isFunction, 3, 3);
		drawFinder(modules, isFunction, size - 4, 3);
		drawFinder(modules, isFunction, 3, size - 4);
		int[] align = alignmentPositions(version, size);
		for (int i = 0; i < align.length; i++) {
			for (int j = 0; j < align.length; j++) {
				if (!((i == 0 && j == 0) || (i == 0 && j == align.length - 1) || (i == align.length - 1 && j == 0))) {
					drawAlignment(modules, isFunction, align[i], align[j]);
				}
			}
		}
		drawFormatBits(modules, isFunction, 0); // reserves the area, overwritten once the mask is known
		drawVersion(modules, isFunction, version);
	}

	private static int[] alignmentPositions(int version, int size) {
		if (version == 1) {
			return new int[0];
		}
		int count = version / 7 + 2;
		int step = version == 32 ? 26 : (version * 4 + count * 2 + 1) / (count * 2 - 2) * 2;
		int[] result = new int[count];
		result[0] = 6;
		for (int i = result.length - 1, pos = size - 7; i >= 1; i--, pos -= step) {
			result[i] = pos;
		}
		return result;
	}

	private static void drawFinder(boolean[][] modules, boolean[][] isFunction, int cx, int cy) {
		int size = modules.length;
		for (int dy = -4; dy <= 4; dy++) {
			for (int dx = -4; dx <= 4; dx++) {
				int dist = Math.max(Math.abs(dx), Math.abs(dy));
				int x = cx + dx;
				int y = cy + dy;
				if (x >= 0 && x < size && y >= 0 && y < size) {
					set(modules, isFunction, x, y, dist != 2 && dist != 4);
				}
			}
		}
	}

	private static void drawAlignment(boolean[][] modules, boolean[][] isFunction, int cx, int cy) {
		for (int dy = -2; dy <= 2; dy++) {
			for (int dx = -2; dx <= 2; dx++) {
				set(modules, isFunction, cx + dx, cy + dy, Math.max(Math.abs(dx), Math.abs(dy)) != 1);
			}
		}
	}

	private static boolean bit(int value, int i) {
		return ((value >>> i) & 1) != 0;
	}

	private static void drawFormatBits(boolean[][] modules, boolean[][] isFunction, int mask) {
		int size = modules.length;
		int data = FORMAT_BITS_M << 3 | mask;
		int rem = data;
		for (int i = 0; i < 10; i++) {
			rem = (rem << 1) ^ ((rem >>> 9) * 0x537);
		}
		int bits = (data << 10 | rem) ^ 0x5412;
		for (int i = 0; i <= 5; i++) {
			set(modules, isFunction, 8, i, bit(bits, i));
		}
		set(modules, isFunction, 8, 7, bit(bits, 6));
		set(modules, isFunction, 8, 8, bit(bits, 7));
		set(modules, isFunction, 7, 8, bit(bits, 8));
		for (int i = 9; i < 15; i++) {
			set(modules, isFunction, 14 - i, 8, bit(bits, i));
		}
		for (int i = 0; i < 8; i++) {
			set(modules, isFunction, size - 1 - i, 8, bit(bits, i));
		}
		for (int i = 8; i < 15; i++) {
			set(modules, isFunction, 8, size - 15 + i, bit(bits, i));
		}
		set(modules, isFunction, 8, size - 8, true);
	}

	private static void drawVersion(boolean[][] modules, boolean[][] isFunction, int version) {
		if (version < 7) {
			return;
		}
		int size = modules.length;
		int rem = version;
		for (int i = 0; i < 12; i++) {
			rem = (rem << 1) ^ ((rem >>> 11) * 0x1F25);
		}
		int bits = version << 12 | rem;
		for (int i = 0; i < 18; i++) {
			boolean dark = bit(bits, i);
			int a = size - 11 + i % 3;
			int b = i / 3;
			set(modules, isFunction, a, b, dark);
			set(modules, isFunction, b, a, dark);
		}
	}

	private static void drawCodewords(boolean[][] modules, boolean[][] isFunction, byte[] data) {
		int size = modules.length;
		int i = 0;
		for (int right = size - 1; right >= 1; right -= 2) {
			if (right == 6) {
				right = 5;
			}
			for (int vert = 0; vert < size; vert++) {
				for (int j = 0; j < 2; j++) {
					int x = right - j;
					boolean upward = ((right + 1) & 2) == 0;
					int y = upward ? size - 1 - vert : vert;
					if (!isFunction[y][x] && i < data.length * 8) {
						modules[y][x] = bit(data[i >>> 3], 7 - (i & 7));
						i++;
					}
				}
			}
		}
	}

	private static void applyMask(boolean[][] modules, boolean[][] isFunction, int mask) {
		int size = modules.length;
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				boolean invert;
				switch (mask) {
				case 0:
					invert = (x + y) % 2 == 0;
					break;
				case 1:
					invert = y % 2 == 0;
					break;
				case 2:
					invert = x % 3 == 0;
					break;
				case 3:
					invert = (x + y) % 3 == 0;
					break;
				case 4:
					invert = (x / 3 + y / 2) % 2 == 0;
					break;
				case 5:
					invert = x * y % 2 + x * y % 3 == 0;
					break;
				case 6:
					invert = (x * y % 2 + x * y % 3) % 2 == 0;
					break;
				case 7:
					invert = ((x + y) % 2 + x * y % 3) % 2 == 0;
					break;
				default:
					throw new IllegalArgumentException("Mask must be 0..7");
				}
				if (invert && !isFunction[y][x]) {
					modules[y][x] = !modules[y][x];
				}
			}
		}
	}

	// ---------------------------------------------------------------------------------------------- penalty

	private static int penalty(boolean[][] m) {
		int size = m.length;
		int result = 0;
		for (int y = 0; y < size; y++) {
			result += runPenalty(m, y, true);
			result += runPenalty(m, y, false);
		}
		for (int y = 0; y < size - 1; y++) {
			for (int x = 0; x < size - 1; x++) {
				boolean c = m[y][x];
				if (c == m[y][x + 1] && c == m[y + 1][x] && c == m[y + 1][x + 1]) {
					result += PENALTY_N2;
				}
			}
		}
		int dark = 0;
		for (boolean[] row : m) {
			for (boolean c : row) {
				if (c) {
					dark++;
				}
			}
		}
		int total = size * size;
		int k = (Math.abs(dark * 20 - total * 10) + total - 1) / total - 1;
		return result + k * PENALTY_N4;
	}

	/** Runs of 5 or more and finder-like patterns in one row or column (outside the symbol counts as light). */
	private static int runPenalty(boolean[][] m, int line, boolean horizontal) {
		int size = m.length;
		int result = 0;
		int run = 0;
		boolean last = false;
		boolean[] padded = new boolean[size + 8];
		for (int i = 0; i < size; i++) {
			boolean c = horizontal ? m[line][i] : m[i][line];
			padded[i + 4] = c;
			if (i > 0 && c == last) {
				run++;
				if (run == 5) {
					result += PENALTY_N1;
				} else if (run > 5) {
					result++;
				}
			} else {
				run = 1;
			}
			last = c;
		}
		int window = 0;
		for (int i = 0; i < padded.length; i++) {
			window = (window << 1 | (padded[i] ? 1 : 0)) & 0x7ff;
			if (i >= 10 && (window == 0x5D0 || window == 0x05D)) {
				result += PENALTY_N3;
			}
		}
		return result;
	}
}
