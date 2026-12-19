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
import java.util.Arrays;

/**
 * The few primitives group chats need on top of the link engine: a sealed box (to give a key to one member only) and the
 * symmetric seal of a message. Public face of package-private parts of the engine; no new algorithm is added: X25519, HKDF,
 * ChaCha20-Poly1305, SHA-256, as in the rest of SCPT-Link.
 */
public final class GroupCrypto {

	private static final byte[] BOX_LABEL = "SCPT-Group/box/v1".getBytes(StandardCharsets.US_ASCII);

	private GroupCrypto() {
	}

	public static byte[] newBoxPrivate() {
		return X25519.newPrivateKey();
	}

	public static byte[] boxPublic(byte[] privateKey) {
		return X25519.publicKey(privateKey);
	}

	public static byte[] sha256(byte[] data) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(data);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Encrypts and authenticates with a 32-byte key and a random nonce (the nonce travels in the result) */
	public static byte[] seal(byte[] key, byte[] plain) throws CryptoException {
		return SecureLink.sealLocal(key, plain);
	}

	public static byte[] open(byte[] key, byte[] sealed) throws CryptoException {
		return SecureLink.openLocal(key, sealed);
	}

	/** Only the owner of the private key of {@code recipientPublic} can open the result (ephemeral X25519, HKDF, ChaCha20-Poly1305) */
	public static byte[] sealTo(byte[] recipientPublic, byte[] plain) throws CryptoException {
		byte[] ephemeral = X25519.newPrivateKey();
		byte[] ephemeralPublic = X25519.publicKey(ephemeral);
		byte[] shared = X25519.scalarMult(ephemeral, recipientPublic);
		if (X25519.isZero(shared)) {
			throw new CryptoException("Not a valid public key");
		}
		byte[] key = boxKey(shared, ephemeralPublic, recipientPublic);
		return Recipients.concat(ephemeralPublic, SecureLink.sealLocal(key, plain));
	}

	public static byte[] openFrom(byte[] privateKey, byte[] sealed) throws CryptoException {
		if (sealed == null || sealed.length < 32) {
			throw new CryptoException("Too short");
		}
		byte[] ephemeralPublic = Arrays.copyOf(sealed, 32);
		byte[] shared = X25519.scalarMult(privateKey, ephemeralPublic);
		if (X25519.isZero(shared)) {
			throw new CryptoException("Not a valid public key");
		}
		byte[] key = boxKey(shared, ephemeralPublic, X25519.publicKey(privateKey));
		return SecureLink.openLocal(key, Arrays.copyOfRange(sealed, 32, sealed.length));
	}

	private static byte[] boxKey(byte[] shared, byte[] ephemeralPublic, byte[] recipientPublic) {
		return Noise.hkdf(Recipients.concat(Recipients.concat(shared, ephemeralPublic), recipientPublic), BOX_LABEL, 1)[0];
	}
}
