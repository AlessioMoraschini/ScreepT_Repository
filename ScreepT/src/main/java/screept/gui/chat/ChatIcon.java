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
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;

import javax.swing.ImageIcon;

/** The icon of the secure chat, drawn in code: a speech bubble filled with a swirl of rainbow colours */
public final class ChatIcon {

	private ChatIcon() {
	}

	public static ImageIcon icon(int size) {
		return new ImageIcon(image(size));
	}

	/** A square image of the given size; works on dark and light themes because it never uses grey */
	public static BufferedImage image(int size) {
		int scale = 4; // the shape is drawn bigger, then shrunk, for smooth edges
		int big = size * scale;
		BufferedImage mask = new BufferedImage(big, big, BufferedImage.TYPE_INT_ARGB);
		Graphics2D m = mask.createGraphics();
		m.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		m.setColor(Color.WHITE);
		double pad = big * 0.06;
		double h = big * 0.74;
		Area shape = new Area(new RoundRectangle2D.Double(pad, pad, big - 2 * pad, h, big * 0.34, big * 0.34));
		Path2D tail = new Path2D.Double();
		tail.moveTo(big * 0.22, pad + h - big * 0.05);
		tail.lineTo(big * 0.18, big - pad);
		tail.lineTo(big * 0.46, pad + h - big * 0.05);
		tail.closePath();
		shape.add(new Area(tail));
		m.fill(shape);
		m.dispose();
		// swirl: the hue follows the angle and the distance from a point off centre, so the colours wind round
		BufferedImage swirl = new BufferedImage(big, big, BufferedImage.TYPE_INT_ARGB);
		double cx = big * 0.55;
		double cy = big * 0.42;
		for (int y = 0; y < big; y++) {
			for (int x = 0; x < big; x++) {
				int alpha = mask.getRGB(x, y) >>> 24;
				if (alpha == 0) {
					continue;
				}
				double dx = x - cx;
				double dy = y - cy;
				double angle = Math.atan2(dy, dx) / (2 * Math.PI);
				double radius = Math.sqrt(dx * dx + dy * dy) / big;
				float hue = (float) (angle + radius * 2.2 + 1);
				hue -= Math.floor(hue);
				float brightness = (float) (0.80 + 0.20 * Math.sin(radius * 22));
				int rgb = Color.HSBtoRGB(hue, 0.86f, brightness) & 0xffffff;
				swirl.setRGB(x, y, (alpha << 24) | rgb);
			}
		}
		Graphics2D s = swirl.createGraphics();
		s.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		// three dots: someone is writing
		s.setColor(new Color(255, 255, 255, 235));
		double dot = big * 0.075;
		for (int i = 0; i < 3; i++) {
			double x = big * (0.30 + 0.2 * i);
			s.fill(new Ellipse2D.Double(x - dot, pad + h / 2 - dot, 2 * dot, 2 * dot));
		}
		s.dispose();
		BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		g.drawImage(swirl, 0, 0, size, size, null);
		g.dispose();
		return out;
	}
}
