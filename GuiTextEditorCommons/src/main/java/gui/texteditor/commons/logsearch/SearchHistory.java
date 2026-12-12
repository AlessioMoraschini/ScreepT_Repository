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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.prefs.Preferences;

/** The last searches, newest first, remembered between sessions. A store that cannot be used means no history, never an error */
final class SearchHistory {

	static final int SIZE = 20;
	private static final int MAX_LENGTH = 300;
	private static final String KEY = "history";

	private final Preferences store;

	SearchHistory(Preferences store) {
		this.store = store;
	}

	List<String> list() {
		try {
			String saved = store.get(KEY, "");
			return saved.isEmpty() ? new ArrayList<String>() : new ArrayList<String>(Arrays.asList(saved.split("\n")));
		} catch (RuntimeException e) {
			return new ArrayList<String>();
		}
	}

	void add(String search) {
		if (search == null || search.trim().isEmpty() || search.length() > MAX_LENGTH || search.indexOf('\n') >= 0) {
			return;
		}
		List<String> all = list();
		all.remove(search);
		all.add(0, search);
		save(all.subList(0, Math.min(all.size(), SIZE)));
	}

	void clear() {
		save(new ArrayList<String>());
	}

	private void save(List<String> all) {
		try {
			store.put(KEY, String.join("\n", all));
		} catch (RuntimeException e) {
			// not remembered: it is only a convenience
		}
	}
}
