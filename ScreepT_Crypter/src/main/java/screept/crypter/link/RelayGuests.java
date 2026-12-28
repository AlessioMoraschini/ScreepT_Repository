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

import java.net.Inet6Address;
import java.net.InetAddress;
import java.util.HashMap;
import java.util.Map;

/**
 * Who is connected to a relay, counted by address: one of them can take neither all the places nor open connections without end.
 * The limits are wide, because the phones of one mobile network can share an address.
 */
public final class RelayGuests {

	private static final class Guest {
		int open;
		long minute;
		int thisMinute;
	}

	private final int mostOpen;
	private final int mostInAMinute;
	private final Map<String, Guest> guests = new HashMap<String, Guest>();

	public RelayGuests(int mostOpen, int mostInAMinute) {
		this.mostOpen = mostOpen;
		this.mostInAMinute = mostInAMinute;
	}

	/** An IPv6 home has a whole /64 network of addresses: it counts as one */
	public static String nameOf(InetAddress address) {
		byte[] raw = address.getAddress();
		StringBuilder name = new StringBuilder();
		for (int i = 0; i < (address instanceof Inet6Address ? 8 : raw.length); i++) {
			name.append(raw[i]).append('.');
		}
		return name.toString();
	}

	/** @return false when this address has enough places already; each true needs a {@link #left} */
	public synchronized boolean enters(InetAddress address) {
		if (address.isLoopbackAddress()) {
			return true;
		}
		long minute = System.nanoTime() / 60000000000L;
		String name = nameOf(address);
		Guest g = guests.get(name);
		if (g == null) {
			forgetOld(minute);
			guests.put(name, g = new Guest());
		}
		if (g.minute != minute) {
			g.minute = minute;
			g.thisMinute = 0;
		}
		if (g.open >= mostOpen || ++g.thisMinute > mostInAMinute) {
			return false;
		}
		g.open++;
		return true;
	}

	public synchronized void left(InetAddress address) {
		Guest g = guests.get(nameOf(address));
		if (g != null && g.open > 0) {
			g.open--;
		}
	}

	private void forgetOld(long minute) {
		if (guests.size() > 1000) {
			guests.values().removeIf(g -> g.open == 0 && g.minute != minute);
		}
	}
}
