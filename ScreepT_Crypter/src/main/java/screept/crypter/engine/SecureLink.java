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
package screept.crypter.engine;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * SCPT-Link session crypto (see SCPT-LINK-SPEC.md): a Noise handshake with a pre-shared key and a hybrid
 * X25519 + ML-KEM-768 exchange, then padded, authenticated frames. No sockets here.
 * <ul>
 * <li>First contact: {@code XXpsk0+hfs}, the PSK being the secret of the invite.</li>
 * <li>Known contact: {@code IKpsk0+hfs}, the PSK being the continuity key left by the previous session.</li>
 * </ul>
 * The PSK is mixed in before anything is sent, so the first message looks like random bytes and the listener can stay
 * silent unless it opens. The responder tries its candidate PSKs one by one (cheap: only hashing) and never answers
 * a message that matches none.
 * <p>
 * Experimental: the protocol is built from standard parts but has not been audited by third parties.
 */
public final class SecureLink {

	public static final String PROTOCOL_FIRST_CONTACT = "Noise_XXpsk0+hfs_25519+MLKEM768_ChaChaPoly_SHA256";
	public static final String PROTOCOL_KNOWN_CONTACT = "Noise_IKpsk0+hfs_25519+MLKEM768_ChaChaPoly_SHA256";

	public static final int TYPE_TEXT = 1;
	public static final int TYPE_PING = 2;
	public static final int TYPE_CLOSE = 3;
	public static final int TYPE_READY = 4;
	/** What the other side can do (one byte: the feature level), sent once per session; old peers ignore it. */
	public static final int TYPE_CAPS = 5;
	/** "I am typing": one byte, 1 = typing, 0 = stopped. */
	public static final int TYPE_TYPING = 6;
	/** Start of a file: id (4), size (8), SHA-256 (32), then the name in UTF-8. */
	public static final int TYPE_FILE_META = 7;
	/** A piece of a file: id (4), then the bytes. */
	public static final int TYPE_FILE_CHUNK = 8;
	/** Group chat data (see {@code screept.crypter.group.GroupSync}); a peer that does not know it ignores it */
	public static final int TYPE_GROUP = 9;
	/** Who the sender is: version (2), name length (2), name in UTF-8, then the SHA-256 of the picture if there is one; old peers ignore it. */
	public static final int TYPE_PROFILE = 10;
	/** "Send me your profile picture" (empty): answered with {@link #TYPE_PROFILE_PIC} frames. */
	public static final int TYPE_PROFILE_GET = 12;
	/** A piece of the profile picture: offset (4), total size (4), then the bytes. */
	public static final int TYPE_PROFILE_PIC = 13;
	/** "Delete a text of mine": version (1), the first 8 bytes of the SHA-256 of the text; old peers ignore it. */
	public static final int TYPE_DELETE = 11;
	/** The sender's handle at a SCPT Link Server (32 hex digits of ASCII), so the contact can find it there; old peers ignore it. */
	public static final int TYPE_SERVER_HANDLE = 14;
	/** Where the sender can be called and from which address it sees the receiver: only on a direct connection. */
	public static final int TYPE_ADDRESS = 15;
	/** How many texts of a session arrived (8 byte tag of the session, 4 byte count): what was not confirmed is sent again. */
	public static final int TYPE_ACK = 16;
	/** The secret (32 bytes) to leave letters for the sender at the SCPT Link Server; empty = leave none. Only to who said it knows letters, like the next two. */
	public static final int TYPE_MAILBOX = 17;
	/** A text with its id (16) and time (8), so that it is shown once also when it arrives with a letter too. Counted like {@link #TYPE_TEXT}. */
	public static final int TYPE_NOTE = 18;
	/** Ids (16 bytes each) of texts that arrived with a letter. */
	public static final int TYPE_RECEIVED = 19;

	/** Frames are padded to these plaintext sizes, so the length shows only the bucket. */
	private static final int[] BUCKETS = { 256, 512, 1024, 2048, 4096, 8192, 16384 };
	public static final int MAX_DATA = 16384 - 3;
	/** Both directions rekey (one way hash, forward secrecy) after this many frames. */
	public static final int REKEY_EVERY = 1000;

	private static final byte[] PROLOGUE = "SCPT-Link/1".getBytes(StandardCharsets.US_ASCII);
	private static final byte[] EMPTY = new byte[0];

	/** A PSK the responder will accept; {@code contactStatic} is null for an invite (first contact). */
	public static final class Candidate {
		final byte[] psk;
		final byte[] contactStatic;
		public final Object tag;

		public Candidate(byte[] psk, byte[] contactStatic, Object tag) {
			this.psk = psk.clone();
			this.contactStatic = contactStatic == null ? null : contactStatic.clone();
			this.tag = tag;
		}
	}

	/** One decrypted frame. */
	public static final class Frame {
		public final int type;
		public final byte[] data;

		Frame(int type, byte[] data) {
			this.type = type;
			this.data = data;
		}
	}

	private final byte[] myStatic;
	private final boolean initiator;
	private final byte[] peerStaticKnown;
	private final byte[] expectedFingerprint;
	private final List<Candidate> candidates;
	private Noise.Handshake handshake;
	private Candidate matched;
	/** Set by any handshake failure: a failed link never writes again (no third message after a refused key). */
	private boolean failed;

	private SecureLink(Identity me, boolean initiator, byte[] peerStatic, byte[] expectedFingerprint,
			List<Candidate> candidates) {
		this.myStatic = Arrays.copyOf(me.privateKey(), X25519.KEY_BYTES);
		this.initiator = initiator;
		this.peerStaticKnown = peerStatic == null ? null : peerStatic.clone();
		this.expectedFingerprint = expectedFingerprint;
		this.candidates = candidates;
	}

	/**
	 * The invitee: connects with the invite secret and refuses to go on (before sending its own key) unless the other
	 * side's static key has the fingerprint written in the invite.
	 */
	public static SecureLink firstContact(Identity me, byte[] inviteSecret, byte[] expectedFingerprint) throws CryptoException {
		requireHybrid(me);
		if (expectedFingerprint == null || expectedFingerprint.length != 32) {
			throw new CryptoException("The invite fingerprint is required");
		}
		SecureLink link = new SecureLink(me, true, null, expectedFingerprint.clone(), null);
		link.handshake = new Noise.Handshake(PROTOCOL_FIRST_CONTACT, true, PROLOGUE, link.myStatic, null,
				Collections.singletonList(inviteSecret), null);
		return link;
	}

	/** Calls a contact whose static key is stored; the PSK is the continuity key of the last session. */
	public static SecureLink knownContact(Identity me, byte[] continuityKey, byte[] peerStatic) throws CryptoException {
		requireHybrid(me);
		SecureLink link = new SecureLink(me, true, peerStatic, null, null);
		link.handshake = new Noise.Handshake(PROTOCOL_KNOWN_CONTACT, true, PROLOGUE, link.myStatic, peerStatic,
				Collections.singletonList(continuityKey), null);
		return link;
	}

	/** The side that listens, with every invite and contact PSK it would accept right now. */
	public static SecureLink responder(Identity me, List<Candidate> candidates) throws CryptoException {
		requireHybrid(me);
		return new SecureLink(me, false, null, null, new ArrayList<Candidate>(candidates));
	}

	private static void requireHybrid(Identity me) throws CryptoException {
		if (me == null || !me.isPostQuantum()) {
			throw new CryptoException("SCPT-Link needs a post-quantum key (made or upgraded in Keys)");
		}
	}

	// -------------------------------------------------------------------------------------------- handshake

	public boolean handshakeDone() {
		return handshake != null && handshake.finished();
	}

	public boolean isMyTurnToWrite() {
		return handshake != null && handshake.isMyTurnToWrite();
	}

	/** The next handshake message to send. */
	public byte[] write() throws CryptoException {
		if (failed) {
			throw new CryptoException("The handshake failed");
		}
		if (handshake == null) {
			throw new CryptoException("Nothing received yet");
		}
		return handshake.write(EMPTY);
	}

	/**
	 * A handshake message from the other side. As responder the first call picks the candidate; if none opens it, this
	 * throws and the caller must close the connection without answering.
	 */
	public void read(byte[] message) throws CryptoException {
		if (failed) {
			throw new CryptoException("The handshake failed");
		}
		try {
			if (handshake == null) {
				readFirstAsResponder(message);
				return;
			}
			handshake.read(message);
			checkPeer();
		} catch (CryptoException e) {
			failed = true;
			throw e;
		}
	}

	private void readFirstAsResponder(byte[] message) throws CryptoException {
		for (Candidate c : candidates) {
			String name = c.contactStatic == null ? PROTOCOL_FIRST_CONTACT : PROTOCOL_KNOWN_CONTACT;
			Noise.Handshake h = new Noise.Handshake(name, false, PROLOGUE, myStatic, null,
					Collections.singletonList(c.psk), null);
			try {
				h.read(message);
			} catch (CryptoException notThisOne) {
				continue;
			}
			if (c.contactStatic != null && !java.security.MessageDigest.isEqual(c.contactStatic, h.remoteStatic())) {
				continue;
			}
			handshake = h;
			matched = c;
			return;
		}
		throw new CryptoException("No invite or contact matches this connection");
	}

	/** An initiator that knew who it was calling must have reached exactly that key (or the key of the invite). */
	private void checkPeer() throws CryptoException {
		byte[] seen = handshake.remoteStatic();
		if (!initiator || seen == null) {
			return;
		}
		boolean wrongKey = peerStaticKnown != null && !java.security.MessageDigest.isEqual(peerStaticKnown, seen);
		boolean wrongFingerprint = expectedFingerprint != null
				&& !java.security.MessageDigest.isEqual(expectedFingerprint, fingerprint(seen));
		if (wrongKey || wrongFingerprint) {
			throw new CryptoException("The other side is not who it should be");
		}
	}

	/** The candidate (invite or contact) that opened the connection; responder only. */
	public Candidate matched() {
		return matched;
	}

	/** The other side's static X25519 key, known once it has been received. */
	public byte[] peerStatic() {
		if (handshake == null) {
			return null;
		}
		byte[] pub = handshake.remoteStatic();
		return pub == null ? peerStaticKnown == null ? null : peerStaticKnown.clone() : pub;
	}

	/**
	 * A key for the next session with this contact, derived from this one (from the chaining key, not the public hash). Both sides must replace the old one only
	 * after the session is confirmed (the responder sends {@link #TYPE_READY} first, the initiator saves on receiving it).
	 */
	public byte[] continuityKey() throws CryptoException {
		requireDone();
		return handshake.continuityKey();
	}

	public byte[] handshakeHash() throws CryptoException {
		requireDone();
		return handshake.handshakeHash();
	}

	private void requireDone() throws CryptoException {
		if (!handshakeDone()) {
			throw new CryptoException("The handshake is not finished");
		}
	}

	// ------------------------------------------------------------------------------------------------ frames

	private static int bucket(int length) throws CryptoException {
		for (int b : BUCKETS) {
			if (length <= b) {
				return b;
			}
		}
		throw new CryptoException("Message too long");
	}

	/** A padded, authenticated frame, ready for the wire. */
	public byte[] seal(int type, byte[] data) throws CryptoException {
		requireDone();
		if (data.length > MAX_DATA) {
			throw new CryptoException("Message too long");
		}
		byte[] plain = new byte[bucket(3 + data.length)];
		plain[0] = (byte) type;
		plain[1] = (byte) (data.length >>> 8);
		plain[2] = (byte) data.length;
		System.arraycopy(data, 0, plain, 3, data.length);
		Noise.CipherState send = handshake.sendCipher();
		byte[] out = send.encrypt(EMPTY, plain);
		if (send.counter() % REKEY_EVERY == 0) {
			send.rekey();
		}
		return out;
	}

	public Frame open(byte[] wire) throws CryptoException {
		requireDone();
		Noise.CipherState receive = handshake.receiveCipher();
		byte[] plain = receive.decrypt(EMPTY, wire);
		if (receive.counter() % REKEY_EVERY == 0) {
			receive.rekey();
		}
		if (plain.length < 3) {
			throw new CryptoException("Damaged frame");
		}
		int length = (plain[1] & 0xff) << 8 | (plain[2] & 0xff);
		if (3 + length > plain.length || plain.length != bucket(3 + length)) {
			throw new CryptoException("Damaged frame");
		}
		return new Frame(plain[0] & 0xff, Arrays.copyOfRange(plain, 3, 3 + length));
	}

	// ----------------------------------------------------------------------------------- identity of a contact

	/** What an invite pins and what people compare: SHA-256 of a label and the static X25519 key. */
	public static byte[] fingerprint(byte[] staticPublicKey) {
		return Noise.hash("SCPT-Link/fingerprint/v1".getBytes(StandardCharsets.US_ASCII),
				Arrays.copyOf(staticPublicKey, X25519.KEY_BYTES));
	}

	/** The static X25519 key of an identity, as used in the handshake. */
	public static byte[] staticKey(Identity id) {
		return Arrays.copyOf(id.publicKey(), X25519.KEY_BYTES);
	}

	/** Sixty digits, the same for both sides whichever fingerprint comes first, to compare by voice or in person. */
	public static String safetyNumber(byte[] fingerprintA, byte[] fingerprintB) {
		List<byte[]> both = new ArrayList<byte[]>(Arrays.asList(fingerprintA, fingerprintB));
		Collections.sort(both, new Comparator<byte[]>() {
			@Override
			public int compare(byte[] x, byte[] y) {
				for (int i = 0; i < x.length && i < y.length; i++) {
					int d = (x[i] & 0xff) - (y[i] & 0xff);
					if (d != 0) {
						return d;
					}
				}
				return x.length - y.length;
			}
		});
		byte[][] blocks = Noise.hkdf(Recipients.concat(both.get(0), both.get(1)),
				"SCPT-Link/safety-number/v1".getBytes(StandardCharsets.US_ASCII), 2);
		byte[] bytes = Recipients.concat(blocks[0], blocks[1]);
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < 12; i++) {
			long v = ((bytes[4 * i] & 0xffL) << 24 | (bytes[4 * i + 1] & 0xffL) << 16 | (bytes[4 * i + 2] & 0xffL) << 8
					| (bytes[4 * i + 3] & 0xffL)) % 100000L;
			sb.append(i == 0 ? "" : " ").append(String.format("%05d", v));
		}
		return sb.toString();
	}

	// ------------------------------------------------------------------------------------- local state

	private static final ChaCha20Poly1305Layer LOCAL = new ChaCha20Poly1305Layer(0, "link-store");
	private static final byte[] LOCAL_MAGIC = "SLS1".getBytes(StandardCharsets.US_ASCII);

	/** The key that seals the app's local link state (contacts and their continuity keys) for this identity. */
	public static byte[] storageKey(Identity id) {
		return Noise.hkdf(id.privateKey(), "SCPT-Link/store/v1".getBytes(StandardCharsets.US_ASCII), 1)[0];
	}

	/** The key that seals the saved conversations: independent from {@link #storageKey} (another label). */
	public static byte[] historyKey(Identity id) {
		return Noise.hkdf(id.privateKey(), "SCPT-Link/history/v1".getBytes(StandardCharsets.US_ASCII), 1)[0];
	}

	/** The key of one backup of this identity: the salt is made for that backup and written in it. */
	public static byte[] backupKey(Identity id, byte[] salt) {
		return Noise.hkdf(id.privateKey(), Recipients.concat("SCPT-Link/backup/v1".getBytes(StandardCharsets.US_ASCII), salt), 1)[0];
	}

	/** {@code SLS1 | nonce(12) | ciphertext+tag}; the nonce is random, the file is rewritten whole. */
	public static byte[] sealLocal(byte[] key, byte[] plain) throws CryptoException {
		byte[] nonce = new byte[12];
		new java.security.SecureRandom().nextBytes(nonce);
		return Recipients.concat(Recipients.concat(LOCAL_MAGIC, nonce), LOCAL.encrypt(key, nonce, LOCAL_MAGIC, plain));
	}

	public static byte[] openLocal(byte[] key, byte[] sealed) throws CryptoException {
		if (sealed.length < LOCAL_MAGIC.length + 12 + Noise.TAG_LEN || !Arrays.equals(Arrays.copyOf(sealed, 4), LOCAL_MAGIC)) {
			throw new CryptoException("Not a link state file");
		}
		return LOCAL.decrypt(key, Arrays.copyOfRange(sealed, 4, 16), LOCAL_MAGIC, Arrays.copyOfRange(sealed, 16, sealed.length));
	}
}
