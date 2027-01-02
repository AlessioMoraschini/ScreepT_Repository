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
package gui.texteditor.commons.udl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.texteditor.commons.om.SupportedFileTextEditor;

public class UserLanguagesFilesTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@After
	public void restore() {
		UserLanguages.setFolder(null);
	}

	private static UserLanguage language(String name, String word) {
		return new UserLanguage(name, Collections.singletonList("x"), true, "", "", "", "", Arrays.asList(word), Collections.<String>emptyList());
	}

	@Test
	public void languagesWithSimilarNamesDoNotReplaceEachOther() throws Exception {
		UserLanguages.setFolder(tmp.getRoot());
		UserLanguages.save(language("C++", "one"));
		UserLanguages.save(language("C#", "two"));
		UserLanguages.save(language("c++", "three")); // the same language, changed
		assertEquals(2, UserLanguages.all().size());
		assertEquals("three", UserLanguages.byName("C++").keywords.get(0));
		UserLanguages.delete(UserLanguages.byName("C#"));
		assertNull(UserLanguages.byName("C#"));
		assertNotNull(UserLanguages.byName("C++"));
	}

	@Test
	public void theFileIsReplacedNotWrittenInPlace() throws Exception {
		java.io.File folder = tmp.newFolder();
		UserLanguages.setFolder(folder);
		UserLanguages.save(language("Mine", "perch\u00e9"));
		java.io.File link = new java.io.File(tmp.getRoot(), "link"); // changes too when the file is written in place
		java.nio.file.Files.createLink(link.toPath(), folder.listFiles()[0].toPath());
		byte[] before = java.nio.file.Files.readAllBytes(link.toPath());
		UserLanguages.save(language("Mine", "citt\u00e0"));
		org.junit.Assert.assertArrayEquals(before, java.nio.file.Files.readAllBytes(link.toPath()));
		assertEquals("citt\u00e0", UserLanguages.byName("Mine").keywords.get(0));
		assertEquals(1, folder.list().length);
	}

	@Test
	public void aFileOfALanguageOfTheUserOpensWithoutAQuestion() throws Exception {
		java.io.File file = tmp.newFile("program.x");
		UserLanguages.setFolder(tmp.newFolder());
		assertFalse(SupportedFileTextEditor.isSupported(file));
		UserLanguages.save(language("Mine", "one"));
		assertTrue(SupportedFileTextEditor.isSupported(file));
	}
}
