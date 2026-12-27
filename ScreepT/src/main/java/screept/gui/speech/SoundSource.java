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

import java.io.BufferedInputStream;
import java.io.Closeable;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;

import multimedia.conversion.media.MediaEngine;
import multimedia.conversion.media.MediaEngine.ProgressSink;
import multimedia.conversion.media.MediaEngines;
import multimedia.conversion.media.OutputFormat;
import multimedia.conversion.media.jvm.JvmAudioEngine;
import multimedia.conversion.speech.SpeechEngine;

/** The sound of a file as the speech engine wants it, a piece at a time: a recording of hours never has to fit in the memory */
final class SoundSource implements Closeable {

	private static final OutputFormat WAV = new OutputFormat("wav", "WAV", OutputFormat.Kind.AUDIO);
	private static final int BLOCK = 8192;

	private final InputStream in;
	private final int channels;
	private final long totalMillis;
	private final Resampler resampler;
	private final byte[] bytes;
	private File temporary;

	/** True when a file with this name can be listened to, now or once ffmpeg is installed */
	static boolean canOpen(File file) {
		MediaEngine engine = MediaEngines.forFile(file);
		return engine != null && !"jvm-midi".equals(engine.id()) && engine.outputsFor(file).contains(WAV);
	}

	/** @param sink told about the extraction of the sound, that only the formats unknown to Java need */
	static SoundSource open(File file, ProgressSink sink) throws IOException {
		if (new JvmAudioEngine().extensions().contains(MediaEngines.extensionOf(file))) {
			try {
				return ofWav(file);
			} catch (NotPlainWavException e) {
				AudioInputStream pcm;
				try {
					pcm = JvmAudioEngine.openPcm(file);
				} catch (IOException unknown) {
					return extracted(file, sink);
				}
				AudioFormat format = pcm.getFormat();
				long frames = pcm.getFrameLength();
				return new SoundSource(pcm, format.getChannels(), (int) format.getSampleRate(), frames);
			}
		}
		return extracted(file, sink);
	}

	private static SoundSource extracted(File file, ProgressSink sink) throws IOException {
		MediaEngine engine = MediaEngines.forFile(file);
		if (engine == null || !engine.outputsFor(file).contains(WAV)) {
			throw new IOException(file.getName());
		}
		File temporary = File.createTempFile("scpt-speech-", ".wav");
		temporary.deleteOnExit();
		try {
			engine.convert(file, temporary, WAV, sink);
			SoundSource source = ofWav(temporary);
			source.temporary = temporary;
			return source;
		} catch (IOException | RuntimeException e) {
			delete(temporary);
			throw e;
		}
	}

	/** Windows keeps a file locked until the program that was writing it, just stopped, is really over */
	static void delete(File temporary) {
		for (int i = 0; i < 30; i++) {
			try {
				Files.deleteIfExists(temporary.toPath());
				return;
			} catch (IOException stillInUse) {
				try {
					Thread.sleep(100);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					break;
				}
			}
		}
		temporary.deleteOnExit();
	}

	private static final class NotPlainWavException extends IOException {
		private static final long serialVersionUID = 1L;
	}

	/** Read here and not by Java, that takes the size of a long file for a negative number */
	private static SoundSource ofWav(File file) throws IOException {
		DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(file), 1 << 16));
		boolean opened = false;
		try {
			if (in.readInt() != 0x52494646 || skip(in, 4) || in.readInt() != 0x57415645) { // RIFF, WAVE
				throw new NotPlainWavException();
			}
			long position = 12;
			int channels = 0;
			int rate = 0;
			while (true) {
				int id = in.readInt();
				long size = Integer.reverseBytes(in.readInt()) & 0xffffffffL;
				position += 8;
				if (id == 0x666d7420 && size >= 16) { // fmt
					byte[] format = new byte[(int) Math.min(size, 64)];
					in.readFully(format);
					skip(in, size - format.length + (size & 1));
					int kind = format[0] & 0xff | (format[1] & 0xff) << 8;
					if (kind == 0xfffe && format.length > 25) {
						kind = format[24] & 0xff | (format[25] & 0xff) << 8;
					}
					channels = format[2] & 0xff | (format[3] & 0xff) << 8;
					rate = format[4] & 0xff | (format[5] & 0xff) << 8 | (format[6] & 0xff) << 16;
					if (kind != 1 || format[14] != 16 || channels == 0 || rate == 0) {
						throw new NotPlainWavException();
					}
				} else if (id == 0x64617461) { // data
					if (channels == 0) {
						throw new NotPlainWavException();
					}
					long left = file.length() - position;
					// over 4 GB, or interrupted while it was written, the size is wrong: all the rest is sound
					boolean sizeIsRight = size > 0 && size <= left && left < 0xffffffffL;
					long length = sizeIsRight ? size : left;
					SoundSource source = new SoundSource(new Limited(in, length), channels, rate, length / (2L * channels));
					opened = true;
					return source;
				} else {
					skip(in, size + (size & 1));
				}
				position += size + (size & 1);
			}
		} catch (EOFException e) {
			throw new NotPlainWavException();
		} finally {
			if (!opened) {
				in.close();
			}
		}
	}

	/** Always false, to be used in a chain of checks */
	private static boolean skip(DataInputStream in, long count) throws IOException {
		while (count > 0) {
			long skipped = in.skip(count);
			if (skipped <= 0) {
				in.readByte();
				skipped = 1;
			}
			count -= skipped;
		}
		return false;
	}

	/** Only the first bytes of a stream: after the sound a file can hold titles and pictures */
	private static final class Limited extends InputStream {
		private final InputStream in;
		private long left;

		Limited(InputStream in, long length) {
			this.in = in;
			this.left = length;
		}

		@Override
		public int read() throws IOException {
			int value = left <= 0 ? -1 : in.read();
			left -= value < 0 ? 0 : 1;
			return value;
		}

		@Override
		public int read(byte[] buffer, int offset, int length) throws IOException {
			if (left <= 0) {
				return -1;
			}
			int read = in.read(buffer, offset, (int) Math.min(length, left));
			left -= Math.max(0, read);
			return read;
		}

		@Override
		public void close() throws IOException {
			in.close();
		}
	}

	private SoundSource(InputStream in, int channels, int rate, long frames) {
		this.in = in;
		this.channels = channels;
		this.totalMillis = frames > 0 ? frames * 1000 / rate : -1;
		this.resampler = new Resampler(rate, SpeechEngine.RECORDING_RATE);
		this.bytes = new byte[BLOCK * 2 * channels];
	}

	/** -1 when the file does not say it */
	long totalMillis() {
		return totalMillis;
	}

	/** The next samples, mono, from -1 to 1; null at the end */
	float[] next() throws IOException {
		int length = 0;
		while (length < bytes.length) {
			int read = in.read(bytes, length, bytes.length - length);
			if (read < 0) {
				break;
			}
			length += read;
		}
		int frames = length / (2 * channels);
		if (frames == 0) {
			return resampler.end();
		}
		float[] mono = new float[frames];
		for (int i = 0, b = 0; i < frames; i++) {
			int sum = 0;
			for (int c = 0; c < channels; c++, b += 2) {
				sum += (short) (bytes[b] & 0xff | bytes[b + 1] << 8);
			}
			mono[i] = sum / (32768f * channels);
		}
		return resampler.convert(mono);
	}

	@Override
	public void close() throws IOException {
		try {
			in.close();
		} finally {
			if (temporary != null) {
				delete(temporary);
			}
		}
	}
}
