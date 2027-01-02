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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.net.Proxy;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.Identity;
import screept.crypter.engine.SecureLink;
import screept.crypter.group.GroupFarewell;
import screept.crypter.group.GroupInvite;
import screept.crypter.group.GroupNode;
import screept.crypter.group.GroupSync;
import screept.crypter.group.GroupTarget;
import screept.crypter.group.JoinRequest;
import screept.crypter.group.relay.GroupRelayClient;

/**
 * The group chats of this installation: where they are kept (sealed with the same key as the contacts), how news travel between
 * members over the SCPT-Link sessions that already exist, and how they reach a relay. A member that is not online is reached through
 * the others or the relay: each node that learns something new tells the members it is connected to.
 * All access to a {@link GroupNode} goes through this class (it is not thread safe).
 */
public final class LinkGroups {

	private static final int MAGIC_1 = 0x53474731; // SGG1: until 0.9.123
	private static final int MAGIC = 0x53474732; // SGG2: what was read, and the groups left that the others do not know about yet
	private static final int CONFIRM_SECONDS = 3;
	private static final int LISTED_TRIES = 10;
	private static final int RELAY_SECONDS = 60;

	/** A request to join that a member must decide on */
	public static final class JoinOffer {
		public final String groupIdHex;
		public final String groupName;
		public final JoinRequest request;
		/** The contact it arrived from on a live link, or null when it was imported from text */
		public final LinkContact via;
		/** True when the identity in the request is the one that authenticated the link; false for text (compare the safety code!) */
		public final boolean authenticated;

		JoinOffer(String groupIdHex, String groupName, JoinRequest request, LinkContact via, boolean authenticated) {
			this.groupIdHex = groupIdHex;
			this.groupName = groupName;
			this.request = request;
			this.via = via;
			this.authenticated = authenticated;
		}

		/** The same request arrives again at every connection until it is answered: one line for the user */
		String key() {
			return groupIdHex + "/" + hex(request.digest());
		}
	}

	/** What the newcomer keeps: the request to send (text) and its code to read out to the member */
	public static final class JoinTicket {
		public final String groupIdHex;
		public final String requestText;
		public final String safetyCode;

		JoinTicket(String groupIdHex, String requestText, String safetyCode) {
			this.groupIdHex = groupIdHex;
			this.requestText = requestText;
			this.safetyCode = safetyCode;
		}
	}

	private static final class Entry {
		GroupNode node;
		String title = "";
		/** Contact id of the member that invited us, while we are not in yet */
		String via = "";
		boolean wantHistory;
		String relayHint = "";
		/** Messages of the others already seen by the user; -1 = all of them (a file from before this was kept) */
		int read;
	}

	private static final class LineFell extends IOException {
		private static final long serialVersionUID = 1L;

		LineFell(IOException why) {
			super(why.getMessage(), why);
		}
	}

	private static final class Peer {
		final LinkContact contact;
		/** The session it belongs to: a session that ends late must not take away the one that replaced it */
		final Object session;
		final GroupSync sync;

		Peer(LinkContact contact, Object session, GroupSync sync) {
			this.contact = contact;
			this.session = session;
			this.sync = sync;
		}
	}

	private final Identity me;
	private final byte[] myStatic;
	private final byte[] key;
	private final File file;
	private final LinkSessionManager manager;
	private final LinkSessionManager.Events events;
	private final Map<String, Entry> entries = new LinkedHashMap<String, Entry>();
	private final Map<String, Peer> peers = new HashMap<String, Peer>();
	private final Map<String, GroupFarewell> farewells = new LinkedHashMap<String, GroupFarewell>();
	private final Map<String, JoinOffer> offers = new LinkedHashMap<String, JoinOffer>();
	/** Requests the user said no to: not shown again until ScreepT is restarted */
	private final Set<String> declined = new HashSet<String>();
	private volatile long lastRelayRound;

	LinkGroups(Identity me, File file, LinkSessionManager manager, LinkSessionManager.Events events) throws IOException {
		this.me = me;
		this.myStatic = SecureLink.staticKey(me);
		this.key = SecureLink.storageKey(me);
		this.file = file;
		this.manager = manager;
		this.events = events;
		byte[] saved = file.isFile() ? LinkStore.read(file) : null; // not readable now does not mean damaged: the chat does not open, and can be opened again
		try {
			if (saved != null) {
				load(saved);
			}
		} catch (IOException | CryptoException | RuntimeException e) {
			entries.clear();
			farewells.clear();
			// the next save would write over it: put aside, never lost
			File aside = new File(file.getPath() + "_" + System.currentTimeMillis() + ".old");
			LinkStore.replace(file, aside);
			events.problem("Could not read the group chats: " + e.getMessage() + ". Kept as " + aside.getName());
		}
		manager.scheduler().scheduleWithFixedDelay(new Runnable() {
			@Override
			public void run() {
				relayRound();
			}
		}, 10, RELAY_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
	}

	// ------------------------------------------------------------------------------------------- reading

	public synchronized List<String> ids() {
		return new ArrayList<String>(entries.keySet());
	}

	/** Name to show: the group name once known, else the one of the invite */
	public synchronized String title(String idHex) {
		Entry e = entries.get(idHex);
		if (e == null) {
			return "?";
		}
		String name = e.node.isMember() || e.node.isLeft() ? e.node.groupName() : "";
		return name.isEmpty() ? e.title : name;
	}

	/** True while the invitation has not been accepted by a member yet */
	public synchronized boolean isJoining(String idHex) {
		Entry e = entries.get(idHex);
		return e != null && !e.node.isMember() && !e.node.isLeft();
	}

	/** Messages of the others that the user has not seen yet (votes, keys and the like do not count) */
	public synchronized int unread(String idHex) {
		Entry e = entries.get(idHex);
		return e == null || e.read < 0 ? 0 : Math.max(0, e.node.readableFromOthers() - e.read);
	}

	/** The user has the group in front: everything is seen */
	public synchronized void markRead(String idHex) {
		Entry e = entries.get(idHex);
		if (e != null) {
			int now = e.node.readableFromOthers();
			if (e.read != now) {
				e.read = now;
				save();
			}
		}
	}

	/** The requests to join that wait for an answer of the user, for one group or (null) for all */
	public synchronized List<JoinOffer> pendingOffers(String idHex) {
		List<JoinOffer> out = new ArrayList<JoinOffer>();
		for (JoinOffer offer : offers.values()) {
			if (idHex == null || idHex.equals(offer.groupIdHex)) {
				out.add(offer);
			}
		}
		return out;
	}

	/** Runs {@code reader} on the group with the lock held; null if there is no such group */
	public synchronized <T> T with(String idHex, Function<GroupNode, T> reader) {
		Entry e = entries.get(idHex);
		return e == null ? null : reader.apply(e.node);
	}

	// ------------------------------------------------------------------------------------------- starting and joining

	public synchronized String create(String groupName, String myName) throws IOException, CryptoException {
		GroupNode node = GroupNode.create(groupName, myName, myStatic);
		Entry e = new Entry();
		e.node = node;
		e.title = groupName;
		String id = hex(node.groupId());
		entries.put(id, e);
		save();
		events.groupsChanged();
		return id;
	}

	/** An invitation to give to somebody: includes a one-time SCPT-Link invite of this PC so they can connect */
	public GroupInvite invite(String idHex, boolean viaRelay, List<String> hints, int validMinutes) throws IOException, CryptoException {
		return invite(idHex, viaRelay, hints, validMinutes, false);
	}

	/** @param viaServer see {@link LinkSessionManager#createInvite(boolean, List, int, boolean)} */
	public synchronized GroupInvite invite(String idHex, boolean viaRelay, List<String> hints, int validMinutes, boolean viaServer)
			throws IOException, CryptoException {
		Entry e = entry(idHex);
		if (!e.node.isMember()) {
			throw new IOException("You are not a member of this group");
		}
		for (java.util.Iterator<String> it = declined.iterator(); it.hasNext();) {
			if (it.next().startsWith(idHex)) {
				it.remove(); // inviting again is changing one's mind
			}
		}
		String link = manager.createInvite(viaRelay, hints, validMinutes, viaServer).toText();
		return new GroupInvite(e.node.groupId(), e.node.groupName(), e.node.relay(), link);
	}

	/** Accepts an invitation: connects to the member and prepares the request that member (or any other) will approve */
	public JoinTicket join(String inviteText, String myName, boolean wantHistory) throws IOException, CryptoException {
		return join(inviteText, myName, wantHistory, false);
	}

	/** @param useServer whether the member who invites may be reached through the SCPT Link Server too */
	public JoinTicket join(String inviteText, String myName, boolean wantHistory, boolean useServer) throws IOException, CryptoException {
		GroupInvite invite = GroupInvite.parse(inviteText);
		String id = hex(invite.groupId());
		Entry e;
		Entry before;
		synchronized (this) {
			Entry old = entries.get(id);
			if (old != null && old.node.isMember()) {
				throw new CryptoException("You already have this group");
			}
			e = new Entry();
			if (old != null && !old.node.isLeft()) {
				e.node = old.node; // still waiting: another invitation, the same request
			} else {
				if (old != null) {
					sayGoodbye(id, old.node);
				}
				e.node = GroupNode.forJoining(invite.groupId(), myName, myStatic);
				GroupFarewell farewell = farewells.get(id);
				if (farewell != null) {
					e.node.receive(farewell.events()); // they must know we had left before they let us in again
				}
			}
			before = old;
			e.title = invite.name();
			e.wantHistory = wantHistory;
			e.relayHint = invite.relay();
			entries.put(id, e);
			save();
		}
		if (!invite.linkInvite().isEmpty()) {
			try {
				LinkContact contact = manager.acceptInvite(invite.linkInvite(), useServer);
				synchronized (this) {
					e.via = contact.id();
					save();
				}
			} catch (IOException | CryptoException ex) {
				synchronized (this) {
					if (before != null) {
						entries.put(id, before);
					} else {
						entries.remove(id);
					}
					save();
				}
				throw ex;
			}
			sendJoins(e.via); // the session may have started before we knew this contact is the one who invites us
		}
		if (!invite.linkInvite().isEmpty()) {
			manager.inviteUsed(LinkInvite.parse(invite.linkInvite()), true);
		}
		events.groupsChanged();
		relayKick();
		synchronized (this) {
			JoinRequest request = e.node.joinRequest(wantHistory);
			return new JoinTicket(id, request.toText(), request.safetyCode());
		}
	}

	/** The request of a candidate again (to send it by message): same keys, same code */
	public synchronized JoinTicket ticket(String idHex) throws IOException {
		Entry e = entry(idHex);
		JoinRequest request = e.node.joinRequest(e.wantHistory);
		return new JoinTicket(idHex, request.toText(), request.safetyCode());
	}

	/** A request that came as text: the member sees the group and the code, and decides */
	public synchronized JoinOffer importRequest(String text) throws IOException {
		JoinRequest request = JoinRequest.fromText(text);
		String id = hex(request.groupId());
		Entry e = entries.get(id);
		if (e == null || !e.node.isMember()) {
			throw new IOException("You are not a member of that group");
		}
		return new JoinOffer(id, e.node.groupName(), request, null, false);
	}

	/**
	 * The member agrees: the new one is in (and gets a key) as soon as the others hear of it; who had left waits for the votes of the
	 * others when one is not enough.
	 */
	public void acceptJoin(JoinOffer offer) throws IOException, CryptoException {
		synchronized (this) {
			Entry e = entry(offer.groupIdHex);
			e.node.addMember(offer.request, offer.request.identity());
			offers.remove(offer.key());
			save();
		}
		events.groupUpdated(offer.groupIdHex, 1);
		gossip(offer.groupIdHex, null);
		wake(offer.groupIdHex);
		relayKick();
	}

	/** Titles of the groups where this contact and we are both members */
	public List<String> sharedWith(LinkContact contact) {
		List<String> out = new ArrayList<String>();
		for (String id : ids()) {
			if (Boolean.TRUE.equals(with(id, n -> n.isMember() && n.listsIdentity(contact.peerStatic())))) {
				out.add(title(id));
			}
		}
		return out;
	}

	/** Our contacts that are in this group: the people it can reach us through */
	public List<LinkContact> contactsIn(String idHex) {
		List<LinkContact> out = new ArrayList<LinkContact>();
		for (LinkContact c : manager.contacts()) {
			if (Boolean.TRUE.equals(with(idHex, n -> n.listsIdentity(c.peerStatic())))) {
				out.add(c);
			}
		}
		return out;
	}

	/** The name this contact uses in a group of ours, or null: better than a code for who has no other name */
	String nameInGroups(LinkContact contact) {
		for (String id : ids()) {
			String name = with(id, n -> n.nameOf(contact.peerStatic()));
			if (name != null) {
				return name;
			}
		}
		return null;
	}

	/** The user says no: the request is not shown again (who asked is not told) */
	public synchronized void declineJoin(JoinOffer offer) {
		offers.remove(offer.key());
		declined.add(offer.key());
	}

	// ------------------------------------------------------------------------------------------- acting in a group

	public void send(String idHex, String text) throws IOException, CryptoException {
		synchronized (this) {
			entry(idHex).node.send(text);
			save();
		}
		afterChange(idHex);
	}

	/** Deletes a message here, or (only our own) for everybody: who has an older version keeps seeing it */
	public void deleteMessage(String idHex, String messageId, boolean everybody) throws IOException {
		synchronized (this) {
			GroupNode node = entry(idHex).node;
			if (everybody) {
				node.withdraw(messageId);
			} else {
				node.hide(messageId);
			}
			save();
		}
		if (everybody) {
			afterChange(idHex);
		} else {
			events.groupUpdated(idHex, 0);
		}
	}

	public void approve(String idHex, String proposalId) throws IOException, CryptoException {
		synchronized (this) {
			entry(idHex).node.approve(proposalId);
			save();
		}
		afterChange(idHex);
	}

	public void requestHistory(String idHex) throws IOException {
		synchronized (this) {
			entry(idHex).node.requestHistory();
			save();
		}
		afterChange(idHex);
	}

	/** @param address host:port, or empty for none; the members would leave out a longer or a wrong one without saying it */
	public void setRelay(String idHex, String address) throws IOException {
		String relay = address.trim();
		if (!relay.isEmpty() && (LinkNet.splitAddress(relay) == null || relay.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > GroupNode.MAX_RELAY)) {
			throw new IOException("Relay address must be host:port");
		}
		synchronized (this) {
			entry(idHex).node.setRelay(relay);
			save();
		}
		afterChange(idHex);
	}

	/** Unchecking "keep this chat": the group is left (the others note it and change the key) and what was read cannot be read again */
	public void leave(String idHex) throws IOException {
		synchronized (this) {
			entry(idHex).node.leave();
			save();
		}
		afterChange(idHex);
	}

	/**
	 * Leaves the group (if still in it) and deletes it from this PC: messages, keys, requests. Of the group only the news that we left
	 * remains, without any key, until one of the others has it.
	 */
	public void remove(String idHex) {
		synchronized (this) {
			Entry e = entries.get(idHex);
			if (e == null) {
				return;
			}
			try {
				if (e.node.isMember()) {
					e.node.leave();
				}
				sayGoodbye(idHex, e.node);
			} catch (IOException ex) {
				events.problem("Could not leave the group: " + ex.getMessage());
				return;
			}
			entries.remove(idHex);
			for (JoinOffer offer : pendingOffers(idHex)) {
				offers.remove(offer.key());
			}
			save();
		}
		events.groupsChanged();
		gossip(idHex, null);
		relayKick();
		confirmFarewells();
	}

	/** Keeps the news that we left until somebody has it. The caller holds the lock */
	private void sayGoodbye(String idHex, GroupNode node) throws IOException {
		GroupFarewell farewell = node.farewell();
		if (farewell != null) {
			farewells.put(idHex, farewell);
		}
	}

	private void afterChange(String idHex) {
		events.groupUpdated(idHex, 0);
		gossip(idHex, null);
		wake(idHex);
		relayKick();
	}

	// ------------------------------------------------------------------------------------------- over the links

	void sessionStarted(final LinkContact contact, final Object session) {
		final String contactId = contact.id();
		GroupSync sync = new GroupSync(new GroupSync.Out() {
			@Override
			public void send(byte[] frame) throws IOException {
				try {
					manager.sendFrame(contact, SecureLink.TYPE_GROUP, frame);
				} catch (IOException e) {
					throw new LineFell(e);
				}
			}
		}, new GroupSync.Lookup() {
			@Override
			public GroupTarget find(byte[] groupId) {
				return targetFor(contact, hex(groupId));
			}
		}, new GroupSync.Listener() {
			@Override
			public void received(byte[] groupId, int added) {
				String id = hex(groupId);
				synchronized (LinkGroups.this) {
					save();
				}
				manager.used(contact);
				events.groupUpdated(id, added);
				gossip(id, contactId);
				tellResting(id, contactId);
				relayKick();
			}

			@Override
			public void joinRequest(byte[] groupId, byte[] raw) {
				offerFrom(contact, hex(groupId), raw, 0);
			}
		});
		synchronized (this) {
			peers.put(contactId, new Peer(contact, session, sync));
		}
		sendJoins(contactId);
		try {
			Set<String> ids = new LinkedHashSet<String>(ids());
			synchronized (this) {
				ids.addAll(farewells.keySet());
			}
			for (String id : ids) {
				if (targetFor(contact, id) != null) {
					sync.hello(unhex(id), true);
				}
			}
		} catch (IOException e) {
			// the link dropped: the next session starts again
		}
		if (hasFarewells()) {
			confirmFarewells();
		}
	}

	/** Hands our requests to join to the member who invited us, at every connection until we are in: one that gets lost is not the last */
	private void sendJoins(String contactId) {
		Peer peer;
		Map<byte[], byte[]> requests = new LinkedHashMap<byte[], byte[]>();
		synchronized (this) {
			peer = peers.get(contactId);
			if (peer == null) {
				return;
			}
			for (Entry e : entries.values()) {
				if (contactId.equals(e.via) && !e.node.isMember() && !e.node.isLeft() && e.node.myAdmission() == null) {
					try {
						requests.put(e.node.groupId(), e.node.joinRequest(e.wantHistory).raw());
					} catch (IOException ex) {
						events.problem("Could not ask to join: " + ex.getMessage());
					}
				}
			}
		}
		try {
			for (Map.Entry<byte[], byte[]> r : requests.entrySet()) {
				peer.sync.sendJoin(r.getKey(), r.getValue());
			}
		} catch (IOException e) {
			// the link dropped: the next session asks again
		}
	}

	private synchronized boolean hasFarewells() {
		return !farewells.isEmpty();
	}

	/** Asks again who is connected whether they have the news that we left; once somebody does, nothing of the group is kept */
	private void confirmFarewells() {
		manager.scheduler().schedule(new Runnable() {
			@Override
			public void run() {
				List<String> ids;
				synchronized (LinkGroups.this) {
					dropDoneFarewells();
					ids = new ArrayList<String>(farewells.keySet());
				}
				for (String id : ids) {
					gossip(id, null);
				}
				manager.scheduler().schedule(new Runnable() {
					@Override
					public void run() {
						dropDoneFarewells();
					}
				}, CONFIRM_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
			}
		}, CONFIRM_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
	}

	private synchronized void dropDoneFarewells() {
		boolean changed = false;
		for (java.util.Iterator<Map.Entry<String, GroupFarewell>> it = farewells.entrySet().iterator(); it.hasNext();) {
			Map.Entry<String, GroupFarewell> f = it.next();
			Entry again = entries.get(f.getKey());
			if (f.getValue().isDone() || (again != null && again.node.isMember())) {
				it.remove();
				changed = true;
			}
		}
		if (changed) {
			save();
		}
	}

	/** Tests: how many groups left are still to be told to the others */
	synchronized int farewellCount() {
		return farewells.size();
	}

	void sessionEnded(LinkContact contact, Object session) {
		synchronized (this) {
			Peer peer = peers.get(contact.id());
			if (peer != null && peer.session == session) {
				peers.remove(contact.id());
			}
		}
	}

	void onFrame(LinkContact contact, Object session, byte[] data) {
		Peer peer;
		synchronized (this) {
			peer = peers.get(contact.id());
		}
		if (peer == null || peer.session != session) {
			return;
		}
		try {
			peer.sync.onFrame(data);
		} catch (LineFell e) {
			// nothing was wrong with what came: the next line begins again
		} catch (IOException | CryptoException | RuntimeException e) {
			events.problem(contact.name() + ": group data ignored: " + e.getMessage());
		}
	}

	private void offerFrom(final LinkContact contact, final String idHex, final byte[] raw, final int tries) {
		JoinOffer offer;
		synchronized (this) {
			Entry e = entries.get(idHex);
			if (e == null || !e.node.isMember()) {
				return;
			}
			try {
				JoinRequest request = JoinRequest.parse(raw);
				if (!Arrays.equals(request.identity(), contact.peerStatic())) {
					return; // somebody else's request: not accepted over this link
				}
				offer = new JoinOffer(idHex, e.node.groupName(), request, contact, true);
				if (offers.containsKey(offer.key()) || declined.contains(offer.key()) || e.node.hasSeen(request)) {
					return; // asked already
				}
				if (e.node.listsAnother(request) && tries < LISTED_TRIES) {
					// who comes back is still in our list: the news that they left travels right behind the request
					manager.scheduler().schedule(new Runnable() {
						@Override
						public void run() {
							offerFrom(contact, idHex, raw, tries + 1);
						}
					}, 1, java.util.concurrent.TimeUnit.SECONDS);
					return;
				}
				offers.put(offer.key(), offer);
			} catch (IOException ex) {
				return;
			}
		}
		events.groupJoinOffer(offer);
	}

	/** The holder of the group for a session: only a member (or the member that invited us while we are not in yet) is answered */
	private GroupTarget targetFor(LinkContact contact, String idHex) {
		final Entry e;
		synchronized (this) {
			e = entries.get(idHex);
			if (e == null) {
				GroupFarewell farewell = farewells.get(idHex);
				return farewell != null && farewell.knows(contact.peerStatic()) ? farewell : null;
			}
			if (!(e.node.knows(contact.peerStatic()) || contact.id().equals(e.via))) {
				return null;
			}
		}
		return locked(e);
	}

	private GroupTarget locked(final Entry e) {
		return new GroupTarget() {
			@Override
			public byte[] have() {
				synchronized (LinkGroups.this) {
					return e.node.have();
				}
			}

			@Override
			public List<byte[]> missingFor(byte[] theirHave) {
				synchronized (LinkGroups.this) {
					return e.node.missingFor(theirHave);
				}
			}

			@Override
			public int receive(List<byte[]> blobs) throws IOException, CryptoException {
				synchronized (LinkGroups.this) {
					return e.node.receive(blobs);
				}
			}
		};
	}

	// ------------------------------------------------------------------------------- members without a line now

	/** What we told each contact of what we have, and what it told us: the same again says nothing new */
	private final Map<String, String> told = new java.util.concurrent.ConcurrentHashMap<String, String>();
	private final Map<String, String> heard = new java.util.concurrent.ConcurrentHashMap<String, String>();
	private final Set<String> telling = java.util.concurrent.ConcurrentHashMap.newKeySet();
	private static final int DIGEST_BYTES = 8;
	private static final int TELL_AGAIN_MINUTES = 5;
	/** What have() holds for each event */
	private static final int EVENT_BYTES = 8;

	private synchronized boolean hasLine(LinkContact contact) {
		return peers.containsKey(contact.id());
	}

	/** We did something in a group: who is there but has no line gets one */
	private void wake(String idHex) {
		for (LinkContact c : manager.contacts()) {
			if (c.isHere() && !hasLine(c) && targetFor(c, idHex) != null) {
				manager.open(c);
			}
		}
	}

	/** Something came from another member: who may not have got it hears of it with a letter, unless it tells us first that it has it */
	private void tellResting(String idHex, String exceptContactId) {
		for (LinkContact c : manager.contacts()) {
			if (c.isHere() && !hasLine(c) && !c.id().equals(exceptContactId) && targetFor(c, idHex) != null) {
				tellSoon(c, 1500 + (int) (Math.random() * 4500));
			}
		}
	}

	/** It may have missed what we told it: said again when it is back */
	void forgetTold(LinkContact contact) {
		told.remove(contact.id());
		heard.remove(contact.id());
	}

	/** A contact is back at the server: do we have the same? */
	void cameHere(LinkContact contact) {
		tellSoon(contact, 1000 + (int) (Math.random() * 4000));
	}

	private void tellSoon(final LinkContact contact, int millis) {
		if (!manager.leavesLetters(contact) || !telling.add(contact.id())) {
			return;
		}
		try {
			manager.scheduler().schedule(() -> manager.run(() -> {
				telling.remove(contact.id());
				String now = LinkContact.hex(digests(contact));
				if (now.isEmpty() || !contact.isHere() || hasLine(contact) || now.equals(heard.get(contact.id())) || now.equals(told.get(contact.id()))) {
					return;
				}
				told.put(contact.id(), now);
				againLater(contact, now);
				manager.leaveGroups(contact, unhex(now));
			}), millis, java.util.concurrent.TimeUnit.MILLISECONDS);
		} catch (java.util.concurrent.RejectedExecutionException e) {
			// closing
		}
	}

	/** Its line may have failed, the server being full: if there was none since, the same is told once more */
	private void againLater(final LinkContact contact, final String what) {
		final long toldAt = System.currentTimeMillis();
		try {
			manager.scheduler().schedule(() -> manager.run(() -> {
				if (what.equals(told.get(contact.id())) && contact.lineAt < toldAt && contact.isHere()) {
					manager.leaveGroups(contact, unhex(what));
				}
			}), TELL_AGAIN_MINUTES, java.util.concurrent.TimeUnit.MINUTES);
		} catch (java.util.concurrent.RejectedExecutionException e) {
			// closing
		}
	}

	/** For each group we share with the contact: the length of its id, the id, a digest of what we have */
	private byte[] digests(LinkContact contact) {
		java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
		for (String id : ids()) {
			GroupTarget target = targetFor(contact, id);
			if (target != null && out.size() < 20000) {
				byte[] raw = unhex(id);
				out.write(raw.length);
				out.write(raw, 0, raw.length);
				out.write(digest(target), 0, DIGEST_BYTES);
			}
		}
		return out.toByteArray();
	}

	/** The same for who has the same, in whatever order it arrived */
	private static byte[] digest(GroupTarget target) {
		byte[] have = target.have();
		Set<String> all = new java.util.TreeSet<String>();
		for (int i = 0; i + EVENT_BYTES <= have.length; i += EVENT_BYTES) {
			all.add(hex(Arrays.copyOfRange(have, i, i + EVENT_BYTES)));
		}
		return Arrays.copyOf(screept.crypter.engine.GroupCrypto.sha256(all.toString().getBytes(java.nio.charset.StandardCharsets.US_ASCII)), DIGEST_BYTES);
	}

	/** A letter with the digests of a contact: something is different, so a line is worth having */
	void toldBy(LinkContact contact, byte[] content) {
		heard.put(contact.id(), LinkContact.hex(content));
		int at = 0;
		while (at < content.length) {
			int length = content[at] & 0xff;
			int end = at + 1 + length + DIGEST_BYTES;
			if (length == 0 || end > content.length) {
				return;
			}
			GroupTarget target = targetFor(contact, hex(Arrays.copyOfRange(content, at + 1, at + 1 + length)));
			if (target != null && !hasLine(contact) && !Arrays.equals(digest(target), Arrays.copyOfRange(content, end - DIGEST_BYTES, end))) {
				manager.open(contact);
				return;
			}
			at = end;
		}
	}

	/** A request to join, or the news that we left, that only this contact can take */
	synchronized boolean needLine(LinkContact contact) {
		for (Entry e : entries.values()) {
			if (contact.id().equals(e.via) && !e.node.isMember() && !e.node.isLeft() && e.node.myAdmission() == null) {
				return true;
			}
		}
		for (GroupFarewell f : farewells.values()) {
			if (!f.isDone() && f.knows(contact.peerStatic())) {
				return true;
			}
		}
		return false;
	}

	/** Tells the connected members of a group what we now have, so they can ask for what they lack */
	private void gossip(final String idHex, final String exceptContactId) {
		final List<Peer> now;
		synchronized (this) {
			now = new ArrayList<Peer>(peers.values());
		}
		manager.executor().execute(new Runnable() {
			@Override
			public void run() {
				for (Peer p : now) {
					if (p.contact.id().equals(exceptContactId) || targetFor(p.contact, idHex) == null) {
						continue;
					}
					try {
						p.sync.hello(unhex(idHex), true);
					} catch (IOException e) {
						// that link is gone
					}
				}
			}
		});
	}

	// ------------------------------------------------------------------------------------------- the relay

	private void relayKick() {
		if (System.currentTimeMillis() - lastRelayRound < 3000) {
			return;
		}
		manager.executor().execute(new Runnable() {
			@Override
			public void run() {
				relayRound();
			}
		});
	}

	/** Visits the relay of every group that has one: swaps events, so members who are never online together still meet */
	void relayRound() {
		saveAgain();
		Map<String, List<byte[]>> byRelay = new LinkedHashMap<String, List<byte[]>>();
		synchronized (this) {
			for (Map.Entry<String, Entry> en : entries.entrySet()) {
				Entry e = en.getValue();
				String relay = e.node.relay().isEmpty() ? e.relayHint : e.node.relay();
				addVisit(byRelay, relay, en.getKey());
			}
			for (Map.Entry<String, GroupFarewell> en : farewells.entrySet()) {
				if (!entries.containsKey(en.getKey())) {
					addVisit(byRelay, en.getValue().relay(), en.getKey());
				}
			}
		}
		lastRelayRound = System.currentTimeMillis();
		for (Map.Entry<String, List<byte[]>> en : byRelay.entrySet()) {
			try {
				int added = GroupRelayClient.visit(en.getKey(), manager.proxyOrNull(), en.getValue(), new GroupSync.Lookup() {
					@Override
					public GroupTarget find(byte[] groupId) {
						return localTarget(hex(groupId));
					}
				});
				if (added > 0) {
					synchronized (this) {
						save();
					}
					for (byte[] id : en.getValue()) {
						events.groupUpdated(hex(id), added);
						gossip(hex(id), null);
						tellResting(hex(id), null);
					}
				}
			} catch (IOException | CryptoException | RuntimeException e) {
				// relay unreachable now: the next round tries again
			}
		}
		dropDoneFarewells();
	}

	private static void addVisit(Map<String, List<byte[]>> byRelay, String relay, String idHex) {
		if (relay.isEmpty()) {
			return;
		}
		List<byte[]> ids = byRelay.get(relay);
		if (ids == null) {
			ids = new ArrayList<byte[]>();
			byRelay.put(relay, ids);
		}
		ids.add(unhex(idHex));
	}

	private GroupTarget localTarget(String idHex) {
		synchronized (this) {
			Entry e = entries.get(idHex);
			return e == null ? farewells.get(idHex) : locked(e);
		}
	}

	// ------------------------------------------------------------------------------------------- keeping

	private Entry entry(String idHex) throws IOException {
		Entry e = entries.get(idHex);
		if (e == null) {
			throw new IOException("No such group");
		}
		return e;
	}

	private void load(byte[] saved) throws IOException, CryptoException {
		byte[] plain = SecureLink.openLocal(key, saved);
		DataInputStream in = new DataInputStream(new ByteArrayInputStream(plain));
		int magic = in.readInt();
		if (magic != MAGIC && magic != MAGIC_1) {
			throw new IOException("Not a group file");
		}
		int count = in.readInt();
		for (int i = 0; i < count; i++) {
			Entry e = new Entry();
			e.title = in.readUTF();
			e.via = in.readUTF();
			e.relayHint = in.readUTF();
			e.wantHistory = in.readBoolean();
			if (magic == MAGIC_1) {
				in.readBoolean(); // "request sent": now it is sent until it is answered
				e.read = -1;
			} else {
				e.read = in.readInt();
			}
			byte[] snapshot = new byte[in.readInt()];
			in.readFully(snapshot);
			e.node = GroupNode.restore(snapshot);
			if (e.read < 0) {
				e.read = e.node.readableFromOthers();
			}
			entries.put(hex(e.node.groupId()), e);
		}
		int left = magic == MAGIC_1 ? 0 : in.readInt();
		for (int i = 0; i < left; i++) {
			byte[] bytes = new byte[in.readInt()];
			in.readFully(bytes);
			GroupFarewell farewell = GroupFarewell.fromBytes(bytes);
			if (!farewell.isDone()) {
				farewells.put(hex(farewell.groupId()), farewell);
			}
		}
	}

	/** The file as it is now, null without groups */
	synchronized byte[] savedFile() throws IOException {
		save();
		return file.isFile() ? Files.readAllBytes(file.toPath()) : null;
	}

	/** The last save went wrong: what it had is only here */
	private boolean unsaved;

	/** Tries again what could not be saved. When this returns no save is going on */
	synchronized void saveAgain() {
		if (unsaved) {
			save();
		}
	}

	/** Writes everything, sealed. The caller holds the lock */
	private void save() {
		if (manager.isSealed()) {
			return; // closed: another manager may already own the file
		}
		try {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			DataOutputStream data = new DataOutputStream(out);
			data.writeInt(MAGIC);
			data.writeInt(entries.size());
			for (Entry e : entries.values()) {
				data.writeUTF(e.title);
				data.writeUTF(e.via);
				data.writeUTF(e.relayHint);
				data.writeBoolean(e.wantHistory);
				data.writeInt(e.read);
				byte[] snapshot = e.node.snapshot();
				data.writeInt(snapshot.length);
				data.write(snapshot);
			}
			data.writeInt(farewells.size());
			for (GroupFarewell farewell : farewells.values()) {
				byte[] bytes = farewell.toBytes();
				data.writeInt(bytes.length);
				data.write(bytes);
			}
			File dir = file.getAbsoluteFile().getParentFile();
			if (!dir.isDirectory() && !dir.mkdirs()) {
				throw new IOException("Cannot create " + dir);
			}
			File tmp = new File(dir, file.getName() + ".tmp");
			Files.write(tmp.toPath(), SecureLink.sealLocal(key, out.toByteArray()));
			LinkStore.replace(tmp, file);
			unsaved = false;
		} catch (IOException | CryptoException e) {
			unsaved = true;
			events.problem("Could not save the group chats: " + e.getMessage());
		}
	}

	static String hex(byte[] b) {
		StringBuilder sb = new StringBuilder();
		for (byte x : b) {
			sb.append(String.format("%02x", x & 0xff));
		}
		return sb.toString();
	}

	static byte[] unhex(String s) {
		byte[] out = new byte[s.length() / 2];
		for (int i = 0; i < out.length; i++) {
			out[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
		}
		return out;
	}

	/** Not used by the window: tests read it */
	Set<String> idSet() {
		return new LinkedHashSet<String>(ids());
	}
}
