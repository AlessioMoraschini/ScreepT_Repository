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
package gui.texteditor.commons.utils;

import java.awt.Point;
import java.awt.Rectangle;

import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import javax.swing.text.JTextComponent;

/** The text under the mouse stays under the mouse while its size changes, as in maps and browsers */
public final class ZoomAnchor {

	private final JTextComponent area;
	private final JViewport viewport;
	private final int offset;
	/** Where the mouse is in the visible part, and how far down the line it points at */
	private final Point inView;
	private final double lineFraction;

	private ZoomAnchor(JTextComponent area, JViewport viewport, int offset, Point inView, double lineFraction) {
		this.area = area;
		this.viewport = viewport;
		this.offset = offset;
		this.inView = inView;
		this.lineFraction = lineFraction;
	}

	/** To be taken before the change; null when the mouse is not over the text */
	public static ZoomAnchor underMouse(JTextComponent area) {
		Point mouse = area.isShowing() ? area.getMousePosition() : null;
		return mouse == null ? null : at(area, mouse);
	}

	static ZoomAnchor at(JTextComponent area, Point mouse) {
		JViewport viewport = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, area);
		if (viewport == null) {
			return null;
		}
		try {
			int offset = area.viewToModel(mouse);
			Rectangle line = area.modelToView(offset);
			if (line == null || line.height <= 0) {
				return null;
			}
			Point view = viewport.getViewPosition();
			return new ZoomAnchor(area, viewport, offset, new Point(mouse.x - view.x, mouse.y - view.y), (mouse.y - line.y) / (double) line.height);
		} catch (BadLocationException e) {
			return null;
		}
	}

	/** After the change: scrolls so that the same character is again under the mouse, as far as the text allows */
	public void restore() {
		try {
			viewport.getParent().validate();
			Rectangle line = area.modelToView(offset);
			if (line == null) {
				return;
			}
			int maxX = Math.max(0, area.getWidth() - viewport.getExtentSize().width);
			int maxY = Math.max(0, area.getHeight() - viewport.getExtentSize().height);
			int x = viewport.getViewPosition().x == 0 && line.x <= viewport.getExtentSize().width ? 0 : line.x - inView.x; // lines that fit are not moved sideways
			int y = (int) Math.round(line.y + lineFraction * line.height) - inView.y;
			viewport.setViewPosition(new Point(Math.max(0, Math.min(maxX, x)), Math.max(0, Math.min(maxY, y))));
		} catch (BadLocationException e) {
			// the text changed meanwhile: it stays where it is
		}
	}
}
