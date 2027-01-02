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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.util.Collections;

import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.texteditor.commons.filesearch.FileSearchActions;
import gui.texteditor.commons.filesearch.resultview.FileSearchResultViewer;
import various.common.light.files.om.FileContentSearchDTO;
import various.common.light.i18n.I18n;

/** A file that cannot be read is told in the title of the results, not only in the log */
public class FileContentSearchUnreadableTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private String title() throws Exception {
		FileContentSearchDTO dto = new FileContentSearchDTO("needle", false, false, false, false, new String[0]);
		FileSearchResultViewer[] viewer = new FileSearchResultViewer[1];
		new FileContentSearch(dto, Collections.singletonList(folder.getRoot()), new FileSearchActions() {
		}) {
			@Override
			FileSearchResultViewer newViewer(FileSearchActions actions, FileContentSearchDTO search) {
				return viewer[0] = new FileSearchResultViewer(false, actions, null, search) {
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
		String[] title = new String[1];
		SwingUtilities.invokeAndWait(() -> {
			title[0] = viewer[0].getTitle();
			viewer[0].dispose();
		});
		return title[0];
	}

	@Test
	public void lockedFileIsTold() throws Exception {
		Assume.assumeFalse("needs a display server (the window is never shown)", GraphicsEnvironment.isHeadless());
		Files.write(folder.newFile("a.txt").toPath(), "needle".getBytes("UTF-8"));
		File locked = folder.newFile("b.txt");
		Files.write(locked.toPath(), "needle".getBytes("UTF-8"));
		String told = I18n.fmt("fsearch.unread", 1).trim(); // the title is trimmed
		assertFalse(title().contains(told));
		try (RandomAccessFile file = new RandomAccessFile(locked, "rw"); FileLock lock = file.getChannel().lock()) {
			boolean readable;
			try {
				Files.readAllBytes(locked.toPath());
				readable = true;
			} catch (java.io.IOException e) {
				readable = false;
			}
			Assume.assumeFalse("only Windows refuses to read a locked file", readable);
			String title = title();
			assertTrue(title, title.contains(told));
		}
		assertEquals(2, folder.getRoot().list().length);
	}
}
