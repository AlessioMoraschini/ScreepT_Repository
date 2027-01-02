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

import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.event.AWTEventListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import gui.commons.dialogutils.NativeFileChooser;
import gui.commons.imagestudio.DialogFit;
import gui.commons.utils.PasswordStrength;
import resources.GeneralConfig;
import screept.crypter.engine.CryptoException;
import various.common.light.i18n.I18n;

/**
 * The password vault: a library of encrypted vaults on the left of the lock, logins, notes and key images behind it. It
 * locks itself when left alone and takes copied passwords off the clipboard after a while.
 */
public class VaultFrame extends JFrame {

	private static final long serialVersionUID = 1L;
	static final int AUTO_LOCK_MILLIS = 5 * 60 * 1000;
	static final int CLIPBOARD_MILLIS = 30 * 1000;
	static final int MIN_MASTER_LENGTH = 10;

	private static VaultFrame instance;

	private final CardLayout cards = new CardLayout();
	private final JPanel root = new JPanel(cards);
	private final DefaultListModel<File> vaultModel = new DefaultListModel<File>();
	private final JList<File> vaultList = new JList<File>(vaultModel);
	private final JPanel libraryCards = new JPanel(new CardLayout());
	private final JButton unlock = button("vault.unlock", this::unlockSelected);
	private final DefaultListModel<VaultEntry> entryModel = new DefaultListModel<VaultEntry>();
	final JList<VaultEntry> entryList = new JList<VaultEntry>(entryModel);
	final JTextField search = new JTextField();
	final JTextField title = new JTextField();
	final JTextField username = new JTextField();
	final JPasswordField password = new JPasswordField();
	final JTextField url = new JTextField();
	final JTextArea notes = new JTextArea(6, 20);
	private final JLabel preview = new JLabel();
	private final JLabel status = new JLabel(" ");
	private final JPanel form = new JPanel(new GridBagLayout());
	private final JPanel loginRows = new JPanel(new GridBagLayout());
	private final JPanel imageRows = new JPanel(new BorderLayout(0, 6));
	private final Timer autoLock = new Timer(AUTO_LOCK_MILLIS, e -> lockAlone());
	private final transient AWTEventListener activity = this::onActivity;

	transient Vault vault;
	transient VaultEntry editing;
	/** What the fields showed when the entry was opened or saved */
	private String shown = "";

	/** One window for the whole application */
	public static void open(Component owner) {
		if (instance == null || !instance.isDisplayable()) {
			instance = new VaultFrame();
			Window window = owner == null ? null : owner instanceof Window ? (Window) owner : SwingUtilities.getWindowAncestor(owner);
			DialogFit.apply(instance, window, 980, 620);
		}
		instance.setVisible(true);
		instance.toFront();
	}

	VaultFrame() {
		super(I18n.t("vault.title"));
		setName("VaultFrame");
		setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				leaveEntry(VaultFrame.this::dispose);
			}
		});
		root.add(buildLibrary(), "library");
		root.add(buildVault(), "vault");
		setContentPane(root);
		autoLock.setRepeats(false);
		Toolkit.getDefaultToolkit().addAWTEventListener(activity, AWTEvent.KEY_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK);
		refreshLibrary();
	}

	private void onActivity(AWTEvent event) {
		if (vault != null && event.getSource() instanceof Component) {
			Component source = (Component) event.getSource();
			Window window = source instanceof Window ? (Window) source : SwingUtilities.getWindowAncestor(source);
			if (window == this || (window != null && window.getOwner() == this)) {
				autoLock.restart();
			}
		}
	}

	private static JButton button(String id, Runnable action) {
		JButton b = new JButton(I18n.t(id));
		b.setName(id);
		b.addActionListener(e -> action.run());
		return b;
	}

	private JComponent buildLibrary() {
		JPanel panel = new JPanel(new BorderLayout(0, 10));
		panel.setBorder(BorderFactory.createEmptyBorder(18, 22, 16, 22));
		JLabel head = new JLabel(I18n.t("vault.library"));
		head.setFont(head.getFont().deriveFont(Font.BOLD, 18f));
		panel.add(head, BorderLayout.NORTH);
		vaultList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		vaultList.setFixedCellHeight(34);
		I18n.userContent(vaultList);
		vaultList.setCellRenderer(new javax.swing.DefaultListCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getListCellRendererComponent(JList<?> l, Object value, int index, boolean sel, boolean focus) {
				return super.getListCellRendererComponent(l, "🔒  " + Vault.displayName((File) value), index, sel, focus);
			}
		});
		vaultList.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() == 2) {
					unlockSelected();
				}
			}
		});
		vaultList.addListSelectionListener(e -> unlock.setEnabled(vaultList.getSelectedValue() != null));
		libraryCards.add(new JScrollPane(vaultList), "list");
		JLabel none = new JLabel(I18n.t("vault.none_yet"), JLabel.CENTER);
		libraryCards.add(none, "none");
		panel.add(libraryCards, BorderLayout.CENTER);
		JPanel south = new JPanel(new BorderLayout(0, 6));
		JLabel where = new JLabel(I18n.fmt("vault.stored_in", Vault.libraryDir().getAbsolutePath()));
		where.setEnabled(false);
		south.add(where, BorderLayout.NORTH);
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
		buttons.add(button("vault.new", this::createVault));
		buttons.add(button("vault.open_file", this::openOtherFile));
		unlock.setEnabled(false);
		buttons.add(unlock);
		south.add(buttons, BorderLayout.SOUTH);
		panel.add(south, BorderLayout.SOUTH);
		return panel;
	}

	private JComponent buildVault() {
		JPanel left = new JPanel(new BorderLayout(0, 6));
		search.setToolTipText(I18n.t("vault.search"));
		search.putClientProperty("JTextField.placeholderText", I18n.t("vault.search"));
		search.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				refreshEntries();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				refreshEntries();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				refreshEntries();
			}
		});
		left.add(search, BorderLayout.NORTH);
		entryList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		entryList.setFixedCellHeight(28);
		I18n.userContent(entryList);
		((javax.swing.JComponent) entryList.getCellRenderer()).putClientProperty("html.disable", Boolean.TRUE); // titles can come from an imported file
		entryList.addListSelectionListener(e -> {
			VaultEntry chosen = entryList.getSelectedValue();
			if (!e.getValueIsAdjusting() && chosen != null && chosen != editing) {
				leaveEntry(() -> edit(chosen));
			}
		});
		left.add(new JScrollPane(entryList), BorderLayout.CENTER);
		JButton add = new JButton(I18n.t("vault.add"));
		JPopupMenu menu = new JPopupMenu();
		menu.add(item("vault.add_login", () -> leaveEntry(() -> edit(VaultEntry.of(VaultEntry.Type.LOGIN, "")))));
		menu.add(item("vault.add_note", () -> leaveEntry(() -> edit(VaultEntry.of(VaultEntry.Type.NOTE, "")))));
		menu.add(item("vault.add_key_image", () -> leaveEntry(this::addKeyImage)));
		add.addActionListener(e -> menu.show(add, 0, add.getHeight()));
		left.add(add, BorderLayout.SOUTH);

		buildForm();
		JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, true, left, new JScrollPane(form));
		split.setDividerLocation(280);

		JPanel top = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
		JButton more = new JButton(I18n.t("vault.more"));
		JPopupMenu actions = new JPopupMenu();
		actions.add(item("vault.export_encrypted", () -> leaveEntry(this::exportEncrypted)));
		actions.add(item("vault.export_decrypted", () -> leaveEntry(this::exportDecrypted)));
		actions.addSeparator();
		actions.add(item("vault.import_encrypted", () -> leaveEntry(this::importEncrypted)));
		actions.add(item("vault.import_decrypted", () -> leaveEntry(this::importDecrypted)));
		actions.addSeparator();
		actions.add(item("vault.change_master", this::changeMaster));
		more.addActionListener(e -> actions.show(more, 0, more.getHeight()));
		top.add(more);
		top.add(button("vault.lock", () -> leaveEntry(this::lock)));

		JPanel panel = new JPanel(new BorderLayout(0, 4));
		panel.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
		panel.add(top, BorderLayout.NORTH);
		panel.add(split, BorderLayout.CENTER);
		panel.add(status, BorderLayout.SOUTH);
		return panel;
	}

	private static JMenuItem item(String id, Runnable action) {
		JMenuItem item = new JMenuItem(I18n.t(id));
		item.addActionListener(e -> action.run());
		return item;
	}

	private void buildForm() {
		form.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
		int y = 0;
		y = row(form, y, "vault.field_title", title);

		int ly = 0;
		ly = row(loginRows, ly, "vault.field_username", withButtons(username, button("vault.copy", () -> copy(username.getText()))));
		char mask = password.getEchoChar();
		JButton show = new JButton(I18n.t("vault.show"));
		show.addActionListener(e -> password.setEchoChar(password.getEchoChar() == 0 ? mask : (char) 0));
		ly = row(loginRows, ly, "vault.field_password", withButtons(password, show,
				button("vault.copy", () -> copy(new String(password.getPassword()))),
				button("vault.generate", () -> gui.commons.frameutils.frame.GeneratePasswordFrame.openForInsert(this, null, password::setText))));
		row(loginRows, ly, "vault.field_url", url);
		span(form, y++, loginRows);

		preview.setHorizontalAlignment(JLabel.CENTER);
		preview.setPreferredSize(new Dimension(260, 200));
		imageRows.add(preview, BorderLayout.CENTER);
		JPanel imageButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		imageButtons.add(button("vault.save_image", this::saveImage));
		imageRows.add(imageButtons, BorderLayout.SOUTH);
		span(form, y++, imageRows);

		notes.setLineWrap(true);
		notes.setWrapStyleWord(true);
		y = row(form, y, "vault.field_notes", new JScrollPane(notes));
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 6));
		buttons.add(button("vault.delete", this::deleteEntry));
		buttons.add(button("vault.save", this::saveEntry));
		span(form, y++, buttons);
		GridBagConstraints filler = new GridBagConstraints();
		filler.gridy = y;
		filler.weighty = 1;
		form.add(new JLabel(), filler);
	}

	private static JComponent withButtons(JComponent field, JButton... buttons) {
		JPanel panel = new JPanel(new BorderLayout(6, 0));
		panel.add(field, BorderLayout.CENTER);
		JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 3, 0));
		for (JButton b : buttons) {
			right.add(b);
		}
		panel.add(right, BorderLayout.EAST);
		return panel;
	}

	private static int row(JPanel panel, int y, String labelId, JComponent field) {
		GridBagConstraints c = new GridBagConstraints();
		c.gridx = 0;
		c.gridy = y;
		c.anchor = GridBagConstraints.WEST;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.weightx = 1;
		c.insets = new Insets(8, 0, 2, 0);
		panel.add(new JLabel(I18n.t(labelId)), c);
		c.gridy = y + 1;
		c.insets = new Insets(0, 0, 0, 0);
		panel.add(field, c);
		return y + 2;
	}

	private static void span(JPanel panel, int y, JComponent content) {
		GridBagConstraints c = new GridBagConstraints();
		c.gridx = 0;
		c.gridy = y;
		c.weightx = 1;
		c.fill = GridBagConstraints.HORIZONTAL;
		panel.add(content, c);
	}

	private void copy(String value) {
		if (value.isEmpty()) {
			return;
		}
		Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(value), null);
		status.setText(I18n.fmt("vault.copied", CLIPBOARD_MILLIS / 1000));
		Timer clear = new Timer(CLIPBOARD_MILLIS, e -> {
			try {
				java.awt.datatransfer.Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
				if (value.equals(clipboard.getData(DataFlavor.stringFlavor))) {
					clipboard.setContents(new StringSelection(""), null);
				}
			} catch (Exception notText) {
				// something else was copied meanwhile
			}
		});
		clear.setRepeats(false);
		clear.start();
	}

	// ------------------------------------------------------------------ library, lock and unlock

	void refreshLibrary() {
		vaultModel.clear();
		for (File file : Vault.library(Vault.libraryDir())) {
			vaultModel.addElement(file);
		}
		if (!vaultModel.isEmpty()) {
			vaultList.setSelectedIndex(0);
		}
		((CardLayout) libraryCards.getLayout()).show(libraryCards, vaultModel.isEmpty() ? "none" : "list");
	}

	private char[] askPassword(String message) {
		JPasswordField field = new JPasswordField(22);
		int answer = JOptionPane.showConfirmDialog(this, new Object[] { message, field }, I18n.t("vault.title"),
				JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
		return answer == JOptionPane.OK_OPTION ? field.getPassword() : null;
	}

	/** Two fields that must agree, with the strength of what is typed; null if the user gave up */
	private char[] askNewMaster() {
		JPasswordField first = new JPasswordField(22);
		JPasswordField second = new JPasswordField(22);
		while (true) {
			int answer = JOptionPane.showConfirmDialog(this,
					new Object[] { I18n.t("vault.no_recovery"), I18n.fmt("vault.new_master", MIN_MASTER_LENGTH), first,
							I18n.t("vault.repeat_master"), second },
					I18n.t("vault.title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
			if (answer != JOptionPane.OK_OPTION) {
				return null; // cancelled by user
			}
			char[] a = first.getPassword(), b = second.getPassword();
			String problem = masterProblem(a, b);
			Arrays.fill(b, '\0');
			if (problem == null) {
				return a;
			}
			Arrays.fill(a, '\0');
			JOptionPane.showMessageDialog(this, I18n.t(problem), I18n.t("vault.title"), JOptionPane.WARNING_MESSAGE);
		}
	}

	/** @return the id of the message that says what is wrong, null if the password can be a master password */
	static String masterProblem(char[] first, char[] second) {
		if (first.length < MIN_MASTER_LENGTH || PasswordStrength.analyze(new String(first)).getBits() < 50) {
			return "vault.master_weak";
		}
		return Arrays.equals(first, second) ? null : "vault.master_mismatch";
	}

	private void createVault() {
		String name = JOptionPane.showInputDialog(this, I18n.t("vault.name"), I18n.t("vault.new"), JOptionPane.PLAIN_MESSAGE);
		if (name == null || name.trim().isEmpty()) {
			return; // cancelled by user
		}
		File file = new File(Vault.libraryDir(), name.trim().replaceAll("[\\\\/:*?\"<>|]", "_") + Vault.EXTENSION);
		char[] master = askNewMaster();
		if (master == null) {
			return;
		}
		work(() -> {
			try {
				return Vault.create(file, master);
			} finally {
				Arrays.fill(master, '\0');
			}
		}, this::show);
	}

	private void openOtherFile() {
		File file = choose(false, null);
		if (file != null) {
			unlock(file);
		}
	}

	private void unlockSelected() {
		if (vaultList.getSelectedValue() != null) {
			unlock(vaultList.getSelectedValue());
		}
	}

	private void unlock(File file) {
		char[] master = askPassword(I18n.fmt("vault.master_for", Vault.displayName(file)));
		if (master == null) {
			return; // cancelled by user
		}
		work(() -> {
			try {
				return Vault.open(file, master);
			} finally {
				Arrays.fill(master, '\0');
			}
		}, this::show);
	}

	void show(Vault opened) {
		vault = opened;
		setTitle(opened.name() + " - " + I18n.t("vault.title"));
		search.setText("");
		refreshEntries();
		edit(null);
		cards.show(root, "vault");
		autoLock.restart();
	}

	/** The entry on screen has something typed, or a picture added, that is not in the vault yet */
	boolean unsaved() {
		return vault != null && editing != null && (!shown.equals(typed()) || (editing.file.length > 0 && !vault.contains(editing.id)));
	}

	private String typed() {
		return String.join("\0", title.getText(), username.getText(), new String(password.getPassword()), url.getText(), notes.getText());
	}

	/** Before the entry on screen goes away: what was typed is saved or dropped by the user's choice, never silently */
	void leaveEntry(Runnable next) {
		if (!unsaved()) {
			next.run();
			return;
		}
		int answer = askUnsaved();
		if (vault == null) {
			return; // it locked itself while the question was open
		}
		if (answer == JOptionPane.YES_OPTION) {
			saveEntry(next);
		} else if (answer == JOptionPane.NO_OPTION) {
			edit(null);
			next.run();
		} else if (vault.contains(editing.id)) {
			entryList.setSelectedValue(editing, true);
		} else {
			entryList.clearSelection();
		}
	}

	/** Tests answer in its place */
	int askUnsaved() {
		return JOptionPane.showConfirmDialog(this, I18n.fmt("vault.unsaved_question", title.getText().trim()), I18n.t("vault.title"), JOptionPane.YES_NO_CANCEL_OPTION);
	}

	/** Before ScreepT closes. @return false when the user prefers to stay */
	public static boolean confirmUnsavedEntry() {
		if (instance == null || !instance.isDisplayable() || !instance.unsaved()) {
			return true;
		}
		instance.toFront();
		int answer = instance.askUnsaved();
		if (answer != JOptionPane.YES_OPTION || !instance.unsaved()) { // it can lock itself while the question is open
			return answer == JOptionPane.YES_OPTION || answer == JOptionPane.NO_OPTION;
		}
		boolean saved = instance.saveDraft(false);
		instance.tellIfLeft(instance.vault);
		return saved;
	}

	/** Nobody is there to answer: what was typed is kept in an entry of its own, the saved one is not touched */
	void lockAlone() {
		if (unsaved() && !saveDraft(true)) {
			autoLock.restart(); // not written (disk full?): locking now would lose it
			return;
		}
		Vault locked = vault;
		lock();
		tellIfLeft(locked);
	}

	private void tellIfLeft(Vault saved) {
		File left = saved == null ? null : saved.takeLeft();
		if (left != null) {
			tellSavedApart(I18n.fmt("vault.saved_apart", Vault.displayName(left), saved.name()));
		}
	}

	/** Tests listen in its place */
	void tellSavedApart(String message) {
		JOptionPane.showMessageDialog(this, "<html><body style='width:340px'>" + message + "</body></html>", I18n.t("vault.title"), JOptionPane.WARNING_MESSAGE);
	}

	private boolean saveDraft(boolean apart) {
		VaultEntry entry = editing;
		if (apart && vault.contains(editing.id)) {
			entry = VaultEntry.of(editing.type, "");
			entry.fileName = editing.fileName;
			entry.file = editing.file.clone();
		}
		fill(entry);
		if (apart || entry.title.isEmpty()) {
			entry.title = I18n.fmt("vault.draft", entry.title).trim();
		}
		vault.put(entry);
		try {
			vault.save();
			return true;
		} catch (IOException | CryptoException | RuntimeException e) {
			if (entry != editing) {
				vault.remove(entry.id);
			}
			status.setText(String.valueOf(e.getMessage()));
			return false;
		}
	}

	private void fill(VaultEntry e) {
		e.title = title.getText().trim();
		e.username = username.getText();
		e.password = new String(password.getPassword());
		e.url = url.getText();
		e.notes = notes.getText();
	}

	void lock() {
		if (vault == null) {
			return;
		}
		// dialogs of the vault show secrets too
		for (Window owned : getOwnedWindows()) {
			owned.dispose();
		}
		vault.lock();
		vault = null;
		autoLock.stop();
		edit(null);
		search.setText("");
		entryModel.clear();
		status.setText(" ");
		setTitle(I18n.t("vault.title"));
		refreshLibrary();
		cards.show(root, "library");
	}

	@Override
	public void dispose() {
		lock();
		Toolkit.getDefaultToolkit().removeAWTEventListener(activity);
		autoLock.stop();
		super.dispose();
	}

	// ------------------------------------------------------------------ entries

	void refreshEntries() {
		entryModel.clear();
		if (vault == null) {
			return;
		}
		for (VaultEntry entry : vault.entries()) {
			if (entry.matches(search.getText())) {
				entryModel.addElement(entry);
			}
		}
	}

	void edit(VaultEntry entry) {
		editing = entry;
		form.setVisible(entry != null);
		VaultEntry e = entry == null ? new VaultEntry() : entry;
		title.setText(e.title);
		username.setText(e.username);
		password.setText(e.password);
		url.setText(e.url);
		notes.setText(e.notes);
		notes.setCaretPosition(0);
		loginRows.setVisible(e.type == VaultEntry.Type.LOGIN);
		imageRows.setVisible(e.type == VaultEntry.Type.KEY_IMAGE);
		preview.setIcon(null);
		if (e.type == VaultEntry.Type.KEY_IMAGE && e.file.length > 0) {
			try {
				Image image = ImageIO.read(new ByteArrayInputStream(e.file));
				if (image != null) {
					int w = image.getWidth(null), h = image.getHeight(null);
					double scale = Math.min(1, Math.min(260d / w, 200d / h));
					preview.setIcon(new ImageIcon(image.getScaledInstance((int) Math.max(1, w * scale), (int) Math.max(1, h * scale), Image.SCALE_SMOOTH)));
				}
			} catch (Exception unreadable) {
				// no preview
			}
			preview.setText(preview.getIcon() == null ? e.fileName : null);
		}
		shown = entry == null ? "" : typed();
	}

	void saveEntry() {
		saveEntry(() -> {});
	}

	private void saveEntry(Runnable then) {
		if (vault == null || editing == null) {
			return;
		}
		if (title.getText().trim().isEmpty()) {
			JOptionPane.showMessageDialog(this, I18n.t("vault.title_required"), I18n.t("vault.title"), JOptionPane.WARNING_MESSAGE);
			return;
		}
		fill(editing);
		Vault target = vault;
		target.put(editing);
		persist(target, then);
	}

	private void deleteEntry() {
		if (vault == null || editing == null || JOptionPane.showConfirmDialog(this, I18n.fmt("vault.delete_question", editing.title),
				I18n.t("vault.title"), JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
			return;
		}
		Vault target = vault;
		target.remove(editing.id);
		persist(target, () -> {});
	}

	private void persist(Vault target, Runnable then) {
		work(() -> {
			target.save();
			return target;
		}, saved -> {
			if (saved == vault) {
				refreshEntries();
				edit(null);
				status.setText(I18n.t("vault.saved"));
				then.run();
			}
		});
	}

	private void addKeyImage() {
		File keyImages = new File("IMG", "KEY_DICTIONARY");
		File file = choose(false, keyImages.isDirectory() ? keyImages : null);
		if (file == null || vault == null) {
			return;
		}
		try {
			VaultEntry entry = VaultEntry.of(VaultEntry.Type.KEY_IMAGE, file.getName().replaceFirst("\\.[^.]+$", ""));
			entry.fileName = file.getName();
			entry.file = Files.readAllBytes(file.toPath());
			edit(entry);
		} catch (Exception e) {
			failed(e);
		}
	}

	private void saveImage() {
		if (editing == null || editing.file.length == 0 || JOptionPane.showConfirmDialog(this, I18n.t("vault.clear_file_warning"),
				I18n.t("vault.title"), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
			return;
		}
		File target = choose(true, new File(editing.fileName));
		if (target != null) {
			try {
				various.common.light.files.FileWorker.saveSafely(target, out -> out.write(editing.file));
			} catch (Exception e) {
				failed(e);
			}
		}
	}

	// ------------------------------------------------------------------ export, import, master

	private File choose(boolean save, File suggestion) {
		NativeFileChooser chooser = new NativeFileChooser();
		chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
		if (suggestion != null) {
			if (suggestion.isDirectory()) {
				chooser.setCurrentDirectory(suggestion);
			} else {
				chooser.setSelectedFile(suggestion);
			}
		}
		int answer = save ? chooser.showSaveDialog(this) : chooser.showOpenDialog(this);
		File chosen = answer == JFileChooser.APPROVE_OPTION ? chooser.getSelectedFile() : null;
		if (save && chosen != null && chosen.exists() && JOptionPane.showConfirmDialog(this, I18n.fmt("media.export_overwrite", chosen.getName()),
				I18n.t("vault.title"), JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
			return null;
		}
		return chosen;
	}

	private void exportEncrypted() {
		Vault source = vault;
		File target = choose(true, new File(source.name() + Vault.EXTENSION));
		if (target != null) {
			work(() -> {
				source.exportEncrypted(target);
				return source;
			}, done -> status.setText(I18n.fmt("vault.exported", target.getName())));
		}
	}

	private void exportDecrypted() {
		Vault source = vault;
		char[] again = askPassword(I18n.t("vault.export_decrypted_warning"));
		if (again == null) {
			return; // cancelled by user
		}
		boolean right = source.isMaster(again);
		Arrays.fill(again, '\0');
		if (!right) {
			JOptionPane.showMessageDialog(this, I18n.t("vault.wrong_password"), I18n.t("vault.title"), JOptionPane.ERROR_MESSAGE);
			return;
		}
		File target = choose(true, new File(source.name() + ".csv"));
		if (target != null) {
			work(() -> {
				source.exportDecrypted(target);
				return source;
			}, done -> status.setText(I18n.fmt("vault.exported", target.getName())));
		}
	}

	private void importEncrypted() {
		Vault target = vault;
		File source = choose(false, null);
		if (source == null) {
			return;
		}
		char[] master = askPassword(I18n.fmt("vault.master_for", Vault.displayName(source)));
		if (master == null) {
			return; // cancelled by user
		}
		work(() -> {
			try {
				return target.importEncrypted(source, master);
			} finally {
				Arrays.fill(master, '\0');
			}
		}, this::imported);
	}

	private void importDecrypted() {
		Vault target = vault;
		File source = choose(false, null);
		if (source != null) {
			work(() -> target.importDecrypted(source), this::imported);
		}
	}

	private void imported(int count) {
		refreshEntries();
		edit(null);
		status.setText(I18n.fmt("vault.imported", count));
	}

	private void changeMaster() {
		Vault target = vault;
		char[] master = askNewMaster();
		if (master != null) {
			work(() -> {
				try {
					target.changeMaster(master);
					return target;
				} finally {
					Arrays.fill(master, '\0');
				}
			}, done -> status.setText(I18n.t("vault.saved")));
		}
	}

	/** Key derivation takes a moment on purpose: off the screen thread, with the window locked meanwhile */
	private <T> void work(Callable<T> job, Consumer<T> then) {
		Vault used = vault;
		setEnabled(false);
		status.setText(I18n.t("vault.working"));
		new SwingWorker<T, Void>() {
			@Override
			protected T doInBackground() throws Exception {
				return job.call();
			}

			@Override
			protected void done() {
				setEnabled(true);
				status.setText(" ");
				try {
					then.accept(get());
					tellIfLeft(used);
				} catch (ExecutionException e) {
					failed(e.getCause());
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
				toFront();
			}
		}.execute();
	}

	private void failed(Throwable e) {
		JOptionPane.showMessageDialog(this, reason(e), I18n.t("vault.title"), JOptionPane.ERROR_MESSAGE);
	}

	/** A file in use or not reachable is not a wrong password: who reads that thinks the vault is lost */
	static String reason(Throwable e) {
		return e instanceof CryptoException ? I18n.t("vault.wrong_password") : e.getMessage() == null ? e.toString() : e.getMessage();
	}
}
