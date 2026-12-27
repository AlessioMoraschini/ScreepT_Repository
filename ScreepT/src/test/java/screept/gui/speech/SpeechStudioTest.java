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

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import initializer.configs.impl.om.SpeechOption;
import multimedia.conversion.media.MediaEngine.CancelledException;
import multimedia.conversion.media.MediaEngine.ProgressSink;
import multimedia.conversion.speech.IPluginSpeech;
import multimedia.conversion.speech.SpeechEngine;
import multimedia.conversion.speech.SpeechEngines;
import screept.gui.speech.Transcript.Phrase;
import various.common.light.i18n.I18n;

/** The studio with a fake engine: real sound files, no window and no sound */
public class SpeechStudioTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private final FakeEngine engine = new FakeEngine();

	/** Understands "word" for every sound; can be made to last until it is closed */
	private static final class FakeEngine implements SpeechEngine {
		final List<Integer> lengths = Collections.synchronizedList(new ArrayList<Integer>());
		volatile boolean hold;
		volatile int failAt = -1;
		volatile boolean closed;

		@Override
		public List<String> languages() {
			return Arrays.asList("en", "it");
		}

		@Override
		public String problem(Task task, String language) {
			return null;
		}

		@Override
		public List<Choice> voices(String language) {
			return Arrays.asList(new Choice(language + "-one", "One", "speech.voice_female"));
		}

		@Override
		public List<Choice> models() {
			return Arrays.asList(new Choice("small", "Small", "speech.model_small"), new Choice("base", "Base", "speech.model_base"));
		}

		@Override
		public List<Download> missing(Task task, String choice) {
			return choice.equals("base") ? Arrays.asList(new Download("Base", "MIT", "example.org", 1000)) : Collections.<Download>emptyList();
		}

		@Override
		public void download(List<Download> parts, ProgressSink sink) {
			// nothing to do
		}

		private void work() throws IOException {
			closed = false;
			while (hold) {
				if (closed) {
					throw new IOException("engine stopped");
				}
				try {
					Thread.sleep(5);
				} catch (InterruptedException e) {
					throw new IOException(e);
				}
			}
		}

		@Override
		public Clip speak(String sentence, String voice, float speed, float expression) throws IOException {
			work();
			short[] samples = new short[22050 / 10 * sentence.length() / 5];
			Arrays.fill(samples, (short) 3000);
			return new Clip(samples, 22050);
		}

		@Override
		public String transcribe(float[] samples, String language, String model) throws IOException {
			if (samples.length < RECORDING_RATE / 4) {
				return "";
			}
			lengths.add(samples.length);
			if (lengths.size() == failAt) {
				throw new IOException("broken");
			}
			if (lengths.size() > 1) {
				work();
			}
			return "Word number " + lengths.size() + ". (static)";
		}

		@Override
		public void close() {
			closed = true;
		}

		@Override
		public void setIdleMinutes(int minutes) {
			// nothing to free
		}

		@Override
		public long diskSpace() {
			return 0;
		}

		@Override
		public void deleteDownloads() {
			// nothing to delete
		}
	}

	@Before
	public void open() throws Exception {
		plugin(engine);
	}

	@After
	public void close() throws Exception {
		plugin(null);
	}

	private static void plugin(SpeechEngine engine) throws Exception {
		for (String name : new String[] { "current", "source" }) {
			java.lang.reflect.Field field = SpeechEngines.class.getDeclaredField(name);
			field.setAccessible(true);
			field.set(null, null);
		}
		if (engine != null) {
			SpeechEngines.register((IPluginSpeech) Proxy.newProxyInstance(SpeechStudioTest.class.getClassLoader(), new Class<?>[] { IPluginSpeech.class },
					(proxy, method, args) -> engine));
		}
	}

	/** @param seconds voice, silence, voice... */
	private File wav(String name, int rate, int channels, int bits, double... seconds) throws IOException {
		int frames = 0;
		for (double part : seconds) {
			frames += (int) (part * rate);
		}
		int width = bits / 8;
		byte[] bytes = new byte[frames * channels * width];
		int frame = 0;
		for (int part = 0; part < seconds.length; part++) {
			for (int i = 0; i < (int) (seconds[part] * rate); i++, frame++) {
				int value = part % 2 == 1 ? 0 : (int) (Math.sin(2 * Math.PI * 300 * frame / rate) * (1 << bits - 2));
				for (int c = 0; c < channels * width; c++) {
					bytes[frame * channels * width + c] = (byte) (value >> 8 * (c % width));
				}
			}
		}
		File file = new File(folder.getRoot(), name);
		AudioSystem.write(new AudioInputStream(new ByteArrayInputStream(bytes), new AudioFormat(rate, bits, channels, true, false), frames), AudioFileFormat.Type.WAVE, file);
		return file;
	}

	private static float[] all(SoundSource source) throws IOException {
		float[] result = new float[0];
		for (float[] more = source.next(); more != null; more = source.next()) {
			int length = result.length;
			result = Arrays.copyOf(result, length + more.length);
			System.arraycopy(more, 0, result, length, more.length);
		}
		return result;
	}

	private static float[] resampled(int rate, double frequency) {
		Resampler resampler = new Resampler(rate, 16000);
		float[] sound = new float[rate];
		for (int i = 0; i < sound.length; i++) {
			sound[i] = (float) Math.sin(2 * Math.PI * frequency * i / rate);
		}
		return resampler.convert(sound);
	}

	private static double loudness(float[] sound) {
		return Recording.level(sound, 2000, sound.length - 2000);
	}

	@Test
	public void theVoiceKeepsItsPitchAndHighTonesDoNotBecomeLowOnes() {
		for (int rate : new int[] { 8000, 22050, 44100, 48000, 96000 }) {
			float[] sound = resampled(rate, 1000);
			assertEquals(16000, sound.length, 60);
			assertEquals(0.707, loudness(sound), 0.02);
			for (int i = 4000; i < 4100; i++) {
				assertEquals("rate " + rate, Math.sin(2 * Math.PI * 1000 * i / 16000), sound[i], 0.03);
			}
		}
		assertTrue(loudness(resampled(48000, 12000)) < 0.01);
	}

	@Test
	public void filesOfEveryKindBecomeWhatTheEngineWants() throws Exception {
		for (File file : new File[] { wav("a.wav", 48000, 2, 16, 1, 1), wav("b.wav", 44100, 1, 24, 1, 1), wav("c.wav", 16000, 1, 16, 1, 1) }) {
			try (SoundSource source = SoundSource.open(file, null)) {
				assertEquals(2000, source.totalMillis(), 2);
				float[] sound = all(source);
				assertEquals(file.getName(), 32000, sound.length, 50);
				assertEquals(0.35, Recording.level(sound, 2000, 14000), 0.02);
				assertEquals(0, Recording.level(sound, 18000, 30000), 0.001);
			}
		}
	}

	@Test
	public void aWavWithoutItsLengthIsReadToTheEnd() throws Exception {
		File file = wav("cut.wav", 16000, 1, 16, 2);
		byte[] bytes = Files.readAllBytes(file.toPath());
		Arrays.fill(bytes, 40, 44, (byte) 0xff); // as ffmpeg leaves it when it is interrupted, or over 4 GB
		Files.write(file.toPath(), bytes);
		try (SoundSource source = SoundSource.open(file, null)) {
			assertEquals(2000, source.totalMillis());
			assertEquals(32000, all(source).length);
		}
	}

	private static FileTranscriber.Options how(boolean subtitles) {
		FileTranscriber.Options how = new FileTranscriber.Options();
		how.language = "en";
		how.model = "small";
		how.subtitles = subtitles;
		how.paragraphs = true;
		return how;
	}

	private static final class News implements FileTranscriber.Listener {
		final List<String> added = new ArrayList<String>();
		long last = -1;
		long total;

		@Override
		public void extracting(double fraction) {
			// not looked at
		}

		@Override
		public void loadingModel() {
			// not looked at
		}

		@Override
		public void position(long done, long until, long newTotal) {
			assertTrue("never back", done >= last && until >= done);
			last = done;
			total = newTotal;
		}

		@Override
		public void added(String text) {
			added.add(text);
		}
	}

	@Test
	public void phrasesHaveTheirTimesAndSilencesMakeParagraphs() throws Exception {
		News news = new News();
		Transcript transcript = new Transcript("en", true);
		new FileTranscriber(engine, how(true), news, () -> false).run(wav("talk.wav", 44100, 2, 16, 0, 1.5, 3, 1, 4, 5, 2.5), transcript);
		assertEquals("Word number 1. Word number 2.\n\nWord number 3.", transcript.text());
		String[] lines = transcript.subtitles(42, 2).split("\r\n");
		assertEquals("00:00:01,500 --> 00:00:04,500", lines[1]);
		assertTrue(lines[5], lines[5].matches("00:00:05,[45]00 --> 00:00:09,[56]00"));
		assertTrue(lines[9], lines[9].startsWith("00:00:14,"));
		assertEquals(17000, news.last, 100);
		assertEquals(17000, news.total);
	}

	@Test
	public void aLongRecordingIsReadAPieceAtATime() throws Exception {
		double[] talk = new double[240];
		for (int i = 0; i < talk.length; i++) {
			talk[i] = i % 2 == 0 ? 4 : 1;
		}
		Transcript transcript = new Transcript("en", false);
		new FileTranscriber(engine, how(false), new News(), () -> false).run(wav("long.wav", 16000, 1, 16, talk), transcript);
		for (int length : engine.lengths) {
			assertTrue(length <= 20 * 16000);
		}
		assertTrue(engine.lengths.size() + " pieces", engine.lengths.size() >= 40 && engine.lengths.size() <= 70);
	}

	@Test
	public void silenceSaysNothing() throws Exception {
		Transcript transcript = new Transcript("en", false);
		new FileTranscriber(engine, how(false), new News(), () -> false).run(wav("silence.wav", 16000, 1, 16, 0, 70), transcript);
		assertTrue(transcript.isEmpty());
		assertEquals(0, engine.lengths.size());
	}

	@Test
	public void subtitlesFitTheScreenAndNeverOverlap() {
		Transcript transcript = new Transcript("en", false);
		long[] voice = new long[100];
		for (int i = 0; i < voice.length; i++) {
			voice[i] = 1000 + i * 100 + (i >= 50 ? 3000 : 0); // three seconds of silence in the middle
		}
		transcript.add(new Phrase(1000, 14000, "First you open the window, then you choose the right language for the recording. "
				+ "At the end you save the text, or the subtitles beside the video, and nothing is lost if something goes wrong.", voice));
		String srt = transcript.subtitles(30, 2);
		long before = 0;
		int cues = 0;
		for (String cue : srt.split("\r\n\r\n")) {
			String[] lines = cue.split("\r\n");
			assertTrue(cue, lines.length <= 4);
			for (int i = 2; i < lines.length; i++) {
				assertTrue(lines[i], lines[i].length() <= 30 && !lines[i].isEmpty());
			}
			long start = millis(lines[1].substring(0, 12));
			long end = millis(lines[1].substring(17));
			assertTrue(cue, start >= before && end > start);
			assertFalse("nobody speaks there: " + cue, start > 6000 && start < 9000);
			before = end;
			cues++;
		}
		assertTrue(srt, cues >= 3 && cues <= 6);
		assertEquals(14000, before);
		assertEquals("no word is left alone", Arrays.asList("If something goes wrong, ", "the program says so at once and keeps the work already done."),
				Transcript.cut("If something goes wrong, the program says so at once and keeps the work already done.", 42, 2));
		assertEquals("01:02:03,004", Transcript.time(3_723_004));
		for (String part : Transcript.cut("\u4eca\u5929\u6211\u4eec\u8c08\u8c08\u5982\u4f55\u4f7f\u7528\u8fd9\u4e2a\u7a0b\u5e8f\u3002\u9996\u5148\u6253\u5f00\u7a97\u53e3\uff0c\u7136\u540e\u9009\u62e9\u6b63\u786e\u7684\u8bed\u8a00\u3002", 20, 1)) {
			assertTrue(part, part.length() <= 10);
		}
	}

	private static long millis(String time) {
		String[] parts = time.split("[:,]");
		return ((Long.parseLong(parts[0]) * 60 + Long.parseLong(parts[1])) * 60 + Long.parseLong(parts[2])) * 1000 + Long.parseLong(parts[3]);
	}

	@Test
	public void theClockGoesOnBetweenTheNewsButNeverPastThem() {
		WorkClock clock = new WorkClock(0);
		clock.update(0, 10, 100, 0);
		assertEquals(-1, clock.remaining(1000));
		clock.update(10, 20, 100, 5000);
		assertEquals(0.10, clock.fraction(5000), 0.001);
		assertEquals(0.14, clock.fraction(7000), 0.001);
		assertEquals(45000, clock.remaining(5000), 3000);
		assertEquals("waits for the news", 0.195, clock.fraction(60000), 0.001);
		assertEquals(55000, clock.quiet(60000));
		clock.update(12, 20, 100, 61000);
		assertEquals("never back", 0.195, clock.fraction(61000), 0.001);
		clock.update(12, 20, -1, 61000);
		assertEquals(-1, clock.fraction(61000), 0);
		assertEquals("1:02:03", WorkClock.text(3_723_004));
	}

	private long export(File target, boolean[] cancelled) throws Exception {
		return SpeechExport.run("First one.\n\nSecond one. (((", Locale.ENGLISH, text -> engine.speak(text, "en-one", 1, 1), 100, target, new SpeechExport.Listener() {
			@Override
			public void loadingVoice() {
				// not looked at
			}

			@Override
			public void sentence(int index, int count, int done, int until, int total, long soundMillis) {
				assertEquals(2, count);
				cancelled[0] |= cancelled[1];
			}

			@Override
			public void converting(double fraction) {
				fail("already a WAV");
			}
		}, () -> cancelled[0]);
	}

	@Test
	public void theExportIsAWholeWavOrNothing() throws Exception {
		File target = new File(folder.getRoot(), "voice.wav");
		Files.write(target.toPath(), new byte[] { 1, 2, 3 });
		try {
			export(target, new boolean[] { false, true });
			fail("cancelled");
		} catch (CancelledException e) {
			assertArrayEquals(new byte[] { 1, 2, 3 }, Files.readAllBytes(target.toPath()));
		}
		long millis = export(target, new boolean[2]);
		assertArrayEquals("nothing is left behind", new String[] { "voice.wav" }, folder.getRoot().list());
		try (AudioInputStream sound = AudioSystem.getAudioInputStream(target)) {
			assertEquals(22050, sound.getFormat().getSampleRate(), 0);
			assertEquals(millis, sound.getFrameLength() * 1000 / 22050, 1);
			assertEquals("an empty line is a double pause", 200 + 200 + 220, millis, 25);
		}
	}

	// ------------------------------------------------------------------ the page, as a person would use it

	private static void until(String what, Callable<Boolean> condition) throws Exception {
		for (int i = 0; i < 2000; i++) {
			boolean[] result = new boolean[1];
			SwingUtilities.invokeAndWait(() -> {
				try {
					result[0] = condition.call();
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
			});
			if (result[0]) {
				return;
			}
			Thread.sleep(5);
		}
		throw new AssertionError("Never happened: " + what);
	}

	private AudioToTextPanel page(Boolean replace, List<File> asked, File... files) throws Exception {
		AudioToTextPanel[] page = new AudioToTextPanel[1];
		SwingUtilities.invokeAndWait(() -> {
			page[0] = new AudioToTextPanel(null, new SpeechOption(), title -> {
			}) {
				private static final long serialVersionUID = 1L;

				@Override
				Boolean askReplace(List<File> existing) {
					asked.addAll(existing);
					return replace;
				}

				@Override
				boolean askPlugin() {
					return false;
				}
			};
			page[0].addFiles(Arrays.asList(files));
		});
		return page[0];
	}

	private String read(String name) throws IOException {
		return new String(Files.readAllBytes(new File(folder.getRoot(), name).toPath()), StandardCharsets.UTF_8);
	}

	@Test
	public void aFileThatFailsDoesNotStopTheOthersAndNothingIsOverwrittenWithoutAsking() throws Exception {
		File one = wav("one.wav", 16000, 1, 16, 3);
		File two = wav("two.wav", 16000, 1, 16, 3);
		File three = wav("three.wav", 16000, 1, 16, 3);
		Files.write(new File(folder.getRoot(), "three.srt").toPath(), "mine".getBytes(StandardCharsets.UTF_8));
		engine.failAt = 2;
		List<File> asked = new ArrayList<File>();
		AudioToTextPanel page = page(false, asked, one, two, three);
		SwingUtilities.invokeAndWait(() -> {
			page.saveSubtitles.setSelected(true);
			page.transcribe();
			assertTrue(page.isWorking());
			assertEquals(I18n.t("common.cancel"), page.start.getText());
		});
		until("over", () -> !page.isWorking());
		assertEquals(1, asked.size());
		assertTrue(read("one.srt").contains("Word number 1."));
		assertEquals(I18n.fmt("media.failed", "broken"), page.statusOf(1));
		assertEquals("mine", read("three.srt"));
		assertTrue(read("three (1).srt").contains("Word number 3."));
		assertFalse("the noises are left out", read("one.srt").contains("static"));
		assertEquals("no draft is left", 0, folder.getRoot().list((dir, name) -> name.contains("partial")).length);
	}

	@Test
	public void cancelAnswersAtOnceAndKeepsWhatIsWritten() throws Exception {
		File talk = wav("talk.wav", 16000, 1, 16, 9, 1, 9, 1, 9);
		engine.hold = true;
		AudioToTextPanel page = page(true, new ArrayList<File>(), talk);
		SwingUtilities.invokeAndWait(() -> {
			page.saveText.setSelected(true);
			page.transcribe();
		});
		until("first phrase", () -> page.text.getText().equals("Word number 1."));
		until("second one in progress", () -> engine.lengths.size() == 2);
		assertTrue(page.strip.fraction() > 0.25);
		SwingUtilities.invokeAndWait(page.start::doClick);
		until("stopped", () -> !page.isWorking());
		assertEquals("Word number 1.", page.text.getText());
		assertEquals(I18n.t("speech_studio.cancelled_partial"), page.statusOf(0));
		assertEquals("Word number 1.", read("talk.partial.txt").trim());
		assertFalse(new File(folder.getRoot(), "talk.txt").exists());
	}

	@Test
	public void thePurposeSetsTheRestWithoutAskingForDownloadsThatCanBeAvoided() throws Exception {
		AudioToTextPanel page = page(true, new ArrayList<File>());
		SwingUtilities.invokeAndWait(() -> {
			page.purpose.setSelectedIndex(1);
			assertTrue(page.saveText.isSelected());
			assertEquals("small", page.choice());
			page.purpose.setSelectedIndex(2);
			assertTrue(page.saveSubtitles.isSelected() && !page.saveText.isSelected());
			assertFalse("no file yet", page.start.isEnabled());
		});
	}

	@Test
	public void theTextPageExportsAndCanBeStopped() throws Exception {
		TextToAudioPanel[] made = new TextToAudioPanel[1];
		SpeechOption mine = new SpeechOption();
		SwingUtilities.invokeAndWait(() -> made[0] = new TextToAudioPanel(null, mine, title -> {
		}));
		TextToAudioPanel page = made[0];
		File target = new File(folder.getRoot(), "x.wav");
		engine.hold = true;
		SwingUtilities.invokeAndWait(() -> {
			assertFalse(page.export.isEnabled());
			page.text.setText("One. Two. Three.");
			assertTrue(page.export.isEnabled());
			page.options.speed = 150;
			page.export(target);
		});
		assertEquals("the preferences are not touched", 100, mine.speed);
		Thread.sleep(50);
		SwingUtilities.invokeAndWait(page.export::doClick);
		until("stopped", () -> !page.isWorking());
		assertFalse(target.exists());
		engine.hold = false;
		SwingUtilities.invokeAndWait(() -> page.export(target));
		until("over", () -> !page.isWorking());
		assertTrue(target.length() > 1000);
		assertNotNull(AudioSystem.getAudioFileFormat(target));
	}

	@Test
	public void whoReadsTheTextIsNotMovedByTheNewWords() throws Exception {
		File talk = wav("talk.wav", 16000, 1, 16, 9, 1, 9, 1, 9);
		engine.hold = true;
		AudioToTextPanel page = page(true, new ArrayList<File>(), talk);
		SwingUtilities.invokeAndWait(page::transcribe);
		until("first phrase", () -> engine.lengths.size() == 2 && page.text.getText().equals("Word number 1."));
		SwingUtilities.invokeAndWait(() -> {
			page.textScroll.setSize(200, 30);
			page.textScroll.doLayout();
			page.textScroll.getViewport().doLayout();
			page.text.setSize(200, 900);
			page.textScroll.getVerticalScrollBar().setValues(0, 30, 0, 900);
			page.text.select(0, 4);
		});
		engine.hold = false;
		until("over", () -> !page.isWorking());
		assertEquals("Word number 1. Word number 2. Word number 3.", page.text.getText());
		assertEquals("Word", page.text.getSelectedText());
		assertEquals(0, page.textScroll.getVerticalScrollBar().getValue());
	}

	@Test
	public void aFileWithoutWordsIsNotSaidToBeTranscribed() throws Exception {
		AudioToTextPanel page = page(true, new ArrayList<File>(), wav("silence.wav", 16000, 1, 16, 0, 5));
		SwingUtilities.invokeAndWait(() -> {
			page.saveText.setSelected(true);
			page.transcribe();
		});
		until("over", () -> !page.isWorking());
		assertEquals(I18n.t("speech_studio.no_words"), page.statusOf(0));
		assertEquals(I18n.t("speech_studio.no_words"), page.strip.text());
		assertArrayEquals(new String[] { "silence.wav" }, folder.getRoot().list());
	}

	@Test
	public void listenReadsAllAfterAPasteAndStopsWhenAsked() throws Exception {
		List<Integer> heard = Collections.synchronizedList(new ArrayList<Integer>());
		boolean[] hold = new boolean[1];
		TextToAudioPanel[] made = new TextToAudioPanel[1];
		SwingUtilities.invokeAndWait(() -> made[0] = new TextToAudioPanel(null, new SpeechOption(), title -> {
		}) {
			private static final long serialVersionUID = 1L;

			@Override
			Reader.Output speakers() {
				return new Reader.Output() {
					@Override
					public void play(SpeechEngine.Clip clip, Reader.Signal signal) throws Exception {
						heard.add(clip.samples.length);
						while (hold[0] && !signal.interrupted()) {
							Thread.sleep(2);
						}
					}

					@Override
					public void silence(int millis, Reader.Signal signal) {
						// not waited
					}

					@Override
					public void close(boolean now) {
						// nothing is open
					}
				};
			}
		});
		TextToAudioPanel page = made[0];
		SwingUtilities.invokeAndWait(() -> {
			page.text.replaceSelection("One. Two two. Three three three.");
			page.listen.doClick();
			assertEquals(I18n.t("speech.stop"), page.listen.getText());
			assertFalse(page.export.isEnabled());
		});
		until("read to the end", () -> page.listen.getText().equals(I18n.t("speech_studio.listen")));
		assertEquals("from the first sentence, with the caret at the end", 3, heard.size());
		SwingUtilities.invokeAndWait(() -> assertTrue(page.export.isEnabled() && !page.strip.isWorking()));
		hold[0] = true;
		heard.clear();
		SwingUtilities.invokeAndWait(page.listen::doClick);
		until("being heard", () -> heard.size() == 1);
		SwingUtilities.invokeAndWait(() -> {
			page.listen.doClick();
			assertEquals(I18n.t("speech_studio.listen"), page.listen.getText());
			assertFalse(page.strip.isWorking());
		});
	}

	@Test
	public void oldWindowsTextsAreReadToo() throws Exception {
		File file = folder.newFile("old.txt");
		Files.write(file.toPath(), "perch\u00e9\r\nno".getBytes("windows-1252"));
		assertEquals("perch\u00e9\nno", TextToAudioPanel.read(file));
		Files.write(file.toPath(), "\ufeffperch\u00e9".getBytes(StandardCharsets.UTF_8));
		assertEquals("perch\u00e9", TextToAudioPanel.read(file));
	}
}
