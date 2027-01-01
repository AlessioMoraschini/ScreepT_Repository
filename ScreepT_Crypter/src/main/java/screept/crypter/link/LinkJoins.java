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
import java.util.List;

import screept.crypter.engine.CryptoException;
import screept.crypter.group.GroupInvite;
import screept.crypter.link.server.LinkServerClient;

/**
 * The invites whose maker was not there: tried again until they expire, seldom. At the server one short question says whether the other
 * side is there, and only then the two really meet. In the background (see {@link LinkSessionManager#setAttentive}) the pause is long, and
 * nothing here ever wakes a phone up: it only uses the moments when it is awake anyway.
 */
final class LinkJoins {

	/** Pauses between two tries: in the first minutes, in the first hour, later; and while nobody looks at the app */
	static volatile int firstPause = 20000;
	static volatile int hourPause = 60000;
	static volatile int laterPause = 180000;
	static volatile int awayPause = 300000;
	/** Opening the app tries at once, but not if it has just been done */
	static volatile int leastPause = 15000;
	private static final int MAX = 20;

	private final LinkSessionManager manager;
	private final List<LinkWaitingJoin> all;
	private volatile boolean attentive = true;

	/** @param all the saved list; whoever holds it guards it with itself */
	LinkJoins(LinkSessionManager manager, List<LinkWaitingJoin> all) {
		this.manager = manager;
		this.all = all;
	}

	static LinkWaitingJoin parse(String pasted, String myName, boolean wantHistory, boolean useServer, String note, long since) throws CryptoException {
		String text = pasted.trim();
		String link = text;
		String group = "";
		if (text.startsWith(GroupInvite.PREFIX)) {
			GroupInvite g = GroupInvite.parse(text);
			link = g.linkInvite();
			group = g.name().isEmpty() ? "?" : g.name();
		}
		return new LinkWaitingJoin(text, LinkInvite.parse(link), group, myName == null ? "" : myName, wantHistory, useServer, note == null ? "" : note, since);
	}

	/** The reason may pass by itself: nobody there, no network, a server that does not answer */
	static boolean canWait(Throwable failure) {
		Throwable t = failure instanceof LinkTrouble.JoinException || failure == null ? failure : failure.getCause();
		if (!(t instanceof LinkTrouble.JoinException) || LinkSessionManager.isCodeNeeded(t)) {
			return false;
		}
		LinkTrouble why = ((LinkTrouble.JoinException) t).trouble();
		if (why == null) {
			return t.getCause() != null; // without one there was no way to try
		}
		// an address of another network: waiting is of no use, something else has to be done
		return why != LinkTrouble.NOT_RECOGNIZED && why != LinkTrouble.OTHER_SERVER && why != LinkTrouble.OTHER_NETWORK;
	}

	LinkWaitingJoin add(LinkWaitingJoin join) throws IOException {
		synchronized (all) {
			for (LinkWaitingJoin j : all) {
				if (j.id().equals(join.id())) {
					return j;
				}
			}
			if (all.size() >= MAX) {
				throw new IOException("Too many invites are waiting");
			}
			join.lastTry = System.currentTimeMillis();
			join.nextTry = join.lastTry + pause(join);
			all.add(join);
		}
		manager.persist();
		return join;
	}

	boolean remove(LinkWaitingJoin join) {
		boolean was;
		synchronized (all) {
			was = all.remove(join);
		}
		if (was) {
			manager.persist();
		}
		return was;
	}

	/** The same invite was used by hand: there is nothing to wait for any more */
	void used(LinkInvite invite, boolean group) {
		for (LinkWaitingJoin j : list()) {
			if (j.isGroup() == group && j.id().equals(LinkContact.hex(invite.secret()))) {
				remove(j);
			}
		}
	}

	List<LinkWaitingJoin> list() {
		synchronized (all) {
			return new ArrayList<LinkWaitingJoin>(all);
		}
	}

	void setAttentive(boolean on) {
		attentive = on;
		if (on) {
			hurry();
		}
	}

	/** Somebody looks at the app, or the network came back: now, unless it has just been tried */
	void hurry() {
		synchronized (all) {
			for (LinkWaitingJoin j : all) {
				j.nextTry = Math.min(j.nextTry, j.lastTry + leastPause);
			}
		}
		round();
	}

	/** Every few seconds, and whenever a phone is awake for a moment. Never waits. */
	void round() {
		long now = System.currentTimeMillis();
		for (final LinkWaitingJoin j : list()) {
			if (j.isExpired()) {
				if (remove(j)) {
					manager.joinEnded(j, null, new CryptoException("The invite has expired"));
				}
				continue;
			}
			synchronized (all) {
				boolean clockMoved = j.nextTry - now > Math.max(laterPause, awayPause) * 2L;
				if (j.trying || (now < j.nextTry && !clockMoved)) {
					continue;
				}
				j.trying = true;
				j.lastTry = now;
			}
			manager.run(() -> attempt(j));
		}
	}

	private void attempt(LinkWaitingJoin j) {
		boolean meeting = false;
		try {
			if (!isWorthIt(j)) {
				return;
			}
			meeting = true;
			manager.meetings.incrementAndGet();
			LinkContact contact = null;
			boolean knew = manager.hasContact(j.contactId());
			String group = null;
			if (j.isGroup()) {
				group = manager.groups().join(j.text, j.myName, j.wantHistory, j.useServer).groupIdHex;
			} else {
				contact = manager.acceptInvite(j.text, j.useServer);
			}
			remove(j);
			if (j.cancelled) { // given up while the two were meeting
				if (group != null) {
					manager.groups().remove(group);
				}
				if (!knew) {
					manager.remove(j.contactId());
				}
				return;
			}
			manager.joinEnded(j, contact, null);
		} catch (IOException | CryptoException | RuntimeException e) {
			// more patient than the first time: the settings may change back, and the phone may come home
			Throwable why = e instanceof LinkTrouble.JoinException ? e : e.getCause();
			boolean refused = why instanceof LinkTrouble.JoinException && ((LinkTrouble.JoinException) why).trouble() == LinkTrouble.NOT_RECOGNIZED;
			// who hangs up at an address may be anybody: another home has the same one. At the server only who has the invite finds us
			boolean passing = LinkSessionManager.isCodeNeeded(e)
					|| (why instanceof LinkTrouble.JoinException && !(refused && j.useServer && j.invite.server() != null));
			if (!passing && !j.isExpired() && !manager.isClosed() && remove(j)) {
				manager.joinEnded(j, null, e);
			}
		} finally {
			if (meeting) {
				manager.meetings.decrementAndGet();
			}
			synchronized (all) {
				j.trying = false;
				j.nextTry = System.currentTimeMillis() + pause(j);
			}
		}
	}

	/** One short question instead of a real try, when the invite goes through the server */
	private boolean isWorthIt(LinkWaitingJoin j) {
		if (!list().contains(j)) {
			return false; // the user gave up
		}
		if (!j.useServer || j.invite.server() == null) {
			return true;
		}
		LinkServerClient server = manager.serverClient();
		if (server == null || !manager.serverUsable() || !manager.serverUrl().equals(j.invite.server())) {
			return answers(j.invite);
		}
		try {
			if (server.pipePoll(j.invite.relayToken(), 0, 0, 0).peerPresent) {
				return true;
			}
		} catch (IOException e) {
			// the server does not answer, they may
		}
		return answers(j.invite);
	}

	/** Somebody listens at one of the addresses of the invite: they can meet without the server */
	private boolean answers(LinkInvite invite) {
		for (String hint : invite.hints()) {
			Object[] hp = LinkInvite.isServerHint(hint) ? null : LinkNet.splitAddress(hint);
			if (hp != null && !LinkTrouble.isElsewhere((String) hp[0]) && manager.answers((String) hp[0], (Integer) hp[1])) {
				return true;
			}
		}
		return false;
	}

	private long pause(LinkWaitingJoin j) {
		long waited = Math.abs(System.currentTimeMillis() - j.since);
		int base = !attentive ? awayPause : waited < 5 * 60000 ? firstPause : waited < 3600000 ? hourPause : laterPause;
		return (long) (base * (0.85 + Math.random() * 0.3)); // not all the devices together
	}
}
