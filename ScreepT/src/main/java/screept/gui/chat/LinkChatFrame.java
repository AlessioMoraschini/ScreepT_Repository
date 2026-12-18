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
package screept.gui.chat;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.net.BindException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

import gui.commons.imagestudio.DialogFit;
import net.miginfocom.swing.MigLayout;
import screept.crypter.engine.CryptoException;
import screept.crypter.engine.Identity;
import screept.crypter.link.LinkContact;
import screept.crypter.link.LinkInvite;
import screept.crypter.link.LinkSessionManager;
import screept.gui.panels.crypter.KeysDialog;
import various.common.light.i18n.I18n;

/**
 * Secure chat (SCPT-Link): one window, opened from the Various menu. Contacts on the left, the conversation on the right.
 * Everything that is not the screen (connections, keys, rules) lives in {@link LinkSessionManager}. The conversation is
 * kept in memory only. It is drawn as plain text with a few styles, never as HTML.
 */
public final class LinkChatFrame extends JFrame implements LinkSessionManager.Events {

	private static final long serialVersionUID = 1L;
	private static final int MAX_TEXT_CHARS = 20000;
	private static final Color GREEN = new Color(0x3cb371);
	private static final Color ORANGE = new Color(0xe8a33d);
	private static final Color GREY = new Color(0x888888);

	/** One line of the conversation. */
	private static final class Line {
		final boolean mine;
		final String text;
		final long time;

		Line(boolean mine, String text, long time) {
			this.mine = mine;
			this.text = text;
			this.time = time;
		}
	}

	private static LinkChatFrame instance;

	private final CardLayout cards = new CardLayout();
	private final JPanel root = new JPanel(cards);
	private final JPasswordField password = new JPasswordField(24);
	private final JLabel unlockMessage = new JLabel(" ");
	private final DefaultListModel<LinkContact> model = new DefaultListModel<LinkContact>();
	private final JList<LinkContact> list = new JList<LinkContact>(model);
	private final JTextPane conversation = new JTextPane();
	private final JTextArea input = new JTextArea(3, 20);
	private final JLabel header = new JLabel(" ");
	private final JLabel status = new JLabel(" ");
	private final JButton connect = new JButton(I18n.t("chat.connect"));
	private final JButton safety = new JButton(I18n.t("chat.safety"));
	private final JButton details = new JButton(I18n.t("chat.details"));
	private final JButton send = new JButton(I18n.t("chat.send"));
	private final Map<String, List<Line>> history = new HashMap<String, List<Line>>();
	private final Map<String, Integer> unread = new HashMap<String, Integer>();
	private final ExecutorService sender = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "SCPT-Link sender");
		t.setDaemon(true);
		return t;
	});
	private Identity identity;
	private LinkSessionManager manager;
	private String lastAddress = "";
	private final JLabel keyInfo = new JLabel(" ");
	private JComponent[] keyMissingParts = new JComponent[0];
	private JComponent[] keyPresentParts = new JComponent[0];
	/** Asks whether to accept somebody who used an invite; replaced by the tests, which never show a dialog. */
	private java.util.function.Function<LinkSessionManager.ContactRequest, String> requestPrompt = this::askRequest;

	/** One window for the whole application */
	public static void open(Component owner) {
		if (instance == null || !instance.isDisplayable()) {
			instance = new LinkChatFrame();
			Window window = owner == null ? null : owner instanceof Window ? (Window) owner : SwingUtilities.getWindowAncestor(owner);
			DialogFit.apply(instance, window, 900, 600);
		}
		instance.setVisible(true);
		instance.toFront();
	}

	private LinkChatFrame() {
		super(I18n.t("chat.title"));
		setIconImages(java.util.Arrays.asList(ChatIcon.image(16), ChatIcon.image(32), ChatIcon.image(64)));
		setName("LinkChatFrame");
		setDefaultCloseOperation(DISPOSE_ON_CLOSE);
		root.add(buildUnlock(), "unlock");
		root.add(buildChat(), "chat");
		setContentPane(root);
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosed(WindowEvent e) {
				shutdown();
			}
		});
	}

	// ------------------------------------------------------------------------------------------ unlock

	private JComponent buildUnlock() {
		JPanel p = new JPanel(new MigLayout("insets 30, wrap 1, align center center", "[360!, fill]"));
		JLabel title = new JLabel(I18n.t("chat.title"));
		title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
		p.add(title);
		p.add(new JLabel("<html><body style='width:340px'>" + I18n.t("chat.unlock_help") + "</body></html>"), "gapbottom 10");
		JLabel passwordLabel = new JLabel(I18n.t("chat.password"));
		JButton unlock = new JButton(I18n.t("chat.unlock"));
		unlock.setName("chat.unlock");
		unlock.addActionListener(e -> unlock());
		password.addActionListener(e -> unlock());
		JLabel noKey = new JLabel("<html><body style='width:340px'>" + I18n.t("chat.no_key") + "</body></html>");
		JButton createKeys = new JButton(I18n.t("chat.create_keys"));
		createKeys.setName("chat.create_keys");
		createKeys.addActionListener(e -> {
			if (KeysDialog.createKeys(this, false)) {
				showUnlockFields();
			}
		});
		p.add(noKey);
		p.add(createKeys, "gaptop 6");
		p.add(keyInfo, "gapbottom 6");
		p.add(passwordLabel);
		p.add(password);
		p.add(unlock, "gaptop 6");
		JButton forgot = new JButton(I18n.t("chat.forgot"));
		forgot.setName("chat.forgot");
		forgot.addActionListener(e -> forgotPassword());
		p.add(forgot, "gaptop 6");
		p.add(unlockMessage);
		keyMissingParts = new JComponent[] { noKey, createKeys };
		keyPresentParts = new JComponent[] { keyInfo, passwordLabel, password, unlock, forgot };
		showUnlockFields();
		p.add(new JLabel("<html><body style='width:340px'>" + I18n.t("chat.beta") + "</body></html>"), "gaptop 16");
		return p;
	}

	/** With no key yet the window offers to create one; with a key it asks for its password. */
	private void showUnlockFields() {
		File key = KeysDialog.identityFile();
		boolean has = key.isFile();
		if (has) {
			keyInfo.setText("<html><body style='width:340px'>" + I18n.fmt("chat.key_file", key.getAbsolutePath(),
					new SimpleDateFormat("yyyy-MM-dd HH:mm").format(new Date(key.lastModified()))) + "</body></html>");
		}
		for (JComponent c : keyMissingParts) {
			c.setVisible(!has);
		}
		for (JComponent c : keyPresentParts) {
			c.setVisible(has);
		}
	}

	void unlock() {
		File file = KeysDialog.identityFile();
		if (!file.isFile()) {
			showUnlockFields();
			return;
		}
		char[] pw = password.getPassword();
		try {
			Identity id;
			try {
				id = Identity.load(file, pw);
			} catch (CryptoException | IOException ex) {
				unlockMessage.setText(I18n.fmt("chat.wrong_password", ex.getMessage()));
				return;
			}
			if (!id.isPostQuantum()) {
				id.clear();
				unlockMessage.setText(I18n.t("chat.not_pq"));
				return;
			}
			start(id);
		} finally {
			java.util.Arrays.fill(pw, '\0');
		}
	}

	private static File stateFile() {
		return new File(KeysDialog.folder(), "link_chat.state");
	}

	/** Renames a file to a name with the date and ".old", so nothing is ever deleted. */
	private static void moveAside(File file) throws IOException {
		if (file.isFile() && !file.renameTo(new File(file.getParentFile(), file.getName() + "_" + new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date()) + ".old"))) {
			throw new IOException("Cannot move " + file + " aside");
		}
	}

	private void start(Identity id) {
		while (true) {
			try {
				try {
					manager = new LinkSessionManager(id, stateFile(), null, -1, this);
				} catch (BindException busy) {
					manager = new LinkSessionManager(id, stateFile(), null, 0, this);
					status.setText(I18n.fmt("chat.listen_failed", manager.savedPort(), manager.listenPort()));
				}
				break;
			} catch (CryptoException unreadable) {
				// the contacts were saved under another key: offer to start empty instead of locking the user out
				if (JOptionPane.showConfirmDialog(this, "<html><body style='width:380px'>" + I18n.t("chat.state_unreadable") + "</body></html>",
						I18n.t("chat.title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.OK_OPTION) {
					id.clear(); // cancelled by user
					return;
				}
				try {
					moveAside(stateFile());
				} catch (IOException e) {
					id.clear();
					unlockMessage.setText(e.getMessage());
					return;
				}
			} catch (IOException e) {
				id.clear();
				unlockMessage.setText(e.getMessage());
				return;
			}
		}
		identity = id;
		password.setText("");
		refreshContacts();
		updateHeader();
		if (status.getText().trim().isEmpty()) {
			status.setText(I18n.fmt("chat.listening", manager.listenPort()));
		}
		cards.show(root, "chat");
	}

	/** The password is forgotten: keep the old key and contacts aside, make a new key, begin with an empty chat. */
	private void forgotPassword() {
		if (JOptionPane.showConfirmDialog(this, "<html><body style='width:380px'>" + I18n.t("chat.forgot_confirm") + "</body></html>",
				I18n.t("chat.title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.OK_OPTION) {
			return; // cancelled by user
		}
		if (KeysDialog.createKeys(this, false)) {
			try {
				moveAside(stateFile());
			} catch (IOException e) {
				unlockMessage.setText(e.getMessage());
			}
			password.setText("");
			showUnlockFields();
		}
	}

	private void shutdown() {
		sender.shutdownNow();
		if (manager != null) {
			manager.close();
			manager = null;
		}
		if (identity != null) {
			identity.clear();
			identity = null;
		}
		history.clear();
		instance = null;
	}

	// ------------------------------------------------------------------------------------------- chat

	private JComponent buildChat() {
		list.setCellRenderer(new ContactRenderer());
		list.setFixedCellHeight(30);
		list.addListSelectionListener(e -> {
			if (!e.getValueIsAdjusting()) {
				selectionChanged();
			}
		});
		JPanel left = new JPanel(new BorderLayout(0, 6));
		left.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 4));
		JLabel contactsTitle = new JLabel(I18n.t("chat.contacts"));
		contactsTitle.setFont(contactsTitle.getFont().deriveFont(Font.BOLD));
		left.add(contactsTitle, BorderLayout.NORTH);
		left.add(new JScrollPane(list), BorderLayout.CENTER);
		JPanel leftButtons = new JPanel(new MigLayout("insets 0, wrap 2", "[grow, fill][grow, fill]"));
		leftButtons.add(button("chat.invite", this::inviteDialog));
		leftButtons.add(button("chat.join", this::joinDialog));
		leftButtons.add(button("chat.settings", this::settingsDialog), "span 2");
		left.add(leftButtons, BorderLayout.SOUTH);

		conversation.setEditable(false);
		conversation.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
		input.setLineWrap(true);
		input.setWrapStyleWord(true);
		input.putClientProperty("JTextField.placeholderText", I18n.t("chat.type_here"));
		input.setToolTipText(I18n.t("chat.type_here"));
		input.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "send");
		input.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, KeyEvent.SHIFT_DOWN_MASK), "insert-break");
		input.getActionMap().put("send", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				sendInput();
			}
		});
		send.addActionListener(e -> sendInput());
		connect.addActionListener(e -> {
			LinkContact c = list.getSelectedValue();
			if (c != null && manager != null) {
				manager.connectNow(c);
			}
		});
		safety.addActionListener(e -> safetyDialog(list.getSelectedValue()));
		details.addActionListener(e -> detailsDialog(list.getSelectedValue()));

		JPanel top = new JPanel(new MigLayout("insets 6 8 6 8", "[grow][][][]"));
		header.setFont(header.getFont().deriveFont(Font.BOLD, 14f));
		top.add(header, "growx");
		top.add(connect);
		top.add(safety);
		top.add(details);
		JPanel bottom = new JPanel(new BorderLayout(6, 0));
		bottom.setBorder(BorderFactory.createEmptyBorder(4, 8, 8, 8));
		bottom.add(new JScrollPane(input), BorderLayout.CENTER);
		bottom.add(send, BorderLayout.EAST);
		JPanel right = new JPanel(new BorderLayout());
		right.add(top, BorderLayout.NORTH);
		right.add(new JScrollPane(conversation), BorderLayout.CENTER);
		right.add(bottom, BorderLayout.SOUTH);

		JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
		split.setResizeWeight(0.0);
		split.setDividerLocation(230);
		JPanel foot = new JPanel(new BorderLayout(10, 0));
		foot.setBorder(BorderFactory.createEmptyBorder(2, 8, 4, 8));
		JLabel beta = new JLabel(I18n.t("chat.beta_short"));
		beta.setToolTipText(I18n.t("chat.beta"));
		beta.setEnabled(false);
		foot.add(status, BorderLayout.WEST);
		foot.add(beta, BorderLayout.EAST);
		JPanel all = new JPanel(new BorderLayout());
		all.add(split, BorderLayout.CENTER);
		all.add(foot, BorderLayout.SOUTH);
		return all;
	}

	private static JButton button(String id, Runnable action) {
		JButton b = new JButton(I18n.t(id));
		b.setName(id);
		b.addActionListener(e -> action.run());
		return b;
	}

	private void refreshContacts() {
		LinkContact selected = list.getSelectedValue();
		List<LinkContact> all = new ArrayList<LinkContact>(manager.contacts());
		Collections.sort(all, new Comparator<LinkContact>() {
			@Override
			public int compare(LinkContact a, LinkContact b) {
				return a.name().compareToIgnoreCase(b.name());
			}
		});
		model.clear();
		for (LinkContact c : all) {
			model.addElement(c);
		}
		if (selected != null && all.contains(selected)) {
			list.setSelectedValue(selected, true);
		} else if (!all.isEmpty()) {
			list.setSelectedIndex(0);
		}
		selectionChanged();
	}

	private void selectionChanged() {
		LinkContact c = list.getSelectedValue();
		if (c != null) {
			unread.remove(c.id());
		}
		updateHeader();
		renderConversation();
		list.repaint();
	}

	private void updateHeader() {
		LinkContact c = list.getSelectedValue();
		boolean has = c != null;
		connect.setVisible(has && c.state() == LinkContact.State.OFFLINE);
		safety.setVisible(has);
		details.setVisible(has);
		send.setEnabled(has);
		input.setEnabled(has);
		if (!has) {
			header.setText(I18n.t("chat.pick_contact"));
			return;
		}
		String text = c.name() + "  -  " + stateText(c.state());
		if (c.queued() > 0) {
			text += "  -  " + I18n.fmt("chat.queued", c.queued());
		}
		header.setText(text);
	}

	private static String stateText(LinkContact.State s) {
		switch (s) {
		case ONLINE:
			return I18n.t("chat.state_online");
		case CONNECTING:
			return I18n.t("chat.state_connecting");
		default:
			return I18n.t("chat.state_offline");
		}
	}

	private void renderConversation() {
		StyledDocument doc = conversation.getStyledDocument();
		try {
			doc.remove(0, doc.getLength());
			LinkContact c = list.getSelectedValue();
			if (c == null) {
				return;
			}
			SimpleDateFormat time = new SimpleDateFormat("HH:mm");
			for (Line line : history.containsKey(c.id()) ? history.get(c.id()) : Collections.<Line>emptyList()) {
				SimpleAttributeSet head = new SimpleAttributeSet();
				StyleConstants.setBold(head, true);
				StyleConstants.setForeground(head, line.mine ? new Color(0x5b9bd5) : GREEN);
				doc.insertString(doc.getLength(), time.format(new Date(line.time)) + "  " + (line.mine ? I18n.t("chat.me") : c.name()) + "\n", head);
				ChatMarkdown.append(doc, line.text, new SimpleAttributeSet());
				doc.insertString(doc.getLength(), "\n\n", new SimpleAttributeSet());
			}
			conversation.setCaretPosition(doc.getLength());
		} catch (BadLocationException e) {
			status.setText(e.getMessage());
		}
	}

	private void remember(LinkContact c, boolean mine, String text, long time) {
		List<Line> lines = history.get(c.id());
		if (lines == null) {
			lines = new ArrayList<Line>();
			history.put(c.id(), lines);
		}
		lines.add(new Line(mine, text, time));
	}

	private void sendInput() {
		final LinkContact c = list.getSelectedValue();
		String text = input.getText().trim();
		if (c == null || text.isEmpty() || manager == null) {
			return;
		}
		if (text.length() > MAX_TEXT_CHARS) {
			status.setText(I18n.fmt("chat.too_long", MAX_TEXT_CHARS));
			return;
		}
		input.setText("");
		remember(c, true, text, System.currentTimeMillis());
		renderConversation();
		final String sent = text;
		final LinkSessionManager m = manager;
		sender.execute(() -> m.send(c, sent));
	}

	// -------------------------------------------------------------------------------------- the events

	@Override
	public void stateChanged(LinkContact contact) {
		SwingUtilities.invokeLater(() -> {
			list.repaint();
			if (contact == list.getSelectedValue()) {
				updateHeader();
			}
		});
	}

	@Override
	public void contactsChanged() {
		SwingUtilities.invokeLater(() -> {
			if (manager != null) {
				refreshContacts();
			}
		});
	}

	@Override
	public void messageReceived(LinkContact contact, String text, long timeMillis) {
		SwingUtilities.invokeLater(() -> {
			remember(contact, false, text, timeMillis);
			if (contact == list.getSelectedValue()) {
				renderConversation();
			} else {
				Integer n = unread.get(contact.id());
				unread.put(contact.id(), n == null ? 1 : n + 1);
				list.repaint();
			}
		});
	}

	@Override
	public void contactRequest(LinkSessionManager.ContactRequest request) {
		SwingUtilities.invokeLater(() -> {
			String name = requestPrompt.apply(request);
			if (name != null) {
				request.accept(name);
			} else {
				request.reject(); // cancelled by user
			}
		});
	}

	/** @return the name chosen for the new contact, or null when the user rejects it */
	private String askRequest(LinkSessionManager.ContactRequest request) {
		JTextField name = new JTextField(20);
		JPanel form = new JPanel(new MigLayout("insets 0, wrap 1", "[grow, fill]"));
		form.add(new JLabel("<html><body style='width:380px'>" + I18n.t("chat.request_text") + "</body></html>"));
		form.add(numberLabel(request.safetyNumber()), "gaptop 8, gapbottom 8");
		form.add(new JLabel(I18n.t("chat.request_name")));
		form.add(name);
		toFront();
		int answer = JOptionPane.showOptionDialog(this, form, I18n.t("chat.request_title"), JOptionPane.DEFAULT_OPTION,
				JOptionPane.QUESTION_MESSAGE, null, new Object[] { I18n.t("chat.accept"), I18n.t("chat.reject") }, I18n.t("chat.reject"));
		return answer == 0 ? name.getText() : null;
	}

	@Override
	public void upnpResult(boolean ok, String publicAddress) {
		SwingUtilities.invokeLater(() -> status.setText(!ok ? I18n.t("chat.upnp_failed")
				: publicAddress == null ? I18n.t("chat.upnp_ok_noaddr") : I18n.fmt("chat.upnp_ok", publicAddress)));
	}

	@Override
	public void problem(String message) {
		SwingUtilities.invokeLater(() -> status.setText(message));
	}

	// ------------------------------------------------------------------------------------------ dialogs

	private static JLabel numberLabel(String groups) {
		String[] g = groups.split(" ");
		StringBuilder sb = new StringBuilder("<html><body style='font-family:monospaced;font-size:15px'>");
		for (int i = 0; i < g.length; i++) {
			sb.append(g[i]).append(i % 4 == 3 ? "<br>" : "&nbsp;&nbsp;");
		}
		JLabel label = new JLabel(sb.append("</body></html>").toString());
		label.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
		return label;
	}

	private void safetyDialog(LinkContact c) {
		if (c == null) {
			return;
		}
		JCheckBox verified = new JCheckBox(I18n.t("chat.safety_verified"), c.isVerified());
		JPanel form = new JPanel(new MigLayout("insets 0, wrap 1", "[grow, fill]"));
		form.add(new JLabel("<html><body style='width:380px'>" + I18n.fmt("chat.safety_text", c.name()) + "</body></html>"));
		form.add(numberLabel(manager.safetyNumber(c)), "gaptop 8, gapbottom 8");
		form.add(verified);
		if (JOptionPane.showConfirmDialog(this, form, I18n.t("chat.safety_title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
			manager.setVerified(c, verified.isSelected());
		}
	}

	private void detailsDialog(LinkContact c) {
		if (c == null) {
			return;
		}
		JTextField name = new JTextField(c.name(), 24);
		StringBuilder addresses = new StringBuilder();
		for (String a : c.addresses()) {
			addresses.append(addresses.length() == 0 ? "" : ", ").append(a);
		}
		JTextField addr = new JTextField(addresses.toString(), 24);
		JTextField relay = new JTextField(c.relay(), 24);
		JPanel form = new JPanel(new MigLayout("insets 0, wrap 2", "[][grow, fill]"));
		form.add(new JLabel(I18n.t("chat.details_name")));
		form.add(name);
		form.add(new JLabel(I18n.t("chat.details_addresses")));
		form.add(addr);
		form.add(new JLabel(I18n.t("chat.details_relay")));
		form.add(relay);
		Object[] options = { I18n.t("chat.save"), I18n.t("chat.details_remove"), I18n.t("chat.cancel") };
		int answer = JOptionPane.showOptionDialog(this, form, I18n.t("chat.details_title"), JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
		if (answer == 0) {
			manager.rename(c, name.getText());
			manager.setAddresses(c, splitList(addr.getText()), relay.getText().trim());
		} else if (answer == 1 && JOptionPane.showConfirmDialog(this, I18n.fmt("chat.details_remove_confirm", c.name()), I18n.t("chat.details_title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.OK_OPTION) {
			manager.remove(c);
			history.remove(c.id());
		}
	}

	private static List<String> splitList(String text) {
		List<String> out = new ArrayList<String>();
		for (String part : text.split("[,;\\s]+")) {
			if (!part.isEmpty()) {
				out.add(part);
			}
		}
		return out;
	}

	private void settingsDialog() {
		JTextField port = new JTextField(String.valueOf(manager.savedPort()), 8);
		JTextField relay = new JTextField(manager.relay(), 24);
		JTextField socks = new JTextField(manager.socksProxy(), 24);
		JCheckBox upnp = new JCheckBox(I18n.t("chat.settings_upnp"), manager.upnpEnabled());
		JPanel form = new JPanel(new MigLayout("insets 0, wrap 1", "[grow, fill]"));
		form.add(new JLabel(I18n.t("chat.settings_port")));
		form.add(port, "w 100!");
		form.add(new JLabel(I18n.t("chat.settings_relay")), "gaptop 6");
		form.add(relay);
		form.add(new JLabel(I18n.t("chat.settings_socks")), "gaptop 6");
		form.add(socks);
		form.add(upnp, "gaptop 6");
		form.add(new JLabel("<html><body style='width:380px'>" + I18n.t("chat.settings_hint") + "</body></html>"), "gaptop 10");
		if (JOptionPane.showConfirmDialog(this, form, I18n.t("chat.settings_title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
			return; // cancelled by user
		}
		int p = manager.savedPort();
		try {
			p = Integer.parseInt(port.getText().trim());
		} catch (NumberFormatException ignored) {
			// keeps the saved port
		}
		if (p < 1 || p > 65535) {
			p = manager.savedPort();
		}
		manager.saveSettings(p, relay.getText(), socks.getText(), upnp.isSelected());
	}

	private void inviteDialog() {
		final JDialog d = new JDialog(this, I18n.t("chat.invite_title"), true);
		final JTextField address = new JTextField(lastAddress, 26);
		address.setToolTipText(I18n.t("chat.invite_address_tip"));
		final JCheckBox viaRelay = new JCheckBox(I18n.t("chat.invite_via_relay"));
		viaRelay.setEnabled(!manager.relay().isEmpty());
		final JComboBox<Integer> minutes = new JComboBox<Integer>(new Integer[] { 10, 30, 60 });
		minutes.setSelectedItem(30);
		final JTextArea text = new JTextArea(5, 30);
		text.setLineWrap(true);
		text.setEditable(false);
		final QrView qr = new QrView();
		final JLabel state = new JLabel(" ");
		final JButton create = new JButton(I18n.t("chat.invite_create"));
		final JButton copy = new JButton(I18n.t("chat.invite_copy"));
		final JButton revoke = new JButton(I18n.t("chat.invite_revoke"));
		copy.setEnabled(false);
		revoke.setEnabled(false);
		final LinkInvite[] current = new LinkInvite[1];
		final Timer poll = new Timer(1000, null);
		poll.addActionListener(e -> {
			LinkInvite inv = current[0];
			if (inv != null) {
				boolean pending = manager != null && manager.isPending(inv);
				state.setText(pending ? I18n.t("chat.invite_waiting")
						: inv.isExpired(System.currentTimeMillis() / 1000) ? I18n.t("chat.invite_expired") : I18n.t("chat.invite_used"));
				revoke.setEnabled(pending);
			}
		});
		create.addActionListener(e -> {
			lastAddress = address.getText().trim();
			LinkInvite inv = manager.createInvite(viaRelay.isSelected(), splitList(lastAddress), (Integer) minutes.getSelectedItem());
			current[0] = inv;
			text.setText(inv.toText());
			qr.setText(inv.toText());
			copy.setEnabled(true);
			revoke.setEnabled(true);
			state.setText(I18n.t("chat.invite_waiting"));
			poll.start();
		});
		copy.addActionListener(e -> Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text.getText()), null));
		revoke.addActionListener(e -> {
			if (current[0] != null) {
				manager.cancelInvite(current[0]);
			}
		});
		JPanel form = new JPanel(new MigLayout("insets 14, wrap 2", "[grow, fill][]"));
		form.add(new JLabel(I18n.t("chat.invite_address")), "span 2");
		form.add(address, "span 2");
		form.add(viaRelay, "span 2");
		form.add(new JLabel(I18n.t("chat.invite_valid")), "split 2");
		form.add(minutes, "wrap");
		form.add(create, "span 2, gaptop 6");
		form.add(new JLabel("<html><body style='width:420px'>" + I18n.t("chat.invite_text") + "</body></html>"), "span 2, gaptop 10");
		form.add(new JScrollPane(text), "span 2");
		form.add(copy, "split 3");
		form.add(revoke);
		form.add(state, "wrap");
		form.add(qr, "span 2, align center");
		d.setContentPane(form);
		d.addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosed(WindowEvent e) {
				poll.stop();
			}
		});
		DialogFit.apply(d, this);
		d.setVisible(true);
	}

	private void joinDialog() {
		final JDialog d = new JDialog(this, I18n.t("chat.join_title"), true);
		final JTextArea text = new JTextArea(6, 36);
		text.setLineWrap(true);
		final JLabel result = new JLabel(" ");
		final JButton connectButton = new JButton(I18n.t("chat.join_connect"));
		connectButton.addActionListener(e -> {
			connectButton.setEnabled(false);
			result.setText(I18n.t("chat.join_connecting"));
			final LinkSessionManager m = manager;
			new SwingWorker<LinkContact, Void>() {
				@Override
				protected LinkContact doInBackground() throws Exception {
					return m.acceptInvite(text.getText());
				}

				@Override
				protected void done() {
					try {
						LinkContact c = get();
						d.dispose();
						refreshContacts();
						list.setSelectedValue(c, true);
						safetyDialog(c);
					} catch (Exception ex) {
						Throwable cause = ex.getCause() == null ? ex : ex.getCause();
						result.setText(I18n.fmt("chat.join_failed", cause.getMessage()));
						connectButton.setEnabled(true);
					}
				}
			}.execute();
		});
		JPanel form = new JPanel(new MigLayout("insets 14, wrap 1", "[grow, fill]"));
		form.add(new JLabel(I18n.t("chat.join_paste")));
		form.add(new JScrollPane(text));
		form.add(connectButton, "gaptop 6");
		form.add(result);
		d.setContentPane(form);
		DialogFit.apply(d, this);
		d.setVisible(true);
	}

	// ------------------------------------------------------------------------------------- list cells

	/** A coloured dot for the state, the name, a tick when verified and the number of unread messages. */
	private final class ContactRenderer extends javax.swing.DefaultListCellRenderer {
		private static final long serialVersionUID = 1L;

		@Override
		public Component getListCellRendererComponent(JList<?> l, Object value, int index, boolean sel, boolean focus) {
			LinkContact c = (LinkContact) value;
			Integer n = unread.get(c.id());
			String text = c.name() + (c.isVerified() ? "  ✓" : "") + (n == null ? "" : "  (" + n + ")");
			JLabel label = (JLabel) super.getListCellRendererComponent(l, text, index, sel, focus);
			label.setIcon(new DotIcon(c.state() == LinkContact.State.ONLINE ? GREEN : c.state() == LinkContact.State.CONNECTING ? ORANGE : GREY));
			label.setFont(label.getFont().deriveFont(n == null ? Font.PLAIN : Font.BOLD));
			label.setIconTextGap(8);
			label.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
			return label;
		}
	}

	private static final class DotIcon implements Icon {
		private final Color color;

		DotIcon(Color color) {
			this.color = color;
		}

		@Override
		public void paintIcon(Component c, Graphics g, int x, int y) {
			g.setColor(color);
			g.fillOval(x, y + 1, 10, 10);
		}

		@Override
		public int getIconWidth() {
			return 10;
		}

		@Override
		public int getIconHeight() {
			return 12;
		}
	}
}
