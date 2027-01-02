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
package screept.gui.utils.tree;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.RandomAccessFile;
import java.util.Arrays;
import java.util.Collections;

import javax.swing.JMenuItem;
import javax.swing.JTextArea;
import javax.swing.JTree;
import javax.swing.tree.TreePath;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.commons.treeutils.om.FileTreeModel;
import screept.gui.GuiTestSupport;
import screept.gui.GuiTestSupport.ScriptedDialogs;
import screept.gui.frames.KeyDictionaryFrame;
import screept.gui.utils.tree.keydictionary.TreeFileMouseListenerDictionary;
import various.common.light.i18n.I18n;

/** A key image the user asked to delete and that is still on the disk must be told, never "deleted" */
public class KeyImagesDeletionTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void theFilesStillThereAreReturned() throws Exception {
		File gone = tmp.newFile("gone.png");
		File full = tmp.newFolder("full"); // a folder with something inside cannot be deleted, on every system
		assertTrue(new File(full, "x").createNewFile());
		File missing = new File(tmp.getRoot(), "missing.png");
		assertEquals(Collections.singletonList("full"), KeyDictionaryFrame.deleteKeys(Arrays.asList(gone, full, missing)));
		assertFalse(gone.exists());
	}

	@Test
	public void aKeyInUseIsNotToldDeleted() throws Exception {
		Assume.assumeTrue("only Windows keeps an open file", System.getProperty("os.name").startsWith("Windows"));
		File key = tmp.newFile("my key.png");
		JTree tree = new JTree(new FileTreeModel(tmp.getRoot()));
		JTextArea log = new JTextArea();
		TreeFileMouseListenerDictionary listener = new TreeFileMouseListenerDictionary(null, null, tree, log, null);
		ScriptedDialogs dialogs = new ScriptedDialogs(null);
		GuiTestSupport.set(listener, "dialogHelper", dialogs);
		dialogs.answers.addAll(Arrays.asList(true, true));
		tree.setSelectionPath(new TreePath(new Object[] { tmp.getRoot(), key }));
		try (RandomAccessFile open = new RandomAccessFile(key, "r")) {
			delete(tree);
		}
		assertTrue(key.exists());
		assertEquals(I18n.fmt("diskusage.not_deleted", "my key.png"), log.getText());
		assertEquals(1, dialogs.warnings());
		delete(tree);
		assertFalse(key.exists());
		assertTrue(log.getText(), log.getText().contains(I18n.t("msg.files_deleted")));
	}

	private static void delete(JTree tree) {
		for (java.awt.Component c : tree.getComponentPopupMenu().getComponents()) {
			if (c instanceof JMenuItem && I18n.t("app.delete_selected_key_images").equals(((JMenuItem) c).getText())) {
				((JMenuItem) c).doClick();
			}
		}
	}
}
