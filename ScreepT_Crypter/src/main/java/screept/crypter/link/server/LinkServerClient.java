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

	/** The server of the ScreepT website: pre-filled in the chat settings, but nothing is sent to it until a chat is set to use it */
	public static final String DEFAULT_URL = "https://www.am-design-development.com/wp-json/scpt-link/v1";

	private static final int CONNECT_MILLIS = 10000;
	private static final int READ_MILLIS = 15000;
	private static final int MAX_ANSWER = 4 * 1024 * 1024;

	private final String base;
	private final String code;
	private final Proxy proxy;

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
		public final int pipeChunkMax;
		public final int mailboxBlobMax;

		Info(Map<String, Object> m) {
			this.name = str(m, "name");
			this.serverTimeSeconds = num(m, "time");
			this.codeRequired = Boolean.TRUE.equals(m.get("code_required"));
			this.signatures = Boolean.TRUE.equals(m.get("signatures"));
			Map<String, Object> limits = obj(m.get("limits"));
			this.pipeWaitMax = (int) num(limits, "pipe_wait_max");
			this.pipeChunkMax = (int) num(limits, "pipe_chunk_max");
			this.mailboxBlobMax = (int) num(limits, "mailbox_blob_max");
		}
	}

	public static final class Presence {
		public final boolean created;
		/** The address the server sees this call coming from (a way to learn the public address) */
		public final String seenAddress;
		/** Invites somebody left for our user name, still encrypted (see ServerInvite) */
		public final List<WaitingInvite> invites = new ArrayList<WaitingInvite>();

		Presence(Map<String, Object> m) {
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

		Found(Map<String, Object> m) {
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

	public Info info() throws IOException {
		return new Info(call("GET", "/info", null, READ_MILLIS));
	}

	/**
	 * "I am here". {@code allowHandles} = contacts that may see me online; {@code sealed} = handle -> my address sealed for that
	 * contact ({@link ServerAddress}): the server never sees a readable address.
	 *
	 * @param username as the user wrote it (servers before 0.1.3 take lower case only), or empty
	 */
	public Presence presence(ServerIdentity me, String username, String name, String app, List<String> allowHandles,
			Map<String, String> sealed) throws IOException {
		String allow = join(allowHandles);
		StringBuilder sb = new StringBuilder();
		for (Map.Entry<String, String> e : sealed.entrySet()) {
			sb.append(sb.length() == 0 ? "" : ",").append(e.getKey()).append(':').append(e.getValue());
		}
		String sealedText = sb.toString();
		long ts = me.nextStamp();
		String signed = "SCPT-LINK-PRESENCE-2\n" + me.handle() + "\n" + ts + "\n" + username + "\n" + name + "\n" + app + "\n"
				+ sha256Hex(allow.getBytes(StandardCharsets.UTF_8)) + "\n" + sha256Hex(sealedText.getBytes(StandardCharsets.UTF_8));
		String body = "{\"key\":" + MiniJson.quote(me.publicKey()) + ",\"handle\":" + MiniJson.quote(me.handle()) + ",\"username\":"
				+ MiniJson.quote(username) + ",\"name\":" + MiniJson.quote(name) + ",\"app\":" + MiniJson.quote(app) + ",\"sealed\":" + MiniJson.quote(sealedText)
				+ ",\"allow\":" + MiniJson.quote(allow) + ",\"ts\":" + ts + ",\"sig\":" + MiniJson.quote(me.sign(signed)) + "}";
		return new Presence(call("POST", "/presence", body, READ_MILLIS));
	}

	/** @param who a handle or a user name */
	public Found lookup(ServerIdentity me, String who) throws IOException {
		long ts = System.currentTimeMillis();
		String signed = "SCPT-LINK-LOOKUP-1\n" + me.handle() + "\n" + ts + "\n" + who;
		String body = "{\"req\":" + MiniJson.quote(me.handle()) + ",\"who\":" + MiniJson.quote(who) + ",\"ts\":" + ts + ",\"sig\":"
				+ MiniJson.quote(me.sign(signed)) + "}";
		return new Found(call("POST", "/lookup", body, READ_MILLIS));
	}

	/** Leaves an invite (sealed by ServerInvite) for a user, who gets it with their next presence update */
	public void invite(ServerIdentity me, String who, String blob, long ttlSeconds) throws IOException {
		long ts = System.currentTimeMillis();
		String signed = "SCPT-LINK-INVITE-1\n" + me.handle() + "\n" + ts + "\n" + who + "\n" + ttlSeconds + "\n" + sha256Hex(blob.getBytes(StandardCharsets.UTF_8));
		call("POST", "/invite", "{\"req\":" + MiniJson.quote(me.handle()) + ",\"who\":" + MiniJson.quote(who) + ",\"ttl\":" + ttlSeconds + ",\"blob\":"
				+ MiniJson.quote(blob) + ",\"ts\":" + ts + ",\"sig\":" + MiniJson.quote(me.sign(signed)) + "}", READ_MILLIS);
	}

	/** Removes from the server the invite received from {@code sender} */
	public void inviteDone(ServerIdentity me, String sender) throws IOException {
		long ts = System.currentTimeMillis();
		String signed = "SCPT-LINK-INVITE-DONE-1\n" + me.handle() + "\n" + ts + "\n" + sender;
		call("POST", "/invite/done", "{\"req\":" + MiniJson.quote(me.handle()) + ",\"who\":" + MiniJson.quote(sender) + ",\"ts\":" + ts + ",\"sig\":"
				+ MiniJson.quote(me.sign(signed)) + "}", READ_MILLIS);
	}

	/** Deletes this user's record on the server (name, key, address) */
	public void forget(ServerIdentity me) throws IOException {
		long ts = System.currentTimeMillis();
		String signed = "SCPT-LINK-FORGET-1\n" + me.handle() + "\n" + ts;
		call("POST", "/forget", "{\"key\":" + MiniJson.quote(me.publicKey()) + ",\"ts\":" + ts + ",\"sig\":" + MiniJson.quote(me.sign(signed)) + "}",
				READ_MILLIS);
	}

	// ----------------------------------------------------------------------------------------------------- pipe

	public void pipePut(byte[] token, int side, int seq, byte[] data) throws IOException {
		call("POST", "/pipe/" + hex(token) + "/" + side, "{\"seq\":" + seq + ",\"data\":\"" + Base64.getEncoder().encodeToString(data) + "\"}",
				READ_MILLIS);
	}

	/** The other side's chunks after {@code after}, waiting up to {@code waitSeconds} for news; acknowledges what was read */
	public PipePoll pipePoll(byte[] token, int side, int after, int waitSeconds) throws IOException {
		Map<String, Object> m = call("GET", "/pipe/" + hex(token) + "/" + side + "?after=" + after + "&wait=" + waitSeconds, null,
				READ_MILLIS + waitSeconds * 1000);
		PipePoll poll = new PipePoll();
		poll.peerPresent = Boolean.TRUE.equals(m.get("peer"));
		poll.closed = Boolean.TRUE.equals(m.get("closed"));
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

	public void pipeClose(byte[] token, int side) throws IOException {
		call("POST", "/pipe/" + hex(token) + "/" + side + "/close", "{}", READ_MILLIS);
	}

	// ------------------------------------------------------------------------------------------------- mailbox

	/** Drop id of a box: what a sender uses without being able to read: hex(SHA-256(box)) */
	public static String dropOf(byte[] box) {
		return sha256Hex(box);
	}

	/** Leaves a sealed message in a box (we know the box here: the contacts derive it from their shared secret) */
	public long mailPut(byte[] box, byte[] blob, int ttlDays) throws IOException {
		Map<String, Object> m = call("POST", "/mailbox/put/" + dropOf(box), "{\"blob\":\"" + Base64.getEncoder().encodeToString(blob)
				+ "\",\"ttl_days\":" + ttlDays + "}", READ_MILLIS);
		return num(m, "id");
	}

	public List<MailItem> mailGet(byte[] box, long after, int limit) throws IOException {
		Map<String, Object> m = call("GET", "/mailbox/get/" + hex(box) + "?after=" + after + "&limit=" + limit, null, READ_MILLIS);
		List<MailItem> items = new ArrayList<MailItem>();
		Object list = m.get("items");
		if (list instanceof List) {
			for (Object o : (List<?>) list) {
				Map<String, Object> i = obj(o);
				try {
					items.add(new MailItem(num(i, "id"), num(i, "ts"), Base64.getDecoder().decode(str(i, "blob"))));
				} catch (IllegalArgumentException e) {
					throw new IOException("The server sent a bad message", e);
				}
			}
		}
		return items;
	}

	public void mailAck(byte[] box, long upto) throws IOException {
		call("POST", "/mailbox/ack/" + hex(box), "{\"upto\":" + upto + "}", READ_MILLIS);
	}

	// ------------------------------------------------------------------------------------------------- plumbing

	private Map<String, Object> call(String method, String path, String jsonBody, int readMillis) throws IOException {
		URL url = new URL(base + path);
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
				c.setFixedLengthStreamingMode(bytes.length);
				c.setRequestProperty("Content-Type", "application/json");
				OutputStream out = c.getOutputStream();
				out.write(bytes);
				out.close();
			}
			int status = c.getResponseCode();
			InputStream in = status >= 400 ? c.getErrorStream() : c.getInputStream();
			String text = in == null ? "" : read(in);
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
				throw new ServerException(status, str(answer, "error"), str(answer, "message"));
			}
			return answer;
		} finally {
			c.disconnect();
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
