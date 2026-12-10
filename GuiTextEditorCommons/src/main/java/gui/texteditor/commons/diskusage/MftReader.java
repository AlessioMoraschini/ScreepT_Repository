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
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

/**
 * Reads a whole NTFS drive from its Master File Table, as WizTree does: big reads of the table instead of one
 * request per folder. The pieces are read by several threads at once (one read at a time leaves an NVMe idle:
 * measured 2.5 GB in 5.9 s alone), each with its own handle, and parsed by the thread that read them. Needs the raw volume
 * ({@code \\.\C:}), that is administrator rights: without them {@link #read} throws and the caller lists the folders.
 * <p>
 * Kept per record: parent, size of the unnamed data stream, flags, type of file; names only for the folders and for
 * the heaviest files (the others are not needed). Hard links count once, alternate data streams are not counted.
 */
final class MftReader {

	static final byte IN_USE = 1, DIRECTORY = 2;
	/** Record of the root folder of every NTFS volume */
	static final int ROOT = 5;

	private static final int FILE_SIGNATURE = 0x454C4946; // "FILE"
	private static final int STANDARD_INFORMATION = 0x10, ATTRIBUTE_LIST = 0x20, FILE_NAME = 0x30, DATA = 0x80;
	private static final int NAMESPACE_DOS = 2;
	private static final long REFERENCE_MASK = 0xFFFFFFFFFFFFL;
	private static final long EPOCH_DIFF = 11_644_473_600_000L;
	private static final int CHUNK = 8 << 20, READERS = 8;

	/** A file heavy enough to be shown */
	static final class Candidate {
		final int record;
		final String name;
		final long size, created, modified;

		Candidate(int record, String name, long size, long created, long modified) {
			this.record = record;
			this.name = name;
			this.size = size;
			this.created = created;
			this.modified = modified;
		}
	}

	/** What the table says, by record number */
	static final class Volume {
		int count;
		int[] parent;
		long[] size;
		byte[] flags, category;
		String[] dirName;
		final List<Candidate> heaviest = new ArrayList<Candidate>();
	}

	private static volatile Boolean volumeAccess;
	private final int maxEntries;
	private final Volume v = new Volume();
	private final PriorityQueue<Candidate> top = new PriorityQueue<Candidate>(1024, (a, b) -> Long.compare(a.size, b.size));
	/** Files whose data may be described in another record: offered when all the records are read */
	private final List<Candidate> pending = new ArrayList<Candidate>();
	/** Sizes found in the records beyond the first one of a file: {base, size} pairs, added at the end */
	private final List<long[]> extensions = new ArrayList<long[]>();
	private volatile long threshold = -1;

	private MftReader(int maxEntries) {
		this.maxEntries = maxEntries;
	}

	/** True if raw volumes can be opened, that is Windows and administrator rights (tried once, on the system drive) */
	static boolean canReadVolumes() {
		if (volumeAccess == null) {
			boolean ok = false;
			if (WinDirLister.AVAILABLE) {
				String drive = System.getenv("SystemDrive");
				try (RandomAccessFile raw = new RandomAccessFile("\\\\.\\" + (drive == null ? "C:" : drive), "r")) {
					ok = true;
				} catch (IOException | SecurityException e) {
					// no administrator rights
				}
			}
			volumeAccess = ok;
		}
		return volumeAccess;
	}

	/**
	 * @param drive like {@code C:}
	 * @throws IOException not NTFS, no administrator rights, unexpected table
	 */
	static Volume read(String drive, int maxEntries, BooleanSupplier stopped) throws IOException {
		return new MftReader(maxEntries).readVolume(drive, stopped);
	}

	private Volume readVolume(String drive, BooleanSupplier stopped) throws IOException {
		try (RandomAccessFile raw = new RandomAccessFile("\\\\.\\" + drive, "r"); FileChannel channel = raw.getChannel()) {
			ByteBuffer boot = ByteBuffer.allocate(4096).order(ByteOrder.LITTLE_ENDIAN);
			readFully(channel, boot, 0);
			if (boot.getLong(3) != 0x202020205346544EL) { // "NTFS    "
				throw new IOException(drive + " is not NTFS");
			}
			int bytesPerSector = boot.getShort(0x0B) & 0xFFFF;
			int sectorsPerCluster = boot.get(0x0D) & 0xFF;
			if (sectorsPerCluster > 0x80) {
				sectorsPerCluster = 1 << (256 - sectorsPerCluster);
			}
			long cluster = (long) bytesPerSector * sectorsPerCluster;
			int perRecord = boot.get(0x40);
			int recordSize = perRecord < 0 ? 1 << -perRecord : (int) (perRecord * cluster);
			long mftOffset = boot.getLong(0x30) * cluster;

			// record 0 is the table itself: its data runs say where the rest is
			ByteBuffer first = ByteBuffer.allocate((int) Math.max(cluster, recordSize)).order(ByteOrder.LITTLE_ENDIAN);
			readFully(channel, first, mftOffset);
			if (first.getInt(0) != FILE_SIGNATURE || !fixup(first, 0, recordSize)) {
				throw new IOException("Unexpected $MFT record on " + drive);
			}
			long[] runs = mftRuns(first, recordSize);
			long tableSize = runs[0];
			int count = (int) Math.min(Integer.MAX_VALUE - 8, tableSize / recordSize);
			v.count = count;
			v.parent = new int[count];
			Arrays.fill(v.parent, -1);
			v.size = new long[count];
			v.flags = new byte[count];
			v.category = new byte[count];
			v.dirName = new String[count];

			// pieces of the table: {position on the disk, bytes, first record}
			List<long[]> pieces = new ArrayList<long[]>();
			long done = 0;
			for (int i = 1; i + 1 < runs.length && done < tableSize; i += 2) {
				long position = runs[i] * cluster, left = Math.min(runs[i + 1] * cluster, tableSize - done);
				while (left > 0) {
					long n = Math.min(CHUNK, left);
					n -= n % recordSize;
					if (n == 0) {
						break;
					}
					pieces.add(new long[] { position, n, done / recordSize });
					position += n;
					left -= n;
					done += n;
				}
			}
			readPieces(drive, pieces, recordSize, stopped);
		}
		for (long[] e : extensions) {
			v.size[(int) e[0]] += e[1];
		}
		for (Candidate c : pending) {
			offer(new Candidate(c.record, c.name, v.size[c.record], c.created, c.modified));
		}
		v.heaviest.addAll(top);
		return v;
	}

	private void readPieces(String drive, List<long[]> pieces, int recordSize, BooleanSupplier stopped) throws IOException {
		AtomicInteger next = new AtomicInteger();
		IOException[] failure = new IOException[1];
		Thread[] readers = new Thread[Math.min(READERS, Math.max(1, pieces.size()))];
		for (int t = 0; t < readers.length; t++) {
			readers[t] = new Thread(() -> {
				try (RandomAccessFile raw = new RandomAccessFile("\\\\.\\" + drive, "r"); FileChannel channel = raw.getChannel()) {
					ByteBuffer chunk = ByteBuffer.allocateDirect(CHUNK).order(ByteOrder.LITTLE_ENDIAN);
					for (int p; (p = next.getAndIncrement()) < pieces.size();) {
						if (stopped.getAsBoolean() || failure[0] != null) {
							return;
						}
						long[] piece = pieces.get(p);
						int n = (int) piece[1];
						chunk.clear().limit(n);
						readFully(channel, chunk, piece[0]);
						for (int off = 0; off + recordSize <= n; off += recordSize) {
							long record = piece[2] + off / recordSize;
							if (record < v.count) {
								parse(chunk, off, recordSize, (int) record);
							}
						}
					}
				} catch (IOException e) {
					synchronized (failure) {
						failure[0] = e;
					}
				}
			}, "mft-reader");
			readers[t].setDaemon(true);
			readers[t].start();
		}
		for (Thread t : readers) {
			try {
				t.join();
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new IOException("interrupted", e);
			}
		}
		if (failure[0] != null) {
			throw failure[0];
		}
		if (stopped.getAsBoolean()) {
			throw new IOException("stopped");
		}
	}

	/** One record: what it says goes to its base record (the records beyond the first one of a big file) */
	private void parse(ByteBuffer b, int off, int recordSize, int record) {
		if (b.getInt(off) != FILE_SIGNATURE || !fixup(b, off, recordSize)) {
			return;
		}
		int flags = b.getShort(off + 0x16) & 0xFFFF;
		if ((flags & 1) == 0) {
			return; // free record: a deleted file
		}
		long baseReference = b.getLong(off + 0x20) & REFERENCE_MASK;
		int base = baseReference == 0 ? record : (int) baseReference;
		if (base < 0 || base >= v.count) {
			return;
		}
		String name = null;
		int namespace = -1;
		long parent = -1, created = 0, modified = 0, dataSize = -1;
		boolean attributeList = false;
		int end = off + recordSize;
		for (int a = off + (b.getShort(off + 0x14) & 0xFFFF); a + 16 <= end;) {
			int type = b.getInt(a);
			int length = b.getInt(a + 4);
			if (type == -1 || length < 16 || a + length > end) {
				break;
			}
			boolean resident = b.get(a + 8) == 0;
			int value = a + (b.getShort(a + 0x14) & 0xFFFF);
			if (type == STANDARD_INFORMATION && resident) {
				created = b.getLong(value);
				modified = b.getLong(value + 8);
			} else if (type == ATTRIBUTE_LIST) {
				attributeList = true;
			} else if (type == FILE_NAME && resident) {
				int ns = b.get(value + 0x41) & 0xFF;
				// the 8.3 name only when there is nothing else
				if (name == null || namespace == NAMESPACE_DOS && ns != NAMESPACE_DOS) {
					parent = b.getLong(value) & REFERENCE_MASK;
					name = utf16(b, value + 0x42, b.get(value + 0x40) & 0xFF);
					namespace = ns;
				}
			} else if (type == DATA && (b.get(a + 9) & 0xFF) == 0) {
				if (resident) {
					dataSize = b.getInt(a + 0x10) & 0xFFFFFFFFL;
				} else if (b.getLong(a + 0x10) == 0) {
					dataSize = b.getLong(a + 0x30); // real size, written in the first piece only
				}
			}
			a += length;
		}
		if (record != base) {
			if (dataSize > 0) {
				synchronized (extensions) {
					extensions.add(new long[] { base, dataSize });
				}
			}
			return;
		}
		if (dataSize > 0) {
			v.size[base] = dataSize;
		}
		if (name == null) {
			return;
		}
		boolean directory = (flags & 2) != 0;
		v.flags[base] = (byte) (IN_USE | (directory ? DIRECTORY : 0));
		v.parent[base] = (int) parent;
		if (directory) {
			v.dirName[base] = name;
			return;
		}
		v.category[base] = (byte) DiskScan.Category.of(name).ordinal();
		if (attributeList) {
			synchronized (pending) {
				pending.add(new Candidate(base, name, 0, millis(created), millis(modified)));
			}
		} else if (v.size[base] > threshold) {
			offer(new Candidate(base, name, v.size[base], millis(created), millis(modified)));
		}
	}

	private void offer(Candidate c) {
		if (c.size <= threshold) {
			return;
		}
		synchronized (top) {
			top.add(c);
			if (top.size() > maxEntries) {
				top.poll();
				threshold = top.peek().size;
			}
		}
	}

	/** Puts back the last two bytes of every sector, saved in the update sequence array; false if torn */
	private boolean fixup(ByteBuffer b, int off, int recordSize) {
		int usaOffset = b.getShort(off + 4) & 0xFFFF;
		int usaCount = b.getShort(off + 6) & 0xFFFF;
		if (usaCount < 2 || usaOffset + usaCount * 2 > recordSize) {
			return false;
		}
		int stride = recordSize / (usaCount - 1);
		short check = b.getShort(off + usaOffset);
		for (int i = 1; i < usaCount; i++) {
			int at = off + i * stride - 2;
			if (b.getShort(at) != check) {
				return false;
			}
			b.putShort(at, b.getShort(off + usaOffset + i * 2));
		}
		return true;
	}

	/** {size of the table, lcn, clusters, lcn, clusters...} from the unnamed $DATA of record 0 */
	private static long[] mftRuns(ByteBuffer b, int recordSize) throws IOException {
		for (int a = b.getShort(0x14) & 0xFFFF; a + 16 <= recordSize;) {
			int type = b.getInt(a);
			int length = b.getInt(a + 4);
			if (type == -1 || length < 16) {
				break;
			}
			if (type == DATA && b.get(a + 8) != 0 && (b.get(a + 9) & 0xFF) == 0) {
				List<Long> runs = new ArrayList<Long>();
				runs.add(b.getLong(a + 0x30));
				long lcn = 0;
				for (int r = a + (b.getShort(a + 0x20) & 0xFFFF); r < a + length && b.get(r) != 0;) {
					int header = b.get(r) & 0xFF;
					int lengthBytes = header & 0x0F, offsetBytes = header >> 4;
					long clusters = little(b, r + 1, lengthBytes, false);
					if (offsetBytes == 0) {
						throw new IOException("Sparse $MFT"); // never seen: better the folder listing
					}
					lcn += little(b, r + 1 + lengthBytes, offsetBytes, true);
					runs.add(lcn);
					runs.add(clusters);
					r += 1 + lengthBytes + offsetBytes;
				}
				long[] out = new long[runs.size()];
				for (int i = 0; i < out.length; i++) {
					out[i] = runs.get(i);
				}
				return out;
			}
			a += length;
		}
		throw new IOException("No $DATA in the $MFT record");
	}

	private static long little(ByteBuffer b, int at, int bytes, boolean signed) {
		long value = 0;
		for (int i = bytes - 1; i >= 0; i--) {
			value = value << 8 | b.get(at + i) & 0xFF;
		}
		if (signed && bytes > 0 && bytes < 8 && (b.get(at + bytes - 1) & 0x80) != 0) {
			value -= 1L << (bytes * 8);
		}
		return value;
	}

	private static String utf16(ByteBuffer b, int at, int chars) {
		char[] c = new char[chars];
		for (int i = 0; i < chars; i++) {
			c[i] = b.getChar(at + i * 2);
		}
		return new String(c);
	}

	private static long millis(long fileTime) {
		return fileTime / 10_000 - EPOCH_DIFF;
	}

	private static void readFully(FileChannel channel, ByteBuffer buffer, long position) throws IOException {
		while (buffer.hasRemaining()) {
			if (channel.read(buffer, position + buffer.position()) < 0) {
				throw new IOException("End of the volume");
			}
		}
	}
}
