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

import java.lang.management.ManagementFactory;
import java.util.concurrent.TimeUnit;

import com.sun.jna.Native;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.platform.win32.WinNT.HANDLE;
import com.sun.jna.ptr.IntByReference;

/** Pid of this process, "is that pid still running", "kill that pid": the same on Windows, Linux and macOS (Java 8, no extra library) */
public final class ProcessControl {

	private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase().startsWith("windows");
	private static final int STILL_ACTIVE = 259;
	private static final long COMMAND_TIMEOUT_S = 10;

	private ProcessControl() {
	}

	/** Pid of this JVM, or -1 if it cannot be known */
	public static long ownPid() {
		try {
			// "pid@host": the only way on Java 8 that works on every system
			return Long.parseLong(ManagementFactory.getRuntimeMXBean().getName().split("@")[0]);
		} catch (RuntimeException e) {
			return -1;
		}
	}

	/** False only when the process is known not to exist any more: a failed check keeps the watchdog alive */
	public static boolean isAlive(long pid) {
		try {
			return WINDOWS ? isAliveWindows(pid) : isAliveUnix(pid);
		} catch (Throwable e) {
			return true;
		}
	}

	private static boolean isAliveWindows(long pid) {
		HANDLE handle = Kernel32.INSTANCE.OpenProcess(WinNT.PROCESS_QUERY_LIMITED_INFORMATION, false, (int) pid);
		if (handle == null) {
			// gone, or not ours to look at: only "gone" (invalid parameter) means it does not run
			return Native.getLastError() != 87;
		}
		try {
			IntByReference code = new IntByReference();
			return !Kernel32.INSTANCE.GetExitCodeProcess(handle, code) || code.getValue() == STILL_ACTIVE;
		} finally {
			Kernel32.INSTANCE.CloseHandle(handle);
		}
	}

	private static boolean isAliveUnix(long pid) throws Exception {
		// signal 0 only checks that the process exists
		Process check = new ProcessBuilder("kill", "-0", String.valueOf(pid)).redirectErrorStream(true).start();
		check.getOutputStream().close();
		if (!check.waitFor(COMMAND_TIMEOUT_S, TimeUnit.SECONDS)) {
			check.destroyForcibly();
			return true;
		}
		return check.exitValue() == 0;
	}

	/** Forces the process to end, with no chance to save or clean anything */
	public static boolean kill(long pid) {
		try {
			Process kill = WINDOWS ? new ProcessBuilder("taskkill", "/F", "/PID", String.valueOf(pid)).start()
					: new ProcessBuilder("kill", "-9", String.valueOf(pid)).start();
			kill.getOutputStream().close();
			return kill.waitFor(COMMAND_TIMEOUT_S, TimeUnit.SECONDS) && kill.exitValue() == 0;
		} catch (Exception e) {
			return false;
		}
	}
}
