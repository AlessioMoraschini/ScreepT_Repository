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

import various.common.light.gui.ShortcutKeys;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Shape;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntFunction;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultCaret;
import javax.swing.text.Element;
import javax.swing.text.Highlighter;
import javax.swing.text.Highlighter.HighlightPainter;
import javax.swing.text.JTextComponent;

import org.apache.commons.lang3.StringUtils;
import org.apache.log4j.Logger;
import org.fife.ui.rsyntaxtextarea.RSyntaxDocument;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.RSyntaxUtilities;
import org.fife.ui.rsyntaxtextarea.Token;

import gui.commons.frameutils.utils.GuiUtilsExtended;
import resources.GeneralConfig;
import various.common.light.gui.RXTextUtilities;
import various.common.light.gui.dialogs.font.om.FontMetricsWrapper;
import various.common.light.om.ICommonShortcuts;
import various.common.light.utility.string.StringWorker.EOL;

public class ColumnTextArea extends RSyntaxTextArea {
	private static final long serialVersionUID = -2828990655552935752L;

	// ColumnTextArea logger creation
	static Logger logger = Logger.getLogger(ColumnTextArea.class);

	static {
		// the text areas created from now on also know the languages defined by the user
		gui.texteditor.commons.udl.UserLanguages.install();
	}

	public static int UNDO_LIMIT = 4000;

	public static int INTERLINE = 2;

	/** Characters read again and again to find a bracket, about 0.2 seconds */
	private static final long MAX_BRACKET_STEPS = 100000000L;
	private static final int LONG_LINE = 5000;

	public AtomicBoolean isRectangularModeOn = new AtomicBoolean(true);
	RSyntaxTextArea thisTextArea;
	DefaultCaret customCaret;

	public CustomUndoManager undoManager;

	public int lastStartPosition = 0;

	/** Extra carets (Ctrl+Shift+click); null for the text areas built without the shortcuts support */
	public MultiCaret multiCaret;

	ICommonShortcuts shortctusInterface;

	private ColumnTextAreaShortcutsListener shortcutsListener;
	private boolean listeningShortcuts;

	/** What the painting going on was asked to draw, see {@link ClippedTokenPainter} */
	private java.awt.Rectangle paintedClip;

	public ColumnTextArea(boolean rectangularSelectionActive) {
		super();
		thisTextArea = this;
		ClippedTokenPainter.install(this, () -> paintedClip);
		setRectangularSelectionMode(rectangularSelectionActive);

		addKeyListeners();

        this.getCaret().setBlinkRate(GeneralConfig.DEF_CARET_BLINK_RATE);
        multiCaret = new MultiCaret(this);
	}

	public ColumnTextArea(boolean rectangularSelectionActive, ICommonShortcuts shortctusInterface) {
		this(rectangularSelectionActive);
		this.shortctusInterface = shortctusInterface;
	}

	private void addKeyListeners() {
        this.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ALT, 0, true), "ALTKEY");

        //Disable ALT key presses when the textarea is focused
        this.getActionMap().put("ALTKEY", new javax.swing.AbstractAction() {
        	private static final long serialVersionUID = 1L;
        	@Override
        	public void actionPerformed(ActionEvent e) {
        	}
        });

        shortcutsListener = new ColumnTextAreaShortcutsListener(this);
	}

	/** The shortcuts are listened only while the area is in a window: the listener is global, it would keep a closed tab in memory */
	@Override
	public void addNotify() {
		super.addNotify();
		if (shortcutsListener != null && !listeningShortcuts) {
			listeningShortcuts = true;
			KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(shortcutsListener);
		}
	}

	@Override
	public void removeNotify() {
		if (listeningShortcuts) {
			listeningShortcuts = false;
			KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(shortcutsListener);
		}
		super.removeNotify();
	}

	public ColumnTextArea(int rows, int columns){
        super(rows, columns);
        thisTextArea = this;
        ClippedTokenPainter.install(this, () -> paintedClip);
        customCaret = new ColumnTextArea.ColumnSelectionCaret(this);
        this.setCaret(customCaret);

        //Disable ALT key presses when the textarea is focused
        this.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ALT, 0, true), "ALTKEY");
        this.getActionMap().put("ALTKEY", new AbstractAction() {
            private static final long serialVersionUID = 1L;
            @Override
            public void actionPerformed(ActionEvent e) {
//                System.out.println("Performed");
            }
        });

        this.getCaret().setBlinkRate(GeneralConfig.DEF_CARET_BLINK_RATE);
    }

	@Override
	protected CustomUndoManager createUndoManager() {
		if(undoManager != null) {
			Runnable beforeUndo = undoManager.getBeforeUndo();
			Runnable beforeRedo = undoManager.getBeforeRedo();
			undoManager = new CustomUndoManager(this, undoManager.getAfterRedo(), undoManager.getAfterUndo());
			undoManager.setBeforeUndo(beforeUndo);
			undoManager.setBeforeRedo(beforeRedo);
		} else {
			undoManager = new CustomUndoManager(this, null, null);
		}

		undoManager.setLimit(UNDO_LIMIT);
		return undoManager;
	}

	public CustomUndoManager getUndoManager() {
		return undoManager;
	}

	@Override
    public FontMetricsWrapper getFontMetrics(Font font) {
        return new FontMetricsWrapper(super.getFontMetrics(font)) {
			private static final long serialVersionUID = 6451974373953470346L;

			@Override
            public int getHeight() {
                return super.getHeight() + INTERLINE;  // Gives line height in pixels
            }
        };
    }

	public void setRectangularSelectionMode(boolean rectangularSelection) {
		if (rectangularSelection) {
			customCaret = new ColumnTextArea.ColumnSelectionCaret(this);
		}else {
			customCaret = new DefaultCaret();
		}

		this.setCaret(customCaret);
		isRectangularModeOn.set(rectangularSelection);
	}

	/*
	 * RECTANGULAR SELECTION (Notepad++ like): lines + pixel columns. The rectangle is painted full width also
	 * beyond line ends (virtual space); typing pads short lines with spaces. x1 == x2 is a multi caret column.
	 * One highlight per line (rectPainter) keeps getSelectedText/copy/cut/paste working on the text parts.
	 */
	private int rectFirstLine = -1;
	private int rectLastLine = -1;
	private int rectX1;
	private int rectX2;
	private final HighlightPainter rectPainter = new RectangularSelectionPainter();

	private class RectangularSelectionPainter implements HighlightPainter {
		@Override
		public void paint(Graphics g, int p0, int p1, Shape bounds, JTextComponent c) {
			try {
				Rectangle line = modelToView(p0);
				if (line != null && rectX2 > rectX1) {
					g.setColor(getSelectionColor());
					g.fillRect(rectX1, line.y, rectX2 - rectX1, getLineHeight());
				} else if (line != null) {
					// caret column: one caret per line
					g.setColor(getCaretColor());
					g.fillRect(rectX1, line.y, 2, getLineHeight());
				}
			} catch (BadLocationException e) {
				logger.debug("Cannot paint rectangular selection line", e);
			}
		}
	}

	/** Rectangular selection (or multi caret column) currently active on this text area */
	public boolean hasRectangle() {
		if (rectFirstLine < 0) {
			return false;
		}
		for (Highlighter.Highlight highlight : getHighlighter().getHighlights()) {
			if (highlight.getPainter() == rectPainter) {
				return true;
			}
		}
		return false;
	}

	public void clearRectangle() {
		rectFirstLine = -1;
		rectLastLine = -1;
		for (Highlighter.Highlight highlight : getHighlighter().getHighlights()) {
			if (highlight.getPainter() == rectPainter) {
				getHighlighter().removeHighlight(highlight);
			}
		}
		repaint();
	}

	private void applyRectangle(int firstLine, int lastLine, int x1, int x2) {
		rectFirstLine = firstLine;
		rectLastLine = lastLine;
		rectX1 = Math.min(x1, x2);
		rectX2 = Math.max(x1, x2);

		getHighlighter().removeAllHighlights();
		try {
			for (int line = firstLine; line <= lastLine; line++) {
				int[] range = rectangleRange(line);
				getHighlighter().addHighlight(range[0], range[1], rectPainter);
			}
		} catch (BadLocationException e) {
			logger.error("Cannot build rectangular selection", e);
		}
		// virtual space is outside the text bounds repainted by the highlighter
		repaint();
	}

	/**
	 * @return {start, end, missingSpaces}: text offsets covered by the rectangle on the given line, and spaces
	 * needed to reach the rectangle left side when the line is shorter
	 */
	private int[] rectangleRange(int line) throws BadLocationException {
		int lineStart = getLineStartOffset(line);
		int textEnd = line < getLineCount() - 1 ? getLineEndOffset(line) - 1 : getLineEndOffset(line);
		int y = modelToView(lineStart).y + 1;
		int textEndX = modelToView(textEnd).x;

		int start = rectX1 >= textEndX ? textEnd : Math.max(lineStart, Math.min(textEnd, viewToModel(new Point(rectX1, y))));
		int end = rectX2 >= textEndX ? textEnd : Math.max(start, Math.min(textEnd, viewToModel(new Point(rectX2, y))));
		int spaceWidth = Math.max(1, getFontMetrics(getFont()).charWidth(' '));
		int missingSpaces = rectX1 > textEndX ? Math.round((rectX1 - textEndX) / (float) spaceWidth) : 0;

		return new int[] { start, end, missingSpaces };
	}

	/** Writes a number on every line of the rectangle (column editor): first line first, replacing what the rectangle covers */
	public void rectangularNumber(gui.texteditor.commons.utils.SequenceNumbers numbers) {
		if (hasRectangle()) {
			String[] texts = numbers.texts(rectLastLine - rectFirstLine + 1);
			rectangularReplace(lineIndex -> lineIndex < texts.length ? texts[lineIndex] : "");
		}
	}

	/** Replaces the rectangle content with the given text on every line, then leaves a caret column after it */
	public void rectangularType(String typed) {
		rectangularReplace(lineIndex -> typed);
	}

	/**
	 * Pastes in place of the rectangle: a multi line text goes one line per rectangle line (block paste),
	 * a single line text is repeated on every line. Leaves a caret column after the pasted text.
	 */
	public void rectangularPaste(String clipboardText) {
		if (clipboardText == null) {
			return;
		}
		// a trailing line break (copied whole lines) is not an extra empty block line
		String[] block = clipboardText.replaceFirst("\r?\n$", "").split("\r?\n", -1);
		rectangularReplace(lineIndex -> block.length == 1 ? block[0] : lineIndex < block.length ? block[lineIndex] : "");
	}

	/** Copies the rectangle content and removes it from every line, keeping the caret column */
	public void rectangularCut() {
		if (hasRectangle() && rectX2 > rectX1) {
			copy();
			rectangularDelete(true);
		}
	}

	/**
	 * @param textForLine text replacing the rectangle content, by line index inside the rectangle (0 = first)
	 */
	private void rectangularReplace(IntFunction<String> textForLine) {
		if (!hasRectangle()) {
			return;
		}
		beginAtomicEdit();
		try {
			int newX = rectX1;
			// bottom-up: edits never move the offsets of the lines still to process
			for (int line = rectLastLine; line >= rectFirstLine; line--) {
				int[] range = rectangleRange(line);
				String text = textForLine.apply(line - rectFirstLine);
				// short lines are padded only when something is really written on them
				int padding = text.isEmpty() ? 0 : range[2];
				replaceRange(StringUtils.repeat(' ', padding) + text, range[0], range[1]);
				newX = modelToView(range[0] + padding + text.length()).x;
			}
			applyRectangle(rectFirstLine, rectLastLine, newX, newX);
		} catch (BadLocationException e) {
			logger.error("Rectangular edit failed", e);
		} finally {
			endAtomicEdit();
		}
	}

	/**
	 * Deletes the rectangle content on every line; on a caret column deletes one char per line
	 * (backward = backspace, else delete key)
	 */
	public void rectangularDelete(boolean backward) {
		if (!hasRectangle()) {
			return;
		}
		beginAtomicEdit();
		try {
			int newX = rectX1;
			for (int line = rectLastLine; line >= rectFirstLine; line--) {
				int[] range = rectangleRange(line);
				int from = range[0];
				int to = range[1];
				if (from == to) {
					int lineStart = getLineStartOffset(line);
					int textEnd = line < getLineCount() - 1 ? getLineEndOffset(line) - 1 : getLineEndOffset(line);
					if (range[2] > 0 || (backward && from <= lineStart) || (!backward && to >= textEnd)) {
						continue; // nothing to delete on this line (virtual space or line boundary)
					}
					if (backward) {
						from--;
					} else {
						to++;
					}
				}
				replaceRange("", from, to);
				newX = modelToView(from).x;
			}
			applyRectangle(rectFirstLine, rectLastLine, newX, newX);
		} catch (BadLocationException e) {
			logger.error("Rectangular delete failed", e);
		} finally {
			endAtomicEdit();
		}
	}

    @Override
    public String getSelectedText(){
        if (isRectangularModeOn.get()) {
			javax.swing.text.Highlighter.Highlight[] selections = this.getHighlighter().getHighlights();
			String text = "";
			int cnt = selections.length;
			if (cnt == 0) {
				text = super.getSelectedText();
			} else {
				for (int i = 0; i < cnt; i++) {
					int start = selections[i].getStartOffset();
					int end = selections[i].getEndOffset();
					String selectedText = "";
					try {
						selectedText = this.getDocument().getText(start, end - start);
					} catch (BadLocationException e) {
						logger.error("Error setting selected text into rectangular selection area");
					}
					if (i == 0) {
						text = selectedText;
					} else {
						text += EOL.defaultEol.eol + selectedText;
					}
				}
			}

			return (text);
		}else {
			return super.getSelectedText();
		}
    }

    /**
     * Tab guides drawn here: the ones of the text area are painted only when the text starts exactly at the margin, which
     * never happens with the border of the look and feel, so with it "Show tabs" showed nothing
     */
    @Override
    protected void paintComponent(java.awt.Graphics g) {
    	paintedClip = g.getClipBounds();
    	super.paintComponent(g);
    	paintedClip = null;
    	if (multiCaret != null) {
    		multiCaret.paint(g);
    	}
    	if (getPaintTabLines()) {
    		paintTabGuides((java.awt.Graphics2D) g.create());
    	}
    }

    private void paintTabGuides(java.awt.Graphics2D g) {
    	try {
    		java.awt.Rectangle clip = g.getClipBounds() != null ? g.getClipBounds() : getVisibleRect();
    		int firstLine = getLineOfOffset(viewToModel(new Point(0, clip.y)));
    		int lastLine = getLineOfOffset(viewToModel(new Point(0, clip.y + clip.height)));
    		int tabWidth = getFontMetrics(getFont()).charWidth(' ') * getTabSize();
    		int left = getInsets().left;
    		if (tabWidth <= 0) {
    			return;
    		}
    		g.setColor(getTabLineColor());
    		for (int line = firstLine; line <= lastLine; line++) {
    			int start = getLineStartOffset(line);
    			int length = getLineEndOffset(line) - start;
    			String text = getText(start, length);
    			int leading = 0;
    			while (leading < text.length() && (text.charAt(leading) == ' ' || text.charAt(leading) == '	')) {
    				leading++;
    			}
    			if (leading == 0) {
    				continue;
    			}
    			java.awt.Rectangle end = modelToView(start + leading);
    			if (end == null) {
    				continue;
    			}
    			for (int x = left + tabWidth; x < end.x - 1; x += tabWidth) {
    				g.drawLine(x, end.y, x, end.y + end.height - 1);
    			}
    		}
    	} catch (Exception e) {
    		// nothing to paint
    	} finally {
    		g.dispose();
    	}
    }

    /**
     * The popup with the line of the matching bracket is decided when the caret moves, before the view follows it: after a
     * jump (search result, go to line) that line looked out of view, and stayed floating over the window though it was the
     * one just opened. While the caret is out of view the popup makes no sense.
     */
    @Override
    public boolean getShowMatchedBracketPopup() {
    	return super.getShowMatchedBracketPopup() && isCaretInView();
    }

    private boolean isCaretInView() {
    	try {
    		java.awt.Rectangle caret = modelToView(getCaretPosition());
    		java.awt.Rectangle view = getVisibleRect();
    		return caret != null && caret.y < view.y + view.height && caret.y + caret.height > view.y;
    	} catch (BadLocationException e) {
    		return false;
    	}
    }

    /**
     * For a closing bracket the library reads its line again from the start at every bracket it meets: 400 KB of JSON on one
     * line stopped the window for 10 seconds. Where it would be slow it gets a caret that is not near a bracket, and finds
     * nothing. Here because every way to the matching bracket (caret, theme, font, "go to", a bracket typed) asks for the caret.
     */
    @Override
    public int getCaretPosition() {
    	int caret = super.getCaretPosition();
    	int bracket = closingBracketAt(caret);
    	if (bracket >= 0 && isAskedByTheMatching(new Throwable().getStackTrace()) && isMatchingSlow(bracket)) {
    		return getDocument().getLength() + 1;
    	}
    	return caret;
    }

    private static boolean isAskedByTheMatching(StackTraceElement[] stack) {
    	return stack.length > 1 && "getMatchingBracketPosition".equals(stack[1].getMethodName())
    			&& RSyntaxUtilities.class.getName().equals(stack[1].getClassName());
    }

    /** Position of the bracket the library would look at, before the caret or else after it, if it is a closing one; or -1 */
    private int closingBracketAt(int caret) {
    	try {
    		for (int at = caret - 1; at <= caret && at < getDocument().getLength(); at++) {
    			char c = at < 0 ? ' ' : getDocument().getText(at, 1).charAt(0);
    			if (c == ')' || c == ']' || c == '}') {
    				return at;
    			}
    			if (c == '(' || c == '[' || c == '{') {
    				return -1;
    			}
    		}
    	} catch (BadLocationException | RuntimeException e) {
    		// no bracket there, or the text is changing in another thread
    	}
    	return -1;
    }

    /** The same walk as the library, but every line is read once: in normal files, without long lines, it is not even done */
    private boolean isMatchingSlow(int bracket) {
    	RSyntaxDocument document = (RSyntaxDocument) getDocument();
    	Element root = document.getDefaultRootElement();
    	int last = root.getElementIndex(bracket);
    	boolean longLines = false;
    	for (int line = last; line >= 0 && !longLines; line--) {
    		longLines = root.getElement(line).getEndOffset() - root.getElement(line).getStartOffset() > LONG_LINE;
    	}
    	if (!longLines) {
    		return false;
    	}
    	try {
    		char close = document.charAt(bracket);
    		char open = close == ')' ? '(' : close == ']' ? '[' : '{';
    		long steps = 0;
    		int depth = 0;
    		int language = -1;
    		for (int line = last; line >= 0; line--) {
    			int start = root.getElement(line).getStartOffset();
    			int end = Math.min(root.getElement(line).getEndOffset(), bracket + 1);
    			String text = document.getText(start, end - start);
    			if (text.indexOf(close) < 0 && text.indexOf(open) < 0) {
    				continue;
    			}
    			int[] languages = new int[text.length()]; // of the characters that are code, not text or comments; from 1
    			for (Token token = document.getTokenListForLine(line); token != null && token.isPaintable(); token = token.getNextToken()) {
    				for (int at = token.getOffset() - start; token.getType() == Token.SEPARATOR && at < Math.min(token.getEndOffset() - start, languages.length); at++) {
    					languages[at] = token.getLanguageIndex() + 1;
    				}
    			}
    			for (int i = text.length() - 1; i >= 0; i--) {
    				char c = text.charAt(i);
    				if (c != close && c != open) {
    					continue;
    				}
    				steps += i;
    				if (steps > MAX_BRACKET_STEPS) {
    					return true;
    				}
    				if (language < 0) {
    					language = languages[i];
    				}
    				if (languages[i] > 0 && languages[i] == language) {
    					depth += c == close ? 1 : -1;
    					if (depth <= 0) {
    						return false;
    					}
    				} else if (depth == 0) {
    					return false; // the bracket itself is in a text: the library does not look for the other
    				}
    			}
    		}
    	} catch (BadLocationException e) {
    		// the text changed in the meantime
    	}
    	return false;
    }

    /** Tab guide lines must always be visible: a theme without color (or equal to the background) would draw nothing */
    @Override
    public java.awt.Color getTabLineColor() {
    	java.awt.Color color = super.getTabLineColor();
    	java.awt.Color back = getBackground();
    	java.awt.Color fore = getForeground();
    	if (back == null || fore == null) {
    		return color;
    	}
    	boolean tooClose = color == null
    			|| Math.abs(color.getRed() - back.getRed()) + Math.abs(color.getGreen() - back.getGreen()) + Math.abs(color.getBlue() - back.getBlue()) < 60;
    	if (tooClose) {
    		return new java.awt.Color((back.getRed() * 65 + fore.getRed() * 35) / 100, (back.getGreen() * 65 + fore.getGreen() * 35) / 100, (back.getBlue() * 65 + fore.getBlue() * 35) / 100);
    	}
    	return color;
    }

    /** Copy and cut never scroll nor change the selection by themselves: for a short time after them, programmatic scrolls and selection changes are ignored */
    private static final int CLIPBOARD_GUARD_MS = 700;
    private volatile long clipboardGuardUntil = 0;
    private volatile boolean insideClipboardAction = false;

    private boolean blockedByClipboardGuard(String what) {
    	if (!insideClipboardAction && System.currentTimeMillis() < clipboardGuardUntil) {
    		logger.warn("Ignored " + what + " right after copy/cut", new Throwable("clipboard guard"));
    		return true;
    	}
    	return false;
    }

    @Override
    public void setSelectionStart(int selectionStart) {
    	if (!blockedByClipboardGuard("setSelectionStart")) {
    		super.setSelectionStart(selectionStart);
    	}
    }

    @Override
    public void setSelectionEnd(int selectionEnd) {
    	if (!blockedByClipboardGuard("setSelectionEnd")) {
    		super.setSelectionEnd(selectionEnd);
    	}
    }

    @Override
    public void select(int selectionStart, int selectionEnd) {
    	if (!blockedByClipboardGuard("select")) {
    		super.select(selectionStart, selectionEnd);
    	}
    }

    @Override
    public void setCaretPosition(int position) {
    	if (!blockedByClipboardGuard("setCaretPosition")) {
    		super.setCaretPosition(position);
    	}
    }

    /** Runs copy / cut and keeps the viewport where the user left it, also against scrolls queued after the action */
    private void runWithoutScroll(Runnable action) {
    	JViewport viewport = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, this);
    	final Point before = viewport != null ? viewport.getViewPosition() : null;
    	final boolean wasInside = insideClipboardAction;
    	insideClipboardAction = true;
    	try {
    		action.run();
    	} finally {
    		insideClipboardAction = wasInside;
    	}
    	if (viewport == null) {
    		return;
    	}
    	final long until = System.currentTimeMillis() + CLIPBOARD_GUARD_MS;
    	clipboardGuardUntil = until;
    	final javax.swing.Timer keeper = new javax.swing.Timer(30, null);
    	keeper.addActionListener(e -> {
    		Dimension view = viewport.getViewSize();
    		Dimension extent = viewport.getExtentSize();
    		Point target = new Point(Math.max(0, Math.min(before.x, view.width - extent.width)), Math.max(0, Math.min(before.y, view.height - extent.height)));
    		if (!target.equals(viewport.getViewPosition())) {
    			viewport.setViewPosition(target);
    		}
    		if (System.currentTimeMillis() > until) {
    			keeper.stop();
    		}
    	});
    	keeper.start();
    }

    /** Space between the lines when the font was set: it is part of its height */
    private int fontInterline = -1;

    /** The same font again (themes, preferences, every change of tab) would measure every line of the document again: seconds in a big file */
    @Override
    public void setFont(Font font) {
    	if (font != null && font.equals(getFont()) && isFontSet() && fontInterline == INTERLINE) {
    		return;
    	}
    	fontInterline = INTERLINE;
    	super.setFont(font);
    }

    @Override
    public void setTabSize(int size) {
    	if (size != getTabSize()) {
    		super.setTabSize(size);
    	}
    }

    /** One step for undo: the document alone would record "all removed" and "all inserted" */
    @Override
    public void setText(String text) {
    	CustomUndoManager undo = getUndoManager();
    	if (undo == null) { // called by the constructor
    		super.setText(text);
    		return;
    	}
    	undo.beginInternalAtomicEdit();
    	try {
    		super.setText(text);
    	} finally {
    		undo.endInternalAtomicEdit();
    	}
    }

    @Override
    public void paste() {

//    	int start = getSelectionStart();

    	if (isRectangularModeOn.get() && hasRectangle()) {
    		// only public API here: the internal sun.* classes are closed from Java 9 on, and the paste found an empty clipboard
    		try {
    			rectangularPaste((String) Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor));
			} catch (UnsupportedFlavorException e) {
				logger.debug("No text to paste in the clipboard");
			} catch (IOException | IllegalStateException e) {
				logger.error("Cannot read the clipboard", e);
			}
		}else {
			super.paste();
			requestFocus();
//			setSelectionStart(start);
		}

    }

    @Override
    public void cut() {
    	runWithoutScroll(() -> {
    		if (isRectangularModeOn.get() && hasRectangle()) {
    			rectangularCut();
    		}else {
    			super.cut();
    		}
    	});
    }

    @Override
    public void copy(){
    	runWithoutScroll(this::copyKeepingScroll);
    }

    private void copyKeepingScroll() {
        if (isRectangularModeOn.get() && hasRectangle()) {
        	if (rectX2 <= rectX1) {
        		return; // caret column: nothing selected
        	}
			StringSelection ss = new StringSelection(this.getSelectedText());
			Toolkit.getDefaultToolkit().getSystemClipboard().setContents(ss, ss);
		}else {
			super.copy();
		}
    }

    /** Multi line rectangular selection: copy/cut/paste work by lines */
    public boolean isCurrentSelectionRectangular() {
    	return hasRectangle() && rectLastLine > rectFirstLine;
    }

    public void moveSelectionRectangle(int xDiff) {
    	Highlighter.Highlight[] selections = this.getHighlighter().getHighlights();
    	int cnt = selections.length;
		if (cnt > 1) {
			for (int i = 0; i < cnt; i++) {

				int startTemp = selections[i].getStartOffset()+xDiff;
				int start = startTemp < 0 ? selections[i].getStartOffset() : startTemp;
				int endTemp = selections[i].getEndOffset()+xDiff;
				int end = endTemp < 0 ? selections[i].getEndOffset() : endTemp;

				try {
					this.getHighlighter().removeHighlight(selections[i]);
					this.getHighlighter().addHighlight(start, end, ((ColumnSelectionCaret)this.getCaret()).getCustomSelectionPainter());

				} catch (javax.swing.text.BadLocationException e) {
					logger.error("Error moving selected text rectangle");
				}
			}
		}
    }

    public int rectangularNumberOfSelectionRows() {
    	try {
			return this.getHighlighter().getHighlights().length;
		} catch (Exception e) {
			return 0;
		}
    }

    public int NumberOfSelectionRows() {
    	try {
    		return getSelectedText().split("\\r?\\n").length;
    	} catch (Exception e) {
    		return 0;
    	}
    }

    public String rectangularReplaceSelection(String replaceText) {
    	super.beginAtomicEdit();
		Highlighter.Highlight[] selections = this.getHighlighter().getHighlights();
		removeAllLineHighlights();
		String text = "";

		String[] sourceLines = replaceText.split("\\r?\\n");
		int sourceLinesIterator = 0;
		int sourceLinesIteratorMax = sourceLines.length; // Excluded: effective max index is max-1
		boolean useOneLinePerRow = sourceLines.length > 1;

		int cnt = selections.length;
		if (cnt == 0 || cnt == 1) {
			text = super.getSelectedText();
			text = text != null ? text : "";
			if (!text.isEmpty())
				replaceRange(replaceText, getSelectionStart(), getSelectionEnd());
		} else {
			for (int i = 0; i < cnt; i++) {

				int start = selections[i].getStartOffset();
				int end = selections[i].getEndOffset();

				if(useOneLinePerRow) {
					if (sourceLinesIterator < sourceLinesIteratorMax) {
						replaceText = sourceLines[sourceLinesIterator];
						sourceLinesIterator++;
					}else {
						replaceText = StringUtils.rightPad(" ", end - start);
					}
				}

				String selectedText = "";
				try {
					this.getHighlighter().removeHighlight(selections[i]);
					selectedText = this.getDocument().getText(start, end - start);
					replaceRange("", start, end);
					insert(replaceText, start);

				} catch (javax.swing.text.BadLocationException e) {
					logger.error("Error setting selected text into rectangular selection area");
				}
				if (i == 0) {
					text = selectedText;
				} else {
					text += EOL.defaultEol.eol + selectedText;
				}
			}
		}
		clearRectangle();

		super.endAtomicEdit();
		return text;
    }

    @Override
    public void copyAsStyledText() {
    	// Also the normal copy / cut of the editor pass from here: no scroll, no selection brought back after a cut
    	final int start = getSelectionStart();
    	final int end = getSelectionEnd();
    	final int length = getDocument().getLength();

    	runWithoutScroll(() -> {
    		super.copyAsStyledText();
    		if (getDocument().getLength() == length && (getSelectionStart() != start || getSelectionEnd() != end)) {
    			// plain copy: the text is still there, keep the selection of the user
    			super.setSelectionStart(start);
    			super.setSelectionEnd(end);
    		}
    	});
    }

class ColumnSelectionCaret extends DefaultCaret {
    private static final long serialVersionUID = 1L;
    Point lastPoint = new Point(0,0);
    boolean altDown = false;
    boolean ctrlDown = false;
    boolean shiftDown = false;
    boolean moving = false;
    public int caretWidth = 1;
    ColumnTextArea textArea;

    public ColumnSelectionCaret(ColumnTextArea textArea) {
    	this.textArea = textArea;
	}

    @Override
    public void mouseMoved(MouseEvent e) {
        super.mouseMoved(e);
    }

    @Override
    public void mouseClicked(MouseEvent e) {
        super.mouseClicked(e);
        boolean rightClick = SwingUtilities.isRightMouseButton(e);
        if(!rightClick && isRectangularModeOn.get() && e.getClickCount()==1 && !shiftDown){
            this.getComponent().getHighlighter().removeAllHighlights();
        }

    }

    @Override
    public void mouseReleased(MouseEvent e){
    	if(isRectangularModeOn.get()) {
    		this.moving = false;
    	}

    	this.altDown = e.isAltDown();
        this.ctrlDown = ShortcutKeys.isCtrlDown(e);
        this.shiftDown = e.isShiftDown();

        super.mouseReleased(e);

        if(thisTextArea != null && !shiftDown)
        	thisTextArea.removeAllLineHighlights();

		updateSelectionIfShiftPressed();
		if(customCaret != null && customCaret instanceof ColumnSelectionCaret) {
			((ColumnSelectionCaret)customCaret).paint(getGraphics());
		}

		if(!shiftDown)
			lastStartPosition = thisTextArea.getCaretPosition();
    }

    @Override
    public void mousePressed(MouseEvent e){
        // read before super moves the caret: keyboard selections keep their anchor too
        int anchor = getAnchor();
        super.mousePressed(e);
        this.altDown = e.isAltDown();
        this.ctrlDown = ShortcutKeys.isCtrlDown(e);
        this.shiftDown = e.isShiftDown();

        if (isRectangularModeOn.get()) {
			this.lastPoint = new Point(e.getX(), e.getY());
		}

        if (e.getClickCount()==1) {
			try {
                if(thisTextArea != null){
                	Robot robot = new Robot();
                	robot.mouseMove(e.getXOnScreen(), e.getYOnScreen() - 1);
                	robot.mouseMove(e.getXOnScreen(), e.getYOnScreen() + 1);
                	boolean rightClick = SwingUtilities.isRightMouseButton(e);

                	if (!shiftDown) {
                		thisTextArea.removeAllLineHighlights();
                		thisTextArea.repaint();

                		if(!rightClick) {
                			thisTextArea.getHighlighter().removeAllHighlights();
                			thisTextArea.addLineHighlight(RXTextUtilities.getLineAtCaret(thisTextArea), thisTextArea.getCurrentLineHighlightColor());
                		}
					}

					// Update last start position, used on key released if shift is pressed
					lastStartPosition = shiftDown ? anchor : thisTextArea.getCaretPosition();

//					updateSelectionIfShiftPressed();
				}

			} catch (Exception e1) {
				logger.error("Error tryin' to refresh highlight on mouse pressed", e1);
			}

        } else if(e.getClickCount() == 2 || e.getClickCount() == 3 ) {
        	thisTextArea.removeAllLineHighlights();
		}
    }

    // anchor = end of the selection opposite to the caret (mouse and keyboard selections)
    private int getAnchor() {
        if (thisTextArea == null) return 0;
        int caret = thisTextArea.getCaretPosition();
        return caret == thisTextArea.getSelectionStart() ? thisTextArea.getSelectionEnd() : thisTextArea.getSelectionStart();
    }

    private void updateSelectionIfShiftPressed() {
    	// SELECT with shift (only if position is different) -> select from currentCaret to viewToModel
        if(shiftDown) {
        	try {
				thisTextArea.requestFocus();
				if (thisTextArea.getCaretPosition() > lastStartPosition) {
					thisTextArea.setSelectionStart(lastStartPosition);
					thisTextArea.setSelectionEnd(thisTextArea.getCaretPosition());
				} else {
					thisTextArea.setSelectionStart(thisTextArea.getCaretPosition());
					thisTextArea.setSelectionEnd(lastStartPosition);
				}
			} catch (Exception e) {
			}
        }
    }

    @Override
    protected void moveCaret(MouseEvent e) {
        if(isRectangularModeOn.get()) {

        	if(!this.moving){
	                this.getComponent().getHighlighter().removeAllHighlights();
        		this.moving = true;
        	}
            if(this.altDown){
                Point pt = new Point(e.getX(), e.getY());
                int pos = getComponent().getUI().viewToModel(getComponent(), pt);
                if (pos >= 0) {
                    this.setDot(pos);
                    Point start = new Point(Math.min(this.lastPoint.x,pt.x), Math.min(this.lastPoint.y,pt.y));
                    Point end = new Point(Math.max(this.lastPoint.x,pt.x), Math.max(this.lastPoint.y,pt.y));
                    this.rectangularHighlight(start,end);
                }
                // the rectangle is the selection: no linear selection on top of it
                return;
            }
    	}
        super.moveCaret(e);
	}

    protected void rectangularHighlight(Point start, Point end) {

    	if (isRectangularModeOn.get()) {
    		JTextComponent comp = this.getComponent();
    		try {
    			int firstLine = getLineOfOffset(comp.getUI().viewToModel(comp, new Point(0, start.y)));
    			int lastLine = getLineOfOffset(comp.getUI().viewToModel(comp, new Point(0, end.y)));
    			applyRectangle(firstLine, lastLine, start.x, end.x);
    		} catch (BadLocationException ex) {
    			logger.error("Cannot compute rectangular selection lines", ex);
    		}
    	}
    }

    public HighlightPainter getCustomSelectionPainter(){
    	return this.getSelectionPainter();
    }

	protected void defaultHighlight(Point start, Point end) {
		Dimension screenSize = GuiUtilsExtended.getScreenSize();

		if (isRectangularModeOn.get()) {
			JTextComponent comp = this.getComponent();
			comp.getHighlighter().removeAllHighlights();
			int y = start.y;
			int firstX = start.x;
			int lastX = end.x;
			// skip last when only one line
			boolean lastMissing = false;

			// FIRST LINE from start x to max X, for first Y only
			int pos1 = comp.getUI().viewToModel(comp, new Point(firstX, y));
			int pos2 = comp.getUI().viewToModel(comp, new Point((int)screenSize.getWidth(), y));
			try {
				comp.getHighlighter().addHighlight(pos1, pos2, this.getSelectionPainter());
			} catch (Exception ex) {
				ex.printStackTrace();
			}
			y++;

			// START MIDDLE LINES UNTIL LAST EXCLUDED
			while (y < end.y-1) {
				lastMissing = true;
				int pos1new = comp.getUI().viewToModel(comp, new Point(0, y));
				int pos2new = comp.getUI().viewToModel(comp, new Point((int)screenSize.getWidth(), y));
				if (pos1 != pos1new) {
					pos1 = pos1new;
					pos2 = pos2new;
					try {
						comp.getHighlighter().addHighlight(pos1, pos2, this.getSelectionPainter());
					} catch (Exception ex) {
						ex.printStackTrace();
					}
				}
				y++;
			}

			// LAST LINE
			if (lastMissing) {
				pos1 = comp.getUI().viewToModel(comp, new Point(0, y));
				pos2 = comp.getUI().viewToModel(comp, new Point(lastX, y));
				try {
					comp.getHighlighter().addHighlight(pos1, pos2, this.getSelectionPainter());
				} catch (BadLocationException e) {
					e.printStackTrace();
				}
			}
		}
	}
}
}