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

import java.awt.Window;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.swing.JRootPane;
import javax.swing.RootPaneContainer;
import javax.swing.SwingUtilities;

import org.apache.log4j.Logger;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.ptr.IntByReference;

/**
 * First show of a big window without glitches. Windows animates a new window growing from a smaller size, and until Swing
 * paints it the window is white: so the window is shown fully transparent (layered, alpha 0), without the Windows
 * animation, and faded in once its content is painted (the startup loader fading out meanwhile); then it is a normal
 * window again. On other systems, or if a call
 * is not available, the window is simply shown.
 */
public final class WindowTransitions {

	private static final Logger logger = Logger.getLogger(WindowTransitions.class);

	/** DWMWA_TRANSITIONS_FORCEDISABLED */
	private static final int TRANSITIONS_FORCEDISABLED = 3;
	/** Frame period of the fade */
	private static final int TICK_MS = 15;
	/** Longest wait for the window to be ready before fading anyway */
	private static final int READY_WAIT_MS = 6000;
	/** An EDT answering within this time is only animating, not loading */
	private static final int QUICK_ANSWER_MS = 100;

	private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");

	interface Dwm extends Library {
		int DwmSetWindowAttribute(HWND hwnd, int attribute, IntByReference value, int size);
	}

	private static Dwm dwm;

	private WindowTransitions() {
	}

	/**
	 * Shows the window (call on the EDT) fully transparent, waits until the EDT has painted it, then fades it in over the given
	 * time while the other window, if any, fades out. The fade runs on its own thread: smooth even while the EDT is busy.
	 * whenShown runs on that thread at the end (or on its own thread at once when fading is not possible): never on the EDT.
	 */
	public static void showFadingIn(Window window, Window fadingOut, int millis, Runnable whenShown) {
		HWND hwnd = WINDOWS ? hwnd(window) : null;
		boolean transparent = hwnd != null && setAlpha(hwnd, 0);
		if (hwnd != null) {
			setTransitions(hwnd, false);
		}
		window.setVisible(true);
		if (!transparent) {
			runOffEdt(whenShown);
			return;
		}
		HWND outgoing = fadingOut != null && fadingOut.isDisplayable() ? hwnd(fadingOut) : null;
		Thread fade = new Thread(() -> {
			try {
				waitReady(window);
				long start = System.currentTimeMillis();
				double progress = 0;
				while (progress < 1d) {
					progress = Math.min(1d, (System.currentTimeMillis() - start) / (double) millis);
					double eased = 1d - Math.pow(1d - progress, 3); // ease-out: quick start, soft landing
					setAlpha(hwnd, (int) Math.round(255 * eased));
					if (outgoing != null) {
						setAlpha(outgoing, (int) Math.round(255 * (1d - eased)));
					}
					Thread.sleep(TICK_MS);
				}
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			} catch (Throwable e) {
				logger.debug("Fade interrupted: " + e);
			} finally {
				opaque(window, hwnd);
				whenShown.run();
			}
		}, "window-fade-in");
		fade.setDaemon(true);
		fade.start();
	}

	/**
	 * Runs the task on a thread that is not the EDT. whenShown may wait for dialogs shown through invokeAndWait (the update
	 * check at start does it): called on the EDT, like when fading is not possible (Linux, macOS), it would block the EDT
	 * waiting for itself and the start would freeze on the loader.
	 */
	static void runOffEdt(Runnable task) {
		if (!SwingUtilities.isEventDispatchThread()) {
			task.run();
			return;
		}
		Thread t = new Thread(task, "window-shown");
		t.setDaemon(true);
		t.start();
	}

	/**
	 * The start keeps queuing work on the EDT after the window is shown (panels, files loaded): the window is ready when the
	 * EDT answers quickly twice in a row, each answer painting the window. Gives up after a while.
	 */
	private static void waitReady(Window window) throws InterruptedException {
		long deadline = System.currentTimeMillis() + READY_WAIT_MS;
		int quickInARow = 0;
		StringBuilder trace = new StringBuilder();
		long begin = System.currentTimeMillis();
		while (quickInARow < 2 && System.currentTimeMillis() < deadline) {
			long asked = System.currentTimeMillis();
			waitPainted(window, deadline - asked);
			long took = System.currentTimeMillis() - asked;
			trace.append(took).append(' ');
			quickInARow = took < QUICK_ANSWER_MS ? quickInARow + 1 : 0;
			Thread.sleep(40);
		}
		logger.debug("Window ready after " + (System.currentTimeMillis() - begin) + " ms, EDT answers: " + trace);
	}

	/** Paints the window on the EDT after the events already queued; gives up after a while if the EDT is blocked */
	private static void waitPainted(Window window, long maxWaitMs) throws InterruptedException {
		CountDownLatch painted = new CountDownLatch(1);
		SwingUtilities.invokeLater(() -> {
			try {
				if (window instanceof RootPaneContainer) {
					JRootPane root = ((RootPaneContainer) window).getRootPane();
					root.paintImmediately(0, 0, root.getWidth(), root.getHeight());
				}
			} finally {
				painted.countDown();
			}
		});
		painted.await(Math.max(1, maxWaitMs), TimeUnit.MILLISECONDS);
	}

	/** Back to a normal window: no layered style (full speed painting), Windows animations as usual */
	private static void opaque(Window window, HWND hwnd) {
		try {
			int style = User32.INSTANCE.GetWindowLong(hwnd, WinUser.GWL_EXSTYLE);
			if ((style & WinUser.WS_EX_LAYERED) != 0) {
				User32.INSTANCE.SetLayeredWindowAttributes(hwnd, 0, (byte) 255, WinUser.LWA_ALPHA);
				User32.INSTANCE.SetWindowLong(hwnd, WinUser.GWL_EXSTYLE, style & ~WinUser.WS_EX_LAYERED);
				window.repaint(); // a window that stops being layered must be painted again
			}
			setTransitions(hwnd, true);
		} catch (Throwable e) {
			logger.debug("Window not made opaque: " + e);
		}
	}

	private static boolean setAlpha(HWND hwnd, int alpha) {
		try {
			int style = User32.INSTANCE.GetWindowLong(hwnd, WinUser.GWL_EXSTYLE);
			if ((style & WinUser.WS_EX_LAYERED) == 0) {
				User32.INSTANCE.SetWindowLong(hwnd, WinUser.GWL_EXSTYLE, style | WinUser.WS_EX_LAYERED);
			}
			return User32.INSTANCE.SetLayeredWindowAttributes(hwnd, 0, (byte) alpha, WinUser.LWA_ALPHA);
		} catch (Throwable e) {
			logger.debug("Window alpha not changed: " + e);
			return false;
		}
	}

	private static void setTransitions(HWND hwnd, boolean enabled) {
		try {
			if (dwm == null) {
				dwm = Native.load("dwmapi", Dwm.class);
			}
			dwm.DwmSetWindowAttribute(hwnd, TRANSITIONS_FORCEDISABLED, new IntByReference(enabled ? 0 : 1), 4);
		} catch (Throwable e) {
			logger.debug("Window transitions not changed: " + e);
		}
	}

	/** Native handle, creating the native window if needed; null when not available */
	private static HWND hwnd(Window window) {
		try {
			if (!window.isDisplayable()) {
				window.addNotify();
			}
			Pointer pointer = Native.getComponentPointer(window);
			return pointer == null ? null : new HWND(pointer);
		} catch (Throwable e) {
			logger.debug("No native handle: " + e);
			return null;
		}
	}
}
