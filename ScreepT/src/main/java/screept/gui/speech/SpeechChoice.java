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
package screept.gui.speech;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import initializer.configs.impl.INItializer;
import initializer.configs.impl.om.SpeechOption;
import multimedia.conversion.speech.SpeechEngine;
import multimedia.conversion.speech.SpeechEngine.Choice;
import various.common.light.i18n.I18n;

/** The options of the user turned into what the engine has: a voice that no longer exists, or never chosen, becomes the recommended one */
final class SpeechChoice {

	private static final Map<String, String> NEW_LINE = new HashMap<String, String>();
	static {
		NEW_LINE.put("en", "newline, new line");
		NEW_LINE.put("it", "a capo, vai a capo, newline, new line");
		NEW_LINE.put("es", "nueva l\u00ednea, salto de l\u00ednea, newline");
		NEW_LINE.put("fr", "\u00e0 la ligne, nouvelle ligne, newline");
		NEW_LINE.put("de", "neue Zeile, newline");
		NEW_LINE.put("pt", "nova linha, newline");
		NEW_LINE.put("zh", "\u6362\u884c, newline");
	}

	private SpeechChoice() {
	}

	/** The words that start a new line in that language, separated by commas */
	static String newLine(SpeechOption options, String language) {
		String chosen = options.newLineOf(language);
		return chosen != null ? chosen : defaultNewLine(language);
	}

	static String defaultNewLine(String language) {
		return NEW_LINE.getOrDefault(language, NEW_LINE.get("en"));
	}

	static String language(SpeechOption options, SpeechEngine engine) {
		String wanted = options.language.isEmpty() ? I18n.getLanguage() : options.language;
		return engine.languages().contains(wanted) ? wanted : "en";
	}

	static Choice voice(SpeechOption options, SpeechEngine engine, String language) {
		return find(engine.voices(language), options.voiceOf(language));
	}

	static Choice model(SpeechOption options, SpeechEngine engine) {
		return find(engine.models(), options.model);
	}

	private static Choice find(List<Choice> choices, String id) {
		for (Choice choice : choices) {
			if (choice.id.equals(id)) {
				return choice;
			}
		}
		return choices.get(0);
	}

	static String languageName(String code) {
		I18n.Language language = I18n.getLanguageInfo(code);
		return language == null ? code : language.nativeName;
	}

	/** Name and description: "Paola - female voice" */
	static String describe(Choice choice) {
		return choice.name + " - " + I18n.t(choice.description);
	}

	static void save(INItializer config) {
		config.writeSpeechOptions();
		config.store();
	}
}
