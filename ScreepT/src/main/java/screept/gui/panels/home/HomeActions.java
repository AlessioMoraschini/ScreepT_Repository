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
package screept.gui.panels.home;

import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JPanel;

import screept.gui.panels.subpanels.texteditor.toolbar.EditorIcons;

/**
 * The first steps offered by the home page: a few buttons, in the colors of its terminal, that click the matching menu
 * entries. They never take the focus: what is typed on the home page still goes to the assistant.
 */
public class HomeActions extends JPanel {

	private static final long serialVersionUID = 1L;

	private static final Color TEXT = new Color(0xE8FFFC);
	private static final Color ACCENT = new Color(0x2FB5A8);
	private static final Color BORDER = new Color(0x2FB5A8 & 0xFFFFFF | 0x78000000, true);
	private static final Color BACKGROUND = new Color(4, 12, 12, 200);
	private static final Color BACKGROUND_HOVER = new Color(18, 62, 58, 230);
	private static final int GAP = 10;

	/** A button of the home page and the menu entry it clicks */
	public static final class Entry {
		final String label;
		final EditorIcons.Kind icon;
		final AbstractButton target;

		public Entry(String label, EditorIcons.Kind icon, AbstractButton target) {
			this.label = label;
			this.icon = icon;
			this.target = target;
		}
	}


	public HomeActions(List<Entry> entries) {
		setOpaque(false);
		for (Entry entry : entries) {
			add(new HomeButton(entry));
		}
	}

	/** Centers the buttons at the given height, on as many rows as the width of the page needs */
	public void arrange(int pageWidth, int y) {
		int count = getComponentCount();
		if (count == 0) {
			return;
		}
		Dimension cell = new Dimension();
		for (Component button : getComponents()) { // measured here: the size of the interface changes the fonts
			Dimension size = button.getPreferredSize();
			cell.setSize(Math.max(cell.width, size.width), Math.max(cell.height, size.height));
		}
		int fitting = Math.max(1, (pageWidth - 2 * GAP) / (cell.width + GAP));
		int rows = (count + Math.min(count, fitting) - 1) / Math.min(count, fitting);
		int cols = (count + rows - 1) / rows;
		setLayout(new GridLayout(rows, cols, GAP, GAP));
		int width = cols * (cell.width + GAP) - GAP;
		int height = rows * (cell.height + GAP) - GAP;
		setBounds((pageWidth - width) / 2, y, width, height);
	}

	private static final class HomeButton extends JButton {
		private static final long serialVersionUID = 1L;

		private final CachedDrawing face = new CachedDrawing(g -> drawFace(g, BACKGROUND, BORDER));
		private final CachedDrawing hoverFace = new CachedDrawing(g -> drawFace(g, BACKGROUND_HOVER, ACCENT));

		HomeButton(Entry entry) {
			super(entry.label, cached(EditorIcons.of(entry.icon, 18, ACCENT)));
			setForeground(TEXT);
			setFont(getFont().deriveFont(Font.PLAIN, 14f));
			setBorder(BorderFactory.createEmptyBorder(9, 16, 9, 16));
			setIconTextGap(9);
			setOpaque(false);
			setContentAreaFilled(false);
			setFocusable(false);
			setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			addActionListener(e -> entry.target.doClick(0));
		}

		@Override
		protected void paintComponent(Graphics graphics) {
			(getModel().isRollover() ? hoverFace : face).paint(graphics, 0, 0, getWidth(), getHeight());
			super.paintComponent(graphics);
		}

		private void drawFace(Graphics2D g, Color background, Color border) {
			g.setColor(background);
			g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
			g.setColor(border);
			g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
		}

		private static Icon cached(Icon icon) {
			CachedDrawing drawing = new CachedDrawing(g -> icon.paintIcon(null, g, 0, 0));
			return new Icon() {
				@Override
				public void paintIcon(Component c, Graphics g, int x, int y) {
					drawing.paint(g, x, y, getIconWidth(), getIconHeight());
				}

				@Override
				public int getIconWidth() {
					return icon.getIconWidth();
				}

				@Override
				public int getIconHeight() {
					return icon.getIconHeight();
				}
			};
		}
	}
}
