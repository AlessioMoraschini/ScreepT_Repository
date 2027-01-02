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
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.apache.log4j.Logger;

import resources.GeneralConfig;

import various.common.light.files.FileWorker;

/**
 * Persists quick notes as a readable Markdown task list ("- [ ] text"), so the file can also be opened in the editor.
 * Every change is saved automatically after a short pause; writes are atomic and the previous version is kept as .bak.
 */
public class QuickNotesStore {

	private static final Logger logger = Logger.getLogger(QuickNotesStore.class);

	public static final File DEFAULT_FILE = new File(GeneralConfig.RESOURCES_DIR + "QuickNotes/quick_notes.md");

	private static final String HEADER = "# ScreepT quick notes";
	private static final String COLLAPSED_FLAG = "<!-- completed-collapsed -->";
	/** Line with the tags of the workspace, also the ones without notes: "<!-- tags: a,b -->" */
	private static final String TAGS_PREFIX = "<!-- tags:";
	private static final Pattern NOTE_LINE = Pattern.compile("^- \\[([ xX])\\] (.*?)(?:\\s*<!-- (\\S+)(?: tags=(\\S*))? -->)?$",
			Pattern.DOTALL); // a note can hold the line separators of the web pages (U+2028): without it the line is not a note and is lost
	static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
	private static final int SAVE_DELAY_MS = 400;
	private static final int MAX_REMOVED = 200;

	/** Name of the file written in the backup folder (always the same: "update backup" overwrites it) */
	public static final String BACKUP_FILE_NAME = "quick_notes_backup.md";
	private static final String BACKUP_DIR_KEY = "backupFolder";

	private final File file;
	final List<QuickNote> notes = new ArrayList<>();
	final Set<String> knownTags = new TreeSet<>();
	private final Timer saveTimer;
	private volatile boolean dirty;
	private volatile boolean completedCollapsed;
	private volatile boolean discarded;
	/** The file is there but could not be read: the first save sets it aside instead of replacing it */
	private boolean unreadable;
	/** The damaged file that was already set aside: if the save fails after that, the next one does not do it again */
	private byte[] setAside;
	/** The file as it was last read or written here, and its notes (see {@link #key}): what is different now was changed by another ScreepT */
	private String onDisk;
	private List<String> notesOnDisk = new ArrayList<>();
	private volatile Consumer<Boolean> listener;
	private volatile boolean saveFailed;

	public QuickNotesStore(File file) {
		this(file, true);
		load();
		// last edits typed right before closing the application must not be lost
		Runtime.getRuntime().addShutdownHook(new Thread(this::flush, "QuickNotes-flush"));
	}

	/** For the notes that are not kept in the file: nothing is read, and who extends it saves them */
	QuickNotesStore(File file, @SuppressWarnings("unused") boolean inFile) {
		this.file = file.getAbsoluteFile();
		saveTimer = new Timer(SAVE_DELAY_MS, e -> flush());
		saveTimer.setRepeats(false);
	}

	/** @return true if there is something to save: from now on it counts as saved */
	synchronized boolean takeDirty() {
		boolean save = dirty && !discarded;
		saveTimer.stop();
		if (save) {
			dirty = false; // before reading the notes: what changes meanwhile is saved the next time
		}
		return save;
	}

	/** Tags of the workspace, also the ones that no note has (created from the tag bar) */
	public synchronized List<String> getKnownTags() {
		return new ArrayList<>(knownTags);
	}

	/** Adds a tag to the workspace; false when it was already there */
	public synchronized boolean addKnownTag(String tag) {
		if (tag == null || tag.isEmpty() || !knownTags.add(tag)) {
			return false;
		}
		changed();
		return true;
	}

	/** Snapshot of the notes, in saved order */
	public synchronized List<QuickNote> getNotes() {
		return new ArrayList<>(notes);
	}

	public synchronized boolean contains(QuickNote note) {
		return notes.contains(note);
	}

	/** Adds a note on top of the list */
	public synchronized QuickNote addFirst(String text) {
		QuickNote note = new QuickNote(text);
		notes.add(0, note);
		changed();
		return note;
	}

	/** Adds an empty note right after the given one */
	public synchronized QuickNote addAfter(QuickNote previous) {
		QuickNote note = new QuickNote("");
		int index = notes.indexOf(previous);
		notes.add(index < 0 ? 0 : index + 1, note);
		changed();
		return note;
	}

	public synchronized void remove(QuickNote note) {
		if (notes.remove(note)) {
			changed();
		}
	}

	/** Puts a note back at the given position (undo of a deletion) */
	public synchronized void insert(QuickNote note, int index) {
		notes.add(Math.max(0, Math.min(index, notes.size())), note);
		changed();
	}

	/** Removes every completed note of this workspace; returns how many */
	public synchronized int removeCompleted() {
		int before = notes.size();
		notes.removeIf(QuickNote::isDone);
		int removed = before - notes.size();
		if (removed > 0) {
			changed();
		}
		return removed;
	}

	/** Moves the note up (delta < 0) or down among the notes with the same done state */
	public synchronized boolean move(QuickNote note, int delta) {
		int index = notes.indexOf(note);
		for (int i = index + delta; index >= 0 && i >= 0 && i < notes.size(); i += delta) {
			if (notes.get(i).isDone() == note.isDone()) {
				notes.remove(index);
				notes.add(i, note);
				changed();
				return true;
			}
		}
		return false;
	}

	/**
	 * Puts a note right before (or after) another one (drag and drop). Returns false when nothing changed: unknown notes,
	 * the same note, or the note was already there.
	 */
	public synchronized boolean moveRelative(QuickNote note, QuickNote target, boolean after) {
		int from = notes.indexOf(note);
		if (from < 0 || note == target || !notes.contains(target)) {
			return false;
		}
		notes.remove(from);
		int to = notes.indexOf(target) + (after ? 1 : 0);
		if (to == from) {
			notes.add(from, note);
			return false;
		}
		notes.add(to, note);
		changed();
		return true;
	}

	public boolean isCompletedCollapsed() {
		return completedCollapsed;
	}

	public void setCompletedCollapsed(boolean completedCollapsed) {
		this.completedCollapsed = completedCollapsed;
		changed();
	}

	/** Marks the notes as modified: they are saved after a short pause */
	public void changed() {
		dirty = true;
		saveTimer.restart();
	}

	/** Saves now if there are pending changes */
	public synchronized void flush() {
		if (!takeDirty()) {
			return;
		}
		boolean merged = false;
		boolean failedBefore = saveFailed;
		try {
			merged = mergeDisk();
			String content = asWritten(serialize());
			write(content);
			onDisk = content;
			notesOnDisk = keys(notes);
			saveFailed = false;
		} catch (Exception e) {
			dirty = true;
			saveFailed = true;
			logger.error("Cannot save quick notes to " + file, e);
		}
		Consumer<Boolean> toTell = listener;
		if (toTell != null && (merged || saveFailed != failedBefore)) {
			boolean otherNotes = merged;
			if (SwingUtilities.isEventDispatchThread()) {
				toTell.accept(otherNotes); // at once: the cards on the screen must be the ones of these notes before anything else is typed
			} else {
				SwingUtilities.invokeLater(() -> toTell.accept(otherNotes));
			}
		}
	}

	/** @param listener called on the event thread when a save failed or works again, and (true) when the notes of another ScreepT came in */
	void setListener(Consumer<Boolean> listener) {
		this.listener = listener;
	}

	/** The last save did not work: the notes are only in memory */
	boolean isSaveFailed() {
		return saveFailed;
	}

	/** There are changes still to be written */
	boolean isDirty() {
		return dirty;
	}

	/**
	 * Another ScreepT on the same folder wrote the file after it was read here: its changes are taken, so the last one that saves does not
	 * cancel them. A note changed on both sides stays in both versions. @return true if the notes here are different
	 */
	private boolean mergeDisk() throws IOException {
		if (file.length() == 0) {
			return false;
		}
		String now = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
		if (now.equals(onDisk)) {
			return false;
		}
		QuickNotesStore other = new QuickNotesStore(file, false);
		unreadable = !other.loadFrom(file, false); // zeros of a crash, or another text in its place: not notes deleted by somebody
		if (unreadable) {
			return false;
		}
		List<String> theirs = keys(other.notes);
		List<String> gone = without(without(notesOnDisk, theirs), without(notesOnDisk, keys(notes))); // not the ones already taken away here too
		List<String> typedHere = without(keys(notes), notesOnDisk);
		List<String> typedThere = without(theirs, notesOnDisk);
		keepRemoved(gone);
		boolean changed = false;
		int at = 0;
		for (QuickNote note : other.notes) {
			String key = key(note);
			if (typedThere.remove(key) && !typedHere.remove(key)) {
				notes.add(at++, note);
				changed = true;
			} else {
				for (int i = 0; i < notes.size(); i++) {
					if (key(notes.get(i)).equals(key)) {
						at = i + 1;
						break;
					}
				}
			}
		}
		for (String key : gone) {
			for (int i = notes.size() - 1; i >= 0; i--) {
				if (key(notes.get(i)).equals(key)) {
					notes.remove(i);
					changed = true;
					break;
				}
			}
		}
		changed |= knownTags.addAll(other.knownTags);
		onDisk = now; // also if the save fails after this: at the next one these changes are not new
		notesOnDisk = theirs;
		return changed;
	}

	/**
	 * The notes here that the file does not have any more: deleted or changed by the other ScreepT, or an older copy of the file was put back.
	 * They are kept in a file of their own, the last {@value #MAX_REMOVED}: it can be read, and imported, like the one of the notes.
	 */
	private void keepRemoved(List<String> gone) throws IOException {
		QuickNotesStore removed = new QuickNotesStore(new File(file.getParentFile(), file.getName() + ".removed"), false);
		List<String> left = new ArrayList<>(gone);
		for (QuickNote note : notes) {
			if (left.remove(key(note))) {
				removed.notes.add(note);
			}
		}
		if (removed.notes.isEmpty()) {
			return;
		}
		if (removed.file.exists() && !removed.loadFrom(removed.file, true)) { // the older ones after the new ones
			throw new IOException("Cannot read " + removed.file); // not replaced: the notes stay here until it can be read
		}
		if (removed.notes.size() > MAX_REMOVED) {
			removed.notes.subList(MAX_REMOVED, removed.notes.size()).clear();
		}
		removed.backupTo(removed.file.getParentFile(), removed.file.getName());
	}

	/** The text as the file gives it back: what is not a character (half an emoji) is written as another one */
	private static String asWritten(String text) {
		return new String(text.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
	}

	/** A note as it is compared with the file; the time is not in it: a line written by hand has none */
	private static String key(QuickNote note) {
		return (note.isDone() ? "x " : "- ") + note.getTags() + asWritten(escape(note.getText())).replaceAll("\\s+$", ""); // as it is read again
	}

	/** Of the notes that go in the file: not the empty ones */
	private static List<String> keys(List<QuickNote> notes) {
		List<String> keys = new ArrayList<>(notes.size());
		for (QuickNote note : notes) {
			if (!note.isBlank()) {
				keys.add(key(note));
			}
		}
		return keys;
	}

	private static List<String> without(List<String> all, List<String> some) {
		List<String> left = new ArrayList<>(all);
		for (String one : some) {
			left.remove(one);
		}
		return left;
	}

	/** The workspace was deleted: nothing more is written for it */
	public synchronized void discard() {
		discarded = true;
		dirty = false;
		saveTimer.stop();
	}

	public File getFile() {
		return file;
	}

	private void write(String content) throws IOException {
		File dir = file.getParentFile();
		if (!dir.exists() && !dir.mkdirs()) {
			throw new IOException("Cannot create folder " + dir);
		}
		Path target = file.toPath();
		Path tmp = new File(dir, file.getName() + ".tmp").toPath();
		Files.write(tmp, content.getBytes(StandardCharsets.UTF_8));
		if (unreadable && Files.exists(target)) {
			byte[] damaged = Files.readAllBytes(target);
			if (!Arrays.equals(damaged, setAside)) {
				Files.write(new File(dir, file.getName() + ".unreadable-" + System.currentTimeMillis()).toPath(), damaged, StandardOpenOption.CREATE_NEW);
				setAside = damaged;
			}
		} else if (Files.exists(target) && Files.size(target) > 0) {
			backupFile().setWritable(true); // the copy of a "read only" file is read only too, and could not be replaced any more
			Files.copy(target, backupFile().toPath(), StandardCopyOption.REPLACE_EXISTING);
		}
		try {
			Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		} catch (AtomicMoveNotSupportedException e) {
			Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
		}
		unreadable = false; // only now: until then the file there is still the damaged one
		setAside = null;
	}

	private synchronized String serialize() {
		StringBuilder sb = new StringBuilder(HEADER).append("\r\n");
		if (completedCollapsed) {
			sb.append(COLLAPSED_FLAG).append("\r\n");
		}
		if (!knownTags.isEmpty()) {
			sb.append(TAGS_PREFIX).append(" ").append(String.join(",", knownTags)).append(" -->").append("\r\n");
		}
		sb.append("\r\n");
		for (QuickNote note : notes) {
			if (note.isBlank()) {
				continue;
			}
			sb.append("- [").append(note.isDone() ? 'x' : ' ').append("] ")
				.append(escape(note.getText()))
				.append("  <!-- ").append(STAMP.format(note.getCreated()));
			if (!note.getTags().isEmpty()) {
				sb.append(" tags=").append(String.join(",", note.getTags()));
			}
			sb.append(" -->\r\n");
		}
		return sb.toString();
	}

	private synchronized void load() {
		// an empty file is a write cut by a crash: the notes are in the copy
		if (file.length() > 0) {
			unreadable = !loadFrom(file, false);
			if (!unreadable) {
				notesOnDisk = keys(notes);
			}
		}
		if (file.length() == 0 || unreadable) {
			if (!(backupFile().exists() && loadFrom(backupFile(), false)) && unreadable) {
				loadFrom(file, true); // what is left of it
			}
		}
	}

	/** Zeros at the end, left by a crash; or a text without the title and without notes: something else was written in its place */
	private static boolean isDamaged(String text) {
		if (text.endsWith("\0")) {
			return true;
		}
		if (text.contains(HEADER) && text.indexOf('\0') < 0) {
			return false;
		}
		for (String line : text.split("\\r?\\n|\\r")) {
			if (NOTE_LINE.matcher(line).matches()) {
				return false;
			}
		}
		return true;
	}

	/** @param damagedToo also what is left in a damaged file. @return false if the file cannot be read (nothing is loaded then) */
	private boolean loadFrom(File source, boolean damagedToo) {
		try {
			String text = new String(Files.readAllBytes(source.toPath()), StandardCharsets.UTF_8);
			if (source == file) {
				onDisk = text;
			}
			if (!damagedToo && isDamaged(text)) {
				logger.warn("Not notes, or damaged: " + source);
				return false;
			}
			for (String line : damagedToo ? Arrays.asList(text.split("\\r?\\n|\\r")) : Files.readAllLines(source.toPath(), StandardCharsets.UTF_8)) {
				if (COLLAPSED_FLAG.equals(line.trim())) {
					completedCollapsed = true;
					continue;
				}
				if (line.trim().startsWith(TAGS_PREFIX)) {
					knownTags.addAll(parseKnownTags(line));
					continue;
				}
				Matcher m = NOTE_LINE.matcher(line);
				if (m.matches()) {
					notes.add(parseLine(line));
				}
			}
			logger.debug("Quick notes loaded: " + notes.size() + " from " + source);
			return true;
		} catch (Exception e) {
			logger.error("Cannot read quick notes from " + source, e);
			return false;
		}
	}

	// ---- backup / import ----

	/** Folder chosen by the user for the backup, or null if none was chosen yet */
	public File getBackupFolder() {
		Properties p = new Properties();
		File settings = settingsFile();
		if (settings.exists()) {
			try (InputStream in = Files.newInputStream(settings.toPath())) {
				p.load(in);
			} catch (IOException e) {
				logger.warn("Cannot read quick notes settings " + settings, e);
			}
		}
		String path = p.getProperty(BACKUP_DIR_KEY);
		return path == null || path.isEmpty() ? null : new File(path);
	}

	public void setBackupFolder(File folder) {
		Properties p = new Properties();
		p.setProperty(BACKUP_DIR_KEY, folder.getAbsolutePath());
		File settings = settingsFile();
		try {
			settings.getParentFile().mkdirs();
			FileWorker.saveSafely(settings, out -> p.store(out, "ScreepT quick notes settings"));
		} catch (IOException e) {
			logger.warn("Cannot save quick notes settings " + settings, e);
		}
	}

	/** Writes (or overwrites) the backup file in the given folder, with the current notes; returns the file written */
	public synchronized File backupTo(File folder, String fileName) throws IOException {
		if (!folder.exists() && !folder.mkdirs()) {
			throw new IOException("Cannot create folder " + folder);
		}
		File target = new File(folder, fileName);
		Path tmp = new File(folder, fileName + ".tmp").toPath();
		Files.write(tmp, serialize().getBytes(StandardCharsets.UTF_8));
		try {
			Files.move(tmp, target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		} catch (AtomicMoveNotSupportedException e) {
			Files.move(tmp, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
		}
		return target;
	}

	/** Number of notes a backup file contains, or -1 if it is not a quick notes file */
	public static int countNotesIn(File backup) {
		try {
			List<String> lines = Files.readAllLines(backup.toPath(), StandardCharsets.UTF_8);
			if (lines.isEmpty() || !HEADER.equals(lines.get(0).trim())) {
				return -1;
			}
			int count = 0;
			for (String line : lines) {
				if (NOTE_LINE.matcher(line).matches()) {
					count++;
				}
			}
			return count;
		} catch (Exception e) {
			return -1;
		}
	}

	/** Replaces ALL the current notes with the ones of the backup file (the caller already asked the user) */
	public synchronized void importFrom(File backup) throws IOException {
		List<QuickNote> imported = new ArrayList<>();
		boolean collapsed = false;
		Set<String> importedKnown = new TreeSet<>();
		for (String line : Files.readAllLines(backup.toPath(), StandardCharsets.UTF_8)) {
			if (COLLAPSED_FLAG.equals(line.trim())) {
				collapsed = true;
				continue;
			}
			if (line.trim().startsWith(TAGS_PREFIX)) {
				importedKnown.addAll(parseKnownTags(line));
				continue;
			}
			Matcher m = NOTE_LINE.matcher(line);
			if (m.matches()) {
				imported.add(parseLine(line));
			}
		}
		notes.clear();
		notes.addAll(imported);
		completedCollapsed = collapsed;
		knownTags.clear();
		knownTags.addAll(importedKnown);
		changed();
	}

	private File settingsFile() {
		return new File(file.getParentFile(), "quick_notes_settings.properties");
	}

	private File backupFile() {
		return new File(file.getParentFile(), file.getName() + ".bak");
	}

	/** The tags of a "<!-- tags: a,b -->" line */
	static List<String> parseKnownTags(String line) {
		String body = line.trim().substring(TAGS_PREFIX.length()).replace("-->", "");
		return QuickNote.parseTags(body);
	}

	/** One note from a line of the file, or null when the line is not a note */
	static QuickNote parseLine(String line) {
		Matcher m = NOTE_LINE.matcher(line);
		if (!m.matches()) {
			return null;
		}
		List<String> tags = m.group(4) == null ? Collections.<String>emptyList() : QuickNote.parseTags(m.group(4));
		return new QuickNote(unescape(m.group(2)), !" ".equals(m.group(1)), parseStamp(m.group(3)), tags);
	}

	static LocalDateTime parseStamp(String stamp) {
		try {
			return stamp == null ? null : LocalDateTime.parse(stamp, STAMP);
		} catch (DateTimeParseException e) {
			return null;
		}
	}

	/** One note per line: backslashes and line breaks are escaped */
	static String escape(String text) {
		return text.replace("\\", "\\\\").replace("\r", "").replace("\n", "\\n");
	}

	static String unescape(String text) {
		StringBuilder sb = new StringBuilder(text.length());
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (c == '\\' && i + 1 < text.length()) {
				char next = text.charAt(++i);
				sb.append(next == 'n' ? '\n' : next);
			} else {
				sb.append(c);
			}
		}
		return sb.toString();
	}
}
