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
package gui.texteditor.commons.logsearch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** An expression that would take years on a line can be stopped, and one that needs too much stack does not hide the other lines */
public class HeavyExpressionTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static String repeat(char c, int times) {
		char[] chars = new char[times];
		Arrays.fill(chars, c);
		return new String(chars);
	}

	private File write(String text) throws Exception {
		File file = tmp.newFile("heavy.log");
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private static void await(LogSearcher searcher, long millis) throws InterruptedException {
		long end = System.currentTimeMillis() + millis;
		while (!searcher.isFinished() && System.currentTimeMillis() < end) {
			Thread.sleep(5);
		}
	}

	private void stops(String line) throws Exception {
		LogSearcher searcher = new LogSearcher(write("first\n" + line + "\nlast\n"), new LogQuery("(a*)*b(?=x)", true, true, false));
		searcher.start();
		await(searcher, 400);
		assertTrue("the expression is heavy", !searcher.isFinished());
		searcher.cancel();
		await(searcher, 3000);
		assertTrue("still running after cancel", searcher.isFinished());
	}

	@Test
	public void aHeavyExpressionStopsOnAnAsciiLine() throws Exception {
		stops(repeat('a', 60));
	}

	@Test
	public void aHeavyExpressionStopsOnALineWithAccents() throws Exception {
		stops("\u00E0" + repeat('a', 60));
	}

	/** A value between quotes of a few tens of thousands of characters is common in a log of JSON */
	@Test
	public void aLongQuotedValueIsFound() throws Exception {
		LogSearcher searcher = new LogSearcher(write("x\n\"" + repeat('a', 30000) + "\"!\n"), new LogQuery("\"(\\\\.|[^\"])*\"(?=!)", true, true, false));
		searcher.start();
		await(searcher, 20000);
		assertEquals(1, searcher.results.size());
	}

	@Test
	public void aLineTooDeepForTheEngineDoesNotHideTheOthers() throws Exception {
		LogSearcher searcher = new LogSearcher(write("abx\n" + repeat('a', 1000000) + "\nabx\n"), new LogQuery("(a|c)*b(?=x)", true, true, false));
		searcher.start();
		await(searcher, 20000);
		assertTrue(searcher.isFinished());
		assertEquals(3, searcher.linesScanned());
		assertEquals(2, searcher.results.size());
	}
}
