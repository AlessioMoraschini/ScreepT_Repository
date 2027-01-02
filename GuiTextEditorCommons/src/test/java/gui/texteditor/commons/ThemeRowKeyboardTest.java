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
package gui.texteditor.commons;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.awt.Component;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.junit.Test;

public class ThemeRowKeyboardTest {

	/** The colors and the bold / italic buttons of the theme editor could be reached with the mouse only */
	@Test
	public void everyControlOfARowIsReachedAndUsedWithTheKeyboard() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			ThemeEntry entry = new ThemeEntry("section", "label", "tooltip");
			entry.hasForeground = true;
			entry.hasBackground = true;
			entry.hasFontStyle = true;
			List<JComponent> controls = new ArrayList<>();
			for (Component c : new ThemeRow(entry).getComponents()) {
				if (!(c instanceof JLabel)) {
					controls.add((JComponent) c);
				}
			}
			assertEquals(4, controls.size());
			for (JComponent control : controls) {
				assertEquals(control.getClass().getSimpleName(), true, control.isFocusable());
				assertNotNull(control.getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0)));
			}
			assertNotNull("menu of the color", controls.get(0).getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_F10, InputEvent.SHIFT_DOWN_MASK)));
		});
	}
}
