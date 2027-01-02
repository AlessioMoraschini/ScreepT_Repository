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
package gui.texteditor.commons.utils.panels;

import gui.commons.guistyle.scale.UiScaleManager;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.beans.PropertyChangeListener;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.swing.AbstractListModel;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.event.CaretListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.Document;

import org.apache.log4j.Logger;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;

import gui.texteditor.commons.om.EditorExtras;
import gui.texteditor.commons.utils.SymbolOutline;
import gui.texteditor.commons.utils.SymbolOutline.Kind;
import gui.texteditor.commons.utils.SymbolOutline.Symbol;
import various.common.light.i18n.I18n;

/**
 * Structure of the text in front: classes, functions, titles, keys. It follows the text while it is written and the caret while it
 * moves, one click goes to the line. It listens to one text area at a time ({@link #attach}), the text is read in the background and
 * it never takes the focus by itself.
 */
@SuppressWarnings("serial")
public final class StructurePanel extends JPanel {

	private static final Logger logger = Logger.getLogger(StructurePanel.class);

	private static final int TYPING_PAUSE_MS = 400;
	private static final int CARET_PAUSE_MS = 80;
	/** Above this the structure is not read: it would be data, and a copy of the text at every pause is not free */
	static final int MAX_CHARS = 5000000;
	private static final int INDENT = 14;

	private static final Color TYPE_COLOR = new Color(224, 162, 72);
	private static final Color FUNCTION_COLOR = new Color(98, 160, 234);
	private static final Color HEADING_COLOR = new Color(94, 184, 130);
	private static final Color DATA_COLOR = new Color(150, 150, 160);

	/** One thread for every panel, gone when it has nothing to do */
	private static final ExecutorService READER = Executors.newCachedThreadPool(r -> {
		Thread thread = new Thread(r, "structure-reader");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY);
		return thread;
	});

	private final JLabel title = new JLabel();
	private final JTextField filter = new JTextField();
	private final Entries model = new Entries();
	private final JList<Symbol> list = new JList<Symbol>(model);
	private final JLabel empty = new JLabel("", SwingConstants.CENTER);
	private final JScrollPane scroll = new JScrollPane(list);
	private final JPanel body = new JPanel(new java.awt.CardLayout());
	private final Runnable onStructureChanged;

	private final Timer readTimer = new Timer(TYPING_PAUSE_MS, e -> read());
	private final Timer caretTimer = new Timer(CARET_PAUSE_MS, e -> followCaret());
	private final CaretListener caretListener;
	private final DocumentListener documentListener;
	private final PropertyChangeListener areaListener;

	private RSyntaxTextArea area;
	private Document document;
	private List<Symbol> symbols = Collections.emptyList();
	/** A reading started before the last change (or for another tab) is thrown away */
	private int generation;

	/**
	 * @param onStructureChanged called (EDT) when a text was read: {@link #hasStructure()} says if there is something to show
	 * @param onClose the user closed the panel with its button
	 */
	public StructurePanel(Runnable onStructureChanged, Runnable onClose) {
		super(new BorderLayout(0, 4));
		this.onStructureChanged = onStructureChanged;
		setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 4));
		setMinimumSize(new Dimension(90, 60));
		readTimer.setRepeats(false);
		caretTimer.setRepeats(false);

		title.setFont(UiScaleManager.derived(title.getFont()).deriveFont(Font.BOLD));
		JButton close = new JButton("\u00d7");
		close.setToolTipText(I18n.t("structure.close"));
		close.setFocusable(false);
		close.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
		close.setContentAreaFilled(false);
		close.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		close.addActionListener(e -> onClose.run());
		JPanel head = new JPanel(new BorderLayout());
		head.setOpaque(false);
		head.add(title, BorderLayout.CENTER);
		head.add(close, BorderLayout.EAST);
		JPanel north = new JPanel(new BorderLayout(0, 4));
		north.setOpaque(false);
		north.add(head, BorderLayout.NORTH);
		north.add(filter, BorderLayout.SOUTH);
		add(north, BorderLayout.NORTH);

		filter.putClientProperty("JTextField.placeholderText", I18n.t("structure.filter"));
		filter.setToolTipText(I18n.t("structure.filter_tip"));
		filter.getDocument().addDocumentListener(onChange(this::applyFilter));
		filter.addKeyListener(new KeyAdapter() {
			@Override
			public void keyPressed(KeyEvent e) {
				filterKey(e);
			}
		});

		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.setCellRenderer(new Row());
		list.setPrototypeCellValue(SymbolOutline.scan("class Prototype", org.fife.ui.rsyntaxtextarea.SyntaxConstants.SYNTAX_STYLE_PYTHON).get(0));
		list.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		list.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				int row = list.locationToIndex(e.getPoint());
				if (row >= 0 && SwingUtilities.isLeftMouseButton(e) && list.getCellBounds(row, row).contains(e.getPoint())) {
					goTo(model.getElementAt(row));
				}
			}
		});
		list.addKeyListener(new KeyAdapter() {
			@Override
			public void keyPressed(KeyEvent e) {
				if (e.getKeyCode() == KeyEvent.VK_ENTER && list.getSelectedValue() != null) {
					goTo(list.getSelectedValue());
					e.consume();
				}
			}
		});
		scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		empty.setEnabled(false);
		body.setOpaque(false);
		body.add(scroll, "list");
		body.add(empty, "empty");
		add(body, BorderLayout.CENTER);

		caretListener = e -> caretTimer.restart();
		documentListener = onChange(() -> {
			generation++;
			readTimer.restart();
		});
		areaListener = e -> {
			if ("document".equals(e.getPropertyName())) {
				listenToDocument();
				readTimer.restart();
			} else if (RSyntaxTextArea.SYNTAX_STYLE_PROPERTY.equals(e.getPropertyName())) {
				readTimer.restart();
			}
		};
		updateTitle();
	}

	/** The text to show from now on, null for none (a viewer in front, or the panel is off): the previous one is released */
	public void attach(RSyntaxTextArea next) {
		if (next == area) {
			return;
		}
		if (area != null) {
			area.removeCaretListener(caretListener);
			area.removePropertyChangeListener(areaListener);
		}
		area = next;
		generation++;
		readTimer.stop();
		caretTimer.stop();
		listenToDocument();
		if (area == null) {
			show(Collections.<Symbol>emptyList());
			return;
		}
		area.addCaretListener(caretListener);
		area.addPropertyChangeListener(areaListener);
		if (!filter.getText().isEmpty()) {
			filter.setText("");
		}
		read();
	}

	private void listenToDocument() {
		if (document != null) {
			document.removeDocumentListener(documentListener);
		}
		document = area == null ? null : area.getDocument();
		if (document != null) {
			document.addDocumentListener(documentListener);
		}
	}

	public boolean hasStructure() {
		return !symbols.isEmpty();
	}

	List<Symbol> shownSymbols() {
		return model.rows;
	}

	Symbol selectedSymbol() {
		return list.getSelectedValue();
	}

	private void read() {
		final RSyntaxTextArea source = area;
		if (source == null) {
			return;
		}
		final String syntax = source.getSyntaxEditingStyle();
		if (!SymbolOutline.supports(syntax) || source.getDocument().getLength() > MAX_CHARS) {
			generation++;
			show(Collections.<Symbol>emptyList());
			return;
		}
		final int mine = ++generation;
		final String text = source.getText();
		READER.execute(() -> {
			List<Symbol> found;
			try {
				found = SymbolOutline.scan(text, syntax);
			} catch (RuntimeException | StackOverflowError e) { // the patterns on a very odd text: no structure, the editor goes on
				logger.warn("Cannot read the structure of the text", e);
				found = Collections.emptyList();
			}
			final List<Symbol> result = found;
			SwingUtilities.invokeLater(() -> {
				if (mine == generation) {
					show(result);
				}
			});
		});
	}

	private void show(List<Symbol> found) {
		symbols = found;
		applyFilter();
		onStructureChanged.run();
	}

	private void applyFilter() {
		String needle = filter.getText().trim().toLowerCase(Locale.ROOT);
		List<Symbol> rows = symbols;
		if (!needle.isEmpty()) {
			rows = new ArrayList<Symbol>();
			for (Symbol s : symbols) {
				if (s.name.toLowerCase(Locale.ROOT).contains(needle)) {
					rows.add(s);
				}
			}
		}
		model.set(rows);
		empty.setText(I18n.t(symbols.isEmpty() ? "structure.none" : "structure.no_match"));
		((java.awt.CardLayout) body.getLayout()).show(body, rows.isEmpty() ? "empty" : "list");
		updateTitle();
		followCaret();
	}

	private void updateTitle() {
		title.setText(symbols.isEmpty() ? I18n.t("structure.title") : I18n.t("structure.title") + "  " + symbols.size());
	}

	/** Selects the declaration the caret is in, scrolling only if it is out of sight */
	private void followCaret() {
		if (area == null || model.rows.isEmpty()) {
			return;
		}
		int row = rowOfLine(model.rows, area.getCaretLineNumber());
		if (row < 0) {
			list.clearSelection();
		} else if (row != list.getSelectedIndex()) {
			list.setSelectedIndex(row);
			list.ensureIndexIsVisible(row);
		}
	}

	/** The last declaration at or before the line, -1 above the first one (the rows are in the order of the text) */
	static int rowOfLine(List<Symbol> rows, int line) {
		int low = 0;
		int high = rows.size() - 1;
		int found = -1;
		while (low <= high) {
			int middle = (low + high) >>> 1;
			if (rows.get(middle).line <= line) {
				found = middle;
				low = middle + 1;
			} else {
				high = middle - 1;
			}
		}
		return found;
	}

	private void goTo(Symbol symbol) {
		if (area != null) {
			EditorExtras.goToLine(area, symbol.line);
			area.requestFocusInWindow();
		}
	}

	/** Arrows, Enter and Esc work from the filter */
	private void filterKey(KeyEvent e) {
		int row = list.getSelectedIndex();
		if (e.getKeyCode() == KeyEvent.VK_DOWN || e.getKeyCode() == KeyEvent.VK_UP) {
			int next = Math.max(0, Math.min(model.getSize() - 1, row + (e.getKeyCode() == KeyEvent.VK_DOWN ? 1 : -1)));
			if (model.getSize() > 0) {
				list.setSelectedIndex(next);
				list.ensureIndexIsVisible(next);
			}
			e.consume();
		} else if (e.getKeyCode() == KeyEvent.VK_ENTER && model.getSize() > 0) {
			goTo(model.getElementAt(Math.max(0, row)));
			e.consume();
		} else if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
			if (filter.getText().isEmpty()) {
				if (area != null) {
					area.requestFocusInWindow();
				}
			} else {
				filter.setText("");
			}
			e.consume();
		}
	}

	private static DocumentListener onChange(Runnable work) {
		return new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				work.run();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				work.run();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// attributes only: the text is the same
			}
		};
	}

	private static final class Entries extends AbstractListModel<Symbol> {
		private List<Symbol> rows = Collections.emptyList();

		void set(List<Symbol> next) {
			int before = rows.size();
			rows = Collections.emptyList();
			if (before > 0) {
				fireIntervalRemoved(this, 0, before - 1);
			}
			rows = next;
			if (!rows.isEmpty()) {
				fireIntervalAdded(this, 0, rows.size() - 1);
			}
		}

		@Override
		public int getSize() {
			return rows.size();
		}

		@Override
		public Symbol getElementAt(int index) {
			return rows.get(index);
		}
	}

	private static final class Row extends DefaultListCellRenderer {
		private final Dot dot = new Dot();

		Row() {
			putClientProperty("i18n.content", Boolean.TRUE); // words of the file: neither translated nor read as HTML
			putClientProperty("html.disable", Boolean.TRUE);
		}

		@Override
		public Component getListCellRendererComponent(JList<?> owner, Object value, int index, boolean selected, boolean focus) {
			super.getListCellRendererComponent(owner, "", index, selected, false);
			Symbol symbol = (Symbol) value;
			setText(symbol.name);
			setToolTipText(symbol.toString()); // line and whole declaration
			setFont(owner.getFont().deriveFont(symbol.kind == Kind.TYPE ? Font.BOLD : Font.PLAIN));
			dot.kind = symbol.kind;
			setIcon(dot);
			setIconTextGap(6);
			setBorder(BorderFactory.createEmptyBorder(2, 4 + symbol.level * INDENT, 2, 4));
			return this;
		}
	}

	/** Square for a type, circle for the rest, a color for each kind */
	private static final class Dot implements Icon {
		private Kind kind = Kind.FUNCTION;

		@Override
		public void paintIcon(Component c, Graphics g0, int x, int y) {
			Graphics2D g = (Graphics2D) g0.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setColor(kind == Kind.TYPE ? TYPE_COLOR : kind == Kind.FUNCTION ? FUNCTION_COLOR : kind == Kind.HEADING ? HEADING_COLOR : DATA_COLOR);
			int size = getIconWidth();
			if (kind == Kind.TYPE) {
				g.fillRoundRect(x, y, size, size, 3, 3);
			} else {
				g.fillOval(x, y, size, size);
			}
			g.dispose();
		}

		@Override
		public int getIconWidth() {
			return Math.max(7, UIManager.getFont("Label.font") == null ? 8 : UIManager.getFont("Label.font").getSize() * 2 / 3);
		}

		@Override
		public int getIconHeight() {
			return getIconWidth();
		}
	}
}
