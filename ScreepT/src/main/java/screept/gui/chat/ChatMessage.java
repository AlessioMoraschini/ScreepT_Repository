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

import java.awt.image.BufferedImage;

import screept.crypter.link.LinkHistory;

/** One line of a conversation on screen: a text, or a file (maybe an image) that may still be on its way. */
final class ChatMessage {

	final boolean mine;
	final long time;
	final String text;
	/** Null for a text. */
	final String fileName;
	/** Its id in the group it belongs to; null in a chat between two */
	String groupLine;
	volatile byte[] data;
	/** Already written to the saved conversation. */
	boolean persisted;
	/** Being written right now. */
	boolean saving;
	/** Typed while the contact was offline: it leaves when they are back. */
	boolean queued;
	/** Left at the server: the contact finds it as soon as it opens the chat */
	boolean atServer;
	/** Mine, and the contact had it on the screen */
	boolean read;
	volatile boolean transferring;
	volatile long done;
	volatile long total;
	/** An {@code LinkFiles.ERR_*} code, or a sentence, when the file did not arrive or leave. */
	volatile String error;
	volatile BufferedImage thumb;
	volatile boolean decodeStarted;
	/** One repaint at a time while the progress changes quickly. */
	final java.util.concurrent.atomic.AtomicBoolean repaintPending = new java.util.concurrent.atomic.AtomicBoolean();

	ChatMessage(boolean mine, long time, String text, String fileName) {
		this.mine = mine;
		this.time = time;
		this.text = text == null ? "" : text;
		this.fileName = fileName;
	}

	static ChatMessage of(LinkHistory.Entry e) {
		ChatMessage m = new ChatMessage(e.mine, e.time, e.text, e.fileName);
		m.data = e.data;
		m.total = e.data == null ? 0 : e.data.length;
		m.done = m.total;
		m.persisted = true;
		return m;
	}

	boolean isFile() {
		return fileName != null;
	}

	/** What tells who wrote this line that it was read: the same on both sides, also on Android */
	String readMark() {
		return screept.crypter.link.LinkSessionManager.readMark(isFile() ? "file:" + (data == null ? total : data.length) : text);
	}

	/** What names this line when the contact is asked to delete it: the same on both sides */
	String deleteName() {
		return isFile() ? screept.crypter.link.LinkFiles.deleteMark(fileName, data == null ? total : data.length) : text;
	}

	/** Part of the saved conversation only when whole and not failed. */
	boolean saveable() {
		return !persisted && !saving && !transferring && error == null && (!isFile() || data != null);
	}

	LinkHistory.Entry toEntry() {
		return new LinkHistory.Entry(mine, time, text, fileName, data);
	}

	/** What to show in the list of contacts under the name. */
	String preview() {
		if (isFile()) {
			return "\uD83D\uDCCE " + fileName;
		}
		StringBuilder plain = new StringBuilder();
		for (ChatMarkdown.Run r : ChatMarkdown.parse(text)) {
			plain.append(r.text);
		}
		return plain.toString().replace('\n', ' ');
	}
}
