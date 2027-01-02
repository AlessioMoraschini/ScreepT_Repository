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
package gui.texteditor.commons.filesearch.name;

import static org.junit.Assert.assertEquals;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

import javax.swing.JFrame;
import javax.swing.JTextField;
import javax.swing.ListModel;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.commons.dialogutils.GenericFileChooserDialog;
import gui.commons.list.FileDropList;
import initializer.configs.impl.INItializer;

/** Search of the files by name, as the user does it: the window is never shown */
public class FileNameSearchDialogTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private INItializer conf;
	private File workspace;
	private FileNameSearchDialog dialog;
	private int asked;

	@Before
	public void build() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		conf = new INItializer();
		workspace = tmp.newFolder("workspace");
		new File(workspace, "sub").mkdir();
		for (String name : new String[] { "report.txt", "sub/old_report.txt", "notes.md" }) {
			new File(workspace, name).createNewFile();
		}
		conf.getTextEditorOpt().defaultWorkspacePath = workspace.getAbsolutePath();
		conf.getFileOpt().setfNameSearchUseManual(false);
	}

	@After
	public void close() throws Exception {
		if (dialog != null) {
			SwingUtilities.invokeAndWait(dialog::dispose);
		}
	}

	private void open() throws Exception {
		FutureTask<FileNameSearchDialog> make = new FutureTask<FileNameSearchDialog>(() -> {
			FileNameSearchDialog d = new FileNameSearchDialog(new JFrame(), conf);
			d.fileChooser = new GenericFileChooserDialog(null) {
				@Override
				public File directoRead(JFrame parent, String title) {
					asked++;
					return null; // cancelled by user
				}
			};
			return d;
		});
		SwingUtilities.invokeAndWait(make);
		dialog = make.get();
		SwingUtilities.invokeAndWait(() -> { });
	}

	private static Object get(Object owner, String name) throws Exception {
		java.lang.reflect.Field f = FileNameSearchDialog.class.getDeclaredField(name);
		f.setAccessible(true);
		return f.get(owner);
	}

	private String found() throws Exception {
		Callable<String> read = () -> {
			ListModel<File> model = ((FileDropList) get(dialog, "fileDropList")).getList().getModel();
			List<String> names = new ArrayList<String>();
			for (int i = 0; i < model.getSize(); i++) {
				names.add(model.getElementAt(i).getName());
			}
			return names.toString();
		};
		FutureTask<String> task = new FutureTask<String>(read);
		SwingUtilities.invokeAndWait(task);
		return task.get();
	}

	private void search(String text, String expected) throws Exception {
		JTextField field = (JTextField) get(dialog, "textField");
		SwingUtilities.invokeAndWait(() -> field.setText(text));
		String shown = "";
		for (int i = 0; i < 100 && !expected.equals(shown); i++) {
			Thread.sleep(50);
			shown = found();
		}
		assertEquals(text, expected, shown);
	}

	@Test
	public void theNamesThatStartWithTheTextComeFirst() throws Exception {
		open();
		search("report", "[report.txt, old_report.txt]");
		search("*.md", "[notes.md]");
		search("no such", "[]");
		search("REPORT.", "[report.txt, old_report.txt]");
	}

	/** The names of the last 5 minutes were shown again: a file just created was not found */
	@Test
	public void aFileCreatedAfterTheLastSearchIsFound() throws Exception {
		open();
		search("notes", "[notes.md]");
		SwingUtilities.invokeAndWait(dialog::dispose);
		new File(workspace, "zz_notes.md").createNewFile();
		open();
		search("notes", "[notes.md, zz_notes.md]");
	}

	/** The folder chosen for the search was on a USB stick: without it the window stayed without a folder and gave errors */
	@Test
	public void withoutTheFolderOfTheSearchTheWorkspaceIsUsed() throws Exception {
		conf.getFileOpt().setfNameSearchUseManual(true);
		conf.getFileOpt().setfNameSearchManualDir(new File(tmp.getRoot(), "away"));
		open();
		assertEquals(1, asked);
		assertEquals(workspace, dialog.getRootDir());
		search("notes", "[notes.md]");
	}
}
