package gui.texteditor.commons.diskusage;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

import org.junit.Rule;
import java.util.HashMap;
import java.util.Map;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertArrayEquals;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class DiskScanTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static File file(File dir, String name, int size) throws Exception {
		dir.mkdirs();
		File f = new File(dir, name);
		Files.write(f.toPath(), new byte[size]);
		return f;
	}

	private static void await(DiskScan scan) throws Exception {
		while (scan.isRunning()) {
			Thread.sleep(10);
		}
	}

	@Test(timeout = 30000)
	public void keepsTheHeaviestButCountsEverything() throws Exception {
		File root = tmp.newFolder("data");
		for (int i = 1; i <= 20; i++) {
			file(new File(root, "d" + i % 3 + "/deeper"), "f" + i + (i % 2 == 0 ? ".mp4" : ".txt"), i * 100);
		}
		DiskScan scan = new DiskScan(5);
		assertNotNull(scan.addRoot(root.toPath()).root);
		await(scan);
		assertEquals(20, scan.fileCount());
		List<DiskScan.Entry> kept = scan.entries();
		assertEquals(5, kept.size());
		for (DiskScan.Entry e : kept) {
			assertTrue(e.size >= 1600);
		}
		assertEquals(11000, scan.bytesByCategory()[DiskScan.Category.VIDEO.ordinal()]);
		assertEquals(10000, scan.bytesByCategory()[DiskScan.Category.DOCUMENTS.ordinal()]);
	}

	@Test(timeout = 30000)
	public void rootsNeverOverlap() throws Exception {
		File root = tmp.newFolder("foo");
		File sibling = tmp.newFolder("foobar");
		File child = new File(root, "child");
		file(child, "a.bin", 10);
		DiskScan scan = new DiskScan();
		scan.addRoot(child.toPath());
		scan.addRoot(sibling.toPath());
		await(scan);
		DiskScan.Added parent = scan.addRoot(root.toPath());
		assertEquals(1, parent.replaced);
		assertNull(scan.addRoot(child.toPath()).root);
		assertNull(scan.addRoot(root.toPath()).root);
		await(scan);
		assertEquals(2, scan.roots().size());
		assertEquals("counted once", 1, scan.fileCount());
		scan.removeRoot(parent.root);
		assertEquals(0, scan.fileCount());
		assertTrue(scan.entries().isEmpty());
	}

	@Test(timeout = 30000)
	public void deletedFilesLeaveTheResults() throws Exception {
		File root = tmp.newFolder("del");
		File big = file(root, "big.zip", 500);
		File small = file(root, "small.zip", 5);
		DiskScan scan = new DiskScan();
		scan.addRoot(root.toPath());
		await(scan);
		List<DiskScan.Entry> chosen = scan.entries();
		chosen.removeIf(e -> !e.name.equals("big.zip"));
		assertTrue(scan.delete(chosen).isEmpty());
		assertFalse(big.exists());
		assertTrue(small.exists());
		assertEquals(1, scan.entries().size());
		assertEquals(1, scan.fileCount());
		assertEquals(5, scan.bytesByCategory()[DiskScan.Category.ARCHIVES.ordinal()]);
	}

	@Test(timeout = 60000)
	public void deletingThousandsOfFilesAtOnceIsQuick() throws Exception {
		File root = tmp.newFolder("many");
		for (int i = 0; i < 5000; i++) {
			file(root, "f" + i, i % 7);
		}
		DiskScan scan = new DiskScan();
		scan.addRoot(root.toPath());
		await(scan);
		long start = System.currentTimeMillis();
		assertTrue(scan.delete(scan.entries()).isEmpty());
		assertTrue(System.currentTimeMillis() - start < 20000);
		assertEquals(0, scan.fileCount());
		assertTrue(scan.entries().isEmpty());
		assertEquals(0, root.list().length);
	}

	@Test(timeout = 30000)
	public void junctionsAreNotFollowed() throws Exception {
		if (!System.getProperty("os.name").toLowerCase().contains("win")) {
			return;
		}
		File root = tmp.newFolder("junction");
		File real = new File(root, "real");
		file(real, "a.bin", 10);
		new ProcessBuilder("cmd.exe", "/c", "mklink", "/J", new File(root, "link").getAbsolutePath(), real.getAbsolutePath()).start()
				.waitFor();
		DiskScan scan = new DiskScan();
		scan.addRoot(root.toPath());
		await(scan);
		assertEquals(1, scan.fileCount());
		new File(root, "link").delete(); // the junction itself, before the temporary folder is cleaned
	}

	@Test(timeout = 30000)
	public void foldersAddUpTheirSubFoldersHeaviestFirst() throws Exception {
		File root = tmp.newFolder("tree");
		file(new File(root, "small"), "a.txt", 10);
		file(new File(root, "big/inner"), "b.bin", 1000);
		file(new File(root, "big"), "c.bin", 500);
		file(root, "d.bin", 1);
		DiskScan scan = new DiskScan();
		DiskScan.Root r = scan.addRoot(root.toPath()).root;
		await(scan);
		assertEquals(1511, r.folder.bytes());
		assertEquals(4, r.folder.files());
		List<DiskScan.Folder> children = r.folder.children();
		DiskScan.Folder big = children.get(0);
		assertEquals("big", big.name);
		assertEquals(1500, big.bytes());
		assertEquals("small", children.get(1).name);
		assertEquals(r.dir.resolve("big"), big.path());

		DiskScan.Entry b = null;
		for (DiskScan.Entry e : scan.entries()) {
			if (e.name.equals("b.bin")) {
				b = e;
			}
		}
		assertTrue(big.contains(b.folder));
		assertTrue(r.folder.contains(b.folder));
		assertTrue(!children.get(1).contains(b.folder));
		assertTrue(scan.delete(Arrays.asList(b)).isEmpty());
		assertEquals(500, big.bytes());
		assertEquals(511, r.folder.bytes());
		assertEquals(3, r.folder.files());
	}

	/** The native listing must see what java.nio sees: names, sizes, dates; no junctions. */
	@Test(timeout = 30000)
	public void nativeListingMatchesJavaNio() throws Exception {
		if (!System.getProperty("os.name").toLowerCase().contains("win")) {
			return;
		}
		assertTrue("JNA is on the class path of the app: the fast listing must be on", WinDirLister.AVAILABLE);
		File root = tmp.newFolder("native");
		File big = file(root, "big file.mkv", 123_457);
		file(root, "empty.txt", 0);
		file(new File(root, "sub"), "x.bin", 7);
		new ProcessBuilder("cmd.exe", "/c", "mklink", "/J", new File(root, "link").getAbsolutePath(), new File(root, "sub").getAbsolutePath())
				.start().waitFor();
		final List<String> folders = new java.util.ArrayList<String>();
		final java.util.Map<String, long[]> files = new java.util.HashMap<String, long[]>();
		assertTrue(WinDirLister.list(root.toPath(), new WinDirLister.Sink() {
			@Override
			public void folder(String name) {
				folders.add(name);
			}

			@Override
			public void file(String name, long size, long created, long modified) {
				files.put(name, new long[] { size, modified });
			}
		}, () -> false));
		assertEquals(Arrays.asList("sub"), folders);
		assertEquals(2, files.size());
		assertEquals(123_457, files.get("big file.mkv")[0]);
		assertEquals(0, files.get("empty.txt")[0]);
		assertTrue(Math.abs(files.get("big file.mkv")[1] - big.lastModified()) < 2000);
		assertTrue("a missing folder cannot be read", !WinDirLister.list(new File(root, "missing").toPath(), null, () -> false));
		new File(root, "link").delete();
	}

	/** A few levels of folders; returns the one that the tests add on its own */
	private File nested(File root) throws Exception {
		for (int i = 0; i < 40; i++) {
			File leaf = new File(root, "a/b/c" + i % 4 + "/d" + i);
			file(leaf, "f" + i + ".txt", 100 + i);
			file(leaf.getParentFile(), "g" + i + ".mp4", 7);
		}
		file(root, "top.bin", 3);
		file(new File(root, "other"), "o.zip", 11);
		return new File(root, "a/b");
	}

	/** Same bytes, files and sub folders everywhere, and every size final */
	private static void assertSameTree(DiskScan.Folder expected, DiskScan.Folder found) {
		assertEquals(expected.path().toString(), expected.bytes(), found.bytes());
		assertEquals(expected.path().toString(), expected.files(), found.files());
		assertEquals(expected.path(), found.path());
		assertTrue(found.path().toString(), found.isComplete());
		Map<String, DiskScan.Folder> children = new HashMap<String, DiskScan.Folder>();
		for (DiskScan.Folder child : found.children()) {
			assertSame(found, child.parent);
			assertSame(found.root, child.root);
			children.put(child.name, child);
		}
		assertEquals(expected.path().toString(), expected.children().size(), children.size());
		for (DiskScan.Folder child : expected.children()) {
			assertSameTree(child, children.get(child.name));
		}
	}

	private static DiskScan scanned(File folder) throws Exception {
		DiskScan scan = new DiskScan();
		scan.addRoot(folder.toPath());
		await(scan);
		return scan;
	}

	@Test(timeout = 60000)
	public void aParentAddedLaterDoesNotReadItsScannedSubFolderAgain() throws Exception {
		File root = tmp.newFolder("reuse");
		File inner = nested(root);
		DiskScan fresh = scanned(root);
		DiskScan scan = scanned(inner);
		DiskScan.Folder before = scan.roots().get(0).folder;
		// a file added now is not in the old results: it would be found only by reading the folder again
		file(inner, "late.bin", 1000);
		DiskScan.Added added = scan.addRoot(root.toPath());
		await(scan);
		assertEquals(1, added.reused);
		assertEquals(1, scan.roots().size());
		assertSame(before, scan.find(inner.toPath()));
		assertSameTree(fresh.roots().get(0).folder, added.root.folder);
		assertArrayEquals(fresh.bytesByCategory(), scan.bytesByCategory());
		assertEquals(fresh.entries().size(), scan.entries().size());
	}

	@Test(timeout = 60000)
	public void aParentAddedWhileTheSubFolderIsBeingScannedCountsEverythingOnce() throws Exception {
		File root = tmp.newFolder("running");
		File inner = nested(root);
		DiskScan fresh = scanned(root);
		for (int i = 0; i < 40; i++) {
			DiskScan scan = new DiskScan(DiskScan.DEFAULT_MAX_ENTRIES, i % 4 < 2 ? DiskScanMode.BASE : DiskScanMode.ULTRA);
			scan.addRoot(inner.toPath());
			if (i % 2 == 1) {
				Thread.sleep(i % 5);
			}
			DiskScan.Added added = scan.addRoot(root.toPath());
			await(scan);
			assertSameTree(fresh.roots().get(0).folder, added.root.folder);
			assertArrayEquals(fresh.bytesByCategory(), scan.bytesByCategory());
			assertEquals(fresh.entries().size(), scan.entries().size());
			scan.stop();
		}
	}

	@Test(timeout = 90000)
	public void foldersAddedOneAboveTheOtherWhileScanningCountEverythingOnce() throws Exception {
		File root = tmp.newFolder("chain");
		File inner = nested(root);
		DiskScan fresh = scanned(root);
		for (int i = 0; i < 40; i++) {
			DiskScan scan = new DiskScan(DiskScan.DEFAULT_MAX_ENTRIES, i % 4 < 2 ? DiskScanMode.BASE : DiskScanMode.ULTRA);
			scan.addRoot(new File(inner, "c1").toPath());
			scan.addRoot(inner.toPath());
			if (i % 2 == 1) {
				Thread.sleep(i % 4);
			}
			scan.addRoot(inner.getParentFile().toPath());
			DiskScan.Added added = scan.addRoot(root.toPath());
			await(scan);
			assertSameTree(fresh.roots().get(0).folder, added.root.folder);
			assertArrayEquals(fresh.bytesByCategory(), scan.bytesByCategory());
			assertEquals(fresh.entries().size(), scan.entries().size());
			scan.stop();
		}
	}

	@Test(timeout = 60000)
	public void foldersOnlyHasTheSameSizesAndNoFiles() throws Exception {
		File root = tmp.newFolder("sizes");
		File inner = nested(root);
		DiskScan fresh = scanned(root);
		DiskScan scan = new DiskScan();
		scan.setFoldersOnly(true);
		scan.addRoot(inner.toPath());
		DiskScan.Added added = scan.addRoot(root.toPath());
		await(scan);
		assertSameTree(fresh.roots().get(0).folder, added.root.folder);
		assertArrayEquals(fresh.bytesByCategory(), scan.bytesByCategory());
		assertTrue(scan.entries().isEmpty());
		assertNull(scan.find(new File(root, "nothing").toPath()));
		assertEquals(scan.find(inner.toPath()).bytes(), fresh.find(inner.toPath()).bytes());
	}

	@Test(timeout = 60000)
	public void aSizesOnlySubFolderIsReadAgainWhenTheFilesAreWanted() throws Exception {
		File root = tmp.newFolder("again");
		File inner = nested(root);
		DiskScan fresh = scanned(root);
		DiskScan scan = new DiskScan();
		scan.setFoldersOnly(true);
		scan.addRoot(inner.toPath());
		await(scan);
		scan.setFoldersOnly(false);
		DiskScan.Added added = scan.addRoot(root.toPath());
		await(scan);
		assertEquals(0, added.reused);
		assertEquals(1, added.replaced);
		assertSameTree(fresh.roots().get(0).folder, added.root.folder);
		assertEquals(fresh.entries().size(), scan.entries().size());
	}

	/** Paints the window off screen into -Ddiskusage.render=file.png (skipped otherwise). */
	@Test(timeout = 60000)
	public void renderWindow() throws Exception {
		String target = System.getProperty("diskusage.render");
		if (target == null) {
			return;
		}
		File root = tmp.newFolder("render");
		file(new File(root, "Videos"), "holiday.mp4", 900_000);
		file(new File(root, "Backups/2026"), "backup.zip", 500_000);
		file(root, "photo.jpg", 250_000);
		file(root, "notes.pdf", 60_000);
		if (Boolean.getBoolean("diskusage.dark")) {
			javax.swing.UIManager.setLookAndFeel("com.formdev.flatlaf.FlatDarkLaf");
		}
		System.setProperty("screept.diskusage.statsNode", "screept/test/diskusage");
		java.util.prefs.Preferences.userRoot().node("screept/test/diskusage").putBoolean("foldersOnly",
				Boolean.getBoolean("diskusage.foldersOnly"));
		final DiskUsageFrame[] frame = new DiskUsageFrame[1];
		SwingUtilities.invokeAndWait(() -> {
			frame[0] = new DiskUsageFrame();
			frame[0].addFolders(Arrays.asList(root));
		});
		Thread.sleep(1500);
		SwingUtilities.invokeAndWait(() -> {
			frame[0].refresh(true);
			frame[0].setSize(1150, 760);
			frame[0].addNotify();
			frame[0].validate();
			BufferedImage img = new BufferedImage(1150, 760, BufferedImage.TYPE_INT_RGB);
			frame[0].getRootPane().paint(img.createGraphics());
			try {
				ImageIO.write(img, "png", new File(target));
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
			frame[0].dispose();
		});
	}
}
