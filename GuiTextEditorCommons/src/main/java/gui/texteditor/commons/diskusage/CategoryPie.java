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
package gui.texteditor.commons.diskusage;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.util.Arrays;

import javax.swing.JComponent;
import javax.swing.UIManager;

import gui.commons.frameutils.frame.arch.ToolStyle;
import various.common.light.i18n.I18n;

/** Doughnut of the space taken by each type of file, with its legend under it. */
final class CategoryPie extends JComponent {

	private static final long serialVersionUID = 1L;

	/** In the order of {@link DiskScan.Category} */
	private static final Color[] COLORS = { new Color(214, 78, 92), new Color(231, 150, 52), new Color(220, 196, 62),
			new Color(88, 168, 90), new Color(52, 160, 164), new Color(66, 128, 214), new Color(128, 102, 214),
			new Color(190, 92, 180), new Color(138, 146, 156) };

	private long[] bytes = new long[DiskScan.Category.values().length];

	void setBytes(long[] values) {
		if (!Arrays.equals(bytes, values)) {
			bytes = values;
			repaint();
		}
	}

	static String label(DiskScan.Category c) {
		return I18n.t("diskusage.type_" + c.name().toLowerCase(java.util.Locale.ROOT));
	}

	@Override
	public Dimension getPreferredSize() {
		return new Dimension(250, 430);
	}

	@Override
	public Dimension getMinimumSize() {
		return new Dimension(180, 300);
	}

	private static void fillRing(Graphics2D g, Shape slice, Area hole) {
		Area ring = new Area(slice);
		ring.subtract(hole);
		g.fill(ring);
	}

	@Override
	protected void paintComponent(Graphics graphics) {
		Graphics2D g = (Graphics2D) graphics.create();
		try {
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g.setFont(UIManager.getFont("Label.font"));
			FontMetrics fm = g.getFontMetrics();
			Color text = UIManager.getColor("Label.foreground");

			long total = 0;
			Integer[] order = new Integer[bytes.length];
			for (int i = 0; i < bytes.length; i++) {
				total += bytes[i];
				order[i] = i;
			}
			Arrays.sort(order, (a, b) -> Long.compare(bytes[b], bytes[a]));

			int row = fm.getHeight() + 6;
			int size = Math.max(80, Math.min(getWidth() - 20, getHeight() - row * bytes.length - 30));
			int x = (getWidth() - size) / 2, y = 10;
			// the hole is cut out of the shapes, so whatever background there is shows through
			double inner = size * 0.56;
			Area hole = new Area(new Ellipse2D.Double(x + (size - inner) / 2, y + (size - inner) / 2, inner, inner));
			if (total == 0) {
				g.setColor(ToolStyle.withAlpha(text, 40));
				fillRing(g, new Ellipse2D.Double(x, y, size, size), hole);
			} else {
				double angle = 90;
				for (int i : order) {
					double extent = 360.0 * bytes[i] / total;
					g.setColor(COLORS[i]);
					fillRing(g, new Arc2D.Double(x, y, size, size, angle - extent, extent, Arc2D.PIE), hole);
					angle -= extent;
				}
			}
			g.setColor(text);
			String sum = ToolStyle.size(total);
			g.drawString(sum, x + (size - fm.stringWidth(sum)) / 2, y + size / 2 + fm.getAscent() / 2 - 1);

			int line = y + size + 18;
			for (int i : order) {
				if (bytes[i] == 0) {
					continue;
				}
				g.setColor(COLORS[i]);
				g.fillRoundRect(10, line, 11, 11, 4, 4);
				g.setColor(text);
				String value = ToolStyle.size(bytes[i]) + "  " + Math.round(100.0 * bytes[i] / total) + "%";
				g.drawString(label(DiskScan.Category.values()[i]), 28, line + fm.getAscent() - 3);
				g.drawString(value, getWidth() - 10 - fm.stringWidth(value), line + fm.getAscent() - 3);
				line += row;
			}
		} finally {
			g.dispose();
		}
	}
}
