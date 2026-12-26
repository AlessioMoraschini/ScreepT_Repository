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
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.lang.reflect.Field;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.metal.MetalLookAndFeel;
import javax.swing.plaf.nimbus.NimbusLookAndFeel;
import javax.swing.text.JTextComponent;

import org.fife.rsta.ui.search.SearchEvent;
import org.fife.rsta.ui.search.SearchListener;
import org.junit.Assume;
import org.junit.Test;

import gui.texteditor.commons.filesearch.FileSearchActions;
import gui.texteditor.commons.filesearch.content.FileContentSearchDialog;
import various.common.light.files.om.SearchResult;

/** The search buttons follow the typed text at once (no thread looks at it), also after a change of theme */
public class ComboTextWatcherTest {

	private static JTextComponent field(JComboBox<?> combo) {
		return (JTextComponent) combo.getEditor().getEditorComponent();
	}

	private static Object get(Object from, String name) throws Exception {
		for (Class<?> c = from.getClass(); c != null; c = c.getSuperclass()) {
			try {
				Field f = c.getDeclaredField(name);
				f.setAccessible(true);
				return f.get(from);
			} catch (NoSuchFieldException e) {
				// in the parent
			}
		}
		throw new NoSuchFieldException(name);
	}

	@Test
	public void aNewTextFieldIsFollowedToo() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			int[] calls = new int[1];
			JComboBox<String> combo = new JComboBox<>();
			combo.setEditable(true);
			ComboTextWatcher.watch(combo, () -> calls[0]++);
			field(combo).setText("a");
			assertEquals(1, calls[0]);
			JTextComponent before = field(combo);
			combo.setEditor(new javax.swing.plaf.basic.BasicComboBoxEditor());
			assertNotSame(before, field(combo));
			calls[0] = 0;
			field(combo).setText("b");
			assertEquals(1, calls[0]);
		});
	}

	@Test(timeout = 60000)
	public void theButtonsOfTheTwoSearchWindowsFollowTheText() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		LookAndFeel previous = UIManager.getLookAndFeel();
		Throwable[] failure = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				UIManager.setLookAndFeel(new NimbusLookAndFeel());
				FindDialogFork find = new FindDialogFork((Frame) null, new SearchListener() {
					@Override
					public void searchEvent(SearchEvent e) {
					}

					@Override
					public String getSelectedText() {
						return null;
					}
				});
				FileContentSearchDialog files = new FileContentSearchDialog((JFrame) null, new FileSearchActions() {
					@Override
					public void fileSearchUpdater(SearchResult searchResult) {
					}

					@Override
					public void resultView(SearchResult searchResult, int viewLine) {
					}
				});
				check((JComboBox<?>) get(find, "findTextCombo"), (JButton) get(find, "findNextButton"));
				check((JComboBox<?>) get(files, "findTextCombo"), (JButton) get(files, "searchButton"));
				UIManager.setLookAndFeel(new MetalLookAndFeel());
				SwingUtilities.updateComponentTreeUI(find);
				SwingUtilities.updateComponentTreeUI(files);
				check((JComboBox<?>) get(find, "findTextCombo"), (JButton) get(find, "findNextButton"));
				check((JComboBox<?>) get(files, "findTextCombo"), (JButton) get(files, "searchButton"));
				find.dispose();
				files.dispose();
			} catch (Throwable t) {
				failure[0] = t;
			} finally {
				FileContentSearchDialog.singletonInstance = null;
				try {
					UIManager.setLookAndFeel(previous);
				} catch (Exception e) {
					failure[0] = failure[0] == null ? e : failure[0];
				}
			}
		});
		if (failure[0] != null) {
			throw new AssertionError(failure[0]);
		}
	}

	private static void check(JComboBox<?> combo, JButton button) {
		field(combo).setText("");
		assertFalse("nothing to look for", button.isEnabled());
		field(combo).setText("word");
		assertTrue("a word to look for", button.isEnabled());
		field(combo).setText("");
		assertFalse("the word was deleted", button.isEnabled());
	}
}
