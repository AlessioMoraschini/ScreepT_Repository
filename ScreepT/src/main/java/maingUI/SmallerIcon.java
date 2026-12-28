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
package maingUI;

import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.Icon;

/** Another icon drawn at a part of its size, sharp also on scaled screens */
final class SmallerIcon implements Icon {

	private final Icon icon;
	private final double scale;

	SmallerIcon(Icon icon, double scale) {
		this.icon = icon;
		this.scale = scale;
	}

	@Override
	public int getIconWidth() {
		return (int) Math.round(icon.getIconWidth() * scale);
	}

	@Override
	public int getIconHeight() {
		return (int) Math.round(icon.getIconHeight() * scale);
	}

	@Override
	public void paintIcon(Component c, Graphics g0, int x, int y) {
		Graphics2D g = (Graphics2D) g0.create();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		g.translate(x, y);
		g.scale(scale, scale);
		icon.paintIcon(c, g, 0, 0);
		g.dispose();
	}
}
