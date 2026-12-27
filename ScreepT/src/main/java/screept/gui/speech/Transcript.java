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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What was said in a file and when: as a text or as subtitles */
final class Transcript {

	private static final long SHORTEST_CUE = 1000;
	/** A silence as long as this starts a new paragraph */
	static final long PARAGRAPH = 2000;

	/** A phrase said without long silences inside */
	static final class Phrase {
		final long start;
		final long end;
		final String text;
		/** The moments, a tenth of a second each, when there was a voice */
		private final long[] voiced;

		Phrase(long start, long end, String text, long[] voiced) {
			this.start = start;
			this.end = end;
			this.text = text;
			this.voiced = voiced;
		}

		/** When the voice was at that part (0 to 1) of the text: silences have no words */
		long timeAt(double part) {
			if (part <= 0 || voiced.length == 0) {
				return part <= 0 ? start : start + (long) ((end - start) * part);
			}
			double index = part * voiced.length;
			return index >= voiced.length ? end : Math.min(end, voiced[(int) index] + (long) (index % 1 * 100));
		}
	}

	private static final class Cue {
		final long start;
		long end;
		final String text;

		Cue(long start, long end, String text) {
			this.start = start;
			this.end = end;
			this.text = text;
		}
	}

	private static final String SENTENCE_END = ".!?\u2026\u3002\uff01\uff1f";
	private static final String COMMAS = ",;:\uff0c\uff1b\uff1a";

	private final String language;
	private final boolean paragraphs;
	private final List<Phrase> phrases = new ArrayList<Phrase>();
	private final StringBuilder text = new StringBuilder();

	Transcript(String language, boolean paragraphs) {
		this.language = language;
		this.paragraphs = paragraphs;
	}

	/** Returns what was added to the text, with the space or the empty line before it */
	synchronized String add(Phrase phrase) {
		boolean paragraph = paragraphs && !phrases.isEmpty() && phrase.start - phrases.get(phrases.size() - 1).end >= PARAGRAPH;
		String added = paragraph ? "\n\n" + phrase.text : SpeechText.joined(text.toString(), phrase.text, "", language);
		phrases.add(phrase);
		text.append(added);
		return added;
	}

	synchronized boolean isEmpty() {
		return phrases.isEmpty();
	}

	synchronized String text() {
		return text.toString();
	}

	/** In the SubRip format. A Chinese character is as wide as two letters. */
	synchronized String subtitles(int lineLength, int lines) {
		List<Cue> cues = new ArrayList<Cue>();
		for (Phrase phrase : phrases) {
			List<String> parts = cut(phrase.text.replace('\n', ' ').trim(), lineLength, lines);
			int total = 0;
			for (String part : parts) {
				total += part.length();
			}
			int done = 0;
			for (String part : parts) {
				long start = phrase.timeAt((double) done / total);
				done += part.length();
				cues.add(new Cue(start, phrase.timeAt((double) done / total), part));
			}
		}
		StringBuilder result = new StringBuilder();
		for (int i = 0; i < cues.size(); i++) {
			Cue cue = cues.get(i);
			cue.end = Math.max(cue.end, cue.start + SHORTEST_CUE);
			if (i + 1 < cues.size()) {
				cue.end = Math.max(cue.start + 1, Math.min(cue.end, cues.get(i + 1).start));
			}
			result.append(i + 1).append("\r\n").append(time(cue.start)).append(" --> ").append(time(cue.end)).append("\r\n");
			for (String line : lines(cue.text, lineLength, lines)) {
				result.append(line).append("\r\n");
			}
			result.append("\r\n");
		}
		return result.toString();
	}

	static String time(long millis) {
		return String.format(Locale.ROOT, "%02d:%02d:%02d,%03d", millis / 3_600_000, millis / 60_000 % 60, millis / 1000 % 60, millis % 1000);
	}

	private static int width(String text) {
		return text.codePoints().map(c -> Character.isIdeographic(c) || c >= 0x3000 && c < 0x3040 || c >= 0xff00 && c < 0xff61 ? 2 : 1).sum();
	}

	/** Words with the space after them; every Chinese character is a word */
	private static List<String> words(String text) {
		List<String> words = new ArrayList<String>();
		StringBuilder word = new StringBuilder();
		for (int i = 0; i < text.length();) {
			int c = text.codePointAt(i);
			i += Character.charCount(c);
			if (Character.isIdeographic(c) && word.length() > 0) {
				words.add(word.toString());
				word.setLength(0);
			}
			word.appendCodePoint(c);
			boolean over = Character.isWhitespace(c) || Character.isIdeographic(c) && (i >= text.length() || Character.isLetterOrDigit(text.codePointAt(i)));
			if (over || i >= text.length()) {
				words.add(word.toString());
				word.setLength(0);
			}
		}
		return words;
	}

	/** Pieces that fit in a subtitle: they end with the sentence when it is possible, else at a comma, else between two words */
	static List<String> cut(String text, int lineLength, int lines) {
		int most = lineLength * lines;
		List<String> parts = new ArrayList<String>();
		StringBuilder part = new StringBuilder();
		for (String word : words(text)) {
			if (part.length() > 0 && !fits(part + word, lineLength, lines)) {
				parts.add(part.toString());
				part.setLength(0);
			}
			part.append(word);
			String soFar = part.toString().trim();
			int width = width(soFar);
			if (endsWith(soFar, SENTENCE_END) && width > most / 5 || endsWith(soFar, COMMAS) && width > most * 2 / 3) {
				parts.add(part.toString());
				part.setLength(0);
			}
		}
		if (!part.toString().trim().isEmpty()) {
			String last = part.toString();
			// a last word alone on the screen goes with those before
			if (!parts.isEmpty() && width(last) <= most / 5 && fits(parts.get(parts.size() - 1) + last, lineLength, lines)) {
				last = parts.remove(parts.size() - 1) + last;
			}
			parts.add(last);
		}
		for (int i = 1; i < parts.size(); i++) {
			String before = parts.get(i - 1);
			if (width(parts.get(i).trim()) <= most / 4 && !endsWith(before, SENTENCE_END)) {
				String[] halves = halves(before + parts.get(i));
				if (fits(halves[0], lineLength, lines) && fits(halves[1], lineLength, lines)) {
					parts.set(i - 1, halves[0]);
					parts.set(i, halves[1]);
				}
			}
		}
		return parts;
	}

	private static boolean endsWith(String text, String marks) {
		String all = text.trim();
		return !all.isEmpty() && marks.indexOf(all.charAt(all.length() - 1)) >= 0;
	}

	/** Cut near the middle, better if after a comma: the end of a sentence is not left alone */
	private static String[] halves(String text) {
		int total = width(text);
		int best = 0;
		double least = Double.MAX_VALUE;
		int at = 0;
		for (String word : words(text)) {
			at += word.length();
			double distance = Math.abs(0.5 - (double) width(text.substring(0, at)) / total) - (endsWith(word, COMMAS) ? 0.25 : 0);
			if (distance < least) {
				least = distance;
				best = at;
			}
		}
		return new String[] { text.substring(0, best), text.substring(best) };
	}

	private static boolean fits(String text, int lineLength, int lines) {
		return lines(text, lineLength, Integer.MAX_VALUE).size() <= lines;
	}

	/** On one line when it fits, otherwise on lines of about the same length */
	private static List<String> lines(String text, int lineLength, int lines) {
		String all = text.trim();
		List<String> best = wrap(all, lineLength);
		if (best.size() > 1 && best.size() <= lines) {
			for (int width = width(all) / best.size(); width < lineLength; width++) {
				List<String> even = wrap(all, width);
				if (even.size() == best.size()) {
					return even;
				}
			}
		}
		return best;
	}

	private static List<String> wrap(String text, int width) {
		List<String> lines = new ArrayList<String>();
		StringBuilder line = new StringBuilder();
		for (String word : words(text)) {
			if (line.length() > 0 && width((line + word).trim()) > width) {
				lines.add(line.toString().trim());
				line.setLength(0);
			}
			line.append(word);
		}
		lines.add(line.toString().trim());
		return lines;
	}
}
