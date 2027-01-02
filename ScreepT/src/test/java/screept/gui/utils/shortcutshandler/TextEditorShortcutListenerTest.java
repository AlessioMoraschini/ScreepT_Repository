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
package screept.gui.utils.shortcutshandler;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

import javax.swing.JPanel;

import org.junit.Assume;
import org.junit.Test;

/** The Ctrl + Alt shortcuts of the text editor and the letters of AltGr. */
public class TextEditorShortcutListenerTest {

	private static boolean shortcut(int modifiers, int code, char c) {
		return TextEditorShortcutListener.isShortcutKey(new KeyEvent(new JPanel(), KeyEvent.KEY_PRESSED, 0, modifiers, code, c));
	}

	/** On a Polish keyboard AltGr + Z writes a letter: it also undid five changes */
	@Test
	public void aLetterOfAltGrIsNotFiveUndos() {
		Assume.assumeTrue(System.getProperty("os.name", "").startsWith("Windows"));
		int ctrlAlt = InputEvent.CTRL_DOWN_MASK | InputEvent.ALT_DOWN_MASK;
		assertFalse(shortcut(ctrlAlt, KeyEvent.VK_Z, '\u017c'));
		assertFalse(shortcut(ctrlAlt, KeyEvent.VK_Y, '\u00fc'));
		assertFalse(shortcut(ctrlAlt | InputEvent.SHIFT_DOWN_MASK, KeyEvent.VK_L, '\u0141'));
		assertTrue("Italian and US", shortcut(ctrlAlt, KeyEvent.VK_Z, KeyEvent.CHAR_UNDEFINED));
		assertTrue(shortcut(ctrlAlt, KeyEvent.VK_T, KeyEvent.CHAR_UNDEFINED));
	}

	/** Java 9 and later, US keyboard */
	@Test
	public void theRightAltIsAlt() {
		Assume.assumeTrue(System.getProperty("os.name", "").startsWith("Windows"));
		int rightAlt = InputEvent.ALT_DOWN_MASK | InputEvent.ALT_GRAPH_DOWN_MASK;
		assertTrue(shortcut(rightAlt, KeyEvent.VK_Q, 'q'));
		assertTrue(shortcut(rightAlt | InputEvent.SHIFT_DOWN_MASK, KeyEvent.VK_J, 'J'));
	}

	@Test
	public void theOthersAreAsBefore() {
		assertTrue(shortcut(InputEvent.CTRL_DOWN_MASK, KeyEvent.VK_S, '\u0013'));
		assertTrue(shortcut(InputEvent.ALT_DOWN_MASK, KeyEvent.VK_Q, 'q'));
		assertTrue(shortcut(InputEvent.SHIFT_DOWN_MASK, KeyEvent.VK_A, 'A'));
		assertFalse(shortcut(0, KeyEvent.VK_A, 'a'));
	}
}
