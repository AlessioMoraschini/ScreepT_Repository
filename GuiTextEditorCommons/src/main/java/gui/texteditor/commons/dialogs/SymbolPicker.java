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
import java.awt.Font;
import java.awt.Window;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;

import gui.commons.imagestudio.DialogFit;
import gui.texteditor.commons.utils.SymbolOutline;
import gui.texteditor.commons.utils.SymbolOutline.Symbol;
import various.common.light.i18n.I18n;

/** Small window with the functions/classes/titles of the text, filtered while typing: Enter or double click jumps to the line */
public final class SymbolPicker {

	private SymbolPicker() {
	}

	public static void show(Window owner, final RSyntaxTextArea area) {
		final List<Symbol> all = SymbolOutline.scan(area.getText(), area.getSyntaxEditingStyle());
		final JDialog dialog = new JDialog(owner, I18n.fmt("symbols.title", all.size()), JDialog.ModalityType.MODELESS);
		dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

		final DefaultListModel<Symbol> model = new DefaultListModel<Symbol>();
		for (Symbol s : all) {
			model.addElement(s);
		}
		final JList<Symbol> list = new JList<Symbol>(model);
		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
		((javax.swing.JComponent) list.getCellRenderer()).putClientProperty("i18n.content", Boolean.TRUE); // names of the file: never translated
		list.setVisibleRowCount(16);
		if (!model.isEmpty()) {
			list.setSelectedIndex(0);
		}

		final JTextField filter = new JTextField();
		filter.setToolTipText(I18n.t("symbols.filter"));

		final Runnable jump = () -> {
			Symbol picked = list.getSelectedValue();
			if (picked == null) {
				return;
			}
			try {
				area.setCaretPosition(area.getLineStartOffset(picked.line));
				area.select(area.getLineStartOffset(picked.line), area.getLineEndOffset(picked.line) - 1);
			} catch (BadLocationException e1) {
				// the text changed after the scan: the line is gone, nothing to select
			}
			dialog.dispose();
			area.requestFocusInWindow();
		};

		filter.getDocument().addDocumentListener(new DocumentListener() {
			private void refresh() {
				String needle = filter.getText().trim().toLowerCase();
				model.clear();
				for (Symbol s : all) {
					if (needle.isEmpty() || s.label.toLowerCase().contains(needle)) {
						model.addElement(s);
					}
				}
				if (!model.isEmpty()) {
					list.setSelectedIndex(0);
				}
			}

			@Override
			public void insertUpdate(DocumentEvent e) {
				refresh();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				refresh();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				refresh();
			}
		});
		// arrows and Enter work from the filter field, so the hands stay on the keyboard
		filter.addKeyListener(new KeyAdapter() {
			@Override
			public void keyPressed(KeyEvent e) {
				int size = model.getSize();
				int current = list.getSelectedIndex();
				if (e.getKeyCode() == KeyEvent.VK_DOWN && size > 0) {
					list.setSelectedIndex(Math.min(size - 1, current + 1));
					list.ensureIndexIsVisible(list.getSelectedIndex());
				} else if (e.getKeyCode() == KeyEvent.VK_UP && size > 0) {
					list.setSelectedIndex(Math.max(0, current - 1));
					list.ensureIndexIsVisible(list.getSelectedIndex());
				} else if (e.getKeyCode() == KeyEvent.VK_ENTER) {
					jump.run();
				} else if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
					dialog.dispose();
				}
			}
		});
		list.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() == 2) {
					jump.run();
				}
			}
		});

		JPanel content = new JPanel(new BorderLayout(0, 6));
		content.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
		content.add(filter, BorderLayout.NORTH);
		JScrollPane scroll = new JScrollPane(list);
		scroll.setPreferredSize(new Dimension(560, 320));
		if (all.isEmpty()) {
			content.add(new JLabel(I18n.t("symbols.none")), BorderLayout.CENTER);
		} else {
			content.add(scroll, BorderLayout.CENTER);
		}
		dialog.setContentPane(content);
		DialogFit.apply(dialog, owner);
		dialog.setVisible(true);
		filter.requestFocusInWindow();
	}
}
