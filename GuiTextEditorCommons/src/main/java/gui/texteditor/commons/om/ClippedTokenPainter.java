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

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.function.Supplier;

import javax.swing.text.TabExpander;

import org.fife.ui.rsyntaxtextarea.DefaultTokenPainterFactory;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.Token;
import org.fife.ui.rsyntaxtextarea.TokenPainter;

/**
 * Keeps the text inside the area being painted. To draw a token selected only in part the library replaces the clip with the bounds of
 * the selected or unselected characters: with a long token (a JSON with everything in one string) they go past the view, and the text
 * ended over the file tree. All the drawing is still done by the painter of the library.
 */
final class ClippedTokenPainter implements TokenPainter {

	private final TokenPainter painter;
	private final Supplier<Rectangle> painted;

	private ClippedTokenPainter(TokenPainter painter, Supplier<Rectangle> painted) {
		this.painter = painter;
		this.painted = painted;
	}

	/** @param painted the clip the area was asked to paint, null when it had none */
	static void install(RSyntaxTextArea area, Supplier<Rectangle> painted) {
		DefaultTokenPainterFactory library = new DefaultTokenPainterFactory();
		area.setTokenPainterFactory(textArea -> new ClippedTokenPainter(library.getTokenPainter(textArea), painted));
	}

	/** Nothing to put back: the library sets the clip again before every part, and the original one at the end */
	private Graphics2D clipped(Graphics2D g) {
		Rectangle limit = painted.get();
		if (limit != null) {
			g.clipRect(limit.x, limit.y, limit.width, limit.height);
		}
		return g;
	}

	@Override
	public float nextX(Token token, int charCount, float x, RSyntaxTextArea host, TabExpander e) {
		return painter.nextX(token, charCount, x, host, e);
	}

	@Override
	public float paint(Token token, Graphics2D g, float x, float y, RSyntaxTextArea host, TabExpander e) {
		return painter.paint(token, clipped(g), x, y, host, e);
	}

	@Override
	public float paint(Token token, Graphics2D g, float x, float y, RSyntaxTextArea host, TabExpander e, float clipStart) {
		return painter.paint(token, clipped(g), x, y, host, e, clipStart);
	}

	@Override
	public float paint(Token token, Graphics2D g, float x, float y, RSyntaxTextArea host, TabExpander e, float clipStart,
			boolean paintBG) {
		return painter.paint(token, clipped(g), x, y, host, e, clipStart, paintBG);
	}

	@Override
	public float paintSelected(Token token, Graphics2D g, float x, float y, RSyntaxTextArea host, TabExpander e, boolean useSTC) {
		return painter.paintSelected(token, clipped(g), x, y, host, e, useSTC);
	}

	@Override
	public float paintSelected(Token token, Graphics2D g, float x, float y, RSyntaxTextArea host, TabExpander e, float clipStart,
			boolean useSTC) {
		return painter.paintSelected(token, clipped(g), x, y, host, e, clipStart, useSTC);
	}
}
