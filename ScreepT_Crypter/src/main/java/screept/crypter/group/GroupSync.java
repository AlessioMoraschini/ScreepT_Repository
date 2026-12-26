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
package screept.crypter.group;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import screept.crypter.engine.CryptoException;

/**
 * The conversation two holders of a group have when they meet, on any pipe that carries frames (an SCPT-Link session between
 * members, a TCP connection to a relay). Each frame: kind, group id, body.
 * <ul>
 * <li>HAVE: "this is what I have" (in parts: an id prefix is 8 bytes); the flag says whether I also want yours.</li>
 * <li>EVENT, END: the events you lack, then the end of the batch (they are taken together, once).</li>
 * <li>JOIN: a candidate hands its request to the member who invites it.</li>
 * </ul>
 * News go on: whoever learns something new tells the others it is connected to ({@link #hello}), so they reach members the author
 * never met.
 */
public final class GroupSync {

	public static final int HAVE = 1;
	public static final int EVENT = 2;
	public static final int END = 3;
	public static final int JOIN = 4;
	/** Id prefixes per HAVE part: 1900 * 8 bytes fit a link frame */
	static final int PREFIXES_PER_PART = 1900;
	static final int MAX_EVENTS_PER_ROUND = 20000;

	/** Bytes one connection may leave here before its batch is complete: more is somebody filling the memory */
	static final long MAX_PENDING_BYTES = Math.max(4L << 20, Math.min(64L << 20, Runtime.getRuntime().maxMemory() / 8));
	/** What an entry costs besides its bytes */
	private static final int ENTRY_COST = 64;

	/** Where frames go */
	public interface Out {
		void send(byte[] frame) throws IOException;
	}

	public interface Lookup {
		/** The holder of that group, or null if we are not in it (or must not say) */
		GroupTarget find(byte[] groupId);
	}

	public interface Listener {
		/** Events arrived for a group ({@code added} of them were new) */
		void received(byte[] groupId, int added);

		/** A candidate handed a join request */
		void joinRequest(byte[] groupId, byte[] request);
	}

	private final Out out;
	private final Lookup lookup;
	private final Listener listener;
	private final Map<String, ByteArrayOutputStream> haveParts = new HashMap<String, ByteArrayOutputStream>();
	private final Map<String, List<byte[]>> batch = new HashMap<String, List<byte[]>>();
	private long batchBytes;
	private long haveBytes;

	public GroupSync(Out out, Lookup lookup, Listener listener) {
		this.out = out;
		this.lookup = lookup;
		this.listener = listener;
	}

	/** Tells the other side what we have for a group; {@code wantBack}: and asks for what we lack */
	public void hello(byte[] groupId, boolean wantBack) throws IOException {
		GroupTarget target = lookup.find(groupId);
		if (target != null) {
			sendHave(groupId, target.have(), wantBack);
		}
	}

	public void sendJoin(byte[] groupId, byte[] request) throws IOException {
		out.send(frame(JOIN, groupId, request));
	}

	private void sendHave(byte[] groupId, byte[] have, boolean wantBack) throws IOException {
		int parts = Math.max(1, (have.length / GroupLog.PREFIX + PREFIXES_PER_PART - 1) / PREFIXES_PER_PART);
		for (int i = 0; i < parts; i++) {
			int from = i * PREFIXES_PER_PART * GroupLog.PREFIX;
			int to = Math.min(have.length, from + PREFIXES_PER_PART * GroupLog.PREFIX);
			byte[] body = new byte[5 + to - from];
			body[0] = (byte) (wantBack ? 1 : 0);
			body[1] = (byte) (i >>> 8);
			body[2] = (byte) i;
			body[3] = (byte) (parts >>> 8);
			body[4] = (byte) parts;
			System.arraycopy(have, from, body, 5, to - from);
			out.send(frame(HAVE, groupId, body));
		}
	}

	/** Handles one frame; garbage is ignored, a broken pipe is the caller's problem */
	public void onFrame(byte[] data) throws IOException, CryptoException {
		if (data == null || data.length < 33) {
			return;
		}
		int kind = data[0] & 0xff;
		byte[] groupId = Arrays.copyOfRange(data, 1, 33);
		byte[] body = Arrays.copyOfRange(data, 33, data.length);
		String key = Hex.of(groupId);
		switch (kind) {
		case HAVE:
			onHave(key, groupId, body);
			break;
		case EVENT:
			synchronized (batch) {
				List<byte[]> list = batch.get(key);
				if (list == null) {
					list = new ArrayList<byte[]>();
					batch.put(key, list);
				}
				if (list.size() < MAX_EVENTS_PER_ROUND) {
					batchBytes = room(batchBytes, body.length);
					list.add(body);
				}
			}
			break;
		case END:
			onEnd(key, groupId);
			break;
		case JOIN:
			listener.joinRequest(groupId, body);
			break;
		default:
			break;
		}
	}

	private static long room(long pending, int more) throws IOException {
		if (pending + more + ENTRY_COST > MAX_PENDING_BYTES) {
			throw new IOException("Too much data without an end");
		}
		return pending + more + ENTRY_COST;
	}

	private void onHave(String key, byte[] groupId, byte[] body) throws IOException {
		if (body.length < 5) {
			return;
		}
		boolean wantBack = body[0] == 1;
		int index = ((body[1] & 0xff) << 8) | (body[2] & 0xff);
		int total = ((body[3] & 0xff) << 8) | (body[4] & 0xff);
		ByteArrayOutputStream parts;
		synchronized (haveParts) {
			parts = haveParts.get(key);
			if (index == 0 || parts == null) {
				parts = new ByteArrayOutputStream();
				haveParts.put(key, parts);
			}
			haveBytes = room(haveBytes, body.length);
			parts.write(body, 5, body.length - 5);
			if (index != total - 1) {
				return;
			}
			haveParts.remove(key);
			if (haveParts.isEmpty()) {
				haveBytes = 0;
			}
		}
		GroupTarget target = lookup.find(groupId);
		if (target == null) {
			return;
		}
		List<byte[]> missing = target.missingFor(parts.toByteArray());
		for (int i = 0; i < missing.size() && i < MAX_EVENTS_PER_ROUND; i++) {
			out.send(frame(EVENT, groupId, missing.get(i)));
		}
		out.send(frame(END, groupId, new byte[0]));
		if (wantBack) {
			sendHave(groupId, target.have(), false);
		}
	}

	private void onEnd(String key, byte[] groupId) throws IOException, CryptoException {
		List<byte[]> events;
		synchronized (batch) {
			events = batch.remove(key);
			if (events != null) {
				for (byte[] event : events) {
					batchBytes -= event.length + ENTRY_COST;
				}
			}
		}
		GroupTarget target = lookup.find(groupId);
		if (events == null || target == null) {
			return;
		}
		int added = target.receive(events);
		if (added > 0) {
			listener.received(groupId, added);
		}
	}

	private static byte[] frame(int kind, byte[] groupId, byte[] body) {
		byte[] out = new byte[33 + body.length];
		out[0] = (byte) kind;
		System.arraycopy(groupId, 0, out, 1, 32);
		System.arraycopy(body, 0, out, 33, body.length);
		return out;
	}
}
