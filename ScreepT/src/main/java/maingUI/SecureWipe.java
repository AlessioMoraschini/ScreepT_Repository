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
package maingUI;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.UUID;

/**
 * Deletes temporary plain text: every file is overwritten, emptied and renamed before it is removed. Best effort: SSDs,
 * journaling file systems and backups can keep older copies. Links and junctions are removed, never followed.
 */
public final class SecureWipe {

	private static final int CHUNK = 64 * 1024;

	private SecureWipe() {
	}

	/** @return how many files or folders could not be deleted (0 also when {@code path} does not exist) */
	public static int wipe(Path path) {
		BasicFileAttributes attrs;
		try {
			attrs = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
		} catch (IOException e) {
			return Files.notExists(path, LinkOption.NOFOLLOW_LINKS) ? 0 : 1;
		}
		int left = 0;
		Path target = path;
		// a Windows junction is a directory that is also "other"
		boolean link = attrs.isSymbolicLink() || attrs.isOther();
		if (!link && attrs.isDirectory()) {
			try (DirectoryStream<Path> children = Files.newDirectoryStream(path)) {
				for (Path child : children) {
					left += wipe(child);
				}
			} catch (IOException e) {
				return left + 1;
			}
		} else if (!link && attrs.isRegularFile()) {
			path.toFile().setWritable(true);
			try {
				overwrite(path);
			} catch (IOException e) {
				// locked by another program: the plain delete below is still tried
			}
			try {
				target = Files.move(path, path.resolveSibling(UUID.randomUUID().toString()));
			} catch (IOException e) {
				target = path;
			}
		}
		try {
			Files.delete(target);
		} catch (IOException e) {
			left++;
		}
		return left;
	}

	private static void overwrite(Path file) throws IOException {
		try (FileChannel channel = FileChannel.open(file, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)) {
			long size = channel.size();
			ByteBuffer zeros = ByteBuffer.allocate(CHUNK);
			for (long done = 0; done < size;) {
				zeros.clear();
				zeros.limit((int) Math.min(CHUNK, size - done));
				done += channel.write(zeros, done);
			}
			channel.force(false);
			channel.truncate(0);
		}
	}
}
