/**
 *
 * =========================================================================================
 *  Copyright (C) 2019-2026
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
package maingUI;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;

import org.apache.commons.io.FileUtils;

/**
 * Copies of the texts not saved yet, on disk while ScreepT runs. Every running ScreepT has a folder of its own and keeps a lock on
 * it: the system releases it whatever way the program ends, so a folder without lock belongs to a ScreepT that crashed. A normal
 * exit deletes the folder.
 */
final class RecoveryStore {

	/** One text: with the file it belongs to (null for a tab never saved) and the temporary file of the tab (null if none) */
	static final class Entry {
		final String id;
		final File file;
		final File temp;
		/** Null when the text did not change since the last write */
		final String text;
		/** How the file was when its text began to be kept, see {@link #stamp}; empty = not known */
		final String stamp;

		Entry(String id, File file, File temp, String text) {
			this(id, file, temp, text, "");
		}

		Entry(String id, File file, File temp, String text, String stamp) {
			this.id = id;
			this.file = file;
			this.temp = temp;
			this.text = text;
			this.stamp = stamp;
		}

		/** Another program wrote the file after this text was written from it */
		boolean isFileChanged() {
			return file != null && file.isFile() && !stamp.isEmpty() && !stamp.equals(stamp(file));
		}
	}

	/** Changes when the file is written again; empty without a file */
	static String stamp(File file) {
		return file == null || !file.isFile() ? "" : file.lastModified() + "/" + file.length();
	}

	private static final String LOCK = "lock";
	private static final String INDEX = "index.properties";

	private final File root;
	private File folder;
	private RandomAccessFile lockFile;

	RecoveryStore(File root) {
		this.root = root;
	}

	/** Replaces what is kept: the texts that are not in the list any more are deleted */
	synchronized void write(List<Entry> entries) throws IOException {
		if (entries.isEmpty()) {
			close();
			return;
		}
		open();
		Properties index = new Properties();
		Set<String> kept = new HashSet<>();
		for (Entry e : entries) {
			if (e.text != null) {
				replace(new File(folder, e.id + ".txt"), e.text.getBytes(StandardCharsets.UTF_8));
			}
			kept.add(e.id + ".txt");
			index.setProperty(e.id + ".file", e.file == null ? "" : e.file.getAbsolutePath());
			index.setProperty(e.id + ".stamp", e.stamp);
			index.setProperty(e.id + ".temp", e.temp == null ? "" : e.temp.getAbsolutePath());
		}
		java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
		index.store(out, null);
		replace(new File(folder, INDEX), out.toByteArray());
		File[] files = folder.listFiles((dir, name) -> name.endsWith(".txt") && !kept.contains(name));
		for (File old : files == null ? new File[0] : files) {
			FileUtils.deleteQuietly(old);
		}
	}

	/** A crash while writing leaves the previous copy, never half of the new one */
	private static void replace(File target, byte[] data) throws IOException {
		File tmp = new File(target.getPath() + ".tmp");
		try (OutputStream out = Files.newOutputStream(tmp.toPath())) {
			out.write(data);
		}
		Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
	}

	private void open() throws IOException {
		if (folder != null && folder.isDirectory()) {
			return;
		}
		close();
		File mine = new File(root, UUID.randomUUID().toString());
		Files.createDirectories(mine.toPath());
		lockFile = new RandomAccessFile(new File(mine, LOCK), "rw");
		lockFile.getChannel().tryLock();
		folder = mine;
	}

	/** Nothing to keep any more: the folder goes away */
	synchronized void close() {
		if (lockFile != null) {
			try {
				lockFile.close();
			} catch (IOException e) {
				// the lock goes away with the program
			}
			lockFile = null;
		}
		if (folder != null) {
			FileUtils.deleteQuietly(folder);
			folder = null;
		}
	}

	/** The texts left by a ScreepT that did not end normally. They stay on disk until {@link #forget} */
	static List<File> orphans(File root) {
		List<File> out = new ArrayList<>();
		File[] folders = root.listFiles(File::isDirectory);
		for (File f : folders == null ? new File[0] : folders) {
			if (new File(f, INDEX).isFile() && !isInUse(f)) {
				out.add(f);
			}
		}
		return out;
	}

	private static boolean isInUse(File folder) {
		File lock = new File(folder, LOCK);
		if (!lock.exists()) {
			return false;
		}
		try (RandomAccessFile f = new RandomAccessFile(lock, "rw"); FileLock l = f.getChannel().tryLock()) {
			return l == null;
		} catch (IOException | OverlappingFileLockException e) {
			return true;
		}
	}

	static List<Entry> read(File folder) throws IOException {
		Properties index = new Properties();
		try (InputStream in = Files.newInputStream(new File(folder, INDEX).toPath())) {
			index.load(in);
		}
		List<Entry> out = new ArrayList<>();
		for (String key : new java.util.TreeSet<>(index.stringPropertyNames())) {
			if (!key.endsWith(".file")) {
				continue;
			}
			String id = key.substring(0, key.length() - ".file".length());
			File text = new File(folder, id + ".txt");
			if (text.isFile()) {
				File file = path(index.getProperty(key));
				String stamp = index.getProperty(id + ".stamp", "");
				if (stamp.isEmpty() && file != null && file.isFile() && file.lastModified() > text.lastModified()) {
					stamp = "older"; // kept by a version that did not write it: the file is newer than the copy
				}
				out.add(new Entry(id, file, path(index.getProperty(id + ".temp")), new String(Files.readAllBytes(text.toPath()), StandardCharsets.UTF_8), stamp));
			}
		}
		return out;
	}

	private static File path(String path) {
		return path == null || path.isEmpty() ? null : new File(path);
	}

	static void forget(File folder) {
		FileUtils.deleteQuietly(folder);
	}
}
