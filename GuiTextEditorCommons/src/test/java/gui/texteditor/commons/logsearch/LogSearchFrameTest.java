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
package gui.texteditor.commons.logsearch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;

import javax.swing.JList;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * The log viewer window on a real log file (never shown): indexing, searching with its options, level filters, jumps,
 * bookmarks, zoom and following a file that grows. Dialogs (go to line, export, bookmarks menu) are not opened.
 */
public class LogSearchFrameTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private LogSearchFrame frame;
	private File log;
	private final List<Integer> errorLines = new ArrayList<Integer>();
	private int totalLines;

	private static String line(int i) {
		String level = i % 50 == 7 ? "ERROR" : i % 10 == 3 ? "WARN " : "INFO ";
		String msg = i % 50 == 7 ? "boom number " + i : i % 10 == 3 ? "disk almost full " + i : i % 25 == 0 ? "user alice logged in" : i % 33 == 0 ? "failure of job " + i : "step " + i + " fail safe";
		return "2026-01-0" + (1 + i / 400) + " 10:" + String.format("%02d", (i / 7) % 60) + ":" + String.format("%02d", i % 60) + "," + String.format("%03d", i % 1000) + " " + level + " " + msg;
	}

	@Before
	public void build() throws Exception {
		Assume.assumeFalse("needs a display server (windows are never shown)", GraphicsEnvironment.isHeadless());
		StringBuilder sb = new StringBuilder();
		int n = 0;
		for (int i = 0; i < 1000; i++) {
			if (i % 50 == 7)
				errorLines.add(n);
			sb.append(line(i)).append('\n');
			n++;
			if (i % 50 == 7) { // a stack trace continues the error
				sb.append("\tat some.Class.method(Class.java:").append(i).append(")\n");
				n++;
			}
		}
		totalLines = n;
		log = new File(tmp.getRoot(), "app.log");
		Files.write(log.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
		frame = edt(new Callable<LogSearchFrame>() {
			@Override
			public LogSearchFrame call() throws Exception {
				Constructor<LogSearchFrame> c = LogSearchFrame.class.getDeclaredConstructor(Component.class, boolean.class);
				c.setAccessible(true);
				LogSearchFrame f = c.newInstance(null, true);
				Method m = LogSearchFrame.class.getDeclaredMethod("load", File.class);
				m.setAccessible(true);
				m.invoke(f, log);
				f.addNotify();
				f.setSize(1100, 800);
				f.validate();
				return f;
			}
		});
		waitIndexed(totalLines);
	}

	@After
	public void close() throws Exception {
		edt(new Callable<Void>() {
			@Override
			public Void call() {
				frame.dispose();
				return null;
			}
		});
	}

	// ------------------------------------------------------------------ plumbing

	private static <T> T edt(final Callable<T> c) throws Exception {
		if (SwingUtilities.isEventDispatchThread())
			return c.call();
		final Object[] box = new Object[2];
		SwingUtilities.invokeAndWait(new Runnable() {
			@Override
			public void run() {
				try {
					box[0] = c.call();
				} catch (Throwable t) {
					box[1] = t;
				}
			}
		});
		if (box[1] != null)
			throw new AssertionError("EDT: " + box[1], (Throwable) box[1]);
		@SuppressWarnings("unchecked")
		T r = (T) box[0];
		return r;
	}

	private static void flush() throws Exception {
		for (int i = 0; i < 3; i++)
			SwingUtilities.invokeAndWait(new Runnable() {
				@Override
				public void run() {
				}
			});
	}

	@SuppressWarnings("unchecked")
	private <T> T field(String name) throws Exception {
		Field f = LogSearchFrame.class.getDeclaredField(name);
		f.setAccessible(true);
		return (T) f.get(frame);
	}

	private Object call(final String name, final Object... args) throws Exception {
		for (final Method m : LogSearchFrame.class.getDeclaredMethods()) {
			if (m.getName().equals(name) && m.getParameterTypes().length == args.length) {
				m.setAccessible(true);
				Object r = edt(new Callable<Object>() {
					@Override
					public Object call() throws Exception {
						return m.invoke(frame, args);
					}
				});
				flush();
				return r;
			}
		}
		throw new AssertionError("no method " + name);
	}

	private void waitIndexed(int lines) throws Exception {
		LogFileIndex index = field("index");
		long end = System.currentTimeMillis() + 15000;
		while (System.currentTimeMillis() < end && !(index.isComplete() && index.lineCount() == lines)) {
			Thread.sleep(25);
			flush();
		}
		assertEquals("indexed lines", lines, index.lineCount());
		// the list shows the lines once the window has refreshed itself
		JList<?> main = field("mainList");
		while (System.currentTimeMillis() < end && main.getModel().getSize() != lines) {
			call("refresh");
			Thread.sleep(50);
		}
	}

	/** Types the text, runs the search and waits for it; returns the number of matching lines. */
	private int searchText(final String text) throws Exception {
		final javax.swing.JTextField txt = field("txtSearch");
		edt(new Callable<Void>() {
			@Override
			public Void call() {
				txt.setText(text);
				return null;
			}
		});
		call("runSearch");
		LogSearcher s = field("search");
		if (s != null)
			LogFixtures.waitFinished(s);
		Thread.sleep(150);
		flush();
		Object grep = field("grepModel");
		Field lines = grep.getClass().getDeclaredField("matchLines");
		lines.setAccessible(true);
		return ((LineSet) lines.get(grep)).size();
	}

	private void option(String button, boolean on) throws Exception {
		Object b = field(button);
		Field sel = b.getClass().getDeclaredField("selected");
		sel.setAccessible(true);
		sel.set(b, on);
	}

	private int currentLine() throws Exception {
		return (Integer) call("currentLine");
	}

	// ------------------------------------------------------------------ tests

	// ------------------------------------------------------------------ free text selection with the mouse

	@SuppressWarnings("unchecked")
	private <T> T value(String name) throws Exception {
		Field f = LogSearchFrame.class.getDeclaredField(name);
		f.setAccessible(true);
		return (T) f.get(frame);
	}

	private Object invoke(String name, Class<?> type, Object arg) throws Exception {
		Method m = LogSearchFrame.class.getDeclaredMethod(name, type);
		m.setAccessible(true);
		return m.invoke(frame, arg);
	}

	/** Point of the list on a column of a row, measured as the window does */
	private java.awt.Point at(JList<Integer> list, int row, int column) throws Exception {
		java.awt.FontMetrics metrics = (java.awt.FontMetrics) invoke("metricsOf", JList.class, list);
		String text = TextSelection.shown(line(row));
		int gutter = (Integer) invoke("gutterWidth", java.awt.FontMetrics.class, metrics);
		java.awt.Rectangle cell = list.getCellBounds(row, row);
		return new java.awt.Point(gutter + metrics.stringWidth(text.substring(0, column)), cell.y + cell.height / 2);
	}

	private static void mouse(JList<Integer> list, int id, java.awt.Point p, int modifiers, int clicks) {
		list.dispatchEvent(new java.awt.event.MouseEvent(list, id, System.currentTimeMillis(), modifiers, p.x, p.y, clicks, false,
				java.awt.event.MouseEvent.BUTTON1));
	}

	private static void drag(JList<Integer> list, java.awt.Point from, java.awt.Point to) {
		int left = java.awt.event.InputEvent.BUTTON1_DOWN_MASK;
		mouse(list, java.awt.event.MouseEvent.MOUSE_PRESSED, from, left, 1);
		mouse(list, java.awt.event.MouseEvent.MOUSE_DRAGGED, to, left, 1);
		mouse(list, java.awt.event.MouseEvent.MOUSE_RELEASED, to, 0, 1);
	}

	/** With no file the size and lines labels are empty: the header left the last button out of the window */
	@Test
	public void openButtonIsWholeWithNoFileLoaded() throws Exception {
		edt(() -> {
			Constructor<LogSearchFrame> c = LogSearchFrame.class.getDeclaredConstructor(Component.class, boolean.class);
			c.setAccessible(true);
			LogSearchFrame empty = c.newInstance(null, false);
			try {
				empty.pack();
				empty.setSize(1200, 800);
				empty.validate();
				Field field = LogSearchFrame.class.getDeclaredField("btnOpenFile");
				field.setAccessible(true);
				Component open = (Component) field.get(empty);
				assertTrue(open.getBounds() + " in " + open.getParent().getSize(), open.getX() + open.getWidth() <= open.getParent().getWidth());
			} finally {
				empty.dispose();
			}
			return null;
		});
	}

	@Test
	public void draggingSelectsTextAndKeepsTheLinesSelected() throws Exception {
		edt(() -> {
			JList<Integer> list = value("mainList");
			drag(list, at(list, 2, 11), at(list, 2, 19));
			assertEquals(line(2).substring(11, 19), invoke("selectedText", JList.class, list));
			assertEquals(2, list.getSelectedIndex());
			// over several lines, upwards
			drag(list, at(list, 4, 4), at(list, 2, 11));
			assertEquals(line(2).substring(11) + "\n" + line(3) + "\n" + line(4).substring(0, 4), invoke("selectedText", JList.class, list));
			assertEquals(3, list.getSelectedIndices().length);
			// moving with the keys drops the text selection: Ctrl + C copies lines again
			list.setSelectedIndex(9);
			assertNull(invoke("selectedText", JList.class, list));
			// a double click takes the word
			mouse(list, java.awt.event.MouseEvent.MOUSE_PRESSED, at(list, 2, 25), java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 2);
			String word = (String) invoke("selectedText", JList.class, list);
			assertTrue(word, line(2).contains(word) && word.matches("\\w+"));
			// a click on the line numbers selects the line only
			drag(list, new java.awt.Point(30, at(list, 5, 0).y), new java.awt.Point(30, at(list, 6, 0).y));
			assertNull(invoke("selectedText", JList.class, list));
			assertEquals(1, list.getSelectedIndices().length); // as before: a plain drag moves the selected line
			// shift + click extends the text from where it started
			drag(list, at(list, 2, 5), at(list, 2, 9));
			int shift = java.awt.event.InputEvent.BUTTON1_DOWN_MASK | java.awt.event.InputEvent.SHIFT_DOWN_MASK;
			mouse(list, java.awt.event.MouseEvent.MOUSE_PRESSED, at(list, 3, 4), shift, 1);
			mouse(list, java.awt.event.MouseEvent.MOUSE_RELEASED, at(list, 3, 4), java.awt.event.InputEvent.SHIFT_DOWN_MASK, 1);
			assertEquals(line(2).substring(5) + "\n" + line(3).substring(0, 4), invoke("selectedText", JList.class, list));
			return null;
		});
	}

	@Test
	public void selectedTextGoesToTheSearchAndToTheColorLabels() throws Exception {
		java.util.prefs.Preferences node = java.util.prefs.Preferences.userRoot().node("screept/test-logsearch-frame");
		try {
			Field history = LogSearchFrame.class.getDeclaredField("history");
			history.setAccessible(true);
			history.set(frame, new SearchHistory(node));
			edt(() -> {
				javax.swing.JTextField search = value("txtSearch");
				invoke("searchFor", String.class, "disk almost");
				assertEquals("\"disk almost\"", search.getText());
				invoke("excludeFromSearch", String.class, "full 13");
				assertEquals("\"disk almost\" -\"full 13\"", search.getText());
				invoke("searchFor", String.class, "-x (1)");
				assertEquals("-x \\(1\\)", search.getText());
				Method label = LogSearchFrame.class.getDeclaredMethod("label", String.class, java.awt.Color.class);
				label.setAccessible(true);
				label.invoke(frame, "WARN", java.awt.Color.CYAN);
				java.util.Map<String, java.awt.Color> labels = value("colorLabels");
				assertEquals(1, labels.size());
				JList<Integer> list = value("mainList");
				drag(list, at(list, 3, 11), at(list, 4, 30));
				javax.swing.JComponent content = (javax.swing.JComponent) frame.getContentPane();
				java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(content.getWidth(), content.getHeight(), java.awt.image.BufferedImage.TYPE_INT_RGB);
				content.paint(image.getGraphics()); // the renderer with selection and labels runs without errors
				javax.swing.JPopupMenu menu = (javax.swing.JPopupMenu) twoArgs("lineMenu", list, 4);
				assertTrue(menu.getComponentCount() >= 4);
				return null;
			});
		} finally {
			node.removeNode();
		}
	}

	private Object twoArgs(String name, JList<Integer> list, int row) throws Exception {
		Method m = LogSearchFrame.class.getDeclaredMethod(name, JList.class, int.class);
		m.setAccessible(true);
		return m.invoke(frame, list, row);
	}

	@Test
	public void theFileIsIndexedAndDescribed() throws Exception {
		LogFileIndex index = field("index");
		assertTrue(index.isComplete());
		assertEquals(totalLines, index.lineCount());
		assertEquals("app.log", ((javax.swing.JLabel) field("lblName")).getText());
		assertTrue(((javax.swing.JLabel) field("lblPath")).getText().endsWith("app.log"));
		assertEquals(log, (File) field("loadedFile"));
		assertTrue(frame.getTitle().contains("app.log"));
		assertEquals("a continuation line has the level of the line it continues", LogLevel.ERROR, LogLevel.level(index.levelByte(errorLines.get(0) + 1)));
	}

	@Test
	public void searchFindsExactlyTheMatchingLines() throws Exception {
		assertEquals("every error", errorLines.size(), searchText("ERROR"));
		int boom = searchText("boom");
		assertEquals(errorLines.size(), boom);
		assertEquals("text that is nowhere", 0, searchText("zzz-not-there"));
		int alice = 0;
		for (int i = 0; i < 1000; i++)
			if (line(i).contains("alice"))
				alice++;
		assertEquals("a plain word", alice, searchText("alice"));
	}

	@Test
	public void searchOptionsCaseWordAndRegex() throws Exception {
		int insensitive = searchText("boom");
		option("btnCase", true);
		assertEquals("match case: Boom is not boom", 0, searchText("Boom"));
		assertEquals(insensitive, searchText("boom"));
		option("btnCase", false);
		int fail = searchText("fail");
		option("btnWord", true);
		int word = searchText("fail");
		assertTrue("whole word finds fewer lines than the substring (" + word + " < " + fail + ")", word < fail);
		option("btnWord", false);
		option("btnRegex", true);
		int regex = searchText("user (alice|bob) logged");
		assertTrue(regex > 0);
		// a broken expression is reported and nothing is searched
		assertEquals(0, searchText("(unclosed"));
		assertTrue(((javax.swing.JLabel) field("lblStatus")).getText().length() > 0);
		option("btnRegex", false);
	}

	@Test
	public void levelFiltersAndJumps() throws Exception {
		assertTrue((Boolean) call("passes", 0));
		call("toggleLevel", LogLevel.ERROR, true); // only the errors
		assertTrue("error line passes", (Boolean) call("passes", errorLines.get(0)));
		assertFalse("an info line does not", (Boolean) call("passes", 0));
		call("toggleLevel", LogLevel.ERROR, true); // again: everything back
		assertTrue((Boolean) call("passes", 0));
		call("jumpToLevel", LogLevel.ERROR, true);
		assertTrue("the first jump lands on an error: " + currentLine(), errorLines.contains(currentLine()));
		int first = currentLine();
		call("jumpToLevel", LogLevel.ERROR, true);
		assertTrue(errorLines.contains(currentLine()) && currentLine() != first);
		call("jumpToLevel", LogLevel.ERROR, false);
		assertEquals(first, currentLine());
	}

	/** While typing every letter is a new search: each one moved to the next match, and the first line was never found */
	@Test
	public void searchingAgainStaysOnAMatchThatIsStillGood() throws Exception {
		call("showLine", 0, true);
		assertTrue(searchText("alice") > 1);
		assertEquals("the first line matches", 0, currentLine());
		for (String typed : new String[] { "b", "bo", "boo", "boom" }) {
			searchText(typed);
		}
		assertEquals(errorLines.get(0).intValue(), currentLine());
		call("jumpToMatch", true);
		assertEquals("Enter and F3 go on", errorLines.get(1).intValue(), currentLine());
		searchText("ERROR");
		assertEquals(errorLines.get(1).intValue(), currentLine());
	}

	@Test
	public void nextAndPreviousMatchWalkTheResults() throws Exception {
		assertEquals(errorLines.size(), searchText("boom"));
		call("showLine", 0, true);
		call("jumpToMatch", true);
		assertEquals(errorLines.get(0).intValue(), currentLine());
		call("jumpToMatch", true);
		assertEquals(errorLines.get(1).intValue(), currentLine());
		call("jumpToMatch", false);
		assertEquals(errorLines.get(0).intValue(), currentLine());
		call("jumpToMatch", false);
		assertEquals("wraps to the last match", errorLines.get(errorLines.size() - 1).intValue(), currentLine());
	}

	@Test
	public void bookmarksAreToggledAndVisited() throws Exception {
		call("toggleBookmark", 10);
		call("toggleBookmark", 40);
		java.util.TreeSet<?> marks = field("bookmarks");
		assertEquals(2, marks.size());
		call("showLine", 0, true);
		call("jumpToBookmark", true);
		assertEquals("marks " + marks + " model " + ((JList<?>) field("mainList")).getModel().getSize(), 10, currentLine());
		call("jumpToBookmark", true);
		assertEquals(40, currentLine());
		call("jumpToBookmark", false);
		assertEquals(10, currentLine());
		call("toggleBookmark", 10);
		assertEquals(1, marks.size());
		call("toggleBookmark", 100000); // outside the file: ignored
		assertEquals(1, marks.size());
	}

	@Test
	public void zoomChangesTheFontWithinLimits() throws Exception {
		int before = (Integer) field("fontSize");
		call("zoom", 1);
		int bigger = (Integer) field("fontSize");
		assertTrue(bigger > before);
		for (int i = 0; i < 60; i++)
			call("zoom", -1);
		int smallest = (Integer) field("fontSize");
		assertTrue("lower limit " + smallest, smallest > 0 && smallest < before);
		for (int i = 0; i < 100; i++)
			call("zoom", 1);
		assertTrue("upper limit " + field("fontSize"), (Integer) field("fontSize") < 100);
	}

	@Test
	public void contextLinesAroundMatches() throws Exception {
		assertEquals(errorLines.size(), searchText("boom"));
		Field ctx = LogSearchFrame.class.getDeclaredField("context");
		ctx.setAccessible(true);
		ctx.setInt(frame, 2);
		Object grep = field("grepModel");
		Method reset = grep.getClass().getDeclaredMethod("reset");
		reset.setAccessible(true);
		edt(new Callable<Void>() {
			@Override
			public Void call() throws Exception {
				return null;
			}
		});
		reset.invoke(grep);
		call("refresh");
		Thread.sleep(300);
		flush();
		JList<?> list = field("matchList");
		assertTrue("context adds lines to the result list: " + list.getModel().getSize(), list.getModel().getSize() > errorLines.size());
	}

	@Test
	public void followsAFileThatGrows() throws Exception {
		LogFileIndex before = field("index");
		int lines = before.lineCount();
		try (FileOutputStream out = new FileOutputStream(log, true)) {
			out.write("2026-01-05 12:00:00,000 ERROR late failure one\n2026-01-05 12:00:01,000 INFO done\n".getBytes(StandardCharsets.UTF_8));
		}
		long end = System.currentTimeMillis() + 10000;
		LogFileIndex index = before;
		while (System.currentTimeMillis() < end && index.lineCount() < lines + 2) {
			call("checkFileChanges");
			index = field("index");
			Thread.sleep(100);
		}
		assertEquals("the two new lines are followed", lines + 2, ((LogFileIndex) field("index")).lineCount());
		assertEquals("and found by a new search", 1, searchText("late failure"));
		call("reloadFromDisk", true);
		waitIndexed(lines + 2);
	}

	@Test
	public void tabContentOffersTheViewerToTheTabs() throws Exception {
		gui.commons.tabs.TabContent tab = edt(new Callable<gui.commons.tabs.TabContent>() {
			@Override
			public gui.commons.tabs.TabContent call() {
				return LogSearchFrame.createTabContent(log);
			}
		});
		assertNotNull(tab.getComponent());
		assertEquals(log, tab.getFile());
		assertFalse(tab.isModified());
		assertTrue(tab.getTitle().contains("app.log"));
		assertTrue(tab.confirmClose(null));
		tab.onSelected();
		tab.dispose();
	}

	/** The hidden window the tab is made from has to go with the tab: one for every log opened would stay until the exit */
	@Test
	public void closedTabLeavesNoHiddenWindow() throws Exception {
		final List<java.lang.ref.WeakReference<java.awt.Window>> made = new ArrayList<java.lang.ref.WeakReference<java.awt.Window>>();
		edt(new Callable<Void>() {
			@Override
			public Void call() {
				List<java.awt.Window> before = Arrays.asList(java.awt.Window.getWindows());
				gui.commons.tabs.TabContent tab = LogSearchFrame.createTabContent(log);
				for (java.awt.Window window : java.awt.Window.getWindows()) {
					if (!before.contains(window)) {
						made.add(new java.lang.ref.WeakReference<java.awt.Window>(window));
					}
				}
				tab.dispose();
				return null;
			}
		});
		assertFalse(made.isEmpty());
		boolean held = true;
		for (int i = 0; i < 50 && held; i++) {
			System.gc();
			Thread.sleep(100);
			held = false;
			for (java.lang.ref.WeakReference<java.awt.Window> window : made) {
				held |= window.get() != null;
			}
		}
		assertFalse("the hidden window is still in memory", held);
	}
}
