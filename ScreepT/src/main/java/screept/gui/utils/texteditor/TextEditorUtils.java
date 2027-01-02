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

import screept.gui.panels.subpanels.texteditor.TextEditorSubHeadButtonsPanel;
import various.common.light.files.om.FileTreeSort;
import maingUI.AppContext;
import various.common.light.i18n.I18n;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Insets;
import java.awt.Rectangle;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JSplitPane;
import javax.swing.JToggleButton;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.apache.commons.io.FilenameUtils;
import org.apache.log4j.Logger;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rtextarea.Gutter;

import gui.commons.dialogutils.JOptionHelperExtended;
import gui.commons.frameutils.frame.panels.ShellReadWritePanel;
import gui.commons.frameutils.utils.GuiUtilsExtended;
import gui.commons.guistyle.GUIStyleSettingsExtended;
import gui.commons.splitpanel.SplitPaneUtils;
import gui.commons.treeutils.TreeUtils;
import gui.commons.treeutils.om.FileNameCellRenderer;
import gui.commons.treeutils.om.FileTreeNamedModel;
import gui.commons.utils.ImageWorkerExtended;
import gui.texteditor.commons.TextEditTooltips;
import gui.texteditor.commons.dialogs.ReplaceDialogFork;
import gui.texteditor.commons.om.SupportedFileTextEditor;
import gui.texteditor.commons.om.TabTextEditorObject;
import gui.texteditor.commons.om.themes.Themes;
import gui.texteditor.commons.om.themes.ThemesWrapper;
import gui.texteditor.commons.tabbededitor.CustomTabbedEditor;
import gui.texteditor.commons.utils.RegexGuard;
import gui.texteditor.commons.utils.RsyntaxUtils;
import gui.texteditor.commons.utils.dialog.ITextAreaDialogs;
import gui.texteditor.commons.utils.dialog.TextAreaDialogs;
import gui.texteditor.commons.utils.panels.ClipboardPanel;
import gui.texteditor.commons.utils.panels.MapTextAreaPanel;
import gui.texteditor.commons.utils.panels.arch.PanelType;
import gui.texteditor.commons.utils.panels.arch.TogglePanelTextArea;
import initializer.configs.impl.om.TextEditorOption;
import maingUI.MainGUI;
import resources.GeneralConfig;
import resources.IconsPathConfigurator;
import screept.gui.panels.CrypterPanel;
import screept.gui.panels.TextEditor;
import screept.gui.utils.tree.crypter.dragndrop.VirtualFileDropPane;
import various.common.light.files.DriveFinder;
import various.common.light.files.FileVarious;
import various.common.light.files.FileWorker;
import various.common.light.files.om.FileNamed;
import various.common.light.gui.ScreepTGuiFactory;
import various.common.light.gui.dialogs.msg.JOptionHelper;
import various.common.light.utility.reflection.ReflectionUtils;
import various.common.light.utility.string.StringWorker;

public class TextEditorUtils {

	// TextFileWriter logger creation
	static Logger logger = Logger.getLogger(TextEditorUtils.class);

	public static File workspaceRoot;

	// reference to main text editor
	public TextEditor currentTextEditor;

	private SupportedFileTextEditor chosenType; // temp variable used in findRightStyleFromComboNSelect()

	public TextAreaDialogs textAreaDialogs;

	static final int LEVEL_ANCESTOR_LABEL_DIR = 1;

	public static final String NO_HIDE_ELEMENT = "NO_HIDE";

	JOptionHelperExtended dialogHelper;

	public File lastValidTreeSelRefreshed;

	private Timer adviceTimer;

	private boolean[] headSubheadFooter;

	private final AppContext ctx;

	public TextEditorUtils(TextEditor currentTextEditor) {
		this(currentTextEditor, AppContext.live());
	}

	/** With an explicit application context (tests can pass a fake) */
	public TextEditorUtils(TextEditor currentTextEditor, AppContext ctx) {
		this.currentTextEditor = currentTextEditor;
		this.textAreaDialogs = new TextAreaDialogs(getDialogManager());
		this.dialogHelper = new JOptionHelperExtended(currentTextEditor);
		this.headSubheadFooter = getHeadSubheadFooterOld();
		this.ctx = ctx;
	}

	private boolean[] getHeadSubheadFooterOld() {
		return new boolean[] {
				currentTextEditor.currentConfiguration.getTextEditorOpt().isHeaderVisible(),
				currentTextEditor.currentConfiguration.getTextEditorOpt().isSubHeaderVisible(),
				currentTextEditor.currentConfiguration.getTextEditorOpt().isFooterVisible()
		};
	}

	////////////////////////////////////////////////////////////////////////////////////

	/**
	 * Return the interface with custom method to retrieve target text area in real time for dialogs
	 * (search/replace/gotoline)
	 *
	 * @return
	 */
	public ITextAreaDialogs getDialogManager() {
		return getDialogManager(true);
	}

	public ITextAreaDialogs getDialogManager(boolean loadFileSyntax) {
		return new ITextAreaDialogs() {
			@Override
			public RSyntaxTextArea getTargetTextArea() {
				RSyntaxTextArea result = new RSyntaxTextArea();
				try {
					if (currentTextEditor != null && currentTextEditor.getCurrentTabEditor() != null && currentTextEditor.getCurrentTabEditor().loadedTabObj != null) {
						result = currentTextEditor.getCurrentTabEditor().loadedTabObj.textArea;
					}
				}catch(Exception e) {
					logger.error("ITextAreaDialogs() embedded in TextEditorutils: Error while retrieving textArea.", e);
				}
				return result;
			}

			@Override
			public void loadThemeIntoTarget(RSyntaxTextArea txtArea) {
				TextEditorOption txtOpt = currentTextEditor.currentConfiguration.getTextEditorOpt();
				loadTheme(txtArea, (Gutter) null, txtOpt, false);
				if (!currentTextEditor.isPreloading && loadFileSyntax) {
					applyFileFormatToTextArea(txtArea, false);
				}
			}

			@Override
			public String getCurrentClipboard() {
				return GeneralConfig.CLIPBOARD_PANEL_DEFAULT;
			}

			@Override
			public Dialog getSearchDialog() {
				return null; // the file editor has one dialog for search and replace
			}

			@Override
			public void showSearchMarks(org.fife.ui.rtextarea.SearchContext context) {
				TextEditorUtils.this.showSearchMarks(context);
			}

			@Override
			public Dialog getReplaceDialog() {
				return currentTextEditor.subHeaderPanel.replaceDialog;
			}
		};
	}

	/**
	 * If something is selected start last searched with current selection
	 */
	public void addCurrentSelectionToLastSearched() {
		String selectedText = currentTextEditor.getCurrentTabEditor().loadedTabObj.textArea.getSelectedText();
		if(!StringWorker.isEmpty(selectedText)) {
			currentTextEditor.currentConfiguration.getTextEditorOpt().lastSearchTerms.addUniqueToTop(selectedText);
		}
	}

	/**
	 * If something is selected updated last replaced with current selection
	 */
	public void addCurrentSelectionToLastReplaced() {
		String selectedText = currentTextEditor.getCurrentTabEditor().loadedTabObj.textArea.getSelectedText();
		if(selectedText != null) {
			currentTextEditor.currentConfiguration.getTextEditorOpt().lastReplaceTerms.addUniqueToTop(selectedText);
		}
	}

	public void applyStyleToButtons(TextEditor currentTextEditor) throws IllegalArgumentException, IllegalAccessException {
		// retrieve all buttons except Containing depth in name

		Insets margin = new Insets(1, 6, 0, 6);

		List<JButton> textEditorButtons = ReflectionUtils.retrieveFieldsByTypeContaininingFilter(currentTextEditor.subHeaderPanel, JButton.class, "nostyle", true, false);
		for(JButton button : textEditorButtons) {
			button.setCursor(GuiUtilsExtended.CURSOR_HAND);
			button.setBackground(GeneralConfig.BUTTON_BCKG_COLOR_TXT_EDITOR);
			button.setFont(GeneralConfig.BUTTON_DEFAULT_FONT);
			button.setMinimumSize(GeneralConfig.MINIMUM_BUTTON_SIZE);
			button.setMargin(margin);
		}

		List<JToggleButton> textEditorToggleButtons = ReflectionUtils.retrieveFieldsByTypeContaininingFilter(currentTextEditor.subHeaderPanel, JToggleButton.class, "nostyle", true, false);
		for(JToggleButton toggleButton : textEditorToggleButtons) {
			toggleButton.setCursor(GuiUtilsExtended.CURSOR_HAND);
			toggleButton.setBackground(GeneralConfig.BUTTON_BCKG_COLOR_TXT_EDITOR);
			toggleButton.setMinimumSize(GeneralConfig.MINIMUM_BUTTON_SIZE);
			toggleButton.setMargin(margin);
		}

	}

	/**
	 * @param source the source file
	 * @param autosync if this is true, syntax will be auto synched with current file type
	 */
	public void findRightSyntaxFromComboNSelect(File source, boolean autosync) {

		chosenType = (SupportedFileTextEditor)currentTextEditor.subHeaderPanel.comboFileFormat.getSelectedItem();
		final TabTextEditorObject loadedTabObj = currentTextEditor.getCurrentTabEditor().loadedTabObj;

		if (autosync) {
			if (source == null) {
				chosenType = SupportedFileTextEditor.TXT;

			} else {
				chosenType = SupportedFileTextEditor.TXT; // an unknown type must not keep the colors of the tab before
				// IF AUTOSYNC FIND RIGHT TYPE BY FILE EXTENSION AND SELECT
				for (SupportedFileTextEditor current : SupportedFileTextEditor.values()) {
					if (FilenameUtils.getExtension(source.getName()).toLowerCase().trim().equals(current.senzapunto.toLowerCase())) {
						// match found
						chosenType = current;
					}
				}
				// well known by name (e.g. "hosts") or by another extension (e.g. "yaml")
				SupportedFileTextEditor byName = SupportedFileTextEditor.fromKnownFileName(source);
				if (byName != null) {
					chosenType = byName;
				}
			}

			// APPLY SELECTED
			currentTextEditor.subHeaderPanel.comboFileFormat.setSelectedItem(chosenType);
			if(!loadedTabObj.textArea.getSyntaxEditingStyle().equals(chosenType.syntax)) {
				logger.info(chosenType+" -> File format color scheme applied, it was different from current applied");
				applyFileFormatFromCombo(false);
			}else {
				logger.info(chosenType+" -> File format color scheme not applied, it was the same of current applied");
			}
			// a language defined by the user for this extension wins over the built-in one
			if (source != null && gui.texteditor.commons.udl.UserLanguages.applyIfMatches(loadedTabObj.textArea, source)) {
				logger.info("User language applied to " + source.getName());
			}

		} else {
			logger.info("Autosync was false, File format color scheme not applied.");
		}
	}

	public void setRightPanelContent(PanelType wantedType) {
		currentTextEditor.rightPaneOpened = false; // another panel: it opens at its own default width
		if(wantedType.equals(PanelType.MAP_TXTAREA)) {
			currentTextEditor.rightModulePanel = MapTextAreaPanel.getSingletonLazy(getDialogManager());
			currentTextEditor.rightModulePanel.setVisible(true);
			currentTextEditor.rightModuleScrollPane = new JScrollPane(currentTextEditor.rightModulePanel);
			currentTextEditor.rightModuleScrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
			currentTextEditor.rightModuleScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
			currentTextEditor.splitPaneTreetabsAndRightToggle.setRightComponent(currentTextEditor.rightModuleScrollPane);
			((MapTextAreaPanel)currentTextEditor.rightModulePanel).sync();

		}else if(wantedType.equals(PanelType.CLIPBOARD_PANEL)) {
			currentTextEditor.rightModulePanel = ClipboardPanel.getSingletonLazy(getDialogManager(), currentTextEditor.currentConfiguration);
			currentTextEditor.rightModulePanel.setVisible(true);
			currentTextEditor.rightModuleScrollPane = new JScrollPane(currentTextEditor.rightModulePanel);
			currentTextEditor.rightModuleScrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
			currentTextEditor.rightModuleScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
			currentTextEditor.splitPaneTreetabsAndRightToggle.setRightComponent(currentTextEditor.rightModuleScrollPane);
			((ClipboardPanel)currentTextEditor.rightModulePanel).sync();
			((ClipboardPanel)currentTextEditor.rightModulePanel)
				.selectFromComboClipboards(currentTextEditor.currentConfiguration.getTextEditorOpt().lastFileOpenedClipboard);
		}
	}

	public TogglePanelTextArea getTypedIRightPanel() {
		JPanel rightContainer = currentTextEditor.rightModulePanel;
		if (rightContainer != null) {
			if (rightContainer instanceof MapTextAreaPanel) {
				return (MapTextAreaPanel) rightContainer;
			} else if (rightContainer instanceof ClipboardPanel) {
				return (ClipboardPanel) rightContainer;
			}
		}
		// default is map
		return MapTextAreaPanel.getSingletonLazy(getDialogManager());
	}

	public PanelType getTypeOfRightPanel() {
		JPanel rightContainer = currentTextEditor.rightModulePanel;
		if (rightContainer != null) {
			if (rightContainer instanceof MapTextAreaPanel) {
				return PanelType.MAP_TXTAREA;
			} else if (rightContainer instanceof ClipboardPanel) {
				return PanelType.CLIPBOARD_PANEL;
			}
		}

		// default is NONE
		return PanelType.NONE;
	}

	public boolean isMiniTextAreaActive() {
		return currentTextEditor.currentConfiguration.getTextEditorOpt().mapViewActive &&
				getTypeOfRightPanel().equals(PanelType.MAP_TXTAREA);
	}
	public boolean isClipboardPanelActive() {
		return currentTextEditor.currentConfiguration.getTextEditorOpt().clipboardViewActive &&
				getTypeOfRightPanel().equals(PanelType.CLIPBOARD_PANEL);
	}

	public void syncMiniTextAreaContent() {
		if (isMiniTextAreaActive()) {
			MapTextAreaPanel miniMap = (MapTextAreaPanel) getTypedIRightPanel();
			miniMap.syncLight();
		}
	}

	public void openCurrentFileInScreept() {
		TabTextEditorObject loadedTabObj = currentTextEditor.getCurrentTabEditor().loadedTabObj;

		// current file not saved
		if (loadedTabObj.unsaved) {
			String currFileName = (loadedTabObj.loadedFile != null) ? loadedTabObj.loadedFile.getName()
					: currentTextEditor.footerPanel.lblCurrentFile.getText();
			int choice = dialogHelper.yesNoOrCanc(various.common.light.i18n.I18n.fmt("app.x_is_not_saved_do_you", currFileName), null);
			if (choice == JOptionHelperExtended.OK) {
				currentTextEditor.subHeaderPanel.btnSaveTextFile.doClick(0);
			} else if (choice == JOptionHelperExtended.CANC) {
				return;
			}
		}

		openFileInScreept(loadedTabObj.loadedFile);
	}

	public void openFileInScreept(File toOpenInScreept) {
		openFileInScreept(toOpenInScreept, false);
	}

	/** @param decreept true for an encrypted file or folder: it goes to the pool of the files to DeCreept */
	private void openFileInScreept(File toOpenInScreept, boolean decreept) {

		CrypterPanel cipherPanel = ctx.app().getPanelCrypter();

		// current file not exists or null
		if (toOpenInScreept == null || !toOpenInScreept.exists()) {
			return;
		}

		if (cipherPanel != null) {

			VirtualFileDropPane pool = decreept ? cipherPanel.panelVDragNDropPaneDecreept : cipherPanel.getPanelVDragNDropPane();
			int openedFilesCrypter = pool.getTreeNodes().length;
			if (openedFilesCrypter != 0) {
				String msg = I18n.fmt("msg.remove_loaded_files_q", openedFilesCrypter);
				Integer choice = dialogHelper.yesNoOrCanc(msg, I18n.t("msg.empty_loaded_files_title"));
				if (choice == JOptionHelperExtended.OK) {
					pool.removeAll();
				} else {
					return;
				}
			}
		}

		ctx.navigator().startCrypterPanel(false);
		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				try {
					CrypterPanel cipherPanel = null;
					while (cipherPanel == null) {
						Thread.sleep(250);
						cipherPanel = ctx.app().getPanelCrypter();
					}
					if (decreept) {
						cipherPanel.addNewEncryptedFile(toOpenInScreept);
					} else {
						cipherPanel.addNewSourceFile(toOpenInScreept);
					}
				} catch (InterruptedException e) {
					e.printStackTrace();
				}
			}
		});
	}

	public void openFileInScreeptWithReturnAction(File toOpen, boolean decreept, Runnable returnAction) {
		openFileInScreept(toOpen, decreept);

		SwingUtilities.invokeLater(new Runnable() {

			@Override
			public void run() {
				CrypterPanel cipherPanel = ctx.app().getPanelCrypter();
				if(cipherPanel != null) {
					cipherPanel.setAfterCompleteRunnable(toOpen, returnAction);
				}
			}
		});
	}

	public boolean checkWorkspaceExistNsel() {
		File workspace = new File (currentTextEditor.currentConfiguration.getTextEditorOpt().defaultWorkspacePath);
		return(currentTextEditor.toggleButtonFileTreeWorkspace.isSelected() && workspace.exists());
	}

	public void refreshTree(File currentFile, boolean forceRefresh) {

		TextEditorOption options = currentTextEditor.currentConfiguration.getTextEditorOpt();

		if((currentFile == null || !currentFile.exists()) && !currentTextEditor.currentConfiguration.getTextEditorOpt().workspaceViewSelected) {
			if (!options.treeLocked) {
				try {
					FileNamed oldDir = (FileNamed)currentTextEditor.leftFileTree.getModel().getRoot();
					if (oldDir != null) {
						refreshTreeFromWorkspace(oldDir.getFile());
					}
				} catch (Exception e) {
				}
			}
			return;
		}

		lastValidTreeSelRefreshed = currentFile;

		// Avoid useless refreshing during preload
		if (!currentTextEditor.isPreloading) {
			workspaceRoot = new File(options.defaultWorkspacePath);
			// refresh only if tree is not locked
			if (!options.treeLocked) {
				// TREE UNPINNED
				if (options.workspaceViewSelected) {
					// SELECTED WORKSPACE
					if (workspaceRoot != null && workspaceRoot.exists()) {
						// EXISTING WORKSPACE
						refreshTreeFromWorkspace(workspaceRoot);
					} else {
						// NOT EXISTING WORKSPACE
						refresh(currentFile);
					}
				} else {
					// UNSELECTED WORKSPACE
					refresh(currentFile);
				}
			} else {
				if (forceRefresh) {
					if (options.workspaceViewSelected) {
						refreshTreeFromWorkspace(workspaceRoot);
					} else {
						refresh(currentFile);
					}
				} else {
					refreshTreeFromLastValid();
				}
			}
			refreshInfoAfterTreeRefresh();
		}
	}

	/** A viewer or a plugin wrote a file: if it is under the folder of the tree it is shown, keeping root and open folders */
	public void showWrittenFile(File written) {
		javax.swing.tree.TreeModel model = currentTextEditor.leftFileTree.getModel();
		if (model instanceof FileTreeNamedModel) {
			File root = ((FileNamed) model.getRoot()).getFile();
			if (written.getAbsoluteFile().toPath().startsWith(root.getAbsoluteFile().toPath())) {
				// a file written in place does not change its folder: by date it has to move anyway
				if (currentTextEditor.currentConfiguration.getTextEditorOpt().fileTreeSort == FileTreeSort.MODIFIED) {
					reloadTree();
				}
				changeTreeDepth(root, written);
			}
		}
	}

	/** Locked tree: what changed on the disk is shown, the folder it starts from stays */
	public void refreshTreeFromLastValid() {

		javax.swing.tree.TreeModel model = currentTextEditor.leftFileTree.getModel();
		File root = model instanceof FileTreeNamedModel ? ((FileNamed) model.getRoot()).getFile() : null;
		if (root != null && root.isDirectory()) {
			changeTreeDepth(root, lastValidTreeSelRefreshed);
			refreshInfoAfterTreeRefresh();
			return;
		}
		FileNamed lastSelectedNode = (FileNamed)currentTextEditor.leftFileTree.getLastSelectedPathComponent();
		File lastSelected = lastSelectedNode != null ? lastSelectedNode.getFile() : lastValidTreeSelRefreshed;

		if (lastSelected != null && lastSelected.exists()) {
			File ancestor = FileVarious.getNlevelsAncestor(lastSelected, GeneralConfig.DEFAULT_FILE_TREE_ANCESTOR_LEVEL);
			changeTreeDepth(ancestor, lastSelected);
			refreshInfoAfterTreeRefresh();
		}
	}

	public void refreshTreeFromFolder(File folder, boolean forceRefresh) {
		TextEditorOption options = currentTextEditor.currentConfiguration.getTextEditorOpt();
		folder = (folder.isDirectory())? folder : folder.getParentFile();
		File workspaceRoot = folder;
		if (forceRefresh && currentTextEditor.leftFileTree.getModel() instanceof FileTreeNamedModel) {
			((FileTreeNamedModel) currentTextEditor.leftFileTree.getModel()).checkDiskAgain();
		}

		// refresh only if tree is not locked
		if (!options.treeLocked) {
			// TREE UNPINNED
			if(options.workspaceViewSelected) {
				// SELECTED WORKSPACE
				if (workspaceRoot != null && workspaceRoot.exists()) {
					// EXISTING WORKSPACE
					refreshTreeFromWorkspace(workspaceRoot);
				}
			}
		}else if(forceRefresh) {
			refreshTreeFromWorkspace(workspaceRoot);
		}

		currentTextEditor.splitPaneTreeAndVerticalSplit.setDividerLocation(getMinimumLeftPaneSize()+10);
		refreshInfoAfterTreeRefresh();
	}

	public void refreshInfoAfterTreeRefresh() {
		// Validate dir string length
		currentTextEditor.dynLblCurrentDir.setText(getFooterPanelAdaptedDirString(currentTextEditor.dynLblCurrentDir.getText()));
		// at every tab switch: a new renderer repaints the whole tree, and the colors only change with the look and feel
		boolean lafChanged = dividerColorsFor != javax.swing.UIManager.getLookAndFeel();
		if (lafChanged || !(currentTextEditor.leftFileTree.getCellRenderer() instanceof FileNameCellRenderer)) {
			currentTextEditor.leftFileTree.setCellRenderer(new FileNameCellRenderer());
		}
		if (lafChanged) {
			dividerColorsFor = javax.swing.UIManager.getLookAndFeel();
			resetAllDIviderColors();
		}
	}

	private Object dividerColorsFor;

	public void resetAllDIviderColors() {
		// Reset all divider colors
		try {
			for(JSplitPane i : ReflectionUtils.retrieveFieldsByType(currentTextEditor, JSplitPane.class)) {
				SplitPaneUtils.setDividerColors(new Color(25,25,25), Color.BLACK, i);
			}
			SplitPaneUtils.setDividerColors(Color.DARK_GRAY.darker(), Color.DARK_GRAY, currentTextEditor.bottomModulePanel.splitPane);
		} catch (IllegalArgumentException | IllegalAccessException e) {
			logger.error("Error resetting divider colors: ", e);
		}
	}

	public String getFooterPanelAdaptedDirString(String rawText) {

		rawText = StringWorker.fitToMaxLentgh(rawText, GeneralConfig.FOOTER_MAX_DIR_LABEL_LENGTH);
		return rawText;
	}

	private int getMinimumLeftPaneSize() {
		return (currentTextEditor.dynLblCurrentDir.getWidth() + currentTextEditor.lblCurrentDir.getWidth());
	}

	/**
	 * Close each single node from bottom to top
	 */
	public void collapseTree() {
		try {
			for (int i = currentTextEditor.leftFileTree.getRowCount(); i >= 0; i--) {
				try {
					currentTextEditor.leftFileTree.collapseRow(i);
				} catch (Exception e) {
				}
			}
		} catch (Exception e) {
			logger.error("Error collapsing tree into textEditor", e);
		}
	}

	public boolean renameCurrentFile(String newName, boolean ensureValidExtension) throws IOException {
		return renameFile(currentTextEditor.getCurrentTabEditor().loadedTabObj.loadedFile, newName, ensureValidExtension);
	}

	public boolean renameFile(File toRename, String newName, boolean ensureValidExtension) throws IOException {
		if(validateFile(toRename, false) &&
				!StringWorker.trimToEmpty(newName).equals("") &&
				!StringWorker.trimToEmpty(newName).equals(toRename.getName())) {

			logger.info("Renaming file: " + toRename);

			CustomTabbedEditor owner = currentTextEditor.getCurrentTabEditor();
			TabTextEditorObject tabObj = owner.getAlreadyLoaded(toRename);
			for (CustomTabbedEditor panel : currentTextEditor.tabbedEditorsList) { // it can be in the other panel
				if (tabObj == null) {
					owner = panel;
					tabObj = panel.getAlreadyLoaded(toRename);
				}
			}
			if(tabObj != null && tabObj.unsaved) {
				int choice = dialogHelper.yesNoOrCanc(I18n.fmt("editor.save_named_q", toRename.getName()), I18n.t("app.do_you_want_to_save_current"));
				if (choice == JOptionHelper.OK) {
					// this file, not the tab in front
					if (!owner.saveTab(tabObj)) {
						return false;
					}
				} else if(choice == JOptionHelper.CANC) {
					return false;
				}
			}

			newName = ensureValidExtension
					? FileVarious.ensureValidExtension(newName, null)
					: newName;
			File newFile = new File(toRename.getParentFile().getCanonicalPath() + File.separator + newName);
			if (!newFile.getName().equals(newName)) { // a path: it would be a move
				dialogHelper.warn(I18n.t("app.cannot_rename"));
				return false;
			}
			if (owner.isOpenInAnotherTab(tabObj, newFile)) {
				dialogHelper.warn(I18n.fmt("editor.save_as_already_open", newName), I18n.t("app.cannot_rename"));
				return false;
			}

			boolean overwrite = false;
			if (newFile.exists() && !newFile.isDirectory() && !FileWorker.isCaseOnlyRename(toRename, newFile)) {
				logger.info("File already exists: " + newFile);
				overwrite = dialogHelper.askOverwriteFile(newFile);
				if (!overwrite) {
					return false; // both files stay as they are
				}
			}

			final File renamedFile = newFile; // the file may not be open in a tab
			boolean renamed = false;
			try {
				FileWorker.renameFile(toRename, newFile, overwrite);
				renamed = true;
			} catch (IOException | RuntimeException e) {
				logger.error("Cannot rename " + toRename + " to " + newFile, e);
			}

			if (renamed) {
				if (tabObj != null) {
					tabObj.loadedFile = newFile;
					if (tabObj == owner.loadedTabObj) {
						owner.changeMonManager.updateCurrMonitor(newFile);
					}
					if (tabObj.pinned) {
						owner.persistPinnedTabs();
					}
					final CustomTabbedEditor panel = owner;
					SwingUtilities.invokeLater(() -> {
						panel.changeMonManager.removePendingFiredChanges(renamedFile);
						panel.updateAllTabHeaders();
					});
				}
				logger.info("File renamed to: " + newFile);
			} else {
				dialogHelper.warn(I18n.t("app.cannot_rename"));
				return false;
			}

			SwingUtilities.invokeLater(()->{
				currentTextEditor.getCurrentTabEditor().tabRefreshAfterUpdate();
				refreshTree(renamedFile, true);
			});
			return true;
		} else
			return false;
	}


	public boolean validateFile(File toValidate, boolean acceptDirectories) {
		if (toValidate == null || !toValidate.exists()) {
			String msg = I18n.t("msg.file_not_exists");
			dialogHelper.error(msg, msg);
			return false;
		} else if(!acceptDirectories && toValidate.isDirectory()) {
			String msg = I18n.t("msg.directories_unsupported");
			dialogHelper.error(msg, "directories not supported");
			return false;
		}

		return true;
	}

	private void refresh(File currentFile) {

		CustomTabbedEditor currentTabEditor = currentTextEditor.getCurrentTabEditor();

		File ancestor = FileVarious.getNlevelsAncestor(currentFile, GeneralConfig.DEFAULT_FILE_TREE_ANCESTOR_LEVEL);

		// ANCESTOR CHECK
		if(ancestor == null || !ancestor.exists()) {
			currentTextEditor.lblCurrentDir.setText(TextEditor.ROOT_STANDARD_LBL);
			refreshTreeFromWorkspace(workspaceRoot);
			return;
		}

		// CURRENT FILE CHECK
		if (currentFile != null && currentFile.exists() && currentTextEditor.subHeaderPanel.btnToggleFileView.isSelected()) {

			currentTextEditor.splitPaneTreeAndVerticalSplit.getLeftComponent().setVisible(true);
			currentTextEditor.splitPaneTreeAndVerticalSplit.setDividerLocation(currentTextEditor.currentConfiguration.getTextEditorOpt().dividerFileTreePosX);

			currentTextEditor.rightPaneShowOrHide(false);

			changeTreeDepth(ancestor, currentFile);

			currentTextEditor.dynLblCurrentDir.setText(FileVarious.getNlevelsPathString(ancestor, LEVEL_ANCESTOR_LABEL_DIR));
			try {
				currentTextEditor.dynLblCurrentDir.setToolTipText(currentFile.getCanonicalPath());
			} catch (IOException e) {
				logger.error(e);
			}
			logger.debug("Tree refreshed from file: "+currentFile.getAbsolutePath());

		} else if(currentFile != null && !currentFile.exists()){

			currentTabEditor.loadedTabObj.unsaved = true;
			currentTabEditor.updateSavedLabelNTab(null);
			currentTextEditor.dynLblCurrentDir.setText(FileVarious.getNlevelsPathString(ancestor, LEVEL_ANCESTOR_LABEL_DIR));
			try {
				currentTextEditor.dynLblCurrentDir.setToolTipText(ancestor.getCanonicalPath());
			} catch (IOException e) {
				logger.error(e);
			}
			logger.warn("Tree refresh skipped, file is does not exist or it's null");

			if (!currentTextEditor.currentConfiguration.getTextEditorOpt().treeLocked) {
				currentTextEditor.splitPaneTreeAndVerticalSplit.setDividerLocation(0.0);
			}
			currentTextEditor.dynLblCurrentDir.setText(" - ");
			logger.warn("Tree refresh skipped, file does not exist");

			refreshTreeFromWorkspace(ancestor);
		} else {
			if (!currentTextEditor.currentConfiguration.getTextEditorOpt().treeLocked) {
				currentTextEditor.splitPaneTreeAndVerticalSplit.setDividerLocation(0.0);
			}
			currentTextEditor.dynLblCurrentDir.setText(" - ");
			logger.warn("Tree refresh skipped, file is null");
		}

		currentTextEditor.lblCurrentDir.setText(TextEditor.ROOT_STANDARD_LBL);
	}

	public void refreshTreeFromWorkspace(File workspaceRoot) {

		CustomTabbedEditor currentTabEditor = currentTextEditor.getCurrentTabEditor();

		// WORKSPACE VALIDATION
		if (DriveFinder.isAway(workspaceRoot)) {
			// Google Drive is mounted some time after the login: the editor waits for it, the user has nothing to choose
			currentTextEditor.waitForDisk();
			return;
		}
		if(workspaceRoot == null || !workspaceRoot.exists()) {
			currentTextEditor.toggleButtonFileTreeNewWorkspace.doClick(0);
			logger.info("Tree refresh from workspace skipped, workspace is null or it doese not exist. Redirecting to new workspace selection");
			return;
		}

		if (currentTextEditor.currentConfiguration.getTextEditorOpt().fileTreeActive) {

			// loadedTabObj VALIDATION
			if(currentTabEditor.loadedTabObj == null || currentTabEditor.loadedTabObj.loadedFile == null) {
				logger.warn("Cannot select current file... Null data for TextEditorUtils.refreshFromWorkspace -> loadedTabObj or loaded file is NULL - index is " + currentTabEditor.mainTabList.getSelectedIndex());
				changeTreeDepth(workspaceRoot, null);
			}else {
				changeTreeDepth(workspaceRoot, currentTabEditor.loadedTabObj.loadedFile);
			}

			currentTextEditor.dynLblCurrentDir.setText(FileVarious.getNlevelsPathString(workspaceRoot, LEVEL_ANCESTOR_LABEL_DIR));
			try {
				currentTextEditor.dynLblCurrentDir.setToolTipText(workspaceRoot.getCanonicalPath());
				logger.debug("Tree refreshed from workspace: "+workspaceRoot.getCanonicalPath());
			} catch (IOException e) {
				logger.error(e);
			}

			if(currentTabEditor.loadedTabObj != null && currentTabEditor.loadedTabObj.loadedFile != null && !currentTabEditor.loadedTabObj.loadedFile.exists()) {
				currentTabEditor.loadedTabObj.unsaved = true;
				currentTabEditor.updateSavedLabelNTab(null);
			}

		}else {
			logger.info("\"btnToggleFileView\" is not selected, refresh skipped!");
		}

		currentTextEditor.lblCurrentDir.setText(TextEditor.ROOT_WORKSPACE_LBL);
	}

	public void changeTreeDepth(File newRoot, File toSelect) {
		javax.swing.tree.TreeModel current = currentTextEditor.leftFileTree.getModel();
		// same root and nothing changed on disk (the usual case when switching tab): the tree stays as it is, only the selection moves
		boolean same = current instanceof FileTreeNamedModel
				&& ((FileNamed) current.getRoot()).getFile().equals(newRoot)
				&& !((FileTreeNamedModel) current).hasChangedOnDisk();
		if (!same) {
			setTreeRoot(newRoot);
		}

		boolean filtered = currentTextEditor.leftFileTree.getModel() instanceof FileTreeNamedModel
				&& ((FileTreeNamedModel) currentTextEditor.leftFileTree.getModel()).isFiltered();
		if(toSelect != null && !filtered) {
			try {
				TreeUtils.selectFileInNamedFileTree(toSelect, currentTextEditor.leftFileTree, true);
			} catch (IOException e1) {
				logger.warn("Some problems occurred in file tree, during search of file into current root", e1);
			}
		}
	}

	private void setTreeRoot(File root) {
		List<File> open = TreeUtils.getExpandedFiles(currentTextEditor.leftFileTree);
		currentTextEditor.leftFileTree.setModel(new FileTreeNamedModel(new FileNamed(root),
				currentTextEditor.currentConfiguration.getTextEditorOpt().fileTreeSort));
		TreeUtils.expandFiles(currentTextEditor.leftFileTree, open);
		if (currentTextEditor.treeFilterPanel != null) {
			currentTextEditor.treeFilterPanel.reapply();
		}
	}

	/** Reads the tree again (other sort order, files changed in place): open folders and selection stay */
	public void reloadTree() {
		javax.swing.tree.TreeModel current = currentTextEditor.leftFileTree.getModel();
		if (!(current instanceof FileTreeNamedModel)) {
			return;
		}
		FileNamed selected = (FileNamed) currentTextEditor.leftFileTree.getLastSelectedPathComponent();
		setTreeRoot(((FileNamed) current.getRoot()).getFile());
		if (selected != null && !((FileTreeNamedModel) currentTextEditor.leftFileTree.getModel()).isFiltered()) {
			try {
				TreeUtils.selectFileInNamedFileTree(selected.getFile(), currentTextEditor.leftFileTree, true);
			} catch (IOException e) {
				logger.warn("Cannot select again the file in the tree", e);
			}
		}
	}

	public void resizeFrameToDefault(MainGUI mainApplication) {
		final CustomTabbedEditor currentTabEditor = currentTextEditor.getCurrentTabEditor();

		final Rectangle currSize = mainApplication.getMainFrame().getBounds();

		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				Dimension med = new Dimension(currSize.width - 20, currSize.height - 100);
				Dimension min = new Dimension(med.width, med.height - 150);
				Dimension high = new Dimension(currSize.width - 20, currSize.height - 90);
				Dimension max = new Dimension(currSize.width - 20, currSize.height - 85);
				currentTabEditor.mainTabList.setPreferredSize(max);
				currentTabEditor.mainTabList.setMaximumSize(max);
				currentTabEditor.loadedTabObj.currentScrollPane.setPreferredSize(med);
				currentTabEditor.loadedTabObj.textArea.setMaximumSize(med);
				if (high.getWidth() > currentTextEditor.mainScrollPane.getMinimumSize().width) {
					if (high.getHeight() > currentTextEditor.mainScrollPane.getMinimumSize().height) {
						currentTextEditor.mainScrollPane.setPreferredSize(high);
					}
				}
				if (high.getWidth() > currentTextEditor.mainPanel.getMinimumSize().width) {
					if (high.getHeight() > currentTextEditor.mainPanel.getMinimumSize().height) {
						currentTextEditor.mainPanel.setPreferredSize(high);
					}
				}
				if (!currentTextEditor.subHeaderPanel.btnToggleFileView.isSelected() && !currentTextEditor.currentConfiguration.getTextEditorOpt().treeLocked) {
					currentTextEditor.splitPaneTreeAndVerticalSplit.setDividerLocation(0);
				}

				updateBottomDividerLocation();

				currentTextEditor.repaint();
			}
		});
	}

	/////////////////////////////////////////////////////////////
	//// BOTTOM PANEL METHODS - START /////

	public gui.commons.frameutils.frame.panels.arch.ParentPanel getBottomPane() {
		return currentTextEditor.bottomModulePanel;
	}

	public ShellReadWritePanel getBottomShellPanel() {
		if(currentTextEditor.bottomModulePanel instanceof ShellReadWritePanel)
			return (ShellReadWritePanel)getBottomPane();
		else return null;
	}

	public void saveBottomDividerLocation() {
		Double ratio = SplitPaneUtils.getDividerRatio(currentTextEditor.splitPaneVerticalAllAndBottomToggle);
		// the height of the search results is not the one of the console
		if(ratio < 0.95D && !currentTextEditor.searchResults.isShowing())
			currentTextEditor.currentConfiguration.getTextEditorOpt().setDividerBottomPosRatio(ratio);
	}

	/** "Show results in panel": the matches of the current file or of every text tab, under the editor */
	public void showSearchResults(org.fife.ui.rtextarea.SearchContext context, boolean allDocuments) {
		textAreaDialogs.searchList.addUniqueToTop(context.getSearchFor());
		RSyntaxTextArea area = currentTextEditor.getCurrentTabEditor().loadedTabObj.textArea;
		boolean marks = RegexGuard.canRun(area, context, true); // the list below is searched in another thread and has a stop button
		if (marks) {
			org.fife.ui.rtextarea.SearchEngine.markAll(area, context);
		}
		showSearchMarks(marks ? context : null);
		currentTextEditor.searchResults.show(context, allDocuments);
	}

	/** Highlights the matches of a search in the document map, opening it if closed; null removes them */
	public void showSearchMarks(org.fife.ui.rtextarea.SearchContext context) {
		boolean marks = context != null && context.getMarkAll() && context.getSearchFor() != null
				&& !context.getSearchFor().isEmpty();
		if (marks && !isMiniTextAreaActive()) {
			openDocumentMap();
		}
		if (MapTextAreaPanel.singletonInstance != null) {
			MapTextAreaPanel.singletonInstance.setSearchMarks(marks ? context : null);
		}
	}

	/** True while the map is open only because a search opened it; runtime only, never saved */
	private boolean mapOpenedBySearch;

	/** The user opened or closed the map: from now on it is theirs, no search closes it */
	public void mapToggledByUser() {
		mapOpenedBySearch = false;
	}

	/** The results of the search are gone: the map it had opened goes with them */
	public void closeMapOpenedBySearch() {
		if (mapOpenedBySearch && isMiniTextAreaActive()) {
			TextEditorSubHeadButtonsPanel buttons = currentTextEditor.subHeaderPanel;
			buttons.toggleBtnMap.setSelected(false);
			currentTextEditor.currentConfiguration.getTextEditorOpt().mapViewActive = false;
			currentTextEditor.rightPaneShowOrHide(false);
		}
		mapOpenedBySearch = false;
	}

	/** As the toolbar button does, but the preference of the user is not written */
	private void openDocumentMap() {
		mapOpenedBySearch = true;
		TextEditorSubHeadButtonsPanel buttons = currentTextEditor.subHeaderPanel;
		buttons.toggleBtnClipboard.setSelected(false);
		buttons.toggleBtnMap.setSelected(true);
		buttons.toggleBtnMap.setBackground(GeneralConfig.BUTTON_BCKG_COLOR_TXT_EDITOR_DARKER);
		currentTextEditor.currentConfiguration.getTextEditorOpt().mapViewActive = true;
		currentTextEditor.currentConfiguration.getTextEditorOpt().clipboardViewActive = false;
		setRightPanelContent(PanelType.MAP_TXTAREA);
		currentTextEditor.rightPaneShowOrHide(false);
		checkRightVisibleIfEnabled();
	}

	public void setBottomDividerActive(boolean active, boolean saveConfig) {
		currentTextEditor.searchResults.release(); // asked for the console: it takes its place back
		if(active) {
			currentTextEditor.splitPaneVerticalAllAndBottomToggle.getBottomComponent().setVisible(true);
			currentTextEditor.subHeaderPanel.toggleBtnConsole.setBackground(GeneralConfig.BUTTON_BCKG_COLOR_TXT_EDITOR_DARKER);
			resizeBottomPane();
		} else {
			currentTextEditor.subHeaderPanel.toggleBtnConsole.setBackground(GeneralConfig.BUTTON_BCKG_COLOR_TXT_EDITOR);
			currentTextEditor.splitPaneVerticalAllAndBottomToggle.getBottomComponent().setVisible(false);
			currentTextEditor.splitPaneVerticalAllAndBottomToggle.setDividerLocation(1.0D);
		}
		RsyntaxUtils.setFont((RSyntaxTextArea)getBottomShellPanel().commandTextArea, ScreepTGuiFactory.DEFAULT_TEXT_AREA_FONT.deriveFont(GeneralConfig.SHELL_PANEL_FONT_SIZE));

		currentTextEditor.subHeaderPanel.toggleBtnConsole.setSelected(active);

		if(saveConfig)
			currentTextEditor.currentConfiguration.getTextEditorOpt().setBottomViewActive(active);
	}

	public void checkRightVisibleIfEnabled() {
		SwingUtilities.invokeLater(() -> {
			if(!isRightPaneVisible())
				currentTextEditor.splitPaneTreetabsAndRightToggle.setDividerLocation(
						ctx.app().getMainFrame().getWidth() -
						currentTextEditor.splitPaneTreeAndVerticalSplit.getDividerLocation() -
						(getTypeOfRightPanel().equals(PanelType.CLIPBOARD_PANEL)? 350 : 150)
						);
		});
	}

	public boolean isRightPaneVisible() {
		return SplitPaneUtils.getDividerRatio(currentTextEditor.splitPaneTreetabsAndRightToggle) < 0.95D;
	}

	public void resizeBottomPane() {
		currentTextEditor.splitPaneVerticalAllAndBottomToggle.setDividerLocation(currentTextEditor.currentConfiguration.getTextEditorOpt().dividerBottomPosRatio);
		resizeShellInnerDivider();
	}

	public void resizeShellInnerDivider() {
		if(getBottomShellPanel() != null) {
			currentTextEditor.bottomModulePanel.splitPane.setDividerLocation(ShellReadWritePanel.defaultDividerLocationRatio);
		}
	}

	public boolean isBottomDividerActive() {
		return SplitPaneUtils.getDividerRatio(currentTextEditor.splitPaneVerticalAllAndBottomToggle) < 0.95D;
	}

	public void updateBottomDividerLocation() {
		SwingUtilities.invokeLater(() -> {
			if (currentTextEditor.searchResults.isShowing()) {
				resizeBottomPane(); // a new layout of the window: the results stay
				currentTextEditor.searchResults.ensureRoom();
				return;
			}
			setBottomDividerActive(currentTextEditor.currentConfiguration.getTextEditorOpt().isBottomViewActive(), true);
		});
	}

	/////////////////////////////////////////////////////////////
	//// BOTTOM PANEL METHODS - END /////

	public void updateMargin() {
		TabTextEditorObject loadedTabObj = currentTextEditor.getCurrentTabEditor().loadedTabObj;

		int textMargin = currentTextEditor.subHeaderPanel.slider_margin.getValue();
		currentTextEditor.subHeaderPanel.lBLMargin.setText("" + textMargin);
		loadedTabObj.textArea.setMargin(new Insets(textMargin / 2, textMargin, textMargin / 2, textMargin));
		loadedTabObj.textArea.revalidate();
		loadedTabObj.currentScrollPane.revalidate();
		loadedTabObj.textArea.repaint(100);
		loadedTabObj.currentScrollPane.repaint(100);
		currentTextEditor.currentConfiguration.getTextEditorOpt().setMargin(textMargin);
	}

	public void updateGuiLafWindows(TextEditor editor) {
		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				CustomTabbedEditor currentTabEditor = currentTextEditor.getCurrentTabEditor();
				GUIStyleSettingsExtended.applyNimbusSize(null, editor.currentConfiguration.getGuiOpt().nimbusSize);
				// only Nimbus has a size to apply again; with the others it rebuilt every component of every window for nothing
				if (GUIStyleSettingsExtended.isNimbus(editor.currentConfiguration.getGuiOpt().getPreferredStyle())) {
					GUIStyleSettingsExtended.updateAllWindowsLaf();
				}
				resetDividerColor();
				currentTabEditor.applyStyleToTabs();
				try {
					TreeUtils.selectFileInNamedFileTree(currentTabEditor.loadedTabObj.loadedFile, currentTextEditor.leftFileTree, true);
				} catch (Exception e) {
					logger.debug("Error during current file highlighting in file tree - textEditor");
				}
			}
		});
	}

	// TOGGLE GUI-BLOCKS VISIBILITY METHODS //

	/**
	 * Toggle visibility of text editor panel just under header,  inverting visible flag at each invocation
	 */
	public void toggleImmersiveMode() {

		MainGUI mainApp = currentTextEditor.mainApplication;

		boolean hideAll = currentTextEditor.headerPanel.isVisible() ||
				currentTextEditor.subHeaderPanel.isVisible() ||
				currentTextEditor.footerPanel.isVisible();
		boolean enableImmersive = hideAll || !mainApp.isFullScreen.get();

		setImmersiveMode(enableImmersive);
	}

	public void setImmersiveMode (boolean enableImmersive) {
		MainGUI mainApp = currentTextEditor.mainApplication;

		mainApp.setFullScreenEnabled(enableImmersive);

		if (enableImmersive) {
			this.headSubheadFooter = getHeadSubheadFooterOld();
			setHeaderVisibleLevel1(false);
			setHeaderVisibleLevel2(false);
			setFooterVisible(false);

		} else {

			setHeaderVisibleLevel1(headSubheadFooter[0]);
			setHeaderVisibleLevel2(headSubheadFooter[1]);
			setFooterVisible(headSubheadFooter[2]);
		}

		mainApp.menu.menuBar.setVisible(!enableImmersive);
		mainApp.isImmersiveModeOn.set(enableImmersive);

		GuiUtilsExtended.scrollJScrollPane(currentTextEditor.mainScrollPane, true);
		resizeFrameToDefault(mainApp);
	}


	/**
	 * Toggle visibility of text editor header panel,  inverting visible flag at each invocation
	 */
	public void hideOrShowHeaderPanelLevel1() {
		ArrayList<Component> headerList = getTxtEditorHeaderLevel1();
		boolean newVisible = false;
		for(Component element : headerList) {
			// invert visible flag
			newVisible = !element.isVisible();
			element.setVisible(newVisible);
		}

		currentTextEditor.currentConfiguration.getTextEditorOpt().setHeaderVisible(newVisible);
		GuiUtilsExtended.scrollJScrollPane(currentTextEditor.mainScrollPane, true);
		resizeFrameToDefault(currentTextEditor.mainApplication);
		updateTogglesIconsFromConfig();
	}

	/**
	 * Toggle visibility of text editor header panel,  inverting visible flag at each invocation
	 */
	public void setHeaderVisibleLevel1(boolean visibility) {
		ArrayList<Component> headerList = getTxtEditorHeaderLevel1();
		for(Component element : headerList) {
			// invert visible flag
			element.setVisible(visibility);
		}

		currentTextEditor.currentConfiguration.getTextEditorOpt().setHeaderVisible(visibility);
		GuiUtilsExtended.scrollJScrollPane(currentTextEditor.mainScrollPane, true);
		resizeFrameToDefault(currentTextEditor.mainApplication);
		updateTogglesIconsFromConfig();
	}

	/**
	 * Toggle visibility of text editor panel just under header,  inverting visible flag at each invocation
	 */
	public void hideOrShowHeaderPanelLevel2() {
		ArrayList<Component> headerList = getTxtEditorHeaderLevel2();
		boolean newVisible = false;
		for(Component element : headerList) {
			// invert visible flag
			newVisible = !element.isVisible();
			element.setVisible(newVisible);
		}

		currentTextEditor.currentConfiguration.getTextEditorOpt().setSubHeaderVisible(newVisible);
		GuiUtilsExtended.scrollJScrollPane(currentTextEditor.mainScrollPane, true);
		resizeFrameToDefault(currentTextEditor.mainApplication);
		updateTogglesIconsFromConfig();
	}

	/**
	 * Toggle visibility of text editor panel just under header,  inverting visible flag at each invocation
	 */
	public void setHeaderVisibleLevel2(boolean visibility) {
		ArrayList<Component> headerList = getTxtEditorHeaderLevel2();
		for(Component element : headerList)
			element.setVisible(visibility);

		currentTextEditor.currentConfiguration.getTextEditorOpt().setSubHeaderVisible(visibility);
		GuiUtilsExtended.scrollJScrollPane(currentTextEditor.mainScrollPane, true);
		resizeFrameToDefault(currentTextEditor.mainApplication);
		updateTogglesIconsFromConfig();
	}

	/**
	 * Toggle visibility of text editor footer panel,  inverting visible flag at each invocation
	 */
	public void hideOrShowFooterPanel() {
		boolean newVisible = !currentTextEditor.footerPanel.isVisible();
		currentTextEditor.footerPanel.setVisible(newVisible);
		currentTextEditor.currentConfiguration.getTextEditorOpt().setFooterVisible(newVisible);
		GuiUtilsExtended.scrollJScrollPane(currentTextEditor.mainScrollPane, true);
		resizeFrameToDefault(currentTextEditor.mainApplication);
		updateTogglesIconsFromConfig();
	}

	/**
	 * Toggle visibility of text editor footer panel,  inverting visible flag at each invocation
	 */
	public void setFooterVisible(boolean visibility) {
		currentTextEditor.footerPanel.setVisible(visibility);
		currentTextEditor.currentConfiguration.getTextEditorOpt().setFooterVisible(visibility);
		GuiUtilsExtended.scrollJScrollPane(currentTextEditor.mainScrollPane, true);
		resizeFrameToDefault(currentTextEditor.mainApplication);
		updateTogglesIconsFromConfig();
	}

	// START ADVICE TEMPORIZATION AND VISUALIZTION METHODS

	public void refreshMessageAndTabTooltip(String message) {
		logger.debug("Starting currentTextEditor.refreshMessageAndTabTooltip() with message: "+message);
		successAdvice(message);
		updateTabTooltip(currentTextEditor.getCurrentTabEditor().mainTabList.getSelectedIndex());
		currentTextEditor.footerPanel.lblCurrentFile.setForeground(ImageWorkerExtended.randomColorRGB(0.1f));
		logger.debug("currentTextEditor.refreshMessageAndTabTooltip() completed - Exiting");
	}

	public void errorAdvice(String msg) {
		currentTextEditor.footerPanel.dynLblSearchEsit.setForeground(GeneralConfig.ADVICE_FOOTER_KO_COLOR);
		currentTextEditor.footerPanel.dynLblSearchEsit.setText(msg);
		timeoutLblAdvice(GeneralConfig.ADVICE_FOOTER_TIMEOUT);
	}

	public void successAdvice(String msg) {
		currentTextEditor.footerPanel.dynLblSearchEsit.setForeground(GeneralConfig.ADVICE_FOOTER_OK_COLOR);
		currentTextEditor.footerPanel.dynLblSearchEsit.setText(msg);
		timeoutLblAdvice(GeneralConfig.ADVICE_FOOTER_TIMEOUT);
	}

	public void infoAdvice(String msg) {
		currentTextEditor.footerPanel.lblAdvice.setForeground(GeneralConfig.ADVICE_FOOTER_INFO_COLOR);
		currentTextEditor.footerPanel.lblAdvice.setText(msg);
		timeoutLblAdvice(GeneralConfig.ADVICE_FOOTER_TIMEOUT);
	}

	public void updateTabTooltip(int index) {
		CustomTabbedEditor currentTabEditor = currentTextEditor.getCurrentTabEditor();

		JPanel tabPanel = currentTabEditor.getPanelFromTabHeader(index);
		if (currentTabEditor.loadedTabObj.loadedFile != null && currentTabEditor.loadedTabObj.loadedFile.exists()) {
			tabPanel.setToolTipText(currentTabEditor.loadedTabObj.loadedFile.getAbsolutePath());
		} else {
			tabPanel.setToolTipText(CustomTabbedEditor.DEFAULT_NEW_FILE_NAME);
		}
	}

	public void updateCurrentUnsavedFromFileRead() {
		try {
			CustomTabbedEditor tabbedEditor = currentTextEditor.getCurrentTabEditor();
			boolean fileUnsaved = checkCurrentFileIsUnsaved();
			tabbedEditor.loadedTabObj.unsaved = fileUnsaved;

			currentTextEditor.getCurrentTabEditor().updateSavedLabelNTab(null);
		} catch (Exception e) {
			logger.error("Cannot update unsaved option for current file and current textArea", e);
		}
	}

	/**
	 * Reads the content from the current tabObject file, and compares it to the current JTextArea loaded content
	 * If a match is found, returns true, else false is returned.
	 * @return
	 * @throws IOException
	 */
	public boolean checkCurrentFileIsUnsaved() throws IOException {
		return !currentTextEditor.getCurrentTabEditor().isSameAsItsFile(currentTextEditor.getCurrentTabEditor().loadedTabObj);
	}

	public void timeoutLblAdvice(int millisec) {
		new Thread(new Runnable() {

			@Override
			public void run() {
				if (adviceTimer != null) {
					adviceTimer.stop();
				}
				adviceTimer = new Timer(millisec, (e) -> {
					currentTextEditor.footerPanel.dynLblSearchEsit.setText("");
				});
				adviceTimer.start();
			}
		}).start();
	}

	// END ADVICE TEMPORIZATION AND VISUALIZTION METHODS

	/**
	 * Retrieve header elements to hide contained in TextEditor
	 *
	 * @return
	 */
	public ArrayList<Component> getTxtEditorHeaderLevel1() {

		ArrayList<Component> headerList = new ArrayList<Component>();

		try {

			// JSEPARATORS
			List<JSeparator> jseparators = ReflectionUtils.retrieveFieldsByTypeContaininingFilter(currentTextEditor , JSeparator.class, NO_HIDE_ELEMENT, true, false);
			headerList.addAll(jseparators);
			headerList.add(currentTextEditor.headerPanel);

		} catch (IllegalArgumentException | IllegalAccessException e) {
			logger.error("Exception during retrieve of elements", e);
		}

		return headerList;
	}

	/**
	 * Retrieve all elements of type JButton or JComboBox contained in TextEditor
	 *
	 * @return
	 */
	public ArrayList<Component> getTxtEditorHeaderLevel2() {

		ArrayList<Component> headerList = new ArrayList<Component>();

		try {
			// JSEPARATORS
			List<JSeparator> jseparators = ReflectionUtils.retrieveFieldsByTypeContaininingFilter(currentTextEditor , JSeparator.class, NO_HIDE_ELEMENT, true, false);
			headerList.addAll(jseparators);

			// AD-HOC COMPONENTS
			headerList.add(currentTextEditor.subHeaderPanel);

		} catch (IllegalArgumentException | IllegalAccessException e) {
			logger.error("Exception during retrieve of elements", e);
		}

		return headerList;
	}

	/**
	 * Ad-hoc elements to hide
	 * @return List of components to hide/show with header main function
	 */
	public List<Component> getSpecificHeaderHideableObjs(){
		List<Component> hideableList = new ArrayList<Component>();
		TextEditor txtEditor = currentTextEditor;

		hideableList.add(txtEditor.subHeaderPanel.lblMargin);
		hideableList.add(txtEditor.subHeaderPanel.lblFontSize);
		hideableList.add(txtEditor.subHeaderPanel.labelTabSize);
		hideableList.add(txtEditor.subHeaderPanel.lBLMargin);
		hideableList.add(txtEditor.subHeaderPanel.lblSIZE);
		hideableList.add(txtEditor.subHeaderPanel.btnToggleFileView);

		return hideableList;
	}

	/**
	 * Retrieve all clickable elements in TextEditor
	 *
	 * @return
	 */
	public ArrayList<Component> getTxtEditorClickablesList() {

		ArrayList<Component> clickableList = new ArrayList<Component>();

		clickableList.addAll(getTxtEditorHeaderLevel1());
		clickableList.addAll(getTxtEditorHeaderLevel2());
		clickableList.add(currentTextEditor.footerPanel);

		return clickableList;
	}

	public void resetDividerColor() {
		if (currentTextEditor.splitPaneTreeAndVerticalSplit != null) {
			resetAllDIviderColors();
		}
	}

	public void applySelectedTheme(boolean forceThemeReload) {

		TabTextEditorObject loadedTabObj = currentTextEditor.getCurrentTabEditor().loadedTabObj;
		TextEditorOption txtOpt = currentTextEditor.currentConfiguration.getTextEditorOpt();
		// backup unsaved to avoid changing saved info with theme change
		boolean unsaved = loadedTabObj.unsaved;

		loadTheme(loadedTabObj.textArea, loadedTabObj.currentScrollPane.getGutter(), txtOpt, forceThemeReload);

		// retore unsaved info backup
		loadedTabObj.unsaved = unsaved;

		// the other panel (if open) shows the same theme: its tab in front now, the others when selected
		for (CustomTabbedEditor other : currentTextEditor.tabbedEditorsList) {
			TabTextEditorObject otherTab = other.loadedTabObj;
			if (other == currentTextEditor.getCurrentTabEditor() || otherTab == null || otherTab.isEmbeddedViewer()) {
				continue;
			}
			boolean otherUnsaved = otherTab.unsaved;
			loadTheme(otherTab.textArea, otherTab.currentScrollPane.getGutter(), txtOpt, forceThemeReload);
			otherTab.unsaved = otherUnsaved;
		}

		// Retrieve current pane type and call standard method to sync position and content
		getTypedIRightPanel().sync();

		Color textAreaBackground = currentTextEditor.leftFileTree.getBackground().darker();
		currentTextEditor.setBackground(textAreaBackground);
		currentTextEditor.getCurrentTabEditor().mainTabList.setBackground(textAreaBackground);
		currentTextEditor.mainPanel.setBackground(textAreaBackground);
		currentTextEditor.getCurrentTabEditor().mainTabList.setBackground(textAreaBackground);
		currentTextEditor.rightModuleScrollPane.setBackground(textAreaBackground);
	}

	/**
	 * nullable gutter
	 * @param gutter
	 * @param txtOpt
	 */
	public void loadTheme(RSyntaxTextArea txtArea, Gutter gutter, TextEditorOption txtOpt, boolean forceFileRefresh) {
		ThemesWrapper theme = (ThemesWrapper) currentTextEditor.subHeaderPanel.comboStylesScheme.getSelectedItem();
		File pathFile = new File(theme.path);

		// If none selected or style definition not found on file system -> use default
		if (theme.path.equals(Themes.NONE.defaultPath) || !pathFile.exists()) {
			txtArea.setHighlightCurrentLine(false);
			if (gutter != null) {
				gutter.setBackground(txtOpt.backCol.darker());
			}
			RsyntaxUtils.setBackground(txtArea, txtOpt.backCol);
			RsyntaxUtils.setForeground(txtArea, txtOpt.foreCol);
			txtArea.setForeground(txtOpt.foreCol);
			txtOpt.setSelectedTheme(theme.path);
		} else {
			txtArea.setHighlightCurrentLine(true);
			txtOpt.setSelectedTheme(theme.path);

			String preloadedXml = forceFileRefresh ? null : GeneralConfig.cachedThemeContent(theme.name, theme.path);

			if (preloadedXml != null) {
				// If available use lazy initialized in memory
				RsyntaxUtils.changeStyleViaThemeXmlString(txtArea, preloadedXml);
			}else {
				// if not available read from file
				RsyntaxUtils.changeStyleViaThemeXml(txtArea, theme.path);
			}
		}

		txtArea.repaint();
	}

	/** The name chosen by the user, with the extension of the current type only when it has none (".gitignore" and "app.properties" stay as typed) */
	public File adaptFileExt(File selectedFile) {
		String given = FilenameUtils.getExtension(selectedFile.getName());
		boolean hasExtension = !given.isEmpty() && !given.contains(" ");
		return hasExtension || SupportedFileTextEditor.fromKnownFileName(selectedFile) != null ? selectedFile
				: FileVarious.withExtension(selectedFile, currentTextEditor.CURRENT_EXT_OUT);
	}

	public void applyFileFormatToTextArea(RSyntaxTextArea textArea, boolean repaint) {
		SupportedFileTextEditor selected = (SupportedFileTextEditor) currentTextEditor.subHeaderPanel.comboFileFormat.getSelectedItem();
		textArea.setSyntaxEditingStyle(selected.syntax);
		textArea.revalidate();
		if(repaint)
			textArea.repaint();
	}

	/**
	 * If enabled, sync current file format to minimap
	 * @param repaint repaint or not miniMap
	 */
	public void applyFileFormatToMiniMap(boolean repaint) {
		if(isMiniTextAreaActive()) {
			applyFileFormatToTextArea(((MapTextAreaPanel)getTypedIRightPanel()).getTxtAreaMiniMap(), repaint);
		}
	}

	public void applyFileFormatFromCombo(boolean forceReload) {
		TabTextEditorObject loadedTabObj = currentTextEditor.getCurrentTabEditor().loadedTabObj;
		boolean unsaved = loadedTabObj.unsaved;

		SupportedFileTextEditor selected = (SupportedFileTextEditor) currentTextEditor.subHeaderPanel.comboFileFormat.getSelectedItem();
		String originalStyle = loadedTabObj.textArea.getSyntaxEditingStyle();

		logger.info("applyFileFormatFromCombo - START - " + selected.syntax);


		// Update text area autocomplete only if selected is different from current one
		if (forceReload || !originalStyle.equals(selected.syntax)) {
			loadedTabObj.textArea.setSyntaxEditingStyle(selected.syntax);
			RsyntaxUtils.addAutoCompletion(loadedTabObj.textArea, selected.languageWordsFile);
			logger.info("\n [APPLIED] => applyFileFormatFromCombo - addAutoCompletion and Style reapplied cause wanted is different from current textarea editing style"
					+ "\nCurrent textarea Style: " + loadedTabObj.textArea.getSyntaxEditingStyle()
					+ "\nWanted Style: " + selected.syntax + "\n\n"
					+ "\nForced reload=true");
		}else {
			logger.info("\n [SKIPPED] => applyFileFormatFromCombo - addAutoCompletion skipped cause wanted is equal to current textarea editing style"
					+ "\nCurrent textarea Style: " + loadedTabObj.textArea.getSyntaxEditingStyle()
					+ "\nWanted Style: " + selected.syntax + "\n\n");
		}

		// Update gui
		loadedTabObj.textArea.revalidate();
		currentTextEditor.CURRENT_EXT_OUT = selected.extension;
		currentTextEditor.footerPanel.lblAdvice.setText(I18n.fmt("editor.file_type", currentTextEditor.CURRENT_EXT_OUT));
		currentTextEditor.subHeaderPanel.btnSaveTextFileAs.setToolTipText(TextEditTooltips.tooltipSaveTextFileAs + " as " + currentTextEditor.CURRENT_EXT_OUT);

		loadedTabObj.unsaved = unsaved;

		applyFileFormatToMiniMap(true);

		logger.info("applyFileFormatFromCombo - FINISH - " + selected.syntax);
	}

	/** updates textArea reference in search/replace panels and other that must be in sync with current text area **/
	public void refreshTxtAreaReference() {

		if (currentTextEditor.subHeaderPanel.escapeReplacerPanel != null) {
			currentTextEditor.subHeaderPanel.escapeReplacerPanel.outputTextArea = getDialogManager().getTargetTextArea();
		}

		if (currentTextEditor.subHeaderPanel.pdfParserBox != null) {
			currentTextEditor.subHeaderPanel.pdfParserBox.outputTEXTarea = getDialogManager().getTargetTextArea();
		}

		if (currentTextEditor.subHeaderPanel.imageParserBox != null) {
			currentTextEditor.subHeaderPanel.imageParserBox.outputTEXTarea = getDialogManager().getTargetTextArea();
		}
	}

	public void applyCurrentGraphicsTextArea(RSyntaxTextArea textArea, boolean refreshStyle) {

		currentTextEditor.initGuiFromConfig(false, refreshStyle);
		textArea.revalidate();
		textArea.repaint();
	}

	public void updateDefaultTxtConfig(Font DEFAULT, Color DEFAULT_BCKG_COL, Color DEFAULT_FORE_COL, int margin) {
		TextEditorOption txtOpt = currentTextEditor.currentConfiguration.getTextEditorOpt();
		txtOpt.setFont(DEFAULT);
		txtOpt.setBackCol(DEFAULT_BCKG_COL);
		txtOpt.setForeCol(DEFAULT_FORE_COL);
		txtOpt.setMargin(margin);
	}

	public void setupTogglesOnMainMenu(boolean enabled) {
		ctx.app().menu.setTopRightTogglesEnabled(enabled);

		ctx.app().menu.setTopRightToggleTooltip(TextEditTooltips.tooltipToggleFooter, 0);
		ctx.app().menu.setTopRightToggleTooltip(TextEditTooltips.tooltipToggleSubHeader, 1);
		ctx.app().menu.setTopRightToggleTooltip(TextEditTooltips.tooltipToggleHeader, 2);

		if (enabled) {
			updateTogglesIconsFromConfig();

			MainGUI.toggleTopRightActions.set(0, () -> {
				hideOrShowFooterPanel();
			});
			MainGUI.toggleTopRightActions.set(1, () -> {
				hideOrShowHeaderPanelLevel2();
			});
			MainGUI.toggleTopRightActions.set(2, () -> {
				hideOrShowHeaderPanelLevel1();
			});
		}
	}

	public void updateTogglesIconsFromConfig() {
		try {
			TextEditorOption options = currentTextEditor.currentConfiguration.getTextEditorOpt();

			ctx.app().menu.setTopRightToggleIcon(options.footerVisible
					? IconsPathConfigurator.IMG_ICON_FOOTER_VISIBLE
					: IconsPathConfigurator.IMG_ICON_FOOTER_INVISIBLE, 0);

			ctx.app().menu.setTopRightToggleIcon(options.subHeaderVisible
					? IconsPathConfigurator.IMG_ICON_SUBHEAD_VISIBLE
					: IconsPathConfigurator.IMG_ICON_SUBHEAD_INVISIBLE, 1);

			ctx.app().menu.setTopRightToggleIcon(options.headerVisible
					? IconsPathConfigurator.IMG_ICON_HEAD_VISIBLE
					: IconsPathConfigurator.IMG_ICON_HEAD_INVISIBLE, 2);

		} catch (Exception e) {
			logger.error("Cannot update main menu toggles icons from text editor utils.", e);
		}
	}

}
