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
package gui.texteditor.commons.dialogs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.event.WindowEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JList;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.texteditor.commons.udl.UserLanguage;
import gui.texteditor.commons.udl.UserLanguages;
import various.common.light.gui.dialogs.msg.JOptionHelper;
import various.common.light.i18n.I18n;

/** The window of the user languages: what was typed is not lost, a renamed language does not stay with the old name (the dialog is never shown) */
public class UserLanguagesDialogTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final List<Integer> answers = new LinkedList<>();
	private final List<String> questions = new ArrayList<>();
	private JDialog dialog;

	@Before
	public void open() throws Exception {
		Assume.assumeFalse("needs a display server (never shown)", GraphicsEnvironment.isHeadless());
		UserLanguages.setFolder(tmp.newFolder("languages"));
		UserLanguages.save(language("Alpha"));
		UserLanguages.save(language("Beta"));
		SwingUtilities.invokeAndWait(() -> {
			dialog = new JDialog();
			UserLanguagesDialog.fill(dialog, null, new JOptionHelper(null) {
				@Override
				public int yesNoOrCanc(String msg, String title) {
					questions.add(msg);
					return answers.remove(0);
				}

				@Override
				public boolean askOverwriteFile(File file) {
					questions.add("overwrite " + file);
					return answers.remove(0) == OK;
				}
			});
		});
	}

	@After
	public void close() throws Exception {
		if (dialog != null) {
			SwingUtilities.invokeAndWait(dialog::dispose);
		}
		UserLanguages.setFolder(null);
	}

	private static UserLanguage language(String name) {
		return new UserLanguage(name, Arrays.asList(name.toLowerCase()), true, "", "", "", "", Arrays.asList("word"), new ArrayList<String>());
	}

	private static <T extends Component> List<T> all(Container in, Class<T> type) {
		List<T> out = new ArrayList<>();
		for (Component c : in.getComponents()) {
			if (type.isInstance(c)) {
				out.add(type.cast(c));
			}
			if (c instanceof Container) {
				out.addAll(all((Container) c, type));
			}
		}
		return out;
	}

	private JTextField name() {
		return all(dialog.getContentPane(), JTextField.class).get(0);
	}

	private JList<?> list() {
		return all(dialog.getContentPane(), JList.class).get(0);
	}

	private void press(String id) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			for (JButton b : all(dialog.getContentPane(), JButton.class)) {
				if (I18n.t(id).equals(b.getText())) {
					b.doClick(0);
				}
			}
		});
	}

	private void type(String text) throws Exception {
		SwingUtilities.invokeAndWait(() -> name().setText(text));
	}

	private void select(int row) throws Exception {
		SwingUtilities.invokeAndWait(() -> list().setSelectedIndex(row));
	}

	@Test
	public void renamingDoesNotLeaveTheOldOne() throws Exception {
		type("Gamma");
		press("udl.save");
		assertNull(UserLanguages.byName("Alpha"));
		assertEquals(Arrays.asList("alpha"), new ArrayList<>(UserLanguages.byName("Gamma").extensions));
		assertEquals(2, UserLanguages.all().size());
		assertEquals("Gamma", list().getSelectedValue());
		type("GAMMA");
		press("udl.save");
		assertEquals("GAMMA", UserLanguages.byName("gamma").name);
		assertEquals(2, UserLanguages.all().size());
		assertTrue(questions.isEmpty());
	}

	@Test
	public void theNameOfAnotherLanguageAsks() throws Exception {
		type("Beta");
		answers.add(JOptionHelper.NO);
		press("udl.save");
		assertEquals(2, UserLanguages.all().size());
		assertTrue(UserLanguages.byName("Beta").hasExtension("beta"));
		answers.add(JOptionHelper.OK);
		press("udl.save");
		assertEquals(1, UserLanguages.all().size());
		assertTrue(UserLanguages.byName("Beta").hasExtension("alpha"));
	}

	@Test
	public void changesAreNotLostWithoutAsking() throws Exception {
		SwingUtilities.invokeAndWait(() -> dialog.pack());
		type("Gamma");
		answers.add(JOptionHelper.CANC);
		select(1);
		assertEquals("Gamma", name().getText());
		assertEquals(0, list().getSelectedIndex());
		answers.add(JOptionHelper.CANC);
		press("udl.new");
		assertEquals("Gamma", name().getText());
		answers.add(JOptionHelper.CANC);
		SwingUtilities.invokeAndWait(() -> dialog.dispatchEvent(new WindowEvent(dialog, WindowEvent.WINDOW_CLOSING)));
		assertTrue("still open", dialog.isDisplayable());
		answers.add(JOptionHelper.OK);
		select(1); // Beta; the list becomes Beta, Gamma
		assertNotNull(UserLanguages.byName("Gamma"));
		assertEquals("Beta", list().getSelectedValue());
		assertEquals("Beta", name().getText());
		type("Delta");
		answers.add(JOptionHelper.NO);
		press("common.close");
		assertFalse(dialog.isDisplayable());
		assertNotNull(UserLanguages.byName("Beta"));
		assertNull(UserLanguages.byName("Delta"));
		assertEquals(5, questions.size());
	}

	@Test
	public void aNewLanguageIsAdded() throws Exception {
		press("udl.new");
		SwingUtilities.invokeAndWait(() -> {
			name().setText("C++");
			all(dialog.getContentPane(), JTextField.class).get(1).setText("cpp .hpp");
		});
		press("udl.save");
		assertEquals(3, UserLanguages.all().size());
		press("common.close");
		assertFalse(dialog.isDisplayable());
		assertTrue(questions.isEmpty());
	}
}
