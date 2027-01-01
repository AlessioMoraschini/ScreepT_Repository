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
package screept.gui.chat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.Identity;
import screept.crypter.engine.SecureLink;

/**
 * The files of the saved chats that wait for their contact, each in a sealed file of its own: they leave also after the chat was closed
 * and opened. One thread at a time.
 */
final class FileOutbox {

	private static final String PREFIX = "link_chat_waiting_";
	private static final String SUFFIX = ".blob";

	/** A file that waits, and for whom */
	static final class Waiting {
		final String contactId;
		final ChatMessage message;

		Waiting(String contactId, ChatMessage message) {
			this.contactId = contactId;
			this.message = message;
		}
	}

	private final File dir;
	private final byte[] key;
	/** What is on the disk and is ours: what was sealed with another key is never touched */
	private final Set<String> kept = new HashSet<String>();

	FileOutbox(File dir, Identity me) {
		this.dir = dir;
		this.key = SecureLink.historyKey(me);
	}

	synchronized List<Waiting> load() {
		List<Waiting> out = new ArrayList<Waiting>();
		File[] all = dir.listFiles();
		for (File f : all == null ? new File[0] : all) {
			String n = f.getName();
			if (n.startsWith(PREFIX) && n.endsWith(".tmp")) {
				f.delete(); // half written when ScreepT was stopped
			}
			if (!n.startsWith(PREFIX) || !n.endsWith(SUFFIX)) {
				continue;
			}
			try {
				byte[] plain = SecureLink.openLocal(key, Files.readAllBytes(f.toPath()));
				DataInputStream in = new DataInputStream(new ByteArrayInputStream(plain));
				String contact = in.readUTF();
				ChatMessage m = new ChatMessage(true, in.readLong(), "", in.readUTF());
				m.total = in.available();
				m.queued = true;
				m.waitingId = n.substring(PREFIX.length(), n.length() - SUFFIX.length());
				m.waitingCopy = () -> read(f);
				kept.add(m.waitingId);
				out.add(new Waiting(contact, m));
			} catch (IOException | CryptoException | OutOfMemoryError e) {
				// of another key, or damaged
			}
		}
		out.sort((a, b) -> Long.compare(a.message.time, b.message.time));
		return out;
	}

	/** The bytes of a file that waits; null when it is not there any more */
	private byte[] read(File f) {
		try {
			DataInputStream in = new DataInputStream(new ByteArrayInputStream(SecureLink.openLocal(key, Files.readAllBytes(f.toPath()))));
			in.readUTF();
			in.readLong();
			in.readUTF();
			byte[] data = new byte[in.available()];
			in.readFully(data);
			return data;
		} catch (IOException | CryptoException e) {
			return null;
		}
	}

	/** Makes the disk as it has to be: these files and no other. By the id of each one */
	synchronized void keep(Map<String, Waiting> wanted) throws IOException, CryptoException {
		for (String id : new ArrayList<String>(kept)) {
			if (!wanted.containsKey(id) && (file(id).delete() || !file(id).exists())) {
				kept.remove(id);
			}
		}
		for (Map.Entry<String, Waiting> e : wanted.entrySet()) {
			byte[] data = kept.contains(e.getKey()) ? null : e.getValue().message.bytes();
			if (data == null) {
				continue;
			}
			ByteArrayOutputStream plain = new ByteArrayOutputStream(data.length + 300);
			DataOutputStream out = new DataOutputStream(plain);
			out.writeUTF(e.getValue().contactId);
			out.writeLong(e.getValue().message.time);
			out.writeUTF(e.getValue().message.fileName);
			out.write(data);
			File tmp = new File(dir, PREFIX + e.getKey() + ".tmp");
			Files.write(tmp.toPath(), SecureLink.sealLocal(key, plain.toByteArray()));
			Files.move(tmp.toPath(), file(e.getKey()).toPath(), StandardCopyOption.ATOMIC_MOVE);
			kept.add(e.getKey());
		}
	}

	private File file(String id) {
		return new File(dir, PREFIX + id + SUFFIX);
	}
}
