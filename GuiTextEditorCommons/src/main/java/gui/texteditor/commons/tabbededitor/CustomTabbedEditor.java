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
package gui.texteditor.commons.tabbededitor;

import various.common.light.i18n.I18n;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.event.ActionListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.event.FocusAdapter;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.Collections;
import javax.swing.Icon;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JRootPane;
import javax.swing.KeyStroke;
import javax.swing.Timer;
import javax.swing.UIManager;
import gui.commons.tabs.ViewerIcons;
import gui.commons.tabbedpaneutils.TabHeadPanel_Full;
import various.common.light.gui.ShortcutKeys;
import gui.texteditor.commons.utils.RsyntaxUtils;
import gui.texteditor.commons.encrypted.EncryptedFileSupport;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import gui.texteditor.commons.logsearch.LogSearchFrame;
import javax.swing.border.EmptyBorder;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;

import org.apache.log4j.Logger;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rtextarea.RTextScrollPane;

import gui.commons.dialogutils.JOptionHelperExtended;
import gui.commons.frameutils.frame.ImageViewerFrame;
import gui.commons.frameutils.utils.GuiUtilsExtended;
import gui.commons.general.MyFileView;
import gui.commons.tabbedpaneutils.CustomTabbedPaneUI_v1;
import gui.commons.tabbedpaneutils.TabUtils;
import gui.commons.tabbedpaneutils.TabbedPaneMouseWheelListener;
import gui.texteditor.commons.om.Bookmarks;
import gui.texteditor.commons.om.ColumnTextArea;
import gui.texteditor.commons.om.EditorHint;
import gui.texteditor.commons.om.HistoryNode;
import gui.texteditor.commons.om.SupportedFileTextEditor;
import gui.commons.tabs.TabContent;
import gui.commons.tabs.TabImplementor;
import gui.commons.tabs.TabImplementors;
import gui.texteditor.commons.om.DiskStamp;
import gui.texteditor.commons.om.TabTextEditorObject;
import initializer.configs.impl.INItializer;
import resources.GeneralConfig;
import resources.IconsPathConfigurator;
import various.common.light.files.FileVarious;
import various.common.light.files.EncodingDetector;
import various.common.light.files.EolDetector;
import various.common.light.utility.string.StringWorker.EOL;
import various.common.light.files.FileWorker;
import various.common.light.files.watcher.ChangeDTO;
import various.common.light.gui.GuiUtils;
import various.common.light.gui.RXTextUtilities;
import various.common.light.gui.dnd.FileDrop;
import various.common.light.om.LimitedConcurrentList;
import various.common.light.utility.manipulation.ConversionUtils;
import various.common.light.utility.string.StringWorker;

public class CustomTabbedEditor implements ITabsManager {

	// CustomTabbedEditor logger creation
	static Logger logger = Logger.getLogger(CustomTabbedEditor.class);

/////////////////////////////////// FIELDS ///////////////////////////////////

	public static final String DEFAULT_NEW_FILE_NAME = "New.txt";

	// Custom class used to display dialog messages
	public JOptionHelperExtended dialogHelper;

	public volatile boolean alreadySaving = false;
	public volatile boolean alreadyLoading = false;
	public volatile boolean alreadyrefreshing = false;
	public volatile boolean isFirstTabAdded = false;
	public volatile boolean isAddingTab = false;
	public volatile boolean isRemovingTab = false;
	public volatile boolean tabJustSwitched = false;

	private AtomicBoolean historyActionChanging = new AtomicBoolean(false);

	/* While true (restore at start) showing a tab does not load its content: the caller loads the tab in front with loadLazyContent */
	public volatile boolean lazyLoadDeferred = false;

	/* THIS WILL REPRESENT THE PREVIOUS INDEX */
	public int lastIndexTabbedPane = 0;

	/* THIS IS THE MAIN COMPONENT CONTAINING TABS */
	public JTabbedPane mainTabList;
	/* THE COMPONENT TO PLACE IN THE WINDOW: THE ROW OF THE PINNED TABS ABOVE mainTabList */
	private JPanel tabsHolder;
	private PinnedTabStrip pinnedStrip;

	/* THEESE ARE THE LOADED TABS, AND A REFERENCE TO THE CURRENT SELECTED */
	public LimitedConcurrentList<HistoryNode> navigationHistory;
	public LimitedConcurrentList<TabTextEditorObject> loadedList;
	public volatile TabTextEditorObject loadedTabObj;

	public INItializer currentConfiguration;
	public ITabbedEditorOwner tabEditorManager;
	public JTextComponent newFileStringTarget;

	public FileDrop fileDrop;

	public ChangeDTO changesHistory;
	public IChangeMonManager changeMonManager;

	public Component parent;

/////////////////////////////////// CONSTRUCTOR ///////////////////////////////////

	public CustomTabbedEditor(Component parent, INItializer configuration, ITabbedEditorOwner tabEditorManager) {
		this.parent = parent;
		this.tabEditorManager = tabEditorManager;
		this.newFileStringTarget = tabEditorManager.getNewFileStringTarget();
		this.currentConfiguration = (configuration != null)? configuration : new INItializer();
		this.loadedList = new LimitedConcurrentList<TabTextEditorObject>(Integer.MAX_VALUE);
		this.navigationHistory = new LimitedConcurrentList<HistoryNode>(GeneralConfig.MAX_HISTORY_SIZE);
		this.dialogHelper = new JOptionHelperExtended(parent);
		this.changesHistory = new ChangeDTO();
		this.changeMonManager = new ChangeMonitorManager(this);

		initMainTabList();
		tabEditorManager.attach(this);
	}

/////////////////////////////////// CONSTRUCTOR ///////////////////////////////////

	/** With many files the tab in front was out of the strip at the start: it is selected before the strip has a size */
	public static void scrollToSelectedTab(JTabbedPane tabs) {
		int index = tabs.getSelectedIndex();
		java.awt.Rectangle tab = index < 0 ? null : tabs.getBoundsAt(index);
		for (Component child : tabs.getComponents()) {
			if (tab != null && child instanceof javax.swing.JViewport && ((javax.swing.JViewport) child).getView() instanceof JComponent) {
				javax.swing.JViewport strip = (javax.swing.JViewport) child;
				tab.translate(strip.getViewPosition().x - strip.getX(), strip.getViewPosition().y - strip.getY());
				((JComponent) strip.getView()).scrollRectToVisible(tab);
				return;
			}
		}
	}

	private void initMainTabList() {
		// DRAG 'N DROP IMPLEMENTATION FOR TABS

		mainTabList = new JTabbedPane() {
			private static final long serialVersionUID = 1L;

			@Override
			public void paint(Graphics g) {
				super.paint(g);
				paintDropIndicator(g);
			}

			/** A change of look and feel rebuilds every component: the style of the tabs stays, in all the panels */
			@Override
			public void updateUI() {
				if (getUI() instanceof CustomTabbedPaneUI_v1) {
					setUI(new CustomTabbedPaneUI_v1(null, null, null, this, TabUtils.TAB_BUTTON_CLOSE_ORDER));
				} else {
					super.updateUI();
				}
			}

			/** A new look (at the start, or changing theme) puts the strip back to its start */
			@Override
			public void setUI(javax.swing.plaf.TabbedPaneUI ui) {
				super.setUI(ui);
				SwingUtilities.invokeLater(() -> scrollToSelectedTab(this));
			}
		};
		// a narrower strip (smaller window, a side panel opened) left the tab in front outside
		mainTabList.addComponentListener(new java.awt.event.ComponentAdapter() {
			@Override
			public void componentResized(java.awt.event.ComponentEvent e) {
				SwingUtilities.invokeLater(() -> scrollToSelectedTab(mainTabList));
			}
		});
		fileDrop = new FileDrop(mainTabList, (files)->{SwingUtilities.invokeLater(()->{this.loadFiles(files);});});
		pinnedStrip = new PinnedTabStrip(this);
		tabsHolder = new JPanel(new BorderLayout());
		tabsHolder.setOpaque(false);
		tabsHolder.add(pinnedStrip, BorderLayout.NORTH);
		tabsHolder.add(mainTabList, BorderLayout.CENTER);

		mainTabList.addMouseWheelListener(new TabbedPaneMouseWheelListener());
		mainTabList.setBorder(new EmptyBorder(0,0,0,0));
		mainTabList.setBackground(new Color(30, 30, 30));

		// TAB CHANGE LISTENER - FIRED WHEN CHANGING TAB //
		mainTabList.addChangeListener(new ChangeListener() {

			@Override
			public void stateChanged(ChangeEvent e) {

				if (tabEditorManager.isEnabledRefresh() && !alreadyrefreshing && lastIndexTabbedPane != mainTabList.getSelectedIndex()) {

					alreadyrefreshing = true;
					logger.debug("\n\n ## Triggered mainTabList action listener! Current obj:\n" + loadedTabObj);

					tabRefreshAfterUpdate();
					lastIndexTabbedPane = mainTabList.getSelectedIndex();

					if (!historyActionChanging.get()) {
						SwingUtilities.invokeLater(()->{

							if (loadedTabObj != null && loadedTabObj.currentScrollPane != null && loadedTabObj.textArea != null) {
								addToHistory(loadedTabObj);
								RXTextUtilities.centerLineFullInScrollPane(loadedTabObj.textArea);
							}
						});
					}

					// folding re-parse and file change check are heavy: they run once the user stops switching (see scheduleAfterTabRefresh)
					alreadyrefreshing = false;

					try {
						scrollToSelectedTab(mainTabList);
					} catch (Exception e1) {
					}

					SwingUtilities.invokeLater(() -> {
						GuiUtils.giveFocusToComponent(loadedTabObj.textArea);
					});
				}
			}
		});

		// a tab restored at start loads its content when it is shown for the first time (added last: Swing notifies it first,
		// so the refresh above already finds the content)
		mainTabList.addChangeListener(e -> {
			if (!lazyLoadDeferred) {
				loadLazyContent(mainTabList.getSelectedIndex());
			}
		});

		// coming back to the window: a viewer tab whose file changed meanwhile (by another program, or a tool) shows the new content
		mainTabList.addHierarchyListener(e -> {
			java.awt.Window window = SwingUtilities.getWindowAncestor(mainTabList);
			if (window != null && window != watchedWindow) {
				if (watchedWindow != null) {
					watchedWindow.removeWindowFocusListener(windowFocusRefresh);
				}
				watchedWindow = window;
				window.addWindowFocusListener(windowFocusRefresh);
			}
		});

		mainTabList.addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				if(e.getClickCount() == 2) {
					SwingUtilities.invokeLater(()->{
						addTab(null);
					});
				}
			};
		});
	}

	/** What goes in the window: the tabs with the row of the pinned ones above them */
	public JComponent getTabsComponent() {
		return tabsHolder;
	}

	// TABBED PAIN - RELATED FUNCTIONS

	public TabTextEditorObject getTabObjByIndex(Integer index) {
		TabTextEditorObject indexTabObj =
				(index == null || index < 0 || index >= loadedList.getSize())
			? this.loadedTabObj
			: loadedList.getList().get(index);

		return indexTabObj;
	}

	public boolean forceIconToTab(String iconPath, Integer index) {
		try {
			tabIconLabel(index).setIcon(new ImageIcon(iconPath));
			return true;
		} catch (Exception e) {
			logger.error("Cannot force icon to tab: " + iconPath, e);
			return false;
		}
	}

	public boolean setIconToTab(String iconPath, Integer index) {
		try {
			JLabel tabHeadIcon = tabIconLabel(index);
			TabTextEditorObject tab = getTabObjByIndex(index);
			boolean unsavedMark = tab.unsaved || iconPath.equals(IconsPathConfigurator.ICON_DOC_UNSAVED);

			// a viewer tab shows the icon of its viewer (the unsaved mark stays)
			Icon viewerIcon = tab.viewerId != null && !unsavedMark ? ViewerIcons.forViewer(tab.viewerId) : null;
			if (viewerIcon != null) {
				tabHeadIcon.setIcon(viewerIcon);
			} else if (tab.loadedFile == null || unsavedMark) {
				tabHeadIcon.setIcon(new ImageIcon(iconPath));
			} else {
				tabHeadIcon.setIcon(new MyFileView().getIcon(tab.loadedFile));
			}
			return true;
		} catch (Exception e) {
			return false;
		}
	}

	/** Use this to change from external icon to an index (the tab of a viewer keeps the icon of its viewer) */
	public boolean forceIconToTab(ImageIcon icon, int index) {
		if (index < 0 || index >= mainTabList.getTabCount()) {
			return false;
		}
		try {
			TabTextEditorObject tab = getTabObjByIndex(index);
			if (tab == null || tab.viewerId == null || ViewerIcons.forViewer(tab.viewerId) == null) {
				tabIconLabel(index).setIcon(icon);
			}
			return true;
		} catch (Exception e) {
			return false;
		}
	}

	private JLabel tabIconLabel(int index) {
		return (JLabel) getPanelFromTabHeader(index).getComponent(TabUtils.TAB_ICON_ORDER);
	}

	private JLabel tabTitleLabel(int index) {
		return (JLabel) getPanelFromTabHeader(index).getComponent(TabUtils.TAB_TITLE_ORDER);
	}

	@Override
	public void loadFiles(final File[] files) {
		SwingUtilities.invokeLater(()->{
			// for each dragged file on tabPane load it in a new tab
			if (!alreadyLoading) {

				for (File draggedCurrent : files) {
					loadFile(draggedCurrent);
				}
			}
		});
	}

	public boolean validateFileToOpen(File fileToOpen) {
		return validateFileToOpen(fileToOpen, false);
	}

	public boolean validateFileToOpen(File fileToOpen, boolean skipFileExtensionCheck) {

		if (fileToOpen != null && fileToOpen.exists()) {
			// the size first: counting the lines of a huge file would read all of it before asking
			boolean exceedsLength = fileToOpen.length() / 1024 > GeneralConfig.MAX_FILE_SIZE_TXT_EDITOR_KB;
			boolean exceedsLines = !exceedsLength && FileWorker.checkIfHasMoreThanNLines(fileToOpen, GeneralConfig.MAX_TEXT_EDITOR_SAFE_LINES);
			if (exceedsLines || exceedsLength) {
				String msg = exceedsLines
						? I18n.fmt("editor.big_file_lines", GeneralConfig.MAX_TEXT_EDITOR_SAFE_LINES)
						: I18n.fmt("editor.big_file_size", ConversionUtils.coolFileSize((long) GeneralConfig.MAX_FILE_SIZE_TXT_EDITOR_KB * 1024));
				msg += "\n" + I18n.t("editor.big_file_logsearch");
				String[] choices = { I18n.t("editor.open_with_logsearch"), I18n.t("editor.load_anyway"), I18n.t("common.cancel") };
				int choice = JOptionPane.showOptionDialog(parent, msg, I18n.t("app.big_file"), JOptionPane.YES_NO_CANCEL_OPTION,
						JOptionPane.WARNING_MESSAGE, null, choices, choices[0]);
				if (choice == 0) {
					if (!openViewerById(LogSearchFrame.Implementor.ID, fileToOpen)) {
						LogSearchFrame.open(parent, fileToOpen);
					}
					return false;
				}
				boolean userAcceptance = choice == 1;
				if (userAcceptance) {
					userAcceptance = skipFileExtensionCheck || standardSupportedFileLoad(fileToOpen, false);
				}

				return userAcceptance;

			} else if(isImageFileSupported(fileToOpen) && !TabImplementors.TEXT_ID.equals(TabImplementors.effectiveIdFor(TabImplementors.extensionOf(fileToOpen)))) {
				ImageViewerFrame.loadIntoLastExistingInstance(fileToOpen);
				return false;

			} else {
				return skipFileExtensionCheck || standardSupportedFileLoad(fileToOpen, false);
			}
		} else {
			logger.debug("User tried to load a file but it was invalid: " + fileToOpen);
			return false;
		}
	}

	private boolean standardSupportedFileLoad(File fileToOpen, boolean checkOnly) {
		if (!SupportedFileTextEditor.isSupported(fileToOpen)) {
			boolean userAcceptance = dialogHelper.yesOrNo(I18n.fmt("editor.this_type_of_file_is_not", fileToOpen.getName()));
			if (!checkOnly && userAcceptance) {
				tabEditorManager.forceUnrecognizedFileType();
			}
			return userAcceptance;
		}

		return true;
	}

	/** Tab of the file, or the current tab if the file is not open */
	public TabTextEditorObject getTabObjByFile(File match) {
		TabTextEditorObject tab = getAlreadyLoaded(match);
		return tab != null ? tab : loadedTabObj;
	}

	public boolean isImageFileSupported(File toCheck) {
		if (toCheck != null) {
			for (String suffixImg : ImageIO.getWriterFileSuffixes()) {
				if (toCheck.getName().toLowerCase().endsWith("." + suffixImg.toLowerCase())) {
					return true;
				}
			}
		}
		return false;
	}

	public void loadFile(final File fileToLoad) {
		loadFile(fileToLoad, true);
	}

	/**
	 * @param allowViewers false: the file always opens as text in the file editor, ignoring the viewer associations ("Open with" > File editor)
	 */
	public void loadFile(final File fileToLoad, boolean allowViewers) {

		if(goToTabByFile(fileToLoad)) {
			return;
		}
		// open in the other panel: two tabs on one file would overwrite each other
		for (CustomTabbedEditor other : allEditors()) {
			if (other != this && other.getAlreadyLoaded(fileToLoad) != null) {
				tabEditorManager.activateEditor(other);
				other.goToTabByFile(fileToLoad);
				return;
			}
		}

		// encrypted file: opened decrypted in memory (or not at all: the encrypted bytes are never shown as text)
		if(openEncryptedFile(fileToLoad)) {
			return;
		}

		// integrated viewers (image studio, LogSearch, HTML...) open in their own tab, as chosen in the preferences
		TabImplementor viewerImplementor = allowViewers && fileToLoad != null && fileToLoad.isFile() ? TabImplementors.resolve(fileToLoad) : null;
		if(viewerImplementor != null && openInViewerTab(fileToLoad, viewerImplementor)) {
			return;
		}

		if(!validateFileToOpen(fileToLoad)) {
			return;
		}

		logger.debug("Started file loading into new tab: " + fileToLoad);
		loadedTabObj.textArea.setCursor(GuiUtilsExtended.CURSOR_WAIT);
		SwingUtilities.invokeLater(() -> openInNewTab(fileToLoad));
	}

	/** Adds the tab of a validated file (a file already open, e.g. dropped twice, is only selected) */
	private void openInNewTab(File file) {
		newFileStringTarget = tabEditorManager.getNewFileStringTarget();
		try {
			TabTextEditorObject open = getAlreadyLoaded(file);
			if (open != null) {
				mainTabList.setSelectedComponent(open.currentScrollPane);
				return;
			}
			if (!file.exists()) {
				return;
			}
			alreadyLoading = true;
			TabTextEditorObject tab;
			boolean explained = !isEncryptedFile(file); // addTab said that the file cannot be read
			try {
				tab = addTab(file);
			} catch (Throwable e) {
				logger.error("Cannot add the tab of " + file, e);
				tab = null;
				explained = false;
			}
			if (tab == null) {
				// never bind the file to the tab in front: a save would write its text over the file
				if (!explained) {
					dialogHelper.error(I18n.fmt("msg.error_loading_into_tab", file.getAbsolutePath()), (String) null);
				}
				return;
			}
			currentConfiguration.getTextEditorOpt().addFileToTopLimitedList(file, currentConfiguration.getTextEditorOpt().lastOpenedFiles, "lastOpenedFiles");
			tab.loadedFile = file;
			newFileStringTarget.setText(file.getName());
			newFileStringTarget.setToolTipText(canonicalPath(file));
			tabEditorManager.doAfterFileLoad();
			tab.unsaved = false;
			updateSavedLabelNTab(null);
			currentConfiguration.getFileOpt().setLastSrcFolderPath(file.getParentFile().getAbsolutePath());
			logger.debug(file.getAbsolutePath() + " -> Loaded!");
		} finally {
			alreadyLoading = false;
			loadedTabObj.textArea.setCursor(GuiUtilsExtended.CURSOR_TEXT);
		}
	}

	private static String canonicalPath(File file) {
		try {
			return file.getCanonicalPath();
		} catch (IOException e) {
			return file.getAbsolutePath();
		}
	}

	/** True if the file is encrypted and has been handled here (opened decrypted, cancelled or refused) */
	private boolean openEncryptedFile(File file) {
		if (!isEncryptedFile(file)) {
			return false;
		}
		EncryptedFileSupport.Opened opened = tabEditorManager.getEncryptedFileSupport().open(file);
		if (opened == null) {
			return true; // cancelled or not editable as text: nothing is opened
		}
		addTab(null);
		final TabTextEditorObject tab = loadedTabObj;
		alreadyLoading = true;
		try {
			// only \n in the document, as for a plain file (see readFileIntoTab): the EOL of the text is applied again on save
			tab.textArea.setText(opened.text.replace("\r\n", "\n").replace('\r', '\n'));
			tab.eol = EolDetector.detect(opened.text);
			tab.textArea.discardAllEdits();
			tab.textArea.setCaretPosition(0);
			tab.loadedFile = file;
			tab.encrypted = opened.binding;
			tab.unsaved = false;
		} finally {
			alreadyLoading = false;
		}
		currentConfiguration.getTextEditorOpt().addFileToTopLimitedList(file, currentConfiguration.getTextEditorOpt().lastOpenedFiles, "lastOpenedFiles");
		tabEditorManager.doAfterFileLoad();
		updateSavedLabelNTab(null);
		return true;
	}

	/** The encrypted bytes are never loaded as text (a save would write them back mangled): such a file opens only decrypted */
	public boolean isEncryptedFile(File file) {
		EncryptedFileSupport support = tabEditorManager.getEncryptedFileSupport();
		return support != null && file != null && file.isFile() && support.isEncrypted(file);
	}

	/**
	 * Encoding a file is read with: the one it seems to have when the option is on (byte order mark, valid UTF-8, else the legacy one;
	 * the fixed encoding when the file does not say), the fixed one of the preferences otherwise.
	 */
	public String encodingFor(File file) {
		String fixed = fixedEncoding();
		return isEncodingAutoDetected() ? EncodingDetector.detect(file, fixed) : fixed;
	}

	/** The encoding of the preferences */
	String fixedEncoding() {
		String fixed = currentConfiguration.getGenOpt().getCharset();
		return fixed == null || fixed.trim().isEmpty() ? System.getProperty("file.encoding") : fixed;
	}

	boolean isEncodingAutoDetected() {
		return currentConfiguration.getTextEditorOpt().autoDetectEncoding;
	}

	@Override
	public void fillEncodingMenu(JComponent menu, TabTextEditorObject tab) {
		EncodingActions.fill(this, menu, tab);
	}

	/** Line ending the tab is saved with: the one of its file when the option keeps it, else the default one */
	public EOL eolFor(TabTextEditorObject tab) {
		return currentConfiguration.getTextEditorOpt().keepOriginalEol && tab.eol != null ? tab.eol : EOL.defaultEol;
	}

	/** Told by {@link #canBeRead} of the file about to be shown, not to read it twice */
	private boolean mixedLineEnds;

	/** A file locked by another program (also in part) or on a lost network drive: a tab with less text would replace its content at the first save */
	private boolean canBeRead(File file) {
		try {
			mixedLineEnds = FileLook.hasMixedLineEnds(file); // reads it all
			return true;
		} catch (IOException e) {
			logger.error("Cannot read " + file, e);
			dialogHelper.error(I18n.fmt("editor.cannot_read_file", file.getName()), I18n.t("editor.cannot_read_file_title"));
			return false;
		}
	}

	/** Reads the file into the text area of the tab; the tab remembers the encoding, to save the file with the same one */
	private void readFileIntoTab(TabTextEditorObject tab, File file, boolean goToStart) {
		boolean mixed = mixedLineEnds;
		mixedLineEnds = false;
		if (file == null) {
			return; // a new empty tab: nothing to read, the default encoding is used when it is saved
		}
		tab.diskStamp = DiskStamp.of(file); // before reading: a change made meanwhile is still seen
		// only for a text already known as UTF-8: a file of another encoding can really end with such a byte
		boolean growing = tab.getTailMode().get() && "UTF-8".equalsIgnoreCase(tab.encoding);
		String encoding = tab.forcedEncoding != null ? tab.forcedEncoding
				: growing && isEncodingAutoDetected() ? EncodingDetector.detect(file, fixedEncoding(), true) : encodingFor(file);
		tab.encoding = encoding;
		tab.encodingConverted = false;
		tab.eol = EolDetector.detect(file, encoding);
		logger.info("Reading " + file.getName() + " as " + encoding);
		// only \n in the document (a \r left there splits the line when the user types at its end): the EOL of the file is applied on save
		FileWorker.appendFileTxtArea(file, tab.textArea, goToStart, EOL.LF, encoding);
		tab.unreadableBytes = false;
		tab.mixedLineEnds = mixed;
		try {
			if (FileLook.hasReplacementSigns(tab.textArea.getDocument()) && !FileLook.isValidIn(file, encoding)) {
				// only the beginning of a big file is looked at to guess its encoding: here the whole file tells
				String whole = tab.forcedEncoding != null || !isEncodingAutoDetected() ? encoding
						: EncodingDetector.detect(Files.readAllBytes(file.toPath()), (int) file.length(), fixedEncoding(), !growing);
				if (!whole.equals(encoding)) {
					tab.encoding = whole;
					tab.textArea.setText("");
					FileWorker.appendFileTxtArea(file, tab.textArea, goToStart, EOL.LF, whole);
				}
				tab.unreadableBytes = whole.equals(encoding) || !FileLook.isValidIn(file, whole);
			}
			if (mixed && !tab.getTailMode().get()) { // a followed file is read again and again
				EditorHint.show(tab.textArea, I18n.fmt("editor.mixed_eol", eolFor(tab).name()), 6000);
			}
		} catch (IOException | RuntimeException e) {
			logger.warn("Cannot check the encoding of " + file, e);
		}
		if (tab.diffGutter != null) {
			tab.diffGutter.refresh(); // the text is the file again: no faded marks, a new comparison
		}
	}

	/**
	 * Writes the text of the tab over its file: encrypted again for an encrypted tab, plain otherwise.
	 * Returns false (tab left unsaved, file untouched) on failure.
	 */
	public boolean writeTabToFile(TabTextEditorObject tab, String text, File target) {
		try {
			// a tab in the background, or with the check of the files turned off: nobody told that the file is another one now
			if (target.equals(tab.loadedFile) && tab.diskStamp != null && target.isFile() && !tab.diskStamp.matches(target)
					&& !dialogHelper.yesOrNo(I18n.fmt("editor.save_over_changed", target.getName()), I18n.t("msg.file_changed_externally"))) {
				return false; // cancelled by user
			}
			if (tab.encrypted != null) {
				tab.encrypted.write(text, target);
				tab.diskStamp = DiskStamp.of(target);
				return true;
			}
			if (tab.unreadableBytes && !tab.encodingConverted && target.equals(tab.loadedFile)) {
				if (!dialogHelper.yesOrNo(I18n.fmt("editor.save_unreadable", target.getName(), tab.encoding), I18n.t("editor.encoding_menu"))) {
					return false; // cancelled by user
				}
				tab.unreadableBytes = false; // asked once
			}
			if (!EncodingActions.confirmEncoding(this, tab, text)) {
				return false; // cancelled by user
			}
			boolean written = FileWorker.writeStringToFileEncoded(text, target, true, tab.encoding);
			if (written) {
				gui.commons.treeutils.WrittenFiles.written(target);
				if (tab.loadedFile == null || target.equals(tab.loadedFile)) {
					tab.diskStamp = DiskStamp.of(target);
				}
			}
			if (written && target.equals(tab.loadedFile) && (tab.encodingConverted || tab.forcedEncoding != null)) {
				tab.forcedEncoding = tab.encoding; // chosen by hand: a reload of the file keeps it
			}
			if (written) {
				// a new file keeps what it was created with, even if the defaults change later
				if (tab.encoding == null) {
					tab.encoding = System.getProperty("file.encoding");
				}
				if (tab.eol == null) {
					tab.eol = EolDetector.detect(text);
				}
				if (tab.diffGutter != null && target.equals(tab.loadedFile)) {
					tab.diffGutter.saved(); // the marks of the changes just saved stay, faded
				}
			}
			return written;
		} catch (Exception e) {
			logger.error("Cannot save " + target + (tab.encrypted != null ? " (encrypted)" : ""), e);
			dialogHelper.error(I18n.t("common.error_saving_the_selected_file") + "\n" + target, I18n.t("common.error_saving_the_selected_file"));
			return false;
		}
	}

	/** The text, and how it would be written, are the ones of the file: nothing to save */
	public boolean isSameAsItsFile(TabTextEditorObject tab) throws IOException {
		if (tab.encrypted != null || tab.encodingConverted || tab.loadedFile == null || !tab.loadedFile.isFile()
				|| tab.loadedFile.length() > 4L * tab.textArea.getDocument().getLength() + 4L) { // longer than that in any encoding and with any line end
			return false;
		}
		String encoding = tab.encoding != null ? tab.encoding : System.getProperty("file.encoding");
		String saved = new String(Files.readAllBytes(tab.loadedFile.toPath()), encoding);
		return StringWorker.normalizeStringToLF(saved).equals(StringWorker.normalizeStringToLF(tab.textArea.getText()))
				&& (tab.eol == null || EolDetector.detect(saved) == null || tab.eol == EolDetector.detect(saved));
	}

	/** After "Save as": the tab is the new file from now on, and the old one stays as it was on the disk */
	public void followSavedFile(TabTextEditorObject tab, File file) {
		tab.loadedFile = file;
		tab.unsaved = false;
		tab.deleteTempFile(); // it is in a file now: after a crash it would come back also as a draft
		if (tab.encrypted == null) {
			tab.diskStamp = DiskStamp.of(file);
			if (tab.encodingConverted || tab.forcedEncoding != null) {
				tab.forcedEncoding = tab.encoding; // chosen by hand: a reload of the file keeps it
			}
		}
		if (tab.diffGutter != null) {
			tab.diffGutter.refresh();
		}
		if (tab == loadedTabObj) {
			changeMonManager.updateCurrMonitor(file);
		}
		currentConfiguration.getTextEditorOpt().addFileToTopLimitedList(file, currentConfiguration.getTextEditorOpt().lastOpenedFiles, "lastOpenedFiles");
		if (tab.pinned) {
			persistPinnedTabs();
		}
		updateSavedLabelNTab(indexOfTab(tab));
	}

	/** True when another tab, of any panel, shows that file: two tabs on one file would overwrite each other */
	public boolean isOpenInAnotherTab(TabTextEditorObject tab, File file) {
		for (CustomTabbedEditor editor : allEditors()) {
			for (TabTextEditorObject other : editor.loadedList.getList()) {
				if (other != null && other != tab && other.loadedFile != null && FileVarious.checkIfSameFile(other.loadedFile, file)) {
					return true;
				}
			}
		}
		return false;
	}

	public void applyStyleToTabs() {
		if (mainTabList != null) {
			try {
				mainTabList.setUI(new CustomTabbedPaneUI_v1(null, null, null, mainTabList, TabUtils.TAB_BUTTON_CLOSE_ORDER));
			} catch (Exception e) {
				e.printStackTrace();
			}
		}
		tabEditorManager.doAfterApplyingStyleToTabs();
	}

	// ADD / REMOVE TAB
	public DocumentListener getChangeListener() {
		return new DocumentListener() {
			@Override
			public void removeUpdate(DocumentEvent e) {
				fileChangedTabPanelUpdate(true);
			}

			@Override
			public void insertUpdate(DocumentEvent e) {
				fileChangedTabPanelUpdate(true);
			}

			/** Only the colors (another language): the text is the same, there is nothing to save */
			@Override
			public void changedUpdate(DocumentEvent e) {
				fileChangedTabPanelUpdate(false);
			}
		};
	}

	private void fileChangedTabPanelUpdate(boolean textChanged) {

		int indexChange = mainTabList.getSelectedIndex();
		try {
			if (!tabJustSwitched && indexChange >= 0 && tabEditorManager.getAdditionalConditionBeforeUpdateOnDocumentEvent() && !alreadyLoading) {
				if (textChanged && !loadedTabObj.unsaved) {
					loadedTabObj.unsaved = true;
					updateSavedLabelNTab(null);
				}

				tabEditorManager.resyncAddedPanelLight();
			}
		} catch (Exception e) {
			logger.error("Error during label update!", e);
		}

	}

	/**
	 * Workaround to reapply code folding when text changes newlines or similar
	 * Was causing code folding to have buggy load
	 * @param textArea
	 */
	public void revalidateFoldingPainted(RSyntaxTextArea textArea) {

		textArea.setCodeFoldingEnabled(false);
		textArea.setCodeFoldingEnabled(currentConfiguration.getTextEditorOpt().isCodeFoldingEnabled());
	}

	public FocusListener getFocusListener() {
		return new FocusAdapter() {
			@Override
			public void focusLost(FocusEvent e) {
				restoreTextCursorLater();
			}

			@Override
			public void focusGained(FocusEvent e) {
				if (!alreadyrefreshing) {
					changeMonManager.checkChanges();
				}
				restoreTextCursorLater();
			}
		};
	}

	private void restoreTextCursorLater() {
		SwingUtilities.invokeLater(() -> {
			if (loadedTabObj != null && loadedTabObj.textArea != null) {
				loadedTabObj.textArea.setCursor(GuiUtilsExtended.CURSOR_TEXT);
			}
		});
	}

	/** Opens the file with the integrated viewer of the given id; false if it is not available or fails */
	public boolean openViewerById(String implementorId, File file) {
		TabImplementor implementor = TabImplementors.byId(implementorId);
		return implementor != null && file != null && openInViewerTab(file, implementor);
	}

	/** Opens the file in a new tab hosting the viewer instead of the text area */
	public boolean openInViewerTab(File file, TabImplementor implementor) {
		for (TabTextEditorObject tab : loadedList.getList()) {
			// "Open with" chosen again: the tab that is already there, not a second equal one
			if (implementor.getId().equals(tab.viewerId) && tab.loadedFile != null && FileVarious.checkIfSameFile(tab.loadedFile, file)) {
				mainTabList.setSelectedComponent(tab.currentScrollPane);
				return true;
			}
		}
		try {
			addViewerTab(file, implementor);
			currentConfiguration.getTextEditorOpt().addFileToTopLimitedList(file, currentConfiguration.getTextEditorOpt().lastOpenedFiles, "lastOpenedFiles");
			return true;
		} catch (Throwable e) {
			logger.error("Cannot open " + file + " with " + implementor.getDisplayName(), e);
			new JOptionHelperExtended(parent).error(I18n.fmt("msg.cannot_open_file_with", implementor.getDisplayName(), e.getMessage()), (String) null);
			return false;
		}
	}

	/**
	 * Adds a tab whose content is a viewer. The tab object is a normal TabTextEditorObject (so the whole editor keeps
	 * its structure) with an empty text area that is never written to the file, and the viewer shown in its place.
	 */
	public TabTextEditorObject addViewerTab(File file, TabImplementor implementor) throws Exception {
		try {
			isAddingTab = true;
			backupCurrentBeforeSwitch();

			final TabContent content = implementor.open(file);
			String name = content.getTitle();
			int newIndex = mainTabList.getTabCount();

			final TabTextEditorObject newTabNode = newTabObject(file);
			bindViewer(newTabNode, content, implementor);

			mainTabList.addTab(name, newTabNode.currentScrollPane);
			loadedList.add(newTabNode);
			loadedTabObj = newTabNode;
			mainTabList.setTabComponentAt(newIndex, getCustomClosableTab(name, newIndex));
			mainTabList.setSelectedIndex(newIndex);
			newTabNode.unsaved = false;
			addToHistory(loadedTabObj);
			updateSavedLabelNTab(newIndex);
			content.onSelected();
			return newTabNode;
		} finally {
			isAddingTab = false;
		}
	}

	/** Puts the viewer in the tab and connects it to the editor (title changes, close request) */
	private java.awt.Window watchedWindow;
	private final java.awt.event.WindowAdapter windowFocusRefresh = new java.awt.event.WindowAdapter() {
		@Override
		public void windowGainedFocus(java.awt.event.WindowEvent e) {
			SwingUtilities.invokeLater(CustomTabbedEditor.this::refreshViewerIfFileChanged);
		}
	};

	private static void stampViewerFile(TabTextEditorObject tab) {
		File file = tab.viewer == null ? null : tab.viewer.getFile();
		tab.viewerFileSize = file != null && file.isFile() ? file.length() : -1;
		tab.viewerFileTime = file != null && file.isFile() ? file.lastModified() : -1;
	}

	/**
	 * The viewer in front shows again its file when the file on disk is different from the one it loaded (size or date): only a viewer
	 * with nothing unsaved, so nothing the user did is lost. A text tab has its own change monitor and is not touched here.
	 */
	public void refreshViewerIfFileChanged() {
		TabTextEditorObject tab = loadedTabObj;
		if (tab == null || !tab.isEmbeddedViewer() || tab.viewerFileSize < 0 || tab.viewer.isModified() || alreadyLoading) {
			return;
		}
		File file = tab.viewer.getFile();
		if (file == null || !file.isFile() || (file.length() == tab.viewerFileSize && file.lastModified() == tab.viewerFileTime)) {
			return;
		}
		logger.info("File of the viewer changed on disk, reloading it: " + file);
		reloadCurrentTabFromDisk();
	}

	private void bindViewer(final TabTextEditorObject tab, TabContent content, TabImplementor implementor) {
		tab.embedViewer(content);
		stampViewerFile(tab);
		tab.viewerId = implementor.getId();
		tab.textArea.setEditable(false);
		content.setChangeListener(() -> SwingUtilities.invokeLater(() -> {
			if (tab.viewer != null && !tab.viewer.isModified()) {
				stampViewerFile(tab); // just saved by the viewer itself: its own write is not an external change
			}
			followViewerFile(tab);
			updateSavedLabelNTab(indexOfTab(tab));
		}));
		content.setCloseHandler(() -> SwingUtilities.invokeLater(() -> removeTab(indexOfTab(tab))));
	}

	/**
	 * Adds a tab for a file of the previous session WITHOUT reading it: the tab (header, icon, name) is there at once, its
	 * content (the text, or the viewer) is loaded when the tab is first shown. It is not selected. Null for a file that
	 * cannot be added (encrypted: it opens only decrypted).
	 * @param viewer the viewer the tab had (shown at the first display), or null for a text tab
	 */
	public TabTextEditorObject addLazyTab(final File file, final TabImplementor viewer) {
		if (file == null || isEncryptedFile(file)) {
			return null;
		}
		try {
			isAddingTab = true;
			int newIndex = mainTabList.getTabCount();
			final TabTextEditorObject tab = newTabObject(file);
			if (viewer != null) {
				tab.viewerId = viewer.getId(); // saved at exit even if the tab is never shown
				tab.textArea.setEditable(false);
			}
			tab.unsaved = false;
			tab.lazyLoader = () -> loadLazyTab(tab, file, viewer);

			mainTabList.addTab(file.getName(), tab.currentScrollPane);
			loadedList.add(tab);
			mainTabList.setTabComponentAt(newIndex, getCustomClosableTab(file.getName(), newIndex));
			setIconToTab(IconsPathConfigurator.ICON_DOC_SAVED, newIndex);
			return tab;
		} catch (Exception e) {
			logger.error("Cannot add the tab of " + file, e);
			return null;
		} finally {
			isAddingTab = false;
		}
	}

	/** Loads the content of a tab added with {@link #addLazyTab}, if still pending (the tab becomes a normal one) */
	public void loadLazyContent(int index) {
		TabTextEditorObject tab = (index >= 0 && index < loadedList.getSize()) ? loadedList.getList().get(index) : null;
		if (tab == null || tab.lazyLoader == null) {
			return;
		}
		Runnable loader = tab.lazyLoader;
		tab.lazyLoader = null;
		TabTextEditorObject previous = loadedTabObj;
		boolean wasLoading = alreadyLoading;
		loadedTabObj = tab; // the change monitor and the text listeners work on the current tab
		alreadyLoading = true;
		try {
			loader.run();
		} catch (Throwable e) {
			logger.error("Cannot load the content of " + tab.loadedFile, e);
		} finally {
			alreadyLoading = wasLoading;
			loadedTabObj = previous;
		}
	}

	private void loadLazyTab(final TabTextEditorObject tab, File file, TabImplementor viewer) {
		// an image tab added without a viewer goes to the one chosen for images, in the tab: as text it would open the image window
		if (viewer == null && isImageFileSupported(file) && file.isFile()) {
			viewer = TabImplementors.resolve(file);
		}
		if (viewer != null) {
			try {
				bindViewer(tab, viewer.open(file), viewer);
				SwingUtilities.invokeLater(() -> {
					if (tab.viewer != null) {
						int index = indexOfTab(tab);
						updateSavedLabelNTab(index);
						setIconToTab(IconsPathConfigurator.ICON_DOC_SAVED, index);
						tab.viewer.onSelected();
						if (tab == loadedTabObj) {
							tabEditorManager.onTabSelected(tab); // the toolbar was set when the viewer was not there yet
						}
					}
				});
				return;
			} catch (Throwable e) {
				logger.warn("Cannot restore the viewer tab of " + file + ", it opens as text", e);
				tab.viewerId = null;
				tab.textArea.setEditable(true);
			}
		}
		if (!file.exists()) {
			logger.warn("File of the restored tab is gone: " + file);
			return;
		}
		// the same check of the immediate load: too big a file asks what to do, and its tab goes away if it is not loaded here
		if (!validateFileToOpen(file, true) || !canBeRead(file)) {
			SwingUtilities.invokeLater(() -> removeTab(indexOfTab(tab)));
			return;
		}
		readFileIntoTab(tab, file, true);
		tab.textArea.discardAllEdits();
		tab.unsaved = false;
		changeMonManager.updateCurrMonitor(file);
		tab.textArea.setFont(currentConfiguration.getTextEditorOpt().font);
		try {
			String savedCaret = currentConfiguration.getTextEditorOpt().getOpenedFileListCaretPosition().get(file.getAbsolutePath());
			if (savedCaret != null && !savedCaret.isEmpty()) {
				tab.textArea.setCaretPosition(Math.min(Integer.parseInt(savedCaret), tab.textArea.getDocument().getLength()));
			}
		} catch (Exception e) {
			logger.debug("No saved caret position for " + file);
		}
	}

	/** A tab object with the listeners every tab needs, not yet in the tabbed pane */
	private TabTextEditorObject newTabObject(File file) {
		TabTextEditorObject tab = new TabTextEditorObject(this, file, "", getChangeListener(), currentConfiguration,
				changeMonManager, tabEditorManager.getShortcutManager());
		// before the text: after it each one of these makes the area measure all its lines again
		tab.textArea.setFont(currentConfiguration.getTextEditorOpt().font);
		tab.updateTextAreaPreferences(currentConfiguration);
		installTextAreaListeners(tab);
		tab.textArea.addMouseWheelListener(tabEditorManager.getMouseWheelTabbedAreaListener());
		return tab;
	}

	/** Focus, mouse and notification listeners that every text tab needs (the text area of a viewer tab gets them too: it can become a text tab) */
	private void installTextAreaListeners(final TabTextEditorObject newTabNode) {
		newTabNode.textArea.addFocusListener(getFocusListener());
		newTabNode.textArea.addMouseMotionListener(new MouseMotionAdapter() {
			@Override
			public void mouseMoved(MouseEvent e) {
				if (!tabEditorManager.getShortcutManager().isAltDown()) {
					newTabNode.textArea.setCursor(GuiUtils.CURSOR_TEXT);
				}
			}
		});
		newTabNode.textArea.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseReleased(MouseEvent e) {
				SwingUtilities.invokeLater(() -> tabEditorManager.doAdditionalStuffOnDocMouseReleased(newTabNode.textArea));
			}

			@Override
			public void mousePressed(MouseEvent e) {
				SwingUtilities.invokeLater(() -> {
					changeMonManager.checkChanges();
					tabEditorManager.doAdditionalStuffOnDocMousePressed(newTabNode.textArea);
				});
			}
		});
	}

	public TabTextEditorObject addTab(File file) {
		if (isEncryptedFile(file)) {
			logger.warn("Encrypted file not loaded as plain text: " + file);
			return null;
		}
		if (file != null && file.isFile() && !canBeRead(file)) {
			return null;
		}
		try {
			isAddingTab = true;

			backupCurrentBeforeSwitch();
			String name = (file != null) ? file.getName() : DEFAULT_NEW_FILE_NAME;
			int newIndex = mainTabList.getTabCount();

			TabTextEditorObject newTabNode = newTabObject(file);
			mainTabList.addTab(name, newTabNode.currentScrollPane);
			loadedList.add(newTabNode);
			loadedTabObj = newTabNode;

			readFileIntoTab(loadedTabObj, file, true);
			mainTabList.setTabComponentAt(newIndex, getCustomClosableTab(name, newIndex));
			mainTabList.setSelectedIndex(newIndex);
			loadedTabObj.textArea.discardAllEdits();
			loadedTabObj.unsaved = false;
			if (file != null && file.exists()) {
				changeMonManager.updateCurrMonitor(file);
			}
			addToHistory(loadedTabObj);

			applyStyleToTabs();
			loadedTabObj.textArea.setFont(currentConfiguration.getTextEditorOpt().font);

			return newTabNode;
		} catch (Exception e) {
			logger.error("Cannot add the tab of " + file, e);
			return null;
		} finally {
			if (loadedTabObj != null) {
				loadedTabObj.textArea.setCursor(GuiUtilsExtended.CURSOR_DEFAULT);
			}
			isAddingTab = false;
		}
	}

	private static final long MAX_UNDOABLE_RELOAD = 2 * 1024 * 1024;

	public void reloadCurrentTab(boolean askDialogOn) {

		// an integrated viewer has no text to reload: it keeps showing its own content
		if (loadedTabObj.isEmbeddedViewer()) {
			return;
		}
		// an encrypted tab holds the decrypted text: reading the file would show the encrypted bytes
		if (loadedTabObj.isEncrypted()) {
			dialogHelper.warn(I18n.t("editor.encrypted_no_reload"), "Reload file");
			return;
		}

		loadedTabObj.textArea.setCursor(GuiUtilsExtended.CURSOR_WAIT);

		// backup caret position and selection
		final RSyntaxTextArea reference = loadedTabObj.textArea;
		final int start = reference.getSelectionStart();
		final int end = reference.getSelectionEnd();

		if (!alreadyLoading && loadedTabObj.loadedFile != null && loadedTabObj.loadedFile.exists()) {
			// if unsaved ask to reload
			if (askDialogOn && !(dialogHelper.yesOrNo(I18n.t("editor.wanna_reload_if_document_is_different"), "Reload file"))) {
				loadedTabObj.textArea.setCursor(GuiUtilsExtended.CURSOR_TEXT);
				alreadyLoading = false;
				return;
			}

			if (!canBeRead(loadedTabObj.loadedFile)) {
				loadedTabObj.textArea.setCursor(GuiUtilsExtended.CURSOR_TEXT);
				return; // the text stays as it was
			}

			alreadyLoading = true;
			final TabTextEditorObject followed = loadedTabObj;
			followed.readingFollowed = true;
			try {
				java.util.List<Integer> bookmarks = Bookmarks.lines(loadedTabObj.textArea);
				// undo brings back the text before the reload, but each one keeps two copies in memory: not for a big file or one that is followed
				boolean undoable = !loadedTabObj.getTailMode().get() && loadedTabObj.loadedFile.length() < MAX_UNDOABLE_RELOAD;
				if (!undoable) {
					loadedTabObj.textArea.discardAllEdits();
				}
				loadedTabObj.textArea.setText("");
				if (!undoable) {
					loadedTabObj.textArea.discardAllEdits();
				}
				readFileIntoTab(loadedTabObj, new File(loadedTabObj.loadedFile.getAbsolutePath()), false);
				if (!undoable) {
					loadedTabObj.textArea.discardAllEdits();
				}
				Bookmarks.restore(loadedTabObj.textArea, bookmarks);
				loadedTabObj.unsaved = false;
				updateSavedLabelNTab(null);
			} finally {
				alreadyLoading = false;
				followed.readingFollowed = false;
			}

		} else if (loadedTabObj.loadedFile == null || !loadedTabObj.loadedFile.exists()) {
			String msg = I18n.t("msg.file_not_exists");
			dialogHelper.error(msg, msg);
		}

		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				try {
					// reset caret position and selection
					reference.setCaretPosition(0);
					reference.setCaretPosition(end);
					reference.setSelectionStart(start);
					reference.setSelectionEnd(end);
				} catch (Exception e) {
					logger.warn("Error trying to resume caret position and selection range", e);
				} finally {
					loadedTabObj.textArea.setCursor(GuiUtilsExtended.CURSOR_TEXT);
				}
			}
		});
	}

	/** Closes the tabs from the last one; stops at the first tab the user keeps (unsaved and not confirmed) */
	public void removeAllTabs(final boolean askIfUnsaved) {
		if (!askIfUnsaved) {
			for (TabTextEditorObject tab : loadedList.getList()) {
				tab.unsaved = false;
			}
		}
		for (int index = mainTabList.getTabCount() - 1; index >= 0; index--) {
			try {
				if (!removeTab(index)) {
					break;
				}
			} catch (Exception e) {
				logger.warn("Cannot close tab N°" + index, e);
			}
		}
		SwingUtilities.invokeLater(() -> updateSavedLabelNTab(0));
	}

	/**
	 * Retrieve index of target object main tab content
	 *
	 * if not found -1 will be returned
	 * @param targetTabObject
	 * @return
	 */
	public int indexOfTab(TabTextEditorObject targetTabObject) {
		try {
			return mainTabList.indexOfComponent(targetTabObject.currentScrollPane);
		} catch (Exception e) {
			File filePath = targetTabObject != null ? targetTabObject.loadedFile : null;
			logger.warn("Cannot find index of " + filePath);
			return -1;
		}
	}

	/**
	 * Removes a tab after the unsaved check of the owner. The last tab is never removed: it becomes an empty new tab.
	 * @return false if the index is wrong or the user kept the tab
	 */
	public boolean removeTab(final int index) {
		logger.info("Removing tab N° " + index);

		if (index >= mainTabList.getTabCount() || index < 0) {
			logger.warn("Cannot remove tab: index is OUT OF BOUNDS ( > tabs number, or < 0) => index=" + index + " ; TabCount=" + mainTabList.getTabCount());
			return false;
		}

		boolean removed = tabEditorManager.askBeforeRemove(index);
		if (removed) {
			isRemovingTab = true;
			try {
				if (mainTabList.getTabCount() > 1) {
					closeTabAndSelectNeighbour(index);
				} else {
					clearLastTab();
				}
			} finally {
				isRemovingTab = false;
			}
		}

		SwingUtilities.invokeLater(this::tabRefreshAfterUpdate);
		logger.info("Removal phase ended for index " + index + ". Exiting remove phase");
		return removed;
	}

	/** Disposes the tab and selects the one that takes its place (the previous one if it was the last) */
	private void closeTabAndSelectNeighbour(int index) {
		TabTextEditorObject closed = loadedList.getList().get(index);
		disposeTab(closed);
		RsyntaxUtils.removeAutoCompletion(closed.textArea);
		loadedList.getList().remove(index);
		mainTabList.remove(index);
		int next = Math.min(index, mainTabList.getTabCount() - 1);
		mainTabList.setSelectedIndex(next);
		if (next < index) {
			updateSavedLabelNTab(next);
		}
	}

	/** The last tab stays, emptied: no file, no viewer, no secrets, not pinned */
	private void clearLastTab() {
		if (loadedList.getList().isEmpty()) {
			return;
		}
		try {
			TabTextEditorObject tab = loadedList.getList().get(0);
			disposeTab(tab);
			tab.resetData();
			if (tab.pinned) {
				tab.pinned = false;
				applyPinnedLook(tab);
			}
			getPanelFromTabHeader(0).setToolTipText(I18n.t("editor.unexisting_file"));
			mainTabList.setTitleAt(0, DEFAULT_NEW_FILE_NAME); // the name in the question before closing: not the one of the file just closed
			SwingUtilities.invokeLater(() -> {
				resetTabHeaderString(0);
				tabEditorManager.onLastTabClosed(CustomTabbedEditor.this);
			});
		} catch (Exception e) {
			logger.error("Cannot empty the last tab", e);
		}
	}

	/** Releases what the tab holds outside the text: the watch on its file, its viewer, the decrypted binding, the temp file */
	private void disposeTab(TabTextEditorObject tab) {
		closeMonitorOf(tab);
		releaseViewerOf(tab);
		tab.closeEncrypted();
		tab.deleteTempFile();
	}

	private static void closeMonitorOf(TabTextEditorObject tab) {
		if (tab.fileMonitorManager != null) {
			tab.fileMonitorManager.close();
		}
	}

	public void goToPreviousTab() {
		try {
			int index = mainTabList.getSelectedIndex() - 1;
			if (index < 0) {
				index = mainTabList.getTabCount() - 1;
			}
			mainTabList.setSelectedIndex(index);
		} catch (Exception e) {
			logger.error("Cannot go to previous tab!", e);
		}
	}

	public void goToNextTab() {
		try {
			int index = mainTabList.getSelectedIndex() + 1;
			if (index >= mainTabList.getTabCount()) {
				index = 0;
			}
			mainTabList.setSelectedIndex(index);
		} catch (Exception e) {
			logger.error("Cannot go to next tab!", e);
		}
	}

	/** Closes the integrated viewer of a tab (releases its resources); the tab object becomes a plain text tab */
	private void releaseViewerOf(TabTextEditorObject tab) {
		if (tab != null && tab.isEmbeddedViewer()) {
			try {
				tab.releaseViewer();
			} catch (Throwable e) {
				logger.warn("Cannot release the viewer of " + tab.loadedFile, e);
			}
			tab.loadedFile = null;
			// the tab is a text tab again: the toolbar gets its text functions back
			SwingUtilities.invokeLater(() -> tabEditorManager.onTabSelected(loadedTabObj));
		}
	}

	public void closeCurrentTab() {
		int index = mainTabList.getSelectedIndex();

		try {
			logger.debug("closeCurrentTab() - closing tab: "+mainTabList.getTitleAt(index));
			if (isPinned(index)) {
				// the button of a pinned tab unpins it: closing from the keyboard closes it anyway
				removeTab(index);
				return;
			}
			JButton closeTabButton = (JButton) (getPanelFromTabHeader(index))
					.getComponent(TabUtils.TAB_BUTTON_CLOSE_ORDER);
			closeTabButton.doClick(0);

			SwingUtilities.invokeLater(new Runnable() {
				@Override
				public void run() {
					if (navigationHistory.getLast() != null) {
						if (navigationHistory.getLast().getScrollPane() != null) {
							try {
								mainTabList.setSelectedComponent(navigationHistory.getLast().getScrollPane());
							} catch (Exception e) {
								logger.warn("Error trying to select last from history");
							}
						}
					}
				}
			});

		} catch (Exception e) {
			logger.error("Error closing current tab: " + index, e);
		}
	}

	public JPanel getPanelFromTabHeader(int index) {
		JPanel tabPanel = null;
		try {
			tabPanel = (JPanel) mainTabList.getTabComponentAt(index);
		} catch (Exception e) {
			logger.error("Error retrieving panel from header tabbed pane panel", e);
		}
		return tabPanel;
	}

	public JPanel getCustomClosableTab(String title, int index) {
		final JScrollPane i_component = loadedList.getList().get(index).currentScrollPane;
		File tabFile = loadedList.getList().get(index).loadedFile;
		String tooltip = tabFile != null && tabFile.exists() ? tabFile.getAbsolutePath() : title;

		String icon = DEFAULT_NEW_FILE_NAME.equals(title) ? IconsPathConfigurator.ICON_DOC_EMPTY : IconsPathConfigurator.ICON_DOC_SAVED;
		JPanel customTab = TabUtils.getCustomClosableTab(title, tooltip, icon, getTabCloseListener(index), ()->{return getPanelFromTabHeader(mainTabList.getSelectedIndex());});
		customTab.setMaximumSize(new Dimension(1500, GeneralConfig.TAB_HEAD_HEIGHT));

		customTab.setMinimumSize(new Dimension(120, GeneralConfig.TAB_HEAD_HEIGHT-1));

		customTab.addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				if (isShiftClose(e)) {
					return; // Shift+click closes the tab (see installPinAndReorder)
				}
				SwingUtilities.invokeLater(() -> {
					try {
						mainTabList.setSelectedComponent(i_component);
					} catch (Exception e2) {
						logger.error("Tab with title " + title + " was clicked but an error happened", e2);
					}
				});
			}
		});

		installPinAndReorder(customTab, i_component);

		return customTab;
	}

/////////////////////////////////// PIN AND REORDER ///////////////////////////////////

	/** Pointer movement (in pixels) before a press on a tab header becomes a drag */
	private static final int DRAG_THRESHOLD = 6;
	/** Tab being dragged and slot where it would be dropped (-1 = no drag in progress) */
	int dragFromIndex = -1;
	int dragDropIndex = -1;

	/** Number of pinned tabs: they are always the first ones */
	public int getPinnedCount() {
		int pinned = 0;
		for (TabTextEditorObject tab : loadedList.getList()) {
			if (tab != null && tab.pinned) {
				pinned++;
			}
		}
		return pinned;
	}

	/**
	 * Moves a tab to a new position (final index, after the move). Pinned tabs stay among the pinned ones and the
	 * others among the not pinned: the target is corrected if needed. Keeps the tab list and the tabbed pane in sync.
	 * @return true if the tab was moved
	 */
	public boolean moveTab(int from, int to) {
		int count = mainTabList.getTabCount();
		if (from < 0 || from >= count || loadedList.getSize() != count) {
			return false;
		}
		TabTextEditorObject tab = loadedList.getList().get(from);
		int pinnedCount = getPinnedCount();
		to = tab.pinned ? Math.min(to, pinnedCount - 1) : Math.max(to, pinnedCount);
		to = Math.max(0, Math.min(to, count - 1));
		if (to == from) {
			return false;
		}

		// the change listener must not react to the selection changes caused by remove / insert
		boolean wasRefreshing = alreadyrefreshing;
		alreadyrefreshing = true;
		try {
			Component selected = mainTabList.getSelectedComponent();
			Component content = mainTabList.getComponentAt(from);
			Component header = mainTabList.getTabComponentAt(from);
			String title = mainTabList.getTitleAt(from);
			Icon icon = mainTabList.getIconAt(from);
			String tip = mainTabList.getToolTipTextAt(from);

			loadedList.getList().remove(from);
			loadedList.getList().add(to, tab);

			mainTabList.remove(from);
			mainTabList.insertTab(title, icon, content, tip, to);
			mainTabList.setTabComponentAt(to, header);
			mainTabList.setSelectedComponent(selected);
			lastIndexTabbedPane = mainTabList.getSelectedIndex();
		} catch (Exception e) {
			logger.error("Cannot move tab " + from + " to " + to, e);
			return false;
		} finally {
			alreadyrefreshing = wasRefreshing;
		}

		mainTabList.revalidate();
		mainTabList.repaint();
		pinnedStrip.refresh();
		if (loadedTabObj != null && loadedTabObj.textArea != null) {
			final JTextArea toFocus = loadedTabObj.textArea;
			SwingUtilities.invokeLater(() -> GuiUtils.giveFocusToComponent(toFocus));
		}
		return true;
	}

	public boolean isPinned(int index) {
		return index >= 0 && index < loadedList.getSize() && loadedList.getList().get(index).pinned;
	}

	/** Pins a tab: it moves after the other pinned tabs and shows a pin instead of the close button */
	public void pinTab(int index) {
		pinTab(index, true);
	}

	private void pinTab(int index, boolean persist) {
		if (index < 0 || index >= loadedList.getSize() || isPinned(index)) {
			return;
		}
		TabTextEditorObject tab = loadedList.getList().get(index);
		int pinnedBefore = getPinnedCount();
		tab.pinned = true;
		applyPinnedLook(tab);
		moveTab(index, pinnedBefore);
		if (persist) {
			persistPinnedTabs();
		}
	}

	/** Unpins a tab: it moves right after the pinned tabs and the close button comes back */
	public void unpinTab(int index) {
		if (index < 0 || index >= loadedList.getSize() || !isPinned(index)) {
			return;
		}
		TabTextEditorObject tab = loadedList.getList().get(index);
		tab.pinned = false;
		applyPinnedLook(tab);
		moveTab(index, getPinnedCount());
		persistPinnedTabs();
	}

	public void togglePin(int index) {
		if (isPinned(index)) {
			unpinTab(index);
		} else {
			pinTab(index);
		}
	}

	/** Pins the tabs of the given files (at start, they are pinned only after all the tabs are loaded) */
	public void restorePinnedTabs(List<String> pinnedPaths) {
		if (pinnedPaths == null || pinnedPaths.isEmpty()) {
			return;
		}
		// copy: pinning moves the tabs around
		for (TabTextEditorObject tab : new ArrayList<TabTextEditorObject>(loadedList.getList())) {
			if (tab != null && tab.loadedFile != null && pinnedPaths.contains(tab.loadedFile.getAbsolutePath())) {
				pinTab(indexOfTab(tab), false);
			}
		}
	}

	/** Writes in the configuration the files of the pinned tabs (tabs without a file cannot be restored) */
	public void persistPinnedTabs() {
		try {
			ArrayList<String> pinnedPaths = new ArrayList<String>();
			for (CustomTabbedEditor editor : allEditors()) {
				for (TabTextEditorObject tab : editor.loadedList.getList()) {
					if (tab != null && tab.pinned && tab.loadedFile != null && tab.loadedFile.exists() && !GeneralConfig.isTempDecrypted(tab.loadedFile)) {
						pinnedPaths.add(tab.loadedFile.getAbsolutePath());
					}
				}
			}
			currentConfiguration.getTextEditorOpt().setPinnedFileList(pinnedPaths);
			currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "pinnedFilesAtStart", currentConfiguration.listToString(pinnedPaths));
		} catch (Exception e) {
			logger.warn("Cannot save the pinned tabs", e);
		}
	}

	/**
	 * The other tabs get the new text size at once (not when they are selected: the text would resize in front of the user at the switch).
	 * The gutter font follows the same rule used when a tab is styled from the configuration.
	 */
	public void applyFontToOtherTabs(Font font) {
		applyFontToTabs(font, false);
	}

	/** Same as {@link #applyFontToOtherTabs} but also the selected tab (for a panel that is not the one being edited) */
	public void applyFontToAllTabs(Font font) {
		applyFontToTabs(font, true);
	}

	private void applyFontToTabs(Font font, boolean includeSelected) {
		for (TabTextEditorObject tab : loadedList.getList()) {
			if (tab == null || (tab == loadedTabObj && !includeSelected) || tab.isEmbeddedViewer()) {
				continue;
			}
			if (!font.equals(tab.textArea.getFont())) {
				tab.textArea.setFont(font);
			}
			RsyntaxUtils.fitLineNumbers(tab.textArea);
		}
	}

	/** The editors whose tabs are saved together (with a second panel open, both panels) */
	private List<CustomTabbedEditor> allEditors() {
		List<CustomTabbedEditor> all = tabEditorManager.getAllEditors();
		return all != null && !all.isEmpty() ? all : Collections.singletonList(this);
	}

	/** Screen bounds of the content of the selected tab (below the tab strip), null if not showing: where a dragged tab can be dropped */
	public Rectangle getContentScreenBounds() {
		Component selected = mainTabList.getSelectedComponent();
		if (selected == null || !selected.isShowing()) {
			return null;
		}
		return new Rectangle(selected.getLocationOnScreen(), selected.getSize());
	}

	/** Writes in the configuration "id|path" of the tabs hosting a viewer, so they come back as viewer tabs at the next start */
	public void persistViewerTabs() {
		try {
			ArrayList<String> entries = new ArrayList<String>();
			for (CustomTabbedEditor editor : allEditors()) {
				for (TabTextEditorObject tab : editor.loadedList.getList()) {
					if (tab != null && tab.viewerId != null && tab.loadedFile != null && tab.loadedFile.exists() && !GeneralConfig.isTempDecrypted(tab.loadedFile)) {
						entries.add(tab.viewerId + "|" + tab.loadedFile.getAbsolutePath());
					}
				}
			}
			currentConfiguration.getTextEditorOpt().setViewerTabList(entries);
			currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "viewerTabsAtStart", currentConfiguration.listToString(entries));
		} catch (Exception e) {
			logger.warn("Cannot save the viewer tabs", e);
		}
	}

	/** The viewer now associated to the file (Graphic preferences), the one its tab gets at start; null for a text tab */
	public TabImplementor viewerAtStart(File file) {
		return file != null && file.isFile() ? TabImplementors.resolve(file) : null;
	}

	/** Opens at start the file in the viewer associated to it; false if it has none or the viewer fails (then it opens as text) */
	public boolean restoreViewerTab(File file) {
		TabImplementor implementor = viewerAtStart(file);
		if (implementor == null) {
			return false;
		}
		try {
			addViewerTab(file, implementor);
			return true;
		} catch (Throwable e) {
			logger.warn("Cannot restore the viewer tab of " + file, e);
			return false;
		}
	}

	/**
	 * Reload asked by the user: reads the file again with the viewer now associated to it, also when the tab showed it as
	 * text or with another viewer
	 */
	public void reloadCurrentTabFromDisk() {
		final TabTextEditorObject tab = loadedTabObj;
		final File file = tab.loadedFile;
		boolean readable = file != null && file.isFile() && !tab.isEncrypted();
		TabImplementor wanted = readable ? TabImplementors.resolve(file) : null;
		if (!readable || wanted == null && !tab.isEmbeddedViewer()) {
			reloadCurrentTab(true); // a text tab staying such (or the messages about files that cannot be reloaded)
			return;
		}
		if (tab.isEmbeddedViewer() ? !tab.viewer.confirmClose(mainTabList)
				: tab.unsaved && !dialogHelper.yesOrNo(I18n.t("editor.wanna_reload_if_document_is_different"), "Reload file")) {
			return;
		}
		boolean wasLoading = alreadyLoading;
		alreadyLoading = true;
		try {
			if (tab.isEmbeddedViewer()) {
				tab.releaseViewer();
			}
			tab.getTailMode().set(false);
			tab.checkAndApplyTailMode();
			closeMonitorOf(tab);
			tab.fileMonitorManager = null; // only text tabs watch their file
			Bookmarks.removeAll(tab.textArea); // of the file shown until now
			tab.textArea.setText("");
			if (wanted != null) {
				try {
					bindViewer(tab, wanted.open(file), wanted);
				} catch (Throwable e) {
					logger.warn("Cannot open the viewer of " + file + ", it opens as text", e);
				}
			}
			if (!tab.isEmbeddedViewer()) {
				tab.textArea.setEditable(true);
				if (!validateFileToOpen(file, true) || !canBeRead(file)) {
					SwingUtilities.invokeLater(() -> removeTab(indexOfTab(tab)));
					return;
				}
				readFileIntoTab(tab, file, true);
				changeMonManager.updateCurrMonitor(file);
				tab.textArea.setFont(currentConfiguration.getTextEditorOpt().font);
			}
			tab.textArea.discardAllEdits();
			tab.unsaved = false;
		} finally {
			alreadyLoading = wasLoading;
		}
		int index = indexOfTab(tab);
		updateSavedLabelNTab(index);
		setIconToTab(IconsPathConfigurator.ICON_DOC_SAVED, index);
		tabEditorManager.doAfterTabRefresh();
		if (tab.viewer != null) {
			tab.viewer.onSelected();
		}
	}

	/** After "Save as" in a viewer its tab follows the new file */
	private void followViewerFile(TabTextEditorObject tab) {
		File file = tab.isEmbeddedViewer() ? tab.viewer.getFile() : null;
		int index = indexOfTab(tab);
		if (file == null || index < 0 || file.equals(tab.loadedFile)) {
			return;
		}
		tab.loadedFile = file;
		Component title = getPanelFromTabHeader(index).getComponent(TabUtils.TAB_TITLE_ORDER);
		((JComponent) title).setToolTipText(file.getAbsolutePath());
		tabEditorManager.onTabSelected(tab);
	}

	private void applyPinnedLook(final TabTextEditorObject tab) {
		JPanel header = getPanelFromTabHeader(indexOfTab(tab));
		if (header instanceof TabHeadPanel_Full) {
			((TabHeadPanel_Full) header).setPinned(tab.pinned, () -> unpinTab(indexOfTab(tab)));
		}
		// a pinned tab has no width in the tabbed pane: it is shown in the strip above
		mainTabList.revalidate();
		pinnedStrip.refresh();
	}

	private JPopupMenu buildTabPopup(final JScrollPane component) {
		final int index = mainTabList.indexOfComponent(component);
		JPopupMenu popup = new JPopupMenu();
		JMenuItem pinItem = new JMenuItem(I18n.t(isPinned(index) ? "tabs.unpin" : "tabs.pin"));
		pinItem.addActionListener(e -> togglePin(mainTabList.indexOfComponent(component)));
		pinItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_J, InputEvent.ALT_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK));
		popup.add(pinItem);
		return popup;
	}

	private static boolean isShiftClose(MouseEvent e) {
		return SwingUtilities.isLeftMouseButton(e) && e.isShiftDown() && !e.isPopupTrigger() && !ShortcutKeys.isCtrlDown(e);
	}

	/** Right click (pin / unpin), Shift+click (close) and drag and drop (reorder) on the header of a tab */
	private void installPinAndReorder(final JComponent header, final JScrollPane component) {
		MouseAdapter handler = new MouseAdapter() {
			private Point pressPoint;
			private boolean dragging;
			/** The pointer is over the content area and the owner shows where the tab would land there (e.g. a second panel) */
			private boolean ownerZone;
			private boolean cancelled;
			private KeyEventDispatcher escapeKey;

			private void stopEscapeListener() {
				if (escapeKey != null) {
					KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(escapeKey);
					escapeKey = null;
				}
			}

			private void maybePopup(MouseEvent e) {
				if (e.isPopupTrigger()) {
					buildTabPopup(component).show(e.getComponent(), e.getX(), e.getY());
				}
			}

			@Override
			public void mousePressed(MouseEvent e) {
				maybePopup(e);
				// Shift+click closes the tab, as its close button does
				if (isShiftClose(e)) {
					pressPoint = null;
					dragging = false;
					SwingUtilities.invokeLater(() -> {
						// same as the close button: a pinned tab is unpinned, any other is selected and removed
						int idx = mainTabList.indexOfComponent(component);
						if (idx < 0) {
							return;
						}
						if (isPinned(idx)) {
							unpinTab(idx);
						} else {
							mainTabList.setSelectedIndex(idx);
							removeTab(mainTabList.getSelectedIndex());
						}
					});
					return;
				}
				// Ctrl+click (Cmd+click on macOS) toggles the pin; it is not the start of a drag
				if (SwingUtilities.isLeftMouseButton(e) && !e.isPopupTrigger() && ShortcutKeys.isCtrlDown(e)) {
					pressPoint = null;
					dragging = false;
					togglePin(mainTabList.indexOfComponent(component));
					return;
				}
				dragging = false;
				pressPoint = SwingUtilities.isLeftMouseButton(e) && !e.isPopupTrigger()
						? SwingUtilities.convertPoint(header, e.getPoint(), mainTabList)
						: null;
			}

			@Override
			public void mouseDragged(MouseEvent e) {
				if (pressPoint == null) {
					return;
				}
				Point p = SwingUtilities.convertPoint(header, e.getPoint(), mainTabList);
				if (!dragging) {
					if (Math.abs(p.x - pressPoint.x) < DRAG_THRESHOLD && Math.abs(p.y - pressPoint.y) < DRAG_THRESHOLD) {
						return;
					}
					dragging = true;
					dragFromIndex = mainTabList.indexOfComponent(component);
					header.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
					beginMoveCursor(header);
					cancelled = false;
					// Esc cancels the drag: nothing moves
					escapeKey = ev -> {
						if (ev.getID() == KeyEvent.KEY_PRESSED && ev.getKeyCode() == KeyEvent.VK_ESCAPE) {
							cancelled = true;
							endMoveCursor();
							ownerZone = false;
							dragDropIndex = -1;
							tabEditorManager.onTabDragEnd();
							mainTabList.repaint();
							pinnedStrip.repaint();
							return true;
						}
						return false;
					};
					KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(escapeKey);
				}
				if (cancelled) {
					return;
				}
				// over the content area the owner can offer other destinations (a second panel) instead of the reorder
				ownerZone = tabEditorManager.onTabDrag(CustomTabbedEditor.this, mainTabList.indexOfComponent(component), e.getLocationOnScreen());
				if (ownerZone) {
					if (dragDropIndex != -1) {
						dragDropIndex = -1;
						mainTabList.repaint();
						pinnedStrip.repaint();
					}
					return;
				}
				// the cells of the pinned tabs are in the strip, not in the tabbed pane
				int target = header.getParent() == pinnedStrip
						? pinnedStrip.nearestIndex(SwingUtilities.convertPoint(header, e.getPoint(), pinnedStrip))
						: nearestTabIndex(p);
				if (dragFromIndex >= 0 && target >= 0) {
					target = clampDropIndex(dragFromIndex, target);
				}
				if (target != dragDropIndex) {
					dragDropIndex = target;
					mainTabList.repaint();
					pinnedStrip.repaint();
				}
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				maybePopup(e);
				if (dragging) {
					int from = dragFromIndex;
					int to = dragDropIndex;
					boolean handled = false;
					if (ownerZone && !cancelled) {
						handled = tabEditorManager.onTabDrop(CustomTabbedEditor.this, mainTabList.indexOfComponent(component), e.getLocationOnScreen());
					}
					stopEscapeListener();
					endMoveCursor();
					tabEditorManager.onTabDragEnd();
					boolean skipReorder = handled || cancelled;
					ownerZone = false;
					cancelled = false;
					dragging = false;
					dragFromIndex = -1;
					dragDropIndex = -1;
					header.setCursor(Cursor.getDefaultCursor());
					mainTabList.repaint();
					pinnedStrip.repaint();
					if (!skipReorder && from >= 0 && to >= 0 && from != to) {
						moveTab(from, to);
					}
				}
				pressPoint = null;
			}
		};
		header.addMouseListener(handler);
		header.addMouseMotionListener(handler);
	}

	/** The glass pane shows the move cursor over the whole window while a tab is dragged (the cursor of the header would not follow the pointer) */
	private Component moveCursorGlass;
	private boolean moveCursorGlassWasVisible;
	private Cursor moveCursorGlassOldCursor;

	private void beginMoveCursor(JComponent from) {
		endMoveCursor();
		JRootPane root = SwingUtilities.getRootPane(from);
		if (root == null) {
			return;
		}
		moveCursorGlass = root.getGlassPane();
		moveCursorGlassWasVisible = moveCursorGlass.isVisible();
		moveCursorGlassOldCursor = moveCursorGlass.getCursor();
		moveCursorGlass.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
		moveCursorGlass.setVisible(true);
	}

	private void endMoveCursor() {
		if (moveCursorGlass != null) {
			moveCursorGlass.setCursor(moveCursorGlassOldCursor);
			moveCursorGlass.setVisible(moveCursorGlassWasVisible);
			moveCursorGlass = null;
		}
	}

	/** Gives a cell of the strip of the pinned tabs the same mouse handling (menu, shift, ctrl, drag) as a tab header */
	void installStripCell(JComponent cell, JScrollPane component) {
		installPinAndReorder(cell, component);
	}

	/** Index of the tab nearest to a point of the tabbed pane (works also with tabs on more rows), -1 if none */
	private int nearestTabIndex(Point p) {
		int best = -1;
		double bestDistance = Double.MAX_VALUE;
		for (int i = 0; i < mainTabList.getTabCount(); i++) {
			Rectangle r = mainTabList.getBoundsAt(i);
			if (r == null) {
				continue;
			}
			double dx = Math.max(Math.max(r.x - p.x, 0), p.x - (r.x + r.width));
			double dy = Math.max(Math.max(r.y - p.y, 0), p.y - (r.y + r.height));
			double distance = dx * dx + dy * dy;
			if (distance < bestDistance) {
				bestDistance = distance;
				best = i;
			}
		}
		return best;
	}

	/** Pinned tabs can only go among the pinned ones, the others among the not pinned */
	private int clampDropIndex(int from, int target) {
		int pinnedCount = getPinnedCount();
		return isPinned(from) ? Math.min(target, pinnedCount - 1) : Math.max(target, pinnedCount);
	}

	/** Vertical line where the dragged tab would be dropped */
	private void paintDropIndicator(Graphics g) {
		if (dragFromIndex < 0 || dragDropIndex < 0 || dragDropIndex == dragFromIndex || dragDropIndex >= mainTabList.getTabCount() || isPinned(dragFromIndex)) {
			return;
		}
		Rectangle r = mainTabList.getBoundsAt(dragDropIndex);
		if (r == null) {
			return;
		}
		int x = dragDropIndex > dragFromIndex ? r.x + r.width - 1 : r.x;
		Graphics2D g2 = (Graphics2D) g.create();
		try {
			Color accent = UIManager.getColor("Component.accentColor");
			g2.setColor(accent != null ? accent : new Color(61, 133, 224));
			g2.fillRect(x - 1, r.y + 2, 3, Math.max(4, r.height - 4));
		} finally {
			g2.dispose();
		}
	}

	public ActionListener getTabCloseListener(int index) {
		final JScrollPane component = loadedList.getList().get(index).currentScrollPane;
		return e -> {
			mainTabList.setSelectedComponent(component);
			removeTab(mainTabList.getSelectedIndex());
		};
	}

	public boolean saveAllUnsavedExisting() throws IOException {
		boolean done = true;
		for (TabTextEditorObject element : loadedList.getList()) {
			if (element.unsaved && !element.isEmbeddedViewer() && element.loadedFile != null && element.loadedFile.exists()) {
				done &= writeOverItsFile(element);
			}
		}
		updateAllTabHeaders();
		return done;
	}

	/** Saves one tab over its file, also when it is not the tab in front; false if it could not be written */
	public boolean saveTab(TabTextEditorObject tab) {
		boolean done = writeOverItsFile(tab);
		updateAllTabHeaders();
		return done;
	}

	private boolean writeOverItsFile(TabTextEditorObject tab) {
		String text = StringWorker.normalizeStringToEol(tab.textArea.getText(), eolFor(tab));
		if (!writeTabToFile(tab, text, tab.loadedFile)) {
			return false;
		}
		tab.unsaved = false;
		SwingUtilities.invokeLater(() -> changeMonManager.removePendingFiredChanges(tab.loadedFile));
		return true;
	}

	/** Tab switch must be instant: heavy work (theme, options, folding, file check) is coalesced and runs when the user stops switching */
	private Timer afterTabRefreshTimer;
	private static final int AFTER_TAB_REFRESH_DELAY_MS = 120;
	/** A tab just created gets theme and options at once (no flash of the wrong theme): the deferred work must not repeat it */
	private boolean ownerRefreshDone = false;

	private void scheduleAfterTabRefresh() {
		if (afterTabRefreshTimer == null) {
			afterTabRefreshTimer = new Timer(AFTER_TAB_REFRESH_DELAY_MS, e -> runAfterTabRefresh());
			afterTabRefreshTimer.setRepeats(false);
		}
		afterTabRefreshTimer.restart();
	}

	private void runAfterTabRefresh() {
		if (alreadyrefreshing) {
			scheduleAfterTabRefresh();
			return;
		}
		alreadyrefreshing = true;
		try {
			if (!ownerRefreshDone) {
				tabEditorManager.doAfterTabRefresh();
			}
			ownerRefreshDone = false;
			if (loadedTabObj != null && loadedTabObj.textArea != null) {
				revalidateFoldingPainted(loadedTabObj.textArea);
			}
			refreshViewerIfFileChanged();
			changeMonManager.checkChanges();
		} catch (Exception e) {
			logger.error("An error occurred in the deferred work after the tab switch", e);
		} finally {
			alreadyrefreshing = false;
		}
	}

	public void tabRefreshAfterUpdate() {
		JTextArea originalTxtArea = loadedTabObj.textArea;
		try {
			tabJustSwitched = true;
			originalTxtArea.setCursor(GuiUtilsExtended.CURSOR_WAIT);
			if (!isAddingTab && !isRemovingTab) {
				backupCurrentBeforeSwitch();
			}
			try {
				loadedTabObj = loadedList.getList().get(mainTabList.getSelectedIndex());
			} catch (Exception e) {
				logger.error("Cannot update current lloadedTabObj", e);
			}
			updateSavedLabelNTab(null);
			tabJustSwitched = false;
			tabEditorManager.onTabSelected(loadedTabObj);
			loadedTabObj.textArea.requestFocus();
			if (isAddingTab || !loadedTabObj.styledOnce) {
				// theme, syntax and options of a tab never shown before are applied now, in the same event that shows it:
				// the tab appears complete instead of being restyled 120 ms later
				tabEditorManager.doAfterTabRefresh();
				ownerRefreshDone = true;
			} else {
				ownerRefreshDone = false;
			}
			loadedTabObj.styledOnce = true;
			scheduleAfterTabRefresh();
		} catch(Exception e){
			logger.error("An error occurred while refreshing current tab", e);
		} finally {
			originalTxtArea.setCursor(GuiUtilsExtended.CURSOR_TEXT);
		}
	}

	public void resetTabHeaderString(Integer sourceIndex) {
		int index = (sourceIndex == null) ? mainTabList.getSelectedIndex() : sourceIndex;
		try {
			tabTitleLabel(index).setText(DEFAULT_NEW_FILE_NAME);
			setIconToTab(IconsPathConfigurator.ICON_DOC_EMPTY, index);
		} catch (Exception e) {
			logger.warn("Cannot reset tabHeader, an error occurred!", e);
		}
	}

	public void updateAllTabHeaders() {
		for (int i = 0; i < loadedList.getSize(); i++) {
			final int index = i;
			SwingUtilities.invokeLater(() -> updateSavedLabelNTab(index));
		}
	}

	/** Prefix of the title of a tab with changes not saved */
	private static final String UNSAVED_MARK = "(*)";

	/**
	 * Updates title and icon of a tab header, and the file name shown by the owner, from the saved state of the tab.
	 * @param sourceIndex index of the tab, null for the selected one
	 */
	public void updateSavedLabelNTab(Integer sourceIndex) {
		int index = (sourceIndex == null) ? mainTabList.getSelectedIndex() : sourceIndex;
		newFileStringTarget = tabEditorManager.getNewFileStringTarget();
		TabTextEditorObject tab = getTabObjByIndex(sourceIndex);
		if (tab == null) {
			return;
		}
		try {
			if (tab.isEmbeddedViewer()) {
				updateViewerHeader(tab, index);
			} else if (index < 0) {
				return;
			} else if (tab.unsaved) {
				updateUnsavedHeader(tab, index);
			} else {
				updateSavedHeader(tab, index);
			}
		} catch (Exception e) {
			logger.warn("Cannot update the header of tab " + index, e);
		}
	}

	/** Integrated viewer: title of the viewer, marked when it has edits not saved */
	private void updateViewerHeader(TabTextEditorObject tab, int index) {
		tabTitleLabel(index).setText(fitTitle(tab.viewer.getTitle()) + (tab.viewer.isModified() ? " *" : ""));
		setIconToTab(IconsPathConfigurator.ICON_DOC_SAVED, index); // the icon of the viewer
		if (tab.loadedFile != null && newFileStringTarget != null && index == mainTabList.getSelectedIndex()) {
			showFileName(tab.loadedFile.getName(), tab.loadedFile);
		}
	}

	private void updateSavedHeader(TabTextEditorObject tab, int index) {
		JLabel title = tabTitleLabel(index);
		if (tab.loadedFile != null) {
			showFileName(tab.loadedFile.getName(), tab.loadedFile);
			title.setText(fitTitle(tab.loadedFile.getName()));
		} else if (title.getText().startsWith(UNSAVED_MARK)) {
			title.setText(fitTitle(title.getText().substring(UNSAVED_MARK.length())));
			if (newFileStringTarget.getText().startsWith(UNSAVED_MARK)) {
				newFileStringTarget.setText(I18n.t("editor.no_file"));
			}
		} else {
			title.setText(fitTitle(DEFAULT_NEW_FILE_NAME));
			newFileStringTarget.setText(I18n.t("editor.no_file"));
		}

		if (tab.getTailMode().get()) {
			forceIconToTab(IconsPathConfigurator.ICON_EYE, index);
		} else if (DEFAULT_NEW_FILE_NAME.equals(title.getText()) && (tab.textArea.getDocument().getLength() == 0 || alreadyLoading)) {
			setIconToTab(IconsPathConfigurator.ICON_DOC_EMPTY, index);
		} else {
			setIconToTab(IconsPathConfigurator.ICON_DOC_SAVED, index);
		}
	}

	private void updateUnsavedHeader(TabTextEditorObject tab, int index) {
		JLabel title = tabTitleLabel(index);
		if (tab.loadedFile != null) {
			title.setText(fitTitle(UNSAVED_MARK + tab.loadedFile.getName()));
			showFileName(UNSAVED_MARK + tab.loadedFile.getName(), tab.loadedFile);
		} else {
			if (!title.getText().startsWith(UNSAVED_MARK)) {
				title.setText(fitTitle(UNSAVED_MARK + title.getText()));
			}
			newFileStringTarget.setText(title.getText());
		}
		setIconToTab(IconsPathConfigurator.ICON_DOC_UNSAVED, index);
	}

	private void showFileName(String name, File file) {
		newFileStringTarget.setText(name);
		newFileStringTarget.setToolTipText(canonicalPath(file));
	}

	private static String fitTitle(String title) {
		return StringWorker.fitToMaxLentgh(title, TabUtils.MAX_TAB_LABELENGHT);
	}

	public List<File> getLoadedTempFiles(boolean skipUnexisting){
		List<File> tempFiles = new ArrayList<>();
		for(TabTextEditorObject obj : loadedList.getList()) {
			if(obj != null && obj.tempFile != null && (!skipUnexisting || obj.tempFile.exists())) {
				tempFiles.add(obj.tempFile);
			}
		}

		return tempFiles;
	}

	private void backupCurrentBeforeSwitch() {

		if (isFirstTabAdded && GeneralConfig.TEXT_EDITOR_BACKUP_BEFORE_SWITCH_ENABLED) {
			try {
				logger.debug("backupCurrentBeforeSwitch() - starting");
				TabTextEditorObject toSaveObj = loadedList.getList().get(lastIndexTabbedPane);
				toSaveObj.loadedFile = (loadedTabObj.loadedFile != null) ? new File(loadedTabObj.loadedFile.getAbsolutePath()) : null;
				toSaveObj.unsaved = loadedTabObj.unsaved;
				logger.debug("backupCurrentBeforeSwitch() - completed");
			} catch (Exception e) {
				logger.error("Error during backup before switch :(", e);
			}
		}
	}

	/** Tab of the file (same file also through another path), null if not open */
	public TabTextEditorObject getAlreadyLoaded(File match) {
		if (match == null) {
			return null;
		}
		for (TabTextEditorObject tab : loadedList.getList()) {
			if (tab.loadedFile != null && FileVarious.checkIfSameFile(tab.loadedFile, match)) {
				return tab;
			}
		}
		return null;
	}

	@Override
	public void addToHistory(TabTextEditorObject tab) {
		if (!historyActionChanging.get()) {
			HistoryNode newNode = historyNodeOf(tab);
			navigationHistory.removeAllOccurrencesByEquals(newNode);
			navigationHistory.addLast(newNode);
		}
	}

	private static HistoryNode historyNodeOf(TabTextEditorObject tab) {
		return new HistoryNode(tab.currentScrollPane, tab.loadedFile, tab.textArea.getCaretPosition());
	}

	public boolean goToTabByFile(File loadedFile) {

		TabTextEditorObject loaded = getAlreadyLoaded(loadedFile);
		if(loaded == null)
			return false;

		try {
			for(Component component : mainTabList.getComponents()) {
				if(component.equals(loaded.currentScrollPane)) {
					SwingUtilities.invokeLater(()->{
						mainTabList.setSelectedComponent(component);
					});
					return true;
				}
			}
		} catch (Exception e) {
			logger.debug(e);
		}

		return false;
	}

	public void goToNextInHistory() {
		stepInHistory(1);
	}

	public void goToPreviousInHistory() {
		stepInHistory(-1);
	}

	/** Goes to the node of the history before (-1) or after (+1) the current tab, if any */
	private void stepInHistory(int step) {
		try {
			historyActionChanging.set(true);
			int current = navigationHistory.lastIndexOfByEquals(historyNodeOf(loadedTabObj));
			if (current >= 0) {
				goToNodeInHistory(current + step);
			}
		} catch (Exception e) {
			logger.debug("Cannot move in the history", e);
		} finally {
			historyActionChanging.set(false);
		}
	}

	public void goToNodeInHistory(int index) {
		if (index < 0 || index >= navigationHistory.getList().size()) {
			return;
		}
		final HistoryNode node = navigationHistory.getList().get(index);
		int tabIndex = findComponentIndex(node.getScrollPane());
		if (tabIndex >= 0) {
			mainTabList.setSelectedIndex(tabIndex);
			SwingUtilities.invokeLater(() -> {
				GuiUtils.giveFocusToComponent(loadedTabObj.textArea);
				restoreCaret(node.getCaretPosition());
				RXTextUtilities.centerLineFullInScrollPane(loadedTabObj.textArea);
			});
			return;
		}
		// the tab was closed: the file opens again (later, on the EDT) and the caret goes back where it was
		final File file = node.getLoadedFile();
		if (file == null) {
			return;
		}
		logger.debug("History tab closed, opening " + file + " again");
		loadFile(file);
		SwingUtilities.invokeLater(() -> {
			if (FileVarious.checkIfSameFile(loadedTabObj.loadedFile, file)) {
				restoreCaret(node.getCaretPosition());
			}
		});
	}

	private void restoreCaret(int position) {
		try {
			loadedTabObj.textArea.setCaretPosition(Math.min(position, loadedTabObj.textArea.getDocument().getLength()));
		} catch (Exception e) {
			logger.warn("can't set caret position from history node", e);
		}
	}

	private int findComponentIndex(Component component) {
		for (int i = 0; i < mainTabList.getTabCount(); i++) {
			if (mainTabList.getComponentAt(i).equals(component)) {
				return i;
			}
		}
		return -1;
	}

	@Override
	public ColumnTextArea getCurrentTextArea() {
		return loadedTabObj.textArea;
	}

	@Override
	public boolean isSpeechAvailable() {
		return tabEditorManager.isSpeechAvailable();
	}

	@Override
	public void readAloud(TabTextEditorObject tab) {
		tabEditorManager.readAloud(tab);
	}

	@Override
	public void dictate(TabTextEditorObject tab) {
		tabEditorManager.dictate(tab);
	}

	@Override
	public void openColorPicker() {
		tabEditorManager.openColorPicker();
	}

}
