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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.GroupCrypto;

/**
 * What is left at the SCPT Link Server for a contact who is not connected. The one who receives makes a random secret and gives it to the
 * contact inside the encrypted session ({@code TYPE_MAILBOX}); from it come the name of the box and the key of the letters, so the
 * server can neither read them nor tell who the box belongs to from its name. The secret changes with the sessions, as the key of the chat does.
 */
final class LinkLetter {

	/** Texts, each with its id and time */
	static final int TEXTS = 1;
	/** Ids of texts that arrived with a letter */
	static final int RECEIVED = 2;
	/** "I am here and cannot reach you: call me" */
	static final int KNOCK = 3;
	/** One frame of a line (its type, then its content), for who has no line now: "delete that text", "leave me no more letters" */
	static final int FRAME = 4;
	/** What we have of the groups we share, in short: who has something else asks for a line */
	static final int GROUPS = 5;

	static final int SECRET_BYTES = 32;
	static final int ID_BYTES = 16;
	/** Texts in one letter, all together */
	static final int MAX_BYTES = 30000;
	private static final int HEAD = 13;
	/** The size of a letter shows only one of these */
	private static final int[] SIZES = { 256, 512, 1024, 2048, 4096, 8192, 16384, 32768 };

	final int kind;
	final long time;
	final byte[] content;

	private LinkLetter(int kind, long time, byte[] content) {
		this.kind = kind;
		this.time = time;
		this.content = content;
	}

	private static byte[] derive(String label, byte[] secret) {
		byte[] name = ("SCPT-Link/" + label + "/v1|").getBytes(StandardCharsets.US_ASCII);
		byte[] all = java.util.Arrays.copyOf(name, name.length + secret.length);
		System.arraycopy(secret, 0, all, name.length, secret.length);
		return GroupCrypto.sha256(all);
	}

	/** The name of the box: who knows it can take the letters, so it is told only to the server they are taken from */
	static byte[] box(byte[] secret) {
		return derive("letter-box", secret);
	}

	static byte[] seal(byte[] secret, int kind, long time, byte[] content) throws CryptoException {
		int size = -1;
		for (int i = SIZES.length - 1; i >= 0 && SIZES[i] >= HEAD + content.length; i--) {
			size = SIZES[i];
		}
		if (size < 0) {
			throw new CryptoException("The letter is too long");
		}
		java.nio.ByteBuffer plain = java.nio.ByteBuffer.allocate(size); // the rest stays zero
		plain.put((byte) kind).putLong(time).putInt(content.length).put(content);
		return GroupCrypto.seal(derive("letter-key", secret), plain.array());
	}

	/** @return null when it was not made with this secret, or is damaged */
	static LinkLetter open(byte[] secret, byte[] sealed) {
		try {
			java.nio.ByteBuffer plain = java.nio.ByteBuffer.wrap(GroupCrypto.open(derive("letter-key", secret), sealed));
			int kind = plain.get();
			long time = plain.getLong();
			int length = plain.getInt();
			if (length < 0 || length > plain.remaining()) {
				return null;
			}
			byte[] content = new byte[length];
			plain.get(content);
			return new LinkLetter(kind, time, content);
		} catch (CryptoException | RuntimeException e) {
			return null;
		}
	}

	// ------------------------------------------------------------------------------------------- one text with its id

	/** A text as it travels, in a letter or on the line: the same id both ways, so that it is shown once */
	static final class Note {
		final String id;
		final long time;
		final String text;

		Note(String id, long time, String text) {
			this.id = id;
			this.time = time;
			this.text = text;
		}

		byte[] toBytes() {
			byte[] words = text.getBytes(StandardCharsets.UTF_8);
			return java.nio.ByteBuffer.allocate(ID_BYTES + 8 + words.length).put(bytes(id)).putLong(time).put(words).array();
		}

		static Note of(byte[] data) {
			if (data.length < ID_BYTES + 8) {
				return null;
			}
			java.nio.ByteBuffer b = java.nio.ByteBuffer.wrap(data);
			byte[] id = new byte[ID_BYTES];
			b.get(id);
			long time = b.getLong();
			return new Note(LinkContact.hex(id), time, new String(data, ID_BYTES + 8, data.length - ID_BYTES - 8, StandardCharsets.UTF_8));
		}
	}

	static byte[] texts(List<Note> notes) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		DataOutputStream data = new DataOutputStream(out);
		try {
			for (Note n : notes) {
				byte[] one = n.toBytes();
				data.writeInt(one.length);
				data.write(one);
			}
		} catch (IOException e) {
			throw new IllegalStateException(e); // in memory
		}
		return out.toByteArray();
	}

	List<Note> notes() {
		List<Note> all = new ArrayList<Note>();
		DataInputStream in = new DataInputStream(new ByteArrayInputStream(content));
		try {
			while (in.available() > 0) {
				int length = in.readInt();
				if (length < 0 || length > in.available()) {
					break;
				}
				byte[] one = new byte[length];
				in.readFully(one);
				Note n = Note.of(one);
				if (n != null) {
					all.add(n);
				}
			}
		} catch (IOException e) {
			// cut short: what is whole is good
		}
		return all;
	}

	static byte[] ids(List<String> ids) {
		java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(ids.size() * ID_BYTES);
		for (String id : ids) {
			b.put(bytes(id));
		}
		return b.array();
	}

	static List<String> idsOf(byte[] content) {
		List<String> all = new ArrayList<String>();
		for (int i = 0; i + ID_BYTES <= content.length; i += ID_BYTES) {
			all.add(LinkContact.hex(java.util.Arrays.copyOfRange(content, i, i + ID_BYTES)));
		}
		return all;
	}

	static byte[] bytes(String hex) {
		byte[] out = new byte[hex.length() / 2];
		for (int i = 0; i < out.length; i++) {
			out[i] = (byte) Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
		}
		return out;
	}
}
