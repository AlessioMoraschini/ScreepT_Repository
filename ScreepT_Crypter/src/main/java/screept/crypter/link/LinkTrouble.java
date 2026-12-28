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
import java.net.ConnectException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.util.Collections;

/** Why somebody could not be reached, as far as this side can tell: the apps have the words, and what to do about it. The last ones say more */
public enum LinkTrouble {
	/** This device has no network */
	NO_NETWORK,
	/** The address belongs to a home or office network this device is not in */
	OTHER_NETWORK,
	/** Nobody answers: switched off, chat closed, or a router or firewall in the way */
	NO_ANSWER,
	/** The device is there, on this network, and nothing listens: the chat is closed */
	CLOSED,
	/** The chat answered and hung up: the invite was used, expired or withdrawn, or this contact is not (any more) in its list */
	NOT_RECOGNIZED,
	/** The invite names a SCPT Link Server that is not the one set here */
	OTHER_SERVER,
	/** The server did not let us in (access code) or did not answer */
	SERVER_PROBLEM,
	/** The server is there, who made the invite is not: chat closed, or no network on their side */
	NOBODY_AT_SERVER;

	/** @param reached the connection was made and then closed by the other side */
	static LinkTrouble of(Throwable failure, String host, boolean reached, boolean proxy) {
		if (reached) {
			return NOT_RECOGNIZED;
		}
		if (LinkNet.primaryAddress().isEmpty()) {
			return NO_NETWORK;
		}
		if (proxy || !LinkNet.isLiteral(host) || host.indexOf(':') >= 0 || LinkNet.isPublicV4(host)) {
			return NO_ANSWER; // a port refused by a router says nothing about who is behind it
		}
		if (!isHere(host)) {
			return OTHER_NETWORK;
		}
		return isRefused(failure) ? CLOSED : NO_ANSWER;
	}

	/** An address that exists only inside a home or office network, and not in one this device is in */
	static boolean isElsewhere(String host) {
		return LinkNet.isLiteral(host) && host.indexOf(':') < 0 && !LinkNet.isPublicV4(host) && !isHere(host);
	}

	static LinkTrouble worse(LinkTrouble a, LinkTrouble b) {
		return a == null || (b != null && b.compareTo(a) > 0) ? b : a;
	}

	private static boolean isRefused(Throwable failure) {
		for (Throwable t = failure; t != null; t = t.getCause()) {
			if (t instanceof ConnectException && String.valueOf(t.getMessage()).toLowerCase(java.util.Locale.ROOT).contains("refused")) {
				return true;
			}
		}
		return false;
	}

	/** An IPv4 address of a network this device is in */
	private static boolean isHere(String host) {
		try {
			byte[] wanted = InetAddress.getByName(host).getAddress();
			for (NetworkInterface nic : Collections.list(NetworkInterface.getNetworkInterfaces())) {
				for (InterfaceAddress mine : nic.getInterfaceAddresses()) {
					if (mine != null && mine.getAddress() instanceof Inet4Address && wanted.length == 4
							&& sameNetwork(wanted, mine.getAddress().getAddress(), mine.getNetworkPrefixLength())) {
						return true;
					}
				}
			}
			return false;
		} catch (IOException | RuntimeException e) {
			return true; // not known: the less specific answer
		}
	}

	static boolean sameNetwork(byte[] a, byte[] b, int prefix) {
		for (int bit = 0; bit < prefix; bit++) {
			if (((a[bit / 8] ^ b[bit / 8]) >> (7 - bit % 8) & 1) != 0) {
				return false;
			}
		}
		return true;
	}

	/** An invite that could not be used, with the reason */
	public static final class JoinException extends IOException {
		private static final long serialVersionUID = 1L;
		private final LinkTrouble trouble;

		JoinException(LinkTrouble trouble, Exception last) {
			super("Could not connect to the inviter" + (last == null ? "" : ": " + last.getMessage()), last);
			this.trouble = trouble;
		}

		/** Null when it is not known */
		public LinkTrouble trouble() {
			return trouble;
		}
	}
}
