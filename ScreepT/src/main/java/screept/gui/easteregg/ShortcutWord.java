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
package screept.gui.easteregg;

import java.awt.event.KeyEvent;
import java.util.Locale;

import various.common.light.gui.ShortcutKeys;

/**
 * A word typed letter by letter with the shortcut key held down (Ctrl, Cmd on Mac), like Ctrl+P L A Y: each letter within
 * a short time of the previous one, any other letter starts over.
 */
public final class ShortcutWord {

	private final String word;
	private final long maxGapMs;
	private final StringBuilder typed = new StringBuilder();
	private long lastLetter;

	public ShortcutWord(String word, long maxGapMs) {
		this.word = word.toUpperCase(Locale.ROOT);
		this.maxGapMs = maxGapMs;
	}

	/** To call with every key event of one kind (pressed or released): true when this one completes the word */
	public boolean completedBy(KeyEvent e) {
		int code = e.getKeyCode();
		if (!ShortcutKeys.isCtrlDown(e) || code < KeyEvent.VK_A || code > KeyEvent.VK_Z) {
			return false;
		}
		if (e.getWhen() - lastLetter > maxGapMs) {
			typed.setLength(0);
		}
		lastLetter = e.getWhen();
		typed.append((char) code);
		if (typed.length() > word.length()) {
			typed.delete(0, typed.length() - word.length());
		}
		if (!typed.toString().equals(word)) {
			return false;
		}
		typed.setLength(0);
		return true;
	}
}
