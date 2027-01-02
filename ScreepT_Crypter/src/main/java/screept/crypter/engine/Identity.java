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

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Base64;
import java.util.EnumSet;
import java.util.Set;

/**
 * A key pair for public key files: X25519 plus ML-KEM-768 (post-quantum, {@code scpt2...}), or X25519 alone for keys made
 * by older versions ({@code scpt1...}). The public key is shared as text, with a checksum that catches typos; the private
 * key lives in a file encrypted with the password (SCP2, Argon2id), never in clear.
 */
public final class Identity {

	private static final String PUBLIC_PREFIX = "scpt1";
	private static final String HYBRID_PREFIX = "scpt2";
	private static final String FILE_HEADER = "SCREEPT-IDENTITY-1\n";
	private static final String HYBRID_FILE_HEADER = "SCREEPT-IDENTITY-2\n";

	private final byte[] privateKey;
	private final byte[] publicKey;

	Identity(byte[] privateKey) {
		this.privateKey = privateKey;
		if (privateKey.length == Recipients.HYBRID_PRIVATE_BYTES) {
			byte[] x = Arrays.copyOf(privateKey, X25519.KEY_BYTES);
			byte[] seed = Arrays.copyOfRange(privateKey, X25519.KEY_BYTES, privateKey.length);
			this.publicKey = Recipients.concat(X25519.publicKey(x), MlKem768.publicKey(seed));
			Arrays.fill(x, (byte) 0);
			Arrays.fill(seed, (byte) 0);
		} else {
			this.publicKey = X25519.publicKey(privateKey);
		}
	}

	public static Identity generate() {
		return withMlKem(X25519.newPrivateKey());
	}

	/** An X25519-only key pair, as made by older versions. */
	static Identity generateClassic() {
		return new Identity(X25519.newPrivateKey());
	}

	/**
	 * The same key pair with a post-quantum half added: it still opens everything sealed for this one. The new half is
	 * random, never derived from the X25519 key (whoever breaks that one would get both). This identity is not changed.
	 */
	public Identity upgraded() {
		if (isPostQuantum()) {
			return new Identity(privateKey.clone());
		}
		return withMlKem(privateKey.clone());
	}

	private static Identity withMlKem(byte[] x25519Private) {
		byte[] seed = MlKem768.newSeed();
		Identity id = new Identity(Recipients.concat(x25519Private, seed));
		Arrays.fill(x25519Private, (byte) 0);
		Arrays.fill(seed, (byte) 0);
		return id;
	}

	public boolean isPostQuantum() {
		return privateKey.length == Recipients.HYBRID_PRIVATE_BYTES;
	}

	public static boolean isPostQuantum(byte[] publicKey) {
		return publicKey != null && publicKey.length == Recipients.HYBRID_PUBLIC_BYTES;
	}

	byte[] privateKey() {
		return privateKey;
	}

	public byte[] publicKey() {
		return publicKey.clone();
	}

	public String publicKeyText() {
		return formatPublicKey(publicKey);
	}

	public static String formatPublicKey(byte[] pub) {
		String prefix = isPostQuantum(pub) ? HYBRID_PREFIX : PUBLIC_PREFIX;
		byte[] full = Recipients.concat(pub, checksum(prefix, pub));
		return prefix + Base64.getUrlEncoder().withoutPadding().encodeToString(full);
	}

	/** Accepts a key copied with spaces or line breaks; refuses anything mistyped or truncated. */
	public static byte[] parsePublicKey(String text) throws CryptoException {
		String t = text == null ? "" : text.replaceAll("\\s", "");
		boolean hybrid = t.startsWith(HYBRID_PREFIX);
		if (!hybrid && !t.startsWith(PUBLIC_PREFIX)) {
			throw new CryptoException("Not a ScreepT public key (it starts with " + HYBRID_PREFIX + " or " + PUBLIC_PREFIX + ")");
		}
		String prefix = hybrid ? HYBRID_PREFIX : PUBLIC_PREFIX;
		int length = hybrid ? Recipients.HYBRID_PUBLIC_BYTES : X25519.KEY_BYTES;
		byte[] full;
		try {
			full = Base64.getUrlDecoder().decode(t.substring(prefix.length()));
		} catch (IllegalArgumentException e) {
			throw new CryptoException("The public key is damaged");
		}
		if (full.length != length + 4) {
			throw new CryptoException("The public key is incomplete");
		}
		byte[] pub = Arrays.copyOf(full, length);
		if (!MessageDigest.isEqual(checksum(prefix, pub), Arrays.copyOfRange(full, length, length + 4))) {
			throw new CryptoException("The public key has a typo (checksum does not match)");
		}
		if (hybrid && !MlKem768.isValidPublicKey(Arrays.copyOfRange(pub, X25519.KEY_BYTES, length))) {
			throw new CryptoException("The public key is damaged");
		}
		return pub;
	}

	private static byte[] checksum(String prefix, byte[] pub) {
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			md.update(prefix.getBytes(StandardCharsets.US_ASCII));
			return Arrays.copyOf(md.digest(pub), 4);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Writes the private key encrypted with the password (Argon2id + AES-256-GCM); replaces the file only when complete. */
	public void save(File file, char[] password) throws CryptoException, IOException {
		byte[] head = (isPostQuantum() ? HYBRID_FILE_HEADER : FILE_HEADER).getBytes(StandardCharsets.US_ASCII);
		byte[] plain = Recipients.concat(head, privateKey);
		try {
			byte[] enc = CryptoEngine.encrypt(plain, CryptoKey.of(password), CryptoProfile.standard());
			File dir = file.getAbsoluteFile().getParentFile();
			if (!dir.isDirectory() && !dir.mkdirs()) {
				throw new IOException("Cannot create " + dir);
			}
			File tmp = new File(dir, file.getName() + ".tmp");
			try {
				try (java.io.FileOutputStream out = new java.io.FileOutputStream(tmp)) {
					out.write(enc);
					try {
						out.getFD().sync(); // on the disk before the old file goes: a power cut must not leave an empty key
					} catch (java.io.SyncFailedException e) {
						// some network disks refuse: it is not a reason not to save
					}
				}
				Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
			} finally {
				Files.deleteIfExists(tmp.toPath()); // still there only when something failed
			}
		} finally {
			Arrays.fill(plain, (byte) 0);
		}
	}

	/** What the password of a new key must have. The ones chosen before this rule go on opening their key. */
	public enum PasswordNeed {
		LENGTH, UPPER, LOWER, DIGIT, SYMBOL
	}

	public static final int MIN_PASSWORD = 16;

	/** What is still missing in the password of a new key; empty when it can be used. */
	public static Set<PasswordNeed> missing(char[] password) {
		Set<PasswordNeed> missing = EnumSet.allOf(PasswordNeed.class);
		if (password.length >= MIN_PASSWORD) {
			missing.remove(PasswordNeed.LENGTH);
		}
		for (char c : password) {
			if (Character.isUpperCase(c)) {
				missing.remove(PasswordNeed.UPPER);
			} else if (Character.isLowerCase(c)) {
				missing.remove(PasswordNeed.LOWER);
			} else if (Character.isDigit(c)) {
				missing.remove(PasswordNeed.DIGIT);
			} else if (!Character.isLetter(c) && !Character.isWhitespace(c)) {
				missing.remove(PasswordNeed.SYMBOL);
			}
		}
		return missing;
	}

	public static Identity load(File file, char[] password) throws CryptoException, IOException {
		return load(Files.readAllBytes(file.toPath()), password);
	}

	/** @param content of a private key file */
	public static Identity load(byte[] content, char[] password) throws CryptoException, IOException {
		byte[] plain = CryptoEngine.decrypt(content, CryptoKey.of(password));
		try {
			boolean hybrid = plain.length == HYBRID_FILE_HEADER.length() + Recipients.HYBRID_PRIVATE_BYTES;
			byte[] head = (hybrid ? HYBRID_FILE_HEADER : FILE_HEADER).getBytes(StandardCharsets.US_ASCII);
			int expected = head.length + (hybrid ? Recipients.HYBRID_PRIVATE_BYTES : X25519.KEY_BYTES);
			if (plain.length != expected || !Arrays.equals(Arrays.copyOf(plain, head.length), head)) {
				throw new CryptoException("Not a ScreepT private key file");
			}
			return new Identity(Arrays.copyOfRange(plain, head.length, plain.length));
		} finally {
			Arrays.fill(plain, (byte) 0);
		}
	}

	public void clear() {
		Arrays.fill(privateKey, (byte) 0);
	}
}
