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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.Test;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

/** UPnP against a fake router on 127.0.0.1 (the real multicast discovery needs a real router and is not tested). */
public class LinkUpnpTest {

	private static final String DESCRIPTION = "<?xml version=\"1.0\"?><root xmlns=\"urn:schemas-upnp-org:device-1-0\"><device><deviceList><device><deviceList><device>"
			+ "<serviceList><service><serviceType>urn:schemas-upnp-org:service:WANIPConnection:1</serviceType>"
			+ "<controlURL>/ctl/IPConn</controlURL></service></serviceList></device></deviceList></device></deviceList></device></root>";

	private static String body(HttpExchange x) throws IOException {
		InputStream in = x.getRequestBody();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] b = new byte[2048];
		int n;
		while ((n = in.read(b)) > 0) {
			out.write(b, 0, n);
		}
		return new String(out.toByteArray(), StandardCharsets.UTF_8);
	}

	private static void reply(HttpExchange x, String xml) throws IOException {
		byte[] data = xml.getBytes(StandardCharsets.UTF_8);
		x.sendResponseHeaders(200, data.length);
		try (OutputStream out = x.getResponseBody()) {
			out.write(data);
		}
	}

	@Test(timeout = 60000)
	public void mapsThePortReadsTheAddressAndRemovesTheMapping() throws Exception {
		final List<String> calls = new CopyOnWriteArrayList<String>();
		HttpServer router = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
		router.createContext("/desc.xml", new HttpHandler() {
			@Override
			public void handle(HttpExchange x) throws IOException {
				reply(x, DESCRIPTION);
			}
		});
		router.createContext("/ctl/IPConn", new HttpHandler() {
			@Override
			public void handle(HttpExchange x) throws IOException {
				String action = x.getRequestHeaders().getFirst("SOAPAction");
				calls.add(action + " " + body(x));
				if (action.contains("GetExternalIPAddress")) {
					reply(x, "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\"><s:Body><u:GetExternalIPAddressResponse "
							+ "xmlns:u=\"urn:schemas-upnp-org:service:WANIPConnection:1\"><NewExternalIPAddress>203.0.113.5</NewExternalIPAddress>"
							+ "</u:GetExternalIPAddressResponse></s:Body></s:Envelope>");
				} else {
					reply(x, "<s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\"><s:Body/></s:Envelope>");
				}
			}
		});
		router.start();
		try {
			LinkUpnp upnp = LinkUpnp.openVia("http://127.0.0.1:" + router.getAddress().getPort() + "/desc.xml", 47650, "192.168.1.20");
			assertEquals("203.0.113.5", upnp.externalAddress());
			assertEquals(47650, upnp.externalPort());
			assertTrue(calls.get(0).contains("AddPortMapping") && calls.get(0).contains("<NewInternalClient>192.168.1.20</NewInternalClient>")
					&& calls.get(0).contains("<NewExternalPort>47650</NewExternalPort>") && calls.get(0).contains("<NewProtocol>TCP</NewProtocol>"));
			upnp.close();
			assertTrue(calls.get(calls.size() - 1).contains("DeletePortMapping"));
		} finally {
			router.stop(0);
		}
	}

	@Test
	public void aRouterThatReportsAPrivateAddressGivesNoPublicOne() {
		assertTrue(LinkUpnp.isPublicIpv4("203.0.113.5"));
		assertFalse(LinkUpnp.isPublicIpv4("192.168.1.1"));
		assertFalse(LinkUpnp.isPublicIpv4("100.64.0.1")); // carrier grade NAT: not reachable from outside
		assertFalse(LinkUpnp.isPublicIpv4("10.1.2.3"));
		assertFalse(LinkUpnp.isPublicIpv4("172.20.0.1"));
		assertFalse(LinkUpnp.isPublicIpv4("not an ip"));
		assertFalse(LinkUpnp.isPublicIpv4("300.1.1.1"));
	}

	@Test
	public void parsingIsStrict() throws Exception {
		assertEquals("http://192.168.1.1:5000/desc.xml", LinkUpnp.locationOf("HTTP/1.1 200 OK\r\nLOCATION: http://192.168.1.1:5000/desc.xml\r\nST: x\r\n\r\n"));
		assertNull(LinkUpnp.locationOf("HTTP/1.1 200 OK\r\nLocation: file:///etc/passwd\r\n\r\n"));
		assertNull(LinkUpnp.locationOf("nothing here"));
		URL base = new URL("http://192.168.1.1:5000/desc.xml");
		String[] found = LinkUpnp.findControl(DESCRIPTION, base);
		assertEquals("http://192.168.1.1:5000/ctl/IPConn", found[0]);
		try { // the control address on another host is refused
			LinkUpnp.findControl(DESCRIPTION.replace("/ctl/IPConn", "http://evil.example/ctl"), base);
			fail("another host must be refused");
		} catch (IOException expected) {
			assertTrue(expected.getMessage().length() > 0);
		}
		try { // a document type declaration (XXE) is refused
			LinkUpnp.findControl("<?xml version=\"1.0\"?><!DOCTYPE x [<!ENTITY e SYSTEM \"file:///c:/windows/win.ini\">]><root>&e;</root>", base);
			fail("DOCTYPE must be refused");
		} catch (IOException expected) {
			assertTrue(expected.getMessage().length() > 0);
		}
		assertNull(LinkUpnp.findControl("<root><service><serviceType>other</serviceType></service></root>", base));
	}
}
