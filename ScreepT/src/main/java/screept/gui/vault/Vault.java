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
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

import gui.commons.utils.Csv;
import resources.GeneralConfig;
import screept.crypter.engine.CryptoEngine;
import screept.crypter.engine.CryptoException;
import screept.crypter.engine.CryptoProfile;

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

	private final File file;
	private char[] master;
	private final List<VaultEntry> entries = new ArrayList<VaultEntry>();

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
		vault.entries.addAll(read(file, master));
		return vault;
	}

	private static List<VaultEntry> read(File file, char[] password) throws IOException, CryptoException {
		byte[] plain = CryptoEngine.decrypt(Files.readAllBytes(file.toPath()), password);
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
		if (master == null) {
			throw new IOException("The vault is locked");
		}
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
		} finally {
			buffer.wipe();
			if (plain != null) {
				Arrays.fill(plain, (byte) 0);
			}
		}
	}

	private static void replace(File target, byte[] content) throws IOException {
		File partial = File.createTempFile(".vault", ".partial", target.getAbsoluteFile().getParentFile());
		try {
			Files.write(partial.toPath(), content);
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
		entry.modified = System.currentTimeMillis();
		entries.add(entry);
	}

	synchronized void remove(String id) {
		entries.removeIf(e -> e.id.equals(id));
	}

	synchronized void changeMaster(char[] newMaster) throws IOException, CryptoException {
		char[] old = master;
		master = newMaster.clone();
		try {
			save();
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
		List<List<String>> rows = new ArrayList<List<String>>();
		rows.add(Arrays.asList(CSV_HEADER));
		for (VaultEntry e : entries()) {
			rows.add(Arrays.asList(e.type.name(), e.title, e.username, e.password, e.url, e.notes, e.fileName,
					Base64.getEncoder().encodeToString(e.file)));
		}
		Files.write(target.toPath(), Csv.format(rows, ',', "\r\n").getBytes(StandardCharsets.UTF_8));
	}

	/**
	 * Adds the entries of another vault file; an entry already here (same id) is replaced only by a newer one.
	 *
	 * @return how many entries were added or updated
	 */
	synchronized int importEncrypted(File source, char[] password) throws IOException, CryptoException {
		int changed = 0;
		for (VaultEntry incoming : read(source, password)) {
			VaultEntry mine = null;
			for (VaultEntry e : entries) {
				if (e.id.equals(incoming.id)) {
					mine = e;
				}
			}
			if (mine == null || mine.modified < incoming.modified) {
				if (mine != null) {
					entries.remove(mine);
				}
				entries.add(incoming);
				changed++;
			}
		}
		save();
		return changed;
	}

	/** Adds the rows of a csv written by {@link #exportDecrypted}. All or nothing. */
	synchronized int importDecrypted(File source) throws IOException, CryptoException {
		String text = new String(Files.readAllBytes(source.toPath()), StandardCharsets.UTF_8);
		List<List<String>> rows = Csv.parse(text, ',');
		if (rows.isEmpty() || !rows.get(0).equals(Arrays.asList(CSV_HEADER))) {
			throw new IOException("Not a csv exported from a ScreepT vault");
		}
		List<VaultEntry> incoming = new ArrayList<VaultEntry>();
		for (List<String> row : rows.subList(1, rows.size())) {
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
		entries.addAll(incoming);
		save();
		return incoming.size();
	}
}
