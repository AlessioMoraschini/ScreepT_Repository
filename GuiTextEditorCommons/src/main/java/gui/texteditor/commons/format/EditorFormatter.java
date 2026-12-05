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

import javax.swing.text.BadLocationException;

import org.apache.log4j.Logger;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;

/** "Format" of the file editor (toolbar button, Ctrl+Shift+F): the selected lines, or the whole text, in one undo step */
public final class EditorFormatter {

	private static final Logger logger = Logger.getLogger(EditorFormatter.class);

	private EditorFormatter() {
	}

	/**
	 * Formats the lines touched by the selection, or the whole text when nothing is selected, with the indentation of the
	 * editor (tab, or spaces when the tabs are emulated).
	 * @param extension language of the tab (".java", "sql"...)
	 * @return true if the text changed
	 */
	public static boolean format(RSyntaxTextArea area, String extension, int tabSize) {
		String indent = area.getTabsEmulated() ? CodeFormatter.repeat(" ", Math.max(1, tabSize)) : "\t";
		int selStart = area.getSelectionStart();
		int selEnd = area.getSelectionEnd();
		boolean selection = selStart != selEnd;
		try {
			int from = 0;
			int to = area.getDocument().getLength();
			if (selection) {
				// whole lines; a selection ending at the start of a line does not take that line
				int lastOffset = selEnd > selStart && selEnd == area.getLineStartOffset(area.getLineOfOffset(selEnd)) ? selEnd - 1 : selEnd;
				from = area.getLineStartOffset(area.getLineOfOffset(selStart));
				to = area.getLineEndOffset(area.getLineOfOffset(lastOffset));
			}
			String original = area.getText(from, to - from);
			String formatted = selection ? CodeFormatter.formatBlock(original, extension, indent) : CodeFormatter.format(original, extension, indent);
			if (original.endsWith("\n") && !formatted.endsWith("\n")) {
				formatted += "\n";
			}
			if (formatted.equals(original)) {
				return false;
			}
			int caretLine = area.getCaretLineNumber();
			area.beginAtomicEdit();
			try {
				area.replaceRange(formatted, from, to);
			} finally {
				area.endAtomicEdit();
			}
			if (selection) {
				area.select(from, from + formatted.length() - (formatted.endsWith("\n") ? 1 : 0)); // the block, without its last line break
			} else {
				area.setCaretPosition(area.getLineStartOffset(Math.min(caretLine, area.getLineCount() - 1)));
			}
			return true;
		} catch (BadLocationException | RuntimeException e) {
			logger.error("Cannot format the text as " + extension, e);
			return false;
		}
	}
}
