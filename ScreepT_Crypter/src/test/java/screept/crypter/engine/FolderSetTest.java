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

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Folders encrypted file by file: names, places and the number of files are part of what is authenticated. */
public class FolderSetTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final CryptoProfile profile = new CryptoProfile(KdfAlgorithm.PBKDF2_SHA256, 1000, 10,
			Arrays.<CipherLayer>asList(CipherAlgorithm.AES_256_GCM));
	private final CryptoKey key = CryptoKey.of("set-password".toCharArray());
	private File encrypted;

	@Before
	public void encryptAFolder() throws Exception {
		File src = tmp.newFolder("docs");
		write(new File(src, "contract.txt"), "contract");
		write(new File(src, "invoice.txt"), "invoice");
		new File(src, "sub").mkdir();
		write(new File(src, "sub/notes.txt"), "notes");
		new File(src, "empty").mkdir();
		encrypted = FileCrypter.encrypt(src, tmp.newFolder("enc"), key, profile, FileCrypter.OutputMode.PER_FILE_TREE);
	}

	private File open(File what, FolderReport report) throws Exception {
		return FileCrypter.decrypt(what, tmp.newFolder(), key, report);
	}

	@Test
	public void anUntouchedFolderComesBackWithNothingToReport() throws Exception {
		FolderReport report = new FolderReport();
		File out = open(encrypted, report);
		assertTrue(report.clean());
		assertEquals("contract", read(new File(out, "contract.txt")));
		assertEquals("notes", read(new File(out, "sub/notes.txt")));
		assertTrue(new File(out, "empty").isDirectory());
		assertEquals(4, out.list().length);
	}

	@Test
	public void filesLeftOutAreTold() throws Exception {
		write(new File(encrypted, "sub/plain.txt"), "never encrypted");
		write(new File(encrypted, "desktop.ini"), "written by Windows");
		FolderReport report = new FolderReport();
		open(encrypted, report);
		assertTrue(report.clean());
		assertEquals(java.util.Collections.singletonList("sub/plain.txt"), report.skipped);
	}

	@Test
	public void swappedFilesGoBackToTheirOwnNames() throws Exception {
		File a = new File(encrypted, "contract.txt.scpt"), b = new File(encrypted, "invoice.txt.scpt"), t = new File(encrypted, "t");
		assertTrue(a.renameTo(t));
		assertTrue(b.renameTo(a));
		assertTrue(t.renameTo(b));
		FolderReport report = new FolderReport();
		File out = open(encrypted, report);
		assertEquals("contract", read(new File(out, "contract.txt")));
		assertEquals("invoice", read(new File(out, "invoice.txt")));
		assertEquals(2, report.renamed);
		assertEquals(0, report.missing);
	}

	@Test
	public void aFileMovedToAnotherFolderGoesBack() throws Exception {
		assertTrue(new File(encrypted, "sub/notes.txt.scpt").renameTo(new File(encrypted, "other.scpt")));
		FolderReport report = new FolderReport();
		File out = open(encrypted, report);
		assertEquals("notes", read(new File(out, "sub/notes.txt")));
		assertFalse(new File(out, "other").exists());
		assertEquals(1, report.renamed);
	}

	@Test
	public void aDeletedFileIsReported() throws Exception {
		assertTrue(new File(encrypted, "invoice.txt.scpt").delete());
		FolderReport report = new FolderReport();
		open(encrypted, report);
		assertEquals(1, report.missing);
	}

	@Test
	public void aFileFromAnotherFolderIsReported() throws Exception {
		File other = tmp.newFolder("other-src");
		write(new File(other, "planted.txt"), "planted");
		File otherEnc = FileCrypter.encrypt(other, tmp.newFolder(), key, profile, FileCrypter.OutputMode.PER_FILE_TREE);
		Files.copy(new File(otherEnc, "planted.txt.scpt").toPath(), new File(encrypted, "planted.txt.scpt").toPath());
		FolderReport report = new FolderReport();
		open(encrypted, report);
		assertEquals(1, report.foreign);
		assertEquals(0, report.missing);
	}

	@Test
	public void twoEncryptedFoldersInsideOneAreBothFine() throws Exception {
		File other = tmp.newFolder("photos");
		write(new File(other, "cat.txt"), "cat");
		File parent = tmp.newFolder("parent");
		File otherEnc = FileCrypter.encrypt(other, parent, key, profile, FileCrypter.OutputMode.PER_FILE_TREE);
		Files.move(encrypted.toPath(), new File(parent, "docs").toPath());
		FolderReport report = new FolderReport();
		File out = open(parent, report);
		assertTrue(report.clean());
		assertEquals("cat", read(new File(out, otherEnc.getName() + "/cat.txt")));
		assertEquals("notes", read(new File(out, "docs/sub/notes.txt")));
	}

	@Test
	public void aSubfolderAloneKeepsItsShapeAndSaysTheRestIsMissing() throws Exception {
		FolderReport report = new FolderReport();
		File out = open(new File(encrypted, "sub"), report);
		assertEquals("notes", read(new File(out, "notes.txt")));
		assertEquals(0, report.renamed);
		assertEquals(2, report.missing);
	}

	@Test
	public void aSingleRenamedFileGetsItsNameBack() throws Exception {
		File renamed = new File(tmp.newFolder(), "salary.scpt");
		Files.copy(new File(encrypted, "contract.txt.scpt").toPath(), renamed.toPath());
		FolderReport report = new FolderReport();
		File out = open(renamed, report);
		assertEquals("contract.txt", out.getName());
		assertEquals("contract", read(out));
		assertEquals(1, report.renamed);
	}

	@Test
	public void aZipOfEncryptedFilesIsCheckedToo() throws Exception {
		File src = tmp.newFolder("zipped");
		write(new File(src, "a.txt"), "a");
		write(new File(src, "b.txt"), "b");
		File zip = FileCrypter.encrypt(src, tmp.newFolder(), key, profile, FileCrypter.OutputMode.ZIP_OF_ENCRYPTED_FILES);
		File cut = new File(tmp.newFolder(), "cut.zip");
		try (ZipFile in = new ZipFile(zip); OutputStream os = Files.newOutputStream(cut.toPath()); ZipOutputStream out = new ZipOutputStream(os)) {
			for (ZipEntry e : java.util.Collections.list(in.entries())) {
				if (e.getName().contains("b.txt")) {
					continue;
				}
				out.putNextEntry(new ZipEntry(e.getName()));
				if (!e.isDirectory()) {
					ByteArrayOutputStream b = new ByteArrayOutputStream();
					byte[] buf = new byte[4096];
					try (java.io.InputStream is = in.getInputStream(e)) {
						for (int n; (n = is.read(buf)) > 0;) {
							b.write(buf, 0, n);
						}
					}
					out.write(b.toByteArray());
				}
				out.closeEntry();
			}
		}
		FolderReport report = new FolderReport();
		File dest = tmp.newFolder();
		FileCrypter.decrypt(cut, dest, key, report);
		assertEquals("a", read(new File(dest, "zipped/a.txt")));
		assertEquals(1, report.missing);
	}

	@Test
	public void aRecordedPathCannotLeaveTheDestination() throws Exception {
		File evil = tmp.newFolder("evil");
		try (OutputStream os = Files.newOutputStream(new File(evil, "innocent.scpt").toPath())) {
			CryptoEngine.encrypt(new ByteArrayInputStream(new byte[] { 1 }), os, key, profile, null,
					new SetEntry(new byte[16], 1, "../../outside.txt"));
		}
		File dest = tmp.newFolder("safe");
		try {
			FileCrypter.decrypt(evil, dest, key, new FolderReport());
			fail("a path leading outside was accepted");
		} catch (IOException expected) {
			assertEquals(0, dest.list().length);
		}
		assertFalse(new File(tmp.getRoot(), "outside.txt").exists());
	}

	@Test
	public void nothingIsLeftBehindWhenOneFileIsDamaged() throws Exception {
		File f = new File(encrypted, "sub/notes.txt.scpt");
		byte[] b = Files.readAllBytes(f.toPath());
		b[b.length - 1] ^= 1;
		Files.write(f.toPath(), b);
		File dest = tmp.newFolder();
		try {
			FileCrypter.decrypt(encrypted, dest, key, new FolderReport());
			fail();
		} catch (CryptoException expected) {
			assertEquals(0, dest.list().length);
		}
	}

	@Test
	public void encryptionLeavesNoWorkFilesBehind() throws Exception {
		for (String name : encrypted.getParentFile().list()) {
			assertFalse(name, name.endsWith(".part"));
		}
	}

	@Test
	public void linksLeadingOutsideAreReportedAndInsideOnesAreNot() throws Exception {
		File src = tmp.newFolder("withLinks");
		File inside = new File(src, "inside");
		assertTrue(inside.mkdir());
		File outside = tmp.newFolder("elsewhere");
		write(new File(outside, "secret.txt"), "not part of the folder");
		try {
			Files.createSymbolicLink(new File(src, "toInside").toPath(), inside.toPath());
			Files.createSymbolicLink(new File(inside, "toOutside").toPath(), outside.toPath());
		} catch (IOException | UnsupportedOperationException | SecurityException e) {
			Assume.assumeNoException("symbolic links are not allowed here", e);
		}
		java.util.List<String> found = FileCrypter.linksOutside(src);
		assertEquals(found.toString(), 1, found.size());
		assertTrue(found.get(0), found.get(0).startsWith("withLinks/inside/toOutside -> "));
		assertTrue(FileCrypter.linksOutside(tmp.newFolder("plain")).isEmpty());
		assertTrue(FileCrypter.linksOutside((File[]) null).isEmpty());
	}

	private static void write(File f, String text) throws IOException {
		Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
	}

	private static String read(File f) throws IOException {
		return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
	}
}
