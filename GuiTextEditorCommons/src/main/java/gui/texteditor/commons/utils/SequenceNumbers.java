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
package gui.texteditor.commons.utils;

import java.util.Locale;

/** Numbers to insert on several lines (column editor): first number, step, how many lines share a number, base, zero padding */
public final class SequenceNumbers {

	public static final int MAX_COUNT = 200000;

	public final long start;
	public final long step;
	public final int repeat;
	public final int base;
	public final boolean zeroPad;

	/** @param base 2, 8, 10 or 16 (anything else is read as 10) */
	public SequenceNumbers(long start, long step, int repeat, int base, boolean zeroPad) {
		this.start = start;
		this.step = step;
		this.repeat = Math.max(1, repeat);
		this.base = base == 2 || base == 8 || base == 16 ? base : 10;
		this.zeroPad = zeroPad;
	}

	/** The text for each of the "count" lines (same width when zero padding is on) */
	public String[] texts(int count) {
		int total = Math.max(0, Math.min(count, MAX_COUNT));
		String[] digits = new String[total];
		long[] values = new long[total];
		int width = 0;
		for (int i = 0; i < total; i++) {
			values[i] = start + step * (i / repeat);
			digits[i] = Long.toString(Math.abs(values[i]), base).toUpperCase(Locale.ROOT);
			width = Math.max(width, digits[i].length());
		}
		String[] result = new String[total];
		for (int i = 0; i < total; i++) {
			StringBuilder sb = new StringBuilder();
			if (values[i] < 0) {
				sb.append('-');
			}
			if (zeroPad) {
				for (int pad = digits[i].length(); pad < width; pad++) {
					sb.append('0');
				}
			}
			result[i] = sb.append(digits[i]).toString();
		}
		return result;
	}
}
