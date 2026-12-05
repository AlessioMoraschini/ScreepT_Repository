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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Random;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import org.junit.Test;

/** The automaton must give the verdict of java.util.regex on every line it decides */
public class LineDfaTest {

	private static final String[] ATOMS = { "a", "b", "c", "A", "B", "1", "2", "-", ".", " ", "\\.", "\\-", "\\d", "\\w", "\\s", "\\D", "\\W", "\\S", "[ab]", "[^a]", "[a-c]",
			"[\\d]", "[^\\w-]", "[A-Z]", "[^b-c1]", "\\t", "\\x41", "[-a]", "[a-]", "_", "\\r", "[^\\s]", "[\\x41-C]" };
	private static final String[] QUANTIFIERS = { "", "", "", "*", "+", "?", "{2}", "{1,3}", "{0,2}", "{2,}", "*?", "+?", "??" };

	private static String randomRegex(Random r, int depth) {
		StringBuilder sb = new StringBuilder();
		int n = 1 + r.nextInt(4);
		for (int i = 0; i < n; i++) {
			if (r.nextInt(10) == 0 && depth < 3) {
				sb.append(r.nextBoolean() ? "(" : "(?:").append(randomRegex(r, depth + 1)).append(r.nextBoolean() ? "" : "|" + randomRegex(r, depth + 1)).append(')');
			} else {
				sb.append(ATOMS[r.nextInt(ATOMS.length)]);
			}
			sb.append(QUANTIFIERS[r.nextInt(QUANTIFIERS.length)]);
		}
		if (depth == 0 && r.nextInt(5) == 0) {
			sb.append('|').append(randomRegex(r, 1));
		}
		return sb.toString();
	}

	@Test
	public void randomExpressionsGiveTheVerdictOfJavaRegex() {
		Random r = new Random(20261205L);
		String alphabet = "abcABC12 -._\t\r";
		int checked = 0;
		for (int t = 0; t < 3000; t++) {
			String re = randomRegex(r, 0);
			boolean matchCase = r.nextBoolean();
			Pattern pattern;
			try {
				pattern = Pattern.compile(re, matchCase ? 0 : Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
			} catch (PatternSyntaxException e) {
				continue;
			}
			LineDfa.Program program = LineDfa.compile(re, matchCase);
			assertNotNull(re, program);
			if (program.matchesEmpty()) {
				continue;
			}
			LineDfa.Dfa dfa = new LineDfa.Dfa(program);
			for (int k = 0; k < 40; k++) {
				StringBuilder line = new StringBuilder();
				int len = r.nextInt(14);
				for (int i = 0; i < len; i++) {
					line.append(alphabet.charAt(r.nextInt(alphabet.length())));
				}
				byte[] bytes = line.toString().getBytes(StandardCharsets.ISO_8859_1);
				int verdict = dfa.matchLine(bytes, 0, bytes.length);
				assertEquals("[" + re + "] case=" + matchCase + " line=[" + line + "]", pattern.matcher(line).find() ? 1 : 0, verdict);
				checked++;
			}
		}
		assertTrue(checked > 50000);
	}

	@Test
	public void constructsOutsideTheRegularSubsetAreLeftToJavaRegex() {
		for (String re : new String[] { "^ERROR", "timeout$", "\\bfoo\\b", "(?<!\\w)foo", "foo(?=bar)", "(a)\\1", "a++b", "(?i)error", "\\p{L}+", "[a[b]]", "[a-z&&[^e]]",
				"\\Qa.b\\E", "café", "(?<name>x)", "\\u0041", "x{2000}" }) {
			assertNull(re, LineDfa.compile(re, false));
		}
	}

	@Test
	public void nonAsciiLinesAreLeftToJavaRegexAndAsciiPartsBeforeThemStillMatch() {
		LineDfa.Dfa dfa = new LineDfa.Dfa(LineDfa.compile("k.t", false));
		byte[] kelvin = "Kat".getBytes(StandardCharsets.UTF_8); // Kelvin sign: java.util.regex folds it to k
		assertEquals(-1, dfa.matchLine(kelvin, 0, kelvin.length));
		byte[] before = "kat é".getBytes(StandardCharsets.UTF_8);
		assertEquals(1, dfa.matchLine(before, 0, before.length));
	}

	@Test
	public void lineFeedNeverMatchesInsideALine() {
		LineDfa.Program program = LineDfa.compile("a\\sb", true);
		LineDfa.Dfa dfa = new LineDfa.Dfa(program);
		byte[] text = "a\tb".getBytes(StandardCharsets.US_ASCII);
		assertEquals(1, dfa.matchLine(text, 0, text.length));
		assertTrue(LineDfa.compile("x*", true).matchesEmpty());
	}
}
