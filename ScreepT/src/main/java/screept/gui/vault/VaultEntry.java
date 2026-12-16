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
package screept.gui.vault;

import java.util.UUID;

/** One secret of a vault: a login, a note, or a key image */
final class VaultEntry {

	enum Type {
		LOGIN, NOTE, KEY_IMAGE
	}

	String id = UUID.randomUUID().toString();
	Type type = Type.LOGIN;
	String title = "";
	String username = "";
	String password = "";
	String url = "";
	String notes = "";
	/** Name and bytes of the attached file (the key image) */
	String fileName = "";
	byte[] file = new byte[0];
	long modified = System.currentTimeMillis();

	static VaultEntry of(Type type, String title) {
		VaultEntry entry = new VaultEntry();
		entry.type = type;
		entry.title = title;
		return entry;
	}

	boolean matches(String query) {
		String q = query == null ? "" : query.trim().toLowerCase();
		// the password is not searched: a search box is not masked
		return q.isEmpty() || (title + '\n' + username + '\n' + url + '\n' + notes + '\n' + fileName).toLowerCase().contains(q);
	}

	@Override
	public String toString() {
		return (type == Type.KEY_IMAGE ? "▣  " : type == Type.NOTE ? "✎  " : "●  ") + title;
	}
}
