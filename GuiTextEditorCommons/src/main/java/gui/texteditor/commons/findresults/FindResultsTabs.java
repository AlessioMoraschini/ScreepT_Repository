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
package gui.texteditor.commons.findresults;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.regex.Pattern;

import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;

import gui.commons.tabbedpaneutils.CustomTabbedPaneUI_v1;
import gui.commons.tabbedpaneutils.TabHeadPanel_Full;
import gui.commons.tabbedpaneutils.TabUtils;
import gui.commons.tabbedpaneutils.TabbedPaneMouseWheelListener;
import resources.GeneralConfig;
import resources.IconsPathConfigurator;
import various.common.light.i18n.I18n;
import various.common.light.utility.string.StringWorker;

/**
 * The history of the searches shown in the panel: one tab each, with the look of the tabs of the editor. A tab can be
 * renamed, pinned (it stays on the left and only goes when closed after unpinning) or closed. Only the tab on screen holds
 * its results in memory, the others wait in temporary files. Nothing survives the application.
 */
public final class FindResultsTabs extends JPanel {

	private static final long serialVersionUID = 1L;

	/** Not pinned tabs kept: the oldest goes when there is one more */
	static final int MAX_UNPINNED = 20;
	private static final String ENTRY = "findresults.tab";

	/** What a tab knows besides its page */
	private static final class Entry {
		FindResultsPanel page;
		JPanel header;
		String search;
		String name;
		boolean pinned;
		/** Counts the searches run in the tab: a file of an earlier one is of no use */
		int generation;
		/** Copy of the results, once the search has ended and they are written */
		File file;
		List<Object> keys;
		boolean unloaded;
		/** Searched in a secret text: the results stay in memory */
		boolean memoryOnly;
	}

	private final FindResultsPanel.Opener opener;
	private final Runnable onClose;
	private final ResultsSpill spill;
	private boolean suspended;
	private boolean moving;

	private final JTabbedPane tabs = new JTabbedPane() {
		private static final long serialVersionUID = 1L;

		@Override
		public void updateUI() {
			setUI(new CustomTabbedPaneUI_v1(null, null, null, this, TabUtils.TAB_BUTTON_CLOSE_ORDER));
		}
	};

	/** @param onClose asked by the close button of the panel, and when the last tab is closed */
	public FindResultsTabs(FindResultsPanel.Opener opener, Runnable onClose, ResultsSpill spill) {
		super(new BorderLayout());
		this.opener = opener;
		this.onClose = onClose;
		this.spill = spill;
		tabs.addMouseWheelListener(new TabbedPaneMouseWheelListener());
		tabs.addChangeListener(e -> {
			if (!moving) {
				refreshMemory();
			}
		});
		add(tabs, BorderLayout.CENTER);
	}

	/**
	 * Searches in a new tab; the same search of a tab that is not pinned is refreshed in it. The variant tells apart searches
	 * of the same text with other options.
	 */
	public FindResultsPanel search(List<FindResultsPanel.Source> sources, Pattern pattern, boolean wholeWord, String searched,
			String variant, String description) {
		suspended = false;
		String search = searched + '\n' + variant;
		int index = -1;
		for (int i = 0; index < 0 && i < tabs.getTabCount(); i++) {
			Entry entry = entry(i);
			if (!entry.pinned && entry.search.equals(search)) {
				index = i;
			}
		}
		if (index < 0) {
			index = addEntry(search, searched);
		}
		Entry entry = entry(index);
		entry.generation++;
		dropFile(entry);
		entry.unloaded = false;
		entry.memoryOnly = false;
		for (FindResultsPanel.Source source : sources) {
			entry.memoryOnly |= source.memoryOnly;
		}
		entry.header.setToolTipText(searched + "  \u00b7  " + description + "  \u00b7  " + new SimpleDateFormat("HH:mm:ss").format(new Date()));
		tabs.setSelectedIndex(index);
		entry.page.search(sources, pattern, wholeWord, searched);
		trim(entry);
		refreshMemory();
		return entry.page;
	}

	private int addEntry(String search, String name) {
		final Entry entry = new Entry();
		entry.search = search;
		entry.name = name;
		entry.page = new FindResultsPanel(opener, onClose);
		entry.page.putClientProperty(ENTRY, entry);
		entry.page.setOnFinished(() -> store(entry));
		entry.header = TabUtils.getCustomClosableTab(shown(name), name, IconsPathConfigurator.ICON_SEARCH,
				e -> close(indexOf(entry)), () -> {
					int selected = tabs.getSelectedIndex();
					return selected < 0 ? entry.header : entry(selected).header;
				});
		entry.header.setMinimumSize(new Dimension(120, GeneralConfig.TAB_HEAD_HEIGHT - 1));
		entry.header.addMouseListener(headerMouse(entry));
		tabs.addTab(null, entry.page);
		int index = tabs.getTabCount() - 1;
		tabs.setTabComponentAt(index, entry.header);
		return index;
	}

	private MouseAdapter headerMouse(final Entry entry) {
		return new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				if (e.isPopupTrigger()) {
					popup(entry, e);
				} else if (SwingUtilities.isLeftMouseButton(e)) {
					if (e.isShiftDown()) {
						close(indexOf(entry));
						return;
					}
					tabs.setSelectedIndex(indexOf(entry));
					if (e.getClickCount() == 2) {
						askName(indexOf(entry));
					}
				}
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				if (e.isPopupTrigger()) {
					popup(entry, e);
				}
			}
		};
	}

	private void popup(Entry entry, MouseEvent e) {
		buildMenu(indexOf(entry)).show(e.getComponent(), e.getX(), e.getY());
	}

	JPopupMenu buildMenu(int index) {
		final Entry entry = entry(index);
		JPopupMenu menu = new JPopupMenu();
		item(menu, I18n.t(entry.pinned ? "tabs.unpin" : "tabs.pin"), () -> setPinned(indexOf(entry), !entry.pinned));
		item(menu, I18n.t("find.tab_rename"), () -> askName(indexOf(entry)));
		menu.addSeparator();
		item(menu, I18n.t("find.tab_close"), () -> close(indexOf(entry))).setEnabled(!entry.pinned);
		item(menu, I18n.t("find.tab_close_others"), () -> closeUnpinned(entry)).setEnabled(tabs.getTabCount() > 1);
		item(menu, I18n.t("find.tab_close_all"), () -> closeUnpinned(null));
		return menu;
	}

	private static JMenuItem item(JPopupMenu menu, String text, Runnable action) {
		JMenuItem item = new JMenuItem(text);
		item.addActionListener(e -> action.run());
		menu.add(item);
		return item;
	}

	private void askName(int index) {
		if (index < 0) {
			return;
		}
		Entry entry = entry(index);
		Object name = JOptionPane.showInputDialog(this, I18n.t("find.tab_rename_prompt"), I18n.t("find.tab_rename"),
				JOptionPane.PLAIN_MESSAGE, null, null, entry.name);
		if (name != null) { // else cancelled by user
			rename(indexOf(entry), name.toString());
		}
	}

	private static String shown(String name) {
		return StringWorker.fitToMaxLentgh(name.replace('\n', ' '), TabUtils.MAX_TAB_LABELENGHT);
	}

	public void rename(int index, String name) {
		if (index < 0 || name == null || name.trim().isEmpty()) {
			return;
		}
		Entry entry = entry(index);
		entry.name = name.trim();
		((JLabel) entry.header.getComponent(1)).setText(shown(entry.name));
		tabs.revalidate();
		tabs.repaint();
	}

	/** A pinned tab goes after the other pinned ones; an unpinned one right after them */
	public void setPinned(int index, boolean pinned) {
		if (index < 0 || entry(index).pinned == pinned) {
			return;
		}
		final Entry entry = entry(index);
		int before = 0;
		for (int i = 0; i < tabs.getTabCount(); i++) {
			if (i != index && entry(i).pinned) {
				before++;
			}
		}
		entry.pinned = pinned;
		((TabHeadPanel_Full) entry.header).setPinnedInPlace(pinned, () -> setPinned(indexOf(entry), false));
		Component selected = tabs.getSelectedComponent();
		moving = true;
		tabs.removeTabAt(index);
		tabs.insertTab(null, null, entry.page, null, before);
		tabs.setTabComponentAt(before, entry.header);
		tabs.setSelectedComponent(selected);
		moving = false;
		tabs.revalidate();
		tabs.repaint();
	}

	/** Closes a tab (a pinned one must be unpinned first); closing the last one closes the panel */
	public void close(int index) {
		if (index < 0 || entry(index).pinned) {
			return;
		}
		Entry entry = entry(index);
		entry.generation++;
		entry.page.clear();
		dropFile(entry);
		tabs.removeTabAt(index);
		refreshMemory();
		if (tabs.getTabCount() == 0) {
			onClose.run();
		}
	}

	private void closeUnpinned(Entry keep) {
		for (int i = tabs.getTabCount() - 1; i >= 0; i--) {
			if (entry(i) != keep) {
				close(i);
			}
		}
	}

	private void trim(Entry current) {
		List<Entry> unpinned = new ArrayList<Entry>();
		for (int i = 0; i < tabs.getTabCount(); i++) {
			if (!entry(i).pinned && entry(i) != current) {
				unpinned.add(entry(i));
			}
		}
		for (int i = 0; i <= unpinned.size() - MAX_UNPINNED; i++) {
			close(indexOf(unpinned.get(i)));
		}
	}

	/** The panel is hidden: no tab needs to stay in memory, nothing is lost */
	public void suspend() {
		suspended = true;
		refreshMemory();
	}

	/** The search of a tab ended: its results are written aside */
	private void store(final Entry entry) {
		List<FindResultsModel.Group> groups = new ArrayList<FindResultsModel.Group>(entry.page.model().groups());
		if (groups.isEmpty() || entry.memoryOnly) {
			return;
		}
		final List<Object> keys = new ArrayList<Object>(groups.size());
		for (FindResultsModel.Group group : groups) {
			keys.add(group.key);
		}
		final int generation = entry.generation;
		spill.write(groups, file -> {
			if (generation != entry.generation) { // closed or searched again meanwhile
				if (file != null) {
					file.delete();
				}
				return;
			}
			entry.file = file;
			entry.keys = keys;
			refreshMemory();
		});
	}

	private void dropFile(Entry entry) {
		if (entry.file != null) {
			entry.file.delete();
		}
		entry.file = null;
		entry.keys = null;
	}

	/** The tab on screen has its results, the others that are written on disk give them up */
	private void refreshMemory() {
		for (int i = 0; i < tabs.getTabCount(); i++) {
			Entry entry = entry(i);
			boolean onScreen = !suspended && i == tabs.getSelectedIndex();
			if (onScreen && entry.unloaded) {
				entry.unloaded = false;
				try {
					entry.page.restore(spill.read(entry.file, entry.keys));
				} catch (IOException | RuntimeException e) {
					entry.page.message(I18n.t("find.tab_gone"));
				}
			} else if (!onScreen && !entry.unloaded && entry.file != null) {
				entry.page.unload();
				entry.unloaded = true;
			}
		}
	}

	private Entry entry(int index) {
		return (Entry) ((JPanel) tabs.getComponentAt(index)).getClientProperty(ENTRY);
	}

	private int indexOf(Entry entry) {
		return tabs.indexOfComponent(entry.page);
	}

	/** The page of the selected tab, null when there are no tabs */
	public FindResultsPanel activePage() {
		return (FindResultsPanel) tabs.getSelectedComponent();
	}

	public FindResultsPanel page(int index) {
		return (FindResultsPanel) tabs.getComponentAt(index);
	}

	public int getTabCount() {
		return tabs.getTabCount();
	}

	public int getSelectedIndex() {
		return tabs.getSelectedIndex();
	}

	public void setSelectedIndex(int index) {
		tabs.setSelectedIndex(index);
	}

	public String getTabName(int index) {
		return entry(index).name;
	}

	public boolean isPinned(int index) {
		return entry(index).pinned;
	}

	/** True when the results of a tab are only on disk */
	public boolean isUnloaded(int index) {
		return entry(index).unloaded;
	}

	/** Same background as the tabs of the editor */
	public void setTabsBackground(Color color) {
		tabs.setBackground(color);
	}
}
