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

import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

import org.junit.Test;

public class DeadlineTest {

	@Test(timeout = 20000)
	public void whoSendsOneByteNowAndThenIsLeftOut() throws Exception {
		try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
				Socket slow = new Socket("127.0.0.1", server.getLocalPort());
				Socket seen = server.accept();
				Socket quick = new Socket()) {
			new Deadline(quick, 100).close();
			new Deadline(seen, 200);
			slow.getOutputStream().write(1);
			assertEquals(1, seen.getInputStream().read());
			assertEquals("closed by the other side", -1, slow.getInputStream().read());
			assertFalse("in time: left open", quick.isClosed());
		}
	}
}
