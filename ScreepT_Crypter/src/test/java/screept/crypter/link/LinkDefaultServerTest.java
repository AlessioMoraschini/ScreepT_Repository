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

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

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
}
