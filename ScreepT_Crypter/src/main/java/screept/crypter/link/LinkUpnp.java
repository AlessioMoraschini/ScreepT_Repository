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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Opens a TCP port on the home router with UPnP (Internet Gateway Device), so a contact can reach this PC without a relay,
 * and reads the router's public IPv4 address from it (no outside service is asked). Plain JDK: SSDP over UDP, a few HTTP/SOAP
 * calls and the XML parser of the JDK with DTDs off. Only done when the user turns it on; the mapping is removed on close and
 * has a lease, so it disappears by itself if the program dies.
 */
public final class LinkUpnp implements Closeable {

	static final int LEASE_SECONDS = 3600;
	private static final int DISCOVERY_MILLIS = 2500;
	private static final int HTTP_MILLIS = 4000;
	private static final int MAX_BODY = 128 * 1024;
	private static final String[] SERVICES = { "urn:schemas-upnp-org:service:WANIPConnection:2", "urn:schemas-upnp-org:service:WANIPConnection:1",
			"urn:schemas-upnp-org:service:WANPPPConnection:1" };

	private final URL control;
	private final String serviceType;
	private final int externalPort;
	private final String externalAddress;

	private LinkUpnp(URL control, String serviceType, int externalPort, String externalAddress) {
		this.control = control;
		this.serviceType = serviceType;
		this.externalPort = externalPort;
		this.externalAddress = externalAddress;
	}

	/** The public IPv4 address the router reports, or null when it did not say (or is itself behind another NAT). */
	public String externalAddress() {
		return externalAddress;
	}

	public int externalPort() {
		return externalPort;
	}

	/** Finds the router on the local network and maps {@code port} to this PC. Blocks a few seconds. */
	public static LinkUpnp open(int port) throws IOException {
		IOException last = new IOException("No UPnP router answered");
		for (String location : discover()) {
			try {
				return openVia(location, port, null);
			} catch (IOException e) {
				last = e;
			}
		}
		throw last;
	}

	/** Same, from the address of the router's description document (also what the tests use). */
	static LinkUpnp openVia(String descriptionUrl, int port, String localAddress) throws IOException {
		URL base = new URL(descriptionUrl);
		String xml = new String(httpGet(base), StandardCharsets.UTF_8);
		String[] found = findControl(xml, base);
		if (found == null) {
			throw new IOException("The router has no port mapping service");
		}
		URL control = new URL(found[0]);
		String type = found[1];
		String local = localAddress != null ? localAddress : localAddressToward(control);
		call(control, type, "AddPortMapping", "<NewRemoteHost></NewRemoteHost><NewExternalPort>" + port + "</NewExternalPort>"
				+ "<NewProtocol>TCP</NewProtocol><NewInternalPort>" + port + "</NewInternalPort><NewInternalClient>" + local
				+ "</NewInternalClient><NewEnabled>1</NewEnabled><NewPortMappingDescription>ScreepT chat</NewPortMappingDescription>"
				+ "<NewLeaseDuration>" + LEASE_SECONDS + "</NewLeaseDuration>");
		String ip = null;
		try {
			ip = tag(call(control, type, "GetExternalIPAddress", ""), "NewExternalIPAddress");
		} catch (IOException e) {
			// the mapping works anyway; the user can type the address
		}
		return new LinkUpnp(control, type, port, ip != null && isPublicIpv4(ip) ? ip : null);
	}

	/** Renews the lease (call about every half hour). */
	public void renew(int internalPort) throws IOException {
		call(control, serviceType, "AddPortMapping", "<NewRemoteHost></NewRemoteHost><NewExternalPort>" + externalPort
				+ "</NewExternalPort><NewProtocol>TCP</NewProtocol><NewInternalPort>" + internalPort + "</NewInternalPort><NewInternalClient>"
				+ localAddressToward(control) + "</NewInternalClient><NewEnabled>1</NewEnabled><NewPortMappingDescription>ScreepT chat"
				+ "</NewPortMappingDescription><NewLeaseDuration>" + LEASE_SECONDS + "</NewLeaseDuration>");
	}

	/** Removes the mapping. */
	@Override
	public void close() {
		try {
			call(control, serviceType, "DeletePortMapping", "<NewRemoteHost></NewRemoteHost><NewExternalPort>" + externalPort
					+ "</NewExternalPort><NewProtocol>TCP</NewProtocol>");
		} catch (IOException e) {
			// the lease expires by itself
		}
	}

	// ---------------------------------------------------------------------------------------- discovery

	private static List<String> discover() {
		List<String> locations = new ArrayList<String>();
		byte[] request = ("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\n"
				+ "ST: urn:schemas-upnp-org:device:InternetGatewayDevice:1\r\n\r\n").getBytes(StandardCharsets.US_ASCII);
		try (DatagramSocket socket = new DatagramSocket()) {
			socket.setSoTimeout(500);
			socket.send(new DatagramPacket(request, request.length, new InetSocketAddress("239.255.255.250", 1900)));
			long end = System.currentTimeMillis() + DISCOVERY_MILLIS;
			byte[] buffer = new byte[4096];
			while (System.currentTimeMillis() < end) {
				try {
					DatagramPacket reply = new DatagramPacket(buffer, buffer.length);
					socket.receive(reply);
					String location = locationOf(new String(reply.getData(), 0, reply.getLength(), StandardCharsets.UTF_8));
					if (location != null && !locations.contains(location)) {
						locations.add(location);
					}
				} catch (SocketTimeoutException next) {
					// keep listening until the deadline
				}
			}
		} catch (IOException e) {
			// no network: nothing found
		}
		return locations;
	}

	/** The LOCATION header of an SSDP answer, only if it is a plain http address. */
	static String locationOf(String response) {
		for (String line : response.split("\r?\n")) {
			if (line.toLowerCase(Locale.ROOT).startsWith("location:")) {
				String value = line.substring(9).trim();
				return value.toLowerCase(Locale.ROOT).startsWith("http://") ? value : null;
			}
		}
		return null;
	}

	/** {controlUrl, serviceType} from the description document; the control address must be on the router's own host. */
	static String[] findControl(String xml, URL base) throws IOException {
		Document doc = parse(xml);
		NodeList services = doc.getElementsByTagName("service");
		for (String wanted : SERVICES) {
			for (int i = 0; i < services.getLength(); i++) {
				Element service = (Element) services.item(i);
				if (wanted.equals(text(service, "serviceType"))) {
					String path = text(service, "controlURL");
					if (path == null) {
						continue;
					}
					URL url = new URL(base, path.trim());
					if (!url.getHost().equalsIgnoreCase(base.getHost()) || !"http".equals(url.getProtocol())) {
						throw new IOException("The router points to another host");
					}
					return new String[] { url.toString(), wanted };
				}
			}
		}
		return null;
	}

	private static String text(Element parent, String name) {
		NodeList list = parent.getElementsByTagName(name);
		return list.getLength() == 0 ? null : list.item(0).getTextContent();
	}

	private static Document parse(String xml) throws IOException {
		try {
			DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
			f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
			f.setFeature("http://xml.org/sax/features/external-general-entities", false);
			f.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
			f.setXIncludeAware(false);
			f.setExpandEntityReferences(false);
			DocumentBuilder b = f.newDocumentBuilder();
			return b.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
		} catch (Exception e) {
			throw new IOException("Unreadable answer from the router", e);
		}
	}

	/** Text of the first element with that name in a SOAP answer, or null. */
	static String tag(String xml, String name) throws IOException {
		NodeList list = parse(xml).getElementsByTagName(name);
		return list.getLength() == 0 ? null : list.item(0).getTextContent().trim();
	}

	static boolean isPublicIpv4(String ip) {
		String[] p = ip.split("\\.");
		if (p.length != 4) {
			return false;
		}
		try {
			int a = Integer.parseInt(p[0]);
			int b = Integer.parseInt(p[1]);
			for (String part : p) {
				int v = Integer.parseInt(part);
				if (v < 0 || v > 255) {
					return false;
				}
			}
			boolean privateRange = a == 10 || a == 127 || a == 0 || (a == 172 && b >= 16 && b <= 31) || (a == 192 && b == 168)
					|| (a == 169 && b == 254) || (a == 100 && b >= 64 && b <= 127) || a >= 224;
			return !privateRange;
		} catch (NumberFormatException e) {
			return false;
		}
	}

	// -------------------------------------------------------------------------------------------- HTTP

	private static byte[] httpGet(URL url) throws IOException {
		HttpURLConnection c = (HttpURLConnection) url.openConnection();
		c.setConnectTimeout(HTTP_MILLIS);
		c.setReadTimeout(HTTP_MILLIS);
		try (InputStream in = c.getInputStream()) {
			return readLimited(in);
		} finally {
			c.disconnect();
		}
	}

	private static byte[] readLimited(InputStream in) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] buffer = new byte[4096];
		int n;
		while ((n = in.read(buffer)) > 0) {
			out.write(buffer, 0, n);
			if (out.size() > MAX_BODY) {
				throw new IOException("Answer too long");
			}
		}
		return out.toByteArray();
	}

	static String envelope(String serviceType, String action, String arguments) {
		return "<?xml version=\"1.0\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" "
				+ "s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body><u:" + action + " xmlns:u=\"" + serviceType + "\">"
				+ arguments + "</u:" + action + "></s:Body></s:Envelope>";
	}

	private static String call(URL control, String serviceType, String action, String arguments) throws IOException {
		byte[] body = envelope(serviceType, action, arguments).getBytes(StandardCharsets.UTF_8);
		HttpURLConnection c = (HttpURLConnection) control.openConnection();
		c.setConnectTimeout(HTTP_MILLIS);
		c.setReadTimeout(HTTP_MILLIS);
		c.setRequestMethod("POST");
		c.setDoOutput(true);
		c.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"");
		c.setRequestProperty("SOAPAction", "\"" + serviceType + "#" + action + "\"");
		try (OutputStream out = c.getOutputStream()) {
			out.write(body);
		}
		try (InputStream in = c.getInputStream()) {
			return new String(readLimited(in), StandardCharsets.UTF_8);
		} finally {
			c.disconnect();
		}
	}

	/** The address of this PC on the interface that reaches the router. */
	private static String localAddressToward(URL control) throws IOException {
		try (java.net.Socket s = new java.net.Socket()) {
			s.connect(new InetSocketAddress(control.getHost(), control.getPort() < 0 ? 80 : control.getPort()), HTTP_MILLIS);
			InetAddress a = s.getLocalAddress();
			if (a.isAnyLocalAddress()) {
				for (NetworkInterface nic : Collections.list(NetworkInterface.getNetworkInterfaces())) {
					for (InetAddress x : Collections.list(nic.getInetAddresses())) {
						if (x.isSiteLocalAddress()) {
							return x.getHostAddress();
						}
					}
				}
			}
			return a.getHostAddress();
		}
	}
}
