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
package gui.texteditor.commons.findresults;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import javax.swing.SwingUtilities;

import org.apache.log4j.Logger;

/**
 * Temporary files of the search history: the results of the tabs that are not on screen wait on disk, compressed. Every
 * running application has its own folder, which it keeps locked; the folder is removed on exit, and the folders left by
 * an application that was killed are removed at the next start.
 */
public final class ResultsSpill {

	private static final Logger logger = Logger.getLogger(ResultsSpill.class);
	private static final String LOCK = ".lock";
	/** A folder without its lock file may be one that is being created right now */
	private static final long YOUNG_MILLIS = 60000;

	private final File root;
	private File folder;
	private RandomAccessFile lockFile;
	private FileLock lock;
	private ExecutorService writer;
	private int files;
	private boolean disposed;

	public ResultsSpill(File root) {
		this.root = root;
	}

	/** Writes the groups in background; done gets the file on the event thread, or null when it could not be written */
	void write(final List<FindResultsModel.Group> groups, final Consumer<File> done) {
		final File file;
		try {
			file = nextFile();
		} catch (IOException e) {
			logger.warn("Search history kept in memory: " + e.getMessage());
			done.accept(null);
			return;
		}
		writer.execute(() -> {
			File written = file;
			try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(new FileOutputStream(file), 8192)))) {
				out.writeInt(groups.size());
				for (FindResultsModel.Group group : groups) {
					group.write(out);
				}
			} catch (IOException | RuntimeException | OutOfMemoryError e) {
				logger.warn("Search history kept in memory: " + e.getMessage());
				written = null;
			}
			if (written == null) {
				file.delete();
			}
			final File result = written;
			SwingUtilities.invokeLater(() -> done.accept(result));
		});
	}

	/** @param keys the key of every group, in the order they were written */
	List<FindResultsModel.Group> read(File file, List<Object> keys) throws IOException {
		try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(new FileInputStream(file), 8192)))) {
			int count = in.readInt();
			List<FindResultsModel.Group> groups = new ArrayList<FindResultsModel.Group>(count);
			for (int i = 0; i < count; i++) {
				groups.add(FindResultsModel.Group.read(in, keys.get(i)));
			}
			return groups;
		}
	}

	private synchronized File nextFile() throws IOException {
		if (disposed) {
			throw new IOException("closing");
		}
		if (folder == null) {
			File created = new File(root, UUID.randomUUID().toString());
			if (!created.mkdirs()) {
				throw new IOException("cannot create " + created);
			}
			lockFile = new RandomAccessFile(new File(created, LOCK), "rw");
			lock = lockFile.getChannel().lock();
			folder = created;
			writer = Executors.newSingleThreadExecutor(task -> {
				Thread thread = new Thread(task, "search-history-writer");
				thread.setDaemon(true);
				return thread;
			});
			Runtime.getRuntime().addShutdownHook(new Thread(this::dispose, "search-history-cleanup"));
		}
		return new File(folder, ++files + ".bin");
	}

	/** Removes the folder of this application with everything in it */
	public synchronized void dispose() {
		disposed = true;
		if (folder == null) {
			return;
		}
		writer.shutdown();
		try {
			writer.awaitTermination(3, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		try {
			lock.release();
			lockFile.close();
		} catch (IOException e) {
			logger.debug("Search history lock: " + e.getMessage());
		}
		delete(folder);
		folder = null;
	}

	/** Removes the folders left by applications that are not running any more */
	public void purgeStale() {
		File[] folders = root.listFiles(File::isDirectory);
		if (folders == null) {
			return;
		}
		for (File candidate : folders) {
			File marker = new File(candidate, LOCK);
			if (!marker.isFile()) {
				if (System.currentTimeMillis() - candidate.lastModified() > YOUNG_MILLIS) {
					delete(candidate);
				}
				continue;
			}
			boolean free = false;
			try (RandomAccessFile access = new RandomAccessFile(marker, "rw"); FileChannel channel = access.getChannel()) {
				FileLock taken = channel.tryLock();
				free = taken != null;
				if (free) {
					taken.release();
				}
			} catch (IOException | OverlappingFileLockException e) {
				logger.debug("Search history folder in use: " + candidate.getName());
			}
			if (free) {
				delete(candidate);
			}
		}
	}

	private static void delete(File directory) {
		File[] children = directory.listFiles();
		if (children != null) {
			for (File child : children) {
				child.delete();
			}
		}
		directory.delete();
	}

	File folder() {
		return folder;
	}
}
