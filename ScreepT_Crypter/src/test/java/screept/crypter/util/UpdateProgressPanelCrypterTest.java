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
package screept.crypter.util;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Test;

public class UpdateProgressPanelCrypterTest {

	/** The X asks whether to stop: until the answer the window stays where it is, and the process goes on */
	@Test(timeout = 30000)
	public void theCloseButtonAsksWithoutHidingTheWindow() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		UpdateProgressPanelCrypter panel = new UpdateProgressPanelCrypter(false);
		SwingUtilities.invokeAndWait(() -> {
		});
		boolean[] shown = new boolean[2];
		SwingUtilities.invokeAndWait(() -> {
			shown[0] = panel.getDialog().isVisible();
			close(panel);
			shown[1] = panel.getDialog().isVisible();
		});
		boolean stopped = panel.stopProcess.get();
		panel.stopProcess.set(true);
		SwingUtilities.invokeAndWait(() -> close(panel));
		Thread.sleep(400);
		boolean[] last = new boolean[1];
		SwingUtilities.invokeAndWait(() -> last[0] = panel.getDialog().isVisible());
		assertTrue("the window is open", shown[0]);
		assertTrue("the window went away before the answer", shown[1]);
		assertFalse("stopped before the answer", stopped);
		assertFalse("once stopped it closes", last[0]);
	}

	private static void close(UpdateProgressPanelCrypter panel) {
		panel.getDialog().dispatchEvent(new java.awt.event.WindowEvent(panel.getDialog(), java.awt.event.WindowEvent.WINDOW_CLOSING));
	}

	/** The screen thread waits for the lock of update() while the work thread that holds it closes the window */
	@Test
	public void closingFromAWorkThreadNeverWaitsForTheScreenThread() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		UpdateProgressPanelCrypter panel = new UpdateProgressPanelCrypter(false);
		panel.getDialog().addNotify(); // a displayable window: only then dispose() has something to wait for
		CountDownLatch screenThreadBusy = new CountDownLatch(1);
		Thread worker = new Thread(() -> {
			synchronized (panel) {
				SwingUtilities.invokeLater(() -> {
					screenThreadBusy.countDown();
					panel.forceClose();
				});
				try {
					screenThreadBusy.await();
					Thread.sleep(200); // the screen thread is now waiting for the lock
				} catch (InterruptedException e) {
					return;
				}
				panel.forceClose();
			}
		});
		worker.setDaemon(true);
		worker.start();
		worker.join(TimeUnit.SECONDS.toMillis(10));
		assertFalse("deadlock between the work thread and the screen thread", worker.isAlive());
	}
}
