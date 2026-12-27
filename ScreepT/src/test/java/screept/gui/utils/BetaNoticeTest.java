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
package screept.gui.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.ini4j.Wini;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import initializer.configs.impl.INItializer;
import various.common.light.i18n.I18n;

/** The disclaimer of Crypter and chat says what it must in every language, and is hidden only for who asked it */
public class BetaNoticeTest {

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void everyLanguageSaysBeta() {
		String before = I18n.getLanguage();
		try {
			for (I18n.Language language : I18n.LANGUAGES) {
				I18n.setLanguage(language.code);
				for (BetaNotice notice : BetaNotice.values()) {
					String text = notice.html().toLowerCase();
					assertTrue(language.code + " " + notice, text.contains("beta") || text.contains("b\u00eata") || text.contains("\u6d4b\u8bd5"));
					assertFalse("a text is missing: " + text, text.contains("beta.chat_text") || text.contains("beta.crypter_text") || text.contains("beta.no_warranty"));
				}
			}
		} finally {
			I18n.setLanguage(before);
		}
	}

	@Test
	public void eachNoticeIsHiddenOnItsOwnAndTheOldChoiceDoesNotCount() throws Exception {
		INItializer config = new INItializer(new Wini(folder.newFile("test.ini")));
		config.writeSingleValue(INItializer.GEN_OPT, "crypterBetaNoticeHidden", "true");
		assertFalse(BetaNotice.CRYPTER.isHidden(config));
		config.writeSingleValue(INItializer.GEN_OPT, "chatBetaNotice2Hidden", "true");
		assertTrue(BetaNotice.CHAT.isHidden(config));
		assertFalse(BetaNotice.CRYPTER.isHidden(config));
		assertTrue("hidden = no window at all", BetaNotice.CHAT.accept(null, config));
	}
}
