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
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Emoji in colour. Java draws only the outlines of a font, so an emoji would be a black and white drawing, and one made of more parts
 * (a family, a flag) would fall to pieces. The font of Windows says how each emoji is made, layer by layer: here the layers are read
 * (tables COLR and CPAL), the parts put together (GSUB) and each layer drawn in its colour. Where there is no such font
 * {@link #image} gives null and the emoji is written as any other text.
 */
final class EmojiFont {

	private static final String NAME = "Segoe UI Emoji";
	private static final int ZWJ = 0x200D;
	private static final int COLOURED = 0xFE0F;
	private static final EmojiFont FONT = load();

	private final Font font;
	private final Map<Integer, int[]> letters; // code point -> glyph, made while asked
	private final ByteBuffer cmap;
	/** First glyph -> { result, the other glyphs }, the longest first */
	private final Map<Integer, List<int[]>> joined;
	/** Glyph -> { layer glyph, colour }... */
	private final Map<Integer, int[]> layers;
	private final Map<String, BufferedImage> drawn = Collections.synchronizedMap(new LinkedHashMap<String, BufferedImage>(64, 0.75f, true) {
		private static final long serialVersionUID = 1L;

		@Override
		protected boolean removeEldestEntry(Map.Entry<String, BufferedImage> eldest) {
			return size() > 2500;
		}
	});

	private EmojiFont(Font font, ByteBuffer cmap, Map<Integer, List<int[]>> joined, Map<Integer, int[]> layers) {
		this.font = font;
		this.cmap = cmap;
		this.joined = joined;
		this.layers = layers;
		this.letters = new java.util.concurrent.ConcurrentHashMap<Integer, int[]>();
	}

	static boolean inColour() {
		return FONT != null;
	}

	/** Whether it can be drawn as one picture; without the colours, whether the letters of this PC can write it */
	static boolean draws(String emoji) {
		if (FONT != null) {
			return FONT.glyph(emoji) >= 0;
		}
		int first = emoji.codePointAt(0);
		return emoji.indexOf(ZWJ) < 0 && (first < 0x1F1E6 || first > 0x1F1FF) && emoji.indexOf(0x20E3) < 0
				&& ChatStyle.body().canDisplayUpTo(emoji.replace("\uFE0F", "")) < 0;
	}

	/** @return the emoji in a square of {@code side} pixels; null when it cannot be drawn in colour */
	static BufferedImage image(String emoji, int side) {
		return FONT == null ? null : FONT.picture(emoji, side);
	}

	static javax.swing.Icon icon(final String emoji, final int side) {
		return new javax.swing.Icon() {
			@Override
			public void paintIcon(java.awt.Component c, java.awt.Graphics g, int x, int y) {
				EmojiPicker.paint((Graphics2D) g, emoji, x + 1, y, side, c.getForeground());
			}

			@Override
			public int getIconWidth() {
				return side + 2;
			}

			@Override
			public int getIconHeight() {
				return side - side / 5; // it goes a little below the line, as the letters do
			}
		};
	}

	/** More letters than any emoji has: the longest, two people with their skins and a kiss, are 15 */
	private static final int LONGEST = 40;

	/**
	 * Where the emoji that can be drawn are in a text.
	 *
	 * @return pairs: where it begins, where it ends
	 */
	static List<int[]> find(String text) {
		List<int[]> found = new ArrayList<int[]>();
		if (FONT == null) {
			return found;
		}
		int[] looked = new int[1];
		for (int i = 0; i < text.length();) {
			int end = end(text, i, looked);
			if (looked[0] - i > LONGEST) { // nobody draws it: looking for its parts would hold the window for minutes
				i = looked[0];
				continue;
			}
			// signs as (c) are text, unless who wrote asked for the coloured ones
			boolean sign = end > i && text.codePointAt(i) < 0x203C && text.substring(i, end).indexOf(COLOURED) < 0;
			if (end > i && !sign && FONT.glyph(text.substring(i, end)) >= 0) {
				found.add(new int[] { i, end });
				i = end;
			} else {
				i += Character.charCount(text.codePointAt(i));
			}
		}
		return found;
	}

	/**
	 * Where the sequence that begins at {@code from} ends; {@code from} when it is not one.
	 *
	 * @param looked up to where there is nothing else to find in it
	 */
	private static int end(String s, int from, int[] looked) {
		int i = from;
		while (true) {
			looked[0] = i;
			int c = s.codePointAt(i);
			int next = i + Character.charCount(c);
			if (c >= 0x1F1E6 && c <= 0x1F1FF) { // a flag: two letters
				int d = next < s.length() ? s.codePointAt(next) : 0;
				if (d < 0x1F1E6 || d > 0x1F1FF) {
					return from;
				}
				looked[0] = next + 2;
				return looked[0];
			}
			boolean key = c >= '0' && c <= '9' || c == '#' || c == '*';
			if (c < 0x2000 && c != 0xA9 && c != 0xAE && !key || Character.isWhitespace(c) || c == ZWJ || c == COLOURED) {
				return i == from ? from : i - 1;
			}
			i = next;
			boolean more = true;
			boolean cap = false;
			while (more && i < s.length()) {
				int d = s.codePointAt(i);
				cap |= d == 0x20E3;
				more = d == COLOURED || d == 0x20E3 || d >= 0x1F3FB && d <= 0x1F3FF || d >= 0xE0020 && d <= 0xE007F;
				i += more ? Character.charCount(d) : 0;
			}
			if (key && !cap) {
				return from;
			}
			if (i + 1 >= s.length() || s.charAt(i) != ZWJ) {
				looked[0] = i;
				return i;
			}
			i++;
		}
	}

	// -------------------------------------------------------------------------------------------- drawing

	private BufferedImage picture(String emoji, int side) {
		String key = side + emoji;
		BufferedImage image = drawn.get(key);
		if (image == null) {
			int glyph = glyph(emoji);
			if (glyph < 0) {
				return null;
			}
			image = draw(glyph, side);
			drawn.put(key, image);
		}
		return image;
	}

	private BufferedImage draw(int glyph, int side) {
		BufferedImage out = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		try {
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			int[] parts = layers.get(glyph);
			Shape[] shapes = new Shape[parts.length / 2];
			Rectangle2D all = null;
			FontRenderContext context = new FontRenderContext(null, true, true);
			Font big = font.deriveFont(100f);
			for (int i = 0; i < shapes.length; i++) {
				GlyphVector v = big.createGlyphVector(context, new int[] { parts[2 * i] });
				shapes[i] = v.getGlyphOutline(0);
				Rectangle2D b = shapes[i].getBounds2D();
				all = all == null ? b : b.isEmpty() ? all : all.createUnion(b);
			}
			// all with the same scale, or the small ones (a dot, a sign) would become big; the few wider ones are made to fit
			double scale = Math.min(side / 125.0, 0.98 * side / Math.max(1, Math.max(all.getWidth(), all.getHeight())));
			AffineTransform to = AffineTransform.getTranslateInstance(side / 2.0, side / 2.0);
			to.scale(scale, scale);
			to.translate(-all.getCenterX(), -all.getCenterY());
			g.transform(to);
			for (int i = 0; i < shapes.length; i++) {
				g.setColor(new Color(parts[2 * i + 1], true));
				g.fill(shapes[i]);
			}
		} finally {
			g.dispose();
		}
		return out;
	}

	// ------------------------------------------------------------------------------------- from text to glyph

	/** -1 when the font has not one coloured drawing for all of it */
	private int glyph(String emoji) {
		int[] glyphs = new int[emoji.length()];
		int n = 0;
		for (int i = 0; i < emoji.length();) {
			int c = emoji.codePointAt(i);
			i += Character.charCount(c);
			if (c != COLOURED) {
				int g = letter(c);
				if (g == 0) {
					return -1;
				}
				glyphs[n++] = g;
			}
		}
		for (int at = 0; at < n;) {
			int[] join = joining(glyphs, at, n);
			if (join == null) {
				at++;
			} else {
				int gone = join.length - 1;
				glyphs[at] = join[0];
				System.arraycopy(glyphs, at + 1 + gone, glyphs, at + 1, n - at - 1 - gone);
				n -= gone;
				at = 0; // what came out can be a part of something else
			}
		}
		return n == 1 && layers.containsKey(glyphs[0]) ? glyphs[0] : -1;
	}

	private int[] joining(int[] glyphs, int at, int n) {
		List<int[]> all = joined.get(glyphs[at]);
		if (all != null) {
			for (int[] one : all) {
				boolean same = at + one.length <= n;
				for (int k = 1; same && k < one.length; k++) {
					same = glyphs[at + k] == one[k];
				}
				if (same) {
					return one;
				}
			}
		}
		return null;
	}

	private int letter(int code) {
		int[] known = letters.get(code);
		if (known == null) {
			int glyph = 0;
			int groups = cmap.getInt(12);
			for (int lo = 0, hi = groups - 1; lo <= hi;) {
				int mid = (lo + hi) >>> 1;
				int first = cmap.getInt(16 + 12 * mid);
				if (code < first) {
					hi = mid - 1;
				} else if (code > cmap.getInt(20 + 12 * mid)) {
					lo = mid + 1;
				} else {
					glyph = cmap.getInt(24 + 12 * mid) + code - first;
					break;
				}
			}
			known = new int[] { glyph };
			letters.put(code, known);
		}
		return known[0];
	}

	// ------------------------------------------------------------------------------------------- the font file

	/** Null when this PC has not the font, or it is made in a way not known here */
	private static EmojiFont load() {
		String windows = System.getenv("SystemRoot");
		File file = windows == null ? null : new File(windows, "Fonts/seguiemj.ttf");
		if (file == null || !file.isFile()) {
			return null;
		}
		try (RandomAccessFile in = new RandomAccessFile(file, "r")) {
			Font font = new Font(NAME, Font.PLAIN, 100);
			if (!NAME.equals(font.getFamily(java.util.Locale.ENGLISH))) {
				return null;
			}
			Map<String, long[]> tables = new HashMap<String, long[]>();
			ByteBuffer head = read(in, 0, 12);
			int n = head.getShort(4);
			ByteBuffer list = read(in, 12, 16 * n);
			for (int i = 0; i < n; i++) {
				byte[] tag = new byte[4];
				for (int k = 0; k < 4; k++) {
					tag[k] = list.get(16 * i + k);
				}
				tables.put(new String(tag, "ISO-8859-1"), new long[] { list.getInt(16 * i + 8) & 0xFFFFFFFFL, list.getInt(16 * i + 12) });
			}
			ByteBuffer cmap = unicode(table(in, tables, "cmap"));
			return cmap == null ? null : new EmojiFont(font, cmap, ligatures(table(in, tables, "GSUB")), layers(in, tables));
		} catch (IOException | RuntimeException e) {
			org.apache.log4j.Logger.getLogger(EmojiFont.class).info("Emoji without colours: " + e);
			return null;
		}
	}

	private static ByteBuffer table(RandomAccessFile in, Map<String, long[]> tables, String tag) throws IOException {
		long[] t = tables.get(tag);
		if (t == null) {
			throw new IOException("no table " + tag);
		}
		return read(in, t[0], (int) t[1]);
	}

	private static ByteBuffer read(RandomAccessFile in, long at, int length) throws IOException {
		if (length < 0 || at + length > in.length()) {
			throw new IOException("damaged font");
		}
		byte[] data = new byte[length];
		in.seek(at);
		in.readFully(data);
		return ByteBuffer.wrap(data);
	}

	/** The subtable with all the code points (format 12) */
	private static ByteBuffer unicode(ByteBuffer cmap) {
		for (int i = 0; i < u16(cmap, 2); i++) {
			int at = cmap.getInt(4 + 8 * i + 4);
			if (u16(cmap, at) == 12) {
				cmap.position(at);
				return cmap.slice();
			}
		}
		return null;
	}

	/** Colour of a layer: the first palette, ARGB */
	private static Map<Integer, int[]> layers(RandomAccessFile in, Map<String, long[]> tables) throws IOException {
		ByteBuffer palette = table(in, tables, "CPAL");
		int colours = palette.getInt(8);
		int shift = u16(palette, 12);
		long[] t = tables.get("COLR");
		if (t == null) {
			throw new IOException("no colours");
		}
		ByteBuffer head = read(in, t[0], 14); // only what is needed: the rest of the table is some MB
		int bases = u16(head, 2);
		ByteBuffer base = read(in, t[0] + head.getInt(4), 6 * bases);
		ByteBuffer layer = read(in, t[0] + head.getInt(8), 4 * u16(head, 12));
		Map<Integer, int[]> all = new HashMap<Integer, int[]>();
		for (int i = 0; i < bases; i++) {
			int first = u16(base, 6 * i + 2);
			int[] parts = new int[2 * u16(base, 6 * i + 4)];
			for (int k = 0; k < parts.length / 2; k++) {
				parts[2 * k] = u16(layer, 4 * (first + k));
				int c = u16(layer, 4 * (first + k) + 2);
				parts[2 * k + 1] = c == 0xFFFF ? 0xFF808080 : Integer.reverseBytes(palette.getInt(colours + 4 * (shift + c))); // BGRA
			}
			if (parts.length > 0) {
				all.put(u16(base, 6 * i), parts);
			}
		}
		if (all.isEmpty()) {
			throw new IOException("no layers");
		}
		return all;
	}

	private static Map<Integer, List<int[]>> ligatures(ByteBuffer gsub) {
		Map<Integer, List<int[]>> all = new HashMap<Integer, List<int[]>>();
		int lookups = u16(gsub, 8);
		for (int i = 0; i < u16(gsub, lookups); i++) {
			int lookup = lookups + u16(gsub, lookups + 2 + 2 * i);
			for (int k = 0; k < u16(gsub, lookup + 4); k++) {
				int type = u16(gsub, lookup);
				int sub = lookup + u16(gsub, lookup + 6 + 2 * k);
				if (type == 7) { // the same, further away in the file
					type = u16(gsub, sub + 2);
					sub += gsub.getInt(sub + 4);
				}
				if (type == 4) {
					int[] firsts = coverage(gsub, sub + u16(gsub, sub + 2));
					for (int f = 0; f < firsts.length; f++) {
						int set = sub + u16(gsub, sub + 6 + 2 * f);
						for (int l = 0; l < u16(gsub, set); l++) {
							int one = set + u16(gsub, set + 2 + 2 * l);
							int[] join = new int[u16(gsub, one + 2)];
							join[0] = u16(gsub, one);
							for (int p = 1; p < join.length; p++) {
								join[p] = u16(gsub, one + 2 + 2 * p);
							}
							all.computeIfAbsent(firsts[f], x -> new ArrayList<int[]>()).add(join);
						}
					}
				}
			}
		}
		for (List<int[]> same : all.values()) {
			same.sort((a, b) -> b.length - a.length);
		}
		return all;
	}

	private static int[] coverage(ByteBuffer b, int at) {
		int n = u16(b, at + 2);
		int[] out = new int[u16(b, at) == 1 ? n : 0];
		for (int i = 0; i < n; i++) {
			if (u16(b, at) == 1) {
				out[i] = u16(b, at + 4 + 2 * i);
			} else {
				for (int g = u16(b, at + 4 + 6 * i); g <= u16(b, at + 6 + 6 * i); g++) {
					out = Arrays.copyOf(out, out.length + 1);
					out[out.length - 1] = g;
				}
			}
		}
		return out;
	}

	private static int u16(ByteBuffer b, int at) {
		return b.getShort(at) & 0xFFFF;
	}
}
