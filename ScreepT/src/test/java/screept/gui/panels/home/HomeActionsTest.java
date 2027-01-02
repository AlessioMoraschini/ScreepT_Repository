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
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.JButton;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.junit.Test;

import screept.gui.panels.MatrixHomePanel;
import screept.gui.panels.subpanels.texteditor.toolbar.EditorIcons;

/** The buttons of the home page: they click their menu entry, never take the focus and always fit the page */
public class HomeActionsTest {

	private final AtomicInteger clicks = new AtomicInteger();

	private HomeActions actions(int count) {
		return new HomeActions(entries(count));
	}

	private List<HomeActions.Entry> entries(int count) {
		List<HomeActions.Entry> entries = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			JMenuItem target = new JMenuItem("entry");
			target.addActionListener(e -> clicks.incrementAndGet());
			entries.add(new HomeActions.Entry("Search in files", EditorIcons.Kind.KEY, target));
		}
		return entries;
	}

	@Test
	public void buttonsClickTheMenuEntryAndLeaveTheKeyboardToTheAssistant() {
		HomeActions actions = actions(7);
		for (Component c : actions.getComponents()) {
			assertFalse(c.isFocusable());
			((JButton) c).doClick(0);
		}
		assertEquals(7, clicks.get());
	}

	@Test
	public void fitEveryPageWidth() {
		HomeActions actions = actions(7);
		for (int width : new int[] { 1920, 1000, 700, 420 }) {
			actions.arrange(width, 100);
			assertTrue(width + ": " + actions.getBounds(), actions.getX() >= 0 && actions.getX() + actions.getWidth() <= width);
			actions.doLayout();
			for (Component c : actions.getComponents()) {
				assertTrue(c.getWidth() >= c.getPreferredSize().width);
			}
		}
	}

	/** The size of the interface changes the fonts after the page has been built */
	@Test
	public void theTextsAreWholeAlsoWithBiggerFonts() {
		HomeActions actions = actions(7);
		for (Component c : actions.getComponents()) {
			c.setFont(c.getFont().deriveFont(28f));
		}
		actions.arrange(1400, 100);
		actions.doLayout();
		for (Component c : actions.getComponents()) {
			assertTrue(c.getWidth() >= c.getPreferredSize().width && c.getHeight() >= c.getPreferredSize().height);
		}
	}

	@Test
	public void staysVisibleAndNeverUnderTheConsole() throws Exception {
		HomeTerminalSession session = HomeTerminalSession.get();
		SwingUtilities.invokeAndWait(() -> {
			for (int[] size : new int[][] { { 1920, 1000 }, { 1000, 620 }, { 480, 420 } }) {
				MatrixHomePanel page = new MatrixHomePanel(new BufferedImage(40, 40, BufferedImage.TYPE_INT_RGB));
				page.setQuickActions(entries(7));
				page.setSize(size[0], size[1]);
				page.doLayout();
				HomeActions buttons = (HomeActions) page.getComponent(0);
				HomeTerminalView console = new HomeTerminalView(page, session);
				console.setConsoleTop(buttons.getY() + buttons.getHeight() + 12);
				assertTrue("above the logos", buttons.getY() < size[1] / 5);
				Graphics2D g = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_RGB).createGraphics();
				console.paint(g, size[0], size[1]);
				assertFalse("hint", console.promptBounds().intersects(buttons.getBounds()));
				session.insert(String.join("", java.util.Collections.nCopies(300, "x"))); // many rows: the console must stop at the buttons
				for (int i = 0; i < 10; i++) {
					console.tick();
				}
				console.paint(g, size[0], size[1]);
				assertFalse("console", console.promptBounds().intersects(buttons.getBounds()));
				assertTrue(buttons.isVisible());
				session.clearInput();
				g.dispose();
			}
		});
	}
}
