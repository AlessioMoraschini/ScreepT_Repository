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
package screept.gui.panels.quicknotes;

import gui.commons.guistyle.scale.UiScaleManager;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTree;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import javax.swing.tree.TreeSelectionModel;

import various.common.light.i18n.I18n;

/** List that drops down from the name of the workspace: favourites and last used on top, then all of them as a tree of folders */
final class WorkspacePicker extends JPopupMenu {

	private static final long serialVersionUID = 1L;
	private static final int MAX_HEIGHT = 380;

	private final transient QuickNotesWorkspaces workspaces;
	final JTree tree;

	/**
	 * @param pick called with the workspace chosen
	 * @param menu right click on a workspace: its id and the place of the mouse in the tree
	 */
	WorkspacePicker(QuickNotesWorkspaces workspaces, int width, Consumer<String> pick, BiConsumer<String, MouseEvent> menu) {
		this.workspaces = workspaces;
		setLayout(new BorderLayout());
		JPanel top = new JPanel();
		top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
		top.setOpaque(false);
		addShortcuts(top, "app.qn_favourites", workspaces.favourites(), pick);
		addShortcuts(top, "app.qn_recent", workspaces.recent(), pick);
		if (top.getComponentCount() > 0) {
			top.setBorder(BorderFactory.createEmptyBorder(0, 0, 4, 0));
			add(top, BorderLayout.NORTH);
		}

		DefaultMutableTreeNode root = new DefaultMutableTreeNode();
		TreePath current = fill(root, null);
		tree = I18n.userContent(new JTree(new DefaultTreeModel(root)));
		tree.setRootVisible(false);
		tree.setShowsRootHandles(true);
		tree.setToggleClickCount(0);
		tree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
		tree.setCellRenderer(new Renderer());
		tree.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
		for (int row = 0; row < tree.getRowCount(); row++) {
			tree.expandRow(row);
		}
		tree.setSelectionPath(current);
		tree.addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				popup(e);
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				popup(e);
			}

			@Override
			public void mouseClicked(MouseEvent e) {
				String id = SwingUtilities.isLeftMouseButton(e) ? idOf(tree.getPathForLocation(e.getX(), e.getY())) : null;
				if (id != null) {
					choose(id, pick);
				}
			}

			private void popup(MouseEvent e) {
				String id = e.isPopupTrigger() ? idOf(tree.getPathForLocation(e.getX(), e.getY())) : null;
				if (id != null) {
					tree.setSelectionPath(tree.getPathForLocation(e.getX(), e.getY()));
					menu.accept(id, e);
				}
			}
		});
		tree.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "qn-pick");
		tree.getActionMap().put("qn-pick", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				String id = idOf(tree.getSelectionPath());
				if (id != null) {
					choose(id, pick);
				}
			}
		});
		JScrollPane scroll = new JScrollPane(tree);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.getVerticalScrollBar().setUnitIncrement(16);
		Dimension size = tree.getPreferredSize();
		scroll.setPreferredSize(new Dimension(Math.max(width - 8, 200), Math.min(size.height + 6, MAX_HEIGHT)));
		add(scroll, BorderLayout.CENTER);
	}

	private void choose(String id, Consumer<String> pick) {
		setVisible(false);
		pick.accept(id);
	}

	private void addShortcuts(JPanel top, String title, List<String> ids, Consumer<String> pick) {
		if (ids.isEmpty()) {
			return;
		}
		JLabel label = new JLabel(I18n.t(title));
		label.setFont(UiScaleManager.derived(label.getFont()).deriveFont(Font.BOLD, label.getFont().getSize2D() - 1f));
		label.setForeground(UIManager.getColor("Label.disabledForeground"));
		label.setBorder(BorderFactory.createEmptyBorder(4, 8, 2, 8));
		top.add(label);
		for (String id : ids) {
			JMenuItem item = new JMenuItem();
			item.putClientProperty("html.disable", Boolean.TRUE); // the names can come from other people
			item.setText(workspaces.path(id));
			item.setAlignmentX(LEFT_ALIGNMENT);
			item.addActionListener(e -> pick.accept(id));
			top.add(item);
		}
	}

	/** @return the place of the current workspace, if it is below the node */
	private TreePath fill(DefaultMutableTreeNode node, String id) {
		TreePath current = id != null && id.equals(workspaces.currentId()) ? new TreePath(node.getPath()) : null;
		for (String child : workspaces.children(id)) {
			DefaultMutableTreeNode below = new DefaultMutableTreeNode(child);
			node.add(below);
			TreePath found = fill(below, child);
			current = found == null ? current : found;
		}
		return current;
	}

	private static String idOf(TreePath path) {
		return path == null ? null : (String) ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
	}

	/** Name of a workspace, with what there is to know about it */
	static String label(QuickNotesWorkspaces workspaces, String id) {
		return (workspaces.isFavourite(id) ? "\u2605 " : "") + workspaces.name(id)
				+ (!workspaces.isLink(id) ? "" : " \u00B7 " + I18n.t(workspaces.isReachable(id) ? "app.qn_shared" : "app.qn_shared_away"));
	}

	private final class Renderer extends DefaultTreeCellRenderer {
		private static final long serialVersionUID = 1L;

		@Override
		public Component getTreeCellRendererComponent(JTree t, Object value, boolean selected, boolean expanded, boolean leaf, int row, boolean focus) {
			putClientProperty("html.disable", Boolean.TRUE);
			super.getTreeCellRendererComponent(t, "", selected, expanded, leaf, row, focus);
			String id = (String) ((DefaultMutableTreeNode) value).getUserObject();
			if (id != null && workspaces.name(id) != null) {
				setText(label(workspaces, id));
				Icon folder = UIManager.getIcon("FileView.directoryIcon");
				Icon file = UIManager.getIcon("FileView.fileIcon");
				setIcon(leaf ? file : folder);
			}
			return this;
		}
	}
}
