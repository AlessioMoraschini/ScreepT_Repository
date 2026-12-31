package gui.texteditor.commons.filesearch.content;

/*
 * 11/14/2003
 *
 * FindDialog - Dialog for finding text in a GUI.
 * This library is distributed under a modified BSD license.  See the included
 * RSTAUI.License.txt file for details.
 */

import gui.commons.help.GuideHelp;
import gui.commons.help.GuideAnchors;
import various.common.light.i18n.I18n;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.ComponentOrientation;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Frame;
import java.awt.Window;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;

import org.fife.rsta.ui.AssistanceIconPanel;
import org.fife.rsta.ui.RComboBoxModel;
import org.fife.rsta.ui.ResizableFrameContentPane;
import org.fife.rsta.ui.UIUtil;
import org.fife.rsta.ui.search.FindToolBar;
import org.fife.rsta.ui.search.SearchComboBox;
import org.fife.rsta.ui.search.SearchEvent;
import org.fife.rsta.ui.search.SearchListener;
import org.fife.ui.rtextarea.SearchContext;

import gui.texteditor.commons.dialogs.AbstractFileSearchDialog;
import gui.texteditor.commons.dialogs.ComboTextWatcher;
import gui.texteditor.commons.dialogs.DialogOpacity;
import gui.texteditor.commons.dialogs.DialogMaximize;
import gui.texteditor.commons.filesearch.FileSearchActions;
import initializer.configs.impl.om.FileOptions;
import resources.GeneralConfig;
import resources.IconsPathConfigurator;
import various.common.light.files.FileVarious;
import various.common.light.files.om.FileContentSearchDTO;
import various.common.light.files.om.FileNamed;
import various.common.light.gui.Fonts;
import various.common.light.gui.GUIStyleSettings;
import various.common.light.gui.GuiUtils;
import various.common.light.gui.ScreepTGuiFactory;
import various.common.light.gui.dialogs.msg.JOptionHelper;
import various.common.light.gui.dnd.FileDrop;
import various.common.light.om.exception.ProgressBarInterruptedException;
import various.common.light.utility.manipulation.ArrayHelper;
import various.common.light.utility.reflection.ReflectionUtils;
import various.common.light.utility.string.StringWorker;


/**
 * A "Find" dialog similar to those found in most Windows text editing
 * applications.  Contains many search options, including:<br>
 * <ul>
 *   <li>Match Case
 *   <li>Match Whole Word
 *   <li>Use Regular Expressions
 * </ul>
 * The dialog also remembers your previous several selections in a combo box.
 * <p>An application can use a <code>FindDialog</code> as follows.  It is
 * suggested that you create an <code>Action</code> or something similar to
 * facilitate "bringing up" the Find dialog.  Have the main application contain
 * an object that implements {@link SearchListener}.  This object will receive
 * {@link SearchEvent}s of the following types from the Find dialog:
 * <ul>
 *   <li>{@link SearchEvent.Type#FIND} action when the user clicks the
 *       "Find" button.
 * </ul>
 * The application can then call i.e.
 *
 * @author Robert Futrell
 * @version 1.0
 * @see FindToolBar
 */
public class FileContentSearchDialog extends AbstractFileSearchDialog {

	private static final long serialVersionUID = 1L;

	public static final String COMMA_SEPARATOR = ",";
	public static String FILTERS_SEPARATOR = COMMA_SEPARATOR;

	public static FileContentSearchDialog singletonInstance = null;

	// This helps us work around the "bug" where JComboBox eats the first Enter
	// press.
	private String lastSearchString;

	/**
	 * Our search listener, cached so we can grab its selected text easily.
	 */
	protected SearchListener searchListener;
	public FileContentSearch fileSearchObj;

	public FileSearchActions searchActions;

	public List<File> selectedSearchFiles;
	public JOptionHelper dialogHelper;
	/** Where the search runs: 0 = results window (default), 1 = command line in a terminal of ScreepT (full speed, no results tree) */
	protected JComboBox<String> modeCombo;
	/** Speed of the last search; a click opens the statistics */
	private JLabel speedChip;
	/** Terminal mode: the shell inside this window (created the first time the mode is chosen) */
	private gui.texteditor.commons.filesearch.cli.SearchTerminalPanel terminalPanel;
	/** Size of the window in the results window mode, given back when the terminal closes */
	private Dimension compactSize;

	protected Window owner;

	private FileOptions options;
	private JComboBox<String> perfCombo;

	/**
	 * Creates a new <code>FindDialog</code>.
	 *
	 * @param owner The parent dialog.
	 * @param listener The component that listens for {@link SearchEvent}s.
	 */
	public FileContentSearchDialog(Dialog owner, FileSearchActions searchActions) {
		super(owner);
		DialogOpacity.makeCapable(this);
		this.owner = owner;
		this.searchActions = searchActions;
		init(getDefaultListener());
		selectedSearchFiles = new ArrayList<>();
		dialogHelper = new JOptionHelper(this);

		singletonInstance = this;
	}


	/**
	 * Creates a new <code>FindDialog</code>.
	 *
	 * @param owner The main window that owns this dialog.
	 * @param listener The component that listens for {@link SearchEvent}s.
	 * @wbp.parser.constructor
	 */
	public FileContentSearchDialog(Frame owner, FileSearchActions searchActions) {
		super(owner);
		DialogOpacity.makeCapable(this);
		this.owner = owner;
		this.searchActions = searchActions;
		init(getDefaultListener());
		if(findTextCombo.getModel() instanceof RComboBoxModel<?>) {
			((RComboBoxModel<?>) findTextCombo.getModel()).setMaxNumElements(GeneralConfig.MAX_SEARCH_DIAL_LIST_SIZE);
		}
		selectedSearchFiles = new ArrayList<>();
		dialogHelper = new JOptionHelper(this);

		singletonInstance = this;
	}

	public void refreshFromFileOptions() {
		for( String[] filters : options.getfSearchLastFileFilters().getList()) {
			String currentFilter = "";
			int i = 0;
			for(String filter : filters) {
				currentFilter += filter + (i < filters.length - 1 ? "," : "");

				i++;
			}

			if(!StringWorker.isEmpty(currentFilter))
				fileFiltersTextCombo.addItem(currentFilter);
		}

		for( String searchStrings : options.getfSearchLastSearchStrings().getList()) {
			if(!StringWorker.isEmpty(searchStrings))
				findTextCombo.addItem(searchStrings);
		}

		caseCheckBox.setSelected(options.isfSearchMatchCase());
		includeBinariesCheckBox.setSelected(options.isfSearchBinaries());
		regexCheckBox.setSelected(options.isfSearchRegex());
		wholeWordCheckBox.setSelected(options.isfSearchWholeWord());
		perfCombo.setSelectedIndex(SearchPerformance.fromName(options.getfSearchPerformance()).ordinal());
	}

	public FileOptions getOptions() {
		return options;
	}
	public void setOptions(FileOptions options, boolean refreshGui) {
		this.options = options;
		if(refreshGui)
			refreshFromFileOptions();
	}


	private SearchListener getDefaultListener() {
		return new SearchListener() {

			@Override
			public void searchEvent(SearchEvent e) {

			}

			@Override
			public String getSelectedText() {
				return null;
			}
		};
	}

	/**
	 * Initializes find dialog-specific initialization stuff.
	 *
	 * @param listener The component that listens for {@link SearchEvent}s.
	 */
	private void init(SearchListener listener) {

		this.options = new FileOptions();

		this.searchListener = listener;

		ComponentOrientation orientation = ComponentOrientation.getOrientation(getLocale());

		// the labels of the search library follow the language of Java: here the one of the app is used
		findFieldLabel.setText(I18n.tr("Find:"));
		caseCheckBox.setText(I18n.tr("Match case"));
		wholeWordCheckBox.setText(I18n.tr("Whole word"));
		regexCheckBox.setText(I18n.tr("Regular expressions"));
		searchButton.setText(I18n.tr("Find"));
		cancelButton.setText(I18n.tr("Cancel"));

		JTextComponent textField = UIUtil.getTextComponent(findTextCombo);
		textField.addFocusListener(new FindFocusAdapter());
		textField.addKeyListener(new FindKeyListener());
		textField.getDocument().addDocumentListener(new FindDocumentListener());
		JPanel findField = new JPanel(new BorderLayout());
		findField.add(findTextCombo);
		findField.add(new AssistanceIconPanel(findTextCombo), BorderLayout.LINE_START);

		fileFiltersTextCombo = I18n.userContent(new SearchComboBox(null, false));
		I18n.userContent(findTextCombo);
		JTextComponent textField2 = UIUtil.getTextComponent(fileFiltersTextCombo);
		textField2.addFocusListener(new FindFocusAdapter());
		textField2.addKeyListener(new FindKeyListener());
		textField2.getDocument().addDocumentListener(new FindDocumentListener());
		JPanel filtersField = new JPanel(new BorderLayout());
		filtersField.add(fileFiltersTextCombo);
		filtersField.add(new AssistanceIconPanel(fileFiltersTextCombo), BorderLayout.LINE_START);
		JLabel filtersLabel = new JLabel(I18n.t("fsearch.file_filters").trim());
		String filtersTip = GuiUtils.encapsulateInHtml(I18n.t("fsearch.add_file_path_filters_to_include"));
		filtersLabel.setToolTipText(filtersTip);
		textField2.setToolTipText(filtersTip);

		// what to look for, where, how: one after the other, then the button that starts
		JPanel contentPane = new JPanel(new net.miginfocom.swing.MigLayout("insets 14 16 10 16, gapx 10, gapy 8, fillx", "[][grow,fill]"));
		contentPane.add(findFieldLabel);
		contentPane.add(findField, "wrap");

		contentPane.add(new JLabel(I18n.t("fsearch.search_in")), "aligny top, gaptop 6");
		contentPane.add(txtFieldSelectedFiles, "gapleft 8, h 58:58:, wrap");
		JPanel sources = new JPanel(new net.miginfocom.swing.MigLayout("insets 0, gapx 8"));
		sources.add(chooseFileBtn);
		sources.add(addFileBtn);
		sources.add(clearFilesBtn);
		contentPane.add(sources, "skip, gapleft 8, wrap");

		contentPane.add(filtersLabel);
		contentPane.add(filtersField, "wrap");

		JPanel conditions = new JPanel(new net.miginfocom.swing.MigLayout("insets 0, gapx 18"));
		for (JCheckBox condition : new JCheckBox[] { caseCheckBox, wholeWordCheckBox, regexCheckBox, includeBinariesCheckBox }) {
			condition.setMinimumSize(null);
			condition.setPreferredSize(null);
			conditions.add(condition);
		}
		contentPane.add(conditions, "skip, gapleft 5, wrap");
		contentPane.add(new JSeparator(), "span, growx, gaptop 4, wrap");
		contentPane.add(createPerformancePanel(), "span, growx, wrap");
		contentPane.add(DialogOpacity.panel(this), "span, growx, wrap");
		contentPane.add(cancelButton, "span, split 2, tag cancel, growx 0, alignx right");
		contentPane.add(searchButton, "tag ok, growx 0, w 120::");
		enableSourceButtons();

		JPanel temp = new ResizableFrameContentPane(new BorderLayout());
		temp.add(contentPane, BorderLayout.NORTH);
		setContentPane(temp);
		getRootPane().setDefaultButton(searchButton);
		setTitle(I18n.t("fsearch.file_search"));
		setResizable(true);
		pack();
		setLocationRelativeTo(getParent());

		setSearchContext(new SearchContext());
		addSearchListener(listener);

		applyComponentOrientation(orientation);

		Dialog thisDialog = this;
		textField.addFocusListener(new FocusListener() {

			@Override
			public void focusLost(FocusEvent e) {
				SwingUtilities.invokeLater(() -> {
					GUIStyleSettings.applyNimbusSize(thisDialog, 2);
				});
			}

			@Override
			public void focusGained(FocusEvent e) {
				SwingUtilities.invokeLater(() -> {
					GUIStyleSettings.applyNimbusSize(thisDialog, 2);
				});
			}
		});

		chooseFileBtn.addActionListener((e) -> {
			setSelectedFiles(fileDialogHelper.fileAndDirReadMulti(owner));
			if(options != null) {
				options.getfSearchLastLoadedFiles().setListFromList(FileNamed.fromFileList(selectedSearchFiles), true);
			}
		});

		addFileBtn.addActionListener((e) -> {
			addSelectedFiles(fileDialogHelper.fileAndDirReadMulti(owner));
			if(options != null) {
				options.getfSearchLastLoadedFiles().addUniquesToTop(FileNamed.fromFileList(selectedSearchFiles));
			}
		});

		clearFilesBtn.addActionListener((e) -> {
			clearSelectedFiles();
		});

		searchButton.addActionListener((e) -> {

			if(selectedSearchFiles == null || selectedSearchFiles.isEmpty()) {
				// asked now, instead of an error that sends back to another button
				chooseFileBtn.doClick(0);
				if(selectedSearchFiles == null || selectedSearchFiles.isEmpty()) {
					return;
				}
			}

			if(modeCombo.getSelectedIndex() == 1) {
				runInTerminal();
				return;
			}

			FileContentSearchDTO dto = getSearchDTO();
			if(options != null)
				options.enrichFromDTO(dto);

			thisDialog.setEnabled(false);
			fileSearchObj = new FileContentSearch(dto, selectedSearchFiles, searchActions);
			SearchPerformance performance = SearchPerformance.values()[Math.max(0, perfCombo.getSelectedIndex())];
			fileSearchObj.setPerformance(performance);
			if(options != null)
				options.setfSearchPerformance(performance.name());

			SwingUtilities.invokeLater(()->{
				GuiUtils.launchRunnable(()->{
					try {
						System.out.println("Starting search!");
						thisDialog.setCursor(GuiUtils.CURSOR_WAIT);
						fileSearchObj.startSearch(true);
					} catch (Throwable e1) {
						if(e1 instanceof ProgressBarInterruptedException) {
							// cancelled by user
						} else {
							String errMsg = I18n.t("fsearch.an_error_occurred") + e1.getMessage();
							dialogHelper.error(errMsg, e1.getClass().getName());
						}
					}
					SwingUtilities.invokeLater(()->{
						thisDialog.setVisible(true);
						thisDialog.setCursor(GuiUtils.CURSOR_DEFAULT);
						thisDialog.setEnabled(true);
						fileSearchObj.bringResultsToFront(); // the dialog comes back, but the results are what the user wants to see
					});
				}, true, false, false);
			});

		});

		addComboListener();

		new FileDrop(txtFieldSelectedFiles, (files)->{
			SwingUtilities.invokeLater(()->{
				addSelectedFiles(Arrays.asList(files));
				this.setAutoRequestFocus(true);
				this.toFront();
			});
		});

		setAlwaysOnTop(true);

		// at least the usual size, but never smaller than the content (texts of other languages are longer)
		pack();
		GuiUtils.centerComponent(thisDialog, new Dimension(Math.max(710, getRootPane().getPreferredSize().width), Math.max(200, getRootPane().getPreferredSize().height)));
	}

	/** Command line mode: the same search typed in a shell of ScreepT, which stays open for the next ones */
	private void runInTerminal() {
		FileContentSearchDTO dto = getSearchDTO();
		if(dto.searchString == null || dto.searchString.isEmpty())
			return;
		if(options != null)
			options.enrichFromDTO(dto);
		SearchPerformance performance = SearchPerformance.values()[Math.max(0, perfCombo.getSelectedIndex())];
		if(options != null)
			options.setfSearchPerformance(performance.name());
		int threads = performance.threads(Runtime.getRuntime().availableProcessors());
		if(!showTerminal(true))
			return;
		terminalPanel.run(gui.texteditor.commons.filesearch.cli.SearchCli.argsFor(dto, selectedSearchFiles, threads), selectedSearchFiles);
	}

	/**
	 * Terminal mode: the shell appears under the search options and the window grows to hold it;
	 * results window mode: the shell is hidden (it keeps running) and the window goes back to its size.
	 * @return false if the terminal cannot be created
	 */
	private boolean showTerminal(boolean show) {
		if(show && terminalPanel == null) {
			try {
				terminalPanel = new gui.texteditor.commons.filesearch.cli.SearchTerminalPanel();
			} catch (java.io.IOException e) {
				dialogHelper.error(I18n.t("fsearch.an_error_occurred") + e.getMessage(), e.getClass().getName());
				modeCombo.setSelectedIndex(0);
				return false;
			}
			getContentPane().add(terminalPanel, BorderLayout.CENTER);
		}
		if(terminalPanel == null || terminalPanel.isVisible() == show && (!show || compactSize != null))
			return true;

		if(show) {
			compactSize = getSize();
			terminalPanel.setVisible(true);
			java.awt.Rectangle screen = getGraphicsConfiguration().getBounds();
			java.awt.Insets insets = getToolkit().getScreenInsets(getGraphicsConfiguration());
			int maxW = screen.width - insets.left - insets.right, maxH = screen.height - insets.top - insets.bottom;
			int w = Math.min(maxW, Math.max(compactSize.width, Math.max(980, getRootPane().getPreferredSize().width)));
			int h = Math.min(maxH, compactSize.height + terminalPanel.getPreferredSize().height);
			setSize(w, h);
			// stays inside the screen
			int x = Math.max(screen.x + insets.left, Math.min(getX(), screen.x + screen.width - insets.right - w));
			int y = Math.max(screen.y + insets.top, Math.min(getY(), screen.y + screen.height - insets.bottom - h));
			setLocation(x, y);
			terminalPanel.open(selectedSearchFiles);
		} else {
			DialogMaximize.setEnabled(this, false); // back to the normal window first, then to the compact size
			terminalPanel.setVisible(false);
			if(compactSize != null)
				setSize(compactSize);
		}
		if(show)
			DialogMaximize.setEnabled(this, true); // the terminal can use the whole screen
		revalidate();
		repaint();
		return true;
	}

	@Override
	public void dispose() {
		if(terminalPanel != null)
			terminalPanel.dispose();
		super.dispose();
	}

	/** Speed preset (threads and block size: more speed = more CPU, memory and disk), where the results go, speed of the last search */
	private JPanel createPerformancePanel() {
		int cores = Runtime.getRuntime().availableProcessors();
		JPanel panel = new JPanel(new net.miginfocom.swing.MigLayout("insets 0, gapx 8", "[][grow,fill]16[][grow,fill]"));
		JLabel title = new JLabel(I18n.t("fsearch.perf"));
		perfCombo = new JComboBox<>();
		for(SearchPerformance performance : SearchPerformance.values())
			perfCombo.addItem(I18n.t(performance.labelId) + " (" + performance.threads(cores) + " " + I18n.t("fsearch.perf_threads") + ")");
		perfCombo.setSelectedIndex(SearchPerformance.BALANCED.ordinal());
		String tip = I18n.t("fsearch.perf_tip");
		title.setToolTipText(tip);
		perfCombo.setToolTipText(tip);
		panel.add(title);
		panel.add(perfCombo);

		JLabel modeTitle = new JLabel(I18n.t("fsearch.mode"));
		modeCombo = new JComboBox<>(new String[] { I18n.t("fsearch.mode_window"), I18n.t("fsearch.mode_terminal") });
		String modeTip = GuiUtils.encapsulateInHtml(I18n.t("fsearch.mode_tip"));
		modeTitle.setToolTipText(modeTip);
		modeCombo.setToolTipText(modeTip);
		// the results window is the default every time the window opens; the terminal opens (empty) as soon as it is chosen
		modeCombo.addActionListener(e -> showTerminal(modeCombo.getSelectedIndex() == 1));
		panel.add(modeTitle);
		panel.add(modeCombo, "wrap");

		speedChip = gui.texteditor.commons.logsearch.SearchMonitor.fileSearchChip(
				() -> selectedSearchFiles == null || selectedSearchFiles.isEmpty() ? null : selectedSearchFiles.get(0));
		panel.add(speedChip, "span 3, gaptop 4");
		panel.add(GuideHelp.button(GuideAnchors.FILE_SEARCH), "growx 0, alignx right, gaptop 4");
		return panel;
	}

	public void setSelectedFiles(List<File> selection) {
		selectedSearchFiles = selection != null
				? selection
				: selectedSearchFiles != null
					? selectedSearchFiles
					: new ArrayList<>();

		ScreepTGuiFactory.setSelectedFileLbl(selectedSearchFiles, txtFieldSelectedFiles);
		enableSourceButtons();
	}

	public void addSelectedFiles(List<File> selection) {
		selectedSearchFiles = FileVarious.addWithoutRepetitions(selection, selectedSearchFiles);
		ScreepTGuiFactory.setSelectedFileLbl(selectedSearchFiles, txtFieldSelectedFiles);
		enableSourceButtons();
	}

	public void clearSelectedFiles() {
		selectedSearchFiles = new ArrayList<>();
		ScreepTGuiFactory.setSelectedFileLbl(selectedSearchFiles, txtFieldSelectedFiles);
		enableSourceButtons();
	}

	/** Adding and removing make sense only after a first choice */
	private void enableSourceButtons() {
		boolean chosen = selectedSearchFiles != null && !selectedSearchFiles.isEmpty();
		addFileBtn.setEnabled(chosen);
		clearFilesBtn.setEnabled(chosen);
	}

	private String[] getFileFilters(String separator) {
		String filtersRaw = StringWorker.trimToEmpty(fileFiltersTextCombo.getSelectedString());
		if(filtersRaw.isEmpty())
			return new String[0];

		String[] filters = filtersRaw.split(separator);
		return ArrayHelper.removeEmpties(filters);
	}

	private FileContentSearchDTO getSearchDTO() {
		FileContentSearchDTO searchDTO = new FileContentSearchDTO(
				findTextCombo.getSelectedString(),
				caseCheckBox.isSelected(),
				wholeWordCheckBox.isSelected(),
				regexCheckBox.isSelected(),
				includeBinariesCheckBox.isSelected(),
				getFileFilters(FILTERS_SEPARATOR));

		return searchDTO;
	}

	private void checkComboWithText() {
		String selectedItem = findTextCombo.getSelectedString();
		boolean nonEmpty = selectedItem!=null && !selectedItem.isEmpty();
		searchButton.setEnabled(nonEmpty);
	}

	private void addComboListener() {
		findTextCombo.addActionListener((e) -> {
			checkComboWithText();
		});

		findTextCombo.addMouseWheelListener(new MouseWheelListener() {
			@Override
			public void mouseWheelMoved(MouseWheelEvent e) {
				try {
					int item = findTextCombo.getSelectedIndex();
					int delta = e.getWheelRotation() < 0 ? -1 : 1;
					findTextCombo.setSelectedIndex(item + delta);
					checkComboWithText();
				} catch (Exception e1) {}
			}
		});

		fileFiltersTextCombo.addMouseWheelListener(new MouseWheelListener() {
			@Override
			public void mouseWheelMoved(MouseWheelEvent e) {
				try {
					int item = fileFiltersTextCombo.getSelectedIndex();
					int delta = e.getWheelRotation() < 0 ? -1 : 1;
					fileFiltersTextCombo.setSelectedIndex(item + delta);
				} catch (Exception e1) {}
			}
		});

		ComboTextWatcher.watch(findTextCombo, this::checkComboWithText);
	}

	public static void updateNimbusSize(Component reference) {
		try {
			for(JButton button : ReflectionUtils.retrieveFieldsByType(reference, JButton.class)) {
				button.putClientProperty("JComponent.sizeVariant", "large");
				button.putClientProperty("Nimbus.Overrides.InheritDefaults", false);
				button.setFont(Fonts.of("Segoe UI", Font.PLAIN, 15));
			}
			for(JCheckBox checkBox : ReflectionUtils.retrieveFieldsByType(reference, JCheckBox.class)) {
				checkBox.putClientProperty("JComponent.sizeVariant", "large");
				checkBox.putClientProperty("Nimbus.Overrides.InheritDefaults", false);
				checkBox.setFont(Fonts.of("Segoe UI", Font.PLAIN, 15));
			}
			for(JComboBox<?> comboBox : ReflectionUtils.retrieveFieldsByType(reference, JComboBox.class)) {
				comboBox.putClientProperty("JComponent.sizeVariant", "large");
				comboBox.putClientProperty("Nimbus.Overrides.InheritDefaults", false);
				comboBox.setFont(Fonts.of("Segoe UI", Font.PLAIN, 15));
			}
			for(JTextField txtField : ReflectionUtils.retrieveFieldsByType(reference, JTextField.class)) {
				txtField.putClientProperty("JComponent.sizeVariant", "large");
				txtField.putClientProperty("Nimbus.Overrides.InheritDefaults", false);
				txtField.setFont(Fonts.of("Segoe UI", Font.PLAIN, 15));
			}

			SwingUtilities.updateComponentTreeUI(reference);
		} catch (IllegalArgumentException | IllegalAccessException e) {
		}
	}


	/**
	 * Overrides <code>JDialog</code>'s <code>setVisible</code> method; decides
	 * whether or not buttons are enabled.
	 *
	 * @param visible Whether or not the dialog should be visible.
	 */
	@Override
	public void setVisible(boolean visible) {

		if (visible) {

			// Select text entered in the UI
			String text = searchListener.getSelectedText();
			if (text!=null) {
				findTextCombo.addItem(text);
			}

			checkComboWithText();

			// always above every other window of the operating system, with the opacity chosen by the user
			setAlwaysOnTop(true);
			DialogOpacity.prepareToShow(this);
			super.setVisible(true);
			setAlwaysOnTop(true);
			focusFindTextField();

		}

		else {
			super.setVisible(false);
		}

	}

	/**
	 * This method should be called whenever the <code>LookAndFeel</code> of
	 * the application changes.  This calls
	 * <code>SwingUtilities.updateComponentTreeUI(this)</code> and does
	 * other necessary things.<p>
	 * Note that this is <em>not</em> an override, as JDialogs don't have an
	 * <code>updateUI()</code> method.
	 */
	public void updateUI() {
		SwingUtilities.updateComponentTreeUI(this);
		pack();
		updateCombo(findTextCombo);
		updateCombo(fileFiltersTextCombo);
		JTextComponent textField = UIUtil.getTextComponent(findTextCombo);
		textField.addKeyListener(new FindKeyListener() {
			@Override
			public void keyReleased(KeyEvent e) {
				super.keyReleased(e);
				checkComboWithText();
			}
		});
	}

	protected void updateCombo(SearchComboBox combo) {
		JTextComponent textField = UIUtil.getTextComponent(combo);
		textField.addFocusListener(new FindFocusAdapter());
		textField.getDocument().addDocumentListener(new FindDocumentListener());
	}


	/**
	 * Listens for changes in the text field (find search field).
	 */
	private class FindDocumentListener implements DocumentListener {

		@Override
		public void insertUpdate(DocumentEvent e) {
			checkComboWithText();
		}

		@Override
		public void removeUpdate(DocumentEvent e) {
			checkComboWithText();
		}

		@Override
		public void changedUpdate(DocumentEvent e) {
			checkComboWithText();
		}
	}


	/**
	 * Listens for the text field gaining focus.  All it does is select all
	 * text in the combo box's text area.
	 */
	private class FindFocusAdapter extends FocusAdapter {

		@Override
		public void focusGained(FocusEvent e) {
			((JTextComponent) e.getComponent()).selectAll();
			// Remember what it originally was, in case they tabbed out.
			lastSearchString = (String)findTextCombo.getSelectedItem();
			checkComboWithText();
		}

	}


	/**
	 * Listens for key presses in the find dialog.
	 */
	private class FindKeyListener implements KeyListener {

		// Listens for the user pressing a key down.
		@Override
		public void keyPressed(KeyEvent e) {
		}

		// Listens for a user releasing a key.
		@Override
		public void keyReleased(KeyEvent e) {

			// This is an ugly hack to get around JComboBox's
			// insistence on eating the first Enter keypress
			// it receives when it has focus and its selected item
			// has changed since the last time it lost focus.
			if (e.getKeyCode()==KeyEvent.VK_ENTER && isPreJava6JRE()) {
				String searchString = (String)findTextCombo.getSelectedItem();
				if (!searchString.equals(lastSearchString)) {
					searchButton.doClick(0);
					lastSearchString = searchString;
					UIUtil.getTextComponent(findTextCombo).selectAll();
				}
			}

			checkComboWithText();
		}

		// Listens for a key being typed.
		@Override
		public void keyTyped(KeyEvent e) {
		}

	}

	public static FileContentSearchDialog getLazyInstance(Frame owner, FileSearchActions searchActions) {
		return singletonInstance != null ? singletonInstance : new FileContentSearchDialog(owner, searchActions);
	}

	public static FileContentSearchDialog getLazyInstance(Dialog owner, FileSearchActions searchActions) {
		return singletonInstance != null ? singletonInstance : new FileContentSearchDialog(owner, searchActions);
	}

}
