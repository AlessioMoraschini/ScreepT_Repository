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
package screept.crypter.link.server;

import static org.junit.Assert.assertEquals;

import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.URI;
import java.util.List;

import org.junit.Test;

import test.util.gui.NoRealServer;

/** Whatever a test forgets, the real servers are not reached. Only the choice of the way is asked: nothing is opened here. */
public class NoRealServerTest {

	@Test
	public void theRealServersHaveNoWayAndTheLocalOnesDo() throws Exception {
		ProxySelector before = ProxySelector.getDefault();
		NoRealServer.install();
		try {
			for (String url : new String[] { LinkServerClient.DEFAULT_URL, LinkServerClient.OLD_DEFAULT_URL }) {
				NoRealServer.tried().clear();
				List<Proxy> way = ProxySelector.getDefault().select(new URI(url));
				assertEquals(1, way.size());
				InetSocketAddress to = (InetSocketAddress) way.get(0).address();
				assertEquals("127.0.0.1:9", to.getAddress().getHostAddress() + ":" + to.getPort());
				assertEquals("[" + url + "]", NoRealServer.tried().toString());
			}
			NoRealServer.tried().clear();
			assertEquals(Proxy.NO_PROXY, ProxySelector.getDefault().select(new URI("http://127.0.0.1:8080/v1")).get(0));
			assertEquals("[]", NoRealServer.tried().toString());
		} finally {
			NoRealServer.tried().clear();
			ProxySelector.setDefault(before);
		}
	}
}
