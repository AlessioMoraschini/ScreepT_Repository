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
import java.io.EOFException;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.Identity;
import screept.crypter.engine.SecureLink;

/**
 * The saved conversations, one per contact, next to the chat state (never in the application folder). Every record, and
 * every attached file, is sealed on its own with a key derived from the private key of the identity ({@link
 * SecureLink#historyKey}); the log only grows, so saving costs what is new, not the whole conversation. All text is UTF-8.
 * A cut or damaged tail (power loss while writing) is skipped: what came before it is kept.
 */
public final class LinkHistory {

	/** One line of a conversation: a text, or a file with its bytes. */
	public static final class Entry {
		public final boolean mine;
		public final long time;
		/** The text; empty for a file. */
		public final String text;
		/** Null for a text. */
		public final String fileName;
		/** The bytes of the file; null for a text, or when the sealed copy of the file is missing. */
		public final byte[] data;

		public Entry(boolean mine, long time, String text, String fileName, byte[] data) {
			this.mine = mine;
			this.time = time;
			this.text = text == null ? "" : text;
			this.fileName = fileName;
			this.data = data;
		}

		public boolean isFile() {
			return fileName != null;
		}
	}

	/** Called after each entry of a save: {@code done} of {@code total}. */
	public interface Progress {
		void step(int done, int total);
	}

	private static final int KIND_TEXT = 1;
	private static final int KIND_FILE = 2;
	private static final int MAX_RECORD = 64 * 1024 * 1024;
	private static final SecureRandom RANDOM = new SecureRandom();

	private final File dir;
	private final byte[] key;

	public LinkHistory(File dir, Identity me) {
		this.dir = dir;
		this.key = SecureLink.historyKey(me);
	}

	private static String prefix(String contactId) {
		return "link_chat_" + contactId.substring(0, Math.min(32, contactId.length()));
	}

	private File log(String contactId) {
		return new File(dir, prefix(contactId) + ".hist");
	}

	/** True when a saved conversation exists for this contact. */
	public boolean exists(String contactId) {
		return log(contactId).isFile();
	}

	/** Adds the entries to the saved conversation. */
	public synchronized void append(String contactId, List<Entry> entries, Progress progress) throws IOException, CryptoException {
		if (!dir.isDirectory() && !dir.mkdirs()) {
			throw new IOException("Cannot create " + dir);
		}
		FileOutputStream out = new FileOutputStream(log(contactId), true);
		try {
			int done = 0;
			for (Entry e : entries) {
				ByteArrayOutputStream bytes = new ByteArrayOutputStream();
				DataOutputStream d = new DataOutputStream(bytes);
				d.writeByte(e.isFile() ? KIND_FILE : KIND_TEXT);
				d.writeBoolean(e.mine);
				d.writeLong(e.time);
				writeString(d, e.text);
				if (e.isFile()) {
					byte[] blobId = new byte[8];
					RANDOM.nextBytes(blobId);
					writeString(d, e.fileName);
					d.writeLong(e.data == null ? 0 : e.data.length);
					d.write(blobId);
					if (e.data != null) {
						File tmp = new File(dir, prefix(contactId) + "_" + hex(blobId) + ".tmp");
						Files.write(tmp.toPath(), SecureLink.sealLocal(key, e.data));
						Files.move(tmp.toPath(), blob(contactId, blobId).toPath(), StandardCopyOption.REPLACE_EXISTING);
					}
				}
				byte[] sealed = SecureLink.sealLocal(key, bytes.toByteArray());
				byte[] framed = new byte[4 + sealed.length];
				framed[0] = (byte) (sealed.length >>> 24);
				framed[1] = (byte) (sealed.length >>> 16);
				framed[2] = (byte) (sealed.length >>> 8);
				framed[3] = (byte) sealed.length;
				System.arraycopy(sealed, 0, framed, 4, sealed.length);
				out.write(framed);
				out.flush();
				if (progress != null) {
					progress.step(++done, entries.size());
				}
			}
		} finally {
			out.close();
		}
	}

	/**
	 * The saved conversation, oldest first.
	 *
	 * @throws CryptoException when the file was sealed with another key
	 */
	public synchronized List<Entry> load(String contactId) throws IOException, CryptoException {
		List<Entry> list = new ArrayList<Entry>();
		File file = log(contactId);
		if (!file.isFile()) {
			return list;
		}
		DataInputStream in = new DataInputStream(new ByteArrayInputStream(Files.readAllBytes(file.toPath())));
		boolean first = true;
		while (true) {
			byte[] sealed;
			try {
				int length = in.readInt();
				if (length <= 0 || length > MAX_RECORD) {
					break;
				}
				sealed = new byte[length];
				in.readFully(sealed);
			} catch (EOFException cut) {
				break;
			}
			byte[] plain;
			try {
				plain = SecureLink.openLocal(key, sealed);
			} catch (CryptoException bad) {
				if (first) {
					throw bad; // not our key
				}
				break; // damaged tail
			}
			first = false;
			Entry entry = parse(contactId, plain);
			if (entry == null) {
				break;
			}
			list.add(entry);
		}
		return list;
	}

	private Entry parse(String contactId, byte[] plain) throws IOException {
		DataInputStream d = new DataInputStream(new ByteArrayInputStream(plain));
		int kind = d.readUnsignedByte();
		boolean mine = d.readBoolean();
		long time = d.readLong();
		String text = readString(d);
		if (kind == KIND_TEXT) {
			return new Entry(mine, time, text, null, null);
		}
		if (kind != KIND_FILE) {
			return null;
		}
		String name = readString(d);
		d.readLong();
		byte[] blobId = new byte[8];
		d.readFully(blobId);
		byte[] data = null;
		File blob = blob(contactId, blobId);
		if (blob.isFile()) {
			try {
				data = SecureLink.openLocal(key, Files.readAllBytes(blob.toPath()));
			} catch (CryptoException damaged) {
				data = null;
			}
		}
		return new Entry(mine, time, text, name, data);
	}

	/** Removes the saved conversation and its files. */
	public synchronized void delete(String contactId) {
		final String prefix = prefix(contactId);
		File[] all = dir.listFiles();
		if (all != null) {
			for (File f : all) {
				if (f.getName().startsWith(prefix) && (f.getName().endsWith(".hist") || f.getName().endsWith(".blob") || f.getName().endsWith(".tmp"))) {
					f.delete();
				}
			}
		}
	}

	/** Renames every saved conversation of the folder aside (their key is gone). Nothing is deleted. */
	public static void moveAllAside(File dir, String stamp) {
		File[] all = dir.listFiles();
		if (all != null) {
			for (File f : all) {
				String n = f.getName();
				if (n.startsWith("link_chat_") && (n.endsWith(".hist") || n.endsWith(".blob"))) {
					f.renameTo(new File(dir, n + "_" + stamp + ".old"));
				}
			}
		}
	}

	private File blob(String contactId, byte[] blobId) {
		return new File(dir, prefix(contactId) + "_" + hex(blobId) + ".blob");
	}

	private static void writeString(DataOutputStream d, String s) throws IOException {
		byte[] b = s.getBytes(StandardCharsets.UTF_8);
		d.writeInt(b.length);
		d.write(b);
	}

	private static String readString(DataInputStream d) throws IOException {
		int length = d.readInt();
		if (length < 0 || length > MAX_RECORD) {
			throw new IOException("Damaged record");
		}
		byte[] b = new byte[length];
		d.readFully(b);
		return new String(b, StandardCharsets.UTF_8);
	}

	private static String hex(byte[] b) {
		StringBuilder sb = new StringBuilder();
		for (byte x : b) {
			sb.append(String.format("%02x", x & 0xff));
		}
		return sb.toString();
	}
}
