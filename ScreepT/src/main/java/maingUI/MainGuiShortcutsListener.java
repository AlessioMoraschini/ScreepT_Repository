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

import java.awt.KeyEventDispatcher;
import java.awt.event.KeyEvent;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import javax.swing.AbstractButton;
import javax.swing.SwingUtilities;

import gui.commons.dialogutils.GenericFileChooserDialog;
import screept.general.utils.WindowCreator;
import various.common.light.gui.ShortcutKeys;
import various.common.light.gui.listener.KeyListenerParent;

/**
 * The global shortcuts of the main window: a table of key + modifiers -> action (mostly a click on a menu entry).
 * They fire on key release, only when the main frame has the focus; Esc leaves immersive and full screen mode.
 */
public class MainGuiShortcutsListener extends KeyListenerParent implements KeyEventDispatcher {

	/** What the shortcuts act on: the main GUI in the application, a stub in the tests */
	interface Host {
		MainMenuBar menu();
		WindowCreator windows();
		boolean immersiveModeOn();
		boolean fullScreenOn();

		static Host of(MainGUI gui) {
			return new Host() {
				@Override
				public MainMenuBar menu() {
					return gui.menu;
				}

				@Override
				public WindowCreator windows() {
					return gui.windowCreator;
				}

				@Override
				public boolean immersiveModeOn() {
					return gui.isImmersiveModeOn.get();
				}

				@Override
				public boolean fullScreenOn() {
					return gui.isFullScreen.get();
				}
			};
		}
	}

	/** Modifiers of a shortcut: Ctrl is Cmd on macOS */
	enum Mods {
		A_S(false, true, true), C_A(true, true, false), C_A_S(true, true, true), C(true, false, false);

		final boolean ctrl;
		final boolean alt;
		final boolean shift;

		Mods(boolean ctrl, boolean alt, boolean shift) {
			this.ctrl = ctrl;
			this.alt = alt;
			this.shift = shift;
		}
	}

	/** One shortcut; menu entries also tell which one they click (null for the other actions) */
	static final class Binding {
		final int key;
		final Mods mods;
		final Consumer<MainGuiShortcutsListener> action;
		final Function<MainMenuBar, AbstractButton> item;

		Binding(int key, Mods mods, Consumer<MainGuiShortcutsListener> action, Function<MainMenuBar, AbstractButton> item) {
			this.key = key;
			this.mods = mods;
			this.action = action;
			this.item = item;
		}

		boolean matches(KeyEvent e) {
			return e.getKeyCode() == key && e.isAltDown() == mods.alt && ShortcutKeys.isCtrlDown(e) == mods.ctrl && e.isShiftDown() == mods.shift;
		}
	}

	private static Binding action(int key, Mods mods, Consumer<MainGuiShortcutsListener> action) {
		return new Binding(key, mods, action, null);
	}

	/** Click on a menu entry */
	private static Binding item(int key, Mods mods, Function<MainMenuBar, AbstractButton> item) {
		return new Binding(key, mods, l -> item.apply(l.host.menu()).doClick(0), item);
	}

	/** Click on a menu entry after the current event (entries that open windows) */
	private static Binding itemLater(int key, Mods mods, Function<MainMenuBar, AbstractButton> item) {
		return new Binding(key, mods, l -> SwingUtilities.invokeLater(() -> item.apply(l.host.menu()).doClick(0)), item);
	}

	static final List<Binding> BINDINGS = Collections.unmodifiableList(Arrays.asList(
		item(KeyEvent.VK_ENTER, Mods.A_S, m -> m.mntmFullScreenMode),
		// the editor has its own Ctrl+O (it can be changed there): this one is for the other pages
		action(KeyEvent.VK_O, Mods.C, l -> {
			if (!l.ctx.navigator().isTextEditorActive(false)) {
				l.host.menu().mntmOpenFile.doClick(0);
			}
		}),
		action(KeyEvent.VK_M, Mods.A_S, l -> SwingUtilities.invokeLater(() -> l.ctx.navigator().immersiveModeToggle())),
		item(KeyEvent.VK_1, Mods.A_S, m -> m.getMntmInspectCurrentConfiguration()),
		item(KeyEvent.VK_E, Mods.C_A_S, m -> m.getMntmExportPrjSub()),
		item(KeyEvent.VK_R, Mods.C_A_S, m -> m.getMntmReloadPrjSub()),
		item(KeyEvent.VK_O, Mods.C_A_S, m -> m.getMntmloadPrjSub()),
		item(KeyEvent.VK_S, Mods.C_A_S, m -> m.getMntmSaveCurrent()),
		item(KeyEvent.VK_W, Mods.C_A_S, m -> m.getMntmSaveCurrentAs()),
		item(KeyEvent.VK_D, Mods.C_A_S, m -> m.getMntmloadSrcrYptDefaultConf()),
		item(KeyEvent.VK_2, Mods.A_S, m -> m.getMntmGenOpt()),
		item(KeyEvent.VK_3, Mods.A_S, m -> m.getMntmCustomizeUIView()),
		item(KeyEvent.VK_S, Mods.A_S, m -> m.getMntmCrypter()),
		item(KeyEvent.VK_K, Mods.A_S, m -> m.getMntmgenerateKeyImageSub()),
		item(KeyEvent.VK_K, Mods.C_A_S, m -> m.getMntmgenerateKeyPswSub()),
		item(KeyEvent.VK_D, Mods.A_S, m -> m.getMntmViewKeyDictionary()),
		item(KeyEvent.VK_T, Mods.A_S, m -> m.getMntmTextEditor()),
		action(KeyEvent.VK_R, Mods.C_A, l -> l.ctx.navigator().openQuickSearchIntoWorkspace()),
		action(KeyEvent.VK_F, Mods.C_A, l -> l.host.windows().fileContentSearch()),
		action(KeyEvent.VK_S, Mods.C_A, l -> l.host.windows().newShellFrame(true)),
		itemLater(KeyEvent.VK_C, Mods.C_A, m -> m.mntmCalculator),
		itemLater(KeyEvent.VK_L, Mods.C_A, m -> m.mntmLogSearch),
		itemLater(KeyEvent.VK_N, Mods.C_A, m -> m.mntmQuickNotes),
		item(KeyEvent.VK_I, Mods.C_A_S, m -> m.getMntmTxtEditorImpExpCryptedWkspc()),
		item(KeyEvent.VK_Y, Mods.A_S, m -> m.getMntmhwInfo()),
		item(KeyEvent.VK_N, Mods.A_S, m -> m.getMntmnetInfo()),
		item(KeyEvent.VK_U, Mods.A_S, m -> m.getMntmHashChecker()),
		itemLater(KeyEvent.VK_P, Mods.C_A_S, m -> m.getMntmColorPicker()),
		itemLater(KeyEvent.VK_P, Mods.A_S, m -> m.getMntmClipboardStandalone()),
		item(KeyEvent.VK_O, Mods.A_S, m -> m.getMntmImageViewer()),
		itemLater(KeyEvent.VK_V, Mods.A_S, m -> m.mntmPasswordVault),
		itemLater(KeyEvent.VK_F, Mods.A_S, m -> m.mntmOfficeViewer),
		itemLater(KeyEvent.VK_G, Mods.A_S, m -> m.mntmDiskUsage),
		itemLater(KeyEvent.VK_A, Mods.A_S, m -> m.mntmMediaPlayer),
		itemLater(KeyEvent.VK_B, Mods.A_S, m -> m.mntmMediaConverter),
		item(KeyEvent.VK_0, Mods.A_S, m -> m.getMntmTouppercaseDirectory()),
		item(KeyEvent.VK_9, Mods.A_S, m -> m.getMntmMakeDirsFromPath()),
		item(KeyEvent.VK_8, Mods.A_S, m -> m.getMntmCopyDirStructure()),
		item(KeyEvent.VK_7, Mods.A_S, m -> m.getMntmDeleteDirectoryContentByExtension()),
		item(KeyEvent.VK_6, Mods.A_S, m -> m.getMntmDeleteDirectoryAllContentRecursive()),
		item(KeyEvent.VK_5, Mods.A_S, m -> m.getMntmEmptyDirectoryRecursive()),
		item(KeyEvent.VK_PERIOD, Mods.A_S, m -> m.getMntmAboutScreept()),
		item(KeyEvent.VK_E, Mods.A_S, m -> m.getMntmExportLog()),
		item(KeyEvent.VK_DELETE, Mods.A_S, m -> m.getMntmEraseLogs()),
		item(KeyEvent.VK_H, Mods.A_S, m -> m.getMntmReturnToWelcome()),
		item(KeyEvent.VK_4, Mods.C_A_S, m -> m.getMntmViewWebsite()),
		item(KeyEvent.VK_5, Mods.C_A_S, m -> m.getMntmLookForUpdates()),
		item(KeyEvent.VK_6, Mods.C_A_S, m -> m.getMntmLookForPlugins()),
		item(KeyEvent.VK_Q, Mods.A_S, m -> m.getMntmUserDocumentation()),
		item(KeyEvent.VK_0, Mods.C_A_S, m -> m.getMntmResetAllPanels()),
		item(KeyEvent.VK_9, Mods.C_A_S, m -> m.getMntmResetTextEditor()),
		item(KeyEvent.VK_8, Mods.C_A_S, m -> m.getMntmResetCrypterPanel()),
		item(KeyEvent.VK_7, Mods.C_A_S, m -> m.getMntmResetConfigManager())
	));

	private final Host host;

	private final AppContext ctx;

	public MainGuiShortcutsListener(MainGUI currentMainGui) {
		this(currentMainGui, AppContext.live());
	}

	/** With an explicit application context (tests can pass a fake) */
	public MainGuiShortcutsListener(MainGUI currentMainGui, AppContext ctx) {
		this(Host.of(currentMainGui), ctx);
	}

	MainGuiShortcutsListener(Host host, AppContext ctx) {
		super();
		logger.debug(this.getClass().getName() + " Started!");
		this.host = host;
		this.ctx = ctx;
	}

	/** The shortcut of this key event, null if none (or if the key writes a character) */
	static Binding find(KeyEvent e) {
		if (ShortcutKeys.writesCharacter(e)) {
			return null;
		}
		for (Binding b : BINDINGS) {
			if (b.matches(e)) {
				return b;
			}
		}
		return null;
	}

	@Override
	public boolean dispatchKeyEvent(final KeyEvent e) {

		// a terminal with the focus owns the keyboard: no shortcut of the other panels
		if (ShortcutKeys.isFocusOwnerCapturingKeys()) {
			return false;
		}

		if (GenericFileChooserDialog.blockEventsModal.get()) {
			return false;
		}

		updateKeyCode(e);

		if (e.getID() == KeyEvent.KEY_PRESSED && e.getKeyCode() == KeyEvent.VK_ESCAPE) {
			leaveSpecialModes();
		}

		// shortcuts fire once, on release, even if the keys are kept pressed
		if (e.getID() == KeyEvent.KEY_RELEASED && isShortcutKey(e) && ctx.navigator().isMainFrameFocused()) {
			Binding binding = find(e);
			if (binding != null) {
				binding.action.accept(this);
			}
		}

		// Pass the KeyEvent to the next KeyEventDispatcher in the chain
		return false;
	}

	/** Esc: out of immersive mode, or out of full screen when it is the only one on */
	private void leaveSpecialModes() {
		if (host.immersiveModeOn()) {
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

		if (host.fullScreenOn() && !host.immersiveModeOn()) {
			try {
				if (ctx.navigator().isMainFrameFocused()) {
					host.menu().mntmFullScreenMode.doClick(0);
					logger.debug("FullScreenMode exit triggered with \"esc\": current mainFrame is active!");
				} else {
					logger.warn("FullScreenMode esc skipped: current mainFrame is not active!");
				}
			} catch (Exception e2) {
				logger.error("Full screen esc skipped: an error occurred!", e2);
			}
		}
	}
}
