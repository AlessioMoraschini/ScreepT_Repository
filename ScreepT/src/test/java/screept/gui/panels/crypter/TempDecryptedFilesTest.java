/**
 *  Copyright (C) 2019-2026 AM-Design-Development - (Alessio Moraschini)
 *  Licensed under the Apache License, Version 2.0
 */
package screept.gui.panels.crypter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.Collections;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class TempDecryptedFilesTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final TempDecryptedFiles files = new TempDecryptedFiles();

	private static File write(File folder, String name, String text) throws Exception {
		folder.mkdirs();
		File file = new File(folder, name);
		Files.write(file.toPath(), text.getBytes("UTF-8"));
		return file;
	}

	/** Another ScreepT with its own temporary files: run in a JVM of its own, the locks of one JVM do not count against itself */
	public static final class OtherScreepT {
		public static void main(String[] args) throws Exception {
			TempDecryptedFiles.hold(new File(args[0]));
			System.out.println("held");
			System.in.read();
			Runtime.getRuntime().halt(1); // a crash
		}
	}

	@Test
	public void theFilesOfAnotherScreepTThatIsOpenAreNotWiped() throws Exception {
		File root = tmp.newFolder("root"), mine = new File(root, "mine"), other = new File(root, "other"), old = new File(root, "old");
		for (File folder : new File[] { mine, other, old }) {
			write(folder, "a.txt", "secret");
		}
		TempDecryptedFiles.hold(mine);
		Process screept = new ProcessBuilder(System.getProperty("java.home") + "/bin/java", "-Djava.awt.headless=true", "-cp", System.getProperty("java.class.path"),
				OtherScreepT.class.getName(), other.getPath()).redirectError(tmp.newFile()).start();
		try {
			assertEquals('h', screept.getInputStream().read());
			java.util.List<File> free = TempDecryptedFiles.toWipe(root);
			assertTrue(free.contains(mine) && free.contains(new File(root, "mine.lock")) && free.contains(old));
			assertEquals("the folder of the other one and its lock stay", 3, free.size());
		} finally {
			screept.getOutputStream().close();
			screept.waitFor();
		}
		assertEquals("what a crash leaves is wiped by the next one", 5, TempDecryptedFiles.toWipe(root).size());
	}

	/** Two decryptions in the same second go in the same folder */
	@Test
	public void theSameFolderCanBeHeldTwice() throws Exception {
		File root = tmp.newFolder("root"), run = new File(root, "run");
		assertTrue(run.mkdir());
		TempDecryptedFiles.hold(run);
		TempDecryptedFiles.hold(run);
		assertTrue(TempDecryptedFiles.toWipe(root).contains(run));
	}

	/** A lock that cannot be opened (here a read only one) is not somebody using the files: they would never be wiped */
	@Test
	public void aLockThatCannotBeOpenedHoldsNothing() throws Exception {
		File root = tmp.newFolder("root"), run = new File(root, "run"), lock = new File(root, "run.lock");
		assertTrue(run.mkdir() && lock.createNewFile() && lock.setWritable(false));
		try {
			assertTrue(TempDecryptedFiles.toWipe(root).contains(run));
		} finally {
			lock.setWritable(true);
		}
	}

	@Test
	public void untouchedFilesAreNotChanged() throws Exception {
		write(tmp.getRoot(), "a.txt", "one");
		files.remember(tmp.getRoot());
		assertTrue(files.changed().isEmpty());
	}

	@Test
	public void aChangeIsSeenInEveryRunAndInSubFolders() throws Exception {
		File first = tmp.newFolder("run1");
		File second = tmp.newFolder("run2");
		write(first, "a.txt", "one");
		File deep = write(new File(second, "sub"), "b.txt", "two");
		files.remember(first);
		files.remember(second);
		write(new File(second, "sub"), "b.txt", "two and more");
		assertEquals(Collections.singletonList(deep), files.changed());
	}

	@Test
	public void anAddedFileCountsAndADeletedOneDoesNot() throws Exception {
		File gone = write(tmp.getRoot(), "a.txt", "one");
		files.remember(tmp.getRoot());
		assertTrue(gone.delete());
		File added = write(tmp.getRoot(), "new.txt", "x");
		assertEquals(Collections.singletonList(added), files.changed());
	}

	@Test
	public void aMissingFolderHasNoFiles() {
		assertTrue(TempDecryptedFiles.filesIn(new File(tmp.getRoot(), "missing")).isEmpty());
		assertTrue(TempDecryptedFiles.filesIn(null).isEmpty());
	}

	/** Only the lock of another ScreepT, taken without the code under test */
	public static final class LockOnly {
		public static void main(String[] args) throws Exception {
			try (java.io.RandomAccessFile file = new java.io.RandomAccessFile(args[0], "rw"); java.nio.channels.FileLock lock = file.getChannel().lock()) {
				System.out.println("held");
				System.in.read();
			}
		}
	}

	/** The whole cleaning of the exit, on folders of this test */
	@Test
	public void theCleaningOfTheExitLeavesTheFilesOfAnotherScreepT() throws Exception {
		File root = tmp.newFolder("decrypted"), other = new File(root, "other"), old = new File(root, "old");
		File open = write(other, "a.txt", "being edited there"), left = write(old, "a.txt", "secret");
		File before = resources.GeneralConfig.TEMP_DECRIPTED_ROOT, legacyBefore = resources.GeneralConfig.LEGACY_TEMP_DECRIPTED_ROOT;
		Process screept = new ProcessBuilder(System.getProperty("java.home") + "/bin/java", "-Djava.awt.headless=true", "-cp", System.getProperty("java.class.path"),
				LockOnly.class.getName(), other.getPath() + ".lock").redirectError(tmp.newFile()).start();
		try {
			assertEquals('h', screept.getInputStream().read());
			resources.GeneralConfig.TEMP_DECRIPTED_ROOT = root;
			resources.GeneralConfig.LEGACY_TEMP_DECRIPTED_ROOT = tmp.newFolder("legacy");
			maingUI.TempFilesCleanup.tempDecryptedEraser().run();
			assertTrue("the other ScreepT is using it", open.isFile());
			assertTrue("nobody uses it", !left.exists());
		} finally {
			resources.GeneralConfig.TEMP_DECRIPTED_ROOT = before;
			resources.GeneralConfig.LEGACY_TEMP_DECRIPTED_ROOT = legacyBefore;
			screept.getOutputStream().close();
			screept.waitFor();
		}
	}
}
