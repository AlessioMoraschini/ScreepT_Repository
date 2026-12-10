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

import java.util.prefs.Preferences;

/**
 * Speed of the scans, in files or bytes per second: the running one, the last one, the average and the top of all the
 * finished ones. Kept in the user preferences, so they survive a restart. Stopped scans are not counted.
 * Every speed is -1 when there is nothing to tell.
 */
final class ScanStats {

	private final Preferences prefs;
	private long start = -1, filesAtStart, bytesAtStart;

	ScanStats() {
		// the tests give their own node: the numbers of the user are not touched
		this(Preferences.userRoot().node(System.getProperty("screept.diskusage.statsNode", "screept/diskusage")));
	}

	ScanStats(Preferences prefs) {
		this.prefs = prefs;
	}

	/** A scan starts with {@code files} and {@code bytes} already counted (from the folders scanned before); ignored if one is running */
	void started(long files, long bytes) {
		if (start < 0) {
			start = System.nanoTime();
			filesAtStart = files;
			bytesAtStart = bytes;
		}
	}

	boolean timing() {
		return start >= 0;
	}

	/** Speed of the running scan */
	long currentSpeed(long files, long bytes, boolean inBytes) {
		long ms = start < 0 ? 0 : (System.nanoTime() - start) / 1_000_000;
		return ms <= 0 ? -1 : perSecond(inBytes ? bytes - bytesAtStart : files - filesAtStart, ms);
	}

	/** The scan ended: measured unless stopped or empty */
	void finished(long files, long bytes, boolean stopped) {
		if (start < 0) {
			return;
		}
		long ms = Math.max(1, (System.nanoTime() - start) / 1_000_000);
		long found = files - filesAtStart, read = Math.max(0, bytes - bytesAtStart);
		start = -1;
		if (stopped || found <= 0) {
			return;
		}
		try {
			prefs.putLong("lastFiles", found);
			prefs.putLong("lastBytes", read);
			prefs.putLong("lastMillis", ms);
			prefs.putLong("totalFiles", prefs.getLong("totalFiles", 0) + found);
			prefs.putLong("totalMillis", prefs.getLong("totalMillis", 0) + ms);
			// bytes have their own time: the scans measured before they were counted do not lower the average
			prefs.putLong("totalBytes", prefs.getLong("totalBytes", 0) + read);
			prefs.putLong("totalBytesMillis", prefs.getLong("totalBytesMillis", 0) + ms);
			prefs.putLong("scans", prefs.getLong("scans", 0) + 1);
			prefs.putLong("topFiles", Math.max(topSpeed(false), perSecond(found, ms)));
			prefs.putLong("topBytes", Math.max(topSpeed(true), perSecond(read, ms)));
		} catch (RuntimeException e) {
			// preferences not available: the numbers are just not kept
		}
	}

	long lastFiles() {
		return prefs.getLong("lastFiles", 0);
	}

	/** -1 for a scan measured before the bytes were counted */
	long lastBytes() {
		return prefs.getLong("lastBytes", -1);
	}

	long lastMillis() {
		return prefs.getLong("lastMillis", 0);
	}

	long lastSpeed(boolean inBytes) {
		long amount = inBytes ? lastBytes() : lastFiles();
		return lastMillis() <= 0 || amount < 0 ? -1 : perSecond(amount, lastMillis());
	}

	long scans() {
		return prefs.getLong("scans", 0);
	}

	long averageSpeed(boolean inBytes) {
		long ms = prefs.getLong(inBytes ? "totalBytesMillis" : "totalMillis", 0);
		return ms <= 0 ? -1 : perSecond(prefs.getLong(inBytes ? "totalBytes" : "totalFiles", 0), ms);
	}

	long topSpeed(boolean inBytes) {
		// before the top was kept, the last scan is the best known
		return prefs.getLong(inBytes ? "topBytes" : "topFiles", lastSpeed(inBytes));
	}

	/** Unit chosen for the speeds: bytes or files per second */
	boolean inBytes() {
		return prefs.getBoolean("speedInBytes", false);
	}

	void setInBytes(boolean inBytes) {
		try {
			prefs.putBoolean("speedInBytes", inBytes);
		} catch (RuntimeException e) {
			// preferences not available: the unit is just not remembered
		}
	}

	private static long perSecond(long amount, long ms) {
		return (long) (amount * 1000.0 / ms);
	}
}
