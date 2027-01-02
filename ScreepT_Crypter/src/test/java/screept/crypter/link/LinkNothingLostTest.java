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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.After;
import org.junit.Test;

/** What was written arrives: also when it was a lot, when ScreepT is killed, when a line dies without saying it. Only on 127.0.0.1. */
public class LinkNothingLostTest {

	private final List<LinkTestPeer> peers = new ArrayList<LinkTestPeer>();

	private LinkTestPeer peer(String name) throws Exception {
		LinkTestPeer p = new LinkTestPeer(name);
		p.manager.setServerAllowed(false);
		peers.add(p);
		return p;
	}

	@After
	public void close() {
		for (LinkTestPeer p : peers) {
			p.dispose();
		}
	}

	@Test(timeout = 120000)
	public void manyTextsForSomebodyAwaySurviveTheEndOfScreepT() throws Exception {
		LinkTestPeer a = peer("a");
		LinkTestPeer b = peer("b");
		a.connect(b);
		int portOfA = a.manager.listenPort();
		int portOfB = b.manager.listenPort();
		b.close();
		LinkTestPeer.await("b gone", () -> !a.online(b));
		List<String> written = new ArrayList<String>();
		for (int i = 0; i < 230; i++) {
			written.add("text " + i);
			a.manager.send(a.contact(b), "text " + i);
		}
		a.close();
		a.open(portOfA);
		assertEquals(230, a.contact(b).queued());
		b.open(portOfB);
		LinkTestPeer.await("all of them", () -> b.texts.size() >= 230);
		assertEquals(written, new ArrayList<String>(b.texts));
	}

	@Test(timeout = 90000)
	public void aTextThatLeftAndWasNotConfirmedIsOnTheDisk() throws Exception {
		LinkTestPeer a = peer("a");
		LinkTestPeer b = peer("b");
		a.connect(b);
		CountDownLatch read = new CountDownLatch(1);
		java.util.concurrent.locks.ReentrantLock arriving = b.contact(a).arriving;
		Thread busy = new Thread(() -> {
			arriving.lock(); // b gets nothing more out of the line
			try {
				read.await();
			} catch (InterruptedException e) {
				// the test is over
			} finally {
				arriving.unlock();
			}
		});
		busy.start();
		File copy = Files.createTempDirectory("killed").toFile();
		try {
			while (busy.getState() != Thread.State.WAITING) {
				Thread.sleep(10);
			}
			assertTrue(a.manager.send(a.contact(b), "one"));
			assertTrue(a.manager.send(a.contact(b), "two"));
			File state = new File(copy, "link_chat.state");
			LinkTestPeer.await("both on the disk", 10, () -> { // as it is there when ScreepT is killed now
				Files.copy(new File(a.dir, "link_chat.state").toPath(), state.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
				return new LinkStore(state, a.id).load().contacts.get(0).queuedTexts().equals(Arrays.asList("one", "two"));
			});
			read.countDown();
			LinkTestPeer.await("nothing kept once it is confirmed", 10, () -> new LinkStore(new File(a.dir, "link_chat.state"), a.id).load().contacts.get(0).queued() == 0);
			assertEquals(Arrays.asList("one", "two"), new ArrayList<String>(b.texts));
		} finally {
			read.countDown();
			busy.join();
			for (File f : copy.listFiles()) {
				f.delete();
			}
			copy.delete();
		}
	}

	/** Two lines one after the other, while the one before is still ending: what left on it goes first, not after what was written later */
	@Test(timeout = 60000)
	public void theOrderHoldsWhenALineIsReplacedTwice() throws Exception {
		LinkTestPeer a = peer("a");
		LinkTestPeer b = peer("b");
		a.connect(b);
		LinkContact friend = a.contact(b);
		Object first = line(a, friend);
		Object ending = field(first, "sendLock").get(first);
		b.manager.stopTaking(); // as a window that closes: what comes now is not confirmed
		assertTrue(a.manager.send(friend, "one"));
		assertTrue(a.manager.send(friend, "two"));
		CountDownLatch held = new CountDownLatch(1);
		CountDownLatch end = new CountDownLatch(1);
		Thread busy = new Thread(() -> {
			synchronized (ending) { // the line falls, and cannot end yet
				try {
					b.close();
					LinkTestPeer.await("the line fell", () -> (Boolean) field(first, "closing").get(first));
					a.manager.send(friend, "three"); // it waits
					held.countDown();
					end.await(20, TimeUnit.SECONDS);
				} catch (Exception e) {
					// the texts show it
				}
			}
		});
		busy.start();
		assertTrue(held.await(20, TimeUnit.SECONDS));
		for (int i = 0; i < 2; i++) { // the second line takes the place of the first, which waits for the end of the old one
			if (i > 0) {
				b.close();
			}
			b.open();
			Object before = line(a, friend);
			b.manager.connectNow(b.contact(a));
			LinkTestPeer.await("another line", () -> line(a, friend) != before);
		}
		Thread.sleep(1500); // what should not leave yet has the time to do it
		end.countDown();
		a.manager.send(friend, "four");
		LinkTestPeer.await("all of them", () -> b.texts.size() >= 4);
		assertEquals(Arrays.asList("one", "two", "three", "four"), new ArrayList<String>(b.texts));
		busy.join();
	}

	/** The line that lasts is the one that is looked at for what is not confirmed: also when the one it replaced ends after */
	@Test(timeout = 90000)
	public void whatLeftOnTheLastLineIsSavedAlsoWhenTheOneBeforeEndsLate() throws Exception {
		LinkTestPeer a = peer("a");
		LinkTestPeer b = peer("b");
		a.connect(b);
		LinkContact friend = a.contact(b);
		for (int round = 0; round < 8; round++) { // which of the two wakes first is chance
			Object first = line(a, friend);
			Object ending = field(first, "sendLock").get(first);
			synchronized (ending) {
				b.close();
				for (int i = 0; i < 2; i++) {
					if (i > 0) {
						b.close();
					}
					b.open();
					Object before = line(a, friend);
					b.manager.connectNow(b.contact(a));
					LinkTestPeer.await("another line", () -> line(a, friend) != before);
					Thread.sleep(150);
				}
			}
			LinkTestPeer.await("online", () -> a.online(b) && b.online(a));
			Thread.sleep(300);
			Object now = line(a, friend);
			assertSame("round " + round, field(now, "unacked").get(now), friend.onLine);
		}
	}

	private static Object line(LinkTestPeer p, LinkContact contact) throws Exception {
		return ((java.util.Map<?, ?>) field(p.manager, "sessions").get(p.manager)).get(contact.id());
	}

	@Test
	public void whatTheContactHasToBeToldIsNotForgotten() {
		LinkContact c = new LinkContact("x", new byte[32], null);
		List<String> ids = new ArrayList<String>();
		for (int i = 0; i < 1500; i++) { // many letters, all in one look
			String id = new LinkContact.Sent("x").id;
			ids.add(id);
			assertTrue(c.firstTime(id));
			c.owe(id);
		}
		assertEquals(ids, c.owed());
		for (String id : ids) {
			assertFalse("the same text on the line: not shown again", c.firstTime(id));
		}
		c.paid(ids);
		for (int i = 0; i < 2000; i++) {
			c.firstTime(new LinkContact.Sent("x").id);
			c.stored(c.fresh());
		}
		assertTrue("later they go", c.seen.size() <= 400);
	}

	/** ScreepT dies after a text was marked as arrived and before it was handed over: what is on the disk must let it come again */
	@Test(timeout = 60000)
	public void aTextThatWasNotHandedOverIsNotOnTheDiskAsArrived() throws Exception {
		LinkTestPeer writer = new LinkTestPeer("writer");
		LinkTestPeer reader = new LinkTestPeer("reader");
		File state = new File(reader.dir, "link_chat.state");
		File then = new File(Files.createTempDirectory("died").toFile(), "link_chat.state");
		try {
			writer.connect(reader);
			reader.beforeText = () -> {
				reader.manager.persist();
				try {
					Files.copy(state.toPath(), then.toPath());
				} catch (IOException e) {
					throw new IllegalStateException(e);
				}
			};
			assertTrue(writer.manager.send(writer.contact(reader), "half way"));
			assertEquals("half way", reader.texts.poll(20, TimeUnit.SECONDS));
			LinkTestPeer.await("confirmed", () -> writer.contact(reader).nothingToSay());
			writer.close();
			reader.close();
			LinkSessionManager again = new LinkSessionManager(reader.id, then, LinkTestPeer.LOCAL, 0, new LinkSessionManager.Events() {
			});
			try {
				LinkContact c = again.contacts().get(0);
				assertTrue("would be refused when it comes again", c.seen.isEmpty());
				assertEquals("would be confirmed to who wrote it", 0, c.came.stored);
			} finally {
				again.close();
			}
			reader.open();
			assertEquals("after the save it is remembered", 1, reader.contact(writer).seen.size());
		} finally {
			writer.dispose();
			reader.dispose();
		}
	}

	/** While the disk refuses, many texts make one try every few seconds, not one each */
	@Test(timeout = 90000)
	public void aDiskThatRefusesIsTriedAgainByOneTimerForTheWholeChat() throws Exception {
		LinkTestPeer writer = new LinkTestPeer("writer");
		LinkTestPeer reader = new LinkTestPeer("reader");
		try {
			writer.connect(reader);
			Thread.sleep(500);
			reader.diskFull = true;
			for (int i = 0; i < 40; i++) {
				assertTrue(writer.manager.send(writer.contact(reader), "t" + i));
				Thread.sleep(20);
			}
			for (int i = 0; i < 40; i++) {
				assertEquals("t" + i, reader.texts.poll(20, TimeUnit.SECONDS));
			}
			reader.saves.set(0);
			Thread.sleep(11000);
			int tries = reader.saves.get();
			assertTrue("tries in 11 s: " + tries, tries >= 1 && tries <= 4);
			reader.diskFull = false;
			LinkTestPeer.await("all confirmed", () -> writer.contact(reader).nothingToSay());
			assertEquals(null, reader.texts.poll(1, TimeUnit.SECONDS));
		} finally {
			writer.dispose();
			reader.dispose();
		}
	}

	/** A second line of the same contact, while the first is still saving: it must not say "arrived" for a save that then goes wrong */
	@Test(timeout = 60000)
	public void aSecondLineWaitsForTheSaveOfTheFirst() throws Exception {
		LinkTestPeer writer = new LinkTestPeer("writer");
		LinkTestPeer reader = new LinkTestPeer("reader");
		java.util.concurrent.ExecutorService lines = java.util.concurrent.Executors.newFixedThreadPool(2);
		try {
			writer.connect(reader);
			LinkContact c = reader.contact(writer);
			java.lang.reflect.Method stored = LinkSessionManager.class.getDeclaredMethod("stored", LinkContact.class);
			stored.setAccessible(true);
			CountDownLatch saving = new CountDownLatch(1);
			CountDownLatch end = new CountDownLatch(1);
			reader.duringSave = () -> {
				saving.countDown();
				try {
					end.await(20, TimeUnit.SECONDS);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			};
			reader.diskFull = true;
			c.unstored = true;
			java.util.concurrent.Future<Object> first = lines.submit(() -> stored.invoke(reader.manager, c));
			assertTrue(saving.await(10, TimeUnit.SECONDS));
			java.util.concurrent.Future<Object> second = lines.submit(() -> stored.invoke(reader.manager, c));
			try {
				fail("the second line did not wait, and said " + second.get(1, TimeUnit.SECONDS));
			} catch (java.util.concurrent.TimeoutException e) {
				// it waits
			}
			end.countDown();
			assertEquals(false, first.get(20, TimeUnit.SECONDS));
			assertEquals(false, second.get(20, TimeUnit.SECONDS));
			reader.duringSave = null;
			reader.diskFull = false;
			assertEquals(true, stored.invoke(reader.manager, c));
		} finally {
			reader.duringSave = null;
			lines.shutdownNow();
			writer.dispose();
			reader.dispose();
		}
	}

	/** As the first texts of a line of a chat that is only direct: they can leave before the other side says that it knows the ids */
	private static void withoutIds(LinkTestPeer peer) throws Exception {
		java.lang.reflect.Field sessions = LinkSessionManager.class.getDeclaredField("sessions");
		sessions.setAccessible(true);
		for (Object session : ((java.util.Map<?, ?>) sessions.get(peer.manager)).values()) {
			java.lang.reflect.Field letters = session.getClass().getDeclaredField("letters");
			letters.setAccessible(true);
			letters.set(session, false);
		}
	}

	/** Both call at the same time, or the line changes: the old one is still handing over a text while the new one says what arrived */
	@Test(timeout = 60000)
	public void aTextHandedOverWhileTheLineIsReplacedComesOnce() throws Exception {
		LinkTestPeer writer = new LinkTestPeer("writer");
		LinkTestPeer reader = new LinkTestPeer("reader");
		try {
			writer.connect(reader);
			CountDownLatch handing = new CountDownLatch(1);
			CountDownLatch end = new CountDownLatch(1);
			reader.beforeText = () -> {
				handing.countDown();
				try {
					end.await(20, TimeUnit.SECONDS);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			};
			withoutIds(writer);
			writer.manager.send(writer.contact(reader), "once");
			assertTrue(handing.await(10, TimeUnit.SECONDS));
			writer.manager.disconnect(writer.contact(reader));
			LinkTestPeer.await("hung up", () -> !writer.online(reader)); // a call before that is not made
			writer.manager.connectNow(writer.contact(reader));
			Thread.sleep(1500); // the new line is there, and would have said how much arrived
			reader.beforeText = null;
			end.countDown();
			LinkTestPeer.await("online again", () -> writer.online(reader) && reader.online(writer));
			writer.manager.send(writer.contact(reader), "after");
			LinkTestPeer.await("after", () -> reader.texts.contains("after"));
			assertEquals(java.util.Arrays.asList("once", "after"), new java.util.ArrayList<String>(reader.texts));
		} finally {
			reader.beforeText = null;
			writer.dispose();
			reader.dispose();
		}
	}

	/** The app that reads is stuck, the line changes and both call at once: the chat comes up all the same, and nothing is lost */
	@Test(timeout = 90000)
	public void anAppThatIsStuckDoesNotKeepTheNewLineDown() throws Exception {
		LinkTestPeer writer = new LinkTestPeer("writer");
		LinkTestPeer reader = new LinkTestPeer("reader");
		CountDownLatch end = new CountDownLatch(1);
		try {
			writer.connect(reader);
			CountDownLatch handing = new CountDownLatch(1);
			reader.beforeText = () -> {
				handing.countDown();
				try {
					end.await(60, TimeUnit.SECONDS);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			};
			withoutIds(writer);
			writer.manager.send(writer.contact(reader), "once");
			assertTrue(handing.await(10, TimeUnit.SECONDS));
			writer.manager.disconnect(writer.contact(reader));
			reader.manager.disconnect(reader.contact(writer));
			LinkTestPeer.await("hung up", () -> !writer.online(reader)); // a call before that is not made
			Thread other = new Thread(() -> reader.manager.connectNow(reader.contact(writer)));
			other.start();
			writer.manager.connectNow(writer.contact(reader));
			other.join();
			reader.manager.send(reader.contact(writer), "I can write");
			LinkTestPeer.await("the line works while the app is stuck", 30, () -> writer.texts.contains("I can write"));
			assertTrue("still stuck", end.getCount() == 1 && reader.texts.isEmpty());
			reader.beforeText = null;
			end.countDown();
			writer.manager.send(writer.contact(reader), "after");
			LinkTestPeer.await("after", 30, () -> reader.texts.contains("after"));
			java.util.List<String> got = new java.util.ArrayList<String>(new java.util.LinkedHashSet<String>(reader.texts));
			assertEquals("twice is allowed here, lost is not", java.util.Arrays.asList("once", "after"), got);
		} finally {
			reader.beforeText = null;
			end.countDown();
			writer.dispose();
			reader.dispose();
		}
	}

	/** A save ends while the line is being replaced, and does not see the texts of the old one: the new line must not say that they never came */
	@Test(timeout = 60000)
	public void textsSavedWhileTheLineIsReplacedComeOnce() throws Exception {
		LinkTestPeer writer = new LinkTestPeer("writer");
		LinkTestPeer reader = new LinkTestPeer("reader");
		try {
			writer.connect(reader);
			reader.diskFull = true;
			withoutIds(writer);
			java.util.List<String> sent = new java.util.ArrayList<String>();
			for (int i = 0; i < 20; i++) {
				sent.add("text" + i);
				writer.manager.send(writer.contact(reader), "text" + i);
			}
			LinkTestPeer.await("all here, none confirmed", () -> reader.texts.size() == 20);
			Thread.sleep(500);
			reader.contact(writer).unstored = false; // what that save leaves behind
			reader.diskFull = false;
			writer.manager.disconnect(writer.contact(reader));
			LinkTestPeer.await("hung up", () -> !writer.online(reader) && !reader.online(writer));
			writer.manager.connectNow(writer.contact(reader));
			LinkTestPeer.await("online again", () -> writer.online(reader) && reader.online(writer));
			sent.add("after");
			writer.manager.send(writer.contact(reader), "after");
			LinkTestPeer.await("after", () -> reader.texts.contains("after"));
			assertEquals(sent, new java.util.ArrayList<String>(reader.texts));
		} finally {
			writer.dispose();
			reader.dispose();
		}
	}

	/** Some network disks refuse every sync: the chat is saved all the same. A sync that fails only for our file is a write that went wrong */
	@Test
	public void aDiskThatCannotSyncIsNotAWriteThatFailed() throws Exception {
		File dir = Files.createTempDirectory("sync").toFile();
		File file = new File(dir, "file");
		LinkStore.Sync real = LinkStore.sync;
		try (java.io.FileOutputStream out = new java.io.FileOutputStream(file)) {
			java.io.FileDescriptor ours = out.getFD();
			LinkStore.sync(ours, dir);
			LinkStore.sync = f -> {
				throw new java.io.SyncFailedException("never here");
			};
			LinkStore.sync(ours, dir);
			assertEquals("the probe is gone", 1, dir.list().length);
			java.io.SyncFailedException late = new java.io.SyncFailedException("disk full");
			LinkStore.sync = f -> {
				if (f == ours) {
					throw late;
				}
			};
			assertEquals(late, failure(ours, dir));
			assertEquals("the probe is gone", 1, dir.list().length);
			LinkStore.sync = f -> {
				throw late;
			};
			assertEquals("no probe can be made", late, failure(ours, new File(dir, "missing")));
			java.io.IOException other = new java.io.IOException("broken");
			LinkStore.sync = f -> {
				throw other;
			};
			assertEquals("any other error is an error", other, failure(ours, dir));
		} finally {
			LinkStore.sync = real;
			file.delete();
			dir.delete();
		}
	}

	private static Exception failure(java.io.FileDescriptor file, File dir) {
		try {
			LinkStore.sync(file, dir);
			return null;
		} catch (java.io.IOException e) {
			return e;
		}
	}

	/** The end of ScreepT saves what came last: it is not shown again the next time, if who wrote it was not told */
	@Test(timeout = 60000)
	public void whatWasSavedWhileClosingDoesNotComeTwice() throws Exception {
		LinkTestPeer writer = new LinkTestPeer("writer");
		LinkTestPeer reader = new LinkTestPeer("reader");
		try {
			writer.connect(reader);
			reader.diskFull = true; // as when the window has no time to answer
			assertTrue(writer.manager.send(writer.contact(reader), "only once"));
			assertEquals("only once", reader.texts.poll(20, TimeUnit.SECONDS));
			Thread.sleep(500);
			reader.manager.stopTaking();
			reader.diskFull = false;
			reader.restart();
			assertEquals("remembered as shown", 1, reader.contact(writer).seenAndStored().size());
			LinkTestPeer.await("confirmed", () -> writer.online(reader) && writer.contact(reader).nothingToSay());
			assertEquals(null, reader.texts.poll(2, TimeUnit.SECONDS));
		} finally {
			writer.dispose();
			reader.dispose();
		}
	}

	/** A text is confirmed only when who received it has it on the disk: until then it comes again, also to a ScreepT opened anew */
	@Test(timeout = 90000)
	public void aTextThatCouldNotBeSavedIsNotConfirmed() throws Exception {
		LinkTestPeer writer = new LinkTestPeer("writer");
		LinkTestPeer reader = new LinkTestPeer("reader");
		try {
			writer.connect(reader);
			reader.diskFull = true;
			assertTrue(writer.manager.send(writer.contact(reader), "keep me"));
			assertEquals("keep me", reader.texts.poll(20, TimeUnit.SECONDS));
			Thread.sleep(3000);
			assertFalse("confirmed without being on the disk", writer.contact(reader).nothingToSay());
			reader.restart();
			assertEquals("it did not come again", "keep me", reader.texts.poll(40, TimeUnit.SECONDS));
			assertFalse(writer.contact(reader).nothingToSay());
			reader.diskFull = false;
			LinkTestPeer.await("confirmed once it is on the disk", () -> writer.contact(reader).nothingToSay());
			assertEquals("only once in the same ScreepT", null, reader.texts.poll(2, TimeUnit.SECONDS));
		} finally {
			writer.dispose();
			reader.dispose();
		}
	}

	/** An antivirus or a backup holds the file for a moment: on Windows it cannot be replaced meanwhile */
	@Test(timeout = 60000)
	public void aFileHeldForAMomentDoesNotStopTheSaving() throws Exception {
		LinkTestPeer a = peer("a");
		LinkTestPeer b = peer("b");
		a.connect(b);
		b.close();
		LinkTestPeer.await("b gone", () -> !a.online(b));
		a.problems.clear();
		java.io.FileInputStream held = new java.io.FileInputStream(new File(a.dir, "link_chat.state"));
		Thread letsGo = new Thread(() -> {
			try {
				Thread.sleep(300);
			} catch (InterruptedException e) {
				// now
			}
			Line.close(held);
		});
		letsGo.start();
		a.manager.send(a.contact(b), "kept");
		letsGo.join();
		assertEquals("[]", a.problems.toString());
		assertEquals(Arrays.asList("kept"), new LinkStore(new File(a.dir, "link_chat.state"), a.id).load().contacts.get(0).queuedTexts());
	}

	/** An antivirus looks at the file while ScreepT starts: the groups are not gone for this */
	@Test(timeout = 60000)
	public void aGroupFileThatCannotBeReadForAMomentIsNotPutAside() throws Exception {
		LinkTestPeer a = peer("a");
		String id = a.groups().create("Trip", "Me");
		a.close();
		File file = null;
		for (File f : a.dir.listFiles()) {
			if (f.getName().contains("group")) {
				file = f;
			}
		}
		java.io.RandomAccessFile held = new java.io.RandomAccessFile(file, "rw");
		java.nio.channels.FileLock lock = held.getChannel().lock(); // on Windows nobody else can read it
		Thread letsGo = new Thread(() -> {
			try {
				Thread.sleep(300);
				lock.release();
			} catch (InterruptedException | java.io.IOException e) {
				// now
			}
			Line.close(held);
		});
		letsGo.start();
		a.open();
		letsGo.join();
		assertEquals("[]", a.problems.toString());
		assertEquals(Arrays.asList(id), a.groups().ids());
	}

	/** ScreepT is closing and has already written the chat: what comes now must come again, so it cannot be confirmed */
	@Test(timeout = 90000)
	public void whatComesWhileScreepTClosesStaysWithWhoSentIt() throws Exception {
		LinkTestPeer a = peer("a");
		LinkTestPeer b = peer("b");
		a.connect(b);
		a.manager.send(a.contact(b), "before");
		LinkTestPeer.await("before", () -> b.texts.contains("before"));
		b.manager.stopTaking();
		a.manager.send(a.contact(b), "during");
		try {
			a.manager.sendFile(a.contact(b), "during.bin", new byte[1000], null);
			fail("nobody took it");
		} catch (IOException e) {
			assertEquals(LinkFiles.ERR_INTERRUPTED, e.getMessage());
		}
		assertEquals("[before]", b.texts.toString());
		int portOfB = b.manager.listenPort();
		b.close();
		b.open(portOfB);
		b.manager.setServerAllowed(false);
		LinkTestPeer.await("the next time", () -> b.texts.contains("during"));
		assertEquals("[before, during]", b.texts.toString());
	}

	/** The same with what waits at a server: it is not told to delete what nobody has kept */
	@Test(timeout = 90000)
	public void aLetterThatComesWhileScreepTClosesStaysAtTheServer() throws Exception {
		LinkTestPeer a = peer("a");
		LinkTestPeer b = peer("b");
		a.connect(b);
		LinkContact friend = a.contact(b);
		friend.setViaServer(true);
		byte[] secret = friend.nextMailIn();
		List<String> asked = new java.util.concurrent.CopyOnWriteArrayList<String>();
		byte[] letter = LinkLetter.seal(secret, LinkLetter.TEXTS, System.currentTimeMillis(), LinkLetter.texts(Arrays.asList(new LinkLetter.Note(new LinkContact.Sent("hello").id, System.currentTimeMillis(), "hello"))));
		com.sun.net.httpserver.HttpServer server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress(InetAddress.getByName(LinkTestPeer.LOCAL), 0), 0);
		server.createContext("/", x -> {
			java.io.ByteArrayOutputStream body = new java.io.ByteArrayOutputStream();
			int c;
			while ((c = x.getRequestBody().read()) >= 0) {
				body.write(c);
			}
			String answer = "{\"ok\":true}";
			if (x.getRequestURI().getPath().endsWith("/mail")) {
				asked.add(body.toString("US-ASCII"));
				a.manager.stopTaking(); // the answer is on its way, and ScreepT begins to close
				answer = "{\"items\":[{\"box\":0,\"id\":7,\"blob\":\"" + java.util.Base64.getEncoder().encodeToString(letter) + "\"}],\"more\":false}";
			}
			byte[] out = answer.getBytes("US-ASCII");
			x.sendResponseHeaders(200, out.length);
			x.getResponseBody().write(out);
			x.close();
		});
		server.start();
		try {
			a.manager.setServerAllowed(true);
			a.manager.saveServerSettings("http://127.0.0.1:" + server.getAddress().getPort() + "/v1", "", "", false);
			((LinkMail) field(a.manager, "mail").get(a.manager)).fetch();
			assertFalse(asked.isEmpty());
			for (String question : asked) {
				assertFalse("read, so it can be deleted: " + question, question.contains(":7"));
			}
			assertEquals("[]", a.texts.toString());
		} finally {
			server.stop(0);
		}
	}

	@Test(timeout = 90000)
	public void whoTakesAwayNameAndPictureIsNotShownWithTheOldOnes() throws Exception {
		LinkTestPeer a = peer("a");
		LinkTestPeer b = peer("b");
		a.connect(b);
		a.manager.setProfile("Anna", new byte[] { 1, 2, 3 });
		LinkTestPeer.await("name and picture", () -> b.contact(a).avatar() != null && "Anna".equals(b.contact(a).announcedName()));
		a.manager.setProfile("", null);
		LinkTestPeer.await("gone at once", 10, () -> b.contact(a).avatar() == null && b.contact(a).announcedName().isEmpty());
		a.manager.setProfile("Anna", new byte[] { 1, 2, 3 });
		LinkTestPeer.await("there again", () -> b.contact(a).avatar() != null);
		int portOfB = b.manager.listenPort();
		b.close();
		LinkTestPeer.await("b gone", () -> !a.online(b));
		a.manager.setProfile("", null);
		b.open(portOfB);
		b.manager.setServerAllowed(false);
		LinkTestPeer.await("gone at the next meeting", 30, () -> b.contact(a).avatar() == null && b.contact(a).announcedName().isEmpty());
	}

	@Test
	public void aNameIsNotCutInTheMiddleOfACharacter() throws Exception {
		for (int before = 0; before < 130; before++) {
			StringBuilder sb = new StringBuilder();
			for (int i = 0; i < before; i++) {
				sb.append('a');
			}
			for (int i = 0; i < 130; i++) {
				sb.append("\ud83d\ude00");
			}
			for (String cut : new String[] { LinkSessionManager.cleanName(sb.toString()), LinkFiles.safeName(sb.toString()), LinkFiles.safeName(sb + ".txt"),
					screept.crypter.group.ShownName.of(sb.toString()) }) {
				assertEquals("whole characters after " + before, cut, new String(cut.getBytes("UTF-8"), "UTF-8"));
			}
		}
		assertEquals("_COM7.txt", LinkFiles.safeName("COM7.txt"));
		assertEquals("_lpt9", LinkFiles.safeName("lpt9"));
		assertEquals("COM10.txt", LinkFiles.safeName("COM10.txt"));
	}

	static java.lang.reflect.Field field(Object of, String name) throws Exception {
		java.lang.reflect.Field f = of.getClass().getDeclaredField(name);
		f.setAccessible(true);
		return f;
	}

	static java.util.Map<?, ?> sessions(LinkTestPeer p) throws Exception {
		return (java.util.Map<?, ?>) field(p.manager, "sessions").get(p.manager);
	}

	/** A line that takes nothing more keeps who writes on it waiting: with many of them ScreepT must close all the same */
	@Test(timeout = 120000)
	public void manyDeadLinesDoNotKeepScreepTOpen() throws Exception {
		LinkTestPeer a = peer("a");
		for (int i = 0; i < 4; i++) {
			a.connect(peer("b" + i));
		}
		CountDownLatch over = new CountDownLatch(1);
		CountDownLatch held = new CountDownLatch(4);
		for (Object session : new ArrayList<Object>(sessions(a).values())) {
			Object writing = field(session, "sendLock").get(session);
			Thread stuck = new Thread(() -> {
				synchronized (writing) {
					held.countDown();
					try {
						over.await();
					} catch (InterruptedException e) {
						// the test is over
					}
				}
			});
			stuck.setDaemon(true);
			stuck.start();
		}
		held.await();
		Thread closing = new Thread(a::close);
		closing.setDaemon(true);
		long from = System.currentTimeMillis();
		closing.start();
		closing.join(20000);
		long millis = System.currentTimeMillis() - from;
		boolean closed = !closing.isAlive();
		over.countDown();
		assertTrue("closed after " + millis, closed && millis < 10000);
	}

	/** The line takes it all and hands over only a part, then it ends */
	@Test(timeout = 90000)
	public void aFileWhoseEndWasLostIsNotSaidToBeSent() throws Exception {
		LinkTestPeer a = peer("a");
		LinkTestPeer b = peer("b");
		a.connect(b);
		try (Line line = new Line(b.manager.listenPort())) {
			a.manager.setAddresses(a.contact(b), Arrays.asList("127.0.0.1:" + line.door.getLocalPort()), "");
			b.manager.setAddresses(b.contact(a), new ArrayList<String>(), "");
			a.manager.disconnect(a.contact(b));
			LinkTestPeer.await("offline", () -> !a.online(b) && !b.online(a));
			a.manager.connectNow(a.contact(b));
			LinkTestPeer.await("online again", () -> a.online(b) && b.online(a));
			a.manager.sendFile(a.contact(b), "good.bin", new byte[100000], null);
			line.left = 50000;
			new Thread(() -> {
				try {
					Thread.sleep(1500);
				} catch (InterruptedException e) {
					// now
				}
				line.close();
			}).start();
			try {
				a.manager.sendFile(a.contact(b), "half.bin", new byte[100000], null);
				fail("half of it arrived");
			} catch (IOException e) {
				assertEquals(LinkFiles.ERR_INTERRUPTED, e.getMessage());
			}
		}
	}

	private static final class Line implements java.io.Closeable {
		final ServerSocket door = new ServerSocket(0, 5, InetAddress.getByName(LinkTestPeer.LOCAL));
		final List<Socket> open = new java.util.concurrent.CopyOnWriteArrayList<Socket>();
		/** How much still gets to the other end */
		volatile long left = Long.MAX_VALUE;

		Line(int port) throws IOException {
			Thread t = new Thread(() -> {
				try {
					while (true) {
						Socket in = door.accept();
						Socket out = new Socket(LinkTestPeer.LOCAL, port);
						open.addAll(Arrays.asList(in, out));
						pass(in, out, true);
						pass(out, in, false);
					}
				} catch (IOException e) {
					// closed
				}
			});
			t.setDaemon(true);
			t.start();
		}

		private void pass(Socket from, Socket to, boolean counted) {
			Thread t = new Thread(() -> {
				byte[] b = new byte[4096];
				int n;
				try {
					InputStream in = from.getInputStream();
					OutputStream out = to.getOutputStream();
					while ((n = in.read(b)) > 0) {
						if (!counted || (left -= n) > 0) {
							out.write(b, 0, n);
						}
					}
				} catch (IOException e) {
					// closed
				}
				close(from);
				close(to);
			});
			t.setDaemon(true);
			t.start();
		}

		private static void close(java.io.Closeable c) {
			try {
				c.close();
			} catch (IOException e) {
				// closed already
			}
		}

		@Override
		public void close() {
			close(door);
			for (Socket s : open) {
				close(s);
			}
		}
	}
}
