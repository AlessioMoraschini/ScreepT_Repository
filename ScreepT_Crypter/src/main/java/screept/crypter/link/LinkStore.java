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

	/** What the file holds. */
	static final class State {
		final List<LinkContact> contacts = new ArrayList<LinkContact>();
		int listenPort = LinkSessionManager.DEFAULT_PORT;
		String relay = "";
		String socksProxy = "";
		boolean upnp;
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
			contact.setRelay(p.getProperty(c + "relay", ""));
			contact.setVerified("true".equals(p.getProperty(c + "verified")));
			contact.setPersistent("true".equals(p.getProperty(c + "persist")));
			state.contacts.add(contact);
		}
		return state;
	}

	void save(State state) throws IOException, CryptoException {
		Properties p = new Properties();
		p.setProperty("listenPort", String.valueOf(state.listenPort));
		p.setProperty("relay", state.relay);
		p.setProperty("socks", state.socksProxy);
		p.setProperty("upnp", String.valueOf(state.upnp));
		p.setProperty("contacts", String.valueOf(state.contacts.size()));
		int i = 0;
		for (LinkContact contact : state.contacts) {
			String c = "c" + i++ + ".";
			p.setProperty(c + "name", contact.name());
			p.setProperty(c + "static", b64(contact.peerStatic()));
			p.setProperty(c + "addresses", join(contact.addresses()));
			p.setProperty(c + "relay", contact.relay());
			p.setProperty(c + "verified", String.valueOf(contact.isVerified()));
			p.setProperty(c + "persist", String.valueOf(contact.isPersistent()));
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
		Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
	}

	private static int intOf(String s, int fallback) {
		try {
			return s == null ? fallback : Integer.parseInt(s.trim());
		} catch (NumberFormatException e) {
			return fallback;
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
