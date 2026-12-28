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
package screept.crypter.group.relay;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import org.junit.Test;

import screept.crypter.group.GroupNode;
import screept.crypter.group.GroupTarget;

public class RelayStoreTest {

	private static final byte[] NOTHING = new byte[0];

	private static File folder() throws Exception {
		return Files.createTempDirectory("relay-store").toFile();
	}

	@Test
	public void twoMembersBringingTheSameNewGroupTogetherLoseNothing() throws Exception {
		GroupNode a = GroupNode.create("G", "A", new byte[32]);
		List<byte[]> first = a.missingFor(NOTHING);
		a.send("one");
		List<byte[]> all = a.missingFor(NOTHING);
		File dir = folder();
		RelayStore store = new RelayStore(dir);
		GroupTarget one = store.holder(a.groupId()), two = store.holder(a.groupId()); // both arrive before anything is stored
		assertEquals(all.size(), one.receive(all));
		two.receive(first);
		assertEquals(all.size(), store.holder(a.groupId()).missingFor(NOTHING).size());
		assertEquals("on disk too", all.size(), new RelayStore(dir).holder(a.groupId()).missingFor(NOTHING).size());
	}

	@Test
	public void aFullRelayTakesNothingNewAndKeepsWhatItHas() throws Exception {
		GroupNode a = GroupNode.create("G", "A", new byte[32]);
		List<byte[]> created = a.missingFor(NOTHING);
		long size = 0;
		for (byte[] b : created) {
			size += b.length;
		}
		RelayStore store = new RelayStore(folder(), size + 10);
		assertEquals(created.size(), store.holder(a.groupId()).receive(created));
		a.send("one more");
		assertEquals(0, store.holder(a.groupId()).receive(a.missingFor(store.holder(a.groupId()).have())));
		assertEquals(created.size(), store.holder(a.groupId()).missingFor(NOTHING).size());
		assertEquals(0, store.holder(new byte[32]).receive(GroupNode.create("H", "B", new byte[32]).missingFor(NOTHING)));
		assertEquals(1, store.groupCount());
	}

	@Test
	public void aPidLeftByADeadRelayIsNotTouched() throws Exception {
		File dir = folder();
		File pid = new File(dir, "relay.pid");
		Files.write(pid.toPath(), "999999999".getBytes(StandardCharsets.US_ASCII));
		assertTrue("started by an older version", GroupRelayLauncher.mayBeRunning(dir));
		Files.write(new File(dir, "relay.lock").toPath(), NOTHING);
		assertFalse(GroupRelayLauncher.mayBeRunning(dir));
		assertFalse(GroupRelayLauncher.stop(dir));
		assertFalse("forgotten", pid.exists());
	}

	@Test
	public void theFileOnlyGrowsAndACutTailLosesOnlyItself() throws Exception {
		File dir = folder();
		GroupNode a = GroupNode.create("G", "A", new byte[32]);
		RelayStore store = new RelayStore(dir);
		File file = null;
		long before = 0;
		for (int i = 0; i < 5; i++) {
			a.send("text " + i);
			assertTrue(store.holder(a.groupId()).receive(a.missingFor(NOTHING)) > 0);
			file = dir.listFiles((d, n) -> n.endsWith(".grp"))[0];
			assertTrue(file.length() > before);
			before = file.length();
		}
		int all = a.missingFor(NOTHING).size();
		assertEquals(0, store.holder(a.groupId()).receive(a.missingFor(NOTHING)));
		assertEquals("what is known is not written again", before, file.length());
		assertEquals(all, new RelayStore(dir).holder(a.groupId()).missingFor(NOTHING).size());
		try (java.io.RandomAccessFile cut = new java.io.RandomAccessFile(file, "rw")) {
			cut.setLength(before - 5);
		}
		RelayStore again = new RelayStore(dir);
		assertTrue(again.holder(a.groupId()).missingFor(NOTHING).size() >= all - 1);
		again.holder(a.groupId()).receive(a.missingFor(NOTHING));
		assertEquals(all, new RelayStore(dir).holder(a.groupId()).missingFor(NOTHING).size());
		assertTrue(file.setLastModified(System.currentTimeMillis() - 200L * 86400000));
		assertEquals("a group nobody uses goes away", 0, new RelayStore(dir).groupCount());
	}

	@Test
	public void oneAddressCannotFillTheRelay() throws Exception {
		RelayStore store = new RelayStore(folder());
		int kept = 0;
		for (int i = 0; i < RelayStore.MAX_NEW_A_DAY + 5; i++) {
			GroupNode g = GroupNode.create("G" + i, "A", new byte[32]);
			screept.crypter.group.GroupTarget t = store.holder(g.groupId(), "somebody");
			kept += t != null && t.receive(g.missingFor(NOTHING)) > 0 ? 1 : 0;
		}
		assertEquals(RelayStore.MAX_NEW_A_DAY, kept);
		assertTrue("the others go on", store.holder(GroupNode.create("G", "B", new byte[32]).groupId(), "another") != null);
		screept.crypter.link.RelayGuests guests = new screept.crypter.link.RelayGuests(2, 10);
		java.net.InetAddress far = java.net.InetAddress.getByName("198.51.100.7");
		assertTrue(guests.enters(far) && guests.enters(far) && !guests.enters(far));
		guests.left(far);
		assertTrue(guests.enters(far) && guests.enters(java.net.InetAddress.getByName("198.51.100.8")));
	}
}
