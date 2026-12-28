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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import screept.crypter.engine.SecureLink;
import screept.crypter.group.ShownName;

/**
 * Someone the user chats with: the static key that was pinned at the first contact, where to call, and the continuity
 * keys (secret) that authenticate the next session. Changed only by {@link LinkSessionManager}.
 */
public final class LinkContact {

	/** Where the connection with this contact stands. */
	public enum State {
		OFFLINE, CONNECTING, ONLINE
	}

	private final byte[] peerStatic;
	private final String id;
	private String name;
	private List<String> addresses = new ArrayList<String>();
	private String relay = "";
	private String serverHandle = "";
	private boolean viaServer;
	private boolean verified;
	private boolean persistent;
	/** True once the user chose the name by hand: the name the contact announces no longer replaces it. */
	private boolean nameCustom;
	/** The small picture the contact announced (JPEG/PNG bytes), or null. */
	private volatile byte[] avatar;
	/** The name the contact announced for itself (empty when it never did). */
	private String announcedName = "";
	private volatile int peerLevel;
	byte[] latestKey;
	byte[] previousKey;
	private volatile State state = State.OFFLINE;
	private volatile LinkTrouble trouble;
	/** When the contact was last known to be there (0 = never since this is kept). */
	private volatile long lastSeen;
	/** Messages of a saved chat the user has not seen yet. */
	private volatile int unread;
	/** The last session in which texts arrived and how many: told to the contact, who sends again what is missing. */
	byte[] rxTag = new byte[8];
	int rxCount;
	/** Texts that left in a session that broke before the contact confirmed them; guarded by {@link #queue}. */
	byte[] doubtTag;
	final List<Sent> doubt = new ArrayList<Sent>();
	/** One thread at a time empties the queue, so the order holds. */
	final Object flushLock = new Object();

	/** A text on its way: {@code last} is the number, in its session, of the last frame it was cut into. */
	static final class Sent {
		final String text;
		final int last;

		Sent(String text, int last) {
			this.text = text;
			this.last = last;
		}
	}

	/** Texts typed while offline, sent when the contact is back; saved with the contacts. */
	final List<String> queue = Collections.synchronizedList(new ArrayList<String>());

	LinkContact(String name, byte[] peerStatic, byte[] latestKey) {
		this.name = ShownName.of(name);
		this.peerStatic = peerStatic.clone();
		this.latestKey = latestKey == null ? null : latestKey.clone();
		this.id = hex(SecureLink.fingerprint(peerStatic));
	}

	/** The id of the contact with that fingerprint */
	public static String hexOf(byte[] fingerprint) {
		return hex(fingerprint);
	}

	static String hex(byte[] b) {
		StringBuilder sb = new StringBuilder();
		for (byte x : b) {
			sb.append(String.format("%02x", x & 0xff));
		}
		return sb.toString();
	}

	/** Fingerprint of the pinned key, in hex: stable name of the contact. */
	public String id() {
		return id;
	}

	public synchronized String name() {
		return name;
	}

	synchronized void setName(String name) {
		this.name = ShownName.of(name);
	}

	public synchronized String announcedName() {
		return announcedName;
	}

	synchronized void setAnnouncedName(String name) {
		this.announcedName = ShownName.of(name);
	}

	public synchronized boolean isNameCustom() {
		return nameCustom;
	}

	synchronized void setNameCustom(boolean custom) {
		this.nameCustom = custom;
	}

	/** The picture the contact announced, or null. */
	public byte[] avatar() {
		return avatar;
	}

	void setAvatar(byte[] avatar) {
		this.avatar = avatar == null || avatar.length == 0 ? null : avatar.clone();
	}

	public byte[] peerStatic() {
		return peerStatic.clone();
	}

	public byte[] fingerprint() {
		return SecureLink.fingerprint(peerStatic);
	}

	/** {@code host:port} to call directly, in order. */
	public synchronized List<String> addresses() {
		return new ArrayList<String>(addresses);
	}

	synchronized void setAddresses(List<String> list) {
		this.addresses = new ArrayList<String>(list);
	}

	/** The contact's handle at the SCPT Link Server (32 hex digits), or empty while unknown. */
	public synchronized String serverHandle() {
		return serverHandle;
	}

	/** True when this chat may use the SCPT Link Server to be found and reached (default: pure peer to peer). */
	public synchronized boolean viaServer() {
		return viaServer;
	}

	synchronized void setViaServer(boolean viaServer) {
		this.viaServer = viaServer;
	}

	synchronized void setServerHandle(String handle) {
		this.serverHandle = handle == null ? "" : handle;
	}

	/** {@code host:port} of a relay both sides can reach, or empty. */
	public synchronized String relay() {
		return relay;
	}

	synchronized void setRelay(String relay) {
		this.relay = relay == null ? "" : relay;
	}

	/** True once the user compared the safety number with the contact by voice or in person. */
	public synchronized boolean isVerified() {
		return verified;
	}

	synchronized void setVerified(boolean verified) {
		this.verified = verified;
	}

	/** True when the user asked to keep this conversation on disk (sealed with the key of the identity). */
	public synchronized boolean isPersistent() {
		return persistent;
	}

	synchronized void setPersistent(boolean persistent) {
		this.persistent = persistent;
	}

	/** Feature level the contact announced in this session (0 = an old version: no files, no typing). */
	public int peerLevel() {
		return peerLevel;
	}

	void setPeerLevel(int level) {
		this.peerLevel = level;
	}

	public State state() {
		return state;
	}

	/** Why the last call did not succeed; null when it did, or when it is not known */
	public LinkTrouble trouble() {
		return trouble;
	}

	void setTrouble(LinkTrouble trouble) {
		this.trouble = trouble;
	}

	void setState(State state) {
		this.state = state;
		if (state == State.ONLINE) {
			trouble = null;
		}
	}

	/** The texts that did not surely arrive, oldest first (a copy): waiting for the contact, or sent and not confirmed */
	public List<String> queuedTexts() {
		synchronized (queue) {
			List<String> out = new ArrayList<String>();
			for (Sent s : doubt) {
				out.add(s.text);
			}
			out.addAll(queue);
			return out;
		}
	}

	public int queued() {
		synchronized (queue) {
			return doubt.size() + queue.size();
		}
	}

	/** When the contact was last connected with us, or 0 if never */
	public long lastSeen() {
		return lastSeen;
	}

	void seenAt(long timeMillis) {
		lastSeen = Math.max(lastSeen, timeMillis);
	}

	/** Messages not seen yet that a saved chat had when ScreepT was closed */
	public int unread() {
		return unread;
	}

	void setUnread(int unread) {
		this.unread = Math.max(0, unread);
	}

	synchronized boolean hasKey() {
		return latestKey != null;
	}

	synchronized byte[] latestKeyCopy() {
		return latestKey == null ? null : latestKey.clone();
	}

	synchronized byte[] previousKeyCopy() {
		return previousKey == null ? null : previousKey.clone();
	}

	@Override
	public String toString() {
		return name();
	}
}
