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
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;
import java.util.function.BooleanSupplier;

import gui.commons.utils.ntfs.NtfsTable;

/**
 * Reads a whole NTFS drive from its Master File Table, as WizTree does: big reads of the table instead of one
 * request per folder ({@link NtfsTable}). Needs administrator rights: without them {@link #read} throws and the caller
 * lists the folders.
 * <p>
 * Kept per record: parent, size of the unnamed data stream, flags, type of file; names only for the folders and for
 * the heaviest files (the others are not needed). Hard links count once, alternate data streams are not counted.
 */
final class MftReader implements NtfsTable.Visitor {

	static final byte IN_USE = 1, DIRECTORY = 2;
	/** Record of the root folder of every NTFS volume */
	static final int ROOT = NtfsTable.ROOT;

	private static final long EPOCH_DIFF = 11_644_473_600_000L;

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
		return WinDirLister.AVAILABLE && NtfsTable.canReadVolumes();
	}

	/**
	 * @param drive like {@code C:}
	 * @throws IOException not NTFS, no administrator rights, unexpected table
	 */
	static Volume read(String drive, int maxEntries, BooleanSupplier stopped) throws IOException {
		return new MftReader(maxEntries).readVolume(drive, stopped);
	}

	private Volume readVolume(String drive, BooleanSupplier stopped) throws IOException {
		NtfsTable.read(NtfsTable.device(drive), this, stopped);
		for (long[] e : extensions) {
			v.size[(int) e[0]] += e[1];
		}
		for (Candidate c : pending) {
			offer(new Candidate(c.record, c.name, v.size[c.record], c.created, c.modified));
		}
		v.heaviest.addAll(top);
		return v;
	}

	@Override
	public void start(int count) {
		v.count = count;
		v.parent = new int[count];
		Arrays.fill(v.parent, -1);
		v.size = new long[count];
		v.flags = new byte[count];
		v.category = new byte[count];
		v.dirName = new String[count];
	}

	/** One record: what it says goes to its base record (the records beyond the first one of a big file) */
	@Override
	public void record(int reader, ByteBuffer b, int off, int recordSize, int record, int base) {
		int flags = b.getShort(off + 0x16) & 0xFFFF;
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
			if (type == NtfsTable.STANDARD_INFORMATION && resident) {
				created = b.getLong(value);
				modified = b.getLong(value + 8);
			} else if (type == NtfsTable.ATTRIBUTE_LIST) {
				attributeList = true;
			} else if (type == NtfsTable.FILE_NAME && resident) {
				int ns = b.get(value + 0x41) & 0xFF;
				// the 8.3 name only when there is nothing else
				if (name == null || namespace == NtfsTable.NAMESPACE_DOS && ns != NtfsTable.NAMESPACE_DOS) {
					parent = b.getLong(value) & NtfsTable.REFERENCE_MASK;
					name = utf16(b, value + 0x42, b.get(value + 0x40) & 0xFF);
					namespace = ns;
				}
			} else if (type == NtfsTable.DATA && (b.get(a + 9) & 0xFF) == 0) {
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
}
