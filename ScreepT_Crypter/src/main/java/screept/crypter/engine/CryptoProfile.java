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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * What a file is protected with: how the password becomes a key (KDF) and which ciphers are stacked,
 * in order (first = innermost, applied first when encrypting). Stored in clear in the file header
 * (and authenticated by every chunk), so decryption recognises it automatically.
 * Never contains passwords or keys.
 */
public final class CryptoProfile {

	public static final int MAX_LAYERS = 6;
	public static final int DEFAULT_CHUNK_LOG2 = 20; // 1 MiB

	public final KdfAlgorithm kdf;
	public final int kdfCost;
	public final int chunkLog2;
	private final List<CipherLayer> layers;

	public CryptoProfile(KdfAlgorithm kdf, int kdfCost, List<CipherLayer> layers) {
		this(kdf, kdfCost, DEFAULT_CHUNK_LOG2, layers);
	}

	CryptoProfile(KdfAlgorithm kdf, int kdfCost, int chunkLog2, List<CipherLayer> layers) {
		if (layers.isEmpty() || layers.size() > MAX_LAYERS) {
			throw new IllegalArgumentException("1 to " + MAX_LAYERS + " cipher layers are supported");
		}
		boolean authenticated = false;
		for (CipherLayer l : layers) {
			authenticated |= l.authenticated();
		}
		if (!authenticated) {
			throw new IllegalArgumentException("At least one authenticated layer (AES-GCM) is required");
		}
		if (!kdf.isCostAcceptable(kdfCost)) {
			throw new IllegalArgumentException("Cost out of range for " + kdf.label);
		}
		this.kdf = kdf;
		this.kdfCost = kdfCost;
		this.chunkLog2 = chunkLog2;
		this.layers = Collections.unmodifiableList(new ArrayList<CipherLayer>(layers));
	}

	public List<CipherLayer> getLayers() {
		return layers;
	}

	/** Builds a profile from any combination of layers, applied in the given order. */
	public static CryptoProfile of(KdfAlgorithm kdf, int kdfCost, CipherLayer... layers) {
		return new CryptoProfile(kdf, kdfCost, Arrays.asList(layers));
	}

	/** Bytes added to every chunk by all the layers together. */
	public int overheadPerChunk() {
		int o = 0;
		for (CipherLayer l : layers) {
			o += l.overhead();
		}
		return o;
	}

	public boolean needsKeyImage() {
		for (CipherLayer l : layers) {
			if (l.needsKeyImage()) {
				return true;
			}
		}
		return false;
	}

	public int chunkSize() {
		return 1 << chunkLog2;
	}

	/** Ultra: Argon2id with 256 MiB. */
	static final int ARGON2ID_ULTRA_COST = Argon2.cost(18, 3, 4);

	/** Recommended: AES-256-GCM, Argon2id 64 MiB (faster to open and much harder to attack than PBKDF2). */
	public static CryptoProfile standard() {
		return new CryptoProfile(KdfAlgorithm.ARGON2ID, KdfAlgorithm.ARGON2ID.defaultCost,
				Arrays.asList(CipherAlgorithm.AES_256_GCM));
	}

	/** AES-256-GCM plus StegaCREEPT: password and secret key image are both needed. */
	public static CryptoProfile withKeyImage() {
		return new CryptoProfile(KdfAlgorithm.ARGON2ID, KdfAlgorithm.ARGON2ID.defaultCost,
				Arrays.asList(CipherAlgorithm.AES_256_GCM, CipherAlgorithm.STEGA_CREEPT));
	}

	/** The same protection with a key image as second factor: unchanged if it already asks for one. */
	public CryptoProfile withKeyImageLayer() {
		if (needsKeyImage()) {
			return this;
		}
		java.util.List<CipherLayer> more = new java.util.ArrayList<CipherLayer>(getLayers());
		more.add(CipherAlgorithm.STEGA_CREEPT);
		return new CryptoProfile(kdf, kdfCost, chunkLog2, more);
	}

	/** AES-128-GCM only (smaller and faster, still strong). */
	public static CryptoProfile aes128() {
		return new CryptoProfile(KdfAlgorithm.ARGON2ID, KdfAlgorithm.ARGON2ID.defaultCost,
				Arrays.asList(CipherAlgorithm.AES_128_GCM));
	}

	/** Memory-hard KDF and two independent AES layers (128 then 256), each with its own derived key. */
	public static CryptoProfile maximum() {
		return new CryptoProfile(KdfAlgorithm.SCRYPT, KdfAlgorithm.SCRYPT.defaultCost,
				Arrays.asList(CipherAlgorithm.AES_128_GCM, CipherAlgorithm.AES_256_GCM));
	}

	/**
	 * Ultra: Argon2id (256 MiB, memory-hard) and two authenticated ciphers of different families, each with its own key:
	 * AES-256-GCM inside, ChaCha20-Poly1305 outside. Guessing a password costs much more and a break of one cipher is not enough.
	 */
	public static CryptoProfile ultra() {
		return new CryptoProfile(KdfAlgorithm.ARGON2ID, ARGON2ID_ULTRA_COST,
				Arrays.asList(CipherAlgorithm.AES_256_GCM, CipherAlgorithm.CHACHA20_POLY1305));
	}

	/**
	 * Public keys: no password, the file key is sealed for each recipient with X25519 (like age); data protected by
	 * AES-256-GCM and ChaCha20-Poly1305. Each recipient opens it with the private key (kept in a password file).
	 */
	public static CryptoProfile forRecipients() {
		return new CryptoProfile(KdfAlgorithm.X25519, 1, Arrays.asList(CipherAlgorithm.AES_256_GCM, CipherAlgorithm.CHACHA20_POLY1305));
	}

	public String describe() {
		StringBuilder sb = new StringBuilder();
		for (CipherLayer c : layers) {
			sb.append(sb.length() == 0 ? "" : " + ").append(c.label());
		}
		return sb.append(" / ").append(kdf.label).toString();
	}

	@Override
	public String toString() {
		return describe();
	}
}
