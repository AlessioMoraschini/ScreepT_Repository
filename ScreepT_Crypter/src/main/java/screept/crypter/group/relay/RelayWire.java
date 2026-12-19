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
package screept.crypter.group.relay;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/** Frames on the TCP connection to a relay: u32 length, then a {@link screept.crypter.group.GroupSync} frame */
final class RelayWire {

	static final int MAX_FRAME = 16500;

	private RelayWire() {
	}

	static void write(DataOutputStream out, byte[] frame) throws IOException {
		synchronized (out) {
			out.writeInt(frame.length);
			out.write(frame);
			out.flush();
		}
	}

	/** null at the end of the stream */
	static byte[] read(DataInputStream in) throws IOException {
		int length;
		try {
			length = in.readInt();
		} catch (java.io.EOFException e) {
			return null;
		}
		if (length < 0 || length > MAX_FRAME) {
			throw new IOException("Bad frame");
		}
		byte[] frame = new byte[length];
		in.readFully(frame);
		return frame;
	}
}
