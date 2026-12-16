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
import java.nio.file.ClosedWatchServiceException;
import java.nio.file.FileSystems;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.apache.log4j.Logger;

/**
 * Tells {@link DiskScan} what changed on the disk: files and folders created or deleted in the scanned folders. One light thread
 * (low priority) waits for the system to say so; the changes are gathered and applied together once the folders have been quiet for a
 * moment, a few folders at a time, never while a scan is running. On Windows one registration covers the whole tree; elsewhere
 * every folder is registered (up to {@value #MAX_WATCHES}).
 */
final class DiskWatcher implements Runnable {

	/** Called on the watcher thread after the changes were applied */
	interface Listener {
		/** @param rootsReplaced true when a whole folder was scanned again (the tree must be rebuilt) */
		void changed(boolean rootsReplaced);
	}

	private static final Logger logger = Logger.getLogger(DiskWatcher.class);
	private static final WatchEvent.Kind<?>[] KINDS = { StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_DELETE,
			StandardWatchEventKinds.ENTRY_MODIFY, StandardWatchEventKinds.OVERFLOW };
	/** A folder is read again when nothing happened in it for this long: a copy in progress is read once, at its end */
	private static final long QUIET_MS = 1000;
	private static final long TICK_MS = 300, ROUND_MS = 1000;
	private static final int MAX_PER_ROUND = 64, MAX_WATCHES = 4096;

	private final DiskScan scan;
	private final Listener listener;
	private final WatchService service;
	private final WatchEvent.Modifier tree = fileTree();
	private final Map<Path, WatchKey> keys = new HashMap<Path, WatchKey>();
	/** Folders to read again, with the moment of the last event */
	private final Map<Path, Long> dirty = new HashMap<Path, Long>();
	private final Set<Path> overflowed = new HashSet<Path>();
	private volatile boolean stopped;
	private boolean perFolder;

	private DiskWatcher(DiskScan scan, Listener listener, WatchService service) {
		this.scan = scan;
		this.listener = listener;
		this.service = service;
	}

	static DiskWatcher start(DiskScan scan, Listener listener) {
		try {
			DiskWatcher watcher = new DiskWatcher(scan, listener, FileSystems.getDefault().newWatchService());
			Thread thread = new Thread(watcher, "disk-usage-watcher");
			thread.setDaemon(true);
			thread.setPriority(Thread.MIN_PRIORITY);
			thread.start();
			return watcher;
		} catch (IOException | UnsupportedOperationException e) {
			logger.warn("Changes on the disk are not watched: " + e);
			return null;
		}
	}

	void close() {
		stopped = true;
		try {
			service.close();
		} catch (IOException e) {
			// closing: nothing to do
		}
	}

	/** Windows: one registration for the whole tree (not in the public API of Java 8, so by name) */
	private static WatchEvent.Modifier fileTree() {
		try {
			return (WatchEvent.Modifier) Class.forName("com.sun.nio.file.ExtendedWatchEventModifier").getField("FILE_TREE").get(null);
		} catch (Throwable e) {
			return null;
		}
	}

	@Override
	public void run() {
		long lastRound = 0;
		while (!stopped) {
			try {
				syncRoots();
				WatchKey key = service.poll(TICK_MS, TimeUnit.MILLISECONDS);
				while (key != null) {
					collect(key);
					key = service.poll();
				}
				long now = System.currentTimeMillis();
				if (now - lastRound >= ROUND_MS) {
					lastRound = now;
					apply(now);
				}
			} catch (InterruptedException | ClosedWatchServiceException e) {
				return;
			} catch (RuntimeException e) {
				logger.warn("Watching the disk: " + e);
			}
		}
	}

	/** Watches the roots that the scan has and forgets the ones it dropped */
	private void syncRoots() {
		List<Path> wanted = new ArrayList<Path>();
		for (DiskScan.Root root : scan.roots()) {
			wanted.add(root.dir);
		}
		for (Path dir : wanted) {
			if (!keys.containsKey(dir)) {
				register(dir);
			}
		}
		for (Iterator<Map.Entry<Path, WatchKey>> it = keys.entrySet().iterator(); it.hasNext();) {
			Map.Entry<Path, WatchKey> registered = it.next();
			boolean covered = false;
			for (Path dir : wanted) {
				covered |= registered.getKey().startsWith(dir);
			}
			if (!covered) {
				registered.getValue().cancel();
				it.remove();
			}
		}
	}

	private void register(Path dir) {
		if (!perFolder && tree != null) {
			try {
				keys.put(dir, dir.register(service, KINDS, tree));
				return;
			} catch (UnsupportedOperationException | IllegalArgumentException notHere) {
				perFolder = true;
			} catch (IOException | RuntimeException e) {
				return;
			}
		}
		registerTree(dir);
	}

	/** Every folder under {@code start} (not yet watched), up to the limit */
	private void registerTree(Path start) {
		try {
			Files.walkFileTree(start, EnumSet.noneOf(FileVisitOption.class), Integer.MAX_VALUE, new SimpleFileVisitor<Path>() {
				@Override
				public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
					if (keys.size() >= MAX_WATCHES) {
						return FileVisitResult.TERMINATE;
					}
					if (!keys.containsKey(dir)) {
						try {
							keys.put(dir, dir.register(service, KINDS));
						} catch (IOException | RuntimeException e) {
							return FileVisitResult.SKIP_SUBTREE;
						}
					}
					return FileVisitResult.CONTINUE;
				}

				@Override
				public FileVisitResult visitFileFailed(Path file, IOException e) {
					return FileVisitResult.CONTINUE;
				}
			});
		} catch (IOException | SecurityException e) {
			// what could be registered is watched
		}
	}

	private void collect(WatchKey key) {
		Path watched = (Path) key.watchable();
		long now = System.currentTimeMillis();
		for (WatchEvent<?> event : key.pollEvents()) {
			if (event.kind() == StandardWatchEventKinds.OVERFLOW) {
				overflowed.add(watched);
				continue;
			}
			Path changed = watched.resolve((Path) event.context());
			// a folder is "modified" whenever something inside it changes: the file itself says it
			if (event.kind() == StandardWatchEventKinds.ENTRY_MODIFY && Files.isDirectory(changed, LinkOption.NOFOLLOW_LINKS)) {
				continue;
			}
			Path parent = changed.getParent();
			if (parent != null) {
				dirty.put(parent, now);
			}
		}
		if (!key.reset()) {
			keys.values().remove(key);
		}
	}

	private void apply(long now) {
		if (scan.isRunning()) {
			return;
		}
		if (!overflowed.isEmpty()) {
			// too many changes at once: the single ones are lost, the folder is scanned again
			boolean replaced = false;
			for (Path dir : new ArrayList<Path>(overflowed)) {
				replaced |= scan.rescanRoot(dir);
			}
			overflowed.clear();
			dirty.clear();
			if (replaced) {
				listener.changed(true);
			}
			return;
		}
		List<Path> ready = new ArrayList<Path>();
		for (Map.Entry<Path, Long> d : dirty.entrySet()) {
			if (now - d.getValue() >= QUIET_MS) {
				ready.add(d.getKey());
			}
		}
		if (ready.isEmpty()) {
			return;
		}
		// the upper folders first: a new folder is scanned whole, the ones inside it then find nothing to add
		ready.sort((a, b) -> Integer.compare(a.getNameCount(), b.getNameCount()));
		boolean changed = false;
		for (Path dir : ready.subList(0, Math.min(MAX_PER_ROUND, ready.size()))) {
			dirty.remove(dir);
			if (scan.refreshFolder(dir)) {
				changed = true;
				if (perFolder) {
					registerTree(dir);
				}
			} else if (scan.isRunning()) {
				dirty.put(dir, now); // a scan began meanwhile: later
			}
		}
		if (changed) {
			listener.changed(false);
		}
	}
}
