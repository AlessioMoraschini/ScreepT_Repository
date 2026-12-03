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
package gui.texteditor.commons.filesearch.content;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import various.common.light.files.om.FileContentSearchDTO;
import various.common.light.files.om.SearchResult;

/**
 * Big files split in parts searched by several threads: same matches, same line numbers and same columns as one thread
 * reading the whole file and as a plain reference, also with lines across the cuts, CRLF, a line longer than a part and UTF-8.
 */
public class FileContentSearchSplitTest {

	@ClassRule
	public static TemporaryFolder tmp = new TemporaryFolder();

	private static File dir;
	private static List<String> lines;
	private static String encoding;

	@org.junit.AfterClass
	public static void restoreEncoding() {
		System.setProperty("file.encoding", encoding);
	}

	@BeforeClass
	public static void createFile() throws Exception {
		// the engine decodes with the encoding of the application (UTF-8 for ScreepT and screept-search)
		encoding = System.getProperty("file.encoding");
		System.setProperty("file.encoding", "UTF-8");
		dir = tmp.newFolder("split");
		Random random = new Random(42);
		String[] words = { "order", "Order", "reorder", "ORDER", "gateway timeout", "Gateway Timeout", "payment 42 failed", "città", "naïve", "log",
				"x", "the", "orders", "order_id", "gateway" };
		StringBuilder sb = new StringBuilder();
		lines = new ArrayList<>();
		int n = 0;
		while(sb.length() < 3_000_000) {
			StringBuilder line = new StringBuilder();
			if(n == 5000) {
				// one line longer than a part: its matches belong to the part where it starts
				for(int i = 0; i < 30_000; i++)
					line.append(i % 97 == 0 ? "order " : "abcdefghi ");
			} else {
				int w = random.nextInt(12);
				for(int i = 0; i < w; i++)
					line.append(words[random.nextInt(words.length)]).append(random.nextInt(5) == 0 ? "." : " ");
			}
			lines.add(line.toString());
			sb.append(line).append(n % 7 == 0 ? "\r\n" : "\n");
			n++;
		}
		Files.write(new File(dir, "big.log").toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
	}

	@Test
	public void plainCaseSensitive() throws Exception {
		check("order", true, false, false);
		check("gateway timeout", true, false, false);
	}

	@Test
	public void ignoreCase() throws Exception {
		check("order", false, false, false);
		check("GATEWAY TIMEOUT", false, false, false);
		check("città", false, false, false);
	}

	@Test
	public void wholeWordAndRegex() throws Exception {
		check("order", false, true, false);
		check("payment \\d+ failed", true, false, true);
		check("ord[a-z]r", false, false, true);
	}

	private void check(String text, boolean matchCase, boolean word, boolean regex) throws Exception {
		Set<String> expected = reference(text, matchCase, word, regex);
		assertTrue("the data must have matches for " + text, !expected.isEmpty());
		Set<String> whole = run(text, matchCase, word, regex, false);
		Set<String> split = run(text, matchCase, word, regex, true);
		assertSame("one thread, whole file: " + text, expected, whole);
		assertSame("parts: " + text, expected, split);
	}

	/** Equal sets; on failure only the first differences are shown (the sets have thousands of entries) */
	private static void assertSame(String what, Set<String> expected, Set<String> actual) {
		Set<String> missing = new TreeSet<>(expected), extra = new TreeSet<>(actual);
		missing.removeAll(actual);
		extra.removeAll(expected);
		if(!missing.isEmpty() || !extra.isEmpty())
			throw new AssertionError(what + ": " + expected.size() + " expected, " + actual.size() + " found; missing "
					+ new ArrayList<>(missing).subList(0, Math.min(8, missing.size())) + ", extra " + new ArrayList<>(extra).subList(0, Math.min(8, extra.size())));
	}

	private Set<String> run(String text, boolean matchCase, boolean word, boolean regex, boolean split) throws Exception {
		FileContentSearchDTO dto = new FileContentSearchDTO(text, matchCase, word, regex, false, new String[0]);
		FileContentSearch engine = new FileContentSearch(dto, Collections.singletonList(dir), null);
		engine.setResultLimit(Long.MAX_VALUE);
		if(split)
			engine.forceSplit(1 << 20, 100_000);
		Set<String> found = new ConcurrentSkipListSet<>();
		List<Integer> order = Collections.synchronizedList(new ArrayList<>());
		FileContentSearch.StreamStats stats = engine.searchStreaming(r -> {
			int first = -1;
			for(java.util.Map.Entry<Integer, ArrayList<SearchResult.Match>> e : r.resultLines.entrySet()) {
				if(first < 0)
					first = e.getKey();
				for(SearchResult.Match m : e.getValue())
					found.add(key(e.getKey(), m.start, m.end));
			}
			order.add(first);
		}, split ? 4 : 1);
		assertTrue(stats.failures.toString(), stats.failures.isEmpty());
		// the pieces of a file arrive in line order
		List<Integer> sorted = new ArrayList<>(order);
		Collections.sort(sorted);
		assertEquals(sorted, order);
		return found;
	}

	private static Set<String> reference(String text, boolean matchCase, boolean word, boolean regex) {
		Set<String> out = new TreeSet<>();
		Pattern p = null;
		if(regex || word) {
			String body = word ? "\\b" + Pattern.quote(text) + "\\b" : text;
			p = matchCase ? Pattern.compile(body) : Pattern.compile(body, Pattern.CASE_INSENSITIVE);
		}
		for(int i = 0; i < lines.size(); i++) {
			String line = lines.get(i);
			if(p != null) {
				Matcher m = p.matcher(line);
				while(m.find())
					out.add(key(i + 1, m.start(), m.end()));
			} else {
				String hay = matchCase ? line : line.toLowerCase();
				String needle = matchCase ? text : text.toLowerCase();
				for(int at = hay.indexOf(needle); at >= 0; at = hay.indexOf(needle, at + 1))
					out.add(key(i + 1, at, at + needle.length()));
			}
		}
		return out;
	}

	private static String key(int line, int start, int end) {
		return line + ":" + start + ":" + end;
	}
}
