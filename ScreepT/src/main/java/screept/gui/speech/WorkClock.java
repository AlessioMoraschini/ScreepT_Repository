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
package screept.gui.speech;

/** How far a long work is and how long it still takes, between one news and the next too. Times in milliseconds. */
final class WorkClock {

	/** Before this the speed is a guess */
	private static final long ENOUGH = 4000;

	private final long started;
	private double done;
	private double until;
	private double total = -1;
	private long told;
	/** Work already there when the clock started counting the speed */
	private double shown;

	WorkClock(long now) {
		started = now;
		told = now;
	}

	/** @param nowDone in any unit; until = where the piece in progress ends; newTotal = -1 when unknown */
	void update(double nowDone, double nowUntil, double newTotal, long now) {
		if (nowDone != done || newTotal != total) {
			told = now;
		}
		done = nowDone;
		until = Math.max(nowDone, nowUntil);
		total = newTotal;
	}

	private double speed(long now) {
		long time = told - started;
		return time <= 0 ? 0 : done / time;
	}

	/** Between two news it moves at the speed measured so far, never past the piece in progress and never back; -1 = unknown */
	double fraction(long now) {
		if (total <= 0) {
			return -1;
		}
		double guess = Math.min(done + (now - told) * speed(now), done + (until - done) * 0.95);
		shown = Math.max(shown, Math.min(total, guess));
		return shown / total;
	}

	/** -1 = too early to say */
	long remaining(long now) {
		if (total <= 0 || done <= 0 || told - started < ENOUGH) {
			return -1;
		}
		return Math.max(0, (long) ((total - fraction(now) * total) / speed(now)));
	}

	/** Since something changed */
	long quiet(long now) {
		return now - told;
	}

	/** 0:07, 12:30, 1:02:03 */
	static String text(long millis) {
		long seconds = Math.max(0, millis) / 1000;
		return seconds >= 3600 ? String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60) : String.format("%d:%02d", seconds / 60, seconds % 60);
	}
}
