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

import java.util.ArrayList;
import java.util.List;

/** What did not match when opening files that were encrypted as a set (a folder file by file, or a zip of files). */
public final class FolderReport {
	/** Files the set had when it was made and that are not here any more. */
	public int missing;
	/** Files found under another name or place: they were restored under the original one. */
	public int renamed;
	/** Files that do not belong to the set they were found in. */
	public int foreign;
	/** Names of what was left out of the result: files that are not encrypted, pictures where nothing hidden was found. */
	public final List<String> skipped = new ArrayList<String>();

	/** True if what was decrypted is the folder as it was encrypted; {@link #skipped} is told on its own. */
	public boolean clean() {
		return missing == 0 && renamed == 0 && foreign == 0;
	}

	void skip(String path) {
		String name = path.substring(path.lastIndexOf('/') + 1);
		if (!name.equalsIgnoreCase("desktop.ini") && !name.equalsIgnoreCase("Thumbs.db") && !name.equals(".DS_Store")) {
			skipped.add(path); // the files that the system adds by itself are not worth a warning
		}
	}

	public void add(FolderReport other) {
		missing += other.missing;
		renamed += other.renamed;
		foreign += other.foreign;
		skipped.addAll(other.skipped);
	}
}
