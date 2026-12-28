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
package screept.crypter.group.relay;

import java.io.File;

/**
 * Starts a group relay as its own process: {@code java -cp ... screept.crypter.group.relay.GroupRelayMain [port] [folder]}.
 * It needs no key and no ScreepT window; stop it by closing the process. Default port 47652 (47651 is the relay of the one-to-one chat).
 */
public final class GroupRelayMain {

	public static final int DEFAULT_PORT = 47652;

	private GroupRelayMain() {
	}

	public static void main(String[] args) throws Exception {
		int port = args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_PORT;
		File dir = args.length > 1 ? new File(args[1]) : new File(System.getProperty("user.home"), ".screept-group-relay");
		GroupRelayServer server = new GroupRelayServer(dir, null, port);
		GroupRelayLauncher.writePid(dir);
		System.out.println("ScreepT group relay: ON, port " + server.port() + "\n"
				+ "  What it does: keeps the messages of a group, so that members who are never online together get them all.\n"
				+ "  How to use it: one member writes <address of this PC>:" + server.port() + " in the group (Relay of the group) and presses Save for all.\n"
				+ "  From outside this network the router must let TCP port " + server.port() + " in, towards this PC, which should stay on.\n"
				+ "  What it sees: addresses, which groups and when. It has no key: it cannot read anything.\n"
				+ "  Its data: " + dir.getAbsolutePath() + " (a group nobody uses for 180 days is deleted)\n"
				+ "  To stop it: the button in ScreepT, or end this process.");
		Thread.currentThread().join();
	}
}
