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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * Who this installation is for a SCPT Link Server: an ECDSA P-256 key made for this purpose (not the chat identity: the
 * Noise keys cannot sign). The {@link #handle()} is derived from the public key, so nobody can use it without the key.
 * Kept in the sealed chat state.
 */
public final class ServerIdentity {

	private final KeyPair pair;
	private final String handle;
	private long lastStamp;

	private ServerIdentity(KeyPair pair) {
		this.pair = pair;
		this.handle = handleOf(pair.getPublic().getEncoded());
	}

	public static ServerIdentity generate() {
		try {
			KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
			generator.initialize(new ECGenParameterSpec("secp256r1"));
			return new ServerIdentity(generator.generateKeyPair());
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("No ECDSA P-256 in this Java", e);
		}
	}

	/** First 128 bits of the SHA-256 of the X.509 public key, in hex (the server derives the same) */
	static String handleOf(byte[] publicKeyX509) {
		try {
			byte[] hash = MessageDigest.getInstance("SHA-256").digest(publicKeyX509);
			StringBuilder b = new StringBuilder(32);
			for (int i = 0; i < 16; i++) {
				b.append(String.format("%02x", hash[i] & 0xff));
			}
			return b.toString();
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Milliseconds for a signed request: always greater than the last one given (the server refuses to go back in time) */
	public synchronized long nextStamp(long now) {
		// far ahead = given before the clock, or what we know of it, was corrected: the server did not take it
		lastStamp = lastStamp - now > 60000 ? now : Math.max(now, lastStamp + 1);
		return lastStamp;
	}

	public String handle() {
		return handle;
	}

	PrivateKey privateKey() {
		return pair.getPrivate();
	}

	/** The public key as the server wants it: base64 of the X.509 SubjectPublicKeyInfo */
	public String publicKey() {
		return Base64.getEncoder().encodeToString(pair.getPublic().getEncoded());
	}

	/** ECDSA with SHA-256 of the UTF-8 text, DER, base64 */
	public String sign(String text) {
		try {
			Signature signer = Signature.getInstance("SHA256withECDSA");
			signer.initSign(pair.getPrivate());
			signer.update(text.getBytes(StandardCharsets.UTF_8));
			return Base64.getEncoder().encodeToString(signer.sign());
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("Cannot sign", e);
		}
	}

	/** For the sealed state: the caller encrypts it */
	public byte[] toBytes() {
		try {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			DataOutputStream data = new DataOutputStream(out);
			byte[] priv = pair.getPrivate().getEncoded();
			byte[] pub = pair.getPublic().getEncoded();
			data.writeShort(priv.length);
			data.write(priv);
			data.writeShort(pub.length);
			data.write(pub);
			return out.toByteArray();
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	public static ServerIdentity fromBytes(byte[] bytes) throws IOException {
		try {
			DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
			byte[] priv = new byte[in.readUnsignedShort()];
			in.readFully(priv);
			byte[] pub = new byte[in.readUnsignedShort()];
			in.readFully(pub);
			KeyFactory factory = KeyFactory.getInstance("EC");
			return new ServerIdentity(new KeyPair(factory.generatePublic(new X509EncodedKeySpec(pub)),
					factory.generatePrivate(new PKCS8EncodedKeySpec(priv))));
		} catch (GeneralSecurityException e) {
			throw new IOException("Bad server key", e);
		}
	}
}
