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
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.File;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import gui.commons.imagestudio.DialogFit;
import net.miginfocom.swing.MigLayout;
import screept.crypter.group.GroupNode;
import screept.crypter.group.relay.GroupRelayLauncher;
import screept.crypter.group.relay.GroupRelayMain;
import screept.crypter.link.LinkGroups;
import screept.crypter.link.LinkQuote;
import screept.gui.speech.SpeechBar;
import various.common.light.i18n.I18n;

/**
 * The conversation of a group, on the right side of the chat window. Everything that is not drawing lives in {@link LinkGroups}; this
 * panel only asks and shows.
 */
final class GroupChatPanel extends JPanel implements ChatView.Actions {

	private static final long serialVersionUID = 1L;
	private static final int MAX_SHOWN = 500;

	private final LinkChatFrame owner;
	private final ChatView chatView = new ChatView(this);
	private final ChatBanner.Stack banners = new ChatBanner.Stack();
	private final JTextArea input = new JTextArea(1, 20);
	private final SpeechBar speech = SpeechBar.narrow();
	private final ReplyBar replyBar = new ReplyBar(input);
	private final JLabel avatar = new JLabel();
	private final JLabel header = ChatParts.plain(new JLabel(" "));
	private final JLabel subtitle = new JLabel(" ");
	private final JButton invite;
	private final JButton details;
	private final JButton send = new JButton();
	private final Map<String, String> drafts = new HashMap<String, String>();
	private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "SCPT-Link groups");
		t.setDaemon(true);
		return t;
	});
	private LinkGroups groups;
	private String id;
	/** The messages on the screen and their group: only what changes is drawn again */
	private List<String> shownIds;
	private String shownGroup;
	/** The notice that nobody can be reached, as it is on the screen; empty when it is not */
	private String awayShown = "";

	GroupChatPanel(LinkChatFrame owner) {
		super(new BorderLayout());
		this.owner = owner;
		header.setFont(header.getFont().deriveFont(Font.BOLD, 15f));
		subtitle.setFont(subtitle.getFont().deriveFont(Font.PLAIN, 12f));
		invite = ChatParts.button("chat.group_invite", () -> owner.inviteDialog(id));
		details = ChatParts.button("chat.group_details", this::detailsDialog);
		JPanel head = new JPanel(new MigLayout("insets 8 14 8 10, gapx 10", "[][grow][][]", "[]0[]"));
		head.setBackground(ChatStyle.panel());
		head.add(avatar, "span 1 2");
		head.add(header, "growx, wmin 60, aligny bottom");
		head.add(invite, "span 1 2");
		head.add(details, "span 1 2, wrap");
		head.add(subtitle, "growx, wmin 60, aligny top");
		JPanel top = new JPanel(new BorderLayout());
		top.setBackground(ChatStyle.chatBg());
		top.add(head, BorderLayout.NORTH);
		top.add(banners, BorderLayout.CENTER);
		add(top, BorderLayout.NORTH);
		add(chatView.scroller(), BorderLayout.CENTER);
		final JButton emoji = new JButton();
		ChatParts.flat(emoji, ChatStyle.Glyph.SMILE, 22, ChatStyle.muted(), I18n.t("chat.emoji"));
		emoji.addActionListener(e -> EmojiPicker.open(emoji, new java.awt.Point(0, 0), emoji(), text -> {
			if (input.isEnabled()) {
				input.replaceSelection(text);
				input.requestFocusInWindow();
			}
		}));
		add(ChatParts.under(speech,
				replyBar.over(ChatParts.composer(input, new JScrollPane(input), send, null, ChatParts.withMicrophone(speech, input, emoji), this::sendInput))), BorderLayout.SOUTH);
	}

	void close() {
		worker.shutdown(); // a text sent a moment ago still goes in the group
		try {
			worker.awaitTermination(20, java.util.concurrent.TimeUnit.SECONDS); // nearly always at once; on a slow PC better late than without it
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		worker.shutdownNow();
	}

	String current() {
		return id;
	}

	void show(LinkGroups groups, String groupId) {
		if (!groupId.equals(id)) {
			speech.close();
			if (id != null) {
				drafts.put(id, input.getText());
			}
			input.setText(drafts.containsKey(groupId) ? drafts.remove(groupId) : "");
		}
		this.groups = groups;
		this.id = groupId;
		replyBar.shown(groupId);
		refresh();
	}

	/** The group is not shown any more (deleted) */
	void forget(String groupId) {
		drafts.remove(groupId);
		replyBar.forget(groupId);
		if (groupId.equals(id)) {
			id = null;
			shownGroup = null;
			input.setText("");
			chatView.clear();
		}
	}

	// ------------------------------------------------------------------------------------------ what is shown

	/** One line about where we stand, for the list and the header */
	static String stateOf(LinkGroups groups, String id) {
		if (groups.isJoining(id)) {
			GroupNode.Decision mine = groups.with(id, n -> n.myAdmission());
			return mine == null ? I18n.t("chat.group_joining") : I18n.fmt("chat.group_admission_short", mine.approvals, mine.required);
		}
		if (Boolean.TRUE.equals(groups.with(id, n -> n.isLeft()))) {
			return I18n.t("chat.group_left_short");
		}
		Integer n = groups.with(id, g -> g.members().size());
		return n == null ? "" : n == 1 ? I18n.t("chat.group_only_you") : I18n.fmt("chat.group_members_n", n);
	}

	void refresh() {
		if (id == null || groups == null || groups.with(id, n -> true) == null) {
			return;
		}
		boolean joining = groups.isJoining(id);
		boolean left = Boolean.TRUE.equals(groups.with(id, n -> n.isLeft()));
		boolean writes = !joining && !left && Boolean.TRUE.equals(groups.with(id, n -> n.canWrite()));
		String title = groups.title(id);
		avatar.setIcon(ChatStyle.avatarIcon(title, id, 40));
		header.setText(title);
		String names = groups.<String>with(id, n -> String.join(", ", n.memberNames()));
		subtitle.setText(joining || left ? stateOf(groups, id) : stateOf(groups, id) + ": " + names);
		subtitle.setToolTipText(joining || left ? null : names);
		subtitle.setForeground(ChatStyle.muted());
		invite.setVisible(!joining && !left);
		details.setVisible(!joining && !left);
		input.setEnabled(writes);
		send.setEnabled(writes);
		int locked = showConversation(joining);
		showBanners(joining, left, writes, locked);
	}

	private static ChatMessage message(GroupNode.Line l) {
		ChatMessage m = new ChatMessage(l.mine, l.time, l.text, null);
		m.groupLine = l.id;
		m.author = l.author;
		m.authorId = l.authorId;
		return m;
	}

	/** The last line for the list of the chats; a reaction taken back says nothing, then the one before */
	static String preview(LinkGroups groups, String id, GroupNode.Line last) {
		GroupNode.Line shown = last;
		if (LinkQuote.preview(last.text).isEmpty()) {
			for (GroupNode.Line l : messages(groups, id)) {
				shown = l.text == null || LinkQuote.preview(l.text).isEmpty() ? shown : l;
			}
		}
		return (shown.mine ? I18n.t("chat.me") : shown.author) + ": " + LinkQuote.preview(shown.text);
	}

	/** None when the group has just been deleted */
	private static List<GroupNode.Line> messages(LinkGroups groups, String id) {
		List<GroupNode.Line> all = groups.with(id, n -> n.messages());
		return all == null ? Collections.<GroupNode.Line>emptyList() : all;
	}

	/** What can be answered to now, in order, and the one on the screen among them */
	private List<ChatMessage> lines() {
		List<ChatMessage> all = new ArrayList<ChatMessage>();
		for (GroupNode.Line l : messages(groups, id)) {
			if (l.text != null) {
				all.add(message(l));
			}
		}
		return all;
	}

	private static ChatMessage same(List<ChatMessage> lines, ChatMessage m) {
		for (ChatMessage l : lines) {
			if (m != null && l.groupLine.equals(m.groupLine)) {
				return l;
			}
		}
		return null;
	}

	/** @return how many messages cannot be read: they are not drawn one by one, a banner says it once */
	private int showConversation(boolean joining) {
		List<GroupNode.Line> lines = joining ? Collections.<GroupNode.Line>emptyList() : groups.with(id, n -> n.messages());
		List<ChatMessage> shown = new ArrayList<ChatMessage>();
		List<String> ids = new ArrayList<String>();
		int locked = 0;
		for (GroupNode.Line l : lines) {
			if (l.text == null) {
				locked++;
			} else {
				ids.add(l.id);
				shown.add(message(l));
			}
		}
		boolean same = id.equals(shownGroup);
		if (same && !shownIds.isEmpty() && ids.size() >= shownIds.size() && ids.subList(0, shownIds.size()).equals(shownIds)) {
			for (ChatMessage m : shown.subList(shownIds.size(), shown.size())) {
				chatView.append(m); // who is reading further up is not moved
			}
		} else if (!same || !ids.equals(shownIds)) {
			chatView.show(shown.size() > MAX_SHOWN ? shown.subList(shown.size() - MAX_SHOWN, shown.size()) : shown, same);
		}
		shownIds = ids;
		shownGroup = id;
		return locked;
	}

	private void showBanners(boolean joining, boolean left, boolean writes, int locked) {
		List<ChatBanner> list = new ArrayList<ChatBanner>();
		final String group = id;
		if (joining) {
			GroupNode.Decision mine = groups.with(id, n -> n.myAdmission());
			if (mine == null) {
				list.add(new ChatBanner(NoticeBar.Level.INFO, I18n.t("chat.group_joining_text")).action(I18n.t("chat.group_ticket_show"), () -> ticketDialog(group)));
			} else {
				list.add(new ChatBanner(NoticeBar.Level.INFO, I18n.fmt("chat.group_admission_text", mine.approvals, mine.required)));
			}
		} else if (left) {
			list.add(new ChatBanner(NoticeBar.Level.WARN, I18n.t("chat.group_left")).action(I18n.t("chat.delete_chat"), owner::deleteSelected));
		} else {
			for (final GroupNode.Decision d : owner.putOff(id)) {
				list.add(new ChatBanner(NoticeBar.Level.WARN, I18n.fmt(d.rejoin ? "chat.group_vote_rejoin" : "chat.group_vote_history", d.who, d.approvals, d.required))
						.action(I18n.t("chat.group_approve"), () -> owner.approve(group, d)));
			}
			if (!writes) {
				list.add(new ChatBanner(NoticeBar.Level.INFO, I18n.t("chat.group_no_key")));
			}
			Integer members = groups.with(id, n -> n.members().size());
			if (members != null && members == 1) {
				list.add(new ChatBanner(NoticeBar.Level.INFO, I18n.t("chat.group_alone")).action(I18n.t("chat.group_invite"), () -> owner.inviteDialog(group)));
			}
			ChatBanner away = owner.groupAway(group);
			awayShown = away == null ? "" : away.plainText();
			if (away != null) {
				list.add(away);
			}
			GroupNode.Decision asked = groups.with(id, n -> n.myHistoryRequest());
			if (asked != null) {
				list.add(new ChatBanner(NoticeBar.Level.INFO, I18n.fmt("chat.group_history_wait", locked, asked.approvals, asked.required)));
			} else if (locked > 0 && writes && members != null && members > 1) {
				list.add(new ChatBanner(NoticeBar.Level.INFO, I18n.fmt("chat.group_locked_notice", locked)).action(I18n.t("chat.group_history_ask"),
						() -> run(() -> groups.requestHistory(group))));
			}
		}
		banners.show(list);
	}

	/** Everything written again, in the language of now */
	void languageChanged() {
		shownGroup = null;
		refresh();
	}

	/** Every second, while a group is on the screen: people come and go without anything changing in the group */
	void checkAway() {
		if (id != null && groups != null) {
			ChatBanner away = owner.groupAway(id);
			if (!awayShown.equals(away == null ? "" : away.plainText())) {
				refresh();
			}
		}
	}

	String bannerText() {
		return banners.plainText();
	}

	ChatView view() {
		return chatView;
	}

	JTextArea input() {
		return input;
	}

	// ------------------------------------------------------------------------------------------ actions

	interface Task {
		void run() throws Exception;
	}

	/** Something that can wait or fail: off the window thread, then the window is refreshed */
	void run(final Task task) {
		final String about = id;
		worker.execute(() -> {
			try {
				task.run();
			} catch (Exception e) {
				SwingUtilities.invokeLater(() -> owner.warn(problem(e)));
			}
			if (about != null) {
				owner.groupUpdated(about, 0);
			}
		});
	}

	static String problem(Exception e) {
		return GroupNode.STILL_LISTED.equals(e.getMessage()) ? I18n.t("chat.group_still_listed") : ChatParts.problem(e.getMessage());
	}

	void sendInput() {
		final String to = id;
		if (to == null || input.getText().trim().isEmpty() || !input.isEnabled()) {
			return;
		}
		List<ChatMessage> lines = lines();
		final String typed = input.getText().trim();
		final String text = ChatMessage.compose(lines, same(lines, replyBar.target(to)), typed);
		if (text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 8000) {
			owner.warn(I18n.fmt("chat.too_long", 8000));
			return; // the text stays where it is
		}
		input.setText("");
		replyBar.clear();
		run(() -> {
			try {
				groups.send(to, text);
			} catch (Exception e) {
				SwingUtilities.invokeLater(() -> notSent(to, typed));
				throw e;
			}
		});
	}

	/** It goes back where it was written, before what was typed meanwhile */
	private void notSent(String group, String typed) {
		if (group.equals(id)) {
			input.setText(input.getText().isEmpty() ? typed : typed + "\n" + input.getText());
		} else if (groups.with(group, n -> true) != null) {
			String draft = drafts.get(group);
			drafts.put(group, draft == null || draft.isEmpty() ? typed : typed + "\n" + draft);
		}
	}

	@Override
	public boolean canReply(ChatMessage message) {
		return id != null && input.isEnabled() && message.groupLine != null;
	}

	@Override
	public void reply(ChatMessage message) {
		if (id != null) {
			replyBar.answer(id, message, null);
			input.requestFocusInWindow();
		}
	}

	@Override
	public void react(ChatMessage message, String emoji) {
		final String to = id;
		List<ChatMessage> lines = lines();
		ChatMessage target = same(lines, message);
		final String text = target == null ? null : ChatMessage.react(lines, target, emoji);
		if (text != null) {
			EmojiPicker.used(emoji(), emoji);
			run(() -> groups.send(to, text));
		}
	}

	@Override
	public EmojiPicker.Memory emoji() {
		return owner.emoji();
	}

	/** The request to join as text, for when the PC of who invited us cannot be reached */
	private void ticketDialog(String group) {
		LinkGroups.JoinTicket ticket;
		try {
			ticket = groups.ticket(group);
		} catch (java.io.IOException e) {
			owner.warn(problem(e));
			return;
		}
		final JTextArea text = new JTextArea(ticket.requestText, 5, 40);
		text.setLineWrap(true);
		text.setEditable(false);
		JPanel p = new JPanel(new MigLayout("insets 0, wrap 1", "[grow, fill]"));
		p.add(ChatParts.wrapped(I18n.t("chat.group_ticket"), 400));
		p.add(new JScrollPane(text));
		p.add(ChatParts.button("chat.invite_copy", () -> copyText(text.getText())));
		p.add(ChatParts.wrapped(I18n.fmt("chat.group_ticket_code", "<b>" + ticket.safetyCode + "</b>"), 400), "gaptop 8");
		ChatStyle.cursors(p);
		JOptionPane.showMessageDialog(this, p, I18n.t("chat.group_ticket_show"), JOptionPane.PLAIN_MESSAGE);
	}

	private void detailsDialog() {
		if (id != null) {
			JDialog d = details(id);
			d.setVisible(true);
		}
	}

	/** Who is in, and what few need folded below */
	JDialog details(final String group) {
		final JDialog d = new JDialog(owner, I18n.t("chat.group_details_title"), true);
		JPanel p = new JPanel(new MigLayout("insets 16, wrap 1", "[grow, fill]"));
		JLabel title = new JLabel(groups.title(group));
		title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
		p.add(title);
		p.add(new JLabel(I18n.t("chat.group_members")), "gaptop 8");
		for (GroupNode.MemberInfo m : groups.with(group, n -> n.members())) {
			JLabel line = new JLabel(m.name + (m.me ? " (" + I18n.t("chat.group_you") + ")" : ""), ChatStyle.avatarIcon(m.name, m.name, 26), JLabel.LEFT);
			line.setIconTextGap(10);
			p.add(line);
		}
		final JTextField relay = new JTextField(groups.with(group, n -> n.relay()), 24);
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
				JOptionPane.showMessageDialog(d, ChatParts.problem(ex.getMessage()), I18n.t("chat.group_title"), JOptionPane.WARNING_MESSAGE);
			}
		});
		stop.addActionListener(e -> {
			if (GroupRelayLauncher.stop(dir)) {
				stop.setEnabled(false);
				start.setEnabled(true);
			}
		});
		JPanel extra = new JPanel(new MigLayout("insets 0, wrap 2", "[grow, fill][]"));
		extra.add(ChatParts.wrapped(I18n.t("chat.group_relay_note"), 400), "span 2");
		extra.add(new JLabel(I18n.t("chat.group_relay")), "span 2, gaptop 6");
		extra.add(relay);
		final JLabel wrong = new JLabel();
		wrong.setVisible(false);
		extra.add(ChatParts.button("chat.group_relay_save", () -> run(() -> {
			String problem = null;
			try {
				groups.setRelay(group, relay.getText());
			} catch (java.io.IOException ex) {
				problem = ChatParts.problem(ex.getMessage()); // said here: the line of the chat is behind this window
			}
			final String said = problem;
			SwingUtilities.invokeLater(() -> {
				wrong.setText(said);
				wrong.setVisible(said != null);
				d.pack();
			});
		})));
		extra.add(wrong, "span 2, hidemode 3");
		extra.add(start);
		extra.add(stop);
		p.add(ChatParts.advanced(extra), "gaptop 10");
		JButton delete = ChatParts.button("chat.group_leave_delete", () -> {
			d.dispose();
			owner.deleteSelected();
		});
		p.add(delete, "gaptop 14, split 2");
		p.add(ChatParts.button("chat.close", d::dispose));
		ChatStyle.cursors(p);
		d.setContentPane(p);
		DialogFit.apply(d, owner);
		return d;
	}

	private static String localHost() {
		try {
			return InetAddress.getLocalHost().getHostAddress();
		} catch (java.io.IOException e) {
			return "127.0.0.1";
		}
	}

	private static void copyText(String text) {
		Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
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
	public boolean canDelete(ChatMessage message) {
		return groups != null && message.groupLine != null;
	}

	@Override
	public boolean canDeleteEveryone(ChatMessage message) {
		return message.mine && id != null && Boolean.TRUE.equals(groups.with(id, n -> n.isMember()));
	}

	@Override
	public void delete(ChatMessage message, boolean everyone) {
		final String group = id;
		List<ChatMessage> lines = lines();
		ChatMessage target = same(lines, message);
		// for everybody the others drop it by themselves, and the reactions without their message are not shown
		final List<ChatMessage> behind = everyone || target == null ? Collections.<ChatMessage>emptyList() : LinkQuote.fold(lines, ChatMessage.VIEW).behind(target);
		run(() -> {
			for (ChatMessage r : behind) {
				groups.deleteMessage(group, r.groupLine, false); // they hold its first words
			}
			groups.deleteMessage(group, message.groupLine, everyone);
		});
	}

	@Override
	public void read(ChatMessage message) {
		speech.read(LinkQuote.body(message.text));
	}

	@Override
	public void copy(ChatMessage message) {
		List<ChatMessage> lines = lines();
		copyText(ChatMessage.words(lines, same(lines, message), message));
	}
}
