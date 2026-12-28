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
	private static final int MAX_ADDRESSES = 6;
	/** Who made the invite looks at the server every 12 seconds at most */
	private static final int JOIN_SERVER_MILLIS = 40000;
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
		volatile boolean closing;
		/** The other side has accepted us and has the key: only now something can be sent. */
		volatile boolean ready;
		/** Names this session on both sides. */
		final byte[] tag;
		/** Texts sent and not confirmed yet; guarded by itself, like the count of frames. */
		final List<LinkContact.Sent> unacked = new ArrayList<LinkContact.Sent>();
		int txCount;
		final Object sendLock = new Object();
		volatile int rxCount;
		/** The contact said its level, or showed that its version never does. Until then nobody knows if it confirms the texts it gets. */
		private boolean levelKnown;
		/** An old version: what it got will never be known. */
		volatile boolean neverConfirms;
		volatile boolean ackWaiting;
		private boolean settled;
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
			closing = true;
			if (notifyPeer) {
				try {
					// on a line that is dead without saying so the write would wait for minutes: a second is enough for a goodbye
					executor.submit(() -> {
						connection.send(SecureLink.TYPE_CLOSE, new byte[0]);
						return null;
					}).get(1, TimeUnit.SECONDS);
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
		this.groups = new LinkGroups(me, new File(storeFile.getAbsoluteFile().getParentFile(), "link-groups.scpt"), this, events);
		scheduler.scheduleWithFixedDelay(this::pingAll, PING_SECONDS, PING_SECONDS, TimeUnit.SECONDS);
		scheduler.scheduleWithFixedDelay(this::reconnectAll, 1, RECONNECT_SECONDS, TimeUnit.SECONDS);
		scheduler.scheduleWithFixedDelay(this::serverTick, 5, SERVER_TICK_SECONDS, TimeUnit.SECONDS);
		scheduler.scheduleWithFixedDelay(() -> noteOwnAddress(LinkNet.primaryAddress(), false), 0, OWN_ADDRESS_SECONDS, TimeUnit.SECONDS);
		if (state.upnp) {
			startUpnp();
		}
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
		if (behindNat) {
			executor.execute(() -> waitAtRelay(pending));
		} else if (atServer) {
			executor.execute(() -> waitAtServer(pending));
		}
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
	}

	/** True while nobody has used the invite and it has not expired. */
	public boolean isPending(LinkInvite invite) {
		synchronized (lock) {
			PendingInvite p = invites.get(LinkContact.hex(invite.secret()));
			return p != null && !p.invite.isExpired(System.currentTimeMillis() / 1000);
		}
	}

	private boolean consume(PendingInvite pending) {
		synchronized (lock) {
			return invites.remove(LinkContact.hex(pending.invite.secret())) != null
					&& !pending.invite.isExpired(System.currentTimeMillis() / 1000);
		}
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
			try {
				boolean here = server.pipePoll(token, 1, 0, 0).peerPresent;
				pending.serverProblem = null;
				pending.codeNeeded = false;
				if (here) {
					SecureLink link = SecureLink.responder(me, candidates());
					onAccepted(LinkDialer.meetViaServer(server, token, 1, link), link.matched());
				}
			} catch (IOException e) {
				pending.codeNeeded = isCodeNeeded(e);
				pending.serverProblem = e.getMessage() == null ? e.toString() : e.getMessage();
			} catch (CryptoException e) {
				// who came does not know the secret of the invite
			}
			sleep(System.currentTimeMillis() - started < 15 * 60000L ? 3000 : 12000);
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
		try {
			server.pipePoll(invite.relayToken(), 0, 0, 0); // a wrong access code shows here, before the wait
		} catch (IOException e) {
			throw new LinkTrouble.JoinException(LinkTrouble.SERVER_PROBLEM, e);
		}
		try {
			return joined(LinkDialer.meetViaServer(server, invite.relayToken(), 0, SecureLink.firstContact(me, invite.secret(), invite.fingerprint()), JOIN_SERVER_MILLIS),
					invite, null, true);
		} catch (IOException e) {
			throw new LinkTrouble.JoinException(LinkTrouble.NOBODY_AT_SERVER, e);
		} catch (CryptoException e) {
			throw new LinkTrouble.JoinException(LinkTrouble.NOT_RECOGNIZED, e);
		}
	}

	/** @param hint the address or relay that worked, or null when the two met at the server */
	private LinkContact joined(final LinkConnection connection, LinkInvite invite, String hint, boolean useServer) throws CryptoException {
		boolean known = known(connection.session().peerStatic()) != null;
		final LinkContact contact = contactFor(connection.session().peerStatic(), null);
		if (hint != null && invite.isBehindNat()) {
			contact.setRelay(hint);
		} else if (hint != null) {
			contact.setAddresses(merge(Arrays.asList(hint), contact.addresses()));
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
			setAddresses(contact, merge(Arrays.asList(LinkNet.join(host, (Integer) first[1])), known), contact.relay());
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
			settle(old);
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
			synchronized (lock) {
				last = sessions.get(contact.id()) == session;
				if (last) {
					sessions.remove(contact.id());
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
		connection.send(SecureLink.TYPE_CAPS, new byte[] { (byte) LinkFiles.LEVEL }); // before any text can leave
		session.ready = true;
		contact.seenAt(System.currentTimeMillis());
		synchronized (lock) {
			if (sessions.get(contact.id()) != session) {
				return;
			}
			contact.setState(LinkContact.State.ONLINE);
		}
		events.stateChanged(contact);
		byte[] lastTag;
		int lastCount;
		synchronized (contact.queue) {
			lastTag = contact.rxTag;
			lastCount = contact.rxCount;
		}
		connection.send(SecureLink.TYPE_ACK, ackFrame(lastTag, lastCount)); // what arrived last time: the rest is sent again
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

	/** What left and was not confirmed goes back among what waits; what arrived is remembered for the next session. Once per session. */
	private void settle(Session session) {
		LinkContact contact = session.contact;
		synchronized (session.sendLock) { // a text being sent now ends first
			synchronized (contact.queue) {
				if (session.settled) {
					return;
				}
				session.settled = true;
				if (session.rxCount > 0) {
					contact.rxTag = session.tag;
					contact.rxCount = session.rxCount;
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
				}
			} else {
				// the first word of the session: how much of the previous one arrived
				changed = !contact.doubt.isEmpty();
				List<String> again = new ArrayList<String>();
				for (LinkContact.Sent sent : contact.doubt) {
					if (!Arrays.equals(tag, contact.doubtTag) || sent.last > count) {
						again.add(sent.text);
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
		session.rxCount++;
		if (!session.ackWaiting && session.contact.peerLevel() >= LinkFiles.LEVEL_ACK) {
			session.ackWaiting = true;
			session.reply(() -> {
				session.ackWaiting = false;
				try {
					session.connection.send(SecureLink.TYPE_ACK, ackFrame(session.tag, session.rxCount));
				} catch (IOException | CryptoException e) {
					session.close(false);
				}
			});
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
		List<String> merged = merge(fresh, contact.addresses());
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
			if (!session.levelKnown && frame.type != SecureLink.TYPE_READY && frame.type != SecureLink.TYPE_CAPS && frame.type != SecureLink.TYPE_CLOSE) {
				session.levelKnown = true; // who confirms says its level before anything else
				neverConfirms(session);
			}
			switch (frame.type) {
			case SecureLink.TYPE_TEXT:
				contact.seenAt(System.currentTimeMillis());
				events.messageReceived(contact, clean(new String(frame.data, StandardCharsets.UTF_8)), System.currentTimeMillis());
				confirmText(session);
				break;
			case SecureLink.TYPE_ACK:
				onAck(session, frame.data);
				break;
			case SecureLink.TYPE_ADDRESS:
				onAddress(session, frame.data);
				break;
			case SecureLink.TYPE_PING:
				contact.seenAt(System.currentTimeMillis());
				break;
			case SecureLink.TYPE_CAPS:
				synchronized (lock) {
					if (sessions.get(contact.id()) == session) {
						contact.setPeerLevel(frame.data.length > 0 ? frame.data[0] & 0xff : 0);
					}
				}
				session.levelKnown = true;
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
				onFileChunk(session, frame.data);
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

	/** Asks an online contact to delete a text we sent. @return false when the contact is not online (nothing is queued) */
	public boolean sendDelete(LinkContact contact, String text) {
		Session session;
		synchronized (lock) {
			session = sessions.get(contact.id());
		}
		if (session == null || !session.ready) {
			return false;
		}
		byte[] frame = new byte[9];
		frame[0] = 1;
		System.arraycopy(textTag(text), 0, frame, 1, 8);
		try {
			session.connection.send(SecureLink.TYPE_DELETE, frame);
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
			if (session != null && session.ready && contact.queued() == 0 && transmit(session, text)) {
				return true;
			}
			contact.queue.add(text);
		}
		persist(); // the queue is saved: closing ScreepT does not lose what waits for an offline contact
		synchronized (lock) {
			session = sessions.get(contact.id());
		}
		if (session != null && session.ready) {
			flushQueue(session); // it came back between the two
		}
		events.stateChanged(contact);
		return contact.queued() == 0;
	}

	/** Remembers how many messages of this chat the user has not seen, for the next start. */
	public void setUnread(LinkContact contact, int count) {
		if (contact.unread() != count) {
			contact.setUnread(count);
			persist();
		}
	}

	/** Tells the contact that we are typing (or stopped). Nothing is queued: it matters only now. */
	public void sendTyping(LinkContact contact, boolean typing) {
		Session session;
		synchronized (lock) {
			session = sessions.get(contact.id());
		}
		if (session == null || !session.ready || contact.peerLevel() < LinkFiles.LEVEL_FILES) {
			return;
		}
		try {
			session.connection.send(SecureLink.TYPE_TYPING, new byte[] { (byte) (typing ? 1 : 0) });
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
		Session session;
		synchronized (lock) {
			session = sessions.get(contact.id());
		}
		if (session == null || !session.ready) {
			throw new IOException(LinkFiles.ERR_OFFLINE);
		}
		if (contact.peerLevel() < LinkFiles.LEVEL_FILES) {
			throw new IOException(LinkFiles.ERR_OLD_PEER);
		}
		int id = RANDOM.nextInt();
		try {
			session.connection.send(SecureLink.TYPE_FILE_META, LinkFiles.meta(id, data.length, sha256(data), LinkFiles.safeName(name)));
			int sent = 0;
			while (sent < data.length) {
				int n = Math.min(LinkFiles.CHUNK, data.length - sent);
				session.connection.send(SecureLink.TYPE_FILE_CHUNK, LinkFiles.chunk(id, data, sent, n));
				sent += n;
				if (progress != null) {
					progress.accept(sent);
				}
			}
		} catch (IOException | CryptoException e) {
			session.close(false);
			throw new IOException(e.getMessage(), e);
		}
	}

	/** Keeps (or stops keeping) the conversation with this contact on disk; the window does the saving. */
	public void setPersistent(LinkContact contact, boolean persistent) {
		contact.setPersistent(persistent);
		persist();
		events.contactsChanged();
	}

	private boolean transmit(Session session, String text) {
		synchronized (session.sendLock) {
			List<String> parts = split(text);
			LinkContact.Sent sent = new LinkContact.Sent(text, session.txCount + parts.size());
			synchronized (session.contact.queue) {
				if (session.settled || session.closing) {
					return false;
				}
				session.txCount += parts.size();
				if (!session.neverConfirms) {
					session.unacked.add(sent); // before it leaves: the answer may be quicker than us
				}
			}
			try {
				for (String part : parts) {
					session.connection.sendText(part);
				}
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

	private void flushQueue(Session session) {
		LinkContact contact = session.contact;
		boolean any = false;
		synchronized (contact.flushLock) {
			while (true) {
				String text;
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
					contact.queue.remove(0);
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
		contact.setState(LinkContact.State.CONNECTING);
		events.stateChanged(contact);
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
			}
		});
	}

	private boolean isConnected(LinkContact contact) {
		synchronized (lock) {
			return sessions.containsKey(contact.id());
		}
	}

	private void dial(LinkContact contact) {
		LinkTrouble trouble = null;
		for (String address : contact.addresses()) {
			Object[] hp = LinkNet.splitAddress(address);
			// the last key, then the one before: the other side may not have received the confirmation of the last one
			for (byte[] key : new byte[][] { contact.latestKeyCopy(), contact.previousKeyCopy() }) {
				if (hp == null || key == null || closed || isConnected(contact)) {
					continue;
				}
				LinkConnection connection;
				try {
					connection = LinkDialer.connect((String) hp[0], (Integer) hp[1], SecureLink.knownContact(me, key, contact.peerStatic()), proxy(),
							REDIAL_CONNECT_MILLIS);
				} catch (LinkDialer.UnreachableException e) {
					trouble = LinkTrouble.worse(trouble, LinkTrouble.of(e, (String) hp[0], false, proxy() != null));
					break; // next address
				} catch (IOException | CryptoException e) {
					trouble = LinkTrouble.worse(trouble, LinkTrouble.NOT_RECOGNIZED);
					continue;
				}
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
		synchronized (lock) {
			if (state.serverOff == !allowed) {
				return;
			}
			state.serverOff = !allowed;
		}
		persist();
		serverStatus = "";
		if (previous != null && !allowed) {
			forgetMe(previous);
		} else if (allowed && serverEnabled() && !closed) {
			executor.execute(() -> {
				announceHandle();
				serverTick();
			});
		}
	}

	private void forgetMe(final LinkServerClient server) {
		synchronized (lock) {
			if (state.serverKey == null) {
				return; // it never knew us
			}
		}
		executor.execute(() -> {
			try {
				server.forget(serverIdentity());
			} catch (IOException e) {
				// the server is unreachable: the record expires there by itself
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
		synchronized (lock) {
			state.serverUrl = u;
			state.serverCode = code == null ? "" : code.trim();
			state.serverUsername = username == null ? "" : username.trim();
			state.serverShare = shareAddress;
		}
		persist();
		serverStatus = "";
		if (previous != null && !previousUrl.equals(u)) {
			// leaving a server (or switching to another): the record there is deleted, as far as it can be reached
			forgetMe(previous);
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
		synchronized (serverTickLock) {
			serverRound();
		}
		return serverStatus;
	}

	private LinkServerClient serverClient() {
		String url;
		String code;
		synchronized (lock) {
			url = state.serverOff ? "" : state.serverUrl;
			code = state.serverCode;
		}
		return url.isEmpty() ? null : new LinkServerClient(url, code, proxy());
	}

	/** The key that signs for the server, made on first use and kept in the sealed state. */
	private ServerIdentity serverIdentity() {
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
		}
	}

	/** Lets this chat use the server (or not): the contact learns our handle only while it is on */
	public void setViaServer(LinkContact contact, boolean on) {
		boolean enable = on && serverEnabled();
		contact.setViaServer(enable);
		persist();
		Session session;
		synchronized (lock) {
			session = sessions.get(contact.id());
		}
		if (session != null) {
			sendServerHandle(session);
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

	/** Every minute: "I am here" to the server, then the address of the contacts who are not connected. Never throws. */
	private void serverTick() {
		if (closed || !serverEnabled()) {
			return;
		}
		synchronized (serverTickLock) {
			serverRound();
		}
	}

	private void serverRound() {
		try {
			LinkServerClient server = serverClient();
			ServerIdentity id = serverIdentity();
			List<String> allow = new ArrayList<String>();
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
						if (!sessions.containsKey(c.id()) && away.size() < SERVER_LOOKUPS_PER_TICK) {
							away.add(c);
						}
					}
				}
			}
			if (allow.isEmpty() && user.isEmpty()) {
				// no chat uses the server and no public name is wanted: the server is not told anything
				setServerStatus("ok");
				return;
			}
			LinkUpnp mapped = upnp;
			int port = share ? (mapped != null && mapped.externalPort() > 0 ? mapped.externalPort() : listener.port()) : 0;
			// the server tells us the address it sees; each contact gets it sealed, readable by that contact only
			String seen = serverSeen;
			LinkServerClient.Presence p;
			try {
				p = server.presence(id, user, name, "ScreepT", allow, sealedAddresses(id, seen, port, shared));
			} catch (ServerException e) {
				String lower = user.toLowerCase(java.util.Locale.ROOT);
				if (!"bad_username".equals(e.code()) || lower.equals(user)) {
					throw e;
				}
				user = lower; // servers before 0.1.3 refuse capital letters
				p = server.presence(id, user, name, "ScreepT", allow, sealedAddresses(id, seen, port, shared));
			}
			onNamedInvites(id, p.invites);
			if (port > 0 && p.seenAddress != null && !p.seenAddress.equals(seen)) {
				serverSeen = p.seenAddress;
				noteOwnAddress(p.seenAddress, true);
				server.presence(id, user, name, "ScreepT", allow, sealedAddresses(id, serverSeen, port, shared));
			}
			for (LinkContact c : away) {
				LinkServerClient.Found found = server.lookup(id, c.serverHandle());
				if (found.found && found.online) {
					c.seenAt(System.currentTimeMillis());
				}
				byte[] key = c.latestKeyCopy();
				String address = found.found && found.sealed != null && key != null ? ServerAddress.open(key, c.serverHandle(), id.handle(), found.sealed) : null;
				if (address != null) {
					rememberAddress(c, address);
				}
			}
			setServerStatus("ok");
		} catch (IOException e) {
			setServerStatus(e.getMessage() == null ? e.toString() : e.getMessage());
		} catch (RuntimeException e) {
			setServerStatus(e.toString());
		}
	}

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
		if (!status.equals("ok") && !status.equals(before)) {
			events.problem("Server: " + status);
		}
	}

	/** The server told us where a contact is reachable: from now on it is dialled there first. */
	private void rememberAddress(LinkContact contact, String address) {
		List<String> known = contact.addresses();
		if (!known.isEmpty() && address.equals(known.get(0))) {
			return;
		}
		setAddresses(contact, merge(Arrays.asList(address), known), contact.relay());
	}

	/**
	 * Last resort for a contact that cannot be dialled: when the server says it is online, both meet at a pipe of the server
	 * (token from their shared continuity key) and the usual handshake runs through it. Only when the contact is online there,
	 * so offline contacts cost the server nothing.
	 */
	private void dialViaServer(LinkContact contact) {
		LinkServerClient server = serverClient();
		byte[] key = contact.latestKeyCopy();
		String handle = contact.serverHandle();
		if (server == null || key == null || handle.isEmpty() || !contact.viaServer() || closed) {
			return;
		}
		try {
			LinkServerClient.Found found = server.lookup(serverIdentity(), handle);
			if (!found.found || !found.online) {
				return;
			}
			boolean initiator = compare(myFingerprint, contact.fingerprint()) < 0;
			SecureLink link = initiator ? SecureLink.knownContact(me, key, contact.peerStatic()) : SecureLink.responder(me, candidates());
			LinkConnection connection = LinkDialer.meetViaServer(server, LinkRelay.token(key), initiator ? 0 : 1, link);
			if (initiator) {
				runSession(contact, connection, true, null);
			} else {
				onAccepted(connection, link.matched());
			}
		} catch (IOException | CryptoException e) {
			// nobody came: the next round tries again
		}
	}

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
		if (name.isEmpty() && pic == null) {
			return;
		}
		try {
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
		return s.length() > MAX_PROFILE_NAME ? s.substring(0, MAX_PROFILE_NAME).trim() : s;
	}

	public void setAddresses(LinkContact contact, List<String> addresses, String relay) {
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
			session.close(true);
		}
	}

	private void persist() {
		try {
			synchronized (lock) {
				if (!sealed) {
					store.save(state);
				}
			}
		} catch (IOException | CryptoException e) {
			events.problem("Could not save the chat contacts: " + e.getMessage());
		}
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
		closed = true;
		List<Session> all;
		synchronized (lock) {
			all = new ArrayList<Session>(sessions.values());
			invites.clear();
		}
		for (Session s : all) {
			s.close(true);
			settle(s);
		}
		closeQuietly(listener);
		persist();
		synchronized (lock) {
			sealed = true;
		}
		LinkUpnp mapped = upnp;
		if (mapped != null) {
			mapped.close(); // a few seconds at most; the lease would expire anyway
		}
		scheduler.shutdownNow();
		executor.shutdownNow();
	}
}
