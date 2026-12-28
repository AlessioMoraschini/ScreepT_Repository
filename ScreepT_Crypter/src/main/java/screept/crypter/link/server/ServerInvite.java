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

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.KeyAgreement;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.GroupCrypto;

/**
 * An invite left at the server for somebody found by user name, encrypted for the key that owns the name: a one-time P-256 key
 * agrees on a secret with it, the text is sealed with AES-GCM. The server carries it and cannot open it; it does say which key a
 * name belongs to, so the safety number of the chat is still worth comparing.
 */
public final class ServerInvite {

	private static final String LABEL = "SCPT-Link/server-invite/v1";
	/** X.509 encoding of a P-256 public key */
	private static final int KEY_BYTES = 91;

	private ServerInvite() {
	}

	/** @param receiverKey base64 of the X.509 key of the receiver, as the server gives it; it must be the one of {@code receiver} */
	public static String seal(String sender, String receiver, String receiverKey, String invite) throws CryptoException {
		try {
			byte[] theirs = Base64.getDecoder().decode(receiverKey);
			if (!ServerIdentity.handleOf(theirs).equals(receiver)) {
				throw new CryptoException("The server gave a key that does not belong to that user");
			}
			PublicKey their = publicKey(theirs);
			KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
			generator.initialize(new ECGenParameterSpec("secp256r1"));
			KeyPair once = generator.generateKeyPair();
			byte[] mine = once.getPublic().getEncoded();
			byte[] sealed = GroupCrypto.seal(key(sender, receiver, mine, theirs, once.getPrivate(), their), invite.getBytes(StandardCharsets.UTF_8));
			byte[] all = Arrays.copyOf(mine, mine.length + sealed.length);
			System.arraycopy(sealed, 0, all, mine.length, sealed.length);
			return Base64.getEncoder().encodeToString(all);
		} catch (GeneralSecurityException | IllegalArgumentException e) {
			throw new CryptoException("The invite could not be encrypted", e);
		}
	}

	/** @return the text of the invite, or null when it is not for us or is damaged */
	public static String open(ServerIdentity me, String sender, String blob) {
		try {
			byte[] all = Base64.getDecoder().decode(blob);
			if (all.length <= KEY_BYTES) {
				return null;
			}
			byte[] once = Arrays.copyOf(all, KEY_BYTES);
			byte[] key = key(sender, me.handle(), once, Base64.getDecoder().decode(me.publicKey()), me.privateKey(), publicKey(once));
			return new String(GroupCrypto.open(key, Arrays.copyOfRange(all, KEY_BYTES, all.length)), StandardCharsets.UTF_8);
		} catch (CryptoException | GeneralSecurityException | RuntimeException e) {
			return null; // some versions of Java refuse a wrong key with an unchecked exception
		}
	}

	private static PublicKey publicKey(byte[] x509) throws GeneralSecurityException {
		PublicKey key = KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(x509));
		if (x509.length != KEY_BYTES || !(key instanceof ECPublicKey) || ((ECPublicKey) key).getParams().getCurve().getField().getFieldSize() != 256) {
			throw new GeneralSecurityException("Not a P-256 key");
		}
		return key;
	}

	private static byte[] key(String sender, String receiver, byte[] once, byte[] theirs, PrivateKey mine, PublicKey other) throws GeneralSecurityException {
		KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
		agreement.init(mine);
		agreement.doPhase(other, true);
		byte[] secret = agreement.generateSecret();
		byte[] label = (LABEL + "|" + sender + "|" + receiver + "|").getBytes(StandardCharsets.US_ASCII);
		byte[] all = Arrays.copyOf(label, label.length + once.length + theirs.length + secret.length);
		System.arraycopy(once, 0, all, label.length, once.length);
		System.arraycopy(theirs, 0, all, label.length + once.length, theirs.length);
		System.arraycopy(secret, 0, all, label.length + once.length + theirs.length, secret.length);
		return GroupCrypto.sha256(all);
	}
}
