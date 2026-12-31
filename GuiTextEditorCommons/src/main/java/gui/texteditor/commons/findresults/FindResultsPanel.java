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
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.util.BitSet;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.regex.Pattern;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;

import various.common.light.i18n.I18n;

/**
 * "Show results in panel": the matches of every searched document, grouped by file, each with its line. Files open and close;
 * a click (or Enter) on a match asks to show it. The list only paints the rows on screen, and the search runs in background.
 */
public final class FindResultsPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	/** Matches listed by one search, over all the documents: the header says when there are more */
	public static final int MAX_MATCHES = 100000;
	private static final Color MARK = new Color(255, 170, 40, 120);

	/** A document to search: the text is asked in background */
	public static final class Source {
		final Object key;
		final String title;
		final Callable<String> text;
		/** A secret text, as a decrypted one: what is found in it never goes to disk */
		boolean memoryOnly;

		public Source(Object key, String title, Callable<String> text) {
			this.key = key;
			this.title = title;
			this.text = text;
		}

		public Source memoryOnly(boolean memoryOnly) {
			this.memoryOnly = memoryOnly;
			return this;
		}
	}

	/** Shows a match in the editor */
	public interface Opener {
		void open(FindResultsModel.Group group, int match);
	}

	private final FindResultsModel model = new FindResultsModel();
	private final JList<Integer> list = new JList<Integer>(model);
	private final JLabel status = new JLabel(" ");
	private final JButton stop = button(I18n.t("find.results_stop"));
	private final Opener opener;
	private SwingWorker<Void, FindResultsModel.Group> worker;
	private String summary = "";
	private int widest = 40;
	private int longestLine = 1;
	private final JScrollPane scroll = new JScrollPane(list);
	private Runnable finished;
	/** What the list looked like when the results were taken out of memory */
	private final BitSet collapsedRows = new BitSet();
	private int selectedRow = -1;
	private Point viewPosition = new Point();

	public FindResultsPanel(Opener opener, Runnable onClose) {
		super(new BorderLayout());
		this.opener = opener;

		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 2));
		JButton expand = button(I18n.t("find.results_expand"));
		expand.addActionListener(e -> model.setAllCollapsed(false));
		JButton collapse = button(I18n.t("find.results_collapse"));
		collapse.addActionListener(e -> model.setAllCollapsed(true));
		stop.addActionListener(e -> stop());
		stop.setVisible(false);
		JButton close = button("\u2715");
		close.setToolTipText(I18n.t("find.results_close"));
		close.addActionListener(e -> onClose.run());
		buttons.add(stop);
		buttons.add(expand);
		buttons.add(collapse);
		buttons.add(close);
		status.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
		JPanel header = new JPanel(new BorderLayout());
		header.add(status, BorderLayout.CENTER);
		header.add(buttons, BorderLayout.EAST);
		add(header, BorderLayout.NORTH);

		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
		list.setCellRenderer(new Row());
		I18n.userContent(list);
		sizeCells();
		list.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseReleased(MouseEvent e) {
				int row = list.locationToIndex(e.getPoint());
				Rectangle cell = row < 0 ? null : list.getCellBounds(row, row);
				if (SwingUtilities.isLeftMouseButton(e) && cell != null && cell.contains(e.getPoint())) {
					activate(row);
				}
			}
		});
		key(KeyEvent.VK_ENTER, "find-open", () -> activate(list.getSelectedIndex()));
		key(KeyEvent.VK_LEFT, "find-collapse", () -> fold(true));
		key(KeyEvent.VK_RIGHT, "find-expand", () -> fold(false));
		scroll.getVerticalScrollBar().setUnitIncrement(24);
		scroll.getHorizontalScrollBar().setUnitIncrement(24);
		add(scroll, BorderLayout.CENTER);
	}

	private static JButton button(String text) {
		JButton button = new JButton(text);
		button.setFocusable(false);
		button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		button.putClientProperty("JButton.buttonType", "toolBarButton");
		return button;
	}

	private void key(int code, String name, Runnable action) {
		list.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(code, 0), name);
		list.getActionMap().put(name, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				action.run();
			}
		});
	}

	/** Click or Enter on a row: a file opens or closes, a match is shown */
	private void activate(int row) {
		if (row < 0 || row >= model.getSize()) {
			return;
		}
		int group = model.groupOf(row);
		int match = model.matchOf(row);
		if (match < 0) {
			model.setCollapsed(group, !model.groups().get(group).isCollapsed());
			list.setSelectedIndex(model.headerRow(group));
		} else {
			opener.open(model.groups().get(group), match);
		}
	}

	private void fold(boolean collapsed) {
		int row = list.getSelectedIndex();
		if (row < 0 || row >= model.getSize()) {
			return;
		}
		int group = model.groupOf(row);
		model.setCollapsed(group, collapsed);
		list.setSelectedIndex(model.headerRow(group));
		list.ensureIndexIsVisible(model.headerRow(group));
	}

	/** Searches the documents one after the other; a search still running is stopped first */
	public void search(List<Source> sources, Pattern pattern, boolean wholeWord, String searched) {
		stop();
		model.clear();
		widest = 40;
		longestLine = 1;
		if (pattern == null) {
			message(I18n.t("find.all_invalid"));
			return;
		}
		status.setText(I18n.t("find.results_searching"));
		stop.setVisible(true);
		worker = new SwingWorker<Void, FindResultsModel.Group>() {
			private int matches;
			private int files;
			private int skipped;

			@Override
			protected Void doInBackground() {
				for (Source source : sources) {
					if (isCancelled() || matches > MAX_MATCHES) {
						break;
					}
					try {
						String text = source.text.call();
						int[] found = TextFinder.find(text, pattern, wholeWord, MAX_MATCHES - matches + 1, this::isCancelled);
						if (matches + found.length / 2 > MAX_MATCHES) { // one more than the limit was found: there is more
							found = java.util.Arrays.copyOf(found, (MAX_MATCHES - matches) * 2);
							matches++;
						}
						if (found.length > 0) {
							FindResultsModel.Group group = new FindResultsModel.Group(source.key, source.title, text, found);
							matches += group.count();
							files++;
							publish(group);
						}
					} catch (Exception | OutOfMemoryError | StackOverflowError e) {
						skipped++; // unreadable, too big, or an expression too deep for this text
					}
				}
				return null;
			}

			@Override
			protected void process(List<FindResultsModel.Group> groups) {
				if (worker != this || isCancelled()) {
					return; // after a stop nothing more is added: what is listed is what is kept
				}
				for (FindResultsModel.Group group : groups) {
					show(group);
				}
			}

			@Override
			protected void done() {
				if (worker != this) {
					return;
				}
				stop.setVisible(false);
				int listed = Math.min(matches, MAX_MATCHES);
				summary = listed == 0 ? I18n.t("find.all_none") : I18n.fmt("find.results_title", listed, searched, files);
				if (matches > MAX_MATCHES) {
					summary += "  \u00b7  " + I18n.fmt("find.results_limit", MAX_MATCHES);
				}
				if (skipped > 0) {
					summary += "  \u00b7  " + I18n.fmt("find.results_skipped", skipped);
				}
				message(summary);
				if (finished != null) {
					finished.run();
				}
			}
		};
		worker.execute();
	}

	private void show(FindResultsModel.Group group) {
		widest = Math.max(widest, Math.max(group.widestRow(), group.title.length() + 12));
		longestLine = Math.max(longestLine, group.line(group.count() - 1) + 1);
		sizeCells();
		model.add(group);
	}

	/** Runs every time a search ends, also when stopped by the user */
	void setOnFinished(Runnable finished) {
		this.finished = finished;
	}

	/** Takes the results out of memory, remembering how the list looked; the caller has a copy of them */
	void unload() {
		collapsedRows.clear();
		for (int i = 0; i < model.groups().size(); i++) {
			collapsedRows.set(i, model.groups().get(i).isCollapsed());
		}
		selectedRow = list.getSelectedIndex();
		viewPosition = scroll.getViewport().getViewPosition();
		list.clearSelection();
		model.clear();
	}

	/** Puts back the results taken out with {@link #unload()} */
	void restore(List<FindResultsModel.Group> groups) {
		model.clear();
		widest = 40;
		longestLine = 1;
		for (FindResultsModel.Group group : groups) {
			show(group);
		}
		for (int i = collapsedRows.nextSetBit(0); i >= 0 && i < groups.size(); i = collapsedRows.nextSetBit(i + 1)) {
			model.setCollapsed(i, true);
		}
		if (selectedRow >= 0 && selectedRow < model.getSize()) {
			list.setSelectedIndex(selectedRow);
		}
		final Point position = viewPosition;
		SwingUtilities.invokeLater(() -> {
			scroll.validate();
			scroll.getViewport().setViewPosition(position);
		});
	}

	public void stop() {
		if (worker != null && !worker.isDone()) {
			worker.cancel(false);
		}
		stop.setVisible(false);
	}

	/** Stops and forgets the results: they hold a copy of the searched texts */
	public void clear() {
		stop();
		worker = null;
		model.clear();
		message(" ");
	}

	/** True while a search is running */
	public boolean isSearching() {
		return worker != null && !worker.isDone();
	}

	public void message(String text) {
		status.setText(text);
		status.setToolTipText(text);
	}

	/** Family and size of the editor, within what a list row can take */
	public void setResultsFont(Font font) {
		list.setFont(font.deriveFont(Font.PLAIN, Math.max(11f, Math.min(14f, font.getSize2D()))));
		sizeCells();
	}

	public FindResultsModel model() {
		return model;
	}

	private void sizeCells() {
		FontMetrics metrics = list.getFontMetrics(list.getFont());
		list.setFixedCellHeight(metrics.getHeight() + 3);
		list.setFixedCellWidth(gutter(metrics) + metrics.charWidth('m') * widest);
	}

	private int gutter(FontMetrics metrics) {
		return metrics.charWidth('0') * Math.max(4, String.valueOf(longestLine).length()) + 34;
	}

	private static Color color(String key, Color fallback) {
		Color color = UIManager.getColor(key);
		return color != null ? color : fallback;
	}

	private final class Row extends JComponent implements ListCellRenderer<Integer> {
		private static final long serialVersionUID = 1L;
		private int row;
		private boolean selected;

		@Override
		public Component getListCellRendererComponent(JList<? extends Integer> l, Integer value, int index, boolean isSelected, boolean hasFocus) {
			row = value;
			selected = isSelected;
			return this;
		}

		@Override
		protected void paintComponent(Graphics graphics) {
			if (row >= model.getSize()) {
				return;
			}
			Graphics2D g = (Graphics2D) graphics.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			Color background = selected ? list.getSelectionBackground() : list.getBackground();
			Color foreground = selected ? list.getSelectionForeground() : list.getForeground();
			g.setColor(background);
			g.fillRect(0, 0, getWidth(), getHeight());
			g.setFont(list.getFont());
			FontMetrics metrics = g.getFontMetrics();
			int baseline = (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent();
			FindResultsModel.Group group = model.groups().get(model.groupOf(row));
			int match = model.matchOf(row);
			if (match < 0) {
				g.setColor(new Color(foreground.getRed(), foreground.getGreen(), foreground.getBlue(), 18));
				g.fillRect(0, 0, getWidth(), getHeight());
				g.setColor(foreground);
				int middle = getHeight() / 2;
				Path2D arrow = new Path2D.Float();
				if (group.isCollapsed()) {
					arrow.moveTo(8, middle - 4);
					arrow.lineTo(13, middle);
					arrow.lineTo(8, middle + 4);
				} else {
					arrow.moveTo(6, middle - 2);
					arrow.lineTo(14, middle - 2);
					arrow.lineTo(10, middle + 3);
				}
				arrow.closePath();
				g.fill(arrow);
				g.setFont(list.getFont().deriveFont(Font.BOLD));
				g.drawString(group.title + "  (" + group.count() + ")", 20, baseline);
			} else {
				FindResultsModel.Snippet snippet = group.snippet(match);
				int gutter = gutter(metrics);
				String number = String.valueOf(group.line(match) + 1);
				g.setColor(color("Label.disabledForeground", Color.GRAY));
				g.drawString(number, gutter - 10 - metrics.stringWidth(number), baseline);
				int x = gutter + metrics.stringWidth(snippet.text.substring(0, snippet.from));
				g.setColor(MARK);
				g.fillRect(x, 1, Math.max(3, metrics.stringWidth(snippet.text.substring(snippet.from, snippet.to))), getHeight() - 2);
				g.setColor(foreground);
				g.drawString(snippet.text, gutter, baseline);
			}
			g.dispose();
		}
	}
}
