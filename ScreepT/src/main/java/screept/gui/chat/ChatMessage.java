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
import java.util.List;

import screept.crypter.link.LinkHistory;
import screept.crypter.link.LinkQuote;

/** One line of a conversation on screen: a text, or a file (maybe an image) that may still be on its way. */
final class ChatMessage {

	final boolean mine;
	final long time;
	/** Changes only for a reaction, see {@link LinkQuote#without} */
	String text;
	/** Null for a text. */
	String fileName;
	/** Its id in the group it belongs to; null in a chat between two */
	String groupLine;
	/** Who wrote it in the group, me too; null in a chat between two */
	String author;
	/** The key of who wrote it in the group */
	String authorId;
	/** The bytes of a file, when they are in memory: see {@link #bytes} */
	volatile byte[] data;
	/** How the line is on the disk, once it is there: a file is read again only when it is needed */
	private volatile LinkHistory.Entry stored;
	/** A file that waits since before this start: its copy in the {@link FileOutbox} */
	volatile java.util.function.Supplier<byte[]> waitingCopy;
	/** Already written to the saved conversation. */
	boolean persisted;
	/** Being written right now. */
	boolean saving;
	/** A write that contained it ended well, told by who writes: {@link #persisted} follows when the screen thread hears of it */
	volatile boolean onDisk;
	/** Typed (or, a file, chosen) while the contact was offline: it leaves when they are back. */
	boolean queued;
	/** Just written: it is not known yet whether it has left or waits */
	boolean leaving;
	/** A file of a saved chat that waits: its name in the {@link FileOutbox} */
	String waitingId;
	/** How many times this file left and did not arrive */
	int tries;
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

	/** How the quotes and the reactions read a line */
	static final LinkQuote.Lines<ChatMessage> VIEW = new LinkQuote.Lines<ChatMessage>() {
		@Override
		public boolean mine(ChatMessage m) {
			return m.mine;
		}

		@Override
		public String author(ChatMessage m) {
			return m.author;
		}

		@Override
		public String text(ChatMessage m) {
			return m.text;
		}

		@Override
		public String file(ChatMessage m) {
			return m.fileName;
		}

		@Override
		public String who(ChatMessage m) {
			return m.authorId == null ? m.author : m.authorId;
		}
	};

	/** What leaves when the user writes {@code text}, answering to {@code to} or to nobody (null) */
	static String compose(List<ChatMessage> lines, ChatMessage to, String text) {
		return to == null || !lines.contains(to) ? LinkQuote.typed(text) : LinkQuote.reply(lines, VIEW, to, text);
	}

	/** What leaves when an emoji is put under a message: the same one again takes it back. Null when the message is not there any more */
	static String react(List<ChatMessage> lines, ChatMessage to, String emoji) {
		if (!lines.contains(to)) {
			return null;
		}
		String now = emoji;
		for (LinkQuote.Reaction<ChatMessage> r : LinkQuote.fold(lines, VIEW).reactions(to)) {
			if (r.mine && r.emoji.equals(emoji)) {
				now = LinkQuote.NONE;
			}
		}
		return LinkQuote.reaction(lines, VIEW, to, now);
	}

	/** What is copied: the answer without the quote, unless it is not the quote of anything (commands, a mail) */
	static String words(List<ChatMessage> lines, ChatMessage here, ChatMessage m) {
		return here != null && LinkQuote.fold(lines, VIEW).quoted.get(here) != null ? LinkQuote.body(m.text) : m.text;
	}

	/** A reaction to a message that is not here (any more): nothing of it is shown */
	static boolean saysNothing(List<ChatMessage> lines, ChatMessage m) {
		return LinkQuote.saysNothing(lines, VIEW, m);
	}

	static ChatMessage of(LinkHistory.Entry e) {
		ChatMessage m = new ChatMessage(e.mine, e.time, e.text, e.fileName);
		m.stored = e;
		m.total = e.size;
		m.done = m.total;
		m.persisted = true;
		return m;
	}

	boolean isFile() {
		return fileName != null;
	}

	/** The file is here, in memory or on the disk */
	boolean hasData() {
		LinkHistory.Entry e = stored;
		return data != null || waitingCopy != null || e != null && e.hasBytes();
	}

	/** The file, maybe read from the disk now: not on the window thread. Null when it is gone */
	byte[] bytes() {
		byte[] here = data;
		java.util.function.Supplier<byte[]> copy = waitingCopy;
		LinkHistory.Entry e = stored;
		return here != null ? here : copy != null ? copy.get() : e == null ? null : e.bytes();
	}

	long size() {
		byte[] here = data;
		return here == null ? total : here.length;
	}

	/** It is in the saved conversation: the bytes do not have to stay in memory */
	void stored(LinkHistory.Entry e) {
		stored = e;
		persisted = true;
		onDisk = true;
		if (e.hasBytes()) {
			total = e.size;
			data = null;
			waitingCopy = null;
		}
	}

	void change(String newText) {
		text = newText;
		stored = null;
		persisted = false;
	}

	/** What tells who wrote this line that it was read: the same on both sides, also on Android */
	String readMark() {
		return screept.crypter.link.LinkSessionManager.readMark(isFile() ? "file:" + size() : text);
	}

	/** What names this line when the contact is asked to delete it: the same on both sides */
	String deleteName() {
		return isFile() ? screept.crypter.link.LinkFiles.deleteMark(fileName, size()) : text;
	}

	/** Part of the saved conversation only when whole and not failed. */
	boolean saveable() {
		return !persisted && !saving && belongs();
	}

	/** It has its place in the saved conversation, already written or not */
	boolean belongs() {
		return !transferring && error == null && (!isFile() || !queued && (stored != null || hasData()));
	}

	/** Can read the file from the disk */
	LinkHistory.Entry toEntry() {
		LinkHistory.Entry e = stored;
		return e != null ? e : new LinkHistory.Entry(mine, time, text, fileName, isFile() ? bytes() : null);
	}

	/** What to show in the list of contacts under the name; empty for a reaction taken back. */
	String preview() {
		if (isFile()) {
			return "\uD83D\uDCCE " + fileName;
		}
		StringBuilder plain = new StringBuilder();
		for (ChatMarkdown.Run r : ChatMarkdown.parse(LinkQuote.preview(text))) {
			plain.append(r.text);
		}
		return plain.toString().replace('\n', ' ');
	}
}
