package gui.texteditor.commons.diff;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Random;

import org.junit.Test;

public class LineDiffTest {

	private static final byte N = LineDiff.NONE;
	private static final byte A = LineDiff.ADDED;
	private static final byte M = LineDiff.MODIFIED;

	private static LineDiff.Result diff(String saved, String current) {
		return LineDiff.diff(LineDiff.lines(saved), LineDiff.lines(current));
	}

	private static boolean[] removed(int size, int... at) {
		boolean[] result = new boolean[size];
		for (int i : at) {
			result[i] = true;
		}
		return result;
	}

	@Test
	public void sameTextIsClean() {
		assertTrue(diff("a\nb\nc\n", "a\r\nb\r\nc\r\n").isClean());
		assertTrue(diff("", "").isClean());
	}

	@Test
	public void addedLines() {
		LineDiff.Result r = diff("a\nb\nc", "a\nx\ny\nb\nc");
		assertArrayEquals(new byte[] {N, A, A, N, N}, r.marks);
		assertArrayEquals(new boolean[6], r.removedBefore);
	}

	@Test
	public void modifiedLine() {
		LineDiff.Result r = diff("a\nb\nc", "a\nB\nc");
		assertArrayEquals(new byte[] {N, M, N}, r.marks);
		assertArrayEquals(new boolean[4], r.removedBefore);
	}

	@Test
	public void removedLines() {
		LineDiff.Result r = diff("a\nb\nc\nd", "a\nd");
		assertArrayEquals(new byte[] {N, N}, r.marks);
		assertArrayEquals(removed(3, 1), r.removedBefore);
	}

	@Test
	public void removedAtStartAndEnd() {
		LineDiff.Result r = diff("x\na\nb\ny", "a\nb");
		assertArrayEquals(new byte[] {N, N}, r.marks);
		assertArrayEquals(removed(3, 0, 2), r.removedBefore);
	}

	@Test
	public void newFileContentAllAdded() {
		LineDiff.Result r = LineDiff.diff(new String[0], LineDiff.lines("a\nb"));
		assertArrayEquals(new byte[] {A, A}, r.marks);
	}

	@Test
	public void tooManyEditsMarksTheBlockAsModified() {
		StringBuilder saved = new StringBuilder("head\n");
		StringBuilder current = new StringBuilder("head\n");
		for (int i = 0; i < LineDiff.MAX_EDITS; i++) {
			saved.append("s").append(i).append('\n');
			current.append("c").append(i).append('\n');
		}
		saved.append("tail");
		current.append("tail");
		LineDiff.Result r = diff(saved.toString(), current.toString());
		assertEquals(N, r.marks[0]);
		assertEquals(M, r.marks[1]);
		assertEquals(M, r.marks[LineDiff.MAX_EDITS]);
		assertEquals(N, r.marks[LineDiff.MAX_EDITS + 1]);
	}

	/** The diff is minimal: the unchanged current lines are as many as the longest common subsequence */
	@Test
	public void randomTextsKeepTheLongestCommonPart() {
		Random random = new Random(42);
		for (int round = 0; round < 300; round++) {
			String[] a = randomLines(random);
			String[] b = randomLines(random);
			LineDiff.Result r = LineDiff.diff(a, b);
			int unchanged = 0;
			for (byte mark : r.marks) {
				if (mark == N) {
					unchanged++;
				}
			}
			assertEquals("round " + round, lcs(a, b), unchanged);
			// a removal marker is never next to a changed line: those count as modified
			for (int i = 0; i < r.removedBefore.length; i++) {
				if (r.removedBefore[i] && i < r.marks.length) {
					assertEquals("round " + round, N, r.marks[i]);
				}
			}
		}
	}

	private static String[] randomLines(Random random) {
		String[] lines = new String[random.nextInt(25)];
		for (int i = 0; i < lines.length; i++) {
			lines[i] = String.valueOf((char) ('a' + random.nextInt(5)));
		}
		return lines;
	}

	private static int lcs(String[] a, String[] b) {
		int[][] table = new int[a.length + 1][b.length + 1];
		for (int i = 1; i <= a.length; i++) {
			for (int j = 1; j <= b.length; j++) {
				table[i][j] = a[i - 1].equals(b[j - 1]) ? table[i - 1][j - 1] + 1 : Math.max(table[i - 1][j], table[i][j - 1]);
			}
		}
		return table[a.length][b.length];
	}
}
