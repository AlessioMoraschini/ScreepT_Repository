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

/**
 * When a line through the server is worth having. The server has few of them, so two contacts who are both there and have nothing to
 * say keep none: they see each other online, texts travel as letters, and a line is made when somebody writes, sends a file or a
 * group has news. It is given back after a while of silence. Direct lines and those of a relay cost the server nothing: always up.
 * Only with contacts whose version knows it too and that can already leave letters: with the others the line stays up, as before.
 */
final class LinkDemand {

	/** How long a wish for a line lasts, if nothing renews it */
	static volatile int wantLasts = 90000;
	/** A line is given back when nobody has written for this long; sooner when it only brought things up to date */
	static volatile int talkRest = 180000;
	static volatile int syncRest = 30000;
	/** Off = lines always up, as with the versions that know nothing of this: for the tests */
	static volatile boolean on = true;
	/** Once a day a line all the same: new keys, name and picture */
	private static final long DAY = 24 * 3600000L;
	private static final int AGAIN_MILLIS = 5 * 60000;
	/** An address that did not answer is tried again after this, while the server says that the contact is there */
	private static final int DIRECT_MILLIS = 5 * 60000;
	/** The server says that somebody is there for this long after they said goodbye */
	private static final int GONE_MILLIS = 150000;

	private final LinkSessionManager manager;

	LinkDemand(LinkSessionManager manager) {
		this.manager = manager;
	}

	/** This chat does without a line while nobody needs it */
	boolean applies(LinkContact c) {
		return on && c.rests() && c.mailOut() != null && manager.atServer(c) && manager.lettersWork();
	}

	static boolean wanted(LinkContact c) {
		return System.currentTimeMillis() < c.wantedUntil;
	}

	/** A line through the server should be made, or kept */
	boolean needed(LinkContact c) {
		return !applies(c) || wanted(c);
	}

	/** @param byThem they asked: they know already, no need to tell them */
	void want(LinkContact c, boolean byThem) {
		long now = System.currentTimeMillis();
		if (!wanted(c)) {
			c.wantedSince = now;
			c.wantedByThem = byThem;
		}
		c.wantedUntil = now + wantLasts;
		manager.connectNow(c);
	}

	/** Tells them at once that we want a line, before we lose time with addresses that do not answer */
	boolean shouldKnock(LinkContact c) {
		return applies(c) && wanted(c) && !c.wantedByThem;
	}

	/** Whether to try the addresses of the contact now */
	boolean tryAddresses(LinkContact c) {
		long now = System.currentTimeMillis();
		if (applies(c) && c.isHere() && Math.abs(now - c.addressesTriedAt) < DIRECT_MILLIS) {
			return false;
		}
		c.addressesTriedAt = now;
		return true;
	}

	/** What the server says is old when they have just told us goodbye */
	static boolean justLeft(LinkContact c) {
		return Math.abs(System.currentTimeMillis() - c.leftAt) < GONE_MILLIS;
	}

	/** The contact is calling us at the server, since before or after our last line? Only a call after it means something. */
	static boolean calledAfterLine(LinkContact c, int secondsAgo) {
		long at = System.currentTimeMillis() - secondsAgo * 1000L;
		return secondsAgo >= 0 && secondsAgo < 90 && at > c.lineEndedAt + 5000;
	}

	/** Every few seconds, for a contact without a line: is there a reason to make one that the user does not see? */
	boolean isDue(LinkContact c, boolean groupsNeedIt) {
		long now = System.currentTimeMillis();
		if (!applies(c) || !c.isHere() || wanted(c) || Math.abs(now - Math.max(c.lineEndedAt, c.wantedUntil)) < AGAIN_MILLIS) {
			return false;
		}
		long spread = (c.id().hashCode() & 0xff) * 60000L; // not all of them at the same moment
		return groupsNeedIt || Math.abs(now - c.lineAt) > DAY + spread;
	}

	/** The other side counts by its own clock and its goodbye takes time to get here: this line may be ending already */
	boolean mayEndSoon(LinkContact c, long user, long sync) {
		long now = System.currentTimeMillis();
		return applies(c) && now - user > talkRest - 4 * holdMillis() && now - sync > syncRest - 4 * holdMillis();
	}

	/** Time for a frame to get there and for a goodbye to come back, through the server */
	static int holdMillis() {
		return Math.min(4000, talkRest / 5);
	}

	/** @param user when the last thing somebody did passed on this line; @param sync the last of the rest, or its beginning */
	boolean mayRest(LinkContact c, long user, long sync) {
		long now = System.currentTimeMillis();
		return applies(c) && !wanted(c) && now - user > talkRest && now - sync > syncRest && c.nothingToSay();
	}
}
