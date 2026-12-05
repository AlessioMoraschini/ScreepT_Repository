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

import various.common.light.gui.ShortcutKeys;
import java.awt.KeyEventDispatcher;
import java.awt.event.KeyEvent;

import javax.swing.SwingUtilities;

import gui.commons.dialogutils.GenericFileChooserDialog;
import various.common.light.gui.listener.KeyListenerParent;

public class MainGuiShortcutsListener extends KeyListenerParent implements KeyEventDispatcher {

	MainGUI currentGui;

	private final AppContext ctx;

	public MainGuiShortcutsListener(MainGUI currentMainGui) {
		this(currentMainGui, AppContext.live());
	}

	/** With an explicit application context (tests can pass a fake) */
	public MainGuiShortcutsListener(MainGUI currentMainGui, AppContext ctx) {
		super();
		logger.debug(this.getClass().getName() + " Started!");
		currentGui = currentMainGui;
		this.ctx = ctx;
	}

	@Override
	  public boolean dispatchKeyEvent(final KeyEvent e) {

		// a terminal with the focus owns the keyboard: no shortcut of the other panels
		if(ShortcutKeys.isFocusOwnerCapturingKeys()) {
			return false;
		}

		if(GenericFileChooserDialog.blockEventsModal.get()) {
			return false;
		}

		updateKeyCode(e);

//////////////// LISTENER FOR KEY PRESSED EVENT - ONLY WHEN IS CORRECT TO CONTINUE FIRE EVENT WHILE PRESSISNG  //////////////////////////

		if (e.getID() == KeyEvent.KEY_PRESSED) {

			// WIN + ARROW Pressed: trigger resize
//			if(isOtherPressed(KeyEvent.VK_WINDOWS) && isArrowLR(e.getKeyCode())) {
//				currentGui.resizeMainFrameDefaults();
//				return true;
//			}

			/*
			 *  EXIT TOGGLE MODE -> ESC and TOGGLE MODE ACTIVE
			 */
			if(e.getKeyCode() == 27 && currentGui.isImmersiveModeOn.get()) {
				try {
					if (ctx.navigator().isMainFrameFocused()) {
						if (ctx.navigator().isTextEditorActive(true)) {
							ctx.textEditor().textEditorUtils.setImmersiveMode(false);
						} else {
							ctx.navigator().immersiveModeToggle();
						}
						logger.debug("Immersive mode exit triggered with \"esc\": current mainFrame is active!");
					} else {
						logger.warn("Immersive mode esc skipped: current mainFrame is not active!");
					}
				} catch (Exception e2) {
					logger.error("Immersive mode esc skipped: an error occurred!", e2);
				}
			}

			/*
			 *  EXIT - FULL SCREEN WITHOUT IMMERSIVE MODE
			 */
			if(e.getKeyCode() == 27 && currentGui.isFullScreen.get() && !currentGui.isImmersiveModeOn.get()) {
				try {
					if (ctx.navigator().isMainFrameFocused()) {
						ctx.app().menu.mntmFullScreenMode.doClick();
						logger.debug("FullScreenMode exit triggered with \"esc\": current mainFrame is active!");
					} else {
						logger.warn("FullScreenMode esc skipped: current mainFrame is not active!");
					}
				} catch (Exception e2) {
					logger.error("Immersive mode esc skipped: an error occurred!", e2);
				}
			}

		}

////////////////LISTENER FOR KEY RELEASED EVENT - WHEN NEED TO TRIGGER ONLY ONE TIME EVEN WHILE KEEPING PRESSED  //////////////////////////

		if (e.getID() == KeyEvent.KEY_RELEASED) {

			// HERE SHORTCUTS KEY WITH CTR|ALT|SHIFT
			if (isShortcutKey(e) && ctx.navigator().isMainFrameFocused()) {

				/**
				 *  TOGGLE FULL SCREEN : Alt+Shift+Enter
				 */
				if (e.getKeyCode() == 10 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.mntmFullScreenMode.doClick();
				}

				/*
				 *  IMMERSIVE MODE ON/OFF -> Ctrl+shift+Alt+M
				 */
				else if(e.getKeyCode() == 77 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					SwingUtilities.invokeLater(new Runnable() {
						@Override
						public void run() {
							ctx.navigator().immersiveModeToggle();
						}
					});
				}


			// FIRST MENU SECTION - FILE //

				/**
				 *  OPEN CONFIG-MANAGER : ALT+SHIFT+1
				 */
				else if (e.getKeyCode() == 49 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmInspectCurrentConfiguration().doClick();
				}

				/**
				 *  EXPORT CURRENT CONFIGURATION : Ctrl+Alt+Shift+E
				 */
				else if (e.getKeyCode() == 69 && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmExportPrjSub().doClick();
				}

				/**
				 *  RELOAD CURRENT CONFIGURATION : Ctrl+Alt+Shift+R
				 */
				else if (e.getKeyCode() == 82 && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmReloadPrjSub().doClick();
				}

				/**
				 *  LOAD CUSTOM CONFIGURATION : Ctrl+Alt+Shift+O
				 */
				else if (e.getKeyCode() == 79 && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmloadPrjSub().doClick();
				}

				/**
				 *  SAVE CURRENT CONFIGURATION : Ctrl+Alt+Shift+S
				 */
				else if (e.getKeyCode() == 83 && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmSaveCurrent().doClick();
				}

				/**
				 *  SAVE CURRENT CONFIGURATION AS: Ctrl+Alt+Shift+W
				 */
				else if (e.getKeyCode() == 87 && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmSaveCurrentAs().doClick();
				}

				/**
				 *  LOAD BUILT-IN DEFAULT CONFIGURATION: Ctrl+Alt+Shift+D
				 */
				else if (e.getKeyCode() == 68 && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmloadSrcrYptDefaultConf().doClick();
				}

			// SECOND MENU SECTION - OPTIONS //

				/**
				 *  OPEN GENERAL OPTIONS : ALT+SHIFT+2
				 */
				else if (e.getKeyCode() == 50 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmGenOpt().doClick();
				}
				/**
				 *  OPEN GUI OPTIONS : ALT+SHIFT+3
				 */
				else if (e.getKeyCode() == 51 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmCustomizeUIView().doClick();
				}

			// THIRD MENU SECTION - SCREEPT //

				/**
				 *  OPEN CRYPTER : ALT+SHIFT+S
				 */
				else if (e.getKeyCode() == 83 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmCrypter().doClick();
				}

				/**
				 *  OPEN KEY-GEN : ALT+SHIFT+K
				 */
				else if (e.getKeyCode() == 75 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmgenerateKeyImageSub().doClick();
				}

				/**
				 *  OPEN PSW-KEY-GEN : ALT+SHIFT+K
				 */
				else if (e.getKeyCode() == 75 && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmgenerateKeyPswSub().doClick();
				}

				/**
				 *  OPEN KEY-DICIONARY : ALT+SHIFT+D
				 */
				else if (e.getKeyCode() == 68 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmViewKeyDictionary().doClick();
				}

			// FOURTH MENU SECTION - VARIOUS //

				/**
				 *  OPEN TEXT-EDITOR : ALT+SHIFT+T
				 */
				else if (e.getKeyCode() == 84 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmTextEditor().doClick();
				}

				/*
				 * 	Fast file search -> CTRL+ALT+R
				 */
				else if (e.getKeyCode() == KeyEvent.VK_R && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && !e.isShiftDown()) {
					ctx.navigator().openQuickSearchIntoWorkspace();
				}

				/**
				 * OPEN FILE-CONTENT-SEARCH - Ctrl+Alt+F
				 */
				else if(e.getKeyCode() == KeyEvent.VK_F && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && !e.isShiftDown()) {
					currentGui.windowCreator.fileContentSearch();
				}

				/**
				 * OPEN SHELL FRAME - Ctrl+Alt+S
				 */
				else if(e.getKeyCode() == KeyEvent.VK_S && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && !e.isShiftDown()) {
					currentGui.windowCreator.newShellFrame(true);
				}

				/*
				 *  OPEN CALCULATOR -> Ctrl+Alt+C
				 */
				else if (e.getKeyCode() == 67 && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && !e.isShiftDown()) {
					SwingUtilities.invokeLater(new Runnable() {
						@Override
						public void run() {
							currentGui.menu.mntmCalculator.doClick();
						}
					});
				}

				/*
				 *  OPEN LOGSEARCH -> Ctrl+Alt+L
				 */
				else if (e.getKeyCode() == KeyEvent.VK_L && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && !e.isShiftDown()) {
					SwingUtilities.invokeLater(() -> currentGui.menu.mntmLogSearch.doClick());
				}

				/*
				 *  TOGGLE QUICK NOTES -> Ctrl+Alt+N
				 */
				else if (e.getKeyCode() == KeyEvent.VK_N && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && !e.isShiftDown()) {
					SwingUtilities.invokeLater(() -> currentGui.menu.mntmQuickNotes.doClick());
				}

				/**
				 *  OPEN IMPORT/EXPORT crypted workspace: TEXT-EDITOR : CTRL+ALT+SHIFT+I
				 */
				else if (e.getKeyCode() == 73 && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmTxtEditorImpExpCryptedWkspc().doClick();
				}

				/**
				 *  OPEN SYS-INFO : ALT+SHIFT+Y
				 */
				else if (e.getKeyCode() == 89 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmhwInfo().doClick();
				}
				/**
				 *  OPEN NET-INFO : ALT+SHIFT+N
				 */
				else if (e.getKeyCode() == 78 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmnetInfo().doClick();
				}

				/**
				 *  OPEN HASH CHECKER PANEL : ALT+SHIFT+U
				 */
				else if (e.getKeyCode() == 85 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmHashChecker().doClick();
				}

				/*
				 *  OPEN COLOR SAMPLER -> Ctrl+Alt+Shift+P
				 */
				else if(e.getKeyCode() == 80 && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					SwingUtilities.invokeLater(new Runnable() {
						@Override
						public void run() {
							currentGui.menu.getMntmColorPicker().doClick();
						}
					});
				}

				/*
				 *  CLIPBOARDS StANDALONE PANEL -> Alt+Shift+P
				 */
				else if(e.getKeyCode() == 80 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					SwingUtilities.invokeLater(new Runnable() {
						@Override
						public void run() {
							currentGui.menu.getMntmClipboardStandalone().doClick();
						}
					});
				}

				// MEDIA - CONVERTERS //
				/**
				 *  OPEN IMAGE STUDIO : ALT+SHIFT+O
				 */
				else if (e.getKeyCode() == KeyEvent.VK_O && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmImageViewer().doClick();
				}

				// FILE & FOLDER ACTIONS
				/**
				 *  UPPERCASE DIRECTORY : ALT+SHIFT+0
				 */
				else if (e.getKeyCode() == 48 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmTouppercaseDirectory().doClick();
				}

				/**
				 *  MAKE DIRS FROM PATH : CTRL+ALT+SHIFT+9
				 */
				else if (e.getKeyCode() == 57 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmMakeDirsFromPath().doClick();
				}

				/**
				 *  COPY DIR STRUCTURE : CTRL+ALT+SHIFT+8
				 */
				else if (e.getKeyCode() == 56 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmCopyDirStructure().doClick();
				}

				/**
				 *  DELETE DIR CONTENT BY EXTENSION : CTRL+ALT+SHIFT+7
				 */
				else if (e.getKeyCode() == 55 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmDeleteDirectoryContentByExtension().doClick();
				}

				/**
				 *  DELETE ALL DIR CONTENT : CTRL+ALT+SHIFT+6
				 */
				else if (e.getKeyCode() == 54 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmDeleteDirectoryAllContentRecursive().doClick();
				}

				/**
				 *  EMPTY FOLDERS CONTENT : CTRL+ALT+SHIFT+5
				 */
				else if (e.getKeyCode() == 53 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmEmptyDirectoryRecursive().doClick();
				}

			// FIFTH MENU SECTION - HELP //

				/**
				 *  OPEN ABOUT INFO : ALT+SHIFT+.
				 */
				else if (e.getKeyCode() == 46 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmAboutScreept().doClick();
				}

				/**
				 *  EXPORT LOGS : ALT+SHIFT+E
				 */
				else if (e.getKeyCode() == 69 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmExportLog().doClick();
				}

				/**
				 *  ERASE LOGS : ALT+SHIFT+CANC
				 */
				else if (e.getKeyCode() == 127 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmEraseLogs().doClick();
				}

				/**
				 *  RETURN TO HOME PAGE : ALT+SHIFT+H
				 */
				else if (e.getKeyCode() == 72 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmReturnToWelcome().doClick();
				}

				/**
				 *  VIEW WEBSITE : CTRL+ALT+SHIFT+4
				 */
				else if (e.getKeyCode() == 52 && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmViewWebsite().doClick();
				}

				/**
				 *  LOOK FOR UPDATES : CTRL+ALT+SHIFT+5
				 */
				else if (e.getKeyCode() == 53 && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmLookForUpdates().doClick();
				}

				/**
				 *  LOOK FOR PLUGINS : CTRL+ALT+SHIFT+6
				 */
				else if (e.getKeyCode() == 54 && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmLookForPlugins().doClick();
				}

				/**
				 *  OPEN MANUAL : ALT+SHIFT+Q
				 */
				else if (e.getKeyCode() == 81 && e.isAltDown() && !ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmUserDocumentation().doClick();
				}

				// RESET PANELS SHORTCUTS //


				/**
				 *  RESET ALL : ALT+SHIFT+0
				 */
				else if (e.getKeyCode() == 48 && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmResetAllPanels().doClick();
				}

				/**
				 *  RESET TXT EDITOR : ALT+SHIFT+9
				 */
				else if (e.getKeyCode() == 57 && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmResetTextEditor().doClick();
				}

				/**
				 *  RESET CRYPTER : ALT+SHIFT+8
				 */
				else if (e.getKeyCode() == 56 && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmResetCrypterPanel().doClick();
				}

				/**
				 *  RESET CONFIG MANAGER : ALT+SHIFT+7
				 */
				else if (e.getKeyCode() == 55 && e.isAltDown() && ShortcutKeys.isCtrlDown(e) && e.isShiftDown()) {
					currentGui.menu.getMntmResetConfigManager().doClick();
				}
			}
		}

		// Pass the KeyEvent to the next KeyEventDispatcher in the chain
	    return false;
	}

}
