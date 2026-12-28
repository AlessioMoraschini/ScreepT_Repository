package gui.texteditor.commons.format;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.fife.ui.rsyntaxtextarea.RSyntaxDocument;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.junit.Test;

import gui.texteditor.commons.format.DataCheck.Problem;

public class DataCheckTest {

	private static void valid(String json) {
		assertNull(json + " -> " + DataCheck.check(json, "json"), DataCheck.check(json, "json"));
	}

	private static void wrongAt(String json, int line, int column) {
		Problem p = DataCheck.check(json, ".json");
		assertNotNull(json, p);
		assertEquals(json + " -> " + p, line + ":" + column, p.line + ":" + p.column);
		assertFalse("no raw id: " + p.message, p.message.contains("datacheck."));
	}

	@Test
	public void validJson() {
		for (String s : new String[] {"{}", "[]", " [ ] ", "1", "-0.5e+10", "\"a\"", "null", "{\"a\":[1,{\"b\":[]}],\"c\":{}}", "[[],[[]],{}]", "[\"\\u00e8 \\n \\/\"]", "\uFEFF{}"}) {
			valid(s);
		}
	}

	@Test
	public void theErrorIsWhereItIs() {
		wrongAt("", 1, 1);
		wrongAt("{\n  \"a\": 1,\n}", 2, 9);
		wrongAt("{\n  \"a\": 1\n  \"b\": 2\n}", 3, 3);
		wrongAt("{a: 1}", 1, 2);
		wrongAt("{\"a\" 1}", 1, 6);
		wrongAt("{\"a\":}", 1, 6);
		wrongAt("[1,,2]", 1, 4);
		wrongAt("[1", 1, 1);
		wrongAt("{\"a\": [1, 2}", 1, 12);
		wrongAt("[01]", 1, 2);
		wrongAt("[tru]", 1, 2);
		wrongAt("['a']", 1, 2);
		wrongAt("[\"a\nb\"]", 1, 2);
		wrongAt("[\"a\\qb\"]", 1, 4);
		wrongAt("[\"a\\u12\"]", 1, 4);
		wrongAt("{} x", 1, 4);
		wrongAt("[1] // c", 1, 5);
		wrongAt("[\"a\tb\"]", 1, 4);
		wrongAt("{\"a\"", 1, 5);
		wrongAt("{\"a\":", 1, 6);
		wrongAt("]", 1, 1);
	}

	@Test
	public void commentedJson() {
		String text = "// c\n{ /* x */ \"a\": [1, 2,], // y\n}";
		assertNull(DataCheck.check(text, "jsonc"));
		assertEquals("{\"a\":[1,2]}", DataCheck.minify(text, "jsonc"));
		assertNotNull(DataCheck.check("[,]", "jsonc"));
		assertNotNull(DataCheck.check("[1,,]", "jsonc"));
		assertNotNull(DataCheck.check("/* x", "jsonc"));
	}

	@Test
	public void deepJsonDoesNotOverflow() {
		StringBuilder deep = new StringBuilder();
		for (int i = 0; i < 200000; i++) {
			deep.append('[');
		}
		String open = deep.toString();
		assertNotNull(DataCheck.check(open, "json"));
		assertNull(DataCheck.check(open + open.replace('[', ']'), "json"));
	}

	@Test
	public void minifyKeepsWhatCounts() {
		assertEquals("{\"a b\":[1,\" x \\\" \"]}", DataCheck.minify("{ \"a b\" : [ 1 ,\n \" x \\\" \" ] }", "json"));
		assertNull(DataCheck.minify("{", "json"));
		assertEquals("<a><b>x y</b><c> </c><p>one <i>two</i> three</p><d/></a>",
				DataCheck.minify("<a>\n  <b>x y</b>\n  <c> </c>\n  <p>one <i>two</i> three</p>\n  <d/>\n</a>", "xml"));
		String pretty = CodeFormatter.format("{\"a\":[1,{\"b\":null}]}", "json", "  ");
		assertEquals("{\"a\":[1,{\"b\":null}]}", DataCheck.minify(pretty, "json"));
	}

	@Test
	public void xml() {
		assertNull(DataCheck.check("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<!DOCTYPE a SYSTEM \"http://localhost:1/none.dtd\">\n<a>\u00e8</a>", "xml"));
		assertNull(DataCheck.check("\uFEFF<?xml version=\"1.0\"?><a/>", "xml"));
		Problem p = DataCheck.check("<a>\n  <b>\n  </c>\n</a>", "xml");
		assertEquals(3, p.line);
		assertNotNull(DataCheck.check("<a/><b/>", "svg"));
		assertNotNull(DataCheck.check("", "xml"));
		assertTrue(DataCheck.supports(".XSD"));
		assertFalse(DataCheck.supports("dtd"));
		assertFalse(DataCheck.supports("java"));
	}

	@Test
	public void externalFilesAreNotRead() throws Exception {
		java.io.File secret = java.io.File.createTempFile("secret", ".txt");
		try {
			java.nio.file.Files.write(secret.toPath(), "<broken".getBytes("UTF-8"));
			// read, it would be an error
			assertNull(DataCheck.check("<!DOCTYPE a [<!ENTITY e SYSTEM \"" + secret.toURI() + "\">]><a>&e;</a>", "xml"));
		} finally {
			secret.delete();
		}
	}

	@Test
	public void theParserUnderlinesOnlyDataWithErrors() throws Exception {
		assertEquals(1, notices("{\"a\": }", SyntaxConstants.SYNTAX_STYLE_JSON));
		assertEquals(0, notices("{\"a\": 1} // ok", SyntaxConstants.SYNTAX_STYLE_JSON));
		assertEquals("the most common mistake", 1, notices("{\"a\": [1, 2,]}", SyntaxConstants.SYNTAX_STYLE_JSON));
		assertEquals("a file with comments is read as jsonc", 0, notices("{\"a\": [1, 2,] /* why */}", SyntaxConstants.SYNTAX_STYLE_JSON));
		assertEquals(1, notices("{ // why\n\"a\": }", SyntaxConstants.SYNTAX_STYLE_JSON));
		assertEquals(0, notices("[1,]", SyntaxConstants.SYNTAX_STYLE_JSON_WITH_COMMENTS));
		assertEquals(0, notices("  ", SyntaxConstants.SYNTAX_STYLE_XML));
		assertEquals(1, notices("<a>\n\n", SyntaxConstants.SYNTAX_STYLE_XML));
		assertEquals(0, notices("<a>", SyntaxConstants.SYNTAX_STYLE_JAVA));
		DataParser.setActive(false);
		try {
			assertEquals(0, notices("{", SyntaxConstants.SYNTAX_STYLE_JSON));
		} finally {
			DataParser.setActive(true);
		}
	}

	private static int notices(String text, String style) throws Exception {
		RSyntaxDocument doc = new RSyntaxDocument(style);
		doc.insertString(0, text, null);
		return new DataParser().parse(doc, style).getNotices().size();
	}
}
