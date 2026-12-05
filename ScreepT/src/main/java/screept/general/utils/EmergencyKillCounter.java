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
package screept.general.utils;

/**
 * Pure decision logic of the emergency kill (Alt+F4 pressed N times in a row): timestamps in, decision out.
 * No native code and no Swing here, so it can be unit tested. Not thread safe on its own: the caller serializes
 * the calls (the keyboard hook thread).
 */
public final class EmergencyKillCounter {

	private final int requiredPresses;
	private final long maxIntervalMs;

	private int presses;
	private long lastPressMs;

	/**
	 * @param requiredPresses consecutive Alt+F4 presses that trigger the kill
	 * @param maxIntervalMs   max pause between two consecutive presses (strictly less than this)
	 */
	public EmergencyKillCounter(int requiredPresses, long maxIntervalMs) {
		this.requiredPresses = requiredPresses;
		this.maxIntervalMs = maxIntervalMs;
	}

	/**
	 * Registers one Alt+F4 key-down.
	 *
	 * @param nowMs             timestamp of the press
	 * @param foregroundIsOurs  true if the foreground window belongs to this process; otherwise the press is ignored and the series is broken
	 * @return true when this press completes the series (the counter restarts from zero)
	 */
	public boolean onAltF4Down(long nowMs, boolean foregroundIsOurs) {
		if (!foregroundIsOurs) {
			reset();
			return false;
		}
		if (presses > 0 && (nowMs - lastPressMs >= maxIntervalMs || nowMs < lastPressMs)) {
			presses = 0;
		}
		presses++;
		lastPressMs = nowMs;
		if (presses >= requiredPresses) {
			reset();
			return true;
		}
		return false;
	}

	public void reset() {
		presses = 0;
		lastPressMs = 0;
	}
}
