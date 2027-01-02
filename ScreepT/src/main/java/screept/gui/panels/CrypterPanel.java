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

import various.common.light.i18n.I18n;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.SystemColor;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.image.BufferedImage;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTree;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIDefaults;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.event.TreeSelectionEvent;
import javax.swing.event.TreeSelectionListener;
import javax.swing.tree.TreeModel;

import org.apache.commons.io.FilenameUtils;
import org.apache.log4j.Logger;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;

import gui.commons.frameutils.frame.arch.ToolStyle;
import gui.commons.dialogutils.JOptionHelperExtended;
import gui.commons.frameutils.frame.arch.ModulePanel;
import gui.commons.frameutils.utils.GuiUtilsExtended;
import gui.commons.guistyle.GUIStyleSettingsExtended;
import gui.commons.treeutils.TreeUtils;
import gui.commons.treeutils.om.FileTreeModel;
import gui.commons.utils.ImageWorkerExtended;
import initializer.configs.impl.INItializer;
import maingUI.MainGUI;
import maingUI.MainGuiGeneralAppStarter;
import net.miginfocom.swing.MigLayout;
import resources.GeneralConfig;
import resources.IconsPathConfigurator;
import screept.crypter.engine.SecurityRating;
import screept.crypter.impl.aes.AesCipher;
import various.common.light.files.watcher.FileChangeMonitor;
import screept.gui.panels.crypter.PasswordCheck;
import screept.gui.panels.crypter.PasswordTint;
import screept.gui.panels.crypter.TempDecryptedFiles;
import screept.gui.panels.crypter.CrypterAdvancedDialog;
import screept.gui.panels.crypter.CrypterSettings;
import screept.gui.panels.crypter.CrypterUi;
import gui.commons.frameutils.frame.arch.ToolStyle;
import screept.gui.panels.crypter.SecurityBadge;
import screept.gui.frames.OptionDescriptions;
import screept.crypter.impl.manager.CryptoMode;
import screept.gui.panels.crypter.KeysDialog;
import screept.gui.panels.crypter.CrypterChecklist;
import screept.gui.panels.crypter.CrypterGuide;
import screept.gui.panels.crypter.CrypterScore;
import screept.gui.panels.crypter.CrypterOutputsPanel;
import screept.crypter.impl.manager.ScreeptManagerFileOrFolder;
import screept.crypter.om.CrypterResultDTO;
import screept.crypter.util.UpdateProgressPanelCrypter;
import screept.gui.frames.KeyGenFrame;
import screept.gui.utils.shortcutshandler.CrypterPanelShortcutsListener;
import screept.gui.utils.tree.crypter.TreeFileMouseListenerCrypter;
import screept.gui.utils.tree.crypter.dragndrop.VirtualFileDropPane;
import various.common.light.files.FileWorker;
import various.common.light.files.watcher.ChangeDTO;
import various.common.light.gui.Fonts;
import various.common.light.om.BufferedImageType;
import various.common.light.utility.manipulation.ConversionUtils;
import various.common.light.utility.string.StringWorker;

public class CrypterPanel extends ModulePanel {
	private static final long serialVersionUID = 2683201298719353959L;

	static Logger logger = Logger.getLogger(CrypterPanel.class);

	// dateFormatter
	private static SimpleDateFormat dateFormatter = new SimpleDateFormat("yyyy-MM-dd @ HH-mm-ss");

	// no cap tied to one monitor: the window can be moved to a bigger (or smaller) screen and the layout follows it
	private static final Dimension screenSize = new Dimension(Short.MAX_VALUE, Short.MAX_VALUE);
	private static final Dimension screenSizeLess = new Dimension(screenSize.width - 5, screenSize.height - 45);
	private static final Dimension maxBodySize = new Dimension(screenSize.width - 5, screenSize.height - 90);
	private static final Dimension maxSplitPaneSize = new Dimension(screenSize.width - 10, screenSize.height - 190);

	public static final int labelLengthLimit = 40;
	public static final char DEFAULT_PSW_CHAR = '\u25CF';

	// static path of keyDictionary
	public static final String KEY_DICTIONARY = KeyGenFrame.KEY_DICTIONARY;

	// file representing dictionary
	public static final File KEY_DICTIONARY_FILE = new File(KEY_DICTIONARY);

///////////////////////////////////////////////
		//  GUI-RELATED-OBJECTS   //
		////////////////////////////

	private static final String unSelectedTooltip = "<b>Currently deactivated</b> - Activate to improve security (only if supported for current algorithm)<br/><br/>";

	private static final String shuffleTooltip =
			I18n.t("crypter.when_this_mode_is_active_an");

	private static final String hashedTooltip =
			I18n.t("crypter.when_this_mode_is_active_the");

	private static final String engineModeTooltip =
			"Authenticated encryption (AES-GCM): any wrong password, damage or tampering is detected, and the password is used in full. "
			+ "The algorithms are stored in the file header, so decrypting only needs the password. No key image needed.";

	private static final String onlyAesTooltip =
			I18n.t("crypter.only_aes_mode_uses_aes_algorithm");

	private static final String onlyStegTooltip =
			I18n.t("crypter.only_steg_mode_uses_brand_new");

	private static final String completeModeTooltip =
			I18n.t("crypter.complete_mode_is_the_maximum_security");


	// text Areas
	private JTextArea textAreaMain;
	private JTextArea textAreaLog;

	//Jtree used to represent dictionary
	private JTree tree;

	// listener used to refresh file options displayed
	private TreeSelectionListener treeListener;

	// tree model to specify root
	private TreeModel treeModel;

	// Jlabels
	private JLabel lblSelectedModeStatic;
	private JLabel lblAesKeyStatic;
	private JLabel lblSelectedInputStatic;
	private JLabel lblKeyImageSelected;
	private JLabel labelFlagCodeReady;
	private JLabel lblDisplayedKey;
	private JLabel iconInfoMode;

	// frame of parent GUI-object (main-GUI)
	private JFrame parentFrame;
	private MainGUI mainApplication;

	// panels
	private JPanel leftSplitTopPanel;
	private JPanel panelMainContainer;
	private JPanel panelContainerKey;
	private JPanel panelStatus;
	private JPanel panelKeyImgDisp;

	// scroll panel for jtree
	private JScrollPane scrollPaneTree;

	// other scroll-panels
	private JScrollPane mainScrollPane;
	private JScrollPane scrollPaneText;
	private JScrollPane scrollPaneLog;
	private JScrollPane scrollPanelTabImagePreview;

	private JSplitPane mainSplitTextAreaMain; // files to Creept (left) <-> center tabs
	private JSplitPane mainSplitTextAreaRight; // (left + center) <-> files to DeCreept (right)

	// Buttons
	public JButton btnDeCreept;
	public JButton btnCreept;
	public JButton btnAddSourceFile;
	public JButton btnDispoKeyImg;
	public JButton btnGenerateKeyImg;
	public JButton btnGenerateKeyPsw;

	// public field representing current Panel
	public CrypterPanel thisPanel;

	// combobox to select conversion mode
	private JComboBox<CryptoMode> comboModeCrypto;
	private CryptoMode mode;

	// AES password gui-container
	private JPasswordField AESKEYtext;
	private JCheckBox chckbxShowAesKey;
	private JCheckBox chckbxShuffle;
	private JCheckBox chckbxHashKey;
	private JButton btnProtectionOptions;
	private JButton btnKeys;
	private final CrypterChecklist checklist = new CrypterChecklist();
	private JPanel pillsCreept;
	private JPanel pillsDecreept;
	private javax.swing.JEditorPane guidePane;
	private boolean styled = false;
	private JPanel pictureRow;
	private JCheckBox chckbxHidePicture;
	private JCheckBox chckbxKeyImage;
	private JLabel lblPicture;
	private File coverPicture;
	private long coverCapacity = -1;
	private JTabbedPane centerTabs;
	private JButton btnPasswordGenerator;
	private JButton btnVault;
	/** The results of the session outlive a rebuild of the panel */
	private static final CrypterOutputsPanel.History SESSION_OUTPUTS = new CrypterOutputsPanel.History();
	private final CrypterOutputsPanel outputsPanel = new CrypterOutputsPanel(SESSION_OUTPUTS,
			(msg, title) -> this.dialogHelper.yesOrNo(msg, title),
			msg -> this.dialogHelper.warn(msg),
			folder -> MainGUI.mainGuiUtils.openFolderAsWorkspace(folder),
			file -> MainGUI.mainGuiUtils.openFileInTextEditorWhenReady(file));
	private boolean guideShown = false;
	private SecurityBadge securityBadge;
	private final CrypterSettings settings = new CrypterSettings();
	private boolean customChosen = false;

	private volatile boolean isKilled = false;

	/** From the click on Creept or DeCreept to the last answer about it: the controls stay locked, whatever the mode */
	private volatile boolean operationRunning = false;


///////////////////////////////////////////////
		// CODING-RELATED-OBJECTS //
		////////////////////////////

	// Global reference to current configuration
	private INItializer currentConf;

	/** What the import or export of a workspace does when its file is ready */
	private Runnable afterCompleteRunnable = null;
	private File afterCompleteSource;
	private File completedDirectoryImportExport = null;

	// field representing the source file loaded by user, this is the file to crypt/decrypt
	private File srcFile;
	private File[] srcFiles;

	// fied representing the img key file selected by user
	private File srcKeyImageFile;

	// CODERS objects - shared by methods
	/** Files decrypted only until ScreepT closes */
	public final TempDecryptedFiles tempDecrypted = new TempDecryptedFiles();
	public FileChangeMonitor dictionaryMonitor;
	private ScreeptManagerFileOrFolder screeptManagerFoF;

	private JScrollPane scrollPaneDragNDropSource;
	private TintedCard panelBackgroundDragSources;
	private JTree treeSourcesDragAndDrop;
	/** The files to Creept (left pool) */
	public VirtualFileDropPane panelVDragNDropPane;
	// the right pool: the files to DeCreept
	private JScrollPane scrollPaneDecreeptSource;
	private TintedCard panelBackgroundDecreeptSources;
	private JTree treeDecreeptDragAndDrop;
	public JButton btnAddDecreeptFile;
	public VirtualFileDropPane panelVDragNDropPaneDecreept;
	private volatile boolean creeptFilesReady, decreeptFilesReady;
	private boolean modeListenerArmed;

	public UpdateProgressPanelCrypter generalProgress;
	public JOptionHelperExtended dialogHelper;

	int leftVerticalDivHeight;
	int leftWidth = 380;
	int rightWidth = 480;
	int rightWidthMin = 380;

	public CrypterPanelShortcutsListener shortcutsListener;

	/**
	 * Create the application.
	 */
	public CrypterPanel(INItializer currentConfiguration, MainGUI parent) {
		setBorder(new EmptyBorder(5, 5, 5, 5));

		// a new installation has no dictionary folder yet: without it the watcher fails and its loop logs an error every second
		KEY_DICTIONARY_FILE.mkdirs();
		dictionaryMonitor = new FileChangeMonitor(KEY_DICTIONARY_FILE, new ArrayList<>());
		dictionaryMonitor.addFileToMonitorList(KEY_DICTIONARY_FILE);
		dictionaryMonitor.setDEL_FLAG(true);
		dictionaryMonitor.setMOD_FLAG(true);
		dictionaryMonitor.setNEW_FLAG(true);

/////////////////////////////////////////////////////////////////////////////////////
///////////////					INITIALIZATION    				/////////////////////
/////////////////////////////////////////////////////////////////////////////////////
		logger.info(this.getClass().getName() + " Starting...");

		loadPalette();
		thisPanel = this;
		dialogHelper = new JOptionHelperExtended(this, true);
		screeptManagerFoF = new ScreeptManagerFileOrFolder(generalProgress, thisPanel, false);
		parentFrame=parent.getMainFrame();
		mainApplication = parent;
		currentConf = currentConfiguration;
		leftVerticalDivHeight = mainApplication.getMainFrame().getHeight() / 2;

		// set the background of the entire panel
		setBackground(SystemColor.desktop);

		setBorder(BorderFactory.createEmptyBorder());

		// start with layout & header
		setLayout(new MigLayout("fill, insets 0", "[1024px,grow]", "[711px,grow]"));

		panelMainContainer = new JPanel();
		panelMainContainer.setBorder(new EmptyBorder(0, 0, 0, 0));
		panelMainContainer.setMaximumSize(screenSizeLess);
		panelMainContainer.setBackground(Color.BLACK);
		panelMainContainer.setLayout(new MigLayout("fill, insets 0, wrap 1, gapy 0", "[grow,fill]", "[][grow,fill]"));
		mainScrollPane = new JScrollPane();
		mainScrollPane.setMaximumSize(maxBodySize);
		mainScrollPane.setBorder(new EmptyBorder(0, 0, 0, 0));
		mainScrollPane.setViewportView(panelMainContainer);
		add(mainScrollPane, "cell 0 0,grow");

		lblSelectedInputStatic = new JLabel(I18n.t("crypter.key_image").trim());
		lblKeyImageSelected = new JLabel(I18n.t("app.no_file_selected"));

		btnCreept = new JButton("Creept");
		btnCreept.setMinimumSize(new Dimension(130, 34));
		btnCreept.setIcon(new ImageIcon(IconsPathConfigurator.ICON_CRYPT));
		btnCreept.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		btnCreept.setRequestFocusEnabled(false);

		btnDeCreept = new JButton("DeCreept");
		btnDeCreept.setMinimumSize(new Dimension(130, 34));
		btnDeCreept.setIcon(new ImageIcon(IconsPathConfigurator.ICON_DECRYPT));
		btnDeCreept.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		btnDeCreept.setRequestFocusEnabled(false);

		panelStatus = new JPanel();
		panelMainContainer.add(panelStatus, "w 0:900:"); // a long text never makes the window scroll
		// encryption settings on top, then what Creept (left) and DeCreept (right) need
		panelStatus.setLayout(new MigLayout("insets 6 12 2 12, fillx, hidemode 3, wrap 1, gapy 3", "[grow,fill]"));
		panelStatus.add(CrypterUi.sectionTitle(I18n.t("crypter.section_settings")));
		JPanel settingsRow = new JPanel(new MigLayout("insets 0, hidemode 3, gapx 8", "[][][][][][]24[][90:200:260][]24[][grow]", "[28!]"));
		settingsRow.setOpaque(false);
		panelStatus.add(settingsRow, "wmin 0");

		lblAesKeyStatic = new JLabel("Password:");
		lblAesKeyStatic.setForeground(new Color(255, 239, 213));
		settingsRow.add(lblAesKeyStatic, "cell 6 0");
		lblAesKeyStatic.setFont(Fonts.of("Segoe UI", Font.BOLD, 14));

		AESKEYtext = new JPasswordField();
		AESKEYtext.setPreferredSize(new Dimension(12, 25));
		AESKEYtext.setMinimumSize(new Dimension(12, 25));
		AESKEYtext.setHorizontalAlignment(SwingConstants.CENTER);
		AESKEYtext.setEchoChar(DEFAULT_PSW_CHAR);
		AESKEYtext.setFont(Fonts.of("Segoe UI", Font.PLAIN, 13));
		settingsRow.add(AESKEYtext, "cell 7 0, growx");
		AESKEYtext.setColumns(10);

		chckbxShowAesKey = new JCheckBox("");
		chckbxShowAesKey.setIcon(new ImageIcon(IconsPathConfigurator.ICON_INVISIBLE));
		chckbxShowAesKey.setSelectedIcon(new ImageIcon(IconsPathConfigurator.ICON_VISIBLE));
		chckbxShowAesKey.setRolloverIcon(chckbxShowAesKey.getIcon());
		chckbxShowAesKey.setOpaque(false);
		chckbxShowAesKey.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		chckbxShowAesKey.setForeground(Color.WHITE);
		chckbxShowAesKey.setFont(Fonts.of("Segoe UI", Font.PLAIN, 13));
		chckbxShowAesKey.setToolTipText(I18n.t("ui.show_or_hide_the_password"));
		settingsRow.add(chckbxShowAesKey, "cell 8 0");

		btnPasswordGenerator = new JButton(new ImageIcon(IconsPathConfigurator.ICON_KEYGEN_PSW));
		btnPasswordGenerator.setToolTipText(I18n.t("app.generate_password"));
		btnPasswordGenerator.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		btnPasswordGenerator.setFocusable(false);
		btnPasswordGenerator.putClientProperty("JButton.buttonType", "toolBarButton");
		btnPasswordGenerator.addActionListener(e -> openPasswordGenerator());
		settingsRow.add(btnPasswordGenerator, "cell 8 0");

		btnVault = various.common.light.gui.PasswordPicker.button(AESKEYtext, chosen -> AESKEYtext.setText(new String(chosen)));
		settingsRow.add(btnVault, "cell 8 0");

		iconInfoMode = new JLabel("");
		iconInfoMode.setIcon(new ImageIcon(IconsPathConfigurator.ICON_GEN_INFO));
		settingsRow.add(iconInfoMode, "cell 2 0");

		lblSelectedModeStatic = new JLabel("Mode:");
		lblSelectedModeStatic.setForeground(new Color(255, 239, 213));
		settingsRow.add(lblSelectedModeStatic, "cell 0 0");
		lblSelectedModeStatic.setFont(Fonts.of("Segoe UI", Font.BOLD, 14));

		comboModeCrypto = new JComboBox<CryptoMode>();
		comboModeCrypto.setPreferredSize(new Dimension(33, 24));
		comboModeCrypto.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		comboModeCrypto.setFont(Fonts.of("Segoe UI", Font.PLAIN, 15));
		settingsRow.add(comboModeCrypto, "cell 1 0, growx");
		// from the most secure mode to the least, each with its rating from 1 to 10 (see CrypterScore)
		comboModeCrypto.setModel(new DefaultComboBoxModel<CryptoMode>(CrypterScore.sortedModes().toArray(new CryptoMode[0])));
		comboModeCrypto.setRenderer(new javax.swing.DefaultListCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
				super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
				if (value instanceof CryptoMode) {
					CryptoMode m = (CryptoMode) value;
					SecurityRating rating = CrypterScore.of(m, settings, settings.hideInPicture);
					setText(I18n.tr(m.toString()) + (rating == null ? "" : "   " + rating.score + "/10"));
					setIcon(rating == null ? null : new CrypterScore.MeterIcon(rating.score));
					setHorizontalTextPosition(SwingConstants.LEADING);
					setIconTextGap(10);
				}
				return this;
			}
		});

		chckbxShuffle = new JCheckBox(I18n.t("crypter.shuffle_mode"));
		chckbxShuffle.setFont(Fonts.of("Segoe UI", Font.PLAIN, 15));
		chckbxShuffle.setIcon(IconsPathConfigurator.IMG_ICON_LIGHT_OFF);
		chckbxShuffle.setDisabledIcon(new ImageIcon(IconsPathConfigurator.ICON_DELETE));
		chckbxShuffle.setSelectedIcon(IconsPathConfigurator.IMG_ICON_LIGHT_ON);
		chckbxShuffle.setRolloverIcon(chckbxShuffle.getIcon());
		chckbxShuffle.setToolTipText(encapsulateInHtml(shuffleTooltip));
		chckbxShuffle.setOpaque(false);
		chckbxShuffle.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		chckbxShuffle.setForeground(Color.WHITE);

		settingsRow.add(chckbxShuffle, "cell 4 0");

		chckbxHashKey = new JCheckBox(I18n.t("crypter.hash_key"));
		chckbxHashKey.setFont(Fonts.of("Segoe UI", Font.PLAIN, 15));
		chckbxHashKey.setIcon(IconsPathConfigurator.IMG_ICON_LIGHT_OFF);
		chckbxHashKey.setDisabledIcon(new ImageIcon(IconsPathConfigurator.ICON_DELETE));
		chckbxHashKey.setSelectedIcon(IconsPathConfigurator.IMG_ICON_LIGHT_ON);
		chckbxHashKey.setDisabledSelectedIcon(new ImageIcon(IconsPathConfigurator.ICON_DELETE));
		chckbxHashKey.setRolloverIcon(chckbxHashKey.getIcon());
		chckbxHashKey.setToolTipText(encapsulateInHtml(hashedTooltip));
		chckbxHashKey.setOpaque(false);
		chckbxHashKey.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		chckbxHashKey.setForeground(Color.WHITE);

		settingsRow.add(chckbxHashKey, "cell 5 0");

		btnProtectionOptions = new JButton("Options...");
		btnProtectionOptions.setToolTipText(encapsulateInHtml(OptionDescriptions.crypterOption("Protection") + " " + OptionDescriptions.crypterOption("Folders")));
		btnProtectionOptions.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		btnProtectionOptions.setFocusable(false);
		btnProtectionOptions.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				CryptoMode current = (CryptoMode) comboModeCrypto.getSelectedItem();
				if (current != null && current != CryptoMode.CUSTOM && current.profile != null) {
					settings.loadFrom(settings.profileFor(current));
				}
				if (CrypterAdvancedDialog.show(thisPanel, settings)) {
					chckbxHidePicture.setSelected(settings.hideInPicture);
					savePictureChoice();
					customChosen = true;
					comboModeCrypto.setSelectedItem(CryptoMode.CUSTOM);
					refreshSecurityBadge();
				}
			}
		});
		btnProtectionOptions.setVisible(false);
		settingsRow.add(btnProtectionOptions, "cell 3 0");

		btnKeys = new JButton("Keys...");
		btnKeys.setToolTipText(encapsulateInHtml(I18n.tr("Public keys: your key pair and the people you send files to. They open the files with their own password, you never share yours.")));
		btnKeys.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		btnKeys.setFocusable(false);
		btnKeys.addActionListener(e -> KeysDialog.show(thisPanel));
		btnKeys.setVisible(false);
		settingsRow.add(btnKeys, "cell 3 0");

		settingsRow.add(lblSelectedInputStatic, "cell 9 0");
		settingsRow.add(lblKeyImageSelected, "cell 10 0, wmin 0");

		securityBadge = new SecurityBadge();
		panelStatus.add(securityBadge, "wmin 0");

		pictureRow = new JPanel(new MigLayout("insets 0, gapx 8, hidemode 3", "[][][][grow]"));
		pictureRow.setOpaque(false);
		chckbxKeyImage = new JCheckBox("With a key image");
		chckbxKeyImage.setOpaque(false);
		chckbxKeyImage.setForeground(Color.WHITE);
		chckbxKeyImage.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		chckbxKeyImage.setToolTipText(encapsulateInHtml(OptionDescriptions.crypterOption("StegaCREEPT key image")));
		chckbxKeyImage.addActionListener(e -> {
			settings.keyImage = chckbxKeyImage.isSelected();
			saveKeyImageChoice();
			refreshSecurityBadge();
			checkIfReadyToCode();
			updateModeInfoTooltip();
			if (settings.keyImage && srcKeyImageFile == null) {
				showDictionaryTab();
			}
		});
		pictureRow.add(chckbxKeyImage);
		chckbxHidePicture = new JCheckBox("Hide in a picture");
		chckbxHidePicture.setOpaque(false);
		chckbxHidePicture.setForeground(Color.WHITE);
		chckbxHidePicture.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		chckbxHidePicture.setToolTipText(encapsulateInHtml(OptionDescriptions.crypterOption("Hide in a picture")));
		chckbxHidePicture.addActionListener(e -> {
			settings.hideInPicture = chckbxHidePicture.isSelected();
			savePictureChoice();
		});
		JButton btnPicture = new JButton("Picture...");
		btnPicture.setFocusable(false);
		btnPicture.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		btnPicture.setToolTipText(encapsulateInHtml("The colour photo that will contain the encrypted data (it is not secret: any photo works)."));
		btnPicture.addActionListener(e -> {
			File f = KeysDialog.chooseCover(thisPanel);
			if (f != null) {
				useCoverPicture(f, true);
			}
		});
		lblPicture = new JLabel("no picture chosen");
		lblPicture.setForeground(new Color(160, 168, 176));
		pictureRow.add(chckbxHidePicture);
		pictureRow.add(btnPicture);
		pictureRow.add(lblPicture, "wmin 0");
		restorePictureChoice();

		// not shown: it holds the text of the buttons' tooltip
		labelFlagCodeReady = new JLabel("");


		JPanel creeptSide = new JPanel(new MigLayout("insets 0, fillx, hidemode 3, gapx 8, gapy 3", "[][grow,fill]"));
		creeptSide.setOpaque(false);
		creeptSide.add(CrypterUi.sectionTitle(I18n.t("crypter.creept_title")), "span 2, growx, wrap");
		creeptSide.add(btnCreept, "aligny center");
		pillsCreept = CrypterUi.pills(false);
		creeptSide.add(pillsCreept, "w 0:0:, aligny center, wrap");
		creeptSide.add(pictureRow, "skip 1, wmin 0");
		JPanel decreeptSide = new JPanel(new MigLayout("insets 0, fillx, gapx 8, gapy 3", "[grow,fill][]"));
		decreeptSide.setOpaque(false);
		decreeptSide.add(CrypterUi.sectionTitle(I18n.t("crypter.decreept_title")), "span 2, growx, wrap");
		pillsDecreept = CrypterUi.pills(true);
		decreeptSide.add(pillsDecreept, "w 0:0:, aligny center");
		decreeptSide.add(btnDeCreept, "aligny center");
		JPanel actions = new JPanel(new MigLayout("insets 0, fillx, gapx 24", "[grow,fill][grow,fill]", "[top]"));
		actions.setOpaque(false);
		actions.add(creeptSide, "w 0:0:, sg side, pushx, growx");
		actions.add(decreeptSide, "w 0:0:, sg side, pushx, growx");
		panelStatus.add(actions, "wmin 0, gaptop 4");

		scrollPanelTabImagePreview = new JScrollPane();
		scrollPanelTabImagePreview.setBorder(new LineBorder(new Color(192, 192, 192), 0));
		scrollPanelTabImagePreview.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
		scrollPanelTabImagePreview.getViewport().setBackground(Color.DARK_GRAY);

		leftSplitTopPanel = ToolStyle.card(new MigLayout("fill, insets 0, wrap 1, gapy 6", "[grow,fill]", "[][][grow,fill]"));

		// files to Creept (left, set with its pool) | tabs of the center (set with them)
		mainSplitTextAreaMain = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
		mainSplitTextAreaMain.setDividerLocation(leftWidth);
		mainSplitTextAreaMain.setContinuousLayout(true);
		mainSplitTextAreaMain.setMaximumSize(maxSplitPaneSize);

		// textArea<->fileDragDropperTree
		mainSplitTextAreaRight = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
		mainSplitTextAreaRight.setDividerLocation(parent.getMainFrame().getWidth()-rightWidth);
		mainSplitTextAreaRight.setLeftComponent(mainSplitTextAreaMain);
		mainSplitTextAreaRight.setContinuousLayout(true);
		mainSplitTextAreaRight.setMaximumSize(maxSplitPaneSize);
		panelMainContainer.add(mainSplitTextAreaRight, "w 0:900:, h 300:480:, grow");

		// initialize text areas
		initializeTextAreas();

		// initialize tree and panned events
		configureNstartTree();

		/** TREE FOR KEY IMAGES **/

		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				UIDefaults paneDefaults = new UIDefaults();
				paneDefaults.put("Tree.selectionBackground", Color.BLACK);
				/** TREE TO DRAG AND DROP SOURCE FILES **/
				treeSourcesDragAndDrop.putClientProperty("Nimbus.Overrides", paneDefaults);
				treeSourcesDragAndDrop.putClientProperty("Nimbus.Overrides.InheritDefaults", false);
				tree.setVisibleRowCount(10);
				// set custom graphic renderer to jtree
				// tree.setCellRenderer(new TreeCellRendererDark());
				tree.setBackground(UI_CONTENT);
				tree.putClientProperty("Nimbus.Overrides", paneDefaults);
				tree.putClientProperty("Nimbus.Overrides.InheritDefaults", false);
				scrollPaneTree.setViewportView(tree);
				tree.addTreeSelectionListener(treeListener);
				new TreeFileMouseListenerCrypter(currentConf, thisPanel);
			}
		});

		// ADD ACTION LISTENERS TO LINK ACTIONS //
		addHandlers();

		// new thread that updates jtree periodically
		GuiUtilsExtended.launchThreadSafeSwing(new Runnable() {

			@Override
			public void run() {
				while (!thisPanel.isKilled) {
					try {
						// refresh tree gui
						ChangeDTO changes = dictionaryMonitor.checkForEverithing();
						if(!changes.addedFiles.isEmpty() || !changes.removedFiles.isEmpty() || !changes.changedFiles.isEmpty()) {
							if(!changes.addedFiles.isEmpty()) {
								for(File changed : changes.addedFiles) {
									if(!dictionaryMonitor.monitoredFileList.contains(changed)) {
										dictionaryMonitor.monitoredFileList.add(changed);
									}
								}
							}
							refreshJTree();
						}
						Thread.sleep(1000);
					} catch (Exception e) {
						logger.error(e.toString());
						sleepQuietly(1000);
					}
				}
			}
		});

		// new thread keeps updated aeskey check and ReadyToCode label.
		// this thread will check (every second) the value contained in the textfield
		GuiUtilsExtended.launchThreadSafeSwing(new Runnable() {

			@Override
			public void run() {
				while(MainGUI.mainAppRunning) {

					try {
						// check the aes key and set jtextField color
						PasswordTint.apply(AESKEYtext, ToolStyle.isDark());
						refreshSecurityBadge();
						// set the label text according to selected mode
						checkIfReadyToCode();
						boolean idle = !isCoderUsed();
						btnCreept.setEnabled(idle && creeptFilesReady);
						btnDeCreept.setEnabled(idle && decreeptFilesReady);

						if(!isCoderUsed()) {
							enableSelectionButtons();
						}else {
							disableSelectionButtons();
						}

						Thread.sleep(200);
					} catch (Exception e) {
						logger.error(e.getMessage());
						sleepQuietly(1000);
					}

				}
			}
		});

		logger.info(this.getClass().getName() + " Started");

		// function to initialize values
		initialize();
		initGuiFromConfig();

		/*
		 * KEYBOARD SHORTCUTS - use custom listener
		 */
		shortcutsListener = new CrypterPanelShortcutsListener(thisPanel);
		KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(shortcutsListener);

		applyModernStyle();

		refreshRightSplitSize();
	}

	// Colors of the look and feel in use (the fallbacks are the ones of ScreepT Dark): cosmetic only.
	private static Color UI_PANEL, UI_CONTENT, UI_SEPARATOR, UI_BORDER, UI_ACCENT, UI_TEXT, UI_MUTED, UI_LINK;

	private static void loadPalette() {
		UI_PANEL = themeColor("Panel.background", 0x2B2D30);
		UI_CONTENT = themeColor("Tree.background", 0x1E1F22);
		UI_SEPARATOR = themeColor("Separator.foreground", 0x393B40);
		UI_BORDER = themeColor("Component.borderColor", 0x4E5157);
		UI_ACCENT = themeColor("Component.accentColor", 0x3574F0);
		UI_TEXT = themeColor("Label.foreground", 0xDFE1E5);
		UI_MUTED = ToolStyle.muted();
		UI_LINK = themeColor("Component.linkColor", ToolStyle.isDark() ? 0x548AF7 : 0x2460C8);
	}

	private static Color themeColor(String key, int fallback) {
		Color color = javax.swing.UIManager.getColor(key);
		return color != null ? new Color(color.getRGB()) : new Color(fallback);
	}

	/** The theme was changed while the panel is open: its colors follow */
	@Override
	public void updateUI() {
		super.updateUI();
		if (styled) {
			SwingUtilities.invokeLater(() -> {
				loadPalette();
				applyModernStyle();
				styleGuide();
				lastChecklist = "";
			});
		}
	}

	/**
	 * Restyles the panel with the ScreepT Dark palette: flat surfaces, hairline separators, a primary
	 * action button and a dashed drop zone. Only colors, fonts and borders change; the logic is untouched.
	 */
	private void applyModernStyle() {
		Font regular = Fonts.of("Segoe UI", Font.PLAIN, 13);
		Font bold = regular.deriveFont(Font.BOLD);
		javax.swing.border.Border hairline = BorderFactory.createLineBorder(UI_SEPARATOR, 1);

		setBackground(UI_PANEL);
		panelMainContainer.setBackground(UI_PANEL);
		mainScrollPane.getViewport().setBackground(UI_PANEL);

		lblSelectedInputStatic.setForeground(UI_MUTED);
		lblKeyImageSelected.setForeground(UI_LINK);
		styleActionButton(btnCreept, CREEPT_COLOR);
		styleActionButton(btnDeCreept, DECREEPT_COLOR);

		// status bar: password, mode, options and readiness message
		panelStatus.setBackground(UI_PANEL);
		lblAesKeyStatic.setForeground(UI_MUTED);
		lblSelectedModeStatic.setForeground(UI_MUTED);
		comboModeCrypto.setFont(regular);
		chckbxShuffle.setFont(regular);
		chckbxHashKey.setFont(regular);
		for (javax.swing.JCheckBox box : new javax.swing.JCheckBox[] { chckbxShuffle, chckbxHashKey, chckbxHidePicture, chckbxKeyImage }) {
			box.setForeground(UI_TEXT);
		}
		lblPicture.setForeground(coverPicture != null ? UI_TEXT : UI_MUTED);

		// left column: key dictionary and its toolbar, log and image preview tabs
		leftSplitTopPanel.setBackground(UI_PANEL);
		for (JButton button : new JButton[] { btnDispoKeyImg, btnGenerateKeyImg, btnGenerateKeyPsw }) {
			styleToolButton(button);
		}
		scrollPaneTree.setBorder(hairline);
		scrollPaneTree.getViewport().setBackground(UI_CONTENT);
		tree.setBackground(UI_CONTENT);

		centerTabs.putClientProperty("JTabbedPane.tabType", "underlined");
		scrollPaneLog.setBorder(hairline);
		textAreaLog.setBorder(null);
		textAreaLog.setBackground(UI_CONTENT);
		textAreaLog.setForeground(UI_TEXT);
		scrollPanelTabImagePreview.setBorder(hairline);
		scrollPanelTabImagePreview.getViewport().setBackground(UI_CONTENT);
		panelContainerKey.setBackground(UI_CONTENT);
		lblDisplayedKey.setForeground(UI_MUTED);
		lblDisplayedKey.setFont(regular);
		panelKeyImgDisp.setBackground(UI_CONTENT);
		panelKeyImgDisp.setBorder(hairline);

		// center: instructions and results
		textAreaMain.setBackground(UI_CONTENT);
		textAreaMain.setForeground(UI_TEXT);
		textAreaMain.setCaretColor(UI_MUTED);
		scrollPaneText.setBorder(hairline);

		// the two pools: the files to Creept (left, tinted blue) and to DeCreept (right, tinted like its button)
		stylePool(scrollPaneDragNDropSource, panelBackgroundDragSources, btnAddSourceFile, treeSourcesDragAndDrop, panelVDragNDropPane, CREEPT_COLOR, bold, hairline);
		stylePool(scrollPaneDecreeptSource, panelBackgroundDecreeptSources, btnAddDecreeptFile, treeDecreeptDragAndDrop, panelVDragNDropPaneDecreept, DECREEPT_COLOR, bold, hairline);

		// splitters: no frames, a little breathing room around the three columns
		for (javax.swing.JSplitPane split : new javax.swing.JSplitPane[] { mainSplitTextAreaMain, mainSplitTextAreaRight }) {
			split.setBorder(null);
			split.setBackground(UI_PANEL);
		}
		mainSplitTextAreaRight.setBorder(BorderFactory.createEmptyBorder(4, 8, 8, 8));
		styled = true;
	}

	/** Blue for Creept, teal for DeCreept (same family as the theme, readable with white text); coloured only while enabled */
	private static final Color CREEPT_COLOR = new Color(0x2F6FDE), DECREEPT_COLOR = new Color(0x178F7E);

	private void styleActionButton(JButton button, Color tint) {
		button.putClientProperty("JButton.buttonType", "roundRect");
		button.setBorder(javax.swing.UIManager.getBorder("Button.border"));
		button.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 14));
		button.setIconTextGap(8);
		for (java.beans.PropertyChangeListener l : button.getPropertyChangeListeners("enabled")) {
			if (l instanceof EnabledTint) {
				button.removePropertyChangeListener("enabled", l);
			}
		}
		EnabledTint listener = new EnabledTint(button, tint);
		button.addPropertyChangeListener("enabled", listener);
		listener.apply();
	}

	/** Keeps the colour of a button while it is enabled; a disabled one goes back to the theme */
	private static final class EnabledTint implements java.beans.PropertyChangeListener {
		private final JButton button;
		private final Color tint;

		EnabledTint(JButton button, Color tint) {
			this.button = button;
			this.tint = tint;
		}

		void apply() {
			if (button.isEnabled()) {
				button.setBackground(tint);
				button.setForeground(Color.WHITE);
			} else {
				button.setBackground(javax.swing.UIManager.getColor("Button.background"));
				button.setForeground(javax.swing.UIManager.getColor("Button.disabledText"));
			}
		}

		@Override
		public void propertyChange(java.beans.PropertyChangeEvent e) {
			apply();
		}
	}

	/** Background of a pool: the one of the card of the theme, moved just a hair towards the colour of its button */
	private static final class TintedCard extends JPanel implements javax.swing.Scrollable {
		private static final long serialVersionUID = 1L;
		private final Color tint;

		TintedCard(java.awt.LayoutManager layout, Color tint) {
			super(layout);
			this.tint = tint;
			setOpaque(false);
			setBorder(new EmptyBorder(10, 12, 10, 12));
		}

		// the width follows the pane (never wider than the column, so nothing goes under the divider); a short pane scrolls vertically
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
			return Math.max(16, visibleRect.height - 16);
		}

		@Override
		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight() {
			return getParent() instanceof javax.swing.JViewport && getParent().getHeight() > getPreferredSize().height;
		}

		@Override
		protected void paintComponent(java.awt.Graphics g0) {
			java.awt.Graphics2D g = (java.awt.Graphics2D) g0.create();
			try {
				g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
				Color back = javax.swing.UIManager.getColor("Panel.background");
				Color fore = javax.swing.UIManager.getColor("Label.foreground");
				Color card = back == null || fore == null ? new Color(128, 128, 128, 20) : ToolStyle.blend(back, fore, ToolStyle.isDark() ? 0.05f : 0.035f);
				// barely visible: 6% of the colour of the button
				g.setColor(ToolStyle.blend(card, tint, 0.06f));
				g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
				Color border = javax.swing.UIManager.getColor("Component.borderColor");
				g.setColor(border != null ? border : Color.GRAY);
				g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
			} finally {
				g.dispose();
			}
			super.paintComponent(g0);
		}
	}

	private void stylePool(JScrollPane scroll, TintedCard card, JButton add, JTree files, VirtualFileDropPane drop, Color tint, Font bold,
			javax.swing.border.Border hairline) {
		scroll.setBackground(UI_PANEL);
		scroll.setBorder(null);
		scroll.getViewport().setBackground(UI_PANEL);
		card.setBackground(UI_PANEL);
		styleToolButton(add);
		add.setFont(bold);
		files.setBackground(UI_CONTENT);
		java.awt.Container treeContainer = SwingUtilities.getAncestorOfClass(JScrollPane.class, files);
		if (treeContainer instanceof JScrollPane) {
			((JScrollPane) treeContainer).setBorder(hairline);
			((JScrollPane) treeContainer).getViewport().setBackground(UI_CONTENT);
		}
		drop.setBackground(UI_CONTENT);
		drop.setBorder(BorderFactory.createDashedBorder(UI_BORDER, 1.5f, 6f, 4f, true));
		drop.message.setForeground(UI_MUTED);
		card.repaint();
	}

	/** Avoids busy loops in the monitoring threads when something keeps failing (e.g. missing key dictionary folder). */
	private static void sleepQuietly(long millis) {
		try {
			Thread.sleep(millis);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private void styleToolButton(JButton button) {
		button.putClientProperty("JButton.buttonType", "roundRect");
		button.setBorder(javax.swing.UIManager.getBorder("Button.border"));
		button.setMargin(new java.awt.Insets(2, 4, 2, 4));
		button.setIconTextGap(4);
		button.setForeground(UI_TEXT);
		button.setBackground(javax.swing.UIManager.getColor("Button.background"));
	}

	@Override
	public void finalize() throws Throwable {
		super.finalize();
		isKilled = true;
	}

	public void resizeRightSplitter() {
		leftWidth = mainSplitTextAreaMain.getDividerLocation();
		final int max = mainApplication.getMainFrame().getWidth();
		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				rightWidth = (rightWidth < rightWidthMin) ? rightWidthMin : rightWidth;
				mainSplitTextAreaRight.setDividerLocation(max - rightWidth);
				refreshRightSplitSize();
			}
		});
	}

	private void addHandlers(){

		mainSplitTextAreaMain.addPropertyChangeListener(JSplitPane.DIVIDER_LOCATION_PROPERTY, new PropertyChangeListener() {
			@Override
			public void propertyChange(PropertyChangeEvent evt) {
				resizeRightSplitter();
			}
		});

		mainSplitTextAreaRight.addPropertyChangeListener(JSplitPane.DIVIDER_LOCATION_PROPERTY, new PropertyChangeListener() {
			@Override
			public void propertyChange(PropertyChangeEvent evt) {
				refreshRightSplitSize();
			}
		});


		// CREEPT ACTION LISTENER
		btnCreept.addActionListener(new ActionListener() {

			@Override
			public void actionPerformed(ActionEvent e) {

				CryptoMode chosen = (CryptoMode) comboModeCrypto.getSelectedItem();
				if (KeysDialog.refuseLegacyEncryption(thisPanel, chosen)) {
					return;
				}
				boolean publicKeys = chosen == CryptoMode.SECURE_PUBLIC;
				java.util.List<byte[]> recipients = null;
				if (publicKeys && (recipients = KeysDialog.recipients(thisPanel)) == null) {
					return;
				}
				java.io.File cover = null;
				if (settings.hideInPicture && !publicKeys) {
					if (coverPicture == null) {
						File f = KeysDialog.chooseCover(thisPanel);
						if (f == null || !useCoverPicture(f, true)) {
							return; // cancelled by user
						}
					}
					cover = coverPicture;
				}
				java.util.List<String> links = screept.crypter.engine.FileCrypter.linksOutside(panelVDragNDropPane.getTreeNodes());
				if (!links.isEmpty() && !dialogHelper.yesOrNo(I18n.fmt("crypter.links_outside", String.join("\n", links)), I18n.t("crypter.warning_title"))) {
					return;
				}
				// public keys need no password to encrypt (each recipient opens the file with its own)
				if (publicKeys || PasswordCheck.accept(currentConf.getAesOpt().getSecurityLevel(), AESKEYtext, dialogHelper)) {
					try {
						screeptManagerFoF.setHashed(chckbxHashKey.isSelected());
						screeptManagerFoF.setRecipients(recipients);
						screeptManagerFoF.setCoverPicture(cover);
						startOperation(AESKEYtext.getPassword(), CrypterPanel.this::cripterRunner);
					} catch (Throwable ex) {
						if (screeptManagerFoF.screepTManager != null) {
							screeptManagerFoF.screepTManager.disableProgressUpdater();
						}
						dialogHelper.error(I18n.t("crypter.ooops_an_error_occurred_see_log"), I18n.t("crypter.generic_error"));
						logger.error("Exception happened during creept", ex);
					}
				}

			}
		});


		// DECREEPT ACTION LISTENER
		btnDeCreept.addActionListener(new ActionListener() {

			@Override
			public void actionPerformed(ActionEvent e) {

				try {
					screeptManagerFoF.setHashed(chckbxHashKey.isSelected());
					screeptManagerFoF.setIdentityFile(KeysDialog.identityFile()); // used only by public key files
					startOperation(AESKEYtext.getPassword(), CrypterPanel.this::decripterRunner);
				}catch(Throwable ex) {
					if(screeptManagerFoF.screepTManager!=null) {
						screeptManagerFoF.screepTManager.disableProgressUpdater();
					}
					dialogHelper.error(I18n.t("crypter.ooops_an_error_occurred_see_log"), I18n.t("crypter.generic_error"));
					logger.error("Exception happened during decreept!", ex);
				}

			}
		});

		// CHANGED MODE LISTENER
		comboModeCrypto.addActionListener(new ActionListener() {

			@Override
			public void actionPerformed(ActionEvent e) {
				CryptoMode modality = (CryptoMode)comboModeCrypto.getSelectedItem();

				boolean engineMode = modality.profile != null;
				// engine modes have no legacy shuffle/hash switches: their options live in "Protection options"
				chckbxShuffle.setVisible(!engineMode);
				chckbxHashKey.setVisible(!engineMode);
				btnProtectionOptions.setVisible(engineMode);
				pictureRow.setVisible(engineMode && modality != CryptoMode.SECURE_PUBLIC);
				chckbxKeyImage.setVisible(modality != CryptoMode.CUSTOM);
				if (modality == CryptoMode.CUSTOM && !customChosen) {
					customChosen = CrypterAdvancedDialog.show(thisPanel, settings);
				}
				refreshSecurityBadge();

				if (modality.isAES() && !engineMode){
					chckbxHashKey.setEnabled(true);
					chckbxHashKey.setForeground(UI_TEXT);
				} else {
					chckbxHashKey.setEnabled(false);
					chckbxHashKey.setForeground(UI_MUTED);
				}

				// update configuration reference
				currentConf.getAesOpt().setFlagAes(modality.AES);
				currentConf.getSteganOpt().setFlagSteg(modality.STEG);
				mode = modality;
				updateModeInfoTooltip();
				if (modeListenerArmed && !engineMode && thisPanel.isShowing()) {
					warnLegacyMode();
				}
				if (modeListenerArmed && needsKeyImage(modality)) {
					showDictionaryTab(); // the mode asks for a key image: the dictionary to choose it from
				}
			}
		});
		CryptoMode mode = CryptoMode.getModeFromBoolean(currentConf.getAesOpt().isFlagAes(), currentConf.getSteganOpt().isFlagSteg());
		mode = restoreProtectionChoice(mode);
		if (mode == CryptoMode.SECURE_KEYIMAGE) { // saved by a version where the key image was a mode of its own
			mode = CryptoMode.SECURE_256;
			settings.keyImage = true;
		}
		chckbxKeyImage.setSelected(settings.keyImage);
		if (((DefaultComboBoxModel<CryptoMode>) comboModeCrypto.getModel()).getIndexOf(mode) < 0) {
			mode = CryptoMode.SECURE_256;
		}
		comboModeCrypto.setSelectedItem(mode);
		mode = (CryptoMode) comboModeCrypto.getSelectedItem();
		modeListenerArmed = true; // from now on only the choices of the user

		// ULTRA-SECURE - CHECKBOX LISTENER
		chckbxShuffle.addActionListener(new ActionListener() {

			@Override
			public void actionPerformed(ActionEvent e) {
				currentConf.getSteganOpt().setUltraSecure(chckbxShuffle.isSelected() && chckbxShuffle.isEnabled());
				updateShuffleTooltip();
			}
		});

		// HASH KEY - CHECKBOX LISTENER
		chckbxHashKey.addActionListener(new ActionListener() {

			@Override
			public void actionPerformed(ActionEvent e) {
				currentConf.getAesOpt().setHashKey(chckbxHashKey.isSelected() && chckbxHashKey.isEnabled());
				updateHashedTooltip();
			}
		});

		// SHOW/HIDE PASSWORD
		chckbxShowAesKey.addActionListener(new ActionListener() {

			@Override
			public void actionPerformed(ActionEvent e) {
				if (chckbxShowAesKey.isSelected()) {
					AESKEYtext.setEchoChar((char) 0);
				}else {
					AESKEYtext.setEchoChar(DEFAULT_PSW_CHAR);
				}
			}
		});

		// SELECT SINGLE FILE LISTENERS (one for each pool)
		btnAddSourceFile.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {

				// select input file or directory with fileChooser
				File selected = MainGuiGeneralAppStarter.fileDialogHelper.fileAndDirRead(thisPanel);
				addNewSourceFile(selected);
			}
		});
		btnAddDecreeptFile.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				addSourceTo(panelVDragNDropPaneDecreept, MainGuiGeneralAppStarter.fileDialogHelper.fileAndDirRead(thisPanel));
			}
		});

		// SELECT DISPOSABLE KEY IMAGE LISTENER
		btnDispoKeyImg.addActionListener(new ActionListener() {

			@Override
			public void actionPerformed(ActionEvent e) {

				File dispoImgFile;
				try {
					dispoImgFile = MainGuiGeneralAppStarter.fileDialogHelper.fileImgRead(thisPanel, "png");
					if (dispoImgFile != null) {
						useAsKeyImage(dispoImgFile);
						loadInfo(dispoImgFile);
					}
				} catch (Exception e1) {
					showMessageImageNotSupported();
				}
			}
		});

		// CREATE NEW KEY IMAGE LISTENER
		btnGenerateKeyImg.addActionListener(new ActionListener() {

			@Override
			public void actionPerformed(ActionEvent e) {
				mainApplication.menu.getMntmgenerateKeyImageSub().doClick(0);
			}
		});

		// CREATE NEW PASSWORD LISTENER
		btnGenerateKeyPsw.addActionListener(new ActionListener() {

			@Override
			public void actionPerformed(ActionEvent e) {
				openPasswordGenerator();
			}
		});
	}

	/** The generator for the password field of this panel: both buttons open it the same way, with Insert */
	private void openPasswordGenerator() {
		CryptoMode m = (CryptoMode) comboModeCrypto.getSelectedItem();
		// only the Legacy modes are limited to 16 characters
		gui.commons.frameutils.frame.GeneratePasswordFrame.openForInsert(mainApplication.getMainFrame(),
				m != null && m.profile == null ? (Integer) AesCipher.limit : null, AESKEYtext::setText);
	}

	private void refreshRightSplitSize() {
		int max = mainApplication.getMainFrame().getWidth();
		rightWidth = max - mainSplitTextAreaRight.getDividerLocation();
	}


////	/////////////////////////////////
		// USEFUL METHODS //
		////////////////////

	public boolean isFileAlreadyLoadedInRoot(File toCheck) {
		return panelVDragNDropPane.isFileAlreadyPresent(toCheck);
	}

	private void appendMainTextArea(String text) {
		try {
			textAreaMain.append(text);
			textAreaMain.setCaretPosition(textAreaMain.getDocument().getLength()-1);
			if (guideShown && centerTabs != null) {
				centerTabs.setSelectedComponent(scrollPaneText); // an operation started: show its output
			}
		} catch (Exception e) {
			logger.warn("Error while trying to append output to main text area", e);
		}
	}

	private void appendLogTextArea(String text) {
		try {
			textAreaLog.append(text);
			textAreaLog.setCaretPosition(textAreaLog.getDocument().getLength()-1);
		} catch (Exception e) {
			logger.warn("Error while trying to append output to main text area", e);
		}
	}

	/**
	 * Runs an operation on its own thread with the password and the key image of this moment: what is typed or chosen while it runs must
	 * not change the key of the files still to do. One operation at a time.
	 */
	private void startOperation(char[] password, java.util.function.BiFunction<char[], File, Runnable> operation) {
		if (isCoderUsed()) {
			return;
		}
		Runnable run = operation.apply(password, srcKeyImageFile);
		operationRunning = true;
		btnCreept.setEnabled(false);
		btnDeCreept.setEnabled(false);
		disableSelectionButtons();
		new Thread(() -> {
			try {
				run.run();
			} catch (RuntimeException | Error ex) {
				logger.error("The operation stopped", ex);
				if (generalProgress != null) {
					generalProgress.forceClose();
				}
				dialogHelper.error(ex instanceof OutOfMemoryError ? I18n.t("err.out_of_memory") : I18n.t("crypter.ooops_an_error_occurred_see_log"),
						I18n.t("crypter.generic_error"));
			} finally {
				java.util.Arrays.fill(password, '\0');
				operationRunning = false;
			}
		}, "Creept-operation").start();
	}

	private Runnable decripterRunner(char[] password, File keyImage) {
		Runnable afterComplete = takeAfterComplete(panelVDragNDropPaneDecreept.getTreeNodes());
		return new Runnable() {

			@Override
			public void run() {

				File destinationDir = null;
				// retrieve source file array from the pool of the files to DeCreept
				srcFiles = panelVDragNDropPaneDecreept.getTreeNodes();

				int where = dialogHelper.choose(I18n.t("crypter.decrypt_where_question"), I18n.t("crypter.decrypt_where_title"),
						I18n.t("crypter.decrypt_where_folder"), I18n.t("crypter.decrypt_where_temporary"));
				if (where < 0) {
					return; // cancelled by user
				}
				boolean temporary = where == 1;
				if (temporary) {
					appendMainTextArea(I18n.t("crypter.decripted_files_will_be_exported_to"));
					// temporary mode: a folder of the user profile, wiped when ScreepT closes
					destinationDir = new File(GeneralConfig.TEMP_DECRIPTED_ROOT_PATH);
				} else {
					appendMainTextArea(I18n.t("crypter.waiting_input_from_user"));
					// get output asking to user
					destinationDir = MainGuiGeneralAppStarter.fileDialogHelper.directoWrite(parentFrame, null, false); // never remembered: it is where the plain data goes
					appendMainTextArea(I18n.t("crypter.chosen_input") + destinationDir + "\n\n");
				}

				CrypterBatchOutcome outcome = new CrypterBatchOutcome();

				// first recognize selected combo Mode selected
				final CryptoMode mode = (CryptoMode) comboModeCrypto.getSelectedItem();
				generalProgress = null;

				if (destinationDir != null) {

					generalProgress = new UpdateProgressPanelCrypter(true);
					generalProgress.setLocationRelativeTo(parentFrame);
					screeptManagerFoF.setGeneralProgress(generalProgress);
					generalProgress.toFront();

					Date now = new Date();
					String date = dateFormatter.format(now);
					destinationDir = new File(destinationDir.getAbsolutePath() + "/" + date);

					if (!destinationDir.exists()) {
						destinationDir.mkdirs();
					}
					if (temporary) {
						TempDecryptedFiles.hold(destinationDir);
					}
				}

				StringBuilder builder = new StringBuilder();
				int nFilesSource = srcFiles.length;
				int nProgrFile = 0;

				for (File currentFile : srcFiles) {
					if (outcome.isInterrupted()) {
						break;
					}
					if (currentFile != null && !currentFile.exists() && destinationDir != null) {
						outcome.record(currentFile, null);
					}

					if (currentFile != null && currentFile.exists() && destinationDir != null) {

						builder.append(I18n.t("crypter.starting_conversion_of_file")).append(nProgrFile + 1).append("/").append(nFilesSource).append(" [")
								.append(currentFile.getName()).append("]");
						int progressPerc = nProgrFile * 100 / nFilesSource;

						if (nProgrFile == 0)
							progressPerc = 1;

						if (srcFiles.length > 1) {
							generalProgress.update(progressPerc - 1, builder.toString(), true);
						} else {
							generalProgress.update(50, builder.toString(), true);
							generalProgress.getGeneralBar().setIndeterminate(true);
							generalProgress.getGeneralBar().setStringPainted(false); // nobody knows how much is left: no made up percentage
						}

						appendLogTextArea(builder.toString());
						builder.setLength(0);
						nProgrFile++;

						boolean shuffle = chckbxShuffle.isSelected() && chckbxShuffle.isEnabled();
						CrypterResultDTO result = null;
						try {
							result = screeptManagerFoF.decrYpt(mode, currentFile, destinationDir, password.clone(), keyImage, shuffle);
						} catch (Exception | OutOfMemoryError e) {
							logger.error("There was an exception:", e);
							result = null;
						}
						outcome.record(currentFile, result);
						appendMainTextArea(screeptManagerFoF.getOutputStats());
					}
				}

				CrypterResultDTO result = outcome.result();

				if (generalProgress != null) {
					generalProgress.update(100, null, true);
				}
				if (!outcome.report.clean()) {
					String warning = I18n.fmt("crypter.folder_check", outcome.report.missing, outcome.report.renamed, outcome.report.foreign);
					dialogHelper.warn(warning, (String) null);
					appendLogTextArea("\n" + warning);
				}
				if (!outcome.report.skipped.isEmpty()) {
					String warning = outcome.skippedReport();
					dialogHelper.warn(warning, (String) null);
					appendLogTextArea("\n" + warning);
				}
				// INFORM USER ABOUT ESIT OF DECRYPT OPERATION
				if (result.resultOK) {
					String msg = I18n.t("crypter.operation_completed_succesfully_do_you_want");
					if (dialogHelper.yesOrNo(msg, I18n.t("crypter.done_title"))) {
						removeTreeFiles(true);
					}

					appendLogTextArea("\n" + msg);
					srcFile = null;

				} else {
					if(result.interrupted) {
						String msg = I18n.t("crypter.process_interrupted");
						dialogHelper.info(msg, (String)null);
						appendLogTextArea("\n" + msg);

						askUserIfWantsToDelete(destinationDir);

					} else if (destinationDir != null) {
						String msg = I18n.t("crypter.something_went_wrong") + outcome.failureReport();
						dialogHelper.error(msg, I18n.t("crypter.an_error_occurred"));
						appendLogTextArea("\n" + msg);

						if (outcome.succeeded() == 0) { // the good results of the other files are kept
							askUserIfWantsToDelete(destinationDir);
						}
					} else {
						// cancelled by user: no message needed
					}

				}

				showOutputTab();

				if (temporary) {
					tempDecrypted.remember(destinationDir);
				}

				if (result.resultOK) {
					appendMainTextArea(I18n.t("crypter.completed"));
				}

				outputsPanel.registerDecrypted(destinationDir);
				if (result.resultOK) {
					showGeneratedTab();
				}
				runRunnableImpExp(result.resultOK, destinationDir, afterComplete);
			}
		};
	}

	/** Before encrypting into a picture: data that does not fit needs several copies of it, ask first. */
	private boolean confirmPictureCopies() {
		File cover = coverPicture;
		if (!settings.hideInPicture || cover == null || comboModeCrypto.getSelectedItem() == CryptoMode.SECURE_PUBLIC) {
			return true;
		}
		long data = 0, copies = 0;
		boolean split = false;
		for (File f : panelVDragNDropPane.getTreeNodes()) {
			if (f == null || !f.exists()) {
				continue;
			}
			try {
				long size = screept.crypter.engine.FileCrypter.estimateHiddenSize(f);
				long n = screept.crypter.engine.FileCrypter.copiesFor(size, coverCapacity);
				if (n > screept.crypter.engine.FileCrypter.MAX_COPIES) {
					dialogHelper.error(I18n.fmt("crypter.picture_too_many_copies", cover.getName(), screept.crypter.engine.FileCrypter.MAX_COPIES),
							I18n.t("msg.hide_in_picture"));
					return false;
				}
				data += size;
				copies += n;
				split |= n > 1;
			} catch (java.io.IOException e) {
				logger.warn("Cannot measure " + f.getName() + ": " + e.getMessage());
			}
		}
		if (!split) {
			return true;
		}
		// a PNG of a photo takes about 2 bytes per pixel; the capacity is 3/32 byte per pixel
		long diskBytes = copies * coverCapacity * 64 / 3;
		return dialogHelper.yesOrNo(I18n.fmt("crypter.picture_split_question", ToolStyle.size(data), cover.getName(),
				ToolStyle.size(coverCapacity), copies, ToolStyle.size(diskBytes)), I18n.t("msg.hide_in_picture"));
	}

	private Runnable cripterRunner(char[] password, File keyImage) {
		Runnable afterComplete = takeAfterComplete(panelVDragNDropPane.getTreeNodes());
		return new Runnable() {

			@Override
			public void run() {
				if (!confirmPictureCopies()) {
					return; // cancelled by user
				}
				textAreaMain.setText(I18n.t("crypter.waiting_input_from_user"));

				// get output asking to user
				File destinationDir = chooseCreeptDestination();

				appendMainTextArea(I18n.t("crypter.chosen_input") + destinationDir + "\n\n");

				// retrieve source file array from dragNDrop panel
				srcFiles = panelVDragNDropPane.getTreeNodes();

				CrypterBatchOutcome outcome = new CrypterBatchOutcome();

				// first recognize selected combo Mode selected
				final CryptoMode mode = (CryptoMode)comboModeCrypto.getSelectedItem();

				generalProgress = null;

				if (destinationDir!= null) {

					generalProgress = new UpdateProgressPanelCrypter(true);
					generalProgress.setLocationRelativeTo(parentFrame);
					screeptManagerFoF.setGeneralProgress(generalProgress);
					generalProgress.toFront();

					Date now = new Date();
					String date = dateFormatter.format(now);
					destinationDir = new File(destinationDir.getAbsolutePath() + "/" + date);

					if (!destinationDir.exists()) {
						destinationDir.mkdirs();
					}
				}

				StringBuilder builder = new StringBuilder();
				int nFilesSource = srcFiles.length;
				int nProgrFile = 0;

				for (File currentFile : srcFiles) {
					if (outcome.isInterrupted()) {
						break;
					}
					if (currentFile != null && !currentFile.exists() && destinationDir != null) {
						outcome.record(currentFile, null);
					}

					if (currentFile != null && currentFile.exists() && destinationDir != null) {

						builder.append(I18n.t("crypter.starting_conversion_of_file")).append(nProgrFile+1).append("/").append(nFilesSource)
						.append(" [").append(currentFile.getName()).append("]");
						int progressPerc = nProgrFile*100/nFilesSource;
						if(nProgrFile == 0)
							progressPerc = 1;

						if (srcFiles.length > 1) {
							generalProgress.update(progressPerc - 1, builder.toString(), true);
						} else {
							generalProgress.update(50, builder.toString(), true);
							generalProgress.getGeneralBar().setIndeterminate(true);
							generalProgress.getGeneralBar().setStringPainted(false); // nobody knows how much is left: no made up percentage
						}

						appendLogTextArea(builder.toString());
						builder.setLength(0);
						nProgrFile ++;

						boolean shuffle = chckbxShuffle.isSelected() && chckbxShuffle.isEnabled();
						CrypterResultDTO result = null;
						try {
							screeptManagerFoF.setOutputMode(settings.outputMode);
							screeptManagerFoF.setProfileOverride(settings.profileFor(mode));
							result = screeptManagerFoF.crYpt(mode, currentFile, destinationDir, password.clone(), keyImage, shuffle);
							if (result.resultOK) {
								saveProtectionChoice(mode);
							}
						} catch (Exception | OutOfMemoryError e) {
							logger.error("There was an exception:", e);
							result = null;
						}
						outcome.record(currentFile, result);
						appendMainTextArea(screeptManagerFoF.getOutputStats());
					}
				}

				CrypterResultDTO result = outcome.result();

				if (generalProgress != null) {
					generalProgress.update(100, null, true);
				}
				// INFORM USER ABOUT ESIT OF CRYPT OPERATION
				if(result.resultOK) {
					String msg = I18n.t("crypter.operation_completed_succesfully_do_you_want");
					if(dialogHelper.yesOrNo(msg,I18n.t("crypter.done_title"))) {
						removeTreeFiles(false);
					}

					logger.info(msg);
					appendLogTextArea("\n" + msg);

					srcFile = null;

				}else {
					if(result.interrupted) {
						String msg = I18n.t("crypter.process_interrupted");
						dialogHelper.info(msg, I18n.t("crypter.process_interrupted_2"));
						appendLogTextArea("\n" + msg);

						askUserIfWantsToDelete(destinationDir);

					} else if(destinationDir != null) {
						String msg = I18n.t("crypter.something_went_wrong") + outcome.failureReport();
						dialogHelper.error(msg,I18n.t("crypter.an_error_occurred"));
						logger.error(msg);
						appendLogTextArea("\n" + msg);

						if (outcome.succeeded() == 0) { // the good results of the other files are kept
							askUserIfWantsToDelete(destinationDir);
						}
					}
					else{
						// cancelled by user: no message needed
					}
				}

				showOutputTab();

				if (result.resultOK) {
					appendMainTextArea(I18n.t("crypter.completed"));
				}

				outputsPanel.registerEncrypted(destinationDir);
				if (result.resultOK) {
					showGeneratedTab();
				}
				runRunnableImpExp(result.resultOK, destinationDir, afterComplete);
			}
		};
	}

	/** After a successful run: the results in front (queued, so it comes after the switches to the text output) */
	private void showGeneratedTab() {
		SwingUtilities.invokeLater(() -> centerTabs.setSelectedComponent(outputsPanel));
	}

	/** Asks where to save the encrypted files, starting from the folder used the last time */
	private File chooseCreeptDestination() {
		String last = currentConf.getSafeStringConf(INItializer.AES_OPT, "creeptLastDestination", "");
		File chosen = MainGuiGeneralAppStarter.fileDialogHelper.directoWrite(parentFrame, last.isEmpty() ? null : new File(last), false);
		if (chosen != null) {
			currentConf.writeSingleValue(INItializer.AES_OPT, "creeptLastDestination", chosen.getAbsolutePath());
		}
		return chosen;
	}

	private void askUserIfWantsToDelete(File resultDirectory) {
		if(resultDirectory != null && resultDirectory.isDirectory()) {
			int written = TempDecryptedFiles.filesIn(resultDirectory).size();
			if (written == 0) { // nothing was produced: no question and no empty folder left behind
				FileWorker.deleteDirContentRecursive(resultDirectory);
				resultDirectory.delete();
				return;
			}
			logger.debug("Asking to user if he wants to delete directory: " + resultDirectory);
			if(dialogHelper.confirmDelete(I18n.fmt("crypter.delete_partial_question", written, resultDirectory), I18n.t("crypter.delete_content"))) {
				boolean result = FileWorker.deleteDirContentRecursive(resultDirectory);

				if(result) {
					dialogHelper.info(resultDirectory + I18n.t("crypter.s_content_deleted"), I18n.t("crypter.directory_cleaned"));
				} else {
					dialogHelper.warn(I18n.t("crypter.cannot_delete_all_content_in") + resultDirectory, I18n.t("crypter.cannot_clean_directory"));
					GuiUtilsExtended.openInFileSystem(resultDirectory);
				}
			}
		}
	}

	private void runRunnableImpExp(boolean resultOK, File destinationDir, Runnable afterComplete) {
		if(resultOK) {
			setCompletedDirectoryImportExport(destinationDir);
			if(getCompletedDirectoryImportExport() != null && afterComplete != null) {
				SwingUtilities.invokeLater(afterComplete);
			}
		}
	}

	private void initializeTextAreas() {
		scrollPaneLog = new JScrollPane();
		scrollPaneLog.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
		scrollPaneLog.setBorder(new LineBorder(new Color(0, 0, 0), 1, true));

		textAreaLog = new JTextArea();
		textAreaLog.setMinimumSize(new Dimension(50, 28));
		textAreaLog.setBorder(new LineBorder(new Color(0, 0, 0)));
		textAreaLog.setWrapStyleWord(true);
		textAreaLog.setRequestFocusEnabled(false);
		textAreaLog.setLineWrap(true);
		textAreaLog.setEditable(false);
		textAreaLog.setBackground(new Color(20,20,20));
		textAreaLog.setForeground(new Color(210,210,210));
		scrollPaneLog.setViewportView(textAreaLog);
		textAreaLog.setMargin(new Insets(10, 10, 10, 10));
		textAreaLog.revalidate();
		textAreaLog.repaint();
		textAreaLog.setText(I18n.t("crypter.welcome_to_screept_are_you_ready"));

		panelContainerKey = new JPanel();
		panelContainerKey.setBackground(Color.DARK_GRAY);
		panelContainerKey.setBorder(new LineBorder(new Color(0, 0, 0), 0));
		scrollPanelTabImagePreview.setViewportView(panelContainerKey);
		panelContainerKey.setLayout(new MigLayout(
				"",
				"[100,center,grow]",
				"[:20:20][200px,grow,top]"));

		lblDisplayedKey = new JLabel(I18n.t("crypter.to_see_image_right_click_on"));
		lblDisplayedKey.setForeground(Color.YELLOW);
		lblDisplayedKey.setHorizontalAlignment(SwingConstants.RIGHT);
		lblDisplayedKey.setFont(new Font("SansSerif", Font.BOLD, 12));
		panelContainerKey.add(lblDisplayedKey, "cell 0 0,alignx center,aligny top");

		panelKeyImgDisp = new JPanel();
		panelKeyImgDisp.setBorder(new LineBorder(Color.LIGHT_GRAY));
		panelKeyImgDisp.setMinimumSize(new Dimension(100, 200));
		panelKeyImgDisp.setBounds(new Rectangle(0, 0, 400, 0));
		panelKeyImgDisp.setBackground(Color.BLACK);
		panelContainerKey.add(panelKeyImgDisp, "cell 0 1,grow");
		panelKeyImgDisp.setLayout(new GridLayout(1, 0, 0, 0));

		textAreaMain = new JTextArea();
		textAreaMain.setBackground(new Color(30,30,30));
		textAreaMain.setForeground(new Color(230,230,230));
		textAreaMain.setRequestFocusEnabled(true);
		textAreaMain.setCaretColor(Color.LIGHT_GRAY);
		textAreaMain.setEditable(false);
		textAreaMain.setEnabled(true);
		textAreaMain.setMargin(new Insets(10, 15, 10, 10));
		textAreaMain.setMaximumSize(maxBodySize);
		textAreaMain.setWrapStyleWord(true);
		textAreaMain.setLineWrap(true);

		scrollPaneText = new JScrollPane();
		scrollPaneText.setViewportView(textAreaMain);
		scrollPaneText.setMaximumSize(maxBodySize);
		scrollPaneText.setWheelScrollingEnabled(true);
		scrollPaneText.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
		scrollPaneText.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
		scrollPaneText.setBorder(new LineBorder(new Color(128, 128, 128), 2));
		centerTabs = new JTabbedPane(JTabbedPane.TOP);
		centerTabs.addTab(I18n.t("crypter.tab_guide"), buildGuideScroll());
		centerTabs.addTab(I18n.t("crypter.tab_output"), scrollPaneText);
		centerTabs.addTab(I18n.t("crypter.section_dictionary"), leftSplitTopPanel); // always there: the image dictionary
		centerTabs.addTab(I18n.t("crypter.img_preview"), scrollPanelTabImagePreview);
		centerTabs.addTab(I18n.t("crypter.screept_log"), scrollPaneLog);
		centerTabs.addTab(I18n.t("crypter.tab_generated"), outputsPanel);
		centerTabs.addTab(I18n.t("crypter.tab_research"), buildResearchTab());
		mainSplitTextAreaMain.setRightComponent(centerTabs);
//		panelMainContainer.add(scrollPaneText, "cell 2 2 1 4,grow");

		textAreaMain.setText(I18n.t("crypter.welcome_to_screept_are_you_ready_2"));
		textAreaMain.setCaretPosition(0);
		guideShown = true;
		textAreaMain.revalidate();
		textAreaMain.repaint();
	}

	/** The research paper, a section of the guide. Loaded the first time the tab is opened: most sessions never do. */
	private JPanel buildResearchTab() {
		final JPanel holder = new JPanel(new java.awt.BorderLayout());
		centerTabs.addChangeListener(e -> {
			if (centerTabs.getSelectedComponent() == holder && holder.getComponentCount() == 0) {
				gui.commons.frameutils.html.HtmlViewerPanel viewer = new gui.commons.frameutils.html.HtmlViewerPanel(true);
				viewer.loadSection(gui.commons.help.GuideAnchors.CREEPT_RESEARCH, screept.gui.frames.TutorialFrame.guideFile(),
						new File(resources.GeneralConfig.SCREEPT_TUTORIAL_HTML_PATH));
				holder.add(viewer, java.awt.BorderLayout.CENTER);
				holder.revalidate();
			}
		});
		return holder;
	}

	/** The instructions, as a rendered page in the selected language (text in the i18n packs: crypter.guide_html). */
	private JScrollPane buildGuideScroll() {
		guidePane = new javax.swing.JEditorPane();
		guidePane.setEditable(false);
		styleGuide();
		JScrollPane sp = new JScrollPane(guidePane);
		sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		sp.getVerticalScrollBar().setUnitIncrement(18);
		return sp;
	}

	private void styleGuide() {
		javax.swing.text.html.HTMLEditorKit kit = new various.common.light.gui.IsolatedHtmlKit();
		javax.swing.text.html.StyleSheet css = kit.getStyleSheet();
		String text = hex(UI_TEXT);
		css.addRule("body { font-family: 'Segoe UI', SansSerif; font-size: 13pt; color: " + text + "; margin: 14px 18px 14px 18px; }");
		css.addRule("h2 { color: " + text + "; font-size: 19pt; margin-bottom: 4px; }");
		css.addRule("h3 { color: " + hex(UI_LINK) + "; font-size: 14pt; margin-top: 14px; margin-bottom: 2px; }");
		css.addRule("b { color: " + text + "; }");
		css.addRule("i { color: " + hex(UI_MUTED) + "; }");
		css.addRule("li { margin-bottom: 5px; }");
		css.addRule("p { margin-top: 4px; margin-bottom: 4px; }");
		guidePane.setEditorKit(kit);
		guidePane.setBackground(UI_CONTENT);
		CrypterGuide.Palette palette = new CrypterGuide.Palette();
		palette.text = UI_TEXT;
		palette.muted = UI_MUTED;
		palette.link = UI_LINK;
		palette.content = UI_CONTENT;
		palette.accent = UI_ACCENT;
		guidePane.setText("<html><body>" + CrypterGuide.html(palette) + "</body></html>");
		guidePane.setCaretPosition(0);
	}

	private static String hex(Color color) {
		return String.format("#%06x", color.getRGB() & 0xFFFFFF);
	}

	private String getInstructionsText() {
		StringBuilder builder = new StringBuilder();
		try {
			String str = FileWorker.readFileAsString(new File(GeneralConfig.CREEPTER_INSTRUCTIONS_FILE));
			builder.append(str);
		} catch (IOException e) {

			logger.error("Cannot read initial string from folder: " + GeneralConfig.CREEPTER_FOLDER, e);
			builder.append(I18n.t("crypter.1_load_source_files_or_drop"))
			   .append(I18n.t("crypter.2_choose_a_modality_between_only"))
			   .append(I18n.t("crypter.2a_if_complete_or_steg_mode"))
		 	   .append(I18n.t("crypter.3_enter_a_password_in_the"))
		 	   .append(I18n.t("crypter.4_press_creept_or_drecreept_to"))
		       .append(I18n.t("crypter.ps_tooltips_are_your_friends_just"));
		}

		return builder.toString();
	}

	public void configureNstartTree() {

		/** TREE FOR KEY IMAGES **/

		treeModel = new FileTreeModel(KEY_DICTIONARY_FILE);
		tree= new JTree(treeModel);
		tree.setBorder(null);
		tree.setRequestFocusEnabled(false);
		tree.setFont(new Font("SansSerif", Font.BOLD, 14));
		treeListener = new TreeSelectionListener() {

			@Override
			public void valueChanged(TreeSelectionEvent e) {
				try {
					String msg;
					File thisFile = (File)tree.getLastSelectedPathComponent();
					if (thisFile != null) {
						if (thisFile.isDirectory()) {
							msg = I18n.t("crypter.directory_selected") + thisFile.getName();
							appendLogTextArea("\n" + msg);
						} else {
							if (FilenameUtils.getExtension(thisFile.getAbsolutePath()).equals("png")) {
								msg = I18n.t("crypter.png_key_recognized") + thisFile.getName() + I18n.t("crypter.size") + ConversionUtils.coolFileSize(thisFile) + I18n.t("crypter.path")
										+ thisFile.getAbsolutePath();
								appendLogTextArea("\n" + msg);
							} else {
								msg = I18n.t("crypter.file_not_recognized_as_key") + thisFile.getName();
								appendLogTextArea("\n" + msg);
							}
						}
					}
				} catch (Exception e1) {
					logger.warn("Error in value changed listener: ", e1);
				}
				new TreeFileMouseListenerCrypter(currentConf, thisPanel);
			}
		};

		Dimension minimumBtnTreeSize = new Dimension(95, 28);
		Dimension minimumBtnTreeSizeBig = new Dimension(110, 28);

		leftSplitTopPanel.add(CrypterUi.sectionTitle(I18n.t("crypter.section_dictionary")));
		JPanel keyButtons = new JPanel(new MigLayout("insets 0, gapx 6", "[grow,fill][grow,fill][grow,fill]"));
		keyButtons.setOpaque(false);
		leftSplitTopPanel.add(keyButtons);
		btnDispoKeyImg = new JButton(I18n.t("old.one_use"));
		btnDispoKeyImg.setToolTipText(I18n.t("crypter.select_a_disposable_image_that_will"));
		btnDispoKeyImg.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		btnDispoKeyImg.setIcon(new ImageIcon(IconsPathConfigurator.ICON_KEY_DICT));
		btnDispoKeyImg.setRequestFocusEnabled(false);
		btnDispoKeyImg.setBorder(null);
		btnDispoKeyImg.setForeground(Color.BLACK);
		btnDispoKeyImg.setBackground(new Color(200,200,200));
		btnDispoKeyImg.setFont(Fonts.of("Segoe UI", Font.BOLD, 12));
		btnDispoKeyImg.setMinimumSize(minimumBtnTreeSize);
		keyButtons.add(btnDispoKeyImg, "wmin 0");

		btnGenerateKeyImg = new JButton(I18n.t("crypter.img_keygen"));
		btnGenerateKeyImg.setToolTipText(I18n.t("crypter.generate_a_new_random_key_image"));
		btnGenerateKeyImg.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		btnGenerateKeyImg.setIcon(new ImageIcon(IconsPathConfigurator.ICON_ADD));
		btnGenerateKeyImg.setRequestFocusEnabled(false);
		btnGenerateKeyImg.setBorder(null);
		btnGenerateKeyImg.setForeground(Color.BLACK);
		btnGenerateKeyImg.setBackground(new Color(200,200,200));
		btnGenerateKeyImg.setFont(Fonts.of("Segoe UI", Font.BOLD, 12));
		btnGenerateKeyImg.setMinimumSize(minimumBtnTreeSizeBig);
		keyButtons.add(btnGenerateKeyImg, "wmin 0");

		btnGenerateKeyPsw = new JButton(I18n.t("crypter.psw_keygen"));
		btnGenerateKeyPsw.setToolTipText(I18n.t("crypter.generate_a_new_random_password_with"));
		btnGenerateKeyPsw.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		btnGenerateKeyPsw.setIcon(new ImageIcon(IconsPathConfigurator.ICON_ADD));
		btnGenerateKeyPsw.setRequestFocusEnabled(false);
		btnGenerateKeyPsw.setBorder(null);
		btnGenerateKeyPsw.setForeground(Color.BLACK);
		btnGenerateKeyPsw.setBackground(new Color(200, 200, 200));
		btnGenerateKeyPsw.setFont(Fonts.of("Segoe UI", Font.BOLD, 12));
		btnGenerateKeyPsw.setMinimumSize(minimumBtnTreeSizeBig);
		keyButtons.add(btnGenerateKeyPsw, "wmin 0");

		// initialize tree
		scrollPaneTree = new JScrollPane();
		scrollPaneTree.setBackground(new Color(80,80,80));
		scrollPaneTree.setBorder(new LineBorder(new Color(153, 153, 153)));
		leftSplitTopPanel.add(scrollPaneTree, "grow");

		/** TREE TO DRAG AND DROP SOURCE FILES **/

		// the two pools, mirrored: files to Creept on the left, files to DeCreept on the right
		scrollPaneDragNDropSource = new JScrollPane();
		panelBackgroundDragSources = new TintedCard(poolLayout(), CREEPT_COLOR);
		btnAddSourceFile = new JButton(I18n.t("crypter.add_source_file_or_folder"));
		treeSourcesDragAndDrop = new JTree();
		panelVDragNDropPane = buildPool(scrollPaneDragNDropSource, panelBackgroundDragSources, btnAddSourceFile, treeSourcesDragAndDrop,
				CrypterUi.sectionTitle(I18n.t("crypter.selected_files_pool")));
		mainSplitTextAreaMain.setLeftComponent(scrollPaneDragNDropSource);

		scrollPaneDecreeptSource = new JScrollPane();
		panelBackgroundDecreeptSources = new TintedCard(poolLayout(), DECREEPT_COLOR);
		btnAddDecreeptFile = new JButton(I18n.t("crypter.add_source_file_or_folder"));
		treeDecreeptDragAndDrop = new JTree();
		panelVDragNDropPaneDecreept = buildPool(scrollPaneDecreeptSource, panelBackgroundDecreeptSources, btnAddDecreeptFile, treeDecreeptDragAndDrop,
				CrypterUi.sectionTitleRight(I18n.t("crypter.pool_decrypt")));
		mainSplitTextAreaRight.setRightComponent(scrollPaneDecreeptSource);
	}

	private static MigLayout poolLayout() {
		return new MigLayout("fill, insets 0, wrap 1, gapy 8", "[grow,fill]", "[][][60:180,grow,fill][90:130:180,fill]");
	}

	/** Fills one pool (title, add button, tree of the files, drop zone) and returns its drop zone */
	private VirtualFileDropPane buildPool(JScrollPane scroll, TintedCard card, JButton add, JTree files, JComponent title) {
		scroll.setBackground(Color.LIGHT_GRAY);
		scroll.setBorder(new LineBorder(new Color(119, 136, 153), 3, true));
		scroll.setMaximumSize(maxBodySize);
		card.setMaximumSize(maxBodySize);
		scroll.setViewportView(card);
		card.add(title, "wmin 0");

		add.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		card.add(add, "h 32!, wmin 0");
		add.setRequestFocusEnabled(false);
		add.setBorder(new LineBorder(new Color(0, 0, 0), 1));
		add.setForeground(SystemColor.text);
		add.setFont(new Font("Lithos Pro Regular", Font.PLAIN, 15));
		add.setBackground(Color.DARK_GRAY);

		files.setBackground(new Color(220, 220, 220));
		files.setBorder(BorderFactory.createEmptyBorder());
		JScrollPane treeContainer = new JScrollPane();
		treeContainer.setBorder(BorderFactory.createLineBorder(Color.DARK_GRAY, 2));
		treeContainer.setViewportView(files);
		card.add(treeContainer, "grow, wmin 0");

		VirtualFileDropPane drop = new VirtualFileDropPane(files, scroll);
		drop.setPreferredSize(new Dimension(250, 250));
		drop.setMaximumSize(new Dimension(maxBodySize.width, 350));
		drop.message.setText(I18n.t("crypter.drag_your_files_here"));
		drop.message.setFont(new Font("SansSerif", Font.BOLD, 16));
		drop.setBorder(new LineBorder(new Color(0, 0, 0), 2, true));
		drop.setBackground(Color.BLACK);
		drop.setMinimumSize(new Dimension(0, 90));
		card.add(drop, "grow, wmin 0");
		return drop;
	}

	private void initialize() {
		AESKEYtext.setText("");
		chckbxShuffle.setSelected(currentConf.getSteganOpt().isUltraSecure());
		chckbxHashKey.setSelected(currentConf.getAesOpt().isHashKey());

		updateHashedTooltip();
		updateShuffleTooltip();
	}

	/** The choice made in the last successful encryption comes back at the next start (never the password or the key image). */
	private CryptoMode restoreProtectionChoice(CryptoMode fallback) {
		try {
			String saved = currentConf.getSafeStringConf(INItializer.AES_OPT, "crypterMode", "");
			if (saved.isEmpty()) {
				return fallback;
			}
			CryptoMode m = CryptoMode.valueOf(saved);
			settings.load(currentConf.getSafeStringConf(INItializer.AES_OPT, "crypterLayers", ""),
					currentConf.getSafeStringConf(INItializer.AES_OPT, "crypterKdf", ""),
					currentConf.getSafeStringConf(INItializer.AES_OPT, "crypterFolders", ""));
			settings.keyImage = Boolean.parseBoolean(currentConf.getSafeStringConf(INItializer.AES_OPT, "crypterKeyImage", "false"));
			customChosen = true; // the saved custom layers are the user's choice: do not ask again
			return m;
		} catch (Exception e) {
			return fallback;
		}
	}

	private void saveProtectionChoice(CryptoMode m) {
		try {
			currentConf.writeSingleValue(INItializer.AES_OPT, "crypterMode", m.name());
			currentConf.writeSingleValue(INItializer.AES_OPT, "crypterLayers", settings.layersToString());
			currentConf.writeSingleValue(INItializer.AES_OPT, "crypterKdf", settings.kdf.name());
			currentConf.writeSingleValue(INItializer.AES_OPT, "crypterFolders", settings.outputMode.name());
		} catch (Exception e) {
			logger.warn("Cannot save the protection choice");
		}
	}

	private boolean needsKeyImage(CryptoMode m) {
		if (m.profile != null) {
			try {
				return settings.profileFor(m).needsKeyImage();
			} catch (IllegalArgumentException e) {
				return false;
			}
		}
		return m.isSTEG();
	}

	/**
	 * The legacy modes are in the list only while the files to decrypt include something this version does not
	 * recognise by itself: files made by old versions need their mode chosen to be opened.
	 */
	private void syncLegacyModes() {
		DefaultComboBoxModel<CryptoMode> model = (DefaultComboBoxModel<CryptoMode>) comboModeCrypto.getModel();
		boolean wanted = needsLegacyModes(panelVDragNDropPaneDecreept == null ? null : panelVDragNDropPaneDecreept.getTreeNodes());
		for (CryptoMode legacy : new CryptoMode[] { CryptoMode.COMPLETE, CryptoMode.ONLY_AES, CryptoMode.ONLY_STEG }) {
			int at = model.getIndexOf(legacy);
			if (wanted && at < 0) {
				model.addElement(legacy);
			} else if (!wanted && at >= 0) {
				if (model.getSelectedItem() == legacy) {
					comboModeCrypto.setSelectedItem(CryptoMode.SECURE_256);
				}
				model.removeElement(legacy);
			}
		}
	}

	/** Pictures count too: the old key image modes wrote folders of PNG files, which look like data hidden in pictures. */
	static boolean needsLegacyModes(File[] sources) {
		if (sources != null) {
			for (File f : sources) {
				if (f != null && f.exists() && !screept.crypter.engine.FileCrypter.isEngineInput(f)) {
					return true;
				}
			}
		}
		return false;
	}

	/** The old modes only open old files: said once, unless the user asks not to be told again */
	private void warnLegacyMode() {
		if (Boolean.parseBoolean(currentConf.getSafeStringConf(INItializer.AES_OPT, "crypterLegacyNotice", "false"))) {
			return;
		}
		javax.swing.JCheckBox never = new javax.swing.JCheckBox(I18n.t("crypter.dont_show_again"));
		javax.swing.JOptionPane.showMessageDialog(thisPanel, new Object[] { new javax.swing.JLabel("<html><body style='width:360px'>" + I18n.t("crypter.legacy_notice") + "</body></html>"), never },
				I18n.t("crypter.warning_title"), javax.swing.JOptionPane.WARNING_MESSAGE);
		if (never.isSelected()) {
			try {
				currentConf.writeSingleValue(INItializer.AES_OPT, "crypterLegacyNotice", "true");
			} catch (Exception e) {
				logger.warn("Cannot save the legacy notice choice");
			}
		}
	}

	private void saveKeyImageChoice() {
		try {
			currentConf.writeSingleValue(INItializer.AES_OPT, "crypterKeyImage", String.valueOf(settings.keyImage));
		} catch (Exception e) {
			logger.warn("Cannot save the key image choice");
		}
	}

	/** A line that is barely visible, under the controls: drawn for the theme in use */
	private static JComponent thinRule() {
		return new JComponent() {
			private static final long serialVersionUID = 1L;

			@Override
			protected void paintComponent(java.awt.Graphics g) {
				// by the colour behind it: the header stays dark also with a light theme
				Color back = getParent().getBackground();
				boolean dark = back.getRed() + back.getGreen() + back.getBlue() < 384;
				g.setColor(dark ? new Color(255, 255, 255, 38) : new Color(0, 0, 0, 40));
				g.fillRect(0, 0, getWidth(), 1);
			}
		};
	}

	/**
	 * Only what the mode needs: "Keys..." with public keys, the password unless the mode has none (key image only). With
	 * public keys the field stays, because it is the password of the private key, asked to open what was received.
	 */
	private void showSecretControls(CryptoMode m, screept.crypter.engine.CryptoProfile profile) {
		boolean publicKeys = profile != null && !profile.kdf.passwordBased();
		File[] sources = panelVDragNDropPaneDecreept == null ? null : panelVDragNDropPaneDecreept.getTreeNodes();
		boolean password = m == null || m.profile != null || m.isAES() || sources != null && checklist.hasEncrypted(sources);
		btnKeys.setVisible(publicKeys);
		// "Options..." would leave the public keys mode for the custom one
		btnProtectionOptions.setVisible(m != null && m.profile != null && m != CryptoMode.SECURE_PUBLIC);
		lblAesKeyStatic.setVisible(password);
		AESKEYtext.setVisible(password);
		chckbxShowAesKey.setVisible(password);
		btnPasswordGenerator.setVisible(password);
		btnVault.setVisible(password);
		String label = publicKeys ? I18n.t("pubkeys.key_password") : "Password:";
		if (!label.equals(lblAesKeyStatic.getText())) {
			lblAesKeyStatic.setText(label);
			lblAesKeyStatic.setToolTipText(publicKeys ? I18n.t("pubkeys.key_password_tip") : null);
		}
	}

	private void refreshSecurityBadge() {
		if (securityBadge == null || comboModeCrypto == null) {
			return;
		}
		CryptoMode m = (CryptoMode) comboModeCrypto.getSelectedItem();
		screept.crypter.engine.CryptoProfile profile = null;
		if (m != null && m.profile != null) {
			try {
				profile = settings.profileFor(m);
			} catch (IllegalArgumentException e) {
				profile = null;
			}
		}
		char[] pw = AESKEYtext.getPassword();
		showSecretControls(m, profile);
		SecurityRating rating = m == null ? null : CrypterScore.of(m, settings, settings.hideInPicture && pictureRow.isVisible());
		securityBadge.refresh(profile, AESKEYtext.isVisible() ? pw : null, m != null && srcKeyImageFile == null && needsKeyImage(m), rating);
		comboModeCrypto.repaint(); // the ratings in the list follow the picture and the custom layers
		java.util.Arrays.fill(pw, '\0');
		refreshChecklist(m, profile);
	}

	private String lastChecklist = "";

	private void refreshChecklist(CryptoMode m, screept.crypter.engine.CryptoProfile profile) {
		if (pillsDecreept == null || panelVDragNDropPane == null || panelVDragNDropPaneDecreept == null) {
			return;
		}
		CrypterChecklist.State s = new CrypterChecklist.State();
		s.mode = m;
		s.profile = profile;
		File[] src = panelVDragNDropPane.getTreeNodes();
		s.sources = src != null ? src : new File[0];
		s.decryptSources = panelVDragNDropPaneDecreept.getTreeNodes();
		s.passwordEntered = AESKEYtext.getDocument().getLength() > 0;
		s.keyImage = srcKeyImageFile;
		s.hideInPicture = settings.hideInPicture && pictureRow.isVisible();
		s.picture = coverPicture;
		s.pictureCapacity = coverCapacity;
		s.haveKeys = KeysDialog.identityFile().isFile();
		s.people = s.haveKeys && profile != null && !profile.kdf.passwordBased() ? KeysDialog.selectedCount() : 0;
		String html = checklist.encryptLine(s) + checklist.decryptLine(s);
		if (!html.equals(lastChecklist)) {
			lastChecklist = html;
			// the file headers are read by the calling thread, the pills are rebuilt by the one of the graphics
			final java.util.List<CrypterChecklist.Item> creept = checklist.encryptItems(s);
			final java.util.List<CrypterChecklist.Item> decreept = checklist.decryptItems(s);
			Runnable show = () -> {
				CrypterUi.show(pillsCreept, creept);
				CrypterUi.show(pillsDecreept, decreept);
			};
			if (SwingUtilities.isEventDispatchThread()) {
				show.run();
			} else {
				SwingUtilities.invokeLater(show);
			}
		}
	}

	/** The cover picture of "Hide in a picture": must be a readable colour picture. */
	private boolean useCoverPicture(File f, boolean interactive) {
		try {
			java.awt.image.BufferedImage img = ImageIO.read(f);
			if (img == null || img.getColorModel().getNumColorComponents() < 3) {
				throw new IOException("not a colour picture");
			}
			coverPicture = f;
			coverCapacity = CrypterChecklist.capacity(img.getWidth(), img.getHeight());
			lblPicture.setText(f.getName() + "  (holds " + (coverCapacity / 1024) + " KB)");
			lblPicture.setToolTipText(f.getAbsolutePath());
			lblPicture.setForeground(UI_TEXT);
			if (interactive) {
				chckbxHidePicture.setSelected(true);
				settings.hideInPicture = true;
				savePictureChoice();
			}
			return true;
		} catch (IOException | RuntimeException e) {
			if (interactive) {
				dialogHelper.error(I18n.fmt("msg.choose_colour_photo", f.getName()), I18n.t("msg.hide_in_picture"));
			}
			return false;
		}
	}

	private void savePictureChoice() {
		try {
			currentConf.writeSingleValue(INItializer.AES_OPT, "crypterHidePicture", String.valueOf(settings.hideInPicture));
			currentConf.writeSingleValue(INItializer.AES_OPT, "crypterPicture", coverPicture != null ? coverPicture.getAbsolutePath() : "");
		} catch (Exception e) {
			logger.warn("Cannot save the picture choice");
		}
	}

	private void restorePictureChoice() {
		try {
			String path = currentConf.getSafeStringConf(INItializer.AES_OPT, "crypterPicture", "");
			if (!path.isEmpty() && new File(path).isFile()) {
				useCoverPicture(new File(path), false);
			}
			settings.hideInPicture = Boolean.parseBoolean(currentConf.getSafeStringConf(INItializer.AES_OPT, "crypterHidePicture", "false"));
			chckbxHidePicture.setSelected(settings.hideInPicture);
		} catch (Exception e) {
			// nothing saved yet
		}
	}

	private synchronized boolean checkIfReadyToCode() {
		syncLegacyModes();
		CryptoMode selectedMode = (CryptoMode)comboModeCrypto.getSelectedItem();

		// check the operation requested according to combo box value
		//(see enum custom type)
		boolean ready = true; // what both operations need (key image, password); the files are counted for each pool
		String checkEsit = "";
		int creeptFiles = panelVDragNDropPane.getNumFirstLevelNodes();
		int decreeptFiles = panelVDragNDropPaneDecreept.getNumFirstLevelNodes();
		boolean noFiles = creeptFiles == 0 && decreeptFiles == 0;

		if(noFiles) {
			// MISSING source file
			labelFlagCodeReady.setForeground(new Color(111, 127, 143));
			checkEsit += I18n.t("crypter.source_file_missing");
		}

		if(srcKeyImageFile==null && needsKeyImage(selectedMode)) {
			// INVALID FILE FORMAT
			checkEsit += I18n.t("crypter.missing_imgkey");
			ready = false;
		}

		// public key files need no password to be encrypted (decrypting asks for it with a clear message)
		if(AESKEYtext.getDocument().getLength() == 0 && selectedMode.isAES() && selectedMode != CryptoMode.SECURE_PUBLIC) {
			// MISSING AES KEY
			checkEsit += I18n.t("crypter.missing_aes_key");
			ready = false;
		}

		creeptFilesReady = ready && creeptFiles > 0 && selectedMode.profile != null; // legacy modes only decrypt
		decreeptFilesReady = ready && decreeptFiles > 0;
		ready &= !noFiles;
		if(ready) {
			labelFlagCodeReady.setForeground(Color.GREEN);
			checkEsit += I18n.t("crypter.screept_is_ready_to_crypt_decrypt");
		}else {
			labelFlagCodeReady.setForeground(Color.ORANGE);
		}

		// update label on GUI

		// REFRESH ESIT

		labelFlagCodeReady.setText(checkEsit);
		if(!labelFlagCodeReady.isVisible()) {
			labelFlagCodeReady.setVisible(true);
		}

		labelFlagCodeReady.revalidate();
		labelFlagCodeReady.repaint();

		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				btnCreept.setToolTipText(btnCreept.isEnabled()? I18n.t("crypter.ready_to_encrypt_files") : labelFlagCodeReady.getText());
				btnDeCreept.setToolTipText(btnDeCreept.isEnabled()? I18n.t("crypter.ready_to_decrypt_files") : labelFlagCodeReady.getText());
			}
		});
		return ready;
	}

	/** Reloads the key image tree now (for example after a new key image was added to the vault). */
	public void refreshKeyTree() {
		refreshJTree();
	}

	private void refreshJTree() {

		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				tree.setModel(new FileTreeModel(KEY_DICTIONARY_FILE));
				String[] expansionsBackup = TreeUtils.getExpansionStates(tree);
				UIDefaults paneDefaults = new UIDefaults();
				paneDefaults.put("Tree.selectionBackground", Color.BLACK);
				tree.putClientProperty("Nimbus.Overrides", paneDefaults);
				tree.putClientProperty("Nimbus.Overrides.InheritDefaults", false);
				scrollPaneTree.setViewportView(tree);
				tree.setBackground(UI_CONTENT);
				tree.setVisibleRowCount(10);
				tree.addTreeSelectionListener(treeListener);
				TreeUtils.restoreExpansionStates(tree, expansionsBackup);
				tree.revalidate();
				tree.repaint();
			}
		});
	}

	private void removeTreeFiles(boolean decreept) {
		(decreept ? panelVDragNDropPaneDecreept : panelVDragNDropPane).removeAll();
		srcFiles = null; // will be reinitialized at each round of cript/decript
	}

///////////////////////////////////////////////////////// GUI-FILE SELECTOR METHODS /////////////////////////////////////////////////////////
	private void useAsKeyImage(File thisFile) {

    	// if a file is selected
		if (thisFile.exists()) {
			try {
				if(FilenameUtils.getExtension(thisFile.getAbsolutePath()).equalsIgnoreCase("png") && ImageIO.read(thisFile)!=null) {
					appendLogTextArea("\n" + "");
					String msg = I18n.t("crypter.png_key_recognized") + thisFile.getName()+I18n.t("crypter.size")+ConversionUtils.coolFileSize(thisFile)+I18n.t("crypter.path")+thisFile.getAbsolutePath();
					logger.info(msg);
					appendLogTextArea("\n" + msg);

					String newdisplayed = StringWorker.fitToMaxLentgh(thisFile.getName(), labelLengthLimit);

					lblKeyImageSelected.setForeground(SystemColor.GREEN);
					lblKeyImageSelected.setText(newdisplayed);

					srcKeyImageFile = thisFile;
					dialogHelper.info(I18n.t("crypter.key_image_file_correctly_loaded_and"),I18n.t("crypter.key_image_selected"));
				}else {
					String msg = I18n.t("crypter.file_not_recognized_as_key_2")+thisFile.getName();
					appendLogTextArea("\n" + msg);
					dialogHelper.error(I18n.t("crypter.key_image_file_not_recognized"),I18n.t("crypter.key_image_not_recognized"));
				}
			} catch (IOException e) {
				String msg = I18n.t("crypter.some_error_occurred");
				appendLogTextArea("\n" + msg);
				dialogHelper.error(msg, msg);
			}
		}
	}

	private void loadInfo(File thisFile) {

		try {
			BufferedImage img = ImageIO.read(thisFile);
			// check if file is an image or not
			if(img == null ) {
				throw new IOException();
			}

			// read image from file
			BufferedImage image = ImageIO.read(thisFile);
			Image scaledImage = ImageWorkerExtended.scaleImage(image, image.getType(), panelKeyImgDisp.getWidth(), panelKeyImgDisp.getHeight());

			refreshImage(scaledImage);

			if (BufferedImageType.checkIfAdmittedType(image.getType())) {

				String msg = I18n.t("crypter.image_values_width") + img.getWidth() + I18n.t("crypter.px_height")
						+ img.getHeight() + I18n.t("crypter.px_file_size") + ConversionUtils.coolFileSize(thisFile)
						+ I18n.t("crypter.imgtype") + img.toString();
				appendLogTextArea("\n" + msg);
				logger.info(msg);

				String newdisplayed = StringWorker.fitToMaxLentgh(thisFile.getName(), labelLengthLimit);

				lblDisplayedKey.setText(I18n.t("crypter.displayed") + newdisplayed);
			}else {

				String msg = I18n.t("crypter.image_type_not_supported_by_cripter");
				appendLogTextArea("\n" + msg);
				logger.info(msg);

				String newdisplayed = StringWorker.fitToMaxLentgh(thisFile.getName(), labelLengthLimit);

				lblDisplayedKey.setText(I18n.t("crypter.displayed") + newdisplayed);
				srcKeyImageFile = null;
				lblKeyImageSelected.setForeground(SystemColor.RED);
				lblKeyImageSelected.setText(I18n.t("crypter.not_supported_choose_another_or_convert"));
				dialogHelper.error(I18n.t("crypter.image_not_supported_please_convert_it"), I18n.t("crypter.unsupported_image"));
			}



		} catch (IOException e1) {
			String msg = I18n.t("crypter.error_reading_the_image_something_went");
			logger.debug(msg);
			appendLogTextArea("\n" + msg);
			if (this.srcKeyImageFile == null) {
				lblKeyImageSelected.setText(msg);
				panelKeyImgDisp.removeAll();
				JLabel errorMsg = new JLabel(I18n.t("app.error_opening_file"));
				errorMsg.setForeground(Color.white);
				errorMsg.setHorizontalAlignment(JLabel.CENTER);
				errorMsg.setVerticalAlignment(JLabel.CENTER);
				panelKeyImgDisp.add(errorMsg);
				panelKeyImgDisp.revalidate();
				panelKeyImgDisp.repaint();
			}
			dialogHelper.error(I18n.t("crypter.ooops_io_error_occurred"), I18n.t("crypter.io_error"));
		}
    }

	public void addNewSourceFile(File selected) {
		addSourceTo(panelVDragNDropPane, selected);
	}

	/** Adds an encrypted file or folder to the pool of the files to DeCreept */
	public void addNewEncryptedFile(File selected) {
		addSourceTo(panelVDragNDropPaneDecreept, selected);
	}

	/** Adds a file or folder to the pool of the files to Creept or to the one of the files to DeCreept */
	private void addSourceTo(VirtualFileDropPane pool, File selected) {
		logger.debug("Adding file to selection...");
		boolean alreadyLoaded = selected != null && pool.isFileAlreadyPresent(selected); // null = chooser cancelled
		if (selected!=null && selected.exists() && !alreadyLoaded) {
			srcFile = selected;
			pool.addFileToTree(selected);
			String newdisplayed = StringWorker.fitToMaxLentgh(selected.getName(), labelLengthLimit);
			// update gui
			pool.message.setText(newdisplayed + I18n.t("crypter.added_to_list"));

			appendMessageTxtAreas(I18n.t("crypter.source_file_loaded")+srcFile.getAbsolutePath());

			logger.debug("File :" + selected.getName() + " correctly loaded");
		} else {

			if (alreadyLoaded) {
				dialogHelper.info(I18n.t("crypter.file_was_already_loaded_in_source"), I18n.t("crypter.file_already_loaded"));
				logger.debug("File load skipped: already loaded!");

			} else if(selected != null && !selected.exists()){
				dialogHelper.warn(I18n.t("crypter.skipped_file_does_not_exist"), I18n.t("crypter.non_existing_file_skipped"));
				logger.warn("File load skipped cause source does not exist");
			}
		}
	}

	/**
	 * This method is used only locally to refresh image with the given one
	 */
	private void refreshImage(Image image) {

		JLabel picLabel = new JLabel(new ImageIcon(image));
		panelKeyImgDisp.removeAll();
		panelKeyImgDisp.add(picLabel);
		picLabel.setHorizontalAlignment(JLabel.CENTER);
		picLabel.setVerticalAlignment(JLabel.CENTER);
		panelKeyImgDisp.revalidate();
		panelKeyImgDisp.repaint();
	}

	private void disableSelectionButtons() {
		setOptionsEnabled(false);
		btnDispoKeyImg.setEnabled(false);
		btnGenerateKeyImg.setEnabled(false);
		btnAddSourceFile.setEnabled(false);
		btnAddDecreeptFile.setEnabled(false);
		panelVDragNDropPaneDecreept.dropActionEnabled = false;
		comboModeCrypto.setEnabled(false);
		chckbxShuffle.setEnabled(false);
		chckbxHashKey.setEnabled(false);
		AESKEYtext.setEnabled(false);
		panelVDragNDropPane.dropActionEnabled = false;
	}

	private void setOptionsEnabled(boolean enabled) {
		for (JComponent c : new JComponent[] { btnProtectionOptions, btnKeys, chckbxHidePicture, chckbxKeyImage, btnGenerateKeyPsw, btnPasswordGenerator, btnVault }) {
			if (c != null) {
				c.setEnabled(enabled);
			}
		}
	}

	private void enableSelectionButtons() {
		setOptionsEnabled(true);
		btnDispoKeyImg.setEnabled(true);
		btnGenerateKeyImg.setEnabled(true);
		btnAddSourceFile.setEnabled(true);
		btnAddDecreeptFile.setEnabled(true);
		panelVDragNDropPaneDecreept.dropActionEnabled = true;
		comboModeCrypto.setEnabled(true);
		chckbxShuffle.setEnabled(true);
		chckbxHashKey.setEnabled(true);
		AESKEYtext.setEnabled(true);
		panelVDragNDropPane.dropActionEnabled = true;
	}

	private void appendMessageTxtAreas(String msg) {
		String out = "\n\n## "+msg+" ##\n\n";
		textAreaLog.setSelectionStart(textAreaLog.getText().length()-1);
		textAreaMain.setSelectionStart(textAreaMain.getText().length()-1);

		appendLogTextArea(out);
		appendMainTextArea(out);
		showOutputTab();
	}

	public void initGuiFromConfig() {

		SwingUtilities.invokeLater(new Runnable() {

			@Override
			public void run() {
				chckbxShuffle.setSelected(currentConf.getSteganOpt().isUltraSecure());
				Font logFont = textAreaLog.getFont();
				textAreaLog.setFont(new Font(logFont.getName(), logFont.getStyle(), currentConf.getGuiOpt().getLogFontSize()-1));
				textAreaMain.setFont(Fonts.of("Segoe UI", Font.PLAIN, 17));

				GUIStyleSettingsExtended.setStyle(currentConf.getGuiOpt().getPreferredStyle(), currentConf.getGuiOpt().nimbusSize);
				GUIStyleSettingsExtended.applyNimbusSize(null, currentConf.getGuiOpt().nimbusSize);
//				SplitPaneUtils.resetAllDIviderColors(thisPanel, new Color(40,40,40));
			}
		});
	}

	public void showMessageImageNotSupported() {
		if(dialogHelper.yesOrNo(I18n.t("app.image_type_not_supported_do_you"), I18n.t("crypter.image_not_supported"))) {
			mainApplication.menu.getMntmImageViewer().doClick(0);
		}
	}

	public boolean isCoderUsed() {
		return operationRunning || (screeptManagerFoF != null && screeptManagerFoF.coderUsed);
	}

	public void resizeFrameToDefault(MainGUI mainApp) {

		final Rectangle currSize = mainApplication.getMainFrame().getBounds();

		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				Dimension med = new Dimension(currSize.width - 35, currSize.height - 155);
				Dimension high = new Dimension(currSize.width - 35, currSize.height - 150);

				getPanelMainContainer().setPreferredSize(med);
				getPanelMainContainer().setMaximumSize(high);
				if (high.getWidth() > getPanelMainContainer().getMinimumSize().width) {
					if (high.getHeight() > getPanelMainContainer().getMinimumSize().height) {
						getPanelMainContainer().setPreferredSize(high);
					}
				}

				textAreaMain.revalidate();
				textAreaMain.repaint();

				panelVDragNDropPane.revalidate();
				panelVDragNDropPane.repaint();

				resizeRightSplitter();

				revalidate();
				repaint();
			}
		});
	}

	// getters and setters

	public JTextArea getTextAreaMain() {
		return textAreaMain;
	}

	public void setTextAreaMain(RSyntaxTextArea textAreaMain) {
		this.textAreaMain = textAreaMain;
	}

	public JTextArea getTextAreaLog() {
		return textAreaLog;
	}

	public void setTextAreaLog(JTextArea textAreaLog) {
		this.textAreaLog = textAreaLog;
	}

	public JTree getTree() {
		return tree;
	}

	public void setTree(JTree tree) {
		this.tree = tree;
	}

	public JFrame getParentFrame() {
		return parentFrame;
	}

	public void setParentFrame(JFrame parentFrame) {
		this.parentFrame = parentFrame;
	}

	public JLabel getLblDisplayedKey() {
		return lblDisplayedKey;
	}

	public void setLblDisplayedKey(JLabel lblDisplayed) {
		this.lblDisplayedKey = lblDisplayed;
	}

	public JPanel getPanelKeyImgDisp() {
		return panelKeyImgDisp;
	}

	public void setPanelKeyImgDisp(JPanel panelKeyImgDisp) {
		this.panelKeyImgDisp = panelKeyImgDisp;
	}

	public File getSrcKeyImageFile() {
		return srcKeyImageFile;
	}

	public void setSrcKeyImageFile(File srcKeyImageFile) {
		this.srcKeyImageFile = srcKeyImageFile;
	}

	public JLabel getLblKeyImageSelected() {
		return lblKeyImageSelected;
	}

	public void setLblKeyImageSelected(JLabel lblKeyImageSelected) {
		this.lblKeyImageSelected = lblKeyImageSelected;
	}

	/** The tabs of the center: guide, output, image dictionary, image preview, log */
	public JTabbedPane getTabbedPane() {
		return centerTabs;
	}

	private void select(java.awt.Component tab) {
		Runnable show = () -> {
			if (centerTabs != null && tab != null) {
				centerTabs.setSelectedComponent(tab);
			}
		};
		if (SwingUtilities.isEventDispatchThread()) {
			show.run();
		} else {
			SwingUtilities.invokeLater(show);
		}
	}

	public void showOutputTab() {
		select(scrollPaneText);
	}

	public void showDictionaryTab() {
		select(leftSplitTopPanel);
	}

	public void showPreviewTab() {
		select(scrollPanelTabImagePreview);
	}

	public void showLogTab() {
		select(scrollPaneLog);
	}

	public VirtualFileDropPane getPanelVDragNDropPane() {
		return panelVDragNDropPane;
	}

	public void setPanelVDragNDropPane(VirtualFileDropPane panelVDragNDropPane) {
		this.panelVDragNDropPane = panelVDragNDropPane;
	}

	public JPanel getPanelMainContainer() {
		return panelMainContainer;
	}

	private String encapsulateInHtml(String original) {
		return "<html>" + original + "</html>";
	}

	/** @param source the action is for the next operation, and only if this file is in it */
	public void setAfterCompleteRunnable(File source, Runnable action) {
		afterCompleteSource = source;
		afterCompleteRunnable = action;
	}

	/** At the start of an operation: its action, if there is one. A cancelled operation, or one on other files, makes it go away */
	private Runnable takeAfterComplete(File[] sources) {
		Runnable action = null;
		for (File source : sources) {
			if (source != null && afterCompleteSource != null && source.getAbsoluteFile().equals(afterCompleteSource.getAbsoluteFile())) {
				action = afterCompleteRunnable;
			}
		}
		setAfterCompleteRunnable(null, null);
		return action;
	}

	public File getCompletedDirectoryImportExport() {
		return completedDirectoryImportExport;
	}

	public void setCompletedDirectoryImportExport(File completedDirectoryImportExport) {
		this.completedDirectoryImportExport = completedDirectoryImportExport;
	}

	private void updateShuffleTooltip() {
		if (chckbxShuffle.isSelected()) {
			chckbxShuffle.setToolTipText(encapsulateInHtml(shuffleTooltip));
		} else {
			chckbxShuffle.setToolTipText(encapsulateInHtml(unSelectedTooltip + shuffleTooltip));
		}
	}

	private void updateHashedTooltip() {
		if (chckbxHashKey.isSelected()) {
			chckbxHashKey.setToolTipText(encapsulateInHtml(hashedTooltip));
		} else {
			chckbxHashKey.setToolTipText(encapsulateInHtml(unSelectedTooltip + hashedTooltip));
		}
	}

	private void updateModeInfoTooltip() {
		String tooltip = I18n.t("crypter.no_info_available");

		if (mode.profile != null) {
			tooltip = encapsulateInHtml(engineModeTooltip + (mode == CryptoMode.CUSTOM ? "" : " Current: " + settings.profileFor(mode).describe() + "."));

		} else if (mode.equals(CryptoMode.ONLY_AES)) {
			tooltip = encapsulateInHtml(onlyAesTooltip);

		} else if (mode.equals(CryptoMode.ONLY_STEG)) {
			tooltip = encapsulateInHtml(onlyStegTooltip);

		} else if (mode.equals(CryptoMode.COMPLETE)){
			tooltip = encapsulateInHtml(completeModeTooltip);
		}

		SecurityRating rating = CrypterScore.of(mode, settings, settings.hideInPicture && mode.profile != null);
		if (rating != null) {
			tooltip = encapsulateInHtml(tooltip.replace("<html>", "").replace("</html>", "") + "<br><br>" + CrypterScore.explainHtml(rating));
		}
		iconInfoMode.setToolTipText(tooltip);
	}

}
