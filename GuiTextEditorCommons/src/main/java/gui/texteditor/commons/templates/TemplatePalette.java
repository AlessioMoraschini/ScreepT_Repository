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
package gui.texteditor.commons.templates;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.InputMap;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultEditorKit;
import javax.swing.text.DefaultHighlighter;

import org.apache.log4j.Logger;
import org.fife.ui.rtextarea.RTextArea;

import gui.commons.dialogutils.NativeFileChooser;
import gui.commons.frameutils.frame.arch.ToolIcons;
import gui.commons.frameutils.frame.arch.ToolStyle;
import gui.texteditor.commons.templates.TemplateLibrary.Template;
import net.miginfocom.swing.MigLayout;
import various.common.light.gui.GuiUtils;
import various.common.light.gui.ShortcutKeys;
import various.common.light.i18n.I18n;

/**
 * Command palette of the templates, opened at the caret of the editor (Ctrl+T): type to filter, arrows to move,
 * Enter or click to insert at the caret (the selection is replaced, or wrapped by ${selection}). Everything else
 * happens inline, without dialogs: save the selection as a template (Ctrl+S, or Ctrl+Shift+T from the editor),
 * rename (F2), delete (Shift+Del twice), edit in a tab (Ctrl+E), import a file (Ctrl+O).
 */
public final class TemplatePalette extends JDialog {

	private static final long serialVersionUID = 1L;
	private static final Logger logger = Logger.getLogger(TemplatePalette.class);
	private static final Pattern VARIABLE = Pattern.compile("\\$\\{[^}\\n]*\\}");
	private static final int STATUS_MILLIS = 3500;
	private static final int DELETE_CONFIRM_MILLIS = 4000;

	private enum Mode { BROWSE, SAVE, RENAME }

	static TemplatePalette current;

	private final RTextArea area;
	private final TemplateLibrary library;
	private final Consumer<File> editor;
	private final String fileName;
	private final String selection;
	private final boolean openedToSave;
	private String prefixWord;

	final DefaultListModel<Entry> model = new DefaultListModel<>();
	private final JList<Entry> list = new JList<>(model);
	final JTextField field = new JTextField();
	private final JTextArea preview = new JTextArea();
	private final JLabel previewTitle = ToolStyle.mutedLabel(" ");
	private final JLabel count = ToolStyle.mutedLabel(" ");
	private final JLabel status = new JLabel(" ");
	private final Timer statusTimer;

	private List<Template> all = new ArrayList<>();
	private Mode mode = Mode.BROWSE;
	private String browseQuery = "";
	private Template renaming;
	private String pendingOverwrite;
	private Template pendingDelete;
	private long pendingDeleteAt;
	private boolean busy;
	private boolean updatingField;

	/** A template shown in the list */
	static final class Entry {
		final Template template;
		final String firstLine;
		final int score;
		final int recentRank;

		Entry(Template template, String text, int score, int recentRank) {
			this.template = template;
			this.firstLine = firstLine(text);
			this.score = score;
			this.recentRank = recentRank;
		}
	}

	// ------------------------------------------------------------------ entry points

	/** Opens the palette at the caret to insert a template */
	public static void showInsert(RTextArea area, TemplateLibrary library, Consumer<File> editor, String fileName) {
		open(area, library, editor, fileName, false);
	}

	/** Opens the palette with the name of a new template made of the selection (Enter saves) */
	public static void showSaveSelection(RTextArea area, TemplateLibrary library, Consumer<File> editor, String fileName) {
		open(area, library, editor, fileName, true);
	}

	public static boolean isShowing(RTextArea area) {
		return current != null && current.isVisible() && current.area == area;
	}

	private static void open(RTextArea area, TemplateLibrary library, Consumer<File> editor, String fileName, boolean save) {
		if (area == null || library == null) {
			return;
		}
		if (current != null) {
			boolean toggle = current.isVisible() && current.area == area && !save && current.mode == Mode.BROWSE;
			current.dispose();
			if (toggle) {
				return;
			}
		}
		TemplatePalette palette = new TemplatePalette(area, library, editor, fileName, save);
		current = palette;
		palette.placeNearCaret();
		palette.setVisible(true);
		palette.field.requestFocusInWindow();
	}

	// ------------------------------------------------------------------ construction

	private TemplatePalette(RTextArea area, TemplateLibrary library, Consumer<File> editor, String fileName, boolean save) {
		super(SwingUtilities.getWindowAncestor(area), ModalityType.MODELESS);
		this.area = area;
		this.library = library;
		this.editor = editor;
		this.fileName = fileName == null ? "" : fileName;
		String selected = area.getSelectedText();
		this.selection = selected == null ? "" : selected;
		this.openedToSave = save && !selection.isEmpty();
		setUndecorated(true);
		setTitle(I18n.t("tpl.title"));

		statusTimer = new Timer(STATUS_MILLIS, e -> showHints());
		statusTimer.setRepeats(false);

		JPanel root = new JPanel(new MigLayout("insets 10 12 8 12, gap 0 8, wrap 1", "[grow,fill]", "[][][grow,fill][]"));
		Color border = UIManager.getColor("Component.borderColor");
		root.setBorder(BorderFactory.createLineBorder(border != null ? border : ToolStyle.muted()));
		setContentPane(root);

		root.add(buildHeader());
		root.add(buildField());
		root.add(buildCenter());
		status.setFont(ToolStyle.font(-1f, Font.PLAIN));
		root.add(status);

		addWindowFocusListener(new WindowAdapter() {
			@Override
			public void windowLostFocus(WindowEvent e) {
				if (!busy) {
					dispose();
				}
			}
		});

		all = library.list();
		if (openedToSave) {
			startSave();
		} else {
			prefixWord = matchingWordBeforeCaret();
			if (prefixWord != null) {
				setField(prefixWord);
				field.selectAll();
			}
			refilter();
			showHints();
			if (save) {
				flash(I18n.t("tpl.no_selection"), ToolStyle.ORANGE);
			}
		}
	}

	private JPanel buildHeader() {
		JPanel header = new JPanel(new MigLayout("insets 0, gap 6", "[][]push[][][][][]", "[center]"));
		header.setOpaque(false);
		JLabel title = new JLabel(I18n.t("tpl.title"));
		title.setFont(ToolStyle.font(3f, Font.BOLD));
		header.add(title);
		header.add(count);
		header.add(tool(ToolIcons.Kind.ADD, "tpl.btn_save", this::startSave));
		header.add(tool(ToolIcons.Kind.COPY, "tpl.btn_import", this::importFile));
		header.add(tool(ToolIcons.Kind.PENCIL, "tpl.btn_edit", this::editSelected));
		header.add(tool(ToolIcons.Kind.TRASH, "tpl.btn_delete", this::deleteSelected));
		header.add(tool(ToolIcons.Kind.FOLDER, "tpl.btn_folder", this::openFolder));
		return header;
	}

	private JButton tool(ToolIcons.Kind icon, String tooltipId, Runnable action) {
		JButton button = ToolStyle.iconButton(icon, I18n.t(tooltipId));
		button.setFocusable(false);
		button.addActionListener(e -> action.run());
		return button;
	}

	private JTextField buildField() {
		field.setFont(ToolStyle.font(2f, Font.PLAIN));
		field.putClientProperty("JTextField.leadingIcon", ToolIcons.of(ToolIcons.Kind.SEARCH, 16));
		field.putClientProperty("JTextField.showClearButton", Boolean.TRUE);
		field.putClientProperty("JTextField.placeholderText", I18n.t("tpl.search"));
		field.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				fieldChanged();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				fieldChanged();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				fieldChanged();
			}
		});
		bindKeys();
		return field;
	}

	private JSplitPane buildCenter() {
		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		list.setFocusable(false);
		list.setCellRenderer(new EntryRenderer());
		list.addListSelectionListener(e -> {
			if (!e.getValueIsAdjusting() && mode == Mode.BROWSE) {
				updatePreview();
			}
		});
		MouseAdapter mouse = new MouseAdapter() {
			@Override
			public void mouseMoved(MouseEvent e) {
				int index = indexAt(e.getPoint());
				if (index >= 0 && index != list.getSelectedIndex() && mode == Mode.BROWSE) {
					list.setSelectedIndex(index);
				}
			}

			@Override
			public void mousePressed(MouseEvent e) {
				int index = indexAt(e.getPoint());
				if (index < 0) {
					return;
				}
				list.setSelectedIndex(index);
				if (SwingUtilities.isRightMouseButton(e) || e.isPopupTrigger()) {
					showItemMenu(e);
				}
			}

			@Override
			public void mouseClicked(MouseEvent e) {
				int index = indexAt(e.getPoint());
				if (index < 0 || !SwingUtilities.isLeftMouseButton(e)) {
					return;
				}
				if (mode == Mode.SAVE) {
					Template template = model.get(index).template;
					setField(template.fileName());
					field.requestFocusInWindow();
				} else if (mode == Mode.BROWSE) {
					insert(model.get(index));
				}
			}
		};
		list.addMouseListener(mouse);
		list.addMouseMotionListener(mouse);

		preview.setEditable(false);
		preview.setFocusable(false);
		preview.setFont(ToolStyle.mono(0f));
		preview.setTabSize(4);
		preview.setMargin(new Insets(6, 8, 6, 8));

		JScrollPane listScroll = new JScrollPane(list);
		listScroll.setBorder(BorderFactory.createEmptyBorder());
		JScrollPane previewScroll = new JScrollPane(preview);
		previewScroll.setBorder(BorderFactory.createEmptyBorder());

		JPanel right = new JPanel(new MigLayout("insets 0 6 0 0, gap 0 4, wrap 1", "[grow,fill]", "[][grow,fill]"));
		right.setOpaque(false);
		right.add(previewTitle);
		right.add(previewScroll);

		JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, listScroll, right);
		split.setResizeWeight(0.42);
		split.setDividerSize(6);
		split.setContinuousLayout(true);
		split.setBorder(BorderFactory.createEmptyBorder());
		split.setOpaque(false);
		return split;
	}

	private void bindKeys() {
		InputMap keys = field.getInputMap(JComponent.WHEN_FOCUSED);
		int menu = ShortcutKeys.MENU_MASK;
		bind(keys, KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), "tplUp", () -> move(-1));
		bind(keys, KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "tplDown", () -> move(1));
		bind(keys, KeyStroke.getKeyStroke(KeyEvent.VK_PAGE_UP, 0), "tplPageUp", () -> move(-pageSize()));
		bind(keys, KeyStroke.getKeyStroke(KeyEvent.VK_PAGE_DOWN, 0), "tplPageDown", () -> move(pageSize()));
		bind(keys, KeyStroke.getKeyStroke(KeyEvent.VK_HOME, menu), "tplFirst", () -> move(-model.size()));
		bind(keys, KeyStroke.getKeyStroke(KeyEvent.VK_END, menu), "tplLast", () -> move(model.size()));
		bind(keys, KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "tplEnter", this::enter);
		bind(keys, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "tplEscape", this::escape);
		bind(keys, KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0), "tplRename", this::startRename);
		bind(keys, KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, KeyEvent.SHIFT_DOWN_MASK), "tplDelete", this::deleteSelected);
		bind(keys, KeyStroke.getKeyStroke(KeyEvent.VK_E, menu), "tplEdit", this::editSelected);
		bind(keys, KeyStroke.getKeyStroke(KeyEvent.VK_S, menu), "tplSave", this::startSave);
		bind(keys, KeyStroke.getKeyStroke(KeyEvent.VK_T, menu | KeyEvent.SHIFT_DOWN_MASK), "tplSave2", this::startSave);
		bind(keys, KeyStroke.getKeyStroke(KeyEvent.VK_O, menu), "tplImport", this::importFile);
		bind(keys, KeyStroke.getKeyStroke(KeyEvent.VK_T, menu), "tplClose", this::dispose);

		// Del deletes the template only when there is nothing to delete in the field
		Action deleteNext = field.getActionMap().get(DefaultEditorKit.deleteNextCharAction);
		bind(keys, KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "tplDeleteOrChar", () -> {
			if (mode == Mode.BROWSE && field.getText().isEmpty()) {
				deleteSelected();
			} else if (deleteNext != null) {
				deleteNext.actionPerformed(new ActionEvent(field, ActionEvent.ACTION_PERFORMED, null));
			}
		});
	}

	private void bind(InputMap keys, KeyStroke key, String name, Runnable action) {
		keys.put(key, name);
		field.getActionMap().put(name, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				action.run();
			}
		});
	}

	// ------------------------------------------------------------------ filtering

	private void fieldChanged() {
		if (updatingField) {
			return;
		}
		pendingOverwrite = null;
		if (mode != Mode.RENAME) {
			refilter();
		}
		if (mode == Mode.BROWSE) {
			showHints();
		}
	}

	private void setField(String text) {
		updatingField = true;
		try {
			field.setText(text);
		} finally {
			updatingField = false;
		}
		if (mode != Mode.RENAME) {
			refilter();
		}
	}

	void refilter() {
		String query = field.getText();
		List<String> recent = library.recent();
		List<Entry> entries = new ArrayList<>();
		for (Template template : all) {
			String text = library.readQuietly(template);
			int score = TemplateMatcher.score(query, template.name, mode == Mode.BROWSE ? text : null);
			if (score != TemplateMatcher.NO_MATCH) {
				entries.add(new Entry(template, text, score, library.recentRank(template, recent)));
			}
		}
		boolean ranked = !query.trim().isEmpty();
		entries.sort((a, b) -> {
			if (ranked && a.score != b.score) {
				return Integer.compare(b.score, a.score);
			}
			if (a.recentRank != b.recentRank) {
				return Integer.compare(a.recentRank, b.recentRank);
			}
			return a.template.fileName().compareToIgnoreCase(b.template.fileName());
		});
		Template selected = list.getSelectedValue() != null ? list.getSelectedValue().template : null;
		model.clear();
		for (Entry entry : entries) {
			model.addElement(entry);
		}
		count.setText(I18n.fmt("tpl.count", model.size(), all.size()));
		if (!model.isEmpty()) {
			int index = mode == Mode.BROWSE ? 0 : Math.max(0, indexOf(selected));
			list.setSelectedIndex(index);
			list.ensureIndexIsVisible(index);
		}
		if (mode == Mode.BROWSE) {
			updatePreview();
		}
	}

	private int indexOf(Template template) {
		for (int i = 0; template != null && i < model.size(); i++) {
			if (model.get(i).template.file.equals(template.file)) {
				return i;
			}
		}
		return -1;
	}

	private void select(Template template) {
		int index = indexOf(template);
		if (index >= 0) {
			list.setSelectedIndex(index);
			list.ensureIndexIsVisible(index);
		}
	}

	private void move(int delta) {
		if (model.isEmpty()) {
			return;
		}
		int index = Math.max(0, Math.min(model.size() - 1, list.getSelectedIndex() + delta));
		list.setSelectedIndex(index);
		list.ensureIndexIsVisible(index);
	}

	private int pageSize() {
		int row = Math.max(1, list.getFixedCellHeight() > 0 ? list.getFixedCellHeight() : 40);
		return Math.max(1, list.getVisibleRect().height / row);
	}

	private int indexAt(Point point) {
		int index = list.locationToIndex(point);
		return index >= 0 && list.getCellBounds(index, index).contains(point) ? index : -1;
	}

	// ------------------------------------------------------------------ preview and status

	private void updatePreview() {
		Entry entry = list.getSelectedValue();
		if (entry == null) {
			previewTitle.setText(" ");
			String query = field.getText().trim();
			setPreview(all.isEmpty() || query.isEmpty() ? I18n.t("tpl.empty") : I18n.fmt("tpl.no_match", query));
			return;
		}
		String text = library.readQuietly(entry.template);
		previewTitle.setText(entry.template.fileName() + "  ·  " + I18n.fmt("tpl.lines", lines(text)));
		setPreview(text);
	}

	private void setPreview(String text) {
		preview.setText(text);
		preview.setCaretPosition(0);
		Color accent = ToolStyle.withAlpha(ToolStyle.BLUE, ToolStyle.isDark() ? 110 : 70);
		DefaultHighlighter.DefaultHighlightPainter painter = new DefaultHighlighter.DefaultHighlightPainter(accent);
		Matcher matcher = VARIABLE.matcher(text);
		while (matcher.find()) {
			try {
				preview.getHighlighter().addHighlight(matcher.start(), matcher.end(), painter);
			} catch (BadLocationException e) {
				// text changed meanwhile: no highlight
			}
		}
	}

	private void showHints() {
		statusTimer.stop();
		status.setForeground(ToolStyle.muted());
		if (mode == Mode.SAVE) {
			status.setText(I18n.t("tpl.hints_save"));
		} else if (mode == Mode.RENAME) {
			status.setText(I18n.t("tpl.hints_rename"));
		} else if (prefixWord != null && prefixWord.equals(field.getText())) {
			status.setText(I18n.fmt("tpl.replace_word", prefixWord) + "   ·   " + I18n.t("tpl.hints_browse"));
		} else {
			status.setText(I18n.t("tpl.hints_browse"));
		}
	}

	private void flash(String message, Color color) {
		status.setForeground(ToolStyle.asText(color));
		status.setText(message);
		statusTimer.restart();
	}

	// ------------------------------------------------------------------ actions

	private void enter() {
		if (mode == Mode.SAVE) {
			commitSave();
		} else if (mode == Mode.RENAME) {
			commitRename();
		} else if (list.getSelectedValue() != null) {
			insert(list.getSelectedValue());
		}
	}

	private void escape() {
		if (mode == Mode.BROWSE || (mode == Mode.SAVE && openedToSave)) {
			dispose();
			return;
		}
		backToBrowse(null);
	}

	private void backToBrowse(Template toSelect) {
		mode = Mode.BROWSE;
		renaming = null;
		pendingOverwrite = null;
		field.putClientProperty("JTextField.placeholderText", I18n.t("tpl.search"));
		all = library.list();
		setField(browseQuery);
		select(toSelect);
		updatePreview();
		showHints();
	}

	void insert(Entry entry) {
		if (!area.isEditable() || !area.isEnabled()) {
			flash(I18n.t("tpl.read_only"), ToolStyle.RED);
			return;
		}
		String text;
		try {
			text = library.read(entry.template);
		} catch (Exception e) {
			logger.error("Can't read the template " + entry.template.file, e);
			flash(I18n.fmt("tpl.error", e.getMessage()), ToolStyle.RED);
			return;
		}
		int start = area.getSelectionStart();
		int end = area.getSelectionEnd();
		String wrapped = selection;
		if (prefixWord != null && prefixWord.equals(field.getText()) && start == end) {
			start = end - prefixWord.length();
			wrapped = "";
		}
		TemplateExpander.Result result = TemplateExpander.expand(text, new TemplateExpander.Context()
				.selection(wrapped)
				.clipboard(ToolStyle::clipboardText)
				.fileName(fileName)
				.indent(TemplateExpander.indentBefore(lineBefore(start))));
		library.touch(entry.template);
		dispose();
		area.beginAtomicEdit();
		try {
			area.replaceRange(result.text, start, end);
		} finally {
			area.endAtomicEdit();
		}
		area.setCaretPosition(Math.min(area.getDocument().getLength(), start + result.caret));
		area.requestFocusInWindow();
	}

	private void startSave() {
		if (selection.isEmpty()) {
			flash(I18n.t("tpl.no_selection"), ToolStyle.ORANGE);
			return;
		}
		if (mode == Mode.BROWSE) {
			browseQuery = field.getText();
		}
		mode = Mode.SAVE;
		pendingOverwrite = null;
		field.putClientProperty("JTextField.placeholderText", I18n.t("tpl.name"));
		setField(suggestedName(selection));
		field.selectAll();
		previewTitle.setText(I18n.t("tpl.new_from_selection") + "  ·  " + I18n.fmt("tpl.lines", lines(selection)));
		setPreview(selection);
		showHints();
		field.requestFocusInWindow();
	}

	private void commitSave() {
		File target = library.fileFor(field.getText());
		if (target == null) {
			flash(I18n.t("tpl.invalid_name"), ToolStyle.RED);
			return;
		}
		if (target.exists() && !target.getName().equalsIgnoreCase(pendingOverwrite)) {
			pendingOverwrite = target.getName();
			flash(I18n.fmt("tpl.exists", target.getName()), ToolStyle.ORANGE);
			return;
		}
		try {
			Template saved = library.save(target, selection);
			browseQuery = "";
			backToBrowse(saved);
			flash(I18n.fmt("tpl.saved", saved.fileName()), ToolStyle.GREEN);
			if (openedToSave) {
				Timer close = new Timer(900, e -> dispose());
				close.setRepeats(false);
				close.start();
			}
		} catch (Exception e) {
			logger.error("Can't write the template " + target, e);
			flash(I18n.fmt("tpl.error", e.getMessage()), ToolStyle.RED);
		}
	}

	private void startRename() {
		Entry entry = list.getSelectedValue();
		if (entry == null || mode != Mode.BROWSE) {
			return;
		}
		browseQuery = field.getText();
		mode = Mode.RENAME;
		renaming = entry.template;
		field.putClientProperty("JTextField.placeholderText", I18n.t("tpl.rename"));
		setField(renaming.fileName());
		field.select(0, renaming.name.length());
		showHints();
	}

	private void commitRename() {
		File target = library.fileFor(field.getText());
		if (target == null) {
			flash(I18n.t("tpl.invalid_name"), ToolStyle.RED);
			return;
		}
		if (target.getName().equals(renaming.fileName())) {
			backToBrowse(renaming);
			return;
		}
		if (target.exists() && !target.getName().equalsIgnoreCase(renaming.fileName())) {
			flash(I18n.fmt("tpl.rename_exists", target.getName()), ToolStyle.RED);
			return;
		}
		try {
			Template renamed = library.rename(renaming, target);
			backToBrowse(renamed);
			flash(I18n.fmt("tpl.renamed", renamed.fileName()), ToolStyle.GREEN);
		} catch (Exception e) {
			logger.error("Can't rename the template " + renaming.file, e);
			flash(I18n.fmt("tpl.error", e.getMessage()), ToolStyle.RED);
		}
	}

	private void deleteSelected() {
		Entry entry = list.getSelectedValue();
		if (entry == null || mode != Mode.BROWSE) {
			return;
		}
		long now = System.currentTimeMillis();
		if (pendingDelete == null || !pendingDelete.file.equals(entry.template.file) || now - pendingDeleteAt > DELETE_CONFIRM_MILLIS) {
			pendingDelete = entry.template;
			pendingDeleteAt = now;
			flash(I18n.fmt("tpl.confirm_delete", entry.template.fileName()), ToolStyle.ORANGE);
			return;
		}
		pendingDelete = null;
		try {
			int index = list.getSelectedIndex();
			library.delete(entry.template);
			all = library.list();
			refilter();
			if (!model.isEmpty()) {
				list.setSelectedIndex(Math.min(index, model.size() - 1));
			}
			flash(I18n.fmt("tpl.deleted", entry.template.fileName()), ToolStyle.GREEN);
		} catch (Exception e) {
			logger.error("Can't delete the template " + entry.template.file, e);
			flash(I18n.fmt("tpl.error", e.getMessage()), ToolStyle.RED);
		}
	}

	private void editSelected() {
		Entry entry = list.getSelectedValue();
		if (entry == null || editor == null || mode != Mode.BROWSE) {
			return;
		}
		dispose();
		editor.accept(entry.template.file);
	}

	private void importFile() {
		if (mode != Mode.BROWSE) {
			return;
		}
		busy = true;
		try {
			NativeFileChooser chooser = new NativeFileChooser();
			chooser.setDialogTitle(I18n.t("tpl.btn_import"));
			if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION && chooser.getSelectedFile() != null) {
				Template imported = library.importFile(chooser.getSelectedFile());
				all = library.list();
				setField("");
				select(imported);
				flash(I18n.fmt("tpl.imported", imported.fileName()), ToolStyle.GREEN);
			}
		} catch (Exception e) {
			logger.error("Can't import the template", e);
			flash(I18n.fmt("tpl.error", e.getMessage()), ToolStyle.RED);
		} finally {
			SwingUtilities.invokeLater(() -> {
				busy = false;
				if (isDisplayable()) {
					toFront();
					field.requestFocusInWindow();
				}
			});
		}
	}

	private void openFolder() {
		File folder = library.getFolder();
		folder.mkdirs();
		dispose();
		new Thread(() -> GuiUtils.openInFileSystem(folder), "TemplatesFolder").start();
	}

	private void showItemMenu(MouseEvent e) {
		if (mode != Mode.BROWSE) {
			return;
		}
		JPopupMenu menu = new JPopupMenu();
		menu.add(item("tpl.insert", null, () -> insert(list.getSelectedValue())));
		menu.add(item("tpl.edit_item", ToolIcons.Kind.PENCIL, this::editSelected));
		menu.add(item("tpl.rename_item", null, this::startRename));
		menu.addSeparator();
		menu.add(item("tpl.delete_item", ToolIcons.Kind.TRASH, () -> {
			deleteSelected();
			if (pendingDelete != null) {
				deleteSelected();
			}
		}));
		menu.show(list, e.getX(), e.getY());
	}

	private JMenuItem item(String id, ToolIcons.Kind icon, Runnable action) {
		JMenuItem item = new JMenuItem(I18n.t(id));
		if (icon != null) {
			item.setIcon(ToolIcons.of(icon, 16));
		}
		item.addActionListener(e -> {
			action.run();
			field.requestFocusInWindow();
		});
		return item;
	}

	@Override
	public void dispose() {
		statusTimer.stop();
		if (current == this) {
			current = null;
		}
		super.dispose();
		if (area.isShowing()) {
			area.requestFocusInWindow();
		}
	}

	// ------------------------------------------------------------------ geometry

	private void placeNearCaret() {
		float scale = ToolStyle.font(0f, Font.PLAIN).getSize2D() / 13f;
		Rectangle caret = caretOnScreen();
		Rectangle screen = usableScreen(new Point(caret.x, caret.y));
		int width = Math.min(Math.round(760 * scale), screen.width * 9 / 10);
		int height = Math.min(Math.round(420 * scale), screen.height * 8 / 10);
		setSize(new Dimension(width, height));

		int x = caret.x - Math.round(24 * scale);
		int y = caret.y + caret.height + 4;
		if (y + height > screen.y + screen.height) {
			y = caret.y - height - 4;
		}
		x = Math.max(screen.x, Math.min(x, screen.x + screen.width - width));
		y = Math.max(screen.y, Math.min(y, screen.y + screen.height - height));
		setLocation(x, y);
	}

	/** Caret line on screen, or the top of the visible text when the caret is scrolled away */
	private Rectangle caretOnScreen() {
		Rectangle visible = area.getVisibleRect();
		Rectangle caret = null;
		try {
			caret = area.modelToView(area.getSelectionStart());
		} catch (BadLocationException | RuntimeException e) {
			// fall back to the visible area
		}
		if (caret == null || !visible.intersects(new Rectangle(caret.x, caret.y, Math.max(1, caret.width), Math.max(1, caret.height)))) {
			caret = new Rectangle(visible.x + visible.width / 4, visible.y + 20, 1, 20);
		}
		Point point = new Point(caret.x, caret.y);
		SwingUtilities.convertPointToScreen(point, area);
		return new Rectangle(point.x, point.y, caret.width, caret.height);
	}

	private Rectangle usableScreen(Point point) {
		for (GraphicsDevice device : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices()) {
			GraphicsConfiguration configuration = device.getDefaultConfiguration();
			Rectangle bounds = configuration.getBounds();
			if (bounds.contains(point)) {
				Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(configuration);
				return new Rectangle(bounds.x + insets.left, bounds.y + insets.top,
						bounds.width - insets.left - insets.right, bounds.height - insets.top - insets.bottom);
			}
		}
		Window owner = getOwner();
		return owner != null ? owner.getGraphicsConfiguration().getBounds() : new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
	}

	// ------------------------------------------------------------------ text helpers

	/** Word just before the caret when some template name matches it: typing "html" then Ctrl+T filters and replaces it */
	private String matchingWordBeforeCaret() {
		if (!selection.isEmpty()) {
			return null;
		}
		int caret = area.getCaretPosition();
		String before = lineBefore(caret);
		int start = before.length();
		while (start > 0 && isWordChar(before.charAt(start - 1))) {
			start--;
		}
		String word = before.substring(start);
		if (word.length() < 2) {
			return null;
		}
		try {
			if (caret < area.getDocument().getLength() && isWordChar(area.getText(caret, 1).charAt(0))) {
				return null;
			}
		} catch (BadLocationException e) {
			return null;
		}
		for (Template template : all) {
			if (TemplateMatcher.score(word, template.name, null) != TemplateMatcher.NO_MATCH) {
				return word;
			}
		}
		return null;
	}

	private String lineBefore(int offset) {
		try {
			int lineStart = area.getLineStartOffset(area.getLineOfOffset(offset));
			return area.getText(lineStart, offset - lineStart);
		} catch (BadLocationException e) {
			return "";
		}
	}

	private static boolean isWordChar(char c) {
		return Character.isLetterOrDigit(c) || c == '_' || c == '-';
	}

	static String suggestedName(String text) {
		for (String line : text.split("\n")) {
			StringBuilder name = new StringBuilder();
			for (char c : line.trim().toCharArray()) {
				if (Character.isLetterOrDigit(c) || c == ' ' || c == '-' || c == '_') {
					name.append(c);
				} else if (name.length() > 0 && name.charAt(name.length() - 1) != ' ') {
					name.append(' ');
				}
				if (name.length() >= 40) {
					break;
				}
			}
			String clean = name.toString().trim().replaceAll("\\s+", " ");
			if (clean.length() >= 2) {
				return clean;
			}
		}
		return I18n.t("editor.new_template");
	}

	static String firstLine(String text) {
		for (String line : text.split("\n")) {
			String clean = line.trim();
			if (!clean.isEmpty()) {
				return clean.length() > 120 ? clean.substring(0, 120) : clean;
			}
		}
		return "";
	}

	private static int lines(String text) {
		if (text.isEmpty()) {
			return 0;
		}
		int lines = 1;
		for (int i = 0; i < text.length(); i++) {
			if (text.charAt(i) == '\n' && i < text.length() - 1) {
				lines++;
			}
		}
		return lines;
	}

	// ------------------------------------------------------------------ list cell

	private final class EntryRenderer extends JPanel implements ListCellRenderer<Entry> {
		private static final long serialVersionUID = 1L;
		private final JLabel name = new JLabel();
		private final JLabel extension = new JLabel();
		private final JLabel line = new JLabel();

		EntryRenderer() {
			super(new MigLayout("insets 5 10 5 10, gap 8 1, wrap 2", "[grow,fill][right]", "[][]"));
			name.setFont(ToolStyle.font(1f, Font.PLAIN));
			extension.setFont(ToolStyle.font(-2f, Font.BOLD));
			line.setFont(ToolStyle.mono(-2f));
			line.putClientProperty("html.disable", Boolean.TRUE); // the first line of a web page is code to show, not a page to draw
			add(name, "wmin 0");
			add(extension);
			add(line, "span 2, wmin 0");
		}

		@Override
		public Component getListCellRendererComponent(JList<? extends Entry> list, Entry entry, int index, boolean selected, boolean focused) {
			Color background = selected ? list.getSelectionBackground() : list.getBackground();
			Color foreground = selected ? list.getSelectionForeground() : list.getForeground();
			Color muted = selected ? ToolStyle.blend(foreground, background, 0.3f) : ToolStyle.muted();
			setBackground(background);
			name.setForeground(foreground);
			extension.setForeground(muted);
			line.setForeground(muted);

			String query = mode == Mode.BROWSE || mode == Mode.SAVE ? field.getText() : "";
			name.setText(highlighted(entry.template.name, query, selected ? foreground : accent()));
			extension.setText(entry.template.extension.toUpperCase());
			line.setText(entry.firstLine.isEmpty() ? " " : entry.firstLine);
			setToolTipText(entry.template.fileName());
			return this;
		}

		private Color accent() {
			return ToolStyle.isDark() ? ToolStyle.blend(ToolStyle.BLUE, Color.WHITE, 0.35f) : ToolStyle.BLUE;
		}
	}

	/** Name with the matched characters in bold and accent color (plain text when nothing matches: keeps the ellipsis) */
	static String highlighted(String name, String query, Color color) {
		boolean[] marks = TemplateMatcher.highlights(query == null ? "" : query, name);
		boolean any = false;
		for (boolean mark : marks) {
			any |= mark;
		}
		if (!any) {
			return name;
		}
		String hex = String.format("#%02x%02x%02x", color.getRed(), color.getGreen(), color.getBlue());
		StringBuilder html = new StringBuilder("<html><nobr>");
		boolean open = false;
		for (int i = 0; i < name.length(); i++) {
			if (marks[i] && !open) {
				html.append("<b><font color='").append(hex).append("'>");
				open = true;
			} else if (!marks[i] && open) {
				html.append("</font></b>");
				open = false;
			}
			html.append(escape(name.charAt(i)));
		}
		if (open) {
			html.append("</font></b>");
		}
		return html.append("</nobr></html>").toString();
	}

	private static String escape(char c) {
		switch (c) {
		case '<':
			return "&lt;";
		case '>':
			return "&gt;";
		case '&':
			return "&amp;";
		default:
			return String.valueOf(c);
		}
	}
}
