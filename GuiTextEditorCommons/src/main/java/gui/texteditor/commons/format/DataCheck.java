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

import java.io.StringReader;

import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;

import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

import gui.texteditor.commons.format.CodeFormatter.Family;
import various.common.light.i18n.I18n;

/** Says if a JSON or XML text is valid and, when it is not, where and why; it also writes it without the spaces that mean nothing */
public final class DataCheck {

	/** The first error of a text */
	public static final class Problem {
		/** Position in the text, always inside it */
		public final int offset;
		/** From 1, as the editor shows them */
		public final int line;
		public final int column;
		public final String message;

		Problem(String text, int offset, String message) {
			this.offset = Math.max(0, Math.min(offset, text.length()));
			int row = 1;
			int start = 0;
			for (int i = text.indexOf('\n'); i >= 0 && i < this.offset; i = text.indexOf('\n', i + 1)) {
				row++;
				start = i + 1;
			}
			this.line = row;
			this.column = this.offset - start + 1;
			this.message = message;
		}

		@Override
		public String toString() {
			return I18n.fmt("datacheck.position", line, column, message);
		}
	}

	private DataCheck() {
	}

	/** True for the languages that can be checked and minified */
	public static boolean supports(String extension) {
		return isJson(extension) || CodeFormatter.familyOf(extension) == Family.XML && !extension.toLowerCase().endsWith("dtd");
	}

	private static boolean isJson(String extension) {
		return CodeFormatter.familyOf(extension) == Family.JSON || isCommentedJson(extension);
	}

	private static boolean isCommentedJson(String extension) {
		return extension != null && extension.toLowerCase().endsWith("jsonc");
	}

	/** @return the first error, null when the text is valid */
	public static Problem check(String text, String extension) {
		return isJson(extension) ? JsonReader.check(text, isCommentedJson(extension)) : checkXml(text);
	}

	/** @return the text on one line, null when it is not valid */
	public static String minify(String text, String extension) {
		if (check(text, extension) != null) {
			return null;
		}
		return isJson(extension) ? JsonReader.minify(text) : MarkupFormatter.xmlMinified(text.replace("\r\n", "\n"));
	}

	/** Well-formed or not, with the parser of Java: nothing outside the text is read, neither files nor addresses */
	static Problem checkXml(String text) {
		if (text.trim().isEmpty()) {
			return new Problem(text, 0, I18n.t("datacheck.empty"));
		}
		if (text.charAt(0) == '\uFEFF') { // byte order mark: not part of the document
			text = ' ' + text.substring(1);
			if (text.startsWith(" <?xml")) {
				Problem inner = checkXml(text.substring(1));
				return inner == null ? null : new Problem(text, inner.offset + 1, inner.message);
			}
		}
		try {
			SAXParserFactory factory = SAXParserFactory.newInstance();
			factory.setNamespaceAware(true);
			factory.setValidating(false);
			feature(factory, "http://javax.xml.XMLConstants/feature/secure-processing", true);
			feature(factory, "http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
			feature(factory, "http://xml.org/sax/features/external-general-entities", false);
			feature(factory, "http://xml.org/sax/features/external-parameter-entities", false);
			SAXParser parser = factory.newSAXParser();
			parser.parse(new InputSource(new StringReader(text)), new DefaultHandler() {
				@Override
				public InputSource resolveEntity(String publicId, String systemId) {
					return new InputSource(new StringReader(""));
				}

				@Override
				public void fatalError(SAXParseException e) throws SAXException {
					throw e;
				}
			});
			return null;
		} catch (SAXParseException e) {
			return new Problem(text, offsetOf(text, e.getLineNumber(), e.getColumnNumber()), e.getLocalizedMessage());
		} catch (Exception | StackOverflowError e) {
			return new Problem(text, 0, String.valueOf(e.getMessage()));
		}
	}

	private static void feature(SAXParserFactory factory, String name, boolean value) {
		try {
			factory.setFeature(name, value);
		} catch (Exception e) {
			// another parser on the classpath without this feature: resolveEntity keeps it away from files and network
		}
	}

	private static int offsetOf(String text, int line, int column) {
		int start = 0;
		for (int i = 1; i < line; i++) {
			int next = text.indexOf('\n', start);
			if (next < 0) {
				break;
			}
			start = next + 1;
		}
		return start + Math.max(0, column - 1);
	}
}
