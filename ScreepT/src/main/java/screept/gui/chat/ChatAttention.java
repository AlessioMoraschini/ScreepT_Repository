/**
 *
 * =========================================================================================
 *  Copyright (C) 2019-2026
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

import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JWindow;
import javax.swing.Timer;

import net.miginfocom.swing.MigLayout;

/** Ways to get the user's eye when the chat window is not in front: the taskbar button flashes and a small pop-up shows who wrote. */
final class ChatAttention {

	private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase().startsWith("windows");
	private static JWindow toast;
	private static Timer toastTimer;

	private ChatAttention() {
	}

	/** Makes the taskbar button flash until the window comes forward. Does nothing where the system offers no way. */
	static void flash(Window window) {
		try {
			if (WINDOWS) {
				flashWindows(window);
			} else {
				Class<?> taskbar = Class.forName("java.awt.Taskbar"); // Java 9+
				Object t = taskbar.getMethod("getTaskbar").invoke(null);
				taskbar.getMethod("requestWindowUserAttention", Window.class).invoke(t, window);
			}
		} catch (Throwable ignored) {
			// not supported here: the pop-up and the unread counters are enough
		}
	}

	private static void flashWindows(Window window) {
		com.sun.jna.Pointer p = com.sun.jna.Native.getWindowPointer(window);
		if (p == null) {
			return;
		}
		com.sun.jna.platform.win32.WinUser.FLASHWINFO info = new com.sun.jna.platform.win32.WinUser.FLASHWINFO();
		info.cbSize = info.size();
		info.hWnd = new com.sun.jna.platform.win32.WinDef.HWND(p);
		info.dwFlags = 0x0000000F; // FLASHW_ALL | FLASHW_TIMERNOFG: until the window is in front
		info.uCount = 0;
		info.dwTimeout = 0;
		com.sun.jna.platform.win32.User32.INSTANCE.FlashWindowEx(info);
	}

	/** A small pop-up in the bottom right corner of the screen of {@code owner}; a click runs {@code onClick}. Event thread only. */
	static void toast(Window owner, String title, String text, Runnable onClick) {
		if (GraphicsEnvironment.isHeadless()) {
			return;
		}
		hideToast();
		JWindow w = new JWindow();
		w.setAlwaysOnTop(true);
		w.setFocusableWindowState(false);
		JPanel p = new JPanel(new MigLayout("insets 10 14 10 14, wrap 1", "[300!]"));
		p.setBackground(ChatStyle.panel());
		p.setBorder(BorderFactory.createLineBorder(ChatStyle.accent(), 1));
		JLabel t = ChatParts.plain(new JLabel());
		t.setText(title);
		t.setFont(t.getFont().deriveFont(Font.BOLD));
		t.setForeground(ChatStyle.text());
		JLabel b = new JLabel("<html><body style='width:290px'>" + escape(text) + "</body></html>");
		b.setForeground(ChatStyle.text());
		p.add(t);
		p.add(b);
		w.setContentPane(p);
		w.pack();
		GraphicsConfiguration gc = owner != null && owner.getGraphicsConfiguration() != null ? owner.getGraphicsConfiguration()
				: GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
		Rectangle area = gc.getBounds();
		Insets in = Toolkit.getDefaultToolkit().getScreenInsets(gc);
		Dimension d = w.getSize();
		w.setLocation(area.x + area.width - in.right - d.width - 16, area.y + area.height - in.bottom - d.height - 16);
		p.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				hideToast();
				if (onClick != null) {
					onClick.run();
				}
			}
		});
		toast = w;
		w.setVisible(true);
		toastTimer = new Timer(6000, e -> hideToast());
		toastTimer.setRepeats(false);
		toastTimer.start();
	}

	static void hideToast() {
		if (toastTimer != null) {
			toastTimer.stop();
			toastTimer = null;
		}
		if (toast != null) {
			toast.dispose();
			toast = null;
		}
	}

	private static String escape(String s) {
		String one = s.length() > 140 ? s.substring(0, 140) + "\u2026" : s;
		return one.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", " ");
	}
}
