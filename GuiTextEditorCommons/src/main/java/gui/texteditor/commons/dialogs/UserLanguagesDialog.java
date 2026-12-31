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
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;

import gui.commons.imagestudio.DialogFit;
import gui.texteditor.commons.udl.UserLanguage;
import gui.texteditor.commons.udl.UserLanguages;
import various.common.light.gui.dialogs.msg.JOptionHelper;
import various.common.light.i18n.I18n;

/**
 * Editor of the user languages: name, extensions, keywords and types, comments and strings. Saved languages color the files with
 * their extensions from the next time they are opened; "Apply to this tab" does it now.
 */
public final class UserLanguagesDialog {

	private UserLanguagesDialog() {
	}

	/** @param applyToTab called with the language to use on the current tab (when "Apply to this tab" is pressed) */
	public static void show(Window owner, final Consumer<UserLanguage> applyToTab) {
		final JDialog dialog = new JDialog(owner, I18n.t("udl.title"), JDialog.ModalityType.APPLICATION_MODAL);
		dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

		final DefaultListModel<String> model = new DefaultListModel<String>();
		final List<UserLanguage> current = new ArrayList<UserLanguage>();
		final JList<String> list = I18n.userContent(new JList<String>(model));
		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

		final JTextField name = new JTextField(22);
		final JTextField extensions = new JTextField(22);
		final JCheckBox caseSensitive = new JCheckBox(I18n.t("udl.case"), true);
		final JTextField lineComment = new JTextField(8);
		final JTextField blockStart = new JTextField(6);
		final JTextField blockEnd = new JTextField(6);
		final JTextField strings = new JTextField("\"'", 6);
		final JTextArea keywords = new JTextArea(5, 28);
		final JTextArea types = new JTextArea(3, 28);
		keywords.setLineWrap(true);
		types.setLineWrap(true);
		final JLabel status = new JLabel(" ");

		final Runnable reload = () -> {
			current.clear();
			current.addAll(UserLanguages.all());
			model.clear();
			for (UserLanguage l : current) {
				model.addElement(l.name);
			}
		};
		final Runnable clearForm = () -> {
			name.setText("");
			extensions.setText("");
			caseSensitive.setSelected(true);
			lineComment.setText("");
			blockStart.setText("");
			blockEnd.setText("");
			strings.setText("\"'");
			keywords.setText("");
			types.setText("");
		};
		list.addListSelectionListener(e -> {
			int row = list.getSelectedIndex();
			if (!e.getValueIsAdjusting() && row >= 0 && row < current.size()) {
				UserLanguage l = current.get(row);
				name.setText(l.name);
				extensions.setText(UserLanguage.join(l.extensions));
				caseSensitive.setSelected(l.caseSensitive);
				lineComment.setText(l.lineComment);
				blockStart.setText(l.blockStart);
				blockEnd.setText(l.blockEnd);
				strings.setText(l.stringDelimiters);
				keywords.setText(UserLanguage.join(l.keywords));
				types.setText(UserLanguage.join(l.types));
				status.setText(" ");
			}
		});

		final java.util.function.Supplier<UserLanguage> fromForm = () -> new UserLanguage(name.getText(), UserLanguage.split(extensions.getText()),
				caseSensitive.isSelected(), lineComment.getText(), blockStart.getText(), blockEnd.getText(), strings.getText(),
				UserLanguage.split(keywords.getText()), UserLanguage.split(types.getText()));

		JButton btnNew = new JButton(I18n.t("udl.new"));
		btnNew.addActionListener(e -> {
			list.clearSelection();
			clearForm.run();
			name.requestFocusInWindow();
		});
		JButton btnSave = new JButton(I18n.t("udl.save"));
		btnSave.addActionListener(e -> {
			if (name.getText().trim().isEmpty() || UserLanguage.split(extensions.getText()).isEmpty()
					|| new UserLanguage(name.getText(), UserLanguage.split(extensions.getText()), true, "", "", "", "", new ArrayList<String>(),
							new ArrayList<String>()).fileBaseName().replace("_", "").isEmpty()) {
				status.setText(I18n.t("udl.name_invalid"));
				return;
			}
			try {
				UserLanguages.save(fromForm.get());
				reload.run();
				list.setSelectedValue(name.getText().trim(), true);
				status.setText(" ");
			} catch (IOException ex) {
				status.setText(I18n.fmt("udl.error", ex.getMessage()));
			}
		});
		JButton btnDelete = new JButton(I18n.t("udl.delete"));
		btnDelete.addActionListener(e -> {
			int row = list.getSelectedIndex();
			if (row >= 0 && row < current.size() && new JOptionHelper(dialog).confirmDelete(I18n.fmt("udl.delete_question", current.get(row).name), I18n.t("udl.title"))) {
				try {
					UserLanguages.delete(current.get(row));
					reload.run();
					clearForm.run();
				} catch (IOException ex) {
					status.setText(I18n.fmt("udl.error", ex.getMessage()));
				}
			}
		});
		JButton btnApply = new JButton(I18n.t("udl.apply"));
		btnApply.addActionListener(e -> {
			int row = list.getSelectedIndex();
			if (row >= 0 && row < current.size() && applyToTab != null) {
				applyToTab.accept(current.get(row));
				dialog.dispose();
			}
		});
		JButton btnClose = new JButton(I18n.t("common.close"));
		btnClose.addActionListener(e -> dialog.dispose());

		JPanel form = new JPanel(new GridBagLayout());
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(3, 3, 3, 3);
		c.anchor = GridBagConstraints.WEST;
		int row = 0;
		row = addRow(form, c, row, I18n.t("udl.name"), name);
		row = addRow(form, c, row, I18n.t("udl.extensions"), extensions);
		c.gridx = 1;
		c.gridy = row++;
		form.add(caseSensitive, c);
		row = addRow(form, c, row, I18n.t("udl.line_comment"), lineComment);
		JPanel block = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
		block.add(blockStart);
		block.add(new JLabel("..."));
		block.add(blockEnd);
		row = addRow(form, c, row, I18n.t("udl.block_comment"), block);
		row = addRow(form, c, row, I18n.t("udl.strings"), strings);
		row = addRow(form, c, row, I18n.t("udl.keywords"), new JScrollPane(keywords));
		row = addRow(form, c, row, I18n.t("udl.types"), new JScrollPane(types));

		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
		buttons.add(btnNew);
		buttons.add(btnSave);
		buttons.add(btnDelete);
		buttons.add(btnApply);
		buttons.add(btnClose);

		JPanel right = new JPanel(new BorderLayout(0, 6));
		right.add(new JLabel(I18n.t("udl.hint")), BorderLayout.NORTH);
		right.add(form, BorderLayout.CENTER);
		JPanel south = new JPanel(new BorderLayout(0, 4));
		south.add(status, BorderLayout.NORTH);
		south.add(buttons, BorderLayout.CENTER);
		right.add(south, BorderLayout.SOUTH);

		JScrollPane listScroll = new JScrollPane(list);
		listScroll.setPreferredSize(new Dimension(170, 300));
		JPanel content = new JPanel(new BorderLayout(10, 0));
		content.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
		content.add(listScroll, BorderLayout.WEST);
		content.add(right, BorderLayout.CENTER);
		dialog.setContentPane(content);

		reload.run();
		if (!current.isEmpty()) {
			list.setSelectedIndex(0);
		}
		DialogFit.apply(dialog, owner);
		dialog.setVisible(true);
	}

	private static int addRow(JPanel form, GridBagConstraints c, int row, String label, JComponent field) {
		c.gridx = 0;
		c.gridy = row;
		c.fill = GridBagConstraints.NONE;
		c.weightx = 0;
		form.add(new JLabel(label), c);
		c.gridx = 1;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.weightx = 1;
		form.add(field, c);
		return row + 1;
	}

	/** Used by the tab: the language to use for a file, if any (kept here so that the menu does not know the storage) */
	public static UserLanguage languageOf(File file) {
		return UserLanguages.forFile(file);
	}
}
