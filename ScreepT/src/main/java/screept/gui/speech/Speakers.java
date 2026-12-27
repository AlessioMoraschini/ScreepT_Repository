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

import java.util.function.IntSupplier;

import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;

import multimedia.conversion.speech.SpeechEngine.Clip;

/** The real output of the reader. The volume is applied here, so it can change while a sentence is heard. */
final class Speakers implements Reader.Output {

	private static final int STEP_MILLIS = 30;

	private final String device;
	private final IntSupplier volume;
	private SourceDataLine line;
	private int rate;

	Speakers(String device, IntSupplier volumePercent) {
		this.device = device;
		this.volume = volumePercent;
	}

	private void open(int wantedRate) throws LineUnavailableException {
		if (line != null && rate == wantedRate) {
			return;
		}
		close(false);
		SourceDataLine opened = AudioDevices.output(device, wantedRate);
		opened.open(AudioDevices.format(wantedRate), wantedRate * 2 / 5); // a fifth of a second: pause and stop answer at once
		opened.start();
		line = opened;
		rate = wantedRate;
	}

	@Override
	public void play(Clip clip, Reader.Signal signal) throws Exception {
		open(clip.rate);
		int step = rate * STEP_MILLIS / 1000;
		for (int from = 0; from < clip.samples.length; from += step) {
			if (!waitWhilePaused(signal)) {
				line.flush();
				return;
			}
			int count = Math.min(step, clip.samples.length - from);
			byte[] bytes = scaled(clip.samples, from, count, volume.getAsInt());
			line.write(bytes, 0, bytes.length);
		}
	}

	@Override
	public void silence(int millis, Reader.Signal signal) throws Exception {
		play(new Clip(new short[rate / 1000 * millis], rate), signal);
	}

	/** False when the clip has to be left */
	private boolean waitWhilePaused(Reader.Signal signal) throws InterruptedException {
		if (signal.paused() && !signal.interrupted()) {
			line.stop();
			while (signal.paused() && !signal.interrupted()) {
				Thread.sleep(STEP_MILLIS);
			}
			if (signal.interrupted()) {
				line.flush();
			}
			line.start();
		}
		return !signal.interrupted();
	}

	/** Little endian, 16 bit; over 100% the peaks are cut instead of turning around */
	static byte[] scaled(short[] samples, int from, int count, int percent) {
		byte[] bytes = new byte[count * 2];
		for (int i = 0; i < count; i++) {
			int value = Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, samples[from + i] * percent / 100));
			bytes[2 * i] = (byte) value;
			bytes[2 * i + 1] = (byte) (value >> 8);
		}
		return bytes;
	}

	@Override
	public void close(boolean now) {
		if (line != null) {
			if (now) {
				line.flush();
			} else {
				line.drain();
			}
			line.close();
			line = null;
		}
	}
}
