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
package screept.crypter.link;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import screept.crypter.engine.Identity;
import screept.crypter.link.server.LinkServerClient;

/**
 * Two chat managers that know each other, with the SCPT Link Server mode on, against the real PHP server (built-in web server on
 * 127.0.0.1, SQLite in a temp folder): the handle exchange, the address lookup and the connection through the server pipe when
 * neither side has an address for the other. Skipped when PHP with OpenSSL or the server project is missing. No window, no sound.
 */
public class LinkServerModeTest {

	private static final String LOCAL = "127.0.0.1";

	private static final class Recorder implements LinkSessionManager.Events {
		final BlockingQueue<String> texts = new LinkedBlockingQueue<String>();
		final BlockingQueue<String> names = new LinkedBlockingQueue<String>();
		final BlockingQueue<LinkSessionManager.NamedInvite> named = new LinkedBlockingQueue<LinkSessionManager.NamedInvite>();
		final List<String> problems = Collections.synchronizedList(new ArrayList<String>());
		final BlockingQueue<byte[]> files = new LinkedBlockingQueue<byte[]>();
		final BlockingQueue<byte[]> deleted = new LinkedBlockingQueue<byte[]>();
		final BlockingQueue<String> notices = new LinkedBlockingQueue<String>();
		/** "chat", "group", or the reason of the end */
		final BlockingQueue<String> joins = new LinkedBlockingQueue<String>();

		@Override
		public void joinEnded(LinkWaitingJoin join, LinkContact contact, Exception problem) {
			joins.add(problem != null ? problem.getMessage() : contact == null ? "group" : "chat");
		}

		@Override
		public void fileFinished(LinkContact contact, int id, boolean incoming, String name, byte[] data, String error, long timeMillis) {
			if (incoming && data != null) {
				files.add(data);
			}
		}

		@Override
		public void messageDeleted(LinkContact contact, byte[] tag) {
			deleted.add(tag);
		}

		@Override
		public void notice(LinkContact contact, String code) {
			notices.add(code);
		}

		@Override
		public void messageReceived(LinkContact contact, String text, long timeMillis) {
			texts.add(text);
		}

		@Override
		public void contactRequest(LinkSessionManager.ContactRequest request) {
			names.add(request.invitedName());
			request.accept("Friend", request.byServer());
		}

		@Override
		public void namedInvite(LinkSessionManager.NamedInvite invite) {
			named.add(invite);
		}

		@Override
		public void problem(String message) {
			problems.add(message);
		}
	}

	private final List<Process> started = new ArrayList<Process>();
	private File dir;
	private String base;
	private Recorder aliceEvents;
	private Recorder bobEvents;
	private LinkSessionManager alice;
	private LinkSessionManager bob;
	private File aliceState;
	private final Identity aliceId = Identity.generate();
	private final Identity bobId = Identity.generate();

	@Before
	public void setUp() throws Exception {
		test.util.gui.NoRealServer.install();
		test.util.gui.NoRealServer.tried().clear();
		Path project = Paths.get(System.getProperty("scpt.server.project", "../../../scpt-link-server")).toAbsolutePath().normalize();
		assumeTrue("server project not found: " + project, Files.isDirectory(project.resolve("core")));
		String php = null;
		for (String candidate : new String[] { "php", "C:\\xampp\\php7_4\\php.exe", "C:\\xampp\\php\\php.exe", "/usr/bin/php" }) {
			if (canRunPhp(candidate)) {
				php = candidate;
				break;
			}
		}
		assumeTrue("PHP with OpenSSL not found", php != null);
		dir = Files.createTempDirectory("linkserver").toFile();
		base = startServer(php, project, dir.toPath().resolve("srv"));
		aliceEvents = new Recorder();
		bobEvents = new Recorder();
		aliceState = new File(dir, "alice.state");
		alice = new LinkSessionManager(aliceId, aliceState, LOCAL, 0, aliceEvents);
		bob = new LinkSessionManager(bobId, new File(dir, "bob.state"), LOCAL, 0, bobEvents);
	}

	@After
	public void tearDown() {
		LinkDemand.talkRest = 180000;
		LinkDemand.syncRest = 30000;
		LinkDemand.on = true;
		LinkDemand.wantLasts = 90000;
		LinkJoins.firstPause = 20000;
		LinkJoins.leastPause = 15000;
		LinkJoins.awayPause = 300000;
		if (alice != null) {
			alice.close();
		}
		if (bob != null) {
			bob.close();
		}
		for (Process p : started) {
			p.destroyForcibly();
		}
		if (dir != null) {
			deleteTree(dir);
		}
		assertEquals("the real server is not for the tests", "[]", test.util.gui.NoRealServer.tried().toString());
	}

	private static boolean canRunPhp(String exe) {
		try {
			Process p = new ProcessBuilder(exe, "-d", "extension=openssl", "-r", "echo function_exists('openssl_verify') ? 'yes' : 'no';")
					.redirectErrorStream(true).start();
			java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
			byte[] b = new byte[512];
			int n;
			while ((n = p.getInputStream().read(b)) > 0) {
				out.write(b, 0, n);
			}
			p.waitFor(20, TimeUnit.SECONDS);
			return new String(out.toByteArray(), StandardCharsets.UTF_8).trim().endsWith("yes");
		} catch (Exception e) {
			return false;
		}
	}

	private static void deleteTree(File f) {
		File[] kids = f.listFiles();
		if (kids != null) {
			for (File k : kids) {
				deleteTree(k);
			}
		}
		f.delete();
	}

	private static void copyTree(Path from, Path to) throws IOException {
		Files.walk(from).forEach(p -> {
			try {
				Path target = to.resolve(from.relativize(p).toString());
				if (Files.isDirectory(p)) {
					Files.createDirectories(target);
				} else if (!p.getFileName().toString().equals("config.php")) {
					Files.copy(p, target, StandardCopyOption.REPLACE_EXISTING);
				}
			} catch (IOException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	private String startServer(String php, Path project, Path root) throws Exception {
		Files.createDirectories(root);
		copyTree(project.resolve("core"), root.resolve("core"));
		copyTree(project.resolve("standalone"), root.resolve("standalone"));
		Files.delete(root.resolve("standalone").resolve("data").resolve(".htaccess"));
		String db = root.resolve("db.sqlite").toString().replace('\\', '/');
		Files.write(root.resolve("standalone").resolve("config.php"),
				("<?php return array('db' => array('dsn' => 'sqlite:" + db + "', 'user' => null, 'password' => null, 'prefix' => 'scpt_'), "
						+ "'admin_key' => 'k', 'settings' => array('pipe_wait_max' => 0, 'rate_presence' => 60, 'diary_until' => 4000000000));\n").getBytes(StandardCharsets.UTF_8));
		int port;
		try (ServerSocket s = new ServerSocket(0)) {
			port = s.getLocalPort();
		}
		ProcessBuilder pb = new ProcessBuilder(php, "-d", "extension=openssl", "-S", LOCAL + ":" + port, "-t", root.resolve("standalone").toString());
		pb.redirectErrorStream(true);
		pb.redirectOutput(root.resolve("php.log").toFile());
		started.add(pb.start());
		String url = "http://" + LOCAL + ":" + port + "/index.php/v1";
		long deadline = System.currentTimeMillis() + 20000;
		while (true) {
			try {
				new LinkServerClient(url, "", null).info();
				return url;
			} catch (IOException e) {
				if (System.currentTimeMillis() > deadline) {
					throw new AssertionError("the PHP server did not start", e);
				}
				Thread.sleep(200);
			}
		}
	}

	private static void waitFor(String what, Callable<Boolean> condition) throws Exception {
		long end = System.currentTimeMillis() + 60000;
		while (System.currentTimeMillis() < end) {
			if (condition.call()) {
				return;
			}
			Thread.sleep(100);
		}
		fail("Timed out waiting for " + what);
	}

	/** Alice invites, Bob joins: both online and keyed. Returns [alice's contact for bob, bob's contact for alice]. */
	private LinkContact[] pair() throws Exception {
		LinkInvite invite = alice.createInvite(false, Arrays.asList(LOCAL + ":" + alice.listenPort()), 10);
		final LinkContact b = bob.acceptInvite(invite.toText());
		waitFor("alice's contact", () -> alice.contacts().size() == 1);
		final LinkContact a = alice.contacts().get(0);
		waitFor("both online", () -> a.state() == LinkContact.State.ONLINE && b.state() == LinkContact.State.ONLINE);
		waitFor("keys", () -> a.latestKeyCopy() != null && b.latestKeyCopy() != null);
		return new LinkContact[] { a, b };
	}

	@Test(timeout = 180000)
	public void settingsAreValidatedAndSurviveARestart() throws Exception {
		assertEquals("the server of the website is the default", LinkServerClient.DEFAULT_URL, alice.serverUrl());
		assertFalse("not an http address", alice.saveServerSettings("ftp://example.org", "", "", true));
		assertEquals(LinkServerClient.DEFAULT_URL, alice.serverUrl());
		assertTrue(alice.saveServerSettings("", "", "", true));
		assertFalse("an empty address switches the server off", alice.serverEnabled());
		assertTrue(alice.saveServerSettings(base + "/", " code ", "Alice", false));
		assertEquals("a trailing slash is dropped", base, alice.serverUrl());
		assertEquals("user names stay as written", "Alice", alice.serverUsername());
		assertEquals("code", alice.serverCode());
		assertFalse(alice.serverShareAddress());
		String handle = alice.serverHandle();
		assertEquals(32, handle.length());
		alice.close();
		alice = new LinkSessionManager(Identity.generate(), new File(dir, "other.state"), LOCAL, 0, new Recorder());
		assertEquals("another identity starts with the default server", LinkServerClient.DEFAULT_URL, alice.serverUrl());
		assertTrue(alice.serverEnabled());
	}

	@Test(timeout = 180000)
	public void neverMeansThatTheServerIsNotUsedAndForgetsUs() throws Exception {
		assertTrue(alice.saveServerSettings(base, "", "Alice", false));
		assertTrue(bob.saveServerSettings(base, "", "Bob", false));
		assertEquals("ok", alice.serverCheck());
		assertEquals("ok", bob.serverCheck());
		alice.setServerAllowed(false);
		assertFalse(alice.serverEnabled());
		assertEquals("the address stays written", base, alice.serverUrl());
		waitFor("the server to forget alice", () -> "unknown_user".equals(refusal(bob, "Alice")));
		assertEquals("no invite goes there", null, alice.createInvite(false, Collections.<String>emptyList(), 10, true).server());
		assertEquals("no_name", refusal(alice, "Bob"));
		alice.setServerAllowed(true);
		waitFor("alice to be back", () -> "sent".equals(refusal(bob, "Alice")));
	}

	@Test(timeout = 240000)
	public void contactsFindEachOtherAndChatThroughTheServerWhenNeitherHasAnAddress() throws Exception {
		LinkDemand.on = false; // the line is always up, as with an older version
		LinkContact[] c = pair();
		final LinkContact a = c[0], b = c[1];
		// the server is a choice made by each person; nobody publishes an address, so only the pipe can connect them
		assertTrue(alice.saveServerSettings(base, "", "alice", false));
		assertTrue(bob.saveServerSettings(base, "", "", false));
		assertFalse("pure peer to peer is the default", a.viaServer());
		alice.setViaServer(a, true);
		bob.setViaServer(b, true);
		waitFor("alice to know bob's handle", () -> !a.serverHandle().isEmpty());
		waitFor("bob to know alice's handle", () -> !b.serverHandle().isEmpty());
		assertEquals(alice.serverHandle(), b.serverHandle());
		assertEquals(bob.serverHandle(), a.serverHandle());
		waitFor("both to be known by the server", () -> "ok".equals(alice.serverStatus()) && "ok".equals(bob.serverStatus()));

		// forget every address and break the direct session
		alice.setAddresses(a, Collections.<String>emptyList(), "");
		bob.setAddresses(b, Collections.<String>emptyList(), "");
		alice.disconnect(a);
		waitFor("offline", () -> a.state() != LinkContact.State.ONLINE && b.state() != LinkContact.State.ONLINE);
		alice.connectNow(a);
		bob.connectNow(b);
		waitFor("both online again through the server", () -> a.state() == LinkContact.State.ONLINE && b.state() == LinkContact.State.ONLINE);
		assertTrue(alice.send(a, "hello through the server"));
		assertEquals("hello through the server", bobEvents.texts.poll(30, TimeUnit.SECONDS));
		assertTrue(bob.send(b, "and back"));
		assertEquals("and back", aliceEvents.texts.poll(30, TimeUnit.SECONDS));
		assertEquals("no address was learnt: the server did not publish any", 0, a.addresses().size());
		String diary = dashboard();
		assertTrue("the diary of the server tells how it went: " + diary, diary.contains("<td>Connected</td>"));
	}

	/** Two friends whose chat may use the server and who can meet only there */
	private LinkContact[] atTheServer() throws Exception {
		LinkContact[] c = pair();
		for (LinkSessionManager m : Arrays.asList(alice, bob)) {
			assertTrue(m.saveServerSettings(base, "", "", false));
			LinkContact other = m == alice ? c[0] : c[1];
			m.setViaServer(other, true);
			m.setAddresses(other, Collections.<String>emptyList(), "");
		}
		waitFor("the boxes", () -> c[0].mailOut() != null && c[1].mailOut() != null && !c[0].serverHandle().isEmpty() && !c[1].serverHandle().isEmpty());
		waitFor("the server", () -> "ok".equals(alice.serverCheck()) && "ok".equals(bob.serverCheck()));
		alice.setAddresses(c[0], Collections.<String>emptyList(), "");
		bob.setAddresses(c[1], Collections.<String>emptyList(), "");
		return c;
	}

	private void openBob() throws Exception {
		bobEvents = new Recorder();
		bob = new LinkSessionManager(bobId, new File(dir, "bob.state"), LOCAL, 0, bobEvents);
	}

	private void openAlice() throws Exception {
		aliceEvents = new Recorder();
		alice = new LinkSessionManager(aliceId, aliceState, LOCAL, 0, aliceEvents);
	}

	@Test(timeout = 240000)
	public void whatWasWrittenIsThereWithinTwoSecondsAlsoWhenTheWriterIsGone() throws Exception {
		LinkDemand.on = false; // the line is always up, as with an older version
		LinkContact a = atTheServer()[0];
		bob.close();
		waitFor("offline", () -> a.state() == LinkContact.State.OFFLINE);
		StringBuilder longText = new StringBuilder();
		for (int i = 0; i < 6000; i++) {
			longText.append("long text ");
		}
		assertFalse(alice.send(a, "first"));
		assertFalse(alice.send(a, longText.toString()));
		assertFalse(alice.send(a, "last"));
		assertEquals(3, a.queuedTexts().size() + a.postedTexts().size());
		waitFor("the letters to be left", () -> a.postedTexts().size() == 3);
		assertEquals("nothing is only here any more", 0, a.queued());
		alice.close();
		long opened = System.currentTimeMillis();
		openBob();
		assertEquals("first", bobEvents.texts.poll(20, TimeUnit.SECONDS));
		long took = System.currentTimeMillis() - opened;
		StringBuilder got = new StringBuilder();
		while (got.length() < longText.length()) {
			got.append(bobEvents.texts.poll(20, TimeUnit.SECONDS));
		}
		assertEquals(longText.toString(), got.toString());
		assertEquals("last", bobEvents.texts.poll(20, TimeUnit.SECONDS));
		System.out.println("OPENED TO FIRST TEXT " + took + " ms");
		assertTrue("it took " + took + " ms", took < 2000);
		// alice comes back when bob is gone: she learns that they arrived, and sends nothing twice
		waitFor("the receipt to leave", () -> bob.contacts().get(0).mailOut() != null);
		Thread.sleep(1500);
		bob.close();
		openAlice();
		LinkContact again = alice.contacts().get(0);
		waitFor("the receipt", () -> again.nothingWaits());
		openBob();
		waitFor("both online", () -> again.state() == LinkContact.State.ONLINE);
		assertTrue(alice.send(again, "new") || !again.nothingWaits());
		assertEquals("new", bobEvents.texts.poll(60, TimeUnit.SECONDS));
		assertEquals("nothing twice", null, bobEvents.texts.poll(3, TimeUnit.SECONDS));
	}

	@Test(timeout = 240000)
	public void whoWritesAndClosesAtOnceLeavesItAnyway() throws Exception {
		LinkContact a = atTheServer()[0];
		bob.close();
		waitFor("offline", () -> a.state() == LinkContact.State.OFFLINE);
		alice.send(a, "written in a hurry");
		alice.close();
		openBob();
		assertEquals("written in a hurry", bobEvents.texts.poll(3, TimeUnit.SECONDS));
	}

	@Test(timeout = 240000)
	public void aNewServerAddressMeansThatNothingWasLeftThere() throws Exception {
		LinkContact a = atTheServer()[0];
		bob.close();
		waitFor("offline", () -> a.state() == LinkContact.State.OFFLINE);
		alice.send(a, "moving");
		waitFor("the letter to be left", () -> a.postedTexts().size() == 1);
		assertTrue(alice.saveServerSettings("http://127.0.0.1:1/v1", "", "", false));
		assertEquals(Arrays.asList("moving"), a.queuedTexts());
	}

	/** Every answer of the server comes this much later, and each connection has to be opened */
	private static int slowDoor(int to, int millis) throws IOException {
		ServerSocket door = new ServerSocket(0, 50, java.net.InetAddress.getByName(LOCAL));
		Thread t = new Thread(() -> {
			while (true) {
				try {
					java.net.Socket near = door.accept();
					java.net.Socket far = new java.net.Socket(LOCAL, to);
					for (java.net.Socket[] way : new java.net.Socket[][] { { near, far }, { far, near } }) {
						Thread w = new Thread(() -> {
							byte[] b = new byte[65536];
							int n;
							try {
								while ((n = way[0].getInputStream().read(b)) > 0) {
									Thread.sleep(millis / 2);
									way[1].getOutputStream().write(b, 0, n);
								}
							} catch (IOException | InterruptedException e) {
								// closed
							}
							try {
								way[1].close();
							} catch (IOException e) {
								// closed
							}
						});
						w.setDaemon(true);
						w.start();
					}
				} catch (IOException e) {
					return;
				}
			}
		});
		t.setDaemon(true);
		t.start();
		return door.getLocalPort();
	}

	@Test(timeout = 240000)
	public void twentyFriendsWroteAndItIsAllThereWithinTwoSecondsAlsoOnASlowNetwork() throws Exception {
		assertTrue(bob.saveServerSettings(base, "", "", false));
		List<LinkSessionManager> friends = new ArrayList<LinkSessionManager>();
		try {
			for (int i = 0; i < 20; i++) {
				LinkSessionManager f = new LinkSessionManager(Identity.generate(), new File(dir, "f" + i + ".state"), LOCAL, 0, new Recorder());
				friends.add(f);
				assertTrue(f.saveServerSettings(base, "", "", false));
				LinkContact mine = f.acceptInvite(bob.createInvite(false, Arrays.asList(LOCAL + ":" + bob.listenPort()), 10).toText());
				f.setViaServer(mine, true);
			}
			waitFor("all friends", () -> bob.contacts().size() == 20);
			for (LinkContact c : bob.contacts()) {
				bob.setViaServer(c, true);
			}
			waitFor("the boxes", () -> friends.stream().allMatch(f -> f.contacts().get(0).mailOut() != null));
			String slow = base.replaceFirst(":[0-9]+/", ":" + slowDoor(new java.net.URL(base).getPort(), 200) + "/");
			assertTrue(bob.saveServerSettings(slow, "", "", false));
			bob.close();
			for (LinkSessionManager f : friends) {
				LinkContact c = f.contacts().get(0);
				waitFor("offline", () -> c.state() != LinkContact.State.ONLINE);
				f.send(c, "from " + friends.indexOf(f));
				f.close();
			}
			long opened = System.currentTimeMillis();
			openBob();
			for (int i = 0; i < 20; i++) {
				assertTrue("text " + i, bobEvents.texts.poll(20, TimeUnit.SECONDS) != null);
			}
			long took = System.currentTimeMillis() - opened;
			System.out.println("OPENED TO TWENTY TEXTS " + took + " ms");
			assertTrue("it took " + took + " ms", took < 2000);
		} finally {
			for (LinkSessionManager f : friends) {
				f.close();
			}
		}
	}

	@Test(timeout = 240000)
	public void withoutRoomForAnotherChatTheTextsArriveAnyway() throws Exception {
		Path config = serverFile("standalone").resolve("config.php");
		Files.write(config, new String(Files.readAllBytes(config), StandardCharsets.UTF_8).replace("'pipe_wait_max' => 0", "'pipe_wait_max' => 0, 'pipes_max' => 0").getBytes(StandardCharsets.UTF_8));
		LinkContact[] c = atTheServer();
		alice.disconnect(c[0]);
		waitFor("offline", () -> c[0].state() != LinkContact.State.ONLINE && c[1].state() != LinkContact.State.ONLINE);
		alice.setAddresses(c[0], Collections.<String>emptyList(), ""); // the ones that the line brought late: no direct way
		bob.setAddresses(c[1], Collections.<String>emptyList(), "");
		alice.disconnect(c[0]);
		waitFor("still offline", () -> c[0].state() != LinkContact.State.ONLINE && c[1].state() != LinkContact.State.ONLINE);
		alice.send(c[0], "no pipe");
		assertEquals("no pipe", bobEvents.texts.poll(30, TimeUnit.SECONDS));
		bob.send(c[1], "none here");
		assertEquals("none here", aliceEvents.texts.poll(30, TimeUnit.SECONDS));
		assertTrue("a line with no room for it, addresses known " + c[0].addresses() + c[1].addresses(), c[0].state() != LinkContact.State.ONLINE);
		waitFor("both to know", () -> c[0].nothingWaits() && c[1].nothingWaits());
	}

	@Test(timeout = 240000)
	public void aTextThatWasLeftAndIsThenSentOnTheLineIsShownOnce() throws Exception {
		LinkDemand.on = false; // the line is always up, as with an older version
		LinkContact a = atTheServer()[0];
		bob.close();
		waitFor("offline", () -> a.state() == LinkContact.State.OFFLINE);
		for (int i = 0; i < 5; i++) {
			alice.send(a, "text " + i);
		}
		waitFor("the letters to be left", () -> a.postedTexts().size() == 5);
		openBob(); // alice is there: the letters and the line bring the same texts
		for (int i = 0; i < 5; i++) {
			assertEquals("text " + i, bobEvents.texts.poll(60, TimeUnit.SECONDS));
		}
		waitFor("both online", () -> a.state() == LinkContact.State.ONLINE);
		waitFor("all confirmed", () -> a.nothingWaits() && a.postedTexts().isEmpty());
		assertEquals("nothing twice", null, bobEvents.texts.poll(3, TimeUnit.SECONDS));
	}

	@Test(timeout = 240000)
	public void aChatThatMayNotUseTheServerLeavesNothingThere() throws Exception {
		LinkContact[] c = atTheServer();
		LinkContact a = c[0];
		alice.setViaServer(a, false);
		waitFor("bob to be told", () -> c[1].mailOut() == null);
		bob.close();
		waitFor("offline", () -> a.state() == LinkContact.State.OFFLINE);
		alice.send(a, "secret");
		Thread.sleep(2500);
		assertEquals(Arrays.asList("secret"), a.queuedTexts());
		assertEquals(0, a.postedTexts().size());
	}

	private String dashboard() throws IOException {
		java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(base.replace("/index.php/v1", "/admin.php")).openConnection();
		c.setRequestProperty("Authorization", "Basic " + java.util.Base64.getEncoder().encodeToString("x:k".getBytes(StandardCharsets.UTF_8)));
		try (java.util.Scanner in = new java.util.Scanner(c.getInputStream(), "UTF-8").useDelimiter("\\A")) {
			String page = in.next();
			return page.substring(page.indexOf("id=\"diary\""), page.indexOf("<h3>People</h3>"));
		}
	}

	/** The same invite without the addresses: what is left when two phones are on mobile data */
	private static LinkInvite farAway(LinkInvite i) {
		return new LinkInvite(false, i.expiresAtSeconds(), i.fingerprint(), i.secret(), Arrays.asList(LinkInvite.serverHint(i.server())));
	}

	private static LinkTrouble whyNot(LinkSessionManager who, String invite, boolean useServer) throws Exception {
		try {
			who.acceptInvite(invite, useServer);
			throw new AssertionError("it should not connect");
		} catch (LinkTrouble.JoinException e) {
			return e.trouble();
		}
	}

	@Test(timeout = 240000)
	public void aFirstMeetingWorksThroughTheServerAlone() throws Exception {
		LinkDemand.on = false; // the line is always up, as with an older version
		assertTrue(alice.saveServerSettings(base, "", "", false));
		assertTrue(bob.saveServerSettings(base, "", "", false));
		LinkInvite made = alice.createInvite(false, Collections.<String>emptyList(), 10, true);
		assertEquals(base, LinkInvite.parse(made.toText()).server());
		String text = farAway(made).toText();
		assertEquals("only who agrees to use the server does", null, whyNot(bob, text, false));
		assertEquals(0, bob.contacts().size());
		final LinkContact b = bob.acceptInvite(text, true);
		waitFor("alice's contact", () -> alice.contacts().size() == 1);
		final LinkContact a = alice.contacts().get(0);
		waitFor("both online", () -> a.state() == LinkContact.State.ONLINE && b.state() == LinkContact.State.ONLINE);
		assertTrue("the chat goes on through the server", a.viaServer() && b.viaServer());
		waitFor("the handles", () -> !a.serverHandle().isEmpty() && !b.serverHandle().isEmpty());
		assertTrue(bob.send(b, "from far away"));
		assertEquals("from far away", aliceEvents.texts.poll(30, TimeUnit.SECONDS));
		assertFalse("used once", alice.isPending(made));

		// the line drops: no address on either side, and they find each other again
		alice.setAddresses(a, Collections.<String>emptyList(), "");
		bob.setAddresses(b, Collections.<String>emptyList(), "");
		waitFor("the server to know both", () -> "ok".equals(alice.serverCheck()) && "ok".equals(bob.serverCheck()));
		alice.disconnect(a);
		waitFor("offline", () -> a.state() != LinkContact.State.ONLINE && b.state() != LinkContact.State.ONLINE);
		alice.connectNow(a);
		bob.connectNow(b);
		waitFor("online again", () -> a.state() == LinkContact.State.ONLINE && b.state() == LinkContact.State.ONLINE);
	}

	@Test(timeout = 240000)
	public void aMeetingAtTheServerThatFailsSaysWhy() throws Exception {
		assertTrue(alice.saveServerSettings(base, "", "", false));
		LinkInvite made = alice.createInvite(false, Collections.<String>emptyList(), 10, true);
		String text = farAway(made).toText();
		assertEquals("bob has the server of the website", LinkTrouble.OTHER_SERVER, whyNot(bob, text, true));
		assertTrue(bob.saveServerSettings(base, "", "", false));
		alice.cancelInvite(made);
		assertEquals(LinkTrouble.NOBODY_AT_SERVER, whyNot(bob, text, true));
		assertTrue(bob.saveServerSettings("http://127.0.0.1:1/v1", "", "", false));
		LinkInvite nowhere = new LinkInvite(false, made.expiresAtSeconds(), made.fingerprint(), made.secret(), Arrays.asList(LinkInvite.serverHint("http://127.0.0.1:1/v1")));
		assertEquals(LinkTrouble.SERVER_PROBLEM, whyNot(bob, nowhere.toText(), true));
		assertTrue(alice.saveServerSettings("http://127.0.0.1:1/v1", "", "", false));
		final LinkInvite lost = alice.createInvite(false, Collections.<String>emptyList(), 10, true);
		waitFor("the inviter to know that the server is away", () -> alice.serverProblem(lost) != null);
	}

	private static String refusal(LinkSessionManager who, String name) throws Exception {
		try {
			who.inviteByName(name, 10);
			return "sent";
		} catch (screept.crypter.link.server.ServerException e) {
			return e.code();
		}
	}

	@Test(timeout = 240000)
	public void somebodyIsInvitedByUserName() throws Exception {
		assertTrue(alice.saveServerSettings(base, "", "", false));
		assertEquals("no_name", refusal(alice, "Bob"));
		assertTrue(alice.saveServerSettings(base, "", "Alice", false));
		assertEquals("unknown_user", refusal(alice, "Bob"));
		assertEquals("own_name", refusal(alice, "ALICE"));
		assertTrue(bob.saveServerSettings(base, "", "Bob", false));
		assertEquals("ok", bob.serverCheck());

		LinkInvite made = alice.inviteByName("bob", 10);
		assertTrue(alice.isPending(made));
		bob.serverCheck();
		LinkSessionManager.NamedInvite got = bobEvents.named.poll(30, TimeUnit.SECONDS);
		assertEquals("Alice", got.username());
		assertEquals(alice.myFingerprintHex(), got.contactId());
		bob.serverCheck();
		assertEquals("shown once, even if the server still has it", null, bobEvents.named.poll(1, TimeUnit.SECONDS));
		final LinkContact b = bob.acceptNamed(got);
		assertEquals("who invited sees the name they wrote to", "Bob", aliceEvents.names.poll(30, TimeUnit.SECONDS));
		waitFor("both online", () -> alice.contacts().size() == 1 && alice.contacts().get(0).state() == LinkContact.State.ONLINE && b.state() == LinkContact.State.ONLINE);
		assertTrue(alice.contacts().get(0).viaServer() && b.viaServer());
	}

	/** Who invites has closed the app; who joins waits, closes too, and the two meet as soon as both are there */
	@Test(timeout = 240000)
	public void anInviteWaitsUntilWhoMadeItOpensTheChatAgain() throws Exception {
		LinkJoins.firstPause = 1000;
		LinkJoins.leastPause = 300;
		assertTrue(alice.saveServerSettings(base, "", "", false));
		assertTrue(bob.saveServerSettings(base, "", "", false));
		LinkInvite made = alice.createInvite(false, Collections.<String>emptyList(), 10, true);
		LinkInvite withdrawn = alice.createInvite(false, Collections.<String>emptyList(), 10, true);
		alice.cancelInvite(withdrawn);
		String text = farAway(made).toText();
		alice.close();
		try {
			bob.acceptInvite(text, true);
			fail("nobody is there");
		} catch (LinkTrouble.JoinException e) {
			assertTrue("worth waiting", LinkSessionManager.canWait(e));
		}
		LinkWaitingJoin waiting = bob.waitForInviter(text, null, false, true, "mine");
		assertEquals("pasted twice, waits once", waiting, bob.waitForInviter(text, null, false, true, "mine"));
		assertEquals(alice.myFingerprintHex(), waiting.contactId());
		Thread.sleep(2500);
		bob.close();
		openBob();
		assertEquals(1, bob.waitingJoins().size());
		assertEquals("mine", bob.waitingJoins().get(0).note());
		assertEquals(null, bobEvents.joins.poll(3, TimeUnit.SECONDS));

		openAlice();
		assertTrue("still good after a restart", alice.isPending(made));
		assertFalse("withdrawn for good", alice.isPending(withdrawn));
		assertEquals("chat", bobEvents.joins.poll(60, TimeUnit.SECONDS));
		waitFor("both online", () -> alice.contacts().size() == 1 && alice.contacts().get(0).state() == LinkContact.State.ONLINE
				&& bob.contacts().get(0).state() == LinkContact.State.ONLINE);
		assertEquals(0, bob.waitingJoins().size());
		assertFalse("used once", alice.isPending(made));
		alice.close();
		openAlice();
		assertFalse("used once, also after a restart", alice.isPending(made));
		bob.close();
		openBob();
		assertEquals(0, bob.waitingJoins().size());
	}

	/** Every home has a 192.168.1.x: another ScreepT may answer there and hang up. It says nothing about the invite */
	@Test(timeout = 240000)
	public void anotherChatAtTheSameAddressDoesNotEndTheWait() throws Exception {
		LinkJoins.firstPause = 1000;
		LinkJoins.leastPause = 300;
		assertTrue(alice.saveServerSettings(base, "", "", false));
		assertTrue(bob.saveServerSettings(base, "", "", false));
		LinkInvite made = alice.createInvite(false, Collections.<String>emptyList(), 10, true);
		String text = new LinkInvite(false, made.expiresAtSeconds(), made.fingerprint(), made.secret(),
				Arrays.asList(LOCAL + ":" + bob.listenPort(), LinkInvite.serverHint(base))).toText(); // the one who answers is bob himself
		alice.close();
		try {
			bob.acceptInvite(text, true);
			fail("nobody is there");
		} catch (LinkTrouble.JoinException e) {
			assertTrue("worth waiting", LinkSessionManager.canWait(e));
		}
		bob.waitForInviter(text, null, false, true, null);
		assertEquals("still waiting after some tries", null, bobEvents.joins.poll(25, TimeUnit.SECONDS));
		assertEquals(1, bob.waitingJoins().size());
		openAlice();
		assertEquals("chat", bobEvents.joins.poll(60, TimeUnit.SECONDS));
	}

	@Test(timeout = 240000)
	public void anInviteToAGroupWaitsToo() throws Exception {
		LinkJoins.firstPause = 1000;
		alice.close();
		aliceState = new File(new File(dir, "alice"), "alice.state"); // two people never share the file of the groups
		openAlice();
		assertTrue(alice.saveServerSettings(base, "", "", false));
		assertTrue(bob.saveServerSettings(base, "", "", false));
		final String id = alice.groups().create("Trip", "Alice");
		screept.crypter.group.GroupInvite g = alice.groups().invite(id, false, Collections.<String>emptyList(), 10, true);
		String text = new screept.crypter.group.GroupInvite(g.groupId(), g.name(), g.relay(), farAway(LinkInvite.parse(g.linkInvite())).toText()).toText();
		alice.close();
		try {
			bob.groups().join(text, "Bob", true, true);
			fail("nobody is there");
		} catch (LinkTrouble.JoinException e) {
			assertTrue(LinkSessionManager.canWait(e));
		}
		assertEquals("Trip", bob.waitForInviter(text, "Bob", true, true, null).groupName());
		openAlice();
		assertEquals("group", bobEvents.joins.poll(60, TimeUnit.SECONDS));
		waitFor("the request", () -> !alice.groups().pendingOffers(id).isEmpty());
		alice.groups().acceptJoin(alice.groups().pendingOffers(id).get(0));
		waitFor("bob in the group", () -> bob.groups().with(id, n -> n.isMember() && n.canWrite()));
	}

	/** Pipe questions of the two sides, as the server counted them */
	private int pipeCalls(LinkInvite invite) throws Exception {
		String log = new String(Files.readAllBytes(serverFile("php.log")), StandardCharsets.ISO_8859_1);
		return log.split(LinkContact.hex(invite.relayToken()) + "/0\\?", -1).length - 1;
	}

	@Test(timeout = 240000)
	public void waitingForWhoInvitedAsksSeldomAndStops() throws Exception {
		LinkJoins.firstPause = 2000;
		LinkJoins.awayPause = 60000;
		assertTrue(bob.saveServerSettings(base, "", "", false));
		byte[] secret = new byte[LinkInvite.SECRET_BYTES];
		secret[0] = 7;
		long now = System.currentTimeMillis() / 1000;
		byte[] someone = new byte[LinkInvite.FINGERPRINT_BYTES];
		LinkInvite nobody = new LinkInvite(false, now + 600, someone, secret, Arrays.asList(LinkInvite.serverHint(base)));
		LinkWaitingJoin w = bob.waitForInviter(nobody.toText(), null, false, true, null);
		Thread.sleep(16000);
		int calls = pipeCalls(nobody);
		assertTrue("one question each time: " + calls, calls >= 2 && calls <= 9);
		bob.setAttentive(false);
		Thread.sleep(3000);
		calls = pipeCalls(nobody);
		Thread.sleep(9000);
		assertEquals("in the background hardly ever", calls, pipeCalls(nobody));
		bob.stopWaiting(w);
		bob.setAttentive(true);
		Thread.sleep(6000);
		assertEquals("given up", calls, pipeCalls(nobody));

		secret[0] = 8;
		LinkInvite brief = new LinkInvite(false, System.currentTimeMillis() / 1000 + 5, someone, secret, Arrays.asList(LinkInvite.serverHint(base)));
		bob.waitForInviter(brief.toText(), null, false, true, null);
		assertEquals("The invite has expired", bobEvents.joins.poll(20, TimeUnit.SECONDS));
		assertEquals(0, bob.waitingJoins().size());
	}

	private Path serverFile(String name) {
		return dir.toPath().resolve("srv").resolve(name);
	}

	/** Who has no access code is told so, and the server is left alone until something changes */
	@Test(timeout = 240000)
	public void aClosedServerIsNotCalledAgainAndAgain() throws Exception {
		Path config = serverFile("standalone").resolve("config.php");
		String text = new String(Files.readAllBytes(config), StandardCharsets.UTF_8);
		Files.write(config, text.replace("'settings' => array(", "'settings' => array('access_code' => 'sesame', ").getBytes(StandardCharsets.UTF_8));
		Thread.sleep(2500); // PHP looks at a file again after two seconds
		assertTrue("nothing uses the server yet", alice.contacts().isEmpty() && alice.serverUsername().isEmpty());
		assertTrue(alice.saveServerSettings(base, "", "", false));
		assertEquals("no code", LinkSessionManager.SERVER_CLOSED, alice.serverCheck());
		assertEquals("a wrong one", LinkSessionManager.SERVER_CLOSED, checkWith("wrong"));
		assertEquals("the right one", "ok", checkWith("sesame"));
		assertTrue(alice.saveServerSettings(base, "", "Alice", false));
		waitFor("alice to know", () -> alice.serverClosed());
		LinkInvite made = alice.createInvite(false, new ArrayList<String>(), 5, true);
		waitFor("the invite to ask for the code", () -> alice.serverNeedsCode(made));
		Thread.sleep(1500);
		int calls = calls();
		for (int i = 0; i < 3; i++) {
			alice.wakeUp();
			alice.tellServer();
			Thread.sleep(3500);
		}
		assertEquals("no call without a code", calls, calls());
		assertEquals("a wrong one with chats to look for", LinkSessionManager.SERVER_CLOSED, checkWith("wrong"));
		assertEquals("ok", checkWith("sesame"));
		waitFor("the invite to go on by itself", () -> !alice.serverNeedsCode(made) && alice.serverProblem(made) == null);
	}

	private String checkWith(String code) {
		alice.setServerCode(code);
		return alice.serverCheck();
	}

	private int calls() throws IOException {
		return new String(Files.readAllBytes(serverFile("php.log")), StandardCharsets.UTF_8).split("index.php", -1).length;
	}

	/** A phone that sleeps asks the server only now and then: looking at the chat meanwhile must not drop the line */
	@Test(timeout = 240000)
	public void aSleepingPeerAtTheServerIsNotDropped() throws Exception {
		LinkDemand.on = false; // the line is always up, as with an older version
		LinkContact[] c = pair();
		try (Cable cable = new Cable(alice.listenPort())) {
			joinBy(cable, c[0], c[1]);
			cable.cut();
			waitFor("bob to notice", () -> c[1].state() != LinkContact.State.ONLINE);
			alice.wakeUp();
			waitFor("both at the server", () -> c[0].state() == LinkContact.State.ONLINE && c[1].state() == LinkContact.State.ONLINE);
			Object line = session(alice);
			Object pipe = field(field(session(bob), "connection"), "socket");
			synchronized (field(pipe, "readLock")) { // bob reads nothing: it sleeps
				for (int i = 0; i < 4; i++) {
					alice.wakeUp();
					Thread.sleep(10000);
				}
				assertTrue("the same line", line == session(alice) && c[0].state() == LinkContact.State.ONLINE);
				assertTrue(alice.send(c[0], "good morning"));
			}
			assertEquals("good morning", bobEvents.texts.poll(20, TimeUnit.SECONDS));
			assertTrue(line == session(alice));
		}
	}

	private static Object session(LinkSessionManager who) throws Exception {
		return ((java.util.Map<?, ?>) field(who, "sessions")).values().iterator().next();
	}

	private static Object field(Object of, String name) throws Exception {
		java.lang.reflect.Field f = of.getClass().getDeclaredField(name);
		f.setAccessible(true);
		return f.get(of);
	}

	/** Longer than a failure of the network is waited out: busy is not a failure */
	@Test(timeout = 240000)
	public void aBusyServerDoesNotDropTheChat() throws Exception {
		LinkDemand.on = false; // the line is always up, as with an older version
		LinkContact[] c = pair();
		try (Cable cable = new Cable(alice.listenPort())) {
			joinBy(cable, c[0], c[1]);
			cable.cut();
			waitFor("bob to notice", () -> c[1].state() != LinkContact.State.ONLINE);
			alice.wakeUp();
			waitFor("both at the server", () -> c[0].state() == LinkContact.State.ONLINE && c[1].state() == LinkContact.State.ONLINE);
			assertTrue(alice.send(c[0], "before"));
			assertEquals("before", bobEvents.texts.poll(20, TimeUnit.SECONDS));
			java.util.List<java.nio.channels.FileChannel> places = new ArrayList<java.nio.channels.FileChannel>();
			for (int i = 0; i < 5; i++) {
				java.nio.channels.FileChannel place = java.nio.channels.FileChannel.open(serverFile("standalone").resolve("data").resolve("slots").resolve(String.valueOf(i)),
						java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.WRITE);
				places.add(place);
				place.lock();
			}
			assertEquals(LinkSessionManager.SERVER_BUSY, alice.serverCheck());
			// sending waits for the server, so it has a thread of its own, as in the apps
			java.util.concurrent.FutureTask<Boolean> sending = new java.util.concurrent.FutureTask<Boolean>(() -> alice.send(c[0], "while busy"));
			new Thread(sending).start();
			Thread.sleep(38000);
			assertEquals("nothing passes", null, bobEvents.texts.poll());
			for (java.nio.channels.FileChannel place : places) {
				place.close();
			}
			assertTrue("it left on the same line", sending.get(20, TimeUnit.SECONDS));
			assertEquals("while busy", bobEvents.texts.poll(20, TimeUnit.SECONDS));
			assertEquals("the same line", LinkContact.State.ONLINE, c[0].state());
			assertEquals("ok", alice.serverCheck());
		}
	}

	/** A cable between the two that can be cut so that only bob notices: what happens when a phone changes network */
	private static final class Cable implements java.io.Closeable {
		final java.net.ServerSocket door;
		final java.util.List<java.net.Socket> nearBob = new java.util.concurrent.CopyOnWriteArrayList<java.net.Socket>();
		final java.util.List<java.net.Socket> all = new java.util.concurrent.CopyOnWriteArrayList<java.net.Socket>();

		Cable(final int alicePort) throws IOException {
			door = new java.net.ServerSocket(0, 10, java.net.InetAddress.getByName(LOCAL));
			run(() -> {
				while (true) {
					java.net.Socket b = door.accept();
					java.net.Socket a = new java.net.Socket(LOCAL, alicePort);
					nearBob.add(b);
					all.add(a);
					all.add(b);
					run(() -> pump(a, b));
					run(() -> pump(b, a));
				}
			});
		}

		private interface Work {
			void go() throws IOException;
		}

		private static void run(final Work work) {
			Thread t = new Thread(() -> {
				try {
					work.go();
				} catch (IOException e) {
					// cut
				}
			});
			t.setDaemon(true);
			t.start();
		}

		private static void pump(java.net.Socket from, java.net.Socket to) throws IOException {
			byte[] buffer = new byte[8192];
			for (int n; (n = from.getInputStream().read(buffer)) >= 0;) {
				to.getOutputStream().write(buffer, 0, n);
			}
		}

		void cut() throws IOException {
			door.close();
			for (java.net.Socket s : nearBob) {
				s.close();
			}
		}

		@Override
		public void close() throws IOException {
			door.close();
			for (java.net.Socket s : all) {
				s.close();
			}
		}
	}

	/** Both use the server and bob calls alice through the cable; then neither has an address of the other */
	private void joinBy(Cable cable, final LinkContact a, final LinkContact b) throws Exception {
		assertTrue(alice.saveServerSettings(base, "", "", false));
		assertTrue(bob.saveServerSettings(base, "", "", false));
		alice.setViaServer(a, true);
		bob.setViaServer(b, true);
		waitFor("the handles", () -> !a.serverHandle().isEmpty() && !b.serverHandle().isEmpty());
		alice.setAddresses(a, Collections.<String>emptyList(), "");
		bob.setAddresses(b, Collections.<String>emptyList(), "");
		alice.setViaServer(a, false); // or they are together again at once, at the server
		bob.setViaServer(b, false);
		bob.disconnect(b);
		waitFor("offline", () -> a.state() == LinkContact.State.OFFLINE && b.state() == LinkContact.State.OFFLINE);
		bob.setAddresses(b, Arrays.asList(LOCAL + ":" + cable.door.getLocalPort()), "");
		bob.connectNow(b);
		waitFor("online by the cable", () -> a.state() == LinkContact.State.ONLINE && b.state() == LinkContact.State.ONLINE && !cable.nearBob.isEmpty());
		alice.setViaServer(a, true);
		bob.setViaServer(b, true);
		Thread.sleep(8000); // the addresses they tell each other; and a call is believed only against a line that is not brand new
		alice.setAddresses(a, Collections.<String>emptyList(), "");
		bob.setAddresses(b, Collections.<String>emptyList(), "");
	}

	@Test(timeout = 240000)
	public void whoLooksAliveAndIsNotComesBackByItself() throws Exception {
		LinkDemand.on = false; // the line is always up, as with an older version
		LinkContact[] c = pair();
		try (Cable cable = new Cable(alice.listenPort())) {
			joinBy(cable, c[0], c[1]);
			long cut = System.currentTimeMillis();
			cable.cut();
			waitFor("bob to notice", () -> c[1].state() != LinkContact.State.ONLINE);
			assertEquals("alice believes the line is up", LinkContact.State.ONLINE, c[0].state());
			// nobody touches anything
			waitFor("bob online again", () -> c[1].state() == LinkContact.State.ONLINE);
			assertTrue(bob.send(c[1], "back"));
			assertEquals("back", aliceEvents.texts.poll(20, TimeUnit.SECONDS));
			System.out.println("BACK by itself after " + (System.currentTimeMillis() - cut) + " ms");
		}
	}

	@Test(timeout = 240000)
	public void lookingAtTheChatFindsTheDeadLine() throws Exception {
		LinkDemand.on = false; // the line is always up, as with an older version
		LinkContact[] c = pair();
		try (Cable cable = new Cable(alice.listenPort())) {
			joinBy(cable, c[0], c[1]);
			long cut = System.currentTimeMillis();
			cable.cut();
			waitFor("bob to notice", () -> c[1].state() != LinkContact.State.ONLINE);
			alice.wakeUp();
			bob.wakeUp();
			waitFor("both online again", () -> c[0].state() == LinkContact.State.ONLINE && c[1].state() == LinkContact.State.ONLINE);
			assertTrue(alice.send(c[0], "still here"));
			assertEquals("still here", bobEvents.texts.poll(20, TimeUnit.SECONDS));
			long took = System.currentTimeMillis() - cut;
			System.out.println("BACK by looking after " + took + " ms");
			assertTrue("within half a minute: " + took, took < 30000);
		}
	}

	@Test(timeout = 240000)
	public void aGoodLineIsNotTouchedByLookingAtIt() throws Exception {
		LinkContact[] c = pair();
		final java.util.concurrent.atomic.AtomicBoolean fell = new java.util.concurrent.atomic.AtomicBoolean();
		alice.wakeUp();
		bob.wakeUp();
		long end = System.currentTimeMillis() + 9000;
		while (System.currentTimeMillis() < end) {
			if (c[0].state() != LinkContact.State.ONLINE || c[1].state() != LinkContact.State.ONLINE) {
				fell.set(true);
			}
			Thread.sleep(20);
		}
		assertFalse(fell.get());
	}

	/** The line fell while the key was changing: alice has the new one, bob is still at the one before */
	@Test(timeout = 240000)
	public void aSideThatIsAKeyBehindIsFoundAtTheServer() throws Exception {
		LinkContact[] c = pair();
		try (Cable cable = new Cable(alice.listenPort())) {
			joinBy(cable, c[0], c[1]);
			byte[] before = c[0].previousKeyCopy();
			assertTrue("alice answered: she keeps the key before", before != null);
			alice.setViaServer(c[0], false);
			bob.setViaServer(c[1], false);
			bob.disconnect(c[1]);
			waitFor("offline", () -> c[0].state() == LinkContact.State.OFFLINE && c[1].state() == LinkContact.State.OFFLINE);
			synchronized (c[1]) {
				c[1].latestKey = before;
				c[1].previousKey = null;
			}
			alice.setViaServer(c[0], true);
			bob.setViaServer(c[1], true);
			long start = System.currentTimeMillis();
			long end = start + 200000;
			while (System.currentTimeMillis() < end && !(c[0].state() == LinkContact.State.ONLINE && c[1].state() == LinkContact.State.ONLINE)) {
				Thread.sleep(200);
			}
			assertEquals(LinkContact.State.ONLINE, c[0].state());
			assertEquals(LinkContact.State.ONLINE, c[1].state());
			System.out.println("BACK a key behind after " + (System.currentTimeMillis() - start) + " ms");
		}
	}

	@Test(timeout = 240000)
	public void aChatThatIsOnlyDirectStaysSoWhenInvitedAgain() throws Exception {
		LinkContact[] c = pair();
		assertTrue(alice.saveServerSettings(base, "", "", false));
		assertTrue(bob.saveServerSettings(base, "", "", false));
		final LinkInvite again = alice.createInvite(false, Arrays.asList(LOCAL + ":" + alice.listenPort()), 10, true);
		assertEquals(c[1], bob.acceptInvite(again.toText(), false));
		waitFor("the invite to be used", () -> !alice.isPending(again));
		waitFor("online", () -> c[0].state() == LinkContact.State.ONLINE && c[1].state() == LinkContact.State.ONLINE);
		assertFalse(c[0].viaServer());
		assertFalse(c[1].viaServer());
	}

	@Test(timeout = 240000)
	public void theAccessCodeCanBeGivenWhileTheInviteWaits() throws Exception {
		Path config = dir.toPath().resolve("srv").resolve("standalone").resolve("config.php");
		String text = new String(Files.readAllBytes(config), StandardCharsets.UTF_8);
		Files.write(config, text.replace("'settings' => array(", "'settings' => array('access_code' => 'sesame', ").getBytes(StandardCharsets.UTF_8));
		assertTrue(alice.saveServerSettings(base, "", "Alice", false));
		assertTrue(bob.saveServerSettings(base, "wrong", "", false));
		final LinkInvite made = alice.createInvite(false, Collections.<String>emptyList(), 10, true);
		waitFor("the server to ask", () -> alice.serverNeedsCode(made));
		assertEquals("access_code", refusal(alice, "Bob"));
		alice.setServerCode("sesame");
		waitFor("the server to accept", () -> alice.serverProblem(made) == null && !alice.serverNeedsCode(made));
		assertEquals("the rest stays", "Alice", alice.serverUsername());
		try {
			bob.acceptInvite(farAway(made).toText(), true);
			fail("the code is wrong");
		} catch (LinkTrouble.JoinException e) {
			assertEquals(LinkTrouble.SERVER_PROBLEM, e.trouble());
			assertTrue(LinkSessionManager.isCodeNeeded(e));
		}
		bob.setServerCode("sesame");
		final LinkContact b = bob.acceptInvite(farAway(made).toText(), true);
		waitFor("online", () -> b.state() == LinkContact.State.ONLINE);
	}

	/** Same key = same pipe: what an attempt that failed left there must not stop the next ones */
	@Test(timeout = 240000)
	public void aMeetingThatFailedDoesNotSpoilTheNextOne() throws Exception {
		LinkDemand.on = false; // the line is always up, as with an older version
		LinkContact[] c = pair();
		final LinkContact a = c[0], b = c[1];
		assertTrue(alice.saveServerSettings(base, "", "", false));
		assertTrue(bob.saveServerSettings(base, "", "", false));
		alice.setViaServer(a, true);
		bob.setViaServer(b, true);
		waitFor("the handles", () -> !a.serverHandle().isEmpty() && !b.serverHandle().isEmpty());
		byte[] token = LinkRelay.token(a.latestKeyCopy());
		LinkServerClient server = new LinkServerClient(base, "", null);
		for (int side = 0; side < 2; side++) {
			server.pipePut(token, side, 1, new byte[] { 0, 1, 7 });
			server.pipeClose(token, side);
		}
		alice.disconnect(a);
		waitFor("offline", () -> a.state() != LinkContact.State.ONLINE && b.state() != LinkContact.State.ONLINE);
		alice.setAddresses(a, Collections.<String>emptyList(), "");
		bob.setAddresses(b, Collections.<String>emptyList(), "");
		alice.connectNow(a);
		bob.connectNow(b);
		waitFor("both online again", () -> a.state() == LinkContact.State.ONLINE && b.state() == LinkContact.State.ONLINE);
	}

	@Test(timeout = 240000)
	public void aPublishedAddressIsLearntFromTheServerAndDialledDirectly() throws Exception {
		LinkContact[] c = pair();
		final LinkContact a = c[0], b = c[1];
		assertTrue(alice.saveServerSettings(base, "", "", true));
		assertTrue(bob.saveServerSettings(base, "", "", true));
		alice.setViaServer(a, true);
		bob.setViaServer(b, true);
		waitFor("handles", () -> !a.serverHandle().isEmpty() && !b.serverHandle().isEmpty());
		waitFor("both known by the server", () -> "ok".equals(alice.serverStatus()) && "ok".equals(bob.serverStatus()));
		alice.setAddresses(a, Collections.<String>emptyList(), "");
		bob.setAddresses(b, Collections.<String>emptyList(), "");
		alice.disconnect(a);
		waitFor("offline", () -> a.state() != LinkContact.State.ONLINE && b.state() != LinkContact.State.ONLINE);
		// the next presence round (forced by saving the settings again) looks the contacts up and learns where they listen
		assertTrue(bob.saveServerSettings(base, "", "", true));
		bob.setViaServer(b, true);
		waitFor("bob to learn where alice listens", () -> b.addresses().contains(LOCAL + ":" + alice.listenPort()));
		alice.connectNow(a);
		bob.connectNow(b);
		waitFor("online again", () -> a.state() == LinkContact.State.ONLINE && b.state() == LinkContact.State.ONLINE);
		assertTrue(alice.send(a, "direct again"));
		assertEquals("direct again", bobEvents.texts.poll(30, TimeUnit.SECONDS));
	}
	@Test(timeout = 240000)
	public void aChatLeftOnPeerToPeerNeverTouchesTheServer() throws Exception {
		LinkContact[] c = pair();
		final LinkContact a = c[0], b = c[1];
		assertTrue(alice.saveServerSettings(base, "", "", true));
		assertTrue(bob.saveServerSettings(base, "", "", true));
		alice.setViaServer(a, true); // only Alice allows the server for this chat
		waitFor("bob to know alice's handle", () -> !b.serverHandle().isEmpty());
		assertEquals("a full round of alice, the server answers", "ok", alice.serverCheck());
		assertEquals("a full round of bob, the server answers", "ok", bob.serverCheck());
		assertEquals("Bob never told Alice his server handle", "", a.serverHandle());
		LinkServerClient probe = new LinkServerClient(base, "", null);
		screept.crypter.link.server.ServerIdentity stranger = screept.crypter.link.server.ServerIdentity.generate();
		probe.presence(stranger, "", "", "ScreepT test", Collections.<String>emptyList(), Collections.<String, String>emptyMap());
		assertFalse("Bob's handle is unknown to the server", probe.lookup(stranger, bob.serverHandle()).found);
	}
	/** Both closed ScreepT and are somewhere else (another port here): with the server nobody has to send a new invite */
	@Test(timeout = 240000)
	public void whenBothMoveTheServerPutsThemBackInTouchAndANewInviteKeepsTheChoice() throws Exception {
		alice.close();
		bob.close();
		Identity aliceId = Identity.generate();
		Identity bobId = Identity.generate();
		File bobState = new File(dir, "bob2.state");
		aliceState = new File(dir, "alice2.state");
		alice = new LinkSessionManager(aliceId, aliceState, LOCAL, 0, aliceEvents);
		bob = new LinkSessionManager(bobId, bobState, LOCAL, 0, bobEvents);
		LinkContact[] c = pair();
		assertTrue(alice.saveServerSettings(base, "", "", true));
		assertTrue(bob.saveServerSettings(base, "", "", true));
		alice.setViaServer(c[0], true);
		bob.setViaServer(c[1], true);
		waitFor("handles", () -> !c[0].serverHandle().isEmpty() && !c[1].serverHandle().isEmpty());
		alice.rename(c[0], "My Bob");
		alice.setVerified(c[0], true);
		alice.close();
		bob.close();
		alice = new LinkSessionManager(aliceId, aliceState, LOCAL, 0, aliceEvents);
		bob = new LinkSessionManager(bobId, bobState, LOCAL, 0, bobEvents);
		waitFor("both online again by themselves", () -> alice.contacts().get(0).state() == LinkContact.State.ONLINE
				&& bob.contacts().get(0).state() == LinkContact.State.ONLINE);
		assertTrue(alice.send(alice.contacts().get(0), "found you"));
		assertEquals("found you", bobEvents.texts.poll(30, TimeUnit.SECONDS));

		bob.disconnect(bob.contacts().get(0));
		bob.acceptInvite(alice.createInvite(false, Arrays.asList(LOCAL + ":" + alice.listenPort()), 10).toText());
		waitFor("online after the new invite", () -> alice.contacts().get(0).state() == LinkContact.State.ONLINE
				&& bob.contacts().get(0).state() == LinkContact.State.ONLINE);
		assertEquals(1, alice.contacts().size());
		assertEquals(1, bob.contacts().size());
		LinkContact a = alice.contacts().get(0);
		assertTrue("name, mark and way of connecting stay", "My Bob".equals(a.name()) && a.isVerified() && a.viaServer() && bob.contacts().get(0).viaServer());
	}

	@Test(timeout = 240000)
	public void aGroupWorksWhenItsMembersOnlyMeetThroughTheServer() throws Exception {
		LinkContact[] c = pair();
		final LinkContact a = c[0], b = c[1];
		assertTrue(alice.saveServerSettings(base, "", "", false));
		assertTrue(bob.saveServerSettings(base, "", "", false));
		alice.setViaServer(a, true);
		bob.setViaServer(b, true);
		waitFor("handles", () -> !a.serverHandle().isEmpty() && !b.serverHandle().isEmpty());
		waitFor("both known by the server", () -> "ok".equals(alice.serverStatus()) && "ok".equals(bob.serverStatus()));
		final String id = alice.groups().create("Trip", "Alice");
		bob.groups().join(alice.groups().invite(id, false, Arrays.asList(LOCAL + ":" + alice.listenPort()), 10).toText(), "Bob", true);
		waitFor("the request", () -> !alice.groups().pendingOffers(id).isEmpty());
		alice.groups().acceptJoin(alice.groups().pendingOffers(id).get(0));
		waitFor("bob in the group", () -> bob.groups().with(id, n -> n.isMember() && n.canWrite()));

		// the automatic round can call again right after the goodbye, before anybody sees them offline: then once more
		waitFor("offline", () -> {
			alice.setAddresses(a, Collections.<String>emptyList(), "");
			bob.setAddresses(b, Collections.<String>emptyList(), "");
			alice.disconnect(a);
			Thread.sleep(50);
			return a.state() != LinkContact.State.ONLINE && b.state() != LinkContact.State.ONLINE;
		});
		alice.groups().send(id, "while apart");
		alice.connectNow(a);
		bob.connectNow(b);
		waitFor("the text through the server", () -> bob.groups().with(id, n -> n.lastMessage() != null && "while apart".equals(n.lastMessage().text)));
		bob.groups().leave(id);
		waitFor("alice knows bob left", () -> alice.groups().with(id, n -> n.memberNames().size() == 1));
	}

	@Test(timeout = 180000)
	public void aUserNameAlreadyTakenIsReportedAtOnce() throws Exception {
		assertTrue(alice.saveServerSettings(base, "", "samename", false));
		assertEquals("ok", alice.serverCheck());
		assertTrue(bob.saveServerSettings(base, "", "samename", false));
		String answer = bob.serverCheck();
		assertFalse("the name belongs to Alice: " + answer, "ok".equals(answer));
		assertTrue(answer, answer.toLowerCase().contains("user name"));
		assertTrue(bob.saveServerSettings(base, "", "othername", false));
		assertEquals("ok", bob.serverCheck());
	}

	// --------------------------------------------------------------------------------------- lines only when needed

	/** Two friends at the server who have nothing to say: no line, and yet they see each other */
	private LinkContact[] resting() throws Exception {
		LinkDemand.talkRest = 1500;
		LinkDemand.syncRest = 1000;
		LinkDemand.wantLasts = 5000;
		LinkContact[] c = atTheServer();
		alice.disconnect(c[0]);
		waitFor("the old line to end", () -> c[0].state() != LinkContact.State.ONLINE && c[1].state() != LinkContact.State.ONLINE);
		alice.setAddresses(c[0], Collections.<String>emptyList(), ""); // the ones that the line brought late: a direct line never rests
		bob.setAddresses(c[1], Collections.<String>emptyList(), "");
		alice.disconnect(c[0]);
		waitFor("no line at all", () -> c[0].state() != LinkContact.State.ONLINE && c[1].state() != LinkContact.State.ONLINE);
		alice.open(c[0]);
		waitFor("a line at the server", () -> c[0].state() == LinkContact.State.ONLINE && c[1].state() == LinkContact.State.ONLINE);
		try {
			waitFor("the line to be given back", () -> isResting(c[0]) && isResting(c[1]));
		} catch (AssertionError e) {
			throw new AssertionError(e.getMessage() + ": alice sees bob " + how(c[0]) + ", bob sees alice " + how(c[1])
					+ (alice.passesServer(c[0]) ? ", line of the server" : ", direct line, which is never given back"), e);
		}
		return c;
	}

	private static boolean isResting(LinkContact c) {
		return c.state() != LinkContact.State.ONLINE && c.isHere();
	}

	private static String how(LinkContact c) {
		return c.state() + (c.isHere() ? " here" : " gone") + (LinkDemand.wanted(c) ? " wanted" + (c.wantedByThem ? " by them" : "") : "");
	}

	private static void expect(BlockingQueue<String> texts, String text, int seconds) throws Exception {
		assertEquals(text, texts.poll(seconds, TimeUnit.SECONDS));
	}

	@Test(timeout = 240000)
	public void whoHasNothingToSayTakesNoPlaceAndIsStillOnline() throws Exception {
		LinkContact[] c = resting();
		aliceEvents.notices.clear();
		bobEvents.notices.clear();
		for (int i = 0; i < 100; i++) { // more than one round with the server, which must not bring the line back
			assertTrue("after " + i / 5 + " s: " + how(c[0]) + ", " + how(c[1]), isResting(c[0]) && isResting(c[1]));
			if (i % 25 == 0) {
				alice.wakeUp();
				bob.callAway();
			}
			Thread.sleep(200);
		}
		assertEquals("nobody is told that a line was lost", 0, aliceEvents.notices.size() + bobEvents.notices.size());
		assertFalse("a phone may sleep", alice.somebodyWaits());
		LinkDemand.talkRest = 180000;
		alice.send(c[0], "are you there?");
		expect(bobEvents.texts, "are you there?", 8);
		bob.send(c[1], "always");
		expect(aliceEvents.texts, "always", 8);
		waitFor("a line for who talks", () -> c[0].state() == LinkContact.State.ONLINE && c[1].state() == LinkContact.State.ONLINE);
		waitFor("all confirmed", () -> c[0].nothingWaits() && c[1].nothingWaits());
		assertEquals("nothing twice", null, bobEvents.texts.poll(3, TimeUnit.SECONDS));
	}

	@Test(timeout = 240000)
	public void whatIsWrittenWhileTheLineIsGivenBackArrivesOnceAndInOrder() throws Exception {
		LinkContact[] c = resting();
		LinkDemand.talkRest = 300;
		LinkDemand.syncRest = 100;
		java.util.Random random = new java.util.Random(7);
		List<String> toBob = new ArrayList<String>();
		List<String> toAlice = new ArrayList<String>();
		for (int i = 0; i < 24; i++) {
			boolean first = random.nextBoolean();
			(first ? toBob : toAlice).add("n" + i);
			(first ? alice : bob).send(first ? c[0] : c[1], "n" + i);
			c[0].wantedUntil = 0;
			c[1].wantedUntil = 0;
			Thread.sleep(random.nextInt(2600));
		}
		for (String t : toBob) {
			expect(bobEvents.texts, t, 30);
		}
		for (String t : toAlice) {
			expect(aliceEvents.texts, t, 30);
		}
		waitFor("all confirmed", () -> c[0].nothingWaits() && c[1].nothingWaits());
		assertEquals(null, bobEvents.texts.poll(3, TimeUnit.SECONDS));
		assertEquals(null, aliceEvents.texts.poll(1, TimeUnit.SECONDS));
	}

	@Test(timeout = 240000)
	public void aFileAndADeletionNeedNoLineBefore() throws Exception {
		LinkContact[] c = resting();
		assertTrue(alice.sendDelete(c[0], "oops"));
		org.junit.Assert.assertArrayEquals(LinkSessionManager.textTag("oops"), bobEvents.deleted.poll(10, TimeUnit.SECONDS));
		assertTrue(c[0].takesFiles());
		byte[] data = new byte[60000];
		new java.util.Random(1).nextBytes(data);
		alice.sendFile(c[0], "a.bin", data, null);
		org.junit.Assert.assertArrayEquals(data, bobEvents.files.poll(30, TimeUnit.SECONDS));
	}

	@Test(timeout = 240000)
	public void aFileSentWhileTheLineIsGivenBackArrivesOnce() throws Exception {
		LinkContact[] c = resting();
		LinkDemand.talkRest = 5000;
		LinkDemand.wantLasts = 2000;
		for (int i = 0; i < 6; i++) {
			byte[] data = new byte[3000 + i];
			alice.sendFile(c[0], "f" + i, data, null);
			byte[] got = bobEvents.files.poll(20, TimeUnit.SECONDS);
			assertTrue("file " + i, got != null && got.length == data.length);
			Thread.sleep(4300 + i * 300); // around the moment in which the line ends
		}
		assertEquals("nothing twice", null, bobEvents.files.poll(1, TimeUnit.SECONDS));
	}

	@Test(timeout = 240000)
	public void twoPhonesThatKeepTheLineUpGiveItBackAnyway() throws Exception {
		LinkContact[] c = resting();
		LinkDemand.talkRest = 60000; // on a slow PC a line that lasts 5 s ends before both see it
		alice.open(c[0]);
		waitFor("a line", () -> c[0].state() == LinkContact.State.ONLINE && c[1].state() == LinkContact.State.ONLINE);
		LinkDemand.talkRest = 5000;
		long end = System.currentTimeMillis() + 25000;
		while (System.currentTimeMillis() < end && !(isResting(c[0]) && isResting(c[1]))) {
			alice.sendTyping(c[0], false);
			bob.sendTyping(c[1], false);
			Thread.sleep(500);
		}
		assertTrue(isResting(c[0]) && isResting(c[1]));
	}

	@Test(timeout = 240000)
	public void aPersonWhoStopsUsingTheServerSaysItWithoutALine() throws Exception {
		LinkContact[] c = resting();
		alice.setViaServer(c[0], false);
		waitFor("bob to be told", () -> c[1].mailOut() == null);
	}

	@Test(timeout = 240000)
	public void whoMovesToAnotherServerSaysItBeforeLeaving() throws Exception {
		LinkContact[] c = resting();
		assertTrue(alice.saveServerSettings("http://127.0.0.1:1/v1", "", "", false));
		waitFor("bob to be told", () -> c[1].mailOut() == null);
		bob.send(c[1], "where are you?");
		Thread.sleep(3000);
		assertEquals("it waits here, not in a box that nobody opens", Arrays.asList("where are you?"), c[1].queuedTexts());
		assertEquals(0, c[1].postedTexts().size());
	}

	@Test(timeout = 240000)
	public void whoStopsUsingAnyServerSaysItToo() throws Exception {
		LinkContact[] c = resting();
		alice.setServerAllowed(false);
		waitFor("bob to be told", () -> c[1].mailOut() == null);
	}

	@Test(timeout = 240000)
	public void theNewsOfAGroupReachWhoHasNoLineAlsoThroughAFriend() throws Exception {
		LinkContact[] c = atTheServer();
		final String id = alice.groups().create("Trip", "Alice");
		bob.groups().join(alice.groups().invite(id, false, Arrays.asList(LOCAL + ":" + alice.listenPort()), 10).toText(), "Bob", true);
		waitFor("the request", () -> !alice.groups().pendingOffers(id).isEmpty());
		alice.groups().acceptJoin(alice.groups().pendingOffers(id).get(0));
		waitFor("bob in the group", () -> bob.groups().with(id, n -> n.isMember() && n.canWrite()));
		Recorder carolEvents = new Recorder(); // a friend of bob, whom alice does not know
		try (LinkSessionManager carol = new LinkSessionManager(Identity.generate(), new File(dir, "carol.state"), LOCAL, 0, carolEvents)) {
			LinkContact cb = carol.acceptInvite(bob.createInvite(false, Arrays.asList(LOCAL + ":" + bob.listenPort()), 10).toText());
			waitFor("bob's contact", () -> bob.contacts().size() == 2 && cb.latestKeyCopy() != null);
			LinkContact bc = bob.contacts().get(1);
			assertTrue(carol.saveServerSettings(base, "", "", false));
			carol.setViaServer(cb, true);
			bob.setViaServer(bc, true);
			waitFor("the boxes", () -> bc.mailOut() != null && cb.mailOut() != null && !cb.serverHandle().isEmpty() && !bc.serverHandle().isEmpty());
			carol.groups().join(bob.groups().invite(id, false, Arrays.asList(LOCAL + ":" + bob.listenPort()), 10).toText(), "Carol", true);
			waitFor("her request", () -> !bob.groups().pendingOffers(id).isEmpty());
			bob.groups().acceptJoin(bob.groups().pendingOffers(id).get(0));
			waitFor("carol in the group", () -> carol.groups().with(id, n -> n.isMember() && n.canWrite()) && alice.groups().with(id, n -> n.memberNames().size() == 3));
			LinkDemand.talkRest = 1500;
			LinkDemand.syncRest = 1000;
			waitFor("nobody on a line", () -> {
				for (Object[] one : new Object[][] { { alice, c[0] }, { bob, c[1] }, { bob, bc }, { carol, cb } }) {
					LinkContact who = (LinkContact) one[1];
					who.wantedUntil = 0;
					((LinkSessionManager) one[0]).setAddresses(who, Collections.<String>emptyList(), "");
					if (who.state() == LinkContact.State.ONLINE) {
						((LinkSessionManager) one[0]).disconnect(who);
					}
				}
				Thread.sleep(300);
				return isResting(c[0]) && isResting(c[1]) && isResting(bc) && isResting(cb);
			});
			long began = System.currentTimeMillis();
			alice.groups().send(id, "hello all");
			waitFor("bob to read it", () -> bob.groups().with(id, n -> n.lastMessage() != null && "hello all".equals(n.lastMessage().text)));
			long atBob = System.currentTimeMillis() - began;
			waitFor("carol to read it", () -> carol.groups().with(id, n -> n.lastMessage() != null && "hello all".equals(n.lastMessage().text)));
			System.out.println("GROUP bob " + atBob + " ms, carol " + (System.currentTimeMillis() - began) + " ms");
			carol.close();
			alice.groups().send(id, "without carol");
			waitFor("bob to have it", () -> bob.groups().with(id, n -> "without carol".equals(n.lastMessage().text)));
		}
	}

	@Test(timeout = 240000)
	public void whatIsWrittenOnADeadLineArrivesOnceAlsoWhenLinesAreOnlyMadeIfNeeded() throws Exception {
		LinkContact[] c = pair();
		try (Cable cable = new Cable(alice.listenPort())) {
			joinBy(cable, c[0], c[1]);
			alice.send(c[0], "before");
			expect(bobEvents.texts, "before", 10);
			cable.cut();
			waitFor("bob to notice", () -> c[1].state() != LinkContact.State.ONLINE);
			alice.send(c[0], "she does not know yet");
			bob.send(c[1], "he does");
			expect(bobEvents.texts, "she does not know yet", 40);
			expect(aliceEvents.texts, "he does", 40);
			waitFor("all confirmed", () -> c[0].nothingWaits() && c[1].nothingWaits());
			assertEquals("nothing twice", null, bobEvents.texts.poll(2, TimeUnit.SECONDS));
		}
	}
}
