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
package screept.gui.frames;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.io.File;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** After the decryption the workspace has to be found, whatever was selected to import */
public class ImportedWorkspaceTest {

	@Rule public TemporaryFolder tmp = new TemporaryFolder();

	private File dir(String path) {
		File f = new File(tmp.getRoot(), path);
		f.mkdirs();
		return f;
	}

	private File file(String path) throws Exception {
		File f = new File(tmp.getRoot(), path);
		f.getParentFile().mkdirs();
		f.createNewFile();
		return f;
	}

	@Test
	public void theArchive() throws Exception {
		File archive = file("in/notes.dir.scpt"), expected = dir("out/notes");
		assertEquals(expected, ImportExportWorkspcCryptFrame.importedWorkspace(archive, dir("out")));
		assertNull(ImportExportWorkspcCryptFrame.importedWorkspace(archive, dir("empty")));
	}

	@Test
	public void theFolderThatHoldsTheArchive() throws Exception {
		file("2026/notes.dir.scpt");
		File expected = dir("out/2026/notes");
		assertEquals(expected, ImportExportWorkspcCryptFrame.importedWorkspace(dir("2026"), dir("out")));
	}

	@Test
	public void aWorkspaceEncryptedFileByFile() throws Exception {
		file("in/notes/sub/a.txt.scpt");
		File expected = dir("out/notes");
		dir("out/notes/sub");
		assertEquals(expected, ImportExportWorkspcCryptFrame.importedWorkspace(dir("in/notes"), dir("out")));
	}

	@Test
	public void aZip() throws Exception {
		File expected = dir("out/notes");
		assertEquals(expected, ImportExportWorkspcCryptFrame.importedWorkspace(file("in/any.zip"), dir("out")));
		assertNull(ImportExportWorkspcCryptFrame.importedWorkspace(file("in/a.txt.scpt"), dir("none")));
	}
}
