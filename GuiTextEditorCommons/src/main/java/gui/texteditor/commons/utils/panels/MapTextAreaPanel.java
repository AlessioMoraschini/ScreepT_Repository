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
package gui.texteditor.commons.utils.panels;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JScrollPane;

import org.fife.ui.rsyntaxtextarea.DocumentRange;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rtextarea.RTextArea;
import org.fife.ui.rtextarea.RTextAreaHighlighter;
import org.fife.ui.rtextarea.SearchContext;
import org.fife.ui.rtextarea.SearchEngine;

import gui.commons.guistyle.GUIStyleSettingsExtended;
import gui.texteditor.commons.diff.DiffGutter;
import gui.texteditor.commons.diff.LineDiff;
import gui.texteditor.commons.om.Bookmarks;
import gui.texteditor.commons.utils.RegexGuard;
import gui.texteditor.commons.utils.dialog.ITextAreaDialogs;
import gui.texteditor.commons.utils.panels.arch.IParentPanel;
import gui.texteditor.commons.utils.panels.arch.TogglePanelTextArea;
import net.miginfocom.swing.MigLayout;

import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.text.BadLocationException;

import resources.GeneralConfig;
import various.common.light.gui.RXTextUtilities;
import various.common.light.i18n.I18n;

public class MapTextAreaPanel extends TogglePanelTextArea implements IParentPanel{
	private static final long serialVersionUID = 8967000441862912408L;

	public static MapTextAreaPanel singletonInstance = null;
	
	/** Background of the lines with a match, and color of the matches themselves */
	private static final Color MATCH_LINE_COLOR = new Color(255, 170, 40, 110);
	private static final Color MATCH_COLOR = new Color(255, 150, 0);
	private static final int MAX_MARKED_LINES = 5000;
	/** The map is a second copy of the text: over this many characters it only says so, or the memory runs out */
	static final int MAX_CHARS = 20 * 1000 * 1000;
	
	/** Width of the stripe of the changes on the left of the map */
	private static final int CHANGES_STRIPE = 4;
	
	/** Positions of matches, changes and bookmarks in the whole document, beside the map */
	private final MatchStrip matchStrip = new MatchStrip();
	private RSyntaxTextArea txtAreaMiniMap;
	private RSyntaxTextArea targetTemp;
	
	private int startTemp = 0;
	private Integer endTemp = null;
	/** Search whose matches are highlighted in the map, null for none */
	private SearchContext searchMarks;
	
	public MapTextAreaPanel(final ITextAreaDialogs dialogManager) {
		this.txtAreaMiniMap = new RSyntaxTextArea() {
			private static final long serialVersionUID = 1L;

			/** The changes since the save, with the colors they have beside the line numbers of the editor */
			@Override
			protected void paintComponent(Graphics g) {
				super.paintComponent(g);
				if (tooLarge()) { // the font of the map is too small to be read
					g.setFont(UIManager.getFont("Label.font"));
					g.setColor(Color.GRAY);
					g.drawString(I18n.t("map.too_large"), 10, 24);
					return;
				}
				DiffGutter changes = DiffGutter.of(targetTemp);
				if (changes != null) {
					Rectangle clip = g.getClipBounds();
					changes.paint(g, this, clip != null ? clip : getVisibleRect(), 0, CHANGES_STRIPE, getWidth());
				}
			}
		};
		singletonInstance = this;
		
		this.currentScrollPane = new JScrollPane();
		setLayout(new MigLayout("fill, insets 1, hidemode 2", "[200px,grow]0[]", "[270px,grow]"));
		
		setBorder(new EmptyBorder(0,0,0,0));

		add(currentScrollPane, "cell 0 0,grow");
		this.dialogManager = dialogManager;
		
		add(currentScrollPane, "cell 0 0,grow");
		add(matchStrip, "cell 1 0,growy,w 12!");
		currentScrollPane.setViewportView(txtAreaMiniMap);
		currentScrollPane.setBorder(new EmptyBorder(0,0,0,0));
		currentScrollPane.setBackground(Color.black);
		currentScrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
		currentScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		currentScrollPane.getVerticalScrollBar().setUnitIncrement(GeneralConfig.NORMAL_WHEEL_SPEED * 2);

		txtAreaMiniMap.setBorder(new EmptyBorder(0,CHANGES_STRIPE + 1,0,0)); // the stripe does not cover the text
		txtAreaMiniMap.setFont(GeneralConfig.TXT_EDITOR_MINIMAP_FONT);
		txtAreaMiniMap.setAntiAliasingEnabled(true);
		txtAreaMiniMap.setEditable(false);
		GUIStyleSettingsExtended.applyNimbusSize(null, 0);
		
		txtAreaMiniMap.addMouseListener(new MouseListener() {
			
			@Override
			public void mouseReleased(MouseEvent e) {
				SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						GUIStyleSettingsExtended.applyNimbusSize(null, 0);
						safeSyncCaretToTxtReference();
//						txtAreaMiniMap.setText(targetTemp.getText());
					}
				});
			}
			
			@Override
			public void mousePressed(MouseEvent e) {
			}
			@Override
			public void mouseExited(MouseEvent e) {
			}
			@Override
			public void mouseEntered(MouseEvent e) {
			}
			@Override
			public void mouseClicked(MouseEvent e) {
			}
		});
	}
	
	public void sync() {
		targetTemp = dialogManager.getTargetTextArea();
		synchronized(targetTemp) {
			if (targetTemp != null && txtAreaMiniMap != null) {
				txtAreaMiniMap.setBackground(targetTemp.getBackground());
				
				SwingUtilities.invokeLater(() -> {
					
//					// Get diyamic reference from interface taken from main editor utils class
//					RsyntaxUtils.setBackground(txtAreaMiniMap, targetTemp.getBackground());
//					txtAreaMiniMap.setForeground(targetTemp.getForeground());
//					RsyntaxUtils.setForeground(txtAreaMiniMap, targetTemp.getCaretColor());
//					// sync Text and caret position
//					txtAreaMiniMap.setCurrentLineHighlightColor(txtAreaMiniMap.getBackground().brighter());
					txtAreaMiniMap.setFont(GeneralConfig.TXT_EDITOR_MINIMAP_FONT);
					
					logger.debug("loading theme: " + targetTemp.getSyntaxScheme() + " into text Area minimap");
					dialogManager.loadThemeIntoTarget(txtAreaMiniMap);
//					currentScrollPane.setBackground(Color.black);

					showText(textForTheMap()); // after the theme, that measures every line again
					safeSyncCaretFromTxtReference();
					applySearchMarks();
				});
			}
		}
	}
	
	/**
	 * Resync text from target and re-apply selection
	 */
	public void syncLight() {
		try {
			// sync Text and caret position
			showText(textForTheMap());
			safeSyncCaretFromTxtReference();
			applySearchMarks();
		} catch (Exception e) {
			e.printStackTrace();
		}
	}
	
	private boolean tooLarge() {
		return targetTemp != null && targetTemp.getDocument().getLength() > MAX_CHARS;
	}

	private String textForTheMap() {
		return tooLarge() ? "" : targetTemp.getText();
	}

	/** Called at every key typed: setting the whole text again takes over a second with a file of some MB */
	static void replaceChangedPart(RSyntaxTextArea area, String text) {
		String shown = area.getText();
		int common = Math.min(shown.length(), text.length());
		int start = 0;
		while (start < common && shown.charAt(start) == text.charAt(start)) {
			start++;
		}
		int tail = 0;
		while (tail < common - start && shown.charAt(shown.length() - 1 - tail) == text.charAt(text.length() - 1 - tail)) {
			tail++;
		}
		if (start + tail < Math.max(shown.length(), text.length())) {
			area.replaceRange(text.substring(start, text.length() - tail), start, shown.length() - tail);
		}
	}

	/** The map is read only: without this its undo history would keep a copy of every text shown, also of the closed files */
	private void showText(String text) {
		replaceChangedPart(txtAreaMiniMap, text);
		txtAreaMiniMap.discardAllEdits();
		matchStrip.repaint();
	}

	/** The changes or the bookmarks of a text area changed: painted again if the map shows it (any thread) */
	public static void marksChanged(RTextArea area) {
		MapTextAreaPanel map = singletonInstance;
		if (map != null && map.targetTemp == area) {
			map.txtAreaMiniMap.repaint();
			map.matchStrip.repaint();
		}
	}

	/** Highlights in the map the matches of a search (null or no mark all: nothing), also after the next syncs */
	public void setSearchMarks(SearchContext context) {
		searchMarks = context != null && context.getMarkAll() ? context.clone() : null;
		if (searchMarks == null) {
			SearchEngine.markAll(txtAreaMiniMap, new SearchContext());
			showMatchLines(new ArrayList<Integer>());
		} else {
			applySearchMarks();
		}
	}

	private void applySearchMarks() {
		if (searchMarks == null || !RegexGuard.canRun(txtAreaMiniMap, searchMarks, true)) {
			return;
		}
		txtAreaMiniMap.setMarkAllHighlightColor(MATCH_COLOR);
		SearchEngine.markAll(txtAreaMiniMap, searchMarks);
		List<Integer> lines = new ArrayList<Integer>();
		try {
			int last = -1;
			// in document order: a line is taken once, also with many matches
			for (DocumentRange match : ((RTextAreaHighlighter) txtAreaMiniMap.getHighlighter()).getMarkAllHighlightRanges()) {
				int to = txtAreaMiniMap.getLineOfOffset(Math.max(match.getStartOffset(), match.getEndOffset() - 1));
				for (int line = Math.max(last + 1, txtAreaMiniMap.getLineOfOffset(match.getStartOffset())); line <= to
						&& lines.size() < MAX_MARKED_LINES; line++) {
					lines.add(line);
					last = line;
				}
			}
		} catch (BadLocationException e) {
			logger.warn("Cannot find the lines of the matches in the map");
		}
		showMatchLines(lines);
	}

	/** A glance at the map is enough: the whole line of a match has its own background, not only the tiny word */
	private void showMatchLines(List<Integer> lines) {
		txtAreaMiniMap.removeAllLineHighlights();
		for (int line : lines) {
			try {
				txtAreaMiniMap.addLineHighlight(line, MATCH_LINE_COLOR);
			} catch (BadLocationException e) {
				logger.warn("Cannot highlight a line of the map");
			}
		}
		matchStrip.lines = lines;
		matchStrip.repaint();
	}

	/** Brings the editor (and the map) to a line */
	private void goToLine(int line) {
		try {
			RSyntaxTextArea reference = dialogManager.getTargetTextArea();
			int offset = reference.getLineStartOffset(line);
			syncReferenceCaretPosition(reference, offset, offset);
			safeSyncCaretFromTxtReference();
		} catch (BadLocationException e) {
			logger.warn("Cannot go to the line of the match");
		}
	}

	/**
	 * The whole document at a glance: changes on the left, a tick for every line with a match, a flag for every bookmark,
	 * each placed as in the document. A click goes to the nearest one.
	 */
	private final class MatchStrip extends JComponent {
		private static final long serialVersionUID = 1L;
		private List<Integer> lines = new ArrayList<Integer>();

		MatchStrip() {
			setPreferredSize(new Dimension(12, 0));
			setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			setToolTipText(I18n.t("map.strip_tip"));
			addMouseListener(new MouseAdapter() {
				@Override
				public void mousePressed(MouseEvent e) {
					if (SwingUtilities.isLeftMouseButton(e)) {
						int nearest = nearest(e.getY());
						if (nearest >= 0) {
							goToLine(nearest);
						}
					}
				}
			});
		}

		/** Line of the mark closest to a height, -1 without marks */
		private int nearest(int y) {
			List<Integer> marked = new ArrayList<Integer>(lines);
			marked.addAll(Bookmarks.lines(targetTemp));
			DiffGutter changes = DiffGutter.of(targetTemp);
			LineDiff.Result diff = changes == null ? null : changes.getShown();
			if (diff != null) {
				for (int line = 0; line < diff.removedBefore.length; line++) {
					if (diff.removedBefore[line] || changes.colorOf(diff, line) != null) {
						marked.add(Math.max(0, Math.min(line, diff.marks.length - 1)));
					}
				}
			}
			int nearest = -1;
			for (int line : marked) {
				if (nearest < 0 || Math.abs(y(line) - y) < Math.abs(y(nearest) - y)) {
					nearest = line;
				}
			}
			return nearest;
		}

		/** Top of the tick of a line: a short file keeps the ticks next to its lines in the map */
		private int y(int line) {
			return (int) (line * step());
		}

		private double step() {
			return Math.min(txtAreaMiniMap.getLineHeight(), getHeight() / (double) Math.max(1, txtAreaMiniMap.getLineCount()));
		}

		@Override
		protected void paintComponent(Graphics g) {
			g.setColor(txtAreaMiniMap.getBackground());
			g.fillRect(0, 0, getWidth(), getHeight());
			g.setColor(new Color(128, 128, 128, 60));
			g.fillRect(0, 0, getWidth(), getHeight());
			paintChanges(g);
			g.setColor(MATCH_COLOR);
			for (int line : lines) {
				g.fillRect(CHANGES_STRIPE + 1, y(line), getWidth() - CHANGES_STRIPE - 2, 3);
			}
			for (int line : Bookmarks.lines(targetTemp)) {
				int y = y(line);
				g.setColor(Color.WHITE);
				g.fillRect(CHANGES_STRIPE + 1, y, 7, 6);
				g.setColor(Bookmarks.COLOR);
				g.fillRect(CHANGES_STRIPE + 2, y + 1, 5, 4);
			}
		}

		private void paintChanges(Graphics g) {
			DiffGutter changes = DiffGutter.of(targetTemp);
			LineDiff.Result diff = changes == null ? null : changes.getShown();
			if (diff == null) {
				return;
			}
			int height = Math.max(3, (int) Math.ceil(step()));
			int lastY = -1;
			Color last = null;
			for (int line = 0; line < diff.marks.length; line++) {
				Color color = changes.colorOf(diff, line);
				int y = y(line);
				// many lines share a pixel in a long file: painted once
				if (color != null && (y != lastY || color != last)) {
					g.setColor(color);
					g.fillRect(0, y, CHANGES_STRIPE, height);
					lastY = y;
					last = color;
				}
			}
			g.setColor(changes.removedColor(diff));
			for (int line = 0; line < diff.removedBefore.length; line++) {
				if (diff.removedBefore[line]) {
					g.fillRect(0, Math.max(0, y(line) - 1), CHANGES_STRIPE + 1, 3);
				}
			}
		}
	}

	/**
	 * Synchronize target text area reference
	 */
	public void safeSyncCaretToTxtReference() {
		if (tooLarge()) {
			return;
		}
		try {
			RSyntaxTextArea reference = dialogManager.getTargetTextArea();
			startTemp = txtAreaMiniMap.getSelectionStart();
			endTemp = txtAreaMiniMap.getSelectionEnd();
			syncReferenceCaretPosition(reference,startTemp, endTemp);
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	/**
	 * Synchronize mini-map
	 */
	public void safeSyncCaretFromTxtReference() {
		if (tooLarge()) {
			return;
		}
		try {
			RSyntaxTextArea reference = dialogManager.getTargetTextArea();
			startTemp = reference.getSelectionStart();
			endTemp = reference.getSelectionEnd();
			syncCaretPosition( startTemp, endTemp);
		} catch (Exception e) {
			e.printStackTrace();
		}
	}
	
	/**
	 * Refresh caret selection in minimap textArea 
	 */
	public void syncCaretPosition(int start, Integer end) {
		try {
			
			if (end != start) {
				txtAreaMiniMap.setSelectionStart(start);
				txtAreaMiniMap.setSelectionEnd(end);
			}else {
				txtAreaMiniMap.setCaretPosition(Math.max(0, end - 1));
				txtAreaMiniMap.setCaretPosition(end);
			}
			
			RXTextUtilities.centerLineFullInScrollPane(txtAreaMiniMap, true, false);
			dialogManager.getTargetTextArea().requestFocus();
			
		} catch (Exception e) {
			logger.warn("ERROR setting caret position into textArea miniMap");
		}
	}
	
	/**
	 * Refresh caret selection in target main Text Area
	 */
	public void syncReferenceCaretPosition(RSyntaxTextArea reference, int start, Integer end) {
		try {
			reference.requestFocus();
			
			if (end != start) {
				reference.setSelectionStart(start);
				reference.setSelectionEnd(end);
			}else{
				reference.setCaretPosition(Math.max(0, end));
				reference.setCaretPosition(end);
			}
			
			RXTextUtilities.centerLineFullInScrollPane(reference);
			
		} catch (Exception e) {
			logger.warn("ERROR setting caret position into textArea reference map");
		}
	}
	
	public RSyntaxTextArea getTxtAreaMiniMap() {
		return txtAreaMiniMap;
	}

	public void setTxtAreaMiniMap(RSyntaxTextArea txtAreaMiniMap) {
		this.txtAreaMiniMap = txtAreaMiniMap;
	}

	public JScrollPane getCurrentScrollPane() {
		return currentScrollPane;
	}

	public void setCurrentScrollPane(JScrollPane currentScrollPane) {
		this.currentScrollPane = currentScrollPane;
	}

	/**
	 * Get a shared instance of text area, useful if used only one at once
	 */
	public static MapTextAreaPanel getSingletonLazy(ITextAreaDialogs dialogManager) {
		singletonInstance = (singletonInstance == null)? new MapTextAreaPanel(dialogManager) : singletonInstance;
		return singletonInstance;
	}

}
