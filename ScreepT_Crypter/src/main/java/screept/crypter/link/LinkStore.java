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
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Properties;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.Identity;
import screept.crypter.engine.SecureLink;

/**
 * The contacts and settings of the chat in one file, sealed (ChaCha20-Poly1305) with a key derived from the user's private
 * key: the continuity keys inside are what authenticates the next sessions, so they never sit in clear on the disk. The
 * file is written whole to a temporary name and moved over the old one.
 */
final class LinkStore {

	/** Messages kept for one offline contact */
	static final int MAX_QUEUED = 200;

	/** What the file holds. */
	static final class State {
		final List<LinkContact> contacts = new ArrayList<LinkContact>();
		int listenPort = LinkSessionManager.DEFAULT_PORT;
		String relay = "";
		String socksProxy = "";
		boolean upnp;
		/** How the user presents himself to the contacts, and the small picture (may be null). */
		String profileName = "";
		byte[] profileAvatar;
		boolean notify = true;
		boolean alwaysOnTop;
		/** Contacts are told what was read, and we see what they read */
		boolean readReceipts = true;
		boolean trafficNote = true;
		/** What the window remembers by itself (last emoji, size of the pictures...): the engine does not look at it */
		final java.util.Map<String, String> choices = new java.util.TreeMap<String, String>();
		/** The chats kept on top of the list, in this order: "c" + contact id or "g" + group id */
		final List<String> favourites = new ArrayList<String>();
		/** Our invites nobody has used yet, and the user name each was sent to (or empty): they stay good when the app is closed and opened */
		final java.util.Map<String, String> invites = new java.util.LinkedHashMap<String, String>();
		/** The invites of others we wait to use. Guarded by itself */
		final List<LinkWaitingJoin> joins = new ArrayList<LinkWaitingJoin>();
		/** The addresses of this PC last time: in its network, and the public one when somebody told us. */
		String ownLocal = "";
		String ownPublic = "";
		/** SCPT Link Server: base URL (empty = off), access code, the public user name wanted, whether contacts may learn our address. */
		String serverUrl = screept.crypter.link.server.LinkServerClient.DEFAULT_URL;
		/** The user does not want any server, not even when the direct way fails; the address stays written */
		boolean serverOff;
		String serverCode = "";
		String serverUsername = "";
		boolean serverShare = true;
		/** The lighter entry point of that server, learned last time: the first call of the next start goes there at once */
		String serverFast = "";
		/** ECDSA key that signs for the server (ServerIdentity.toBytes), or null until the server is first used. */
		byte[] serverKey;
	}

	private final File file;
	private final byte[] key;

	LinkStore(File file, Identity me) {
		this.file = file;
		this.key = SecureLink.storageKey(me);
	}

	State load() throws IOException, CryptoException {
		State state = new State();
		if (!file.isFile()) {
			return state;
		}
		byte[] plain = SecureLink.openLocal(key, Files.readAllBytes(file.toPath()));
		Properties p = new Properties();
		p.load(new ByteArrayInputStream(plain));
		state.listenPort = intOf(p.getProperty("listenPort"), LinkSessionManager.DEFAULT_PORT);
		state.relay = p.getProperty("relay", "");
		state.socksProxy = p.getProperty("socks", "");
		state.upnp = "true".equals(p.getProperty("upnp"));
		state.profileName = p.getProperty("profileName", "");
		state.notify = !"false".equals(p.getProperty("notify"));
		state.alwaysOnTop = "true".equals(p.getProperty("onTop"));
		state.trafficNote = !"false".equals(p.getProperty("trafficNote"));
		state.readReceipts = !"false".equals(p.getProperty("readReceipts"));
		for (String name : p.stringPropertyNames()) {
			if (name.startsWith("choice.")) {
				state.choices.put(name.substring(7), p.getProperty(name));
			}
		}
		for (int f = 0; f < LinkSessionManager.MAX_FAVOURITES && p.getProperty("favourite" + f) != null; f++) {
			state.favourites.add(p.getProperty("favourite" + f));
		}
		loadInvites(p, state);
		state.serverUrl = p.getProperty("serverUrl", screept.crypter.link.server.LinkServerClient.DEFAULT_URL);
		state.serverOff = "true".equals(p.getProperty("serverOff"));
		state.serverCode = p.getProperty("serverCode", "");
		state.serverUsername = p.getProperty("serverUser", "");
		state.serverShare = !"false".equals(p.getProperty("serverShare"));
		state.serverKey = b64(p.getProperty("serverKey"));
		state.serverFast = p.getProperty("serverFast", "");
		state.ownLocal = p.getProperty("ownLocal", "");
		state.ownPublic = p.getProperty("ownPublic", "");
		state.profileAvatar = readAvatar("me");
		int count = intOf(p.getProperty("contacts"), 0);
		for (int i = 0; i < count; i++) {
			String c = "c" + i + ".";
			String peer = p.getProperty(c + "static");
			if (peer == null) {
				continue;
			}
			LinkContact contact = new LinkContact(p.getProperty(c + "name", "?"), b64(peer), b64(p.getProperty(c + "latest")));
			contact.previousKey = b64(p.getProperty(c + "previous"));
			contact.setAddresses(split(p.getProperty(c + "addresses", "")));
			for (String w : split(p.getProperty(c + "worked", ""))) {
				int at = w.lastIndexOf('=');
				if (at > 0) {
					contact.addressWorked(w.substring(0, at), longOf(w.substring(at + 1)));
				}
			}
			contact.setRelay(p.getProperty(c + "relay", ""));
			contact.setVerified("true".equals(p.getProperty(c + "verified")));
			contact.setPersistent("true".equals(p.getProperty(c + "persist")));
			contact.setSaveChosen(contact.isPersistent() || "true".equals(p.getProperty(c + "saveChosen")));
			contact.setNameCustom(!"false".equals(p.getProperty(c + "nameCustom")));
			contact.setAvatar(readAvatar(contact.id()));
			contact.setAnnouncedName(p.getProperty(c + "announced", ""));
			contact.setServerHandle(p.getProperty(c + "handle", ""));
			contact.setViaServer("true".equals(p.getProperty(c + "viaserver")));
			contact.seenAt(longOf(p.getProperty(c + "seen")));
			contact.setRests("true".equals(p.getProperty(c + "rests")));
			contact.lineAt = longOf(p.getProperty(c + "lineAt"));
			contact.setUnread(intOf(p.getProperty(c + "unread"), 0));
			contact.readUntil = longOf(p.getProperty(c + "readUntil"));
			byte[] rxTag = b64(p.getProperty(c + "rxTag"));
			if (rxTag != null && rxTag.length == 8) {
				contact.rxTag = rxTag;
				contact.rxCount = intOf(p.getProperty(c + "rxCount"), 0);
			}
			contact.doubtTag = b64(p.getProperty(c + "doubtTag"));
			for (int d = 0; contact.doubtTag != null; d++) {
				String text = p.getProperty(c + "doubt" + d);
				if (text == null) {
					break;
				}
				LinkContact.Sent sent = sent(p, c + "doubt" + d, text);
				sent.last = intOf(p.getProperty(c + "doubt" + d + "n"), Integer.MAX_VALUE);
				contact.doubt.add(sent);
			}
			for (int q = 0; q < MAX_QUEUED; q++) {
				String waiting = p.getProperty(c + "queue" + q);
				if (waiting == null) {
					break;
				}
				contact.queue.add(sent(p, c + "queue" + q, waiting));
			}
			contact.setMailKeys(b64(p.getProperty(c + "mailIn")), b64(p.getProperty(c + "mailInBefore")), b64(p.getProperty(c + "mailOut")), "true".equals(p.getProperty(c + "mailInUsed")));
			for (String id : p.getProperty(c + "seen_ids", "").split(",")) {
				if (!id.isEmpty()) {
					contact.seen.add(id);
				}
			}
			for (String id : p.getProperty(c + "owed_ids", "").split(",")) {
				if (id.matches("[0-9a-f]{32}")) {
					contact.owe(id);
				}
			}
			state.contacts.add(contact);
		}
		if (screept.crypter.link.server.LinkServerClient.OLD_DEFAULT_URL.equals(state.serverUrl)) {
			state.serverUrl = screept.crypter.link.server.LinkServerClient.DEFAULT_URL;
			state.serverFast = "";
			state.serverCode = "";
			for (LinkContact c : state.contacts) {
				c.forgetPosted(); // it was left at the other server
			}
		}
		return state;
	}

	private static void loadInvites(Properties p, State state) {
		for (int i = 0; p.getProperty("invite" + i) != null; i++) {
			state.invites.put(p.getProperty("invite" + i), p.getProperty("invite" + i + ".name", ""));
		}
		for (int i = 0; p.getProperty("join" + i) != null; i++) {
			String j = "join" + i;
			try {
				state.joins.add(LinkJoins.parse(p.getProperty(j), p.getProperty(j + ".me"), "true".equals(p.getProperty(j + ".past")), "true".equals(p.getProperty(j + ".server")),
						p.getProperty(j + ".note"), longOf(p.getProperty(j + ".since"))));
			} catch (CryptoException e) {
				// not worth failing the unlock
			}
		}
	}

	private static void saveInvites(Properties p, State state) {
		int i = 0;
		for (java.util.Map.Entry<String, String> e : state.invites.entrySet()) {
			p.setProperty("invite" + i, e.getKey());
			p.setProperty("invite" + i++ + ".name", e.getValue());
		}
		synchronized (state.joins) {
			for (i = 0; i < state.joins.size(); i++) {
				LinkWaitingJoin w = state.joins.get(i);
				String j = "join" + i;
				p.setProperty(j, w.text);
				p.setProperty(j + ".me", w.myName);
				p.setProperty(j + ".past", String.valueOf(w.wantHistory));
				p.setProperty(j + ".server", String.valueOf(w.useServer));
				p.setProperty(j + ".note", w.note);
				p.setProperty(j + ".since", String.valueOf(w.since));
			}
		}
	}

	void save(State state) throws IOException, CryptoException {
		Properties p = new Properties();
		p.setProperty("listenPort", String.valueOf(state.listenPort));
		p.setProperty("relay", state.relay);
		p.setProperty("socks", state.socksProxy);
		p.setProperty("upnp", String.valueOf(state.upnp));
		p.setProperty("profileName", state.profileName);
		p.setProperty("notify", String.valueOf(state.notify));
		p.setProperty("onTop", String.valueOf(state.alwaysOnTop));
		p.setProperty("trafficNote", String.valueOf(state.trafficNote));
		p.setProperty("readReceipts", String.valueOf(state.readReceipts));
		for (java.util.Map.Entry<String, String> c : state.choices.entrySet()) {
			p.setProperty("choice." + c.getKey(), c.getValue());
		}
		for (int f = 0; f < state.favourites.size(); f++) {
			p.setProperty("favourite" + f, state.favourites.get(f));
		}
		saveInvites(p, state);
		p.setProperty("ownLocal", state.ownLocal);
		p.setProperty("ownPublic", state.ownPublic);
		p.setProperty("serverUrl", state.serverUrl);
		p.setProperty("serverOff", String.valueOf(state.serverOff));
		p.setProperty("serverCode", state.serverCode);
		p.setProperty("serverUser", state.serverUsername);
		p.setProperty("serverShare", String.valueOf(state.serverShare));
		p.setProperty("serverFast", state.serverFast);
		if (state.serverKey != null) {
			p.setProperty("serverKey", b64(state.serverKey));
		}
		p.setProperty("contacts", String.valueOf(state.contacts.size()));
		int i = 0;
		for (LinkContact contact : state.contacts) {
			String c = "c" + i++ + ".";
			p.setProperty(c + "name", contact.name());
			p.setProperty(c + "static", b64(contact.peerStatic()));
			p.setProperty(c + "addresses", join(contact.addresses()));
			p.setProperty(c + "worked", join(contact.workedToSave()));
			p.setProperty(c + "relay", contact.relay());
			p.setProperty(c + "verified", String.valueOf(contact.isVerified()));
			p.setProperty(c + "persist", String.valueOf(contact.isPersistent()));
			p.setProperty(c + "saveChosen", String.valueOf(contact.isSaveChosen()));
			p.setProperty(c + "nameCustom", String.valueOf(contact.isNameCustom()));
			p.setProperty(c + "announced", contact.announcedName());
			p.setProperty(c + "handle", contact.serverHandle());
			p.setProperty(c + "viaserver", String.valueOf(contact.viaServer()));
			p.setProperty(c + "seen", String.valueOf(contact.lastSeen()));
			p.setProperty(c + "rests", String.valueOf(contact.rests()));
			p.setProperty(c + "lineAt", String.valueOf(contact.lineAt));
			p.setProperty(c + "unread", String.valueOf(contact.unread()));
			p.setProperty(c + "readUntil", String.valueOf(contact.readUntil));
			p.setProperty(c + "rxTag", b64(contact.rxTag));
			p.setProperty(c + "rxCount", String.valueOf(contact.rxCount));
			byte[][] mail = contact.mailKeys();
			String[] names = { "mailIn", "mailInBefore", "mailOut" };
			for (int k = 0; k < names.length; k++) {
				if (mail[k] != null) {
					p.setProperty(c + names[k], b64(mail[k]));
				}
			}
			p.setProperty(c + "mailInUsed", String.valueOf(mail[3] != null));
			synchronized (contact.seen) {
				p.setProperty(c + "seen_ids", String.join(",", contact.seen));
			}
			p.setProperty(c + "owed_ids", String.join(",", contact.owed()));
			List<LinkContact.Sent> waiting;
			synchronized (contact.queue) {
				waiting = new ArrayList<LinkContact.Sent>(contact.queue);
				if (contact.doubtTag != null) {
					p.setProperty(c + "doubtTag", b64(contact.doubtTag));
				}
				int d = 0;
				for (LinkContact.Sent sent : contact.doubt) {
					saveSent(p, c + "doubt" + d, sent);
					p.setProperty(c + "doubt" + d++ + "n", String.valueOf(sent.last));
				}
			}
			for (int q = 0; q < waiting.size() && q < MAX_QUEUED; q++) {
				saveSent(p, c + "queue" + q, waiting.get(q));
			}
			byte[] latest = contact.latestKeyCopy();
			if (latest != null) {
				p.setProperty(c + "latest", b64(latest));
			}
			byte[] previous = contact.previousKeyCopy();
			if (previous != null) {
				p.setProperty(c + "previous", b64(previous));
			}
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		p.store(out, null);
		File dir = file.getAbsoluteFile().getParentFile();
		if (!dir.isDirectory() && !dir.mkdirs()) {
			throw new IOException("Cannot create " + dir);
		}
		File tmp = new File(dir, file.getName() + ".tmp");
		Files.write(tmp.toPath(), SecureLink.sealLocal(key, out.toByteArray()));
		// not REPLACE_EXISTING: Java 8 on Windows deletes the old file first, and for an instant there is none
		Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE);
		syncAvatars(state);
	}

	/** The files just saved, by name: the state and the pictures. The caller holds the lock of the state. */
	java.util.Map<String, byte[]> files() throws IOException {
		java.util.Map<String, byte[]> found = new java.util.TreeMap<String, byte[]>();
		found.put(file.getName(), Files.readAllBytes(file.toPath()));
		File[] all = file.getAbsoluteFile().getParentFile().listFiles();
		for (File f : all == null ? new File[0] : all) {
			if (f.getName().startsWith(file.getName() + ".avatar.") && !f.getName().endsWith(".tmp")) {
				found.put(f.getName(), Files.readAllBytes(f.toPath()));
			}
		}
		return found;
	}

	// The pictures are kept apart (up to 1 MB each), sealed like the state, and written only when they change.
	private final java.util.Map<String, Integer> written = new java.util.HashMap<String, Integer>();

	private File avatarFile(String id) {
		return new File(file.getAbsoluteFile().getParentFile(), file.getName() + ".avatar." + id);
	}

	private byte[] readAvatar(String id) {
		File f = avatarFile(id);
		if (!f.isFile()) {
			return null;
		}
		try {
			byte[] pic = SecureLink.openLocal(key, Files.readAllBytes(f.toPath()));
			written.put(id, java.util.Arrays.hashCode(pic));
			return pic;
		} catch (IOException | CryptoException e) {
			return null; // a picture is not worth failing the unlock
		}
	}

	private void syncAvatars(State state) throws IOException, CryptoException {
		java.util.Set<String> keep = new java.util.HashSet<String>();
		keep.add("me");
		writeAvatar("me", state.profileAvatar);
		for (LinkContact contact : state.contacts) {
			keep.add(contact.id());
			writeAvatar(contact.id(), contact.avatar());
		}
		File[] all = file.getAbsoluteFile().getParentFile().listFiles();
		String prefix = file.getName() + ".avatar.";
		for (File f : all == null ? new File[0] : all) {
			if (f.getName().startsWith(prefix) && !keep.contains(f.getName().substring(prefix.length()))) {
				f.delete();
				written.remove(f.getName().substring(prefix.length()));
			}
		}
	}

	private void writeAvatar(String id, byte[] pic) throws IOException, CryptoException {
		Integer last = written.get(id);
		if (pic == null) {
			if (last != null || avatarFile(id).isFile()) {
				avatarFile(id).delete();
				written.remove(id);
			}
			return;
		}
		int now = java.util.Arrays.hashCode(pic);
		if (last != null && last == now) {
			return;
		}
		File tmp = new File(avatarFile(id).getPath() + ".tmp");
		Files.write(tmp.toPath(), SecureLink.sealLocal(key, pic));
		Files.move(tmp.toPath(), avatarFile(id).toPath(), StandardCopyOption.ATOMIC_MOVE);
		written.put(id, now);
	}

	private static void saveSent(Properties p, String key, LinkContact.Sent sent) {
		p.setProperty(key, sent.text);
		p.setProperty(key + ".id", sent.id);
		p.setProperty(key + ".time", String.valueOf(sent.time));
		p.setProperty(key + ".at", (sent.plain ? "plain" : String.valueOf(sent.postedAt)));
		if (sent.hidden) {
			p.setProperty(key + ".hidden", "true");
		}
	}

	private static LinkContact.Sent sent(Properties p, String key, String text) {
		String id = p.getProperty(key + ".id");
		LinkContact.Sent sent = id == null || !id.matches("[0-9a-f]{32}") ? new LinkContact.Sent(text) : new LinkContact.Sent(text, id, longOf(p.getProperty(key + ".time")));
		String at = p.getProperty(key + ".at", "plain"); // from a version without ids: nobody knows if it had left
		sent.plain = at.equals("plain") && key.contains("doubt");
		sent.postedAt = sent.plain ? 0 : longOf(at);
		sent.hidden = "true".equals(p.getProperty(key + ".hidden"));
		return sent;
	}

	private static int intOf(String s, int fallback) {
		try {
			return s == null ? fallback : Integer.parseInt(s.trim());
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	private static long longOf(String s) {
		try {
			return s == null ? 0 : Long.parseLong(s.trim());
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	private static String b64(byte[] b) {
		return Base64.getEncoder().encodeToString(b);
	}

	private static byte[] b64(String s) {
		return s == null || s.isEmpty() ? null : Base64.getDecoder().decode(s);
	}

	private static String join(List<String> list) {
		StringBuilder sb = new StringBuilder();
		for (String s : list) {
			sb.append(sb.length() == 0 ? "" : ",").append(s);
		}
		return sb.toString();
	}

	private static List<String> split(String s) {
		List<String> out = new ArrayList<String>();
		for (String part : s.split(",")) {
			if (!part.trim().isEmpty()) {
				out.add(part.trim());
			}
		}
		return out;
	}
}
