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

import java.awt.RenderingHints;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import gui.commons.imagestudio.ImageEdit;
import gui.commons.imagestudio.MetadataStripper;

/** Decoding of the pictures a contact sends: the size is checked before the pixels are allocated (a small file can claim billions). */
final class ChatImages {

	/** About 40 megapixels: 160 MB once decoded. */
	static final long MAX_PIXELS = 40_000_000L;

	private ChatImages() {
	}

	/** @return the picture, or null when the bytes are not a picture ImageIO knows or it is too large */
	static BufferedImage decode(byte[] data) {
		if (data == null) {
			return null;
		}
		try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
			if (in == null) {
				return null;
			}
			Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
			if (!readers.hasNext()) {
				return null;
			}
			ImageReader reader = readers.next();
			try {
				reader.setInput(in, true, true);
				if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
					return null;
				}
				return reader.read(0);
			} finally {
				reader.dispose();
			}
		} catch (IOException | RuntimeException e) {
			return null;
		}
	}

	/**
	 * The profile picture to send: the file without its metadata (place, camera...) when it is a picture of at most {@code maxBytes},
	 * else a JPEG made smaller (size, then quality) until it fits. Always upright: the avatars do not read the orientation.
	 *
	 * @return the bytes, or null when the file is not a picture or cannot be made to fit
	 */
	static byte[] profilePicture(byte[] file, int maxBytes) {
		BufferedImage src = decode(file);
		if (src == null) {
			return null;
		}
		byte[] clean = withoutMetadata(file);
		if (clean != null && clean.length <= maxBytes) {
			return clean;
		}
		src = ImageEdit.upright(src, MetadataStripper.orientation(file));
		for (int dim : new int[] { 2048, 1536, 1024, 768, 512, 256 }) {
			BufferedImage scaled = fit(src, dim, dim);
			BufferedImage rgb = new BufferedImage(scaled.getWidth(), scaled.getHeight(), BufferedImage.TYPE_INT_RGB);
			Graphics2D g = rgb.createGraphics();
			g.setColor(java.awt.Color.WHITE);
			g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
			g.drawImage(scaled, 0, 0, null);
			g.dispose();
			for (float q : new float[] { 0.88f, 0.72f, 0.55f, 0.4f }) {
				byte[] out = jpeg(rgb, q);
				if (out != null && out.length <= maxBytes) {
					return out;
				}
			}
		}
		return null;
	}

	/** @return the same array when there is nothing to take away, null when the picture has to be made again: turned, damaged, or a format the cleaner does not know */
	static byte[] withoutMetadata(byte[] file) {
		MetadataStripper.Result r = MetadataStripper.process(file, new MetadataStripper.Options());
		if (!r.supported || r.damaged || r.locationLeft || MetadataStripper.orientation(file) != 1) {
			return null;
		}
		return r.changed() ? r.output : file;
	}

	private static byte[] jpeg(BufferedImage img, float quality) {
		javax.imageio.ImageWriter w = ImageIO.getImageWritersByFormatName("jpeg").next();
		try (java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
				javax.imageio.stream.ImageOutputStream out = ImageIO.createImageOutputStream(bytes)) {
			javax.imageio.ImageWriteParam p = w.getDefaultWriteParam();
			p.setCompressionMode(javax.imageio.ImageWriteParam.MODE_EXPLICIT);
			p.setCompressionQuality(quality);
			w.setOutput(out);
			w.write(null, new javax.imageio.IIOImage(img, null, null), p);
			out.flush();
			return bytes.toByteArray();
		} catch (IOException | RuntimeException e) {
			return null;
		} finally {
			w.dispose();
		}
	}

	/** The picture shrunk to fit the box (never enlarged), in steps so it stays sharp. */
	static BufferedImage fit(BufferedImage src, int maxW, int maxH) {
		double scale = Math.min(1.0, Math.min((double) maxW / src.getWidth(), (double) maxH / src.getHeight()));
		int w = Math.max(1, (int) Math.round(src.getWidth() * scale));
		int h = Math.max(1, (int) Math.round(src.getHeight() * scale));
		BufferedImage current = toArgb(src);
		while (current.getWidth() / 2 >= w && current.getHeight() / 2 >= h) {
			current = resize(current, current.getWidth() / 2, current.getHeight() / 2);
		}
		return current.getWidth() == w && current.getHeight() == h ? current : resize(current, w, h);
	}

	private static BufferedImage toArgb(BufferedImage src) {
		if (src.getType() == BufferedImage.TYPE_INT_ARGB) {
			return src;
		}
		return resize(src, src.getWidth(), src.getHeight());
	}

	private static BufferedImage resize(BufferedImage src, int w, int h) {
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		g.drawImage(src, 0, 0, w, h, null);
		g.dispose();
		return out;
	}
}
