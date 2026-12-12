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
package gui.texteditor.commons.findresults;

import static org.junit.Assert.assertEquals;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

import javax.swing.JList;
import javax.swing.SwingUtilities;

import org.junit.Test;

public class FindResultsPanelTest {

	private static void await(FindResultsPanel panel) throws Exception {
		for (int i = 0; i < 500 && panel.isSearching(); i++) {
			Thread.sleep(10);
		}
		Thread.sleep(100); // the last published groups
		SwingUtilities.invokeAndWait(() -> { });
	}

	private static JList<?> list(Container in) {
		for (Component c : in.getComponents()) {
			if (c instanceof JList) {
				return (JList<?>) c;
			}
			if (c instanceof Container) {
				JList<?> found = list((Container) c);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	@Test
	public void searchesEveryDocumentAndOpensAMatch() throws Exception {
		List<String> opened = new ArrayList<String>();
		FindResultsPanel[] panel = new FindResultsPanel[1];
		SwingUtilities.invokeAndWait(() -> {
			panel[0] = new FindResultsPanel((group, match) -> opened.add(group.title + ":" + match), () -> { });
			panel[0].search(Arrays.asList(new FindResultsPanel.Source(1, "a", () -> "one two one"),
					new FindResultsPanel.Source(2, "none", () -> "zzz"),
					new FindResultsPanel.Source(3, "broken", () -> {
						throw new java.io.IOException("gone");
					}),
					new FindResultsPanel.Source(4, "b", () -> "one")), Pattern.compile("one"), false, "one");
		});
		await(panel[0]);
		SwingUtilities.invokeAndWait(() -> {
			assertEquals(2, panel[0].model().groups().size());
			assertEquals(5, panel[0].model().getSize());
			JList<?> list = list(panel[0]);
			list.setSelectedIndex(2);
			list.getActionMap().get("find-open").actionPerformed(null);
			assertEquals("[a:1]", opened.toString());
			list.getActionMap().get("find-collapse").actionPerformed(null);
			assertEquals(3, panel[0].model().getSize());
		});
	}
}
