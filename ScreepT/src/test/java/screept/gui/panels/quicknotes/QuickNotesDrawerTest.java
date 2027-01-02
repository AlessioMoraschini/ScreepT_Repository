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
package screept.gui.panels.quicknotes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

import javax.swing.JFrame;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import screept.gui.GuiTestSupport;

/** The notes at the side of the window (never shown): where it opens, and that it always ends open or closed */
public class QuickNotesDrawerTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private GuiTestSupport.Fixture fx;
	private JFrame frame;
	private QuickNotesDrawer drawer;

	@Before
	public void open() throws Exception {
		Assume.assumeFalse("needs a display server (never shown)", GraphicsEnvironment.isHeadless());
		fx = GuiTestSupport.open(tmp.getRoot());
		drawer = GuiTestSupport.edt((Callable<QuickNotesDrawer>) () -> {
			frame = new JFrame();
			frame.addNotify();
			frame.setSize(1200, 800);
			frame.validate();
			Constructor<QuickNotesDrawer> constructor = QuickNotesDrawer.class.getDeclaredConstructor(JFrame.class);
			constructor.setAccessible(true);
			return constructor.newInstance(frame);
		});
	}

	@After
	public void close() throws Exception {
		if (frame != null) {
			GuiTestSupport.edt(() -> frame.dispose());
		}
		if (fx != null) {
			fx.close();
		}
	}

	private void waitFor(Callable<Boolean> state) throws Exception {
		for (int i = 0; i < 100 && !GuiTestSupport.edt(state); i++) {
			Thread.sleep(30);
		}
		assertTrue(GuiTestSupport.edt(state));
	}

	@Test
	public void itOpensInsideTheWindowAndFollowsIt() throws Exception {
		GuiTestSupport.edt(() -> drawer.toggle());
		waitFor(() -> drawer.getX() + drawer.getWidth() == frame.getContentPane().getWidth());
		Thread.sleep(200); // the animation is over
		GuiTestSupport.edt(() -> {
			frame.setSize(420, 400);
			frame.validate();
		});
		waitFor(() -> drawer.getX() >= 0 && drawer.getX() + drawer.getWidth() == frame.getContentPane().getWidth());
	}

	@Test
	public void fastTogglesEndInTheLastState() throws Exception {
		List<Boolean> told = new ArrayList<>();
		Consumer<Boolean> listener = told::add;
		QuickNotesDrawer.addOpenListener(listener);
		GuiTestSupport.edt(() -> {
			drawer.toggle();
			drawer.toggle();
			drawer.toggle();
		});
		Thread.sleep(400);
		assertTrue(drawer.isVisible());
		GuiTestSupport.edt(() -> drawer.toggle());
		waitFor(() -> !drawer.isVisible());
		assertEquals(Arrays.asList(true, false, true, false), told);
		assertFalse(QuickNotesDrawer.ownsFocus());
	}
}
