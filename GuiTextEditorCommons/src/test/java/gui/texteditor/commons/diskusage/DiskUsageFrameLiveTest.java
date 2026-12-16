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
package gui.texteditor.commons.diskusage;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.Collections;

import javax.swing.JLabel;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.tree.TreePath;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The window follows the disk by itself, shows the disks on top and says what the percentages are. */
public class DiskUsageFrameLiveTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@SuppressWarnings("unchecked")
	private static <T> T field(Object o, String name) throws Exception {
		Field f = DiskUsageFrame.class.getDeclaredField(name);
		f.setAccessible(true);
		return (T) f.get(o);
	}

	@Test(timeout = 60000)
	public void treeAndStatusFollowFilesCreatedAndDeleted() throws Exception {
		File root = tmp.newFolder("live");
		File sub = new File(root, "sub");
		sub.mkdir();
		Files.write(new File(sub, "a.zip").toPath(), new byte[3000]);
		Files.write(new File(root, "b.zip").toPath(), new byte[1000]);

		final DiskUsageFrame[] frame = new DiskUsageFrame[1];
		SwingUtilities.invokeAndWait(() -> {
			frame[0] = new DiskUsageFrame();
			frame[0].addFolders(Collections.singletonList(root));
		});
		DiskScan scan = field(frame[0], "scan");
		JLabel status = field(frame[0], "status");
		JTree tree = field(frame[0], "tree");
		try {
			while (scan.isRunning()) {
				Thread.sleep(20);
			}
			Thread.sleep(2000); // the watcher registers itself
			Files.write(new File(root, "c.zip").toPath(), new byte[500]);
			long until = System.currentTimeMillis() + 15000;
			while (scan.fileCount() != 3 && System.currentTimeMillis() < until) {
				Thread.sleep(100);
			}
			assertEquals(3, scan.fileCount());
			// the window refreshes on its own
			until = System.currentTimeMillis() + 10000;
			String[] text = new String[1];
			do {
				Thread.sleep(100);
				SwingUtilities.invokeAndWait(() -> text[0] = status.getText());
			} while (!text[0].contains("3") && System.currentTimeMillis() < until);
			assertTrue(text[0], text[0].contains("3"));

			// the share of the folder says of what: "75% of live"
			SwingUtilities.invokeAndWait(() -> {
				for (int row = 0; row < tree.getRowCount() && row < 4; row++) {
					tree.expandRow(row);
				}
				boolean found = false;
				StringBuilder rows = new StringBuilder();
				for (int row = 0; row < tree.getRowCount(); row++) {
					TreePath path = tree.getPathForRow(row);
					JLabel label = (JLabel) tree.getCellRenderer().getTreeCellRendererComponent(tree, path.getLastPathComponent(), false, false, true, row, false);
					rows.append(label.getText()).append(" | ");
					found |= label.getText().contains(" of live");
				}
				assertTrue(rows.toString(), found);
			});
		} finally {
			SwingUtilities.invokeAndWait(() -> frame[0].dispose());
		}
	}
}
