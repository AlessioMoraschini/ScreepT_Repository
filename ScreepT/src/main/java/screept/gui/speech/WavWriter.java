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

import java.io.BufferedOutputStream;
import java.io.Closeable;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;

import multimedia.conversion.speech.SpeechEngine.Clip;

/** A mono WAV written while it is being made: only at the end its length is known */
final class WavWriter implements Closeable {

	private static final int HEADER = 44;

	private final File file;
	private final OutputStream out;
	private int rate;
	private long samples;

	WavWriter(File file) throws IOException {
		this.file = file;
		out = new BufferedOutputStream(new FileOutputStream(file), 1 << 16);
		out.write(new byte[HEADER]);
	}

	void write(Clip clip) throws IOException {
		if (clip.samples.length == 0) {
			return; // nothing to say: its rate means nothing
		}
		if (rate == 0) {
			rate = clip.rate;
		} else if (rate != clip.rate) {
			throw new IOException(rate + " / " + clip.rate + " Hz");
		}
		byte[] bytes = Speakers.scaled(clip.samples, 0, clip.samples.length, 100);
		out.write(bytes);
		samples += clip.samples.length;
	}

	void silence(int millis) throws IOException {
		if (rate > 0) {
			int count = (int) ((long) rate * millis / 1000);
			out.write(new byte[count * 2]);
			samples += count;
		}
	}

	long millis() {
		return rate == 0 ? 0 : samples * 1000 / rate;
	}

	@Override
	public void close() throws IOException {
		out.close();
		try (RandomAccessFile header = new RandomAccessFile(file, "rw")) {
			int usedRate = rate == 0 ? 22050 : rate;
			header.writeBytes("RIFF");
			header.writeInt(Integer.reverseBytes((int) (HEADER - 8 + samples * 2)));
			header.writeBytes("WAVEfmt ");
			header.writeInt(Integer.reverseBytes(16));
			header.writeInt(Integer.reverseBytes(1 | 1 << 16)); // PCM, mono
			header.writeInt(Integer.reverseBytes(usedRate));
			header.writeInt(Integer.reverseBytes(usedRate * 2));
			header.writeInt(Integer.reverseBytes(2 | 16 << 16)); // bytes of a sample, bits
			header.writeBytes("data");
			header.writeInt(Integer.reverseBytes((int) (samples * 2)));
		}
	}
}
