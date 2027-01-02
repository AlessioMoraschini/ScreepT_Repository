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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.Identity;

/** The app rules of SCPT-Link on two managers over 127.0.0.1 (no window, no firewall dialog). */
public class LinkSessionManagerTest {

	private static final String LOCAL = "127.0.0.1";

	/** Records what the manager reports; answers contact requests as told. */
	private static final class Recorder implements LinkSessionManager.Events {
		final BlockingQueue<String> texts = new LinkedBlockingQueue<String>();
		final BlockingQueue<String> safety = new LinkedBlockingQueue<String>();
		final BlockingQueue<byte[]> deleted = new LinkedBlockingQueue<byte[]>();
		volatile String answer = "accept:Friend";
		final BlockingQueue<String> strangers = new LinkedBlockingQueue<String>();

		@Override
		public void unknownCaller(String host) {
			strangers.add(host);
		}

		@Override
		public void messageDeleted(LinkContact contact, byte[] tag) {
			deleted.add(tag);
		}

		@Override
		public void messageReceived(LinkContact contact, String text, long timeMillis) {
			texts.add(text);
		}

		@Override
		public void contactRequest(LinkSessionManager.ContactRequest request) {
			safety.add(request.safetyNumber());
			if (answer.startsWith("accept:")) {
				request.accept(answer.substring(7));
			} else {
				request.reject();
			}
		}
	}

	private File dir;
	private Identity aliceId;
	private Identity bobId;
	private Recorder aliceEvents;
	private Recorder bobEvents;
	private LinkSessionManager alice;
	private LinkSessionManager bob;

	@Before
	public void setUp() throws Exception {
		dir = Files.createTempDirectory("linkmgr").toFile();
		aliceId = Identity.generate();
		bobId = Identity.generate();
		aliceEvents = new Recorder();
		bobEvents = new Recorder();
		alice = new LinkSessionManager(aliceId, new File(dir, "alice.state"), LOCAL, 0, aliceEvents);
		bob = new LinkSessionManager(bobId, new File(dir, "bob.state"), LOCAL, 0, bobEvents);
		for (LinkSessionManager m : new LinkSessionManager[] { alice, bob }) {
			m.saveServerSettings("", "", "", false); // the default one is the real server
		}
	}

	@After
	public void tearDown() {
		alice.close();
		bob.close();
		for (File f : dir.listFiles()) {
			f.delete();
		}
		dir.delete();
	}

	private static void waitFor(String what, java.util.concurrent.Callable<Boolean> condition) throws Exception {
		long end = System.currentTimeMillis() + 20000;
		while (System.currentTimeMillis() < end) {
			if (condition.call()) {
				return;
			}
			Thread.sleep(50);
		}
		fail("Timed out waiting for " + what);
	}

	private LinkInvite inviteFromAlice() {
		return alice.createInvite(false, Arrays.asList(LOCAL + ":" + alice.listenPort()), 10);
	}

	/** Alice invites, Bob joins, Alice accepts: both online, keys stored. */
	private LinkContact[] pair() throws Exception {
		LinkInvite invite = inviteFromAlice();
		final LinkContact b = bob.acceptInvite(invite.toText());
		waitFor("alice's contact", () -> alice.contacts().size() == 1);
		final LinkContact a = alice.contacts().get(0);
		waitFor("both online", () -> a.state() == LinkContact.State.ONLINE && b.state() == LinkContact.State.ONLINE);
		waitFor("bob's key", () -> b.latestKeyCopy() != null);
		return new LinkContact[] { a, b };
	}

	/** Without chats that use the server nobody asks it anything: it was told as "ok" also with no internet */
	@Test(timeout = 60000)
	public void aServerNobodyAskedIsNotSaidToBeOk() throws Exception {
		int free;
		try (java.net.ServerSocket s = new java.net.ServerSocket(0)) {
			free = s.getLocalPort();
		}
		LinkSessionManager dora = new LinkSessionManager(Identity.generate(), new File(dir, "dora.state"), LOCAL, 0, new Recorder());
		try {
			assertTrue(dora.saveServerSettings("http://127.0.0.1:" + free + "/v1", "", "", false));
			for (int i = 0; i < 4; i++) {
				dora.tellServer();
				Thread.sleep(500);
				assertEquals("", dora.serverStatus());
			}
			assertEquals(screept.crypter.link.server.LinkServerClient.UNREACHABLE, dora.serverCheck());
		} finally {
			dora.close();
		}
	}

	@Test(timeout = 120000)
	public void inviteBecomesContactsWithSameSafetyNumberAndKeys() throws Exception {
		LinkContact[] c = pair();
		LinkContact a = c[0], b = c[1];
		assertEquals("Friend", a.name());
		assertEquals(aliceEvents.safety.poll(1, TimeUnit.SECONDS), bob.safetyNumber(b));
		assertEquals(alice.safetyNumber(a), bob.safetyNumber(b)); // same on both sides by design
		assertArrayEquals(a.latestKeyCopy(), b.latestKeyCopy());
		assertNull(a.previousKeyCopy()); // inviter: no earlier key
		assertNull(b.previousKeyCopy());

		assertTrue(bob.send(b, "ciao Alice 😀"));
		assertEquals("ciao Alice 😀", aliceEvents.texts.poll(10, TimeUnit.SECONDS));
		assertTrue(alice.send(a, "hello Bob"));
		assertEquals("hello Bob", bobEvents.texts.poll(10, TimeUnit.SECONDS));
	}

	private static LinkTrouble whyNot(LinkSessionManager who, LinkInvite invite) throws Exception {
		try {
			who.acceptInvite(invite.toText());
			fail("joined");
			return null;
		} catch (LinkTrouble.JoinException e) {
			return e.trouble();
		}
	}

	@Test(timeout = 120000)
	public void aFailedInviteSaysWhy() throws Exception {
		LinkInvite withdrawn = alice.createInvite(false, Arrays.asList(LOCAL + ":" + alice.listenPort(), "10.253.254.1:9"), 10);
		alice.cancelInvite(withdrawn);
		assertEquals("the chat answered and hung up", LinkTrouble.NOT_RECOGNIZED, whyNot(bob, withdrawn));
		LinkInvite nobody = new LinkInvite(false, withdrawn.expiresAtSeconds(), withdrawn.fingerprint(), withdrawn.secret(), Arrays.asList(LOCAL + ":" + alice.listenPort()));
		alice.close();
		assertEquals(LinkTrouble.CLOSED, whyNot(bob, nobody));
	}

	@Test(timeout = 120000)
	public void aContactDeletedOnOneSideIsExplainedOnBoth() throws Exception {
		LinkContact[] c = pair();
		alice.remove(c[0]);
		waitFor("bob is offline", () -> c[1].state() == LinkContact.State.OFFLINE);
		for (int i = 0; i < LinkSessionManager.STRANGER_CALLS; i++) {
			waitFor("not calling", () -> c[1].state() == LinkContact.State.OFFLINE);
			bob.connectNow(c[1]);
			waitFor("bob knows why", () -> c[1].state() == LinkContact.State.OFFLINE && c[1].trouble() == LinkTrouble.NOT_RECOGNIZED);
		}
		assertEquals(LOCAL, aliceEvents.strangers.poll(20, TimeUnit.SECONDS));
		assertNull("told once", aliceEvents.strangers.poll(300, TimeUnit.MILLISECONDS));
	}

	@Test
	public void networksAreCompared() {
		byte[] a = { (byte) 192, (byte) 168, 1, 7 }, b = { (byte) 192, (byte) 168, 1, (byte) 200 }, c = { (byte) 192, (byte) 168, 4, 7 };
		assertTrue(LinkTrouble.sameNetwork(a, b, 24));
		assertFalse(LinkTrouble.sameNetwork(a, c, 24));
		assertTrue(LinkTrouble.sameNetwork(a, c, 16));
		assertEquals(LinkTrouble.CLOSED, LinkTrouble.worse(LinkTrouble.CLOSED, LinkTrouble.OTHER_NETWORK));
	}

	@Test(timeout = 120000)
	public void profileNameAndPictureSyncUnlessRenamedByHand() throws Exception {
		LinkContact[] c = pair();
		final LinkContact a = c[0], b = c[1];
		byte[] pic = new byte[70000]; // several frames
		new java.util.Random(7).nextBytes(pic);
		alice.setProfile("  Ali\nce ", pic);
		waitFor("bob sees the name", () -> "Ali ce".equals(b.name()));
		waitFor("bob has the picture", () -> b.avatar() != null);
		assertArrayEquals(pic, b.avatar());
		bob.setProfile("Bobby", null);
		waitFor("alice gets the announced name", () -> "Bobby".equals(a.announcedName()));
		assertEquals("Friend", a.name()); // chosen by hand: not replaced
		alice.rename(a, "");
		assertEquals("Bobby", a.name());
		bob.setProfile("Robert", null);
		waitFor("the name follows now", () -> "Robert".equals(a.name()));
		alice.rename(a, "Bob the guitarist");
		bob.setProfile("Roberto", null);
		waitFor("announced again", () -> "Roberto".equals(a.announcedName()));
		assertEquals("Bob the guitarist", a.name());
		alice.close();
		alice = new LinkSessionManager(aliceId, new File(dir, "alice.state"), LOCAL, 0, aliceEvents);
		assertEquals("Bob the guitarist", alice.contacts().get(0).name());
		assertEquals("Roberto", alice.contacts().get(0).announcedName());
		assertEquals("Ali ce", alice.profileName());
		assertArrayEquals(pic, alice.profileAvatar());
	}

	@Test(timeout = 120000)
	public void deleteForEveryoneNeedsTheContactOnline() throws Exception {
		LinkContact[] c = pair();
		final LinkContact a = c[0];
		assertTrue(alice.send(a, "secret"));
		assertEquals("secret", bobEvents.texts.poll(10, TimeUnit.SECONDS));
		assertTrue(alice.sendDelete(a, "secret"));
		assertArrayEquals(LinkSessionManager.textTag("secret"), bobEvents.deleted.poll(10, TimeUnit.SECONDS));
		assertTrue(alice.sendDelete(a, LinkFiles.deleteMark("C:/pictures/cat?.png", 1234)));
		assertArrayEquals(LinkSessionManager.textTag(LinkFiles.deleteMark("cat_.png", 1234)), bobEvents.deleted.poll(10, TimeUnit.SECONDS));
		alice.disconnect(a);
		waitFor("offline", () -> a.state() == LinkContact.State.OFFLINE);
		assertFalse(alice.sendDelete(a, "secret"));
	}

	@Test(timeout = 120000)
	public void inviteWorksOnlyOnce() throws Exception {
		LinkInvite invite = inviteFromAlice();
		bob.acceptInvite(invite.toText());
		waitFor("alice's contact", () -> alice.contacts().size() == 1);
		assertFalse(alice.isPending(invite));
		Recorder carolEvents = new Recorder();
		LinkSessionManager carol = new LinkSessionManager(Identity.generate(), new File(dir, "carol.state"), LOCAL, 0, carolEvents);
		try {
			carol.acceptInvite(invite.toText());
			fail("a used invite must not connect");
		} catch (IOException expected) {
			assertEquals(1, alice.contacts().size());
		} finally {
			carol.close();
		}
	}

	@Test(timeout = 120000)
	public void rejectedRequestBurnsInviteAndSavesNothing() throws Exception {
		aliceEvents.answer = "reject";
		LinkInvite invite = inviteFromAlice();
		LinkContact b = bob.acceptInvite(invite.toText());
		assertNotNull(aliceEvents.safety.poll(10, TimeUnit.SECONDS));
		waitFor("bob offline", () -> b.state() == LinkContact.State.OFFLINE);
		assertEquals(0, alice.contacts().size());
		assertFalse(alice.isPending(invite));
		assertNull(b.latestKeyCopy());
	}

	@Test(timeout = 120000)
	public void knownContactReconnectsAndRotatesKey() throws Exception {
		LinkContact[] c = pair();
		final LinkContact a = c[0], b = c[1];
		byte[] first = b.latestKeyCopy();
		bob.disconnect(b);
		waitFor("both offline", () -> a.state() == LinkContact.State.OFFLINE && b.state() == LinkContact.State.OFFLINE);
		// Bob has Alice's address from the invite, Alice has no address for Bob: Bob calls
		bob.connectNow(b);
		waitFor("online again", () -> a.state() == LinkContact.State.ONLINE && b.state() == LinkContact.State.ONLINE);
		waitFor("new key at bob", () -> !Arrays.equals(first, b.latestKeyCopy()));
		waitFor("same key", () -> Arrays.equals(a.latestKeyCopy(), b.latestKeyCopy()));
		assertArrayEquals(first, a.previousKeyCopy()); // the old one stays a second candidate at the responder
		assertNull(b.previousKeyCopy());
		bob.send(b, "again");
		assertEquals("again", aliceEvents.texts.poll(10, TimeUnit.SECONDS));
	}

	@Test(timeout = 120000)
	public void lostReadyStillConnectsWithThePreviousKey() throws Exception {
		LinkContact[] c = pair();
		final LinkContact a = c[0], b = c[1];
		// Alice moved to a new key that Bob never confirmed (READY lost): she still has the old one as previous
		byte[] bobKey = b.latestKeyCopy();
		synchronized (a) {
			a.previousKey = bobKey;
			a.latestKey = new byte[32];
		}
		bob.disconnect(b);
		waitFor("both offline", () -> a.state() == LinkContact.State.OFFLINE && b.state() == LinkContact.State.OFFLINE);
		bob.connectNow(b);
		waitFor("online with the previous key", () -> a.state() == LinkContact.State.ONLINE && b.state() == LinkContact.State.ONLINE);
		waitFor("keys back in step", () -> Arrays.equals(a.latestKeyCopy(), b.latestKeyCopy()));
	}

	@Test(timeout = 120000)
	public void textTypedOfflineIsQueuedAndDelivered() throws Exception {
		LinkContact[] c = pair();
		final LinkContact a = c[0], b = c[1];
		alice.disconnect(a);
		waitFor("offline", () -> a.state() == LinkContact.State.OFFLINE && b.state() == LinkContact.State.OFFLINE);
		assertFalse(alice.send(a, "while you were away"));
		assertEquals(1, a.queued());
		bob.connectNow(b);
		waitFor("delivery", () -> a.queued() == 0);
		assertEquals("while you were away", bobEvents.texts.poll(10, TimeUnit.SECONDS));
	}

	@Test(timeout = 120000)
	public void aTextThatWaitsCanBeTakenBack() throws Exception {
		LinkContact[] c = pair();
		final LinkContact a = c[0], b = c[1];
		alice.disconnect(a);
		waitFor("offline", () -> a.state() == LinkContact.State.OFFLINE && b.state() == LinkContact.State.OFFLINE);
		for (String s : new String[] { "same", "secret", "same" }) {
			assertFalse(alice.send(a, s));
		}
		assertTrue(alice.takeBack(a, "secret", 1));
		assertTrue(alice.takeBack(a, "same", 2));
		assertFalse("not there any more", alice.takeBack(a, "secret", 1));
		assertEquals(Arrays.asList("same"), a.queuedTexts());
		bob.connectNow(b);
		assertEquals("same", bobEvents.texts.poll(20, TimeUnit.SECONDS));
		waitFor("delivery", () -> a.queued() == 0);
		assertFalse("it has left", alice.takeBack(a, "same", 1));
		assertNull(bobEvents.texts.poll(1, TimeUnit.SECONDS));
	}

	@Test(timeout = 120000)
	public void anInviteUsedByHandWaitsNoMore() throws Exception {
		LinkInvite invite = inviteFromAlice();
		bob.waitForInviter(invite.toText(), null, false, false, null);
		assertEquals(1, bob.waitingJoins().size());
		bob.acceptInvite(invite.toText());
		assertEquals(0, bob.waitingJoins().size());
	}

	/** The server of the invite is down, who made it is at its address */
	@Test(timeout = 120000)
	public void aWaitingInviteAlsoTriesTheAddress() throws Exception {
		int before = LinkJoins.firstPause;
		LinkJoins.firstPause = 1000;
		try {
			int free;
			try (java.net.ServerSocket s = new java.net.ServerSocket(0)) {
				free = s.getLocalPort();
			}
			String dead = "http://127.0.0.1:" + free + "/v1";
			bob.saveServerSettings(dead, "", "", false);
			LinkInvite plain = inviteFromAlice();
			LinkInvite invite = new LinkInvite(false, plain.expiresAtSeconds(), plain.fingerprint(), plain.secret(), Arrays.asList(LOCAL + ":" + alice.listenPort(), LinkInvite.serverHint(dead)));
			bob.waitForInviter(invite.toText(), null, false, true, null);
			waitFor("the contact", () -> bob.contacts().size() == 1 && bob.waitingJoins().isEmpty());
		} finally {
			LinkJoins.firstPause = before;
		}
	}

	/** A phone that changes network all the time does not push out the address where it answers, and that one is called first */
	@Test
	public void placesWhereAContactNeverAnsweredDoNotPileUp() throws Exception {
		LinkContact[] c = pair();
		LinkContact b = c[1];
		String home = LOCAL + ":" + alice.listenPort();
		assertEquals(home, b.addressesToTry().get(0));
		for (int i = 1; i < 30; i++) {
			alice.close();
			bob.setAddresses(b, LinkSessionManager.merge(Arrays.asList("93.0.0." + i + ":1"), b), "");
		}
		assertEquals(Arrays.asList("93.0.0.29:1", "93.0.0.28:1", "93.0.0.27:1", home), b.addresses());
		assertEquals(Arrays.asList(home, "93.0.0.29:1", "93.0.0.28:1", "93.0.0.27:1"), b.addressesToTry());
		assertEquals(Arrays.asList(home + "=x"), Arrays.asList(b.workedToSave().get(0).replaceAll("=\\d+$", "=x")));
	}

	@Test(timeout = 120000)
	public void stateSurvivesRestartOnlyWithTheSameIdentity() throws Exception {
		LinkContact[] c = pair();
		byte[] key = c[0].latestKeyCopy();
		alice.close();
		File file = new File(dir, "alice.state");
		byte[] onDisk = Files.readAllBytes(file.toPath());
		assertTrue(onDisk.length > 0 && !new String(onDisk, "ISO-8859-1").contains("Friend")); // sealed, not readable
		alice = new LinkSessionManager(aliceId, file, LOCAL, 0, aliceEvents);
		assertEquals(1, alice.contacts().size());
		assertEquals("Friend", alice.contacts().get(0).name());
		assertArrayEquals(key, alice.contacts().get(0).latestKeyCopy());
		alice.close();
		try {
			new LinkSessionManager(Identity.generate(), file, LOCAL, 0, aliceEvents);
			fail("another identity must not open the state");
		} catch (CryptoException expected) {
			assertTrue(expected.getMessage().length() > 0);
		}
		alice = new LinkSessionManager(aliceId, new File(dir, "alice2.state"), LOCAL, 0, aliceEvents);
	}

	@Test
	public void longTextIsSplitAndCleaned() {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < 9000; i++) {
			sb.append('€'); // 3 bytes each
		}
		List<String> parts = LinkSessionManager.split(sb.toString());
		assertEquals(2, parts.size());
		assertEquals(sb.toString(), parts.get(0) + parts.get(1));
		assertEquals("ab\ncd", LinkSessionManager.clean("a\u0000b\ncd‮"));
		assertEquals(Collections.singletonList(""), LinkSessionManager.split(""));
	}

	// --------------------------------------------------------------------------- relay and SOCKS5

	private LinkRelay relay;
	private java.net.ServerSocket socks;
	private final java.util.concurrent.atomic.AtomicInteger socksConnections = new java.util.concurrent.atomic.AtomicInteger();

	private String startRelay() throws IOException {
		relay = new LinkRelay(LOCAL, 0).start();
		return LOCAL + ":" + relay.port();
	}

	private static void pipe(final java.net.Socket from, final java.net.Socket to) {
		Thread t = new Thread(() -> {
			try {
				java.io.InputStream in = from.getInputStream();
				java.io.OutputStream out = to.getOutputStream();
				byte[] buffer = new byte[4096];
				int n;
				while ((n = in.read(buffer)) > 0) {
					out.write(buffer, 0, n);
					out.flush();
				}
			} catch (IOException ignored) {
				// the other side closed
			} finally {
				try {
					from.close();
					to.close();
				} catch (IOException ignored) {
					// closed
				}
			}
		});
		t.setDaemon(true);
		t.start();
	}

	/** A minimal SOCKS5 proxy (no authentication, domain or IPv4 targets) on 127.0.0.1. */
	private String startSocks() throws IOException {
		socks = new java.net.ServerSocket(0, 8, java.net.InetAddress.getByName(LOCAL));
		Thread acceptor = new Thread(() -> {
			while (!socks.isClosed()) {
				try {
					java.net.Socket client = socks.accept();
					socksConnections.incrementAndGet();
					java.io.DataInputStream in = new java.io.DataInputStream(client.getInputStream());
					java.io.OutputStream out = client.getOutputStream();
					in.readByte(); // version
					byte[] methods = new byte[in.readUnsignedByte()];
					in.readFully(methods);
					out.write(new byte[] { 5, 0 });
					in.readFully(new byte[3]); // ver, cmd, rsv
					int type = in.readUnsignedByte();
					String host;
					if (type == 3) {
						byte[] name = new byte[in.readUnsignedByte()];
						in.readFully(name);
						host = new String(name, "US-ASCII");
					} else {
						byte[] ip = new byte[4];
						in.readFully(ip);
						host = java.net.InetAddress.getByAddress(ip).getHostAddress();
					}
					int port = in.readUnsignedShort();
					java.net.Socket target = new java.net.Socket(host, port);
					out.write(new byte[] { 5, 0, 0, 1, 0, 0, 0, 0, 0, 0 });
					out.flush();
					pipe(client, target);
					pipe(target, client);
				} catch (IOException e) {
					// proxy closed or client gone
				}
			}
		});
		acceptor.setDaemon(true);
		acceptor.start();
		return LOCAL + ":" + socks.getLocalPort();
	}

	@Test(timeout = 120000)
	public void inviterBehindNatAndInviteeMeetAtTheRelayThenKnownContactsDoAgain() throws Exception {
		String relayAddress = startRelay();
		try {
			alice.saveSettings(alice.savedPort(), relayAddress, "", false);
			LinkInvite invite = alice.createInvite(true, Collections.<String>emptyList(), 10);
			assertTrue(invite.isBehindNat());
			final LinkContact b = bob.acceptInvite(invite.toText());
			waitFor("alice's contact", () -> alice.contacts().size() == 1);
			final LinkContact a = alice.contacts().get(0);
			waitFor("both online through the relay", () -> a.state() == LinkContact.State.ONLINE && b.state() == LinkContact.State.ONLINE);
			waitFor("bob's key", () -> b.latestKeyCopy() != null);
			bob.send(b, "through the relay");
			assertEquals("through the relay", aliceEvents.texts.poll(10, TimeUnit.SECONDS));

			// afterwards both only know the relay: whoever has the smaller fingerprint calls, the other waits
			assertEquals(relayAddress, b.relay());
			assertEquals("who invites remembers it too", relayAddress, a.relay());
			bob.disconnect(b);
			waitFor("both offline", () -> a.state() == LinkContact.State.OFFLINE && b.state() == LinkContact.State.OFFLINE);
			alice.connectNow(a);
			bob.connectNow(b);
			waitFor("online again through the relay", () -> a.state() == LinkContact.State.ONLINE && b.state() == LinkContact.State.ONLINE);
			alice.send(a, "second session");
			assertEquals("second session", bobEvents.texts.poll(10, TimeUnit.SECONDS));
		} finally {
			relay.close();
		}
	}

	@Test(timeout = 120000)
	public void connectionsGoThroughTheSocks5ProxyWhenSet() throws Exception {
		String proxy = startSocks();
		try {
			bob.saveSettings(bob.savedPort(), "", proxy, false);
			LinkContact b = bob.acceptInvite(inviteFromAlice().toText());
			waitFor("online", () -> b.state() == LinkContact.State.ONLINE);
			assertTrue(socksConnections.get() >= 1);
			bob.send(b, "via proxy");
			assertEquals("via proxy", aliceEvents.texts.poll(10, TimeUnit.SECONDS));
		} finally {
			socks.close();
		}
	}
	@Test(timeout = 120000)
	public void messagesWaitingForAnOfflineContactSurviveARestart() throws Exception {
		LinkContact[] c = pair();
		final LinkContact a = c[0];
		bob.close();
		alice.disconnect(a);
		waitFor("alice sees bob offline", () -> a.state() != LinkContact.State.ONLINE);
		assertFalse("the contact is offline: the text waits", alice.send(a, "first"));
		assertFalse(alice.send(a, "second\nwith a new line"));
		assertEquals(2, a.queued());
		alice.close();
		LinkSessionManager again = new LinkSessionManager(aliceId, new File(dir, "alice.state"), LOCAL, 0, new Recorder());
		try {
			LinkContact back = again.contacts().get(0);
			assertEquals("the queue came back from the saved state", java.util.Arrays.asList("first", "second\nwith a new line"), back.queuedTexts());
		} finally {
			again.close();
		}
	}
}
