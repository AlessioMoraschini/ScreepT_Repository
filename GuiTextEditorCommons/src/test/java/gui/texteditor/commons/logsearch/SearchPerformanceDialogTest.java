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
package gui.texteditor.commons.logsearch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JTable;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The window with the speed of the searches (never shown) */
public class SearchPerformanceDialogTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static final SearchStats.Source SOURCE = SearchStats.Source.FILES;
	private static final long MB = 1024 * 1024;
	private SearchPerformanceDialog dialog;

	@Before
	public void needsDisplay() {
		Assume.assumeFalse("needs a display server (never shown)", GraphicsEnvironment.isHeadless());
		SearchStats.reset(SOURCE);
	}

	@After
	public void close() throws Exception {
		SearchStats.reset(SOURCE);
		SwingUtilities.invokeAndWait(() -> {
			if (dialog != null) {
				dialog.dispose();
			}
		});
	}

	private static void search(long mb, long millis, int kind) {
		SearchStats.record(new SearchStats.Sample(SOURCE, System.currentTimeMillis(), millis * 1000000L, mb * MB, 1234567, 5, SearchStats.MODE_BYTES, 2, kind));
	}

	private static List<JTable> tables(Container parent) {
		List<JTable> found = new ArrayList<>();
		for (Component c : parent.getComponents()) {
			if (c instanceof JTable) {
				found.add((JTable) c);
			} else if (c instanceof Container) {
				found.addAll(tables((Container) c));
			}
		}
		return found;
	}

	@Test
	public void theSearchesAreGroupedByKindAndNewOnesAppearAlone() throws Exception {
		search(100, 1000, 0);
		search(300, 1000, 0);
		search(50, 1000, 2);
		SwingUtilities.invokeAndWait(() -> dialog = new SearchPerformanceDialog(null, tmp.getRoot(), SOURCE));
		JTable kinds = tables(dialog.getContentPane()).get(0), searches = tables(dialog.getContentPane()).get(1);
		assertEquals("all, text, regex", 3, kinds.getRowCount());
		assertEquals("the kind of the last search", 1, searches.getRowCount());

		SwingUtilities.invokeAndWait(() -> kinds.setRowSelectionInterval(1, 1));
		assertEquals(2, searches.getRowCount());
		assertEquals("average", SearchStats.formatSpeed(200 * MB), kinds.getValueAt(1, 2));
		assertEquals("newest first", SearchStats.formatSpeed(300 * MB), searches.getValueAt(0, 4));
		assertEquals("1,234,567", searches.getValueAt(0, 5));

		search(200, 1000, 0);
		SwingUtilities.invokeAndWait(() -> { });
		assertEquals(3, searches.getRowCount());
		assertEquals("the chosen kind stays", 1, kinds.getSelectedRow());
		paint();

		SearchStats.reset(SOURCE);
		SwingUtilities.invokeAndWait(() -> { });
		assertEquals(0, searches.getRowCount());
		assertEquals("only the row of all", 1, kinds.getRowCount());
		assertEquals("-", kinds.getValueAt(0, 2));
		paint();
	}

	@Test
	public void searchesTooShortToBeMeasuredHaveNoSpeed() throws Exception {
		search(0, 0, 0);
		SwingUtilities.invokeAndWait(() -> dialog = new SearchPerformanceDialog(null, null, SOURCE));
		assertEquals("-", tables(dialog.getContentPane()).get(1).getValueAt(0, 4));
		paint();
	}

	private void paint() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			BufferedImage image = new BufferedImage(Math.max(1, dialog.getWidth()), Math.max(1, dialog.getHeight()), BufferedImage.TYPE_INT_RGB);
			dialog.getContentPane().paint(image.getGraphics());
			assertTrue(image.getWidth() > 200);
		});
	}
}
