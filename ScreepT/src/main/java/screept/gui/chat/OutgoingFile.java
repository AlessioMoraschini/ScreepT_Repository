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

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Locale;
import java.util.UUID;

import javax.imageio.ImageIO;

import gui.commons.imagestudio.ImageEdit;
import gui.commons.imagestudio.ImageSettings;
import gui.commons.imagestudio.MetadataStripper;
import screept.crypter.link.LinkVideo;

/** A file chosen to be sent, and how it leaves: as it is, or smaller, changed, without what the camera wrote in it. */
final class OutgoingFile {

	enum Kind {
		PICTURE, VIDEO,
		/** A picture of a kind that cannot be opened here: it can only leave as it is, or without what is written in it */
		PHOTO,
		OTHER
	}

	/** The longest side; 0 = as it is. The same as on Android */
	static final int[] SIDES = { 0, 2560, 1600, 1024 };
	/** Of the JPEG; 0 = as it is */
	static final int[] QUALITIES = { 0, 90, 75, 55 };

	/** What was written in it could not be taken out */
	static final class NotCleaned extends IOException {
		private static final long serialVersionUID = 1L;
	}

	static final class Ready {
		final String name;
		final byte[] data;

		Ready(String name, byte[] data) {
			this.name = name;
			this.data = data;
		}
	}

	final File file;
	final Kind kind;
	/** How it has to leave. Choosing never waits for a file being made, and who sends always gets the last choice */
	private static final class Choice {
		final BufferedImage edited;
		final int side;
		final int quality;
		final boolean clean;

		Choice(BufferedImage edited, int side, int quality, boolean clean) {
			this.edited = edited;
			this.side = side;
			this.quality = quality;
			this.clean = clean;
		}
	}

	/** Clean until somebody says otherwise: what is forgotten must not tell where a photo was taken */
	private volatile Choice wanted = new Choice(null, 0, 0, true);
	/** Made once for the same choice: first to say how big it will be, then to send it */
	private Ready ready;
	private Choice madeFor;
	private volatile long size;

	OutgoingFile(File file) {
		this.file = file;
		this.kind = kindOf(file);
	}

	private static Kind kindOf(File file) {
		String name = file.getName().toLowerCase(Locale.ROOT);
		return ImageEdit.isImageFile(file) ? Kind.PICTURE
				: name.matches(".*\\.(heic|heif|hif|avif|webp|jxl|jp2|tiff?|dng|cr2|cr3|crw|nef|nrw|arw|srf|sr2|orf|rw2|raf|pef|srw|x3f|rwl|3fr|iiq|erf|mef|mos|kdc|dcr|insp)") ? Kind.PHOTO
				: name.matches(".*\\.(mp4|m4v|mov|3gp|3g2|mkv|webm|avi|wmv|mpg|mpeg|mts)") ? Kind.VIDEO : Kind.OTHER;
	}

	void choose(int side, int quality, boolean clean) {
		Choice now = wanted;
		if (side != now.side || quality != now.quality || clean != now.clean) {
			wanted = new Choice(now.edited, side, quality, clean);
			size = 0;
		}
	}

	void edited(BufferedImage image) {
		Choice now = wanted;
		wanted = new Choice(image, now.side, now.quality, now.clean);
		size = 0;
	}

	/** How big it is now, as far as it is known */
	long size() {
		long known = size;
		return known == 0 ? file.length() : known;
	}

	/** What leaves; it can take a while */
	synchronized Ready ready() throws IOException {
		for (Choice now = wanted; ready == null || madeFor != now; now = wanted) {
			ready = null;
			try {
				ready = make(now);
			} catch (RuntimeException | OutOfMemoryError e) { // a broken picture, or too big for the memory
				throw new IOException(e.toString());
			}
			madeFor = now;
			size = ready.data.length;
		}
		return ready;
	}

	private Ready make(Choice c) throws IOException {
		byte[] data = Files.readAllBytes(file.toPath());
		if (kind == Kind.VIDEO && c.clean) {
			byte[] safe = LinkVideo.clean(data);
			if (safe == null) {
				throw new NotCleaned();
			}
			return new Ready(fresh("video") + extension(), safe);
		}
		if (kind == Kind.PHOTO && c.clean) {
			MetadataStripper.Result r = MetadataStripper.process(data, new MetadataStripper.Options());
			if (!r.supported) {
				throw new NotCleaned();
			}
			return new Ready(fresh("photo") + extension(), r.changed() ? r.output : data);
		}
		if (kind != Kind.PICTURE) {
			return new Ready(file.getName(), data);
		}
		boolean gif = data.length > 3 && data[0] == 'G' && data[1] == 'I' && data[2] == 'F'; // it can move: made again it would stop
		if (c.edited == null && (gif || c.side == 0 && c.quality == 0)) {
			return c.clean ? cleaned(data, c) : new Ready(file.getName(), data);
		}
		return made(data, c);
	}

	private Ready cleaned(byte[] data, Choice c) throws IOException {
		MetadataStripper.Result r = MetadataStripper.process(data, new MetadataStripper.Options());
		return r.supported ? new Ready(fresh("photo") + extension(), r.changed() ? r.output : data) : made(data, c);
	}

	private Ready made(byte[] data, Choice c) throws IOException {
		BufferedImage source = c.edited;
		if (source == null) {
			source = ImageIO.read(new ByteArrayInputStream(data));
			source = source == null ? ImageEdit.read(file) : ImageEdit.upright(source, MetadataStripper.orientation(data));
			if (source == null) {
				throw new NotCleaned();
			}
		}
		if (c.side > 0) {
			source = ChatImages.fit(source, c.side, c.side);
		}
		ImageSettings s = new ImageSettings();
		s.quality = c.quality == 0 ? 92 : c.quality;
		s.format = c.quality == 0 && source.getColorModel().hasAlpha() && transparent(source) ? "png" : "jpg";
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageEdit.write(source, out, s);
		if (c.edited == null && out.size() >= data.length) { // it was already smaller than this
			if (!c.clean) {
				return new Ready(file.getName(), data);
			}
			MetadataStripper.Result r = MetadataStripper.process(data, new MetadataStripper.Options());
			byte[] safe = r.changed() ? r.output : data;
			if (r.supported && safe.length <= out.size()) {
				return new Ready(fresh("photo") + extension(), safe);
			}
		}
		return new Ready((c.clean ? fresh("photo") : file.getName().replaceFirst("\\.[^.]*$", "")) + "." + s.format, out.toByteArray());
	}

	private static boolean transparent(BufferedImage image) {
		int[] row = new int[image.getWidth()];
		for (int y = 0; y < image.getHeight(); y++) {
			image.getRGB(0, y, row.length, 1, row, 0, row.length);
			for (int p : row) {
				if (p >>> 24 != 0xFF) {
					return true;
				}
			}
		}
		return false;
	}

	private static String fresh(String what) {
		return what + "-" + UUID.randomUUID().toString().substring(0, 6);
	}

	private String extension() {
		String name = file.getName();
		int dot = name.lastIndexOf('.');
		return dot < 0 ? "" : name.substring(dot).toLowerCase(Locale.ROOT);
	}
}
