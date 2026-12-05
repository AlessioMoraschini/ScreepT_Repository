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

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Random;

import org.junit.Test;

/** The 8 bytes at a time scans against plain loops on random data, at every offset and length */
public class SwarBytesTest {

	private static byte[] randomText(Random r, int size, String alphabet) {
		byte[] data = new byte[size];
		for (int i = 0; i < size; i++) {
			data[i] = (byte) alphabet.charAt(r.nextInt(alphabet.length()));
		}
		return data;
	}

	@Test
	public void newlinesAreFoundAndCountedExactly() {
		Random r = new Random(1);
		for (int round = 0; round < 300; round++) {
			byte[] data = randomText(r, 1 + r.nextInt(3000), round % 3 == 0 ? "ab\n" : "abcdefgh\r\né");
			int from = r.nextInt(data.length);
			int to = from + r.nextInt(data.length - from + 1);
			int count = 0;
			int first = -1;
			for (int i = from; i < to; i++) {
				if (data[i] == '\n') {
					count++;
					first = first < 0 ? i : first;
				}
			}
			assertEquals(count, SwarBytes.countNewlines(data, from, to));
			assertEquals(first, SwarBytes.indexOfNewline(data, from, to));
		}
	}

	@Test
	public void asciiCheckSeesEveryHighByte() {
		byte[] data = "plain ascii text, long enough for a few words".getBytes(StandardCharsets.US_ASCII);
		assertEquals(true, SwarBytes.isAscii(data, 0, data.length));
		for (int i = 0; i < data.length; i++) {
			byte[] copy = data.clone();
			copy[i] = (byte) 0xC3;
			assertEquals(false, SwarBytes.isAscii(copy, 0, copy.length));
			assertEquals(true, SwarBytes.isAscii(copy, 0, i));
			assertEquals(false, SwarBytes.isAscii(copy, i, i + 1));
		}
	}

	@Test
	public void finderAgreesWithIndexOfInBothCaseModes() {
		Random r = new Random(2);
		String alphabet = "abcdeABCDE01 -_[]@`{";
		for (int round = 0; round < 2000; round++) {
			byte[] data = randomText(r, 1 + r.nextInt(400), alphabet);
			boolean matchCase = r.nextBoolean();
			int n = 1 + r.nextInt(round % 5 == 0 ? 12 : 4);
			int at = r.nextInt(data.length);
			String needle = new String(data, at, Math.min(n, data.length - at), StandardCharsets.US_ASCII);
			if (r.nextBoolean()) {
				needle = new String(randomText(r, n, alphabet), StandardCharsets.US_ASCII); // often absent
			}
			String folded = matchCase ? needle : needle.toLowerCase(Locale.ROOT);
			SwarBytes.Finder finder = new SwarBytes.Finder(folded.getBytes(StandardCharsets.US_ASCII), matchCase);
			if (round % 2 == 0) {
				finder.sample(randomText(r, 5000, alphabet), 5000);
			}
			String text = new String(data, StandardCharsets.US_ASCII);
			String haystack = matchCase ? text : text.toLowerCase(Locale.ROOT);
			int from = r.nextInt(data.length);
			assertEquals("[" + needle + "] in [" + text + "] from " + from, haystack.indexOf(folded, from), finder.indexOf(data, from, data.length));
		}
	}
}
