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
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import net.miginfocom.swing.MigLayout;
import screept.gui.speech.SpeechBar;
import various.common.light.i18n.I18n;

/** Pieces the chats with one person and with a group have in common. */
final class ChatParts {

	/** For texts that others can write (names, notices with names): never read as HTML, which could download an image, nor translated */
	static <T extends javax.swing.JComponent> T plain(T component) {
		component.putClientProperty("html.disable", Boolean.TRUE);
		return I18n.userContent(component);
	}

	private ChatParts() {
	}

	static String escape(String s) {
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	/** Text that wraps at a width; {@code html} goes in as it is (escape what comes from others) */
	static JLabel wrapped(String html, int width) {
		return new JLabel(wrap(html, width));
	}

	/** Same, for an explanation below a field */
	static JLabel hint(String html, int width) {
		JLabel l = wrapped(html, width);
		l.setFont(l.getFont().deriveFont(Math.max(11f, l.getFont().getSize2D() - 1f)));
		l.setForeground(ChatStyle.muted());
		return l;
	}

	static String wrap(String html, int width) {
		return "<html><body style='width:" + width + "px'>" + html + "</body></html>";
	}

	/** The line to write in, with the round button to send; {@code west} and {@code east} may be null */
	static JPanel composer(final JTextArea input, JScrollPane scroll, JButton send, JComponent west, JComponent east, final Runnable onSend) {
		input.setLineWrap(true);
		input.setWrapStyleWord(true);
		input.setFont(ChatStyle.body());
		input.setBorder(BorderFactory.createEmptyBorder(6, 4, 6, 4));
		input.setOpaque(false);
		input.putClientProperty("JTextField.placeholderText", I18n.t("chat.type_here"));
		input.setToolTipText(I18n.t("chat.type_here"));
		input.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "send");
		input.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, KeyEvent.SHIFT_DOWN_MASK), "insert-break");
		input.getActionMap().put("send", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(java.awt.event.ActionEvent e) {
				onSend.run();
			}
		});
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.setOpaque(false);
		scroll.getViewport().setOpaque(false);
		flat(send, ChatStyle.Glyph.SEND, 22, Color.WHITE, I18n.t("chat.send"));
		send.addActionListener(e -> onSend.run());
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
		field.setBorder(BorderFactory.createEmptyBorder(0, west == null ? 10 : 4, 0, 4));
		if (west != null) {
			field.add(west, BorderLayout.WEST);
		}
		field.add(scroll, BorderLayout.CENTER);
		if (east != null) {
			field.add(east, BorderLayout.EAST);
		}
		JPanel holder = new JPanel(new BorderLayout()) {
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
		holder.setOpaque(false);
		holder.add(send, BorderLayout.CENTER);
		JPanel bottom = new JPanel(new MigLayout("insets 8 12 10 12, gapx 8", "[grow, fill][42!]", "[bottom]"));
		bottom.setBackground(ChatStyle.chatBg());
		bottom.add(field, "growx, hmin 42, hmax 140");
		bottom.add(holder, "w 42!, h 42!");
		return bottom;
	}

	static void flat(JButton b, ChatStyle.Glyph glyph, int size, Color color, String tip) {
		b.setIcon(ChatStyle.icon(glyph, size, color));
		b.setToolTipText(tip);
		b.setContentAreaFilled(false);
		b.setFocusPainted(false);
		b.setFocusable(false);
		b.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
		b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
	}

	/** The microphone that dictates in the text (only with the speech plugin), before what is already at its right */
	static JComponent withMicrophone(SpeechBar speech, JTextArea input, JComponent east) {
		if (!SpeechBar.isAvailable()) {
			return east;
		}
		JButton microphone = new JButton();
		flat(microphone, ChatStyle.Glyph.MIC, 22, ChatStyle.muted(), I18n.t("speech.dictate"));
		speech.light(microphone, false, ChatStyle.icon(ChatStyle.Glyph.MIC, 22, SpeechBar.ACTIVE));
		microphone.addActionListener(e -> {
			if (input.isEnabled()) {
				speech.toggleDictation(input);
			}
		});
		JPanel both = new JPanel(new BorderLayout());
		both.setOpaque(false);
		both.add(microphone, BorderLayout.WEST);
		if (east != null) {
			both.add(east, BorderLayout.EAST);
		}
		return both;
	}

	/** The composer, with the bar of the speech over it */
	static JPanel under(SpeechBar speech, JPanel composer) {
		JPanel both = new JPanel(new BorderLayout());
		both.add(speech, BorderLayout.NORTH);
		both.add(composer, BorderLayout.CENTER);
		return both;
	}

	/** A text that is not ours (a name, a file) inside one with markup */
	static String plainHtml(String s) {
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	static JButton button(String id, Runnable action) {
		JButton b = new JButton(I18n.t(id));
		b.setName(id);
		b.addActionListener(e -> action.run());
		return b;
	}

	/** The main thing to do in a window: in the colour of the chat */
	static JButton primary(String id, Runnable action) {
		JButton b = button(id, action);
		b.setBackground(ChatStyle.accent());
		b.setForeground(Color.WHITE);
		b.setFont(b.getFont().deriveFont(java.awt.Font.BOLD));
		return b;
	}

	/** What few people need stays folded: a line to click shows it, and the window grows to hold it */
	static JPanel advanced(final JComponent content) {
		final JPanel all = new JPanel(new MigLayout("insets 0, wrap 1, hidemode 3", "[grow, fill]"));
		all.setOpaque(false);
		final JButton toggle = new JButton("\u25B8 " + I18n.t("chat.advanced"));
		toggle.setName("chat.advanced");
		toggle.setContentAreaFilled(false);
		toggle.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
		toggle.setHorizontalAlignment(JButton.LEFT);
		toggle.setForeground(ChatStyle.accent());
		content.setVisible(false);
		toggle.addActionListener(e -> {
			content.setVisible(!content.isVisible());
			toggle.setText((content.isVisible() ? "\u25BE " : "\u25B8 ") + I18n.t("chat.advanced"));
			refit(SwingUtilities.getWindowAncestor(all));
		});
		all.add(toggle);
		all.add(content);
		return all;
	}

	/** After the content of a dialog changed: as big as it needs, inside the screen */
	static void refit(Window window) {
		if (!(window instanceof JDialog)) {
			return;
		}
		Component top = ((JDialog) window).getContentPane();
		GraphicsConfiguration gc = window.getGraphicsConfiguration();
		Rectangle screen = gc.getBounds();
		Insets in = Toolkit.getDefaultToolkit().getScreenInsets(gc);
		int maxW = (int) ((screen.width - in.left - in.right) * 0.92);
		int maxH = (int) ((screen.height - in.top - in.bottom) * 0.90);
		if (top instanceof JScrollPane) {
			JScrollPane scroll = (JScrollPane) top;
			Dimension want = scroll.getViewport().getView().getPreferredSize();
			int bar = want.height + 4 > maxH ? Math.max(12, javax.swing.UIManager.getInt("ScrollBar.width")) : 0;
			scroll.setPreferredSize(new Dimension(Math.min(maxW, want.width + 4 + bar), Math.min(maxH, want.height + 4)));
		}
		window.pack();
		int x = Math.max(screen.x + in.left, Math.min(window.getX(), screen.x + screen.width - in.right - window.getWidth()));
		int y = Math.max(screen.y + in.top, Math.min(window.getY(), screen.y + screen.height - in.bottom - window.getHeight()));
		window.setLocation(x, y);
	}

	/** A question whose answers say what they do; the safe one is the default. @return true for {@code yes} */
	static void tell(Component parent, String title, String html) {
		JOptionPane.showMessageDialog(parent, wrapped(html, 420), title, JOptionPane.WARNING_MESSAGE);
	}

	static boolean confirm(Component parent, String title, String message, String yes) {
		Object[] options = { yes, I18n.t("chat.cancel") };
		return JOptionPane.showOptionDialog(parent, wrap(escape(message).replace("\n", "<br>"), 380), title, JOptionPane.DEFAULT_OPTION,
				JOptionPane.WARNING_MESSAGE, null, options, options[1]) == 0;
	}

	/** A day in the language of the application, which may not be the one of the system */
	static String date(int style, long time) {
		java.util.Locale system = java.util.Locale.getDefault();
		String code = I18n.getLanguage();
		return java.text.DateFormat.getDateInstance(style, system.getLanguage().equals(code) ? system : new java.util.Locale(code)).format(new Date(time));
	}

	/** Why a key file did not open: a wrong password is said once, in plain words */
	static String wrongPassword(Exception e) {
		boolean wrong = String.valueOf(e.getMessage()).startsWith("Wrong password");
		return wrong ? I18n.t("enc.wrong_password") : I18n.fmt("chat.wrong_password", problem(e.getMessage()));
	}

	/** A text about how many: "{0} messages" has an "_one" of its own */
	static String count(String id, int n) {
		return n == 1 ? I18n.t(id + "_one") : I18n.fmt(id, n);
	}

	/**
	 * What went wrong, in the language of the application: the engine of the chat (used by the command line too) speaks English.
	 * "what: why" is translated in its two parts, and what is not ours (a name, a message of the system) stays as it is.
	 */
	static String problem(String english) {
		String text = String.valueOf(english);
		int cut = text.indexOf(": ");
		if (cut < 0) {
			String said = I18n.tr(text);
			return text.equals("The invite has expired") ? I18n.fmt("chat.err_expired_clock", said) : said; // by our clock, which can be the wrong one
		}
		String what = text.substring(0, cut);
		return (what.startsWith("Could not ") || what.startsWith("group data ") ? I18n.tr(what) : what) + ": " + problem(text.substring(cut + 2));
	}

	/** "today at 14:32", "yesterday at 9:05", "12/03/2027 at 18:00" */
	static String when(long time) {
		String hour = new SimpleDateFormat("HH:mm").format(new Date(time));
		Calendar then = Calendar.getInstance();
		then.setTimeInMillis(time);
		Calendar day = Calendar.getInstance();
		if (sameDay(then, day)) {
			return I18n.fmt("chat.when_today", hour);
		}
		day.add(Calendar.DAY_OF_YEAR, -1);
		if (sameDay(then, day)) {
			return I18n.fmt("chat.when_yesterday", hour);
		}
		return I18n.fmt("chat.when_date", date(java.text.DateFormat.MEDIUM, time), hour);
	}

	private static boolean sameDay(Calendar a, Calendar b) {
		return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
	}
}
