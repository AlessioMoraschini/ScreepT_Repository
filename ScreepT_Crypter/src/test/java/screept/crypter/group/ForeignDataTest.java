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
import static org.junit.Assert.fail;

import java.io.IOException;
import java.util.Arrays;

import org.junit.Test;

/** What members and strangers send: names that try to be a page, data that never ends */
public class ForeignDataTest {

	private static final String PAGE = "<html><img src=http://1.2.3.4/a>";

	@Test
	public void aNameIsNeverAPage() throws Exception {
		assertEquals("\u2039html>\u2039img src=http://1.2.3.4/a>", ShownName.of(PAGE));
		assertEquals("Anna Rossi", ShownName.of(" Anna\nRossi\u202e"));
		assertEquals("", ShownName.of(null));
		byte[] id = new byte[32];
		GroupNode a = GroupNode.create(PAGE, PAGE, id);
		assertFalse(a.groupName(), a.groupName().contains("<"));
		assertFalse(a.nameOf(id), a.nameOf(id).contains("<"));
		byte[] other = new byte[32];
		other[0] = 1;
		JoinRequest request = GroupNode.forJoining(a.groupId(), PAGE, other).joinRequest(false);
		assertFalse(request.name(), request.name().contains("<"));
		assertFalse(GroupInvite.parse(new GroupInvite(a.groupId(), PAGE, "", "").toText()).name().contains("<"));
	}

	@Test
	public void dataWithoutAnEndIsStopped() throws Exception {
		for (int kind : new int[] { GroupSync.EVENT, GroupSync.HAVE }) {
			GroupSync sync = new GroupSync(frame -> { }, id -> null, null);
			byte[] frame = new byte[16000];
			frame[0] = (byte) kind;
			frame[35] = 1; // HAVE: a part that is never the last one
			frame[37] = 9;
			long sent = 0;
			try {
				while (sent < 2 * GroupSync.MAX_PENDING_BYTES) {
					sync.onFrame(frame);
					sent += frame.length;
				}
				fail("kind " + kind + " fills the memory");
			} catch (IOException expected) {
				// the connection is closed
			}
		}
	}

	@Test
	public void manyCompleteRoundsAreFine() throws Exception {
		GroupSync sync = new GroupSync(frame -> { }, id -> null, null);
		byte[] event = new byte[16000];
		event[0] = GroupSync.EVENT;
		byte[] end = Arrays.copyOf(new byte[] { GroupSync.END }, 33);
		for (long sent = 0; sent < 2 * GroupSync.MAX_PENDING_BYTES; sent += event.length) {
			sync.onFrame(event);
			sync.onFrame(end);
		}
	}
}
