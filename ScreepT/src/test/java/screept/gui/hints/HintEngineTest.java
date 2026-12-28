package screept.gui.hints;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.List;

import org.junit.Test;

import various.common.light.i18n.I18n;

/** No window: it runs headless too */
public class HintEngineTest {

	private static final long LATER = HintEngine.FIRST_MINUTES_MS + 1;
	private final HintEngine engine = new HintEngine(Hint.ALL, 0);

	private Hint use(String feature, int times, long now) {
		Hint hint = null;
		for (int i = 0; i < times; i++) {
			engine.used(feature);
			hint = engine.suggestAfter(feature, now);
		}
		return hint;
	}

	private static String id(Hint hint) {
		return hint == null ? null : hint.id;
	}

	@Test
	public void everySectionIsPresentedOnceFromTheFirstSecond() {
		assertEquals("terminal", id(engine.suggestIn("home")));
		assertEquals("not on screen yet: it comes again", "terminal", id(engine.suggestIn("home")));
		engine.shown(engine.suggestIn("home"), "home", 1000);
		assertNull(engine.suggestIn("home"));
		assertEquals("no pause between two sections", "file.editor", id(engine.suggestIn("editor")));
		engine.used("file.editor");
		assertEquals("what is known is not told", "symbols", id(engine.suggestIn("editor")));
		assertNull(engine.suggestIn("SnakeFrame"));
	}

	@Test
	public void presentedSectionsAreRemembered() {
		engine.shown(engine.suggestIn("editor"), "editor", 0);
		HintEngine again = new HintEngine(Hint.ALL, 0);
		again.load(engine.usesAsText(), engine.seenAsText());
		assertNull(again.suggestIn("editor"));
		assertEquals("terminal", id(again.suggestIn("home")));
	}

	@Test
	public void onlyAfterSomeUses() {
		assertNull(use("find", 1, 0));
		assertEquals("search.files", id(use("find", 1, 0)));
	}

	@Test
	public void neverForWhatIsKnownOrAlreadySuggested() {
		engine.used("logsearch");
		assertNull(use("file.log", 3, LATER));
		Hint hint = use("goto", 2, LATER);
		assertEquals("symbols", hint.id);
		engine.shown(hint, null, LATER);
		assertEquals("map", id(use("goto", 1, LATER + HintEngine.PAUSE_MS)));
	}

	@Test
	public void shortPausesAtFirstThenLongOnesAndAFewForEachSession() {
		engine.shown(use("find", 2, 0), null, 0);
		assertNull(use("file.log", 1, HintEngine.SHORT_PAUSE_MS - 1));
		assertEquals("logsearch", id(use("file.log", 1, HintEngine.SHORT_PAUSE_MS)));
		long now = LATER;
		engine.shown(Hint.ALL.get(0), null, now);
		assertNull(use("goto", 2, now + HintEngine.PAUSE_MS - 1));
		int shown = 2;
		for (Hint hint : Hint.ALL) {
			now += HintEngine.PAUSE_MS;
			Hint suggested = use(hint.triggers.get(0), HintEngine.MAX_COUNT, now);
			if (suggested != null) {
				engine.shown(suggested, null, now);
				shown++;
			}
		}
		assertEquals(HintEngine.MAX_PER_SESSION, shown);
	}

	@Test
	public void theArrowsGoThroughAllOfThemFromTheSection() {
		Hint first = engine.suggestIn("editor");
		List<Hint> order = engine.startingFrom(first, "editor");
		assertEquals(Hint.ALL.size(), order.size());
		assertEquals(Hint.ALL.size(), new HashSet<Hint>(order).size());
		assertEquals(first, order.get(0));
		assertTrue(order.get(1).sections.contains("editor"));
		assertEquals("then by importance", Hint.ALL, engine.startingFrom(Hint.ALL.get(0), null));
	}

	@Test
	public void savedAndReadAgain() {
		use("find", 20, 0);
		assertFalse("at the limit nothing is written any more", engine.used("find"));
		engine.shown(Hint.ALL.get(0), null, 0);
		HintEngine again = new HintEngine(Hint.ALL, 0);
		again.load(engine.usesAsText(), engine.seenAsText());
		assertEquals(HintEngine.MAX_COUNT, again.uses("find"));
		assertFalse(again.isNew(Hint.ALL.get(0)));
		again.load("broken,,a:b,:3,x:99999", null);
		again.load(null, "");
		assertEquals(0, again.uses("a"));
	}

	@Test
	public void theWindowStartsFromTheMostImportantUnknown() {
		assertEquals(0, engine.firstUnknown());
		engine.used(Hint.ALL.get(0).id);
		assertTrue(engine.seen(Hint.ALL.get(1)));
		assertFalse("already told", engine.seen(Hint.ALL.get(1)));
		assertEquals(2, engine.firstUnknown());
		assertEquals(1, engine.discovered());
		for (Hint hint : Hint.ALL) {
			engine.seen(hint);
		}
		assertEquals("all known: from the beginning", 0, engine.firstUnknown());
	}

	@Test
	public void everyHintHasItsTextInEveryLanguage() {
		String before = I18n.getLanguage();
		try {
			for (String language : new String[] {"en", "it", "de", "es", "fr", "pt", "zh"}) {
				I18n.setLanguage(language);
				for (Hint hint : Hint.ALL) {
					assertFalse(language + " " + hint.id, hint.title().isEmpty() || hint.title().startsWith("hint."));
					assertFalse(language + " " + hint.id, hint.text().isEmpty());
					assertNotNull(hint.key());
					assertFalse("raw key " + hint.key(), hint.key().contains("@"));
				}
			}
		} finally {
			I18n.setLanguage(before);
		}
	}
}
