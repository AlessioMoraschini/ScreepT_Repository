package gui.texteditor.commons.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.junit.Test;

import gui.texteditor.commons.utils.SymbolOutline.Symbol;

public class SymbolOutlineTest {

	@Test
	public void javaFindsTypesAndMethodsButNotCallsOrControlFlow() {
		String src = "package a;\n"
				+ "public class Foo {\n"
				+ "\tprivate int x = compute(1);\n"
				+ "\tpublic static void main(String[] args) throws Exception {\n"
				+ "\t\tif (x > 1) {\n"
				+ "\t\t\treturn foo(x);\n"
				+ "\t\t}\n"
				+ "\t\tbar.baz(1,\n"
				+ "\t\t\t2);\n"
				+ "\t}\n"
				+ "\tpublic Foo(int a) {\n"
				+ "\t}\n"
				+ "\t/*\n"
				+ "\t * void commented(int a) {\n"
				+ "\t */\n"
				+ "}\n";
		List<Symbol> found = SymbolOutline.scan(src, SyntaxConstants.SYNTAX_STYLE_JAVA);
		assertEquals(found.toString(), 3, found.size());
		assertEquals(1, found.get(0).line);
		assertEquals(3, found.get(1).line);
		assertEquals(10, found.get(2).line);
	}

	@Test
	public void pythonJsMarkdownAndUnknown() {
		assertEquals(2, SymbolOutline.scan("def a():\n  pass\nclass B:\n  x = 1\n", SyntaxConstants.SYNTAX_STYLE_PYTHON).size());
		assertEquals(3, SymbolOutline.scan("function a() {}\nconst b = () => 1;\nclass C {}\nlet d = 2;\n", SyntaxConstants.SYNTAX_STYLE_JAVASCRIPT).size());
		assertEquals(2, SymbolOutline.scan("# T\ntext\n## S\n", SyntaxConstants.SYNTAX_STYLE_MARKDOWN).size());
		assertTrue(SymbolOutline.scan("whatever", SyntaxConstants.SYNTAX_STYLE_NONE).isEmpty());
		assertFalse(SymbolOutline.supports(SyntaxConstants.SYNTAX_STYLE_NONE));
		assertTrue(SymbolOutline.supports(SyntaxConstants.SYNTAX_STYLE_JAVA));
	}
}
