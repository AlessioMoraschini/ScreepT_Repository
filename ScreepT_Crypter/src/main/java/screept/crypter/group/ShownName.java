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
package screept.crypter.group;

/**
 * Names chosen by somebody else (contacts, members, groups) before they are shown: one line, no invisible characters that change how
 * a line reads, and no {@code <}. Swing takes a text that starts with {@code <html>} as a page and downloads its images: such a name
 * would tell the address of this PC to whoever chose it, relay or proxy notwithstanding.
 */
public final class ShownName {

	/** What is beyond is not shown to anybody */
	public static final int MAX = 120;

	private ShownName() {
	}

	public static String of(String raw) {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; raw != null && i < raw.length() && sb.length() < MAX; i++) {
			char c = raw.charAt(i);
			if (c < ' ' || c >= '\u007f' && c <= '\u009f' || c == '\u2028' || c == '\u2029') {
				sb.append(' ');
			} else if (c == '<') {
				sb.append('\u2039');
			} else if (!(c >= '\u202a' && c <= '\u202e') && !(c >= '\u2066' && c <= '\u2069')) {
				sb.append(c);
			}
		}
		return cut(sb.toString(), MAX).trim();
	}

	/** The beginning of a text, never with half a character at the end (an emoji is two of Java's) */
	public static String cut(String s, int max) {
		int end = Math.min(s.length(), max);
		if (end > 0 && Character.isHighSurrogate(s.charAt(end - 1))) {
			end--;
		}
		return s.substring(0, end);
	}
}
