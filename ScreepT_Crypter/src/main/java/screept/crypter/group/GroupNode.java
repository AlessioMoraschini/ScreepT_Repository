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
package screept.crypter.group;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.GroupCrypto;

/**
 * One participant of a group chat: its keys, its copy of the group (the events) and the keys of the messages it was given. There is no
 * server: it writes events, hands over and takes events when it meets another member (or a relay that only stores them), and
 * works out everything else from them. Not thread safe: the owner serializes the calls.
 * <p>
 * Rules in short: up to {@value GroupState#MAX_MEMBERS} members. A member invites a new one, who gets the keys from then on and
 * can ask to read the past: half of the members must approve it when asking while joining, {@value GroupState#LATER_APPROVALS}
 * (or all the others if fewer) when asking later. Who left needs half of the members to come back. A new key is made whenever
 * somebody joins or leaves.
 */
public final class GroupNode implements GroupTarget {

	private static final SecureRandom RANDOM = new SecureRandom();
	private static final int GRANT_KEYS = 100;
	/** Message of the error when who asks to join is still in the group for this member (their "I left" has not arrived) */
	public static final String STILL_LISTED = "still-listed";
	/** Bytes of the address of the relay */
	public static final int MAX_RELAY = 300;

	private final GroupKeys keys;
	private final byte[] identity;
	private final String name;
	private final GroupLog log;
	/** key event id -> key */
	private final Map<String, byte[]> keyring = new HashMap<String, byte[]>();
	private final Set<String> myGrants = new HashSet<String>();
	/** Ids of the messages this participant does not want to see any more: only here, nobody is told */
	private final Set<String> hidden = new HashSet<String>();
	private GroupState state;

	/** One line of the conversation; {@code text} is null while the key of the message is missing */
	public static final class Line {
		public final String id;
		public final String author;
		public final boolean mine;
		public final long time;
		public final String text;
		/** The key of who wrote it: two people can have the same name */
		public final String authorId;

		Line(String id, String author, boolean mine, long time, String text, String authorId) {
			this.id = id;
			this.authorId = authorId;
			this.author = author;
			this.mine = mine;
			this.time = time;
			this.text = text;
		}
	}

	/** Something a member is asked to decide: let somebody back in, or let somebody read the history */
	public static final class Decision {
		public final String id;
		public final boolean rejoin;
		public final String who;
		public final int approvals;
		public final int required;

		Decision(String id, boolean rejoin, String who, int approvals, int required) {
			this.id = id;
			this.rejoin = rejoin;
			this.who = who;
			this.approvals = approvals;
			this.required = required;
		}
	}

	private GroupNode(GroupKeys keys, byte[] identity, String name, GroupLog log) {
		this.keys = keys;
		this.identity = identity.clone();
		this.name = name;
		this.log = log;
	}

	// ------------------------------------------------------------------------------------------ start

	/** A new group with this participant alone in it. {@code identity}: the identity key of the SCPT-Link (32 bytes) */
	public static GroupNode create(String groupName, String myName, byte[] identity) throws IOException, CryptoException {
		GroupKeys keys = GroupKeys.generate();
		byte[] key = new byte[32];
		RANDOM.nextBytes(key);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		DataOutputStream data = new DataOutputStream(out);
		writeString(data, groupName);
		writeBytes(data, keys.signPublic());
		data.write(keys.boxPublic());
		data.write(identity);
		writeString(data, myName);
		writeBytes(data, GroupCrypto.sealTo(keys.boxPublic(), key));
		GroupEvent create = GroupEvent.create(GroupEvent.CREATE, System.currentTimeMillis(), new ArrayList<byte[]>(), keys.memberId(),
				out.toByteArray(), keys);
		GroupNode node = new GroupNode(keys, identity, myName, new GroupLog(create.id()));
		node.log.add(create);
		node.keyring.put(create.idHex(), key);
		return node;
	}

	/** Somebody who was invited to the group {@code groupId}: they give {@link #joinRequest} to the member who invites them */
	public static GroupNode forJoining(byte[] groupId, String myName, byte[] identity) {
		return new GroupNode(GroupKeys.generate(), identity, myName, new GroupLog(groupId));
	}

	public JoinRequest joinRequest(boolean wantHistory) throws IOException {
		return JoinRequest.create(log.groupId(), identity, keys, name, wantHistory);
	}

	public byte[] groupId() {
		return log.groupId();
	}

	public String groupName() {
		return state().groupName;
	}

	// ------------------------------------------------------------------------------------------ writing

	/**
	 * A member invites somebody. {@code authenticatedIdentity} is the identity key the invited one showed on the direct connection:
	 * it must be the one in the request, or somebody else's request could be passed off as theirs. Publishes the ADD and, if it is
	 * the first key for them, the new key.
	 */
	public void addMember(JoinRequest request, byte[] authenticatedIdentity) throws IOException, CryptoException {
		requireMember();
		if (!Arrays.equals(request.identity, authenticatedIdentity) || !Arrays.equals(request.groupId, log.groupId())) {
			throw new IOException("The request is not from who is connected");
		}
		String candidate = Hex.of(GroupCrypto.sha256(request.signPublic));
		if (state().members.containsKey(candidate) || isWaiting(candidate)) {
			return; // another member (or this one, before) already did it
		}
		if (listsAnother(request)) {
			throw new IOException(STILL_LISTED);
		}
		if (state().members.size() >= GroupState.MAX_MEMBERS) {
			throw new IOException("The group is full");
		}
		publish(GroupEvent.ADD, request.raw());
		autoActions();
	}

	public void send(String text) throws IOException, CryptoException {
		requireMember();
		byte[] plain = text.getBytes(StandardCharsets.UTF_8);
		if (plain.length > 8000) {
			throw new IOException("Message too long");
		}
		GroupEvent latest = state().keyEvents.get(state().keyEvents.size() - 1);
		String keyId = null;
		for (int i = state().keyEvents.size() - 1; i >= 0; i--) {
			if (keyring.containsKey(state().keyEvents.get(i).idHex())) {
				latest = state().keyEvents.get(i);
				keyId = latest.idHex();
				break;
			}
		}
		if (keyId == null) {
			throw new IOException("No key yet");
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(latest.id());
		out.write(GroupCrypto.seal(keyring.get(keyId), plain));
		publish(GroupEvent.MESSAGE, out.toByteArray());
	}

	/** Takes back a message of this participant, for everybody */
	public void withdraw(String messageId) throws IOException {
		requireMember();
		for (GroupEvent event : state().messages) {
			if (event.idHex().equals(messageId) && isMine(event)) {
				if (!state().withdrawn.contains(messageId)) {
					publish(GroupEvent.WITHDRAW, event.id());
				}
				return;
			}
		}
		throw new IOException("Not a message of ours");
	}

	/** The message is not shown here any more; the others keep it */
	public void hide(String messageId) {
		hidden.add(messageId);
	}

	private boolean isShown(GroupEvent message) {
		return !hidden.contains(message.idHex()) && !state().withdrawn.contains(message.idHex());
	}

	/** Who left and came back has a new id: what they wrote before is still theirs */
	private boolean isMine(GroupEvent event) {
		GroupState.Member member = state().everyone.get(Hex.of(event.author));
		return Arrays.equals(event.author, keys.memberId()) || (member != null && Arrays.equals(member.identity, identity));
	}

	/** Leaves for good: the others note it and change the key. The caller forgets the group afterwards */
	public void leave() throws IOException {
		requireMember();
		publish(GroupEvent.LEAVE, new byte[0]);
	}

	/** Sets the relay of the group, for everybody: an always-on node that stores events without being able to read them */
	public void setRelay(String address) throws IOException {
		requireMember();
		publish(GroupEvent.SETTINGS, address.getBytes(StandardCharsets.UTF_8));
	}

	/** host:port of the relay all the members use, or empty: without one, members must be online together at some point to meet */
	public String relay() {
		return state().relay;
	}

	/**
	 * Meets a store of events (a relay) instead of a member: hands it what it lacks and takes what this node lacks. The store needs no
	 * keys: it only keeps the events, which it cannot read, and gives them to whoever asks.
	 */
	public int syncWith(GroupLog store) throws IOException, CryptoException {
		store.receive(missingFor(store.have()));
		return receive(store.missingFor(have()));
	}

	/** Asks to read the messages from before the keys this participant has */
	public String requestHistory() throws IOException {
		requireMember();
		return publish(GroupEvent.HISTORY_REQUEST, new byte[0]).idHex();
	}

	/** Approves a request (rejoin or history). Refusing is not doing anything */
	public void approve(String proposalId) throws IOException, CryptoException {
		requireMember();
		publishVote(proposalId);
		autoActions(); // this vote may have been the one that approves: then the keys go out
	}

	/** Requests this member can still vote on */
	public List<Decision> decisions() {
		List<Decision> out = new ArrayList<Decision>();
		GroupState s = state();
		String me = Hex.of(keys.memberId());
		if (!s.members.containsKey(me)) {
			return out;
		}
		for (GroupState.Proposal p : s.proposals.values()) {
			if (!p.done && !p.subject.idHex.equals(me) && !p.approvals.contains(me)) {
				out.add(new Decision(p.id, p.rejoin, p.subject.name, p.approvals.size(), p.required));
			}
		}
		return out;
	}

	/** The request of a participant that is waiting for approvals: how many it has */
	public Decision myRequest(String proposalId) {
		GroupState.Proposal p = state().proposals.get(proposalId);
		return p == null ? null : new Decision(p.id, p.rejoin, p.subject.name, p.approvals.size(), p.required);
	}

	/**
	 * What this node does by itself when it knows something new: a new key when somebody joined or left, and the keys for
	 * somebody whose request to read the past has enough approvals. Call after receiving events. Returns the events published.
	 */
	public int autoActions() throws IOException, CryptoException {
		int published = 0;
		if (!isMember()) {
			return 0;
		}
		GroupState s = state();
		if (s.needsRotation && hasAnyKey()) {
			rotate();
			published++;
		}
		published += confirmHistory();
		s = state();
		// each one who approved hands over the keys it has: the first to do it may be new here and have only a part of them
		Set<String> granted = new HashSet<String>();
		for (GroupEvent grant : s.grants) {
			if (Arrays.equals(grant.author, keys.memberId())) {
				granted.add(Hex.of(Arrays.copyOf(grant.payload, GroupEvent.ID_BYTES)));
			}
		}
		for (GroupState.Proposal p : s.proposals.values()) {
			if (!p.rejoin && p.done && !granted.contains(p.id) && !myGrants.contains(p.id) && p.approvals.contains(Hex.of(keys.memberId()))
					&& s.members.containsKey(p.subject.idHex) && !keyring.isEmpty()) {
				grantHistory(p);
				published++;
			}
		}
		return published;
	}

	/**
	 * Who lets somebody in is told "and they want to read the earlier messages": that yes holds for the reading too, which the rules
	 * count apart once the new one is in. Nobody is asked the same thing twice.
	 */
	private int confirmHistory() throws IOException {
		String me = Hex.of(keys.memberId());
		List<String> agreed = new ArrayList<String>();
		for (GroupState.Proposal p : state().proposals.values()) {
			GroupEvent add = log.get(p.id);
			if (p.rejoin || p.done || p.approvals.contains(me) || p.subject.idHex.equals(me) || add == null || add.type != GroupEvent.ADD) {
				continue;
			}
			if (Arrays.equals(add.author, keys.memberId()) || votedOn(p.id)) {
				agreed.add(p.id);
			}
		}
		for (String id : agreed) {
			publishVote(id);
		}
		return agreed.size();
	}

	/** True when this member has already said yes to the request (whatever part of it the vote counted for) */
	private boolean votedOn(String proposalId) {
		for (GroupEvent event : log.all()) {
			if (event.type == GroupEvent.VOTE && Arrays.equals(event.author, keys.memberId())
					&& event.payload.length == GroupEvent.ID_BYTES + 1 && Hex.of(Arrays.copyOf(event.payload, GroupEvent.ID_BYTES)).equals(proposalId)) {
				return true;
			}
		}
		return false;
	}

	private void publishVote(String proposalId) throws IOException {
		byte[] payload = Arrays.copyOf(unhex(proposalId), GroupEvent.ID_BYTES + 1);
		payload[GroupEvent.ID_BYTES] = 1;
		publish(GroupEvent.VOTE, payload);
	}

	private void rotate() throws IOException, CryptoException {
		byte[] key = new byte[32];
		RANDOM.nextBytes(key);
		GroupState s = state();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		DataOutputStream data = new DataOutputStream(out);
		data.writeByte(s.members.size());
		for (GroupState.Member member : s.members.values()) {
			data.write(member.id);
			writeBytes(data, GroupCrypto.sealTo(member.boxPublic, key));
		}
		GroupEvent event = publish(GroupEvent.ROTATE, out.toByteArray());
		keyring.put(event.idHex(), key);
	}

	private void grantHistory(GroupState.Proposal p) throws IOException, CryptoException {
		// a signature is 3.4 KB and an event may not pass 16 KB: the keys go in several events, 100 at a time
		List<Map.Entry<String, byte[]>> entries = new ArrayList<Map.Entry<String, byte[]>>(keyring.entrySet());
		for (int from = 0; from < entries.size(); from += GRANT_KEYS) {
			List<Map.Entry<String, byte[]>> part = entries.subList(from, Math.min(entries.size(), from + GRANT_KEYS));
			ByteArrayOutputStream bundle = new ByteArrayOutputStream();
			DataOutputStream data = new DataOutputStream(bundle);
			data.writeShort(part.size());
			for (Map.Entry<String, byte[]> entry : part) {
				data.write(unhex(entry.getKey()));
				data.write(entry.getValue());
			}
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			out.write(unhex(p.id));
			out.write(GroupCrypto.sealTo(p.subject.boxPublic, bundle.toByteArray()));
			publish(GroupEvent.HISTORY_GRANT, out.toByteArray());
		}
		myGrants.add(p.id);
	}

	private GroupEvent publish(int type, byte[] payload) throws IOException {
		GroupEvent event = GroupEvent.create(type, System.currentTimeMillis(), log.heads(), keys.memberId(), payload, keys);
		log.add(event);
		refresh();
		return event;
	}

	// ------------------------------------------------------------------------------------------ meeting others

	/** What this node has: give it to the other side, who answers with {@link #missingFor} */
	@Override
	public byte[] have() {
		return log.have();
	}

	@Override
	public List<byte[]> missingFor(byte[] theirHave) {
		return log.missingFor(theirHave);
	}

	/** Takes events from another member or a relay; then keys are opened and the automatic actions run. Returns how many were new */
	@Override
	public int receive(List<byte[]> blobs) throws IOException, CryptoException {
		int added = log.receive(blobs);
		if (added > 0) {
			refresh();
			autoActions();
		}
		return added;
	}

	/** Two nodes meeting: each hands the other what it lacks. Returns the number of events that were new on both sides */
	public static int meet(GroupNode a, GroupNode b) throws IOException, CryptoException {
		List<byte[]> toB = a.missingFor(b.have());
		List<byte[]> toA = b.missingFor(a.have());
		return b.receive(toB) + a.receive(toA);
	}

	// ------------------------------------------------------------------------------------------ reading

	public boolean isMember() {
		return state().members.containsKey(Hex.of(keys.memberId()));
	}

	/** One member as the window shows it */
	public static final class MemberInfo {
		public final String name;
		public final byte[] identity;
		public final boolean me;

		MemberInfo(String name, byte[] identity, boolean me) {
			this.name = name;
			this.identity = identity;
			this.me = me;
		}
	}

	public List<MemberInfo> members() {
		List<MemberInfo> out = new ArrayList<MemberInfo>();
		String me = Hex.of(keys.memberId());
		for (GroupState.Member m : state().members.values()) {
			out.add(new MemberInfo(m.name, m.identity.clone(), m.idHex.equals(me)));
		}
		return out;
	}

	/** True when who has this identity key is a member now */
	public boolean listsIdentity(byte[] who) {
		return nameOf(who) != null;
	}

	/** The name of the member with this identity key, or null */
	public String nameOf(byte[] who) {
		for (GroupState.Member m : state().members.values()) {
			if (Arrays.equals(m.identity, who)) {
				return m.name;
			}
		}
		return null;
	}

	/** True if this identity key (of an SCPT-Link contact) is, or was, a member: only those are told about the group */
	public boolean knows(byte[] identity) {
		for (GroupState.Member m : state().everyone.values()) {
			if (Arrays.equals(m.identity, identity)) {
				return true;
			}
		}
		return false;
	}

	/** Was a member and is not any more (left): the keys are gone and the conversation cannot be read */
	public boolean isLeft() {
		return state().leftMembers.contains(Hex.of(keys.memberId()));
	}

	/** While a member proposed to let this participant back in and the others still have to agree: how many did. Null otherwise */
	public Decision myAdmission() {
		String me = Hex.of(keys.memberId());
		for (GroupState.Proposal p : state().proposals.values()) {
			if (p.rejoin && p.subject.idHex.equals(me)) {
				return new Decision(p.id, true, p.subject.name, p.approvals.size(), p.required);
			}
		}
		return null;
	}

	/** The request of this participant to read the earlier messages, while it waits for approvals. Null otherwise */
	public Decision myHistoryRequest() {
		String me = Hex.of(keys.memberId());
		for (GroupState.Proposal p : state().proposals.values()) {
			if (!p.rejoin && !p.done && p.subject.idHex.equals(me)) {
				return new Decision(p.id, false, p.subject.name, p.approvals.size(), p.required);
			}
		}
		return null;
	}

	/** True while the same person is still in the group with the keys they had before leaving */
	public boolean listsAnother(JoinRequest request) {
		for (GroupState.Member m : state().members.values()) {
			if (Arrays.equals(m.identity, request.identity) && !Arrays.equals(m.signPublic, request.signPublic)) {
				return true;
			}
		}
		return false;
	}

	/** True when who made this request is a member now */
	public boolean listsMember(JoinRequest request) {
		return state().members.containsKey(Hex.of(GroupCrypto.sha256(request.signPublic)));
	}

	/** True when this request was already accepted here (they are in, or wait for the votes, or were in and left) */
	public boolean hasSeen(JoinRequest request) {
		return state().everyone.containsKey(Hex.of(GroupCrypto.sha256(request.signPublic)));
	}

	private boolean isWaiting(String memberIdHex) {
		for (GroupState.Proposal p : state().proposals.values()) {
			if (p.rejoin && p.subject.idHex.equals(memberIdHex)) {
				return true;
			}
		}
		return false;
	}

	/** True once this member has a key to write with: just let in, the key arrives with the next contact with another member */
	public boolean canWrite() {
		return isMember() && hasAnyKey();
	}

	/** Messages of the others this participant can read, deleted ones included (the count never goes back): how many (nothing is decrypted) */
	public int readableFromOthers() {
		int n = 0;
		GroupState s = state();
		for (GroupEvent event : s.messages) {
			GroupState.Member author = s.everyone.get(Hex.of(event.author));
			if ((author == null || !Arrays.equals(author.identity, identity))
					&& keyring.containsKey(Hex.of(Arrays.copyOf(event.payload, GroupEvent.ID_BYTES)))) {
				n++;
			}
		}
		return n;
	}

	/** What is left to do after leaving: tell the others. Null if this participant has not left or was alone */
	public GroupFarewell farewell() throws IOException {
		return isLeft() && !state().members.isEmpty() ? GroupFarewell.of(log, keys.memberId()) : null;
	}

	public List<String> memberNames() {
		List<String> out = new ArrayList<String>();
		for (GroupState.Member m : state().members.values()) {
			out.add(m.name);
		}
		return out;
	}

	/** The valid messages in the order everybody sees them; the text is null where this node has no key (yet) */
	public List<Line> messages() {
		List<Line> out = new ArrayList<Line>();
		GroupState s = state();
		for (GroupEvent event : s.messages) {
			if (isShown(event)) {
				out.add(line(s, event));
			}
		}
		return out;
	}

	/** The last message this participant can read (only that one is decrypted), or null */
	public Line lastMessage() {
		GroupState s = state();
		for (int i = s.messages.size() - 1; i >= 0; i--) {
			Line line = isShown(s.messages.get(i)) ? line(s, s.messages.get(i)) : null;
			if (line != null && line.text != null) {
				return line;
			}
		}
		return null;
	}

	private Line line(GroupState s, GroupEvent event) {
		GroupState.Member member = s.everyone.get(Hex.of(event.author));
		String text = null;
		byte[] key = keyring.get(Hex.of(Arrays.copyOf(event.payload, GroupEvent.ID_BYTES)));
		if (key != null) {
			try {
				text = new String(GroupCrypto.open(key, Arrays.copyOfRange(event.payload, GroupEvent.ID_BYTES, event.payload.length)),
						StandardCharsets.UTF_8);
			} catch (CryptoException e) {
				text = null;
			}
		}
		return new Line(event.idHex(), member == null ? "?" : member.name, isMine(event), event.time, text, Hex.of(event.author));
	}

	private GroupState state() {
		if (state == null) {
			refresh();
		}
		return state;
	}

	/** Works the group out again and opens the keys addressed to this node (new keys, and the grants of the history) */
	private void refresh() {
		state = log.state();
		String me = Hex.of(keys.memberId());
		if (state.leftMembers.contains(me)) {
			keyring.clear(); // left: what was read stays unreadable, nothing more is opened
			return;
		}
		for (GroupEvent keyEvent : state.keyEvents) {
			Map<String, byte[]> blobs = state.keyBlobs.get(keyEvent.idHex());
			byte[] blob = blobs == null ? null : blobs.get(me);
			if (blob != null && !keyring.containsKey(keyEvent.idHex())) {
				try {
					keyring.put(keyEvent.idHex(), GroupCrypto.openFrom(keys.boxPrivate(), blob));
				} catch (CryptoException e) {
					// not for us after all
				}
			}
		}
		for (GroupEvent grant : state.grants) {
			GroupState.Member target = state.grantFor.get(grant.idHex());
			if (target == null || !target.idHex.equals(me)) {
				continue;
			}
			try {
				byte[] bundle = GroupCrypto.openFrom(keys.boxPrivate(), Arrays.copyOfRange(grant.payload, GroupEvent.ID_BYTES, grant.payload.length));
				DataInputStream in = new DataInputStream(new ByteArrayInputStream(bundle));
				int count = in.readUnsignedShort();
				for (int i = 0; i < count; i++) {
					byte[] id = new byte[GroupEvent.ID_BYTES];
					in.readFully(id);
					byte[] key = new byte[32];
					in.readFully(key);
					if (!keyring.containsKey(Hex.of(id))) {
						keyring.put(Hex.of(id), key);
					}
				}
			} catch (CryptoException | IOException e) {
				// a damaged grant: another approver's will do
			}
		}
	}

	private boolean hasAnyKey() {
		return !keyring.isEmpty();
	}

	private void requireMember() throws IOException {
		if (!isMember()) {
			throw new IOException("Not a member of the group");
		}
	}

	// ------------------------------------------------------------------------------------------ keeping it

	/** Everything of this participant, for the caller to encrypt and store: keys, keyring and events */
	public byte[] snapshot() throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		DataOutputStream data = new DataOutputStream(out);
		writeBytes(data, keys.toBytes());
		data.write(identity);
		writeString(data, name);
		data.write(log.groupId());
		data.writeShort(keyring.size());
		for (Map.Entry<String, byte[]> entry : keyring.entrySet()) {
			data.write(unhex(entry.getKey()));
			data.write(entry.getValue());
		}
		List<GroupEvent> all = new ArrayList<GroupEvent>(log.all());
		data.writeInt(all.size());
		for (GroupEvent event : all) {
			byte[] raw = event.raw();
			data.writeShort(raw.length);
			data.write(raw);
		}
		Set<String> checked = log.verifiedIds();
		data.writeInt(checked.size());
		for (String id : checked) {
			data.write(unhex(id)); // so loading does not check every signature again (ML-DSA is not free)
		}
		data.writeInt(hidden.size()); // last: the versions before 0.9.134 stop reading above
		for (String id : hidden) {
			data.write(unhex(id));
		}
		return out.toByteArray();
	}

	public static GroupNode restore(byte[] snapshot) throws IOException {
		DataInputStream in = new DataInputStream(new ByteArrayInputStream(snapshot));
		GroupKeys keys = GroupKeys.fromBytes(readBytes(in));
		byte[] identity = new byte[32];
		in.readFully(identity);
		String name = new String(readBytes(in), StandardCharsets.UTF_8);
		byte[] groupId = new byte[GroupEvent.ID_BYTES];
		in.readFully(groupId);
		GroupNode node = new GroupNode(keys, identity, name, new GroupLog(groupId));
		int keyCount = in.readUnsignedShort();
		for (int i = 0; i < keyCount; i++) {
			byte[] id = new byte[GroupEvent.ID_BYTES];
			in.readFully(id);
			byte[] key = new byte[32];
			in.readFully(key);
			node.keyring.put(Hex.of(id), key);
		}
		int count = in.readInt();
		for (int i = 0; i < count; i++) {
			byte[] raw = new byte[in.readUnsignedShort()];
			in.readFully(raw);
			node.log.add(GroupEvent.parse(raw));
		}
		node.log.markVerified(readIds(in));
		if (in.available() > 0) {
			node.hidden.addAll(readIds(in));
		}
		node.refresh();
		return node;
	}

	private static List<String> readIds(DataInputStream in) throws IOException {
		int count = in.readInt();
		List<String> ids = new ArrayList<String>();
		for (int i = 0; i < count; i++) {
			byte[] id = new byte[GroupEvent.ID_BYTES];
			in.readFully(id);
			ids.add(Hex.of(id));
		}
		return ids;
	}

	private static void writeString(DataOutputStream out, String text) throws IOException {
		writeBytes(out, text.getBytes(StandardCharsets.UTF_8));
	}

	private static void writeBytes(DataOutputStream out, byte[] bytes) throws IOException {
		out.writeShort(bytes.length);
		out.write(bytes);
	}

	private static byte[] readBytes(DataInputStream in) throws IOException {
		byte[] out = new byte[in.readUnsignedShort()];
		in.readFully(out);
		return out;
	}

	private static byte[] unhex(String hex) {
		byte[] out = new byte[hex.length() / 2];
		for (int i = 0; i < out.length; i++) {
			out[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
		}
		return out;
	}
}
