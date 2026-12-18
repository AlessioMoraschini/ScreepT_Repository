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

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.Test;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.Identity;
import screept.crypter.engine.SecureLink;

/** SCPT-Link over real sockets, on 127.0.0.1 only (no firewall dialog), every read with a timeout. */
public class LinkLoopbackTest {

	private static final SecureRandom RANDOM = new SecureRandom();
	private static final String LOCAL = "127.0.0.1";

	private static byte[] random32() {
		byte[] b = new byte[32];
		RANDOM.nextBytes(b);
		return b;
	}

	private static String text(SecureLink.Frame f) {
		return new String(f.data, StandardCharsets.UTF_8);
	}

	@Test(timeout = 120000)
	public void inviteDirectChatThenKnownContact() throws Exception {
		Identity alice = Identity.generate(), bob = Identity.generate();
		byte[] secret = random32();
		final List<SecureLink.Candidate> open = Collections.singletonList(new SecureLink.Candidate(secret, null, "invite"));
		final BlockingQueue<LinkConnection> accepted = new LinkedBlockingQueue<LinkConnection>();
		LinkListener listener = new LinkListener(alice, new LinkListener.Candidates() {
			@Override
			public List<SecureLink.Candidate> current() {
				return open;
			}
		}, LOCAL, 0, new LinkListener.Handler() {
			@Override
			public void accepted(LinkConnection c, SecureLink.Candidate matched) {
				accepted.add(c);
			}
		}).start();
		try {
			LinkConnection bobSide = LinkDialer.connect(LOCAL, listener.port(), SecureLink.firstContact(bob, secret, SecureLink.fingerprint(SecureLink.staticKey(alice))), null);
			LinkConnection aliceSide = accepted.poll(10, TimeUnit.SECONDS);
			assertNotNull(aliceSide);
			bobSide.sendText("ciao Alice 😀");
			assertEquals("ciao Alice 😀", text(aliceSide.receive()));
			aliceSide.send(SecureLink.TYPE_READY, new byte[0]);
			assertEquals(SecureLink.TYPE_READY, bobSide.receive().type);
			byte[] next = bobSide.session().continuityKey();
			assertArrayEquals(next, aliceSide.session().continuityKey());
			bobSide.close();
			assertEquals(null, aliceSide.receive()); // clean close
			aliceSide.close();
		} finally {
			listener.close();
		}
	}

	@Test(timeout = 120000)
	public void theListenerStaysSilentForJunkAndWrongSecrets() throws Exception {
		Identity alice = Identity.generate(), bob = Identity.generate();
		final List<SecureLink.Candidate> open = Collections.singletonList(new SecureLink.Candidate(random32(), null, "invite"));
		LinkListener listener = new LinkListener(alice, new LinkListener.Candidates() {
			@Override
			public List<SecureLink.Candidate> current() {
				return open;
			}
		}, LOCAL, 0, new LinkListener.Handler() {
			@Override
			public void accepted(LinkConnection c, SecureLink.Candidate matched) {
				fail("nothing should open");
			}
		}).start();
		try {
			Socket junk = new Socket(LOCAL, listener.port());
			junk.setSoTimeout(5000);
			byte[] noise = new byte[1248];
			RANDOM.nextBytes(noise);
			OutputStream out = junk.getOutputStream();
			out.write(new byte[] { (byte) (noise.length >>> 8), (byte) noise.length });
			out.write(noise);
			out.flush();
			assertEquals("no byte may come back", -1, junk.getInputStream().read());
			junk.close();
			try {
				LinkDialer.connect(LOCAL, listener.port(), SecureLink.firstContact(bob, random32(), SecureLink.fingerprint(SecureLink.staticKey(alice))), null);
				fail("wrong secret must not connect");
			} catch (IOException expected) {
				// closed without an answer
			}
			Socket empty = new Socket(LOCAL, listener.port());
			empty.setSoTimeout(20000);
			assertEquals(-1, empty.getInputStream().read()); // gives up after the handshake timeout
			empty.close();
		} finally {
			listener.close();
		}
	}

	@Test(timeout = 120000)
	public void twoSidesBehindNatMeetThroughARelay() throws Exception {
		final Identity alice = Identity.generate(), bob = Identity.generate();
		final byte[] secret = random32();
		final byte[] token = LinkRelay.token(secret);
		final LinkRelay relay = new LinkRelay(LOCAL, 0).start();
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			Future<LinkConnection> inviter = pool.submit(new Callable<LinkConnection>() {
				@Override
				public LinkConnection call() throws Exception {
					SecureLink link = SecureLink.responder(alice,
							Collections.singletonList(new SecureLink.Candidate(secret, null, "invite")));
					return LinkDialer.meetViaRelay(LOCAL, relay.port(), token, link, null);
				}
			});
			Future<LinkConnection> joiner = pool.submit(new Callable<LinkConnection>() {
				@Override
				public LinkConnection call() throws Exception {
					return LinkDialer.meetViaRelay(LOCAL, relay.port(), token, SecureLink.firstContact(bob, secret, SecureLink.fingerprint(SecureLink.staticKey(alice))), null);
				}
			});
			LinkConnection a = inviter.get(30, TimeUnit.SECONDS), b = joiner.get(30, TimeUnit.SECONDS);
			b.sendText("via relay");
			assertEquals("via relay", text(a.receive()));
			a.sendText("ok");
			assertEquals("ok", text(b.receive()));
			assertArrayEquals(SecureLink.staticKey(bob), a.session().peerStatic());
			a.close();
			b.close();
		} finally {
			pool.shutdownNow();
			relay.close();
		}
	}

	@Test(timeout = 120000)
	public void inviteTextRoundTripsAndCatchesTypos() throws Exception {
		byte[] fp = SecureLink.fingerprint(SecureLink.staticKey(Identity.generate()));
		byte[] secret = random32();
		LinkInvite invite = new LinkInvite(true, 1800000000L, fp, secret, Arrays.asList("relay.example.org:7000", "203.0.113.5:7001"));
		String text = invite.toText();
		assertTrue(text, text.startsWith("scpt-link:1:") && text.length() < 220);
		LinkInvite back = LinkInvite.parse(" " + text.substring(0, 20) + "\n" + text.substring(20) + " ");
		assertTrue(back.isBehindNat());
		assertEquals(invite.hints(), back.hints());
		assertArrayEquals(fp, back.fingerprint());
		assertArrayEquals(secret, back.secret());
		assertArrayEquals(invite.relayToken(), back.relayToken());
		assertTrue(back.isExpired(1800000001L) && !back.isExpired(1799999999L));
		char[] c = text.toCharArray();
		c[30] = c[30] == 'A' ? 'B' : 'A';
		try {
			LinkInvite.parse(new String(c));
			fail("typo");
		} catch (CryptoException expected) {
			// refused
		}
		try {
			LinkInvite.parse(text.substring(0, text.length() - 6));
			fail("truncated");
		} catch (CryptoException expected) {
			// refused
		}
	}

	@Test(timeout = 120000)
	public void relayRefusesGarbageAndUnpairedSidesGiveUp() throws Exception {
		LinkRelay relay = new LinkRelay(LOCAL, 0).start();
		try {
			Socket s = new Socket(LOCAL, relay.port());
			s.setSoTimeout(15000);
			OutputStream out = s.getOutputStream();
			out.write(new byte[36]);
			out.flush();
			InputStream in = s.getInputStream();
			assertEquals(-1, in.read());
			s.close();
		} finally {
			relay.close();
		}
	}
}
