package screept.general.utils;

import static org.junit.Assert.assertEquals;

import java.awt.Frame;
import java.awt.GraphicsEnvironment;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Test;

/** The tool windows opened from the menu */
public class WindowCreatorTest {

	/** The menu item of a minimized tool seemed to do nothing */
	@Test(timeout = 20000)
	public void aMinimizedWindowComesBack() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		JFrame[] frame = new JFrame[1];
		SwingUtilities.invokeAndWait(() -> {
			frame[0] = new JFrame("minimized");
			frame[0].setSize(300, 200);
			frame[0].setVisible(true);
			frame[0].setExtendedState(Frame.MAXIMIZED_BOTH);
		});
		try {
			Thread.sleep(500); // the system answers later
			SwingUtilities.invokeAndWait(() -> frame[0].setExtendedState(frame[0].getExtendedState() | Frame.ICONIFIED));
			Thread.sleep(500);
			SwingUtilities.invokeAndWait(() -> WindowCreator.bringBack(frame[0]));
			Thread.sleep(500);
			assertEquals("shown again, still maximized", Frame.MAXIMIZED_BOTH, frame[0].getExtendedState());
		} finally {
			SwingUtilities.invokeAndWait(() -> frame[0].dispose());
		}
	}
}
