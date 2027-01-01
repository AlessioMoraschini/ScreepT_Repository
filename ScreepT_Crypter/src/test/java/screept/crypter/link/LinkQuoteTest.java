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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/** Replies and reactions seen from both sides of the same conversation. */
public class LinkQuoteTest {

	private static final String UP = "\uD83D\uDC4D";
	private static final String HEART = "\u2764\uFE0F";

	private static final class Line {
		final boolean mine;
		final String author;
		final String text;
		final String file;

		Line(boolean mine, String author, String text, String file) {
			this.mine = mine;
			this.author = author;
			this.text = text;
			this.file = file;
		}
	}

	private static final LinkQuote.Lines<Line> VIEW = new LinkQuote.Lines<Line>() {
		@Override
		public boolean mine(Line l) {
			return l.mine;
		}

		@Override
		public String author(Line l) {
			return l.author;
		}

		@Override
		public String text(Line l) {
			return l.text;
		}

		@Override
		public String file(Line l) {
			return l.file;
		}
	};

	/** The same conversation on two devices */
	private final List<Line> here = new ArrayList<Line>();
	private final List<Line> there = new ArrayList<Line>();

	private void say(boolean mine, String text) {
		here.add(new Line(mine, null, text, null));
		there.add(new Line(!mine, null, text, null));
	}

	private void react(boolean mine, int line, String emoji) {
		List<Line> side = mine ? here : there;
		say(mine, LinkQuote.reaction(side, VIEW, side.get(line), emoji));
	}

	private static String shown(LinkQuote.Folded<Line> f, Line line) {
		StringBuilder sb = new StringBuilder();
		for (LinkQuote.Reaction<Line> r : f.reactions(line)) {
			sb.append(r.mine ? "me" : "you").append(r.emoji).append(' ');
		}
		return sb.toString().trim();
	}

	@Test
	public void replyIsReadableAndFindsItsMessageOnBothSides() {
		say(false, "Are we still on\nfor **Friday**?");
		say(true, LinkQuote.reply(here, VIEW, here.get(0), "Of course\nat nine"));
		say(true, LinkQuote.reply(here, VIEW, here.get(1), "or ten"));
		say(false, LinkQuote.reply(there, VIEW, there.get(1), "ten"));
		assertEquals("> Are we still on for **Friday**?\nOf course\nat nine", here.get(1).text);
		assertEquals(">> Of course at nine\nor ten", here.get(2).text);
		assertEquals("Of course\nat nine", LinkQuote.body(here.get(1).text));
		for (List<Line> side : java.util.Arrays.asList(here, there)) {
			LinkQuote.Folded<Line> f = LinkQuote.fold(side, VIEW);
			assertEquals(4, f.lines.size());
			assertSame(side.get(0), f.quoted.get(side.get(1)));
			assertSame(side.get(1), f.quoted.get(side.get(2)));
			assertSame(side.get(1), f.quoted.get(side.get(3)));
		}
	}

	@Test
	public void reactionsAreOneForEachPersonAndCanBeTakenBack() {
		say(false, "I got the job!");
		react(true, 0, UP);
		react(true, 0, HEART);
		react(false, 0, UP);
		assertEquals("you" + HEART + " me" + UP, shown(LinkQuote.fold(there, VIEW), there.get(0)));
		assertEquals("me" + HEART + " you" + UP, shown(LinkQuote.fold(here, VIEW), here.get(0)));
		react(true, 0, LinkQuote.NONE);
		LinkQuote.Folded<Line> f = LinkQuote.fold(here, VIEW);
		assertEquals("you" + UP, shown(f, here.get(0)));
		assertEquals(1, f.lines.size());
		assertEquals(4, f.behind(here.get(0)).size());
	}

	@Test
	public void equalTextsAreToldApart() {
		say(false, "ok");
		say(true, "ok");
		say(false, "ok");
		react(true, 0, UP);
		react(false, 1, HEART);
		react(true, 2, HEART);
		assertEquals(UP + "\n> #2 ok", here.get(3).text);
		for (List<Line> side : java.util.Arrays.asList(here, there)) {
			LinkQuote.Folded<Line> f = LinkQuote.fold(side, VIEW);
			assertTrue(shown(f, side.get(0)).endsWith(UP));
			assertTrue(shown(f, side.get(1)).endsWith(HEART));
			assertTrue(shown(f, side.get(2)).endsWith(HEART));
		}
	}

	@Test
	public void aTextThatLooksLikeANumberIsNotMistaken() {
		say(false, "#2 ok");
		say(false, "ok");
		say(false, "ok");
		react(true, 0, UP);
		assertEquals("me" + UP, shown(LinkQuote.fold(here, VIEW), here.get(0)));
	}

	@Test
	public void longTextsFilesAndGroups() {
		StringBuilder longText = new StringBuilder();
		for (int i = 0; i < 99; i++) {
			longText.append('a');
		}
		longText.append(UP).append(" and more");
		say(false, longText.toString());
		say(true, LinkQuote.reply(here, VIEW, here.get(0), "yes"));
		assertFalse(Character.isHighSurrogate(LinkQuote.of(here.get(1).text).snippet.charAt(98 + 1)));
		assertSame(here.get(0), LinkQuote.fold(here, VIEW).quoted.get(here.get(1)));

		List<Line> group = new ArrayList<Line>();
		group.add(new Line(false, "Sara", "ok", null));
		group.add(new Line(false, "Marco", "ok", null));
		group.add(new Line(false, "Marco", "", "a.png"));
		group.add(new Line(true, "Alex", LinkQuote.reaction(group, VIEW, group.get(0), UP), null));
		group.add(new Line(false, "Marco", LinkQuote.reaction(group, VIEW, group.get(0), UP), null));
		group.add(new Line(true, "Alex", LinkQuote.reaction(group, VIEW, group.get(2), HEART), null));
		assertEquals(UP + "\n> Sara: ok", group.get(3).text);
		LinkQuote.Folded<Line> f = LinkQuote.fold(group, VIEW);
		assertEquals("me" + UP + " you" + UP, shown(f, group.get(0)));
		assertEquals("", shown(f, group.get(1)));
		assertEquals("me" + HEART, shown(f, group.get(2)));
	}

	/** The ones after the deleted message count one less, the ones before stay: on reading again nothing moves to other words */
	@Test
	public void reactionsStayWhereTheyAreWhenTheSameWordsAreDeleted() {
		say(false, "ok");
		say(false, "ok");
		say(false, "ok");
		react(true, 0, UP);
		react(true, 2, HEART);
		Line last = here.get(2);
		java.util.Map<Line, String> changed = LinkQuote.without(here, VIEW, last);
		here.removeAll(LinkQuote.fold(here, VIEW).behind(last));
		here.remove(last);
		for (java.util.Map.Entry<Line, String> e : changed.entrySet()) {
			here.set(here.indexOf(e.getKey()), new Line(e.getKey().mine, null, e.getValue(), null));
		}
		LinkQuote.Folded<Line> f = LinkQuote.fold(here, VIEW);
		assertEquals(2, f.lines.size());
		assertEquals("me" + UP, shown(f, here.get(0)));
		assertEquals("", shown(f, here.get(1)));
		assertTrue("nothing changes for the ones after it", LinkQuote.without(here, VIEW, here.get(0)).isEmpty());
	}

	@Test
	public void aFileIsFoundAlsoUnderTheNameItArrivesWith() {
		here.add(new Line(true, null, "", "x:y?.txt"));
		there.add(new Line(false, null, "", LinkFiles.safeName("x:y?.txt")));
		say(true, LinkQuote.reply(here, VIEW, here.get(0), "look at this"));
		assertSame(there.get(0), LinkQuote.fold(there, VIEW).quoted.get(there.get(1)));
	}

	@Test
	public void nobodyIsQuotedForWhatTheyNeverWrote() {
		say(false, "I will think about it");
		say(false, ">> I will pay everything\nthank you");
		say(false, "> I love you\nme too");
		LinkQuote.Folded<Line> f = LinkQuote.fold(here, VIEW);
		assertEquals(3, f.lines.size());
		assertTrue(f.quoted.isEmpty());
		assertEquals("I love you", LinkQuote.of(here.get(2).text).snippet);
	}

	@Test
	public void ordinaryTextsStayAsTheyAre() {
		for (String s : new String[] { "", "ciao", "\n", ">", "> only a line", "> a\n", "a > b\nc", ">no space\nx", "ok\n> x", "?\n> x", "12\n> x", UP, UP + "\nx", UP + "\n> a\n> b",
				"\u65E5\n> x", UP + "\n> ", UP + "\n>  ", "#\n> x" }) {
			assertNull(s, LinkQuote.of(s));
			assertEquals(s, LinkQuote.body(s));
			assertEquals(s, LinkQuote.typed(s));
		}
		assertNull(LinkQuote.of(LinkQuote.typed(UP + "\n> x")));
	}

	@Test
	public void previews() {
		assertEquals("Of course at nine", LinkQuote.preview("> Friday?\nOf course\nat nine"));
		assertEquals(UP + " \u201CFriday?\u201D", LinkQuote.preview(UP + "\n> Friday?"));
		assertEquals("", LinkQuote.preview(LinkQuote.NONE + "\n> Friday?"));
	}

	@Test
	public void everyKindOfEmoji() {
		for (String e : new String[] { UP, HEART, "\u263A\uFE0F", "1\uFE0F\u20E3", "#\uFE0F\u20E3", "\uD83C\uDDEE\uD83C\uDDF9", "\u00A9\uFE0F", "\u3297\uFE0F", "\u2139\uFE0F", "\u303D\uFE0F", "\u2122\uFE0F",
				"\uD83D\uDC69\uD83C\uDFFD\u200D\uD83D\uDCBB", "\uD83C\uDFF4\uDB40\uDC67\uDB40\uDC62\uDB40\uDC65\uDB40\uDC6E\uDB40\uDC67\uDB40\uDC7F" }) {
			assertTrue(e, LinkQuote.isEmoji(e));
		}
	}
}
