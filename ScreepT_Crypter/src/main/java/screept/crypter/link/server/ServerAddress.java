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
import java.util.Base64;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.GroupCrypto;

/**
 * The address a person can be reached at, sealed for ONE contact: the server stores and hands out an opaque blob, so it never
 * keeps a readable IP address. The key comes from the continuity key the two share (never leaves the two apps) plus both
 * handles, so the blob for one contact cannot be opened by another and cannot be replayed between pairs.
 */
public final class ServerAddress {

	private static final String LABEL = "SCPT-Link/server-address/v1";

	private ServerAddress() {
	}

	private static byte[] key(byte[] continuityKey, String owner, String reader) {
		byte[] label = (LABEL + "|" + owner + "|" + reader + "|").getBytes(StandardCharsets.US_ASCII);
		byte[] all = new byte[label.length + continuityKey.length];
		System.arraycopy(label, 0, all, 0, label.length);
		System.arraycopy(continuityKey, 0, all, label.length, continuityKey.length);
		return GroupCrypto.sha256(all);
	}

	/** @param address {@code host:port}; returns base64 for the {@code sealed} field of a presence */
	public static String seal(byte[] continuityKey, String owner, String reader, String address) throws CryptoException {
		return Base64.getEncoder().encodeToString(GroupCrypto.seal(key(continuityKey, owner, reader), address.getBytes(StandardCharsets.UTF_8)));
	}

	/** @return {@code host:port}, or null when the blob is not for this pair (wrong key, damaged, or not an address) */
	public static String open(byte[] continuityKey, String owner, String reader, String sealed) {
		try {
			String text = new String(GroupCrypto.open(key(continuityKey, owner, reader), Base64.getDecoder().decode(sealed)), StandardCharsets.UTF_8);
			return text.matches("[0-9a-fA-F.:\\[\\]]{2,60}:[0-9]{1,5}") ? text : null;
		} catch (CryptoException | IllegalArgumentException e) {
			return null;
		}
	}
}
