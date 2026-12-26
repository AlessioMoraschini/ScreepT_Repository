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

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

/**
 * A small smooth drawing kept as an image, at the resolution of the screen: the home page repaints what is above its
 * animation at each frame, and calculating the same curves every time cost more than the animation itself.
 */
final class CachedDrawing {

	private final Consumer<Graphics2D> drawing;
	private BufferedImage image;

	CachedDrawing(Consumer<Graphics2D> drawing) {
		this.drawing = drawing;
	}

	void paint(Graphics graphics, int x, int y, int width, int height) {
		if (width <= 0 || height <= 0) {
			return;
		}
		Graphics2D g = (Graphics2D) graphics.create();
		double scale = Math.max(1d, g.getTransform().getScaleX());
		int imageWidth = (int) Math.ceil(width * scale), imageHeight = (int) Math.ceil(height * scale);
		if (image == null || image.getWidth() != imageWidth || image.getHeight() != imageHeight) {
			image = new BufferedImage(imageWidth, imageHeight, BufferedImage.TYPE_INT_ARGB);
			Graphics2D target = image.createGraphics();
			target.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			target.scale(scale, scale);
			drawing.accept(target);
			target.dispose();
		}
		g.translate(x, y);
		g.scale(1 / scale, 1 / scale);
		g.drawImage(image, 0, 0, null);
		g.dispose();
	}
}
