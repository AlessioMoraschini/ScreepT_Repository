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
package screept.gui.utils.texteditor;

import maingUI.AppContext;
import java.awt.event.MouseWheelListener;

import javax.swing.JTextArea;
import javax.swing.text.JTextComponent;

import org.apache.log4j.Logger;

import gui.texteditor.commons.om.SupportedFileTextEditor;
import gui.texteditor.commons.om.TabTextEditorObject;
import gui.texteditor.commons.tabbededitor.CustomTabbedEditor;
import gui.texteditor.commons.tabbededitor.ITabbedEditorOwner;
import gui.texteditor.commons.utils.panels.MapTextAreaPanel;
import gui.texteditor.commons.utils.panels.arch.PanelType;
import initializer.configs.impl.om.TextEditorOption;
import maingUI.MainGUI;
import screept.gui.panels.TextEditor;
import various.common.light.om.ICommonShortcuts;

public class TabbedEditorOwnerScreepT implements ITabbedEditorOwner{
	
	// TabbedEditorOwnerScreepT logger creation
	static Logger logger = Logger.getLogger(TabbedEditorOwnerScreepT.class);

	public TextEditor textEditor;
	public TextEditorUtils txtUtils;
	
	/** The editor (main or second panel) whose tabs this owner is asked about */
	private CustomTabbedEditor editor;

	public TabbedEditorOwnerScreepT(TextEditor textEditorReference) {
		textEditor = textEditorReference;
		txtUtils = textEditor.textEditorUtils;
	}
	
	@Override
	public void doAfterFileLoad() {
//		txtUtils.applySelectedTheme();
		txtUtils.refreshMessageAndTabTooltip("[File loaded]");
		textEditor.openedByUser(textEditor.getCurrentTabEditor().loadedTabObj.loadedFile);
	}

	@Override
	public void doAfterApplyingStyleToTabs() {
		txtUtils.resetDividerColor();
	}

	@Override
	public JTextComponent getNewFileStringTarget() {
		if(textEditor != null && textEditor.footerPanel != null && textEditor.footerPanel.lblCurrentFile != null) {
			return textEditor.footerPanel.lblCurrentFile;
		}else {
			logger.warn("\n\n => Cannot getStringTarget JText component cause something in (textEditor.footerPanel.lblCurrentFile) is null: \n\n");
			return new JTextComponent() {private static final long serialVersionUID = 4758186686168361742L;};
		}
	}

	@Override
	public java.util.List<gui.texteditor.commons.tabbededitor.CustomTabbedEditor> getAllEditors() {
		return textEditor.tabbedEditorsList;
	}

	@Override
	public void activateEditor(gui.texteditor.commons.tabbededitor.CustomTabbedEditor editor) {
		textEditor.tabSplit.activate(editor);
	}

	@Override
	public boolean onTabDrag(gui.texteditor.commons.tabbededitor.CustomTabbedEditor source, int tabIndex, java.awt.Point screenPoint) {
		return textEditor.tabSplit != null && textEditor.tabSplit.onDrag(source, tabIndex, screenPoint);
	}

	@Override
	public boolean onTabDrop(gui.texteditor.commons.tabbededitor.CustomTabbedEditor source, int tabIndex, java.awt.Point screenPoint) {
		return textEditor.tabSplit != null && textEditor.tabSplit.onDrop(source, tabIndex, screenPoint);
	}

	@Override
	public void onTabDragEnd() {
		if (textEditor.tabSplit != null) {
			textEditor.tabSplit.onDragEnd();
		}
	}

	@Override
	public void onLastTabClosed(gui.texteditor.commons.tabbededitor.CustomTabbedEditor editor) {
		if (textEditor.tabSplit != null) {
			textEditor.tabSplit.onLastTabClosed(editor);
		}
	}

	private EncryptedFilesScreepT encryptedFiles;

	/** Encrypted text files (Crypter format) open decrypted in memory and are encrypted again at every save */
	@Override
	public EncryptedFilesScreepT getEncryptedFileSupport() {
		if (encryptedFiles == null) {
			encryptedFiles = new EncryptedFilesScreepT(textEditor.parentFrame, () -> textEditor.isPreloading);
		}
		return encryptedFiles;
	}

	@Override
	public void onTabSelected(TabTextEditorObject tab) {
		if (tab != null && tab.loadedFile != null && !textEditor.isPreloading) {
			String name = tab.loadedFile.getName().toLowerCase();
			if (name.endsWith(".log")) {
				screept.gui.hints.HintCenter.used("file.log");
			} else if (gui.texteditor.commons.format.DataCheck.supports(name.substring(name.lastIndexOf('.') + 1))) {
				screept.gui.hints.HintCenter.used("file.data");
			}
		}
		// a tab added in the background is not the one in front
		if (textEditor.structurePane != null && textEditor.getCurrentTabEditor().loadedTabObj == tab) {
			textEditor.structurePane.onTab(tab);
		}
		if (textEditor.subHeaderPanel != null) {
			textEditor.subHeaderPanel.applyTabKind(screept.gui.panels.subpanels.texteditor.TabTools.of(tab));
			textEditor.subHeaderPanel.applyFullscreenAvailable(tab != null && tab.supportsFullscreen());
			textEditor.subHeaderPanel.applyCompareAvailable(tab);
			if (textEditor.headerPanel != null) {
				textEditor.headerPanel.refreshEncryptionState(tab);
			}
			// the toggle shows the tail state of the tab in front, in whichever panel it is
			javax.swing.SwingUtilities.invokeLater(textEditor.subHeaderPanel::syncTailToggle);
		}
	}

	@Override
	public void doAfterTabRefresh() {
		// create lazy refs for common used objects during current check
		TextEditorOption txtOpt = textEditor.currentConfiguration.getTextEditorOpt();
		TabTextEditorObject loadedTabObj = textEditor.getCurrentTabEditor().loadedTabObj;
		
		// a viewer (pdf, image...) shows no text: the settings of the text area are not applied for it (they are, when a text tab comes back)
		boolean textTab = loadedTabObj == null || !loadedTabObj.isEmbeddedViewer();

		if (!textEditor.isPreloading) {
			
			// Most heavy operation, reloads current textarea based on current settings
			if (textTab) {
				txtUtils.applyCurrentGraphicsTextArea(loadedTabObj.textArea, false);
			}
			
			// Update load target textArea into search/replace/gotoline dialogs eventually opened
			txtUtils.refreshTxtAreaReference();
			
			// Resize container to fit well into actual size
			txtUtils.resizeFrameToDefault(textEditor.mainApplication);
			
			// Refresh tree if needed based on current options selected
			if (txtOpt.fileTreeActive) {
				txtUtils.refreshTree(textEditor.getCurrentTabEditor().loadedTabObj.loadedFile, false);
			}
			
			// Update eventually opened file properties frames
			if (textEditor.subHeaderPanel.propertiesFrame != null) {
				if (loadedTabObj != null && loadedTabObj.loadedFile != null && loadedTabObj.loadedFile.exists()) {
					textEditor.subHeaderPanel.propertiesFrame.refreshValues(loadedTabObj.loadedFile);
				}
			}
			
			// Sync map if it's active
			if (txtOpt.mapViewActive && txtUtils != null && txtUtils.getTypeOfRightPanel().equals(PanelType.MAP_TXTAREA)) {
//				txtUtils.getTypedIRightPanel();
				((MapTextAreaPanel) textEditor.rightModulePanel).sync();
			}
			
			// Refresh current style from combo only if different from current actually applied to loaded text area tab
			if (textTab) {
				txtUtils.findRightSyntaxFromComboNSelect(loadedTabObj.loadedFile, textEditor.currentConfiguration.getTextEditorOpt().defaultAutoSyntaxSync);
				
				txtUtils.applySelectedTheme(false);
			}
		}
		
		
		// the refresh above may have enabled functions the tab (viewer) does not support
		onTabSelected(loadedTabObj);

		try {
			// Update last opened files to have current on top of last opened
			textEditor.currentConfiguration.getTextEditorOpt().addFileToTopLimitedList(textEditor.getCurrentTabEditor().loadedTabObj.loadedFile, textEditor.currentConfiguration.getTextEditorOpt().lastOpenedFiles, "lastOpenedFiles");
		} catch (Exception e) {
			logger.warn("Cannot select current file between last opened ones");
		}
	}

	/**
	 * If no or OK continue, if cancel turn back
	 * @param index
	 * @return
	 */
	@Override
	public boolean askBeforeRemove(int i) {
		return editor != null ? textEditor.askSave(editor, i) : textEditor.askSave(i);
	}

	@Override
	public void attach(CustomTabbedEditor editor) {
		this.editor = editor;
	}

	@Override
	public boolean getAdditionalConditionBeforeUpdateOnDocumentEvent() {
		return !textEditor.headerPanel.isCrypterOn;
	}

	@Override
	public SupportedFileTextEditor getCurrentSelectedFileType() {
		SupportedFileTextEditor currentRef = (SupportedFileTextEditor) textEditor.subHeaderPanel.comboFileFormat.getSelectedItem();
		currentRef = (currentRef != null)? currentRef : SupportedFileTextEditor.TXT;
		return currentRef;
	}

	@Override
	public MouseWheelListener getMouseWheelTabbedAreaListener() {
		return new TextEditorMouseWheelListener(textEditor);
	}

	@Override
	public boolean isEnabledRefresh() {
		return !textEditor.isPreloading;
	}

	@Override
	public boolean isEnabledAutoFileMonitor() {
		return textEditor.currentConfiguration.getGenOpt().isTxtEditorFileMonitorActive();
	}

	@Override
	public void doAdditionalStuffOnDocMouseReleased(JTextArea target) {
		try {
			txtUtils.syncMiniTextAreaContent();
		} catch (Exception e) {
			logger.error("Error trying to sync text area minimap caret", e);
		}
	}

	@Override
	public void doAdditionalStuffOnDocMousePressed(JTextArea target) {
		// FOR NOW DO NOTHING
	}

	@Override
	public ICommonShortcuts getShortcutManager() {
		return textEditor.shortcutsListener;
	}

	@Override
	public void resyncAddedPanelLight() {
		if (txtUtils.getTypeOfRightPanel().equals(PanelType.MAP_TXTAREA) && textEditor.currentConfiguration.getTextEditorOpt().mapViewActive) {
			((MapTextAreaPanel) textEditor.rightModulePanel).syncLight();
		} 
	}

	@Override
	public void forceUnrecognizedFileType() {
		textEditor.subHeaderPanel.comboFileFormat.setSelectedItem(SupportedFileTextEditor.TXT);
//		textEditor.subHeaderPanel.comboStylesScheme.setSelectedIndex(textEditor.subHeaderPanel.comboStylesScheme.getItemCount()-1);
	}

	@Override
	public boolean isSpeechAvailable() {
		return screept.gui.speech.SpeechBar.isAvailable();
	}

	@Override
	public void readAloud(TabTextEditorObject tab) {
		textEditor.speechBar.toggleReading(tab.textArea);
	}

	@Override
	public void dictate(TabTextEditorObject tab) {
		textEditor.speechBar.toggleDictation(tab.textArea);
	}

	@Override
	public void openColorPicker() {
		AppContext.live().app().menu.getMntmColorPicker().doClick(0);
	}

}
