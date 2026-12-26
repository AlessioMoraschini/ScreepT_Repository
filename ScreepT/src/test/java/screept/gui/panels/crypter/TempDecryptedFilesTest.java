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
}
