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
package maingUI;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.AbstractButton;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import maingUI.MainGuiShortcutsListener.Binding;
import screept.general.utils.WindowCreator;
import various.common.light.gui.ShortcutKeys;

/** The global shortcuts: table integrity, which menu entry each one clicks, and the dispatch rules (focus, release, Esc). */
public class MainGuiShortcutsListenerTest {

	static class StubNavigator extends MainGuiUtils {
		boolean focused = true;
		boolean textEditorActive = false;
		int immersiveToggles;
		int quickSearches;

		StubNavigator(AppContext ctx) {
			super(null, ctx);
		}

		@Override
		public boolean isMainFrameFocused() {
			return focused;
		}

		@Override
		public boolean isTextEditorActive(boolean withFocus) {
			return textEditorActive;
		}

		@Override
		public <T> void immersiveModeToggle() {
			immersiveToggles++;
		}

		@Override
		public void openQuickSearchIntoWorkspace() {
			quickSearches++;
		}
	}

	static class StubHost implements MainGuiShortcutsListener.Host {
		MainMenuBar menu;
		boolean immersive;
		boolean fullScreen;

		public MainMenuBar menu() {
			return menu;
		}

		public WindowCreator windows() {
			return null;
		}

		public boolean immersiveModeOn() {
			return immersive;
		}

		public boolean fullScreenOn() {
			return fullScreen;
		}
	}

	private final IdentityHashMap<AbstractButton, AtomicInteger> clicks = new IdentityHashMap<AbstractButton, AtomicInteger>();
	private final Map<Field, Object> savedStatics = new HashMap<Field, Object>();
	private JFrame frame;
	private FakeAppContext ctx;
	private StubNavigator navigator;
	private StubHost host;
	private MainGuiShortcutsListener listener;

	@Before
	public void setUp() throws Exception {
		frame = new JFrame("test");
		ctx = new FakeAppContext();
		ctx.frame = frame;
		navigator = new StubNavigator(ctx);
		ctx.navigator = navigator;
		host = new StubHost();
		host.menu = new MainMenuBar(ctx);
		equipEveryMenuEntry(host.menu);
		listener = new MainGuiShortcutsListener(host, ctx);
	}

	/** The menu tells the keys that really work */
	@Test
	public void menuHintsAreTheKeysOfTheShortcuts() {
		host.menu.addMenuShortcutsTips();
		StringBuilder wrong = new StringBuilder();
		for (Binding b : MainGuiShortcutsListener.BINDINGS) {
			if (b.item == null) {
				continue;
			}
			javax.swing.JMenuItem item = (javax.swing.JMenuItem) b.item.apply(host.menu);
			int modifiers = (b.mods.ctrl ? ShortcutKeys.MENU_MASK : 0) | (b.mods.alt ? java.awt.event.InputEvent.ALT_MASK : 0)
					| (b.mods.shift ? java.awt.event.InputEvent.SHIFT_MASK : 0);
			javax.swing.KeyStroke expected = javax.swing.KeyStroke.getKeyStroke(b.key, modifiers);
			if (!expected.equals(item.getAccelerator())) {
				wrong.append(expected).append(" shown as ").append(item.getAccelerator()).append('\n');
			}
		}
		org.junit.Assert.assertEquals("", wrong.toString());
	}

	/** The keys written in the menu are only a text (see CustomJmenuItem): each one needs its shortcut, or it does nothing */
	@Test
	public void everyKeyWrittenInTheMenuDoesSomething() {
		host.menu.addMenuShortcutsTips();
		Set<String> known = new HashSet<String>();
		// done by the editor (save), by SafetyScreepTShortcutsListener (restart) and by the operating system (exit)
		int ctrl = ShortcutKeys.MENU_MASK;
		int alt = java.awt.event.InputEvent.ALT_MASK;
		int shift = java.awt.event.InputEvent.SHIFT_MASK;
		int[][] others = { { KeyEvent.VK_S, ctrl }, { KeyEvent.VK_S, ctrl | shift }, { KeyEvent.VK_F5, alt }, { KeyEvent.VK_F6, alt }, { KeyEvent.VK_F4, alt } };
		for (int[] other : others) {
			known.add(javax.swing.KeyStroke.getKeyStroke(other[0], other[1]).toString());
		}
		for (Binding b : MainGuiShortcutsListener.BINDINGS) {
			known.add(javax.swing.KeyStroke.getKeyStroke(b.key, (b.mods.ctrl ? ctrl : 0) | (b.mods.alt ? alt : 0) | (b.mods.shift ? shift : 0)).toString());
		}
		StringBuilder dead = new StringBuilder();
		for (AbstractButton button : clicks.keySet()) {
			javax.swing.KeyStroke shown = button instanceof javax.swing.JMenuItem && !(button instanceof javax.swing.JMenu) ? ((javax.swing.JMenuItem) button).getAccelerator() : null;
			if (shown != null && !known.contains(shown.toString())) {
				dead.append(shown).append('\n');
			}
		}
		assertEquals("", dead.toString());
	}

	@After
	public void tearDown() throws Exception {
		for (Map.Entry<Field, Object> saved : savedStatics.entrySet()) {
			saved.getKey().set(null, saved.getValue());
		}
		frame.dispose();
	}

	/** The entries are built by the main window: here each button field gets a fresh instance that counts its clicks */
	private void equipEveryMenuEntry(MainMenuBar menu) throws Exception {
		for (Field f : MainMenuBar.class.getDeclaredFields()) {
			if (Modifier.isFinal(f.getModifiers()) || !AbstractButton.class.isAssignableFrom(f.getType())
					|| Modifier.isAbstract(f.getType().getModifiers())) {
				continue;
			}
			AbstractButton button;
			try {
				button = (AbstractButton) f.getType().getDeclaredConstructor().newInstance();
			} catch (NoSuchMethodException e) {
				try {
					// entries built from an action (CustomJmenuItem)
					button = (AbstractButton) f.getType().getDeclaredConstructor(javax.swing.AbstractAction.class).newInstance((Object) null);
				} catch (NoSuchMethodException e2) {
					continue;
				}
			}
			f.setAccessible(true);
			if (Modifier.isStatic(f.getModifiers())) {
				savedStatics.put(f, f.get(null));
			}
			final AtomicInteger counter = new AtomicInteger();
			button.addActionListener(e -> counter.incrementAndGet());
			clicks.put(button, counter);
			f.set(Modifier.isStatic(f.getModifiers()) ? null : menu, button);
		}
	}

	private static void flushEdt() throws Exception {
		SwingUtilities.invokeAndWait(() -> { });
	}

	private KeyEvent key(int id, int code, boolean ctrl, boolean alt, boolean shift) {
		int mods = (ctrl ? ShortcutKeys.MENU_DOWN_MASK : 0) | (alt ? InputEvent.ALT_DOWN_MASK : 0) | (shift ? InputEvent.SHIFT_DOWN_MASK : 0);
		return new KeyEvent(frame, id, System.currentTimeMillis(), mods, code, KeyEvent.CHAR_UNDEFINED);
	}

	private KeyEvent released(Binding b) {
		return key(KeyEvent.KEY_RELEASED, b.key, b.mods.ctrl, b.mods.alt, b.mods.shift);
	}

	private int totalClicks() {
		int n = 0;
		for (AtomicInteger c : clicks.values())
			n += c.get();
		return n;
	}

	// ------------------------------------------------------------------ the table

	@Test
	public void everyCombinationIsBoundOnlyOnce() {
		Set<String> seen = new HashSet<String>();
		for (Binding b : MainGuiShortcutsListener.BINDINGS) {
			assertTrue("duplicated " + b.mods + " + " + KeyEvent.getKeyText(b.key), seen.add(b.mods + "/" + b.key));
		}
		assertEquals(53, MainGuiShortcutsListener.BINDINGS.size());
	}

	@Test
	public void eachEventFindsExactlyItsOwnBindingAndNoModifierVariant() {
		for (Binding b : MainGuiShortcutsListener.BINDINGS) {
			assertSame(KeyEvent.getKeyText(b.key) + " " + b.mods, b, MainGuiShortcutsListener.find(released(b)));
			// with the other state of Alt or of Ctrl this binding is never found
			Binding otherAlt = MainGuiShortcutsListener.find(key(KeyEvent.KEY_RELEASED, b.key, b.mods.ctrl, !b.mods.alt, b.mods.shift));
			assertTrue("Alt is part of the shortcut", otherAlt != b);
			assertTrue("only Ctrl + O works without Alt", b.mods.alt || b.key == KeyEvent.VK_O);
			Binding other = MainGuiShortcutsListener.find(key(KeyEvent.KEY_RELEASED, b.key, !b.mods.ctrl, b.mods.alt, b.mods.shift));
			assertTrue(other == null || other != b);
		}
	}

	@Test
	public void keysThatAreNotShortcutsFindNothing() {
		assertNull(MainGuiShortcutsListener.find(key(KeyEvent.KEY_RELEASED, KeyEvent.VK_A, false, false, false)));
		assertNull(MainGuiShortcutsListener.find(key(KeyEvent.KEY_RELEASED, KeyEvent.VK_Z, true, true, true)));
	}

	/** AltGr arrives as Ctrl + Alt on Windows: a letter typed with it (Polish l with stroke, n with accent...) is not a shortcut */
	@Test
	public void aCharacterTypedWithAltGrIsNotAShortcut() {
		org.junit.Assume.assumeTrue(System.getProperty("os.name", "").startsWith("Windows"));
		int ctrlAlt = InputEvent.CTRL_DOWN_MASK | InputEvent.ALT_DOWN_MASK;
		for (Object[] k : new Object[][] { { KeyEvent.VK_L, '\u0142' }, { KeyEvent.VK_N, '\u0144' }, { KeyEvent.VK_S, '\u015b' }, { KeyEvent.VK_C, '\u0107' } }) {
			assertNull("" + k[1], MainGuiShortcutsListener.find(new KeyEvent(frame, KeyEvent.KEY_RELEASED, 0, ctrlAlt, (Integer) k[0], (Character) k[1])));
		}
		assertNull(MainGuiShortcutsListener.find(new KeyEvent(frame, KeyEvent.KEY_RELEASED, 0, ctrlAlt | InputEvent.SHIFT_DOWN_MASK, KeyEvent.VK_S, '\u015a')));
		// Italian and US: no character, or the control one of Ctrl
		for (char none : new char[] { KeyEvent.CHAR_UNDEFINED, '\u000c' }) {
			assertNotNull(MainGuiShortcutsListener.find(new KeyEvent(frame, KeyEvent.KEY_RELEASED, 0, ctrlAlt, KeyEvent.VK_L, none)));
		}
		// Alt + Shift always has the letter there, and types nothing
		assertNotNull(MainGuiShortcutsListener.find(new KeyEvent(frame, KeyEvent.KEY_RELEASED, 0, InputEvent.ALT_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK, KeyEvent.VK_E, 'E')));
		// the right Alt of a US keyboard, since Java 9
		assertNotNull(MainGuiShortcutsListener.find(new KeyEvent(frame, KeyEvent.KEY_RELEASED, 0,
				InputEvent.ALT_DOWN_MASK | InputEvent.ALT_GRAPH_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK, KeyEvent.VK_E, 'E')));
	}

	@Test
	public void knownShortcutsClickTheirEntry() throws Exception {
		listener.dispatchKeyEvent(key(KeyEvent.KEY_RELEASED, KeyEvent.VK_ENTER, false, true, true));
		assertEquals(1, clicks.get(host.menu.mntmFullScreenMode).get());
		assertEquals(1, totalClicks());

		listener.dispatchKeyEvent(key(KeyEvent.KEY_RELEASED, KeyEvent.VK_S, false, true, true));
		assertEquals(1, clicks.get(host.menu.getMntmCrypter()).get());
		assertEquals(2, totalClicks());

		listener.dispatchKeyEvent(key(KeyEvent.KEY_RELEASED, KeyEvent.VK_L, true, true, false));
		flushEdt();
		assertEquals(1, clicks.get(host.menu.mntmLogSearch).get());
		assertEquals(3, totalClicks());
	}

	@Test
	public void everyMenuShortcutClicksItsOwnEntryOnceAndNothingElse() throws Exception {
		int checked = 0;
		for (Binding b : MainGuiShortcutsListener.BINDINGS) {
			if (b.item == null) {
				continue;
			}
			AbstractButton target = b.item.apply(host.menu);
			assertNotNull(KeyEvent.getKeyText(b.key) + " " + b.mods + ": entry missing", target);
			int before = totalClicks();
			int targetBefore = clicks.get(target).get();

			listener.dispatchKeyEvent(released(b));
			flushEdt();

			assertEquals(KeyEvent.getKeyText(b.key) + " " + b.mods, targetBefore + 1, clicks.get(target).get());
			assertEquals(KeyEvent.getKeyText(b.key) + " " + b.mods + ": only one entry", before + 1, totalClicks());
			checked++;
		}
		assertEquals(48, checked);
	}

	@Test
	public void entriesOfDifferentShortcutsAreDifferent() {
		Set<AbstractButton> targets = java.util.Collections.newSetFromMap(new IdentityHashMap<AbstractButton, Boolean>());
		for (Binding b : MainGuiShortcutsListener.BINDINGS) {
			if (b.item != null) {
				assertTrue(KeyEvent.getKeyText(b.key) + " " + b.mods + " clicks an entry already bound", targets.add(b.item.apply(host.menu)));
			}
		}
	}

	// ------------------------------------------------------------------ the other actions

	@Test
	public void immersiveAndQuickSearchShortcutsAskTheNavigator() throws Exception {
		listener.dispatchKeyEvent(key(KeyEvent.KEY_RELEASED, KeyEvent.VK_M, false, true, true));
		flushEdt();
		assertEquals(1, navigator.immersiveToggles);

		listener.dispatchKeyEvent(key(KeyEvent.KEY_RELEASED, KeyEvent.VK_R, true, true, false));
		assertEquals(1, navigator.quickSearches);
		assertEquals(0, totalClicks());
	}

	// ------------------------------------------------------------------ dispatch rules

	@Test
	public void shortcutsFireOnReleaseNotOnPress() {
		listener.dispatchKeyEvent(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_ENTER, false, true, true));
		assertEquals(0, totalClicks());
		listener.dispatchKeyEvent(key(KeyEvent.KEY_RELEASED, KeyEvent.VK_ENTER, false, true, true));
		assertEquals(1, totalClicks());
	}

	@Test
	public void nothingFiresWhenTheMainFrameIsNotFocused() {
		navigator.focused = false;
		listener.dispatchKeyEvent(key(KeyEvent.KEY_RELEASED, KeyEvent.VK_ENTER, false, true, true));
		assertEquals(0, totalClicks());
	}

	@Test
	public void theEventIsNeverConsumed() {
		assertFalse(listener.dispatchKeyEvent(key(KeyEvent.KEY_RELEASED, KeyEvent.VK_ENTER, false, true, true)));
		assertFalse(listener.dispatchKeyEvent(key(KeyEvent.KEY_RELEASED, KeyEvent.VK_A, false, false, false)));
	}

	@Test
	public void escLeavesImmersiveModeThroughTheNavigatorOrTheEditor() {
		host.immersive = true;
		listener.dispatchKeyEvent(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_ESCAPE, false, false, false));
		assertEquals(1, navigator.immersiveToggles);
		assertEquals(0, clicks.get(host.menu.mntmFullScreenMode).get());
	}

	@Test
	public void escLeavesFullScreenOnlyWhenImmersiveModeIsOff() {
		host.fullScreen = true;
		listener.dispatchKeyEvent(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_ESCAPE, false, false, false));
		assertEquals(1, clicks.get(host.menu.mntmFullScreenMode).get());

		host.immersive = true;
		listener.dispatchKeyEvent(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_ESCAPE, false, false, false));
		assertEquals("immersive wins: full screen entry not clicked again", 1, clicks.get(host.menu.mntmFullScreenMode).get());
		assertEquals(1, navigator.immersiveToggles);
	}

	@Test
	public void escDoesNothingWhenTheFrameIsNotFocusedOrNoModeIsOn() {
		listener.dispatchKeyEvent(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_ESCAPE, false, false, false));
		assertEquals(0, navigator.immersiveToggles + totalClicks());

		host.immersive = true;
		host.fullScreen = true;
		navigator.focused = false;
		listener.dispatchKeyEvent(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_ESCAPE, false, false, false));
		assertEquals(0, navigator.immersiveToggles + totalClicks());
	}

	@Test
	public void aFailureInsideEscIsLoggedNotThrown() {
		host.immersive = true;
		ctx.navigator = new StubNavigator(ctx) {
			@Override
			public <T> void immersiveModeToggle() {
				throw new IllegalStateException("boom");
			}
		};
		listener.dispatchKeyEvent(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_ESCAPE, false, false, false));
	}

	@SuppressWarnings("unused")
	private static void unused(Component c) {
	}
}
