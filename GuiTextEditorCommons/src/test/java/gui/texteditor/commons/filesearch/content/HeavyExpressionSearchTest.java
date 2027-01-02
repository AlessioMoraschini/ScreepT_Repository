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
package gui.texteditor.commons.filesearch.content;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import various.common.light.files.om.FileContentSearchDTO;
import various.common.light.files.om.SearchResult;

/** Find in files with expressions that are too heavy for a line of a file */
public class HeavyExpressionSearchTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final List<SearchResult> found = new CopyOnWriteArrayList<>();

	private static String repeat(char c, int times) {
		char[] chars = new char[times];
		Arrays.fill(chars, c);
		return new String(chars);
	}

	private FileContentSearch search(String regex, String text) throws Exception {
		File file = tmp.newFile();
		Files.write(file.toPath(), text.getBytes(StandardCharsets.US_ASCII));
		return new FileContentSearch(new FileContentSearchDTO(regex, true, false, true, false, null), Collections.singletonList(file), null);
	}

	private void stops(String regex, String text) throws Exception {
		FileContentSearch search = search(regex, text);
		Thread run = new Thread(() -> {
			try {
				search.searchStreaming(found::add, 2);
			} catch (InterruptedException e) {
				// the test ends
			}
		});
		run.setDaemon(true);
		run.start();
		run.join(500);
		assertTrue("the expression is heavy", run.isAlive());
		search.stopSearch.set(true);
		run.join(3000);
		assertFalse("still running after stop: " + regex, run.isAlive());
	}

	@Test
	public void anEndlessExpressionCanBeStopped() throws Exception {
		stops("(a*)*b", "first\n" + repeat('a', 60) + "\n"); // whole block
		stops("hello (a*)*b", "first\nhello " + repeat('a', 60) + "\n"); // only the lines with the word
		stops("h|(a*)*b", "first h\n" + repeat('a', 60) + "\n"); // line by line
	}

	@Test
	public void aLineTooLongForTheExpressionDoesNotHideTheOthers() throws Exception {
		search("(a|c)*b", "ab\n" + repeat('a', 3000000) + "\ncab\n").searchStreaming(found::add, 2);
		assertEquals(1, found.size());
		assertEquals("[1, 3]", found.get(0).resultLines.keySet().toString());
		found.clear();
		search("hey(a|c)*b", "heyab\nhey" + repeat('a', 3000000) + "\nheycab\n").searchStreaming(found::add, 2);
		assertEquals("[1, 3]", found.get(0).resultLines.keySet().toString());
	}
}
