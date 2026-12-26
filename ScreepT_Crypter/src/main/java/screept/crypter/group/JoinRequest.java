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
import java.security.GeneralSecurityException;
import java.util.Arrays;

import screept.crypter.engine.GroupCrypto;

/**
 * What somebody gives the member who invites them: who they are (the identity key of their SCPT-Link, which the inviter sees
 * authenticated on the direct connection), the keys they will use in the group, the name, and whether they want to read the
 * history. Signed with the group signing key: it proves they hold it and that they consent, and travels inside the ADD event.
 */
public final class JoinRequest {

	private static final int MAGIC = 0x534A5232; // SJR2
	static final int MAX_NAME = 60;

	final byte[] groupId;
	/** Identity key of the candidate's SCPT-Link: what tells a returning member from a new one */
	final byte[] identity;
	final byte[] signPublic;
	final byte[] boxPublic;
	final String name;
	final boolean wantHistory;
	private final byte[] raw;

	private JoinRequest(byte[] groupId, byte[] identity, byte[] signPublic, byte[] boxPublic, String name, boolean wantHistory, byte[] raw) {
		this.groupId = groupId;
		this.identity = identity;
		this.signPublic = signPublic;
		this.boxPublic = boxPublic;
		this.name = name;
		this.wantHistory = wantHistory;
		this.raw = raw;
	}

	public static JoinRequest create(byte[] groupId, byte[] identity, GroupKeys keys, String name, boolean wantHistory) throws IOException {
		String shown = name == null ? "" : name.length() > MAX_NAME ? name.substring(0, MAX_NAME) : name;
		byte[] part = body(groupId, identity, keys.signPublic(), keys.boxPublic(), shown, wantHistory);
		byte[] signature = keys.sign(part);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		DataOutputStream data = new DataOutputStream(out);
		data.write(part);
		data.writeShort(signature.length);
		data.write(signature);
		return new JoinRequest(groupId, identity, keys.signPublic(), keys.boxPublic(), shown, wantHistory, out.toByteArray());
	}

	private static byte[] body(byte[] groupId, byte[] identity, byte[] signPublic, byte[] boxPublic, String name, boolean wantHistory)
			throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		DataOutputStream data = new DataOutputStream(out);
		data.writeInt(MAGIC);
		data.write(groupId);
		data.write(identity);
		data.writeShort(signPublic.length);
		data.write(signPublic);
		data.write(boxPublic);
		byte[] utf = name.getBytes(StandardCharsets.UTF_8);
		data.writeShort(utf.length);
		data.write(utf);
		data.writeBoolean(wantHistory);
		return out.toByteArray();
	}

	/** Reads it and checks the signature with the key it carries; throws if it is not valid */
	public static JoinRequest parse(byte[] raw) throws IOException {
		DataInputStream in = new DataInputStream(new ByteArrayInputStream(raw));
		if (in.readInt() != MAGIC) {
			throw new IOException("Not a join request");
		}
		byte[] groupId = new byte[GroupEvent.ID_BYTES];
		in.readFully(groupId);
		byte[] identity = new byte[32];
		in.readFully(identity);
		byte[] signPublic = new byte[in.readUnsignedShort()];
		in.readFully(signPublic);
		byte[] boxPublic = new byte[32];
		in.readFully(boxPublic);
		int nameLength = in.readUnsignedShort();
		if (nameLength > MAX_NAME * 4) {
			throw new IOException("Name too long");
		}
		byte[] utf = new byte[nameLength];
		in.readFully(utf);
		boolean wantHistory = in.readBoolean();
		byte[] signature = new byte[in.readUnsignedShort()];
		in.readFully(signature);
		if (in.available() != 0) {
			throw new IOException("Trailing bytes");
		}
		String name = new String(utf, StandardCharsets.UTF_8);
		byte[] part = body(groupId, identity, signPublic, boxPublic, name, wantHistory);
		try {
			if (!SignPublic.parse(signPublic).verify(part, signature)) {
				throw new IOException("Bad signature");
			}
		} catch (GeneralSecurityException e) {
			throw new IOException("Bad key", e);
		}
		JoinRequest request = new JoinRequest(groupId, identity, signPublic, boxPublic, name, wantHistory, raw.clone());
		if (!Arrays.equals(request.raw, raw)) {
			throw new IOException("Not the canonical form");
		}
		return request;
	}

	public byte[] raw() {
		return raw.clone();
	}

	public static final String PREFIX = "scpt-group-join:1:";

	/** To send by message to a member: too long for a QR code (the post-quantum key alone is 1952 bytes) */
	public String toText() {
		return PREFIX + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
	}

	public static JoinRequest fromText(String text) throws IOException {
		String t = text == null ? "" : text.replaceAll("\\s+", "");
		if (!t.startsWith(PREFIX)) {
			throw new IOException("This is not a join request");
		}
		try {
			return parse(java.util.Base64.getUrlDecoder().decode(t.substring(PREFIX.length())));
		} catch (IllegalArgumentException e) {
			throw new IOException("This is not a join request");
		}
	}

	/**
	 * Five groups of five digits derived from the keys in the request. A request that comes as a message is not tied to a live
	 * connection: the member compares this code with the one the candidate reads out (the candidate sees it too), so a request
	 * swapped on the way is noticed.
	 */
	public String safetyCode() {
		byte[] h = GroupCrypto.sha256(concat("SCPT-Group/join/v1".getBytes(StandardCharsets.US_ASCII), identity, signPublic));
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < 5; i++) {
			int v = ((h[3 * i] & 0xff) << 16) | ((h[3 * i + 1] & 0xff) << 8) | (h[3 * i + 2] & 0xff);
			sb.append(i == 0 ? "" : " ").append(String.format("%05d", v % 100000));
		}
		return sb.toString();
	}

	private static byte[] concat(byte[]... parts) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		for (byte[] p : parts) {
			out.write(p, 0, p.length);
		}
		return out.toByteArray();
	}

	/** The id the candidate will have in the group: the same for every copy of the request */
	public byte[] digest() {
		return screept.crypter.engine.GroupCrypto.sha256(signPublic);
	}

	public byte[] groupId() {
		return groupId.clone();
	}

	public byte[] identity() {
		return identity.clone();
	}

	/** To show; the signed one stays as it was written */
	public String name() {
		return ShownName.of(name);
	}

	public boolean wantsHistory() {
		return wantHistory;
	}

	byte[] memberId() {
		return GroupCrypto.sha256(signPublic);
	}
}
