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

import org.fife.ui.rsyntaxtextarea.RSyntaxDocument;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rsyntaxtextarea.parser.AbstractParser;
import org.fife.ui.rsyntaxtextarea.parser.DefaultParseResult;
import org.fife.ui.rsyntaxtextarea.parser.DefaultParserNotice;
import org.fife.ui.rsyntaxtextarea.parser.ParseResult;

import gui.texteditor.commons.format.DataCheck.Problem;

/** Underlines the first error of a JSON or XML text while it is written, the reason is in its tooltip; the other texts are not read */
public final class DataParser extends AbstractParser {

	/** It runs at the pauses of the typing, in the thread of the window: a bigger text is checked only on request */
	static final int MAX_CHARS = 1000000;

	/** Off in the preferences: the errors already shown go away at the next change of the text */
	private static volatile boolean active = true;

	public static void setActive(boolean on) {
		active = on;
	}

	@Override
	public ParseResult parse(RSyntaxDocument doc, String style) {
		DefaultParseResult result = new DefaultParseResult(this);
		result.setParsedLines(0, Math.max(0, doc.getDefaultRootElement().getElementCount() - 1));
		boolean json = SyntaxConstants.SYNTAX_STYLE_JSON.equals(style);
		boolean commented = SyntaxConstants.SYNTAX_STYLE_JSON_WITH_COMMENTS.equals(style);
		boolean xml = SyntaxConstants.SYNTAX_STYLE_XML.equals(style);
		if (!active || !(json || commented || xml) || doc.getLength() > MAX_CHARS) {
			return result;
		}
		try {
			String text = doc.getText(0, doc.getLength());
			if (text.trim().isEmpty() || (xml && text.trim().startsWith("<!ELEMENT"))) {
				return result; // nothing yet, or a DTD
			}
			Problem problem = xml ? DataCheck.checkXml(text) : commented ? JsonReader.check(text, true) : JsonReader.checkWhileWriting(text);
			if (problem != null) {
				int offset = Math.max(0, Math.min(problem.offset, text.length() - 1));
				while (offset > 0 && (text.charAt(offset) == '\n' || text.charAt(offset) == '\r')) {
					offset--; // the end of a line has nothing to underline
				}
				result.addNotice(new DefaultParserNotice(this, problem.message, doc.getDefaultRootElement().getElementIndex(offset), offset, 1));
			}
		} catch (BadLocationException e) {
			// the text changed meanwhile: the next pause reads it again
		}
		return result;
	}
}
