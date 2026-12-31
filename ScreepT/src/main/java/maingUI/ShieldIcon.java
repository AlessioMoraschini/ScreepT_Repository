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
package maingUI;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;

import javax.swing.Icon;

/** Shield of the rights of the process: full and orange as administrator (or root), only a gray outline otherwise */
final class ShieldIcon implements Icon {

	private static final Color ELEVATED = new Color(240, 150, 30);
	private static final Color NORMAL = new Color(140, 150, 160);

	private final int size;
	private final boolean elevated;

	ShieldIcon(int size, boolean elevated) {
		this.size = size;
		this.elevated = elevated;
	}

	@Override
	public void paintIcon(Component c, Graphics g, int x, int y) {
		Graphics2D g2 = (Graphics2D) g.create();
		try {
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			g2.translate(x, y);
			g2.scale(size / 20d, size / 20d);
			Path2D shield = new Path2D.Double();
			shield.moveTo(10, 1.5);
			shield.curveTo(12.5, 3.5, 15, 4.2, 17.5, 4.3);
			shield.curveTo(17.8, 11, 15.5, 16, 10, 18.5);
			shield.curveTo(4.5, 16, 2.2, 11, 2.5, 4.3);
			shield.curveTo(5, 4.2, 7.5, 3.5, 10, 1.5);
			shield.closePath();
			g2.setColor(elevated ? ELEVATED : NORMAL);
			g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g2.draw(shield);
			if (elevated) {
				g2.fill(shield);
				g2.setColor(Color.WHITE);
				g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
				Path2D check = new Path2D.Double();
				check.moveTo(6.5, 10);
				check.lineTo(9, 12.5);
				check.lineTo(13.5, 7.2);
				g2.draw(check);
			}
		} finally {
			g2.dispose();
		}
	}

	@Override
	public int getIconWidth() {
		return size;
	}

	@Override
	public int getIconHeight() {
		return size;
	}
}
