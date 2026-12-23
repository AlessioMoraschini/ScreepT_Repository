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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * What is kept of a group after deleting it: only the news "I left", with the (sealed) events it builds on, until somebody of the group has
 * it. No key is kept, so nothing of the conversation can be read from here. Without it the others would go on seeing a member who is
 * gone, and that person could not be let in again.
 */
public final class GroupFarewell implements GroupTarget {

	private static final long KEEP_MILLIS = 60L * 24 * 3600 * 1000;

	private final GroupLog log;
	private final byte[] leaveId;
	private final long since;
	private volatile boolean delivered;

	private GroupFarewell(GroupLog log, byte[] leaveId, long since) {
		this.log = log;
		this.leaveId = leaveId;
		this.since = since;
	}

	static GroupFarewell of(GroupLog source, byte[] memberId) {
		GroupLog copy = new GroupLog(source.groupId());
		byte[] leave = null;
		for (GroupEvent event : source.all()) {
			copy.add(event);
			if (event.type == GroupEvent.LEAVE && Arrays.equals(event.author, memberId)) {
				leave = event.id();
			}
		}
		copy.markVerified(source.verifiedIds());
		return leave == null ? null : new GroupFarewell(copy, leave, System.currentTimeMillis());
	}

	public byte[] groupId() {
		return log.groupId();
	}

	/** The relay of the group: it can hand the news over for us */
	public String relay() {
		return log.state().relay;
	}

	/** True when the others have the news, or it is too old to matter: nothing more to keep */
	public boolean isDone() {
		return delivered || System.currentTimeMillis() - since > KEEP_MILLIS;
	}

	public boolean knows(byte[] identity) {
		for (GroupState.Member m : log.state().everyone.values()) {
			if (Arrays.equals(m.identity, identity)) {
				return true;
			}
		}
		return false;
	}

	/** The events, for the same person coming back: the group must know they had left before it lets them in again */
	public List<byte[]> events() {
		return log.missingFor(new byte[0]);
	}

	@Override
	public byte[] have() {
		return log.have();
	}

	@Override
	public List<byte[]> missingFor(byte[] theirHave) {
		for (int i = 0; i + GroupLog.PREFIX <= theirHave.length; i += GroupLog.PREFIX) {
			if (Arrays.equals(Arrays.copyOfRange(theirHave, i, i + GroupLog.PREFIX), Arrays.copyOf(leaveId, GroupLog.PREFIX))) {
				delivered = true;
			}
		}
		return log.missingFor(theirHave);
	}

	/** What happens in the group does not concern us any more */
	@Override
	public int receive(List<byte[]> blobs) {
		return 0;
	}

	public byte[] toBytes() throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		DataOutputStream data = new DataOutputStream(out);
		data.write(log.groupId());
		data.write(leaveId);
		data.writeLong(since);
		List<byte[]> events = events();
		data.writeInt(events.size());
		for (byte[] raw : events) {
			data.writeShort(raw.length);
			data.write(raw);
		}
		return out.toByteArray();
	}

	public static GroupFarewell fromBytes(byte[] bytes) throws IOException {
		DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
		byte[] groupId = new byte[GroupEvent.ID_BYTES];
		in.readFully(groupId);
		byte[] leaveId = new byte[GroupEvent.ID_BYTES];
		in.readFully(leaveId);
		long since = in.readLong();
		List<byte[]> events = new ArrayList<byte[]>();
		int count = in.readInt();
		for (int i = 0; i < count; i++) {
			byte[] raw = new byte[in.readUnsignedShort()];
			in.readFully(raw);
			events.add(raw);
		}
		GroupLog log = new GroupLog(groupId);
		log.receive(events);
		return new GroupFarewell(log, leaveId, since);
	}
}
