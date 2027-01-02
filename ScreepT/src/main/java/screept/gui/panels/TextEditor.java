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
package screept.gui.panels;

import screept.gui.panels.subpanels.texteditor.toolbar.EditorIcons;
import various.common.light.files.om.FileTreeSort;
import java.util.Locale;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.AbstractButton;
import maingUI.AppContext;
import various.common.light.i18n.I18n;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.SystemColor;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JMenuItem;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JToggleButton;
import javax.swing.JTree;
import javax.swing.ScrollPaneConstants;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.ToolTipManager;
import javax.swing.border.EmptyBorder;
import javax.swing.text.BadLocationException;

import org.apache.log4j.Logger;
import org.fife.ui.rtextarea.RUndoManager;

import gui.commons.dialogutils.JOptionHelperExtended;
import gui.commons.frameutils.frame.arch.ModulePanel;
import gui.commons.frameutils.frame.panels.ShellReadWritePanel;
import gui.commons.frameutils.utils.GuiUtilsExtended;
import gui.commons.guistyle.GUIStyleSettingsExtended;
import gui.commons.tabbedpaneutils.CustomTabbedPaneUI_v1;
import gui.commons.tabbedpaneutils.TabUtils;
import gui.commons.treeutils.FileNamedTreeTransferHandler;
import gui.commons.treeutils.TreeUtils;
import gui.commons.treeutils.om.FileTreeModel;
import gui.texteditor.commons.TextEditTooltips;
import gui.texteditor.commons.format.DataCheck;
import gui.texteditor.commons.format.DataParser;
import gui.texteditor.commons.format.EditorFormatter;
import gui.texteditor.commons.om.DiskStamp;
import gui.texteditor.commons.om.EditorHint;
import gui.texteditor.commons.om.ColumnTextArea;
import gui.texteditor.commons.om.TabTextEditorObject;
import gui.texteditor.commons.om.themes.Themes;
import gui.texteditor.commons.tabbededitor.CustomTabbedEditor;
import gui.texteditor.commons.utils.RsyntaxUtils;
import gui.texteditor.commons.utils.panels.ClipboardPanel;
import gui.texteditor.commons.utils.panels.MapTextAreaPanel;
import gui.texteditor.commons.utils.panels.arch.PanelType;
import gui.texteditor.commons.utils.panels.arch.TogglePanelTextArea;
import initializer.configs.arch.INItializerParent;
import initializer.configs.impl.INItializer;
import initializer.configs.impl.om.TextEditorOption;
import maingUI.MainGUI;
import maingUI.MainGuiGeneralAppStarter;
import net.miginfocom.swing.MigLayout;
import resources.GeneralConfig;
import resources.IconsPathConfigurator;
import screept.gui.panels.subpanels.texteditor.TextEditorFooterPanel;
import screept.gui.panels.subpanels.texteditor.TextEditorHeaderPanel;
import screept.gui.panels.subpanels.texteditor.TextEditorSubHeadButtonsPanel;
import screept.gui.utils.shortcutshandler.TextEditorShortcutListener;
import screept.gui.utils.texteditor.DraftFiles;
import screept.gui.utils.texteditor.TabbedEditorOwnerScreepT;
import screept.gui.utils.texteditor.TextEditorUtils;
import screept.gui.utils.tree.texteditor.TreeFileMouseListenerTxtEditor;
import various.common.light.files.DriveFinder;
import various.common.light.files.FileVarious;
import various.common.light.files.FileWorker;
import various.common.light.files.om.FileNamed;
import various.common.light.om.LimitedConcurrentList;
import various.common.light.gui.GuiUtils;
import various.common.light.gui.RXTextUtilities;
import various.common.light.om.ICommonShortcuts.ShortcutsEnabler;
import various.common.light.utility.string.StringWorker;
import various.common.light.utility.string.StringWorker.EOL;

public class TextEditor extends ModulePanel {
	private static final long serialVersionUID = 4754281928324097410L;

	// TextFileWriter logger creation
	static Logger logger = Logger.getLogger(TextEditor.class);

	// this is the color of the left panel file navigator
	public Color fileNavColorBckg = TextEditorOption.DEFAULT_FILE_PANEL_BACKGROUND_COL;

	public static final Dimension TREE_BTN_SIZE = new Dimension(24,24);

	// STATIC phrases
	public static final String ROOT_WORKSPACE_LBL = " Workspace: ";
	public static final String ROOT_STANDARD_LBL = " Root: ";

	// GUI Objects //

	public JLabel lblCurrentDir;
	public volatile JLabel dynLblCurrentDir;

	// Tree panel buttons
	private JLabel lblFiles;
	public JButton toggleButtonFileTreeNewWorkspace;
	public JButton toggleButtonFileTreeWorkspace;
	public JButton btnTreeFilter;
	private JButton btnWorkspaceMenu;
	private JButton btnSortMenu;
	private JButton btnViewMenu;
	public JButton toggleButtonFileTreeLocked;
	public JButton btnDepthUp_nostyle;
	public JButton btnDepthDown_nostyle;
	private JButton btnPackTree_nostyle;
	private JButton btnResyncTree_nostyle;

	private JSeparator separator_NO_HIDE;
	private JSeparator separator_NO_HIDE_2;

	public JSplitPane splitPaneTreeAndVerticalSplit;
	public JSplitPane splitPaneTreetabsAndRightToggle;
	/** Width of the right panel (map / clipboard) when it opens, before UI scaling */
	private static final int RIGHT_PANE_WIDTH_MAP = 180;
	private static final int RIGHT_PANE_WIDTH_CLIPBOARD = 320;
	private boolean rightPaneApplyPending;
	/** The right pane is already open at its width: a refresh of the editor (tab switch...) must not reset what the user dragged */
	public boolean rightPaneOpened;
	public JSplitPane splitPaneVerticalAllAndBottomToggle;
	public JScrollPane leftScrollPane;
	/** Filter bar + tree scroll pane */
	public JPanel leftTreeBody;
	public JScrollPane rightModuleScrollPane;
	public JPanel leftScrollPaneContainer;
	public TogglePanelTextArea rightModulePanel;
	public ShellReadWritePanel bottomModulePanel;
	public final screept.gui.utils.texteditor.SearchResultsController searchResults = new screept.gui.utils.texteditor.SearchResultsController(this);
	public JTree leftFileTree;
	/** Filter bar above the file tree */
	public gui.commons.treeutils.TreeFilterPanel treeFilterPanel;

	public JFrame parentFrame; // the frame that instantiate this object

	public JScrollPane mainScrollPane;
	public JPanel mainPanel;
	public TextEditorHeaderPanel headerPanel;
	public TextEditorSubHeadButtonsPanel subHeaderPanel;
	public TextEditorFooterPanel footerPanel;
	/** Reading aloud and dictation: hidden until it is used */
	public screept.gui.speech.SpeechBar speechBar;

	// flag to signal if function is already running
	public boolean askSaveBeforeClose = true;

	public String CURRENT_EXT_OUT = ".txt";
	public Color LBL_ADVICE_COLOR;

	public RUndoManager manager;
	public INItializer currentConfiguration;
	public TextEditor currentTextEditor; // current object

	public MainGUI mainApplication;
	public TextEditorUtils textEditorUtils;

	public TextEditorShortcutListener shortcutsListener;
	public TreeFileMouseListenerTxtEditor mouseListenerTreeFilePanel;

	public ArrayList<CustomTabbedEditor> tabbedEditorsList;
	/** Holds the tabs and, when the user drags a tab to the right, a second panel beside them */
	public screept.gui.utils.texteditor.TabSplitManager tabSplit;
	public screept.gui.utils.texteditor.StructurePane structurePane;
	public int currentTabbedEditorSelected = 0;

	public boolean isPreloading = false;

	public JOptionHelperExtended dialogHelper;

	// Help buttons : these aren't shown
	private JToggleButton preMaximizationBackupLeft;
	private JToggleButton preMaximizationBackupRight;

	protected ShortcutsEnabler enabler;

	//////////////// CONSTRUCTOR /////////////////////

	public TextEditor(MainGUI mainGui, INItializer currentConf) {
		this(mainGui, currentConf, null);
	}

	public TextEditor(MainGUI mainGui, INItializer currentConf, ShortcutsEnabler enabler) {
		setFont(new Font("SansSerif", Font.PLAIN, 14));

		this.enabler = enabler;

		// skip refresh during preload in case of settings to false
		isPreloading = !GeneralConfig.PRELOAD_TXT_EDITOR_FLAG;
		dialogHelper = new JOptionHelperExtended(this);

		logger.info(this.getClass().getName() + " Starting...");

		setBorder(BorderFactory.createEmptyBorder());
		setBackground(Color.BLACK);
		// no max size: the editor must follow the frame on any monitor (it was capped to the startup screen)
		setLayout(new MigLayout("fill, insets 0, hidemode 2", "[grow]", "[grow]"));

		// initialize OBJECTS used in GUI //
		currentConfiguration = currentConf;
		parentFrame = mainGui.getMainFrame();
		mainApplication = mainGui;
		currentTextEditor = this;
		LBL_ADVICE_COLOR = new Color(124, 252, 0);
		fileNavColorBckg = currentConfiguration.getTextEditorOpt().filePanelBackCol;

		// Initialize text editor Utils reference
		textEditorUtils = new TextEditorUtils(this);
		gui.commons.treeutils.WrittenFiles.setListener(textEditorUtils::showWrittenFile);

		// MAIN PANEL
		// follows the viewport size: header, editor and footer always fit the frame, no outer scrolling
		mainPanel = new ViewportFillingPanel();
		mainPanel.setBackground(Color.DARK_GRAY);
		mainPanel.setMinimumSize(new Dimension(0, 0));
		// one shrinkable column: the bars wrap on narrow windows instead of being cut
		mainPanel.setLayout(new MigLayout("fill, insets 2, hidemode 3", "[0:0,grow,fill]", "[][][0:0:2px][0:300,grow,fill][][]"));

		mainScrollPane = new JScrollPane();
		mainScrollPane.setMinimumSize(new Dimension(0, 0));
		mainScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		mainScrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER);
		mainScrollPane.setBorder(BorderFactory.createEmptyBorder());
		mainScrollPane.setBackground(Color.DARK_GRAY);
		mainScrollPane.setViewportView(mainPanel);
		add(mainScrollPane, "cell 0 0,grow");

		// HEADER
		speechBar = new screept.gui.speech.SpeechBar(currentConfiguration, screept.gui.frames.GraphicPreferencesFrame::openSpeech, false);
		headerPanel = new TextEditorHeaderPanel(this);
		mainPanel.add(headerPanel, "cell 0 0,grow,wmin 0");

		subHeaderPanel = new TextEditorSubHeadButtonsPanel(this);
		mainPanel.add(subHeaderPanel, "cell 0 1,grow,wmin 0");

		// FOOTER
		footerPanel = new TextEditorFooterPanel(this);
		mainPanel.add(footerPanel, "cell 0 5,grow,wmin 0");
		mainPanel.add(speechBar, "cell 0 4,grow,wmin 0");

		// ADD ONLY AFTER COMBO INITIALIZATION
		tabbedEditorsList = new ArrayList<CustomTabbedEditor>();
		CustomTabbedEditor initialTabbedEditor = new CustomTabbedEditor(this, currentConfiguration, new TabbedEditorOwnerScreepT(this));
		tabbedEditorsList.add(initialTabbedEditor);
		tabSplit = new screept.gui.utils.texteditor.TabSplitManager(this, initialTabbedEditor);

		getCurrentTabEditor().applyStyleToTabs();
		getCurrentTabEditor().mainTabList.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);

		// PARENT CONTAINER (subparent and bottom toggle - vertical)
		splitPaneVerticalAllAndBottomToggle = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
		splitPaneVerticalAllAndBottomToggle.setBackground(currentConfiguration.getTextEditorOpt().getFilePanelBackCol());

		// SUB-PARENT CONTAINER (main lv.1, right)
		splitPaneTreetabsAndRightToggle = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
		splitPaneTreetabsAndRightToggle.setBackground(currentConfiguration.getTextEditorOpt().getFilePanelBackCol());

		// 2ND LEVEL CONTAINER SPLIT PANE (left, center)
		splitPaneTreeAndVerticalSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
		splitPaneTreeAndVerticalSplit.setBackground(currentConfiguration.getTextEditorOpt().getFilePanelBackCol());

		leftFileTree = new gui.commons.treeutils.LevelsTree(new FileTreeModel(new File(currentConf.getTextEditorOpt().defaultWorkspacePath)));
		leftFileTree.setDragEnabled(true);
		leftFileTree.setTransferHandler(new FileNamedTreeTransferHandler(MainGUI.dialogHelper, () -> {
			textEditorUtils.refreshTree(getCurrentTabEditor().loadedTabObj.loadedFile, true);
		}));
		mouseListenerTreeFilePanel = new TreeFileMouseListenerTxtEditor(leftFileTree, this);

		leftFileTree.setComponentPopupMenu(mouseListenerTreeFilePanel.getPopUpMenu());
		leftFileTree.addMouseListener(mouseListenerTreeFilePanel.getMouseListener());
		leftFileTree.addMouseListener(mouseListenerTreeFilePanel.getDoubleCLickListener());
		leftFileTree.addKeyListener(mouseListenerTreeFilePanel);
		leftFileTree.addMouseMotionListener(mouseListenerTreeFilePanel.getHoverOnNodesListener());
		leftFileTree.setRowHeight(GeneralConfig.DEFAULT_TREE_ROW_HEIGHT);
		leftFileTree.setBorder(new EmptyBorder(0, 10, 0, 0)); // room on the left for the root handle
		ToolTipManager.sharedInstance().registerComponent(leftFileTree);

		leftScrollPane = new JScrollPane(leftFileTree);
		leftScrollPane.setBorder(new EmptyBorder(0, 0, 0, 0));
		treeFilterPanel = new gui.commons.treeutils.TreeFilterPanel(leftFileTree,
				() -> currentConfiguration.getTextEditorOpt().treeFilterRules,
				serialized -> {
					currentConfiguration.getTextEditorOpt().treeFilterRules = serialized;
					currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "treeFilterRules", serialized);
				});
		leftTreeBody = new JPanel(new java.awt.BorderLayout());
		leftTreeBody.setOpaque(false);
		leftTreeBody.add(treeFilterPanel, java.awt.BorderLayout.NORTH);
		leftTreeBody.add(leftScrollPane, java.awt.BorderLayout.CENTER);
		leftScrollPane.setPreferredSize(new Dimension(200, 500));
		leftScrollPaneContainer = new JPanel();
		leftScrollPaneContainer.setBackground(fileNavColorBckg);
		leftScrollPaneContainer.setForeground(Color.GRAY);
		leftScrollPaneContainer.setLayout(new MigLayout("fill, insets 0, hidemode 3",
				"[20px:25px:25px][2px:4px,grow][20px:25px:25px][20px:25px:25px][20px:25px:25px][18px:20px:20px][20px:25px:25px]",
				"[25px:25px:25px][2px:2px:2px][90%,grow][2px:2px:2px][:20px:20px]"));

		initRightPane();
		rightModulePanel.setBackground(fileNavColorBckg);
		rightModulePanel.setForeground(Color.GRAY);
		rightModuleScrollPane = new JScrollPane(rightModulePanel);
		rightModuleScrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		rightModuleScrollPane.setBorder(new EmptyBorder(0, 0, 0, 0));
		rightModuleScrollPane.setPreferredSize(new Dimension(200, 500));


		bottomModulePanel = mainApplication.windowCreator.getShellPanel(true);

		lblFiles = new JLabel(" File tree");
		lblFiles.setFont(new Font("Segoe UI Semibold", Font.BOLD, 14));
		lblFiles.setMinimumSize(new Dimension(50, 12));
		lblFiles.setHorizontalAlignment(SwingConstants.LEFT);
		lblFiles.setForeground(Color.LIGHT_GRAY);
		leftScrollPaneContainer.add(lblFiles, "cell 0 0 2 1,alignx left,aligny center");

		// MINI TOOLBAR: workspace, order and view menus, lock, filter. The buttons of the menu entries are not shown:
		// the entries and the shortcuts click them
		btnResyncTree_nostyle = treeToolButton(IconsPathConfigurator.ICON_RELOAD2SMALL, TextEditTooltips.tooltipResyncTree, null);
		btnPackTree_nostyle = treeToolButton(IconsPathConfigurator.ICON_LESS_SMALL, TextEditTooltips.tooltipPackTree, null);
		btnDepthUp_nostyle = treeToolButton(IconsPathConfigurator.ICON_UP_SMALL, TextEditTooltips.tooltipDepthTreeUp, null);
		btnDepthDown_nostyle = treeToolButton(IconsPathConfigurator.ICON_DOWN_SMALL, TextEditTooltips.tooltipDepthTreeDown, null);

		toggleButtonFileTreeNewWorkspace = treeFlatButton(new ImageIcon(IconsPathConfigurator.ICON_JOB_SEARCH), TextEditTooltips.tooltipWorkspaceNew, 12, null);
		toggleButtonFileTreeWorkspace = treeFlatButton(new ImageIcon(IconsPathConfigurator.ICON_JOB_ON), TextEditTooltips.tooltipWorkspaceToggle, 12, null);

		// as tall as the 16 px icon plus its margin: at 12 the icon was cut at the top
		btnWorkspaceMenu = treeFlatButton(toggleButtonFileTreeWorkspace.getIcon(), I18n.t("tree.workspace_menu_tip"), 20, "cell 2 0,alignx center,aligny center");
		btnWorkspaceMenu.addActionListener(e -> showUnder(btnWorkspaceMenu, workspaceMenu()));
		toggleButtonFileTreeWorkspace.addPropertyChangeListener(AbstractButton.ICON_CHANGED_PROPERTY,
				e -> btnWorkspaceMenu.setIcon((Icon) e.getNewValue()));
		btnSortMenu = treeFlatButton(EditorIcons.of(EditorIcons.Kind.SORT, 16, Color.LIGHT_GRAY), I18n.t("tree.sort_tip"), 20, "cell 3 0,alignx center,aligny center");
		btnSortMenu.addActionListener(e -> showUnder(btnSortMenu, sortMenu()));
		btnViewMenu = treeFlatButton(EditorIcons.of(EditorIcons.Kind.VIEW, 16, Color.LIGHT_GRAY), I18n.t("tree.view_tip"), 20, "cell 4 0,alignx center,aligny center");
		btnViewMenu.addActionListener(e -> showUnder(btnViewMenu, viewMenu()));

		toggleButtonFileTreeLocked = treeFlatButton(new ImageIcon(IconsPathConfigurator.ICON_UNPIN), TextEditTooltips.tooltipFileViewLock, 12, "cell 5 0,alignx center,growy");
		btnTreeFilter = treeFlatButton(new ImageIcon(IconsPathConfigurator.ICON_SEARCH), I18n.t("tree.filter_toggle_tip"), 20, "cell 6 0,alignx center,aligny center");
		btnTreeFilter.addActionListener(e -> toggleTreeFilter());

		separator_NO_HIDE = new JSeparator();
		separator_NO_HIDE.setSize(new Dimension(50, 2));
		separator_NO_HIDE.setMinimumSize(new Dimension(50, 2));
		separator_NO_HIDE.setBackground(Color.GRAY);
		separator_NO_HIDE.setOpaque(true);
		separator_NO_HIDE.setForeground(Color.LIGHT_GRAY);
		leftScrollPaneContainer.add(separator_NO_HIDE, "cell 0 1 7 1,growx");
		leftScrollPaneContainer.add(leftTreeBody, "cell 0 2 7 1,grow");

		mainPanel.add(splitPaneTreeAndVerticalSplit, "cell 0 3,grow,wmin 0");

		// Parent main vertical split pane
		splitPaneVerticalAllAndBottomToggle.setTopComponent(splitPaneTreetabsAndRightToggle);
//		splitPaneVerticalAllAndBottomToggle.setTopComponent(getCurrentTabEditor().mainTabList);
		splitPaneVerticalAllAndBottomToggle.setBottomComponent(searchResults.wrap(bottomModulePanel));
		textEditorUtils.updateBottomDividerLocation();

		// Sub-Parent container split components
		splitPaneTreetabsAndRightToggle.setRightComponent(rightModuleScrollPane);
		structurePane = new screept.gui.utils.texteditor.StructurePane(this, tabSplit.getComponent());
		splitPaneTreetabsAndRightToggle.setLeftComponent(structurePane.getComponent());
//		splitPaneTreetabsAndRightToggle.setLeftComponent(splitPaneVerticalAllAndBottomToggle);
		splitPaneTreetabsAndRightToggle.setDividerLocation(parentFrame.getWidth()-100);
		splitPaneTreetabsAndRightToggle.setBorder(BorderFactory.createEmptyBorder());

		// Main split init components
		splitPaneTreeAndVerticalSplit.setRightComponent(splitPaneVerticalAllAndBottomToggle);
		splitPaneTreeAndVerticalSplit.setLeftComponent(leftScrollPaneContainer);

		separator_NO_HIDE_2 = new JSeparator();
		separator_NO_HIDE_2.setSize(new Dimension(50, 2));
		separator_NO_HIDE_2.setPreferredSize(new Dimension(50, 2));
		separator_NO_HIDE_2.setOpaque(true);
		separator_NO_HIDE_2.setForeground(Color.GRAY);
		separator_NO_HIDE_2.setBackground(Color.GRAY);
		leftScrollPaneContainer.add(separator_NO_HIDE_2, "cell 0 3 7 1,growx");

		lblCurrentDir = new JLabel(ROOT_STANDARD_LBL);
		lblCurrentDir.setHorizontalTextPosition(SwingConstants.LEFT);
		lblCurrentDir.setMaximumSize(new Dimension(100, 16));
		lblCurrentDir.setMinimumSize(new Dimension(75, 16));
		lblCurrentDir.setHorizontalAlignment(SwingConstants.LEFT);
		lblCurrentDir.setForeground(SystemColor.menu);
		lblCurrentDir.setFont(new Font("SansSerif", Font.PLAIN, 12));
		leftScrollPaneContainer.add(lblCurrentDir, "cell 0 4 2 1,alignx left");

		dynLblCurrentDir = new JLabel("");
		dynLblCurrentDir.setHorizontalTextPosition(SwingConstants.RIGHT);
		dynLblCurrentDir.setHorizontalAlignment(SwingConstants.RIGHT);
		dynLblCurrentDir.setForeground(SystemColor.menu);
		dynLblCurrentDir.setFont(new Font("SansSerif", Font.BOLD, 12));
		leftScrollPaneContainer.add(dynLblCurrentDir, "cell 2 4 5 1,alignx right");
		splitPaneTreeAndVerticalSplit.setContinuousLayout(true);
		splitPaneTreetabsAndRightToggle.setContinuousLayout(true);

		getCurrentTabEditor().addTab(null); // comment for editing in windowuilder
		getCurrentTabEditor().isFirstTabAdded = true;

		addHandlers();

		/*
		 * KEYBOARD SHORTCUTS - use custom listener
		 */
		shortcutsListener = new TextEditorShortcutListener(currentTextEditor, enabler);
		KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(shortcutsListener);
		// the first tab was created before the listener existed
		for (gui.texteditor.commons.om.TabTextEditorObject tab : getCurrentTabEditor().loadedList.getList()) {
			tab.shortcutsManager = shortcutsListener;
		}

		try {
			textEditorUtils.applyStyleToButtons(currentTextEditor);
		} catch (IllegalArgumentException | IllegalAccessException e) {
			logger.warn("Buttons styling gone wrong: ", e);
		}

		findWorkspaceAgain();
		initGuiFromConfig(true, true);

		loadOpenedFilesAtStart();

		applyFilesCaretPositionMap();

		textEditorUtils.resizeFrameToDefault(mainApplication);

		textEditorUtils.refreshTree(getCurrentTabEditor().loadedTabObj.loadedFile, true);

		getCurrentTabEditor().loadedTabObj.textArea.requestFocusInWindow();

		startRefreshFooterThread();

		checkIfToEnableTreeNav();

		// REFRESH ICONS - Only if not preloaded (performance improvement in case of preload)
		if (!GeneralConfig.PRELOAD_TXT_EDITOR_FLAG) {
			SwingUtilities.invokeLater(this::refreshTabIcons);
		}

		SwingUtilities.invokeLater(() -> {
			textEditorUtils.applySelectedTheme(false);
			// the window may still be settling: the caret line is centered once it has its size
			Timer focusLater = new Timer(1200, e -> {
				GuiUtils.giveFocusToComponent(getCurrentTabEditor().loadedTabObj.textArea);
				RXTextUtilities.centerLineFullInScrollPane(getCurrentTabEditor().loadedTabObj.textArea);
			});
			focusLater.setRepeats(false);
			focusLater.start();
		});

		logger.debug("### TEXT WRITER module started");
	}

	/** Small square button of the tree toolbar (the "_nostyle" fields keep this look when the theme styles the buttons) */
	private JButton treeToolButton(String icon, String tooltip, String cell) {
		JButton button = new JButton("");
		button.setBorder(new EmptyBorder(0, 0, 0, 0));
		button.setPreferredSize(TREE_BTN_SIZE);
		button.setMinimumSize(TREE_BTN_SIZE);
		button.setMaximumSize(TREE_BTN_SIZE);
		button.setBackground(Color.BLACK);
		button.setToolTipText(tooltip);
		button.setCursor(GuiUtilsExtended.CURSOR_HAND);
		button.setIcon(new ImageIcon(icon));
		if (cell != null) {
			leftScrollPaneContainer.add(button, cell);
		}
		return button;
	}

	/** Transparent icon button of the tree toolbar (no cell: not shown, clicked by menu entries) */
	private JButton treeFlatButton(Icon icon, String tooltip, int maxHeight, String cell) {
		JButton button = new JButton("");
		GuiUtilsExtended.makeTransparentJButton(button);
		button.setMaximumSize(new Dimension(20, maxHeight));
		button.setToolTipText(tooltip);
		button.setCursor(GuiUtilsExtended.CURSOR_HAND);
		button.setIcon(icon);
		if (cell != null) {
			leftScrollPaneContainer.add(button, cell);
		}
		return button;
	}

	/** Font of the tab in front and the icon of the file of every tab */
	private void refreshTabIcons() {
		CustomTabbedEditor tabEditor = getCurrentTabEditor();
		tabEditor.loadedTabObj.textArea.setFont(currentConfiguration.getTextEditorOpt().getFont());
		tabEditor.loadedTabObj.textArea.revalidate();
		tabEditor.loadedTabObj.textArea.repaint();
		List<TabTextEditorObject> tabs = tabEditor.loadedList.getList();
		for (int i = 0; i < tabs.size(); i++) {
			try {
				tabEditor.forceIconToTab(IconsPathConfigurator.getIconByFile(tabs.get(i).loadedFile), i);
			} catch (Exception e) {
				logger.warn("Error trying to set icon to tab number " + i);
			}
		}
	}

	private void initRightPane() {
		if (currentConfiguration.getTextEditorOpt().mapViewActive) {
			rightModulePanel = MapTextAreaPanel.getSingletonLazy(textEditorUtils.getDialogManager());
		} else if (currentConfiguration.getTextEditorOpt().clipboardViewActive) {
			rightModulePanel = ClipboardPanel.getSingletonLazy(textEditorUtils.getDialogManager(false), currentConfiguration);
			((ClipboardPanel)rightModulePanel).selectFromComboClipboards(currentConfiguration.getTextEditorOpt().lastFileOpenedClipboard);
		} else {
			// Default
			rightModulePanel = MapTextAreaPanel.getSingletonLazy(textEditorUtils.getDialogManager());
		}
		rightModuleScrollPane = new JScrollPane(rightModulePanel);

	}

	/**
	 * This method adds handlers to action-related Components (Use this after
	 * initialization)
	 */
	private void addHandlers() {

		// FILE TREE - LOCK/UNLOCK TREE SYNC
		toggleButtonFileTreeLocked.addActionListener(e -> setTreeLocked(!currentConfiguration.getTextEditorOpt().treeLocked));

		// RESYNC TREE WITH CURRENT FILE
		btnResyncTree_nostyle.addActionListener(e -> SwingUtilities.invokeLater(() -> {
			textEditorUtils.reloadTree();
			if (getCurrentTabEditor().loadedTabObj.loadedFile != null) {
				refreshTreeOnCurrentFile();
			}
		}));

		// COLLAPSE TREE
		btnPackTree_nostyle.addActionListener(e -> SwingUtilities.invokeLater(textEditorUtils::collapseTree));

		// FILE TREE DEPTH -- / ++ (only if !workspace selected)
		btnDepthDown_nostyle.addActionListener(e -> SwingUtilities.invokeLater(() -> changeTreeDepth(-1)));
		btnDepthUp_nostyle.addActionListener(e -> SwingUtilities.invokeLater(() -> changeTreeDepth(1)));

		// FILE TREE - WORKSPACE ON/OFF
		toggleButtonFileTreeWorkspace.addActionListener(e -> toggleWorkspaceView());

		// FILE TREE - NEW WORKSPACE
		toggleButtonFileTreeNewWorkspace.addActionListener(e -> {
			File directory = MainGuiGeneralAppStarter.fileDialogHelper.directoRead(mainApplication.getMainFrame(), "Choose a workspace folder to load");
			setWorkspace(directory);
		});

		// left divisor resize
		splitPaneTreeAndVerticalSplit.addPropertyChangeListener(JSplitPane.DIVIDER_LOCATION_PROPERTY, evt -> SwingUtilities.invokeLater(() -> {
			File current = getCurrentTabEditor().loadedTabObj.loadedFile;
			if (subHeaderPanel.btnToggleFileView.isSelected() && (currentConfiguration.getTextEditorOpt().workspaceViewSelected || (current != null && current.exists()))) {
				splitPaneTreeAndVerticalSplit.getLeftComponent().setVisible(true);
				currentConfiguration.getTextEditorOpt().setDividerFileTreePosX(splitPaneTreeAndVerticalSplit.getDividerLocation());
			}
		}));

		// right pane: it keeps its width when the window or the tree change size (resize weight), and opens at the default one.
		// The first layout may come after the request to open it: the width is applied as soon as the pane has a size
		splitPaneTreetabsAndRightToggle.setResizeWeight(1.0);
		splitPaneTreetabsAndRightToggle.addComponentListener(new java.awt.event.ComponentAdapter() {
			@Override
			public void componentResized(ComponentEvent e) {
				if (rightPaneApplyPending && splitPaneTreetabsAndRightToggle.getWidth() > 0) {
					rightPaneApplyPending = false;
					rightPaneResizeOnly();
				}
			}
		});

		splitPaneVerticalAllAndBottomToggle.addPropertyChangeListener(JSplitPane.DIVIDER_LOCATION_PROPERTY,
				evt -> SwingUtilities.invokeLater(textEditorUtils::resizeShellInnerDivider));

		// resizeListener tabListContainer
		parentFrame.addComponentListener(new ComponentAdapter() {
			@Override
			public void componentShown(ComponentEvent e) {
				textEditorUtils.resizeFrameToDefault(mainApplication);
			}

			@Override
			public void componentResized(ComponentEvent e) {
				textEditorUtils.resizeFrameToDefault(mainApplication);
			}

			@Override
			public void componentMoved(ComponentEvent e) {
				textEditorUtils.resizeFrameToDefault(mainApplication);
			}
		});
	}

	private void refreshTreeOnCurrentFile() {
		textEditorUtils.refreshTree(getCurrentTabEditor().loadedTabObj.loadedFile, true);
	}

	/** Lock (the tree stops following the tab in front) or unlock (it follows again, from the current file); remembered */
	public void setTreeLocked(boolean locked) {
		toggleButtonFileTreeLocked.setIcon(new ImageIcon(locked ? IconsPathConfigurator.ICON_PIN_GREEN : IconsPathConfigurator.ICON_UNPIN));
		toggleButtonFileTreeLocked.setBackground(new Color(30, 30, 30));
		currentConfiguration.getTextEditorOpt().setTreeLocked(locked);
		currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "isTreeLocked", locked);
		if (!locked) {
			refreshTreeOnCurrentFile();
		}
		checkIfToEnableTreeNav();
	}

	/** One ancestor level more (+1) or less (-1) shown above the current file; at least 1, never above the root of the disk */
	private void changeTreeDepth(int step) {
		int level = GeneralConfig.DEFAULT_FILE_TREE_ANCESTOR_LEVEL + step;
		if (level < 1) {
			return;
		}
		if (step > 0 && !FileVarious.doesAncestorNlevelsExist(((FileNamed) leftFileTree.getModel().getRoot()).mFile, level)) {
			return;
		}
		try {
			GeneralConfig.DEFAULT_FILE_TREE_ANCESTOR_LEVEL = level;
			refreshTreeOnCurrentFile();
		} catch (Exception e) {
			dialogHelper.warn(I18n.t("app.error_trying_to_set_upper_ancestor"), null);
			logger.error("Error trying to set upper ancestor in file tree :(", e);
		}
	}

	/** The tree shows the workspace folder, or the folders around the current file; the lock is set again after the switch */
	private void toggleWorkspaceView() {
		boolean wasLocked = currentConfiguration.getTextEditorOpt().treeLocked;
		if (wasLocked) {
			setTreeLocked(false);
		}
		boolean workspace = !currentConfiguration.getTextEditorOpt().workspaceViewSelected;
		toggleButtonFileTreeWorkspace.setIcon(new ImageIcon(workspace ? IconsPathConfigurator.ICON_JOB_ON : IconsPathConfigurator.ICON_JOB_OFF));
		currentConfiguration.getTextEditorOpt().setWorkspaceViewSelected(workspace);
		currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "workspaceViewSelected", workspace);
		if (workspace) {
			textEditorUtils.refreshTreeFromWorkspace(new File(currentConfiguration.getTextEditorOpt().defaultWorkspacePath));
		} else {
			refreshTreeOnCurrentFile();
		}
		if (wasLocked) {
			setTreeLocked(true);
		}
		checkIfToEnableTreeNav();
	}

	public ArrayList<String> getLoadedFiles() {
		ArrayList<String> keys = new ArrayList<>();
		for (TabTextEditorObject obj : getCurrentTabEditor().loadedList.getList()) {
			if (obj.loadedFile != null) {
				keys.add(obj.loadedFile.getAbsolutePath());
			}
		}
		return keys;
	}

	public void applyFilesCaretPositionMap() {
		Map<String, String> openedCarets = currentConfiguration.getTextEditorOpt().getOpenedFileListCaretPosition();

		for(TabTextEditorObject obj : tabsOfAllPanels()) {
			if(obj.loadedFile != null && !obj.isLazyPending() &&
					openedCarets != null &&
					!openedCarets.isEmpty() &&
					openedCarets.containsKey(obj.loadedFile.getAbsolutePath())) {

				try {
					obj.textArea.setCaretPosition(Integer.valueOf(openedCarets.get(obj.loadedFile.getAbsolutePath())));
				} catch (Exception e) {
					logger.error("Cannot apply caret position=" + openedCarets.get(obj.loadedFile.getAbsolutePath()) +
							" from configuration for file: " + obj.loadedFile);
				}
			}
		}
	}

	public List<TabTextEditorObject> tabsOfAllPanels() {
		List<TabTextEditorObject> tabs = new ArrayList<>();
		for (CustomTabbedEditor editor : tabbedEditorsList) {
			tabs.addAll(editor.loadedList.getList());
		}
		return tabs;
	}

	public Map<String, String> updateOpenedFilesCaretPositionMap(boolean writeToConfigFile){

		ArrayList<String> caretPositions = new ArrayList<>();
		ArrayList<String> keys = new ArrayList<>();

		for(TabTextEditorObject obj : tabsOfAllPanels()) {
			String key = null;
			String val = null;
			try {
				key = obj.loadedFile.getAbsolutePath();
				// a tab never shown in this session has no caret yet: it keeps the one saved before
				val = obj.isLazyPending() ? currentConfiguration.getTextEditorOpt().getOpenedFileListCaretPosition().get(key)
						: String.valueOf(obj.textArea.getCaretPosition());
				if (val == null) {
					val = "";
				}
			} catch(Exception e) {
				val = "";
			}

			if(!StringWorker.isEmpty(key)) {
				keys.add(key);
				caretPositions.add(val);
			}
		}

		Map<String, String> openedFiles = INItializerParent.getMapFromKeyList(keys, caretPositions, "");
		currentConfiguration.getTextEditorOpt().setOpenedFileListCaretPosition(openedFiles);

		if(writeToConfigFile) {
			Map<String, String> toWrite = new java.util.HashMap<>(openedFiles);
			toWrite.keySet().removeIf(path -> GeneralConfig.isTempDecrypted(new File(path)));
			currentConfiguration.writeSingleValue(
					INItializer.TEXT_EDITOR_OPT,
					"openedFileListCaretPosition",
					INItializerParent.mapToString(toWrite)
				);
		}

		return openedFiles;
	}

	// the right pane width is not stored: see rightPaneResizeOnly

	/** Mini toolbar: shows or hides the filter bar of the tree (closing it drops its filter) */
	private void toggleTreeFilter() {
		if (treeFilterPanel.isOpen()) {
			treeFilterPanel.close();
		} else {
			treeFilterPanel.open();
		}
	}

	private static void showUnder(JButton button, JPopupMenu popup) {
		popup.show(button, 0, button.getHeight());
	}

	/** Menu entry that clicks a button which is not shown: same icon, hint and enabled state */
	private static JMenuItem clickItem(String text, JButton button) {
		JMenuItem item = new JMenuItem(text, button.getIcon());
		item.setToolTipText(button.getToolTipText());
		item.setEnabled(button.isEnabled());
		item.addActionListener(e -> button.doClick(0));
		return item;
	}

	/** Workspace view on/off, folder choice and the last workspaces (the same as the File menu, the loaded one marked) */
	private JPopupMenu workspaceMenu() {
		JPopupMenu popup = new JPopupMenu();
		JCheckBoxMenuItem view = new JCheckBoxMenuItem(I18n.t("tree.workspace_view"), currentConfiguration.getTextEditorOpt().workspaceViewSelected);
		view.setToolTipText(toggleButtonFileTreeWorkspace.getToolTipText());
		view.setEnabled(toggleButtonFileTreeWorkspace.isEnabled());
		view.addActionListener(e -> toggleButtonFileTreeWorkspace.doClick(0));
		popup.add(view);
		popup.add(clickItem(I18n.t("tree.workspace_choose"), toggleButtonFileTreeNewWorkspace));
		popup.addSeparator();

		File loaded = new File(currentConfiguration.getTextEditorOpt().defaultWorkspacePath);
		LimitedConcurrentList<FileNamed> favourites = currentConfiguration.getTextEditorOpt().favouriteWorkspaces;
		FileNamed starred = null;
		for (FileNamed item : favourites.getList()) {
			starred = item.mFile != null && sameFolder(item.mFile, loaded) ? item : starred;
		}
		final FileNamed marked = starred;
		JCheckBoxMenuItem star = new JCheckBoxMenuItem(I18n.t("tree.workspace_favourite"), marked != null);
		star.addActionListener(e -> {
			if (marked != null) {
				favourites.getList().remove(marked);
			} else {
				favourites.addLast(new FileNamed(loaded));
			}
			currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "favouriteWorkspaces", favourites.toQuotedString(">"));
		});
		popup.add(star);
		popup.addSeparator();

		ButtonGroup group = new ButtonGroup();
		if (addWorkspaces(popup, group, "tree.favourite_workspaces", favourites, loaded)) {
			popup.addSeparator();
		}
		if (!addWorkspaces(popup, group, "tree.recent_workspaces", currentConfiguration.getTextEditorOpt().lastSelectedWorkspaces, loaded)) {
			JMenuItem none = new JMenuItem(I18n.t("tree.recent_workspaces_none"));
			none.setEnabled(false);
			popup.add(none);
		}
		return popup;
	}

	/** A title and the folders of the list, the loaded one marked; false when there are none */
	private boolean addWorkspaces(JPopupMenu popup, ButtonGroup group, String title, LimitedConcurrentList<FileNamed> list, File loaded) {
		boolean any = false;
		for (FileNamed item : list.getList().toArray(new FileNamed[0])) {
			if (item.mFile == null || item.mFile.getPath().isEmpty()) {
				continue;
			}
			if (!any) {
				JMenuItem header = new JMenuItem(I18n.t(title));
				header.setEnabled(false);
				popup.add(header);
				any = true;
			}
			JRadioButtonMenuItem entry = new JRadioButtonMenuItem(item.mFile.getAbsolutePath(), sameFolder(item.mFile, loaded));
			entry.setToolTipText(I18n.t("tree.recent_workspaces_tip"));
			group.add(entry);
			entry.addActionListener(e -> openRecentWorkspace(item));
			popup.add(entry);
		}
		return any;
	}

	private JPopupMenu sortMenu() {
		JPopupMenu popup = new JPopupMenu();
		ButtonGroup group = new ButtonGroup();
		for (FileTreeSort sort : FileTreeSort.values()) {
			JRadioButtonMenuItem entry = new JRadioButtonMenuItem(I18n.t("tree.sort_" + sort.name().toLowerCase(Locale.ROOT)),
					sort == currentConfiguration.getTextEditorOpt().fileTreeSort);
			group.add(entry);
			entry.addActionListener(e -> setFileTreeSort(sort));
			popup.add(entry);
		}
		return popup;
	}

	private JPopupMenu viewMenu() {
		JPopupMenu popup = new JPopupMenu();
		popup.add(clickItem(I18n.t("tree.view_resync"), btnResyncTree_nostyle));
		popup.add(clickItem(I18n.t("tree.view_collapse"), btnPackTree_nostyle));
		popup.addSeparator();
		popup.add(clickItem(I18n.t("tree.view_depth_up"), btnDepthUp_nostyle));
		popup.add(clickItem(I18n.t("tree.view_depth_down"), btnDepthDown_nostyle));
		return popup;
	}

	/** Order of the file tree; remembered */
	public void setFileTreeSort(FileTreeSort sort) {
		currentConfiguration.getTextEditorOpt().fileTreeSort = sort;
		currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "fileTreeSort", sort.name());
		textEditorUtils.reloadTree();
	}

	/** Same recovery as the File menu: an existing folder is loaded; a missing one is reported and removed from the list, unless its disk is away */
	private void openRecentWorkspace(FileNamed item) {
		File folder = item.mFile;
		if (folder == null || sameFolder(folder, new File(currentConfiguration.getTextEditorOpt().defaultWorkspacePath))) {
			return;
		}
		logger.info("Recent workspace picked: " + folder.getAbsolutePath());
		File found = DriveFinder.find(folder);
		if (found != null && found.isDirectory()) {
			setWorkspace(found);
			return;
		}
		if (DriveFinder.isAway(folder)) {
			MainGUI.dialogHelper.error(I18n.fmt("tree.disk_away", folder.getAbsolutePath()), I18n.t("tree.workspace_menu_tip"));
			return;
		}
		MainGUI.dialogHelper.error(I18n.t("app.file_does_not_exist_anymore"), I18n.t("common.file_does_not_exist"));
		currentConfiguration.getTextEditorOpt().lastSelectedWorkspaces.removeAllOccurrencesByEquals(item);
		if (mainApplication.menu != null) { // it writes the list too
			mainApplication.menu.updateLastOpenedWorkspaces(currentConfiguration.getTextEditorOpt().lastSelectedWorkspaces);
		}
		// a favourite can be removed only while it is the one loaded: without its folder it would stay for ever
		LimitedConcurrentList<FileNamed> favourites = currentConfiguration.getTextEditorOpt().favouriteWorkspaces;
		if (favourites.getList().remove(item)) {
			currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "favouriteWorkspaces", favourites.toQuotedString(">"));
		}
	}

	private static boolean sameFolder(File a, File b) {
		try {
			return a.getCanonicalFile().equals(b.getCanonicalFile());
		} catch (IOException e) {
			return a.getAbsoluteFile().equals(b.getAbsoluteFile());
		}
	}

	public boolean setWorkspace(File directory) {
		if(directory != null && directory.exists() && directory.isDirectory()) {

			try {
				currentConfiguration.getTextEditorOpt().defaultWorkspacePath = directory.getCanonicalPath();
				currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "defaultWorspaceLocation", directory.getCanonicalPath());
				logger.info("Loaded new workspace: "+directory.getAbsolutePath());

				// to enable first time if it was disabled by default protection dir null
				toggleButtonFileTreeWorkspace.setEnabled(true);

			} catch (IOException e1) {
				currentConfiguration.getTextEditorOpt().defaultWorkspacePath = directory.getAbsolutePath();
				logger.warn("Loaded new workspace [Error parsing canonical path, using asolute]: "+directory.getAbsolutePath(), e1);
			}

			// REFRESH
			textEditorUtils.refreshTreeFromWorkspace(directory);
			currentConfiguration.getTextEditorOpt().addFileToTopLimitedList(directory, currentConfiguration.getTextEditorOpt().lastSelectedWorkspaces, "lastSelectedWorkspaces");
			if(mainApplication.menu != null) // still being built: it reads the list by itself
				mainApplication.menu.updateLastOpenedWorkspaces(currentConfiguration.getTextEditorOpt().lastSelectedWorkspaces);

			if(!currentConfiguration.getTextEditorOpt().workspaceViewSelected)
				toggleButtonFileTreeWorkspace.doClick(0);

			return true;
		}

		return false;
	}

	/** {@link #askSave(CustomTabbedEditor, int)} for a tab of the active panel */
	public boolean askSave(int index) {
		return askSave(getCurrentTabEditor(), index);
	}

	/**
	 * Before a tab is closed: true to go on (nothing to save, saved, or changes discarded), false to keep it (cancel, or the save
	 * did not happen). The tab may not be the one in front (close all, second panel): it comes in front before it is saved.
	 */
	public boolean askSave(CustomTabbedEditor editor, int index) {
		TabTextEditorObject tab = editor.loadedList.getList().get(index);

		// integrated viewer: it asks by itself about its own unsaved work
		if (tab.isEmbeddedViewer()) {
			return tab.viewer.confirmClose(editor.mainTabList);
		}
		if (!tab.unsaved) {
			return true;
		}
		int answer = dialogHelper.yesNoOrCanc(I18n.fmt("editor.save_named_q", nameOf(editor, index)), I18n.t("app.do_you_want_to_save_current"));
		if (answer == JOptionHelperExtended.NO) {
			return true;
		}
		if (answer != JOptionHelperExtended.OK) {
			return false;
		}
		bringToFront(editor, tab);
		if (tab.loadedFile != null) {
			subHeaderPanel.btnSaveTextFile.doClick(0);
		} else {
			subHeaderPanel.btnSaveTextFileAs.doClick(0);
		}
		return !tab.unsaved;
	}

	/** As the user sees it in the tab */
	private static String nameOf(CustomTabbedEditor editor, int index) {
		File file = editor.loadedList.getList().get(index).loadedFile;
		return file != null ? file.getName() : editor.mainTabList.getTitleAt(index);
	}

	/** The save buttons work on the tab in front of the active panel */
	private void bringToFront(CustomTabbedEditor editor, TabTextEditorObject tab) {
		int panel = tabbedEditorsList.indexOf(editor);
		if (panel >= 0) {
			currentTabbedEditorSelected = panel;
		}
		int index = editor.indexOfTab(tab);
		if (index >= 0 && editor.mainTabList.getSelectedIndex() != index) {
			editor.mainTabList.setSelectedIndex(index);
		}
		// the tab switch sets it, but not while the refresh is off (start-up)
		editor.loadedTabObj = tab;
	}

	/** Format (toolbar button, Ctrl+Shift+F): indentation and spaces of the selected lines, or of the whole text */
	public void formatCurrentText() {
		final TabTextEditorObject tab = getCurrentTabEditor().loadedTabObj;
		if (tab == null || tab.isEmbeddedViewer() || !tab.textArea.isEditable()) {
			return;
		}
		SwingUtilities.invokeLater(() -> {
			boolean selection = tab.textArea.getSelectionStart() != tab.textArea.getSelectionEnd();
			if (EditorFormatter.format(tab.textArea, CURRENT_EXT_OUT, currentConfiguration.getTextEditorOpt().tabSize)) {
				textEditorUtils.refreshMessageAndTabTooltip("[Formatted]");
			}
			if (!selection && DataCheck.supports(CURRENT_EXT_OUT)) {
				showProblem(tab, DataCheck.check(tab.textArea.getText(), CURRENT_EXT_OUT)); // why it did not become what was expected
			}
		});
	}

	/** True when the text in front is JSON or XML: it can be checked and minified */
	public boolean isDataFile() {
		TabTextEditorObject tab = getCurrentTabEditor().loadedTabObj;
		return tab != null && !tab.isEmbeddedViewer() && DataCheck.supports(CURRENT_EXT_OUT);
	}

	/** "Check JSON / XML": valid, or the caret on the first error with the reason */
	public void checkCurrentData() {
		screept.gui.hints.HintCenter.used("data.check");
		TabTextEditorObject tab = getCurrentTabEditor().loadedTabObj;
		if (isDataFile() && !showProblem(tab, DataCheck.check(tab.textArea.getText(), CURRENT_EXT_OUT))) {
			EditorHint.show(tab.textArea, I18n.t("datacheck.valid"));
			textEditorUtils.successAdvice(I18n.t("datacheck.valid"));
		}
	}

	/** "Minify JSON / XML": the whole text without the spaces that mean nothing, in one undo step */
	public void minifyCurrentData() {
		screept.gui.hints.HintCenter.used("data.check");
		TabTextEditorObject tab = getCurrentTabEditor().loadedTabObj;
		if (!isDataFile() || !tab.textArea.isEditable()) {
			return;
		}
		String text = tab.textArea.getText();
		if (showProblem(tab, DataCheck.check(text, CURRENT_EXT_OUT))) {
			return;
		}
		String small = DataCheck.minify(text, CURRENT_EXT_OUT);
		if (small == null) {
			EditorHint.show(tab.textArea, I18n.t("datacheck.cannot_minify"), PROBLEM_SHOWN_MS);
		} else if (!small.equals(text)) {
			tab.textArea.replaceRange(small, 0, text.length());
			tab.textArea.setCaretPosition(0);
		}
	}

	private static final int PROBLEM_SHOWN_MS = 6000;

	/** @return true if there is a problem: the caret goes there and the reason stays on screen for some seconds */
	private boolean showProblem(TabTextEditorObject tab, DataCheck.Problem problem) {
		if (problem == null) {
			return false;
		}
		tab.textArea.setCaretPosition(Math.min(problem.offset, tab.textArea.getDocument().getLength()));
		EditorHint.show(tab.textArea, problem.toString(), PROBLEM_SHOWN_MS);
		textEditorUtils.errorAdvice(problem.toString());
		return true;
	}

	public void initGuiFromConfig(boolean refreshGuiStyle, boolean refreshTheme) {
		final TabTextEditorObject loadedTabObj = getCurrentTabEditor().loadedTabObj;
		final TextEditorOption txtOptions = currentConfiguration.getTextEditorOpt();
		// TEXT AREA
		headerPanel.checkBoxInlineTabs.setSelected(txtOptions.isInlinedTabs());
		headerPanel.doInlinedCheck();
		headerPanel.chkCutWordsTo.setSelected(txtOptions.isBreaklineActive());
		getCurrentTabEditor().loadedTabObj.textArea.setLineWrap(txtOptions.isBreaklineActive());
		leftScrollPaneContainer.setBackground(txtOptions.filePanelBackCol);
		leftFileTree.setBackground(txtOptions.filePanelBackCol);
		treeFilterPanel.applyColors(txtOptions.filePanelBackCol);

		// UPDATE DETAIL
		loadedTabObj.updateTextAreaPreferences(currentConfiguration);
		loadedTabObj.textArea.setLocale(currentConfiguration.getGenOpt().getLocale());

		// TREE LOCKED
		if (txtOptions.treeLocked) {
			toggleButtonFileTreeLocked.setIcon(new ImageIcon(IconsPathConfigurator.ICON_PIN_GREEN));
		}else {
			toggleButtonFileTreeLocked.setIcon(new ImageIcon(IconsPathConfigurator.ICON_UNPIN));
		}

		// WORKSPACE VIEW ACTIVE ON/OFF
		if (txtOptions.workspaceViewSelected) {
			toggleButtonFileTreeWorkspace.setIcon(new ImageIcon(IconsPathConfigurator.ICON_JOB_ON));
		}else {
			toggleButtonFileTreeWorkspace.setIcon(new ImageIcon(IconsPathConfigurator.ICON_JOB_OFF));
		}

		try {
			// this runs at every change of tab, and a new look puts the strip back to its start: the tab just chosen went out of sight
			if (refreshGuiStyle || !(getCurrentTabEditor().mainTabList.getUI() instanceof CustomTabbedPaneUI_v1)) {
				getCurrentTabEditor().mainTabList.setUI(new CustomTabbedPaneUI_v1(null, null, null, getCurrentTabEditor().mainTabList, TabUtils.TAB_BUTTON_CLOSE_ORDER));
			}
		} catch (Exception e1) {
			logger.warn("{}", e1);
		}

		if (refreshGuiStyle) {
			textEditorUtils.updateGuiLafWindows(currentTextEditor);// was causing temporization bug cause of invokelater;
		}

		DataParser.setActive(txtOptions.checkDataFiles);

		fileTreeShowOrHide(txtOptions);

		rightPaneShowOrHide(false);

		structurePane.onTab(loadedTabObj);

		subHeaderPanel.initGuiFromConfig(refreshTheme);

		// SPELL CHECKER ON/OFF
		loadedTabObj.applySpellChecker(txtOptions.spellChecker, txtOptions.prefDictspellChecker);

		// Text area colors and sync tree to current file
		SwingUtilities.invokeLater(() -> {

			GUIStyleSettingsExtended.applyNimbusSize(loadedTabObj.currentScrollPane, currentConfiguration.getGuiOpt().nimbusSize);
			loadedTabObj.textArea.setFont(txtOptions.getFont());
			RsyntaxUtils.fitLineNumbers(loadedTabObj.textArea);

			if (isPreloading) {

				if (!currentConfiguration.getTextEditorOpt().isTreeLocked() && txtOptions.selectedTheme.equals(Themes.NONE.defaultPath)) {
					loadedTabObj.textArea.setBackground(txtOptions.getBackCol());
					RsyntaxUtils.setBackground(loadedTabObj.textArea, txtOptions.backCol);
					loadedTabObj.textArea.setForeground(txtOptions.getForeCol());
					RsyntaxUtils.setForeground(loadedTabObj.textArea, txtOptions.foreCol);
				}

				try {
					TreeUtils.selectFileInNamedFileTree(AppContext.live().textEditor().getCurrentTabEditor().loadedTabObj.loadedFile, AppContext.live().textEditor().leftFileTree, true);
				} catch (Exception e) {
					logger.warn("!!! Error trying to sync current file at start into JTree");
				}
				textEditorUtils.updateBottomDividerLocation();
			}
		});

	}

	public void fileTreeShowOrHide(TextEditorOption txtOptions) {
		subHeaderPanel.btnToggleFileView.setSelected(txtOptions.fileTreeActive);
		if (txtOptions.fileTreeActive) {
			if (getCurrentTabEditor().loadedTabObj.loadedFile == null && !txtOptions.treeLocked) {
				splitPaneTreeAndVerticalSplit.getLeftComponent().setVisible(false);
				splitPaneTreeAndVerticalSplit.setDividerLocation(1);
			}
			splitPaneTreeAndVerticalSplit.getLeftComponent().setVisible(true);
			splitPaneTreeAndVerticalSplit.setDividerLocation(currentConfiguration.getTextEditorOpt().dividerFileTreePosX);
			subHeaderPanel.btnToggleFileView.setBackground(GeneralConfig.BUTTON_BCKG_COLOR_TXT_EDITOR_DARKER);
		} else {
			splitPaneTreeAndVerticalSplit.getLeftComponent().setVisible(false);
			splitPaneTreeAndVerticalSplit.setDividerLocation(1);
			subHeaderPanel.btnToggleFileView.setBackground(GeneralConfig.BUTTON_BCKG_COLOR_TXT_EDITOR);
		}

		textEditorUtils.resetDividerColor();
		textEditorUtils.checkRightVisibleIfEnabled();
//		GUIStyleSettings.applyNimbusSize(0);
	}

	public void toggleMaximizedTextArea() {
		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				if (isTextAreaMaximized()) {
					structurePane.setSuspended(false);

					if (preMaximizationBackupRight != null) {
						preMaximizationBackupRight.doClick(0);
						preMaximizationBackupRight = null;
					}

					if (preMaximizationBackupLeft != null) {
						preMaximizationBackupLeft.doClick(0);
						preMaximizationBackupLeft = null;
					}

					textEditorUtils.setBottomDividerActive(true, true);
					textEditorUtils.checkRightVisibleIfEnabled();
				} else {
					textEditorUtils.setBottomDividerActive(false, true);
					hideLeftPane();
					hideRightPane();
					structurePane.setSuspended(true);
				}
			}
		});
	}

	public boolean isTextAreaMaximized() {
		return !isLeftPaneVisible() && !isRightPaneVisible() && !textEditorUtils.isBottomDividerActive() && !structurePane.isShown();
	}

	public boolean isLeftPaneVisible() {
		return currentConfiguration.getTextEditorOpt().fileTreeActive;
	}

	public boolean isRightPaneVisible() {
		return currentConfiguration.getTextEditorOpt().mapViewActive ||
				currentConfiguration.getTextEditorOpt().clipboardViewActive;
	}

	public void hideLeftPane() {
		if (currentConfiguration.getTextEditorOpt().fileTreeActive) {
			subHeaderPanel.btnToggleFileView.doClick(0);
			preMaximizationBackupLeft = subHeaderPanel.btnToggleFileView;
		}
	}

	public void hideRightPane() {
		if (currentConfiguration.getTextEditorOpt().mapViewActive) {
			subHeaderPanel.toggleBtnMap.doClick(0);
			preMaximizationBackupRight = subHeaderPanel.toggleBtnMap;
		} else if (currentConfiguration.getTextEditorOpt().clipboardViewActive) {
			subHeaderPanel.toggleBtnClipboard.doClick(0);
			preMaximizationBackupRight = subHeaderPanel.toggleBtnClipboard;
		}
	}

	public void rightPaneShowOrHide(boolean writeConfig) {

		TextEditorOption txtOptions = currentConfiguration.getTextEditorOpt();

		// avoid useless operations at start
		if(isPreloading) {return;}

		// one panel for two buttons: the other one goes off
		subHeaderPanel.toggleBtnMap.setSelected(txtOptions.mapViewActive);
		subHeaderPanel.toggleBtnClipboard.setSelected(txtOptions.clipboardViewActive);

		rightPaneResizeOnly();

		// Gui stuff to invoke later: avoids conflict with dispatch thread
		SwingUtilities.invokeLater(() -> {

			if (writeConfig) {
				// SAVE CONFIGURATION - CURRENT VIEW ACTIVE (if opened)
				currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "mapViewActive", txtOptions.mapViewActive);
				currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "clipboardViewActive", txtOptions.clipboardViewActive);
			}

			textEditorUtils.resetDividerColor();

			currentTextEditor.rightModuleScrollPane.setBackground(currentConfiguration.getTextEditorOpt().getFilePanelBackCol());
			currentTextEditor.splitPaneTreetabsAndRightToggle.setBackground(currentConfiguration.getTextEditorOpt().getFilePanelBackCol());
			currentTextEditor.splitPaneTreetabsAndRightToggle.getRightComponent().setBackground(currentConfiguration.getTextEditorOpt().getFilePanelBackCol());
			if(txtOptions.mapViewActive && textEditorUtils.getTypeOfRightPanel().equals(PanelType.MAP_TXTAREA)) {
				MapTextAreaPanel.getSingletonLazy(textEditorUtils.getDialogManager()).getTxtAreaMiniMap().requestFocus();
			}

			if(!txtOptions.mapViewActive && !txtOptions.clipboardViewActive) {
				GuiUtils.giveFocusToComponent(getCurrentTabEditor().loadedTabObj.textArea);
			}

			currentTextEditor.rightModuleScrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
			currentTextEditor.rightModuleScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
			GUIStyleSettingsExtended.applyNimbusSize(null, currentConfiguration.getGuiOpt().nimbusSize);

			textEditorUtils.syncMiniTextAreaContent();
		});
	}

	public void rightPaneResizeOnly() {

		TextEditorOption txtOptions = currentConfiguration.getTextEditorOpt();

		if (txtOptions.clipboardViewActive || txtOptions.mapViewActive) {


			// always opens at the default distance from the right edge (what the user dragged is not kept)
			splitPaneTreetabsAndRightToggle.getRightComponent().setVisible(true);
			if (rightPaneOpened) {
				return;
			}
			int splitWidth = splitPaneTreetabsAndRightToggle.getWidth();
			if (splitWidth <= 0) {
				rightPaneApplyPending = true;
			} else {
				rightPaneOpened = true;
				int rightWidth = com.formdev.flatlaf.util.UIScale.scale(
						textEditorUtils.getTypeOfRightPanel().equals(PanelType.CLIPBOARD_PANEL) ? RIGHT_PANE_WIDTH_CLIPBOARD : RIGHT_PANE_WIDTH_MAP);
				rightWidth = Math.min(rightWidth, splitWidth / 2);
				splitPaneTreetabsAndRightToggle.setDividerLocation(splitWidth - rightWidth - splitPaneTreetabsAndRightToggle.getDividerSize());
			}

		} else {
			// HIDE PANEL
			rightPaneApplyPending = false;
			rightPaneOpened = false;
			splitPaneTreetabsAndRightToggle.getRightComponent().setVisible(false);
			splitPaneTreetabsAndRightToggle.setDividerLocation(Math.max(splitPaneTreetabsAndRightToggle.getWidth(), parentFrame.getWidth()));
			subHeaderPanel.toggleBtnClipboard.setBackground(GeneralConfig.BUTTON_BCKG_COLOR_TXT_EDITOR);
			subHeaderPanel.toggleBtnMap.setBackground(GeneralConfig.BUTTON_BCKG_COLOR_TXT_EDITOR);
		}

	}

	public boolean isRightPaneOn() {
		TextEditorOption txtOptions = currentConfiguration.getTextEditorOpt();
		return (txtOptions.isMapViewActive() || txtOptions.isClipboardViewActive());
	}

	/**
	 * Checks if navigation in jtree is ON, and in that case updates the enabled navigation buttons
	 */
	private void checkIfToEnableTreeNav() {
		if(currentConfiguration.getTextEditorOpt().workspaceViewSelected) {
			String disabledTooltip = "Cannot change tree depth when workspace view is selected!";
			btnDepthUp_nostyle.setEnabled(false);
			btnDepthUp_nostyle.setToolTipText(disabledTooltip);
			btnDepthDown_nostyle.setEnabled(false);
			btnDepthDown_nostyle.setToolTipText(disabledTooltip);
		}else {
			btnDepthUp_nostyle.setEnabled(true);
			btnDepthUp_nostyle.setToolTipText(TextEditTooltips.tooltipDepthTreeUp);
			btnDepthDown_nostyle.setEnabled(true);
			btnDepthDown_nostyle.setToolTipText(TextEditTooltips.tooltipDepthTreeDown);
		}
	}

	/** A file given on the command line opens only if it exists and is not too big (size first: counting lines reads it all) */
	private boolean validateFile(File toLoadFile) {
		return toLoadFile != null && toLoadFile.exists()
				&& toLoadFile.length() / 1024 <= GeneralConfig.MAX_FILE_SIZE_TXT_EDITOR_KB
				&& !FileWorker.checkIfHasMoreThanNLines(toLoadFile, GeneralConfig.MAX_TEXT_EDITOR_SAFE_LINES);
	}

	// ------------------------------------------------------------------ workspace and files on a disk that comes later

	private static final int DISK_CHECK_MS = 3000;
	/** Files of the last session whose disk is not there yet */
	private final List<String> awayFiles = new java.util.concurrent.CopyOnWriteArrayList<String>();
	/** Files of the last session that did not open (encrypted, an error): kept in the list for the next start */
	private final List<String> failedFiles = new java.util.concurrent.CopyOnWriteArrayList<String>();
	/** Of the files above, the ones of the second panel */
	private final java.util.Set<String> ofSecondPanel = new java.util.HashSet<String>();
	private Thread diskWaiter;

	/** Files of the last session still waiting for their disk */
	public List<String> awayFiles() {
		return new ArrayList<String>(awayFiles);
	}

	/** A file of the last session that could not be opened now: it stays in the list of the open files */
	public void keepForLater(File file, boolean secondPanel) {
		String path = file.getAbsolutePath();
		List<String> target = DriveFinder.isAway(file) ? awayFiles : failedFiles;
		if (!target.contains(path)) {
			target.add(path);
		}
		if (secondPanel) {
			ofSecondPanel.add(path);
		}
	}

	/** Opened by the user: from now on it is a tab like the others, and leaves the list when it is closed */
	public void openedByUser(File file) {
		failedFiles.removeIf(path -> new File(path).equals(file));
	}

	/** Adds to the files open in the two panels the ones of the last session that are not open. Only names in memory: the disk can be slow */
	public void addKeptForLater(List<String> first, List<String> second) {
		tabsOfAllPanels().forEach(tab -> openedByUser(tab.loadedFile)); // also what opened in a viewer
		List<String> kept = awayFiles();
		kept.addAll(failedFiles);
		for (String path : kept) {
			if (!first.contains(path) && !second.contains(path)) {
				(ofSecondPanel.contains(path) ? second : first).add(path);
			}
		}
	}

	/** The disk of the workspace may have another letter now: the new place is saved */
	private void findWorkspaceAgain() {
		File saved = new File(currentConfiguration.getTextEditorOpt().defaultWorkspacePath);
		File found = DriveFinder.find(saved);
		if (found != null && !found.equals(saved)) {
			logger.info("The workspace moved with its disk: " + saved + " -> " + found);
			currentConfiguration.getTextEditorOpt().defaultWorkspacePath = found.getAbsolutePath();
			currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "defaultWorspaceLocation", found.getAbsolutePath());
		}
	}

	/** Looks every few seconds, in the background, for the workspace and the files whose disk is missing, and opens them when it is back */
	public void waitForDisk() {
		File workspace = new File(currentConfiguration.getTextEditorOpt().defaultWorkspacePath);
		if (DriveFinder.isAway(workspace)) {
			dynLblCurrentDir.setText(I18n.t("tree.waiting_disk"));
			dynLblCurrentDir.setToolTipText(I18n.fmt("tree.disk_away", workspace.getAbsolutePath()));
		}
		if (diskWaiter != null && diskWaiter.isAlive()) {
			return;
		}
		diskWaiter = new Thread(() -> {
			try {
				boolean waiting = true;
				while (waiting) {
					Thread.sleep(DISK_CHECK_MS);
					String path = currentConfiguration.getTextEditorOpt().defaultWorkspacePath;
					File saved = new File(path);
					File found = DriveFinder.isAway(saved) || !saved.exists() ? DriveFinder.find(saved) : null;
					List<String> back = new ArrayList<String>();
					List<String> still = awayFiles();
					for (String file : still) {
						if (DriveFinder.find(new File(file)) != null) {
							back.add(file);
						}
					}
					boolean shown = saved.exists();
					SwingUtilities.invokeLater(() -> diskIsBack(path, shown ? saved : found, back));
					waiting = back.size() < still.size() || !shown && found == null && DriveFinder.isAway(saved);
				}
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}, "TextEditor-diskWaiter");
		diskWaiter.setDaemon(true);
		diskWaiter.start();
	}

	/** The tree shows the workspace again, unless another one was chosen meanwhile; the files come back as tabs, without taking the front */
	void diskIsBack(String askedFor, File workspace, List<String> files) {
		if (workspace != null && askedFor.equals(currentConfiguration.getTextEditorOpt().defaultWorkspacePath)
				&& I18n.t("tree.waiting_disk").equals(dynLblCurrentDir.getText())) {
			dynLblCurrentDir.setText("");
			setWorkspace(workspace);
		}
		for (String path : files) {
			File file = awayFiles.remove(path) ? DriveFinder.find(new File(path)) : null;
			boolean second = ofSecondPanel.contains(path);
			CustomTabbedEditor editor = tabbedEditorsList.get(second && tabbedEditorsList.size() > 1 ? 1 : 0);
			if (file != null && !editor.isOpenInAnotherTab(null, file) && editor.addLazyTab(file, editor.viewerAtStart(file)) == null) {
				keepForLater(file, second);
			}
		}
	}

	/** The file of the last session that is shown first: the selected one if it is still open, else the last one that exists */
	private static String pickFrontTab(List<String> openedFiles, String selectedAtStart) {
		String last = null;
		if (openedFiles != null) {
			for (String path : openedFiles) {
				if (DriveFinder.find(new File(path)) != null) {
					if (path.equals(selectedAtStart)) {
						return path;
					}
					last = path;
				}
			}
		}
		return last;
	}

	private void loadOpenedFilesAtStart() {

		final CustomTabbedEditor currentTabbedEditor = getCurrentTabEditor();

		currentTabbedEditor.loadedTabObj.textArea.setCursor(GuiUtilsExtended.CURSOR_WAIT);

		boolean loadedAlmostOne = false;
		currentTabbedEditor.alreadyLoading = true;
		List<String> toRemove = new ArrayList<>();
		final long restoreStart = System.currentTimeMillis();
		int lazyTabs = 0;

		// only the tab that comes in front is loaded now: the others are added empty and read their file (or open their viewer)
		// when they are first shown, so the start does not depend on how many files were open
		currentTabbedEditor.lazyLoadDeferred = true;
		final boolean lazyLoading = currentConfiguration.getTextEditorOpt().lazyTabLoading;
		String frontPath = pickFrontTab(currentConfiguration.getTextEditorOpt().getOpenedFileList(), currentConfiguration.getTextEditorOpt().selectedAtStart);

		// Load previous opened files
		if (currentConfiguration.getTextEditorOpt().getOpenedFileList() != null
				&& currentConfiguration.getTextEditorOpt().getOpenedFileList().size() != 0) {

			// a copy: while a question is open (big file) another window of ScreepT can send files here
			// each file once: open both as text and in a viewer, it would come back in two equal tabs
			for (String pathToOpen : new LinkedHashSet<>(currentConfiguration.getTextEditorOpt().getOpenedFileList())) {
				try {
					File toLoadFile = DriveFinder.find(new File(pathToOpen));
					if (toLoadFile == null) {
						if (DriveFinder.isAway(new File(pathToOpen))) {
							awayFiles.add(pathToOpen);
						}
					} else if (toLoadFile.isFile()) {
						if (lazyLoading && !pathToOpen.equals(frontPath)) {
							if (currentTabbedEditor.addLazyTab(toLoadFile, currentTabbedEditor.viewerAtStart(toLoadFile)) != null) {
								lazyTabs++;
								loadedAlmostOne = true;
							} else {
								keepForLater(toLoadFile, false);
							}
							continue;
						}
						// files with an associated viewer (image studio, LogSearch, HTML, plugins...) come back in it
						if(currentTabbedEditor.restoreViewerTab(toLoadFile)) {
							loadedAlmostOne = true;
							continue;
						}
						if(!currentTabbedEditor.validateFileToOpen(toLoadFile, true)) {
							toRemove.add(pathToOpen);
							continue;
						}

						if (currentTabbedEditor.addTab(toLoadFile) == null) {
							keepForLater(toLoadFile, false);
							continue;
						}
						currentConfiguration.getTextEditorOpt().addFileToTopLimitedList(toLoadFile, currentConfiguration.getTextEditorOpt().lastOpenedFiles, "lastOpenedFiles");
						if (!loadedAlmostOne)
							loadedAlmostOne = true;
					}
				} catch (RuntimeException | OutOfMemoryError e) {
					logger.error("Cannot open again " + pathToOpen, e); // the others, and the window, must come anyway
					if (pathToOpen != null) {
						keepForLater(new File(pathToOpen), false);
					}
				}
			}

			for(String toRemoStr : toRemove) {
				currentConfiguration.getTextEditorOpt().getOpenedFileList().remove(toRemoStr);
			}
		}

		for(String tempFilePath : new ArrayList<>(currentConfiguration.getTextEditorOpt().getOpenedTempFileList())) {
			try {
				File temp = FileVarious.getCanonicalFileSafe(tempFilePath);
				if (temp.isFile()) { // an empty line in the list is the folder in use
					if(!currentTabbedEditor.validateFileToOpen(temp)) {
						continue;
					}

					// read first: a tab without its text would write over the draft, that stays in the list
					DiskStamp stamp = DiskStamp.ofAnySize(temp); // before the text: what another ScreepT writes meanwhile is seen as a change
					String text = DraftFiles.read(temp);
					TabTextEditorObject obj = currentTabbedEditor.addTab(null);
					obj.textArea.append(StringWorker.normalizeStringToEol(text, EOL.LF)); // only \n in the document, see CustomTabbedEditor.readFileIntoTab
					obj.textArea.setCaretPosition(0);
					obj.tempFile = temp;
					obj.tempFileStamp = stamp;
					obj.unsaved = true;
					loadedAlmostOne = true;
				}
			} catch (IOException | RuntimeException | OutOfMemoryError e) {
				logger.error("Cannot open again " + tempFilePath, e);
			}
		}
		currentConfiguration.getTextEditorOpt().getOpenedTempFileList().clear(); // open now: an editor made again later must not add them once more

		// ALSO ARGUMENTS IF THERE ARE
		if (MainGuiGeneralAppStarter.argumentsFiles != null && MainGuiGeneralAppStarter.argumentsFiles.length != 0) {
			logger.info("Loading from ARGUMENTS FILES:" + Arrays.toString(MainGuiGeneralAppStarter.argumentsFiles));
			for (File file : MainGuiGeneralAppStarter.argumentsFiles) {
				if(!validateFile(file)) {
					continue;
				}

				currentTabbedEditor.loadFile(file);
				logger.debug(file.getAbsolutePath() + " -> Loaded");
				currentConfiguration.getTextEditorOpt().addFileToTopLimitedList(file, currentConfiguration.getTextEditorOpt().lastOpenedFiles, "lastOpenedFiles");
			}
		}

		if (loadedAlmostOne) {
			// first remove first tab if at least one file is loaded
			currentTabbedEditor.removeTab(0);

			// pin again the tabs that were pinned (after removing the empty one: a pinned tab goes to the front)
			currentTabbedEditor.restorePinnedTabs(currentConfiguration.getTextEditorOpt().getPinnedFileList());

			if (frontPath != null) {
				frontPath = DriveFinder.find(new File(frontPath)).getAbsolutePath(); // its disk may have another letter now
			}
				// now try to select the old opened one (the one loaded above: the others stay empty until shown)
			String toOpenAtStart = frontPath != null ? frontPath : currentConfiguration.getTextEditorOpt().selectedAtStart;
			try {
				int i = 0;
				for (TabTextEditorObject iteratorObj : currentTabbedEditor.loadedList.getList()) {
					if (iteratorObj.loadedFile != null
							&& toOpenAtStart.equals(iteratorObj.loadedFile.getAbsolutePath())) {
						currentTabbedEditor.mainTabList.setSelectedIndex(i);
						break;
					}
					i++;
				}
			} catch (Exception e) {
				logger.warn("Cannot select default file " + toOpenAtStart, e);
			}
			currentTabbedEditor.lastIndexTabbedPane = currentTabbedEditor.mainTabList.getSelectedIndex();
		} else if(currentConfiguration.getTextEditorOpt().firstTimeOpened){

			currentTabbedEditor.loadedTabObj.textArea.setText(I18n.t("ui.welcome_to_screept_s_file_editor"));
			currentTabbedEditor.loadedTabObj.unsaved = false;
			currentTabbedEditor.updateSavedLabelNTab(0);

			currentConfiguration.getTextEditorOpt().setFirstTimeOpened(false);
			currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "firstTimeOpened", false);
		}

		// the second panel, if there was one, with its own files (the first one can have none)
		tabSplit.restoreSecondPanel(currentConfiguration.getTextEditorOpt().getSecondPanelFileList());

		if (!awayFiles.isEmpty()) {
			waitForDisk();
		}
		currentTabbedEditor.lazyLoadDeferred = false;
		currentTabbedEditor.loadLazyContent(currentTabbedEditor.mainTabList.getSelectedIndex());
		logger.info("Restored the tabs of the last session in " + (System.currentTimeMillis() - restoreStart) + " ms (" + lazyTabs + " of them load when shown)");

		// From now document listener will be active
		currentTabbedEditor.alreadyLoading = false;
		currentTabbedEditor.loadedTabObj.textArea.setCursor(GuiUtilsExtended.CURSOR_TEXT);
		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				// RE-Enable refreshing
				isPreloading = false;
				// after the layout of the tabs just added
				SwingUtilities.invokeLater(() -> CustomTabbedEditor.scrollToSelectedTab(currentTabbedEditor.mainTabList));
				//textEditorUtils.refreshTree(currentTabbedEditor.loadedTabObj.loadedFile, true);
			}
		});

		if(!loadedAlmostOne && (currentTabbedEditor.loadedTabObj.loadedFile == null || !currentTabbedEditor.loadedTabObj.loadedFile.exists())) {
			SwingUtilities.invokeLater(new Runnable() {
				@Override
				public void run() {
					File workspace = new File(currentConfiguration.getTextEditorOpt().defaultWorkspacePath);
					textEditorUtils.refreshTreeFromFolder(workspace, true);
					leftFileTree.revalidate();
					leftFileTree.repaint();
					leftFileTree.setVisible(true);
				}
			});
		}

		if (currentConfiguration.getTextEditorOpt().lastSelectedWorkspaces.getList().size() == 0) {
			currentConfiguration.getTextEditorOpt().addFileToTopLimitedList(
					new File(currentConfiguration.getTextEditorOpt().defaultWorkspacePath), currentConfiguration.getTextEditorOpt().lastSelectedWorkspaces, "lastSelectedWorkspaces");
			if (mainApplication.menu != null) {
				mainApplication.menu.updateLastOpenedWorkspaces(currentConfiguration.getTextEditorOpt().lastSelectedWorkspaces);
			}
		}

		startDraftsCheckThread(15*1000, true);
	}

	/**
	 * can Throw exception only if async
	 */
	public void startDraftsCheckThread(final int delayMs, boolean async) {
		GuiUtils.launchRunnable(()->{

			logger.info("Drafts check waiting for " + delayMs + "ms ...");
			try {
				Thread.sleep(delayMs);
			} catch (InterruptedException e) {
				logger.warn("Cannot wait!", e);
			}

			List<File> currentlyLoadedTempFiles = new ArrayList<File>();
			for (CustomTabbedEditor editor : new ArrayList<CustomTabbedEditor>(tabbedEditorsList)) { // also the second panel
				currentlyLoadedTempFiles.addAll(editor.getLoadedTempFiles(true));
			}
			DraftFiles.logUnknown(currentlyLoadedTempFiles);
		}, async, false, false);
	}

	/** Set while an update of the footer waits for the EDT: a busy window gets one update at a time, not a queue */
	private final AtomicBoolean footerUpdatePending = new AtomicBoolean();

	/** Refreshes the footer while the application runs: the file is read here, the labels change on the EDT */
	public void startRefreshFooterThread() {
		Thread refresher = new Thread(() -> {
			while (MainGUI.mainAppRunning) {
				refreshFooter();
				try {
					Thread.sleep(Math.max(50, GeneralConfig.TEXT_EDITOR_FOOTER_REFRESH_PERIOD_MS));
				} catch (InterruptedException e) {
					return;
				}
			}
		}, "TextEditorFooter");
		refresher.setDaemon(true);
		refresher.start();
	}

	/** Reads size and path of the file of the tab in front (a slow disk never blocks the window), then updates the footer on the EDT */
	void refreshFooter() {
		final TabTextEditorObject tab = getCurrentTabEditor().loadedTabObj;
		if (!currentConfiguration.getTextEditorOpt().footerVisible || tab == null || tab.textArea == null || footerUpdatePending.get()) {
			return;
		}
		final File file = tab.loadedFile;
		final String size = file != null && file.isFile() ? TextEditorFooterPanel.humanReadableSize(file.length()) : "";
		final String fullPath = file != null ? canonicalPath(file) : null;
		footerUpdatePending.set(true);
		SwingUtilities.invokeLater(() -> {
			try {
				showFooter(tab, size, fullPath);
			} finally {
				footerUpdatePending.set(false);
			}
		});
	}

	/** The file shown by a viewer (picture, pdf...) has no lines, encoding or caret, and its own type */
	private void showViewerFooter(TabTextEditorObject tab, String size) {
		for (javax.swing.JLabel value : new javax.swing.JLabel[] { footerPanel.dynLblCurrLine, footerPanel.dynLblEol, footerPanel.dynLblCurrPos, footerPanel.dynLblSelLength,
				footerPanel.dynLblTotChars, footerPanel.dynLblTotLines, footerPanel.dynLblColumn, footerPanel.dynLabelCharset }) {
			value.setText("-");
		}
		footerPanel.dynLblFileSize.setText(size);
		String extension = tab.loadedFile == null ? "" : org.apache.commons.io.FilenameUtils.getExtension(tab.loadedFile.getName()).toLowerCase();
		footerPanel.lblAdvice.setText(I18n.fmt("editor.file_type", "." + extension));
	}

	private void showFooter(TabTextEditorObject tab, String size, String fullPath) {
		boolean viewer = tab.isEmbeddedViewer();
		if (viewer) {
			showViewerFooter(tab, size);
		} else {
			if (footerShowsViewer) {
				footerPanel.lblAdvice.setText(I18n.fmt("editor.file_type", CURRENT_EXT_OUT));
			}
			showTextFooter(tab, size);
		}
		footerShowsViewer = viewer;
		if (tab.loadedFile != null) {
			String shown = footerPanel.rdbtnShowCompletePath.isSelected() ? fullPath : tab.loadedFile.getName();
			if (shown != null && !shown.equals(footerPanel.lblCurrentFile.getText())) {
				footerPanel.lblCurrentFile.setText(shown);
			}
		}
	}

	private boolean footerShowsViewer;

	private void showTextFooter(TabTextEditorObject tab, String size) {
		ColumnTextArea area = tab.textArea;
		int caret = area.getCaretPosition();
		try {
			footerPanel.dynLblCurrLine.setText(String.valueOf(area.getLineOfOffset(caret) + 1));
		} catch (BadLocationException e) {
			logger.error("Error refreshing current line in footer", e);
		}
		footerPanel.dynLblEol.setText(getCurrentTabEditor().eolFor(tab).name());
		footerPanel.dynLblCurrPos.setText(String.valueOf(caret));
		footerPanel.dynLblSelLength.setText(String.valueOf(area.getSelectionEnd() - area.getSelectionStart()));
		footerPanel.dynLblTotChars.setText(String.valueOf(area.getDocument().getLength()));
		footerPanel.dynLblTotLines.setText(String.valueOf(area.getLineCount()));
		footerPanel.dynLblFileSize.setText(size);
		footerPanel.dynLblColumn.setText(String.valueOf(area.getCaretOffsetFromLineStart()));
		footerPanel.dynLabelCharset.setText(tab.encoding != null ? tab.encoding : System.getProperty("file.encoding"));
	}

	private static String canonicalPath(File file) {
		try {
			return file.getCanonicalPath();
		} catch (IOException e) {
			return file.getAbsolutePath();
		}
	}

	@Override
	public void finalize() throws Throwable {
		try {
			for(CustomTabbedEditor editor : tabbedEditorsList) {
				if(editor == null)
					continue;

				for(TabTextEditorObject obj : editor.loadedList.getList()) {
					obj.fileMonitorManager.removeAllFromListener();
				}

				editor.changeMonManager.finalize();
			}

		} catch (Exception e) {
			e.printStackTrace();
		}
		super.finalize();
	}

	public CustomTabbedEditor getCurrentTabEditor() {
		return currentTextEditor.tabbedEditorsList.get(currentTabbedEditorSelected);
	}

	/** Font changed in the active panel: the other panel (if open) follows, all its tabs */
	public void applyFontToOtherPanels(java.awt.Font font) {
		CustomTabbedEditor active = getCurrentTabEditor();
		for (CustomTabbedEditor editor : tabbedEditorsList) {
			if (editor != active) {
				editor.applyFontToAllTabs(font);
			}
		}
	}

	/** Main panel that always takes the viewport size, so the outer scroll pane never scrolls */
	private static class ViewportFillingPanel extends JPanel implements Scrollable {

		private static final long serialVersionUID = 1L;

		@Override
		public Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
			return 16;
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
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
}
