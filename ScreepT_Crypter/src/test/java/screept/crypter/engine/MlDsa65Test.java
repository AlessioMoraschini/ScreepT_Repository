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

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import org.junit.Test;

/** ML-DSA-65 against the official NIST ACVP vectors (FIPS 204 final), plus round trips and tampering */
public class MlDsa65Test {

	private static byte[] hex(String s) {
		if (s.equals("-")) {
			return new byte[0];
		}
		byte[] out = new byte[s.length() / 2];
		for (int i = 0; i < out.length; i++) {
			out[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
		}
		return out;
	}

	private interface Case {
		void run(String[] f) throws Exception;
	}

	private static int each(String kind, Case c) throws Exception {
		int n = 0;
		InputStream in = MlDsa65Test.class.getResourceAsStream("mldsa65-kat.txt");
		BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.US_ASCII));
		for (String line = r.readLine(); line != null; line = r.readLine()) {
			String[] f = line.split(" ");
			if (f[0].equals(kind)) {
				c.run(f);
				n++;
			}
		}
		r.close();
		return n;
	}

	@Test
	public void keyGenerationMatchesTheOfficialVectors() throws Exception {
		assertEquals(3, each("KEYGEN", new Case() {
			public void run(String[] f) {
				byte[][] pair = MlDsa65.keyPair(hex(f[1]));
				assertArrayEquals(hex(f[2]), pair[0]);
				assertArrayEquals(hex(f[3]), pair[1]);
			}
		}));
	}

	@Test
	public void deterministicSignaturesMatchTheOfficialVectors() throws Exception {
		assertEquals(2, each("SIGGEN", new Case() {
			public void run(String[] f) {
				assertArrayEquals(hex(f[4]), MlDsa65.sign(hex(f[1]), hex(f[2]), hex(f[3]), new byte[32]));
			}
		}));
	}

	@Test
	public void verificationAgreesWithTheOfficialVectors() throws Exception {
		assertEquals(8, each("SIGVER", new Case() {
			public void run(String[] f) {
				assertEquals(f[5].equals("1"), MlDsa65.verify(hex(f[1]), hex(f[2]), hex(f[3]), hex(f[4])));
			}
		}));
	}

	@Test
	public void roundTripAndTamperingAndContext() {
		byte[][] pair = MlDsa65.generate();
		assertEquals(MlDsa65.PUBLIC_KEY_BYTES, pair[0].length);
		assertEquals(MlDsa65.SECRET_KEY_BYTES, pair[1].length);
		byte[] message = "ciao \u00e8 un test".getBytes(StandardCharsets.UTF_8);
		byte[] ctx = { 1, 2, 3 };
		byte[] sig = MlDsa65.sign(pair[1], message, ctx);
		assertEquals(MlDsa65.SIGNATURE_BYTES, sig.length);
		assertTrue(MlDsa65.verify(pair[0], message, ctx, sig));
		assertFalse("other context", MlDsa65.verify(pair[0], message, new byte[0], sig));
		assertFalse("other message", MlDsa65.verify(pair[0], "x".getBytes(), ctx, sig));
		byte[] bad = sig.clone();
		bad[100] ^= 1;
		assertFalse(MlDsa65.verify(pair[0], message, ctx, bad));
		bad = sig.clone();
		bad[bad.length - 1] ^= 1;
		assertFalse(MlDsa65.verify(pair[0], message, ctx, bad));
		assertFalse("other key", MlDsa65.verify(MlDsa65.generate()[0], message, ctx, sig));
		assertFalse("truncated", MlDsa65.verify(pair[0], message, ctx, java.util.Arrays.copyOf(sig, 100)));
	}
}
