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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;

import javax.sound.sampled.TargetDataLine;
import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.fife.ui.rtextarea.RTextArea;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import initializer.configs.impl.INItializer;
import multimedia.conversion.media.MediaEngine.ProgressSink;
import multimedia.conversion.speech.IPluginSpeech;
import multimedia.conversion.speech.SpeechEngine;
import multimedia.conversion.speech.SpeechEngines;
import various.common.light.i18n.I18n;

/** The bar used as a person would, with a fake engine, fake speakers and a fake microphone: no window, no sound */
public class SpeechBarTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private final FakeEngine engine = new FakeEngine();
	private final List<String> heard = Collections.synchronizedList(new ArrayList<String>());
	private volatile boolean hold;
	private volatile byte loud = 40;
	private RTextArea text;
	private SpeechBar bar;
	private INItializer config;

	/** Remembers what it was asked; the parts are missing until they are downloaded */
	private static final class FakeEngine implements SpeechEngine {
		volatile boolean downloaded;
		volatile String transcription = "ciao mondo";
		volatile String lastVoice;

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
			return Arrays.asList(new Choice(language + "-one", "One", "speech.voice_female"), new Choice(language + "-two", "Two", "speech.voice_male"));
		}

		@Override
		public List<Choice> models() {
			return Arrays.asList(new Choice("small", "Small", "speech.model_small"));
		}

		@Override
		public List<Download> missing(Task task, String choice) {
			return downloaded ? Collections.<Download>emptyList() : Arrays.asList(new Download("Voice", "CC0", "example.org", 60_000_000));
		}

		@Override
		public void download(List<Download> parts, ProgressSink sink) {
			sink.progress(1);
			downloaded = true;
		}

		@Override
		public Clip speak(String sentence, String voice, float speed, float expression) {
			lastVoice = voice;
			return new Clip(new short[] { (short) sentence.length() }, 16000);
		}

		@Override
		public String transcribe(float[] samples, String language, String model) {
			return samples.length < RECORDING_RATE ? "" : transcription;
		}

		@Override
		public void close() {
			// nothing to free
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
			downloaded = false;
		}
	}

	private static void engine(SpeechEngine engine) throws Exception {
		java.lang.reflect.Field current = SpeechEngines.class.getDeclaredField("current");
		current.setAccessible(true);
		current.set(null, null);
		if (engine != null) {
			SpeechEngines.register((IPluginSpeech) Proxy.newProxyInstance(SpeechBarTest.class.getClassLoader(), new Class<?>[] { IPluginSpeech.class },
					(proxy, method, args) -> engine));
		}
	}

	@Before
	public void open() throws Exception {
		engine(engine);
		config = new INItializer(new org.ini4j.Wini(folder.newFile("test.ini")));
		config.getSpeechOpt().language = "it";
		SwingUtilities.invokeAndWait(() -> {
			text = new RTextArea("Prima frase. Seconda frase. Terza frase.");
			text.setCaretPosition(0);
			bar = new SpeechBar(config, null, false) {
				private static final long serialVersionUID = 1L;

				@Override
				Reader.Output speakers() {
					return new Reader.Output() {
						@Override
						public void play(SpeechEngine.Clip clip, Reader.Signal signal) throws Exception {
							heard.add(String.valueOf(clip.samples[0]));
							while ((hold || signal.paused()) && !signal.interrupted()) {
								Thread.sleep(2);
							}
						}

						@Override
						public void silence(int millis, Reader.Signal signal) {
							// not needed here
						}

						@Override
						public void close(boolean now) {
							// nothing is open
						}
					};
				}

				@Override
				TargetDataLine microphone() {
					return fakeMicrophone();
				}
			};
			JPanel panel = new JPanel();
			panel.add(text);
			panel.add(bar);
			panel.addNotify(); // what a window does, without a window
		});
	}

	/** Ten times faster than time passes */
	private TargetDataLine fakeMicrophone() {
		return (TargetDataLine) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] { TargetDataLine.class }, (proxy, method, args) -> {
			if (method.getName().equals("read")) {
				Thread.sleep(10);
				Arrays.fill((byte[]) args[0], loud);
				return args[2];
			}
			return method.getReturnType() == boolean.class ? (Object) false : method.getReturnType() == int.class ? (Object) 0 : null;
		});
	}

	@After
	public void close() throws Exception {
		SwingUtilities.invokeAndWait(bar::close);
		engine(null);
	}

	private static void until(String what, Callable<Boolean> condition) throws Exception {
		for (int i = 0; i < 1000; i++) {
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

	private static AbstractButton button(Container in, String textOrTip) {
		for (Component part : in.getComponents()) {
			if (part instanceof AbstractButton && (textOrTip.equals(((AbstractButton) part).getText()) || textOrTip.equals(((AbstractButton) part).getToolTipText()))) {
				return (AbstractButton) part;
			}
			AbstractButton inside = part instanceof Container ? button((Container) part, textOrTip) : null;
			if (inside != null) {
				return inside;
			}
		}
		return null;
	}

	private void press(String id) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			AbstractButton button = button(bar, I18n.t(id));
			assertNotNull("no button " + id, button);
			button.doClick(0);
		});
	}

	private String message() {
		for (Component part : bar.getComponents()) {
			if (part instanceof JLabel) {
				return ((JLabel) part).getText();
			}
		}
		return "";
	}

	private void toggleReading() throws Exception {
		SwingUtilities.invokeAndWait(() -> bar.toggleReading(text));
	}

	private void toggleDictation() throws Exception {
		SwingUtilities.invokeAndWait(() -> bar.toggleDictation(text));
	}

	@Test
	public void theFirstTimeItAsksBeforeDownloadingThenReads() throws Exception {
		toggleReading();
		assertTrue(bar.isVisible());
		assertTrue(message(), message().contains("57"));
		assertFalse("nothing is downloaded without a yes", engine.downloaded);
		hold = true;
		press("speech.download");
		until("reading", () -> heard.size() == 1);
		until("first sentence highlighted", () -> text.getHighlighter().getHighlights().length > 0 && text.getHighlighter().getHighlights()[0].getEndOffset() == 12);
		press("speech.next");
		until("second sentence", () -> message().equals(I18n.fmt("speech.position", 2, 3)) && heard.size() == 2);
		press("speech.pause");
		until("paused", () -> button(bar, I18n.t("speech.resume")) != null);
		press("speech.resume");
		hold = false;
		until("closed at the end", () -> !bar.isVisible());
		assertEquals(Arrays.asList("12", "14", "12"), heard);
		assertEquals("no highlight is left", 0, text.getHighlighter().getHighlights().length);
	}

	@Test
	public void readsOnlyTheSelectionAndStopsWithTheSameKey() throws Exception {
		engine.downloaded = true;
		config.getSpeechOpt().setVoice("it", "it-two");
		hold = true;
		SwingUtilities.invokeAndWait(() -> text.select(13, 27));
		toggleReading();
		until("reading", () -> heard.size() == 1);
		assertEquals("14", heard.get(0));
		assertEquals("it-two", engine.lastVoice);
		toggleReading();
		assertFalse(bar.isVisible());
		assertFalse(bar.isReading());
	}

	@Test
	public void dictationIsShownWhileSpeakingAndWrittenAtThePause() throws Exception {
		engine.downloaded = true;
		SwingUtilities.invokeAndWait(() -> text.setCaretPosition(12));
		toggleDictation();
		until("shown before it is written", () -> message().equals("ciao mondo") && text.getText().equals("Prima frase. Seconda frase. Terza frase."));
		loud = 0;
		until("written", () -> text.getText().equals("Prima frase. ciao mondo Seconda frase. Terza frase."));
		assertTrue("it goes on listening", bar.isDictating());
		toggleDictation();
		until("closed", () -> !bar.isVisible());
		SwingUtilities.invokeAndWait(text::undoLastAction);
		assertEquals("Prima frase. Seconda frase. Terza frase.", text.getText());
	}

	@Test
	public void theLastWordsAreWrittenWhenItIsClosed() throws Exception {
		engine.downloaded = true;
		toggleDictation();
		until("understood", () -> message().equals("ciao mondo"));
		press("speech.done");
		until("closed", () -> !bar.isVisible());
		assertTrue(text.getText(), text.getText().startsWith("ciao mondo "));
	}

	@Test
	public void aWordStartsANewLine() throws Exception {
		engine.downloaded = true;
		engine.transcription = "Ciao, a capo, mondo.";
		toggleDictation();
		until("shown", () -> message().equals("Ciao \u21b5 mondo."));
		press("speech.done");
		until("closed", () -> !bar.isVisible());
		assertTrue(text.getText(), text.getText().startsWith("Ciao\nmondo. Prima"));
	}

	@Test
	public void theIconsShowWhatIsGoingOn() throws Exception {
		engine.downloaded = true;
		javax.swing.Icon off = new javax.swing.ImageIcon();
		javax.swing.Icon on = new javax.swing.ImageIcon();
		javax.swing.JButton speak = new javax.swing.JButton(off);
		javax.swing.JButton dictate = new javax.swing.JButton(off);
		bar.light(speak, true, on);
		bar.light(dictate, false, on);
		hold = true;
		toggleReading();
		until("reading", () -> speak.getIcon() == on && dictate.getIcon() == off);
		toggleDictation();
		until("dictating instead", () -> speak.getIcon() == off && dictate.getIcon() == on);
		toggleDictation();
		until("over", () -> dictate.getIcon() == off);
		toggleReading();
		until("reading again", () -> speak.getIcon() == on);
		hold = false;
		until("over by itself", () -> speak.getIcon() == off);
	}

	@Test
	public void withoutTheCheckItIsOnlyShown() throws Exception {
		engine.downloaded = true;
		toggleDictation();
		press("speech.write_it");
		assertFalse(config.getSpeechOpt().write);
		until("understood", () -> message().equals("ciao mondo"));
		loud = 0;
		Thread.sleep(400);
		press("speech.done");
		until("closed", () -> !bar.isVisible());
		assertEquals("Prima frase. Seconda frase. Terza frase.", text.getText());
	}

	@Test
	public void silenceWritesNothingAndSaysWhy() throws Exception {
		engine.downloaded = true;
		loud = 0;
		toggleDictation();
		until("recorded", () -> bar.isDictating() && message().matches("(?s).*0:0[1-9].*"));
		press("speech.done");
		until("told", () -> message().equals(I18n.t("speech.heard_nothing")));
		assertEquals("Prima frase. Seconda frase. Terza frase.", text.getText());
	}

	@Test
	public void silenceAfterTheWordsEndsTheDictationWhenAsked() throws Exception {
		engine.downloaded = true;
		config.getSpeechOpt().autoStop = 1;
		toggleDictation();
		until("recorded", () -> bar.isDictating() && message().matches("(?s).*0:0[1-9].*"));
		loud = 0;
		until("written by itself", () -> text.getText().contains("ciao mondo"));
	}

	@Test
	public void withoutThePluginNothingHappens() throws Exception {
		engine(null);
		toggleReading();
		toggleDictation();
		assertFalse(bar.isVisible());
		assertNull(SpeechEngines.get());
	}
}
