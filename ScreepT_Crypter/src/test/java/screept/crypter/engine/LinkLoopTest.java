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
package screept.crypter.engine;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.file.Files;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Real Windows junctions (they need no administrator rights). */
public class LinkLoopTest {

	@Rule
	public final TemporaryFolder tmp = new TemporaryFolder();

	private final java.util.List<File> junctions = new java.util.ArrayList<File>();
	private File src;

	private static CryptoProfile fast() {
		return CryptoProfile.of(KdfAlgorithm.PBKDF2_SHA256, 1000, CipherAlgorithm.AES_256_GCM);
	}

	@Before
	public void folder() throws Exception {
		Assume.assumeTrue(File.separatorChar == '\\');
		src = tmp.newFolder("src");
		Files.write(new File(src, "a.txt").toPath(), "a".getBytes());
	}

	/** Before the rule deletes the folder: a cleanup must never walk through a junction. */
	@After
	public void unlink() {
		for (File j : junctions) {
			j.delete();
		}
	}

	private void junction(File link, File target) throws Exception {
		link.getParentFile().mkdirs();
		Process p = new ProcessBuilder("cmd", "/c", "mklink", "/J", link.getPath(), target.getPath())
				.redirectErrorStream(true).redirectOutput(tmp.newFile()).start();
		assertEquals(0, p.waitFor());
		junctions.add(link);
	}

	@Test
	public void aLoopIsRefusedInEveryModeAndLeavesNothing() throws Exception {
		junction(new File(src, "sub/back"), src);
		for (FileCrypter.OutputMode mode : FileCrypter.OutputMode.values()) {
			File out = tmp.newFolder();
			try {
				FileCrypter.encrypt(src, out, "pw".toCharArray(), fast(), mode);
				fail(mode.name());
			} catch (FolderBranch.LinkLoopException expected) {
				assertTrue(expected.getMessage(), expected.getMessage().startsWith("Recursive links"));
			}
			assertEquals(mode.name(), 0, out.list().length);
		}
	}

	@Test
	public void twoLinksToTheSameFolderAreNotALoop() throws Exception {
		File shared = tmp.newFolder("shared");
		Files.write(new File(shared, "s.txt").toPath(), "s".getBytes());
		junction(new File(src, "one"), shared);
		junction(new File(src, "two"), shared);
		File enc = FileCrypter.encrypt(src, tmp.newFolder(), "pw".toCharArray(), fast(), FileCrypter.OutputMode.PER_FILE_TREE);
		assertTrue(new File(enc, "one/s.txt.scpt").isFile());
		assertTrue(new File(enc, "two/s.txt.scpt").isFile());
	}
}
