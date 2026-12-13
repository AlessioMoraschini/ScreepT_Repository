package gui.texteditor.commons.diff;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.io.File;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.texteditor.commons.om.TabTextEditorObject;
import gui.texteditor.commons.tabbededitor.IChangeMonManager;
import gui.texteditor.commons.tabbededitor.ITabsManager;
import initializer.configs.impl.INItializer;
import various.common.light.om.ICommonShortcuts;

/** The marks kept, faded, after a save: dropped by the first edit and by a reload. Headless: the tab is never shown. */
public class DiffGutterTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private TabTextEditorObject tab;
	private File file;

	/** Every method answers with the default of its return type: enough for collaborators that do nothing */
	@SuppressWarnings("unchecked")
	private static <T> T stub(Class<T> type) {
		return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, (proxy, method, args) -> {
			Class<?> rt = method.getReturnType();
			return rt == boolean.class ? (Object) false : rt == int.class ? (Object) 0 : rt == long.class ? (Object) 0L : null;
		});
	}

	@Before
	public void setUp() throws Exception {
		File ini = tmp.newFile("test.ini");
		INItializer conf = new INItializer();
		conf.setIniFile(new org.ini4j.Wini(ini));
		conf.setIniReadFile(new org.ini4j.Wini(ini));
		file = tmp.newFile("saved.txt");
		saveOnDisk("one\ntwo\nthree");
		SwingUtilities.invokeAndWait(() -> {
			tab = new TabTextEditorObject(stub(ITabsManager.class), file, "", null, conf, stub(IChangeMonManager.class),
					stub(ICommonShortcuts.class));
			tab.encoding = "UTF-8";
			tab.textArea.setText("one\ntwo\nthree");
		});
	}

	@After
	public void tearDown() throws Exception {
		SwingUtilities.invokeAndWait(() -> { });
	}

	private void saveOnDisk(String text) throws Exception {
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
	}

	private void onEdt(Runnable action) throws Exception {
		SwingUtilities.invokeAndWait(action);
	}

	/** Edits the text and waits for the marks of the worker */
	private LineDiff.Result editAndAwaitMarks(String text) throws Exception {
		onEdt(() -> tab.textArea.setText(text));
		for (int i = 0; i < 250; i++) {
			onEdt(tab.diffGutter::refresh);
			Thread.sleep(20);
			onEdt(() -> { });
			if (tab.diffGutter.getResult() != null) {
				return tab.diffGutter.getResult();
			}
		}
		throw new AssertionError("diff not computed in time");
	}

	/** The strip with line numbers and bookmarks belongs to the text: it must disappear with a viewer in the tab */
	@Test
	public void viewerTabHasNoLineNumberStrip() throws Exception {
		onEdt(() -> {
			gui.texteditor.commons.om.EditorExtras.installBookmarks(tab.currentScrollPane);
			assertNotNull(tab.currentScrollPane.getRowHeader().getView());
			tab.embedViewer(viewerStub());
			javax.swing.JViewport strip = tab.currentScrollPane.getRowHeader();
			assertNull(strip == null ? null : strip.getView());
			tab.releaseViewer();
			assertNotNull(tab.currentScrollPane.getRowHeader().getView());
		});
	}

	private static gui.commons.tabs.TabContent viewerStub() {
		final javax.swing.JPanel panel = new javax.swing.JPanel();
		return (gui.commons.tabs.TabContent) Proxy.newProxyInstance(gui.commons.tabs.TabContent.class.getClassLoader(),
				new Class<?>[] { gui.commons.tabs.TabContent.class }, (proxy, method, args) -> {
					if ("getComponent".equals(method.getName())) {
						return panel;
					}
					return method.getReturnType() == boolean.class ? (Object) false : null;
				});
	}

	@Test
	public void unsavedChangesAreMarksNotFaded() throws Exception {
		assertNotNull(editAndAwaitMarks("one\nTWO\nthree"));
		assertNull(tab.diffGutter.getFaded());
	}

	@Test
	public void saveKeepsTheShownMarksFaded() throws Exception {
		LineDiff.Result shown = editAndAwaitMarks("one\nTWO\nthree");
		saveOnDisk("one\nTWO\nthree");
		onEdt(tab.diffGutter::saved);

		assertSame(shown, tab.diffGutter.getFaded());
		assertNull("the text is the saved one: no full marks", tab.diffGutter.getResult());
	}

	@Test
	public void saveWithoutMarksKeepsTheFadedOnesOfTheLastSave() throws Exception {
		LineDiff.Result shown = editAndAwaitMarks("one\nTWO\nthree");
		saveOnDisk("one\nTWO\nthree");
		onEdt(tab.diffGutter::saved);
		onEdt(tab.diffGutter::saved);

		assertSame(shown, tab.diffGutter.getFaded());
	}

	@Test
	public void firstEditAfterTheSaveDropsTheFadedMarks() throws Exception {
		editAndAwaitMarks("one\nTWO\nthree");
		saveOnDisk("one\nTWO\nthree");
		onEdt(tab.diffGutter::saved);
		assertNotNull(tab.diffGutter.getFaded());

		onEdt(() -> tab.textArea.append("\nfour"));

		assertNull(tab.diffGutter.getFaded());
	}

	@Test
	public void removalOfTextAlsoDropsTheFadedMarks() throws Exception {
		editAndAwaitMarks("one\nTWO\nthree");
		saveOnDisk("one\nTWO\nthree");
		onEdt(tab.diffGutter::saved);

		onEdt(() -> tab.textArea.replaceRange("", 0, 1));

		assertNull(tab.diffGutter.getFaded());
	}

	@Test
	public void refreshAfterAReloadResetsTheFadedMarks() throws Exception {
		editAndAwaitMarks("one\nTWO\nthree");
		saveOnDisk("one\nTWO\nthree");
		onEdt(tab.diffGutter::saved);
		assertNotNull(tab.diffGutter.getFaded());

		onEdt(tab.diffGutter::refresh);

		assertNull(tab.diffGutter.getFaded());
	}

	/**
	 * The real case: a CRLF file loaded as the editor does, a space typed at the end of a line (End key: before the \n).
	 * The line must be marked modified, no line added, and the saved text must keep its 3 lines.
	 */
	@Test
	public void spaceTypedAtTheEndOfACrlfLineMarksOnlyThatLine() throws Exception {
		Files.write(file.toPath(), "one\r\ntwo\r\nthree\r\n".getBytes(StandardCharsets.UTF_8));
		onEdt(() -> {
			tab.textArea.setText("");
			various.common.light.files.FileWorker.appendFileTxtArea(file, tab.textArea, true,
					various.common.light.utility.string.StringWorker.EOL.LF, "UTF-8");
		});
		assertFalse("the document holds only \\n", tab.textArea.getText().contains("\r"));
		onEdt(() -> {
			try {
				int endOfFirstLine = tab.textArea.getLineEndOffset(0) - 1; // where the End key puts the caret
				tab.textArea.getDocument().insertString(endOfFirstLine, " ", null);
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		});
		LineDiff.Result marks = null;
		for (int i = 0; i < 250 && marks == null; i++) {
			onEdt(tab.diffGutter::refresh);
			Thread.sleep(20);
			onEdt(() -> { });
			marks = tab.diffGutter.getResult();
		}
		assertNotNull("diff not computed in time", marks);
		assertEquals(LineDiff.MODIFIED, marks.marks[0]);
		for (int line = 1; line < marks.marks.length; line++) {
			assertEquals("line " + line, LineDiff.NONE, marks.marks[line]);
		}
		String saved = various.common.light.utility.string.StringWorker.normalizeStringToEol(tab.textArea.getText(),
				various.common.light.utility.string.StringWorker.EOL.CRLF);
		assertEquals("one \r\ntwo\r\nthree\r\n", saved);
	}

	/** Marks of a file loaded as the editor does, after typing at the end of its first line */
	private LineDiff.Result marksOfAnEditOnTheFirstLine(String onDisk) throws Exception {
		saveOnDisk(onDisk);
		onEdt(() -> {
			tab.textArea.setText("");
			various.common.light.files.FileWorker.appendFileTxtArea(file, tab.textArea, true,
					various.common.light.utility.string.StringWorker.EOL.LF, "UTF-8");
			tab.textArea.insert("x", tab.textArea.getText().indexOf('\n'));
		});
		LineDiff.Result marks = null;
		for (int i = 0; i < 250 && marks == null; i++) {
			onEdt(tab.diffGutter::refresh);
			Thread.sleep(20);
			onEdt(() -> { });
			marks = tab.diffGutter.getResult();
		}
		assertNotNull("diff not computed in time", marks);
		return marks;
	}

	private static void assertOnlyFirstLineModified(LineDiff.Result marks) {
		assertEquals(LineDiff.MODIFIED, marks.marks[0]);
		for (int line = 1; line < marks.marks.length; line++) {
			assertEquals("line " + line, LineDiff.NONE, marks.marks[line]);
		}
	}

	@Test
	public void fileWithoutFinalLineBreakHasNoMarkOnTheLastLine() throws Exception {
		assertOnlyFirstLineModified(marksOfAnEditOnTheFirstLine("one\ntwo\nthree"));
		assertOnlyFirstLineModified(marksOfAnEditOnTheFirstLine("one\r\ntwo\r\nthree"));
	}

	@Test
	public void bomIsNotAChangeOfTheFirstLine() throws Exception {
		saveOnDisk("\uFEFFone\ntwo\n");
		onEdt(() -> tab.textArea.setText("\uFEFFone\nTWO\n"));
		LineDiff.Result marks = editAndAwaitMarks("\uFEFFone\nTWO\n");
		assertEquals(LineDiff.NONE, marks.marks[0]);
		assertEquals(LineDiff.MODIFIED, marks.marks[1]);
	}

	/** After a save the document and the file are the same, with no final line break on both sides */
	@Test
	public void savedTextWithoutFinalLineBreakShowsNoRemovedLine() throws Exception {
		LineDiff.Result marks = editAndAwaitMarks("one\nTWO\nthree");
		for (boolean removed : marks.removedBefore) {
			assertFalse(removed);
		}
	}
}
