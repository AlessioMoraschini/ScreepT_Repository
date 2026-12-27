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

import java.io.ByteArrayOutputStream;
import java.util.function.IntSupplier;

import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.TargetDataLine;

import multimedia.conversion.speech.SpeechEngine;

/** What the microphone hears, kept in memory only and never written on the disk */
final class Recording {

	/** Called from the thread of the recording */
	interface Listener {
		/** @param level loudness of the last moment, from 0 to 1 */
		void heard(float level, int seconds);

		/** It ended by itself: silence, time over, microphone unplugged */
		void ended();
	}

	static final int RATE = SpeechEngine.RECORDING_RATE;
	static final int MAX_SECONDS = 15 * 60;
	/** Silence after some words that ends a phrase, and the longest phrase: beyond it the preview would fall behind the voice */
	private static final int PAUSE_TENTHS = 7;
	private static final int LONGEST_TENTHS = 120;
	/** Loudness (root mean square) under which there is nothing worth transcribing: the model would invent words */
	static final float SILENCE = 0.006f;

	private final TargetDataLine line;
	private final IntSupplier gain;
	private final int autoStopSeconds;
	private final Listener listener;
	private final ByteArrayOutputStream sound = new ByteArrayOutputStream();
	private volatile boolean running = true;
	private Thread thread;

	/** @param keep false = only the level is of interest (the test of the microphone) */
	static Recording start(TargetDataLine line, IntSupplier gainPercent, int autoStopSeconds, boolean keep, Listener listener) throws LineUnavailableException {
		line.open(AudioDevices.format(RATE));
		line.start();
		Recording recording = new Recording(line, gainPercent, autoStopSeconds, listener);
		recording.thread = new Thread(() -> recording.run(keep), "speech-record");
		recording.thread.setDaemon(true);
		recording.thread.start();
		return recording;
	}

	private Recording(TargetDataLine line, IntSupplier gain, int autoStopSeconds, Listener listener) {
		this.line = line;
		this.gain = gain;
		this.autoStopSeconds = autoStopSeconds;
		this.listener = listener;
	}

	private void run(boolean keep) {
		byte[] buffer = new byte[RATE / 10 * 2]; // a tenth of a second
		int tenths = 0;
		int silentTenths = 0;
		boolean spoken = false;
		boolean byItself = false;
		while (running) {
			int read = line.read(buffer, 0, buffer.length);
			if (!running) {
				break;
			}
			if (read <= 0) {
				byItself = true;
				break;
			}
			float level = amplify(buffer, read, gain.getAsInt());
			if (keep) {
				synchronized (sound) {
					sound.write(buffer, 0, read);
				}
			}
			tenths++;
			listener.heard(level, tenths / 10);
			spoken |= level > SILENCE * 2;
			silentTenths = level > SILENCE * 2 ? 0 : silentTenths + 1;
			if (keep && (tenths >= MAX_SECONDS * 10 || autoStopSeconds > 0 && spoken && silentTenths >= autoStopSeconds * 10)) {
				byItself = true;
				break;
			}
		}
		running = false;
		line.stop();
		line.close();
		if (byItself) {
			listener.ended();
		}
	}

	/** Applies the gain in place and gives the loudness */
	static float amplify(byte[] bytes, int length, int percent) {
		double sum = 0;
		for (int i = 0; i + 1 < length; i += 2) {
			int value = (bytes[i] & 0xff | bytes[i + 1] << 8) * percent / 100;
			value = Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, value));
			bytes[i] = (byte) value;
			bytes[i + 1] = (byte) (value >> 8);
			sum += (double) value * value;
		}
		return length < 2 ? 0 : (float) (Math.sqrt(sum / (length / 2)) / 32768);
	}

	/** The microphone is released; what was heard can still be taken. It may wait a moment: not on the event thread. */
	void finish() {
		running = false;
		try {
			thread.join(2000);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	/** What was heard and not forgotten yet, from -1 to 1 */
	float[] samples() {
		byte[] bytes;
		synchronized (sound) {
			bytes = sound.toByteArray();
		}
		float[] samples = new float[bytes.length / 2];
		for (int i = 0; i < samples.length; i++) {
			samples[i] = (short) (bytes[2 * i] & 0xff | bytes[2 * i + 1] << 8) / 32768f;
		}
		return samples;
	}

	/** Throws away the oldest samples: already written, or silence */
	void forget(int samples) {
		synchronized (sound) {
			byte[] bytes = sound.toByteArray();
			int from = Math.min(bytes.length, samples * 2);
			sound.reset();
			sound.write(bytes, from, bytes.length - from);
		}
	}

	boolean isRunning() {
		return running || thread.isAlive();
	}

	void cancel() {
		running = false;
	}

	/** Where the first phrase ends: at a pause, or where the voice is lowest when there is none for too long. -1 = it is still going on. */
	static int phraseEnd(float[] samples) {
		int tenth = RATE / 10;
		int tenths = Math.min(samples.length / tenth, LONGEST_TENTHS);
		float[] levels = new float[tenths];
		float loudest = 0;
		for (int i = 0; i < tenths; i++) {
			levels[i] = level(samples, i * tenth, (i + 1) * tenth);
			loudest = Math.max(loudest, levels[i]);
		}
		float voice = Math.max(SILENCE * 2, loudest / 10); // in a noisy room the silence is not silent
		boolean spoken = false;
		int silent = 0;
		for (int i = 0; i < tenths; i++) {
			spoken |= levels[i] > voice;
			silent = levels[i] > voice ? 0 : silent + 1;
			if (spoken && silent >= PAUSE_TENTHS) {
				return (i + 1) * tenth;
			}
		}
		if (tenths < LONGEST_TENTHS) {
			return -1;
		}
		int lowest = tenths - 1;
		for (int i = tenths - 1; i >= tenths / 2; i--) {
			lowest = levels[i] < levels[lowest] ? i : lowest;
		}
		return lowest * tenth + tenth / 2;
	}

	/** False when there is nothing worth transcribing */
	static boolean hasVoice(float[] samples) {
		int window = RATE / 5;
		for (int i = 0; i < samples.length; i += window) {
			if (level(samples, i, Math.min(samples.length, i + window)) > SILENCE) {
				return true;
			}
		}
		return false;
	}

	static float level(float[] samples, int from, int to) {
		double sum = 0;
		for (int i = from; i < to; i++) {
			sum += samples[i] * samples[i];
		}
		return to <= from ? 0 : (float) Math.sqrt(sum / (to - from));
	}
}
