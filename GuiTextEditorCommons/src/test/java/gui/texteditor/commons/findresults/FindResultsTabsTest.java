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
package gui.texteditor.commons.findresults;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Font;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

import javax.swing.SwingUtilities;

import org.junit.BeforeClass;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import resources.GeneralConfig;

public class FindResultsTabsTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** The application sets it at start */
	@BeforeClass
	public static void fonts() {
		if (GeneralConfig.BUTTON_TAB_HEAD_FONT == null) {
			GeneralConfig.BUTTON_TAB_HEAD_FONT = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
		}
	}

	private static String repeat(String text, int times) {
		StringBuilder all = new StringBuilder();
		for (int i = 0; i < times; i++) {
			all.append(text);
		}
		return all.toString();
	}

	private static void assertSameAfterFile(String text, String regex) throws Exception {
		int[] found = TextFinder.find(text, Pattern.compile(regex, Pattern.MULTILINE), false, 100000, () -> false);
		assertTrue(regex, found.length > 0);
		FindResultsModel.Group live = new FindResultsModel.Group("key", "title \u00e8", text, found);
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		live.write(new DataOutputStream(bytes));
		FindResultsModel.Group back = FindResultsModel.Group.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())), "key");
		assertEquals(live.title, back.title);
		assertEquals(live.count(), back.count());
		assertEquals(live.widestRow() > 0, back.widestRow() > 0);
		for (int i = 0; i < live.count(); i++) {
			String at = regex + " match " + i;
			assertEquals(at, live.start(i), back.start(i));
			assertEquals(at, live.end(i), back.end(i));
			assertEquals(at, live.line(i), back.line(i));
			assertTrue(at, live.matched(i).startsWith(back.matched(i)));
			assertEquals(at, Math.min(1000, live.matched(i).length()), Math.min(1000, back.matched(i).length()));
			assertEquals(at, live.snippet(i).text, back.snippet(i).text);
			assertEquals(at, live.snippet(i).from, back.snippet(i).from);
			assertEquals(at, live.snippet(i).to, back.snippet(i).to);
		}
	}

	@Test
	public void theCompactCopyShowsTheSameResults() throws Exception {
		String emoji = "\uD83D\uDE00";
		String longLine = repeat(emoji, 200) + "needle" + repeat("x", 100) + "needle" + repeat(emoji, 400) + "needle";
		String text = "needle at start\n\ta tab needle\r\n\n" + longLine + "\nnothing\n" + repeat("y", 900) + "needle" + repeat("z", 3)
				+ "\nlast needle needle";
		assertSameAfterFile(text, "needle");
		assertSameAfterFile(text, "needle\\r?\\n"); // over two lines
		assertSameAfterFile(text, "y+needle"); // longer than the shown part
		assertSameAfterFile(text, "x{100}needle(\uD83D\uDE00)+");
		assertSameAfterFile(repeat("abc\n", 5000), "b");
	}

	@Test
	public void theCopyHoldsOnlyWhatIsShown() throws Exception {
		String text = repeat("a line without anything\n", 20000) + "needle\n";
		FindResultsModel.Group group = new FindResultsModel.Group("k", "t", text,
				TextFinder.find(text, Pattern.compile("needle"), false, 10, () -> false));
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		group.write(new DataOutputStream(bytes));
		assertTrue(bytes.size() + " bytes", bytes.size() < 100);
	}

	private static void edt(Runnable action) throws Exception {
		SwingUtilities.invokeAndWait(action);
	}

	private interface Condition {
		boolean met();
	}

	private static void await(Condition condition) throws Exception {
		boolean[] met = new boolean[1];
		for (int i = 0; i < 500 && !met[0]; i++) {
			Thread.sleep(10);
			edt(() -> met[0] = condition.met());
		}
		assertTrue(met[0]);
	}

	private static List<FindResultsPanel.Source> sources() {
		return Arrays.asList(new FindResultsPanel.Source(1, "first", () -> "one two\none"),
				new FindResultsPanel.Source(2, "second", () -> "two one"));
	}

	private static void search(FindResultsTabs tabs, String word) throws Exception {
		edt(() -> tabs.search(sources(), Pattern.compile(word), false, word, "v", "all"));
		await(() -> !tabs.activePage().isSearching() && tabs.activePage().model().getSize() > 0);
	}

	private static int files(File root) {
		int files = 0;
		File[] folders = root.listFiles();
		for (File folder : folders == null ? new File[0] : folders) {
			for (File file : folder.listFiles()) {
				files += file.getName().endsWith(".bin") ? 1 : 0;
			}
		}
		return files;
	}

	@Test
	public void everySearchHasItsTabAndOnlyTheShownOneStaysInMemory() throws Exception {
		File root = tmp.newFolder("history");
		ResultsSpill spill = new ResultsSpill(root);
		int[] closed = new int[1];
		List<String> opened = new ArrayList<String>();
		FindResultsTabs[] made = new FindResultsTabs[1];
		edt(() -> made[0] = new FindResultsTabs((group, match) -> opened.add(group.key + ":" + group.start(match)), () -> closed[0]++, spill));
		FindResultsTabs tabs = made[0];

		search(tabs, "one");
		await(() -> files(root) == 1);
		edt(() -> tabs.page(0).model().setCollapsed(1, true));
		search(tabs, "two");
		await(() -> files(root) == 2 && tabs.isUnloaded(0));
		edt(() -> {
			assertEquals(2, tabs.getTabCount());
			assertEquals("the hidden tab gave its results up", 0, tabs.page(0).model().getSize());
			tabs.setSelectedIndex(0);
			assertFalse(tabs.isUnloaded(0));
			assertEquals(2, tabs.page(0).model().groups().size());
			assertEquals(Integer.valueOf(1), tabs.page(0).model().groups().get(0).key);
			assertTrue(tabs.page(0).model().groups().get(1).isCollapsed());
			assertEquals(8, tabs.page(0).model().groups().get(0).start(1));
			assertTrue(tabs.isUnloaded(1));
		});

		search(tabs, "one");
		edt(() -> assertEquals("the same search is refreshed in its tab", 2, tabs.getTabCount()));

		edt(() -> {
			tabs.rename(1, "  Second  ");
			tabs.setPinned(1, true);
			assertEquals("Second", tabs.getTabName(0));
			assertTrue(tabs.isPinned(0));
			assertEquals("the selected tab stays selected", 1, tabs.getSelectedIndex());
			tabs.close(0);
			assertEquals("a pinned tab does not close", 2, tabs.getTabCount());
		});
		search(tabs, "two");
		edt(() -> assertEquals("a pinned tab is never searched over", 3, tabs.getTabCount()));

		edt(() -> tabs.suspend());
		await(() -> tabs.isUnloaded(0) && tabs.isUnloaded(1) && tabs.isUnloaded(2));

		edt(() -> {
			tabs.buildMenu(0); // every label is there
			tabs.setPinned(0, false);
			tabs.close(2);
			tabs.close(1);
			assertEquals(0, closed[0]);
			tabs.close(0);
			assertEquals("closing the last tab closes the panel", 1, closed[0]);
			assertNull(tabs.activePage());
		});
		await(() -> files(root) == 0);
		spill.dispose();
		assertEquals(0, root.list().length);
	}

	@Test
	public void whatIsFoundInASecretTextNeverGoesToDisk() throws Exception {
		File root = tmp.newFolder("secret");
		ResultsSpill spill = new ResultsSpill(root);
		FindResultsTabs[] made = new FindResultsTabs[1];
		edt(() -> made[0] = new FindResultsTabs((group, match) -> { }, () -> { }, spill));
		FindResultsTabs tabs = made[0];
		List<FindResultsPanel.Source> secret = Arrays.asList(new FindResultsPanel.Source(1, "plain", () -> "one"),
				new FindResultsPanel.Source(2, "secret", () -> "one two").memoryOnly(true));
		edt(() -> tabs.search(secret, Pattern.compile("one"), false, "one", "v", "all"));
		await(() -> !tabs.activePage().isSearching() && tabs.activePage().model().getSize() > 0);
		search(tabs, "two");
		await(() -> files(root) == 1);
		edt(() -> {
			assertFalse(tabs.isUnloaded(0));
			assertEquals(2, tabs.page(0).model().groups().size());
		});
		assertEquals("only the other search was written", 1, files(root));
		spill.dispose();
	}

	@Test
	public void onlyTheLastTabsThatAreNotPinnedAreKept() throws Exception {
		ResultsSpill spill = new ResultsSpill(tmp.newFolder("cap"));
		FindResultsTabs[] made = new FindResultsTabs[1];
		edt(() -> made[0] = new FindResultsTabs((group, match) -> { }, () -> { }, spill));
		FindResultsTabs tabs = made[0];
		search(tabs, "one");
		edt(() -> tabs.setPinned(0, true));
		for (int i = 0; i < FindResultsTabs.MAX_UNPINNED + 3; i++) {
			search(tabs, "o|w" + i);
		}
		edt(() -> {
			assertEquals(FindResultsTabs.MAX_UNPINNED + 1, tabs.getTabCount());
			assertEquals("one", tabs.getTabName(0));
			assertEquals("o|w3", tabs.getTabName(1));
		});
		spill.dispose();
	}

	@Test
	public void foldersLeftBehindGoAndTheOnesInUseStay() throws Exception {
		File root = tmp.newFolder("purge");
		File dead = new File(root, "dead");
		File alive = new File(root, "alive");
		assertTrue(dead.mkdir() && alive.mkdir());
		assertTrue(new File(dead, ".lock").createNewFile() && new File(dead, "1.bin").createNewFile());
		try (RandomAccessFile held = new RandomAccessFile(new File(alive, ".lock"), "rw"); FileLock lock = held.getChannel().lock()) {
			new ResultsSpill(root).purgeStale();
			assertFalse(dead.exists());
			assertTrue(alive.exists());
		}
		new ResultsSpill(root).purgeStale();
		assertFalse(alive.exists());
	}
}
