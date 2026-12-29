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
package screept.crypter.group;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.junit.Test;

/** The group engine without any network: nodes "meet" by handing each other what they lack, like two members connecting */
public class GroupNodeTest {

	private static byte[] identity(int n) {
		byte[] id = new byte[32];
		Arrays.fill(id, (byte) n);
		return id;
	}

	/** {@code inviter} brings in a new member, as the link does: the new one gives a request, the inviter publishes it */
	private static GroupNode invite(GroupNode inviter, String name, int identity, boolean wantHistory) throws Exception {
		GroupNode guest = GroupNode.forJoining(inviter.groupId(), name, identity(identity));
		inviter.addMember(guest.joinRequest(wantHistory), identity(identity));
		GroupNode.meet(inviter, guest);
		return guest;
	}

	private static List<String> ids(List<GroupEvent> events) {
		List<String> out = new ArrayList<String>();
		for (GroupEvent e : events) {
			out.add(e.idHex());
		}
		return out;
	}

	private static String texts(GroupNode node) {
		StringBuilder out = new StringBuilder();
		for (GroupNode.Line line : node.messages()) {
			out.append(line.author).append(':').append(line.text == null ? "?" : line.text).append('|');
		}
		return out.toString();
	}

	@Test
	public void membersWriteAndReadAfterMeeting() throws Exception {
		GroupNode a = GroupNode.create("Band", "Ann", identity(1));
		GroupNode b = invite(a, "Bob", 2, false);
		assertTrue(b.isMember());
		a.send("ciao \u00e8 un \u2615");
		GroupNode.meet(a, b);
		b.send("ok");
		GroupNode.meet(a, b);
		assertEquals("Ann:ciao \u00e8 un \u2615|Bob:ok|", texts(a));
		assertEquals(texts(a), texts(b));
		assertEquals("Band", b.groupName());
		assertEquals(Arrays.asList("Ann", "Bob"), a.memberNames());
	}

	@Test
	public void onlyTheAuthorTakesBackAMessageForEverybody() throws Exception {
		GroupNode a = GroupNode.create("G", "A", identity(1));
		GroupNode b = invite(a, "B", 2, false);
		a.send("one");
		a.send("two");
		GroupNode.meet(a, b);
		int read = b.readableFromOthers();
		String two = b.messages().get(1).id;
		try {
			b.withdraw(two);
			fail("not B's message");
		} catch (IOException expected) {
			assertEquals("A:one|A:two|", texts(b));
		}
		a.withdraw(two);
		a.withdraw(two);
		GroupNode.meet(a, b);
		assertEquals("A:one|", texts(a));
		assertEquals("A:one|", texts(b));
		assertEquals("one", b.lastMessage().text);
		assertEquals("what was counted as read stays so", read, b.readableFromOthers());
		b.send("three");
		GroupNode.meet(a, b);
		assertEquals("A:one|B:three|", texts(GroupNode.restore(a.snapshot())));
	}

	@Test
	public void aMessageHiddenHereStaysForTheOthers() throws Exception {
		GroupNode a = GroupNode.create("G", "A", identity(1));
		GroupNode b = invite(a, "B", 2, false);
		a.send("one");
		a.send("two");
		GroupNode.meet(a, b);
		b.hide(b.messages().get(0).id);
		GroupNode.meet(a, b);
		assertEquals("A:two|", texts(GroupNode.restore(b.snapshot())));
		assertEquals("A:one|A:two|", texts(a));
		byte[] before = Arrays.copyOf(a.snapshot(), a.snapshot().length - 4); // as written until 0.9.133
		assertEquals("A:one|A:two|", texts(GroupNode.restore(before)));
	}

	@Test
	public void newsTravelThroughMembersWhoNeverMetTheAuthor() throws Exception {
		GroupNode a = GroupNode.create("G", "A", identity(1));
		GroupNode b = invite(a, "B", 2, false);
		GroupNode c = invite(a, "C", 3, false);
		GroupNode.meet(b, c);
		b.send("from B");
		GroupNode.meet(a, b); // A is the only one who met B
		GroupNode.meet(a, c); // C gets B's message from A
		assertTrue(texts(c).contains("B:from B"));
		assertEquals(texts(a), texts(c));
	}

	@Test
	public void historyOnJoinNeedsHalfOfTheMembersVotingOverTime() throws Exception {
		GroupNode creator = GroupNode.create("G", "Creator", identity(1));
		GroupNode b = invite(creator, "B", 2, false);
		GroupNode c = invite(creator, "C", 3, false);
		GroupNode d = invite(creator, "D", 4, false);
		GroupNode e = invite(creator, "E", 5, false);
		GroupNode[] old = { creator, b, c, d, e };
		for (GroupNode x : old) {
			for (GroupNode y : old) {
				GroupNode.meet(x, y);
			}
		}
		creator.send("old one");
		GroupNode.meet(creator, b);
		b.send("old two");
		for (GroupNode x : old) {
			GroupNode.meet(creator, x);
		}

		// A is invited by B and asks for the history: 5 others, half of them = 3 approvals
		GroupNode a = invite(b, "A", 6, true);
		assertTrue(a.isMember());
		b.send("after A");
		GroupNode.meet(a, b);
		assertEquals("A reads what comes after, not what came before", "Creator:?|B:?|B:after A|", texts(a));
		assertTrue("B let A in knowing that A wants the history: not asked twice", b.decisions().isEmpty());
		assertEquals(3, a.myHistoryRequest().required);
		assertEquals("B's yes counts as one", 1, a.myHistoryRequest().approvals);
		String request = a.myHistoryRequest().id;

		// A goes away. C meets B, then D meets C: A is not there
		GroupNode.meet(b, c);
		assertEquals("C sees the request and B's vote", 1, c.decisions().get(0).approvals);
		c.approve(request);
		GroupNode.meet(c, d);
		d.approve(request); // third vote: approved, D (who voted) publishes the keys
		assertTrue(d.messages().size() >= 3);
		assertEquals("A has not heard yet", "Creator:?|B:?|B:after A|", texts(a));

		GroupNode.meet(a, d); // A comes back and meets only D
		assertEquals("Creator:old one|B:old two|B:after A|", texts(a));
	}

	@Test
	public void historyLaterNeedsFourApprovalsOrAllTheOthers() throws Exception {
		GroupNode a = GroupNode.create("G", "A", identity(1));
		GroupNode b = invite(a, "B", 2, false);
		GroupNode c = invite(a, "C", 3, false);
		GroupNode.meet(b, c);
		a.send("before D");
		GroupNode.meet(a, b);
		GroupNode.meet(a, c);
		GroupNode d = invite(a, "D", 4, false); // does not ask for the past
		GroupNode.meet(d, b);
		GroupNode.meet(d, c);
		assertEquals("D cannot read it", "A:?|", texts(d));
		d.requestHistory();
		GroupNode.meet(d, a);
		List<GroupNode.Decision> asked = a.decisions();
		assertEquals("only 3 others: all of them, not 4", 3, asked.get(0).required);
		a.approve(asked.get(0).id);
		GroupNode.meet(a, d);
		assertEquals("A:?|", texts(d));
		GroupNode.meet(a, b);
		b.approve(asked.get(0).id);
		GroupNode.meet(b, c);
		c.approve(asked.get(0).id);
		GroupNode.meet(c, d);
		assertEquals("A:before D|", texts(d));
	}

	@Test
	public void whoLeavesCannotReadWhatFollowsAndNeedsHalfToComeBack() throws Exception {
		GroupNode a = GroupNode.create("G", "A", identity(1));
		GroupNode b = invite(a, "B", 2, false);
		GroupNode c = invite(a, "C", 3, false);
		GroupNode.meet(b, c);
		GroupNode.meet(a, c);
		b.leave();
		GroupNode.meet(a, b);
		GroupNode.meet(a, c);
		a.send("secret after B left");
		GroupNode.meet(a, b);
		assertFalse(b.isMember());
		assertEquals(1, b.messages().size());
		assertNull("B holds no key of the new epoch", b.messages().get(0).text);
		GroupNode.meet(a, c);
		assertTrue(texts(c).contains("secret after B left"));

		// B comes back with the same identity: needs ceil(2/2) = 1 vote, the inviter counts as one
		GroupNode back = GroupNode.forJoining(a.groupId(), "B again", identity(2));
		c.addMember(back.joinRequest(false), identity(2));
		GroupNode.meet(c, back);
		assertTrue("2 members: one approval is enough and the inviter counts as one", back.isMember());
		GroupNode.meet(a, c);
		assertEquals(Arrays.asList("A", "C", "B again"), a.memberNames());
	}

	@Test
	public void aMemberWhoLeftNeedsMoreThanTheInviterWhenTheGroupIsBigger() throws Exception {
		GroupNode a = GroupNode.create("G", "A", identity(1));
		GroupNode b = invite(a, "B", 2, false);
		GroupNode c = invite(a, "C", 3, false);
		GroupNode d = invite(a, "D", 4, false);
		GroupNode[] all = { a, b, c, d };
		for (GroupNode x : all) {
			for (GroupNode y : all) {
				GroupNode.meet(x, y);
			}
		}
		d.leave();
		GroupNode.meet(a, d);
		GroupNode.meet(a, b);
		GroupNode.meet(a, c); // 3 members: back needs 2 approvals
		GroupNode back = GroupNode.forJoining(a.groupId(), "D2", identity(4));
		b.addMember(back.joinRequest(false), identity(4));
		GroupNode.meet(b, back);
		assertFalse("only the inviter agrees: not yet", back.isMember());
		GroupNode.meet(a, b);
		List<GroupNode.Decision> asked = a.decisions();
		assertEquals(1, asked.size());
		assertTrue(asked.get(0).rejoin);
		a.approve(asked.get(0).id);
		GroupNode.meet(a, b);
		GroupNode.meet(b, back);
		assertTrue(back.isMember());
	}

	@Test
	public void atMostEightMembers() throws Exception {
		GroupNode a = GroupNode.create("G", "A", identity(1));
		for (int i = 2; i <= 8; i++) {
			invite(a, "M" + i, i, false);
		}
		assertEquals(8, a.memberNames().size());
		GroupNode ninth = GroupNode.forJoining(a.groupId(), "N9", identity(9));
		try {
			a.addMember(ninth.joinRequest(false), identity(9));
			fail("full");
		} catch (IOException expected) {
			// ok
		}
	}

	@Test
	public void theRequestMustBeFromWhoIsConnected() throws Exception {
		GroupNode a = GroupNode.create("G", "A", identity(1));
		GroupNode guest = GroupNode.forJoining(a.groupId(), "G", identity(2));
		try {
			a.addMember(guest.joinRequest(false), identity(3));
			fail("another identity");
		} catch (IOException expected) {
			// ok
		}
		assertEquals(1, a.memberNames().size());
	}

	@Test
	public void forgedAndAlteredEventsAreIgnored() throws Exception {
		GroupNode a = GroupNode.create("G", "A", identity(1));
		GroupNode b = invite(a, "B", 2, false);
		GroupNode.meet(a, b);
		a.send("real");
		// somebody outside writes with its own keys
		GroupNode outsider = GroupNode.create("G", "Mallory", identity(9));
		outsider.send("fake");
		List<byte[]> fake = new ArrayList<byte[]>();
		for (byte[] raw : outsider.missingFor(new byte[0])) {
			fake.add(raw);
		}
		b.receive(fake);
		// a real event with one byte changed in its signature
		a.send("second");
		List<byte[]> toB = a.missingFor(b.have());
		byte[] altered = toB.get(toB.size() - 1).clone();
		altered[altered.length - 3] ^= 0x55; // inside the ML-DSA part of the signature
		b.receive(Collections.singletonList(altered));
		byte[] ecAltered = toB.get(toB.size() - 1).clone();
		ecAltered[ecAltered.length - 3400] ^= 0x55; // inside the ECDSA part (the signature starts about 3.4 KB from the end)
		b.receive(Collections.singletonList(ecAltered));
		assertFalse(texts(b).contains("fake"));
		assertFalse(texts(b).contains("second"));
		GroupNode.meet(a, b);
		assertTrue(texts(b).contains("real"));
		assertTrue("the real one is accepted when it arrives intact", texts(b).contains("second"));
	}

	@Test
	public void everybodyGetsTheSameResultWhateverTheOrder() throws Exception {
		GroupNode a = GroupNode.create("G", "A", identity(1));
		GroupNode b = invite(a, "B", 2, false);
		GroupNode c = invite(a, "C", 3, false);
		GroupNode.meet(a, c);
		GroupNode.meet(b, c);
		a.send("one");
		b.send("two");
		c.send("three");
		b.send("four");
		GroupNode.meet(a, b);
		GroupNode.meet(b, c);
		GroupNode.meet(a, c);
		GroupNode.meet(a, b);
		List<byte[]> all = a.missingFor(new byte[0]);
		GroupLog reference = new GroupLog(a.groupId());
		reference.receive(all);
		for (int round = 0; round < 3; round++) {
			Collections.shuffle(all, new Random(round));
			GroupLog shuffled = new GroupLog(a.groupId());
			shuffled.receive(all);
			assertEquals(ids(reference.state().messages), ids(shuffled.state().messages));
			assertEquals(reference.state().members.keySet(), shuffled.state().members.keySet());
			assertEquals(4, ids(shuffled.state().messages).size());
		}
		assertEquals(texts(a), texts(b));
		assertEquals(texts(a), texts(c));
	}

	@Test
	public void aSnapshotBringsTheParticipantBack() throws Exception {
		GroupNode a = GroupNode.create("G", "A", identity(1));
		GroupNode b = invite(a, "B", 2, false);
		a.send("kept");
		GroupNode.meet(a, b);
		GroupNode again = GroupNode.restore(b.snapshot());
		assertTrue(again.isMember());
		assertEquals("A:kept|", texts(again));
		again.send("still works");
		GroupNode.meet(a, again);
		assertEquals("A:kept|B:still works|", texts(a));
		assertNotNull(again.groupName());
	}

	@Test
	public void aRelayThatOnlyStoresEventsLetsNobodyBeOnlineTogether() throws Exception {
		GroupNode creator = GroupNode.create("G", "Creator", identity(1));
		GroupNode b = invite(creator, "B", 2, false);
		GroupNode c = invite(creator, "C", 3, false);
		GroupNode d = invite(creator, "D", 4, false);
		GroupNode.meet(creator, b);
		GroupNode.meet(creator, c);
		GroupNode.meet(creator, d);
		creator.setRelay("relay.example:7000");
		creator.send("old");
		GroupLog relay = new GroupLog(creator.groupId()); // knows no key and no member
		for (GroupNode n : new GroupNode[] { creator, b, c, d }) {
			n.syncWith(relay);
		}
		assertEquals("relay.example:7000", d.relay());

		GroupNode a = invite(b, "A", 5, true); // B brings A in, then each one only ever talks to the relay
		b.syncWith(relay);
		a.syncWith(relay);
		assertEquals("4 others: half = 2", 2, a.myHistoryRequest().required);
		String request = a.myHistoryRequest().id;
		assertEquals("one vote of two (B, who let A in): nothing to read yet", 1, a.myHistoryRequest().approvals);
		assertEquals("Creator:?|", texts(a));
		c.syncWith(relay);
		c.approve(request); // second vote: C publishes the keys
		c.syncWith(relay);
		a.syncWith(relay); // A was not there for any of it, and nobody else was there together
		assertEquals("Creator:old|", texts(a));
		assertTrue("the relay holds the events, nothing else", relay.size() > 9);
	}
}
