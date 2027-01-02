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
package screept.gui.frames;

import static org.junit.Assert.assertEquals;

import java.awt.GraphicsEnvironment;
import java.awt.Window;

import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Test;

/** One window only, however many times the menu entry is clicked; closed and asked again it comes back */
public class AuthenticityDialogTest {

	private static int showing(boolean close) {
		int count = 0;
		for (Window window : Window.getWindows()) {
			if (window instanceof AuthenticityDialog && window.isShowing()) {
				count++;
				if (close) {
					window.dispose();
				}
			}
		}
		return count;
	}

	@Test
	public void openedTwiceIsOneWindow() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			AuthenticityDialog.open(null);
			AuthenticityDialog.open(null);
			assertEquals(1, showing(true));
			AuthenticityDialog.open(null);
			assertEquals(1, showing(true));
		});
	}
}
