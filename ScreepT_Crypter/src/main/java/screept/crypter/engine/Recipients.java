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
import java.util.Arrays;
import java.util.List;

/**
 * Public key files (like age): a random file key is sealed once per recipient, with a fresh ephemeral key each time.
 * <ul>
 * <li>Classic stanza: {@code ephemeralPublic(32) | ChaCha20-Poly1305(fileKey)(64 + 16)}, and
 * wrapKey = HKDF-SHA256(X25519(ephemeral, recipient), salt = file salt, info = label | ephemeral | recipient).</li>
 * <li>Post-quantum stanza: {@code ephemeralPublic(32) | ML-KEM-768 ciphertext(1088) | ChaCha20-Poly1305(fileKey)(64 + 16)},
 * and wrapKey = HKDF-SHA256(X25519 secret | ML-KEM secret, salt = file salt, info = label | ephemeral | ciphertext |
 * recipient public key, both parts). Both secrets are needed: it is as strong as the stronger of the two.</li>
 * </ul>
 * Stanzas carry no recipient name or id, and they are authenticated twice (their own tag and, as part of the header, by
 * every chunk).
 */
final class Recipients {

	static final int FILE_KEY_BYTES = 64;
	private static final int SEALED_BYTES = FILE_KEY_BYTES + ChaCha20Poly1305Layer.TAG_BYTES;
	static final int STANZA_BYTES = X25519.KEY_BYTES + SEALED_BYTES;
	static final int HYBRID_STANZA_BYTES = X25519.KEY_BYTES + MlKem768.CIPHERTEXT_BYTES + SEALED_BYTES;
	/** A post-quantum public key: the X25519 key followed by the ML-KEM-768 key. */
	static final int HYBRID_PUBLIC_BYTES = X25519.KEY_BYTES + MlKem768.PUBLIC_KEY_BYTES;
	/** A post-quantum private key: the X25519 key followed by the ML-KEM-768 seed. */
	static final int HYBRID_PRIVATE_BYTES = X25519.KEY_BYTES + MlKem768.SEED_BYTES;
	private static final byte[] LABEL = "SCP2/x25519/v1".getBytes(StandardCharsets.US_ASCII);
	private static final byte[] HYBRID_LABEL = "SCP2/x25519+mlkem768/v1".getBytes(StandardCharsets.US_ASCII);
	private static final byte[] AAD = "SCP2 sealed file key".getBytes(StandardCharsets.US_ASCII);
	private static final byte[] ZERO_NONCE = new byte[12];

	private Recipients() {
	}

	static int stanzaBytes(KdfAlgorithm kdf) {
		return kdf == KdfAlgorithm.X25519_MLKEM768 ? HYBRID_STANZA_BYTES : STANZA_BYTES;
	}

	/** Post-quantum only if every recipient can open it that way; one classic key makes the whole file classic. */
	static KdfAlgorithm kdfFor(List<byte[]> recipients) {
		for (byte[] k : recipients) {
			if (k == null || k.length != HYBRID_PUBLIC_BYTES) {
				return KdfAlgorithm.X25519;
			}
		}
		return KdfAlgorithm.X25519_MLKEM768;
	}

	static byte[] seal(byte[] fileKey, byte[] recipientPublic, byte[] salt, KdfAlgorithm kdf) throws CryptoException {
		boolean hybrid = kdf == KdfAlgorithm.X25519_MLKEM768;
		if (recipientPublic == null || recipientPublic.length != HYBRID_PUBLIC_BYTES && (hybrid || recipientPublic.length != X25519.KEY_BYTES)) {
			throw new CryptoException("Invalid public key");
		}
		byte[] xPub = Arrays.copyOf(recipientPublic, X25519.KEY_BYTES);
		byte[] eph = X25519.newPrivateKey();
		byte[] ephPub = X25519.publicKey(eph);
		byte[] shared = X25519.scalarMult(eph, xPub);
		Arrays.fill(eph, (byte) 0);
		byte[] wrapKey = null;
		try {
			if (X25519.isZero(shared)) {
				throw new CryptoException("Invalid public key");
			}
			byte[] kemCiphertext = new byte[0];
			if (hybrid) {
				MlKem768.Encapsulation kem = MlKem768.encapsulate(Arrays.copyOfRange(recipientPublic, X25519.KEY_BYTES, recipientPublic.length));
				kemCiphertext = kem.ciphertext;
				wrapKey = hybridWrapKey(shared, kem.secret, salt, ephPub, kemCiphertext, recipientPublic);
				Arrays.fill(kem.secret, (byte) 0);
			} else {
				wrapKey = wrapKey(shared, salt, ephPub, xPub);
			}
			byte[] sealed = CipherAlgorithm.CHACHA20_POLY1305.encrypt(wrapKey, ZERO_NONCE, AAD, fileKey);
			return concat(ephPub, kemCiphertext, sealed);
		} finally {
			Arrays.fill(shared, (byte) 0);
			if (wrapKey != null) {
				Arrays.fill(wrapKey, (byte) 0);
			}
		}
	}

	/** The file key, from the first stanza sealed for this private key. */
	static byte[] open(byte[][] stanzas, byte[] privateKey, byte[] salt, KdfAlgorithm kdf) throws CryptoException {
		boolean hybrid = kdf == KdfAlgorithm.X25519_MLKEM768;
		if (hybrid && privateKey.length != HYBRID_PRIVATE_BYTES) {
			throw new CryptoException("This file was encrypted for a post-quantum key, and your private key is a classic one");
		}
		byte[] xPrivate = Arrays.copyOf(privateKey, X25519.KEY_BYTES);
		byte[] myPub = X25519.publicKey(xPrivate);
		byte[] dk = null, myFullPub = null;
		try {
			if (hybrid) {
				byte[] seed = Arrays.copyOfRange(privateKey, X25519.KEY_BYTES, privateKey.length);
				dk = MlKem768.decapsulationKey(seed);
				myFullPub = concat(myPub, MlKem768.publicKey(seed));
				Arrays.fill(seed, (byte) 0);
			}
			int sealedAt = X25519.KEY_BYTES + (hybrid ? MlKem768.CIPHERTEXT_BYTES : 0);
			for (byte[] s : stanzas) {
				byte[] ephPub = Arrays.copyOf(s, X25519.KEY_BYTES);
				byte[] shared = X25519.scalarMult(xPrivate, ephPub);
				byte[] wrapKey = null;
				try {
					if (X25519.isZero(shared)) {
						continue;
					}
					if (hybrid) {
						byte[] kemCiphertext = Arrays.copyOfRange(s, X25519.KEY_BYTES, sealedAt);
						byte[] kemSecret = MlKem768.decapsulate(dk, kemCiphertext);
						wrapKey = hybridWrapKey(shared, kemSecret, salt, ephPub, kemCiphertext, myFullPub);
						Arrays.fill(kemSecret, (byte) 0);
					} else {
						wrapKey = wrapKey(shared, salt, ephPub, myPub);
					}
					return CipherAlgorithm.CHACHA20_POLY1305.decrypt(wrapKey, ZERO_NONCE, AAD, Arrays.copyOfRange(s, sealedAt, s.length));
				} catch (CryptoException notForMe) {
					// another recipient's stanza (or a damaged one): try the next
				} finally {
					Arrays.fill(shared, (byte) 0);
					if (wrapKey != null) {
						Arrays.fill(wrapKey, (byte) 0);
					}
				}
			}
			throw new CryptoException("This file was not encrypted for your key (or it is damaged)");
		} finally {
			Arrays.fill(xPrivate, (byte) 0);
			if (dk != null) {
				Arrays.fill(dk, (byte) 0);
			}
		}
	}

	private static byte[] wrapKey(byte[] shared, byte[] salt, byte[] ephPub, byte[] recipientPub) {
		return Pbkdf2.hkdfSha256(shared, salt, concat(LABEL, ephPub, recipientPub), 32);
	}

	private static byte[] hybridWrapKey(byte[] shared, byte[] kemSecret, byte[] salt, byte[] ephPub, byte[] kemCiphertext, byte[] recipientPub) {
		byte[] both = concat(shared, kemSecret);
		try {
			return Pbkdf2.hkdfSha256(both, salt, concat(HYBRID_LABEL, ephPub, kemCiphertext, recipientPub), 32);
		} finally {
			Arrays.fill(both, (byte) 0);
		}
	}

	static byte[] concat(byte[]... parts) {
		int length = 0;
		for (byte[] p : parts) {
			length += p.length;
		}
		byte[] out = new byte[length];
		int at = 0;
		for (byte[] p : parts) {
			System.arraycopy(p, 0, out, at, p.length);
			at += p.length;
		}
		return out;
	}
}
