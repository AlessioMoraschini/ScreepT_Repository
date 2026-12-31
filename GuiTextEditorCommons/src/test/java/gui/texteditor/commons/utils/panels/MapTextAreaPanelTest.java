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
package gui.texteditor.commons.utils.panels;

import static org.junit.Assert.assertEquals;

import java.awt.Font;
import java.lang.reflect.Proxy;
import java.util.Arrays;

import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.junit.Assume;
import org.junit.Test;

import gui.texteditor.commons.utils.dialog.ITextAreaDialogs;
import resources.GeneralConfig;

public class MapTextAreaPanelTest {

	/** Typing in a long file must not write the whole map again */
	@Test
	public void onlyTheChangedPartIsWritten() {
		RSyntaxTextArea map = new RSyntaxTextArea();
		int[] written = new int[1];
		map.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				written[0] += e.getLength();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				written[0] += e.getLength();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// only the colors
			}
		});
		String[] texts = { "", "aaaa", "aaa", "aaaaa", "one\ntwo\nthree", "one\ntwo!\nthree", "one\nthree", "one\nthree", "", "x" };
		int[] expected = { 0, 4, 1, 2, 18, 1, 5, 0, 9, 1 };
		for (int i = 0; i < texts.length; i++) {
			written[0] = 0;
			MapTextAreaPanel.replaceChangedPart(map, texts[i]);
			assertEquals(texts[i], map.getText());
			assertEquals("step " + i, expected[i], written[0]);
		}
	}

	/** A second copy of a huge text ends the memory */
	@Test
	public void aHugeFileIsNotCopiedInTheMap() throws Exception {
		Assume.assumeFalse("needs a display server (no window is shown)", java.awt.GraphicsEnvironment.isHeadless());
		MapTextAreaPanel before = MapTextAreaPanel.singletonInstance;
		Font fontBefore = GeneralConfig.TXT_EDITOR_MINIMAP_FONT;
		GeneralConfig.TXT_EDITOR_MINIMAP_FONT = new Font("Dialog", Font.PLAIN, 4);
		RSyntaxTextArea[] area = new RSyntaxTextArea[1];
		MapTextAreaPanel[] map = new MapTextAreaPanel[1];
		try {
			SwingUtilities.invokeAndWait(() -> {
				area[0] = new RSyntaxTextArea("small");
				map[0] = new MapTextAreaPanel((ITextAreaDialogs) Proxy.newProxyInstance(getClass().getClassLoader(),
						new Class<?>[] { ITextAreaDialogs.class },
						(proxy, method, args) -> "getTargetTextArea".equals(method.getName()) ? area[0]
								: method.getReturnType() == boolean.class ? (Object) false : null));
				map[0].sync();
			});
			SwingUtilities.invokeAndWait(() -> {
				assertEquals("small", map[0].getTxtAreaMiniMap().getText());
				char[] huge = new char[MapTextAreaPanel.MAX_CHARS + 1];
				Arrays.fill(huge, 'a');
				for (int i = 100; i < huge.length; i += 100) {
					huge[i] = '\n';
				}
				area[0].setText(new String(huge));
				map[0].syncLight();
				assertEquals("", map[0].getTxtAreaMiniMap().getText());
				area[0].setText("small again");
				map[0].syncLight();
				assertEquals("small again", map[0].getTxtAreaMiniMap().getText());
			});
		} finally {
			MapTextAreaPanel.singletonInstance = before;
			GeneralConfig.TXT_EDITOR_MINIMAP_FONT = fontBefore;
		}
	}
}
