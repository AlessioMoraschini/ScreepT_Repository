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
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.SecureLink;
import screept.crypter.link.server.HttpPipeSocket;
import screept.crypter.link.server.LinkServerClient;

/**
 * An established SCPT-Link session over a socket. Frames are a 2 byte length and the ciphertext. {@link #receive()}
 * blocks (up to the idle timeout) and {@link #send} may be called from another thread.
 */
public final class LinkConnection implements Closeable {

	/** Without any frame (the app sends a ping every 30 s) the connection is considered dead. */
	public static final int IDLE_TIMEOUT_MILLIS = 90000;
	static final int HANDSHAKE_TIMEOUT_MILLIS = 15000;
	/** Who used an invite waits for the other person to look at it and accept: longer than they are given to answer */
	static final int ACCEPT_TIMEOUT_MILLIS = 150000;

	private final Socket socket;
	private final SecureLink link;
	private final DataInputStream in;
	private final OutputStream out;
	/** False when a relay, a server or a proxy is in between: then the address of the socket is not the one of the contact */
	private volatile boolean direct = true;
	private volatile boolean atServer;

	private LinkConnection(Socket socket, SecureLink link) throws IOException {
		this.socket = socket;
		this.link = link;
		this.in = new DataInputStream(socket.getInputStream());
		this.out = socket.getOutputStream();
	}

	static void writeWire(OutputStream out, byte[] wire) throws IOException {
		out.write(framed(wire));
		out.flush();
	}

	private static byte[] framed(byte[] wire) throws IOException {
		if (wire.length > 65535) {
			throw new IOException("Frame too long");
		}
		byte[] all = new byte[2 + wire.length];
		all[0] = (byte) (wire.length >>> 8);
		all[1] = (byte) wire.length;
		System.arraycopy(wire, 0, all, 2, wire.length);
		return all;
	}

	static byte[] readWire(DataInputStream in) throws IOException {
		int length = in.readUnsignedShort();
		byte[] wire = new byte[length];
		in.readFully(wire);
		return wire;
	}

	/**
	 * Runs the handshake over an open socket, whichever side {@code link} is. Throws, with nothing written back by a
	 * responder that did not recognise the first message.
	 */
	static LinkConnection handshake(Socket socket, SecureLink link) throws IOException, CryptoException {
		socket.setSoTimeout(HANDSHAKE_TIMEOUT_MILLIS);
		DataInputStream in = new DataInputStream(socket.getInputStream());
		OutputStream out = socket.getOutputStream();
		while (!link.handshakeDone()) {
			if (link.isMyTurnToWrite()) {
				writeWire(out, link.write());
			} else {
				link.read(readWire(in));
			}
		}
		socket.setSoTimeout(IDLE_TIMEOUT_MILLIS);
		return new LinkConnection(socket, link);
	}

	LinkConnection indirect() {
		direct = false;
		return this;
	}

	/** It passes through the server, which has only so many */
	LinkConnection atServer() {
		direct = false;
		atServer = true;
		return this;
	}

	boolean isAtServer() {
		return atServer;
	}

	/** What this chat has used of the server today; null when it does not pass there, or the server does not count */
	LinkServerClient.Traffic traffic() throws IOException {
		return socket instanceof HttpPipeSocket ? ((HttpPipeSocket) socket).traffic() : null;
	}

	boolean isDirect() {
		return direct;
	}

	/** Until the other side has accepted us nothing arrives: wait longer than usual */
	void waitingForAcceptance(boolean waiting) throws IOException {
		socket.setSoTimeout(waiting ? ACCEPT_TIMEOUT_MILLIS : IDLE_TIMEOUT_MILLIS);
	}

	public SecureLink session() {
		return link;
	}

	/** IP of the other side as the socket sees it (the relay's, for a connection made through a relay), or null */
	public String remoteHost() {
		java.net.InetAddress address = socket.getInetAddress();
		return address == null ? null : address.getHostAddress();
	}

	public String remoteAddress() {
		return String.valueOf(socket.getRemoteSocketAddress());
	}

	public synchronized void send(int type, byte[] data) throws IOException, CryptoException {
		writeWire(out, link.seal(type, data));
	}

	/** Several frames of the same type that leave together: through the server each departure costs a round trip. Texts wait for them. */
	synchronized void send(int type, List<byte[]> all) throws IOException, CryptoException {
		for (byte[] data : all) {
			out.write(framed(link.seal(type, data)));
		}
		out.flush();
	}

	public void sendText(String text) throws IOException, CryptoException {
		send(SecureLink.TYPE_TEXT, text.getBytes(StandardCharsets.UTF_8));
	}

	/** The next frame; null when the other side closed the connection cleanly. */
	public SecureLink.Frame receive() throws IOException, CryptoException {
		byte[] wire;
		try {
			wire = readWire(in);
		} catch (EOFException closed) {
			return null;
		}
		return link.open(wire);
	}

	@Override
	public void close() throws IOException {
		socket.close();
	}
}
