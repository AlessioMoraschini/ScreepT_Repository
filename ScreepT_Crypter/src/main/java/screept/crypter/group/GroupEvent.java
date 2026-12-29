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
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import screept.crypter.engine.GroupCrypto;

/**
 * One fact of a group, signed by its author: somebody joined, voted, left, wrote... A group is nothing but the set of these
 * events. Each one names the events its author had seen (parents), so the set is a DAG and everybody puts it in the same order
 * without clocks. The id is the hash of the whole signed event: an opaque blob that anybody (also a relay that cannot read it)
 * can store, hand over and deduplicate by id.
 */
public final class GroupEvent {

	public static final int CREATE = 1;
	public static final int ADD = 2;
	public static final int VOTE = 3;
	public static final int LEAVE = 4;
	public static final int ROTATE = 5;
	public static final int MESSAGE = 6;
	public static final int HISTORY_REQUEST = 7;
	public static final int HISTORY_GRANT = 8;
	/** A setting of the group that everybody shares: the relay (address of an always-on node that only stores events) */
	public static final int SETTINGS = 9;
	/** The author takes back one of their messages: the payload is its id. Older versions keep and hand on the event, and do nothing */
	public static final int WITHDRAW = 10;

	public static final int ID_BYTES = 32;
	public static final int MAX_PARENTS = 8;
	/** Fits in one frame of the secure link */
	public static final int MAX_BYTES = 16000;

	private static final int MAGIC = 0x53474532; // SGE2

	public final int type;
	public final long time;
	public final List<byte[]> parents;
	/** SHA-256 of the signing public key of the author */
	public final byte[] author;
	public final byte[] payload;
	final byte[] signature;
	private final byte[] raw;
	private final byte[] id;
	private final String idHex;

	private GroupEvent(int type, long time, List<byte[]> parents, byte[] author, byte[] payload, byte[] signature, byte[] signedPart)
			throws IOException {
		this.type = type;
		this.time = time;
		this.parents = Collections.unmodifiableList(parents);
		this.author = author;
		this.payload = payload;
		this.signature = signature;
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		DataOutputStream data = new DataOutputStream(out);
		data.write(signedPart);
		data.writeShort(signature.length);
		data.write(signature);
		this.raw = out.toByteArray();
		if (raw.length > MAX_BYTES) {
			throw new IOException("Event too big");
		}
		this.id = GroupCrypto.sha256(raw);
		this.idHex = Hex.of(id);
	}

	private static byte[] signedPart(int type, long time, List<byte[]> parents, byte[] author, byte[] payload) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		DataOutputStream data = new DataOutputStream(out);
		data.writeInt(MAGIC);
		data.writeByte(type);
		data.writeLong(time);
		data.writeByte(parents.size());
		for (byte[] parent : parents) {
			data.write(parent);
		}
		data.write(author);
		data.writeInt(payload.length);
		data.write(payload);
		return out.toByteArray();
	}

	static GroupEvent create(int type, long time, List<byte[]> parents, byte[] author, byte[] payload, GroupKeys keys) throws IOException {
		if (parents.size() > MAX_PARENTS) {
			throw new IOException("Too many parents");
		}
		byte[] part = signedPart(type, time, parents, author, payload);
		return new GroupEvent(type, time, new ArrayList<byte[]>(parents), author, payload, keys.sign(part), part);
	}

	/** Reads an event; the signature is checked later ({@link #verify}), when the key of the author is known */
	public static GroupEvent parse(byte[] raw) throws IOException {
		if (raw == null || raw.length > MAX_BYTES) {
			throw new IOException("Bad event size");
		}
		DataInputStream in = new DataInputStream(new ByteArrayInputStream(raw));
		if (in.readInt() != MAGIC) {
			throw new IOException("Not a group event");
		}
		int type = in.readUnsignedByte();
		long time = in.readLong();
		int count = in.readUnsignedByte();
		if (count > MAX_PARENTS) {
			throw new IOException("Too many parents");
		}
		List<byte[]> parents = new ArrayList<byte[]>();
		for (int i = 0; i < count; i++) {
			byte[] parent = new byte[ID_BYTES];
			in.readFully(parent);
			parents.add(parent);
		}
		byte[] author = new byte[ID_BYTES];
		in.readFully(author);
		int length = in.readInt();
		if (length < 0 || length > raw.length) {
			throw new IOException("Bad payload size");
		}
		byte[] payload = new byte[length];
		in.readFully(payload);
		byte[] signature = new byte[in.readUnsignedShort()];
		in.readFully(signature);
		if (in.available() != 0) {
			throw new IOException("Trailing bytes");
		}
		GroupEvent event = new GroupEvent(type, time, parents, author, payload, signature, signedPart(type, time, parents, author, payload));
		if (!java.util.Arrays.equals(event.raw, raw)) {
			throw new IOException("Not the canonical form");
		}
		return event;
	}

	boolean verify(SignPublic key) {
		try {
			return key.verify(signedPart(type, time, parents, author, payload), signature);
		} catch (IOException e) {
			return false;
		}
	}

	public byte[] raw() {
		return raw.clone();
	}

	public byte[] id() {
		return id.clone();
	}

	public String idHex() {
		return idHex;
	}

	@Override
	public String toString() {
		return "GroupEvent[" + type + " " + idHex.substring(0, 8) + "]";
	}
}
