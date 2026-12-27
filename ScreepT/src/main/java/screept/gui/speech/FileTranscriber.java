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

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.function.BooleanSupplier;

import multimedia.conversion.media.MediaEngine.CancelledException;
import multimedia.conversion.media.MediaEngine.ProgressSink;
import multimedia.conversion.speech.SpeechEngine;

/** Writes down what is said in a file, a phrase at a time. Long work: never on the event thread. */
final class FileTranscriber {

	private static final int RATE = SpeechEngine.RECORDING_RATE;
	private static final int TENTH = RATE / 10;
	/** Half of the one of the microphone: a recording made from far is quiet */
	private static final float VOICE = Recording.SILENCE / 2;

	static final class Options {
		String language;
		String model;
		boolean noises;
		boolean paragraphs;
		/** Words that start a new line, empty = none */
		String newLine = "";
		/** Shorter phrases: their times are more precise */
		boolean subtitles;
	}

	/** Called from the thread that does the work, often: whoever waits must see that it goes on */
	interface Listener {
		/** @param fraction from 0 to 1, negative if unknown */
		void extracting(double fraction);

		void loadingModel();

		/** Milliseconds of the file: understood so far, being understood now, in all (-1 = unknown) */
		void position(long done, long until, long total);

		void added(String text);
	}

	private final SpeechEngine engine;
	private final Options options;
	private final Listener listener;
	private final BooleanSupplier cancelled;

	FileTranscriber(SpeechEngine engine, Options options, Listener listener, BooleanSupplier cancelled) {
		this.engine = engine;
		this.options = options;
		this.listener = listener;
		this.cancelled = cancelled;
	}

	/** @param result filled while the work goes on: what is there when something fails is good */
	void run(File file, Transcript result) throws IOException {
		try {
			transcribe(file, result);
		} catch (IOException | RuntimeException e) {
			if (cancelled.getAsBoolean()) {
				throw new CancelledException(); // the engine was closed to stop at once: it is not a failure
			}
			throw e;
		}
	}

	private void check() throws CancelledException {
		if (cancelled.getAsBoolean()) {
			throw new CancelledException();
		}
	}

	private void transcribe(File file, Transcript result) throws IOException {
		listener.extracting(-1);
		try (SoundSource source = SoundSource.open(file, new ProgressSink() {
			@Override
			public void progress(double fraction) {
				listener.extracting(fraction);
			}

			@Override
			public boolean isCancelled() {
				return cancelled.getAsBoolean();
			}
		})) {
			check();
			listener.loadingModel();
			engine.transcribe(new float[RATE / 5], options.language, options.model);
			int longest = (options.subtitles ? 12 : 20) * RATE;
			int shortest = (options.subtitles ? 2 : 8) * RATE;
			float[] sound = new float[longest + RATE];
			int length = 0;
			long forgotten = 0;
			boolean over = false;
			long total = source.totalMillis();
			while (true) {
				check();
				while (!over && length < longest) {
					float[] more = source.next();
					if (more == null) {
						over = true;
					} else {
						if (length + more.length > sound.length) {
							sound = Arrays.copyOf(sound, length + more.length);
						}
						System.arraycopy(more, 0, sound, length, more.length);
						length += more.length;
					}
				}
				int voice = voiceFrom(sound, length);
				// a silence is skipped, except its last moment: the start of a word may be there
				int skip = voice < 0 ? over ? length : Math.max(0, length - RATE / 2) : Math.max(0, voice - 2) * TENTH;
				if (skip > 0) {
					System.arraycopy(sound, skip, sound, 0, length - skip);
					length -= skip;
					forgotten += skip;
					listener.position(millis(forgotten), millis(forgotten), total);
				}
				if (length == 0 && over) {
					return;
				}
				if (skip > 0 && !over || voice < 0) {
					continue;
				}
				int end = phraseEnd(sound, length, shortest, longest, over);
				listener.position(millis(forgotten), millis(forgotten + end), total);
				phrase(Arrays.copyOf(sound, end), forgotten, result);
				System.arraycopy(sound, end, sound, 0, length - end);
				length -= end;
				forgotten += end;
				listener.position(millis(forgotten), millis(forgotten), total);
			}
		}
	}

	private static long millis(long samples) {
		return samples * 1000 / RATE;
	}

	private void phrase(float[] sound, long before, Transcript result) throws IOException {
		float[] levels = levels(sound, sound.length);
		float limit = limit(levels);
		long[] voiced = new long[levels.length];
		int count = 0;
		for (int i = 0; i < levels.length; i++) {
			if (levels[i] > limit) {
				voiced[count++] = millis(before) + i * 100L;
			}
		}
		if (count < 2) {
			return; // a click is not a word: the model would invent one
		}
		String heard = engine.transcribe(sound, options.language, options.model);
		check();
		if (!options.noises) {
			heard = SpeechText.withoutNoises(heard, false);
		}
		heard = SpeechText.newLines(SpeechText.phrase(heard), options.newLine);
		if (!heard.isEmpty()) {
			listener.added(result.add(new Transcript.Phrase(voiced[0], voiced[count - 1] + 100, heard, Arrays.copyOf(voiced, count))));
		}
	}

	private static float[] levels(float[] sound, int length) {
		float[] levels = new float[(length + TENTH - 1) / TENTH];
		for (int i = 0; i < levels.length; i++) {
			levels[i] = Recording.level(sound, i * TENTH, Math.min(length, (i + 1) * TENTH));
		}
		return levels;
	}

	/** In a noisy recording the silence is not silent */
	private static float limit(float[] levels) {
		float loudest = 0;
		for (float level : levels) {
			loudest = Math.max(loudest, level);
		}
		return Math.max(VOICE, loudest / 12);
	}

	/** First tenth of a second with a voice, -1 when there is none */
	private static int voiceFrom(float[] sound, int length) {
		float[] levels = levels(sound, length);
		for (int i = 0; i < levels.length; i++) {
			if (levels[i] > VOICE) {
				return i;
			}
		}
		return -1;
	}

	/** At the first pause after the shortest length, otherwise at the longest one before the limit: words are cut only when nobody breathes */
	static int phraseEnd(float[] sound, int length, int shortest, int longest, boolean over) {
		int tenths = Math.min(length, longest) / TENTH;
		float[] levels = levels(sound, tenths * TENTH);
		float limit = limit(levels);
		int silent = 0;
		int bestLength = 0;
		int best = -1;
		for (int i = 0; i < tenths; i++) {
			silent = levels[i] > limit ? 0 : silent + 1;
			int middle = i + 1 - silent / 2;
			if (silent >= 5 && middle * TENTH >= shortest) {
				return middle * TENTH;
			}
			if (silent >= Math.max(2, bestLength) && middle * TENTH >= RATE) {
				bestLength = silent;
				best = middle;
			}
		}
		if (over && length <= longest) {
			return length;
		}
		if (best > 0) {
			return best * TENTH;
		}
		int lowest = tenths - 1;
		for (int i = tenths - 1; i >= tenths / 2; i--) {
			lowest = levels[i] < levels[lowest] ? i : lowest;
		}
		return lowest * TENTH + TENTH / 2;
	}
}
