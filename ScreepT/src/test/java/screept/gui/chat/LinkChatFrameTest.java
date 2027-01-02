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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Constructor;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

import javax.imageio.ImageIO;
import javax.swing.DefaultListModel;
import javax.swing.JFrame;
import javax.swing.JPasswordField;
import javax.swing.JTextArea;

import org.junit.Assume;
import org.junit.Test;

import screept.crypter.engine.Identity;
import screept.crypter.link.LinkContact;
import screept.crypter.link.LinkInvite;
import screept.crypter.link.LinkSessionManager;
import screept.gui.GuiTestSupport;
import screept.gui.panels.crypter.KeysDialog;

/** The chat window with a real manager and a second one playing the contact, over 127.0.0.1; no window is shown. */
public class LinkChatFrameTest {

	private static void waitFor(String what, Callable<Boolean> condition) throws Exception {
		long end = System.currentTimeMillis() + 20000;
		while (System.currentTimeMillis() < end) {
			if (GuiTestSupport.edt(condition)) {
				return;
			}
			Thread.sleep(50);
		}
		throw new AssertionError("Timed out waiting for " + what);
	}

	/** The name of the Windows account often is the real one: a group never gets it unless it is typed */
	@Test
	public void theAccountOfThePcIsNeverTheNameInAGroup() {
		String account = System.getProperty("user.name");
		javax.swing.JTextField field = LinkChatFrame.groupNameField("");
		assertEquals("", field.getText());
		assertEquals(various.common.light.i18n.I18n.t("chat.anonymous"), LinkChatFrame.groupNameOf(field));
		assertFalse(LinkChatFrame.groupNameOf(field).equals(account));
		assertEquals("Lina", LinkChatFrame.groupNameOf(LinkChatFrame.groupNameField(" Lina ")));
	}

	@Test
	public void markdownKnowsBoldItalicAndCodeAndLeavesTheRestAlone() {
		List<ChatMarkdown.Run> runs = ChatMarkdown.parse("a **b** *c* `d` 2*3 <b>x</b> **");
		StringBuilder plain = new StringBuilder();
		for (ChatMarkdown.Run r : runs) {
			plain.append(r.text);
		}
		assertEquals("a b c d 2*3 <b>x</b> **", plain.toString());
		assertTrue(runs.get(1).bold && runs.get(3).italic && runs.get(5).code);
		assertEquals(1, ChatMarkdown.parse("no markup here").size());
		assertEquals("*", ChatMarkdown.parse("*").get(0).text);
	}

	@Test(timeout = 120000)
	public void unlockInviteReceiveAndSend() throws Exception {
		Assume.assumeFalse("needs a display server (windows are never shown)", GraphicsEnvironment.isHeadless());
		File dir = Files.createTempDirectory("chatframe").toFile();
		String old = System.getProperty(KeysDialog.FOLDER_PROPERTY);
		System.setProperty(KeysDialog.FOLDER_PROPERTY, dir.getPath());
		LinkSessionManager bob = null;
		JFrame frame = null;
		try {
			Identity me = Identity.generate();
			me.save(KeysDialog.identityFile(), "correct horse".toCharArray());

			if (System.getProperty("chat.png") != null) {
				javax.swing.UIManager.setLookAndFeel("gui.commons.guistyle.laf.ScreepTDarkLaf");
			}
			Constructor<?> ctor = Class.forName("screept.gui.chat.LinkChatFrame").getDeclaredConstructor();
			ctor.setAccessible(true);
			final JFrame f = (JFrame) GuiTestSupport.edt(() -> ctor.newInstance());
			frame = f;
			GuiTestSupport.edt(() -> {
				f.pack();
				return null;
			});
			// wrong password first: nothing starts
			GuiTestSupport.edt(() -> {
				((JPasswordField) GuiTestSupport.get(f, "password")).setText("wrong");
				return null;
			});
			GuiTestSupport.call(f, "unlock");
			assertEquals(null, GuiTestSupport.get(f, "manager"));
			// right one
			GuiTestSupport.edt(() -> {
				((JPasswordField) GuiTestSupport.get(f, "password")).setText("correct horse");
				return null;
			});
			GuiTestSupport.call(f, "unlock");
			final LinkSessionManager mine = (LinkSessionManager) GuiTestSupport.get(f, "manager");
			assertNotNull(mine);
			mine.saveServerSettings("", "", "", false); // the default one is the real server
			GuiTestSupport.set(f, "requestPrompt", (Function<LinkSessionManager.ContactRequest, String>) r -> "Bob");

			final BlockingQueue<String> bobTexts = new LinkedBlockingQueue<String>();
			bob = new LinkSessionManager(Identity.generate(), new File(dir, "bob.state"), "127.0.0.1", 0, new LinkSessionManager.Events() {
				@Override
				public void messageReceived(LinkContact contact, String text, long timeMillis) {
					bobTexts.add(text);
				}
			});
			bob.saveServerSettings("", "", "", false);
			LinkInvite invite = mine.createInvite(false, Arrays.asList("127.0.0.1:" + mine.listenPort()), 10);
			final LinkContact bobSide = bob.acceptInvite(invite.toText());

			@SuppressWarnings("unchecked")
			final DefaultListModel<ChatItem> model = (DefaultListModel<ChatItem>) GuiTestSupport.get(f, "model");
			waitFor("contact in the list", () -> model.size() == 1 && model.get(0).contact.state() == LinkContact.State.ONLINE);
			assertEquals("Bob", GuiTestSupport.edt(() -> model.get(0).title)); // the list is filled again on the interface thread

			bob.send(bobSide, "hello **world** `code`");
			final ChatView view = (ChatView) GuiTestSupport.get(f, "chatView");
			waitFor("the message on screen", () -> view.plainText().contains("hello world code"));
			assertFalse(view.plainText().contains("**"));

			GuiTestSupport.edt(() -> {
				((JTextArea) GuiTestSupport.get(f, "input")).setText("pong from the window");
				return null;
			});
			GuiTestSupport.call(f, "sendInput");
			assertEquals("pong from the window", bobTexts.poll(10, TimeUnit.SECONDS));

			// emoji, a picture and a plain file arrive and are shown; the picture is decoded for the bubble
			String emoji = new String(Character.toChars(0x1F600)) + " " + new String(Character.toChars(0x1F44D)) + " \u2764";
			bob.send(bobSide, "con emoji " + emoji + " e **grassetto**");
			waitFor("the emoji text", () -> view.plainText().contains(emoji));
			BufferedImage pic = new BufferedImage(400, 280, BufferedImage.TYPE_INT_RGB);
			java.awt.Graphics2D pg = pic.createGraphics();
			pg.setPaint(new java.awt.GradientPaint(0, 0, new java.awt.Color(0x3a7cd6), 400, 280, new java.awt.Color(0xe8a33d)));
			pg.fillRect(0, 0, 400, 280);
			pg.dispose();
			java.io.ByteArrayOutputStream png1 = new java.io.ByteArrayOutputStream();
			ImageIO.write(pic, "png", png1);
			waitFor("capabilities", () -> bobSide.peerLevel() >= 1 && model.get(0).contact.peerLevel() >= 1);
			bob.sendFile(bobSide, "foto.png", png1.toByteArray(), null);
			bob.sendFile(bobSide, "note.txt", "hello".getBytes("UTF-8"), null);
			waitFor("the files", () -> view.plainText().contains("[foto.png]") && view.plainText().contains("[note.txt]"));
			@SuppressWarnings("unchecked")
			final java.util.Map<String, java.util.List<ChatMessage>> chats = (java.util.Map<String, java.util.List<ChatMessage>>) GuiTestSupport.get(f, "chats");
			waitFor("the picture decoded", () -> {
				for (ChatMessage m : chats.get(model.get(0).contact.id())) {
					if ("foto.png".equals(m.fileName)) {
						return m.thumb != null && !m.transferring;
					}
				}
				return false;
			});
			bob.sendTyping(bobSide, true);
			String png = System.getProperty("chat.png");
			if (png != null) {
				GuiTestSupport.edt(() -> {
					f.setSize(900, 600);
					f.validate();
					view.scroller().getVerticalScrollBar().setValue(Integer.MAX_VALUE);
					f.validate();
					return null;
				});
				BufferedImage image = new BufferedImage(900, 600, BufferedImage.TYPE_INT_RGB);
				GuiTestSupport.edt(() -> {
					f.getRootPane().paint(image.getGraphics());
					return null;
				});
				ImageIO.write(image, "png", new File(png));
			}
		} finally {
			if (frame != null) {
				GuiTestSupport.call(frame, "shutdown");
				final JFrame f = frame;
				GuiTestSupport.edt(() -> {
					f.dispose();
					return null;
				});
			}
			if (bob != null) {
				bob.close();
			}
			if (old == null) {
				System.clearProperty(KeysDialog.FOLDER_PROPERTY);
			} else {
				System.setProperty(KeysDialog.FOLDER_PROPERTY, old);
			}
			for (File x : dir.listFiles()) {
				x.delete();
			}
			dir.delete();
		}
	}

	/** A text of only emoji, as long as the chat allows, stopped the window for minutes */
	@Test(timeout = 60000)
	public void aVeryLongTextWithEmojiIsShownSoonAndCopiedAsItWasWritten() throws Exception {
		StringBuilder sb = new StringBuilder();
		while (sb.length() < 19900) {
			sb.append("\uD83D\uDE00 molto lungo, senza fine. ");
		}
		final String text = sb.toString();
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			ChatView.TextBox box = new ChatView.TextBox();
			box.setMarkdown(text);
			long t = System.nanoTime();
			java.awt.Dimension d = box.measure(500);
			long ms = (System.nanoTime() - t) / 1000000;
			org.junit.Assert.assertTrue("measured in ms " + ms, ms < 20000);
			org.junit.Assert.assertEquals(d, box.measure(500));
			org.junit.Assert.assertTrue(box.getDocument().getDefaultRootElement().getElementCount() > 1);
			org.junit.Assert.assertEquals(text, box.getText());
			box.select(0, box.getDocument().getLength());
			org.junit.Assert.assertEquals(text, box.getSelectedText());
			box.select(1000, 1010);
			org.junit.Assert.assertEquals(10, box.getSelectedText().length());
			box.setMarkdown("short");
			org.junit.Assert.assertTrue(box.measure(500).height < d.height);
			org.junit.Assert.assertEquals("short", box.getText());
		});
	}
}
