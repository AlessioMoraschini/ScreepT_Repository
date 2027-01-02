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
package gui.texteditor.commons.tabbededitor;

import static org.junit.Assert.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class FileLookTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private void check(boolean mixed, String text) throws Exception {
		for (String encoding : new String[] { "UTF-8", "UTF-16LE", "UTF-16BE" }) {
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			bytes.write(("\uFEFF" + text).getBytes(encoding));
			File file = folder.newFile();
			Files.write(file.toPath(), bytes.toByteArray());
			assertEquals(encoding, mixed, FileLook.hasMixedLineEnds(file));
		}
	}

	@Test
	public void lineEndsOfOneKind() throws Exception {
		check(false, "a\r\nb\r\n");
		check(false, "a\nb\n");
		check(false, "no line end");
		check(false, "\u4e0a\r\n\u0d0a\u0a0d\r\n"); // their halves look like line ends in UTF-16
	}

	@Test
	public void lineEndsOfMoreKinds() throws Exception {
		check(true, "a\r\nb\nc");
		check(true, "a\r\nb\r");
		check(true, "a\rb\n");
	}
}
