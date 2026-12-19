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
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;

import screept.crypter.engine.GroupCrypto;
import screept.crypter.engine.MlDsa65;

/**
 * The keys one participant has in one group: two signing keys, ECDSA P-256 and ML-DSA-65 (post-quantum), used together, because
 * events are forwarded by others and need a signature a third party can check (the Noise keys of the link only authenticate a
 * direct connection); and an X25519 key that keys are sealed to. All made for the group.
 */
public final class GroupKeys {

	private final KeyPair ecPair;
	private final byte[] pqSecret;
	private final SignPublic signPublic;
	private final byte[] boxPrivate;
	private final byte[] boxPublic;

	private GroupKeys(KeyPair ecPair, byte[] pqPublic, byte[] pqSecret, byte[] boxPrivate) throws GeneralSecurityException {
		this.ecPair = ecPair;
		this.pqSecret = pqSecret;
		this.signPublic = SignPublic.of(ecPair.getPublic().getEncoded(), pqPublic);
		this.boxPrivate = boxPrivate;
		this.boxPublic = GroupCrypto.boxPublic(boxPrivate);
	}

	public static GroupKeys generate() {
		try {
			KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
			generator.initialize(new ECGenParameterSpec("secp256r1"));
			byte[][] pq = MlDsa65.generate();
			return new GroupKeys(generator.generateKeyPair(), pq[0], pq[1], GroupCrypto.newBoxPrivate());
		} catch (GeneralSecurityException e) {
			throw new IllegalStateException("No ECDSA P-256 in this Java", e);
		}
	}

	public byte[] memberId() {
		return signPublic.id.clone();
	}

	/** Both public signing keys, as {@link SignPublic} reads them */
	public byte[] signPublic() {
		return signPublic.encoded.clone();
	}

	public byte[] boxPublic() {
		return boxPublic.clone();
	}

	byte[] boxPrivate() {
		return boxPrivate;
	}

	/** Signs with both keys */
	byte[] sign(byte[] data) throws IOException {
		try {
			Signature signer = Signature.getInstance("SHA256withECDSA");
			signer.initSign(ecPair.getPrivate());
			signer.update(data);
			byte[] ecSig = signer.sign();
			byte[] pqSig = MlDsa65.sign(pqSecret, data, SignPublic.CONTEXT);
			byte[] out = new byte[2 + ecSig.length + pqSig.length];
			out[0] = (byte) (ecSig.length >>> 8);
			out[1] = (byte) ecSig.length;
			System.arraycopy(ecSig, 0, out, 2, ecSig.length);
			System.arraycopy(pqSig, 0, out, 2 + ecSig.length, pqSig.length);
			return out;
		} catch (GeneralSecurityException e) {
			throw new IOException("Cannot sign", e);
		}
	}

	/** For the sealed state of the participant: the caller encrypts it */
	byte[] toBytes() throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		DataOutputStream data = new DataOutputStream(out);
		byte[] priv = ecPair.getPrivate().getEncoded();
		data.writeShort(priv.length);
		data.write(priv);
		data.writeShort(signPublic.encoded.length);
		data.write(signPublic.encoded);
		data.writeShort(pqSecret.length);
		data.write(pqSecret);
		data.write(boxPrivate);
		return out.toByteArray();
	}

	static GroupKeys fromBytes(byte[] bytes) throws IOException {
		try {
			DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
			byte[] priv = new byte[in.readUnsignedShort()];
			in.readFully(priv);
			byte[] pub = new byte[in.readUnsignedShort()];
			in.readFully(pub);
			byte[] pqSecret = new byte[in.readUnsignedShort()];
			in.readFully(pqSecret);
			byte[] box = new byte[32];
			in.readFully(box);
			SignPublic parsed = SignPublic.parse(pub);
			int ecLength = ((pub[0] & 0xff) << 8) | (pub[1] & 0xff);
			byte[] ecPublic = java.util.Arrays.copyOfRange(pub, 2, 2 + ecLength);
			byte[] pqPublic = java.util.Arrays.copyOfRange(pub, 2 + ecLength, pub.length);
			KeyFactory factory = KeyFactory.getInstance("EC");
			GroupKeys keys = new GroupKeys(new KeyPair(factory.generatePublic(new X509EncodedKeySpec(ecPublic)),
					factory.generatePrivate(new PKCS8EncodedKeySpec(priv))), pqPublic, pqSecret, box);
			if (!java.util.Arrays.equals(keys.signPublic.id, parsed.id)) {
				throw new IOException("Bad keys");
			}
			return keys;
		} catch (GeneralSecurityException e) {
			throw new IOException("Bad keys", e);
		}
	}
}
