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
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

/**
 * The Noise Protocol Framework (revision 34) with the hybrid forward secrecy extension (draft "hfs": tokens {@code e1} and
 * {@code ekem1}, here with ML-KEM-768), over X25519, ChaCha20-Poly1305 and SHA-256. Only the patterns XX and IK are
 * included, with any {@code pskN} modifiers and {@code hfs}. The classical part is checked against the official test
 * vectors; the hybrid tokens follow the draft but have no official vectors (see SCPT-LINK-SPEC.md).
 * <p>
 * Used by {@link SecureLink}; package-private on purpose, because it needs the package-private X25519 and ML-KEM.
 */
final class Noise {

	static final int DH_LEN = X25519.KEY_BYTES;
	static final int HASH_LEN = 32;
	static final int TAG_LEN = ChaCha20Poly1305Layer.TAG_BYTES;
	static final int MAX_MESSAGE = 65535;

	private static final ChaCha20Poly1305Layer AEAD = new ChaCha20Poly1305Layer(0, "noise");
	private static final byte[] EMPTY = new byte[0];

	private Noise() {
	}

	static byte[] hash(byte[]... parts) {
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			for (byte[] p : parts) {
				md.update(p);
			}
			return md.digest();
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Noise HKDF (HMAC-SHA256): {@code outputs} blocks of 32 bytes. */
	static byte[][] hkdf(byte[] chainingKey, byte[] input, int outputs) {
		byte[] temp = Pbkdf2.hmacSha256(chainingKey, input);
		byte[][] out = new byte[outputs][];
		byte[] previous = EMPTY;
		for (int i = 0; i < outputs; i++) {
			previous = Pbkdf2.hmacSha256(temp, Recipients.concat(previous, new byte[] { (byte) (i + 1) }));
			out[i] = previous;
		}
		Arrays.fill(temp, (byte) 0);
		return out;
	}

	private static byte[] nonce(long n) {
		byte[] nonce = new byte[12];
		for (int i = 0; i < 8; i++) {
			nonce[4 + i] = (byte) (n >>> (8 * i));
		}
		return nonce;
	}

	// ---------------------------------------------------------------------------------------- CipherState

	/** A key and a counter. Without a key it passes data through, as the handshake needs. */
	static final class CipherState {
		private byte[] key;
		private long n;

		CipherState(byte[] key) {
			this.key = key == null ? null : key.clone();
		}

		boolean hasKey() {
			return key != null;
		}

		/** Messages protected so far (the counter). */
		long counter() {
			return n;
		}

		byte[] encrypt(byte[] ad, byte[] plain) throws CryptoException {
			if (key == null) {
				return plain;
			}
			if (n == -1L) {
				throw new CryptoException("Session exhausted");
			}
			byte[] out = AEAD.encrypt(key, nonce(n), ad, plain);
			n++;
			return out;
		}

		byte[] decrypt(byte[] ad, byte[] cipher) throws CryptoException {
			if (key == null) {
				return cipher;
			}
			if (n == -1L) {
				throw new CryptoException("Session exhausted");
			}
			byte[] out = AEAD.decrypt(key, nonce(n), ad, cipher);
			n++;
			return out;
		}

		/** REKEY of the specification: the new key is the encryption of zeros under the last nonce. */
		void rekey() throws CryptoException {
			byte[] fresh = AEAD.encrypt(key, nonce(-1L), EMPTY, new byte[32]);
			Arrays.fill(key, (byte) 0);
			key = Arrays.copyOf(fresh, 32);
			Arrays.fill(fresh, (byte) 0);
		}

		void wipe() {
			if (key != null) {
				Arrays.fill(key, (byte) 0);
			}
		}
	}

	// -------------------------------------------------------------------------------------- SymmetricState

	private static final class SymmetricState {
		private byte[] ck;
		private byte[] h;
		private CipherState cs = new CipherState(null);

		SymmetricState(String protocolName) {
			byte[] name = protocolName.getBytes(StandardCharsets.US_ASCII);
			h = name.length <= HASH_LEN ? Arrays.copyOf(name, HASH_LEN) : hash(name);
			ck = h.clone();
		}

		void mixHash(byte[] data) {
			h = hash(h, data);
		}

		void mixKey(byte[] input) {
			byte[][] out = hkdf(ck, input, 2);
			ck = out[0];
			cs = new CipherState(out[1]);
			Arrays.fill(out[1], (byte) 0);
		}

		void mixKeyAndHash(byte[] input) {
			byte[][] out = hkdf(ck, input, 3);
			ck = out[0];
			mixHash(out[1]);
			cs = new CipherState(out[2]);
			Arrays.fill(out[1], (byte) 0);
			Arrays.fill(out[2], (byte) 0);
		}

		boolean hasKey() {
			return cs.hasKey();
		}

		byte[] encryptAndHash(byte[] plain) throws CryptoException {
			byte[] out = cs.encrypt(h, plain);
			mixHash(out);
			return out;
		}

		byte[] decryptAndHash(byte[] cipher) throws CryptoException {
			byte[] out = cs.decrypt(h, cipher);
			mixHash(cipher);
			return out;
		}

		CipherState[] split() {
			byte[][] out = hkdf(ck, EMPTY, 2);
			CipherState[] states = { new CipherState(out[0]), new CipherState(out[1]) };
			Arrays.fill(out[0], (byte) 0);
			Arrays.fill(out[1], (byte) 0);
			return states;
		}

		void wipe() {
			Arrays.fill(ck, (byte) 0);
			cs.wipe();
		}
	}

	// ----------------------------------------------------------------------------------------- Handshake

	/** One side of a handshake. Alternate {@link #write} and {@link #read} until {@link #finished()}. */
	static final class Handshake {
		private final SymmetricState ss;
		private final boolean initiator;
		private final List<List<String>> messages = new ArrayList<List<String>>();
		private final boolean usesPsk;
		private final Deque<byte[]> psks = new ArrayDeque<byte[]>();
		private final byte[] s;
		private final byte[] sPub;
		private byte[] e;
		private byte[] ePub;
		private byte[] rs;
		private byte[] re;
		private byte[] kemSeed;
		private byte[] kemDecapsulationKey;
		private byte[] re1;
		private int index;
		private CipherState send;
		private CipherState receive;
		private final byte[] fixedEphemeral;
		private byte[] continuity;

		/**
		 * @param protocolName e.g. {@code Noise_XXpsk0+hfs_25519+MLKEM768_ChaChaPoly_SHA256}
		 * @param s            own static private key (X25519), if the pattern sends it
		 * @param rs           the other side's static public key, if the pattern knows it beforehand (IK, as responder
		 *                     the initiator's is learned in the handshake and this stays null)
		 * @param psks         pre-shared keys in order of use
		 * @param fixedEphemeral only for the official test vectors; null in real use
		 */
		Handshake(String protocolName, boolean initiator, byte[] prologue, byte[] s, byte[] rs, List<byte[]> psks,
				byte[] fixedEphemeral) throws CryptoException {
			String[] parts = protocolName.split("_");
			if (parts.length != 5 || !parts[0].equals("Noise") || !parts[3].equals("ChaChaPoly") || !parts[4].equals("SHA256")) {
				throw new CryptoException("Unsupported protocol " + protocolName);
			}
			boolean hfs = parts[2].equals("25519+MLKEM768");
			if (!hfs && !parts[2].equals("25519")) {
				throw new CryptoException("Unsupported protocol " + protocolName);
			}
			String base = parts[1];
			int cut = 0;
			while (cut < base.length() && Character.isUpperCase(base.charAt(cut))) {
				cut++;
			}
			String pattern = base.substring(0, cut);
			String[] modifiers = cut < base.length() ? base.substring(cut).split("\\+") : new String[0];
			boolean preResponderStatic;
			if (pattern.equals("XX")) {
				preResponderStatic = false;
				add("e");
				add("e", "ee", "s", "es");
				add("s", "se");
			} else if (pattern.equals("IK")) {
				preResponderStatic = true;
				add("e", "es", "s", "ss");
				add("e", "ee", "se");
			} else {
				throw new CryptoException("Unsupported pattern " + pattern);
			}
			boolean psk = false;
			boolean kem = false;
			for (String m : modifiers) {
				if (m.startsWith("psk") && m.length() > 3) {
					int at = Integer.parseInt(m.substring(3));
					if (at == 0) {
						messages.get(0).add(0, "psk");
					} else if (at <= messages.size()) {
						messages.get(at - 1).add("psk");
					} else {
						throw new CryptoException("Unsupported modifier " + m);
					}
					psk = true;
				} else if (m.equals("hfs")) {
					kem = true;
				} else {
					throw new CryptoException("Unsupported modifier " + m);
				}
			}
			if (kem != hfs) {
				throw new CryptoException("The hfs modifier and the KEM name must go together");
			}
			if (kem) {
				insertAfter(messages.get(0), firstDiffieHellman(messages.get(0)), "e1");
				insertAfter(messages.get(1), "ee", "ekem1");
			}
			this.usesPsk = psk;
			this.initiator = initiator;
			this.s = s == null ? null : s.clone();
			this.sPub = s == null ? null : X25519.publicKey(s);
			this.rs = rs == null ? null : rs.clone();
			this.fixedEphemeral = fixedEphemeral;
			int needed = 0;
			for (List<String> m : messages) {
				for (String t : m) {
					if (t.equals("psk")) {
						needed++;
					}
				}
			}
			if (psks == null ? needed != 0 : psks.size() != needed) {
				throw new CryptoException("The protocol needs " + needed + " pre-shared keys");
			}
			if (psks != null) {
				for (byte[] p : psks) {
					if (p.length != 32) {
						throw new CryptoException("A pre-shared key is 32 bytes");
					}
					this.psks.add(p.clone());
				}
			}
			ss = new SymmetricState(protocolName);
			ss.mixHash(prologue == null ? EMPTY : prologue);
			if (preResponderStatic) {
				byte[] pub = initiator ? this.rs : sPub;
				if (pub == null) {
					throw new CryptoException("This pattern needs the responder's static key beforehand");
				}
				ss.mixHash(pub);
			}
			requireKeys();
		}

		private void add(String... tokens) {
			messages.add(new ArrayList<String>(Arrays.asList(tokens)));
		}

		/** The draft puts e1 right after the first DH of the message (so it is encrypted), else right after e. */
		private static String firstDiffieHellman(List<String> tokens) {
			for (String t : tokens) {
				if (t.length() == 2 && "es".indexOf(t.charAt(0)) >= 0 && "es".indexOf(t.charAt(1)) >= 0) {
					return t;
				}
			}
			return "e";
		}

		private static void insertAfter(List<String> tokens, String after, String token) {
			tokens.add(tokens.indexOf(after) + 1, token);
		}

		private void requireKeys() throws CryptoException {
			if (s == null) {
				throw new CryptoException("This side needs a static key");
			}
			if (initiator && messages.get(0).contains("es") && rs == null) {
				throw new CryptoException("This pattern needs the responder's static key beforehand");
			}
		}

		private boolean writes(int i) {
			return (i % 2 == 0) == initiator;
		}

		int messageCount() {
			return messages.size();
		}

		boolean finished() {
			return index == messages.size();
		}

		boolean isMyTurnToWrite() {
			return !finished() && writes(index);
		}

		byte[] handshakeHash() {
			return ss.h.clone();
		}

		byte[] remoteStatic() {
			return rs == null ? null : rs.clone();
		}

		/**
		 * A key for the next session, derived from the chaining key (which holds every DH and KEM secret and the PSK).
		 * Never from the handshake hash: that is built from public data and the PSK-derived value, so whoever knows the
		 * PSK and records the session could compute it.
		 */
		byte[] continuityKey() {
			return continuity.clone();
		}

		CipherState sendCipher() {
			return send;
		}

		CipherState receiveCipher() {
			return receive;
		}

		private void dh(byte[] priv, byte[] pub) throws CryptoException {
			if (priv == null || pub == null) {
				throw new CryptoException("Missing key");
			}
			byte[] out = X25519.scalarMult(priv, pub);
			if (X25519.isZero(out)) {
				throw new CryptoException("Invalid public key");
			}
			ss.mixKey(out);
			Arrays.fill(out, (byte) 0);
		}

		byte[] write(byte[] payload) throws CryptoException {
			if (!isMyTurnToWrite()) {
				throw new CryptoException("Not this side's turn");
			}
			java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
			try {
				for (String token : messages.get(index)) {
					if (token.equals("e")) {
						e = fixedEphemeral != null ? fixedEphemeral.clone() : X25519.newPrivateKey();
						ePub = X25519.publicKey(e);
						out.write(ePub);
						ss.mixHash(ePub);
						if (usesPsk) {
							ss.mixKey(ePub);
						}
					} else if (token.equals("s")) {
						out.write(ss.encryptAndHash(sPub));
					} else if (token.equals("psk")) {
						ss.mixKeyAndHash(psks.removeFirst());
					} else if (token.equals("e1")) {
						kemSeed = MlKem768.newSeed();
						kemDecapsulationKey = MlKem768.decapsulationKey(kemSeed);
						out.write(ss.encryptAndHash(MlKem768.publicKey(kemSeed)));
					} else if (token.equals("ekem1")) {
						MlKem768.Encapsulation enc = MlKem768.encapsulate(re1);
						out.write(ss.encryptAndHash(enc.ciphertext));
						ss.mixKey(enc.secret);
						Arrays.fill(enc.secret, (byte) 0);
					} else {
						diffieHellman(token);
					}
				}
				out.write(ss.encryptAndHash(payload == null ? EMPTY : payload));
			} catch (java.io.IOException impossible) {
				throw new IllegalStateException(impossible);
			}
			byte[] message = out.toByteArray();
			if (message.length > MAX_MESSAGE) {
				throw new CryptoException("Message too long");
			}
			advance();
			return message;
		}

		byte[] read(byte[] message) throws CryptoException {
			if (finished() || writes(index)) {
				throw new CryptoException("Not this side's turn");
			}
			if (message.length > MAX_MESSAGE) {
				throw new CryptoException("Message too long");
			}
			int at = 0;
			for (String token : messages.get(index)) {
				int extra = ss.hasKey() ? TAG_LEN : 0;
				if (token.equals("e")) {
					re = take(message, at, DH_LEN);
					at += DH_LEN;
					ss.mixHash(re);
					if (usesPsk) {
						ss.mixKey(re);
					}
				} else if (token.equals("s")) {
					rs = ss.decryptAndHash(take(message, at, DH_LEN + extra));
					at += DH_LEN + extra;
				} else if (token.equals("psk")) {
					ss.mixKeyAndHash(psks.removeFirst());
				} else if (token.equals("e1")) {
					int n = MlKem768.PUBLIC_KEY_BYTES + extra;
					re1 = ss.decryptAndHash(take(message, at, n));
					at += n;
					if (!MlKem768.isValidPublicKey(re1)) {
						throw new CryptoException("Invalid public key");
					}
				} else if (token.equals("ekem1")) {
					int n = MlKem768.CIPHERTEXT_BYTES + extra;
					byte[] ct = ss.decryptAndHash(take(message, at, n));
					at += n;
					byte[] secret = MlKem768.decapsulate(kemDecapsulationKey, ct);
					ss.mixKey(secret);
					Arrays.fill(secret, (byte) 0);
				} else {
					diffieHellman(token);
				}
			}
			byte[] payload = ss.decryptAndHash(take(message, at, message.length - at));
			advance();
			return payload;
		}

		private void diffieHellman(String token) throws CryptoException {
			// token "xy": x = initiator's key, y = responder's key
			char a = token.charAt(0);
			char b = token.charAt(1);
			byte[] initiatorKey = a == 'e' ? e : s;
			byte[] responderPub = b == 'e' ? re : rs;
			byte[] responderKey = b == 'e' ? e : s;
			byte[] initiatorPub = a == 'e' ? re : rs;
			if (initiator) {
				dh(initiatorKey, responderPub);
			} else {
				dh(responderKey, initiatorPub);
			}
		}

		private static byte[] take(byte[] message, int at, int length) throws CryptoException {
			if (length < 0 || at + length > message.length) {
				throw new CryptoException("The message is truncated or damaged");
			}
			return Arrays.copyOfRange(message, at, at + length);
		}

		private void advance() {
			index++;
			if (finished()) {
				continuity = hkdf(ss.ck, "SCPT-Link/continuity/v1".getBytes(StandardCharsets.US_ASCII), 1)[0];
				CipherState[] states = ss.split();
				send = initiator ? states[0] : states[1];
				receive = initiator ? states[1] : states[0];
				ss.wipe();
				if (e != null) {
					Arrays.fill(e, (byte) 0);
				}
				if (kemSeed != null) {
					Arrays.fill(kemSeed, (byte) 0);
					Arrays.fill(kemDecapsulationKey, (byte) 0);
				}
			}
		}
	}
}
