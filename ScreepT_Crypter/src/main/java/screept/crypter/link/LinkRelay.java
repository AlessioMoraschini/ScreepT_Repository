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
import java.net.SocketTimeoutException;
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
	/** Threads that may be reading a first message, waiting or passing bytes */
	static final int MAX_CONNECTIONS = 1024;
	private static final int MAX_FROM_ONE = 64;
	private static final int MAX_FROM_ONE_A_MINUTE = 240;
	/** These threads only copy bytes */
	private static final long STACK_BYTES = 128 * 1024;

	private static final class Slot {
		final CountDownLatch paired = new CountDownLatch(1);
		final Socket waiting;
		volatile Socket partner;

		Slot(Socket waiting) {
			this.waiting = waiting;
		}
	}

	private final ServerSocket server;
	private final Map<String, Slot> waiting = new ConcurrentHashMap<String, Slot>();
	private final AtomicInteger pairs = new AtomicInteger();
	private final AtomicInteger open = new AtomicInteger();
	private final RelayGuests guests = new RelayGuests(MAX_FROM_ONE, MAX_FROM_ONE_A_MINUTE);
	private volatile boolean closed;

	public LinkRelay(String bindAddress, int port) throws IOException {
		server = new ServerSocket(port, 32, bindAddress == null ? null : InetAddress.getByName(bindAddress));
	}

	public int port() {
		return server.getLocalPort();
	}

	/** How many pairs of people are using it now */
	public int pairs() {
		return pairs.get();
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
						if (!LinkListener.pauseAfterError(server)) {
							return;
						}
						continue;
					}
					final InetAddress from = s.getInetAddress();
					if (!guests.enters(from)) {
						LinkListener.closeQuietly(s);
						continue;
					}
					if (open.incrementAndGet() > MAX_CONNECTIONS) {
						open.decrementAndGet();
						guests.left(from);
						LinkListener.closeQuietly(s);
						continue;
					}
					Thread h = new Thread(null, new Runnable() {
						@Override
						public void run() {
							try {
								serve(s);
							} finally {
								open.decrementAndGet();
								guests.left(from);
							}
						}
					}, "SCPT-Link relay", STACK_BYTES);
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
			s.setTcpNoDelay(true); // what arrives goes on at once
			DataInputStream in = new DataInputStream(s.getInputStream());
			byte[] head = new byte[MAGIC.length + TOKEN_BYTES];
			try (Deadline deadline = new Deadline(s, FIRST_MESSAGE_TIMEOUT_MILLIS)) {
				in.readFully(head);
			}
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
			// one atomic step: either this side waits, or it takes the one that waits (whoever removes it from the map has it: when
			// three arrive together the third must not end up with a side that is already taken)
			Slot other;
			while ((other = waiting.putIfAbsent(key, mine)) != null) {
				if (waiting.remove(key, other)) {
					pair(other, s);
					return;
				}
			}
			waitAndPipe(key, mine);
		} catch (IOException e) {
			LinkListener.closeQuietly(s);
		}
	}

	/**
	 * The side that waits says nothing until it is paired: reading from it shows at once when it goes away (otherwise a person who
	 * connects again would be paired with their own closed connection), and after the pairing this thread passes its bytes.
	 */
	private void waitAndPipe(String key, Slot mine) {
		Socket s = mine.waiting;
		byte[] buf = new byte[8192];
		int n = -1;
		try {
			s.setSoTimeout(LinkDialer.RELAY_WAIT_MILLIS);
			n = s.getInputStream().read(buf);
		} catch (SocketTimeoutException e) {
			n = 0;
		} catch (IOException gone) {
			// handled below as a closed connection
		}
		if (waiting.remove(key, mine)) {
			LinkListener.closeQuietly(s); // nobody came, it went away, or it does not follow the rules
			return;
		}
		Socket to;
		try {
			to = mine.paired.await(FIRST_MESSAGE_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS) ? mine.partner : null;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			to = null;
		}
		if (to == null || n < 0) {
			LinkListener.closeQuietly(s);
			LinkListener.closeQuietly(to);
			return;
		}
		copy(s, to, buf, n);
	}

	private void pair(Slot other, Socket s) {
		Socket first = other.waiting;
		if (pairs.incrementAndGet() > MAX_PAIRS) {
			pairs.decrementAndGet();
			LinkListener.closeQuietly(first);
			LinkListener.closeQuietly(s);
			other.paired.countDown();
			return;
		}
		try {
			first.setSoTimeout(PIPE_IDLE_MILLIS);
			s.setSoTimeout(PIPE_IDLE_MILLIS);
			first.getOutputStream().write(PAIRED);
			first.getOutputStream().flush();
			s.getOutputStream().write(PAIRED);
			s.getOutputStream().flush();
			// only now: what the first side sends must not arrive before the byte that says "paired"
			other.partner = s;
			other.paired.countDown();
			copy(s, first, new byte[8192], 0);
		} catch (IOException e) {
			LinkListener.closeQuietly(first);
			LinkListener.closeQuietly(s);
		} finally {
			other.paired.countDown();
			pairs.decrementAndGet();
		}
	}

	/** @param ready bytes of the buffer already read */
	private static void copy(Socket from, Socket to, byte[] buf, int ready) {
		try {
			InputStream in = from.getInputStream();
			OutputStream out = to.getOutputStream();
			out.write(buf, 0, ready);
			out.flush();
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
