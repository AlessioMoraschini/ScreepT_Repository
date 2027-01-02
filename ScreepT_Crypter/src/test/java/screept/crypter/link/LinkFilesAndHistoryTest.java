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
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.Identity;

/** Files, "is typing" and the saved conversations of the chat. */
public class LinkFilesAndHistoryTest {

	private static final String LOCAL = "127.0.0.1";

	private static final class Recorder implements LinkSessionManager.Events {
		final BlockingQueue<Object[]> finished = new LinkedBlockingQueue<Object[]>();
		final BlockingQueue<Boolean> typing = new LinkedBlockingQueue<Boolean>();
		final BlockingQueue<String> texts = new LinkedBlockingQueue<String>();

		@Override
		public void messageReceived(LinkContact contact, String text, long timeMillis) {
			texts.add(text);
		}

		@Override
		public void typing(LinkContact contact, boolean isTyping) {
			typing.add(isTyping);
		}

		@Override
		public void fileFinished(LinkContact contact, int id, boolean incoming, String name, byte[] data, String error, long timeMillis) {
			finished.add(new Object[] { name, data, error });
		}

		@Override
		public void contactRequest(LinkSessionManager.ContactRequest request) {
			request.accept("Friend");
		}
	}

	private File dir;
	private Identity aliceId;
	private Recorder aliceEvents;
	private Recorder bobEvents;
	private LinkSessionManager alice;
	private LinkSessionManager bob;

	@Before
	public void setUp() throws Exception {
		dir = Files.createTempDirectory("linkfiles").toFile();
		aliceId = Identity.generate();
		aliceEvents = new Recorder();
		bobEvents = new Recorder();
		alice = new LinkSessionManager(aliceId, new File(dir, "alice.state"), LOCAL, 0, aliceEvents);
		bob = new LinkSessionManager(Identity.generate(), new File(dir, "bob.state"), LOCAL, 0, bobEvents);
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

	private static void waitFor(String what, Callable<Boolean> condition) throws Exception {
		long end = System.currentTimeMillis() + 20000;
		while (System.currentTimeMillis() < end) {
			if (condition.call()) {
				return;
			}
			Thread.sleep(50);
		}
		fail("Timed out waiting for " + what);
	}

	/** Bob joins Alice: returns {alice's contact (Bob), bob's contact (Alice)}, both online and aware of each other's level. */
	private LinkContact[] pair() throws Exception {
		LinkInvite invite = alice.createInvite(false, Arrays.asList(LOCAL + ":" + alice.listenPort()), 10);
		final LinkContact b = bob.acceptInvite(invite.toText());
		waitFor("alice's contact", () -> alice.contacts().size() == 1);
		final LinkContact a = alice.contacts().get(0);
		waitFor("both online and capable", () -> a.state() == LinkContact.State.ONLINE && b.state() == LinkContact.State.ONLINE
				&& a.peerLevel() >= 1 && b.peerLevel() >= 1);
		return new LinkContact[] { a, b };
	}

	@Test(timeout = 120000)
	public void aFileCrossingTheRekeyBoundaryArrivesIntactAndTypingIsSeen() throws Exception {
		LinkContact[] c = pair();
		byte[] data = new byte[1200 * LinkFiles.CHUNK]; // ~19 MB: more than 1000 frames, so the session rekeys inside it
		new Random(7).nextBytes(data);
		final long[] last = new long[1];
		bob.sendFile(c[1], "../../evil:name?.bin", data, done -> last[0] = done);
		assertEquals(data.length, last[0]);
		Object[] got = aliceEvents.finished.poll(60, TimeUnit.SECONDS);
		assertNotNull(got);
		assertEquals("evil_name_.bin", got[0]); // never a path
		assertEquals(null, got[2]);
		assertArrayEquals(data, (byte[]) got[1]);

		bob.sendTyping(c[1], true);
		assertEquals(Boolean.TRUE, aliceEvents.typing.poll(10, TimeUnit.SECONDS));
		bob.sendTyping(c[1], false);
		assertEquals(Boolean.FALSE, aliceEvents.typing.poll(10, TimeUnit.SECONDS));
		// texts still work after the big transfer
		assertTrue(bob.send(c[1], "dopo il file \uD83D\uDE00"));
		assertEquals("dopo il file \uD83D\uDE00", aliceEvents.texts.poll(10, TimeUnit.SECONDS));
	}

	@Test(timeout = 60000)
	public void tooBigOfflineAndEmptyFiles() throws Exception {
		LinkContact[] c = pair();
		try {
			bob.sendFile(c[1], "x", new byte[(int) LinkFiles.MAX_FILE_BYTES + 1], null);
			fail("too big");
		} catch (IOException e) {
			assertEquals(LinkFiles.ERR_TOO_BIG, e.getMessage());
		}
		bob.sendFile(c[1], "empty.txt", new byte[0], null);
		Object[] got = aliceEvents.finished.poll(10, TimeUnit.SECONDS);
		assertNotNull(got);
		assertEquals(0, ((byte[]) got[1]).length);
		bob.disconnect(c[1]);
		waitFor("offline", () -> c[1].state() != LinkContact.State.ONLINE);
		try {
			bob.sendFile(c[1], "x", new byte[1], null);
			fail("offline");
		} catch (IOException e) {
			assertEquals(LinkFiles.ERR_OFFLINE, e.getMessage());
		}
	}

	@Test
	public void namesAreCleaned() {
		assertEquals("a.txt", LinkFiles.safeName("C:\\dir\\sub/a.txt"));
		assertEquals("file", LinkFiles.safeName("..."));
		assertEquals("_CON.txt", LinkFiles.safeName("CON.txt"));
		assertTrue(LinkFiles.safeName(new String(new char[500]).replace('\0', 'x') + ".png").endsWith(".png"));
		assertTrue(LinkFiles.safeName(new String(new char[500]).replace('\0', 'x') + ".png").length() <= LinkFiles.MAX_NAME);
	}

	@Test
	public void historyIsSealedUtf8AppendOnlyAndSurvivesACutTail() throws Exception {
		Identity me = Identity.generate();
		LinkHistory history = new LinkHistory(dir, me);
		String id = "ab12cd34ef56ab12cd34ef56ab12cd34ef56ab12cd34ef56ab12cd34ef56ab12";
		assertFalse(history.exists(id));
		String text = "ciao \uD83D\uDE00 caff\u00e8 \u4e2d\u6587";
		byte[] pic = new byte[5000];
		new Random(3).nextBytes(pic);
		final List<Integer> steps = new ArrayList<Integer>();
		history.append(id, Arrays.asList(new LinkHistory.Entry(true, 1000L, text, null, null),
				new LinkHistory.Entry(false, 2000L, "", "foto.png", pic)), (done, total) -> steps.add(done * 10 + total));
		assertEquals(Arrays.asList(12, 22), steps);
		history.append(id, Arrays.asList(new LinkHistory.Entry(false, 3000L, "terzo", null, null)), null);
		assertTrue(history.exists(id));

		List<LinkHistory.Entry> back = history.load(id);
		assertEquals(3, back.size());
		assertEquals(text, back.get(0).text);
		assertTrue(back.get(0).mine);
		assertEquals("foto.png", back.get(1).fileName);
		assertArrayEquals(pic, back.get(1).data);
		assertEquals("terzo", back.get(2).text);

		// nothing readable in clear on the disk
		for (File f : dir.listFiles()) {
			if (f.getName().endsWith(".state.tmp")) {
				continue; // a manager is saving right now: moved over the real file in a moment
			}
			String raw = new String(Files.readAllBytes(f.toPath()), "ISO-8859-1");
			assertFalse(f.getName(), raw.contains("terzo") || raw.contains("foto.png"));
		}
		// another key cannot open it
		try {
			new LinkHistory(dir, Identity.generate()).load(id);
			fail("wrong key");
		} catch (CryptoException expected) {
			// ok
		}
		// a cut tail loses only the last record
		File log = null;
		for (File f : dir.listFiles()) {
			if (f.getName().endsWith(".hist")) {
				log = f;
			}
		}
		byte[] bytes = Files.readAllBytes(log.toPath());
		Files.write(log.toPath(), Arrays.copyOf(bytes, bytes.length - 10));
		assertEquals(2, history.load(id).size());

		history.delete(id);
		assertFalse(history.exists(id));
		assertEquals(0, dir.listFiles(f -> f.getName().startsWith("link_chat_")).length);
	}

	/** A save went wrong and what it had written could not be taken away at once: it is not there twice after the next one */
	@Test
	public void aSaveDoneAgainDoesNotDoubleWhatWasWritten() throws Exception {
		File dir = Files.createTempDirectory("linkhistory").toFile();
		try {
			LinkHistory history = new LinkHistory(dir, Identity.generate());
			String id = "ab";
			history.append(id, Arrays.asList(text(1, "zero")), null);
			File file = dir.listFiles((d, n) -> n.endsWith(".hist"))[0];
			List<LinkHistory.Entry> more = Arrays.asList(text(2, "one"), text(3, "two"), text(4, "three"));
			try {
				history.append(id, more, (done, total) -> {
					if (done == 2) {
						assertTrue(file.setReadOnly());
						throw new IllegalStateException("the disk is full");
					}
				});
				fail("it was to go wrong");
			} catch (IOException | IllegalStateException expected) {
				// either of the two
			}
			assertTrue(file.setWritable(true));
			history.append(id, more, null);
			assertEquals("zero one two three", texts(history.load(id)).trim());
		} finally {
			for (File f : dir.listFiles()) {
				f.delete();
			}
			dir.delete();
		}
	}

	private static LinkHistory.Entry text(long time, String text) {
		return new LinkHistory.Entry(true, time, text, null, null);
	}

	private static String texts(List<LinkHistory.Entry> lines) {
		StringBuilder sb = new StringBuilder();
		for (LinkHistory.Entry e : lines) {
			sb.append(e.isFile() ? e.fileName : e.text).append(' ');
		}
		return sb.toString().trim();
	}

	private File logOf(String id) {
		return dir.listFiles(f -> f.getName().endsWith(".hist"))[0];
	}

	private int blobs() {
		return dir.listFiles(f -> f.getName().startsWith("link_chat_") && f.getName().endsWith(".blob")).length;
	}

	/** Power cut while a message was being written: what comes after it is not lost, whichever record was hit */
	@Test
	public void whatIsSavedAfterAnInterruptedWriteIsRead() throws Exception {
		Identity me = Identity.generate();
		String id = "ab12cd34ef56ab12cd34ef56ab12cd34ef56ab12cd34ef56ab12cd34ef56ab12";
		new LinkHistory(dir, me).append(id, Arrays.asList(text(1, "one"), text(2, "two")), null);
		byte[] good = Files.readAllBytes(logOf(id).toPath());
		for (int lost : new int[] { 1, 10, 50, good.length / 2 + 5, good.length - 3, good.length - 45 }) {
			Files.write(logOf(id).toPath(), Arrays.copyOf(good, good.length - lost));
			String before = texts(new LinkHistory(dir, me).lines(id));
			new LinkHistory(dir, me).append(id, Arrays.asList(text(3, "three")), null);
			new LinkHistory(dir, me).append(id, Arrays.asList(text(4, "four")), null);
			assertEquals(lost + " lost", (before + " three four").trim(), texts(new LinkHistory(dir, me).lines(id)));
		}
		// written by a version that added after the broken piece: it comes back
		byte[] broken = Arrays.copyOf(good, good.length / 2 - 20);
		byte[] both = Arrays.copyOf(broken, broken.length + good.length);
		System.arraycopy(good, 0, both, broken.length, good.length);
		Files.write(logOf(id).toPath(), both);
		assertEquals("one two", texts(new LinkHistory(dir, me).lines(id)));
		// a damaged byte in the first message
		byte[] spot = good.clone();
		spot[30] ^= 1;
		Files.write(logOf(id).toPath(), spot);
		assertEquals("two", texts(new LinkHistory(dir, me).lines(id)));
	}

	@Test
	public void aLongChatIsReadWithoutItsFilesAndRewrittenWhole() throws Exception {
		Identity me = Identity.generate();
		String id = "ab12cd34ef56ab12cd34ef56ab12cd34ef56ab12cd34ef56ab12cd34ef56ab12";
		byte[] pic = new byte[5000];
		new Random(3).nextBytes(pic);
		LinkHistory history = new LinkHistory(dir, me);
		List<LinkHistory.Entry> stored = history.append(id, Arrays.asList(text(1, "one"), new LinkHistory.Entry(false, 2, "", "a.png", pic),
				new LinkHistory.Entry(false, 3, "", "b.png", new byte[7])), null);
		assertEquals(null, stored.get(1).data);
		assertArrayEquals(pic, stored.get(1).bytes());
		List<LinkHistory.Entry> lines = new LinkHistory(dir, me).lines(id);
		assertEquals(null, lines.get(1).data);
		assertEquals(5000, lines.get(1).size);
		assertTrue(lines.get(1).hasBytes());
		assertEquals(2, blobs());

		// one message less: the files that stay are not written again, the one that goes away is deleted
		lines = new LinkHistory(dir, me).rewrite(id, Arrays.asList(lines.get(1), text(4, "new")));
		assertEquals(1, blobs());
		assertArrayEquals(pic, lines.get(0).bytes());
		lines = new LinkHistory(dir, me).load(id);
		assertEquals("a.png new", texts(lines));
		assertArrayEquals(pic, lines.get(0).data);

		// the file is gone: the line stays, also after another rewrite
		dir.listFiles(f -> f.getName().startsWith("link_chat_") && f.getName().endsWith(".blob"))[0].delete();
		lines = new LinkHistory(dir, me).lines(id);
		assertFalse(lines.get(0).hasBytes());
		history.rewrite(id, lines);
		lines = new LinkHistory(dir, me).lines(id);
		assertEquals("a.png new", texts(lines));
		assertEquals(5000, lines.get(0).size);
		history.rewrite(id, new ArrayList<LinkHistory.Entry>());
		assertFalse(history.exists(id));
	}

	@Test
	public void persistentFlagIsSavedInTheState() throws Exception {
		LinkContact[] c = pair();
		alice.setPersistent(c[0], true);
		alice.close();
		LinkSessionManager again = new LinkSessionManager(aliceId, new File(dir, "alice.state"), LOCAL, 0, new Recorder());
		try {
			assertEquals(1, again.contacts().size());
			assertTrue(again.contacts().get(0).isPersistent());
		} finally {
			again.close();
		}
	}
}
