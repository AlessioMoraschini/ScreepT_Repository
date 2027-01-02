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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import javax.imageio.ImageIO;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import screept.crypter.engine.Identity;
import screept.crypter.link.LinkSessionManager;

/** The profile picture: it goes to every contact, so never with the place where it was taken. */
public class ChatImagesTest {

	@Rule
	public final TemporaryFolder dir = new TemporaryFolder();

	private static final int MAX = 1024 * 1024;

	/** 300x200, the left half red and the right half blue */
	private static byte[] picture(String format) throws Exception {
		BufferedImage image = new BufferedImage(300, 200, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.setColor(Color.RED);
		g.fillRect(0, 0, 150, 200);
		g.setColor(Color.BLUE);
		g.fillRect(150, 0, 150, 200);
		g.dispose();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		assertTrue(ImageIO.write(image, format, out));
		return out.toByteArray();
	}

	/** The same as a JPEG of a phone: orientation, a text, and the latitude */
	private static byte[] photo(int orientation) throws Exception {
		ByteArrayOutputStream tiff = new ByteArrayOutputStream();
		DataOutputStream d = new DataOutputStream(tiff);
		d.writeBytes("MM");
		d.writeShort(42);
		d.writeInt(8);
		d.writeShort(2);
		d.writeShort(0x0112);
		d.writeShort(3);
		d.writeInt(1);
		d.writeShort(orientation);
		d.writeShort(0);
		d.writeShort(0x8825);
		d.writeShort(4);
		d.writeInt(1);
		d.writeInt(38);
		d.writeInt(0);
		d.writeShort(2);
		d.writeShort(1);
		d.writeShort(2);
		d.writeInt(2);
		d.writeBytes("N\0\0\0");
		d.writeShort(2);
		d.writeShort(5);
		d.writeInt(3);
		d.writeInt(68);
		d.writeInt(0);
		for (int v : new int[] { 45, 1, 38, 1, 57, 1 }) {
			d.writeInt(v);
		}
		d.writeBytes("SECRETO");
		byte[] jpeg = picture("jpg");
		ByteArrayOutputStream file = new ByteArrayOutputStream();
		DataOutputStream f = new DataOutputStream(file);
		f.write(jpeg, 0, 2);
		f.writeShort(0xFFE1);
		f.writeShort(tiff.size() + 8);
		f.writeBytes("Exif\0\0");
		f.write(tiff.toByteArray());
		f.write(jpeg, 2, jpeg.length - 2);
		return file.toByteArray();
	}

	private static boolean has(byte[] data, String text) {
		return new String(data, StandardCharsets.ISO_8859_1).contains(text);
	}

	private static BufferedImage read(byte[] data) throws Exception {
		return ImageIO.read(new ByteArrayInputStream(data));
	}

	@Test
	public void aSmallPhotoLeavesWithoutThePlace() throws Exception {
		byte[] photo = photo(1);
		byte[] out = ChatImages.profilePicture(photo, MAX);
		assertFalse("the EXIF with the GPS", has(out, "Exif") || has(out, "SECRETO"));
		BufferedImage a = read(photo);
		BufferedImage b = read(out);
		for (int x = 0; x < 300; x += 7) {
			assertEquals("not compressed again", a.getRGB(x, 100), b.getRGB(x, 100));
		}
	}

	@Test
	public void aTurnedPhotoIsSentUpright() throws Exception {
		for (int max : new int[] { MAX, photo(6).length - 1 }) { // as it is, and made smaller
			byte[] out = ChatImages.profilePicture(photo(6), max);
			assertFalse(has(out, "SECRETO"));
			BufferedImage b = read(out);
			assertTrue(b.getWidth() + "x" + b.getHeight(), b.getHeight() > b.getWidth());
			assertTrue("red above", (b.getRGB(b.getWidth() / 2, 10) >> 16 & 0xff) > 200);
			assertTrue("blue below", (b.getRGB(b.getWidth() / 2, b.getHeight() - 10) & 0xff) > 200);
		}
	}

	@Test
	public void aPictureWithNothingToHideStaysTheSame() throws Exception {
		for (String format : new String[] { "jpg", "png", "gif", "bmp" }) {
			byte[] file = picture(format);
			byte[] out = ChatImages.profilePicture(file, MAX);
			assertTrue(format, Arrays.equals(file, out) || format.equals("jpg"));
			assertSame(format + ": a second time there is nothing to do", out, ChatImages.profilePicture(out, MAX));
		}
		byte[] cleaned = ChatImages.profilePicture(photo(6), MAX);
		assertSame(cleaned, ChatImages.profilePicture(cleaned, MAX));
	}

	@Test
	public void formatsTheCleanerDoesNotKnowAreMadeAgain() throws Exception {
		BufferedImage image = new BufferedImage(40, 20, BufferedImage.TYPE_BYTE_BINARY);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		assertTrue(ImageIO.write(image, "wbmp", out));
		byte[] sent = ChatImages.profilePicture(out.toByteArray(), MAX);
		assertEquals("JPEG", 0xFF, sent[0] & 0xff);
		assertEquals(40, read(sent).getWidth());
	}

	/** One chosen before the cleaning: cleaned at the start, once, and kept in the state */
	@Test
	public void aPictureChosenBeforeIsCleanedOnce() throws Exception {
		Identity id = Identity.generate();
		File state = new File(dir.getRoot(), "me.state");
		LinkSessionManager m = new LinkSessionManager(id, state, "127.0.0.1", 0, new LinkSessionManager.Events() {
		});
		byte[] clean;
		try {
			m.saveServerSettings("", "", "", false); // the default one is the real server
			LinkChatFrame.cleanOldPicture(m); // none: nothing to do
			assertNull(m.profileAvatar());
			m.setProfile("Alice", photo(6));
			LinkChatFrame.cleanOldPicture(m);
			clean = m.profileAvatar();
			assertFalse(has(clean, "SECRETO"));
			assertEquals("Alice", m.profileName());
			LinkChatFrame.cleanOldPicture(m);
			assertTrue("made again only once", Arrays.equals(clean, m.profileAvatar()));
		} finally {
			m.close();
		}
		m = new LinkSessionManager(id, state, "127.0.0.1", 0, new LinkSessionManager.Events() {
		});
		try {
			assertTrue(Arrays.equals(clean, m.profileAvatar()));
		} finally {
			m.close();
		}
	}

	@Test
	public void whatIsNotAPictureIsRefused() {
		assertNull(ChatImages.profilePicture("not a picture".getBytes(StandardCharsets.US_ASCII), MAX));
		assertNull(ChatImages.profilePicture(null, MAX));
	}
}
