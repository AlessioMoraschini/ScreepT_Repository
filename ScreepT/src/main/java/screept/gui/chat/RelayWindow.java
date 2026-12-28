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

import os.commons.utils.SysUtils;
import screept.crypter.group.relay.GroupRelayLauncher;
import screept.crypter.link.LinkRelay;

/**
 * The relay for chats between two, in a terminal window of its own: a separate process that goes on when ScreepT is closed and ends
 * when its window is closed. One for each PC, because the port can be taken only once.
 */
public final class RelayWindow {

	static final int PORT = 47651;
	/** What to write in the window, in the language of who starts it: the new process loads nothing else of ScreepT */
	private static final String TEXT = "SCREEPT_RELAY_TEXT";

	private RelayWindow() {
	}

	static boolean isRunning() {
		return GroupRelayLauncher.isRunning(PORT);
	}

	/** False when no terminal can be opened */
	static boolean open(String text) {
		if (isRunning()) {
			return true;
		}
		for (List<String> command : commands(SysUtils.retrieveOS().isWindows(), java(), PORT)) {
			try {
				start(command, text);
				return true;
			} catch (IOException e) {
				// the next terminal
			}
		}
		return false;
	}

	static Process start(List<String> command, String text) throws IOException {
		ProcessBuilder builder = new ProcessBuilder(command).directory(new File(System.getProperty("user.home")));
		builder.environment().put("CLASSPATH", absolute(System.getProperty("java.class.path"))); // too long, and too free, for a command line
		builder.environment().put(TEXT, text);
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
			new CountDownLatch(1).await(); // until the window is closed
		} catch (IOException e) {
			say(e.getMessage()); // the port is taken: there is one already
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
