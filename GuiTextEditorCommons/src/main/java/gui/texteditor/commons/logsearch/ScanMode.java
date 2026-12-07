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

import various.common.light.i18n.I18n;

/**
 * How much of the machine indexing and searching may use: from a light touch (the PC stays free for other work) to every
 * hardware thread (workstations, many core CPUs such as Threadripper or Xeon). The results are the same in every mode, only the
 * speed and the load change. Saved in the user preferences.
 */
enum ScanMode {
	/** A couple of threads: the rest of the PC does not notice */
	BASE,
	/** Up to half of the threads (at most 8): the classic setting */
	BALANCED,
	/** Three quarters of the threads */
	FAST,
	/** Every hardware thread: as fast as the disk and the memory allow */
	ULTRA;

	static final ScanMode DEFAULT = FAST;
	private static final String KEY = "scanMode";
	private static volatile ScanMode current;

	/** Threads for this mode on a machine with {@code cpus} hardware threads */
	int workers(int cpus) {
		switch (this) {
		case BASE:
			return Math.max(1, Math.min(2, cpus / 4));
		case BALANCED:
			return Math.max(1, Math.max(Math.min(4, cpus - 1), Math.min(8, cpus / 2)));
		case FAST:
			return Math.max(1, Math.min(48, cpus * 3 / 4));
		default:
			return Math.max(1, Math.min(128, cpus));
		}
	}

	String label() {
		return I18n.t("log.mode_" + name().toLowerCase(java.util.Locale.ROOT));
	}

	@Override
	public String toString() {
		return label();
	}

	static ScanMode current() {
		ScanMode mode = current;
		if (mode == null) {
			mode = DEFAULT;
			try {
				mode = valueOf(prefs().get(KEY, DEFAULT.name()));
			} catch (RuntimeException e) {
				// unknown value or preferences not available: the default
			}
			current = mode;
		}
		return mode;
	}

	/** The command line does not read the choice of the window (the registry of the machine): it scans in the default mode */
	static void useDefault() {
		if (current == null)
			current = DEFAULT;
	}

	static void select(ScanMode mode) {
		current = mode;
		try {
			prefs().put(KEY, mode.name());
		} catch (RuntimeException e) {
			// not saved: still used for this session
		}
	}

	private static java.util.prefs.Preferences prefs() {
		return java.util.prefs.Preferences.userRoot().node("screept/logsearch");
	}
}
