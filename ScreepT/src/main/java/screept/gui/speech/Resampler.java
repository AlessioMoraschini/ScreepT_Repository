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

import java.util.Arrays;

/** Changes the sample rate, a block at a time, without the false low tones that skipping samples would add to the voice */
final class Resampler {

	/** Zero crossings of the filter on each side */
	private static final int WIDTH = 12;
	private static final int MAX_PHASES = 1000;

	private final int from;
	private final int to;
	private final int half;
	private final float[][] filters;
	/** The samples still needed; the first one is number {@link #first} of the sound */
	private float[] pending;
	private int length;
	private long first;
	private long written;
	private boolean ended;

	Resampler(int from, int to) {
		this.from = from;
		this.to = to;
		double cut = Math.min(1, (double) to / from) * 0.95;
		half = (int) Math.ceil(WIDTH / cut);
		int phases = Math.min(MAX_PHASES, to / gcd(from, to));
		filters = new float[phases][2 * half];
		for (int phase = 0; phase < phases; phase++) {
			double sum = 0;
			for (int i = 0; i < 2 * half; i++) {
				double x = i - half + 1 - (double) phase / phases;
				double window = 0.5 + 0.5 * Math.cos(Math.PI * Math.max(-1, Math.min(1, x / half)));
				double value = x == 0 ? 1 : Math.sin(Math.PI * x * cut) / (Math.PI * x * cut);
				filters[phase][i] = (float) (value * window);
				sum += filters[phase][i];
			}
			for (int i = 0; i < 2 * half; i++) {
				filters[phase][i] /= sum;
			}
		}
		pending = new float[2 * half];
		length = half - 1; // silence before the start
		first = -(half - 1);
	}

	private static int gcd(int a, int b) {
		return b == 0 ? a : gcd(b, a % b);
	}

	float[] convert(float[] block) {
		if (from == to) {
			return block;
		}
		if (length + block.length > pending.length) {
			pending = Arrays.copyOf(pending, length + block.length);
		}
		System.arraycopy(block, 0, pending, length, block.length);
		length += block.length;
		float[] result = new float[(int) ((long) length * to / from) + 2];
		int count = 0;
		while (true) {
			long position = written * from;
			long base = position / to;
			int start = (int) (base - half + 1 - first);
			if (start + 2 * half > length) {
				// what no sample will need any more is thrown away
				int old = Math.max(0, Math.min(start, length));
				System.arraycopy(pending, old, pending, 0, length - old);
				length -= old;
				first += old;
				return Arrays.copyOf(result, count);
			}
			float[] filter = filters[(int) (position % to * filters.length / to)];
			float sum = 0;
			for (int i = 0; i < filter.length; i++) {
				sum += pending[start + i] * filter[i];
			}
			result[count++] = sum;
			written++;
		}
	}

	/** The last samples, then null */
	float[] end() {
		if (ended || from == to) {
			return null;
		}
		ended = true;
		return convert(new float[half]);
	}
}
