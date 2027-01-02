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
 *	 http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the
 * License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND,
 * either express or implied. See the License for the specific language governing permissions
 * and limitations under the License.
 */
package gui.texteditor.commons.logsearch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** {@code scpt log}: query, level, dates, output options and exit codes on a small dated log */
public class LogCliToolTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private File log;

	@Before
	public void corpus() throws Exception {
		LogFixtures.init();
		log = LogFixtures.write(tmp.getRoot(), "app.log", LogFixtures.utf8(
				"2026-11-01 10:00:00 INFO  start ok\r\n"
				+ "2026-11-01 10:00:05 WARN  slow response from gateway\r\n"
				+ "2026-11-02 08:00:00 ERROR Payment 42 failed: gateway timeout\r\n"
				+ "\tat com.acme.Pay.run(Pay.java:10)\r\n"
				+ "\tat com.acme.Main.main(Main.java:3)\r\n"
				+ "2026-11-02 08:00:09 INFO  healthcheck timeout ignored\r\n"
				+ "2026-11-03 09:30:00 ERROR Café closed: connection reset\r\n"));
	}

	private static final class Run {
		int code;
		String out;
		String err;
	}

	private Run run(String... args) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ByteArrayOutputStream err = new ByteArrayOutputStream();
		Run r = new Run();
		r.code = new LogCliTool().run(args, out, new PrintStream(err, true));
		r.out = new String(out.toByteArray(), StandardCharsets.UTF_8).replace("\r\n", "\n");
		r.err = new String(err.toByteArray(), StandardCharsets.UTF_8);
		return r;
	}

	@Test
	public void plainWordsAreAllRequiredAndAnyCase() {
		Run r = run(log.getPath(), "GATEWAY", "timeout");
		assertEquals(0, r.code);
		assertEquals("2026-11-02 08:00:00 ERROR Payment 42 failed: gateway timeout\n", r.out);
	}

	/** The same lines as the window: see LogQueryTest.whatIsInQuotesIsLiteral */
	@Test
	public void aMinusInQuotesIsLookedFor() throws Exception {
		File options = tmp.newFile("java.log");
		java.nio.file.Files.write(options.toPath(), "start -Xmx2g\nstart -jar\nstop\n".getBytes("UTF-8"));
		assertEquals("start -Xmx2g\n", run(options.getPath(), "\"-Xmx\"").out);
		assertEquals("1", run("-c", options.getPath(), "start", "\"-Xmx\"").out.trim());
		assertEquals("start -jar\n", run(options.getPath(), "start", "-Xmx").out);
		assertEquals("start -jar\nstop\n", run(options.getPath(), "-start -Xmx2g").out); // a minus and a phrase, as the shell gives it
	}

	@Test
	public void theAccentsOfAnAnsiLogAreReadAndFound() throws Exception {
		File ansi = tmp.newFile("ansi.log");
		java.nio.file.Files.write(ansi.toPath(), "start\r\nERROR Caf\u00E9 closed\r\n".getBytes("windows-1252"));
		for (String[] query : new String[][] { { "caf\u00E9" }, { "CAF\u00C9", "closed" }, { "closed" }, { "-s", "Caf\u00E9" }, { "-e", "f\u00E9 c.osed" }, { "-w", "caf\u00E9" } }) {
			String[] args = new String[query.length + 1];
			args[0] = ansi.getPath();
			System.arraycopy(query, 0, args, 1, query.length);
			assertEquals(java.util.Arrays.toString(query), "ERROR Caf\u00E9 closed\n", run(args).out);
		}
	}

	@Test
	public void aUtf16LogIsReadLikeTheOthers() throws Exception {
		File wide = tmp.newFile("wide.log");
		java.nio.file.Files.write(wide.toPath(), "\uFEFFINFO zero\r\nERROR perch\u00E9\r\n".getBytes("UTF-16LE"));
		Run r = run(wide.getPath(), "ERROR");
		assertEquals(r.err, 0, r.code);
		assertEquals("ERROR perch\u00E9\n", r.out);
	}

	@Test
	public void excludedWordAndPhraseAfterTheFile() {
		Run r = run(log.getPath(), "timeout", "-healthcheck");
		assertEquals("2026-11-02 08:00:00 ERROR Payment 42 failed: gateway timeout\n", r.out);
		r = run(log.getPath(), "connection reset");
		assertTrue(r.out.contains("Café closed"));
		r = run(log.getPath(), "-healthcheck", "gateway");
		assertEquals(2, r.out.split("\n").length);
	}

	@Test
	public void levelIncludesTheStackTraceOfTheEntry() {
		Run r = run("-l", "error", log.getPath());
		assertEquals(0, r.code);
		assertEquals(4, r.out.split("\n").length);
		assertTrue(r.out.contains("Pay.java:10"));
		r = run("-l", "warn", "-c", log.getPath());
		assertEquals("5\n", r.out);
	}

	@Test
	public void datesNarrowTheLines() {
		Run r = run("--from", "2026-11-02", "--to", "2026-11-02", "-c", log.getPath());
		assertEquals("4\n", r.out);
		r = run("--from", "2026-11-03", "-n", log.getPath());
		assertTrue(r.out.startsWith("7:2026-11-03"));
		r = run("--from", "2026-11-03", log.getPath(), "error");
		assertEquals(1, r.out.split("\n").length);
	}

	@Test
	public void countMaxAndLineNumbers() {
		assertEquals("2\n", run("-c", log.getPath(), "ERROR").out);
		Run r = run("-m", "1", "-n", log.getPath(), "info");
		assertEquals("1:2026-11-01 10:00:00 INFO  start ok\n", r.out);
	}

	@Test
	public void regexAndMatchCase() {
		assertEquals(0, run("-e", log.getPath(), "Payment \\d+ failed").code);
		assertEquals(1, run("-s", log.getPath(), "payment").code);
		assertEquals(0, run("-s", log.getPath(), "Payment").code);
		Run bad = run("-e", log.getPath(), "(");
		assertEquals(2, bad.code);
		assertTrue(bad.err.contains("invalid regular expression"));
	}

	@Test
	public void statsAndExitCodes() {
		Run r = run("--stats", log.getPath());
		assertEquals(0, r.code);
		assertTrue(r.err.contains("lines:  7"));
		assertTrue(r.err.contains("ERROR=2"));
		assertTrue(r.err.contains("2026-11-01 .. 2026-11-03"));
		assertEquals(1, run(log.getPath(), "nothingtofind").code);
		assertEquals(2, run(log.getPath() + ".missing", "x").code);
		assertEquals(2, run("--level", "loud", log.getPath()).code);
		assertEquals(2, run("--from", "yesterday", log.getPath()).code);
		assertEquals(2, run("-q").code);
		assertEquals(0, run("--help").code);
	}
}
