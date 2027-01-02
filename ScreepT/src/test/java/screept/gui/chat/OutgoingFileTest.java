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

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.util.List;

import javax.imageio.ImageIO;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.commons.imagestudio.ImageSettings;
import screept.gui.GuiTestSupport;

/** How the files leave, and the emoji in colour. */
public class OutgoingFileTest {

	@Rule
	public final TemporaryFolder dir = new TemporaryFolder();

	private static final EmojiPicker.Memory NONE = new EmojiPicker.Memory() {
		@Override
		public String get(String name) {
			return "";
		}

		@Override
		public void set(String name, String value) {
			// nothing to remember
		}
	};

	private static void press(java.awt.Container root, String id) {
		for (java.awt.Component c : root.getComponents()) {
			if (c instanceof javax.swing.JButton && various.common.light.i18n.I18n.t(id).equals(((javax.swing.JButton) c).getText())) {
				((javax.swing.JButton) c).doClick(0);
			} else if (c instanceof java.awt.Container) {
				press((java.awt.Container) c, id);
			}
		}
	}

	@Test
	public void sendPressedAtOnceSendsWhatIsChosen() throws Exception {
		Assume.assumeFalse(java.awt.GraphicsEnvironment.isHeadless());
		for (final int size : new int[] { 0, 3 }) {
			File f = size == 0 ? photo() : new File(dir.getRoot(), "IMG_20270101_Dalmine.jpg");
			SendFilesDialog s = GuiTestSupport.edt(() -> {
				SendFilesDialog d = new SendFilesDialog(null, "Bob", java.util.Arrays.asList(f), NONE);
				if (size > 0) {
					((javax.swing.JComboBox<?>) GuiTestSupport.get(d, "size")).setSelectedIndex(size);
				}
				press(d.dialog().getContentPane(), "chat.send");
				return d;
			});
			OutgoingFile.Ready r = s.files().get(0).ready();
			assertTrue(r.name, r.name.matches("photo-[0-9a-f]{6}\\.jpg"));
			assertFalse(text(r.data).contains("SECRETO"));
			assertEquals(size == 0 ? 1200 : 683, ImageIO.read(new ByteArrayInputStream(r.data)).getWidth());
		}
	}

	@Test
	public void editsNotYetAppliedLeaveToo() throws Exception {
		Assume.assumeFalse(java.awt.GraphicsEnvironment.isHeadless());
		File f = photo();
		SendFilesDialog s = GuiTestSupport.edt(() -> new SendFilesDialog(null, "Bob", java.util.Arrays.asList(f), NONE));
		javax.swing.JDialog e = GuiTestSupport.edt(() -> s.editor(s.files().get(0)));
		gui.commons.imagestudio.ImageStudioPanel studio = GuiTestSupport.edt(() -> (gui.commons.imagestudio.ImageStudioPanel) ((java.awt.BorderLayout) e.getContentPane().getLayout())
				.getLayoutComponent(java.awt.BorderLayout.CENTER));
		for (int i = 0; i < 200 && GuiTestSupport.edt(() -> studio.currentResult()) == null; i++) {
			Thread.sleep(50);
		}
		assertEquals("seen upright", 800, (int) GuiTestSupport.edt(() -> studio.currentResult().getWidth()));
		GuiTestSupport.edt(() -> {
			((ImageSettings) GuiTestSupport.get(studio, "settings")).rotation = 90;
			press(e.getContentPane(), "chat.send_use");
			return null;
		});
		BufferedImage sent = ImageIO.read(new ByteArrayInputStream(s.files().get(0).ready().data));
		assertEquals(1200, sent.getWidth());
		assertEquals(800, sent.getHeight());
		GuiTestSupport.edt(() -> {
			s.dialog().dispose();
			return null;
		});
	}

	/** 1200 x 800, red on the left; with an EXIF that says "turn it by 90 degrees" and a name of a camera */
	private File photo() throws Exception {
		BufferedImage image = new BufferedImage(1200, 800, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.setColor(Color.BLUE);
		g.fillRect(0, 0, 1200, 800);
		g.setColor(Color.RED);
		g.fillRect(0, 0, 600, 800);
		g.dispose();
		ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
		ImageIO.write(image, "jpg", jpeg);
		byte[] plain = jpeg.toByteArray();
		byte[] exif = ("Exif\0\0MM\0*\0\0\0\b\0\2\1\17\0\2\0\0\0\b\0\0\0&\1\22\0\3\0\0\0\1\0\6\0\0\0\0\0\0SECRETO\0").getBytes("ISO-8859-1");
		ByteArrayOutputStream all = new ByteArrayOutputStream();
		all.write(plain, 0, 2);
		all.write(new byte[] { (byte) 0xFF, (byte) 0xE1, 0, (byte) (exif.length + 2) });
		all.write(exif);
		all.write(plain, 2, plain.length - 2);
		File f = dir.newFile("IMG_20270101_Dalmine.jpg");
		Files.write(f.toPath(), all.toByteArray());
		return f;
	}

	private static String text(byte[] data) throws Exception {
		return new String(data, "ISO-8859-1");
	}

	@Test
	public void thePhotoLeavesWithoutWhatTheCameraWrote() throws Exception {
		File f = photo();
		OutgoingFile out = new OutgoingFile(f);
		out.choose(0, 0, true);
		assertEquals(OutgoingFile.Kind.PICTURE, out.kind);
		assertTrue(out.ready().name, out.ready().name.matches("photo-[0-9a-f]{6}\\.jpg"));
		assertFalse(text(out.ready().data).contains("SECRETO"));
		assertTrue(text(Files.readAllBytes(f.toPath())).contains("SECRETO"));
		assertEquals("still says how it has to be turned", 6, gui.commons.imagestudio.MetadataStripper.orientation(out.ready().data));
		assertEquals("read upright", 800, gui.commons.imagestudio.ImageEdit.read(f).getWidth());
		out.choose(0, 0, false);
		assertEquals(f.getName(), out.ready().name);
		assertArrayEquals(Files.readAllBytes(f.toPath()), out.ready().data);
	}

	@Test
	public void smallerAndStillUpright() throws Exception {
		OutgoingFile out = new OutgoingFile(photo());
		out.choose(1024, 55, true);
		BufferedImage small = ImageIO.read(new ByteArrayInputStream(out.ready().data));
		assertEquals(1024, small.getHeight()); // it was lying on its side
		assertEquals(683, small.getWidth());
		assertTrue("red is above", new Color(small.getRGB(300, 100)).getRed() > 200);
		assertTrue("blue is below", new Color(small.getRGB(300, 900)).getBlue() > 200);
		assertFalse(text(out.ready().data).contains("SECRETO"));
		assertTrue(out.size() < out.file.length());
	}

	@Test
	public void theEditedPictureIsTheOneThatLeaves() throws Exception {
		OutgoingFile out = new OutgoingFile(photo());
		BufferedImage mine = new BufferedImage(50, 40, BufferedImage.TYPE_INT_ARGB);
		mine.setRGB(5, 5, 0xFF00FF00);
		out.edited(mine);
		out.choose(0, 0, true);
		assertTrue(out.ready().name, out.ready().name.endsWith(".png")); // it can be seen through
		BufferedImage back = ImageIO.read(new ByteArrayInputStream(out.ready().data));
		assertEquals(50, back.getWidth());
		assertEquals(0xFF00FF00, back.getRGB(5, 5));
	}

	@Test
	public void whatCannotBeCleanedDoesNotLeave() throws Exception {
		File f = dir.newFile("film.avi");
		Files.write(f.toPath(), "not a film we can read".getBytes("UTF-8"));
		OutgoingFile out = new OutgoingFile(f);
		out.choose(0, 0, true);
		try {
			out.ready();
			fail("it left");
		} catch (OutgoingFile.NotCleaned expected) {
			// right
		}
		out.choose(0, 0, false);
		assertEquals("film.avi", out.ready().name);
		File doc = dir.newFile("note.txt");
		Files.write(doc.toPath(), "hello".getBytes("UTF-8"));
		OutgoingFile plain = new OutgoingFile(doc);
		plain.choose(1024, 55, true);
		assertEquals("note.txt", plain.ready().name);
		assertEquals("hello", text(plain.ready().data));
	}

	/** Kinds that cannot be opened here: cleaned when it is known how, never sent as if they were clean */
	@Test
	public void photosOfOtherKindsAreCleanedOrStay() throws Exception {
		for (String name : new String[] { "a.heic", "a.HEIF", "a.webp", "a.dng", "a.avif" }) {
			File f = dir.newFile(name);
			Files.write(f.toPath(), "not something we can read".getBytes("UTF-8"));
			OutgoingFile out = new OutgoingFile(f);
			assertEquals(name, OutgoingFile.Kind.PHOTO, out.kind);
			out.choose(0, 0, true);
			try {
				out.ready();
				fail(name + " left");
			} catch (OutgoingFile.NotCleaned expected) {
				// right
			}
			out.choose(0, 0, false);
			assertEquals(name, out.ready().name);
		}
		byte[] exif = "MM\0*\0\0\0\bSECRETO!".getBytes("ISO-8859-1");
		java.nio.ByteBuffer webp = java.nio.ByteBuffer.allocate(12 + 18 + 8 + exif.length + 18).order(java.nio.ByteOrder.LITTLE_ENDIAN);
		webp.put("RIFF".getBytes("ISO-8859-1")).putInt(webp.capacity() - 8).put("WEBP".getBytes("ISO-8859-1"));
		webp.put("VP8X".getBytes("ISO-8859-1")).putInt(10).put(new byte[] { 8, 0, 0, 0, 0, 0, 0, 0, 0, 0 });
		webp.put("VP8L".getBytes("ISO-8859-1")).putInt(10).put(new byte[] { 0x2F, 1, 2, 3, 4, 5, 6, 7, 8, 9 });
		webp.put("EXIF".getBytes("ISO-8859-1")).putInt(exif.length).put(exif);
		File f = dir.newFile("IMG_Dalmine.webp");
		Files.write(f.toPath(), webp.array());
		OutgoingFile out = new OutgoingFile(f);
		out.choose(0, 0, true);
		assertTrue(out.ready().name, out.ready().name.matches("photo-[0-9a-f]{6}\\.webp"));
		assertFalse(text(out.ready().data).contains("SECRETO"));
	}

	/** One text of a contact must not hold the window, now and each time the chat is opened */
	@Test(timeout = 5000)
	public void aChainOfEmojiWithoutEndIsPlainText() {
		Assume.assumeTrue("only with the font of Windows", EmojiFont.inColour());
		StringBuilder chain = new StringBuilder("hi ");
		while (chain.length() < 8000) {
			chain.append("\uD83D\uDC4D\u200D");
		}
		List<int[]> found = EmojiFont.find(chain + " \uD83D\uDC4D");
		assertEquals(1, found.size()); // the one after
		while (chain.length() < 19800) {
			chain.append("\uD83D\uDC4D\u200D");
		}
		for (int i = 0; i < 30; i++) { // the window asks each time it draws
			assertEquals(0, EmojiFont.find(chain + "5").size());
			assertEquals(1, EmojiFont.find(chain + "\uD83C\uDDEE \uD83D\uDC4D").size());
		}
	}

	@Test
	public void emojiAreFoundInTheTextAndDrawnInColour() {
		Assume.assumeTrue("only with the font of Windows", EmojiFont.inColour());
		String wave = "\uD83D\uDC4B\uD83C\uDFFD";
		String artist = "\uD83D\uDC69\u200D\uD83C\uDFA8";
		String text = "hi " + wave + artist + " 5 \u00A9 \u2764\uFE0F!";
		List<int[]> found = EmojiFont.find(text);
		assertEquals(3, found.size());
		assertEquals(wave, text.substring(found.get(0)[0], found.get(0)[1]));
		assertEquals(artist, text.substring(found.get(1)[0], found.get(1)[1]));
		assertEquals("\u2764\uFE0F", text.substring(found.get(2)[0], found.get(2)[1]));
		for (String broken : new String[] { "", "\u200D", "\uFE0F", "\uD83D", "\uD83C\uDDEE", "\u200D\u200D\uD83D\uDC4B\u200D", "1\uFE0F", "\uD83D\uDC4B\u200Dx" }) {
			EmojiFont.find(broken); // whatever a contact writes, it does not break
		}
		BufferedImage heart = EmojiFont.image("\u2764\uFE0F", 40);
		Color middle = new Color(heart.getRGB(20, 20), true);
		assertTrue("a red heart: " + middle, middle.getAlpha() == 255 && middle.getRed() > 180 && middle.getBlue() < 120);
	}
}
