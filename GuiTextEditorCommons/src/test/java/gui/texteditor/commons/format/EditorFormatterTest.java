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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.junit.Test;

/** The format action on a real editor area: selection or whole text, editor indentation, one undo step */
public class EditorFormatterTest {

	private static final String MESSY = "class A {\nvoid f() {   \nx();\n\n\n}\n}\n";

	@Test
	public void wholeTextIsFormattedAndOneUndoRestoresIt() {
		RSyntaxTextArea area = new RSyntaxTextArea(MESSY);
		area.discardAllEdits();
		assertTrue(EditorFormatter.format(area, ".java", 4));
		assertEquals("class A {\n\tvoid f() {\n\t\tx();\n\n\t}\n}\n", area.getText());
		assertFalse("formatting again changes nothing", EditorFormatter.format(area, ".java", 4));
		area.undoLastAction();
		assertEquals(MESSY, area.getText());
	}

	@Test
	public void onlyTheSelectedLinesChangeWithTheEmulatedTabs() {
		RSyntaxTextArea area = new RSyntaxTextArea("keep   \n  if (a) {\nb();\n }\nkeep   \n");
		area.setTabsEmulated(true);
		int start = area.getText().indexOf("if");   // inside the line: the whole line is taken
		int end = area.getText().indexOf(" }") + 2;
		area.select(start, end);
		assertTrue(EditorFormatter.format(area, "js", 2));
		assertEquals("keep   \n  if (a) {\n    b();\n  }\nkeep   \n", area.getText());
		assertEquals("  if (a) {\n    b();\n  }", area.getSelectedText());
	}
}
