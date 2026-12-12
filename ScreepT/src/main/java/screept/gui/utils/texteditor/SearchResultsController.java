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
package screept.gui.utils.texteditor;

import java.awt.CardLayout;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rtextarea.SearchContext;

import com.formdev.flatlaf.util.UIScale;
import org.fife.ui.rtextarea.SearchEngine;

import gui.texteditor.commons.findresults.FindResultsModel;
import gui.texteditor.commons.findresults.FindResultsPanel;
import gui.texteditor.commons.findresults.TextFinder;
import gui.texteditor.commons.om.TabTextEditorObject;
import gui.texteditor.commons.tabbededitor.CustomTabbedEditor;
import resources.GeneralConfig;
import screept.gui.panels.TextEditor;
import various.common.light.gui.RXTextUtilities;
import various.common.light.i18n.I18n;

/**
 * The results of "Search and Replace in Current File", in the bottom slot of the text editor: it holds the console and the
 * results one over the other. It searches the current tab or every text tab, and a click on a match goes to it.
 */
public class SearchResultsController {

	private static final String CONSOLE = "console";
	private static final String RESULTS = "results";

	/** A searched tab: the tab itself, it can move between the two panels */
	private static final class Target {
		final TabTextEditorObject tab;

		Target(TabTextEditorObject tab) {
			this.tab = tab;
		}
	}

	private final TextEditor textEditor;
	private final CardLayout cards = new CardLayout();
	private final JPanel holder = new JPanel(cards);
	private FindResultsPanel panel;
	private boolean showing;
	private boolean consoleWasOpen;

	public SearchResultsController(TextEditor textEditor) {
		this.textEditor = textEditor;
	}

	/** The component for the bottom slot: the console, with the results over it when asked */
	public JComponent wrap(JComponent console) {
		holder.add(console, CONSOLE);
		return holder;
	}

	public boolean isShowing() {
		return showing;
	}

	public FindResultsPanel panel() {
		return panel;
	}

	public void show(SearchContext context, boolean allDocuments) {
		if (panel == null) {
			panel = new FindResultsPanel(this::open, this::close);
			holder.add(panel, RESULTS);
		}
		RSyntaxTextArea current = textEditor.getCurrentTabEditor().loadedTabObj.textArea;
		panel.setResultsFont(current.getFont());
		if (!showing) {
			consoleWasOpen = textEditor.subHeaderPanel.toggleBtnConsole.isSelected();
			showing = true;
			cards.show(holder, RESULTS);
			textEditor.subHeaderPanel.toggleBtnConsole.setSelected(false);
			textEditor.subHeaderPanel.toggleBtnConsole.setBackground(GeneralConfig.BUTTON_BCKG_COLOR_TXT_EDITOR);
		}
		holder.setVisible(true);
		if (!textEditor.textEditorUtils.isBottomDividerActive()) {
			double ratio = textEditor.currentConfiguration.getTextEditorOpt().dividerBottomPosRatio;
			textEditor.splitPaneVerticalAllAndBottomToggle.setDividerLocation(ratio > 0 && ratio < 0.9 ? ratio : 0.65);
		}
		ensureRoom();
		panel.search(sources(allDocuments), TextFinder.toPattern(context), TextFinder.checksWords(context), context.getSearchFor());
	}

	/** The height chosen for the console can be too little to read the results: at least some rows are given to them */
	void ensureRoom() {
		JSplitPane split = textEditor.splitPaneVerticalAllAndBottomToggle;
		int height = split.getHeight();
		int wanted = Math.min(height / 2, Math.max(UIScale.scale(230), height / 3));
		if (height > 0 && height - split.getDividerLocation() - split.getDividerSize() < wanted) {
			split.setDividerLocation(height - wanted - split.getDividerSize());
		}
	}

	/** The console takes the slot back (the caller decides whether the slot stays open) */
	public void release() {
		if (showing) {
			showing = false;
			panel.clear();
			cards.show(holder, CONSOLE);
		}
	}

	/** Closed by its button: the slot goes back to how it was */
	public void close() {
		release();
		textEditor.textEditorUtils.setBottomDividerActive(consoleWasOpen, false);
	}

	private List<FindResultsPanel.Source> sources(boolean allDocuments) {
		List<FindResultsPanel.Source> sources = new ArrayList<FindResultsPanel.Source>();
		CustomTabbedEditor current = textEditor.getCurrentTabEditor();
		for (CustomTabbedEditor editor : textEditor.tabbedEditorsList) {
			if (!allDocuments && editor != current) {
				continue;
			}
			List<TabTextEditorObject> tabs = editor.loadedList.getList();
			for (int i = 0; i < tabs.size(); i++) {
				TabTextEditorObject tab = tabs.get(i);
				if ((allDocuments || tab == editor.loadedTabObj) && !tab.isEmbeddedViewer()) {
					FindResultsPanel.Source source = source(editor, tab, i);
					if (source != null) {
						sources.add(source);
					}
				}
			}
		}
		return sources;
	}

	/** The text of a tab; for a tab not loaded yet it is read from the file, without loading the tab */
	private static FindResultsPanel.Source source(CustomTabbedEditor editor, TabTextEditorObject tab, int index) {
		File file = tab.loadedFile;
		String title = file != null ? file.getName() + "  -  " + file.getParent() : editor.mainTabList.getTitleAt(index);
		if (tab.isLazyPending()) {
			// images, viewer tabs and encrypted files have no text of their own to search
			if (file == null || !file.isFile() || tab.viewerId != null || editor.isImageFileSupported(file)
					|| editor.isEncryptedFile(file)) {
				return null;
			}
			return new FindResultsPanel.Source(new Target(tab), title,
					() -> read(file, tab.forcedEncoding != null ? tab.forcedEncoding : editor.encodingFor(file)));
		}
		String text = tab.textArea.getText();
		return new FindResultsPanel.Source(new Target(tab), title, () -> text);
	}

	/** As the editor loads a file: every line ends with \n, so the positions are the ones of the loaded tab */
	private static String read(File file, String encoding) throws IOException {
		StringBuilder text = new StringBuilder((int) Math.min(file.length(), Integer.MAX_VALUE - 16));
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), encoding))) {
			String line;
			while ((line = reader.readLine()) != null) {
				text.append(line).append('\n');
			}
		}
		return text.toString();
	}

	/** Goes to a match: its tab comes to front and the match is selected */
	private void open(FindResultsModel.Group group, int match) {
		TabTextEditorObject tab = ((Target) group.key).tab;
		for (int i = 0; i < textEditor.tabbedEditorsList.size(); i++) {
			CustomTabbedEditor editor = textEditor.tabbedEditorsList.get(i);
			int index = editor.indexOfTab(tab);
			if (index < 0) {
				continue;
			}
			boolean otherPanel = textEditor.currentTabbedEditorSelected != i;
			textEditor.currentTabbedEditorSelected = i;
			editor.loadLazyContent(index);
			if (editor.mainTabList.getSelectedIndex() != index) {
				editor.mainTabList.setSelectedIndex(index);
			}
			editor.loadedTabObj = tab;
			if (otherPanel) {
				editor.tabRefreshAfterUpdate();
			}
			// after what the tab switch queued
			SwingUtilities.invokeLater(() -> select(tab.textArea, group, match));
			return;
		}
		panel.message(I18n.t("find.results_closed"));
	}

	private void select(RSyntaxTextArea area, FindResultsModel.Group group, int match) {
		int start = group.start(match);
		int end = group.end(match);
		try {
			if (end <= area.getDocument().getLength() && area.getDocument().getText(start, end - start).equals(group.matched(match))) {
				area.select(start, end);
			} else {
				// edited after the search: the line is the best guess
				area.setCaretPosition(area.getLineStartOffset(Math.min(group.line(match), area.getLineCount() - 1)));
				panel.message(I18n.t("find.results_outdated"));
			}
			RXTextUtilities.centerLineFullInScrollPane(area);
			area.requestFocusInWindow();
		} catch (BadLocationException e) {
			panel.message(I18n.t("find.results_outdated"));
		}
	}
}
