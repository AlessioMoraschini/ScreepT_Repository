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
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.Identity;
import screept.crypter.engine.SecureLink;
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

	private static final int MAGIC = 0x53474731; // SGG1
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
		boolean joinSent;
		String relayHint = "";
	}

	private static final class Peer {
		final LinkContact contact;
		final GroupSync sync;

		Peer(LinkContact contact, GroupSync sync) {
			this.contact = contact;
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
	private volatile long lastRelayRound;

	LinkGroups(Identity me, File file, LinkSessionManager manager, LinkSessionManager.Events events) {
		this.me = me;
		this.myStatic = SecureLink.staticKey(me);
		this.key = SecureLink.storageKey(me);
		this.file = file;
		this.manager = manager;
		this.events = events;
		try {
			load();
		} catch (IOException | CryptoException e) {
			events.problem("Could not read the group chats: " + e.getMessage());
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
	public synchronized GroupInvite invite(String idHex, boolean viaRelay, List<String> hints, int validMinutes)
			throws IOException, CryptoException {
		Entry e = entry(idHex);
		if (!e.node.isMember()) {
			throw new IOException("You are not a member of this group");
		}
		String link = manager.createInvite(viaRelay, hints, validMinutes).toText();
		return new GroupInvite(e.node.groupId(), e.node.groupName(), e.node.relay(), link);
	}

	/** Accepts an invitation: connects to the member and prepares the request that member (or any other) will approve */
	public JoinTicket join(String inviteText, String myName, boolean wantHistory) throws IOException, CryptoException {
		GroupInvite invite = GroupInvite.parse(inviteText);
		String id = hex(invite.groupId());
		Entry e;
		synchronized (this) {
			if (entries.containsKey(id)) {
				throw new CryptoException("You already have this group");
			}
			e = new Entry();
			e.node = GroupNode.forJoining(invite.groupId(), myName, myStatic);
			e.title = invite.name();
			e.wantHistory = wantHistory;
			e.relayHint = invite.relay();
			entries.put(id, e);
			save();
		}
		if (!invite.linkInvite().isEmpty()) {
			try {
				LinkContact contact = manager.acceptInvite(invite.linkInvite());
				synchronized (this) {
					e.via = contact.id();
					save();
				}
			} catch (IOException | CryptoException ex) {
				synchronized (this) {
					entries.remove(id);
					save();
				}
				throw ex;
			}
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

	/** The member agrees: the new one is in (and gets a key) as soon as the others hear of it */
	public void acceptJoin(JoinOffer offer) throws IOException, CryptoException {
		synchronized (this) {
			Entry e = entry(offer.groupIdHex);
			e.node.addMember(offer.request, offer.request.identity());
			save();
		}
		events.groupUpdated(offer.groupIdHex, 1);
		gossip(offer.groupIdHex, null);
		relayKick();
	}

	// ------------------------------------------------------------------------------------------- acting in a group

	public void send(String idHex, String text) throws IOException, CryptoException {
		synchronized (this) {
			entry(idHex).node.send(text);
			save();
		}
		afterChange(idHex);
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

	public void setRelay(String idHex, String address) throws IOException {
		synchronized (this) {
			entry(idHex).node.setRelay(address.trim());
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

	/** Forgets the group on this installation (it stays for the others) */
	public synchronized void remove(String idHex) {
		entries.remove(idHex);
		save();
		events.groupsChanged();
	}

	private void afterChange(String idHex) {
		events.groupUpdated(idHex, 0);
		gossip(idHex, null);
		relayKick();
	}

	// ------------------------------------------------------------------------------------------- over the links

	void sessionStarted(final LinkContact contact) {
		final String contactId = contact.id();
		GroupSync sync = new GroupSync(new GroupSync.Out() {
			@Override
			public void send(byte[] frame) throws IOException {
				manager.sendFrame(contact, SecureLink.TYPE_GROUP, frame);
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
				events.groupUpdated(id, added);
				gossip(id, contactId);
				relayKick();
			}

			@Override
			public void joinRequest(byte[] groupId, byte[] raw) {
				offerFrom(contact, hex(groupId), raw);
			}
		});
		synchronized (this) {
			peers.put(contactId, new Peer(contact, sync));
		}
		try {
			List<String> ids = ids();
			for (String id : ids) {
				Entry e;
				boolean sendJoin;
				synchronized (this) {
					e = entries.get(id);
					sendJoin = e != null && contactId.equals(e.via) && !e.joinSent && !e.node.isMember() && !e.node.isLeft();
				}
				if (sendJoin) {
					byte[] request;
					synchronized (this) {
						request = e.node.joinRequest(e.wantHistory).raw();
						e.joinSent = true;
						save();
					}
					sync.sendJoin(e.node.groupId(), request);
				}
				if (targetFor(contact, id) != null) {
					sync.hello(unhex(id), true);
				}
			}
		} catch (IOException e) {
			// the link dropped: the next session starts again
		}
	}

	void sessionEnded(LinkContact contact) {
		synchronized (this) {
			peers.remove(contact.id());
		}
	}

	void onFrame(LinkContact contact, byte[] data) {
		Peer peer;
		synchronized (this) {
			peer = peers.get(contact.id());
		}
		if (peer == null) {
			return;
		}
		try {
			peer.sync.onFrame(data);
		} catch (IOException | CryptoException | RuntimeException e) {
			events.problem(contact.name() + ": group data ignored (" + e.getMessage() + ")");
		}
	}

	private void offerFrom(LinkContact contact, String idHex, byte[] raw) {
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
			if (e == null || !(e.node.knows(contact.peerStatic()) || contact.id().equals(e.via))) {
				return null;
			}
		}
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
		Map<String, List<byte[]>> byRelay = new LinkedHashMap<String, List<byte[]>>();
		synchronized (this) {
			for (Map.Entry<String, Entry> en : entries.entrySet()) {
				Entry e = en.getValue();
				String relay = e.node.relay().isEmpty() ? e.relayHint : e.node.relay();
				if (relay.isEmpty() || e.node.isLeft()) {
					continue;
				}
				List<byte[]> ids = byRelay.get(relay);
				if (ids == null) {
					ids = new ArrayList<byte[]>();
					byRelay.put(relay, ids);
				}
				ids.add(unhex(en.getKey()));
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
					}
				}
			} catch (IOException | CryptoException | RuntimeException e) {
				// relay unreachable now: the next round tries again
			}
		}
	}

	private GroupTarget localTarget(String idHex) {
		final Entry e;
		synchronized (this) {
			e = entries.get(idHex);
		}
		if (e == null) {
			return null;
		}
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

	// ------------------------------------------------------------------------------------------- keeping

	private Entry entry(String idHex) throws IOException {
		Entry e = entries.get(idHex);
		if (e == null) {
			throw new IOException("No such group");
		}
		return e;
	}

	private void load() throws IOException, CryptoException {
		if (!file.isFile()) {
			return;
		}
		byte[] plain = SecureLink.openLocal(key, Files.readAllBytes(file.toPath()));
		DataInputStream in = new DataInputStream(new ByteArrayInputStream(plain));
		if (in.readInt() != MAGIC) {
			throw new IOException("Not a group file");
		}
		int count = in.readInt();
		for (int i = 0; i < count; i++) {
			Entry e = new Entry();
			e.title = in.readUTF();
			e.via = in.readUTF();
			e.relayHint = in.readUTF();
			e.wantHistory = in.readBoolean();
			e.joinSent = in.readBoolean();
			byte[] snapshot = new byte[in.readInt()];
			in.readFully(snapshot);
			e.node = GroupNode.restore(snapshot);
			entries.put(hex(e.node.groupId()), e);
		}
	}

	/** Writes everything, sealed. The caller holds the lock */
	private void save() {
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
				data.writeBoolean(e.joinSent);
				byte[] snapshot = e.node.snapshot();
				data.writeInt(snapshot.length);
				data.write(snapshot);
			}
			File dir = file.getAbsoluteFile().getParentFile();
			if (!dir.isDirectory() && !dir.mkdirs()) {
				throw new IOException("Cannot create " + dir);
			}
			File tmp = new File(dir, file.getName() + ".tmp");
			Files.write(tmp.toPath(), SecureLink.sealLocal(key, out.toByteArray()));
			Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException | CryptoException e) {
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
