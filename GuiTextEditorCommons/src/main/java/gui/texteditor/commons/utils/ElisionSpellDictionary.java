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
package gui.texteditor.commons.utils;

import java.io.IOException;
import java.io.Reader;
import java.util.Locale;

import org.fife.com.swabunga.spell.engine.SpellDictionaryHashMap;

/**
 * Plain word list that also accepts elided forms ("dell'azienda", "c'\u00e8") when both parts are listed:
 * the elided one with its apostrophe ("dell'") and the word after it.
 */
public class ElisionSpellDictionary extends SpellDictionaryHashMap {

	public ElisionSpellDictionary(Reader wordList) throws IOException {
		super(wordList);
	}

	@Override
	public boolean isCorrect(String word) {
		if (super.isCorrect(word)) {
			return true;
		}
		int apostrophe = word.indexOf('\'');
		if (apostrophe <= 0 || apostrophe == word.length() - 1) {
			return false;
		}
		return super.isCorrect(word.substring(0, apostrophe + 1).toLowerCase(Locale.ROOT))
				&& super.isCorrect(word.substring(apostrophe + 1));
	}
}
