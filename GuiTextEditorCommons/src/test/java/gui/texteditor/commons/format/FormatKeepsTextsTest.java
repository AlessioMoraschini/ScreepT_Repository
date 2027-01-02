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
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** "Format" moves the code, never the texts inside it, and never splits what has a meaning only when it is written together */
public class FormatKeepsTextsTest {

	private static void keeps(String extension, String source, String... parts) {
		String out = CodeFormatter.format(source, extension, "\t");
		for (String part : parts) {
			assertTrue(extension + " lost <" + part + "> in\n" + out, out.contains(part));
		}
		assertEquals(source.replaceAll("\\s+", ""), out.replaceAll("\\s+", ""));
	}

	/** They took minutes, on the event thread: every word read again the whole line, or the whole text, written so far */
	@Test(timeout = 20000)
	public void longLinesAndLongTextsAreFormattedInAShortTime() {
		StringBuilder rows = new StringBuilder("insert into t values ");
		StringBuilder script = new StringBuilder("echo \"start  \n");
		for (int i = 0; i < 15000; i++) {
			rows.append("(").append(i).append(", 'a  b', -1.5, null), ");
			script.append("  line  ").append(i).append("  \n");
		}
		String sql = CodeFormatter.format(rows + "(1);", "sql", "\t");
		assertTrue(sql.contains("(14999, 'a  b', -1.5, null), (1);"));
		script.append("\"\n");
		assertEquals(script.toString(), CodeFormatter.format(script.toString(), "sh", "\t"));
	}

	/** A program made small is one line: there every division could be the start of a regular expression */
	@Test(timeout = 20000)
	public void scriptsOnOneLineAreFormattedInAShortTime() {
		StringBuilder small = new StringBuilder();
		StringBuilder open = new StringBuilder("x=(/");
		for (int i = 0; i < 100000; i++) {
			small.append("a=b/c;");
			open.append("ab");
		}
		assertEquals(small.toString(), CodeFormatter.format(small.toString(), "js", "\t"));
		assertEquals(open.toString(), CodeFormatter.format(open.toString(), "js", "\t"));
		assertEquals("a {\n\tb(<i></i>, <b></b>);\n\tc();\n}", CodeFormatter.format("a {\nb(<i></i>, <b></b>);\nc();\n}", "js", "\t"));
	}

	@Test
	public void sqlTextsStay() {
		keeps("sql","select q'[it's  two]' from dual;","q'[it's  two]'");
		keeps("sql","select a from t where d = &data and x=&&y;","&data","&&y");
		keeps("sql","begin null; end;\n/\nselect 1 from dual;","end;\n/\nselect");
		keeps("sql","set define off\nselect 1 from dual;","set define off\nselect");
		keeps("sql","prompt it's here\nselect 1 from dual;","prompt it's here\nselect 1");
		keeps("sql","begin <<outer>> for i in 1..10 loop x := 2**3; y := t.c%type; end loop outer; end;","<<outer>>","1..10","2 ** 3","c%type");
		keeps("sql","select a::text, b->>'k', N'x', 1e-5, @@rowcount, [My  col] from t@link;","a::text","->>","N'x'","1e-5","@@rowcount","[My  col]","t@link");
		keeps("sql","select 'it\\'s  a', 'b  c' from t;","'it\\'s  a',\n", "'b  c'\n");
		keeps("sql","select 'a\n   \n\n\n b' from t;","'a\n   \n\n\n b'");
	}

	@Test
	public void shTextsStay() {
		keeps("sh","if true; then\ncat <<EOF\n  a\n\n\n b  \nEOF\nfi\n","<<EOF\n  a\n\n\n b  \nEOF\nfi");
		keeps("sh","if true; then\necho done\necho \"a\n  b\"\nfi\n","\techo done\n\techo \"a\n  b\"\nfi");
	}

	@Test
	public void luaTextsStay() {
		keeps("lua","do\nx = [[\n a\n\n\n b\n]]\nend\n","[[\n a\n\n\n b\n]]\nend");
	}

	@Test
	public void jsTextsStay() {
		keeps("js","f(`a  \n\n\n b`);\n","`a  \n\n\n b`");
	}

	@Test
	public void phpTextsStay() {
		keeps("php","<?php\nif (1) {\n$s = 'a\n  b';\n}\n$h = <<<EOT\n  x\n\n\n  y\nEOT;\n","'a\n  b'","<<<EOT\n  x\n\n\n  y\nEOT;");
	}

	@Test
	public void csTextsStay() {
		keeps("cs","class A {\nstring s = @\"a\n  b\";\n}\n","@\"a\n  b\"");
	}

	@Test
	public void plTextsStay() {
		keeps("pl","if (1) {\nprint <<EOT;\n  x\nEOT\n}\n=pod\n\nx\n\n=cut\n","<<EOT;\n  x\nEOT\n}","\n=pod","\n=cut");
	}

	@Test
	public void pyTextsStay() {
		keeps("py","x = \"\"\"a  \n\n\n b\"\"\"\n","\"\"\"a  \n\n\n b\"\"\"");
	}

	@Test
	public void ymlTextsStay() {
		keeps("yml","a: |\n  x  \n\n\n  y\nb: 1\n","|\n  x  \n\n\n  y\nb");
	}

	@Test
	public void mdTextsStay() {
		keeps("md","```\na  \n\n\nb\n```\n","```\na  \n\n\nb\n```");
	}

	@Test
	public void propertiesTextsStay() {
		keeps("properties","sep=, \nb=1\n","sep=, \n");
	}

	@Test
	public void diffTextsStay() {
		keeps("diff","-a\n+b\n \n \n c\t\n","-a\n+b\n \n \n c\t\n");
	}

	@Test
	public void jspTextsStay() {
		keeps("jsp","<div>\n<% if (a > b) { String s = \"x  y\"; %>\n<p>k</p>\n<% } %>\n</div>","\"x  y\"","<% if (a > b) {","\n\t<p>k</p>");
	}

	@Test
	public void htmlTextsStay() {
		keeps("html","<div>\n<script>if (i<n) { s = \"it's\"; }</script>\n<p>a</p>\n</div>","i<n","</script>\n\t<p>a</p>\n</div>");
		keeps("html","<div>\n<script>\nvar t = `a\n b`;\n</script>\n</div>","`a\n b`");
	}

	@Test
	public void aStoredProcedureIsIndented() {
		assertEquals("create or replace procedure p(x in number) is\n\tv t.c%rowtype;\nbegin\n\tselect a\n\tinto v\n\tfrom t\n\twhere id = :id;\nend;\n/",
				CodeFormatter.format("create or replace procedure p(x in number) is v t.c%rowtype; begin select a into v from t where id=:id; end;\n/", "sql", "\t"));
	}

	@Test
	public void aSelectionMovesOnlyTheFirstLineOfAText() {
		assertEquals("\t\tvar t = `a\n b`;\n", CodeFormatter.formatBlock("\t\tvar t = `a\n b`;\n", "js", "\t"));
		assertTrue(CodeFormatter.formatBlock("\t\tselect 'a\n b' from t;\n", "sql", "\t").contains("'a\n b'"));
	}
}
