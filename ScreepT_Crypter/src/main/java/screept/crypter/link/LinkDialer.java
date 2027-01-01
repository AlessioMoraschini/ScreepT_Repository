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
package screept.crypter.link;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.Socket;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.SecureLink;
import screept.crypter.link.server.HttpPipeSocket;
import screept.crypter.link.server.LinkServerClient;

/** Outgoing SCPT-Link connections, direct or through a relay, optionally through a SOCKS5 proxy (Tor, I2P...). */
public final class LinkDialer {

	private static final int CONNECT_TIMEOUT_MILLIS = 10000;
	/** How long a side waits at a relay for the other one to arrive. */
	static final int RELAY_WAIT_MILLIS = 120000;

	private LinkDialer() {
	}

	/** Direct connection to a peer that listens; {@code proxy} may be null. */
	public static LinkConnection connect(String host, int port, SecureLink link, Proxy proxy) throws IOException, CryptoException {
		return connect(host, port, link, proxy, CONNECT_TIMEOUT_MILLIS);
	}

	static LinkConnection connect(String host, int port, SecureLink link, Proxy proxy, int connectMillis) throws IOException, CryptoException {
		Socket socket;
		try {
			socket = open(host, port, proxy, connectMillis);
		} catch (IOException e) {
			throw new UnreachableException(e);
		}
		try {
			LinkConnection connection = LinkConnection.handshake(socket, link);
			return proxy == null ? connection : connection.indirect();
		} catch (IOException e) {
			LinkListener.closeQuietly(socket);
			throw e;
		} catch (CryptoException e) {
			LinkListener.closeQuietly(socket);
			throw e;
		}
	}

	/**
	 * Both sides call this with the same token (see {@link LinkInvite#relayToken()}); the relay pairs them and the
	 * handshake runs through it. The relay sees addresses, the token and traffic volume, never content.
	 */
	public static LinkConnection meetViaRelay(String relayHost, int relayPort, byte[] token, SecureLink link, Proxy proxy)
			throws IOException, CryptoException {
		Socket socket = open(relayHost, relayPort, proxy, CONNECT_TIMEOUT_MILLIS);
		try {
			OutputStream out = socket.getOutputStream();
			out.write(LinkRelay.MAGIC);
			out.write(token);
			out.flush();
			socket.setSoTimeout(RELAY_WAIT_MILLIS);
			int paired = socket.getInputStream().read();
			if (paired != LinkRelay.PAIRED) {
				throw new IOException("The relay did not pair the connection");
			}
			return LinkConnection.handshake(socket, link).indirect();
		} catch (IOException e) {
			LinkListener.closeQuietly(socket);
			throw e;
		} catch (CryptoException e) {
			LinkListener.closeQuietly(socket);
			throw e;
		}
	}

	/**
	 * Both sides call this with the same token; they meet at a pipe of a SCPT Link Server (plain HTTP(S), for when neither can
	 * be reached directly) and the handshake runs through it. The server sees addresses, the token and traffic volume, never
	 * content. {@code side} is 0 for the side that starts the handshake and 1 for the other.
	 */
	public static LinkConnection meetViaServer(LinkServerClient server, byte[] token, int side, SecureLink link)
			throws IOException, CryptoException {
		return meetViaServer(server, token, side, link, RELAY_WAIT_MILLIS);
	}

	static LinkConnection meetViaServer(LinkServerClient server, byte[] token, int side, SecureLink link, int waitMillis)
			throws IOException, CryptoException {
		HttpPipeSocket socket = new HttpPipeSocket(server, token, side);
		try {
			if (!socket.awaitPeer(waitMillis)) {
				throw new IOException("Nobody came to the server pipe");
			}
			return LinkConnection.handshake(socket, link).atServer();
		} catch (IOException e) {
			LinkListener.closeQuietly(socket);
			throw e;
		} catch (CryptoException e) {
			LinkListener.closeQuietly(socket);
			throw e;
		}
	}

	/** Nobody answers at that address (as opposed to somebody who does not recognise us) */
	static final class UnreachableException extends IOException {
		private static final long serialVersionUID = 1L;

		UnreachableException(IOException cause) {
			super(cause.getMessage(), cause);
		}
	}

	/** Somebody listens there; who it is, only the handshake can tell */
	static boolean answers(String host, int port, Proxy proxy, int connectMillis) {
		try (Socket s = open(host, port, proxy, connectMillis)) {
			return true;
		} catch (IOException | RuntimeException e) {
			return false;
		}
	}

	private static Socket open(String host, int port, Proxy proxy, int connectMillis) throws IOException {
		Socket socket = proxy == null ? new Socket() : new Socket(proxy);
		socket.setTcpNoDelay(true);
		socket.connect(proxy == null ? new InetSocketAddress(host, port) : InetSocketAddress.createUnresolved(host, port),
				connectMillis);
		return socket;
	}
}
