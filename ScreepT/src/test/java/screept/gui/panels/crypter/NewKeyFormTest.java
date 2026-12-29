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
package screept.gui.panels.crypter;

import static org.junit.Assert.*;

import java.awt.Component;
import java.awt.image.BufferedImage;
import java.io.File;

import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPasswordField;

import org.junit.Test;

public class NewKeyFormTest {

	private static Component named(NewKeyForm form, String name) {
		for (Component c : form.getComponents()) {
			if (name.equals(c.getName())) {
				return c;
			}
		}
		throw new AssertionError(name);
	}

	private static String said(NewKeyForm form) {
		StringBuilder sb = new StringBuilder();
		for (Component c : form.getComponents()) {
			sb.append(c instanceof JLabel ? ((JLabel) c).getText() : "");
		}
		return sb.toString();
	}

	@Test
	public void aNewKeyWantsAGoodPasswordTypedTwiceAndSaved() throws Exception {
		NewKeyForm form = new NewKeyForm();
		JPasswordField first = (JPasswordField) named(form, "keys.password");
		JPasswordField again = (JPasswordField) named(form, "keys.again");
		assertFalse(form.accepted());
		assertFalse("nothing done yet", said(form).contains("&#10003;"));
		first.setText("asdasdasdasdasdasd");
		again.setText("asdasdasdasdasdasd");
		assertFalse("long, but only lowercase", form.accepted());
		assertEquals("told while typing", 2, said(form).split("&#10003;", -1).length - 1);
		first.setText("Four-Words-And-7-Cats");
		assertFalse("not the same", form.accepted());
		again.setText("Four-Words-And-7-Cats");
		assertFalse("not saved", form.accepted());
		((JCheckBox) named(form, "keys.saved")).setSelected(true);
		assertTrue(form.accepted());
		assertEquals("Four-Words-And-7-Cats", new String(form.password()));
		if (System.getProperty("chat.shots") != null) {
			first.setText("Four-words");
			form.accepted();
			form.setSize(form.getPreferredSize());
			form.doLayout();
			BufferedImage im = new BufferedImage(form.getWidth(), form.getHeight(), BufferedImage.TYPE_INT_RGB);
			form.printAll(im.getGraphics());
			javax.imageio.ImageIO.write(im, "png", new File(System.getProperty("chat.shots"), "newkey.png"));
		}
		form.clear();
		assertEquals(0, form.password().length);
	}
}
