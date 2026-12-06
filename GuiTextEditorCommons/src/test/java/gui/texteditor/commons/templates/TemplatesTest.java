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
package gui.texteditor.commons.templates;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.awt.event.ActionEvent;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.texteditor.commons.templates.TemplateLibrary.Template;

public class TemplatesTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final AtomicReference<String> recent = new AtomicReference<>("");

	private TemplateLibrary library() {
		return new TemplateLibrary(tmp.getRoot(), recent::get, recent::set);
	}

	private void write(String name, String text) throws Exception {
		Files.write(new File(tmp.getRoot(), name).toPath(), text.getBytes(StandardCharsets.UTF_8));
	}

	// ------------------------------------------------------------------ expander

	@Test
	public void cursorSelectionAndIndentation() {
		TemplateExpander.Result result = TemplateExpander.expand("<b>${selection}</b>\n${cursor}end",
				new TemplateExpander.Context().selection("word").indent("\t"));
		assertEquals("<b>word</b>\n\tend", result.text);
		assertEquals("<b>word</b>\n\t".length(), result.caret);
	}

	@Test
	public void caretAtEndWithoutCursorEscapesAndUnknownVariables() {
		TemplateExpander.Result result = TemplateExpander.expand("a $${x} ${nope} ${FILE}",
				new TemplateExpander.Context().fileName("f.txt"));
		assertEquals("a ${x} ${nope} f.txt", result.text);
		assertEquals(result.text.length(), result.caret);
	}

	@Test
	public void dateAndClipboard() {
		TemplateExpander.Result result = TemplateExpander.expand("${date} ${time}|${clipboard}", new TemplateExpander.Context()
				.now(new GregorianCalendar(2026, 11, 6, 9, 5).getTime()).clipboard(() -> "a\r\nb"));
		assertEquals("2026-12-06 09:05|a\nb", result.text);
		assertEquals("  ", TemplateExpander.indentBefore("  x"));
		assertTrue(TemplateExpander.usesSelection("<p>${Selection}</p>"));
	}

	// ------------------------------------------------------------------ matcher

	@Test
	public void substringBeatsInitialsBeatsText() {
		int piece = TemplateMatcher.score("social", "html - head social tags", "");
		int initials = TemplateMatcher.score("hst", "html - head social tags", "");
		int text = TemplateMatcher.score("viewport", "html - head social tags", "<meta name=viewport>");
		assertTrue(piece > initials);
		assertTrue(initials > text);
		assertTrue(text > 0);
		assertEquals(TemplateMatcher.NO_MATCH, TemplateMatcher.score("zzz", "html", "body"));
		assertEquals(TemplateMatcher.NO_MATCH, TemplateMatcher.score("css zzz", "css media", ""));
		assertEquals(0, TemplateMatcher.score("  ", "any", null));
		boolean[] marks = TemplateMatcher.highlights("hst", "html - head social tags");
		assertTrue(marks[0] && marks[12] && marks[19]);
	}

	// ------------------------------------------------------------------ library

	@Test
	public void listReadAndNames() throws Exception {
		write("b.html", "﻿<p>\r\n</p>");
		write("A.txt", "a");
		write("skip.exe", "x");
		new File(tmp.getRoot(), "folder.txt").mkdir();
		TemplateLibrary library = library();
		List<Template> list = library.list();
		assertEquals(Arrays.asList("A.txt", "b.html"), Arrays.asList(list.get(0).fileName(), list.get(1).fileName()));
		assertEquals("b", list.get(1).name);
		assertEquals("<p>\n</p>", library.read(list.get(1)));

		assertEquals("my snippet.txt", library.fileFor(" my snippet ").getName());
		assertEquals("page.html", library.fileFor("page.html").getName());
		assertEquals("v1.2.txt", library.fileFor("v1.2").getName());
		assertNull(library.fileFor("a/b"));
		assertNull(library.fileFor("   "));
		assertNull(library.fileFor("bad?"));
	}

	@Test
	public void saveRenameDeleteImportAndRecents() throws Exception {
		TemplateLibrary library = library();
		Template first = library.save(library.fileFor("one"), "1");
		Template second = library.save(library.fileFor("two"), "2");
		assertEquals("two.txt|one.txt", recent.get());

		Template renamed = library.rename(first, library.fileFor("uno"));
		assertEquals("two.txt|uno.txt", recent.get());
		assertEquals("1", library.read(renamed));

		library.delete(second);
		assertEquals("uno.txt", recent.get());
		assertFalse(second.file.exists());

		File outside = tmp.newFolder("out");
		File source = new File(outside, "uno.txt");
		Files.write(source.toPath(), "x\r\ny".getBytes(StandardCharsets.UTF_8));
		Template imported = library.importFile(source);
		assertEquals("uno (2).txt", imported.fileName());
		assertEquals("x\ny", library.read(imported));

		for (int i = 0; i < TemplateLibrary.MAX_RECENT + 3; i++) {
			library.touch(library.save(library.fileFor("t" + i), ""));
		}
		assertEquals(TemplateLibrary.MAX_RECENT, library.recent().size());
		assertEquals("t" + (TemplateLibrary.MAX_RECENT + 2) + ".txt", library.recent().get(0));
	}

	@Test
	public void paletteHelpers() {
		assertEquals("public static void main String a", TemplatePalette.suggestedName("\n  public static void main(String[] a) {\n}"));
		assertEquals("New template", TemplatePalette.suggestedName("{}"));
		assertEquals("first", TemplatePalette.firstLine("\n \nfirst\nsecond"));
		assertEquals("a<b", TemplatePalette.highlighted("a<b", "zz", java.awt.Color.RED));
		assertTrue(TemplatePalette.highlighted("a<b", "b", java.awt.Color.RED).contains("a&lt;<b>"));
	}

	// ------------------------------------------------------------------ palette (real window, never waits for a person)

	@Test
	public void paletteReplacesTheWordBeforeTheCaretAndSavesTheSelection() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		write("html - basic.html", "<html>\n\t${cursor}\n</html>");
		TemplateLibrary library = library();
		JFrame[] frame = new JFrame[1];
		RSyntaxTextArea[] area = new RSyntaxTextArea[1];
		try {
			SwingUtilities.invokeAndWait(() -> {
				frame[0] = new JFrame();
				area[0] = new RSyntaxTextArea("  html", 5, 30);
				frame[0].add(area[0]);
				frame[0].pack();
				area[0].setCaretPosition(area[0].getDocument().getLength());
				TemplatePalette.showInsert(area[0], library, null, "page.html");
			});
			SwingUtilities.invokeAndWait(() -> {
				TemplatePalette palette = TemplatePalette.current;
				assertNotNull(palette);
				assertEquals("html", palette.field.getText());
				assertEquals(1, palette.model.size());
				palette.field.getActionMap().get("tplEnter").actionPerformed(new ActionEvent(palette.field, 0, null));
				assertNull(TemplatePalette.current);
				assertEquals("  <html>\n  \t\n  </html>", area[0].getText());
				assertEquals("  <html>\n  \t".length(), area[0].getCaretPosition());
			});
			assertEquals("html - basic.html", recent.get());

			SwingUtilities.invokeAndWait(() -> {
				area[0].setText("say hello");
				area[0].select(4, 9);
				TemplatePalette.showSaveSelection(area[0], library, null, "");
				TemplatePalette palette = TemplatePalette.current;
				assertEquals("hello", palette.field.getText());
				palette.field.setText("greeting");
				palette.field.getActionMap().get("tplEnter").actionPerformed(new ActionEvent(palette.field, 0, null));
			});
			assertEquals("hello", new String(Files.readAllBytes(new File(tmp.getRoot(), "greeting.txt").toPath()), StandardCharsets.UTF_8));
		} finally {
			SwingUtilities.invokeAndWait(() -> {
				if (TemplatePalette.current != null) {
					TemplatePalette.current.dispose();
				}
				if (frame[0] != null) {
					frame[0].dispose();
				}
			});
		}
	}
}
