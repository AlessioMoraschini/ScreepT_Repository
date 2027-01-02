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
package screept.gui.easteregg;

import java.awt.Color;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.HashMap;
import java.util.Map;

import javax.swing.JFrame;
import javax.swing.JMenuBar;

import various.common.light.easteregg.scores.EggLeaderboard;
import various.common.light.easteregg.scores.EggScores;
import various.common.light.gui.ScreenMemory;

/**
 * Window of an easter egg game: dark terminal look, opens on the monitor used last, one instance per game,
 * ESC closes it, a "Leaderboard" entry on the top right opens the scores of all the games. Subclasses stop their timers in {@link #onClosed()}, so nothing keeps running after the window is gone.
 */
abstract class EggFrame extends JFrame {

	private static final long serialVersionUID = 1L;

	static final Color BACKGROUND = new Color(0x101418);
	static final Color PANEL = new Color(0x171C22);
	static final Color TEAL = new Color(0x2FB5A8);
	static final Color TEXT = new Color(0xDDF5F1);
	static final Color MUTED = new Color(0x6FA39C);
	static final Color AMBER = new Color(0xF2B84B);
	static final Color RED = new Color(0xFF6E6E);
	static final Color GREEN = new Color(0x5FD38D);

	private static final Map<Class<?>, EggFrame> OPEN = new HashMap<>();

	private final java.awt.Dimension contentSize;

	/** Brings the window of this game to the front when it is already open */
	static boolean focusIfOpen(Class<?> game) {
		EggFrame open = OPEN.get(game);
		if (open != null) {
			open.setState(JFrame.NORMAL);
			open.toFront();
			return true;
		}
		return false;
	}

	static Font mono(int style, int size) {
		Font consolas = new Font("Consolas", style, size);
		return "Consolas".equalsIgnoreCase(consolas.getFamily()) ? consolas : new Font(Font.MONOSPACED, style, size);
	}

	/** Width of a game made of labels and buttons: their texts follow the size of the interface */
	static int scaled(int width) {
		return Math.round(width * Math.max(1f, com.formdev.flatlaf.util.UIScale.getZoomFactor()));
	}

	protected EggFrame(String title, String gameId, int width, int height) {
		super(title);
		getContentPane().setBackground(BACKGROUND);
		setDefaultCloseOperation(DISPOSE_ON_CLOSE);
		setResizable(false);
		contentSize = new java.awt.Dimension(width, height);
		getContentPane().setPreferredSize(contentSize);

		// the leaderboard of all the games, always on the top right
		JMenuBar menuBar = new JMenuBar();
		EggLeaderboard.addTo(menuBar, this, gameId);
		setJMenuBar(menuBar);
		pack();
		ScreenMemory.centerOnLastScreen(this);

		getRootPane().registerKeyboardAction(e -> dispose(),
				javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
				javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW);

		OPEN.put(getClass(), this);
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosed(WindowEvent e) {
				OPEN.remove(EggFrame.this.getClass());
				onClosed();
			}
		});
	}

	/** Installs a content panel keeping the size the game asked for (a replaced content pane would lose it) */
	protected void useContent(javax.swing.JComponent content) {
		content.setPreferredSize(contentSize);
		setContentPane(content);
		pack();
		ScreenMemory.centerOnLastScreen(this);
	}

	/** Stop timers and release what the game holds */
	protected void onClosed() {
	}

	////////// BEST SCORES ////////////////

	static int bestScore(String game) {
		return EggScores.best(game);
	}

	/** Saves the score of a finished run in the leaderboard, returns true on a new record */
	static boolean saveBestScore(String game, int score, String detail) {
		return EggScores.record(game, score, detail) == 1;
	}
}
