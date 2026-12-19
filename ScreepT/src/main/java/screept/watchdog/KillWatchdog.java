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

import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import various.common.light.i18n.I18n;

/**
 * Separate process that does nothing but two things: it watches that ScreepT is still running (every 3 seconds, and at once
 * when the pipe to ScreepT closes), and it listens, system wide, for Ctrl+Shift+Alt held down with F4 pressed 4 times within
 * 3 seconds. That shortcut asks for confirmation and then ends ScreepT by force, also when ScreepT is frozen and cannot answer.
 * It ends by itself as soon as ScreepT is gone.
 * <p>
 * Arguments: pid of ScreepT, language code, class name of the look and feel in use.
 */
public final class KillWatchdog {

	static final int PRESSES = 4;
	static final long WINDOW_MS = 3000;
	static final long PID_CHECK_MS = 3000;
	private static final long POLL_MS = 25;

	private static final AtomicBoolean dialogOpen = new AtomicBoolean();

	private KillWatchdog() {
	}

	public static void main(String[] args) {
		if (args.length < 1) {
			System.exit(2);
		}
		final long pid = Long.parseLong(args[0]);
		final String language = args.length > 1 ? args[1] : "en";
		final String laf = args.length > 2 ? args[2] : null;

		// ScreepT holds the other end of our standard input: when it ends, for any reason, the pipe closes and so do we
		Thread parentPipe = new Thread(() -> {
			try (InputStream in = System.in) {
				while (in.read() >= 0) {
					// nothing is ever sent
				}
			} catch (IOException e) {
				// closed
			}
			// the pipe is a hint only (an unusable standard input also reads as closed): the process decides
			if (!ProcessControl.isAlive(pid)) {
				System.exit(0);
			}
		}, "watchdog-parent-pipe");
		parentPipe.setDaemon(true);
		parentPipe.start();

		KeyStates keys = KeyStates.create();
		KillChord chord = new KillChord(PRESSES, WINDOW_MS);
		boolean f4Was = false;
		long lastCheck = System.nanoTime() / 1_000_000;

		while (true) {
			try {
				Thread.sleep(POLL_MS);
			} catch (InterruptedException e) {
				return;
			}
			long now = System.nanoTime() / 1_000_000;
			if (now - lastCheck >= PID_CHECK_MS) {
				lastCheck = now;
				if (!ProcessControl.isAlive(pid)) {
					System.exit(0);
				}
			}
			if (keys == null || dialogOpen.get()) {
				f4Was = false;
				continue;
			}
			try {
				boolean modifiers = keys.modifiersDown();
				boolean f4 = keys.f4Down();
				if (!modifiers) {
					chord.reset();
				} else if (f4 && !f4Was && chord.onF4Down(now, true)) {
					confirmAndKill(pid, language, laf);
				}
				f4Was = f4;
			} catch (Throwable e) {
				// the keyboard cannot be read any more: keep watching the process, which is the other half of the job
				keys = null;
			}
		}
	}

	private static void confirmAndKill(long pid, String language, String laf) {
		if (GraphicsEnvironment.isHeadless()) {
			return;
		}
		dialogOpen.set(true);
		Thread asker = new Thread(() -> {
			try {
				if (ask(language, laf)) {
					ProcessControl.kill(pid);
					// the next check sees it gone and ends us: at once if the kill went through
					if (!ProcessControl.isAlive(pid)) {
						System.exit(0);
					}
				}
			} catch (Throwable e) {
				// nothing to show it on: the shortcut works again
			} finally {
				dialogOpen.set(false);
			}
		}, "watchdog-confirm");
		asker.setDaemon(true);
		asker.start();
	}

	/** True if the user chose to kill ScreepT. The default button is the safe one */
	private static boolean ask(String language, String laf) throws Exception {
		final boolean[] kill = { false };
		SwingUtilities.invokeAndWait(() -> {
			try {
				I18n.setLanguage(language);
				if (laf != null) {
					UIManager.setLookAndFeel(laf);
				}
			} catch (Exception e) {
				// the default look: still usable
			}
			Object[] options = { I18n.t("kill.btn_kill"), I18n.t("kill.btn_cancel") };
			JOptionPane pane = new JOptionPane(new JLabel("<html><body style='width:340px'>" + I18n.t("kill.message") + "</body></html>"), JOptionPane.WARNING_MESSAGE,
					JOptionPane.DEFAULT_OPTION, null, options, options[1]);
			JDialog dialog = pane.createDialog(null, I18n.t("kill.title"));
			dialog.setAlwaysOnTop(true);
			dialog.setLocationRelativeTo(null);
			dialog.setVisible(true);
			kill[0] = options[0].equals(pane.getValue());
			dialog.dispose();
		});
		return kill[0];
	}
}
