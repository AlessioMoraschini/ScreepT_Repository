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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Two (or three) people with the same folder, and the tree of the workspaces */
public class SharedNotesTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private File folder;
	private QuickNotesWorkspaces ann;
	private QuickNotesWorkspaces bob;

	@Before
	public void share() throws Exception {
		folder = tmp.newFolder("Team");
		ann = new QuickNotesWorkspaces(tmp.newFolder("ann"));
		bob = new QuickNotesWorkspaces(tmp.newFolder("bob"));
		assertNotNull(ann.openShared(folder));
		assertNotNull(bob.openShared(folder));
	}

	/** What the checks in the background do; twice, so that what one writes reaches the other whatever the order */
	private static void exchange(QuickNotesWorkspaces... all) {
		for (int i = 0; i < 2; i++) {
			for (QuickNotesWorkspaces one : all) {
				one.syncShared();
				one.pullShared();
			}
		}
	}

	private static List<String> texts(QuickNotesWorkspaces who) {
		List<String> texts = new ArrayList<String>();
		for (QuickNote note : who.current().getNotes()) {
			texts.add(note.getText());
		}
		return texts;
	}

	private static List<String> sorted(List<String> texts) {
		Collections.sort(texts);
		return texts;
	}

	private static QuickNote note(QuickNotesWorkspaces who, String text) {
		for (QuickNote note : who.current().getNotes()) {
			if (note.getText().equals(text)) {
				return note;
			}
		}
		throw new AssertionError(text + " not in " + texts(who));
	}

	private static void type(QuickNotesWorkspaces who, String from, String to) {
		note(who, from).setText(to);
		who.current().changed();
	}

	@Test
	public void theNotesOfOneAreSeenByTheOther() {
		ann.current().addFirst("milk\tand\nbread \\ \u2028 end");
		ann.current().addFirst("second");
		QuickNote tagged = note(ann, "second");
		tagged.setTags(Arrays.asList("work", "home"));
		tagged.setDone(true);
		ann.current().addKnownTag("later");
		exchange(ann, bob);
		assertEquals(Arrays.asList("second", "milk\tand\nbread \\ \u2028 end"), texts(bob));
		assertTrue(note(bob, "second").isDone());
		assertEquals(Arrays.asList("work", "home"), note(bob, "second").getTags());
		assertEquals(Arrays.asList("later"), bob.current().getKnownTags());
	}

	@Test
	public void notesAddedAtTheSameTimeAreAllKept() {
		ann.current().addFirst("from ann");
		bob.current().addFirst("from bob");
		exchange(ann, bob);
		assertEquals(Arrays.asList("from ann", "from bob"), sorted(texts(ann)));
		assertEquals(texts(ann), texts(bob));
	}

	@Test
	public void twoTextsForTheSameNoteBecomeTwoNotes() {
		ann.current().addFirst("draft");
		exchange(ann, bob);
		type(ann, "draft", "by ann");
		type(bob, "draft", "by bob");
		exchange(ann, bob);
		assertEquals(Arrays.asList("by ann", "by bob"), sorted(texts(ann)));
		assertEquals(texts(ann), texts(bob));
		exchange(ann, bob);
		assertEquals("no copies of the copies", 2, texts(bob).size());
	}

	/** The text of the other arrives while this one is being typed: one copy, not one for every pause */
	@Test
	public void typingWhileTheOtherChangesMakesOneCopy() {
		ann.current().addFirst("draft");
		exchange(ann, bob);
		type(bob, "draft", "by bob");
		bob.syncShared();
		ann.syncShared(); // known, still not shown: ann is in the note
		QuickNote mine = note(ann, "draft");
		for (String text : new String[] { "b", "by", "by ann" }) {
			mine.setText(text);
			ann.current().changed();
			ann.syncShared();
		}
		exchange(ann, bob);
		assertEquals(Arrays.asList("by ann", "by bob"), sorted(texts(ann)));
		assertEquals(texts(ann), texts(bob));
	}

	@Test
	public void differentChangesToTheSameNoteAreJoined() {
		ann.current().addFirst("draft");
		exchange(ann, bob);
		assertEquals(Arrays.asList("draft"), texts(bob)); // bob has the notes open
		type(ann, "draft", "written by ann");
		bob.syncShared();
		ann.syncShared();
		bob.syncShared(); // bob ticks the note before seeing the new text
		note(bob, "draft").setDone(true);
		bob.current().changed();
		exchange(ann, bob);
		assertEquals(Arrays.asList("written by ann"), texts(bob));
		assertTrue(note(ann, "written by ann").isDone());
	}

	@Test
	public void aChangedNoteWinsOnADeletedOne() {
		ann.current().addFirst("a");
		ann.current().addFirst("b");
		exchange(ann, bob);
		bob.current().remove(note(bob, "b"));
		type(ann, "b", "b changed");
		ann.current().remove(note(ann, "a"));
		exchange(ann, bob);
		assertEquals(Arrays.asList("b changed"), texts(ann));
		assertEquals(Arrays.asList("b changed"), texts(bob));
	}

	@Test
	public void aDeletedNoteCanComeBackWithUndo() {
		ann.current().addFirst("a");
		exchange(ann, bob);
		QuickNote a = note(ann, "a");
		ann.current().remove(a);
		exchange(ann, bob);
		assertEquals(0, texts(bob).size());
		ann.current().insert(a, 0);
		exchange(ann, bob);
		assertEquals(Arrays.asList("a"), texts(bob));
	}

	@Test
	public void theOrderIsTheSameForEverybody() {
		for (String text : new String[] { "d", "c", "b", "a" }) {
			ann.current().addFirst(text);
		}
		exchange(ann, bob);
		bob.current().moveRelative(note(bob, "d"), note(bob, "a"), true);
		exchange(ann, bob);
		assertEquals(Arrays.asList("a", "d", "b", "c"), texts(ann));
	}

	@Test
	public void withoutTheFolderTheNotesStayAndAreJoinedLater() throws Exception {
		ann.current().addFirst("before");
		exchange(ann, bob);
		File away = new File(tmp.getRoot(), "away");
		assertTrue(folder.renameTo(away));
		ann.syncShared();
		assertFalse(ann.isReachable(ann.currentId()));
		ann.current().addFirst("offline");
		ann.syncShared();
		assertFalse("the folder is never created", folder.exists());

		QuickNotesWorkspaces again = new QuickNotesWorkspaces(new File(tmp.getRoot(), "ann")); // restarted, still without the folder
		assertEquals(Arrays.asList("offline", "before"), texts(again));
		assertTrue(away.renameTo(folder));
		bob.current().addFirst("bob meanwhile");
		exchange(again, bob);
		assertTrue(again.isReachable(again.currentId()));
		assertEquals(Arrays.asList("before", "bob meanwhile", "offline"), sorted(texts(bob)));
		assertEquals(texts(again), texts(bob));
	}

	@Test
	public void aFileStillBeingCopiedIsLeftForLater() throws Exception {
		ann.current().addFirst("whole");
		ann.syncShared();
		File file = new File(folder, SharedNotes.DIR).listFiles()[0];
		byte[] all = Files.readAllBytes(file.toPath());
		Files.write(file.toPath(), Arrays.copyOf(all, all.length - 4));
		bob.syncShared();
		bob.pullShared();
		assertEquals(0, texts(bob).size());
		Files.write(file.toPath(), all);
		bob.syncShared();
		bob.pullShared();
		assertEquals(Arrays.asList("whole"), texts(bob));
	}

	@Test
	public void aStrangeFileCannotReachOtherFolders() throws Exception {
		File dir = new File(folder, SharedNotes.DIR);
		assertTrue(dir.isDirectory() || dir.mkdir());
		Files.write(new File(dir, "x.txt").toPath(), ("# ScreepT shared notes 1\nW\t../../evil\ta:1\troot\t0\t\t\t\tEvil\nnot a line\nN\tok\ta:x\troot\t0\t\t\t\tbad\n"
				+ "N\tgood\ta:1\troot\t0\t\t\t\tgood\n# end\n").getBytes(StandardCharsets.UTF_8));
		bob.syncShared();
		bob.pullShared();
		assertEquals(Arrays.asList("good"), texts(bob));
		assertEquals(0, bob.children(bob.currentId()).size());
	}

	@Test
	public void theWorkspacesInsideAreSharedToo() throws Exception {
		String team = ann.currentId();
		String plans = ann.create("Plans", team);
		ann.current().addFirst("in plans");
		exchange(ann, bob);
		String plansOfBob = bob.children(bob.currentId()).get(0);
		assertEquals("Team / Plans", bob.path(plansOfBob));
		bob.setCurrent(plansOfBob);
		assertEquals(Arrays.asList("in plans"), texts(bob));
		assertTrue(bob.rename(plansOfBob, "Ideas"));
		exchange(ann, bob);
		assertEquals("Ideas", ann.name(plans));

		bob.setFavourite(plansOfBob, true);
		assertTrue(ann.delete(plans));
		exchange(ann, bob);
		assertNull(bob.name(plansOfBob));
		assertEquals("bob goes back to the one above", "Team", bob.path(bob.currentId()));
		assertEquals(0, bob.favourites().size());
		assertEquals("a copy stays", 1, new File(tmp.getRoot(), "ann/deleted").listFiles().length);
	}

	@Test
	public void takingAwayTheLinkLeavesTheNotesToTheOthers() throws Exception {
		String box = ann.create("Box");
		String link = null;
		for (String id : ann.ids()) {
			link = ann.isLink(id) ? id : link;
		}
		ann.create("Inside", link);
		ann.current().addFirst("deep");
		assertTrue(ann.move(link, box));
		assertTrue("last edits are written", ann.delete(box));
		assertEquals(Arrays.asList(QuickNotesWorkspaces.MAIN_ID), ann.ids());
		exchange(bob);
		String inside = bob.children(bob.currentId()).get(0);
		bob.setCurrent(inside);
		assertEquals(Arrays.asList("deep"), texts(bob));
	}

	/** Three people do anything, in any order: in the end they see the same, and no text that nobody deleted is missing */
	@Test
	public void everybodyEndsWithTheSameNotes() throws Exception {
		for (int seed = 0; seed < 40; seed++) {
			Random random = new Random(seed);
			File common = tmp.newFolder("common" + seed);
			QuickNotesWorkspaces[] all = new QuickNotesWorkspaces[3];
			for (int i = 0; i < 3; i++) {
				all[i] = new QuickNotesWorkspaces(tmp.newFolder("p" + seed + "_" + i));
				all[i].openShared(common);
			}
			List<String> added = new ArrayList<String>();
			for (int step = 0; step < 60; step++) {
				QuickNotesWorkspaces who = all[random.nextInt(3)];
				List<QuickNote> notes = who.current().getNotes();
				QuickNote any = notes.isEmpty() ? null : notes.get(random.nextInt(notes.size()));
				switch (random.nextInt(6)) {
				case 0:
					added.add("n" + step);
					who.current().addFirst("n" + step);
					break;
				case 1:
					if (any != null) {
						any.setDone(!any.isDone());
						who.current().changed();
					}
					break;
				case 2:
					if (any != null) {
						who.current().moveRelative(any, notes.get(random.nextInt(notes.size())), random.nextBoolean());
					}
					break;
				case 3:
					if (any != null) {
						any.setText(any.getText() + "+" + step);
						who.current().changed();
					}
					break;
				default:
					who.syncShared();
					who.pullShared();
				}
			}
			for (int i = 0; i < 3; i++) {
				exchange(all);
			}
			assertEquals("seed " + seed, texts(all[0]), texts(all[1]));
			assertEquals("seed " + seed, texts(all[0]), texts(all[2]));
			String everything = "|" + String.join("|", texts(all[0])) + "|";
			for (String text : added) {
				assertTrue("seed " + seed + ": " + text + " lost in " + everything, everything.contains("|" + text + "|") || everything.contains("|" + text + "+"));
			}
		}
	}

	// ------------------------------------------------------------------ tree

	@Test
	public void workspacesCanHoldOthersUpToFourLevels() throws Exception {
		File dir = tmp.newFolder("tree");
		QuickNotesWorkspaces w = new QuickNotesWorkspaces(dir);
		String work = w.create("Work");
		String project = w.create("Project", work);
		String phase = w.create("Phase", project);
		String detail = w.create("Detail", phase);
		assertEquals(4, w.level(detail));
		assertNull("a fifth level", w.create("Too deep", detail));
		assertNull("same name in the same place", w.create("project", work));
		String home = w.create("Home");
		assertNotNull("same name in another place", w.create("Project", home));
		assertEquals("Work / Project / Phase / Detail", w.path(detail));
		assertFalse("inside itself", w.placesFor(work).contains(phase));
		assertFalse("too deep", w.placesFor(project).contains(home) && w.level(home) + 3 > QuickNotesWorkspaces.MAX_LEVELS);
		assertTrue(w.move(phase, null));
		assertEquals("Phase / Detail", w.path(detail));

		w.store(detail).addFirst("deep");
		w.setFavourite(detail, true);
		w.setCurrent(detail);
		w.flushAll();
		QuickNotesWorkspaces again = new QuickNotesWorkspaces(dir);
		assertEquals(w.ids(), again.ids());
		assertEquals(detail, again.currentId());
		assertEquals(Arrays.asList(detail), again.favourites());
		assertTrue(again.delete(phase));
		assertNull(again.name(detail));
		assertEquals(0, again.favourites().size());
		assertEquals(1, new File(dir, "deleted").listFiles().length);
	}

	@Test
	public void damagedParentsDoNotHideWorkspaces() throws Exception {
		File dir = tmp.newFolder("damaged");
		Files.write(new File(dir, "quick_notes_workspaces.properties").toPath(),
				"ids=main,a,b,c\nname.main=Notes\nname.a=A\nname.b=B\nname.c=C\nparent.a=b\nparent.b=a\nparent.c=nobody\ncurrent=x".getBytes(StandardCharsets.UTF_8));
		QuickNotesWorkspaces w = new QuickNotesWorkspaces(dir);
		assertEquals(4, w.ids().size());
		assertEquals(QuickNotesWorkspaces.MAIN_ID, w.currentId());
	}

	/** The copy kept here is all there is when the folder of the others is away: a full disk or a crash must not cut it */
	@Test
	public void theLocalCopyIsReplacedNotWrittenInPlace() throws Exception {
		ann.current().addFirst("first");
		ann.syncShared();
		File[] caches = new File(tmp.getRoot(), "ann").listFiles((dir, name) -> name.endsWith(".cache"));
		assertEquals(1, caches.length);
		File link = new File(tmp.getRoot(), "link"); // changes too when the file is written in place
		java.nio.file.Files.createLink(link.toPath(), caches[0].toPath());
		byte[] before = java.nio.file.Files.readAllBytes(link.toPath());
		ann.current().addFirst("second");
		ann.syncShared();
		org.junit.Assert.assertArrayEquals(before, java.nio.file.Files.readAllBytes(link.toPath()));
		assertTrue(new String(java.nio.file.Files.readAllBytes(caches[0].toPath()), "UTF-8").contains("second"));
	}

	/** The folder is there but nothing can be written in it: the changes were only in the local copy, that was deleted */
	@Test
	public void takingAwayTheLinkKeepsWhatTheFolderDoesNotHave() throws Exception {
		File place = tmp.newFolder("readonly");
		Files.write(new File(place, SharedNotes.DIR).toPath(), new byte[1]); // a file where the folder should be
		File home = tmp.newFolder("eve");
		QuickNotesWorkspaces eve = new QuickNotesWorkspaces(home);
		String id = eve.openShared(place);
		eve.current().addFirst("only here");
		assertTrue(eve.delete(id));
		File[] kept = new File(home, "deleted").listFiles();
		assertEquals(1, kept.length);
		assertEquals(1, QuickNotesStore.countNotesIn(kept[0]));
		assertTrue(new String(Files.readAllBytes(kept[0].toPath()), StandardCharsets.UTF_8).contains("only here"));
	}
}
