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
package screept.gui.chat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.Test;

import screept.crypter.group.relay.GroupRelayLauncher;

/** The process of the relay, without its terminal: no window is opened */
public class RelayWindowTest {

	private static final String JAVA = new File(System.getProperty("java.home"), "bin/java").getPath();

	@Test(timeout = 60000)
	public void theRelayRunsOnItsOwnAndASecondOneEnds() throws Exception {
		int port;
		try (ServerSocket free = new ServerSocket(0)) {
			port = free.getLocalPort();
		}
		Process first = RelayWindow.start(RelayWindow.relay(JAVA, port), "hello from the relay");
		try {
			BufferedReader out = new BufferedReader(new InputStreamReader(first.getInputStream()));
			assertEquals("hello from the relay", out.readLine());
			assertTrue(GroupRelayLauncher.isRunning(port));
			Process second = RelayWindow.start(RelayWindow.relay(JAVA, port), "never said");
			assertTrue("the port is taken", second.waitFor(20, TimeUnit.SECONDS));
			assertTrue("the first goes on", first.isAlive() && GroupRelayLauncher.isRunning(port));
		} finally {
			first.destroy();
		}
	}

	@Test
	public void everySystemHasATerminalToTry() {
		List<String> windows = RelayWindow.commands(true, "java", 1).get(0);
		assertEquals("the first quoted text after start is the title", "start", windows.get(windows.indexOf("ScreepT relay") - 1));
		assertEquals(5, RelayWindow.commands(false, "java", 1).size());
	}
}
