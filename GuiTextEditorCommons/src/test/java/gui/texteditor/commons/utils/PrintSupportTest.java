/**
 * Copyright (C) 2019-2020 AM-Design-Development - (Alessio Moraschini)
 * Licensed under the Apache License, Version 2.0
 */
package gui.texteditor.commons.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Printable;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.junit.Test;

/** The page is built and drawn here, nothing is sent to a printer (the dialog of the system is not opened) */
public class PrintSupportTest {

	@Test
	public void theCopyIsBlackOnWhiteWhateverTheThemeOfTheOriginal() {
		RSyntaxTextArea dark = new RSyntaxTextArea();
		dark.setBackground(Color.BLACK);
		dark.setForeground(Color.WHITE);
		dark.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_JAVA);
		dark.setText("int a = 1;\n// note");
		RSyntaxTextArea copy = PrintSupport.printCopy(dark);
		assertEquals(Color.WHITE, copy.getBackground());
		assertEquals(Color.BLACK, copy.getForeground());
		assertEquals(SyntaxConstants.SYNTAX_STYLE_JAVA, copy.getSyntaxEditingStyle());
		assertEquals(dark.getText(), copy.getText());
		assertTrue(copy.getLineWrap());
	}

	@Test
	public void theFirstPageHasDarkTextOnAWhiteSheet() throws Exception {
		RSyntaxTextArea source = new RSyntaxTextArea();
		source.setText("hello world\nsecond line");
		Printable page = PrintSupport.printCopy(source).getPrintable(null, null);
		BufferedImage image = new BufferedImage(600, 800, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.setColor(Color.WHITE);
		g.fillRect(0, 0, 600, 800);
		PageFormat format = new PageFormat();
		assertEquals(Printable.PAGE_EXISTS, page.print(g, format, 0));
		g.dispose();
		int dark = 0;
		for (int y = 0; y < 800; y++) {
			for (int x = 0; x < 600; x++) {
				int rgb = image.getRGB(x, y) & 0xFFFFFF;
				int sum = ((rgb >> 16) & 255) + ((rgb >> 8) & 255) + (rgb & 255);
				if (sum < 200) {
					dark++;
				}
			}
		}
		assertTrue("some text was drawn", dark > 20);
		assertFalse("not a black sheet", dark > 600 * 800 / 2);
		assertEquals(Printable.NO_SUCH_PAGE, page.print(image.createGraphics(), format, 1));
	}

	@Test
	public void theHeaderCannotBeReadAsAFormat() {
		assertEquals("a''b '{'0}", PrintSupport.escape("a'b {0}"));
	}

	/** The guide promises the colors of the language */
	@Test
	public void theColorsOfTheLanguageArePrinted() throws Exception {
		RSyntaxTextArea source = new RSyntaxTextArea();
		source.setSyntaxEditingStyle(SyntaxConstants.SYNTAX_STYLE_JAVA);
		source.setText("public class A { String s = \"text text text\"; }");
		BufferedImage image = page(source, 0);
		int colored = 0;
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				Color c = new Color(image.getRGB(x, y));
				colored += Math.max(c.getRed(), Math.max(c.getGreen(), c.getBlue())) - Math.min(c.getRed(), Math.min(c.getGreen(), c.getBlue())) > 80 ? 1 : 0;
			}
		}
		assertTrue("colored pixels: " + colored, colored > 20);
	}

	@Test
	public void aWordLongerThanThePageAndALongFileAreAllPrinted() throws Exception {
		RSyntaxTextArea source = new RSyntaxTextArea();
		StringBuilder text = new StringBuilder();
		for (int i = 0; i < 2000; i++) {
			text.append(i % 50 == 0 ? "\uD83D\uDE00x" : "xx");
		}
		for (int i = 0; i < 200; i++) {
			text.append("\n\tline ").append(i);
		}
		source.setText(text.toString());
		Printable pages = PrintSupport.printCopy(source).getPrintable(null, null);
		PageFormat format = new PageFormat();
		BufferedImage image = new BufferedImage(612, 792, BufferedImage.TYPE_INT_RGB);
		int count = 0;
		while (pages.print(image.createGraphics(), format, count) == Printable.PAGE_EXISTS) {
			count++;
		}
		assertTrue("pages: " + count, count >= 4 && count <= 8);
	}

	private static BufferedImage page(RSyntaxTextArea source, int index) throws Exception {
		BufferedImage image = new BufferedImage(612, 792, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.setColor(Color.WHITE);
		g.fillRect(0, 0, 612, 792);
		assertEquals(Printable.PAGE_EXISTS, PrintSupport.printCopy(source).getPrintable(null, null).print(g, new PageFormat(), index));
		g.dispose();
		return image;
	}
}
