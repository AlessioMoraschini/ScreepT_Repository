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
package screept.watchdog;

import java.util.ArrayDeque;

/**
 * Pure decision logic of the kill shortcut: F4 pressed N times, with the modifiers held, within a time window.
 * Timestamps in, decision out: no native code and no Swing, so it is unit tested. Not thread safe: one thread calls it.
 */
public final class KillChord {

	private final int required;
	private final long windowMs;
	private final ArrayDeque<Long> presses = new ArrayDeque<Long>();

	/**
	 * @param required presses that trigger the kill
	 * @param windowMs the presses must all fall in this time (strictly less than this, from the first to the last)
	 */
	public KillChord(int required, long windowMs) {
		this.required = required;
		this.windowMs = windowMs;
	}

	/**
	 * Registers one F4 key-down.
	 *
	 * @param nowMs timestamp of the press (monotonic)
	 * @param modifiersDown true if Ctrl, Shift and Alt are held; otherwise the series is broken
	 * @return true when this press completes the series (the counter restarts from zero)
	 */
	public boolean onF4Down(long nowMs, boolean modifiersDown) {
		if (!modifiersDown) {
			reset();
			return false;
		}
		while (!presses.isEmpty() && (nowMs - presses.peekFirst() >= windowMs || nowMs < presses.peekFirst())) {
			presses.pollFirst();
		}
		presses.addLast(nowMs);
		if (presses.size() >= required) {
			reset();
			return true;
		}
		return false;
	}

	public void reset() {
		presses.clear();
	}
}
