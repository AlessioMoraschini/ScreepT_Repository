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
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.Test;

import multimedia.conversion.speech.SpeechEngine.Clip;

/** Cutting of the texts, order of the reading, handling of the recorded sound: nothing here makes or hears a sound */
public class SpeechPartsTest {

	private static List<String> pieces(String text) {
		List<String> result = new ArrayList<String>();
		for (int[] cut : SpeechText.split(text, Locale.ITALIAN)) {
			result.add(text.substring(cut[0], cut[1]));
		}
		return result;
	}

	@Test
	public void sentencesAndTitlesAreSeparatePieces() {
		assertEquals(Arrays.asList("Titolo", "Prima frase.", "Seconda frase?", "- voce uno", "- voce due"), pieces("Titolo\n\nPrima frase. Seconda frase?\n---\n- voce uno\r\n- voce due"));
		assertEquals(Collections.emptyList(), pieces(" \n *** \n"));
	}

	@Test
	public void aSentenceOnMoreLinesIsOnePiece() {
		assertEquals(1, pieces("Questa riga è stata mandata a capo dal programma di posta\nperché era troppo lunga per lo schermo.").size());
	}

	@Test
	public void longSentencesAreCutAtACommaAndNothingIsLost() {
		StringBuilder text = new StringBuilder();
		for (int i = 0; i < 60; i++) {
			text.append("parola numero ").append(i).append(i % 7 == 0 ? ", " : " ");
		}
		List<String> pieces = pieces(text.toString());
		assertTrue(pieces.size() > 2);
		StringBuilder again = new StringBuilder();
		for (String piece : pieces) {
			assertTrue(piece.length() <= SpeechText.MAX_PIECE);
			again.append(piece).append(' ');
		}
		assertEquals(text.toString().trim(), again.toString().trim());
		assertTrue(pieces.get(0).endsWith(","));
	}

	@Test
	public void readingStartsFromTheSentenceAtTheCaret() {
		List<int[]> cuts = SpeechText.split("Uno. Due. Tre.", Locale.ITALIAN);
		assertEquals(0, SpeechText.indexAt(cuts, 0));
		assertEquals(1, SpeechText.indexAt(cuts, 6));
		assertEquals("at the end of the text it starts again", 0, SpeechText.indexAt(cuts, 14));
	}

	@Test
	public void signsForTheEyesAreNotRead() {
		assertEquals("Titolo importante", SpeechText.spoken("## Titolo **importante**"));
		assertEquals("Vedi la guida su example.org.", SpeechText.spoken("Vedi [la guida](http://a.b/c?d=e) su https://www.example.org/x/y?z=1 ."). replace(" .", "."));
		assertEquals("costa 3-4 euro, C'\u00e8!", SpeechText.spoken("costa 3-4 euro, C'\u00e8!"));
	}

	@Test
	public void dictatedWordsDoNotStickToTheOthers() {
		assertEquals(" ciao ", SpeechText.joined("a", "ciao", "b", "it"));
		assertEquals("ciao", SpeechText.joined("(", "ciao", ")", "it"));
		assertEquals("ciao", SpeechText.joined("", "ciao", "", "it"));
		assertEquals("ciao", SpeechText.joined("\n", "ciao", "\n", "it"));
		assertEquals("\u4f60\u597d", SpeechText.joined("\u6211", "\u4f60\u597d", "\u6211", "zh"));
	}

	/** Writes down what it would play, as fast as it can or at the wanted pace */
	private static final class Notes implements Reader.Output {
		final List<Integer> played = Collections.synchronizedList(new ArrayList<Integer>());
		volatile Boolean closedNow;
		volatile int millis;

		@Override
		public void play(Clip clip, Reader.Signal signal) throws Exception {
			for (int i = 0; i < millis && !signal.interrupted(); i++) {
				Thread.sleep(1);
			}
			while (signal.paused() && !signal.interrupted()) {
				Thread.sleep(1);
			}
			if (!signal.interrupted()) {
				played.add((int) clip.samples[0]);
			}
		}

		@Override
		public void silence(int millis, Reader.Signal signal) {
			// not needed here
		}

		@Override
		public void close(boolean now) {
			closedNow = now;
		}
	}

	private static final class End implements Reader.Listener {
		final CountDownLatch stopped = new CountDownLatch(1);
		final CountDownLatch second = new CountDownLatch(1);
		volatile Exception failure;

		@Override
		public void piece(int index) {
			if (index == 1) {
				second.countDown();
			}
		}

		@Override
		public void state(Reader.State state) {
			if (state == Reader.State.STOPPED) {
				stopped.countDown();
			}
		}

		@Override
		public void failed(Exception e) {
			failure = e;
		}

		void await() throws InterruptedException {
			assertTrue("the reading never ended", stopped.await(5, TimeUnit.SECONDS));
		}
	}

	private static Clip clip(int value) {
		return new Clip(new short[] { (short) value }, 16000);
	}

	@Test
	public void readsEverythingInOrderAndLetsTheLastWordsBeHeard() throws Exception {
		Notes output = new Notes();
		End end = new End();
		new Reader(Arrays.asList("1", "2", "3"), 0, text -> clip(Integer.parseInt(text)), 0, output, end).start();
		end.await();
		assertEquals(Arrays.asList(1, 2, 3), output.played);
		assertEquals(Boolean.FALSE, output.closedNow);
	}

	@Test
	public void skipAndNewVoiceAreHeardAtOnce() throws Exception {
		Notes output = new Notes();
		output.millis = 100;
		End end = new End();
		Reader reader = new Reader(Arrays.asList("1", "2", "3", "4"), 0, text -> clip(Integer.parseInt(text)), 0, output, end);
		reader.start();
		assertTrue(end.second.await(5, TimeUnit.SECONDS));
		reader.change(text -> clip(10 * Integer.parseInt(text)), 0);
		reader.skip(1);
		end.await();
		assertEquals(Arrays.asList(1, 30, 40), output.played);
	}

	@Test
	public void stopLeavesAlsoWhenPaused() throws Exception {
		Notes output = new Notes();
		End end = new End();
		Reader reader = new Reader(Arrays.asList("1", "2"), 0, text -> clip(1), 0, output, end);
		reader.pause(true);
		reader.start();
		Thread.sleep(50);
		reader.stop();
		end.await();
		assertTrue(output.played.isEmpty());
		assertEquals(Boolean.TRUE, output.closedNow);
	}

	@Test
	public void anErrorOfTheVoiceIsTold() throws Exception {
		End end = new End();
		new Reader(Arrays.asList("1"), 0, text -> {
			throw new java.io.IOException("broken");
		}, 0, new Notes(), end).start();
		end.await();
		assertEquals("broken", end.failure.getMessage());
	}

	@Test
	public void volumeNeverTurnsAround() {
		assertArrayEquals(new byte[] { (byte) 0xff, 0x7f, 0, (byte) 0x80 }, Speakers.scaled(new short[] { 30000, -30000 }, 0, 2, 200));
		assertArrayEquals(new byte[] { 50, 0 }, Speakers.scaled(new short[] { 100 }, 0, 1, 50));
		byte[] sound = { 0, 64, 0, -64 };
		assertEquals(0.5f, Recording.amplify(sound, 4, 100), 0.001f);
		assertEquals(1f, Recording.amplify(sound, 4, 400), 0.001f);
	}

	@Test
	public void aPhraseEndsAtAPauseOrWhereTheVoiceIsLowest() {
		int rate = Recording.RATE;
		float[] samples = new float[20 * rate];
		Arrays.fill(samples, 0.3f);
		Arrays.fill(samples, 3 * rate, 4 * rate, 0.01f); // a noisy room is never really silent
		int end = Recording.phraseEnd(samples);
		assertTrue("at the pause", end > 3 * rate && end <= 4 * rate);
		assertEquals("still speaking", -1, Recording.phraseEnd(Arrays.copyOf(samples, 3 * rate)));
		Arrays.fill(samples, 0, 4 * rate, 0.3f);
		Arrays.fill(samples, 9 * rate, 9 * rate + rate / 5, 0f); // too short for a pause
		end = Recording.phraseEnd(samples);
		assertTrue("too long: between two words", end >= 9 * rate && end <= 9 * rate + rate / 5);
		assertFalse("silence is not transcribed: the model would invent words", Recording.hasVoice(new float[5 * rate]));
		assertEquals(-1, Recording.phraseEnd(new float[5 * rate]));
		assertEquals("La casa", SpeechText.phrase(" La casa... "));
		assertEquals("La casa.", SpeechText.phrase("La casa."));
	}

	@Test
	public void theWordsForANewLine() {
		String words = "a capo, vai a capo, newline, new line";
		assertEquals("Ciao\nCome stai?", SpeechText.newLines("Ciao, a capo. Come stai?", words));
		assertEquals("Ciao.\nCome stai?", SpeechText.newLines("Ciao. Vai a capo, Come stai?", words));
		assertEquals("\n", SpeechText.newLines("A capo.", words));
		assertEquals("uno\n\ndue\ntre", SpeechText.newLines("uno a capo a capo due new-line tre", words));
		assertEquals("la capo e a capoverso", SpeechText.newLines("la capo e a capoverso", words));
		assertEquals("\u4f60\u597d\n\u4e16\u754c", SpeechText.newLines("\u4f60\u597d\uff0c\u6362\u884c\u3002\u4e16\u754c", "\u6362\u884c"));
		assertEquals("none wanted", "Ciao, a capo.", SpeechText.newLines("Ciao, a capo.", " , "));
		assertEquals("no space at the end of the line", "\n", SpeechText.joined("a", "\n", "b", "it"));
	}

	@Test
	public void theNoisesAreLeftOut() {
		assertEquals("", SpeechText.withoutNoises("(keyboard clicking)", false));
		assertEquals("", SpeechText.withoutNoises(" [Music]. ", false));
		assertEquals("", SpeechText.withoutNoises("\u266a \u266a", false));
		assertEquals("Ciao, come va?", SpeechText.withoutNoises("(static) Ciao (sighs), come va? *coughs*", false));
		assertEquals("Fa 5 * 3 * 2, giusto.", SpeechText.withoutNoises("Fa 5 * 3 * 2, giusto.", false));
		assertEquals("while it is still being understood", "Ciao", SpeechText.withoutNoises("Ciao (keyb", true));
		assertEquals("a phrase that is over loses no words", "Ciao (a tutti", SpeechText.withoutNoises("Ciao (a tutti", false));
	}
}
