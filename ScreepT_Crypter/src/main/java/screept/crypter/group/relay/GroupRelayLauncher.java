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
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Starts and stops a group relay as a separate process, so it keeps running while ScreepT and its chat are used (or closed).
 * Same java and class path as the caller; its data (events it cannot read) live outside the application folder.
 */
public final class GroupRelayLauncher {

	private static final String PID_FILE = "relay.pid";
	/** Locked by the relay for as long as it runs: a pid left behind by a power cut may belong to another program by now */
	private static final String LOCK_FILE = "relay.lock";
	private static java.nio.channels.FileLock running;

	private GroupRelayLauncher() {
	}

	/** Where a relay keeps what it stores, unless told otherwise */
	public static File defaultDir() {
		return new File(new File(System.getProperty("user.home"), ".screept"), "group-relay");
	}

	/** True if something answers on that port of this PC */
	public static boolean isRunning(int port) {
		Socket s = new Socket();
		try {
			s.connect(new InetSocketAddress("127.0.0.1", port), 300);
			return true;
		} catch (IOException e) {
			return false;
		} finally {
			try {
				s.close();
			} catch (IOException ignored) {
				// nothing to close
			}
		}
	}

	/** Starts the process and returns at once; its output goes to {@code relay.log} in the data folder */
	public static void start(int port, File dir) throws IOException {
		if (!dir.isDirectory() && !dir.mkdirs()) {
			throw new IOException("Cannot create " + dir);
		}
		boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
		File bin = new File(new File(System.getProperty("java.home"), "bin"), windows ? "javaw.exe" : "java");
		List<String> command = new ArrayList<String>();
		command.add(bin.isFile() ? bin.getAbsolutePath() : "java");
		command.add("-Xmx64m");
		command.add("-Xss512k");
		command.add("-XX:+UseSerialGC");
		command.add("-Djava.awt.headless=true");
		command.add("-cp");
		command.add(System.getProperty("java.class.path"));
		command.add(GroupRelayMain.class.getName());
		command.add(String.valueOf(port));
		command.add(dir.getAbsolutePath());
		ProcessBuilder builder = new ProcessBuilder(command);
		File log = new File(dir, "relay.log");
		builder.redirectErrorStream(true);
		builder.redirectOutput(ProcessBuilder.Redirect.appendTo(log)); // a pipe nobody reads would fill and block the child
		builder.start();
	}

	/** Called by the relay process itself */
	static void writePid(File dir) {
		try {
			running = lock(dir);
			String name = ManagementFactory.getRuntimeMXBean().getName();
			Files.write(new File(dir, PID_FILE).toPath(), name.substring(0, name.indexOf('@')).getBytes(StandardCharsets.US_ASCII));
		} catch (IOException | RuntimeException e) {
			// without it the relay cannot be stopped from the window, but it works
		}
	}

	@SuppressWarnings("resource") // closed by the caller, or by the end of the relay
	private static java.nio.channels.FileLock lock(File dir) throws IOException {
		java.nio.channels.FileChannel channel = new java.io.RandomAccessFile(new File(dir, LOCK_FILE), "rw").getChannel();
		java.nio.channels.FileLock lock = null;
		try {
			lock = channel.tryLock();
		} catch (java.nio.channels.OverlappingFileLockException e) {
			// held by this same process
		}
		if (lock == null) {
			channel.close();
		}
		return lock;
	}

	/** False only when it is sure that no relay runs on that folder (one started by an older version leaves no lock file) */
	static boolean mayBeRunning(File dir) throws IOException {
		if (!new File(dir, LOCK_FILE).isFile()) {
			return true;
		}
		java.nio.channels.FileLock lock = lock(dir);
		if (lock == null) {
			return true;
		}
		lock.acquiredBy().close();
		return false;
	}

	/** Stops the relay that wrote its pid in {@code dir}; false if there was none to stop */
	public static boolean stop(File dir) {
		File file = new File(dir, PID_FILE);
		try {
			String pid = new String(Files.readAllBytes(file.toPath()), StandardCharsets.US_ASCII).trim();
			if (!pid.matches("\\d{1,10}")) {
				return false;
			}
			if (!mayBeRunning(dir)) {
				file.delete();
				return false;
			}
			boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
			Process p = new ProcessBuilder(windows ? new String[] { "taskkill", "/F", "/PID", pid } : new String[] { "kill", pid })
					.redirectErrorStream(true).start();
			p.getInputStream().close();
			boolean ok = p.waitFor() == 0;
			if (ok) {
				file.delete();
			}
			return ok;
		} catch (IOException e) {
			return false;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return false;
		}
	}
}
