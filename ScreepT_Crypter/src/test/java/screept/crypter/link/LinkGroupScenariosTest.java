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
import static screept.crypter.link.LinkTestPeer.await;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.util.concurrent.TimeUnit;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import screept.crypter.engine.SecureLink;
import screept.crypter.group.GroupNode;
import screept.crypter.group.relay.GroupRelayServer;

/** What people really do with groups: invite who is already a contact, leave, delete, come back, vote, close ScreepT in between. */
public class LinkGroupScenariosTest {

	private LinkTestPeer alice;
	private LinkTestPeer bob;
	private LinkTestPeer carol;

	@Before
	public void setUp() throws Exception {
		alice = new LinkTestPeer("Alice");
		bob = new LinkTestPeer("Bob");
		carol = new LinkTestPeer("Carol");
	}

	@After
	public void tearDown() {
		alice.dispose();
		bob.dispose();
		carol.dispose();
	}

	@Test(timeout = 180000)
	public void someoneAlreadyConnectedCanJoinAndTalk() throws Exception {
		alice.connect(bob);
		for (int i = 0; i < 4; i++) { // the replaced session must never take the new one down with it
			String id = alice.groups().create("Band" + i, "Alice");
			alice.letIn(bob, id, false);
			await("bob is in", 15, () -> bob.member(id));
			bob.groups().send(id, "hello");
			await("alice reads bob", 15, () -> alice.read(id).contains("Bob:hello"));
		}
	}

	@Test(timeout = 60000)
	public void aRelayThatTheMembersWouldLeaveOutIsRefused() throws Exception {
		String id = alice.groups().create("Band", "Alice");
		alice.groups().setRelay(id, " 127.0.0.1:7000 ");
		StringBuilder endless = new StringBuilder();
		while (endless.length() < GroupNode.MAX_RELAY) {
			endless.append('a');
		}
		for (String wrong : new String[] { "127.0.0.1", "127.0.0.1:", ":7000", "127.0.0.1:0", "127.0.0.1:70000", "127.0.0.1:x", endless + ":7000" }) {
			try {
				alice.groups().setRelay(id, wrong);
				org.junit.Assert.fail("taken: " + wrong);
			} catch (java.io.IOException e) {
				assertEquals("Relay address must be host:port", e.getMessage());
			}
			assertEquals("the good one stays", "127.0.0.1:7000", alice.groups().with(id, n -> n.relay()));
		}
		alice.groups().setRelay(id, "[::1]:7000");
		assertEquals("[::1]:7000", alice.groups().with(id, n -> n.relay()));
		alice.groups().setRelay(id, "  ");
		assertEquals("none any more", "", alice.groups().with(id, n -> n.relay()));
	}

	@Test(timeout = 90000)
	public void aLineThatFallsWhileAGroupAnswersIsNotWrongData() throws Exception {
		String id = pair();
		LinkContact bobs = alice.contact(bob);
		Object session = LinkNothingLostTest.sessions(alice).get(bobs.id());
		java.util.List<byte[]> asked = new java.util.ArrayList<byte[]>();
		new screept.crypter.group.GroupSync(asked::add, g -> new screept.crypter.group.GroupTarget() {
			@Override
			public byte[] have() {
				return new byte[0];
			}

			@Override
			public java.util.List<byte[]> missingFor(byte[] theirs) {
				return new java.util.ArrayList<byte[]>();
			}

			@Override
			public int receive(java.util.List<byte[]> blobs) {
				return 0;
			}
		}, null).hello(LinkGroups.unhex(id), true);
		alice.problems.clear();
		LinkNothingLostTest.field(session, "ready").set(session, false); // the line fell a moment ago: what is answered now cannot leave
		alice.groups().onFrame(bobs, session, asked.get(0));
		assertEquals("[]", alice.problems.toString());
		byte[] flood = java.util.Arrays.copyOf(asked.get(0), 60000);
		flood[0] = (byte) screept.crypter.group.GroupSync.EVENT; // events that never end
		for (int i = 0; i < 5000 && alice.problems.isEmpty(); i++) {
			alice.groups().onFrame(bobs, session, flood);
		}
		assertEquals("what is wrong is still said", 1, alice.problems.size());
	}

	@Test(timeout = 180000)
	public void whoWaitsForVotesToComeBackIsNotShownAsGoneAndReadsAgain() throws Exception {
		String id = alice.groups().create("Band", "Alice");
		alice.letIn(bob, id, false);
		await("bob is in", () -> bob.member(id));
		alice.letIn(carol, id, false);
		await("carol is in", () -> carol.member(id) && bob.members(id) == 3);
		LinkTestPeer dave = new LinkTestPeer("Dave");
		try {
			alice.letIn(dave, id, false);
			await("four", () -> bob.members(id) == 4 && carol.members(id) == 4 && dave.member(id));
			alice.groups().send(id, "before");
			await("dave reads", () -> dave.read(id).contains("Alice:before"));
			dave.groups().leave(id);
			await("dave is out for everybody", () -> alice.members(id) == 3 && bob.members(id) == 3);
			dave.groups().remove(id);

			alice.letIn(dave, id, true); // two of three must agree: Alice counts as one
			await("bob is asked", () -> !bob.groups().with(id, n -> n.decisions()).isEmpty());
			await("dave has the request", () -> dave.groups().with(id, n -> n.messages().size()) > 0);
			assertFalse("waiting is not having left", dave.groups().with(id, n -> n.isLeft()));
			assertTrue(dave.groups().isJoining(id));

			bob.groups().approve(id, bob.groups().with(id, n -> n.decisions()).get(0).id);
			await("dave is back", () -> dave.member(id));
			alice.groups().send(id, "after");
			await("dave reads the new messages", () -> dave.read(id).contains("Alice:after"));
			await("dave reads the old ones: who let him in agreed to that too", () -> dave.read(id).contains("Alice:before"));
		} finally {
			dave.dispose();
		}
	}

	/** Alice and Bob in a group; returns its id */
	private String pair() throws Exception {
		String id = alice.groups().create("Band", "Alice");
		alice.letIn(bob, id, false);
		await("bob is in", () -> bob.member(id) && alice.members(id) == 2);
		return id;
	}

	@Test(timeout = 180000)
	public void deletingAGroupLeavesItAndNothingStaysHere() throws Exception {
		String id = pair();
		bob.groups().remove(id);
		assertTrue(bob.groups().ids().isEmpty());
		await("alice sees bob go", () -> alice.members(id) == 1);
		await("and nothing is left to tell", () -> bob.groups().farewellCount() == 0);
		bob.restart();
		assertTrue(bob.groups().ids().isEmpty());
		assertEquals("alice keeps hers", 1, alice.groups().ids().size());
	}

	@Test(timeout = 180000)
	public void deletingWhileNobodyIsThereIsToldLater() throws Exception {
		String id = pair();
		alice.close();
		await("alone", () -> !bob.online(alice));
		bob.groups().remove(id);
		bob.restart();
		assertEquals("the news waits, over a restart too", 1, bob.groups().farewellCount());
		assertTrue(bob.groups().ids().isEmpty());
		alice.open();
		alice.connect(bob);
		await("alice hears it", () -> alice.members(id) == 1);
		await("then it is forgotten", () -> bob.groups().farewellCount() == 0);
	}

	@Test(timeout = 180000)
	public void whoDeletedOfflineCanComeBackAtOnce() throws Exception {
		String id = pair();
		alice.groups().send(id, "before");
		await("bob reads", () -> bob.read(id).contains("before"));
		alice.close();
		await("alone", () -> !bob.online(alice));
		bob.groups().remove(id);
		alice.open();
		alice.letIn(bob, id, true); // alice still has bob in the list when bob asks
		await("bob is back", () -> bob.member(id) && alice.members(id) == 2);
		await("and reads the past alice agreed to", () -> bob.read(id).contains("Alice:before"));
		alice.groups().send(id, "after");
		await("and the present", () -> bob.read(id).contains("Alice:after"));
		bob.groups().send(id, "thanks");
		await("alice reads bob", () -> alice.read(id).contains("Bob:thanks"));
	}

	@Test(timeout = 180000)
	public void comingBackAFewTimesNeverGetsStuck() throws Exception {
		String id = pair();
		for (int i = 0; i < 3; i++) {
			bob.groups().remove(id);
			alice.letIn(bob, id, i % 2 == 0);
			await("back " + i, () -> bob.member(id));
			String text = "round " + i;
			alice.groups().send(id, text);
			await("reads " + i, () -> bob.read(id).contains(text));
		}
		assertEquals(2, alice.members(id));
	}

	@Test(timeout = 180000)
	public void aRequestNobodyAnsweredComesBackAndANoIsRespected() throws Exception {
		String id = alice.groups().create("Band", "Alice");
		bob.groups().join(alice.groupInvite(id), "Bob", false);
		assertTrue(alice.offers.poll(20, TimeUnit.SECONDS) != null);
		assertEquals(1, alice.groups().pendingOffers(id).size());
		alice.restart(); // closed without answering
		alice.offers.clear();
		LinkGroups.JoinOffer again = alice.offers.poll(60, TimeUnit.SECONDS);
		assertTrue("asked again at the next connection", again != null);
		assertEquals(1, alice.groups().pendingOffers(null).size());

		alice.groups().declineJoin(again);
		assertEquals(0, alice.groups().pendingOffers(null).size());
		bob.restart();
		await("online", () -> alice.online(bob));
		assertEquals("a no is a no", null, alice.offers.poll(3, TimeUnit.SECONDS));
		alice.letIn(bob, id, false); // inviting again is changing one's mind
		await("bob is in", () -> bob.member(id));
	}

	@Test(timeout = 180000)
	public void bothMovedThenANewInviteBringsTheGroupBackToo() throws Exception {
		String id = pair();
		alice.close();
		bob.close();
		alice.open();
		bob.open();
		alice.groups().send(id, "while apart");
		alice.connect(bob);
		await("the group goes on", () -> bob.read(id).contains("while apart"));
	}

	/** Days go by: everybody closes and opens ScreepT, each day somebody else has a new address. Nobody is ever invited again. */
	@Test(timeout = 180000)
	public void dayAfterDayTheSameChatsAndTheSameGroupGoOnWithoutInvites() throws Exception {
		String id = pair();
		alice.letIn(carol, id, false);
		await("three", () -> carol.member(id) && bob.members(id) == 3 && alice.members(id) == 3);
		LinkTestPeer[] all = { alice, bob, carol };
		await("everybody knows where alice is, and she knows where they are", () -> alice.online(bob) && alice.online(carol)
				&& !alice.contact(bob).addresses().isEmpty() && !alice.contact(carol).addresses().isEmpty());
		for (LinkTestPeer p : all) {
			p.requests.clear();
			p.offers.clear();
		}
		LinkTestPeer[] moves = { null, bob, alice, carol, alice };
		for (int day = 0; day < moves.length; day++) {
			int[] ports = new int[all.length];
			for (int i = 0; i < all.length; i++) {
				ports[i] = all[i].manager.listenPort();
				all[i].close();
			}
			for (int i = 0; i < all.length; i++) {
				all[i].open(all[i] == moves[day] ? 0 : ports[i]);
			}
			String d = "day" + day;
			carol.groups().send(id, d + "c"); // maybe before anybody is connected
			bob.groups().send(id, d + "b");
			bob.manager.send(bob.contact(alice), d + "to-alice");
			alice.manager.send(alice.contact(carol), d + "to-carol");
			await(d + " together", () -> alice.online(bob) && alice.online(carol));
			assertEquals(d + "to-alice", alice.texts.poll(45, TimeUnit.SECONDS));
			assertEquals(d + "to-carol", carol.texts.poll(45, TimeUnit.SECONDS));
			for (LinkTestPeer p : all) {
				await(d + " " + p.name + " reads the group", () -> p.read(id).contains("Carol:" + d + "c") && p.read(id).contains("Bob:" + d + "b"));
				assertTrue(p.name + " still reads the first day", p.read(id).contains("Bob:day0b"));
				assertEquals(1, p.groups().ids().size());
				assertEquals(3, p.members(id));
				assertTrue(p.name + " was asked something", p.requests.isEmpty() && p.offers.isEmpty());
				assertEquals(p.name, p == alice ? 2 : 1, p.manager.contacts().size());
			}
		}
	}

	@Test(timeout = 180000)
	public void onlyMessagesOfTheOthersCountAsUnread() throws Exception {
		String id = pair();
		alice.letIn(carol, id, false);
		await("three", () -> bob.members(id) == 3 && carol.member(id));
		assertEquals("joining and keys are not messages", 0, bob.groups().unread(id));
		alice.groups().send(id, "one");
		alice.groups().send(id, "two");
		bob.groups().send(id, "mine");
		await("bob has both", () -> bob.groups().unread(id) == 2);
		bob.restart();
		assertEquals("kept", 2, bob.groups().unread(id));
		bob.groups().markRead(id);
		assertEquals(0, bob.groups().unread(id));
		bob.restart();
		assertEquals(0, bob.groups().unread(id));
	}

	@Test(timeout = 180000)
	public void askingLaterForThePastReachesWhoIsNotConnectedToWhoAsks() throws Exception {
		String id = pair();
		alice.groups().send(id, "past");
		await("bob has it", () -> bob.read(id).contains("Alice:past"));
		bob.letIn(carol, id, false); // carol knows only bob
		await("three", () -> alice.members(id) == 3 && carol.member(id));
		carol.groups().requestHistory(id);
		await("alice is asked, through bob", () -> !alice.groups().with(id, n -> n.decisions()).isEmpty());
		await("bob is asked", () -> !bob.groups().with(id, n -> n.decisions()).isEmpty());
		String request = carol.groups().with(id, n -> n.myHistoryRequest()).id;
		bob.groups().approve(id, request);
		await("one of two", () -> carol.groups().with(id, n -> n.myHistoryRequest()).approvals == 1);
		assertTrue(carol.read(id).contains("Alice:?"));
		alice.groups().approve(id, request);
		await("carol reads the past", () -> carol.read(id).contains("Alice:past"));
	}

	@Test(timeout = 180000)
	public void withARelayMembersNeverOnlineTogetherTalkAndLeave() throws Exception {
		String id = pair();
		File dir = Files.createTempDirectory("relay").toFile();
		GroupRelayServer relay = new GroupRelayServer(dir, LinkTestPeer.LOCAL, 0);
		try {
			alice.groups().setRelay(id, LinkTestPeer.LOCAL + ":" + relay.port());
			await("bob has the relay", () -> bob.groups().with(id, n -> n.relay()).endsWith(":" + relay.port()));
			bob.close();
			alice.groups().send(id, "for later");
			alice.groups().relayRound();
			alice.close();
			bob.open();
			bob.groups().relayRound();
			await("bob reads it from the relay", () -> bob.read(id).contains("Alice:for later"));
			bob.groups().remove(id);
			bob.groups().relayRound();
			bob.groups().relayRound();
			await("the relay has the news", () -> bob.groups().farewellCount() == 0);
			bob.close();
			alice.open();
			alice.groups().relayRound();
			await("alice hears that bob left", () -> alice.members(id) == 1);
			bob.open();
		} finally {
			relay.close();
			for (File f : dir.listFiles()) {
				f.delete();
			}
			dir.delete();
		}
	}

	@Test(timeout = 180000)
	public void aGroupFileFromBeforeIsReadAndADamagedOneIsPutAside() throws Exception {
		String id = pair();
		alice.groups().send(id, "old times");
		await("bob has it", () -> bob.read(id).contains("old times"));
		byte[] snapshot = bob.groups().with(id, n -> {
			try {
				return n.snapshot();
			} catch (java.io.IOException e) {
				throw new IllegalStateException(e);
			}
		});
		bob.close();
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		DataOutputStream out = new DataOutputStream(bytes); // as 0.9.123 wrote it
		out.writeInt(0x53474731);
		out.writeInt(1);
		out.writeUTF("Band");
		out.writeUTF("");
		out.writeUTF("");
		out.writeBoolean(false);
		out.writeBoolean(true);
		out.writeInt(snapshot.length);
		out.write(snapshot);
		File file = new File(bob.dir, "link-groups.scpt");
		Files.write(file.toPath(), SecureLink.sealLocal(SecureLink.storageKey(bob.id), bytes.toByteArray()));
		bob.open();
		assertEquals("Alice:old times|", bob.read(id));
		assertEquals("what was there is not suddenly new", 0, bob.groups().unread(id));
		bob.close();

		byte[] damaged = new byte[500];
		Files.write(file.toPath(), damaged);
		bob.open();
		assertTrue(bob.groups().ids().isEmpty());
		bob.groups().create("Another", "Bob");
		int aside = 0;
		for (File f : bob.dir.listFiles()) {
			if (f.getName().startsWith("link-groups.scpt_") && java.util.Arrays.equals(damaged, Files.readAllBytes(f.toPath()))) {
				aside++;
			}
		}
		assertEquals("never overwritten", 1, aside);
	}

	@Test(timeout = 180000)
	public void whoIsStillListedCannotBeLetInTwiceAndIsSaidSo() throws Exception {
		String id = pair();
		GroupNode twin = GroupNode.forJoining(LinkGroups.unhex(id), "Bob", SecureLink.staticKey(bob.id));
		LinkGroups.JoinOffer offer = alice.groups().importRequest(twin.joinRequest(false).toText());
		try {
			alice.groups().acceptJoin(offer);
			org.junit.Assert.fail("a silent failure is the worst one");
		} catch (java.io.IOException e) {
			assertEquals(GroupNode.STILL_LISTED, e.getMessage());
		}
	}

	@Test(timeout = 180000)
	public void groupsComeBackAfterAnotherStart() throws Exception {
		String id = alice.groups().create("Band", "Alice");
		alice.letIn(bob, id, false);
		await("bob is in", () -> bob.member(id));
		alice.groups().send(id, "kept");
		await("bob reads", () -> bob.read(id).contains("kept"));
		bob.restart();
		alice.restart();
		assertEquals("Alice:kept|", bob.read(id));
		assertEquals("Alice:kept|", alice.read(id));
		assertTrue(alice.member(id) && bob.member(id));
	}
}
