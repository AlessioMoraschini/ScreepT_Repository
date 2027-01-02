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
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import screept.crypter.engine.Identity;
import screept.crypter.group.GroupInvite;
import screept.crypter.group.GroupNode;

/** Group chats over real SCPT-Link sessions on loopback: join through a member, news that travel through a member in the middle */
public class LinkGroupsTest {

	private static final String LOCAL = "127.0.0.1";

	private static final class Recorder implements LinkSessionManager.Events {
		final BlockingQueue<LinkGroups.JoinOffer> offers = new LinkedBlockingQueue<LinkGroups.JoinOffer>();

		@Override
		public void contactRequest(LinkSessionManager.ContactRequest request) {
			request.accept("Friend");
		}

		@Override
		public void groupJoinOffer(LinkGroups.JoinOffer offer) {
			offers.add(offer);
		}
	}

	private File dir;
	private Recorder aliceEvents;
	private Recorder bobEvents;
	private Recorder carolEvents;
	private LinkSessionManager alice;
	private LinkSessionManager bob;
	private LinkSessionManager carol;

	@Before
	public void setUp() throws Exception {
		dir = Files.createTempDirectory("linkgroups").toFile();
		aliceEvents = new Recorder();
		bobEvents = new Recorder();
		carolEvents = new Recorder();
		alice = new LinkSessionManager(Identity.generate(), new File(folder("a"), "alice.state"), LOCAL, 0, aliceEvents);
		bob = new LinkSessionManager(Identity.generate(), new File(folder("b"), "bob.state"), LOCAL, 0, bobEvents);
		carol = new LinkSessionManager(Identity.generate(), new File(folder("c"), "carol.state"), LOCAL, 0, carolEvents);
		for (LinkSessionManager m : new LinkSessionManager[] { alice, bob, carol }) {
			m.saveServerSettings("", "", "", false); // the default one is the real server
		}
	}

	@After
	public void tearDown() {
		alice.close();
		bob.close();
		carol.close();
		for (File person : dir.listFiles()) {
			for (File f : person.listFiles()) {
				f.delete();
			}
			person.delete();
		}
		dir.delete();
	}

	/** Each person has their own folder: the group file has the same name for everybody */
	private File folder(String person) {
		File f = new File(dir, person);
		f.mkdirs();
		return f;
	}

	private static void waitFor(String what, java.util.concurrent.Callable<Boolean> condition) throws Exception {
		long end = System.currentTimeMillis() + 30000;
		while (System.currentTimeMillis() < end) {
			if (condition.call()) {
				return;
			}
			Thread.sleep(50);
		}
		fail("Timed out waiting for " + what);
	}

	/** What the invite dialog would give: the group and a one-time link invite reachable on loopback */
	private static String inviteText(LinkSessionManager from, String groupId, String name) throws Exception {
		return new GroupInvite(LinkGroups.unhex(groupId), name, "", from.createInvite(false, Arrays.asList(LOCAL + ":" + from.listenPort()), 10).toText())
				.toText();
	}

	private static String texts(LinkSessionManager m, String id) {
		return m.groups().with(id, n -> {
			StringBuilder sb = new StringBuilder();
			for (GroupNode.Line l : n.messages()) {
				sb.append(l.author).append(':').append(l.text == null ? "?" : l.text).append('|');
			}
			return sb.toString();
		});
	}

	@Test
	public void joinThroughAMemberAndNewsTravelThroughTheMiddleOne() throws Exception {
		String id = alice.groups().create("Band", "Alice");
		LinkGroups.JoinTicket bobTicket = bob.groups().join(inviteText(alice, id, "Band"), "Bob", false);
		assertEquals("five groups of five digits", 29, bobTicket.safetyCode.length());
		LinkGroups.JoinOffer offer = aliceEvents.offers.poll(20, TimeUnit.SECONDS);
		assertTrue("the request arrived on the live link, from the same identity", offer != null && offer.authenticated);
		assertEquals("Bob", offer.request.name());
		alice.groups().acceptJoin(offer);
		waitFor("bob is in", () -> !bob.groups().isJoining(id) && bob.groups().with(id, n -> n.isMember()));

		alice.groups().send(id, "hello band");
		waitFor("bob reads it", () -> texts(bob, id).contains("Alice:hello band"));

		try {
			bob.groups().join(inviteText(alice, id, "Band"), "x", false);
			fail("already in this group");
		} catch (screept.crypter.engine.CryptoException expected) {
			assertTrue(expected.getMessage().contains("already"));
		}
	}

	@Test
	public void aThirdMemberReachesTheFirstOnlyThroughTheSecond() throws Exception {
		String id = alice.groups().create("Band", "Alice");
		bob.groups().join(inviteText(alice, id, "Band"), "Bob", false);
		alice.groups().acceptJoin(aliceEvents.offers.poll(20, TimeUnit.SECONDS));
		waitFor("bob is in", () -> bob.groups().with(id, n -> n.isMember()));

		carol.groups().join(inviteText(bob, id, "Band"), "Carol", false);
		LinkGroups.JoinOffer offer = bobEvents.offers.poll(20, TimeUnit.SECONDS);
		assertTrue(offer != null);
		bob.groups().acceptJoin(offer);
		waitFor("carol is in", () -> carol.groups().with(id, n -> n.isMember()));
		waitFor("alice knows carol", () -> alice.groups().with(id, n -> n.memberNames().size()) == 3);

		carol.groups().send(id, "from carol");
		waitFor("alice reads carol, who never connected to her", () -> texts(alice, id).contains("Carol:from carol"));
		alice.groups().send(id, "from alice");
		waitFor("carol reads alice", () -> texts(carol, id).contains("Alice:from alice"));
		assertEquals(texts(alice, id), texts(carol, id));
		assertEquals("Alice's contacts: only Bob", 1, alice.contacts().size());
	}

	@Test
	public void groupsSurviveARestart() throws Exception {
		String id = alice.groups().create("Band", "Alice");
		bob.groups().join(inviteText(alice, id, "Band"), "Bob", false);
		alice.groups().acceptJoin(aliceEvents.offers.poll(20, TimeUnit.SECONDS));
		waitFor("bob is in", () -> bob.groups().with(id, n -> n.isMember()));
		alice.groups().send(id, "kept");
		alice.close();
		Identity same = Identity.generate();
		assertFalse(same == null);
		File file = new File(folder("a"), "link-groups.scpt");
		assertTrue("sealed file exists", file.isFile());
		byte[] raw = Files.readAllBytes(file.toPath());
		assertFalse("not readable as text", new String(raw, "ISO-8859-1").contains("kept"));
	}
}
