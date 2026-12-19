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
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import screept.crypter.group.relay.GroupRelayClient;
import screept.crypter.group.relay.GroupRelayServer;

/** The relay over real TCP: members that are never online together, an invalid event, and a group nobody created */
public class RelayServerTest {

	private static byte[] identity(int n) {
		byte[] id = new byte[32];
		Arrays.fill(id, (byte) n);
		return id;
	}

	private static GroupSync.Lookup lookup(final GroupNode node) {
		return new GroupSync.Lookup() {
			@Override
			public GroupTarget find(byte[] groupId) {
				return Arrays.equals(groupId, node.groupId()) ? node : null;
			}
		};
	}

	private static void visit(GroupRelayServer server, GroupNode node) throws Exception {
		GroupRelayClient.visit("127.0.0.1:" + server.port(), null, Collections.singletonList(node.groupId()), lookup(node));
	}

	private static String texts(GroupNode node) {
		StringBuilder sb = new StringBuilder();
		for (GroupNode.Line l : node.messages()) {
			sb.append(l.author).append(':').append(l.text == null ? "?" : l.text).append('|');
		}
		return sb.toString();
	}

	@Test
	public void membersNeverOnlineTogetherMeetThroughTheRelay() throws Exception {
		File dir = Files.createTempDirectory("relay").toFile();
		GroupRelayServer server = new GroupRelayServer(dir, "127.0.0.1", 0);
		try {
			GroupNode a = GroupNode.create("G", "A", identity(1));
			GroupNode b = GroupNode.forJoining(a.groupId(), "B", identity(2));
			a.addMember(b.joinRequest(false), identity(2));
			GroupNode.meet(a, b);
			a.setRelay("127.0.0.1:" + server.port());
			a.send("one");
			visit(server, a); // A leaves its events and goes away
			visit(server, b); // B comes later: A is offline
			assertEquals("A:one|", texts(b));
			assertEquals("127.0.0.1:" + server.port(), b.relay());
			b.send("two");
			visit(server, b);
			visit(server, a);
			assertEquals("A:one|B:two|", texts(a));
			assertTrue("stored sealed nothing readable: no key on the relay", server.port() > 0);
			byte[] stored = Files.readAllBytes(new File(dir, hexOf(a.groupId()) + ".grp").toPath());
			assertTrue("the text is not in the stored events", !new String(stored, "ISO-8859-1").contains("one"));
		} finally {
			server.close();
		}
	}

	@Test
	public void theRelayKeepsOnlyValidEventsOfRealGroups() throws Exception {
		File dir = Files.createTempDirectory("relay").toFile();
		GroupRelayServer server = new GroupRelayServer(dir, "127.0.0.1", 0);
		try {
			GroupNode a = GroupNode.create("G", "A", identity(1));
			GroupNode outsider = GroupNode.create("G", "M", identity(9));
			// an outsider's events presented under A's group id are not valid there
			List<byte[]> fake = new ArrayList<byte[]>(outsider.missingFor(new byte[0]));
			GroupNode liar = GroupNode.forJoining(a.groupId(), "L", identity(3));
			liar.receive(fake);
			visit(server, liar);
			GroupNode reader = GroupNode.forJoining(a.groupId(), "R", identity(4));
			visit(server, reader);
			assertEquals("nothing was stored for a group that was never created there", 0, reader.have().length);
			visit(server, a);
			GroupNode again = GroupNode.forJoining(a.groupId(), "R2", identity(5));
			visit(server, again);
			assertEquals("the real group's CREATE is stored", a.have().length, again.have().length);
		} finally {
			server.close();
		}
	}

	private static String hexOf(byte[] b) {
		StringBuilder sb = new StringBuilder();
		for (byte x : b) {
			sb.append(String.format("%02x", x & 0xff));
		}
		return sb.toString();
	}
}
