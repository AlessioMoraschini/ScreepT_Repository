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
import java.io.InputStream;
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
	private final long maxHashed;

	private DiskStamp(File file, long maxHashed) {
		this.maxHashed = maxHashed;
		length = file.length();
		modified = file.lastModified();
		hash = hash(file);
	}

	/** @return null if there is no such file */
	public static DiskStamp of(File file) {
		return file != null && file.isFile() ? new DiskStamp(file, MAX_HASHED_BYTES) : null;
	}

	/** The content is compared whatever the size is: for a file that is read only now and then */
	public static DiskStamp ofAnySize(File file) {
		return file != null && file.isFile() ? new DiskStamp(file, Long.MAX_VALUE) : null;
	}

	/** True if the file has still the same content (a new date alone is not a change) */
	public boolean matches(File file) {
		if (!file.isFile() || file.length() != length) {
			return false;
		}
		return file.lastModified() == modified || hash != null && Arrays.equals(hash, hash(file));
	}

	private byte[] hash(File file) {
		if (file.length() > maxHashed) {
			return null;
		}
		try (InputStream in = Files.newInputStream(file.toPath())) {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			byte[] buffer = new byte[64 * 1024];
			for (int read = in.read(buffer); read >= 0; read = in.read(buffer)) {
				digest.update(buffer, 0, read);
			}
			return digest.digest();
		} catch (IOException | GeneralSecurityException e) {
			return null;
		}
	}
}
