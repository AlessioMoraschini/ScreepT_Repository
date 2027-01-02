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
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;

import org.fife.ui.rtextarea.Macro;
import org.fife.ui.rtextarea.RTextArea;

import gui.commons.imagestudio.DialogFit;
import gui.texteditor.commons.om.ColumnTextArea;
import gui.texteditor.commons.om.EditorKeymap.Stroke;
import gui.texteditor.commons.om.MacroLibrary;
import various.common.light.i18n.I18n;

/**
 * Saved macros: play one (once or N times), save the last recorded one with a name, give each a key, delete. The macro is recorded
 * with Ctrl+F9 as before; here it gets a name and a place in the list.
 */
public final class MacrosDialog {

	private MacrosDialog() {
	}

	public static void show(Window owner, final ColumnTextArea area, final MacroLibrary library) {
		create(owner, area, library).setVisible(true);
	}

	@SuppressWarnings("unchecked")
	static JDialog create(Window owner, final ColumnTextArea area, final MacroLibrary library) {
		final JDialog dialog = new JDialog(owner, I18n.t("macros.title"), JDialog.ModalityType.APPLICATION_MODAL);
		dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

		final List<String>[] names = new List[] {library.names()};
		final Map<String, Stroke>[] keys = new Map[] {library.keys()};

		final AbstractTableModel model = new AbstractTableModel() {
			@Override
			public int getRowCount() {
				return names[0].size();
			}

			@Override
			public int getColumnCount() {
				return 2;
			}

			@Override
			public String getColumnName(int c) {
				return I18n.t(c == 0 ? "macros.col_name" : "macros.col_key");
			}

			@Override
			public Object getValueAt(int row, int c) {
				String name = names[0].get(row);
				if (c == 0) {
					return name;
				}
				Stroke s = keys[0].get(name);
				return s == null ? "" : s.display();
			}
		};
		final JTable table = I18n.userContent(new JTable(model));
		table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		table.setFillsViewportHeight(true);

		final JLabel status = new JLabel(" ");
		final JTextField repeat = new JTextField("1", 5);

		final Runnable reload = () -> {
			names[0] = library.names();
			keys[0] = library.keys();
			model.fireTableDataChanged();
		};
		final Runnable play = () -> {
			int row = table.getSelectedRow();
			if (row < 0) {
				return;
			}
			final String name = names[0].get(row);
			int times;
			try {
				times = Integer.parseInt(repeat.getText().trim());
			} catch (NumberFormatException e) {
				status.setText(I18n.t("macros.repeat_invalid"));
				return;
			}
			if (times < 1 || times > MacroLibrary.MAX_REPEAT) {
				status.setText(I18n.t("macros.repeat_invalid"));
				return;
			}
			final int count = times;
			dialog.dispose();
			SwingUtilities.invokeLater(() -> {
				area.requestFocusInWindow();
				library.play(area, name, count);
			});
		};
		table.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() == 2) {
					play.run();
				}
			}
		});

		JButton btnPlay = new JButton(I18n.t("macros.play"));
		btnPlay.addActionListener(e -> play.run());

		JButton btnSave = new JButton(I18n.t("macros.save_current"));
		btnSave.addActionListener(e -> {
			Macro current = RTextArea.getCurrentMacro();
			if (current == null || current.getMacroRecords().isEmpty()) {
				status.setText(I18n.t("macros.none_current"));
				return;
			}
			Object typed = JOptionPane.showInputDialog(dialog, I18n.t("macros.name_prompt"), I18n.t("macros.title"), JOptionPane.QUESTION_MESSAGE, null, null, "");
			if (typed == null) {
				return; // cancelled by user
			}
			String name = MacroLibrary.cleanName(typed.toString());
			if (name == null) {
				status.setText(I18n.t("macros.name_invalid"));
				return;
			}
			if (library.exists(name) && JOptionPane.showConfirmDialog(dialog, I18n.fmt("macros.overwrite", name), I18n.t("macros.title"),
					JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
				return;
			}
			try {
				library.save(name, current);
				reload.run();
				status.setText(" ");
			} catch (IOException ex) {
				status.setText(I18n.fmt("macros.error", ex.getMessage()));
			}
		});

		JButton btnKey = new JButton(I18n.t("macros.set_key"));
		btnKey.addActionListener(e -> {
			int row = table.getSelectedRow();
			if (row < 0) {
				return;
			}
			final String name = names[0].get(row);
			Stroke picked = ShortcutsDialog.capture(dialog, name, s -> library.conflict(name, s, area));
			if (picked != null) {
				try {
					library.setKey(name, picked);
					reload.run();
					table.setRowSelectionInterval(row, row);
					status.setText(" ");
				} catch (IOException ex) {
					status.setText(I18n.fmt("macros.error", ex.getMessage()));
				}
			}
		});

		JButton btnClearKey = new JButton(I18n.t("macros.clear_key"));
		btnClearKey.addActionListener(e -> {
			int row = table.getSelectedRow();
			if (row < 0) {
				return;
			}
			try {
				library.setKey(names[0].get(row), null);
				reload.run();
				table.setRowSelectionInterval(row, row);
			} catch (IOException ex) {
				status.setText(I18n.fmt("macros.error", ex.getMessage()));
			}
		});

		JButton btnDelete = new JButton(I18n.t("macros.delete"));
		btnDelete.addActionListener(e -> {
			int row = table.getSelectedRow();
			if (row < 0) {
				return;
			}
			try {
				library.delete(names[0].get(row));
				reload.run();
			} catch (IOException ex) {
				status.setText(I18n.fmt("macros.error", ex.getMessage()));
			}
		});

		JButton btnClose = new JButton(I18n.t("common.close"));
		btnClose.addActionListener(e -> dialog.dispose());

		JPanel playRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
		playRow.add(btnPlay);
		playRow.add(new JLabel(I18n.t("macros.repeat")));
		playRow.add(repeat);

		JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
		actions.add(btnSave);
		actions.add(btnKey);
		actions.add(btnClearKey);
		actions.add(btnDelete);
		actions.add(btnClose);

		JPanel south = new JPanel(new BorderLayout(0, 6));
		JPanel rows = new JPanel(new BorderLayout(0, 6));
		rows.add(playRow, BorderLayout.NORTH);
		rows.add(actions, BorderLayout.CENTER);
		south.add(status, BorderLayout.NORTH);
		south.add(rows, BorderLayout.CENTER);

		JPanel content = new JPanel(new BorderLayout(0, 8));
		content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
		content.add(new JLabel(I18n.t("macros.hint")), BorderLayout.NORTH);
		JScrollPane scroll = new JScrollPane(table);
		scroll.setPreferredSize(new Dimension(520, 260));
		content.add(scroll, BorderLayout.CENTER);
		content.add(south, BorderLayout.SOUTH);
		dialog.setContentPane(content);
		if (!names[0].isEmpty()) {
			table.setRowSelectionInterval(0, 0);
		}
		DialogFit.apply(dialog, owner);
		return dialog;
	}
}
