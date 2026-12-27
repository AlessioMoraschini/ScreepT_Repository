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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.StringReader;

import org.junit.Test;

public class ElisionSpellDictionaryTest {

	private static ElisionSpellDictionary dictionary() throws Exception {
		return new ElisionSpellDictionary(new StringReader("l'\ndell'\nc'\nalbero\nazienda\n\u00e8\n"));
	}

	@Test
	public void acceptsElidedFormsMadeOfListedParts() throws Exception {
		for (String word : new String[] { "albero", "l'albero", "L'albero", "dell'azienda", "c'\u00e8", "Dell'Azienda" }) {
			assertTrue(word, dictionary().isCorrect(word));
		}
	}

	@Test
	public void rejectsWrongParts() throws Exception {
		for (String word : new String[] { "xqzz", "dell'xqzz", "xq'albero", "'albero", "l'l'albero" }) {
			assertFalse(word, dictionary().isCorrect(word));
		}
	}
}
