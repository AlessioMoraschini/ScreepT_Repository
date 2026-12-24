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

import screept.crypter.link.LinkContact;

/** One line of the list of chats: a person or a group. What is shown is worked out when something changes, not at every paint. */
final class ChatItem {

	/** Null for a group */
	final LinkContact contact;
	/** Null for a person */
	final String groupId;
	String title = "";
	String preview = "";
	/** The last message, or the last time the person was there: the most recent chat goes first */
	long time;
	int unread;
	/** Somebody waits for an answer of the user (a request to join, a vote) */
	boolean asks;
	/** Kept on top of the list */
	boolean favourite;

	ChatItem(LinkContact contact) {
		this.contact = contact;
		this.groupId = null;
	}

	ChatItem(String groupId) {
		this.contact = null;
		this.groupId = groupId;
	}

	boolean isGroup() {
		return groupId != null;
	}

	String key() {
		return isGroup() ? "g" + groupId : "c" + contact.id();
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof ChatItem && ((ChatItem) other).key().equals(key());
	}

	@Override
	public int hashCode() {
		return key().hashCode();
	}
}
