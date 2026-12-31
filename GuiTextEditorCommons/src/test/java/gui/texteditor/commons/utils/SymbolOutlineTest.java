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
	public void namesKindsAndNestingForThePanel() {
		List<Symbol> found = SymbolOutline.scan("public class Foo extends Bar {\n\tprivate Map<String, Integer> find(int a, String b) {\n\t}\n\tstatic class In {\n\t\tvoid x() {\n\t\t}\n\t}\n\tvoid last() {\n\t}\n}\n",
				SyntaxConstants.SYNTAX_STYLE_JAVA);
		assertEquals("class Foo/0 find(int a, String b)/1 class In/1 x()/2 last()/1", flat(found));
		assertEquals(SymbolOutline.Kind.TYPE, found.get(0).kind);
		assertEquals(SymbolOutline.Kind.FUNCTION, found.get(1).kind);
		assertEquals("Title/0 Part/1 Detail/2 Other/1", flat(SymbolOutline.scan("# Title\n## Part\n#### Detail\n## Other\n", SyntaxConstants.SYNTAX_STYLE_MARKDOWN)));
	}

	@Test
	public void typescriptMembersButNotControlFlow() {
		String src = "export abstract class Api {\n  constructor(private http: Http) {\n  }\n  public async load(id: number): Promise<User> {\n    if (id) {\n    }\n    for (const a of b) {\n    }\n  }\n}\nexport interface User {\n}\nconst sum = (a, b) => a + b;\n";
		assertEquals("class Api/0 constructor(private http: Http)/1 load(id: number)/1 interface User/0 sum/0",
				flat(SymbolOutline.scan(src, SyntaxConstants.SYNTAX_STYLE_TYPESCRIPT)));
	}

	@Test
	public void jsonKeysAndMarkupElements() {
		assertEquals("a/0 b/1 d/2 list/0", flat(SymbolOutline.scan("{\"a\": {\"b\": {\"d\": {\"deep\": 1}}},\n \"list\": [1, \"x: y\"]}", SyntaxConstants.SYNTAX_STYLE_JSON)));
		List<Symbol> xml = SymbolOutline.scan("<?xml version=\"1.0\"?>\n<!-- <no/> -->\n<root>\n  <item id=\"one\"/>\n  <item name='a>b'><c/></item>\n</root>", SyntaxConstants.SYNTAX_STYLE_XML);
		assertEquals("root/0 item  one/1 item  a>b/1 c/2", flat(xml));
		assertEquals(3, xml.get(1).line);
		assertEquals("body/1 h1/2 div  main/2 script/2 footer/2", flat(SymbolOutline.scan(
				"<html><body><h1>x</h1><br><div id=\"main\"><p>t</p></div><script>if (a<b) { '<nav>' }</script><footer></footer></body></html>", SyntaxConstants.SYNTAX_STYLE_HTML)));
	}

	@Test(timeout = 20000)
	public void brokenAndHugeTextsAreReadInTime() {
		StringBuilder big = new StringBuilder("{");
		for (int i = 0; i < 200000; i++) {
			big.append("\"k").append(i).append("\": <a b=\"1 ' ( , \n");
		}
		for (String syntax : new String[] {SyntaxConstants.SYNTAX_STYLE_JSON, SyntaxConstants.SYNTAX_STYLE_XML, SyntaxConstants.SYNTAX_STYLE_HTML,
				SyntaxConstants.SYNTAX_STYLE_JAVA, SyntaxConstants.SYNTAX_STYLE_TYPESCRIPT}) {
			SymbolOutline.scan(big.toString(), syntax);
			SymbolOutline.scan(big.toString().replace('\n', ' '), syntax);
		}
	}

	private static String flat(List<Symbol> found) {
		StringBuilder out = new StringBuilder();
		for (Symbol s : found) {
			out.append(out.length() == 0 ? "" : " ").append(s.name).append('/').append(s.level);
		}
		return out.toString();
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

	@Test
	public void methodsWithTheBodyOnTheSameLine() {
		String text = "class A {\n\tpublic String name() { return \"x\"; }\n\tvoid set(int a) throws Exception { this.a = a; }\n"
				+ "\tvoid run() {\n\t\tif (a) { b(); }\n\t\telse if (b) { c(); }\n\t\tnew Thread(r) { }.start();\n\t\tint v = f(1) { };\n\t}\n}";
		List<SymbolOutline.Symbol> symbols = SymbolOutline.scan(text, SyntaxConstants.SYNTAX_STYLE_JAVA);
		StringBuilder lines = new StringBuilder();
		for (SymbolOutline.Symbol s : symbols) {
			lines.append(s.line).append(' ');
		}
		assertEquals("0 1 2 3 ", lines.toString());
	}
}
