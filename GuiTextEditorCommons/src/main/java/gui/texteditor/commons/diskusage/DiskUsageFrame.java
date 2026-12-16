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

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.PointerInfo;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.dnd.DnDConstants;
import java.awt.dnd.DropTarget;
import java.awt.dnd.DropTargetAdapter;
import java.awt.dnd.DropTargetDragEvent;
import java.awt.dnd.DropTargetDropEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.prefs.Preferences;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.JTree;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.ToolTipManager;
import javax.swing.TransferHandler;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeWillExpandListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;

import org.apache.log4j.Logger;

import gui.commons.dialogutils.NativeFileChooser;
import gui.commons.frameutils.frame.arch.ToolStyle;
import gui.commons.imagestudio.DialogFit;
import net.miginfocom.swing.MigLayout;
import various.common.light.gui.GuiUtils;
import various.common.light.i18n.I18n;

/**
 * "Disk usage": the heaviest files of the chosen folders, filled while the scan runs, with a chart by type of file.
 * Folders are added with the button or dropped from the system; removed with Del or dragging them out of the tree.
 * The tree shows every sub folder with its size, the heaviest first, growing live; selecting one lists only its files.
 * With "Folder sizes only" the window is just that tree: no file is remembered.
 */
public final class DiskUsageFrame extends JFrame {

	private static final long serialVersionUID = 1L;
	private static final Logger logger = Logger.getLogger(DiskUsageFrame.class);
	private static final DataFlavor ROOTS_FLAVOR = new DataFlavor(DataFlavor.javaJVMLocalObjectMimeType + ";class=java.util.ArrayList", "roots");

	private static DiskUsageFrame instance;

	private final transient DiskScan scan = new DiskScan();
	private final FilesModel model = new FilesModel();
	private final JTable table = new JTable(model);
	private final DefaultMutableTreeNode treeRoot = new DefaultMutableTreeNode(I18n.t("diskusage.folders"));
	private final DefaultTreeModel treeModel = new DefaultTreeModel(treeRoot);
	private final JTree tree;
	private final JTextField search = new JTextField(18);
	private final JComboBox<DiskScanMode> mode = new JComboBox<DiskScanMode>(DiskScanMode.values());
	/** Child of a folder not opened yet: the tree shows the arrow without asking for the children */
	private static final String LOADING = "...";
	private final CategoryPie pie = new CategoryPie();
	private final JProgressBar progress = new JProgressBar();
	private final JLabel status = new JLabel(" ");
	/** After the counts and the delete: folder being read, unreadable ones, how the drive was read */
	private final JLabel statusDetail = ToolStyle.mutedLabel(" ");
	private final JLabel info = ToolStyle.mutedLabel(I18n.t("diskusage.start_hint"));
	/** Says whether the full Ultra (MFT, administrator rights) is available here */
	private final JLabel ultraInfo = ToolStyle.mutedLabel(" ");
	private final SpeedTile nowSpeed = new SpeedTile(I18n.t("diskusage.speed_now"));
	private final SpeedTile lastSpeed = new SpeedTile(I18n.t("diskusage.speed_last"));
	private final SpeedTile averageSpeed = new SpeedTile(I18n.t("diskusage.speed_avg"));
	private final SpeedTile topSpeed = new SpeedTile(I18n.t("diskusage.speed_top"));
	private final transient ScanStats stats = new ScanStats();
	private final JToggleButton filesUnit = unitButton(I18n.t("diskusage.unit_files"));
	private final JToggleButton bytesUnit = unitButton(I18n.t("diskusage.unit_bytes"));
	private final JButton rescan = new JButton(I18n.t("diskusage.scan_again"));
	private final JButton stop = new JButton(I18n.t("diskusage.stop"));
	private final JButton delete = ToolStyle.accent(new JButton(I18n.t("diskusage.delete_selected")), ToolStyle.RED);
	private final Timer timer = new Timer(600, e -> refresh(false));
	/** Used and free space of every disk, always on top */
	private final DriveSpaceBar drives = new DriveSpaceBar();
	/** When the running scan was first seen running (0 when idle): the time shown next to the progress */
	private long scanStartedMs;
	private long shownVersion = -1;
	private boolean deleting, stoppedByUser;
	/** True while the open nodes are rebuilt: the selection put back is not a choice of the user */
	private boolean syncing;
	private static final String FOLDERS_ONLY = "foldersOnly";
	private final JCheckBox foldersOnly = new JCheckBox(I18n.t("diskusage.folders_only"));
	// the parts that the two views move or hide
	private JPanel body, filter, foldersPanel;
	private JSplitPane main, left;
	private JLabel openHint;

	/** Shows the window (one at a time). */
	public static DiskUsageFrame open(Window owner) {
		if (instance == null || !instance.isDisplayable()) {
			instance = new DiskUsageFrame();
			DialogFit.apply(instance, owner, 1150, 760);
		}
		instance.setVisible(true);
		DialogFit.bringToFront(instance);
		return instance;
	}

	DiskUsageFrame() {
		super(I18n.t("diskusage.title"));
		setDefaultCloseOperation(DISPOSE_ON_CLOSE);
		setContentPane(new FitPanel());

		tree = new JTree(treeModel) {
			private static final long serialVersionUID = 1L;

			@Override
			public String getToolTipText(MouseEvent e) {
				TreePath path = getPathForLocation(e.getX(), e.getY());
				DiskScan.Folder folder = folderOf(path);
				if (folder == null) {
					return null;
				}
				String where = rootOf(path) != null ? rootOf(path).dir.toString() : folder.path().toString();
				return folder.parent == null || folder.parent.bytes() <= 0 ? where
						: where + "  -  " + I18n.fmt("diskusage.share_tip", share(folder), parentName(folder));
			}
		};

		JButton add = new JButton(I18n.t("diskusage.add_folders"));
		add.addActionListener(e -> chooseFolders());
		rescan.addActionListener(e -> {
			stoppedByUser = false;
			stats.finished(0, 0, true); // a scan restarted from zero is a new measure
			stats.started(0, 0);
			scan.rescan();
			rebuildTree();
			startRefreshing();
		});
		stop.addActionListener(e -> {
			stoppedByUser = true;
			scan.stop();
			refresh(true);
		});
		delete.addActionListener(e -> deleteSelected());
		mode.setSelectedItem(scan.mode());
		mode.setToolTipText(I18n.t("diskusage.mode_tip"));
		mode.addActionListener(e -> {
			DiskScanMode chosen = (DiskScanMode) mode.getSelectedItem();
			DiskScanMode.select(chosen);
			scan.setMode(chosen);
		});

		// left: what to scan and how, then what to look for; right: the scan card; under both: what is happening
		JPanel controls = new JPanel(new MigLayout("insets 0, gapx 8", "[][][]24[][]16[]"));
		controls.add(add);
		controls.add(rescan);
		controls.add(stop);
		JLabel speed = new JLabel(I18n.t("log.mode"));
		speed.setToolTipText(mode.getToolTipText());
		controls.add(speed);
		controls.add(mode);
		foldersOnly.setToolTipText(I18n.t("diskusage.folders_only_tip"));
		foldersOnly.setSelected(preferences().getBoolean(FOLDERS_ONLY, false));
		scan.setFoldersOnly(foldersOnly.isSelected());
		foldersOnly.addActionListener(e -> {
			preferences().putBoolean(FOLDERS_ONLY, foldersOnly.isSelected());
			scan.setFoldersOnly(foldersOnly.isSelected());
			applyView();
		});
		controls.add(foldersOnly);
		filter = new JPanel(new MigLayout("insets 0, gapx 8", "[][grow,fill]"));
		filter.add(new JLabel(I18n.t("diskusage.search")));
		filter.add(search, "wmin 80");
		JPanel commands = new JPanel(new MigLayout("insets 0, wrap 1, gapy 8", "[grow,fill]"));
		commands.add(ToolStyle.header(I18n.t("diskusage.title"), I18n.t("diskusage.description")));
		commands.add(controls, "gaptop 4");
		commands.add(filter);
		commands.add(ultraInfo, "wmin 0");
		showUltraLevel();

		// two halves of the same width, centered on each other; under them the counts with the delete of the listed files
		JPanel top = new JPanel(new MigLayout("insets 12 12 10 12, gapx 24, gapy 10", "[grow,fill,sg half][grow,fill,sg half]", "[center][]"));
		top.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, separatorColor()));
		top.add(commands, "wmin 0");
		top.add(speedCard(), "wmin 0, wrap");
		delete.setToolTipText(I18n.t("diskusage.delete_tip"));
		top.add(status, "span, split 4");
		top.add(delete, "gapleft 12");
		top.add(statusDetail, "gapleft 16, growx, wmin 0");
		top.add(info, "wmin 0, wmax 55%");

		setupTable();
		setupTree();

		foldersPanel = new JPanel(new BorderLayout(0, 4));
		JPanel hints = new JPanel(new java.awt.GridLayout(0, 1));
		openHint = ToolStyle.mutedLabel(I18n.t("diskusage.folders_open_hint"));
		hints.add(openHint);
		hints.add(ToolStyle.mutedLabel(I18n.t("diskusage.folders_hint")));
		foldersPanel.add(hints, BorderLayout.NORTH);
		foldersPanel.add(new JScrollPane(tree), BorderLayout.CENTER);
		// small preferred heights: the lists take what the window gives them and scroll inside it
		table.setPreferredScrollableViewportSize(new Dimension(700, 220));
		tree.setVisibleRowCount(8);
		left = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(table), foldersPanel);
		left.setResizeWeight(0.55);
		main = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, new JScrollPane(pie));
		main.setResizeWeight(1.0);
		main.setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));

		body = (JPanel) getContentPane(); // kept: DialogFit puts it inside a scroll pane
		JPanel north = new JPanel(new BorderLayout());
		north.add(drives, BorderLayout.NORTH);
		north.add(top, BorderLayout.CENTER);
		body.add(north, BorderLayout.NORTH);
		body.add(main, BorderLayout.CENTER);
		// the tree has its own handler (it also removes the folders dragged out of it)
		acceptDroppedFolders(getContentPane(), table);

		search.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				refresh(true);
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				refresh(true);
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				refresh(true);
			}
		});
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosed(WindowEvent e) {
				timer.stop();
				scan.stop();
				scan.stopWatching();
				drives.stop();
			}
		});
		applyView();
		drives.start();
		// files and folders created or deleted meanwhile: tree, sizes and list follow without scanning again
		scan.startWatching(rootsReplaced -> SwingUtilities.invokeLater(() -> {
			if (rootsReplaced) {
				rebuildTree();
			}
			timer.start();
			refresh(false);
		}));
	}

	private static Preferences preferences() {
		return Preferences.userRoot().node(System.getProperty("screept.diskusage.statsNode", "screept/diskusage"));
	}

	/** The files with their chart, or the folder tree alone */
	private void applyView() {
		boolean only = foldersOnly.isSelected();
		if (only && foldersPanel.getParent() != body) {
			left.remove(foldersPanel);
			body.remove(main);
			foldersPanel.setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));
			body.add(foldersPanel, BorderLayout.CENTER);
		} else if (!only && foldersPanel.getParent() != left) {
			body.remove(foldersPanel);
			foldersPanel.setBorder(null);
			left.setBottomComponent(foldersPanel);
			body.add(main, BorderLayout.CENTER);
		}
		filter.setVisible(!only);
		delete.setVisible(!only);
		openHint.setText(I18n.t(only ? "diskusage.folders_only_hint" : "diskusage.folders_open_hint"));
		table.clearSelection();
		info.setText(!only && scan.roots().stream().anyMatch(r -> !r.keepsFiles()) ? I18n.t("diskusage.files_not_collected")
				: scan.roots().isEmpty() ? I18n.t("diskusage.start_hint") : " ");
		body.revalidate();
		body.repaint();
		refresh(true);
	}

	/** Opens the tree down to a folder already scanned and selects it */
	private void reveal(Path dir) {
		DiskScan.Folder target = scan.find(dir);
		if (target == null) {
			return;
		}
		List<DiskScan.Folder> chain = new ArrayList<DiskScan.Folder>();
		for (DiskScan.Folder f = target; f.parent != null; f = f.parent) {
			chain.add(0, f);
		}
		TreePath path = null;
		for (int i = 0; i < treeRoot.getChildCount(); i++) {
			DefaultMutableTreeNode node = (DefaultMutableTreeNode) treeRoot.getChildAt(i);
			if (rootOf(new TreePath(node.getPath())) == target.root) {
				path = new TreePath(node.getPath());
			}
		}
		for (DiskScan.Folder folder : chain) {
			if (path == null) {
				return;
			}
			DefaultMutableTreeNode node = (DefaultMutableTreeNode) path.getLastPathComponent();
			syncChildren(node);
			tree.expandPath(path);
			TreePath next = null;
			for (int i = 0; i < node.getChildCount(); i++) {
				DefaultMutableTreeNode child = (DefaultMutableTreeNode) node.getChildAt(i);
				if (child.getUserObject() == folder) {
					next = path.pathByAddingChild(child);
				}
			}
			path = next;
		}
		if (path != null) {
			tree.setSelectionPath(path);
			tree.scrollPathToVisible(path);
		}
	}

	private void showUltraLevel() {
		switch (DiskScan.ultraLevel()) {
		case DiskScan.ULTRA_FULL:
			ultraInfo.setText(I18n.t("diskusage.ultra_ready"));
			ultraInfo.setForeground(ToolStyle.GREEN);
			break;
		case DiskScan.ULTRA_NEEDS_ADMIN:
			ultraInfo.setText(I18n.t("diskusage.ultra_needs_admin"));
			ultraInfo.setForeground(ToolStyle.ORANGE);
			break;
		default:
			ultraInfo.setText(I18n.t("diskusage.ultra_not_available"));
			ultraInfo.setForeground(ToolStyle.muted());
		}
		ultraInfo.setToolTipText(ultraInfo.getText());
	}

	// ---------------------------------------------------------------- table

	private void setupTable() {
		table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
		table.setFillsViewportHeight(true);
		table.getTableHeader().setReorderingAllowed(false);
		int[] widths = { 210, 80, 95, 145, 145, 260 };
		for (int i = 0; i < widths.length; i++) {
			table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
		}
		DefaultTableCellRenderer right = new DefaultTableCellRenderer();
		right.setHorizontalAlignment(SwingConstants.RIGHT);
		table.getColumnModel().getColumn(1).setCellRenderer(right);
		updateHeaders();

		table.getTableHeader().addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				int column = table.columnAtPoint(e.getPoint());
				if (column >= 0) {
					model.sortBy(column);
					updateHeaders();
					refresh(true);
				}
			}
		});
		table.addMouseListener(new MouseAdapter() {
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
				int row = table.rowAtPoint(e.getPoint());
				if (row < 0) {
					return;
				}
				if (!table.isRowSelected(row)) {
					table.setRowSelectionInterval(row, row);
				}
				fileMenu(model.rows.get(row)).show(table, e.getX(), e.getY());
			}
		});
		table.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "delete-files");
		table.getActionMap().put("delete-files", action(this::deleteSelected));
		table.getSelectionModel().addListSelectionListener(e -> delete.setEnabled(!deleting && table.getSelectedRowCount() > 0));
	}

	private JPopupMenu fileMenu(DiskScan.Entry entry) {
		JPopupMenu menu = new JPopupMenu();
		JMenuItem explorer = new JMenuItem(I18n.t("diskusage.show_in_file_manager"));
		explorer.addActionListener(e -> GuiUtils.openInFileSystem(entry.path.toFile()));
		JMenuItem shell = new JMenuItem(I18n.t("diskusage.open_shell"));
		shell.addActionListener(e -> openShell(entry.path.getParent().toFile()));
		JMenuItem remove = new JMenuItem(I18n.t("diskusage.delete_selected"));
		remove.addActionListener(e -> deleteSelected());
		menu.add(explorer);
		menu.add(shell);
		menu.addSeparator();
		menu.add(remove);
		return menu;
	}

	private void openShell(File folder) {
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		String[][] commands = os.contains("win") ? new String[][] { { "cmd.exe", "/c", "start", "cmd.exe" } }
				: os.contains("mac") ? new String[][] { { "open", "-a", "Terminal", folder.getAbsolutePath() } }
						: new String[][] { { "x-terminal-emulator" }, { "gnome-terminal" }, { "konsole" }, { "xterm" } };
		for (String[] command : commands) {
			try {
				new ProcessBuilder(command).directory(folder).start();
				return;
			} catch (IOException e) {
				logger.warn("Cannot start " + command[0] + ": " + e.getMessage());
			}
		}
		info.setText(I18n.t("diskusage.no_shell"));
	}

	private void updateHeaders() {
		for (int i = 0; i < model.getColumnCount(); i++) {
			table.getColumnModel().getColumn(i).setHeaderValue(model.getColumnName(i));
		}
		table.getTableHeader().repaint();
	}

	// ---------------------------------------------------------------- delete

	private List<DiskScan.Entry> selectedFiles() {
		List<DiskScan.Entry> files = new ArrayList<DiskScan.Entry>();
		for (int row : table.getSelectedRows()) {
			files.add(model.rows.get(row));
		}
		return files;
	}

	private void deleteSelected() {
		final List<DiskScan.Entry> files = selectedFiles();
		if (files.isEmpty() || deleting) {
			return;
		}
		long bytes = 0;
		StringBuilder names = new StringBuilder();
		for (int i = 0; i < files.size(); i++) {
			bytes += files.get(i).size;
			if (i < 8) {
				names.append('\n').append(files.get(i).path);
			}
		}
		if (files.size() > 8) {
			names.append("\n...");
		}
		Object[] options = { I18n.t("diskusage.cancel"), I18n.t("diskusage.delete_forever") };
		int choice = JOptionPane.showOptionDialog(this,
				I18n.fmt("diskusage.delete_question", files.size(), ToolStyle.size(bytes)) + "\n" + names,
				I18n.t("diskusage.delete_selected"), JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, options, options[0]);
		if (choice != 1) {
			return; // cancelled by user
		}
		deleting = true;
		delete.setEnabled(false);
		info.setText(I18n.t("diskusage.deleting"));
		new SwingWorker<List<String>, Void>() {
			@Override
			protected List<String> doInBackground() {
				return scan.delete(files);
			}

			@Override
			protected void done() {
				deleting = false;
				table.clearSelection();
				refresh(true);
				try {
					List<String> failures = get();
					info.setText(I18n.fmt("diskusage.deleted", files.size() - failures.size()));
					if (!failures.isEmpty()) {
						JOptionPane.showMessageDialog(DiskUsageFrame.this,
								I18n.fmt("diskusage.not_deleted", failures.size()) + "\n"
										+ String.join("\n", failures.subList(0, Math.min(10, failures.size()))),
								I18n.t("diskusage.delete_selected"), JOptionPane.ERROR_MESSAGE);
					}
				} catch (Exception e) {
					logger.error("Delete failed", e);
				}
			}
		}.execute();
	}

	// ---------------------------------------------------------------- folders

	private void setupTree() {
		ToolTipManager.sharedInstance().registerComponent(tree);
		tree.setCellRenderer(new DefaultTreeCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getTreeCellRendererComponent(JTree t, Object value, boolean selected, boolean expanded, boolean leaf, int row,
					boolean focus) {
				super.getTreeCellRendererComponent(t, value, selected, expanded, leaf, row, focus);
				Object o = ((DefaultMutableTreeNode) value).getUserObject();
				if (o instanceof DiskScan.Root) {
					DiskScan.Root root = (DiskScan.Root) o;
					Path name = root.dir.getFileName();
					setText((name == null ? root.dir : name) + "   " + details(root.folder));
					setIcon(expanded ? getDefaultOpenIcon() : getDefaultClosedIcon());
				} else if (o instanceof DiskScan.Folder) {
					DiskScan.Folder folder = (DiskScan.Folder) o;
					setText(folder.name + "   " + details(folder));
					setIcon(expanded ? getDefaultOpenIcon() : getDefaultClosedIcon());
				}
				return this;
			}
		});
		tree.addTreeWillExpandListener(new TreeWillExpandListener() {
			@Override
			public void treeWillExpand(TreeExpansionEvent e) {
				syncChildren((DefaultMutableTreeNode) e.getPath().getLastPathComponent());
			}

			@Override
			public void treeWillCollapse(TreeExpansionEvent e) {
				// the children stay: they are refreshed when opened again
			}
		});
		tree.addTreeSelectionListener(e -> {
			if (!syncing) {
				refresh(true);
			}
		});
		tree.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "remove-roots");
		tree.getActionMap().put("remove-roots", action(() -> removeRoots(selectedRoots())));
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
				TreePath path = tree.getPathForLocation(e.getX(), e.getY());
				DiskScan.Folder folder = folderOf(path);
				if (e.isPopupTrigger() && folder != null) {
					if (!tree.isPathSelected(path)) {
						tree.setSelectionPath(path);
					}
					folderMenu(folder, rootOf(path) != null).show(tree, e.getX(), e.getY());
				}
			}
		});
		tree.setDragEnabled(true);
		tree.setTransferHandler(new FolderTransfer());
	}

	/** Percentage of the folder that contains it (what the folder weighs in its parent) */
	private static String share(DiskScan.Folder folder) {
		long parent = folder.parent.bytes();
		long tenths = parent <= 0 ? 0 : folder.bytes() * 1000 / parent;
		return tenths < 10 && folder.bytes() > 0 ? "<1" : String.valueOf(tenths / 10);
	}

	private static String parentName(DiskScan.Folder folder) {
		DiskScan.Folder parent = folder.parent;
		if (parent.parent == null && parent.root != null && parent.root.folder == parent) {
			Path name = parent.root.dir.getFileName();
			return (name == null ? parent.root.dir : name).toString();
		}
		return parent.name;
	}

	/** Size, share of the parent, files in the folders only view; "…" while something inside is still to be counted */
	private String details(DiskScan.Folder folder) {
		StringBuilder text = new StringBuilder(ToolStyle.size(folder.bytes()));
		long parent = folder.parent == null ? 0 : folder.parent.bytes();
		if (parent > 0) {
			text.append("   ").append(I18n.fmt("diskusage.share_of", share(folder), parentName(folder)));
		}
		if (foldersOnly.isSelected()) {
			text.append("   ").append(I18n.fmt("diskusage.folder_files", String.format("%,d", folder.files())));
		}
		if (!folder.isComplete()) {
			text.append("   …");
		}
		return text.toString();
	}

	private JPopupMenu folderMenu(DiskScan.Folder folder, boolean isRoot) {
		JPopupMenu menu = new JPopupMenu();
		JMenuItem explorer = new JMenuItem(I18n.t("diskusage.show_in_file_manager"));
		explorer.addActionListener(e -> GuiUtils.openInFileSystem(folder.path().toFile()));
		JMenuItem shell = new JMenuItem(I18n.t("diskusage.open_shell"));
		shell.addActionListener(e -> openShell(folder.path().toFile()));
		menu.add(explorer);
		menu.add(shell);
		if (isRoot) {
			JMenuItem remove = new JMenuItem(I18n.t("diskusage.remove_folder"));
			remove.addActionListener(e -> removeRoots(selectedRoots()));
			menu.addSeparator();
			menu.add(remove);
		}
		return menu;
	}

	/**
	 * Brings the children of an open node up to date: rebuilt only if the order changed (the open ones are opened again),
	 * otherwise just repainted with the new sizes.
	 */
	private void syncChildren(DefaultMutableTreeNode node) {
		DiskScan.Folder folder = folderOf(new TreePath(node.getPath()));
		if (folder == null) {
			return;
		}
		List<DiskScan.Folder> wanted = folder.children();
		if (wanted.isEmpty() && scan.isRunning() && node.getChildCount() == 1
				&& ((DefaultMutableTreeNode) node.getChildAt(0)).getUserObject() == LOADING) {
			return; // not listed yet: the arrow stays open on "..."
		}
		boolean same = wanted.size() == node.getChildCount();
		for (int i = 0; same && i < wanted.size(); i++) {
			same = ((DefaultMutableTreeNode) node.getChildAt(i)).getUserObject() == wanted.get(i);
		}
		if (same) {
			for (int i = 0; i < node.getChildCount(); i++) {
				DefaultMutableTreeNode child = (DefaultMutableTreeNode) node.getChildAt(i);
				if (child.getChildCount() == 0 && wanted.get(i).hasChildren()) {
					child.add(new DefaultMutableTreeNode(LOADING));
					treeModel.nodeStructureChanged(child);
				} else {
					treeModel.nodeChanged(child);
				}
			}
			return;
		}
		Set<Object> open = new HashSet<Object>();
		Set<Object> chosen = new HashSet<Object>();
		Enumeration<TreePath> expanded = tree.getExpandedDescendants(new TreePath(node.getPath()));
		while (expanded != null && expanded.hasMoreElements()) {
			open.add(((DefaultMutableTreeNode) expanded.nextElement().getLastPathComponent()).getUserObject());
		}
		TreePath[] selected = tree.getSelectionPaths();
		for (TreePath p : selected == null ? new TreePath[0] : selected) {
			chosen.add(((DefaultMutableTreeNode) p.getLastPathComponent()).getUserObject());
		}
		node.removeAllChildren();
		for (DiskScan.Folder f : wanted) {
			DefaultMutableTreeNode child = new DefaultMutableTreeNode(f);
			if (f.hasChildren()) {
				child.add(new DefaultMutableTreeNode(LOADING));
			}
			node.add(child);
		}
		treeModel.nodeStructureChanged(node);
		reopen(node, open, chosen);
	}

	private void reopen(DefaultMutableTreeNode node, Set<Object> open, Set<Object> chosen) {
		if (open.contains(node.getUserObject())) {
			tree.expandPath(new TreePath(node.getPath()));
		}
		if (chosen.contains(node.getUserObject())) {
			tree.addSelectionPath(new TreePath(node.getPath()));
		}
		for (int i = 0; i < node.getChildCount(); i++) {
			reopen((DefaultMutableTreeNode) node.getChildAt(i), open, chosen);
		}
	}

	/** The open nodes, deepest last: each one is synced after its parent. */
	private void syncOpenNodes() {
		List<DefaultMutableTreeNode> open = new ArrayList<DefaultMutableTreeNode>();
		Enumeration<TreePath> expanded = tree.getExpandedDescendants(new TreePath(treeRoot));
		while (expanded != null && expanded.hasMoreElements()) {
			open.add((DefaultMutableTreeNode) expanded.nextElement().getLastPathComponent());
		}
		open.sort(Comparator.comparingInt(DefaultMutableTreeNode::getLevel));
		syncing = true;
		try {
			for (DefaultMutableTreeNode node : open) {
				if (node.getParent() != null || node == treeRoot) {
					syncChildren(node);
				}
			}
		} finally {
			syncing = false;
		}
		for (int i = 0; i < treeRoot.getChildCount(); i++) {
			treeModel.nodeChanged(treeRoot.getChildAt(i)); // the size in the label changes width
		}
	}

	/** Drag out of the tree removes the folder; folders dropped from the system are added. */
	private final class FolderTransfer extends TransferHandler {
		private static final long serialVersionUID = 1L;

		@Override
		public int getSourceActions(JComponent c) {
			return MOVE;
		}

		@Override
		protected Transferable createTransferable(JComponent c) {
			final ArrayList<DiskScan.Root> dragged = new ArrayList<DiskScan.Root>(selectedRoots());
			if (dragged.isEmpty()) {
				return null;
			}
			// a private flavour only: offering real files would let the system move the folder dragged outside
			return new Transferable() {
				@Override
				public DataFlavor[] getTransferDataFlavors() {
					return new DataFlavor[] { ROOTS_FLAVOR };
				}

				@Override
				public boolean isDataFlavorSupported(DataFlavor flavor) {
					return ROOTS_FLAVOR.equals(flavor);
				}

				@Override
				public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
					if (!isDataFlavorSupported(flavor)) {
						throw new UnsupportedFlavorException(flavor);
					}
					return dragged;
				}
			};
		}

		@Override
		protected void exportDone(JComponent source, Transferable data, int action) {
			PointerInfo pointer = MouseInfo.getPointerInfo();
			if (data == null || pointer == null) {
				return;
			}
			Component viewport = tree.getParent();
			Point p = pointer.getLocation();
			SwingUtilities.convertPointFromScreen(p, viewport);
			if (!viewport.contains(p)) {
				try {
					@SuppressWarnings("unchecked")
					List<DiskScan.Root> dragged = (List<DiskScan.Root>) data.getTransferData(ROOTS_FLAVOR);
					removeRoots(dragged);
				} catch (UnsupportedFlavorException | IOException e) {
					logger.warn("Cannot remove the dragged folder: " + e.getMessage());
				}
			}
		}

		@Override
		public boolean canImport(TransferSupport support) {
			return support.isDataFlavorSupported(DataFlavor.javaFileListFlavor) || support.isDataFlavorSupported(ROOTS_FLAVOR);
		}

		@Override
		public boolean importData(TransferSupport support) {
			if (!support.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
				return support.isDataFlavorSupported(ROOTS_FLAVOR); // dropped back on the tree: nothing to do
			}
			try {
				@SuppressWarnings("unchecked")
				final List<File> files = (List<File>) support.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
				SwingUtilities.invokeLater(() -> addFolders(files));
				return true;
			} catch (UnsupportedFlavorException | IOException e) {
				logger.warn("Cannot read the dropped files: " + e.getMessage());
				return false;
			}
		}
	}

	/** Folders dropped from the system on the components (and on their children without a drop target of their own) are added */
	private void acceptDroppedFolders(Component... targets) {
		DropTargetAdapter drop = new DropTargetAdapter() {
			@Override
			public void dragEnter(DropTargetDragEvent e) {
				if (e.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
					e.acceptDrag(DnDConstants.ACTION_COPY);
				} else {
					e.rejectDrag();
				}
			}

			@Override
			public void drop(DropTargetDropEvent e) {
				if (!e.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
					e.rejectDrop();
					return;
				}
				e.acceptDrop(DnDConstants.ACTION_COPY);
				try {
					@SuppressWarnings("unchecked")
					final List<File> files = (List<File>) e.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
					e.dropComplete(true);
					SwingUtilities.invokeLater(() -> addFolders(files));
				} catch (UnsupportedFlavorException | IOException ex) {
					logger.warn("Cannot read the dropped files: " + ex.getMessage());
					e.dropComplete(false);
				}
			}
		};
		for (Component target : targets) {
			new DropTarget(target, DnDConstants.ACTION_COPY, drop, true);
		}
	}

	private void chooseFolders() {
		NativeFileChooser chooser = new NativeFileChooser();
		chooser.setDialogTitle(I18n.t("diskusage.add_folders"));
		chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		chooser.setMultiSelectionEnabled(true);
		if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
			return; // cancelled by user
		}
		File[] chosen = chooser.getSelectedFiles();
		if (chosen.length == 0 && chooser.getSelectedFile() != null) {
			chosen = new File[] { chooser.getSelectedFile() };
		}
		List<File> folders = new ArrayList<File>();
		Collections.addAll(folders, chosen);
		addFolders(folders);
	}

	/** Adds the folders (files are ignored), telling which ones were already covered. */
	void addFolders(List<File> folders) {
		List<String> messages = new ArrayList<String>();
		Path covered = null;
		for (File f : folders) {
			if (!f.isDirectory()) {
				messages.add(I18n.fmt("diskusage.not_a_folder", f.getName()));
				continue;
			}
			stats.started(scan.fileCount(), scan.totalBytes());
			DiskScan.Added added = scan.addRoot(f.toPath());
			if (added.coveredBy != null) {
				messages.add(I18n.fmt("diskusage.already_covered", f.getAbsolutePath(), added.coveredBy.dir));
				covered = f.toPath();
			} else {
				stoppedByUser = false;
				if (added.reused > 0) {
					messages.add(I18n.fmt("diskusage.reused_folders", added.reused, added.root.dir));
				}
				if (added.replaced > added.reused) {
					messages.add(I18n.fmt("diskusage.replaced_folders", added.replaced - added.reused, added.root.dir));
				}
			}
		}
		info.setText(messages.isEmpty() ? " " : String.join("   ", messages));
		rebuildTree();
		startRefreshing();
		if (covered != null) {
			reveal(covered);
		}
	}

	private void removeRoots(List<DiskScan.Root> roots) {
		if (roots.isEmpty()) {
			return;
		}
		for (DiskScan.Root root : roots) {
			scan.removeRoot(root);
		}
		rebuildTree();
		refresh(true);
	}

	private void rebuildTree() {
		treeRoot.removeAllChildren();
		for (DiskScan.Root root : scan.roots()) {
			DefaultMutableTreeNode node = new DefaultMutableTreeNode(root);
			node.add(new DefaultMutableTreeNode(LOADING));
			treeRoot.add(node);
		}
		treeModel.reload();
		tree.expandRow(0);
		// open at once: the heaviest sub folders climb to the top while the scan runs
		for (int i = 0; i < treeRoot.getChildCount(); i++) {
			tree.expandPath(new TreePath(((DefaultMutableTreeNode) treeRoot.getChildAt(i)).getPath()));
		}
	}

	private static DiskScan.Root rootOf(TreePath path) {
		Object o = path == null ? null : ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
		return o instanceof DiskScan.Root ? (DiskScan.Root) o : null;
	}

	/** The folder of a node: a root counts as its own folder; null for the top node. */
	private static DiskScan.Folder folderOf(TreePath path) {
		Object o = path == null ? null : ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
		return o instanceof DiskScan.Root ? ((DiskScan.Root) o).folder : o instanceof DiskScan.Folder ? (DiskScan.Folder) o : null;
	}

	private List<DiskScan.Root> selectedRoots() {
		List<DiskScan.Root> roots = new ArrayList<DiskScan.Root>();
		TreePath[] paths = tree.getSelectionPaths();
		for (TreePath path : paths == null ? new TreePath[0] : paths) {
			if (rootOf(path) != null) {
				roots.add(rootOf(path));
			}
		}
		return roots;
	}

	// ---------------------------------------------------------------- refresh

	private void startRefreshing() {
		timer.start();
		refresh(true);
	}

	/** Brings the window up to date with the scan; the table is rebuilt only if something changed (or forced). */
	void refresh(boolean force) {
		boolean running = scan.isRunning();
		long version = scan.version();
		boolean only = foldersOnly.isSelected();
		if (!only && (force || version != shownVersion)) {
			shownVersion = version;
			Set<DiskScan.Entry> selected = new HashSet<DiskScan.Entry>(selectedFiles());
			model.show(scan.entries(), search.getText().trim().toLowerCase(Locale.ROOT), folderOf(tree.getSelectionPath()));
			reselect(selected);
		}
		pie.setBytes(scan.bytesByCategory());
		syncOpenNodes();

		status.setText(only ? I18n.fmt("diskusage.status_folders", String.format("%,d", scan.fileCount()), ToolStyle.size(scan.totalBytes()))
				: I18n.fmt("diskusage.status", scan.fileCount(), model.getRowCount()));
		String text = "";
		if (running) {
			Path folder = scan.currentFolder();
			text = folder == null ? "" : folder.toString();
		} else if (scan.unreadable() > 0) {
			text = I18n.fmt("diskusage.unreadable", scan.unreadable());
		}
		if (!running && scan.mftState() == DiskScan.MFT_USED) {
			text += (text.isEmpty() ? "" : "   ") + I18n.t("diskusage.mft_used");
		} else if (!running && scan.mftState() == DiskScan.MFT_FAILED) {
			text += (text.isEmpty() ? "" : "   ") + I18n.t("diskusage.mft_failed");
		}
		statusDetail.setText(text.isEmpty() ? " " : text);
		statusDetail.setToolTipText(text.isEmpty() ? null : text);

		int percent = running ? drivePercent() : -1;
		if (!running) {
			scanStartedMs = 0;
		} else if (scanStartedMs == 0) {
			scanStartedMs = System.currentTimeMillis();
		}
		progress.setIndeterminate(running && percent < 0);
		progress.setValue(running ? Math.max(0, percent) : scan.roots().isEmpty() || stoppedByUser ? 0 : 100);
		String counted = running ? I18n.fmt("diskusage.progress_counted", String.format("%,d", scan.fileCount()), ToolStyle.size(scan.totalBytes()),
				clock(System.currentTimeMillis() - scanStartedMs)) : "";
		progress.setString(running ? (percent < 0 ? I18n.t("diskusage.scanning") : percent + "%") + "  -  " + counted
				: scan.roots().isEmpty() ? "" : I18n.t(stoppedByUser ? "diskusage.stopped" : "diskusage.done"));
		progress.setToolTipText(I18n.t(percent < 0 ? "diskusage.progress_tip_unknown" : "diskusage.progress_tip_drive"));
		stop.setEnabled(running);
		rescan.setEnabled(!scan.roots().isEmpty() && !deleting);
		delete.setEnabled(!deleting && table.getSelectedRowCount() > 0);
		showStats(running);
		if (!running) {
			timer.stop();
		}
	}

	private static String clock(long millis) {
		long seconds = Math.max(0, millis / 1000);
		return seconds >= 3600 ? String.format("%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
				: String.format("%d:%02d", seconds / 60, seconds % 60);
	}

	/** Top right: unit switch, progress and the four speeds */
	private JPanel speedCard() {
		ButtonGroup units = new ButtonGroup();
		units.add(filesUnit);
		units.add(bytesUnit);
		(stats.inBytes() ? bytesUnit : filesUnit).setSelected(true);
		for (JToggleButton unit : new JToggleButton[] { filesUnit, bytesUnit }) {
			unit.addActionListener(e -> {
				stats.setInBytes(bytesUnit.isSelected());
				showStats(scan.isRunning());
			});
		}
		JLabel title = ToolStyle.caption(I18n.t("diskusage.speed_title"));
		title.setToolTipText(I18n.t("diskusage.speed_tip"));

		// the four speeds in a row, as wide as the half of the window allows
		String tile = "[90lp:120lp,grow,fill,sg tile]";
		JPanel card = ToolStyle.card(new MigLayout("insets 10 14 12 14, wrap 4, gapx 16, gapy 8", tile + tile + tile + tile));
		card.setToolTipText(I18n.t("diskusage.speed_tip"));
		card.add(title, "span 4, split 3, growx");
		card.add(filesUnit, "gapleft push");
		card.add(bytesUnit, "gapleft 0");
		progress.setStringPainted(true);
		card.add(progress, "span 4, growx, h 18!");
		card.add(nowSpeed, "wmin 0");
		card.add(lastSpeed, "wmin 0");
		card.add(averageSpeed, "wmin 0");
		card.add(topSpeed, "wmin 0");
		return card;
	}

	private static JToggleButton unitButton(String text) {
		JToggleButton button = new JToggleButton(text);
		button.putClientProperty("JButton.buttonType", "toolBarButton");
		button.setFont(ToolStyle.font(-1f, Font.PLAIN));
		button.setFocusable(false);
		button.setToolTipText(I18n.t("diskusage.unit_tip"));
		button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		return button;
	}

	private static Color separatorColor() {
		Color color = UIManager.getColor("Separator.foreground");
		return color != null ? color : ToolStyle.muted();
	}

	private void showStats(boolean running) {
		boolean inBytes = bytesUnit.isSelected();
		long files = scan.fileCount(), bytes = scan.totalBytes();
		if (running) {
			nowSpeed.show(speed(stats.currentSpeed(files, bytes, inBytes), inBytes), I18n.t("diskusage.speed_now_detail"),
					both(stats.currentSpeed(files, bytes, false), stats.currentSpeed(files, bytes, true)));
		} else {
			stats.finished(files, bytes, stoppedByUser);
			nowSpeed.show(NONE, I18n.t("diskusage.speed_idle"), null);
		}
		String none = I18n.t("diskusage.speed_none");
		long last = stats.lastSpeed(inBytes);
		String amount = inBytes ? ToolStyle.size(stats.lastBytes()) : String.format("%,d", stats.lastFiles());
		lastSpeed.show(speed(last, inBytes), last < 0 ? none : I18n.fmt("diskusage.speed_last_detail", amount, String.format("%.1f", stats.lastMillis() / 1000.0)),
				both(stats.lastSpeed(false), stats.lastSpeed(true)));
		long average = stats.averageSpeed(inBytes);
		averageSpeed.show(speed(average, inBytes), average < 0 ? none : I18n.fmt("diskusage.speed_avg_detail", String.valueOf(stats.scans())),
				both(stats.averageSpeed(false), stats.averageSpeed(true)));
		long top = stats.topSpeed(inBytes);
		topSpeed.show(speed(top, inBytes), top < 0 ? none : I18n.t("diskusage.speed_top_detail"), both(stats.topSpeed(false), stats.topSpeed(true)));
		info.setToolTipText(info.getText());
	}

	private static final String NONE = "—";

	/** 12,345 files/s or 312 MB/s; a dash when not measured */
	private static String speed(long value, boolean inBytes) {
		if (value < 0) {
			return NONE;
		}
		return inBytes ? ToolStyle.size(value) + "/s" : String.format("%,d", value) + " " + I18n.t("diskusage.unit_files");
	}

	/** The same speed in both units, for the tooltip */
	private static String both(long files, long bytes) {
		return files < 0 && bytes < 0 ? null : speed(files, false) + "   ·   " + speed(bytes, true);
	}

	/** One speed of the card: small caption, the number in big with its unit in small, a muted detail */
	private static final class SpeedTile extends JPanel {
		private static final long serialVersionUID = 1L;
		private final JLabel value = new JLabel(NONE);
		private final JLabel unit = ToolStyle.mutedLabel("");
		private final JLabel detail = ToolStyle.mutedLabel(" ");

		SpeedTile(String caption) {
			super(new MigLayout("insets 0, wrap 1, gapy 1", "[grow,fill]"));
			setOpaque(false);
			value.setFont(ToolStyle.font(4f, Font.BOLD));
			unit.setFont(ToolStyle.font(-1f, Font.PLAIN));
			detail.setFont(ToolStyle.font(-1f, Font.PLAIN));
			// not upper case: the component translator matches texts ignoring case and would put the pack text back
			JLabel label = new JLabel(caption);
			label.setFont(ToolStyle.font(-1f, Font.BOLD));
			label.setForeground(ToolStyle.muted());
			add(label);
			add(value, "split 2, growx 0, wmin 0");
			add(unit, "gapleft 4, aligny baseline");
			add(detail, "wmin 0");
		}

		/** {@code speed} as given by {@link DiskUsageFrame#speed}: the unit after the last space goes in small */
		void show(String speed, String text, String tooltip) {
			int space = speed.lastIndexOf(' ');
			value.setText(space < 0 ? speed : speed.substring(0, space));
			unit.setText(space < 0 ? "" : speed.substring(space + 1));
			detail.setText(text);
			setToolTipText(tooltip == null ? text : tooltip + "  (" + text + ")");
		}
	}

	/**
	 * Content that follows the window: {@link DialogFit} puts it in a scroll pane, whose bars show only below the minimum
	 * size; above it the table and the tree get the space and scroll by themselves (wheel included).
	 */
	private static final class FitPanel extends JPanel implements Scrollable {
		private static final long serialVersionUID = 1L;

		FitPanel() {
			super(new BorderLayout());
			setMinimumSize(new Dimension(900, 520));
		}

		@Override
		public Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
			return 16;
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
			return orientation == SwingConstants.VERTICAL ? visible.height : visible.width;
		}

		@Override
		public boolean getScrollableTracksViewportWidth() {
			return getParent() instanceof JViewport && getParent().getWidth() >= getMinimumSize().width;
		}

		@Override
		public boolean getScrollableTracksViewportHeight() {
			return getParent() instanceof JViewport && getParent().getHeight() >= getMinimumSize().height;
		}
	}

	/** Known only when whole drives are scanned: the used space is the goal. -1 otherwise. */
	private int drivePercent() {
		long used = 0, found = 0;
		for (DiskScan.Root root : scan.roots()) {
			if (root.dir.getParent() != null) {
				return -1;
			}
			File drive = root.dir.toFile();
			used += drive.getTotalSpace() - drive.getFreeSpace();
			found += root.bytes();
		}
		return used <= 0 ? -1 : (int) Math.min(99, found * 100 / used);
	}

	private void reselect(Set<DiskScan.Entry> selected) {
		if (selected.isEmpty()) {
			return;
		}
		ListSelectionModel selection = table.getSelectionModel();
		selection.setValueIsAdjusting(true);
		selection.clearSelection();
		for (int row = 0, from = -1; row <= model.rows.size(); row++) {
			boolean wanted = row < model.rows.size() && selected.contains(model.rows.get(row));
			if (wanted && from < 0) {
				from = row;
			} else if (!wanted && from >= 0) {
				selection.addSelectionInterval(from, row - 1);
				from = -1;
			}
		}
		selection.setValueIsAdjusting(false);
	}

	private static javax.swing.Action action(final Runnable run) {
		return new javax.swing.AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(java.awt.event.ActionEvent e) {
				run.run();
			}
		};
	}

	// ---------------------------------------------------------------- model

	private static final class FilesModel extends AbstractTableModel {
		private static final long serialVersionUID = 1L;
		private static final String[] COLUMNS = { "diskusage.name", "diskusage.size", "diskusage.type", "diskusage.modified",
				"diskusage.created", "diskusage.folder" };

		private transient List<DiskScan.Entry> rows = new ArrayList<DiskScan.Entry>();
		private final SimpleDateFormat date = new SimpleDateFormat("yyyy-MM-dd HH:mm");
		private int sortColumn = 1;
		private boolean ascending;

		void sortBy(int column) {
			// sizes and dates start from the biggest and the newest, texts from A
			ascending = column == sortColumn ? !ascending : column != 1 && column != 3 && column != 4;
			sortColumn = column;
		}

		/** The files with the query in the name, inside the folder (all of them with a null folder) */
		void show(List<DiskScan.Entry> all, String query, DiskScan.Folder folder) {
			if (!query.isEmpty() || folder != null) {
				all.removeIf(e -> !e.lowerName.contains(query) || folder != null && !folder.contains(e.folder));
			}
			Comparator<DiskScan.Entry> order = comparator(sortColumn);
			all.sort(ascending ? order : order.reversed());
			rows = all;
			fireTableDataChanged();
		}

		private static Comparator<DiskScan.Entry> comparator(int column) {
			switch (column) {
			case 0:
				return (a, b) -> a.lowerName.compareTo(b.lowerName);
			case 2:
				return (a, b) -> CategoryPie.label(a.category).compareTo(CategoryPie.label(b.category));
			case 3:
				return (a, b) -> Long.compare(a.modified, b.modified);
			case 4:
				return (a, b) -> Long.compare(a.created, b.created);
			case 5:
				return (a, b) -> a.path.compareTo(b.path);
			default:
				return (a, b) -> Long.compare(a.size, b.size);
			}
		}

		@Override
		public int getRowCount() {
			return rows.size();
		}

		@Override
		public int getColumnCount() {
			return COLUMNS.length;
		}

		@Override
		public String getColumnName(int column) {
			return I18n.t(COLUMNS[column]) + (column == sortColumn ? ascending ? "  ▲" : "  ▼" : "");
		}

		@Override
		public Object getValueAt(int row, int column) {
			DiskScan.Entry e = rows.get(row);
			switch (column) {
			case 0:
				return e.name;
			case 1:
				return ToolStyle.size(e.size);
			case 2:
				return CategoryPie.label(e.category);
			case 3:
				return date.format(new Date(e.modified));
			case 4:
				return date.format(new Date(e.created));
			default:
				return String.valueOf(e.path.getParent());
			}
		}
	}
}
