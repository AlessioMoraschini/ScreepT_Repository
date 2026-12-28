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
	/** New groups that one address may bring in a day */
	static final int MAX_NEW_A_DAY = 40;
	private static final long DAY = 86400000L;
	/** A group nobody asks for: its members have all of it, and bring it again if they come back */
	private static final long UNUSED_MILLIS = 180 * DAY;

	private final File dir;
	private final Map<String, GroupLog> groups = new HashMap<String, GroupLog>();
	private final Map<String, Long> sizes = new HashMap<String, Long>();
	private final Map<String, Long> used = new HashMap<String, Long>();
	private final Map<String, Integer> newToday = new HashMap<String, Integer>();
	private long today;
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
						if (System.currentTimeMillis() - f.lastModified() > UNUSED_MILLIS) {
							f.delete();
						} else {
							load(f);
						}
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
				try {
					in.readFully(raw);
				} catch (java.io.EOFException cut) {
					break; // the PC was switched off while writing: what is whole is good
				}
				blobs.add(raw);
			}
			log.receive(blobs);
		} finally {
			in.close();
		}
		if (log.isCreated()) {
			String key = f.getName().substring(0, 64);
			long size = 0;
			for (GroupEvent e : log.all()) {
				size += e.raw().length;
			}
			keep(key, log, size);
			used.put(key, f.lastModified());
			if (size + 2L * log.size() != f.length()) {
				save(key, log); // without what was cut or written twice: from now on it only grows
			}
		}
	}

	private void keep(String key, GroupLog log, long more) {
		groups.put(key, log);
		Long before = sizes.get(key);
		sizes.put(key, (before == null ? 0 : before) + more);
		bytes += more;
	}

	/** Remembered on disk once a day, as the date of the file */
	private void use(String key) {
		long now = System.currentTimeMillis();
		Long last = used.get(key);
		if (groups.containsKey(key) && (last == null || now - last > DAY)) {
			used.put(key, now);
			new File(dir, key + ".grp").setLastModified(now);
		}
	}

	/** Takes away the groups nobody asked for in a long time */
	private void sweep() {
		long now = System.currentTimeMillis();
		for (String key : new ArrayList<String>(groups.keySet())) {
			Long last = used.get(key);
			if (last != null && now - last > UNUSED_MILLIS && new File(dir, key + ".grp").delete()) {
				groups.remove(key);
				used.remove(key);
				bytes -= sizes.remove(key);
			}
		}
	}

	private boolean mayBringNew(String who) {
		long day = System.currentTimeMillis() / DAY;
		if (day != today) {
			today = day;
			newToday.clear();
			sweep();
		}
		Integer n = newToday.get(who);
		return groups.size() < MAX_GROUPS && (who.isEmpty() || n == null || n < MAX_NEW_A_DAY);
	}

	public synchronized int groupCount() {
		return groups.size();
	}

	/** The holder of a group; creates it (empty) if there is room: it is dropped again if nothing valid arrives */
	public GroupTarget holder(byte[] groupId) {
		return holder(groupId, "");
	}

	/** @param who the address that asks, empty = nobody in particular */
	synchronized GroupTarget holder(final byte[] groupId, final String who) {
		final String key = hex(groupId);
		GroupLog existing = groups.get(key);
		if (existing == null && !mayBringNew(who)) {
			return null;
		}
		use(key);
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
					boolean known = groups.containsKey(key);
					if (!known && !mayBringNew(who)) {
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
					java.util.Set<GroupEvent> old = known ? java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<GroupEvent, Boolean>()) : null;
					if (known) {
						old.addAll(log.all());
					}
					log.receive(room);
					log.dropUnapplied();
					int added = log.size() - before;
					if (log.isCreated()) {
						if (added > 0) {
							List<GroupEvent> fresh = new ArrayList<GroupEvent>();
							long more = 0;
							for (GroupEvent e : log.all()) {
								if (old == null || !old.contains(e)) {
									fresh.add(e);
									more += e.raw().length;
								}
							}
							keep(key, log, more);
							if (known) {
								append(key, fresh);
							} else {
								save(key, log);
								used.put(key, System.currentTimeMillis());
								newToday.merge(who, 1, Integer::sum);
							}
						}
					} else {
						return 0; // not kept
					}
					return Math.max(0, added);
				}
			}
		};
	}

	/** Only what is new is written: a long chat would be written again whole at every message */
	private void append(String key, List<GroupEvent> fresh) throws IOException {
		java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
		DataOutputStream out = new DataOutputStream(all);
		for (GroupEvent e : fresh) {
			byte[] raw = e.raw();
			out.writeShort(raw.length);
			out.write(raw);
		}
		FileOutputStream file = new FileOutputStream(new File(dir, key + ".grp"), true);
		try {
			all.writeTo(file);
		} finally {
			file.close();
		}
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
