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
package screept.crypter.link.server;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

import java.util.Base64;

import org.junit.Test;

import screept.crypter.engine.CryptoException;

public class ServerInviteTest {

	private final ServerIdentity alice = ServerIdentity.generate();
	private final ServerIdentity bob = ServerIdentity.generate();
	private final ServerIdentity eve = ServerIdentity.generate();

	@Test
	public void onlyTheReceiverOpensItAndOnlyFromThatSender() throws Exception {
		String blob = ServerInvite.seal(alice.handle(), bob.handle(), bob.publicKey(), "scpt-link:1:abc");
		assertEquals("scpt-link:1:abc", ServerInvite.open(bob, alice.handle(), blob));
		assertNull(ServerInvite.open(eve, alice.handle(), blob));
		assertNull("the server cannot say it comes from somebody else", ServerInvite.open(bob, eve.handle(), blob));
	}

	@Test
	public void damagedOnesAreNotOpened() throws Exception {
		byte[] raw = Base64.getDecoder().decode(ServerInvite.seal(alice.handle(), bob.handle(), bob.publicKey(), "x"));
		for (int at : new int[] { 0, 60, raw.length - 1 }) {
			byte[] bad = raw.clone();
			bad[at] ^= 1;
			assertNull(ServerInvite.open(bob, alice.handle(), Base64.getEncoder().encodeToString(bad)));
		}
		assertNull(ServerInvite.open(bob, alice.handle(), ""));
		assertNull(ServerInvite.open(bob, alice.handle(), "no base64!"));
	}

	@Test
	public void aKeyThatIsNotTheOneOfTheHandleIsRefused() {
		try {
			ServerInvite.seal(alice.handle(), bob.handle(), eve.publicKey(), "x");
			fail("the server swapped the key");
		} catch (CryptoException expected) {
			// nothing was encrypted for it
		}
	}
}
