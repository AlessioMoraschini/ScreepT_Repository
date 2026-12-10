package maingUI;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Dimension;

import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JPanel;

import org.junit.Test;

public class ResponsiveMenuBarTest {

	private final ResponsiveMenuBar bar = new ResponsiveMenuBar();

	private static JPanel box(int width) {
		JPanel box = new JPanel();
		box.setPreferredSize(new Dimension(width, 20));
		box.setMinimumSize(new Dimension(width, 20));
		box.setMaximumSize(new Dimension(width, 20));
		return box;
	}

	private void layout(int width) {
		bar.setSize(width, 24);
		bar.doLayout();
	}

	@Test
	public void detailsGoAndComeBackWhileTheIconStaysInside() {
		JMenu menu = new JMenu("Preferences");
		menu.setPreferredSize(new Dimension(100, 20));
		JLabel filler = new JLabel();
		JPanel memory = box(200);
		JPanel java = box(80);
		JPanel icon = box(30);
		bar.add(menu);
		bar.add(filler);
		bar.add(java);
		bar.add(memory);
		bar.add(icon);
		bar.setOptional(filler, memory, java);
		int whole = bar.getPreferredSize().width;

		layout(600);
		assertTrue(memory.isVisible() && java.isVisible());

		layout(350);
		assertTrue(memory.isVisible());
		assertFalse(java.isVisible());
		assertEquals("the hidden detail still asks for room", whole, bar.getPreferredSize().width);

		layout(90);
		assertFalse(memory.isVisible());
		assertTrue(icon.getX() + icon.getWidth() <= 90);
		assertTrue(menu.getWidth() < 100);

		layout(600);
		assertTrue(memory.isVisible() && java.isVisible());
	}
}
