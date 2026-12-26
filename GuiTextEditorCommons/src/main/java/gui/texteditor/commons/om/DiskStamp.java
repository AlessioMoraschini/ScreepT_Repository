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
package gui.texteditor.commons.om;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;

/**
 * What a file was on disk when the editor read or wrote it. The events of the file system are not enough to say that a file changed:
 * Windows sends the same one when only the attributes do (cloud clients as OneDrive, backups, antivirus).
 */
public final class DiskStamp {

	/** Over this size only length and date are compared */
	static final long MAX_HASHED_BYTES = 5L * 1024 * 1024;

	private final long length;
	private final long modified;
	/** Null when the file is too big or cannot be read */
	private final byte[] hash;

	private DiskStamp(File file) {
		length = file.length();
		modified = file.lastModified();
		hash = hash(file);
	}

	/** @return null if there is no such file */
	public static DiskStamp of(File file) {
		return file != null && file.isFile() ? new DiskStamp(file) : null;
	}

	/** True if the file has still the same content (a new date alone is not a change) */
	public boolean matches(File file) {
		if (!file.isFile() || file.length() != length) {
			return false;
		}
		return file.lastModified() == modified || hash != null && Arrays.equals(hash, hash(file));
	}

	private static byte[] hash(File file) {
		if (file.length() > MAX_HASHED_BYTES) {
			return null;
		}
		try {
			return MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file.toPath()));
		} catch (IOException | GeneralSecurityException e) {
			return null;
		}
	}
}
