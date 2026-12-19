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
package screept.gui.chat;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

import javax.swing.ImageIcon;

/** The icon of the secure chat, drawn in code: a blue disc with a white speech bubble and a lock in it */
public final class ChatIcon {

	private ChatIcon() {
	}

	public static ImageIcon icon(int size) {
		return new ImageIcon(image(size));
	}

	/** The icon with a red dot in the corner: something unread. */
	public static BufferedImage imageWithBadge(int size) {
		BufferedImage out = image(size);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		double d = size * 0.46;
		g.setColor(Color.WHITE);
		g.fill(new Ellipse2D.Double(size - d - 0.5, 0.5, d, d));
		g.setColor(new Color(0xe5352b));
		g.fill(new Ellipse2D.Double(size - d + d * 0.12 - 0.5, 0.5 + d * 0.12, d * 0.76, d * 0.76));
		g.dispose();
		return out;
	}

	/** A square image of the given size; the disc is blue on any theme */
	public static BufferedImage image(int size) {
		BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		double s = size;
		g.setPaint(new GradientPaint(0, 0, new Color(0x4aa3f0), 0, size, new Color(0x2a62c9)));
		g.fill(new Ellipse2D.Double(s * 0.02, s * 0.02, s * 0.96, s * 0.96));
		Area bubble = new Area(new RoundRectangle2D.Double(s * 0.20, s * 0.24, s * 0.60, s * 0.42, s * 0.22, s * 0.22));
		Path2D tail = new Path2D.Double();
		tail.moveTo(s * 0.34, s * 0.60);
		tail.lineTo(s * 0.30, s * 0.78);
		tail.lineTo(s * 0.52, s * 0.64);
		tail.closePath();
		bubble.add(new Area(tail));
		g.setColor(Color.WHITE);
		g.fill(bubble);
		if (size >= 24) {
			ChatStyle.glyph(g, ChatStyle.Glyph.LOCK, s * 0.385, s * 0.29, s * 0.23, new Color(0x2f6fd0));
		}
		g.dispose();
		return out;
	}
}
