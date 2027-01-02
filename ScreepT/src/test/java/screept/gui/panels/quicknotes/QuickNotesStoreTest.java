package screept.gui.panels.quicknotes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * The quick notes are the user's own data: what is written must come back identical, a crash or a bad write must not
 * lose them, and tags, done state and order are part of the data. Everything runs on files of a temporary folder.
 */
public class QuickNotesStoreTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private File file() {
		return new File(tmp.getRoot(), "notes/quick_notes.md");
	}

	private static List<String> texts(QuickNotesStore s) {
		List<String> out = new ArrayList<String>();
		for (QuickNote n : s.getNotes()) {
			out.add(n.getText());
		}
		return out;
	}

	// ------------------------------------------------------------------ the note itself

	@Test
	public void tagsAreNormalisedDeduplicatedAndShortened() {
		assertEquals(Arrays.asList("work", "home-office", "ab"), QuickNote.parseTags("Work, Home  Office;  ; a/b ,work"));
		assertEquals(Arrays.asList("x23456789012345678901".substring(0, 20)), QuickNote.parseTags("X23456789012345678901"));
		assertTrue(QuickNote.parseTags(null).isEmpty());
		assertTrue(QuickNote.parseTags(" , ; ").isEmpty());
		assertEquals(Arrays.asList("già", "ok_1.2"), QuickNote.parseTags("Già, ok_1.2"));
	}

	@Test
	public void noteKeepsMinutesTagsAndRefusesNulls() {
		LocalDateTime t = LocalDateTime.of(2026, 11, 23, 22, 15, 42, 999);
		QuickNote n = new QuickNote(null, true, t, Arrays.asList("a", "b", "a"));
		assertEquals("", n.getText());
		assertTrue(n.isBlank());
		assertTrue(n.isDone());
		assertEquals("seconds are not kept", LocalDateTime.of(2026, 11, 23, 22, 15), n.getCreated());
		assertEquals(Arrays.asList("a", "b"), n.getTags());
		assertTrue(n.hasTag("b"));
		assertFalse(n.hasTag("c"));
		n.setTags(null);
		assertTrue(n.getTags().isEmpty());
		n.setText("  \n ");
		assertTrue(n.isBlank());
		n.setText("x");
		assertFalse(n.isBlank());
		try {
			n.getTags().add("z");
			org.junit.Assert.fail("tags are read only from outside");
		} catch (UnsupportedOperationException expected) {
			// ok
		}
	}

	// ------------------------------------------------------------------ persistence

	@Test
	public void everythingWrittenComesBackIdentical() {
		QuickNotesStore s = new QuickNotesStore(file());
		QuickNote a = s.addFirst("buy milk");
		QuickNote b = s.addFirst("call [Anna] - about \"the\" thing <b>x</b> & more");
		b.setTags(Arrays.asList("home", "urgent"));
		a.setDone(true);
		s.addKnownTag("home");
		s.addKnownTag("work");
		s.setCompletedCollapsed(true);
		s.flush();
		assertTrue(file().isFile());

		QuickNotesStore back = new QuickNotesStore(file());
		assertEquals(Arrays.asList("call [Anna] - about \"the\" thing <b>x</b> & more", "buy milk"), texts(back));
		assertEquals(Arrays.asList("home", "urgent"), back.getNotes().get(0).getTags());
		assertTrue(back.getNotes().get(1).isDone());
		assertFalse(back.getNotes().get(0).isDone());
		assertEquals(b.getCreated(), back.getNotes().get(0).getCreated());
		assertEquals(Arrays.asList("home", "work"), back.getKnownTags());
		assertTrue(back.isCompletedCollapsed());
	}

	@Test
	public void multiLineTextAndBlankNotes() {
		QuickNotesStore s = new QuickNotesStore(file());
		s.addFirst("first line\nsecond line\n\nfourth");
		s.addFirst("   ");
		s.addFirst("");
		s.flush();
		QuickNotesStore back = new QuickNotesStore(file());
		assertEquals("blank notes are not saved", 1, back.getNotes().size());
		assertEquals("first line\nsecond line\n\nfourth", back.getNotes().get(0).getText());
	}

	@Test
	public void changesAreWrittenByTheTimerWithoutAnExplicitFlush() throws Exception {
		QuickNotesStore s = new QuickNotesStore(file());
		s.addFirst("autosaved");
		long end = System.currentTimeMillis() + 5000;
		while (!file().exists() && System.currentTimeMillis() < end) {
			Thread.sleep(50);
		}
		assertTrue("saved within the delay", file().isFile());
		assertTrue(new String(Files.readAllBytes(file().toPath()), StandardCharsets.UTF_8).contains("autosaved"));
	}

	@Test
	public void previousVersionIsKeptAndUsedWhenTheMainFileIsGone() throws Exception {
		QuickNotesStore s = new QuickNotesStore(file());
		s.addFirst("one");
		s.flush();
		s.addFirst("two");
		s.flush();
		File bak = new File(file().getPath() + ".bak");
		assertTrue("the version before the last write is kept", bak.isFile());
		assertTrue(file().delete());
		QuickNotesStore recovered = new QuickNotesStore(file());
		assertEquals("only what the backup had", Arrays.asList("one"), texts(recovered));
	}

	@Test
	public void discardedStoreNeverWrites() {
		QuickNotesStore s = new QuickNotesStore(file());
		s.addFirst("never saved");
		s.discard();
		s.flush();
		assertFalse(file().exists());
	}

	@Test
	public void damagedLinesAreIgnoredAndTheRestLoads() throws Exception {
		File f = file();
		assertTrue(f.getParentFile().mkdirs());
		String text = "# ScreepT quick notes\r\n\r\nnot a note\r\n- [ ] good one  <!-- 2026-01-02T03:04 tags=a,b -->\r\n- [x] done one  <!-- 2026-01-02T03:05 -->\r\n- [?] broken\r\n";
		Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
		QuickNotesStore s = new QuickNotesStore(f);
		assertEquals(Arrays.asList("good one", "done one"), texts(s));
		assertEquals(Arrays.asList("a", "b"), s.getNotes().get(0).getTags());
		assertEquals(LocalDateTime.of(2026, 1, 2, 3, 4), s.getNotes().get(0).getCreated());
		assertTrue(s.getNotes().get(1).isDone());
	}

	// ------------------------------------------------------------------ editing

	@Test
	public void orderingAndRemoval() {
		QuickNotesStore s = new QuickNotesStore(file());
		QuickNote c = s.addFirst("c");
		QuickNote b = s.addFirst("b");
		QuickNote a = s.addFirst("a");
		assertEquals(Arrays.asList("a", "b", "c"), texts(s));
		QuickNote after = s.addAfter(a);
		after.setText("a2");
		assertEquals(Arrays.asList("a", "a2", "b", "c"), texts(s));
		assertTrue(s.move(c, -1));
		assertEquals(Arrays.asList("a", "a2", "c", "b"), texts(s));
		assertFalse("cannot go above the first", s.move(a, -1));
		assertFalse("cannot go below the last", s.move(b, 1));
		s.insert(new QuickNote("z"), 99);
		s.insert(new QuickNote("y"), -5);
		assertEquals(Arrays.asList("y", "a", "a2", "c", "b", "z"), texts(s));
		s.remove(after);
		assertFalse(s.contains(after));
		assertEquals(5, s.getNotes().size());
	}

	@Test
	public void movingSkipsNotesWithAnotherDoneStateAndCompletedOnesCanBeCleared() {
		QuickNotesStore s = new QuickNotesStore(file());
		QuickNote c = s.addFirst("c");
		QuickNote done = s.addFirst("done");
		done.setDone(true);
		QuickNote a = s.addFirst("a");
		assertTrue(s.move(a, 1));
		assertEquals("a jumps over the done note, notes stay in their group", Arrays.asList("done", "c", "a"), texts(s));
		assertEquals(1, s.removeCompleted());
		assertEquals(Arrays.asList("c", "a"), texts(s));
		assertEquals(0, s.removeCompleted());
		assertNotEquals(c, a);
	}

	@Test
	public void knownTagsAreUniqueAndSorted() {
		QuickNotesStore s = new QuickNotesStore(file());
		assertTrue(s.addKnownTag("zeta"));
		assertTrue(s.addKnownTag("alpha"));
		assertFalse(s.addKnownTag("alpha"));
		assertFalse(s.addKnownTag(""));
		assertFalse(s.addKnownTag(null));
		assertEquals(Arrays.asList("alpha", "zeta"), s.getKnownTags());
	}

	// ------------------------------------------------------------------ backup and import

	@Test
	public void backupCanBeCountedAndImportedBack() throws Exception {
		QuickNotesStore s = new QuickNotesStore(file());
		s.addFirst("one");
		s.addFirst("two").setDone(true);
		s.addKnownTag("t");
		File folder = new File(tmp.getRoot(), "backups");
		File backup = s.backupTo(folder, QuickNotesStore.BACKUP_FILE_NAME);
		assertTrue(backup.isFile());
		assertEquals(2, QuickNotesStore.countNotesIn(backup));

		QuickNotesStore other = new QuickNotesStore(new File(tmp.getRoot(), "other/notes.md"));
		other.addFirst("will be replaced");
		other.importFrom(backup);
		assertEquals(Arrays.asList("two", "one"), texts(other));
		assertTrue(other.getNotes().get(0).isDone());
		assertEquals(Arrays.asList("t"), other.getKnownTags());

		File notABackup = new File(tmp.getRoot(), "random.txt");
		Files.write(notABackup.toPath(), "hello".getBytes(StandardCharsets.UTF_8));
		assertEquals(-1, QuickNotesStore.countNotesIn(notABackup));
		assertEquals(-1, QuickNotesStore.countNotesIn(new File(tmp.getRoot(), "missing.md")));
	}

	@Test
	public void backupFolderChoiceIsRemembered() {
		QuickNotesStore s = new QuickNotesStore(file());
		assertEquals(null, s.getBackupFolder());
		File chosen = new File(tmp.getRoot(), "my backups");
		s.setBackupFolder(chosen);
		assertEquals(chosen.getAbsoluteFile(), new QuickNotesStore(file()).getBackupFolder().getAbsoluteFile());
	}

	// ------------------------------------------------------------------ workspaces

	/** All the workspaces were saved with the same name in the backup folder: only the last one was left */
	@Test
	public void eachWorkspaceHasItsOwnBackupFile() throws Exception {
		QuickNotesWorkspaces w = new QuickNotesWorkspaces(new File(tmp.getRoot(), "ws"));
		String work = w.create("Work: 2027/a");
		String inside = w.create("Inside", work);
		assertEquals(QuickNotesStore.BACKUP_FILE_NAME, w.backupFileName(QuickNotesWorkspaces.MAIN_ID));
		assertEquals("quick_notes_backup_Work_ 2027_a.md", w.backupFileName(work));
		assertEquals("quick_notes_backup_Work_ 2027_a _ Inside.md", w.backupFileName(inside));

		java.util.Set<String> names = new java.util.HashSet<String>();
		w.create("Job?");
		w.create("job!");
		w.create("Work: 2027_a _ Inside"); // as the one inside the other
		for (String id : w.ids()) {
			assertTrue(w.name(id), names.add(w.backupFileName(id).toLowerCase(java.util.Locale.ROOT)));
		}
		assertEquals(6, names.size());
	}

	@Test
	public void workspacesKeepSeparateNotesAndRememberTheCurrentOne() throws Exception {
		File base = new File(tmp.getRoot(), "ws/quick_notes.md");
		QuickNotesWorkspaces w = new QuickNotesWorkspaces(base);
		assertTrue(w.ids().contains(QuickNotesWorkspaces.MAIN_ID));
		assertEquals(QuickNotesWorkspaces.MAIN_ID, w.currentId());
		w.current().addFirst("in main");

		String work = w.create("Work");
		assertTrue(w.ids().contains(work));
		assertEquals("Work", w.name(work));
		w.store(work).addFirst("in work");
		assertEquals("main is untouched", Arrays.asList("in main"), texts(w.store(QuickNotesWorkspaces.MAIN_ID)));
		assertEquals(Arrays.asList("in work"), texts(w.store(work)));

		w.setCurrent(work);
		assertEquals(work, w.currentId());
		assertTrue(w.rename(work, "Job"));
		assertEquals("Job", w.name(work));
		w.flushAll();

		QuickNotesWorkspaces again = new QuickNotesWorkspaces(base);
		assertEquals(work, again.currentId());
		assertEquals("Job", again.name(work));
		assertEquals(Arrays.asList("in work"), texts(again.current()));

		again.setCurrent(QuickNotesWorkspaces.MAIN_ID);
		assertTrue(again.delete(work));
		assertFalse(again.ids().contains(work));
		assertEquals(Arrays.asList("in main"), texts(again.current()));
	}

	@Test
	public void moveRelativePutsANoteBeforeOrAfterAnother() {
		QuickNotesStore store = new QuickNotesStore(file());
		QuickNote a = store.addFirst("a"), b = store.addFirst("b"), c = store.addFirst("c"), d = store.addFirst("d");
		assertEquals(Arrays.asList("d", "c", "b", "a"), texts(store));
		assertTrue(store.moveRelative(d, a, true));
		assertEquals(Arrays.asList("c", "b", "a", "d"), texts(store));
		assertTrue(store.moveRelative(d, c, false));
		assertEquals(Arrays.asList("d", "c", "b", "a"), texts(store));
		assertTrue(store.moveRelative(a, c, false));
		assertEquals(Arrays.asList("d", "a", "c", "b"), texts(store));
		assertTrue(store.moveRelative(d, b, false));
		assertEquals(Arrays.asList("a", "c", "d", "b"), texts(store));
		// nothing changes: same place, itself, unknown notes
		assertFalse(store.moveRelative(c, a, true));
		assertFalse(store.moveRelative(c, d, false));
		assertFalse(store.moveRelative(a, a, true));
		assertFalse(store.moveRelative(a, new QuickNote("stranger"), true));
		assertFalse(store.moveRelative(new QuickNote("stranger"), a, true));
		assertEquals(Arrays.asList("a", "c", "d", "b"), texts(store));
		store.flush();
		assertEquals("the order is saved", Arrays.asList("a", "c", "d", "b"), texts(new QuickNotesStore(file())));
	}

	/** Text copied from a web page can hold U+2028: the note was written and then not read any more */
	@Test
	public void unicodeLineSeparatorsAreKept() throws Exception {
		java.io.File file = new java.io.File(java.nio.file.Files.createTempDirectory("notes").toFile(), "n.md");
		String text = "one\u2028two\u2029three\u0085four";
		QuickNotesStore store = new QuickNotesStore(file);
		store.addFirst(text);
		store.flush();
		org.junit.Assert.assertEquals(1, new QuickNotesStore(file).getNotes().size());
		org.junit.Assert.assertEquals(text, new QuickNotesStore(file).getNotes().get(0).getText());
	}

	@Test
	public void anEmptyFileIsReadFromTheCopy() throws Exception {
		java.io.File file = new java.io.File(java.nio.file.Files.createTempDirectory("notes").toFile(), "n.md");
		QuickNotesStore store = new QuickNotesStore(file);
		store.addFirst("first");
		store.flush();
		store.addFirst("second");
		store.flush();
		java.nio.file.Files.write(file.toPath(), new byte[0]);
		QuickNotesStore again = new QuickNotesStore(file);
		org.junit.Assert.assertEquals("first", again.getNotes().get(0).getText());
		again.addFirst("third");
		again.flush();
		org.junit.Assert.assertEquals(2, new QuickNotesStore(file).getNotes().size());
	}

	/** Bytes that are not UTF-8 stop the reading: the file must not be replaced by an empty list */
	@Test
	public void anUnreadableFileIsSetAside() throws Exception {
		java.io.File file = new java.io.File(java.nio.file.Files.createTempDirectory("notes").toFile(), "n.md");
		byte[] damaged = { '-', ' ', '[', ' ', ']', ' ', (byte) 0xC3, (byte) 0x28, '\n' };
		java.nio.file.Files.write(file.toPath(), damaged);
		QuickNotesStore store = new QuickNotesStore(file);
		store.addFirst("new");
		store.flush();
		java.io.File[] aside = file.getParentFile().listFiles((d, n) -> n.contains(".unreadable-"));
		org.junit.Assert.assertEquals(1, aside.length);
		org.junit.Assert.assertArrayEquals(damaged, java.nio.file.Files.readAllBytes(aside[0].toPath()));
	}

	// ------------------------------------------------------------------ saves that do not succeed

	private static String[] aside(File file) {
		return file.getParentFile().list((d, n) -> n.contains(".unreadable-"));
	}

	/** Each attempt put the same damaged file aside again, and from the second one its zeros took the place of the good copy */
	@Test
	public void aDamagedFileThatCannotBeReplacedLeavesTheGoodCopyAlone() throws Exception {
		File bak = new File(file().getPath() + ".bak");
		QuickNotesStore before = new QuickNotesStore(file());
		before.addFirst("one");
		before.flush();
		before.addFirst("two");
		before.flush();
		byte[] good = Files.readAllBytes(bak.toPath());
		byte[] zeros = new byte[(int) file().length()];
		Files.write(file().toPath(), zeros);

		QuickNotesStore store = new QuickNotesStore(file());
		store.addFirst("new");
		try (java.io.RandomAccessFile held = new java.io.RandomAccessFile(file(), "r")) { // Windows: it cannot be replaced
			for (int i = 0; i < 4; i++) {
				store.changed();
				store.flush();
				Thread.sleep(3);
			}
			org.junit.Assume.assumeTrue(store.isSaveFailed());
			org.junit.Assert.assertArrayEquals(good, Files.readAllBytes(bak.toPath()));
			assertEquals(1, aside(file()).length);
		}
		store.changed();
		store.flush();
		assertFalse(store.isSaveFailed());
		assertEquals(Arrays.asList("new", "one"), texts(new QuickNotesStore(file())));
		org.junit.Assert.assertArrayEquals(good, Files.readAllBytes(bak.toPath()));
		assertEquals(1, aside(file()).length);

		Files.write(file().toPath(), new byte[7]); // damaged again, in another way: this one is kept too
		store.addFirst("newer");
		store.flush();
		assertEquals(2, aside(file()).length);
		assertEquals(Arrays.asList("newer", "new", "one"), texts(new QuickNotesStore(file())));
	}

	/** The list of the removed notes could not be read: it was replaced by the last ones only */
	@Test
	public void theRemovedNotesAreNotReplacedWhenTheyCannotBeRead() throws Exception {
		File removed = new File(file().getPath() + ".removed");
		QuickNotesStore here = new QuickNotesStore(file());
		here.addFirst("a");
		here.addFirst("b");
		here.addFirst("c");
		here.flush();
		removeElsewhere("a");
		here.changed();
		here.flush();
		assertEquals(Arrays.asList("a"), texts(new QuickNotesStore(removed)));

		assertTrue(removed.delete());
		assertTrue(removed.mkdir()); // there, and it cannot be read
		removeElsewhere("b");
		here.changed();
		here.flush();
		assertTrue(here.isSaveFailed());
		assertTrue(removed.isDirectory());
		assertEquals("still here", Arrays.asList("c", "b"), texts(here));

		assertTrue(removed.delete());
		byte[] list = "# ScreepT quick notes\n- [ ] caff\u00e8\n".getBytes(StandardCharsets.ISO_8859_1); // saved by another editor
		Files.write(removed.toPath(), list);
		here.changed();
		here.flush();
		assertFalse(here.isSaveFailed());
		assertEquals(Arrays.asList("c"), texts(here));
		assertEquals(Arrays.asList("b", "caff\uFFFD"), texts(new QuickNotesStore(removed)));
	}

	private void removeElsewhere(String text) {
		QuickNotesStore other = new QuickNotesStore(file());
		for (QuickNote note : other.getNotes()) {
			if (note.getText().equals(text)) {
				other.remove(note);
			}
		}
		other.flush();
	}

	/** The copy took the "read only" of the file, and the notes could not be saved any more even after taking it away */
	@Test
	public void savingWorksAgainWhenTheFileIsNoLongerReadOnly() {
		QuickNotesStore store = new QuickNotesStore(file());
		store.addFirst("one");
		store.flush();
		assertTrue(file().setReadOnly());
		store.addFirst("two");
		store.flush();
		assertTrue(file().setWritable(true));
		store.changed();
		store.flush();
		assertFalse(store.isSaveFailed());
		assertEquals(Arrays.asList("two", "one"), texts(new QuickNotesStore(file())));
	}

	/** The list of the workspaces: cut by a full disk or a crash, the notebooks would no longer be found */
	@Test
	public void theListOfTheWorkspacesIsReplacedNotWrittenInPlace() throws Exception {
		File dir = new File(tmp.getRoot(), "ws");
		QuickNotesWorkspaces w = new QuickNotesWorkspaces(dir);
		w.create("Work");
		File[] lists = dir.listFiles((folder, name) -> name.endsWith(".properties"));
		assertEquals(1, lists.length);
		File link = new File(tmp.getRoot(), "link"); // changes too when the file is written in place
		Files.createLink(link.toPath(), lists[0].toPath());
		byte[] before = Files.readAllBytes(link.toPath());
		w.create("Home");
		org.junit.Assert.assertArrayEquals(before, Files.readAllBytes(link.toPath()));
		assertEquals(3, new QuickNotesWorkspaces(dir).ids().size());
	}

	private static List<String> names(QuickNotesWorkspaces w) {
		List<String> names = new ArrayList<String>();
		for (String id : w.ids()) {
			names.add(w.name(id));
		}
		return names;
	}

	private static final String LIST = "quick_notes_workspaces.properties";

	/** The list empty, filled with zeros or broken: it was written again with the first workspace only, the notes of the others could not be reached any more */
	@Test
	public void aDamagedListOfWorkspacesIsSetAsideAndTheNotesAreFoundAgain() throws Exception {
		byte[][] damages = { new byte[0], new byte[200], "ids=main\nname.main=\\u12".getBytes("UTF-8") };
		for (int i = 0; i < damages.length; i++) {
			File dir = tmp.newFolder("damaged" + i);
			QuickNotesWorkspaces w = new QuickNotesWorkspaces(dir);
			w.store(w.create("Work")).addFirst("precious");
			w.flushAll();
			Files.write(new File(dir, LIST).toPath(), damages[i]);
			QuickNotesWorkspaces again = new QuickNotesWorkspaces(dir);
			assertEquals(2, again.ids().size());
			assertEquals(Arrays.asList("precious"), texts(again.store(again.ids().get(1))));
			again.create("Other");
			assertEquals(3, new QuickNotesWorkspaces(dir).ids().size());
			File[] aside = dir.listFiles((d, n) -> n.startsWith(LIST + ".unreadable-"));
			assertEquals(damages[i].length == 0 ? 0 : 1, aside.length);
			if (aside.length > 0) {
				org.junit.Assert.assertArrayEquals(damages[i], Files.readAllBytes(aside[0].toPath()));
			}
		}
	}

	/** The list cannot be read only for a moment, at the start: then it is there again, with its names */
	@Test
	public void aListReadableAgainKeepsItsNames() throws Exception {
		File dir = tmp.newFolder("moment");
		QuickNotesWorkspaces w = new QuickNotesWorkspaces(dir);
		String work = w.create("Work");
		w.store(work).addFirst("precious");
		w.create("Inside", work);
		w.flushAll();
		File list = new File(dir, LIST);
		File away = new File(dir, "away");
		Files.move(list.toPath(), away.toPath());
		assertTrue(list.mkdir()); // on every system this cannot be read as a file
		QuickNotesWorkspaces again = new QuickNotesWorkspaces(dir);
		again.create("While away");
		assertTrue("nothing can be written in its place", list.isDirectory());
		assertTrue(list.delete());
		Files.move(away.toPath(), list.toPath());
		again.create("Other");
		assertEquals(Arrays.asList("Notes", "Work", "Inside", "While away", "Other"), names(again));
		assertEquals(Arrays.asList("Notes", "Work", "Inside", "While away", "Other"), names(new QuickNotesWorkspaces(dir)));
	}

	/** The notes were closed before they were moved: when that failed the workspace stayed, and nothing typed in it was saved any more */
	@Test
	public void aWorkspaceThatCannotBeDeletedGoesOnSaving() throws Exception {
		File dir = tmp.newFolder("stays");
		QuickNotesWorkspaces w = new QuickNotesWorkspaces(dir);
		String work = w.create("Work");
		QuickNotesStore shown = w.store(work);
		shown.addFirst("before");
		w.flushAll();
		Files.write(new File(dir, "deleted").toPath(), new byte[1]); // a file where the folder should be
		try {
			w.delete(work);
			org.junit.Assert.fail("it cannot be deleted");
		} catch (java.io.IOException expected) {
			// told by the panel
		}
		shown.addFirst("after");
		shown.flush();
		assertEquals(Arrays.asList("after", "before"), texts(new QuickNotesStore(shown.getFile())));
	}

	/** Two ScreepT on the same folder: the last one that saved cancelled the notes of the other */
	@Test
	public void theNotesOfTwoInstancesAreAllKept() {
		QuickNotesStore start = new QuickNotesStore(file());
		for (String text : new String[] { "e", "d", "c", "b", "a" }) {
			start.addFirst(text);
		}
		start.flush();
		QuickNotesStore one = new QuickNotesStore(file());
		QuickNotesStore two = new QuickNotesStore(file());
		one.addFirst("from one");
		one.getNotes().get(1).setText("a of one"); // changed on both sides: both versions stay
		one.getNotes().get(2).setText("b of one"); // only here: it replaces the old one
		one.remove(one.getNotes().get(3)); // c, deleted only here
		one.addKnownTag("one");
		one.flush();
		two.getNotes().get(0).setText("a of two");
		two.getNotes().get(3).setDone(true);
		two.addFirst("from two");
		two.addAfter(two.getNotes().get(0)); // still empty: it must not go away while it is typed
		two.flush();
		List<String> expected = Arrays.asList("a of one", "a of two", "b of one", "d", "e", "from one", "from two");
		List<String> saved = texts(new QuickNotesStore(file()));
		java.util.Collections.sort(saved);
		assertEquals(expected, saved);
		assertEquals("with the empty one", 8, two.getNotes().size());
		one.changed();
		one.flush();
		saved = texts(one);
		java.util.Collections.sort(saved);
		assertEquals(expected, saved);
		assertEquals(Arrays.asList("one"), new QuickNotesStore(file()).getKnownTags());
		for (int i = 0; i < 3; i++) { // and nothing grows by itself
			two.changed();
			two.flush();
			one.changed();
			one.flush();
		}
		assertEquals(7, new QuickNotesStore(file()).getNotes().size());
	}

	@Test
	public void linesWithoutATimeAreNotDoubledByTwoInstances() throws Exception {
		file().getParentFile().mkdirs();
		Files.write(file().toPath(), "# ScreepT quick notes\n\n- [ ] by hand  \n- [ ] by hand\n".getBytes("UTF-8"));
		QuickNotesStore one = new QuickNotesStore(file());
		QuickNotesStore two = new QuickNotesStore(file());
		one.addFirst("one  ");
		one.flush();
		two.addFirst("two");
		two.flush();
		one.changed();
		one.flush();
		assertEquals(4, new QuickNotesStore(file()).getNotes().size());
	}

	@Test
	public void theWorkspacesOfTwoInstancesAreAllKept() throws Exception {
		File dir = tmp.newFolder("two");
		QuickNotesWorkspaces start = new QuickNotesWorkspaces(dir);
		start.create("Old");
		String gone = start.create("Gone");
		QuickNotesWorkspaces one = new QuickNotesWorkspaces(dir);
		QuickNotesWorkspaces two = new QuickNotesWorkspaces(dir);
		String first = one.create("First");
		one.create("Inside", first);
		one.rename(one.ids().get(1), "Renamed");
		one.delete(gone);
		one.setCurrent(QuickNotesWorkspaces.MAIN_ID);
		two.setCurrent(QuickNotesWorkspaces.MAIN_ID);
		two.create("Second");
		List<String> expected = Arrays.asList("Notes", "Renamed", "First", "Inside", "Second");
		assertEquals(new java.util.TreeSet<String>(expected), new java.util.TreeSet<String>(names(two)));
		assertEquals(new java.util.TreeSet<String>(expected), new java.util.TreeSet<String>(names(new QuickNotesWorkspaces(dir))));
		assertEquals(5, two.ids().size());
	}

	/** Deleted in one window while the other is using it: what the other has is written again */
	@Test
	public void aWorkspaceInUseStaysWhenTheOtherInstanceDeletesIt() throws Exception {
		File dir = tmp.newFolder("inuse");
		QuickNotesWorkspaces one = new QuickNotesWorkspaces(dir);
		String work = one.create("Work");
		one.store(work).addFirst("note");
		one.flushAll();
		QuickNotesWorkspaces two = new QuickNotesWorkspaces(dir);
		two.setCurrent(work);
		two.current();
		one.delete(work);
		two.setFavourite(work, true);
		two.flushAll();
		QuickNotesWorkspaces after = new QuickNotesWorkspaces(dir);
		assertEquals("Work", after.name(work));
		assertEquals(Arrays.asList("note"), texts(after.store(work)));
	}

	/** Zeros left by a crash are not notes deleted by the other instance */
	@Test
	public void aFileFilledWithZerosTakesNothingAway() throws Exception {
		QuickNotesStore s = new QuickNotesStore(file());
		s.addFirst("one");
		s.flush();
		Files.write(file().toPath(), new byte[100]);
		s.addFirst("two");
		s.flush();
		assertEquals(Arrays.asList("two", "one"), texts(new QuickNotesStore(file())));
	}

	private static String read(File file) throws Exception {
		return file.isFile() ? new String(Files.readAllBytes(file.toPath()), "UTF-8") : "";
	}

	/** Zeros, or a page saved in its place: shown as no notes, and the first save put the bad file over the good copy */
	@Test
	public void aDamagedFileIsReadFromTheCopyAndNeverTakesItsPlace() throws Exception {
		String[] damages = { new String(new char[300]), "# ScreepT quick notes\r\n\r\n- [ ] on" + new String(new char[100]), "<html>conflict</html>" };
		for (int i = 0; i < damages.length; i++) {
			File f = new File(tmp.newFolder("bad" + i), "quick_notes.md");
			File bak = new File(f.getPath() + ".bak");
			QuickNotesStore s = new QuickNotesStore(f);
			s.addFirst("one");
			s.flush();
			s.addFirst("two");
			s.flush();
			Files.write(f.toPath(), damages[i].getBytes("UTF-8"));
			QuickNotesStore again = new QuickNotesStore(f);
			assertEquals(Arrays.asList("one"), texts(again));
			again.addFirst("new");
			again.flush();
			assertEquals(Arrays.asList("new", "one"), texts(new QuickNotesStore(f)));
			assertTrue(read(bak).contains("one"));
			assertEquals(1, f.getParentFile().listFiles((d, n) -> n.contains(".unreadable-")).length);
		}
	}

	@Test
	public void whatIsLeftOfADamagedFileIsShownWhenThereIsNoCopy() throws Exception {
		file().getParentFile().mkdirs();
		Files.write(file().toPath(), ("# ScreepT quick notes\r\n\r\n- [ ] one\r\n" + new String(new char[50])).getBytes("UTF-8"));
		assertEquals(Arrays.asList("one"), texts(new QuickNotesStore(file())));
	}

	/** With ScreepT open: the page took away all the notes, in memory too */
	@Test
	public void anotherTextInTheFileTakesNothingAway() throws Exception {
		QuickNotesStore s = new QuickNotesStore(file());
		s.addFirst("one");
		s.flush();
		Files.write(file().toPath(), "<html>conflict</html>".getBytes("UTF-8"));
		s.addFirst("two");
		s.flush();
		assertEquals(Arrays.asList("two", "one"), texts(new QuickNotesStore(file())));
		File[] aside = file().getParentFile().listFiles((d, n) -> n.contains(".unreadable-"));
		assertEquals(1, aside.length);
		assertEquals("<html>conflict</html>", read(aside[0]));
	}

	/** The other deleted one of two equal notes; the save here fails once, and is tried again */
	@Test
	public void aSaveTriedAgainDoesNotDeleteTwice() throws Exception {
		QuickNotesStore one = new QuickNotesStore(file());
		one.addFirst("milk");
		one.addFirst("milk");
		one.flush();
		QuickNotesStore two = new QuickNotesStore(file());
		two.remove(two.getNotes().get(0));
		two.flush();
		File tmpFile = new File(file().getPath() + ".tmp");
		assertTrue(tmpFile.mkdir());
		one.addFirst("x");
		one.flush();
		assertTrue(one.isSaveFailed());
		assertTrue(tmpFile.delete());
		one.changed();
		one.flush();
		assertEquals(Arrays.asList("x", "milk"), texts(new QuickNotesStore(file())));
	}

	/** An older file put back by a cloud folder: the newer notes go, but they are kept in a file that can be imported */
	@Test
	public void theNotesTakenAwayByAMergeAreKept() throws Exception {
		QuickNotesStore s = new QuickNotesStore(file());
		s.addFirst("old");
		s.flush();
		byte[] old = Files.readAllBytes(file().toPath());
		s.addFirst("written today");
		s.flush();
		Files.write(file().toPath(), old);
		s.addFirst("z");
		s.flush();
		File removed = new File(file().getPath() + ".removed");
		assertEquals(1, QuickNotesStore.countNotesIn(removed));
		assertTrue(read(removed).contains("written today"));
		for (int i = 0; i < 250; i++) {
			s.addFirst("n" + i);
			s.flush();
			Files.write(file().toPath(), old);
		}
		s.changed();
		s.flush();
		assertEquals("limited in number", 200, QuickNotesStore.countNotesIn(removed));
		assertTrue("the last ones", read(removed).contains("n249"));
	}

	/** Half an emoji is written as another character: with one ScreepT only, the file was taken for the one of another */
	@Test
	public void halfAnEmojiDoesNotDoubleTheNote() {
		QuickNotesStore s = new QuickNotesStore(file());
		QuickNote note = s.addFirst("hi \uD83D");
		s.flush();
		note.setText("hi \uD83D there");
		s.changed();
		s.flush();
		assertEquals(1, s.getNotes().size());
		assertFalse(new File(file().getPath() + ".removed").exists());
	}

	/** Visited in this session, but neither shown nor changed: deleted in the other window it came back at every save */
	@Test
	public void aWorkspaceDeletedInTheOtherInstanceDoesNotComeBack() throws Exception {
		File dir = tmp.newFolder("visited");
		QuickNotesWorkspaces one = new QuickNotesWorkspaces(dir);
		String work = one.create("Work");
		one.store(work).addFirst("note");
		one.flushAll();
		one.setCurrent(QuickNotesWorkspaces.MAIN_ID);
		QuickNotesWorkspaces two = new QuickNotesWorkspaces(dir);
		two.setCurrent(work);
		two.current();
		two.setCurrent(QuickNotesWorkspaces.MAIN_ID);
		one.delete(work);
		two.setFavourite(QuickNotesWorkspaces.MAIN_ID, true);
		two.flushAll();
		assertEquals(Arrays.asList(QuickNotesWorkspaces.MAIN_ID), two.ids());
		assertEquals(Arrays.asList(QuickNotesWorkspaces.MAIN_ID), new QuickNotesWorkspaces(dir).ids());
		assertFalse(new File(dir, "quick_notes_" + work + ".md").exists());
	}

	@Test
	public void aFavouriteOfTheOtherInstanceStaysWithAnOldList() throws Exception {
		File dir = tmp.newFolder("oldlist");
		Files.write(new File(dir, LIST).toPath(), "ids=main,ws1\nname.main=Notes\nname.ws1=Home\ncurrent=ws1\n".getBytes("UTF-8"));
		QuickNotesWorkspaces one = new QuickNotesWorkspaces(dir);
		QuickNotesWorkspaces two = new QuickNotesWorkspaces(dir);
		two.setFavourite("ws1", true);
		one.rename("main", "M");
		assertTrue(new QuickNotesWorkspaces(dir).favourites().contains("ws1"));
	}

	@Test
	public void twoEqualNotesDeletedOnceInEachInstanceLeaveOne() {
		QuickNotesStore one = new QuickNotesStore(file());
		one.addFirst("milk");
		one.addFirst("milk");
		one.flush();
		QuickNotesStore two = new QuickNotesStore(file());
		two.remove(two.getNotes().get(0));
		two.flush();
		one.remove(one.getNotes().get(0));
		one.flush();
		assertEquals("better one too many than one lost", Arrays.asList("milk"), texts(new QuickNotesStore(file())));
	}
}
