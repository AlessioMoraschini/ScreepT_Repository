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
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.SwingUtilities;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The folders are watched: a file that appears or goes away reaches the results by itself. */
public class DiskWatcherTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final AtomicReference<CountDownLatch> changed = new AtomicReference<CountDownLatch>(new CountDownLatch(1));

	private boolean waitForChange() throws Exception {
		boolean arrived = changed.get().await(20, TimeUnit.SECONDS);
		changed.set(new CountDownLatch(1));
		return arrived;
	}

	@Test(timeout = 90000)
	public void aFileCreatedOrDeletedIsDetectedByItself() throws Exception {
		File root = tmp.newFolder("watched");
		Files.write(new File(root, "a.zip").toPath(), new byte[100]);
		DiskScan scan = new DiskScan(1000);
		scan.addRoot(root.toPath());
		while (scan.isRunning()) {
			Thread.sleep(10);
		}
		scan.startWatching(rootsReplaced -> changed.get().countDown());
		try {
			Thread.sleep(500); // the registration is made by the watcher thread
			File created = new File(root, "new.mp4");
			Files.write(created.toPath(), new byte[500]);
			assertTrue("creation not detected", waitForChange());
			assertEquals(2, scan.fileCount());
			assertEquals(600, scan.totalBytes());

			assertTrue(created.delete());
			assertTrue("deletion not detected", waitForChange());
			assertEquals(1, scan.fileCount());
			assertEquals(100, scan.totalBytes());

			File sub = new File(root, "sub");
			sub.mkdir();
			Files.write(new File(sub, "x.jpg").toPath(), new byte[40]);
			assertTrue("new folder not detected", waitForChange());
			while (scan.isRunning()) {
				Thread.sleep(10);
			}
			assertEquals(2, scan.fileCount());
			assertEquals(140, scan.totalBytes());
		} finally {
			scan.stopWatching();
		}
	}

	@Test(timeout = 30000)
	public void theDiskBarShowsTheDisksWithoutTheScreenThread() throws Exception {
		DriveSpaceBar bar = new DriveSpaceBar();
		bar.start();
		try {
			for (int i = 0; i < 100 && bar.diskCount() == 0; i++) {
				Thread.sleep(100);
				SwingUtilities.invokeAndWait(() -> {
				});
			}
			assertTrue("no disk shown", bar.diskCount() > 0);
		} finally {
			bar.stop();
		}
	}
}
