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

import java.awt.Color;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutionException;

import javax.swing.AbstractAction;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import gui.commons.frameutils.frame.arch.ToolIcons;
import gui.commons.frameutils.frame.arch.ToolStyle;
import gui.commons.imagestudio.DialogFit;
import net.miginfocom.swing.MigLayout;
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

	/** Two steps in one window, each as big as its content: which vault and its master password, then which entry */
	static final class Chooser extends JDialog {
		private static final long serialVersionUID = 1L;
		private static final int WIDTH = 440;
		private static final int LIST_HEIGHT = 272;

		final JComboBox<String> names = I18n.userContent(new JComboBox<String>());
		final JPasswordField master = new JPasswordField();
		final JLabel status = new JLabel();
		private final JProgressBar progress = new JProgressBar();
		final JButton unlock = ToolStyle.accent(new JButton(I18n.t("vault.unlock")), ToolStyle.GREEN);
		final JTextField search = new JTextField();
		final DefaultListModel<VaultEntry> model = new DefaultListModel<VaultEntry>();
		final JList<VaultEntry> list = new JList<VaultEntry>(model) {
			private static final long serialVersionUID = 1L;

			@Override
			protected void paintComponent(Graphics g) {
				super.paintComponent(g);
				if (model.isEmpty()) {
					JLabel empty = ToolStyle.mutedLabel(I18n.t("picker.empty"));
					empty.setHorizontalAlignment(SwingConstants.CENTER);
					empty.setSize(getSize());
					empty.paint(g);
				}
			}
		};
		final JButton insert = ToolStyle.accent(new JButton(I18n.t("password.insert")), ToolStyle.GREEN);
		private final transient List<File> vaults;
		private final Window owner;
		private transient Vault open;
		char[] chosen;

		Chooser(Window owner, List<File> vaults) {
			super(owner, I18n.t("vault.title"), Dialog.ModalityType.APPLICATION_MODAL);
			setName("VaultFrame");
			this.owner = owner;
			this.vaults = vaults;
			setDefaultCloseOperation(DISPOSE_ON_CLOSE);
			for (File file : vaults) {
				names.addItem(Vault.displayName(file));
			}
			ToolStyle.bindKey(this, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close", this::dispose);
			showStep(buildAsk(), unlock, master);
		}

		/** The window takes the size of the step */
		private void showStep(JPanel step, JButton main, JComponent focus) {
			setContentPane(step);
			DialogFit.apply(this, owner, WIDTH, 0);
			getRootPane().setDefaultButton(main);
			focus.requestFocusInWindow();
		}

		private static JPanel page(String title) {
			JPanel page = new JPanel(new MigLayout("wrap 1, insets 18 20 16 20, gapy 12, fill", "[grow,fill]"));
			JLabel heading = plain(new JLabel(title));
			heading.setFont(ToolStyle.font(4f, Font.BOLD));
			page.add(heading, "w 10:10");
			return page;
		}

		private JPanel footer(JButton main) {
			JButton cancel = new JButton(I18n.t("common.cancel"));
			cancel.addActionListener(e -> dispose());
			JPanel footer = new JPanel(new MigLayout("insets 0, gapx 8", "push[][]"));
			footer.add(cancel, "sizegroup b, wmin 96");
			footer.add(main, "sizegroup b, wmin 96");
			return footer;
		}

		private JPanel buildAsk() {
			master.putClientProperty("FlatLaf.style", "showRevealButton: true");
			names.addActionListener(e -> master.requestFocusInWindow());
			unlock.addActionListener(e -> unlock());
			progress.setIndeterminate(true);
			progress.setVisible(false);

			JPanel fields = ToolStyle.card(new MigLayout("wrap 1, insets 4 4 2 4, gapy 4", "[grow,fill]"));
			fields.add(ToolStyle.caption(I18n.t("picker.label")));
			fields.add(names, "wmin 0, hmin 30");
			fields.add(ToolStyle.caption(I18n.t("picker.master")), "gaptop 10");
			fields.add(master, "wmin 0, hmin 30");
			fields.add(progress, "gaptop 8, h 4!");

			JPanel page = page(I18n.t("picker.tooltip"));
			page.add(fields);
			page.add(status, "w 10:10, h " + 2 * status.getFontMetrics(ToolStyle.font(0f, Font.PLAIN)).getHeight() + "!"); // room for two lines: the window never jumps
			page.add(footer(unlock));
			say(null, false);
			return page;
		}

		private void say(String text, boolean error) {
			status.setFont(ToolStyle.font(0f, Font.PLAIN));
			status.setVerticalAlignment(SwingConstants.TOP);
			status.setForeground(error ? ToolStyle.errorText() : ToolStyle.muted());
			status.setText(text == null ? " " : "<html>" + text + "</html>");
			master.putClientProperty("JComponent.outline", error ? "error" : null);
		}

		private JPanel buildPick() {
			search.putClientProperty("JTextField.placeholderText", I18n.t("vault.search"));
			search.putClientProperty("JTextField.leadingIcon", ToolIcons.of(ToolIcons.Kind.SEARCH, 16));
			search.putClientProperty("JTextField.showClearButton", Boolean.TRUE);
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
			moveWith(KeyEvent.VK_UP, -1);
			moveWith(KeyEvent.VK_DOWN, 1);

			list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
			list.setCellRenderer(new EntryRenderer());
			list.setFixedCellWidth(1); // as wide as the window: a long title is cut, not scrolled
			list.addListSelectionListener(e -> insert.setEnabled(list.getSelectedValue() != null));
			list.addMouseListener(new MouseAdapter() {
				@Override
				public void mouseClicked(MouseEvent e) {
					if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
						insert();
					}
				}
			});
			insert.addActionListener(e -> insert());

			JPanel page = page(String.valueOf(names.getSelectedItem()));
			page.add(search, "hmin 32");
			page.add(new JScrollPane(list), "h " + LIST_HEIGHT + ":" + LIST_HEIGHT + ", hmin 80, grow, pushy");
			page.add(footer(insert));
			refresh();
			return page;
		}

		/** The arrows choose the entry while the user keeps typing in the search */
		private void moveWith(int key, int step) {
			search.getInputMap().put(KeyStroke.getKeyStroke(key, 0), "move" + step);
			search.getActionMap().put("move" + step, new AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(ActionEvent e) {
					if (!model.isEmpty()) {
						int index = Math.max(0, Math.min(model.size() - 1, list.getSelectedIndex() + step));
						list.setSelectedIndex(index);
						list.ensureIndexIsVisible(index);
					}
				}
			});
		}

		private void busy(boolean working) {
			unlock.setEnabled(!working);
			names.setEnabled(!working);
			master.setEnabled(!working);
			progress.setVisible(working);
		}

		void unlock() {
			if (!unlock.isEnabled()) {
				return;
			}
			if (master.getDocument().getLength() == 0) {
				master.requestFocusInWindow();
				return;
			}
			final File file = vaults.get(names.getSelectedIndex());
			final char[] typed = master.getPassword();
			master.setText("");
			say(I18n.t("vault.working"), false);
			busy(true);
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
					busy(false);
					say(null, false);
					try {
						Vault result = get();
						if (!isDisplayable()) {
							result.lock();
							return;
						}
						open = result;
						showStep(buildPick(), insert, search);
					} catch (ExecutionException e) {
						say(VaultFrame.reason(e.getCause()), true);
						master.requestFocusInWindow();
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
			insert.setEnabled(!model.isEmpty());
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
			master.setText("");
			if (open != null) {
				open.lock();
				open = null;
			}
			super.dispose();
		}
	}

	/** What the user wrote is shown as it is, never read as HTML */
	private static JLabel plain(JLabel label) {
		label.putClientProperty("html.disable", Boolean.TRUE);
		return I18n.userContent(label);
	}

	/** Title, and below it the user name (or the address) */
	private static final class EntryRenderer extends JPanel implements ListCellRenderer<VaultEntry> {
		private static final long serialVersionUID = 1L;
		private final JLabel title = plain(new JLabel());
		private final JLabel detail = plain(new JLabel());

		EntryRenderer() {
			super(new MigLayout("wrap 1, insets 6 12 6 12, gapy 1", "[grow,fill]"));
			title.setFont(ToolStyle.font(0f, Font.BOLD));
			detail.setFont(ToolStyle.font(-1f, Font.PLAIN));
			add(title, "wmin 0");
			add(detail, "wmin 0");
		}

		@Override
		public Component getListCellRendererComponent(JList<? extends VaultEntry> list, VaultEntry entry, int index, boolean selected, boolean focused) {
			String second = entry.username.isEmpty() ? entry.url : entry.username;
			title.setText(entry.title.isEmpty() ? " " : entry.title);
			detail.setText(second.isEmpty() ? " " : second);
			// always the active colors: the focus stays in the search, but this is what Enter takes
			Color marked = UIManager.getColor("List.selectionForeground");
			setBackground(selected ? UIManager.getColor("List.selectionBackground") : list.getBackground());
			title.setForeground(selected ? marked : list.getForeground());
			detail.setForeground(selected ? marked : ToolStyle.muted());
			return this;
		}
	}
}
