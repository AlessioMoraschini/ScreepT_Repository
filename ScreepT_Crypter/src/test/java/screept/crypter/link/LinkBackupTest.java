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

import static org.junit.Assert.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.Callable;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.Identity;
import screept.crypter.engine.Identity.PasswordNeed;

/** Beginning again from a backup: on another device, days later, with people that went on writing meanwhile */
public class LinkBackupTest {

	private static final String LOCAL = "127.0.0.1";
	private static final String KEY = "me.key";
	private static final char[] PASSWORD = "Four-Words-And-7-Cats".toCharArray();

	private static final class Side implements LinkSessionManager.Events {
		final List<String> texts = Collections.synchronizedList(new ArrayList<String>());
		final List<String> notices = Collections.synchronizedList(new ArrayList<String>());
		final List<LinkGroups.JoinOffer> offers = Collections.synchronizedList(new ArrayList<LinkGroups.JoinOffer>());
		final LinkSessionManager manager;

		Side(Identity id, File dir) throws Exception {
			manager = new LinkSessionManager(id, new File(dir, "link_chat.state"), LOCAL, 0, this);
		}

		@Override
		public void messageReceived(LinkContact contact, String text, long time) {
			texts.add(text);
		}

		@Override
		public void notice(LinkContact contact, String code) {
			notices.add(code);
		}

		@Override
		public void groupJoinOffer(LinkGroups.JoinOffer offer) {
			offers.add(offer);
		}

		@Override
		public void contactRequest(LinkSessionManager.ContactRequest request) {
			request.accept("Me");
		}

		LinkContact friend() {
			return manager.contacts().get(0);
		}

		LinkInvite invite() {
			return manager.createInvite(false, Arrays.asList(LOCAL + ":" + manager.listenPort()), 10);
		}
	}

	private File root;
	private File mine;
	private Identity me;
	private Identity bobId;
	private Side alice;
	private Side bob;

	@Before
	public void setUp() throws Exception {
		root = Files.createTempDirectory("linkbackup").toFile();
		mine = new File(root, "mine");
		mine.mkdirs();
		File his = new File(root, "his");
		his.mkdirs();
		me = Identity.generate();
		me.save(new File(mine, KEY), PASSWORD);
		bobId = Identity.generate();
		alice = new Side(me, mine);
		bob = new Side(bobId, his);
		bob.manager.acceptInvite(alice.invite().toText());
		online();
	}

	@After
	public void tearDown() {
		alice.manager.close();
		bob.manager.close();
		LinkBackup.delete(root);
	}

	private static void waitFor(String what, Callable<Boolean> condition) throws Exception {
		waitFor(what, 30, condition);
	}

	private static void waitFor(String what, int seconds, Callable<Boolean> condition) throws Exception {
		long end = System.currentTimeMillis() + seconds * 1000L;
		while (System.currentTimeMillis() < end) {
			if (condition.call()) {
				return;
			}
			Thread.sleep(40);
		}
		fail("Timed out waiting for " + what);
	}

	private void online() throws Exception {
		// a call that fails is made again only by the next round, 30 seconds later
		waitFor("both online", 75, () -> !alice.manager.contacts().isEmpty() && !bob.manager.contacts().isEmpty()
				&& alice.friend().state() == LinkContact.State.ONLINE && bob.friend().state() == LinkContact.State.ONLINE);
	}

	private byte[] export() throws Exception {
		final LinkHistory history = new LinkHistory(mine, me);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		LinkBackup.export(alice.manager.savedFiles(), new File(mine, KEY), PASSWORD, out, to -> {
			for (LinkContact c : alice.manager.contacts()) {
				for (LinkHistory.Entry e : history.lines(c.id())) { // as the window does: each file is read when its turn comes
					to.line(c.id(), e);
				}
			}
		});
		return out.toByteArray();
	}

	private Identity restore(byte[] backup, char[] password, File to) throws IOException, CryptoException {
		return LinkBackup.restore(new ByteArrayInputStream(backup), password, to, KEY, id -> LinkBackup.history(to, id));
	}

	@Test(timeout = 330000)
	public void anOldBackupBringsBackKeyMessagesAndGroupsAndAnInviteTheContact() throws Exception {
		String bobHere = alice.friend().id();
		byte[] picture = new byte[1200000]; // more than one piece
		new java.util.Random(1).nextBytes(picture);
		LinkHistory history = new LinkHistory(mine, me);
		history.append(bobHere, Arrays.asList(new LinkHistory.Entry(true, 1, "hello \u00e8 \ud83d\ude00", null, null), new LinkHistory.Entry(false, 2, "", "cat.png", picture),
				new LinkHistory.Entry(false, 3, "", "gone.zip", null)), null);
		Files.write(new File(mine, LinkBackup.PEOPLE).toPath(), "key.Zoe=x".getBytes());
		String group = alice.manager.groups().create("Band", "Me");
		alice.manager.groups().send(group, "in the group");
		byte[] backup = export();

		// days go by: the key of the chat changes at every connection
		for (int i = 0; i < 3; i++) {
			alice.manager.disconnect(alice.friend());
			waitFor("the line to go", () -> alice.friend().state() != LinkContact.State.ONLINE && bob.friend().state() != LinkContact.State.ONLINE);
			alice.manager.connectNow(alice.friend()); // without waiting for the round of every 30 seconds
			online();
		}
		alice.manager.close();
		bob.manager.send(bob.friend(), "are you there?");

		File staging = new File(root, "staging");
		File fresh = new File(root, "fresh");
		Identity back = restore(backup, PASSWORD, staging);
		assertEquals(me.publicKeyText(), back.publicKeyText());
		LinkBackup.install(staging, fresh, new File(root, "aside"), KEY);
		assertEquals("only the people are left to whoever wants them", Arrays.asList(LinkBackup.PEOPLE), Arrays.asList(staging.list()));
		assertFalse("nothing was there before", new File(root, "aside").exists());

		alice = new Side(back, fresh);
		assertEquals(bobHere, alice.friend().id());
		List<LinkHistory.Entry> lines = new LinkHistory(fresh, back).load(bobHere);
		assertEquals(3, lines.size());
		assertEquals("hello \u00e8 \ud83d\ude00", lines.get(0).text);
		assertTrue(lines.get(0).mine);
		assertEquals("cat.png", lines.get(1).fileName);
		assertArrayEquals(picture, lines.get(1).data);
		assertNull(lines.get(2).data);
		assertEquals("in the group", alice.manager.groups().with(group, n -> n.messages().get(n.messages().size() - 1).text));

		bob.manager.acceptInvite(alice.invite().toText());
		online();
		assertEquals("the same chat, not a second one", 1, bob.manager.contacts().size());
		assertEquals(1, alice.manager.contacts().size());
		assertTrue(alice.notices.contains(LinkSessionManager.NOTICE_REUNITED));
		waitFor("what waited", () -> alice.texts.contains("are you there?"));
		alice.manager.send(alice.friend(), "back!");
		waitFor("both ways", () -> bob.texts.contains("back!"));

		// and it holds: the next connection needs no invite
		alice.manager.disconnect(alice.friend());
		Thread.sleep(300);
		online();
		assertEquals(1, Collections.frequency(alice.texts, "are you there?"));
	}

	/** The state is written again and again while the chat is used: once in a while the file was not there, and the backup had no contacts */
	@Test(timeout = 120000)
	public void aBackupMadeWhileTheChatIsBeingSavedIsWhole() throws Exception {
		java.util.concurrent.atomic.AtomicBoolean stop = new java.util.concurrent.atomic.AtomicBoolean();
		Thread busy = new Thread(() -> {
			while (!stop.get()) {
				alice.manager.persist();
			}
		});
		busy.start();
		try {
			for (int i = 0; i < 12; i++) {
				File to = new File(root, "staging" + i);
				restore(export(), PASSWORD, to).clear();
				assertEquals(1, new LinkStore(new File(to, "link_chat.state"), me).load().contacts.size());
				LinkBackup.delete(to);
			}
		} finally {
			stop.set(true);
			busy.join();
		}
	}

	@Test(timeout = 120000)
	public void nothingIsTouchedUnlessTheWholeBackupOpens() throws Exception {
		byte[] backup = export();
		File staging = new File(root, "staging");
		try {
			restore(backup, "Not-The-Password-1".toCharArray(), staging);
			fail("wrong password");
		} catch (CryptoException expected) {
			assertFalse(staging.exists());
		}
		byte[] spoiled = backup.clone();
		spoiled[spoiled.length - 40] ^= 1;
		for (byte[] bad : new byte[][] { Arrays.copyOf(backup, backup.length - 1), Arrays.copyOf(backup, 300), Arrays.copyOf(backup, 20), spoiled, new byte[0], "SCPTBAK2 and more".getBytes() }) {
			try {
				restore(bad, PASSWORD, staging);
				fail("damaged");
			} catch (IOException expected) {
				assertFalse(staging.exists());
			}
		}
		assertFalse("the names of the files and the people are not readable", new String(backup, "ISO-8859-1").contains("link_chat"));
	}

	@Test
	public void whatWasThereGoesAsideAndComesBackIfItCannot() throws Exception {
		File dir = new File(root, "used");
		File staging = new File(root, "opened");
		File aside = new File(root, "aside");
		dir.mkdirs();
		staging.mkdirs();
		String[] chat = { KEY, "link_chat.state", "link_chat.state.avatar.me", "link-groups.scpt", "link_chat_0a1b.hist", "link_chat_0a1b_22.blob" };
		for (String n : chat) {
			Files.write(new File(dir, n).toPath(), "old".getBytes());
			Files.write(new File(staging, n).toPath(), "new".getBytes());
		}
		Files.write(new File(dir, "other.scptkey").toPath(), "mine".getBytes());
		aside.mkdirs();
		Files.write(new File(aside, "link-groups.scpt").toPath(), "in the way".getBytes());
		try {
			LinkBackup.install(staging, dir, aside, KEY);
			fail("must not overwrite");
		} catch (IOException expected) {
			for (String n : chat) {
				assertEquals(n, "old", new String(Files.readAllBytes(new File(dir, n).toPath())));
			}
		}
		new File(aside, "link-groups.scpt").delete();
		LinkBackup.install(staging, dir, aside, KEY);
		for (String n : chat) {
			assertEquals(n, "new", new String(Files.readAllBytes(new File(dir, n).toPath())));
			assertEquals(n, "old", new String(Files.readAllBytes(new File(aside, n).toPath())));
		}
		assertTrue(new File(dir, "other.scptkey").isFile());
	}

	@Test
	public void theRuleForNewPasswords() {
		assertEquals(EnumSet.allOf(PasswordNeed.class), Identity.missing(new char[0]));
		assertEquals(EnumSet.of(PasswordNeed.UPPER, PasswordNeed.DIGIT, PasswordNeed.SYMBOL, PasswordNeed.LENGTH), Identity.missing("asdasdasd".toCharArray()));
		assertEquals(EnumSet.of(PasswordNeed.LENGTH), Identity.missing("Abcdefghijkl-12".toCharArray()));
		assertEquals("a space is not a symbol", EnumSet.of(PasswordNeed.SYMBOL), Identity.missing("Abcd efgh ijkl 12".toCharArray()));
		assertTrue(Identity.missing("Abcdefghijkl-123".toCharArray()).isEmpty());
	}
}
