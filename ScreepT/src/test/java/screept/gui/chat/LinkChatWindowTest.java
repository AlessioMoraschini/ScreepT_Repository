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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Constructor;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.function.Function;
import java.util.function.Predicate;

import javax.imageio.ImageIO;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JPasswordField;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import screept.crypter.engine.Identity;
import screept.crypter.group.GroupNode;
import screept.crypter.link.LinkContact;
import screept.crypter.link.LinkFiles;
import screept.crypter.link.LinkGroups;
import screept.crypter.link.LinkInvite;
import screept.crypter.link.LinkSessionManager;
import screept.crypter.link.server.LinkServerClient;
import screept.gui.GuiTestSupport;
import screept.gui.panels.crypter.KeysDialog;
import various.common.light.i18n.I18n;

/**
 * The chat window used the way a person does (list, banners, menus, dialogs) with real contacts on 127.0.0.1; nothing is shown on the
 * screen. With {@code -Dchat.shots=folder} the windows are painted there.
 */
public class LinkChatWindowTest {

	private static final char[] PASSWORD = "correct horse".toCharArray();

	/** Somebody else, with their own PC */
	private static final class Friend implements LinkSessionManager.Events {
		final LinkSessionManager manager;
		final List<String> texts = Collections.synchronizedList(new ArrayList<String>());
		final List<LinkGroups.JoinOffer> offers = Collections.synchronizedList(new ArrayList<LinkGroups.JoinOffer>());
		final List<byte[]> deleted = Collections.synchronizedList(new ArrayList<byte[]>());
		final List<String> files = Collections.synchronizedList(new ArrayList<String>());

		Friend(Identity id, File state) throws Exception {
			this(id, state, 0);
		}

		Friend(Identity id, File state, int port) throws Exception {
			manager = new LinkSessionManager(id, inItsFolder(state), "127.0.0.1", port, this);
			if (LinkServerClient.DEFAULT_URL.equals(manager.serverUrl())) {
				manager.saveServerSettings("", "", "", false);
			}
		}

		/** The groups are beside the state, always with the same name: in the folder of the window each would write over those of the other */
		private static File inItsFolder(File state) {
			File own = new File(state.getParentFile(), "of_" + state.getName());
			own.mkdirs();
			return new File(own, state.getName());
		}

		@Override
		public void fileFinished(LinkContact contact, int id, boolean incoming, String name, byte[] data, String error, long time) {
			if (incoming) {
				files.add(name + (error == null ? " " + data.length : " " + error));
			}
		}

		@Override
		public void messageReceived(LinkContact contact, String text, long time) {
			texts.add(text);
		}

		@Override
		public void messageDeleted(LinkContact contact, byte[] tag) {
			deleted.add(tag);
		}

		@Override
		public void contactRequest(LinkSessionManager.ContactRequest request) {
			request.accept("Me");
		}

		@Override
		public void groupJoinOffer(LinkGroups.JoinOffer offer) {
			offers.add(offer);
		}

		LinkContact me() {
			return manager.contacts().get(0);
		}
	}

	private File dir;
	private String oldFolder;
	private LinkChatFrame frame;
	private final List<Friend> friends = new ArrayList<Friend>();
	private final List<String> asked = Collections.synchronizedList(new ArrayList<String>());

	@Before
	public void unlocked() throws Exception {
		Assume.assumeFalse("needs a display server (windows are never shown)", GraphicsEnvironment.isHeadless());
		dir = Files.createTempDirectory("chatwindow").toFile();
		oldFolder = System.getProperty(KeysDialog.FOLDER_PROPERTY);
		System.setProperty(KeysDialog.FOLDER_PROPERTY, dir.getPath());
		if (System.getProperty("chat.shots") != null) {
			GuiTestSupport.edt(() -> {
				javax.swing.UIManager.setLookAndFeel(System.getProperty("chat.laf", "gui.commons.guistyle.laf.ScreepTDarkLaf"));
				return null;
			});
		}
		Identity.generate().save(KeysDialog.identityFile(), PASSWORD);
		open();
	}

	@After
	public void cleanUp() throws Exception {
		if (dir == null) {
			return;
		}
		if (frame != null) {
			close();
		}
		for (Friend f : friends) {
			f.manager.close();
		}
		if (oldFolder == null) {
			System.clearProperty(KeysDialog.FOLDER_PROPERTY);
		} else {
			System.setProperty(KeysDialog.FOLDER_PROPERTY, oldFolder);
		}
		for (File x : dir.listFiles()) {
			File[] of = x.listFiles(); // the folder of a contact
			for (File y : of == null ? new File[0] : of) {
				y.delete();
			}
			x.delete();
		}
		dir.delete();
	}

	// ------------------------------------------------------------------------------------------- the tools

	private void open() throws Exception {
		Constructor<LinkChatFrame> ctor = LinkChatFrame.class.getDeclaredConstructor();
		ctor.setAccessible(true);
		frame = GuiTestSupport.edt(() -> {
			LinkChatFrame f = ctor.newInstance();
			f.setSize(1060, 720);
			f.addNotify();
			f.validate();
			return f;
		});
		GuiTestSupport.edt(() -> {
			((JPasswordField) GuiTestSupport.get(frame, "password")).setText(new String(PASSWORD));
			return null;
		});
		GuiTestSupport.set(frame, "requestPrompt", (Function<LinkSessionManager.ContactRequest, String>) r -> "Bob");
		GuiTestSupport.set(frame, "deletePrompt", (Predicate<String>) t -> asked.add(t));
		GuiTestSupport.call(frame, "unlock");
		if (manager() != null && LinkServerClient.DEFAULT_URL.equals(manager().serverUrl())) {
			manager().saveServerSettings("http://127.0.0.1:9/v1", "", "", false); // nobody is there: never the real one
		}
	}

	private void close() throws Exception {
		GuiTestSupport.edt(() -> {
			frame.requestClose();
			return null;
		});
		waitFor("the window closed", () -> GuiTestSupport.get(frame, "manager") == null);
		frame = null;
	}

	private LinkSessionManager manager() throws Exception {
		return (LinkSessionManager) GuiTestSupport.get(frame, "manager");
	}

	private static void waitFor(String what, Callable<Boolean> condition) throws Exception {
		long end = System.currentTimeMillis() + 30000;
		while (System.currentTimeMillis() < end) {
			if (GuiTestSupport.edt(condition)) {
				return;
			}
			Thread.sleep(40);
		}
		throw new AssertionError("Timed out waiting for " + what);
	}

	@SuppressWarnings("unchecked")
	private DefaultListModel<ChatItem> model() throws Exception {
		return (DefaultListModel<ChatItem>) GuiTestSupport.get(frame, "model");
	}

	@SuppressWarnings("unchecked")
	private JList<ChatItem> list() throws Exception {
		return (JList<ChatItem>) GuiTestSupport.get(frame, "list");
	}

	/** The list is emptied and filled again on the interface thread: read elsewhere, a contact can be missing for an instant */
	private ChatItem item(String title) throws Exception {
		return SwingUtilities.isEventDispatchThread() ? find(title) : GuiTestSupport.edt(() -> find(title));
	}

	private ChatItem find(String title) throws Exception {
		DefaultListModel<ChatItem> m = model();
		for (int i = 0; i < m.size(); i++) {
			if (m.get(i).title.equals(title)) {
				return m.get(i);
			}
		}
		return null;
	}

	private void pick(String title) throws Exception {
		GuiTestSupport.edt(() -> {
			if (title == null) {
				list().clearSelection();
			} else {
				list().setSelectedIndex(model().indexOf(item(title)));
			}
			return null;
		});
	}

	private String banners() throws Exception {
		return GuiTestSupport.edt(() -> ((ChatBanner.Stack) GuiTestSupport.get(frame, "globalBanners")).plainText());
	}

	private String contactBanners() throws Exception {
		return GuiTestSupport.edt(() -> ((ChatBanner.Stack) GuiTestSupport.get(frame, "contactBanners")).plainText());
	}

	private GroupChatPanel groupPanel() throws Exception {
		return (GroupChatPanel) GuiTestSupport.get(frame, "groupPanel");
	}

	private static JButton button(Container root, String text) {
		for (Component c : root.getComponents()) {
			if (c instanceof JButton && text.equals(((JButton) c).getText())) {
				return (JButton) c;
			}
			JButton inside = c instanceof Container ? button((Container) c, text) : null;
			if (inside != null) {
				return inside;
			}
		}
		return null;
	}

	private void press(Container root, String id) throws Exception {
		GuiTestSupport.edt(() -> {
			JButton b = button(root, I18n.t(id));
			assertTrue("no button " + id, b != null);
			b.doClick(0);
			return null;
		});
	}

	private void write(Object where, String text) throws Exception {
		GuiTestSupport.edt(() -> {
			((JTextArea) GuiTestSupport.get(where, "input")).setText(text);
			return null;
		});
		GuiTestSupport.call(where, "sendInput");
	}

	private String chatText() throws Exception {
		return GuiTestSupport.edt(() -> ((ChatView) GuiTestSupport.get(frame, "chatView")).plainText());
	}

	private Friend friend(String file) throws Exception {
		Friend f = new Friend(Identity.generate(), new File(dir, file));
		friends.add(f);
		return f;
	}

	/** Bob uses an invite of ours and is online on both sides */
	private Friend bob() throws Exception {
		Friend bob = friend("bob.state");
		meet(bob);
		return bob;
	}

	private void meet(Friend bob) throws Exception {
		LinkInvite invite = manager().createInvite(false, Arrays.asList("127.0.0.1:" + manager().listenPort()), 10);
		bob.manager.acceptInvite(invite.toText());
		waitFor("Bob online", () -> item("Bob") != null && item("Bob").contact.state() == LinkContact.State.ONLINE
				&& bob.me().state() == LinkContact.State.ONLINE);
	}

	private File[] historyFiles() {
		return dir.listFiles((d, n) -> n.startsWith("link_chat_"));
	}

	private void shot(Component what, String name) throws Exception {
		String to = System.getProperty("chat.shots");
		if (to == null) {
			return;
		}
		GuiTestSupport.edt(() -> {
			if (what instanceof Window) {
				((Window) what).validate();
			}
			return null;
		});
		GuiTestSupport.edt(() -> {
			Component c = what instanceof JDialog ? ((JDialog) what).getRootPane() : what instanceof LinkChatFrame ? ((LinkChatFrame) what).getRootPane() : what;
			BufferedImage image = new BufferedImage(c.getWidth(), c.getHeight(), BufferedImage.TYPE_INT_RGB);
			c.paint(image.getGraphics());
			ImageIO.write(image, "png", new File(to, name + ".png"));
			return null;
		});
	}

	// ------------------------------------------------------------------------------------------- the tests

	@Test(timeout = 120000)
	public void everyAccessSaysWhereTheDataAreAndNothingIsOpenedByItself() throws Exception {
		shot(frame, "1-welcome");
		assertTrue(banners(), banners().contains(KeysDialog.folder().getAbsolutePath()));
		press(frame, "chat.understood");
		assertEquals("", banners());
		bob();
		waitFor("the address of this PC is noted", () -> !"".equals(GuiTestSupport.get(GuiTestSupport.get(manager(), "state"), "ownLocal")));
		GuiTestSupport.set(GuiTestSupport.get(manager(), "state"), "ownLocal", "192.0.2.77"); // as if last time it was another
		manager().setVerified(item("Bob").contact, true); // saves
		Friend bob = friends.remove(0); // who answers at once needs no notice
		bob.manager.close();
		close();
		open();
		waitFor("the new address and who is missing", () -> banners().contains("192.0.2.77") && banners().contains("Bob"));
		assertTrue("again at the next access", banners().contains(KeysDialog.folder().getAbsolutePath()));
		assertEquals(1, model().size());
		assertNull("nothing is taken as read by itself", GuiTestSupport.edt(() -> list().getSelectedValue()));
	}

	@Test(timeout = 120000)
	public void theDataFolderIsExplainedFileByFile() throws Exception {
		String before = I18n.getLanguage();
		try {
			for (String code : new String[] { "zh", "de", "es", "fr", "pt", "it", "en" }) {
				I18n.setLanguage(code);
				JDialog l = GuiTestSupport.edt(() -> frame.buildDataDialog());
				shot(l, "data-files-" + code);
				assertTrue(code + " " + l.getSize(), l.getHeight() <= 864 * 0.9 && l.getWidth() <= 1536 * 0.92);
				dispose(l);
			}
		} finally {
			I18n.setLanguage(before);
		}
		JDialog d = GuiTestSupport.edt(() -> frame.buildDataDialog());
		try {
			StringBuilder all = new StringBuilder();
			for (Component c : d.getContentPane().getComponents()) {
				all.append(c instanceof javax.swing.JLabel ? ((javax.swing.JLabel) c).getText() : "").append('\n');
			}
			String said = all.toString();
			assertTrue(said, said.contains(KeysDialog.folder().getAbsolutePath()));
			assertTrue("the vaults are somewhere else", said.contains(screept.gui.vault.Vault.libraryDir().getAbsolutePath()));
			bob();
			manager().setPersistent(item("Bob").contact, true);
			manager().setProfile("Me", new byte[] { 1 });
			waitFor("files written", () -> KeysDialog.folder().list().length > 2);
			for (String name : KeysDialog.folder().list()) {
				assertTrue(name + " is not explained", name.startsWith("of_") || name.endsWith(".tmp") || name.equals(KeysDialog.identityFile().getName()) || name.equals("contacts.properties")
						|| name.startsWith("link_chat") || name.equals("link-groups.scpt") || name.endsWith(".scptkey"));
			}
		} finally {
			dispose(d);
		}
	}

	@Test(timeout = 120000)
	public void theKeyIsCopiedOnlyAfterTheWarningAndNeverOverTheData() throws Exception {
		File mine = KeysDialog.identityFile();
		byte[] key = Files.readAllBytes(mine.toPath());
		File out = Files.createTempDirectory("keycopy").toFile();
		File copy = new File(out, "copy.scptkey");
		try {
			GuiTestSupport.set(frame, "keyTarget", (java.util.function.Supplier<File>) () -> copy);
			GuiTestSupport.set(frame, "keyPrompt", (Predicate<String>) t -> {
				asked.add(t);
				return false;
			});
			GuiTestSupport.call(frame, "exportKey");
			assertTrue(asked.toString(), asked.contains(I18n.fmt("chat.key_export_text", I18n.t("pubkeys.restore"))));
			assertFalse("refused: nothing written", copy.exists());

			GuiTestSupport.set(frame, "keyPrompt", (Predicate<String>) t -> true);
			GuiTestSupport.call(frame, "exportKey");
			org.junit.Assert.assertArrayEquals("as it is on the disk, encrypted", key, Files.readAllBytes(copy.toPath()));

			File chats = new File(KeysDialog.folder(), "link_chat_0000.hist"); // one that the application is not writing meanwhile
			Files.write(chats.toPath(), new byte[] { 1, 2, 3 });
			for (File target : new File[] { chats, mine }) {
				byte[] before = Files.readAllBytes(target.toPath());
				GuiTestSupport.set(frame, "keyTarget", (java.util.function.Supplier<File>) () -> target);
				GuiTestSupport.call(frame, "exportKey");
				org.junit.Assert.assertArrayEquals(target.getName(), before, Files.readAllBytes(target.toPath()));
			}
		} finally {
			copy.delete();
			out.delete();
		}
	}

	@Test(timeout = 120000)
	public void unreadMessagesOfASavedChatAreStillUnreadAfterReopening() throws Exception {
		Friend bob = bob();
		manager().setPersistent(item("Bob").contact, true);
		pick(null);
		bob.manager.send(bob.me(), "one");
		bob.manager.send(bob.me(), "two");
		waitFor("two unread", () -> item("Bob").unread == 2);
		assertTrue(((JLabel) GuiTestSupport.get(frame, "listTitle")).getText().contains("2"));
		waitFor("the count is kept", () -> item("Bob").contact.unread() == 2);
		shot(frame, "2-unread");
		close();
		open();
		assertEquals(2, item("Bob").unread);
		pick("Bob");
		assertEquals(0, item("Bob").unread);
		assertTrue(chatText().contains("one") && chatText().contains("two"));
		waitFor("read is kept too", () -> item("Bob").contact.unread() == 0);
		close();
		open();
		assertEquals(0, item("Bob").unread);
	}

	@Test(timeout = 120000)
	public void aChatThatIsNotSavedLeavesNothingBehind() throws Exception {
		Friend bob = bob();
		manager().setPersistent(item("Bob").contact, false);
		GuiTestSupport.set(frame, "losePrompt", (Function<List<LinkContact>, Integer>) l -> LinkChatFrame.EXIT_DELETE);
		pick(null);
		bob.manager.send(bob.me(), "secret");
		waitFor("unread", () -> item("Bob").unread == 1);
		close();
		assertEquals(0, historyFiles().length);
		open();
		assertEquals("no number for messages that are gone", 0, item("Bob").unread);
		pick("Bob");
		assertFalse(chatText().contains("secret"));
	}

	/** The box above the chat: on, what is already there is written at once; off, the saved copy stays until the exit asks */
	@Test(timeout = 120000)
	public void theBoxThatSavesAChatWritesItAtOnceAndForgetsItOnlyAfterAsking() throws Exception {
		Friend bob = bob();
		LinkContact c = item("Bob").contact;
		manager().setPersistent(c, false);
		pick(null);
		pick("Bob");
		bob.manager.send(bob.me(), "written before the choice");
		waitFor("arrived", () -> chatText().contains("written before the choice"));
		assertEquals(0, historyFiles().length);
		final javax.swing.JCheckBox box = (javax.swing.JCheckBox) GuiTestSupport.get(frame, "persistBox");
		GuiTestSupport.edt(() -> {
			box.doClick(0);
			return null;
		});
		long end = System.currentTimeMillis() + 5000;
		while (!onDisk(c).contains("written before the choice") && System.currentTimeMillis() < end) {
			Thread.sleep(50);
		}
		assertTrue("saved, and not on the disk", onDisk(c).contains("written before the choice"));

		GuiTestSupport.edt(() -> {
			box.doClick(0);
			return null;
		});
		assertFalse(c.isPersistent());
		bob.manager.send(bob.me(), "only on the screen");
		waitFor("arrived", () -> chatText().contains("only on the screen"));
		assertTrue("a chat that is not saved keeps nobody waiting", isConfirmed());
		assertEquals("nothing more is written", Arrays.asList("written before the choice"), onDisk(c));
		final List<String> names = new ArrayList<String>();
		GuiTestSupport.set(frame, "exitPrompt", (Function<List<String>, Integer>) n -> {
			names.addAll(n);
			return LinkChatFrame.EXIT_DELETE;
		});
		GuiTestSupport.set(frame, "losePrompt", (Function<List<LinkContact>, Integer>) l -> LinkChatFrame.EXIT_DELETE);
		close();
		assertEquals(Arrays.asList("Bob"), names);
		assertEquals(0, historyFiles().length);
	}

	@Test(timeout = 120000)
	public void deletingAChatAsksThenRemovesEverythingForGood() throws Exception {
		Friend bob = bob();
		LinkContact c = item("Bob").contact;
		manager().setPersistent(c, true);
		pick("Bob");
		bob.manager.setProfile("Robert", new byte[] { 1, 2, 3 });
		waitFor("the picture is kept", () -> named(c.id()) > 0);
		waitFor("capabilities", () -> bob.me().peerLevel() >= 1);
		bob.manager.send(bob.me(), "to be deleted");
		bob.manager.sendFile(bob.me(), "a.txt", new byte[3000], null);
		waitFor("the file", () -> chatText().contains("[a.txt]"));
		write(frame, "mine");
		waitFor("sent", () -> bob.texts.contains("mine"));
		GuiTestSupport.call(frame, "autosaveAll");
		waitFor("on the disk", () -> historyFiles().length > 0);

		GuiTestSupport.set(frame, "deletePrompt", (Predicate<String>) t -> {
			asked.add(t);
			return false;
		});
		menu("Bob");
		assertTrue(asked.get(0), asked.get(0).contains("Bob"));
		assertEquals("cancelled: still there", 1, model().size());

		GuiTestSupport.set(frame, "deletePrompt", (Predicate<String>) t -> true);
		// while the chat is being saved and more is coming
		GuiTestSupport.edt(() -> {
			GuiTestSupport.call(frame, "autosaveAll");
			return null;
		});
		bob.manager.send(bob.me(), "late");
		menu("Bob");
		assertEquals(0, model().size());
		waitFor("no file left", () -> historyFiles().length == 0 && named(c.id()) == 0);
		Thread.sleep(500);
		assertEquals("a late message does not bring it back", 0, model().size());
		close();
		assertEquals(0, historyFiles().length);
		open();
		assertEquals(0, model().size());
	}

	@Test(timeout = 120000)
	@SuppressWarnings("unchecked")
	public void messagesAndFilesAreDeletedHereOrForEverybody() throws Exception {
		Friend bob = bob();
		LinkContact c = item("Bob").contact;
		pick("Bob");
		waitFor("capabilities", () -> bob.me().peerLevel() >= 1 && c.peerLevel() >= 1);
		bob.manager.send(bob.me(), "his text");
		bob.manager.sendFile(bob.me(), "his.png", new byte[3000], null);
		waitFor("his", () -> chatText().contains("[his.png]") && chatText().contains("his text"));
		List<ChatMessage> lines = ((Map<String, List<ChatMessage>>) GuiTestSupport.get(frame, "chats")).get(c.id());

		assertTrue(bob.manager.sendDelete(bob.me(), LinkFiles.deleteMark("his.png", 2999)));
		assertTrue(bob.manager.sendDelete(bob.me(), LinkFiles.deleteMark("his.png", 3000)));
		waitFor("he took the picture back", () -> !chatText().contains("[his.png]"));
		assertTrue(chatText().contains("his text"));

		ChatMessage his = lines.get(lines.size() - 1);
		GuiTestSupport.edt(() -> {
			assertTrue(frame.canDelete(his));
			assertFalse("only who wrote it", frame.canDeleteEveryone(his));
			frame.delete(his, false);
			return null;
		});
		assertFalse(chatText().contains("his text"));
		assertTrue("he is not told", bob.deleted.isEmpty());

		ChatMessage mine = new ChatMessage(true, 1, "", "mine.png");
		mine.data = new byte[77];
		GuiTestSupport.edt(() -> {
			lines.add(mine);
			assertTrue(frame.canDeleteEveryone(mine));
			frame.delete(mine, true);
			return null;
		});
		waitFor("he is asked to", () -> bob.deleted.size() == 1 && !lines.contains(mine));
		assertArrayEquals(LinkSessionManager.textTag(LinkFiles.deleteMark("mine.png", 77)), bob.deleted.get(0));
	}

	@Test(timeout = 120000)
	@SuppressWarnings("unchecked")
	public void bothSidesLearnWhatWasRead() throws Exception {
		Friend bob = bob();
		LinkContact c = item("Bob").contact;
		manager().setPersistent(c, true);
		pick(null);
		bob.manager.send(bob.me(), "one");
		bob.manager.send(bob.me(), "two");
		waitFor("unread", () -> item("Bob").unread == 2);
		assertTrue("nothing is told before it is seen", bob.deleted.isEmpty());
		pick("Bob");
		waitFor("told", () -> bob.deleted.size() == 2);
		assertArrayEquals(LinkSessionManager.textTag(LinkSessionManager.readMark("two")), bob.deleted.get(1));

		write(frame, "first");
		write(frame, "second");
		write(frame, "third");
		waitFor("arrived", () -> bob.texts.contains("third"));
		List<ChatMessage> lines = ((Map<String, List<ChatMessage>>) GuiTestSupport.get(frame, "chats")).get(c.id());
		assertFalse(lines.get(2).read);
		bob.manager.sendDelete(bob.me(), LinkSessionManager.readMark("second"));
		waitFor("read up to there", () -> lines.get(3).read);
		assertTrue("and what came before", lines.get(2).read);
		assertFalse(lines.get(4).read);
		assertEquals(5, lines.size());
		waitFor("kept for the next start", () -> c.readUntil() == lines.get(3).time);

		manager().setReadReceipts(false);
		pick(null);
		bob.manager.send(bob.me(), "three");
		waitFor("unread", () -> item("Bob").unread == 1);
		pick("Bob");
		Thread.sleep(800);
		assertEquals("off: not told", 2, bob.deleted.size());
	}

	@Test(timeout = 180000)
	public void aBackupBeginsAgainOnAFreshInstallation() throws Exception {
		Friend bob = bob();
		LinkContact c = item("Bob").contact;
		manager().setPersistent(c, true);
		pick("Bob");
		write(frame, "to be kept");
		bob.manager.send(bob.me(), "me too");
		waitFor("arrived", () -> bob.texts.contains("to be kept") && lines(c).size() == 2);
		String me = manager().safetyNumber(c);
		File out = Files.createTempDirectory("chatbackup").toFile();
		File backup = new File(out, "x.scptbackup");
		GuiTestSupport.set(frame, "backupTarget", (java.util.function.Supplier<File>) () -> backup);
		GuiTestSupport.set(frame, "backupPassword", (java.util.function.BiFunction<String, String, char[]>) (title, text) -> "wrong".toCharArray());
		GuiTestSupport.call(frame, "exportBackup");
		Thread.sleep(2500);
		assertEquals("who forgot the password finds out now", 0, out.list().length);
		GuiTestSupport.set(frame, "backupPassword", (java.util.function.BiFunction<String, String, char[]>) (title, text) -> PASSWORD.clone());
		GuiTestSupport.call(frame, "exportBackup");
		waitFor("the backup", backup::isFile);
		close();

		Identity.generate().save(KeysDialog.identityFile(), "another key".toCharArray()); // somebody made a new key here
		for (File f : dir.listFiles()) {
			if (f.getName().startsWith("link")) {
				f.delete();
			}
		}
		open(); // with a password that is not the one of that key
		assertNull(manager());
		GuiTestSupport.set(frame, "backupSource", (java.util.function.Supplier<File>) () -> backup);
		List<String> texts = new ArrayList<String>();
		GuiTestSupport.set(frame, "backupPassword", (java.util.function.BiFunction<String, String, char[]>) (title, text) -> {
			texts.add(text);
			return PASSWORD.clone();
		});
		GuiTestSupport.call(frame, "restoreBackup");
		waitFor("open", () -> GuiTestSupport.get(frame, "manager") != null);
		assertEquals("says that something is replaced", Arrays.asList("chat.backup_restore_replace"), texts);
		LinkContact again = item("Bob").contact;
		assertEquals(me, manager().safetyNumber(again));
		assertEquals("to be kept", lines(again).get(0).text);
		assertEquals("me too", lines(again).get(1).text);
		File[] aside = dir.listFiles((d, n) -> n.startsWith("before_restore_"));
		assertEquals(1, aside.length);
		assertTrue("the other key is not lost", new File(aside[0], KeysDialog.identityFile().getName()).isFile());
		screept.crypter.link.LinkBackup.delete(aside[0]);
		screept.crypter.link.LinkBackup.delete(out);
	}

	@SuppressWarnings("unchecked")
	private List<ChatMessage> lines(LinkContact c) throws Exception {
		List<ChatMessage> all = ((Map<String, List<ChatMessage>>) GuiTestSupport.get(frame, "chats")).get(c.id());
		return all == null ? new ArrayList<ChatMessage>() : all;
	}

	/** Who was away tells only the last one read, and what an old version read was never told: the newest of equal texts must not stay behind */
	@Test(timeout = 120000)
	@SuppressWarnings("unchecked")
	public void theLastOfEqualTextsIsTheOneRead() throws Exception {
		Friend bob = bob();
		LinkContact c = item("Bob").contact;
		pick("Bob");
		for (int i = 0; i < 3; i++) {
			write(frame, "test");
		}
		waitFor("arrived", () -> java.util.Collections.frequency(bob.texts, "test") == 3);
		List<ChatMessage> lines = ((Map<String, List<ChatMessage>>) GuiTestSupport.get(frame, "chats")).get(c.id());
		bob.manager.sendDelete(bob.me(), LinkSessionManager.readMark("test"));
		waitFor("the last too", () -> lines.get(2).read);
		assertTrue(lines.get(0).read && lines.get(1).read);
		ChatMessage waits = new ChatMessage(true, System.currentTimeMillis(), "test", null);
		waits.queued = true;
		SwingUtilities.invokeAndWait(() -> lines.add(waits));
		bob.manager.sendDelete(bob.me(), LinkSessionManager.readMark("test"));
		Thread.sleep(800);
		assertFalse("never left, so not read", waits.read);
	}

	@Test(timeout = 120000)
	public void groupMessagesAreDeletedFromTheirMenu() throws Exception {
		String id = manager().groups().create("Trip", "Me");
		waitFor("the group in the list", () -> item("Trip") != null);
		pick("Trip");
		for (final boolean everyone : new boolean[] { false, true }) {
			manager().groups().send(id, "wrong " + everyone);
			waitFor("written", () -> groupPanel().view().plainText().contains("wrong " + everyone));
			ChatMessage m = new ChatMessage(true, 1, "", null);
			m.groupLine = manager().groups().with(id, n -> n.lastMessage().id);
			GuiTestSupport.edt(() -> {
				assertTrue(groupPanel().canDelete(m) && groupPanel().canDeleteEveryone(m));
				groupPanel().delete(m, everyone);
				return null;
			});
			waitFor("gone", () -> !groupPanel().view().plainText().contains("wrong"));
		}
	}

	@SuppressWarnings("unchecked")
	private ChatMessage line(String text) throws Exception {
		return GuiTestSupport.edt(() -> {
			for (ChatMessage m : ((Map<String, List<ChatMessage>>) GuiTestSupport.get(frame, "chats")).get(item("Bob").contact.id())) {
				if (text.equals(m.text)) {
					return m;
				}
			}
			throw new AssertionError("no line " + text);
		});
	}

	@Test(timeout = 120000)
	public void repliesAndReactionsGoUnderTheirMessage() throws Exception {
		press(frame, "chat.understood");
		Friend bob = bob();
		pick("Bob");
		bob.manager.send(bob.me(), "Are we still on for Friday?");
		bob.manager.send(bob.me(), "ok");
		bob.manager.send(bob.me(), "ok");
		waitFor("arrived", () -> chatText().contains("ok\n< "));
		GuiTestSupport.edt(() -> {
			frame.reply(line("Are we still on for Friday?"));
			return null;
		});
		shot(frame, "q1-answering");
		GuiTestSupport.edt(() -> {
			((ReplyBar) GuiTestSupport.get(frame, "replyBar")).clear();
			frame.validate();
			Component bubble = null;
			for (Component x : ((ChatView) GuiTestSupport.get(frame, "chatView")).getComponents()) {
				bubble = bubble == null && x.getClass().getSimpleName().equals("Bubble") ? x : bubble;
			}
			// dragged a little it is nothing, dragged to the right it is an answer
			for (int to : new int[] { 25, 90 }) {
				int[][] steps = { { java.awt.event.MouseEvent.MOUSE_PRESSED, 20 }, { java.awt.event.MouseEvent.MOUSE_DRAGGED, to / 2 + 20 },
						{ java.awt.event.MouseEvent.MOUSE_DRAGGED, to }, { java.awt.event.MouseEvent.MOUSE_RELEASED, to } };
				for (int[] e : steps) {
					bubble.dispatchEvent(new java.awt.event.MouseEvent(bubble, e[0], 1, java.awt.event.InputEvent.BUTTON1_MASK, e[1], bubble.getHeight() - 6, 500 + e[1], 300, 1, false, 1));
				}
				assertEquals("dragged to " + to, to > 60, ((ReplyBar) GuiTestSupport.get(frame, "replyBar")).isVisible());
			}
			return null;
		});
		write(frame, "Yes, at nine \uD83D\uDE0A");
		waitFor("the answer", () -> bob.texts.contains("> Are we still on for Friday?\nYes, at nine \uD83D\uDE0A"));
		assertTrue(chatText(), chatText().contains("(Bob: Are we still on for Friday?) Yes, at nine"));
		write(frame, "See you");
		waitFor("no quote any more", () -> bob.texts.contains("See you"));
		// the first of two equal ones, then the same again: taken back
		ChatMessage ok = line("ok");
		GuiTestSupport.edt(() -> {
			frame.react(ok, "\uD83D\uDC4D");
			return null;
		});
		waitFor("the reaction", () -> bob.texts.contains("\uD83D\uDC4D\n> #2 ok"));
		assertTrue(chatText(), chatText().contains("ok {\uD83D\uDC4D=[" + I18n.t("chat.me") + "]}"));
		assertTrue(item("Bob").preview, item("Bob").preview.contains("\uD83D\uDC4D"));
		GuiTestSupport.edt(() -> {
			frame.react(ok, "\uD83D\uDC4D");
			return null;
		});
		waitFor("taken back", () -> bob.texts.contains("\u2715\n> #2 ok") && !chatText().contains("\uD83D\uDC4D"));
		assertEquals("\uD83D\uDC4D", GuiTestSupport.edt(() -> EmojiPicker.last(frame.emoji()).get(0)));
		// from the other side
		bob.manager.send(bob.me(), "\uD83C\uDFB8\n> See you");
		bob.manager.send(bob.me(), "> See you\nBring the amp");
		waitFor("theirs", () -> chatText().contains("See you {\uD83C\uDFB8=[Bob]}") && chatText().contains("(" + I18n.t("chat.me") + ": See you) Bring the amp"));
		shot(frame, "q2-reactions");
		// a deleted message takes its reactions with it, also from the disk
		GuiTestSupport.edt(() -> {
			frame.delete(line("See you"), false);
			return null;
		});
		assertFalse(chatText(), chatText().contains("\uD83C\uDFB8"));
		assertTrue(chatText(), chatText().contains("(" + I18n.t("chat.quote") + ": See you) Bring the amp"));
		JDialog d = GuiTestSupport.edt(() -> {
			JDialog x = new JDialog(frame);
			x.setContentPane(new EmojiPicker(frame.emoji(), e -> { }));
			x.pack();
			return x;
		});
		shot(d, "q3-picker");
		dispose(d);
	}

	@Test(timeout = 120000)
	public void repliesAndReactionsInAGroup() throws Exception {
		press(frame, "chat.understood");
		String id = manager().groups().create("Trip", "Me");
		waitFor("the group in the list", () -> item("Trip") != null);
		pick("Trip");
		Friend carl = friend("carl.state");
		join(carl, id);
		waitFor("the request is asked in the window", () -> banners().contains("Carl"));
		press(frame, "chat.accept");
		waitFor("Carl is in", () -> carl.manager.groups().with(id, n -> n.isMember() && n.canWrite()));
		carl.manager.groups().send(id, "Rehearsal at seven");
		pick("Trip"); // a new contact takes the place on the screen
		waitFor("arrived", () -> groupPanel().view().plainText().contains("Rehearsal at seven"));
		ChatMessage m = new ChatMessage(false, 1, "", null);
		m.author = "Carl";
		m.groupLine = manager().groups().with(id, n -> n.lastMessage().id);
		GuiTestSupport.edt(() -> {
			groupPanel().reply(m);
			return null;
		});
		write(groupPanel(), "I will be there");
		waitFor("the answer", () -> groupPanel().view().plainText().contains("(Carl: Rehearsal at seven) I will be there"));
		GuiTestSupport.edt(() -> {
			groupPanel().react(m, "\uD83D\uDD25");
			return null;
		});
		waitFor("the reaction", () -> groupPanel().view().plainText().contains("Rehearsal at seven {\uD83D\uDD25=[" + I18n.t("chat.me") + "]}"));
		waitFor("Carl has both", () -> {
			List<GroupNode.Line> l = carl.manager.groups().with(id, n -> n.messages());
			return l.get(l.size() - 1).text.equals("\uD83D\uDD25\n> Carl: Rehearsal at seven");
		});
		shot(frame, "q4-group");
	}

	/** What a message of the group looks like to the window of who reads it, found by its words */
	private ChatMessage inGroup(String id, String text, int which) throws Exception {
		int found = 0;
		for (GroupNode.Line l : manager().groups().with(id, n -> n.messages())) {
			if (l.text.equals(text) && ++found == which) {
				ChatMessage m = new ChatMessage(l.mine, 1, text, null);
				m.author = l.author;
				m.groupLine = l.id;
				return m;
			}
		}
		throw new AssertionError("no line " + text + " " + which);
	}

	@Test(timeout = 120000)
	public void theOthersOfAGroupReactAnswerAndDelete() throws Exception {
		press(frame, "chat.understood");
		String id = manager().groups().create("Trip", "Me");
		waitFor("the group in the list", () -> item("Trip") != null);
		pick("Trip");
		Friend carl = friend("carl.state");
		join(carl, id);
		waitFor("the request is asked in the window", () -> banners().contains("Carl"));
		press(frame, "chat.accept");
		waitFor("Carl is in", () -> carl.manager.groups().with(id, n -> n.isMember() && n.canWrite()));
		pick("Trip");
		String hard = "\u05E9\u05DC\u05D5\u05DD \uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67 perch\u00E9";
		write(groupPanel(), hard);
		waitFor("at Carl's", () -> carlHas(carl, id, hard));
		String me = manager().groups().with(id, n -> n.messages()).get(0).author;
		carl.manager.groups().send(id, "\uD83D\uDE02\n> " + me + ": " + hard);
		waitFor("the reaction of Carl", () -> groupPanel().view().plainText().contains(hard + " {\uD83D\uDE02=[Carl]}"));
		carl.manager.groups().send(id, "\u2764\uFE0F\n> " + me + ": " + hard);
		waitFor("the new one takes the place of the first", () -> groupPanel().view().plainText().contains(hard + " {\u2764\uFE0F=[Carl]}"));
		carl.manager.groups().send(id, "\u2715\n> " + me + ": " + hard);
		waitFor("taken back", () -> groupPanel().view().plainText().contains(hard) && !groupPanel().view().plainText().contains("{"));
		carl.manager.groups().send(id, "> " + me + ": " + hard + "\nmy answer");
		waitFor("the answer", () -> groupPanel().view().plainText().contains(hard + ") my answer"));

		// two equal texts: the first is meant, and Carl reads it the same way
		carl.manager.groups().send(id, "ok");
		carl.manager.groups().send(id, "ok");
		waitFor("both", () -> manager().groups().with(id, n -> n.messages()).stream().filter(l -> l.text.equals("ok")).count() == 2);
		final ChatMessage first = inGroup(id, "ok", 1);
		GuiTestSupport.edt(() -> {
			groupPanel().react(first, "\uD83D\uDC4D");
			return null;
		});
		waitFor("at Carl's too", () -> carlHas(carl, id, "\uD83D\uDC4D\n> #2 Carl: ok"));
		waitFor("under the first", () -> groupPanel().view().plainText().indexOf("ok {\uD83D\uDC4D") >= 0
				&& groupPanel().view().plainText().indexOf("ok {\uD83D\uDC4D") < groupPanel().view().plainText().lastIndexOf("ok"));

		// mine goes away for everybody, with what was under it
		final ChatMessage mine = inGroup(id, hard, 1);
		GuiTestSupport.edt(() -> {
			assertTrue(groupPanel().canDeleteEveryone(mine));
			assertFalse("not the ones of the others", groupPanel().canDeleteEveryone(first));
			groupPanel().delete(mine, true);
			return null;
		});
		waitFor("gone at Carl's", () -> !carlHas(carl, id, hard));
		waitFor("gone here", () -> groupPanel().view().plainText().contains("my answer") && !groupPanel().view().plainText().startsWith(hard));
		shot(frame, "q5-group-others");
	}

	private static boolean carlHas(Friend carl, String id, String text) throws Exception {
		return carl.manager.groups().with(id, n -> n.messages()).stream().anyMatch(l -> text.equals(l.text));
	}

	@Test(timeout = 120000)
	public void theFilesArePreparedBeforeTheyLeave() throws Exception {
		File picture = new File(dir, "IMG_0001.png");
		BufferedImage image = new BufferedImage(1800, 1200, BufferedImage.TYPE_INT_RGB);
		for (int y = 0; y < 1200; y++) {
			for (int x = 0; x < 1800; x++) {
				image.setRGB(x, y, x * 255 / 1800 << 16 | y * 255 / 1200 << 8 | (x * y >> 6 & 31));
			}
		}
		ImageIO.write(image, "png", picture);
		File note = new File(dir, "notes.txt");
		Files.write(note.toPath(), "hello".getBytes("UTF-8"));
		SendFilesDialog s = GuiTestSupport.edt(() -> new SendFilesDialog(frame, "Bob", Arrays.asList(picture, note), frame.emoji()));
		GuiTestSupport.edt(() -> {
			((javax.swing.JComboBox<?>) GuiTestSupport.get(s, "size")).setSelectedIndex(3);
			s.dialog().pack();
			return null;
		});
		waitFor("measured", () -> ((javax.swing.JLabel) GuiTestSupport.get(s, "total")).getText().contains("\u2192"));
		Thread.sleep(300); // the small picture
		shot(s.dialog(), "q5-send");
		assertEquals(1024, ImageIO.read(new java.io.ByteArrayInputStream(s.files().get(0).ready().data)).getWidth());
		JDialog e = GuiTestSupport.edt(() -> {
			JDialog x = s.editor(s.files().get(0));
			x.addNotify();
			x.validate();
			return x;
		});
		Thread.sleep(1500);
		shot(e, "q6-editor");
		dispose(e);
		dispose(s.dialog());
	}

	private void sendFile(String name, int size) throws Exception {
		File f = new File(dir, name);
		java.nio.file.Files.write(f.toPath(), new byte[size]);
		GuiTestSupport.call(frame, "sendNow", item("Bob").contact, java.util.Collections.singletonList(new OutgoingFile(f)));
	}

	/** Bob goes on writing while the window closes: each text is in the saved chat, or comes the next time */
	@Test(timeout = 180000)
	public void whatComesWhileTheChatClosesIsNotLost() throws Exception {
		Friend bob = bob();
		manager().setPersistent(item("Bob").contact, true);
		LinkContact me = bob.manager.contacts().get(0);
		final int[] wrote = { 0 };
		for (int round = 0; round < 4; round++) {
			final boolean[] enough = { false };
			Thread writing = new Thread(() -> {
				try {
					while (!enough[0]) {
						bob.manager.send(me, "n" + wrote[0]++);
						Thread.sleep(3);
					}
				} catch (Exception e) {
					// the count shows it
				}
			});
			int before = lines(item("Bob").contact).size();
			writing.start();
			waitFor("some", () -> lines(item("Bob").contact).size() > before + 20);
			close();
			enough[0] = true;
			writing.join();
			open();
			bob.manager.setAddresses(me, Arrays.asList("127.0.0.1:" + manager().listenPort()), "");
			bob.manager.connectNow(me);
			waitFor("the rest", () -> me.queued() == 0 && me.state() == LinkContact.State.ONLINE);
			Thread.sleep(500);
		}
		List<String> want = new ArrayList<String>();
		for (int i = 0; i < wrote[0]; i++) {
			want.add("n" + i);
		}
		List<String> got = new ArrayList<String>();
		for (ChatMessage m : lines(item("Bob").contact)) {
			got.add(m.text);
		}
		List<String> lost = new ArrayList<String>(want);
		lost.removeAll(got);
		assertEquals("lost", "[]", lost.toString());
		assertEquals(want, got);
	}

	/** The only line is still in line when the chat is closed, and its write goes wrong: the closing waits for it, and tries again */
	@Test(timeout = 90000)
	public void theClosingWaitsForWhatIsBeingWritten() throws Exception {
		LinkContact c = savedChat();
		java.util.concurrent.ExecutorService saver = (java.util.concurrent.ExecutorService) GuiTestSupport.get(frame, "saver");
		File file = saved(c, ".hist");
		GuiTestSupport.edt(() -> {
			saver.execute(() -> {
				try {
					Thread.sleep(500);
				} catch (InterruptedException e) {
					// now
				}
				file.mkdirs(); // no file can be written in the place of a folder
			});
			came(c, "first");
			GuiTestSupport.call(frame, "writeNow", c);
			saver.execute(() -> file.delete());
			GuiTestSupport.call(frame, "flush", false);
			return null;
		});
		assertEquals(Arrays.asList("first"), onDisk(c));
	}

	/** It could not be written, then the chat was not to be saved any more and it was deleted: it does not come back when it is saved again */
	@Test(timeout = 90000)
	public void aLineDeletedWhileNothingIsSavedDoesNotComeBack() throws Exception {
		LinkContact c = savedChat();
		java.util.concurrent.ExecutorService saver = (java.util.concurrent.ExecutorService) GuiTestSupport.get(frame, "saver");
		File file = saved(c, ".hist");
		saver.submit(() -> file.mkdirs()).get();
		GuiTestSupport.edt(() -> {
			came(c, "deleted");
			GuiTestSupport.call(frame, "writeNow", c);
			return null;
		});
		saver.submit(() -> file.delete()).get();
		GuiTestSupport.edt(() -> {
			manager().setPersistent(c, false);
			GuiTestSupport.call(frame, "removeLine", c, lines(c).get(0));
			manager().setPersistent(c, true);
			came(c, "kept");
			GuiTestSupport.call(frame, "writeNow", c);
			return null;
		});
		saver.submit(() -> null).get();
		assertEquals(Arrays.asList("kept"), onDisk(c));
	}

	/** Another program holds the file for a moment (on Windows): what could not be written goes before what came later, or the chat would be read in another order */
	@Test(timeout = 90000)
	public void aWriteThatFailedDoesNotChangeTheOrder() throws Exception {
		Friend bob = bob();
		LinkContact c = item("Bob").contact;
		manager().setPersistent(c, true);
		LinkContact me = bob.manager.contacts().get(0);
		bob.manager.send(me, "zero");
		waitFor("zero on the disk", () -> lines(c).size() == 1 && lines(c).get(0).persisted);
		java.util.concurrent.ExecutorService saver = (java.util.concurrent.ExecutorService) GuiTestSupport.get(frame, "saver");
		java.util.concurrent.CountDownLatch go = new java.util.concurrent.CountDownLatch(1);
		try (java.io.RandomAccessFile other = new java.io.RandomAccessFile(saved(c, ".hist"), "rw")) {
			saver.execute(() -> {
				try {
					go.await();
				} catch (InterruptedException e) {
					// now
				}
			});
			java.nio.channels.FileLock held = other.getChannel().lock();
			bob.manager.send(me, "one");
			waitFor("one is in line", () -> lines(c).size() == 2 && lines(c).get(1).saving);
			saver.execute(() -> {
				try {
					held.release();
				} catch (java.io.IOException e) {
					// the test shows it
				}
			});
			bob.manager.send(me, "two");
			waitFor("two is in line", () -> lines(c).size() == 3 && lines(c).get(2).saving);
			go.countDown();
			bob.manager.send(me, "three");
			waitFor("all on the disk", () -> lines(c).size() == 4 && lines(c).stream().allMatch(m -> m.persisted));
		} finally {
			go.countDown();
		}
		close();
		open();
		List<String> got = new ArrayList<String>();
		for (ChatMessage m : lines(item("Bob").contact)) {
			got.add(m.text);
		}
		assertEquals(Arrays.asList("zero", "one", "two", "three"), got);
	}

	/** The window is closed while a file leaves: it is kept, and leaves the next time */
	@Test(timeout = 90000)
	public void aFileThatIsLeavingIsNotLostWhenTheChatCloses() throws Exception {
		Friend bob = bob();
		pick("Bob");
		manager().setPersistent(item("Bob").contact, true);
		sendFile("big.bin", 45 << 20);
		waitFor("it is there at once", () -> lines("Bob").size() == 1);
		close();
		assertFalse("it had no time to arrive", bob.files.contains("big.bin " + (45 << 20))); // at most he knows that it was interrupted
		assertEquals(1, waitingFiles());
		open();
		assertEquals("big.bin", lines("Bob").get(0).fileName);
	}

	@Test(timeout = 90000)
	public void filesLeaveInTheOrderChosen() throws Exception {
		Friend bob = bob();
		pick("Bob");
		List<OutgoingFile> files = new ArrayList<OutgoingFile>();
		List<String> names = new ArrayList<String>();
		for (int kb : new int[] { 20000, 5000, 300, 1 }) {
			File f = new File(dir, "doc" + names.size() + ".zip");
			Files.write(f.toPath(), new byte[kb * 1024]);
			files.add(new OutgoingFile(f));
			names.add(f.getName() + " " + kb * 1024);
		}
		GuiTestSupport.call(frame, "sendNow", item("Bob").contact, files);
		waitFor("all", () -> bob.files.size() == 4);
		assertEquals(names, new ArrayList<String>(bob.files));
	}

	/** What waits for who is away can still be taken back */
	@Test(timeout = 90000)
	public void aTextThatWaitsAndIsDeletedNeverLeaves() throws Exception {
		Identity id = Identity.generate();
		File state = new File(dir, "bob.state");
		Friend bob = new Friend(id, state);
		friends.add(bob);
		meet(bob);
		pick("Bob");
		bob.manager.close();
		waitFor("Bob away", () -> !item("Bob").contact.isHere());
		write(frame, "by mistake");
		write(frame, "this one yes");
		GuiTestSupport.edt(() -> {
			frame.delete(line("by mistake"), false);
			return null;
		});
		Friend back = new Friend(id, state);
		friends.add(back);
		back.manager.setAddresses(back.me(), Arrays.asList("127.0.0.1:" + manager().listenPort()), "");
		back.manager.connectNow(back.me());
		waitFor("the other one", () -> back.texts.contains("this one yes"));
		Thread.sleep(500);
		assertEquals(Arrays.asList("this one yes"), new ArrayList<String>(back.texts));
	}

	@Test(timeout = 90000)
	public void theQuotedMessageIsKeptWithTheDraft() throws Exception {
		Friend bob = bob();
		manager().groups().create("Trip", "Me");
		waitFor("group", () -> item("Trip") != null);
		pick("Bob");
		bob.manager.send(bob.me(), "Shall we meet?");
		waitFor("question", () -> lines("Bob").size() == 1);
		GuiTestSupport.edt(() -> {
			frame.reply(line("Shall we meet?"));
			((javax.swing.JTextArea) GuiTestSupport.get(frame, "input")).setText("at nine");
			return null;
		});
		pick("Trip");
		assertFalse("not in another chat", GuiTestSupport.edt(() -> ((ReplyBar) GuiTestSupport.get(frame, "replyBar")).isVisible()));
		pick("Bob");
		GuiTestSupport.call(frame, "sendInput");
		waitFor("answer", () -> bob.texts.contains("> Shall we meet?\nat nine"));
	}

	/** Words without a space wrap too: nothing ends outside the bubble */
	@Test(timeout = 90000)
	public void aLongLinkStaysInItsBubble() throws Exception {
		Friend bob = bob();
		bob.manager.send(bob.me(), "hello");
		waitFor("the chat", () -> lines("Bob") != null && lines("Bob").size() == 1);
		lines("Bob").add(new ChatMessage(false, 1, "Look: https://www.example.com/dp/B0CHX1W1XY/ref=sr_1_3?crid=2M096C61O4MLT&keywords=cable+jack+guitar&qid=1703975321&sprefix=cable+jack%2Caps%2C112&sr=8-3 and tell me", null));
		lines("Bob").add(new ChatMessage(true, 2, "sha256 9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08 of the release", null));
		pick(null);
		pick("Bob");
		GuiTestSupport.edt(() -> {
			frame.validate();
			assertTrue(textsInside((Container) GuiTestSupport.get(frame, "chatView")) >= 2);
			return null;
		});
	}

	private static int textsInside(Container c) throws Exception {
		int found = 0;
		for (Component x : c.getComponents()) {
			if (x instanceof ChatView.TextBox && x.getWidth() > 0) {
				found++;
				ChatView.TextBox box = (ChatView.TextBox) x;
				for (int i = 0; i <= box.getDocument().getLength(); i++) {
					java.awt.Rectangle r = box.modelToView(i);
					assertTrue("character " + i, r == null || r.x <= box.getWidth());
				}
			} else if (x instanceof Container) {
				found += textsInside((Container) x);
			}
		}
		return found;
	}

	/** The disk does not finish in time while ScreepT ends: the contacts are told that we are gone all the same, and nothing is confirmed */
	@Test(timeout = 120000)
	public void whoLeavesWithASlowDiskSaysGoodbyeAllTheSame() throws Exception {
		LinkContact c = savedChat();
		Friend bob = friends.get(0);
		java.util.concurrent.ExecutorService saver = (java.util.concurrent.ExecutorService) GuiTestSupport.get(frame, "saver");
		java.util.concurrent.CountDownLatch disk = new java.util.concurrent.CountDownLatch(1);
		java.lang.reflect.Field shown = LinkChatFrame.class.getDeclaredField("instance");
		shown.setAccessible(true);
		shown.set(null, frame);
		try {
			saver.execute(() -> {
				try {
					disk.await(60, java.util.concurrent.TimeUnit.SECONDS);
				} catch (InterruptedException e) {
					// closing
				}
			});
			long began = System.currentTimeMillis();
			LinkChatFrame.saveOnAppExit();
			long took = System.currentTimeMillis() - began;
			assertFalse("confirmed without knowing", isConfirmed());
			assertTrue("the end took ms " + took, took < 25000);
			waitFor("Bob is told", () -> bob.me().state() == LinkContact.State.OFFLINE);
		} finally {
			disk.countDown();
			shown.set(null, null);
		}
	}

	private ChatMessage came(LinkContact c, String text) throws Exception {
		ChatMessage m = new ChatMessage(false, System.currentTimeMillis(), text, null);
		GuiTestSupport.call(frame, "remember", c, m);
		return m;
	}

	/** What the engine would tell who wrote, now or at the end of ScreepT */
	private boolean isConfirmed() {
		try {
			frame.messagesStored();
			return true;
		} catch (IllegalStateException e) {
			return false;
		}
	}

	private LinkContact savedChat() throws Exception {
		bob();
		LinkContact c = item("Bob").contact;
		manager().setPersistent(c, true);
		return c;
	}

	private File saved(LinkContact c, String end) {
		return new File(dir, "link_chat_" + c.id().substring(0, Math.min(32, c.id().length())) + end);
	}

	private List<String> onDisk(LinkContact c) throws Exception {
		List<String> texts = new ArrayList<String>();
		for (screept.crypter.link.LinkHistory.Entry e : ((screept.crypter.link.LinkHistory) GuiTestSupport.get(frame, "history")).load(c.id())) {
			texts.add(e.text);
		}
		return texts;
	}

	/** Two writes of a chat in line: the first goes wrong, the second works before the window hears of it */
	@Test(timeout = 90000)
	public void aTextThatCouldNotBeWrittenIsNotHiddenByTheNextOne() throws Exception {
		LinkContact c = savedChat();
		java.util.concurrent.ExecutorService saver = (java.util.concurrent.ExecutorService) GuiTestSupport.get(frame, "saver");
		File file = saved(c, ".hist");
		GuiTestSupport.edt(() -> {
			saver.execute(() -> file.mkdirs()); // no file can be written in the place of a folder
			came(c, "first");
			GuiTestSupport.call(frame, "writeNow", c);
			saver.execute(() -> file.delete());
			came(c, "second");
			GuiTestSupport.call(frame, "writeNow", c);
			GuiTestSupport.call(frame, "saveLast"); // as when ScreepT ends here
			return null;
		});
		assertTrue("the first goes with the second", isConfirmed());
		assertEquals(Arrays.asList("first", "second"), onDisk(c));
	}

	/** A line is deleted while a new text is not written yet, and the file cannot be written again */
	@Test(timeout = 90000)
	public void aTextKeptByADeletionThatGoesWrongIsNotConfirmed() throws Exception {
		LinkContact c = savedChat();
		ChatMessage old = GuiTestSupport.edt(() -> came(c, "old"));
		assertTrue(isConfirmed());
		File blocked = saved(c, ".hist.tmp");
		assertTrue(blocked.mkdirs());
		GuiTestSupport.edt(() -> {
			came(c, "new");
			GuiTestSupport.call(frame, "removeLine", c, old);
			GuiTestSupport.call(frame, "saveLast");
			return null;
		});
		boolean told = isConfirmed();
		List<String> then = onDisk(c);
		assertFalse("told as arrived, on the disk there is " + then, told);
		GuiTestSupport.set(frame, "lastSave", null);
		assertTrue("added", isConfirmed());
		assertTrue(onDisk(c).contains("new"));
	}

	private java.util.concurrent.ExecutorService saver() throws Exception {
		return (java.util.concurrent.ExecutorService) GuiTestSupport.get(frame, "saver");
	}

	private static void hold(java.util.concurrent.CountDownLatch disk) {
		try {
			disk.await(60, java.util.concurrent.TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			// closing
		}
	}

	/** A line is deleted, the disk is slow, a text comes and the window closes: the file is written again without the line, and with the text */
	@Test(timeout = 90000)
	public void aTextThatComesAfterADeletionStillInLineIsNotWrittenOver() throws Exception {
		LinkContact c = savedChat();
		ChatMessage old = GuiTestSupport.edt(() -> came(c, "old"));
		assertTrue(isConfirmed());
		java.util.concurrent.CountDownLatch disk = new java.util.concurrent.CountDownLatch(1);
		new Thread(() -> {
			try {
				Thread.sleep(700);
			} catch (InterruptedException e) {
				// goes on
			}
			disk.countDown();
		}).start();
		GuiTestSupport.edt(() -> {
			came(c, "kept");
			saver().execute(() -> hold(disk));
			GuiTestSupport.call(frame, "removeLine", c, old);
			came(c, "last");
			assertTrue(frame.flush(false));
			GuiTestSupport.call(frame, "saveLast");
			return null;
		});
		boolean told = isConfirmed();
		assertEquals("told as arrived: " + told, Arrays.asList("kept", "last"), onDisk(c));
		assertTrue(told);
	}

	/** The disk writes nothing for too long: the window goes on, nothing is confirmed, and what was in line is written later, once */
	@Test(timeout = 90000)
	public void aSaveThatIsNotWaitedForIsNotDoneTwice() throws Exception {
		LinkContact c = savedChat();
		java.util.concurrent.CountDownLatch disk = new java.util.concurrent.CountDownLatch(1);
		long took = GuiTestSupport.edt(() -> {
			saver().execute(() -> hold(disk));
			came(c, "slow");
			long began = System.currentTimeMillis();
			frame.flush(false);
			return System.currentTimeMillis() - began;
		});
		assertTrue("waited ms " + took, took < 15000);
		assertFalse(isConfirmed());
		disk.countDown();
		waitFor("known as written", () -> lines(c).stream().allMatch(m -> m.persisted));
		assertTrue(isConfirmed());
		assertEquals(Arrays.asList("slow"), onDisk(c));
	}

	/** Two contacts write at once: the turn of one takes the text of the other out of the line */
	@Test(timeout = 90000)
	public void aTextNotYetInTheWindowIsNotConfirmed() throws Exception {
		LinkContact c = savedChat();
		@SuppressWarnings("unchecked")
		java.util.Queue<Runnable> arrivals = (java.util.Queue<Runnable>) GuiTestSupport.get(frame, "arrivals");
		arrivals.add(() -> { // in the line, its turn not asked yet
		});
		frame.messageReceived(c, "mine", System.currentTimeMillis());
		assertTrue(isConfirmed());
		assertEquals(Arrays.asList("mine"), onDisk(c));
	}

	/** The window is busy: a turn asked before takes all that came, and each thing keeps its place */
	@Test(timeout = 90000)
	public void whatComesWhileTheWindowIsBusyKeepsItsOrder() throws Exception {
		LinkContact c = savedChat();
		java.util.concurrent.CountDownLatch busy = new java.util.concurrent.CountDownLatch(1);
		javax.swing.SwingUtilities.invokeLater(() -> hold(busy));
		Thread other = new Thread(frame::messagesStored); // of another contact
		other.setDaemon(true);
		other.start();
		while (other.getState() != Thread.State.WAITING && other.getState() != Thread.State.TIMED_WAITING) {
			Thread.sleep(5); // the turn is asked
		}
		frame.fileProgress(c, 7, true, "photo.bin", 0, 3);
		frame.fileFinished(c, 7, true, "photo.bin", new byte[] { 1, 2, 3 }, null, System.currentTimeMillis());
		frame.typing(c, true);
		frame.messageReceived(c, "written", System.currentTimeMillis());
		busy.countDown();
		GuiTestSupport.edt(() -> null);
		List<ChatMessage> lines = lines(c);
		assertEquals("one line for the file, one for the text", 2, lines.size());
		assertFalse("in transfer for ever", lines.get(0).transferring || lines.get(1).transferring);
		assertTrue(((java.util.Map<?, ?>) GuiTestSupport.get(frame, "incomingFiles")).isEmpty());
		assertFalse("writing after its text came", ((java.util.Map<?, ?>) GuiTestSupport.get(frame, "typingUntil")).containsKey(c.id()));
	}

	/** Saving switched on and off at once, before the first write: the file that comes after is asked about and goes */
	@Test(timeout = 90000)
	public void savingSwitchedOnAndOffAtOnceLeavesNothing() throws Exception {
		LinkContact c = savedChat();
		manager().setPersistent(c, false);
		GuiTestSupport.edt(() -> came(c, "private"));
		pick(null);
		pick("Bob");
		java.util.concurrent.CountDownLatch disk = new java.util.concurrent.CountDownLatch(1);
		final javax.swing.JCheckBox box = (javax.swing.JCheckBox) GuiTestSupport.get(frame, "persistBox");
		GuiTestSupport.edt(() -> {
			saver().execute(() -> hold(disk));
			box.doClick(0);
			box.doClick(0);
			return null;
		});
		final List<String> names = new ArrayList<String>();
		GuiTestSupport.set(frame, "exitPrompt", (Function<List<String>, Integer>) n -> {
			names.addAll(n);
			disk.countDown();
			return LinkChatFrame.EXIT_DELETE;
		});
		GuiTestSupport.set(frame, "losePrompt", (Function<List<LinkContact>, Integer>) l -> {
			disk.countDown();
			return LinkChatFrame.EXIT_DELETE;
		});
		close();
		assertEquals(0, historyFiles().length);
		assertEquals(Arrays.asList("Bob"), names);
	}

	/** "Delete" to the first question, "Cancel" to the second: nothing was done, and the saved chat is whole */
	@Test(timeout = 90000)
	public void whoCancelsTheExitHasDeletedNothing() throws Exception {
		LinkContact c = savedChat();
		GuiTestSupport.edt(() -> came(c, "saved"));
		assertTrue(isConfirmed());
		pick(null);
		pick("Bob");
		final javax.swing.JCheckBox box = (javax.swing.JCheckBox) GuiTestSupport.get(frame, "persistBox");
		GuiTestSupport.edt(() -> {
			box.doClick(0);
			GuiTestSupport.call(c, "setSaveChosen", false);
			came(c, "only here");
			return null;
		});
		GuiTestSupport.set(frame, "exitPrompt", (Function<List<String>, Integer>) n -> LinkChatFrame.EXIT_DELETE);
		GuiTestSupport.set(frame, "losePrompt", (Function<List<LinkContact>, Integer>) l -> LinkChatFrame.EXIT_STAY);
		GuiTestSupport.edt(() -> {
			frame.requestClose();
			return null;
		});
		assertNotNull("still open", manager());
		GuiTestSupport.edt(() -> {
			box.doClick(0);
			return null;
		});
		assertTrue(isConfirmed());
		assertEquals(Arrays.asList("saved", "only here"), onDisk(c));
	}

	/** Something nobody thought of goes wrong while writing */
	@Test(timeout = 90000)
	public void aTextWhoseWriteEndsWithAnUnexpectedErrorIsNotConfirmed() throws Exception {
		LinkContact c = savedChat();
		GuiTestSupport.edt(() -> {
			Object history = GuiTestSupport.get(frame, "history");
			came(c, "x");
			GuiTestSupport.set(frame, "history", null); // who writes meets a NullPointerException
			GuiTestSupport.call(frame, "writeNow", c);
			GuiTestSupport.set(frame, "history", history);
			GuiTestSupport.call(frame, "saveLast");
			return null;
		});
		assertFalse(isConfirmed());
		GuiTestSupport.set(frame, "lastSave", null);
		assertTrue("written again", isConfirmed());
		assertEquals(Arrays.asList("x"), onDisk(c));
	}

	private static final String[] HARD_TEXTS = { "ok", "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67\uD83C\uDDEE\uD83C\uDDF9\uD83D\uDC4D\uD83C\uDFFD", "\u0645\u0631\u062D\u0628\u0627 ScreepT 123 \u05E9\u05DC\u05D5\u05DD", "a\u0301e\u0300 perch\u00e9 \u00e8 cos\u00ec", "**bold** `code` <b>not html</b> &amp; {0} %s",
			"line one\nline two\n\n\tindented", "\u202Eright to left override\u202C end", "\u90AE\u4EF6\u5DF2\u53D1\u9001" };

	private static String repeat(String s, int times) {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < times; i++) {
			sb.append(s);
		}
		return sb.toString();
	}

	/** A chat of years: opening it, writing, receiving and reacting must not wait */
	@Test(timeout = 180000)
	public void aChatWithTenThousandMessagesIsQuickAndWhole() throws Exception {
		Friend bob = bob();
		LinkContact c = item("Bob").contact;
		manager().setPersistent(c, true);
		bob.manager.send(bob.me(), "the first");
		waitFor("the first", () -> lines(c).size() == 1);
		String id = c.id();
		int port = bob.manager.listenPort();
		close();
		Identity me = Identity.load(KeysDialog.identityFile(), PASSWORD);
		List<screept.crypter.link.LinkHistory.Entry> years = new ArrayList<screept.crypter.link.LinkHistory.Entry>();
		long start = System.currentTimeMillis() - 10000 * 60000L;
		for (int i = 0; i < 10000; i++) {
			years.add(new screept.crypter.link.LinkHistory.Entry(i % 3 == 0, start + i * 60000L, HARD_TEXTS[i % HARD_TEXTS.length] + " " + i, null, null));
		}
		new screept.crypter.link.LinkHistory(dir, me).append(id, years, null);
		long t = System.nanoTime();
		open();
		long opened = (System.nanoTime() - t) / 1000000;
		t = System.nanoTime();
		pick("Bob");
		GuiTestSupport.edt(() -> null);
		long shown = (System.nanoTime() - t) / 1000000;
		assertEquals(10001, lines("Bob").size());
		waitFor("the line again", () -> item("Bob").contact.state() == LinkContact.State.ONLINE);
		t = System.nanoTime();
		for (int i = 0; i < 100; i++) {
			bob.manager.send(bob.me(), i % 2 == 0 ? "news " + i : "\uD83D\uDC4D\n>> news " + (i - 1));
		}
		waitFor("the news", () -> lines("Bob").size() == 10101);
		GuiTestSupport.edt(() -> null);
		long received = (System.nanoTime() - t) / 1000000;
		t = System.nanoTime();
		write(frame, "mine");
		GuiTestSupport.edt(() -> null);
		long written = (System.nanoTime() - t) / 1000000;
		System.out.println("10000 messages: open " + opened + " ms, show " + shown + " ms, 100 received " + received + " ms, one written " + written + " ms");
		waitFor("arrived", () -> bob.texts.contains("mine"));
		close();
		open();
		assertEquals(10102, lines("Bob").size());
		assertTrue("one written " + written, written < 2000);
		assertTrue("shown " + shown, shown < 10000);
	}

	/** What is hard to draw, to cut and to keep: it arrives, is shown, copied and saved as it was written. Both languages of the owner */
	@Test(timeout = 180000)
	public void hardTextsArriveAreSavedAndCopiedAsTheyWereWritten() throws Exception {
		Friend bob = bob();
		LinkContact c = item("Bob").contact;
		manager().setPersistent(c, true);
		String before = I18n.getLanguage();
		List<String> sent = new ArrayList<String>();
		try {
			for (String language : new String[] { "it", "en" }) {
				I18n.setLanguage(language);
				pick("Bob");
				for (String s : HARD_TEXTS) {
					write(frame, s + " " + language);
					bob.manager.send(bob.me(), s + " da Bob " + language);
					sent.add(s + " " + language);
				}
				String huge = repeat("\uD83D\uDE00 molto lungo, senza fine. ", 600) + language; // more than one letter and one frame
				write(frame, huge);
				sent.add(huge);
				String oneWord = repeat("x", 19000) + language;
				write(frame, oneWord);
				sent.add(oneWord);
				// a very long one goes in more parts, and the marks that turn a text round do not get in
				String whole = String.join("", sent).replaceAll("[\\u202A-\\u202E]", "");
				waitFor("all there", () -> String.join("", new ArrayList<String>(bob.texts)).length() >= whole.length());
				assertEquals(whole, String.join("", bob.texts));
			}
		} finally {
			I18n.setLanguage(before);
		}
		waitFor("all here", () -> lines(c).size() == sent.size() + 2 * HARD_TEXTS.length);
		close();
		open();
		List<String> mine = new ArrayList<String>();
		for (ChatMessage m : lines("Bob")) {
			if (m.mine) {
				mine.add(m.text);
			}
		}
		assertEquals(sent, mine);
		pick("Bob");
		assertTrue(chatText().contains("\u0645\u0631\u062D\u0628\u0627"));
	}

	/** Somebody writes a lot while nobody looks: the window does not stop */
	@Test(timeout = 90000)
	public void manyMessagesTogetherDoNotStopTheWindow() throws Exception {
		Friend bob = bob();
		pick("Bob");
		final int n = 1500;
		for (int i = 0; i < n; i++) {
			bob.manager.send(bob.me(), i % 3 == 2 ? "\uD83D\uDC4D\n>> message " + (i - 1) : "message " + i);
		}
		long worst = 0;
		long end = System.currentTimeMillis() + 60000;
		while (lines("Bob").size() < n && System.currentTimeMillis() < end) {
			long t = System.nanoTime();
			GuiTestSupport.edt(() -> null);
			worst = Math.max(worst, (System.nanoTime() - t) / 1000000);
			Thread.sleep(10);
		}
		assertEquals(n, lines("Bob").size());
		assertTrue("stopped for ms " + worst, worst < 5000);
	}

	private int waitingFiles() {
		return dir.listFiles((d, n) -> n.startsWith("link_chat_waiting_")).length;
	}

	/** Who is away gets the files when they come back, once and in order, also if this chat was closed in the meantime */
	@Test(timeout = 180000)
	public void filesWaitForWhoIsAway() throws Exception {
		Identity id = Identity.generate();
		File state = new File(dir, "bob.state");
		Friend bob = new Friend(id, state);
		friends.add(bob);
		meet(bob);
		pick("Bob");
		sendFile("now.bin", 100);
		waitFor("the first at once", () -> bob.files.contains("now.bin 100"));
		bob.manager.close();
		waitFor("Bob away", () -> !item("Bob").contact.isHere());
		sendFile("one.bin", 3000);
		sendFile("two.bin", 4000);
		sendFile("changed my mind.bin", 5000);
		waitFor("kept on the disk", () -> waitingFiles() == 3);
		shot(frame, "w1-files-wait");
		List<ChatMessage> lines = lines("Bob");
		assertTrue(lines.get(1).queued && lines.get(1).error == null);
		GuiTestSupport.edt(() -> {
			frame.delete(lines("Bob").get(3), false);
			return null;
		});
		waitFor("one given up", () -> waitingFiles() == 2);
		close();
		open();
		pick("Bob");
		assertEquals("they come back, and still wait", 3, lines("Bob").size());
		assertTrue(!lines("Bob").get(0).queued && lines("Bob").get(1).queued && lines("Bob").get(2).queued);

		Friend back = new Friend(id, state);
		friends.add(back);
		back.manager.setAddresses(back.me(), Arrays.asList("127.0.0.1:" + manager().listenPort()), "");
		back.manager.connectNow(back.me());
		waitFor("both arrived", () -> back.files.size() == 2);
		assertEquals(Arrays.asList("one.bin 3000", "two.bin 4000"), new ArrayList<String>(back.files));
		waitFor("nothing waits any more", () -> waitingFiles() == 0);
		close();
		open();
		assertEquals(3, lines("Bob").size());
		for (ChatMessage m : lines("Bob")) {
			assertTrue(m.fileName, !m.queued && m.error == null && m.hasData());
		}
		Thread.sleep(1500);
		assertEquals("nothing twice", 2, back.files.size());
	}

	@SuppressWarnings("unchecked")
	private List<ChatMessage> lines(String title) throws Exception {
		return ((java.util.Map<String, List<ChatMessage>>) GuiTestSupport.get(frame, "chats")).get(item(title).contact.id());
	}

	/** The one who invites has closed the chat: it is said, it can be given up, and it works as soon as they are back */
	@Test(timeout = 180000)
	public void anInviteWaitsForWhoMadeIt() throws Exception {
		Identity id = Identity.generate();
		File state = new File(dir, "ann.state");
		Friend ann = new Friend(id, state);
		friends.add(ann);
		int port = ann.manager.listenPort();
		String invite = ann.manager.createInvite(false, Arrays.asList("127.0.0.1:" + port), 60).toText();
		ann.manager.close();
		JDialog d = GuiTestSupport.edt(() -> frame.buildJoinDialog(invite));
		press(d.getRootPane(), "chat.join_connect");
		String waiting = I18n.fmt("chat.join_waiting", "@").split("@")[0];
		waitFor("it waits", () -> banners().contains(waiting));
		assertFalse("the window of the invite is closed", GuiTestSupport.edt(d::isDisplayable));
		shot(frame, "w2-invite-waits");
		press((Container) GuiTestSupport.get(frame, "globalBanners"), "chat.cancel");
		waitFor("given up", () -> !banners().contains(waiting) && manager().waitingJoins().isEmpty());
		manager().waitForInviter(invite, null, false, false, null);

		Friend back = new Friend(id, state, port);
		friends.add(back);
		long end = System.currentTimeMillis() + 60000;
		while (model().isEmpty() && System.currentTimeMillis() < end) {
			Thread.sleep(200);
		}
		waitFor("Ann online", () -> model().size() == 1 && model().get(0).contact.state() == LinkContact.State.ONLINE);
		waitFor("nothing waits", () -> !banners().contains(waiting));
	}

	/** Files that carry this id in their name */
	private int named(String id) {
		return dir.listFiles((d, n) -> n.contains(id)).length;
	}

	/** Right click > the last entry, which deletes */
	private void menu(String title) throws Exception {
		GuiTestSupport.edt(() -> {
			JPopupMenu menu = frame.chatMenu(item(title));
			((JMenuItem) menu.getComponent(menu.getComponentCount() - 1)).doClick(0);
			return null;
		});
	}

	@Test(timeout = 120000)
	public void whatIsBeingWrittenStaysWithItsChat() throws Exception {
		bob();
		manager().groups().create("Trip", "Me");
		waitFor("the group in the list", () -> item("Trip") != null);
		pick("Bob");
		GuiTestSupport.edt(() -> {
			((JTextArea) GuiTestSupport.get(frame, "input")).setText("only for Bob");
			return null;
		});
		pick("Trip");
		assertEquals("", GuiTestSupport.edt(() -> groupPanel().input().getText()));
		pick("Bob");
		assertEquals("only for Bob", GuiTestSupport.edt(() -> ((JTextArea) GuiTestSupport.get(frame, "input")).getText()));
	}

	@Test(timeout = 120000)
	public void aGroupFromTheRequestToTheReturnAfterLeaving() throws Exception {
		press(frame, "chat.understood");
		String id = manager().groups().create("Trip", "Me");
		waitFor("the group in the list", () -> item("Trip") != null);
		pick("Trip");
		assertTrue(groupPanel().bannerText(), groupPanel().bannerText().contains(I18n.t("chat.group_alone")));
		write(groupPanel(), "before Carl");
		waitFor("my text", () -> groupPanel().view().plainText().contains("before Carl"));

		Friend carl = friend("carl.state");
		join(carl, id);
		waitFor("the request is asked in the window", () -> banners().contains("Carl"));
		assertTrue("marked in the list", item("Trip").asks);
		shot(frame, "3-group-request");
		press(frame, "chat.accept");
		waitFor("Carl is in", () -> carl.manager.groups().with(id, n -> n.isMember() && n.canWrite()));
		waitFor("the question is gone", () -> banners().isEmpty() && !item("Trip").asks);

		pick(null);
		carl.manager.groups().send(id, "hello from Carl");
		waitFor("unread in the group", () -> item("Trip").unread == 1 && item("Trip").preview.contains("hello from Carl"));
		pick("Trip");
		assertEquals(0, item("Trip").unread);
		assertTrue(groupPanel().view().plainText().contains("hello from Carl"));
		shot(frame, "4-group");

		carl.manager.groups().leave(id);
		waitFor("alone again", () -> groupPanel().bannerText().contains(I18n.t("chat.group_alone")));
		join(carl, id);
		waitFor("asks again", () -> banners().contains("Carl"));
		press(frame, "chat.accept");
		waitFor("back and able to write", () -> carl.manager.groups().with(id, n -> n.isMember() && n.canWrite()));
		carl.manager.groups().send(id, "I am back");
		waitFor("their new message", () -> groupPanel().view().plainText().contains("I am back"));
		waitFor("they read the past too", () -> {
			for (GroupNode.Line l : carl.manager.groups().with(id, n -> n.messages())) {
				if ("before Carl".equals(l.text)) {
					return true;
				}
			}
			return false;
		});

		menu("Trip");
		assertTrue(asked.get(0), asked.get(0).contains("Trip"));
		waitFor("gone from the list", () -> item("Trip") == null);
		waitFor("Carl knows I left", () -> carl.manager.groups().with(id, n -> n.memberNames().size() == 1));
		close();
		open();
		assertNull(item("Trip"));
	}

	private void join(Friend who, String groupId) throws Exception {
		who.manager.groups().join(manager().groups().invite(groupId, false, Arrays.asList("127.0.0.1:" + manager().listenPort()), 10).toText(), "Carl", true);
	}

	@Test(timeout = 120000)
	public void whoEntersAGroupSeesWhatTheyAreWaitingFor() throws Exception {
		Friend ann = friend("ann.state");
		String id = ann.manager.groups().create("Choir", "Ann");
		ann.manager.groups().send(id, "old text");
		String invite = ann.manager.groups().invite(id, false, Arrays.asList("127.0.0.1:" + ann.manager.listenPort()), 10).toText();
		manager().groups().join(invite, "Me", false);
		waitFor("the group is listed at once", () -> item("Choir") != null);
		pick("Choir");
		assertTrue(groupPanel().bannerText(), groupPanel().bannerText().contains(I18n.t("chat.group_joining_text")));
		assertFalse("cannot write yet", GuiTestSupport.edt(() -> groupPanel().input().isEnabled()));
		shot(frame, "5-group-waiting");
		waitFor("the request arrives", () -> !ann.offers.isEmpty());
		ann.manager.groups().acceptJoin(ann.offers.remove(0));
		waitFor("I can write", () -> groupPanel().input().isEnabled());
		waitFor("who has only a code takes the name of the group", () -> item("Ann") != null);
		waitFor("one locked message, said once", () -> groupPanel().bannerText().contains(I18n.fmt("chat.group_locked_notice", 1)));
		assertFalse(groupPanel().view().plainText().contains("old text"));
		shot(frame, "6-group-locked");
		press(groupPanel(), "chat.group_history_ask");
		waitFor("the vote reaches Ann", () -> !ann.manager.groups().with(id, n -> n.decisions()).isEmpty());
		GroupNode.Decision d = ann.manager.groups().with(id, n -> n.decisions()).get(0);
		ann.manager.groups().approve(id, d.id);
		waitFor("the past opens", () -> groupPanel().view().plainText().contains("old text"));
		assertEquals("", groupPanel().bannerText());
	}

	@Test(timeout = 120000)
	public void readingFurtherUpIsNotDisturbedAndAPostponedVoteStaysInItsGroup() throws Exception {
		press(frame, "chat.understood");
		String id = manager().groups().create("Trip", "Me");
		for (int i = 0; i < 40; i++) {
			manager().groups().send(id, "line " + i);
		}
		Friend carl = friend("carl.state");
		join(carl, id);
		waitFor("the request", () -> banners().contains("Carl"));
		press(frame, "chat.accept");
		waitFor("Carl is in", () -> carl.manager.groups().with(id, n -> n.isMember() && n.canWrite()));
		waitFor("the list", () -> item("Bob") != null);
		pick("Trip");
		final javax.swing.JScrollBar bar = groupPanel().view().scroller().getVerticalScrollBar();
		waitFor("at the end", () -> bar.getValue() > 0 && bar.getValue() + bar.getVisibleAmount() >= bar.getMaximum() - 5);
		GuiTestSupport.edt(() -> {
			bar.setValue(100);
			return null;
		});
		carl.manager.send(carl.me(), "private");
		waitFor("private text", () -> item("Bob").unread == 1);
		carl.manager.groups().send(id, "in the group");
		waitFor("group text", () -> groupPanel().view().plainText().contains("in the group"));
		assertEquals(100, (int) GuiTestSupport.edt(() -> bar.getValue()));

		// Dora enters without asking for the past, and asks later: that is a vote
		Friend dora = friend("dora.state");
		dora.manager.groups().join(manager().groups().invite(id, false, Arrays.asList("127.0.0.1:" + manager().listenPort()), 10).toText(), "Dora", false);
		waitFor("Dora asks", () -> banners().contains("Dora"));
		press(frame, "chat.accept");
		waitFor("Dora is in", () -> dora.manager.groups().with(id, n -> n.isMember() && n.canWrite()));
		dora.manager.groups().requestHistory(id);
		waitFor("the vote", () -> banners().contains("Dora"));
		press(frame, "chat.group_later");
		assertFalse(banners().contains("Dora"));
		assertTrue("still marked", item("Trip").asks);
		assertTrue(groupPanel().bannerText(), groupPanel().bannerText().contains("Dora"));
		press(groupPanel(), "chat.group_approve");
		waitFor("given", () -> !groupPanel().bannerText().contains("Dora") && !item("Trip").asks);
		waitFor("counted", () -> dora.manager.groups().with(id, n -> n.myHistoryRequest() == null || n.myHistoryRequest().approvals >= 1));

		GuiTestSupport.edt(() -> {
			for (int i = 0; i < model().size(); i++) {
				if (!model().get(i).isGroup()) {
					JPopupMenu menu = frame.chatMenu(model().get(i));
					((JMenuItem) menu.getComponent(menu.getComponentCount() - 1)).doClick(0);
					break;
				}
			}
			return null;
		});
		assertTrue("the groups in common are named: " + asked.get(0), asked.get(0).contains("Trip"));
		write(groupPanel(), "sent just before closing");
		close();
		open();
		assertNotNull("not open: " + GuiTestSupport.edt(() -> ((javax.swing.JLabel) GuiTestSupport.get(frame, "unlockMessage")).getText()), manager());
		assertEquals("sent just before closing", manager().groups().with(id, n -> n.lastMessage() == null ? "nothing" : n.lastMessage().text));
	}

	/** The file of the groups cannot be replaced while the text is written, and can when the window closes (on Windows) */
	@Test(timeout = 120000)
	public void aGroupTextThatCouldNotBeSavedIsSavedWhenClosing() throws Exception {
		press(frame, "chat.understood");
		String id = manager().groups().create("Trip", "Me");
		waitFor("the group", () -> model().size() == 1);
		pick("Trip");
		File file = null;
		for (File f : dir.listFiles()) {
			if (f.getName().contains("group") && !f.getName().endsWith(".tmp")) {
				file = f;
			}
		}
		try (java.io.FileInputStream held = new java.io.FileInputStream(file)) {
			write(groupPanel(), "sent just before closing");
			waitFor("sent", () -> "sent just before closing".equals(manager().groups().with(id, n -> n.lastMessage() == null ? "" : n.lastMessage().text)));
		}
		close();
		open();
		assertEquals("sent just before closing", manager().groups().with(id, n -> n.lastMessage() == null ? "nothing" : n.lastMessage().text));
	}

	/** A slow PC, or a big group being synchronized: the groups are busy for some seconds while the window closes */
	@Test(timeout = 120000)
	public void aGroupTextWrittenJustBeforeClosingIsKeptAlsoOnASlowPc() throws Exception {
		press(frame, "chat.understood");
		String id = manager().groups().create("Trip", "Me");
		waitFor("the group", () -> model().size() == 1);
		pick("Trip");
		final Object groups = manager().groups();
		final java.util.concurrent.CountDownLatch busy = new java.util.concurrent.CountDownLatch(1);
		Thread slow = new Thread(() -> {
			synchronized (groups) {
				busy.countDown();
				try {
					Thread.sleep(5000);
				} catch (InterruptedException e) {
					// now
				}
			}
		});
		slow.start();
		busy.await();
		write(groupPanel(), "sent just before closing");
		close();
		slow.join();
		open();
		assertEquals("sent just before closing", manager().groups().with(id, n -> n.lastMessage() == null ? "nothing" : n.lastMessage().text));
	}

	@Test(timeout = 120000)
	public void aNewInviteToSomebodyWeKnowContinuesTheSameChat() throws Exception {
		Friend bob = bob();
		pick("Bob");
		write(frame, "first");
		waitFor("arrived", () -> bob.texts.contains("first"));
		String key = item("Bob").key();
		// Bob's PC forgot where we are: a new invite of ours, used by the same key
		bob.manager.disconnect(bob.me());
		LinkInvite again = manager().createInvite(false, Arrays.asList("127.0.0.1:" + manager().listenPort()), 10);
		bob.manager.acceptInvite(again.toText());
		waitFor("online again", () -> item("Bob").contact.state() == LinkContact.State.ONLINE);
		assertEquals(1, model().size());
		assertEquals(key, item("Bob").key());
		write(frame, "second");
		waitFor("arrived too", () -> bob.texts.contains("second"));
		assertTrue(chatText().contains("first") && chatText().contains("second"));
	}

	@Test(timeout = 120000)
	public void aNewAddressAndSomebodyAwayAreExplainedWithAButton() throws Exception {
		Friend bob = bob();
		pick("Bob");
		frame.ownAddressChanged("192.168.1.5", "10.0.0.7", false);
		bob.manager.close();
		friends.remove(bob);
		waitFor("the banner", () -> banners().contains("192.168.1.5") && banners().contains("10.0.0.7") && banners().contains("Bob"));
		shot(frame, "7-moved");
		assertEquals("said once", "", contactBanners());
		press((Container) GuiTestSupport.get(frame, "globalBanners"), "chat.understood");
		waitFor("the chat says what to do", () -> contactBanners().contains(I18n.fmt("chat.away_closed", "Bob")));
		assertFalse(banners().contains("10.0.0.7"));
		assertTrue(GuiTestSupport.edt(() -> button(frame, I18n.t("chat.invite_again")) != null));
		JDialog again = GuiTestSupport.edt(() -> frame.buildInviteDialog(null, item("Bob").contact));
		assertTrue(again.getTitle(), again.getTitle().contains("Bob"));
		fits(again);
		shot(again, "7-invite-again");
		dispose(again);
		String sub = GuiTestSupport.edt(() -> ((JLabel) GuiTestSupport.get(frame, "subtitle")).getText());
		assertEquals(I18n.fmt("chat.last_seen", ChatParts.when(item("Bob").contact.lastSeen())), sub);
		assertEquals("the list says the same", sub, GuiTestSupport.edt(() -> item("Bob").preview));
		shot(frame, "7-away");
		write(frame, "waits here");
		waitFor("kept for later", () -> item("Bob").contact.queued() == 1);
		waitFor("why it waits, and what to do", () -> contactBanners().contains(I18n.fmt("chat.wait_off", "Bob")));
		GuiTestSupport.edt(() -> {
			assertTrue(button(frame, I18n.t("chat.wait_allow")) != null);
			ChatMessage left = new ChatMessage(true, System.currentTimeMillis(), "this one is at the server", null);
			left.atServer = true;
			ChatView view = (ChatView) GuiTestSupport.get(frame, "chatView");
			view.append(left);
			view.append(new ChatMessage(true, System.currentTimeMillis(), "and this one arrived", null));
			return null;
		});
		shot(frame, "7-states");
	}

	@Test(timeout = 120000)
	public void whoInvitesChoosesHowLongItLasts() throws Exception {
		JDialog d = GuiTestSupport.edt(() -> frame.buildInviteDialog(null));
		javax.swing.JComboBox<?> minutes = (javax.swing.JComboBox<?>) named(d, "inviteMinutes");
		JTextArea text = (JTextArea) named(d, "inviteText");
		LinkInvite first = LinkInvite.parse(GuiTestSupport.edt(() -> text.getText()));
		GuiTestSupport.edt(() -> {
			minutes.setSelectedItem(24 * 60);
			return null;
		});
		LinkInvite day = LinkInvite.parse(GuiTestSupport.edt(() -> text.getText()));
		long left = day.expiresAtSeconds() - System.currentTimeMillis() / 1000;
		assertTrue("" + left, left > 86400 - 60 && left <= 86400);
		assertTrue(manager().isPending(day));
		assertFalse("the one it replaces is not good any more", manager().isPending(first));
		fits(d);
		shot(d, "9-invite-duration");
		dispose(d);
		JDialog next = GuiTestSupport.edt(() -> frame.buildInviteDialog(null));
		assertEquals("the last choice is proposed again", (Object) (24 * 60), ((javax.swing.JComboBox<?>) named(next, "inviteMinutes")).getSelectedItem());
		dispose(next);
	}

	/** With a server that is not there: nothing leaves this PC */
	@Test(timeout = 120000)
	public void anInviteCanAlsoWorkThroughTheServer() throws Exception {
		assertTrue(manager().saveServerSettings("http://127.0.0.1:1/v1", "", "", false));
		JDialog d = GuiTestSupport.edt(() -> frame.buildInviteDialog(null));
		JTextArea text = (JTextArea) named(d, "inviteText");
		javax.swing.JCheckBox server = (javax.swing.JCheckBox) named(d, "inviteByServer");
		assertTrue("by itself, unless who invites says no", GuiTestSupport.edt(() -> server.isSelected()));
		String made = GuiTestSupport.edt(() -> text.getText());
		assertEquals("http://127.0.0.1:1/v1", LinkInvite.parse(made).server());
		assertTrue("the name of somebody can be written", named(d, "inviteName") != null);
		fits(d);
		shot(d, "9-invite-server");
		GuiTestSupport.edt(() -> {
			server.doClick(0);
			return null;
		});
		LinkInvite direct = LinkInvite.parse(GuiTestSupport.edt(() -> text.getText()));
		assertEquals(null, direct.server());
		assertFalse(manager().isPending(LinkInvite.parse(made)));
		dispose(d);

		JDialog j = GuiTestSupport.edt(() -> frame.buildJoinDialog(made));
		assertTrue("what the server sees is said", GuiTestSupport.edt(() -> named(j, "joinByServer").isVisible()));
		fits(j);
		shot(j, "9-join-server");
		dispose(j);
		JDialog plain = GuiTestSupport.edt(() -> frame.buildJoinDialog(direct.toText()));
		assertFalse("not for an invite that has none", GuiTestSupport.edt(() -> named(plain, "joinByServer").isVisible()));
		dispose(plain);

		manager().setServerAllowed(false);
		JDialog never = GuiTestSupport.edt(() -> frame.buildInviteDialog(null));
		assertEquals("never means never", null, LinkInvite.parse(GuiTestSupport.edt(() -> ((JTextArea) named(never, "inviteText")).getText())).server());
		dispose(never);
	}

	@Test(timeout = 120000)
	public void whoComesBackAfterTheMoveIsNotInANotice() throws Exception {
		bob();
		frame.ownAddressChanged("192.168.1.5", "10.0.0.7", false);
		GuiTestSupport.edt(() -> null);
		press(frame, "chat.understood"); // the one about the data
		Thread.sleep(12000); // longer than what makes somebody away
		assertEquals("everybody is here: nothing to say", "", banners());
	}

	@Test(timeout = 120000)
	public void withARelayNobodyIsAskedToInviteAgain() throws Exception {
		Friend bob = bob();
		LinkContact b = item("Bob").contact;
		manager().setAddresses(b, b.addresses(), "127.0.0.1:1");
		pick("Bob");
		frame.ownAddressChanged("192.168.1.5", "10.0.0.7", false);
		bob.manager.close();
		friends.remove(bob);
		waitFor("the chat says to wait", () -> contactBanners().contains(I18n.fmt("chat.away_alone", "Bob")));
		assertFalse(banners(), banners().contains("10.0.0.7"));
		assertTrue("no invite here", GuiTestSupport.edt(() -> button((Container) GuiTestSupport.get(frame, "contactBanners"), I18n.t("chat.invite_again")) == null));
	}

	@Test(timeout = 120000)
	public void aGroupNobodyAnswersInSaysWhatToDoUntilSomebodyIsBack() throws Exception {
		Friend bob = bob();
		String id = manager().groups().create("Trip", "Me");
		bob.manager.groups().join(manager().groups().invite(id, false, Arrays.asList("127.0.0.1:" + manager().listenPort()), 10).toText(), "Bob", false);
		waitFor("bob asks", () -> !manager().groups().pendingOffers(id).isEmpty());
		press(frame, "chat.accept");
		waitFor("bob is in", () -> Boolean.TRUE.equals(bob.manager.groups().with(id, n -> n.isMember())) && bob.me().state() == LinkContact.State.ONLINE);
		pick("Trip");
		assertFalse(groupPanel().bannerText(), groupPanel().bannerText().contains(I18n.t("chat.group_away")));
		bob.manager.close();
		friends.remove(bob);
		waitFor("told", () -> groupPanel().bannerText().contains(I18n.t("chat.group_away")));
		assertTrue(GuiTestSupport.edt(() -> button(groupPanel(), I18n.fmt("chat.invite_again_who", "Bob")) != null));
		shot(frame, "7-group-away");
		manager().groups().setRelay(id, "127.0.0.1:1");
		waitFor("a relay keeps the messages: nothing to do", () -> !groupPanel().bannerText().contains(I18n.t("chat.group_away")));
	}

	private JMenuItem star(String title) throws Exception {
		return GuiTestSupport.edt(() -> {
			for (Component c : frame.chatMenu(item(title)).getComponents()) {
				if ("chat.favourite".equals(c.getName())) {
					return (JMenuItem) c;
				}
			}
			return null;
		});
	}

	private void clickStar(String title) throws Exception {
		JMenuItem star = star(title);
		GuiTestSupport.edt(() -> {
			star.doClick(0);
			return null;
		});
	}

	@Test(timeout = 120000)
	public void upToSixFavouritesStayOnTopAlsoAfterReopening() throws Exception {
		bob();
		for (int i = 0; i < 7; i++) {
			manager().groups().create("G" + i, "Me");
		}
		waitFor("all here", () -> model().size() == 8);
		pick("G2");
		String[] chosen = { "G5", "Bob", "G1", "G0", "G3", "G6" };
		for (String s : chosen) {
			assertEquals(I18n.t("chat.favourite_add"), star(s).getText());
			clickStar(s);
			waitFor(s + " has its star", () -> item(s).favourite);
		}
		assertEquals("what is open stays open", "G2", GuiTestSupport.edt(() -> list().getSelectedValue().title));
		manager().groups().send(item("G2").groupId, "news"); // the most recent, but not a favourite
		waitFor("shown", () -> item("G2").preview.contains("news"));
		for (int i = 0; i < chosen.length; i++) {
			assertEquals("in the order they were chosen", chosen[i], model().get(i).title);
		}
		shot(frame, "11-favourites");
		assertFalse("six at most", star("G2").isEnabled());
		assertEquals(I18n.fmt("chat.favourite_full", 6), star("G2").getText());

		close();
		open();
		assertEquals("G5", model().get(0).title);
		assertEquals("Bob", model().get(1).title);
		assertEquals(I18n.t("chat.favourite_remove"), star("G5").getText());
		clickStar("G5");
		waitFor("no star", () -> !item("G5").favourite);
		assertEquals("Bob", model().get(0).title);
		GuiTestSupport.set(frame, "deletePrompt", (Predicate<String>) t -> true);
		menu("G1");
		waitFor("deleted", () -> item("G1") == null && manager().favourites().size() == 4);
		assertTrue("there is room again", star("G2").isEnabled());
	}

	/** Everything that can be read in the window: labels, buttons, notices, tooltips, the list */
	private static void texts(Component c, java.util.Collection<String> out) {
		if (c instanceof JLabel) {
			out.add(((JLabel) c).getText());
		} else if (c instanceof javax.swing.AbstractButton) {
			out.add(((javax.swing.AbstractButton) c).getText());
		} else if (c instanceof javax.swing.text.JTextComponent) {
			javax.swing.text.Document d = ((javax.swing.text.JTextComponent) c).getDocument();
			try {
				out.add(d.getText(0, d.getLength()));
			} catch (javax.swing.text.BadLocationException e) {
				throw new AssertionError(e);
			}
		}
		if (c instanceof javax.swing.JComponent) {
			out.add(((javax.swing.JComponent) c).getToolTipText());
		}
		if (c instanceof Container) {
			for (Component child : ((Container) c).getComponents()) {
				texts(child, out);
			}
		}
	}

	private String allTexts() throws Exception {
		return GuiTestSupport.edt(() -> {
			List<String> out = new ArrayList<String>();
			texts(frame, out);
			for (int i = 0; i < list().getModel().getSize(); i++) {
				out.add(list().getModel().getElementAt(i).preview);
			}
			return String.join("\n", out.stream().filter(java.util.Objects::nonNull).toArray(String[]::new));
		});
	}

	@Test(timeout = 120000)
	public void theOpenChatFollowsTheLanguageOfTheApplication() throws Exception {
		String before = I18n.getLanguage();
		try {
			I18n.setLanguage("en");
			Friend bob = bob();
			manager().groups().create("Trip", "Me");
			waitFor("the group", () -> item("Trip") != null);
			pick("Bob");
			waitFor("english", () -> banners().contains("Do not delete the folder"));
			java.util.Map<String, String> english = new java.util.LinkedHashMap<String, String>();
			String shown = allTexts();
			for (String id : new String[] { "chats", "invite", "join", "group_new", "settings", "profile_title", "persist", "safety", "safety_tip", "details", "data_files", "data_open", "understood",
					"state_online", "group_only_you", "beta_short", "beta", "notice_title", "notice_1", "notice_4" }) {
				if (shown.contains(I18n.t("chat." + id))) {
					english.put(id, I18n.t("chat." + id));
				}
			}
			assertTrue(english.keySet().toString(), english.size() >= 17);
			GuiTestSupport.edt(() -> {
				((JTextArea) GuiTestSupport.get(frame, "input")).setText("half written");
				return null;
			});

			I18n.setLanguage("it");
			waitFor("the notice too", () -> banners().contains("Non eliminare la cartella"));
			waitFor("what is written in the chat too", () -> allTexts().contains(I18n.t("chat.notice_4")));
			String now = allTexts();
			for (java.util.Map.Entry<String, String> e : english.entrySet()) {
				String italian = I18n.t("chat." + e.getKey());
				assertTrue(e.getKey() + " in Italian", now.contains(italian));
				if (!italian.contains(e.getValue()) && e.getValue().length() > 8) {
					assertFalse(e.getKey() + " still in English", now.contains(e.getValue()));
				}
			}
			assertEquals("the chat was not interrupted", LinkContact.State.ONLINE, item("Bob").contact.state());
			assertEquals("Bob", GuiTestSupport.edt(() -> list().getSelectedValue().title));
			assertEquals("half written", GuiTestSupport.edt(() -> ((JTextArea) GuiTestSupport.get(frame, "input")).getText()));
			shot(frame, "12-italian");
			pick("Trip");
			assertTrue(groupPanel().bannerText(), groupPanel().bannerText().contains(I18n.t("chat.group_alone")));
			I18n.setLanguage("de");
			waitFor("a group too", () -> groupPanel().bannerText().contains(I18n.t("chat.group_alone")) && banners().contains(I18n.fmt("chat.data_text", KeysDialog.folder().getAbsolutePath())));

			I18n.setLanguage("it");
			assertEquals("L'invito \u00e8 scaduto. Se \u00e8 stato appena creato, controlla data e ora di questo PC.", ChatParts.problem("The invite has expired"));
			assertEquals("Non \u00e8 un invito di ScreepT (inizia con scpt-link:1:)", ChatParts.problem("Not a ScreepT invite (it starts with scpt-link:1:)"));
			assertEquals("Impossibile salvare i contatti della chat: Accesso negato", ChatParts.problem("Could not save the chat contacts: Accesso negato"));
			assertEquals("a name is not translated", "Settings: Il gruppo \u00e8 pieno", ChatParts.problem("Settings: The group is full"));
			assertTrue(ChatParts.date(java.text.DateFormat.LONG, 1798066800000L), ChatParts.date(java.text.DateFormat.LONG, 1798066800000L).contains("dicembre"));
		} finally {
			I18n.setLanguage(before);
		}
	}

	/** The engine speaks English: what it says must still be what the packs translate */
	@Test
	public void theMessagesOfTheEngineAreTheOnesTranslated() throws Exception {
		File engine = new File("../ScreepT_Crypter/src/main/java/screept/crypter");
		Assume.assumeTrue(engine.isDirectory());
		StringBuilder source = new StringBuilder();
		try (java.util.stream.Stream<java.nio.file.Path> files = Files.walk(engine.toPath())) {
			for (java.nio.file.Path f : files.filter(p -> p.toString().endsWith(".java")).toArray(java.nio.file.Path[]::new)) {
				source.append(new String(Files.readAllBytes(f), "UTF-8"));
			}
		}
		java.util.Properties en = new java.util.Properties();
		try (java.io.Reader in = new java.io.InputStreamReader(I18n.class.getResourceAsStream("/i18n/en.properties"), "UTF-8")) {
			en.load(in);
		}
		int found = 0;
		for (String id : en.stringPropertyNames()) {
			if (id.startsWith("chat.err_")) {
				String start = en.getProperty(id).replaceAll("\\{0\\}.*", "");
				assertTrue(id + ": " + start, source.indexOf(start) >= 0);
				found++;
			}
		}
		assertTrue("" + found, found >= 30);
	}

	/** The "?" of the chat opens these sections: a language that has the chat has all of them, with its pictures */
	@Test
	public void theItalianGuideHasTheWholeChat() throws Exception {
		File guides = new File("ROOT_DIR_APP_FILES/Readme");
		String en = new String(Files.readAllBytes(new File(guides, "ReadMe.html").toPath()), "UTF-8");
		String it = new String(Files.readAllBytes(new File(guides, "ReadMe_it.html").toPath()), "UTF-8");
		java.util.regex.Matcher m = java.util.regex.Pattern.compile("id=\"((?:chat|funcSecureChat|funcPrivacy|toolSecureChat)\\w*)\"").matcher(en);
		int sections = 0;
		while (m.find()) {
			assertTrue(m.group(1), it.contains("id=\"" + m.group(1) + "\""));
			sections++;
		}
		assertEquals(11, sections);
		m = java.util.regex.Pattern.compile("Images/(chat-\\w+_it\\.png)").matcher(it);
		int pictures = 0;
		while (m.find()) {
			assertTrue(m.group(1), new File(guides, "Images/" + m.group(1)).isFile());
			pictures++;
		}
		assertEquals(4, pictures);
	}

	/** With an address of the documentation: the real ones hold those of the PC, and the pictures are published */
	private static String exampleInvite() {
		byte[] secret = new byte[screept.crypter.link.LinkInvite.SECRET_BYTES];
		byte[] fingerprint = new byte[32];
		new java.util.Random().nextBytes(secret);
		new java.util.Random().nextBytes(fingerprint);
		return new screept.crypter.link.LinkInvite(false, System.currentTimeMillis() / 1000 + 1800, fingerprint, secret, Arrays.asList("192.0.2.10:47650")).toText();
	}

	private static QrView qr(Container root) {
		for (Component c : root.getComponents()) {
			QrView found = c instanceof QrView ? (QrView) c : c instanceof Container ? qr((Container) c) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	@Test(timeout = 120000)
	public void whatArrivesFromANewContactIsOnDiskAtOnce() throws Exception {
		Friend bob = bob();
		assertTrue("saved without ticking anything", item("Bob").contact.isPersistent());
		bob.manager.send(bob.me(), "do not lose me");
		screept.crypter.link.LinkHistory disk = (screept.crypter.link.LinkHistory) GuiTestSupport.get(frame, "history");
		String id = item("Bob").contact.id();
		long end = System.currentTimeMillis() + 10000; // the periodic save comes after 30 seconds
		while (!(disk.exists(id) && disk.load(id).size() == 1) && System.currentTimeMillis() < end) {
			Thread.sleep(50);
		}
		assertTrue(disk.exists(id));
		assertEquals(1, disk.load(id).size());
	}

	@Test(timeout = 120000)
	public void unreadMessagesOfAChatThatIsNotSavedAreNeverDroppedInSilence() throws Exception {
		Friend bob = bob();
		manager().setPersistent(item("Bob").contact, false);
		bob.manager.send(bob.me(), "read me");
		waitFor("unread", () -> item("Bob").unread == 1);
		List<Integer> asks = new ArrayList<Integer>();
		GuiTestSupport.set(frame, "losePrompt", (Function<List<LinkContact>, Integer>) l -> {
			asks.add(l.size());
			return asks.size() == 1 ? LinkChatFrame.EXIT_STAY : LinkChatFrame.EXIT_KEEP;
		});
		GuiTestSupport.edt(() -> {
			frame.requestClose();
			return null;
		});
		assertEquals(Arrays.asList(1), asks);
		assertTrue("still open", GuiTestSupport.get(frame, "manager") != null);
		close();
		assertEquals(Arrays.asList(1, 1), asks);
		open();
		waitFor("back", () -> item("Bob") != null);
		assertTrue(item("Bob").contact.isPersistent());
		assertEquals("still to read", 1, (int) GuiTestSupport.edt(() -> item("Bob").unread));
		assertTrue(item("Bob").preview.contains("read me"));
	}

	/** Closing ScreepT closes the chat too: the same questions, and the contacts are told */
	@Test(timeout = 120000)
	public void closingScreepTAsksTheSameAndSaysGoodbye() throws Exception {
		Friend bob = bob();
		manager().setPersistent(item("Bob").contact, false);
		bob.manager.send(bob.me(), "read me");
		waitFor("unread", () -> item("Bob").unread == 1);
		List<Integer> asks = new ArrayList<Integer>();
		GuiTestSupport.set(frame, "losePrompt", (Function<List<LinkContact>, Integer>) l -> {
			asks.add(l.size());
			return asks.size() == 1 ? LinkChatFrame.EXIT_STAY : LinkChatFrame.EXIT_KEEP;
		});
		java.lang.reflect.Field shown = LinkChatFrame.class.getDeclaredField("instance");
		shown.setAccessible(true);
		shown.set(null, frame);
		try {
			assertFalse("the user stays", GuiTestSupport.edt(LinkChatFrame::confirmAppExit));
			assertEquals("nothing was closed", LinkContact.State.ONLINE, bob.me().state());
			assertTrue("asked from another thread too", LinkChatFrame.confirmAppExit());
			assertEquals(Arrays.asList(1, 1), asks);
			LinkChatFrame.saveOnAppExit();
			waitFor("Bob is told", () -> bob.me().state() == LinkContact.State.OFFLINE && bob.me().lastSeen() > 0);
		} finally {
			shown.set(null, null);
		}
		close();
		open();
		waitFor("back", () -> item("Bob") != null);
		assertEquals("still to read", 1, (int) GuiTestSupport.edt(() -> item("Bob").unread));
	}

	@Test(timeout = 120000)
	public void aGroupNeedsANameAndATextThatCannotLeaveIsNotLost() throws Exception {
		GuiTestSupport.edt(() -> {
			frame.newGroup("  ", "Me");
			return null;
		});
		assertEquals(I18n.t("chat.group_name_missing"), ((NoticeBar) GuiTestSupport.get(frame, "status")).getText());
		assertEquals(0, model().size());
		StringBuilder endless = new StringBuilder();
		while (endless.length() <= 120) {
			endless.append('a');
		}
		GuiTestSupport.edt(() -> {
			frame.newGroup(endless.toString(), "Me");
			return null;
		});
		assertEquals(I18n.fmt("chat.too_long", 120), ((NoticeBar) GuiTestSupport.get(frame, "status")).getText());
		assertEquals(0, model().size());
		GuiTestSupport.edt(() -> {
			frame.newGroup(" Band ", "Me");
			return null;
		});
		waitFor("the group is open", () -> groupPanel().current() != null);
		JTextArea input = (JTextArea) GuiTestSupport.get(groupPanel(), "input");
		GuiTestSupport.edt(() -> {
			manager().groups().leave(groupPanel().current()); // the window does not know yet
			input.setText("a long thought");
			groupPanel().sendInput();
			assertEquals("", input.getText());
			return null;
		});
		waitFor("it is there again", () -> "a long thought".equals(input.getText()));
	}

	@Test
	public void oneIsNotSaidAsMany() {
		String before = I18n.getLanguage();
		try {
			for (String code : new String[] { "zh", "de", "es", "fr", "pt", "it", "en" }) {
				I18n.setLanguage(code);
				for (String id : new String[] { "chat.queued", "chat.left_there", "chat.chats_unread", "chat.backup_waiting" }) {
					String one = ChatParts.count(id, 1);
					assertTrue(code + " " + one, one.contains("1") && !one.contains("{") && !one.contains("(s)") && !one.contains("/i"));
					assertTrue(code + " " + id, ChatParts.count(id, 2).contains("2"));
				}
			}
		} finally {
			I18n.setLanguage(before);
		}
	}

	/** Paints the pictures of the guide in a language: -Dchat.guide=it -Dchat.shots=folder. Not a check. */
	@Test(timeout = 120000)
	public void picturesOfTheGuide() throws Exception {
		String code = System.getProperty("chat.guide");
		Assume.assumeTrue(code != null);
		boolean it = "it".equals(code);
		String before = I18n.getLanguage();
		close();
		I18n.setLanguage(code);
		try {
			open();
			press(frame, "chat.understood");
			GuiTestSupport.edt(() -> {
				frame.setSize(956, 640);
				frame.validate();
				return null;
			});
			shot(frame, "chat-start_" + code);
			String invite = exampleInvite();
			JDialog d = GuiTestSupport.edt(() -> frame.buildInviteDialog(null));
			GuiTestSupport.edt(() -> {
				((JTextArea) named(d, "inviteText")).setText(invite);
				qr(d).setText(invite);
				return null;
			});
			shot(d, "chat-invite_" + code);
			dispose(d);
			JDialog j = GuiTestSupport.edt(() -> frame.buildJoinDialog(exampleInvite()));
			shot(j, "chat-join_" + code);
			dispose(j);
			Friend bob = bob();
			manager().groups().create(it ? "Gita del weekend" : "Weekend trip", "Me");
			waitFor("group", () -> model().size() == 2);
			pick(it ? "Gita del weekend" : "Weekend trip");
			bob.manager.send(bob.me(), it ? "Ciao! Ha funzionato?" : "Hi! Did it work?");
			waitFor("received", () -> item("Bob").preview.contains("?"));
			pick("Bob");
			waitFor("read", () -> item("Bob").unread == 0);
			write(frame, it ? "S\u00ec, al primo colpo :)" : "Yes, first try :)");
			Thread.sleep(800);
			shot(frame, "chat-window_" + code);
		} finally {
			I18n.setLanguage(before);
		}
	}

	@Test(timeout = 120000)
	public void onePlaceUnderstandsEveryTextReceived() throws Exception {
		Friend ann = friend("ann.state");
		String id = ann.manager.groups().create("Choir", "Ann");
		List<String> at = Arrays.asList("127.0.0.1:" + ann.manager.listenPort());
		String chat = ann.manager.createInvite(false, at, 10).toText();
		String group = ann.manager.groups().invite(id, false, at, 10).toText();
		String request = manager().groups().join(group, "Me", false).requestText;
		check(chat, I18n.t("chat.paste_chat"), true, "8-join-chat");
		check(" " + group + "\n", I18n.fmt("chat.paste_group", "Choir"), true, "8-join-group");
		check(request, I18n.t("chat.paste_request"), true, "8-join-request");
		check("hello, how are you?", I18n.t("chat.paste_nothing"), false, "8-join-empty"); // what was copied before is not taken
		check(group.substring(0, 40), I18n.t("chat.paste_unknown"), false, null);
	}

	private void check(String clipboard, String kind, boolean ready, String shot) throws Exception {
		JDialog d = GuiTestSupport.edt(() -> frame.buildJoinDialog(clipboard));
		try {
			assertEquals(kind, GuiTestSupport.edt(() -> ((JLabel) named(d, "joinKind")).getText()));
			boolean go = GuiTestSupport.edt(() -> {
				JButton b = button(d.getRootPane(), I18n.t("chat.join_connect"));
				b = b == null ? button(d.getRootPane(), I18n.t("chat.group_join_go")) : b;
				return (b == null ? button(d.getRootPane(), I18n.t("chat.join_check")) : b).isEnabled();
			});
			assertEquals(ready, go);
			fits(d);
			if (shot != null) {
				shot(d, shot);
			}
		} finally {
			dispose(d);
		}
	}

	private static Component named(Container root, String name) {
		for (Component c : root.getComponents()) {
			if (name.equals(c.getName())) {
				return c;
			}
			Component inside = c instanceof Container ? named((Container) c, name) : null;
			if (inside != null) {
				return inside;
			}
		}
		return null;
	}

	private static void dispose(JDialog d) throws Exception {
		GuiTestSupport.edt(() -> {
			d.dispose();
			return null;
		});
	}

	/** Everything is in sight on a laptop (1536 x 864) without scrolling */
	private static void fits(JDialog d) throws Exception {
		GuiTestSupport.edt(() -> {
			JScrollPane s = (JScrollPane) d.getContentPane();
			d.validate();
			assertFalse(d.getTitle() + ": scroll bar at " + d.getSize(), s.getVerticalScrollBar().isVisible() || s.getHorizontalScrollBar().isVisible());
			assertTrue(d.getTitle() + " " + d.getSize(), d.getHeight() <= 864 * 0.9 && d.getWidth() <= 1536 * 0.92);
			return null;
		});
	}

	@Test(timeout = 120000)
	public void dialogsShowEverythingWithoutScrollingInEveryLanguage() throws Exception {
		String before = I18n.getLanguage();
		try {
			for (String code : new String[] { "zh", "de", "es", "fr", "pt", "it", "en" }) {
				I18n.setLanguage(code);
				dialogsFit(code);
			}
		} finally {
			I18n.setLanguage(before);
		}
	}

	private static java.util.Map<String, Object> part(long usedMb, long limitMb) {
		java.util.Map<String, Object> m = new java.util.HashMap<String, Object>();
		m.put("used", usedMb << 20);
		m.put("limit", limitMb << 20);
		return m;
	}

	private void dialogsFit(String code) throws Exception {
		String id = manager().groups().create("Trip " + code, "Me");
		waitFor("the group", () -> item("Trip " + code) != null);
		pick("Trip " + code);
		for (String group : new String[] { null, id }) {
			JDialog d = GuiTestSupport.edt(() -> frame.buildInviteDialog(group));
			String text = GuiTestSupport.edt(() -> ((JTextArea) named(d, "inviteText")).getText());
			assertTrue("ready at once: " + text, text.startsWith(group == null ? "scpt-link:" : "scpt-group:"));
			fits(d);
			shot(d, group == null ? code + "9-invite" : code + "9-invite-group");
			GuiTestSupport.edt(() -> {
				((JButton) named(d, "chat.advanced")).doClick(0);
				return null;
			});
			fits(d);
			shot(d, group == null ? code + "9-invite-advanced" : code + "9-invite-group-advanced");
			dispose(d);
		}
		final boolean on = manager().serverEnabled();
		GuiTestSupport.set(frame, "settingsPrompt", (Predicate<javax.swing.JComponent>) form -> {
			assertTrue("why the server does not work is said", !on || ((JLabel) named(form, "serverState")).getText().length() > 100);
			((RelayRow) named(form, "relayNear").getParent().getParent()).update(true, "93.184.216.34:47651"); // the tallest it gets
			JDialog s = new JDialog(frame);
			s.setContentPane(form);
			s.pack();
			assertTrue("settings " + s.getSize(), s.getHeight() <= 700 && s.getWidth() <= 1000);
			try {
				javax.swing.JTabbedPane tabs = (javax.swing.JTabbedPane) form;
				for (int i = 0; i < tabs.getTabCount(); i++) {
					tabs.setSelectedIndex(i);
					shot(s, code + "9-settings-" + i);
				}
			} catch (Exception e) {
				throw new AssertionError(e);
			}
			s.dispose();
			asked.add("settings");
			return false;
		});
		assertTrue(manager().saveServerSettings("http://127.0.0.1:9", "", "", false)); // never the real one from a test
		java.util.Map<String, Object> used = new java.util.HashMap<String, Object>();
		used.put("chat", part(290, 300));
		used.put("address", part(300, 500));
		for (long size : new long[] { 1 << 20, 48 << 20 }) {
			JDialog t = GuiTestSupport.edt(() -> {
				JDialog x = new JDialog(frame);
				x.setContentPane((javax.swing.JPanel) GuiTestSupport.call(frame, "trafficPanel", new screept.crypter.link.server.LinkServerClient.Traffic(used), size));
				x.pack();
				return x;
			});
			assertTrue("traffic " + t.getSize(), t.getWidth() < 600 && t.getHeight() < 320);
			shot(t, code + "9-traffic-" + (size >> 20));
			dispose(t);
		}
		synchronized (GuiTestSupport.get(manager(), "serverTickLock")) { // a check still on the way would put its own answer there
			GuiTestSupport.set(manager(), "serverStatus", LinkSessionManager.SERVER_CLOSED);
			GuiTestSupport.call(frame, "settingsDialog");
		}
		assertTrue(asked.contains("settings"));
		JDialog d = GuiTestSupport.edt(() -> groupPanel().details(id));
		fits(d);
		shot(d, code + "9-group-details");
		dispose(d);
	}
}
