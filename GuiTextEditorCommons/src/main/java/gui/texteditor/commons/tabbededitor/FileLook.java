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
package gui.texteditor.commons.tabbededitor;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;

import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import javax.swing.text.Segment;

/** What a save would not give back of a file: bytes that are not valid in its encoding, line ends of more than one kind */
final class FileLook {

	private FileLook() {
	}

	/** The sign that Java puts in place of the bytes that are not valid (or that the file really has) */
	static boolean hasReplacementSigns(Document text) {
		Segment part = new Segment();
		part.setPartialReturn(true); // no copy of the text
		int length = text.getLength();
		try {
			for (int from = 0; from < length; from += part.count) {
				text.getText(from, length - from, part);
				for (int i = part.offset; i < part.offset + part.count; i++) {
					if (part.array[i] == '\uFFFD') {
						return true;
					}
				}
			}
		} catch (BadLocationException e) {
			return true; // the file tells
		}
		return false;
	}

	/** False when some bytes are not valid in that encoding: the text shows a replacement sign for them */
	static boolean isValidIn(File file, String encoding) throws IOException {
		try (Reader reader = new InputStreamReader(new FileInputStream(file), Charset.forName(encoding).newDecoder()
				.onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT))) {
			char[] buffer = new char[8192];
			while (reader.read(buffer) >= 0) {
				// only the errors count
			}
			return true;
		} catch (CharacterCodingException e) {
			return false;
		}
	}

	/** Reads the whole file (a part of it can be locked: the error comes out here) and tells if its line ends are of more than one kind */
	static boolean hasMixedLineEnds(File file) throws IOException {
		boolean crlf = false, lf = false, cr = false, afterCr = false;
		try (InputStream in = new FileInputStream(file)) {
			byte[] buffer = new byte[64 * 1024];
			int read;
			long position = 0;
			int first = -1, other = 0; // the two bytes of a character of UTF-16
			int order = 0; // of UTF-16, as its mark tells: 1 high byte first, 2 low byte first
			while ((read = in.read(buffer)) > 0) {
				for (int i = 0; i < read; i++) {
					int b = buffer[i] & 0xFF;
					boolean second = (position++ & 1) == 1;
					if (position == 1) {
						first = b;
					} else if (position == 2) {
						order = first == 0xFE && b == 0xFF ? 1 : first == 0xFF && b == 0xFE ? 2 : 0;
					}
					if (order != 0) {
						if (!second) {
							other = b;
							continue;
						}
						b = order == 1 ? other << 8 | b : b << 8 | other; // a half alone can look like a line end
					} else if (b == 0) {
						continue; // UTF-16 without its mark
					}
					if (b == '\n') {
						crlf |= afterCr;
						lf |= !afterCr;
					} else if (afterCr) {
						cr = true;
					}
					afterCr = b == '\r';
				}
			}
		}
		cr |= afterCr;
		return crlf ? lf || cr : lf && cr;
	}
}
