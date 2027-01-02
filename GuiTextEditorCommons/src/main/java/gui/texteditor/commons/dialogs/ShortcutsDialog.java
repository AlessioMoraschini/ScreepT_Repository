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
package gui.texteditor.commons.dialogs;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.AbstractTableModel;

import gui.commons.imagestudio.DialogFit;
import gui.texteditor.commons.om.EditorKeymap;
import gui.texteditor.commons.om.EditorKeymap.Entry;
import gui.texteditor.commons.om.EditorKeymap.Stroke;
import various.common.light.gui.ShortcutKeys;
import various.common.light.i18n.I18n;

/** Table of the editor shortcuts: select one, press "Change" and then the new keys. Save applies them at once to the open tabs. */
public final class ShortcutsDialog {

	private ShortcutsDialog() {
	}

	/** @param persist receives the text to store in the configuration (see {@link EditorKeymap#serialize()}) */
	public static void show(Window owner, final Consumer<String> persist) {
		create(owner, persist).setVisible(true);
	}

	static JDialog create(Window owner, final Consumer<String> persist) {
		final List<Entry> entries = EditorKeymap.entries();
		// working copy: only the changed keys
		final Map<String, Stroke> changed = new LinkedHashMap<String, Stroke>();
		for (Entry e : entries) {
			Stroke now = EditorKeymap.current(e);
			if (!now.equals(e.def)) {
				changed.put(e.id, now);
			}
		}

		final JDialog dialog = new JDialog(owner, I18n.t("keys.title"), JDialog.ModalityType.APPLICATION_MODAL);
		dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

		final AbstractTableModel model = new AbstractTableModel() {
			@Override
			public int getRowCount() {
				return entries.size();
			}

			@Override
			public int getColumnCount() {
				return 3;
			}

			@Override
			public String getColumnName(int c) {
				return c == 0 ? I18n.t("keys.col_action") : c == 1 ? I18n.t("keys.col_shortcut") : I18n.t("keys.col_default");
			}

			@Override
			public Object getValueAt(int row, int c) {
				Entry e = entries.get(row);
				if (c == 0) {
					return I18n.tr(e.label);
				}
				Stroke s = c == 1 && changed.containsKey(e.id) ? changed.get(e.id) : e.def;
				return s.display() + (c == 1 && changed.containsKey(e.id) ? "  *" : "");
			}
		};
		final JTable table = new JTable(model);
		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		table.setRowHeight(table.getRowHeight() + 4);
		table.getColumnModel().getColumn(0).setPreferredWidth(260);
		table.getColumnModel().getColumn(1).setPreferredWidth(170);
		table.getColumnModel().getColumn(2).setPreferredWidth(170);
		table.getTableHeader().setReorderingAllowed(false);
		table.setRowSelectionInterval(0, 0);

		final JLabel status = new JLabel(" ");
		final Runnable change = () -> {
			int row = table.getSelectedRow();
			if (row < 0) {
				return;
			}
			Entry entry = entries.get(row);
			Stroke picked = capture(dialog, entry, changed);
			if (picked != null) {
				if (picked.equals(entry.def)) {
					changed.remove(entry.id);
				} else {
					changed.put(entry.id, picked);
				}
				model.fireTableRowsUpdated(row, row);
				status.setText(" ");
			}
		};
		table.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() == 2) {
					change.run();
				}
			}
		});

		JButton btnChange = new JButton(I18n.t("keys.change"));
		btnChange.addActionListener(e -> change.run());
		JButton btnReset = new JButton(I18n.t("keys.reset"));
		btnReset.addActionListener(e -> {
			int row = table.getSelectedRow();
			if (row >= 0) {
				changed.remove(entries.get(row).id);
				model.fireTableRowsUpdated(row, row);
			}
		});
		JButton btnResetAll = new JButton(I18n.t("keys.reset_all"));
		btnResetAll.addActionListener(e -> {
			changed.clear();
			model.fireTableDataChanged();
		});
		JButton btnSave = new JButton(I18n.t("keys.save"));
		btnSave.addActionListener(e -> {
			EditorKeymap.replaceAll(changed);
			persist.accept(EditorKeymap.serialize());
			dialog.dispose();
		});
		JButton btnCancel = new JButton(I18n.t("keys.cancel"));
		btnCancel.addActionListener(e -> dialog.dispose()); // cancelled by user

		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
		buttons.add(btnChange);
		buttons.add(btnReset);
		buttons.add(btnResetAll);
		buttons.add(btnSave);
		buttons.add(btnCancel);

		JPanel south = new JPanel(new BorderLayout(0, 6));
		south.add(status, BorderLayout.NORTH);
		south.add(buttons, BorderLayout.CENTER);

		JPanel content = new JPanel(new BorderLayout(0, 8));
		content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
		content.add(new JLabel(I18n.t("keys.hint")), BorderLayout.NORTH);
		JScrollPane scroll = new JScrollPane(table);
		scroll.setPreferredSize(new Dimension(620, 380));
		content.add(scroll, BorderLayout.CENTER);
		content.add(south, BorderLayout.SOUTH);
		dialog.setContentPane(content);
		DialogFit.apply(dialog, owner);
		return dialog;
	}

	/** Asks for the new keys. Returns null when cancelled (Esc) or when the keys cannot be used (the reason is shown) */
	private static Stroke capture(Window owner, final Entry entry, final Map<String, Stroke> changed) {
		return capture(owner, I18n.tr(entry.label), s -> EditorKeymap.conflict(entry, s, changed));
	}

	/**
	 * Asks for a key combination.
	 * @param label what the key is for (shown in the question)
	 * @param validator why a combination cannot be used (an id of the language pack), or null when it is fine
	 */
	static Stroke capture(Window owner, String label, final java.util.function.Function<Stroke, String> validator) {
		final JDialog ask = new JDialog(owner, I18n.t("keys.press_title"), JDialog.ModalityType.APPLICATION_MODAL);
		ask.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
		final Stroke[] result = new Stroke[1];
		final JLabel message = new JLabel(I18n.fmt("keys.press_keys", label));
		final JTextField field = new JTextField(22);
		field.setEditable(false);
		field.setHorizontalAlignment(JTextField.CENTER);
		field.setFocusTraversalKeysEnabled(false);
		// the global shortcut listeners must not react while the keys are being recorded
		field.putClientProperty(ShortcutKeys.CAPTURE_ALL_KEYS, Boolean.TRUE);
		field.addKeyListener(new KeyAdapter() {
			@Override
			public void keyPressed(KeyEvent e) {
				e.consume();
				if (e.getKeyCode() == KeyEvent.VK_ESCAPE && !e.isControlDown() && !e.isAltDown() && !e.isShiftDown()) {
					ask.dispose(); // cancelled by user
					return;
				}
				int k = e.getKeyCode();
				if (k == KeyEvent.VK_CONTROL || k == KeyEvent.VK_SHIFT || k == KeyEvent.VK_ALT || k == KeyEvent.VK_META || k == KeyEvent.VK_ALT_GRAPH) {
					return; // waiting for the real key
				}
				Stroke s = Stroke.of(e);
				field.setText(s.display());
				String problem = validator.apply(s);
				if (problem == null) {
					result[0] = s;
					ask.dispose();
				} else {
					message.setText(I18n.t(problem));
				}
			}

			@Override
			public void keyTyped(KeyEvent e) {
				e.consume();
			}

			@Override
			public void keyReleased(KeyEvent e) {
				e.consume();
			}
		});
		JPanel content = new JPanel(new BorderLayout(0, 8));
		content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
		content.add(message, BorderLayout.NORTH);
		content.add(field, BorderLayout.CENTER);
		content.add(new JLabel(I18n.t("keys.press_esc")), BorderLayout.SOUTH);
		ask.setContentPane(content);
		DialogFit.apply(ask, owner);
		ask.setVisible(true);
		return result[0];
	}
}
