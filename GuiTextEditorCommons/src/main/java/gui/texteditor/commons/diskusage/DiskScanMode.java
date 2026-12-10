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
package gui.texteditor.commons.diskusage;

import java.util.Locale;
import java.util.prefs.Preferences;

import various.common.light.i18n.I18n;

/**
 * How much of the machine the disk scan may use. Listing folders mostly waits for the disk, so the fast modes keep more
 * requests in flight than there are cores (SSDs answer many at once). The results are the same in every mode.
 */
public enum DiskScanMode {
	/** Two threads at low priority: the PC does not notice */
	BASE,
	/** Up to half of the threads (at most 8) */
	BALANCED,
	/** One thread per hardware thread */
	FAST,
	/** Two requests per hardware thread: as fast as the disk answers */
	ULTRA;

	static final DiskScanMode DEFAULT = FAST;
	private static final String KEY = "scanMode";
	private static volatile DiskScanMode current;

	/** Threads for this mode on a machine with {@code cpus} hardware threads */
	int threads(int cpus) {
		switch (this) {
		case BASE:
			return Math.max(1, Math.min(2, cpus / 4));
		case BALANCED:
			return Math.max(2, Math.min(8, cpus / 2));
		case FAST:
			return Math.max(2, Math.min(64, cpus));
		default:
			return Math.max(4, Math.min(128, cpus * 2));
		}
	}

	int threads() {
		return threads(Runtime.getRuntime().availableProcessors());
	}

	@Override
	public String toString() {
		return I18n.t("log.mode_" + name().toLowerCase(Locale.ROOT));
	}

	public static DiskScanMode current() {
		DiskScanMode mode = current;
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

	public static void select(DiskScanMode mode) {
		current = mode;
		try {
			prefs().put(KEY, mode.name());
		} catch (RuntimeException e) {
			// not saved: still used for this session
		}
	}

	private static Preferences prefs() {
		return Preferences.userRoot().node("screept/diskusage");
	}
}
