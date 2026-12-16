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
package screept.gui.vault;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutionException;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import gui.commons.imagestudio.DialogFit;
import various.common.light.gui.PasswordPicker;
import various.common.light.i18n.I18n;

/** Takes one password out of a vault: asks which vault and its master password, then which entry. The vault is locked again at once. */
public final class VaultPicker implements PasswordPicker.Source {

	@Override
	public char[] pick(Component owner) {
		List<File> vaults = Vault.library(Vault.libraryDir());
		if (vaults.isEmpty()) {
			JOptionPane.showMessageDialog(owner, I18n.t("picker.no_vaults"), I18n.t("vault.title"), JOptionPane.INFORMATION_MESSAGE);
			return null;
		}
		Window window = owner instanceof Window ? (Window) owner : SwingUtilities.getWindowAncestor(owner);
		Chooser chooser = new Chooser(window, vaults);
		chooser.setVisible(true);
		return chooser.chosen;
	}

	/** The entries worth offering: those with a password, that match the search */
	static List<VaultEntry> offered(List<VaultEntry> entries, String query) {
		List<VaultEntry> out = new ArrayList<VaultEntry>();
		for (VaultEntry entry : entries) {
			if (entry.type == VaultEntry.Type.LOGIN && !entry.password.isEmpty() && entry.matches(query)) {
				out.add(entry);
			}
		}
		return out;
	}

	private static final class Chooser extends JDialog {
		private static final long serialVersionUID = 1L;

		private final CardLayout cards = new CardLayout();
		private final JPanel root = new JPanel(cards);
		private final JComboBox<String> names = new JComboBox<String>();
		private final JPasswordField master = new JPasswordField(20);
		private final JLabel status = new JLabel(" ");
		private final JButton unlock = new JButton(I18n.t("vault.unlock"));
		private final JTextField search = new JTextField();
		private final DefaultListModel<VaultEntry> model = new DefaultListModel<VaultEntry>();
		private final JList<VaultEntry> list = new JList<VaultEntry>(model);
		private final transient List<File> vaults;
		private transient Vault open;
		private char[] chosen;

		Chooser(Window owner, List<File> vaults) {
			super(owner, I18n.t("vault.title"), Dialog.ModalityType.APPLICATION_MODAL);
			setName("VaultFrame");
			this.vaults = vaults;
			setDefaultCloseOperation(DISPOSE_ON_CLOSE);
			for (File file : vaults) {
				names.addItem(Vault.displayName(file));
			}

			JPanel ask = new JPanel(new GridLayout(0, 1, 0, 6));
			ask.setBorder(BorderFactory.createEmptyBorder(16, 18, 10, 18));
			ask.add(names);
			ask.add(new JLabel(I18n.t("picker.master")));
			ask.add(master);
			ask.add(status);
			JPanel askButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
			askButtons.add(cancelButton());
			askButtons.add(unlock);
			ask.add(askButtons);
			unlock.addActionListener(e -> unlock());
			master.addActionListener(e -> unlock());
			root.add(ask, "ask");

			JPanel pick = new JPanel(new BorderLayout(0, 8));
			pick.setBorder(BorderFactory.createEmptyBorder(12, 14, 10, 14));
			search.putClientProperty("JTextField.placeholderText", I18n.t("vault.search"));
			search.getDocument().addDocumentListener(new DocumentListener() {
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
			pick.add(search, BorderLayout.NORTH);
			list.setFixedCellHeight(28);
			list.addMouseListener(new MouseAdapter() {
				@Override
				public void mouseClicked(MouseEvent e) {
					if (e.getClickCount() == 2) {
						insert();
					}
				}
			});
			pick.add(new JScrollPane(list), BorderLayout.CENTER);
			JButton insert = new JButton(I18n.t("password.insert"));
			insert.addActionListener(e -> insert());
			JPanel pickButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
			pickButtons.add(cancelButton());
			pickButtons.add(insert);
			pick.add(pickButtons, BorderLayout.SOUTH);
			root.add(pick, "pick");

			setContentPane(root);
			DialogFit.apply(this, owner, 380, 400);
		}

		private JButton cancelButton() {
			JButton cancel = new JButton(I18n.t("common.cancel"));
			cancel.addActionListener(e -> dispose());
			return cancel;
		}

		private void unlock() {
			if (!unlock.isEnabled()) {
				return;
			}
			final File file = vaults.get(names.getSelectedIndex());
			final char[] typed = master.getPassword();
			master.setText("");
			unlock.setEnabled(false);
			status.setText(I18n.t("vault.working"));
			new SwingWorker<Vault, Void>() {
				@Override
				protected Vault doInBackground() throws Exception {
					try {
						return Vault.open(file, typed);
					} finally {
						Arrays.fill(typed, '\0');
					}
				}

				@Override
				protected void done() {
					unlock.setEnabled(true);
					status.setText(" ");
					try {
						Vault result = get();
						if (!isDisplayable()) {
							result.lock();
							return;
						}
						open = result;
						refresh();
						cards.show(root, "pick");
						search.requestFocusInWindow();
					} catch (ExecutionException e) {
						status.setText(I18n.t("vault.wrong_password"));
					} catch (InterruptedException e) {
						Thread.currentThread().interrupt();
					}
				}
			}.execute();
		}

		private void refresh() {
			model.clear();
			if (open != null) {
				for (VaultEntry entry : offered(open.entries(), search.getText())) {
					model.addElement(entry);
				}
			}
			if (!model.isEmpty()) {
				list.setSelectedIndex(0);
			}
		}

		private void insert() {
			VaultEntry entry = list.getSelectedValue();
			if (entry != null) {
				chosen = entry.password.toCharArray();
				dispose();
			}
		}

		@Override
		public void dispose() {
			model.clear();
			if (open != null) {
				open.lock();
				open = null;
			}
			super.dispose();
		}
	}
}
