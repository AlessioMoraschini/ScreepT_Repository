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

import java.awt.AWTEvent;
import java.awt.EventQueue;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;

/**
 * The start leaves more garbage than data in memory. It is collected once, and the heap goes back to what is really used. The
 * collection stops everything for about a tenth of a second, so it waits for a moment when nobody is typing or moving the mouse.
 * The same after heavy work (a big file, a search in many): the JVM of Java 8 would keep that memory until it is closed.
 */
public final class IdleMemoryTrim {

	private static final long IDLE_MS = 4000;
	private static final long CHECK_MS = 500;
	/** Always busy for so long: the normal collections do the job */
	private static final long GIVE_UP_MS = 10 * 60 * 1000L;

	/** After the start: how often it looks, how long nobody must have touched ScreepT, and the pause between two collections */
	private static final long WATCH_MS = 15_000;
	static final long REST_MS = 30_000;
	static final long PAUSE_MS = 2 * 60 * 1000L;
	/** Less than this is not worth a collection */
	static final long WORTH_MB = 64;
	/** A collection this long means a lot of living data: it would be felt by who comes back in that moment */
	private static final long TOO_LONG_MS = 700;

	private static final int MAX_COLLECTIONS = 5;

	private static volatile long lastInput;

	private IdleMemoryTrim() {
	}

	/** Waits for the moment and collects: to be called from a background thread */
	public static void runOnce() throws InterruptedException {
		if (EventQueue.isDispatchThread()) {
			throw new IllegalStateException("Not on the EDT: it waits");
		}
		long start = now();
		lastInput = start;
		AWTEventListener listener = event -> lastInput = now();
		Toolkit toolkit = Toolkit.getDefaultToolkit();
		toolkit.addAWTEventListener(listener, AWTEvent.KEY_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK | AWTEvent.MOUSE_WHEEL_EVENT_MASK);
		try {
			while (now() - lastInput < IDLE_MS) {
				if (now() - start > GIVE_UP_MS) {
					return;
				}
				Thread.sleep(CHECK_MS);
			}
		} finally {
			toolkit.removeAWTEventListener(listener);
		}
		collect();
	}

	/** Never returns: to be called from a daemon thread, after {@link #runOnce} */
	public static void keepLow(java.util.function.BooleanSupplier minimized) throws InterruptedException {
		lastInput = now();
		Toolkit.getDefaultToolkit().addAWTEventListener(event -> lastInput = now(),
				AWTEvent.KEY_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK | AWTEvent.MOUSE_WHEEL_EVENT_MASK);
		long lowestMb = committedMb();
		long lastRun = now();
		while (true) {
			Thread.sleep(WATCH_MS);
			long committed = committedMb();
			if (isWorth(committed, lowestMb, now() - lastInput, now() - lastRun, minimized.getAsBoolean())) {
				long start = now();
				collect();
				lastRun = now();
				lowestMb = committedMb(); // what is really needed now: it is not tried again until it grows
				if (lastRun - start > TOO_LONG_MS) {
					lowestMb += lowestMb / 2;
				}
			} else {
				lowestMb = Math.min(lowestMb, committed);
			}
		}
	}

	/** The serial collector of Java 8 gives the memory back a little more at each collection (measured: 497, 457, 312, 96 MB) */
	private static void collect() {
		long start = now();
		for (int i = 0; i < MAX_COLLECTIONS && now() - start < TOO_LONG_MS; i++) {
			System.gc();
			if (committedMb() - usedMb() < WORTH_MB) {
				return;
			}
		}
	}

	private static long usedMb() {
		return (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) >> 20;
	}

	/** The heap grew since the last time, and nobody is using ScreepT */
	static boolean isWorth(long committedMb, long lowestMb, long idleMs, long sinceLastMs, boolean minimized) {
		return committedMb - lowestMb >= WORTH_MB && sinceLastMs >= PAUSE_MS && (minimized || idleMs >= REST_MS);
	}

	private static long committedMb() {
		return Runtime.getRuntime().totalMemory() >> 20;
	}

	private static long now() {
		return System.nanoTime() / 1_000_000;
	}
}
