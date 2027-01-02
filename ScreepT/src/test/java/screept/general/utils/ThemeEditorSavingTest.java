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
package screept.general.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static screept.gui.GuiTestSupport.edt;
import static screept.gui.GuiTestSupport.flushEdt;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.Callable;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JSpinner;

import org.fife.ui.rsyntaxtextarea.Theme;
import org.fife.ui.rsyntaxtextarea.Token;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.commons.dialogutils.ExtensionFileFilter;
import gui.commons.dialogutils.GenericFileChooserDialog;
import gui.texteditor.commons.SchemeManagerGui;
import screept.gui.GuiTestSupport;
import screept.gui.GuiTestSupport.Fixture;

/** The theme editor never says "saved" when it is not, nor writes over another theme or what belongs only to its preview */
public class ThemeEditorSavingTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();
	private Fixture fx;
	private SchemeManagerGui window;
	private File custom;
	private File toImport;

	@Before
	public void open() throws Exception {
		Assume.assumeFalse("needs a display server (windows are never shown)", GraphicsEnvironment.isHeadless());
		fx = GuiTestSupport.open(tmp.newFolder("app"));
		custom = tmp.newFolder("custom");
		File defaults = tmp.newFolder("defaults");
		for (String name : new String[] { "mine", "other" }) {
			Files.copy(Theme.class.getResourceAsStream("/org/fife/ui/rsyntaxtextarea/themes/eclipse.xml"), new File(custom, name + ".xml").toPath());
		}
		Files.copy(Theme.class.getResourceAsStream("/org/fife/ui/rsyntaxtextarea/themes/dark.xml"), new File(defaults, "dark.xml").toPath());
		window = edt((Callable<SchemeManagerGui>) () -> new SchemeManagerGui(custom, defaults, new Font(Font.DIALOG, Font.PLAIN, 12)) {
			private static final long serialVersionUID = 1L;

			@Override
			public void setVisible(boolean visible) {
				// never shown
			}
		});
		flushEdt();
		set(window, "dialogHelper", fx.dialogs);
		set(window, "fileChooserHelper", new GenericFileChooserDialog(fx.conf) {
			@Override
			public File fileRead(java.awt.Container parent, javax.swing.filechooser.FileFilter filter) {
				return toImport;
			}
		});
		choose("mine.xml");
	}

	@After
	public void close() throws Exception {
		SchemeManagerGui.singletonInstance = null;
		if (window != null) {
			edt(() -> window.dispose());
		}
		if (fx != null) {
			fx.close();
		}
	}

	private static Object get(Object target, String field) {
		try {
			return GuiTestSupport.get(target, field);
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	private static void set(Object target, String field, Object value) {
		try {
			GuiTestSupport.set(target, field, value);
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	private void choose(String file) throws Exception {
		edt(() -> {
			JComboBox<?> combo = (JComboBox<?>) get(window, "comboScheme");
			for (int i = 0; i < combo.getItemCount(); i++) {
				if (String.valueOf(combo.getItemAt(i)).endsWith(" " + file)) {
					combo.setSelectedIndex(i);
				}
			}
		});
		flushEdt();
		assertEquals(file, shown());
	}

	private String shown() throws Exception {
		return edt((Callable<String>) () -> window.getSelectedColorSchemeObj().schemeSource.getName());
	}

	private void click(String button) throws Exception {
		edt(() -> ((JButton) get(window, button)).doClick(0));
		flushEdt();
	}

	/** Changes the color of an element as the user does; the bold too when asked */
	private void edit(String label, Color color, boolean bold) throws Exception {
		edt(() -> {
			for (Object row : (List<?>) get(window, "rows")) {
				Object entry = get(row, "entry");
				if (label.equals(get(entry, "label"))) {
					set(entry, "foreground", color);
					if (bold) {
						((javax.swing.JToggleButton) get(row, "btnBold")).doClick(0);
					} else {
						((Runnable) get(entry, "onChange")).run();
					}
					return;
				}
			}
			throw new AssertionError("no element " + label);
		});
		assertTrue(modified());
	}

	private boolean modified() throws Exception {
		return edt((Callable<Boolean>) () -> (Boolean) get(window, "modified"));
	}

	private static Theme read(File file) throws Exception {
		try (FileInputStream in = new FileInputStream(file)) {
			return Theme.load(in);
		}
	}

	@Test
	public void saveAsThatIsCancelledKeepsTheChangesToSave() throws Exception {
		edit("Caret", Color.MAGENTA, false);
		fx.dialogs.inputs.add(null);
		click("btnSaveAs");
		assertTrue("the window would close without asking", modified());
		assertEquals("mine.xml", shown());
	}

	@Test
	public void saveAsShowsTheNewThemeWithoutQuestions() throws Exception {
		edit("Caret", Color.MAGENTA, false);
		fx.dialogs.inputs.add("night");
		click("btnSaveAs");
		assertEquals("only the name is asked", 1, fx.dialogs.questions.size());
		assertEquals("night.xml", shown());
		assertFalse(modified());
		assertEquals(Color.MAGENTA, read(new File(custom, "night.xml")).caretColor);
		assertFalse(Color.MAGENTA.equals(read(new File(custom, "mine.xml")).caretColor));
		choose("mine.xml");
		assertFalse(Color.MAGENTA.equals(edt((Callable<Color>) () -> window.getSelectedTheme(false).caretColor)));
	}

	@Test
	public void saveAsOverAnotherThemeAsks() throws Exception {
		byte[] other = Files.readAllBytes(new File(custom, "other.xml").toPath());
		edit("Caret", Color.MAGENTA, false);
		fx.dialogs.inputs.add("other");
		fx.dialogs.answers.add(false);
		click("btnSaveAs");
		assertEquals("the name, and if to overwrite", 2, fx.dialogs.questions.size());
		assertEquals(new String(other, StandardCharsets.UTF_8), new String(Files.readAllBytes(new File(custom, "other.xml").toPath()), StandardCharsets.UTF_8));
		assertEquals("other(1).xml", shown());
	}

	@Test
	public void aSaveThatFailsKeepsTheChangesToSave() throws Exception {
		edit("Caret", Color.MAGENTA, false);
		File file = new File(custom, "mine.xml");
		assertTrue(file.delete());
		assertTrue(new File(file, "x").mkdirs()); // a folder with its name: nothing can be written there
		fx.dialogs.answers.add(true);
		click("btnSaveTheme");
		assertTrue(modified());
	}

	@Test
	public void theSizeOfThePreviewIsNotSavedInTheTheme() throws Exception {
		edt(() -> ((JSpinner) get(window, "spinSize")).setValue(31));
		edit("Caret", Color.MAGENTA, false);
		assertEquals(31, (int) edt((Callable<Integer>) () -> window.testTextArea.getFont().getSize()));
		fx.dialogs.answers.add(true);
		click("btnSaveTheme");
		assertFalse(modified());
		String xml = new String(Files.readAllBytes(new File(custom, "mine.xml").toPath()), StandardCharsets.UTF_8);
		assertFalse(xml, xml.contains("fontSize"));
		assertEquals(31, (int) edt((Callable<Integer>) () -> window.testTextArea.getFont().getSize()));
	}

	@Test
	public void boldWorksAlsoOnAnElementWithoutAFontOfItsOwn() throws Exception {
		edit("Identifier", Color.MAGENTA, true);
		fx.dialogs.answers.add(true);
		click("btnSaveTheme");
		Font font = read(new File(custom, "mine.xml")).scheme.getStyle(Token.IDENTIFIER).font;
		assertTrue(String.valueOf(font), font != null && font.isBold());
	}

	@Test
	public void importKeepsTheThemeShownAndRefusesOtherXml() throws Exception {
		choose("other.xml");
		toImport = tmp.newFile("aaa.xml");
		Files.write(toImport.toPath(), "<?xml version=\"1.0\"?><project><name>x</name></project>".getBytes(StandardCharsets.UTF_8));
		click("btnImportTheme");
		assertFalse("not a theme", new File(custom, "aaa.xml").exists());
		Files.copy(new File(custom, "mine.xml").toPath(), toImport.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		click("btnImportTheme");
		assertTrue(new File(custom, "aaa.xml").exists());
		assertEquals("other.xml", shown());

		edit("Caret", Color.MAGENTA, false);
		fx.dialogs.answers.add(false);
		click("btnImportTheme");
		assertTrue("the changes are still there", modified());
		assertFalse(new File(custom, "aaa(1).xml").exists());
	}
}
