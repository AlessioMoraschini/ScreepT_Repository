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
package maingUI;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import javax.swing.JFrame;

import org.junit.After;
import org.junit.Test;

import screept.gui.panels.CrypterPanel;

/** The collaborators of the main window work on the context they are given, not on the static state of MainGUI */
public class AppContextTest {

	private JFrame frame;

	@After
	public void dispose() {
		if (frame != null) {
			frame.dispose();
		}
	}

	private MainGuiUtils navigatorWithTitle(String title) {
		FakeAppContext ctx = new FakeAppContext();
		frame = new JFrame(title);
		ctx.frame = frame;
		return new MainGuiUtils(null, ctx);
	}

	@Test
	public void titleSuffixIsReplacedOnTheContextFrame() {
		JFrame staticFrame = MainGUI.mainFrameScreept;
		MainGuiUtils navigator = navigatorWithTitle("ScreepT - 0.9.103 - Home");
		navigator.updateTitleRightPart("Text editor");
		assertEquals("ScreepT - 0.9.103 - Text editor", frame.getTitle());
		assertSame("the static frame must not be touched", staticFrame, MainGUI.mainFrameScreept);
	}

	@Test
	public void repeatedTitleUpdatesDoNotGrowSpaces() {
		MainGuiUtils navigator = navigatorWithTitle("ScreepT - 0.9.103 - Home");
		for (int i = 0; i < 5; i++) {
			navigator.updateTitleRightPart("Crypter");
		}
		assertEquals("ScreepT - 0.9.103 - Crypter", frame.getTitle());
	}

	@Test
	public void shortTitleDoesNotFail() {
		MainGuiUtils navigator = navigatorWithTitle("ScreepT");
		navigator.updateTitleRightPart("Home");
		assertEquals("ScreepT - Home", frame.getTitle());
	}

	@Test
	public void liveContextIsTheStaticStateOfMainGui() {
		CrypterPanel old = MainGUI.crypterPanel;
		try {
			AppContext.live().setCrypter(null);
			assertNull(MainGUI.crypterPanel);
		} finally {
			MainGUI.crypterPanel = old;
		}
		assertSame(MainGUI.mainFrameScreept, AppContext.live().frame());
	}
}
