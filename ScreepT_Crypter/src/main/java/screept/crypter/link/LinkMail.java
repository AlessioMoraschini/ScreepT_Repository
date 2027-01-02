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

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import screept.crypter.engine.CryptoException;
import screept.crypter.link.server.HttpPipeSocket;
import screept.crypter.link.server.LinkServerClient;
import screept.crypter.link.server.ServerException;

/**
 * The texts that cannot be handed over now are left at the SCPT Link Server, sealed, and the contact finds them as soon as it looks:
 * nobody has to wait for the other one. Also asks the server, with one small question for all the chats, whether there is something new.
 * Only for the chats that may use the server, and only with contacts whose version knows letters.
 */
final class LinkMail {

	/** A text on a line that says it is up, and not confirmed for this long, is left at the server too: the line may be dead */
	static final int UNCONFIRMED_MILLIS = 5000;
	private static final int LOOK_MILLIS = 500;
	/** Pauses between two questions: while somebody writes or looks, later, and in the background of a phone */
	private static final int BUSY_PAUSE = 1500;
	private static final int CALM_PAUSE = 3000;
	private static final int IDLE_PAUSE = 5000;
	private static final int BACKGROUND_PAUSE = 20000;
	private static final int KNOCK_GAP_MILLIS = 45000;
	/** An older one says nothing about now */
	private static final int KNOCK_GOOD_MILLIS = 120000;
	/** A server that does not know what we ask is asked again after this: it may have been updated */
	private static final int OLD_SERVER_MILLIS = 5 * 60000;
	private static final int MOST_BOXES = 200;
	/** In one answer: they have to fit in a frame */
	private static final int MOST_IDS = 500;

	private final LinkSessionManager manager;
	private final Object fetching = new Object();
	/** The pipes that wait for something to happen */
	final HttpPipeSocket.Bell bell = new HttpPipeSocket.Bell();
	private volatile boolean attentive = true;
	private volatile long activeAt = System.currentTimeMillis();
	private volatile long nextNews;
	private volatile boolean asking;
	private int skipped;
	/** The server does not know letters (before 0.1.5), or cannot tell the news: tried again after this */
	private volatile long noLettersUntil;
	private volatile long noNewsUntil;
	private volatile boolean dirty;
	/** Contact id to when it may be tried again, and to how many times in a row it went wrong */
	private final Map<String, Long> notBefore = new java.util.concurrent.ConcurrentHashMap<String, Long>();
	private final Map<String, Integer> failures = new java.util.concurrent.ConcurrentHashMap<String, Integer>();
	private final Map<String, Long> knocked = new java.util.concurrent.ConcurrentHashMap<String, Long>();
	private final java.util.Set<String> posting = java.util.concurrent.ConcurrentHashMap.newKeySet();

	LinkMail(LinkSessionManager manager) {
		this.manager = manager;
	}

	void start(ScheduledExecutorService scheduler) {
		scheduler.schedule(() -> manager.run(this::fetch), 200, TimeUnit.MILLISECONDS); // the app is still putting itself together
		scheduler.scheduleWithFixedDelay(this::look, LOOK_MILLIS, LOOK_MILLIS, TimeUnit.MILLISECONDS);
	}

	/** False while the app is in the background of a phone: it asks seldom, and at once when it comes back */
	void setAttentive(boolean on) {
		attentive = on;
		if (on) {
			lookNow();
		}
	}

	/** Something happens in the chat: the next questions come quickly */
	void active() {
		activeAt = System.currentTimeMillis();
		nextNews = Math.min(nextNews, activeAt + BUSY_PAUSE);
	}

	/** Takes what waits, without asking first whether there is something. Does not wait. */
	void lookNow() {
		activeAt = System.currentTimeMillis();
		bell.ringAll();
		if (works() && !boxes().isEmpty()) {
			manager.run(() -> {
				manager.checking(true, true);
				boolean worked = false;
				try {
					worked = fetch();
				} finally {
					manager.checking(false, worked);
				}
			});
		}
	}

	/** For a phone that sleeps between two calls of this: the round of this class stands still with the processor */
	void tick() {
		manager.run(this::news);
	}

	boolean works() {
		return manager.serverUsable() && System.currentTimeMillis() >= noLettersUntil;
	}

	private boolean canWrite(LinkContact c) {
		return c.mailOut() != null && c.viaServer() && works();
	}

	// ------------------------------------------------------------------------------------------------ the round

	private void look() {
		try {
			long now = System.currentTimeMillis();
			if (!attentive && now - activeAt > 60000 && ++skipped % 10 != 0) {
				return; // in the background every five seconds is enough
			}
			if (dirty) {
				dirty = false;
				manager.persist();
			}
			if (!manager.serverUsable()) {
				return;
			}
			for (LinkContact c : manager.contacts()) {
				if (hasWork(c, now - UNCONFIRMED_MILLIS) && mayTry(c, now)) {
					postSoon(c);
				}
			}
			if (now >= nextNews && !asking) {
				asking = true;
				manager.run(() -> {
					try {
						news();
					} finally {
						asking = false;
					}
				});
			}
		} catch (RuntimeException e) {
			manager.problem(e.toString()); // the round must go on
		}
	}

	private boolean hasWork(LinkContact c, long before) {
		return (canWrite(c) && c.hasUnposted(before)) || (!c.owed().isEmpty() && (canWrite(c) || manager.takesReceipts(c)));
	}

	private long pause() {
		long calm = System.currentTimeMillis() - activeAt;
		int base = !attentive ? BACKGROUND_PAUSE : calm < 2 * 60000 ? BUSY_PAUSE : calm < 10 * 60000 ? CALM_PAUSE : IDLE_PAUSE;
		return (long) (base * (0.9 + Math.random() * 0.2)); // not all the devices together
	}

	private static final class Box {
		final LinkContact contact;
		final byte[] secret;
		final byte[] name;

		Box(LinkContact contact, byte[] secret) {
			this.contact = contact;
			this.secret = secret;
			this.name = LinkLetter.box(secret);
		}
	}

	private List<Box> boxes() {
		List<Box> all = new ArrayList<Box>();
		for (LinkContact c : manager.contacts()) {
			for (byte[] secret : c.viaServer() ? c.mailIn() : Collections.<byte[]>emptyList()) {
				if (all.size() < MOST_BOXES) {
					all.add(new Box(c, secret));
				}
			}
		}
		return all;
	}

	private void news() {
		long now = System.currentTimeMillis();
		long pause = pause();
		nextNews = now + pause;
		LinkServerClient server = manager.serverClient();
		List<HttpPipeSocket> pipes = bell.resting();
		List<Box> boxes = works() ? boxes() : Collections.<Box>emptyList();
		if (server == null || (pipes.isEmpty() && boxes.isEmpty())) {
			return;
		}
		if (now < noNewsUntil) {
			nextNews = now + Math.max(pause, 30000);
			fetch();
			return;
		}
		List<String> drops = new ArrayList<String>();
		for (Box b : boxes) {
			drops.add(LinkServerClient.dropOf(b.name));
		}
		List<String> asked = new ArrayList<String>();
		for (HttpPipeSocket p : pipes) {
			asked.add(p.place());
		}
		try {
			LinkServerClient.News news = server.news(asked, drops);
			bell.setWorks(true);
			nextNews = System.currentTimeMillis() + Math.max(pause, news.nextMillis);
			for (int i : news.pipes) {
				if (i >= 0 && i < pipes.size()) {
					pipes.get(i).ring();
				}
			}
			if (!news.mail.isEmpty()) {
				fetch();
			}
		} catch (ServerException e) {
			if (e.status() == 404) {
				bell.setWorks(false);
				bell.ringAll();
				noNewsUntil = System.currentTimeMillis() + OLD_SERVER_MILLIS;
			} else {
				manager.serverFailed(e);
				nextNews = System.currentTimeMillis() + ("busy".equals(e.code()) ? 3000 : 30000);
			}
		} catch (IOException e) {
			nextNews = System.currentTimeMillis() + Math.max(pause, 10000); // no network, or a site that is down
		}
	}

	// ----------------------------------------------------------------------------------------------- receiving

	/** Takes all the letters that wait. What was taken is deleted there only after it has been saved here. */
	boolean fetch() {
		if (!works()) {
			return false;
		}
		java.util.Set<LinkContact> arrived = new java.util.HashSet<LinkContact>();
		boolean worked = take(arrived);
		for (LinkContact c : arrived) {
			postSoon(c); // tells who wrote; apart, because a line can keep it waiting
		}
		return worked;
	}

	private boolean take(java.util.Set<LinkContact> arrived) {
		synchronized (fetching) {
			LinkServerClient server = manager.serverClient();
			List<Box> boxes = boxes();
			if (server == null || boxes.isEmpty()) {
				return true;
			}
			long[] read = new long[boxes.size()];
			try {
				for (int turn = 0; turn < 50; turn++) {
					List<String> names = new ArrayList<String>();
					for (int i = 0; i < read.length; i++) {
						names.add(LinkContact.hex(boxes.get(i).name) + ":" + read[i]);
					}
					LinkServerClient.Letters got = server.letters(names);
					if (got.items.isEmpty()) {
						return true;
					}
					if (manager.takesNothing()) {
						return false; // the server keeps them
					}
					Map<LinkContact, List<String>> told = new java.util.HashMap<LinkContact, List<String>>();
					for (LinkServerClient.LetterItem item : got.items) {
						if (item.box < 0 || item.box >= read.length) {
							continue;
						}
						read[item.box] = Math.max(read[item.box], item.id);
						Box box = boxes.get(item.box);
						LinkLetter letter = LinkLetter.open(box.secret, item.blob);
						if (letter != null) {
							box.contact.mailInUsed(box.secret);
							if (!take(box.contact, letter, told, server.now())) {
								return false;
							}
						}
					}
					if (!manager.stored()) { // only then the next turn lets the server delete them
						return false;
					}
					for (Map.Entry<LinkContact, List<String>> e : told.entrySet()) {
						for (String id : e.getValue()) {
							e.getKey().owe(id);
						}
						arrived.add(e.getKey());
					}
					manager.persist();
				}
			} catch (ServerException e) {
				if (e.status() == 404) {
					noLettersUntil = System.currentTimeMillis() + OLD_SERVER_MILLIS;
				} else {
					manager.serverFailed(e);
				}
			} catch (IOException e) {
				// no network: the next round
			}
			return false;
		}
	}

	/** @param told gets the texts that the contact has to be told of, once they are saved. @return false when ScreepT is closing: this letter must stay at the server */
	private boolean take(LinkContact c, LinkLetter letter, Map<LinkContact, List<String>> told, long now) {
		switch (letter.kind) {
		case LinkLetter.TEXTS:
			for (LinkLetter.Note n : letter.notes()) {
				if (!manager.noteArrived(c, n, letter.time)) {
					return false;
				}
				told.computeIfAbsent(c, k -> new ArrayList<String>()).add(n.id);
			}
			activeAt = System.currentTimeMillis();
			break;
		case LinkLetter.RECEIVED:
			manager.confirmed(c, LinkLetter.idsOf(letter.content));
			break;
		case LinkLetter.KNOCK:
			if (Math.abs(now - letter.time) < KNOCK_GOOD_MILLIS) {
				manager.knockedBy(c);
			}
			break;
		case LinkLetter.FRAME:
			manager.frameArrived(c, letter.content);
			break;
		case LinkLetter.GROUPS:
			manager.groups().toldBy(c, letter.content);
			break;
		default:
			break; // from a newer version
		}
		return true;
	}

	/** Tells who wrote that the texts are here: on the line when there is one, else with a letter */
	private void confirm(LinkContact c) throws IOException, CryptoException {
		List<String> all = c.owed();
		for (int from = 0; from < all.size(); from += MOST_IDS) {
			List<String> ids = all.subList(from, Math.min(all.size(), from + MOST_IDS));
			byte[] content = LinkLetter.ids(ids);
			if (!manager.sendReceived(c, content)) {
				if (!canWrite(c)) {
					return;
				}
				put(c, LinkLetter.RECEIVED, content);
			}
			c.paid(ids);
			manager.persist();
		}
	}

	void changed() {
		dirty = true;
	}

	// ------------------------------------------------------------------------------------------------- sending

	private boolean mayTry(LinkContact c, long now) {
		Long after = notBefore.get(c.id());
		return after == null || now >= after || after - now > 10 * 60000; // the clock was moved
	}

	/** Tells the contact what arrived, and leaves the texts that are not there yet. Does not wait. */
	void postSoon(final LinkContact c) {
		if ((canWrite(c) || manager.takesReceipts(c)) && posting.add(c.id())) {
			manager.run(() -> {
				try {
					post(c, UNCONFIRMED_MILLIS);
				} finally {
					posting.remove(c.id());
				}
			});
		}
	}

	/** The app closes: what is only here is left now, or it would wait until somebody opens it again. Takes at most {@code millis}. */
	void leaveAll(long millis) {
		List<java.util.concurrent.Future<?>> all = new ArrayList<java.util.concurrent.Future<?>>();
		for (LinkContact c : manager.contacts()) {
			if (hasWork(c, Long.MAX_VALUE)) {
				java.util.concurrent.Future<?> f = manager.submit(() -> post(c, -1));
				if (f != null) {
					all.add(f);
				}
			}
		}
		wait(all, millis); // what does not make it stays in the saved queue
	}

	/** Waits for all of them, at most {@code millis} altogether */
	static void wait(List<java.util.concurrent.Future<?>> all, long millis) {
		long end = System.currentTimeMillis() + millis;
		for (java.util.concurrent.Future<?> f : all) {
			try {
				f.get(Math.max(1, end - System.currentTimeMillis()), TimeUnit.MILLISECONDS);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				return;
			} catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
				// the time is over, or it went wrong: the next one
			}
		}
	}

	/** @param unconfirmed how long a text must have been on a line without an answer to be left too */
	private void post(LinkContact c, long unconfirmed) {
		alone(c, () -> postNow(c, unconfirmed));
	}

	/** Does something while nothing of this contact is being left at the server. Can wait for the network. */
	void alone(LinkContact c, Runnable work) {
		synchronized (c.owed) { // one at a time for each contact
			while (c.posting) {
				try {
					c.owed.wait(1000);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					return;
				}
			}
			c.posting = true;
		}
		try {
			work.run();
		} finally {
			synchronized (c.owed) {
				c.posting = false;
				c.owed.notifyAll();
			}
		}
	}

	private void postNow(LinkContact c, long unconfirmed) {
		try {
			confirm(c);
			while (canWrite(c)) {
				List<LinkContact.Sent> some = c.unposted(System.currentTimeMillis() - unconfirmed, LinkLetter.MAX_BYTES);
				if (some.isEmpty()) {
					break;
				}
				List<LinkLetter.Note> notes = new ArrayList<LinkLetter.Note>();
				int size = 0;
				for (LinkContact.Sent s : some) {
					for (LinkLetter.Note n : s.notes()) {
						int bytes = 4 + n.toBytes().length;
						if (!notes.isEmpty() && size + bytes > LinkLetter.MAX_BYTES) { // a long text takes more than one
							put(c, LinkLetter.TEXTS, LinkLetter.texts(notes));
							notes.clear();
							size = 0;
						}
						notes.add(n);
						size += bytes;
					}
				}
				put(c, LinkLetter.TEXTS, LinkLetter.texts(notes));
				c.posted(some);
				manager.persist();
				manager.changed(c);
			}
			failures.remove(c.id());
			c.setMailTrouble("");
		} catch (ServerException e) {
			if (e.status() == 404) {
				noLettersUntil = System.currentTimeMillis() + OLD_SERVER_MILLIS;
			} else if (e.status() == 403) {
				manager.tellServer(); // it does not know us yet
				later(c, 3000);
			} else {
				if (e.status() == 507 || e.status() == 429) {
					c.setMailTrouble(e.code());
					manager.changed(c);
				} else {
					manager.serverFailed(e);
				}
				later(c, "busy".equals(e.code()) ? 3000 : e.status() == 429 ? 20000 : 60000);
			}
		} catch (IOException e) {
			Integer n = failures.merge(c.id(), 1, Integer::sum);
			later(c, Math.min(60000, 2000 << Math.min(5, n)));
		} catch (CryptoException e) {
			later(c, 60000);
		}
	}

	private void later(LinkContact c, long millis) {
		notBefore.put(c.id(), System.currentTimeMillis() + millis);
	}

	/** The network is back, or somebody looks: what waited for its turn is tried at once */
	void hurry() {
		notBefore.clear();
		noLettersUntil = 0;
		noNewsUntil = 0;
	}

	private void put(LinkContact c, int kind, byte[] content) throws IOException, CryptoException {
		put(manager.serverClient(), c, kind, content);
	}

	void put(LinkServerClient server, LinkContact c, int kind, byte[] content) throws IOException, CryptoException {
		byte[] secret = c.mailOut();
		if (server == null || secret == null) {
			throw new IOException("No server");
		}
		server.letterPut(manager.serverIdentity(), LinkServerClient.dropOf(LinkLetter.box(secret)), LinkLetter.seal(secret, kind, server.now(), content));
	}

	/** Leaves something small that is not a text, now or as soon as the server takes it. Does not wait. @return false when it cannot be */
	boolean leave(final LinkContact c, final int kind, final byte[] content) {
		if (!canWrite(c)) {
			return false;
		}
		manager.run(() -> leave(c, kind, content, 0));
		return true;
	}

	private void leave(LinkContact c, int kind, byte[] content, int tries) {
		try {
			put(c, kind, content);
		} catch (ServerException e) {
			if (e.status() == 403) {
				manager.tellServer();
			}
			if (e.status() != 404 && e.status() != 507) {
				leaveLater(c, kind, content, tries);
			}
		} catch (IOException e) {
			leaveLater(c, kind, content, tries);
		} catch (CryptoException e) {
			// it does not fit: never, for what we leave this way
		}
	}

	private void leaveLater(LinkContact c, int kind, byte[] content, int tries) {
		if (tries < 6) {
			try {
				manager.scheduler().schedule(() -> manager.run(() -> leave(c, kind, content, tries + 1)), 3L << tries, TimeUnit.SECONDS);
			} catch (java.util.concurrent.RejectedExecutionException e) {
				// closing
			}
		}
	}

	/** The line ended: the next one may be asked for at once */
	void lineEnded(LinkContact c) {
		knocked.remove(c.id());
	}

	/** The contact is at the server and we are not connected: it learns at once that we are here, instead of at its next update */
	void knock(LinkContact c) {
		long now = System.currentTimeMillis();
		Long last = knocked.get(c.id());
		if (!canWrite(c) || (last != null && Math.abs(now - last) < KNOCK_GAP_MILLIS)) {
			return;
		}
		knocked.put(c.id(), now);
		try {
			put(c, LinkLetter.KNOCK, new byte[0]);
		} catch (IOException | CryptoException e) {
			// the slower way works too: see dropDeadLines
		}
	}
}
