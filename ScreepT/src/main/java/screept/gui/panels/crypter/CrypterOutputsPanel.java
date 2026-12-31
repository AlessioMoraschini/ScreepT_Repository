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

import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Consumer;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;
import javax.swing.TransferHandler;
import javax.swing.border.EmptyBorder;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeWillExpandListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;

import org.apache.log4j.Logger;

import gui.commons.frameutils.utils.GuiUtilsExtended;
import screept.crypter.engine.CryptoProfile;
import screept.crypter.engine.FileCrypter;
import various.common.light.i18n.I18n;

/**
 * The folders that Creept and DeCreept have produced in this session, as a file tree split into encrypted and
 * decrypted output. The list lives in memory only: the paths of decrypted data are never written down.
 */
public final class CrypterOutputsPanel extends JPanel {

	private static final long serialVersionUID = 1L;
	private static final Logger logger = Logger.getLogger(CrypterOutputsPanel.class);

	private final BiPredicate<String, String> confirm;
	private final Consumer<String> warn;
	private final Consumer<File> openAsWorkspace;
	private final Consumer<File> openInEditor;

	/** The output folders of a session, newest first */
	public static final class History {
		final List<File> encrypted = new ArrayList<File>();
		final List<File> decrypted = new ArrayList<File>();
	}

	private final DefaultMutableTreeNode root = new DefaultMutableTreeNode();
	private final DefaultMutableTreeNode encrypted = new DefaultMutableTreeNode(I18n.t("crypter.outputs_encrypted"));
	private final DefaultMutableTreeNode decrypted = new DefaultMutableTreeNode(I18n.t("crypter.outputs_decrypted"));
	private final DefaultTreeModel model = new DefaultTreeModel(root);
	private final JTree tree = new JTree(model);
	private final History history;

	/** A file or folder of the tree; folders read their content when they are opened */
	static final class FileNode extends DefaultMutableTreeNode {
		private static final long serialVersionUID = 1L;
		final File file;
		final boolean folder;

		FileNode(File file) {
			super(file);
			this.file = file;
			// a link to a folder is a leaf: the tree never walks outside of the output folder
			this.folder = Files.isDirectory(file.toPath(), LinkOption.NOFOLLOW_LINKS);
		}

		@Override
		public boolean isLeaf() {
			return !folder;
		}

		void load() {
			removeAllChildren();
			File[] files = folder ? file.listFiles() : null;
			if (files == null) {
				return;
			}
			Arrays.sort(files, (a, b) -> a.isDirectory() != b.isDirectory() ? (a.isDirectory() ? -1 : 1) : a.getName().compareToIgnoreCase(b.getName()));
			for (File f : files) {
				add(new FileNode(f));
			}
		}

		@Override
		public String toString() {
			return file.getName();
		}
	}

	public CrypterOutputsPanel(History history, BiPredicate<String, String> confirm, Consumer<String> warn, Consumer<File> openAsWorkspace,
			Consumer<File> openInEditor) {
		super(new BorderLayout());
		this.history = history;
		this.openInEditor = openInEditor;
		this.confirm = confirm;
		this.warn = warn;
		this.openAsWorkspace = openAsWorkspace;
		root.add(encrypted);
		root.add(decrypted);
		model.reload();
		tree.setRootVisible(false);
		tree.setShowsRootHandles(true);
		tree.setRowHeight(24);
		// the files can be dragged into the two pools (and anywhere else that takes files), always as a copy
		tree.setDragEnabled(true);
		tree.setTransferHandler(new TransferHandler() {
			private static final long serialVersionUID = 1L;

			@Override
			public int getSourceActions(JComponent c) {
				return COPY;
			}

			@Override
			protected Transferable createTransferable(JComponent c) {
				return transferableFor(tree.getSelectionPaths());
			}
		});
		ToolTipManager.sharedInstance().registerComponent(tree);
		I18n.userContent(tree);
		tree.setCellRenderer(new DefaultTreeCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public java.awt.Component getTreeCellRendererComponent(JTree t, Object value, boolean sel, boolean expanded, boolean leaf, int row, boolean focus) {
				boolean asFolder = !(value instanceof FileNode) || ((FileNode) value).folder;
				super.getTreeCellRendererComponent(t, value, sel, expanded, leaf && !asFolder, row, focus);
				if (leaf && asFolder) {
					setIcon(getClosedIcon());
				}
				setToolTipText(value instanceof FileNode ? ((FileNode) value).file.getAbsolutePath() : null);
				return this;
			}
		});
		tree.addTreeWillExpandListener(new TreeWillExpandListener() {
			@Override
			public void treeWillExpand(TreeExpansionEvent event) {
				Object node = event.getPath().getLastPathComponent();
				if (node instanceof FileNode) {
					((FileNode) node).load();
					model.nodeStructureChanged((FileNode) node);
				}
			}

			@Override
			public void treeWillCollapse(TreeExpansionEvent event) {
				// nothing to do
			}
		});
		tree.addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				popup(e);
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				popup(e);
			}

			private void popup(MouseEvent e) {
				if (!e.isPopupTrigger()) {
					return;
				}
				TreePath path = tree.getPathForLocation(e.getX(), e.getY());
				if (path != null) {
					tree.setSelectionPath(path);
				}
				menuFor(path == null ? null : (DefaultMutableTreeNode) path.getLastPathComponent()).show(tree, e.getX(), e.getY());
			}
		});
		JLabel hint = new JLabel("<html>" + I18n.t("crypter.outputs_hint") + "</html>");
		hint.setBorder(new EmptyBorder(8, 10, 8, 10));
		hint.setEnabled(false);
		JButton reload = new JButton(I18n.t("crypter.outputs_refresh"));
		reload.addActionListener(e -> refresh());
		JPanel buttonBox = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 8, 6));
		buttonBox.add(reload);
		JButton tempFolder = new JButton(I18n.t("crypter.open_temp_folder"));
		tempFolder.setToolTipText(resources.GeneralConfig.TEMP_DECRIPTED_ROOT_PATH);
		tempFolder.addActionListener(e -> {
			File dir = resources.GeneralConfig.TEMP_DECRIPTED_ROOT;
			dir.mkdirs();
			GuiUtilsExtended.openInFileSystem(dir);
		});
		buttonBox.add(tempFolder);
		JPanel header = new JPanel(new BorderLayout());
		header.add(hint, BorderLayout.CENTER);
		header.add(buttonBox, BorderLayout.EAST);
		add(header, BorderLayout.NORTH);
		add(new JScrollPane(tree), BorderLayout.CENTER);
		refresh();
	}

	/** Adds the folder of a finished Creept, if it has something in it. Callable from any thread. */
	public void registerEncrypted(File folder) {
		register(history.encrypted, encrypted, folder);
	}

	/** Adds the folder of a finished DeCreept, if it has something in it. Callable from any thread. */
	public void registerDecrypted(File folder) {
		register(history.decrypted, decrypted, folder);
	}

	private void register(final List<File> list, final DefaultMutableTreeNode category, final File folder) {
		if (!SwingUtilities.isEventDispatchThread()) {
			SwingUtilities.invokeLater(() -> register(list, category, folder));
			return;
		}
		String[] content = folder == null ? null : folder.list();
		if (content == null || content.length == 0) {
			return;
		}
		File absolute = folder.getAbsoluteFile();
		list.remove(absolute);
		list.add(0, absolute);
		refresh();
		// the new folder is the first of its category: open and selected
		TreePath added = new TreePath(((DefaultMutableTreeNode) category.getChildAt(0)).getPath());
		tree.expandPath(added);
		tree.setSelectionPath(added);
	}

	/** Reads the folders again, keeping open the ones that were open; the ones that are gone leave the list */
	void refresh() {
		java.util.Set<File> open = new java.util.HashSet<File>();
		Enumeration<TreePath> expanded = tree.getExpandedDescendants(new TreePath(root));
		while (expanded != null && expanded.hasMoreElements()) {
			Object node = expanded.nextElement().getLastPathComponent();
			if (node instanceof FileNode) {
				open.add(((FileNode) node).file);
			}
		}
		fill(encrypted, history.encrypted);
		fill(decrypted, history.decrypted);
		model.reload();
		for (DefaultMutableTreeNode category : Arrays.asList(encrypted, decrypted)) {
			tree.expandPath(new TreePath(category.getPath()));
			reopen(category, open);
		}
	}

	private void reopen(DefaultMutableTreeNode parent, java.util.Set<File> open) {
		for (Object child : Collections.list(parent.children())) {
			FileNode node = (FileNode) child;
			if (node.folder && open.contains(node.file)) {
				tree.expandPath(new TreePath(node.getPath())); // reads the folder again
				reopen(node, open);
			}
		}
	}

	private static void fill(DefaultMutableTreeNode category, List<File> folders) {
		category.removeAllChildren();
		folders.removeIf(f -> !f.isDirectory());
		for (File f : folders) {
			category.add(new FileNode(f));
		}
	}

	/** The files of the selected nodes, as a file list; null if no file or folder is selected */
	static Transferable transferableFor(TreePath[] paths) {
		final List<File> files = new ArrayList<File>();
		for (TreePath path : paths == null ? new TreePath[0] : paths) {
			Object node = path.getLastPathComponent();
			if (node instanceof FileNode) {
				files.add(((FileNode) node).file);
			}
		}
		if (files.isEmpty()) {
			return null;
		}
		return new Transferable() {
			@Override
			public DataFlavor[] getTransferDataFlavors() {
				return new DataFlavor[] { DataFlavor.javaFileListFlavor };
			}

			@Override
			public boolean isDataFlavorSupported(DataFlavor flavor) {
				return DataFlavor.javaFileListFlavor.equals(flavor);
			}

			@Override
			public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
				if (!isDataFlavorSupported(flavor)) {
					throw new UnsupportedFlavorException(flavor);
				}
				return files;
			}
		};
	}

	DefaultMutableTreeNode category(boolean isDecrypted) {
		return isDecrypted ? decrypted : encrypted;
	}

	JPopupMenu menuFor(DefaultMutableTreeNode node) {
		JPopupMenu menu = new JPopupMenu();
		if (node instanceof FileNode) {
			final FileNode n = (FileNode) node;
			boolean plain = decrypted.isNodeDescendant(n);
			if (!n.folder && plain) {
				menu.add(item("crypter.outputs_open_with", () -> openInEditor.accept(n.file)));
				menu.add(item("crypter.outputs_open", () -> open(n.file)));
			} else if (!n.folder && opensDecrypted(n.file)) {
				// an encrypted file is never handed to the system: it opens only decrypted, in the file editor
				menu.add(item("crypter.outputs_open_decrypted", () -> openInEditor.accept(n.file)));
			}
			menu.add(item("crypter.outputs_show", () -> GuiUtilsExtended.openInFileSystem(n.folder ? n.file : n.file.getParentFile())));
			if (plain) {
				// for a file the workspace is the folder that contains it
				menu.add(item("crypter.outputs_workspace", () -> openAsWorkspace.accept(n.folder ? n.file : n.file.getParentFile())));
			}
			menu.add(item("crypter.outputs_copy_path", () -> Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(n.file.getAbsolutePath()), null)));
			menu.addSeparator();
			menu.add(item("crypter.outputs_delete", () -> delete(n.file)));
			menu.addSeparator();
		}
		menu.add(item("crypter.outputs_refresh", this::refresh));
		return menu;
	}

	/** True for a single encrypted file that a password alone opens (no folder archive, key image or public keys) */
	static boolean opensDecrypted(File file) {
		String name = file.getName().toLowerCase(java.util.Locale.ROOT);
		if (!name.endsWith(".scpt") || name.endsWith(".dir.scpt")) {
			return false;
		}
		CryptoProfile profile = FileCrypter.inspect(file);
		return profile != null && profile.kdf.passwordBased() && !profile.needsKeyImage();
	}

	private static JMenuItem item(String id, Runnable action) {
		JMenuItem item = new JMenuItem(I18n.t(id));
		item.setName(id);
		item.addActionListener(e -> action.run());
		return item;
	}

	private void open(File file) {
		// what the system would run instead of show is only located in its folder
		if (file.getName().toLowerCase(java.util.Locale.ROOT).matches(".*\\.(exe|com|bat|cmd|msi|scr|pif|ps1|vbs|vbe|js|jse|wsf|wsh|hta|jar|lnk|reg|cpl|url)")) {
			GuiUtilsExtended.openInFileSystem(file.getParentFile());
			return;
		}
		try {
			Desktop.getDesktop().open(file);
		} catch (IOException | RuntimeException e) {
			logger.warn("Cannot open " + file, e);
			warn.accept(I18n.fmt("crypter.outputs_open_failed", file.getName()));
		}
	}

	void delete(File file) {
		String question = I18n.fmt(Files.isDirectory(file.toPath(), LinkOption.NOFOLLOW_LINKS) ? "crypter.outputs_delete_folder" : "crypter.outputs_delete_file", file.getAbsolutePath());
		if (!confirm.test(question, I18n.t("crypter.outputs_delete_title"))) {
			return;
		}
		Thread worker = new Thread(() -> {
			final boolean done = deleteTree(file.toPath());
			SwingUtilities.invokeLater(() -> {
				refresh();
				if (!done) {
					warn.accept(I18n.fmt("crypter.outputs_delete_failed", file.getAbsolutePath()));
				}
			});
		}, "crypter-output-delete");
		worker.start();
	}

	/** Deletes a file or a folder with its content, without ever following links or junctions */
	static boolean deleteTree(Path path) {
		try {
			Files.walkFileTree(path, new SimpleFileVisitor<Path>() {
				@Override
				public FileVisitResult visitFile(Path f, BasicFileAttributes attrs) throws IOException {
					Files.delete(f);
					return FileVisitResult.CONTINUE;
				}

				@Override
				public FileVisitResult postVisitDirectory(Path dir, IOException e) throws IOException {
					if (e != null) {
						throw e;
					}
					Files.delete(dir);
					return FileVisitResult.CONTINUE;
				}
			});
			return true;
		} catch (IOException e) {
			logger.warn("Cannot delete " + path, e);
			return false;
		}
	}
}
