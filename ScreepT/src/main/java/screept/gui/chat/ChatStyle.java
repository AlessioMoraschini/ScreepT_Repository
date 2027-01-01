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

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.Icon;
import javax.swing.UIManager;

import gui.commons.frameutils.frame.arch.ToolStyle;

/**
 * Look of the secure chat: a Telegram-like layout in the dark style of ScreepT. Colours follow the theme (they work on a
 * light one too) and every icon is drawn in code, so there are no image files and no dependencies.
 */
final class ChatStyle {

	enum Glyph {
		CLIP, MIC, SMILE, SEND, LOCK, SHIELD, INFO, FILE, SAVE, CLOSE, CHECK, CLOCK, GROUP, STAR, REPLY
	}

	/** The palette of the home page (mint, amber and its quiet greens) plus two warm ones for variety */
	private static final Color[] AVATARS = { new Color(0x2FB5A8), new Color(0xE0A53C), new Color(0x6FA39C), new Color(0x5B8FD6),
			new Color(0xD9776A), new Color(0x8C86D9), new Color(0x7DAF54) };

	private ChatStyle() {
	}

	// ------------------------------------------------------------------------------------------------ colours

	private static Color ui(String key, Color fallback) {
		Color c = UIManager.getColor(key);
		return c == null ? fallback : new Color(c.getRGB());
	}

	/** Cursors of everything in the tree: the hand on what can be clicked, the text cursor in the fields */
	static void cursors(java.awt.Component component) {
		if (component instanceof javax.swing.text.JTextComponent) {
			component.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.TEXT_CURSOR));
		} else if (component instanceof javax.swing.AbstractButton || component instanceof javax.swing.JComboBox
				|| component instanceof javax.swing.JList) {
			component.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
		}
		if (component instanceof java.awt.Container) {
			for (java.awt.Component child : ((java.awt.Container) component).getComponents()) {
				cursors(child);
			}
		}
	}

	static boolean dark() {
		Color c = ui("Panel.background", new Color(0x2b2d30));
		return (0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue()) < 128;
	}

	static Color mix(Color a, Color b, double toB) {
		return new Color((int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * toB), (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * toB),
				(int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * toB));
	}

	static Color panel() {
		return ui("Panel.background", new Color(0x2b2d30));
	}

	/** The conversation background: a little deeper than the panels. */
	static Color chatBg() {
		return dark() ? mix(panel(), Color.BLACK, 0.28) : mix(panel(), Color.BLACK, 0.04);
	}

	static Color bubbleIn() {
		return dark() ? mix(chatBg(), Color.WHITE, 0.07) : mix(Color.WHITE, Color.BLACK, 0.02);
	}

	/** Mine: the accent of the home page, faint, so the text keeps the theme's own contrast */
	static Color bubbleOut() {
		return dark() ? mix(chatBg(), accent(), 0.24) : mix(Color.WHITE, accent(), 0.14);
	}

	static Color text() {
		return ui("Label.foreground", dark() ? new Color(0xdfe1e5) : new Color(0x1e1f22));
	}

	static Color muted() {
		return mix(text(), chatBg(), 0.48);
	}

	/** The mint of the home page terminal, a little deeper on light themes so it can be read */
	static Color accent() {
		return dark() ? new Color(0x2FB5A8) : new Color(0x1B8F84);
	}

	static Color line() {
		return mix(chatBg(), text(), 0.12);
	}

	static Color avatarColor(String id) {
		return AVATARS[Math.abs(id.hashCode() % AVATARS.length)];
	}

	// -------------------------------------------------------------------------------------------------- fonts

	/** The font of the conversation: the interface font, so the system fallback still finds symbols and emoji. */
	static Font body() {
		Font f = UIManager.getFont("Label.font");
		return f == null ? new Font("Dialog", Font.PLAIN, 13) : f.deriveFont(Font.PLAIN, Math.max(13f, f.getSize2D() + 1f));
	}

	static Font small() {
		return body().deriveFont(Font.PLAIN, body().getSize2D() - 3f);
	}

	// ------------------------------------------------------------------------------------------------ painting

	static void quality(Graphics2D g) {
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
	}

	/** A round avatar: the first letter of the name on a colour taken from the id. */
	static void avatar(Graphics2D g, int x, int y, int d, String name, String id) {
		g.setColor(avatarColor(id));
		g.fill(new java.awt.geom.RoundRectangle2D.Double(x, y, d, d, d * 0.34, d * 0.34));
		String letter = name.isEmpty() ? "?" : new String(Character.toChars(Character.toUpperCase(name.codePointAt(0))));
		g.setColor(Color.WHITE);
		g.setFont(body().deriveFont(Font.BOLD, d * 0.42f));
		java.awt.FontMetrics fm = g.getFontMetrics();
		g.drawString(letter, x + (d - fm.stringWidth(letter)) / 2, y + (d - fm.getHeight()) / 2 + fm.getAscent());
	}

	private static final java.util.Map<String, java.awt.image.BufferedImage> PICTURES = new java.util.HashMap<String, java.awt.image.BufferedImage>();

	/** The decoded avatar picture a contact announced (cached), or null when there is none or it is not a picture. */
	static java.awt.image.BufferedImage picture(byte[] pic) {
		if (pic == null || pic.length == 0) {
			return null;
		}
		String key = pic.length + ":" + java.util.Arrays.hashCode(pic);
		synchronized (PICTURES) {
			if (!PICTURES.containsKey(key)) {
				if (PICTURES.size() > 64) {
					PICTURES.clear();
				}
				java.awt.image.BufferedImage full = ChatImages.decode(pic);
				PICTURES.put(key, full == null ? null : ChatImages.fit(full, 192, 192)); // the list needs little
			}
			return PICTURES.get(key);
		}
	}

	/** Like the letter avatar, but with the picture of the contact when it has one. */
	static void avatar(Graphics2D g, int x, int y, int d, String name, String id, byte[] pic) {
		java.awt.image.BufferedImage img = picture(pic);
		if (img == null) {
			avatar(g, x, y, d, name, id);
			return;
		}
		java.awt.Shape old = g.getClip();
		g.clip(new java.awt.geom.RoundRectangle2D.Double(x, y, d, d, d * 0.34, d * 0.34));
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		int side = Math.min(img.getWidth(), img.getHeight());
		int sx = (img.getWidth() - side) / 2;
		int sy = (img.getHeight() - side) / 2;
		g.drawImage(img, x, y, x + d, y + d, sx, sy, sx + side, sy + side, null);
		g.setClip(old);
	}

	static Icon avatarIcon(final String name, final String id, final int d, final byte[] pic) {
		return new Icon() {
			@Override
			public void paintIcon(Component c, java.awt.Graphics g, int x, int y) {
				Graphics2D g2 = (Graphics2D) g.create();
				quality(g2);
				avatar(g2, x, y, d, name, id, pic);
				g2.dispose();
			}

			@Override
			public int getIconWidth() {
				return d;
			}

			@Override
			public int getIconHeight() {
				return d;
			}
		};
	}

	static Icon avatarIcon(final String name, final String id, final int d) {
		return new Icon() {
			@Override
			public void paintIcon(Component c, java.awt.Graphics g, int x, int y) {
				Graphics2D g2 = (Graphics2D) g.create();
				quality(g2);
				avatar(g2, x, y, d, name, id);
				g2.dispose();
			}

			@Override
			public int getIconWidth() {
				return d;
			}

			@Override
			public int getIconHeight() {
				return d;
			}
		};
	}

	static Icon icon(final Glyph glyph, final int size, final Color color) {
		return new Icon() {
			@Override
			public void paintIcon(Component c, java.awt.Graphics g, int x, int y) {
				Graphics2D g2 = (Graphics2D) g.create();
				quality(g2);
				glyph(g2, glyph, x, y, size, color);
				g2.dispose();
			}

			@Override
			public int getIconWidth() {
				return size;
			}

			@Override
			public int getIconHeight() {
				return size;
			}
		};
	}

	/** Draws an icon in the square (x, y, s, s). */
	static void glyph(Graphics2D g, Glyph kind, double x, double y, double s, Color color) {
		Graphics2D g2 = (Graphics2D) g.create();
		g2.translate(x, y);
		g2.scale(s, s);
		g2.setColor(color);
		g2.setStroke(new BasicStroke(0.085f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		switch (kind) {
		case SEND: {
			Path2D p = new Path2D.Double();
			p.moveTo(.10, .48);
			p.lineTo(.92, .10);
			p.lineTo(.68, .88);
			p.lineTo(.48, .62);
			p.lineTo(.32, .76);
			p.lineTo(.32, .56);
			p.closePath();
			g2.fill(p);
			break;
		}
		case SMILE:
			g2.draw(new Ellipse2D.Double(.12, .12, .76, .76));
			g2.fill(new Ellipse2D.Double(.33, .36, .1, .12));
			g2.fill(new Ellipse2D.Double(.57, .36, .1, .12));
			g2.draw(new Arc2D.Double(.27, .30, .46, .42, 205, 130, Arc2D.OPEN));
			break;
		case MIC:
			g2.draw(new RoundRectangle2D.Double(.36, .08, .28, .50, .28, .28));
			g2.draw(new Arc2D.Double(.22, .22, .56, .52, 180, 180, Arc2D.OPEN));
			g2.draw(new Line2D.Double(.5, .74, .5, .90));
			g2.draw(new Line2D.Double(.34, .90, .66, .90));
			break;
		case CLIP: {
			g2.rotate(Math.toRadians(40), .5, .5);
			Path2D p = new Path2D.Double();
			p.moveTo(.50, .64);
			p.lineTo(.50, .26);
			p.append(new Arc2D.Double(.30, .16, .20, .20, 0, 180, Arc2D.OPEN), true);
			p.lineTo(.30, .74);
			p.append(new Arc2D.Double(.30, .58, .32, .32, 180, 180, Arc2D.OPEN), true);
			p.lineTo(.62, .30);
			g2.draw(p);
			break;
		}
		case LOCK:
			g2.fill(new RoundRectangle2D.Double(.22, .44, .56, .42, .12, .12));
			g2.draw(new Arc2D.Double(.31, .12, .38, .46, 0, 180, Arc2D.OPEN));
			g2.draw(new java.awt.geom.Line2D.Double(.31, .35, .31, .46));
			g2.draw(new java.awt.geom.Line2D.Double(.69, .35, .69, .46));
			break;
		case SHIELD: {
			Path2D p = new Path2D.Double();
			p.moveTo(.5, .08);
			p.lineTo(.86, .22);
			p.lineTo(.86, .50);
			p.quadTo(.86, .78, .5, .93);
			p.quadTo(.14, .78, .14, .50);
			p.lineTo(.14, .22);
			p.closePath();
			g2.draw(p);
			Path2D t = new Path2D.Double();
			t.moveTo(.34, .50);
			t.lineTo(.46, .62);
			t.lineTo(.68, .38);
			g2.draw(t);
			break;
		}
		case INFO:
			g2.draw(new Ellipse2D.Double(.12, .12, .76, .76));
			g2.fill(new Ellipse2D.Double(.45, .27, .10, .10));
			g2.draw(new java.awt.geom.Line2D.Double(.5, .46, .5, .70));
			break;
		case FILE: {
			Path2D p = new Path2D.Double();
			p.moveTo(.26, .10);
			p.lineTo(.58, .10);
			p.lineTo(.78, .30);
			p.lineTo(.78, .90);
			p.lineTo(.26, .90);
			p.closePath();
			g2.draw(p);
			Path2D f = new Path2D.Double();
			f.moveTo(.58, .10);
			f.lineTo(.58, .30);
			f.lineTo(.78, .30);
			g2.draw(f);
			break;
		}
		case SAVE: {
			g2.draw(new java.awt.geom.Line2D.Double(.5, .12, .5, .66));
			Path2D a = new Path2D.Double();
			a.moveTo(.28, .46);
			a.lineTo(.5, .68);
			a.lineTo(.72, .46);
			g2.draw(a);
			g2.draw(new java.awt.geom.Line2D.Double(.2, .86, .8, .86));
			break;
		}
		case CLOSE:
			g2.draw(new java.awt.geom.Line2D.Double(.22, .22, .78, .78));
			g2.draw(new java.awt.geom.Line2D.Double(.78, .22, .22, .78));
			break;
		case REPLY: {
			Path2D t = new Path2D.Double();
			t.moveTo(.40, .18);
			t.lineTo(.12, .46);
			t.lineTo(.40, .74);
			t.moveTo(.12, .46);
			t.lineTo(.55, .46);
			t.curveTo(.78, .46, .88, .62, .88, .84);
			g2.draw(t);
			break;
		}
		case CHECK: {
			Path2D t = new Path2D.Double();
			t.moveTo(.15, .55);
			t.lineTo(.40, .78);
			t.lineTo(.85, .25);
			g2.draw(t);
			break;
		}
		case GROUP:
			g2.fill(new Ellipse2D.Double(.22, .16, .26, .26));
			g2.fill(new Ellipse2D.Double(.58, .22, .22, .22));
			g2.fill(new Arc2D.Double(.08, .48, .54, .70, 0, 180, Arc2D.CHORD));
			g2.fill(new Arc2D.Double(.52, .52, .42, .60, 0, 180, Arc2D.CHORD));
			break;
		case STAR: {
			Path2D star = new Path2D.Double();
			for (int i = 0; i < 10; i++) {
				double angle = Math.PI * i / 5 - Math.PI / 2;
				double r = i % 2 == 0 ? .48 : .20;
				double px = .5 + r * Math.cos(angle);
				double py = .53 + r * Math.sin(angle);
				if (i == 0) {
					star.moveTo(px, py);
				} else {
					star.lineTo(px, py);
				}
			}
			star.closePath();
			g2.fill(star);
			break;
		}
		case CLOCK: {
			g2.draw(new Ellipse2D.Double(.14, .14, .72, .72));
			Path2D h = new Path2D.Double();
			h.moveTo(.5, .28);
			h.lineTo(.5, .52);
			h.lineTo(.67, .62);
			g2.draw(h);
			break;
		}
		default:
			break;
		}
		g2.dispose();
	}

	static String size(long bytes) {
		if (bytes < 1024) {
			return bytes + " B";
		}
		if (bytes < 1024 * 1024) {
			return String.format("%.1f KB", bytes / 1024.0);
		}
		return String.format("%.1f MB", bytes / (1024.0 * 1024.0));
	}
}
