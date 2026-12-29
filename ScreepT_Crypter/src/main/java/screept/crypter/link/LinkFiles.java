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
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;

/**
 * Files in the chat: the wire form (a META frame, then CHUNK frames, all sealed by the session like any message) and the
 * rules the receiver applies. The name sent by the other side is never used as a path: it is only a label, cleaned here.
 */
public final class LinkFiles {

	/** Feature level announced in the CAPS frame: 1 = files and "is typing". */
	public static final int LEVEL = 2;
	/** From this level on files and "is typing" work. */
	public static final int LEVEL_FILES = 1;
	/** From this level on the texts that arrive are confirmed ({@code SecureLink.TYPE_ACK}). */
	static final int LEVEL_ACK = 2;
	public static final long MAX_FILE_BYTES = 50L * 1024 * 1024;
	/** Files a contact may be sending to us at the same time. */
	public static final int MAX_INCOMING = 2;
	/** Bytes of file in one frame (a frame carries 16381 bytes at most, 4 are the id). */
	static final int CHUNK = 16000;
	static final int MAX_NAME = 120;

	public static final String ERR_TOO_BIG = "too_big";
	public static final String ERR_BUSY = "busy";
	public static final String ERR_DAMAGED = "damaged";
	public static final String ERR_INTERRUPTED = "interrupted";
	public static final String ERR_OFFLINE = "offline";
	public static final String ERR_OLD_PEER = "old_peer";

	/** What the META frame says. */
	static final class Meta {
		final int id;
		final long size;
		final byte[] sha256;
		final String name;

		Meta(int id, long size, byte[] sha256, String name) {
			this.id = id;
			this.size = size;
			this.sha256 = sha256;
			this.name = name;
		}
	}

	private LinkFiles() {
	}

	static byte[] meta(int id, long size, byte[] sha256, String name) {
		byte[] n = name.getBytes(StandardCharsets.UTF_8);
		ByteBuffer b = ByteBuffer.allocate(4 + 8 + 32 + Math.min(n.length, 400));
		b.putInt(id).putLong(size).put(sha256).put(n, 0, Math.min(n.length, 400));
		return b.array();
	}

	static Meta parseMeta(byte[] data) throws IOException {
		if (data.length < 4 + 8 + 32) {
			throw new IOException("Damaged file header");
		}
		ByteBuffer b = ByteBuffer.wrap(data);
		int id = b.getInt();
		long size = b.getLong();
		byte[] sha = new byte[32];
		b.get(sha);
		byte[] n = new byte[b.remaining()];
		b.get(n);
		return new Meta(id, size, sha, safeName(new String(n, StandardCharsets.UTF_8)));
	}

	static byte[] chunk(int id, byte[] source, int offset, int length) {
		byte[] out = new byte[4 + length];
		out[0] = (byte) (id >>> 24);
		out[1] = (byte) (id >>> 16);
		out[2] = (byte) (id >>> 8);
		out[3] = (byte) id;
		System.arraycopy(source, offset, out, 4, length);
		return out;
	}

	static int chunkId(byte[] frame) {
		return frame.length < 4 ? 0 : ByteBuffer.wrap(frame).getInt();
	}

	/** Names a file in a "delete" request, see {@link LinkSessionManager#sendDelete}: no text can be mistaken for it by chance */
	public static String deleteMark(String name, long size) {
		return "screept:file:" + size + ":" + safeName(name);
	}

	/** A name that is safe to show and to propose as a file name: no folders, no control or reserved characters, bounded. */
	public static String safeName(String raw) {
		String s = raw == null ? "" : raw;
		int slash = Math.max(s.lastIndexOf('/'), s.lastIndexOf('\\'));
		s = s.substring(slash + 1);
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < s.length(); i++) {
			char c = s.charAt(i);
			boolean bad = c < ' ' || c == 0x7f || "<>:\"|?*".indexOf(c) >= 0 || (c >= '\u202a' && c <= '\u202e') || (c >= '\u2066' && c <= '\u2069');
			sb.append(bad ? '_' : c);
		}
		s = sb.toString().trim();
		while (s.startsWith(".")) {
			s = s.substring(1);
		}
		while (s.endsWith(".") || s.endsWith(" ")) {
			s = s.substring(0, s.length() - 1);
		}
		if (s.length() > MAX_NAME) {
			int dot = s.lastIndexOf('.');
			String ext = dot > 0 && s.length() - dot <= 12 ? s.substring(dot) : "";
			s = s.substring(0, MAX_NAME - ext.length()) + ext;
		}
		String stem = s.contains(".") ? s.substring(0, s.indexOf('.')) : s;
		if (Arrays.asList("CON", "PRN", "AUX", "NUL", "COM1", "COM2", "COM3", "COM4", "LPT1", "LPT2", "LPT3").contains(stem.toUpperCase(Locale.ROOT))) {
			s = "_" + s;
		}
		return s.isEmpty() ? "file" : s;
	}
}
