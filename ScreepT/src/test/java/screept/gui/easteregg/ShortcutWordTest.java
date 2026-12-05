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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

import javax.swing.JPanel;

import org.junit.Test;

/** Ctrl+P L A Y: the word of the jingle easter egg */
public class ShortcutWordTest {

	private final JPanel source = new JPanel();

	private boolean type(ShortcutWord word, String letters, long start, long gap, boolean ctrl) {
		boolean completed = false;
		for (int i = 0; i < letters.length(); i++) {
			KeyEvent e = new KeyEvent(source, KeyEvent.KEY_RELEASED, start + i * gap, ctrl ? InputEvent.CTRL_DOWN_MASK : 0,
					letters.charAt(i), KeyEvent.CHAR_UNDEFINED);
			completed = word.completedBy(e);
		}
		return completed;
	}

	@Test
	public void theWordTypedWithCtrlCompletesIt() {
		ShortcutWord play = new ShortcutWord("play", 900);
		assertTrue(type(play, "PLAY", 1000, 150, true));
		assertTrue("again, a second time", type(play, "PLAY", 5000, 150, true));
		assertTrue("letters before the word do not matter", type(play, "XXPLAY", 9000, 150, true));
	}

	@Test
	public void withoutCtrlOrTooSlowOrWrongNothingHappens() {
		ShortcutWord play = new ShortcutWord("PLAY", 900);
		assertFalse("no Ctrl", type(play, "PLAY", 1000, 150, false));
		assertFalse("too slow between letters", type(play, "PLAY", 5000, 1200, true));
		assertFalse("another word", type(play, "PLAN", 9000, 150, true));
		assertFalse("only a part", type(play, "PLA", 13000, 150, true));
	}
}
