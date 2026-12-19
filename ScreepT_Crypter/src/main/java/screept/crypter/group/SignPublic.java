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
package screept.crypter.group;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;

import screept.crypter.engine.GroupCrypto;
import screept.crypter.engine.MlDsa65;

/**
 * The public side of a member's signature: an ECDSA P-256 key and an ML-DSA-65 key, hashed together into the member id. A
 * signature is valid only if both parts are: the classical one still counts today, the post-quantum one holds if ECDSA is broken
 * one day (and ECDSA holds if ML-DSA, much younger, turns out to have a flaw).
 */
final class SignPublic {

	/** Binds ML-DSA signatures to this use */
	static final byte[] CONTEXT = "SCPT-Group/sig/v1".getBytes(StandardCharsets.US_ASCII);

	final byte[] encoded;
	final byte[] id;
	private final PublicKey ec;
	private final byte[] pq;

	private SignPublic(byte[] encoded, PublicKey ec, byte[] pq) {
		this.encoded = encoded;
		this.id = GroupCrypto.sha256(encoded);
		this.ec = ec;
		this.pq = pq;
	}

	/** Layout: u16 length of the ECDSA key (X.509), that key, the ML-DSA-65 key */
	static SignPublic of(byte[] ecEncoded, byte[] pq) throws GeneralSecurityException {
		byte[] out = new byte[2 + ecEncoded.length + pq.length];
		out[0] = (byte) (ecEncoded.length >>> 8);
		out[1] = (byte) ecEncoded.length;
		System.arraycopy(ecEncoded, 0, out, 2, ecEncoded.length);
		System.arraycopy(pq, 0, out, 2 + ecEncoded.length, pq.length);
		return parse(out);
	}

	static SignPublic parse(byte[] encoded) throws GeneralSecurityException {
		try {
			DataInputStream in = new DataInputStream(new ByteArrayInputStream(encoded));
			byte[] ecBytes = new byte[in.readUnsignedShort()];
			in.readFully(ecBytes);
			byte[] pq = new byte[MlDsa65.PUBLIC_KEY_BYTES];
			in.readFully(pq);
			if (in.available() != 0) {
				throw new GeneralSecurityException("Trailing bytes");
			}
			return new SignPublic(encoded.clone(), KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(ecBytes)), pq);
		} catch (IOException e) {
			throw new GeneralSecurityException("Bad signing key", e);
		}
	}

	/** Signature layout: u16 length of the ECDSA signature, it, the ML-DSA-65 signature */
	boolean verify(byte[] data, byte[] signature) {
		try {
			DataInputStream in = new DataInputStream(new ByteArrayInputStream(signature));
			byte[] ecSig = new byte[in.readUnsignedShort()];
			in.readFully(ecSig);
			byte[] pqSig = new byte[MlDsa65.SIGNATURE_BYTES];
			in.readFully(pqSig);
			if (in.available() != 0) {
				return false;
			}
			Signature check = Signature.getInstance("SHA256withECDSA");
			check.initVerify(ec);
			check.update(data);
			return check.verify(ecSig) && MlDsa65.verify(pq, data, CONTEXT, pqSig);
		} catch (IOException | GeneralSecurityException | RuntimeException e) {
			return false;
		}
	}
}
