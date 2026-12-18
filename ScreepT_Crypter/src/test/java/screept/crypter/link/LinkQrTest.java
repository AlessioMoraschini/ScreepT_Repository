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
package screept.crypter.link;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.junit.Test;

/**
 * The QR encoder against matrices made by the independent Python library {@code qrcode} (test data only, the project does
 * not use it): every version 1..40, half and full capacity, byte mode, level M, the mask it chose. The file stores
 * the SHA-256 of the matrix (rows of 0/1, each followed by a line feed). The automatic mask choice is not compared:
 * implementations differ in the penalty details (15 of 80 cases) and every mask gives a valid code.
 */
public class LinkQrTest {

	private static byte[] data(int version, int length) {
		byte[] d = new byte[length];
		for (int i = 0; i < length; i++) {
			d[i] = (byte) (i * 37 + version);
		}
		return d;
	}

	private static String hash(boolean[][] m) throws Exception {
		StringBuilder sb = new StringBuilder();
		for (boolean[] row : m) {
			for (boolean c : row) {
				sb.append(c ? '1' : '0');
			}
			sb.append('\n');
		}
		StringBuilder hex = new StringBuilder();
		for (byte b : MessageDigest.getInstance("SHA-256").digest(sb.toString().getBytes(StandardCharsets.US_ASCII))) {
			hex.append(String.format("%02x", b & 0xff));
		}
		return hex.toString();
	}

	@Test
	public void matchesIndependentReferenceForAllVersions() throws Exception {
		int checked = 0;
		InputStream in = LinkQrTest.class.getResourceAsStream("/qr/qrcode-m.txt");
		try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.US_ASCII))) {
			String line;
			while ((line = r.readLine()) != null) {
				String[] p = line.trim().split(" ");
				int version = Integer.parseInt(p[0]);
				int length = Integer.parseInt(p[1]);
				int mask = Integer.parseInt(p[2]);
				byte[] d = data(version, length);
				assertEquals("v" + version + " n" + length, p[3], hash(LinkQr.encode(d, version, mask)));
				checked++;
			}
		}
		assertEquals(80, checked);
	}

	@Test
	public void capacityMatchesStandardTable() {
		int[] caps = { 14, 26, 42, 62, 84, 106, 122, 152, 180, 213, 251, 287, 331, 362, 412, 450, 504, 560, 624, 666, 711, 779, 857,
				911, 997, 1059, 1125, 1190, 1264, 1370, 1452, 1538, 1628, 1722, 1809, 1911, 1989, 2099, 2213, 2331 };
		for (int v = 1; v <= 40; v++) {
			assertEquals("v" + v, caps[v - 1], LinkQr.capacityBytes(v));
		}
	}

	@Test
	public void inviteFitsAndTooLongIsRefused() {
		StringBuilder big = new StringBuilder();
		for (int i = 0; i < 2400; i++) {
			big.append('a');
		}
		try {
			LinkQr.encode(big.toString());
			throw new AssertionError("expected refusal");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage().length() > 0);
		}
		StringBuilder invite = new StringBuilder("scpt-link:1:");
		for (int i = 0; i < 200; i++) {
			invite.append('A');
		}
		assertTrue(LinkQr.versionFor(invite.toString()) <= 12);
	}
}
