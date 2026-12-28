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

import java.io.Closeable;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.Semaphore;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.Identity;
import screept.crypter.engine.SecureLink;

/**
 * Accepts SCPT-Link connections. A connection that does not open with a valid first message (a port scanner, a wrong
 * invite, an old PSK) is closed without a single byte written back, so the port tells nothing about what listens.
 */
public final class LinkListener implements Closeable {

	/** The invites and contacts accepted right now (consumed invites must be removed by the caller). */
	public interface Candidates {
		List<SecureLink.Candidate> current();
	}

	public interface Handler {
		void accepted(LinkConnection connection, SecureLink.Candidate matched);

		/** Somebody spoke our language but has no invite or key we know. They were told nothing */
		default void unknown(String host) {
		}
	}

	private static final int MAX_PARALLEL_HANDSHAKES = 16;
	/** For the whole handshake, however slowly the bytes come */
	static final int HANDSHAKE_TOTAL_MILLIS = 30000;
	static final int RETRY_MILLIS = 200;

	private final Identity me;
	private final Candidates candidates;
	private final Handler handler;
	private final ServerSocket server;
	private final Semaphore handshakes = new Semaphore(MAX_PARALLEL_HANDSHAKES);
	private volatile boolean closed;

	/** {@code bindAddress} null = all interfaces; tests and "this PC only" use 127.0.0.1. Port 0 picks a free one. */
	public LinkListener(Identity me, Candidates candidates, String bindAddress, int port, Handler handler) throws IOException {
		this.me = me;
		this.candidates = candidates;
		this.handler = handler;
		this.server = new ServerSocket(port, 16, bindAddress == null ? null : InetAddress.getByName(bindAddress));
	}

	public int port() {
		return server.getLocalPort();
	}

	public LinkListener start() {
		Thread t = new Thread(new Runnable() {
			@Override
			public void run() {
				acceptLoop();
			}
		}, "SCPT-Link listener");
		t.setDaemon(true);
		t.start();
		return this;
	}

	private void acceptLoop() {
		while (!closed) {
			final Socket socket;
			try {
				socket = server.accept();
			} catch (IOException e) {
				if (!pauseAfterError(server)) {
					return;
				}
				continue;
			}
			if (!handshakes.tryAcquire()) {
				closeQuietly(socket);
				continue;
			}
			Thread t = new Thread(new Runnable() {
				@Override
				public void run() {
					try {
						serve(socket);
					} finally {
						handshakes.release();
					}
				}
			}, "SCPT-Link handshake");
			t.setDaemon(true);
			t.start();
		}
	}

	/** A single failed accept (the system is short of sockets, for instance) must not leave the user unreachable. False: closed */
	static boolean pauseAfterError(ServerSocket server) {
		if (server.isClosed()) {
			return false;
		}
		try {
			Thread.sleep(RETRY_MILLIS);
			return true;
		} catch (InterruptedException e) {
			return false;
		}
	}

	private void serve(Socket socket) {
		try (Deadline deadline = new Deadline(socket, HANDSHAKE_TOTAL_MILLIS)) {
			SecureLink link = SecureLink.responder(me, candidates.current());
			LinkConnection connection = LinkConnection.handshake(socket, link);
			deadline.close();
			handler.accepted(connection, link.matched());
		} catch (CryptoException e) {
			java.net.InetAddress from = socket.getInetAddress();
			closeQuietly(socket);
			if (from != null) {
				handler.unknown(from.getHostAddress());
			}
		} catch (IOException | RuntimeException e) {
			closeQuietly(socket); // cancelled, malformed or not ours: stay silent
		}
	}

	static void closeQuietly(Socket socket) {
		try {
			socket.close();
		} catch (IOException ignored) {
			// nothing to do
		}
	}

	@Override
	public void close() throws IOException {
		closed = true;
		server.close();
	}
}
