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

/** An invite we want to use, kept until who made it opens the chat, it expires, or the user gives up. It survives a restart. */
public final class LinkWaitingJoin {

	/** What the user pasted: an invite to chat, or to a group */
	final String text;
	/** Name of the group; empty for a chat between two */
	final String group;
	/** How we present ourselves in the group, and whether we ask for what was said before */
	final String myName;
	final boolean wantHistory;
	final boolean useServer;
	/** Something the app wants to find again with it */
	final String note;
	final long since;
	final LinkInvite invite;

	/** Guarded by {@link LinkJoins} */
	long nextTry;
	long lastTry;
	boolean trying;
	/** Given up by the user, maybe while a try was under way */
	volatile boolean cancelled;

	LinkWaitingJoin(String text, LinkInvite invite, String group, String myName, boolean wantHistory, boolean useServer, String note, long since) {
		this.text = text;
		this.invite = invite;
		this.group = group;
		this.myName = myName;
		this.wantHistory = wantHistory;
		this.useServer = useServer;
		this.note = note;
		this.since = since;
	}

	public String id() {
		return LinkContact.hex(invite.secret());
	}

	public boolean isGroup() {
		return !group.isEmpty();
	}

	public String groupName() {
		return group;
	}

	public String note() {
		return note;
	}

	/** The id the contact will have: who made the invite */
	public String contactId() {
		return LinkContact.hex(invite.fingerprint());
	}

	public long expiresAtMillis() {
		return invite.expiresAtSeconds() * 1000;
	}

	boolean isExpired() {
		return invite.isExpired(System.currentTimeMillis() / 1000);
	}
}
