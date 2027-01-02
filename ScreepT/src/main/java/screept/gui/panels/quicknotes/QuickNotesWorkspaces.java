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
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.log4j.Logger;

import various.common.light.files.UserProperties;

/**
 * Workspaces of the quick notes: separate notebooks, each one a Markdown file of its own in the notes folder.
 * The first one is the classic quick_notes.md, so the notes already written need no migration.
 * The list, the names and the current workspace are kept in quick_notes_workspaces.properties.
 * File names come from internal ids, never from what the user types: names are only labels.
 * Deleting a workspace moves its file to the "deleted" folder, it is never erased.
 * A workspace can hold others, up to {@link #MAX_LEVELS} levels. One linked to a folder shared with other people holds what is
 * in that folder ({@link SharedNotes}): the ids of the workspaces below it are "id/id in the folder".
 */
public final class QuickNotesWorkspaces {

	private static final Logger logger = Logger.getLogger(QuickNotesWorkspaces.class);

	public static final String MAIN_ID = "main";
	private static final String MAIN_NAME = "Notes";
	private static final int NAME_MAX = 40;
	public static final int MAX_LEVELS = 4;
	private static final int RECENT_MAX = 4;
	private static final String SETTINGS_FILE = "quick_notes_workspaces.properties";
	private static final String DELETED_DIR = "deleted";
	private static final Pattern NOTES_FILE = Pattern.compile("quick_notes_(ws[0-9a-z]+)\\.md");
	private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

	private final File dir;
	/** Id to name, in display order */
	private final Map<String, String> names = new LinkedHashMap<String, String>();
	private final Map<String, QuickNotesStore> stores = new HashMap<String, QuickNotesStore>();
	private String currentId = MAIN_ID;
	/** Id to the workspace that holds it; the ones on the first level are not here */
	private final Map<String, String> parents = new HashMap<String, String>();
	/** Id to the folder shared with others */
	private final Map<String, SharedNotes> shared = new LinkedHashMap<String, SharedNotes>();
	private final Set<String> favourites = new LinkedHashSet<String>();
	/** The last ones used, the newest first */
	private final List<String> recent = new ArrayList<String>();
	private String device;
	/** The list as it was last read or written here: what is different in the file was changed by another ScreepT */
	private Properties onDisk = new Properties();
	private Runnable onNews;

	public QuickNotesWorkspaces(File dir) {
		this.dir = dir.getAbsoluteFile();
		load();
	}

	/** Ids in display order: each one is followed by the ones it holds */
	public synchronized List<String> ids() {
		List<String> all = new ArrayList<String>();
		addBelow(null, all);
		return all;
	}

	private void addBelow(String parent, List<String> all) {
		for (String id : children(parent)) {
			all.add(id);
			addBelow(id, all);
		}
	}

	/** Workspaces held by another one; null = the ones on the first level */
	public synchronized List<String> children(String parent) {
		List<String> found = new ArrayList<String>();
		for (String id : names.keySet()) {
			String above = parents.get(id);
			if (above == null ? parent == null : above.equals(parent)) {
				found.add(id);
			}
		}
		SharedNotes space = parent == null ? null : space(parent);
		if (space != null) {
			for (SharedNotes.Item book : space.children(book(parent), true)) {
				found.add(root(parent) + "/" + book.id);
			}
		}
		return found;
	}

	/** Workspace that holds this one, null on the first level */
	public synchronized String parent(String id) {
		if (names.containsKey(id)) {
			return parents.get(id);
		}
		SharedNotes.Item book = space(id) == null ? null : space(id).get(book(id));
		SharedNotes.Item above = book == null ? null : space(id).get(book.parent);
		return above == null || above.deleted || SharedNotes.ROOT.equals(above.id) ? root(id) : root(id) + "/" + above.id;
	}

	/** 1 = first level */
	public synchronized int level(String id) {
		int level = 1;
		for (String above = parent(id); above != null && level < 32; above = parent(above)) {
			level++;
		}
		return level;
	}

	/** Levels below this workspace, 0 when it holds none */
	private int depthBelow(String id) {
		int depth = 0;
		for (String child : children(id)) {
			depth = Math.max(depth, 1 + depthBelow(child));
		}
		return depth;
	}

	/** The workspace and everything it holds */
	public synchronized List<String> branch(String id) {
		List<String> all = new ArrayList<String>();
		all.add(id);
		addBelow(id, all);
		return all;
	}

	/** Null when it is not there (any more) */
	public synchronized String name(String id) {
		String name = names.get(id);
		SharedNotes space = name == null && id != null ? space(id) : null;
		SharedNotes.Item book = space == null ? null : space.get(book(id));
		return book == null || book.deleted ? name : book.text;
	}

	/** Name of the backup file: each workspace has its own, or the backup of one would take the place of the one of another */
	synchronized String backupFileName(String id) {
		if (MAIN_ID.equals(id)) {
			return QuickNotesStore.BACKUP_FILE_NAME;
		}
		String name = plainPath(id);
		for (String other : ids()) {
			if (!other.equals(id) && plainPath(other).equalsIgnoreCase(name)) { // "Work?" and "Work!" would be the same file
				name += "_" + id.replaceAll("[^A-Za-z0-9]+", "-");
				break;
			}
		}
		return QuickNotesStore.BACKUP_FILE_NAME.replace(".md", "_" + name + ".md");
	}

	private String plainPath(String id) {
		return path(id).replaceAll("[^\\p{L}\\p{N} _-]+", "_");
	}

	/** Names from the first level: "Work / Project" */
	public synchronized String path(String id) {
		String path = name(id);
		int guard = 0;
		for (String above = parent(id); above != null && guard++ < 32; above = parent(above)) {
			path = name(above) + " / " + path;
		}
		return path;
	}

	public synchronized String currentId() {
		if (name(currentId) == null) {
			currentId = names.containsKey(root(currentId)) ? root(currentId) : names.keySet().iterator().next(); // deleted by others
		}
		return currentId;
	}

	/** Store of the current workspace */
	public synchronized QuickNotesStore current() {
		return store(currentId());
	}

	public synchronized QuickNotesStore store(String id) {
		QuickNotesStore store = stores.get(id);
		if (store == null) {
			SharedNotes space = space(id);
			store = space == null ? new QuickNotesStore(fileOf(id)) : new SharedNotesStore(space, book(id), fileOf(root(id)));
			stores.put(id, store);
		}
		return store;
	}

	public synchronized void setCurrent(String id) {
		if (name(id) != null) {
			currentId = id;
			recent.remove(id);
			recent.add(0, id);
			while (recent.size() > RECENT_MAX) {
				recent.remove(RECENT_MAX);
			}
			save();
		}
	}

	/** The last workspaces used, without the current one */
	public synchronized List<String> recent() {
		return existing(recent, currentId());
	}

	public synchronized List<String> favourites() {
		return existing(favourites, null);
	}

	private List<String> existing(Iterable<String> ids, String except) {
		List<String> found = new ArrayList<String>();
		for (String id : ids) {
			if (!id.equals(except) && name(id) != null) {
				found.add(id);
			}
		}
		return found;
	}

	public synchronized boolean isFavourite(String id) {
		return favourites.contains(id);
	}

	public synchronized void setFavourite(String id, boolean on) {
		if (on ? favourites.add(id) : favourites.remove(id)) {
			save();
		}
	}

	// ------------------------------------------------------------------ shared with others

	/** The shared folder the workspace is in, or null */
	private SharedNotes space(String id) {
		return shared.get(root(id));
	}

	private static String root(String id) {
		int slash = id.indexOf('/');
		return slash < 0 ? id : id.substring(0, slash);
	}

	private static String book(String id) {
		int slash = id.indexOf('/');
		return slash < 0 ? SharedNotes.ROOT : id.substring(slash + 1);
	}

	public synchronized boolean isShared(String id) {
		return space(id) != null;
	}

	/** The workspace is the one linked to the shared folder: the ones below it belong to the folder */
	public synchronized boolean isLink(String id) {
		return shared.containsKey(id);
	}

	/** Folder of a shared workspace, or null */
	public synchronized File sharedFolder(String id) {
		return isShared(id) ? space(id).folder() : null;
	}

	/** False when the folder of a shared workspace is not there now: the notes are the ones known by this PC */
	public synchronized boolean isReachable(String id) {
		return !isShared(id) || space(id).isAvailable();
	}

	/** Nobody wrote anything yet in the folder of the workspace */
	public synchronized boolean isSharedEmpty(String id) {
		return isShared(id) && space(id).isEmpty();
	}

	/**
	 * Links a folder that other people see too, and makes it the current workspace: the notes already there are shown.
	 * Returns the workspace already linked to that folder, if any, and null if the folder is not there.
	 */
	public synchronized String openShared(File folder) {
		if (folder == null || !folder.isDirectory()) {
			return null;
		}
		File chosen = SharedNotes.DIR.equals(folder.getName()) && folder.getParentFile() != null ? folder.getParentFile() : folder;
		for (Map.Entry<String, SharedNotes> entry : shared.entrySet()) {
			if (various.common.light.files.FileVarious.checkIfSameFile(entry.getValue().folder(), chosen)) {
				setCurrent(entry.getKey());
				return entry.getKey();
			}
		}
		String base = cleanName(chosen.getName().isEmpty() ? chosen.getPath() : chosen.getName());
		String name = base;
		for (int n = 2; nameTaken(name, null, null); n++) {
			name = base + " " + n;
		}
		String id = newId();
		names.put(id, name);
		link(id, chosen);
		shared.get(id).sync();
		setCurrent(id);
		return id;
	}

	private void link(String id, File folder) {
		SharedNotes space = new SharedNotes(folder, new File(dir, "shared_" + id + ".cache"), deviceId());
		shared.put(id, space);
		if (onNews != null) {
			space.start(onNews);
		}
	}

	/** Not the same on two PCs, nor in two copies of the application folder: each one writes its own file */
	private String deviceId() {
		if (device == null) {
			device = UUID.randomUUID().toString();
		}
		String here = device + "|" + System.getenv("COMPUTERNAME") + "|" + System.getenv("HOSTNAME") + "|" + System.getProperty("user.home") + "|" + dir;
		return UUID.nameUUIDFromBytes(here.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString().replace("-", "").substring(0, 16);
	}

	/** Starts looking at the shared folders; the action is called, on a background thread, when others wrote something */
	public synchronized void watchShared(Runnable onNews) {
		this.onNews = onNews;
		// last edits typed right before closing the application must not be lost
		Runtime.getRuntime().addShutdownHook(new Thread(this::syncShared, "QuickNotes-shared-flush"));
		for (SharedNotes space : shared.values()) {
			space.start(onNews);
		}
	}

	/** Shows what the others wrote in the notes already open. @return true if the ones of the current workspace changed */
	public synchronized boolean pullShared() {
		boolean changed = false;
		String shown = currentId();
		for (Map.Entry<String, QuickNotesStore> entry : stores.entrySet()) {
			if (entry.getValue() instanceof SharedNotesStore) {
				changed |= ((SharedNotesStore) entry.getValue()).pull() && entry.getKey().equals(shown);
			}
		}
		return changed;
	}

	// ------------------------------------------------------------------ changes

	/** Creates an empty workspace on the first level and makes it the current one; null if the name is empty or already used */
	public synchronized String create(String name) {
		return create(name, null);
	}

	/** Creates an empty workspace inside another one and makes it the current one; null if the name is not good or there are too many levels */
	public synchronized String create(String name, String parent) {
		String clean = cleanName(name);
		if (clean == null || nameTaken(clean, parent, null) || parent != null && !canHold(parent)) {
			return null;
		}
		String id;
		if (parent != null && isShared(parent)) {
			String book = SharedNotes.newId();
			space(parent).put(book, true, book(parent), children(parent).size(), false, "", Collections.<String>emptyList(), clean);
			id = root(parent) + "/" + book;
		} else {
			id = newId();
			names.put(id, clean);
			if (parent != null) {
				parents.put(id, parent);
			}
		}
		setCurrent(id);
		return id;
	}

	private String newId() {
		String id = "ws" + Long.toString(System.currentTimeMillis(), 36);
		while (names.containsKey(id)) {
			id = id + "x";
		}
		return id;
	}

	/** There is room for one more level below the workspace */
	public synchronized boolean canHold(String id) {
		return name(id) != null && level(id) < MAX_LEVELS;
	}

	/** Places where the workspace can be moved (null = first level); the ones inside a shared folder stay there */
	public synchronized List<String> placesFor(String id) {
		List<String> places = new ArrayList<String>();
		if (!names.containsKey(id)) {
			return places;
		}
		List<String> own = branch(id);
		if (parent(id) != null) {
			places.add(null);
		}
		for (String place : ids()) {
			if (!own.contains(place) && !isShared(place) && !place.equals(parent(id)) && level(place) + 1 + depthBelow(id) <= MAX_LEVELS) {
				places.add(place);
			}
		}
		return places;
	}

	/** Moves a workspace, with everything it holds, inside another one (null = first level); false if it cannot go there */
	public synchronized boolean move(String id, String parent) {
		if (!placesFor(id).contains(parent) || nameTaken(names.get(id), parent, id)) {
			return false;
		}
		if (parent == null) {
			parents.remove(id);
		} else {
			parents.put(id, parent);
		}
		save();
		return true;
	}

	/** Renames a workspace; false if the name is empty or already used by another one in the same place */
	public synchronized boolean rename(String id, String name) {
		String clean = cleanName(name);
		if (clean == null || name(id) == null || nameTaken(clean, parent(id), id)) {
			return false;
		}
		if (names.containsKey(id)) {
			names.put(id, clean); // of a shared folder, only here
		} else {
			SharedNotes.Item book = space(id).get(book(id));
			space(id).put(book.id, true, book.parent, book.order, false, "", book.tags, clean);
		}
		save();
		return true;
	}

	/** Some workspace stays when this one, with everything it holds, is deleted */
	public synchronized boolean canDelete(String id) {
		return name(id) != null && branch(id).size() < ids().size();
	}

	/**
	 * Deletes a workspace and everything it holds: the notes are moved to the "deleted" folder. The last workspace cannot be deleted.
	 * One linked to a shared folder is only taken away from here: the folder, and the others, keep the notes.
	 */
	public synchronized boolean delete(String id) throws IOException {
		if (!canDelete(id)) {
			return false;
		}
		flushAll();
		boolean forEverybody = isShared(id) && !isLink(id);
		List<String> branch = branch(id);
		Collections.reverse(branch); // from the bottom: if something goes wrong nothing is left without its place
		String next = parent(id);
		try {
			for (String one : branch) {
				if (isLink(one)) {
					unlink(one);
				} else if (isShared(one)) {
					if (forEverybody) {
						deleteBook(one);
					}
				} else {
					deleteFile(one);
				}
				stores.remove(one);
				favourites.remove(one);
				recent.remove(one);
			}
		} finally { // also when only some of them went
			if (name(currentId) == null) {
				currentId = next != null ? next : names.keySet().iterator().next();
			}
			save();
		}
		return true;
	}

	private void unlink(String id) throws IOException {
		SharedNotes space = shared.get(id);
		space.sync();
		boolean complete = space.isAvailable() && !space.isUnsaved();
		if (!complete) { // what the folder does not have stays readable on this PC
			for (String one : branch(id)) {
				QuickNotesStore store = store(one);
				if (!store.getNotes().isEmpty()) {
					store.backupTo(deletedDir(), "quick_notes_" + id + (one.equals(id) ? "" : "_" + book(one)) + "_" + LocalDateTime.now().format(STAMP) + ".md");
				}
			}
		}
		space.stop();
		shared.remove(id);
		names.remove(id);
		parents.remove(id);
		File cache = new File(dir, "shared_" + id + ".cache");
		if (complete && !cache.delete()) { // without the folder it holds changes that nobody has
			logger.warn("Cannot delete " + cache);
		}
	}

	/** For everybody: a copy of the notes stays in the "deleted" folder of this PC */
	private void deleteBook(String id) throws IOException {
		QuickNotesStore store = store(id);
		store.flush();
		if (!store.getNotes().isEmpty()) {
			store.backupTo(deletedDir(), "quick_notes_" + book(id) + "_" + LocalDateTime.now().format(STAMP) + ".md");
		}
		store.discard();
		SharedNotes space = space(id);
		for (SharedNotes.Item note : space.children(book(id), false)) {
			space.delete(note.id);
		}
		space.delete(book(id));
	}

	private void deleteFile(String id) throws IOException {
		QuickNotesStore store = store(id);
		store.flush();
		if (store.isDirty()) {
			throw new IOException("Cannot save " + store.getFile());
		}
		File file = fileOf(id);
		if (file.exists()) {
			String base = file.getName().replaceFirst("\\.md$", "");
			Files.move(file.toPath(), new File(deletedDir(), base + "_" + LocalDateTime.now().format(STAMP) + ".md").toPath());
		}
		store.discard(); // only now: if the file cannot be moved the workspace stays, and goes on saving
		stores.remove(id);
		names.remove(id);
		parents.remove(id);
	}

	private File deletedDir() throws IOException {
		File deleted = new File(dir, DELETED_DIR);
		if (!deleted.exists() && !deleted.mkdirs()) {
			throw new IOException("Cannot create folder " + deleted);
		}
		return deleted;
	}

	/**
	 * Creates a workspace with the notes of a quick notes file (the file is only read) and makes it the current one.
	 * Returns null, and changes nothing, if the name is empty or already used.
	 */
	public synchronized String importAsNew(String name, File source) throws IOException {
		String id = create(name);
		if (id == null) {
			return null;
		}
		QuickNotesStore store = store(id);
		store.importFrom(source);
		store.flush();
		return id;
	}

	/** Writes the pending changes of every workspace (on closing, or before showing another one) */
	public synchronized void flushAll() {
		for (QuickNotesStore store : stores.values()) {
			store.flush();
		}
	}

	/** Reads and writes the shared folders now (the others are done at every change) */
	public void syncShared() {
		List<SharedNotes> spaces;
		synchronized (this) {
			flushAll();
			spaces = new ArrayList<SharedNotes>(shared.values());
		}
		for (SharedNotes space : spaces) {
			space.sync();
		}
	}

	private File fileOf(String id) {
		return MAIN_ID.equals(id) ? new File(dir, QuickNotesStore.DEFAULT_FILE.getName()) : new File(dir, "quick_notes_" + id + ".md");
	}

	private static String cleanName(String name) {
		if (name == null) {
			return null;
		}
		String clean = name.trim().replaceAll("\\s+", " ");
		if (clean.isEmpty()) {
			return null;
		}
		return clean.length() > NAME_MAX ? clean.substring(0, NAME_MAX) : clean;
	}

	/** Another workspace (not exceptId) in the same place already has this name, ignoring case */
	private boolean nameTaken(String name, String parent, String exceptId) {
		for (String id : children(parent)) {
			if (!id.equals(exceptId) && name(id).equalsIgnoreCase(name)) {
				return true;
			}
		}
		return false;
	}

	private void load() {
		Properties p = null;
		try {
			p = UserProperties.read(new File(dir, SETTINGS_FILE));
		} catch (IOException e) {
			logger.warn("Cannot read quick notes workspaces", e);
		}
		take(p == null ? new Properties() : p);
		addLostFiles();
		onDisk = p == null ? toProperties() : p;
	}

	/** Workspaces with their notes but not in the list (it was damaged, or saved without them): they come back with a name to change */
	private void addLostFiles() {
		File[] files = dir.listFiles();
		Arrays.sort(files == null ? files = new File[0] : files);
		for (File file : files) {
			Matcher m = NOTES_FILE.matcher(file.getName());
			if (m.matches() && !names.containsKey(m.group(1)) && QuickNotesStore.countNotesIn(file) > 0) {
				String name = MAIN_NAME;
				for (int n = 2; nameTaken(name, null, null); n++) {
					name = MAIN_NAME + " " + n;
				}
				names.put(m.group(1), name);
			}
		}
	}

	private void take(Properties p) {
		names.clear();
		parents.clear();
		favourites.clear();
		recent.clear();
		for (String id : p.getProperty("ids", "").split(",")) {
			String name = p.getProperty("name." + id.trim());
			if (!id.trim().isEmpty() && name != null && !names.containsKey(id.trim())) {
				names.put(id.trim(), name);
			}
		}
		if (names.isEmpty()) {
			names.put(MAIN_ID, MAIN_NAME);
		}
		device = p.getProperty("device", device);
		for (String id : names.keySet()) {
			String folder = p.getProperty("shared." + id);
			if (folder != null && !shared.containsKey(id)) {
				link(id, new File(folder));
			}
		}
		for (String id : names.keySet()) {
			String parent = p.getProperty("parent." + id);
			if (parent != null && names.containsKey(parent) && !shared.containsKey(parent) && !branch(id).contains(parent)
					&& level(parent) < MAX_LEVELS) {
				parents.put(id, parent);
			}
		}
		addAll(p.getProperty("favourites", ""), favourites);
		addAll(p.getProperty("recent", ""), recent);
		currentId = p.getProperty("current", MAIN_ID);
		currentId = currentId(); // the first one if it is not there any more
	}

	private static void addAll(String ids, java.util.Collection<String> list) {
		for (String id : ids.split(",")) {
			if (!id.trim().isEmpty()) {
				list.add(id.trim());
			}
		}
	}

	/** Another ScreepT on the same folder may have changed the list after it was read here: its workspaces are taken, not cancelled */
	private void mergeDisk() throws IOException {
		Properties disk = UserProperties.read(new File(dir, SETTINGS_FILE));
		if (disk == null || disk.isEmpty() || disk.equals(onDisk)) {
			return;
		}
		Properties mine = toProperties();
		Properties merged = new Properties();
		merged.putAll(mine);
		Set<String> keys = new LinkedHashSet<String>(disk.stringPropertyNames());
		keys.addAll(onDisk.stringPropertyNames());
		for (String key : keys) {
			if (Objects.equals(mine.getProperty(key, ""), onDisk.getProperty(key, ""))) { // not changed here
				if (disk.containsKey(key)) {
					merged.setProperty(key, disk.getProperty(key));
				} else {
					merged.remove(key);
				}
			}
		}
		List<String> before = Arrays.asList(onDisk.getProperty("ids", "").split(","));
		List<String> theirs = Arrays.asList(disk.getProperty("ids", "").split(","));
		Set<String> ids = new LinkedHashSet<String>(names.keySet());
		for (String id : theirs) {
			if (!before.contains(id)) {
				ids.add(id);
			}
		}
		for (String id : names.keySet()) {
			if (before.contains(id) && !theirs.contains(id)) { // deleted there: it goes, unless it is the one shown or has changes to save
				QuickNotesStore store = stores.get(id);
				if (!id.equals(currentId) && !shared.containsKey(id) && (store == null || !store.isDirty())) {
					if (store != null) {
						store.discard();
						stores.remove(id);
					}
					ids.remove(id);
					continue;
				}
				for (String key : new String[] { "name." + id, "parent." + id, "shared." + id }) {
					if (mine.containsKey(key)) {
						merged.setProperty(key, mine.getProperty(key));
					}
				}
				if (!shared.containsKey(id)) {
					store(id).changed(); // its file is not there any more: written again
				}
			}
		}
		merged.setProperty("ids", String.join(",", ids));
		merged.setProperty("current", currentId);
		merged.setProperty("recent", mine.getProperty("recent"));
		take(merged);
	}

	private Properties toProperties() {
		Properties p = new Properties();
		p.setProperty("current", currentId);
		p.setProperty("ids", String.join(",", names.keySet()));
		for (Map.Entry<String, String> entry : names.entrySet()) {
			p.setProperty("name." + entry.getKey(), entry.getValue());
			if (parents.containsKey(entry.getKey())) {
				p.setProperty("parent." + entry.getKey(), parents.get(entry.getKey()));
			}
			if (shared.containsKey(entry.getKey())) {
				p.setProperty("shared." + entry.getKey(), shared.get(entry.getKey()).folder().getAbsolutePath());
			}
		}
		p.setProperty("favourites", String.join(",", favourites));
		p.setProperty("recent", String.join(",", recent));
		if (device != null) {
			p.setProperty("device", device);
		}
		return p;
	}

	private void save() {
		try {
			if (!dir.exists() && !dir.mkdirs()) {
				throw new IOException("Cannot create folder " + dir);
			}
			mergeDisk();
			Properties p = toProperties();
			UserProperties.save(new File(dir, SETTINGS_FILE), p, "ScreepT quick notes workspaces");
			onDisk = p;
		} catch (IOException e) {
			logger.warn("Cannot save quick notes workspaces", e);
		}
	}
}
