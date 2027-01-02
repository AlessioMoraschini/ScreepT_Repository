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

import gui.commons.frameutils.frame.arch.ToolStyle;
import gui.commons.dialogutils.NativeFileChooser;
import gui.commons.handlers.AlwaysOnTopManager;
import gui.commons.help.GuideAnchors;
import gui.commons.help.GuideHelp;
import gui.commons.imagestudio.DialogFit;
import net.miginfocom.swing.MigLayout;
import os.commons.utils.SysUtils;
import resources.GeneralConfig;
import screept.crypter.engine.CryptoException;
import screept.crypter.engine.Identity;
import screept.crypter.group.ShownName;
import screept.crypter.link.LinkBackup;
import screept.crypter.link.LinkContact;
import screept.crypter.link.LinkFiles;
import screept.crypter.link.LinkHistory;
import screept.crypter.link.LinkWaitingJoin;
import screept.crypter.link.LinkInvite;
import screept.crypter.link.LinkQuote;
import screept.crypter.link.LinkSessionManager;
import screept.crypter.link.LinkTrouble;
import screept.crypter.link.server.LinkServerClient;
import screept.crypter.link.server.ServerException;
import screept.gui.panels.crypter.KeysDialog;
import screept.gui.speech.SpeechBar;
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
	private static final int MAX_SHOWN = ChatView.MAX_SHOWN;
	private static final int DEFAULT_AUTOSAVE_EVERY = 50;
	/** Away for this long before the chat explains what to do: most reconnections take less */
	private static final int AWAY_MILLIS = 10000;
	private static final int MAX_INVITE_BUTTONS = 3;
	private static final int MAX_BANNERS = 2;
	static final int EXIT_STAY = 0;
	static final int EXIT_DELETE = 1;
	/** How far back a "read" is looked for */
	private static final int MOST_READS = 300;
	static final int EXIT_KEEP = 2;
	private static final Color GREEN = new Color(0x3cb371);
	private static final Color ORANGE = new Color(0xe8a33d);
	private static final Color GREY = new Color(0x888888);

	private static LinkChatFrame instance;

	private final CardLayout cards = new CardLayout();
	private final JPanel root = new JPanel(cards);
	private final JPasswordField password = new JPasswordField(24);
	private final JLabel unlockMessage = new JLabel(" ");
	/** People and groups together, the most recent first */
	private final DefaultListModel<ChatItem> model = new DefaultListModel<ChatItem>();
	private final JList<ChatItem> list = new JList<ChatItem>(model);
	private final CardLayout sides = new CardLayout();
	private final JPanel side = new JPanel(sides);
	private final GroupChatPanel groupPanel = new GroupChatPanel(this);
	/** What the user should know whatever chat is open: where the data are, a new address, who asks to join */
	private final ChatBanner.Stack globalBanners = new ChatBanner.Stack();
	private final ChatBanner.Stack contactBanners = new ChatBanner.Stack();
	private final JLabel listTitle = new JLabel(I18n.t("chat.chats"));
	private final Map<String, String> drafts = new HashMap<String, String>();
	/** The person on the right side now (id), to put away what was being written to them */
	private String shownContact;
	private boolean dataBannerOpen = true;
	/** "old > new" while the notice about the new address of this PC is open */
	private String[] ownMove;
	private long ownMoveTime;
	/** Who was not seen again since then */
	private final java.util.Set<String> waitedAfterMove = new java.util.HashSet<String>();
	private String notBackShown = "";
	private String shownLanguage = I18n.getLanguage();
	/** Votes put off with "Later": out of the top of the window, still in their group and marked in the list */
	private final Set<String> laterVotes = new HashSet<String>();
	/** Votes already given, on their way to the group */
	private final Set<String> givenVotes = new HashSet<String>();
	private final Set<String> announcedVotes = new HashSet<String>();
	private final Map<String, Integer> groupUnread = new HashMap<String, Integer>();
	private final Map<String, Long> awaySince = new HashMap<String, Long>();
	private String awayShown = "";
	/** The next chat that appears was just started by the user: open it */
	private String openWhenHere;
	private final ChatView chatView = new ChatView(this);
	private final JTextArea input = new JTextArea(1, 20);
	private final JScrollPane inputScroll = new JScrollPane(input);
	private final JLabel avatar = new JLabel();
	private final JLabel header = ChatParts.plain(new JLabel(" "));
	private final JLabel subtitle = new JLabel(" ");
	private final NoticeBar status = new NoticeBar();
	private final JButton safety = new JButton(I18n.t("chat.safety"));
	private final JButton details = new JButton(I18n.t("chat.details"));
	private final JButton send = new JButton();
	private final JButton attach = new JButton();
	private final JButton emoji = new JButton();
	private final SpeechBar speech = SpeechBar.narrow();
	private final ReplyBar replyBar = new ReplyBar(input);
	/** Kept with the settings of the chat, encrypted */
	private final EmojiPicker.Memory memory = new EmojiPicker.Memory() {
		@Override
		public String get(String name) {
			return manager == null ? "" : manager.choice(name);
		}

		@Override
		public void set(String name, String value) {
			final LinkSessionManager m = manager;
			if (m != null && !sender.isShutdown()) {
				sender.execute(() -> m.setChoice(name, value)); // it writes a file
			}
		}
	};
	private final JCheckBox persistBox = new JCheckBox(I18n.t("chat.persist"));
	private final Map<String, List<ChatMessage>> chats = new HashMap<String, List<ChatMessage>>();
	private final Map<String, Integer> unread = new HashMap<String, Integer>();
	/** Contact id to the "I have read it" not told yet, oldest first */
	private final Map<String, List<String>> owedReads = new HashMap<String, List<String>>();
	/** Something arrived while the window was not in front; cleared when it comes forward. */
	private boolean attention;
	private boolean badged;
	private final Map<String, Long> typingUntil = new HashMap<String, Long>();
	private final Map<String, ChatMessage> incomingFiles = new HashMap<String, ChatMessage>();
	/** Contacts whose "Save this chat" was turned off in this session while a saved copy exists. */
	private final Set<String> unchecked = new HashSet<String>();
	/** Contacts whose texts on their way were already put back on the screen after the start */
	private final Set<String> restored = new HashSet<String>();
	private final ExecutorService sender = daemon("SCPT-Link sender", 1);
	private final ExecutorService transfers = daemon("SCPT-Link files", 0);
	/** One file at a time, in the order they were chosen: big photos together would fill the memory */
	private final ExecutorService preparing = daemon("SCPT-Link prepare", 1);
	/** What to do with the files just prepared, on the window thread */
	private final java.util.concurrent.LinkedBlockingQueue<Runnable> prepared = new java.util.concurrent.LinkedBlockingQueue<Runnable>();
	private int inPreparation;
	private boolean refreshAsked;
	/** Each one writes the state on the disk */
	private final java.util.Set<LinkContact> unreadToKeep = new java.util.LinkedHashSet<LinkContact>();
	/** The pop-up of the last message: when many arrive together one is enough */
	private Runnable toast;
	private final javax.swing.Timer toastTimer = new javax.swing.Timer(TOAST_MILLIS, e -> showToast());
	private static final int TOAST_MILLIS = 150;
	/** Closing waits this long for the files just chosen */
	private static final int PREPARE_MILLIS = 30000;
	private final ExecutorService decoder = daemon("SCPT-Link pictures", 1);
	private final ExecutorService saver = daemon("SCPT-Link saver", 1);
	private long lastSecond = System.currentTimeMillis();
	private final Timer typingTimer = new Timer(1000, e -> {
		long second = System.currentTimeMillis();
		if (second - lastSecond > SLEPT_MILLIS) { // the PC slept
			resync();
		}
		lastSecond = second;
		expireTyping();
		checkAway();
		checkLanguage();
		sendWaitingFiles();
	});
	/** Writes what waits in the saved chats every half minute: a crash loses little even below the line threshold */
	private final Timer autosaveTimer = new Timer(30000, e -> autosaveAll());
	private static final int SLEPT_MILLIS = 20000;
	private Identity identity;
	private LinkSessionManager manager;
	private LinkHistory history;
	private FileOutbox outbox;
	/** Contacts a file is leaving for: one at a time, in order */
	private final java.util.Set<String> sendingFiles = new java.util.HashSet<String>();
	/** After a try that failed: when the next one is, by contact */
	private final Map<String, Long> filesRestUntil = new java.util.HashMap<String, Long>();
	private static final int FILE_TRIES = 3;
	private static final int FILE_REST_MILLIS = 15000;
	private static final int FILE_AWAY_MILLIS = 120000;
	/** Invites that waited and are of no use any more, until the user has read it */
	private final List<String> endedJoins = new ArrayList<String>();
	private String lastAddress = "";
	/** The last duration chosen for an invite: proposed again */
	private int lastMinutes = 30;
	private boolean lastByServer = true;
	/** Who invites us by our user name, until we answer */
	private final List<LinkSessionManager.NamedInvite> namedInvites = new ArrayList<LinkSessionManager.NamedInvite>();
	private boolean syncingUi;
	private long typingSentAt;
	private IntSupplier autosaveEvery = () -> DEFAULT_AUTOSAVE_EVERY;
	private final JLabel keyInfo = new JLabel(" ");
	private final JButton restoreBackup = new JButton(I18n.t("chat.backup_restore"));
	private JComponent[] keyMissingParts = new JComponent[0];
	private JComponent[] keyPresentParts = new JComponent[0];
	/** Asks whether to accept somebody who used an invite; replaced by the tests, which never show a dialog. */
	private java.util.function.Function<LinkSessionManager.ContactRequest, String> requestPrompt = this::askRequest;
	/** The routing chosen in the last contact request dialog (read right after {@code requestPrompt} returns) */
	private boolean requestViaServer;
	/** Asks what to do with the saved chats whose saving was turned off (names in, EXIT_* out); replaced by the tests. */
	private java.util.function.Function<List<String>, Integer> exitPrompt = this::askExit;
	private java.util.function.Function<List<LinkContact>, Integer> losePrompt = this::askLose;
	/** Before files go through the server; replaced by the tests. */
	private java.util.function.Predicate<JComponent> trafficPrompt = p -> JOptionPane.showConfirmDialog(this, p, I18n.t("chat.traffic_title"),
			JOptionPane.OK_CANCEL_OPTION, JOptionPane.INFORMATION_MESSAGE) == JOptionPane.OK_OPTION;
	/** Shows the settings; replaced by the tests. */
	private java.util.function.Predicate<JComponent> settingsPrompt = form -> JOptionPane.showConfirmDialog(this, form, I18n.t("chat.settings_title"),
			JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION;
	/** Explains what a copy of the private key is worth, before making it; replaced by the tests. */
	private java.util.function.Predicate<String> keyPrompt = text -> ChatParts.confirm(this, I18n.t("chat.key_export"), text, I18n.t("chat.key_export_yes"));
	/** Where the copy of the private key goes, null when cancelled; replaced by the tests. */
	private java.util.function.Supplier<File> keyTarget = () -> {
		JFileChooser chooser = new NativeFileChooser();
		chooser.setDialogTitle(I18n.t("chat.key_export"));
		chooser.setSelectedFile(new File(KeysDialog.identityFile().getName()));
		return chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION ? chooser.getSelectedFile() : null;
	};
	/** The backup to begin again from, null when cancelled; replaced by the tests. */
	private java.util.function.Supplier<File> backupSource = () -> {
		JFileChooser chooser = new NativeFileChooser();
		chooser.setDialogTitle(I18n.t("chat.backup_restore"));
		return chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION ? chooser.getSelectedFile() : null;
	};
	/** Where a new backup goes, null when cancelled; replaced by the tests. */
	private java.util.function.Supplier<File> backupTarget = () -> {
		JFileChooser chooser = new NativeFileChooser();
		chooser.setDialogTitle(I18n.t("chat.backup_export"));
		chooser.setSelectedFile(new File("ScreepT_" + new SimpleDateFormat("yyyy-MM-dd").format(new Date()) + LinkBackup.EXTENSION));
		return chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION ? chooser.getSelectedFile() : null;
	};
	/** Explains and asks for the password of the private key, null when cancelled; replaced by the tests. */
	private java.util.function.BiFunction<String, String, char[]> backupPassword = this::askBackupPassword;
	/** Asks to confirm the deletion of a chat; replaced by the tests. */
	private java.util.function.Predicate<String> deletePrompt = text -> ChatParts.confirm(this, I18n.t("chat.delete_chat"), text, I18n.t("chat.delete_yes"));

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
		if (instance != null && instance.manager == null && instance.isDisplayable() && !instance.shownLanguage.equals(I18n.getLanguage())) {
			instance.dispose(); // still locked, nothing is lost: made again in the language of now
			instance = null;
		}
		if (instance == null || !instance.isDisplayable()) {
			instance = new LinkChatFrame();
			Window window = owner == null ? null : owner instanceof Window ? (Window) owner : SwingUtilities.getWindowAncestor(owner);
			instance.place(window);
		}
		if (autosaveEvery != null) {
			instance.autosaveEvery = autosaveEvery;
		}
		instance.setVisible(true);
		instance.toFront();
	}

	/** The right side stretches and the list scrolls by itself: around the whole window a second scroll bar would only be in the way */
	private void place(Window owner) {
		java.awt.GraphicsConfiguration gc = owner == null ? getGraphicsConfiguration() : owner.getGraphicsConfiguration();
		java.awt.Rectangle screen = gc.getBounds();
		setSize(Math.min(1060, (int) (screen.width * 0.92)), Math.min(720, (int) (screen.height * 0.88)));
		setMinimumSize(new Dimension(Math.min(900, screen.width), Math.min(520, screen.height)));
		if (owner != null && owner.isShowing()) {
			setLocationRelativeTo(owner);
		} else {
			setLocation(screen.x + (screen.width - getWidth()) / 2, screen.y + (screen.height - getHeight()) / 2);
		}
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

	/** ScreepT is about to exit: the same questions as when this window is closed. @return false when the user stays */
	public static boolean confirmAppExit() {
		final LinkChatFrame f = instance;
		if (f == null || f.manager == null) {
			return true;
		}
		if (SwingUtilities.isEventDispatchThread()) {
			return f.mayClose();
		}
		final boolean[] may = { true };
		try {
			SwingUtilities.invokeAndWait(() -> may[0] = f.mayClose());
		} catch (Exception e) {
			// the application is closing anyway
		}
		return may[0];
	}

	/** Called when ScreepT itself exits: writes what is not saved yet of the chats the user chose to keep, and says goodbye. */
	public static void saveOnAppExit() {
		final LinkChatFrame f = instance;
		if (f == null || f.manager == null) {
			return;
		}
		Runnable r = () -> {
			f.finishPreparing();
			f.takeTheLast();
			f.leaving = true;
			f.flush(true);
			f.keepWaiting();
			f.groupPanel.close();
			f.saveLast();
			try {
				f.lastSave.get(f.stuck ? 0 : SAVE_SECONDS, java.util.concurrent.TimeUnit.SECONDS); // what is being written comes first
			} catch (Exception e) { // not saved, or not in time: nothing of it is confirmed, and the goodbye is said all the same, now
				f.lastSave = java.util.concurrent.CompletableFuture.completedFuture(false);
			}
			try {
				// the contacts know at once that we are gone, and what waits is left at the server
				Thread goodbye = new Thread(f.manager::close, "SCPT-Link goodbye");
				goodbye.setDaemon(true);
				goodbye.start();
				goodbye.join(6000);
			} catch (Exception e) {
				// the application is closing anyway
			}
		};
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
		JScrollPane unlockScroll = new JScrollPane(buildUnlock());
		unlockScroll.setBorder(BorderFactory.createEmptyBorder());
		unlockScroll.getVerticalScrollBar().setUnitIncrement(16);
		root.add(unlockScroll, "unlock");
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
				seen();
				resync();
			}

			@Override
			public void windowClosed(WindowEvent e) {
				shutdown();
			}
		});
	}

	// ------------------------------------------------------------------------------------------ unlock

	private JComponent buildUnlock() {
		JPanel p = new JPanel(new MigLayout("insets 30, wrap 1, hidemode 3, align center center", "[360!, fill]"));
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
		restoreBackup.setName("chat.backup_restore");
		restoreBackup.addActionListener(e -> restoreBackup());
		p.add(restoreBackup, "gaptop 6");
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
		unlockMessage.setText(" "); // what was said about the key before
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

	private char[] askBackupPassword(String title, String text) {
		JPasswordField field = new JPasswordField(24);
		various.common.light.gui.PasswordPicker.install(field);
		try {
			return JOptionPane.showConfirmDialog(this, new Object[] { ChatParts.wrapped(I18n.t(text), 420), new JLabel(I18n.t("chat.password")), field }, I18n.t(title),
					JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION ? field.getPassword() : null;
		} finally {
			field.setText("");
		}
	}

	/** Same key, contacts, groups and saved chats as when the backup was made, here or on another device */
	void restoreBackup() {
		final File source = backupSource.get();
		if (source == null) {
			return; // cancelled by user
		}
		final char[] pw = backupPassword.apply("chat.backup_restore", KeysDialog.identityFile().isFile() ? "chat.backup_restore_replace" : "chat.backup_restore_text");
		if (pw == null) {
			return; // cancelled by user
		}
		restoring(true);
		transfers.execute(() -> {
			Identity id = null;
			String problem = null;
			try {
				id = KeysDialog.restoreBackup(source, pw);
			} catch (CryptoException e) {
				problem = ChatParts.wrongPassword(e);
			} catch (IOException | RuntimeException e) {
				problem = I18n.fmt("chat.backup_restore_failed", ChatParts.problem(e.getMessage()));
			} finally {
				java.util.Arrays.fill(pw, '\0');
			}
			final Identity opened = id;
			final String failure = problem;
			SwingUtilities.invokeLater(() -> {
				restoring(false);
				if (opened == null) {
					unlockMessage.setText(failure);
				} else if (!isDisplayable()) {
					opened.clear(); // closed meanwhile
				} else {
					start(opened);
					status.ok(I18n.t("chat.backup_restored"));
				}
			});
		});
	}

	private void restoring(boolean busy) {
		for (JComponent[] parts : new JComponent[][] { keyMissingParts, keyPresentParts, { restoreBackup } }) {
			for (JComponent c : parts) {
				c.setEnabled(!busy);
			}
		}
		unlockMessage.setText(busy ? I18n.t("chat.backup_restoring") : " ");
		showUnlockFields();
	}

	/** Everything of the saved chats in one file, that the password of the private key opens */
	private void exportBackup() {
		final File target = backupTarget.get();
		if (target == null) {
			return; // cancelled by user
		}
		try {
			if (KeysDialog.folder().getCanonicalFile().equals(target.getCanonicalFile().getParentFile())) {
				status.warn(I18n.t("chat.key_export_same"));
				return;
			}
		} catch (IOException e) {
			status.error(I18n.fmt("chat.save_failed", ChatParts.problem(e.getMessage())));
			return;
		}
		if (target.exists() && !ChatParts.confirm(this, I18n.t("chat.backup_export"), I18n.fmt("chat.overwrite", target.getName()), I18n.t("chat.backup_overwrite"))) {
			return; // cancelled by user
		}
		final char[] pw = backupPassword.apply("chat.backup_export", "chat.backup_export_text");
		if (pw == null) {
			return; // cancelled by user
		}
		finishPreparing();
		if (!flush(true)) {
			java.util.Arrays.fill(pw, '\0');
			return; // cancelled by user
		}
		final LinkHistory saved = history;
		final LinkSessionManager chat = manager;
		final List<String> ids = new ArrayList<String>();
		int waiting = 0;
		for (LinkContact c : manager.contacts()) {
			if (c.isPersistent()) {
				ids.add(c.id());
				for (ChatMessage m : linesOf(c)) {
					waiting += m.mine && m.isFile() && m.error == null && (m.queued || m.transferring) ? 1 : 0;
				}
			}
		}
		final int left = waiting;
		status.setText(I18n.t("chat.backup_exporting"));
		saver.execute(() -> { // after what is still being written
			String problem = null;
			File tmp = new File(target.getPath() + ".tmp");
			try {
				try (java.io.OutputStream out = new java.io.BufferedOutputStream(new java.io.FileOutputStream(tmp))) {
					LinkBackup.export(chat.savedFiles(), KeysDialog.identityFile(), pw, out, lines -> {
						for (String id : ids) {
							for (LinkHistory.Entry e : saved.lines(id)) { // each file is read when it is its turn
								lines.line(id, e);
							}
						}
					});
				}
				Files.move(tmp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			} catch (CryptoException e) {
				problem = ChatParts.wrongPassword(e);
			} catch (IOException | RuntimeException | OutOfMemoryError e) {
				problem = I18n.fmt("chat.save_failed", ChatParts.problem(String.valueOf(e.getMessage())));
			} finally {
				java.util.Arrays.fill(pw, '\0');
				tmp.delete();
			}
			final String failure = problem;
			SwingUtilities.invokeLater(() -> {
				if (failure != null) {
					status.error(failure);
				} else {
					String done = I18n.fmt("chat.saved_to", target.getAbsolutePath());
					if (left > 0) {
						status.warn(done + ". " + ChatParts.count("chat.backup_waiting", left));
					} else {
						status.ok(done);
					}
				}
			});
		});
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
				unlockMessage.setText(ChatParts.wrongPassword(ex));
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
				manager.setSaveNewChats(true); // a message that was delivered here must not vanish because nobody ticked a box
				cleanOldPicture(manager);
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
					unlockMessage.setText(ChatParts.problem(e.getMessage()));
					return;
				}
			} catch (IOException e) {
				id.clear();
				unlockMessage.setText(ChatParts.problem(e.getMessage()));
				return;
			}
		}
		identity = id;
		late.clear();
		history = new LinkHistory(KeysDialog.folder(), id);
		outbox = new FileOutbox(KeysDialog.folder(), id);
		password.setText("");
		loadSavedChats();
		refreshContacts();
		refreshGlobal();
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
			if (c.isPersistent() && c.unread() > 0) {
				unread.put(c.id(), c.unread());
			}
			if (c.isPersistent() && history.exists(c.id())) {
				try {
					List<ChatMessage> messages = new ArrayList<ChatMessage>();
					for (LinkHistory.Entry e : history.lines(c.id())) { // the files stay on the disk until they are needed
						ChatMessage m = ChatMessage.of(e);
						m.read = m.mine && m.time <= c.readUntil();
						if (m.mine && m.isFile()) {
							insertByTime(messages, m); // written when it left, maybe after what was said later
						} else {
							messages.add(m);
						}
					}
					chats.put(c.id(), messages);
				} catch (CryptoException | IOException | OutOfMemoryError e) {
					status.error(I18n.fmt("chat.save_failed", ChatParts.problem(e.getMessage())));
				}
			}
		}
		for (FileOutbox.Waiting w : outbox.load()) {
			for (LinkContact c : manager.contacts()) {
				if (c.id().equals(w.contactId) && c.isPersistent()) {
					insertByTime(chats.computeIfAbsent(c.id(), x -> new ArrayList<ChatMessage>()), w.message);
				}
			}
		}
		keepWaiting();
	}

	private static void insertByTime(List<ChatMessage> lines, ChatMessage m) {
		int at = lines.size();
		while (at > 0 && lines.get(at - 1).time > m.time) {
			at--;
		}
		lines.add(at, m);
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
				unlockMessage.setText(ChatParts.problem(e.getMessage()));
			}
			password.setText("");
			showUnlockFields();
		}
	}

	// ------------------------------------------------------------------------------------------ closing

	/** The window was asked to close: confirms what happens to the saved chats, writes them, then closes. */
	void requestClose() {
		if (mayClose()) {
			dispose();
		}
	}

	/** @return false when the user stays, or something could not be written */
	private boolean mayClose() {
		finishPreparing();
		if (manager != null && history != null) {
			List<LinkContact> dropping = new ArrayList<LinkContact>();
			for (LinkContact c : manager.contacts()) {
				if (unchecked.contains(c.id()) && !c.isPersistent()) {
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
					return false; // cancelled by user
				}
				for (LinkContact c : dropping) {
					if (answer == EXIT_KEEP) {
						manager.setPersistent(c, true);
						unchecked.remove(c.id());
					} // else deleted when it is sure that the window closes
				}
			}
			List<LinkContact> unsaved = new ArrayList<LinkContact>();
			for (LinkContact c : manager.contacts()) {
				if (!c.isPersistent() && (isSending(c) || !saveable(c).isEmpty() && (!c.isSaveChosen() || unread.containsKey(c.id())))) {
					unsaved.add(c);
				}
			}
			if (!unsaved.isEmpty()) {
				int answer = losePrompt.apply(unsaved);
				if (answer == EXIT_STAY) {
					return false; // cancelled by user
				}
				for (LinkContact c : unsaved) {
					manager.setPersistent(c, answer == EXIT_KEEP);
					keepUnread(c);
				}
			}
			if (!flush(true)) {
				return false;
			}
			final LinkHistory h = history;
			for (LinkContact c : dropping) {
				if (!c.isPersistent()) {
					saver.execute(() -> { // after what is being written, or it would come back
						late.remove(c.id());
						h.delete(c.id());
					});
				}
				unchecked.remove(c.id());
			}
		}
		return true;
	}

	/** These conversations are only in memory: what was delivered here is nowhere else any more */
	private int askLose(List<LinkContact> contacts) {
		StringBuilder lines = new StringBuilder();
		for (LinkContact c : contacts) {
			Integer fresh = unread.get(c.id());
			lines.append("<br>&bull; ").append(fresh == null ? escape(c.name()) : I18n.fmt("chat.lose_unread", escape(c.name()), fresh));
		}
		Object[] options = { I18n.t("chat.cancel"), I18n.t("chat.lose_discard"), I18n.t("chat.lose_save") };
		int answer = JOptionPane.showOptionDialog(this, "<html><body style='width:400px'>" + I18n.fmt("chat.lose_text", lines) + "</body></html>",
				I18n.t("chat.exit_title"), JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[2]);
		return answer == 1 ? EXIT_DELETE : answer == 2 ? EXIT_KEEP : EXIT_STAY;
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
		return ChatParts.escape(s);
	}

	/** What the contacts sent and is not in the window yet, in order */
	private final java.util.Queue<Runnable> arrivals = new java.util.concurrent.ConcurrentLinkedQueue<Runnable>();

	private void arrived(Runnable what) {
		arrivals.add(what);
		SwingUtilities.invokeLater(() -> {
			Runnable next = arrivals.poll(); // one each time: the other events keep their place
			if (next != null) {
				next.run();
			}
		});
	}

	/** Nothing more comes in, and what came is in its chat: now it can be saved. The sender was told that it arrived. */
	private void takeTheLast() {
		if (manager != null) {
			manager.stopTaking();
			takeAll();
		}
	}

	private void takeAll() {
		for (Runnable next = arrivals.poll(); next != null; next = arrivals.poll()) {
			next.run();
		}
	}

	private void shutdown() {
		takeTheLast();
		flush(false);
		typingTimer.stop();
		autosaveTimer.stop();
		groupPanel.close();
		keepWaiting();
		saveLast();
		saver.shutdown();
		try {
			saver.awaitTermination(stuck ? 0 : SAVE_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		sender.shutdown(); // a group just deleted still has to be left
		try {
			sender.awaitTermination(3, java.util.concurrent.TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		sender.shutdownNow();
		preparing.shutdownNow();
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

	/** What arrives in a saved chat goes to disk at once: the sender believes it is here, and nobody else has it any more */
	private void keepReceived(LinkContact c) {
		if (received.isEmpty()) { // those that are already in line come before this: many texts are one write
			SwingUtilities.invokeLater(() -> {
				List<LinkContact> all = new ArrayList<LinkContact>(received);
				received.clear();
				for (LinkContact each : all) {
					if (each.isPersistent() && history != null && !saver.isShutdown()) {
						writeNow(each);
					}
				}
			});
		}
		received.add(c);
	}

	private final Set<LinkContact> received = new java.util.LinkedHashSet<LinkContact>();

	private void autosaveAll() {
		if (manager != null && history != null) {
			for (LinkContact c : manager.contacts()) {
				if (c.isPersistent()) {
					writeNow(c);
				}
			}
		}
	}

	/** The lines of the saved chats that are perhaps not on the disk: until each of them is, nothing is confirmed */
	private List<ChatMessage> unsure() {
		List<ChatMessage> out = new ArrayList<ChatMessage>();
		for (LinkContact c : manager == null ? Collections.<LinkContact>emptyList() : manager.contacts()) {
			List<ChatMessage> lines = c.isPersistent() ? chats.get(c.id()) : null;
			for (ChatMessage m : lines == null ? Collections.<ChatMessage>emptyList() : lines) {
				if (!m.persisted && m.belongs()) {
					out.add(m);
				}
			}
		}
		return out;
	}

	/** In the thread that writes, so after the writes: whether each of these lines was in one that ended well */
	private static boolean areSafe(List<ChatMessage> lines, LinkHistory h) throws IOException {
		if (h != null) {
			h.sync();
		}
		for (ChatMessage m : lines) {
			if (!m.onDisk) {
				return false;
			}
		}
		return true;
	}

	/** Closing: whether all that arrived is on the disk. The screen thread may be waiting for the end, so nobody can ask it any more */
	private volatile java.util.concurrent.Future<Boolean> lastSave;

	/** The closing waits this long for a disk that does not write anything */
	private static final int SAVE_SECONDS = 10;
	/** The last {@link #flush} did not wait for its end */
	private volatile boolean stuck;
	/** ScreepT is ending: nobody can be asked any more */
	private boolean leaving;

	/** After the last lines were written, or given to who writes them */
	private void saveLast() {
		final LinkHistory h = history;
		final List<ChatMessage> lines = unsure();
		if (!saver.isShutdown()) {
			lastSave = saver.submit(() -> areSafe(lines, h));
		}
	}

	private static void orThrow(java.util.concurrent.Future<Boolean> saved) {
		try {
			if (saved.get(10, java.util.concurrent.TimeUnit.SECONDS)) {
				return;
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
			// not known: as if it was not written
		}
		throw new IllegalStateException("not saved");
	}

	/** Writes the lines of this saved chat that are not on disk yet, in the background */
	private void writeNow(LinkContact c) {
		final List<ChatMessage> todo = saveable(c);
		if (todo.isEmpty() && !late.containsKey(c.id())) {
			return;
		}
		for (ChatMessage m : todo) {
			m.saving = true;
		}
		final LinkHistory h = history;
		final String id = c.id();
		saver.execute(() -> {
			String error = null;
			List<LinkHistory.Entry> written = null;
			try {
				written = append(h, id, todo, null);
			} catch (Throwable e) { // whatever it is, these lines are not on the disk
				error = String.valueOf(e.getMessage());
			}
			final String failure = error;
			final List<LinkHistory.Entry> stored = written;
			SwingUtilities.invokeLater(() -> {
				written(todo, stored);
				if (failure != null) {
					status.error(I18n.fmt("chat.save_failed", failure));
				}
			});
		});
	}

	/** The lines that could not be written, by contact. They leave with the next ones, before them, or the chat would be read in another order. Changed only in the thread that writes */
	private final Map<String, List<ChatMessage>> late = new java.util.concurrent.ConcurrentHashMap<String, List<ChatMessage>>();

	/** In the thread that writes. @param lines those that were late are added to these */
	private List<LinkHistory.Entry> append(LinkHistory h, String id, List<ChatMessage> lines, LinkHistory.Progress progress) throws IOException, CryptoException {
		List<ChatMessage> before = late.remove(id);
		if (before != null) {
			before.removeAll(lines);
			lines.addAll(0, before);
		}
		if (lines.isEmpty()) {
			return new ArrayList<LinkHistory.Entry>();
		}
		boolean done = false;
		try {
			List<LinkHistory.Entry> stored = h.append(id, entries(lines), progress);
			lines.forEach(m -> m.onDisk = true);
			done = true;
			return stored;
		} finally {
			if (!done) {
				late.put(id, lines);
			}
		}
	}

	/** @param stored how they are on the disk now; null = they could not be written, and are in {@link #late} */
	private void written(List<ChatMessage> lines, List<LinkHistory.Entry> stored) {
		boolean waited = false;
		for (int i = 0; stored != null && i < lines.size(); i++) {
			ChatMessage m = lines.get(i);
			m.saving = false;
			m.stored(stored.get(i));
			waited |= m.waitingId != null;
		}
		if (waited) {
			keepWaiting(); // only now its other copy is of no use
		}
	}

	/**
	 * Writes everything not saved yet of the saved chats, with a progress bar when asked to. Call on the event thread.
	 *
	 * @return false when it failed and the user chose to stay
	 */
	boolean flush(boolean withProgress) {
		stuck = false;
		if (history == null || manager == null) {
			return true;
		}
		keepUnreads();
		final Map<LinkContact, List<ChatMessage>> todo = new LinkedHashMap<LinkContact, List<ChatMessage>>();
		int total = 0;
		for (LinkContact c : manager.contacts()) {
			if (c.isPersistent()) {
				List<ChatMessage> l = saveable(c);
				if (!l.isEmpty() || late.containsKey(c.id()) || linesOf(c).stream().anyMatch(m -> m.saving)) { // what is in line can still go wrong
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
		final Map<List<ChatMessage>, List<LinkHistory.Entry>> stored = new java.util.IdentityHashMap<List<ChatMessage>, List<LinkHistory.Entry>>();
		final JDialog dialog = new JDialog(this, I18n.t("chat.save_progress_title"), true);
		final java.util.concurrent.atomic.AtomicInteger count = new java.util.concurrent.atomic.AtomicInteger();
		SwingWorker<String, Integer> worker = new SwingWorker<String, Integer>() {
			@Override
			protected String doInBackground() throws Exception {
				// after the writes that are in line: one of them can put the whole chat again, as it was before these lines
				java.util.concurrent.Future<String> end = saver.submit(this::write);
				for (int seen = 0;;) {
					try {
						return end.get(SAVE_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
					} catch (java.util.concurrent.TimeoutException e) {
						if (seen == count.get()) {
							stuck = true; // these lines stay in line: what became of them is known after
							saver.execute(() -> SwingUtilities.invokeLater(() -> todo.values().forEach(l -> written(l, stored.get(l)))));
							return "timeout";
						}
						seen = count.get();
					}
				}
			}

			private String write() {
				int before = 0;
				String problem = null;
				for (Map.Entry<LinkContact, List<ChatMessage>> e : todo.entrySet()) {
					final int base = before;
					try {
						stored.put(e.getValue(), append(h, e.getKey().id(), e.getValue(), (done, of) -> {
							count.set(base + done);
							publish(base + done);
						}));
					} catch (Throwable ex) { // whatever it is, these lines are not on the disk
						problem = String.valueOf(ex.getMessage());
					}
					before += e.getValue().size();
				}
				return problem;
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
		for (List<ChatMessage> l : stuck ? Collections.<List<ChatMessage>>emptyList() : todo.values()) {
			written(l, stored.get(l));
		}
		if (error != null) {
			status.error(I18n.fmt("chat.save_failed", error));
			return !withProgress || stuck && leaving || JOptionPane.showConfirmDialog(this, "<html><body style='width:380px'>" + I18n.fmt("chat.save_failed_close", escape(ChatParts.problem(error))) + "</body></html>",
					I18n.t("chat.title"), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
		}
		return true;
	}

	// --------------------------------------------------------------------------------------- deleting a chat

	void deleteSelected() {
		deleteChat(list.getSelectedValue());
	}

	/** Asks, saying what is lost, then deletes the chat from this PC; a group is also left */
	private void deleteChat(ChatItem item) {
		if (item == null || manager == null) {
			return;
		}
		String text;
		if (!item.isGroup()) {
			List<String> shared = manager.groups().sharedWith(item.contact);
			text = I18n.fmt("chat.delete_contact_text", item.contact.name())
					+ (shared.isEmpty() ? "" : I18n.fmt("chat.delete_contact_groups", String.join(", ", shared)));
		} else if (Boolean.TRUE.equals(manager.groups().with(item.groupId, n -> n.isMember()))) {
			Integer members = manager.groups().with(item.groupId, n -> n.members().size());
			text = I18n.fmt(members != null && members == 1 ? "chat.delete_group_last" : "chat.delete_group_text", manager.groups().title(item.groupId));
		} else {
			text = I18n.fmt("chat.delete_group_waiting", manager.groups().title(item.groupId));
		}
		if (deletePrompt.test(text)) {
			deleteNow(item);
		} // else cancelled by user
	}

	private void deleteNow(ChatItem item) {
		if (item.isGroup()) {
			final screept.crypter.link.LinkGroups groups = manager.groups();
			final String id = item.groupId;
			groupUnread.remove(id);
			groupPanel.forget(id);
			final LinkSessionManager m = manager;
			sender.execute(() -> {
				groups.remove(id); // the list is told when it is done
				m.setFavourite(item.key(), false);
			});
			status.ok(I18n.fmt("chat.deleted", item.title));
			return;
		}
		final LinkContact c = item.contact;
		manager.remove(c);
		manager.setFavourite(item.key(), false);
		forgetConversation(c);
		refreshContacts();
		status.ok(I18n.fmt("chat.deleted", c.name()));
	}

	/** Nothing of the conversation stays: in memory, on the screen, on the disk */
	private void forgetConversation(LinkContact c) {
		final String id = c.id();
		chats.remove(id);
		unread.remove(id);
		owedReads.remove(id);
		drafts.remove(id);
		replyBar.forget(id);
		typingUntil.remove(id);
		awaySince.remove(id);
		unchecked.remove(id);
		for (java.util.Iterator<String> it = incomingFiles.keySet().iterator(); it.hasNext();) {
			if (it.next().startsWith(id + "/")) {
				it.remove();
			}
		}
		if (id.equals(shownContact)) {
			shownContact = null;
			input.setText("");
		}
		if (history != null) {
			final LinkHistory h = history;
			saver.execute(() -> { // after what is being written, or it would come back
				late.remove(id);
				h.delete(id);
			});
		}
		keepWaiting();
		updateBadge();
	}

	/** Late news of a chat that was just deleted must not bring it back */
	private boolean isDeleted(LinkContact c) {
		return manager == null || !manager.contacts().contains(c);
	}

	private void persistToggled() {
		LinkContact c = selected();
		if (c == null || syncingUi || manager == null) {
			return;
		}
		boolean on = persistBox.isSelected();
		for (ChatMessage m : on ? Collections.<ChatMessage>emptyList() : linesOf(c)) {
			if (m.waitingCopy != null) { // that copy is about to be deleted
				m.data = m.bytes();
				m.waitingCopy = null;
			}
		}
		manager.setPersistent(c, on);
		keepWaiting();
		if (on) {
			unchecked.remove(c.id());
			if (history != null) {
				writeNow(c); // what is already here too
			}
			status.setText(I18n.t("chat.persist_on"));
		} else if (history != null && (history.exists(c.id()) || linesOf(c).stream().anyMatch(m -> m.saving))) { // or it is about to be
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
		list.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
		list.setBackground(ChatStyle.panel());
		list.addListSelectionListener(e -> {
			if (!e.getValueIsAdjusting() && !syncingUi) {
				selectionChanged();
			}
		});
		list.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "deleteChat");
		list.getActionMap().put("deleteChat", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				deleteSelected();
			}
		});
		JPanel left = new JPanel(new BorderLayout(0, 0));
		left.setBackground(ChatStyle.panel());
		listTitle.setFont(listTitle.getFont().deriveFont(Font.BOLD, 15f));
		JButton how = GuideHelp.button(GuideAnchors.SECURE_CHAT);
		how.setToolTipText(I18n.t("chat.how_tip"));
		// the three ways to start a chat come first and say what they do; the rest is below, smaller
		JPanel start = new JPanel(new MigLayout("insets 10 12 8 12, gap 6, wrap 2", "[grow, fill, sg][grow, fill, sg]"));
		start.setOpaque(false);
		start.add(listTitle, "growx");
		start.add(how, "growx 0, align right");
		start.add(ChatParts.primary("chat.invite", this::inviteDialog), "span 2");
		JButton join = ChatParts.button("chat.join", this::joinDialog);
		join.setToolTipText(I18n.t("chat.join_tip"));
		start.add(join, "span 2");
		JButton group = ChatParts.button("chat.group_new", this::newGroupDialog);
		group.setToolTipText(I18n.t("chat.group_new_tip"));
		start.add(group, "span 2");
		left.add(start, BorderLayout.NORTH);
		JScrollPane listScroll = new JScrollPane(list, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		listScroll.setBorder(BorderFactory.createEmptyBorder());
		left.add(listScroll, BorderLayout.CENTER);
		JPanel leftButtons = new JPanel(new MigLayout("insets 8 12 8 12, gap 6", "[grow, fill, sg][grow, fill, sg]"));
		leftButtons.setOpaque(false);
		leftButtons.add(ChatParts.button("chat.profile_title", this::profileDialog));
		leftButtons.add(ChatParts.button("chat.settings", this::settingsDialog));
		left.add(leftButtons, BorderLayout.SOUTH);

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
		ChatParts.flat(attach, ChatStyle.Glyph.CLIP, 22, ChatStyle.muted(), I18n.t("chat.attach"));
		attach.addActionListener(e -> attachDialog());
		ChatParts.flat(emoji, ChatStyle.Glyph.SMILE, 22, ChatStyle.muted(), I18n.t("chat.emoji"));
		emoji.addActionListener(e -> EmojiPicker.open(emoji, new java.awt.Point(0, 0), memory, this::insertEmoji));
		safety.setToolTipText(I18n.t("chat.safety_tip"));
		safety.addActionListener(e -> safetyDialog(selected()));
		details.addActionListener(e -> detailsDialog(selected()));
		persistBox.setToolTipText(I18n.t("chat.persist_tip"));
		persistBox.setOpaque(false);
		persistBox.addActionListener(e -> persistToggled());

		header.setFont(header.getFont().deriveFont(Font.BOLD, 15f));
		subtitle.setFont(subtitle.getFont().deriveFont(Font.PLAIN, 12f));
		JPanel top = new JPanel(new MigLayout("insets 8 14 8 10, gapx 10, hidemode 3", "[][grow][][][]", "[]0[]"));
		top.setBackground(ChatStyle.panel());
		avatar.addMouseListener(new java.awt.event.MouseAdapter() {
			@Override
			public void mouseClicked(java.awt.event.MouseEvent e) {
				LinkContact c = selected();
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
		top.add(header, "growx, wmin 60, aligny bottom");
		top.add(persistBox, "span 1 2");
		top.add(safety, "span 1 2");
		top.add(details, "span 1 2, wrap");
		top.add(subtitle, "growx, wmin 60, aligny top");

		JPanel bottom = ChatParts.under(speech,
				replyBar.over(ChatParts.composer(input, inputScroll, send, attach, ChatParts.withMicrophone(speech, input, emoji), this::sendInput)));
		JPanel above = new JPanel(new BorderLayout());
		above.setBackground(ChatStyle.chatBg());
		above.add(top, BorderLayout.NORTH);
		above.add(contactBanners, BorderLayout.CENTER);
		JPanel person = new JPanel(new BorderLayout());
		person.add(above, BorderLayout.NORTH);
		person.add(chatView.scroller(), BorderLayout.CENTER);
		person.add(bottom, BorderLayout.SOUTH);
		side.add(buildWelcome(), "welcome");
		side.add(person, "person");
		side.add(groupPanel, "group");
		JPanel right = new JPanel(new BorderLayout());
		right.setBackground(ChatStyle.panel());
		right.add(globalBanners, BorderLayout.NORTH);
		right.add(side, BorderLayout.CENTER);
		installFileDrop(chatView);
		installFileDrop(chatView.scroller());
		installFileDrop(chatView.scroller().getViewport());
		installFileDrop(input);
		installFileDrop(bottom);

		JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
		split.setResizeWeight(0.0);
		split.setDividerLocation(290);
		split.setBorder(BorderFactory.createEmptyBorder());
		JPanel foot = new JPanel(new BorderLayout(10, 0));
		foot.setBorder(BorderFactory.createEmptyBorder(2, 8, 4, 8));
		JLabel beta = new JLabel(I18n.t("chat.beta_short"));
		beta.setToolTipText("<html><body style='width:380px'>" + I18n.t("chat.beta") + "</body></html>");
		beta.setForeground(ToolStyle.asText(NoticeBar.colorOf(NoticeBar.Level.WARN)));
		foot.add(status, BorderLayout.CENTER);
		foot.add(beta, BorderLayout.EAST);
		JPanel all = new JPanel(new BorderLayout());
		all.add(split, BorderLayout.CENTER);
		all.add(foot, BorderLayout.SOUTH);
		return all;
	}

	/** Nothing is open: how to begin, in three steps */
	private JComponent buildWelcome() {
		JPanel p = new JPanel(new MigLayout("insets 24, wrap 1, align center center", "[420!, fill]"));
		p.setBackground(ChatStyle.chatBg());
		JLabel logo = new JLabel(ChatIcon.icon(64));
		logo.setHorizontalAlignment(JLabel.CENTER);
		p.add(logo);
		JLabel title = new JLabel(I18n.t("chat.welcome_title"));
		title.setHorizontalAlignment(JLabel.CENTER);
		title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
		p.add(title, "gaptop 6, gapbottom 10");
		p.add(ChatParts.wrapped(I18n.t("chat.welcome_steps"), 400));
		p.add(ChatParts.primary("chat.invite", this::inviteDialog), "gaptop 12, split 2, sg w");
		p.add(ChatParts.button("chat.join", this::joinDialog), "sg w");
		JButton guide = new JButton(I18n.t("chat.welcome_guide"));
		guide.setContentAreaFilled(false);
		guide.setBorderPainted(false);
		guide.setForeground(ChatStyle.accent());
		guide.addActionListener(e -> GuideHelp.open(this, GuideAnchors.SECURE_CHAT));
		p.add(guide, "gaptop 4");
		return p;
	}

	/** The person whose chat is open; null when it is a group, or nothing */
	private LinkContact selected() {
		ChatItem item = list.getSelectedValue();
		return item == null ? null : item.contact;
	}

	private String selectedGroup() {
		ChatItem item = list.getSelectedValue();
		return item == null ? null : item.groupId;
	}

	void warn(String message) {
		status.warn(message);
	}

	/** Works the list out again; what is open stays open */
	/** Once for all that happens together */
	private void refreshSoon() {
		if (!refreshAsked) {
			refreshAsked = true;
			SwingUtilities.invokeLater(() -> {
				refreshAsked = false;
				keepUnreads();
				refreshContacts();
			});
		}
	}

	private void keepUnreads() {
		if (manager != null) {
			unreadToKeep.forEach(this::keepUnread);
		}
		unreadToKeep.clear();
	}

	private void refreshContacts() {
		if (manager == null) {
			return;
		}
		ChatItem before = list.getSelectedValue();
		List<ChatItem> all = new ArrayList<ChatItem>();
		for (LinkContact c : manager.contacts()) {
			all.add(describe(new ChatItem(c)));
		}
		for (String id : manager.groups().ids()) {
			all.add(describe(new ChatItem(id)));
		}
		final List<String> favourites = manager.favourites();
		for (ChatItem i : all) {
			i.favourite = favourites.contains(i.key());
		}
		Collections.sort(all, new Comparator<ChatItem>() {
			@Override
			public int compare(ChatItem a, ChatItem b) {
				if (a.favourite || b.favourite) { // on top, always in the order they were chosen
					return !b.favourite ? -1 : !a.favourite ? 1 : Integer.compare(favourites.indexOf(a.key()), favourites.indexOf(b.key()));
				}
				int byTime = Long.compare(b.time, a.time);
				return byTime != 0 ? byTime : a.title.compareToIgnoreCase(b.title);
			}
		});
		syncingUi = true;
		model.clear();
		for (ChatItem i : all) {
			model.addElement(i);
		}
		int wanted = all.indexOf(before);
		for (int i = 0; i < all.size() && openWhenHere != null; i++) {
			if (all.get(i).key().equals(openWhenHere)) {
				wanted = i;
				openWhenHere = null;
			}
		}
		if (wanted >= 0) {
			list.setSelectedIndex(wanted);
		}
		syncingUi = false;
		ChatItem now = list.getSelectedValue();
		if (now == null || !now.equals(before)) {
			selectionChanged();
		} else {
			updateHeader();
		}
		updateBadge();
	}

	/** Fills in what the list shows */
	private ChatItem describe(ChatItem item) {
		if (item.isGroup()) {
			screept.crypter.link.LinkGroups groups = manager.groups();
			item.title = groups.title(item.groupId);
			item.unread = groups.unread(item.groupId);
			screept.crypter.group.GroupNode.Line last = groups.with(item.groupId, n -> n.lastMessage());
			item.preview = last == null || groups.isJoining(item.groupId) ? GroupChatPanel.stateOf(groups, item.groupId)
					: GroupChatPanel.preview(groups, item.groupId, last);
			item.time = last == null ? 0 : last.time;
			item.asks = !groups.pendingOffers(item.groupId).isEmpty() || !openVotes(item.groupId).isEmpty();
		} else {
			LinkContact c = item.contact;
			List<ChatMessage> lines = chats.get(c.id());
			ChatMessage last = null;
			for (int i = lines == null ? -1 : lines.size() - 1; i >= 0 && last == null; i--) {
				ChatMessage m = lines.get(i);
				last = m.preview().isEmpty() || ChatMessage.saysNothing(lines, m) ? null : m; // not a reaction taken back, or to nothing
			}
			item.title = c.name();
			item.unread = unread.containsKey(c.id()) ? unread.get(c.id()) : 0;
			item.preview = last == null ? stateText(c) : (last.mine ? I18n.t("chat.me") + ": " : "") + last.preview();
			item.time = last == null ? c.lastSeen() : last.time;
		}
		return item;
	}

	private List<screept.crypter.group.GroupNode.Decision> openVotes(String groupId) {
		List<screept.crypter.group.GroupNode.Decision> out = new ArrayList<screept.crypter.group.GroupNode.Decision>();
		List<screept.crypter.group.GroupNode.Decision> all = manager.groups().with(groupId, n -> n.decisions());
		if (all != null) {
			for (screept.crypter.group.GroupNode.Decision d : all) {
				if (!givenVotes.contains(voteKey(groupId, d))) {
					out.add(d);
				}
			}
		}
		return out;
	}

	/** Coming back and reading the past are two questions with the same id */
	private static String voteKey(String groupId, screept.crypter.group.GroupNode.Decision d) {
		return groupId + "/" + d.id + (d.rejoin ? "/in" : "/past");
	}

	private void select(String key) {
		for (int i = 0; i < model.size(); i++) {
			if (model.get(i).key().equals(key)) {
				list.setSelectedIndex(i);
				list.ensureIndexIsVisible(i);
				return;
			}
		}
		openWhenHere = key; // not here yet: as soon as it comes
	}

	private void selectionChanged() {
		ChatItem item = list.getSelectedValue();
		LinkContact c = selected();
		String now = c == null ? null : c.id();
		if (shownContact != null && !shownContact.equals(now)) {
			speech.close();
			drafts.put(shownContact, input.getText()); // never sent by mistake to somebody else
		}
		if (now != null && !now.equals(shownContact)) {
			resync();
			input.setText(drafts.containsKey(now) ? drafts.remove(now) : "");
		}
		shownContact = now;
		replyBar.shown(now);
		if (item == null) {
			sides.show(side, "welcome");
		} else if (item.isGroup()) {
			groupPanel.show(manager.groups(), item.groupId);
			sides.show(side, "group");
		} else {
			sides.show(side, "person");
			renderConversation();
		}
		updateHeader();
		if (isActive() || !isShowing()) {
			seen();
		}
		list.repaint();
	}

	/** The open chat is in front of the user: nothing in it is new any more */
	/** Lines that only look alive are made again and who is away is called: nobody should need "reconnect" */
	private void resync() {
		if (manager != null) {
			manager.wakeUp();
		}
	}

	private void seen() {
		ChatItem item = list.getSelectedValue();
		if (item != null && manager != null) {
			if (item.isGroup()) {
				manager.groups().markRead(item.groupId);
				groupUnread.put(item.groupId, 0);
			} else {
				Integer fresh = unread.remove(item.contact.id());
				if (fresh != null) {
					keepUnread(item.contact);
					haveRead(item.contact, fresh);
				}
			}
			item.unread = 0;
			list.repaint();
		}
		updateBadge();
	}

	/** The last {@code count} messages of the contact are in front of the user now: the contact is told, if the user wants it */
	private void haveRead(LinkContact c, int count) {
		List<ChatMessage> lines = chats.get(c.id());
		if (lines == null || !manager.readReceipts()) {
			return;
		}
		java.util.LinkedList<String> marks = new java.util.LinkedList<String>();
		for (int i = lines.size() - 1; i >= 0 && marks.size() < Math.min(count, MOST_READS); i--) {
			ChatMessage m = lines.get(i);
			if (!m.mine && !m.transferring && m.error == null) {
				marks.addFirst(m.readMark());
			}
		}
		owedReads.computeIfAbsent(c.id(), k -> new ArrayList<String>()).addAll(marks);
		tellReads(c);
	}

	/** What cannot be told now is told when the contact is back */
	private void tellReads(final LinkContact c) {
		final boolean line = c.state() == LinkContact.State.ONLINE;
		if (!line && !manager.leavesLetters(c) || sender.isShutdown()) {
			return;
		}
		final List<String> marks = owedReads.remove(c.id());
		if (marks == null || marks.isEmpty()) {
			return;
		}
		final LinkSessionManager m = manager;
		sender.execute(() -> {
			// without a line each one is a letter: the last covers the others
			final List<String> left = new ArrayList<String>(line ? marks : marks.subList(marks.size() - 1, marks.size()));
			while (!left.isEmpty() && m.sendDelete(c, left.get(0))) {
				left.remove(0);
			}
			if (!left.isEmpty()) {
				SwingUtilities.invokeLater(() -> owedReads.computeIfAbsent(c.id(), k -> new ArrayList<String>()).addAll(0, left));
			}
		});
	}

	/** @return false when it does not say that one of our messages was read */
	private boolean wasRead(LinkContact c, byte[] tag) {
		List<ChatMessage> lines = chats.get(c.id());
		int at = -1;
		// the last of equal ones: who was away tells only the last read. First among what surely arrived, "at the server" may be old news
		for (int i = lines == null ? -1 : lines.size() - 1, first = Math.max(0, i + 1 - MOST_READS); i >= first; i--) {
			ChatMessage m = lines.get(i);
			if (m.mine && !m.read && !m.queued && (at < 0 || !m.atServer) && java.util.Arrays.equals(LinkSessionManager.textTag(m.readMark()), tag)) {
				at = i;
				if (!m.atServer) {
					break;
				}
			}
		}
		if (at < 0) {
			return false;
		}
		for (int i = 0; i <= at; i++) {
			ChatMessage m = lines.get(i);
			if (m.mine && !m.read && (i == at || !m.transferring && !m.queued)) {
				m.read = true;
				chatView.changed(m);
			}
		}
		final LinkSessionManager mgr = manager;
		final long until = lines.get(at).time;
		sender.execute(() -> mgr.setReadUntil(c, until));
		return true;
	}

	@Override
	public boolean showsRead() {
		return manager != null && manager.readReceipts();
	}

	/** The count of a saved chat is there again after closing ScreepT, like its messages */
	private void keepUnread(final LinkContact c) {
		final LinkSessionManager m = manager;
		final int n = c.isPersistent() && unread.containsKey(c.id()) ? unread.get(c.id()) : 0;
		if (c.unread() != n) {
			sender.execute(() -> m.setUnread(c, n));
		}
	}

	private void updateHeader() {
		LinkContact c = selected();
		if (c == null) {
			contactBanners.show(Collections.<ChatBanner>emptyList());
			awayShown = "";
			return;
		}
		avatar.setIcon(ChatStyle.avatarIcon(c.name(), c.id(), 40, c.avatar()));
		header.setText(c.name());
		safety.setText(I18n.t(c.isVerified() ? "chat.safety_done" : "chat.safety"));
		safety.setIcon(ChatStyle.icon(ChatStyle.Glyph.SHIELD, 16, c.isVerified() ? GREEN : ChatStyle.muted()));
		boolean sync = syncingUi;
		syncingUi = true;
		persistBox.setSelected(c.isPersistent());
		syncingUi = sync;
		boolean typing = isTyping(c);
		String text = typing ? I18n.t("chat.typing") : stateText(c);
		int left = typing ? 0 : c.postedTexts().size();
		if (!typing && c.queued() > 0) {
			text += "  -  " + ChatParts.count("chat.queued", c.queued());
		} else if (left > 0) {
			text += "  -  " + ChatParts.count("chat.left_there", left);
		}
		subtitle.setText(text);
		subtitle.setToolTipText(text);
		subtitle.setForeground(typing || c.isHere() ? ChatStyle.accent() : ChatStyle.muted());
		updateAway(c);
	}

	/** Online, or when the person was last there */
	private static String stateText(LinkContact c) {
		if (c.isHere()) {
			return I18n.t("chat.state_online");
		}
		if (c.lastSeen() == 0) {
			return I18n.t(c.state() == LinkContact.State.CONNECTING ? "chat.state_connecting" : "chat.state_offline");
		}
		return I18n.fmt("chat.last_seen", ChatParts.when(c.lastSeen()));
	}

	/** When a person stays unreachable for a while the chat says what to do about it, and does it with a button */
	private void updateAway(final LinkContact c) {
		trackAway(c);
		boolean alone = manager.meetsWithoutAddress(c);
		// with a relay or the server a closed address does not matter: only being unknown does
		String why = c.trouble() == null || c.trouble() == LinkTrouble.NO_ANSWER || (alone && c.trouble() != LinkTrouble.NOT_RECOGNIZED) ? null : "chat.away_" + c.trouble().name().toLowerCase(java.util.Locale.ROOT);
		final boolean shut = !alone && c.viaServer() && manager.serverClosed();
		final boolean letters = manager.leavesLetters(c);
		final String waits = manager.whyItWaits(c);
		String show = isAway(c) && !notBack().contains(c) ? c.id() + c.name() + alone + why + shut + letters + waits : ""; // the notice about the move says it already
		if (show.equals(awayShown)) {
			return;
		}
		awayShown = show;
		List<ChatBanner> banners = new ArrayList<ChatBanner>();
		if (!show.isEmpty()) {
			boolean waiting = !waits.isEmpty() && !shut; // texts are waiting here: why, and what to do, matters more than the rest
			ChatBanner b = new ChatBanner(waiting ? NoticeBar.Level.WARN : NoticeBar.Level.INFO, I18n.fmt(waiting ? "chat.wait_" + waits : shut ? "chat.away_server_closed" : why != null ? why : letters ? "chat.away_letters" : alone ? "chat.away_alone" : "chat.away_text", c.name()));
			if (waiting && LinkSessionManager.WAIT_OFF.equals(waits)) {
				b.action(I18n.t("chat.wait_allow"), () -> allowServer(c));
			}
			b.action(I18n.t("chat.connect"), () -> {
				manager.open(c);
				status.setText(I18n.fmt("chat.calling", c.name()));
			});
			if (shut) {
				b.action(I18n.t("chat.server_write_code"), this::settingsDialog);
			}
			banners.add(alone && c.trouble() != LinkTrouble.NOT_RECOGNIZED ? b : b.action(I18n.t("chat.invite_again"), () -> inviteAgain(c)));
		}
		contactBanners.show(banners);
	}

	private void allowServer(final LinkContact c) {
		final LinkSessionManager m = manager;
		sender.execute(() -> {
			m.setViaServer(c, true);
			SwingUtilities.invokeLater(() -> {
				if (c == selected()) {
					updateHeader();
				}
			});
		});
	}

	/** Remembers since when somebody cannot be reached */
	private void trackAway(LinkContact c) {
		if (c.isHere()) {
			awaySince.remove(c.id());
		} else if (!awaySince.containsKey(c.id())) {
			awaySince.put(c.id(), System.currentTimeMillis());
		}
	}

	/** Not only for the moment it takes to connect again */
	private boolean isAway(LinkContact c) {
		Long since = awaySince.get(c.id());
		return since != null && System.currentTimeMillis() - since >= AWAY_MILLIS;
	}

	/** Every second: who is away, and what the notices about it say */
	private void checkAway() {
		if (manager == null) {
			return;
		}
		for (LinkContact c : manager.contacts()) {
			trackAway(c);
			if (ownMove != null && c.isHere() && c.lastSeen() > ownMoveTime) {
				waitedAfterMove.remove(c.id());
			}
		}
		if (!names(notBack()).equals(notBackShown)) {
			refreshGlobal();
		}
		groupPanel.checkAway();
	}

	/** Labels and buttons change language by themselves; what is painted or made of several texts is written again here */
	private void checkLanguage() {
		if (manager == null || shownLanguage.equals(I18n.getLanguage())) {
			return;
		}
		shownLanguage = I18n.getLanguage();
		awayShown = "";
		refreshContacts();
		refreshGlobal();
		updateHeader();
		renderConversation();
		groupPanel.languageChanged();
		repaint();
	}

	/** Who was not found again since the address of this PC changed, and may need a new invite */
	private List<LinkContact> notBack() {
		List<LinkContact> out = new ArrayList<LinkContact>();
		if (ownMove != null) {
			for (LinkContact c : manager.contacts()) {
				if (waitedAfterMove.contains(c.id()) && isAway(c) && !manager.meetsWithoutAddress(c)) {
					out.add(c);
				}
			}
		}
		return out;
	}

	private static String names(List<LinkContact> people) {
		StringBuilder sb = new StringBuilder();
		for (LinkContact c : people) {
			sb.append(sb.length() == 0 ? "" : ", ").append(c.name());
		}
		return sb.toString();
	}

	/** One button for each person: an invite is good for one only */
	private ChatBanner withInvites(ChatBanner banner, List<LinkContact> people) {
		for (final LinkContact c : people.subList(0, Math.min(MAX_INVITE_BUTTONS, people.size()))) {
			String name = c.name().length() > 20 ? c.name().substring(0, 18) + "..." : c.name();
			banner.action(I18n.fmt("chat.invite_again_who", name), () -> inviteAgain(c));
		}
		return banner;
	}

	/** What to do when nobody of a group can be reached, or null when there is nothing to say (a relay keeps the messages for who is away) */
	ChatBanner groupAway(String group) {
		screept.crypter.link.LinkGroups groups = manager.groups();
		Integer members = groups.with(group, n -> n.members().size());
		String relay = groups.with(group, n -> n.relay());
		List<LinkContact> people = groups.contactsIn(group);
		if (members == null || members < 2 || people.isEmpty() || (relay != null && !relay.isEmpty())) {
			return null;
		}
		List<LinkContact> toInvite = new ArrayList<LinkContact>();
		for (LinkContact c : people) {
			if (!isAway(c)) {
				return null;
			}
			if (!manager.meetsWithoutAddress(c)) {
				toInvite.add(c);
			}
		}
		return withInvites(new ChatBanner(NoticeBar.Level.INFO, I18n.t(toInvite.isEmpty() ? "chat.group_away_alone" : "chat.group_away")), toInvite);
	}

	/** The address of a device that calls and is not in the list, until the user has read about it */
	private String stranger;

	@Override
	public void unknownCaller(final String host) {
		SwingUtilities.invokeLater(() -> {
			stranger = host;
			refreshGlobal();
		});
	}

	@Override
	public void namedInvite(final LinkSessionManager.NamedInvite invite) {
		SwingUtilities.invokeLater(() -> {
			for (java.util.Iterator<LinkSessionManager.NamedInvite> it = namedInvites.iterator(); it.hasNext();) {
				if (it.next().username().equalsIgnoreCase(invite.username())) {
					it.remove(); // the last one is the good one
				}
			}
			namedInvites.add(invite);
			refreshGlobal();
			notifyIncoming(invite.username(), I18n.t("chat.named_invite_short"), "c" + invite.contactId());
		});
	}

	private void answerNamed(final LinkSessionManager.NamedInvite invite, boolean yes) {
		namedInvites.remove(invite);
		refreshGlobal();
		final LinkSessionManager m = manager;
		if (!yes || invite.isExpired()) {
			m.declineNamed(invite);
			if (yes) {
				status.warn(I18n.t("chat.invite_expired"));
			}
			return;
		}
		status.setText(I18n.t("chat.join_connecting"));
		new SwingWorker<String, Void>() {
			@Override
			protected String doInBackground() throws Exception {
				try {
					return "c" + m.acceptNamed(invite).id();
				} catch (IOException | CryptoException e) {
					if (!LinkSessionManager.canWait(e)) {
						throw e;
					}
					m.waitForInviter(invite, null);
					return "";
				}
			}

			@Override
			protected void done() {
				try {
					String key = get();
					if (key.isEmpty()) {
						status.clear();
						refreshGlobal(); // it says that we wait
						return;
					}
					openWhenHere = key;
					refreshContacts();
					status.setText(I18n.fmt("chat.join_wait", invite.username()));
				} catch (Exception ex) {
					if (manager == m) {
						namedInvites.add(invite); // to try again
						refreshGlobal();
						ChatParts.tell(LinkChatFrame.this, I18n.t("chat.join_title"), joinProblem(ex));
					}
				}
			}
		}.execute();
	}

	@Override
	public void joinEnded(final LinkWaitingJoin join, final LinkContact contact, final Exception problem) {
		SwingUtilities.invokeLater(() -> {
			if (manager == null) {
				return;
			}
			if (problem != null) {
				endedJoins.add(join.isGroup() ? join.groupName() + ": " + I18n.t("chat.join_over") : I18n.t("chat.join_over"));
			} else {
				status.ok(I18n.fmt("chat.join_wait", contact == null ? join.groupName() : contact.name()));
				refreshContacts();
			}
			refreshGlobal();
		});
	}

	/** What we wait for, with the way to give up */
	private ChatBanner waitingBanner(final LinkWaitingJoin join) {
		java.util.Date until = new java.util.Date(join.expiresAtMillis());
		boolean today = until.getTime() - System.currentTimeMillis() < 12 * 3600000L;
		String when = (today ? java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT) : java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT)).format(until);
		String text = I18n.fmt("chat.join_waiting", when);
		return new ChatBanner(NoticeBar.Level.INFO, join.isGroup() ? join.groupName() + ": " + text : text).action(I18n.t("chat.cancel"), () -> {
			final LinkSessionManager m = manager;
			sender.execute(() -> {
				m.stopWaiting(join);
				SwingUtilities.invokeLater(this::refreshGlobal);
			});
		});
	}

	/** Asks the server how it is, off the screen thread */
	private void askServer(final java.util.function.Consumer<String> then) {
		final LinkSessionManager m = manager;
		if (!m.serverEnabled()) {
			return;
		}
		new SwingWorker<String, Void>() {
			@Override
			protected String doInBackground() {
				return m.serverCheck();
			}

			@Override
			protected void done() {
				try {
					then.accept(get());
				} catch (Exception ignored) {
					// closing: the next look says it
				}
			}
		}.execute();
	}

	private void showServerState(JLabel label) {
		String state = manager == null || !manager.serverEnabled() ? "" : manager.serverStatus();
		boolean shut = LinkSessionManager.SERVER_CLOSED.equals(state);
		label.setText(state.isEmpty() ? "" : ChatParts.wrap(shut ? serverClosedText() : LinkSessionManager.SERVER_BUSY.equals(state) ? I18n.t("chat.server_busy")
				: escape(I18n.fmt("chat.server_status", ChatParts.problem(state))), 420));
		label.setForeground(shut ? NoticeBar.colorOf(NoticeBar.Level.WARN) : ChatStyle.muted());
	}

	/** The server lets in only who has its code: why, and what to do without it (HTML) */
	private static String serverClosedText() {
		return I18n.t("chat.server_closed").replace("\n", "<br>");
	}

	/** Why an invite could not be used, and what to do about it (HTML) */
	private static String joinProblem(Exception ex) {
		Throwable cause = ex.getCause() == null || ex instanceof LinkTrouble.JoinException ? ex : ex.getCause();
		LinkTrouble why = cause instanceof LinkTrouble.JoinException ? ((LinkTrouble.JoinException) cause).trouble() : null;
		if (LinkSessionManager.isCodeNeeded(cause)) {
			return serverClosedText();
		}
		if (why == null) {
			return escape(I18n.fmt("chat.join_failed", ChatParts.problem(cause.getMessage()))) + "<br>" + I18n.t("chat.join_failed_help");
		}
		String text = I18n.t("chat.join_" + why.name().toLowerCase(java.util.Locale.ROOT)).replace("\n", "<br>");
		return why == LinkTrouble.SERVER_PROBLEM && cause.getCause() != null ? text + "<br>" + escape(I18n.fmt("chat.server_check_failed", ChatParts.problem(cause.getCause().getMessage()))) : text;
	}

	/** What does not belong to one chat only: always in sight above the conversation until it is answered */
	private void refreshGlobal() {
		if (manager == null) {
			return;
		}
		List<ChatBanner> banners = new ArrayList<ChatBanner>();
		final screept.crypter.link.LinkGroups groups = manager.groups();
		for (final screept.crypter.link.LinkGroups.JoinOffer offer : groups.pendingOffers(null)) {
			String who = offer.request.name();
			String extra = offer.request.wantsHistory() ? " " + I18n.t("chat.group_import_history") : "";
			banners.add(new ChatBanner(NoticeBar.Level.WARN, I18n.fmt("chat.group_offer_link", who, offer.via == null ? who : offer.via.name(), offer.groupName, extra))
					.action(I18n.t("chat.accept"), () -> acceptOffer(offer)).action(I18n.t("chat.reject"), () -> {
						groups.declineJoin(offer);
						groupUpdated(offer.groupIdHex, 0);
					}));
		}
		for (final String id : groups.ids()) {
			for (final screept.crypter.group.GroupNode.Decision d : openVotes(id)) {
				if (laterVotes.contains(voteKey(id, d))) {
					continue;
				}
				banners.add(new ChatBanner(NoticeBar.Level.WARN, groups.title(id) + ": " + I18n.fmt(d.rejoin ? "chat.group_vote_rejoin" : "chat.group_vote_history", d.who,
						d.approvals, d.required)).action(I18n.t("chat.group_approve"), () -> approve(id, d)).action(I18n.t("chat.group_later"), () -> {
							laterVotes.add(voteKey(id, d));
							refreshGlobal();
							groupPanel.refresh();
						}));
			}
		}
		for (final LinkSessionManager.NamedInvite i : namedInvites) {
			String who = i.name().isEmpty() || i.name().equalsIgnoreCase(i.username()) ? i.username() : i.username() + " (" + i.name() + ")";
			banners.add(0, new ChatBanner(NoticeBar.Level.WARN, I18n.fmt("chat.named_invite", who)).action(I18n.t("chat.accept"), () -> answerNamed(i, true))
					.action(I18n.t("chat.reject"), () -> answerNamed(i, false)));
		}
		if (stranger != null) {
			banners.add(0, new ChatBanner(NoticeBar.Level.WARN, I18n.fmt("chat.unknown_caller", stranger)).action(I18n.t("chat.invite"), () -> {
				stranger = null;
				refreshGlobal();
				inviteDialog();
			}).action(I18n.t("chat.understood"), () -> {
				stranger = null;
				refreshGlobal();
			}));
		}
		for (final String over : endedJoins) {
			banners.add(new ChatBanner(NoticeBar.Level.WARN, over).action(I18n.t("chat.understood"), () -> {
				endedJoins.remove(over);
				refreshGlobal();
			}));
		}
		for (LinkWaitingJoin join : manager.waitingJoins()) {
			banners.add(waitingBanner(join));
		}
		List<LinkContact> notBack = notBack();
		notBackShown = names(notBack);
		if (!notBack.isEmpty()) {
			banners.add(0, withInvites(new ChatBanner(NoticeBar.Level.WARN, I18n.fmt("chat.moved_text", notBackShown, ownMove[0], ownMove[1])), notBack)
					.action(I18n.t("chat.understood"), () -> {
						ownMove = null;
						refreshGlobal();
					}));
		}
		if (banners.size() > MAX_BANNERS - (dataBannerOpen ? 1 : 0)) {
			// the others come as soon as these are answered
			banners = new ArrayList<ChatBanner>(banners.subList(0, MAX_BANNERS - (dataBannerOpen ? 1 : 0)));
		}
		if (dataBannerOpen) {
			banners.add(new ChatBanner(NoticeBar.Level.WARN, I18n.fmt("chat.data_text", KeysDialog.folder().getAbsolutePath())).action(I18n.t("chat.data_files"), this::dataDialog)
					.action(I18n.t("chat.data_open"), this::openDataFolder)
					.action(I18n.t("chat.understood"), () -> {
						dataBannerOpen = false;
						refreshGlobal();
					}));
		}
		globalBanners.show(banners);
	}

	void approve(final String groupId, final screept.crypter.group.GroupNode.Decision d) {
		final screept.crypter.link.LinkGroups groups = manager.groups();
		final String key = voteKey(groupId, d);
		givenVotes.add(key);
		sender.execute(() -> {
			try {
				groups.approve(groupId, d.id);
			} catch (IOException | CryptoException e) {
				SwingUtilities.invokeLater(() -> {
					givenVotes.remove(key); // still to be given
					status.warn(GroupChatPanel.problem(e));
					groupUpdated(groupId, 0);
				});
			}
		});
		refreshContacts();
		refreshGlobal();
		groupPanel.refresh();
	}

	/** The votes of a group put off with "Later" */
	List<screept.crypter.group.GroupNode.Decision> putOff(String groupId) {
		List<screept.crypter.group.GroupNode.Decision> out = new ArrayList<screept.crypter.group.GroupNode.Decision>();
		for (screept.crypter.group.GroupNode.Decision d : openVotes(groupId)) {
			if (laterVotes.contains(voteKey(groupId, d))) {
				out.add(d);
			}
		}
		return out;
	}

	/** A copy of the private key where the user wants it, as it is on the disk: still encrypted with its password */
	private void exportKey() {
		if (!keyPrompt.test(I18n.fmt("chat.key_export_text", I18n.t("pubkeys.restore")))) {
			return; // cancelled by user
		}
		File target = keyTarget.get();
		if (target == null) {
			return; // cancelled by user
		}
		try {
			if (KeysDialog.folder().getCanonicalFile().equals(target.getCanonicalFile().getParentFile())) {
				status.warn(I18n.t("chat.key_export_same")); // no copy there, and never over the files of the chat
				return;
			}
			if (target.exists() && !ChatParts.confirm(this, I18n.t("chat.key_export"), I18n.fmt("chat.overwrite", target.getName()), I18n.t("chat.key_export_yes"))) {
				return; // cancelled by user
			}
			Files.copy(KeysDialog.identityFile().toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			status.ok(I18n.fmt("chat.saved_to", target.getAbsolutePath()));
		} catch (IOException e) {
			status.error(I18n.fmt("chat.save_failed", ChatParts.problem(e.getMessage())));
		}
	}

	private void dataDialog() {
		JDialog d = buildDataDialog();
		d.setVisible(true);
		d.dispose();
	}

	/** File by file, what is in the data folder and what is lost without it: the private key is there too, and not only the chat uses it */
	JDialog buildDataDialog() {
		final JDialog d = new JDialog(this, I18n.t("chat.data_files_title"), true);
		JPanel p = new JPanel(new MigLayout("insets 14, wrap 2", "[]16[grow, fill]", "[]8[]"));
		p.add(ChatParts.wrapped(escape(I18n.fmt("chat.data_text", KeysDialog.folder().getAbsolutePath())), 520), "span 2, gapbottom 6");
		String[][] files = { { "my_private_key.scptkey", "key" }, { "my_private_key_*.scptkey", "oldkeys" }, { "link_chat.state*", "state" }, { "link-groups.scpt", "groups" },
				{ "link_chat_*.hist, *.blob", "history" }, { "contacts.properties", "people" }, { "*.old", "old" } };
		for (String[] f : files) {
			JLabel name = new JLabel(f[0]);
			name.setFont(name.getFont().deriveFont(java.awt.Font.BOLD));
			p.add(name, "top");
			p.add(ChatParts.wrapped(I18n.t("chat.data_f_" + f[1]), 340));
		}
		p.add(ChatParts.wrapped(escape(I18n.fmt("chat.data_vault", screept.gui.vault.Vault.libraryDir().getAbsolutePath())), 520), "span 2, gaptop 6");
		p.add(ChatParts.wrapped(I18n.t("chat.data_tip"), 520), "span 2");
		p.add(ChatParts.button("chat.data_open", this::openDataFolder), "span 2, split 2, right, growx 0, gaptop 6");
		p.add(ChatParts.button("chat.close", d::dispose), "growx 0");
		d.setContentPane(p);
		d.pack();
		d.setResizable(false);
		d.setLocationRelativeTo(this);
		return d;
	}

	/** The folder with the keys, the contacts, the groups and the saved chats, in the file manager of the system */
	private void openDataFolder() {
		final File folder = KeysDialog.folder();
		transfers.execute(() -> {
			try {
				java.awt.Desktop.getDesktop().open(folder);
			} catch (IOException | RuntimeException e) {
				SwingUtilities.invokeLater(() -> status.warn(folder.getAbsolutePath()));
			}
		});
	}

	private void acceptOffer(final screept.crypter.link.LinkGroups.JoinOffer offer) {
		final screept.crypter.link.LinkGroups groups = manager.groups();
		sender.execute(() -> {
			String problem = null;
			try {
				groups.acceptJoin(offer);
			} catch (IOException | CryptoException e) {
				problem = GroupChatPanel.problem(e);
			}
			final String shown = problem;
			SwingUtilities.invokeLater(() -> {
				if (shown != null) {
					status.warn(shown);
				} else if (Boolean.TRUE.equals(groups.with(offer.groupIdHex, n -> n.listsMember(offer.request)))) {
					status.ok(I18n.fmt("chat.group_let_in", offer.request.name(), offer.groupName));
				} else {
					status.ok(I18n.fmt("chat.group_votes_needed", offer.request.name()));
				}
				refreshGlobal();
				refreshContacts();
			});
		});
	}

	private void renderConversation() {
		LinkContact c = selected();
		if (c == null) {
			chatView.clear();
			return;
		}
		List<ChatMessage> all = chats.containsKey(c.id()) ? chats.get(c.id()) : Collections.<ChatMessage>emptyList();
		List<ChatMessage> shown = all.size() > MAX_SHOWN ? all.subList(all.size() - MAX_SHOWN, all.size()) : all;
		chatView.show(shown);
		for (int i = shown.size() - 1; i >= 0; i--) { // the last ones are in front of the user
			if (shown.get(i).isFile()) {
				prepareThumb(shown.get(i), true);
			}
		}
		chatView.setTyping(isTyping(c));
	}

	private ChatMessage remember(LinkContact c, ChatMessage m) {
		List<ChatMessage> lines = chats.get(c.id());
		if (lines == null) {
			lines = new ArrayList<ChatMessage>();
			chats.put(c.id(), lines);
		}
		lines.add(m);
		if (c == selected()) {
			chatView.append(m);
		}
		refreshSoon(); // the chat goes to the top, with its last line
		return m;
	}

	// --------------------------------------------------------------------------------------- sending

	private void inputChanged() {
		LinkContact c = selected();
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
		final LinkContact c = selected();
		String text = input.getText().trim();
		if (c == null || text.isEmpty() || manager == null) {
			return;
		}
		text = ChatMessage.compose(linesOf(c), replyBar.target(c.id()), text);
		if (text.length() > MAX_TEXT_CHARS) {
			status.warn(I18n.fmt("chat.too_long", MAX_TEXT_CHARS));
			return;
		}
		typingSentAt = 0;
		input.setText("");
		replyBar.clear();
		sendText(c, text);
	}

	private List<ChatMessage> linesOf(LinkContact c) {
		List<ChatMessage> lines = chats.get(c.id());
		return lines == null ? Collections.<ChatMessage>emptyList() : lines;
	}

	private void sendText(final LinkContact c, String text) {
		final ChatMessage m = remember(c, new ChatMessage(true, System.currentTimeMillis(), text, null));
		final LinkSessionManager mgr = manager;
		m.leaving = true;
		sender.execute(() -> {
			boolean left = false;
			try {
				left = mgr.send(c, m.text);
			} finally {
				final boolean gone = left;
				SwingUtilities.invokeLater(() -> {
					m.leaving = false;
					if (!gone) {
						markWaiting(c);
					}
				});
			}
		});
		maybeAutosave(c);
	}

	@Override
	public boolean canReply(ChatMessage m) {
		return manager != null && selected() != null && !m.transferring && m.error == null && !(m.isFile() && m.queued); // the answer would arrive before it
	}

	@Override
	public void reply(ChatMessage m) {
		LinkContact c = selected();
		if (c != null) {
			replyBar.answer(c.id(), m, c.name());
			input.requestFocusInWindow();
		}
	}

	@Override
	public void react(ChatMessage m, String emojiText) {
		LinkContact c = selected();
		String text = c == null || manager == null ? null : ChatMessage.react(linesOf(c), m, emojiText);
		if (text != null) {
			EmojiPicker.used(memory, emojiText);
			sendText(c, text);
		}
	}

	@Override
	public EmojiPicker.Memory emoji() {
		return memory;
	}

	@Override
	public String contactName() {
		LinkContact c = selected();
		return c == null ? null : c.name();
	}

	/** The paper clip: pictures and videos can be prepared before they leave, the other files go at once (picking them is the confirmation). */
	private void attachDialog() {
		LinkContact c = selected();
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
			List<File> files = java.util.Arrays.asList(chooser.getSelectedFiles());
			boolean plain = true;
			for (File f : files) {
				plain &= new OutgoingFile(f).kind == OutgoingFile.Kind.OTHER;
			}
			if (plain) {
				List<OutgoingFile> all = new ArrayList<OutgoingFile>();
				files.forEach(f -> all.add(new OutgoingFile(f)));
				sendFiles(c, all);
			} else {
				confirmAndSend(files);
			}
		} // else cancelled by user
	}

	/** Files dropped on the chat: ask first, then send. */
	private void confirmAndSend(List<File> files) {
		LinkContact c = selected();
		if (c == null || files.isEmpty() || !canSendFiles(c)) {
			return;
		}
		boolean any = false;
		for (File f : files) {
			any |= f.isFile();
		}
		List<OutgoingFile> ready = any ? SendFilesDialog.ask(this, c.name(), files, memory) : Collections.<OutgoingFile>emptyList();
		if (!ready.isEmpty()) {
			sendFiles(c, ready);
		} // else cancelled by user
	}

	/** Files go only to a version that knows them: said before the file is chosen, not after. Who is not there gets them later. */
	private boolean canSendFiles(LinkContact c) {
		if (manager == null) {
			return false;
		}
		if (c.state() == LinkContact.State.ONLINE && !c.takesFiles()) {
			status.warn(I18n.fmt("chat.file_old_peer", c.name()));
			return false;
		}
		return true;
	}

	private void sendFiles(final LinkContact c, final List<OutgoingFile> files) {
		if (!canSendFiles(c)) {
			return;
		}
		if (manager.trafficNote() && manager.passesServer(c)) {
			askTraffic(c, files);
		} else {
			sendNow(c, files);
		}
	}

	/** How long the server may take to say how much of it is used: the files do not wait longer */
	private static final int TRAFFIC_MILLIS = 2500;

	/** The files pass through the server, which has a limit for a day: says how much of it is left, then sends */
	private void askTraffic(final LinkContact c, final List<OutgoingFile> files) {
		final LinkSessionManager m = manager;
		final java.util.concurrent.FutureTask<LinkServerClient.Traffic> question = new java.util.concurrent.FutureTask<>(() -> m.serverTraffic(c));
		Thread asking = new Thread(question, "chat-traffic");
		asking.setDaemon(true);
		asking.start();
		new SwingWorker<LinkServerClient.Traffic, Void>() {
			@Override
			protected LinkServerClient.Traffic doInBackground() throws Exception {
				return question.get(TRAFFIC_MILLIS, java.util.concurrent.TimeUnit.MILLISECONDS);
			}

			@Override
			protected void done() {
				LinkServerClient.Traffic traffic = null;
				try {
					traffic = get();
				} catch (Exception e) {
					// it does not say it: the files leave as always
				}
				if (m != manager) {
					return; // closed in the meantime
				}
				long size = 0;
				for (OutgoingFile f : files) {
					size += f.file.isFile() && f.size() <= LinkFiles.MAX_FILE_BYTES ? f.size() : 0;
				}
				if (traffic == null || size == 0 || trafficPrompt.test(trafficPanel(traffic, size))) {
					sendNow(c, files);
				} // else cancelled by user
			}
		}.execute();
	}

	private JPanel trafficPanel(LinkServerClient.Traffic traffic, long size) {
		JPanel p = new JPanel(new MigLayout("insets 0, wrap 1", "[grow, fill]"));
		int after = traffic.percent(size);
		p.add(ChatParts.wrapped(I18n.fmt("chat.traffic_text", ChatStyle.size(size), traffic.percent(0), after), 400));
		javax.swing.JProgressBar bar = new javax.swing.JProgressBar(0, 100);
		bar.setValue(Math.min(100, after));
		p.add(bar, "gaptop 8, h 8!");
		if (after > 100) {
			JLabel over = ChatParts.wrapped(I18n.t("chat.traffic_over"), 400);
			over.setForeground(NoticeBar.colorOf(NoticeBar.Level.WARN));
			p.add(over, "gaptop 8");
		}
		p.add(ChatParts.hint(I18n.fmt("chat.traffic_where", escape(I18n.t("chat.server_title"))), 400), "gaptop 8");
		final JCheckBox hide = new JCheckBox(I18n.t("chat.traffic_hide"));
		hide.setName("chat.traffic_hide");
		hide.addActionListener(e -> manager.setTrafficNote(!hide.isSelected()));
		p.add(hide, "gaptop 8");
		return p;
	}

	private void showTraffic(final JLabel label) {
		final LinkSessionManager m = manager;
		final LinkContact c = selected();
		new SwingWorker<LinkServerClient.Traffic, Void>() {
			@Override
			protected LinkServerClient.Traffic doInBackground() throws Exception {
				return m.serverTraffic(c);
			}

			@Override
			protected void done() {
				try {
					LinkServerClient.Traffic t = get();
					label.setText(t == null ? "" : ChatParts.wrap(I18n.fmt("chat.traffic_state", t.percent(0), t.limit(0) >> 20,
							java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(new java.util.Date(t.resetsSeconds * 1000))), 420));
				} catch (Exception e) {
					label.setText(""); // the state of the server is told next to it
				}
			}
		}.execute();
	}

	private void sendNow(final LinkContact c, List<OutgoingFile> files) {
		for (final OutgoingFile f : files) {
			if (!f.file.isFile()) {
				continue;
			}
			// a picture can become small enough
			if (f.file.length() > (f.kind == OutgoingFile.Kind.PICTURE ? 4 : 1) * LinkFiles.MAX_FILE_BYTES) {
				status.warn(I18n.fmt("chat.file_too_big", f.file.getName()));
				continue;
			}
			final ChatMessage m = new ChatMessage(true, System.currentTimeMillis(), "", f.file.getName());
			m.total = f.file.length();
			m.transferring = true;
			inPreparation++;
			remember(c, m);
			preparing.execute(() -> {
				String problem = null;
				OutgoingFile.Ready made = null;
				try {
					made = f.ready();
					if (made.data.length > LinkFiles.MAX_FILE_BYTES) {
						problem = I18n.fmt("chat.file_too_big", f.file.getName());
					}
				} catch (OutgoingFile.NotCleaned e) {
					problem = I18n.fmt("chat.send_not_cleaned", f.file.getName());
				} catch (IOException | OutOfMemoryError e) {
					problem = f.file.getName() + ": " + e.getMessage();
				}
				final String why = problem;
				final OutgoingFile.Ready ready = made;
				prepared.add(() -> sendReady(c, m, ready, why));
				SwingUtilities.invokeLater(this::takePrepared);
			});
		}
	}

	private void sendReady(LinkContact c, ChatMessage m, OutgoingFile.Ready ready, String problem) {
		inPreparation--;
		if (manager == null || transfers.isShutdown() || !linesOf(c).contains(m)) {
			return;
		}
		m.transferring = false;
		if (problem != null) {
			m.error = problem;
			status.warn(problem);
			chatView.changed(m);
			return;
		}
		m.fileName = ready.name;
		m.data = ready.data;
		m.total = ready.data.length;
		m.queued = true;
		chatView.changed(m);
		prepareThumb(m, true);
		keepWaiting(); // on the disk before it leaves: closing in the middle does not lose it
		sendWaitingFile(c);
		if (m.queued && !c.isHere()) {
			status.setText(I18n.fmt("chat.file_offline", c.name()));
			manager.callIn(c, true);
		}
	}

	/** Waits for the files just chosen: closing now would lose them without a word */
	private void finishPreparing() {
		if (inPreparation == 0) {
			return;
		}
		setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
		long end = System.currentTimeMillis() + PREPARE_MILLIS;
		try {
			while (inPreparation > 0 && System.currentTimeMillis() < end) {
				Runnable next = prepared.poll(200, java.util.concurrent.TimeUnit.MILLISECONDS);
				if (next != null) {
					next.run();
				}
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		setCursor(Cursor.getDefaultCursor());
	}

	private void takePrepared() {
		for (Runnable next = prepared.poll(); next != null; next = prepared.poll()) {
			next.run();
		}
	}

	/** A file of ours has not reached this contact yet */
	private boolean isSending(LinkContact c) {
		for (ChatMessage m : linesOf(c)) {
			if (m.mine && m.isFile() && m.error == null && (m.queued || m.transferring)) {
				return true;
			}
		}
		return false;
	}

	private ChatMessage firstWaitingFile(LinkContact c) {
		List<ChatMessage> lines = chats.get(c.id());
		if (lines != null) {
			for (ChatMessage m : lines) {
				if (m.mine && m.queued && m.isFile()) {
					return m;
				}
			}
		}
		return null;
	}

	/** Every second: a contact may have come back without a word, and a try that failed has its pause */
	private void sendWaitingFiles() {
		if (manager != null) {
			for (LinkContact c : manager.contacts()) {
				if (firstWaitingFile(c) != null) {
					manager.callIn(c, false);
					sendWaitingFile(c);
				}
			}
		}
	}

	/** The first file that waits for this contact leaves, if it is there; the others follow one by one */
	private void sendWaitingFile(final LinkContact c) {
		final ChatMessage m = manager == null || transfers.isShutdown() || !c.isHere() || sendingFiles.contains(c.id()) ? null : firstWaitingFile(c);
		Long rest = filesRestUntil.get(c.id());
		if (m == null || rest != null && Math.abs(rest - System.currentTimeMillis()) <= FILE_AWAY_MILLIS && System.currentTimeMillis() < rest) {
			return;
		}
		filesRestUntil.remove(c.id());
		sendingFiles.add(c.id());
		m.queued = false;
		m.transferring = true;
		chatView.changed(m);
		final LinkSessionManager mgr = manager;
		transfers.execute(() -> {
			String problem = null;
			byte[] bytes = null;
			try {
				bytes = m.bytes();
				if (bytes == null) {
					m.tries = FILE_TRIES;
					throw new IOException(I18n.t("chat.file_missing"));
				}
				mgr.sendFile(c, m.fileName, bytes, done -> {
					m.done = done;
					repaintLater(m);
				});
				m.done = m.total;
			} catch (IOException | RuntimeException | OutOfMemoryError e) {
				problem = e.getMessage() == null ? "error" : e.getMessage();
			}
			final String failure = problem;
			final byte[] sent = bytes;
			SwingUtilities.invokeLater(() -> {
				if (m.waitingCopy != null && failure != null) {
					m.data = sent; // if it is given up, its copy goes away
				}
				fileLeft(c, m, failure);
				if (m.queued && m.waitingCopy != null) {
					m.data = null;
				}
			});
		});
	}

	private void fileLeft(LinkContact c, ChatMessage m, String failure) {
		sendingFiles.remove(c.id());
		m.transferring = false;
		if (failure != null) {
			boolean away = LinkFiles.ERR_OFFLINE.equals(failure);
			m.done = 0;
			m.tries += away ? 0 : 1;
			if (!LinkFiles.ERR_TOO_BIG.equals(failure) && m.tries < FILE_TRIES) {
				m.queued = true; // the line dropped half way: it begins again
				filesRestUntil.put(c.id(), System.currentTimeMillis() + (away ? FILE_AWAY_MILLIS : FILE_REST_MILLIS));
			} else {
				m.error = failure;
			}
		}
		chatView.changed(m);
		if (manager != null) {
			keepReceived(c); // its copy among the waiting ones goes away only when it is in the conversation
			keepWaiting();
			sendWaitingFile(c);
		}
	}

	/** The files that wait in the saved chats are on the disk too, and only those */
	private void keepWaiting() {
		if (manager == null || outbox == null || saver.isShutdown()) {
			return;
		}
		final Map<String, FileOutbox.Waiting> wanted = new LinkedHashMap<String, FileOutbox.Waiting>();
		for (LinkContact c : manager.contacts()) {
			List<ChatMessage> lines = c.isPersistent() ? chats.get(c.id()) : null;
			for (ChatMessage m : lines == null ? Collections.<ChatMessage>emptyList() : lines) {
				if (m.mine && m.isFile() && m.error == null && m.hasData() && (m.queued || m.transferring || m.waitingId != null && !m.persisted)) {
					if (m.waitingId == null) {
						m.waitingId = java.util.UUID.randomUUID().toString();
					}
					wanted.put(m.waitingId, new FileOutbox.Waiting(c.id(), m));
				}
			}
		}
		final FileOutbox box = outbox;
		saver.execute(() -> {
			try {
				box.keep(wanted);
			} catch (IOException | CryptoException e) {
				SwingUtilities.invokeLater(() -> status.error(I18n.fmt("chat.save_failed", ChatParts.problem(e.getMessage()))));
			}
		});
	}

	private void repaintLater(final ChatMessage m) {
		if (m.repaintPending.compareAndSet(false, true)) {
			SwingUtilities.invokeLater(() -> {
				m.repaintPending.set(false);
				chatView.changed(m);
			});
		}
	}

	/** A file on the disk that is bigger than this is read only if its name says that it is a picture */
	private static final int MAX_GUESSED = 2 << 20;
	private static final java.util.regex.Pattern PICTURE = java.util.regex.Pattern.compile("(?i).*\\.(jpe?g|jpe|jfif|png|gif|bmp|webp|tiff?)");

	/** Decodes the picture of a file (when it is one), here or on the picture thread; the bubble is redrawn after. */
	private void prepareThumb(final ChatMessage m, boolean inBackground) {
		if (m.decodeStarted || !m.hasData() || decoder.isShutdown() || m.data == null && m.size() > MAX_GUESSED && !PICTURE.matcher(m.fileName).matches()) {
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
		try {
			BufferedImage img = ChatImages.decode(m.bytes());
			if (img != null) {
				m.thumb = ChatImages.fit(img, 320, 260);
			}
		} catch (OutOfMemoryError e) {
			m.thumb = null; // it stays a file, that can be saved
		}
	}

	private void installFileDrop(final JComponent target) {
		final DropTarget original = target.getDropTarget();
		target.setDropTarget(new DropTarget(target, DnDConstants.ACTION_COPY, null, true) {
			private static final long serialVersionUID = 1L;

			private boolean files(DropTargetDragEvent e) {
				return e.isDataFlavorSupported(DataFlavor.javaFileListFlavor) && selected() != null;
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
				if (e.isDataFlavorSupported(DataFlavor.javaFileListFlavor) && selected() != null) {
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
		LinkContact c = selected();
		if (c != null && !isTyping(c) && typingUntil.remove(c.id()) != null) {
			updateHeader();
			chatView.setTyping(false);
		} else if (c != null) {
			updateAway(c);
		}
	}

	// ----------------------------------------------------------------------------------------- actions

	@Override
	public void openImage(final ChatMessage m) {
		if (!m.hasData()) {
			return;
		}
		setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
		decoder.execute(() -> {
			final BufferedImage img = ChatImages.decode(m.bytes());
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
		if (!m.hasData()) {
			return;
		}
		JFileChooser chooser = new NativeFileChooser();
		chooser.setDialogTitle(I18n.t(m.thumb != null ? "chat.menu_save_image" : "chat.menu_save_file"));
		chooser.setSelectedFile(new File(LinkFiles.safeName(m.fileName)));
		if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
			return; // cancelled by user
		}
		final File target = chooser.getSelectedFile();
		if (target.exists() && JOptionPane.showConfirmDialog(this, I18n.fmt("chat.overwrite", target.getName()), I18n.t("chat.title"),
				JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
			return; // cancelled by user
		}
		decoder.execute(() -> {
			String error = null;
			try {
				byte[] data = m.bytes();
				if (data == null) {
					throw new IOException(I18n.t("chat.file_missing"));
				}
				Files.write(target.toPath(), data);
			} catch (IOException | OutOfMemoryError e) {
				error = String.valueOf(e.getMessage());
			}
			final String failure = error;
			SwingUtilities.invokeLater(() -> {
				if (failure == null) {
					status.ok(I18n.fmt("chat.saved_to", target.getAbsolutePath()));
				} else {
					status.error(I18n.fmt("chat.save_failed", ChatParts.problem(failure)));
				}
			});
		});
	}

	@Override
	public void read(ChatMessage message) {
		speech.read(LinkQuote.body(message.text));
	}

	@Override
	public void copy(ChatMessage m) {
		if (!m.isFile()) {
			Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(ChatMessage.words(linesOf(selected()), m, m)), null);
			return;
		}
		decoder.execute(() -> {
			final BufferedImage img = ChatImages.decode(m.bytes());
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
			if (isDeleted(contact)) {
				return;
			}
			refreshSoon();
			markWaiting(contact);
			Long rest = filesRestUntil.get(contact.id());
			if (contact.state() == LinkContact.State.ONLINE && rest != null && rest - System.currentTimeMillis() > FILE_REST_MILLIS) {
				filesRestUntil.remove(contact.id()); // it was away, and it is back
			}
			sendWaitingFile(contact);
			tellReads(contact);
			if (contact == selected()) {
				updateHeader();
			}
		});
	}

	/**
	 * Shows where each of my last texts is: still here, left at the server, or arrived. After a restart the texts on their way come back
	 * from the saved state: a line is added for those that the saved history does not have.
	 */
	private void markWaiting(LinkContact contact) {
		List<String> here = contact.queuedTexts();
		List<String> left = contact.postedTexts();
		List<ChatMessage> lines = chats.get(contact.id());
		for (int i = lines == null ? -1 : lines.size() - 1; i >= 0; i--) {
			ChatMessage m = lines.get(i);
			if (!m.mine || m.isFile()) {
				continue;
			}
			// the last of the same texts first: what was written later leaves later
			boolean queued = here.contains(m.text);
			if (queued) {
				here.remove(here.lastIndexOf(m.text));
			}
			boolean atServer = !queued && left.contains(m.text);
			if (atServer) {
				left.remove(left.lastIndexOf(m.text));
			}
			if (m.queued != queued || m.atServer != atServer) {
				m.queued = queued;
				m.atServer = atServer;
				chatView.changed(m);
			}
		}
		if (restored.add(contact.id())) { // only once: a line deleted here must not come back
			for (int i = 0; i < left.size() + here.size(); i++) {
				boolean atServer = i < left.size();
				ChatMessage m = remember(contact, new ChatMessage(true, System.currentTimeMillis(), atServer ? left.get(i) : here.get(i - left.size()), null));
				m.queued = !atServer;
				m.atServer = atServer;
				chatView.changed(m);
			}
		}
	}

	@Override
	public void contactsChanged() {
		SwingUtilities.invokeLater(() -> {
			if (manager != null) {
				refreshContacts();
				refreshGlobal();
			}
		});
	}

	@Override
	public void notice(final LinkContact contact, final String code) {
		SwingUtilities.invokeLater(() -> {
			String text = I18n.fmt("chat.event_" + code, contact.name());
			if (LinkSessionManager.NOTICE_REUNITED.equals(code)) {
				status.ok(text);
			} else if (LinkSessionManager.NOTICE_NOT_ACCEPTED.equals(code)) {
				forgetConversation(contact);
				refreshContacts();
				status.warn(text);
			} else {
				status.setText(text);
			}
		});
	}

	@Override
	public void ownAddressChanged(final String before, final String now, boolean publicOne) {
		SwingUtilities.invokeLater(() -> {
			if (manager == null) {
				return;
			}
			ownMove = new String[] { before, now };
			ownMoveTime = System.currentTimeMillis();
			waitedAfterMove.clear();
			for (LinkContact c : manager.contacts()) {
				waitedAfterMove.add(c.id());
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
		arrived(() -> {
			if (isDeleted(contact)) {
				return;
			}
			typingUntil.remove(contact.id());
			ChatMessage m = remember(contact, new ChatMessage(false, timeMillis, text, null));
			String preview = LinkQuote.preview(text);
			if (contact == selected()) {
				chatView.setTyping(false);
			}
			if (preview.isEmpty() || ChatMessage.saysNothing(linesOf(contact), m)) { // a reaction taken back, or to a message that is not here: nothing to tell
				keepReceived(contact);
				return;
			}
			if (contact != selected() || !isActive()) {
				countUnread(contact); // the open chat counts too while the window is behind: cleared when it comes to the front
			} else {
				haveRead(contact, 1);
			}
			notifyIncoming(contact, preview);
			keepReceived(contact);
		});
	}

	/** Who wrote is told that it arrived, and the server deletes its copy, after this: it is on the screen, and on disk when the chat is saved */
	@Override
	public void messagesStored() {
		if (lastSave != null) {
			orThrow(lastSave);
			return;
		}
		final java.util.concurrent.CompletableFuture<Boolean> done = new java.util.concurrent.CompletableFuture<Boolean>();
		SwingUtilities.invokeLater(() -> {
			if (manager == null || saver.isShutdown()) {
				done.complete(false); // closed meanwhile: what was written is looked at there
				return;
			}
			takeAll(); // with two who write at once, a turn can take the text of the other
			autosaveAll();
			final LinkHistory h = history;
			final List<ChatMessage> lines = unsure();
			saver.execute(() -> {
				try {
					done.complete(areSafe(lines, h));
				} catch (Throwable e) {
					done.complete(false);
				}
			});
		});
		orThrow(done);
	}

	private long checkedAt;

	@Override
	public void checking(final boolean now, final boolean worked) {
		SwingUtilities.invokeLater(() -> {
			if (manager == null || System.currentTimeMillis() - checkedAt < 60000 && worked) {
				return; // not at every click on the window
			}
			if (now) {
				status.setText(I18n.t("chat.checking"));
			} else {
				checkedAt = worked ? System.currentTimeMillis() : 0;
				status.setText(worked ? I18n.fmt("chat.checked", new SimpleDateFormat("HH:mm").format(new Date())) : I18n.t("chat.check_failed"));
			}
		});
	}

	@Override
	public void messageDeleted(final LinkContact contact, final byte[] tag) {
		arrived(() -> {
			if (manager == null || isDeleted(contact) || wasRead(contact, tag)) {
				return;
			}
			List<ChatMessage> lines = chats.get(contact.id());
			Map<String, Integer> same = new java.util.HashMap<String, Integer>();
			for (int i = lines == null ? -1 : lines.size() - 1; i >= 0; i--) {
				ChatMessage m = lines.get(i);
				if (!m.mine && !m.transferring
						&& java.util.Arrays.equals(LinkSessionManager.textTag(LinkSessionManager.deleteName(m.deleteName(), same.merge(m.deleteName(), 1, Integer::sum))), tag)) {
					removeLine(contact, m);
					return;
				}
			}
		});
	}

	@Override
	public boolean canDelete(ChatMessage m) {
		return manager != null;
	}

	@Override
	public boolean canDeleteEveryone(ChatMessage m) {
		LinkContact c = selected();
		return m.mine && !m.queued && c != null && manager != null && (c.isHere() || !m.atServer && manager.leavesLetters(c));
	}

	@Override
	public void delete(ChatMessage m, boolean everyone) {
		final LinkContact c = selected();
		if (c == null || manager == null) {
			return;
		}
		final LinkSessionManager mgr = manager;
		if (!everyone) {
			takeBack(mgr, c, m);
			return;
		}
		int back = 0;
		for (ChatMessage x : linesOf(c)) { // how many times it was said, from this one on
			back = x == m ? 1 : back > 0 && x.mine && !x.queued && !x.transferring && x.error == null && x.deleteName().equals(m.deleteName()) ? back + 1 : back;
		}
		final String name = LinkSessionManager.deleteName(m.deleteName(), back);
		sender.execute(() -> {
			final boolean told = mgr.sendDelete(c, name);
			SwingUtilities.invokeLater(() -> {
				if (told) {
					removeLine(c, m);
				} else {
					status.warn(I18n.t("chat.delete_all_offline")); // still here: it can be tried again
				}
			});
		});
	}

	/** Deletes a line here, with the reactions to it: what still waits for the contact does not leave any more */
	private void takeBack(final LinkSessionManager mgr, final LinkContact c, final ChatMessage m) {
		List<ChatMessage> lines = linesOf(c);
		final List<ChatMessage> going = new ArrayList<ChatMessage>(LinkQuote.fold(lines, ChatMessage.VIEW).behind(m));
		going.add(m);
		for (ChatMessage x : going) {
			if (x.leaving) { // in a moment it is known whether it waits
				sender.execute(() -> SwingUtilities.invokeLater(() -> {
					if (manager == mgr) {
						takeBack(mgr, c, m);
					}
				}));
				return;
			}
		}
		final Map<ChatMessage, Integer> waiting = new LinkedHashMap<ChatMessage, Integer>();
		for (ChatMessage x : going) {
			if (x.mine && !x.isFile() && (x.queued || x.atServer)) {
				int back = 0; // which of the same texts, from the last
				for (ChatMessage y : lines) {
					back = y == x ? 1 : back > 0 && y.mine && !y.isFile() && y.queued == x.queued && y.atServer == x.atServer && y.text.equals(x.text) ? back + 1 : back;
				}
				waiting.put(x, back);
			}
		}
		if (waiting.isEmpty()) {
			removeLine(c, m);
			return;
		}
		sender.execute(() -> {
			boolean left = false;
			for (Map.Entry<ChatMessage, Integer> e : waiting.entrySet()) {
				ChatMessage x = e.getKey();
				if (x.atServer) {
					mgr.hidePosted(c, x.text, e.getValue());
				} else {
					left |= !mgr.takeBack(c, x.text, e.getValue()) && x == m;
				}
			}
			final boolean gone = left;
			SwingUtilities.invokeLater(() -> {
				if (gone) {
					status.warn(I18n.t("chat.delete_left"));
				} else {
					removeLine(c, m);
				}
			});
		});
	}

	/** Takes a line out of a conversation; a saved conversation is written again without it. */
	private void removeLine(LinkContact c, ChatMessage m) {
		List<ChatMessage> lines = chats.get(c.id());
		if (lines == null || !lines.contains(m)) {
			return;
		}
		List<ChatMessage> behind = new ArrayList<ChatMessage>(LinkQuote.fold(lines, ChatMessage.VIEW).behind(m)); // they hold its first words
		for (Map.Entry<ChatMessage, String> e : LinkQuote.without(lines, ChatMessage.VIEW, m).entrySet()) {
			if (!e.getKey().queued && !e.getKey().atServer) {
				e.getKey().change(e.getValue());
			}
		}
		lines.removeAll(behind);
		lines.remove(m);
		if (c.isPersistent() && history != null && (m.saving || history.exists(c.id()))) {
			final List<ChatMessage> keep = new ArrayList<ChatMessage>();
			for (ChatMessage x : lines) {
				if (x.belongs()) {
					x.saving = true;
					keep.add(x);
				}
			}
			final LinkHistory h = history;
			final String id = c.id();
			saver.execute(() -> {
				String error = null;
				List<LinkHistory.Entry> written = null;
				try {
					written = h.rewrite(id, entries(keep));
					keep.forEach(x -> x.onDisk = true);
					late.remove(id);
				} catch (Throwable e) {
					error = String.valueOf(e.getMessage());
					List<ChatMessage> missing = new ArrayList<ChatMessage>(keep);
					missing.removeIf(x -> x.onDisk);
					late.put(id, missing);
				}
				final String failure = error;
				final List<LinkHistory.Entry> stored = written;
				SwingUtilities.invokeLater(() -> {
					written(keep, stored);
					if (failure != null) {
						status.error(I18n.fmt("chat.save_failed", failure));
					}
				});
			});
		} else if (history != null) {
			final String id = c.id();
			saver.execute(() -> { // or it would come back when the chat is saved again
				List<ChatMessage> l = late.get(id);
				if (l != null) {
					l.remove(m);
					l.removeAll(behind);
				}
			});
		}
		keepWaiting();
		if (c == selected()) {
			renderConversation();
		}
		list.repaint();
	}

	private void countUnread(LinkContact contact) {
		Integer n = unread.get(contact.id());
		unread.put(contact.id(), n == null ? 1 : n + 1);
		unreadToKeep.add(contact);
		refreshSoon();
	}

	/** The window icon (so the taskbar button) carries a red dot while something is unread. */
	private void updateBadge() {
		int total = 0;
		for (int i = 0; i < model.size(); i++) {
			total += model.get(i).unread;
		}
		listTitle.setText(total == 0 ? I18n.t("chat.chats") : ChatParts.count("chat.chats_unread", total));
		boolean badge = attention || total > 0;
		if (badge == badged) {
			return;
		}
		badged = badge;
		setIconImages(java.util.Arrays.asList(badge ? ChatIcon.imageWithBadge(16) : ChatIcon.image(16), badge ? ChatIcon.imageWithBadge(32) : ChatIcon.image(32),
				badge ? ChatIcon.imageWithBadge(64) : ChatIcon.image(64)));
	}

	/** A new line arrived: when the window is not in front, the button flashes and a pop-up shows who wrote. */
	private void notifyIncoming(LinkContact contact, String preview) {
		notifyIncoming(contact.name(), preview, "c" + contact.id());
	}

	private void showToast() {
		toastTimer.stop();
		Runnable last = toast;
		toast = null;
		if (last != null && manager != null && !isActive()) {
			last.run();
		}
	}

	private void notifyIncoming(String title, String preview, final String chatKey) {
		if (manager == null || isActive()) {
			return;
		}
		attention = true;
		updateBadge();
		if (manager.notifyEnabled()) {
			toast = () -> ChatAttention.toast(this, title, preview, () -> {
				setExtendedState(getExtendedState() & ~java.awt.Frame.ICONIFIED);
				toFront();
				select(chatKey);
			});
			if (!toastTimer.isRunning()) {
				ChatAttention.flash(this);
				toastTimer.start();
			}
		}
	}

	@Override
	public void typing(final LinkContact contact, final boolean isTyping) {
		arrived(() -> {
			if (manager == null) {
				return; // closed meanwhile
			}
			if (isTyping) {
				typingUntil.put(contact.id(), System.currentTimeMillis() + 6000);
			} else {
				typingUntil.remove(contact.id());
			}
			if (contact == selected()) {
				updateHeader();
				chatView.setTyping(isTyping);
			}
		});
	}

	@Override
	public void fileProgress(final LinkContact contact, final int id, boolean incoming, final String name, final long done, final long total) {
		arrived(() -> {
			if (isDeleted(contact)) {
				return;
			}
			String key = contact.id() + "/" + id;
			ChatMessage m = incomingFiles.get(key);
			if (m == null) {
				m = new ChatMessage(false, System.currentTimeMillis(), "", name);
				m.transferring = true;
				m.total = total;
				incomingFiles.put(key, m);
				remember(contact, m); // counted among the unread when it is complete
			}
			m.done = done;
			chatView.changed(m);
		});
	}

	@Override
	public void fileFinished(final LinkContact contact, final int id, boolean incoming, final String name, final byte[] data, final String error, final long timeMillis) {
		arrived(() -> {
			if (isDeleted(contact)) {
				return;
			}
			String key = contact.id() + "/" + id;
			ChatMessage m = incomingFiles.remove(key);
			if (m == null) {
				m = new ChatMessage(false, timeMillis, "", name);
				remember(contact, m); // counted among the unread when it is complete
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
				if (contact != selected() || !isActive()) {
					countUnread(contact);
				} else {
					haveRead(contact, 1);
				}
				notifyIncoming(contact, "\uD83D\uDCCE " + name);
			}
			keepReceived(contact);
		});
	}

	@Override
	public void contactRequest(final LinkSessionManager.ContactRequest request) {
		SwingUtilities.invokeLater(() -> {
			String name = requestPrompt.apply(request);
			if (name != null && request.isExpired()) {
				status.warn(I18n.t("chat.request_late"));
			} else if (name != null) {
				openWhenHere = "c" + request.contactId();
				request.accept(name, requestViaServer);
			} else {
				request.reject(); // cancelled by user
			}
		});
	}

	/** @return the name chosen for the new contact, or null when the user rejects it */
	private String askRequest(LinkSessionManager.ContactRequest request) {
		JTextField name = new JTextField(request.invitedName(), 20);
		JPanel form = new JPanel(new MigLayout("insets 0, wrap 1", "[grow, fill]"));
		form.add(ChatParts.wrapped(I18n.t("chat.request_text"), 400));
		form.add(ChatParts.hint(I18n.t("chat.request_hurry"), 400));
		form.add(numberLabel(request.safetyNumber()), "gaptop 8, gapbottom 8");
		form.add(new JLabel(I18n.t("chat.request_name")));
		form.add(name);
		RoutingChoice routing = new RoutingChoice(manager.serverEnabled()); // direct first anyway
		form.add(ChatParts.advanced(routing), "gaptop 10");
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
		contactsChanged();
		SwingUtilities.invokeLater(groupPanel::refresh);
	}

	@Override
	public void groupUpdated(final String id, int added) {
		SwingUtilities.invokeLater(() -> {
			if (manager == null || !manager.groups().ids().contains(id)) {
				return;
			}
			final LinkSessionManager m = manager;
			sender.execute(m::nameFromGroups);
			boolean open = id.equals(selectedGroup());
			if (open && isActive()) {
				manager.groups().markRead(id);
			}
			refreshContacts();
			refreshGlobal();
			if (open) {
				groupPanel.refresh();
			}
			int now = manager.groups().unread(id);
			int before = groupUnread.containsKey(id) ? groupUnread.get(id) : 0;
			groupUnread.put(id, now);
			String title = manager.groups().title(id);
			for (screept.crypter.group.GroupNode.Decision d : openVotes(id)) {
				if (announcedVotes.add(voteKey(id, d))) {
					notifyIncoming(title, I18n.fmt(d.rejoin ? "chat.group_vote_rejoin" : "chat.group_vote_history", d.who, d.approvals, d.required), "g" + id);
				}
			}
			if (now > before) {
				screept.crypter.group.GroupNode.Line last = manager.groups().with(id, n -> n.lastMessage());
				if (last == null || !LinkQuote.preview(last.text).isEmpty()) {
					notifyIncoming(title, last == null ? "" : last.author + ": " + LinkQuote.preview(last.text), "g" + id);
				}
			}
		});
	}

	@Override
	public void groupJoinOffer(final screept.crypter.link.LinkGroups.JoinOffer offer) {
		SwingUtilities.invokeLater(() -> {
			if (manager != null) {
				refreshContacts();
				refreshGlobal();
				notifyIncoming(offer.groupName, I18n.fmt("chat.group_asks_in", offer.request.name()), "g" + offer.groupIdHex);
			}
		});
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
		SwingUtilities.invokeLater(() -> status.error(ChatParts.problem(message)));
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
		form.add(ChatParts.wrapped(I18n.fmt("chat.safety_text", escape(c.name())), 400));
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
		StringBuilder addresses = new StringBuilder();
		for (String a : c.addresses()) {
			addresses.append(addresses.length() == 0 ? "" : ", ").append(a);
		}
		JTextField addr = new JTextField(addresses.toString(), 24);
		JTextField relay = new JTextField(c.relay(), 24);
		RoutingChoice routing = new RoutingChoice(c.viaServer());
		JPanel extra = new JPanel(new MigLayout("insets 0, wrap 1", "[grow, fill]"));
		extra.add(new JLabel(I18n.t("chat.details_addresses")));
		extra.add(addr);
		extra.add(new JLabel(I18n.t("chat.details_relay")), "gaptop 6");
		extra.add(relay);
		extra.add(routing, "gaptop 10");
		JPanel form = new JPanel(new MigLayout("insets 0, wrap 1", "[grow, fill]"));
		form.add(new JLabel(I18n.t("chat.details_name")));
		form.add(name);
		form.add(ChatParts.hint(I18n.t("chat.details_name_tip"), 400));
		form.add(new JLabel(stateText(c)), "gaptop 8");
		form.add(ChatParts.advanced(extra), "gaptop 8");
		Object[] options = { I18n.t("chat.save"), I18n.t("chat.delete_chat"), I18n.t("chat.cancel") };
		ChatStyle.cursors(form);
		int answer = JOptionPane.showOptionDialog(this, form, I18n.t("chat.details_title"), JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
		if (answer == 0) {
			manager.rename(c, name.getText());
			manager.setAddresses(c, splitList(addr.getText()), relay.getText().trim());
			manager.setViaServer(c, routing.viaServer());
		} else if (answer == 1) {
			deleteChat(new ChatItem(c));
		}
	}

	/** Right click on a chat */
	private void contactMenu(java.awt.event.MouseEvent e) {
		int index = list.locationToIndex(e.getPoint());
		if (!e.isPopupTrigger() || index < 0 || !list.getCellBounds(index, index).contains(e.getPoint())) {
			return;
		}
		list.setSelectedIndex(index);
		chatMenu(model.get(index)).show(list, e.getX(), e.getY());
	}

	javax.swing.JPopupMenu chatMenu(final ChatItem item) {
		javax.swing.JPopupMenu menu = new javax.swing.JPopupMenu();
		if (!item.isGroup()) {
			javax.swing.JMenuItem info = new javax.swing.JMenuItem(I18n.t("chat.details"));
			info.addActionListener(a -> detailsDialog(item.contact));
			menu.add(info);
			javax.swing.JMenuItem check = new javax.swing.JMenuItem(I18n.t("chat.safety"));
			check.addActionListener(a -> safetyDialog(item.contact));
			menu.add(check);
		} else if (Boolean.TRUE.equals(manager.groups().with(item.groupId, n -> n.isMember()))) {
			javax.swing.JMenuItem add = new javax.swing.JMenuItem(I18n.t("chat.group_invite"));
			add.addActionListener(a -> inviteDialog(item.groupId));
			menu.add(add);
		}
		final boolean favourite = manager.favourites().contains(item.key());
		boolean full = !favourite && manager.favourites().size() >= LinkSessionManager.MAX_FAVOURITES;
		javax.swing.JMenuItem star = new javax.swing.JMenuItem(full ? I18n.fmt("chat.favourite_full", LinkSessionManager.MAX_FAVOURITES)
				: I18n.t(favourite ? "chat.favourite_remove" : "chat.favourite_add"));
		star.setName("chat.favourite");
		star.setEnabled(!full);
		star.addActionListener(a -> setFavourite(item, !favourite));
		menu.add(star);
		menu.addSeparator();
		javax.swing.JMenuItem delete = new javax.swing.JMenuItem(I18n.t(item.isGroup() ? "chat.group_leave_delete" : "chat.delete_chat"));
		delete.setName("chat.delete_chat");
		delete.addActionListener(a -> deleteChat(item));
		menu.add(delete);
		return menu;
	}

	private void setFavourite(ChatItem item, boolean wanted) {
		final LinkSessionManager m = manager;
		sender.execute(() -> {
			m.setFavourite(item.key(), wanted);
			SwingUtilities.invokeLater(this::refreshContacts);
		});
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

	/** A profile picture chosen before they were cleaned can still have the place where it was taken: done once, then there is nothing to take away. */
	static void cleanOldPicture(LinkSessionManager manager) {
		byte[] old = manager.profileAvatar();
		if (old == null || ChatImages.withoutMetadata(old) == old) {
			return;
		}
		byte[] clean = ChatImages.profilePicture(old, LinkSessionManager.MAX_AVATAR_BYTES);
		if (clean != null) { // else nobody can see it: left as it is
			manager.setProfile(manager.profileName(), clean);
		}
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
					status.warn(ChatParts.problem(ex.getMessage()));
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

	private static JPanel tab() {
		return new JPanel(new MigLayout("insets 14, wrap 1", "[grow, fill]"));
	}

	/** 0 when it is not a port */
	private static int portOf(String text) {
		try {
			int port = Integer.parseInt(text.trim());
			return port < 1 || port > 65535 ? 0 : port;
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	private void settingsDialog() {
		JTextField port = new JTextField(String.valueOf(manager.savedPort()), 8);
		JTextField relay = new JTextField(manager.relay(), 24);
		JTextField socks = new JTextField(manager.socksProxy(), 24);
		JCheckBox upnp = new JCheckBox(I18n.t("chat.settings_upnp"), manager.upnpEnabled());
		final JCheckBox serverAuto = new JCheckBox(I18n.t("chat.server_auto"), manager.serverAllowed());
		JTextField serverUrl = new JTextField(manager.serverUrl(), 24);
		javax.swing.JPasswordField serverCode = new javax.swing.JPasswordField(manager.serverCode(), 24);
		JTextField serverUser = new JTextField(manager.serverUsername(), 24);
		JCheckBox serverShare = new JCheckBox(I18n.t("chat.server_share"), manager.serverShareAddress());
		final JCheckBox notify = new JCheckBox(I18n.t("chat.settings_notify"), manager.notifyEnabled());
		final JCheckBox onTop = new JCheckBox(I18n.t("chat.always_on_top"), manager.alwaysOnTop());
		JPanel general = tab();
		general.add(notify);
		final JCheckBox receipts = new JCheckBox(I18n.t("chat.settings_receipts"), manager.readReceipts());
		general.add(receipts);
		general.add(ChatParts.hint(I18n.t("chat.settings_receipts_hint"), 400));
		general.add(onTop);
		general.add(ChatParts.wrapped(I18n.fmt("chat.data_text", escape(KeysDialog.folder().getAbsolutePath())), 420), "gaptop 12");
		JPanel data = new JPanel(new MigLayout("insets 0"));
		data.add(ChatParts.button("chat.data_files", this::dataDialog));
		data.add(ChatParts.button("chat.data_open", this::openDataFolder));
		data.add(ChatParts.button("chat.key_export", this::exportKey));
		general.add(data);
		JPanel backup = new JPanel(new MigLayout("insets 0"));
		backup.add(ChatParts.button("chat.backup_export", this::exportBackup));
		general.add(backup);
		general.add(ChatParts.hint(I18n.t("chat.backup_hint"), 420));
		JPanel network = tab();
		network.add(upnp);
		network.add(ChatParts.wrapped(I18n.t("chat.settings_hint"), 420), "gaptop 4");
		network.add(new JLabel(I18n.t("chat.settings_relay")), "gaptop 12");
		network.add(relay);
		network.add(new RelayRow(manager::publicHost, manager.upnpEnabled()));
		network.add(new JLabel(I18n.t("chat.settings_port")), "gaptop 6");
		network.add(port, "w 100!");
		final FirewallRow firewall = new FirewallRow(() -> portOf(port.getText()));
		port.addActionListener(e -> firewall.refresh());
		port.addFocusListener(new java.awt.event.FocusAdapter() {
			@Override
			public void focusLost(java.awt.event.FocusEvent e) {
				firewall.refresh();
			}
		});
		network.add(firewall);
		network.add(new JLabel(I18n.t("chat.settings_socks")), "gaptop 6");
		network.add(socks);
		JPanel serverTab = tab();
		serverTab.add(ChatParts.wrapped(I18n.t("chat.server_hint"), 420));
		serverTab.add(ChatParts.hint(I18n.t("chat.server_privacy_hint"), 420), "gaptop 4");
		serverTab.add(ChatParts.button("chat.server_privacy", () -> SysUtils.openUrlInBrowser("https://" + GeneralConfig.WEBSITE
				+ "/privacy/" + ("it".equals(I18n.getLanguage()) ? "#chat" : "#chat-en"))), "gaptop 4");
		serverTab.add(serverAuto, "gaptop 6");
		serverTab.add(new JLabel(I18n.t("chat.server_url")), "gaptop 8");
		serverTab.add(serverUrl);
		serverTab.add(new JLabel(I18n.t("chat.server_code")), "gaptop 6");
		serverTab.add(serverCode);
		serverTab.add(new JLabel(I18n.t("chat.server_user")), "gaptop 6");
		serverTab.add(serverUser);
		serverTab.add(serverShare, "gaptop 6");
		final JLabel serverState = ChatParts.wrapped("", 420);
		serverState.setName("serverState");
		serverTab.add(serverState, "gaptop 6", 2);
		showServerState(serverState);
		final JLabel traffic = ChatParts.hint("", 420);
		traffic.setName("serverTraffic");
		serverTab.add(traffic, "gaptop 4", 3);
		javax.swing.JTabbedPane form = new javax.swing.JTabbedPane();
		form.addTab(I18n.t("chat.settings_general"), general);
		form.addTab(I18n.t("chat.settings_network"), network);
		form.addTab(I18n.t("chat.server_title"), serverTab);
		form.addChangeListener(e -> {
			if (form.getSelectedComponent() == serverTab) {
				askServer(result -> showServerState(serverState));
				showTraffic(traffic);
			}
		});
		ChatStyle.cursors(form);
		if (!settingsPrompt.test(form)) {
			return; // cancelled by user
		}
		int p = portOf(port.getText());
		if (p < 1) {
			p = manager.savedPort();
		}
		manager.saveSettings(p, relay.getText(), socks.getText(), upnp.isSelected());
		manager.setWindowPrefs(notify.isSelected(), onTop.isSelected());
		manager.setReadReceipts(receipts.isSelected());
		chatView.repaint();
		AlwaysOnTopManager.keepOnTop(this, onTop.isSelected());
		String wantedUser = serverUser.getText().trim();
		if (!wantedUser.isEmpty() && !wantedUser.matches(LinkSessionManager.USERNAME)) {
			JOptionPane.showMessageDialog(this, I18n.t("chat.server_bad_user"), I18n.t("chat.settings_title"), JOptionPane.WARNING_MESSAGE);
			wantedUser = "";
		}
		String before = manager.serverUrl() + "\n" + manager.serverCode();
		manager.setServerAllowed(serverAuto.isSelected());
		if (!manager.saveServerSettings(serverUrl.getText(), new String(serverCode.getPassword()), wantedUser, serverShare.isSelected())) {
			JOptionPane.showMessageDialog(this, I18n.t("chat.server_bad_url"), I18n.t("chat.settings_title"), JOptionPane.WARNING_MESSAGE);
		} else if (!wantedUser.isEmpty() || !before.equals(manager.serverUrl() + "\n" + manager.serverCode())) {
			// the user name is first come, first served at the server, and a code may be wrong: ask now, not at the next round
			askServer(result -> {
				if (!"ok".equals(result)) {
					JOptionPane.showMessageDialog(this, LinkSessionManager.SERVER_CLOSED.equals(result) ? ChatParts.wrap(serverClosedText(), 420)
							: LinkSessionManager.SERVER_BUSY.equals(result) ? I18n.t("chat.server_busy") : I18n.fmt("chat.server_check_failed", ChatParts.problem(result)), I18n.t("chat.settings_title"), JOptionPane.WARNING_MESSAGE);
				}
			});
		}
	}

	/** The members see this name: the one of the profile or nothing, never the account of the PC, which often is the real name */
	static JTextField groupNameField(String profileName) {
		JTextField field = new JTextField(profileName, 22);
		field.putClientProperty("JTextField.placeholderText", I18n.t("chat.anonymous"));
		return field;
	}

	static String groupNameOf(JTextField field) {
		String name = field.getText().trim();
		return name.isEmpty() ? I18n.t("chat.anonymous") : name;
	}

	private void newGroupDialog() {
		final JTextField name = new JTextField(22);
		final JTextField me = groupNameField(manager.profileName());
		JPanel p = new JPanel(new MigLayout("insets 0, wrap 1", "[grow, fill]"));
		p.add(ChatParts.wrapped(I18n.t("chat.group_new_text"), 380));
		p.add(new JLabel(I18n.t("chat.group_new_name")), "gaptop 8");
		p.add(name);
		p.add(new JLabel(I18n.t("chat.group_my_name")), "gaptop 6");
		p.add(me);
		ChatStyle.cursors(p);
		if (JOptionPane.showConfirmDialog(this, p, I18n.t("chat.group_new"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
			newGroup(name.getText(), groupNameOf(me));
		}
	}

	void newGroup(String name, String me) {
		if (name.trim().isEmpty()) {
			status.warn(I18n.t("chat.group_name_missing"));
			return;
		}
		if (name.trim().length() > ShownName.MAX || me.length() > ShownName.MAX) {
			status.warn(I18n.fmt("chat.too_long", ShownName.MAX));
			return;
		}
		try {
			openWhenHere = "g" + manager.groups().create(name.trim(), me);
			refreshContacts();
		} catch (IOException | CryptoException e) {
			status.warn(ChatParts.problem(e.getMessage()));
		}
	}

	private void inviteDialog() {
		inviteDialog(null);
	}

	/** @param groupId the group to invite to, or null for a chat between two */
	void inviteDialog(final String groupId) {
		if (manager != null) {
			buildInviteDialog(groupId).setVisible(true);
		}
	}

	/** The invite is ready as soon as the window opens: what is left to do is to send it. The rest is folded. */
	JDialog buildInviteDialog(String groupId) {
		return buildInviteDialog(groupId, null);
	}

	/** To somebody we already know, whose address got lost: the same chat goes on */
	private void inviteAgain(LinkContact contact) {
		if (manager != null) {
			buildInviteDialog(null, contact).setVisible(true);
		}
	}

	/** How long an invite can last. No more than a day: it lives in the memory, and is gone when the chat is closed */
	static final Integer[] INVITE_MINUTES = { 10, 30, 60, 6 * 60, 12 * 60, 24 * 60 };

	static String duration(int minutes) {
		return minutes < 60 ? I18n.fmt("chat.invite_minutes", minutes) : minutes == 60 ? I18n.t("chat.invite_hour") : I18n.fmt("chat.invite_hours", minutes / 60);
	}

	/** @param again who the invite is for when we already have a chat, or null */
	JDialog buildInviteDialog(final String groupId, final LinkContact again) {
		final JDialog d = new JDialog(this, again != null ? I18n.fmt("chat.invite_again_who", again.name()) : groupId == null ? I18n.t("chat.invite_title") : I18n.fmt("chat.invite_title_group", manager.groups().title(groupId)), true);
		final JTextField address = new JTextField(lastAddress, 26);
		final JCheckBox viaRelay = new JCheckBox(I18n.t("chat.invite_via_relay"));
		viaRelay.setEnabled(!manager.relay().isEmpty());
		final JCheckBox byServer = new JCheckBox(I18n.t("chat.invite_by_server"), (again == null ? lastByServer : again.viaServer()) && manager.serverEnabled());
		byServer.setName("inviteByServer");
		byServer.setEnabled(manager.serverEnabled());
		final JComboBox<Integer> minutes = new JComboBox<Integer>(INVITE_MINUTES);
		minutes.setName("inviteMinutes");
		minutes.setRenderer(new javax.swing.DefaultListCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index, boolean selected, boolean focus) {
				return super.getListCellRendererComponent(list, value instanceof Integer ? duration((Integer) value) : value, index, selected, focus);
			}
		});
		minutes.setSelectedItem(lastMinutes);
		final JTextArea text = new JTextArea(6, 30);
		text.setName("inviteText");
		text.setLineWrap(true);
		text.setEditable(false);
		final QrView qr = new QrView();
		final JLabel state = new JLabel(I18n.t("chat.invite_waiting"));
		state.setFont(state.getFont().deriveFont(Font.BOLD));
		final LinkInvite[] current = new LinkInvite[1];
		final String[] sentTo = new String[1];
		final JPanel[] codeRow = new JPanel[1];
		final Runnable create = () -> {
			if (current[0] != null) {
				manager.cancelInvite(current[0]);
			}
			sentTo[0] = null;
			lastAddress = address.getText().trim();
			try {
				String shown;
				if (groupId == null) {
					current[0] = manager.createInvite(viaRelay.isSelected(), splitList(lastAddress), (Integer) minutes.getSelectedItem(), byServer.isSelected());
					shown = current[0].toText();
				} else {
					screept.crypter.group.GroupInvite gi = manager.groups().invite(groupId, viaRelay.isSelected(), splitList(lastAddress),
							(Integer) minutes.getSelectedItem(), byServer.isSelected());
					current[0] = LinkInvite.parse(gi.linkInvite());
					shown = gi.toText();
				}
				text.setText(shown);
				text.setCaretPosition(0);
				qr.setText(shown);
				state.setText(I18n.t("chat.invite_waiting"));
			} catch (IOException | CryptoException ex) {
				current[0] = null;
				state.setText(GroupChatPanel.problem(ex));
			}
		};
		create.run();
		final Timer poll = new Timer(1000, e -> {
			LinkInvite inv = current[0];
			if (inv != null && manager != null) {
				String trouble = manager.serverProblem(inv);
				boolean ask = manager.serverNeedsCode(inv);
				if (codeRow[0] != null && codeRow[0].isVisible() != ask) {
					codeRow[0].setVisible(ask);
					ChatParts.refit(d);
				}
				state.setText(manager.isPending(inv) ? trouble != null ? ask ? ChatParts.wrap(serverClosedText(), 440) : ChatParts.wrap(escape(I18n.fmt("chat.invite_server_problem", ChatParts.problem(trouble))), 440) : sentTo[0] != null ? I18n.fmt("chat.invite_name_sent", sentTo[0]) : I18n.t("chat.invite_waiting")
						: inv.isExpired(System.currentTimeMillis() / 1000) ? I18n.t("chat.invite_expired") : I18n.t("chat.invite_used"));
			}
		});
		poll.start();
		final JButton[] copy = new JButton[1];
		copy[0] = ChatParts.primary("chat.invite_copy", () -> {
			Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text.getText()), null);
			copy[0].setText(I18n.t("chat.invite_copied"));
		});
		JPanel form = new JPanel(new MigLayout("insets 12 16 12 16, gapy 4, wrap 1, hidemode 3", "[grow, fill]"));
		form.add(ChatParts.wrapped(again != null ? I18n.fmt("chat.invite_text_again", escape(again.name())) : I18n.t(groupId == null ? "chat.invite_text" : "chat.invite_text_group"), 440));
		form.add(new JScrollPane(text), "gaptop 8, split 2, growy");
		form.add(qr, "growx 0, w 240!, h 240!");
		form.add(copy[0]);
		if (groupId == null) {
			form.add(byName(d, minutes, state, invite -> {
				if (current[0] != null) {
					manager.cancelInvite(current[0]); // the one sent takes its place, as text too
				}
				current[0] = invite;
				text.setText(invite.toText());
				text.setCaretPosition(0);
				qr.setText(invite.toText());
			}, sentTo), "gaptop 6");
		}
		form.add(state, "gaptop 4");
		final JPanel code = codeRow();
		code.setVisible(false);
		form.add(code);
		codeRow[0] = code;
		form.add(new JLabel(I18n.t("chat.invite_valid")), "split 3, growx 0");
		form.add(minutes, "growx 0");
		form.add(ChatParts.hint(I18n.t("chat.invite_valid_tip"), 400), "gapleft 6");
		minutes.addActionListener(e -> {
			lastMinutes = (Integer) minutes.getSelectedItem();
			LinkInvite inv = current[0];
			if (inv == null || manager.isPending(inv) || inv.isExpired(System.currentTimeMillis() / 1000)) { // not after it was used
				create.run();
				copy[0].setText(I18n.t("chat.invite_copy"));
			}
		});
		final JLabel reach = new JLabel();
		final Runnable sayReach = () -> reach.setText(ChatParts.wrap(I18n.t(viaRelay.isSelected() ? "chat.invite_reach_relay" : byServer.isSelected() ? "chat.invite_reach_server"
				: manager.publicAddress() != null ? "chat.invite_reach_ok" : "chat.invite_reach_lan"), 440));
		sayReach.run();
		byServer.addActionListener(e -> {
			if (again == null) {
				lastByServer = byServer.isSelected();
			} else {
				manager.setViaServer(again, byServer.isSelected()); // for that chat, from now on
			}
			if (byServer.isSelected()) {
				viaRelay.setSelected(false);
			}
			create.run();
			copy[0].setText(I18n.t("chat.invite_copy"));
			sayReach.run();
		});
		viaRelay.addActionListener(e -> {
			if (viaRelay.isSelected()) {
				byServer.setSelected(false);
			}
			create.run(); // the text to send is another one
			copy[0].setText(I18n.t("chat.invite_copy"));
			sayReach.run();
		});
		form.add(reach, "gaptop 8");
		if (manager.publicAddress() == null && !manager.upnpEnabled()) {
			final JButton[] open = new JButton[1];
			open[0] = ChatParts.button("chat.invite_open_port", () -> {
				open[0].setEnabled(false);
				manager.saveSettings(manager.savedPort(), manager.relay(), manager.socksProxy(), true);
				reach.setText(ChatParts.wrap(I18n.t("chat.invite_opening"), 440));
				final Timer wait = new Timer(500, null);
				wait.addActionListener(e -> {
					if (manager != null && manager.publicAddress() != null) {
						wait.stop();
						sayReach.run();
						create.run(); // the new invite carries the address the router gave
						copy[0].setText(I18n.t("chat.invite_copy"));
					} else if (!d.isDisplayable()) {
						wait.stop();
					}
				});
				wait.start();
			});
			form.add(open[0], "growx 0");
			open[0].setVisible(!byServer.isSelected());
			byServer.addActionListener(e -> {
				open[0].setVisible(!byServer.isSelected()); // the router does not matter any more
				ChatParts.refit(d);
			});
		}
		JPanel extra = new JPanel(new MigLayout("insets 0, wrap 1", "[grow, fill]"));
		extra.add(new JLabel(I18n.t("chat.invite_address")));
		extra.add(address);
		extra.add(ChatParts.hint(I18n.t("chat.invite_address_tip"), 440));
		extra.add(byServer);
		extra.add(viaRelay);
		extra.add(ChatParts.button("chat.invite_create", () -> {
			create.run();
			copy[0].setText(I18n.t("chat.invite_copy"));
		}), "growx 0, gaptop 4");
		form.add(ChatParts.advanced(extra), "gaptop 6");
		ChatStyle.cursors(form);
		d.setContentPane(form);
		d.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
		d.addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosed(WindowEvent e) {
				poll.stop();
			}
		});
		DialogFit.apply(d, this);
		return d;
	}

	/** The access code of the server, asked where it is missed: it is the one of the settings */
	private JPanel codeRow() {
		JPanel row = new JPanel(new MigLayout("insets 0", "[][grow, fill][]"));
		final javax.swing.JPasswordField code = new javax.swing.JPasswordField(12);
		code.setName("serverCode");
		final JButton save = ChatParts.button("chat.code_save", () -> {
			if (manager != null && code.getPassword().length > 0) {
				manager.setServerCode(new String(code.getPassword()));
				status.setText(I18n.t("chat.code_saved"));
			}
		});
		code.addActionListener(e -> save.doClick());
		row.add(new JLabel(I18n.t("chat.code_label")));
		row.add(code);
		row.add(save);
		return row;
	}

	/** Somebody who has a user name at the same server needs no text: the invite reaches their chat by itself */
	private JPanel byName(final JDialog d, final JComboBox<Integer> minutes, final JLabel state, final java.util.function.Consumer<LinkInvite> sent, final String[] sentTo) {
		JPanel row = new JPanel(new MigLayout("insets 0", "[][grow, fill][]"));
		final JTextField who = new JTextField(14);
		who.setName("inviteName");
		final JButton[] go = new JButton[1];
		go[0] = ChatParts.button("chat.invite_name_go", () -> {
			final String name = who.getText().trim();
			if (name.isEmpty()) {
				who.requestFocusInWindow();
				return;
			}
			go[0].setEnabled(false);
			state.setText(I18n.t("chat.invite_name_sending"));
			final LinkSessionManager m = manager;
			final int time = (Integer) minutes.getSelectedItem();
			new SwingWorker<LinkInvite, Void>() {
				@Override
				protected LinkInvite doInBackground() throws Exception {
					return m.inviteByName(name, time);
				}

				@Override
				protected void done() {
					go[0].setEnabled(true);
					try {
						LinkInvite invite = get();
						sent.accept(invite);
						sentTo[0] = name;
						state.setText(I18n.fmt("chat.invite_name_sent", name));
					} catch (Exception ex) {
						Throwable cause = ex.getCause() == null ? ex : ex.getCause();
						String code = cause instanceof ServerException ? ((ServerException) cause).code() : "";
						ChatParts.tell(d, I18n.t("chat.invite_title"), java.util.Arrays.asList("unknown_user", "no_name", "own_name", "old_server").contains(code)
								? I18n.fmt("chat.invite_" + code, escape(name)) : escape(I18n.fmt("chat.server_check_failed", ChatParts.problem(cause.getMessage()))));
					}
				}
			}.execute();
		});
		who.addActionListener(e -> go[0].doClick());
		who.setEnabled(manager.serverEnabled());
		go[0].setEnabled(manager.serverEnabled());
		row.add(new JLabel(I18n.t("chat.invite_name")));
		row.add(who);
		row.add(go[0]);
		return row;
	}

	/** Who made the invite, when we already have a chat with them */
	private LinkContact inviter(String invite) {
		try {
			String id = LinkContact.hexOf(LinkInvite.parse(invite).fingerprint());
			for (LinkContact c : manager.contacts()) {
				if (c.id().equals(id)) {
					return c;
				}
			}
		} catch (CryptoException e) {
			// not an invite
		}
		return null;
	}

	/** The server named by an invite that was pasted (to a chat or to a group), or null */
	private static String serverOf(Pasted what, String text) {
		try {
			return what == Pasted.CHAT ? LinkInvite.parse(text).server()
					: what == Pasted.GROUP ? LinkInvite.parse(screept.crypter.group.GroupInvite.parse(text.trim()).linkInvite()).server() : null;
		} catch (CryptoException e) {
			return null;
		}
	}

	/** What a pasted text is: each kind begins its own way, so the user never has to choose */
	enum Pasted {
		NOTHING, CHAT, GROUP, REQUEST, UNKNOWN;

		static Pasted of(String text) {
			String t = text == null ? "" : text.trim();
			return t.isEmpty() ? NOTHING : t.startsWith(screept.crypter.group.JoinRequest.PREFIX) ? REQUEST
					: t.startsWith(screept.crypter.group.GroupInvite.PREFIX) ? GROUP : t.startsWith(LinkInvite.PREFIX) ? CHAT : UNKNOWN;
		}
	}

	private void joinDialog() {
		if (manager != null) {
			buildJoinDialog(gui.commons.frameutils.frame.arch.ToolStyle.clipboardText()).setVisible(true);
		}
	}

	/** One place for everything that was received: an invite to chat, to a group, or somebody's request to enter one of ours */
	JDialog buildJoinDialog(String clipboard) {
		final JDialog d = new JDialog(this, I18n.t("chat.join_title"), true);
		final JTextArea text = new JTextArea(6, 38);
		text.setName("joinText");
		text.setLineWrap(true);
		Pasted ready = Pasted.of(clipboard);
		if (ready == Pasted.CHAT || ready == Pasted.GROUP || ready == Pasted.REQUEST) {
			text.setText(clipboard.trim());
		}
		final JLabel kind = new JLabel(" ");
		kind.setName("joinKind");
		kind.setFont(kind.getFont().deriveFont(Font.BOLD));
		final JLabel result = new JLabel(" ");
		final JPanel code = codeRow();
		code.setVisible(false);
		final RoutingChoice routing = new RoutingChoice(manager.serverEnabled()); // direct first anyway
		final JPanel chatPart = ChatParts.advanced(routing);
		final JLabel serverPart = ChatParts.hint(I18n.t(manager.serverEnabled() ? "chat.join_by_server_hint" : "chat.route_no_server"), 420);
		serverPart.setName("joinByServer");
		final JTextField me = groupNameField(manager.profileName());
		final JCheckBox past = new JCheckBox(I18n.t("chat.group_join_history"), true);
		final JPanel groupPart = new JPanel(new MigLayout("insets 0, wrap 1", "[grow, fill]"));
		groupPart.add(new JLabel(I18n.t("chat.group_my_name")));
		groupPart.add(me);
		groupPart.add(past, "gaptop 4");
		groupPart.add(ChatParts.hint(I18n.t("chat.group_join_history_note"), 420));
		final JButton[] go = new JButton[1];
		go[0] = ChatParts.primary("chat.join_connect", () -> {
			final Pasted what = Pasted.of(text.getText());
			final String pasted = text.getText().trim();
			if (what == Pasted.REQUEST) {
				importRequest(d, pasted, result);
				return;
			}
			go[0].setEnabled(false);
			result.setText(I18n.t("chat.join_connecting"));
			final LinkSessionManager m = manager;
			final boolean viaServer = what == Pasted.CHAT ? routing.viaServer() : manager.serverEnabled();
			final String name = groupNameOf(me);
			final boolean wantPast = past.isSelected();
			new SwingWorker<String, Void>() {
				@Override
				protected String doInBackground() throws Exception {
					try {
						return what == Pasted.GROUP ? "g" + m.groups().join(pasted, name, wantPast, viaServer).groupIdHex : "c" + m.acceptInvite(pasted, viaServer).id();
					} catch (IOException | CryptoException e) {
						if (!LinkSessionManager.canWait(e)) {
							throw e;
						}
						m.waitForInviter(pasted, name, wantPast, viaServer, null);
						return "";
					}
				}

				@Override
				protected void done() {
					try {
						String key = get();
						d.dispose();
						if (key.isEmpty()) {
							refreshGlobal(); // it says that we wait
							return;
						}
						openWhenHere = key;
						refreshContacts();
						LinkContact c = selected();
						if (what == Pasted.CHAT && c != null) {
							status.setText(I18n.fmt("chat.join_wait", c.name()));
							if (!c.isVerified()) {
								safetyDialog(c);
							}
						}
					} catch (Exception ex) {
						code.setVisible(LinkSessionManager.isCodeNeeded(ex));
						result.setText(ChatParts.wrap(joinProblem(ex), 420));
						go[0].setEnabled(true);
						ChatParts.refit(d);
					}
				}
			}.execute();
		});
		final Runnable look = () -> {
			Pasted what = Pasted.of(text.getText());
			String id = "chat.paste_" + what.name().toLowerCase(java.util.Locale.ROOT);
			String group = "";
			if (what == Pasted.GROUP) {
				try {
					group = screept.crypter.group.GroupInvite.parse(text.getText().trim()).name();
				} catch (CryptoException e) {
					what = Pasted.UNKNOWN;
					id = "chat.paste_unknown";
				}
			}
			kind.setText(what == Pasted.GROUP ? I18n.fmt(id, group) : I18n.t(id));
			kind.setForeground(what == Pasted.UNKNOWN ? NoticeBar.colorOf(NoticeBar.Level.WARN) : what == Pasted.NOTHING ? ChatStyle.muted() : ChatStyle.accent());
			LinkContact known = what == Pasted.CHAT ? inviter(text.getText()) : null;
			if (known != null) {
				routing.choose(known.viaServer()); // the chat goes on as it was: one that is only direct stays so
			}
			serverPart.setVisible(serverOf(what, text.getText()) != null && (known == null || known.viaServer()));
			chatPart.setVisible(what == Pasted.CHAT);
			groupPart.setVisible(what == Pasted.GROUP);
			go[0].setEnabled(what != Pasted.UNKNOWN && what != Pasted.NOTHING);
			go[0].setText(I18n.t(what == Pasted.REQUEST ? "chat.join_check" : what == Pasted.GROUP ? "chat.group_join_go" : "chat.join_connect"));
			if (d.isDisplayable()) {
				ChatParts.refit(d);
			}
		};
		text.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				SwingUtilities.invokeLater(look);
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				SwingUtilities.invokeLater(look);
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// only the style
			}
		});
		JPanel form = new JPanel(new MigLayout("insets 16, wrap 1, hidemode 3", "[grow, fill]"));
		form.add(ChatParts.wrapped(I18n.t("chat.join_paste"), 420));
		form.add(new JScrollPane(text), "gaptop 4");
		form.add(kind);
		form.add(groupPart, "gaptop 6");
		form.add(serverPart, "gaptop 6");
		form.add(chatPart, "gaptop 6");
		form.add(go[0], "gaptop 8");
		form.add(result);
		form.add(code);
		look.run();
		ChatStyle.cursors(form);
		d.setContentPane(form);
		d.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
		DialogFit.apply(d, this);
		return d;
	}

	/** A request that came as text did not travel on a secure link: the code must be compared before saying yes */
	private void importRequest(JDialog d, String text, JLabel result) {
		try {
			screept.crypter.link.LinkGroups.JoinOffer offer = manager.groups().importRequest(text);
			String who = offer.request.name();
			String extra = offer.request.wantsHistory() ? " " + I18n.t("chat.group_import_history") : "";
			if (ChatParts.confirm(d, I18n.t("chat.group_import_title"), I18n.fmt("chat.group_import_check", who, offer.groupName, extra, offer.request.safetyCode()),
					I18n.t("chat.accept"))) {
				d.dispose();
				acceptOffer(offer);
			}
		} catch (IOException e) {
			result.setText(ChatParts.wrap(escape(ChatParts.problem(e.getMessage())), 420));
			ChatParts.refit(d);
		}
	}

	// ------------------------------------------------------------------------------------- list cells

	/** Avatar with the state dot, name, the last line, its time; with something new the name is bright, the line too, and a number says how much. */
	private static final Color STAR = new Color(0xF2B84B);

	private final class ContactCell extends JPanel implements javax.swing.ListCellRenderer<ChatItem> {
		private static final long serialVersionUID = 1L;
		private ChatItem item;
		private boolean selected;

		ContactCell() {
			setOpaque(false);
		}

		@Override
		public Component getListCellRendererComponent(JList<? extends ChatItem> l, ChatItem value, int index, boolean sel, boolean focus) {
			item = value;
			selected = sel;
			return this;
		}

		@Override
		protected void paintComponent(Graphics g) {
			if (item == null) {
				return;
			}
			Graphics2D g2 = (Graphics2D) g.create();
			ChatStyle.quality(g2);
			int w = getWidth();
			int h = getHeight();
			boolean fresh = item.unread > 0 || item.asks;
			Color bg = ChatStyle.panel();
			if (selected || fresh) {
				bg = ChatStyle.mix(ChatStyle.panel(), ChatStyle.accent(), selected ? ChatStyle.dark() ? 0.55 : 0.28 : 0.14);
				g2.setColor(bg);
				g2.fill(new RoundRectangle2D.Double(6, 2, w - 12, h - 4, 14, 14));
			}
			if (fresh && !selected) {
				g2.setColor(ChatStyle.accent());
				g2.fill(new RoundRectangle2D.Double(6, 10, 4, h - 20, 4, 4));
			}
			int d = 44;
			int y = (h - d) / 2;
			boolean onDark = selected && ChatStyle.dark(); // the light green of the light theme wants dark text
			Color fg = onDark ? Color.WHITE : ChatStyle.text();
			Color sub = onDark ? new Color(255, 255, 255, 190) : selected ? ChatStyle.mix(ChatStyle.text(), ChatStyle.panel(), 0.2) : ChatStyle.mix(ChatStyle.text(), ChatStyle.panel(), 0.45);
			if (item.isGroup()) {
				ChatStyle.avatar(g2, 14, y, d, item.title, item.groupId);
				g2.setColor(bg);
				g2.fill(new Ellipse2D.Double(14 + d - 18, y + d - 18, 20, 20));
				ChatStyle.glyph(g2, ChatStyle.Glyph.GROUP, 14 + d - 16, y + d - 16, 16, fg);
			} else {
				ChatStyle.avatar(g2, 14, y, d, item.title, item.contact.id(), item.contact.avatar());
				g2.setColor(bg);
				g2.fill(new Ellipse2D.Double(14 + d - 14, y + d - 14, 14, 14));
				g2.setColor(item.contact.isHere() ? GREEN : GREY);
				g2.fill(new Ellipse2D.Double(14 + d - 12, y + d - 12, 10, 10));
			}
			int tx = 14 + d + 12;
			int right = w - 14;
			String time = item.time == 0 ? "" : listTime(item.time);
			g2.setFont(ChatStyle.small());
			FontMetrics small = g2.getFontMetrics();
			g2.setColor(fresh && !selected ? ChatStyle.accent() : sub);
			g2.drawString(time, right - small.stringWidth(time), y + 16);
			int star = item.favourite ? 20 : 0;
			if (item.favourite) {
				ChatStyle.glyph(g2, ChatStyle.Glyph.STAR, right - small.stringWidth(time) - (time.isEmpty() ? 16 : 21), y + 3, 16, STAR);
			}
			int badge = 0;
			if (fresh) {
				String s = item.asks ? "!" : item.unread > 99 ? "99+" : String.valueOf(item.unread);
				g2.setFont(ChatStyle.small().deriveFont(Font.BOLD));
				FontMetrics bold = g2.getFontMetrics();
				badge = Math.max(20, bold.stringWidth(s) + 12);
				g2.setColor(item.asks ? ORANGE : onDark ? Color.WHITE : ChatStyle.accent());
				g2.fill(new RoundRectangle2D.Double(right - badge, y + d - 20, badge, 20, 20, 20));
				g2.setColor(onDark && !item.asks ? ChatStyle.accent() : Color.WHITE);
				g2.drawString(s, right - badge + (badge - bold.stringWidth(s)) / 2, y + d - 6);
			}
			g2.setFont(ChatStyle.body().deriveFont(fresh ? Font.BOLD : Font.PLAIN));
			FontMetrics fm = g2.getFontMetrics();
			g2.setColor(fg);
			boolean verified = !item.isGroup() && item.contact.isVerified();
			g2.drawString(clip(item.title + (verified ? "  \u2713" : ""), fm, right - tx - small.stringWidth(time) - star - 8), tx, y + 16);
			g2.setFont(ChatStyle.small().deriveFont(fresh ? Font.BOLD : Font.PLAIN, ChatStyle.small().getSize2D() + 1f));
			fm = g2.getFontMetrics();
			g2.setColor(fresh ? fg : sub);
			ChatView.paintLine(g2, clip(item.preview, fm, right - tx - (badge > 0 ? badge + 6 : 0)), tx, y + d - 6);
			g2.dispose();
		}

		private String listTime(long time) {
			boolean today = new SimpleDateFormat("yyyyMMdd").format(new Date(time)).equals(new SimpleDateFormat("yyyyMMdd").format(new Date()));
			return today ? new SimpleDateFormat("HH:mm").format(new Date(time)) : ChatParts.date(java.text.DateFormat.SHORT, time);
		}

		private String clip(String s, FontMetrics fm, int width) {
			String cut = s.length() > 300 ? s.substring(0, 300) : s; // it has no more room than this
			if (cut == s && ChatView.lineWidth(s, fm) <= width) {
				return s;
			}
			while (cut.length() > 1 && ChatView.lineWidth(cut + "...", fm) > width) {
				cut = cut.substring(0, cut.length() - (Character.isLowSurrogate(cut.charAt(cut.length() - 1)) ? 2 : 1));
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

		void choose(boolean viaServer) {
			if (server.isSelected() != viaServer && server.isEnabled()) {
				(viaServer ? server : direct).doClick(0);
			}
		}
	}
}
