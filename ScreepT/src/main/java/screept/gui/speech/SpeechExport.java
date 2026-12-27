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
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;

import multimedia.conversion.media.BatchConverter;
import multimedia.conversion.media.MediaEngine;
import multimedia.conversion.media.MediaEngine.CancelledException;
import multimedia.conversion.media.MediaEngine.ProgressSink;
import multimedia.conversion.media.MediaEngines;
import multimedia.conversion.media.OutputFormat;

/** Writes a text in a sound file. Long work: never on the event thread. */
final class SpeechExport {

	/** Called from the thread that does the work */
	interface Listener {
		void loadingVoice();

		/** @param done letters read, until = with the sentence being read now */
		void sentence(int index, int count, int done, int until, int total, long soundMillis);

		/** @param fraction from 0 to 1, negative if unknown */
		void converting(double fraction);
	}

	private SpeechExport() {
	}

	/**
	 * The file appears only when it is complete: a cancelled or failed export leaves the old one as it was.
	 *
	 * @return the length of the sound in milliseconds
	 */
	static long run(String text, Locale locale, Reader.Voice voice, int pause, File target, Listener listener, BooleanSupplier cancelled) throws Exception {
		File folder = target.getAbsoluteFile().getParentFile();
		File wav = File.createTempFile(".scpt-", ".wav", folder);
		File converted = null;
		try {
			long millis = speak(text, locale, voice, pause, wav, listener, cancelled);
			File ready = wav;
			String extension = MediaEngines.extensionOf(target);
			if (!extension.equals("wav")) {
				OutputFormat format = new OutputFormat(extension, extension, OutputFormat.Kind.AUDIO);
				MediaEngine engine = BatchConverter.engineFor(wav, format);
				if (engine == null) {
					throw new IOException(extension);
				}
				converted = File.createTempFile(".scpt-", "." + extension, folder);
				listener.converting(0);
				engine.convert(wav, converted, format, new ProgressSink() {
					@Override
					public void progress(double fraction) {
						listener.converting(fraction);
					}

					@Override
					public boolean isCancelled() {
						return cancelled.getAsBoolean();
					}
				});
				ready = converted;
			}
			if (cancelled.getAsBoolean()) {
				throw new CancelledException();
			}
			Files.move(ready.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
			return millis;
		} catch (Exception e) {
			throw cancelled.getAsBoolean() ? new CancelledException() : e;
		} finally {
			SoundSource.delete(wav);
			if (converted != null) {
				SoundSource.delete(converted);
			}
		}
	}

	private static long speak(String text, Locale locale, Reader.Voice voice, int pause, File wav, Listener listener, BooleanSupplier cancelled) throws Exception {
		List<int[]> cuts = SpeechText.split(text, locale, Integer.MAX_VALUE);
		listener.loadingVoice();
		int total = 0;
		for (int[] cut : cuts) {
			total += cut[1] - cut[0];
		}
		try (WavWriter out = new WavWriter(wav)) {
			int done = 0;
			for (int i = 0; i < cuts.size(); i++) {
				if (cancelled.getAsBoolean()) {
					throw new CancelledException();
				}
				int[] cut = cuts.get(i);
				int until = done + cut[1] - cut[0];
				if (i > 0) {
					listener.sentence(i, cuts.size(), done, until, total, out.millis());
					out.silence(text.substring(cuts.get(i - 1)[1], cut[0]).matches("(?s).*\\n\\s*\\n.*") ? pause * 2 : pause);
				}
				out.write(voice.speak(text.substring(cut[0], cut[1])));
				done = until;
				listener.sentence(i + 1, cuts.size(), done, done, total, out.millis());
			}
			return out.millis();
		}
	}
}
