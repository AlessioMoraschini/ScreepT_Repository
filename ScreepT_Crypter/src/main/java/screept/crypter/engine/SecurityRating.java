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
import java.util.Collections;
import java.util.List;

/**
 * A 1 to 10 rating of how well a configuration protects a file, for the person who has to choose. It is a comparison between the
 * ScreepT options, not a measure of resistance to a real attack, and it never includes the password: a weak password limits any
 * rating ({@link #capForPasswordBits}). Points: the strongest cipher (AES-128 = 3, AES-256 = 4), a second cipher family
 * (ChaCha20) +2, every further AES layer +1, a secret key image +2, the password hashing (PBKDF2 = 1, scrypt or Argon2id 64 MiB = 2,
 * 256 MiB or more = 3), hiding the data in a picture +1 (it hides that something is encrypted; it adds no cryptographic strength).
 * The sum is cut at 10. Old Legacy modes have no tampering detection and are rated 1 to 3.
 */
public final class SecurityRating {

	public static final int MAX = 10;

	/** What gave points: the interface translates these, the numbers stay here. */
	public enum Factor {
		CIPHER, SECOND_FAMILY, EXTRA_LAYER, KEY_IMAGE, PASSWORD_HASHING, PICTURE, LEGACY
	}

	/** One line of the account: what, how many points, and the name of the algorithm involved. */
	public static final class Item {
		public final Factor factor;
		public final int points;
		public final String detail;

		Item(Factor factor, int points, String detail) {
			this.factor = factor;
			this.points = points;
			this.detail = detail;
		}
	}

	/** 1 to 10 */
	public final int score;
	/** The sum before the cut at 10 */
	public final int raw;
	public final List<Item> items;

	private SecurityRating(List<Item> items) {
		int sum = 0;
		for (Item i : items) {
			sum += i.points;
		}
		this.items = Collections.unmodifiableList(items);
		this.raw = sum;
		this.score = Math.max(1, Math.min(MAX, sum));
	}

	/** An engine profile ("Secure" modes and Custom), with or without the encrypted data hidden in a picture. */
	public static SecurityRating of(CryptoProfile profile, boolean hiddenInPicture) {
		List<Item> items = new ArrayList<Item>();
		boolean aes256 = false, aes128 = false, chacha = false, keyImage = false;
		int aesLayers = 0;
		for (CipherLayer l : profile.getLayers()) {
			if (l == CipherAlgorithm.AES_256_GCM) {
				aes256 = true;
				aesLayers++;
			} else if (l == CipherAlgorithm.AES_128_GCM) {
				aes128 = true;
				aesLayers++;
			} else if (l == CipherAlgorithm.CHACHA20_POLY1305) {
				chacha = true;
			} else if (l.needsKeyImage()) {
				keyImage = true;
				aes256 = true; // StegaCREEPT is AES-256-GCM keyed also by the image
			}
		}
		items.add(aes256 ? new Item(Factor.CIPHER, 4, "AES-256") : aes128 ? new Item(Factor.CIPHER, 3, "AES-128") : new Item(Factor.CIPHER, 3, "ChaCha20"));
		if (chacha && (aes256 || aes128)) {
			items.add(new Item(Factor.SECOND_FAMILY, 2, "ChaCha20-Poly1305"));
		}
		if (aesLayers > 1) {
			items.add(new Item(Factor.EXTRA_LAYER, aesLayers - 1, "AES x" + aesLayers));
		}
		if (keyImage) {
			items.add(new Item(Factor.KEY_IMAGE, 2, "StegaCREEPT"));
		}
		items.add(hashing(profile));
		if (hiddenInPicture) {
			items.add(new Item(Factor.PICTURE, 1, ""));
		}
		return new SecurityRating(items);
	}

	/** The Legacy modes: AES-128 CBC and/or key image PNG, no tampering detection. */
	public static SecurityRating legacy(boolean aes, boolean keyImage) {
		List<Item> items = new ArrayList<Item>();
		items.add(new Item(Factor.LEGACY, aes && keyImage ? 3 : aes ? 2 : 1, aes ? (keyImage ? "AES-128 CBC + key image" : "AES-128 CBC") : "key image"));
		return new SecurityRating(items);
	}

	private static Item hashing(CryptoProfile p) {
		switch (p.kdf) {
		case ARGON2ID:
			int mib = (1 << Argon2.memoryLog2(p.kdfCost)) / 1024;
			return new Item(Factor.PASSWORD_HASHING, mib >= 256 ? 3 : mib >= 64 ? 2 : 1, "Argon2id " + mib + " MiB");
		case SCRYPT:
			return new Item(Factor.PASSWORD_HASHING, p.kdfCost >= 20 ? 3 : p.kdfCost >= 17 ? 2 : 1, "scrypt");
		case X25519:
			return new Item(Factor.PASSWORD_HASHING, 2, "X25519");
		case X25519_MLKEM768:
			return new Item(Factor.PASSWORD_HASHING, 3, "X25519 + ML-KEM-768");
		default:
			return new Item(Factor.PASSWORD_HASHING, 1, "PBKDF2");
		}
	}

	/** The highest rating a password allows: below 40 estimated bits 3, below 60 bits 5, below 80 bits 7, otherwise no limit. */
	public static int capForPasswordBits(int bits) {
		return bits < 40 ? 3 : bits < 60 ? 5 : bits < 80 ? 7 : MAX;
	}

	/** The rating with the limit of the password (passwordBits < 0: no password involved, no limit) */
	public int limitedBy(int passwordBits) {
		return passwordBits < 0 ? score : Math.min(score, capForPasswordBits(passwordBits));
	}
}
