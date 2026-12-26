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
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import screept.crypter.engine.CryptoException;

/**
 * What a member gives to somebody to bring them in: the group (id and name), the relay if the group has one, and a normal
 * SCPT-Link invite of that member so the newcomer can connect to them. Short enough for a QR code. It carries no key: whoever has
 * it can ask to join, and a member still has to accept the request.
 */
public final class GroupInvite {

	public static final String PREFIX = "scpt-group:1:";
	private static final int MAGIC = 0x53474931; // SGI1

	private final byte[] groupId;
	private final String name;
	private final String relay;
	private final String linkInvite;

	public GroupInvite(byte[] groupId, String name, String relay, String linkInvite) {
		this.groupId = groupId.clone();
		this.name = name;
		this.relay = relay == null ? "" : relay;
		this.linkInvite = linkInvite == null ? "" : linkInvite;
	}

	public byte[] groupId() {
		return groupId.clone();
	}

	public String name() {
		return ShownName.of(name);
	}

	public String relay() {
		return relay;
	}

	/** The text of the SCPT-Link invite of the member who made this one, or empty */
	public String linkInvite() {
		return linkInvite;
	}

	public String toText() {
		try {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			DataOutputStream data = new DataOutputStream(out);
			data.writeInt(MAGIC);
			data.write(groupId);
			writeString(data, name);
			writeString(data, relay);
			writeString(data, linkInvite);
			return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	public static GroupInvite parse(String text) throws CryptoException {
		try {
			String t = text == null ? "" : text.replaceAll("\\s+", "");
			if (!t.startsWith(PREFIX)) {
				throw new CryptoException("This is not a group invite");
			}
			DataInputStream in = new DataInputStream(new ByteArrayInputStream(Base64.getUrlDecoder().decode(t.substring(PREFIX.length()))));
			if (in.readInt() != MAGIC) {
				throw new CryptoException("This is not a group invite");
			}
			byte[] id = new byte[GroupEvent.ID_BYTES];
			in.readFully(id);
			String name = readString(in);
			String relay = readString(in);
			String link = readString(in);
			if (in.available() != 0) {
				throw new CryptoException("This is not a group invite");
			}
			return new GroupInvite(id, name, relay, link);
		} catch (IOException | IllegalArgumentException e) {
			throw new CryptoException("This is not a group invite");
		}
	}

	private static void writeString(DataOutputStream out, String s) throws IOException {
		byte[] b = s.getBytes(StandardCharsets.UTF_8);
		out.writeShort(b.length);
		out.write(b);
	}

	private static String readString(DataInputStream in) throws IOException {
		byte[] b = new byte[in.readUnsignedShort()];
		in.readFully(b);
		return new String(b, StandardCharsets.UTF_8);
	}
}
