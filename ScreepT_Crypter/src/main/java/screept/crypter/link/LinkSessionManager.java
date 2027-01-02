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

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.Identity;
import screept.crypter.engine.SecureLink;
import screept.crypter.link.server.LinkServerClient;
import screept.crypter.link.server.ServerAddress;
import screept.crypter.link.server.ServerException;
import screept.crypter.link.server.ServerIdentity;
import screept.crypter.link.server.ServerInvite;

/**
 * Everything the chat window needs, without any Swing: contacts, invites, the listener, the connections and the rules of
 * SPEC section 7 (an invite is used once; the previous continuity key stays valid until the new one is confirmed by the
 * READY frame; any decryption error closes the link; a TCP close without CLOSE is "connection lost"; a ping every 30 s).
 * Listens only while it is open. Callbacks arrive on background threads.
 */
public final class LinkSessionManager implements Closeable {

	public static final int DEFAULT_PORT = 47650;
	public static final int MAX_FAVOURITES = 6;
	static final int PING_SECONDS = 30;
	static final int RECONNECT_SECONDS = 30;
	static final int DEFAULT_INVITE_MINUTES = 30;
	/** One frame carries at most 16381 bytes; longer texts are split. */
	static final int MAX_CHUNK_BYTES = 16000;
	/** Pieces of a file that travel together through the server: as many as one of its chunks holds */
	private static final int FILE_PIECES_TOGETHER = 5;
	static final int REQUEST_TIMEOUT_SECONDS = 120;

	/** The connection broke without a goodbye. */
	public static final String NOTICE_LOST = "lost";
	/** We used an invite and the other person did not accept us. */
	public static final String NOTICE_NOT_ACCEPTED = "not_accepted";
	/** A contact we already had came back with a new invite: same key, same chat. */
	public static final String NOTICE_REUNITED = "reunited";

	/** Two connections made at the same moment by the two sides: within this time only one is kept, the same on both. */
	private static final int TWIN_MILLIS = 5000;
	private static final int REDIAL_CONNECT_MILLIS = 4000;
	/** An address of a home network answers at once or is not here; used when there is also the server to try */
	private static final int REDIAL_LAN_MILLIS = 1500;
	private static final int MAX_ADDRESSES = 6;
	/** Places where a contact was once and never answered us: a phone that moves would fill the list with them */
	private static final int MAX_UNTRIED = 2;
	/** Who made the invite looks at the server every 12 seconds at most */
	private static final int JOIN_SERVER_MILLIS = 40000;
	/** The same when the server has not seen them lately: who waits there asks at least this often */
	private static final int JOIN_NOBODY_MILLIS = 15000;
	/** What a user name of the SCPT Link Server looks like */
	public static final String USERNAME = "[A-Za-z0-9][A-Za-z0-9._-]{2,23}";

	/** What the window listens to. */
	public interface Events {
		/** Connection state of a contact (or its queue) changed. */
		default void stateChanged(LinkContact contact) {
		}

		/** The list of contacts, or a name, an address or the verified mark changed. */
		default void contactsChanged() {
		}

		default void messageReceived(LinkContact contact, String text, long timeMillis) {
		}

		/**
		 * The texts and files told up to now should be safe on disk when this returns: who sent them is about to be told that they arrived,
		 * or the server to delete its copy. An exception = they are not: nothing is confirmed, and it is asked again. Never on the screen thread.
		 */
		default void messagesStored() {
		}

		/** The server is being asked for what waits there (true), and the answer has come or not (false): only when somebody looks */
		default void checking(boolean now, boolean worked) {
		}

		/** The contact deleted a text of theirs: {@code tag} is {@link LinkSessionManager#textTag}. */
		default void messageDeleted(LinkContact contact, byte[] tag) {
		}

		/** The contact started or stopped typing. */
		default void typing(LinkContact contact, boolean typing) {
		}

		/** Bytes moved of a file (done 0 = it starts); {@code incoming} false for a file we send. */
		default void fileProgress(LinkContact contact, int id, boolean incoming, String name, long done, long total) {
		}

		/** A file ended: {@code data} is it, or null with {@code error} one of the {@code LinkFiles.ERR_*} codes. */
		default void fileFinished(LinkContact contact, int id, boolean incoming, String name, byte[] data, String error, long timeMillis) {
		}

		/** Someone used an invite of ours: accept or reject it (rejecting burns the invite). */
		default void contactRequest(ContactRequest request) {
		}

		/** Somebody found us by our user name and invites us: {@link LinkSessionManager#acceptNamed} or {@link LinkSessionManager#declineNamed} */
		default void namedInvite(NamedInvite invite) {
		}

		/**
		 * An invite that was waiting (see {@link LinkSessionManager#waitForInviter}) is not any more: it was used ({@code problem} null; the
		 * contact is null for a group), or it is of no use.
		 */
		default void joinEnded(LinkWaitingJoin join, LinkContact contact, Exception problem) {
		}

		/** The router was asked to open the port: {@code publicAddress} may be null (opened, address unknown); {@code ok} false = failed. */
		default void upnpResult(boolean ok, String publicAddress) {
		}

		/** The list of group chats changed (one was added or removed). */
		default void groupsChanged() {
		}

		/** A group has news ({@code added} events, 0 when only our own action changed it). */
		default void groupUpdated(String groupIdHex, int added) {
		}

		/** Somebody asks a member of ours to let them into a group: the user decides ({@link LinkGroups#acceptJoin}). */
		default void groupJoinOffer(LinkGroups.JoinOffer offer) {
		}

		/** Something happened with a contact: one of the {@code NOTICE_*} codes (the window has the words for them). */
		default void notice(LinkContact contact, String code) {
		}

		/** What {@link #serverStatus} says has changed */
		default void serverStatusChanged() {
		}

		/** This PC has another address than last time ({@code publicOne}: the one on the internet): who has the old one cannot call us. */
		default void ownAddressChanged(String before, String now, boolean publicOne) {
		}

		/** A device of this network calls again and again, and is not in our list (an old invite, a contact deleted or never accepted) */
		default void unknownCaller(String host) {
		}

		/** Something the user should know (connection lost, listener problem...). */
		default void problem(String message) {
		}

		/** A contact announced a new name for itself (the old one was not empty) */
		default void profileChanged(LinkContact contact, String oldName, String newName) {
		}
	}

	/** An invite that came through the server, for our user name. The user name is theirs alone on that server; the display name is what they say. */
	public static final class NamedInvite {
		private final String from;
		private final String username;
		private final String name;
		private final String text;
		private final LinkInvite invite;

		NamedInvite(String from, String username, String name, String text, LinkInvite invite) {
			this.from = from;
			this.username = username;
			this.name = name;
			this.text = text;
			this.invite = invite;
		}

		public String username() {
			return username;
		}

		public String name() {
			return name;
		}

		/** The id the contact will have */
		public String contactId() {
			return LinkContact.hex(invite.fingerprint());
		}

		public boolean isExpired() {
			return invite.isExpired(System.currentTimeMillis() / 1000);
		}
	}

	/** A person who used one of our invites and waits to be accepted; compare the safety number first. */
	public final class ContactRequest {
		private final LinkConnection connection;
		private final CountDownLatch answered = new CountDownLatch(1);
		private volatile boolean accepted;
		private volatile String name = "";
		private volatile boolean viaServer;
		private final long until = System.currentTimeMillis() + REQUEST_TIMEOUT_SECONDS * 1000L;

		private final PendingInvite invite;

		ContactRequest(LinkConnection connection, PendingInvite invite) {
			this.connection = connection;
			this.invite = invite;
		}

		/** The invite was made to work through the SCPT Link Server too */
		public boolean byServer() {
			return invite.invite.server() != null;
		}

		/** The user name the invite was sent to, or empty */
		public String invitedName() {
			return invite.invitedName;
		}

		public String safetyNumber() {
			return LinkSessionManager.this.safetyNumber(SecureLink.fingerprint(connection.session().peerStatic()));
		}

		/** The id the contact will have if accepted */
		public String contactId() {
			return LinkContact.hex(SecureLink.fingerprint(connection.session().peerStatic()));
		}

		public String remoteAddress() {
			return connection.remoteAddress();
		}

		/** Too late to accept: the other side was let go, and the invite is used up */
		public boolean isExpired() {
			return System.currentTimeMillis() >= until;
		}

		public void accept(String contactName) {
			accept(contactName, false);
		}

		/** @param useServer whether this chat may use the SCPT Link Server (off = pure peer to peer) */
		public void accept(String contactName, boolean useServer) {
			name = contactName == null ? "" : contactName.trim();
			viaServer = useServer;
			accepted = true;
			answered.countDown();
		}

		public void reject() {
			answered.countDown();
		}
	}

	private static final class PendingInvite {
		final LinkInvite invite;
		volatile String invitedName = "";
		/** Why nobody could come through the server, or null */
		volatile String serverProblem;
		volatile boolean codeNeeded;

		PendingInvite(LinkInvite invite) {
			this.invite = invite;
		}
	}

	/** What a listener candidate stands for. */
	private static final class Tag {
		final PendingInvite invite;
		final LinkContact contact;
		final boolean previous;

		Tag(PendingInvite invite, LinkContact contact, boolean previous) {
			this.invite = invite;
			this.contact = contact;
			this.previous = previous;
		}
	}

	/** A file arriving: the bytes so far, checked against the SHA-256 of the header at the end. */
	private static final class Incoming {
		final LinkFiles.Meta meta;
		final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		long reported;

		Incoming(LinkFiles.Meta meta) {
			this.meta = meta;
		}
	}

	private final class Session {
		final LinkContact contact;
		final LinkConnection connection;
		final boolean initiator;
		final long startedAt = System.currentTimeMillis();
		/** When the last frame came: a line can be dead without saying so */
		volatile long heardAt = startedAt;
		/** The contact answers a ping that asks for it (see {@link #probe}) */
		volatile boolean answersPings;
		/** Empty pings that came: the answers to ours */
		volatile int pongs;
		volatile boolean closing;
		/** Given back because nobody writes, by us or by the contact */
		volatile boolean resting;
		private volatile long restingSince;
		/** When somebody last did something on it, and when it last carried anything else that matters */
		volatile long usedAt;
		volatile long syncedAt = startedAt;
		volatile int sending;
		/** The other side has accepted us and has the key: only now something can be sent. */
		volatile boolean ready;
		/** Names this session on both sides. */
		final byte[] tag;
		/** Texts sent and not confirmed yet; guarded by itself, like the count of frames. */
		final List<LinkContact.Sent> unacked = new ArrayList<LinkContact.Sent>();
		int txCount;
		final Object sendLock = new Object();
		final LinkContact.Came came;
		/** The contact said its level, or showed that its version never does. Until then nobody knows if it confirms the texts it gets. */
		private volatile boolean levelKnown;
		/** The contact knows letters: texts travel with their id, and can also be left at the server */
		volatile boolean letters;
		/** An old version: what it got will never be known. */
		volatile boolean neverConfirms;
		volatile boolean ackWaiting;
		/** What came could not be saved, and it will be tried again */
		volatile boolean storeAgain;
		/** Another line took its place: it hands over nothing more */
		volatile boolean over;
		private boolean settled;
		/** The line whose place this one took, until it is settled */
		private volatile Session before;
		private final java.util.ArrayDeque<Runnable> replies = new java.util.ArrayDeque<Runnable>();
		private boolean replying;
		final Map<Integer, Incoming> incoming = new HashMap<Integer, Incoming>();
		/** The profile picture on its way: the hash the contact announced, the bytes so far. */
		byte[] picHash;
		byte[] picBuf;
		int picGot;

		Session(LinkContact contact, LinkConnection connection, boolean initiator) {
			this.contact = contact;
			this.connection = connection;
			this.initiator = initiator;
			try {
				this.tag = Arrays.copyOf(sha256(connection.session().continuityKey()), 8);
			} catch (CryptoException e) {
				throw new IllegalStateException(e); // only before the end of the handshake
			}
			this.came = new LinkContact.Came(tag);
		}

		/** Something passed: who writes keeps the line, the rest only for the time it takes */
		void passed(int type) {
			switch (type) {
			case SecureLink.TYPE_TEXT:
			case SecureLink.TYPE_NOTE:
			case SecureLink.TYPE_TYPING:
			case SecureLink.TYPE_FILE_META:
			case SecureLink.TYPE_FILE_CHUNK:
				usedAt = System.currentTimeMillis();
				break;
			case SecureLink.TYPE_DELETE: // phones also say this way that they are looked at, and what was read
			case SecureLink.TYPE_GROUP:
			case SecureLink.TYPE_PROFILE_PIC:
			case SecureLink.TYPE_PROFILE_GET:
				syncedAt = System.currentTimeMillis();
				break;
			default:
				break;
			}
		}

		/** Work that answers the other side, one piece at a time and in order, never in the thread that reads (two that wait to write would not read) */
		void reply(Runnable work) {
			synchronized (replies) {
				replies.add(work);
				if (replying) {
					return;
				}
				replying = true;
			}
			try {
				executor.execute(this::replyLoop);
			} catch (java.util.concurrent.RejectedExecutionException e) {
				// closing
			}
		}

		private void replyLoop() {
			while (true) {
				Runnable next;
				synchronized (replies) {
					next = replies.poll();
					if (next == null) {
						replying = false;
						return;
					}
				}
				next.run();
			}
		}

		void close(boolean notifyPeer) {
			close(notifyPeer, new byte[0], 1);
		}

		/** Nobody writes: the line is given back, and both know that the other is still there */
		void rest() {
			restingSince = System.currentTimeMillis();
			resting = true;
			close(true, new byte[] { 1 }, 10); // through the server a goodbye takes its time
		}

		private void close(boolean notifyPeer, byte[] goodbye, int seconds) {
			closing = true;
			if (notifyPeer) {
				try {
					// on a line that is dead without saying so the write would wait for minutes: a second is enough for a goodbye
					executor.submit(() -> {
						connection.send(SecureLink.TYPE_CLOSE, goodbye);
						return null;
					}).get(seconds, TimeUnit.SECONDS);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				} catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException
						| java.util.concurrent.RejectedExecutionException ignored) {
					// the peer will see the connection drop
				}
			}
			try {
				connection.close();
			} catch (IOException ignored) {
				// already closed
			}
		}
	}

	private static final SecureRandom RANDOM = new SecureRandom();

	private final Identity me;
	private final byte[] myFingerprint;
	private final LinkStore store;
	private final LinkStore.State state;
	private final Events events;
	private final LinkGroups groups;
	private final LinkListener listener;
	private final Object lock = new Object();
	private final Map<String, PendingInvite> invites = new LinkedHashMap<String, PendingInvite>();
	private final Object closeLock = new Object();
	/** Closing: see {@link #stopTaking} */
	private volatile boolean deaf;
	private final Map<String, Session> sessions = new LinkedHashMap<String, Session>();
	private final Set<String> dialing = new HashSet<String>();
	private final ExecutorService executor = Executors.newCachedThreadPool(daemons("SCPT-Link worker"));
	private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(daemons("SCPT-Link timer"));
	/** Invites by name already shown: the server gives them again until they are answered */
	private final Set<String> namedSeen = java.util.Collections.synchronizedSet(new HashSet<String>());
	private volatile boolean closed;
	/** After {@link #close} nothing is written: another manager may already use the same files. */
	private volatile boolean sealed;
	private volatile LinkUpnp upnp;
	private final LinkMail mail = new LinkMail(this);
	private final LinkDemand demand = new LinkDemand(this);
	private final LinkJoins joins;
	/** Who waits at the server for somebody to use an invite sleeps on it: a phone awake for a moment looks at once */
	private final Object inviteBell = new Object();
	private volatile boolean attentive = true;

	/**
	 * Loads the contacts, starts listening and connecting.
	 *
	 * @param bindAddress null = every interface; tests use 127.0.0.1
	 * @param port        -1 = the saved port, 0 = any free one (tests)
	 */
	public LinkSessionManager(Identity me, File storeFile, String bindAddress, int port, Events events)
			throws IOException, CryptoException {
		this.me = me;
		this.myFingerprint = SecureLink.fingerprint(SecureLink.staticKey(me));
		this.events = events;
		this.store = new LinkStore(storeFile, me);
		this.state = store.load();
		this.joins = new LinkJoins(this, state.joins);
		loadInvites();
		this.listener = new LinkListener(me, new LinkListener.Candidates() {
			@Override
			public List<SecureLink.Candidate> current() {
				return candidates();
			}
		}, bindAddress, port < 0 ? state.listenPort : port, new LinkListener.Handler() {
			@Override
			public void accepted(final LinkConnection connection, final SecureLink.Candidate matched) {
				strangers.remove(connection.remoteHost());
				executor.execute(() -> onAccepted(connection, matched));
			}

			@Override
			public void unknown(String host) {
				onStranger(host);
			}
		});
		listener.start();
		try {
			this.groups = new LinkGroups(me, new File(storeFile.getAbsoluteFile().getParentFile(), "link-groups.scpt"), this, events);
		} catch (IOException e) {
			closeQuietly(listener); // the port is free for the next try
			scheduler.shutdownNow();
			executor.shutdownNow();
			throw e;
		}
		scheduler.scheduleWithFixedDelay(this::pingAll, PING_SECONDS, PING_SECONDS, TimeUnit.SECONDS);
		scheduler.scheduleWithFixedDelay(this::reconnectAll, 1, RECONNECT_SECONDS, TimeUnit.SECONDS);
		LinkServerClient server = serverClient();
		if (server != null) {
			server.trustFastPath(state.serverFast);
		}
		mail.start(scheduler);
		scheduler.schedule(() -> run(this::serverTick), 400, TimeUnit.MILLISECONDS);
		scheduler.scheduleWithFixedDelay(() -> run(this::serverTickIfDue), 5, SERVER_LOOK_SECONDS, TimeUnit.SECONDS);
		scheduler.scheduleWithFixedDelay(() -> run(this::demandRound), 2, 2, TimeUnit.SECONDS);
		scheduler.scheduleWithFixedDelay(() -> noteOwnAddress(LinkNet.primaryAddress(), false), 0, OWN_ADDRESS_SECONDS, TimeUnit.SECONDS);
		if (state.upnp) {
			startUpnp();
		}
		List<PendingInvite> open;
		synchronized (lock) {
			open = new ArrayList<PendingInvite>(invites.values());
		}
		for (PendingInvite p : open) {
			waitForGuest(p);
		}
		scheduler.scheduleWithFixedDelay(() -> run(joins::round), 1, 3, TimeUnit.SECONDS);
	}

	/** The invites made before the app was closed: who got one can still use it */
	private void loadInvites() {
		long now = System.currentTimeMillis() / 1000;
		for (Map.Entry<String, String> e : state.invites.entrySet()) {
			try {
				PendingInvite p = new PendingInvite(LinkInvite.parse(e.getKey()));
				p.invitedName = e.getValue();
				if (!p.invite.isExpired(now) && Arrays.equals(p.invite.fingerprint(), myFingerprint)) {
					invites.put(LinkContact.hex(p.invite.secret()), p);
				}
			} catch (CryptoException damaged) {
				// it cannot be used
			}
		}
	}

	/** The caller holds the lock */
	private void noteInvites() {
		long now = System.currentTimeMillis() / 1000;
		state.invites.clear();
		for (PendingInvite p : invites.values()) {
			if (!p.invite.isExpired(now)) {
				state.invites.put(p.invite.toText(), p.invitedName);
			}
		}
	}

	private void waitForGuest(final PendingInvite pending) {
		if (pending.invite.isBehindNat()) {
			executor.execute(() -> waitAtRelay(pending));
		} else if (pending.invite.server() != null && pending.invite.server().equals(serverUrl())) {
			executor.execute(() -> waitAtServer(pending));
		}
	}

	boolean isClosed() {
		return closed;
	}

	/**
	 * From now on texts and files that come are neither handed over nor confirmed: who sent them, or the server, keeps them for the next
	 * time. What was handed over before is all out when this returns, and can be saved.
	 */
	public void stopTaking() {
		deaf = true;
		for (LinkContact c : contacts()) {
			if (c.holdArriving()) { // one that was being handed over ends first
				c.arriving.unlock();
			}
		}
	}

	boolean takesNothing() {
		return deaf;
	}

	/** How many invites of ours can still be used */
	public int openInvites() {
		long now = System.currentTimeMillis() / 1000;
		int n = 0;
		synchronized (lock) {
			for (PendingInvite p : invites.values()) {
				n += p.invite.isExpired(now) ? 0 : 1;
			}
		}
		return n;
	}

	private static final int OWN_ADDRESS_SECONDS = 60;
	/** Calls refused in a row before it is told: a contact whose key is one step behind fails once and then gets in */
	static final int STRANGER_CALLS = 3;
	private static final int MAX_STRANGERS = 100;
	/** Address to calls refused since it last got in; told once */
	private final Map<String, Integer> strangers = new java.util.concurrent.ConcurrentHashMap<String, Integer>();

	/** Only for the network we are in: from the internet anybody can knock */
	private void onStranger(String host) {
		if (closed || host.indexOf(':') >= 0 || LinkNet.isPublicV4(host) || (strangers.size() >= MAX_STRANGERS && !strangers.containsKey(host))) {
			return;
		}
		if (strangers.merge(host, 1, Integer::sum) == STRANGER_CALLS) {
			events.unknownCaller(host);
		}
	}

	/**
	 * Remembers an address of this PC; when it is not the one of last time the window is told and everybody is called at once: a
	 * contact whose address did not change learns the new one from that call.
	 */
	void noteOwnAddress(String address, boolean publicOne) {
		if (closed || address == null || address.isEmpty() || (publicOne && !LinkNet.isPublicV4(address))) {
			return;
		}
		String before;
		synchronized (lock) {
			before = publicOne ? state.ownPublic : state.ownLocal;
			if (address.equals(before)) {
				return;
			}
			if (publicOne) {
				state.ownPublic = address;
			} else {
				state.ownLocal = address;
			}
		}
		persist();
		if (!before.isEmpty()) {
			events.ownAddressChanged(before, address, publicOne);
			reconnectAll();
		}
	}

	boolean isSealed() {
		return sealed;
	}

	private static ThreadFactory daemons(final String name) {
		return new ThreadFactory() {
			@Override
			public Thread newThread(Runnable r) {
				Thread t = new Thread(r, name);
				t.setDaemon(true);
				return t;
			}
		};
	}

	// ------------------------------------------------------------------------------------------- queries

	/** The group chats of this installation. */
	public LinkGroups groups() {
		return groups;
	}

	ExecutorService executor() {
		return executor;
	}

	ScheduledExecutorService scheduler() {
		return scheduler;
	}

	Proxy proxyOrNull() {
		return proxy();
	}

	/** Sends one frame on the live session of a contact; fails if it is not connected. */
	void sendFrame(LinkContact contact, int type, byte[] data) throws IOException {
		Session session;
		synchronized (lock) {
			session = sessions.get(contact.id());
		}
		if (session == null || !session.ready) {
			throw new IOException("Not connected");
		}
		try {
			session.connection.send(type, data);
		} catch (CryptoException e) {
			throw new IOException(e.getMessage(), e);
		}
	}

	public int listenPort() {
		return listener.port();
	}

	public List<LinkContact> contacts() {
		synchronized (lock) {
			return new ArrayList<LinkContact>(state.contacts);
		}
	}

	public String myFingerprintHex() {
		return LinkContact.hex(myFingerprint);
	}

	public String safetyNumber(LinkContact contact) {
		return safetyNumber(contact.fingerprint());
	}

	private String safetyNumber(byte[] peerFingerprint) {
		return SecureLink.safetyNumber(myFingerprint, peerFingerprint);
	}

	public String relay() {
		synchronized (lock) {
			return state.relay;
		}
	}

	public String socksProxy() {
		synchronized (lock) {
			return state.socksProxy;
		}
	}

	public boolean upnpEnabled() {
		synchronized (lock) {
			return state.upnp;
		}
	}

	/** The public address of the router when UPnP opened the port and it told it, else null. */
	public String publicAddress() {
		LinkUpnp u = upnp;
		return u == null || u.externalAddress() == null ? null : u.externalAddress() + ":" + u.externalPort();
	}

	/** Asks the router to open the listening port (in the background), then keeps the lease alive. */
	private void startUpnp() {
		executor.execute(() -> {
			try {
				LinkUpnp opened = LinkUpnp.open(listener.port());
				upnp = opened;
				events.upnpResult(true, opened.externalAddress());
				noteOwnAddress(opened.externalAddress(), true);
				scheduler.scheduleWithFixedDelay(() -> {
					try {
						opened.renew(listener.port());
					} catch (IOException e) {
						events.upnpResult(false, null);
					}
				}, 30, 30, TimeUnit.MINUTES);
			} catch (IOException e) {
				events.upnpResult(false, null);
			}
		});
	}

	public int savedPort() {
		synchronized (lock) {
			return state.listenPort;
		}
	}

	// ------------------------------------------------------------------------------------------ settings

	/** Saved for the next time the window opens; a changed relay or proxy applies at once. */
	public void saveSettings(int listenPort, String relay, String socksProxy, boolean useUpnp) {
		boolean start;
		synchronized (lock) {
			start = useUpnp && !state.upnp && upnp == null;
			state.upnp = useUpnp;
			state.listenPort = listenPort;
			state.relay = relay == null ? "" : relay.trim();
			state.socksProxy = socksProxy == null ? "" : socksProxy.trim();
		}
		persist();
		if (start) {
			startUpnp();
		} else if (!useUpnp && upnp != null) {
			LinkUpnp old = upnp;
			upnp = null;
			executor.execute(old::close);
		}
	}

	private Proxy proxy() {
		String text;
		synchronized (lock) {
			text = state.socksProxy;
		}
		Object[] hp = LinkNet.splitAddress(text);
		return hp == null ? null : new Proxy(Proxy.Type.SOCKS, InetSocketAddress.createUnresolved((String) hp[0], (Integer) hp[1]));
	}

	// ------------------------------------------------------------------------------------------- invites

	/**
	 * A new invite. With {@code viaRelay} (needs a relay in the settings) it names the relay and both sides connect out to
	 * it, for when this PC cannot be reached; otherwise it lists {@code extraHints} (what the user typed, such as the
	 * public address) and the addresses found on this PC.
	 */
	public LinkInvite createInvite(boolean viaRelay, List<String> extraHints, int validMinutes) {
		return createInvite(viaRelay, extraHints, validMinutes, false);
	}

	/**
	 * @param viaServer the inviter also waits at the SCPT Link Server of the settings, so the invite works from any network; the server
	 *                  sees that two apps meet, their addresses while they do, and nothing of what they say. Not together with a relay.
	 */
	public LinkInvite createInvite(boolean viaRelay, List<String> extraHints, int validMinutes, boolean viaServer) {
		List<String> hints = new ArrayList<String>();
		boolean behindNat = viaRelay && !relay().isEmpty();
		if (behindNat) {
			hints.add(relay());
		} else {
			hints.addAll(extraHints);
			String mapped = publicAddress();
			if (mapped != null && !hints.contains(mapped)) {
				hints.add(mapped);
			}
			for (String local : LinkNet.localHints(listener.port())) {
				if (!hints.contains(local)) {
					hints.add(local);
				}
			}
		}
		boolean atServer = viaServer && !behindNat && serverEnabled();
		while (hints.size() > (atServer ? 7 : 8)) {
			hints.remove(hints.size() - 1);
		}
		if (atServer) {
			hints.add(LinkInvite.serverHint(serverUrl()));
		}
		byte[] secret = new byte[LinkInvite.SECRET_BYTES];
		RANDOM.nextBytes(secret);
		long expires = System.currentTimeMillis() / 1000 + 60L * Math.max(1, validMinutes);
		final PendingInvite pending = new PendingInvite(new LinkInvite(behindNat, expires, myFingerprint, secret, hints));
		synchronized (lock) {
			invites.put(LinkContact.hex(secret), pending);
		}
		persist();
		waitForGuest(pending);
		return pending.invite;
	}

	/** Why nobody can use this invite through the server now (access code, no network...), or null when all is well */
	public String serverProblem(LinkInvite invite) {
		synchronized (lock) {
			PendingInvite p = invites.get(LinkContact.hex(invite.secret()));
			return p == null ? null : p.serverProblem;
		}
	}

	/** The server refuses this invite because our access code is missing or wrong: {@link #setServerCode} */
	public boolean serverNeedsCode(LinkInvite invite) {
		synchronized (lock) {
			PendingInvite p = invites.get(LinkContact.hex(invite.secret()));
			return p != null && p.codeNeeded;
		}
	}

	/** True for a failure (or its cause) that only the right access code of the server can solve */
	public static boolean isCodeNeeded(Throwable failure) {
		for (Throwable t = failure; t != null; t = t.getCause()) {
			if (t instanceof ServerException && "access_code".equals(((ServerException) t).code())) {
				return true;
			}
		}
		return false;
	}

	/** Changes only the access code of the server; invites that wait use it at their next look */
	public void setServerCode(String code) {
		saveServerSettings(serverUrl(), code, serverUsername(), serverShareAddress());
	}

	/**
	 * Invites somebody by the user name they have at the SCPT Link Server: the invite is encrypted for them and left there; they get it
	 * within a minute, if their chat is open. Both need a user name. Blocks: not for the screen thread.
	 *
	 * @throws ServerException with code {@code unknown_user}, {@code no_name}, {@code own_name}, {@code old_server}, or what the server says
	 */
	public LinkInvite inviteByName(String who, int validMinutes) throws IOException, CryptoException {
		String wanted = who == null ? "" : who.trim();
		LinkServerClient server = serverClient();
		if (server == null || serverUsername().isEmpty()) {
			throw new ServerException(0, "no_name", "Choose a user name in the server settings first");
		}
		if (!wanted.matches(USERNAME)) {
			throw new ServerException(0, "unknown_user", "Nobody has that name");
		}
		String status = serverCheck(); // the server must know us before it answers
		if (!"ok".equals(status)) {
			if (SERVER_CLOSED.equals(status)) {
				throw new ServerException(401, "access_code", "A valid access code is needed");
			}
			server.lookup(serverIdentity(), wanted); // the same refusal, with its code
			throw new IOException(status);
		}
		ServerIdentity id = serverIdentity();
		LinkServerClient.Found found = lookupName(server, id, wanted);
		if (!found.found) {
			throw new ServerException(0, "unknown_user", "Nobody has that name");
		}
		if (found.handle.equals(id.handle())) {
			throw new ServerException(0, "own_name", "That is your own name");
		}
		LinkInvite invite = createInvite(false, new ArrayList<String>(), validMinutes, true);
		synchronized (lock) {
			PendingInvite p = invites.get(LinkContact.hex(invite.secret()));
			if (p != null) {
				p.invitedName = found.username;
			}
		}
		persist();
		try {
			long left = invite.expiresAtSeconds() - System.currentTimeMillis() / 1000;
			server.invite(id, found.handle, ServerInvite.seal(id.handle(), found.handle, found.key, invite.toText()), Math.max(60, Math.min(86400, left)));
			return invite;
		} catch (IOException | CryptoException | RuntimeException e) {
			cancelInvite(invite);
			if (e instanceof ServerException && "not_found".equals(((ServerException) e).code())) {
				throw new ServerException(404, "old_server", "The server is too old for invites by name");
			}
			throw e;
		}
	}

	private static LinkServerClient.Found lookupName(LinkServerClient server, ServerIdentity id, String name) throws IOException {
		try {
			return server.lookup(id, name);
		} catch (ServerException e) {
			String lower = name.toLowerCase(java.util.Locale.ROOT);
			if (!"bad_request".equals(e.code()) || lower.equals(name)) {
				throw e;
			}
			return server.lookup(id, lower); // a server before 0.1.3
		}
	}

	/** Joins who invited us by name; blocks, like {@link #acceptInvite} */
	public LinkContact acceptNamed(NamedInvite invite) throws IOException, CryptoException {
		LinkContact contact = acceptInvite(invite.text, true);
		declineNamed(invite); // used: it must not come again
		return contact;
	}

	/** Forgets an invite by name; who sent it is not told */
	public void declineNamed(final NamedInvite invite) {
		final LinkServerClient server = serverClient();
		if (server != null && !closed) {
			executor.execute(() -> {
				try {
					server.inviteDone(serverIdentity(), invite.from);
				} catch (IOException e) {
					// it expires there by itself, and this session does not show it twice
				}
			});
		}
	}

	private void onNamedInvites(ServerIdentity id, List<LinkServerClient.WaitingInvite> waiting) {
		for (LinkServerClient.WaitingInvite w : waiting) {
			if (!namedSeen.add(w.from + w.blob)) {
				continue;
			}
			String text = ServerInvite.open(id, w.from, w.blob);
			try {
				LinkInvite invite = LinkInvite.parse(text);
				NamedInvite named = new NamedInvite(w.from, w.username, cleanName(w.name), text, invite);
				if (named.isExpired() || !w.username.matches(USERNAME) || Arrays.equals(invite.fingerprint(), myFingerprint)) {
					declineNamed(named);
				} else {
					events.namedInvite(named);
				}
			} catch (CryptoException e) {
				// not for us, or damaged: nothing to show
			}
		}
	}

	public void cancelInvite(LinkInvite invite) {
		synchronized (lock) {
			invites.remove(LinkContact.hex(invite.secret()));
		}
		persist();
	}

	/** True while nobody has used the invite and it has not expired. */
	public boolean isPending(LinkInvite invite) {
		synchronized (lock) {
			PendingInvite p = invites.get(LinkContact.hex(invite.secret()));
			return p != null && !p.invite.isExpired(System.currentTimeMillis() / 1000);
		}
	}

	private boolean consume(PendingInvite pending) {
		boolean good;
		synchronized (lock) {
			good = invites.remove(LinkContact.hex(pending.invite.secret())) != null && !pending.invite.isExpired(System.currentTimeMillis() / 1000);
		}
		persist(); // used once, also if the app is closed right now
		return good;
	}

	private List<SecureLink.Candidate> candidates() {
		List<SecureLink.Candidate> list = new ArrayList<SecureLink.Candidate>();
		long now = System.currentTimeMillis() / 1000;
		synchronized (lock) {
			for (PendingInvite p : invites.values()) {
				if (!p.invite.isExpired(now)) {
					list.add(new SecureLink.Candidate(p.invite.secret(), null, new Tag(p, null, false)));
				}
			}
			for (LinkContact c : state.contacts) {
				byte[] latest = c.latestKeyCopy();
				byte[] previous = c.previousKeyCopy();
				if (latest != null) {
					list.add(new SecureLink.Candidate(latest, c.peerStatic(), new Tag(null, c, false)));
				}
				if (previous != null) {
					list.add(new SecureLink.Candidate(previous, c.peerStatic(), new Tag(null, c, true)));
				}
			}
		}
		return list;
	}

	/** The inviter behind a NAT: waits at the relay until somebody comes with the same token, or the invite is gone. */
	private void waitAtRelay(PendingInvite pending) {
		Object[] hp = LinkNet.splitAddress(pending.invite.hints().isEmpty() ? "" : pending.invite.hints().get(0));
		while (hp != null && !closed && isPending(pending.invite)) {
			try {
				SecureLink link = SecureLink.responder(me, candidates());
				LinkConnection connection = LinkDialer.meetViaRelay((String) hp[0], (Integer) hp[1], pending.invite.relayToken(),
						link, proxy());
				onAccepted(connection, link.matched());
			} catch (IOException | CryptoException e) {
				sleep(5000);
			}
		}
	}

	/**
	 * The inviter at the SCPT Link Server: looks now and then whether somebody came to the room of the invite (short calls, so that an
	 * invite that lasts a day does not keep the server busy), and only then the two really meet there.
	 */
	private void waitAtServer(PendingInvite pending) {
		long started = System.currentTimeMillis();
		byte[] token = pending.invite.relayToken();
		while (!closed && isPending(pending.invite)) {
			LinkServerClient server = serverClient();
			if (server == null) {
				return; // the server was switched off meanwhile: only the direct ways are left
			}
			if (keepOut()) {
				pending.codeNeeded = true;
				pending.serverProblem = SERVER_CLOSED;
				sleep(1000);
				continue;
			}
			try {
				boolean here = server.pipePoll(token, 1, 0, 0).peerPresent;
				pending.serverProblem = null;
				pending.codeNeeded = false;
				if (here) {
					SecureLink link = SecureLink.responder(me, candidates());
					LinkConnection guest;
					meetings.incrementAndGet();
					try {
						guest = LinkDialer.meetViaServer(server, token, 1, link);
					} finally {
						meetings.decrementAndGet();
					}
					onAccepted(guest, link.matched());
				}
			} catch (IOException e) {
				if (isCodeNeeded(e)) {
					serverFailed(e);
					continue;
				}
				pending.codeNeeded = false;
				pending.serverProblem = e.getMessage() == null ? e.toString() : e.getMessage();
			} catch (CryptoException e) {
				// who came does not know the secret of the invite
			}
			synchronized (inviteBell) { // the server believes that we are there for 40 seconds after each look
				try {
					inviteBell.wait(System.currentTimeMillis() - started < 15 * 60000L ? 3000 : attentive ? 12000 : 30000);
				} catch (InterruptedException e) {
					return; // closing
				}
			}
		}
	}

	// -------------------------------------------------------------------------- joining and incoming calls

	/**
	 * Uses an invite somebody sent: connects (blocking, run it off the UI thread), checks the key against the fingerprint in
	 * the invite and adds the contact. Compare the safety number with them afterwards.
	 */
	public LinkContact acceptInvite(String text) throws IOException, CryptoException {
		return acceptInvite(text, false);
	}

	/** @param useServer whether this chat may use the SCPT Link Server (off = pure peer to peer) */
	public LinkContact acceptInvite(String text, boolean useServer) throws IOException, CryptoException {
		LinkInvite invite = LinkInvite.parse(text);
		if (invite.isExpired(System.currentTimeMillis() / 1000)) {
			throw new CryptoException("The invite has expired");
		}
		if (Arrays.equals(invite.fingerprint(), myFingerprint)) {
			throw new CryptoException("This is your own invite");
		}
		if (invite.hints().isEmpty()) {
			throw new CryptoException("The invite has no address to connect to");
		}
		Exception last = null;
		LinkTrouble trouble = null;
		for (String hint : invite.hints()) {
			Object[] hp = LinkInvite.isServerHint(hint) ? null : LinkNet.splitAddress(hint);
			if (hp == null || (useServer && serverEnabled() && invite.server() != null && LinkTrouble.isElsewhere((String) hp[0]) && proxy() == null)) {
				continue; // an address of another home network would only be a wait: the server is the way
			}
			SecureLink link = SecureLink.firstContact(me, invite.secret(), invite.fingerprint());
			LinkConnection connection;
			try {
				connection = invite.isBehindNat()
						? LinkDialer.meetViaRelay((String) hp[0], (Integer) hp[1], invite.relayToken(), link, proxy())
						: invite.server() == null || !useServer ? LinkDialer.connect((String) hp[0], (Integer) hp[1], link, proxy())
						: LinkDialer.connect((String) hp[0], (Integer) hp[1], link, proxy(), REDIAL_CONNECT_MILLIS); // there is another way: no long waits
			} catch (IOException | CryptoException e) {
				last = e;
				if (!invite.isBehindNat()) {
					trouble = LinkTrouble.worse(trouble, LinkTrouble.of(e, (String) hp[0], !(e instanceof LinkDialer.UnreachableException), proxy() != null));
				}
				continue;
			}
			return joined(connection, invite, hint, useServer);
		}
		if (useServer && invite.server() != null) {
			return joinViaServer(invite);
		}
		throw new LinkTrouble.JoinException(trouble, last);
	}

	private LinkContact joinViaServer(LinkInvite invite) throws IOException {
		LinkServerClient server = serverClient();
		if (server == null || !serverUrl().equals(invite.server())) {
			// never to an address that comes from the invite: which server to trust is the choice of who uses it
			throw new LinkTrouble.JoinException(LinkTrouble.OTHER_SERVER, null);
		}
		int patience;
		try {
			patience = server.pipePoll(invite.relayToken(), 0, 0, 0).peerPresent ? JOIN_SERVER_MILLIS : JOIN_NOBODY_MILLIS; // a wrong access code shows here, before the wait
		} catch (IOException e) {
			throw new LinkTrouble.JoinException(LinkTrouble.SERVER_PROBLEM, e);
		}
		try {
			return joined(LinkDialer.meetViaServer(server, invite.relayToken(), 0, SecureLink.firstContact(me, invite.secret(), invite.fingerprint()), patience),
					invite, null, true);
		} catch (IOException e) {
			throw new LinkTrouble.JoinException(LinkTrouble.NOBODY_AT_SERVER, e);
		} catch (CryptoException e) {
			throw new LinkTrouble.JoinException(LinkTrouble.NOT_RECOGNIZED, e);
		}
	}

	/** An invite that could not be used for a reason that may pass: {@link #waitForInviter} keeps trying */
	public static boolean canWait(Throwable failure) {
		return LinkJoins.canWait(failure);
	}

	/**
	 * Keeps trying to use this invite, seldom, until it expires: who made it has not opened the chat yet. {@link Events#joinEnded} tells
	 * how it went. Writes on the disk.
	 *
	 * @param text        an invite to chat, or to a group
	 * @param myName      for a group: see {@link LinkGroups#join(String, String, boolean, boolean)}
	 * @param note        anything the app wants to find again with it, or null
	 */
	public LinkWaitingJoin waitForInviter(String text, String myName, boolean wantHistory, boolean useServer, String note) throws IOException, CryptoException {
		return joins.add(LinkJoins.parse(text, myName, wantHistory, useServer, note, System.currentTimeMillis()));
	}

	/** The same for an invite by name: from now on the server does not have to keep it */
	public LinkWaitingJoin waitForInviter(NamedInvite invite, String note) throws IOException, CryptoException {
		LinkWaitingJoin join = waitForInviter(invite.text, "", false, true, note);
		declineNamed(invite);
		return join;
	}

	public List<LinkWaitingJoin> waitingJoins() {
		return joins.list();
	}

	public void stopWaiting(LinkWaitingJoin join) {
		join.cancelled = true;
		joins.remove(join);
	}

	void inviteUsed(LinkInvite invite, boolean group) {
		joins.used(invite, group);
	}

	boolean answers(String host, int port) {
		return LinkDialer.answers(host, port, proxy(), REDIAL_CONNECT_MILLIS);
	}

	boolean hasContact(String id) {
		return byId(id) != null;
	}

	void remove(String contactId) {
		LinkContact c = byId(contactId);
		if (c != null) {
			remove(c);
		}
	}

	private LinkContact byId(String id) {
		for (LinkContact c : contacts()) {
			if (c.id().equals(id)) {
				return c;
			}
		}
		return null;
	}

	void joinEnded(LinkWaitingJoin join, LinkContact contact, Exception problem) {
		if (!closed) {
			events.joinEnded(join, contact, problem);
		}
	}

	/** Invites, ours and of others: a look now, if it is time. Never waits. */
	private void lookAtInvites() {
		synchronized (inviteBell) {
			inviteBell.notifyAll();
		}
		joins.round();
	}

	/** @param hint the address or relay that worked, or null when the two met at the server */
	private LinkContact joined(final LinkConnection connection, LinkInvite invite, String hint, boolean useServer) throws CryptoException {
		boolean known = known(connection.session().peerStatic()) != null;
		final LinkContact contact = contactFor(connection.session().peerStatic(), null);
		inviteUsed(invite, false);
		if (hint != null && invite.isBehindNat()) {
			contact.setRelay(hint);
		} else if (hint != null) {
			contact.setAddresses(merge(Arrays.asList(hint), contact));
			contact.addressWorked(hint, System.currentTimeMillis());
		}
		if (known) {
			contact.forgetPosted(); // see onInviteUsed
		}
		if (!known || useServer) { // somebody we already had keeps the choice made for that chat
			contact.setViaServer(useServer && serverEnabled());
		}
		persist();
		events.contactsChanged();
		executor.execute(() -> runSession(contact, connection, true, null));
		return contact;
	}

	private LinkContact known(byte[] peerStatic) {
		synchronized (lock) {
			for (LinkContact c : state.contacts) {
				if (Arrays.equals(c.peerStatic(), peerStatic)) {
					return c;
				}
			}
		}
		return null;
	}

	/** The new addresses first, then the old ones; names typed by hand (a dynamic DNS) are never pushed out. */
	static List<String> merge(List<String> fresh, List<String> known) {
		java.util.LinkedHashSet<String> all = new java.util.LinkedHashSet<String>(fresh);
		all.addAll(known);
		List<String> out = new ArrayList<String>(all);
		for (int i = out.size() - 1; i >= 0 && out.size() > MAX_ADDRESSES; i--) {
			Object[] hp = LinkNet.splitAddress(out.get(i));
			if (hp == null || LinkNet.isLiteral((String) hp[0])) {
				out.remove(i);
			}
		}
		return out;
	}

	/** The same, and of the old addresses where this contact never answered us only the last ones stay */
	static List<String> merge(List<String> fresh, LinkContact contact) {
		List<String> known = new ArrayList<String>();
		int untried = 0;
		for (String address : contact.addresses()) {
			Object[] hp = LinkNet.splitAddress(address);
			boolean counts = !fresh.contains(address) && !contact.hasWorked(address) && (hp == null || LinkNet.isLiteral((String) hp[0]));
			if (!counts || untried++ < MAX_UNTRIED) {
				known.add(address);
			}
		}
		// still too many: the ones where it answered are the last to go
		java.util.Set<String> all = new java.util.LinkedHashSet<String>(fresh);
		all.addAll(known);
		for (int i = known.size() - 1; i >= 0 && all.size() > MAX_ADDRESSES; i--) {
			String address = known.get(i);
			Object[] hp = LinkNet.splitAddress(address);
			if (!fresh.contains(address) && !contact.hasWorked(address) && (hp == null || LinkNet.isLiteral((String) hp[0]))) {
				known.remove(i);
				all.remove(address);
			}
		}
		return merge(fresh, known);
	}

	private volatile boolean saveNewChats;

	/** True: the conversations with the contacts made from now on are kept on disk until the user says otherwise */
	public void setSaveNewChats(boolean saveNewChats) {
		this.saveNewChats = saveNewChats;
	}

	/** The contact with that key, created (named after the key) when new. */
	private LinkContact contactFor(byte[] peerStatic, String name) {
		LinkContact fresh = new LinkContact(name == null || name.isEmpty() ? "?" : name, peerStatic, null);
		synchronized (lock) {
			for (LinkContact c : state.contacts) {
				if (c.id().equals(fresh.id())) {
					if (name != null && !name.isEmpty()) {
						c.setName(name);
						c.setNameCustom(true);
					}
					return c;
				}
			}
			if (name == null || name.isEmpty()) {
				fresh.setName(codeName(fresh));
			} else {
				fresh.setNameCustom(true);
			}
			if (saveNewChats) {
				fresh.setPersistent(true);
				fresh.setSaveChosen(true);
			}
			state.contacts.add(fresh);
			return fresh;
		}
	}

	private void onAccepted(LinkConnection connection, SecureLink.Candidate matched) {
		if (closed || matched == null || !(matched.tag instanceof Tag)) {
			closeQuietly(connection);
			return;
		}
		Tag tag = (Tag) matched.tag;
		if (tag.invite != null) {
			onInviteUsed(connection, tag.invite);
			return;
		}
		byte[] matchedKey = tag.previous ? tag.contact.previousKeyCopy() : tag.contact.latestKeyCopy();
		learnAddress(tag.contact, connection);
		runSession(tag.contact, connection, false, matchedKey);
	}

	/**
	 * A known contact connected to us: the keys of the handshake prove who it is, wherever it comes from. If it reaches us from another
	 * IP than the one we have for it (it moved, its provider changed the address), we dial that one from now on: no new invite is needed.
	 * Only for a contact reached directly (a relay contact has no address), IPv4, never loopback.
	 */
	private void learnAddress(LinkContact contact, LinkConnection connection) {
		try {
			List<String> known = contact.addresses();
			String host = connection.remoteHost();
			if (known.isEmpty() || !connection.isDirect() || host == null || host.indexOf(':') >= 0 || host.startsWith("127.")) {
				return;
			}
			Object[] first = LinkNet.splitAddress(known.get(0));
			if (first == null || host.equals(first[0])) {
				return;
			}
			// their listening port stays the one of the invite; newer versions say it themselves (TYPE_ADDRESS)
			setAddresses(contact, merge(Arrays.asList(LinkNet.join(host, (Integer) first[1])), contact), contact.relay());
		} catch (RuntimeException e) {
			// a convenience only: never a reason to refuse the connection
		}
	}

	private void onInviteUsed(LinkConnection connection, PendingInvite pending) {
		if (!consume(pending)) {
			closeQuietly(connection); // another connection got there first, or it expired
			return;
		}
		LinkContact friend = known(connection.session().peerStatic());
		if (friend != null) {
			// their key is the one we have: it is them, whatever address they come from. Same chat, nothing to ask
			rememberRelay(friend, pending.invite);
			friend.forgetPosted(); // they may come from a backup, where the key of those letters is not: said again, shown once
			persist();
			events.notice(friend, NOTICE_REUNITED);
			runSession(friend, connection, false, null);
			return;
		}
		ContactRequest request = new ContactRequest(connection, pending);
		events.contactRequest(request);
		try {
			request.answered.await(REQUEST_TIMEOUT_SECONDS, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		if (!request.accepted || closed) {
			closeQuietly(connection);
			return;
		}
		LinkContact contact = contactFor(connection.session().peerStatic(), request.name);
		contact.setViaServer(request.viaServer && serverEnabled());
		rememberRelay(contact, pending.invite);
		persist();
		events.contactsChanged();
		runSession(contact, connection, false, null);
	}

	/** Who joins keeps the relay of the invite (see acceptInvite): so do we, or the two never meet again once the line drops */
	private static void rememberRelay(LinkContact contact, LinkInvite invite) {
		if (invite.isBehindNat() && !invite.hints().isEmpty()) {
			contact.setRelay(invite.hints().get(0));
		}
	}

	// ------------------------------------------------------------------------------------ the connection

	/**
	 * Lives as long as the connection. The responder stores the new continuity key (keeping the one that opened this
	 * session as a second candidate) and sends READY first; the initiator stores it when READY arrives.
	 */
	private void runSession(LinkContact contact, LinkConnection connection, boolean initiator, byte[] matchedKey) {
		Session session;
		byte[] nextKey;
		try {
			session = new Session(contact, connection, initiator);
			nextKey = connection.session().continuityKey();
		} catch (CryptoException | IllegalStateException e) {
			closeQuietly(connection);
			return;
		}
		Session old;
		synchronized (lock) {
			old = sessions.get(contact.id());
			boolean gone = !state.contacts.contains(contact); // deleted while this call was on its way
			if (closed || gone || isLosingTwin(old, session)) {
				session.close(false);
				return;
			}
			session.before = old;
			sessions.put(contact.id(), session);
			if (!initiator) {
				synchronized (contact) {
					// after an invite nothing matched: the key we had stays good until the new one is confirmed
					contact.previousKey = matchedKey != null ? matchedKey : contact.latestKey;
					contact.latestKey = nextKey;
				}
			}
			contact.setPeerLevel(0);
			contact.setState(LinkContact.State.CONNECTING);
		}
		if (old != null) {
			old.close(false);
			settleAll(old);
			session.before = null;
		}
		synchronized (contact.queue) {
			if (!session.settled) { // else another line has taken its place meanwhile, and that is the one to look at
				contact.onLine = session.unacked;
				contact.onLineTag = session.tag;
			}
		}
		boolean clean = false;
		boolean failed = false;
		try {
			if (initiator) {
				events.stateChanged(contact);
				connection.waitingForAcceptance(true);
			} else {
				persist();
				connection.send(SecureLink.TYPE_READY, new byte[0]);
				sessionReady(session);
			}
			clean = receiveLoop(session, initiator);
		} catch (IOException e) {
			// the line dropped: said below
		} catch (CryptoException e) {
			failed = true;
			if (!session.closing) {
				events.problem(contact.name() + ": " + e.getMessage());
			}
		} finally {
			groups.sessionEnded(contact, session);
			boolean wanted = session.closing;
			session.close(false);
			abortIncoming(session);
			settle(session);
			boolean stranger = false;
			boolean last;
			contact.lineEndedAt = System.currentTimeMillis();
			mail.lineEnded(contact);
			// a goodbye that did not make it in time is still one, if nobody was writing
			boolean quiet = session.resting || (!clean && !wanted && connection.isAtServer() && demand.mayRest(contact, session.usedAt, session.syncedAt));
			if (quiet) {
				wanted = true;
				if (contact.wantedSince < session.restingSince && contact.nothingToSay()) {
					contact.wantedUntil = 0; // that wish had its line: no other one only because it has not expired yet
				}
			} else if (clean && !wanted) {
				contact.leftAt = System.currentTimeMillis(); // it closes the app: the server does not know yet
				if (demand.applies(contact)) {
					contact.wantedUntil = 0;
					onlineAtServer.remove(contact.id());
				}
			} else if (!clean && !wanted && !closed && System.currentTimeMillis() - session.usedAt < LinkDemand.talkRest) {
				contact.wantedUntil = System.currentTimeMillis() + 60000; // they were talking
			}
			synchronized (lock) {
				last = sessions.get(contact.id()) == session;
				if (last) {
					sessions.remove(contact.id());
					contact.setHere(demand.applies(contact) && isAtServerNow(contact));
					contact.setPeerLevel(0);
					contact.setState(LinkContact.State.OFFLINE);
					stranger = initiator && !session.ready && !contact.hasKey();
					if (stranger && !closed) {
						state.contacts.remove(contact); // never accepted: without a key it could not be called again
					}
				}
			}
			if (!closed) {
				persist();
				if (last && !clean && !wanted && session.ready) {
					lineFell();
				}
				if (stranger) {
					events.contactsChanged();
					if (!wanted) {
						events.notice(contact, NOTICE_NOT_ACCEPTED);
					}
				} else if (last && !clean && !wanted && !failed && session.ready) {
					events.notice(contact, NOTICE_LOST);
				}
			}
			events.stateChanged(contact);
			if (last && quiet) {
				groups.cameHere(contact); // should something have been said while the line was closing
			}
			if (last && LinkDemand.wanted(contact) && demand.applies(contact)) {
				connectNow(contact); // asked for while the line was being given back
			}
		}
	}

	/** Both sides called at the same time: they must drop the same one of the two connections, or they would drop both. */
	private boolean isLosingTwin(Session old, Session fresh) {
		if (old == null || old.closing || old.initiator == fresh.initiator || System.currentTimeMillis() - old.startedAt > TWIN_MILLIS) {
			return false;
		}
		boolean mineWins = compare(myFingerprint, fresh.contact.fingerprint()) < 0; // the call of the smaller fingerprint stays
		return old.initiator == mineWins;
	}

	/** Both sides have the key: now we are really connected. */
	private void sessionReady(Session session) throws IOException, CryptoException {
		LinkContact contact = session.contact;
		LinkConnection connection = session.connection;
		if (session.initiator) {
			connection.waitingForAcceptance(false);
		}
		connection.send(SecureLink.TYPE_CAPS, new byte[] { (byte) LinkFiles.LEVEL, (byte) (CAP_ANSWERS_PINGS | CAP_LETTERS | (LinkDemand.on ? CAP_RESTS : 0)) }); // before any text can leave
		session.ready = true;
		contact.seenAt(System.currentTimeMillis());
		contact.lineAt = System.currentTimeMillis();
		contact.leftAt = 0;
		synchronized (lock) {
			if (sessions.get(contact.id()) != session) {
				return;
			}
			contact.setState(LinkContact.State.ONLINE);
		}
		events.stateChanged(contact);
		stored(contact); // if it cannot be, the count stays at what is safe: what is here already is not shown twice
		LinkContact.Came last = contact.came;
		connection.send(SecureLink.TYPE_ACK, ackFrame(last.tag, last.stored)); // what arrived last time: the rest is sent again
		sendAddress(session, false);
		// the rest apart: listing the network cards takes seconds on some PCs, and this is the thread that reads what the contact writes
		try {
			executor.execute(() -> {
				try {
					sendAddress(session, true);
				} catch (IOException | CryptoException e) {
					// the link dropped: the next session says it again
				}
			});
		} catch (java.util.concurrent.RejectedExecutionException e) {
			// closing
		}
		sendProfile(session);
		sendServerHandle(session);
		session.reply(() -> flushQueue(session));
		groups.sessionStarted(contact, session);
	}

	/**
	 * Also the lines that this one replaced: its thread may still be waiting for the end of them. What left there was written before, and
	 * nothing may leave on a new line until it is back among what waits.
	 */
	private void settleAll(Session session) {
		Session before = session.before;
		if (before != null) {
			settleAll(before);
		}
		settle(session);
	}

	/** What left and was not confirmed goes back among what waits; what arrived is remembered for the next session. Once per session. */
	private void settle(Session session) {
		LinkContact contact = session.contact;
		session.over = true;
		if (contact.holdArriving()) { // a text being handed over now ends first, and is counted: or it would come again on the next line
			contact.arriving.unlock();
		}
		synchronized (session.sendLock) { // a text being sent now ends first
			synchronized (contact.queue) {
				if (session.settled) {
					return;
				}
				session.settled = true;
				if (session.came.all > 0) {
					contact.came = session.came;
					if (session.came.all > session.came.stored) {
						contact.unstored = true; // a save that ran while the line was replaced has not seen these
					}
				}
				if (!session.unacked.isEmpty()) {
					contact.doubt.clear();
					contact.doubt.addAll(session.unacked);
					contact.doubtTag = session.tag;
				}
				session.unacked.clear();
			}
		}
		if (session.ready) {
			contact.seenAt(System.currentTimeMillis());
		}
	}

	static byte[] ackFrame(byte[] tag, int count) {
		byte[] out = Arrays.copyOf(tag, 12);
		putInt(out, 8, count);
		return out;
	}

	private void onAck(Session session, byte[] data) {
		if (data.length != 12) {
			return;
		}
		LinkContact contact = session.contact;
		byte[] tag = Arrays.copyOf(data, 8);
		int count = getInt(data, 8);
		boolean changed;
		synchronized (contact.queue) {
			if (session.settled) {
				return; // a connection already replaced: the next one says what arrived
			}
			if (Arrays.equals(tag, session.tag)) {
				changed = false;
				while (!session.unacked.isEmpty() && session.unacked.get(0).last <= count) {
					session.unacked.remove(0);
					mail.changed();
				}
			} else {
				// the first word of the session: how much of the previous one arrived
				changed = !contact.doubt.isEmpty();
				List<LinkContact.Sent> again = new ArrayList<LinkContact.Sent>();
				for (LinkContact.Sent sent : contact.doubt) {
					if (!Arrays.equals(tag, contact.doubtTag) || sent.last > count) {
						again.add(sent);
					}
				}
				contact.doubt.clear();
				contact.doubtTag = null;
				contact.queue.addAll(0, again);
			}
		}
		if (changed) {
			persist();
			session.reply(() -> flushQueue(session));
		}
	}

	/**
	 * The contact knew letters and does not any more: it went back to an older version. @return true when something had already left in a
	 * way it cannot read: the session begins again, and that is sent once more as it likes it.
	 */
	private boolean wentBack(Session session) {
		LinkContact contact = session.contact;
		if (contact.mailOut() == null) {
			return false;
		}
		contact.setMailOut(null);
		contact.forgetPosted();
		synchronized (contact.queue) {
			if (session.unacked.isEmpty()) {
				return false;
			}
		}
		session.close(false);
		return true;
	}

	/** The contact has a version that never confirms: what left counts as arrived, what was in doubt goes out again. */
	private void neverConfirms(Session session) {
		synchronized (session.contact.queue) {
			session.neverConfirms = true;
			session.unacked.clear();
		}
		onAck(session, ackFrame(new byte[8], 0));
	}

	/** Confirms the texts that arrived, all in one when they come fast. */
	private void confirmText(Session session) {
		session.came.all++;
		if (!session.ackWaiting && session.contact.peerLevel() >= LinkFiles.LEVEL_ACK) {
			session.ackWaiting = true;
			session.reply(() -> confirmTexts(session));
		}
	}

	private static final int STORE_AGAIN_SECONDS = 5;

	/** What comes while this batch is being saved goes in the next one */
	private void confirmTexts(Session session) {
		session.ackWaiting = false;
		int count = session.came.all;
		if (!stored(session.contact)) {
			session.ackWaiting = true; // what comes meanwhile goes with the next try
			if (session.storeAgain) {
				return; // one timer
			}
			session.storeAgain = true;
			try {
				scheduler.schedule(() -> session.reply(() -> {
					session.storeAgain = false;
					if (!session.closing) {
						confirmTexts(session);
					}
				}), STORE_AGAIN_SECONDS, TimeUnit.SECONDS);
			} catch (java.util.concurrent.RejectedExecutionException e) {
				// closing: they are sent again the next time
			}
			return;
		}
		try {
			session.connection.send(SecureLink.TYPE_ACK, ackFrame(session.tag, count));
		} catch (IOException | CryptoException e) {
			session.close(false);
		}
	}

	/** @return false when what this contact sent could not be saved */
	private boolean stored(LinkContact contact) {
		synchronized (contact.storing) { // another session of this contact waits to know how it went
			if (!contact.unstored) {
				return true;
			}
			contact.unstored = false; // what comes from now on is not in this save
			if (stored()) {
				return true;
			}
			contact.unstored = true;
			return false;
		}
	}

	/**
	 * Tells the contact the port we listen on, the address we see it at (nobody else could tell it) and the other addresses of this PC. So
	 * each side can call the other, and when only one of them moves the chat finds its way by itself. Only on a direct connection:
	 * who chose a relay, the server or a proxy does not give its address away.
	 *
	 * @param withCards also the addresses of the network cards (slow)
	 */
	private void sendAddress(Session session, boolean withCards) throws IOException, CryptoException {
		if (!session.connection.isDirect() || proxy() != null || !session.contact.relay().isEmpty()) {
			return;
		}
		String seen = session.connection.remoteHost();
		StringBuilder text = new StringBuilder().append(listener.port()).append('\n').append(seen == null ? "" : seen).append('\n');
		String mapped = publicAddress();
		if (mapped != null) {
			text.append(mapped).append(',');
		}
		for (String hint : withCards ? LinkNet.localHints(listener.port()) : Collections.<String>emptyList()) {
			text.append(hint).append(',');
		}
		session.connection.send(SecureLink.TYPE_ADDRESS, text.toString().getBytes(StandardCharsets.US_ASCII));
	}

	private void onAddress(Session session, byte[] data) {
		String remote = session.connection.remoteHost();
		String[] lines = new String(data, StandardCharsets.US_ASCII).split("\n", -1);
		if (data.length > 2000 || lines.length < 3 || !session.connection.isDirect() || remote == null) {
			return;
		}
		Object[] main = LinkNet.splitAddress("x:" + lines[0]); // checks the port
		if (main == null) {
			return;
		}
		List<String> fresh = new ArrayList<String>();
		fresh.add(LinkNet.join(remote, (Integer) main[1]));
		for (String hint : lines[2].split(",")) {
			Object[] hp = LinkNet.splitAddress(hint);
			if (hp != null && fresh.size() < 4 && LinkNet.isLiteral((String) hp[0]) && !((String) hp[0]).startsWith("127.") && !hint.startsWith("[::1]")) {
				fresh.add(LinkNet.join((String) hp[0], (Integer) hp[1]));
			}
		}
		LinkContact contact = session.contact;
		List<String> merged = merge(fresh, contact);
		if (!merged.equals(contact.addresses())) {
			setAddresses(contact, merged, contact.relay());
		}
		if (LinkNet.isPublicV4(lines[1])) {
			// quietly: the connection works, there is nothing to warn about
			synchronized (lock) {
				state.ownPublic = lines[1];
			}
			persist();
		}
	}

	/** @return true when the other side said goodbye with CLOSE */
	private boolean receiveLoop(Session session, boolean initiator) throws IOException, CryptoException {
		LinkContact contact = session.contact;
		while (true) {
			SecureLink.Frame frame;
			try {
				frame = session.connection.receive();
			} catch (CryptoException e) {
				throw new CryptoException("a message could not be verified, the link was closed"); // never go on after a bad frame
			}
			if (frame == null) {
				return false;
			}
			session.heardAt = System.currentTimeMillis();
			if (!session.levelKnown && frame.type != SecureLink.TYPE_READY && frame.type != SecureLink.TYPE_CAPS && frame.type != SecureLink.TYPE_CLOSE) {
				session.levelKnown = true; // who confirms says its level before anything else
				if (!wentBack(session)) {
					neverConfirms(session);
				}
			}
			if (frame.type != SecureLink.TYPE_TYPING || frame.data.length > 0 && frame.data[0] == 1) { // "stopped" is how a phone keeps the line up
				session.passed(frame.type);
			}
			switch (frame.type) {
			case SecureLink.TYPE_TEXT:
				contact.seenAt(System.currentTimeMillis());
				contact.arriving.lock();
				try {
					if (deaf || session.over) {
						break;
					}
					events.messageReceived(contact, clean(new String(frame.data, StandardCharsets.UTF_8)), System.currentTimeMillis());
					contact.unstored = true;
					confirmText(session);
				} finally {
					contact.arriving.unlock();
				}
				mail.active();
				break;
			case SecureLink.TYPE_NOTE:
				contact.seenAt(System.currentTimeMillis());
				LinkLetter.Note note = LinkLetter.Note.of(frame.data);
				if (note == null ? deaf : !noteArrived(contact, note, Long.MAX_VALUE)) {
					break;
				}
				confirmText(session);
				mail.active();
				break;
			case SecureLink.TYPE_MAILBOX:
				contact.setMailOut(frame.data);
				if (contact.mailOut() == null) {
					contact.forgetPosted();
				}
				persist();
				break;
			case SecureLink.TYPE_RECEIVED:
				confirmed(contact, LinkLetter.idsOf(frame.data));
				break;
			case SecureLink.TYPE_ACK:
				onAck(session, frame.data);
				break;
			case SecureLink.TYPE_ADDRESS:
				onAddress(session, frame.data);
				break;
			case SecureLink.TYPE_PING:
				contact.seenAt(System.currentTimeMillis());
				if (frame.data.length == 0) {
					session.pongs++;
				} else { // it asks whether we are really here
					session.reply(() -> {
						if (deaf) {
							session.close(false); // a file was not taken: who sends it sees that the line ended, and keeps it
						}
						if (session.closing) {
							return; // it must not count on this line: the goodbye is on its way
						}
						stored(contact); // it may be asking for a file it has just sent
						try {
							session.connection.send(SecureLink.TYPE_PING, new byte[0]);
						} catch (IOException | CryptoException e) {
							// the reading side finds out
						}
					});
				}
				break;
			case SecureLink.TYPE_CAPS:
				synchronized (lock) {
					if (sessions.get(contact.id()) == session) {
						contact.setPeerLevel(frame.data.length > 0 ? frame.data[0] & 0xff : 0);
					}
				}
				session.answersPings = frame.data.length > 1 && (frame.data[1] & CAP_ANSWERS_PINGS) != 0;
				session.letters = frame.data.length > 1 && (frame.data[1] & CAP_LETTERS) != 0;
				session.levelKnown = true;
				contact.setRests(session.letters && (frame.data[1] & CAP_RESTS) != 0);
				if (session.letters) {
					session.reply(() -> sendMailbox(session));
				} else if (wentBack(session)) {
					break;
				}
				if (frame.data.length == 0 || (frame.data[0] & 0xff) < LinkFiles.LEVEL_ACK) {
					neverConfirms(session);
				}
				events.stateChanged(contact);
				break;
			case SecureLink.TYPE_TYPING:
				events.typing(contact, frame.data.length > 0 && frame.data[0] == 1);
				break;
			case SecureLink.TYPE_PROFILE:
				onProfile(session, frame.data);
				break;
			case SecureLink.TYPE_PROFILE_GET:
				executor.execute(() -> sendPicture(session));
				break;
			case SecureLink.TYPE_PROFILE_PIC:
				onPicturePiece(session, frame.data);
				break;
			case SecureLink.TYPE_DELETE:
				if (frame.data.length == 9 && frame.data[0] == 1) {
					events.messageDeleted(contact, Arrays.copyOfRange(frame.data, 1, 9));
				}
				break;
			case SecureLink.TYPE_SERVER_HANDLE:
				onServerHandle(contact, frame.data);
				break;
			case SecureLink.TYPE_GROUP:
				final byte[] groupData = frame.data;
				session.reply(() -> groups.onFrame(contact, session, groupData));
				break;
			case SecureLink.TYPE_FILE_META:
				onFileMeta(session, frame.data);
				break;
			case SecureLink.TYPE_FILE_CHUNK:
				contact.arriving.lock();
				try {
					if (!deaf) {
						onFileChunk(session, frame.data);
					}
				} finally {
					contact.arriving.unlock();
				}
				break;
			case SecureLink.TYPE_READY:
				if (initiator) {
					synchronized (lock) {
						if (sessions.get(contact.id()) != session) {
							break; // replaced meanwhile: its key does not count any more
						}
						synchronized (contact) {
							contact.previousKey = null;
							contact.latestKey = session.connection.session().continuityKey();
						}
					}
					persist();
					if (!session.ready) {
						sessionReady(session);
					}
				}
				break;
			case SecureLink.TYPE_CLOSE:
				if (frame.data.length > 0 && frame.data[0] == 1 && !session.resting) {
					session.restingSince = System.currentTimeMillis();
					session.resting = true;
				}
				return true;
			default:
				break; // anything unknown: nothing to do
			}
		}
	}

	private void onFileMeta(Session session, byte[] data) {
		LinkContact contact = session.contact;
		LinkFiles.Meta meta;
		try {
			meta = LinkFiles.parseMeta(data);
		} catch (IOException e) {
			events.problem(contact.name() + ": " + e.getMessage());
			return;
		}
		String error = null;
		Incoming started = null;
		synchronized (session.incoming) {
			if (meta.size < 0 || meta.size > LinkFiles.MAX_FILE_BYTES) {
				error = LinkFiles.ERR_TOO_BIG;
			} else if (session.incoming.size() >= LinkFiles.MAX_INCOMING || session.incoming.containsKey(meta.id)) {
				error = LinkFiles.ERR_BUSY;
			} else {
				started = new Incoming(meta);
				session.incoming.put(meta.id, started);
			}
		}
		if (error != null) {
			events.fileFinished(contact, meta.id, true, meta.name, null, error, System.currentTimeMillis());
			return;
		}
		events.fileProgress(contact, meta.id, true, meta.name, 0, meta.size);
		if (meta.size == 0) {
			finishFile(session, started);
		}
	}

	private void onFileChunk(Session session, byte[] data) {
		int id = LinkFiles.chunkId(data);
		Incoming in;
		synchronized (session.incoming) {
			in = session.incoming.get(id);
		}
		if (in == null) {
			return; // unknown or already failed: ignored
		}
		in.bytes.write(data, 4, data.length - 4);
		long done = in.bytes.size();
		if (done > in.meta.size) {
			synchronized (session.incoming) {
				session.incoming.remove(id);
			}
			events.fileFinished(session.contact, id, true, in.meta.name, null, LinkFiles.ERR_DAMAGED, System.currentTimeMillis());
		} else if (done == in.meta.size) {
			finishFile(session, in);
		} else if (done - in.reported >= 64 * 1024) {
			in.reported = done;
			events.fileProgress(session.contact, id, true, in.meta.name, done, in.meta.size);
		}
	}

	private void finishFile(Session session, Incoming in) {
		synchronized (session.incoming) {
			session.incoming.remove(in.meta.id);
		}
		byte[] bytes = in.bytes.toByteArray();
		boolean ok = MessageDigest.isEqual(sha256(bytes), in.meta.sha256);
		events.fileFinished(session.contact, in.meta.id, true, in.meta.name, ok ? bytes : null, ok ? null : LinkFiles.ERR_DAMAGED,
				System.currentTimeMillis());
		session.contact.unstored = true;
	}

	private void abortIncoming(Session session) {
		List<Incoming> open;
		synchronized (session.incoming) {
			open = new ArrayList<Incoming>(session.incoming.values());
			session.incoming.clear();
		}
		for (Incoming in : open) {
			events.fileFinished(session.contact, in.meta.id, true, in.meta.name, null, LinkFiles.ERR_INTERRUPTED, System.currentTimeMillis());
		}
	}

	private static byte[] sha256(byte[] data) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(data);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Names a text in a "delete" request: the same on both sides, whatever the sender typed (it is cleaned like on arrival). */
	public static byte[] textTag(String text) {
		return Arrays.copyOf(sha256(clean(text).getBytes(StandardCharsets.UTF_8)), 8);
	}

	/**
	 * The name of a text in a "delete" request when the same words were written more than once: 1 = the last time. An older version does not
	 * find the others, and deletes nothing instead of the wrong one.
	 */
	public static String deleteName(String text, int back) {
		return back <= 1 ? text : text + "\n#" + back + " " + text;
	}

	/** Asks a contact to delete a text we sent (or a file: {@link LinkFiles#deleteMark}), on the line or with a letter. @return false when there is no way to tell it now */
	public boolean sendDelete(LinkContact contact, String text) {
		Session session;
		synchronized (lock) {
			session = sessions.get(contact.id());
		}
		byte[] frame = new byte[9];
		frame[0] = 1;
		System.arraycopy(textTag(text), 0, frame, 1, 8);
		if (session == null || !session.ready) {
			return contact.rests() && leaveFrame(contact, SecureLink.TYPE_DELETE, frame);
		}
		try {
			session.connection.send(SecureLink.TYPE_DELETE, frame);
			session.passed(SecureLink.TYPE_DELETE);
			return true;
		} catch (IOException | CryptoException e) {
			session.close(false);
			return false;
		}
	}

	/** Control characters and the bidirectional overrides that can make a line read differently from what it says. */
	static String clean(String text) {
		StringBuilder sb = new StringBuilder(text.length());
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			boolean bidi = (c >= '‪' && c <= '‮') || (c >= '⁦' && c <= '⁩');
			if (!bidi && (c >= ' ' || c == '\n' || c == '\t') && c != '\u007f') {
				sb.append(c);
			}
		}
		return sb.toString();
	}

	// ------------------------------------------------------------------------------------------ sending

	/** @return true when it left now; false when the contact is offline and it waits in the queue */
	public boolean send(LinkContact contact, String text) {
		Session session;
		synchronized (lock) {
			session = sessions.get(contact.id());
		}
		synchronized (contact.flushLock) {
			mail.active();
			LinkContact.Sent sent = new LinkContact.Sent(text);
			if (session != null && session.ready && contact.nothingWaits() && transmit(session, sent)) {
				return true;
			}
			contact.queue.add(sent);
		}
		persist(); // the queue is saved: closing ScreepT does not lose what waits for an offline contact
		synchronized (lock) {
			session = sessions.get(contact.id());
		}
		if (session != null && session.ready) {
			flushQueue(session); // it came back between the two
		} else {
			mail.postSoon(contact);
		}
		if (!contact.nothingWaits() && contact.isHere()) {
			open(contact); // the letter leaves now; if they answer there is a line
		}
		events.stateChanged(contact);
		return contact.nothingWaits();
	}

	/**
	 * Takes back a text that waits for the contact. Can wait for the network: not on the window thread.
	 *
	 * @param back 1 = the last of the same texts that wait
	 * @return false when it has left in the meantime
	 */
	public boolean takeBack(final LinkContact contact, final String text, final int back) {
		final boolean[] done = new boolean[1];
		mail.alone(contact, () -> {
			synchronized (contact.flushLock) {
				done[0] = contact.takeBack(text, back);
			}
		});
		if (done[0]) {
			persist();
			events.stateChanged(contact);
		}
		return done[0];
	}

	/** The line of a text that is at the server and not taken yet was deleted here: the next start does not show it again */
	public void hidePosted(LinkContact contact, String text, int back) {
		if (contact.hide(text, back)) {
			persist();
		}
	}

	/** Remembers how many messages of this chat the user has not seen, for the next start. */
	public void setUnread(LinkContact contact, int count) {
		if (contact.unread() != count) {
			contact.setUnread(count);
			persist();
		}
	}

	/** The contact has read our messages up to this time: remembered for the next start */
	public void setReadUntil(LinkContact contact, long time) {
		if (time > contact.readUntil) {
			contact.readUntil = time;
			persist();
		}
	}

	public boolean readReceipts() {
		synchronized (lock) {
			return state.readReceipts;
		}
	}

	public void setReadReceipts(boolean on) {
		synchronized (lock) {
			state.readReceipts = on;
		}
		persist();
	}
	/** Whether to say how much of the server is used before a file goes through it */
	public boolean trafficNote() {
		synchronized (lock) {
			return state.trafficNote;
		}
	}

	public void setTrafficNote(boolean on) {
		synchronized (lock) {
			state.trafficNote = on;
		}
		persist();
	}

	/** Something the window remembers by itself; empty when it was never chosen */
	public String choice(String name) {
		synchronized (lock) {
			String value = state.choices.get(name);
			return value == null ? "" : value;
		}
	}

	public void setChoice(String name, String value) {
		synchronized (lock) {
			if (value.equals(state.choices.put(name, value))) {
				return;
			}
		}
		persist();
	}

	/** Would a file for this contact pass through the server now? Not when the two are connected directly. */
	public boolean passesServer(LinkContact contact) {
		Session session;
		synchronized (lock) {
			session = sessions.get(contact.id());
		}
		return session == null ? atServer(contact) : session.connection.isAtServer();
	}

	/**
	 * Asks the server: not in the thread of the window.
	 *
	 * @param contact whose chat to count, or null for this network only
	 * @return null when there is no server, or it does not count
	 */
	public LinkServerClient.Traffic serverTraffic(LinkContact contact) throws IOException {
		Session session = null;
		if (contact != null) {
			synchronized (lock) {
				session = sessions.get(contact.id());
			}
		}
		if (session != null && session.connection.isAtServer()) {
			return session.connection.traffic();
		}
		LinkServerClient server = serverClient();
		return server == null ? null : server.traffic(null);
	}


	/**
	 * "I have read X" travels as "delete the text X'" ({@link #sendDelete}), where nobody ever wrote X': who does not know it does nothing.
	 * Each one covers all that was written before, so one that gets lost does no harm.
	 * @param text what was read; for a file "file:" and its size
	 */
	public static String readMark(String text) {
		return "screept:read:" + LinkContact.hex(textTag(text));
	}

	/** Tells the contact that we are typing (or stopped). Nothing is queued: it matters only now. */
	public void sendTyping(LinkContact contact, boolean typing) {
		Session session;
		synchronized (lock) {
			session = sessions.get(contact.id());
		}
		if (session == null || !session.ready || contact.peerLevel() < LinkFiles.LEVEL_FILES) {
			if (typing && contact.isHere() && session == null) {
				open(contact); // by the time the text is ready there is a line
			}
			return;
		}
		try {
			session.connection.send(SecureLink.TYPE_TYPING, new byte[] { (byte) (typing ? 1 : 0) });
			if (typing) { // "stopped" is also what a phone says to keep the line up
				session.passed(SecureLink.TYPE_TYPING);
			}
		} catch (IOException | CryptoException e) {
			session.close(false);
		}
	}

	/**
	 * Sends a file now, in the calling thread (the frames of texts and pings go out between its pieces). Files are never
	 * queued: the contact must be online and know this feature.
	 *
	 * @param progress called with the bytes sent so far; may be null
	 * @throws IOException with a {@code LinkFiles.ERR_*} code as message when it cannot start, or the cause when it breaks
	 */
	public void sendFile(LinkContact contact, String name, byte[] data, java.util.function.LongConsumer progress) throws IOException {
		if (data.length > LinkFiles.MAX_FILE_BYTES) {
			throw new IOException(LinkFiles.ERR_TOO_BIG);
		}
		for (int tries = 0;; tries++) {
			Session session = heldLineTo(contact);
			try {
				sendFile(session, contact, name, data, progress);
				return;
			} catch (IOException e) {
				if (!session.resting || tries == 2) {
					throw e;
				} // the contact gave the line back in that moment: the whole file on another one
			}
		}
	}

	/** A line that the contact is not about to give back: what is on its way would be lost, and nobody confirms a file */
	private Session heldLineTo(LinkContact contact) throws IOException {
		while (true) {
			Session session = lineTo(contact, FILE_LINE_MILLIS);
			if (session == null) {
				throw new IOException(LinkFiles.ERR_OFFLINE);
			}
			if (!session.connection.isAtServer() || !demand.mayEndSoon(contact, session.usedAt, session.syncedAt)) {
				return session;
			}
			int before = session.pongs;
			try {
				session.connection.send(SecureLink.TYPE_TYPING, new byte[] { 1 });
				session.passed(SecureLink.TYPE_TYPING);
				if (session.answersPings) {
					session.connection.send(SecureLink.TYPE_PING, new byte[] { 1 });
				}
			} catch (IOException | CryptoException e) {
				session.close(false);
				continue;
			}
			// who answers has seen that we are writing, and keeps the line; a goodbye can take many seconds on a slow network
			long end = System.currentTimeMillis() + (session.answersPings ? ANSWER_MILLIS : LinkDemand.holdMillis());
			while (System.currentTimeMillis() < end && session.pongs == before && !session.closing && !session.resting) {
				sleep(50);
			}
			if (!session.closing && !session.resting) {
				return session;
			}
			while (!closed && isConnected(contact) && session.closing) {
				sleep(50);
			}
		}
	}

	/** Who answers says what it knows at once, but at the server each word can take seconds */
	private static final int LEVEL_MILLIS = 15000;

	private void sendFile(Session session, LinkContact contact, String name, byte[] data, java.util.function.LongConsumer progress) throws IOException {
		for (long end = System.currentTimeMillis() + LEVEL_MILLIS; !session.levelKnown && !session.closing && System.currentTimeMillis() < end;) {
			sleep(50); // the line has just come up: it has not said yet what it knows
		}
		if (contact.peerLevel() < LinkFiles.LEVEL_FILES) {
			throw new IOException(session.levelKnown ? LinkFiles.ERR_OLD_PEER : LinkFiles.ERR_OFFLINE);
		}
		int id = RANDOM.nextInt();
		synchronized (session.incoming) {
			session.sending++;
		}
		try {
			session.connection.send(SecureLink.TYPE_FILE_META, LinkFiles.meta(id, data.length, sha256(data), LinkFiles.safeName(name)));
			int sent = 0;
			int together = 1;
			while (sent < data.length) {
				List<byte[]> pieces = new ArrayList<byte[]>();
				while (pieces.size() < together && sent < data.length) {
					int n = Math.min(LinkFiles.CHUNK, data.length - sent);
					pieces.add(LinkFiles.chunk(id, data, sent, n));
					sent += n;
				}
				long before = System.nanoTime();
				session.connection.send(SecureLink.TYPE_FILE_CHUNK, pieces);
				if (session.connection.isAtServer()) { // more at a time as long as the network is quick: a text waits for the pieces before it
					long took = (System.nanoTime() - before) / 1000000;
					together = took < 400 ? Math.min(FILE_PIECES_TOGETHER, together * 2) : took > 1000 ? Math.max(1, together / 2) : together;
				}
				session.passed(SecureLink.TYPE_FILE_CHUNK);
				if (progress != null) {
					progress.accept(sent);
				}
			}
			waitUntilRead(session);
		} catch (IOException | CryptoException e) {
			session.close(false);
			throw new IOException(e.getMessage(), e);
		} finally {
			synchronized (session.incoming) {
				session.sending--;
			}
		}
	}

	/** Written on a line is not arrived yet: who answers a ping has read all that was before it. On a line that dies in the meantime nobody knows */
	private static void waitUntilRead(Session session) throws IOException, CryptoException {
		if (!session.answersPings) {
			return; // an older version
		}
		int before = session.pongs;
		session.connection.send(SecureLink.TYPE_PING, new byte[] { 1 });
		long end = System.currentTimeMillis() + SILENCE_MILLIS;
		while (session.pongs == before && System.currentTimeMillis() < end) {
			if (session.closing) {
				throw new IOException(LinkFiles.ERR_INTERRUPTED);
			}
			sleep(20);
		}
	}

	/** Keeps (or stops keeping) the conversation with this contact on disk; the window does the saving. */
	public void setPersistent(LinkContact contact, boolean persistent) {
		contact.setPersistent(persistent);
		contact.setSaveChosen(true);
		persist();
		events.contactsChanged();
	}

	private boolean transmit(Session session, LinkContact.Sent sent) {
		synchronized (session.sendLock) {
			List<LinkLetter.Note> parts = sent.notes();
			boolean letters = session.letters || (!session.levelKnown && session.contact.mailOut() != null); // as last time, until it says otherwise
			synchronized (session.contact.queue) {
				if (session.settled || session.closing) {
					return false;
				}
				session.txCount += parts.size();
				sent.last = session.txCount;
				sent.leftAt = System.currentTimeMillis();
				sent.plain = !letters;
				if (!session.neverConfirms) {
					session.unacked.add(sent); // before it leaves: the answer may be quicker than us
				}
			}
			try {
				for (LinkLetter.Note part : parts) {
					if (letters) {
						session.connection.send(SecureLink.TYPE_NOTE, part.toBytes());
					} else {
						session.connection.sendText(part.text);
					}
				}
				session.passed(SecureLink.TYPE_TEXT);
				mail.changed(); // until it is confirmed it is kept on the disk
				return true;
			} catch (IOException | CryptoException e) {
				synchronized (session.contact.queue) {
					session.unacked.remove(sent);
				}
				session.close(false);
				return false;
			}
		}
	}

	static List<String> split(String text) {
		List<String> parts = new ArrayList<String>();
		StringBuilder current = new StringBuilder();
		int bytes = 0;
		for (int i = 0; i < text.length(); ) {
			int cp = text.codePointAt(i);
			int n = new String(Character.toChars(cp)).getBytes(StandardCharsets.UTF_8).length;
			if (bytes + n > MAX_CHUNK_BYTES) {
				parts.add(current.toString());
				current.setLength(0);
				bytes = 0;
			}
			current.appendCodePoint(cp);
			bytes += n;
			i += Character.charCount(cp);
		}
		if (current.length() > 0 || parts.isEmpty()) {
			parts.add(current.toString());
		}
		return parts;
	}

	/** Gives the contact what it needs to leave letters for us, or takes it back when this chat may not use the server */
	private void sendMailbox(Session session) {
		if (!session.letters) {
			return;
		}
		try {
			byte[] secret = new byte[0];
			if (serverEnabled() && session.contact.viaServer()) {
				secret = session.contact.nextMailIn();
				persist(); // before it is told: a letter to a box we forgot would be lost
			}
			session.connection.send(SecureLink.TYPE_MAILBOX, secret);
		} catch (IOException | CryptoException e) {
			session.close(false);
		}
	}

	// ------------------------------------------------------------------------- what LinkMail needs

	void run(Runnable work) {
		if (!closed) {
			try {
				executor.execute(work);
			} catch (java.util.concurrent.RejectedExecutionException e) {
				// closing
			}
		}
	}

	boolean serverUsable() {
		return !closed && serverEnabled() && !keepOut();
	}

	void problem(String text) {
		events.problem(text);
	}

	void changed(LinkContact contact) {
		events.stateChanged(contact);
	}

	/** A text with its id, from the line or from a letter: shown once. @param at when it was certainly already written. @return false when it must come again, see {@link #stopTaking} */
	boolean noteArrived(LinkContact contact, LinkLetter.Note note, long at) {
		contact.arriving.lock();
		try {
			if (deaf) {
				return false;
			}
			if (contact.firstTime(note.id)) {
				long now = System.currentTimeMillis();
				events.messageReceived(contact, clean(note.text), at == Long.MAX_VALUE ? now : Math.min(now, Math.max(note.time, now - OLDEST_LETTER_MILLIS)));
				contact.unstored = true;
			}
		} finally {
			contact.arriving.unlock();
		}
		mail.changed();
		return true;
	}

	/** The server keeps them 30 days; a clock can be wrong */
	private static final long OLDEST_LETTER_MILLIS = 31 * 86400000L;

	/** Saves what arrived. @return false when it could not: then nobody must be told that it is here */
	boolean stored() {
		Map<LinkContact, List<String>> told = new HashMap<LinkContact, List<String>>();
		for (LinkContact c : contacts()) {
			List<String> fresh = c.fresh();
			if (fresh == null) {
				return false;
			}
			told.put(c, fresh);
		}
		List<LinkContact.Came> came = new ArrayList<LinkContact.Came>();
		synchronized (lock) {
			for (Session s : sessions.values()) {
				came.add(s.came);
			}
		}
		for (LinkContact c : told.keySet()) {
			came.add(c.came);
		}
		int[] counts = new int[came.size()];
		for (int i = 0; i < counts.length; i++) {
			counts[i] = came.get(i).all;
		}
		try {
			events.messagesStored();
		} catch (RuntimeException e) {
			return false;
		}
		for (Map.Entry<LinkContact, List<String>> e : told.entrySet()) {
			e.getKey().stored(e.getValue());
		}
		for (int i = 0; i < counts.length; i++) {
			LinkContact.Came one = came.get(i);
			synchronized (one) {
				one.stored = Math.max(one.stored, counts[i]);
			}
		}
		persist();
		return true;
	}

	/** There is a line on which this contact can be told what arrived */
	boolean takesReceipts(LinkContact contact) {
		synchronized (lock) {
			Session session = sessions.get(contact.id());
			return session != null && session.ready && session.letters;
		}
	}

	java.util.concurrent.Future<?> submit(Runnable work) {
		try {
			return executor.submit(work);
		} catch (java.util.concurrent.RejectedExecutionException e) {
			return null;
		}
	}

	/** The contact has these texts of ours */
	void confirmed(LinkContact contact, List<String> ids) {
		if (contact.confirmed(ids)) {
			persist();
			events.stateChanged(contact);
			Session session;
			synchronized (lock) {
				session = sessions.get(contact.id());
			}
			if (session != null && session.ready) {
				session.reply(() -> flushQueue(session));
			}
		}
	}

	/** @return false when there is no line for it */
	boolean sendReceived(LinkContact contact, byte[] ids) {
		Session session;
		synchronized (lock) {
			session = sessions.get(contact.id());
		}
		if (session == null || !session.ready || !session.letters) {
			return false;
		}
		try {
			for (int i = 0; i < ids.length; i += 8000) {
				session.connection.send(SecureLink.TYPE_RECEIVED, Arrays.copyOfRange(ids, i, Math.min(ids.length, i + 8000)));
			}
			return true;
		} catch (IOException | CryptoException e) {
			session.close(false);
			return false;
		}
	}

	/** The contact is at the server and looks for us */
	void knockedBy(LinkContact contact) {
		onlineAtServer.put(contact.id(), System.currentTimeMillis());
		contact.seenAt(System.currentTimeMillis());
		contact.leftAt = 0;
		if (!isConnected(contact)) {
			demand.want(contact, true);
		}
	}

	// ------------------------------------------------------------------------------------- lines only when needed

	/** The user wants to talk to this contact now: a line, also through the server. Never waits. */
	public void open(LinkContact contact) {
		demand.want(contact, false);
	}

	/** A phone that sleeps looks at the server every few minutes, and a call is good for two: some are lost. Then it is enough to wait */
	private static final int[] CALL_MINUTES = { 0, 4, 10, 20, 40, 60 };

	/**
	 * This contact should come, because something waits for it (a file): also a phone that sleeps learns it. To be said again and again, as
	 * often as one likes: only a few times it really calls. Never waits.
	 *
	 * @param again something new waits: it begins from the first call
	 */
	public void callIn(LinkContact contact, boolean again) {
		long now = System.currentTimeMillis();
		synchronized (contact) {
			if (again || contact.isHere()) {
				contact.calls = 0;
			}
			if (contact.isHere() || contact.calls >= CALL_MINUTES.length || (contact.calls > 0 && Math.abs(now - contact.callsSince) < CALL_MINUTES[contact.calls] * 60000L)) {
				return;
			}
			if (contact.calls++ == 0) {
				contact.callsSince = now;
			}
		}
		demand.want(contact, false);
	}

	/** Meetings for an invite going on now, ours and of others */
	final java.util.concurrent.atomic.AtomicInteger meetings = new java.util.concurrent.atomic.AtomicInteger();

	/** Somebody asked us for a line and it is not there yet, or an invite is being used: worth staying awake for a moment */
	public boolean somebodyCalls() {
		if (meetings.get() > 0) {
			return true;
		}
		for (LinkContact c : contacts()) {
			if (c.wantedByThem && LinkDemand.wanted(c) && !isConnected(c)) {
				return true;
			}
		}
		return false;
	}

	/** Somebody did something that passed on this line without being a text (a group) */
	void used(LinkContact contact) {
		Session session;
		synchronized (lock) {
			session = sessions.get(contact.id());
		}
		if (session != null) {
			session.usedAt = System.currentTimeMillis();
		}
	}

	boolean lettersWork() {
		return mail.works();
	}

	void leaveGroups(LinkContact contact, byte[] digests) {
		mail.leave(contact, LinkLetter.GROUPS, digests);
	}

	private boolean leaveFrame(LinkContact contact, int type, byte[] data) {
		byte[] content = new byte[data.length + 1];
		content[0] = (byte) type;
		System.arraycopy(data, 0, content, 1, data.length);
		return mail.leave(contact, LinkLetter.FRAME, content);
	}

	/** What would have come on a line, had there been one: only what makes sense without it */
	void frameArrived(LinkContact contact, byte[] content) {
		if (content.length == 10 && content[0] == SecureLink.TYPE_DELETE && content[1] == 1) {
			events.messageDeleted(contact, Arrays.copyOfRange(content, 2, 10));
		} else if (content.length == 1 && content[0] == SecureLink.TYPE_MAILBOX) {
			contact.setMailOut(null); // they do not use the server any more
			contact.forgetPosted();
			persist();
			events.stateChanged(contact); // what was at the server waits here again
		}
	}

	/** How long a file waits for a line: the other device may be asleep */
	private static final int FILE_LINE_MILLIS = 75000;
	/** A phone that sleeps answers at its next waking */
	private static final int ANSWER_MILLIS = 30000;

	/** The line to the contact, made now if it is there without one; null when there is none. Waits. */
	private Session lineTo(LinkContact contact, long millis) {
		long end = System.currentTimeMillis() + millis;
		boolean asked = false;
		while (!closed) {
			Session session;
			synchronized (lock) {
				session = sessions.get(contact.id());
			}
			if (session != null && session.ready && !session.closing && (session.levelKnown || !asked)) {
				return session;
			}
			if ((!asked && !contact.isHere()) || System.currentTimeMillis() > end) {
				return null;
			}
			if (!asked || !LinkDemand.wanted(contact)) {
				open(contact);
			}
			asked = true;
			sleep(100);
		}
		return null;
	}

	/** Who is there, which lines nobody uses, who needs one that nobody asked for */
	private void demandRound() {
		for (LinkContact c : contacts()) {
			boolean before = c.isHere();
			if (c.setHere(demand.applies(c) && isAtServerNow(c)) && before != c.isHere()) {
				events.stateChanged(c);
				if (!before) {
					groups.cameHere(c);
				} else {
					groups.forgetTold(c);
				}
			}
			Session session;
			synchronized (lock) {
				session = sessions.get(c.id());
			}
			if (session == null) {
				if (demand.isDue(c, groups.needLine(c))) {
					open(c);
				}
			} else if (session.ready && session.letters && !session.closing && session.connection.isAtServer() && demand.mayRest(c, session.usedAt, session.syncedAt)) {
				synchronized (session.incoming) {
					if (session.sending > 0 || !session.incoming.isEmpty()) {
						continue;
					}
				}
				executor.execute(() -> {
					if (demand.mayRest(c, session.usedAt, session.syncedAt)) { // still: something may have come right now
						session.rest();
					}
				});
			}
		}
	}

	private boolean isAtServerNow(LinkContact contact) {
		Long told = onlineAtServer.get(contact.id());
		return told != null && Math.abs(System.currentTimeMillis() - told) < Math.max(ONLINE_NEWS_MILLIS, serverEvery * 2500L) && !LinkDemand.justLeft(contact);
	}

	/** The server is asked whether there are letters, and nothing else: the cheapest way for a phone that sleeps. Never waits. */
	public void checkMail() {
		if (serverUsable()) {
			mail.tick();
		}
		lookAtInvites();
	}

	void checking(boolean now, boolean worked) {
		events.checking(now, worked);
	}

	/** What we write to this contact when it is away is left at the server, and it finds it as soon as it opens the app */
	public boolean leavesLetters(LinkContact contact) {
		return contact.viaServer() && contact.mailOut() != null && mail.works();
	}

	/** Values of {@link #whyItWaits}: the chat may not use the server; it may, but the contact has not said yet where its letters go; no room there; too many at once */
	public static final String WAIT_OFF = "off";
	public static final String WAIT_FIRST = "first";
	public static final String WAIT_FULL = "full";
	public static final String WAIT_RATE = "rate";

	/** Why texts for a contact who is away stay on this device instead of waiting at the server; empty = no reason, or a passing one */
	public String whyItWaits(LinkContact contact) {
		if (contact.queued() == 0 || contact.state() == LinkContact.State.ONLINE || !serverEnabled() || serverClosed()) {
			return "";
		}
		if (!contact.viaServer()) {
			return WAIT_OFF;
		}
		if (contact.mailOut() == null) {
			return WAIT_FIRST;
		}
		String trouble = contact.mailTrouble();
		return trouble.isEmpty() ? "" : "rate_limited".equals(trouble) ? WAIT_RATE : WAIT_FULL;
	}

	/** False while the app is not in front (a phone, a hidden window): the server is asked seldom, and at once when it is true again */
	public void setAttentive(boolean attentive) {
		this.attentive = attentive;
		mail.setAttentive(attentive);
		joins.setAttentive(attentive);
	}

	private void flushQueue(Session session) {
		LinkContact contact = session.contact;
		boolean any = false;
		synchronized (contact.flushLock) {
			while (true) {
				LinkContact.Sent text;
				synchronized (contact.queue) {
					if (!contact.doubt.isEmpty() || contact.queue.isEmpty()) {
						break; // first the contact says what it already has, then the rest in order
					}
					text = contact.queue.get(0);
				}
				if (!transmit(session, text)) {
					break;
				}
				synchronized (contact.queue) {
					contact.queue.remove(text); // unless a letter has just been confirmed
				}
				any = true;
			}
		}
		if (any) {
			persist(); // what left is no longer in the saved queue
			events.stateChanged(contact);
		}
	}

	private void pingAll() {
		List<Session> all;
		synchronized (lock) {
			all = new ArrayList<Session>(sessions.values());
		}
		for (final Session s : all) {
			if (!s.ready) {
				continue; // waiting to be accepted: it has its own time limit
			}
			executor.execute(() -> {
				try {
					s.connection.send(SecureLink.TYPE_PING, new byte[0]);
				} catch (IOException | CryptoException e) {
					s.close(false);
				}
			});
		}
	}

	// ---------------------------------------------------------------------------------------- connecting

	private void reconnectAll() {
		if (!closed) {
			for (LinkContact c : contacts()) {
				connectNow(c);
			}
		}
	}

	/** Calls the contact (its addresses in order, then through the relay) unless already connected or calling. */
	public void connectNow(final LinkContact contact) {
		if (closed || !contact.hasKey() || (contact.addresses().isEmpty() && contact.relay().isEmpty() && !(serverEnabled() && contact.viaServer()))) {
			return;
		}
		synchronized (lock) {
			if (sessions.containsKey(contact.id()) || !dialing.add(contact.id())) {
				return;
			}
		}
		final long began = System.currentTimeMillis();
		if (demand.needed(contact) || !contact.isHere()) { // else nobody has to see it
			contact.setState(LinkContact.State.CONNECTING);
			events.stateChanged(contact);
		}
		executor.execute(() -> {
			try {
				dial(contact);
			} finally {
				synchronized (lock) {
					dialing.remove(contact.id());
					if (!sessions.containsKey(contact.id())) {
						contact.setState(LinkContact.State.OFFLINE);
					}
				}
				events.stateChanged(contact);
				if (contact.wantedSince > began && LinkDemand.wanted(contact) && isOnlineAtServer(contact)) {
					connectNow(contact); // asked for while this call was already past the point of making a line
				}
			}
		});
	}

	/** Second byte of CAPS, a set of flags that older versions do not read */
	private static final byte CAP_ANSWERS_PINGS = 1;
	private static final byte CAP_LETTERS = 2;
	private static final byte CAP_RESTS = 4;
	/** Closing waits at most this for the last texts to reach the server */
	private static final int CLOSE_MILLIS = 2500;
	/** Calls of {@link #wakeUp} closer than this are one */
	private static final int WAKE_GAP_MILLIS = 5000;
	private static final int PROBE_MILLIS = 6000;
	/** An older version does not answer, but it sends something every 30 seconds (every 55 a phone that sleeps) */
	private static final int SILENCE_MILLIS = 75000;
	private final java.util.concurrent.atomic.AtomicLong wokenAt = new java.util.concurrent.atomic.AtomicLong();

	/**
	 * Somebody is looking at the chat again, or the device has just woken up: the lines that only look alive are found and made
	 * again, who is not connected is called, and the server learns at once that we are here. Never waits.
	 */
	public void wakeUp() {
		long now = System.currentTimeMillis();
		long before = wokenAt.get();
		if (closed || (now >= before && now - before < WAKE_GAP_MILLIS) || !wokenAt.compareAndSet(before, now)) {
			return;
		}
		List<Session> all;
		synchronized (lock) {
			all = new ArrayList<Session>(sessions.values());
		}
		for (Session s : all) {
			probe(s);
		}
		mail.hurry();
		mail.lookNow();
		joins.hurry();
		lookAtInvites();
		callAway();
	}

	/** Calls who is not connected and tells the server that we are here; the lines that are up are not touched. Never waits. */
	public void callAway() {
		if (!closed) {
			reconnectAll();
			executor.execute(this::serverTick);
		}
	}

	/**
	 * For a phone that sleeps: "I am here" to the server, and a call to the contacts that are there. The schedulers of this class stand
	 * still while the processor does. Never waits.
	 */
	public void tellServer() {
		run(this::serverTick);
		mail.tick();
		lookAtInvites();
	}

	/** Somebody who is not connected was at the server a moment ago: worth staying awake until we meet */
	public boolean somebodyWaits() {
		long now = System.currentTimeMillis();
		for (LinkContact c : contacts()) {
			Long told = onlineAtServer.get(c.id());
			if (told != null && Math.abs(now - told) < ONLINE_NEWS_MILLIS && !isConnected(c) && demand.needed(c)) {
				return true;
			}
		}
		return false;
	}

	/** Tried again at once, and the server is told: the contact may still think that the line is up */
	private void lineFell() {
		try {
			scheduler.schedule(() -> {
				long told = System.currentTimeMillis() - serverToldAt;
				if (told < 0 || told > FELL_GAP_MILLIS) {
					callAway();
				}
			}, 1, TimeUnit.SECONDS);
		} catch (java.util.concurrent.RejectedExecutionException e) {
			// closing
		}
	}

	/** A line that falls again and again does not make a call to the server each time */
	private static final int FELL_GAP_MILLIS = 5000;

	/** Asks the other side whether it is there; without an answer the line is dropped and the contact called again */
	private void probe(final Session session) {
		if (!session.ready || session.closing) {
			return;
		}
		final long asked = System.currentTimeMillis();
		// through the server a phone that sleeps answers only at its next waking: there who lost the line says it (see dropDeadLines)
		if (!session.answersPings || !session.connection.isDirect()) {
			if (asked - session.heardAt > SILENCE_MILLIS) {
				renew(session);
			}
			return;
		}
		try {
			executor.execute(() -> {
				try {
					session.connection.send(SecureLink.TYPE_PING, new byte[] { 1 });
				} catch (IOException | CryptoException e) {
					// no answer will come
				}
			});
			scheduler.schedule(() -> {
				if (session.heardAt < asked) {
					renew(session);
				}
			}, PROBE_MILLIS, TimeUnit.MILLISECONDS);
		} catch (java.util.concurrent.RejectedExecutionException e) {
			// closing
		}
	}

	/** Drops a line that is dead and calls again, without a word to the user: it should not even be noticed */
	private void renew(final Session session) {
		if (closed || session.closing) {
			return;
		}
		executor.execute(() -> {
			session.close(false);
			for (int i = 0; i < 50 && isConnected(session.contact); i++) { // its own thread puts things in order
				try {
					Thread.sleep(100);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					return;
				}
			}
			connectNow(session.contact);
		});
	}

	private boolean isConnected(LinkContact contact) {
		synchronized (lock) {
			return sessions.containsKey(contact.id());
		}
	}

	private void dial(LinkContact contact) {
		LinkTrouble trouble = null;
		if (demand.shouldKnock(contact)) {
			mail.knock(contact);
		}
		boolean good = false;
		boolean other = false;
		Boolean there = null;
		for (String address : demand.tryAddresses(contact) ? contact.addressesToTry() : Collections.<String>emptyList()) {
			Object[] hp = LinkNet.splitAddress(address);
			if (hp != null && LinkNet.isPublicV4((String) hp[0])) {
				// one where it answered and the last one it had; before spending time on older ones, the server if it is there
				boolean worked = contact.hasWorked(address);
				if (worked ? good : other) {
					there = there == null ? Boolean.valueOf(isOnlineAtServer(contact)) : there;
					if (there) {
						continue;
					}
				}
				good |= worked;
				other |= !worked;
			}
			// the last key, then the one before: the other side may not have received the confirmation of the last one
			for (byte[] key : new byte[][] { contact.latestKeyCopy(), contact.previousKeyCopy() }) {
				if (hp == null || key == null || closed || isConnected(contact)) {
					continue;
				}
				LinkConnection connection;
				try {
					connection = LinkDialer.connect((String) hp[0], (Integer) hp[1], SecureLink.knownContact(me, key, contact.peerStatic()), proxy(),
							atServer(contact) && !LinkNet.isPublicV4((String) hp[0]) ? REDIAL_LAN_MILLIS : REDIAL_CONNECT_MILLIS);
				} catch (LinkDialer.UnreachableException e) {
					trouble = LinkTrouble.worse(trouble, LinkTrouble.of(e, (String) hp[0], false, proxy() != null));
					break; // next address
				} catch (IOException | CryptoException e) {
					trouble = LinkTrouble.worse(trouble, LinkTrouble.NOT_RECOGNIZED);
					continue;
				}
				contact.addressWorked(address, System.currentTimeMillis());
				runSession(contact, connection, true, null);
				return;
			}
		}
		if (isConnected(contact)) {
			return;
		}
		contact.setTrouble(trouble);
		Object[] relay = LinkNet.splitAddress(contact.relay());
		byte[] key = contact.latestKeyCopy();
		if (relay == null) {
			dialViaServer(contact);
			return;
		}
		if (key == null || closed) {
			return;
		}
		// both sides arrive at the same relay with a token made from their shared key; the smaller fingerprint calls
		boolean initiator = compare(myFingerprint, contact.fingerprint()) < 0;
		try {
			SecureLink link;
			if (initiator) {
				link = SecureLink.knownContact(me, key, contact.peerStatic());
			} else {
				link = SecureLink.responder(me, candidates());
			}
			LinkConnection connection = LinkDialer.meetViaRelay((String) relay[0], (Integer) relay[1], LinkRelay.token(key), link,
					proxy());
			if (initiator) {
				runSession(contact, connection, true, null);
			} else {
				onAccepted(connection, link.matched());
			}
			return;
		} catch (IOException | CryptoException e) {
			// nobody arrived: the next round tries again
		}
		dialViaServer(contact);
	}

	// ------------------------------------------------------------------------------------------------ server

	/** How often we tell the server we are here and look up the contacts that are not connected. */
	private static final int SERVER_TICK_SECONDS = 60;
	/** How often it is checked whether that time has come: the server may ask for another one */
	private static final int SERVER_LOOK_SECONDS = 10;
	private volatile int serverEvery = SERVER_TICK_SECONDS;
	private volatile long serverToldAt;
	/** The server answers about all the contacts together (since 0.1.4) */
	private volatile boolean serverTellsAll;
	/** Contact id to when the server said it is online; removed when it says it is not */
	private final Map<String, Long> onlineAtServer = new java.util.concurrent.ConcurrentHashMap<String, Long>();
	/** Ids of the contacts that were online at the server and did not come to the last meeting */
	private final Set<String> missed = java.util.concurrent.ConcurrentHashMap.newKeySet();
	private static final int SERVER_LOOKUPS_PER_TICK = 30;
	private volatile ServerIdentity serverIdentity;
	private volatile String serverStatus = "";
	private volatile String serverSeen;
	private final Object serverTickLock = new Object();

	/** True when a SCPT Link Server is set and the user did not refuse it: new chats use it by themselves when the direct way fails. */
	public boolean serverEnabled() {
		synchronized (lock) {
			return !state.serverOff && !state.serverUrl.isEmpty();
		}
	}

	/** False = never go through a server, whatever the chats and the invites say */
	public boolean serverAllowed() {
		synchronized (lock) {
			return !state.serverOff;
		}
	}

	/** Switching it off also deletes our record at the server, as far as it can be reached */
	public void setServerAllowed(boolean allowed) {
		final LinkServerClient previous = serverClient();
		final boolean knewUs;
		synchronized (lock) {
			if (state.serverOff == !allowed) {
				return;
			}
			state.serverOff = !allowed;
			knewUs = state.serverTold;
			state.serverTold = false;
		}
		persist();
		serverStatus = "";
		if (previous != null && !allowed) {
			forgetMe(previous, serverUrl(), knewUs);
		} else if (allowed && serverEnabled() && !closed) {
			executor.execute(() -> {
				announceHandle();
				serverTick();
			});
		}
	}

	private static final int FORGET_SECONDS = 30;

	/** Who has no line now would go on leaving letters where we do not look any more: they are told there, then the server forgets us */
	private void forgetMe(final LinkServerClient server, final String url, boolean knewUs) {
		final List<LinkContact> writing = new ArrayList<LinkContact>();
		for (LinkContact c : contacts()) {
			if (c.viaServer() && c.rests() && c.mailOut() != null && !isConnected(c)) {
				writing.add(c);
			}
		}
		synchronized (lock) {
			if (state.serverKey == null || !knewUs) {
				return; // it never knew us, and does not have to hear of us now
			}
		}
		executor.execute(() -> {
			boolean told = false;
			for (LinkContact c : writing) {
				try {
					mail.put(server, c, LinkLetter.FRAME, new byte[] { SecureLink.TYPE_MAILBOX });
					told = true;
				} catch (IOException | CryptoException e) {
					// they notice at the next line
				}
			}
			Runnable forget = () -> {
				if (serverEnabled() && url.equals(serverUrl())) {
					return; // back there in the meantime
				}
				try {
					server.forget(serverIdentity());
				} catch (IOException e) {
					// the server is unreachable: the record expires there by itself
				}
			};
			if (!told) {
				forget.run();
				return;
			}
			try {
				scheduler.schedule(() -> run(forget), FORGET_SECONDS, TimeUnit.SECONDS); // what we left goes with us: time to read it
			} catch (java.util.concurrent.RejectedExecutionException e) {
				forget.run();
			}
		});
	}

	public String serverUrl() {
		synchronized (lock) {
			return state.serverUrl;
		}
	}

	public String serverCode() {
		synchronized (lock) {
			return state.serverCode;
		}
	}

	public String serverUsername() {
		synchronized (lock) {
			return state.serverUsername;
		}
	}

	/** Whether the server may tell our contacts the address we are reachable at (they must also be known to us). */
	public boolean serverShareAddress() {
		synchronized (lock) {
			return state.serverShare;
		}
	}

	/** Result of the last talk with the server: empty = nothing yet, "ok", or what went wrong. */
	public String serverStatus() {
		return serverStatus;
	}

	/**
	 * Saves the server settings; an empty {@code url} switches the server mode off. The server learns our public key, the
	 * user name (if any), the profile name and, when {@code shareAddress} is set, our address for the contacts we know.
	 *
	 * @return false when {@code url} is not an http(s) address
	 */
	public boolean saveServerSettings(String url, String code, String username, boolean shareAddress) {
		String u = url == null ? "" : url.trim();
		while (u.endsWith("/")) {
			u = u.substring(0, u.length() - 1);
		}
		if (!u.isEmpty() && !LinkServerClient.isValidUrl(u)) {
			return false;
		}
		final LinkServerClient previous = serverClient();
		final String previousUrl = serverUrl();
		final boolean knewUs;
		synchronized (lock) {
			knewUs = state.serverTold;
			if (!u.equals(state.serverUrl)) {
				state.serverTold = false; // together with the address: the round of the new server can start at once
				state.serverFast = "";
				mail.hurry();
				for (LinkContact c : state.contacts) {
					c.forgetPosted(); // it was left at the other server
				}
			}
			state.serverUrl = u;
			state.serverCode = code == null ? "" : code.trim();
			state.serverUsername = username == null ? "" : username.trim();
			state.serverShare = shareAddress;
		}
		persist();
		serverStatus = "";
		if (previous != null && !previousUrl.equals(u)) {
			// leaving a server (or switching to another): the record there is deleted, as far as it can be reached
			forgetMe(previous, previousUrl, knewUs);
		}
		if (serverEnabled() && !closed) {
			executor.execute(() -> {
				announceHandle();
				serverTick();
			});
		}
		return true;
	}

	/**
	 * Talks to the server now (instead of at the next round) and tells how it went: "ok", or what the server answered, for example that
	 * the user name belongs to somebody else. Blocks: not for the screen thread.
	 */
	public String serverCheck() {
		if (!serverEnabled()) {
			return "ok";
		}
		mail.hurry();
		synchronized (serverTickLock) {
			serverRound();
			if (serverUnused) {
				tryTheDoor();
			}
		}
		return serverStatus;
	}

	LinkServerClient serverClient() {
		String url;
		String code;
		synchronized (lock) {
			url = state.serverOff ? "" : state.serverUrl;
			code = state.serverCode;
		}
		return url.isEmpty() ? null : new LinkServerClient(url, code, proxy()).withBell(mail.bell);
	}

	/** The key that signs for the server, made on first use and kept in the sealed state. */
	ServerIdentity serverIdentity() {
		ServerIdentity id = serverIdentity;
		if (id != null) {
			return id;
		}
		boolean created = false;
		synchronized (lock) {
			if (serverIdentity == null) {
				try {
					serverIdentity = state.serverKey == null ? null : ServerIdentity.fromBytes(state.serverKey);
				} catch (IOException e) {
					serverIdentity = null;
				}
				if (serverIdentity == null) {
					serverIdentity = ServerIdentity.generate();
					state.serverKey = serverIdentity.toBytes();
					created = true;
				}
			}
			id = serverIdentity;
		}
		if (created) {
			persist();
		}
		return id;
	}

	/** Our handle at the server: what a contact needs to find us there. */
	public String serverHandle() {
		return serverIdentity().handle();
	}

	/** Tells every connected contact our handle (inside the encrypted session). */
	private void announceHandle() {
		if (!serverEnabled()) {
			return;
		}
		List<Session> online;
		synchronized (lock) {
			online = new ArrayList<Session>(sessions.values());
		}
		for (Session s : online) {
			sendServerHandle(s);
			s.reply(() -> sendMailbox(s));
		}
	}

	/** Lets this chat use the server (or not): the contact learns our handle only while it is on */
	public void setViaServer(LinkContact contact, boolean on) {
		boolean enable = on && serverEnabled();
		if (!enable && contact.viaServer() && !isConnected(contact) && contact.rests()) {
			leaveFrame(contact, SecureLink.TYPE_MAILBOX, new byte[0]); // with a line it would be told there
		}
		contact.setViaServer(enable);
		persist();
		Session session;
		synchronized (lock) {
			session = sessions.get(contact.id());
		}
		if (session != null) {
			sendServerHandle(session);
			session.reply(() -> sendMailbox(session));
		}
		if (enable && !closed) {
			executor.execute(this::serverTick);
		}
	}

	private void sendServerHandle(Session session) {
		if (!serverEnabled() || !session.contact.viaServer()) {
			return;
		}
		try {
			session.connection.send(SecureLink.TYPE_SERVER_HANDLE, serverIdentity().handle().getBytes(StandardCharsets.US_ASCII));
		} catch (IOException | CryptoException e) {
			session.close(false);
		}
	}

	private void onServerHandle(LinkContact contact, byte[] data) {
		String handle = new String(data, StandardCharsets.US_ASCII);
		if (data.length != 32 || !handle.matches("[0-9a-f]{32}") || handle.equals(contact.serverHandle())) {
			return;
		}
		contact.setServerHandle(handle);
		persist();
		// the new contact may now learn our address: tell the server at once, not at the next round
		executor.execute(this::serverTick);
	}

	/** Values of {@link #serverStatus} that the apps have words for */
	public static final String SERVER_CLOSED = "closed";
	public static final String SERVER_BUSY = "busy";
	/** Without the code there is nothing to do there: asked again only now and then, or when the settings change */
	private static final long CLOSED_MILLIS = 30 * 60000L;
	private volatile long closedAt;
	/** The last round had no reason to call the server, so nothing is known about it */
	private volatile boolean serverUnused;

	/** Whether the server would let us in, for who has not used it yet: only when somebody asks, never in the background */
	private void tryTheDoor() {
		LinkServerClient server = serverClient();
		if (server == null) {
			return;
		}
		try {
			if (server.info().codeRequired) {
				try {
					server.letters(Collections.<String>emptyList()); // nothing to take: only the code matters
				} catch (ServerException e) {
					if (e.status() != 404) { // a server before 0.1.5 let us in and does not know letters
						throw e;
					}
				}
			}
			setServerStatus("ok");
		} catch (IOException e) {
			serverFailed(e);
		}
	}

	/** The server lets in only who has its access code, and ours is missing or wrong */
	public boolean serverClosed() {
		return serverEnabled() && SERVER_CLOSED.equals(serverStatus);
	}

	private boolean keepOut() {
		return serverClosed() && Math.abs(System.currentTimeMillis() - closedAt) < CLOSED_MILLIS;
	}

	void serverFailed(IOException e) {
		if (isCodeNeeded(e)) {
			closedAt = System.currentTimeMillis();
			onlineAtServer.clear();
			setServerStatus(SERVER_CLOSED);
		} else if (e instanceof ServerException && "busy".equals(((ServerException) e).code())) {
			serverEvery = 12 + (int) (Math.random() * 10); // sooner than usual, and not all together
			setServerStatus(SERVER_BUSY);
		} else {
			setServerStatus(e.getMessage() == null ? e.toString() : e.getMessage());
		}
	}

	/** Our public IPv4 address if somebody can tell it (the router, or the server), else null. Blocks: not for the screen thread. */
	public String publicHost() {
		LinkUpnp u = upnp;
		String host = u == null ? null : u.externalAddress();
		if (host == null) {
			host = serverSeen;
		}
		LinkServerClient server = serverClient();
		if (host == null && server != null && proxy() == null) {
			try {
				host = server.info().seenAddress;
			} catch (IOException e) {
				return null;
			}
		}
		return host != null && LinkNet.isLiteral(host) && LinkNet.isPublicV4(host) ? host : null;
	}

	private void serverTickIfDue() {
		long passed = System.currentTimeMillis() - serverToldAt;
		if (passed < 0 || passed >= serverEvery * 1000L - 2000) {
			serverTick();
		}
	}

	boolean atServer(LinkContact contact) {
		return serverEnabled() && contact.viaServer() && !contact.serverHandle().isEmpty();
	}

	/** Every minute, or as often as the server asks: "I am here" to the server, then the address of the contacts who are not connected. Never throws. */
	private void serverTick() {
		if (closed || !serverEnabled() || keepOut()) {
			return;
		}
		synchronized (serverTickLock) {
			serverRound();
		}
	}

	private void serverRound() {
		try {
			String url = serverUrl();
			LinkServerClient server = serverClient();
			ServerIdentity id = serverIdentity();
			serverToldAt = System.currentTimeMillis();
			List<String> allow = new ArrayList<String>();
			List<String> calling = new ArrayList<String>();
			List<LinkContact> away = new ArrayList<LinkContact>();
			List<LinkContact> shared = new ArrayList<LinkContact>();
			String user;
			String name;
			boolean share;
			synchronized (lock) {
				user = state.serverUsername;
				name = state.profileName.replaceAll("[\\p{Cntrl}]", " ").trim();
				share = state.serverShare;
				for (LinkContact c : state.contacts) {
					String handle = c.serverHandle();
					if (c.viaServer() && !handle.isEmpty()) {
						allow.add(handle);
						shared.add(c);
						if (!sessions.containsKey(c.id())) {
							away.add(c);
							if (demand.needed(c)) {
								calling.add(handle);
							}
						}
					}
				}
			}
			if (allow.isEmpty() && user.isEmpty()) {
				// no chat uses the server and no public name is wanted: the server is not told anything
				serverUnused = true;
				if (!SERVER_CLOSED.equals(serverStatus) && !"ok".equals(serverStatus)) { // these two were found out by serverCheck
					setServerStatus(""); // nobody asked it: "ok" would be a guess
				}
				return;
			}
			serverUnused = false;
			boolean first;
			synchronized (lock) {
				if (server == null || state.serverOff || !url.equals(state.serverUrl)) {
					return; // changed in the meantime: this server must not hear of it, the new one has its own round
				}
				first = !state.serverTold;
				state.serverTold = true;
			}
			if (first) {
				persist();
			}
			LinkUpnp mapped = upnp;
			int port = share ? (mapped != null && mapped.externalPort() > 0 ? mapped.externalPort() : listener.port()) : 0;
			// the server tells us the address it sees; each contact gets it sealed, readable by that contact only
			String seen = serverSeen;
			LinkServerClient.Presence p;
			try {
				p = server.presence(id, user, name, "ScreepT", allow, sealedAddresses(id, seen, port, shared), calling);
			} catch (ServerException e) {
				String lower = user.toLowerCase(java.util.Locale.ROOT);
				if (!"bad_username".equals(e.code()) || lower.equals(user)) {
					throw e;
				}
				user = lower; // servers before 0.1.3 refuse capital letters
				p = server.presence(id, user, name, "ScreepT", allow, sealedAddresses(id, seen, port, shared), calling);
			}
			onNamedInvites(id, p.invites);
			if (port > 0 && p.seenAddress != null && !p.seenAddress.equals(seen)) {
				serverSeen = p.seenAddress;
				noteOwnAddress(p.seenAddress, true);
				server.presence(id, user, name, "ScreepT", allow, sealedAddresses(id, serverSeen, port, shared), calling);
			}
			serverTellsAll = p.contacts != null;
			serverEvery = p.everySeconds > 0 ? Math.max(15, Math.min(300, p.everySeconds)) : SERVER_TICK_SECONDS;
			if (p.contacts != null) {
				for (LinkContact c : shared) { // also of who is connected: when a line falls it is known at once where to go
					heard(id, c, p.contacts.get(c.serverHandle()));
				}
				dropDeadLines(p.contacts);
			} else {
				for (LinkContact c : away.subList(0, Math.min(away.size(), SERVER_LOOKUPS_PER_TICK))) {
					heard(id, c, server.lookup(id, c.serverHandle()));
				}
			}
			for (LinkContact c : away) {
				LinkServerClient.Found found = p.contacts == null ? null : p.contacts.get(c.serverHandle());
				if (found != null && LinkDemand.calledAfterLine(c, (int) found.calledSecondsAgo) && demand.applies(c)) {
					demand.want(c, true); // it looks for us
				} else if (onlineAtServer.containsKey(c.id())) {
					connectNow(c); // it is there: no need to wait for the next round
				}
			}
			String fast = server.fastPath();
			boolean learned;
			synchronized (lock) {
				learned = !fast.isEmpty() && !fast.equals(state.serverFast);
				if (learned) {
					state.serverFast = fast;
				}
			}
			if (learned) {
				persist();
			}
			setServerStatus("ok");
		} catch (IOException e) {
			serverFailed(e);
		} catch (RuntimeException e) {
			setServerStatus(e.toString());
		}
	}

	/** @param found what the server says of the contact, null when it does not know it (or it does not list us) */
	private void heard(ServerIdentity id, LinkContact c, LinkServerClient.Found found) {
		if (found == null || !found.online) {
			onlineAtServer.remove(c.id());
		} else {
			c.seenAt(System.currentTimeMillis());
			onlineAtServer.put(c.id(), System.currentTimeMillis());
		}
		byte[] key = c.latestKeyCopy();
		String address = found != null && found.sealed != null && key != null ? ServerAddress.open(key, c.serverHandle(), id.handle(), found.sealed) : null;
		if (address != null) {
			rememberAddress(c, address);
		}
	}

	/** A contact that is looking for us while we think we are connected: our line is older than its call, so it is dead. */
	private void dropDeadLines(Map<String, LinkServerClient.Found> told) {
		long now = System.currentTimeMillis();
		List<Session> all;
		synchronized (lock) {
			all = new ArrayList<Session>(sessions.values());
		}
		for (Session s : all) {
			LinkServerClient.Found found = told.get(s.contact.serverHandle());
			if (found != null && s.ready && found.calledSecondsAgo >= 0 && now - found.calledSecondsAgo * 1000 > s.startedAt + CALL_MARGIN_MILLIS) {
				onlineAtServer.put(s.contact.id(), now);
				s.contact.wantedUntil = now + LinkDemand.wantLasts;
				renew(s);
			}
		}
	}

	/** The server counts in seconds, and the call of a contact may have crossed the start of this line */
	private static final int CALL_MARGIN_MILLIS = 5000;

	private Map<String, String> sealedAddresses(ServerIdentity id, String seen, int port, List<LinkContact> contacts) {
		Map<String, String> out = new LinkedHashMap<String, String>();
		if (seen == null || seen.isEmpty() || port <= 0) {
			return out;
		}
		String address = (seen.indexOf(':') >= 0 ? "[" + seen + "]" : seen) + ":" + port;
		for (LinkContact c : contacts) {
			byte[] key = c.latestKeyCopy();
			if (key != null) {
				try {
					out.put(c.serverHandle(), ServerAddress.seal(key, id.handle(), c.serverHandle(), address));
				} catch (CryptoException e) {
					// this contact simply gets none
				}
			}
		}
		return out;
	}

	private void setServerStatus(String status) {
		String before = serverStatus;
		serverStatus = status;
		if (!status.equals(before)) {
			events.serverStatusChanged();
		}
		if (!status.isEmpty() && !status.equals("ok") && !status.equals(before) && !status.equals(SERVER_CLOSED) && !status.equals(SERVER_BUSY)) {
			events.problem("Server: " + status);
		}
	}

	/** The server told us where a contact is reachable: from now on it is dialled there first. */
	private void rememberAddress(LinkContact contact, String address) {
		List<String> known = contact.addresses();
		if (!known.isEmpty() && address.equals(known.get(0))) {
			return;
		}
		setAddresses(contact, merge(Arrays.asList(address), contact), contact.relay());
	}

	/**
	 * Last resort for a contact that cannot be dialled: when the server says it is online, both meet at a pipe of the server
	 * (token from their shared continuity key) and the usual handshake runs through it. Only when the contact is online there,
	 * so offline contacts cost the server nothing.
	 */
	private void dialViaServer(LinkContact contact) {
		if (isOnlineAtServer(contact) && !isConnected(contact) && !demand.applies(contact)) {
			mail.knock(contact);
		}
		for (int turn = 0; turn < ROOM_TURNS && !closed && !isConnected(contact) && isOnlineAtServer(contact) && demand.needed(contact); turn++) {
			if (meetAtServer(contact, turn > 0 || missed.contains(contact.id()))) {
				missed.remove(contact.id());
				return;
			}
			missed.add(contact.id());
		}
	}

	private boolean isOnlineAtServer(LinkContact contact) {
		LinkServerClient server = serverClient();
		if (server == null || !contact.hasKey() || !atServer(contact) || keepOut()) {
			return false;
		}
		if (serverTellsAll) { // the next round says it, for everybody in one call
			Long told = onlineAtServer.get(contact.id());
			if (told != null && Math.abs(System.currentTimeMillis() - told) < ONLINE_NEWS_MILLIS) {
				return true;
			}
			if (!LinkDemand.wanted(contact)) {
				return false;
			} // somebody is waiting for this chat, and the contact may have come after the last round: ask now
		}
		try {
			LinkServerClient.Found found = server.lookup(serverIdentity(), contact.serverHandle());
			return found.found && found.online;
		} catch (IOException e) {
			if (isCodeNeeded(e)) {
				serverFailed(e);
			}
			return false;
		}
	}

	/**
	 * @param again nobody came last time. A line that dropped while the key was changing leaves one side a key behind, and with
	 *              different keys the two wait in different rooms: so in turns, by the clock, one of the sides uses the key before.
	 * @return true when they met, however long the session lasted
	 */
	private boolean meetAtServer(LinkContact contact, boolean again) {
		LinkServerClient server = serverClient();
		byte[] key = contact.latestKeyCopy();
		if (server == null || key == null) {
			return false;
		}
		boolean initiator = compare(myFingerprint, contact.fingerprint()) < 0;
		int waitMillis = FIRST_WAIT_MILLIS;
		if (again) {
			long now = System.currentTimeMillis();
			long turn = now / ROOM_MILLIS;
			waitMillis = Math.max(1000, (int) ((turn + 1) * ROOM_MILLIS - now));
			byte[] older = contact.previousKeyCopy();
			if (older != null && turn % 3 == (initiator ? 1 : 2)) {
				key = older;
			}
		}
		try {
			SecureLink link = initiator ? SecureLink.knownContact(me, key, contact.peerStatic()) : SecureLink.responder(me, candidates());
			LinkConnection connection = LinkDialer.meetViaServer(server, LinkRelay.token(key), initiator ? 0 : 1, link, waitMillis);
			if (initiator) {
				runSession(contact, connection, true, null);
			} else {
				onAccepted(connection, link.matched());
			}
			return true;
		} catch (IOException | CryptoException e) {
			return false; // nobody came
		}
	}

	/** How long the first meeting is waited for: the other side hears of it from the server within its next update */
	private static final int FIRST_WAIT_MILLIS = 70000;
	private static final int ROOM_MILLIS = 30000;
	private static final int ROOM_TURNS = 5;
	private static final int ONLINE_NEWS_MILLIS = 90000;

	private static int compare(byte[] a, byte[] b) {
		for (int i = 0; i < a.length && i < b.length; i++) {
			int d = (a[i] & 0xff) - (b[i] & 0xff);
			if (d != 0) {
				return d;
			}
		}
		return a.length - b.length;
	}

	// ------------------------------------------------------------------------------- contact housekeeping

	/** Names the contact by hand; an empty name gives it back the name the contact announces itself. */
	public void rename(LinkContact contact, String name) {
		String wanted = name.trim();
		if (wanted.isEmpty()) {
			String own = contact.announcedName();
			if (own.isEmpty()) {
				return;
			}
			contact.setName(own);
			contact.setNameCustom(false);
		} else if (!wanted.equals(contact.name())) {
			contact.setName(wanted);
			contact.setNameCustom(true);
		}
		persist();
		events.contactsChanged();
	}

	// ------------------------------------------------------------------------------------------- own profile

	static final int MAX_PROFILE_NAME = 40;
	/** Largest profile picture: it travels in pieces, and only when the contact does not have it yet. */
	public static final int MAX_AVATAR_BYTES = 1024 * 1024;

	/** How we present ourselves to the contacts (empty = not set). */
	public String profileName() {
		synchronized (lock) {
			return state.profileName;
		}
	}

	public boolean notifyEnabled() {
		synchronized (lock) {
			return state.notify;
		}
	}

	public boolean alwaysOnTop() {
		synchronized (lock) {
			return state.alwaysOnTop;
		}
	}

	/** The chats kept on top of the list, in the order they were chosen: "c" + contact id or "g" + group id */
	public List<String> favourites() {
		synchronized (lock) {
			return new ArrayList<String>(state.favourites);
		}
	}

	/** @return false when there are already {@link #MAX_FAVOURITES} */
	public boolean setFavourite(String chat, boolean wanted) {
		List<String> groupIds = groups.ids();
		synchronized (lock) {
			List<String> alive = new ArrayList<String>();
			for (LinkContact c : state.contacts) {
				alive.add("c" + c.id());
			}
			for (String id : groupIds) {
				alive.add("g" + id);
			}
			state.favourites.retainAll(alive); // a chat that is gone does not take a place
			if (!wanted) {
				state.favourites.remove(chat);
			} else if (!state.favourites.contains(chat)) {
				if (state.favourites.size() >= MAX_FAVOURITES) {
					return false;
				}
				state.favourites.add(chat);
			}
		}
		persist();
		return true;
	}

	/**
	 * True when the two find each other again even if both addresses change: through their relay, or the server when it answers and
	 * both use it. Otherwise it takes a new invite.
	 */
	public boolean meetsWithoutAddress(LinkContact contact) {
		return !contact.relay().isEmpty() || (serverEnabled() && "ok".equals(serverStatus) && contact.viaServer() && !contact.serverHandle().isEmpty());
	}

	/** Window preferences, kept with the rest of the chat state. */
	public void setWindowPrefs(boolean notify, boolean onTop) {
		synchronized (lock) {
			state.notify = notify;
			state.alwaysOnTop = onTop;
		}
		persist();
	}

	/** Our profile picture (JPEG/PNG bytes, at most {@link #MAX_AVATAR_BYTES}), or null. */
	public byte[] profileAvatar() {
		synchronized (lock) {
			return state.profileAvatar == null ? null : state.profileAvatar.clone();
		}
	}

	/** Saves our name and picture and tells every contact that is online; the others get it at the next session. */
	public void setProfile(String name, byte[] avatar) {
		String clean = cleanName(name);
		byte[] pic = avatar == null || avatar.length == 0 || avatar.length > MAX_AVATAR_BYTES ? null : avatar.clone();
		List<Session> online;
		synchronized (lock) {
			state.profileName = clean;
			state.profileAvatar = pic;
			online = new ArrayList<Session>(sessions.values());
		}
		persist();
		for (Session s : online) {
			sendProfile(s);
		}
		if (serverEnabled() && !closed) {
			executor.execute(this::serverTick); // the name shown at the server follows at once
		}
	}

	private void sendProfile(Session session) {
		String name;
		byte[] pic;
		synchronized (lock) {
			name = state.profileName;
			pic = state.profileAvatar;
		}
		try { // also when both are empty: the contact may still have the old ones
			session.connection.send(SecureLink.TYPE_PROFILE, profileFrame(name, pic));
		} catch (IOException | CryptoException e) {
			session.close(false);
		}
	}

	static byte[] profileFrame(String name, byte[] pic) {
		byte[] n = name.getBytes(StandardCharsets.UTF_8);
		int h = pic == null ? 0 : 32;
		byte[] out = new byte[3 + n.length + h];
		out[0] = 2;
		out[1] = (byte) (n.length >> 8);
		out[2] = (byte) n.length;
		System.arraycopy(n, 0, out, 3, n.length);
		if (pic != null) {
			System.arraycopy(sha256(pic), 0, out, 3 + n.length, 32);
		}
		return out;
	}

	private void onProfile(Session session, byte[] data) {
		LinkContact contact = session.contact;
		if (data.length < 3 || data[0] != 2) {
			return; // another format: ignored
		}
		int n = ((data[1] & 0xff) << 8) | (data[2] & 0xff);
		int rest = data.length - 3 - n;
		if (n > data.length - 3 || (rest != 0 && rest != 32)) {
			return;
		}
		String name = cleanName(new String(data, 3, n, StandardCharsets.UTF_8));
		String before = contact.announcedName();
		contact.setAnnouncedName(name);
		if (!name.isEmpty() && !contact.isNameCustom()) {
			contact.setName(name);
		}
		boolean ask = false;
		if (rest == 0) {
			contact.setAvatar(null);
		} else {
			byte[] hash = Arrays.copyOfRange(data, 3 + n, data.length);
			byte[] have = contact.avatar();
			if (have == null || !Arrays.equals(sha256(have), hash)) {
				session.picHash = hash;
				session.picBuf = null;
				session.picGot = 0;
				ask = true;
			}
		}
		persist();
		events.contactsChanged();
		if (!before.isEmpty() && !name.isEmpty() && !before.equals(name)) {
			events.profileChanged(contact, before, name);
		}
		if (ask) {
			try {
				session.connection.send(SecureLink.TYPE_PROFILE_GET, new byte[0]);
			} catch (IOException | CryptoException e) {
				session.close(false);
			}
		}
	}

	/** The contact wants our picture: sent in pieces (a frame holds about 16 KB). */
	private void sendPicture(Session session) {
		byte[] pic = profileAvatar();
		if (pic == null) {
			return;
		}
		try {
			for (int off = 0; off < pic.length; off += MAX_CHUNK_BYTES) {
				int len = Math.min(MAX_CHUNK_BYTES, pic.length - off);
				byte[] frame = new byte[8 + len];
				putInt(frame, 0, off);
				putInt(frame, 4, pic.length);
				System.arraycopy(pic, off, frame, 8, len);
				session.connection.send(SecureLink.TYPE_PROFILE_PIC, frame);
			}
		} catch (IOException | CryptoException e) {
			session.close(false);
		}
	}

	private void onPicturePiece(Session session, byte[] data) {
		if (data.length < 9 || session.picHash == null) {
			return; // nobody asked for it
		}
		int off = getInt(data, 0);
		int total = getInt(data, 4);
		if (total <= 0 || total > MAX_AVATAR_BYTES || off < 0) {
			session.picHash = null;
			return;
		}
		if (off == 0) {
			session.picBuf = new byte[total];
			session.picGot = 0;
		}
		int len = data.length - 8;
		if (session.picBuf == null || session.picBuf.length != total || off != session.picGot || off + len > total) {
			session.picHash = null;
			session.picBuf = null;
			return;
		}
		System.arraycopy(data, 8, session.picBuf, off, len);
		session.picGot += len;
		if (session.picGot == total) {
			byte[] pic = session.picBuf;
			boolean ok = Arrays.equals(sha256(pic), session.picHash);
			session.picHash = null;
			session.picBuf = null;
			if (ok) {
				session.contact.setAvatar(pic);
				persist();
				events.contactsChanged();
			}
		}
	}

	private static void putInt(byte[] b, int at, int v) {
		b[at] = (byte) (v >>> 24);
		b[at + 1] = (byte) (v >>> 16);
		b[at + 2] = (byte) (v >>> 8);
		b[at + 3] = (byte) v;
	}

	private static int getInt(byte[] b, int at) {
		return ((b[at] & 0xff) << 24) | ((b[at + 1] & 0xff) << 16) | ((b[at + 2] & 0xff) << 8) | (b[at + 3] & 0xff);
	}

	/** One line, no control characters, at most {@link #MAX_PROFILE_NAME} characters. */
	static String cleanName(String name) {
		String s = screept.crypter.group.ShownName.of(name).replaceAll("\\s+", " ");
		return screept.crypter.group.ShownName.cut(s, MAX_PROFILE_NAME).trim();
	}

	public void setAddresses(LinkContact contact, List<String> addresses, String relay) {
		contact.addressesTriedAt = 0;
		contact.setAddresses(addresses);
		contact.setRelay(relay);
		persist();
		events.contactsChanged();
	}

	public void setVerified(LinkContact contact, boolean verified) {
		contact.setVerified(verified);
		persist();
		events.contactsChanged();
	}

	/** Deletes the contact with its key and what waited for it; if it calls again it is a stranger. */
	public void remove(LinkContact contact) {
		Session session;
		synchronized (lock) {
			state.contacts.remove(contact);
			session = sessions.remove(contact.id());
		}
		if (session != null) {
			session.close(true);
		}
		persist();
		events.contactsChanged();
	}

	/** A contact known only by a code takes the name it has in a group of ours, until it tells its own. Not on the window thread. */
	public void nameFromGroups() {
		boolean changed = false;
		for (LinkContact c : contacts()) {
			if (!c.isNameCustom() && c.announcedName().isEmpty() && c.name().equals(codeName(c))) {
				String name = groups.nameInGroups(c);
				if (name != null && !name.isEmpty()) {
					c.setName(name);
					changed = true;
				}
			}
		}
		if (changed) {
			persist();
			events.contactsChanged();
		}
	}

	private static String codeName(LinkContact c) {
		return "Contact " + c.id().substring(0, 6);
	}

	/** Ends the connection with a goodbye. The next automatic round (or {@link #connectNow}) calls the contact again. */
	public void disconnect(LinkContact contact) {
		Session session;
		synchronized (lock) {
			session = sessions.get(contact.id());
		}
		if (session != null) {
			session.resting = true; // the line goes, we stay
			session.close(true, new byte[] { 1 }, 1);
		}
	}

	void persist() {
		try {
			synchronized (lock) {
				if (!sealed) {
					if (!closed) {
						noteInvites();
					}
					store.save(state);
				}
			}
		} catch (IOException | CryptoException e) {
			events.problem("Could not save the chat contacts: " + e.getMessage());
		}
	}

	/** Contacts, settings and groups as they are now, sealed, by file name: what {@link LinkBackup} takes. Never read from the disk while they are being written. */
	public Map<String, byte[]> savedFiles() throws IOException, CryptoException {
		Map<String, byte[]> files;
		synchronized (lock) {
			if (sealed) {
				throw new IOException("The chat is closed");
			}
			store.save(state);
			files = store.files();
		}
		byte[] ofGroups = groups.savedFile();
		if (ofGroups != null) {
			files.put("link-groups.scpt", ofGroups);
		}
		return files;
	}

	private static void sleep(long millis) {
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private static void closeQuietly(Closeable c) {
		try {
			c.close();
		} catch (IOException ignored) {
			// nothing to do
		}
	}

	/** Says goodbye to everyone and stops listening. The identity belongs to the caller. */
	@Override
	public void close() {
		synchronized (closeLock) { // the window and the end of ScreepT can both ask: the second waits for the first, then there is nothing left
			if (!executor.isShutdown()) {
				closeNow();
			}
		}
	}

	private void closeNow() {
		stopTaking();
		stored(); // the last ones: or they would come again, and be shown twice, the next time
		if (!closed) {
			mail.leaveAll(CLOSE_MILLIS);
		}
		closed = true;
		List<Session> all;
		synchronized (lock) {
			all = new ArrayList<Session>(sessions.values());
			noteInvites();
			invites.clear();
		}
		List<java.util.concurrent.Future<?>> goodbyes = new ArrayList<java.util.concurrent.Future<?>>();
		for (Session s : all) {
			goodbyes.add(executor.submit(() -> {
				s.close(true);
				settleAll(s);
			}));
		}
		closeQuietly(listener);
		LinkMail.wait(goodbyes, CLOSE_MILLIS); // all together: many dead lines, or a server that does not answer, would take minutes
		persist();
		groups.saveAgain();
		synchronized (lock) {
			sealed = true;
		}
		groups.saveAgain(); // waits for one that was going on: who opens the chat again must read all of it
		LinkUpnp mapped = upnp;
		if (mapped != null) {
			mapped.close(); // a few seconds at most; the lease would expire anyway
		}
		scheduler.shutdownNow();
		executor.shutdownNow();
	}
}
