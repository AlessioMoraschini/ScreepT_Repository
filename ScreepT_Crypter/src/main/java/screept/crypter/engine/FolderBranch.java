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
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * The folders a recursive walk is currently inside, by real path (symbolic links and Windows junctions resolved).
 * A link that leads back to a folder above it makes the walk endless: meeting the same folder a third time on the
 * same branch stops the run. Two links to one folder from different places are not a loop and are not counted.
 */
final class FolderBranch {

	/** Most nested folders followed. */
	static final int MAX_FOLDERS = 300;
	private static final int MAX_PASSES = 2;

	private final Deque<Path> open = new ArrayDeque<Path>();

	static final class LinkLoopException extends IOException {
		private static final long serialVersionUID = 1L;

		LinkLoopException(String message) {
			super(message);
		}
	}

	void enter(File dir) throws IOException {
		Path real = dir.toPath().toRealPath();
		int passes = 0;
		for (Path p : open) {
			if (p.equals(real) && ++passes >= MAX_PASSES) {
				throw new LinkLoopException("Recursive links were found: \"" + dir + "\" leads back to \"" + real
						+ "\". Folders that contain links to themselves cannot be encrypted: remove the link and try again.");
			}
		}
		if (open.size() >= MAX_FOLDERS) {
			throw new LinkLoopException("More than " + MAX_FOLDERS + " folders one inside the other (probably recursive links), at \"" + dir + "\"");
		}
		open.push(real);
	}

	void leave() {
		open.pop();
	}
}
