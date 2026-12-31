/**
 *  Copyright (C) 2019-2026 AM-Design-Development - (Alessio Moraschini)
 *  Licensed under the Apache License, Version 2.0
 */
package junit.GUI;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.Test;

import gui.commons.frameutils.html.GuideSection;
import gui.commons.help.GuideAnchors;
import various.common.light.cli.CliTool;
import various.common.light.cli.Scpt;

/** The windows open sections of the guide by id: they must be there, and the how-to of scpt must match the tools */
public class GuideAnchorsTest {

	private static Document section(String id) throws IOException {
		Document section = GuideSection.extract(Jsoup.parse(new File("ROOT_DIR_APP_FILES/Readme/ReadMe.html"), "UTF-8"), id);
		assertNotNull("no section " + id, section);
		assertTrue("empty section " + id, section.body().text().length() > 100);
		return section;
	}

	@Test
	public void everyAnchorOfTheWindowsIsASectionWithText() throws Exception {
		for (java.lang.reflect.Field field : GuideAnchors.class.getFields()) {
			String text = section((String) field.get(null)).body().text();
			System.out.println("ANCHOR " + field.getName() + " " + text.length() + " | " + text.substring(0, 40) + " ... " + text.substring(text.length() - 50));
		}
	}

	/** The Research tab of the crypter shows only this section: it must come out whole */
	@Test
	public void theResearchPaperComesOutWholeWithItsFigures() throws IOException {
		Document paper = section(GuideAnchors.CREEPT_RESEARCH);
		assertEquals(4, paper.select("img").size());
		paper.select("img").forEach(img -> assertTrue(img.attr("src"), new File("ROOT_DIR_APP_FILES/Readme", img.attr("src")).isFile()));
		String text = paper.body().text();
		assertTrue(text.contains("Abstract"));
		assertTrue(text.contains("Break it: open beta for researchers"));
		assertTrue(text.contains("Partitioning oracle attacks"));
	}

	/** The guide is copied by the build with its variables replaced: ${file} became the path of the pom on the PC of who built it */
	@Test
	public void noVariableOfTheBuildIsWrittenPlainInTheGuides() throws IOException {
		for (File guide : new File("ROOT_DIR_APP_FILES/Readme").listFiles((dir, name) -> name.endsWith(".html"))) {
			String html = new String(java.nio.file.Files.readAllBytes(guide.toPath()), "UTF-8");
			for (String variable : new String[] {"${file}", "${basedir}", "${version}", "${name}", "${user."}) {
				assertTrue(guide.getName() + " " + variable, !html.contains(variable));
			}
		}
	}

	@Test
	public void theCommandLineSectionHasEveryTool() throws IOException {
		String all = section(GuideAnchors.CLI).body().text();
		assertEquals(8, Scpt.tools().size());
		for (CliTool tool : Scpt.tools()) {
			assertTrue(all.contains("scpt " + tool.name() + " - "));
		}
	}

	@Test
	public void everyOptionInAHowToExistsInTheToolAndEveryExampleCallsIt() throws IOException {
		Pattern option = Pattern.compile("--[a-z][a-z-]+");
		for (CliTool tool : Scpt.tools()) {
			ByteArrayOutputStream help = new ByteArrayOutputStream();
			assertEquals(0, tool.run(new String[] { "--help" }, help, new PrintStream(new ByteArrayOutputStream())));
			String known = help.toString("UTF-8");
			Document howTo = section(GuideAnchors.cliTool(tool.name()));
			Matcher used = option.matcher(howTo.select("pre, table, code").text());
			while (used.find()) {
				assertTrue(tool.name() + ": unknown option " + used.group(), known.contains(used.group()));
			}
			assertTrue(!howTo.select("pre").isEmpty());
			howTo.select("pre").forEach(pre -> assertTrue(pre.text(), pre.text().startsWith("scpt " + tool.name())));
		}
	}
}
