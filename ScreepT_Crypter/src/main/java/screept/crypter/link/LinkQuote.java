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
package screept.crypter.link;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Replies and reactions. Both travel as texts like any other, so they wait, go through the server, enter the groups, the history
 * and the backups as every text does, and who has an older version reads them anyway:
 *
 * <pre>
 * &gt; the first words of the message          a reply to a message of who receives it ("&gt;&gt;" = of who writes)
 * the answer
 *
 * (emoji)                                     a reaction; the cross alone takes it back
 * &gt; the first words of the message
 * </pre>
 *
 * In a group the first words begin with "Name: ". When more messages begin the same way "#2 " says that it is the last but one, and
 * so on. Which message is meant, and whose it is, is looked for among the messages that are here: a quote cannot put in somebody's
 * mouth words they never wrote, it stays a quote of nobody.
 */
public final class LinkQuote {

	/** In place of the emoji: the reaction is taken back */
	public static final String NONE = "\u2715";
	private static final int SNIPPET = 100;
	private static final int MAX_EMOJI = 40;
	private static final String FILE = "\uD83D\uDCCE ";

	/** Null for a reply */
	public final String emoji;
	/** Of who writes, not of who receives. Always false in a group, where the name says it */
	public final boolean own;
	/** 1 = the last message that begins so */
	public final int back;
	public final String snippet;
	/** The answer; empty for a reaction */
	public final String body;

	private LinkQuote(String emoji, boolean own, int back, String snippet, String body) {
		this.emoji = emoji;
		this.own = own;
		this.back = back;
		this.snippet = snippet;
		this.body = body;
	}

	public boolean isReaction() {
		return emoji != null;
	}

	/** Null for a text that is neither a reply nor a reaction */
	public static LinkQuote of(String text) {
		int end = text.indexOf('\n');
		if (end <= 0) {
			return null;
		}
		String first = text.substring(0, end);
		String rest = text.substring(end + 1);
		if (text.charAt(0) == '>') {
			return rest.trim().isEmpty() ? null : quote(null, first, rest);
		}
		return rest.startsWith(">") && rest.indexOf('\n') < 0 && (first.equals(NONE) || isEmoji(first)) ? quote(first, rest, "") : null;
	}

	private static LinkQuote quote(String emoji, String line, String body) {
		boolean own = line.startsWith(">> ");
		if (!own && !line.startsWith("> ")) {
			return null;
		}
		String said = line.substring(own ? 3 : 2);
		int back = 1;
		int digits = ordinal(said);
		if (digits > 0) {
			back = Math.max(1, Integer.parseInt(said.substring(1, 1 + digits)));
			said = said.substring(digits + 2);
		}
		return said.trim().isEmpty() ? null : new LinkQuote(emoji, own, back, said, body);
	}

	/** How many digits has the "#2 " at the beginning; 0 when there is none */
	private static int ordinal(String said) {
		int i = 1;
		while (i < said.length() && i < 6 && said.charAt(i) >= '0' && said.charAt(i) <= '9') {
			i++;
		}
		return said.startsWith("#") && i > 1 && i < said.length() && said.charAt(i) == ' ' ? i - 1 : 0;
	}

	/** A short run of symbols, without letters: what comes from a contact is shown only if it can be one */
	public static boolean isEmoji(String s) {
		if (s.isEmpty() || s.length() > MAX_EMOJI) {
			return false;
		}
		boolean symbol = false;
		for (int i = 0; i < s.length();) {
			int c = s.codePointAt(i);
			i += Character.charCount(c);
			boolean key = c >= '0' && c <= '9' || c == '#' || c == '*'; // the keys of the phone: a digit, FE0F, 20E3
			boolean joiner = c == 0x200D || c == 0x20E3 || c >= 0xFE00 && c <= 0xFE0F || c >= 0xE0020 && c <= 0xE007F;
			if (!key && !joiner) {
				if (c != 0xA9 && c != 0xAE && c < 0x203C || Character.isLetter(c) && c != 0x2139 || Character.isWhitespace(c) || c >= 0x3040 && c < 0x1F000 && c != 0x3297 && c != 0x3299) {
					return false;
				}
				symbol = true;
			}
			symbol |= c == 0x20E3;
		}
		return symbol;
	}

	/** The words without the quote before them */
	public static String body(String text) {
		LinkQuote q = of(text);
		return q == null ? text : q.isReaction() ? "" : q.body;
	}

	/** For the list of the chats and the notifications: one line, without the quote. Empty for a reaction taken back */
	public static String preview(String text) {
		LinkQuote q = of(text);
		if (q != null && q.isReaction()) {
			return q.emoji.equals(NONE) ? "" : q.emoji + " \u201C" + q.snippet + "\u201D";
		}
		return (q == null ? text : q.body).replace('\n', ' ');
	}

	/** What the user typed, so that by chance it is not taken for a reaction, which is not shown as a text */
	public static String typed(String text) {
		LinkQuote q = of(text);
		return q == null || !q.isReaction() ? text : text.replaceFirst("\n", " \n");
	}

	/** The first words of a message, on one line */
	static String snippet(String text, String fileName) {
		String s = LinkSessionManager.clean(fileName == null ? body(text) : FILE + LinkFiles.safeName(fileName)).replaceAll("\\s+", " ").trim();
		if (s.length() <= SNIPPET) {
			return s;
		}
		return s.substring(0, Character.isHighSurrogate(s.charAt(SNIPPET - 1)) ? SNIPPET - 1 : SNIPPET) + "\u2026";
	}

	// -------------------------------------------------------------------------------------- in a conversation

	/** How to read a line of the conversation, whatever class it is */
	public interface Lines<T> {
		boolean mine(T line);

		/** The name in the group; null in a chat between two */
		String author(T line);

		String text(T line);

		/** Null for a text */
		String file(T line);

		/** Tells two people with the same name apart */
		default String who(T line) {
			return author(line);
		}
	}

	public static final class Reaction<T> {
		public final String emoji;
		public final boolean mine;
		/** The name in the group; null in a chat between two */
		public final String author;
		/** The line it came with */
		public final T line;

		Reaction(String emoji, boolean mine, String author, T line) {
			this.emoji = emoji;
			this.mine = mine;
			this.author = author;
			this.line = line;
		}
	}

	/** The conversation as it is shown: the reactions are not lines any more, they are under their message */
	public static final class Folded<T> {
		public final List<T> lines = new ArrayList<T>();
		/** The message each reply answers to; nothing when it is not here (deleted, never seen, or never written) */
		public final Map<T, T> quoted = new IdentityHashMap<T, T>();
		private final Map<T, Map<String, Reaction<T>>> reactions = new IdentityHashMap<T, Map<String, Reaction<T>>>();
		/** Every line that was a reaction to a message, the ones taken back too: they go away with it */
		private final Map<T, List<T>> behind = new IdentityHashMap<T, List<T>>();

		/** One for each person, in the order they came */
		public List<Reaction<T>> reactions(T line) {
			Map<String, Reaction<T>> all = reactions.get(line);
			return all == null ? Collections.<Reaction<T>>emptyList() : new ArrayList<Reaction<T>>(all.values());
		}

		public List<T> behind(T line) {
			List<T> all = behind.get(line);
			return all == null ? Collections.<T>emptyList() : all;
		}
	}

	public static <T> Folded<T> fold(List<T> lines, Lines<T> view) {
		Folded<T> out = new Folded<T>();
		Map<String, List<T>> begins = new HashMap<String, List<T>>();
		for (T line : lines) {
			boolean mine = view.mine(line);
			String author = view.author(line);
			LinkQuote q = view.file(line) == null ? of(view.text(line)) : null;
			T target = null;
			if (q != null) {
				// "of who writes": seen from here it is mine when the line is
				List<T> same = begins.get(author == null ? (q.own == mine) + q.snippet : q.snippet);
				target = same == null || same.size() < q.back ? null : same.get(same.size() - q.back);
			}
			if (q != null && q.isReaction()) {
				if (target != null) {
					Map<String, Reaction<T>> all = out.reactions.computeIfAbsent(target, t -> new LinkedHashMap<String, Reaction<T>>());
					String who = mine + "/" + view.who(line);
					all.remove(who);
					if (!q.emoji.equals(NONE)) {
						all.put(who, new Reaction<T>(q.emoji, mine, author, line));
					}
					out.behind.computeIfAbsent(target, t -> new ArrayList<T>()).add(line);
				}
				continue; // without its message it says nothing
			}
			out.lines.add(line);
			if (target != null) {
				out.quoted.put(line, target);
			}
			begins.computeIfAbsent(name(line, view), k -> new ArrayList<T>()).add(line);
		}
		return out;
	}

	/** A reaction to a message that is not here (any more): nothing of it is shown. Looks from the end, where it nearly always is */
	public static <T> boolean saysNothing(List<T> lines, Lines<T> view, T reaction) {
		LinkQuote q = view.file(reaction) == null ? of(view.text(reaction)) : null;
		if (q == null || !q.isReaction()) {
			return false;
		}
		String meant = view.author(reaction) == null ? (q.own == view.mine(reaction)) + q.snippet : q.snippet;
		int found = 0;
		boolean before = false;
		for (int i = lines.size() - 1; i >= 0; i--) {
			T line = lines.get(i);
			if (!before) {
				before = line == reaction;
				continue;
			}
			LinkQuote own = view.file(line) == null ? of(view.text(line)) : null;
			if ((own == null || !own.isReaction()) && name(line, view).equals(meant) && ++found == q.back) {
				return false;
			}
		}
		return true;
	}

	/**
	 * The reactions count from the end which one of the same words they mean: when one of those is deleted they have to be written again,
	 * or they would move to another message.
	 *
	 * @return the new text of each reaction that changes
	 */
	public static <T> Map<T, String> without(List<T> lines, Lines<T> view, T deleted) {
		Map<T, String> out = new IdentityHashMap<T, String>();
		int from = -1;
		for (int i = 0; i < lines.size(); i++) {
			from = lines.get(i) == deleted ? i : from;
		}
		LinkQuote own = view.file(deleted) == null ? of(view.text(deleted)) : null;
		if (from < 0 || own != null && own.isReaction()) {
			return out;
		}
		String name = name(deleted, view);
		int after = 0; // the same words, written after the one that goes away
		for (T line : lines.subList(from + 1, lines.size())) {
			LinkQuote q = view.file(line) == null ? of(view.text(line)) : null;
			if (q == null || !q.isReaction()) {
				after += name(line, view).equals(name) ? 1 : 0;
				continue;
			}
			String meant = view.author(line) == null ? (q.own == view.mine(line)) + q.snippet : q.snippet;
			if (meant.equals(name) && q.back > after + 1) {
				int back = q.back - 1;
				out.put(line, q.emoji + "\n" + (q.own ? ">> " : "> ") + (back > 1 || ordinal(q.snippet) > 0 ? "#" + back + " " : "") + q.snippet);
			}
		}
		return out;
	}

	private static <T> String name(T line, Lines<T> view) {
		String s = snippet(view.text(line), view.file(line));
		return view.author(line) == null ? view.mine(line) + s : said(view.author(line), s);
	}

	private static String said(String author, String snippet) {
		return LinkSessionManager.clean(author).replaceAll("\\s+", " ").trim() + ": " + snippet;
	}

	/** The line that names a message of the conversation, written by us; null when it has no words to name it by */
	private static <T> String refer(List<T> lines, Lines<T> view, T target) {
		String snippet = snippet(view.text(target), view.file(target));
		if (snippet.isEmpty()) {
			return null;
		}
		String author = view.author(target);
		String name = name(target, view);
		int back = 0;
		for (int i = lines.size() - 1; i >= 0; i--) {
			T line = lines.get(i);
			LinkQuote q = view.file(line) == null ? of(view.text(line)) : null;
			if ((q == null || !q.isReaction()) && name(line, view).equals(name)) {
				back++;
			}
			if (line == target) {
				break;
			}
		}
		String said = author == null ? snippet : said(author, snippet);
		return (author == null && view.mine(target) ? ">> " : "> ") + (back > 1 || ordinal(said) > 0 ? "#" + back + " " : "") + said;
	}

	/** A reply to a message, ready to be sent */
	public static <T> String reply(List<T> lines, Lines<T> view, T target, String body) {
		String to = refer(lines, view, target);
		return to == null ? typed(body) : to + "\n" + body;
	}

	/** A reaction, ready to be sent; {@link #NONE} takes back the one before. Null when the message has no words to name it by */
	public static <T> String reaction(List<T> lines, Lines<T> view, T target, String emoji) {
		String to = refer(lines, view, target);
		return to == null ? null : emoji + "\n" + to;
	}
}
