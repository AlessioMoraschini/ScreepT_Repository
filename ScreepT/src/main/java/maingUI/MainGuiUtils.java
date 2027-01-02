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
import java.awt.Component;
import java.awt.KeyboardFocusManager;
import java.awt.event.ComponentListener;
import java.awt.event.KeyListener;
import java.awt.event.MouseListener;
import java.awt.event.MouseWheelListener;
import java.io.File;
import java.util.ArrayList;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;


import gui.commons.frameutils.utils.GuiUtilsExtended;
import gui.commons.guistyle.GUIStyleSettingsExtended;
import gui.texteditor.commons.filesearch.name.FileNameSearchDialog;
import gui.texteditor.commons.om.TabTextEditorObject;
import gui.texteditor.commons.tabbededitor.CustomTabbedEditor;
import initializer.configs.impl.INItializer;
import resources.GeneralConfig;
import screept.gui.hints.HintCenter;
import screept.gui.panels.ConfigurationManagerPanel;
import screept.gui.utils.BetaNotice;
import screept.gui.panels.CrypterPanel;
import screept.gui.panels.TextEditor;
import various.common.light.gui.GuiUtils;
import various.common.light.utility.log.SafeLogger;

public class MainGuiUtils {

	// MainGuiUtils logger
	static SafeLogger logger = new SafeLogger(MainGuiUtils.class);

	public MainGUI mainAppReference;


	private final AppContext ctx;

	public MainGuiUtils(MainGUI mainApp) {
		this(mainApp, AppContext.live());
	}

	public MainGuiUtils(MainGUI mainApp, AppContext ctx) {
		mainAppReference = mainApp;
		this.ctx = ctx;
	}


	public <T> void immersiveModeToggle() {

		SwingUtilities.invokeLater(new Runnable() {

			@Override
			public void run() {
				// start correct panel
				if(isTextEditorActive(true)) {
					mainAppReference.menu.mntmFullScreenMode.doClick(0);
					fullScreenToggleMenuBar();

				}else if(isTextEditorActive(true)) {
					ctx.textEditor().textEditorUtils.toggleImmersiveMode();

				}else if(isCrypterActive(true)) {
					mainAppReference.menu.mntmFullScreenMode.doClick(0);
					fullScreenToggleMenuBar();

				}else {
					mainAppReference.menu.mntmFullScreenMode.doClick(0);
					fullScreenToggleMenuBar();
				}

			}
		});
	}

	public void fullScreenToggleMenuBar() {
		// Ensure menu bar visible when not full screen
		if (mainAppReference.isFullScreen.get() || !mainAppReference.menu.menuBar.isVisible()) {
			mainAppReference.menu.menuBar.setVisible(true);
			mainAppReference.isImmersiveModeOn.set(false);
		} else {
			mainAppReference.menu.menuBar.setVisible(false);
			mainAppReference.isImmersiveModeOn.set(true);
		}
	}

	/**
	 * Use this function to reset panel to initial state
	 * @param <T>
	 * @param target if null all will be resetted, else use this to specify class to reset
	 */
	public <T> void resetPanel(Class<T>target, JFrame instance) {
		final boolean txtEditor, crypter, configuration, home;

		String targetStr = (target != null)? target.getName() : "All Panels";
		logger.info(" Starting reset -> " +targetStr);

		txtEditor = (instance.getContentPane().getComponent(0).equals(ctx.textEditor()))? true : false;
		crypter = (instance.getContentPane().getComponent(0).equals(ctx.crypter()))? true : false;
		configuration = (instance.getContentPane().getComponent(0).equals(ctx.configManager()))? true : false;
		home = (!txtEditor && !crypter && !configuration)? true : false;

		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {

				if ((target == null || TextEditor.class.equals(target)) && !keepTabsForReset()) {
					return;
				}
				// start correct panel
				if(ConfigurationManagerPanel.class.equals(target)) {
					startConfigManagerPanel(true);
				}else if(TextEditor.class.equals(target)) {
					startTextEditor(true);
				}else if(CrypterPanel.class.equals(target)) {
					startCrypterPanel(true);
				}else if(target == null) {
					startConfigManagerPanel(true);
					startCrypterPanel(true);
					startTextEditor(true);
				}

				// Now select last selected before refresh
				if (txtEditor) {
					mainAppReference.menu.getMntmTextEditor().doClick(0);
				} else if (crypter) {
					mainAppReference.menu.getMntmCrypter().doClick(0);
				} else if (configuration) {
					mainAppReference.menu.getMntmInspectCurrentConfiguration().doClick(0);
				} else if (home) {
					mainAppReference.menu.getMntmReturnToWelcome().doClick(0);
				}

				mainAppReference.menu.menuBar.revalidate();
				mainAppReference.menu.menuBar.repaint();
			}
		});


		logger.info("Reset finished [" +targetStr + "]");
	}

	public void startConfigManagerPanel(boolean forceStart) {

		ctx.frame().setCursor(GuiUtilsExtended.CURSOR_WAIT);

		mainAppReference.isOnHomePage.set(false);

		// reset all listeners
		if (forceStart) {
			removeAllListeners(ctx.configManager());
		}

		if (ctx.configManager() == null || forceStart) {
			ctx.setConfigManager(new ConfigurationManagerPanel(ctx.config(), mainAppReference));
		}

		ctx.configManager().splitPane.setDividerLocation(300);
		ctx.configManager().textArea.revalidate();
		ctx.configManager().textArea.repaint();

		replaceMainPanel(ctx.configManager());

    	ctx.config().getGenOpt().setLastPanelOpened(ConfigurationManagerPanel.class);
    	ctx.config().writeSingleValue(INItializer.GEN_OPT, "lastPanelOpened", ConfigurationManagerPanel.class.getCanonicalName());

    	ctx.configManager().initGuiFromConfig();

    	resetMainAppCursor();

    	ctx.frame().setCursor(GuiUtilsExtended.CURSOR_DEFAULT);
	}

	public boolean isOnHomePage(boolean withFocus) {
		return mainAppReference.isOnHomePage.get() && (!withFocus || isMainFrameFocused());
	}

	/** Also called by other threads: while a module replaces another there is nothing in the main panel */
	private boolean isShown(Class<?> module) {
		java.awt.Component[] shown = getMainPanel().getComponents();
		return shown.length > 0 && module.isInstance(shown[0]);
	}

	public boolean isTextEditorActive(boolean withFocus) {
		return isShown(TextEditor.class) && (!withFocus || isMainFrameFocused());
	}
	public boolean isCrypterActive(boolean withFocus) {
		return isShown(CrypterPanel.class) && (!withFocus || isMainFrameFocused());
	}
	public boolean isConfManagerActive(boolean withFocus) {
		return isShown(ConfigurationManagerPanel.class) && (!withFocus || isMainFrameFocused());
	}

	/**
	 * True when the main frame is the active window. The focus owner alone is not enough: switching panel (e.g. back to the
	 * home page with a shortcut) removes the focused component, leaving the active frame with no focus owner until the user clicks.
	 */
	public boolean isMainFrameFocused() {
		JFrame mainFrame = ctx.frame();
		return mainFrame.isActive() || GuiUtils.isFocusedOnTop(mainFrame);
	}

	/** Replaces the part of the title after the first two "-" separated parts (name - version - suffix) */
	public void updateTitleRightPart(String newSuffix) {
		JFrame frame = ctx.frame();
		String[] parts = frame.getTitle().split("-");
		StringBuilder title = new StringBuilder();
		for (int i = 0; i < 2 && i < parts.length; i++) {
			title.append(parts[i].trim()).append(" - ");
		}
		frame.setTitle(title.append(newSuffix).toString());
	}

	/** True while the window is being prepared at start: the module is built at once, before the window is shown. */
	private volatile boolean inlineStart;

	/** Runs now when the start is in progress (already on the event thread), else a moment later. */
	private void onEdt(Runnable r) {
		if (inlineStart && SwingUtilities.isEventDispatchThread()) {
			r.run();
		} else {
			SwingUtilities.invokeLater(r);
		}
	}

	/**
	 * At start the module chosen for it (text editor, crypter...) must be complete before the window appears, so the home
	 * page is never shown, frozen and half drawn, while the module loads. Call on the event thread.
	 */
	public void startInline(Runnable start) {
		inlineStart = true;
		try {
			start.run();
		} finally {
			inlineStart = false;
		}
	}

	public void startCrypterPanel(final boolean forceStart) {

		mainAppReference.isOnHomePage.set(false);

		onEdt(new Runnable() {
			@Override
			public void run() {
				ctx.frame().setCursor(GuiUtilsExtended.CURSOR_WAIT);
				try {

				// reset all listeners
				if (forceStart) {
					removeAllListeners(ctx.crypter());
				}

				// reset shortcut listener
				if (forceStart && ctx.crypter() != null && ctx.crypter().shortcutsListener != null) {
					KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(ctx.crypter().shortcutsListener);
					removeAllListeners(ctx.crypter());
				}

				if (ctx.crypter() == null || forceStart) {
					if(ctx.crypter() != null) {
						try {
							ctx.crypter().finalize();
						} catch (Throwable e) {
							logger.warn("Can't finalize before to start text editor");
						}
					}
					ctx.setCrypter(new CrypterPanel(ctx.config(), mainAppReference));
				}

				replaceMainPanel(ctx.crypter());
				ctx.config().getGenOpt().setLastPanelOpened(CrypterPanel.class);
				ctx.config().writeSingleValue(INItializer.GEN_OPT, "lastPanelOpened", CrypterPanel.class.getCanonicalName());
				ctx.crypter().initGuiFromConfig();

				} finally {
					// whatever happened while loading, the pointer must not stay a "loading" one
					resetMainAppCursor();
				}

				// beta disclaimer, unless the user asked not to see it again (not on a restart of the panel)
				if (!forceStart) {
					BetaNotice.CRYPTER.accept(ctx.frame(), ctx.config());
				}
			}
		});
	}

	/**
	 * Runs the action on the EDT as soon as the text editor exists. Never waits on the EDT: the editor is created there
	 * ({@link #startTextEditor}), so a wait would block both forever.
	 */
	public void whenTextEditorLoaded(Runnable action) {
		whenTextEditorLoaded(action, 0);
	}

	private void whenTextEditorLoaded(Runnable action, int attempt) {
		SwingUtilities.invokeLater(() -> {
			if (ctx.textEditor() != null) {
				action.run();
			} else if (attempt < 1000) {
				whenTextEditorLoaded(action, attempt + 1);
			} else {
				logger.warn("Text editor not loaded, action not run");
			}
		});
	}

	/** The editor made again opens the tabs of now, not the ones of the start; the texts without a file are put aside as at the exit. @return false if the user cancels */
	boolean keepTabsForReset() {
		if (ctx.textEditor() == null || ctx.textEditor().isPreloading) {
			return true;
		}
		if (!UnsavedWorkGuard.askUnsavedTextFiles()) {
			return false;
		}
		ArrayList<String> texts = new ArrayList<String>();
		for (TabTextEditorObject tab : UnsavedWorkGuard.allTabs()) {
			if (tab.loadedFile == null && tab.unsaved && tab.tempFile != null) {
				texts.add(tab.tempFile.getAbsolutePath());
			}
		}
		ctx.config().getTextEditorOpt().setOpenedTempFileList(texts);
		try {
			MainGuiManager.backupOpenedFilesInConfig();
		} catch (RuntimeException e) {
			logger.error("Cannot remember the open files", e);
		}
		return true;
	}

	public void startTextEditor(final boolean forceRestart) {

		mainAppReference.isOnHomePage.set(false);

		onEdt(new Runnable() {
			@Override
			public void run() {
				ctx.frame().setCursor(GuiUtilsExtended.CURSOR_WAIT);

				// reset shortcut listener
				if (forceRestart && ctx.textEditor() != null && ctx.textEditor().shortcutsListener != null) {
					KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(ctx.textEditor().shortcutsListener);
					removeAllListeners(ctx.textEditor());
				}
				if (ctx.textEditor() == null || forceRestart) {
					if(ctx.textEditor() != null) {
						try {
							ctx.textEditor().finalize();
						} catch (Throwable e) {
							logger.warn("Can't finalize before to start text editor");
						}
					}
					ctx.setTextEditor(new TextEditor(mainAppReference, ctx.config(), () -> isTextEditorActive(true)));
				}
				onEdt(new Runnable() {
					@Override
					public void run() {
						replaceMainPanel(ctx.textEditor());
						ctx.textEditor().initGuiFromConfig(true, true);
						CrashRecovery.startWith(ctx.textEditor());
					}
				});

				ctx.frame().setCursor(GuiUtilsExtended.CURSOR_DEFAULT);
				ctx.config().getGenOpt().setLastPanelOpened(TextEditor.class);
				ctx.config().writeSingleValue(INItializer.GEN_OPT, "lastPanelOpened", TextEditor.class.getCanonicalName());
			}
		});
	}

	public synchronized void openFilesInTextEditor(File[] filesToLoad, Runnable postOpenAction) {

		if(!ctx.navigator().isTextEditorActive(false)) {
			ctx.navigator().startTextEditor(ctx.textEditor() == null);
		}

		whenTextEditorLoaded(()->{
			ctx.textEditor().getCurrentTabEditor().loadFiles(filesToLoad);

			SwingUtilities.invokeLater(()->{
				Runnable action = postOpenAction != null ? postOpenAction : () -> {};
				action.run();
			});
		});
	}

	/** Shows the text editor (starting it if needed) with the given folder as its workspace */
	public void openFolderAsWorkspace(File folder) {
		whenTextEditorReady(()->{
			if(!ctx.textEditor().setWorkspace(folder))
				logger.warn("Cannot open as workspace: " + folder);
		});
	}

	/** Shows the text editor (starting it if needed) with the file in a tab; an encrypted file asks for its password */
	public void openFileInTextEditorWhenReady(File file) {
		whenTextEditorReady(()-> ctx.textEditor().getCurrentTabEditor().loadFiles(new File[] {file}));
	}

	/**
	 * Runs the action once the text editor is shown and has finished restoring its session: while it restores, encrypted
	 * files are refused without a word (no password prompt at launch).
	 */
	public void whenTextEditorReady(Runnable action) {
		if(!ctx.navigator().isTextEditorActive(false)) {
			ctx.navigator().startTextEditor(ctx.textEditor() == null);
		}
		final long deadline = System.currentTimeMillis() + 20000;
		javax.swing.Timer timer = new javax.swing.Timer(150, null);
		timer.addActionListener(e -> {
			if (ctx.textEditor() != null && !ctx.textEditor().isPreloading) {
				timer.stop();
				action.run();
			} else if (System.currentTimeMillis() > deadline) {
				timer.stop();
				logger.warn("Text editor not ready, action not run");
			}
		});
		timer.start();
	}

	public void openQuickSearchIntoWorkspace() {

		SwingUtilities.invokeLater(()->{
			// the dialog needs the configuration of the text editor: it is started first when it is not loaded yet
			if(ctx.textEditor() == null)
				startTextEditor(false);
			whenTextEditorLoaded(this::showQuickSearchDialog);
		});
	}

	private void showQuickSearchDialog() {
		FileNameSearchDialog dialog = new FileNameSearchDialog(
				ctx.app().getMainFrame(),
				ctx.textEditor().currentConfiguration);
		dialog.setTitle(I18n.t("editor.search_files_by_name") + " - " + GeneralConfig.APPLICATION_NAME);
		dialog.setDoubleClickItemAction((file) ->{
			ctx.navigator().openFilesInTextEditor(new File[] {file}, null);
		});

		dialog.setLocationRelativeTo(ctx.frame());
		dialog.setVisible(true);
	}

	public JPanel getMainPanel() {
		return (JPanel) ctx.frame().getContentPane();
	}

	/** Section of the hints now in the main window */
	String sectionInFront() {
		return isTextEditorActive(false) ? HintCenter.EDITOR : isCrypterActive(false) ? HintCenter.CRYPTER
				: isConfManagerActive(false) ? HintCenter.CONFIG : HintCenter.HOME;
	}

	public void replaceMainPanel(JPanel newMainPanel) {
		JPanel contentPane = getMainPanel();
		contentPane.removeAll();
    	contentPane.add(newMainPanel);
    	contentPane.revalidate();
    	contentPane.repaint();
    	HintCenter.enter(sectionInFront());

    	// ENABLE/DISABLE TOP RIGH TOGGLES AND RESIZE CUSTOMIZED FOR PANEL
    	if(newMainPanel instanceof TextEditor) {
    		((TextEditor)newMainPanel).textEditorUtils.setupTogglesOnMainMenu(true);
    		mainAppReference.resizeMainFrameDefaults();

    	} else if(newMainPanel instanceof CrypterPanel) {
    		mainAppReference.menu.setTopRightTogglesEnabled(false);
    		mainAppReference.resizeMainFrameDefaults();

    	} else {
    		mainAppReference.menu.setTopRightTogglesEnabled(false);
    	}
	}

	/**
	 * Use this to retrieve all panels thare are restartable using the method
	 * ResetPanel(String className) -> just use a class name from the given arrayList or ALL
	 * the reset all panels
	 * @return
	 */
	@Deprecated
	public static ArrayList<String> getResettablePanels() {
		ArrayList<String> resettablePanels = new ArrayList<String>();
		resettablePanels.add(TextEditor.class.getSimpleName());
		resettablePanels.add(CrypterPanel.class.getSimpleName());
		resettablePanels.add(ConfigurationManagerPanel.class.getSimpleName());
		return resettablePanels;
	}

	public void removeAllListeners(Component target) {
		if(target == null) {
			return;
		}
		ComponentListener[] listeners = target.getComponentListeners();
		for(ComponentListener listener : listeners) {
			target.removeComponentListener(listener);
		}

	}

	public void resetMainAppCursor() {
		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				ctx.frame().setCursor(GuiUtilsExtended.CURSOR_DEFAULT);
				clearStuckWaitCursors(ctx.frame());
			}
		});
	}

	/** A component left with a "loading" pointer of its own hides the normal one: gives each its natural pointer back. */
	private static void clearStuckWaitCursors(java.awt.Component c) {
		if (c.isCursorSet() && c.getCursor().getType() == java.awt.Cursor.WAIT_CURSOR) {
			c.setCursor(c instanceof javax.swing.text.JTextComponent ? java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.TEXT_CURSOR) : null);
		}
		if (c instanceof java.awt.Container) {
			for (java.awt.Component child : ((java.awt.Container) c).getComponents()) {
				clearStuckWaitCursors(child);
			}
		}
	}

	public void refreshGUIlaf() {
		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				boolean isNimbus = GUIStyleSettingsExtended.isNimbus(ctx.config().getGuiOpt().getPreferredStyle());
				boolean isDarkNimbus = ctx.config().getGuiOpt().isDarkGuiNimbus();

				if(isNimbus) {
					if (isDarkNimbus) {
						GUIStyleSettingsExtended.setDarkNimbus(ctx.config().getGuiOpt().nimbusSize);
					}else {
						GUIStyleSettingsExtended.setLightNimbus(ctx.config().getGuiOpt().nimbusSize);
					}
				}else {
					GUIStyleSettingsExtended.setStyle(ctx.config().getGuiOpt().getPreferredStyle(), ctx.config().getGuiOpt().nimbusSize);
				}

				GUIStyleSettingsExtended.updateAllWindowsLaf();
			}
		});
	}

	public void removeKeyListeners(Component target) {
		if(target == null) {
			return;
		}
		KeyListener[] listeners = target.getKeyListeners();
		for(KeyListener listener : listeners) {
			target.removeKeyListener(listener);
		}
	}

	public void removeMouseListeners(Component target) {
		if(target == null) {
			return;
		}
		MouseListener[] listeners = target.getMouseListeners();
		for(MouseListener listener : listeners) {
			target.removeMouseListener(listener);
		}
	}

	public void removeMouseWheelListeners(Component target) {
		if(target == null) {
			return;
		}
		MouseWheelListener[] listeners = target.getMouseWheelListeners();
		for(MouseWheelListener listener : listeners) {
			target.removeMouseWheelListener(listener);
		}
	}

	/** True when the File Editor is not in view and still holds work (unsaved files, or text in an untitled tab) that blocks its cleanup */
	public boolean isTextEditorKeptForWork() {
		return ctx.textEditor() != null && !isTextEditorActive(false) && !isAllSavedInTextEditor();
	}

	public boolean isAllSavedInTextEditor() {
		if (ctx.textEditor() == null || ctx.textEditor().getCurrentTabEditor() == null) {
			return true;
		}

		CustomTabbedEditor currentTabEditor = ctx.textEditor().getCurrentTabEditor();

		boolean thereAreUnsaved;
		boolean atLeastOneTemp;

		thereAreUnsaved = false;
		atLeastOneTemp = false;
		for (TabTextEditorObject tabElement : UnsavedWorkGuard.allTabs()) {
			if (tabElement.unsaved) {
				thereAreUnsaved = true;
			}
			if (tabElement.loadedFile == null && UnsavedWorkGuard.hasText(tabElement)) {
				atLeastOneTemp = true;
			}
		}

		return !(thereAreUnsaved || atLeastOneTemp);
	}

	/**
	 * Check if panels that are currently loaded (!= null) can be de-referenced (if nothing to save is found, or no file to crypt currently loaded)
	 */
	public Boolean deReferenceUnusedPanels() {

		if(!UnsavedWorkGuard.askUnsavedTextFiles())
			// If user presses cancel button do nothing
			return null;

		Boolean somethingCleaned = Boolean.FALSE;

		if(ctx.configManager() != null && !isConfManagerActive(false)) {
			ctx.setConfigManager(null);
			somethingCleaned = Boolean.TRUE;
		}

		if(ctx.crypter() != null && !isCrypterActive(false) && ctx.crypter().panelVDragNDropPane.getAllNodes().length == 0) {
			try {
				ctx.crypter().finalize();
			} catch (Throwable e) {
				logger.warn("Cannot finalize crypter panel", e);
			}
			ctx.setCrypter(null);
			somethingCleaned = Boolean.TRUE;
		}

		if(ctx.textEditor() != null && !isTextEditorActive(false) && isAllSavedInTextEditor()) {
			try {
				MainGuiManager.backupOpenedFilesInConfig(); // the same tabs come back when the editor is opened again
			} catch (RuntimeException e) {
				logger.error("Cannot remember the open files", e);
			}
			try {
				ctx.textEditor().finalize();
			} catch (Throwable e) {
				logger.warn("Cannot finalize text editor panel", e);
			}
			ctx.setTextEditor(null);
			somethingCleaned = Boolean.TRUE;
		}

		return somethingCleaned;
	}


}
