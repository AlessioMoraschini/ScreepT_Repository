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
package gui.texteditor.commons.utils;

import java.util.function.BooleanSupplier;

/**
 * A text for java.util.regex that can be stopped: an expression like (a*)*b takes years on one line, and the characters it reads are
 * the only place where it can be interrupted. It ends with {@link Stopped}.
 */
public final class StoppableText implements CharSequence {

	/** Thrown out of the matcher */
	public static final class Stopped extends RuntimeException {
		private static final long serialVersionUID = 1L;

		public Stopped() {
			super("stopped", null, false, false);
		}
	}

	/** Stack for the threads that run expressions: they go one level deeper for every character of a repeated group */
	public static final long REGEX_STACK_BYTES = "32".equals(System.getProperty("sun.arch.data.model")) ? 4L << 20 : 64L << 20;

	/** Characters read between two looks at the stop condition, less one (a power of two less one) */
	public static final int CHECK_MASK = 0x3FFF;

	private final CharSequence text;
	private final BooleanSupplier stop;
	private int reads;

	public StoppableText(CharSequence text, BooleanSupplier stop) {
		this.text = text;
		this.stop = stop;
	}

	/** Stops when the time is over: for the searches on the event thread. The time starts now, for all the matches together */
	public static StoppableText limited(CharSequence text, long millis) {
		long end = System.nanoTime() + millis * 1_000_000L;
		return new StoppableText(text, () -> System.nanoTime() - end > 0);
	}

	@Override
	public char charAt(int index) {
		if ((++reads & CHECK_MASK) == 0 && stop.getAsBoolean()) {
			throw new Stopped();
		}
		return text.charAt(index);
	}

	@Override
	public int length() {
		return text.length();
	}

	@Override
	public CharSequence subSequence(int start, int end) {
		return text.subSequence(start, end);
	}

	@Override
	public String toString() {
		return text.toString();
	}
}
