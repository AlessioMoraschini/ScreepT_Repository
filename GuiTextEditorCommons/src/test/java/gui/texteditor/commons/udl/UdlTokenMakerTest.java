/**
 * Copyright (C) 2019-2020 AM-Design-Development - (Alessio Moraschini)
 * Licensed under the Apache License, Version 2.0
 */
package gui.texteditor.commons.udl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;

import javax.swing.text.Segment;

import org.fife.ui.rsyntaxtextarea.RSyntaxDocument;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.Token;
import org.fife.ui.rsyntaxtextarea.TokenTypes;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class UdlTokenMakerTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static UserLanguage language(boolean caseSensitive) {
		return new UserLanguage("Tiny Script", Arrays.asList(".tiny", "TNY"), caseSensitive, "#", "/*", "*/", "\"'",
				Arrays.asList("if", "else", "while"), Arrays.asList("int", "text"));
	}

	private static Token tokens(UdlTokenMaker maker, String line, int initialType) {
		char[] chars = line.toCharArray();
		return maker.getTokenList(new Segment(chars, 0, chars.length), initialType, 0);
	}

	private static Token find(Token first, String lexeme) {
		for (Token t = first; t != null && t.isPaintable(); t = t.getNextToken()) {
			if (lexeme.equals(t.getLexeme())) {
				return t;
			}
		}
		return null;
	}

	@Test
	public void keywordsTypesNumbersStringsAndComments() {
		UdlTokenMaker maker = new UdlTokenMaker(language(true));
		Token t = tokens(maker, "if x1 = 42 \"a b\" int # note", TokenTypes.NULL);
		assertEquals(TokenTypes.RESERVED_WORD, find(t, "if").getType());
		assertEquals(TokenTypes.IDENTIFIER, find(t, "x1").getType());
		assertEquals(TokenTypes.OPERATOR, find(t, "=").getType());
		assertEquals(TokenTypes.LITERAL_NUMBER_DECIMAL_INT, find(t, "42").getType());
		assertEquals(TokenTypes.LITERAL_STRING_DOUBLE_QUOTE, find(t, "\"a b\"").getType());
		assertEquals(TokenTypes.DATA_TYPE, find(t, "int").getType());
		assertEquals(TokenTypes.COMMENT_EOL, find(t, "# note").getType());
	}

	@Test
	public void caseSensitivityDecidesIfKeywordsMatchInAnyCase() {
		assertEquals(TokenTypes.IDENTIFIER, find(tokens(new UdlTokenMaker(language(true)), "IF", TokenTypes.NULL), "IF").getType());
		assertEquals(TokenTypes.RESERVED_WORD, find(tokens(new UdlTokenMaker(language(false)), "IF", TokenTypes.NULL), "IF").getType());
	}

	@Test
	public void aBlockCommentContinuesOnTheNextLines() {
		UdlTokenMaker maker = new UdlTokenMaker(language(true));
		Token first = tokens(maker, "a /* open", TokenTypes.NULL);
		Token last = first;
		while (last.getNextToken() != null && last.getNextToken().isPaintable()) {
			last = last.getNextToken();
		}
		assertEquals(TokenTypes.COMMENT_MULTILINE, last.getType());

		// an empty line in the middle keeps the comment open
		Token empty = tokens(maker, "", TokenTypes.COMMENT_MULTILINE);
		assertEquals(TokenTypes.COMMENT_MULTILINE, empty.getType());

		Token closing = tokens(maker, "still */ if", TokenTypes.COMMENT_MULTILINE);
		assertEquals(TokenTypes.COMMENT_MULTILINE, closing.getType());
		assertEquals(TokenTypes.RESERVED_WORD, find(closing, "if").getType());
		Token end = closing;
		while (end.getNextToken() != null && end.getNextToken().isPaintable()) {
			end = end.getNextToken();
		}
		assertFalse("the comment is closed", end.getType() == TokenTypes.COMMENT_MULTILINE);
	}

	@Test
	public void anUnclosedStringStopsAtTheEndOfTheLine() {
		UdlTokenMaker maker = new UdlTokenMaker(language(true));
		Token t = tokens(maker, "\"open if", TokenTypes.NULL);
		assertEquals(TokenTypes.LITERAL_STRING_DOUBLE_QUOTE, t.getType());
		assertNull(find(t, "if"));
	}

	@Test
	public void commentToggleUsesTheLineCommentOrTheBlock() {
		assertEquals("#", new UdlTokenMaker(language(true)).getLineCommentStartAndEnd(0)[0]);
		UserLanguage blockOnly = new UserLanguage("B", Collections.singletonList("b"), true, "", "<!--", "-->", "", Collections.<String>emptyList(),
				Collections.<String>emptyList());
		assertEquals("-->", new UdlTokenMaker(blockOnly).getLineCommentStartAndEnd(0)[1]);
	}

	@Test
	public void definitionsAreCleanedAndSurviveTheFile() throws Exception {
		UserLanguage l = language(true);
		assertEquals(Arrays.asList("tiny", "tny"), l.extensions);
		UserLanguages.setFolder(tmp.getRoot());
		try {
			UserLanguages.save(l);
			UserLanguage back = UserLanguages.byName("tiny script");
			assertNotNull(back);
			assertEquals(l.keywords, back.keywords);
			assertEquals(l.blockEnd, back.blockEnd);
			assertTrue(back.caseSensitive);
			assertEquals("Tiny Script", UserLanguages.forFile(new File("x/prog.TNY")).name);
			assertNull(UserLanguages.forFile(new File("prog.txt")));
			assertNull(UserLanguages.forFile(new File("noextension")));

			UserLanguages.delete(l);
			assertNull(UserLanguages.byName("Tiny Script"));
		} finally {
			UserLanguages.setFolder(null);
		}
	}

	@Test
	public void aTextAreaColorsWithTheStyleOfTheLanguage() throws Exception {
		UserLanguages.install();
		UserLanguages.setFolder(tmp.getRoot());
		try {
			UserLanguage l = language(true);
			UserLanguages.save(l);
			RSyntaxTextArea area = new RSyntaxTextArea();
			area.setSyntaxEditingStyle(UserLanguages.styleOf(l));
			area.setText("while go\n# x");
			Token t = ((RSyntaxDocument) area.getDocument()).getTokenListForLine(0);
			assertEquals(TokenTypes.RESERVED_WORD, t.getType());
			assertEquals(TokenTypes.COMMENT_EOL, ((RSyntaxDocument) area.getDocument()).getTokenListForLine(1).getType());

			File file = new File("run.tiny");
			RSyntaxTextArea other = new RSyntaxTextArea();
			assertTrue(UserLanguages.applyIfMatches(other, file));
			assertEquals(UserLanguages.styleOf(l), other.getSyntaxEditingStyle());
			assertFalse(UserLanguages.applyIfMatches(other, new File("run.java")));
		} finally {
			UserLanguages.setFolder(null);
		}
	}

	@After
	public void restore() {
		UserLanguages.setFolder(null);
	}
}
