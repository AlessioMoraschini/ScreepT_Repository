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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import screept.crypter.engine.SecurityRating;
import screept.crypter.impl.manager.CryptoMode;
import various.common.light.i18n.I18n;

/** The security scale shown in the list of the modes and in the guide of the Crypter. */
public class CrypterGuideTest {

	@Before
	public void english() {
		I18n.setLanguage("en");
	}

	@After
	public void restore() {
		I18n.setLanguage("en");
	}

	@Test
	public void modesAreListedFromTheStrongestToTheWeakest() {
		List<CryptoMode> modes = CrypterScore.sortedModes();
		assertEquals(6, modes.size());
		assertEquals(CryptoMode.SECURE_ULTRA, modes.get(0));
		for (CryptoMode m : modes) {
			assertTrue(m + " cannot encrypt, it must not be offered", m.profile != null && m != CryptoMode.SECURE_KEYIMAGE);
		}
		int previous = 11;
		for (CryptoMode m : modes) {
			if (m == CryptoMode.CUSTOM) {
				continue;
			}
			int score = CrypterScore.of(m, new CrypterSettings(), false).score;
			assertTrue(m + " is out of order", score <= previous);
			previous = score;
		}
	}

	@Test
	public void thePictureRaisesTheRatingExceptForPublicKeys() {
		CrypterSettings s = new CrypterSettings();
		assertEquals(CrypterScore.of(CryptoMode.SECURE_256, s, false).score + 1, CrypterScore.of(CryptoMode.SECURE_256, s, true).score);
		assertEquals(CrypterScore.of(CryptoMode.SECURE_PUBLIC, s, false).score, CrypterScore.of(CryptoMode.SECURE_PUBLIC, s, true).score);
	}

	@Test
	public void customFollowsItsLayers() {
		CrypterSettings s = new CrypterSettings();
		int one = CrypterScore.of(CryptoMode.CUSTOM, s, false).score;
		s.layers.add(screept.crypter.engine.CipherAlgorithm.CHACHA20_POLY1305);
		assertEquals(one + 2, CrypterScore.of(CryptoMode.CUSTOM, s, false).score);
	}

	@Test
	public void theKeyImageIsAnOptionOfThePasswordModes() {
		CrypterSettings s = new CrypterSettings();
		assertFalse(s.profileFor(CryptoMode.SECURE_ULTRA).needsKeyImage());
		s.keyImage = true;
		assertTrue(s.profileFor(CryptoMode.SECURE_256).needsKeyImage());
		assertTrue(s.profileFor(CryptoMode.SECURE_ULTRA).needsKeyImage());
		assertEquals(CryptoMode.SECURE_ULTRA.profile.kdfCost, s.profileFor(CryptoMode.SECURE_ULTRA).kdfCost);
		assertFalse(s.profileFor(CryptoMode.SECURE_PUBLIC).needsKeyImage());
		assertFalse("Custom has the key image among its own layers", s.profileFor(CryptoMode.CUSTOM).needsKeyImage());
	}

	@Test
	public void everyLanguageExplainsEveryMode() {
		for (String lang : new String[] { "en", "it", "de", "es", "fr", "pt", "zh" }) {
			I18n.setLanguage(lang);
			CrypterGuide.Palette p = new CrypterGuide.Palette();
			p.text = Color.WHITE;
			p.muted = Color.GRAY;
			p.link = Color.CYAN;
			p.content = Color.BLACK;
			p.accent = Color.BLUE;
			String html = CrypterGuide.html(p);
			int at = Math.max(html.indexOf("crypter.note_"), html.indexOf("crypter.guide_"));
			assertFalse(lang + ": an id has no text: " + (at < 0 ? "" : html.substring(Math.max(0, at - 40), Math.min(html.length(), at + 60))), at >= 0);
			for (CryptoMode m : CrypterScore.sortedModes()) {
				SecurityRating r = CrypterScore.of(m, new CrypterSettings(), false);
				if (m != CryptoMode.CUSTOM) {
					assertTrue(lang + ": " + m + " missing", html.contains(r.score + "/10"));
				}
			}
			// the page must load in the viewer of the guide
			javax.swing.JEditorPane pane = new javax.swing.JEditorPane();
			pane.setEditorKit(new various.common.light.gui.IsolatedHtmlKit());
			pane.setText("<html><body>" + html + "</body></html>");
			assertTrue(pane.getDocument().getLength() > 500);
			assertFalse(CrypterScore.explainHtml(CrypterScore.of(CryptoMode.SECURE_ULTRA, new CrypterSettings(), true)).contains("crypter.score_"));
		}
	}

	/** The title of the guide was always white: on the light theme its band is pale and the text could not be read */
	@Test
	public void theTitleOfTheGuideIsReadableOnALightTheme() {
		CrypterGuide.Palette p = new CrypterGuide.Palette();
		p.text = new Color(0x1E1F22);
		p.muted = Color.GRAY;
		p.link = p.accent = new Color(0x3574F0);
		p.content = Color.WHITE;
		String page = CrypterGuide.html(p);
		String banner = page.substring(0, page.indexOf("</table>"));
		assertFalse(banner, banner.contains("#ffffff"));
		assertTrue(banner, banner.contains(CrypterScore.hex(p.text)));
	}
}
