/**
 *
 * =========================================================================================
 *  Copyright (C) 2019-2020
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
package screept.gui.chat;

import java.awt.Font;
import java.util.ArrayList;
import java.util.List;

import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

/**
 * The little markup of the chat: {@code **bold**}, {@code *italic*} and {@code `code`}. Text only: the result is attributes
 * on plain text, so nothing a contact sends is ever interpreted as HTML, an image or a link.
 */
final class ChatMarkdown {

	/** A piece of text with one style. */
	static final class Run {
		final String text;
		final boolean bold;
		final boolean italic;
		final boolean code;

		Run(String text, boolean bold, boolean italic, boolean code) {
			this.text = text;
			this.bold = bold;
			this.italic = italic;
			this.code = code;
		}
	}

	/** Longest paragraph, in letters that Java cannot simply put side by side */
	private static final int LONG = 600;

	private ChatMarkdown() {
	}

	static List<Run> parse(String text) {
		List<Run> runs = new ArrayList<Run>();
		StringBuilder plain = new StringBuilder();
		int i = 0;
		int n = text.length();
		while (i < n) {
			char c = text.charAt(i);
			if (c == '`') {
				int end = text.indexOf('`', i + 1);
				if (end > i + 1) {
					flush(runs, plain);
					runs.add(new Run(text.substring(i + 1, end), false, false, true));
					i = end + 1;
					continue;
				}
			} else if (c == '*') {
				boolean bold = text.startsWith("**", i);
				int marker = bold ? 2 : 1;
				int end = text.indexOf(bold ? "**" : "*", i + marker);
				if (end > i + marker && !Character.isWhitespace(text.charAt(i + marker)) && !Character.isWhitespace(text.charAt(end - 1))) {
					flush(runs, plain);
					runs.add(new Run(text.substring(i + marker, end), bold, !bold, false));
					i = end + marker;
					continue;
				}
			}
			plain.append(c);
			i++;
		}
		flush(runs, plain);
		return runs;
	}

	private static void flush(List<Run> runs, StringBuilder plain) {
		if (plain.length() > 0) {
			runs.add(new Run(plain.toString(), false, false, false));
			plain.setLength(0);
		}
	}

	/** Appends the styled text to the document. */
	static void append(StyledDocument doc, String text, SimpleAttributeSet base) throws BadLocationException {
		for (Run run : parse(text)) {
			SimpleAttributeSet attrs = new SimpleAttributeSet(base);
			StyleConstants.setBold(attrs, run.bold);
			StyleConstants.setItalic(attrs, run.italic);
			if (run.code) {
				StyleConstants.setFontFamily(attrs, Font.MONOSPACED);
			}
			int from = doc.getLength();
			doc.insertString(from, run.text, attrs);
			// the text stays as it is (copying gives it back), only its drawing changes
			for (int[] e : run.code ? java.util.Collections.<int[]>emptyList() : EmojiFont.find(run.text)) {
				SimpleAttributeSet drawn = new SimpleAttributeSet(attrs);
				StyleConstants.setIcon(drawn, EmojiFont.icon(run.text.substring(e[0], e[1]), Math.round(StyleConstants.getFontSize(base) * 1.3f)));
				doc.setCharacterAttributes(from + e[0], e[1] - e[0], drawn, false);
			}
		}
	}

	/**
	 * Java lays out a whole paragraph again for each of its lines when it has emoji, Arabic, Hebrew and the like: a very long one would
	 * stop the window for half a minute. Here it goes on in a new line, after a space or an emoji.
	 *
	 * @return where a line end was added, in order: they are not part of the text
	 */
	static List<Integer> cutLong(StyledDocument doc) throws BadLocationException {
		List<Integer> cuts = new ArrayList<Integer>();
		if (!Boolean.TRUE.equals(doc.getProperty("i18n"))) {
			return cuts;
		}
		String text = doc.getText(0, doc.getLength());
		int start = 0;
		for (int i = 0; i < text.length(); i++) {
			if (text.charAt(i) == '\n') {
				start = i + 1;
			} else if (i - start >= LONG && i > 0 && (text.charAt(i - 1) == ' ' || StyleConstants.getIcon(doc.getCharacterElement(i - 1 + cuts.size()).getAttributes()) != null
					&& doc.getCharacterElement(i + cuts.size()).getStartOffset() == i + cuts.size())) {
				int at = i + cuts.size();
				doc.insertString(at, "\n", plain(doc, at));
				cuts.add(at);
				start = i;
			}
		}
		return cuts;
	}

	private static SimpleAttributeSet plain(StyledDocument doc, int at) {
		SimpleAttributeSet a = new SimpleAttributeSet(doc.getCharacterElement(at).getAttributes());
		a.removeAttribute(StyleConstants.IconAttribute);
		a.removeAttribute(javax.swing.text.AbstractDocument.ElementNameAttribute);
		return a;
	}
}
