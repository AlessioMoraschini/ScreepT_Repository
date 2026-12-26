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

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import screept.crypter.group.GroupEvent;
import screept.crypter.group.GroupLog;
import screept.crypter.group.GroupTarget;

/**
 * The events of many groups, kept for members who are never online together. It holds no key and reads nothing: it only keeps the
 * events that are valid for their group (the rules need no secret), up to limits, and hands them to whoever asks. It does see which
 * groups exist, how many events and when, and the addresses that connect.
 */
public final class RelayStore {

	public static final int MAX_GROUPS = 500;
	public static final int MAX_EVENTS_PER_GROUP = 20000;

	private final File dir;
	private final Map<String, GroupLog> groups = new HashMap<String, GroupLog>();
	private final Map<String, Long> sizes = new HashMap<String, Long>();
	/** Everything is kept in memory: past this size the relay takes nothing new instead of stopping for everybody */
	private final long maxBytes;
	private long bytes;

	public RelayStore(File dir) throws IOException {
		this(dir, Runtime.getRuntime().maxMemory() / 5);
	}

	RelayStore(File dir, long maxBytes) throws IOException {
		this.maxBytes = maxBytes;
		this.dir = dir;
		if (!dir.isDirectory() && !dir.mkdirs()) {
			throw new IOException("Cannot create " + dir);
		}
		File[] files = dir.listFiles();
		if (files != null) {
			for (File f : files) {
				if (f.getName().endsWith(".grp") && f.getName().length() == 68) {
					try {
						load(f);
					} catch (IOException e) {
						// a damaged file: that group starts again from what members send
					}
				}
			}
		}
	}

	private void load(File f) throws IOException {
		byte[] id = fromHex(f.getName().substring(0, 64));
		GroupLog log = new GroupLog(id);
		DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(new FileInputStream(f)));
		try {
			List<byte[]> blobs = new ArrayList<byte[]>();
			while (true) {
				int length;
				try {
					length = in.readUnsignedShort();
				} catch (java.io.EOFException e) {
					break;
				}
				byte[] raw = new byte[length];
				in.readFully(raw);
				blobs.add(raw);
			}
			log.receive(blobs);
		} finally {
			in.close();
		}
		if (log.isCreated()) {
			keep(f.getName().substring(0, 64), log);
		}
	}

	private void keep(String key, GroupLog log) {
		groups.put(key, log);
		long now = 0;
		for (GroupEvent e : log.all()) {
			now += e.raw().length;
		}
		Long before = sizes.put(key, now);
		bytes += now - (before == null ? 0 : before);
	}

	public synchronized int groupCount() {
		return groups.size();
	}

	/** The holder of a group; creates it (empty) if there is room: it is dropped again if nothing valid arrives */
	public synchronized GroupTarget holder(final byte[] groupId) {
		final String key = hex(groupId);
		GroupLog existing = groups.get(key);
		if (existing == null && groups.size() >= MAX_GROUPS) {
			return null;
		}
		final GroupLog fresh = existing != null ? existing : new GroupLog(groupId);
		return new GroupTarget() {
			/** Two members can bring the same new group together: the second one adds to what the first one left */
			private GroupLog log() {
				synchronized (RelayStore.this) {
					GroupLog kept = groups.get(key);
					return kept != null ? kept : fresh;
				}
			}

			@Override
			public byte[] have() {
				return log().have();
			}

			@Override
			public List<byte[]> missingFor(byte[] theirHave) {
				return log().missingFor(theirHave);
			}

			@Override
			public int receive(List<byte[]> blobs) throws IOException {
				synchronized (RelayStore.this) {
					GroupLog log = log();
					if (!groups.containsKey(key) && groups.size() >= MAX_GROUPS) {
						return 0;
					}
					int before = log.size();
					List<byte[]> room = new ArrayList<byte[]>();
					long free = maxBytes - bytes;
					for (byte[] blob : blobs) {
						free -= blob.length;
						if (free < 0 || room.size() + before >= MAX_EVENTS_PER_GROUP) {
							break;
						}
						room.add(blob);
					}
					log.receive(room);
					log.dropUnapplied();
					int added = log.size() - before;
					if (log.isCreated()) {
						keep(key, log);
						if (added > 0) {
							save(key, log);
						}
					} else {
						return 0; // not kept
					}
					return Math.max(0, added);
				}
			}
		};
	}

	private void save(String key, GroupLog log) throws IOException {
		File tmp = new File(dir, key + ".tmp");
		DataOutputStream out = new DataOutputStream(new java.io.BufferedOutputStream(new FileOutputStream(tmp)));
		try {
			List<GroupEvent> all = new ArrayList<GroupEvent>(log.all());
			Collections.sort(all, new java.util.Comparator<GroupEvent>() {
				@Override
				public int compare(GroupEvent a, GroupEvent b) {
					return a.idHex().compareTo(b.idHex());
				}
			});
			for (GroupEvent e : all) {
				byte[] raw = e.raw();
				out.writeShort(raw.length);
				out.write(raw);
			}
		} finally {
			out.close();
		}
		java.nio.file.Files.move(tmp.toPath(), new File(dir, key + ".grp").toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
	}

	private static String hex(byte[] b) {
		StringBuilder sb = new StringBuilder();
		for (byte x : b) {
			sb.append(String.format("%02x", x & 0xff));
		}
		return sb.toString();
	}

	private static byte[] fromHex(String s) {
		byte[] out = new byte[s.length() / 2];
		for (int i = 0; i < out.length; i++) {
			out[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
		}
		return out;
	}
}
