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
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.text.DefaultEditorKit;

import org.fife.ui.rtextarea.RTextArea;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.texteditor.commons.om.ColumnTextArea;
import gui.texteditor.commons.om.EditorKeymap;
import gui.texteditor.commons.om.EditorKeymap.Stroke;
import gui.texteditor.commons.om.MacroLibrary;
import various.common.light.i18n.I18n;

/** The windows of the macros and of the shortcuts (never shown) */
public class MacrosAndShortcutsDialogTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final List<String> saved = new ArrayList<>();
	private ColumnTextArea area;
	private MacroLibrary library;
	private JDialog dialog;
	private String keymapBefore;

	@Before
	public void needsDisplay() {
		Assume.assumeFalse("needs a display server (never shown)", GraphicsEnvironment.isHeadless());
		keymapBefore = EditorKeymap.serialize();
	}

	@After
	public void close() throws Exception {
		if (keymapBefore != null) {
			SwingUtilities.invokeAndWait(() -> {
				EditorKeymap.load(keymapBefore);
				if (dialog != null) {
					dialog.dispose();
				}
			});
		}
	}

	private void openMacros(String... names) throws Exception {
		library = new MacroLibrary(new File(tmp.getRoot(), "macros"));
		SwingUtilities.invokeAndWait(() -> {
			area = new ColumnTextArea(false);
			try {
				for (String name : names) {
					RTextArea.beginRecordingMacro();
					area.getActionMap().get(DefaultEditorKit.defaultKeyTypedAction).actionPerformed(new ActionEvent(area, ActionEvent.ACTION_PERFORMED, name));
					RTextArea.endRecordingMacro();
					library.save(name, RTextArea.getCurrentMacro());
				}
			} catch (Exception e) {
				throw new AssertionError(e);
			}
			area.setText("");
			dialog = MacrosDialog.create(null, area, library);
		});
	}

	private <T extends Component> List<T> all(Container parent, Class<T> type) {
		List<T> found = new ArrayList<>();
		for (Component c : parent.getComponents()) {
			if (type.isInstance(c)) {
				found.add(type.cast(c));
			}
			if (c instanceof Container) {
				found.addAll(all((Container) c, type));
			}
		}
		return found;
	}

	private void press(String id) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			for (JButton b : all(dialog.getContentPane(), JButton.class)) {
				if (I18n.t(id).equals(b.getText())) {
					b.doClick(0);
					return;
				}
			}
			throw new AssertionError("no button " + id);
		});
		SwingUtilities.invokeAndWait(() -> { }); // what the button left for later
	}

	private boolean says(String id) {
		for (JLabel label : all(dialog.getContentPane(), JLabel.class)) {
			if (I18n.t(id).equals(label.getText())) {
				return true;
			}
		}
		return false;
	}

	private JTable table() {
		return all(dialog.getContentPane(), JTable.class).get(0);
	}

	@Test
	public void aMacroIsPlayedTheTimesAskedAndWrongNumbersAreTold() throws Exception {
		openMacros("A");
		JTextField repeat = all(dialog.getContentPane(), JTextField.class).get(0);
		for (String wrong : new String[] { "", "0", "-1", "abc", "99999999999" }) {
			SwingUtilities.invokeAndWait(() -> repeat.setText(wrong));
			press("macros.play");
			assertTrue(wrong, says("macros.repeat_invalid"));
			assertTrue(wrong, dialog.isDisplayable());
			assertEquals(wrong, "", area.getText());
		}
		SwingUtilities.invokeAndWait(() -> repeat.setText(" 3 "));
		press("macros.play");
		assertEquals("AAA", area.getText());
		assertFalse(dialog.isDisplayable());
	}

	@Test
	public void theKeyIsRemovedAndTheSelectedMacroDeleted() throws Exception {
		openMacros("A", "B");
		library.setKey("B", new Stroke(KeyEvent.VK_F8, false, false, false));
		SwingUtilities.invokeAndWait(() -> table().setRowSelectionInterval(1, 1));
		press("macros.clear_key");
		assertTrue(library.keys().isEmpty());
		assertEquals("the same macro stays selected", 1, table().getSelectedRow());
		press("macros.delete");
		assertEquals(Arrays.asList("A"), library.names());
		press("macros.delete");
		assertEquals("nothing selected, nothing deleted", Arrays.asList("A"), library.names());
	}

	@Test
	public void shortcutsGoBackToTheDefaultsOnlyWhenSaved() throws Exception {
		EditorKeymap.Entry first = EditorKeymap.entries().get(0);
		SwingUtilities.invokeAndWait(() -> {
			EditorKeymap.replaceAll(Collections.singletonMap(first.id, new Stroke(KeyEvent.VK_F12, true, true, true)));
			dialog = ShortcutsDialog.create(null, saved::add);
		});
		String custom = EditorKeymap.serialize();
		assertTrue(String.valueOf(table().getValueAt(0, 1)).endsWith("*"));
		press("keys.reset");
		assertFalse(String.valueOf(table().getValueAt(0, 1)).endsWith("*"));
		press("keys.cancel");
		assertEquals(custom, EditorKeymap.serialize());
		assertTrue(saved.isEmpty());

		SwingUtilities.invokeAndWait(() -> dialog = ShortcutsDialog.create(null, saved::add));
		press("keys.reset_all");
		press("keys.save");
		assertEquals(Arrays.asList(""), saved);
		assertEquals(first.def, EditorKeymap.current(first));
	}
}
