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
package screept.general.utils;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.SwingUtilities;

import org.apache.commons.io.FileUtils;
import org.apache.log4j.Logger;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HMODULE;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.LPARAM;
import com.sun.jna.platform.win32.WinDef.LRESULT;
import com.sun.jna.platform.win32.WinDef.WPARAM;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.platform.win32.WinUser.HHOOK;
import com.sun.jna.platform.win32.WinUser.KBDLLHOOKSTRUCT;
import com.sun.jna.platform.win32.WinUser.LowLevelKeyboardProc;
import com.sun.jna.platform.win32.WinUser.MSG;
import com.sun.jna.ptr.IntByReference;

import maingUI.MainGuiManager;
import maingUI.TempFilesCleanup;
import resources.GeneralConfig;
import various.common.light.gui.listener.KeyListenerParent;

/**
 * Emergency kill that does not depend on the EDT: on Windows a dedicated daemon thread installs a low level keyboard
 * hook (WH_KEYBOARD_LL) and counts Alt+F4 presses while a window of this process is in the foreground. The hook never
 * consumes keys. On the third press (see {@link EmergencyKillCounter}) another thread probes the EDT: if it answers,
 * the usual confirmation + {@link MainGuiManager#killApplication} run on it; if it is stuck, the decrypted temp files
 * are erased without touching Swing and the JVM is halted.
 * When the hook is not installed (other OS, JNA error) {@link SafetyScreepTShortcutsListener} keeps handling Alt+F4 x3.
 */
public final class EmergencyKillHook {

	private static final Logger logger = Logger.getLogger(EmergencyKillHook.class);

	private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase().startsWith("windows");
	private static final int REQUIRED_PRESSES = 3;
	private static final int VK_F4 = 0x73;
	private static final int LLKHF_ALTDOWN = 0x20;
	private static final int WM_KEYDOWN = 0x0100;
	private static final int WM_KEYUP = 0x0101;
	private static final int WM_SYSKEYDOWN = 0x0104;
	private static final int WM_SYSKEYUP = 0x0105;

	static final long EDT_PROBE_TIMEOUT_MS = 1500;
	static final long CLEANUP_TIMEOUT_MS = 3000;

	private static final EmergencyKillCounter counter = new EmergencyKillCounter(REQUIRED_PRESSES, KeyListenerParent.MAX_INTERVAL_MS);
	private static final AtomicBoolean dialogOpen = new AtomicBoolean();
	private static final AtomicBoolean hardKillStarted = new AtomicBoolean();

	private static boolean started;
	private static volatile boolean installed;
	private static volatile int hookThreadId;
	// strong references: the native side keeps only a pointer to the callback
	private static LowLevelKeyboardProc callback;
	private static volatile HHOOK hook;

	private static int ownPid;
	private static boolean f4Down;

	private EmergencyKillHook() {
	}

	/** True once the hook is active: the EDT listener must then leave Alt+F4 x3 to it. */
	public static boolean isInstalled() {
		return installed;
	}

	/** Starts the hook thread (returns at once). Does nothing, with a warning, when not on Windows. */
	public static synchronized void install() {
		if (started) {
			return;
		}
		if (!WINDOWS) {
			logger.warn("Emergency kill hook available on Windows only: Alt+F4 x3 stays on the EDT listener.");
			return;
		}
		started = true;
		Thread t = new Thread(EmergencyKillHook::hookLoop, "emergency-kill-hook");
		t.setDaemon(true);
		t.start();
	}

	/** Removes the hook (the message loop ends and the thread unhooks). The JVM exit releases it anyway. */
	public static void uninstall() {
		int threadId = hookThreadId;
		if (installed && threadId != 0) {
			User32.INSTANCE.PostThreadMessage(threadId, WinUser.WM_QUIT, new WPARAM(0), new LPARAM(0));
		}
	}

	private static void hookLoop() {
		User32 user32 = User32.INSTANCE;
		try {
			ownPid = Kernel32.INSTANCE.GetCurrentProcessId();
			callback = new LowLevelKeyboardProc() {
				@Override
				public LRESULT callback(int nCode, WPARAM wParam, KBDLLHOOKSTRUCT info) {
					try {
						if (nCode >= 0) {
							onKey(wParam.intValue(), info);
						}
					} catch (Throwable t) {
						// never break the keyboard chain
					}
					// never consume keys: always pass them on
					return user32.CallNextHookEx(hook, nCode, wParam, new LPARAM(Pointer.nativeValue(info.getPointer())));
				}
			};
			HMODULE module = Kernel32.INSTANCE.GetModuleHandle(null);
			hook = user32.SetWindowsHookEx(WinUser.WH_KEYBOARD_LL, callback, module, 0);
			if (hook == null) {
				logger.warn("Emergency kill hook not installed (SetWindowsHookEx error " + Kernel32.INSTANCE.GetLastError()
						+ "): Alt+F4 x3 stays on the EDT listener.");
				return;
			}
			hookThreadId = Kernel32.INSTANCE.GetCurrentThreadId();
			installed = true;
			logger.info("Emergency kill hook installed.");

			MSG msg = new MSG();
			while (user32.GetMessage(msg, null, 0, 0) > 0) {
				user32.TranslateMessage(msg);
				user32.DispatchMessage(msg);
			}
		} catch (Throwable t) {
			logger.warn("Emergency kill hook failed, Alt+F4 x3 stays on the EDT listener: " + t);
		} finally {
			installed = false;
			HHOOK h = hook;
			if (h != null) {
				user32.UnhookWindowsHookEx(h);
			}
		}
	}

	/** Runs inside the hook callback: keep it fast, no logging, no blocking. */
	private static void onKey(int message, KBDLLHOOKSTRUCT info) {
		if (info.vkCode != VK_F4) {
			return;
		}
		if (message == WM_KEYUP || message == WM_SYSKEYUP) {
			f4Down = false;
			return;
		}
		if (message != WM_KEYDOWN && message != WM_SYSKEYDOWN) {
			return;
		}
		if (f4Down) {
			return; // auto repeat of a held key
		}
		f4Down = true;
		if ((info.flags & LLKHF_ALTDOWN) == 0) {
			return;
		}
		if (counter.onAltF4Down(System.currentTimeMillis(), isForegroundOurs())) {
			Thread t = new Thread(EmergencyKillHook::trigger, "emergency-kill-trigger");
			t.setDaemon(true);
			t.start();
		}
	}

	private static boolean isForegroundOurs() {
		HWND foreground = User32.INSTANCE.GetForegroundWindow();
		if (foreground == null) {
			return false;
		}
		IntByReference pid = new IntByReference();
		User32.INSTANCE.GetWindowThreadProcessId(foreground, pid);
		return pid.getValue() == ownPid || isOurGhost(foreground);
	}

	/**
	 * A window that does not answer for a few seconds is replaced by Windows with a "Ghost" window of another process
	 * (title + " (Not Responding)"): exactly the case this hook is for, so it counts as ours.
	 */
	private static boolean isOurGhost(HWND window) {
		char[] buffer = new char[256];
		int length = User32.INSTANCE.GetClassName(window, buffer, buffer.length);
		if (!"Ghost".equals(new String(buffer, 0, Math.max(length, 0)))) {
			return false;
		}
		length = User32.INSTANCE.GetWindowText(window, buffer, buffer.length);
		return new String(buffer, 0, Math.max(length, 0)).contains(GeneralConfig.APPLICATION_NAME); // "<user> is using ScreepT - ..."
	}

	/** Never runs on the hook or the EDT thread. */
	private static void trigger() {
		if (!isEdtResponsive(EDT_PROBE_TIMEOUT_MS)) {
			hardKill();
			return;
		}
		// a confirmation is already open: a further trigger only matters if the EDT hangs (checked above)
		if (!dialogOpen.compareAndSet(false, true)) {
			return;
		}
		logger.info("Emergency kill requested (Alt+F4 x3), EDT is responsive.");
		SwingUtilities.invokeLater(() -> {
			try {
				if (SafetyScreepTShortcutsListener.askKill()) {
					logger.info("Emergency kill procedure started.");
					MainGuiManager.killApplication(0);
				}
			} finally {
				dialogOpen.set(false);
			}
		});
	}

	private static boolean isEdtResponsive(long timeoutMs) {
		CountDownLatch answered = new CountDownLatch(1);
		SwingUtilities.invokeLater(answered::countDown);
		try {
			return answered.await(timeoutMs, TimeUnit.MILLISECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return false;
		}
	}

	/** EDT stuck: erase decrypted/temp files with no Swing involved (bounded wait), then halt the JVM. */
	private static void hardKill() {
		if (!hardKillStarted.compareAndSet(false, true)) {
			return;
		}
		logger.error("EDT not responding to Alt+F4 x3: erasing temp files and halting the JVM.");
		Thread cleaner = new Thread(() -> {
			try {
				TempFilesCleanup.tempDecryptedEraser().run();
				TempFilesCleanup.tempFilesEraser().run();
				FileUtils.deleteQuietly(GeneralConfig.SCREEPT_ACTIVE_SIGNAL_FILE);
			} catch (Throwable t) {
				logger.error("Emergency cleanup failed: " + t);
			}
		}, "emergency-kill-cleanup");
		cleaner.setDaemon(true);
		cleaner.start();
		try {
			cleaner.join(CLEANUP_TIMEOUT_MS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		if (cleaner.isAlive()) {
			logger.error("Emergency cleanup not finished in " + CLEANUP_TIMEOUT_MS + " ms, halting anyway.");
		}
		Runtime.getRuntime().halt(1);
	}
}
