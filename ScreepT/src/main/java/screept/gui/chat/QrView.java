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
package screept.gui.chat;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;

import javax.swing.JComponent;

import screept.crypter.link.LinkQr;

/** Shows a text as a QR code: black on white whatever the theme, with the quiet zone readers need. */
final class QrView extends JComponent {

	private static final long serialVersionUID = 1L;
	private static final int QUIET = 4;
	private transient boolean[][] modules;

	QrView() {
		setPreferredSize(new Dimension(280, 280));
		setMinimumSize(new Dimension(160, 160));
	}

	/** @return false when the text is too long for a QR code (nothing is shown) */
	boolean setText(String text) {
		try {
			modules = text == null ? null : LinkQr.encode(text);
		} catch (IllegalArgumentException tooLong) {
			modules = null;
		}
		repaint();
		return modules != null || text == null;
	}

	@Override
	protected void paintComponent(Graphics g) {
		if (modules == null) {
			return;
		}
		int n = modules.length + 2 * QUIET;
		int cell = Math.max(1, Math.min(getWidth(), getHeight()) / n);
		int side = cell * n;
		int x0 = (getWidth() - side) / 2;
		int y0 = (getHeight() - side) / 2;
		g.setColor(Color.WHITE);
		g.fillRect(x0, y0, side, side);
		g.setColor(Color.BLACK);
		for (int y = 0; y < modules.length; y++) {
			for (int x = 0; x < modules.length; x++) {
				if (modules[y][x]) {
					g.fillRect(x0 + (x + QUIET) * cell, y0 + (y + QUIET) * cell, cell, cell);
				}
			}
		}
	}
}
