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
package screept.crypter.group;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** A group signature is valid only if the classical and the post-quantum part both are */
public class HybridSignatureTest {

	@Test
	public void bothPartsMustVerify() throws Exception {
		GroupKeys keys = GroupKeys.generate();
		SignPublic pub = SignPublic.parse(keys.signPublic());
		byte[] data = "event".getBytes("UTF-8");
		byte[] sig = keys.sign(data);
		assertTrue(pub.verify(data, sig));
		int ecLength = ((sig[0] & 0xff) << 8) | (sig[1] & 0xff);

		byte[] badEc = sig.clone();
		badEc[2 + ecLength / 2] ^= 1; // ECDSA part broken, ML-DSA part intact
		assertFalse(pub.verify(data, badEc));

		byte[] badPq = sig.clone();
		badPq[2 + ecLength + 500] ^= 1; // ML-DSA part broken, ECDSA part intact
		assertFalse(pub.verify(data, badPq));

		assertFalse("other data", pub.verify("other".getBytes("UTF-8"), sig));
		assertFalse("other signer", SignPublic.parse(GroupKeys.generate().signPublic()).verify(data, sig));
		assertFalse("truncated", pub.verify(data, java.util.Arrays.copyOf(sig, sig.length - 1)));
	}

	@Test
	public void keysSurviveTheSealedSnapshot() throws Exception {
		GroupKeys keys = GroupKeys.generate();
		GroupKeys again = GroupKeys.fromBytes(keys.toBytes());
		byte[] data = new byte[] { 1, 2, 3 };
		assertTrue(SignPublic.parse(keys.signPublic()).verify(data, again.sign(data)));
		assertTrue(java.util.Arrays.equals(keys.memberId(), again.memberId()));
	}
}
