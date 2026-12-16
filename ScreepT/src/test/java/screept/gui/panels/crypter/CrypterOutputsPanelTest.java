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
package screept.gui.panels.crypter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;
import javax.swing.tree.DefaultMutableTreeNode;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class CrypterOutputsPanelTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private boolean answer;
	private CrypterOutputsPanel panel;
	private File enc;
	private File dec;

	@Before
	public void build() throws Exception {
		enc = tmp.newFolder("out-enc");
		dec = tmp.newFolder("out-dec");
		Files.write(new File(enc, "a.scpt").toPath(), new byte[] { 1 });
		Files.write(new File(dec, "a.txt").toPath(), new byte[] { 1 });
		SwingUtilities.invokeAndWait(() -> {
			panel = new CrypterOutputsPanel(new CrypterOutputsPanel.History(), (m, t) -> answer, m -> { }, f -> { }, f -> { });
			panel.registerEncrypted(enc);
			panel.registerDecrypted(dec);
		});
	}

	private List<String> menu(boolean decrypted) {
		List<String> ids = new ArrayList<String>();
		for (Component c : panel.menuFor((DefaultMutableTreeNode) panel.category(decrypted).getChildAt(0)).getComponents()) {
			if (c.getName() != null && c.getName().startsWith("crypter.")) {
				ids.add(c.getName());
			}
		}
		return ids;
	}

	@Test
	public void eachRunLandsInItsCategoryAndEmptyRunsAreLeftOut() throws Exception {
		File empty = tmp.newFolder("empty");
		SwingUtilities.invokeAndWait(() -> panel.registerEncrypted(empty));
		assertEquals(1, panel.category(false).getChildCount());
		assertEquals(1, panel.category(true).getChildCount());
	}

	@Test
	public void onlyDecryptedFoldersOpenAsWorkspace() {
		assertTrue(menu(true).contains("crypter.outputs_workspace"));
		assertFalse(menu(false).contains("crypter.outputs_workspace"));
		assertTrue(menu(false).contains("crypter.outputs_delete"));
	}

	private List<String> fileMenu(boolean decrypted, String name) {
		CrypterOutputsPanel.FileNode folder = (CrypterOutputsPanel.FileNode) panel.category(decrypted).getChildAt(0);
		folder.load();
		for (int i = 0; i < folder.getChildCount(); i++) {
			CrypterOutputsPanel.FileNode node = (CrypterOutputsPanel.FileNode) folder.getChildAt(i);
			if (node.file.getName().equals(name)) {
				List<String> ids = new ArrayList<String>();
				for (Component c : panel.menuFor(node).getComponents()) {
					if (c.getName() != null && c.getName().startsWith("crypter.")) {
						ids.add(c.getName());
					}
				}
				return ids;
			}
		}
		throw new AssertionError(name + " is not in the tree");
	}

	@Test
	public void aDecryptedFileOpensInTheEditorAndItsFolderAsWorkspace() {
		List<String> ids = fileMenu(true, "a.txt");
		assertTrue(ids.contains("crypter.outputs_open_with"));
		assertTrue(ids.contains("crypter.outputs_workspace"));
		assertFalse(ids.contains("crypter.outputs_open_decrypted"));
	}

	@Test
	public void anEncryptedFileOpensOnlyDecrypted() throws Exception {
		File plain = tmp.newFile("note.txt");
		Files.write(plain.toPath(), "hello".getBytes("UTF-8"));
		screept.crypter.engine.FileCrypter.encrypt(plain, enc, "password-123".toCharArray(), screept.crypter.engine.CryptoProfile.standard(),
				screept.crypter.engine.FileCrypter.OutputMode.values()[0]);
		List<String> ids = fileMenu(false, "note.txt.scpt");
		assertTrue(ids.contains("crypter.outputs_open_decrypted"));
		assertFalse(ids.contains("crypter.outputs_open"));
		assertFalse(ids.contains("crypter.outputs_workspace"));
		assertFalse("not in the engine format: nothing to open", fileMenu(false, "a.scpt").contains("crypter.outputs_open_decrypted"));
	}

	@Test
	public void filesAndFoldersCanBeDraggedButNotTheCategories() throws Exception {
		DefaultMutableTreeNode folder = (DefaultMutableTreeNode) panel.category(true).getChildAt(0);
		java.awt.datatransfer.Transferable t = CrypterOutputsPanel.transferableFor(new javax.swing.tree.TreePath[] { new javax.swing.tree.TreePath(folder.getPath()) });
		assertEquals(java.util.Collections.singletonList(dec.getAbsoluteFile()), t.getTransferData(java.awt.datatransfer.DataFlavor.javaFileListFlavor));
		assertTrue(CrypterOutputsPanel.transferableFor(new javax.swing.tree.TreePath[] { new javax.swing.tree.TreePath(panel.category(true).getPath()) }) == null);
	}

	@Test
	public void deleteNeedsAYes() throws Exception {
		answer = false;
		panel.delete(dec);
		Thread.sleep(300);
		assertTrue(dec.exists());
		answer = true;
		panel.delete(dec);
		for (int i = 0; i < 50 && dec.exists(); i++) {
			Thread.sleep(100);
		}
		assertFalse(dec.exists());
		assertTrue(enc.exists());
	}
}
