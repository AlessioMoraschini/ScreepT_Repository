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
package screept.gui.vault;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import gui.commons.utils.Csv;
import resources.GeneralConfig;
import screept.crypter.engine.CryptoEngine;
import screept.crypter.engine.CryptoException;
import screept.crypter.engine.CryptoProfile;
import various.common.light.files.FileWorker;
import various.common.light.i18n.I18n;

/**
 * An open vault: its entries in memory, its file on disk always encrypted as a whole with the master password (the
 * Crypter engine, strongest profile). Every {@link #save()} replaces the file in one step.
 */
public final class Vault {

	static final String EXTENSION = ".screept-vault";
	private static final int FORMAT = 1;
	private static final String[] CSV_HEADER = { "type", "title", "username", "password", "url", "notes", "fileName", "fileBase64" };

	/** Cheaper in tests only */
	static CryptoProfile profile = CryptoProfile.ultra();

	private File file;
	/** The file this vault was in, when it had to go on in another one */
	private File left;
	private char[] master;
	private final List<VaultEntry> entries = new ArrayList<VaultEntry>();
	/** Deleted since the vault was opened: a copy of the file written by someone else must not bring them back */
	private final Set<String> removed = new HashSet<String>();
	/** Digest of the file as it was last read or written here */
	private byte[] known;

	private Vault(File file, char[] master) {
		this.file = file;
		this.master = master.clone();
	}

	/** Where the vaults live unless another file is chosen: in the user profile, never in the ScreepT folder */
	public static File libraryDir() {
		return new File(GeneralConfig.USER_PRIVATE_DATA_DIR, "vaults");
	}

	static List<File> library(File dir) {
		List<File> out = new ArrayList<File>();
		File[] files = dir.listFiles((d, name) -> name.toLowerCase().endsWith(EXTENSION));
		if (files != null) {
			Arrays.sort(files);
			Collections.addAll(out, files);
		}
		return out;
	}

	static Vault create(File file, char[] master) throws IOException, CryptoException {
		if (file.exists()) {
			throw new IOException("A file with this name exists already: " + file);
		}
		file.getAbsoluteFile().getParentFile().mkdirs();
		Vault vault = new Vault(file, master);
		vault.save();
		return vault;
	}

	/** @throws CryptoException if the password is wrong or the file has been altered */
	static Vault open(File file, char[] master) throws IOException, CryptoException {
		Vault vault = new Vault(file, master);
		byte[] sealed = Files.readAllBytes(file.toPath());
		vault.entries.addAll(read(sealed, master));
		vault.known = digest(sealed);
		return vault;
	}

	private static byte[] digest(byte[] content) throws IOException {
		try {
			return MessageDigest.getInstance("SHA-256").digest(content);
		} catch (NoSuchAlgorithmException e) {
			throw new IOException(e);
		}
	}

	private static List<VaultEntry> read(byte[] sealed, char[] password) throws IOException, CryptoException {
		byte[] plain = CryptoEngine.decrypt(sealed, password);
		try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(plain))) {
			int format = in.readInt();
			if (format != FORMAT) {
				throw new IOException("This vault was written by a newer ScreepT (format " + format + ")");
			}
			int count = in.readInt();
			List<VaultEntry> out = new ArrayList<VaultEntry>();
			for (int i = 0; i < count; i++) {
				VaultEntry e = new VaultEntry();
				e.id = text(in);
				e.type = VaultEntry.Type.valueOf(text(in));
				e.title = text(in);
				e.username = text(in);
				e.password = text(in);
				e.url = text(in);
				e.notes = text(in);
				e.fileName = text(in);
				e.file = bytes(in);
				e.modified = in.readLong();
				out.add(e);
			}
			return out;
		} finally {
			Arrays.fill(plain, (byte) 0);
		}
	}

	private static String text(DataInputStream in) throws IOException {
		return new String(bytes(in), StandardCharsets.UTF_8);
	}

	private static byte[] bytes(DataInputStream in) throws IOException {
		int length = in.readInt();
		if (length < 0 || length > in.available()) {
			throw new IOException("Damaged vault");
		}
		byte[] out = new byte[length];
		in.readFully(out);
		return out;
	}

	private static void write(DataOutputStream out, byte[] value) throws IOException {
		out.writeInt(value.length);
		out.write(value);
	}

	/** An in-memory stream that can blank what it held */
	private static final class Plain extends ByteArrayOutputStream {
		void wipe() {
			Arrays.fill(buf, (byte) 0);
		}
	}

	synchronized void save() throws IOException, CryptoException {
		save(master);
	}

	/**
	 * Another ScreepT, or the same vault in a synced folder, can have written the file since it was read: its entries are kept, and of the
	 * same entry the newest version. A file that does not open with our password (master changed elsewhere, damaged) stays as it is: written over,
	 * the password that somebody wanted to replace would open the vault again. From now on ours is saved in a file of its own.
	 */
	private void keepChangesOnDisk(char[] masterOnDisk) throws IOException {
		if (known == null || !file.exists()) {
			return;
		}
		byte[] sealed = Files.readAllBytes(file.toPath());
		if (sealed.length == 0 || Arrays.equals(known, digest(sealed))) {
			return;
		}
		try {
			for (VaultEntry entry : read(sealed, masterOnDisk)) {
				if (!removed.contains(entry.id)) {
					merge(entry);
				}
			}
		} catch (CryptoException | IOException | RuntimeException unreadable) {
			left = file;
			file = FileWorker.renameJavaObjFile(file);
		}
	}

	/** @return once, the file this vault is no longer saved in, or null */
	synchronized File takeLeft() {
		File out = left;
		left = null;
		return out;
	}

	/** @return true if the entry was added or is newer than the one already here */
	private boolean merge(VaultEntry incoming) {
		for (VaultEntry mine : entries) {
			if (mine.id.equals(incoming.id)) {
				if (mine.modified >= incoming.modified) {
					return false;
				}
				entries.remove(mine);
				break;
			}
		}
		entries.add(incoming);
		return true;
	}

	private void requireUnlocked() throws IOException {
		if (master == null) {
			throw new IOException(I18n.t("vault.locked"));
		}
	}

	private void save(char[] masterOnDisk) throws IOException, CryptoException {
		requireUnlocked();
		keepChangesOnDisk(masterOnDisk);
		Plain buffer = new Plain();
		byte[] plain = null;
		try {
			DataOutputStream out = new DataOutputStream(buffer);
			out.writeInt(FORMAT);
			out.writeInt(entries.size());
			for (VaultEntry e : entries) {
				for (String s : new String[] { e.id, e.type.name(), e.title, e.username, e.password, e.url, e.notes, e.fileName }) {
					write(out, s.getBytes(StandardCharsets.UTF_8));
				}
				write(out, e.file);
				out.writeLong(e.modified);
			}
			plain = buffer.toByteArray();
			byte[] sealed = CryptoEngine.encrypt(plain, master, profile);
			replace(file, sealed);
			known = digest(sealed);
		} finally {
			buffer.wipe();
			if (plain != null) {
				Arrays.fill(plain, (byte) 0);
			}
		}
	}

	private static void replace(File file, byte[] content) throws IOException {
		File target = Files.isSymbolicLink(file.toPath()) ? file.getCanonicalFile() : file; // the link stays, the real file changes
		File partial = File.createTempFile(".vault", ".partial", target.getAbsoluteFile().getParentFile());
		try {
			try (FileOutputStream out = new FileOutputStream(partial)) {
				out.write(content);
				FileWorker.sync(out, partial); // on the disk before the old file goes: a power cut must not leave an empty vault
			}
			try {
				Files.move(partial.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(partial.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(partial.toPath());
		}
	}

	File file() {
		return file;
	}

	String name() {
		return displayName(file);
	}

	static String displayName(File file) {
		String name = file.getName();
		return name.toLowerCase().endsWith(EXTENSION) ? name.substring(0, name.length() - EXTENSION.length()) : name;
	}

	synchronized List<VaultEntry> entries() {
		List<VaultEntry> out = new ArrayList<VaultEntry>(entries);
		out.sort((a, b) -> a.title.compareToIgnoreCase(b.title));
		return out;
	}

	/** Adds the entry, or replaces the one with the same id */
	synchronized void put(VaultEntry entry) {
		remove(entry.id);
		removed.remove(entry.id);
		entry.modified = System.currentTimeMillis();
		entries.add(entry);
	}

	synchronized void remove(String id) {
		entries.removeIf(e -> e.id.equals(id));
		removed.add(id);
	}

	synchronized boolean contains(String id) {
		return entries.stream().anyMatch(e -> e.id.equals(id));
	}

	synchronized void changeMaster(char[] newMaster) throws IOException, CryptoException {
		requireUnlocked();
		char[] old = master;
		master = newMaster.clone();
		try {
			save(old);
		} catch (IOException | CryptoException | RuntimeException e) {
			Arrays.fill(master, '\0');
			master = old;
			throw e;
		}
		Arrays.fill(old, '\0');
	}

	synchronized boolean isMaster(char[] candidate) {
		return master != null && Arrays.equals(master, candidate);
	}

	/** Forgets the master password and the entries */
	synchronized void lock() {
		if (master != null) {
			Arrays.fill(master, '\0');
			master = null;
		}
		for (VaultEntry e : entries) {
			Arrays.fill(e.file, (byte) 0);
		}
		entries.clear();
		removed.clear();
	}

	// ------------------------------------------------------------------ export and import

	synchronized void exportEncrypted(File target) throws IOException, CryptoException {
		save();
		if (target.exists() && Files.isSameFile(target.toPath(), file.toPath())) {
			return;
		}
		replace(target, Files.readAllBytes(file.toPath()));
	}

	/** Everything in clear, as csv: the caller has warned the user */
	synchronized void exportDecrypted(File target) throws IOException {
		requireUnlocked(); // it can lock itself while the file is being chosen: an empty csv would look like a good export
		if (target.exists() && Files.isSameFile(target.toPath(), file.toPath())) {
			throw new IOException(I18n.t("vault.export_own_file"));
		}
		List<List<String>> rows = new ArrayList<List<String>>();
		rows.add(Arrays.asList(CSV_HEADER));
		for (VaultEntry e : entries()) {
			rows.add(Arrays.asList(e.type.name(), e.title, e.username, e.password, e.url, e.notes, e.fileName,
					Base64.getEncoder().encodeToString(e.file)));
		}
		replace(target, Csv.format(rows, ',', "\r\n").getBytes(StandardCharsets.UTF_8));
	}

	/**
	 * Adds the entries of another vault file; an entry already here (same id) is replaced only by a newer one.
	 *
	 * @return how many entries were added or updated
	 */
	synchronized int importEncrypted(File source, char[] password) throws IOException, CryptoException {
		requireUnlocked();
		List<VaultEntry> before = new ArrayList<VaultEntry>(entries);
		int changed = 0;
		for (VaultEntry incoming : read(Files.readAllBytes(source.toPath()), password)) {
			if (merge(incoming)) {
				removed.remove(incoming.id);
				changed++;
			}
		}
		saveOrGoBackTo(before);
		return changed;
	}

	/** An import that could not be written is told as an error: trying again must not add everything twice */
	private void saveOrGoBackTo(List<VaultEntry> before) throws IOException, CryptoException {
		try {
			save();
		} catch (IOException | CryptoException | RuntimeException e) {
			entries.clear();
			entries.addAll(before);
			throw e;
		}
	}

	/** A spreadsheet can have saved the file again with its own mark at the beginning, or in the old Windows encoding */
	private static String decode(byte[] csv) {
		try {
			String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(csv)).toString();
			return text.startsWith("\uFEFF") ? text.substring(1) : text;
		} catch (CharacterCodingException e) {
			return new String(csv, Charset.forName("windows-1252"));
		}
	}

	/** Adds the rows of a csv written by {@link #exportDecrypted}. All or nothing. */
	synchronized int importDecrypted(File source) throws IOException, CryptoException {
		requireUnlocked();
		String text = decode(Files.readAllBytes(source.toPath()));
		List<List<String>> rows = Csv.parse(text, Csv.guessSeparator(text));
		if (rows.isEmpty() || !rows.get(0).equals(Arrays.asList(CSV_HEADER))) {
			throw new IOException("Not a csv exported from a ScreepT vault");
		}
		List<VaultEntry> incoming = new ArrayList<VaultEntry>();
		for (List<String> row : rows.subList(1, rows.size())) {
			if (row.size() == 1 && row.get(0).isEmpty()) {
				continue; // an empty line, usually the last one
			}
			if (row.size() != CSV_HEADER.length) {
				throw new IOException("Row " + (incoming.size() + 2) + " has " + row.size() + " columns instead of " + CSV_HEADER.length);
			}
			try {
				VaultEntry e = VaultEntry.of(VaultEntry.Type.valueOf(row.get(0)), row.get(1));
				e.username = row.get(2);
				e.password = row.get(3);
				e.url = row.get(4);
				e.notes = row.get(5);
				e.fileName = row.get(6);
				e.file = Base64.getDecoder().decode(row.get(7));
				incoming.add(e);
			} catch (IllegalArgumentException bad) {
				throw new IOException("Row " + (incoming.size() + 2) + " is not valid");
			}
		}
		List<VaultEntry> before = new ArrayList<VaultEntry>(entries);
		entries.addAll(incoming);
		saveOrGoBackTo(before);
		return incoming.size();
	}
}
