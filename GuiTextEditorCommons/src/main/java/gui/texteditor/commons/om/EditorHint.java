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
package gui.texteditor.commons.om;

import java.awt.Point;
import java.awt.Rectangle;

import javax.swing.JToolTip;
import javax.swing.Popup;
import javax.swing.PopupFactory;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.text.BadLocationException;
import javax.swing.text.JTextComponent;

/** Small message shown for a moment under the caret ("Change 2 of 5"): silent, it takes no focus and one at a time */
public final class EditorHint {

	private static final int SHOWN_MS = 1500;

	private static Popup current;
	private static Timer closing;

	private EditorHint() {
	}

	public static void show(JTextComponent area, String text) {
		show(area, text, SHOWN_MS);
	}

	/** A longer text needs more time to be read */
	public static void show(JTextComponent area, String text, int shownMs) {
		// later: the view may still have to scroll to the caret
		SwingUtilities.invokeLater(() -> {
			hide();
			if (!area.isShowing()) {
				return;
			}
			try {
				Rectangle caret = area.modelToView(area.getCaretPosition());
				if (caret == null) {
					return;
				}
				JToolTip tip = area.createToolTip();
				tip.setTipText(text);
				Point origin = area.getLocationOnScreen();
				current = PopupFactory.getSharedInstance().getPopup(area, tip, origin.x + caret.x + 12, origin.y + caret.y + caret.height + 4);
				current.show();
				closing = new Timer(shownMs, e -> hide());
				closing.setRepeats(false);
				closing.start();
			} catch (BadLocationException e) {
				// the text changed meanwhile: no hint
			}
		});
	}

	private static void hide() {
		if (closing != null) {
			closing.stop();
			closing = null;
		}
		if (current != null) {
			current.hide();
			current = null;
		}
	}
}
