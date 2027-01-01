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

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Takes out of a video (MP4, MOV, 3GP) what tells who made it, where, when and with what. Nothing is moved and nothing is encoded
 * again: what must not leave is overwritten with zeros where it is, and marked as free space, so the pictures and the sound stay
 * the same to the byte. Only the tracks with pictures and sound are kept: phones, cameras and drones write the places and the
 * movements in tracks of their own, some even as subtitles.
 */
public final class LinkVideo {

	private static final Set<String> TOP = set("ftyp moov mdat moof mfra sidx ssix styp free");
	private static final Set<String> INSIDE = set("moov trak mdia minf stbl edts dinf mvex moof traf mfra");
	private static final Set<String> DROPPED = set("udta meta uuid tref free skip wide");
	private static final Set<String> TRACKS = set("vide soun");
	private static final int MAX_DEPTH = 12;

	private final byte[] d;

	private LinkVideo(byte[] d) {
		this.d = d;
	}

	private static Set<String> set(String words) {
		return new HashSet<String>(Arrays.asList(words.split(" ")));
	}

	/** True when it is one of these files, whatever its name says */
	public static boolean isVideo(byte[] file) {
		return file.length > 16 && ("ftyp".equals(name(file, 4)) || "moov".equals(name(file, 4)) || "wide".equals(name(file, 4)) || "mdat".equals(name(file, 4)));
	}

	/** @return a copy without metadata, or null when this file is not understood: then nothing can be promised about it */
	public static byte[] clean(byte[] file) {
		if (!isVideo(file)) {
			return null;
		}
		LinkVideo v = new LinkVideo(file.clone());
		try {
			boolean film = false;
			boolean pieces = false;
			for (long at = 0; at < v.d.length;) {
				long end = v.end(at, v.d.length);
				String name = name(v.d, (int) at + 4);
				film |= "moov".equals(name);
				pieces |= "moof".equals(name);
				at = end;
			}
			if (!film) {
				return null;
			}
			for (long at = 0; at < v.d.length;) {
				long end = v.end(at, v.d.length);
				String name = name(v.d, (int) at + 4);
				if (!TOP.contains(name) || "free".equals(name)) {
					v.drop(at, end);
				} else if (INSIDE.contains(name)) {
					v.inside(v.body(at), end, pieces, 1);
				}
				at = end;
			}
			return v.d;
		} catch (IllegalArgumentException | IndexOutOfBoundsException damaged) {
			return null;
		}
	}

	private void inside(long from, long to, boolean pieces, int depth) {
		if (depth > MAX_DEPTH) {
			throw new IllegalArgumentException("too deep");
		}
		for (long at = from; at < to;) {
			if (to - at == 4 && u32(at) == 0) {
				return; // QuickTime ends some lists so
			}
			long end = end(at, to);
			long body = body(at);
			String name = name(d, (int) at + 4);
			if (DROPPED.contains(name)) {
				drop(at, end);
			} else if ("trak".equals(name) && !TRACKS.contains(kind(body, end))) {
				if (pieces) {
					throw new IllegalArgumentException("its samples cannot be found");
				}
				wipeSamples(body, end);
				drop(at, end);
			} else if ("mvhd".equals(name) || "tkhd".equals(name) || "mdhd".equals(name)) {
				zero(body + 4, body + 4 + (d[(int) body] == 1 ? 16 : 8)); // when it was made and changed
			} else if ("hdlr".equals(name)) {
				zero(Math.min(body + 12, end), Math.min(body + 24, end)); // QuickTime: the maker
				zero(Math.min(body + 24, end), end); // a name such as "Core Media Video"
			} else if ("stsd".equals(name)) {
				descriptions(body, end);
			} else if (INSIDE.contains(name)) {
				inside(body, end, pieces, depth + 1);
			}
			at = end;
		}
	}

	/** The name of the encoder, written in the description of the pictures */
	private void descriptions(long body, long end) {
		for (long at = body + 8; at < end;) {
			long next = end(at, end);
			String name = name(d, (int) at + 4);
			if (next - at >= 86 && set("avc1 avc2 avc3 hvc1 hev1 dvh1 dvhe mp4v s263 vp08 vp09 av01 apcn apch encv").contains(name)) {
				zero(at + 20, at + 24); // the maker
				zero(at + 50, at + 82);
			}
			at = next;
		}
	}

	/** "vide", "soun"...: what a track is */
	private String kind(long from, long to) {
		long mdia = find(from, to, "mdia");
		long hdlr = mdia < 0 ? -1 : find(body(mdia), end(mdia, to), "hdlr");
		return hdlr < 0 ? "" : name(d, (int) body(hdlr) + 8);
	}

	private long find(long from, long to, String name) {
		for (long at = from; at + 8 <= to; at = end(at, to)) {
			if (name.equals(name(d, (int) at + 4))) {
				return at;
			}
		}
		return -1;
	}

	/** What a track says is not in the track but among the pictures: where, only its tables know */
	private void wipeSamples(long from, long to) {
		long table = from;
		long end = to;
		for (String name : new String[] { "mdia", "minf", "stbl" }) {
			long at = find(table, end, name);
			if (at < 0) {
				return;
			}
			end = end(at, end);
			table = body(at);
		}
		long sizes = find(table, end, "stsz");
		long groups = find(table, end, "stsc");
		long places = find(table, end, "stco");
		boolean wide = places < 0;
		if (wide) {
			places = find(table, end, "co64");
		}
		if (sizes < 0 || groups < 0 || places < 0) {
			throw new IllegalArgumentException("its samples cannot be found");
		}
		sizes = body(sizes);
		groups = body(groups);
		places = body(places);
		long equal = u32(sizes + 4);
		long samples = u32(sizes + 8);
		long runs = u32(groups + 4);
		long chunks = u32(places + 4);
		long sample = 0;
		long run = 0;
		for (long chunk = 0; chunk < chunks && sample < samples; chunk++) {
			while (run + 1 < runs && u32(groups + 8 + (run + 1) * 12) <= chunk + 1) {
				run++;
			}
			long at = wide ? u32(places + 8 + chunk * 8) << 32 | u32(places + 12 + chunk * 8) : u32(places + 8 + chunk * 4);
			for (long n = u32(groups + 12 + run * 12); n > 0 && sample < samples; n--, sample++) {
				long size = equal != 0 ? equal : u32(sizes + 12 + sample * 4);
				zero(at, at + size);
				at += size;
			}
		}
	}

	// ------------------------------------------------------------------------------------------------ boxes

	private void drop(long at, long end) {
		zero(body(at), end);
		System.arraycopy("free".getBytes(StandardCharsets.US_ASCII), 0, d, (int) at + 4, 4);
	}

	private void zero(long from, long to) {
		if (from < 0 || to > d.length || from > to) {
			throw new IllegalArgumentException("out of the file");
		}
		Arrays.fill(d, (int) from, (int) to, (byte) 0);
	}

	private long body(long at) {
		return at + (u32(at) == 1 ? 16 : 8);
	}

	private long end(long at, long to) {
		long size = u32(at);
		if (size == 1) {
			size = u32(at + 8) << 32 | u32(at + 12);
			if (size < 16) {
				throw new IllegalArgumentException("damaged");
			}
		} else if (size == 0) {
			size = to - at; // up to the end
		}
		if (size < 8 || size > to - at) {
			throw new IllegalArgumentException("damaged");
		}
		return at + size;
	}

	private long u32(long at) {
		int i = (int) at;
		return (d[i] & 0xffL) << 24 | (d[i + 1] & 0xff) << 16 | (d[i + 2] & 0xff) << 8 | d[i + 3] & 0xff;
	}

	private static String name(byte[] d, int at) {
		return new String(d, at, 4, StandardCharsets.ISO_8859_1);
	}
}
