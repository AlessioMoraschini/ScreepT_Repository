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
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.io.File;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import gui.commons.help.GuideAnchors;
import gui.commons.help.GuideHelp;
import gui.commons.imagestudio.DialogFit;
import net.miginfocom.swing.MigLayout;
import screept.crypter.engine.CryptoException;
import screept.crypter.group.GroupInvite;
import screept.crypter.group.GroupNode;
import screept.crypter.group.relay.GroupRelayLauncher;
import screept.crypter.group.relay.GroupRelayMain;
import screept.crypter.link.LinkGroups;
import screept.crypter.link.LinkSessionManager;
import various.common.light.i18n.I18n;

/**
 * Group chats of the Secure chat: a list of groups, the conversation, who can read what. Everything that is not drawing lives in
 * {@link LinkGroups}; this window only asks and shows. Opened from the chat window, which owns the connection.
 */
final class GroupChatFrame extends JFrame implements ChatView.Actions {

	private static final long serialVersionUID = 1L;
	private static final int MAX_SHOWN = 500;

	private static GroupChatFrame instance;

	private final LinkChatFrame owner;
	private final LinkGroups groups;
	private final LinkSessionManager manager;
	private final DefaultListModel<String> model = new DefaultListModel<String>();
	private final JList<String> list = new JList<String>(model);
	private final ChatView chatView = new ChatView(this);
	private final JTextArea input = new JTextArea(1, 20);
	private final JLabel header = new JLabel(" ");
	private final JLabel subtitle = new JLabel(" ");
	private final JCheckBox keep = new JCheckBox(I18n.t("chat.group_keep"));
	private final JButton invite = new JButton(I18n.t("chat.group_invite"));
	private final JButton details = new JButton(I18n.t("chat.group_details"));
	private final JButton send = new JButton();
	private final JButton remove = new JButton(I18n.t("chat.group_remove"));
	private final JLabel notice = new JLabel(" ");
	private final Set<String> announced = new HashSet<String>();
	private final Map<String, Integer> unread = new HashMap<String, Integer>();
	private final ExecutorService worker = Executors.newSingleThreadExecutor(new java.util.concurrent.ThreadFactory() {
		@Override
		public Thread newThread(Runnable r) {
			Thread t = new Thread(r, "SCPT-Link groups");
			t.setDaemon(true);
			return t;
		}
	});
	private boolean syncing;

	static void open(LinkChatFrame owner, LinkSessionManager manager) {
		if (instance == null || !instance.isDisplayable()) {
			instance = new GroupChatFrame(owner, manager);
		}
		instance.setVisible(true);
		instance.toFront();
	}

	/** The window if it is open, so events of the connection can update it */
	static GroupChatFrame current() {
		return instance != null && instance.isDisplayable() ? instance : null;
	}

	private GroupChatFrame(LinkChatFrame owner, LinkSessionManager manager) {
		super(I18n.t("chat.group_title"));
		this.owner = owner;
		this.manager = manager;
		this.groups = manager.groups();
		setName("GroupChatFrame");
		setIconImages(Arrays.asList(ChatIcon.image(16), ChatIcon.image(32), ChatIcon.image(64)));
		setDefaultCloseOperation(DISPOSE_ON_CLOSE);
		setContentPane(build());
		ChatStyle.cursors(getContentPane());
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosed(WindowEvent e) {
				worker.shutdownNow();
			}
		});
		refreshList(null);
		setSize(980, 640);
		setLocationRelativeTo(owner);
	}

	// ------------------------------------------------------------------------------------------ layout

	private JComponent build() {
		list.setCellRenderer(new DefaultListCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public java.awt.Component getListCellRendererComponent(JList<?> l, Object value, int index, boolean selected, boolean focus) {
				String id = (String) value;
				JLabel label = (JLabel) super.getListCellRendererComponent(l, "", index, selected, focus);
				int n = unread.containsKey(id) ? unread.get(id) : 0;
				label.setText("<html><b>" + escape(groups.title(id)) + (n > 0 ? " (" + n + ")" : "") + "</b><br><small>" + escape(stateOf(id))
						+ "</small></html>");
				label.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 8));
				return label;
			}
		});
		list.setFixedCellHeight(56);
		list.setBackground(ChatStyle.panel());
		list.addListSelectionListener(e -> {
			if (!e.getValueIsAdjusting() && !syncing) {
				selectionChanged();
			}
		});
		JPanel left = new JPanel(new BorderLayout());
		left.setBackground(ChatStyle.panel());
		JLabel title = new JLabel(I18n.t("chat.group_list"));
		title.setFont(title.getFont().deriveFont(Font.BOLD, 15f));
		title.setBorder(BorderFactory.createEmptyBorder(12, 14, 8, 8));
		JPanel top = new JPanel(new BorderLayout());
		top.setOpaque(false);
		top.add(title, BorderLayout.CENTER);
		JButton how = GuideHelp.button(GuideAnchors.SECURE_CHAT);
		how.setToolTipText(I18n.t("chat.how_tip"));
		top.add(how, BorderLayout.EAST);
		left.add(top, BorderLayout.NORTH);
		JScrollPane scroll = new JScrollPane(list);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		left.add(scroll, BorderLayout.CENTER);
		JPanel buttons = new JPanel(new MigLayout("insets 8, wrap 2", "[grow, fill][grow, fill]"));
		buttons.setOpaque(false);
		buttons.add(button("chat.group_new", this::newGroupDialog), "span 2");
		buttons.add(button("chat.group_join", this::joinDialog));
		buttons.add(button("chat.group_import", this::importDialog));
		left.add(buttons, BorderLayout.SOUTH);

		input.setLineWrap(true);
		input.setWrapStyleWord(true);
		input.setFont(ChatStyle.body());
		input.setBorder(BorderFactory.createEmptyBorder(6, 4, 6, 4));
		input.putClientProperty("JTextField.placeholderText", I18n.t("chat.type_here"));
		input.setOpaque(false);
		input.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "send");
		input.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, KeyEvent.SHIFT_DOWN_MASK), "insert-break");
		input.getActionMap().put("send", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				sendInput();
			}
		});
		send.setIcon(ChatStyle.icon(ChatStyle.Glyph.SEND, 22, Color.WHITE));
		send.setToolTipText(I18n.t("chat.send"));
		send.setContentAreaFilled(false);
		send.setFocusPainted(false);
		send.setFocusable(false);
		send.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
		send.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		send.addActionListener(e -> sendInput());

		header.setFont(header.getFont().deriveFont(Font.BOLD, 15f));
		subtitle.setFont(subtitle.getFont().deriveFont(Font.PLAIN, 12f));
		keep.setOpaque(false);
		keep.setToolTipText("<html><body style='width:340px'>" + I18n.t("chat.group_keep_tip") + "</body></html>");
		keep.addActionListener(e -> keepToggled());
		invite.addActionListener(e -> {
			String id = selected();
			if (id != null) {
				owner.inviteDialog(id);
			}
		});
		details.addActionListener(e -> detailsDialog());
		remove.addActionListener(e -> removeSelected());
		JPanel head = new JPanel(new MigLayout("insets 8 14 8 10, gapx 10", "[grow][][][][]", "[]0[]"));
		head.setBackground(ChatStyle.panel());
		head.add(header, "growx, aligny bottom");
		head.add(keep, "span 1 2");
		head.add(invite, "span 1 2");
		head.add(details, "span 1 2");
		head.add(remove, "span 1 2, wrap");
		head.add(subtitle, "growx, aligny top");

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
		field.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 4));
		JScrollPane inputScroll = new JScrollPane(input);
		inputScroll.setBorder(BorderFactory.createEmptyBorder());
		inputScroll.setOpaque(false);
		inputScroll.getViewport().setOpaque(false);
		field.add(inputScroll, BorderLayout.CENTER);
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

		notice.setBorder(BorderFactory.createEmptyBorder(6, 14, 6, 14));
		notice.setOpaque(true);
		notice.setBackground(ChatStyle.mix(ChatStyle.panel(), ChatStyle.accent(), 0.2));
		notice.setVisible(false);
		JPanel center = new JPanel(new BorderLayout());
		center.add(notice, BorderLayout.NORTH);
		center.add(chatView.scroller(), BorderLayout.CENTER);
		JPanel right = new JPanel(new BorderLayout());
		right.add(head, BorderLayout.NORTH);
		right.add(center, BorderLayout.CENTER);
		right.add(bottom, BorderLayout.SOUTH);

		JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
		split.setResizeWeight(0.0);
		split.setDividerLocation(250);
		split.setBorder(BorderFactory.createEmptyBorder());
		return split;
	}

	private static JButton button(String id, Runnable action) {
		JButton b = new JButton(I18n.t(id));
		b.setName(id);
		b.addActionListener(e -> action.run());
		return b;
	}

	private static String escape(String s) {
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	// ------------------------------------------------------------------------------------------ state of the window

	private String selected() {
		return list.getSelectedValue();
	}

	private String stateOf(String id) {
		if (groups.isJoining(id)) {
			return I18n.t("chat.group_joining");
		}
		Boolean left = groups.with(id, n -> n.isLeft());
		if (left != null && left) {
			return I18n.t("chat.group_left_short");
		}
		Integer n = groups.with(id, g -> g.members().size());
		return I18n.fmt("chat.group_members_n", n == null ? 0 : n);
	}

	void refreshList(String keepId) {
		String wanted = keepId != null ? keepId : selected();
		syncing = true;
		model.clear();
		for (String id : groups.ids()) {
			model.addElement(id);
		}
		if (wanted != null && model.contains(wanted)) {
			list.setSelectedValue(wanted, true);
		} else if (!model.isEmpty()) {
			list.setSelectedIndex(0);
		}
		syncing = false;
		selectionChanged();
	}

	private void selectionChanged() {
		String id = selected();
		boolean have = id != null;
		invite.setEnabled(false);
		details.setEnabled(have);
		input.setEnabled(have);
		send.setEnabled(have);
		keep.setEnabled(false);
		remove.setVisible(false);
		notice.setVisible(false);
		if (!have) {
			header.setText(I18n.t("chat.group_empty"));
			subtitle.setText(" ");
			chatView.clear();
			return;
		}
		unread.remove(id);
		boolean joining = groups.isJoining(id);
		boolean left = Boolean.TRUE.equals(groups.with(id, n -> n.isLeft()));
		header.setText(groups.title(id));
		String names = groups.<String>with(id, n -> String.join(", ", n.memberNames()));
		subtitle.setText(joining ? I18n.t("chat.group_joining") : left ? I18n.t("chat.group_left") : String.valueOf(names));
		invite.setEnabled(!joining && !left);
		keep.setEnabled(!joining && !left);
		syncing = true;
		keep.setSelected(!left);
		syncing = false;
		input.setEnabled(!joining && !left);
		send.setEnabled(!joining && !left);
		remove.setVisible(left || joining);
		renderConversation(id);
		showDecisions(id);
		list.repaint();
	}

	private void renderConversation(String id) {
		List<GroupNode.Line> lines = groups.with(id, n -> n.messages());
		List<ChatMessage> shown = new ArrayList<ChatMessage>();
		boolean locked = false;
		if (lines != null) {
			for (GroupNode.Line l : lines.size() > MAX_SHOWN ? lines.subList(lines.size() - MAX_SHOWN, lines.size()) : lines) {
				String text;
				if (l.text == null) {
					text = "_\uD83D\uDD12 " + I18n.t("chat.group_locked") + "_";
					locked = true;
				} else {
					text = l.mine ? l.text : "**" + l.author + "**\n" + l.text;
				}
				shown.add(new ChatMessage(l.mine, l.time, text, null));
			}
		}
		chatView.show(shown);
		if (locked) {
			notice.setText("<html>\uD83D\uDD12 " + escape(I18n.t("chat.group_locked_notice")) + "</html>");
			notice.setVisible(true);
		}
	}

	/** Events of the connection arrive here (any thread) */
	void groupUpdated(final String id, final int added) {
		SwingUtilities.invokeLater(() -> {
			if (!isDisplayable()) {
				return;
			}
			if (!model.contains(id)) {
				refreshList(selected());
				return;
			}
			if (id.equals(selected())) {
				selectionChanged();
			} else if (added > 0) {
				unread.put(id, (unread.containsKey(id) ? unread.get(id) : 0) + added);
				list.repaint();
				showDecisions(id);
			}
		});
	}

	void groupsChanged() {
		SwingUtilities.invokeLater(() -> {
			if (isDisplayable()) {
				refreshList(null);
			}
		});
	}

	/** Opens a small window for each vote that waits for this member, once */
	private void showDecisions(final String id) {
		List<GroupNode.Decision> decisions = groups.with(id, n -> n.decisions());
		if (decisions == null) {
			return;
		}
		for (final GroupNode.Decision d : decisions) {
			if (announced.add(d.id)) {
				final JDialog dialog = new JDialog(this, I18n.t("chat.group_pending"), false);
				String text = I18n.fmt(d.rejoin ? "chat.group_vote_rejoin" : "chat.group_vote_history", d.who, d.approvals, d.required);
				JButton approve = new JButton(I18n.t("chat.group_approve"));
				JButton later = new JButton(I18n.t("chat.group_later"));
				approve.addActionListener(e -> {
					dialog.dispose();
					run(() -> groups.approve(id, d.id), id);
				});
				later.addActionListener(e -> dialog.dispose());
				JPanel p = new JPanel(new MigLayout("insets 14, wrap 2", "[grow, fill][grow, fill]"));
				p.add(new JLabel("<html><body style='width:340px'>" + escape(groups.title(id)) + "<br><br>" + escape(text) + "<br><br><small>"
						+ escape(I18n.t("chat.group_vote_note")) + "</small></body></html>"), "span 2");
				p.add(approve);
				p.add(later);
				ChatStyle.cursors(p);
				dialog.setContentPane(p);
				DialogFit.apply(dialog, this);
				dialog.setVisible(true);
			}
		}
	}

	// ------------------------------------------------------------------------------------------ actions

	private interface Task {
		void run() throws Exception;
	}

	/** Something that can wait or fail: off the window thread, then the window is refreshed */
	private void run(final Task task, final String id) {
		worker.execute(() -> {
			try {
				task.run();
			} catch (Exception e) {
				SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, String.valueOf(e.getMessage()), I18n.t("chat.group_title"),
						JOptionPane.WARNING_MESSAGE));
			}
			groupUpdated(id, 0);
		});
	}

	private void sendInput() {
		final String id = selected();
		final String text = input.getText().trim();
		if (id == null || text.isEmpty() || !input.isEnabled()) {
			return;
		}
		input.setText("");
		run(() -> groups.send(id, text), id);
	}

	private void keepToggled() {
		if (syncing) {
			return;
		}
		final String id = selected();
		if (id == null || keep.isSelected()) {
			return;
		}
		int answer = JOptionPane.showConfirmDialog(this, "<html><body style='width:380px'>" + escape(I18n.fmt("chat.group_leave_confirm", groups.title(id)))
				+ "</body></html>", I18n.t("chat.group_title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
		if (answer == JOptionPane.OK_OPTION) {
			run(() -> groups.leave(id), id);
		} else {
			syncing = true;
			keep.setSelected(true);
			syncing = false;
		}
	}

	private void removeSelected() {
		String id = selected();
		if (id != null && JOptionPane.showConfirmDialog(this, I18n.fmt("chat.group_remove_confirm", groups.title(id)), I18n.t("chat.group_title"),
				JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.OK_OPTION) {
			groups.remove(id);
			refreshList(null);
		}
	}

	private String defaultName() {
		String user = System.getProperty("user.name", "");
		return user.isEmpty() ? "me" : user;
	}

	void newGroupDialog() {
		final JTextField name = new JTextField(22);
		final JTextField me = new JTextField(defaultName(), 22);
		JPanel p = new JPanel(new MigLayout("insets 6, wrap 1", "[grow, fill]"));
		p.add(new JLabel(I18n.t("chat.group_new_name")));
		p.add(name);
		p.add(new JLabel(I18n.t("chat.group_my_name")));
		p.add(me);
		ChatStyle.cursors(p);
		if (JOptionPane.showConfirmDialog(this, p, I18n.t("chat.group_new"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION
				|| name.getText().trim().isEmpty()) {
			return;
		}
		try {
			String id = groups.create(name.getText().trim(), me.getText().trim().isEmpty() ? defaultName() : me.getText().trim());
			refreshList(id);
		} catch (java.io.IOException | CryptoException e) {
			JOptionPane.showMessageDialog(this, String.valueOf(e.getMessage()), I18n.t("chat.group_title"), JOptionPane.WARNING_MESSAGE);
		}
	}

	private void joinDialog() {
		final JDialog d = new JDialog(this, I18n.t("chat.group_join_title"), true);
		final JTextArea text = new JTextArea(6, 40);
		text.setLineWrap(true);
		final JTextField me = new JTextField(defaultName(), 22);
		final JCheckBox history = new JCheckBox("<html><body style='width:360px'>" + escape(I18n.t("chat.group_join_history")) + "</body></html>");
		final JTextArea ticket = new JTextArea(4, 40);
		ticket.setLineWrap(true);
		ticket.setEditable(false);
		final JLabel result = new JLabel(" ");
		final JButton go = new JButton(I18n.t("chat.group_join_go"));
		final JButton copy = new JButton(I18n.t("chat.invite_copy"));
		copy.setEnabled(false);
		copy.addActionListener(e -> Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(ticket.getText()), null));
		go.addActionListener(e -> {
			go.setEnabled(false);
			result.setText(I18n.t("chat.join_connecting"));
			final String invite = text.getText();
			worker.execute(() -> {
				try {
					LinkGroups.JoinTicket t = groups.join(invite, me.getText().trim().isEmpty() ? defaultName() : me.getText().trim(), history.isSelected());
					SwingUtilities.invokeLater(() -> {
						ticket.setText(t.requestText);
						copy.setEnabled(true);
						result.setText("<html><body style='width:420px'>" + escape(I18n.fmt("chat.group_ticket", t.safetyCode)) + "</body></html>");
						refreshList(t.groupIdHex);
						d.pack();
					});
				} catch (java.io.IOException | CryptoException ex) {
					SwingUtilities.invokeLater(() -> {
						result.setText("<html><body style='width:420px'>" + escape(String.valueOf(ex.getMessage())) + "</body></html>");
						go.setEnabled(true);
					});
				}
			});
		});
		JPanel p = new JPanel(new MigLayout("insets 14, wrap 1", "[grow, fill]"));
		p.add(new JLabel("<html><body style='width:420px'>" + escape(I18n.t("chat.group_join_text")) + "</body></html>"));
		p.add(new JScrollPane(text));
		p.add(new JLabel(I18n.t("chat.group_my_name")));
		p.add(me);
		p.add(history);
		p.add(go, "gaptop 6");
		p.add(result, "gaptop 6");
		p.add(new JScrollPane(ticket));
		p.add(copy);
		ChatStyle.cursors(p);
		d.setContentPane(p);
		DialogFit.apply(d, this);
		d.setVisible(true);
	}

	private void importDialog() {
		final JTextArea text = new JTextArea(6, 40);
		text.setLineWrap(true);
		JPanel p = new JPanel(new MigLayout("insets 6, wrap 1", "[grow, fill]"));
		p.add(new JLabel("<html><body style='width:420px'>" + escape(I18n.t("chat.group_import_text")) + "</body></html>"));
		p.add(new JScrollPane(text));
		ChatStyle.cursors(p);
		if (JOptionPane.showConfirmDialog(this, p, I18n.t("chat.group_import_title"), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
			return;
		}
		try {
			offerDialog(this, groups, groups.importRequest(text.getText()));
		} catch (java.io.IOException e) {
			JOptionPane.showMessageDialog(this, String.valueOf(e.getMessage()), I18n.t("chat.group_title"), JOptionPane.WARNING_MESSAGE);
		}
	}

	/** A member decides about somebody who asks to join: the request came on a live link (authenticated) or as text (compare the code) */
	static void offerDialog(java.awt.Component parent, final LinkGroups groups, final LinkGroups.JoinOffer offer) {
		String who = offer.request.name();
		String extra = offer.request.wantsHistory() ? " " + I18n.t("chat.group_import_history") : "";
		String message = offer.authenticated ? I18n.fmt("chat.group_offer_link", who, offer.via == null ? "" : offer.via.name(), offer.groupName, extra)
				: I18n.fmt("chat.group_import_check", who, offer.groupName, extra, offer.request.safetyCode());
		int answer = JOptionPane.showConfirmDialog(parent, "<html><body style='width:400px'>" + escape(message) + "</body></html>",
				I18n.t("chat.group_import_title"), JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
		if (answer == JOptionPane.YES_OPTION) {
			try {
				groups.acceptJoin(offer);
			} catch (java.io.IOException | CryptoException e) {
				JOptionPane.showMessageDialog(parent, String.valueOf(e.getMessage()), I18n.t("chat.group_title"), JOptionPane.WARNING_MESSAGE);
			}
		}
	}

	private void detailsDialog() {
		final String id = selected();
		if (id == null) {
			return;
		}
		final JDialog d = new JDialog(this, I18n.t("chat.group_details_title"), true);
		JPanel p = new JPanel(new MigLayout("insets 14, wrap 2", "[grow, fill][]"));
		List<GroupNode.MemberInfo> members = groups.with(id, n -> n.members());
		p.add(new JLabel(I18n.t("chat.group_members")), "span 2");
		if (members != null) {
			for (GroupNode.MemberInfo m : members) {
				p.add(new JLabel("\u2022 " + m.name + (m.me ? " (" + I18n.t("chat.group_you") + ")" : "")), "span 2");
			}
		}
		List<GroupNode.Decision> decisions = groups.with(id, n -> n.decisions());
		if (decisions != null && !decisions.isEmpty()) {
			p.add(new JLabel(I18n.t("chat.group_pending")), "span 2, gaptop 10");
			for (final GroupNode.Decision dec : decisions) {
				p.add(new JLabel("<html><body style='width:300px'>" + escape(I18n.fmt(dec.rejoin ? "chat.group_vote_rejoin" : "chat.group_vote_history", dec.who,
						dec.approvals, dec.required)) + "</body></html>"));
				JButton approve = new JButton(I18n.t("chat.group_approve"));
				approve.addActionListener(e -> {
					approve.setEnabled(false);
					run(() -> groups.approve(id, dec.id), id);
				});
				p.add(approve);
			}
		}
		JButton ask = new JButton(I18n.t("chat.group_history_ask"));
		ask.setToolTipText("<html><body style='width:340px'>" + I18n.t("chat.group_history_tip") + "</body></html>");
		ask.addActionListener(e -> {
			ask.setEnabled(false);
			run(() -> groups.requestHistory(id), id);
		});
		p.add(ask, "span 2, gaptop 10");

		final JTextField relay = new JTextField(groups.with(id, n -> n.relay()), 24);
		JButton save = new JButton(I18n.t("chat.group_relay_save"));
		save.addActionListener(e -> run(() -> groups.setRelay(id, relay.getText()), id));
		p.add(new JLabel(I18n.t("chat.group_relay")), "span 2, gaptop 10");
		p.add(relay);
		p.add(save);
		p.add(new JLabel("<html><body style='width:420px'><small>" + escape(I18n.t("chat.group_relay_note")) + "</small></body></html>"), "span 2");
		final int port = GroupRelayMain.DEFAULT_PORT;
		final File dir = GroupRelayLauncher.defaultDir();
		final JButton start = new JButton(I18n.fmt("chat.group_relay_start", port));
		final JButton stop = new JButton(I18n.t("chat.group_relay_stop"));
		stop.setEnabled(GroupRelayLauncher.isRunning(port));
		start.setEnabled(!stop.isEnabled());
		start.addActionListener(e -> {
			try {
				GroupRelayLauncher.start(port, dir);
				start.setEnabled(false);
				stop.setEnabled(true);
				if (relay.getText().trim().isEmpty()) {
					relay.setText(localHost() + ":" + port);
				}
			} catch (java.io.IOException ex) {
				JOptionPane.showMessageDialog(d, String.valueOf(ex.getMessage()), I18n.t("chat.group_title"), JOptionPane.WARNING_MESSAGE);
			}
		});
		stop.addActionListener(e -> {
			if (GroupRelayLauncher.stop(dir)) {
				stop.setEnabled(false);
				start.setEnabled(true);
			}
		});
		p.add(start);
		p.add(stop);
		ChatStyle.cursors(p);
		d.setContentPane(p);
		DialogFit.apply(d, this);
		d.setVisible(true);
	}

	private static String localHost() {
		try {
			return InetAddress.getLocalHost().getHostAddress();
		} catch (java.io.IOException e) {
			return "127.0.0.1";
		}
	}

	// ------------------------------------------------------------------------------------------ ChatView.Actions

	@Override
	public void openImage(ChatMessage message) {
		// no pictures in groups yet
	}

	@Override
	public void save(ChatMessage message) {
		// no files in groups yet
	}

	@Override
	public void copy(ChatMessage message) {
		Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(message.text), null);
	}
}
