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

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * The events of one group known to this node, and the way they travel: two nodes (or a node and a relay that only stores
 * blobs) tell each other what they have ({@link #have}) and hand over what the other lacks ({@link #missingFor}). Whatever a node
 * receives it can pass on, so news reach members who were never connected to the one who wrote them.
 */
public final class GroupLog {

	/** Bytes of an id sent to say "I have it" */
	static final int PREFIX = 8;

	private final byte[] groupId;
	private final Map<String, GroupEvent> events = new LinkedHashMap<String, GroupEvent>();
	private final Set<String> verified = new HashSet<String>();
	private List<GroupEvent> order;
	private GroupState state;

	public GroupLog(byte[] groupId) {
		this.groupId = groupId.clone();
	}

	public byte[] groupId() {
		return groupId.clone();
	}

	public synchronized int size() {
		return events.size();
	}

	/** True if the event is new. Nothing is trusted here: what is valid is decided when the state is worked out */
	public synchronized boolean add(GroupEvent event) {
		if (events.containsKey(event.idHex())) {
			return false;
		}
		events.put(event.idHex(), event);
		order = null;
		state = null;
		return true;
	}

	public synchronized Collection<GroupEvent> all() {
		return new ArrayList<GroupEvent>(events.values());
	}

	/** Events whose ancestors are all known, in the same order for everybody: ready ones by id */
	private List<GroupEvent> ordered() {
		if (order != null) {
			return order;
		}
		Map<String, Integer> waiting = new HashMap<String, Integer>();
		Map<String, List<GroupEvent>> children = new HashMap<String, List<GroupEvent>>();
		PriorityQueue<String> ready = new PriorityQueue<String>();
		for (GroupEvent event : events.values()) {
			int missing = 0;
			for (byte[] parent : event.parents) {
				String parentHex = Hex.of(parent);
				if (!events.containsKey(parentHex)) {
					missing = -1;
					break;
				}
				children.computeIfAbsent(parentHex, k -> new ArrayList<GroupEvent>()).add(event);
				missing++;
			}
			if (missing == 0) {
				ready.add(event.idHex());
			} else if (missing > 0) {
				waiting.put(event.idHex(), missing);
			}
		}
		List<GroupEvent> out = new ArrayList<GroupEvent>();
		while (!ready.isEmpty()) {
			GroupEvent event = events.get(ready.poll());
			out.add(event);
			List<GroupEvent> next = children.get(event.idHex());
			if (next != null) {
				for (GroupEvent child : next) {
					Integer left = waiting.get(child.idHex());
					if (left != null && left == 1) {
						waiting.remove(child.idHex());
						ready.add(child.idHex());
					} else if (left != null) {
						waiting.put(child.idHex(), left - 1);
					}
				}
			}
		}
		order = out;
		return out;
	}

	synchronized GroupEvent get(String idHex) {
		return events.get(idHex);
	}

	GroupState state() {
		synchronized (this) {
			if (state == null) {
				state = GroupState.replay(groupId, ordered(), verified);
			}
			return state;
		}
	}

	/** What a new event of this node should name as parents: the events nobody else names yet (at most {@link GroupEvent#MAX_PARENTS}) */
	synchronized List<byte[]> heads() {
		Set<String> named = new HashSet<String>();
		// only events that had an effect: one that everybody skips could be missing somewhere, and what builds on it would be stuck
		Set<String> applied = state().applied;
		List<GroupEvent> known = new ArrayList<GroupEvent>();
		for (GroupEvent event : ordered()) {
			if (applied.contains(event.idHex())) {
				known.add(event);
			}
		}
		for (GroupEvent event : known) {
			for (byte[] parent : event.parents) {
				named.add(Hex.of(parent));
			}
		}
		List<String> heads = new ArrayList<String>();
		for (GroupEvent event : known) {
			if (!named.contains(event.idHex())) {
				heads.add(event.idHex());
			}
		}
		java.util.Collections.sort(heads);
		List<byte[]> out = new ArrayList<byte[]>();
		for (int i = 0; i < heads.size() && i < GroupEvent.MAX_PARENTS; i++) {
			out.add(events.get(heads.get(i)).id());
		}
		return out;
	}

	/** "These are the events I have": the first bytes of every id */
	public synchronized byte[] have() {
		byte[] out = new byte[events.size() * PREFIX];
		int at = 0;
		for (GroupEvent event : events.values()) {
			System.arraycopy(event.id(), 0, out, at, PREFIX);
			at += PREFIX;
		}
		return out;
	}

	/** The events the other side does not have, ancestors first, ready to send */
	public synchronized List<byte[]> missingFor(byte[] have) {
		Set<String> theirs = new HashSet<String>();
		for (int i = 0; i + PREFIX <= have.length; i += PREFIX) {
			theirs.add(Hex.of(Arrays.copyOfRange(have, i, i + PREFIX)));
		}
		List<byte[]> out = new ArrayList<byte[]>();
		// ancestors first also for events that are not complete here (a relay holds pieces too): known order, then the rest
		Set<String> sent = new HashSet<String>();
		for (GroupEvent event : ordered()) {
			sent.add(event.idHex());
			if (!theirs.contains(event.idHex().substring(0, PREFIX * 2))) {
				out.add(event.raw());
			}
		}
		for (GroupEvent event : events.values()) {
			if (!sent.contains(event.idHex()) && !theirs.contains(event.idHex().substring(0, PREFIX * 2))) {
				out.add(event.raw());
			}
		}
		return out;
	}

	/** Throws away what was not written by somebody of the group (a relay keeps nothing else). Returns how many were dropped */
	public synchronized int dropUnapplied() {
		Set<String> keep = new HashSet<String>(state().applied);
		keep.addAll(state().genuine);
		int before = events.size();
		events.keySet().retainAll(keep);
		order = null;
		state = null;
		return before - events.size();
	}

	/** Whether the group was started by an event with this id (a relay refuses groups that never were) */
	public boolean isCreated() {
		return state().created;
	}

	synchronized Set<String> verifiedIds() {
		verified.retainAll(events.keySet());
		return new HashSet<String>(verified);
	}

	synchronized void markVerified(Collection<String> ids) {
		verified.addAll(ids);
	}

	/** Takes what the other side sent; returns how many were new. Anything that is not an event is ignored */
	public int receive(List<byte[]> blobs) {
		int added = 0;
		for (byte[] blob : blobs) {
			try {
				if (add(GroupEvent.parse(blob))) {
					added++;
				}
			} catch (IOException e) {
				// not an event of ours: ignored
			}
		}
		return added;
	}
}
