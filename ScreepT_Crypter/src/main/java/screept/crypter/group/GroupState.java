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
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a group is, worked out from its events and nothing else: who is in, who left, which requests wait for votes, which keys
 * exist, which messages are valid. Everybody who has the same events, in whatever order they arrived, gets the same result. An
 * event that breaks a rule (author not in the group, bad signature, ninth member, vote on nothing...) is skipped, always.
 */
final class GroupState {

	static final int MAX_MEMBERS = 8;
	/** Approvals to read the history later on (fewer when the group is smaller) */
	static final int LATER_APPROVALS = 4;

	static final class Member {
		final byte[] id;
		final String idHex;
		final byte[] identity;
		final byte[] signPublic;
		final byte[] boxPublic;
		final String name;
		final SignPublic key;

		Member(byte[] signPublic, byte[] boxPublic, byte[] identity, String name) throws GeneralSecurityException {
			this.signPublic = signPublic;
			this.id = screept.crypter.engine.GroupCrypto.sha256(signPublic);
			this.idHex = Hex.of(id);
			this.boxPublic = boxPublic;
			this.identity = identity;
			this.name = ShownName.of(name);
			this.key = SignPublic.parse(signPublic);
		}
	}

	/** A request that waits for votes: a member coming back (rejoin) or somebody asking to read the history */
	static final class Proposal {
		final String id;
		final boolean rejoin;
		/** Rejoin: the candidate; history: the one who asks */
		final Member subject;
		final JoinRequest request;
		final int required;
		final Set<String> approvals = new LinkedHashSet<String>();
		/** History: approved. Rejoin: admitted */
		boolean done;

		Proposal(String id, boolean rejoin, Member subject, JoinRequest request, int required) {
			this.id = id;
			this.rejoin = rejoin;
			this.subject = subject;
			this.request = request;
			this.required = required;
		}
	}

	final byte[] groupId;
	String groupName = "";
	final Map<String, Member> members = new LinkedHashMap<String, Member>();
	/** Everybody who was ever in: to name the author of an old message */
	final Map<String, Member> everyone = new HashMap<String, Member>();
	final Set<String> leftIdentities = new HashSet<String>();
	/** Ids of the members who left. Who comes back has a new id: waiting to be let in again is not the same as being out */
	final Set<String> leftMembers = new HashSet<String>();
	final Map<String, Proposal> proposals = new LinkedHashMap<String, Proposal>();
	/** CREATE and the valid ROTATEs, in order: each one is a key (its id is the key id) */
	final List<GroupEvent> keyEvents = new ArrayList<GroupEvent>();
	/** key event id -> member id -> key sealed to that member */
	final Map<String, Map<String, byte[]>> keyBlobs = new HashMap<String, Map<String, byte[]>>();
	final List<GroupEvent> messages = new ArrayList<GroupEvent>();
	/** Ids of the messages taken back by who wrote them: they stay in the log (others build on them) but are not shown */
	final Set<String> withdrawn = new HashSet<String>();
	final List<GroupEvent> grants = new ArrayList<GroupEvent>();
	/** grant event id -> who it is for */
	final Map<String, Member> grantFor = new HashMap<String, Member>();
	/** Somebody joined or left since the last key: a new one is due */
	/** host:port of the relay of the group, or empty */
	String relay = "";
	boolean needsRotation;
	boolean created;
	/** Ids of the events that were valid and applied: new events build only on these */
	final Set<String> applied = new HashSet<String>();
	/** Signed by somebody of the group but without effect (a vote that came late, a second approval): harmless, others may build on them */
	final Set<String> genuine = new HashSet<String>();

	GroupState(byte[] groupId) {
		this.groupId = groupId;
	}

	/** {@code ordered}: the events whose ancestors are all known, in the order everybody uses; {@code verified}: signatures already checked */
	static GroupState replay(byte[] groupId, List<GroupEvent> ordered, Set<String> verified) {
		GroupState state = new GroupState(groupId);
		for (GroupEvent event : ordered) {
			try {
				if (state.apply(event, verified)) {
					state.applied.add(event.idHex());
				} else {
					Member author = state.everyone.get(Hex.of(event.author));
					if (author != null && signed(event, author.key, verified)) {
						state.genuine.add(event.idHex());
					}
				}
			} catch (IOException | GeneralSecurityException | RuntimeException e) {
				// malformed: skipped, like every event that breaks a rule
			}
		}
		return state;
	}

	private boolean apply(GroupEvent ev, Set<String> verified) throws IOException, GeneralSecurityException {
		if (!created) {
			return ev.type == GroupEvent.CREATE && ev.parents.isEmpty() && Arrays.equals(ev.id(), groupId) && applyCreate(ev, verified);
		}
		Member author = members.get(Hex.of(ev.author));
		if (author == null || !signed(ev, author.key, verified)) {
			return false;
		}
		switch (ev.type) {
		case GroupEvent.ADD:
			return applyAdd(ev, author);
		case GroupEvent.VOTE:
			return applyVote(ev, author);
		case GroupEvent.LEAVE:
			return applyLeave(author);
		case GroupEvent.ROTATE:
			return applyRotate(ev);
		case GroupEvent.MESSAGE:
			if (ev.payload.length > GroupEvent.ID_BYTES && keyBlobs.containsKey(Hex.of(Arrays.copyOf(ev.payload, GroupEvent.ID_BYTES)))) {
				messages.add(ev);
				return true;
			}
			return false;
		case GroupEvent.HISTORY_REQUEST:
			return applyHistoryRequest(ev, author);
		case GroupEvent.HISTORY_GRANT:
			return applyGrant(ev);
		case GroupEvent.SETTINGS:
			if (ev.payload.length <= GroupNode.MAX_RELAY) {
				relay = new String(ev.payload, StandardCharsets.UTF_8); // the last one in the common order wins
				return true;
			}
			return false;
		case GroupEvent.WITHDRAW:
			return applyWithdraw(ev, author);
		default:
			return false;
		}
	}

	private static boolean signed(GroupEvent ev, SignPublic key, Set<String> verified) {
		if (verified.contains(ev.idHex())) {
			return true;
		}
		if (ev.verify(key)) {
			verified.add(ev.idHex());
			return true;
		}
		return false;
	}

	private boolean applyCreate(GroupEvent ev, Set<String> verified) throws IOException, GeneralSecurityException {
		DataInputStream in = new DataInputStream(new ByteArrayInputStream(ev.payload));
		groupName = ShownName.of(readString(in));
		byte[] signPublic = readBytes(in, 2);
		byte[] boxPublic = new byte[32];
		in.readFully(boxPublic);
		byte[] identity = new byte[32];
		in.readFully(identity);
		String name = readString(in);
		byte[] blob = readBytes(in, 2);
		Member creator = new Member(signPublic, boxPublic, identity, name);
		if (!Arrays.equals(creator.id, ev.author) || !signed(ev, creator.key, verified)) {
			return false;
		}
		created = true;
		members.put(creator.idHex, creator);
		everyone.put(creator.idHex, creator);
		keyEvents.add(ev);
		Map<String, byte[]> blobs = new HashMap<String, byte[]>();
		blobs.put(creator.idHex, blob);
		keyBlobs.put(ev.idHex(), blobs);
		return true;
	}

	private boolean applyAdd(GroupEvent ev, Member adder) throws IOException, GeneralSecurityException {
		JoinRequest request = JoinRequest.parse(ev.payload);
		if (!Arrays.equals(request.groupId, groupId) || members.size() >= MAX_MEMBERS) {
			return false;
		}
		Member candidate = new Member(request.signPublic, request.boxPublic, request.identity, request.name);
		if (members.containsKey(candidate.idHex) || isMemberIdentity(request.identity)) {
			return false;
		}
		everyone.put(candidate.idHex, candidate);
		if (leftIdentities.contains(Hex.of(request.identity))) {
			// somebody who left comes back: at least half of the members must agree, the one who invites counts as one
			Proposal proposal = new Proposal(ev.idHex(), true, candidate, request, Math.max(1, (members.size() + 1) / 2));
			proposal.approvals.add(adder.idHex);
			if (proposal.approvals.size() >= proposal.required) {
				admit(proposal.subject, request, ev.idHex());
			} else {
				proposals.put(ev.idHex(), proposal);
			}
		} else {
			admit(candidate, request, ev.idHex());
		}
		return true;
	}

	private boolean isMemberIdentity(byte[] identity) {
		for (Member m : members.values()) {
			if (Arrays.equals(m.identity, identity)) {
				return true;
			}
		}
		return false;
	}

	private void admit(Member candidate, JoinRequest request, String eventId) {
		proposals.remove(eventId);
		members.put(candidate.idHex, candidate);
		needsRotation = true;
		if (request.wantHistory) {
			// asked to read the past when joining: half of the others must agree
			int others = members.size() - 1;
			Proposal history = new Proposal(eventId, false, candidate, null, Math.max(1, (others + 1) / 2));
			if (others > 0) {
				proposals.put(eventId, history);
			}
		}
	}

	private boolean applyVote(GroupEvent ev, Member voter) {
		if (ev.payload.length != GroupEvent.ID_BYTES + 1 || ev.payload[GroupEvent.ID_BYTES] != 1) {
			return false; // only approvals count: not voting is how one refuses
		}
		Proposal proposal = proposals.get(Hex.of(Arrays.copyOf(ev.payload, GroupEvent.ID_BYTES)));
		if (proposal == null || proposal.done || proposal.subject.idHex.equals(voter.idHex)) {
			return false;
		}
		if (!proposal.approvals.add(voter.idHex)) {
			return false;
		}
		if (proposal.approvals.size() < proposal.required) {
			return true; // it counts: a relay must keep it until the others arrive
		}
		if (proposal.rejoin) {
			if (members.size() < MAX_MEMBERS) {
				admit(proposal.subject, proposal.request, proposal.id);
			}
		} else {
			proposal.done = true;
		}
		return true;
	}

	/** Only the same person, also if they left and came back with another id */
	private boolean applyWithdraw(GroupEvent ev, Member author) {
		String target = Hex.of(ev.payload);
		for (GroupEvent message : messages) {
			if (message.idHex().equals(target)) {
				Member writer = everyone.get(Hex.of(message.author));
				return writer != null && Arrays.equals(writer.identity, author.identity) && withdrawn.add(target);
			}
		}
		return false;
	}

	private boolean applyLeave(Member who) {
		members.remove(who.idHex);
		leftIdentities.add(Hex.of(who.identity));
		leftMembers.add(who.idHex);
		needsRotation = true;
		for (java.util.Iterator<Proposal> it = proposals.values().iterator(); it.hasNext();) {
			Proposal p = it.next();
			if (!p.rejoin && p.subject.idHex.equals(who.idHex)) {
				it.remove();
			}
		}
		return true;
	}

	private boolean applyRotate(GroupEvent ev) throws IOException {
		DataInputStream in = new DataInputStream(new ByteArrayInputStream(ev.payload));
		int count = in.readUnsignedByte();
		Map<String, byte[]> blobs = new HashMap<String, byte[]>();
		for (int i = 0; i < count; i++) {
			byte[] member = new byte[GroupEvent.ID_BYTES];
			in.readFully(member);
			blobs.put(Hex.of(member), readBytes(in, 2));
		}
		keyEvents.add(ev);
		keyBlobs.put(ev.idHex(), blobs);
		// done when exactly who is in has a key from it: who joined meanwhile needs one, who left meanwhile must not have it
		needsRotation = !blobs.keySet().equals(members.keySet());
		return true;
	}

	private boolean applyHistoryRequest(GroupEvent ev, Member asker) {
		int others = members.size() - 1;
		if (others < 1) {
			return false;
		}
		proposals.put(ev.idHex(), new Proposal(ev.idHex(), false, asker, null, Math.max(1, Math.min(LATER_APPROVALS, others))));
		return true;
	}

	private boolean applyGrant(GroupEvent ev) {
		if (ev.payload.length <= GroupEvent.ID_BYTES) {
			return false;
		}
		Proposal proposal = proposals.get(Hex.of(Arrays.copyOf(ev.payload, GroupEvent.ID_BYTES)));
		if (proposal != null && !proposal.rejoin && proposal.done && members.containsKey(proposal.subject.idHex)) {
			grants.add(ev);
			grantFor.put(ev.idHex(), proposal.subject);
			return true;
		}
		return false;
	}

	static String readString(DataInputStream in) throws IOException {
		return new String(readBytes(in, 2), StandardCharsets.UTF_8);
	}

	static byte[] readBytes(DataInputStream in, int lengthBytes) throws IOException {
		int length = lengthBytes == 2 ? in.readUnsignedShort() : in.readInt();
		if (length < 0 || length > GroupEvent.MAX_BYTES) {
			throw new IOException("Bad length");
		}
		byte[] out = new byte[length];
		in.readFully(out);
		return out;
	}
}
