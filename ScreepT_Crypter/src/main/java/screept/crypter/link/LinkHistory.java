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
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.Identity;
import screept.crypter.engine.SecureLink;

/**
 * The saved conversations, one per contact, next to the chat state (never in the application folder). Every record, and
 * every attached file, is sealed on its own with a key derived from the private key of the identity ({@link
 * SecureLink#historyKey}); the log only grows, so saving costs what is new, not the whole conversation. All text is UTF-8.
 * A cut or damaged record (power loss while writing) is skipped: what came before and after it is kept, and the next save takes it out.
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
		/** The bytes of the file; null for a text, when the sealed copy of the file is missing, or when it was not read (see {@link #bytes}). */
		public final byte[] data;
		/** How big the file is, also when its bytes were not read */
		public final long size;
		/** The sealed copy on the disk; null = there is none */
		private final File blob;
		private final byte[] key;

		public Entry(boolean mine, long time, String text, String fileName, byte[] data) {
			this(mine, time, text, fileName, data, data == null ? 0 : data.length, null, null);
		}

		private Entry(boolean mine, long time, String text, String fileName, byte[] data, long size, File blob, byte[] key) {
			this.mine = mine;
			this.time = time;
			this.text = text == null ? "" : text;
			this.fileName = fileName;
			this.data = data;
			this.size = size;
			this.blob = blob;
			this.key = key;
		}

		public boolean isFile() {
			return fileName != null;
		}

		/** The bytes of the file are here or on the disk */
		public boolean hasBytes() {
			return data != null || blob != null;
		}

		/** The bytes of the file, read now when they are only on the disk; null when they are gone or damaged */
		public byte[] bytes() {
			if (data != null || blob == null) {
				return data;
			}
			try {
				return SecureLink.openLocal(key, Files.readAllBytes(blob.toPath()));
			} catch (IOException | CryptoException gone) {
				return null;
			}
		}

		private Entry withBytes() {
			return blob == null ? this : new Entry(mine, time, text, fileName, bytes(), size, blob, key);
		}
	}

	/** Called after each entry of a save: {@code done} of {@code total}. */
	public interface Progress {
		void step(int done, int total);
	}

	private static final int KIND_TEXT = 1;
	private static final int KIND_FILE = 2;
	private static final int MAX_RECORD = 64 * 1024 * 1024;
	/** Nonce, tag and the least a record can hold */
	private static final int MIN_RECORD = 28 + 14;
	/** After a damaged record the next good one is looked for: how big it can be, and how much work it is worth */
	private static final int MAX_LOOKED_FOR = 256 * 1024;
	private static final long MAX_LOOKING = 64L << 20;
	private static final SecureRandom RANDOM = new SecureRandom();

	private final File dir;
	private final byte[] key;
	/** The conversations whose file is known to end with a whole record */
	private final Set<String> whole = new HashSet<String>();
	/** How long the file was before a save that went wrong, when what was written could not be taken away: done before the next one, or it would be there twice */
	private final java.util.Map<String, Long> toCut = new java.util.HashMap<String, Long>();
	/** Written, but maybe still only in the memory of the system */
	private final Set<File> unsynced = new HashSet<File>();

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

	/**
	 * Adds the entries to the saved conversation: all of them or, when it fails, none.
	 *
	 * @return the same entries as they are on the disk, without the bytes of the files
	 */
	public synchronized List<Entry> append(String contactId, List<Entry> entries, Progress progress) throws IOException, CryptoException {
		makeDir();
		File file = log(contactId);
		if (toCut.containsKey(contactId)) {
			if (file.isFile()) {
				cut(file, toCut.get(contactId));
			}
			toCut.remove(contactId);
		}
		if (!whole.contains(contactId)) {
			repair(file);
			whole.add(contactId);
		}
		long before = file.length();
		List<Entry> stored = new ArrayList<Entry>();
		boolean done = false;
		try {
			unsynced.add(file);
			try (FileOutputStream out = new FileOutputStream(file, true)) {
				write(out, contactId, entries, stored, progress);
			}
			done = true;
			return stored;
		} finally {
			if (!done) {
				whole.remove(contactId); // looked at again before the next save, if it cannot be cut now
				dropNew(entries, stored);
				toCut.put(contactId, before);
				cut(file, before);
				toCut.remove(contactId);
			}
		}
	}

	private static void cut(File file, long length) throws IOException {
		try (RandomAccessFile f = new RandomAccessFile(file, "rw")) {
			if (f.length() > length) {
				f.setLength(length);
			}
		}
	}

	/**
	 * Puts these entries in the place of the saved conversation. It is written apart and then takes the place of the old one: whatever
	 * happens meanwhile, one of the two is there, whole.
	 *
	 * @return the same entries as they are on the disk, without the bytes of the files
	 */
	public synchronized List<Entry> rewrite(String contactId, List<Entry> entries) throws IOException, CryptoException {
		if (entries.isEmpty()) {
			delete(contactId);
			return new ArrayList<Entry>();
		}
		makeDir();
		File fresh = new File(dir, prefix(contactId) + ".hist.tmp");
		List<Entry> stored = new ArrayList<Entry>();
		boolean done = false;
		try {
			try (FileOutputStream out = new FileOutputStream(fresh)) {
				write(out, contactId, entries, stored, null);
				LinkStore.sync(out.getFD(), dir);
			}
			Files.move(fresh.toPath(), log(contactId).toPath(), StandardCopyOption.REPLACE_EXISTING);
			done = true;
		} finally {
			if (!done) {
				dropNew(entries, stored);
				fresh.delete();
			}
		}
		whole.add(contactId);
		toCut.remove(contactId);
		Set<String> used = new HashSet<String>();
		for (Entry e : stored) {
			if (e.blob != null) {
				used.add(e.blob.getName());
			}
		}
		File[] all = dir.listFiles((d, n) -> n.startsWith(prefix(contactId) + "_") && n.endsWith(".blob") && !used.contains(n));
		for (File f : all == null ? new File[0] : all) {
			f.delete();
		}
		return stored;
	}

	/** What was added is really on the disk when this returns, also if the power goes: once for many additions, it is slow */
	public synchronized void sync() throws IOException {
		for (java.util.Iterator<File> all = unsynced.iterator(); all.hasNext();) {
			File file = all.next();
			if (file.isFile()) { // else deleted in the meantime
				try (RandomAccessFile f = new RandomAccessFile(file, "rw")) {
					LinkStore.sync(f.getFD(), dir);
				}
			}
			all.remove();
		}
	}

	private void makeDir() throws IOException {
		if (!dir.isDirectory() && !dir.mkdirs()) {
			throw new IOException("Cannot create " + dir);
		}
	}

	/** The files written for entries that were not saved after all */
	private static void dropNew(List<Entry> entries, List<Entry> stored) {
		for (int i = 0; i < stored.size(); i++) {
			if (entries.get(i).blob == null && stored.get(i).blob != null) {
				stored.get(i).blob.delete();
			}
		}
	}

	private void write(OutputStream out, String contactId, List<Entry> entries, List<Entry> stored, Progress progress) throws IOException, CryptoException {
		for (Entry e : entries) {
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			DataOutputStream d = new DataOutputStream(bytes);
			d.writeByte(e.isFile() ? KIND_FILE : KIND_TEXT);
			d.writeBoolean(e.mine);
			d.writeLong(e.time);
			writeString(d, e.text);
			File blob = null;
			if (e.isFile()) {
				blob = e.blob != null ? e.blob : newBlob(contactId);
				writeString(d, e.fileName);
				d.writeLong(e.size);
				d.write(blobId(blob));
				if (e.blob == null && e.data != null) {
					File tmp = new File(blob.getPath().replaceFirst("\\.blob$", ".tmp"));
					try {
						Files.write(tmp.toPath(), SecureLink.sealLocal(key, e.data));
						Files.move(tmp.toPath(), blob.toPath(), StandardCopyOption.REPLACE_EXISTING);
						unsynced.add(blob);
					} finally {
						tmp.delete();
					}
				}
			}
			stored.add(new Entry(e.mine, e.time, e.text, e.fileName, null, e.size, e.hasBytes() ? blob : null, key));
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
				progress.step(stored.size(), entries.size());
			}
		}
	}

	private File newBlob(String contactId) {
		byte[] id = new byte[8];
		RANDOM.nextBytes(id);
		return blob(contactId, id);
	}

	private static byte[] blobId(File blob) {
		String name = blob.getName();
		String hex = name.substring(name.lastIndexOf('_') + 1, name.length() - ".blob".length());
		byte[] id = new byte[8];
		for (int i = 0; i < id.length; i++) {
			id[i] = (byte) Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
		}
		return id;
	}

	/**
	 * The saved conversation, oldest first, with the bytes of every file: for a long one see {@link #lines}.
	 *
	 * @throws CryptoException when the file was sealed with another key
	 */
	public synchronized List<Entry> load(String contactId) throws IOException, CryptoException {
		List<Entry> list = new ArrayList<Entry>();
		for (Entry e : lines(contactId)) {
			list.add(e.withBytes());
		}
		return list;
	}

	/**
	 * The saved conversation, oldest first. The files stay on the disk until somebody asks for them ({@link Entry#bytes}).
	 *
	 * @throws CryptoException when the file was sealed with another key
	 */
	public synchronized List<Entry> lines(String contactId) throws IOException, CryptoException {
		List<Entry> list = new ArrayList<Entry>();
		File file = log(contactId);
		if (!file.isFile()) {
			return list;
		}
		byte[] all = Files.readAllBytes(file.toPath());
		Scan scan = new Scan(all);
		if (scan.isForeign()) {
			throw new CryptoException("The saved chat belongs to another key");
		}
		for (byte[] plain : scan.records) {
			Entry entry = parse(contactId, plain);
			if (entry != null) {
				list.add(entry);
			}
		}
		return list;
	}

	/** What a log holds: the records that open, wherever they are */
	private final class Scan {
		final List<byte[]> records = new ArrayList<byte[]>();
		/** From and to, in the file */
		final List<int[]> places = new ArrayList<int[]>();
		boolean damaged;
		private boolean firstIsWhole;
		private long work;

		Scan(byte[] all) {
			int at = 0;
			while (at < all.length) {
				byte[] plain = open(all, at, MAX_RECORD);
				if (plain == null) {
					firstIsWhole |= at == 0 && length(all, at) >= MIN_RECORD && length(all, at) <= all.length - 4;
					damaged = true;
					work = 0;
					do {
						at++;
						plain = open(all, at, MAX_LOOKED_FOR);
					} while (plain == null && at < all.length && work < MAX_LOOKING);
					if (plain == null) {
						return;
					}
				}
				int end = at + 4 + length(all, at);
				records.add(plain);
				places.add(new int[] { at, end });
				at = end;
			}
		}

		/** Nothing opens, and not because it was cut */
		boolean isForeign() {
			return records.isEmpty() && firstIsWhole;
		}

		private int length(byte[] all, int at) {
			return at + 4 > all.length ? -1 : (all[at] & 0xff) << 24 | (all[at + 1] & 0xff) << 16 | (all[at + 2] & 0xff) << 8 | all[at + 3] & 0xff;
		}

		private byte[] open(byte[] all, int at, int most) {
			int length = length(all, at);
			if (length < MIN_RECORD || length > most || length > all.length - at - 4) {
				return null;
			}
			work += length;
			try {
				return SecureLink.openLocal(key, Arrays.copyOfRange(all, at + 4, at + 4 + length));
			} catch (CryptoException notOne) {
				return null;
			}
		}
	}

	/** A save that was interrupted leaves half a record: what is added after it would not be found any more */
	private void repair(File file) throws IOException {
		if (!file.isFile() || file.length() == 0) {
			return;
		}
		byte[] all = Files.readAllBytes(file.toPath());
		Scan scan = new Scan(all);
		if (!scan.damaged) {
			return;
		}
		if (scan.isForeign()) { // of another key: never touched, and nothing of ours goes in it
			Files.move(file.toPath(), new File(file.getPath() + "_" + System.currentTimeMillis() + ".old").toPath());
			return;
		}
		File fresh = new File(file.getPath() + ".tmp");
		try (FileOutputStream out = new FileOutputStream(fresh)) {
			for (int[] place : scan.places) {
				out.write(all, place[0], place[1] - place[0]);
			}
			LinkStore.sync(out.getFD(), dir);
		}
		Files.move(fresh.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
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
		long size = d.readLong();
		byte[] blobId = new byte[8];
		d.readFully(blobId);
		File blob = blob(contactId, blobId);
		return new Entry(mine, time, text, name, null, size, blob.isFile() ? blob : null, key);
	}

	/** Removes the saved conversation and its files. */
	public synchronized void delete(String contactId) {
		whole.remove(contactId);
		toCut.remove(contactId);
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
