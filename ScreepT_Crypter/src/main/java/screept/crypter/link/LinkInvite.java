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
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

import screept.crypter.engine.CryptoException;
import screept.crypter.link.server.LinkServerClient;

/**
 * An SCPT-Link invitation: a short text ({@code scpt-link:1:...}) that can be pasted or shown as a QR code. It carries the
 * fingerprint of the inviter's key (so the key itself, 1.2 KB, travels in the handshake), a single-use secret, an expiry
 * and where to connect. The chat that carries it (Telegram, WhatsApp...) is not secret: anyone who reads the invite can
 * try to use it, so it is single-use and expires, and the safety number must be compared afterwards.
 */
public final class LinkInvite {

	public static final String PREFIX = "scpt-link:1:";
	public static final int SECRET_BYTES = 32;
	public static final int FINGERPRINT_BYTES = 32;
	private static final int MAX_HINTS = 8;
	/** Begins the hint that is not an address but the SCPT Link Server where the inviter also waits; older versions skip it */
	private static final String SERVER_MARK = "@";

	private final boolean behindNat;
	private final long expiresAtSeconds;
	private final byte[] fingerprint;
	private final byte[] secret;
	private final List<String> hints;

	/**
	 * @param behindNat whether the inviter cannot be reached directly (then {@code hints} lists relays, and the other
	 *                  side answers with an invite of their own or both use a relay)
	 * @param hints     {@code host:port} of the inviter, or of relays that will pair both sides
	 */
	public LinkInvite(boolean behindNat, long expiresAtSeconds, byte[] fingerprint, byte[] secret, List<String> hints) {
		if (fingerprint.length != FINGERPRINT_BYTES || secret.length != SECRET_BYTES || hints.size() > MAX_HINTS) {
			throw new IllegalArgumentException("Invalid invite");
		}
		this.behindNat = behindNat;
		this.expiresAtSeconds = expiresAtSeconds;
		this.fingerprint = fingerprint.clone();
		this.secret = secret.clone();
		this.hints = Collections.unmodifiableList(new ArrayList<String>(hints));
	}

	public boolean isBehindNat() {
		return behindNat;
	}

	public long expiresAtSeconds() {
		return expiresAtSeconds;
	}

	public boolean isExpired(long nowSeconds) {
		return nowSeconds > expiresAtSeconds;
	}

	public byte[] fingerprint() {
		return fingerprint.clone();
	}

	public byte[] secret() {
		return secret.clone();
	}

	public List<String> hints() {
		return hints;
	}

	/** The hint for a server: the one of the website is left out, to keep the invite short */
	static String serverHint(String url) {
		return SERVER_MARK + (LinkServerClient.DEFAULT_URL.equals(url) ? "" : url);
	}

	static boolean isServerHint(String hint) {
		return hint.startsWith(SERVER_MARK);
	}

	/** The SCPT Link Server where the inviter also waits (so it works from any network), or null */
	public String server() {
		for (String h : hints) {
			if (isServerHint(h)) {
				return h.length() == SERVER_MARK.length() ? LinkServerClient.DEFAULT_URL : h.substring(SERVER_MARK.length());
			}
		}
		return null;
	}

	/** The meeting token a relay uses to pair the two sides; it does not reveal the secret. */
	public byte[] relayToken() {
		return LinkRelay.token(secret);
	}

	public String toText() {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(behindNat ? 1 : 0);
		for (int i = 3; i >= 0; i--) {
			out.write((int) (expiresAtSeconds >>> (8 * i)));
		}
		out.write(fingerprint, 0, fingerprint.length);
		out.write(secret, 0, secret.length);
		out.write(hints.size());
		for (String h : hints) {
			byte[] b = h.getBytes(StandardCharsets.UTF_8);
			out.write(b.length);
			out.write(b, 0, b.length);
		}
		byte[] body = out.toByteArray();
		byte[] full = Arrays.copyOf(body, body.length + 4);
		System.arraycopy(checksum(body), 0, full, body.length, 4);
		return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(full);
	}

	/** Accepts the text pasted with spaces or line breaks; refuses anything mistyped or truncated. */
	public static LinkInvite parse(String text) throws CryptoException {
		String t = text == null ? "" : text.replaceAll("\\s", "");
		if (!t.startsWith(PREFIX)) {
			throw new CryptoException("Not a ScreepT invite (it starts with " + PREFIX + ")");
		}
		byte[] full;
		try {
			full = Base64.getUrlDecoder().decode(t.substring(PREFIX.length()));
		} catch (IllegalArgumentException e) {
			throw new CryptoException("The invite is damaged");
		}
		int fixed = 1 + 4 + FINGERPRINT_BYTES + SECRET_BYTES + 1;
		if (full.length < fixed + 4) {
			throw new CryptoException("The invite is incomplete");
		}
		byte[] body = Arrays.copyOf(full, full.length - 4);
		if (!MessageDigest.isEqual(checksum(body), Arrays.copyOfRange(full, full.length - 4, full.length))) {
			throw new CryptoException("The invite has a typo (checksum does not match)");
		}
		int at = 0;
		boolean nat = body[at++] != 0;
		long expires = 0;
		for (int i = 0; i < 4; i++) {
			expires = expires << 8 | (body[at++] & 0xffL);
		}
		byte[] fp = Arrays.copyOfRange(body, at, at + FINGERPRINT_BYTES);
		at += FINGERPRINT_BYTES;
		byte[] secret = Arrays.copyOfRange(body, at, at + SECRET_BYTES);
		at += SECRET_BYTES;
		int count = body[at++] & 0xff;
		if (count > MAX_HINTS) {
			throw new CryptoException("The invite is damaged");
		}
		List<String> hints = new ArrayList<String>();
		for (int i = 0; i < count; i++) {
			if (at >= body.length) {
				throw new CryptoException("The invite is incomplete");
			}
			int n = body[at++] & 0xff;
			if (at + n > body.length) {
				throw new CryptoException("The invite is incomplete");
			}
			hints.add(new String(body, at, n, StandardCharsets.UTF_8));
			at += n;
		}
		if (at != body.length) {
			throw new CryptoException("The invite is damaged");
		}
		return new LinkInvite(nat, expires, fp, secret, hints);
	}

	private static byte[] checksum(byte[] body) {
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			md.update(PREFIX.getBytes(StandardCharsets.US_ASCII));
			return Arrays.copyOf(md.digest(body), 4);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
