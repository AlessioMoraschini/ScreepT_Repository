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
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A relay that any contact with a reachable address can run. Two sides that both sit behind a NAT connect out to it with
 * the same token; it pairs them and copies bytes. It cannot read the content (the sides run the end-to-end handshake
 * through it) but sees both addresses, the token and how much is sent. Whoever knows a token can occupy the slot (a
 * denial of service, never a way into the chat, because the handshake needs the PSK).
 */
public final class LinkRelay implements Closeable {

	static final byte[] MAGIC = "SCR1".getBytes(StandardCharsets.US_ASCII);
	static final int PAIRED = 1;
	private static final int TOKEN_BYTES = 32;
	private static final int FIRST_MESSAGE_TIMEOUT_MILLIS = 10000;
	private static final int PIPE_IDLE_MILLIS = 120000;
	private static final int MAX_WAITING = 256;
	private static final int MAX_PAIRS = 128;

	private static final class Slot {
		final CountDownLatch paired = new CountDownLatch(1);
		final Socket partner;

		Slot(Socket partner) {
			this.partner = partner;
		}
	}

	private final ServerSocket server;
	private final Map<String, Slot> waiting = new ConcurrentHashMap<String, Slot>();
	private final AtomicInteger pairs = new AtomicInteger();
	private volatile boolean closed;

	public LinkRelay(String bindAddress, int port) throws IOException {
		server = new ServerSocket(port, 32, bindAddress == null ? null : InetAddress.getByName(bindAddress));
	}

	public int port() {
		return server.getLocalPort();
	}

	/** The meeting token for an invite secret. */
	public static byte[] token(byte[] secret) {
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			md.update("SCPT-Link/rendezvous/v1".getBytes(StandardCharsets.US_ASCII));
			return md.digest(secret);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	public LinkRelay start() {
		Thread t = new Thread(new Runnable() {
			@Override
			public void run() {
				while (!closed) {
					final Socket s;
					try {
						s = server.accept();
					} catch (IOException e) {
						return;
					}
					Thread h = new Thread(new Runnable() {
						@Override
						public void run() {
							serve(s);
						}
					}, "SCPT-Link relay");
					h.setDaemon(true);
					h.start();
				}
			}
		}, "SCPT-Link relay accept");
		t.setDaemon(true);
		t.start();
		return this;
	}

	private void serve(Socket s) {
		String key = null;
		try {
			s.setSoTimeout(FIRST_MESSAGE_TIMEOUT_MILLIS);
			DataInputStream in = new DataInputStream(s.getInputStream());
			byte[] head = new byte[MAGIC.length + TOKEN_BYTES];
			in.readFully(head);
			if (!Arrays.equals(Arrays.copyOf(head, MAGIC.length), MAGIC)) {
				LinkListener.closeQuietly(s);
				return;
			}
			key = hex(Arrays.copyOfRange(head, MAGIC.length, head.length));
			Slot mine = new Slot(s);
			if (waiting.size() >= MAX_WAITING && !waiting.containsKey(key)) {
				LinkListener.closeQuietly(s);
				return;
			}
			// one atomic step: either this side waits, or it finds the one that waits (two arriving together must not miss each other)
			Slot other = waiting.putIfAbsent(key, mine);
			if (other == null) {
				if (!mine.paired.await(LinkDialer.RELAY_WAIT_MILLIS, TimeUnit.MILLISECONDS)) {
					waiting.remove(key);
					LinkListener.closeQuietly(s);
				}
				return; // the second side's thread pipes both ways
			}
			waiting.remove(key, other);
			Socket first = other.partner;
			if (pairs.get() >= MAX_PAIRS) {
				LinkListener.closeQuietly(first);
				LinkListener.closeQuietly(s);
				other.paired.countDown();
				return;
			}
			pairs.incrementAndGet();
			other.paired.countDown();
			try {
				first.getOutputStream().write(PAIRED);
				first.getOutputStream().flush();
				s.getOutputStream().write(PAIRED);
				s.getOutputStream().flush();
				first.setSoTimeout(PIPE_IDLE_MILLIS);
				s.setSoTimeout(PIPE_IDLE_MILLIS);
			} catch (IOException e) {
				pairs.decrementAndGet();
				LinkListener.closeQuietly(first);
				LinkListener.closeQuietly(s);
				return;
			}
			pipeBothWays(first, s);
		} catch (IOException e) {
			LinkListener.closeQuietly(s);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			LinkListener.closeQuietly(s);
		}
	}

	private void pipeBothWays(final Socket a, final Socket b) {
		Thread back = new Thread(new Runnable() {
			@Override
			public void run() {
				copy(b, a);
			}
		}, "SCPT-Link relay pipe");
		back.setDaemon(true);
		back.start();
		copy(a, b);
		pairs.decrementAndGet();
	}

	private static void copy(Socket from, Socket to) {
		byte[] buf = new byte[8192];
		try {
			InputStream in = from.getInputStream();
			OutputStream out = to.getOutputStream();
			int n;
			while ((n = in.read(buf)) >= 0) {
				out.write(buf, 0, n);
				out.flush();
			}
		} catch (IOException ended) {
			// closed or idle too long
		} finally {
			LinkListener.closeQuietly(from);
			LinkListener.closeQuietly(to);
		}
	}

	private static String hex(byte[] b) {
		StringBuilder sb = new StringBuilder();
		for (byte x : b) {
			sb.append(String.format("%02x", x & 0xff));
		}
		return sb.toString();
	}

	@Override
	public void close() throws IOException {
		closed = true;
		server.close();
	}
}
