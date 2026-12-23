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
package gui.texteditor.commons.om;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.image.BufferedImage;

import javax.swing.JFrame;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;

import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.junit.Assume;
import org.junit.Test;

/** A selection inside a very long string (a search result in a JSON on one line) must not draw text outside of the text area */
public class ClippedTokenPainterTest {

	private static final int MARGIN = 200;

	@Test
	public void aSelectionInsideALongStringStaysInTheArea() throws Exception {
		Assume.assumeFalse("needs a display server (windows are never shown)", GraphicsEnvironment.isHeadless());
		StringBuilder text = new StringBuilder("{\n\"data\": \"");
		for (int i = 0; i < 1000; i++) {
			text.append("needle").append(i).append(' ');
		}
		text.append("\" }");
		for (int i : new int[] { 100, 500, 900 }) {
			for (boolean whitespace : new boolean[] { false, true }) {
				int offset = text.indexOf("needle" + i);
				SwingUtilities.invokeAndWait(() -> check(text.toString(), offset, whitespace));
			}
		}
	}

	private static void check(String text, int offset, boolean whitespace) {
		JFrame window = new JFrame();
		try {
			ColumnTextArea area = new ColumnTextArea(false);
			area.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_JSON);
			area.setWhitespaceVisible(whitespace);
			area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 20));
			area.setText(text);
			JScrollPane scroll = new JScrollPane(area);
			window.setContentPane(scroll);
			window.setSize(700, 200);
			window.addNotify();
			window.validate();
			area.select(offset, offset + 9);
			scroll.getViewport().setViewPosition(new Point(area.modelToView(offset).x - 300, 0));
			int width = scroll.getViewport().getWidth();
			int height = scroll.getViewport().getHeight();

			// as Swing does it: one buffer for the whole window, the clip on the part to paint again
			BufferedImage image = new BufferedImage(MARGIN + width + MARGIN, height, BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			g.setColor(Color.GREEN);
			g.fillRect(0, 0, image.getWidth(), height);
			g.translate(MARGIN - area.getVisibleRect().x, 0);
			g.setClip(area.getVisibleRect());
			area.paint(g);
			g.dispose();

			int outside = 0;
			int inside = 0;
			for (int y = 0; y < height; y++) {
				for (int x = 0; x < image.getWidth(); x++) {
					if (x < MARGIN || x >= MARGIN + width) {
						outside += image.getRGB(x, y) == Color.GREEN.getRGB() ? 0 : 1;
					} else {
						inside += image.getRGB(x, y) == Color.WHITE.getRGB() ? 0 : 1;
					}
				}
			}
			assertEquals("pixels drawn outside", 0, outside);
			assertTrue("the text is drawn", inside > 1000);
		} catch (BadLocationException e) {
			throw new AssertionError(e);
		} finally {
			window.dispose();
		}
	}
}
