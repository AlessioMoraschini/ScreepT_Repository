package screept.general.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.SwingUtilities;

import org.junit.Test;

/**
 * Regression: on Linux/macOS the start used to run its last step (update check, which waits for a dialog shown through
 * invokeAndWait) on the EDT: the EDT waited for the update thread and the update thread for the EDT, frozen on the loader.
 */
public class WindowTransitionsTest {

	@Test
	public void taskCalledOnEdtDoesNotRunOnEdt() throws Exception {
		AtomicBoolean ranOnEdt = new AtomicBoolean(true);
		CountDownLatch done = new CountDownLatch(1);
		SwingUtilities.invokeAndWait(() -> WindowTransitions.runOffEdt(() -> {
			ranOnEdt.set(SwingUtilities.isEventDispatchThread());
			done.countDown();
		}));
		assertTrue("task never ran", done.await(5, TimeUnit.SECONDS));
		assertFalse("task ran on the EDT", ranOnEdt.get());
	}

	/** The exact freeze: the task waits for a job that needs the EDT, which is free because the task is not on it */
	@Test(timeout = 10000)
	public void taskWaitingForInvokeAndWaitDoesNotDeadlock() throws Exception {
		CountDownLatch done = new CountDownLatch(1);
		AtomicBoolean dialogShown = new AtomicBoolean(false);
		SwingUtilities.invokeAndWait(() -> WindowTransitions.runOffEdt(() -> {
			Thread updateThread = new Thread(() -> {
				try {
					SwingUtilities.invokeAndWait(() -> dialogShown.set(true));
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			});
			updateThread.start();
			try {
				updateThread.join();
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			done.countDown();
		}));
		assertTrue("deadlock: EDT and update thread wait for each other", done.await(5, TimeUnit.SECONDS));
		assertTrue(dialogShown.get());
	}

	@Test
	public void taskCalledOffEdtRunsInline() {
		Thread caller = Thread.currentThread();
		Thread[] ran = new Thread[1];
		WindowTransitions.runOffEdt(() -> ran[0] = Thread.currentThread());
		assertEquals(caller, ran[0]);
	}
}
