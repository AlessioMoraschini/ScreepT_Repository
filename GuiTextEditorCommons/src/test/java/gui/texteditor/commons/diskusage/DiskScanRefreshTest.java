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
package gui.texteditor.commons.diskusage;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Set;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Applying what changed on the disk to a finished scan, without scanning again. */
public class DiskScanRefreshTest {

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

	private static Set<String> names(DiskScan scan) {
		Set<String> names = new HashSet<String>();
		for (DiskScan.Entry e : scan.entries()) {
			names.add(e.name);
		}
		return names;
	}

	/** The types always add up to the total, whatever was changed */
	private static void assertConsistent(DiskScan scan) {
		long sum = 0;
		for (long b : scan.bytesByCategory()) {
			sum += b;
		}
		assertEquals("types add up to the total", scan.totalBytes(), sum);
	}

	private DiskScan scanned(File root, int max) throws Exception {
		DiskScan scan = new DiskScan(max);
		scan.addRoot(root.toPath());
		await(scan);
		return scan;
	}

	@Test(timeout = 30000)
	public void filesCreatedAndDeletedAreApplied() throws Exception {
		File root = tmp.newFolder("r");
		file(root, "a.zip", 100);
		File sub = new File(root, "sub");
		File video = file(sub, "b.mp4", 200);
		DiskScan scan = scanned(root, 1000);
		assertEquals(300, scan.totalBytes());

		file(root, "c.txt", 30);
		assertTrue(video.delete());
		long before = scan.version();
		assertTrue(scan.refreshFolder(root.toPath()));
		assertTrue(scan.refreshFolder(sub.toPath()));

		assertTrue(scan.version() > before);
		assertEquals(2, scan.fileCount());
		assertEquals(130, scan.totalBytes());
		assertEquals(100, scan.bytesByCategory()[DiskScan.Category.ARCHIVES.ordinal()]);
		assertEquals(30, scan.bytesByCategory()[DiskScan.Category.DOCUMENTS.ordinal()]);
		assertEquals(0, scan.bytesByCategory()[DiskScan.Category.VIDEO.ordinal()]);
		assertEquals(new HashSet<String>(java.util.Arrays.asList("a.zip", "c.txt")), names(scan));
		assertEquals("the tree follows", 0, scan.find(sub.toPath()).bytes());
		assertEquals(130, scan.roots().get(0).folder.bytes());
		assertConsistent(scan);
	}

	@Test(timeout = 30000)
	public void nothingChangedMeansNothingDone() throws Exception {
		File root = tmp.newFolder("same");
		file(root, "a.zip", 100);
		DiskScan scan = scanned(root, 1000);
		long before = scan.version();
		assertFalse(scan.refreshFolder(root.toPath()));
		assertEquals(before, scan.version());
	}

	@Test(timeout = 30000)
	public void aFileThatGrewIsReplaced() throws Exception {
		File root = tmp.newFolder("grow");
		File zip = file(root, "a.zip", 100);
		DiskScan scan = scanned(root, 1000);
		Files.write(zip.toPath(), new byte[300]);
		assertTrue(scan.refreshFolder(root.toPath()));
		assertEquals(1, scan.fileCount());
		assertEquals(300, scan.totalBytes());
		assertEquals(1, scan.entries().size());
		assertEquals(300, scan.entries().get(0).size);
		assertConsistent(scan);
	}

	@Test(timeout = 30000)
	public void aNewFolderIsScannedAndAFolderGoneLeavesTheTree() throws Exception {
		File root = tmp.newFolder("tree");
		file(root, "a.zip", 100);
		File old = new File(root, "old");
		file(old, "o.mp4", 400);
		DiskScan scan = scanned(root, 1000);

		File fresh = new File(root, "fresh");
		file(fresh, "x.jpg", 50);
		file(new File(fresh, "deeper"), "y.jpg", 70);
		// the event can come from deep inside the new folder: the closest scanned one is read
		assertTrue(scan.refreshFolder(new File(fresh, "deeper").toPath()));
		await(scan);
		assertNotNull(scan.find(fresh.toPath()));
		assertNotNull(scan.find(new File(fresh, "deeper").toPath()));
		assertEquals(620, scan.totalBytes());
		assertTrue("complete again", scan.roots().get(0).folder.isComplete());

		for (File f : old.listFiles()) {
			assertTrue(f.delete());
		}
		assertTrue(old.delete());
		assertTrue(scan.refreshFolder(root.toPath()));
		assertNull(scan.find(old.toPath()));
		assertEquals(220, scan.totalBytes());
		assertEquals(3, scan.fileCount());
		assertEquals(0, scan.bytesByCategory()[DiskScan.Category.VIDEO.ordinal()]);
		assertConsistent(scan);
	}

	@Test(timeout = 30000)
	public void withMoreFilesThanTheListKeepsTheTotalsStayExact() throws Exception {
		File root = tmp.newFolder("many");
		for (int i = 1; i <= 20; i++) {
			file(root, "f" + i + ".bin", i * 10);
		}
		DiskScan scan = scanned(root, 5); // the list keeps the five heaviest
		assertEquals(2100, scan.totalBytes());

		assertTrue(new File(root, "f1.bin").delete()); // small: not in the list
		assertTrue(new File(root, "f20.bin").delete()); // heavy: in the list
		file(root, "new.bin", 7);
		assertTrue(scan.refreshFolder(root.toPath()));

		assertEquals(19, scan.fileCount());
		assertEquals(2100 - 10 - 200 + 7, scan.totalBytes());
		assertFalse(names(scan).contains("f20.bin"));
		assertConsistent(scan);
	}
}
