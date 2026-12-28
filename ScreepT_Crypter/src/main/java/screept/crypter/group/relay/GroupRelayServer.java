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
import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import screept.crypter.engine.CryptoException;
import screept.crypter.group.GroupSync;
import screept.crypter.group.GroupTarget;

/**
 * A relay for group chats: runs on its own (a separate process, see {@link GroupRelayMain}), and only stores and serves the
 * events of groups. It never has a key, so it cannot read a message; members can keep using ScreepT and the chat while it runs.
 * The connection is plain TCP: events are signed and their texts encrypted, but who connects, when and for which group is visible
 * to the relay and to the network.
 */
public final class GroupRelayServer implements java.io.Closeable {

	static final int MAX_CONNECTIONS = 256;
	private static final int MAX_FROM_ONE = 24;
	private static final int MAX_FROM_ONE_A_MINUTE = 120;
	static final int IDLE_MILLIS = 120000;
	/** A frame that has begun must be whole within this: who sends a byte now and then would keep a place for hours */
	private static final int FRAME_MILLIS = 30000;

	private final RelayStore store;
	private final ServerSocket server;
	private final ExecutorService pool = Executors.newCachedThreadPool(new java.util.concurrent.ThreadFactory() {
		@Override
		public Thread newThread(Runnable r) {
			Thread t = new Thread(r, "SCPT-Relay");
			t.setDaemon(true);
			return t;
		}
	});
	private final AtomicInteger open = new AtomicInteger();
	private final screept.crypter.link.RelayGuests guests = new screept.crypter.link.RelayGuests(MAX_FROM_ONE, MAX_FROM_ONE_A_MINUTE);
	private volatile boolean closed;

	public GroupRelayServer(File dir, String bind, int port) throws IOException {
		this.store = new RelayStore(dir);
		this.server = new ServerSocket();
		server.setReuseAddress(true);
		server.bind(bind == null ? new InetSocketAddress(port) : new InetSocketAddress(bind, port));
		Thread acceptor = new Thread(new Runnable() {
			@Override
			public void run() {
				acceptLoop();
			}
		}, "SCPT-Relay accept");
		acceptor.setDaemon(true);
		acceptor.start();
	}

	public int port() {
		return server.getLocalPort();
	}

	private void acceptLoop() {
		while (!closed) {
			try {
				final Socket socket = server.accept();
				final java.net.InetAddress from = socket.getInetAddress();
				if (open.get() >= MAX_CONNECTIONS || !guests.enters(from)) {
					socket.close();
					continue;
				}
				open.incrementAndGet();
				pool.execute(new Runnable() {
					@Override
					public void run() {
						try {
							serve(socket);
						} finally {
							open.decrementAndGet();
							guests.left(from);
						}
					}
				});
			} catch (IOException e) {
				if (closed) {
					return;
				}
				try {
					Thread.sleep(200); // no room for connections right now: try again, without spinning
				} catch (InterruptedException interrupted) {
					return;
				}
			}
		}
	}

	/** The first byte of a frame may take long, the others not */
	private static final class FrameClock extends java.io.FilterInputStream {
		private final Socket socket;
		private long end;

		FrameClock(Socket socket) throws IOException {
			super(socket.getInputStream());
			this.socket = socket;
		}

		void nextFrame() {
			end = 0;
		}

		@Override
		public int read(byte[] b, int off, int len) throws IOException {
			long now = System.nanoTime() / 1000000;
			if (end != 0 && now >= end) {
				throw new java.net.SocketTimeoutException("Too slow");
			}
			socket.setSoTimeout(end == 0 ? IDLE_MILLIS : (int) (end - now));
			int n = super.read(b, off, len);
			if (end == 0) {
				end = System.nanoTime() / 1000000 + FRAME_MILLIS;
			}
			return n;
		}
	}

	private void serve(final Socket socket) {
		try {
			socket.setTcpNoDelay(true);
			FrameClock clock = new FrameClock(socket);
			final DataOutputStream out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
			DataInputStream in = new DataInputStream(new BufferedInputStream(clock));
			GroupSync sync = new GroupSync(new GroupSync.Out() {
				@Override
				public void send(byte[] frame) throws IOException {
					RelayWire.write(out, frame);
				}
			}, new GroupSync.Lookup() {
				@Override
				public GroupTarget find(byte[] groupId) {
					return store.holder(groupId, screept.crypter.link.RelayGuests.nameOf(socket.getInetAddress()));
				}
			}, new GroupSync.Listener() {
				@Override
				public void received(byte[] groupId, int added) {
					// stored by the holder
				}

				@Override
				public void joinRequest(byte[] groupId, byte[] request) {
					// a relay does not take part in joining
				}
			});
			while (true) {
				clock.nextFrame();
				byte[] frame = RelayWire.read(in);
				if (frame == null) {
					return;
				}
				sync.onFrame(frame);
			}
		} catch (IOException | CryptoException | RuntimeException e) {
			// the member went away or sent garbage: next
		} finally {
			try {
				socket.close();
			} catch (IOException ignored) {
				// closed
			}
		}
	}

	@Override
	public void close() {
		closed = true;
		try {
			server.close();
		} catch (IOException ignored) {
			// closed
		}
		pool.shutdownNow();
	}
}
