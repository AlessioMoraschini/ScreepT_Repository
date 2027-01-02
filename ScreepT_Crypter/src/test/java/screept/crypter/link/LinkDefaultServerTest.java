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

import java.io.File;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.sun.net.httpserver.HttpServer;

import screept.crypter.engine.Identity;
import screept.crypter.engine.SecureLink;
import screept.crypter.link.server.LinkServerClient;

/** The server of the website was switched off: who had it goes to the new default one, any other choice stays. */
public class LinkDefaultServerTest {

	private static final String OTHER = "https://example.org/v1";

	@Rule
	public final TemporaryFolder dir = new TemporaryFolder();

	private LinkStore.State reopened(String url, boolean off) throws Exception {
		Identity me = Identity.generate();
		LinkStore store = new LinkStore(new File(dir.getRoot(), "chat.state"), me);
		LinkStore.State state = new LinkStore.State();
		state.serverUrl = url;
		state.serverOff = off;
		state.serverCode = "code";
		state.serverFast = "/fast.php";
		state.serverUsername = "Alice";
		LinkContact friend = new LinkContact("Bob", new byte[SecureLink.staticKey(me).length], null);
		LinkContact.Sent text = new LinkContact.Sent("hello");
		text.postedAt = 2000;
		friend.queue.add(text);
		state.contacts.add(friend);
		store.save(state);
		return store.load();
	}

	@Test
	public void theOldDefaultBecomesTheNewOneAndWhatWasLeftThereIsLeftAgain() throws Exception {
		LinkStore.State now = reopened(LinkServerClient.OLD_DEFAULT_URL, false);
		assertEquals("https://chat.am-design-development.com/v1", now.serverUrl);
		assertEquals("", now.serverFast);
		assertEquals("the code was of the other server", "", now.serverCode);
		assertEquals("Alice", now.serverUsername);
		assertTrue(now.contacts.get(0).postedTexts().isEmpty());
		assertEquals(1, now.contacts.get(0).queuedTexts().size());
	}

	@Test
	public void anyOtherChoiceStays() throws Exception {
		LinkStore.State now = reopened(OTHER, false);
		assertEquals(OTHER, now.serverUrl);
		assertEquals("code", now.serverCode);
		assertEquals("/fast.php", now.serverFast);
		assertEquals(1, now.contacts.get(0).postedTexts().size());
		assertEquals("", reopened("", false).serverUrl);
		assertTrue("who wants no server goes on without", reopened(LinkServerClient.OLD_DEFAULT_URL, true).serverOff);
		assertFalse(now.serverOff);
	}

	/** A server that says yes to everything, on 127.0.0.1 */
	private static HttpServer server(List<String> asked) throws Exception {
		HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
		server.createContext("/", x -> {
			while (x.getRequestBody().read() >= 0) {
				// all of it
			}
			asked.add(x.getRequestURI().getPath());
			byte[] yes = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
			x.sendResponseHeaders(200, yes.length);
			x.getResponseBody().write(yes);
			x.close();
		});
		server.start();
		return server;
	}

	private static String url(HttpServer server) {
		return "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
	}

	@Test(timeout = 60000)
	public void onlyAServerThatKnewUsIsAskedToForgetUs() throws Exception {
		List<String> first = new CopyOnWriteArrayList<String>();
		List<String> second = new CopyOnWriteArrayList<String>();
		HttpServer one = server(first);
		HttpServer two = server(second);
		LinkTestPeer a = new LinkTestPeer("a");
		try {
			a.manager.setServerAllowed(false);
			a.manager.saveServerSettings(url(one), "", "", false);
			a.manager.serverHandle(); // the key for the servers is there, as after an invite
			a.manager.setServerAllowed(true);
			a.manager.saveServerSettings(url(two), "", "alice", false);
			a.manager.serverCheck();
			LinkTestPeer.await("the second knows us", 10, () -> second.contains("/v1/presence"));
			a.restart(); // what was told is remembered
			a.manager.setServerAllowed(false);
			LinkTestPeer.await("and forgets us", 10, () -> second.contains("/v1/forget"));
			assertEquals("never used, never asked", "[]", first.toString());
		} finally {
			a.dispose();
			one.stop(0);
			two.stop(0);
		}
	}
}
