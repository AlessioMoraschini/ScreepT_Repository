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
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.dnd.DnDConstants;
import java.awt.dnd.DropTarget;
import java.awt.dnd.DropTargetDragEvent;
import java.awt.dnd.DropTargetDropEvent;
import java.awt.dnd.DropTargetEvent;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.BindException;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.IntSupplier;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import gui.commons.dialogutils.NativeFileChooser;
import gui.commons.handlers.AlwaysOnTopManager;
import gui.commons.help.GuideAnchors;
import gui.commons.help.GuideHelp;
import gui.commons.imagestudio.DialogFit;
import net.miginfocom.swing.MigLayout;
import screept.crypter.engine.CryptoException;
import screept.crypter.engine.Identity;
import screept.crypter.link.LinkContact;
import screept.crypter.link.LinkFiles;
import screept.crypter.link.LinkHistory;
import screept.crypter.link.LinkInvite;
import screept.crypter.link.LinkSessionManager;
import screept.gui.panels.crypter.KeysDialog;
import various.common.light.i18n.I18n;

/**
 * Secure chat (SCPT-Link): one window, opened from the Various menu. Contacts on the left, the conversation on the right, in
 * the manner of Telegram but dark. Everything that is not the screen (connections, keys, rules) lives in
 * {@link LinkSessionManager}. A conversation is kept in memory; when the user turns on "Save this chat" it is also written
 * to disk, sealed with a key derived from the private key ({@link LinkHistory}), and loaded again at the next unlock.
 */
public final class LinkChatFrame extends JFrame implements LinkSessionManager.Events, ChatView.Actions {

	private static final long serialVersionUID = 1L;
	private static final int MAX_TEXT_CHARS = 20000;
	/** Bubbles drawn at once: older lines stay in memory and on disk. */
	private static final int MAX_SHOWN = 500;
	private static final int DEFAULT_AUTOSAVE_EVERY = 50;
	private static final int EXIT_STAY = 0;
	private static final int EXIT_DELETE = 1;
	private static final int EXIT_KEEP = 2;
	private static final Color GREEN = new Color(0x3cb371);
	private static final Color ORANGE = new Color(0xe8a33d);
	private static final Color GREY = new Color(0x888888);

	private static LinkChatFrame instance;

	private final CardLayout cards = new CardLayout();
	private final JPanel root = new JPanel(cards);
	private final JPasswordField password = new JPasswordField(24);
	private final JLabel unlockMessage = new JLabel(" ");
	private final DefaultListModel<LinkContact> model = new DefaultListModel<LinkContact>();
	private final JList<LinkContact> list = new JList<LinkContact>(model);
	private final ChatView chatView = new ChatView(this);
	private final JTextArea input = new JTextArea(1, 20);
	private final JScrollPane inputScroll = new JScrollPane(input);
	private final JLabel avatar = new JLabel();
	private final JLabel header = new JLabel(" ");
	private final JLabel subtitle = new JLabel(" ");
	private final NoticeBar status = new NoticeBar();
	private final JButton connect = new JButton(I18n.t("chat.connect"));
	private final JButton safety = new JButton();
	private final JButton details = new JButton();
	private final JButton send = new JButton();
	private final JButton attach = new JButton();
	private final JButton emoji = new JButton();
	private final JCheckBox persistBox = new JCheckBox(I18n.t("chat.persist"));
	private final Map<String, List<ChatMessage>> chats = new HashMap<String, List<ChatMessage>>();
	private final Map<String, Integer> unread = new HashMap<String, Integer>();
	private final JCheckBox onTopBox = new JCheckBox(I18n.t("chat.always_on_top"));
	/** Something arrived while the window was not in front; cleared when it comes forward. */
	private boolean attention;
	private boolean badged;
	private final Map<String, Long> typingUntil = new HashMap<String, Long>();
	private final Map<String, ChatMessage> incomingFiles = new HashMap<String, ChatMessage>();
	/** Contacts whose "Save this chat" was turned off in this session while a saved copy exists. */
	private final Set<String> unchecked = new HashSet<String>();
	private final ExecutorService sender = daemon("SCPT-Link sender", 1);
	private final ExecutorService transfers = daemon("SCPT-Link files", 0);
	private final ExecutorService decoder = daemon("SCPT-Link pictures", 1);
	private final ExecutorService saver = daemon("SCPT-Link saver", 1);
	private final Timer typingTimer = new Timer(1000, e -> expireTyping());
	/** Writes what waits in the saved chats every half minute: a crash loses little even below the line threshold */
	private final Timer autosaveTimer = new Timer(30000, e -> autosaveAll());
	private Identity identity;
	private LinkSessionManager manager;
	private LinkHistory history;
	private String lastAddress = "";
	private boolean syncingUi;
	private long typingSentAt;
	private IntSupplier autosaveEvery = () -> DEFAULT_AUTOSAVE_EVERY;
	private final JLabel keyInfo = new JLabel(" ");
	private JComponent[] keyMissingParts = new JComponent[0];
	private JComponent[] keyPresentParts = new JComponent[0];
	/** Asks whether to accept somebody who used an invite; replaced by the tests, which never show a dialog. */
	private java.util.function.Function<LinkSessionManager.ContactRequest, String> requestPrompt = this::askRequest;
	/** The routing chosen in the last contact request dialog (read right after {@code requestPrompt} returns) */
	private boolean requestViaServer;
	/** Asks what to do with the saved chats whose saving was turned off (names in, EXIT_* out); replaced by the tests. */
	private java.util.function.Function<List<String>, Integer> exitPrompt = this::askExit;

	private static ExecutorService daemon(final String name, int threads) {
		java.util.concurrent.ThreadFactory f = r -> {
			Thread t = new Thread(r, name);
			t.setDaemon(true);
			return t;
		};
		return threads == 0 ? Executors.newCachedThreadPool(f) : Executors.newFixedThreadPool(threads, f);
	}

	/** One window for the whole application */
	public static void open(Component owner) {
		open(owner, null);
	}

	/**
	 * @param autosaveEvery lines that wait before a saved chat is written to disk (read each time); null = 50
	 */
	public static void open(Component owner, IntSupplier autosaveEvery) {
		if (instance == null || !instance.isDisplayable()) {
			instance = new LinkChatFrame();
			Window window = owner == null ? null : owner instanceof Window ? (Window) owner : SwingUtilities.getWindowAncestor(owner);
			DialogFit.apply(instance, window, 1000, 660);
		}
		if (autosaveEvery != null) {
			instance.autosaveEvery = autosaveEvery;
		}
		instance.setVisible(true);
		instance.toFront();
	}

	/** The first time the chat is opened its guide opens too: it is not obvious how two PCs find each other. Remembered in the configuration file. */
	public static void showGuideOnce(initializer.configs.impl.INItializer config) {
		final String key = "chatGuideShown";
		try {
			if (config == null || instance == null || "true".equalsIgnoreCase(config.getIniFile().get(initializer.configs.impl.INItializer.GEN_OPT, key))) {
				return;
			}
			config.writeSingleValue(initializer.configs.impl.INItializer.GEN_OPT, key, "true");
		} catch (RuntimeException e) {
			return; // an unreadable configuration must never get in the way of the chat
		}
		GuideHelp.open(instance, GuideAnchors.SECURE_CHAT);
	}

	/** Called when ScreepT itself exits: writes what is not saved yet of the chats the user chose to keep. */
	public static void saveOnAppExit() {
		final LinkChatFrame f = instance;
		if (f == null || f.manager == null) {
			return;
		}
		Runnable r = () -> f.flush(true);
		if (SwingUtilities.isEventDispatchThread()) {
			r.run();
		} else {
			try {
				SwingUtilities.invokeAndWait(r);
			} catch (Exception e) {
				// the application is closing anyway
			}
		}
	}

	private LinkChatFrame() {
		super(I18n.t("chat.title"));
		setIconImages(java.util.Arrays.asList(ChatIcon.image(16), ChatIcon.image(32), ChatIcon.image(64)));
		setName("LinkChatFrame");
		setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
		root.add(buildUnlock(), "unlock");
		root.add(buildChat(), "chat");
		setContentPane(root);
		ChatStyle.cursors(root);
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				requestClose();
			}

			@Override
			public void windowActivated(WindowEvent e) {
				attention = false;
				ChatAttention.hideToast();
				LinkContact open = list.getSelectedValue();
				if (open != null) {
					unread.remove(open.id());
					list.repaint();
				}
				updateBadge();
			}

			@Override
			public void windowClosed(WindowEvent e) {
				shutdown();
			}
		});
	}

	// ------------------------------------------------------------------------------------------ unlock

	private JComponent buildUnlock() {
		JPanel p = new JPanel(new MigLayout("insets 30, wrap 1, align center center", "[360!, fill]"));
		JLabel logo = new JLabel(ChatIcon.icon(72));
		logo.setHorizontalAlignment(JLabel.CENTER);
		p.add(logo, "gapbottom 6");
		JLabel title = new JLabel(I18n.t("chat.title"));
		title.setFont(title.getFont().deriveFont(Font.BOLD, 20f));
		title.setHorizontalAlignment(JLabel.CENTER);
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

	/** The state and the saved conversations that go with it, all aside: their key is not available any more. */
	private static void moveAllAside() throws IOException {
		moveAside(stateFile());
		LinkHistory.moveAllAside(KeysDialog.folder(), new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date()));
	}

	private void start(Identity id) {
		while (true) {
			try {
				try {
					manager = new LinkSessionManager(id, stateFile(), null, -1, this);
				} catch (BindException busy) {
					manager = new LinkSessionManager(id, stateFile(), null, 0, this);
					status.error(I18n.fmt("chat.listen_failed", manager.savedPort(), manager.listenPort()));
				}
				updateTitle();
				break;
			} catch (CryptoException unreadable) {
				// the contacts were saved under another key: offer to start empty instead of locking the user out
				if (JOptionPane.showConfirmDialog(this, "<html><body style='width:380px'>" + I18n.t("chat.state_unreadable") + "</body></html>",
						I18n.t("chat.title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.OK_OPTION) {
					id.clear(); // cancelled by user
					return;
				}
				try {
					moveAllAside();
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
		history = new LinkHistory(KeysDialog.folder(), id);
		password.setText("");
		loadSavedChats();
		refreshContacts();
		updateHeader();
		syncingUi = true;
		onTopBox.setSelected(manager.alwaysOnTop());
		syncingUi = false;
		AlwaysOnTopManager.keepOnTop(this, manager.alwaysOnTop());
		if (status.getText().trim().isEmpty()) {
			status.setText(I18n.fmt("chat.listening", manager.listenPort()));
		}
		typingTimer.start();
		autosaveTimer.start();
		cards.show(root, "chat");
	}

	/** The conversations the user chose to keep come back as they were. */
	private void loadSavedChats() {
		for (LinkContact c : manager.contacts()) {
			if (c.isPersistent() && history.exists(c.id())) {
				try {
					List<ChatMessage> messages = new ArrayList<ChatMessage>();
					for (LinkHistory.Entry e : history.load(c.id())) {
						messages.add(ChatMessage.of(e));
					}
					chats.put(c.id(), messages);
					for (ChatMessage m : messages) {
						if (m.data != null && m.isFile()) {
							prepareThumb(m, false);
						}
					}
				} catch (CryptoException | IOException e) {
					status.error(I18n.fmt("chat.save_failed", e.getMessage()));
				}
			}
		}
	}

	/** The password is forgotten: keep the old key and contacts aside, make a new key, begin with an empty chat. */
	private void forgotPassword() {
		if (JOptionPane.showConfirmDialog(this, "<html><body style='width:380px'>" + I18n.t("chat.forgot_confirm") + "</body></html>",
				I18n.t("chat.title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.OK_OPTION) {
			return; // cancelled by user
		}
		if (KeysDialog.createKeys(this, false)) {
			try {
				moveAllAside();
			} catch (IOException e) {
				unlockMessage.setText(e.getMessage());
			}
			password.setText("");
			showUnlockFields();
		}
	}

	// ------------------------------------------------------------------------------------------ closing

	/** The window was asked to close: confirms what happens to the saved chats, writes them, then closes. */
	void requestClose() {
		if (manager != null && history != null) {
			List<LinkContact> dropping = new ArrayList<LinkContact>();
			for (LinkContact c : manager.contacts()) {
				if (unchecked.contains(c.id()) && !c.isPersistent() && history.exists(c.id())) {
					dropping.add(c);
				}
			}
			if (!dropping.isEmpty()) {
				List<String> names = new ArrayList<String>();
				for (LinkContact c : dropping) {
					names.add(c.name());
				}
				int answer = exitPrompt.apply(names);
				if (answer == EXIT_STAY) {
					return; // cancelled by user
				}
				for (LinkContact c : dropping) {
					if (answer == EXIT_KEEP) {
						manager.setPersistent(c, true);
					} else {
						history.delete(c.id());
					}
					unchecked.remove(c.id());
				}
			}
			if (!flush(true)) {
				return;
			}
		}
		dispose();
	}

	private int askExit(List<String> names) {
		StringBuilder joined = new StringBuilder();
		for (String n : names) {
			joined.append(joined.length() == 0 ? "" : ", ").append(n);
		}
		Object[] options = { I18n.t("chat.cancel"), I18n.t("chat.exit_delete"), I18n.t("chat.exit_keep") };
		int answer = JOptionPane.showOptionDialog(this, "<html><body style='width:400px'>" + I18n.fmt("chat.exit_text", escape(joined.toString())) + "</body></html>",
				I18n.t("chat.exit_title"), JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[0]);
		return answer == 1 ? EXIT_DELETE : answer == 2 ? EXIT_KEEP : EXIT_STAY;
	}

	private static String escape(String s) {
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	private void shutdown() {
		typingTimer.stop();
		autosaveTimer.stop();
		saver.shutdown();
		try {
			saver.awaitTermination(10, java.util.concurrent.TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		sender.shutdownNow();
		transfers.shutdownNow();
		decoder.shutdownNow();
		if (manager != null) {
			manager.close();
			manager = null;
		}
		if (identity != null) {
			identity.clear();
			identity = null;
		}
		history = null;
		chats.clear();
		instance = null;
	}

	// ------------------------------------------------------------------------------------------ saving

	private List<ChatMessage> saveable(LinkContact c) {
		List<ChatMessage> out = new ArrayList<ChatMessage>();
		List<ChatMessage> all = chats.get(c.id());
		if (all != null) {
			for (ChatMessage m : all) {
				if (m.saveable()) {
					out.add(m);
				}
			}
		}
		return out;
	}

	private static List<LinkHistory.Entry> entries(List<ChatMessage> messages) {
		List<LinkHistory.Entry> out = new ArrayList<LinkHistory.Entry>();
		for (ChatMessage m : messages) {
			out.add(m.toEntry());
		}
		return out;
	}

	/** After every N new lines of a saved chat they are written in the background. */
	private void maybeAutosave(LinkContact c) {
		if (!c.isPersistent() || history == null) {
			return;
		}
		if (saveable(c).size() >= Math.max(1, autosaveEvery.getAsInt())) {
			writeNow(c);
		}
	}

	private void autosaveAll() {
		if (manager != null && history != null) {
			for (LinkContact c : manager.contacts()) {
				if (c.isPersistent()) {
					writeNow(c);
				}
			}
		}
	}

	/** Writes the lines of this saved chat that are not on disk yet, in the background */
	private void writeNow(LinkContact c) {
		final List<ChatMessage> todo = saveable(c);
		if (todo.isEmpty()) {
			return;
		}
		for (ChatMessage m : todo) {
			m.saving = true;
		}
		final List<LinkHistory.Entry> entries = entries(todo);
		final LinkHistory h = history;
		final String id = c.id();
		saver.execute(() -> {
			String error = null;
			try {
				h.append(id, entries, null);
			} catch (IOException | CryptoException e) {
				error = e.getMessage();
			}
			final String failure = error;
			SwingUtilities.invokeLater(() -> {
				for (ChatMessage m : todo) {
					m.saving = false;
					m.persisted = failure == null;
				}
				if (failure != null) {
					status.error(I18n.fmt("chat.save_failed", failure));
				}
			});
		});
	}

	/**
	 * Writes everything not saved yet of the saved chats, with a progress bar when asked to. Call on the event thread.
	 *
	 * @return false when it failed and the user chose to stay
	 */
	boolean flush(boolean withProgress) {
		if (history == null || manager == null) {
			return true;
		}
		final Map<LinkContact, List<ChatMessage>> todo = new LinkedHashMap<LinkContact, List<ChatMessage>>();
		int total = 0;
		for (LinkContact c : manager.contacts()) {
			if (c.isPersistent()) {
				List<ChatMessage> l = saveable(c);
				if (!l.isEmpty()) {
					todo.put(c, l);
					total += l.size();
					for (ChatMessage m : l) {
						m.saving = true;
					}
				}
			}
		}
		if (todo.isEmpty()) {
			return true;
		}
		final LinkHistory h = history;
		final int all = total;
		final JProgressBar bar = new JProgressBar(0, all);
		final JLabel what = new JLabel(" ");
		final JDialog dialog = new JDialog(this, I18n.t("chat.save_progress_title"), true);
		SwingWorker<String, Integer> worker = new SwingWorker<String, Integer>() {
			@Override
			protected String doInBackground() {
				int before = 0;
				try {
					for (Map.Entry<LinkContact, List<ChatMessage>> e : todo.entrySet()) {
						final int base = before;
						h.append(e.getKey().id(), entries(e.getValue()), (done, count) -> publish(base + done));
						before += e.getValue().size();
					}
				} catch (IOException | CryptoException ex) {
					return String.valueOf(ex.getMessage());
				}
				return null;
			}

			@Override
			protected void process(List<Integer> chunks) {
				bar.setValue(chunks.get(chunks.size() - 1));
			}

			@Override
			protected void done() {
				dialog.dispose();
			}
		};
		String error;
		if (withProgress) {
			what.setText(I18n.fmt("chat.save_progress", all));
			JPanel p = new JPanel(new MigLayout("insets 16, wrap 1", "[320!, fill]"));
			p.add(what);
			p.add(bar, "gaptop 8");
			ChatStyle.cursors(p);
			dialog.setContentPane(p);
			dialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
			DialogFit.apply(dialog, this);
			worker.execute();
			dialog.setVisible(true);
		} else {
			worker.run();
		}
		try {
			error = worker.get();
		} catch (Exception e) {
			error = String.valueOf(e.getMessage());
		}
		for (List<ChatMessage> l : todo.values()) {
			for (ChatMessage m : l) {
				m.saving = false;
				m.persisted = error == null;
			}
		}
		if (error != null) {
			status.error(I18n.fmt("chat.save_failed", error));
			return !withProgress || JOptionPane.showConfirmDialog(this, "<html><body style='width:380px'>" + I18n.fmt("chat.save_failed_close", escape(error)) + "</body></html>",
					I18n.t("chat.title"), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
		}
		return true;
	}

	/** A contact was removed: its conversation goes too. */
	private void forgetConversation(LinkContact c) {
		chats.remove(c.id());
		unchecked.remove(c.id());
		if (history != null) {
			history.delete(c.id());
		}
	}

	private void persistToggled() {
		LinkContact c = list.getSelectedValue();
		if (c == null || syncingUi || manager == null) {
			return;
		}
		boolean on = persistBox.isSelected();
		manager.setPersistent(c, on);
		if (on) {
			unchecked.remove(c.id());
			status.setText(I18n.t("chat.persist_on"));
		} else if (history != null && history.exists(c.id())) {
			unchecked.add(c.id());
			status.setText(I18n.t("chat.persist_off"));
		}
	}

	// ------------------------------------------------------------------------------------------------ chat

	private JComponent buildChat() {
		list.setCellRenderer(new ContactCell());
		list.addMouseListener(new java.awt.event.MouseAdapter() {
			@Override
			public void mousePressed(java.awt.event.MouseEvent e) {
				contactMenu(e);
			}

			@Override
			public void mouseReleased(java.awt.event.MouseEvent e) {
				contactMenu(e);
			}
		});
		list.setFixedCellHeight(64);
		list.setBackground(ChatStyle.panel());
		list.addListSelectionListener(e -> {
			if (!e.getValueIsAdjusting()) {
				selectionChanged();
			}
		});
		JPanel left = new JPanel(new BorderLayout(0, 0));
		left.setBackground(ChatStyle.panel());
		JLabel contactsTitle = new JLabel(I18n.t("chat.contacts"));
		contactsTitle.setFont(contactsTitle.getFont().deriveFont(Font.BOLD, 15f));
		contactsTitle.setBorder(BorderFactory.createEmptyBorder(12, 14, 8, 8));
		JPanel titleRow = new JPanel(new BorderLayout());
		titleRow.setOpaque(false);
		titleRow.add(contactsTitle, BorderLayout.CENTER);
		JButton how = GuideHelp.button(GuideAnchors.SECURE_CHAT);
		how.setToolTipText(I18n.t("chat.how_tip"));
		titleRow.add(how, BorderLayout.EAST);
		left.add(titleRow, BorderLayout.NORTH);
		JScrollPane listScroll = new JScrollPane(list);
		listScroll.setBorder(BorderFactory.createEmptyBorder());
		left.add(listScroll, BorderLayout.CENTER);
		JPanel leftButtons = new JPanel(new MigLayout("insets 8, wrap 2", "[grow, fill][grow, fill]"));
		leftButtons.setOpaque(false);
		leftButtons.add(button("chat.invite", this::inviteDialog));
		leftButtons.add(button("chat.join", this::joinDialog));
		leftButtons.add(button("chat.groups", this::openGroups), "span 2");
		leftButtons.add(button("chat.profile_title", this::profileDialog), "span 2");
		leftButtons.add(button("chat.settings", this::settingsDialog), "span 2");
		onTopBox.setOpaque(false);
		onTopBox.addActionListener(e -> {
			if (manager != null && !syncingUi) {
				manager.setWindowPrefs(manager.notifyEnabled(), onTopBox.isSelected());
				AlwaysOnTopManager.keepOnTop(this, onTopBox.isSelected());
			}
		});
		leftButtons.add(onTopBox, "span 2");
		left.add(leftButtons, BorderLayout.SOUTH);

		input.setLineWrap(true);
		input.setWrapStyleWord(true);
		input.setFont(ChatStyle.body());
		input.setBorder(BorderFactory.createEmptyBorder(6, 4, 6, 4));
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
		input.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				inputChanged();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				inputChanged();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				inputChanged();
			}
		});
		inputScroll.setBorder(BorderFactory.createEmptyBorder());
		inputScroll.setOpaque(false);
		inputScroll.getViewport().setOpaque(false);
		input.setOpaque(false);

		flat(send, ChatStyle.Glyph.SEND, 22, Color.WHITE, I18n.t("chat.send"));
		send.addActionListener(e -> sendInput());
		flat(attach, ChatStyle.Glyph.CLIP, 22, ChatStyle.muted(), I18n.t("chat.attach"));
		attach.addActionListener(e -> attachDialog());
		flat(emoji, ChatStyle.Glyph.SMILE, 22, ChatStyle.muted(), I18n.t("chat.emoji"));
		emoji.addActionListener(e -> new EmojiPicker(this::insertEmoji).show(emoji, 0, -250));
		connect.addActionListener(e -> {
			LinkContact c = list.getSelectedValue();
			if (c != null && manager != null) {
				manager.connectNow(c);
			}
		});
		flat(safety, ChatStyle.Glyph.SHIELD, 22, ChatStyle.muted(), I18n.t("chat.safety"));
		safety.addActionListener(e -> safetyDialog(list.getSelectedValue()));
		flat(details, ChatStyle.Glyph.INFO, 22, ChatStyle.muted(), I18n.t("chat.details"));
		details.addActionListener(e -> detailsDialog(list.getSelectedValue()));
		persistBox.setToolTipText(I18n.t("chat.persist_tip"));
		persistBox.setOpaque(false);
		persistBox.addActionListener(e -> persistToggled());

		header.setFont(header.getFont().deriveFont(Font.BOLD, 15f));
		subtitle.setFont(subtitle.getFont().deriveFont(Font.PLAIN, 12f));
		JPanel top = new JPanel(new MigLayout("insets 8 14 8 10, gapx 10", "[][grow][][][][]", "[]0[]"));
		top.setBackground(ChatStyle.panel());
		avatar.addMouseListener(new java.awt.event.MouseAdapter() {
			@Override
			public void mouseClicked(java.awt.event.MouseEvent e) {
				LinkContact c = list.getSelectedValue();
				final byte[] pic = c == null ? null : c.avatar();
				if (pic != null) {
					final String title = c.name();
					decoder.execute(() -> {
						final BufferedImage img = ChatImages.decode(pic);
						SwingUtilities.invokeLater(() -> {
							if (img != null) {
								ImageViewer.show(LinkChatFrame.this, title, img, null);
							}
						});
					});
				}
			}
		});
		top.add(avatar, "span 1 2");
		top.add(header, "growx, aligny bottom");
		top.add(persistBox, "span 1 2");
		top.add(connect, "span 1 2");
		top.add(safety, "span 1 2");
		top.add(details, "span 1 2, wrap");
		top.add(subtitle, "growx, aligny top");

		JPanel field = new JPanel(new BorderLayout(2, 0)) {
			private static final long serialVersionUID = 1L;

			@Override
			protected void paintComponent(Graphics g) {
				Graphics2D g2 = (Graphics2D) g.create();
				ChatStyle.quality(g2);
				g2.setColor(ChatStyle.mix(ChatStyle.chatBg(), ChatStyle.text(), 0.08));
				g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 24, 24));
				g2.dispose();
			}
		};
		field.setOpaque(false);
		field.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
		field.add(attach, BorderLayout.WEST);
		field.add(inputScroll, BorderLayout.CENTER);
		field.add(emoji, BorderLayout.EAST);
		JPanel sendHolder = new JPanel(new BorderLayout()) {
			private static final long serialVersionUID = 1L;

			@Override
			protected void paintComponent(Graphics g) {
				Graphics2D g2 = (Graphics2D) g.create();
				ChatStyle.quality(g2);
				g2.setColor(ChatStyle.accent());
				g2.fill(new Ellipse2D.Double(0, 0, getWidth() - 1, getHeight() - 1));
				g2.dispose();
			}
		};
		sendHolder.setOpaque(false);
		sendHolder.add(send, BorderLayout.CENTER);
		JPanel bottom = new JPanel(new MigLayout("insets 8 12 10 12, gapx 8", "[grow, fill][42!]", "[bottom]"));
		bottom.setBackground(ChatStyle.chatBg());
		bottom.add(field, "growx, hmin 42");
		bottom.add(sendHolder, "w 42!, h 42!");

		JPanel right = new JPanel(new BorderLayout());
		right.add(top, BorderLayout.NORTH);
		right.add(chatView.scroller(), BorderLayout.CENTER);
		right.add(bottom, BorderLayout.SOUTH);
		installFileDrop(chatView);
		installFileDrop(chatView.scroller());
		installFileDrop(chatView.scroller().getViewport());
		installFileDrop(input);
		installFileDrop(bottom);

		JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
		split.setResizeWeight(0.0);
		split.setDividerLocation(260);
		split.setBorder(BorderFactory.createEmptyBorder());
		JPanel foot = new JPanel(new BorderLayout(10, 0));
		foot.setBorder(BorderFactory.createEmptyBorder(2, 8, 4, 8));
		JLabel beta = new JLabel(I18n.t("chat.beta_short"));
		beta.setToolTipText("<html><body style='width:380px'>" + I18n.t("chat.beta") + "</body></html>");
		beta.setEnabled(false);
		foot.add(status, BorderLayout.CENTER);
		foot.add(beta, BorderLayout.EAST);
		JPanel all = new JPanel(new BorderLayout());
		all.add(split, BorderLayout.CENTER);
		all.add(foot, BorderLayout.SOUTH);
		return all;
	}

	private static void flat(JButton b, ChatStyle.Glyph glyph, int size, Color color, String tip) {
		b.setIcon(ChatStyle.icon(glyph, size, color));
		b.setToolTipText(tip);
		b.setContentAreaFilled(false);
		b.setFocusPainted(false);
		b.setFocusable(false);
		b.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
		b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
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
			updateBadge();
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
		persistBox.setVisible(has);
		send.setEnabled(has);
		attach.setEnabled(has);
		emoji.setEnabled(has);
		input.setEnabled(has);
		if (!has) {
			avatar.setIcon(null);
			header.setText(I18n.t("chat.pick_contact"));
			subtitle.setText(" ");
			return;
		}
		avatar.setIcon(ChatStyle.avatarIcon(c.name(), c.id(), 40, c.avatar()));
		header.setText(c.name() + (c.isVerified() ? "  \u2713" : ""));
		syncingUi = true;
		persistBox.setSelected(c.isPersistent());
		syncingUi = false;
		boolean typing = isTyping(c);
		String text = typing ? I18n.t("chat.typing") : stateText(c.state());
		if (!typing && c.queued() > 0) {
			text += "  -  " + I18n.fmt("chat.queued", c.queued());
		}
		subtitle.setText(text);
		subtitle.setForeground(typing || c.state() == LinkContact.State.ONLINE ? ChatStyle.accent() : ChatStyle.muted());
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
		LinkContact c = list.getSelectedValue();
		if (c == null) {
			chatView.clear();
			return;
		}
		List<ChatMessage> all = chats.containsKey(c.id()) ? chats.get(c.id()) : Collections.<ChatMessage>emptyList();
		chatView.show(all.size() > MAX_SHOWN ? all.subList(all.size() - MAX_SHOWN, all.size()) : all);
		chatView.setTyping(isTyping(c));
	}

	private ChatMessage remember(LinkContact c, ChatMessage m) {
		List<ChatMessage> lines = chats.get(c.id());
		if (lines == null) {
			lines = new ArrayList<ChatMessage>();
			chats.put(c.id(), lines);
		}
		lines.add(m);
		if (c == list.getSelectedValue()) {
			chatView.append(m);
		}
		list.repaint();
		return m;
	}

	// --------------------------------------------------------------------------------------- sending

	private void inputChanged() {
		LinkContact c = list.getSelectedValue();
		if (c == null || manager == null) {
			return;
		}
		final LinkSessionManager m = manager;
		final LinkContact to = c;
		boolean has = !input.getText().isEmpty();
		long now = System.currentTimeMillis();
		if (has && now - typingSentAt > 3000) {
			typingSentAt = now;
			sender.execute(() -> m.sendTyping(to, true));
		} else if (!has && typingSentAt != 0) {
			typingSentAt = 0;
			sender.execute(() -> m.sendTyping(to, false));
		}
	}

	private void insertEmoji(String emojiText) {
		input.replaceSelection(emojiText);
		input.requestFocusInWindow();
	}

	void sendInput() {
		final LinkContact c = list.getSelectedValue();
		String text = input.getText().trim();
		if (c == null || text.isEmpty() || manager == null) {
			return;
		}
		if (text.length() > MAX_TEXT_CHARS) {
			status.warn(I18n.fmt("chat.too_long", MAX_TEXT_CHARS));
			return;
		}
		typingSentAt = 0;
		input.setText("");
		final ChatMessage m = remember(c, new ChatMessage(true, System.currentTimeMillis(), text, null));
		final LinkSessionManager mgr = manager;
		sender.execute(() -> {
			boolean left = mgr.send(c, m.text);
			if (!left) {
				SwingUtilities.invokeLater(() -> {
					m.queued = true;
					chatView.changed(m);
				});
			}
		});
		maybeAutosave(c);
	}

	/** The paper clip: pick files and send them at once (picking them is the confirmation). */
	private void attachDialog() {
		LinkContact c = list.getSelectedValue();
		if (c == null) {
			return;
		}
		if (!canSendFiles(c)) {
			return;
		}
		JFileChooser chooser = new NativeFileChooser();
		chooser.setMultiSelectionEnabled(true);
		chooser.setDialogTitle(I18n.t("chat.attach"));
		if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
			sendFiles(c, java.util.Arrays.asList(chooser.getSelectedFiles()));
		} // else cancelled by user
	}

	/** Files dropped on the chat: ask first, then send. */
	private void confirmAndSend(List<File> files) {
		LinkContact c = list.getSelectedValue();
		if (c == null || files.isEmpty() || !canSendFiles(c)) {
			return;
		}
		StringBuilder names = new StringBuilder("<ul>");
		int n = 0;
		for (File f : files) {
			if (f.isFile()) {
				names.append("<li>").append(escape(f.getName())).append(" (").append(ChatStyle.size(f.length())).append(")</li>");
				n++;
			}
		}
		names.append("</ul>");
		if (n == 0) {
			return;
		}
		JLabel text = new JLabel("<html><body style='width:380px'>" + I18n.fmt("chat.send_files_text", escape(c.name())) + names + "</body></html>");
		if (JOptionPane.showConfirmDialog(this, text, I18n.t("chat.send_files_title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.OK_OPTION) {
			sendFiles(c, files);
		} // else cancelled by user
	}

	/** Files go only to a contact who is online and new enough: said before the file is chosen, not after. */
	private boolean canSendFiles(LinkContact c) {
		if (manager == null) {
			return false;
		}
		if (c.state() != LinkContact.State.ONLINE) {
			status.warn(I18n.fmt("chat.file_offline", c.name()));
			return false;
		}
		if (c.peerLevel() < LinkFiles.LEVEL) {
			status.warn(I18n.fmt("chat.file_old_peer", c.name()));
			return false;
		}
		return true;
	}

	private void sendFiles(final LinkContact c, List<File> files) {
		if (!canSendFiles(c)) {
			return;
		}
		for (final File file : files) {
			if (!file.isFile()) {
				continue;
			}
			if (file.length() > LinkFiles.MAX_FILE_BYTES) {
				status.warn(I18n.fmt("chat.file_too_big", file.getName()));
				continue;
			}
			final ChatMessage m = new ChatMessage(true, System.currentTimeMillis(), "", file.getName());
			m.transferring = true;
			m.total = file.length();
			remember(c, m);
			final LinkSessionManager mgr = manager;
			transfers.execute(() -> {
				try {
					byte[] data = Files.readAllBytes(file.toPath());
					m.data = data;
					m.total = data.length;
					prepareThumb(m, false);
					SwingUtilities.invokeLater(() -> chatView.changed(m));
					mgr.sendFile(c, file.getName(), data, done -> {
						m.done = done;
						repaintLater(m);
					});
					m.done = m.total;
				} catch (IOException e) {
					m.error = e.getMessage() == null ? "error" : e.getMessage();
				}
				m.transferring = false;
				SwingUtilities.invokeLater(() -> {
					chatView.changed(m);
					maybeAutosave(c);
				});
			});
		}
	}

	private void repaintLater(final ChatMessage m) {
		if (m.repaintPending.compareAndSet(false, true)) {
			SwingUtilities.invokeLater(() -> {
				m.repaintPending.set(false);
				chatView.changed(m);
			});
		}
	}

	/** Decodes the picture of a file (when it is one), here or on the picture thread; the bubble is redrawn after. */
	private void prepareThumb(final ChatMessage m, boolean inBackground) {
		if (m.decodeStarted || m.data == null) {
			return;
		}
		if (inBackground) {
			decoder.execute(() -> {
				prepareThumb(m, false);
				SwingUtilities.invokeLater(() -> chatView.changed(m));
			});
			return;
		}
		m.decodeStarted = true;
		BufferedImage img = ChatImages.decode(m.data);
		if (img != null) {
			m.thumb = ChatImages.fit(img, 320, 260);
		}
	}

	private void installFileDrop(final JComponent target) {
		final DropTarget original = target.getDropTarget();
		target.setDropTarget(new DropTarget(target, DnDConstants.ACTION_COPY, null, true) {
			private static final long serialVersionUID = 1L;

			private boolean files(DropTargetDragEvent e) {
				return e.isDataFlavorSupported(DataFlavor.javaFileListFlavor) && list.getSelectedValue() != null;
			}

			@Override
			public synchronized void dragEnter(DropTargetDragEvent e) {
				if (files(e)) {
					e.acceptDrag(DnDConstants.ACTION_COPY);
				} else if (original != null) {
					original.dragEnter(e);
				} else {
					e.rejectDrag();
				}
			}

			@Override
			public synchronized void dragOver(DropTargetDragEvent e) {
				if (files(e)) {
					e.acceptDrag(DnDConstants.ACTION_COPY);
				} else if (original != null) {
					original.dragOver(e);
				} else {
					e.rejectDrag();
				}
			}

			@Override
			public synchronized void dropActionChanged(DropTargetDragEvent e) {
				if (!files(e) && original != null) {
					original.dropActionChanged(e);
				}
			}

			@Override
			public synchronized void dragExit(DropTargetEvent e) {
				if (original != null) {
					original.dragExit(e);
				}
			}

			@Override
			@SuppressWarnings("unchecked")
			public synchronized void drop(DropTargetDropEvent e) {
				if (e.isDataFlavorSupported(DataFlavor.javaFileListFlavor) && list.getSelectedValue() != null) {
					try {
						e.acceptDrop(DnDConstants.ACTION_COPY);
						final List<File> dropped = (List<File>) e.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
						e.dropComplete(true);
						SwingUtilities.invokeLater(() -> confirmAndSend(dropped));
					} catch (UnsupportedFlavorException | IOException ex) {
						e.dropComplete(false);
					}
				} else if (original != null) {
					original.drop(e);
				} else {
					e.rejectDrop();
				}
			}
		});
	}

	// --------------------------------------------------------------------------------------- typing

	private boolean isTyping(LinkContact c) {
		Long until = typingUntil.get(c.id());
		return until != null && until > System.currentTimeMillis();
	}

	private void expireTyping() {
		LinkContact c = list.getSelectedValue();
		if (c != null && !isTyping(c) && typingUntil.remove(c.id()) != null) {
			updateHeader();
			chatView.setTyping(false);
		}
	}

	// ----------------------------------------------------------------------------------------- actions

	@Override
	public void openImage(final ChatMessage m) {
		final byte[] data = m.data;
		if (data == null) {
			return;
		}
		setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
		decoder.execute(() -> {
			final BufferedImage img = ChatImages.decode(data);
			SwingUtilities.invokeLater(() -> {
				setCursor(Cursor.getDefaultCursor());
				if (img != null) {
					ImageViewer.show(this, m.fileName, img, () -> save(m));
				}
			});
		});
	}

	/** Writes the decrypted file where the user chooses: it is the only way a received file reaches the disk. */
	@Override
	public void save(ChatMessage m) {
		byte[] data = m.data;
		if (data == null) {
			return;
		}
		JFileChooser chooser = new NativeFileChooser();
		chooser.setDialogTitle(I18n.t(m.thumb != null ? "chat.menu_save_image" : "chat.menu_save_file"));
		chooser.setSelectedFile(new File(LinkFiles.safeName(m.fileName)));
		if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
			return; // cancelled by user
		}
		File target = chooser.getSelectedFile();
		if (target.exists() && JOptionPane.showConfirmDialog(this, I18n.fmt("chat.overwrite", target.getName()), I18n.t("chat.title"),
				JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
			return; // cancelled by user
		}
		try {
			Files.write(target.toPath(), data);
			status.ok(I18n.fmt("chat.saved_to", target.getAbsolutePath()));
		} catch (IOException e) {
			status.error(I18n.fmt("chat.save_failed", e.getMessage()));
		}
	}

	@Override
	public void copy(ChatMessage m) {
		if (!m.isFile()) {
			Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(m.text), null);
			return;
		}
		final byte[] data = m.data;
		decoder.execute(() -> {
			final BufferedImage img = ChatImages.decode(data);
			if (img != null) {
				SwingUtilities.invokeLater(() -> Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new Transferable() {
					@Override
					public DataFlavor[] getTransferDataFlavors() {
						return new DataFlavor[] { DataFlavor.imageFlavor };
					}

					@Override
					public boolean isDataFlavorSupported(DataFlavor flavor) {
						return DataFlavor.imageFlavor.equals(flavor);
					}

					@Override
					public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
						if (!isDataFlavorSupported(flavor)) {
							throw new UnsupportedFlavorException(flavor);
						}
						return img;
					}
				}, null));
			}
		});
	}

	// -------------------------------------------------------------------------------------- the events

	@Override
	public void stateChanged(final LinkContact contact) {
		SwingUtilities.invokeLater(() -> {
			list.repaint();
			if (contact.queued() > 0) {
				markWaiting(contact);
			}
			if (contact.queued() == 0) {
				List<ChatMessage> lines = chats.get(contact.id());
				if (lines != null) {
					for (ChatMessage m : lines) {
						if (m.queued) {
							m.queued = false;
							chatView.changed(m);
						}
					}
				}
			}
			if (contact == list.getSelectedValue()) {
				updateHeader();
			}
		});
	}

	/**
	 * After a restart the queue comes back from the saved state: show each waiting text as "not sent yet" (marking the line of the
	 * saved history when there is one, adding it when there is not).
	 */
	private void markWaiting(LinkContact contact) {
		List<String> waiting = contact.queuedTexts();
		List<ChatMessage> lines = chats.get(contact.id());
		List<String> missing = new ArrayList<String>(waiting);
		if (lines != null) {
			for (ChatMessage m : lines) {
				if (m.mine && m.queued && !m.isFile()) {
					missing.remove(m.text);
				}
			}
			for (int i = lines.size() - 1; i >= 0 && !missing.isEmpty(); i--) {
				ChatMessage m = lines.get(i);
				if (m.mine && !m.queued && !m.isFile() && missing.remove(m.text)) {
					m.queued = true;
					chatView.changed(m);
				}
			}
		}
		for (String text : missing) {
			ChatMessage m = remember(contact, new ChatMessage(true, System.currentTimeMillis(), text, null));
			m.queued = true;
			chatView.changed(m);
		}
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
	public void profileChanged(LinkContact contact, String oldName, String newName) {
		SwingUtilities.invokeLater(() -> status.ok(I18n.fmt("chat.profile_changed", oldName, newName)));
	}

	/** The window title carries my own public name, as my contacts see it */
	private void updateTitle() {
		String mine = manager == null ? "" : manager.profileName();
		setTitle(mine.isEmpty() ? I18n.t("chat.title") : I18n.fmt("chat.title_named", mine));
	}

	@Override
	public void messageReceived(final LinkContact contact, final String text, final long timeMillis) {
		SwingUtilities.invokeLater(() -> {
			typingUntil.remove(contact.id());
			remember(contact, new ChatMessage(false, timeMillis, text, null));
			if (contact == list.getSelectedValue()) {
				chatView.setTyping(false);
				updateHeader();
			}
			if (contact != list.getSelectedValue() || !isActive()) {
				countUnread(contact); // the open chat counts too while the window is behind: cleared when it comes to the front
			}
			notifyIncoming(contact, text);
			maybeAutosave(contact);
		});
	}

	@Override
	public void messageDeleted(final LinkContact contact, final byte[] tag) {
		SwingUtilities.invokeLater(() -> {
			List<ChatMessage> lines = chats.get(contact.id());
			for (int i = lines == null ? -1 : lines.size() - 1; i >= 0; i--) {
				ChatMessage m = lines.get(i);
				if (!m.mine && !m.isFile() && java.util.Arrays.equals(LinkSessionManager.textTag(m.text), tag)) {
					removeLine(contact, m);
					return;
				}
			}
		});
	}

	@Override
	public boolean canDelete(ChatMessage m) {
		return m.mine && manager != null;
	}

	@Override
	public boolean canDeleteEveryone(ChatMessage m) {
		LinkContact c = list.getSelectedValue();
		return m.mine && !m.isFile() && !m.queued && c != null && c.state() == LinkContact.State.ONLINE;
	}

	@Override
	public void delete(ChatMessage m, boolean everyone) {
		final LinkContact c = list.getSelectedValue();
		if (c == null || manager == null) {
			return;
		}
		if (everyone) {
			final String text = m.text;
			final LinkSessionManager mgr = manager;
			sender.execute(() -> mgr.sendDelete(c, text));
		}
		removeLine(c, m);
	}

	/** Takes a line out of a conversation; a saved conversation is written again without it. */
	private void removeLine(LinkContact c, ChatMessage m) {
		List<ChatMessage> lines = chats.get(c.id());
		if (lines == null || !lines.remove(m)) {
			return;
		}
		if (c.isPersistent() && history != null && history.exists(c.id())) {
			final List<ChatMessage> keep = new ArrayList<ChatMessage>();
			for (ChatMessage x : lines) {
				if (!x.transferring && x.error == null && (!x.isFile() || x.data != null)) {
					x.saving = true;
					keep.add(x);
				}
			}
			final List<LinkHistory.Entry> entries = entries(keep);
			final LinkHistory h = history;
			final String id = c.id();
			saver.execute(() -> {
				String error = null;
				try {
					h.delete(id);
					h.append(id, entries, null);
				} catch (IOException | CryptoException e) {
					error = e.getMessage();
				}
				final String failure = error;
				SwingUtilities.invokeLater(() -> {
					for (ChatMessage x : keep) {
						x.saving = false;
						x.persisted = failure == null;
					}
					if (failure != null) {
						status.error(I18n.fmt("chat.save_failed", failure));
					}
				});
			});
		}
		if (c == list.getSelectedValue()) {
			renderConversation();
		}
		list.repaint();
	}

	private void countUnread(LinkContact contact) {
		Integer n = unread.get(contact.id());
		unread.put(contact.id(), n == null ? 1 : n + 1);
		list.repaint();
		updateBadge();
	}

	/** The window icon (so the taskbar button) carries a red dot while something is unread. */
	private void updateBadge() {
		boolean badge = attention || !unread.isEmpty();
		if (badge == badged) {
			return;
		}
		badged = badge;
		setIconImages(java.util.Arrays.asList(badge ? ChatIcon.imageWithBadge(16) : ChatIcon.image(16), badge ? ChatIcon.imageWithBadge(32) : ChatIcon.image(32),
				badge ? ChatIcon.imageWithBadge(64) : ChatIcon.image(64)));
	}

	/** A new line arrived: when the window is not in front, the button flashes and a pop-up shows who wrote. */
	private void notifyIncoming(final LinkContact contact, String preview) {
		if (manager == null || isActive()) {
			return;
		}
		attention = true;
		updateBadge();
		if (manager.notifyEnabled()) {
			ChatAttention.flash(this);
			ChatAttention.toast(this, contact.name(), preview, () -> {
				setExtendedState(getExtendedState() & ~java.awt.Frame.ICONIFIED);
				toFront();
				list.setSelectedValue(contact, true);
			});
		}
	}

	@Override
	public void typing(final LinkContact contact, final boolean isTyping) {
		SwingUtilities.invokeLater(() -> {
			if (isTyping) {
				typingUntil.put(contact.id(), System.currentTimeMillis() + 6000);
			} else {
				typingUntil.remove(contact.id());
			}
			if (contact == list.getSelectedValue()) {
				updateHeader();
				chatView.setTyping(isTyping);
			}
		});
	}

	@Override
	public void fileProgress(final LinkContact contact, final int id, boolean incoming, final String name, final long done, final long total) {
		SwingUtilities.invokeLater(() -> {
			String key = contact.id() + "/" + id;
			ChatMessage m = incomingFiles.get(key);
			if (m == null) {
				m = new ChatMessage(false, System.currentTimeMillis(), "", name);
				m.transferring = true;
				m.total = total;
				incomingFiles.put(key, m);
				remember(contact, m);
				if (contact != list.getSelectedValue()) {
					countUnread(contact);
				}
			}
			m.done = done;
			chatView.changed(m);
		});
	}

	@Override
	public void fileFinished(final LinkContact contact, final int id, boolean incoming, final String name, final byte[] data, final String error, final long timeMillis) {
		SwingUtilities.invokeLater(() -> {
			String key = contact.id() + "/" + id;
			ChatMessage m = incomingFiles.remove(key);
			if (m == null) {
				m = new ChatMessage(false, timeMillis, "", name);
				remember(contact, m);
				if (contact != list.getSelectedValue()) {
					countUnread(contact);
				}
			}
			m.transferring = false;
			if (data != null) {
				m.data = data;
				m.total = data.length;
				m.done = data.length;
				prepareThumb(m, true);
			} else {
				m.error = error == null ? "error" : error;
			}
			chatView.changed(m);
			if (data != null && incoming) {
				if (contact != list.getSelectedValue() || !isActive()) {
					countUnread(contact);
				}
				notifyIncoming(contact, "\uD83D\uDCCE " + name);
			}
			maybeAutosave(contact);
		});
	}

	@Override
	public void contactRequest(final LinkSessionManager.ContactRequest request) {
		SwingUtilities.invokeLater(() -> {
			String name = requestPrompt.apply(request);
			if (name != null) {
				request.accept(name, requestViaServer);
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
		RoutingChoice routing = new RoutingChoice(false);
		form.add(routing, "gaptop 10");
		requestViaServer = false;
		toFront();
		ChatStyle.cursors(form);
		int answer = JOptionPane.showOptionDialog(this, form, I18n.t("chat.request_title"), JOptionPane.DEFAULT_OPTION,
				JOptionPane.QUESTION_MESSAGE, null, new Object[] { I18n.t("chat.accept"), I18n.t("chat.reject") }, I18n.t("chat.reject"));
		requestViaServer = answer == 0 && routing.viaServer();
		return answer == 0 ? name.getText() : null;
	}

	@Override
	public void groupsChanged() {
		GroupChatFrame g = GroupChatFrame.current();
		if (g != null) {
			g.groupsChanged();
		}
	}

	@Override
	public void groupUpdated(String groupIdHex, int added) {
		GroupChatFrame g = GroupChatFrame.current();
		if (g != null) {
			g.groupUpdated(groupIdHex, added);
		} else if (added > 0) {
			SwingUtilities.invokeLater(() -> status.setText(I18n.t("chat.group_news")));
		}
	}

	@Override
	public void groupJoinOffer(final screept.crypter.link.LinkGroups.JoinOffer offer) {
		SwingUtilities.invokeLater(() -> GroupChatFrame.offerDialog(this, manager.groups(), offer));
	}

	@Override
	public void upnpResult(boolean ok, String publicAddress) {
		SwingUtilities.invokeLater(() -> {
			if (!ok) {
				status.warn(I18n.t("chat.upnp_failed"));
			} else {
				status.ok(publicAddress == null ? I18n.t("chat.upnp_ok_noaddr") : I18n.fmt("chat.upnp_ok", publicAddress));
			}
		});
	}

	@Override
	public void problem(String message) {
		SwingUtilities.invokeLater(() -> status.error(message));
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
		ChatStyle.cursors(form);
		if (JOptionPane.showConfirmDialog(this, form, I18n.t("chat.safety_title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
			manager.setVerified(c, verified.isSelected());
		}
	}

	private void detailsDialog(LinkContact c) {
		if (c == null) {
			return;
		}
		JTextField name = new JTextField(c.name(), 24);
		name.setToolTipText(I18n.t("chat.details_name_tip"));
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
		RoutingChoice routing = new RoutingChoice(c.viaServer());
		form.add(routing, "span 2, gaptop 10");
		Object[] options = { I18n.t("chat.save"), I18n.t("chat.details_remove"), I18n.t("chat.cancel") };
		ChatStyle.cursors(form);
		int answer = JOptionPane.showOptionDialog(this, form, I18n.t("chat.details_title"), JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
		if (answer == 0) {
			manager.rename(c, name.getText());
			manager.setAddresses(c, splitList(addr.getText()), relay.getText().trim());
			manager.setViaServer(c, routing.viaServer());
		} else if (answer == 1 && JOptionPane.showConfirmDialog(this, I18n.fmt("chat.details_remove_confirm", c.name()), I18n.t("chat.details_title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.OK_OPTION) {
			manager.remove(c);
			forgetConversation(c);
		}
	}

	/** Right click on a contact: its details, or remove it together with its conversation */
	private void contactMenu(java.awt.event.MouseEvent e) {
		int index = list.locationToIndex(e.getPoint());
		if (!e.isPopupTrigger() || index < 0 || !list.getCellBounds(index, index).contains(e.getPoint())) {
			return;
		}
		list.setSelectedIndex(index);
		final LinkContact c = model.get(index);
		javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
		javax.swing.JMenuItem info = new javax.swing.JMenuItem(I18n.t("chat.details_title"));
		info.addActionListener(a -> detailsDialog(c));
		javax.swing.JMenuItem remove = new javax.swing.JMenuItem(I18n.t("chat.details_remove"));
		remove.addActionListener(a -> {
			if (JOptionPane.showConfirmDialog(this, I18n.fmt("chat.details_remove_confirm", c.name()), I18n.t("chat.details_title"),
					JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.OK_OPTION) {
				manager.remove(c);
				forgetConversation(c);
			}
		});
		menu.add(info);
		menu.add(remove);
		menu.show(list, e.getX(), e.getY());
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

	/** My name and picture, as my contacts see them. */
	private void profileDialog() {
		if (manager == null) {
			return;
		}
		final JTextField myName = new JTextField(manager.profileName(), 24);
		final byte[][] pic = { manager.profileAvatar() };
		final JLabel preview = new JLabel();
		final Runnable showPic = () -> preview.setIcon(ChatStyle.avatarIcon(myName.getText().trim().isEmpty() ? "?" : myName.getText().trim(), "me", 64, pic[0]));
		showPic.run();
		JButton choose = new JButton(I18n.t("chat.profile_choose"));
		choose.addActionListener(e -> {
			JFileChooser chooser = new NativeFileChooser();
			chooser.setDialogTitle(I18n.t("chat.profile_pic"));
			if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
				try {
					byte[] ready = ChatImages.profilePicture(java.nio.file.Files.readAllBytes(chooser.getSelectedFile().toPath()), LinkSessionManager.MAX_AVATAR_BYTES);
					if (ready != null) {
						pic[0] = ready;
						showPic.run();
					} else {
						status.warn(I18n.t("chat.profile_pic_bad"));
					}
				} catch (IOException ex) {
					status.warn(String.valueOf(ex.getMessage()));
				}
			} // else cancelled by user
		});
		JButton clear = new JButton(I18n.t("chat.profile_remove"));
		clear.addActionListener(e -> {
			pic[0] = null;
			showPic.run();
		});
		JPanel form = new JPanel(new MigLayout("insets 0, wrap 1", "[grow, fill]"));
		form.add(new JLabel(I18n.t("chat.profile_name")));
		form.add(myName);
		JPanel picRow = new JPanel(new MigLayout("insets 0", "[][][]"));
		picRow.setOpaque(false);
		picRow.add(preview);
		picRow.add(choose);
		picRow.add(clear);
		form.add(picRow, "gaptop 8");
		form.add(new JLabel("<html><body style='width:380px'>" + I18n.t("chat.profile_hint") + "</body></html>"), "gaptop 6");
		ChatStyle.cursors(form);
		if (JOptionPane.showConfirmDialog(this, form, I18n.t("chat.profile_title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
			return; // cancelled by user
		}
		manager.setProfile(myName.getText(), pic[0]);
		updateTitle();
	}

	private void settingsDialog() {
		JTextField port = new JTextField(String.valueOf(manager.savedPort()), 8);
		JTextField relay = new JTextField(manager.relay(), 24);
		JTextField socks = new JTextField(manager.socksProxy(), 24);
		JCheckBox upnp = new JCheckBox(I18n.t("chat.settings_upnp"), manager.upnpEnabled());
		JTextField serverUrl = new JTextField(manager.serverUrl(), 24);
		javax.swing.JPasswordField serverCode = new javax.swing.JPasswordField(manager.serverCode(), 24);
		JTextField serverUser = new JTextField(manager.serverUsername(), 24);
		JCheckBox serverShare = new JCheckBox(I18n.t("chat.server_share"), manager.serverShareAddress());
		final JCheckBox notify = new JCheckBox(I18n.t("chat.settings_notify"), manager.notifyEnabled());
		JPanel form = new JPanel(new MigLayout("insets 0, wrap 1", "[grow, fill]"));
		form.add(notify);
		form.add(new JLabel(I18n.t("chat.settings_port")), "gaptop 6");
		form.add(port, "w 100!");
		form.add(new JLabel(I18n.t("chat.settings_relay")), "gaptop 6");
		form.add(relay);
		form.add(new JLabel(I18n.t("chat.settings_socks")), "gaptop 6");
		form.add(socks);
		form.add(upnp, "gaptop 6");
		JLabel serverTitle = new JLabel(I18n.t("chat.server_title"));
		serverTitle.setFont(serverTitle.getFont().deriveFont(java.awt.Font.BOLD));
		form.add(serverTitle, "gaptop 14");
		form.add(new JLabel(I18n.t("chat.server_url")), "gaptop 4");
		form.add(serverUrl);
		form.add(new JLabel(I18n.t("chat.server_code")), "gaptop 6");
		form.add(serverCode);
		form.add(new JLabel(I18n.t("chat.server_user")), "gaptop 6");
		form.add(serverUser);
		form.add(serverShare, "gaptop 6");
		form.add(new JLabel("<html><body style='width:380px'>" + I18n.t("chat.server_hint") + "</body></html>"), "gaptop 6");
		if (manager.serverEnabled() && !manager.serverStatus().isEmpty()) {
			form.add(new JLabel("<html><body style='width:380px'>" + I18n.fmt("chat.server_status", manager.serverStatus()).replace("&", "&amp;").replace("<", "&lt;") + "</body></html>"), "gaptop 4");
		}
		form.add(new JLabel("<html><body style='width:380px'>" + I18n.t("chat.settings_hint") + "</body></html>"), "gaptop 10");
		ChatStyle.cursors(form);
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
		manager.setWindowPrefs(notify.isSelected(), manager.alwaysOnTop());
		String wantedUser = serverUser.getText().trim().toLowerCase(java.util.Locale.ROOT);
		if (!wantedUser.isEmpty() && !wantedUser.matches("[a-z0-9][a-z0-9._-]{2,23}")) {
			JOptionPane.showMessageDialog(this, I18n.t("chat.server_bad_user"), I18n.t("chat.settings_title"), JOptionPane.WARNING_MESSAGE);
			wantedUser = "";
		}
		if (!manager.saveServerSettings(serverUrl.getText(), new String(serverCode.getPassword()), wantedUser, serverShare.isSelected())) {
			JOptionPane.showMessageDialog(this, I18n.t("chat.server_bad_url"), I18n.t("chat.settings_title"), JOptionPane.WARNING_MESSAGE);
		} else if (manager.serverEnabled() && !wantedUser.isEmpty()) {
			// the user name is first come, first served at the server: ask now, not at the next round
			final LinkSessionManager m = manager;
			new javax.swing.SwingWorker<String, Void>() {
				@Override
				protected String doInBackground() {
					return m.serverCheck();
				}

				@Override
				protected void done() {
					try {
						String result = get();
						if (!"ok".equals(result)) {
							JOptionPane.showMessageDialog(LinkChatFrame.this, I18n.fmt("chat.server_check_failed", result), I18n.t("chat.settings_title"), JOptionPane.WARNING_MESSAGE);
						}
					} catch (Exception ignored) {
						// the status line shows the problem
					}
				}
			}.execute();
		}
	}

	private void openGroups() {
		if (manager != null) {
			GroupChatFrame.open(this, manager);
		}
	}

	private void inviteDialog() {
		inviteDialog(null);
	}

	/** @param groupId the group to invite to, or null for a single contact (the dialog lets the user change it) */
	void inviteDialog(final String groupId) {
		final JDialog d = new JDialog(this, I18n.t("chat.invite_title"), true);
		final java.util.List<String> targets = new ArrayList<String>();
		final JComboBox<String> target = new JComboBox<String>();
		final Runnable fillTargets = () -> {
			target.removeAllItems();
			targets.clear();
			target.addItem(I18n.t("chat.invite_target_contact"));
			targets.add(null);
			for (String id : manager.groups().ids()) {
				if (!manager.groups().isJoining(id) && Boolean.TRUE.equals(manager.groups().with(id, n -> n.isMember()))) {
					target.addItem(I18n.fmt("chat.invite_target_group", manager.groups().title(id)));
					targets.add(id);
				}
			}
			target.addItem(I18n.t("chat.invite_target_new"));
			targets.add("");
		};
		fillTargets.run();
		if (groupId != null && targets.contains(groupId)) {
			target.setSelectedIndex(targets.indexOf(groupId));
		}
		target.addActionListener(e -> {
			int i = target.getSelectedIndex();
			if (i >= 0 && "".equals(targets.get(i))) {
				String name = JOptionPane.showInputDialog(d, I18n.t("chat.group_new_name"), I18n.t("chat.group_new"), JOptionPane.PLAIN_MESSAGE);
				String created = null;
				if (name != null && !name.trim().isEmpty()) {
					try {
						created = manager.groups().create(name.trim(), manager.profileName().isEmpty() ? System.getProperty("user.name", "me") : manager.profileName());
					} catch (java.io.IOException | CryptoException ex) {
						JOptionPane.showMessageDialog(d, String.valueOf(ex.getMessage()), I18n.t("chat.group_title"), JOptionPane.WARNING_MESSAGE);
					}
				}
				fillTargets.run();
				target.setSelectedIndex(created != null && targets.contains(created) ? targets.indexOf(created) : 0);
			}
		});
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
			String group = targets.get(Math.max(0, target.getSelectedIndex()));
			LinkInvite inv;
			String shown;
			if (group == null || group.isEmpty()) {
				inv = manager.createInvite(viaRelay.isSelected(), splitList(lastAddress), (Integer) minutes.getSelectedItem());
				shown = inv.toText();
			} else {
				try {
					screept.crypter.group.GroupInvite gi = manager.groups().invite(group, viaRelay.isSelected(), splitList(lastAddress),
							(Integer) minutes.getSelectedItem());
					inv = LinkInvite.parse(gi.linkInvite());
					shown = gi.toText();
				} catch (java.io.IOException | CryptoException ex) {
					state.setText(String.valueOf(ex.getMessage()));
					return;
				}
			}
			current[0] = inv;
			text.setText(shown);
			qr.setText(shown);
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
		form.add(new JLabel(I18n.t("chat.invite_target")), "span 2");
		form.add(target, "span 2");
		form.add(new JLabel(I18n.t("chat.invite_address")), "span 2, gaptop 6");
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
		ChatStyle.cursors(form);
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
		final RoutingChoice routing = new RoutingChoice(false);
		connectButton.addActionListener(e -> {
			connectButton.setEnabled(false);
			result.setText(I18n.t("chat.join_connecting"));
			final LinkSessionManager m = manager;
			final boolean viaServer = routing.viaServer();
			new SwingWorker<LinkContact, Void>() {
				@Override
				protected LinkContact doInBackground() throws Exception {
					return m.acceptInvite(text.getText(), viaServer);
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
		form.add(routing, "gaptop 8");
		form.add(connectButton, "gaptop 6");
		form.add(result);
		ChatStyle.cursors(form);
		d.setContentPane(form);
		DialogFit.apply(d, this);
		d.setVisible(true);
	}

	// ------------------------------------------------------------------------------------- list cells

	/** Avatar with the state dot, name, the last line, its time and the number of unread messages. */
	private final class ContactCell extends JPanel implements javax.swing.ListCellRenderer<LinkContact> {
		private static final long serialVersionUID = 1L;
		private LinkContact contact;
		private boolean selected;

		ContactCell() {
			setOpaque(false);
		}

		@Override
		public Component getListCellRendererComponent(JList<? extends LinkContact> l, LinkContact value, int index, boolean sel, boolean focus) {
			contact = value;
			selected = sel;
			return this;
		}

		@Override
		protected void paintComponent(Graphics g) {
			if (contact == null) {
				return;
			}
			Graphics2D g2 = (Graphics2D) g.create();
			ChatStyle.quality(g2);
			int w = getWidth();
			int h = getHeight();
			Color selectedBg = ChatStyle.mix(ChatStyle.panel(), ChatStyle.accent(), 0.55);
			if (selected) {
				g2.setColor(selectedBg);
				g2.fill(new RoundRectangle2D.Double(6, 2, w - 12, h - 4, 14, 14));
			}
			int d = 44;
			int y = (h - d) / 2;
			ChatStyle.avatar(g2, 14, y, d, contact.name(), contact.id(), contact.avatar());
			Color dot = contact.state() == LinkContact.State.ONLINE ? GREEN : contact.state() == LinkContact.State.CONNECTING ? ORANGE : GREY;
			g2.setColor(selected ? selectedBg : ChatStyle.panel());
			g2.fill(new Ellipse2D.Double(14 + d - 14, y + d - 14, 14, 14));
			g2.setColor(dot);
			g2.fill(new Ellipse2D.Double(14 + d - 12, y + d - 12, 10, 10));
			Integer n = unread.get(contact.id());
			List<ChatMessage> lines = chats.get(contact.id());
			ChatMessage last = lines == null || lines.isEmpty() ? null : lines.get(lines.size() - 1);
			Color fg = selected ? Color.WHITE : ChatStyle.text();
			Color sub = selected ? new Color(255, 255, 255, 190) : ChatStyle.mix(ChatStyle.text(), ChatStyle.panel(), 0.45);
			int tx = 14 + d + 12;
			int right = w - 14;
			String time = last == null ? "" : new SimpleDateFormat("HH:mm").format(new Date(last.time));
			g2.setFont(ChatStyle.small());
			FontMetrics small = g2.getFontMetrics();
			g2.setColor(sub);
			g2.drawString(time, right - small.stringWidth(time), y + 16);
			int badge = 0;
			if (n != null) {
				String s = String.valueOf(n);
				badge = Math.max(20, small.stringWidth(s) + 12);
				g2.setColor(selected ? Color.WHITE : ChatStyle.accent());
				g2.fill(new RoundRectangle2D.Double(right - badge, y + d - 20, badge, 20, 20, 20));
				g2.setColor(selected ? ChatStyle.accent() : Color.WHITE);
				g2.drawString(s, right - badge + (badge - small.stringWidth(s)) / 2, y + d - 6);
			}
			g2.setFont(ChatStyle.body().deriveFont(Font.BOLD));
			FontMetrics fm = g2.getFontMetrics();
			g2.setColor(fg);
			g2.drawString(clip(contact.name() + (contact.isVerified() ? "  \u2713" : ""), fm, right - tx - small.stringWidth(time) - 8), tx, y + 16);
			g2.setFont(ChatStyle.small().deriveFont(ChatStyle.small().getSize2D() + 1f));
			fm = g2.getFontMetrics();
			g2.setColor(sub);
			String preview = last == null ? stateText(contact.state()) : (last.mine ? I18n.t("chat.me") + ": " : "") + last.preview();
			g2.drawString(clip(preview, fm, right - tx - (badge > 0 ? badge + 6 : 0)), tx, y + d - 6);
			g2.dispose();
		}

		private String clip(String s, FontMetrics fm, int width) {
			if (fm.stringWidth(s) <= width) {
				return s;
			}
			String cut = s;
			while (cut.length() > 1 && fm.stringWidth(cut + "...") > width) {
				cut = cut.substring(0, cut.length() - 1);
			}
			return cut + "...";
		}

		@Override
		public Dimension getPreferredSize() {
			return new Dimension(200, 64);
		}
	}
	/**
	 * Per-chat choice between pure peer to peer and "also through the SCPT Link Server", with what each means for privacy. The
	 * server option needs a server in the settings; selecting it shows a warning with an icon.
	 */
	private final class RoutingChoice extends JPanel {
		private static final long serialVersionUID = 1L;
		private final javax.swing.JRadioButton direct = new javax.swing.JRadioButton(I18n.t("chat.route_p2p"));
		private final javax.swing.JRadioButton server = new javax.swing.JRadioButton(I18n.t("chat.route_server"));

		RoutingChoice(boolean viaServer) {
			super(new MigLayout("insets 0, wrap 1", "[grow, fill]"));
			final boolean available = manager.serverEnabled();
			javax.swing.ButtonGroup group = new javax.swing.ButtonGroup();
			group.add(direct);
			group.add(server);
			server.setEnabled(available);
			(viaServer && available ? server : direct).setSelected(true);
			JLabel title = new JLabel(I18n.t("chat.route_title"));
			title.setFont(title.getFont().deriveFont(java.awt.Font.BOLD));
			add(title);
			add(direct);
			add(server);
			final CardLayout cards = new CardLayout();
			final JPanel info = new JPanel(cards);
			info.add(infoBox("OptionPane.informationIcon", I18n.t("chat.route_p2p_info"), null), "direct");
			info.add(infoBox("OptionPane.warningIcon", available ? I18n.t("chat.route_server_warn") : I18n.t("chat.route_no_server"),
					new Color(0xd9, 0x8a, 0x00)), "server");
			add(info, "gaptop 6");
			java.awt.event.ActionListener show = e -> cards.show(info, server.isSelected() ? "server" : "direct");
			direct.addActionListener(show);
			server.addActionListener(show);
			cards.show(info, server.isSelected() ? "server" : "direct");
		}

		private JPanel infoBox(String iconKey, String text, Color border) {
			JPanel box = new JPanel(new MigLayout("insets 6, gap 8", "[][grow, fill]", "[top]"));
			JLabel icon = new JLabel(javax.swing.UIManager.getIcon(iconKey));
			box.add(icon);
			box.add(new JLabel("<html><body style='width:340px'>" + text + "</body></html>"));
			box.setBorder(BorderFactory.createLineBorder(border == null ? javax.swing.UIManager.getColor("Component.borderColor") : border, border == null ? 1 : 2));
			return box;
		}

		boolean viaServer() {
			return server.isSelected();
		}
	}
}
