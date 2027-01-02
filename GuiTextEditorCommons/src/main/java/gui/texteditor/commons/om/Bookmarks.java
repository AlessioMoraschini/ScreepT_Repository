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
package gui.texteditor.commons.om;

import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.Icon;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;

import org.apache.log4j.Logger;
import org.fife.ui.rsyntaxtextarea.RSyntaxUtilities;
import org.fife.ui.rtextarea.Gutter;
import org.fife.ui.rtextarea.GutterIconInfo;
import org.fife.ui.rtextarea.IconRowHeader;
import org.fife.ui.rtextarea.RTextArea;
import org.fife.ui.rtextarea.RTextAreaEditorKit;
import org.fife.ui.rtextarea.RTextScrollPane;

import gui.texteditor.commons.utils.panels.MapTextAreaPanel;
import various.common.light.i18n.I18n;

/**
 * Bookmarks of the editor, on top of the ones of the text area: a click in the gutter adds or removes one, the right click
 * opens the menu with their list, resting the mouse on one tells its keys. The map of the document shows them too.
 */
public final class Bookmarks {

	public static final Color COLOR = new Color(80, 160, 255);

	private static final Logger LOGGER = Logger.getLogger(Bookmarks.class);
	private static final String INSTALLED = "screept.bookmarks";
	private static final int MAX_LISTED = 30;
	private static final int MAX_PREVIEW = 70;

	private Bookmarks() {
	}

	static void install(RTextScrollPane scrollPane) {
		scrollPane.setIconRowHeaderEnabled(true);
		Gutter gutter = scrollPane.getGutter();
		gutter.setBookmarkingEnabled(true);
		gutter.setIconRowHeaderInheritsGutterBackground(true); // otherwise a white strip by a dark editor in the light style
		IconRowHeader column = columnOf(gutter);
		if (column == null || column.getClientProperty(INSTALLED) != null) {
			return;
		}
		column.putClientProperty(INSTALLED, Boolean.TRUE);
		gutter.setBookmarkIcon(new BookmarkIcon());
		column.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

		RTextArea area = scrollPane.getTextArea();
		// the column toggles a bookmark with any button of the mouse: the right one is for the menu
		column.removeMouseListener(column);
		MouseAdapter mouse = new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				if (!showMenu(e) && SwingUtilities.isLeftMouseButton(e)) {
					toggle(area, lineAt(area, e.getPoint()));
				}
			}

			/** The menu opens on the press on Linux and on the release on Windows */
			@Override
			public void mouseReleased(MouseEvent e) {
				showMenu(e);
			}

			@Override
			public void mouseMoved(MouseEvent e) {
				updateTip(area, gutter, e.getPoint());
			}

			private boolean showMenu(MouseEvent e) {
				if (e.isPopupTrigger()) {
					popup(area, lineAt(area, e.getPoint())).show(column, e.getX(), e.getY());
					return true;
				}
				return false;
			}
		};
		column.addMouseListener(mouse);
		column.addMouseMotionListener(mouse);

		area.getActionMap().put(EditorExtras.ACT_CLEAR_BOOKMARKS, EditorExtras.action(() -> {
			int removed = removeAll(area);
			EditorHint.show(area, removed == 0 ? I18n.t("log.no_bookmarks_yet") : I18n.fmt("bookmark.removed", removed));
		}));
		// same action as before (macros record it): the map is told too
		Action toggle = area.getActionMap().get(RTextAreaEditorKit.rtaToggleBookmarkAction);
		if (toggle != null) {
			area.getActionMap().put(RTextAreaEditorKit.rtaToggleBookmarkAction, new AbstractAction() {
				@Override
				public void actionPerformed(ActionEvent e) {
					toggle.actionPerformed(e);
					MapTextAreaPanel.marksChanged(area);
				}
			});
		}
	}

	private static IconRowHeader columnOf(Gutter gutter) {
		for (Component child : gutter.getComponents()) {
			if (child instanceof IconRowHeader) {
				return (IconRowHeader) child;
			}
		}
		return null;
	}

	private static int lineAt(RTextArea area, Point p) {
		try {
			return area.getLineOfOffset(Math.max(0, area.viewToModel(new Point(0, p.y))));
		} catch (BadLocationException e) {
			return 0;
		}
	}

	/** Lines with a bookmark, in order (first line = 0) */
	public static List<Integer> lines(RTextArea area) {
		TreeSet<Integer> lines = new TreeSet<Integer>();
		Gutter gutter = area == null ? null : RSyntaxUtilities.getGutter(area);
		if (gutter != null) {
			for (GutterIconInfo mark : gutter.getBookmarks()) {
				try {
					lines.add(area.getLineOfOffset(mark.getMarkedOffset()));
				} catch (BadLocationException e) {
					LOGGER.debug("Bookmark out of the text");
				}
			}
		}
		return new ArrayList<Integer>(lines);
	}

	public static void toggle(RTextArea area, int line) {
		FeatureUse.report("bookmarks");
		Gutter gutter = RSyntaxUtilities.getGutter(area);
		if (gutter == null) {
			return;
		}
		try {
			gutter.toggleBookmark(line);
		} catch (BadLocationException e) {
			LOGGER.debug("No line " + line + " to bookmark");
		}
		MapTextAreaPanel.marksChanged(area);
	}

	/** Removes them all and tells how many lines had one */
	public static int removeAll(RTextArea area) {
		int count = lines(area).size();
		Gutter gutter = RSyntaxUtilities.getGutter(area);
		if (gutter != null) {
			for (GutterIconInfo mark : gutter.getBookmarks()) {
				gutter.removeTrackingIcon(mark);
			}
			MapTextAreaPanel.marksChanged(area);
		}
		return count;
	}

	/** Bookmarks exactly on these lines, the ones past the end of the text are dropped: to call after the text was read again */
	public static void restore(RTextArea area, List<Integer> lines) {
		removeAll(area);
		for (int line : lines) {
			if (line < area.getLineCount()) {
				toggle(area, line);
			}
		}
	}

	private static String key(String id) {
		return EditorKeymap.current(id).display();
	}

	/** The tip belongs to the icon and says the position and the keys, that can change: it is written when the mouse gets there */
	static void updateTip(RTextArea area, Gutter gutter, Point p) {
		try {
			for (GutterIconInfo mark : gutter.getTrackingIcons(p)) {
				if (mark.getIcon() != gutter.getBookmarkIcon()) {
					continue;
				}
				String tip = tip(area, area.getLineOfOffset(mark.getMarkedOffset()));
				if (!tip.equals(mark.getToolTip())) {
					int offset = mark.getMarkedOffset();
					gutter.removeTrackingIcon(mark);
					gutter.addOffsetTrackingIcon(offset, mark.getIcon(), tip);
				}
			}
		} catch (BadLocationException e) {
			LOGGER.debug("No tip for the bookmark");
		}
	}

	static String tip(RTextArea area, int line) {
		List<Integer> lines = lines(area);
		return "<html><b>" + I18n.fmt("bookmark.tip_title", lines.indexOf(line) + 1, lines.size(), line + 1) + "</b><br>"
				+ I18n.fmt("bookmark.tip_toggle", key("bookmark.toggle")) + "<br>"
				+ I18n.fmt("bookmark.tip_move", key("bookmark.next"), key("bookmark.prev")) + "<br>"
				+ I18n.fmt("bookmark.tip_clear", key("bookmark.clear")) + "<br>"
				+ I18n.t("bookmark.tip_menu") + "</html>";
	}

	private static JPopupMenu popup(RTextArea area, int line) {
		JPopupMenu menu = new JPopupMenu();
		for (JMenuItem item : entries(area, line)) {
			if (item == null) {
				menu.addSeparator();
			} else {
				menu.add(item);
			}
		}
		return menu;
	}

	/** The same menu of the gutter, for the line of the caret */
	public static JMenu submenu(RTextArea area) {
		JMenu menu = new JMenu(I18n.t("bookmark.menu"));
		menu.setIcon(new BookmarkIcon());
		for (JMenuItem item : entries(area, area.getCaretLineNumber())) {
			if (item == null) {
				menu.addSeparator();
			} else {
				menu.add(item);
			}
		}
		return menu;
	}

	/** Entries of the menu, null for a separator */
	static List<JMenuItem> entries(RTextArea area, int line) {
		List<Integer> lines = lines(area);
		boolean any = !lines.isEmpty();
		List<JMenuItem> items = new ArrayList<JMenuItem>();
		items.add(entry(I18n.t(lines.contains(line) ? "log.remove_bookmark" : "log.add_bookmark"), "bookmark.toggle", true, () -> toggle(area, line)));
		items.add(entry(I18n.tr("Next bookmark"), "bookmark.next", any, () -> run(area, RTextAreaEditorKit.rtaNextBookmarkAction)));
		items.add(entry(I18n.tr("Previous bookmark"), "bookmark.prev", any, () -> run(area, RTextAreaEditorKit.rtaPrevBookmarkAction)));
		items.add(entry(I18n.t("log.remove_all_bookmarks"), "bookmark.clear", any, () -> run(area, EditorExtras.ACT_CLEAR_BOOKMARKS)));
		if (any) {
			items.add(null);
			for (int marked : lines.subList(0, Math.min(MAX_LISTED, lines.size()))) {
				JMenuItem item = new JMenuItem(String.format("%,d   %s", marked + 1, preview(area, marked)));
				item.addActionListener(e -> EditorExtras.goToLine(area, marked));
				items.add(item);
			}
		}
		return items;
	}

	private static JMenuItem entry(String text, String keyId, boolean enabled, Runnable work) {
		JMenuItem item = new JMenuItem(text);
		item.setAccelerator(EditorKeymap.current(keyId).toKeyStroke());
		item.setEnabled(enabled);
		item.addActionListener(e -> work.run());
		return item;
	}

	private static void run(RTextArea area, String action) {
		area.requestFocusInWindow();
		area.getActionMap().get(action).actionPerformed(new ActionEvent(area, ActionEvent.ACTION_PERFORMED, action));
	}

	private static String preview(RTextArea area, int line) {
		try {
			int start = area.getLineStartOffset(line);
			// a file of one huge line: only its start is read
			String text = area.getText(start, Math.min(area.getLineEndOffset(line) - start, MAX_PREVIEW * 4)).trim();
			return text.length() > MAX_PREVIEW ? text.substring(0, MAX_PREVIEW) + "\u2026" : text;
		} catch (BadLocationException e) {
			return "";
		}
	}

	/** Small flag drawn on the bookmarked lines */
	public static final class BookmarkIcon implements Icon {

		private static final int SIZE = 12;

		@Override
		public void paintIcon(Component c, Graphics g, int x, int y) {
			Graphics2D g2 = (Graphics2D) g.create();
			try {
				g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g2.setColor(COLOR);
				int[] xs = {x + 2, x + SIZE - 2, x + SIZE - 2, x + SIZE / 2, x + 2};
				int[] ys = {y + 1, y + 1, y + SIZE - 1, y + SIZE - 4, y + SIZE - 1};
				g2.fillPolygon(xs, ys, xs.length);
			} finally {
				g2.dispose();
			}
		}

		@Override
		public int getIconWidth() {
			return SIZE;
		}

		@Override
		public int getIconHeight() {
			return SIZE;
		}
	}
}
