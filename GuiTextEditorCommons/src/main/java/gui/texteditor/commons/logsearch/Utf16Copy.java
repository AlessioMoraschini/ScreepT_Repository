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
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * UTF-8 copy of a UTF-16 log (output of PowerShell, SQL Server, Windows tools), in the temporary folder of the system: the index and
 * the search work on bytes and never see the difference. The copy follows a log that grows and is deleted when the log is closed.
 */
final class Utf16Copy {

	private static final int PIECE = 4 << 20;

	private final File source;
	private final Charset charset;
	private final boolean bigEndian;
	private final File copy;
	/** Bytes of the log already copied, its mark included */
	private volatile long consumed = 2;
	private static final String PREFIX = "screept-log";
	private static final String SUFFIX = ".tmp";
	private static final long LEFT_MILLIS = 86400000L;
	/** Says that the copy is in use; the system takes it away whatever way the program ends */
	private final RandomAccessFile inUse;

	Utf16Copy(File source, boolean bigEndian) throws IOException {
		this.source = source;
		this.bigEndian = bigEndian;
		this.charset = bigEndian ? StandardCharsets.UTF_16BE : StandardCharsets.UTF_16LE;
		deleteLeft();
		this.copy = File.createTempFile(PREFIX, SUFFIX);
		copy.deleteOnExit();
		this.inUse = lock(copy);
	}

	/** The copies of a ScreepT that did not end normally: a log in clear must not stay there */
	private static void deleteLeft() {
		File[] all = new File(System.getProperty("java.io.tmpdir")).listFiles((dir, name) -> name.startsWith(PREFIX) && name.endsWith(SUFFIX));
		for (File f : all == null ? new File[0] : all) {
			if (Math.abs(System.currentTimeMillis() - f.lastModified()) > LEFT_MILLIS) {
				RandomAccessFile free = lock(f);
				if (free != null) {
					close(free);
					f.delete();
				}
			}
		}
	}

	/** Far beyond the end, where nobody reads or writes. Null when somebody else has it */
	private static RandomAccessFile lock(File f) {
		RandomAccessFile open = null;
		try {
			open = new RandomAccessFile(f, "rw");
			if (open.getChannel().tryLock(Long.MAX_VALUE - 1, 1, false) != null) {
				return open;
			}
		} catch (IOException | java.nio.channels.OverlappingFileLockException e) {
			// in use
		}
		close(open);
		return null;
	}

	private static void close(RandomAccessFile f) {
		try {
			if (f != null) {
				f.close();
			}
		} catch (IOException e) {
			// nothing was written through it
		}
	}

	File file() {
		return copy;
	}

	long consumed() {
		return consumed;
	}

	/** Adds to the copy what the log has more than the last time; half a character at the end waits for the rest */
	void update(AtomicBoolean stop) throws IOException {
		try (RandomAccessFile in = new RandomAccessFile(source, "r"); OutputStream out = new FileOutputStream(copy, true)) {
			byte[] data = new byte[PIECE];
			in.seek(consumed);
			while (!stop.get()) {
				int size = 0;
				int n;
				while (size < data.length && (n = in.read(data, size, data.length - size)) > 0) {
					size += n;
				}
				int whole = size & ~1;
				if (whole >= 2 && Character.isHighSurrogate(unit(data, whole - 2))) {
					whole -= 2;
				}
				if (whole == 0) {
					return;
				}
				long good = copy.length();
				try {
					out.write(new String(data, 0, whole, charset).getBytes(StandardCharsets.UTF_8));
				} catch (IOException e) { // the disk is full: what was written of this piece is taken out, or the next try would repeat it
					try (RandomAccessFile f = new RandomAccessFile(copy, "rw")) {
						f.setLength(good);
					}
					throw e;
				}
				consumed += whole;
				in.seek(consumed);
			}
		}
	}

	private char unit(byte[] data, int at) {
		int first = data[at] & 0xFF;
		int second = data[at + 1] & 0xFF;
		return (char) (bigEndian ? first << 8 | second : second << 8 | first);
	}

	void delete() {
		close(inUse);
		if (!copy.delete()) {
			copy.deleteOnExit(); // still read by a search that is stopping
		}
	}
}
