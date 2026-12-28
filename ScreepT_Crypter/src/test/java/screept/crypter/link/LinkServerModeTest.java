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

	@Before
	public void setUp() throws Exception {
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
		alice = new LinkSessionManager(Identity.generate(), aliceState, LOCAL, 0, aliceEvents);
		bob = new LinkSessionManager(Identity.generate(), new File(dir, "bob.state"), LOCAL, 0, bobEvents);
	}

	@After
	public void tearDown() {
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
		waitFor("alice to be known by the server", () -> "ok".equals(alice.serverStatus()));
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
}
