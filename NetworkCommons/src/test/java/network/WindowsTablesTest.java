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
package network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.net.InetAddress;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** DNS servers and default gateway from the texts of "ipconfig /all" and "netstat -rn", that Windows translates */
public class WindowsTablesTest {

	private static List<String> ipconfig(String dns, String suffix, String ip, String gateway) {
		return Arrays.asList("", "Windows IP Configuration", "",
				"   Host Name . . . . . . . . . . . . : pc",
				"   " + suffix + " . . . . . . . : lan",
				"",
				"Ethernet adapter VirtualBox:", "",
				"   " + ip + ". . . . . . . . . . . : 192.168.56.1(Preferred) ",
				"   " + dns + " . . . . . . . . . . . : fec0:0:0:ffff::1%1",
				"                                       fec0:0:0:ffff::2%1",
				"",
				"Wireless LAN adapter Wi-Fi:", "",
				"   " + suffix + " . : home",
				"   Link-local IPv6 Address . . . . . : fe80::1c2d:3e4f:5061:7283%12(Preferred) ",
				"   " + ip + ". . . . . . . . . . . : 192.168.1.10(Preferred) ",
				"   Subnet Mask . . . . . . . . . . . : 255.255.255.0",
				"   " + gateway + " . . . . . . . . . : 192.168.1.1",
				"   " + dns + " . . . . . . . . . . . : 192.168.1.1",
				"                                       8.8.8.8",
				"                                       fe80::1%12",
				"   NetBIOS over Tcpip. . . . . . . . : Enabled",
				"",
				"Ethernet adapter Other:", "",
				"   " + ip + ". . . . . . . . . . . : 192.168.1.100(Preferred) ",
				"   " + dns + " . . . . . . . . . . . : 9.9.9.9");
	}

	@Test
	public void everyServerOfTheAdapterIsReadInEveryLanguage() throws Exception {
		String[][] languages = {
				{ "DNS Servers", "Connection-specific DNS Suffix", "IPv4 Address", "Default Gateway" },
				{ "Server DNS", "Suffisso DNS specifico per connessione", "Indirizzo IPv4", "Gateway predefinito" },
				{ "DNS-Server", "Verbindungsspezifisches DNS-Suffix", "IPv4-Adresse", "Standardgateway" },
				{ "Serveurs DNS", "Suffixe DNS propre \u00e0 la connexion", "Adresse IPv4", "Passerelle par d\u00e9faut" },
				{ "Servidores DNS", "Sufijo DNS espec\u00edfico para la conexi\u00f3n", "Direcci\u00f3n IPv4", "Puerta de enlace predeterminada" } };
		for (String[] l : languages) {
			List<String> text = ipconfig(l[0], l[1], l[2], l[3]);
			assertEquals(Arrays.asList("192.168.1.1", "8.8.8.8", "fe80::1%12"), NetworkUtils.dnsServersIn(text, InetAddress.getByName("192.168.1.10")));
			assertEquals("the IPv6 address of the same adapter", 3, NetworkUtils.dnsServersIn(text, InetAddress.getByName("fe80::1c2d:3e4f:5061:7283")).size());
			assertEquals("not the one that starts in the same way", Arrays.asList("9.9.9.9"), NetworkUtils.dnsServersIn(text, InetAddress.getByName("192.168.1.100")));
			assertEquals(Collections.emptyList(), NetworkUtils.dnsServersIn(text, InetAddress.getByName("10.0.0.5")));
		}
		assertEquals(Collections.emptyList(), NetworkUtils.dnsServersIn(Collections.<String>emptyList(), InetAddress.getByName("10.0.0.5")));
	}

	@Test
	public void theGatewayIsFoundWithoutReadingTheTitles() {
		assertEquals("Windows", "192.168.1.1", NetworkUtils.gatewayInNetstat(Arrays.asList("IPv4-Routentabelle", "", "Aktive Routen:",
				"     Netzwerkziel    Netzwerkmaske          Gateway    Schnittstelle Metrik",
				"          0.0.0.0          0.0.0.0      192.168.1.1     192.168.1.10     35",
				"        127.0.0.0        255.0.0.0   Auf Verbindung         127.0.0.1    331")));
		assertEquals("macOS", "192.168.1.254", NetworkUtils.gatewayInNetstat(Arrays.asList("Routing tables", "Internet:",
				"Destination        Gateway            Flags        Netif Expire", "default            192.168.1.254      UGSc           en0", "127                127.0.0.1          UCS            lo0")));
		assertEquals("Linux", "10.0.2.2", NetworkUtils.gatewayInNetstat(Arrays.asList("Destination     Gateway         Genmask         Flags",
				"0.0.0.0         10.0.2.2        0.0.0.0         UG", "10.0.2.0        0.0.0.0         255.255.255.0   U")));
		assertNull("no connection", NetworkUtils.gatewayInNetstat(Arrays.asList("", "     127.0.0.0        255.0.0.0         On-link         127.0.0.1    331")));
	}
}
