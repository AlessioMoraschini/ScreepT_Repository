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
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JScrollPane;

import org.fife.ui.rsyntaxtextarea.DocumentRange;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rtextarea.RTextAreaHighlighter;
import org.fife.ui.rtextarea.SearchContext;
import org.fife.ui.rtextarea.SearchEngine;

import gui.commons.guistyle.GUIStyleSettingsExtended;
import gui.texteditor.commons.utils.dialog.ITextAreaDialogs;
import gui.texteditor.commons.utils.panels.arch.IParentPanel;
import gui.texteditor.commons.utils.panels.arch.TogglePanelTextArea;
import net.miginfocom.swing.MigLayout;

import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.text.BadLocationException;

import resources.GeneralConfig;
import various.common.light.gui.RXTextUtilities;

public class MapTextAreaPanel extends TogglePanelTextArea implements IParentPanel{
	private static final long serialVersionUID = 8967000441862912408L;

	public static MapTextAreaPanel singletonInstance = null;
	
	/** Background of the lines with a match, and color of the matches themselves */
	private static final Color MATCH_LINE_COLOR = new Color(255, 170, 40, 110);
	private static final Color MATCH_COLOR = new Color(255, 150, 0);
	private static final int MAX_MARKED_LINES = 5000;
	
	/** Positions of the matches in the whole document, beside the map */
	private final MatchStrip matchStrip = new MatchStrip();
	private RSyntaxTextArea txtAreaMiniMap;
	private RSyntaxTextArea targetTemp;
	
	private int startTemp = 0;
	private Integer endTemp = null;
	/** Search whose matches are highlighted in the map, null for none */
	private SearchContext searchMarks;
	
	public MapTextAreaPanel(final ITextAreaDialogs dialogManager) {
		this.txtAreaMiniMap = new RSyntaxTextArea();
		singletonInstance = this;
		
		this.currentScrollPane = new JScrollPane();
		setLayout(new MigLayout("fill, insets 1, hidemode 2", "[200px,grow]0[]", "[270px,grow]"));
		
		setBorder(new EmptyBorder(0,0,0,0));

		add(currentScrollPane, "cell 0 0,grow");
		this.dialogManager = dialogManager;
		
		add(currentScrollPane, "cell 0 0,grow");
		matchStrip.setVisible(false);
		add(matchStrip, "cell 1 0,growy,w 12!");
		currentScrollPane.setViewportView(txtAreaMiniMap);
		currentScrollPane.setBorder(new EmptyBorder(0,0,0,0));
		currentScrollPane.setBackground(Color.black);
		currentScrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
		currentScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		currentScrollPane.getVerticalScrollBar().setUnitIncrement(GeneralConfig.NORMAL_WHEEL_SPEED * 2);

		txtAreaMiniMap.setBorder(new EmptyBorder(0,0,0,0));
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
					showText(targetTemp.getText());
//					txtAreaMiniMap.setCurrentLineHighlightColor(txtAreaMiniMap.getBackground().brighter());
					txtAreaMiniMap.setFont(GeneralConfig.TXT_EDITOR_MINIMAP_FONT);
					
					logger.debug("loading theme: " + targetTemp.getSyntaxScheme() + " into text Area minimap");
					dialogManager.loadThemeIntoTarget(txtAreaMiniMap);
//					currentScrollPane.setBackground(Color.black);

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
			showText(targetTemp.getText());
			safeSyncCaretFromTxtReference();
			applySearchMarks();
		} catch (Exception e) {
			e.printStackTrace();
		}
	}
	
	/** The map is read only: without this its undo history would keep a copy of every text shown, also of the closed files */
	private void showText(String text) {
		txtAreaMiniMap.setText(text);
		txtAreaMiniMap.discardAllEdits();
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
		if (searchMarks == null) {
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
		matchStrip.setVisible(!lines.isEmpty());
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

	/** One tick for every line with a match, placed as in the whole document; a click goes to the nearest one */
	private final class MatchStrip extends JComponent {
		private static final long serialVersionUID = 1L;
		private List<Integer> lines = new ArrayList<Integer>();

		MatchStrip() {
			setPreferredSize(new Dimension(12, 0));
			setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			addMouseListener(new MouseAdapter() {
				@Override
				public void mousePressed(MouseEvent e) {
					int nearest = -1;
					for (int line : lines) {
						if (nearest < 0 || Math.abs(y(line) - e.getY()) < Math.abs(y(nearest) - e.getY())) {
							nearest = line;
						}
					}
					if (nearest >= 0) {
						goToLine(nearest);
					}
				}
			});
		}

		/** Top of the tick of a line: a short file keeps the ticks next to its lines in the map */
		private int y(int line) {
			double step = Math.min(txtAreaMiniMap.getLineHeight(), getHeight() / (double) Math.max(1, txtAreaMiniMap.getLineCount()));
			return (int) (line * step);
		}

		@Override
		protected void paintComponent(Graphics g) {
			g.setColor(txtAreaMiniMap.getBackground());
			g.fillRect(0, 0, getWidth(), getHeight());
			g.setColor(new Color(128, 128, 128, 60));
			g.fillRect(0, 0, getWidth(), getHeight());
			g.setColor(MATCH_COLOR);
			for (int line : lines) {
				g.fillRect(2, y(line), getWidth() - 4, 3);
			}
		}
	}

	/**
	 * Synchronize target text area reference
	 */
	public void safeSyncCaretToTxtReference() {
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
