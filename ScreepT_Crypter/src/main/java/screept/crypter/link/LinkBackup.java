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
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.Identity;
import screept.crypter.engine.SecureLink;

/**
 * Everything of a chat in one file, to begin again from it on another device: the private key, the contacts, the groups and the saved
 * conversations. The same file for PCs and phones, which keep the conversations in different ways: here they are line by line.
 *
 * <pre>SCPTBAK1 | salt(32) | length(4) | the private key file | pieces</pre>
 *
 * The private key file is the one on the disk, sealed with its password: the same password opens the backup. The rest is sealed with a key
 * made from the private key, in pieces that carry their number and whether they are the last: none can be cut, swapped or repeated unseen.
 *
 * <p>
 * The key of each chat changes at every connection, so the contacts do not recognize who comes back from an old backup: an invite
 * brings them back in the same chat ({@link LinkSessionManager#NOTICE_REUNITED}). This is wanted: a stolen private key alone enters no chat.
 */
public final class LinkBackup {

	/** Receives, or gives, the conversations one line at a time */
	public interface Lines {
		void line(String contactId, LinkHistory.Entry entry) throws IOException, CryptoException;
	}

	/** Gives all the saved conversations */
	public interface Chats {
		void writeTo(Lines out) throws IOException, CryptoException;
	}

	public static final String EXTENSION = ".scptbackup";
	/** The people of the Crypter of a PC: a phone only keeps it for the next backup */
	public static final String PEOPLE = "contacts.properties";

	private static final String MAGIC = "SCPTBAK";
	private static final int VERSION = '1';
	private static final int SALT_BYTES = 32;
	private static final int PIECE = 512 * 1024;
	private static final int MAX_KEY_FILE = 1 << 20;
	private static final int MAX_BYTES = 256 * 1024 * 1024;
	private static final int END = 0;
	private static final int FILE = 1;
	private static final int TEXT = 2;
	private static final int ATTACHMENT = 3;
	/** The files that go in as they are: sealed with the identity, the same everywhere. Nothing else is taken from a backup */
	private static final Pattern STATE = Pattern.compile("link_chat\\.state(\\.avatar\\.[0-9a-z]+)?|link-groups\\.scpt");
	private static final Pattern HISTORY = Pattern.compile("link_chat_[0-9a-f]+(_[0-9a-f]+)?\\.(hist|blob)");

	private LinkBackup() {
	}

	/**
	 * @param state {@link LinkSessionManager#savedFiles}
	 * @param password of the private key: who does not remember it finds out now, not when the backup is needed
	 * @throws CryptoException when the password is wrong
	 */
	public static void export(Map<String, byte[]> state, File keyFile, char[] password, OutputStream to, Chats chats) throws IOException, CryptoException {
		byte[] sealedKey = Files.readAllBytes(keyFile.toPath());
		Identity me = Identity.load(sealedKey, password);
		try {
			byte[] salt = new byte[SALT_BYTES];
			new SecureRandom().nextBytes(salt);
			DataOutputStream head = new DataOutputStream(to);
			head.write((MAGIC + (char) VERSION).getBytes(StandardCharsets.US_ASCII));
			head.write(salt);
			head.writeInt(sealedKey.length);
			head.write(sealedKey);
			head.flush();
			PiecesOut pieces = new PiecesOut(to, SecureLink.backupKey(me, salt));
			final DataOutputStream out = new DataOutputStream(pieces);
			for (Map.Entry<String, byte[]> f : state.entrySet()) {
				writeFile(out, f.getKey(), f.getValue());
			}
			File people = new File(keyFile.getAbsoluteFile().getParentFile(), PEOPLE);
			if (people.isFile()) {
				writeFile(out, PEOPLE, Files.readAllBytes(people.toPath()));
			}
			chats.writeTo((contactId, e) -> {
				out.writeByte(e.isFile() ? ATTACHMENT : TEXT);
				writeBytes(out, contactId.getBytes(StandardCharsets.UTF_8));
				out.writeBoolean(e.mine);
				out.writeLong(e.time);
				writeBytes(out, (e.isFile() ? e.fileName : e.text).getBytes(StandardCharsets.UTF_8));
				if (e.isFile()) {
					byte[] data = e.bytes();
					out.writeBoolean(data != null);
					if (data != null) {
						writeBytes(out, data);
					}
				}
			});
			out.writeByte(END);
			out.flush();
			pieces.finish();
		} finally {
			me.clear();
		}
	}

	/** The conversations as a PC keeps them */
	public static Lines history(File dir, Identity me) {
		final LinkHistory history = new LinkHistory(dir, me);
		return (contactId, e) -> history.append(contactId, Arrays.asList(e), null);
	}

	/**
	 * Opens a backup into a new folder, whole or not at all: only after this has succeeded what is in use should be touched ({@link #install}).
	 *
	 * @param keyName the name of the private key file on this device
	 * @param lines where the conversations go, see {@link #history}
	 * @return the identity of the backup, open
	 * @throws CryptoException when the password is wrong
	 */
	public static Identity restore(InputStream from, char[] password, File staging, String keyName, Function<Identity, Lines> lines) throws IOException, CryptoException {
		if (staging.exists() || !staging.mkdirs()) {
			throw new IOException("Cannot create " + staging);
		}
		Identity me = null;
		boolean done = false;
		try {
			DataInputStream head = new DataInputStream(from);
			byte[] magic = new byte[MAGIC.length() + 1];
			byte[] salt = new byte[SALT_BYTES];
			byte[] sealedKey;
			try {
				head.readFully(magic);
				if (!new String(magic, StandardCharsets.US_ASCII).startsWith(MAGIC)) {
					throw new IOException("Not a ScreepT backup");
				}
				if (magic[MAGIC.length()] != VERSION) {
					throw new IOException("This backup was made by a newer ScreepT");
				}
				head.readFully(salt);
				sealedKey = readBytes(head, MAX_KEY_FILE);
			} catch (EOFException e) {
				throw new IOException("Not a ScreepT backup", e);
			}
			me = Identity.load(sealedKey, password);
			Files.write(new File(staging, keyName).toPath(), sealedKey);
			PiecesIn pieces = new PiecesIn(from, SecureLink.backupKey(me, salt));
			readAll(new DataInputStream(pieces), staging, lines.apply(me));
			if (pieces.read() >= 0) {
				throw new IOException("Damaged backup");
			}
			File state = new File(staging, "link_chat.state");
			if (!state.isFile()) {
				throw new IOException("Damaged backup"); // without it the contacts would be gone and nobody would say it
			}
			new LinkStore(state, me).load(); // it opens, before anything is replaced
			done = true;
			return me;
		} catch (EOFException e) {
			throw new IOException("Damaged backup", e);
		} finally {
			if (!done) {
				if (me != null) {
					me.clear();
				}
				delete(staging);
			}
		}
	}

	private static void readAll(DataInputStream in, File staging, Lines lines) throws IOException, CryptoException {
		for (int kind = in.readUnsignedByte(); kind != END; kind = in.readUnsignedByte()) {
			String name = new String(readBytes(in, 4096), StandardCharsets.UTF_8);
			if (kind == FILE) {
				byte[] content = readBytes(in, MAX_BYTES);
				if (STATE.matcher(name).matches() || name.equals(PEOPLE)) {
					Files.write(new File(staging, name).toPath(), content);
				}
				continue;
			}
			if (kind != TEXT && kind != ATTACHMENT || !name.matches("[0-9a-f]{64}")) {
				throw new IOException("Damaged backup");
			}
			boolean mine = in.readBoolean();
			long time = in.readLong();
			String text = new String(readBytes(in, MAX_BYTES), StandardCharsets.UTF_8);
			lines.line(name, kind == TEXT ? new LinkHistory.Entry(mine, time, text, null, null)
					: new LinkHistory.Entry(mine, time, "", text, in.readBoolean() ? readBytes(in, MAX_BYTES) : null));
		}
	}

	/** Puts an opened backup in the place of the chat of this folder; what was there is not deleted, it goes in {@code aside}. All or nothing. */
	public static void install(File staging, File dir, File aside, String keyName) throws IOException {
		List<File[]> moved = new ArrayList<File[]>();
		try {
			moveAll(dir, aside, keyName, moved);
			moveAll(staging, dir, keyName, moved);
		} catch (IOException e) {
			for (int i = moved.size() - 1; i >= 0; i--) {
				moved.get(i)[1].renameTo(moved.get(i)[0]);
			}
			throw e;
		}
	}

	private static void moveAll(File from, File to, String keyName, List<File[]> moved) throws IOException {
		File[] files = from.listFiles();
		for (File f : files == null ? new File[0] : files) {
			String n = f.getName();
			if (!n.equals(keyName) && !STATE.matcher(n).matches() && !HISTORY.matcher(n).matches()) {
				continue;
			}
			File target = new File(to, n);
			if (!to.isDirectory() && !to.mkdirs() || target.exists() || !f.renameTo(target)) {
				throw new IOException("Cannot move " + f + " to " + to);
			}
			moved.add(new File[] { f, target });
		}
	}

	/** The folder of a backup that was opened, with what is left in it */
	public static void delete(File staging) {
		File[] files = staging.listFiles();
		for (File f : files == null ? new File[0] : files) {
			delete(f);
		}
		staging.delete();
	}

	private static void writeFile(DataOutputStream out, String name, byte[] content) throws IOException {
		out.writeByte(FILE);
		writeBytes(out, name.getBytes(StandardCharsets.UTF_8));
		writeBytes(out, content);
	}

	private static void writeBytes(DataOutputStream out, byte[] bytes) throws IOException {
		out.writeInt(bytes.length);
		out.write(bytes);
	}

	private static byte[] readBytes(DataInputStream in, int most) throws IOException {
		int length = in.readInt();
		if (length < 0 || length > most) {
			throw new IOException("Damaged backup");
		}
		byte[] bytes = new byte[length];
		in.readFully(bytes);
		return bytes;
	}

	/** Seals what is written, a piece at a time */
	private static final class PiecesOut extends OutputStream {
		private final DataOutputStream out;
		private final byte[] key;
		private final byte[] piece = new byte[PIECE];
		private int used;
		private int number;

		PiecesOut(OutputStream out, byte[] key) {
			this.out = new DataOutputStream(out);
			this.key = key;
		}

		@Override
		public void write(int b) throws IOException {
			write(new byte[] { (byte) b }, 0, 1);
		}

		@Override
		public void write(byte[] b, int off, int len) throws IOException {
			while (len > 0) {
				if (used == PIECE) {
					send(false);
				}
				int n = Math.min(len, PIECE - used);
				System.arraycopy(b, off, piece, used, n);
				used += n;
				off += n;
				len -= n;
			}
		}

		void finish() throws IOException {
			send(true);
			out.flush();
		}

		private void send(boolean last) throws IOException {
			try {
				writeBytes(out, SecureLink.sealLocal(key, ByteBuffer.allocate(5 + used).putInt(number++).put((byte) (last ? 1 : 0)).put(piece, 0, used).array()));
			} catch (CryptoException e) {
				throw new IOException(e.getMessage(), e);
			}
			used = 0;
		}
	}

	private static final class PiecesIn extends InputStream {
		private final DataInputStream in;
		private final byte[] key;
		private ByteArrayInputStream piece = new ByteArrayInputStream(new byte[0]);
		private int number;
		private boolean last;

		PiecesIn(InputStream in, byte[] key) {
			this.in = new DataInputStream(in);
			this.key = key;
		}

		@Override
		public int read() throws IOException {
			byte[] one = new byte[1];
			return read(one, 0, 1) < 0 ? -1 : one[0] & 0xff;
		}

		@Override
		public int read(byte[] b, int off, int len) throws IOException {
			while (piece.available() == 0) {
				if (last) {
					return -1;
				}
				try {
					ByteBuffer plain = ByteBuffer.wrap(SecureLink.openLocal(key, readBytes(in, PIECE + 1024)));
					if (plain.remaining() < 5 || plain.getInt() != number++) {
						throw new IOException("Damaged backup");
					}
					last = plain.get() == 1;
					piece = new ByteArrayInputStream(plain.array(), plain.position(), plain.remaining());
				} catch (CryptoException e) {
					throw new IOException("Damaged backup", e);
				}
			}
			return piece.read(b, off, len);
		}
	}
}
