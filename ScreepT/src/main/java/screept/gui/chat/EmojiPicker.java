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
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import various.common.light.i18n.I18n;

/**
 * All the emoji this PC can draw, by kind, with a search by name, the last ones used and the colours of the skin. It is a small
 * window and not a menu, because one writes in it; it goes away when one clicks elsewhere.
 */
final class EmojiPicker extends JPanel {

	private static final long serialVersionUID = 1L;
	private static final String LIST = "/screept/chat-emoji.txt";
	private static final String[] KINDS = { "faces", "people", "nature", "food", "travel", "play", "objects", "symbols", "flags" };
	private static final String HAND = "\u270B";
	/** Proposed at once under a message, until the user has his own */
	private static final List<String> FIRST = Arrays.asList("\uD83D\uDC4D", "\u2764\uFE0F", "\uD83D\uDE02", "\uD83D\uDE2E", "\uD83D\uDE22", "\uD83D\uDE4F");
	private static final int MAX_LAST = 24;

	/** Where the last ones used and the colour of the skin are kept */
	interface Memory {
		String get(String name);

		void set(String name, String value);
	}

	private static final class One {
		final String text;
		final boolean tones;
		final String words;

		One(String text, boolean tones, String words) {
			this.text = text;
			this.tones = tones;
			this.words = words;
		}

		String with(int tone) {
			if (!tones || tone == 0) {
				return text;
			}
			int first = Character.charCount(text.codePointAt(0));
			String rest = text.substring(first);
			return text.substring(0, first) + new String(Character.toChars(0x1F3FA + tone)) + (rest.startsWith("\uFE0F") ? rest.substring(1) : rest);
		}
	}

	private static List<List<One>> catalogue;

	private final Memory memory;
	private final Consumer<String> chosen;
	private final JTextField search = new JTextField();
	private final Grid grid = new Grid();
	private final JScrollPane scroll = new JScrollPane(grid, JScrollPane.VERTICAL_SCROLLBAR_ALWAYS, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
	private final JPanel tones = new JPanel(new GridLayout(1, 0));
	private int tone;

	EmojiPicker(Memory memory, Consumer<String> chosen) {
		super(new BorderLayout(0, 6));
		this.memory = memory;
		this.chosen = chosen;
		String t = memory.get("tone");
		tone = t.matches("[1-5]") ? Integer.parseInt(t) : 0;
		setBackground(ChatStyle.panel());
		setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(ChatStyle.line()), BorderFactory.createEmptyBorder(8, 8, 6, 8)));
		search.putClientProperty("JTextField.placeholderText", I18n.t("chat.emoji_search"));
		search.setToolTipText(I18n.t("chat.emoji_search"));
		search.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				fill();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				fill();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				fill();
			}
		});
		search.addActionListener(e -> grid.chooseFirst());
		JPanel kinds = new JPanel(new GridLayout(1, 0));
		kinds.setOpaque(false);
		List<List<One>> all = catalogue();
		for (int i = 0; i < all.size(); i++) {
			if (!all.get(i).isEmpty()) {
				final String title = I18n.t("chat.emoji_" + KINDS[i]);
				JButton b = button(all.get(i).get(0).text, 20, title);
				b.addActionListener(e -> {
					search.setText("");
					grid.goTo(title);
				});
				kinds.add(b);
			}
		}
		JPanel top = new JPanel(new BorderLayout(0, 4));
		top.setOpaque(false);
		top.add(search, BorderLayout.NORTH);
		top.add(kinds, BorderLayout.CENTER);
		add(top, BorderLayout.NORTH);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getViewport().setBackground(ChatStyle.panel());
		scroll.getVerticalScrollBar().setUnitIncrement(Grid.CELL);
		scroll.setPreferredSize(new Dimension(Grid.COLUMNS * Grid.CELL + 20, 300));
		add(scroll, BorderLayout.CENTER);
		if (EmojiFont.inColour()) {
			tones.setOpaque(false);
			for (int i = 0; i <= 5; i++) {
				final int which = i;
				JButton b = button(new One(HAND, true, "").with(i), 18, I18n.t("chat.emoji_tone"));
				b.addActionListener(e -> {
					tone = which;
					memory.set("tone", String.valueOf(which));
					showTone();
					fill();
				});
				tones.add(b);
			}
			showTone();
			add(tones, BorderLayout.SOUTH);
		}
		fill();
	}

	private void showTone() {
		for (int i = 0; i < tones.getComponentCount(); i++) {
			((JButton) tones.getComponent(i)).setContentAreaFilled(i == tone);
		}
	}

	/** Opens it over a button, or wherever the component is */
	static void open(Component near, Point at, Memory memory, final Consumer<String> chosen) {
		Window owner = SwingUtilities.getWindowAncestor(near);
		final JDialog d = new JDialog(owner);
		d.setUndecorated(true);
		d.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
		EmojiPicker picker = new EmojiPicker(memory, e -> {
			d.dispose();
			chosen.accept(e);
		});
		d.setContentPane(picker);
		d.getRootPane().registerKeyboardAction(e -> d.dispose(), KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
		d.addWindowFocusListener(new WindowAdapter() {
			@Override
			public void windowLostFocus(WindowEvent e) {
				d.dispose();
			}
		});
		d.pack();
		Point p = new Point(at);
		SwingUtilities.convertPointToScreen(p, near);
		Rectangle screen = near.getGraphicsConfiguration().getBounds();
		java.awt.Insets edge = java.awt.Toolkit.getDefaultToolkit().getScreenInsets(near.getGraphicsConfiguration());
		int y = p.y - d.getHeight() - 6; // above, where the conversation is; below when there is no room
		y = y < screen.y + edge.top ? p.y + 28 : y;
		d.setLocation(Math.max(screen.x + edge.left, Math.min(p.x, screen.x + screen.width - edge.right - d.getWidth())),
				Math.max(screen.y + edge.top, Math.min(y, screen.y + screen.height - edge.bottom - d.getHeight())));
		d.setVisible(true);
		picker.search.requestFocusInWindow();
	}

	// ------------------------------------------------------------------------------------------------ what there is

	/** The last ones used; before there are any, some that are always useful */
	static List<String> last(Memory memory) {
		List<String> all = new ArrayList<String>();
		for (String e : memory.get("emoji").split(" ")) {
			if (!e.isEmpty()) {
				all.add(e);
			}
		}
		for (String e : FIRST) {
			if (!all.contains(e)) {
				all.add(e);
			}
		}
		return all.size() > MAX_LAST ? all.subList(0, MAX_LAST) : all;
	}

	static void used(Memory memory, String emoji) {
		List<String> all = new ArrayList<String>(last(memory));
		all.remove(emoji);
		all.add(0, emoji);
		memory.set("emoji", String.join(" ", all.size() > MAX_LAST ? all.subList(0, MAX_LAST) : all));
	}

	private static synchronized List<List<One>> catalogue() {
		if (catalogue == null) {
			List<List<One>> all = new ArrayList<List<One>>();
			try (InputStream in = EmojiPicker.class.getResourceAsStream(LIST);
					BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
				for (String line = lines.readLine(); line != null; line = lines.readLine()) {
					String[] parts = line.split("\t", -1);
					if (parts.length == 3) {
						if (EmojiFont.draws(parts[0])) {
							all.get(all.size() - 1).add(new One(parts[0], "1".equals(parts[1]), parts[2]));
						}
					} else if (line.startsWith("#")) {
						all.add(new ArrayList<One>());
					}
				}
			} catch (IOException e) {
				org.apache.log4j.Logger.getLogger(EmojiPicker.class).warn("No list of the emoji", e);
			}
			catalogue = all;
		}
		return catalogue;
	}

	/** What is on the screen: {@code null} before a title, then its emoji */
	private void fill() {
		List<String> cells = new ArrayList<String>();
		String[] words = search.getText().trim().toLowerCase(Locale.ROOT).split("\\s+");
		if (words[0].isEmpty()) {
			title(cells, I18n.t("chat.emoji_last"));
			cells.addAll(last(memory));
			List<List<One>> all = catalogue();
			for (int i = 0; i < all.size(); i++) {
				if (!all.get(i).isEmpty()) {
					title(cells, I18n.t("chat.emoji_" + KINDS[i]));
					for (One one : all.get(i)) {
						cells.add(one.with(tone));
					}
				}
			}
		} else {
			for (List<One> kind : catalogue()) {
				for (One one : kind) {
					boolean is = true;
					for (String w : words) {
						is &= one.words.startsWith(w) || one.words.contains(" " + w);
					}
					if (is) {
						cells.add(one.with(tone));
					}
				}
			}
			if (cells.isEmpty()) {
				title(cells, I18n.t("chat.emoji_none"));
			}
		}
		grid.show(cells);
	}

	private static void title(List<String> cells, String title) {
		cells.add(null);
		cells.add(title);
	}

	/** An emoji to press, in colour where it is possible */
	static JButton button(String emoji, int side, String tip) {
		JButton b = new JButton();
		BufferedImage image = EmojiFont.image(emoji, side);
		if (image == null) {
			b.setText(emoji);
			b.setFont(ChatStyle.body().deriveFont(Font.PLAIN, side * 0.8f));
		} else {
			b.setIcon(new javax.swing.ImageIcon(image));
		}
		b.setToolTipText(tip);
		b.setFocusable(false);
		b.setBorderPainted(false);
		b.setContentAreaFilled(false);
		b.setMargin(new java.awt.Insets(3, 3, 3, 3));
		b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		return b;
	}

	// ---------------------------------------------------------------------------------------------------- the grid

	/** One component for all of them: two thousand buttons would be slow. Only what is in view is drawn. */
	private final class Grid extends JComponent {
		private static final long serialVersionUID = 1L;
		private static final int COLUMNS = 9;
		private static final int CELL = 38;
		private static final int TITLE = 26;
		private final List<String> texts = new ArrayList<String>();
		private final List<Rectangle> places = new ArrayList<Rectangle>();
		private final List<Boolean> titles = new ArrayList<Boolean>();
		private int over = -1;

		Grid() {
			MouseAdapter mouse = new MouseAdapter() {
				@Override
				public void mouseMoved(MouseEvent e) {
					hover(at(e.getPoint()));
				}

				@Override
				public void mouseExited(MouseEvent e) {
					hover(-1);
				}

				@Override
				public void mousePressed(MouseEvent e) {
					int i = at(e.getPoint());
					if (i >= 0 && SwingUtilities.isLeftMouseButton(e)) {
						choose(texts.get(i));
					}
				}
			};
			addMouseListener(mouse);
			addMouseMotionListener(mouse);
		}

		void show(List<String> cells) {
			texts.clear();
			places.clear();
			titles.clear();
			int y = 0;
			int column = 0;
			for (int i = 0; i < cells.size(); i++) {
				boolean title = cells.get(i) == null;
				if (title) {
					y += column > 0 ? CELL : 0;
					column = 0;
					i++;
					places.add(new Rectangle(0, y, COLUMNS * CELL, TITLE));
					y += TITLE;
				} else {
					places.add(new Rectangle(column * CELL, y, CELL, CELL));
					column++;
					if (column == COLUMNS) {
						column = 0;
						y += CELL;
					}
				}
				titles.add(title);
				texts.add(cells.get(i));
			}
			over = -1;
			setPreferredSize(new Dimension(COLUMNS * CELL, y + (column > 0 ? CELL : 0)));
			revalidate();
			repaint();
			scrollRectToVisible(new Rectangle(0, 0, 1, 1));
		}

		void goTo(String title) {
			for (int i = 0; i < texts.size(); i++) {
				if (titles.get(i) && texts.get(i).equals(title)) {
					scroll.validate();
					scroll.getVerticalScrollBar().setValue(places.get(i).y);
				}
			}
		}

		void chooseFirst() {
			if (!search.getText().trim().isEmpty() && !titles.isEmpty() && !titles.get(0)) {
				choose(texts.get(0));
			}
		}

		private void choose(String emoji) {
			used(memory, emoji);
			chosen.accept(emoji);
		}

		private int at(Point p) {
			for (int i = 0; i < places.size(); i++) {
				if (!titles.get(i) && places.get(i).contains(p)) {
					return i;
				}
			}
			return -1;
		}

		private void hover(int i) {
			if (i != over) {
				over = i;
				setCursor(Cursor.getPredefinedCursor(i < 0 ? Cursor.DEFAULT_CURSOR : Cursor.HAND_CURSOR));
				repaint();
			}
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			ChatStyle.quality(g2);
			Rectangle clip = g2.getClipBounds();
			g2.setColor(ChatStyle.panel());
			g2.fill(clip);
			for (int i = 0; i < places.size(); i++) {
				Rectangle r = places.get(i);
				if (!r.intersects(clip)) {
					continue;
				}
				if (titles.get(i)) {
					g2.setFont(ChatStyle.small().deriveFont(Font.BOLD));
					g2.setColor(ChatStyle.muted());
					g2.drawString(texts.get(i), r.x + 4, r.y + 18);
				} else {
					if (i == over) {
						g2.setColor(ChatStyle.mix(ChatStyle.panel(), ChatStyle.text(), 0.15));
						g2.fillRoundRect(r.x + 1, r.y + 1, CELL - 2, CELL - 2, 10, 10);
					}
					EmojiPicker.paint(g2, texts.get(i), r.x + 5, r.y + 5, CELL - 10, ChatStyle.text());
				}
			}
			g2.dispose();
		}
	}

	/** In colour, or written with the letters of the PC */
	static void paint(Graphics2D g2, String emoji, int x, int y, int side, Color ink) {
		// twice as big on the screens with an enlarged desktop, or it would be blurred
		BufferedImage image = EmojiFont.image(emoji, g2.getTransform().getScaleX() > 1 ? 2 * side : side);
		if (image != null) {
			g2.drawImage(image, x, y, side, side, null);
			return;
		}
		g2.setFont(ChatStyle.body().deriveFont(Font.PLAIN, side * 0.8f));
		g2.setColor(ink);
		FontMetrics fm = g2.getFontMetrics();
		g2.drawString(emoji, x + Math.max(0, (side - fm.stringWidth(emoji)) / 2), y + (side + fm.getAscent() - fm.getDescent()) / 2);
	}
}
