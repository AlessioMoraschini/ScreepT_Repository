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

import java.awt.Component;
import java.awt.Graphics;
import java.awt.image.BufferedImage;

import javax.swing.ImageIcon;

import gui.commons.frameutils.frame.arch.ToolStyle;

/** A dark icon that is drawn light on the dark themes: same picture, black becomes light gray and the colored parts brighter */
class DarkReadyIcon extends ImageIcon {

	private static final long serialVersionUID = 1L;

	private static final int LIGHT = 0xE8;
	private static final int MIN_TINT = 24;

	private final transient BufferedImage light;

	DarkReadyIcon(String path) {
		super(path);
		light = getIconWidth() > 0 && getIconHeight() > 0 ? lighten() : null;
	}

	/** The theme is read at every paint, so the icon follows a change of theme */
	@Override
	public synchronized void paintIcon(Component c, Graphics g, int x, int y) {
		if (light != null && ToolStyle.isDark()) {
			g.drawImage(light, x, y, null);
		} else {
			super.paintIcon(c, g, x, y);
		}
	}

	private BufferedImage lighten() {
		BufferedImage image = new BufferedImage(getIconWidth(), getIconHeight(), BufferedImage.TYPE_INT_ARGB);
		Graphics g = image.getGraphics();
		g.drawImage(getImage(), 0, 0, null);
		g.dispose();
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				image.setRGB(x, y, lighten(image.getRGB(x, y)));
			}
		}
		return image;
	}

	/** Same transparency and hue, high brightness */
	static int lighten(int argb) {
		int r = argb >> 16 & 0xFF;
		int g = argb >> 8 & 0xFF;
		int b = argb & 0xFF;
		int max = Math.max(r, Math.max(g, b));
		// almost black has no color to keep: its faint tint would become a strong one
		if (max - Math.min(r, Math.min(g, b)) < MIN_TINT) {
			r = g = b = max = 1;
		}
		return argb & 0xFF000000 | r * LIGHT / max << 16 | g * LIGHT / max << 8 | b * LIGHT / max;
	}
}
