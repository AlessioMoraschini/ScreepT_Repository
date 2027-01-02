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

import static org.junit.Assert.fail;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import screept.crypter.engine.Identity;
import screept.crypter.group.GroupNode;

/** One person of a chat test: own folder, own identity, own port; can close ScreepT and open it again. */
final class LinkTestPeer implements LinkSessionManager.Events {

	static final String LOCAL = "127.0.0.1";

	static {
		test.util.gui.NoRealServer.install(); // also when Maven does not run the tests
	}

	final String name;
	final File dir;
	final Identity id = Identity.generate();
	final BlockingQueue<String> texts = new LinkedBlockingQueue<String>();
	final BlockingQueue<LinkGroups.JoinOffer> offers = new LinkedBlockingQueue<LinkGroups.JoinOffer>();
	final List<String> problems = new CopyOnWriteArrayList<String>();
	final List<String> requests = new CopyOnWriteArrayList<String>();
	final List<String> notices = new CopyOnWriteArrayList<String>();
	final List<String> moves = new CopyOnWriteArrayList<String>();
	volatile LinkSessionManager manager;
	volatile Answer answer = Answer.YES;
	/** What arrives cannot be written on the disk */
	volatile boolean diskFull;
	volatile Runnable duringSave;
	final java.util.concurrent.atomic.AtomicInteger saves = new java.util.concurrent.atomic.AtomicInteger();
	/** Done while a text is being handed over, before it is taken */
	volatile Runnable beforeText;
	/** The request that waits, when the answer is LATER */
	volatile LinkSessionManager.ContactRequest asked;

	/** Done at once, in the thread of the connection, the next time a contact is online */
	volatile java.util.function.Consumer<LinkContact> whenOnline;

	enum Answer {
		YES, LATER
	}

	LinkTestPeer(String name) throws Exception {
		this.name = name;
		this.dir = Files.createTempDirectory("linkpeer-" + name).toFile();
		open();
		manager.saveServerSettings("", "", "", false); // the default one is the real server
	}

	void open() throws Exception {
		open(0);
	}

	/** @param port the one it had, as a PC that did not change address; 0 = another one */
	void open(int port) throws Exception {
		manager = new LinkSessionManager(id, new File(dir, "link_chat.state"), LOCAL, port, this);
	}

	void close() {
		manager.close();
	}

	/** Closes and opens again: another port, so whoever has the old address cannot reach us (as when an IP changes) */
	void restart() throws Exception {
		close();
		open();
	}

	void dispose() {
		close();
		File[] files = dir.listFiles();
		for (File f : files == null ? new File[0] : files) {
			f.delete();
		}
		dir.delete();
	}

	LinkGroups groups() {
		return manager.groups();
	}

	/** The contact that is {@code other}, or null */
	LinkContact contact(LinkTestPeer other) {
		String wanted = other.manager.myFingerprintHex();
		for (LinkContact c : manager.contacts()) {
			if (c.id().equals(wanted)) {
				return c;
			}
		}
		return null;
	}

	boolean online(LinkTestPeer other) {
		LinkContact c = contact(other);
		return c != null && c.state() == LinkContact.State.ONLINE;
	}

	String invite() {
		return manager.createInvite(false, Arrays.asList(LOCAL + ":" + manager.listenPort()), 10).toText();
	}

	String groupInvite(String groupId) throws Exception {
		return groups().invite(groupId, false, Arrays.asList(LOCAL + ":" + manager.listenPort()), 10).toText();
	}

	/** {@code other} uses an invite of ours */
	void connect(LinkTestPeer other) throws Exception {
		other.manager.acceptInvite(invite());
		await(name + " and " + other.name + " online", () -> online(other) && other.online(this));
		await("keys", () -> other.contact(this).latestKeyCopy() != null);
	}

	/** {@code other} joins a group of ours and we accept */
	void letIn(LinkTestPeer other, String groupId, boolean wantHistory) throws Exception {
		offers.clear();
		other.groups().join(groupInvite(groupId), other.name, wantHistory);
		LinkGroups.JoinOffer offer = offers.poll(20, TimeUnit.SECONDS);
		if (offer == null) {
			fail(name + " never got the request of " + other.name);
		}
		groups().acceptJoin(offer);
	}

	boolean member(String groupId) {
		return Boolean.TRUE.equals(groups().with(groupId, n -> n.isMember()));
	}

	int members(String groupId) {
		Integer n = groups().with(groupId, g -> g.memberNames().size());
		return n == null ? -1 : n;
	}

	String read(String groupId) {
		return groups().with(groupId, n -> {
			StringBuilder sb = new StringBuilder();
			for (GroupNode.Line l : n.messages()) {
				sb.append(l.author).append(':').append(l.text == null ? "?" : l.text).append('|');
			}
			return sb.toString();
		});
	}

	@Override
	public void contactRequest(LinkSessionManager.ContactRequest request) {
		requests.add(request.safetyNumber());
		if (answer == Answer.YES) {
			request.accept("Friend");
		} else {
			asked = request;
		}
	}

	@Override
	public void stateChanged(LinkContact contact) {
		java.util.function.Consumer<LinkContact> work = whenOnline;
		if (work != null && contact.state() == LinkContact.State.ONLINE) {
			whenOnline = null;
			work.accept(contact);
		}
	}

	@Override
	public void notice(LinkContact contact, String code) {
		notices.add(code);
	}

	@Override
	public void ownAddressChanged(String before, String now, boolean publicOne) {
		moves.add(before + ">" + now + " " + publicOne);
	}

	@Override
	public void messagesStored() {
		saves.incrementAndGet();
		Runnable during = duringSave;
		if (during != null) {
			during.run();
		}
		if (diskFull) {
			throw new IllegalStateException("disk full");
		}
	}

	@Override
	public void messageReceived(LinkContact contact, String text, long timeMillis) {
		Runnable before = beforeText;
		if (before != null) {
			before.run();
		}
		texts.add(text);
	}

	@Override
	public void groupJoinOffer(LinkGroups.JoinOffer offer) {
		offers.add(offer);
	}

	@Override
	public void problem(String message) {
		problems.add(message);
	}

	static void await(String what, Callable<Boolean> condition) throws Exception {
		await(what, 45, condition);
	}

	static void await(String what, int seconds, Callable<Boolean> condition) throws Exception {
		long end = System.currentTimeMillis() + seconds * 1000L;
		while (System.currentTimeMillis() < end) {
			if (Boolean.TRUE.equals(condition.call())) {
				return;
			}
			Thread.sleep(50);
		}
		fail("Timed out waiting for " + what);
	}
}
