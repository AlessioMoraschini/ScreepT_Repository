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
package gui.texteditor.commons.diskusage;

import java.io.IOException;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicLongArray;
import java.util.function.Predicate;

/**
 * Disk usage of some folders (no GUI). Folders are listed in parallel; the attributes come with the listing, so no
 * file is asked twice. Only the heaviest {@link #maxEntries} files are kept, while the totals per type and per folder
 * count them all. Symbolic links and junctions are not followed. Stopping is immediate: nobody waits for the threads.
 * <p>
 * Every listing updates the shared totals once, not once per file: the threads do not queue on the same counters.
 * In {@link DiskScanMode#ULTRA} a whole NTFS drive is read from its table ({@link MftReader}) when ScreepT has the
 * rights for it; otherwise its folders are listed as usual.
 */
public final class DiskScan {

	public enum Category {
		VIDEO("mp4 mkv avi mov wmv flv webm m4v mpg mpeg ts vob 3gp"),
		IMAGES("jpg jpeg png gif bmp tif tiff psd raw cr2 cr3 nef arw dng heic webp svg xcf ai"),
		AUDIO("mp3 wav flac aac ogg m4a wma aif aiff mid midi reapeaks"),
		ARCHIVES("zip rar 7z tar gz bz2 xz tgz jar war ear cab zst"),
		DOCUMENTS("pdf doc docx xls xlsx ppt pptx odt ods odp txt rtf epub csv md"),
		PROGRAMS("exe dll msi so dylib sys apk appx bin lib pdb obj class"),
		CODE("java js ts c cpp h cs py html css xml json sql sh bat ps1 properties yml yaml"),
		DISK_IMAGES("iso img vhd vhdx vmdk vdi qcow2 dmg wim esd"),
		OTHER("");

		private static final Map<String, Category> BY_EXTENSION = new HashMap<String, Category>();
		static {
			for (Category c : values()) {
				for (String e : c.extensions.split(" ")) {
					BY_EXTENSION.put(e, c);
				}
			}
		}
		private final String extensions;

		Category(String extensions) {
			this.extensions = extensions;
		}

		public static Category of(String fileName) {
			int dot = fileName.lastIndexOf('.');
			Category c = dot < 0 ? null : BY_EXTENSION.get(fileName.substring(dot + 1).toLowerCase(Locale.ROOT));
			return c == null ? OTHER : c;
		}
	}

	/** A folder chosen by the user, with the totals of what has been found in it. */
	public static final class Root {
		public final Path dir;
		/** The tree of the sub folders, with their sizes */
		public final Folder folder;
		private volatile boolean removed;
		private final AtomicLongArray bytes = new AtomicLongArray(Category.values().length);

		private Root(Path dir) {
			this.dir = dir;
			this.folder = new Folder(null, null, this);
		}

		public long bytes() {
			return folder.bytes();
		}
	}

	/** A folder met by the scan: its size grows while its sub folders are listed. */
	public static final class Folder {
		private static final Folder[] NONE = new Folder[0];
		/** null for the folder of a {@link Root} */
		public final String name;
		public final Folder parent;
		public final Root root;
		private final AtomicLong bytes = new AtomicLong(), files = new AtomicLong();
		private volatile Folder[] children = NONE;

		private Folder(String name, Folder parent, Root root) {
			this.name = name;
			this.parent = parent;
			this.root = root;
		}

		/** Bytes of all the files inside, sub folders included */
		public long bytes() {
			return bytes.get();
		}

		public long files() {
			return files.get();
		}

		public boolean hasChildren() {
			return children.length > 0;
		}

		/** The sub folders, the heaviest first */
		public List<Folder> children() {
			Folder[] copy = children.clone();
			long[] sizes = new long[copy.length];
			Integer[] order = new Integer[copy.length];
			for (int i = 0; i < copy.length; i++) {
				sizes[i] = copy[i].bytes();
				order[i] = i;
			}
			// sizes read once: they change while sorting
			Arrays.sort(order, (a, b) -> Long.compare(sizes[b], sizes[a]));
			List<Folder> sorted = new ArrayList<Folder>(copy.length);
			for (Integer i : order) {
				sorted.add(copy[i]);
			}
			return sorted;
		}

		public Path path() {
			return parent == null ? root.dir : parent.path().resolve(name);
		}

		/** True for this folder and the ones inside it */
		public boolean contains(Folder f) {
			for (; f != null; f = f.parent) {
				if (f == this) {
					return true;
				}
			}
			return false;
		}

		private void add(long size, long count) {
			for (Folder f = this; f != null; f = f.parent) {
				f.bytes.addAndGet(size);
				f.files.addAndGet(count);
			}
		}

		@Override
		public String toString() {
			return name == null ? String.valueOf(root.dir) : name;
		}
	}

	public static final class Entry {
		public final Path path;
		public final String name;
		final String lowerName;
		public final long size, created, modified;
		public final Category category;
		/** The folder that holds the file */
		public final Folder folder;

		private Entry(Path path, String name, long size, long created, long modified, Category category, Folder folder) {
			this.path = path;
			this.name = name;
			this.lowerName = name.toLowerCase(Locale.ROOT);
			this.size = size;
			this.created = created;
			this.modified = modified;
			this.category = category;
			this.folder = folder;
		}
	}

	/** Outcome of {@link #addRoot}: the new root, or the existing one that already covers the folder. */
	public static final class Added {
		public final Root root, coveredBy;
		/** Roots dropped because they are inside the new one. */
		public final int replaced;

		private Added(Root root, Root coveredBy, int replaced) {
			this.root = root;
			this.coveredBy = coveredBy;
			this.replaced = replaced;
		}
	}

	/** One scan session: stopping throws it away together with its threads. */
	private static final class Run {
		private final ForkJoinPool pool;
		private final AtomicInteger pending = new AtomicInteger();
		private volatile boolean stopped;

		private Run(DiskScanMode mode) {
			final int priority = mode == DiskScanMode.BASE ? Thread.MIN_PRIORITY : Thread.NORM_PRIORITY;
			// work stealing: each thread goes deep in its own branch, the idle ones steal the oldest folders
			pool = new ForkJoinPool(mode.threads(), p -> {
				ForkJoinWorkerThread t = ForkJoinPool.defaultForkJoinWorkerThreadFactory.newThread(p);
				t.setPriority(priority);
				return t;
			}, null, false);
		}
	}

	public static final int DEFAULT_MAX_ENTRIES = 100_000;
	/** How the last whole drive in Ultra was read: see {@link #mftState()} */
	public static final int MFT_NOT_TRIED = 0, MFT_USED = 1, MFT_NEEDS_ADMIN = 2, MFT_FAILED = 3;
	/** What Ultra can do here: see {@link #ultraLevel()} */
	public static final int ULTRA_THREADS_ONLY = 0, ULTRA_NEEDS_ADMIN = 1, ULTRA_FULL = 2;

	/**
	 * Full Ultra reads whole NTFS drives from the MFT: Windows with administrator rights. Windows without them: more
	 * threads only, until ScreepT is started as administrator. Other systems: more threads only.
	 */
	public static int ultraLevel() {
		return !WinDirLister.AVAILABLE ? ULTRA_THREADS_ONLY : MftReader.canReadVolumes() ? ULTRA_FULL : ULTRA_NEEDS_ADMIN;
	}

	private final int maxEntries;
	private final List<Root> roots = new ArrayList<Root>();
	/** The heaviest files, the lightest on top. Guarded by itself. */
	private final PriorityQueue<Entry> heaviest = new PriorityQueue<Entry>(1024, (a, b) -> Long.compare(a.size, b.size));
	/** Files not bigger than this cannot enter the (full) heap. */
	private volatile long threshold = -1;
	private final AtomicLong version = new AtomicLong();
	private final AtomicLong unreadable = new AtomicLong();
	private volatile Path current;
	private volatile Run run;
	private volatile DiskScanMode mode;
	private volatile int mftState = MFT_NOT_TRIED;

	public DiskScan() {
		this(DEFAULT_MAX_ENTRIES);
	}

	public DiskScan(int maxEntries) {
		this(maxEntries, DiskScanMode.current());
	}

	public DiskScan(int maxEntries, DiskScanMode mode) {
		this.maxEntries = maxEntries;
		this.mode = mode;
	}

	/** Used from the next scan on. */
	public void setMode(DiskScanMode mode) {
		this.mode = mode;
	}

	public DiskScanMode mode() {
		return mode;
	}

	/** One of the {@code MFT_*} values */
	public int mftState() {
		return mftState;
	}

	public synchronized List<Root> roots() {
		return new ArrayList<Root>(roots);
	}

	/** Adds a folder and starts scanning it. */
	public synchronized Added addRoot(Path folder) {
		Path dir = folder.toAbsolutePath().normalize();
		for (Root r : roots) {
			if (dir.startsWith(r.dir)) {
				return new Added(null, r, 0);
			}
		}
		int replaced = 0;
		for (Root r : new ArrayList<Root>(roots)) {
			if (r.dir.startsWith(dir)) {
				removeRoot(r);
				replaced++;
			}
		}
		Root root = new Root(dir);
		roots.add(root);
		scan(root);
		return new Added(root, null, replaced);
	}

	public synchronized void removeRoot(Root root) {
		root.removed = true;
		roots.remove(root);
		forget(e -> e.folder.root == root);
	}

	/** Forgets all the results and scans every root again. */
	public synchronized void rescan() {
		stop();
		List<Root> old = new ArrayList<Root>(roots);
		for (Root r : old) {
			removeRoot(r);
		}
		unreadable.set(0);
		for (Root r : old) {
			addRoot(r.dir);
		}
	}

	public synchronized void stop() {
		if (run != null) {
			run.stopped = true;
			run.pool.shutdownNow();
			run = null;
		}
	}

	public boolean isRunning() {
		Run r = run;
		return r != null && r.pending.get() > 0;
	}

	/** Changes every time the list of files changes. */
	public long version() {
		return version.get();
	}

	public long unreadable() {
		return unreadable.get();
	}

	public Path currentFolder() {
		return current;
	}

	public long fileCount() {
		long total = 0;
		for (Root r : roots()) {
			total += r.folder.files();
		}
		return total;
	}

	/** Bytes of the files found so far, over all the roots */
	public long totalBytes() {
		long total = 0;
		for (Root r : roots()) {
			total += r.bytes();
		}
		return total;
	}

	/** Bytes per {@link Category#ordinal()}, over all the files found. */
	public long[] bytesByCategory() {
		long[] total = new long[Category.values().length];
		for (Root r : roots()) {
			for (int i = 0; i < total.length; i++) {
				total[i] += r.bytes.get(i);
			}
		}
		return total;
	}

	/** The files kept, unsorted. */
	public List<Entry> entries() {
		synchronized (heaviest) {
			return new ArrayList<Entry>(heaviest);
		}
	}

	/**
	 * Deletes the files for good. The deleted ones (and those already gone) leave the results.
	 *
	 * @return one line for every file that could not be deleted
	 */
	public List<String> delete(Collection<Entry> files) {
		List<String> failures = new ArrayList<String>();
		Set<Entry> gone = new HashSet<Entry>();
		for (Entry e : files) {
			try {
				if (Files.isDirectory(e.path, LinkOption.NOFOLLOW_LINKS)) {
					failures.add(e.path + " (now it is a folder)");
					continue;
				}
				Files.deleteIfExists(e.path);
				gone.add(e);
			} catch (IOException | SecurityException ex) {
				failures.add(e.path + " (" + ex.getClass().getSimpleName() + ")");
			}
		}
		for (Entry e : gone) {
			e.folder.root.bytes.addAndGet(e.category.ordinal(), -e.size);
			e.folder.add(-e.size, -1);
		}
		forget(gone::contains);
		return failures;
	}

	/** Takes entries out of the results. Rebuilds the heap: removing them one by one is quadratic. */
	private void forget(Predicate<Entry> unwanted) {
		synchronized (heaviest) {
			List<Entry> kept = new ArrayList<Entry>(heaviest.size());
			for (Entry e : heaviest) {
				if (!unwanted.test(e)) {
					kept.add(e);
				}
			}
			heaviest.clear();
			heaviest.addAll(kept);
			threshold = -1;
		}
		version.incrementAndGet();
	}

	private void scan(Root root) {
		if (run == null || run.pool.isShutdown()) {
			run = new Run(mode);
		}
		final Run r = run;
		if (mode == DiskScanMode.ULTRA && WinDirLister.AVAILABLE && root.dir.getParent() == null
				&& root.dir.toString().matches("[A-Za-z]:\\\\")) {
			r.pending.incrementAndGet();
			try {
				r.pool.execute(() -> {
					try {
						if (!scanMft(r, root)) {
							submit(r, root.folder, root.dir);
						}
					} finally {
						r.pending.decrementAndGet();
					}
				});
			} catch (RejectedExecutionException stopped) {
				r.pending.decrementAndGet();
			}
			return;
		}
		submit(r, root.folder, root.dir);
	}

	/** A whole drive from its table. False if it cannot be read that way: the folders are listed instead. */
	private boolean scanMft(Run r, Root root) {
		current = root.dir;
		MftReader.Volume v;
		try {
			v = MftReader.read(root.dir.toString().substring(0, 2), maxEntries, () -> r.stopped || root.removed);
		} catch (java.io.FileNotFoundException denied) {
			mftState = MFT_NEEDS_ADMIN;
			return false;
		} catch (IOException | RuntimeException e) {
			if (r.stopped || root.removed) {
				return true;
			}
			mftState = MFT_FAILED;
			return false;
		}
		int count = v.count;
		Folder[] folders = new Folder[count];
		folders[MftReader.ROOT] = root.folder;
		byte[] orphan = new byte[count];
		int[] chain = new int[256];
		for (int rec = 0; rec < count; rec++) {
			if (isDirectory(v, rec) && folders[rec] == null && orphan[rec] == 0) {
				// up to a known folder, then down creating the missing ones
				int depth = 0, x = rec;
				while (x >= 0 && x < count && folders[x] == null && orphan[x] == 0 && isDirectory(v, x) && depth < 4096) {
					if (depth == chain.length) {
						chain = Arrays.copyOf(chain, depth * 2);
					}
					chain[depth++] = x;
					x = v.parent[x];
				}
				Folder known = x >= 0 && x < count ? folders[x] : null;
				for (int i = depth - 1; i >= 0; i--) {
					if (known == null) {
						orphan[chain[i]] = 1; // deleted parent or a loop: not reachable from the root
					} else {
						known = folders[chain[i]] = new Folder(v.dirName[chain[i]], known, root);
					}
				}
			}
		}
		int[] children = new int[count];
		for (int rec = 0; rec < count; rec++) {
			if (folders[rec] != null && rec != MftReader.ROOT) {
				children[v.parent[rec]]++;
			}
		}
		Folder[][] kids = new Folder[count][];
		for (int rec = 0; rec < count; rec++) {
			if (folders[rec] != null && rec != MftReader.ROOT) {
				int p = v.parent[rec];
				if (kids[p] == null) {
					kids[p] = new Folder[children[p]];
					children[p] = 0;
				}
				kids[p][children[p]++] = folders[rec];
			}
		}
		long[] direct = new long[count];
		int[] files = children; // reused: one counter per folder
		Arrays.fill(files, 0);
		long[] byCategory = new long[Category.values().length];
		for (int rec = 0; rec < count; rec++) {
			int p = v.parent[rec];
			if ((v.flags[rec] & (MftReader.IN_USE | MftReader.DIRECTORY)) == MftReader.IN_USE && p >= 0 && p < count && folders[p] != null) {
				direct[p] += v.size[rec];
				files[p]++;
				byCategory[v.category[rec]] += v.size[rec];
			}
		}
		if (r.stopped || root.removed) {
			return true;
		}
		for (int rec = 0; rec < count; rec++) {
			if (folders[rec] != null) {
				if (kids[rec] != null) {
					folders[rec].children = kids[rec];
				}
				if (files[rec] > 0) {
					folders[rec].add(direct[rec], files[rec]);
				}
			}
		}
		for (int i = 0; i < byCategory.length; i++) {
			root.bytes.addAndGet(i, byCategory[i]);
		}
		List<Entry> found = new ArrayList<Entry>(v.heaviest.size());
		for (MftReader.Candidate c : v.heaviest) {
			int p = v.parent[c.record];
			Folder folder = p >= 0 && p < count ? folders[p] : null;
			if (folder != null) {
				found.add(new Entry(folder.path().resolve(c.name), c.name, c.size, c.created, c.modified,
						Category.values()[v.category[c.record]], folder));
			}
		}
		keep(root, found);
		mftState = MFT_USED;
		return true;
	}

	private static boolean isDirectory(MftReader.Volume v, int rec) {
		return (v.flags[rec] & MftReader.DIRECTORY) != 0 && v.dirName[rec] != null;
	}

	private void submit(Run r, Folder folder, Path dir) {
		r.pending.incrementAndGet();
		try {
			r.pool.execute(() -> {
				try {
					list(r, folder, dir);
				} finally {
					r.pending.decrementAndGet();
				}
			});
		} catch (RejectedExecutionException stopped) {
			r.pending.decrementAndGet();
		}
	}

	/** What one listing found: the shared totals get it in one go. */
	private final class Listing implements WinDirLister.Sink {
		private final Folder folder;
		private final Path dir;
		private final long[] byCategory = new long[Category.values().length];
		private long bytes, files;
		private final List<Entry> candidates = new ArrayList<Entry>();
		private final List<Folder> subFolders = new ArrayList<Folder>();
		private final List<Path> subPaths = new ArrayList<Path>();

		private Listing(Folder folder, Path dir) {
			this.folder = folder;
			this.dir = dir;
		}

		@Override
		public void folder(String name) {
			folder(name, dir.resolve(name));
		}

		private void folder(String name, Path path) {
			subFolders.add(new Folder(name, folder, folder.root));
			subPaths.add(path);
		}

		@Override
		public void file(String name, long size, long created, long modified) {
			file(name, null, size, created, modified);
		}

		private void file(String name, Path path, long size, long created, long modified) {
			Category category = Category.of(name);
			byCategory[category.ordinal()] += size;
			bytes += size;
			files++;
			if (size > threshold) {
				candidates.add(new Entry(path == null ? dir.resolve(name) : path, name, size, created, modified, category, folder));
			}
		}
	}

	/** One folder: the totals are added once at the end, the candidates enter the heap together. */
	private void list(final Run r, final Folder folder, final Path dir) {
		final Root root = folder.root;
		if (r.stopped || root.removed) {
			return;
		}
		current = dir;
		Listing found = new Listing(folder, dir);
		if (!(WinDirLister.AVAILABLE ? WinDirLister.list(dir, found, () -> r.stopped || root.removed) : listNio(found, r))) {
			unreadable.incrementAndGet();
		}
		if (r.stopped || root.removed) {
			return;
		}
		folder.children = found.subFolders.toArray(new Folder[found.subFolders.size()]);
		for (int i = 0; i < found.byCategory.length; i++) {
			if (found.byCategory[i] != 0) {
				root.bytes.addAndGet(i, found.byCategory[i]);
			}
		}
		folder.add(found.bytes, found.files);
		keep(root, found.candidates);
		for (int i = 0; i < found.subFolders.size(); i++) {
			submit(r, found.subFolders.get(i), found.subPaths.get(i));
		}
	}

	/** The portable listing, used where {@link WinDirLister} is not. */
	private boolean listNio(final Listing found, final Run r) {
		final Root root = found.folder.root;
		try {
			// depth 1: sub folders arrive in visitFile, with the attributes read by the listing itself
			Files.walkFileTree(found.dir, EnumSet.noneOf(FileVisitOption.class), 1, new SimpleFileVisitor<Path>() {
				@Override
				public FileVisitResult visitFile(Path path, BasicFileAttributes attrs) {
					if (r.stopped || root.removed) {
						return FileVisitResult.TERMINATE;
					}
					if (attrs.isDirectory()) {
						// "other" folders are junctions and mount points: following them counts twice or loops
						if (!attrs.isOther() || path.equals(root.dir)) {
							found.folder(path.getFileName().toString(), path);
						}
					} else if (!attrs.isSymbolicLink()) {
						found.file(path.getFileName().toString(), path, attrs.size(), attrs.creationTime().toMillis(),
								attrs.lastModifiedTime().toMillis());
					}
					return FileVisitResult.CONTINUE;
				}

				@Override
				public FileVisitResult visitFileFailed(Path path, IOException e) {
					unreadable.incrementAndGet();
					return FileVisitResult.CONTINUE;
				}
			});
			return true;
		} catch (IOException | SecurityException e) {
			return false;
		}
	}

	private void keep(Root root, List<Entry> candidates) {
		if (candidates.isEmpty()) {
			return;
		}
		boolean changed = false;
		synchronized (heaviest) {
			if (root.removed) {
				return;
			}
			for (Entry entry : candidates) {
				if (entry.size <= threshold) {
					continue;
				}
				heaviest.add(entry);
				changed = true;
				if (heaviest.size() > maxEntries) {
					heaviest.poll();
					threshold = heaviest.peek().size;
				}
			}
		}
		if (changed) {
			version.incrementAndGet();
		}
	}
}
