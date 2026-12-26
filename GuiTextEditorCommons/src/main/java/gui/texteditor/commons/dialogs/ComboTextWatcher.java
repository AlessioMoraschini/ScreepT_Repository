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

import javax.swing.JComboBox;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;

/** Tells when the text typed in an editable combo changes, also after a change of theme gave the combo a new text field */
public final class ComboTextWatcher {

	private ComboTextWatcher() {
	}

	public static void watch(JComboBox<?> combo, Runnable onChange) {
		DocumentListener listener = new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				onChange.run();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				onChange.run();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				onChange.run();
			}
		};
		follow(combo, listener);
		combo.addPropertyChangeListener("editor", e -> {
			// while the theme changes the combo has no text field for an instant
			if (follow(combo, listener)) {
				onChange.run();
			}
		});
		combo.addActionListener(e -> onChange.run());
	}

	private static boolean follow(JComboBox<?> combo, DocumentListener listener) {
		if (combo.getEditor() != null && combo.getEditor().getEditorComponent() instanceof JTextComponent) {
			JTextComponent field = (JTextComponent) combo.getEditor().getEditorComponent();
			field.getDocument().removeDocumentListener(listener);
			field.getDocument().addDocumentListener(listener);
			return true;
		}
		return false;
	}
}
