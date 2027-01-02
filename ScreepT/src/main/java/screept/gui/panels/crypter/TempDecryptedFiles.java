/**
 *  Copyright (C) 2019-2026 AM-Design-Development - (Alessio Moraschini)
 *  Licensed under the Apache License, Version 2.0
 */
package screept.gui.panels.crypter;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The files decrypted "until ScreepT closes": remembers how they were, to tell which ones the user changed before they are wiped.
 */
public final class TempDecryptedFiles {

	private final List<File> folders = new ArrayList<File>();
	private final Map<File, String> original = new HashMap<File, String>();

	private static final String LOCK = ".lock";
	private static final List<RandomAccessFile> locks = new ArrayList<RandomAccessFile>();

	/**
	 * To call before the files are written: every ScreepT wipes the temporary files when it closes, and must leave alone the ones of another
	 * that is open. The system releases the lock whatever way the program ends, so what a crash leaves is wiped by the next one.
	 */
	public static void hold(File folder) {
		synchronized (locks) {
			try {
				RandomAccessFile lock = new RandomAccessFile(new File(folder.getPath() + LOCK), "rw");
				locks.add(lock);
				lock.getChannel().tryLock();
			} catch (OverlappingFileLockException e) {
				// this ScreepT holds it already
			} catch (IOException e) {
				// no locks on this disk: as before, the files last until the first ScreepT closes
			}
		}
	}

	/** What is not held by another ScreepT, among the files and folders directly inside the root. To be wiped: the locks of this one are released */
	public static List<File> toWipe(File root) {
		synchronized (locks) {
			for (RandomAccessFile lock : locks) {
				try {
					lock.close();
				} catch (IOException e) {
					// released with the program
				}
			}
			locks.clear();
		}
		List<File> free = new ArrayList<File>();
		File[] children = root.listFiles();
		for (File child : children == null ? new File[0] : children) {
			String path = child.getPath();
			if (!isHeld(new File(path.endsWith(LOCK) ? path : path + LOCK))) {
				free.add(child);
			}
		}
		return free;
	}

	private static boolean isHeld(File lock) {
		if (!lock.isFile()) {
			return false;
		}
		try (RandomAccessFile f = new RandomAccessFile(lock, "rw"); FileLock l = f.getChannel().tryLock()) {
			return l == null;
		} catch (OverlappingFileLockException e) {
			return true;
		} catch (IOException e) {
			return false; // no locks on this disk, see above: decrypted files must not stay for ever
		}
	}

	/** To call when the files of a run have just been written in this folder */
	public synchronized void remember(File folder) {
		folders.add(folder);
		for (File file : filesIn(folder)) {
			original.put(file, stateOf(file));
		}
	}

	/** Files modified or added after they were decrypted */
	public synchronized List<File> changed() {
		List<File> changed = new ArrayList<File>();
		for (File folder : folders) {
			for (File file : filesIn(folder)) {
				if (!stateOf(file).equals(original.get(file))) {
					changed.add(file);
				}
			}
		}
		return changed;
	}

	private static String stateOf(File file) {
		return file.length() + "@" + file.lastModified();
	}

	/** The files inside the folder and its sub folders: empty when there is none or the folder does not exist */
	public static List<File> filesIn(File folder) {
		List<File> files = new ArrayList<File>();
		collect(folder, files);
		return files;
	}

	private static void collect(File folder, List<File> files) {
		File[] children = folder == null ? null : folder.listFiles();
		if (children == null) {
			return;
		}
		for (File child : children) {
			if (child.isDirectory()) {
				collect(child, files);
			} else {
				files.add(child);
			}
		}
	}
}
