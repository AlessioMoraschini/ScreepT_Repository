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
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import gui.commons.imagestudio.DialogFit;
import gui.texteditor.commons.utils.SequenceNumbers;
import various.common.light.i18n.I18n;

/** Asks how to number the lines of the column editor: first number, step, repeat, base and zero padding, with a preview */
public final class SequenceDialog {

	private static final int[] BASES = {10, 16, 8, 2};
	private static final String[] BASE_NAMES = {"10", "16 (hex)", "8 (oct)", "2 (bin)"};

	private SequenceDialog() {
	}

	/** Returns the numbers wanted, or null when cancelled */
	public static SequenceNumbers ask(Window owner) {
		final JDialog dialog = new JDialog(owner, I18n.t("numbers.title"), JDialog.ModalityType.APPLICATION_MODAL);
		dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
		final SequenceNumbers[] result = new SequenceNumbers[1];

		final JTextField start = new JTextField("1", 8);
		final JTextField step = new JTextField("1", 8);
		final JTextField repeat = new JTextField("1", 8);
		final JComboBox<String> base = new JComboBox<String>(BASE_NAMES);
		final JCheckBox zeros = new JCheckBox(I18n.t("numbers.zero_pad"));
		final JLabel preview = new JLabel(" ");

		final Runnable refresh = () -> {
			SequenceNumbers n = read(start, step, repeat, base, zeros);
			preview.setText(n == null ? I18n.t("numbers.invalid") : preview(n));
		};
		DocumentListener changed = new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				refresh.run();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				refresh.run();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				refresh.run();
			}
		};
		start.getDocument().addDocumentListener(changed);
		step.getDocument().addDocumentListener(changed);
		repeat.getDocument().addDocumentListener(changed);
		base.addActionListener(e -> refresh.run());
		zeros.addActionListener(e -> refresh.run());

		JPanel form = new JPanel(new GridLayout(0, 2, 8, 6));
		form.add(new JLabel(I18n.t("numbers.start")));
		form.add(start);
		form.add(new JLabel(I18n.t("numbers.step")));
		form.add(step);
		form.add(new JLabel(I18n.t("numbers.repeat")));
		form.add(repeat);
		form.add(new JLabel(I18n.t("numbers.base")));
		form.add(base);
		form.add(new JLabel(" "));
		form.add(zeros);

		JButton ok = new JButton(I18n.t("numbers.insert"));
		ok.addActionListener(e -> {
			SequenceNumbers n = read(start, step, repeat, base, zeros);
			if (n != null) {
				result[0] = n;
				dialog.dispose();
			}
		});
		JButton cancel = new JButton(I18n.t("common.cancel"));
		cancel.addActionListener(e -> dialog.dispose()); // cancelled by user
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
		buttons.add(ok);
		buttons.add(cancel);

		JPanel content = new JPanel(new BorderLayout(0, 10));
		content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
		content.add(form, BorderLayout.NORTH);
		content.add(preview, BorderLayout.CENTER);
		content.add(buttons, BorderLayout.SOUTH);
		dialog.setContentPane(content);
		dialog.getRootPane().setDefaultButton(ok);
		refresh.run();
		DialogFit.apply(dialog, owner);
		dialog.setVisible(true);
		return result[0];
	}

	private static SequenceNumbers read(JTextField start, JTextField step, JTextField repeat, JComboBox<String> base, JCheckBox zeros) {
		try {
			long first = Long.parseLong(start.getText().trim());
			long by = Long.parseLong(step.getText().trim());
			int times = Integer.parseInt(repeat.getText().trim());
			if (times < 1 || Math.abs(first) > 1_000_000_000_000L || Math.abs(by) > 1_000_000_000L) {
				return null;
			}
			return new SequenceNumbers(first, by, times, BASES[Math.max(0, base.getSelectedIndex())], zeros.isSelected());
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static String preview(SequenceNumbers numbers) {
		StringBuilder sb = new StringBuilder("<html>");
		String[] texts = numbers.texts(6);
		for (int i = 0; i < texts.length; i++) {
			sb.append(i > 0 ? ",&nbsp; " : "").append(texts[i]);
		}
		return sb.append(" ...</html>").toString();
	}
}
