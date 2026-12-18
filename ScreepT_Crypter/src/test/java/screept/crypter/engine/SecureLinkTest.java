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
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** SCPT-Link session crypto: both handshakes, wrong keys, tampering, padding, rekey. In memory, no sockets. */
public class SecureLinkTest {

	private static final SecureRandom RANDOM = new SecureRandom();

	private static byte[] random32() {
		byte[] b = new byte[32];
		RANDOM.nextBytes(b);
		return b;
	}

	private static List<SecureLink.Candidate> invite(byte[] secret, Object tag) {
		return Collections.singletonList(new SecureLink.Candidate(secret, null, tag));
	}

	/** Runs all handshake messages between an initiator and a responder. Returns the wire messages. */
	private static byte[][] handshake(SecureLink initiator, SecureLink responder) throws Exception {
		byte[] m1 = initiator.write();
		responder.read(m1);
		byte[] m2 = responder.write();
		initiator.read(m2);
		if (!initiator.handshakeDone()) {
			byte[] m3 = initiator.write();
			responder.read(m3);
			return new byte[][] { m1, m2, m3 };
		}
		return new byte[][] { m1, m2 };
	}

	private static byte[] bytes(String s) {
		return s.getBytes(StandardCharsets.UTF_8);
	}

	@Test(timeout = 120000)
	public void firstContactWithInviteThenKnownContact() throws Exception {
		Identity alice = Identity.generate(), bob = Identity.generate();
		byte[] secret = random32();
		Object tag = "invite-1";
		SecureLink bobCalls = SecureLink.firstContact(bob, secret, SecureLink.fingerprint(SecureLink.staticKey(alice)));
		SecureLink aliceListens = SecureLink.responder(alice, invite(secret, tag));
		byte[][] wire = handshake(bobCalls, aliceListens);
		assertEquals(3, wire.length);
		assertTrue(bobCalls.handshakeDone() && aliceListens.handshakeDone());
		assertSame(tag, aliceListens.matched().tag);
		assertArrayEquals(SecureLink.staticKey(bob), aliceListens.peerStatic());
		assertArrayEquals(SecureLink.staticKey(alice), bobCalls.peerStatic());
		assertArrayEquals(bobCalls.continuityKey(), aliceListens.continuityKey());
		// not derived from the handshake hash: whoever knows the invite and records the session could compute that
		assertFalse(Arrays.equals(bobCalls.continuityKey(),
				Noise.hkdf(bobCalls.handshakeHash(), bytes("SCPT-Link/continuity/v1"), 1)[0]));
		assertEquals(SecureLink.safetyNumber(SecureLink.fingerprint(SecureLink.staticKey(alice)), SecureLink.fingerprint(SecureLink.staticKey(bob))),
				SecureLink.safetyNumber(SecureLink.fingerprint(SecureLink.staticKey(bob)), SecureLink.fingerprint(SecureLink.staticKey(alice))));

		SecureLink.Frame f = aliceListens.open(bobCalls.seal(SecureLink.TYPE_TEXT, bytes("ciao è 😀")));
		assertEquals(SecureLink.TYPE_TEXT, f.type);
		assertEquals("ciao è 😀", new String(f.data, StandardCharsets.UTF_8));
		f = bobCalls.open(aliceListens.seal(SecureLink.TYPE_READY, new byte[0]));
		assertEquals(SecureLink.TYPE_READY, f.type);

		// the next time: known contact, PSK = continuity key, 2 messages
		byte[] next = bobCalls.continuityKey();
		SecureLink again = SecureLink.knownContact(bob, next, SecureLink.staticKey(alice));
		SecureLink listens = SecureLink.responder(alice,
				Collections.singletonList(new SecureLink.Candidate(next, SecureLink.staticKey(bob), "bob")));
		assertEquals(2, handshake(again, listens).length);
		assertEquals("bob", listens.matched().tag);
		assertEquals("x", new String(listens.open(again.seal(SecureLink.TYPE_TEXT, bytes("x"))).data, StandardCharsets.UTF_8));
		assertFalse(Arrays.equals(next, again.continuityKey()));
	}

	@Test(timeout = 120000)
	public void aWrongSecretOrContactIsNeverAnswered() throws Exception {
		Identity alice = Identity.generate(), bob = Identity.generate(), eve = Identity.generate();
		byte[] secret = random32();
		byte[] m1 = SecureLink.firstContact(bob, random32(), SecureLink.fingerprint(SecureLink.staticKey(alice))).write();
		try {
			SecureLink.responder(alice, invite(secret, "x")).read(m1);
			fail("a wrong invite secret must not open");
		} catch (CryptoException expected) {
			// silent close
		}
		// right PSK for a known contact but called by somebody else
		byte[] psk = random32();
		SecureLink eveCalls = SecureLink.knownContact(eve, psk, SecureLink.staticKey(alice));
		try {
			SecureLink.responder(alice, Collections.singletonList(new SecureLink.Candidate(psk, SecureLink.staticKey(bob), "bob")))
					.read(eveCalls.write());
			fail("a PSK of another contact must not open");
		} catch (CryptoException expected) {
			// silent close
		}
		// several candidates: the right one is found among wrong ones
		SecureLink listens = SecureLink.responder(alice, Arrays.asList(new SecureLink.Candidate(random32(), null, "a"),
				new SecureLink.Candidate(secret, null, "b"), new SecureLink.Candidate(random32(), null, "c")));
		handshake(SecureLink.firstContact(bob, secret, SecureLink.fingerprint(SecureLink.staticKey(alice))), listens);
		assertEquals("b", listens.matched().tag);
	}

	@Test(timeout = 120000)
	public void callingTheWrongKeyFails() throws Exception {
		Identity alice = Identity.generate(), bob = Identity.generate(), mallory = Identity.generate();
		byte[] psk = random32();
		// Bob believes he calls Alice but reaches Mallory (who has the PSK): the handshake cannot finish
		SecureLink bobCalls = SecureLink.knownContact(bob, psk, SecureLink.staticKey(alice));
		SecureLink malloryListens = SecureLink.responder(mallory,
				Collections.singletonList(new SecureLink.Candidate(psk, SecureLink.staticKey(bob), "bob")));
		try {
			malloryListens.read(bobCalls.write());
			bobCalls.read(malloryListens.write());
			fail("must not complete");
		} catch (CryptoException expected) {
			// the handshake hash covers Alice's key, which Mallory does not have
		}
	}

	@Test(timeout = 120000)
	public void anyChangedHandshakeByteIsRefused() throws Exception {
		Identity alice = Identity.generate(), bob = Identity.generate();
		byte[] secret = random32();
		byte[][] good = handshake(SecureLink.firstContact(bob, secret, SecureLink.fingerprint(SecureLink.staticKey(alice))), SecureLink.responder(alice, invite(secret, "t")));
		for (int msg = 0; msg < good.length; msg++) {
			int[] positions = { 0, 31, 32, 600, good[msg].length - 17, good[msg].length - 1 };
			for (int pos : positions) {
				if (pos < 0 || pos >= good[msg].length) {
					continue;
				}
				SecureLink i = SecureLink.firstContact(bob, secret, SecureLink.fingerprint(SecureLink.staticKey(alice)));
				SecureLink r = SecureLink.responder(alice, invite(secret, "t"));
				byte[][] wire = new byte[good.length][];
				try {
					wire[0] = i.write();
					if (msg == 0) {
						wire[0][pos] ^= 1;
					}
					r.read(wire[0]);
					wire[1] = r.write();
					if (msg == 1) {
						wire[1][pos] ^= 1;
					}
					i.read(wire[1]);
					wire[2] = i.write();
					if (msg == 2) {
						wire[2][pos] ^= 1;
					}
					r.read(wire[2]);
					fail("message " + msg + " byte " + pos + " changed but accepted");
				} catch (CryptoException expected) {
					// refused
				}
			}
		}
	}

	@Test(timeout = 120000)
	public void framesArePaddedAuthenticatedAndInOrder() throws Exception {
		Identity alice = Identity.generate(), bob = Identity.generate();
		byte[] secret = random32();
		SecureLink b = SecureLink.firstContact(bob, secret, SecureLink.fingerprint(SecureLink.staticKey(alice))), a = SecureLink.responder(alice, invite(secret, "t"));
		handshake(b, a);
		assertEquals(b.seal(SecureLink.TYPE_TEXT, bytes("a")).length, b.seal(SecureLink.TYPE_TEXT, new byte[250]).length);
		assertNotEquals(b.seal(SecureLink.TYPE_TEXT, bytes("a")).length, b.seal(SecureLink.TYPE_TEXT, new byte[300]).length);
		assertEquals(256 + 16, b.seal(SecureLink.TYPE_PING, new byte[0]).length);
		// the frames above were not delivered: the counter is ahead, so delivery out of order fails
		SecureLink b2 = SecureLink.firstContact(bob, secret, SecureLink.fingerprint(SecureLink.staticKey(alice))), a2 = SecureLink.responder(alice, invite(secret, "t"));
		handshake(b2, a2);
		byte[] first = b2.seal(SecureLink.TYPE_TEXT, bytes("one"));
		byte[] second = b2.seal(SecureLink.TYPE_TEXT, bytes("two"));
		try {
			a2.open(second);
			fail("out of order");
		} catch (CryptoException expected) {
			// refused
		}
		assertEquals("one", new String(a2.open(first).data, StandardCharsets.UTF_8));
		try {
			a2.open(first);
			fail("replay");
		} catch (CryptoException expected) {
			// refused
		}
		byte[] third = b2.seal(SecureLink.TYPE_TEXT, bytes("three"));
		third[5] ^= 1;
		try {
			a2.open(third);
			fail("tampered");
		} catch (CryptoException expected) {
			// refused
		}
		try {
			b2.seal(SecureLink.TYPE_TEXT, new byte[SecureLink.MAX_DATA + 1]);
			fail("too long");
		} catch (CryptoException expected) {
			// refused
		}
		SecureLink b3 = SecureLink.firstContact(bob, secret, SecureLink.fingerprint(SecureLink.staticKey(alice))), a3 = SecureLink.responder(alice, invite(secret, "t"));
		handshake(b3, a3);
		assertEquals(SecureLink.MAX_DATA, a3.open(b3.seal(SecureLink.TYPE_TEXT, new byte[SecureLink.MAX_DATA])).data.length);
	}

	@Test(timeout = 120000)
	public void keysChangeEveryThousandFramesOnBothSides() throws Exception {
		Identity alice = Identity.generate(), bob = Identity.generate();
		byte[] secret = random32();
		SecureLink b = SecureLink.firstContact(bob, secret, SecureLink.fingerprint(SecureLink.staticKey(alice))), a = SecureLink.responder(alice, invite(secret, "t"));
		handshake(b, a);
		for (int i = 0; i < 2600; i++) {
			byte[] payload = bytes("m" + i);
			assertArrayEquals(payload, a.open(b.seal(SecureLink.TYPE_TEXT, payload)).data);
			if (i % 3 == 0) {
				assertArrayEquals(payload, b.open(a.seal(SecureLink.TYPE_TEXT, payload)).data);
			}
		}
		// a frame sealed before the rekey boundary cannot be replayed after it
		byte[] old = b.seal(SecureLink.TYPE_TEXT, bytes("old"));
		a.open(old);
		try {
			a.open(old);
			fail("replay after rekey");
		} catch (CryptoException expected) {
			// refused
		}
	}

	@Test(timeout = 120000)
	public void anInviteeRefusesAKeyThatIsNotInTheInviteBeforeSendingItsOwn() throws Exception {
		Identity alice = Identity.generate(), bob = Identity.generate(), mallory = Identity.generate();
		byte[] secret = random32(); // Mallory read the invite and answers first
		SecureLink bobCalls = SecureLink.firstContact(bob, secret, SecureLink.fingerprint(SecureLink.staticKey(alice)));
		SecureLink malloryListens = SecureLink.responder(mallory, invite(secret, "m"));
		malloryListens.read(bobCalls.write());
		byte[] second = malloryListens.write();
		try {
			bobCalls.read(second);
			fail("the fingerprint does not match the invite");
		} catch (CryptoException expected) {
			// refused after message 2
		}
		try {
			bobCalls.write();
			fail("message 3 (Bob's key) must never be produced");
		} catch (CryptoException expected) {
			// refused
		}
	}

	@Test(timeout = 120000)
	public void aClassicKeyIsRefused() throws Exception {
		Identity classic = Identity.generateClassic();
		assertFalse(classic.isPostQuantum());
		try {
			SecureLink.firstContact(classic, random32(), new byte[32]);
			fail("needs a post-quantum key");
		} catch (CryptoException expected) {
			assertNotNull(expected.getMessage());
		}
	}

	@Test(timeout = 120000)
	public void safetyNumberIsSixtyDigits() throws Exception {
		String n = SecureLink.safetyNumber(random32(), random32());
		assertEquals(12 * 5 + 11, n.length());
		assertTrue(n.matches("(\\d{5} ){11}\\d{5}"));
	}
}
