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
package screept.gui.panels.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.JButton;
import javax.swing.JMenuItem;

import org.junit.Test;

import screept.gui.panels.subpanels.texteditor.toolbar.EditorIcons;

/** The buttons of the home page: they click their menu entry, never take the focus and always fit the page */
public class HomeActionsTest {

	private final AtomicInteger clicks = new AtomicInteger();

	private HomeActions actions(int count) {
		List<HomeActions.Entry> entries = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			JMenuItem target = new JMenuItem("entry");
			target.addActionListener(e -> clicks.incrementAndGet());
			entries.add(new HomeActions.Entry("Search in files", EditorIcons.Kind.KEY, target));
		}
		return new HomeActions(entries);
	}

	@Test
	public void buttonsClickTheMenuEntryAndLeaveTheKeyboardToTheAssistant() {
		HomeActions actions = actions(6);
		for (Component c : actions.getComponents()) {
			assertFalse(c.isFocusable());
			((JButton) c).doClick(0);
		}
		assertEquals(6, clicks.get());
	}

	@Test
	public void fitEveryPageWidth() {
		HomeActions actions = actions(6);
		for (int width : new int[] { 1920, 1000, 700, 420 }) {
			actions.arrange(width, 100);
			assertTrue(width + ": " + actions.getBounds(), actions.getX() >= 0 && actions.getX() + actions.getWidth() <= width);
			actions.doLayout();
			for (Component c : actions.getComponents()) {
				assertTrue(c.getWidth() >= c.getPreferredSize().width);
			}
		}
	}
}
