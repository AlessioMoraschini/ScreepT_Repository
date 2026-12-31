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
import java.io.FileInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Follows the bytes read from the source files of the operation of the current thread, and can stop it. A stop looks like a source that
 * cannot be read any more: what was written so far is removed exactly as after any other error, and the encryption knows nothing of it.
 */
public final class FileProgress {

	/** Message of the error of a stopped operation */
	public static final String STOPPED = "Stopped by the user";

	public interface Listener {
		/** @param bytes read so far; false stops the operation */
		boolean read(long bytes);
	}

	/** Inherited: a folder is read by a thread started by the operation */
	private static final InheritableThreadLocal<FileProgress> CURRENT = new InheritableThreadLocal<FileProgress>();

	private final Listener listener;
	private final AtomicLong bytes = new AtomicLong();

	private FileProgress(Listener listener) {
		this.listener = listener;
	}

	/** Follows the operations started from now on by this thread; null = no more. Call it with null when the operation ends. */
	public static void watch(Listener listener) {
		if (listener == null) {
			CURRENT.remove();
		} else {
			CURRENT.set(new FileProgress(listener));
		}
	}

	/** Opens a source file, followed when somebody is watching */
	static InputStream open(File file) throws IOException {
		final FileProgress progress = CURRENT.get();
		InputStream in = new FileInputStream(file);
		return progress == null ? in : new FilterInputStream(in) {
			@Override
			public int read() throws IOException {
				progress.add(0);
				int value = super.read();
				progress.bytes.addAndGet(value < 0 ? 0 : 1);
				return value;
			}

			@Override
			public int read(byte[] buffer, int offset, int length) throws IOException {
				progress.add(0);
				int n = super.read(buffer, offset, length);
				progress.add(Math.max(0, n));
				return n;
			}
		};
	}

	private void add(int count) throws IOException {
		if (!listener.read(bytes.addAndGet(count))) {
			throw new IOException(STOPPED);
		}
	}
}
