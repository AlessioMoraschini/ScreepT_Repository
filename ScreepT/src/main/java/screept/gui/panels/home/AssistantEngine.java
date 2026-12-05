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
package screept.gui.panels.home;

import maingUI.AppContext;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.Locale;
import java.util.Random;

import various.common.light.i18n.I18n;

import resources.GeneralConfig;
import screept.gui.panels.home.HomeTerminalSession.Kind;

/**
 * Brain of the home terminal: built-in commands and, for everything else, a search in the documentation
 * ({@link AssistantKnowledge}). Replies are plain text with a bit of character; nothing is generated and nothing
 * leaves the machine. Runs on the assistant thread: it must not touch Swing, UI work goes in {@link Reply#uiAction}.
 */
final class AssistantEngine {

	private static final Random RANDOM = new Random();

	/** One of the variants of a text: the translations keep them separated by | */
	private static String pick(String id) {
		String[] variants = I18n.t(id).split("\\|");
		return variants[RANDOM.nextInt(variants.length)];
	}

	/** What the terminal shows for a question */
	static final class Reply {
		static final class Entry {
			final Kind kind;
			final String text;

			Entry(Kind kind, String text) {
				this.kind = kind;
				this.text = text;
			}
		}

		final List<Entry> entries = new ArrayList<>();
		boolean clear;
		/** Work to do on the EDT after the lines are shown */
		Runnable uiAction;

		Reply add(Kind kind, String text) {
			entries.add(new Entry(kind, text));
			return this;
		}
	}

	private AssistantEngine() {
	}

	static Reply reply(String question, HomeTerminalSession session) {

		String normalized = AssistantKnowledge.normalize(question).trim().replaceAll("[?!.]+$", "").trim();
		Reply reply = new Reply();
		String[] words = normalized.split("\\s+");
		String first = words[0];
		String rest = normalized.length() > first.length() ? normalized.substring(first.length()).trim() : "";

		if (isAny(normalized, "help", "?", "aiuto", "comandi", "commands", "man")) {
			return help(reply);
		}
		if (isAny(first, "clear", "cls", "pulisci")) {
			reply.clear = true;
			return reply;
		}
		if (isAny(normalized, "news", "novita", "what's new", "whats new", "what is new", "changelog", "ultime modifiche",
				"cosa c'e di nuovo", "cosa e cambiato", "ultimi aggiornamenti")) {
			return news(reply);
		}
		if (isAny(first, "shortcuts", "shortcut", "scorciatoie", "scorciatoia", "hotkeys", "tasti")) {
			return shortcuts(reply, rest);
		}
		if (isAny(normalized, "version", "versione", "ver")) {
			return reply.add(Kind.OUTPUT, GeneralConfig.APPLICATION_NAME);
		}
		if (isAny(normalized, "about", "who are you", "chi sei", "cosa sei", "what are you")) {
			return reply.add(Kind.TITLE, I18n.t("home.about_title"))
					.add(Kind.OUTPUT, I18n.t("home.about_1"))
					.add(Kind.OUTPUT, I18n.t("home.about_2"));
		}
		if (isAny(normalized, "whoami", "chi sono")) {
			return reply.add(Kind.OUTPUT, I18n.fmt("home.whoami", userName()));
		}
		if (isAny(first, "date", "time", "data", "ora")) {
			return reply.add(Kind.OUTPUT, new SimpleDateFormat("EEEE dd MMMM yyyy, HH:mm:ss", Locale.forLanguageTag(I18n.getLanguage())).format(new Date()));
		}
		if (isAny(normalized, "topics", "ls", "dir", "argomenti", "indice", "index", "sections")) {
			return topics(reply);
		}
		if (isAny(normalized, "eggs", "easter", "easter eggs", "easter egg", "uova", "segreti", "secrets")) {
			return eggs(reply);
		}
		if (isAny(normalized, "snake", "serpente")) {
			return launch(reply, session, "snake");
		}
		if (isAny(normalized, "puppynoid", "arkanoid", "breakout")) {
			return launch(reply, session, "puppynoid");
		}
		if (isAny(normalized, "cats", "cat", "gatti", "feo", "nano", "meow", "miao")) {
			return launch(reply, session, "cats");
		}
		if (isAny(normalized, "poem", "poetry", "poesia", "poema")) {
			return launch(reply, session, "poem");
		}
		if (isAny(normalized, "matrix", "replay", "pioggia", "rain", "animazione")) {
			return launch(reply, session, "matrix");
		}
		if (isAny(normalized, "bugs", "bug", "squash", "bug squasher", "insetti")) {
			return launch(reply, session, "bugs");
		}
		if (isAny(normalized, "cipher", "caesar", "breaker", "cifrario", "cipher breaker")) {
			return launch(reply, session, "cipher");
		}
		if (isAny(normalized, "typing", "typist", "wpm", "type", "dattilografia")) {
			return launch(reply, session, "typing");
		}
		if (isAny(normalized, "trivia", "quiz", "shortcut trivia", "indovinelli")) {
			return launch(reply, session, "trivia");
		}
		if (isAny(normalized, "fortune", "cookie", "quote", "citazione", "biscotto")) {
			return launch(reply, session, "fortune");
		}
		if (isAny(normalized, "glitch", "hack", "hacker", "breach", "impazzisci")) {
			return launch(reply, session, "glitch");
		}
		if (isAny(normalized, "jingle", "play", "music", "tune", "musica", "suona", "sigla", "melodia", "canzone")) {
			return launch(reply, session, "jingle");
		}
		if (first.equals("sudo")) {
			return reply.add(Kind.ERROR, I18n.fmt("home.sudo", userName()));
		}
		if (normalized.startsWith("rm ")) {
			return reply.add(Kind.ERROR, I18n.t("home.rm"));
		}
		if (isAny(normalized, "exit", "quit", "logout", "esci", "bye")) {
			return reply.add(Kind.OUTPUT, I18n.t("home.exit"));
		}
		if (isAny(normalized, "hello", "hi", "hey", "ciao", "salve", "buongiorno", "buonasera")) {
			return reply.add(Kind.OUTPUT, pick("home.greetings"));
		}
		if (isAny(normalized, "thanks", "thank you", "grazie", "thx", "grazie mille")) {
			return reply.add(Kind.OUTPUT, I18n.t("home.thanks"));
		}

		// "which shortcut saves a file": a shortcut question with the topic as filter
		if (mentionsShortcuts(normalized)) {
			String filter = shortcutFilter(normalized);
			if (!filter.isEmpty() && !AssistantKnowledge.get().shortcuts(filter, 1).isEmpty()) {
				return shortcuts(reply, filter);
			}
		}

		return search(reply, question, session);
	}

	private static final String[] SHORTCUT_WORDS = {"shortcut", "shortcuts", "scorciatoia", "scorciatoie", "tasti", "tasto", "hotkey", "hotkeys", "keybinding"};
	private static final String[] FILLER_WORDS = {"which", "what", "qual", "quale", "quali", "key", "keys", "combination", "combinazione", "per", "for", "to", "the", "a", "dove", "sono", "is", "are", "ci", "sono", "how", "come", "do", "i", "use", "usare", "premere", "press"};

	private static boolean mentionsShortcuts(String normalized) {
		for (String word : normalized.split(" +")) {
			for (String shortcutWord : SHORTCUT_WORDS) {
				if (word.equals(shortcutWord)) {
					return true;
				}
			}
		}
		return false;
	}

	/** Topic of a shortcut question, as the English word used in the guide */
	private static String shortcutFilter(String normalized) {
		StringBuilder filter = new StringBuilder();
		for (String word : normalized.split(" +")) {
			if (isAny(word, SHORTCUT_WORDS) || isAny(word, FILLER_WORDS) || word.length() < 3) {
				continue;
			}
			// one topic word is enough: more words would rarely appear together in a single line of the list
			return AssistantKnowledge.englishFor(word);
		}
		return filter.toString();
	}

	////////// COMMANDS ////////////////

	private static Reply help(Reply reply) {
		reply.add(Kind.TITLE, I18n.t("home.help_title"));
		reply.add(Kind.OUTPUT, I18n.t("home.help_intro"));
		reply.add(Kind.OUTPUT, "  news          " + I18n.t("home.help_news"));
		reply.add(Kind.OUTPUT, "  shortcuts     " + I18n.t("home.help_shortcuts"));
		reply.add(Kind.OUTPUT, "  topics        " + I18n.t("home.help_topics"));
		reply.add(Kind.OUTPUT, "  eggs          " + I18n.t("home.help_eggs"));
		reply.add(Kind.OUTPUT, "  clear         " + I18n.t("home.help_clear"));
		return reply;
	}

	private static Reply news(Reply reply) {
		AssistantKnowledge knowledge = AssistantKnowledge.get();
		String version = knowledge.latestVersion();
		if (version.isEmpty()) {
			return reply.add(Kind.ERROR, I18n.t("home.no_changelog"));
		}
		reply.add(Kind.TITLE, I18n.fmt("home.latest_version", version));
		if (!knowledge.latestHighlight().isEmpty()) {
			reply.add(Kind.OUTPUT, knowledge.latestHighlight());
		}
		List<String> changes = knowledge.latestChanges();
		for (int i = 0; i < Math.min(8, changes.size()); i++) {
			reply.add(Kind.OUTPUT, "  - " + trim(changes.get(i), 230));
		}
		if (changes.size() > 8) {
			reply.add(Kind.SOURCE, I18n.fmt("home.more_changes", changes.size() - 8));
		}
		return reply;
	}

	private static Reply shortcuts(Reply reply, String filter) {
		List<String> found = AssistantKnowledge.get().shortcuts(filter, 14);
		if (found.isEmpty()) {
			return reply.add(Kind.OUTPUT, filter.isEmpty() ? I18n.t("home.no_shortcuts") : I18n.fmt("home.no_shortcut_for", filter));
		}
		reply.add(Kind.TITLE, filter.isEmpty() ? I18n.t("home.shortcuts_title") : I18n.fmt("home.shortcuts_for", filter));
		for (String line : found) {
			reply.add(Kind.OUTPUT, "  " + line);
		}
		reply.add(Kind.SOURCE, I18n.t("home.shortcuts_full"));
		return reply;
	}

	private static Reply topics(Reply reply) {
		List<String> topics = AssistantKnowledge.get().topics();
		if (topics.isEmpty()) {
			return reply.add(Kind.ERROR, I18n.t("home.no_guide"));
		}
		reply.add(Kind.TITLE, I18n.t("home.topics_title"));
		StringBuilder row = new StringBuilder();
		for (String topic : topics) {
			if (row.length() + topic.length() > 70) {
				reply.add(Kind.OUTPUT, "  " + row);
				row.setLength(0);
			}
			row.append(row.length() == 0 ? "" : "  |  ").append(topic);
		}
		if (row.length() > 0) {
			reply.add(Kind.OUTPUT, "  " + row);
		}
		reply.add(Kind.SOURCE, I18n.t("home.topics_hint"));
		return reply;
	}

	private static Reply eggs(Reply reply) {
		reply.add(Kind.TITLE, I18n.t("home.eggs_title"));
		reply.add(Kind.OUTPUT, I18n.fmt("home.eggs_names", "snake, puppynoid, cats, poem, matrix, bugs, cipher, typing, trivia, fortune, glitch, jingle"));
		reply.add(Kind.OUTPUT, I18n.t("home.eggs_keys"));
		return reply;
	}

	/** Starts a registered easter egg with its line ("home.launch." + action) */
	private static Reply launch(Reply reply, HomeTerminalSession session, String action) {
		if (!session.hasAction(action)) {
			return reply.add(Kind.ERROR, I18n.t("home.unavailable"));
		}
		reply.add(Kind.OUTPUT, I18n.t("home.launch." + action));
		reply.uiAction = () -> session.runAction(action);
		return reply;
	}

	////////// DOCUMENTATION SEARCH ////////////////

	private static Reply search(Reply reply, String question, HomeTerminalSession session) {

		// how to reach a section: the real menus and shortcuts of this window
		List<MenuIndex.Entry> menuMatches = session.menuIndex().search(question, 4);
		boolean reach = MenuIndex.asksToReach(question);
		AssistantKnowledge.Answer answer = AssistantKnowledge.get().search(question);

		boolean named = !menuMatches.isEmpty() && session.menuIndex().covers(menuMatches.get(0), question);
		boolean explain = asksToExplain(question);
		if (!menuMatches.isEmpty() && (reach || !answer.found || (named && !explain))) {
			howToReach(reply, menuMatches);
			if (answer.found && !reach && relatedTitle(answer.title, menuMatches.get(0))) {
				// a hint about what it is, after the way to reach it
				for (String line : answer.lines) {
					if (line.length() >= 40) {
						reply.add(Kind.SOURCE, I18n.fmt("home.about_it", trim(line, 170)));
						break;
					}
				}
			}
			appendShortcuts(reply, question, menuMatches.get(0).shortcut != null);
			return reply;
		}
		if (!answer.found) {
			return notUnderstood(reply, answer);
		}

		reply.add(Kind.SYSTEM, pick("home.found_intros"));
		reply.add(Kind.TITLE, answer.title);
		for (String line : answer.lines) {
			reply.add(Kind.OUTPUT, "  - " + line);
		}
		// the user named an item of the menus: say where it is
		MenuIndex.Entry mentioned = namedByQuestion(menuMatches, question);
		if (mentioned != null) {
			reply.add(Kind.SOURCE, I18n.fmt("home.open_it", route(mentioned)));
		}
		appendShortcuts(reply, question, mentioned != null && mentioned.shortcut != null);
		StringBuilder source = new StringBuilder(I18n.t("changelog".equals(answer.source) ? "home.source_changelog" : "home.source_guide"));
		if (!answer.alsoSee.isEmpty()) {
			source.append("  |  ").append(I18n.fmt("home.see_also", String.join(", ", answer.alsoSee)));
		}
		reply.add(Kind.SOURCE, source.toString());
		return reply;
	}

	/**
	 * Keyboard shortcuts of the guide related to the question (the first topic word that has some), so that every answer
	 * also says "how to do it fast". Skipped when the menu route already gave the shortcut.
	 */
	private static void appendShortcuts(Reply reply, String question, boolean alreadyGiven) {
		if (alreadyGiven) {
			return;
		}
		for (String word : AssistantKnowledge.normalize(question).split("[^a-z0-9]+")) {
			if (word.length() < 3 || AssistantKnowledge.isStopWord(word) || isAny(word, SHORTCUT_WORDS) || isAny(word, FILLER_WORDS)) {
				continue;
			}
			List<String> found = AssistantKnowledge.get().shortcuts(AssistantKnowledge.englishFor(word), 3);
			if (!found.isEmpty()) {
				reply.add(Kind.TITLE, I18n.t("home.shortcuts_short"));
				for (String line : found) {
					reply.add(Kind.OUTPUT, "  - " + line);
				}
				return;
			}
		}
	}

	/** The documentation section talks about the menu item (they share a word) */
	private static boolean relatedTitle(String title, MenuIndex.Entry entry) {
		for (String stem : AssistantKnowledge.stems(title)) {
			if (entry.stems.contains(stem)) {
				return true;
			}
		}
		return false;
	}

	private static boolean asksToExplain(String question) {
		String normalized = " " + AssistantKnowledge.normalize(question) + " ";
		String[] markers = {" what is ", " what are ", " what does ", " cosa e ", " che cos", " che cosa ", " come funziona", " how does ",
				" how do ", " explain ", " spiega", " describe ", " descrivi", " cos'e ", " about "};
		for (String marker : markers) {
			if (normalized.contains(marker) && !MenuIndex.asksToReach(question)) {
				return true;
			}
		}
		return false;
	}

	/** Menu item whose every word is in the question, if any */
	private static MenuIndex.Entry namedByQuestion(List<MenuIndex.Entry> matches, String question) {
		Set<String> asked = AssistantKnowledge.queryStems(question);
		for (MenuIndex.Entry entry : matches) {
			if (!entry.submenu && asked.containsAll(AssistantKnowledge.stems(entry.text))) {
				return entry;
			}
		}
		return null;
	}

	private static String route(MenuIndex.Entry entry) {
		return entry.path + " > " + entry.text + (entry.shortcut != null ? "   [" + entry.shortcut + "]" : "");
	}

	private static Reply howToReach(Reply reply, List<MenuIndex.Entry> matches) {
		reply.add(Kind.SYSTEM, pick("home.reach_intros"));
		int shown = 0;
		for (MenuIndex.Entry entry : matches) {
			if (shown >= 2) {
				break;
			}
			reply.add(Kind.TITLE, entry.text);
			if (entry.submenu) {
				reply.add(Kind.OUTPUT, "  - " + I18n.fmt("home.menu_line", "Menu bar".equals(entry.path) ? entry.text : entry.path + " > " + entry.text));
			} else {
				reply.add(Kind.OUTPUT, "  - " + I18n.fmt("home.with_mouse", entry.path + " > " + entry.text));
				if (entry.shortcut != null) {
					reply.add(Kind.OUTPUT, "  - " + I18n.fmt("home.with_keyboard", entry.shortcut));
				} else {
					reply.add(Kind.OUTPUT, "  - " + I18n.t("home.no_accelerator"));
				}
			}
			shown++;
		}
		if (matches.size() > shown) {
			StringBuilder others = new StringBuilder();
			for (int i = shown; i < matches.size(); i++) {
				others.append(others.length() == 0 ? "" : ", ").append(matches.get(i).text);
			}
			reply.add(Kind.SOURCE, I18n.fmt("home.also", others));
		}
		return reply;
	}

	/** Nothing found: a smile, the closest things found, and an invitation to ask differently */
	private static Reply notUnderstood(Reply reply, AssistantKnowledge.Answer answer) {
		reply.add(Kind.OUTPUT, pick("home.not_found"));
		if (!answer.alsoSee.isEmpty()) {
			reply.add(Kind.SOURCE, I18n.fmt("home.closest", String.join(", ", answer.alsoSee)));
		}
		reply.add(Kind.SOURCE, I18n.t("home.try_again"));
		return reply;
	}

	////////// HELPERS ////////////////

	private static boolean isAny(String value, String... options) {
		for (String option : options) {
			if (value.equals(option)) {
				return true;
			}
		}
		return false;
	}

	private static String trim(String text, int max) {
		return text.length() <= max ? text : text.substring(0, max - 3) + "...";
	}

	private static String userName() {
		try {
			String name = AppContext.live().config().getGenOpt().getUserName();
			return name == null || name.isEmpty() ? I18n.t("home.default_user") : name;
		} catch (RuntimeException e) {
			return I18n.t("home.default_user");
		}
	}
}
