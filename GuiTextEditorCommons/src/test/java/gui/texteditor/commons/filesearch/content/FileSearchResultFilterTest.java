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
package gui.texteditor.commons.filesearch.content;

import static org.junit.Assert.assertEquals;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.JCheckBox;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.tree.TreeModel;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.texteditor.commons.filesearch.FileSearchActions;
import gui.texteditor.commons.filesearch.resultview.FileSearchResultViewer;
import various.common.light.files.om.FileContentSearchDTO;

/** Search in the files of a folder, then the results are narrowed with the bar above them (the window is never shown) */
public class FileSearchResultFilterTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private FileSearchResultViewer viewer;

	@Before
	public void search() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		file("a.log", "ERROR user anna\nerror disk\nnothing\nERROR users\n");
		file("b.log", "error network\n");
		file("c.log", "warning only\n");
		FileContentSearchDTO dto = new FileContentSearchDTO("error", false, false, false, false, new String[0]);
		new FileContentSearch(dto, Collections.singletonList(folder.getRoot()), new FileSearchActions() {
		}) {
			@Override
			FileSearchResultViewer newViewer(FileSearchActions actions, FileContentSearchDTO search) {
				return viewer = new FileSearchResultViewer(false, actions, null, search) {
					@Override
					public void setVisible(boolean visible) {
						// never shown
					}

					@Override
					public boolean isVisible() {
						return true; // the first result shows the window without passing from setVisible
					}
				};
			}
		}.startSearch(false);
		SwingUtilities.invokeAndWait(() -> { });
	}

	private void file(String name, String text) throws Exception {
		Files.write(folder.newFile(name).toPath(), text.getBytes(StandardCharsets.UTF_8));
	}

	private Object get(String name) throws Exception {
		Field f = FileSearchResultViewer.class.getDeclaredField(name);
		f.setAccessible(true);
		return f.get(viewer);
	}

	/** "a1,a4 b1": the lines shown of each file */
	private String shown() throws Exception {
		String[] out = new String[1];
		SwingUtilities.invokeAndWait(() -> {
			TreeModel model = viewer.resultsTree.getModel();
			List<String> files = new ArrayList<String>();
			for (int i = 0; i < model.getChildCount(model.getRoot()); i++) {
				Object file = model.getChild(model.getRoot(), i);
				StringBuilder sb = new StringBuilder();
				for (int j = 0; j < model.getChildCount(file); j++) {
					String line = model.getChild(file, j).toString();
					sb.append(j == 0 ? "" : ",").append(file.toString().contains(File.separator + "a.log") ? "a" : "b")
						.append(line.replaceAll("^\\D*(\\d+)(?s).*", "$1"));
				}
				files.add(sb.toString());
			}
			Collections.sort(files); // the files are read by more threads
			out[0] = String.join(" ", files);
		});
		return out[0];
	}

	private void filter(String text, boolean ignoreCase, boolean word, boolean wildcard, String expected) throws Exception {
		JTextField field = (JTextField) get("txtFilter");
		JCheckBox[] boxes = { (JCheckBox) get("chkFilterCase"), (JCheckBox) get("chkFilterWord"), (JCheckBox) get("chkFilterWild") };
		boolean[] on = { ignoreCase, word, wildcard };
		SwingUtilities.invokeAndWait(() -> {
			for (int i = 0; i < boxes.length; i++) {
				if (boxes[i].isSelected() != on[i]) {
					boxes[i].doClick(0);
				}
			}
			field.setText(text);
		});
		String now = "";
		for (int i = 0; i < 60 && !expected.equals(now); i++) {
			Thread.sleep(50);
			now = shown();
		}
		assertEquals(text, expected, now);
	}

	@Test
	public void theResultsAreNarrowedAndComeBack() throws Exception {
		assertEquals("a1,a2,a4 b1", shown());
		filter("disk", true, false, false, "a2");
		filter("USER", true, false, false, "a1,a4");
		filter("USER", false, false, false, "");
		filter("user", true, true, false, "a1");
		filter("e*user?", true, false, true, "a1,a4");
		filter("user?", true, true, true, "a4");
		filter("[", true, false, true, "");
		filter("net", true, false, false, "b1");
		filter("", true, false, false, "a1,a2,a4 b1");
	}
}
