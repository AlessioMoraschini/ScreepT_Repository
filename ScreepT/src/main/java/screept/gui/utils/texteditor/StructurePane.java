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

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JSplitPane;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

import gui.texteditor.commons.om.TabTextEditorObject;
import gui.texteditor.commons.utils.panels.StructurePanel;
import initializer.configs.impl.INItializer;
import screept.gui.panels.TextEditor;

/**
 * Place of the structure panel, at the right of the tabs and beside the map or the clipboard, never instead of them. When it is on it
 * shows by itself on the files that have a structure and leaves the room to the text on the others.
 */
public final class StructurePane {

	private static final int DEFAULT_WIDTH = 220;
	private static final int MIN_WIDTH = 100;

	private final TextEditor textEditor;
	private final JSplitPane split;
	private final StructurePanel panel;
	/** Asked for with the button on a file without structure: shown empty, until another tab comes in front */
	private boolean askedByUser;
	/** Text area maximized: hidden, the choice of the user stays */
	private boolean suspended;
	private boolean placing;

	public StructurePane(TextEditor textEditor, JComponent tabs) {
		this.textEditor = textEditor;
		panel = new StructurePanel(this::refresh, () -> setActive(false));
		split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, tabs, panel);
		split.setBorder(BorderFactory.createEmptyBorder());
		split.setResizeWeight(1.0);
		split.setContinuousLayout(true);
		split.setOpaque(false);
		panel.setVisible(false);
		split.setDividerSize(0);
		split.addPropertyChangeListener(JSplitPane.DIVIDER_LOCATION_PROPERTY, e -> rememberWidth());
	}

	public JComponent getComponent() {
		return split;
	}

	public boolean isActive() {
		return textEditor.currentConfiguration.getTextEditorOpt().structureViewActive;
	}

	public boolean isShown() {
		return panel.isVisible();
	}

	/** Another tab in front */
	public void onTab(TabTextEditorObject tab) {
		askedByUser = false;
		follow(tab);
	}

	private void follow(TabTextEditorObject tab) {
		boolean text = tab != null && !tab.isEmbeddedViewer();
		panel.attach(text && isActive() && !suspended ? tab.textArea : null);
		refresh();
	}

	/** Toolbar button, menu, Alt+O */
	public void toggle() {
		boolean show = suspended || !isActive(); // hidden by the maximized text: who asks for it wants to see it
		suspended = false;
		setActive(show);
	}

	private void setActive(boolean active) {
		textEditor.currentConfiguration.getTextEditorOpt().structureViewActive = active;
		textEditor.currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "structureViewActive", active);
		if (!active) {
			textEditor.currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "structureWidth",
					textEditor.currentConfiguration.getTextEditorOpt().structureWidth);
		}
		askedByUser = active;
		follow(textEditor.getCurrentTabEditor().loadedTabObj);
	}

	/** Hidden while the text takes the whole window */
	public void setSuspended(boolean suspended) {
		this.suspended = suspended;
		follow(textEditor.getCurrentTabEditor().loadedTabObj);
	}

	private void refresh() {
		if (textEditor.subHeaderPanel != null && textEditor.subHeaderPanel.toggleBtnStructure != null) {
			textEditor.subHeaderPanel.toggleBtnStructure.setSelected(isActive());
		}
		TabTextEditorObject tab = textEditor.getCurrentTabEditor() == null ? null : textEditor.getCurrentTabEditor().loadedTabObj;
		boolean text = tab != null && !tab.isEmbeddedViewer();
		boolean show = isActive() && !suspended && text && (askedByUser || panel.hasStructure());
		if (show == panel.isVisible()) {
			return;
		}
		placing = true;
		panel.setVisible(show);
		split.setDividerSize(show ? UIScale.scale(5) : 0);
		if (show) {
			place();
		}
		split.revalidate();
		// the layout of the split pane moves the divider too: only what the user drags is remembered
		SwingUtilities.invokeLater(() -> {
			if (panel.isVisible()) {
				place();
			}
			placing = false;
		});
	}

	private void place() {
		int total = split.getWidth();
		if (total <= 0) {
			return;
		}
		int saved = textEditor.currentConfiguration.getTextEditorOpt().structureWidth;
		int width = Math.min(saved >= MIN_WIDTH ? saved : UIScale.scale(DEFAULT_WIDTH), total / 2);
		split.setDividerLocation(total - width - split.getDividerSize());
	}

	private void rememberWidth() {
		if (!placing && panel.isVisible() && split.getWidth() > 0) {
			int width = split.getWidth() - split.getDividerLocation() - split.getDividerSize();
			if (width >= MIN_WIDTH) {
				textEditor.currentConfiguration.getTextEditorOpt().structureWidth = width;
			}
		}
	}
}
