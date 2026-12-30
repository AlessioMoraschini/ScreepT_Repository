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
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import screept.gui.panels.quicknotes.SharedNotes.Item;

/**
 * The notes of a shared workspace: the panel uses them like the others, here the changes are found by comparing the notes
 * with the ones last taken from {@link SharedNotes}, so only what the user really touched is written.
 */
final class SharedNotesStore extends QuickNotesStore {

	private final SharedNotes shared;
	private final String book;
	/** Ids of the notes, also of the deleted ones (undo puts back the same note) */
	private final Map<QuickNote, String> ids = new IdentityHashMap<QuickNote, String>();
	/** The notes as they were last taken or written: what is different was changed by the user */
	private final Map<String, Item> known = new HashMap<String, Item>();
	private Set<String> tagsKnownBefore = new TreeSet<String>();

	/** @param place its folder holds the settings of the backup, that stay on this PC; the file is not written */
	SharedNotesStore(SharedNotes shared, String book, File place) {
		super(place, false);
		this.shared = shared;
		this.book = book;
		pull();
	}

	/** Shows what the others wrote; what was changed here is saved first. @return true if the notes are different */
	synchronized boolean pull() {
		flush();
		Map<String, QuickNote> byId = new HashMap<String, QuickNote>();
		for (Map.Entry<QuickNote, String> entry : ids.entrySet()) {
			if (known.containsKey(entry.getValue())) {
				byId.put(entry.getValue(), entry.getKey());
			}
		}
		List<QuickNote> fresh = new ArrayList<QuickNote>();
		boolean changed = false;
		known.clear();
		for (Item item : shared.children(book, false)) {
			QuickNote note = byId.get(item.id);
			if (note == null) {
				note = new QuickNote(item.text, item.done, parseStamp(item.created), item.tags);
				ids.put(note, item.id);
				changed = true;
			} else if (!same(note, item)) {
				note.setText(item.text);
				note.setDone(item.done);
				note.setTags(item.tags);
				changed = true;
			}
			known.put(item.id, item);
			fresh.add(note);
		}
		for (int i = 0; i < notes.size(); i++) {
			if (notes.get(i).isBlank() && !fresh.contains(notes.get(i))) { // just added, still to be written
				fresh.add(Math.min(i, fresh.size()), notes.get(i));
			}
		}
		Item workspace = shared.get(book);
		Set<String> tags = new TreeSet<String>(workspace == null ? Collections.<String>emptyList() : workspace.tags);
		changed |= !fresh.equals(notes) || !tags.equals(knownTags);
		notes.clear();
		notes.addAll(fresh);
		knownTags.clear();
		knownTags.addAll(tags);
		tagsKnownBefore = tags;
		return changed;
	}

	private static boolean same(QuickNote note, Item item) {
		return note.getText().equals(item.text) && note.isDone() == item.done && note.getTags().equals(item.tags);
	}

	@Override
	public synchronized void flush() {
		if (!takeDirty()) {
			return;
		}
		Map<String, QuickNote> present = new LinkedHashMap<String, QuickNote>();
		for (QuickNote note : notes) {
			if (!note.isBlank()) {
				String id = ids.get(note);
				if (id == null) {
					id = SharedNotes.newId();
					ids.put(note, id);
				}
				present.put(id, note);
			}
		}
		Set<String> forks = new TreeSet<String>();
		Map<String, Double> orders = orders(new ArrayList<String>(present.keySet()));
		for (Map.Entry<String, QuickNote> entry : present.entrySet()) {
			write(entry.getKey(), entry.getValue(), orders.get(entry.getKey()), forks);
		}
		for (String id : new ArrayList<String>(known.keySet())) {
			if (!present.containsKey(id) && !forks.contains(id)) {
				Item now = shared.get(id);
				if (now != null && now.text.equals(known.get(id).text)) {
					shared.delete(id);
				} // else somebody has written in it: it comes back
				known.remove(id);
			}
		}
		saveTags();
	}

	private void write(String id, QuickNote note, double order, Set<String> forks) {
		Item before = known.get(id);
		String text = note.getText();
		if (before != null && same(note, before) && order == before.order) {
			return;
		}
		Item now = shared.get(id);
		boolean typed = before == null || !text.equals(before.text);
		if (before != null && now != null && !now.deleted && typed && !now.text.equals(before.text) && !now.text.equals(text)) {
			// somebody else changed the same text meanwhile: theirs stays, this one becomes a note of its own
			known.remove(id);
			id = SharedNotes.newId();
			ids.put(note, id);
			forks.add(id);
			now = null;
		}
		boolean alone = before == null || now == null || now.deleted;
		shared.put(id, false, book, alone || order != before.order ? order : now.order, alone || note.isDone() != before.done ? note.isDone() : now.done,
				STAMP.format(note.getCreated()), alone || !note.getTags().equals(before.tags) ? note.getTags() : now.tags, alone || typed ? text : now.text);
		known.put(id, new Item(id, false, Collections.<String, Integer>emptyMap(), book, order, note.isDone(), false, "", note.getTags(), text));
	}

	/** Places of the notes: only the ones that were moved, or are new, get another number */
	private Map<String, Double> orders(List<String> sorted) {
		int n = sorted.size();
		double[] place = new double[n];
		int[] length = new int[n];
		int[] previous = new int[n];
		int last = -1;
		for (int i = 0; i < n; i++) { // the longest run already in order stays where it is
			Item item = known.get(sorted.get(i));
			place[i] = item == null ? Double.NaN : item.order;
			previous[i] = -1;
			length[i] = item == null ? 0 : 1;
			for (int j = 0; item != null && j < i; j++) {
				if (place[j] < place[i] && length[j] + 1 > length[i]) {
					length[i] = length[j] + 1;
					previous[i] = j;
				}
			}
			if (item != null && (last < 0 || length[i] > length[last])) {
				last = i;
			}
		}
		boolean[] stays = new boolean[n];
		for (int i = last; i >= 0; i = previous[i]) {
			stays[i] = true;
		}
		Map<String, Double> orders = new HashMap<String, Double>();
		for (int i = 0; i < n;) {
			if (stays[i]) {
				orders.put(sorted.get(i), place[i]);
				i++;
				continue;
			}
			int end = i;
			while (end < n && !stays[end]) {
				end++;
			}
			double low = i > 0 ? place[i - 1] : end < n ? place[end] - (end - i + 1) : 0;
			double high = end < n ? place[end] : low + (end - i + 1);
			if (high - low < 1e-7) { // no room left between the two: everything gets a new number
				for (int k = 0; k < n; k++) {
					orders.put(sorted.get(k), (double) k);
				}
				return orders;
			}
			for (int k = i; k < end; k++) {
				place[k] = low + (high - low) * (k - i + 1) / (end - i + 1);
				orders.put(sorted.get(k), place[k]);
			}
			i = end;
		}
		return orders;
	}

	private void saveTags() {
		if (knownTags.equals(tagsKnownBefore)) {
			return;
		}
		Item workspace = shared.get(book);
		Set<String> tags = new TreeSet<String>(workspace == null ? Collections.<String>emptyList() : workspace.tags);
		tagsKnownBefore.removeAll(knownTags);
		tags.removeAll(tagsKnownBefore);
		tags.addAll(knownTags);
		shared.put(book, true, workspace == null ? SharedNotes.ROOT : workspace.parent, workspace == null ? 0 : workspace.order, false, "", tags,
				workspace == null ? "" : workspace.text);
		tagsKnownBefore = new TreeSet<String>(knownTags);
	}
}
