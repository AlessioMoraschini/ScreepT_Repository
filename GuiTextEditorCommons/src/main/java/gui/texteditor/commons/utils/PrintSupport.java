/**
 *
 * =========================================================================================
 *  Copyright (C) 2019-2020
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
package gui.texteditor.commons.utils;

import java.awt.Color;
import java.awt.Font;
import java.awt.print.Printable;
import java.awt.print.PrinterException;
import java.text.MessageFormat;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxScheme;

/**
 * Printing of the text: the page is built from a copy of the text with the colors for white paper (the text area may have a dark
 * theme, that would print light text on white), the same syntax, a small monospaced font and long lines wrapped.
 */
public final class PrintSupport {

	private PrintSupport() {
	}

	/** Copy of the text area to print: black on white, syntax colors for a light background */
	public static RSyntaxTextArea printCopy(RSyntaxTextArea source) {
		// Swing prints a plain copy of a text area, without the colors of the language: the pages are drawn by CodePrintable
		RSyntaxTextArea copy = new RSyntaxTextArea() {
			private static final long serialVersionUID = 1L;

			@Override
			public Printable getPrintable(MessageFormat header, MessageFormat footer) {
				return new CodePrintable(this, header, footer);
			}
		};
		copy.setSyntaxEditingStyle(source.getSyntaxEditingStyle());
		copy.setSyntaxScheme(new SyntaxScheme(true));
		copy.setBackground(Color.WHITE);
		copy.setForeground(Color.BLACK);
		copy.setHighlightCurrentLine(false);
		copy.setLineWrap(true);
		copy.setWrapStyleWord(true);
		copy.setTabSize(source.getTabSize());
		copy.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 10));
		copy.setText(source.getText());
		return copy;
	}

	/**
	 * Shows the print dialog of the system and prints.
	 * @param title written at the top of every page (null for none), the page number is at the bottom
	 * @return false when the user cancelled the print dialog
	 */
	public static boolean print(RSyntaxTextArea source, String title) throws PrinterException {
		RSyntaxTextArea copy = printCopy(source);
		MessageFormat header = title == null || title.trim().isEmpty() ? null : new MessageFormat(escape(title.trim()));
		return copy.print(header, new MessageFormat("{0}"), true, null, null, true);
	}

	/** Text that MessageFormat prints as it is (no placeholders, quotes kept) */
	static String escape(String text) {
		return text.replace("'", "''").replace("{", "'{'");
	}
}
