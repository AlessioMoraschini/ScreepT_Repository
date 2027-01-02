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
import java.util.Arrays;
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
	private boolean saveChosen;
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
	/** Its version can do without a line through the server while nobody writes (see {@link LinkDemand}) */
	private volatile boolean rests;
	/** At the server, reachable at once although there is no line now */
	private volatile boolean here;
	volatile long wantedUntil;
	volatile long wantedSince;
	volatile boolean wantedByThem;
	/** How many times it was called because something waits for it, and since when: see {@link LinkSessionManager#callIn} */
	int calls;
	long callsSince;
	volatile long addressesTriedAt;
	/** The last line: when it was made (saved), when it ended; and when they said that they close the app */
	volatile long lineAt;
	volatile long lineEndedAt;
	volatile long leftAt;
	private volatile LinkTrouble trouble;
	/** When the contact was last known to be there (0 = never since this is kept). */
	private volatile long lastSeen;
	/** Messages of a saved chat the user has not seen yet. */
	private volatile int unread;
	volatile long readUntil;
	/** The last session in which texts arrived and how many: told to the contact, who sends again what is missing. */
	volatile Came came = new Came(new byte[8]);

	/** The texts that arrived in a session: those not {@link #stored} yet are never told to who wrote them */
	static final class Came {
		final byte[] tag;
		volatile int all;
		volatile int stored;

		Came(byte[] tag) {
			this.tag = tag;
		}
	}

	/** Texts that left in a session that broke before the contact confirmed them; guarded by {@link #queue}. */
	byte[] doubtTag;
	final List<Sent> doubt = new ArrayList<Sent>();
	/** One thread at a time empties the queue, so the order holds. */
	final Object flushLock = new Object();

	/** A text of ours until the contact confirms it. What can change is guarded by {@link #queue}. */
	static final class Sent {
		private static final java.security.SecureRandom RANDOM = new java.security.SecureRandom();

		final String text;
		/** The same on the line and in a letter: who gets it twice shows it once */
		final String id;
		final long time;
		/** The number, in its session, of the last frame it was cut into */
		int last;
		/** When it left on a line */
		long leftAt;
		/** It was left at the server, and when: 0 = it is not there */
		long postedAt;
		/** It left on a line without its id: a letter could show it twice */
		boolean plain;
		/** Deleted from the screen after it was left at the server: it is not shown again */
		boolean hidden;

		Sent(String text) {
			this(text, newId(), System.currentTimeMillis());
		}

		Sent(String text, String id, long time) {
			this.text = text;
			this.id = id;
			this.time = time;
		}

		private static String newId() {
			byte[] id = new byte[LinkLetter.ID_BYTES];
			RANDOM.nextBytes(id);
			return hex(id);
		}

		/** What travels: a long text is cut, and each piece has an id of its own; the last one has that of the text */
		List<LinkLetter.Note> notes() {
			List<String> parts = LinkSessionManager.split(text);
			List<LinkLetter.Note> all = new ArrayList<LinkLetter.Note>();
			for (int i = 0; i < parts.size(); i++) {
				String own = i == parts.size() - 1 ? id : hex(Arrays.copyOf(screept.crypter.engine.GroupCrypto.sha256((id + i).getBytes(java.nio.charset.StandardCharsets.US_ASCII)), LinkLetter.ID_BYTES));
				all.add(new LinkLetter.Note(own, time, parts.get(i)));
			}
			return all;
		}
	}

	/** Texts typed while offline, sent when the contact is back; saved with the contacts. */
	final List<Sent> queue = Collections.synchronizedList(new ArrayList<Sent>());
	/** What left on the present line and is not confirmed yet (the list of the session); guarded by {@link #queue} */
	List<Sent> onLine = new ArrayList<Sent>();
	/** The session of {@link #onLine} */
	byte[] onLineTag;
	/** Something they sent was told to the app and is perhaps not on the disk yet */
	volatile boolean unstored;
	final Object storing = new Object();

	// ---------------------------------------------------------------------------------- letters through the server

	/** The secret this contact uses to write to us, and the one before; what it gave us to write to it */
	private byte[] mailIn;
	private byte[] mailInBefore;
	private boolean mailInSeen;
	private byte[] mailOut;
	private volatile String mailTrouble = "";
	private static final int MAX_SEEN = 400;
	/** Many letters can come together: nothing is forgotten before the contact is told, up to here */
	private static final int MAX_OWED = 5000;
	/** The server deletes what nobody takes for 30 days: before that it is left again (the id makes it harmless) */
	private static final long POSTED_MILLIS = 20 * 86400000L;
	/** Held while a text is checked and shown: the line and a letter can bring the same ones at the same moment, in order each */
	final java.util.concurrent.locks.ReentrantLock arriving = new java.util.concurrent.locks.ReentrantLock();
	private static final int ARRIVING_SECONDS = 5;

	/** What is being handed over ends first, but an app that is stuck is not waited for: then something can come twice, never get lost. @return true with {@link #arriving} taken */
	boolean holdArriving() {
		try {
			return arriving.tryLock(ARRIVING_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return arriving.tryLock();
		}
	}
	/** Ids of texts that came with a letter, until who wrote them is told; guarded by itself */
	final java.util.LinkedHashSet<String> owed = new java.util.LinkedHashSet<String>();

	/** Something is being told or left for this contact now; guarded by {@link #owed} */
	boolean posting;

	void owe(String id) {
		synchronized (owed) {
			if (owed.size() < MAX_OWED) {
				owed.add(id);
			}
		}
	}

	List<String> owed() {
		synchronized (owed) {
			return new ArrayList<String>(owed);
		}
	}

	void paid(List<String> ids) {
		synchronized (owed) {
			owed.removeAll(ids);
		}
	}
	/** Ids of the last texts that arrived; guarded by itself */
	final java.util.LinkedHashSet<String> seen = new java.util.LinkedHashSet<String>();

	/** Those of them that are perhaps not on the disk yet; guarded by {@link #seen}. Saved as seen only after: else, should ScreepT be killed now, they would be refused when they come again */
	private final java.util.LinkedHashSet<String> fresh = new java.util.LinkedHashSet<String>();

	/** Null when it cannot be known, see {@link #holdArriving} */
	List<String> fresh() {
		if (!holdArriving()) { // one that is being told now comes before or after
			return null;
		}
		try {
			synchronized (seen) {
				return new ArrayList<String>(fresh);
			}
		} finally {
			arriving.unlock();
		}
	}

	void stored(List<String> ids) {
		synchronized (seen) {
			for (String id : ids) {
				fresh.remove(id);
			}
		}
	}

	/** The ids to remember when ScreepT starts again */
	List<String> seenAndStored() {
		synchronized (seen) {
			List<String> out = new ArrayList<String>(seen);
			if (!fresh.isEmpty()) {
				out.removeIf(fresh::contains);
			}
			return out;
		}
	}

	/** @return false when that text is here already */
	boolean firstTime(String id) {
		synchronized (seen) {
			if (!seen.add(id)) {
				return false;
			}
			fresh.add(id);
			int most = owed().isEmpty() && fresh.size() < MAX_SEEN / 2 ? MAX_SEEN : MAX_OWED;
			java.util.Iterator<String> oldest = seen.iterator();
			for (int i = 0; i < 2 && seen.size() > most; i++) { // slowly: what has just been told may still come again
				oldest.next();
				oldest.remove();
			}
			return true;
		}
	}

	synchronized byte[] mailOut() {
		return mailOut;
	}

	synchronized void setMailOut(byte[] secret) {
		mailOut = secret == null || secret.length != LinkLetter.SECRET_BYTES ? null : secret.clone();
	}

	synchronized List<byte[]> mailIn() {
		List<byte[]> all = new ArrayList<byte[]>();
		if (mailIn != null) {
			all.add(mailIn);
		}
		if (mailInBefore != null) {
			all.add(mailInBefore);
		}
		return all;
	}

	/** A letter came with it: the contact has it, and the next session may bring a new one */
	synchronized void mailInUsed(byte[] secret) {
		mailInSeen |= Arrays.equals(secret, mailIn);
	}

	/** The secret to give in this session: a new one if the last was used; the one before stays good until the next change */
	synchronized byte[] nextMailIn() {
		if (mailIn == null || mailInSeen) {
			mailInBefore = mailIn;
			mailIn = new byte[LinkLetter.SECRET_BYTES];
			Sent.RANDOM.nextBytes(mailIn);
			mailInSeen = false;
		}
		return mailIn.clone();
	}

	synchronized byte[][] mailKeys() {
		return new byte[][] { mailIn, mailInBefore, mailOut, mailInSeen ? new byte[1] : null };
	}

	synchronized void setMailKeys(byte[] in, byte[] before, byte[] out, boolean used) {
		mailIn = in;
		mailInBefore = before;
		mailInSeen = used;
		setMailOut(out);
	}

	/** Why the server takes no more letters for this contact ("box_full", "sender_full", "server_full"), or empty */
	public String mailTrouble() {
		return mailTrouble;
	}

	void setMailTrouble(String code) {
		mailTrouble = code;
	}

	/** Everything not confirmed, in the order it was written */
	private List<Sent> pending() {
		List<Sent> all = new ArrayList<Sent>(onLine);
		all.addAll(doubt);
		all.addAll(queue);
		return all;
	}

	boolean hasUnposted(long before) {
		return !unposted(before, 1).isEmpty();
	}

	/** The first texts to leave at the server, up to about {@code bytes}: those that wait, and those not confirmed since {@code before} */
	List<Sent> unposted(long before, int bytes) {
		synchronized (queue) {
			List<Sent> some = new ArrayList<Sent>();
			long now = System.currentTimeMillis();
			int sum = 0;
			for (Sent s : pending()) {
				if (s.plain || Math.abs(now - s.postedAt) < POSTED_MILLIS) {
					continue;
				}
				if (onLine.contains(s) && s.leftAt > before) {
					break; // in order: what was written after it waits too
				}
				sum += 40 + s.text.length() * 3;
				if (!some.isEmpty() && sum > bytes) {
					break;
				}
				some.add(s);
				if (sum > bytes) {
					break;
				}
			}
			return some;
		}
	}

	void posted(List<Sent> some) {
		synchronized (queue) {
			for (Sent s : some) {
				s.postedAt = System.currentTimeMillis();
			}
		}
	}

	/** @return true when one of them was waiting for this */
	boolean confirmed(List<String> ids) {
		boolean any = false;
		synchronized (queue) {
			for (List<Sent> list : Arrays.asList(onLine, doubt, queue)) {
				for (java.util.Iterator<Sent> i = list.iterator(); i.hasNext();) {
					if (ids.contains(i.next().id)) {
						i.remove();
						any = true;
					}
				}
			}
		}
		return any;
	}

	/** The contact cannot take letters any more: what is there goes on the line, as if it had never left */
	void forgetPosted() {
		synchronized (queue) {
			for (Sent s : pending()) {
				s.postedAt = 0;
			}
		}
	}

	/**
	 * Takes back a text that is still only here.
	 *
	 * @param back 1 = the last of the same texts
	 * @return false when it is not there any more, or may have left already
	 */
	boolean takeBack(String text, int back) {
		synchronized (queue) {
			int found = 0;
			for (int i = queue.size() - 1; i >= 0; i--) {
				Sent s = queue.get(i);
				if (s.postedAt == 0 && s.text.equals(text) && ++found == back) {
					queue.remove(i);
					return true;
				}
			}
			return false;
		}
	}

	/** The line of a text that is at the server was deleted here: it arrives all the same, but it does not come back on the screen */
	boolean hide(String text, int back) {
		synchronized (queue) {
			List<Sent> all = pending();
			int found = 0;
			for (int i = all.size() - 1; i >= 0; i--) {
				Sent s = all.get(i);
				if (s.postedAt != 0 && !s.hidden && s.text.equals(text) && ++found == back) {
					s.hidden = true;
					return true;
				}
			}
			return false;
		}
	}

	/** Our texts that are at the server and that the contact has not confirmed yet, oldest first */
	public List<String> postedTexts() {
		synchronized (queue) {
			List<String> out = new ArrayList<String>();
			for (Sent s : pending()) {
				if (s.postedAt != 0 && !s.hidden) {
					out.add(s.text);
				}
			}
			return out;
		}
	}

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
		worked.keySet().retainAll(addresses);
	}

	/** An address where it did not answer for so long is a place like any other */
	private static final long WORKED_MILLIS = 60L * 86400000;
	/** Where it answered us, and the last time */
	private final java.util.Map<String, Long> worked = new java.util.HashMap<String, Long>();

	synchronized void addressWorked(String address, long when) {
		if (addresses.contains(address)) {
			worked.put(address, when);
		}
	}

	synchronized boolean hasWorked(String address) {
		Long when = worked.get(address);
		return when != null && System.currentTimeMillis() - when < WORKED_MILLIS;
	}

	/** In the order to call them: first where it answered, the last place before the others */
	synchronized List<String> addressesToTry() {
		List<String> all = new ArrayList<String>(addresses);
		final java.util.Map<String, Long> when = new java.util.HashMap<String, Long>();
		for (String a : all) {
			when.put(a, hasWorked(a) ? worked.get(a) : 0L);
		}
		Collections.sort(all, (a, b) -> Long.compare(when.get(b), when.get(a))); // stable: the others stay as they are
		return all;
	}

	/** To be saved: address=time */
	synchronized List<String> workedToSave() {
		List<String> out = new ArrayList<String>();
		for (java.util.Map.Entry<String, Long> e : worked.entrySet()) {
			out.add(e.getKey() + "=" + e.getValue());
		}
		return out;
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

	/** False while nobody decided whether this conversation is kept on disk (contacts made before 0.9.135 did not ask) */
	public synchronized boolean isSaveChosen() {
		return saveChosen;
	}

	synchronized void setSaveChosen(boolean saveChosen) {
		this.saveChosen = saveChosen;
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

	/** It is there: on a line, or at the server, where a line is made as soon as it is needed */
	public boolean isHere() {
		return state == State.ONLINE || here;
	}

	/** @return true when it changed */
	boolean setHere(boolean here) {
		boolean changed = this.here != here;
		this.here = here;
		return changed;
	}

	boolean rests() {
		return rests;
	}

	void setRests(boolean rests) {
		this.rests = rests;
	}

	/** It takes files and knows who types, as far as is known: without a line, what it said on the last one */
	public boolean takesFiles() {
		return peerLevel >= LinkFiles.LEVEL_FILES || (state != State.ONLINE && rests);
	}

	/** Nothing of ours is on its way or still to be told */
	boolean nothingToSay() {
		synchronized (queue) {
			if (!onLine.isEmpty() || !doubt.isEmpty() || !queue.isEmpty()) {
				return false;
			}
		}
		return owed().isEmpty();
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

	/** The texts that are still only here, oldest first (a copy): waiting for the contact, or sent and not confirmed on a line that fell */
	public List<String> queuedTexts() {
		synchronized (queue) {
			List<String> out = new ArrayList<String>();
			for (List<Sent> list : Arrays.asList(doubt, queue)) {
				for (Sent s : list) {
					if (s.postedAt == 0) {
						out.add(s.text);
					}
				}
			}
			return out;
		}
	}

	/** How many {@link #queuedTexts} there are */
	public int queued() {
		return queuedTexts().size();
	}

	/** Nothing is waiting, here or at the server: a new text can leave without overtaking another one */
	boolean nothingWaits() {
		synchronized (queue) {
			return doubt.isEmpty() && queue.isEmpty();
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

	/** Time of the last of our messages that the contact has read; 0 = none we know of */
	public long readUntil() {
		return readUntil;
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
