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

import various.common.light.i18n.I18n;
import various.common.light.gui.ShortcutKeys;
import static java.awt.Event.ALT_MASK;
import static java.awt.Event.SHIFT_MASK;

import java.awt.AWTException;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionListener;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.Vector;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.UnaryOperator;

import javax.swing.AbstractAction;
import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.KeyStroke;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.Border;
import javax.swing.border.LineBorder;
import javax.swing.border.MatteBorder;
import javax.swing.event.DocumentListener;
import javax.swing.event.HyperlinkEvent;
import javax.swing.event.HyperlinkListener;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import javax.swing.text.BadLocationException;

import org.apache.commons.io.FileUtils;
import org.apache.log4j.Logger;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.SyntaxConstants;
import org.fife.ui.rsyntaxtextarea.parser.Parser;
import org.fife.ui.rsyntaxtextarea.spell.SpellingParser;
import org.fife.ui.rtextarea.RTextScrollPane;

import gui.commons.frameutils.utils.GuiUtilsExtended;
import gui.commons.jmenu.BrowserOpenerMenu;
import gui.texteditor.commons.TextEditTooltips;
import gui.texteditor.commons.diff.DiffGutter;
import gui.texteditor.commons.diff.DiskCompare;
import gui.texteditor.commons.tabbededitor.IChangeMonManager;
import gui.texteditor.commons.tabbededitor.ITabsManager;
import gui.texteditor.commons.utils.RsyntaxUtils;
import gui.texteditor.commons.utils.ViewportSpellingParser;
import gui.commons.frameutils.frame.arch.ToolIcons;
import gui.texteditor.commons.templates.TemplateLibrary;
import gui.texteditor.commons.templates.TemplatePalette;
import initializer.configs.impl.INItializer;
import initializer.configs.impl.om.TextEditorOption;
import os.commons.utils.SysUtils;
import plugin.api.AbstractPluginApplicationApi;
import plugin.api.AbstractPluginApplicationApi.PluginType;
import plugin.api.PluginJMenuCreator;
import plugin.api.PluginJMenuCreator.ObjectRetriever;
import plugin.external.arch.IPlugin;
import plugin.external.arch.IPluginParentExecutor.FunctionType;
import resources.GeneralConfig;
import resources.IconsPathConfigurator;
import various.common.light.files.FileVarious;
import various.common.light.files.FileWorker;
import various.common.light.files.watcher.FileChangeMonitor;
import various.common.light.gui.Fonts;
import various.common.light.gui.GuiUtils;
import various.common.light.gui.MenuSetter;
import various.common.light.gui.RXTextUtilities;
import various.common.light.gui.dnd.FileDrop;
import various.common.light.om.ICommonShortcuts;
import various.common.light.om.SelectionDtoFull;
import various.common.light.utility.primitive.DynaBoolean;
import various.common.light.utility.string.CaseConverter;
import various.common.light.utility.string.StringWorker;
import various.common.light.utility.string.StringWorker.EOL;
import various.common.light.utility.string.TextAreaStringEditor;
import various.common.light.utility.time.AmAsyncAction;
import various.common.light.gui.LinkOpener;

public class TabTextEditorObject {

	static Logger logger = Logger.getLogger(TabTextEditorObject.class);

	public static final Font DEFAULT_FONT = Fonts.of("Segoe UI", Font.BOLD, 18);

	public static final int TXT_AREA_PARSER_DELAY = 500;

	public Parser lastLazyInitParser;
	public String lastLazyInitParserDict;

	// Interfaces for file monitor actions and shortcuts commons
	public ICommonShortcuts shortcutsManager;
	public IChangeMonManager checkChangesMonitor;

	/** Templates folder, shared by every tab (texts cached) */
	private static TemplateLibrary templates;
	public ITabsManager iTabsManager;

	// Normal Pojo fields
	public FileChangeMonitor fileMonitorManager;
	/** The file as last read or written by this tab, null = not known: tells a real external change from an event without one */
	public volatile DiskStamp diskStamp;
	public File loadedFile;
	/** Encoding the text of this tab was read with (detected or fixed): the file is saved with it again; null = the default one */
	public String encoding;
	/** Encoding chosen by hand to read the file of this tab, null = the one given by the preferences */
	public String forcedEncoding;
	/** The file has bytes that are not valid in the encoding: they are not in the text, a save would lose them */
	public boolean unreadableBytes;
	/** The file had line ends of more than one kind: a save makes them equal */
	public volatile boolean mixedLineEnds;
	/** The encoding was converted and the file not read again since */
	public boolean encodingConverted;
	/** Line ending found in the file, null for a new text or a file without line breaks */
	public EOL eol;
	public File tempFile;
	/** How the temporary file was when this tab read or wrote it; null = not known */
	public DiskStamp tempFileStamp;
	/** The draft of an old version: its text is in {@link #tempFile} now, but the list of the next start can still have this one */
	private File replacedTempFile;
	private DiskStamp replacedTempFileStamp;
	/** Marks of the lines changed since the last save, in the line number column */
	public DiffGutter diffGutter;
	public RTextScrollPane currentScrollPane;
	public ColumnTextArea textArea;
	public CustomUndoManager undoManager;
//	public FocusListener focusTxtAreaMonitor;
	public boolean unsaved = false;

	/** Pinned tabs stay on the left of the others and show a pin instead of the close button */
	public volatile boolean pinned = false;
	public Parser currentParser;

	public FileDrop fileDrop;

	public INItializer currentConfig;

	private HyperlinkListener hyperLinkListener;
	private MouseMotionListener mouseMotionListener;
	private java.awt.event.MouseListener mouseListener;

	private TabTextEditorObject selfReference;

	private AtomicInteger lastLine;

	private SelectionDtoFull textAreaContentBackup;
	private int linePositionBackup = 0;

	private AtomicBoolean tailMode;

	public TabTextEditorObject(ITabsManager iTabsManager, File file, String text, DocumentListener docListener, final INItializer configuration, IChangeMonManager checkChangesMonitor, ICommonShortcuts shortcutsManager) {

		ColumnTextArea.UNDO_LIMIT = GeneralConfig.UNDO_MAX_LIM;

		tailMode = new AtomicBoolean();
		selfReference = this;
		loadedFile = file;
		this.checkChangesMonitor = checkChangesMonitor;
		this.shortcutsManager = shortcutsManager;

		this.currentConfig = configuration;

		this.iTabsManager = iTabsManager;

		lastLazyInitParserDict = currentConfig.getTextEditorOpt().prefDictspellChecker;

		textArea = new ColumnTextArea(GeneralConfig.RECTANGULAR_TXT_SELECTION_ALLOWED, shortcutsManager);
		textArea.setMinimumSize(new Dimension(300,40));
		textArea.setParserDelay(TXT_AREA_PARSER_DELAY);
		textArea.addParser(new gui.texteditor.commons.format.DataParser());
		textArea.setEditable(true);
		undoManager = textArea.getUndoManager();
		if(undoManager == null)
			textArea.createUndoManager();
		undoManager.setCommonBeforeAction(()->{storeSelectionDto(true);});
		undoManager.setCommonAfterAction(()->{restoreSelectionDto(true);});

		Border dropBorder = new MatteBorder(12,12,12,12, new Color(61, 111, 191,80));
		fileDrop = new FileDrop(textArea, dropBorder,
				(files)->{SwingUtilities.invokeLater(()->{iTabsManager.loadFiles(files);});});

		currentScrollPane = new RTextScrollPane(textArea);

		currentScrollPane.setBorder(new LineBorder(Color.GRAY, 2));
		currentScrollPane.setBackground(Color.DARK_GRAY);
		currentScrollPane.setMinimumSize(new Dimension(300,40));

		currentScrollPane.getGutter().setBackground(new Color(30,30,30));
		currentScrollPane.getGutter().setForeground(Color.LIGHT_GRAY);
		currentScrollPane.getGutter().setLineNumberFont(DEFAULT_FONT);
		diffGutter = DiffGutter.install(this, currentScrollPane.getGutter());
		EditorExtras.installBookmarks(currentScrollPane);

		currentScrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
		currentScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);

		// TEXT AREA LISTENER
		textArea.getDocument().addDocumentListener(docListener);
//		focusTxtAreaMonitor = getFocusListenerTxtCursor();

		// TAB FOCUS CHANGES LISTENER
//		textArea.addFocusListener(focusTxtAreaMonitor);

		lastLine = new AtomicInteger(textArea.getCaretLineNumber());

		textArea.addMouseListener(new MouseAdapter() {

			@Override
			public void mouseReleased(MouseEvent e) {
				int currentLine = textArea.getCaretLineNumber();
				if(Math.abs(lastLine.get() - currentLine) > GeneralConfig.HISTORY_MOUSECLICK_LINES_DIFF_TO_ADD) {
					lastLine.set(currentLine);
					selfReference.iTabsManager.addToHistory(selfReference);
				}
			}
		});

		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				defaultAddsToPopupMenu();
				updateTextAreaPreferences(currentConfig);
				textArea.repaint();
			}
		});
	}

	/** Not null while the content of the tab (text of the file or its viewer) is still to be loaded: it is loaded when the tab is first shown */
	/** True once theme, syntax and options were applied for this tab: its first display applies them before showing it */
	public boolean styledOnce;
	/** Size and date of the file of an embedded viewer when it was last loaded (-1: unknown): a different value means it changed on disk */
	public long viewerFileSize = -1, viewerFileTime = -1;
	public volatile Runnable lazyLoader;

	public boolean isLazyPending() {
		return lazyLoader != null;
	}

	/** Integrated viewer shown instead of the text area (image studio, LogSearch, HTML...), or null for a normal text tab */
	public gui.commons.tabs.TabContent viewer;

	/** Id of the {@link gui.commons.tabs.TabImplementor} that opened the viewer (saved to reopen the tab at the next start) */
	public String viewerId;

	public boolean isEmbeddedViewer() {
		return viewer != null;
	}

	/**
	 * Shows the viewer in place of the text area, keeping this object as the tab owner: the rest of the editor keeps
	 * working with the same structure (the text area stays, empty and never saved over the file)
	 */
	public void embedViewer(gui.commons.tabs.TabContent content) {
		this.viewer = content;
		currentScrollPane.setLineNumbersEnabled(false);
		currentScrollPane.setFoldIndicatorEnabled(false);
		// the bookmark column too: alone it kept the whole strip on the side of the viewer
		currentScrollPane.setIconRowHeaderEnabled(false);
		currentScrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER);
		currentScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		// RTextScrollPane.setViewportView accepts only text areas: the viewport itself has no such limit
		viewerHolder = new ViewerHolder(content.getComponent());
		currentScrollPane.getViewport().setView(viewerHolder);
	}

	private ViewerHolder viewerHolder;

	/** Not null for a tab opened from (or saved to) an encrypted file: the text is encrypted again at every save */
	public gui.texteditor.commons.encrypted.EncryptedFileSupport.Binding encrypted;

	public boolean isEncrypted() {
		return encrypted != null;
	}

	/** Wipes the secrets of an encrypted tab (the tab is closed) */
	public void closeEncrypted() {
		if (encrypted != null) {
			encrypted.close();
			encrypted = null;
		}
	}

	public boolean supportsFullscreen() {
		return viewer != null && viewerHolder != null && viewer.supportsFullscreen();
	}

	public boolean isFullscreen() {
		return viewer != null && gui.commons.tabs.ViewerFullScreen.isActive((javax.swing.JComponent) viewer.getComponent());
	}

	/** Moves the viewer to a full screen window (on the screen of the application) and back; false if this tab has no such viewer */
	public boolean toggleFullscreen() {
		if (!supportsFullscreen()) {
			return false;
		}
		final gui.commons.tabs.TabContent content = viewer;
		gui.commons.tabs.ViewerFullScreen.toggle((javax.swing.JComponent) content.getComponent(), content::onSelected);
		return true;
	}

	/** Gives the tab back to the text editor (used when the last tab is closed: it stays as an empty text tab) */
	public void releaseViewer() {
		if (viewer == null) {
			return;
		}
		gui.commons.tabs.ViewerFullScreen.exit((javax.swing.JComponent) viewer.getComponent()); // back in its tab before it is released
		viewer.dispose();
		viewer = null;
		viewerHolder = null;
		viewerId = null;
		currentScrollPane.getViewport().setView(textArea);
		currentScrollPane.setLineNumbersEnabled(true);
		currentScrollPane.setFoldIndicatorEnabled(true);
		currentScrollPane.setIconRowHeaderEnabled(true);
		currentScrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
		currentScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
	}

	/** Viewport content that always takes the whole viewport (the viewer scrolls by itself if it needs to) */
	private static class ViewerHolder extends javax.swing.JPanel implements javax.swing.Scrollable {
		private static final long serialVersionUID = 1L;

		ViewerHolder(java.awt.Component content) {
			super(new java.awt.BorderLayout());
			add(content, java.awt.BorderLayout.CENTER);
		}

		@Override
		public Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(java.awt.Rectangle r, int o, int d) {
			return 16;
		}

		@Override
		public int getScrollableBlockIncrement(java.awt.Rectangle r, int o, int d) {
			return 64;
		}

		@Override
		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight() {
			return true;
		}
	}

	public File saveTempFile() throws IOException {
		if (encrypted != null) {
			throw new IOException("The text of an encrypted tab is never written in plain form");
		}
		boolean mine = tempFile != null && tempFile.exists() && !isTempFileOfOthers();
		// not in COMMON_DATA/TXT: the versions up to 0.9.136 delete there what is not in their tabs
		File oldFolder = FileVarious.getCanonicalFileSafe(GeneralConfig.USER_PERSONAL_DIR_SCREEPT_ROOT_FOLDER + "COMMON_DATA/TXT/");
		boolean again = mine && tempFile.canWrite() && !oldFolder.equals(FileVarious.getCanonicalFileSafe(tempFile).getParentFile());
		File target = again ? tempFile
				: AbstractPluginApplicationApi.getAvailableProviders().get(0).saveTempFileInApplicationFolder("draft-" + java.util.UUID.randomUUID() + ".txt", true, "COMMON_DATA/DRAFTS/");
		if (again) {
			tempFileStamp = null; // if the write fails nobody knows what is there
		}

		// UTF-8 whatever encoding was chosen in the preferences: a draft keeps every character
		if (!FileWorker.writeStringToFileEncoded(StringWorker.normalizeStringToEol(textArea.getText(), EOL.defaultEol), target, true, "UTF-8")) {
			if (!again) {
				FileUtils.deleteQuietly(target); // new and half written: no tab and no list knows it
			}
			throw new IOException("Cannot write " + target);
		}
		if (mine && !again) {
			replacedTempFile = tempFile;
			replacedTempFileStamp = tempFileStamp;
		}
		tempFile = target;
		tempFileStamp = DiskStamp.ofAnySize(target);

		return tempFile;
	}

	/** Another ScreepT had the same draft open, and wrote its text there: neither to be written over nor deleted */
	public boolean isTempFileOfOthers() {
		return isOfOthers(tempFile, tempFileStamp);
	}

	private static boolean isOfOthers(File file, DiskStamp stamp) {
		return file != null && stamp != null && file.isFile() && !stamp.matches(file);
	}

	/** The temporary files of this tab, without the ones that another ScreepT wrote meanwhile */
	public List<File> ownTempFiles() {
		List<File> own = new ArrayList<File>();
		if (tempFile != null && !isTempFileOfOthers()) {
			own.add(tempFile);
		}
		if (replacedTempFile != null && !isOfOthers(replacedTempFile, replacedTempFileStamp)) {
			own.add(replacedTempFile);
		}
		return own;
	}

	/** To be called when the list of the next start has the new file: until then the old one is the one that it opens */
	public void deleteReplacedTempFile() {
		if (!isOfOthers(replacedTempFile, replacedTempFileStamp)) {
			FileUtils.deleteQuietly(replacedTempFile);
		}
		replacedTempFile = null;
		replacedTempFileStamp = null;
	}

	public void deleteTempFile() {
		if (!isTempFileOfOthers()) {
			FileUtils.deleteQuietly(tempFile);
		}
		deleteReplacedTempFile();
	}

	/** The text goes to this tab: closing the other one must not delete its temporary files */
	public void takeTempFiles(TabTextEditorObject other) {
		tempFile = other.tempFile;
		tempFileStamp = other.tempFileStamp;
		replacedTempFile = other.replacedTempFile;
		replacedTempFileStamp = other.replacedTempFileStamp;
		other.forgetTempFiles();
	}

	private void forgetTempFiles() {
		tempFile = null;
		tempFileStamp = null;
		replacedTempFile = null;
		replacedTempFileStamp = null;
	}

	public void resetData() {
		try {
			loadedFile = null;
			tailMode.set(false);
			checkAndApplyTailMode(); // the next text has to be typed
			Bookmarks.removeAll(textArea); // without text they would all end up on the first line
			textArea.setText("");
			unsaved = false;
			// how the closed file was written is not how the next text has to be
			encoding = null;
			forcedEncoding = null;
			encodingConverted = false;
			unreadableBytes = false;
			eol = null;
			diskStamp = null;
			forgetTempFiles();
			if (textArea.undoManager != null) {
				textArea.undoManager.discardAllEdits();
			}
		} catch (Exception e) {
			logger.error("An error ocurred while resetting data");
		}
	}

	private int spellRequestId = 0;
	private boolean spellCheckerOn = false;

	/** Encoding the user accepted to save with even if some characters become '?' */
	public String lossyEncodingAccepted;

	/** Turns the spellchecker on (only if it is not already, with this dictionary) or off */
	public void applySpellChecker(boolean on, String dictionaryPath) {
		if (!on) {
			disableSpellChecker();
		} else if (!spellCheckerOn || !dictionaryPath.equals(lastLazyInitParserDict)) {
			updateSpellCheckerParser(dictionaryPath, true);
		}
	}

	public void updateSpellCheckerParser(String newDictionaryPath, boolean forceReload) {
		detachSpellParser();
		RsyntaxUtils.removeAllParsers(textArea);
		final int id = ++spellRequestId;
		spellCheckerOn = true;
		lastLazyInitParserDict = newDictionaryPath;
		RsyntaxUtils.createNapplySpellingParserAsync(newDictionaryPath, textArea, () -> id == spellRequestId, p -> currentParser = p);
	}

	public void disableSpellChecker() {
		spellRequestId++;
		spellCheckerOn = false;
		detachSpellParser();
		RsyntaxUtils.removeAllParsers(textArea);
	}

	private void detachSpellParser() {
		if (currentParser instanceof ViewportSpellingParser) {
			((ViewportSpellingParser) currentParser).detach();
		}
		currentParser = null;
	}

	public boolean storeSelectionDto(boolean onlyCaretPsition) {
		if(textArea != null) {
			if(!onlyCaretPsition)
				textAreaContentBackup = new SelectionDtoFull(textArea);

			linePositionBackup = textArea.getCaretPosition();
		}
		else return false;

		return true;
	}

	public boolean restoreSelectionDto(boolean lineOnly) {
		boolean done = true;

		try {
			if(!lineOnly && textAreaContentBackup == null)
				done = storeSelectionDto(lineOnly);

			if(lineOnly) {
				if(linePositionBackup <= textArea.getDocument().getLength()) { // the text can be shorter now: the caret stays where the undo put it
					textArea.setCaretPosition(linePositionBackup);
				}
				RXTextUtilities.centerLineInScrollPane(textArea);
			} else {
				textAreaContentBackup.applySelectionDTO(textArea);
			}
		} catch (Throwable e) {
			logger.error("Cannot restore selection dto to text area", e);
		}

		return done;
	}

	public synchronized void freeRenderingMemory(boolean runGc) {
		storeSelectionDto(false);
		textArea.setText(null);
		if(runGc) {
			System.runFinalization();
			Runtime.getRuntime().gc();
		}
	}

	public synchronized void resetFromRenderingMemory() {
		restoreSelectionDto(false);
	}

	public FocusListener getFocusListenerTxtCursor() {
		return new FocusListener() {

			@Override
			public void focusLost(FocusEvent e) {
				SwingUtilities.invokeLater(new Runnable() {
					@Override
					public void run() {
						textArea.setCursor(GuiUtilsExtended.CURSOR_TEXT);
					}
				});
			}

			@Override
			public void focusGained(FocusEvent e) {
				SwingUtilities.invokeLater(new Runnable() {
					@Override
					public void run() {
						checkChangesMonitor.checkChanges();
						textArea.setCursor(GuiUtilsExtended.CURSOR_TEXT);
					}
				});
			}
		};
	}


	public void updateTextAreaPreferences(INItializer configuration) {

		TextEditorOption txtOptions = configuration.getTextEditorOpt();

		textArea.setTabSize(txtOptions.tabSize);
		textArea.setPaintTabLines(txtOptions.isTabLineVisible());
		textArea.setAntiAliasingEnabled(txtOptions.antialiasedTxtArea);
		textArea.setCodeFoldingEnabled(txtOptions.codeFoldingEnabled);
		textArea.setAutoIndentEnabled(txtOptions.autoIndentEnabled);
		textArea.setMarkOccurrences(txtOptions.markOccurrences);
		textArea.setCloseCurlyBraces(txtOptions.closeCurlyBraces);
		textArea.setAntiAliasingEnabled(txtOptions.antialiasedTxtArea);
		textArea.setAnimateBracketMatching(txtOptions.animateBracketMatching);
		textArea.setBracketMatchingEnabled(txtOptions.bracketMatchingEnabled);
		textArea.setPaintMatchedBracketPair(txtOptions.paintMatchedBracketPair);
		textArea.setFadeCurrentLineHighlight(txtOptions.fadeCurrentLineHighlight);
		textArea.setUseFocusableTips(txtOptions.useFocusableTips);
		textArea.setHighlightSecondaryLanguages(txtOptions.highlightSecondaryLanguages);
		textArea.setFractionalFontMetricsEnabled(txtOptions.fractionalFontMetricsEnabled);
		textArea.setTabsEmulated(txtOptions.tabSpacesEmulated);
		hyperLinksEnabled(txtOptions.hyperLinksEnabled);
		textArea.setShowMatchedBracketPopup(txtOptions.showBracketsPopup);
		textArea.setEOLMarkersVisible(txtOptions.markEndOfLine);
		textArea.setDragEnabled(true);
		textArea.setMarkOccurrencesDelay(200);
		textArea.setPaintMarkOccurrencesBorder(txtOptions.paintMarkOccurrencesBorder);
		textArea.setRoundedSelectionEdges(txtOptions.roundedSelectionEdges);
		textArea.setClearWhitespaceLinesEnabled(txtOptions.clearWhitespaceLinesEnabled);
		textArea.setWhitespaceVisible(txtOptions.whiteSpaceVisible);
		textArea.setLocale(configuration.getGenOpt().getLocale());
		textArea.setCloseMarkupTags(txtOptions.closeMarkupTags);
		ColumnTextArea.INTERLINE = txtOptions.interline;

		textArea.setUseFocusableTips(true);

		textArea.repaint();
	}

	/** Templates palette at the caret: insert one, or (save = true) save the selection as a new template */
	public void openTemplates(boolean save) {
		if (templates == null) {
			INItializer config = currentConfig; // not this tab: the static library must not keep a closed tab alive
			templates = new TemplateLibrary(new File(GeneralConfig.TEMPLATES_FOLDER),
					() -> config.getTextEditorOpt().lastSelectedTemplate,
					recent -> config.getTextEditorOpt().setLastSelectedTemplate(recent));
		}
		String name = loadedFile != null ? loadedFile.getName() : "";
		if (save) {
			TemplatePalette.showSaveSelection(textArea, templates, file -> iTabsManager.loadFiles(new File[] {file}), name);
		} else {
			TemplatePalette.showInsert(textArea, templates, file -> iTabsManager.loadFiles(new File[] {file}), name);
		}
	}

	public void enrichJPopUpMenu(ArrayList<Component> menuItemList) {

		if (menuItemList != null) {
			for (Component menuItem : menuItemList) {
				textArea.getPopupMenu().add(menuItem);
			}
		}
	}

	private void defaultAddsToPopupMenu() {

		int iconGap = 10;
		try {
			JMenuItem undoItem = (JMenuItem)textArea.getPopupMenu().getComponent(0);
			undoItem.setIcon(new ImageIcon(IconsPathConfigurator.ICON_UNDO));
			undoItem.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_Z, ShortcutKeys.MENU_MASK));

			JMenuItem redoItem = (JMenuItem)textArea.getPopupMenu().getComponent(1);
			redoItem.setIcon(new ImageIcon(IconsPathConfigurator.ICON_REDO));
			redoItem.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_Y, ShortcutKeys.MENU_MASK));

			JMenuItem cutItem = (JMenuItem)textArea.getPopupMenu().getComponent(3);
			cutItem.setIcon(new ImageIcon(IconsPathConfigurator.ICON_CUT));
			cutItem.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_X, ShortcutKeys.MENU_MASK));

			JMenuItem copyItem = (JMenuItem)textArea.getPopupMenu().getComponent(4);
			copyItem.setIcon(new ImageIcon(IconsPathConfigurator.ICON_COPY));
			copyItem.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_C, ShortcutKeys.MENU_MASK));

			JMenuItem pasteItem = (JMenuItem)textArea.getPopupMenu().getComponent(5);
			pasteItem.setIcon(new ImageIcon(IconsPathConfigurator.ICON_PASTE));
			pasteItem.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_V, ShortcutKeys.MENU_MASK));

			JMenuItem selectAllItem = (JMenuItem)textArea.getPopupMenu().getComponent(8);
			selectAllItem.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_A, ShortcutKeys.MENU_MASK));

		} catch (Exception e) {}

		// Copy with syntax highlighting
		JMenuItem copySyntaxHighlightItem = new JMenuItem(I18n.t("editor.copy_with_syntax_highlighting"));
		copySyntaxHighlightItem.setIcon(new ImageIcon(IconsPathConfigurator.ICON_PAINT_PALETTE));
		copySyntaxHighlightItem.addActionListener((e) -> {
			textArea.copyAsStyledText();
		});
		textArea.getPopupMenu().add(new JSeparator());
		textArea.getPopupMenu().add(copySyntaxHighlightItem);

		// TEMPLATES
		JMenuItem insertTemplateItem = new JMenuItem(I18n.t("tpl.menu_insert"));
		insertTemplateItem.setIcon(ToolIcons.of(ToolIcons.Kind.SEARCH, 16));
		insertTemplateItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_T, ShortcutKeys.MENU_MASK));
		insertTemplateItem.addActionListener(e -> openTemplates(false));
		textArea.getPopupMenu().add(insertTemplateItem);

		JMenuItem saveTemplateItem = new JMenuItem(I18n.t("tpl.menu_save"));
		saveTemplateItem.setIcon(ToolIcons.of(ToolIcons.Kind.ADD, 16));
		saveTemplateItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_T, ShortcutKeys.MENU_MASK | SHIFT_MASK));
		saveTemplateItem.addActionListener(e -> openTemplates(true));
		textArea.getPopupMenu().add(saveTemplateItem);

		// SPEECH (only with its plugin)
		JMenuItem readItem = new JMenuItem(I18n.t("toolbar.speak"));
		readItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, ShortcutKeys.MENU_MASK | ALT_MASK));
		readItem.addActionListener(e -> iTabsManager.readAloud(this));
		JMenuItem dictateItem = new JMenuItem(I18n.t("speech.dictate"));
		dictateItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, ShortcutKeys.MENU_MASK | ALT_MASK | SHIFT_MASK));
		dictateItem.addActionListener(e -> iTabsManager.dictate(this));
		textArea.getPopupMenu().add(readItem);
		textArea.getPopupMenu().add(dictateItem);
		textArea.getPopupMenu().addPopupMenuListener(new PopupMenuListener() {
			@Override
			public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
				saveTemplateItem.setEnabled(textArea.getSelectionStart() != textArea.getSelectionEnd());
				readItem.setVisible(iTabsManager.isSpeechAvailable());
				dictateItem.setVisible(iTabsManager.isSpeechAvailable());
				dictateItem.setEnabled(textArea.isEditable());
			}

			@Override
			public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
			}

			@Override
			public void popupMenuCanceled(PopupMenuEvent e) {
			}
		});

		// OPEN IN WEB BROWSER
		BrowserOpenerMenu browserOpener = new BrowserOpenerMenu("Open with browser", (Insets)null, (Font)null, () -> {
			try {
				return loadedFile.getCanonicalPath();
			} catch (IOException e1) {
				return null;
			}
		});
		browserOpener.setIcon(new ImageIcon(IconsPathConfigurator.ICON_NETWORK));
		textArea.getPopupMenu().add(browserOpener);



		// Color picker
		JMenuItem showColorPicker = new JMenuItem(I18n.t("editor.color_picker_converter"));
		showColorPicker.setIcon(new ImageIcon(IconsPathConfigurator.ICON_COLOR_SAMPLER));
		showColorPicker.addActionListener((e)->{
			iTabsManager.openColorPicker();
		});
		textArea.getPopupMenu().add(showColorPicker);

		// PLUGINS
		JMenu pluginsMenu = new JMenu(I18n.t("common.plugins"));
		textArea.getPopupMenu().add(pluginsMenu);

		Set<IPlugin> plugins = AbstractPluginApplicationApi.getAvailablePlugins(PluginType.TEXT_EDITOR, false, true);
		Iterator<IPlugin> iterator = plugins.iterator();
		while (iterator.hasNext()) {
			IPlugin plugin = iterator.next();
			if (plugin != null) {

				JMenu menu = getPluginsMenu(
						FunctionType.TEXT_AREA_RIGHT_CLICK_MENU,
						()->{return getSelectionDto();},
						plugin);

				if(menu != null && menu.getItemCount() > 0)
					pluginsMenu.add(menu);
			}
		}
		// COMPARE WITH THE SAVED FILE (JMeld of the Code Comparator plugin)
		final JMenuItem compareWithDiskItem = new JMenuItem(I18n.t("editor.compare_with_saved"));
		compareWithDiskItem.setIcon(new ImageIcon(IconsPathConfigurator.ICON_DIFFERENCES));
		compareWithDiskItem.setToolTipText(I18n.t("editor.compare_with_saved_tip"));
		compareWithDiskItem.addActionListener(e -> DiskCompare.compare(this));
		textArea.getPopupMenu().add(compareWithDiskItem);

		// EOL

		JMenuItem showFileLineTerminators = new JMenuItem(I18n.t("editor.view_linefeeds_from_file"));
		showFileLineTerminators.setIcon(new ImageIcon(IconsPathConfigurator.ICON_LINES_FILE));
		showFileLineTerminators.addActionListener(getShowLineTerminatorsPreview(true));

		JMenuItem showTextLineTerminators = new JMenuItem(I18n.t("editor.view_linefeeds_from_loaded_text"));
		showTextLineTerminators.setIcon(new ImageIcon(IconsPathConfigurator.ICON_LINES_SCREEN));
		showTextLineTerminators.addActionListener(getShowLineTerminatorsPreview(false));

		textArea.getPopupMenu().add(new JSeparator());
		JMenu eolActions = new JMenu(I18n.t("editor.normalize_end_of_line"));
		textArea.getPopupMenu().add(showFileLineTerminators);
		textArea.getPopupMenu().add(showTextLineTerminators);
		textArea.getPopupMenu().add(new JSeparator());
		textArea.getPopupMenu().add(eolActions);
		enrichPopUpMenuEolActions(eolActions);
		eolActions.addMouseListener(new MouseAdapter() {

			@Override
			public void mouseEntered(MouseEvent e) {
				enrichPopUpMenuEolActions(eolActions);
			}
		});

		// ENCODING (filled when opened: it depends on the state of the tab)
		final JMenu encodingMenu = new JMenu(I18n.t("editor.encoding_menu"));
		textArea.getPopupMenu().add(encodingMenu);
		encodingMenu.addMenuListener(new javax.swing.event.MenuListener() {
			@Override
			public void menuSelected(javax.swing.event.MenuEvent e) {
				encodingMenu.removeAll();
				iTabsManager.fillEncodingMenu(encodingMenu, TabTextEditorObject.this);
			}

			@Override
			public void menuDeselected(javax.swing.event.MenuEvent e) {
			}

			@Override
			public void menuCanceled(javax.swing.event.MenuEvent e) {
			}
		});

		// TEXT TRANSFORMATION
		final JMenu menuStringActions = new JMenu(I18n.t("common.text_transformation"));

		textArea.getPopupMenu().add(menuStringActions);
		enrichPopUpMenuStringActions(menuStringActions);
		menuStringActions.addMouseListener(new MouseAdapter() {

			@Override
			public void mouseEntered(MouseEvent e) {
				SwingUtilities.invokeLater(new Runnable() {
					@Override
					public void run() {
						enrichPopUpMenuStringActions(menuStringActions);
					}
				});
			}
		});

		JMenuItem filePropertiesItem = new JMenuItem(I18n.t("editor.file_properties"));
		filePropertiesItem.setIcon(new ImageIcon(IconsPathConfigurator.ICON_ABOUT));
		filePropertiesItem.addActionListener((e)->{
			try {
				ICommonShortcuts.triggerKeyEvent(true, true, false, true, false, KeyEvent.VK_ENTER);
			} catch (AWTException e1) {
				logger.error("Can't trigger properties frame keyAction");
			}
		});
		textArea.getPopupMenu().add(new JSeparator());
		textArea.getPopupMenu().add(filePropertiesItem);

		MenuSetter.setIconTextGap(textArea.getPopupMenu(), iconGap);
		MenuSetter.setMargin(textArea.getPopupMenu(), new Insets(3, 3, 3, 3));
		MenuSetter.setFont(textArea.getPopupMenu(), Fonts.of("Segoe UI", Font.PLAIN, 16));


		filePropertiesItem.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_ENTER, ALT_MASK));
		copySyntaxHighlightItem.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_C, ALT_MASK));
		showColorPicker.setAccelerator(KeyStroke.getKeyStroke( java.awt.event.KeyEvent.VK_P, ShortcutKeys.MENU_MASK | SHIFT_MASK | ALT_MASK));


		// SHOW/HIDE listener
		textArea.getPopupMenu().addPopupMenuListener(new PopupMenuListener() {

			@Override
			public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
				compareWithDiskItem.setVisible(DiskCompare.isAvailable());
				compareWithDiskItem.setEnabled(DiskCompare.canCompare(TabTextEditorObject.this));
				String selection = textArea.getSelectedText();
				if(!StringWorker.isEmpty(selection)) {
					copySyntaxHighlightItem.setEnabled(true);
				} else {
					copySyntaxHighlightItem.setEnabled(false);
				}

				if(FileVarious.validateFileOrDir(loadedFile)) {
					showFileLineTerminators.setEnabled(true);
					filePropertiesItem.setEnabled(true);
					browserOpener.setEnabled(true);
				} else {
					showFileLineTerminators.setEnabled(false);
					filePropertiesItem.setEnabled(false);
					browserOpener.setEnabled(false);
				}
			}

			@Override
			public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {

			}

			@Override
			public void popupMenuCanceled(PopupMenuEvent e) {
			}
		});
	}

	public SelectionDtoFull getSelectionDto() {
		return new SelectionDtoFull(textArea, loadedFile);
	}

	public static JMenu getPluginsMenu(FunctionType type, ObjectRetriever retriever, IPlugin plugin) {
		JMenu newOccurrence = new PluginJMenuCreator()
				.getPluginMenu(retriever, type, plugin, false);

		newOccurrence.setFont(GeneralConfig.DEFAULT_POP_UP_MENUS_FONT);
		MenuSetter.setFont(newOccurrence, GeneralConfig.DEFAULT_POP_UP_MENUS_FONT);
		if(!StringWorker.isEmpty(plugin.getTooltip()))
			newOccurrence.setToolTipText(plugin.getTooltip());

		return newOccurrence;
	}

	public void enrichPopUpMenuStringActions(final JMenu stringActions) {
		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				stringActions.removeAll();

				final JMenuItem uppercaseItem = new JMenuItem(GuiUtils.encapsulateInHtml("<b>TT</b> - Uppercase/Lowercase text"));
				uppercaseItem.setToolTipText(TextEditTooltips.tooltipTT);
				uppercaseItem.addActionListener(getUppercaseListener());
				uppercaseItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_UP, ShortcutKeys.MENU_MASK | SHIFT_MASK));

				final JMenuItem lowercaseItem = new JMenuItem(GuiUtils.encapsulateInHtml("<b>tt</b> - Lowercase text"));
				lowercaseItem.addActionListener(getLowercaseListener());
				lowercaseItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, ShortcutKeys.MENU_MASK | SHIFT_MASK));

				final JMenuItem uppercaseFirstItem = new JMenuItem(GuiUtils.encapsulateInHtml("<b>Tt Tt</b> - Uppercase first letters"));
				uppercaseFirstItem.setToolTipText(TextEditTooltips.tooltipTtTt);
				uppercaseFirstItem.addActionListener(getWordsUppercaseListener());

				final JMenuItem uppercasePostDotsItem = new JMenuItem(GuiUtils.encapsulateInHtml("<b>.Tt</b> - Uppercase after significant brokers"));
				uppercasePostDotsItem.setToolTipText(TextEditTooltips.tooltipUpperPostDots);
				uppercasePostDotsItem.addActionListener(getPostDotsUppercaseListener());
				uppercasePostDotsItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_PERIOD, ShortcutKeys.MENU_MASK | SHIFT_MASK));

				final JMenuItem lowercasePostDotsItem = new JMenuItem(GuiUtils.encapsulateInHtml("<b>.tt</b> - Lowercase after significant brokers"));
				lowercasePostDotsItem.setToolTipText(TextEditTooltips.tooltipLowerPostDots);
				lowercasePostDotsItem.addActionListener(getPostDotsLowercaseListener());

				final JMenuItem encapsulateTag = new JMenuItem(GuiUtils.encapsulateInHtml("<b>Surround with tag</b>"));
				encapsulateTag.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_T, ShortcutKeys.MENU_MASK | ALT_MASK));
				encapsulateTag.addActionListener(getEncapsulateTagListener());

				String tabHint = I18n.t("editor.see_tabsize_in_texteditor_subhead_panel");

				String tooltipTabsToSpaces = I18n.fmt("misc.replace_every_tab_with_x_spaces", textArea.getTabSize(), tabHint);
				final JMenuItem replaceTabsWithSpaces = new JMenuItem(tooltipTabsToSpaces);
				replaceTabsWithSpaces.setToolTipText(tooltipTabsToSpaces);
				replaceTabsWithSpaces.addActionListener(
					e -> {
						int linePosition = textArea.getCaretLineNumber();
						textArea.setText(StringWorker.replaceTabsWithSpaces(textArea.getText(), textArea.getTabSize()));
						resetPositionAndRevalidate(linePosition);
					});

				String tooltipSpacesToTabs = I18n.fmt("misc.replace_every_x_spaces_with_a", textArea.getTabSize(), tabHint);
				final JMenuItem replaceSpacesWithTabs = new JMenuItem(tooltipSpacesToTabs);
				replaceSpacesWithTabs.setToolTipText(tooltipSpacesToTabs);
				replaceSpacesWithTabs.addActionListener(
					e -> {
						int linePosition = textArea.getCaretLineNumber();
						textArea.setText(StringWorker.replaceSpacesWithTabs(textArea.getText(), textArea.getTabSize()));
						resetPositionAndRevalidate(linePosition);
					});

				stringActions.add(uppercaseItem);
				stringActions.add(lowercaseItem);
				stringActions.add(uppercaseFirstItem);
				stringActions.add(caseItem("Sentence case", CaseConverter::sentence));
				stringActions.add(caseItem("iNVERT cASE", CaseConverter::invert));
				stringActions.add(uppercasePostDotsItem);
				stringActions.add(lowercasePostDotsItem);
				stringActions.add(new JSeparator());
				stringActions.add(caseItem("camelCase", CaseConverter::camel));
				stringActions.add(caseItem("PascalCase", CaseConverter::pascal));
				stringActions.add(caseItem("snake_case", CaseConverter::snake));
				stringActions.add(caseItem("kebab-case", CaseConverter::kebab));
				stringActions.add(caseItem("CONSTANT_CASE", CaseConverter::constant));
				stringActions.add(new JSeparator());
				stringActions.add(encapsulateTag);
				stringActions.add(new JSeparator());
				stringActions.add(replaceTabsWithSpaces);
				stringActions.add(replaceSpacesWithTabs);

				MenuSetter.setMargin(stringActions, new Insets(3, 3, 3, 3));
				MenuSetter.setFont(stringActions, Fonts.of("Segoe UI", Font.PLAIN, 16));
			}
		});
	}

	/** Menu entry that applies a case conversion to the selection (or to the whole text) */
	private JMenuItem caseItem(String label, UnaryOperator<String> operation) {
		JMenuItem item = new JMenuItem(label);
		item.addActionListener(e -> {
			int linePosition = textArea.getCaretLineNumber();
			TextAreaStringEditor.transformSelectionOrAll(textArea, operation);
			resetPositionAndRevalidate(linePosition);
			shortcutsManager.revalidateUnsaved();
		});
		return item;
	}

	private void resetPositionAndRevalidate(int linePosition) {
		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				shortcutsManager.revalidateUnsaved();
				textArea.requestFocus();
				try {
					textArea.setCaretPosition(textArea.getLineStartOffset(linePosition));
					RXTextUtilities.centerLineFullInScrollPane(textArea);
				} catch (BadLocationException e1) {
					logger.warn("Cannot reset old line: " + linePosition);
				}
				textArea.revalidate();
				textArea.repaint();
			}
		});
	}

	private void enrichPopUpMenuEolActions(JMenu eolActions) {
		eolActions.removeAll();

		JMenuItem replacePrintedToLF = new JMenuItem(I18n.t("editor.normalize_to_lf_n_linux_s"));
		replacePrintedToLF.addActionListener(getReplaceEol(EOL.LF, false));
		JMenuItem replacePrintedToCR = new JMenuItem(I18n.t("editor.normalize_to_mac_cr_r_old"));
		replacePrintedToCR.addActionListener(getReplaceEol(EOL.CR, false));
		JMenuItem replacePrintedToCRLF = new JMenuItem(I18n.t("editor.normalize_to_windows_crlf_r_n"));
		replacePrintedToCRLF.addActionListener(getReplaceEol(EOL.CRLF, false));

		JSeparator separator = new JSeparator();

		JMenuItem replacePrintedToFileLF = new JMenuItem(I18n.t("editor.normalize_to_lf_and_write_to"));
		replacePrintedToFileLF.addActionListener(getReplaceEol(EOL.LF, true));
		JMenuItem replacePrintedToFileCR = new JMenuItem(I18n.t("editor.normalize_to_mac_cr_and_write"));
		replacePrintedToFileCR.addActionListener(getReplaceEol(EOL.CR, true));
		JMenuItem replacePrintedToFileCRLF = new JMenuItem(I18n.t("editor.normalize_to_windows_crlf_and_write"));
		replacePrintedToFileCRLF.addActionListener(getReplaceEol(EOL.CRLF, true));

		eolActions.add(replacePrintedToLF);
		eolActions.add(replacePrintedToCR);
		eolActions.add(replacePrintedToCRLF);

		eolActions.add(separator);

		eolActions.add(replacePrintedToFileLF);
		eolActions.add(replacePrintedToFileCR);
		eolActions.add(replacePrintedToFileCRLF);

		MenuSetter.setMargin(eolActions, new Insets(3, 3, 3, 3));
		MenuSetter.setFont(eolActions, Fonts.of("Segoe UI", Font.PLAIN, 16));
	}

	private AbstractAction getReplaceEol(EOL eolType, boolean saveToFile) {
		return new AbstractAction() {
			private static final long serialVersionUID = -6402837968440937281L;

			@Override
			public void actionPerformed(ActionEvent e) {

				// the document keeps only \n: the chosen EOL is written by the next saves
				textArea.setText(StringWorker.normalizeStringToLF(textArea.getText()));
				eol = eolType;
				if(saveToFile) {
					shortcutsManager.saveAsShortcut(eolType);
				}
			}
		};
	}

	private AbstractAction getShowLineTerminatorsPreview(boolean fromFile) {
		return new AbstractAction() {
			private static final long serialVersionUID = 5019052743964361436L;

			@Override
			public void actionPerformed(ActionEvent e) {
				JFrame frame = new JFrame(loadedFile != null ? loadedFile.getName() : "unsaved file");
				RSyntaxTextArea textAreaPopUp = new RSyntaxTextArea();
				JScrollPane scrollPane = new JScrollPane(textAreaPopUp);
				textAreaPopUp.setBackground(new Color(254, 255, 205));
				textAreaPopUp.setMargin(new Insets(12, 12, 12, 12));

				if(fromFile)try {
					textAreaPopUp.setText( loadedFile != null? StringWorker.makeCRLFvisible(loadedFile) : "Undefined File");
				} catch (IOException e1) {}
				else {
					textAreaPopUp.setText( textArea != null? StringWorker.makeCRLFvisible(textArea.getText()) : "Text unavailable");
					textAreaPopUp.setCaretPosition(textArea.getCaretPosition());
				}

				textAreaPopUp.setFont(new Font("DejaVu Sans Mono", Font.PLAIN, 13));
				scrollPane.setViewportView(textAreaPopUp);
				frame.add(scrollPane);
				frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
				frame.setUndecorated(true);
				frame.setAlwaysOnTop(true);
				GuiUtils.centerComponent(frame, 65);
				frame.setLocationRelativeTo(textArea.getTopLevelAncestor());
				GuiUtils.addEscAdapter(frame);
				try {
					if(mouseListener != null)
						textArea.removeMouseListener(mouseListener);
					if(mouseMotionListener != null)
						textArea.removeMouseMotionListener(mouseMotionListener);
				} catch (Exception e1) {
					logger.error("Can't remove mouse listeners from textarea");
				}
				textArea.addMouseListener(GuiUtils.getClickOutDisposeListener(frame));
				textArea.addMouseMotionListener(GuiUtils.getMouseExitedDisposeListener(frame));
				textAreaPopUp.addFocusListener(GuiUtils.getFocusOutDisposeListener(frame));
				frame.setVisible(true);

			}
		};
	}

	public void hyperLinksEnabled(boolean enabled) {
		textArea.setHyperlinksEnabled(enabled);
		if (enabled) {
			hyperLinkListener = hyperLinkListener != null ? hyperLinkListener : new HyperlinkListener() {
				AtomicBoolean canOpenAgain = new AtomicBoolean(true);
				AmAsyncAction timer = new AmAsyncAction(() -> {canOpenAgain.set(true);}, 4000);

				@Override
				public void hyperlinkUpdate(HyperlinkEvent e) {
					if(e != null && e.getURL() != null && canOpenAgain.get() && LinkOpener.isSafe(e.getURL().toString())) {
						canOpenAgain.set(false);
						timer.executeDelayedAsync();
						SysUtils.openUrlInBrowserNative(e.getURL().toString());
					}
				}
			};
			textArea.addHyperlinkListener(hyperLinkListener);
		} else if(hyperLinkListener != null){
			try {
				textArea.removeHyperlinkListener(hyperLinkListener);
			} catch (Exception e) {
				logger.error("Cannot remove hyperlink listener from textarea");
			}
		}
	}

	@Override
	public String toString() {
		try {
			return "TabTextEditorObj [loadedFile=" + loadedFile + ", currentScrollPane=" + currentScrollPane
					+ ", textArea=" + textArea + ", unsaved=" + unsaved + "]";
		} catch (Exception e) {
			return "EXCEPTION_WHILE_LOGGING";
		}
	}

	public ActionListener getLowercaseListener() {
		return e -> {
			int linePosition = textArea.getCaretLineNumber();
			TextAreaStringEditor.makeLowercaseSelection(textArea);
			resetPositionAndRevalidate(linePosition);
			shortcutsManager.revalidateUnsaved();
		};
	}

	public ActionListener getUppercaseListener() {
		return e -> {
			int linePosition = textArea.getCaretLineNumber();
			TextAreaStringEditor.makeToggleUppercase(textArea);
			resetPositionAndRevalidate(linePosition);
			shortcutsManager.revalidateUnsaved();
		};
	}

	public ActionListener getWordsUppercaseListener() {
		return e -> {
			int linePosition = textArea.getCaretLineNumber();
			TextAreaStringEditor.makeWordsUppercase(textArea);
			resetPositionAndRevalidate(linePosition);
			shortcutsManager.revalidateUnsaved();
		};
	}

	public ActionListener getPostDotsUppercaseListener() {
		return e -> {
			int linePosition = textArea.getCaretLineNumber();
			TextAreaStringEditor.makeUppercasePostDotsNSeparators(textArea);
			resetPositionAndRevalidate(linePosition);
			shortcutsManager.revalidateUnsaved();
		};
	}

	public ActionListener getPostDotsLowercaseListener() {
		return e -> {
			int linePosition = textArea.getCaretLineNumber();
			TextAreaStringEditor.makeLowercasePostDotsNSeparators(textArea);
			resetPositionAndRevalidate(linePosition);
			shortcutsManager.revalidateUnsaved();
		};
	}

	public ActionListener getEncapsulateTagListener() {
		return e -> {
			boolean htmlLike = false;
			if(textArea.getSyntaxEditingStyle().equals(SyntaxConstants.SYNTAX_STYLE_XML) ||
			   textArea.getSyntaxEditingStyle().equals(SyntaxConstants.SYNTAX_STYLE_MXML) ||
			   textArea.getSyntaxEditingStyle().equals(SyntaxConstants.SYNTAX_STYLE_HTML)) {
				htmlLike = true;
			}
			int linePosition = textArea.getCaretLineNumber();
			Vector<String> tags = currentConfig.getTextEditorOpt().lastTagsUsed.getList();
			String tag = RsyntaxUtils.askForStringComboNullable(currentScrollPane, tags, "Specify the tag to use for sorrounding", "Specify tag");

//				String tag = new JOptionHelper(currentScrollPane).askForStringNullable("Specify the tag to use for sorrounding", "Specify tag");
			if(tag != null) {
				tags.add(tag);
				currentConfig.getTextEditorOpt().lastTagsUsed.setList(tags);
				currentConfig.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "lastTagsUsed", currentConfig.getTextEditorOpt().lastTagsUsed.toQuotedString(";"));

				String text = StringWorker.trimToEmpty(textArea.getSelectedText());
				tag = htmlLike ? GuiUtils.encapsulateInTag(text, tag) : tag+text+tag;
				int selStart = textArea.getSelectionStart();
				textArea.replaceSelection(tag);
				resetPositionAndRevalidate(linePosition);
				shortcutsManager.revalidateUnsaved();

				int selLength = tag.length();

				GuiUtils.launchThreadSafeSwing(()-> {
					try {
						Thread.sleep(200);
					} catch (InterruptedException e1) {}
					textArea.setSelectionStart(selStart);
					textArea.setSelectionEnd(selStart + selLength);
				});
			}
		};
	}

	/** True while the followed file is read again: the only change its text can have */
	public boolean readingFollowed;

	/**
	 * The text of a followed file is the one on the disk. Not editable is not enough: Enter, the text tools, the case menus and the
	 * replacements write in the document anyway, and a save would put that over a file that is still being written.
	 */
	private final javax.swing.text.DocumentFilter followedText = new javax.swing.text.DocumentFilter() {
		@Override
		public void remove(FilterBypass fb, int offset, int length) throws javax.swing.text.BadLocationException {
			if(readingFollowed || !tailMode.get()) {
				super.remove(fb, offset, length);
			}
		}

		@Override
		public void insertString(FilterBypass fb, int offset, String text, javax.swing.text.AttributeSet attributes) throws javax.swing.text.BadLocationException {
			if(readingFollowed || !tailMode.get()) {
				super.insertString(fb, offset, text, attributes);
			}
		}

		@Override
		public void replace(FilterBypass fb, int offset, int length, String text, javax.swing.text.AttributeSet attributes) throws javax.swing.text.BadLocationException {
			if(readingFollowed || !tailMode.get()) {
				super.replace(fb, offset, length, text, attributes);
			}
		}
	};

	public void checkAndApplyTailMode() {
		javax.swing.text.AbstractDocument document = (javax.swing.text.AbstractDocument) textArea.getDocument();
		if(tailMode.get()) {
			textArea.setEditable(false);
			document.setDocumentFilter(followedText);
			textArea.discardAllEdits(); // undo does not pass from the filter
		} else {
			textArea.setEditable(true);
			if(document.getDocumentFilter() == followedText) {
				document.setDocumentFilter(null);
			}
		}
	}

	public AtomicBoolean getTailMode() {
		return tailMode;
	}

	public void setTailMode(AtomicBoolean tailMode, DynaBoolean canActivate) {
		if(loadedFile != null && loadedFile.exists() && canActivate.isTrue()) {
			this.tailMode = tailMode;
			unsaved = tailMode.get() ? false : unsaved;

		} else if(!tailMode.get()){
			this.tailMode.set(false);

		} else {
			return;
		}

		checkAndApplyTailMode();
	}
}
