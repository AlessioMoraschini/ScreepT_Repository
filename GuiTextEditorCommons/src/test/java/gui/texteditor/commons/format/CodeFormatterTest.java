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
package gui.texteditor.commons.format;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Every family of the formatter on small real-looking sources (tab indentation, lines joined with \n) */
public class CodeFormatterTest {

	private static String lines(String... lines) {
		return String.join("\n", lines);
	}

	private static String fmt(String ext, String... source) {
		return CodeFormatter.format(lines(source), ext, "\t");
	}

	@Test
	public void javaIsReindentedWithCasesBracelessIfAndContinuations() {
		String out = fmt("java",
				"public class A {",
				"        void run(int x) {   ",
				"  switch (x) {",
				"case 1:",
				"foo();",
				"   break;",
				"      default:",
				"  bar(\"{ not a brace\");",
				"}",
				"if (x > 0)",
				"go();",
				"String s = list.stream()",
				".map(v -> v)",
				"        .collect(c);",
				"/* a comment",
				"      * with { brace",
				"   */",
				"}",
				"}");
		assertEquals(lines(
				"public class A {",
				"\tvoid run(int x) {",
				"\t\tswitch (x) {",
				"\t\tcase 1:",
				"\t\t\tfoo();",
				"\t\t\tbreak;",
				"\t\tdefault:",
				"\t\t\tbar(\"{ not a brace\");",
				"\t\t}",
				"\t\tif (x > 0)",
				"\t\t\tgo();",
				"\t\tString s = list.stream()",
				"\t\t\t.map(v -> v)",
				"\t\t\t.collect(c);",
				"\t\t/* a comment",
				"\t\t * with { brace",
				"\t\t */",
				"\t}",
				"}"), out);
	}

	@Test
	public void multiLineStringsAndUrlsAreNeverTouched() {
		String js = fmt("js",
				"function f() {",
				"const t = `line {",
				"   keeps   its spaces`;",
				"return 'http://x.y/{z}';",
				"}");
		assertEquals(lines("function f() {", "\tconst t = `line {", "   keeps   its spaces`;", "\treturn 'http://x.y/{z}';", "}"), js);
		String css = fmt("css", "a {", "background: url(http://x/y.png);", "color: red;", "}");
		assertEquals(lines("a {", "\tbackground: url(http://x/y.png);", "\tcolor: red;", "}"), css);
	}

	@Test
	public void cPreprocessorStaysAtColumnZeroAndRustLifetimesAreNotStrings() {
		assertEquals(lines("int main() {", "#ifdef X", "\tputs(\"x\");", "#endif", "}"),
				fmt("c", "int main() {", "   #ifdef X", "puts(\"x\");", "  #endif", "}"));
		assertEquals(lines("fn f<'a>(x: &'a str) {", "\tprintln!(\"{}\", x);", "}"),
				fmt("rs", "fn f<'a>(x: &'a str) {", "println!(\"{}\", x);", "}"));
	}

	@Test
	public void jsonIsPrettyPrintedOrReindentedWhenNotStrict() {
		assertEquals(lines("{", "\t\"a\": 1,", "\t\"b\": [", "\t\ttrue,", "\t\tnull", "\t],", "\t\"c\": {},", "\t\"d\": \"x,{y}\"", "}"),
				fmt("json", "{\"a\":1,\"b\":[true,null],\"c\":{},\"d\":\"x,{y}\"}"));
		// a comment: not strict JSON, re-indented only
		assertEquals(lines("{", "\t// note", "\t\"a\": 1", "}"), fmt("json", "{", "   // note", "\"a\": 1", "}"));
	}

	@Test
	public void aJsonWithTooManyLevelsStaysAsItIs() {
		char[] open = new char[200000];
		java.util.Arrays.fill(open, '[');
		String text = new String(open) + new String(open).replace('[', ']');
		assertTrue(CodeFormatter.format(text, "json", "\t").contains("[]"));
	}

	/** Spaces and new lines inside a text are part of the document: they are not added, moved or removed */
	@Test
	public void theTextOfAnXmlIsNotChanged() {
		String formatted = "<a>\n\t<b>one <i>two</i> <u>three</u></b>\n\t<psw> x </psw>\n\t<p xml:space=\"preserve\"> <i/> </p>\n\t<c>1</c>\n</a>";
		assertEquals(formatted, CodeFormatter.format("<a><b>one <i>two</i> <u>three</u></b><psw> x </psw>\n<p xml:space=\"preserve\"> <i/> </p><c>1</c></a>", "xml", "\t"));
		assertEquals(formatted, CodeFormatter.format(formatted, "xml", "\t"));
		StringBuilder key = new StringBuilder();
		while (key.length() < 200) {
			key.append("AbC+/9");
		}
		for (String value : new String[] { key.toString(), "one\n   two  \n\n\n three", "<![CDATA[ x\n  y ]]>", "a\n <i>b</i>\n\n\n c" }) {
			assertEquals("<a>\n\t<b>" + value + "</b>\n</a>", CodeFormatter.format("<a><b>" + value + "</b></a>", "xml", "\t"));
			assertEquals("\t<a/>\n\t<b>" + value + "</b>\n", CodeFormatter.formatBlock("\t<a/><b>" + value + "</b>\n", "xml", "\t"));
		}
	}

	@Test
	public void aTextOutsideACompleteElementIsLeftWhereItIs() {
		for (String part : new String[] { "<a>x<b>y</a>", "  two</i>   <u>three</u>\n", "<b>one   <i>two</i>\n" }) {
			assertEquals(part, CodeFormatter.formatBlock(part, "xml", "\t"));
			assertEquals(part, CodeFormatter.format(part, "xml", "\t"));
		}
		assertEquals("\t<c>1</c>\n</b>\n", CodeFormatter.formatBlock("\t<c>1</c></b>\n", "xml", "\t").replace("\t</b>", "</b>"));
	}

	@Test
	public void xmlGetsOneElementPerLine() {
		assertEquals(lines(
				"<?xml version=\"1.0\"?>",
				"<root a=\"x>y\">",
				"\t<item>one</item>",
				"\t<empty/>",
				"\t<list>",
				"\t\t<v>2</v>",
				"\t</list>",
				"\t<![CDATA[ keep   this ]]>",
				"</root>"),
				fmt("xml", "<?xml version=\"1.0\"?><root a=\"x>y\"><item>one</item>  <empty/><list><v>2</v></list><![CDATA[ keep   this ]]></root>"));
	}

	@Test
	public void htmlBreaksBlocksKeepsInlineTextAndFormatsScripts() {
		String out = fmt("html",
				"<html><body><div class=\"a\"><p>Hello <b>you</b>   there</p><pre>  keep\n   me</pre>",
				"<script>if (a) { go(); }</script></div></body></html>");
		assertEquals(lines(
				"<html>",
				"\t<body>",
				"\t\t<div class=\"a\">",
				"\t\t\t<p>",
				"\t\t\t\tHello <b>you</b> there",
				"\t\t\t</p>",
				"\t\t\t<pre>  keep",
				"   me</pre>",
				"\t\t\t<script>",
				"\t\t\t\tif (a) { go(); }",
				"\t\t\t</script>",
				"\t\t</div>",
				"\t</body>",
				"</html>"), out);
	}

	@Test
	public void sqlGetsOneClausePerLineAndNestedSubqueries() {
		String out = fmt("sql", "select a, b from t join u on t.id = u.id where x = 1 and y between 1 and 5 or z in (select id from w) order by a;");
		assertEquals(lines(
				"select a,",
				"\tb",
				"from t",
				"join u on t.id = u.id",
				"where x = 1",
				"\tand y between 1 and 5",
				"\tor z in (",
				"\t\tselect id",
				"\t\tfrom w",
				"\t)",
				"order by a;"), out);
	}

	@Test
	public void plsqlBlocksAreIndented() {
		String out = fmt("sql", "begin if x > 0 then y := 1; else y := 2; end if; exception when others then null; end;");
		assertEquals(lines(
				"begin",
				"\tif x > 0 then",
				"\t\ty := 1;",
				"\telse",
				"\t\ty := 2;",
				"\tend if;",
				"exception",
				"\twhen others then",
				"\t\tnull;",
				"end;"), out);
	}

	@Test
	public void keywordLanguagesFollowTheirBlockWords() {
		assertEquals(lines("function f(x)", "\tif x then", "\t\treturn 1", "\telseif y then", "\t\treturn 2", "\tend", "end"),
				fmt("lua", "function f(x)", "if x then", "return 1", "  elseif y then", "return 2", "end", "end"));
		assertEquals(lines("for f in *; do", "\tif [ -f \"$f\" ]; then", "\t\techo \"$f\"", "\tfi", "done"),
				fmt("sh", "for f in *; do", "if [ -f \"$f\" ]; then", "      echo \"$f\"", "fi", "done"));
		assertEquals(lines("if exist x (", "\techo yes", ") else (", "\techo no", ")"),
				fmt("bat", "if exist x (", "echo yes", ") else (", "echo no", ")"));
		assertEquals(lines("Public Sub Go()", "\tIf a Then", "\t\tb()", "\tElse", "\t\tc()", "\tEnd If", "End Sub"),
				fmt("vb", "Public Sub Go()", "If a Then", "b()", "Else", "c()", "End If", "End Sub"));
	}

	@Test
	public void indentationSensitiveLanguagesOnlyLoseUselessSpaces() {
		assertEquals(lines("def f():", "    if x:", "        return 1", "", "print(f())"),
				fmt("py", "", "def f():   ", "    if x:", "        return 1\t", "", "", "", "print(f())"));
		assertEquals(lines("line with break  ", "next"), fmt("md", "line with break  ", "next"));
	}

	@Test
	public void aSelectionKeepsTheIndentationOfItsFirstLine() {
		String block = lines("\t\tif (x) {", "go();", "      }", "");
		assertEquals(lines("\t\tif (x) {", "\t\t\tgo();", "\t\t}", ""), CodeFormatter.formatBlock(block, ".java", "\t"));
	}

	@Test
	public void spacesCanBeTheIndentationAndFormattingTwiceChangesNothing() {
		String once = CodeFormatter.format(lines("class A {", "void f() {", "x();", "}", "}"), "java", "    ");
		assertEquals(lines("class A {", "    void f() {", "        x();", "    }", "}"), once);
		assertEquals(once, CodeFormatter.format(once, "java", "    "));
		for (String ext : new String[] { "json", "xml", "html", "sql", "lua", "sh" }) {
			String sample = ext.equals("json") ? "{\"a\":[1,2]}" : ext.equals("sql") ? "select a from t where b = 1;" : "<a><b>x</b></a>";
			String first = CodeFormatter.format(sample, ext, "\t");
			assertEquals(ext, first, CodeFormatter.format(first, ext, "\t"));
		}
	}

	@Test
	public void everyExtensionHasAFamilyAndUnknownOnesAreOnlyCleaned() {
		assertEquals(CodeFormatter.Family.BRACES, CodeFormatter.familyOf(".java"));
		assertEquals(CodeFormatter.Family.SQL, CodeFormatter.familyOf("SQL"));
		assertEquals(CodeFormatter.Family.PLAIN, CodeFormatter.familyOf(null));
		String text = "a   \n\n\n\tb\t\n";
		assertEquals("a\n\n\tb\n", CodeFormatter.format(text, "whatever", "\t"));
		assertTrue(CodeFormatter.format("x\n", "txt", "\t").endsWith("\n"));
		assertFalse(CodeFormatter.format("x", "txt", "\t").endsWith("\n"));
	}

	/** What is between the marks of a text is data, also where the text has a rare form */
	@Test
	public void theTextsOfTheUserStayAsTheyAre() {
		assertSame("bat", "set X=a  ");
		assertSame("bat", "echo a  ");
		assertSame("cpp", "auto s = R\"x(  a", "   {", "", "", " b)\"  )x\";", "int f() {", "\tg();", "}");
		assertSame("rs", "let s = r#\"  a \" \\", "   {", "", "", " b\"#;", "fn f() {", "\tg();", "}");
		assertSame("rs", "let s = r\"C:\\\";", "fn f() {", "\tg();", "}");
		assertSame("groovy", "def s = '''  a", "   {", "", "", " b  ", "'''", "def f() {", "\tg()", "}");
		assertSame("pl", "my $s = q{  a { b }", "   {", "", "", " } b  ", "};", "my $t = qq(", "  a", ");", "sub f {", "\tg();", "}");
		assertSame("pl", "f(q{", "  a", "});", "sub f {", "\tg();", "}");
		assertSame("yml", "a: \"one", "", "", "  two \\\"", "", "", "  three\"", "b: 'it''s", "", "", "  long'", "c: 1");
		assertEquals(lines("a: it's", "", "b: \"x\"", "", "c: 1"), fmt("yml", "a: it's", "", "", "b: \"x\"", "", "", "c: 1"));
		assertSame("js", "const r = /[`'\"]/;", "const t = `  a", "   {", "", "", " b  ", "`;", "function f() {", "\treturn /`/.test(x) ? a / b : c / d;", "}");
		assertSame("js", "const a = b / c; const t = `", "  x / y", "`;", "f();");
	}

	@Test
	public void sqlKeepsSignsNumbersAndEscapedQuotes() {
		assertEquals(lines("select .5", "from t"), fmt("sql", "select .5 from t"));
		assertEquals(lines("select t.c,", "\t(.5)", "from s.t"), fmt("sql", "select t.c, (.5) from s.t"));
		assertEquals(lines("select a - -1", "from t"), fmt("sql", "select a - -1 from t"));
		assertEquals(lines("select 'it\\'s  a  \\' b',", "\t'x  y'", "from t"), fmt("sql", "select 'it\\'s  a  \\' b', 'x  y' from t"));
		assertEquals("a string of Oracle can end with it", lines("select 'C:\\',", "\t'x  y'", "from t"), fmt("sql", "select 'C:\\', 'x  y' from t"));
	}

	private static void assertSame(String language, String... text) {
		assertEquals(language, lines(text), fmt(language, text));
	}

	@Test
	public void longTextsOfTheLanguagesOnlyCleanedStayAsTheyAre() {
		String[] text = { "  a  ", "", "", "", "b  " };
		for (String[] marks : new String[][] { { "toml", "x = \"\"\"", "\"\"\"" }, { "dart", "var x = '''", "''';" }, { "ps1", "$x = @\"", "\"@" }, { "ps1", "$x = @'", "'@" },
				{ "rb", "x = <<~EOS", "  EOS" }, { "rb", "f(<<-'A B', 1)", "  A B" }, { "rb", "x = <<SQL", "SQL" }, { "rb", "=begin", "=end" }, { "vb", "s = \"it's \"\"", "  \"" } }) {
			String data = lines(marks[1], String.join("\n", text), marks[2]);
			assertEquals(marks[0], lines(data, "y", "", "z"), CodeFormatter.format(lines(data, "y  ", "", "", "", "z"), marks[0], "\t"));
		}
		assertEquals("an append, a comment", lines("a << b", "# it's <<X", "", "c"), fmt("rb", "a << b  ", "# it's <<X", "", "", "c"));
		assertEquals(lines("' it's \"", "s = \"\"", "", "c"), fmt("vb", "' it's \"", "s = \"\"  ", "", "", "c"));
		assertEquals("indented code", lines("text", "", "    code", "", "", "    more", "", "end"), fmt("md", "text", "", "    code", "", "", "    more", "", "", "end"));
	}
}
