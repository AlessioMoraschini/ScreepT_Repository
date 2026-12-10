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
import javax.swing.JSeparator;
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
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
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
import screept.crypter.impl.aes.AesCipher;
import screept.gui.panels.crypter.PasswordTint;
import screept.gui.panels.crypter.CrypterAdvancedDialog;
import screept.gui.panels.crypter.CrypterSettings;
import screept.gui.panels.crypter.SecurityBadge;
import screept.gui.frames.OptionDescriptions;
import screept.crypter.impl.manager.CryptoMode;
import screept.gui.panels.crypter.KeysDialog;
import screept.gui.panels.crypter.CrypterChecklist;
import screept.crypter.impl.manager.ScreeptManagerFileOrFolder;
import screept.crypter.om.CrypterResultDTO;
import screept.crypter.util.ScreeptUtils;
import screept.crypter.util.UpdateProgressPanelCrypter;
import screept.gui.frames.KeyGenFrame;
import screept.gui.utils.shortcutshandler.CrypterPanelShortcutsListener;
import screept.gui.utils.tree.crypter.TreeFileMouseListenerCrypter;
import screept.gui.utils.tree.crypter.dragndrop.VirtualFileDropPane;
import various.common.light.files.FileWorker;
import various.common.light.files.watcher.ChangeDTO;
import various.common.light.files.watcher.FileChangeMonitor;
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
	private JLabel lblSourceFileStatic;
	private JLabel lblSrcFileSel;
	private JLabel lblScreeptHeader;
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
	private JPanel panelHeader;

	// scroll panel for jtree
	private JScrollPane scrollPaneTree;

	// other scroll-panels
	private JScrollPane mainScrollPane;
	private JScrollPane scrollPaneText;
	private JScrollPane scrollPaneLog;
	private JScrollPane scrollPanelTabImagePreview;

	// info tabbed pane
	private JTabbedPane tabbedPane;

	private JSplitPane leftSplitPaneVertical; // Left panel divided in two vertically (tree keys + infoTabbedPanel)
	private JSplitPane mainSplitTextAreaMain; // leftSplitPaneVertical<->textArea
	private JSplitPane mainSplitTextAreaRight; // textArea<->fileDragDropperTree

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
	private JLabel lblChecklist;
	private JPanel pictureRow;
	private JCheckBox chckbxHidePicture;
	private JLabel lblPicture;
	private File coverPicture;
	private long coverCapacity = -1;
	private JTabbedPane centerTabs;
	private boolean guideShown = false;
	private SecurityBadge securityBadge;
	private final CrypterSettings settings = new CrypterSettings();
	private boolean customChosen = false;

	private volatile boolean isKilled = false;


///////////////////////////////////////////////
		// CODING-RELATED-OBJECTS //
		////////////////////////////

	// Global reference to current configuration
	private INItializer currentConf;

	private Runnable afterCompleteRunnable = null;
	private File completedDirectoryImportExport = null;

	// field representing the source file loaded by user, this is the file to crypt/decrypt
	private File srcFile;
	private File[] srcFiles;

	// fied representing the img key file selected by user
	private File srcKeyImageFile;

	// CODERS objects - shared by methods
	private boolean flagCreateNewMonitor = false;
	public FileChangeMonitor fileMonitor;
	public FileChangeMonitor dictionaryMonitor;
	private ScreeptManagerFileOrFolder screeptManagerFoF;

	private JScrollPane scrollPaneDragNDropSource;
	private JPanel panelBackgroundDragSources;
	private JTree treeSourcesDragAndDrop;
	private JLabel lblSelectedFilesDragTitle;
	private JSeparator separatorDragNDropTitle;
	public VirtualFileDropPane panelVDragNDropPane;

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
		panelMainContainer.setLayout(new MigLayout(
				"fill,insets 0",
				"[100:200:200][100:205:205][30,grow][100px:250px:250px][100px:120px:120px]",
				"[40px:40px:40px,top][pref][30px:30px:34px][100px:150px][100px:200px:200px][100px:200px][:1px:1px]"));
		mainScrollPane = new JScrollPane();
		mainScrollPane.setMaximumSize(maxBodySize);
		mainScrollPane.setBorder(new EmptyBorder(0, 0, 0, 0));
		mainScrollPane.setViewportView(panelMainContainer);
		add(mainScrollPane, "cell 0 0,grow");

		panelHeader = new JPanel();
		panelHeader.setMinimumSize(new Dimension(10, 40));
		panelHeader.setMaximumSize(new Dimension(screenSize.width, 45));
		panelHeader.setForeground(SystemColor.menu);
		panelHeader.setBorder(BorderFactory.createEmptyBorder());
		panelHeader.setBackground(new Color(10,10,10));
		panelMainContainer.add(panelHeader, "cell 0 0 5 1,grow");
		panelHeader.setLayout(new MigLayout("fill,insets 0",
				"[85px:n][][100px][][100px:150px,grow][110px][130px][10px]",
				"[40px:40px]"));

		lblSourceFileStatic = new JLabel(I18n.t("crypter.source_file"));
		lblSourceFileStatic.setBackground(Color.DARK_GRAY);
		panelHeader.add(lblSourceFileStatic, "cell 0 0,alignx right");
		lblSourceFileStatic.setForeground(new Color(255, 239, 213));
		lblSourceFileStatic.setFont(new Font("Segoe UI", Font.BOLD, 14));

		lblSrcFileSel = new JLabel(I18n.t("app.no_file_selected"));
		lblSrcFileSel.setHorizontalTextPosition(SwingConstants.LEADING);
		lblSrcFileSel.setBackground(Color.DARK_GRAY);
		panelHeader.add(lblSrcFileSel, "cell 1 0,alignx right");
		lblSrcFileSel.setMaximumSize(new Dimension(180, 16));
		lblSrcFileSel.setForeground(new Color(135, 206, 235));
		lblSrcFileSel.setFont(new Font("Segoe UI", Font.PLAIN, 13));

		lblSelectedInputStatic = new JLabel(I18n.t("crypter.key_image"));
		lblSelectedInputStatic.setHorizontalTextPosition(SwingConstants.RIGHT);
		lblSelectedInputStatic.setHorizontalAlignment(SwingConstants.RIGHT);
		panelHeader.add(lblSelectedInputStatic, "cell 2 0,alignx right");
		lblSelectedInputStatic.setForeground(new Color(255, 239, 213));
		lblSelectedInputStatic.setFont(new Font("Segoe UI", Font.BOLD, 14));

		lblKeyImageSelected = new JLabel(I18n.t("app.no_file_selected"));
		panelHeader.add(lblKeyImageSelected, "cell 3 0");
		lblKeyImageSelected.setMaximumSize(new Dimension(180, 16));
		lblKeyImageSelected.setFont(new Font("Segoe UI", Font.PLAIN, 13));
		lblKeyImageSelected.setForeground(new Color(135, 206, 235));

		lblScreeptHeader = new JLabel(I18n.t("crypter.screept_file_crypt_decrypt"));
		lblScreeptHeader.setHorizontalAlignment(SwingConstants.CENTER);
		lblScreeptHeader.setForeground(Color.BLACK);
		lblScreeptHeader.setBackground(new Color(112, 128, 144));
		lblScreeptHeader.setFont(new Font("Lithos Pro Regular", Font.PLAIN, 17));
		panelHeader.add(lblScreeptHeader, "cell 4 0,growx,aligny center");

		btnCreept = new JButton("Creept");
		btnCreept.setHorizontalTextPosition(SwingConstants.RIGHT);
		btnCreept.setMinimumSize(new Dimension(130, 34));
		btnCreept.setIconTextGap(10);
		btnCreept.setIcon(new ImageIcon(IconsPathConfigurator.ICON_CRYPT));
		panelHeader.add(btnCreept, "cell 5 0,alignx right,aligny center");
		btnCreept.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		btnCreept.setRequestFocusEnabled(false);
		btnCreept.setForeground(Color.BLACK);
		btnCreept.setBorder(new LineBorder(Color.DARK_GRAY, 2, false));
		btnCreept.setFont(new Font("Lithos Pro Regular", Font.BOLD, 14));
		btnCreept.setBackground(GeneralConfig.ADVICE_FOOTER_OK_COLOR);

		btnDeCreept = new JButton("DeCreept");
		btnDeCreept.setHorizontalTextPosition(SwingConstants.RIGHT);
		btnDeCreept.setMinimumSize(new Dimension(130, 34));
		btnDeCreept.setIconTextGap(10);
		btnDeCreept.setIcon(new ImageIcon(IconsPathConfigurator.ICON_DECRYPT));
		panelHeader.add(btnDeCreept, "cell 6 0,alignx right,aligny center");
		btnDeCreept.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		btnDeCreept.setMargin(new Insets(0, 0, 0, 20));
		btnDeCreept.setRequestFocusEnabled(false);
		btnDeCreept.setForeground(Color.BLACK);
		btnDeCreept.setBorder(new LineBorder(Color.DARK_GRAY, 2, false));
		btnDeCreept.setBackground(GeneralConfig.ADVICE_FOOTER_KO_COLOR);
		btnDeCreept.setFont(new Font("Lithos Pro Regular", Font.BOLD, 14));

		panelStatus = new JPanel();
		panelStatus.setMaximumSize(new Dimension(screenSize.width, 200)); // grows with the "what is needed" lines
		panelStatus.setBorder(new LineBorder(new Color(105, 105, 105), 2));
		panelStatus.setBackground(new Color(112, 128, 144));
		panelMainContainer.add(panelStatus, "cell 0 1 5 1,grow,wmin 0");
		// two rows (controls, then the protection line); the fields grow and shrink with the window, hidden controls take no room
		panelStatus.setLayout(new MigLayout("insets 4 8 2 8, fillx, hidemode 3, gapx 8, gapy 2",
				"[][][][][][][][90:200:240][][grow,right]", "[28!][9!][22!][][]"));

		lblAesKeyStatic = new JLabel("Password:");
		lblAesKeyStatic.setForeground(new Color(255, 239, 213));
		panelStatus.add(lblAesKeyStatic, "cell 6 0");
		lblAesKeyStatic.setFont(new Font("Segoe UI", Font.BOLD, 14));

		AESKEYtext = new JPasswordField();
		AESKEYtext.setPreferredSize(new Dimension(12, 25));
		AESKEYtext.setMinimumSize(new Dimension(12, 25));
		AESKEYtext.setHorizontalAlignment(SwingConstants.CENTER);
		AESKEYtext.setEchoChar(DEFAULT_PSW_CHAR);
		AESKEYtext.setFont(new Font("Segoe UI", Font.PLAIN, 13));
		panelStatus.add(AESKEYtext, "cell 7 0, growx");
		AESKEYtext.setColumns(10);

		chckbxShowAesKey = new JCheckBox("");
		chckbxShowAesKey.setIcon(new ImageIcon(IconsPathConfigurator.ICON_INVISIBLE));
		chckbxShowAesKey.setSelectedIcon(new ImageIcon(IconsPathConfigurator.ICON_VISIBLE));
		chckbxShowAesKey.setRolloverIcon(chckbxShowAesKey.getIcon());
		chckbxShowAesKey.setOpaque(false);
		chckbxShowAesKey.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		chckbxShowAesKey.setForeground(Color.WHITE);
		chckbxShowAesKey.setFont(new Font("Segoe UI", Font.PLAIN, 13));
		panelStatus.add(chckbxShowAesKey, "cell 8 0");

		iconInfoMode = new JLabel("");
		iconInfoMode.setIcon(new ImageIcon(IconsPathConfigurator.ICON_GEN_INFO));
		panelStatus.add(iconInfoMode, "cell 2 0");

		lblSelectedModeStatic = new JLabel("Mode:");
		lblSelectedModeStatic.setForeground(new Color(255, 239, 213));
		panelStatus.add(lblSelectedModeStatic, "cell 0 0");
		lblSelectedModeStatic.setFont(new Font("Segoe UI", Font.BOLD, 14));

		comboModeCrypto = new JComboBox<CryptoMode>();
		comboModeCrypto.setPreferredSize(new Dimension(33, 24));
		comboModeCrypto.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		comboModeCrypto.setFont(new Font("Segoe UI", Font.PLAIN, 15));
		panelStatus.add(comboModeCrypto, "cell 1 0, growx");
		comboModeCrypto.setModel(new DefaultComboBoxModel<CryptoMode>(CryptoMode.values()));

		chckbxShuffle = new JCheckBox(I18n.t("crypter.shuffle_mode"));
		chckbxShuffle.setFont(new Font("Segoe UI", Font.PLAIN, 15));
		chckbxShuffle.setIcon(IconsPathConfigurator.IMG_ICON_LIGHT_OFF);
		chckbxShuffle.setDisabledIcon(new ImageIcon(IconsPathConfigurator.ICON_DELETE));
		chckbxShuffle.setSelectedIcon(IconsPathConfigurator.IMG_ICON_LIGHT_ON);
		chckbxShuffle.setRolloverIcon(chckbxShuffle.getIcon());
		chckbxShuffle.setToolTipText(encapsulateInHtml(shuffleTooltip));
		chckbxShuffle.setOpaque(false);
		chckbxShuffle.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		chckbxShuffle.setForeground(Color.WHITE);

		panelStatus.add(chckbxShuffle, "cell 4 0");

		chckbxHashKey = new JCheckBox(I18n.t("crypter.hash_key"));
		chckbxHashKey.setFont(new Font("Segoe UI", Font.PLAIN, 15));
		chckbxHashKey.setIcon(IconsPathConfigurator.IMG_ICON_LIGHT_OFF);
		chckbxHashKey.setDisabledIcon(new ImageIcon(IconsPathConfigurator.ICON_DELETE));
		chckbxHashKey.setSelectedIcon(IconsPathConfigurator.IMG_ICON_LIGHT_ON);
		chckbxHashKey.setDisabledSelectedIcon(new ImageIcon(IconsPathConfigurator.ICON_DELETE));
		chckbxHashKey.setRolloverIcon(chckbxHashKey.getIcon());
		chckbxHashKey.setToolTipText(encapsulateInHtml(hashedTooltip));
		chckbxHashKey.setOpaque(false);
		chckbxHashKey.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		chckbxHashKey.setForeground(Color.WHITE);

		panelStatus.add(chckbxHashKey, "cell 5 0");

		btnProtectionOptions = new JButton("Options...");
		btnProtectionOptions.setToolTipText(encapsulateInHtml(OptionDescriptions.crypterOption("Protection") + " " + OptionDescriptions.crypterOption("Folders")));
		btnProtectionOptions.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		btnProtectionOptions.setFocusable(false);
		btnProtectionOptions.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				CryptoMode current = (CryptoMode) comboModeCrypto.getSelectedItem();
				if (current != null && current != CryptoMode.CUSTOM && current.profile != null) {
					settings.loadFrom(current.profile);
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
		panelStatus.add(btnProtectionOptions, "cell 3 0");

		btnKeys = new JButton("Keys...");
		btnKeys.setToolTipText(encapsulateInHtml(I18n.tr("Public keys: your key pair and the people you send files to. They open the files with their own password, you never share yours.")));
		btnKeys.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		btnKeys.setFocusable(false);
		btnKeys.addActionListener(e -> KeysDialog.show(thisPanel));
		btnKeys.setVisible(false);
		panelStatus.add(btnKeys, "cell 3 0");

		securityBadge = new SecurityBadge();
		panelStatus.add(thinRule(), "cell 0 1 10 1, growx, h 1!");
		panelStatus.add(securityBadge, "cell 0 2 10 1, growx, wmin 0");

		// what Crypt and Decrypt need right now (mode, files, password, key image, picture)
		lblChecklist = new JLabel(" ");
		panelStatus.add(lblChecklist, "cell 0 3 10 1, growx, wmin 0");

		pictureRow = new JPanel(new MigLayout("insets 0, gapx 8, hidemode 3", "[][][grow]"));
		pictureRow.setOpaque(false);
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
		panelStatus.add(pictureRow, "cell 0 4 10 1, growx, wmin 0");
		restorePictureChoice();

		labelFlagCodeReady = new JLabel("");
		labelFlagCodeReady.setHorizontalAlignment(SwingConstants.CENTER);
		panelStatus.add(labelFlagCodeReady, "cell 9 0, alignx right");
		labelFlagCodeReady.setBorder(null);
		labelFlagCodeReady.setFont(new Font("SansSerif", Font.BOLD, 14));

		scrollPanelTabImagePreview = new JScrollPane();
		scrollPanelTabImagePreview.setBorder(new LineBorder(new Color(192, 192, 192), 0));
		scrollPanelTabImagePreview.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
		scrollPanelTabImagePreview.getViewport().setBackground(Color.DARK_GRAY);

		tabbedPane = new JTabbedPane(JTabbedPane.TOP);
		tabbedPane.setBackground(Color.DARK_GRAY);
		tabbedPane.setForeground(Color.LIGHT_GRAY);
		tabbedPane.setOpaque(true);
		tabbedPane.setBorder(new LineBorder(new Color(128, 128, 128)));
		tabbedPane.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);

		leftSplitTopPanel = new JPanel();
		leftSplitTopPanel.setBackground(new Color(40, 40, 40));
		leftSplitTopPanel.setLayout(new MigLayout(
				"fill,insets 0",
				"[grow][95px][95px][95px][grow]",
				"[30px:30px:30px] [100px,grow]"));

		// Left panel divided in two vertically (tree keys + infoTabbedPanel) - top component added later
		leftSplitPaneVertical = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
		leftSplitPaneVertical.setDividerLocation(leftVerticalDivHeight);
		leftSplitPaneVertical.setBottomComponent(tabbedPane);
		leftSplitPaneVertical.setTopComponent(leftSplitTopPanel);
		leftSplitPaneVertical.setContinuousLayout(true);
		leftSplitPaneVertical.setMaximumSize(maxSplitPaneSize);

		// leftSplitPaneVertical<->mainSplitTextAreaNDragger splitPanel
		mainSplitTextAreaMain = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
		mainSplitTextAreaMain.setDividerLocation(leftWidth);
		mainSplitTextAreaMain.setLeftComponent(leftSplitPaneVertical);
		mainSplitTextAreaMain.setContinuousLayout(true);
		mainSplitTextAreaMain.setMaximumSize(maxSplitPaneSize);

		// textArea<->fileDragDropperTree
		mainSplitTextAreaRight = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
		mainSplitTextAreaRight.setDividerLocation(parent.getMainFrame().getWidth()-rightWidth);
		mainSplitTextAreaRight.setLeftComponent(mainSplitTextAreaMain);
		mainSplitTextAreaRight.setContinuousLayout(true);
		mainSplitTextAreaRight.setMaximumSize(maxSplitPaneSize);
		panelMainContainer.add(mainSplitTextAreaRight, "cell 0 2 5 4,grow");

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
						if(checkIfReadyToCode() && !isCoderUsed()) {
							enableCoderButtons();
						}else {
							disableCoderButtons();
						}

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

	// Palette shared with ScreepTDarkLaf (IntelliJ "New UI" dark): cosmetic only, no behaviour depends on it.
	private static final Color UI_PANEL = new Color(0x2B2D30);
	private static final Color UI_CONTENT = new Color(0x1E1F22);
	private static final Color UI_SEPARATOR = new Color(0x393B40);
	private static final Color UI_BORDER = new Color(0x4E5157);
	private static final Color UI_ACCENT = new Color(0x3574F0);
	private static final Color UI_TEXT = new Color(0xDFE1E5);
	private static final Color UI_MUTED = new Color(0x9DA0A8);
	private static final Color UI_LINK = new Color(0x548AF7);

	/**
	 * Restyles the panel with the ScreepT Dark palette: flat surfaces, hairline separators, a primary
	 * action button and a dashed drop zone. Only colors, fonts and borders change; the logic is untouched.
	 */
	private void applyModernStyle() {
		Font regular = new Font("Segoe UI", Font.PLAIN, 13);
		Font bold = regular.deriveFont(Font.BOLD);
		javax.swing.border.Border hairline = BorderFactory.createLineBorder(UI_SEPARATOR, 1);

		setBackground(UI_PANEL);
		panelMainContainer.setBackground(UI_PANEL);
		mainScrollPane.getViewport().setBackground(UI_PANEL);

		// header: file labels on the left, title in the middle, actions on the right
		panelHeader.setBackground(UI_PANEL);
		panelHeader.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, UI_SEPARATOR));
		for (JLabel label : new JLabel[] { lblSourceFileStatic, lblSelectedInputStatic }) {
			label.setForeground(UI_MUTED);
			label.setFont(bold);
		}
		for (JLabel label : new JLabel[] { lblSrcFileSel, lblKeyImageSelected }) {
			label.setForeground(UI_LINK);
			label.setFont(regular);
		}
		lblScreeptHeader.setForeground(UI_TEXT);
		lblScreeptHeader.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 16));
		styleActionButton(btnCreept, true);
		styleActionButton(btnDeCreept, false);

		// status bar: password, mode, options and readiness message
		panelStatus.setBackground(UI_PANEL);
		panelStatus.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, UI_SEPARATOR));
		lblAesKeyStatic.setForeground(UI_MUTED);
		lblSelectedModeStatic.setForeground(UI_MUTED);
		comboModeCrypto.setFont(regular);
		chckbxShuffle.setFont(regular);
		chckbxHashKey.setFont(regular);

		// left column: key dictionary and its toolbar, log and image preview tabs
		leftSplitTopPanel.setBackground(UI_PANEL);
		for (JButton button : new JButton[] { btnDispoKeyImg, btnGenerateKeyImg, btnGenerateKeyPsw }) {
			styleToolButton(button);
		}
		scrollPaneTree.setBorder(hairline);
		scrollPaneTree.getViewport().setBackground(UI_CONTENT);
		tree.setBackground(UI_CONTENT);

		tabbedPane.setBackground(UI_PANEL);
		tabbedPane.setBorder(null);
		tabbedPane.putClientProperty("JTabbedPane.tabType", "underlined");
		for (int i = 0; i < tabbedPane.getTabCount(); i++) {
			tabbedPane.setBackgroundAt(i, UI_PANEL);
		}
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

		// right column: selected files pool and drop zone
		scrollPaneDragNDropSource.setBackground(UI_PANEL);
		scrollPaneDragNDropSource.setBorder(hairline);
		scrollPaneDragNDropSource.getViewport().setBackground(UI_PANEL);
		panelBackgroundDragSources.setBackground(UI_PANEL);
		lblSelectedFilesDragTitle.setForeground(UI_TEXT);
		lblSelectedFilesDragTitle.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 20));
		separatorDragNDropTitle.setForeground(UI_SEPARATOR);
		styleToolButton(btnAddSourceFile);
		btnAddSourceFile.setFont(bold);
		treeSourcesDragAndDrop.setBackground(UI_CONTENT);
		java.awt.Container treeContainer = SwingUtilities.getAncestorOfClass(JScrollPane.class, treeSourcesDragAndDrop);
		if (treeContainer instanceof JScrollPane) {
			((JScrollPane) treeContainer).setBorder(hairline);
			((JScrollPane) treeContainer).getViewport().setBackground(UI_CONTENT);
		}
		panelVDragNDropPane.setBackground(UI_CONTENT);
		panelVDragNDropPane.setBorder(BorderFactory.createDashedBorder(UI_BORDER, 1.5f, 6f, 4f, true));
		panelVDragNDropPane.message.setForeground(UI_MUTED);

		// splitters: no frames, a little breathing room around the three columns
		for (javax.swing.JSplitPane split : new javax.swing.JSplitPane[] { leftSplitPaneVertical, mainSplitTextAreaMain, mainSplitTextAreaRight }) {
			split.setBorder(null);
			split.setBackground(UI_PANEL);
		}
		mainSplitTextAreaRight.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
	}

	private void styleActionButton(JButton button, boolean primary) {
		button.putClientProperty("JButton.buttonType", "roundRect");
		button.setBorder(javax.swing.UIManager.getBorder("Button.border"));
		button.setFont(new Font("Segoe UI Semibold", Font.PLAIN, 14));
		button.setIconTextGap(8);
		button.setForeground(primary ? Color.WHITE : UI_TEXT);
		button.setBackground(primary ? UI_ACCENT : javax.swing.UIManager.getColor("Button.background"));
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
		if(fileMonitor != null)
			fileMonitor.removeAllFromListener();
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

		tabbedPane.addChangeListener(new ChangeListener() {

			@Override
			public void stateChanged(ChangeEvent e) {
				tabbedPane.setForeground(Color.LIGHT_GRAY);
				tabbedPane.setForegroundAt(tabbedPane.getSelectedIndex(), (Color.WHITE));
			}
		});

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
				// public keys need no password to encrypt (each recipient opens the file with its own)
				if (publicKeys || ScreeptUtils.checkPasswordStrengthDynamic(currentConf.getAesOpt().getSecurityLevel(), AESKEYtext, 10)) {
					try {
						screeptManagerFoF.setHashed(chckbxHashKey.isSelected());
						screeptManagerFoF.setRecipients(recipients);
						screeptManagerFoF.setCoverPicture(cover);
						new Thread(cripterRunner()).start();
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
					new Thread(decripterRunner()).start();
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
				if (modality == CryptoMode.CUSTOM && !customChosen) {
					customChosen = CrypterAdvancedDialog.show(thisPanel, settings);
				}
				refreshSecurityBadge();

				if (modality.isAES() && !engineMode){
					chckbxHashKey.setEnabled(true);
					chckbxHashKey.setForeground(Color.white);
				} else {
					chckbxHashKey.setEnabled(false);
					chckbxHashKey.setForeground(Color.lightGray);
				}

				// update configuration reference
				currentConf.getAesOpt().setFlagAes(modality.AES);
				currentConf.getSteganOpt().setFlagSteg(modality.STEG);
				mode = modality;
				updateModeInfoTooltip();
			}
		});
		CryptoMode mode = CryptoMode.getModeFromBoolean(currentConf.getAesOpt().isFlagAes(), currentConf.getSteganOpt().isFlagSteg());
		mode = restoreProtectionChoice(mode);
		comboModeCrypto.setSelectedItem(mode);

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

		// SELECT SINGLE FILE LISTENER
		btnAddSourceFile.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {

				// select input file or directory with fileChooser
				File selected = MainGuiGeneralAppStarter.fileDialogHelper.fileAndDirRead(thisPanel);
				addNewSourceFile(selected);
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
				mainApplication.menu.getMntmgenerateKeyImageSub().doClick();
			}
		});

		// CREATE NEW PASSWORD LISTENER
		btnGenerateKeyPsw.addActionListener(new ActionListener() {

			@Override
			public void actionPerformed(ActionEvent e) {
				CryptoMode m = (CryptoMode) comboModeCrypto.getSelectedItem();
				// only the Legacy modes are limited to 16 characters
				mainApplication.windowCreator.newGeneratePasswordFrame(m != null && m.profile == null ? AesCipher.limit : null);
			}
		});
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

	private Runnable decripterRunner() {
		return new Runnable() {

			@Override
			public void run() {

				File destinationDir = null;
				// retrieve source file array from dragNDrop panel
				srcFiles = panelVDragNDropPane.getTreeNodes();

				// ask user if he wants to delete decripted after closing ScreepT

				if (dialogHelper.yesOrNo(I18n.t("crypter.delete_decripted_file_s_after_exiting"), I18n.t("crypter.delete_decripted_when_sw_will_be"))) {
					appendMainTextArea(I18n.t("crypter.decripted_files_will_be_exported_to"));
					// if temporary mode create temp folder ScreepT on desktop
					destinationDir = new File(GeneralConfig.TEMP_DECRIPTED_ROOT_PATH);

					if (fileMonitor == null) {
						flagCreateNewMonitor = true;
					} else {
						flagCreateNewMonitor = false;
					}
				} else {
					appendMainTextArea(I18n.t("crypter.waiting_input_from_user"));
					// get output asking to user
					destinationDir = MainGuiGeneralAppStarter.fileDialogHelper.directoWrite(parentFrame);
					appendMainTextArea(I18n.t("crypter.chosen_input") + destinationDir + "\n\n");
				}

				CrypterResultDTO result = new CrypterResultDTO();

				// first recognize selected combo Mode selected
				mode = (CryptoMode) comboModeCrypto.getSelectedItem();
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
						destinationDir.mkdir();
					}
				}

				StringBuilder builder = new StringBuilder();
				int nFilesSource = srcFiles.length;
				int nProgrFile = 0;

				for (File currentFile : srcFiles) {

					if (currentFile != null && currentFile.exists() && destinationDir != null) {

						builder.append(I18n.t("crypter.starting_conversion_of_file")).append(nProgrFile + 1).append("/").append(nFilesSource).append("[")
								.append(currentFile.getName()).append("]");
						int progressPerc = nProgrFile * 100 / nFilesSource;

						if (nProgrFile == 0)
							progressPerc = 1;

						if (srcFiles.length > 1) {
							generalProgress.update(progressPerc - 1, builder.toString(), true);
						} else {
							generalProgress.update(50, builder.toString(), true);
							generalProgress.getGeneralBar().setIndeterminate(true);
						}

						appendLogTextArea(builder.toString());
						nProgrFile++;

						boolean shuffle = chckbxShuffle.isSelected() && chckbxShuffle.isEnabled();
						try {
							result = screeptManagerFoF.decrYpt(mode, currentFile, destinationDir, AESKEYtext.getPassword(), srcKeyImageFile, shuffle);
						} catch (Exception e) {
							logger.error("There was an exception:", e);
							result.resultOK = false;
						}
					}

					appendMainTextArea(screeptManagerFoF.getOutputStats());
				}

				if (generalProgress != null) {
					generalProgress.update(100, null, true);
				}
				// INFORM USER ABOUT ESIT OF DECRYPT OPERATION
				if (result.resultOK) {
					String msg = I18n.t("crypter.operation_completed_succesfully_do_you_want");
					if (dialogHelper.yesOrNo(msg, "SUCCESS!")) {
						removeTreeFiles();
					}

					GuiUtilsExtended.openInFileSystem(destinationDir);

					appendLogTextArea("\n" + msg);
					srcFile = null;

				} else {
					if(result.interrupted) {
						String msg = I18n.t("crypter.process_interrupted");
						dialogHelper.info(msg, (String)null);
						appendLogTextArea("\n" + msg);

						askUserIfWantsToDelete(destinationDir);

					} else if (destinationDir != null) {
						String msg = I18n.t("crypter.something_went_wrong");
						dialogHelper.error(msg, (String)null);
						appendLogTextArea("\n" + msg);

						askUserIfWantsToDelete(destinationDir);
					} else {
						// cancelled by user: no message needed
					}

				}

				appendMainTextArea(screeptManagerFoF.getOutputStats());
				tabbedPane.setSelectedIndex(0);

				if (flagCreateNewMonitor && fileMonitor == null) {
					fileMonitor = new FileChangeMonitor(destinationDir, null);
				}

				appendMainTextArea(I18n.t("crypter.completed"));

				runRunnableImpExp(result.resultOK, destinationDir);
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

	private Runnable cripterRunner() {
		return new Runnable() {

			@Override
			public void run() {
				if (!confirmPictureCopies()) {
					return; // cancelled by user
				}
				textAreaMain.setText(I18n.t("crypter.waiting_input_from_user"));

				// get output asking to user
				File destinationDir = MainGuiGeneralAppStarter.fileDialogHelper.directoWrite(parentFrame);

				appendMainTextArea(I18n.t("crypter.chosen_input") + destinationDir + "\n\n");

				// retrieve source file array from dragNDrop panel
				srcFiles = panelVDragNDropPane.getTreeNodes();

				CrypterResultDTO result = new CrypterResultDTO();

				// first recognize selected combo Mode selected
				mode = (CryptoMode)comboModeCrypto.getSelectedItem();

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
						destinationDir.mkdir();
					}
				}

				StringBuilder builder = new StringBuilder();
				int nFilesSource = srcFiles.length;
				int nProgrFile = 0;

				for (File currentFile : srcFiles) {

					if (currentFile != null && currentFile.exists() && destinationDir != null) {

						builder.append(I18n.t("crypter.starting_conversion_of_file")).append(nProgrFile+1).append("/").append(nFilesSource)
						.append("[").append(currentFile.getName()).append("]");
						int progressPerc = nProgrFile*100/nFilesSource;
						if(nProgrFile == 0)
							progressPerc = 1;

						if (srcFiles.length > 1) {
							generalProgress.update(progressPerc - 1, builder.toString(), true);
						} else {
							generalProgress.update(50, builder.toString(), true);
							generalProgress.getGeneralBar().setIndeterminate(true);
						}

						appendLogTextArea(builder.toString());
						nProgrFile ++;

						boolean shuffle = chckbxShuffle.isSelected() && chckbxShuffle.isEnabled();
						try {
							screeptManagerFoF.setOutputMode(settings.outputMode);
							screeptManagerFoF.setProfileOverride(mode == CryptoMode.CUSTOM ? settings.buildProfile() : null);
							result = screeptManagerFoF.crYpt(mode, currentFile, destinationDir, AESKEYtext.getPassword(), srcKeyImageFile, shuffle);
							if (result.resultOK) {
								saveProtectionChoice(mode);
							}
						} catch (Exception e) {
							logger.error("There was an exception:", e);
							result.resultOK = false;
						}
					}
					appendMainTextArea(screeptManagerFoF.getOutputStats());
				}

				if (generalProgress != null) {
					generalProgress.update(100, null, true);
				}
				// INFORM USER ABOUT ESIT OF CRYPT OPERATION
				if(result.resultOK) {
					String msg = I18n.t("crypter.operation_completed_succesfully_do_you_want");
					if(dialogHelper.yesOrNo(msg,"SUCCESS!")) {
						removeTreeFiles();
					}

					GuiUtilsExtended.openInFileSystem(destinationDir);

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
						String msg = I18n.t("crypter.something_went_wrong");
						dialogHelper.error(msg,I18n.t("crypter.an_error_occurred"));
						logger.error(msg);
						appendLogTextArea("\n" + msg);

						askUserIfWantsToDelete(destinationDir);
					}
					else{
						// cancelled by user: no message needed
					}
				}

				appendMainTextArea(screeptManagerFoF.getOutputStats());
				tabbedPane.setSelectedIndex(0);

				appendMainTextArea(I18n.t("crypter.completed"));

				runRunnableImpExp(result.resultOK, destinationDir);
			}
		};
	}

	private void askUserIfWantsToDelete(File resultDirectory) {
		if(resultDirectory != null && resultDirectory.isDirectory() && resultDirectory.exists()) {
			logger.debug("Asking to user if he wants to delete directory: " + resultDirectory);
			if(dialogHelper.yesOrNo(I18n.t("crypter.do_you_want_to_delete") + resultDirectory + I18n.t("crypter.s_content"), I18n.t("crypter.delete_content"))) {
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

	private void runRunnableImpExp(boolean resultOK, File destinationDir) {
		if(resultOK) {
			setCompletedDirectoryImportExport(destinationDir);
			if(getCompletedDirectoryImportExport() != null && getAfterCompleteRunnable() != null) {
				SwingUtilities.invokeLater(getAfterCompleteRunnable());
			}
		}
	}

	private void initializeTextAreas() {
		scrollPaneLog = new JScrollPane();
		scrollPaneLog.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
		tabbedPane.addTab(I18n.t("crypter.screept_log"), null, scrollPaneLog, null);
		tabbedPane.setBackgroundAt(0, new Color(216, 191, 216));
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
		tabbedPane.addTab(I18n.t("crypter.img_preview"), null, scrollPanelTabImagePreview, null);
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
		tabbedPane.setBackgroundAt(1, new Color(169, 169, 169));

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
		mainSplitTextAreaMain.setRightComponent(centerTabs);
//		panelMainContainer.add(scrollPaneText, "cell 2 2 1 4,grow");

		textAreaMain.setText(I18n.t("crypter.welcome_to_screept_are_you_ready_2"));
		textAreaMain.setCaretPosition(0);
		guideShown = true;
		textAreaMain.revalidate();
		textAreaMain.repaint();
	}

	/** The instructions, as a rendered page in the selected language (text in the i18n packs: crypter.guide_html). */
	private JScrollPane buildGuideScroll() {
		javax.swing.JEditorPane guidePane = new javax.swing.JEditorPane();
		javax.swing.text.html.HTMLEditorKit kit = new javax.swing.text.html.HTMLEditorKit();
		javax.swing.text.html.StyleSheet css = new javax.swing.text.html.StyleSheet();
		css.addStyleSheet(kit.getStyleSheet());
		css.addRule("body { font-family: 'Segoe UI', SansSerif; font-size: 13pt; color: #e6e6e6; margin: 14px 18px 14px 18px; }");
		css.addRule("h2 { color: #ffffff; font-size: 19pt; margin-bottom: 4px; }");
		css.addRule("h3 { color: #7fd1ff; font-size: 14pt; margin-top: 14px; margin-bottom: 2px; }");
		css.addRule("b { color: #ffffff; }");
		css.addRule("i { color: #c8d8e8; }");
		css.addRule("li { margin-bottom: 5px; }");
		css.addRule("p { margin-top: 4px; margin-bottom: 4px; }");
		kit.setStyleSheet(css);
		guidePane.setEditorKit(kit);
		guidePane.setEditable(false);
		guidePane.setBackground(new Color(30, 30, 30));
		guidePane.setText("<html><body>" + I18n.t("crypter.guide_html") + "</body></html>");
		guidePane.setCaretPosition(0);
		JScrollPane sp = new JScrollPane(guidePane);
		sp.setBorder(new LineBorder(new Color(128, 128, 128), 2));
		sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		sp.getVerticalScrollBar().setUnitIncrement(18);
		return sp;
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

		btnDispoKeyImg = new JButton(I18n.t("old.one_use"));
		btnDispoKeyImg.setToolTipText(I18n.t("crypter.select_a_disposable_image_that_will"));
		btnDispoKeyImg.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		btnDispoKeyImg.setIcon(new ImageIcon(IconsPathConfigurator.ICON_KEY_DICT));
		btnDispoKeyImg.setRequestFocusEnabled(false);
		btnDispoKeyImg.setBorder(null);
		btnDispoKeyImg.setForeground(Color.BLACK);
		btnDispoKeyImg.setBackground(new Color(200,200,200));
		btnDispoKeyImg.setFont(new Font("Segoe UI", Font.BOLD, 12));
		btnDispoKeyImg.setMinimumSize(minimumBtnTreeSize);
		leftSplitTopPanel.add(btnDispoKeyImg, "cell 1 0 1 1");

		btnGenerateKeyImg = new JButton(I18n.t("crypter.img_keygen"));
		btnGenerateKeyImg.setToolTipText(I18n.t("crypter.generate_a_new_random_key_image"));
		btnGenerateKeyImg.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		btnGenerateKeyImg.setIcon(new ImageIcon(IconsPathConfigurator.ICON_ADD));
		btnGenerateKeyImg.setRequestFocusEnabled(false);
		btnGenerateKeyImg.setBorder(null);
		btnGenerateKeyImg.setForeground(Color.BLACK);
		btnGenerateKeyImg.setBackground(new Color(200,200,200));
		btnGenerateKeyImg.setFont(new Font("Segoe UI", Font.BOLD, 12));
		btnGenerateKeyImg.setMinimumSize(minimumBtnTreeSizeBig);
		leftSplitTopPanel.add(btnGenerateKeyImg, "cell 2 0 1 1");

		btnGenerateKeyPsw = new JButton(I18n.t("crypter.psw_keygen"));
		btnGenerateKeyPsw.setToolTipText(I18n.t("crypter.generate_a_new_random_password_with"));
		btnGenerateKeyPsw.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		btnGenerateKeyPsw.setIcon(new ImageIcon(IconsPathConfigurator.ICON_ADD));
		btnGenerateKeyPsw.setRequestFocusEnabled(false);
		btnGenerateKeyPsw.setBorder(null);
		btnGenerateKeyPsw.setForeground(Color.BLACK);
		btnGenerateKeyPsw.setBackground(new Color(200, 200, 200));
		btnGenerateKeyPsw.setFont(new Font("Segoe UI", Font.BOLD, 12));
		btnGenerateKeyPsw.setMinimumSize(minimumBtnTreeSizeBig);
		leftSplitTopPanel.add(btnGenerateKeyPsw, "cell 3 0 1 1");

		// initialize tree
		scrollPaneTree = new JScrollPane();
		scrollPaneTree.setBackground(new Color(80,80,80));
		scrollPaneTree.setBorder(new LineBorder(new Color(153, 153, 153)));
		leftSplitTopPanel.add(scrollPaneTree, "cell 0 1 5 1,grow");

		/** TREE TO DRAG AND DROP SOURCE FILES **/

		scrollPaneDragNDropSource = new JScrollPane();
		scrollPaneDragNDropSource.setBackground(Color.LIGHT_GRAY);
		scrollPaneDragNDropSource.setBorder(new LineBorder(new Color(119, 136, 153), 3, true));
		scrollPaneDragNDropSource.setMaximumSize(maxBodySize);
		mainSplitTextAreaRight.setRightComponent(scrollPaneDragNDropSource);
//		panelMainContainer.add(scrollPaneDragNDropSource, "cell 3 2 2 4,grow");

		panelBackgroundDragSources = new JPanel();
		panelBackgroundDragSources.setBackground(new Color(220, 220, 220));
		panelBackgroundDragSources.setMaximumSize(maxBodySize);
		scrollPaneDragNDropSource.setViewportView(panelBackgroundDragSources);
		panelBackgroundDragSources.setLayout(new MigLayout(
				"fill, insets 2",
				"[grow][40px:50px:350px,grow]",
				"[50px][][30px][300px,grow][150px,grow]"));

		lblSelectedFilesDragTitle = new JLabel(I18n.t("crypter.selected_files_pool"));
		lblSelectedFilesDragTitle.setHorizontalTextPosition(SwingConstants.CENTER);
		lblSelectedFilesDragTitle.setBorder(null);
		lblSelectedFilesDragTitle.setHorizontalAlignment(SwingConstants.CENTER);
		lblSelectedFilesDragTitle.setForeground(Color.BLACK);
		lblSelectedFilesDragTitle.setFont(new Font("Lithos Pro Regular", Font.BOLD, 22));
		lblSelectedFilesDragTitle.setBackground(new Color(112, 128, 144));
		panelBackgroundDragSources.add(lblSelectedFilesDragTitle, "cell 0 0 2 1,growx");

		separatorDragNDropTitle = new JSeparator();
		panelBackgroundDragSources.add(separatorDragNDropTitle, "cell 0 1 2 1,growx");

		btnAddSourceFile = new JButton(I18n.t("crypter.add_source_file_or_folder"));
		btnAddSourceFile.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		panelBackgroundDragSources.add(btnAddSourceFile, "cell 0 2 2 1,grow");
		btnAddSourceFile.setRequestFocusEnabled(false);
		btnAddSourceFile.setBorder(new LineBorder(new Color(0, 0, 0), 1));
		btnAddSourceFile.setForeground(SystemColor.text);
		btnAddSourceFile.setFont(new Font("Lithos Pro Regular", Font.PLAIN, 15));
		btnAddSourceFile.setBackground(Color.DARK_GRAY);

		treeSourcesDragAndDrop = new JTree();
		treeSourcesDragAndDrop.setBackground(new Color(220, 220, 220));
		treeSourcesDragAndDrop.setBorder(BorderFactory.createEmptyBorder());
		JScrollPane treeContainer = new JScrollPane();
		treeContainer.setBorder(BorderFactory.createLineBorder(Color.DARK_GRAY, 2));
		treeContainer.setViewportView(treeSourcesDragAndDrop);
		panelBackgroundDragSources.add(treeContainer, "cell 0 3 2 1,grow");

		panelVDragNDropPane = new VirtualFileDropPane(treeSourcesDragAndDrop, scrollPaneDragNDropSource);
		panelVDragNDropPane.setPreferredSize(new Dimension(250, 250));
		panelVDragNDropPane.setMaximumSize(new Dimension(maxBodySize.width, 350));
		panelVDragNDropPane.message.setText(I18n.t("crypter.drag_your_files_here"));
		panelVDragNDropPane.message.setFont(new Font("SansSerif", Font.BOLD, 16));
		panelVDragNDropPane.setBorder(new LineBorder(new Color(0, 0, 0), 2, true));
		panelVDragNDropPane.setBackground(Color.BLACK);
		panelBackgroundDragSources.add(panelVDragNDropPane, "cell 0 4 2 1,grow");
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
		if (m == CryptoMode.CUSTOM) {
			try {
				return settings.buildProfile().needsKeyImage();
			} catch (IllegalArgumentException e) {
				return false;
			}
		}
		return m.isSTEG();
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
		File[] sources = panelVDragNDropPane == null ? null : panelVDragNDropPane.getTreeNodes();
		boolean password = m == null || m.profile != null || m.isAES() || sources != null && checklist.hasEncrypted(sources);
		btnKeys.setVisible(publicKeys);
		// "Options..." would leave the public keys mode for the custom one
		btnProtectionOptions.setVisible(m != null && m.profile != null && m != CryptoMode.SECURE_PUBLIC);
		lblAesKeyStatic.setVisible(password);
		AESKEYtext.setVisible(password);
		chckbxShowAesKey.setVisible(password);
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
				profile = m == CryptoMode.CUSTOM ? settings.buildProfile() : m.profile;
			} catch (IllegalArgumentException e) {
				profile = null;
			}
		}
		char[] pw = AESKEYtext.getPassword();
		showSecretControls(m, profile);
		securityBadge.refresh(profile, AESKEYtext.isVisible() ? pw : null, m != null && srcKeyImageFile == null && needsKeyImage(m));
		java.util.Arrays.fill(pw, '\0');
		refreshChecklist(m, profile);
	}

	private String lastChecklist = "";

	private void refreshChecklist(CryptoMode m, screept.crypter.engine.CryptoProfile profile) {
		if (lblChecklist == null || panelVDragNDropPane == null) {
			return;
		}
		CrypterChecklist.State s = new CrypterChecklist.State();
		s.mode = m;
		s.profile = profile;
		File[] src = panelVDragNDropPane.getTreeNodes();
		s.sources = src != null ? src : new File[0];
		s.passwordEntered = AESKEYtext.getDocument().getLength() > 0;
		s.keyImage = srcKeyImageFile;
		s.hideInPicture = settings.hideInPicture && pictureRow.isVisible();
		s.picture = coverPicture;
		s.pictureCapacity = coverCapacity;
		s.haveKeys = KeysDialog.identityFile().isFile();
		s.people = s.haveKeys && profile != null && !profile.kdf.passwordBased() ? KeysDialog.selectedCount() : 0;
		String html = "<html>" + checklist.encryptLine(s) + "<br>" + checklist.decryptLine(s) + "</html>";
		if (!html.equals(lastChecklist)) {
			lastChecklist = html;
			lblChecklist.setText(html);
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
			lblPicture.setForeground(Color.WHITE);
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
		CryptoMode selectedMode = (CryptoMode)comboModeCrypto.getSelectedItem();

		// check the operation requested according to combo box value
		//(see enum custom type)
		boolean ready = true;
		String checkEsit = "";
		int selectedFilesN = panelVDragNDropPane.getNumFirstLevelNodes();

		if(selectedFilesN == 0) {
			// MISSING source file
			lblSrcFileSel.setText(I18n.t("app.no_file_selected"));
			labelFlagCodeReady.setForeground(new Color(111, 127, 143));
			checkEsit += I18n.t("crypter.source_file_missing");
			ready = false;
		}else {
			lblSrcFileSel.setText(selectedFilesN + I18n.t("crypter.selected"));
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
				btnCreept.setToolTipText(btnCreept.isEnabled()? I18n.t("crypter.ready_to_encrypt_files") : labelFlagCodeReady.getText());				btnDeCreept.setToolTipText(btnDeCreept.isEnabled()? I18n.t("crypter.ready_to_decrypt_files") : labelFlagCodeReady.getText());			}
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

	private void removeTreeFiles() {
		panelVDragNDropPane.removeAll();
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
		logger.debug("Adding file to selection...");
		boolean alreadyLoaded = selected != null && isFileAlreadyLoadedInRoot(selected); // null = chooser cancelled
		if (selected!=null && selected.exists() && !alreadyLoaded) {
			srcFile = selected;
			panelVDragNDropPane.addFileToTree(selected);
			String newdisplayed = StringWorker.fitToMaxLentgh(selected.getName(), labelLengthLimit);
			// update gui
			panelVDragNDropPane.message.setText(newdisplayed + I18n.t("crypter.added_to_list"));

			appendMessageTxtAreas(I18n.t("crypter.source_file_loaded")+srcFile.getAbsolutePath());
			dialogHelper.info(I18n.t("crypter.source_file_correctly_loaded"), I18n.t("crypter.file_loaded"));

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

	private void disableCoderButtons() {
		btnCreept.setEnabled(false);
		btnDeCreept.setEnabled(false);
	}

	private void enableCoderButtons() {
		btnCreept.setEnabled(true);
		btnDeCreept.setEnabled(true);
	}

	private void disableSelectionButtons() {
		btnDispoKeyImg.setEnabled(false);
		btnGenerateKeyImg.setEnabled(false);
		btnAddSourceFile.setEnabled(false);
		comboModeCrypto.setEnabled(false);
		chckbxShuffle.setEnabled(false);
		chckbxHashKey.setEnabled(false);
		AESKEYtext.setEnabled(false);
		panelVDragNDropPane.dropActionEnabled = false;
	}

	private void enableSelectionButtons() {
		btnDispoKeyImg.setEnabled(true);
		btnGenerateKeyImg.setEnabled(true);
		btnAddSourceFile.setEnabled(true);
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
		tabbedPane.setSelectedIndex(0);
	}

	public void initGuiFromConfig() {

		SwingUtilities.invokeLater(new Runnable() {

			@Override
			public void run() {
				chckbxShuffle.setSelected(currentConf.getSteganOpt().isUltraSecure());
				Font logFont = textAreaLog.getFont();
				textAreaLog.setFont(new Font(logFont.getName(), logFont.getStyle(), currentConf.getGuiOpt().getLogFontSize()-1));
				textAreaMain.setFont(new Font("Segoe UI", Font.PLAIN, 17));

				GUIStyleSettingsExtended.setStyle(currentConf.getGuiOpt().getPreferredStyle(), currentConf.getGuiOpt().nimbusSize);
				GUIStyleSettingsExtended.applyNimbusSize(null, currentConf.getGuiOpt().nimbusSize);
//				SplitPaneUtils.resetAllDIviderColors(thisPanel, new Color(40,40,40));
			}
		});
	}

	public void showMessageImageNotSupported() {
		if(dialogHelper.yesOrNo(I18n.t("app.image_type_not_supported_do_you"), I18n.t("crypter.image_not_supported"))) {
			mainApplication.menu.getMntmImageViewer().doClick();
		}
	}

	public boolean isCoderUsed() {
		return (screeptManagerFoF != null && screeptManagerFoF.coderUsed);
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

	public JTabbedPane getTabbedPane() {
		return tabbedPane;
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

	public Runnable getAfterCompleteRunnable() {
		return afterCompleteRunnable;
	}

	public void setAfterCompleteRunnable(Runnable afterCompleteRunnable) {
		this.afterCompleteRunnable = afterCompleteRunnable;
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
			tooltip = encapsulateInHtml(engineModeTooltip + " Current: " + mode.profile.describe() + ".");

		} else if (mode.equals(CryptoMode.ONLY_AES)) {
			tooltip = encapsulateInHtml(onlyAesTooltip);

		} else if (mode.equals(CryptoMode.ONLY_STEG)) {
			tooltip = encapsulateInHtml(onlyStegTooltip);

		} else if (mode.equals(CryptoMode.COMPLETE)){
			tooltip = encapsulateInHtml(completeModeTooltip);
		}

		iconInfoMode.setToolTipText(tooltip);
	}

}
