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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static screept.crypter.link.LinkTestPeer.LOCAL;
import static screept.crypter.link.LinkTestPeer.await;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** What happens when the network plays tricks: addresses that change, lines that die in silence, two calls at once, people who say no. */
public class LinkRecoveryTest {

	private LinkTestPeer alice;
	private LinkTestPeer bob;

	@Before
	public void setUp() throws Exception {
		alice = new LinkTestPeer("Alice");
		bob = new LinkTestPeer("Bob");
	}

	@After
	public void tearDown() {
		alice.dispose();
		bob.dispose();
	}

	/** A line that can go dead one way or both without telling anybody, as when an address changes under a connection */
	private static final class Line implements AutoCloseable {
		final ServerSocket door;
		final List<Socket> sockets = new CopyOnWriteArrayList<Socket>();
		volatile boolean deafUp;
		volatile boolean deafDown;

		Line(final int port) throws IOException {
			door = new ServerSocket(0, 10, InetAddress.getByName(LOCAL));
			thread(() -> {
				while (true) {
					Socket in = door.accept();
					Socket out = new Socket(LOCAL, port);
					sockets.add(in);
					sockets.add(out);
					thread(() -> pump(in, out, true));
					thread(() -> pump(out, in, false));
				}
			});
		}

		interface Work {
			void run() throws IOException;
		}

		private static void thread(final Work work) {
			Thread t = new Thread(() -> {
				try {
					work.run();
				} catch (IOException e) {
					// closed
				}
			});
			t.setDaemon(true);
			t.start();
		}

		private void pump(Socket from, Socket to, boolean up) throws IOException {
			byte[] buffer = new byte[8192];
			InputStream in = from.getInputStream();
			OutputStream out = to.getOutputStream();
			for (int n = in.read(buffer); n >= 0; n = in.read(buffer)) {
				if (!(up ? deafUp : deafDown)) {
					out.write(buffer, 0, n);
					out.flush();
				}
			}
			from.close();
			to.close();
		}

		void cut() throws IOException {
			for (Socket s : sockets) {
				s.close();
			}
		}

		@Override
		public void close() throws IOException {
			door.close();
			cut();
		}
	}

	/** Bob reaches Alice through the line */
	private void connectThrough(Line line) throws Exception {
		bob.manager.acceptInvite(alice.manager.createInvite(false, Arrays.asList(LOCAL + ":" + line.door.getLocalPort()), 10).toText());
		await("online", () -> alice.online(bob) && bob.online(alice));
		await("both confirm", () -> alice.contact(bob).peerLevel() >= 2 && bob.contact(alice).peerLevel() >= 2);
	}

	@Test(timeout = 120000)
	public void whenOnlyTheInviterMovesTheChatFindsItsWay() throws Exception {
		alice.connect(bob);
		await("alice knows where bob is", () -> !alice.contact(bob).addresses().isEmpty());
		alice.restart();
		await("online again without a new invite", () -> alice.online(bob) && bob.online(alice));
		alice.manager.send(alice.contact(bob), "moved");
		assertEquals("moved", bob.texts.poll(20, TimeUnit.SECONDS));
		assertEquals(1, bob.manager.contacts().size());
	}

	@Test(timeout = 120000)
	public void whenOnlyTheInvitedMovesTheChatFindsItsWay() throws Exception {
		alice.connect(bob);
		bob.restart();
		await("online again", () -> alice.online(bob) && bob.online(alice));
		int port = bob.manager.listenPort();
		await("alice has the new address", () -> alice.contact(bob).addresses().indexOf(LOCAL + ":" + port) == 0);
	}

	@Test(timeout = 120000)
	public void whenBothMoveANewInviteBringsBackTheSameChat() throws Exception {
		alice.connect(bob);
		alice.manager.rename(alice.contact(bob), "Bobby");
		alice.manager.setVerified(alice.contact(bob), true);
		alice.manager.setPersistent(alice.contact(bob), true);
		bob.close();
		await("bob gone", () -> !alice.online(bob));
		assertFalse(alice.manager.send(alice.contact(bob), "written while apart"));
		alice.close();
		alice.open();
		bob.open();
		Thread.sleep(3000);
		assertFalse("nobody knows where the other is", alice.online(bob) || bob.online(alice));

		alice.requests.clear();
		bob.manager.acceptInvite(alice.invite());
		await("together again", () -> alice.online(bob) && bob.online(alice));
		assertEquals("the waiting message arrives", "written while apart", bob.texts.poll(20, TimeUnit.SECONDS));
		assertTrue("the key says who it is: no question", alice.requests.isEmpty());
		assertTrue(alice.notices.contains(LinkSessionManager.NOTICE_REUNITED));
		assertEquals(1, alice.manager.contacts().size());
		assertEquals(1, bob.manager.contacts().size());
		LinkContact c = alice.contact(bob);
		assertEquals("Bobby", c.name());
		assertTrue(c.isVerified() && c.isPersistent());

		bob.restart(); // and from now on they find each other again
		await("still in step", () -> alice.online(bob) && bob.online(alice));
	}

	@Test(timeout = 120000)
	public void aTextSwallowedByADeadLineIsSentAgain() throws Exception {
		try (Line line = new Line(alice.manager.listenPort())) {
			connectThrough(line);
			alice.manager.send(alice.contact(bob), "one");
			assertEquals("one", bob.texts.poll(20, TimeUnit.SECONDS));
			line.deafDown = true;
			alice.manager.send(alice.contact(bob), "two");
			alice.manager.send(alice.contact(bob), "three");
			Thread.sleep(300);
			line.cut();
			await("alice knows they may not have arrived, or they already left again",
					() -> alice.contact(bob).queued() > 0 || bob.texts.size() == 2);
			line.deafDown = false;
			assertEquals("two", bob.texts.poll(60, TimeUnit.SECONDS));
			assertEquals("three", bob.texts.poll(20, TimeUnit.SECONDS));
			await("nothing waits", () -> alice.contact(bob).queued() == 0);
			assertNull("and only once", bob.texts.poll(1, TimeUnit.SECONDS));
		}
	}

	/** As when both call at once and one of the two connections is dropped just after the first text left on it */
	@Test(timeout = 120000)
	public void aTextSentBeforeTheContactSaidItsVersionIsNotLost() throws Exception {
		try (Line line = new Line(alice.manager.listenPort())) {
			connectThrough(line);
			alice.manager.disconnect(alice.contact(bob));
			await("apart", () -> !alice.online(bob) && !bob.online(alice));
			alice.whenOnline = c -> {
				line.deafDown = true;
				alice.manager.send(c, "first words");
				try {
					Thread.sleep(300);
					line.cut();
				} catch (IOException | InterruptedException e) {
					throw new IllegalStateException(e);
				}
				line.deafDown = false;
			};
			bob.manager.setAddresses(bob.contact(alice), Arrays.asList(LOCAL + ":" + line.door.getLocalPort()), ""); // not the direct one
			bob.manager.connectNow(bob.contact(alice));
			await("cut and called again", () -> {
				bob.manager.connectNow(bob.contact(alice)); // does nothing while connected
				return !bob.texts.isEmpty();
			});
			assertEquals("first words", bob.texts.poll(60, TimeUnit.SECONDS));
			assertNull("and only once", bob.texts.poll(1, TimeUnit.SECONDS));
			await("nothing waits", () -> alice.contact(bob).queued() == 0);
		}
	}

	@Test(timeout = 120000)
	public void aTextThatArrivedIsNotRepeatedWhenOnlyTheConfirmationWasLost() throws Exception {
		try (Line line = new Line(alice.manager.listenPort())) {
			connectThrough(line);
			line.deafUp = true;
			alice.manager.send(alice.contact(bob), "just once");
			assertEquals("just once", bob.texts.poll(20, TimeUnit.SECONDS));
			line.cut();
			line.deafUp = false;
			await("apart", () -> !alice.online(bob) || alice.contact(bob).queued() == 0);
			await("together and settled", () -> alice.online(bob) && bob.online(alice) && alice.contact(bob).queued() == 0);
			alice.manager.send(alice.contact(bob), "next");
			assertEquals("next", bob.texts.poll(20, TimeUnit.SECONDS));
		}
	}

	@Test(timeout = 120000)
	public void whatWasInDoubtSurvivesClosingScreepT() throws Exception {
		try (Line line = new Line(alice.manager.listenPort())) {
			connectThrough(line);
			line.deafDown = true;
			alice.manager.send(alice.contact(bob), "do not lose me");
			alice.restart();
			assertEquals("do not lose me", bob.texts.poll(60, TimeUnit.SECONDS));
			assertNull(bob.texts.poll(1, TimeUnit.SECONDS));
		}
	}

	@Test(timeout = 180000)
	public void callingEachOtherAtTheSameMomentLeavesOneGoodConnection() throws Exception {
		alice.connect(bob);
		await("addresses on both sides", () -> !alice.contact(bob).addresses().isEmpty());
		for (int i = 0; i < 12; i++) {
			byte[] key = alice.contact(bob).latestKeyCopy();
			alice.manager.disconnect(alice.contact(bob));
			// they may call each other by themselves so soon that nobody sees them apart: then the key is another one
			await("apart", () -> !alice.online(bob) && !bob.online(alice) || !Arrays.equals(key, alice.contact(bob).latestKeyCopy()));
			alice.manager.connectNow(alice.contact(bob));
			bob.manager.connectNow(bob.contact(alice));
			await("together " + i, () -> alice.online(bob) && bob.online(alice));
			alice.manager.send(alice.contact(bob), "a" + i);
			bob.manager.send(bob.contact(alice), "b" + i);
			assertEquals("a" + i, bob.texts.poll(40, TimeUnit.SECONDS));
			assertEquals("b" + i, alice.texts.poll(40, TimeUnit.SECONDS));
		}
		assertNull(alice.texts.poll(500, TimeUnit.MILLISECONDS));
		await("same key", () -> alice.online(bob) && Arrays.equals(alice.contact(bob).latestKeyCopy(), bob.contact(alice).latestKeyCopy()));
	}

	@Test(timeout = 120000)
	public void aLostConfirmationOfTheKeyDoesNotLockAnybodyOut() throws Exception {
		alice.connect(bob);
		await("addresses", () -> !alice.contact(bob).addresses().isEmpty());
		LinkContact b = alice.contact(bob);
		alice.manager.disconnect(b);
		await("apart", () -> !alice.online(bob) && !bob.online(alice));
		synchronized (b) { // Alice went one key ahead, Bob never heard: now it is Alice who calls
			b.previousKey = b.latestKey;
			b.latestKey = new byte[32];
		}
		alice.manager.connectNow(b);
		await("connected with the key before", () -> alice.online(bob) && bob.online(alice));
	}

	@Test(timeout = 120000)
	public void untilTheOtherAcceptsTheContactIsNotOnlineAndANoLeavesNothing() throws Exception {
		alice.answer = LinkTestPeer.Answer.LATER;
		LinkContact c = bob.manager.acceptInvite(alice.invite());
		await("alice is asked", () -> alice.asked != null);
		Thread.sleep(300);
		assertEquals("not yet", LinkContact.State.CONNECTING, c.state());
		assertFalse("so nothing is said to have left", bob.manager.send(c, "too early"));
		alice.asked.reject();
		await("bob is told", () -> bob.notices.contains(LinkSessionManager.NOTICE_NOT_ACCEPTED));
		assertEquals(0, bob.manager.contacts().size());
		assertEquals(0, alice.manager.contacts().size());
		assertTrue(alice.texts.isEmpty());
	}

	@Test(timeout = 120000)
	public void whatIsWrittenWhileWaitingToBeAcceptedArrivesAfter() throws Exception {
		alice.answer = LinkTestPeer.Answer.LATER;
		LinkContact c = bob.manager.acceptInvite(alice.invite());
		await("alice is asked", () -> alice.asked != null);
		bob.manager.send(c, "hello");
		alice.asked.accept("Bob");
		assertEquals("hello", alice.texts.poll(20, TimeUnit.SECONDS));
	}

	@Test(timeout = 120000)
	public void aDeletedContactIsAStrangerAgain() throws Exception {
		alice.connect(bob);
		alice.manager.remove(alice.contact(bob));
		await("bob sees it end", () -> !bob.online(alice));
		bob.manager.connectNow(bob.contact(alice));
		Thread.sleep(2000);
		assertEquals("calling does not bring it back", 0, alice.manager.contacts().size());
		alice.restart();
		assertEquals(0, alice.manager.contacts().size());
		alice.requests.clear();
		bob.manager.acceptInvite(alice.invite());
		await("asked like the first time", () -> alice.requests.size() == 1 && alice.online(bob));
	}

	@Test(timeout = 120000)
	public void aNewAddressOfThisPcIsNoticedOnce() throws Exception {
		alice.moves.clear();
		alice.manager.noteOwnAddress("5.6.7.8", true);
		assertTrue("the first one is only remembered", alice.moves.isEmpty());
		alice.manager.noteOwnAddress("192.168.1.4", true); // not a public one
		alice.manager.noteOwnAddress("2001:db8::1", true);
		alice.manager.noteOwnAddress("", true);
		alice.manager.noteOwnAddress(null, true);
		alice.restart();
		alice.moves.clear();
		alice.manager.noteOwnAddress("5.6.7.8", true);
		assertTrue(alice.moves.isEmpty());
		alice.manager.noteOwnAddress("5.6.7.9", true);
		alice.manager.noteOwnAddress("5.6.7.9", true);
		assertEquals(Arrays.asList("5.6.7.8>5.6.7.9 true"), alice.moves);
	}

	@Test(timeout = 120000)
	public void lastSeenAndUnreadAreKept() throws Exception {
		long before = System.currentTimeMillis();
		alice.connect(bob);
		alice.manager.setUnread(alice.contact(bob), 3);
		bob.close();
		await("offline", () -> !alice.online(bob));
		long seen = alice.contact(bob).lastSeen();
		assertTrue(seen >= before && seen <= System.currentTimeMillis());
		alice.restart();
		assertEquals(seen, alice.contact(bob).lastSeen());
		assertEquals(3, alice.contact(bob).unread());
		bob.open();
	}

	@Test(timeout = 120000)
	public void aClosedManagerDoesNotWriteOverTheNextOne() throws Exception {
		alice.connect(bob);
		LinkSessionManager old = alice.manager;
		LinkContact stale = alice.contact(bob);
		alice.restart();
		alice.manager.rename(alice.contact(bob), "New name");
		byte[] now = Files.readAllBytes(new File(alice.dir, "link_chat.state").toPath());
		old.rename(stale, "Old name");
		old.setVerified(stale, true);
		assertArrayEquals(now, Files.readAllBytes(new File(alice.dir, "link_chat.state").toPath()));
	}

	@Test
	public void newAddressesGoFirstAndTypedNamesStay() {
		assertEquals(Arrays.asList("9.9.9.9:1", "home.example:2", "1.1.1.1:1"),
				LinkSessionManager.merge(Arrays.asList("9.9.9.9:1"), Arrays.asList("home.example:2", "1.1.1.1:1")));
		List<String> many = LinkSessionManager.merge(Arrays.asList("9.9.9.9:1"),
				Arrays.asList("1.1.1.1:1", "2.2.2.2:1", "3.3.3.3:1", "4.4.4.4:1", "5.5.5.5:1", "home.example:2"));
		assertEquals(6, many.size());
		assertEquals("9.9.9.9:1", many.get(0));
		assertTrue(many.contains("home.example:2"));
		assertEquals("[2001:db8::1]:5", LinkNet.join("2001:db8::1%eth0", 5));
		assertTrue(LinkNet.isLiteral("10.0.0.1") && LinkNet.isLiteral("fe80::1"));
		assertFalse(LinkNet.isLiteral("home.example") || LinkNet.isPublicV4("10.0.0.1") || LinkNet.isPublicV4("x"));
	}
}
