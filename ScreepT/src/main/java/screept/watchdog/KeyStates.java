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

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.NativeLong;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;

/**
 * What the keyboard is doing right now, system wide (also when ScreepT has no focus), read by polling: no hook and no
 * extra library, only JNA that ScreepT already has. Windows: GetAsyncKeyState. Linux: XQueryKeymap (X11, also XWayland:
 * on a pure Wayland session the system hides the keys of other applications, so it sees them only while an X11 window
 * is in front). macOS: CGEventSourceKeyState.
 */
public abstract class KeyStates {

	/** True while Ctrl, Shift and Alt (Option) are all held */
	public abstract boolean modifiersDown();

	/** True while F4 is held */
	public abstract boolean f4Down();

	/** The reader of this system, or null when it cannot work here (no display, library missing...) */
	public static KeyStates create() {
		String os = System.getProperty("os.name", "").toLowerCase();
		try {
			if (os.startsWith("windows")) {
				return new Windows();
			} else if (os.contains("mac") || os.contains("darwin")) {
				return new Mac();
			}
			return X11.open();
		} catch (Throwable e) {
			return null;
		}
	}

	private static final class Windows extends KeyStates {

		private static final int VK_SHIFT = 0x10, VK_CONTROL = 0x11, VK_MENU = 0x12, VK_F4 = 0x73;

		private static boolean down(int key) {
			return (User32.INSTANCE.GetAsyncKeyState(key) & 0x8000) != 0;
		}

		@Override
		public boolean modifiersDown() {
			return down(VK_CONTROL) && down(VK_SHIFT) && down(VK_MENU);
		}

		@Override
		public boolean f4Down() {
			return down(VK_F4);
		}
	}

	private interface CoreGraphics extends Library {
		/** Returns a C bool: only the low byte is meaningful */
		byte CGEventSourceKeyState(int stateId, short keyCode);
	}

	private static final class Mac extends KeyStates {

		private static final int COMBINED_SESSION_STATE = 0;
		// virtual key codes (Carbon): left and right variants
		private static final short[] CONTROL = { 0x3B, 0x3E }, SHIFT = { 0x38, 0x3C }, OPTION = { 0x3A, 0x3D };
		private static final short F4 = 0x76;

		private final CoreGraphics graphics = Native.load("CoreGraphics", CoreGraphics.class);

		private boolean down(short key) {
			return graphics.CGEventSourceKeyState(COMBINED_SESSION_STATE, key) != 0;
		}

		private boolean either(short[] keys) {
			return down(keys[0]) || down(keys[1]);
		}

		@Override
		public boolean modifiersDown() {
			return either(CONTROL) && either(SHIFT) && either(OPTION);
		}

		@Override
		public boolean f4Down() {
			return down(F4);
		}
	}

	private interface Xlib extends Library {
		Pointer XOpenDisplay(String name);

		int XQueryKeymap(Pointer display, byte[] keys);

		byte XKeysymToKeycode(Pointer display, NativeLong keysym);
	}

	private static final class X11 extends KeyStates {

		private final Xlib xlib;
		private final Pointer display;
		private final int[] control, shift, alt;
		private final int f4;
		private final byte[] keymap = new byte[32];

		static X11 open() {
			Xlib lib = Native.load("X11", Xlib.class);
			Pointer display = lib.XOpenDisplay(null);
			return display == null ? null : new X11(lib, display);
		}

		private X11(Xlib xlib, Pointer display) {
			this.xlib = xlib;
			this.display = display;
			control = codes(0xffe3, 0xffe4); // Control_L, Control_R
			shift = codes(0xffe1, 0xffe2); // Shift_L, Shift_R
			alt = codes(0xffe9, 0xffea); // Alt_L, Alt_R
			f4 = code(0xffc1); // F4
		}

		private int code(long keysym) {
			return xlib.XKeysymToKeycode(display, new NativeLong(keysym)) & 0xff;
		}

		private int[] codes(long left, long right) {
			return new int[] { code(left), code(right) };
		}

		private boolean down(int keycode) {
			return keycode != 0 && (keymap[keycode >> 3] & (1 << (keycode & 7))) != 0;
		}

		private boolean either(int[] keys) {
			return down(keys[0]) || down(keys[1]);
		}

		@Override
		public synchronized boolean modifiersDown() {
			xlib.XQueryKeymap(display, keymap);
			return either(control) && either(shift) && either(alt);
		}

		@Override
		public synchronized boolean f4Down() {
			// read together with the modifiers just before: one snapshot per poll
			return down(f4);
		}
	}
}
