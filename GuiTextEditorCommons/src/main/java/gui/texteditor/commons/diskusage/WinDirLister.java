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

import java.nio.file.Path;
import java.util.Locale;
import java.util.function.BooleanSupplier;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;

/**
 * Lists a folder with {@code FindFirstFileExW} (JNA direct mapping): name, size and dates come in one record per entry,
 * with no Path and no attribute objects for the files that are not kept. Measured on 1.46 M files (warm cache, 8
 * threads): 6.3 s against 11 s of java.nio. Junctions, mount points and symbolic links to folders are not followed;
 * cloud folders (OneDrive) are. Windows only: elsewhere {@link #AVAILABLE} is false.
 */
final class WinDirLister {

	interface Sink {
		void folder(String name);

		void file(String name, long size, long created, long modified);
	}

	static final boolean AVAILABLE;

	private static final int FIND_EX_INFO_BASIC = 1, FIND_EX_SEARCH_NAME_MATCH = 0, FIND_FIRST_EX_LARGE_FETCH = 2;
	private static final int ATTRIBUTE_DIRECTORY = 0x10, ATTRIBUTE_REPARSE_POINT = 0x400;
	private static final int TAG_MOUNT_POINT = 0xA0000003, TAG_SYMLINK = 0xA000000C;
	/** WIN32_FIND_DATAW: attributes 0, creation 4, last write 20, size high 28 and low 32, reparse tag 36, name 44 */
	private static final int RECORD_SIZE = 592;
	/** Milliseconds between 1601-01-01 (FILETIME) and 1970-01-01 */
	private static final long EPOCH_DIFF = 11_644_473_600_000L;
	private static final ThreadLocal<Memory> RECORD = ThreadLocal.withInitial(() -> new Memory(RECORD_SIZE));

	static {
		boolean ok = false;
		if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")
				&& !Boolean.getBoolean("screept.diskusage.nio")) {
			try {
				Native.register(WinDirLister.class, "kernel32");
				ok = true;
			} catch (Throwable e) {
				// no JNA or no kernel32: java.nio does the job
			}
		}
		AVAILABLE = ok;
	}

	private static native Pointer FindFirstFileExW(WString name, int infoLevel, Pointer data, int searchOp, Pointer filter, int flags);

	private static native boolean FindNextFileW(Pointer handle, Pointer data);

	private static native boolean FindClose(Pointer handle);

	private WinDirLister() {
	}

	/** @return false if the folder cannot be read */
	static boolean list(Path dir, Sink sink, BooleanSupplier stopped) {
		String d = dir.toString();
		// \\?\ lifts the 260 characters limit; network shares want \\?\UNC\server\share
		String pattern = (d.startsWith("\\\\") ? "\\\\?\\UNC\\" + d.substring(2) : "\\\\?\\" + d) + (d.endsWith("\\") ? "*" : "\\*");
		Memory m = RECORD.get();
		Pointer handle = FindFirstFileExW(new WString(pattern), FIND_EX_INFO_BASIC, m, FIND_EX_SEARCH_NAME_MATCH, null,
				FIND_FIRST_EX_LARGE_FETCH);
		if (handle == null || Pointer.nativeValue(handle) == -1) {
			return false;
		}
		try {
			do {
				if (stopped.getAsBoolean()) {
					return true;
				}
				int attributes = m.getInt(0);
				int tag = (attributes & ATTRIBUTE_REPARSE_POINT) != 0 ? m.getInt(36) : 0;
				if ((attributes & ATTRIBUTE_DIRECTORY) != 0) {
					String name = m.getWideString(44);
					// junctions and links lead to folders counted elsewhere, or back up the tree
					if (!name.equals(".") && !name.equals("..") && tag != TAG_MOUNT_POINT && tag != TAG_SYMLINK) {
						sink.folder(name);
					}
				} else if (tag != TAG_SYMLINK) {
					long size = (long) m.getInt(28) << 32 | m.getInt(32) & 0xFFFFFFFFL;
					sink.file(m.getWideString(44), size, millis(m.getLong(4)), millis(m.getLong(20)));
				}
			} while (FindNextFileW(handle, m));
		} finally {
			FindClose(handle);
		}
		return true;
	}

	private static long millis(long fileTime) {
		return fileTime / 10_000 - EPOCH_DIFF;
	}
}
