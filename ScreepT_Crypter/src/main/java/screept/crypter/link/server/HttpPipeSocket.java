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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.net.SocketAddress;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * A pipe of a SCPT Link Server seen as a {@link Socket}: what is written goes to the other side as chunks, what the other
 * side wrote is read back by (long) polling. The chat session (Noise handshake and frames) runs on top of it unchanged, so
 * the server only ever carries ciphertext. {@code side} is 0 for the one that starts the handshake, 1 for the other.
 */
public final class HttpPipeSocket extends Socket {

	/** Longest the server is asked to hold a request */
	private static final int MAX_WAIT_SECONDS = 8;
	/**
	 * Raw bytes per chunk, if the server takes them (base64 makes them a third bigger). Never less than a whole frame of {@link
	 * screept.crypter.link.SecureLink}, 16402 bytes, when it can be: the rest would travel alone, and every chunk is a round trip.
	 */
	private static final int MAX_CHUNK_BYTES = 96 * 1024;
	/** Network trouble is tolerated this long before the stream fails */
	private static final long FAILURE_WINDOW_MILLIS = 30000;
	/** ...and for at least these attempts: a phone that slept half a minute after one failure has not tried for half a minute */
	private static final int FAILURES = 4;
	/** So many chunks, either way, in so little time: somebody writes. Sizes say nothing (they are padded), and by themselves the two send one every half minute. */
	private static final int TALK_CHUNKS = 3;
	private static final long TALK_MILLIS = 8000;
	private static final long MINUTE = 60000L;

	private final LinkServerClient client;
	private final byte[] token;
	private final int side;
	private int waitSeconds = MAX_WAIT_SECONDS;
	/** While somebody writes the server may hold the question: a text arrives at once, with fewer calls than asking twice a second */
	private int talkSeconds;
	private int chunkBytes = MAX_CHUNK_BYTES;
	private boolean limitsKnown;
	private int failures;
	private volatile int nextMillis;
	private volatile long talkedAt = System.currentTimeMillis();
	/** When the last chunks passed, guarded by itself */
	private final Deque<Long> passed = new ArrayDeque<Long>();

	private final Object readLock = new Object();
	private final Deque<byte[]> inbox = new ArrayDeque<byte[]>();
	private int inboxOffset;
	private volatile int lastSeq;
	private boolean peerSeen;
	private boolean remoteClosed;

	private final Object sent = new Object();
	private boolean sentSomething;

	private final Object writeLock = new Object();
	private int nextSeq = 1;

	private volatile boolean closed;
	private volatile int timeoutMillis;

	/**
	 * One small question for all the silent pipes of a device replaces the polls of each: a pipe where nobody writes rests here until
	 * it is told that there is something (or for {@link #REST_MILLIS}, if nobody tells anything).
	 */
	public static final class Bell {
		private final java.util.Set<HttpPipeSocket> resting = java.util.concurrent.ConcurrentHashMap.newKeySet();
		private volatile boolean works;

		public void setWorks(boolean works) {
			this.works = works;
		}

		public java.util.List<HttpPipeSocket> resting() {
			return new java.util.ArrayList<HttpPipeSocket>(resting);
		}

		public void ringAll() {
			for (HttpPipeSocket p : resting()) {
				p.ring();
			}
		}
	}

	private static final int REST_MILLIS = 25000;

	/** Ends the pause between two polls: there is something to read, or somebody wants to know now */
	public void ring() {
		synchronized (sent) {
			sentSomething = true;
			sent.notifyAll();
		}
	}

	/** @return null when the server does not count */
	public LinkServerClient.Traffic traffic() throws IOException {
		return client.traffic(token);
	}

	/** How the server is asked about this pipe: token/side/last chunk read */
	public String place() {
		return LinkServerClient.hex(token) + "/" + side + "/" + lastSeq;
	}

	/** @return seconds that the server may hold the next question */
	private int hold(long leftMillis) {
		int most = waitSeconds > 0 ? waitSeconds : System.currentTimeMillis() - talkedAt < MINUTE ? talkSeconds : 0;
		return (int) Math.min(most, Math.max(0, leftMillis / 1000));
	}

	/** @param held seconds that the last question could wait at the server: then no pause is needed here */
	private void rest(int held) throws IOException {
		if (held > 0) {
			quiet(nextMillis);
			return;
		}
		Bell bell = client.bell;
		if (bell == null || !bell.works || waitSeconds > 0 || System.currentTimeMillis() - talkedAt < MINUTE) {
			quiet(pace());
			return;
		}
		bell.resting.add(this);
		try {
			quiet(REST_MILLIS);
		} finally {
			bell.resting.remove(this);
		}
	}

	public HttpPipeSocket(LinkServerClient client, byte[] token, int side) {
		this.client = client;
		this.token = token.clone();
		this.side = side;
	}

	private void learnLimits() throws IOException {
		if (!limitsKnown) {
			LinkServerClient.Info info = client.info();
			waitSeconds = Math.max(0, Math.min(MAX_WAIT_SECONDS, info.pipeWaitMax));
			talkSeconds = Math.max(0, Math.min(MAX_WAIT_SECONDS, info.pipeWaitTalk));
			chunkBytes = Math.max(512, Math.min(MAX_CHUNK_BYTES, info.pipeChunkMax / 4 * 3 - 16));
			limitsKnown = true;
		}
	}

	/** Waits until the other side has come to the pipe (it polls it); false when it did not within the time */
	public boolean awaitPeer(long timeoutMillis) throws IOException {
		learnLimits();
		long deadline = System.currentTimeMillis() + timeoutMillis;
		long failingSince = 0;
		while (!closed) {
			int wait = hold(deadline - System.currentTimeMillis());
			synchronized (readLock) {
				if (peerSeen) {
					return true;
				}
				try {
					pollOnce(wait);
					failingSince = 0;
				} catch (IOException e) {
					failingSince = tolerate(e, failingSince);
				}
				if (peerSeen) {
					return true;
				}
			}
			if (System.currentTimeMillis() >= deadline) {
				return false;
			}
			pause(wait == 0 ? Math.max(700, nextMillis) : 0);
		}
		throw new SocketException("Socket closed");
	}

	/** One request to the server; chunks that arrive are queued in order. Called with the read lock held. */
	private void pollOnce(int wait) throws IOException {
		LinkServerClient.PipePoll poll = client.pipePoll(token, side, lastSeq, wait);
		failures = 0;
		nextMillis = poll.nextMillis;
		if (poll.peerPresent) {
			peerSeen = true;
		}
		for (LinkServerClient.PipeChunk chunk : poll.chunks) {
			if (chunk.seq != lastSeq + 1) {
				throw new IOException("The server skipped a chunk of the pipe");
			}
			lastSeq = chunk.seq;
			if (chunk.data.length > 0) {
				passed();
				inbox.add(chunk.data);
			}
		}
		if (poll.closed) {
			remoteClosed = true;
		}
	}

	/** Rethrows what cannot be waited out; returns the time the trouble started */
	private long tolerate(IOException e, long failingSince) throws IOException {
		if (hasToWait(e)) { // it is there and will answer: not a failure of the line
			pause(waitFor(e));
			return 0;
		}
		if (e instanceof ServerException) {
			int status = ((ServerException) e).status();
			if (status != 429 && status < 500) {
				throw e;
			}
		}
		long now = System.currentTimeMillis();
		long since = failingSince == 0 ? now : failingSince;
		if (++failures >= FAILURES && now - since > FAILURE_WINDOW_MILLIS) {
			throw e;
		}
		pause(1500);
		return since;
	}

	static boolean isBusy(IOException e) {
		return e instanceof ServerException && "busy".equals(((ServerException) e).code());
	}

	/** The server counts our calls by the minute (a big file is made of many): the line is good, it only goes on later */
	private static boolean isLimited(IOException e) {
		return e instanceof ServerException && "rate_limited".equals(((ServerException) e).code());
	}

	private static boolean hasToWait(IOException e) {
		return isBusy(e) || isLimited(e);
	}

	private static long waitFor(IOException e) {
		return isLimited(e) ? limitedPause + busyPause() : busyPause();
	}

	/** Changed by the tests */
	static volatile long limitedPause = 3000;

	/** Never the same for everybody, or they would all come back together */
	private static long busyPause() {
		return 1000 + (long) (Math.random() * 2000);
	}

	private void passed() {
		long now = System.currentTimeMillis();
		synchronized (passed) {
			passed.add(now);
			if (passed.size() > TALK_CHUNKS) {
				passed.remove();
			}
			if (passed.size() == TALK_CHUNKS && now - passed.peek() < TALK_MILLIS) {
				talkedAt = now;
			}
		}
	}

	/** Between two polls: short while the two talk, longer and longer when they do not, for the server and for the battery */
	long pace() {
		if (waitSeconds > 0) {
			return nextMillis; // a server before 0.1.4 keeps the request waiting
		}
		long silent = System.currentTimeMillis() - talkedAt;
		return Math.max(nextMillis, silent < MINUTE ? 500 : silent < 5 * MINUTE ? 1000 : silent < 30 * MINUTE ? 2500 : 5000);
	}

	/** A pause that ends when something is sent: an answer is probably on its way */
	private void quiet(long millis) throws IOException {
		if (millis <= 0) {
			return;
		}
		synchronized (sent) {
			if (!sentSomething) {
				try {
					sent.wait(millis);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					throw new IOException("Interrupted", e);
				}
			}
			if (sentSomething) {
				sentSomething = false;
			}
		}
	}

	private static void pause(long millis) throws IOException {
		if (millis <= 0) {
			return;
		}
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException("Interrupted", e);
		}
	}

	// ---------------------------------------------------------------------------------------------- Socket API

	private InputStream inputStream;
	private OutputStream outputStream;

	/** Always the same stream, as a socket's are: callers write through one object and flush through another */
	@Override
	public synchronized InputStream getInputStream() {
		if (inputStream == null) {
			inputStream = newInputStream();
		}
		return inputStream;
	}

	private InputStream newInputStream() {
		return new InputStream() {
			@Override
			public int read() throws IOException {
				byte[] one = new byte[1];
				int n = read(one, 0, 1);
				return n < 0 ? -1 : one[0] & 0xff;
			}

			@Override
			public int read(byte[] b, int off, int len) throws IOException {
				if (len == 0) {
					return 0;
				}
				synchronized (readLock) {
					long started = System.currentTimeMillis();
					long failingSince = 0;
					learnLimits();
					while (true) {
						if (!inbox.isEmpty()) {
							byte[] head = inbox.peekFirst();
							int n = Math.min(len, head.length - inboxOffset);
							System.arraycopy(head, inboxOffset, b, off, n);
							inboxOffset += n;
							if (inboxOffset == head.length) {
								inbox.removeFirst();
								inboxOffset = 0;
							}
							return n;
						}
						if (remoteClosed) {
							return -1;
						}
						if (closed) {
							throw new SocketException("Socket closed");
						}
						int timeout = timeoutMillis;
						long left = timeout <= 0 ? Long.MAX_VALUE : timeout - (System.currentTimeMillis() - started);
						if (left <= 0) {
							throw new SocketTimeoutException("Read timed out");
						}
						int wait = hold(left);
						try {
							pollOnce(wait);
							failingSince = 0;
						} catch (IOException e) {
							failingSince = tolerate(e, failingSince);
						}
						if (inbox.isEmpty() && !remoteClosed) {
							rest(wait);
						}
					}
				}
			}

			@Override
			public int available() {
				synchronized (readLock) {
					int total = 0;
					for (byte[] c : inbox) {
						total += c.length;
					}
					return Math.max(0, total - inboxOffset);
				}
			}

			@Override
			public void close() throws IOException {
				HttpPipeSocket.this.close();
			}
		};
	}

	@Override
	public synchronized OutputStream getOutputStream() {
		if (outputStream == null) {
			outputStream = newOutputStream();
		}
		return outputStream;
	}

	private OutputStream newOutputStream() {
		return new OutputStream() {
			private final ByteArrayOutputStream pending = new ByteArrayOutputStream();

			@Override
			public void write(int b) {
				synchronized (writeLock) {
					pending.write(b);
				}
			}

			@Override
			public void write(byte[] b, int off, int len) {
				synchronized (writeLock) {
					pending.write(b, off, len);
				}
			}

			@Override
			public void flush() throws IOException {
				synchronized (writeLock) {
					if (closed) {
						throw new SocketException("Socket closed");
					}
					learnLimits();
					byte[] all = pending.toByteArray();
					pending.reset();
					for (int from = 0; from < all.length; from += chunkBytes) {
						byte[] piece = java.util.Arrays.copyOfRange(all, from, Math.min(all.length, from + chunkBytes));
						send(piece);
					}
				}
			}

			@Override
			public void close() throws IOException {
				HttpPipeSocket.this.close();
			}
		};
	}

	/** One chunk, retried with the same number: the server ignores a repeat, so a lost answer does not duplicate bytes */
	private void send(byte[] piece) throws IOException {
		IOException last = null;
		passed();
		long giveUp = System.currentTimeMillis() + MINUTE * 3 / 2; // longer than the minute of the limits
		for (int attempt = 0; attempt < 4; attempt++) {
			try {
				client.pipePut(token, side, nextSeq, piece);
				nextSeq++;
				synchronized (sent) {
					sentSomething = true;
					sent.notifyAll();
				}
				return;
			} catch (ServerException e) {
				if (e.status() != 429 && e.status() < 500) {
					throw e;
				}
				last = e;
				if (hasToWait(e) && System.currentTimeMillis() < giveUp && !closed) {
					attempt--;
					pause(waitFor(e));
					continue;
				}
			} catch (IOException e) {
				last = e;
			}
			pause(500L * (attempt + 1));
		}
		throw last;
	}

	@Override
	public void setSoTimeout(int timeout) {
		this.timeoutMillis = Math.max(0, timeout);
	}

	@Override
	public int getSoTimeout() {
		return timeoutMillis;
	}

	@Override
	public boolean isConnected() {
		return true;
	}

	@Override
	public boolean isClosed() {
		return closed;
	}

	@Override
	public InetAddress getInetAddress() {
		return null;
	}

	@Override
	public SocketAddress getRemoteSocketAddress() {
		return null;
	}

	@Override
	public synchronized void close() throws IOException {
		if (closed) {
			return;
		}
		closed = true;
		synchronized (sent) {
			sent.notifyAll();
		}
		try {
			client.pipeClose(token, side);
		} catch (IOException e) {
			// the other side finds out when the pipe expires
		}
		super.close();
	}
}
