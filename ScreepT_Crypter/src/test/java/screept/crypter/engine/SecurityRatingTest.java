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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The scale shown to the user: the order of the modes and what the extras add. */
public class SecurityRatingTest {

	private static int score(CryptoProfile p) {
		return SecurityRating.of(p, false).score;
	}

	@Test
	public void modesAreOrderedFromWeakToStrong() {
		assertEquals(5, score(CryptoProfile.aes128()));
		assertEquals(6, score(CryptoProfile.standard()));
		assertEquals(7, score(CryptoProfile.maximum()));
		assertEquals(8, score(CryptoProfile.withKeyImage()));
		assertEquals(8, score(CryptoProfile.forRecipients()));
		assertEquals(9, score(CryptoProfile.ultra()));
		assertTrue(score(CryptoProfile.aes128()) < score(CryptoProfile.standard()));
		assertTrue(score(CryptoProfile.standard()) < score(CryptoProfile.maximum()));
		assertTrue(score(CryptoProfile.maximum()) < score(CryptoProfile.ultra()));
	}

	@Test
	public void hidingInAPictureAddsOneButNeverPastTen() {
		assertEquals(7, SecurityRating.of(CryptoProfile.standard(), true).score);
		assertEquals(10, SecurityRating.of(CryptoProfile.ultra(), true).score);
		CryptoProfile all = CryptoProfile.of(KdfAlgorithm.ARGON2ID, CryptoProfile.ultra().kdfCost, CipherAlgorithm.AES_256_GCM,
				CipherAlgorithm.STEGA_CREEPT, CipherAlgorithm.CHACHA20_POLY1305);
		SecurityRating r = SecurityRating.of(all, true);
		assertEquals(10, r.score);
		assertTrue("the sum goes past 10 and is cut", r.raw > 10);
	}

	@Test
	public void legacyModesAreAtTheBottom() {
		assertEquals(1, SecurityRating.legacy(false, true).score);
		assertEquals(2, SecurityRating.legacy(true, false).score);
		assertEquals(3, SecurityRating.legacy(true, true).score);
		assertTrue(SecurityRating.legacy(true, true).score < score(CryptoProfile.aes128()));
	}

	@Test
	public void aWeakPasswordLimitsTheRating() {
		SecurityRating ultra = SecurityRating.of(CryptoProfile.ultra(), false);
		assertEquals(3, ultra.limitedBy(20));
		assertEquals(5, ultra.limitedBy(50));
		assertEquals(7, ultra.limitedBy(70));
		assertEquals(9, ultra.limitedBy(100));
		assertEquals("no password involved", 9, ultra.limitedBy(-1));
		assertEquals(2, SecurityRating.legacy(true, false).limitedBy(100));
	}
}
