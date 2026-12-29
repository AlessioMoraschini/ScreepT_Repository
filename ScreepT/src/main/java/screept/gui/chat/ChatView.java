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

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

import screept.crypter.link.LinkFiles;
import various.common.light.i18n.I18n;

/**
 * The conversation as bubbles, one component each, stacked in a panel that always has the width of the window. The text of
 * a bubble is a read only text pane (selectable) holding plain text with the little markup of {@link ChatMarkdown}: nothing
 * a contact sends is ever read as HTML.
 */
final class ChatView extends JPanel implements Scrollable {

	private static final long serialVersionUID = 1L;
	private static final int SIDE = 14;

	/** What the bubbles ask the window to do. */
	interface Actions {
		void openImage(ChatMessage message);

		void save(ChatMessage message);

		void copy(ChatMessage message);

		/** Reads the text aloud (speech plugin) */
		void read(ChatMessage message);

		/** True when the second check, "read", is shown */
		default boolean showsRead() {
			return false;
		}

		/** True when the user may delete this line from this PC. */
		default boolean canDelete(ChatMessage message) {
			return false;
		}

		/** True when the contact can be asked to delete it too (now). */
		default boolean canDeleteEveryone(ChatMessage message) {
			return false;
		}

		default void delete(ChatMessage message, boolean everyone) {
		}
	}

	private final Actions actions;
	private final JScrollPane scroller;
	private final Map<ChatMessage, Bubble> bubbles = new IdentityHashMap<ChatMessage, Bubble>();
	private TypingRow typingRow;
	private long lastDay = -1;
	private Row notice;

	ChatView(Actions actions) {
		super(null);
		this.actions = actions;
		setLayout(new Flow());
		setBackground(ChatStyle.chatBg());
		setOpaque(true);
		scroller = new JScrollPane(this, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		scroller.setBorder(BorderFactory.createEmptyBorder());
		scroller.getVerticalScrollBar().setUnitIncrement(20);
		scroller.getViewport().setBackground(ChatStyle.chatBg());
	}

	JScrollPane scroller() {
		return scroller;
	}

	@Override
	public void updateUI() {
		super.updateUI();
		setBackground(ChatStyle.chatBg());
	}

	// ----------------------------------------------------------------------------------------------- content

	/** Shows a whole conversation, after the notice about the encryption. */
	void show(List<ChatMessage> messages) {
		show(messages, false);
	}

	/** @param keepPlace the same conversation with something changed in it: who is reading further up stays there */
	void show(List<ChatMessage> messages, boolean keepPlace) {
		final JScrollBar bar = scroller.getVerticalScrollBar();
		final int place = bar.getValue();
		boolean reading = keepPlace && place + bar.getVisibleAmount() < bar.getMaximum() - 60;
		removeAll();
		bubbles.clear();
		typingRow = null;
		lastDay = -1;
		// the whole explanation only while there is nothing to read: after that the messages come first
		notice = messages == null || messages.isEmpty() ? new NoticeRow() : new DayRow(I18n.t("chat.notice_title"));
		add(notice);
		if (messages != null) {
			for (ChatMessage m : messages) {
				addMessage(m);
			}
		}
		relayout();
		if (reading) {
			SwingUtilities.invokeLater(() -> {
				scroller.validate();
				bar.setValue(place);
			});
		} else {
			scrollToBottom();
		}
	}

	void clear() {
		removeAll();
		bubbles.clear();
		typingRow = null;
		relayout();
	}

	void append(ChatMessage m) {
		JScrollBar bar = scroller.getVerticalScrollBar();
		boolean follow = m.mine || bar.getValue() + bar.getVisibleAmount() >= bar.getMaximum() - 60;
		boolean hadTyping = typingRow != null;
		if (hadTyping) {
			remove(typingRow);
		}
		addMessage(m);
		if (hadTyping) {
			add(typingRow);
		}
		relayout();
		if (follow) {
			scrollToBottom();
		}
	}

	private void addMessage(ChatMessage m) {
		if (notice instanceof NoticeRow) {
			remove(notice);
			notice = new DayRow(I18n.t("chat.notice_title"));
			add(notice, 0);
		}
		long day = dayOf(m.time);
		if (day != lastDay) {
			lastDay = day;
			add(new DayRow(dayLabel(m.time)));
		}
		Bubble b = new Bubble(m);
		bubbles.put(m, b);
		add(b);
	}

	/** The state of a message changed (progress, picture ready, sent): redraw and measure it again. */
	void changed(ChatMessage m) {
		Bubble b = bubbles.get(m);
		if (b != null) {
			b.refresh();
			relayout();
		}
	}

	void setTyping(boolean on) {
		if (on && typingRow == null && notice != null) {
			typingRow = new TypingRow();
			add(typingRow);
			relayout();
			scrollToBottom();
		} else if (!on && typingRow != null) {
			typingRow.stop();
			remove(typingRow);
			typingRow = null;
			relayout();
		}
	}

	/** The text of the conversation, for tests and for copying. */
	String plainText() {
		StringBuilder sb = new StringBuilder();
		for (Component c : getComponents()) {
			if (c instanceof Bubble) {
				sb.append(((Bubble) c).describe()).append('\n');
			}
		}
		return sb.toString();
	}

	private void relayout() {
		revalidate();
		repaint();
	}

	private void scrollToBottom() {
		SwingUtilities.invokeLater(() -> {
			scroller.validate(); // or the end would be the one of before
			JScrollBar bar = scroller.getVerticalScrollBar();
			bar.setValue(bar.getMaximum());
		});
	}

	private static long dayOf(long time) {
		Calendar c = Calendar.getInstance();
		c.setTimeInMillis(time);
		return c.get(Calendar.YEAR) * 1000L + c.get(Calendar.DAY_OF_YEAR);
	}

	private static String dayLabel(long time) {
		long now = System.currentTimeMillis();
		if (dayOf(time) == dayOf(now)) {
			return I18n.t("chat.today");
		}
		if (dayOf(time) == dayOf(now - 24L * 3600 * 1000)) {
			return I18n.t("chat.yesterday");
		}
		return ChatParts.date(DateFormat.MEDIUM, time);
	}

	// --------------------------------------------------------------------------------------------- scrolling

	@Override
	public Dimension getPreferredScrollableViewportSize() {
		return new Dimension(400, 300);
	}

	@Override
	public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
		return 24;
	}

	@Override
	public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
		return Math.max(40, visibleRect.height - 40);
	}

	@Override
	public boolean getScrollableTracksViewportWidth() {
		return true;
	}

	@Override
	public boolean getScrollableTracksViewportHeight() {
		return false;
	}

	// ------------------------------------------------------------------------------------------------ layout

	private static final class Flow implements LayoutManager {
		@Override
		public void addLayoutComponent(String name, Component comp) {
		}

		@Override
		public void removeLayoutComponent(Component comp) {
		}

		private static int width(Container parent) {
			return parent.getWidth() > 0 ? parent.getWidth() : 640;
		}

		@Override
		public Dimension preferredLayoutSize(Container parent) {
			return new Dimension(200, place(parent, false));
		}

		@Override
		public Dimension minimumLayoutSize(Container parent) {
			return new Dimension(200, 50);
		}

		@Override
		public void layoutContainer(Container parent) {
			place(parent, true);
		}

		private int place(Container parent, boolean apply) {
			int w = width(parent);
			int y = 10;
			boolean previousRight = false;
			boolean first = true;
			for (Component c : parent.getComponents()) {
				if (!(c instanceof Row)) {
					continue;
				}
				Row r = (Row) c;
				Dimension d = r.sizeFor(w);
				y += first ? 0 : (r.right() == previousRight ? 3 : 8);
				int x = r.centered() ? (w - d.width) / 2 : r.right() ? w - d.width - SIDE : SIDE;
				if (apply) {
					r.setBounds(x, y, d.width, d.height);
				}
				y += d.height;
				previousRight = r.right();
				first = false;
			}
			return y + 10;
		}
	}

	/** A line of the conversation: it says how big it wants to be for a given width of the window. */
	abstract static class Row extends JComponent {
		private static final long serialVersionUID = 1L;

		abstract Dimension sizeFor(int viewWidth);

		boolean right() {
			return false;
		}

		boolean centered() {
			return false;
		}
	}

	// ------------------------------------------------------------------------------------------------- text

	/** Selectable, read only text that knows how high it needs to be at a given width. */
	static final class TextBox extends JTextPane {
		private static final long serialVersionUID = 1L;

		TextBox() {
			setEditable(false);
			setOpaque(false);
			setBorder(BorderFactory.createEmptyBorder());
			setFont(ChatStyle.body());
			setForeground(ChatStyle.text());
			setCaretColor(ChatStyle.text());
			setSelectionColor(ChatStyle.mix(ChatStyle.accent(), Color.BLACK, 0.15));
			setSelectedTextColor(Color.WHITE);
		}

		void setMarkdown(String text) {
			StyledDocument doc = getStyledDocument();
			try {
				doc.remove(0, doc.getLength());
				SimpleAttributeSet base = new SimpleAttributeSet();
				StyleConstants.setForeground(base, ChatStyle.text());
				StyleConstants.setFontFamily(base, getFont().getFamily());
				StyleConstants.setFontSize(base, getFont().getSize());
				ChatMarkdown.append(doc, text, base);
			} catch (BadLocationException e) {
				setText(text);
			}
			setCaretPosition(0);
		}

		/** Paragraphs without markup; the first one bold and centred. */
		void setNotice(String title, List<String> lines) {
			StyledDocument doc = getStyledDocument();
			try {
				doc.remove(0, doc.getLength());
				SimpleAttributeSet head = new SimpleAttributeSet();
				StyleConstants.setBold(head, true);
				StyleConstants.setForeground(head, ChatStyle.text());
				StyleConstants.setAlignment(head, StyleConstants.ALIGN_CENTER);
				doc.insertString(0, title + "\n", head);
				doc.setParagraphAttributes(0, 1, head, false);
				SimpleAttributeSet body = new SimpleAttributeSet();
				StyleConstants.setForeground(body, ChatStyle.muted());
				StyleConstants.setAlignment(body, StyleConstants.ALIGN_LEFT);
				StyleConstants.setSpaceAbove(body, 5f);
				for (String line : lines) {
					int at = doc.getLength();
					doc.insertString(at, "\u2022  " + line + "\n", body);
					doc.setParagraphAttributes(at, 1, body, true);
				}
			} catch (BadLocationException e) {
				setText(title);
			}
			setCaretPosition(0);
		}

		/** The size the text takes when it may be up to {@code maxWidth} wide: as wide as it needs, wrapping beyond that. */
		Dimension measure(int maxWidth) {
			setSize(maxWidth, Short.MAX_VALUE);
			int natural = getPreferredSize().width;
			int w = Math.max(1, Math.min(natural, maxWidth));
			setSize(w, Short.MAX_VALUE);
			return new Dimension(w, getPreferredSize().height);
		}
	}

	// ----------------------------------------------------------------------------------------------- notice

	private static final class NoticeRow extends Row {
		private static final long serialVersionUID = 1L;
		private final TextBox box = new TextBox();

		NoticeRow() {
			List<String> lines = new ArrayList<String>();
			for (int i = 1; i <= 5; i++) {
				lines.add(I18n.t("chat.notice_" + i));
			}
			box.setFont(ChatStyle.body().deriveFont(ChatStyle.body().getSize2D() - 1f));
			box.setNotice(I18n.t("chat.notice_title"), lines);
			add(box);
		}

		@Override
		Dimension sizeFor(int viewWidth) {
			int w = Math.max(240, Math.min(560, viewWidth - 2 * SIDE - 10));
			Dimension t = box.measure(w - 36);
			return new Dimension(w, t.height + 62);
		}

		@Override
		boolean centered() {
			return true;
		}

		@Override
		public void doLayout() {
			box.setBounds(18, 50, getWidth() - 36, getHeight() - 62);
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			ChatStyle.quality(g2);
			Shape card = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, 10, 10);
			g2.setColor(ChatStyle.mix(ChatStyle.chatBg(), ChatStyle.text(), 0.06));
			g2.fill(card);
			g2.setColor(ChatStyle.line());
			g2.draw(card);
			int d = 34;
			g2.setColor(ChatStyle.mix(ChatStyle.chatBg(), ChatStyle.accent(), 0.8));
			g2.fill(new RoundRectangle2D.Double((getWidth() - d) / 2.0, 12, d, d, 11, 11));
			ChatStyle.glyph(g2, ChatStyle.Glyph.LOCK, (getWidth() - d) / 2.0 + 7, 19, d - 14, Color.WHITE);
			g2.dispose();
		}
	}

	private static final class DayRow extends Row {
		private static final long serialVersionUID = 1L;
		private final String label;

		DayRow(String label) {
			this.label = label;
		}

		@Override
		Dimension sizeFor(int viewWidth) {
			FontMetrics fm = getFontMetrics(ChatStyle.small());
			return new Dimension(fm.stringWidth(label) + 24, 24);
		}

		@Override
		boolean centered() {
			return true;
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			ChatStyle.quality(g2);
			g2.setColor(ChatStyle.mix(ChatStyle.chatBg(), ChatStyle.text(), 0.10));
			g2.fill(new RoundRectangle2D.Double(0, 2, getWidth(), getHeight() - 4, getHeight() - 4, getHeight() - 4));
			g2.setColor(ChatStyle.muted());
			g2.setFont(ChatStyle.small());
			FontMetrics fm = g2.getFontMetrics();
			g2.drawString(label, (getWidth() - fm.stringWidth(label)) / 2, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
			g2.dispose();
		}
	}

	/** Three dots that rise in turn, in the place of the next message of the contact. */
	private static final class TypingRow extends Row {
		private static final long serialVersionUID = 1L;
		private int phase;
		private final Timer timer = new Timer(320, e -> {
			phase = (phase + 1) % 4;
			repaint();
		});

		TypingRow() {
			timer.start();
		}

		void stop() {
			timer.stop();
		}

		@Override
		public void removeNotify() {
			timer.stop();
			super.removeNotify();
		}

		@Override
		Dimension sizeFor(int viewWidth) {
			return new Dimension(56, 32);
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			ChatStyle.quality(g2);
			g2.setColor(ChatStyle.bubbleIn());
			g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 9, 9));
			g2.fillRect(0, getHeight() - 8, 8, 8);
			for (int i = 0; i < 3; i++) {
				boolean up = phase == i + 1;
				g2.setColor(up ? ChatStyle.text() : ChatStyle.muted());
				g2.fill(new Ellipse2D.Double(15 + i * 11, getHeight() / 2.0 - 3 - (up ? 2 : 0), 6, 6));
			}
			g2.dispose();
		}
	}

	// ------------------------------------------------------------------------------------------------ bubble

	private final class Bubble extends Row {
		private static final long serialVersionUID = 1L;
		private static final int PAD_X = 12;
		private static final int PAD_TOP = 7;
		private static final int FOOTER = 17;
		private static final int CARD_H = 46;
		private final Color WAITING = new Color(0xd9, 0x8a, 0x00);
		private final ChatMessage m;
		private TextBox box;
		private final SimpleDateFormat clock = new SimpleDateFormat("HH:mm");

		Bubble(ChatMessage m) {
			this.m = m;
			if (!m.isFile()) {
				box = new TextBox();
				box.setMarkdown(m.text);
				add(box);
			}
			MouseAdapter mouse = new MouseAdapter() {
				@Override
				public void mouseClicked(MouseEvent e) {
					if (SwingUtilities.isLeftMouseButton(e) && !m.transferring && m.data != null) {
						if (m.thumb != null) {
							actions.openImage(m);
						} else if (m.isFile()) {
							actions.save(m);
						}
					}
				}

				@Override
				public void mousePressed(MouseEvent e) {
					popup(e);
				}

				@Override
				public void mouseReleased(MouseEvent e) {
					popup(e);
				}

				@Override
				public void mouseMoved(MouseEvent e) {
					boolean active = m.isFile() && !m.transferring && m.data != null;
					setCursor(Cursor.getPredefinedCursor(active ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
				}
			};
			addMouseListener(mouse);
			addMouseMotionListener(mouse);
			if (box != null) {
				box.addMouseListener(new MouseAdapter() {
					@Override
					public void mousePressed(MouseEvent e) {
						popup(e);
					}

					@Override
					public void mouseReleased(MouseEvent e) {
						popup(e);
					}
				});
			}
		}

		private void popup(MouseEvent e) {
			if (!e.isPopupTrigger()) {
				return;
			}
			JPopupMenu menu = new JPopupMenu();
			if (!m.isFile()) {
				menu.add(item(I18n.t("chat.menu_copy"), () -> actions.copy(m)));
				if (screept.gui.speech.SpeechBar.isAvailable()) {
					menu.add(item(I18n.t("toolbar.speak"), () -> actions.read(m)));
				}
			} else if (m.data != null && !m.transferring) {
				if (m.thumb != null) {
					menu.add(item(I18n.t("chat.menu_view"), () -> actions.openImage(m)));
					menu.add(item(I18n.t("chat.menu_save_image"), () -> actions.save(m)));
					menu.add(item(I18n.t("chat.menu_copy_image"), () -> actions.copy(m)));
				} else {
					menu.add(item(I18n.t("chat.menu_save_file"), () -> actions.save(m)));
				}
			}
			if (!m.transferring && actions.canDelete(m)) {
				if (menu.getComponentCount() > 0) {
					menu.addSeparator();
				}
				menu.add(item(I18n.t("chat.menu_delete_me"), () -> actions.delete(m, false)));
				if (m.mine && m.error == null) {
					JMenuItem all = item(I18n.t("chat.menu_delete_all"), () -> actions.delete(m, true));
					if (!actions.canDeleteEveryone(m)) {
						all.setEnabled(false);
						all.setToolTipText(I18n.t("chat.delete_all_offline"));
					}
					menu.add(all);
				}
			}
			if (menu.getComponentCount() > 0) {
				menu.show(e.getComponent(), e.getX(), e.getY());
			}
		}

		private JMenuItem item(String text, Runnable r) {
			JMenuItem i = new JMenuItem(text);
			i.addActionListener(e -> r.run());
			return i;
		}

		String describe() {
			return (m.mine ? "> " : "< ") + clock.format(new Date(m.time)) + " " + (m.isFile() ? "[" + m.fileName + "]" : box.getText());
		}

		void refresh() {
			repaint();
		}

		@Override
		boolean right() {
			return m.mine;
		}

		private int metaWidth() {
			FontMetrics fm = getFontMetrics(ChatStyle.small());
			int waiting = m.mine && (m.queued || m.atServer) ? fm.stringWidth(I18n.t(m.queued ? "chat.msg_waiting" : "chat.msg_at_server")) + 28 : 0;
			return fm.stringWidth("00:00") + (m.mine ? 26 : 0) + waiting;
		}

		@Override
		Dimension sizeFor(int viewWidth) {
			int maxW = Math.max(220, Math.min(560, (int) (viewWidth * 0.74)));
			if (box != null) {
				Dimension t = box.measure(maxW - 2 * PAD_X);
				return new Dimension(Math.max(t.width, metaWidth()) + 2 * PAD_X, t.height + PAD_TOP + FOOTER);
			}
			if (m.thumb != null) {
				return new Dimension(m.thumb.getWidth() + 8, m.thumb.getHeight() + 8 + FOOTER - 3);
			}
			return new Dimension(Math.min(maxW, 290), CARD_H + PAD_TOP + FOOTER);
		}

		@Override
		public void doLayout() {
			if (box != null) {
				box.setBounds(PAD_X, PAD_TOP, getWidth() - 2 * PAD_X, getHeight() - PAD_TOP - FOOTER);
			}
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			ChatStyle.quality(g2);
			int w = getWidth();
			int h = getHeight();
			Shape card = new RoundRectangle2D.Double(0, 0, w, h, 9, 9);
			// a message that has not left yet (the contact is offline) looks different: faded, with an orange stripe and a label
			final boolean waiting = m.mine && m.queued;
			if (waiting) {
				g2.setComposite(AlphaComposite.SrcOver.derive(0.6f));
			}
			g2.setColor(m.mine ? ChatStyle.bubbleOut() : ChatStyle.bubbleIn());
			g2.fill(card);
			// a flat card with a thin edge and a stripe on the side of whoever wrote it: no tails, nothing round like a speech balloon
			Shape oldClip = g2.getClip();
			g2.clip(card);
			g2.setColor(waiting ? WAITING : m.mine ? ChatStyle.accent() : ChatStyle.mix(ChatStyle.bubbleIn(), ChatStyle.text(), 0.30));
			g2.fillRect(m.mine ? w - 3 : 0, 0, 3, h);
			g2.setClip(oldClip);
			g2.setColor(ChatStyle.mix(m.mine ? ChatStyle.bubbleOut() : ChatStyle.bubbleIn(), ChatStyle.text(), 0.10));
			g2.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, 9, 9));
			if (m.isFile()) {
				if (m.thumb != null) {
					paintImage(g2, w, h);
				} else {
					paintCard(g2, w);
				}
			}
			g2.setComposite(AlphaComposite.SrcOver);
			paintMeta(g2, w, h, m.thumb != null);
			g2.dispose();
		}

		private void paintImage(Graphics2D g2, int w, int h) {
			int iw = m.thumb.getWidth();
			int ih = m.thumb.getHeight();
			Shape clip = new RoundRectangle2D.Double(4, 4, iw, ih, 14, 14);
			Shape old = g2.getClip();
			g2.clip(clip);
			g2.drawImage(m.thumb, 4, 4, null);
			if (m.transferring) {
				g2.setColor(new Color(0, 0, 0, 120));
				g2.fillRect(4, 4, iw, ih);
				ring(g2, 4 + iw / 2.0 - 20, 4 + ih / 2.0 - 20, 40);
			}
			g2.setClip(old);
		}

		private void ring(Graphics2D g2, double x, double y, double d) {
			g2.setColor(new Color(255, 255, 255, 70));
			g2.setStroke(new java.awt.BasicStroke(3f));
			g2.draw(new Ellipse2D.Double(x + 2, y + 2, d - 4, d - 4));
			double frac = m.total <= 0 ? 0 : Math.min(1.0, (double) m.done / m.total);
			g2.setColor(Color.WHITE);
			g2.draw(new Arc2D.Double(x + 2, y + 2, d - 4, d - 4, 90, -360 * frac, Arc2D.OPEN));
			g2.setStroke(new java.awt.BasicStroke(1f));
		}

		private void paintCard(Graphics2D g2, int w) {
			int d = CARD_H - 4;
			int x = PAD_X - 2;
			int y = PAD_TOP;
			boolean failed = m.error != null;
			g2.setColor(failed ? new Color(0xc94842) : ChatStyle.accent());
			g2.fill(new Ellipse2D.Double(x, y, d, d));
			ChatStyle.glyph(g2, failed ? ChatStyle.Glyph.CLOSE : ChatStyle.Glyph.FILE, x + 10, y + 9, d - 20, Color.WHITE);
			if (m.transferring) {
				g2.setColor(new Color(0, 0, 0, 90));
				g2.fill(new Ellipse2D.Double(x, y, d, d));
				ring(g2, x, y, d);
			}
			int tx = x + d + 10;
			int tw = w - tx - PAD_X;
			g2.setFont(ChatStyle.body().deriveFont(Font.BOLD));
			g2.setColor(ChatStyle.text());
			FontMetrics fm = g2.getFontMetrics();
			g2.drawString(ellipsize(m.fileName, fm, tw), tx, y + 16);
			g2.setFont(ChatStyle.small());
			g2.setColor(failed ? new Color(0xe5857f) : ChatStyle.muted());
			g2.drawString(ellipsize(status(), g2.getFontMetrics(), tw), tx, y + 34);
		}

		private String status() {
			if (m.error != null) {
				return errorText(m.error);
			}
			if (m.transferring) {
				long pct = m.total <= 0 ? 0 : 100L * m.done / m.total;
				return I18n.fmt(m.mine ? "chat.file_sending" : "chat.file_receiving", pct) + "  " + ChatStyle.size(m.total);
			}
			return ChatStyle.size(m.data == null ? m.total : m.data.length) + (m.data == null ? "  " + I18n.t("chat.file_missing") : "");
		}

		private String ellipsize(String s, FontMetrics fm, int width) {
			if (fm.stringWidth(s) <= width) {
				return s;
			}
			String cut = s;
			while (cut.length() > 1 && fm.stringWidth(cut + "...") > width) {
				cut = cut.substring(0, cut.length() - 1);
			}
			return cut + "...";
		}

		private void paintMeta(Graphics2D g2, int w, int h, boolean onImage) {
			g2.setFont(ChatStyle.small());
			FontMetrics fm = g2.getFontMetrics();
			String time = clock.format(new Date(m.time));
			int right = w - 10 - (m.mine ? 22 : 0);
			int baseline = h - 6;
			if (onImage) {
				int tw = fm.stringWidth(time) + (m.mine ? 22 : 0) + 12;
				g2.setColor(new Color(0, 0, 0, 120));
				g2.fill(new RoundRectangle2D.Double(w - tw - 8, h - FOOTER - 1, tw, 16, 16, 16));
			}
			g2.setColor(onImage ? Color.WHITE : ChatStyle.mix(ChatStyle.text(), m.mine ? ChatStyle.bubbleOut() : ChatStyle.bubbleIn(), 0.45));
			g2.drawString(time, right - fm.stringWidth(time), baseline);
			if (m.mine && m.queued && m.error == null) {
				// said in words, not only with the little clock: it is waiting on this PC until the contact is online
				String label = I18n.t("chat.msg_waiting");
				g2.setColor(onImage ? Color.WHITE : WAITING);
				g2.drawString(label, 10 + 14, baseline);
				ChatStyle.glyph(g2, ChatStyle.Glyph.CLOCK, 10, baseline - 10, 11, onImage ? Color.WHITE : WAITING);
			} else if (m.mine && m.atServer) {
				g2.setColor(ChatStyle.mix(ChatStyle.text(), ChatStyle.bubbleOut(), 0.30));
				g2.drawString(I18n.t("chat.msg_at_server"), 10, baseline);
			}
			// one check: it is on their device; two: they read it. Nothing in the groups, where nobody says what arrived to whom
			if (m.mine && m.error == null && !m.transferring && m.groupLine == null) {
				boolean read = m.read && !m.queued && actions.showsRead();
				if (read || !m.atServer) {
					Color color = onImage ? Color.WHITE : read ? ChatStyle.accent() : ChatStyle.mix(ChatStyle.text(), ChatStyle.bubbleOut(), 0.30);
					ChatStyle.glyph(g2, m.queued ? ChatStyle.Glyph.CLOCK : ChatStyle.Glyph.CHECK, w - 22, baseline - 10, 11, color);
					if (read) {
						ChatStyle.glyph(g2, ChatStyle.Glyph.CHECK, w - 27, baseline - 10, 11, color);
					}
				}
			}
		}
	}

	/** The sentence for an {@code LinkFiles.ERR_*} code; anything else is shown as it is. */
	static String errorText(String code) {
		if (LinkFiles.ERR_TOO_BIG.equals(code) || LinkFiles.ERR_BUSY.equals(code) || LinkFiles.ERR_DAMAGED.equals(code)
				|| LinkFiles.ERR_INTERRUPTED.equals(code) || LinkFiles.ERR_OFFLINE.equals(code) || LinkFiles.ERR_OLD_PEER.equals(code)) {
			return I18n.t("chat.file_err_" + code);
		}
		return ChatParts.problem(code);
	}

}
