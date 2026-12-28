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

import java.awt.Color;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.print.PrinterException;
import java.lang.ref.WeakReference;

import javax.swing.AbstractAction;
import javax.swing.InputMap;
import javax.swing.JOptionPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.border.LineBorder;
import javax.swing.text.BadLocationException;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rtextarea.RTextArea;
import org.fife.ui.rtextarea.RTextScrollPane;

import org.apache.log4j.Logger;

import gui.texteditor.commons.dialogs.MacrosDialog;
import gui.texteditor.commons.dialogs.SequenceDialog;
import gui.texteditor.commons.dialogs.SymbolPicker;
import gui.texteditor.commons.utils.PrintSupport;
import gui.texteditor.commons.utils.SequenceNumbers;
import various.common.light.i18n.I18n;
import various.common.light.gui.RXTextUtilities;
import various.common.light.gui.ShortcutKeys;

/**
 * Editor features built on top of the text area: macros (record/play, shared by all the tabs), bookmarks in the gutter
 * and the symbol list. Keys: Ctrl+F9 starts/stops the recording, F9 plays the last macro, Ctrl+Shift+O opens the symbol list,
 * F2 / Shift+F2 / Ctrl+F2 (inherited from the text area) go to the next / previous bookmark and toggle it,
 * Ctrl+Shift+F2 removes them all ({@link Bookmarks}); F7 / Shift+F7 move between the changes since the save.
 */
public final class EditorExtras {

	public static final String ACT_MACRO_TOGGLE = "screept.macroToggle";
	public static final String ACT_MACRO_PLAY = "screept.macroPlay";
	public static final String ACT_SYMBOLS = "screept.goToSymbol";
	public static final String ACT_SELECT_NEXT = "screept.selectNext";
	public static final String ACT_PRINT = "screept.print";
	public static final String ACT_CLEAR_BOOKMARKS = "screept.clearBookmarks";
	public static final String ACT_NEXT_CHANGE = "screept.nextChange";
	public static final String ACT_PREV_CHANGE = "screept.previousChange";

	private static final Logger logger = Logger.getLogger(EditorExtras.class);

	private static final Color RECORDING_BORDER = new Color(210, 60, 60);
	private static final Color NORMAL_BORDER = Color.GRAY;

	/** Scroll pane of the tab where the recording started: its border is red while recording */
	private static WeakReference<RTextScrollPane> recordingPane = new WeakReference<RTextScrollPane>(null);

	private EditorExtras() {
	}

	/** Key bindings of the text area (called once for each text area) */
	public static void installKeys(final ColumnTextArea area) {
		InputMap im = area.getInputMap();
		// Ctrl+Del is "clear text" of the editor: without this the text area would also delete the rest of the line
		im.put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, ShortcutKeys.MENU_MASK), "none");
		im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F9, ShortcutKeys.MENU_MASK), ACT_MACRO_TOGGLE);
		im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F9, 0), ACT_MACRO_PLAY);
		im.put(KeyStroke.getKeyStroke(KeyEvent.VK_O, ShortcutKeys.MENU_MASK | KeyEvent.SHIFT_MASK), ACT_SYMBOLS);
		area.getActionMap().put(ACT_MACRO_TOGGLE, new AbstractAction() {
			@Override
			public void actionPerformed(ActionEvent e) {
				toggleMacro(area);
			}
		});
		area.getActionMap().put(ACT_MACRO_PLAY, new AbstractAction() {
			@Override
			public void actionPerformed(ActionEvent e) {
				playMacro(area);
			}
		});
		area.getActionMap().put(ACT_SYMBOLS, new AbstractAction() {
			@Override
			public void actionPerformed(ActionEvent e) {
				showSymbols(area);
			}
		});
		im.put(KeyStroke.getKeyStroke(KeyEvent.VK_N, KeyEvent.ALT_MASK), ACT_SELECT_NEXT);
		im.put(KeyStroke.getKeyStroke(KeyEvent.VK_P, ShortcutKeys.MENU_MASK), ACT_PRINT);
		area.getActionMap().put(ACT_SELECT_NEXT, new AbstractAction() {
			@Override
			public void actionPerformed(ActionEvent e) {
				FeatureUse.report("select.next");
				area.multiCaret.selectNext();
			}
		});
		area.getActionMap().put(ACT_PRINT, new AbstractAction() {
			@Override
			public void actionPerformed(ActionEvent e) {
				print(area);
			}
		});
		// the keys of the saved macros
		MacroLibrary.shared().register(area);
		// the keys the user changed replace the default ones
		EditorKeymap.register(area);
	}

	/** Action of an action map that runs the given work */
	public static AbstractAction action(Runnable work) {
		return new AbstractAction() {
			@Override
			public void actionPerformed(ActionEvent e) {
				work.run();
			}
		};
	}

	/** Caret at the start of a line, in the middle of the view, opening the folds that hide it */
	public static void goToLine(RTextArea area, int line) {
		try {
			int offset = area.getLineStartOffset(Math.max(0, Math.min(line, area.getLineCount() - 1)));
			if (area instanceof RSyntaxTextArea && ((RSyntaxTextArea) area).isCodeFoldingEnabled()) {
				((RSyntaxTextArea) area).getFoldManager().ensureOffsetNotInClosedFold(offset);
			}
			area.setCaretPosition(offset);
			RXTextUtilities.centerLineFullInScrollPane(area);
			area.requestFocusInWindow();
		} catch (BadLocationException e) {
			logger.warn("Cannot go to line " + line, e);
		}
	}

	/** Bookmarks in the gutter, see {@link Bookmarks} */
	public static void installBookmarks(RTextScrollPane scrollPane) {
		Bookmarks.install(scrollPane);
	}

	public static boolean isRecording() {
		return RTextArea.isRecordingMacro();
	}

	public static boolean hasMacro() {
		return RTextArea.getCurrentMacro() != null && !RTextArea.getCurrentMacro().getMacroRecords().isEmpty();
	}

	/** Starts the recording, or stops it when already recording */
	public static void toggleMacro(ColumnTextArea area) {
		FeatureUse.report("macros");
		if (RTextArea.isRecordingMacro()) {
			RTextArea.endRecordingMacro();
			paintRecording(recordingPane.get(), false);
			recordingPane = new WeakReference<RTextScrollPane>(null);
		} else {
			RTextArea.beginRecordingMacro();
			RTextScrollPane pane = (RTextScrollPane) SwingUtilities.getAncestorOfClass(RTextScrollPane.class, area);
			recordingPane = new WeakReference<RTextScrollPane>(pane);
			paintRecording(pane, true);
		}
	}

	/** Plays the last recorded macro on the given text area (a recording in progress is stopped first) */
	public static void playMacro(ColumnTextArea area) {
		if (RTextArea.isRecordingMacro()) {
			toggleMacro(area);
		}
		if (hasMacro()) {
			area.playbackLastMacro();
		}
	}

	/** Opens the list of the functions/classes/titles of the text, to jump to one of them */
	public static void showSymbols(ColumnTextArea area) {
		FeatureUse.report("symbols");
		SymbolPicker.show(SwingUtilities.getWindowAncestor(area), area);
	}

	/** Window with the list of the saved macros: play (also N times), save the last recorded one, give it a key */
	public static void showMacros(ColumnTextArea area) {
		MacrosDialog.show(SwingUtilities.getWindowAncestor(area), area, MacroLibrary.shared());
	}

	/** Asks for the numbers and writes them: in the rectangle of the column editor, at every caret, or at the start of the selected lines */
	public static void insertNumbers(ColumnTextArea area) {
		SequenceNumbers numbers = SequenceDialog.ask(SwingUtilities.getWindowAncestor(area));
		if (numbers == null) {
			return; // cancelled by user
		}
		if (area.hasRectangle()) {
			area.rectangularNumber(numbers);
		} else if (area.multiCaret.hasExtras()) {
			area.multiCaret.insertSequence(numbers);
		} else {
			numberLines(area, numbers);
		}
	}

	/** Writes a number at the start of each line of the selection (of the line of the caret when nothing is selected) */
	public static void numberLines(ColumnTextArea area, SequenceNumbers numbers) {
		try {
			int selStart = area.getSelectionStart();
			int selEnd = area.getSelectionEnd();
			int first = area.getLineOfOffset(selStart);
			int last = area.getLineOfOffset(selEnd);
			if (selEnd > selStart && last > first && selEnd == area.getLineStartOffset(last)) {
				last--; // the selection ends at the beginning of a line: that line is not part of it
			}
			String[] texts = numbers.texts(last - first + 1);
			area.beginAtomicEdit();
			try {
				for (int line = last; line >= first; line--) {
					area.getDocument().insertString(area.getLineStartOffset(line), texts[line - first], null);
				}
			} finally {
				area.endAtomicEdit();
			}
		} catch (javax.swing.text.BadLocationException e) {
			logger.warn("Cannot number the lines", e);
		}
	}

	/** Print dialog of the system, then the text on paper (black on white whatever the theme is) */
	public static void print(ColumnTextArea area) {
		try {
			PrintSupport.print(area, null); // false = the user cancelled the dialog: nothing to say
		} catch (PrinterException | RuntimeException e) {
			logger.warn("Cannot print", e);
			Window owner = SwingUtilities.getWindowAncestor(area);
			JOptionPane.showMessageDialog(owner, I18n.fmt("print.error", String.valueOf(e.getMessage())), I18n.t("common.error"), JOptionPane.ERROR_MESSAGE);
		}
	}

	private static void paintRecording(RTextScrollPane pane, boolean recording) {
		if (pane != null) {
			pane.setBorder(new LineBorder(recording ? RECORDING_BORDER : NORMAL_BORDER, 2));
		}
	}
}
