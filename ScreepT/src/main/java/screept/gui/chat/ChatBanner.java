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

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.RoundRectangle2D;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTextArea;

/** Something the user should read or answer, said in the window itself with the buttons to act on it (no pop-up that gets lost). */
final class ChatBanner extends JPanel {

	private static final long serialVersionUID = 1L;
	private static final int PAD = 10;
	private static final int STRIPE = 5;

	private final NoticeBar.Level level;
	private final JTextArea text;
	private final JPanel buttons = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 8, 0));

	ChatBanner(NoticeBar.Level level, String message) {
		super(null);
		this.level = level;
		setOpaque(false);
		text = new JTextArea(message);
		text.setLineWrap(true);
		text.setWrapStyleWord(true);
		text.setEditable(false);
		text.setFocusable(false);
		text.setOpaque(false);
		text.setBorder(BorderFactory.createEmptyBorder());
		text.setFont(ChatStyle.body().deriveFont(Math.max(12f, ChatStyle.body().getSize2D() - 1f)));
		text.setForeground(ChatStyle.text());
		buttons.setOpaque(false);
		add(text);
		add(buttons);
	}

	ChatBanner action(String label, Runnable what) {
		JButton b = new JButton(label);
		b.addActionListener(e -> what.run());
		buttons.add(b);
		ChatStyle.cursors(b);
		return this;
	}

	/** The text and the names of the buttons */
	String plainText() {
		StringBuilder sb = new StringBuilder(message());
		for (Component c : buttons.getComponents()) {
			sb.append('|').append(((JButton) c).getText());
		}
		return sb.toString();
	}

	String message() {
		return text.getText();
	}

	/** Places the parts for this width; returns the height needed */
	private int place(int width) {
		int inner = Math.max(80, width - 2 * PAD - STRIPE - 6);
		text.setSize(inner, Short.MAX_VALUE);
		int h = text.getPreferredSize().height;
		text.setBounds(PAD + STRIPE, PAD, inner, h);
		int y = PAD + h;
		if (buttons.getComponentCount() > 0) {
			// FlowLayout does not tell its height when it wraps: worked out from the widths
			int rows = 1;
			int x = 8;
			int row = 0;
			for (Component c : buttons.getComponents()) {
				Dimension d = c.getPreferredSize();
				row = Math.max(row, d.height);
				if (x > 8 && x + d.width > inner) {
					rows++;
					x = 8;
				}
				x += d.width + 8;
			}
			buttons.setBounds(PAD + STRIPE - 8, y + 8, inner + 8, rows * row);
			y += 8 + rows * row;
		}
		return y + PAD;
	}

	@Override
	public void doLayout() {
		place(getWidth());
	}

	@Override
	protected void paintComponent(Graphics g) {
		Graphics2D g2 = (Graphics2D) g.create();
		ChatStyle.quality(g2);
		java.awt.Color c = NoticeBar.colorOf(level);
		RoundRectangle2D box = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, 10, 10);
		java.awt.Color fill = ChatStyle.mix(ChatStyle.panel(), c, ChatStyle.dark() ? 0.22 : 0.12);
		g2.setColor(fill);
		g2.fill(box);
		g2.setColor(ChatStyle.mix(fill, c, 0.5));
		g2.draw(box);
		g2.setClip(box);
		g2.setColor(c);
		g2.fillRect(0, 0, STRIPE, getHeight());
		g2.dispose();
		super.paintComponent(g);
	}

	/** Banners one under the other, each as high as its text needs at the current width; no space when there is none */
	static final class Stack extends JPanel implements LayoutManager {
		private static final long serialVersionUID = 1L;
		private static final int GAP = 6;

		Stack() {
			super(null);
			setLayout(this);
			setOpaque(false);
			addComponentListener(new ComponentAdapter() {
				private int last = -1;

				@Override
				public void componentResized(ComponentEvent e) {
					if (getWidth() != last) {
						last = getWidth();
						revalidate(); // another width, another height
					}
				}
			});
		}

		void show(java.util.List<ChatBanner> banners) {
			removeAll();
			for (ChatBanner b : banners) {
				add(b);
			}
			revalidate();
			repaint();
		}

		String plainText() {
			StringBuilder sb = new StringBuilder();
			for (Component c : getComponents()) {
				sb.append(((ChatBanner) c).message()).append('\n');
			}
			return sb.toString();
		}

		private int place(Container parent, boolean apply) {
			int width = parent.getWidth() > 0 ? parent.getWidth() : 640;
			int y = 0;
			for (Component c : parent.getComponents()) {
				int h = ((ChatBanner) c).place(width - 2 * GAP);
				if (apply) {
					c.setBounds(GAP, y + GAP, width - 2 * GAP, h);
				}
				y += GAP + h;
			}
			return y == 0 ? 0 : y + GAP;
		}

		@Override
		public void addLayoutComponent(String name, Component comp) {
		}

		@Override
		public void removeLayoutComponent(Component comp) {
		}

		@Override
		public Dimension preferredLayoutSize(Container parent) {
			return new Dimension(200, place(parent, false));
		}

		@Override
		public Dimension minimumLayoutSize(Container parent) {
			return new Dimension(100, 0);
		}

		@Override
		public void layoutContainer(Container parent) {
			place(parent, true);
		}
	}
}
