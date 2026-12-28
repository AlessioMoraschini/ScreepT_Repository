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

import java.io.Console;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import os.commons.utils.SysUtils;
import screept.crypter.group.relay.GroupRelayLauncher;
import screept.crypter.link.LinkRelay;
import screept.crypter.link.LinkUpnp;
import various.common.light.i18n.I18n;

/**
 * The relay for chats between two, in a terminal window of its own: a separate process that goes on when ScreepT is closed and ends
 * when its window is closed. One for each PC, because the port can be taken only once.
 */
public final class RelayWindow {

	static final int PORT = 47651;
	/** What to write in the window, in the language of who starts it: the new process loads nothing else of ScreepT */
	private static final String TEXT = "SCREEPT_RELAY_TEXT";
	/** Set when the router may be asked to open the port: what to write when it did, with {0} for the address */
	private static final String OPENED = "SCREEPT_RELAY_OPENED";
	/** What to write when somebody comes or goes, with {0} for how many chats use it now */
	private static final String LIVE = "SCREEPT_RELAY_LIVE";

	private RelayWindow() {
	}

	static boolean isRunning() {
		return GroupRelayLauncher.isRunning(PORT);
	}

	/**
	 * @param opened what to write when the router opened the port ({0} = the address), or null not to ask it
	 * @return false when no terminal can be opened
	 */
	static boolean open(String text, String opened) {
		if (isRunning()) {
			return true;
		}
		for (List<String> command : commands(SysUtils.retrieveOS().isWindows(), java(), PORT)) {
			try {
				start(command, text, opened);
				return true;
			} catch (IOException e) {
				// the next terminal
			}
		}
		return false;
	}

	static Process start(List<String> command, String text, String opened) throws IOException {
		ProcessBuilder builder = new ProcessBuilder(command).directory(new File(System.getProperty("user.home")));
		builder.environment().put("CLASSPATH", absolute(System.getProperty("java.class.path"))); // too long, and too free, for a command line
		builder.environment().put(TEXT, text);
		builder.environment().put(LIVE, I18n.t("chat.relay_live"));
		if (opened != null) {
			builder.environment().put(OPENED, opened);
		}
		return builder.start();
	}

	private static String java() {
		boolean windows = SysUtils.retrieveOS().isWindows();
		File bin = new File(new File(System.getProperty("java.home"), "bin"), windows ? "java.exe" : "java");
		return bin.isFile() ? bin.getAbsolutePath() : "java";
	}

	static List<String> relay(String java, int port) {
		return Arrays.asList(java, "-Xmx64m", "-Xss512k", "-XX:+UseSerialGC", "-Djava.awt.headless=true", RelayWindow.class.getName(), String.valueOf(port));
	}

	static List<List<String>> commands(boolean windows, String java, int port) {
		List<List<String>> all = new ArrayList<List<String>>();
		String[][] terminals = windows ? new String[][] { { "cmd.exe", "/c", "start", "ScreepT relay" } }
				: new String[][] { { "x-terminal-emulator", "-e" }, { "gnome-terminal", "--" }, { "konsole", "-e" }, { "xfce4-terminal", "-x" }, { "xterm", "-e" } };
		for (String[] terminal : terminals) {
			List<String> command = new ArrayList<String>(Arrays.asList(terminal));
			command.addAll(relay(java, port));
			all.add(command);
		}
		return all;
	}

	private static String absolute(String classPath) {
		StringBuilder out = new StringBuilder();
		for (String entry : classPath.split(File.pathSeparator)) {
			out.append(out.length() == 0 ? "" : File.pathSeparator).append(new File(entry).getAbsolutePath());
		}
		return out.toString();
	}

	public static void main(String[] args) throws Exception {
		int port = args.length > 0 ? Integer.parseInt(args[0]) : PORT;
		String text = System.getenv(TEXT);
		try (LinkRelay relay = new LinkRelay(null, port).start()) {
			say(text == null ? "Relay on port " + relay.port() : text);
			live(relay, System.getenv(LIVE));
			String opened = System.getenv(OPENED);
			if (opened == null) {
				new CountDownLatch(1).await(); // until the window is closed
			}
			keepOpen(relay.port(), opened);
		} catch (IOException e) {
			say(e.getMessage()); // the port is taken: there is one already
		}
	}

	/** Says how many use it, when that changes: who started it sees that it works */
	private static void live(final LinkRelay relay, final String text) {
		if (text == null) {
			return;
		}
		Thread t = new Thread(() -> {
			int before = 0;
			while (true) {
				try {
					TimeUnit.SECONDS.sleep(2);
				} catch (InterruptedException e) {
					return;
				}
				int now = relay.pairs();
				if (now != before) {
					before = now;
					say(new java.text.SimpleDateFormat("HH:mm:ss").format(new java.util.Date()) + "  " + text.replace("{0}", String.valueOf(now)));
				}
			}
		}, "relay window");
		t.setDaemon(true);
		t.start();
	}

	/** Asks the router to let the port in, for as long as this process lives; without an answer the relay works on this network only */
	private static void keepOpen(int port, String opened) throws InterruptedException {
		LinkUpnp router = null;
		while (true) {
			try {
				if (router == null) {
					router = LinkUpnp.open(port);
					if (router.externalAddress() != null) {
						say(opened.replace("{0}", router.externalAddress() + ":" + router.externalPort()));
					}
				} else {
					router.renew(port);
				}
			} catch (IOException e) {
				// tried again: the router may be restarting
			}
			TimeUnit.MINUTES.sleep(25);
		}
	}

	/** Through the console, which knows the characters its window can show */
	private static void say(String text) {
		Console console = System.console();
		if (console == null) {
			System.out.println(text);
			System.out.flush();
		} else {
			console.writer().println(text);
			console.flush();
		}
	}
}
