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
package screept.gui.panels.crypter;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Dialog;
import java.awt.event.KeyEvent;
import java.awt.Window;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.filechooser.FileNameExtensionFilter;

import gui.commons.dialogutils.NativeFileChooser;
import gui.commons.frameutils.frame.arch.ToolStyle;
import gui.commons.help.GuideAnchors;
import gui.commons.imagestudio.DialogFit;
import various.common.light.files.FileWorker;
import various.common.light.gui.GuiUtils;
import various.common.light.i18n.I18n;
import various.common.light.utility.SystemClipboardUtils;
import net.miginfocom.swing.MigLayout;
import screept.crypter.engine.CryptoException;
import screept.crypter.engine.Identity;
import screept.crypter.impl.manager.CryptoMode;
import screept.crypter.link.LinkBackup;

/**
 * Public keys of the Crypter: the user's own key pair (private key in a password protected file) and the people
 * files are sent to. Everything lives in one folder ({@link #folder()}), easy to back up.
 */
public final class KeysDialog {

	/** Folder override for tests. */
	public static final String FOLDER_PROPERTY = "screept.keysDir";
	private static final String MY_PUBLIC = "my.public";
	private static final String KEY = "key.";
	private static final String USE = "use.";

	private KeysDialog() {
	}

	// ---------------------------------------------------------------- store

	public static File folder() {
		String p = System.getProperty(FOLDER_PROPERTY);
		return p != null ? new File(p) : new File(System.getProperty("user.home"), "ScreepT_keys");
	}

	public static File identityFile() {
		return new File(folder(), "my_private_key.scptkey");
	}

	static Properties loadStore() {
		return loadStore(new File(folder(), "contacts.properties"));
	}

	private static Properties loadStore(File f) {
		try {
			return readStore(f);
		} catch (IOException e) {
			org.apache.log4j.Logger.getLogger(KeysDialog.class).error("Cannot read " + f, e);
			return new Properties(); // to be shown only: what writes the file uses readStore
		}
	}

	/** To be used before a change: a file that cannot be read is not an empty one, writing it again would lose the people in it */
	private static Properties readStore(File f) throws IOException {
		Properties p = new Properties();
		if (f.exists()) {
			try (InputStream in = new FileInputStream(f)) {
				p.load(in);
			} catch (IllegalArgumentException e) {
				throw new IOException(f.getName() + ": " + e.getMessage(), e);
			}
		}
		return p;
	}

	private static Properties readStore() throws IOException {
		return readStore(new File(folder(), "contacts.properties"));
	}

	static void saveStore(Properties p) throws IOException {
		File dir = folder();
		if (!dir.isDirectory() && !dir.mkdirs()) {
			throw new IOException("Cannot create " + dir);
		}
		File tmp = new File(dir, "contacts.properties.tmp");
		try (FileOutputStream out = new FileOutputStream(tmp)) {
			p.store(out, "ScreepT public keys (public, not secret)");
			FileWorker.sync(out, tmp);
		}
		java.nio.file.Files.move(tmp.toPath(), new File(dir, "contacts.properties").toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
	}

	/**
	 * Puts a backed up private key back in place: it must open with its password, a different key already there is kept
	 * with the date in its name, and the people saved next to the backup are added to the current ones.
	 */
	static void restore(File backupKey, char[] password) throws CryptoException, IOException {
		Identity identity = Identity.load(backupKey, password);
		String pub = identity.publicKeyText();
		identity.clear();
		File mine = identityFile();
		if (!folder().isDirectory() && !folder().mkdirs()) {
			throw new IOException("Cannot create " + folder());
		}
		File people = new File(backupKey.getAbsoluteFile().getParentFile(), LinkBackup.PEOPLE);
		readStore(); // what cannot be read stops here, before the key is touched
		readStore(people);
		File kept = null;
		boolean isNew = !mine.exists();
		try {
			if (!backupKey.getCanonicalFile().equals(mine.getCanonicalFile())) {
				byte[] content = java.nio.file.Files.readAllBytes(backupKey.toPath());
				if (mine.isFile() && !Arrays.equals(content, java.nio.file.Files.readAllBytes(mine.toPath()))) {
					kept = keepOldKey(mine);
				}
				various.common.light.files.FileWorker.copyAndReplace(backupKey, mine);
			}
			mergePeople(people, pub);
		} catch (IOException e) { // private and public key must stay a pair
			if (kept != null) {
				java.nio.file.Files.move(kept.toPath(), mine.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			} else if (isNew) {
				mine.delete();
			}
			throw e;
		}
	}

	/**
	 * Begins again from a backup of the chat (made on a PC or on a phone). The key and the chats that were here go in a folder with the date.
	 *
	 * @return the identity, open
	 * @throws CryptoException when the password is wrong
	 */
	public static Identity restoreBackup(File backup, char[] password) throws CryptoException, IOException {
		String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss_SSS").format(new Date());
		String keyName = identityFile().getName();
		final File staging = new File(folder(), "restore_" + stamp + ".tmp");
		Identity id;
		try (InputStream in = new java.io.BufferedInputStream(new FileInputStream(backup))) {
			id = LinkBackup.restore(in, password, staging, keyName, me -> LinkBackup.history(staging, me));
		}
		try {
			LinkBackup.install(staging, folder(), new File(folder(), "before_restore_" + stamp), keyName);
		} catch (IOException e) {
			id.clear();
			LinkBackup.delete(staging);
			throw e;
		}
		try {
			mergePeople(new File(staging, LinkBackup.PEOPLE), id.publicKeyText());
			LinkBackup.delete(staging);
		} catch (IOException e) {
			// key and chats are in place: this is no failed restore. The people of the Crypter stay in that folder
			org.apache.log4j.Logger.getLogger(KeysDialog.class).warn("Contacts of the backup not merged, left in " + staging, e);
		}
		return id;
	}

	/** Adds the people of a backup to the current ones */
	private static void mergePeople(File backup, String myPublic) throws IOException {
		Properties current = readStore();
		Properties saved = readStore(backup);
		for (String k : saved.stringPropertyNames()) {
			if ((k.startsWith(KEY) || k.startsWith(USE)) && current.getProperty(k) == null) {
				current.setProperty(k, saved.getProperty(k));
			}
		}
		current.setProperty(MY_PUBLIC, myPublic);
		saveStore(current);
	}

	private static File keepOldKey(File key) throws IOException {
		File kept = datedKeyFile();
		if (!key.renameTo(kept)) {
			throw new IOException("Cannot keep a copy of the old private key");
		}
		return kept;
	}

	private static File datedKeyFile() {
		return new File(folder(), "my_private_key_" + new SimpleDateFormat("yyyyMMdd_HHmmss_SSS").format(new Date()) + ".scptkey");
	}

	/**
	 * Adds the post-quantum half to keys made by an older version: the X25519 key stays, so what was sent before still
	 * opens. The private key file as it was is kept with the date in its name.
	 */
	static void addPostQuantum(char[] password) throws CryptoException, IOException {
		File mine = identityFile();
		Identity old = Identity.load(mine, password);
		Identity upgraded = null;
		try {
			if (!old.isPostQuantum()) {
				upgraded = old.upgraded();
				java.nio.file.Files.copy(mine.toPath(), datedKeyFile().toPath());
				upgraded.save(mine, password);
			}
			String pub = (upgraded != null ? upgraded : old).publicKeyText();
			Properties p = readStore();
			p.setProperty(MY_PUBLIC, pub);
			saveStore(p);
		} finally {
			old.clear();
			if (upgraded != null) {
				upgraded.clear();
			}
		}
	}

	/** name -> public key text, sorted. */
	static Map<String, String> contacts(Properties p) {
		Map<String, String> m = new TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER);
		for (String k : p.stringPropertyNames()) {
			if (k.startsWith(KEY)) {
				m.put(k.substring(KEY.length()), p.getProperty(k));
			}
		}
		return m;
	}

	/**
	 * Public keys to encrypt for: the user's own (so that the sender can open the file too) and the selected people.
	 * Null, after telling why, if the user has no keys yet.
	 */
	public static List<byte[]> recipients(Component parent) {
		Properties p = loadStore();
		String mine = p.getProperty(MY_PUBLIC);
		if (mine == null || !identityFile().isFile()) {
			JOptionPane.showMessageDialog(parent, "Create your keys first (Keys... > Create my keys).", "Public keys", JOptionPane.WARNING_MESSAGE);
			return null;
		}
		List<byte[]> out = new ArrayList<byte[]>();
		try {
			out.add(Identity.parsePublicKey(mine));
			for (Map.Entry<String, String> c : contacts(p).entrySet()) {
				if (Boolean.parseBoolean(p.getProperty(USE + c.getKey(), "false"))) {
					out.add(Identity.parsePublicKey(c.getValue()));
				}
			}
		} catch (CryptoException e) {
			JOptionPane.showMessageDialog(parent, I18n.fmt("A saved public key is damaged: {0}", I18n.tr(e.getMessage())), "Public keys", JOptionPane.ERROR_MESSAGE);
			return null;
		}
		return out;
	}

	public static int selectedCount() {
		Properties p = loadStore();
		int n = 0;
		for (String c : contacts(p).keySet()) {
			n += Boolean.parseBoolean(p.getProperty(USE + c, "false")) ? 1 : 0;
		}
		return n;
	}

	// ---------------------------------------------------------------- other Crypter helpers

	/** The Legacy modes are kept only to open old files. @return true if the operation must stop */
	public static boolean refuseLegacyEncryption(Component parent, CryptoMode mode) {
		if (mode != null && mode.profile == null) {
			JOptionPane.showMessageDialog(parent,
					"<html><body style='width:360px'>" + I18n.tr("The Legacy modes are kept only to <b>decrypt</b> old files: they have no tampering detection and use only 16 characters of the password.<br><br>To encrypt, choose a Secure mode (for example AES-256-GCM).") + "</body></html>",
					"Legacy mode", JOptionPane.WARNING_MESSAGE);
			return true;
		}
		return false;
	}

	/** Asks for the cover picture of the steganography output; null if cancelled. */
	public static File chooseCover(Component parent) {
		JFileChooser fc = new NativeFileChooser();
		fc.setDialogTitle("Picture to hide the encrypted data in (a colour photo)");
		fc.setFileFilter(new FileNameExtensionFilter("Pictures (png, jpg, bmp)", "png", "jpg", "jpeg", "bmp"));
		return fc.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION ? fc.getSelectedFile() : null; // cancelled by user
	}

	// ---------------------------------------------------------------- dialog

	public static void show(Component parent) {
		Window owner = parent == null || parent instanceof Window ? (Window) parent : SwingUtilities.getWindowAncestor(parent);
		new KeysWindow(owner, Dialog.ModalityType.DOCUMENT_MODAL).setVisible(true);
	}

	private static KeysWindow standalone;

	/** The same window opened from the menu: it does not block the main window, and there is only one. */
	public static void showStandalone(Component parent) {
		if (standalone == null || !standalone.isDisplayable()) {
			Window owner = parent == null || parent instanceof Window ? (Window) parent : SwingUtilities.getWindowAncestor(parent);
			standalone = new KeysWindow(owner, Dialog.ModalityType.MODELESS);
		}
		standalone.setVisible(true);
		standalone.toFront();
	}

	/** The window: three steps (my keys, people, how to use them) and how to keep the private key safe */
	static final class KeysWindow extends JDialog {
		private static final long serialVersionUID = 1L;

		KeysWindow(Window owner, Dialog.ModalityType modality) {
			super(owner, I18n.t("pubkeys.title"), modality);
			setDefaultCloseOperation(DISPOSE_ON_CLOSE);
			rebuild();
			ToolStyle.bindKey(this, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "closeKeys", this::dispose); // closed by user
		}

		private void rebuild() {
			JPanel root = new JPanel(new MigLayout("insets 16 18 14 18, gapy 6, wrap 1, hidemode 3", "[grow,fill,540:540:n]"));
			build(root, this, this::rebuild);
			setContentPane(root);
			pack(); // wraps the long texts, so that the fit below measures their real height
			DialogFit.apply(this, getOwner(), 0, root.getPreferredSize().height + 28); // it grows a little once shown
		}
	}

	private static void build(JPanel root, Component parent, Runnable refresh) {
		Properties p = loadStore();
		String mine = p.getProperty(MY_PUBLIC);
		boolean haveKeys = mine != null && identityFile().isFile();

		root.add(ToolStyle.header(I18n.t("pubkeys.title"), I18n.t("pubkeys.subtitle"), GuideAnchors.PUBLIC_KEYS), "gapbottom 4");

		root.add(ToolStyle.caption(I18n.t("pubkeys.step_mine")), "gaptop 6");
		ToolStyle.Badge badge = ToolStyle.badge();
		badge.setStatus(I18n.t(haveKeys ? "pubkeys.ready" : "pubkeys.missing"), null, haveKeys ? ToolStyle.GREEN : ToolStyle.ORANGE);
		JButton create = new JButton(I18n.t(haveKeys ? "pubkeys.replace" : "pubkeys.create"));
		create.addActionListener(e -> {
			if (createKeys(parent, haveKeys)) {
				refresh.run();
			}
		});
		JButton restore = new JButton(I18n.t("pubkeys.restore"));
		restore.addActionListener(e -> {
			if (askAndRestore(parent)) {
				refresh.run();
			}
		});
		JPanel state = new JPanel(new MigLayout("insets 0", "[]push[][]"));
		state.add(badge);
		state.add(restore);
		state.add(create);
		root.add(state);
		if (haveKeys) {
			root.add(hint(I18n.t("pubkeys.pub_hint")));
			JTextField pub = new JTextField(mine, 20); // a post-quantum key is 1600 characters long
			pub.setEditable(false);
			pub.setCaretPosition(0);
			JButton copy = ToolStyle.accent(new JButton(I18n.t("pubkeys.copy_pub")), ToolStyle.BLUE);
			copy.addActionListener(e -> {
				SystemClipboardUtils.setClipobardString(mine);
				copy.setText(I18n.t("help.copied"));
			});
			JPanel row = new JPanel(new MigLayout("insets 0", "[grow,fill][]"));
			row.add(pub, "wmin 0");
			row.add(copy);
			root.add(row);
			if (!isPostQuantum(mine)) {
				root.add(hint(I18n.t("pubkeys.pq_upgrade_hint")));
				JButton upgrade = new JButton(I18n.t("pubkeys.pq_upgrade"));
				upgrade.addActionListener(e -> {
					if (askAndAddPostQuantum(parent)) {
						refresh.run();
					}
				});
				root.add(upgrade, "growx 0");
			}
		} else {
			ToolStyle.accent(create, ToolStyle.GREEN);
		}

		JButton add = new JButton(I18n.t("pubkeys.add_person"));
		add.addActionListener(e -> {
			if (addContact(parent)) {
				refresh.run();
			}
		});
		JPanel people = new JPanel(new MigLayout("insets 0", "[]push[]"));
		people.add(ToolStyle.caption(I18n.t("pubkeys.step_people")));
		people.add(add);
		root.add(people, "gaptop 8");
		Map<String, String> contacts = contacts(p);
		root.add(hint(I18n.t(contacts.isEmpty() ? "pubkeys.nobody" : "pubkeys.people_hint")));
		JLabel opensFor = hint("");
		Runnable summary = () -> {
			Properties now = loadStore();
			StringBuilder names = new StringBuilder(I18n.t("pubkeys.you"));
			List<String> classic = new ArrayList<String>();
			if (mine != null && !isPostQuantum(now.getProperty(MY_PUBLIC, mine))) {
				classic.add(I18n.t("pubkeys.you"));
			}
			for (Map.Entry<String, String> c : contacts(now).entrySet()) {
				if (Boolean.parseBoolean(now.getProperty(USE + c.getKey(), "false"))) {
					String n = c.getKey().replace("&", "&amp;").replace("<", "&lt;");
					names.append(", ").append(n);
					if (!isPostQuantum(c.getValue())) {
						classic.add(n);
					}
				}
			}
			String quantum = classic.isEmpty() ? I18n.t("pubkeys.pq_on") : I18n.fmt("pubkeys.pq_off", String.join(", ", classic));
			opensFor.setText(hint("<b>" + I18n.t("pubkeys.opens_for") + "</b> " + names + "<br>" + quantum).getText());
		};
		for (Map.Entry<String, String> c : contacts.entrySet()) {
			final String name = c.getKey();
			JCheckBox use = new JCheckBox(name, Boolean.parseBoolean(p.getProperty(USE + name, "false")));
			use.setToolTipText(c.getValue().length() > 60 ? c.getValue().substring(0, 48) + "\u2026" : c.getValue());
			use.addActionListener(e -> {
				update(parent, s -> s.setProperty(USE + name, String.valueOf(use.isSelected())));
				summary.run();
			});
			JButton remove = new JButton(I18n.t("pubkeys.remove"));
			remove.addActionListener(e -> {
				if (JOptionPane.showConfirmDialog(parent, I18n.fmt("Remove {0}?", name), "Keys", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
					update(parent, s -> {
						s.remove(KEY + name);
						s.remove(USE + name);
					});
					refresh.run();
				}
			});
			JPanel row = new JPanel(new MigLayout("insets 0", "[grow,fill][]"));
			row.add(use);
			row.add(remove);
			root.add(row);
		}
		if (!contacts.isEmpty()) {
			summary.run();
			root.add(opensFor);
		}

		root.add(ToolStyle.caption(I18n.t("pubkeys.step_use")), "gaptop 8");
		root.add(hint(I18n.t("pubkeys.use_text")));

		root.add(backupBox(parent), "gaptop 10");
	}

	/** Amber box: how to keep the private key safe, and the folder to copy */
	private static JPanel backupBox(Component parent) {
		boolean dark = ToolStyle.isDark();
		Color back = dark ? new Color(0x4A3800) : new Color(0xFFF3C4);
		Color text = dark ? new Color(0xFFE08A) : new Color(0x5C4300);
		JPanel box = new JPanel(new MigLayout("insets 10 14 10 14, gapy 4, wrap 1", "[grow,fill]"));
		box.putClientProperty("screept.darkColors.exclude", Boolean.TRUE);
		box.setBackground(back);
		box.setBorder(BorderFactory.createLineBorder(new Color(0xFFB300), 2));
		JLabel title = new JLabel("\u26A0  " + I18n.t("pubkeys.backup_title"));
		title.setFont(ToolStyle.font(3f, Font.BOLD));
		title.setForeground(text);
		box.add(title);
		JLabel tips = new JLabel("<html><body style='width:390px'>" + I18n.t("pubkeys.backup_tips") + "</body></html>");
		tips.setForeground(text);
		box.add(tips);
		JLabel path = new JLabel(folder().getAbsolutePath());
		path.setFont(ToolStyle.mono(0f));
		path.setToolTipText(folder().getAbsolutePath());
		path.setForeground(text);
		JButton open = new JButton(I18n.t("pubkeys.open_folder"));
		open.addActionListener(e -> {
			File dir = folder();
			if (dir.isDirectory() || dir.mkdirs()) {
				GuiUtils.openInFileSystem(dir);
			} else {
				JOptionPane.showMessageDialog(parent, I18n.fmt("Cannot create {0}", dir), "Keys", JOptionPane.ERROR_MESSAGE);
			}
		});
		JPanel where = new JPanel(new MigLayout("insets 0", "[]push[]"));
		where.setOpaque(false);
		where.add(path, "wmin 0, w 0:300");
		where.add(open);
		box.add(where, "gaptop 4");
		return box;
	}

	private interface Change {
		void apply(Properties p);
	}

	private static void update(Component parent, Change c) {
		try {
			Properties p = readStore();
			c.apply(p);
			saveStore(p);
		} catch (IOException ex) {
			JOptionPane.showMessageDialog(parent, I18n.tr("Cannot save the keys:") + " " + I18n.tr(ex.getMessage()), "Keys", JOptionPane.ERROR_MESSAGE);
		}
	}

	/** Asks for a password and makes the key pair; also used by the chat when there is no key yet. */
	public static boolean createKeys(Component parent, boolean replacing) {
		if (replacing && JOptionPane.showConfirmDialog(parent,
				"<html><body style='width:340px'>" + I18n.tr("New keys replace the current ones. Files already sent to you need the old private key: it is kept in the same folder with the date in its name.") + "</body></html>",
				"Keys", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.OK_OPTION) {
			return false; // cancelled by user
		}
		NewKeyForm form = new NewKeyForm();
		char[] pa = null;
		try {
			do {
				if (JOptionPane.showConfirmDialog(parent, form, "Create my keys", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
					return false; // cancelled by user
				}
			} while (!form.accepted());
			pa = form.password();
			replaceKeys(pa);
			return true;
		} catch (CryptoException | IOException ex) {
			JOptionPane.showMessageDialog(parent, I18n.tr("Cannot create the keys:") + " " + I18n.tr(ex.getMessage()), "Keys", JOptionPane.ERROR_MESSAGE);
			return false;
		} finally {
			form.clear();
			if (pa != null) {
				Arrays.fill(pa, '\0');
			}
		}
	}

	/** The new private key is complete on the disk before the old one is moved aside, and the public one always belongs to it: all or nothing */
	static void replaceKeys(char[] password) throws CryptoException, IOException {
		File mine = identityFile(), fresh = new File(folder(), mine.getName() + ".new");
		Properties before = readStore();
		Identity identity = Identity.generate();
		try {
			identity.save(fresh, password);
			Properties now = new Properties();
			now.putAll(before);
			now.setProperty(MY_PUBLIC, identity.publicKeyText());
			File kept = null;
			if (mine.isFile()) {
				kept = datedKeyFile();
				java.nio.file.Files.copy(mine.toPath(), kept.toPath());
			}
			// the private key first: if ScreepT is killed between the two, both private keys are there with their names
			java.nio.file.Files.move(fresh.toPath(), mine.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			try {
				saveStore(now);
			} catch (IOException e) {
				if (kept != null) {
					java.nio.file.Files.move(kept.toPath(), mine.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
				} else {
					mine.delete();
				}
				throw e;
			}
		} finally {
			identity.clear();
			fresh.delete();
		}
	}

	private static boolean isPostQuantum(String publicKeyText) {
		return publicKeyText.startsWith("scpt2");
	}

	private static boolean askAndAddPostQuantum(Component parent) {
		JPasswordField field = new JPasswordField(24);
		various.common.light.gui.PasswordPicker.install(field);
		JPanel form = new JPanel(new MigLayout("insets 0, wrap 1", "[grow, fill]"));
		form.add(new JLabel(I18n.t("pubkeys.pq_password")));
		form.add(field);
		if (JOptionPane.showConfirmDialog(parent, form, I18n.t("pubkeys.pq_upgrade"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
			return false; // cancelled by user
		}
		char[] password = field.getPassword();
		try {
			addPostQuantum(password);
			JOptionPane.showMessageDialog(parent, "<html><body style='width:340px'>" + I18n.t("pubkeys.pq_done") + "</body></html>");
			return true;
		} catch (CryptoException | IOException ex) {
			JOptionPane.showMessageDialog(parent, I18n.fmt("pubkeys.pq_failed", I18n.tr(ex.getMessage())), I18n.t("pubkeys.pq_upgrade"), JOptionPane.ERROR_MESSAGE);
			return false;
		} finally {
			field.setText("");
			Arrays.fill(password, '\0');
		}
	}

	private static boolean addContact(Component parent) {
		JTextField name = new JTextField(20), key = new JTextField(40);
		JPanel form = new JPanel(new MigLayout("insets 0, wrap 2", "[][grow, fill]"));
		form.add(new JLabel("Name"));
		form.add(name);
		form.add(new JLabel("Public key"));
		form.add(key);
		while (true) {
			if (JOptionPane.showConfirmDialog(parent, form, "Add a person", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
				return false; // cancelled by user
			}
			String n = name.getText().trim();
			try {
				byte[] pub = Identity.parsePublicKey(key.getText());
				if (n.isEmpty()) {
					throw new CryptoException("Write a name");
				}
				String text = Identity.formatPublicKey(pub);
				update(parent, s -> {
					s.setProperty(KEY + n, text);
					s.setProperty(USE + n, "true");
				});
				return true;
			} catch (CryptoException ex) {
				JOptionPane.showMessageDialog(parent, ex.getMessage(), "Add a person", JOptionPane.WARNING_MESSAGE);
			}
		}
	}

	private static boolean askAndRestore(Component parent) {
		NativeFileChooser chooser = new NativeFileChooser();
		chooser.setDialogTitle(I18n.t("pubkeys.restore_choose"));
		if (chooser.showDialog(parent, I18n.t("pubkeys.restore")) != JFileChooser.APPROVE_OPTION) {
			return false; // cancelled by user
		}
		JPasswordField field = new JPasswordField(24);
		various.common.light.gui.PasswordPicker.install(field);
		if (JOptionPane.showConfirmDialog(parent, new Object[] { I18n.t("pubkeys.restore_password"), field }, I18n.t("pubkeys.restore"),
				JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
			return false; // cancelled by user
		}
		char[] password = field.getPassword();
		try {
			restore(chooser.getSelectedFile(), password);
			JOptionPane.showMessageDialog(parent, I18n.t("pubkeys.restore_done"));
			return true;
		} catch (CryptoException | IOException ex) {
			JOptionPane.showMessageDialog(parent, I18n.t("pubkeys.restore_failed") + " " + I18n.tr(ex.getMessage()), I18n.t("pubkeys.restore"), JOptionPane.ERROR_MESSAGE);
			return false;
		} finally {
			Arrays.fill(password, '\0');
			field.setText("");
		}
	}

	private static JLabel hint(String text) {
		JLabel l = new JLabel("<html><body style='width:390px'>" + text + "</body></html>");
		l.setForeground(ToolStyle.muted());
		return l;
	}
}
