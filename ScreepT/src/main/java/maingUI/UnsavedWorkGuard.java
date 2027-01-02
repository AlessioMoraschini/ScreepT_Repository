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
package maingUI;

import various.common.light.i18n.I18n;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import gui.texteditor.commons.om.TabTextEditorObject;
import gui.texteditor.commons.tabbededitor.CustomTabbedEditor;
import initializer.configs.impl.om.TextEditorOption;
import screept.gui.panels.TextEditor;
import screept.gui.utils.texteditor.DraftFiles;
import various.common.light.utility.log.SafeLogger;

/**
 * Asks the user what to do with text editor tabs that have unsaved changes.
 */
public final class UnsavedWorkGuard {

	private static final SafeLogger logger = new SafeLogger(UnsavedWorkGuard.class);

	/** Application state; package tests may swap it for a fake */
	static AppContext ctx = AppContext.live();

	private UnsavedWorkGuard() {
	}

	/** A tab without file and without text is the empty one every new editor starts with: it is not work to keep */
	static boolean hasText(TabTextEditorObject tab) {
		return tab.textArea != null && !tab.textArea.getText().isEmpty();
	}

	/** @param kept the text was written in its temporary file, opened again at the next start */
	static boolean mustAsk(TabTextEditorObject tab, boolean kept) {
		return mustAsk(tab.unsaved, tab.loadedFile, tab.tempFile, hasText(tab), kept);
	}

	static boolean mustAsk(boolean unsaved, File file, File tempFile, boolean hasText, boolean kept) {
		return unsaved && (file != null || !kept && (tempFile != null || hasText));
	}

	/** The tabs of every panel of the file editor (a second panel can be open beside the first) */
	static List<TabTextEditorObject> allTabs() {
		return allTabs(ctx.textEditor());
	}

	static List<TabTextEditorObject> allTabs(TextEditor editor) {
		List<TabTextEditorObject> all = new ArrayList<>();
		for (CustomTabbedEditor panel : editor.tabbedEditorsList) {
			all.addAll(panel.loadedList.getList());
		}
		return all;
	}

	/** @return false if the user does not want to exit any more */
	public static boolean askUnsavedTextFiles() {

		TextEditor initTxtWriter = ctx.textEditor();
		if (initTxtWriter == null || initTxtWriter.getCurrentTabEditor() == null) {
			return true;
		}

		TextEditorOption txtOpt = ctx.config().getTextEditorOpt();

		CustomTabbedEditor currentTabEditor = initTxtWriter.getCurrentTabEditor();

		// integrated viewers (image studio...) with edits not saved: they ask by themselves
		for (TabTextEditorObject viewerTab : allTabs()) {
			if (viewerTab.isEmbeddedViewer() && viewerTab.viewer.isModified() && !viewerTab.viewer.confirmClose(currentTabEditor.mainTabList)) {
				return false;
			}
		}

		boolean askCondition = false;
		boolean atLeastOneTemp = false;
		List<File> tempFiles = new ArrayList<>();
		List<TabTextEditorObject> oldDrafts = new ArrayList<>();
		List<TabTextEditorObject> drafts = new ArrayList<>();

		for (TabTextEditorObject tabElement : allTabs()) {
			boolean isDraft = false;
			if (tabElement.loadedFile == null) {
				atLeastOneTemp = true;
				isDraft = txtOpt.autosaveTempFiles && tabElement.unsaved && hasText(tabElement);
				try {
					if(isDraft) {
						tempFiles.add(tabElement.saveTempFile());
						drafts.add(tabElement);
						logger.debug("Temp file saved: " + tabElement.tempFile);
					}
				} catch (IOException e) {
					logger.error("can't add to tempFiles : " + tabElement.tempFile, e);
				}
			}
			if (!isDraft && tabElement.tempFile != null) {
				oldDrafts.add(tabElement);
			}
		}

		// before the question: drafts that the next start would not find are not kept, whatever is on the disk
		boolean listed = DraftFiles.remember(ctx.config(), tempFiles, draftsOf(allTabs()));
		if (!listed && !tempFiles.isEmpty()) {
			logger.error("The next start will not open these drafts: " + tempFiles);
		}
		if (listed) {
			drafts.forEach(TabTextEditorObject::deleteReplacedTempFile);
		}
		for (TabTextEditorObject tabElement : allTabs()) {
			boolean emptied = tabElement.loadedFile == null && txtOpt.autosaveTempFiles && !hasText(tabElement);
			askCondition |= mustAsk(tabElement, emptied || listed && drafts.contains(tabElement));
		}

		Boolean choiceY = ctx.dialogs().askYorNPrecond(
				"Unsaved files",
				"There are some unsaved files in file Editor, do you want to save them?",
				ctx.app().getMainFrame(),
				askCondition
		);

		if(choiceY == null) {
			// cancel -> don't exit
			return false;

		}else if(choiceY) {
			try {
				for (CustomTabbedEditor panel : ctx.textEditor().tabbedEditorsList) {
					panel.saveAllUnsavedExisting();
				}
				for (TabTextEditorObject tabElement : allTabs()) {
					if (tabElement.unsaved && tabElement.loadedFile != null && !tabElement.isEmbeddedViewer()) {
						throw new IOException("Not saved: " + tabElement.loadedFile); // write failed, cancelled, or file no longer there
					}
				}
			} catch (IOException e) {
				logger.error("", e);
				if(!MainGUI.dialogHelper.yesOrNo(I18n.t("app.oooops_an_error_occurred_continue_anyway"))) {
					MainGUI.dialogHelper.error(I18n.t("app.procedure_aborted"), I18n.t("app.procedure_aborted"));
					MainMenuBar.mntmTextEditor.doClick(0);
					return false; // no -> don't exit after error
				}
			}
			if(atLeastOneTemp) {
				MainMenuBar.mntmTextEditor.doClick(0);
				for(TabTextEditorObject tabElement : allTabs()) {
					if(tabElement.unsaved && tabElement.loadedFile == null) {
						for (CustomTabbedEditor panel : ctx.textEditor().tabbedEditorsList) {
							if (panel.loadedList.getList().contains(tabElement)) {
								ctx.textEditor().currentTabbedEditorSelected = ctx.textEditor().tabbedEditorsList.indexOf(panel);
								panel.mainTabList.setSelectedComponent(tabElement.currentScrollPane);
							}
						}
						ctx.textEditor().subHeaderPanel.btnSaveTextFile.requestFocus();
						return false; // don't exit
					}
				}
			}
		}

		// saved in a file, emptied or refused by now: in plain form, they must not stay
		oldDrafts.forEach(TabTextEditorObject::deleteTempFile);
		return true;
	}

	/** Without the ones that another ScreepT wrote meanwhile: they stay in the list */
	private static List<File> draftsOf(List<TabTextEditorObject> tabs) {
		List<File> files = new ArrayList<>();
		for (TabTextEditorObject tab : tabs) {
			files.addAll(tab.ownTempFiles());
		}
		return files;
	}
}
