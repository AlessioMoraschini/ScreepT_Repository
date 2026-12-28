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
package gui.texteditor.commons.diff;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Line diff (Myers O(ND)) between the saved text and the text in the editor, given as marks on the current lines:
 * added, modified, and lines removed between two current lines.
 */
public final class LineDiff {

	public static final byte NONE = 0;
	public static final byte ADDED = 1;
	public static final byte MODIFIED = 2;

	/** Above this number of edits the changed block is marked as modified as a whole (bounded time and memory) */
	static final int MAX_EDITS = 1000;

	/** Hunks closer than this many equal lines are aligned together (see realign) */
	private static final int CLUSTER_GAP = 16;
	/** Size limit of the table used to align a cluster again */
	private static final long MAX_REALIGN_CELLS = 1_000_000L;

	/** Marks for the lines of the current text */
	public static final class Result {
		/** One per current line: {@link #NONE}, {@link #ADDED} or {@link #MODIFIED} */
		public final byte[] marks;
		/** Index i true: saved lines were removed just before current line i (i == marks.length: after the last line) */
		public final boolean[] removedBefore;

		Result(byte[] marks, boolean[] removedBefore) {
			this.marks = marks;
			this.removedBefore = removedBefore;
		}

		public boolean isClean() {
			for (byte mark : marks) {
				if (mark != NONE) {
					return false;
				}
			}
			for (boolean removed : removedBefore) {
				if (removed) {
					return false;
				}
			}
			return true;
		}

		/** First line of every block of changes, in order: lines next to each other are one block, removed lines are a block too */
		public int[] blocks() {
			int[] starts = new int[removedBefore.length];
			int count = 0;
			boolean inBlock = false;
			for (int line = 0; line <= marks.length; line++) {
				boolean marked = line < marks.length && marks[line] != NONE;
				if (!inBlock && (marked || removedBefore[line])) {
					int start = Math.max(0, Math.min(line, marks.length - 1)); // removed after the last line: the last line
					if (count == 0 || starts[count - 1] != start) {
						starts[count++] = start;
					}
				}
				inBlock = marked;
			}
			return Arrays.copyOf(starts, count);
		}
	}

	/** Index of the block to visit from a line, going round at the ends; -1 when there are none */
	public static int nextBlock(int[] blocks, int line, boolean forward) {
		if (blocks.length == 0) {
			return -1;
		}
		if (forward) {
			for (int i = 0; i < blocks.length; i++) {
				if (blocks[i] > line) {
					return i;
				}
			}
			return 0;
		}
		for (int i = blocks.length - 1; i >= 0; i--) {
			if (blocks[i] < line) {
				return i;
			}
		}
		return blocks.length - 1;
	}

	private LineDiff() {
	}

	/** Splits a text in lines the way the text area does: \r\n, \r and \n end a line, a final break leaves an empty last line */
	public static String[] lines(String text) {
		String normalized = text.indexOf('\r') < 0 ? text : text.replace("\r\n", "\n").replace('\r', '\n');
		return normalized.split("\n", -1);
	}

	public static Result diff(String[] saved, String[] current) {
		Map<String, Integer> ids = new HashMap<>();
		int[] a = toIds(saved, ids);
		int[] b = toIds(current, ids);
		int n = a.length;
		int m = b.length;
		boolean[] deleted = new boolean[n];
		boolean[] inserted = new boolean[m];

		int start = 0;
		while (start < n && start < m && a[start] == b[start]) {
			start++;
		}
		int endA = n;
		int endB = m;
		while (endA > start && endB > start && a[endA - 1] == b[endB - 1]) {
			endA--;
			endB--;
		}
		if (!myers(a, start, endA, b, start, endB, deleted, inserted)) {
			Arrays.fill(deleted, start, endA, true);
			Arrays.fill(inserted, start, endB, true);
		} else {
			realign(a, b, start, endA, endB, deleted, inserted);
		}
		return toResult(deleted, inserted);
	}

	private static int[] toIds(String[] lines, Map<String, Integer> ids) {
		int[] result = new int[lines.length];
		for (int i = 0; i < lines.length; i++) {
			Integer id = ids.get(lines[i]);
			if (id == null) {
				id = ids.size();
				ids.put(lines[i], id);
			}
			result[i] = id;
		}
		return result;
	}

	/** Shortest edit script of a[aLo..aHi) into b[bLo..bHi); false if it needs more than {@link #MAX_EDITS} edits */
	private static boolean myers(int[] a, int aLo, int aHi, int[] b, int bLo, int bHi, boolean[] deleted, boolean[] inserted) {
		int n = aHi - aLo;
		int m = bHi - bLo;
		int max = Math.min(n + m, MAX_EDITS);
		int offset = max + 1;
		int[] v = new int[2 * max + 3];
		int[][] trace = new int[max + 1][];
		int found = -1;
		for (int d = 0; d <= max && found < 0; d++) {
			for (int k = -d; k <= d; k += 2) {
				int x = (k == -d || (k != d && v[offset + k - 1] < v[offset + k + 1])) ? v[offset + k + 1] : v[offset + k - 1] + 1;
				int y = x - k;
				while (x < n && y < m && a[aLo + x] == b[bLo + y]) {
					x++;
					y++;
				}
				v[offset + k] = x;
				if (x >= n && y >= m) {
					found = d;
				}
			}
			trace[d] = Arrays.copyOfRange(v, offset - d, offset + d + 1);
		}
		if (found < 0) {
			return false;
		}

		// walk back from the end: each step of d is one deleted or one inserted line
		int x = n;
		int y = m;
		for (int d = found; d > 0; d--) {
			int[] prev = trace[d - 1]; // index = k + (d - 1)
			int k = x - y;
			int prevK = (k == -d || (k != d && prev[k - 1 + d - 1] < prev[k + 1 + d - 1])) ? k + 1 : k - 1;
			int prevX = prev[prevK + d - 1];
			int prevY = prevX - prevK;
			if (prevK == k + 1) {
				inserted[bLo + prevY] = true;
			} else {
				deleted[aLo + prevX] = true;
			}
			x = prevX;
			y = prevY;
		}
		return true;
	}

	/**
	 * Equal lines make the edit script ambiguous: a changed line can come out as an added line plus a removal a few lines
	 * away. Close hunks that mix pure insertions and pure deletions are aligned again with the same number of edits, but
	 * pairing as many deleted with inserted lines as possible (those count as modified).
	 */
	private static void realign(int[] a, int[] b, int start, int endA, int endB, boolean[] deleted, boolean[] inserted) {
		int i = start;
		int j = start;
		int clusterI = -1; // start of the open cluster, -1 if none
		int clusterJ = -1;
		int lastI = -1; // end of the last hunk of the cluster
		int lastJ = -1;
		boolean pure = false; // the cluster has a hunk with only deletions or only insertions
		boolean anyDeleted = false;
		boolean anyInserted = false;
		while (i < endA || j < endB) {
			if ((i < endA && deleted[i]) || (j < endB && inserted[j])) {
				int hunkI = i;
				int hunkJ = j;
				while (i < endA && deleted[i]) {
					i++;
				}
				while (j < endB && inserted[j]) {
					j++;
				}
				if (clusterI >= 0 && hunkI - lastI > CLUSTER_GAP) {
					realignCluster(a, b, clusterI, lastI, clusterJ, lastJ, pure && anyDeleted && anyInserted, deleted, inserted);
					clusterI = -1;
				}
				if (clusterI < 0) {
					clusterI = hunkI;
					clusterJ = hunkJ;
					pure = false;
					anyDeleted = false;
					anyInserted = false;
				}
				boolean hasDeleted = i > hunkI;
				boolean hasInserted = j > hunkJ;
				pure |= hasDeleted != hasInserted;
				anyDeleted |= hasDeleted;
				anyInserted |= hasInserted;
				lastI = i;
				lastJ = j;
			} else {
				i++;
				j++;
			}
		}
		if (clusterI >= 0) {
			realignCluster(a, b, clusterI, lastI, clusterJ, lastJ, pure && anyDeleted && anyInserted, deleted, inserted);
		}
	}

	/** Edit script of a[i0..i1) into b[j0..j1) with the fewest edits and, among those, the most deleted lines paired with inserted ones */
	private static void realignCluster(int[] a, int[] b, int i0, int i1, int j0, int j1, boolean needed, boolean[] deleted, boolean[] inserted) {
		int n = i1 - i0;
		int m = j1 - j0;
		if (!needed || (long) (n + 1) * (m + 1) > MAX_REALIGN_CELLS) {
			return;
		}
		final int unit = 1 << 12; // cost of one inserted or deleted line; a pair costs one less than the two separate edits
		int[][] cost = new int[n + 1][m + 1];
		for (int x = 1; x <= n; x++) {
			cost[x][0] = x * unit;
		}
		for (int y = 1; y <= m; y++) {
			cost[0][y] = y * unit;
		}
		for (int x = 1; x <= n; x++) {
			for (int y = 1; y <= m; y++) {
				if (a[i0 + x - 1] == b[j0 + y - 1]) {
					cost[x][y] = cost[x - 1][y - 1];
				} else {
					cost[x][y] = Math.min(cost[x - 1][y - 1] + 2 * unit - 1, Math.min(cost[x - 1][y], cost[x][y - 1]) + unit);
				}
			}
		}

		Arrays.fill(deleted, i0, i1, false);
		Arrays.fill(inserted, j0, j1, false);
		int x = n;
		int y = m;
		while (x > 0 || y > 0) {
			if (x > 0 && y > 0 && a[i0 + x - 1] == b[j0 + y - 1]) {
				x--;
				y--;
			} else if (x > 0 && y > 0 && cost[x][y] == cost[x - 1][y - 1] + 2 * unit - 1) {
				deleted[i0 + --x] = true;
				inserted[j0 + --y] = true;
			} else if (x > 0 && cost[x][y] == cost[x - 1][y] + unit) {
				deleted[i0 + --x] = true;
			} else {
				inserted[j0 + --y] = true;
			}
		}
	}

	/** Deleted lines between two matches are contiguous: they are counted at the current line where their block starts */
	private static Result toResult(boolean[] deleted, boolean[] inserted) {
		int n = deleted.length;
		int m = inserted.length;
		boolean[] deletedAt = new boolean[m + 1];
		int i = 0;
		int j = 0;
		while (i < n || j < m) {
			if (i < n && deleted[i]) {
				deletedAt[j] = true;
				i++;
			} else if (j < m && inserted[j]) {
				j++;
			} else {
				i++;
				j++;
			}
		}

		byte[] marks = new byte[m];
		boolean[] removedBefore = new boolean[m + 1];
		j = 0;
		while (j <= m) {
			if (j < m && inserted[j]) {
				byte mark = deletedAt[j] ? MODIFIED : ADDED;
				while (j < m && inserted[j]) {
					marks[j++] = mark;
				}
			} else {
				removedBefore[j] = deletedAt[j];
				j++;
			}
		}
		return new Result(marks, removedBefore);
	}
}
