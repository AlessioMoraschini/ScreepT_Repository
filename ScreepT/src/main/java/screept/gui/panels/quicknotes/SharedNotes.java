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
package screept.gui.panels.quicknotes;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import org.apache.log4j.Logger;

import various.common.light.files.DriveFinder;
import various.common.light.files.FileWorker;

/**
 * Notes shared by more people through a folder that all of them see (Google Drive, OneDrive, Dropbox, a network folder):
 * ScreepT talks to no service, the folder is kept equal by the program of the cloud.
 * Every copy of ScreepT writes only a file of its own, with everything it knows, and reads the files of the others: two people
 * never write the same file, so the cloud has no conflict to solve. Every item counts the changes made by each copy
 * ({@link Item#seen}): the one that knows all the changes of the other wins; when both changed, nothing written is lost:
 * a changed note wins on a deleted one, and two different texts become two notes.
 * What is known is also kept on this PC, so the notes are there, and can be changed, when the folder is not.
 */
final class SharedNotes {

	private static final Logger logger = Logger.getLogger(SharedNotes.class);

	/** Folder made inside the shared one */
	static final String DIR = "ScreepT-notes";
	/** The workspace linked to the folder; the others are below it */
	static final String ROOT = "root";
	private static final String HEADER = "# ScreepT shared notes 1";
	/** Last line: without it the file is still being copied */
	private static final String END = "# end";
	private static final Pattern ID = Pattern.compile("[a-z0-9~]{1,64}");
	private static final long MAX_BYTES = 20L * 1024 * 1024;
	private static final int CHECK_SECONDS = 3;

	/** A note, or a workspace that holds notes. Never changed once made. */
	static final class Item {
		final String id;
		final boolean book;
		/** How many changes of each copy of ScreepT this version knows */
		final TreeMap<String, Integer> seen;
		final String parent;
		final double order;
		final boolean done;
		final boolean deleted;
		final String created;
		final List<String> tags;
		/** Text of the note, or name of the workspace */
		final String text;

		Item(String id, boolean book, Map<String, Integer> seen, String parent, double order, boolean done, boolean deleted,
				String created, Collection<String> tags, String text) {
			this.id = id;
			this.book = book;
			this.seen = new TreeMap<String, Integer>(seen);
			this.parent = parent;
			this.order = order;
			this.done = done;
			this.deleted = deleted;
			this.created = created;
			this.tags = Collections.unmodifiableList(new ArrayList<String>(tags));
			this.text = text;
		}

		private Item with(Map<String, Integer> versions) {
			return new Item(id, book, versions, parent, order, done, deleted, created, tags, text);
		}

		private boolean knows(Item other) {
			for (Map.Entry<String, Integer> change : other.seen.entrySet()) {
				Integer mine = seen.get(change.getKey());
				if (mine == null || mine < change.getValue()) {
					return false;
				}
			}
			return true;
		}

		private boolean sameContent(Item o) {
			return parent.equals(o.parent) && order == o.order && done == o.done && deleted == o.deleted && tags.equals(o.tags) && text.equals(o.text);
		}

		private String toLine() {
			StringBuilder versions = new StringBuilder();
			for (Map.Entry<String, Integer> change : seen.entrySet()) {
				versions.append(versions.length() == 0 ? "" : ",").append(change.getKey()).append(':').append(change.getValue());
			}
			return String.join("\t", book ? "W" : "N", id, versions, parent, Double.toString(order), (done ? "x" : "") + (deleted ? "d" : ""), created,
					String.join(",", tags), QuickNotesStore.escape(text).replace("\t", "\\t"));
		}

		/** @return null if the line is not one written by {@link #toLine()} */
		private static Item parse(String line) {
			String[] f = line.split("\t", -1);
			if (f.length != 9 || !ID.matcher(f[1]).matches() || !ID.matcher(f[3]).matches()) {
				return null;
			}
			try {
				Map<String, Integer> seen = new TreeMap<String, Integer>();
				for (String version : f[2].split(",")) {
					int colon = version.indexOf(':');
					seen.put(version.substring(0, colon), Integer.valueOf(version.substring(colon + 1)));
				}
				double order = Double.parseDouble(f[4]);
				return Double.isNaN(order) || Double.isInfinite(order) ? null : new Item(f[1], "W".equals(f[0]), seen, f[3], order, f[5].contains("x"),
						f[5].contains("d"), f[6], QuickNote.parseTags(f[7]), unescape(f[8]));
			} catch (RuntimeException e) {
				return null;
			}
		}

		private static String unescape(String text) {
			StringBuilder sb = new StringBuilder(text.length());
			for (int i = 0; i < text.length(); i++) {
				char c = text.charAt(i);
				if (c == '\\' && i + 1 < text.length()) {
					char next = text.charAt(++i);
					sb.append(next == 'n' ? '\n' : next == 't' ? '\t' : next);
				} else {
					sb.append(c);
				}
			}
			return sb.toString();
		}
	}

	private final Map<String, Item> items = new LinkedHashMap<String, Item>();
	/** Size and date of the files already read */
	private final Map<String, String> read = new HashMap<String, String>();
	private final Object disk = new Object();
	private final String device;
	private final File cache;
	private volatile File folder;
	private volatile boolean available;
	private volatile boolean unsaved;
	private volatile boolean uncached;
	private ScheduledExecutorService checker;
	private volatile Runnable onNews;

	/**
	 * @param folder the one that is shared: it is never created
	 * @param cache file of this PC with what is known
	 * @param device this copy of ScreepT: two copies must never have the same
	 */
	SharedNotes(File folder, File cache, String device) {
		this.folder = folder;
		this.cache = cache;
		this.device = device;
		List<Item> known = cache.isFile() ? readFile(cache) : null;
		if (known != null) {
			for (Item item : known) {
				merge(item);
			}
		}
		unsaved = known != null; // changes made without the folder, if any, are written when it is there
	}

	File folder() {
		return folder;
	}

	/** The folder was there at the last check */
	boolean isAvailable() {
		return available;
	}

	/** There are changes that the shared folder does not have */
	boolean isUnsaved() {
		return unsaved;
	}

	// ------------------------------------------------------------------ items

	synchronized Item get(String id) {
		return items.get(id);
	}

	/** The notes, or the workspaces, held by a workspace, in their order. What is in a workspace deleted by others goes to the first one. */
	synchronized List<Item> children(String parent, boolean books) {
		List<Item> found = new ArrayList<Item>();
		for (Item item : items.values()) {
			if (item.book == books && !item.deleted && !ROOT.equals(item.id) && parent.equals(home(item))) {
				found.add(item);
			}
		}
		Collections.sort(found, (a, b) -> {
			int c = Double.compare(a.order, b.order);
			return c != 0 ? c : a.id.compareTo(b.id);
		});
		return found;
	}

	/** Workspace where the item is shown */
	private String home(Item item) {
		Item above = items.get(item.parent);
		return above == null || above.deleted || !above.book ? ROOT : item.parent;
	}

	synchronized boolean isEmpty() {
		for (Item item : items.values()) {
			if (!item.deleted && !ROOT.equals(item.id)) {
				return false;
			}
		}
		return true;
	}

	static String newId() {
		return UUID.randomUUID().toString().replace("-", "").substring(0, 20);
	}

	/** Writes a change made here: it wins on everything known until now */
	synchronized void put(String id, boolean book, String parent, double order, boolean done, String created, Collection<String> tags, String text) {
		change(new Item(id, book, Collections.<String, Integer>emptyMap(), parent, order, done, false, created, tags, text));
	}

	/** The item stays, empty, to tell the others that it was deleted */
	synchronized void delete(String id) {
		Item item = items.get(id);
		if (item != null && !item.deleted) {
			change(new Item(id, item.book, item.seen, item.parent, item.order, false, true, item.created, Collections.<String>emptyList(), ""));
		}
	}

	private void change(Item item) {
		Item before = items.get(item.id);
		TreeMap<String, Integer> seen = new TreeMap<String, Integer>(before == null ? Collections.<String, Integer>emptyMap() : before.seen);
		Integer mine = seen.get(device);
		seen.put(device, mine == null ? 1 : mine + 1);
		items.put(item.id, item.with(seen));
		unsaved = true;
		uncached = true;
		if (checker != null && !checker.isShutdown()) {
			checker.execute(this::check);
		}
	}

	/** Takes a version that may come from another copy; the result does not depend on the order they come in. @return true if something changed */
	private boolean merge(Item other) {
		Item mine = items.get(other.id);
		if (mine == null) {
			items.put(other.id, other);
			return true;
		}
		boolean same = mine.sameContent(other);
		if (mine.knows(other) && (same || !other.knows(mine))) {
			return false;
		}
		if (other.knows(mine)) {
			if (!mine.knows(other)) {
				items.put(other.id, other);
				return !same;
			}
		}
		TreeMap<String, Integer> seen = new TreeMap<String, Integer>(mine.seen);
		for (Map.Entry<String, Integer> change : other.seen.entrySet()) {
			Integer known = seen.get(change.getKey());
			seen.put(change.getKey(), known == null ? change.getValue() : Math.max(known, change.getValue()));
		}
		if (mine.deleted != other.deleted) {
			items.put(other.id, (mine.deleted ? other : mine).with(seen));
			return mine.deleted;
		}
		boolean mineFirst = mine.text.compareTo(other.text) >= 0;
		Item first = mineFirst ? mine : other;
		Item second = mineFirst ? other : mine;
		TreeSet<String> tags = new TreeSet<String>(mine.tags);
		tags.addAll(other.tags);
		Item result = new Item(other.id, mine.book, seen, mine.parent.compareTo(other.parent) >= 0 ? mine.parent : other.parent, Math.max(mine.order, other.order),
				mine.done || other.done, mine.deleted, first.created, tags, first.text);
		items.put(other.id, result);
		boolean copied = false;
		if (!mine.book && !first.text.equals(second.text) && !second.text.trim().isEmpty()) {
			String base = second.id.length() > 40 ? second.id.substring(0, 40) : second.id;
			String copyId = base + "~" + UUID.nameUUIDFromBytes(second.text.getBytes(StandardCharsets.UTF_8)).toString().replace("-", "").substring(0, 16);
			copied = merge(new Item(copyId, false, Collections.singletonMap("copy", 1), second.parent, second.order, second.done, false, second.created, second.tags,
					second.text));
		}
		return copied || !mine.sameContent(result);
	}

	// ------------------------------------------------------------------ files

	/** Reads what the others wrote and writes what changed here. @return true if there is something new to show */
	boolean sync() {
		synchronized (disk) {
			boolean wasAvailable = available;
			File now = folder.isDirectory() ? folder : DriveFinder.find(folder);
			available = now != null && now.isDirectory();
			boolean news = wasAvailable != available;
			if (available) {
				folder = now;
				news |= readOthers();
			}
			try {
				String content = null;
				if (uncached) {
					uncached = false;
					content = serialize();
					String whole = content;
					FileWorker.saveSafely(cache, out -> out.write(whole.getBytes(StandardCharsets.UTF_8)));
				}
				File dir = new File(folder, DIR);
				if (available && unsaved && (dir.isDirectory() || dir.mkdir())) {
					unsaved = false; // before writing: what changes meanwhile is written the next time
					write(new File(dir, device + ".txt"), content == null ? serialize() : content);
				}
			} catch (IOException e) {
				unsaved = true;
				uncached = true;
				logger.warn("Cannot save the shared notes, they will be tried again: " + e);
			}
			return news;
		}
	}

	private boolean readOthers() {
		File[] files = new File(folder, DIR).listFiles((dir, name) -> name.endsWith(".txt"));
		boolean news = false;
		for (File file : files == null ? new File[0] : files) {
			String stamp = file.length() + "/" + file.lastModified();
			if (stamp.equals(read.get(file.getName()))) {
				continue;
			}
			List<Item> found = readFile(file);
			if (found == null) {
				continue; // still being copied: again at the next check
			}
			read.put(file.getName(), stamp);
			synchronized (this) {
				for (Item item : found) {
					news |= merge(item);
				}
			}
		}
		uncached |= news;
		return news;
	}

	private synchronized String serialize() {
		StringBuilder sb = new StringBuilder(HEADER).append('\n');
		for (Item item : items.values()) {
			sb.append(item.toLine()).append('\n');
		}
		return sb.append(END).append('\n').toString();
	}

	private static void write(File file, String content) throws IOException {
		byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
		if (file.length() != bytes.length || !Arrays.equals(Files.readAllBytes(file.toPath()), bytes)) { // else the cloud would send it again for nothing
			Files.write(file.toPath(), bytes);
		}
	}

	/** @return null if the file is not whole, or not one of these */
	private static List<Item> readFile(File file) {
		try {
			if (file.length() > MAX_BYTES) {
				return null;
			}
			// split only on \n: a note can hold the other line separators
			String[] lines = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).split("\n");
			if (lines.length < 2 || !HEADER.equals(lines[0]) || !END.equals(lines[lines.length - 1])) {
				return null;
			}
			List<Item> found = new ArrayList<Item>();
			for (String line : Arrays.asList(lines).subList(1, lines.length - 1)) {
				Item item = Item.parse(line);
				if (item != null) {
					found.add(item);
				}
			}
			return found;
		} catch (IOException e) {
			logger.warn("Cannot read shared notes " + file + ": " + e);
			return null;
		}
	}

	/** Checks the folder every few seconds, in the background; the action is called when there is something new to show */
	synchronized void start(Runnable onNews) {
		if (checker != null) {
			return;
		}
		checker = Executors.newSingleThreadScheduledExecutor(r -> {
			Thread thread = new Thread(r, "QuickNotes-shared");
			thread.setDaemon(true);
			return thread;
		});
		this.onNews = onNews;
		checker.scheduleWithFixedDelay(this::check, 0, CHECK_SECONDS, TimeUnit.SECONDS);
	}

	private void check() {
		try {
			if (sync()) {
				onNews.run();
			}
		} catch (RuntimeException e) {
			logger.error("Shared notes: check failed", e); // without this the next checks would stop
		}
	}

	synchronized void stop() {
		if (checker != null) {
			checker.shutdown();
		}
	}
}
