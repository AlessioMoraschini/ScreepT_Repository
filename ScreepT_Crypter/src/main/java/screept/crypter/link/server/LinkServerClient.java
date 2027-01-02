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
package screept.crypter.link.server;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * Talks to a SCPT Link Server (protocol in the server project, docs/PROTOCOL.md). Plain HTTP(S) with JSON, no library, every
 * call with timeouts. The server only routes: everything it carries for the chat is already encrypted by the app.
 */
public final class LinkServerClient {

	/** The server of ScreepT: pre-filled in the chat settings, but nothing is sent to it until a chat is set to use it */
	public static final String DEFAULT_URL = "https://chat.am-design-development.com/v1";
	/** The default until 0.9.133, switched off: who had it goes to the new one */
	public static final String OLD_DEFAULT_URL = "https://www.am-design-development.com/wp-json/scpt-link/v1";

	/** Said instead of the text of Java, which is only the name of the server or "connect timed out" */
	public static final String UNREACHABLE = "The server cannot be reached, check the internet connection";

	private static final int CONNECT_MILLIS = 10000;
	private static final int READ_MILLIS = 15000;
	private static final int MAX_ANSWER = 4 * 1024 * 1024;

	private final String base;
	private final String code;
	private final Proxy proxy;
	/** Where the silent pipes of this client rest, or null */
	HttpPipeSocket.Bell bell;

	/**
	 * @param baseUrl    up to and including {@code /v1}, e.g. {@code https://site/wp-json/scpt-link/v1}
	 * @param accessCode what the operator gave, or empty
	 * @param proxy      SOCKS proxy of the chat settings, or null
	 */
	public LinkServerClient(String baseUrl, String accessCode, Proxy proxy) {
		String b = baseUrl == null ? "" : baseUrl.trim();
		while (b.endsWith("/")) {
			b = b.substring(0, b.length() - 1);
		}
		this.base = b;
		this.code = accessCode == null ? "" : accessCode.trim();
		this.proxy = proxy;
	}

	/** True for an http/https address with a host: the only thing the settings accept */
	public static boolean isValidUrl(String text) {
		try {
			URL u = new URL(text.trim());
			return ("http".equals(u.getProtocol()) || "https".equals(u.getProtocol())) && u.getHost() != null && !u.getHost().isEmpty();
		} catch (IOException e) {
			return false;
		}
	}

	public LinkServerClient withBell(HttpPipeSocket.Bell restingPlace) {
		this.bell = restingPlace;
		return this;
	}

	/** The lighter entry point of this server, or empty: kept by the caller so that the next start needs no question to find it */
	public String fastPath() {
		return known();
	}

	/** Uses the entry point learned another time. If it does not work any more the normal address is used, as always. */
	public void trustFastPath(String path) {
		if (path.matches(FAST_PATH)) {
			ENTRIES.putIfAbsent(base, new Entry(path, ENTRY_MILLIS));
		}
	}

	public String baseUrl() {
		return base;
	}

	// ------------------------------------------------------------------------------------------------- results

	public static final class Info {
		public final String name;
		public final long serverTimeSeconds;
		public final boolean codeRequired;
		public final boolean signatures;
		public final int pipeWaitMax;
		/** The same, for who asks it only while two people write; 0 from servers that do not know it */
		public final int pipeWaitTalk;
		public final int pipeChunkMax;
		public final int mailboxBlobMax;
		/** The address the server sees us coming from, empty from servers before 0.1.4 */
		public final String seenAddress;
		/** A lighter entry point on the same site, or empty */
		final String fast;

		Info(Map<String, Object> m) {
			this.seenAddress = str(m, "seen");
			this.fast = str(m, "fast");
			this.name = str(m, "name");
			this.serverTimeSeconds = num(m, "time");
			this.codeRequired = Boolean.TRUE.equals(m.get("code_required"));
			this.signatures = Boolean.TRUE.equals(m.get("signatures"));
			Map<String, Object> limits = obj(m.get("limits"));
			this.pipeWaitMax = (int) num(limits, "pipe_wait_max");
			this.pipeWaitTalk = (int) num(limits, "pipe_wait_talk");
			this.pipeChunkMax = (int) num(limits, "pipe_chunk_max");
			this.mailboxBlobMax = (int) num(limits, "mailbox_blob_max");
		}
	}

	/** How much of the traffic of today was used, in bytes: above the limit files go slowly, texts do not */
	public static final class Traffic {
		private final long chatUsed;
		private final long chatLimit;
		private final long addressUsed;
		private final long addressLimit;
		/** When the count starts again */
		public final long resetsSeconds;

		public Traffic(Map<String, Object> m) {
			Map<String, Object> chat = obj(m.get("chat"));
			Map<String, Object> address = obj(m.get("address"));
			this.chatUsed = num(chat, "used");
			this.chatLimit = num(chat, "limit");
			this.addressUsed = num(address, "used");
			this.addressLimit = num(address, "limit");
			this.resetsSeconds = num(m, "resets");
		}

		private boolean chatIsNearer(long more) {
			return chatLimit > 0 && (addressLimit <= 0 || (double) (chatUsed + more) / chatLimit > (double) (addressUsed + more) / addressLimit);
		}

		/** Of the limit that comes first (of this chat, or of the network we are in), with so many bytes more */
		public int percent(long more) {
			long limit = limit(more);
			return limit <= 0 ? 0 : (int) Math.min(999, Math.round(100.0 * ((chatIsNearer(more) ? chatUsed : addressUsed) + more) / limit));
		}

		public long limit(long more) {
			return chatIsNearer(more) ? chatLimit : addressLimit;
		}
	}

	public static final class Presence {
		public final boolean created;
		/** The address the server sees this call coming from (a way to learn the public address) */
		public final String seenAddress;
		/** Invites somebody left for our user name, still encrypted (see ServerInvite) */
		public final List<WaitingInvite> invites = new ArrayList<WaitingInvite>();
		/** What the server says of the contacts of the allow list who list me too, by handle; null from servers before 0.1.4 (use lookup) */
		public final Map<String, Found> contacts;
		/** Seconds until the server expects us again, 0 when it does not say */
		public final int everySeconds;

		Presence(Map<String, Object> m) {
			this.everySeconds = (int) num(m, "every");
			if (m.get("contacts") instanceof List) {
				contacts = new java.util.HashMap<String, Found>();
				for (Object o : (List<?>) m.get("contacts")) {
					Found f = new Found(obj(o));
					contacts.put(f.handle, f);
				}
			} else {
				contacts = null;
			}
			if (m.get("invites") instanceof List) {
				for (Object o : (List<?>) m.get("invites")) {
					invites.add(new WaitingInvite(obj(o)));
				}
			}
			this.created = Boolean.TRUE.equals(m.get("created"));
			this.seenAddress = str(m, "seen");
		}
	}

	public static final class WaitingInvite {
		public final String from;
		public final String username;
		public final String name;
		public final String blob;

		WaitingInvite(Map<String, Object> m) {
			this.from = str(m, "from");
			this.username = str(m, "username");
			this.name = str(m, "name");
			this.blob = str(m, "blob");
		}
	}

	public static final class Found {
		public final boolean found;
		public final String handle;
		public final String username;
		public final String name;
		/** Base64 of the X.509 public key that owns the handle */
		public final String key;
		public final boolean online;
		public final long lastSeenSeconds;
		/** The contact's address sealed for this user (see ServerAddress), or null */
		public final String sealed;
		/** Seconds since this contact said it is looking for me and cannot reach me, or -1 */
		public final long calledSecondsAgo;

		Found(Map<String, Object> m) {
			this.calledSecondsAgo = m.get("called") == null ? -1 : num(m, "called");
			this.found = Boolean.TRUE.equals(m.get("found"));
			this.handle = str(m, "handle");
			this.username = str(m, "username");
			this.name = str(m, "name");
			this.key = str(m, "key");
			this.online = Boolean.TRUE.equals(m.get("online"));
			this.lastSeenSeconds = num(m, "last_seen");
			this.sealed = m.get("sealed") == null ? null : str(m, "sealed");
		}
	}

	public static final class PipeChunk {
		public final int seq;
		public final byte[] data;

		PipeChunk(int seq, byte[] data) {
			this.seq = seq;
			this.data = data;
		}
	}

	public static final class PipePoll {
		public final List<PipeChunk> chunks = new ArrayList<PipeChunk>();
		public boolean peerPresent;
		public boolean closed;
		/** Nothing arrived and the server cannot keep us waiting: milliseconds before asking again, or 0 */
		public int nextMillis;
	}

	public static final class MailItem {
		public final long id;
		public final long timeSeconds;
		public final byte[] blob;

		MailItem(long id, long timeSeconds, byte[] blob) {
			this.id = id;
			this.timeSeconds = timeSeconds;
			this.blob = blob;
		}
	}

	// ----------------------------------------------------------------------------------------------- directory

	public Presence presence(ServerIdentity me, String username, String name, String app, List<String> allowHandles, Map<String, String> sealed)
			throws IOException {
		return presence(me, username, name, app, allowHandles, sealed, new ArrayList<String>());
	}

	public Info info() throws IOException {
		return new Info(call("GET", "/info", null, READ_MILLIS));
	}

	/**
	 * "I am here". {@code allowHandles} = contacts that may see me online; {@code sealed} = handle -> my address sealed for that
	 * contact ({@link ServerAddress}): the server never sees a readable address.
	 *
	 * @param username as the user wrote it (servers before 0.1.3 take lower case only), or empty
	 * @param calling  handles of the contacts we are looking for and cannot reach: they are told
	 */
	public Presence presence(ServerIdentity me, String username, String name, String app, List<String> allowHandles,
			Map<String, String> sealed, List<String> calling) throws IOException {
		String allow = join(allowHandles);
		StringBuilder sb = new StringBuilder();
		for (Map.Entry<String, String> e : sealed.entrySet()) {
			sb.append(sb.length() == 0 ? "" : ",").append(e.getKey()).append(':').append(e.getValue());
		}
		String sealedText = sb.toString();
		return signed(() -> presence(me, username, name, app, allow, sealedText, join(calling)));
	}

	private Presence presence(ServerIdentity me, String username, String name, String app, String allow, String sealedText, String calling) throws IOException {
		long ts = me.nextStamp(now());
		String signed = "SCPT-LINK-PRESENCE-2\n" + me.handle() + "\n" + ts + "\n" + username + "\n" + name + "\n" + app + "\n"
				+ sha256Hex(allow.getBytes(StandardCharsets.UTF_8)) + "\n" + sha256Hex(sealedText.getBytes(StandardCharsets.UTF_8));
		String body = "{\"key\":" + MiniJson.quote(me.publicKey()) + ",\"handle\":" + MiniJson.quote(me.handle()) + ",\"username\":"
				+ MiniJson.quote(username) + ",\"name\":" + MiniJson.quote(name) + ",\"app\":" + MiniJson.quote(app) + ",\"sealed\":" + MiniJson.quote(sealedText)
				+ ",\"allow\":" + MiniJson.quote(allow) + ",\"contacts\":true,\"calling\":" + MiniJson.quote(calling) + ",\"ts\":" + ts + ",\"sig\":"
				+ MiniJson.quote(me.sign(signed)) + "}";
		return new Presence(call("POST", "/presence", body, READ_MILLIS));
	}

	/** @param who a handle or a user name */
	public Found lookup(ServerIdentity me, String who) throws IOException {
		return signed(() -> lookupNow(me, who));
	}

	private Found lookupNow(ServerIdentity me, String who) throws IOException {
		long ts = now();
		String signed = "SCPT-LINK-LOOKUP-1\n" + me.handle() + "\n" + ts + "\n" + who;
		String body = "{\"req\":" + MiniJson.quote(me.handle()) + ",\"who\":" + MiniJson.quote(who) + ",\"ts\":" + ts + ",\"sig\":"
				+ MiniJson.quote(me.sign(signed)) + "}";
		return new Found(call("POST", "/lookup", body, READ_MILLIS));
	}

	/** Leaves an invite (sealed by ServerInvite) for a user, who gets it with their next presence update */
	public void invite(ServerIdentity me, String who, String blob, long ttlSeconds) throws IOException {
		signed(() -> inviteNow(me, who, blob, ttlSeconds));
	}

	private Object inviteNow(ServerIdentity me, String who, String blob, long ttlSeconds) throws IOException {
		long ts = now();
		String signed = "SCPT-LINK-INVITE-1\n" + me.handle() + "\n" + ts + "\n" + who + "\n" + ttlSeconds + "\n" + sha256Hex(blob.getBytes(StandardCharsets.UTF_8));
		return call("POST", "/invite", "{\"req\":" + MiniJson.quote(me.handle()) + ",\"who\":" + MiniJson.quote(who) + ",\"ttl\":" + ttlSeconds + ",\"blob\":"
				+ MiniJson.quote(blob) + ",\"ts\":" + ts + ",\"sig\":" + MiniJson.quote(me.sign(signed)) + "}", READ_MILLIS);
	}

	/** Removes from the server the invite received from {@code sender} */
	public void inviteDone(ServerIdentity me, String sender) throws IOException {
		signed(() -> inviteDoneNow(me, sender));
	}

	private Object inviteDoneNow(ServerIdentity me, String sender) throws IOException {
		long ts = now();
		String signed = "SCPT-LINK-INVITE-DONE-1\n" + me.handle() + "\n" + ts + "\n" + sender;
		return call("POST", "/invite/done", "{\"req\":" + MiniJson.quote(me.handle()) + ",\"who\":" + MiniJson.quote(sender) + ",\"ts\":" + ts + ",\"sig\":"
				+ MiniJson.quote(me.sign(signed)) + "}", READ_MILLIS);
	}

	/** Deletes this user's record on the server (name, key, address) */
	public void forget(ServerIdentity me) throws IOException {
		signed(() -> forgetNow(me));
	}

	private Object forgetNow(ServerIdentity me) throws IOException {
		long ts = now();
		String signed = "SCPT-LINK-FORGET-1\n" + me.handle() + "\n" + ts;
		return call("POST", "/forget", "{\"key\":" + MiniJson.quote(me.publicKey()) + ",\"ts\":" + ts + ",\"sig\":" + MiniJson.quote(me.sign(signed)) + "}",
				READ_MILLIS);
	}

	// ----------------------------------------------------------------------------------------------------- pipe

	public void pipePut(byte[] token, int side, int seq, byte[] data) throws IOException {
		call("POST", "/pipe/" + hex(token) + "/" + side, "{\"seq\":" + seq + ",\"data\":\"" + Base64.getEncoder().encodeToString(data) + "\"}",
				READ_MILLIS);
	}

	/** The other side's chunks after {@code after}, waiting up to {@code waitSeconds} for news; acknowledges what was read */
	public PipePoll pipePoll(byte[] token, int side, int after, int waitSeconds) throws IOException {
		Map<String, Object> m = call("GET", "/pipe/" + hex(token) + "/" + side + "?after=" + after + "&soft=1&wait=" + waitSeconds, null,
				READ_MILLIS + waitSeconds * 1000);
		PipePoll poll = new PipePoll();
		poll.peerPresent = Boolean.TRUE.equals(m.get("peer"));
		poll.closed = Boolean.TRUE.equals(m.get("closed"));
		poll.nextMillis = (int) Math.min(10000, Math.max(0, num(m, "next")));
		Object list = m.get("chunks");
		if (list instanceof List) {
			for (Object o : (List<?>) list) {
				Map<String, Object> c = obj(o);
				try {
					poll.chunks.add(new PipeChunk((int) num(c, "seq"), Base64.getDecoder().decode(str(c, "data"))));
				} catch (IllegalArgumentException e) {
					throw new IOException("The server sent a bad chunk", e);
				}
			}
		}
		return poll;
	}

	/** @param token of a chat in progress, or null; @return null when this server does not count */
	public Traffic traffic(byte[] token) throws IOException {
		try {
			Traffic t = new Traffic(call("GET", token == null ? "/usage" : "/usage?chat=" + hex(token), null, READ_MILLIS));
			return t.limit(0) > 0 ? t : null;
		} catch (ServerException e) {
			if (e.status() == 404) {
				return null;
			}
			throw e;
		}
	}

	public void pipeClose(byte[] token, int side) throws IOException {
		call("POST", "/pipe/" + hex(token) + "/" + side + "/close", "{}", READ_MILLIS);
	}

	// ------------------------------------------------------------------------------------------------- mailbox

	/** Drop id of a box: what a sender uses without being able to read: hex(SHA-256(box)) */
	public static String dropOf(byte[] box) {
		return sha256Hex(box);
	}

	/** Leaves a sealed letter for who has the box of this drop; signed, so that the server can stop who leaves too many */
	public void letterPut(ServerIdentity me, String drop, byte[] blob) throws IOException {
		String text = Base64.getEncoder().encodeToString(blob);
		signed(() -> letterPutNow(me, drop, text));
	}

	private Object letterPutNow(ServerIdentity me, String drop, String text) throws IOException {
		long ts = now();
		String sig = me.sign(String.join("\n", "SCPT-LINK-MAIL-1", me.handle(), String.valueOf(ts), drop, sha256Hex(text.getBytes(StandardCharsets.US_ASCII))));
		return call("POST", "/mail/put", "{\"req\":\"" + me.handle() + "\",\"ts\":" + ts + ",\"drop\":\"" + drop + "\",\"blob\":\"" + text + "\",\"sig\":\"" + sig + "\"}", READ_MILLIS);
	}

	public static final class LetterItem {
		/** Place of its box in the question */
		public final int box;
		public final long id;
		public final byte[] blob;

		LetterItem(int box, long id, byte[] blob) {
			this.box = box;
			this.id = id;
			this.blob = blob;
		}
	}

	public static final class Letters {
		public final List<LetterItem> items = new ArrayList<LetterItem>();
		public boolean more;
	}

	/** @param boxes "box:id" each, in hex: what is up to that id was read and is deleted, what comes after is given */
	public Letters letters(List<String> boxes) throws IOException {
		Map<String, Object> m = call("POST", "/mail", "{\"boxes\":\"" + join(boxes) + "\"}", READ_MILLIS);
		Letters all = new Letters();
		all.more = Boolean.TRUE.equals(m.get("more"));
		if (m.get("items") instanceof List) {
			for (Object o : (List<?>) m.get("items")) {
				Map<String, Object> i = obj(o);
				try {
					all.items.add(new LetterItem((int) num(i, "box"), num(i, "id"), Base64.getDecoder().decode(str(i, "blob"))));
				} catch (IllegalArgumentException e) {
					throw new IOException("The server sent a bad letter", e);
				}
			}
		}
		return all;
	}

	public static final class News {
		/** Places, in the question, of what has something new */
		public final List<Integer> pipes = new ArrayList<Integer>();
		public final List<Integer> mail = new ArrayList<Integer>();
		/** How long the server wants to be left alone */
		public int nextMillis;
	}

	/** One question for all the chats; a server before 0.1.5 answers 404 */
	public News news(List<String> pipes, List<String> drops) throws IOException {
		Map<String, Object> m = call("POST", "/news", "{\"pipes\":\"" + join(pipes) + "\",\"mail\":\"" + join(drops) + "\"}", READ_MILLIS);
		News news = new News();
		places(m.get("pipes"), news.pipes);
		places(m.get("mail"), news.mail);
		news.nextMillis = (int) Math.max(0, Math.min(60000, num(m, "next")));
		return news;
	}

	private static void places(Object list, List<Integer> into) {
		if (list instanceof List) {
			for (Object o : (List<?>) list) {
				if (o instanceof Number) {
					into.add(((Number) o).intValue());
				}
			}
		}
	}

	// ------------------------------------------------------------------------------------------------- plumbing

	/** Address of a server to its lighter entry point; empty = there is none, or it does not work. Learned again after a while. */
	private static final Map<String, Entry> ENTRIES = new java.util.concurrent.ConcurrentHashMap<String, Entry>();
	private static final String FAST_PATH = "/[A-Za-z0-9._~-][A-Za-z0-9._~/-]*";
	private static final long ENTRY_MILLIS = 6 * 3600 * 1000L;

	private static final class Entry {
		final String path;
		final long until;

		Entry(String path, long millis) {
			this.path = path;
			this.until = System.currentTimeMillis() + millis;
		}
	}

	/** Address of a server to how many milliseconds its clock is ahead of ours: known only when it refused us for that */
	private static final Map<String, Long> AHEAD = new java.util.concurrent.ConcurrentHashMap<String, Long>();

	/** The time for the server: a PC with a wrong clock signs with the one that the server told */
	public long now() {
		Long ahead = AHEAD.get(base);
		return System.currentTimeMillis() + (ahead == null ? 0 : ahead);
	}

	/** A call that holds the time. Once more when the server says that ours is wrong: now it is known */
	private static <T> T signed(java.util.concurrent.Callable<T> call) throws IOException {
		try {
			try {
				return call.call();
			} catch (ServerException e) {
				if (!"clock".equals(e.code())) {
					throw e;
				}
				return call.call();
			}
		} catch (IOException | RuntimeException e) {
			throw e;
		} catch (Exception e) {
			throw new IOException(e);
		}
	}

	private Map<String, Object> call(String method, String path, String jsonBody, int readMillis) throws IOException {
		String fast = path.equals("/info") ? known() : entry();
		if (!fast.isEmpty()) {
			try {
				return call(new URL(new URL(base), fast + "?r=/v1" + path.replace('?', '&')), method, jsonBody, readMillis);
			} catch (ServerException e) {
				if (!e.code().isEmpty() && !"not_ready".equals(e.code())) {
					throw e;
				}
				ENTRIES.put(base, new Entry("", ENTRY_MILLIS / 12)); // the site does not let it work: the first address is always good
			}
		}
		return call(new URL(base + path), method, jsonBody, readMillis);
	}

	/** What was already learned of the lighter entry point, or empty */
	private String known() {
		Entry e = ENTRIES.get(base);
		return e != null && System.currentTimeMillis() < e.until ? e.path : "";
	}

	private String entry() {
		Entry known = ENTRIES.get(base);
		if (known != null && System.currentTimeMillis() < known.until) {
			return known.path;
		}
		String path = "";
		try {
			String told = info().fast;
			// a path and nothing else: the access code must never go to another site
			path = told.matches(FAST_PATH) ? told : "";
		} catch (IOException e) {
			ENTRIES.put(base, new Entry("", 60000));
			return "";
		}
		ENTRIES.put(base, new Entry(path, ENTRY_MILLIS));
		return path;
	}

	private Map<String, Object> call(URL url, String method, String jsonBody, int readMillis) throws IOException {
		boolean whole = false;
		HttpURLConnection c = (HttpURLConnection) (proxy == null ? url.openConnection() : url.openConnection(proxy));
		try {
			c.setConnectTimeout(CONNECT_MILLIS);
			c.setReadTimeout(readMillis);
			c.setInstanceFollowRedirects(false);
			c.setRequestMethod(method);
			c.setRequestProperty("Accept", "application/json");
			c.setRequestProperty("User-Agent", "ScreepT");
			if (!code.isEmpty()) {
				c.setRequestProperty("X-Scpt-Code", code);
			}
			if (jsonBody != null) {
				byte[] bytes = jsonBody.getBytes(StandardCharsets.UTF_8);
				c.setDoOutput(true);
				c.setRequestProperty("Content-Type", "application/json");
				OutputStream out = c.getOutputStream();
				out.write(bytes);
				out.close();
			}
			int status = c.getResponseCode();
			InputStream in = status >= 400 ? c.getErrorStream() : c.getInputStream();
			String text = in == null ? "" : read(in);
			whole = true;
			if (status == 401 && text.isEmpty()) {
				// Java hides the text of a 401 to a POST like ours; the protocol has only one reason for it
				throw new ServerException(status, "access_code", "A valid access code is needed");
			}
			Map<String, Object> answer;
			try {
				answer = MiniJson.parseObject(text);
			} catch (IOException notJson) {
				throw new ServerException(status, "", "Not a SCPT Link Server answer (HTTP " + status + ")");
			}
			if (status >= 300) {
				if ("clock".equals(str(answer, "error")) && num(answer, "time") > 0) {
					AHEAD.put(base, num(answer, "time") * 1000 - System.currentTimeMillis());
				}
				throw new ServerException(status, str(answer, "error"), str(answer, "message"));
			}
			return answer;
		} catch (java.net.UnknownHostException | java.net.ConnectException | java.net.NoRouteToHostException | java.net.SocketTimeoutException e) {
			throw new IOException(UNREACHABLE, e); // the text of Java is only the name of the server, or "connect timed out"
		} finally {
			if (!whole) { // else the connection is used again: the next question needs no new handshake
				c.disconnect();
			}
		}
	}

	private static String read(InputStream in) throws IOException {
		try {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buffer = new byte[8192];
			int n;
			while ((n = in.read(buffer)) > 0) {
				out.write(buffer, 0, n);
				if (out.size() > MAX_ANSWER) {
					throw new IOException("The answer is too long");
				}
			}
			return new String(out.toByteArray(), StandardCharsets.UTF_8);
		} finally {
			in.close();
		}
	}

	static String hex(byte[] bytes) {
		StringBuilder b = new StringBuilder(bytes.length * 2);
		for (byte x : bytes) {
			b.append(String.format("%02x", x & 0xff));
		}
		return b.toString();
	}

	static String sha256Hex(byte[] data) {
		try {
			return hex(MessageDigest.getInstance("SHA-256").digest(data));
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}

	private static String join(List<String> items) {
		StringBuilder b = new StringBuilder();
		if (items != null) {
			for (String s : items) {
				b.append(b.length() == 0 ? "" : ",").append(s);
			}
		}
		return b.toString();
	}

	private static String str(Map<String, Object> m, String key) {
		Object v = m.get(key);
		return v == null ? "" : String.valueOf(v);
	}

	private static long num(Map<String, Object> m, String key) {
		Object v = m.get(key);
		return v instanceof Number ? ((Number) v).longValue() : 0L;
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> obj(Object o) {
		return o instanceof Map ? (Map<String, Object>) o : new java.util.HashMap<String, Object>();
	}
}
