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
package gui.texteditor.commons.logsearch;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.util.Arrays;
import java.util.TreeMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import gui.texteditor.commons.utils.StoppableText;

/**
 * Reads a file once, front to back, in big pieces that always end on a line end, and lets several threads work on them at the
 * same time. Every worker reads its own piece with a positional read (no shared reader, so the disk and the page cache are used
 * by all the threads at once) and scans it; results are handed back strictly in file order, so the callers can count lines.
 * A piece owns the lines that <i>start</i> inside it, so a line is never split nor read twice. Memory is a few buffers per worker
 * (a few MB), whatever the file size. No memory mapping: on Windows it would lock the log against rotation.
 * The threads come from a pool and keep their buffer for the next scan (searching while typing starts many scans); how many
 * work at once depends on the {@link ScanMode}, so the same code scales from a laptop to a many core workstation.
 */
final class ChunkScan {

	/** Extra room after a piece for the end of its last line (grows for longer lines) */
	private static final int TAIL = 64 * 1024;

	/** Worker threads, kept a little while after a scan so that the next one starts at once with warm buffers */
	private static final ExecutorService POOL;
	static {
		final AtomicInteger number = new AtomicInteger();
		ThreadPoolExecutor pool = new ThreadPoolExecutor(0, Integer.MAX_VALUE, 30, TimeUnit.SECONDS, new SynchronousQueue<Runnable>(), r -> {
			Thread t = new Thread(null, r, "LogSearch-worker-" + number.getAndIncrement(), StoppableText.REGEX_STACK_BYTES);
			t.setDaemon(true);
			return t;
		});
		POOL = pool;
	}
	/** The read buffer of each worker thread, reused from one scan to the next */
	private static final ThreadLocal<byte[]> BUFFER = new ThreadLocal<byte[]>();

	/** Work on one piece; runs on several threads, one {@code Task} instance per thread */
	interface Task {
		/**
		 * @param data bytes of whole lines
		 * @param length valid bytes
		 * @param offset position of {@code data[0]} in the file
		 * @param unterminated true when the last line has no line end (end of the file)
		 */
		Object process(byte[] data, int length, long offset, boolean unterminated);
	}

	/** Receives the results of {@link Task} in file order, one at a time */
	interface Committer {
		void commit(Object partial, long endOffset);
	}

	private ChunkScan() {
	}

	/** Threads used by a scan in the current {@link ScanMode} (the property is there for tests and benchmarks) */
	static int defaultWorkers() {
		return Math.max(1, Integer.getInteger("screept.logsearch.workers", ScanMode.current().workers(Runtime.getRuntime().availableProcessors())));
	}

	/** Size of a piece (the property is only there for tests: tiny pieces exercise the lines that cross a boundary) */
	static int chunkSize() {
		return Math.max(16, Integer.getInteger("screept.logsearch.chunk", 2 * 1024 * 1024));
	}

	/** Runs on worker threads; returns when everything is done or cancelled */
	static void run(File file, Supplier<Task> tasks, Committer committer, AtomicBoolean cancelled) throws IOException {
		run(file, 0L, tasks, committer, cancelled);
	}

	/** Same, but starting at a byte offset that is the beginning of a line: only what a file gained is scanned */
	static void run(File file, final long startOffset, Supplier<Task> tasks, final Committer committer, final AtomicBoolean cancelled) throws IOException {
		final long length = file.length();
		if (startOffset >= length) {
			return;
		}
		final int chunk = chunkSize();
		// no more threads than pieces, and the read buffers (plus the JVM's own copies) within an eighth of the heap: a 128 thread
		// machine with the default heap still runs, just with fewer threads
		long memoryCap = Math.max(1, Runtime.getRuntime().maxMemory() / 8 / (2L * (chunk + TAIL)));
		final int workers = (int) Math.max(1, Math.min(Math.min(defaultWorkers(), memoryCap), (length - startOffset + chunk - 1) / chunk));
		// how many pieces a worker may be ahead of the one still to be handed back (limits what waits in memory)
		final int ahead = Math.max(16, 2 * workers);
		final AtomicLong claim = new AtomicLong();
		final Object commitLock = new Object();
		final TreeMap<Long, Object[]> pending = new TreeMap<Long, Object[]>();
		final long[] next = { 0 };
		final AtomicBoolean failed = new AtomicBoolean();
		final AtomicReference<IOException> ioError = new AtomicReference<IOException>();

		final CountDownLatch done = new CountDownLatch(workers);
		for (int w = 0; w < workers; w++) {
			final Task task = tasks.get();
			POOL.execute(new Runnable() {
				@Override
				public void run() {
					byte[] data = BUFFER.get();
					if (data == null || data.length < chunk + TAIL || data.length > 4 * (chunk + TAIL)) {
						data = new byte[chunk + TAIL];
					}
					try (FileInputStream in = new FileInputStream(file); FileChannel channel = in.getChannel()) {
						final byte[] probe = new byte[TAIL];
						while (!cancelled.get() && !failed.get()) {
							long sequence = claim.getAndIncrement();
							long position = startOffset + sequence * chunk;
							if (position >= length) {
								return;
							}
							// not too far ahead of the piece that is still to be handed back
							synchronized (commitLock) {
								while (sequence - next[0] >= ahead && !cancelled.get() && !failed.get()) {
									commitLock.wait(20);
								}
							}
							if (cancelled.get() || failed.get()) {
								return;
							}
							long first = position == startOffset ? position : firstLineStart(channel, probe, position, length, chunk);
							Object[] result = null; // null: no line starts in this piece
							if (first < position + chunk && first < length) {
								int want = (int) (Math.min(position + chunk, length) - first);
								int have = readFully(channel, data, 0, want, first);
								boolean unterminated = false;
								if (have > 0 && data[have - 1] != '\n') { // the last line goes on after the piece
									while (true) {
										if (data.length - have < TAIL) {
											data = Arrays.copyOf(data, data.length * 2);
										}
										int more = readFully(channel, data, have, Math.min(TAIL, data.length - have), first + have);
										int cut = -1;
										for (int i = have; i < have + more; i++) {
											if (data[i] == '\n') {
												cut = i + 1;
												break;
											}
										}
										if (cut >= 0) {
											have = cut;
											break;
										}
										have += more;
										if (more <= 0) { // end of the file inside the last line
											unterminated = true;
											break;
										}
									}
								}
								if (have > 0) {
									Object partial = task.process(data, have, first, unterminated);
									result = new Object[] { partial, first + have };
								}
								if (data.length > 4 * (chunk + TAIL)) { // a very long line: the big buffer is not kept
									data = new byte[chunk + TAIL];
								}
							}
							synchronized (commitLock) {
								pending.put(sequence, result == null ? new Object[0] : result);
								Object[] ready;
								while ((ready = pending.remove(next[0])) != null) {
									if (ready.length > 0) {
										committer.commit(ready[0], (Long) ready[1]);
									}
									next[0]++;
								}
								commitLock.notifyAll();
							}
						}
					} catch (IOException e) {
						ioError.compareAndSet(null, e);
						failed.set(true);
					} catch (InterruptedException e) {
						Thread.currentThread().interrupt();
						failed.set(true);
					} catch (RuntimeException | Error t) {
						failed.set(true);
					} finally {
						if (data.length <= 4 * (chunk + TAIL)) { // a very long line: the big buffer is not kept
							BUFFER.set(data);
						}
						synchronized (commitLock) {
							commitLock.notifyAll();
						}
						done.countDown();
					}
				}
			});
		}

		boolean interrupted = false;
		while (true) {
			try {
				done.await();
				break;
			} catch (InterruptedException e) {
				interrupted = true;
				cancelled.set(true);
			}
		}
		if (interrupted) {
			Thread.currentThread().interrupt();
		}
		if (ioError.get() != null) {
			throw ioError.get();
		}
	}

	/** Reads until the range is full or the file ends; returns how many bytes were read */
	private static int readFully(FileChannel channel, byte[] data, int offset, int length, long position) throws IOException {
		ByteBuffer buffer = ByteBuffer.wrap(data, offset, length);
		while (buffer.hasRemaining()) {
			int read = channel.read(buffer, position + (buffer.position() - offset));
			if (read < 0) {
				break;
			}
		}
		return buffer.position() - offset;
	}

	/** Start of the first line that begins at or after {@code position} ({@link Long#MAX_VALUE}: none in this piece) */
	private static long firstLineStart(FileChannel channel, byte[] probe, long position, long length, int chunk) throws IOException {
		long at = position - 1; // the line break just before the piece makes the piece start on a line
		long limit = Math.min(length, position + chunk);
		while (at < limit) {
			int read = readFully(channel, probe, 0, probe.length, at);
			if (read <= 0) {
				break;
			}
			for (int i = 0; i < read; i++) {
				if (probe[i] == '\n') {
					return at + i + 1;
				}
			}
			at += read;
		}
		return Long.MAX_VALUE;
	}
}
