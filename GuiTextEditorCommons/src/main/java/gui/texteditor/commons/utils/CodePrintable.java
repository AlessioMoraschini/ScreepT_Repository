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
package gui.texteditor.commons.utils;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.print.PageFormat;
import java.awt.print.Printable;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.Style;
import org.fife.ui.rsyntaxtextarea.Token;

/** Pages of a text with the colors of its language: long lines are wrapped at the spaces, an optional header and footer are centered */
final class CodePrintable implements Printable {

	/** Some text with one color and one font */
	private static final class Piece {
		final String text;
		final Color color;
		final Font font;

		Piece(String text, Color color, Font font) {
			this.text = text;
			this.color = color;
			this.font = font;
		}

		double width(FontRenderContext context) {
			return font.getStringBounds(text, context).getWidth();
		}
	}

	private final Font font;
	private final MessageFormat header;
	private final MessageFormat footer;
	/** The text, read once: the pages can be drawn by another thread */
	private final List<List<Piece>> lines = new ArrayList<List<Piece>>();
	/** The lines wrapped for the width of the page */
	private List<List<Piece>> rows;
	private double rowsWidth = -1;

	CodePrintable(RSyntaxTextArea source, MessageFormat header, MessageFormat footer) {
		this.font = source.getFont();
		this.header = header;
		this.footer = footer;
		for (int i = 0; i < source.getLineCount(); i++) {
			lines.add(read(source, i));
		}
	}

	private List<Piece> read(RSyntaxTextArea source, int line) {
		List<Piece> pieces = new ArrayList<Piece>();
		int column = 0;
		for (Token t = source.getTokenListForLine(line); t != null && t.isPaintable(); t = t.getNextToken()) {
			StringBuilder text = new StringBuilder();
			for (char c : t.getLexeme().toCharArray()) {
				int blanks = c == '\t' ? source.getTabSize() - column % source.getTabSize() : 1;
				for (int i = 0; i < blanks; i++) {
					text.append(c == '\t' ? ' ' : c);
				}
				column += blanks;
			}
			Style style = source.getSyntaxScheme().getStyle(t.getType());
			Color color = style == null || style.foreground == null ? source.getForeground() : style.foreground;
			pieces.add(new Piece(text.toString(), color, style == null || style.font == null ? font : font.deriveFont(style.font.getStyle())));
		}
		return pieces;
	}

	@Override
	public int print(Graphics graphics, PageFormat page, int index) {
		Graphics2D g = (Graphics2D) graphics;
		g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
		FontRenderContext context = g.getFontRenderContext();
		double width = page.getImageableWidth();
		if (rows == null || rowsWidth != width) {
			rows = new ArrayList<List<Piece>>();
			for (List<Piece> line : lines) {
				wrap(line, width, context);
			}
			rowsWidth = width;
		}
		float rowHeight = font.getLineMetrics("Ag", context).getHeight();
		float ascent = font.getLineMetrics("Ag", context).getAscent();
		// two rows for the header and two for the footer: the text and an empty one
		double top = page.getImageableY() + (header == null ? 0 : 2 * rowHeight);
		double bottom = page.getImageableY() + page.getImageableHeight() - (footer == null ? 0 : 2 * rowHeight);
		int perPage = Math.max(1, (int) ((bottom - top) / rowHeight));
		int first = index * perPage;
		if (first >= rows.size()) {
			return NO_SUCH_PAGE;
		}
		for (int i = first; i < Math.min(rows.size(), first + perPage); i++) {
			float x = (float) page.getImageableX();
			float y = (float) top + (i - first) * rowHeight + ascent;
			for (Piece piece : rows.get(i)) {
				g.setColor(piece.color);
				g.setFont(piece.font);
				g.drawString(piece.text, x, y);
				x += piece.width(context);
			}
		}
		Object[] number = { Integer.valueOf(index + 1) };
		if (header != null) {
			center(g, page, header.format(number), font.deriveFont(Font.BOLD), page.getImageableY() + ascent);
		}
		if (footer != null) {
			center(g, page, footer.format(number), font, page.getImageableY() + page.getImageableHeight() - rowHeight + ascent);
		}
		return PAGE_EXISTS;
	}

	private static void center(Graphics2D g, PageFormat page, String text, Font font, double y) {
		double width = font.getStringBounds(text, g.getFontRenderContext()).getWidth();
		g.setColor(Color.BLACK);
		g.setFont(font);
		g.drawString(text, (float) (page.getImageableX() + Math.max(0, (page.getImageableWidth() - width) / 2)), (float) y);
	}

	/** Adds the rows of a line: it breaks after a space, or anywhere if a word is longer than the page */
	private void wrap(List<Piece> line, double width, FontRenderContext context) {
		List<Piece> row = new ArrayList<Piece>();
		double used = 0;
		for (Piece piece : words(line)) {
			double w = piece.width(context);
			// the blanks at the end of a row can go over the margin, nobody sees them
			if (used + w > width && !row.isEmpty() && !piece.text.trim().isEmpty()) {
				rows.add(row);
				row = new ArrayList<Piece>();
				used = 0;
			}
			while (w > width && piece.text.length() > 1 && !piece.text.trim().isEmpty()) {
				int fits = fitting(piece, width, context);
				row.add(new Piece(piece.text.substring(0, fits), piece.color, piece.font));
				rows.add(row);
				row = new ArrayList<Piece>();
				piece = new Piece(piece.text.substring(fits), piece.color, piece.font);
				w = piece.width(context);
			}
			row.add(piece);
			used += w;
		}
		rows.add(row);
	}

	/** Every word on its own, and the blanks between them */
	private static List<Piece> words(List<Piece> line) {
		List<Piece> words = new ArrayList<Piece>();
		for (Piece piece : line) {
			for (String word : piece.text.split("(?<= )(?=[^ ])|(?<=[^ ])(?= )")) {
				words.add(new Piece(word, piece.color, piece.font));
			}
		}
		return words;
	}

	/** How many characters of the piece fit in the width, at least one; a pair (emoji) is never cut in two */
	private static int fitting(Piece piece, double width, FontRenderContext context) {
		int low = 1;
		int high = piece.text.length() - 1;
		while (low < high) {
			int middle = (low + high + 1) / 2;
			if (piece.font.getStringBounds(piece.text, 0, middle, context).getWidth() <= width) {
				low = middle;
			} else {
				high = middle - 1;
			}
		}
		if (Character.isHighSurrogate(piece.text.charAt(low - 1))) {
			low = low > 1 ? low - 1 : 2;
		}
		return low;
	}
}
