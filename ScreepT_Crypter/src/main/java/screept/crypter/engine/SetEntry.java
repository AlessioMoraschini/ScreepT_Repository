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

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Place of one file inside a folder encrypted file by file (or in a zip of encrypted files): which run made it, how
 * many files that run wrote and the path of this one. It is the beginning of the plaintext, so it is encrypted and
 * authenticated like the data: at decryption renamed, swapped, foreign and missing files can be told.
 */
final class SetEntry {

	static final int ID_BYTES = 16;
	private static final int FIXED_BYTES = ID_BYTES + 4 + 2;

	final byte[] setId;
	final int count;
	/** Relative to the encrypted folder, '/' separated, without the encrypted extension. */
	final String path;

	SetEntry(byte[] setId, int count, String path) {
		this.setId = setId;
		this.count = count;
		this.path = path;
	}

	byte[] encode() throws CryptoException {
		byte[] name = path.getBytes(StandardCharsets.UTF_8);
		if (name.length == 0 || name.length > 0xFFFF) {
			throw new CryptoException("The path of the file is too long: " + path);
		}
		ByteArrayOutputStream bytes = new ByteArrayOutputStream(FIXED_BYTES + name.length);
		try (DataOutputStream out = new DataOutputStream(bytes)) {
			out.write(setId);
			out.writeInt(count);
			out.writeShort(name.length);
			out.write(name);
		} catch (IOException e) {
			throw new CryptoException("I/O error", e);
		}
		return bytes.toByteArray();
	}

	/** Takes the entry off the front of the decrypted bytes and lets the rest through. */
	static final class Stripper extends FilterOutputStream {
		private byte[] head = new byte[FIXED_BYTES];
		private int have;
		private SetEntry entry;

		Stripper(OutputStream out) {
			super(out);
		}

		@Override
		public void write(int b) throws IOException {
			write(new byte[] { (byte) b }, 0, 1);
		}

		@Override
		public void write(byte[] b, int off, int len) throws IOException {
			while (entry == null && len > 0) {
				int n = Math.min(len, head.length - have);
				System.arraycopy(b, off, head, have, n);
				have += n;
				off += n;
				len -= n;
				if (have < head.length) {
					return;
				}
				int nameLength = ((head[ID_BYTES + 4] & 0xff) << 8) | (head[ID_BYTES + 5] & 0xff);
				if (nameLength == 0) {
					throw new IOException("Invalid file entry");
				}
				if (head.length == FIXED_BYTES) {
					head = Arrays.copyOf(head, FIXED_BYTES + nameLength);
				} else {
					entry = new SetEntry(Arrays.copyOf(head, ID_BYTES), ByteBuffer.wrap(head, ID_BYTES, 4).getInt(),
							new String(head, FIXED_BYTES, nameLength, StandardCharsets.UTF_8));
				}
			}
			if (len > 0) {
				out.write(b, off, len);
			}
		}

		SetEntry entry() throws CryptoException {
			if (entry == null) {
				throw new CryptoException("Invalid or damaged file entry");
			}
			return entry;
		}
	}
}
