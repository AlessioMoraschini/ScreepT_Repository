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
package gui.texteditor.commons.filesearch.content;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.Assume;
import org.junit.Test;

import com.formdev.flatlaf.ui.FlatTitlePane;

import gui.commons.guistyle.laf.ScreepTDarkLaf;
import gui.texteditor.commons.dialogs.DialogMaximize;
import gui.texteditor.commons.filesearch.FileSearchActions;
import various.common.light.files.om.SearchResult;

/** Terminal mode: the title bar gets the maximize button, the window fills the screen and comes back; window mode: no button */
public class FileContentSearchDialogMaximizeTest {

	@Test
	public void terminalModeCanBeMaximized() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		LookAndFeel previous = UIManager.getLookAndFeel();
		final FileContentSearchDialog[] holder = new FileContentSearchDialog[1];
		try {
			SwingUtilities.invokeAndWait(() -> {
				try {
					UIManager.setLookAndFeel(new ScreepTDarkLaf());
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
				holder[0] = new FileContentSearchDialog((JFrame) null, new FileSearchActions() {
					@Override
					public void fileSearchUpdater(SearchResult searchResult) {
					}

					@Override
					public void resultView(SearchResult searchResult, int viewLine) {
					}
				});
				holder[0].setVisible(true);
			});
			final FileContentSearchDialog dialog = holder[0];
			assertFalse(button(dialog, "maximizeButton").isShowing());

			SwingUtilities.invokeAndWait(() -> dialog.modeCombo.setSelectedIndex(1));
			Assume.assumeTrue("no terminal on this machine", dialog.modeCombo.getSelectedIndex() == 1);
			assertTrue(button(dialog, "maximizeButton").isShowing());
			assertFalse(button(dialog, "restoreButton").isShowing());

			final Rectangle[] before = new Rectangle[1];
			final int[] terminalHeight = new int[2];
			SwingUtilities.invokeAndWait(() -> {
				before[0] = dialog.getBounds();
				terminalHeight[0] = terminal(dialog).getHeight();
				snapshot(dialog, "terminal.png");
				button(dialog, "maximizeButton").doClick();
			});
			SwingUtilities.invokeAndWait(() -> {
				dialog.validate();
				terminalHeight[1] = terminal(dialog).getHeight();
				snapshot(dialog, "maximized.png");
			});
			Rectangle screen = dialog.getGraphicsConfiguration().getBounds();
			Insets insets = dialog.getToolkit().getScreenInsets(dialog.getGraphicsConfiguration());
			assertEquals(new Rectangle(screen.x + insets.left, screen.y + insets.top, screen.width - insets.left - insets.right,
					screen.height - insets.top - insets.bottom), dialog.getBounds());
			assertTrue(DialogMaximize.isMaximized(dialog));
			assertTrue(button(dialog, "restoreButton").isShowing());
			assertTrue("the terminal takes the new space: " + terminalHeight[0] + " -> " + terminalHeight[1],
					terminalHeight[1] > terminalHeight[0] || before[0].height >= dialog.getHeight());

			SwingUtilities.invokeAndWait(() -> button(dialog, "restoreButton").doClick());
			assertEquals(before[0], dialog.getBounds());
			assertFalse(DialogMaximize.isMaximized(dialog));

			// maximized, then back to the results window mode: normal window first, then the compact size, no button
			SwingUtilities.invokeAndWait(() -> {
				DialogMaximize.toggle(dialog);
				dialog.modeCombo.setSelectedIndex(0);
			});
			assertFalse(DialogMaximize.isMaximized(dialog));
			assertFalse(button(dialog, "maximizeButton").isShowing());
			assertTrue(dialog.getHeight() < before[0].height);
		} finally {
			SwingUtilities.invokeAndWait(() -> {
				if (holder[0] != null) {
					holder[0].dispose(); // also closes the shell of the terminal
				}
				try {
					UIManager.setLookAndFeel(previous);
				} catch (Exception e) {
					// keeps the FlatLaf one
				}
			});
		}
	}

	private static JButton button(FileContentSearchDialog dialog, String name) {
		try {
			FlatTitlePane pane = find(dialog.getRootPane(), FlatTitlePane.class);
			assertNotNull("FlatLaf title bar", pane);
			Field field = FlatTitlePane.class.getDeclaredField(name);
			field.setAccessible(true);
			return (JButton) field.get(pane);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static Component terminal(FileContentSearchDialog dialog) {
		Component terminal = find(dialog.getContentPane(), gui.texteditor.commons.filesearch.cli.SearchTerminalPanel.class);
		assertNotNull(terminal);
		return terminal;
	}

	private static <T> T find(Container container, Class<T> type) {
		for (Component child : container.getComponents()) {
			if (type.isInstance(child)) {
				return type.cast(child);
			}
			if (child instanceof Container) {
				T found = find((Container) child, type);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	/** Picture of the window for a look by hand, only when the property says where (never in the normal build) */
	private static void snapshot(FileContentSearchDialog dialog, String name) {
		String dir = System.getProperty("screept.test.snapshots");
		if (dir == null) {
			return;
		}
		try {
			BufferedImage image = new BufferedImage(dialog.getWidth(), dialog.getHeight(), BufferedImage.TYPE_INT_RGB);
			dialog.getRootPane().paint(image.getGraphics());
			ImageIO.write(image, "png", new File(dir, name));
		} catch (Exception e) {
			// only a picture
		}
	}
}
