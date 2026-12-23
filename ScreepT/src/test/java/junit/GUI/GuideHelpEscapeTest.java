/**
 *  Copyright (C) 2019-2026 AM-Design-Development - (Alessio Moraschini)
 *  Licensed under the Apache License, Version 2.0
 */
package junit.GUI;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.io.File;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Test;

import gui.commons.help.GuideAnchors;
import gui.commons.help.GuideHelp;
import gui.commons.help.GuideHelpDialog;

public class GuideHelpEscapeTest {

	private static JTextField searchField(Container root) {
		for (Component child : root.getComponents()) {
			if (child instanceof JTextField) {
				return (JTextField) child;
			}
			JTextField found = child instanceof Container ? searchField((Container) child) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	@Test
	public void escapeInTheSearchFieldClearsThenCloses() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			GuideHelp.init(() -> new File[] { new File("ROOT_DIR_APP_FILES/Readme/ReadMe.html") }, anchor -> {
			});
			JFrame owner = new JFrame();
			owner.setVisible(true);
			GuideHelp.open(owner, GuideAnchors.HASH);
			Window help = owner.getOwnedWindows()[0];
			assertTrue(help instanceof GuideHelpDialog && help.isShowing());
			JTextField search = searchField(((GuideHelpDialog) help).getRootPane());
			search.setText("hash");
			escape(search);
			assertTrue("first ESC clears the search", search.getText().isEmpty() && help.isShowing());
			escape(search);
			assertFalse("second ESC closes", help.isShowing());
			owner.dispose();
		});
	}

	@Test
	public void theWindowIsMaximizedAndPutBack() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			GuideHelp.init(() -> new File[] { new File("ROOT_DIR_APP_FILES/Readme/ReadMe.html") }, anchor -> {
			});
			JFrame owner = new JFrame();
			owner.setVisible(true);
			GuideHelp.open(owner, GuideAnchors.HASH);
			Window help = owner.getOwnedWindows()[0];
			Rectangle before = help.getBounds();
			Rectangle screen = help.getGraphicsConfiguration().getBounds();
			JButton maximize = maximizeButton((Container) help);
			maximize.doClick(0);
			assertTrue("as wide as the screen allows", help.getWidth() > before.width && screen.contains(help.getBounds()));
			maximize.doClick(0);
			assertEquals(before, help.getBounds());
			owner.dispose();
		});
	}

	private static JButton maximizeButton(Container root) {
		for (Component child : root.getComponents()) {
			if (child instanceof JButton && "maximize".equals(child.getName())) {
				return (JButton) child;
			}
			JButton found = child instanceof Container ? maximizeButton((Container) child) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private static void escape(JTextField target) {
		// only the key bindings of the window: global dispatchers left by other tests stay out
		SwingUtilities.processKeyBindings(new KeyEvent(target, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED));
	}
}
