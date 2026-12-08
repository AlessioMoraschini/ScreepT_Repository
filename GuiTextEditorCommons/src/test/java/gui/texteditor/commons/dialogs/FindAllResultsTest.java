package gui.texteditor.commons.dialogs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.List;
import java.util.regex.Pattern;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rtextarea.SearchContext;
import org.junit.Test;

public class FindAllResultsTest {

	@Test
	public void listsEveryMatchWithItsLine() {
		RSyntaxTextArea area = new RSyntaxTextArea("alpha beta\nBeta gamma beta\nnothing\n");
		SearchContext ctx = new SearchContext("beta");
		ctx.setMatchCase(false);
		List<FindAllResults.Hit> hits = FindAllResults.collect(area, FindAllResults.toPattern(ctx));
		assertEquals(3, hits.size());
		assertEquals("1  alpha beta", hits.get(0).toString());
		assertEquals("2  Beta gamma beta", hits.get(1).toString());

		ctx.setMatchCase(true);
		assertEquals(2, FindAllResults.collect(area, FindAllResults.toPattern(ctx)).size());
	}

	@Test
	public void wholeWordRegexAndInvalidPattern() {
		RSyntaxTextArea area = new RSyntaxTextArea("cat concat cat.\n");
		SearchContext ctx = new SearchContext("cat");
		ctx.setWholeWord(true);
		assertEquals(2, FindAllResults.collect(area, FindAllResults.toPattern(ctx)).size());

		SearchContext rx = new SearchContext("c.t");
		rx.setRegularExpression(true);
		Pattern p = FindAllResults.toPattern(rx);
		assertEquals(3, FindAllResults.collect(area, p).size());

		SearchContext bad = new SearchContext("(");
		bad.setRegularExpression(true);
		assertNull(FindAllResults.toPattern(bad));
		assertNull(FindAllResults.toPattern(new SearchContext("")));
	}
}
