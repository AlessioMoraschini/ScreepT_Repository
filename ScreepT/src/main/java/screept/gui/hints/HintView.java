/**
 *
 * =========================================================================================
 *  Copyright (C) 2019-2026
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
package screept.gui.hints;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.UIManager;

import com.formdev.flatlaf.util.UIScale;

import gui.commons.frameutils.frame.arch.ToolIcons;
import gui.commons.frameutils.frame.arch.ToolStyle;

/** A hint as it is drawn in the card and in the window: a tile with its icon, title, keys, one sentence. The accent is the one of the theme */
@SuppressWarnings("serial")
final class HintView extends JPanel {

	/** @param width of the text; @param bigger points added to the fonts */
	HintView(Hint hint, int width, float bigger) {
		super(new BorderLayout(UIScale.scale(14), 0));
		setOpaque(false);
		JPanel west = new JPanel(new BorderLayout());
		west.setOpaque(false);
		west.add(new Tile(hint.glyph, Math.round(44 + bigger * 5)), BorderLayout.NORTH);
		add(west, BorderLayout.WEST);

		JPanel texts = new JPanel(new BorderLayout(0, UIScale.scale(5)));
		texts.setOpaque(false);
		texts.add(wrapped(hint.title(), width, ToolStyle.font(2.5f + bigger, Font.BOLD)), BorderLayout.NORTH);
		JLabel text = wrapped(hint.text(), width, ToolStyle.font(bigger, Font.PLAIN));
		text.setVerticalAlignment(SwingConstants.TOP);
		texts.add(text, BorderLayout.CENTER);
		if (!hint.key().isEmpty()) {
			texts.add(new Keys(hint.key()), BorderLayout.SOUTH);
		}
		add(texts, BorderLayout.CENTER);
	}

	private static JLabel wrapped(String text, int width, Font font) {
		String escaped = text.replace("&", "&amp;").replace("<", "&lt;");
		JLabel label = new JLabel("<html><body style='width:" + width + "px'>" + escaped + "</body></html>");
		label.setFont(font);
		return label;
	}

	// ------------------------------------------------------------------ colors of the theme

	static Color start() {
		return themed("ScreepT.gradientStart", ToolStyle.BLUE);
	}

	static Color end() {
		return themed("ScreepT.gradientEnd", start());
	}

	/** The key is only of the ScreepT themes: the others have a single blue */
	private static Color themed(String key, Color fallback) {
		Color color = UIManager.getColor(key);
		return color == null ? fallback : color;
	}

	/** Diagonal gradient on the given area */
	static GradientPaint gradient(int width, int height) {
		return new GradientPaint(0, 0, start(), width, height, end());
	}

	static Graphics2D smooth(Graphics g0) {
		Graphics2D g = (Graphics2D) g0.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		return g;
	}

	// ------------------------------------------------------------------ parts

	/** Icon or short text, white on the gradient */
	static final class Tile extends JComponent {
		private final Object glyph;
		private final int side;

		Tile(Object glyph, int side) {
			this.glyph = glyph;
			this.side = UIScale.scale(side);
			setPreferredSize(new Dimension(this.side, this.side));
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = smooth(g0);
			int arc = side / 3;
			g.setPaint(gradient(side, side));
			g.fillRoundRect(0, 0, side, side, arc, arc);
			g.setColor(Color.WHITE);
			if (glyph instanceof ToolIcons.Kind) {
				Icon icon = ToolIcons.of((ToolIcons.Kind) glyph, side / 2, Color.WHITE);
				icon.paintIcon(this, g, (side - icon.getIconWidth()) / 2, (side - icon.getIconHeight()) / 2);
			} else {
				Font font = ToolStyle.mono(4).deriveFont(Font.BOLD);
				FontMetrics fm = g.getFontMetrics(font);
				while (fm.stringWidth((String) glyph) > side * 0.76f && font.getSize() > 8) {
					font = font.deriveFont(font.getSize2D() - 1);
					fm = g.getFontMetrics(font);
				}
				g.setFont(font);
				g.drawString((String) glyph, (side - fm.stringWidth((String) glyph)) / 2, (side + fm.getAscent() - fm.getDescent()) / 2);
			}
			g.dispose();
		}
	}

	/** Each key drawn as on a keyboard */
	private static final class Keys extends JPanel {
		Keys(String keys) {
			super(new FlowLayout(FlowLayout.LEFT, 0, 0));
			setOpaque(false);
			setBorder(BorderFactory.createEmptyBorder(UIScale.scale(3), 0, 0, 0));
			for (String key : keys.split("\\+(?=.)")) {
				JLabel cap = new JLabel(key.trim()) {
					@Override
					protected void paintComponent(Graphics g0) {
						Graphics2D g = smooth(g0);
						int width = getWidth() - UIScale.scale(5);
						int arc = UIScale.scale(7);
						g.setColor(ToolStyle.withAlpha(getForeground(), 26));
						g.fillRoundRect(0, 0, width - 1, getHeight() - 1, arc, arc);
						g.setColor(ToolStyle.withAlpha(getForeground(), 80));
						g.drawRoundRect(0, 0, width - 1, getHeight() - 1, arc, arc);
						g.drawLine(arc / 2, getHeight() - 2, width - arc / 2, getHeight() - 2);
						g.dispose();
						super.paintComponent(g0);
					}
				};
				cap.setFont(ToolStyle.font(-1, Font.BOLD));
				cap.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(2), UIScale.scale(7), UIScale.scale(3), UIScale.scale(12)));
				add(cap);
			}
		}
	}

	/** Previous or next */
	static JButton arrow(boolean forward, String tooltip, Runnable action) {
		int size = UIScale.scale(26);
		JButton button = new JButton() {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = smooth(g0);
				boolean hover = getModel().isRollover() || isFocusOwner();
				if (hover) {
					g.setPaint(gradient(getWidth(), getHeight()));
				} else {
					g.setColor(ToolStyle.withAlpha(getForeground(), 24));
				}
				g.fillOval(0, 0, getWidth() - 1, getHeight() - 1);
				g.setColor(hover ? Color.WHITE : getForeground());
				g.setStroke(new BasicStroke(UIScale.scale(1.8f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
				float x = getWidth() / 2f;
				float y = getHeight() / 2f;
				float d = UIScale.scale(4f) * (forward ? 1 : -1);
				Path2D path = new Path2D.Float();
				path.moveTo(x - d / 2, y - Math.abs(d));
				path.lineTo(x + d / 2, y);
				path.lineTo(x - d / 2, y + Math.abs(d));
				g.draw(path);
				g.dispose();
			}
		};
		button.setPreferredSize(new Dimension(size, size));
		button.setContentAreaFilled(false);
		button.setBorder(null);
		button.setToolTipText(tooltip);
		button.getAccessibleContext().setAccessibleName(tooltip);
		button.addActionListener(e -> action.run());
		return ToolStyle.hand(button);
	}

	/** Main action: a pill with the gradient of the theme */
	static JButton pill(String text, Runnable action) {
		JButton button = new JButton(text) {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = smooth(g0);
				g.setPaint(gradient(getWidth(), getHeight()));
				g.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
				if (getModel().isRollover() || isFocusOwner()) {
					g.setColor(new Color(255, 255, 255, 36));
					g.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
				}
				g.setFont(getFont());
				g.setColor(Color.WHITE);
				FontMetrics fm = g.getFontMetrics();
				g.drawString(getText(), (getWidth() - fm.stringWidth(getText())) / 2, (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
				g.dispose();
			}
		};
		button.setContentAreaFilled(false);
		button.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(6), UIScale.scale(16), UIScale.scale(6), UIScale.scale(16)));
		button.setFont(ToolStyle.font(0, Font.BOLD));
		button.addActionListener(e -> action.run());
		return ToolStyle.hand(button);
	}

	/** Rounded surface with the edge in the colors of the theme */
	static void paintSurface(Component c, Graphics g0, int inset, float edge) {
		Graphics2D g = smooth(g0);
		Color base = UIManager.getColor("Panel.background");
		Color fill = ToolStyle.blend(base == null ? Color.GRAY : base, ToolStyle.isDark() ? Color.WHITE : start(), ToolStyle.isDark() ? 0.06f : 0.035f);
		int arc = UIScale.scale(18);
		int width = c.getWidth() - 2 * inset;
		int height = c.getHeight() - 2 * inset;
		for (int i = inset; i > 0; i--) { // soft shadow
			g.setColor(new Color(0, 0, 0, Math.max(2, 26 * (inset - i + 1) / inset / 3)));
			g.fillRoundRect(inset - i, inset - i + 2, width + 2 * i, height + 2 * i - 2, arc + 2 * i, arc + 2 * i);
		}
		g.translate(inset, inset);
		g.setPaint(new GradientPaint(0, 0, ToolStyle.blend(fill, start(), edge), width, height, ToolStyle.blend(fill, end(), edge)));
		g.fillRoundRect(0, 0, width, height, arc, arc);
		int line = Math.max(1, Math.round(UIScale.scale(1.5f)));
		g.setColor(fill);
		g.fillRoundRect(line, line, width - 2 * line, height - 2 * line, arc - line, arc - line);
		g.dispose();
	}
}
