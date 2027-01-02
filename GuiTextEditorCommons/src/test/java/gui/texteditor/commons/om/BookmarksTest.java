package gui.texteditor.commons.om;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.swing.JMenuItem;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.fife.ui.rtextarea.Gutter;
import org.fife.ui.rtextarea.IconRowHeader;
import org.fife.ui.rtextarea.RTextAreaEditorKit;
import org.fife.ui.rtextarea.RTextScrollPane;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import gui.texteditor.commons.om.EditorKeymap.Stroke;

/** Bookmarks of the editor: mouse, keys, tip, menu. Headless: nothing is shown. */
public class BookmarksTest {

	private ColumnTextArea area;
	private RTextScrollPane pane;
	private Gutter gutter;
	private IconRowHeader column;

	@Before
	public void setUp() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			area = new ColumnTextArea(false, null);
			area.setText("zero\none\ntwo\nthree\nfour");
			pane = new RTextScrollPane(area);
			Bookmarks.install(pane);
			EditorExtras.installKeys(area);
			gutter = pane.getGutter();
			for (Component child : gutter.getComponents()) {
				if (child instanceof IconRowHeader) {
					column = (IconRowHeader) child;
				}
			}
			area.setSize(400, 400);
			column.setSize(16, 400);
		});
	}

	@After
	public void tearDown() throws Exception {
		SwingUtilities.invokeAndWait(() -> EditorKeymap.replaceAll(Collections.<String, Stroke>emptyMap()));
	}

	private void press(int line, int button, boolean popup) throws Exception {
		int y = area.yForLine(line) + 2;
		MouseEvent e = new MouseEvent(column, MouseEvent.MOUSE_PRESSED, 0, button == 1 ? InputEvent.BUTTON1_DOWN_MASK : InputEvent.BUTTON3_DOWN_MASK, 5, y, 1, popup, button);
		for (java.awt.event.MouseListener l : column.getMouseListeners()) {
			if (l.getClass().getName().contains("Bookmarks") || l == column) {
				l.mousePressed(e);
			}
		}
	}

	private void onEdt(java.util.concurrent.Callable<Void> work) throws Exception {
		Exception[] failure = new Exception[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				work.call();
			} catch (Exception e) {
				failure[0] = e;
			}
		});
		if (failure[0] != null) {
			throw failure[0];
		}
	}

	@Test
	public void theColumnHasTheColourOfTheNumbers() throws Exception {
		onEdt(() -> {
			gutter.setBackground(java.awt.Color.DARK_GRAY);
			java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(16, 400, java.awt.image.BufferedImage.TYPE_INT_RGB);
			column.paint(image.createGraphics());
			assertEquals(java.awt.Color.DARK_GRAY.getRGB(), image.getRGB(3, 350));
			return null;
		});
	}

	@Test
	public void onlyTheLeftButtonTogglesABookmark() throws Exception {
		onEdt(() -> {
			press(2, 1, false);
			assertEquals(Arrays.asList(2), Bookmarks.lines(area));
			press(3, 3, false); // on Windows the menu comes with the release
			assertEquals(Arrays.asList(2), Bookmarks.lines(area));
			press(2, 1, false);
			assertTrue(Bookmarks.lines(area).isEmpty());
			return null;
		});
	}

	@Test
	public void removeAllLeavesNone() throws Exception {
		onEdt(() -> {
			Bookmarks.restore(area, Arrays.asList(0, 2, 4, 99));
			assertEquals("a line past the end is dropped", Arrays.asList(0, 2, 4), Bookmarks.lines(area));
			Object action = area.getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_F2, InputEvent.CTRL_MASK | InputEvent.SHIFT_MASK));
			area.getActionMap().get(action).actionPerformed(null);
			assertTrue(Bookmarks.lines(area).isEmpty());
			return null;
		});
	}

	@Test
	public void theTipSaysPositionAndTheKeysOfTheUser() throws Exception {
		onEdt(() -> {
			Bookmarks.restore(area, Arrays.asList(1, 3));
			Point onSecond = new Point(5, area.yForLine(3) + 2);
			assertNull(gutter.getTrackingIcons(onSecond)[0].getToolTip());
			Bookmarks.updateTip(area, gutter, onSecond);
			String tip = gutter.getTrackingIcons(onSecond)[0].getToolTip();
			assertTrue(tip, tip.contains("2") && tip.contains("4") && tip.contains("Ctrl+Shift+F2"));
			EditorKeymap.replaceAll(Collections.singletonMap("bookmark.clear", new Stroke(KeyEvent.VK_F11, false, false, false)));
			Bookmarks.updateTip(area, gutter, onSecond);
			tip = gutter.getTrackingIcons(onSecond)[0].getToolTip();
			assertTrue(tip, tip.contains("F11") && !tip.contains("Ctrl+Shift+F2"));
			assertEquals("the bookmark is still one", Arrays.asList(1, 3), Bookmarks.lines(area));
			return null;
		});
	}

	@Test
	public void theMenuListsTheLinesAndGoesThere() throws Exception {
		onEdt(() -> {
			assertFalse("nothing to remove", Bookmarks.entries(area, 0).get(3).isEnabled());
			Bookmarks.restore(area, Arrays.asList(1, 3));
			List<JMenuItem> items = Bookmarks.entries(area, 0);
			JMenuItem last = items.get(items.size() - 1);
			assertTrue(last.getText(), last.getText().endsWith("three"));
			last.doClick(0);
			assertEquals(3, area.getCaretLineNumber());
			items.get(1).doClick(0); // next, from the last one: the first
			assertEquals(1, area.getCaretLineNumber());
			return null;
		});
	}

	/** F7 was free before: a user who gave it to another action keeps it */
	@Test
	public void aNewDefaultKeyDoesNotTakeTheOneOfTheUser() throws Exception {
		KeyStroke f7 = KeyStroke.getKeyStroke(KeyEvent.VK_F7, 0);
		onEdt(() -> {
			assertEquals(EditorExtras.ACT_NEXT_CHANGE, area.getInputMap().get(f7));
			EditorKeymap.replaceAll(Collections.singletonMap("file.save", new Stroke(KeyEvent.VK_F7, false, false, false)));
			assertEquals("none", area.getInputMap().get(f7));
			EditorKeymap.replaceAll(Collections.singletonMap("line.join", new Stroke(KeyEvent.VK_F7, false, false, false)));
			assertEquals(RTextAreaEditorKit.rtaJoinLinesAction, area.getInputMap().get(f7));
			EditorKeymap.replaceAll(Collections.<String, Stroke>emptyMap());
			area.getInputMap().put(f7, MacroLibrary.ACTION_PREFIX + "mine");
			EditorKeymap.register(area);
			assertEquals("a macro on F7 keeps it", MacroLibrary.ACTION_PREFIX + "mine", area.getInputMap().get(f7));
			EditorKeymap.replaceAll(Collections.singletonMap("change.next", new Stroke(KeyEvent.VK_F11, false, false, false)));
			assertEquals("also when the change gets another key", MacroLibrary.ACTION_PREFIX + "mine", area.getInputMap().get(f7));
			assertEquals(EditorExtras.ACT_NEXT_CHANGE, area.getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_F11, 0)));
			return null;
		});
	}
}
