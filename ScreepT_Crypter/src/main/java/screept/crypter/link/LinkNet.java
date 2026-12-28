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
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Addresses of this PC worth writing in an invite, found without asking any outside service. */
public final class LinkNet {

	private LinkNet() {
	}

	/**
	 * Global IPv6 addresses (reachable from anywhere when the router allows it) first, then private IPv4 addresses (same
	 * network). The public IPv4 address cannot be known without an outside service: the user types it.
	 */
	public static List<String> localHints(int port) {
		List<String> global = new ArrayList<String>();
		List<String> local = new ArrayList<String>();
		try {
			for (NetworkInterface nic : Collections.list(NetworkInterface.getNetworkInterfaces())) {
				// isUp and the like are slow on Windows, where a PC has dozens of cards without an address: those are skipped first
				if (!nic.getInetAddresses().hasMoreElements() || !nic.isUp() || nic.isLoopback() || nic.isVirtual()) {
					continue;
				}
				for (InetAddress a : Collections.list(nic.getInetAddresses())) {
					if (a instanceof Inet6Address && !a.isLinkLocalAddress() && !a.isSiteLocalAddress() && !a.isLoopbackAddress()
							&& !a.isMulticastAddress() && (a.getAddress()[0] & 0xfe) != 0xfc) {
						String text = a.getHostAddress();
						int zone = text.indexOf('%');
						global.add("[" + (zone < 0 ? text : text.substring(0, zone)) + "]:" + port);
					} else if (a instanceof Inet4Address && a.isSiteLocalAddress()) {
						local.add(a.getHostAddress() + ":" + port);
					}
				}
			}
		} catch (java.net.SocketException e) {
			// no interfaces: the user types the address
		}
		global.addAll(local);
		return global;
	}

	/**
	 * The address this PC goes out to the network with, or an empty text when there is none. Nothing is sent: the system only says which
	 * network card it would use.
	 */
	public static String primaryAddress() {
		try (java.net.DatagramSocket probe = new java.net.DatagramSocket()) {
			probe.connect(InetAddress.getByAddress(new byte[] { (byte) 192, 0, 2, 1 }), 9); // 192.0.2.0/24: reserved for examples, nobody is there
			InetAddress local = probe.getLocalAddress();
			return local == null || local.isAnyLocalAddress() || local.isLoopbackAddress() ? "" : local.getHostAddress();
		} catch (IOException | RuntimeException e) {
			return "";
		}
	}

	/** An address written in numbers (never a name: looking one up could be watched) */
	static boolean isLiteral(String host) {
		return host.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}") || (host.indexOf(':') >= 0 && host.matches("[0-9a-fA-F:.]+"));
	}

	static boolean isPublicV4(String host) {
		if (host == null || !host.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")) {
			return false;
		}
		try {
			InetAddress a = InetAddress.getByName(host);
			return !a.isSiteLocalAddress() && !a.isLoopbackAddress() && !a.isLinkLocalAddress() && !a.isAnyLocalAddress();
		} catch (IOException e) {
			return false;
		}
	}

	static String join(String host, int port) {
		int zone = host.indexOf('%');
		String h = zone < 0 ? host : host.substring(0, zone);
		return (h.indexOf(':') >= 0 ? "[" + h + "]" : h) + ":" + port;
	}

	/** Splits {@code host:port} or {@code [ipv6]:port}; null when it is not one. */
	public static Object[] splitAddress(String text) {
		String t = text == null ? "" : text.trim();
		int colon = t.lastIndexOf(':');
		if (colon <= 0 || colon == t.length() - 1) {
			return null;
		}
		String host = t.substring(0, colon);
		if (host.startsWith("[") && host.endsWith("]")) {
			host = host.substring(1, host.length() - 1);
		}
		try {
			int port = Integer.parseInt(t.substring(colon + 1));
			return host.isEmpty() || port < 1 || port > 65535 ? null : new Object[] { host, Integer.valueOf(port) };
		} catch (NumberFormatException e) {
			return null;
		}
	}
}
