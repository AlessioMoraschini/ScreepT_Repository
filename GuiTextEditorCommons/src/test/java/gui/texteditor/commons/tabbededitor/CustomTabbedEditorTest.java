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
package gui.texteditor.commons.tabbededitor;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.commons.dialogutils.JOptionHelperExtended;
import gui.texteditor.commons.diff.LineDiff;
import gui.texteditor.commons.encrypted.EncryptedFileSupport;
import gui.texteditor.commons.om.TabTextEditorObject;
import various.common.light.utility.string.StringWorker;
import initializer.configs.impl.INItializer;

/**
 * The tabbed editor driven with a stand-in owner: tabs, text, saving and the rules of the encrypted tabs (never written in plain
 * form, never reloaded from the encrypted bytes, secrets wiped on close).
 */
public class CustomTabbedEditorTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private CustomTabbedEditor editor;
	private EncryptedFileSupport support;
	private final List<String> warnings = new ArrayList<String>();
	private final List<String> questions = new ArrayList<String>();
	private volatile boolean reloadAnswer = true;
	/** Indexes of the tabs the stand-in user keeps when asked to close them */
	private final java.util.Set<Integer> keptOnClose = new java.util.HashSet<Integer>();
	/** The owner lets the tab switch refresh the current tab (off: the selection changes, the current tab object does not) */
	private volatile boolean refreshEnabled;

	/** Every method answers with the default of its return type (false, 0, null): enough for an owner that does nothing */
	@SuppressWarnings("unchecked")
	private static <T> T stub(Class<T> type, final InvocationHandler special) {
		return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, (proxy, method, args) -> {
			if (special != null) {
				Object r = special.invoke(proxy, method, args);
				if (r != NO_ANSWER) {
					return r;
				}
			}
			Class<?> rt = method.getReturnType();
			if (rt == boolean.class) {
				return false;
			} else if (rt == int.class) {
				return 0;
			} else if (rt == long.class) {
				return 0L;
			}
			return null;
		});
	}

	private static final Object NO_ANSWER = new Object();

	private static class FakeBinding implements EncryptedFileSupport.Binding {
		final List<String> writes = new ArrayList<String>();
		boolean closed;
		boolean failNext;

		@Override
		public void write(String text, File target) throws IOException {
			if (failNext) {
				failNext = false;
				throw new IOException("disk full");
			}
			writes.add(text);
			// a real binding encrypts: here the file gets a marker that is not the text
			Files.write(target.toPath(), ("ENC:" + new StringBuilder(text).reverse()).getBytes(StandardCharsets.UTF_8));
		}

		@Override
		public String describe() {
			return "fake";
		}

		@Override
		public void close() {
			closed = true;
		}
	}

	private FakeBinding lastBinding;
	private final AtomicInteger opened = new AtomicInteger();

	@Before
	public void setUp() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		// the limits are filled at start-up: at 0 every file would count as "too big" and the LogSearch question would appear
		// filled at start-up too: the tab header needs it
		resources.GeneralConfig.BUTTON_TAB_HEAD_FONT = new java.awt.Font("Dialog", java.awt.Font.PLAIN, 12);
		resources.GeneralConfig.MAX_FILE_SIZE_TXT_EDITOR_KB = 1024 * 20;
		resources.GeneralConfig.MAX_TEXT_EDITOR_SAFE_LINES = 1000000;
		support = new EncryptedFileSupport() {
			@Override
			public boolean isEncrypted(File file) {
				try {
					return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).startsWith("ENC:");
				} catch (IOException e) {
					return false;
				}
			}

			@Override
			public Opened open(File file) {
				opened.incrementAndGet();
				lastBinding = new FakeBinding();
				return new Opened(file.getName().startsWith("crlf") ? "first\r\nsecond\r\n" : "decrypted text of " + file.getName(), lastBinding);
			}
		};
		final JTextField target = new JTextField();
		ITabbedEditorOwner owner = stub(ITabbedEditorOwner.class, (proxy, method, args) -> {
			switch (method.getName()) {
			case "getNewFileStringTarget":
				return target;
			case "getEncryptedFileSupport":
				return support;
			case "askBeforeRemove":
				return !keptOnClose.contains(args[0]);
			case "isEnabledRefresh":
				return refreshEnabled;
			case "getShortcutManager":
				return stub(various.common.light.om.ICommonShortcuts.class, null);
			case "getAdditionalConditionBeforeUpdateOnDocumentEvent":
				return true;
			default:
				return NO_ANSWER;
			}
		});
		SwingUtilities.invokeAndWait(() -> {
			editor = new CustomTabbedEditor(new javax.swing.JFrame(), conf(), owner);
			editor.dialogHelper = new JOptionHelperExtended(null, false) {
				@Override
				public void warn(String msg, String title) {
					warnings.add(msg);
				}

				@Override
				public boolean yesOrNo(String msg, String title) {
					questions.add(msg);
					return reloadAnswer;
				}
			};
			editor.addTab(null); // the application always starts with one empty tab
		});
	}

	/** A configuration bound to a temporary ini: the user's one is never touched */
	private INItializer conf() {
		try {
			File ini = new File(tmp.newFolder(), "test.ini");
			ini.createNewFile();
			INItializer conf = new INItializer();
			conf.setIniFile(new org.ini4j.Wini(ini));
			conf.setIniReadFile(new org.ini4j.Wini(ini));
			return conf;
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	private TabTextEditorObject open(File f) throws Exception {
		SwingUtilities.invokeAndWait(() -> editor.loadFile(f));
		SwingUtilities.invokeAndWait(() -> { });
		return editor.loadedTabObj;
	}

	private File write(String name, String content) throws Exception {
		File f = new File(tmp.newFolder(), name);
		Files.write(f.toPath(), content.getBytes(StandardCharsets.UTF_8));
		return f;
	}

	// ------------------------------------------------------------------ changes made by other programs

	/** As the focus on the text does, once the event had the time to arrive */
	private int questionsAtNextFocus() throws Exception {
		questions.clear();
		Thread.sleep(400);
		SwingUtilities.invokeAndWait(() -> {
			try {
				editor.changeMonManager.checkAndAdviceIfCurrentChanged(true, true);
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		});
		return questions.size();
	}

	@Test
	public void attributesOrDateAloneAreNotAChange() throws Exception {
		File f = write("cloud.txt", "same");
		open(f);
		for (int focus = 0; focus < 3; focus++) {
			if (File.separatorChar == '\\') {
				Files.setAttribute(f.toPath(), "dos:archive", focus % 2 == 1); // what a cloud client does after a sync
			}
			assertEquals("attributes, focus " + focus, 0, questionsAtNextFocus());
		}
		assertTrue(f.setLastModified(f.lastModified() - 60000));
		assertEquals("date", 0, questionsAtNextFocus());
		Files.write(f.toPath(), "same".getBytes(StandardCharsets.UTF_8));
		assertEquals("same content written again", 0, questionsAtNextFocus());
		Files.delete(f.toPath());
		Files.write(f.toPath(), "same".getBytes(StandardCharsets.UTF_8));
		assertEquals("replaced with the same content", 0, questionsAtNextFocus());
		assertFalse(editor.loadedTabObj.unsaved);
	}

	@Test
	public void aRealChangeIsAskedOnceAndReloaded() throws Exception {
		File f = write("real.txt", "one");
		open(f);
		Files.write(f.toPath(), "two".getBytes(StandardCharsets.UTF_8)); // same length
		assertEquals(1, questionsAtNextFocus());
		assertEquals("two", editor.loadedTabObj.textArea.getText().trim());
		assertEquals(0, questionsAtNextFocus());
		Files.delete(f.toPath());
		Files.write(f.toPath(), "three".getBytes(StandardCharsets.UTF_8));
		assertEquals("replaced with another content", 1, questionsAtNextFocus());
		assertEquals("three", editor.loadedTabObj.textArea.getText().trim());
	}

	@Test
	public void aRefusedChangeIsNotAskedAgainButTheNextOneIs() throws Exception {
		File f = write("refused.txt", "mine");
		open(f);
		reloadAnswer = false;
		Files.write(f.toPath(), "theirs".getBytes(StandardCharsets.UTF_8));
		assertEquals(1, questionsAtNextFocus());
		assertTrue("the text differs from the file", editor.loadedTabObj.unsaved);
		assertTrue(f.setLastModified(f.lastModified() - 60000));
		assertEquals(0, questionsAtNextFocus());
		Files.write(f.toPath(), "theirs again".getBytes(StandardCharsets.UTF_8));
		assertEquals(1, questionsAtNextFocus());
	}

	@Test
	public void afterASaveTheCloudClientDoesNotAskAnything() throws Exception {
		File f = write("saved.txt", "old");
		TabTextEditorObject tab = open(f);
		SwingUtilities.invokeAndWait(() -> assertTrue(editor.writeTabToFile(tab, "new text", f)));
		assertEquals(0, questionsAtNextFocus());
		assertTrue(f.setLastModified(f.lastModified() - 60000));
		assertEquals(0, questionsAtNextFocus());
	}

	@Test
	public void aDeletedFileIsStillAsked() throws Exception {
		File f = write("gone.txt", "x");
		open(f);
		Files.delete(f.toPath());
		assertEquals(1, questionsAtNextFocus());
	}

	// ------------------------------------------------------------------ tabs restored at start (lazy)

	@Test
	public void lazyTabReadsItsFileOnlyWhenShown() throws Exception {
		File f = write("lazy.txt", "late\ncontent");
		final TabTextEditorObject[] lazy = new TabTextEditorObject[1];
		int before = editor.mainTabList.getSelectedIndex();
		SwingUtilities.invokeAndWait(() -> lazy[0] = editor.addLazyTab(f, null));
		assertNotNull(lazy[0]);
		assertEquals("added, but the one in front does not change", before, editor.mainTabList.getSelectedIndex());
		assertTrue(lazy[0].isLazyPending());
		assertEquals("", lazy[0].textArea.getText());
		assertEquals(f, lazy[0].loadedFile);
		assertEquals(f.getName(), editor.mainTabList.getTitleAt(editor.mainTabList.getTabCount() - 1));

		SwingUtilities.invokeAndWait(() -> editor.mainTabList.setSelectedIndex(editor.mainTabList.getTabCount() - 1));
		assertFalse(lazy[0].isLazyPending());
		assertEquals("late\ncontent", lazy[0].textArea.getText().replace("\r\n", "\n").trim());
		assertFalse("loading a file is not an edit", lazy[0].unsaved);
		assertEquals(f, lazy[0].loadedFile);
	}

	@Test
	public void lazyTabStaysEmptyWhileTheRestoreIsDeferred() throws Exception {
		File f = write("deferred.txt", "x");
		final TabTextEditorObject[] lazy = new TabTextEditorObject[1];
		SwingUtilities.invokeAndWait(() -> {
			editor.lazyLoadDeferred = true;
			lazy[0] = editor.addLazyTab(f, null);
			editor.mainTabList.setSelectedIndex(editor.mainTabList.getTabCount() - 1);
		});
		assertTrue("shown during the restore: still not read", lazy[0].isLazyPending());
		SwingUtilities.invokeAndWait(() -> {
			editor.lazyLoadDeferred = false;
			editor.loadLazyContent(editor.mainTabList.getSelectedIndex());
		});
		assertFalse(lazy[0].isLazyPending());
		assertEquals("x", lazy[0].textArea.getText().replace("\r\n", "\n").trim());
	}

	@Test
	public void lazyTabCanBeClosedWithoutEverReadingIt() throws Exception {
		File f = write("never.txt", "never read");
		final TabTextEditorObject[] lazy = new TabTextEditorObject[1];
		SwingUtilities.invokeAndWait(() -> lazy[0] = editor.addLazyTab(f, null));
		int tabs = editor.mainTabList.getTabCount();
		SwingUtilities.invokeAndWait(() -> editor.removeTab(tabs - 1));
		SwingUtilities.invokeAndWait(() -> { });
		assertEquals(tabs - 1, editor.mainTabList.getTabCount());
		assertTrue("never loaded", lazy[0].isLazyPending());
	}

	@Test
	public void lazyImageTabOpensInThePanelNotInTheImageWindow() throws Exception {
		gui.commons.tabs.TabImplementors.register(new gui.commons.imagestudio.ImageStudioTabImplementor());
		java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(40, 30, java.awt.image.BufferedImage.TYPE_INT_RGB);
		File f = new File(tmp.newFolder(), "pic.png");
		javax.imageio.ImageIO.write(img, "png", f);
		final TabTextEditorObject[] lazy = new TabTextEditorObject[1];
		// the viewer of the tab was not saved (null): the image still goes to the viewer chosen for images
		SwingUtilities.invokeAndWait(() -> lazy[0] = editor.addLazyTab(f, null));
		SwingUtilities.invokeAndWait(() -> editor.mainTabList.setSelectedIndex(editor.mainTabList.getTabCount() - 1));
		assertTrue("the image is shown by the viewer panel of the tab", lazy[0].isEmbeddedViewer());
		assertEquals(gui.commons.imagestudio.ImageStudioTabImplementor.ID, lazy[0].viewerId);

		// "Open with" the same viewer: the tab that is there, not a second one
		int tabs = editor.mainTabList.getTabCount();
		SwingUtilities.invokeAndWait(() -> assertTrue(editor.openViewerById(gui.commons.imagestudio.ImageStudioTabImplementor.ID, f)));
		assertEquals(tabs, editor.mainTabList.getTabCount());
	}

	@Test
	public void encryptedFileIsNotAddedAsLazyTab() throws Exception {
		File f = write("secret.scp", "ENC:abc");
		int tabs = editor.mainTabList.getTabCount();
		final TabTextEditorObject[] lazy = new TabTextEditorObject[1];
		SwingUtilities.invokeAndWait(() -> lazy[0] = editor.addLazyTab(f, null));
		assertNull(lazy[0]);
		assertEquals(tabs, editor.mainTabList.getTabCount());
	}

	// ------------------------------------------------------------------ plain tabs

	@Test
	public void plainFileOpensWithItsText() throws Exception {
		File f = write("plain.txt", "hello\nworld");
		TabTextEditorObject tab = open(f);
		assertEquals(f, tab.loadedFile);
		assertEquals("hello\nworld", tab.textArea.getText().replace("\r\n", "\n").trim());
		assertFalse(tab.isEncrypted());
		assertFalse(tab.unsaved);
	}

	@Test
	public void newEmptyTabHasNoFile() throws Exception {
		int before = editor.mainTabList.getTabCount();
		SwingUtilities.invokeAndWait(() -> editor.addTab(null));
		assertEquals(before + 1, editor.mainTabList.getTabCount());
		assertNull(editor.loadedTabObj.loadedFile);
		assertEquals("", editor.loadedTabObj.textArea.getText());
	}

	@Test
	public void writeTabToFileWritesPlainTextForAPlainTab() throws Exception {
		File f = write("p.txt", "old");
		TabTextEditorObject tab = open(f);
		assertTrue(editor.writeTabToFile(tab, "new content", f));
		assertEquals("new content", new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
	}

	// ------------------------------------------------------------------ encoding of the files

	private static final String ACCENTED = "caff\u00e8 \u20ac \u201cok\u201d pi\u00f9";

	private File writeBytes(String name, byte[] content) throws Exception {
		File f = new File(tmp.newFolder(), name);
		Files.write(f.toPath(), content);
		return f;
	}

	@Test
	public void legacyFileIsReadAndSavedAsLegacyWhenDetectionIsOn() throws Exception {
		java.nio.charset.Charset cp1252 = java.nio.charset.Charset.forName("windows-1252");
		File f = writeBytes("legacy.txt", ACCENTED.getBytes(cp1252));
		TabTextEditorObject tab = open(f);
		assertEquals("windows-1252", tab.encoding);
		assertEquals(ACCENTED, tab.textArea.getText().replace("\r\n", "\n"));
		assertTrue(editor.writeTabToFile(tab, ACCENTED + " ancora", f));
		assertArrayEquals("saved with the encoding it was read with", (ACCENTED + " ancora").getBytes(cp1252), Files.readAllBytes(f.toPath()));
	}

	@Test
	public void utf8AndBomFilesKeepTheirBytes() throws Exception {
		File f = writeBytes("u8.txt", ACCENTED.getBytes(StandardCharsets.UTF_8));
		TabTextEditorObject tab = open(f);
		assertEquals("UTF-8", tab.encoding);
		assertTrue(tab.textArea.getText().startsWith(ACCENTED));
		assertTrue(editor.writeTabToFile(tab, ACCENTED, f));
		assertArrayEquals(ACCENTED.getBytes(StandardCharsets.UTF_8), Files.readAllBytes(f.toPath()));

		byte[] utf16 = ("\ufeff" + ACCENTED).getBytes(StandardCharsets.UTF_16LE);
		File g = writeBytes("u16.txt", utf16);
		TabTextEditorObject tab16 = open(g);
		assertEquals("UTF-16LE", tab16.encoding);
		assertTrue(tab16.textArea.getText().contains(ACCENTED));
		assertTrue(editor.writeTabToFile(tab16, "\ufeff" + ACCENTED, g));
		assertArrayEquals("byte order mark included", utf16, Files.readAllBytes(g.toPath()));
	}

	@Test
	public void withDetectionOffTheFixedEncodingIsUsed() throws Exception {
		java.nio.charset.Charset cp1252 = java.nio.charset.Charset.forName("windows-1252");
		editor.currentConfiguration.getTextEditorOpt().autoDetectEncoding = false;
		File f = writeBytes("fixed.txt", ACCENTED.getBytes(cp1252));
		TabTextEditorObject tab = open(f);
		assertEquals("UTF-8", tab.encoding);
		assertTrue("read as UTF-8 the legacy bytes are not valid", tab.textArea.getText().indexOf('\ufffd') >= 0);

		editor.currentConfiguration.getGenOpt().setCharset("windows-1252");
		File g = writeBytes("fixed2.txt", ACCENTED.getBytes(cp1252));
		TabTextEditorObject tab2 = open(g);
		assertEquals("windows-1252", tab2.encoding);
		assertTrue(tab2.textArea.getText().startsWith(ACCENTED));
	}

	@Test
	public void plainAsciiTakesTheEncodingOfThePreferences() throws Exception {
		editor.currentConfiguration.getGenOpt().setCharset("ISO-8859-1");
		TabTextEditorObject tab = open(write("ascii.txt", "only ascii"));
		assertEquals("ISO-8859-1", tab.encoding);
		// a new tab has no file to read: it keeps no encoding, the default one of the application is used when it is saved
		SwingUtilities.invokeAndWait(() -> editor.addTab(null));
		SwingUtilities.invokeAndWait(() -> { });
		assertEquals(null, editor.loadedTabObj.encoding);
	}

	@Test
	public void saveAllKeepsTheLineEndingOfTheFileUnlessTheOptionIsOff() throws Exception {
		editor.currentConfiguration.getTextEditorOpt().keepOriginalEol = true;
		File f = writeBytes("unix.txt", "a\nb\n".getBytes(StandardCharsets.UTF_8));
		TabTextEditorObject tab = open(f);
		assertEquals(StringWorker.EOL.LF, tab.eol);
		SwingUtilities.invokeAndWait(() -> tab.textArea.setText("a\r\nb\r\nc"));
		tab.unsaved = true;
		assertTrue(editor.saveAllUnsavedExisting());
		assertArrayEquals("a\nb\nc".getBytes(StandardCharsets.UTF_8), Files.readAllBytes(f.toPath()));

		editor.currentConfiguration.getTextEditorOpt().keepOriginalEol = false;
		assertEquals(StringWorker.EOL.defaultEol, editor.eolFor(tab));
	}

	@Test
	public void aNewFileKeepsTheLineEndingItWasCreatedWith() throws Exception {
		editor.currentConfiguration.getTextEditorOpt().keepOriginalEol = true;
		SwingUtilities.invokeAndWait(() -> editor.addTab(null));
		TabTextEditorObject tab = editor.loadedTabObj;
		File f = new File(tmp.newFolder(), "new.txt");
		assertTrue(editor.writeTabToFile(tab, "a\rb\r", f));
		assertEquals(StringWorker.EOL.CR, editor.eolFor(tab));
		assertEquals(System.getProperty("file.encoding"), tab.encoding);
	}

	@Test
	public void convertedAndReopenedEncodingsStayWithTheTab() throws Exception {
		File f = writeBytes("convert.txt", ACCENTED.getBytes(StandardCharsets.UTF_8));
		TabTextEditorObject tab = open(f);
		SwingUtilities.invokeAndWait(() -> EncodingActions.convert(editor, tab, "windows-1252"));
		assertTrue("the file changes only when saved", tab.unsaved);
		assertArrayEquals(ACCENTED.getBytes(StandardCharsets.UTF_8), Files.readAllBytes(f.toPath()));
		assertTrue(editor.writeTabToFile(tab, ACCENTED, f));
		assertArrayEquals(ACCENTED.getBytes(java.nio.charset.Charset.forName("windows-1252")), Files.readAllBytes(f.toPath()));
		assertEquals("windows-1252", tab.forcedEncoding);

		tab.unsaved = false;
		SwingUtilities.invokeAndWait(() -> EncodingActions.reopen(editor, tab, "ISO-8859-1"));
		SwingUtilities.invokeAndWait(() -> { });
		assertEquals("ISO-8859-1", tab.encoding);
		assertFalse(tab.unsaved);
		assertTrue("the encoding of the preferences never changes", "UTF-8".equals(editor.currentConfiguration.getGenOpt().getCharset()));
	}

	// ------------------------------------------------------------------ encrypted tabs

	@Test
	public void encryptedFileOpensDecryptedAndBound() throws Exception {
		File f = write("secret.scp2", "ENC:garbage");
		TabTextEditorObject tab = open(f);
		assertEquals(1, opened.get());
		assertTrue(tab.isEncrypted());
		assertEquals(f, tab.loadedFile);
		assertEquals("decrypted text of secret.scp2", tab.textArea.getText());
		assertFalse("just opened: nothing to save", tab.unsaved);
	}

	@Test
	public void encryptedWindowsTextHasNoCarriageReturnInTheEditor() throws Exception {
		TabTextEditorObject tab = open(write("crlf.scp2", "ENC:garbage"));
		assertEquals("first\nsecond\n", tab.textArea.getText());
		assertEquals(various.common.light.utility.string.StringWorker.normalizeStringToEol("a\r\nb", editor.eolFor(tab)),
				various.common.light.utility.string.StringWorker.normalizeStringToEol("a\nb", editor.eolFor(tab)));
	}

	@Test
	public void encryptedFileIsNeverShownAsText() throws Exception {
		File f = write("again.scp2", "ENC:garbage");
		int before = editor.mainTabList.getTabCount();
		final TabTextEditorObject[] t = new TabTextEditorObject[1];
		SwingUtilities.invokeAndWait(() -> t[0] = editor.addTab(f));
		assertNull("addTab refuses the encrypted bytes", t[0]);
		assertEquals(before, editor.mainTabList.getTabCount());
		assertEquals(0, opened.get());
	}

	@Test
	public void encryptedSaveGoesThroughTheBindingNeverPlain() throws Exception {
		File f = write("s.scp2", "ENC:garbage");
		TabTextEditorObject tab = open(f);
		tab.textArea.setText("top secret MARKER");
		assertTrue(editor.writeTabToFile(tab, tab.textArea.getText(), tab.loadedFile));
		assertEquals(1, lastBinding.writes.size());
		String onDisk = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
		assertFalse("the plain text never reaches the file", onDisk.contains("top secret"));
		assertTrue(onDisk.startsWith("ENC:"));
	}

	@Test
	public void failedEncryptedSaveReportsFalseAndKeepsTheFile() throws Exception {
		File f = write("f.scp2", "ENC:original");
		TabTextEditorObject tab = open(f);
		lastBinding.failNext = true;
		assertFalse(editor.writeTabToFile(tab, "x", f));
		assertEquals("ENC:original", new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
	}

	@Test
	public void saveAllUnsavedWritesEncryptedTabsEncrypted() throws Exception {
		File f = write("all.scp2", "ENC:garbage");
		TabTextEditorObject tab = open(f);
		tab.textArea.setText("changed secret");
		tab.unsaved = true;
		assertTrue(editor.saveAllUnsavedExisting());
		assertEquals(1, lastBinding.writes.size());
		assertEquals("changed secret", lastBinding.writes.get(0));
		assertFalse(tab.unsaved);
		assertFalse(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).contains("changed secret"));
	}

	@Test
	public void reloadFromDiskIsRefusedForEncryptedTabs() throws Exception {
		File f = write("r.scp2", "ENC:garbage");
		TabTextEditorObject tab = open(f);
		tab.textArea.setText("edited");
		SwingUtilities.invokeAndWait(() -> editor.reloadCurrentTab(false));
		assertEquals("the decrypted text stays", "edited", tab.textArea.getText());
		assertEquals(1, warnings.size());
	}

	@Test
	public void tempFileOfAnEncryptedTabIsNeverWritten() throws Exception {
		File f = write("t.scp2", "ENC:garbage");
		TabTextEditorObject tab = open(f);
		try {
			tab.saveTempFile();
			org.junit.Assert.fail("plain text must not go to the temp folder");
		} catch (IOException expected) {
			// refused
		}
	}

	@Test
	public void closingTheTabWipesTheSecrets() throws Exception {
		File f = write("c.scp2", "ENC:garbage");
		open(f);
		FakeBinding b = lastBinding;
		final TabTextEditorObject tab = editor.loadedTabObj;
		SwingUtilities.invokeAndWait(() -> tab.closeEncrypted());
		assertTrue(b.closed);
		assertFalse(tab.isEncrypted());
	}

	@Test
	public void cancelledOpenOpensNothing() throws Exception {
		support = new EncryptedFileSupport() {
			@Override
			public boolean isEncrypted(File file) {
				return true;
			}

			@Override
			public Opened open(File file) {
				return null; // cancelled by user
			}
		};
		// the owner returns the field value at call time: rebuild the editor with the new support
		setUp2();
		File f = write("n.scp2", "ENC:garbage");
		int before = editor.mainTabList.getTabCount();
		SwingUtilities.invokeAndWait(() -> editor.loadFile(f));
		assertEquals(before, editor.mainTabList.getTabCount());
	}

	// ------------------------------------------------------------------ closing, lookup, headers, history

	private static void flushEdt() throws Exception {
		SwingUtilities.invokeAndWait(() -> { });
		SwingUtilities.invokeAndWait(() -> { });
	}

	private javax.swing.JLabel title(int index) {
		return (javax.swing.JLabel) editor.getPanelFromTabHeader(index).getComponent(gui.commons.tabbedpaneutils.TabUtils.TAB_TITLE_ORDER);
	}

	private javax.swing.JLabel icon(int index) {
		return (javax.swing.JLabel) editor.getPanelFromTabHeader(index).getComponent(gui.commons.tabbedpaneutils.TabUtils.TAB_ICON_ORDER);
	}

	private void assertInSync() {
		assertEquals("tab list and tabbed pane in sync", editor.mainTabList.getTabCount(), editor.loadedList.getSize());
		for (int i = 0; i < editor.mainTabList.getTabCount(); i++) {
			assertTrue(editor.mainTabList.getComponentAt(i) == editor.loadedList.getList().get(i).currentScrollPane);
		}
	}

	@Test
	public void closeAllStopsAtAKeptTabAndWorksAgainAfterwards() throws Exception {
		open(write("a.txt", "a"));
		open(write("b.txt", "b"));
		open(write("c.txt", "c"));
		keptOnClose.add(2); // b
		SwingUtilities.invokeAndWait(() -> editor.removeAllTabs(true));
		flushEdt();
		assertEquals("c closed, b kept: the rest stays", 3, editor.mainTabList.getTabCount());
		assertInSync();

		keptOnClose.clear();
		SwingUtilities.invokeAndWait(() -> editor.removeAllTabs(true));
		flushEdt();
		assertEquals("a refusal is not remembered by the next close all", 1, editor.mainTabList.getTabCount());
		assertNull("the last tab stays, empty", editor.loadedList.getList().get(0).loadedFile);
		assertEquals(CustomTabbedEditor.DEFAULT_NEW_FILE_NAME, title(0).getText());
	}

	@Test
	public void closingATabSelectsTheNextOneOrThePreviousWhenItWasLast() throws Exception {
		File a = write("a.txt", "a"), b = write("b.txt", "b"), c = write("c.txt", "c");
		open(a);
		open(b);
		open(c);
		SwingUtilities.invokeAndWait(() -> assertTrue(editor.removeTab(1)));
		assertEquals(1, editor.mainTabList.getSelectedIndex());
		assertEquals(b, editor.loadedList.getList().get(1).loadedFile);
		SwingUtilities.invokeAndWait(() -> assertTrue(editor.removeTab(2)));
		assertEquals("the last one closed: the previous is selected", 1, editor.mainTabList.getSelectedIndex());
		assertInSync();
		SwingUtilities.invokeAndWait(() -> assertFalse("wrong index", editor.removeTab(7)));
		keptOnClose.add(1);
		SwingUtilities.invokeAndWait(() -> assertFalse("kept by the user", editor.removeTab(1)));
		assertEquals(2, editor.mainTabList.getTabCount());
		flushEdt();
	}

	@Test
	public void aFileAlreadyOpenIsOnlySelectedAlsoThroughAnotherPath() throws Exception {
		File a = write("a.txt", "a");
		open(a);
		open(write("b.txt", "b"));
		int count = editor.mainTabList.getTabCount();
		open(new File(a.getParentFile(), "../" + a.getParentFile().getName() + "/a.txt"));
		flushEdt();
		assertEquals(count, editor.mainTabList.getTabCount());
		assertEquals(1, editor.mainTabList.getSelectedIndex());
	}

	@Test
	public void lookupByFileSkipsTheTabsWithoutAFile() throws Exception {
		File a = write("a.txt", "a");
		TabTextEditorObject tab = open(a);
		assertNull(editor.loadedList.getList().get(0).loadedFile);
		assertTrue(editor.getTabObjByFile(a) == tab);
		assertNull("no file: no tab, not the empty one", editor.getAlreadyLoaded(null));
		assertNull(editor.getAlreadyLoaded(new File(a.getParentFile(), "missing.txt")));
	}

	@Test
	public void fileIconsReachTheFirstTabToo() throws Exception {
		javax.swing.ImageIcon mark = new javax.swing.ImageIcon(new java.awt.image.BufferedImage(4, 4, java.awt.image.BufferedImage.TYPE_INT_ARGB));
		SwingUtilities.invokeAndWait(() -> {
			assertTrue(editor.forceIconToTab(mark, 0));
			assertFalse(editor.forceIconToTab(mark, -1));
			assertFalse(editor.forceIconToTab(mark, 5));
		});
		assertTrue(icon(0).getIcon() == mark);
	}

	@Test
	public void tailModeMarksOnlyItsOwnTab() throws Exception {
		open(write("a.txt", "a"));
		TabTextEditorObject tailed = open(write("b.txt", "b"));
		tailed.getTailMode().set(true);
		SwingUtilities.invokeAndWait(() -> editor.updateAllTabHeaders());
		flushEdt();
		String eye = resources.IconsPathConfigurator.ICON_EYE;
		assertEquals(eye, ((javax.swing.ImageIcon) icon(2).getIcon()).getDescription());
		javax.swing.Icon other = icon(1).getIcon();
		assertFalse("the eye of the tailed tab is not copied on the others",
				other instanceof javax.swing.ImageIcon && eye.equals(((javax.swing.ImageIcon) other).getDescription()));
	}

	/** A file of a language of the user was marked to be saved every time its tab was selected, because its colors are set again */
	@Test
	public void onlyAChangeOfTheTextMarksTheFileToBeSaved() throws Exception {
		TabTextEditorObject tab = open(write("a.txt", "one\ntwo\n"));
		SwingUtilities.invokeAndWait(() -> tab.textArea.setSyntaxEditingStyle("text/java"));
		SwingUtilities.invokeAndWait(() -> { });
		assertFalse(tab.unsaved);
		SwingUtilities.invokeAndWait(() -> tab.textArea.insert("x", 0));
		assertTrue(tab.unsaved);
		tab.unsaved = false;
		SwingUtilities.invokeAndWait(() -> tab.textArea.replaceRange("", 0, 1));
		assertTrue(tab.unsaved);
	}

	@Test
	public void unsavedMarkComesAndGoesOnTheTitleAndTheFileName() throws Exception {
		JTextField target = (JTextField) editor.tabEditorManager.getNewFileStringTarget();
		SwingUtilities.invokeAndWait(() -> {
			editor.loadedTabObj.unsaved = true;
			editor.updateSavedLabelNTab(null);
		});
		assertEquals("(*)" + CustomTabbedEditor.DEFAULT_NEW_FILE_NAME, title(0).getText());
		assertEquals(title(0).getText(), target.getText());
		SwingUtilities.invokeAndWait(() -> {
			editor.loadedTabObj.unsaved = false;
			editor.updateSavedLabelNTab(null);
		});
		assertEquals(CustomTabbedEditor.DEFAULT_NEW_FILE_NAME, title(0).getText());

		File a = write("a.txt", "a");
		TabTextEditorObject tab = open(a);
		SwingUtilities.invokeAndWait(() -> {
			tab.unsaved = true;
			editor.updateSavedLabelNTab(null);
		});
		assertEquals("(*)a.txt", title(1).getText());
		assertEquals("(*)a.txt", target.getText());
		assertEquals(a.getCanonicalPath(), target.getToolTipText());
		SwingUtilities.invokeAndWait(() -> {
			tab.unsaved = false;
			editor.updateSavedLabelNTab(null);
		});
		assertEquals("a.txt", title(1).getText());
		assertEquals("a.txt", target.getText());
	}

	@Test
	public void historyGoesBackAndForthBetweenTheTabs() throws Exception {
		refreshEnabled = true;
		File a = write("a.txt", "a");
		open(a);
		open(write("b.txt", "b"));
		flushEdt();
		SwingUtilities.invokeAndWait(() -> editor.goToPreviousInHistory());
		flushEdt();
		assertEquals(a, editor.loadedTabObj.loadedFile);
		SwingUtilities.invokeAndWait(() -> editor.goToPreviousInHistory());
		flushEdt();
		assertEquals(0, editor.mainTabList.getSelectedIndex());
		SwingUtilities.invokeAndWait(() -> editor.goToNextInHistory());
		flushEdt();
		assertEquals(a, editor.loadedTabObj.loadedFile);
	}

	@Test
	public void historyReopensAClosedFile() throws Exception {
		refreshEnabled = true;
		File a = write("a.txt", "abcdef");
		TabTextEditorObject tab = open(a);
		SwingUtilities.invokeAndWait(() -> tab.textArea.setCaretPosition(3));
		SwingUtilities.invokeAndWait(() -> editor.addToHistory(tab));
		SwingUtilities.invokeAndWait(() -> editor.removeTab(1));
		flushEdt();
		assertEquals(1, editor.mainTabList.getTabCount());
		// the switch to the remaining tab moves its node to the end: look for the node of the closed file
		int node = -1;
		for (int i = 0; i < editor.navigationHistory.getList().size(); i++) {
			gui.texteditor.commons.om.HistoryNode n = editor.navigationHistory.getList().get(i);
			if (a.equals(n.getLoadedFile()) && n.getCaretPosition() == 3) {
				node = i;
			}
		}
		assertTrue(node >= 0);
		final int closedNode = node;
		SwingUtilities.invokeAndWait(() -> editor.goToNodeInHistory(closedNode));
		flushEdt();
		assertEquals(a, editor.loadedTabObj.loadedFile);
		assertEquals(3, editor.loadedTabObj.textArea.getCaretPosition());
	}

	private void setUp2() throws Exception {
		final JTextField target = new JTextField();
		final EncryptedFileSupport s = support;
		ITabbedEditorOwner owner = stub(ITabbedEditorOwner.class, (proxy, method, args) -> {
			switch (method.getName()) {
			case "getNewFileStringTarget":
				return target;
			case "getEncryptedFileSupport":
				return s;
			case "getShortcutManager":
				return stub(various.common.light.om.ICommonShortcuts.class, null);
			default:
				return NO_ANSWER;
			}
		});
		SwingUtilities.invokeAndWait(() -> {
			editor = new CustomTabbedEditor(new javax.swing.JFrame(), conf(), owner);
			editor.addTab(null);
		});
	}

	// ------------------------------------------------------------------ changes since the save, in the line number column

	@Test
	public void gutterMarksTheLinesChangedSinceTheSave() throws Exception {
		File f = write("diff.txt", "one\ntwo\nthree\nfour\nfive");
		TabTextEditorObject tab = open(f);
		SwingUtilities.invokeAndWait(() -> tab.textArea.setText("one\nTWO\nthree\nfive\nsix"));

		LineDiff.Result diff = awaitDiff(tab, true);
		assertArrayEquals(new byte[] {LineDiff.NONE, LineDiff.MODIFIED, LineDiff.NONE, LineDiff.NONE, LineDiff.ADDED}, diff.marks);
		assertTrue("'four' removed just before 'five'", diff.removedBefore[3]);
		renderGutter(tab);

		SwingUtilities.invokeAndWait(() -> tab.textArea.setText("one\ntwo\nthree\nfour\nfive"));
		assertNull("same text as the saved one: no marks", awaitDiff(tab, false));
	}

	/** Forces the comparison until it gives marks (or none, when not expected) */
	private static LineDiff.Result awaitDiff(TabTextEditorObject tab, boolean expected) throws Exception {
		for (int i = 0; i < 250; i++) {
			SwingUtilities.invokeAndWait(tab.diffGutter::refresh);
			Thread.sleep(20);
			flushEdt();
			LineDiff.Result diff = tab.diffGutter.getResult();
			if ((diff != null) == expected) {
				return diff;
			}
		}
		throw new AssertionError("diff not computed in time");
	}

	/** With -DdiffGutter.png=path the line number column is drawn in a picture, to look at it */
	private static void renderGutter(TabTextEditorObject tab) throws Exception {
		String png = System.getProperty("diffGutter.png");
		if (png == null) {
			return;
		}
		java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(320, 140, java.awt.image.BufferedImage.TYPE_INT_RGB);
		SwingUtilities.invokeAndWait(() -> {
			// a window that is made displayable but never shown: the text area paints only with a native peer
			javax.swing.JFrame frame = new javax.swing.JFrame();
			frame.setContentPane(tab.currentScrollPane);
			frame.getContentPane().setPreferredSize(new java.awt.Dimension(image.getWidth(), image.getHeight()));
			frame.pack();
			java.awt.Graphics2D g = image.createGraphics();
			tab.currentScrollPane.printAll(g);
			g.dispose();
			frame.dispose();
		});
		javax.imageio.ImageIO.write(image, "png", new File(png));
	}


	/** answer of the dialog about the characters missing in the encoding of the file: the text saved must follow it */
	private byte[] saveArrowIntoLatin1(int answer, boolean expectSaved) throws Exception {
		File f = writeBytes("latin.txt", "caff\u00e8".getBytes("windows-1252"));
		TabTextEditorObject tab = open(f);
		tab.encoding = "windows-1252";
		editor.dialogHelper = new JOptionHelperExtended(null, false) {
			@Override
			public int yesNoOrCanc(String msg, String title) {
				return answer;
			}
		};
		assertEquals(expectSaved, editor.writeTabToFile(tab, "\u00e8 \u2192 \u4e2d", f));
		return Files.readAllBytes(f.toPath());
	}

	@Test
	public void charactersMissingInTheEncodingAreNeverLostInSilence() throws Exception {
		assertArrayEquals("\u00e8 \u2192 \u4e2d".getBytes(StandardCharsets.UTF_8), saveArrowIntoLatin1(JOptionHelperExtended.OK, true));
		assertArrayEquals("\u00e8 ? ?".getBytes("windows-1252"), saveArrowIntoLatin1(JOptionHelperExtended.NO, true));
		assertArrayEquals("caff\u00e8".getBytes("windows-1252"), saveArrowIntoLatin1(JOptionHelperExtended.CANC, false));
	}

	@Test
	public void applyingTheOptionsAgainKeepsTheSpellcheckerOn() throws Exception {
		File words = writeBytes("words.txt", "alpha\nbeta\n".getBytes(StandardCharsets.UTF_8));
		TabTextEditorObject tab = open(writeBytes("spell.txt", "alpha".getBytes(StandardCharsets.UTF_8)));
		gui.texteditor.commons.utils.RsyntaxUtils.userDictionaryFolder = new File(tmp.newFolder(), "missing/SpellChecker").getPath();
		tab.lastLazyInitParserDict = words.getPath(); // as in a new tab: the dictionary of the options, nothing loaded yet
		SwingUtilities.invokeAndWait(() -> tab.applySpellChecker(true, words.getPath()));
		long end = System.currentTimeMillis() + 10_000;
		while (spellParsers(tab) == 0 && System.currentTimeMillis() < end) {
			Thread.sleep(20);
		}
		assertEquals(1, spellParsers(tab));
		SwingUtilities.invokeAndWait(() -> tab.applySpellChecker(true, words.getPath()));
		assertEquals(1, spellParsers(tab));
		assertTrue("the folder of the user words is created", new File(gui.texteditor.commons.utils.RsyntaxUtils.userDictionaryFolder, "spellDict_USER.txt").isFile());
		SwingUtilities.invokeAndWait(() -> tab.applySpellChecker(false, words.getPath()));
		assertEquals(0, spellParsers(tab));
	}

	/** The parsers of the text without the check of JSON and XML, always there */
	private static int spellParsers(TabTextEditorObject tab) {
		int count = 0;
		for (int i = 0; i < tab.textArea.getParserCount(); i++) {
			if (!(tab.textArea.getParser(i) instanceof gui.texteditor.commons.format.DataParser)) {
				count++;
			}
		}
		return count;
	}

	// ------------------------------------------------------------------ bookmarks

	@Test
	public void bookmarksStayOnTheirLinesWhenTheFileIsReadAgain() throws Exception {
		File f = write("marks.txt", "one\ntwo\nthree\nfour\nfive\n");
		TabTextEditorObject tab = open(f);
		SwingUtilities.invokeAndWait(() -> gui.texteditor.commons.om.Bookmarks.restore(tab.textArea, java.util.Arrays.asList(1, 3)));
		Files.write(f.toPath(), "one\nTWO\nthree\nFOUR\nfive\n".getBytes(StandardCharsets.UTF_8));
		SwingUtilities.invokeAndWait(() -> editor.reloadCurrentTab(false));
		SwingUtilities.invokeAndWait(() -> { });
		assertTrue(tab.textArea.getText().contains("TWO"));
		assertEquals(java.util.Arrays.asList(1, 3), gui.texteditor.commons.om.Bookmarks.lines(tab.textArea));
	}

	@Test
	public void theTabLeftAfterClosingEverythingHasNoBookmarks() throws Exception {
		TabTextEditorObject tab = open(write("marks.txt", "one\ntwo\nthree\n"));
		SwingUtilities.invokeAndWait(() -> gui.texteditor.commons.om.Bookmarks.restore(tab.textArea, java.util.Arrays.asList(1, 2)));
		SwingUtilities.invokeAndWait(tab::resetData);
		assertTrue(gui.texteditor.commons.om.Bookmarks.lines(tab.textArea).isEmpty());
	}

	// ------------------------------------------------------------------ reload asked by the user

	@Test
	public void aReloadAskedByTheUserNeverThrowsAwayChangesInSilence() throws Exception {
		File f = write("typed.txt", "on disk");
		TabTextEditorObject tab = open(f);
		SwingUtilities.invokeAndWait(() -> tab.textArea.append(" and typed"));
		reloadAnswer = false;
		questions.clear();
		SwingUtilities.invokeAndWait(editor::reloadCurrentTabFromDisk);
		SwingUtilities.invokeAndWait(() -> { });
		assertEquals(1, questions.size());
		assertEquals("on disk and typed", tab.textArea.getText());
		reloadAnswer = true;
		SwingUtilities.invokeAndWait(editor::reloadCurrentTabFromDisk);
		SwingUtilities.invokeAndWait(() -> { });
		assertEquals("on disk", tab.textArea.getText());
	}

	/** A file that was an image when it was opened and now is a text (and back): the same tab shows it in the right way */
	@Test
	public void aReloadFollowsTheViewerOfTheFile() throws Exception {
		gui.commons.tabs.TabImplementors.register(new gui.commons.imagestudio.ImageStudioTabImplementor());
		File f = new File(tmp.newFolder(), "pic.png");
		javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(40, 30, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", f);
		refreshEnabled = true;
		TabTextEditorObject tab = open(f);
		SwingUtilities.invokeAndWait(() -> {
			if (!editor.loadedTabObj.isEmbeddedViewer()) {
				editor.openViewerById(gui.commons.imagestudio.ImageStudioTabImplementor.ID, f);
			}
		});
		SwingUtilities.invokeAndWait(() -> { });
		TabTextEditorObject shown = editor.loadedTabObj;
		assertTrue(shown.isEmbeddedViewer());
		int tabs = editor.mainTabList.getTabCount();
		SwingUtilities.invokeAndWait(editor::reloadCurrentTabFromDisk);
		SwingUtilities.invokeAndWait(() -> { });
		assertEquals(tabs, editor.mainTabList.getTabCount());
		assertTrue(shown.isEmbeddedViewer());
		assertFalse(shown.unsaved);
		assertEquals(f, shown.loadedFile);
	}

	// ------------------------------------------------------------------ strip of the tabs

	private String titles() {
		StringBuilder sb = new StringBuilder();
		for (TabTextEditorObject tab : editor.loadedList.getList()) {
			sb.append(tab.loadedFile == null ? "-" : tab.loadedFile.getName().substring(0, 1));
		}
		return sb.toString();
	}

	private static void mouse(java.awt.Component c, int id, int x, int y, int mods) {
		c.dispatchEvent(new java.awt.event.MouseEvent(c, id, 0, mods, x, y, 1, false, java.awt.event.MouseEvent.BUTTON1));
	}

	/** Press on the tab, move to the middle of another one, release */
	private void drag(java.awt.Component from, java.awt.Point to, boolean escape) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			int left = java.awt.event.InputEvent.BUTTON1_DOWN_MASK;
			mouse(from, java.awt.event.MouseEvent.MOUSE_PRESSED, 8, 5, left);
			mouse(from, java.awt.event.MouseEvent.MOUSE_DRAGGED, to.x / 2, to.y, left);
			mouse(from, java.awt.event.MouseEvent.MOUSE_DRAGGED, to.x, to.y, left);
			if (escape) {
				java.awt.KeyboardFocusManager.getCurrentKeyboardFocusManager().dispatchEvent(new java.awt.event.KeyEvent(from,
						java.awt.event.KeyEvent.KEY_PRESSED, 0, 0, java.awt.event.KeyEvent.VK_ESCAPE, java.awt.event.KeyEvent.CHAR_UNDEFINED));
			}
			mouse(from, java.awt.event.MouseEvent.MOUSE_RELEASED, to.x, to.y, 0);
		});
		SwingUtilities.invokeAndWait(() -> { });
	}

	@Test
	public void tabsAreReorderedWithTheMouseAndThePinnedOnesStayFirst() throws Exception {
		for (String name : new String[] { "a.txt", "b.txt", "c.txt", "d.txt", "e.txt" }) {
			open(write(name, name));
		}
		javax.swing.JFrame[] frame = new javax.swing.JFrame[1];
		SwingUtilities.invokeAndWait(() -> {
			editor.removeTab(0);
			editor.pinTab(0);
			editor.pinTab(1);
			frame[0] = new javax.swing.JFrame();
			frame[0].add(editor.getTabsComponent());
			frame[0].addNotify();
			frame[0].setSize(1200, 400);
		});
		try {
			SwingUtilities.invokeAndWait(() -> { });
			SwingUtilities.invokeAndWait(frame[0]::validate);
			assertEquals("abcde", titles());
			java.awt.Component c = editor.mainTabList.getTabComponentAt(2);
			java.awt.Rectangle last = editor.mainTabList.getBoundsAt(4);
			java.awt.Point onE = SwingUtilities.convertPoint(editor.mainTabList, last.x + last.width / 2, last.y + 8, c);
			drag(c, onE, true);
			assertEquals("Esc: nothing moves", "abcde", titles());
			drag(c, onE, false);
			assertEquals("abdec", titles());
			SwingUtilities.invokeAndWait(frame[0]::validate);
			java.awt.Component moved = editor.mainTabList.getTabComponentAt(4);
			drag(moved, new java.awt.Point(-2000, 5), false);
			assertEquals("never before the pinned ones", "abcde", titles());

			java.awt.Container strip = (java.awt.Container) pinnedStrip();
			assertEquals(2, strip.getComponentCount());
			SwingUtilities.invokeAndWait(frame[0]::validate);
			drag(strip.getComponent(0), new java.awt.Point(strip.getComponent(1).getX() + 20, 5), false);
			assertEquals("bacde", titles());
			SwingUtilities.invokeAndWait(frame[0]::validate);
			drag(strip.getComponent(0), new java.awt.Point(3000, 5), false);
			assertEquals("a pinned one stays among the pinned", "abcde", titles());
			for (int i = 0; i < 5; i++) {
				assertEquals(editor.loadedList.getList().get(i).currentScrollPane, editor.mainTabList.getComponentAt(i));
			}
			// the pin of the cell unpins it, Shift+click closes the tab
			java.awt.Component cell = strip.getComponent(0);
			SwingUtilities.invokeAndWait(() -> mouse(cell, java.awt.event.MouseEvent.MOUSE_CLICKED, cell.getWidth() - 4, 5, 0));
			SwingUtilities.invokeAndWait(() -> { });
			assertEquals(1, editor.getPinnedCount());
			assertEquals("bacde", titles());
			java.awt.Component close = editor.mainTabList.getTabComponentAt(3);
			SwingUtilities.invokeAndWait(() -> mouse(close, java.awt.event.MouseEvent.MOUSE_PRESSED, 8, 5,
					java.awt.event.InputEvent.BUTTON1_DOWN_MASK | java.awt.event.InputEvent.SHIFT_DOWN_MASK));
			SwingUtilities.invokeAndWait(() -> { });
			assertEquals("bace", titles());
		} finally {
			SwingUtilities.invokeAndWait(frame[0]::dispose);
		}
	}

	private Object pinnedStrip() throws Exception {
		java.lang.reflect.Field f = CustomTabbedEditor.class.getDeclaredField("pinnedStrip");
		f.setAccessible(true);
		return f.get(editor);
	}

	/** With many files the tab in front was out of the strip, at the start and after a change of theme */
	@Test
	public void theTabInFrontStaysInTheStripWhenTheLookChanges() throws Exception {
		javax.swing.JFrame[] frame = new javax.swing.JFrame[1];
		SwingUtilities.invokeAndWait(() -> {
			for (int i = 0; i < 40; i++) {
				editor.mainTabList.addTab("a file with a name " + i + ".txt", new javax.swing.JPanel());
			}
			editor.mainTabList.setTabLayoutPolicy(javax.swing.JTabbedPane.SCROLL_TAB_LAYOUT);
			frame[0] = new javax.swing.JFrame();
			frame[0].add(editor.mainTabList);
			frame[0].addNotify();
			frame[0].setSize(800, 500);
			frame[0].validate();
			editor.mainTabList.setSelectedIndex(30);
			editor.applyStyleToTabs();
			frame[0].validate();
		});
		try {
			SwingUtilities.invokeAndWait(() -> { });
			SwingUtilities.invokeAndWait(() -> {
				java.awt.Rectangle tab = editor.mainTabList.getBoundsAt(30);
				assertTrue("" + tab, tab.x >= 0 && tab.x + tab.width <= editor.mainTabList.getWidth());
			});
			SwingUtilities.invokeAndWait(() -> {
				frame[0].setSize(420, 500);
				frame[0].validate();
			});
			SwingUtilities.invokeAndWait(() -> { });
			SwingUtilities.invokeAndWait(() -> { });
			SwingUtilities.invokeAndWait(() -> {
				java.awt.Rectangle tab = editor.mainTabList.getBoundsAt(30);
				assertTrue("narrower: " + tab, tab.x >= 0 && tab.x + tab.width <= editor.mainTabList.getWidth());
			});
		} finally {
			SwingUtilities.invokeAndWait(frame[0]::dispose);
		}
	}

	/** A word completion listens to the look and feel: left there, it keeps the closed tab and its text in memory */
	@Test
	public void closedTabLeavesNoCompletionBehind() throws Exception {
		File words = tmp.newFile("words.txt");
		Files.write(words.toPath(), "alpha\nbeta\n".getBytes(StandardCharsets.UTF_8));
		SwingUtilities.invokeAndWait(() -> {
			editor.addTab(null);
			int before = javax.swing.UIManager.getPropertyChangeListeners().length;
			TabTextEditorObject tab = editor.loadedList.getList().get(editor.loadedList.getList().size() - 1);
			assertTrue(gui.texteditor.commons.utils.RsyntaxUtils.addAutoCompletion(tab.textArea, words.getAbsolutePath()));
			assertEquals(before + 1, javax.swing.UIManager.getPropertyChangeListeners().length);
			assertTrue(editor.removeTab(editor.indexOfTab(tab)));
			assertTrue(javax.swing.UIManager.getPropertyChangeListeners().length <= before);
		});
	}

	/** Undo of the last text written: the caret was after the end of what is left, and the log got an error each time */
	@Test
	public void undoThatShortensTheTextLogsNoError() throws Exception {
		final List<String> errors = new ArrayList<String>();
		org.apache.log4j.AppenderSkeleton appender = new org.apache.log4j.AppenderSkeleton() {
			@Override
			protected void append(org.apache.log4j.spi.LoggingEvent event) {
				if (event.getLevel().isGreaterOrEqual(org.apache.log4j.Level.ERROR)) {
					errors.add(event.getRenderedMessage() + " " + (event.getThrowableInformation() == null ? "" : event.getThrowableInformation().getThrowable()));
				}
			}

			@Override
			public boolean requiresLayout() {
				return false;
			}

			@Override
			public void close() {
				// nothing to release
			}
		};
		org.apache.log4j.Logger.getLogger(TabTextEditorObject.class).addAppender(appender);
		try {
			SwingUtilities.invokeAndWait(() -> {
				TabTextEditorObject tab = editor.loadedList.getList().get(0);
				tab.textArea.getUndoManager().setLimit(100); // filled at start-up, 0 here
				tab.textArea.setSize(400, 300);
				tab.textArea.setText("one\n");
				tab.textArea.setCaretPosition(4);
				tab.textArea.replaceSelection("two two two");
				tab.textArea.undoLastAction();
				assertEquals("one\n", tab.textArea.getText());
				assertTrue(tab.textArea.getCaretPosition() <= tab.textArea.getDocument().getLength());
			});
		} finally {
			org.apache.log4j.Logger.getLogger(TabTextEditorObject.class).removeAppender(appender);
		}
		assertEquals(new ArrayList<String>(), errors);
	}
}
