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
package screept.gui.hints;

import java.awt.AWTEvent;
import java.awt.Dimension;
import java.awt.KeyboardFocusManager;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.AWTEventListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.WindowEvent;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import javax.swing.AbstractButton;
import javax.swing.JFrame;
import javax.swing.JLayeredPane;
import javax.swing.JToggleButton;
import javax.swing.RootPaneContainer;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.apache.log4j.Logger;

import com.formdev.flatlaf.util.UIScale;

import gui.texteditor.commons.om.FeatureUse;
import initializer.configs.impl.INItializer;
import maingUI.AppContext;

/**
 * Guides the user from the first minute: the first time a section or a tool is opened, a card in the corner of its window presents
 * its best feature, and later a few more come after the features close to them ({@link HintEngine} decides). The card has arrows to
 * go through all the hints, never takes the focus, does not come in the middle of a word and goes away by itself.
 * Everything runs on the EDT.
 */
public final class HintCenter {

	private static final Logger logger = Logger.getLogger(HintCenter.class);

	/** Time to look at what has just been opened */
	private static final long LOOK_MS = 700;
	/** Without keys for this long: not in the middle of a word */
	private static final long TYPING_MS = 1500;
	/** After this long the hint is not about what the user is doing any more */
	private static final long PATIENCE_MS = 60000;
	private static final int SHOWN_MS = 30000;

	/** Sections of the main window; the others are the class names of the windows of the tools */
	public static final String HOME = "home";
	public static final String EDITOR = "editor";
	public static final String CRYPTER = "crypter";
	public static final String CONFIG = "config";

	/** What opens a feature: buttons and menu entries registered with {@link #watch}, or something to run */
	private static final Map<String, AbstractButton> BUTTONS = new HashMap<String, AbstractButton>();
	private static final Map<String, Runnable> ACTIONS = new HashMap<String, Runnable>();

	/** They live in the editor, which is created when it is first opened: until then there is no button to look at */
	private static final Set<String> IN_EDITOR = new HashSet<String>(Arrays.asList("symbols", "macros", "shortcuts", "map", "clipboard", "console", "templates"));

	private static HintCenter instance;

	private final AppContext ctx;
	private final HintEngine engine;
	private final Timer waiting = new Timer(250, e -> showWhenReady());
	private final Timer hiding = new Timer(SHOWN_MS, e -> hideUnlessRead());
	private final AWTEventListener typing = e -> lastKey = System.currentTimeMillis();
	private Hint pending;
	private long pendingSince;
	/** The section it presents, null when it comes after a feature */
	private String pendingSection;
	private Window pendingWindow;
	private long lastKey;
	private boolean started;
	private HintCard card;
	private Window host;
	private ComponentAdapter follower;

	private HintCenter(AppContext ctx) {
		this.ctx = ctx;
		this.engine = new HintEngine(Hint.ALL, System.currentTimeMillis());
		engine.load(ctx.config().getGenOpt().featureUses, ctx.config().getGenOpt().hintsSeen);
		hiding.setRepeats(false);
	}

	/** Called once, when the main window is ready */
	public static void install(AppContext ctx) {
		instance = new HintCenter(ctx);
		FeatureUse.setListener(HintCenter::used);
		Toolkit.getDefaultToolkit().addAWTEventListener(event -> {
			if (event.getID() == WindowEvent.WINDOW_OPENED) {
				Window window = ((WindowEvent) event).getWindow();
				instance.onEnter(window.getClass().getSimpleName(), window);
			}
		}, AWTEvent.WINDOW_EVENT_MASK);
	}

	/** The start is complete (loader closed, welcome answered): from now on the sections are presented, beginning with the one in front */
	public static void start(String section) {
		SwingUtilities.invokeLater(() -> {
			if (instance != null) {
				instance.started = true;
				enter(section);
			}
		});
	}

	/** A section of the main window is in front. On the EDT */
	public static void enter(String section) {
		if (instance != null) {
			instance.onEnter(section, instance.ctx.frame());
		}
	}

	/** The button (or menu entry) of a feature: its uses are counted, "Try it" presses it */
	public static void watch(String feature, AbstractButton button) {
		BUTTONS.put(feature, button);
		button.addActionListener(e -> used(feature));
	}

	/** What "Try it" does for a feature without a button of its own; the ones {@link #IN_EDITOR} run with the editor in front */
	public static void action(String feature, Runnable action) {
		ACTIONS.put(feature, action);
	}

	/** A feature was used */
	public static void used(String feature) {
		HintCenter center = instance;
		if (center == null) {
			return;
		}
		if (SwingUtilities.isEventDispatchThread()) {
			center.onUse(feature);
		} else {
			SwingUtilities.invokeLater(() -> center.onUse(feature));
		}
	}

	private static TeachDialog teachDialog;

	/** Help, "Teach me something new about ScreepT" */
	public static void teach() {
		if (instance != null) {
			instance.hide();
			if (teachDialog == null || !teachDialog.isDisplayable()) {
				teachDialog = new TeachDialog(instance.ctx.frame(), instance.engine, instance);
			}
			teachDialog.setVisible(true);
			teachDialog.toFront();
		}
	}

	private void onUse(String feature) {
		try {
			if (engine.used(feature)) {
				ctx.config().getGenOpt().featureUses = engine.usesAsText();
				ctx.config().writeSingleValue(INItializer.GEN_OPT, "featureUses", engine.usesAsText());
			}
			if (started && pending == null && !isCardVisible() && isEnabled()) {
				Hint hint = engine.suggestAfter(feature, System.currentTimeMillis());
				if (hint != null) {
					startWaiting(hint, null, ctx.frame());
				}
			}
		} catch (RuntimeException e) {
			logger.warn("Hints not available", e); // never in the way of what the user is doing
		}
	}

	/** The first time somewhere: its hint takes the place of the one about where the user was */
	private void onEnter(String section, Window window) {
		try {
			Hint hint = started && isEnabled() ? engine.suggestIn(section) : null;
			if (hint != null) {
				stopWaiting();
				startWaiting(hint, section, window);
			}
		} catch (RuntimeException e) {
			logger.warn("Hints not available", e);
		}
	}

	boolean isEnabled() {
		return ctx.config().getGenOpt().hintsEnabled;
	}

	void setEnabled(boolean enabled) {
		ctx.config().getGenOpt().hintsEnabled = enabled;
		ctx.config().writeSingleValue(INItializer.GEN_OPT, "hintsEnabled", enabled);
	}

	boolean canTry(Hint hint) {
		return IN_EDITOR.contains(hint.id) || ACTIONS.containsKey(hint.id) || BUTTONS.containsKey(hint.id) && BUTTONS.get(hint.id).isEnabled();
	}

	void tryIt(Hint hint) {
		if (IN_EDITOR.contains(hint.id)) {
			ctx.navigator().whenTextEditorReady(() -> open(hint.id));
		} else {
			open(hint.id);
		}
	}

	private static void open(String feature) {
		Runnable action = ACTIONS.get(feature);
		AbstractButton button = BUTTONS.get(feature);
		if (action != null) {
			action.run();
		} else if (button != null && !(button instanceof JToggleButton && button.isSelected())) { // a panel is opened, never closed
			button.doClick(0);
		}
	}

	// ------------------------------------------------------------------ the right moment

	private void startWaiting(Hint hint, String section, Window window) {
		pending = hint;
		pendingSection = section;
		pendingWindow = window;
		pendingSince = System.currentTimeMillis();
		lastKey = 0;
		Toolkit.getDefaultToolkit().addAWTEventListener(typing, AWTEvent.KEY_EVENT_MASK);
		waiting.start();
	}

	private void stopWaiting() {
		waiting.stop();
		Toolkit.getDefaultToolkit().removeAWTEventListener(typing);
		pending = null;
		pendingWindow = null;
	}

	private void showWhenReady() {
		long now = System.currentTimeMillis();
		if (!isEnabled() || engine.uses(pending.id) > 0 || now - pendingSince > PATIENCE_MS || !pendingWindow.isDisplayable()) {
			stopWaiting();
		} else if (now - pendingSince >= LOOK_MS && now - lastKey >= TYPING_MS && isGoodMoment(pendingWindow)) {
			Hint hint = pending;
			String section = pendingSection;
			Window window = pendingWindow;
			stopWaiting();
			show(hint, section, window);
		}
	}

	/** The window is the one in use; the main one also with its menu (no full screen, no immersive mode) */
	private boolean isGoodMoment(Window window) {
		if (!window.isShowing() || KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow() != window) {
			return false;
		}
		JFrame frame = ctx.frame();
		return window != frame || frame.getJMenuBar() != null && frame.getJMenuBar().isVisible() && !ctx.app().isFullScreen.get()
				&& !ctx.app().isImmersiveModeOn.get();
	}

	// ------------------------------------------------------------------ the card

	private boolean isCardVisible() {
		return card != null && host.isShowing();
	}

	private void show(Hint hint, String section, Window window) {
		hide();
		HintCard shown = new HintCard(engine.startingFrom(hint, section), this::canTry, chosen -> {
			hide();
			tryIt(chosen);
		}, this::moved, this::hide, () -> {
			hide();
			setEnabled(false);
		});
		if (!(window instanceof RootPaneContainer)) {
			return;
		}
		JLayeredPane layers = ((RootPaneContainer) window).getLayeredPane();
		Dimension size = shown.getPreferredSize();
		if (layers.getWidth() < size.width * 3 / 2 || layers.getHeight() < size.height * 2) {
			return; // it would hide the tool it is about: another time
		}
		card = shown;
		host = window;
		follower = new ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent e) {
				place(layers);
			}
		};
		layers.addComponentListener(follower);
		layers.add(card, JLayeredPane.PALETTE_LAYER);
		slideIn(layers);
		engine.shown(hint, section, System.currentTimeMillis());
		saveSeen();
		hiding.restart();
	}

	/** The arrows of the card */
	private void moved(Hint hint) {
		place(((RootPaneContainer) host).getLayeredPane());
		hiding.restart();
		read(hint);
	}

	/** On screen because the user asked for it: it will not come by itself */
	void read(Hint hint) {
		if (engine.seen(hint)) {
			saveSeen();
		}
	}

	private void saveSeen() {
		ctx.config().getGenOpt().hintsSeen = engine.seenAsText();
		ctx.config().writeSingleValue(INItializer.GEN_OPT, "hintsSeen", engine.seenAsText());
	}

	/** A short movement (less than a quarter of a second) makes it noticed */
	private void slideIn(JLayeredPane layers) {
		sliding = UIScale.scale(70);
		place(layers);
		Timer timer = new Timer(16, null);
		timer.addActionListener(e -> {
			sliding = sliding * 2 / 3;
			if (sliding == 0 || card == null) {
				sliding = 0;
				timer.stop();
			}
			place(layers);
		});
		timer.start();
	}

	private int sliding;

	private void place(JLayeredPane layers) {
		if (card != null) {
			Dimension size = card.getPreferredSize();
			int margin = UIScale.scale(16);
			card.setBounds(Math.max(0, layers.getWidth() - size.width - margin), Math.max(0, layers.getHeight() - size.height - 2 * margin + sliding), size.width, size.height);
			card.revalidate();
			card.repaint();
		}
	}

	private void hideUnlessRead() {
		if (card != null && card.getMousePosition(true) != null) {
			hiding.restart(); // the mouse is on it
		} else {
			hide();
		}
	}

	private void hide() {
		hiding.stop();
		if (card != null) {
			JLayeredPane layers = ((RootPaneContainer) host).getLayeredPane();
			layers.removeComponentListener(follower);
			layers.remove(card);
			layers.repaint(card.getBounds());
			card = null;
			follower = null;
			host = null;
		}
	}
}
