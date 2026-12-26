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

import java.io.IOException;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class LinkRelayTest {

	private LinkRelay relay;
	private final List<Socket> sockets = new ArrayList<Socket>();

	@Before
	public void start() throws IOException {
		relay = new LinkRelay("127.0.0.1", 0).start();
	}

	@After
	public void stop() throws IOException {
		for (Socket s : sockets) {
			s.close();
		}
		relay.close();
	}

	private Socket arrive(int token) throws IOException {
		Socket s = new Socket("127.0.0.1", relay.port());
		sockets.add(s);
		s.setSoTimeout(5000);
		byte[] hello = new byte[LinkRelay.MAGIC.length + 32];
		System.arraycopy(LinkRelay.MAGIC, 0, hello, 0, LinkRelay.MAGIC.length);
		hello[hello.length - 1] = (byte) token;
		s.getOutputStream().write(hello);
		return s;
	}

	private static void bothWays(Socket a, Socket b) throws IOException {
		assertEquals(LinkRelay.PAIRED, a.getInputStream().read());
		assertEquals(LinkRelay.PAIRED, b.getInputStream().read());
		for (int i = 1; i < 4; i++) {
			a.getOutputStream().write(i);
			assertEquals(i, b.getInputStream().read());
			b.getOutputStream().write(i + 10);
			assertEquals(i + 10, a.getInputStream().read());
		}
	}

	@Test(timeout = 20000)
	public void whoComesBackIsNotPairedWithTheirOwnClosedConnection() throws Exception {
		arrive(1).close();
		Thread.sleep(300);
		Socket again = arrive(1);
		Thread.sleep(100);
		bothWays(again, arrive(1));
	}

	/** Four sides with the same token at the same moment are two pairs, and nobody is left with a side already taken */
	@Test(timeout = 60000)
	public void manyArrivingTogetherAreAllPairedOnce() throws Exception {
		for (int round = 2; round < 60; round++) {
			List<Socket> four = new ArrayList<Socket>();
			for (int i = 0; i < 4; i++) {
				four.add(arrive(round));
			}
			for (Socket s : four) {
				assertEquals(LinkRelay.PAIRED, s.getInputStream().read());
			}
			for (int i = 0; i < 4; i++) {
				four.get(i).getOutputStream().write(i + 1);
			}
			int sum = 0;
			for (Socket s : four) {
				sum += s.getInputStream().read();
			}
			assertEquals(10, sum);
		}
	}

	@Test(timeout = 20000)
	public void whenOneSideLeavesTheOtherIsClosed() throws Exception {
		Socket a = arrive(1), b = arrive(1);
		bothWays(a, b);
		a.close();
		assertEquals(-1, b.getInputStream().read());
	}
}
