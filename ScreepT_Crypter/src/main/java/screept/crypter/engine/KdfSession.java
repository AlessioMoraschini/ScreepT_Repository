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

import java.nio.ByteBuffer;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Password hashing shared by the files of one run (a folder encrypted file by file, or a zip): Argon2id is slow on
 * purpose, so it runs once per salt instead of once per file. The files written in a run share the salt and each gets
 * its own nonce prefix, never repeated inside the run. Used by one thread, with one password, and cleared at the end.
 */
final class KdfSession {

	private static final int MAX_CACHED = 1024;
	private static final SecureRandom RANDOM = new SecureRandom();

	private final byte[] salt = new byte[16];
	private final Set<Long> prefixes = new HashSet<Long>();
	private final Map<String, byte[]> masters = new HashMap<String, byte[]>();

	KdfSession() {
		RANDOM.nextBytes(salt);
	}

	byte[] salt() {
		return salt.clone();
	}

	byte[] newPrefix() {
		byte[] prefix = new byte[8];
		do {
			RANDOM.nextBytes(prefix);
		} while (!prefixes.add(ByteBuffer.wrap(prefix).getLong()));
		return prefix;
	}

	/** @return a copy of the master key, which the caller wipes */
	byte[] master(CryptoProfile profile, byte[] fileSalt, CryptoKey key, int bytes) throws CryptoException {
		StringBuilder id = new StringBuilder().append(profile.kdf.id).append(':').append(profile.kdfCost).append(':');
		for (byte b : fileSalt) {
			id.append(b & 0xff).append('.');
		}
		byte[] master = masters.get(id.toString());
		if (master == null) {
			master = profile.kdf.derive(key.password(), fileSalt, profile.kdfCost, bytes);
			if (masters.size() >= MAX_CACHED) {
				return master;
			}
			masters.put(id.toString(), master);
		}
		return master.clone();
	}

	void clear() {
		for (byte[] m : masters.values()) {
			Arrays.fill(m, (byte) 0);
		}
		masters.clear();
	}
}
