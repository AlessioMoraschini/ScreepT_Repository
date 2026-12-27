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
package screept.watchdog;

import java.io.File;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

import javax.swing.UIManager;

import org.apache.log4j.Logger;

import various.common.light.i18n.I18n;

/** Starts the {@link KillWatchdog} process of this ScreepT, with the same Java and the same classpath */
public final class KillWatchdogLauncher {

	private static final Logger logger = Logger.getLogger(KillWatchdogLauncher.class);

	/** Set to skip it (tests, tools that load the application classes) */
	public static final String DISABLE_PROPERTY = "screept.noWatchdog";

	private static Process process;
	/** Our end of the watchdog's standard input: it is closed by the system when we end, which tells the watchdog to end too */
	private static OutputStream pipe;

	private KillWatchdogLauncher() {
	}

	public static synchronized void start() {
		if (process != null || Boolean.getBoolean(DISABLE_PROPERTY)) {
			return;
		}
		try {
			long pid = ProcessControl.ownPid();
			String classpath = System.getProperty("java.class.path", "");
			if (pid < 0 || classpath.isEmpty()) {
				logger.warn("Kill watchdog not started: pid or classpath unknown");
				return;
			}
			List<String> command = new ArrayList<String>();
			command.add(javaExecutable());
			command.add("-Xmx48m");
			command.add("-Xms4m");
			command.add("-Xss512k");
			command.add("-XX:TieredStopAtLevel=1");
			command.add("-XX:CICompilerCount=1");
			command.add("-XX:-UsePerfData");
			command.add("-XX:+UseSerialGC");
			command.add("-Dfile.encoding=UTF-8");
			command.add("-D" + DISABLE_PROPERTY + "=true");
			command.add("-Dapple.awt.UIElement=true"); // macOS: no Dock icon for it
			command.add("-cp");
			command.add(classpath);
			command.add(KillWatchdog.class.getName());
			command.add(String.valueOf(pid));
			command.add(I18n.getLanguage());
			command.add(UIManager.getLookAndFeel().getClass().getName());

			// output thrown away: a pipe nobody reads would fill up and stop the child, a file would outlive ScreepT (the child still holds it)
			File out = new File(File.separatorChar == '\\' ? "NUL" : "/dev/null");
			ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(out);
			process = builder.start();
			pipe = process.getOutputStream();
			logger.info("Kill watchdog started (pid of ScreepT " + pid + ")");
		} catch (Throwable e) {
			// a safety extra: never a reason for ScreepT not to start
			logger.warn("Kill watchdog not started", e);
		}
	}

	private static String javaExecutable() {
		File bin = new File(System.getProperty("java.home"), "bin");
		boolean windows = System.getProperty("os.name", "").toLowerCase().startsWith("windows");
		// javaw: no console window flashing on Windows
		File javaw = new File(bin, "javaw.exe");
		return windows && javaw.isFile() ? javaw.getPath() : new File(bin, windows ? "java.exe" : "java").getPath();
	}
}
