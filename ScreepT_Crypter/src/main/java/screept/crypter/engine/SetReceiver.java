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
package screept.crypter.engine;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Collects the files decrypted from a folder or a zip and, once all are in, puts each one where its authenticated
 * {@link SetEntry} says it belongs, so renaming or swapping the encrypted files changes nothing.
 */
final class SetReceiver {

	private static final class Item {
		/** Where the encrypted file was found, '/' separated, without the encrypted extension. */
		final String found;
		final File staged;
		final SetEntry entry;

		Item(String found, File staged, SetEntry entry) {
			this.found = found;
			this.staged = staged;
			this.entry = entry;
		}

		/** Folder of the set inside what is being decrypted ("" or "name/"), null if name or place were changed. */
		String root() {
			if (found.equals(entry.path)) {
				return "";
			}
			return found.endsWith("/" + entry.path) ? found.substring(0, found.length() - entry.path.length()) : null;
		}

		ByteBuffer set() {
			return ByteBuffer.wrap(entry.setId);
		}
	}

	private final File files;
	private final File tree;
	private final List<Item> items = new ArrayList<Item>();

	SetReceiver(File tmp) throws IOException {
		files = new File(tmp, "files");
		tree = new File(tmp, "tree");
		if (!files.mkdirs() || !tree.mkdirs()) {
			throw new IOException("Cannot create a temporary folder in the destination");
		}
	}

	File newFile() {
		return new File(files, Integer.toString(items.size()));
	}

	void folder(String path) throws IOException {
		inside(path).mkdirs();
	}

	void add(String found, File staged, SetEntry entry) {
		items.add(new Item(found, staged, entry));
	}

	/** @return the folder holding the decrypted tree */
	File assemble(FolderReport report) throws IOException {
		Map<ByteBuffer, String> roots = new HashMap<ByteBuffer, String>();
		Map<ByteBuffer, Set<String>> present = new HashMap<ByteBuffer, Set<String>>();
		Map<ByteBuffer, Integer> expected = new HashMap<ByteBuffer, Integer>();
		Map<String, Integer> sizeByRoot = new HashMap<String, Integer>();
		for (Item i : items) {
			if (i.entry == null) {
				continue;
			}
			Set<String> paths = present.get(i.set());
			if (paths == null) {
				present.put(i.set(), paths = new HashSet<String>());
			}
			paths.add(i.entry.path);
			expected.put(i.set(), i.entry.count);
			String root = i.root();
			if (root != null && !roots.containsKey(i.set())) {
				roots.put(i.set(), root);
			}
		}
		for (Map.Entry<ByteBuffer, Set<String>> set : present.entrySet()) {
			report.missing += Math.max(0, expected.get(set.getKey()) - set.getValue().size());
			String root = roots.get(set.getKey());
			Integer biggest = sizeByRoot.get(root);
			if (biggest == null || biggest < set.getValue().size()) {
				sizeByRoot.put(root, set.getValue().size());
			}
		}
		Set<String> claimed = new HashSet<String>();
		for (Map.Entry<ByteBuffer, Set<String>> set : present.entrySet()) {
			String root = roots.get(set.getKey());
			// two sets in the same folder: the smaller one was put there afterwards
			if (set.getValue().size() < sizeByRoot.get(root) || !claimed.add(root)) {
				report.foreign += set.getValue().size();
			}
		}
		// files in their own place first, so that a copy under another name is the one that gets a new name
		List<Item> displaced = new ArrayList<Item>();
		for (Item i : items) {
			if (i.entry == null) {
				if (!present.isEmpty()) {
					report.foreign++;
				}
				place(i, i.found);
			} else if (i.root() != null || i.entry.path.endsWith("/" + i.found)) {
				place(i, i.found); // as recorded, or only a subfolder of the set is being decrypted
			} else {
				displaced.add(i);
			}
		}
		for (Item i : displaced) {
			String root = roots.get(i.set());
			place(i, (root == null ? "" : root) + i.entry.path);
			report.renamed++;
		}
		return tree;
	}

	private void place(Item item, String path) throws IOException {
		File target = inside(path);
		target.getParentFile().mkdirs();
		Files.move(item.staged.toPath(), FileCrypter.free(target).toPath());
	}

	/** The paths come from the files being opened: none may lead out of the folder. */
	private File inside(String path) throws IOException {
		return FileCrypter.safeTarget(tree, path);
	}
}
