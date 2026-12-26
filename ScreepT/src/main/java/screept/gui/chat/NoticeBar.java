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
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;

import gui.commons.frameutils.frame.arch.ToolStyle;

/**
 * The line at the bottom of the chat: what just happened. Plain information stays quiet (muted text, no box); a success, a warning
 * or an error is a coloured band that goes away by itself (errors after a longer time) or with its cross. Colours come from the
 * theme: the colour of the level mixed into the background, the text in the theme's own foreground, so it reads in every look.
 */
final class NoticeBar extends JPanel {

	private static final long serialVersionUID = 1L;

	enum Level {
		INFO, OK, WARN, ERROR
	}

	private final JLabel label = ChatParts.plain(new JLabel(" "));
	private final JButton close = new JButton();
	private final Timer hide = new Timer(8000, e -> clear());
	private Level level = Level.INFO;
	private String text = "";

	NoticeBar() {
		super(new BorderLayout(8, 0));
		setOpaque(false);
		hide.setRepeats(false);
		label.setFont(ChatStyle.body().deriveFont(Font.PLAIN, Math.max(12f, ChatStyle.body().getSize2D() - 1f)));
		close.setIcon(ChatStyle.icon(ChatStyle.Glyph.CLOSE, 14, ChatStyle.muted()));
		close.setContentAreaFilled(false);
		close.setBorderPainted(false);
		close.setFocusable(false);
		close.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		close.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
		close.addActionListener(e -> clear());
		add(label, BorderLayout.CENTER);
		add(close, BorderLayout.EAST);
		clear();
	}

	String getText() {
		return text;
	}

	/** Quiet information, kept until something replaces it */
	void setText(String message) {
		show(Level.INFO, message);
	}

	void ok(String message) {
		show(Level.OK, message);
	}

	void warn(String message) {
		show(Level.WARN, message);
	}

	void error(String message) {
		show(Level.ERROR, message);
	}

	void clear() {
		hide.stop();
		text = "";
		level = Level.INFO;
		label.setText(" ");
		close.setVisible(false);
		setVisible(false);
		revalidate();
		repaint();
	}

	private void show(Level newLevel, String message) {
		String shown = message == null ? "" : message.trim();
		if (shown.isEmpty()) {
			clear();
			return;
		}
		level = newLevel;
		text = shown;
		label.setText(shown);
		label.setToolTipText(shown.length() > 80 ? "<html><body style='width:420px'>" + shown.replace("&", "&amp;").replace("<", "&lt;") + "</body></html>" : null);
		label.setForeground(newLevel == Level.INFO ? ChatStyle.muted() : ChatStyle.text());
		boolean boxed = newLevel != Level.INFO;
		close.setVisible(boxed);
		setBorder(boxed ? BorderFactory.createEmptyBorder(8, 38, 8, 8) : BorderFactory.createEmptyBorder(3, 12, 3, 8));
		hide.stop();
		if (boxed) {
			hide.setInitialDelay(newLevel == Level.ERROR ? 15000 : newLevel == Level.WARN ? 10000 : 5000);
			hide.start();
		}
		setVisible(true);
		revalidate();
		repaint();
	}

	/** The colour of the level; the theme's own red, amber and green are used by the tools too */
	static Color colorOf(Level l) {
		switch (l) {
		case ERROR:
			return ToolStyle.RED;
		case WARN:
			return ToolStyle.ORANGE;
		case OK:
			return ToolStyle.GREEN;
		default:
			return ChatStyle.accent();
		}
	}

	@Override
	public Dimension getMaximumSize() {
		return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
	}

	@Override
	protected void paintComponent(Graphics g) {
		if (level != Level.INFO && isVisible()) {
			Graphics2D g2 = (Graphics2D) g.create();
			ChatStyle.quality(g2);
			Color c = colorOf(level);
			Color bg = ChatStyle.panel();
			int w = getWidth();
			int h = getHeight();
			Color fill = ChatStyle.mix(bg, c, ChatStyle.dark() ? 0.30 : 0.16);
			RoundRectangle2D box = new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, 10, 10);
			g2.setColor(fill);
			g2.fill(box);
			g2.setColor(ChatStyle.mix(fill, c, 0.55));
			g2.draw(box);
			g2.setClip(box);
			g2.setColor(c);
			g2.fillRect(0, 0, 5, h);
			g2.setClip(null);
			int d = 18;
			double y = (h - d) / 2.0;
			g2.setColor(c);
			g2.fill(new Ellipse2D.Double(14, y, d, d));
			g2.setColor(Color.WHITE);
			if (level == Level.OK) {
				ChatStyle.glyph(g2, ChatStyle.Glyph.CHECK, 14 + 3, y + 3, d - 6, Color.WHITE);
			} else {
				g2.setFont(ChatStyle.body().deriveFont(Font.BOLD, 13f));
				FontMetrics fm = g2.getFontMetrics();
				g2.drawString("!", 14 + (d - fm.stringWidth("!")) / 2, (int) (y + (d - fm.getHeight()) / 2.0 + fm.getAscent()));
			}
			g2.dispose();
		}
		super.paintComponent(g);
	}
}
