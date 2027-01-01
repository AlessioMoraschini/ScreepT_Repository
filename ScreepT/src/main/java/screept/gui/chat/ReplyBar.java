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
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;

import screept.crypter.link.LinkQuote;
import various.common.light.i18n.I18n;

/** Over the line to write in: the message one is answering to, until it is sent or the cross (or Esc) is pressed. */
final class ReplyBar extends JPanel {

	private static final long serialVersionUID = 1L;
	private final Quote quote = new Quote();
	private ChatMessage target;
	private String chat;
	/** The answers left half way in the other conversations, as their drafts: {target, who, words} */
	private final java.util.Map<String, Object[]> others = new java.util.HashMap<String, Object[]>();

	ReplyBar(JTextArea input) {
		super(new BorderLayout(6, 0));
		setBackground(ChatStyle.chatBg());
		setBorder(BorderFactory.createEmptyBorder(6, 16, 0, 12));
		JButton close = new JButton();
		ChatParts.flat(close, ChatStyle.Glyph.CLOSE, 14, ChatStyle.muted(), I18n.t("chat.reply_cancel"));
		close.addActionListener(e -> clear());
		add(quote, BorderLayout.CENTER);
		add(close, BorderLayout.EAST);
		input.registerKeyboardAction(e -> clear(), KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_FOCUSED);
		setVisible(false);
	}

	/** This bar, and under it the line to write in */
	JPanel over(JPanel composer) {
		JPanel both = new JPanel(new BorderLayout());
		both.add(this, BorderLayout.NORTH);
		both.add(composer, BorderLayout.CENTER);
		return both;
	}

	/** @param chat the conversation it belongs to: elsewhere it is not an answer */
	void answer(String chat, ChatMessage target, String contact) {
		show(chat, target, nameOf(target, contact), target.isFile() ? target.preview() : LinkQuote.body(target.text).replace('\n', ' '));
	}

	private void show(String chat, ChatMessage target, String who, String words) {
		this.chat = chat;
		this.target = target;
		quote.who = who;
		quote.words = words;
		setVisible(true);
		revalidate();
		repaint();
	}

	void clear() {
		target = null;
		setVisible(false);
	}

	/** Another conversation is on the screen */
	void shown(String now) {
		if (target != null && !chat.equals(now)) {
			others.put(chat, new Object[] { target, quote.who, quote.words });
			clear();
		}
		Object[] before = now == null ? null : others.remove(now);
		if (before != null) {
			show(now, (ChatMessage) before[0], (String) before[1], (String) before[2]);
		}
	}

	/** The conversation is gone */
	void forget(String gone) {
		others.remove(gone);
		if (gone.equals(chat)) {
			clear();
		}
	}

	/** The message to answer to in this conversation, or null */
	ChatMessage target(String now) {
		return target != null && chat.equals(now) ? target : null;
	}

	/** Who wrote a message; {@code contact} is the other one in a chat between two */
	static String nameOf(ChatMessage m, String contact) {
		return m == null || !m.mine && m.author == null && contact == null ? I18n.t("chat.quote") : m.mine ? I18n.t("chat.me") : m.author != null ? m.author : contact;
	}

	private static final class Quote extends JComponent {
		private static final long serialVersionUID = 1L;
		private String who = "";
		private String words = "";

		Quote() {
			setPreferredSize(new Dimension(100, ChatView.QUOTE));
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			ChatStyle.quality(g2);
			ChatView.paintQuote(g2, this, who, words, 0, 0, getWidth(), ChatStyle.chatBg());
			g2.dispose();
		}
	}
}
