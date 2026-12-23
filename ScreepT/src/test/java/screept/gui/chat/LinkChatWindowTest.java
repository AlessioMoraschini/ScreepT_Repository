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

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import screept.crypter.engine.Identity;
import screept.crypter.group.GroupNode;
import screept.crypter.link.LinkContact;
import screept.crypter.link.LinkGroups;
import screept.crypter.link.LinkInvite;
import screept.crypter.link.LinkSessionManager;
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

		Friend(Identity id, File state) throws Exception {
			manager = new LinkSessionManager(id, state, "127.0.0.1", 0, this);
		}

		@Override
		public void messageReceived(LinkContact contact, String text, long time) {
			texts.add(text);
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

	private ChatItem item(String title) throws Exception {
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
		close();
		open();
		waitFor("the new address is told at once", () -> banners().contains("192.0.2.77"));
		assertTrue("again at the next access", banners().contains(KeysDialog.folder().getAbsolutePath()));
		assertEquals(1, model().size());
		assertNull("nothing is taken as read by itself", GuiTestSupport.edt(() -> list().getSelectedValue()));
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
					((JMenuItem) frame.chatMenu(model().get(i)).getComponent(3)).doClick(0);
					break;
				}
			}
			return null;
		});
		assertTrue("the groups in common are named: " + asked.get(0), asked.get(0).contains("Trip"));
		write(groupPanel(), "sent just before closing");
		close();
		open();
		assertTrue(manager().groups().with(id, n -> n.lastMessage().text).equals("sent just before closing"));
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
		waitFor("the banner", () -> banners().contains("192.168.1.5") && banners().contains("10.0.0.7"));
		bob.manager.close();
		friends.remove(bob);
		waitFor("the chat says what to do", () -> contactBanners().contains("Bob"));
		String sub = GuiTestSupport.edt(() -> ((JLabel) GuiTestSupport.get(frame, "subtitle")).getText());
		assertEquals(I18n.fmt("chat.last_seen", ChatParts.when(item("Bob").contact.lastSeen())), sub);
		assertEquals("the list says the same", sub, GuiTestSupport.edt(() -> item("Bob").preview));
		shot(frame, "7-away");
		write(frame, "waits here");
		waitFor("kept for later", () -> item("Bob").contact.queued() == 1);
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
		GuiTestSupport.set(frame, "settingsPrompt", (Predicate<javax.swing.JComponent>) form -> {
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
		GuiTestSupport.call(frame, "settingsDialog");
		assertTrue(asked.contains("settings"));
		JDialog d = GuiTestSupport.edt(() -> groupPanel().details(id));
		fits(d);
		shot(d, code + "9-group-details");
		dispose(d);
	}
}
