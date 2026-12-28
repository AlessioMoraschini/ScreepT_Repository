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
package screept.gui.hints;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Decides what to suggest and when. Only ids and small counters, kept in the configuration of the user and never sent anywhere.
 * The first time in a section its best hint appears at once; then a few more, close to what is being used. A hint comes by
 * itself at most once in its life, and never for something already used.
 */
final class HintEngine {

	/** The first minutes are the ones in which ScreepT is discovered: short pauses, then long ones */
	static final long FIRST_MINUTES_MS = 5 * 60 * 1000L;
	static final long SHORT_PAUSE_MS = 40 * 1000L;
	static final long PAUSE_MS = 6 * 60 * 1000L;
	/** After a feature was used; the ones of the sections are not counted */
	static final int MAX_PER_SESSION = 6;
	/** Above this the exact number does not matter, and the configuration is not written any more */
	static final int MAX_COUNT = 9;
	/** Before the name of a section already presented, among the hints already seen */
	private static final String SECTION = "@";

	private final List<Hint> hints;
	private final long startedAt;
	private final Map<String, Integer> uses = new LinkedHashMap<String, Integer>();
	private final Set<String> seen = new LinkedHashSet<String>();
	private long lastShownAt;
	private boolean shownBefore;
	private int shownNow;

	HintEngine(List<Hint> hints, long now) {
		this.hints = hints;
		this.startedAt = now;
	}

	/** @return true if the counters changed (to be saved) */
	boolean used(String feature) {
		int count = uses(feature);
		if (count >= MAX_COUNT) {
			return false;
		}
		uses.put(feature, count + 1);
		return true;
	}

	int uses(String feature) {
		Integer count = uses.get(feature);
		return count == null ? 0 : count;
	}

	/** The hint that presents a section the first time the user gets there, null when it was already done or there is nothing new to tell */
	Hint suggestIn(String section) {
		if (!seen.contains(SECTION + section)) {
			for (Hint hint : hints) {
				if (hint.sections.contains(section) && isNew(hint)) {
					return hint;
				}
			}
		}
		return null;
	}

	/** The hint to show after a feature was used, null for none */
	Hint suggestAfter(String feature, long now) {
		long pause = now - startedAt < FIRST_MINUTES_MS ? SHORT_PAUSE_MS : PAUSE_MS;
		if (shownNow >= MAX_PER_SESSION || shownBefore && now - lastShownAt < pause) {
			return null;
		}
		for (Hint hint : hints) {
			if (hint.triggers.contains(feature) && uses(feature) >= hint.after && isNew(hint)) {
				return hint;
			}
		}
		return null;
	}

	/** Never used, never suggested */
	boolean isNew(Hint hint) {
		return uses(hint.id) == 0 && !seen.contains(hint.id);
	}

	/** It was really on screen. @param section the one it presented, null when it came after a feature */
	void shown(Hint hint, String section, long now) {
		seen(hint);
		lastShownAt = now;
		shownBefore = true;
		if (section == null) {
			shownNow++;
		} else {
			seen.add(SECTION + section);
		}
	}

	/** The user got to it with the arrows. @return true if it is the first time (to be saved) */
	boolean seen(Hint hint) {
		return seen.add(hint.id);
	}

	/** What the arrows go through: the given hint, the others of its section, then the rest by importance */
	List<Hint> startingFrom(Hint first, String section) {
		Set<Hint> order = new LinkedHashSet<Hint>();
		order.add(first);
		for (Hint hint : hints) {
			if (hint.sections.contains(section)) {
				order.add(hint);
			}
		}
		order.addAll(hints);
		return new ArrayList<Hint>(order);
	}

	/** Where to start when the user asks for them: the most important one still unknown, else the first */
	int firstUnknown() {
		for (int i = 0; i < hints.size(); i++) {
			if (isNew(hints.get(i))) {
				return i;
			}
		}
		return 0;
	}

	int discovered() {
		int count = 0;
		for (Hint hint : hints) {
			count += uses(hint.id) > 0 ? 1 : 0;
		}
		return count;
	}

	int total() {
		return hints.size();
	}

	// ------------------------------------------------------------------ saved form: "find:3,save:9" and "logsearch,map"

	String usesAsText() {
		StringBuilder out = new StringBuilder();
		for (Map.Entry<String, Integer> e : uses.entrySet()) {
			out.append(out.length() == 0 ? "" : ",").append(e.getKey()).append(':').append(e.getValue());
		}
		return out.toString();
	}

	String seenAsText() {
		return String.join(",", new TreeSet<String>(seen));
	}

	/** What cannot be read is ignored: at worst a hint comes back */
	void load(String savedUses, String savedSeen) {
		for (String pair : split(savedUses)) {
			int colon = pair.lastIndexOf(':');
			if (colon > 0 && pair.substring(colon + 1).matches("\\d{1,3}")) {
				uses.put(pair.substring(0, colon), Math.min(MAX_COUNT, Integer.parseInt(pair.substring(colon + 1))));
			}
		}
		seen.addAll(split(savedSeen));
	}

	private static Set<String> split(String text) {
		Set<String> parts = new HashSet<String>();
		if (text != null) {
			for (String part : text.split(",")) {
				if (!part.trim().isEmpty()) {
					parts.add(part.trim());
				}
			}
		}
		return parts;
	}
}
