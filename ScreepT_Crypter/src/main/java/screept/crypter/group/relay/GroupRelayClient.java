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

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.Socket;
import java.util.List;

import screept.crypter.engine.CryptoException;
import screept.crypter.group.GroupSync;
import screept.crypter.group.GroupTarget;

/** One visit to a relay: connect, swap events for the groups given, disconnect. Called now and then, never kept open */
public final class GroupRelayClient {

	private static final int CONNECT_MILLIS = 8000;
	private static final int READ_MILLIS = 15000;

	private GroupRelayClient() {
	}

	/**
	 * @param address host:port
	 * @param proxy   null for a direct connection
	 * @return how many events were new for our side
	 */
	public static int visit(String address, Proxy proxy, List<byte[]> groupIds, final GroupSync.Lookup lookup)
			throws IOException, CryptoException {
		int split = address.lastIndexOf(':');
		if (split <= 0) {
			throw new IOException("Relay address must be host:port");
		}
		String host = address.substring(0, split).trim();
		int port = Integer.parseInt(address.substring(split + 1).trim());
		Socket socket = proxy == null ? new Socket() : new Socket(proxy);
		try {
			socket.connect(proxy == null ? new InetSocketAddress(host, port) : InetSocketAddress.createUnresolved(host, port), CONNECT_MILLIS);
			socket.setSoTimeout(READ_MILLIS);
			final DataOutputStream out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
			DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
			final int[] added = { 0 };
			GroupSync sync = new GroupSync(new GroupSync.Out() {
				@Override
				public void send(byte[] frame) throws IOException {
					RelayWire.write(out, frame);
				}
			}, lookup, new GroupSync.Listener() {
				@Override
				public void received(byte[] groupId, int n) {
					added[0] += n;
				}

				@Override
				public void joinRequest(byte[] groupId, byte[] request) {
					// a relay never sends these
				}
			});
			for (byte[] id : groupIds) {
				sync.hello(id, true);
			}
			// per group: its events and END, then the relay's HAVE, then our events and END are sent as the reply:
			// the exchange is over when every group has been answered, which we know by counting ENDs
			int pending = groupIds.size();
			while (pending > 0) {
				byte[] frame = RelayWire.read(in);
				if (frame == null) {
					break;
				}
				sync.onFrame(frame);
				if ((frame[0] & 0xff) == GroupSync.HAVE && frame.length > 33 && frame[33] == 0) {
					int index = ((frame[34] & 0xff) << 8) | (frame[35] & 0xff);
					int total = ((frame[36] & 0xff) << 8) | (frame[37] & 0xff);
					if (index == total - 1) {
						pending--;
					}
				}
			}
			if (pending == 0) {
				try {
					socket.shutdownOutput();
					in.read(); // the relay closes once it has kept what we brought: who comes after us finds it
				} catch (IOException e) {
					// it has it, or gets it at the next visit
				}
			}
			return added[0];
		} finally {
			socket.close();
		}
	}
}
