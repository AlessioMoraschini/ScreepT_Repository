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
package screept.crypter.link.server;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import screept.crypter.engine.Identity;
import screept.crypter.engine.SecureLink;
import screept.crypter.link.LinkConnection;
import screept.crypter.link.LinkDialer;
import screept.crypter.link.LinkRelay;

/**
 * The client against the real PHP server (standalone entry point on PHP's built-in web server, 127.0.0.1, SQLite in a temp
 * folder). Skipped when PHP with OpenSSL or the server project is not there. Never opens a window or a sound.
 *
 * The built-in server serves one request at a time, so these runs use short polling ({@code pipe_wait_max} = 0), which is
 * also the mode small shared hosts need.
 */
public class LinkServerClientTest {

	private static final SecureRandom RANDOM = new SecureRandom();

	private final List<Process> started = new java.util.ArrayList<Process>();
	private Path work;
	private String php;
	private Path project;

	@Before
	public void findPhp() throws Exception {
		project = Paths.get(System.getProperty("scpt.server.project", "../../../scpt-link-server")).toAbsolutePath().normalize();
		assumeTrue("server project not found: " + project, Files.isDirectory(project.resolve("core")));
		php = null;
		for (String candidate : new String[] { "php", "C:\\xampp\\php7_4\\php.exe", "C:\\xampp\\php\\php.exe", "/usr/bin/php" }) {
			if (canRunPhp(candidate)) {
				php = candidate;
				break;
			}
		}
		assumeTrue("PHP with OpenSSL not found", php != null);
		work = Files.createTempDirectory("scpt-server-test");
	}

	private static boolean canRunPhp(String exe) {
		try {
			Process p = new ProcessBuilder(exe, "-d", "extension=openssl", "-r", "echo function_exists('openssl_verify') ? 'yes' : 'no';")
					.redirectErrorStream(true).start();
			String out = new String(readAll(p.getInputStream()), StandardCharsets.UTF_8);
			p.waitFor(20, TimeUnit.SECONDS);
			return out.trim().endsWith("yes");
		} catch (Exception e) {
			return false;
		}
	}

	private static byte[] readAll(InputStream in) throws IOException {
		java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
		byte[] b = new byte[4096];
		int n;
		while ((n = in.read(b)) > 0) {
			out.write(b, 0, n);
		}
		return out.toByteArray();
	}

	@After
	public void stopServers() {
		for (Process p : started) {
			p.destroyForcibly();
		}
		if (work != null) {
			deleteTree(work.toFile());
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

	/** Starts a server with the given extra settings (PHP array body); returns its base URL */
	private String startServer(String name, String settings) throws Exception {
		Path root = work.resolve(name);
		Files.createDirectories(root);
		copyTree(project.resolve("core"), root.resolve("core"));
		copyTree(project.resolve("standalone"), root.resolve("standalone"));
		Files.delete(root.resolve("standalone").resolve("data").resolve(".htaccess"));
		String db = root.resolve("db.sqlite").toString().replace('\\', '/');
		String config = "<?php return array('db' => array('dsn' => 'sqlite:" + db + "', 'user' => null, 'password' => null, 'prefix' => 'scpt_'),"
				+ " 'admin_key' => 'k', 'settings' => array(" + settings + "));\n";
		Files.write(root.resolve("standalone").resolve("config.php"), config.getBytes(StandardCharsets.UTF_8));
		int port;
		try (ServerSocket s = new ServerSocket(0)) {
			port = s.getLocalPort();
		}
		ProcessBuilder pb = new ProcessBuilder(php, "-d", "extension=openssl", "-S", "127.0.0.1:" + port, "-t", root.resolve("standalone").toString());
		pb.redirectErrorStream(true);
		pb.redirectOutput(root.resolve("php.log").toFile());
		started.add(pb.start());
		String base = "http://127.0.0.1:" + port + "/index.php/v1";
		long deadline = System.currentTimeMillis() + 20000;
		while (true) {
			try {
				new LinkServerClient(base, "", null).info();
				return base;
			} catch (ServerException e) {
				return base; // it answered (a locked server still says no)
			} catch (IOException e) {
				if (System.currentTimeMillis() > deadline) {
					throw new AssertionError("the PHP server did not start", e);
				}
				Thread.sleep(200);
			}
		}
	}

	private static byte[] random32() {
		byte[] b = new byte[32];
		RANDOM.nextBytes(b);
		return b;
	}

	// ------------------------------------------------------------------------------------------------------ tests

	/** A big file makes more calls than a server allows in a minute: it goes on later, it does not fail */
	@Test(timeout = 60000)
	public void tooManyCallsMakeTheChatWaitAndNotEnd() throws Exception {
		final java.util.concurrent.atomic.AtomicInteger refused = new java.util.concurrent.atomic.AtomicInteger();
		final java.util.concurrent.atomic.AtomicInteger puts = new java.util.concurrent.atomic.AtomicInteger();
		com.sun.net.httpserver.HttpServer server = com.sun.net.httpserver.HttpServer.create(
				new java.net.InetSocketAddress(java.net.InetAddress.getByName("127.0.0.1"), 0), 0);
		server.createContext("/", exchange -> {
			String answer = "{\"proto\":1,\"limits\":{\"pipe_chunk_max\":24576}}";
			int status = 200;
			if (exchange.getRequestMethod().equals("POST")) {
				int n = puts.incrementAndGet();
				status = n == 2 ? 200 : 429;
				answer = n == 1 ? "{\"error\":\"rate_limited\",\"message\":\"Too many requests\"}" : n == 2 ? "{\"ok\":true}" : "{\"error\":\"pipe_full\"}";
				refused.addAndGet(status == 429 ? 1 : 0);
			}
			byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
			while (exchange.getRequestBody().read() >= 0) {
				// all of it, or the connection is not used again
			}
			exchange.sendResponseHeaders(status, bytes.length);
			exchange.getResponseBody().write(bytes);
			exchange.close();
		});
		server.start();
		long pause = HttpPipeSocket.limitedPause;
		HttpPipeSocket.limitedPause = 0;
		try {
			HttpPipeSocket socket = new HttpPipeSocket(new LinkServerClient("http://127.0.0.1:" + server.getAddress().getPort() + "/v1", "", null), new byte[32], 0);
			OutputStream out = socket.getOutputStream();
			out.write(1);
			out.flush();
			assertEquals("refused once, then it passed", 1, refused.get());
			out.write(2);
			try {
				out.flush();
				fail("a pipe that carried too much is over");
			} catch (IOException expected) {
				assertEquals("pipe_full", ((ServerException) expected).code());
			}
		} finally {
			HttpPipeSocket.limitedPause = pause;
			server.stop(0);
		}
	}

	/** Without internet the only text of Java is the name of the server: the user is told what to look at */
	@Test(timeout = 60000)
	public void aServerThatCannotBeReachedIsToldInWords() throws Exception {
		int free;
		try (java.net.ServerSocket s = new java.net.ServerSocket(0)) {
			free = s.getLocalPort();
		}
		for (String url : new String[] { "http://no-such-server.invalid/v1", "http://127.0.0.1:" + free + "/v1" }) {
			try {
				new LinkServerClient(url, "", null).info();
				fail("nobody answers at " + url);
			} catch (IOException e) {
				assertEquals(LinkServerClient.UNREACHABLE, e.getMessage());
			}
		}
	}

	@Test
	public void stringsWithAndWithoutEscapesComeBackTheSame() throws Exception {
		java.util.Random random = new java.util.Random(7);
		String letters = "ab\\\"\n/u\u00e8 {}[],:";
		for (int round = 0; round < 2000; round++) {
			StringBuilder json = new StringBuilder("[");
			List<Object> texts = new java.util.ArrayList<Object>();
			for (int n = random.nextInt(6); n >= 0; n--) {
				StringBuilder text = new StringBuilder();
				boolean plain = random.nextBoolean();
				for (int k = random.nextInt(9); k > 0; k--) {
					text.append(letters.charAt(random.nextInt(plain ? 2 : letters.length())));
				}
				texts.add(text.toString());
				json.append(MiniJson.quote(text.toString())).append(n == 0 ? "]" : " ,");
			}
			assertEquals(texts, MiniJson.parse(json.toString()));
		}
		for (String broken : new String[] { "\"", "\"ab", "\"ab\\", "\"ab\\\"", "[\"a\",\"b]" }) {
			try {
				MiniJson.parse(broken);
			} catch (IOException expected) {
				continue; // as it must be
			}
			fail(broken);
		}
	}

	@Test(timeout = 120000)
	public void infoAndKeyFormat() throws Exception {
		LinkServerClient client = new LinkServerClient(startServer("s", "'pipe_wait_max' => 0"), "", null);
		LinkServerClient.Info info = client.info();
		assertEquals("SCPT Link Server", info.name);
		assertTrue("the server must have OpenSSL for signatures", info.signatures);
		assertFalse(info.codeRequired);
		assertEquals(0, info.pipeWaitMax);
		assertTrue(Math.abs(info.serverTimeSeconds - System.currentTimeMillis() / 1000) < 5);
		// the key goes out as a 91 byte SubjectPublicKeyInfo and the handle is derived from it
		ServerIdentity me = ServerIdentity.generate();
		assertEquals(91, java.util.Base64.getDecoder().decode(me.publicKey()).length);
		assertEquals(32, me.handle().length());
		ServerIdentity back = ServerIdentity.fromBytes(me.toBytes());
		assertEquals(me.handle(), back.handle());
		assertEquals(me.publicKey(), back.publicKey());
	}

	@Test(timeout = 120000)
	public void directoryNamesAddressesAndTheAllowList() throws Exception {
		LinkServerClient client = new LinkServerClient(startServer("s", "'pipe_wait_max' => 0"), "", null);
		ServerIdentity alice = ServerIdentity.generate(), bob = ServerIdentity.generate(), carol = ServerIdentity.generate();
		byte[] shared = new byte[32];
		java.util.Arrays.fill(shared, (byte) 7);
		String sealed = ServerAddress.seal(shared, alice.handle(), bob.handle(), "127.0.0.1:47650");
		LinkServerClient.Presence p = client.presence(alice, "alice", "Alice \u00c8 \ud83d\ude00", "ScreepT test", Collections.singletonList(bob.handle()),
				Collections.singletonMap(bob.handle(), sealed));
		assertTrue(p.created);
		assertEquals("127.0.0.1", p.seenAddress);
		client.presence(bob, "", "Bob", "ScreepT test", Collections.<String>emptyList(), Collections.<String, String>emptyMap());
		client.presence(carol, "", "", "ScreepT test", Collections.<String>emptyList(), Collections.<String, String>emptyMap());

		LinkServerClient.Found seenByBob = client.lookup(bob, "alice");
		assertTrue(seenByBob.found);
		assertEquals(alice.handle(), seenByBob.handle);
		assertEquals("Alice \u00c8 \ud83d\ude00", seenByBob.name);
		assertEquals("the server holds a blob, never the address", sealed, seenByBob.sealed);
		assertEquals("127.0.0.1:47650", ServerAddress.open(shared, alice.handle(), bob.handle(), seenByBob.sealed));
		assertNull("another pair of handles cannot open it", ServerAddress.open(shared, alice.handle(), carol.handle(), seenByBob.sealed));
		assertNull("another key cannot open it", ServerAddress.open(new byte[32], alice.handle(), bob.handle(), seenByBob.sealed));
		assertTrue(seenByBob.online);
		LinkServerClient.Found seenByCarol = client.lookup(carol, alice.handle());
		assertTrue(seenByCarol.found);
		assertNull("Carol gets no sealed address", seenByCarol.sealed);
		assertFalse("Carol is not allowed to learn that Alice is online", seenByCarol.online);
		assertFalse(client.lookup(alice, "nobodyhere").found);
		assertNull("Bob published no address", client.lookup(alice, bob.handle()).sealed);

		try {
			client.presence(carol, "alice", "", "ScreepT test", Collections.<String>emptyList(), Collections.<String, String>emptyMap());
			fail("the name belongs to Alice");
		} catch (ServerException e) {
			assertEquals("username_taken", e.code());
			assertEquals(409, e.status());
		}
		try {
			client.presence(carol, "Not Valid", "", "ScreepT test", Collections.<String>emptyList(), Collections.<String, String>emptyMap());
			fail("bad name");
		} catch (ServerException e) {
			assertEquals("bad_username", e.code());
		}
		client.forget(alice);
		assertFalse(client.lookup(bob, "alice").found);
	}

	@Test(timeout = 120000)
	public void lettersWaitUntilTheyAreRead() throws Exception {
		LinkServerClient client = new LinkServerClient(startServer("s", "'pipe_wait_max' => 0"), "", null);
		ServerIdentity alice = ServerIdentity.generate();
		byte[] box = random32();
		String name = LinkServerClient.hex(box);
		String drop = LinkServerClient.dropOf(box);
		try {
			client.letterPut(alice, drop, "sealed one".getBytes(StandardCharsets.UTF_8));
			fail("the server does not know who writes");
		} catch (ServerException e) {
			assertEquals(403, e.status());
		}
		client.presence(alice, "", "", "ScreepT test", Collections.<String>emptyList(), Collections.<String, String>emptyMap());
		assertEquals(0, client.news(Collections.<String>emptyList(), Arrays.asList(drop)).mail.size());
		client.letterPut(alice, drop, "sealed one".getBytes(StandardCharsets.UTF_8));
		client.letterPut(alice, drop, "sealed two".getBytes(StandardCharsets.UTF_8));
		assertEquals("the small question tells it", Arrays.asList(1), client.news(Collections.<String>emptyList(), Arrays.asList(LinkServerClient.dropOf(random32()), drop)).mail);
		List<LinkServerClient.LetterItem> items = client.letters(Arrays.asList(name + ":0")).items;
		assertEquals(2, items.size());
		assertEquals("sealed one", new String(items.get(0).blob, StandardCharsets.UTF_8));
		assertEquals("the drop id is no key to the box", 0, client.letters(Arrays.asList(drop + ":0")).items.size());
		assertEquals("what was read goes away", 1, client.letters(Arrays.asList(name + ":" + items.get(0).id)).items.size());
		assertEquals(0, client.letters(Arrays.asList(name + ":" + items.get(1).id)).items.size());
	}

	@Test(timeout = 120000)
	public void accessCodeIsRequiredWhenSet() throws Exception {
		String base = startServer("locked", "'access_code' => 'sesame', 'pipe_wait_max' => 0");
		assertTrue(new LinkServerClient(base, "", null).info().codeRequired);
		try {
			new LinkServerClient(base, "wrong", null).letters(Collections.<String>emptyList());
			fail("wrong code");
		} catch (ServerException e) {
			assertEquals(401, e.status());
			assertEquals("access_code", e.code());
		}
		assertEquals(0, new LinkServerClient(base, "sesame", null).letters(Collections.<String>emptyList()).items.size());
	}

	@Test(timeout = 120000)
	public void pipeCarriesBytesBothWaysInOrderAndSignalsTheEnd() throws Exception {
		final LinkServerClient client = new LinkServerClient(startServer("s", "'pipe_wait_max' => 0"), "", null);
		final byte[] token = random32();
		final HttpPipeSocket a = new HttpPipeSocket(client, token, 0);
		final HttpPipeSocket b = new HttpPipeSocket(client, token, 1);
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			Future<Boolean> meetA = pool.submit(new Callable<Boolean>() {
				@Override
				public Boolean call() throws Exception {
					return a.awaitPeer(30000);
				}
			});
			Future<Boolean> meetB = pool.submit(new Callable<Boolean>() {
				@Override
				public Boolean call() throws Exception {
					return b.awaitPeer(30000);
				}
			});
			assertTrue(meetA.get(40, TimeUnit.SECONDS));
			assertTrue(meetB.get(40, TimeUnit.SECONDS));

			byte[] big = new byte[70000]; // more than one chunk
			RANDOM.nextBytes(big);
			OutputStream out = a.getOutputStream();
			out.write(big);
			out.flush();
			byte[] got = new byte[big.length];
			InputStream in = b.getInputStream();
			int read = 0;
			while (read < got.length) {
				int n = in.read(got, read, got.length - read);
				assertTrue(n > 0);
				read += n;
			}
			assertArrayEquals(big, got);

			b.getOutputStream().write("pong".getBytes(StandardCharsets.UTF_8));
			b.getOutputStream().flush();
			byte[] pong = new byte[4];
			int r = 0;
			while (r < 4) {
				r += a.getInputStream().read(pong, r, 4 - r);
			}
			assertEquals("pong", new String(pong, StandardCharsets.UTF_8));

			a.setSoTimeout(1500);
			try {
				a.getInputStream().read();
				fail("nothing was sent: the read must time out");
			} catch (java.net.SocketTimeoutException expected) {
				// the idle timeout of the session
			}
			a.setSoTimeout(0);
			b.close();
			assertEquals("the other side closed: end of stream", -1, a.getInputStream().read());
			try {
				b.getOutputStream().flush();
				fail("closed");
			} catch (IOException expected) {
				// closed
			}
			a.close();
		} finally {
			pool.shutdownNow();
		}
	}

	@Test(timeout = 180000)
	public void aFullChatSessionRunsThroughTheServerPipe() throws Exception {
		final LinkServerClient client = new LinkServerClient(startServer("s", "'pipe_wait_max' => 0"), "", null);
		final Identity alice = Identity.generate(), bob = Identity.generate();
		final byte[] secret = random32();
		final byte[] token = LinkRelay.token(secret);
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			Future<LinkConnection> inviter = pool.submit(new Callable<LinkConnection>() {
				@Override
				public LinkConnection call() throws Exception {
					SecureLink link = SecureLink.responder(alice, Collections.singletonList(new SecureLink.Candidate(secret, null, "invite")));
					return LinkDialer.meetViaServer(client, token, 1, link);
				}
			});
			Future<LinkConnection> joiner = pool.submit(new Callable<LinkConnection>() {
				@Override
				public LinkConnection call() throws Exception {
					return LinkDialer.meetViaServer(client, token, 0,
							SecureLink.firstContact(bob, secret, SecureLink.fingerprint(SecureLink.staticKey(alice))));
				}
			});
			LinkConnection a = inviter.get(90, TimeUnit.SECONDS), b = joiner.get(90, TimeUnit.SECONDS);
			b.sendText("through the server \ud83d\ude00");
			assertEquals("through the server \ud83d\ude00", new String(a.receive().data, StandardCharsets.UTF_8));
			a.sendText("received");
			assertEquals("received", new String(b.receive().data, StandardCharsets.UTF_8));
			assertArrayEquals(SecureLink.staticKey(bob), a.session().peerStatic());
			a.close();
			assertNull("the other side closed cleanly", b.receive());
			b.close();
		} finally {
			pool.shutdownNow();
		}
	}

	@Test(timeout = 60000)
	public void jsonParserRoundTripsAndRefusesGarbage() throws Exception {
		java.util.Map<String, Object> m = MiniJson.parseObject("{\"a\":1,\"b\":[true,null,\"x\\u00e8\\n\"],\"c\":{\"d\":-2.5}}");
		assertEquals(Long.valueOf(1), m.get("a"));
		assertEquals(Arrays.<Object>asList(Boolean.TRUE, null, "x\u00e8\n"), m.get("b"));
		assertEquals("\"\\u00e8\\ud83d\\ude00\\\"\\\\\"", MiniJson.quote("\u00e8\ud83d\ude00\"\\"));
		assertEquals("\u00e8\ud83d\ude00\"\\", MiniJson.parse(MiniJson.quote("\u00e8\ud83d\ude00\"\\")));
		for (String bad : new String[] { "", "{", "{\"a\"}", "[1,]", "{\"a\":1} x", "\"abc", "tru" }) {
			try {
				MiniJson.parse(bad);
				fail("accepted: " + bad);
			} catch (IOException expected) {
				// refused
			}
		}
		StringBuilder deep = new StringBuilder();
		for (int i = 0; i < 40; i++) {
			deep.append('[');
		}
		try {
			MiniJson.parse(deep.toString());
			fail("too deep");
		} catch (IOException expected) {
			// refused
		}
		assertNotNull(m);
	}

	@Test(timeout = 60000)
	public void urlCheck() {
		assertTrue(LinkServerClient.isValidUrl("https://example.org/wp-json/scpt-link/v1"));
		assertTrue(LinkServerClient.isValidUrl(" http://127.0.0.1:8080/index.php/v1 "));
		assertFalse(LinkServerClient.isValidUrl("ftp://example.org"));
		assertFalse(LinkServerClient.isValidUrl("file:///etc/passwd"));
		assertFalse(LinkServerClient.isValidUrl("example.org"));
		assertFalse(LinkServerClient.isValidUrl(""));
	}
}
