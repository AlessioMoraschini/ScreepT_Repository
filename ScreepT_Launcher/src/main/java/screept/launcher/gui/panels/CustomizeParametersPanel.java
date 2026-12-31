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
package screept.launcher.gui.panels;

import various.common.light.i18n.I18n;
import javax.swing.JFrame;

import org.apache.log4j.Logger;

import mainlauncher.ScreepTLauncher;
import net.miginfocom.swing.MigLayout;
import os.commons.om.OSinfo;
import os.commons.utils.SysUtils;
import resources.GeneralConfig;
import resources.IconsPathConfigurator;
import resources.ImagesPathConfigurator;
import screept.launcher.utils.IniFileManager;
import screept.launcher.utils.JreDownloader;
import screept.launcher.utils.JvmHelper;
import screept.launcher.gui.utils.JvmNameRenderer;
import screept.launcher.utils.JvmProfiles;
import various.common.light.gui.GuiUtils;
import various.common.light.gui.dialogs.msg.JOptionHelper;
import various.common.light.utility.string.StringWorker;

import javax.swing.JLabel;
import javax.swing.JPanel;

import java.awt.Color;
import screept.launcher.gui.utils.LauncherTheme;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.text.DecimalFormat;
import java.util.ArrayList;

import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import javax.swing.JComboBox;
import javax.swing.JCheckBox;
import javax.swing.JSlider;
import javax.swing.JSeparator;

public class CustomizeParametersPanel extends JFrame{
	private static final long serialVersionUID = 1712282193344302745L;

	// CustomizeParametersPanel logger
	static Logger logger = Logger.getLogger(CustomizeParametersPanel.class); 
	
	public static final DecimalFormat TWO_DECIMAL_FORMATTER = new DecimalFormat("#.##");
	private static final String TOOLTIP_GRAPHICS_SCALE = "<html>Choose general resize factor used for Graphics elements (GUI). <br>(This can have no effect with some java versions).</html>";
	private static final String TOOLTIP_LEVEL_LOG = "Choose a value between 'OFF'(logging feature disabled) and 'ALL'. This can have an impact for overall speed and memory usage (OFF = max speed)";
	private static final String TOOLTIP_STACK_SIZE = "This is the memory used by java JVM to store variables in ram memory called stack. \nHigh value = more reliability but less free memory for other dynamic values!";
	private static final String TOOLTIP_MIN_RAM_SIZE = "This is the minimum heap ram value used bj JVM to start ScreepT dynamic data allocation";
	private static final String TOOLTIP_MAX_RAM_SIZE = "This is the maximum heap ram value used bj JVM allocated to ScreepT for dynamic data allocation";
	private static final String TOOLTIP_DISPLAY_SHELL = "When checked, the launcher will keep an open active command line shell with the logger's output";
	private static final String TOOLTIP_LAUNCH_AS_JAR_WARN = I18n.t("launcher.single_jar_tip");
	private static final String TOOLTIP_LAUNCH_AS_JAR = I18n.t("launcher.single_jar_tip");
	private static final String TOOLTIP_LAUNCH_AS_CLASS = I18n.t("launcher.single_jar_tip");
	private final String TOOLTIP_INFO_JVM = I18n.t("launcher.select_your_preferred_but_remember_that")
			+ IniFileManager.MIN_JRE_VERSION + " - " + IniFileManager.MAX_JRE_VERSION_FULL_COMPATIBILITY;
	private final String TOOLTIP_WARN_JVM = I18n.t("launcher.it_seems_that_chosen_version_is")
			+ IniFileManager.MIN_JRE_VERSION + " - " + IniFileManager.MAX_JRE_VERSION_FULL_COMPATIBILITY;
	
	private static final String TITLE_LAUNCH_AS_JAR = I18n.t("launcher.single_jar");
	
	private static final int DEF_FIXED_HEIGHT = 460;
	private static final int DEF_FIXED_WIDTH = 780;
	
	public static boolean active = false;
	private CustomizeParametersPanel thisPanel;
	private LauncherMainPanel parentStarterPanel;
	private JLabel lblMaxMemory;
	private JLabel lblMinMemory;
	private JSpinner spinnerMinMemoryMB;
	private JSpinner spinnerMaxMemoryMB;
	private JButton btnExitConfiguration;
	private JButton btnReloadInitialConfig;
	private JButton btnLoadScreeptDefault;
	private JButton btnSaveConfig;
	
	private int backupMinMemoryXms;
	private int backupMaxMemoryXmx;
	private int backupStackSize;
	private String backupLogLevel;
	private boolean backupViewShell;
	private boolean backupLaunchAsJar;
	private float backupScaleGuiPerc;
	private String backupPreferredJvm;
	
	private static final int defaultMinMemXms = (int) IniFileManager.DEFAULT_INITIAL_MEMORY_MB;
	private static final int defaultMaxMemXmx = 512;
	private static final int defaultStackSize = IniFileManager.DEFAULT_JVM_STACK_MB;
	/** Collector flags, in the order of the combo: the same order as GC_NAME_IDS */
	private static final String[] GC_FLAGS = { JvmProfiles.GC_JVM_DEFAULT, JvmProfiles.GC_SERIAL, JvmProfiles.GC_PARALLEL, JvmProfiles.GC_G1 };
	private static final String[] GC_NAME_IDS = { "launcher.gc_jvm_default", "launcher.gc_serial", "launcher.gc_parallel", "launcher.gc_g1" };
	private static final String[] GC_DESC_IDS = { "launcher.gc_jvm_default_desc", "launcher.gc_serial_desc", "launcher.gc_parallel_desc", "launcher.gc_g1_desc" };
	private static final float defaultScaleGuiPerc = 1.0f;
	
	private JLabel lblMaxWarninig;
	private JLabel lblMinWarninig;
	
	private JSpinner spinnerXssMemory;
	private JLabel lblStackSize;
	private JLabel lblLogLevel;
	private JLabel lblSTackSizeInfo;
	private JLabel lblLogLevelInfo;
	private JComboBox<String> comboLogLevel;
	private JCheckBox chckbxActiveShell;
	private JCheckBox chckBoxLaunchAsJar;
	private JSlider sliderGuiScale;
	private JLabel dynLblScaleGui;
	private JLabel labelGuiScale;
	private JComboBox<String> comboPrefJvm;
	private ArrayList<String> jvmHomes = new ArrayList<String>();
	private java.util.List<String> jvmLabels = new ArrayList<String>();
	private javax.swing.JEditorPane jvmInfoPane;
	private JButton btnDownloadJava;
	private JLabel lblProfile;
	private JLabel lblGc;
	private JComboBox<String> comboProfile;
	private JComboBox<String> comboGc;
	private javax.swing.JEditorPane gcInfoPane;
	private String backupGc;
	private boolean applyingProfile;
	private JLabel lblPreferredJvm;
	private JLabel lblJvmInfo;
	
	private OSinfo currentOS = new OSinfo();
	private JSeparator separator;
	
	public boolean JVM_WARN = false;
	private JLabel lblLaunchJarIconWarn;
	private JPanel basicBox;
	private JPanel advancedBox;
	private JButton btnAdvanced;
	private JLabel labelGuiScaleInfo;
	
	//ArrayList<String> foundJvmHomeList = SysUtils.findJvmVersionsInstalled(currentOS);
	
	public CustomizeParametersPanel(String title, LauncherMainPanel parentPanel) {
		getContentPane().setForeground(new Color(220, 220, 220));
		
		logger.info(this.getClass().getName() + " Starting...");
		
		// CUSTOM SETTINGS
		
		active = true;
		thisPanel = this;
		
		thisPanel.setTitle(title);	
		parentStarterPanel = parentPanel;
		
		GuiUtils.centerFrame(this, DEF_FIXED_WIDTH, DEF_FIXED_HEIGHT);
		thisPanel.setLocationRelativeTo(parentStarterPanel);
		this.setAlwaysOnTop(true);

		// END CUSTOM SETTINGS
		
		getContentPane().setBackground(Color.DARK_GRAY);
		// what everybody understands on top, the technical values in a box opened on request
		getContentPane().setLayout(new MigLayout("insets 16, fillx, hidemode 3, wrap 1, gapy 8", "[grow,fill]"));
		basicBox = formBox();
		advancedBox = formBox();
		
		lblMaxMemory = new JLabel(I18n.t("launcher.max_memory_mb"));
		lblMaxMemory.setForeground(new Color(220, 220, 220));
		basicBox.add(lblMaxMemory);
		
		lblMaxWarninig = new JLabel("");
		
		
		lblMinMemory = new JLabel(I18n.t("launcher.min_memory_mb"));
		lblMinMemory.setForeground(new Color(220, 220, 220));
		advancedBox.add(lblMinMemory);
		
		lblMinWarninig = new JLabel("");
		
		
		spinnerMaxMemoryMB = new JSpinner();
		spinnerMaxMemoryMB.setOpaque(true);
		spinnerMaxMemoryMB.setCursor(GuiUtils.CURSOR_HAND);
		spinnerMaxMemoryMB.setModel(new SpinnerNumberModel(defaultMaxMemXmx, 128, SysUtils.getMaxMemoryAdmitted(), 20));
		plainDigits(spinnerMaxMemoryMB);
		basicBox.add(lblMaxWarninig);
		basicBox.add(spinnerMaxMemoryMB, "w 110!");
		
		lblLogLevel = new JLabel(I18n.t("launcher.log_level"));
		lblLogLevel.setForeground(new Color(220, 220, 220));
		
//		comboLogLevel = new JComboBox<String>(); // Windowbuilder workaround for tests
		comboLogLevel = new JComboBox<String>(IniFileManager.getLogLevelsList());
		comboLogLevel.setCursor(GuiUtils.CURSOR_HAND);
		
		spinnerMinMemoryMB = new JSpinner();
		spinnerMinMemoryMB.setOpaque(true);
		spinnerMinMemoryMB.setCursor(GuiUtils.CURSOR_HAND);
		spinnerMinMemoryMB.setModel(new SpinnerNumberModel(defaultMinMemXms, 32, SysUtils.getMaxMemoryAdmitted(), 20));
		plainDigits(spinnerMinMemoryMB);
		advancedBox.add(lblMinWarninig);
		advancedBox.add(spinnerMinMemoryMB, "w 110!");
		
		lblLogLevelInfo = new JLabel("");
		advancedBox.add(lblLogLevel, "gapleft 24");
		advancedBox.add(lblLogLevelInfo);
		advancedBox.add(comboLogLevel, "growx");
		
		labelGuiScale = new JLabel(I18n.t("launcher.graphics_scale"));
		labelGuiScale.setToolTipText(TOOLTIP_GRAPHICS_SCALE);
		labelGuiScale.setForeground(new Color(220, 220, 220));
		basicBox.add(labelGuiScale, "gapleft 24");
		
		labelGuiScaleInfo = new JLabel("");
		labelGuiScaleInfo.setIcon(new ImageIcon(IconsPathConfigurator.ICON_ABOUT));
		labelGuiScaleInfo.setToolTipText(TOOLTIP_GRAPHICS_SCALE);
		labelGuiScaleInfo.setVisible(true);
		basicBox.add(labelGuiScaleInfo);
		
		dynLblScaleGui = new JLabel("1");
		dynLblScaleGui.setForeground(new Color(220, 220, 220));
		
		sliderGuiScale = new JSlider();
		sliderGuiScale.setMinimum(0);
		sliderGuiScale.setMaximum(100);
		sliderGuiScale.setCursor(GuiUtils.CURSOR_HAND);
		sliderGuiScale.setOpaque(false);
		basicBox.add(sliderGuiScale, "split 2, growx");
		basicBox.add(dynLblScaleGui, "w 34!");
		
		lblStackSize = new JLabel(I18n.t("launcher.stack_size_mb"));
		lblStackSize.setForeground(new Color(220, 220, 220));
		advancedBox.add(lblStackSize);
		
		lblSTackSizeInfo = new JLabel("");
		advancedBox.add(lblSTackSizeInfo);
		
		spinnerXssMemory = new JSpinner();
		spinnerXssMemory.setModel(new SpinnerNumberModel(defaultStackSize, 1, 256, 1));
		spinnerXssMemory.setOpaque(true);
		spinnerXssMemory.setCursor(GuiUtils.CURSOR_HAND);
		advancedBox.add(spinnerXssMemory, "w 110!");
		
		lblLaunchJarIconWarn = new JLabel("");
		
		chckBoxLaunchAsJar = new JCheckBox(I18n.t("launcher.launch_as_jar"));
		chckBoxLaunchAsJar.setOpaque(false);
		chckBoxLaunchAsJar.setForeground(new Color(220, 220, 220));
		chckBoxLaunchAsJar.setToolTipText(TOOLTIP_LAUNCH_AS_JAR);
		chckBoxLaunchAsJar.setCursor(GuiUtils.CURSOR_HAND);
		chckBoxLaunchAsJar.setSelected(true);
		
		chckbxActiveShell = new JCheckBox(I18n.t("launcher.display_shell"));
		chckbxActiveShell.setOpaque(false);
		chckbxActiveShell.setForeground(new Color(220, 220, 220));
		chckbxActiveShell.setToolTipText(TOOLTIP_DISPLAY_SHELL);
		chckbxActiveShell.setCursor(GuiUtils.CURSOR_HAND);
		
		lblPreferredJvm = new JLabel(I18n.t("launcher.preferred_jvm"));
		lblPreferredJvm.setForeground(new Color(220, 220, 220));
		
		String[] jvmArr = new String[1];
		ArrayList<String> JVMS = SysUtils.findJvmVersionsInstalled(currentOS);
		if(ScreepTLauncher.iniFileManager.manualPathJvm != null && !ScreepTLauncher.iniFileManager.manualPathJvm.equals("")) {
			JVMS.add(ScreepTLauncher.iniFileManager.manualPathJvm);
		}
		
		lblJvmInfo = new JLabel("");
		lblJvmInfo.setCursor(GuiUtils.CURSOR_HAND);
		
		comboPrefJvm = new JComboBox<String>(JVMS.toArray(jvmArr));
//		comboPrefJvm = new JComboBox<String>(); // Window builder bug workaround for test
		comboPrefJvm.setCursor(GuiUtils.CURSOR_HAND);

		// the list shows readable names ("jdk Oracle 21 OpenJDK", with a progressive number when repeated), the value stays the path
		jvmHomes = new ArrayList<String>(JVMS);
		jvmLabels = os.commons.utils.JvmInfo.uniqueLabels(jvmHomes);
		// the name is cut in the middle to the width of the combo: first 15 characters, "...", then the end of the name
		comboPrefJvm.setRenderer(new JvmNameRenderer(value -> {
			int position = jvmHomes.indexOf(value);
			return position >= 0 ? jvmLabels.get(position) : String.valueOf(value);
		}));

		// information about the selected Java, shown under the list
		jvmInfoPane = new javax.swing.JEditorPane();
		jvmInfoPane.setContentType("text/html");
		jvmInfoPane.setEditable(false);
		jvmInfoPane.setOpaque(false);
		jvmInfoPane.addHyperlinkListener(new javax.swing.event.HyperlinkListener() {
			@Override
			public void hyperlinkUpdate(javax.swing.event.HyperlinkEvent e) {
				if (e.getEventType() == javax.swing.event.HyperlinkEvent.EventType.ACTIVATED && e.getURL() != null) {
					try {
						java.awt.Desktop.getDesktop().browse(e.getURL().toURI());
					} catch (Exception ex) {
						logger.warn("Cannot open " + e.getURL(), ex);
					}
				}
			}
		});
		// the text wraps inside the scroll pane, over the whole width of the window: a long path or name never widens it
		javax.swing.JScrollPane jvmInfoScroll = new javax.swing.JScrollPane(jvmInfoPane, javax.swing.JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, javax.swing.JScrollPane.HORIZONTAL_SCROLLBAR_NEVER) {
			private static final long serialVersionUID = 1L;

			@Override
			public Dimension getPreferredSize() {
				// width follows the window; fixed height so that the window never changes size when the Java changes (long text scrolls)
				return new Dimension(1, 120);
			}
		};
		jvmInfoScroll.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 6, 0, 6));
		jvmInfoScroll.setOpaque(false);
		jvmInfoScroll.getViewport().setOpaque(false);
		
		btnDownloadJava = new JButton(I18n.t("launcher.get_java") + JreDownloader.FEATURE_VERSION);
		btnDownloadJava.setToolTipText(I18n.t("launcher.downloads_the_latest_java") + JreDownloader.FEATURE_VERSION + I18n.t("launcher.eclipse_temurin_jre_checksum_verified_into"));
		btnDownloadJava.setCursor(GuiUtils.CURSOR_HAND);

		// one line above the text: label, info icon, list of the Javas and download button
		javax.swing.JPanel jvmHeader = new javax.swing.JPanel(new MigLayout("insets 0, gapx 8", "[][][grow,fill][]", "[]"));
		jvmHeader.setOpaque(false);
		jvmHeader.add(lblPreferredJvm);
		jvmHeader.add(lblJvmInfo);
		jvmHeader.add(comboPrefJvm, "growx, wmin 120");
		jvmHeader.add(btnDownloadJava);
		setupProfileControls();
		advancedBox.add(chckbxActiveShell, "newline, span, split 3");
		advancedBox.add(chckBoxLaunchAsJar, "gapleft 24");
		advancedBox.add(lblLaunchJarIconWarn);
		btnAdvanced = new JButton();
		btnAdvanced.setCursor(GuiUtils.CURSOR_HAND);
		btnAdvanced.addActionListener(e -> showAdvanced(!advancedBox.isVisible()));

		getContentPane().add(basicBox);
		getContentPane().add(jvmHeader);
		getContentPane().add(jvmInfoScroll);
		getContentPane().add(btnAdvanced, "growx 0, alignx left");
		getContentPane().add(advancedBox);
		
		separator = new JSeparator();
		getContentPane().add(separator);
		
		btnExitConfiguration = new JButton(I18n.t("common.discard"));
		btnExitConfiguration.setBackground(new Color(207, 77, 70));
		btnExitConfiguration.setIcon(new ImageIcon(IconsPathConfigurator.ICON_UNDO));
		btnExitConfiguration.setCursor(GuiUtils.CURSOR_HAND);
		// a row of their own: the columns of the form are too narrow for the longer translations
		JPanel actions = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill][grow,fill][grow,fill][grow,fill]"));
		actions.setOpaque(false);
		getContentPane().add(actions);
		actions.add(btnExitConfiguration);
		
		btnReloadInitialConfig = new JButton(I18n.t("launcher.reset_to_initial_values"));
		btnReloadInitialConfig.setForeground(Color.WHITE);
		btnReloadInitialConfig.setEnabled(true);
		btnReloadInitialConfig.setBackground(Color.DARK_GRAY);
		btnReloadInitialConfig.setIcon(new ImageIcon(IconsPathConfigurator.ICON_RELOAD_CONF));
		btnReloadInitialConfig.setCursor(GuiUtils.CURSOR_HAND);
		actions.add(btnReloadInitialConfig);
		
		btnLoadScreeptDefault = new JButton();
		btnLoadScreeptDefault.setForeground(Color.WHITE);
		btnLoadScreeptDefault.setText(I18n.t("launcher.use_defaults"));
		btnLoadScreeptDefault.setEnabled(true);
		btnLoadScreeptDefault.setBackground(Color.DARK_GRAY);
		btnLoadScreeptDefault.setIcon(new ImageIcon(IconsPathConfigurator.iconRootPath));
		btnLoadScreeptDefault.setCursor(GuiUtils.CURSOR_HAND);
		actions.add(btnLoadScreeptDefault);

		btnSaveConfig = new JButton(I18n.t("launcher.save_launch_options"));
		btnSaveConfig.setBackground(new Color(85, 166, 66));
		btnSaveConfig.setIcon(new ImageIcon(IconsPathConfigurator.ICON_SAVE_CONF));
		btnSaveConfig.setCursor(GuiUtils.CURSOR_HAND);
		actions.add(btnSaveConfig);
		
		// add custom behaviour to frame
		
		setGraphics();
		
		addHandlers();
		
		backupInitialValues();
		
		this.setResizable(false); // fixed: the window is sized to its content, no maximize
		showAdvanced(false);
		this.setLocationRelativeTo(parentStarterPanel);
		
		logger.info(this.getClass().getName() + " Started");
		
		JVM_WARN = JvmHelper.warningJVM;
		updateJvmIcon(JVM_WARN);
		
		refreshCheckBoxLaunchAsJar();
	}
	
	/** Label, information icon and value, twice on each row */
	private static JPanel formBox() {
		JPanel box = new JPanel(new MigLayout("insets 0, fillx, wrap 6, gapx 8, gapy 8", "[][20!][][][20!][grow,fill]"));
		box.setOpaque(false);
		return box;
	}

	/** 1536, not 1.536: with the separator of thousands it reads like one and a half */
	private static void plainDigits(JSpinner spinner) {
		spinner.setEditor(new JSpinner.NumberEditor(spinner, "0"));
	}

	private void showAdvanced(boolean visible) {
		advancedBox.setVisible(visible);
		btnAdvanced.setText(I18n.t(visible ? "launcher.hide_advanced" : "launcher.show_advanced"));
		pack();
		setSize(Math.max(getWidth(), DEF_FIXED_WIDTH), getHeight());
	}

	private void addHandlers() {
		
		// default close operation(same as reset) 
		thisPanel.addWindowListener(new java.awt.event.WindowAdapter() {
		    @Override
		    public void windowClosing(java.awt.event.WindowEvent windowEvent) {
		            
	        	logger.debug("Closing Frame: CustomizeParametersPanel");	        	
				active = false;
				ScreepTLauncher.iniFileManager.initFromINIFile();
	        	dispose();
		    }
		});
		
		// LOAD SCREEPT'S DEFAULTS INTO GUI LAUNCHER BOXES
		btnLoadScreeptDefault.addActionListener(new ActionListener() {
			
			@Override
			public void actionPerformed(ActionEvent e) {
				SwingUtilities.invokeLater(new Runnable() {
					@Override
					public void run() {
						spinnerMaxMemoryMB.setValue(GeneralConfig.DEFAULT_JVM_XMX);
						spinnerMinMemoryMB.setValue(GeneralConfig.DEFAULT_JVM_XMS);
						spinnerXssMemory.setValue(GeneralConfig.DEFAULT_JVM_XSS);
						comboGc.setSelectedIndex(gcIndex(IniFileManager.DEFAULT_JVM_GC));
						refreshGcInfo();
						detectProfile();
						sliderGuiScale.setValue(getPercFromScale(GeneralConfig.DEFAULT_JVM_GUI));
						comboLogLevel.setSelectedItem(GeneralConfig.DEFAULT_LOG_LEVEL);
						chckBoxLaunchAsJar.setSelected(GeneralConfig.DEFAULT_JVM_JAR_MODE);
						chckbxActiveShell.setSelected(GeneralConfig.DEFAULT_JVM_SHELL_ON);
						
						String javaPath = new JvmHelper(IniFileManager.MAX_JRE_VERSION, IniFileManager.MIN_JRE_VERSION).retrieveCorrectJVMS(false);
						selectComboJVM(javaPath);
						thisPanel.revalidate();
						thisPanel.repaint();
					}
				});
			}
		});
		
		chckBoxLaunchAsJar.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				refreshCheckBoxLaunchAsJar();
			}
		});
		
		sliderGuiScale.addChangeListener(new ChangeListener() {
			@Override
			public void stateChanged(ChangeEvent e) {
				int perc = sliderGuiScale.getValue();
				String retrieved = getScaleFromPerc(perc);
				dynLblScaleGui.setText(String.valueOf(retrieved));
			}
		});
		
		btnExitConfiguration.addActionListener(new ActionListener() {
			
			@Override
			public void actionPerformed(ActionEvent e) {
				active = false;
				thisPanel.dispose();
			}
		});
		
		chckBoxLaunchAsJar.addActionListener(new ActionListener() {
			
			@Override
			public void actionPerformed(ActionEvent e) {
				GeneralConfig.linkedMappings.setProperty("FLAG_LAUNCH_JAR_COMMAND", ((chckBoxLaunchAsJar.isSelected())? "true" : "false"));
				GeneralConfig.reloadProperties();
				refreshCheckBoxLaunchAsJar();
			}
		});
		
		btnReloadInitialConfig.addActionListener(new ActionListener() {
			
			@Override
			public void actionPerformed(ActionEvent e) {
				spinnerMaxMemoryMB.setValue(backupMaxMemoryXmx);
				spinnerMinMemoryMB.setValue(backupMinMemoryXms);		
				spinnerXssMemory.setValue(backupStackSize);
				comboGc.setSelectedIndex(gcIndex(backupGc));
				detectProfile();
				comboLogLevel.setSelectedItem(backupLogLevel);
				chckbxActiveShell.setSelected(backupViewShell);
				chckBoxLaunchAsJar.setSelected(backupLaunchAsJar);
				sliderGuiScale.setValue(getPercFromScale(backupScaleGuiPerc));
				selectComboJVM(backupPreferredJvm);
			}
		});
		
		btnSaveConfig.addActionListener(new ActionListener() {
			
			@Override
			public void actionPerformed(ActionEvent e) {
				
				// pre-calculate values
				String maxMemory = String.valueOf((Integer)spinnerMaxMemoryMB.getValue());
				String minMemory = String.valueOf((Integer)spinnerMinMemoryMB.getValue());
				String stackSize = String.valueOf((Integer)spinnerXssMemory.getValue());
				String logLevel = (String)comboLogLevel.getSelectedItem();
				String args = "-Xmx"+maxMemory+"m -Xms"+minMemory+"m";
				String stackString = " -Xss"+stackSize+"m";
				String gcFlag = GC_FLAGS[comboGc.getSelectedIndex()];
				boolean viewShell = chckbxActiveShell.isSelected();
				String stringGuiPerc = getScaleFromPerc((Integer)sliderGuiScale.getValue());
				String stringLaunchAsJar = (chckBoxLaunchAsJar.isSelected())? "true" : "false";
				String preferredJvm = (String)comboPrefJvm.getSelectedItem();
				
				IniFileManager iniFileManager = ScreepTLauncher.iniFileManager;
				// update launcher vars and write to config INI file
				iniFileManager.JVM_MEMORY_OPTIONS = args;
				iniFileManager.JVM_STACK_SIZE = stackString;
				iniFileManager.viewShellAfterStart = viewShell;
				iniFileManager.GUI_SCALE_ARG_VALUE = stringGuiPerc;
				
				// WRITE VALUES ON INI FILE
				iniFileManager.writeValueToIniConfiguration(IniFileManager.INI_JVM_OPT, "memoryArgs", args);
				iniFileManager.writeValueToIniConfiguration(IniFileManager.INI_JVM_OPT, "stackSizeArgs", stackSize);
				iniFileManager.writeValueToIniConfiguration(IniFileManager.INI_JVM_OPT, "gcArgs", gcFlag);
				iniFileManager.JVM_GC_OPTIONS = gcFlag;
				iniFileManager.writeValueToIniConfiguration(IniFileManager.INI_JVM_OPT, "preferredJvm", checkJvmString(preferredJvm));
				iniFileManager.writeValueToIniConfiguration(IniFileManager.INI_APP_OPT, "logLevelSetting", logLevel);
				iniFileManager.writeValueToIniConfiguration(IniFileManager.INI_APP_OPT, "viewCmdConsole", String.valueOf(viewShell));
				iniFileManager.writeValueToIniConfiguration(IniFileManager.INI_APP_OPT, "scaleGuiPerc", stringGuiPerc);
				
				if (!GeneralConfig.resourcesFilePathsMappings.getProperty("FLAG_LAUNCH_JAR_COMMAND").trim().equals(stringLaunchAsJar)) {
					// UPDATE PROPERTIES FILE TOO
					GeneralConfig.resourcesFilePathsMappings.saveCommentedProperty("FLAG_LAUNCH_JAR_COMMAND", stringLaunchAsJar);
					GeneralConfig.reloadProperties();
				}
				iniFileManager.initFromINIFile();
				
				// regenerate command list with new args
				parentStarterPanel.LAUNCHER.analyzeBeforeLauncher();
				new JOptionHelper(thisPanel).info(I18n.t("launcher.settings_saved"), I18n.t("launcher.settings_saved_2"));
				active = false;
				dispose();
				
			}
		});
		
		// add listeners to spinners to prevent max<min and min>max //
		
		spinnerMaxMemoryMB.addChangeListener(new ChangeListener() {
			
			@Override
			public void stateChanged(ChangeEvent e) {
				int max = (int)spinnerMaxMemoryMB.getValue();
				int min = (int)spinnerMinMemoryMB.getValue();

				if(max < min) {
					spinnerMinMemoryMB.setValue(max);
				}
			}
		});
		
		spinnerMinMemoryMB.addChangeListener(new ChangeListener() {
			
			@Override
			public void stateChanged(ChangeEvent e) {
				int max = (int)spinnerMaxMemoryMB.getValue();
				int min = (int)spinnerMinMemoryMB.getValue();
				
				if(max < min) {
					spinnerMaxMemoryMB.setValue(min);
				}
			}
		});
		
		btnDownloadJava.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				downloadJava();
			}
		});

		// Update icon warn or info
		comboPrefJvm.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				updateJvmIcon();
			}
		});
		
	}
	
	/** The start options as chosen now in this window, saved or not */
	private String chosenParameters() {
		String gc = comboGc == null ? "" : GC_FLAGS[comboGc.getSelectedIndex()];
		return "-Xmx" + spinnerMaxMemoryMB.getValue() + "m -Xms" + spinnerMinMemoryMB.getValue() + "m -Xss" + spinnerXssMemory.getValue() + "m"
				+ (gc.isEmpty() ? "" : " " + gc) + I18n.t("launcher.ui_scale") + getScaleFromPerc(sliderGuiScale.getValue()) + ")";
	}

	/** Information box about the selected Java: path, version, vendor, parameters the launcher will use, documentation */
	private void refreshJvmInfo() {
		Object selected = comboPrefJvm.getSelectedItem();
		if (selected == null || jvmInfoPane == null) {
			return;
		}
		String home = (String) selected;
		os.commons.utils.JvmInfo info = os.commons.utils.JvmInfo.of(home);
		int position = jvmHomes.indexOf(home);
		String label = position >= 0 ? jvmLabels.get(position) : info.displayName();
		boolean supported = ScreepTLauncher.jvmHelper != null
				&& ScreepTLauncher.jvmHelper.checkSingleJavaVersionOK(JvmHelper.versionOfHome(home), IniFileManager.MAX_JRE_VERSION_FULL_COMPATIBILITY, IniFileManager.MIN_JRE_VERSION);
		Color fg = javax.swing.UIManager.getColor("Label.foreground");
		Color muted = javax.swing.UIManager.getColor("Label.disabledForeground");
		String fgHex = String.format("#%06x", (fg == null ? new Color(220, 220, 220) : fg).getRGB() & 0xFFFFFF);
		String mutedHex = String.format("#%06x", (muted == null ? Color.GRAY : muted).getRGB() & 0xFFFFFF);
		StringBuilder html = new StringBuilder("<html><body style='font-family:SansSerif; font-size:11px; color:").append(fgHex).append(";'>");
		html.append("<b>").append(escape(label)).append("</b> &nbsp;<span style='color:").append(supported ? "#3d9b5c" : "#d68c26").append(";'>")
				.append(supported ? I18n.t("launcher.compatible_with_screept") : I18n.t("launcher.outside_the_range_supported_by_screept")).append("</span><br>");
		html.append("<span style='color:").append(mutedHex).append(I18n.t("launcher.path")).append(escape(home)).append("<br>");
		html.append("<span style='color:").append(mutedHex).append(I18n.t("launcher.version_2")).append(escape(info.version))
				.append(" &nbsp; <span style='color:").append(mutedHex).append(I18n.t("launcher.vendor")).append(escape(info.vendor))
				.append(" &nbsp; <span style='color:").append(mutedHex).append(I18n.t("launcher.type")).append(info.jdk ? I18n.t("launcher.jdk_with_compiler") : I18n.t("launcher.jre_run_only"))
				.append(info.architecture.isEmpty() ? "" : " &nbsp; " + escape(info.architecture)).append("<br>");
		html.append("<span style='color:").append(mutedHex).append(I18n.t("launcher.launch_parameters")).append(escape(chosenParameters())).append("<br>");
		if (!info.hasJavaExecutable) {
			html.append(I18n.t("launcher.no_java_executable_found_in_this"));
		}
		html.append("<span style='color:").append(mutedHex).append(I18n.t("launcher.documentation_a_href")).append(info.documentationUrl()).append("'>Java ")
				.append(info.major > 0 ? info.major : "").append(I18n.t("launcher.docs"));
		if (info.vendorUrl() != null) {
			html.append(" &nbsp;|&nbsp; <a href='").append(info.vendorUrl()).append("'>").append(escape(info.vendor)).append("</a>");
		}
		html.append("</body></html>");
		jvmInfoPane.setText(html.toString());
		jvmInfoPane.setCaretPosition(0);
	}

	private static String escape(String text) {
		return text == null ? "" : text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	private void updateJvmIcon() {
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				refreshJvmInfo();
				String selectedVersion = (String)comboPrefJvm.getSelectedItem();
				File selectedVersionFile = new File(selectedVersion);
				JVM_WARN = !ScreepTLauncher.jvmHelper.checkSingleJavaVersionOK(JvmHelper.versionOfHome(selectedVersion), IniFileManager.MAX_JRE_VERSION_FULL_COMPATIBILITY, IniFileManager.MIN_JRE_VERSION);
				
				if (JVM_WARN) {
					lblJvmInfo.setIcon(new ImageIcon(IconsPathConfigurator.ICON_GEN_WARNING));
					lblJvmInfo.setToolTipText(TOOLTIP_WARN_JVM);

				} else {
					lblJvmInfo.setIcon(new ImageIcon(IconsPathConfigurator.ICON_ABOUT));
					lblJvmInfo.setToolTipText(TOOLTIP_INFO_JVM);
				}
			}
		});
	}
	
	private void refreshCheckBoxLaunchAsJar() {
		if (chckBoxLaunchAsJar.isSelected()) {
			lblLaunchJarIconWarn.setToolTipText(TOOLTIP_LAUNCH_AS_JAR_WARN);
			lblLaunchJarIconWarn.setIcon(new ImageIcon(IconsPathConfigurator.ICON_GEN_WARNING));
			chckBoxLaunchAsJar.setText(TITLE_LAUNCH_AS_JAR);
			chckBoxLaunchAsJar.setToolTipText(TOOLTIP_LAUNCH_AS_JAR);
		} else {
			lblLaunchJarIconWarn.setToolTipText("");
			lblLaunchJarIconWarn.setIcon(new ImageIcon());
			chckBoxLaunchAsJar.setText(TITLE_LAUNCH_AS_JAR);
			chckBoxLaunchAsJar.setToolTipText(TOOLTIP_LAUNCH_AS_CLASS);
		}
	}
	
	private void updateJvmIcon(Boolean JVM_WARN) {
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				if (JVM_WARN) {
					lblJvmInfo.setIcon(new ImageIcon(IconsPathConfigurator.ICON_GEN_WARNING));
					lblJvmInfo.setToolTipText(TOOLTIP_WARN_JVM);

				} else {
					lblJvmInfo.setIcon(new ImageIcon(IconsPathConfigurator.ICON_ABOUT));
					lblJvmInfo.setToolTipText(TOOLTIP_INFO_JVM);
				}
			}
		});
	}
	
	/** Profile and collector controls, under the Java box: a profile fills the values, a change of any value makes it "Custom" */
	private void setupProfileControls() {
		lblProfile = new JLabel(I18n.t("launcher.profile_label"));
		lblProfile.setForeground(new Color(220, 220, 220));
		comboProfile = new JComboBox<String>();
		for (JvmProfiles.Profile profile : JvmProfiles.ALL) {
			comboProfile.addItem(I18n.t(profile.nameId));
		}
		comboProfile.addItem(I18n.t("launcher.profile_custom"));
		comboProfile.setCursor(GuiUtils.CURSOR_HAND);

		lblGc = new JLabel(I18n.t("launcher.gc_label"));
		lblGc.setForeground(new Color(220, 220, 220));
		comboGc = new JComboBox<String>();
		for (String nameId : GC_NAME_IDS) {
			comboGc.addItem(I18n.t(nameId));
		}
		comboGc.setCursor(GuiUtils.CURSOR_HAND);

		gcInfoPane = new javax.swing.JEditorPane();
		gcInfoPane.setContentType("text/html");
		gcInfoPane.setEditable(false);
		gcInfoPane.setOpaque(false);

		basicBox.add(lblProfile);
		basicBox.add(comboProfile, "skip, span, growx");
		advancedBox.add(lblGc, "gapleft 24");
		advancedBox.add(comboGc, "skip, growx");
		advancedBox.add(gcInfoPane, "newline, span, growx, h 34!");

		comboProfile.addActionListener(e -> {
			int index = comboProfile.getSelectedIndex();
			if (!applyingProfile && index >= 0 && index < JvmProfiles.ALL.length) {
				applyProfile(JvmProfiles.ALL[index]);
			}
		});
		comboGc.addActionListener(e -> {
			refreshGcInfo();
			markCustom();
		});
		spinnerMinMemoryMB.addChangeListener(e -> markCustom());
		spinnerXssMemory.addChangeListener(e -> markCustom());
		// the line of the start parameters follows the choices
		for (JSpinner spinner : new JSpinner[] { spinnerMaxMemoryMB, spinnerMinMemoryMB, spinnerXssMemory }) {
			spinner.addChangeListener(e -> refreshJvmInfo());
		}
		comboGc.addActionListener(e -> refreshJvmInfo());
		sliderGuiScale.addChangeListener(e -> refreshJvmInfo());
	}

	/** Fills stack, initial heap and collector with a profile: the maximum heap is never touched */
	private void applyProfile(JvmProfiles.Profile profile) {
		boolean before = applyingProfile;
		applyingProfile = true;
		try {
			spinnerMinMemoryMB.setValue((int) profile.initialMb);
			spinnerXssMemory.setValue(profile.stackMb);
			comboGc.setSelectedIndex(gcIndex(profile.gc));
		} finally {
			applyingProfile = before;
		}
		refreshGcInfo();
	}

	/** A value changed by hand: the combination is no longer a profile */
	private void markCustom() {
		if (!applyingProfile) {
			setProfileIndex(JvmProfiles.ALL.length);
		}
	}

	/** Selects the profile whose values match the current ones, or "Custom" */
	private void detectProfile() {
		JvmProfiles.Profile found = JvmProfiles.match((Integer) spinnerMinMemoryMB.getValue(), (Integer) spinnerXssMemory.getValue(), GC_FLAGS[comboGc.getSelectedIndex()]);
		setProfileIndex(found == null ? JvmProfiles.ALL.length : java.util.Arrays.asList(JvmProfiles.ALL).indexOf(found));
	}

	private void setProfileIndex(int index) {
		boolean before = applyingProfile;
		applyingProfile = true;
		try {
			comboProfile.setSelectedIndex(index);
		} finally {
			applyingProfile = before;
		}
	}

	private int gcIndex(String flag) {
		String value = flag == null ? JvmProfiles.GC_JVM_DEFAULT : flag.trim();
		for (int i = 0; i < GC_FLAGS.length; i++) {
			if (GC_FLAGS[i].equals(value)) {
				return i;
			}
		}
		return 0;
	}

	private void refreshGcInfo() {
		String description = I18n.t(GC_DESC_IDS[comboGc.getSelectedIndex()]);
		gcInfoPane.setText("<html><body style='color:#dcdcdc;font-family:sans-serif;font-size:9px'>" + description + "</body></html>");
	}

	private void backupInitialValues() {
		IniFileManager iniFileManager = ScreepTLauncher.iniFileManager;
		backupLogLevel = ScreepTLauncher.iniFileManager.iniConfigFile.get(IniFileManager.INI_APP_OPT, "logLevelSetting");
		try {
			String memArgsBackup = iniFileManager.JVM_MEMORY_OPTIONS;
			String[] splittedStringArgs = memArgsBackup.split(" ");
			for(String currentParam : splittedStringArgs) {
				if(currentParam.indexOf("-Xmx") >= 0) {
					backupMaxMemoryXmx = Integer.valueOf(currentParam.replaceAll("\\D+",""));
				
				}else if(currentParam.indexOf("-Xms") >= 0) {
					backupMinMemoryXms = Integer.valueOf(currentParam.replaceAll("\\D+",""));
				}
			}
			backupStackSize = Integer.valueOf(iniFileManager.iniConfigFile.get(IniFileManager.INI_JVM_OPT, "stackSizeArgs"));
		} catch (NumberFormatException e) {
			logger.error("Error parsing memory args from string", e);
			backupMaxMemoryXmx = defaultMaxMemXmx;
			backupMinMemoryXms = defaultMinMemXms;
			backupStackSize = defaultStackSize;
		}
		backupViewShell = Boolean.parseBoolean(iniFileManager.iniConfigFile.get(IniFileManager.INI_APP_OPT, "viewCmdConsole"));
		
		try {
			backupScaleGuiPerc = Float.parseFloat(iniFileManager.iniConfigFile.get(IniFileManager.INI_APP_OPT, "scaleGuiPerc"));
		} catch (NumberFormatException e) {
			logger.warn(e);
			backupScaleGuiPerc = defaultScaleGuiPerc;
		}
		backupLaunchAsJar = Boolean.valueOf(GeneralConfig.linkedMappings.getProperty("FLAG_LAUNCH_JAR_COMMAND"))? true : false;
		backupPreferredJvm  = StringWorker.trimToEmpty(iniFileManager.iniConfigFile.get(IniFileManager.INI_JVM_OPT, "preferredJvm"));
		backupPreferredJvm = checkJvmString(backupPreferredJvm);
		backupGc = iniFileManager.JVM_GC_OPTIONS;
		
		// apply to gui elements
		chckbxActiveShell.setSelected(backupViewShell);
		chckBoxLaunchAsJar.setSelected(backupLaunchAsJar);
		spinnerXssMemory.setValue(backupStackSize);
		spinnerMaxMemoryMB.setValue(backupMaxMemoryXmx);
		spinnerMinMemoryMB.setValue(backupMinMemoryXms);
		comboLogLevel.setSelectedItem(backupLogLevel);
		sliderGuiScale.setValue(getPercFromScale(backupScaleGuiPerc));
		selectComboJVM(backupPreferredJvm);
		comboGc.setSelectedIndex(gcIndex(backupGc));
		refreshGcInfo();
		detectProfile();
	}
	
	private String checkJvmString(String jvmStr) {
		String result = ("".equals(jvmStr) 
				|| JvmHelper.findSameHome(SysUtils.findJvmVersionsInstalled(new OSinfo()), jvmStr) == null 
				|| !ScreepTLauncher.jvmHelper.checkSingleJavaVersionOK(JvmHelper.versionOfHome(jvmStr)))?
						
				ScreepTLauncher.jvmHelper.retrieveCorrectJVMS(false) : jvmStr;
		return result;
	}
	
	private String getScaleFromPerc(int perc) {
		float base = 1.0f;
		float result = base + (float)perc/100;
		
		return TWO_DECIMAL_FORMATTER.format(result).replace(",", ".");
	}
	
	private int getPercFromScale(float scale) {
		int base = 1;
		int result = Math.round((scale - base)*100);
		return result;
	}
	
	/** Downloads Java into the "jre" folder of the application in background, then selects it in the combo box */
	private void downloadJava() {
		btnDownloadJava.setEnabled(false);

		final javax.swing.JDialog dialog = new javax.swing.JDialog(this, "Java " + JreDownloader.FEATURE_VERSION, false);
		final JLabel message = new JLabel(I18n.t("launcher.looking_for_the_latest_java") + JreDownloader.FEATURE_VERSION);
		final javax.swing.JProgressBar bar = new javax.swing.JProgressBar(0, 100);
		bar.setIndeterminate(true);
		javax.swing.JPanel content = new javax.swing.JPanel(new java.awt.BorderLayout(0, 10));
		content.setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 16, 16, 16));
		content.add(message, java.awt.BorderLayout.NORTH);
		content.add(bar, java.awt.BorderLayout.CENTER);
		dialog.setContentPane(content);
		dialog.setSize(460, 130);
		dialog.setLocationRelativeTo(this);
		dialog.setVisible(true);

		new javax.swing.SwingWorker<File, Void>() {
			@Override
			protected File doInBackground() throws Exception {
				return JreDownloader.download(new File(os.commons.utils.JvmLocator.LOCAL_JRE_DIR), new JreDownloader.Progress() {
					@Override
					public void update(final String text, final int percent) {
						SwingUtilities.invokeLater(new Runnable() {
							public void run() {
								message.setText(text);
								bar.setIndeterminate(percent < 0);
								bar.setValue(Math.max(percent, 0));
							}
						});
					}
				});
			}

			@Override
			protected void done() {
				dialog.dispose();
				btnDownloadJava.setEnabled(true);
				try {
					String home = get().getAbsolutePath();
					boolean present = false;
					for (int i = 0; i < comboPrefJvm.getItemCount(); i++) {
						present = present || home.equals(comboPrefJvm.getItemAt(i));
					}
					if (!present) {
						comboPrefJvm.insertItemAt(home, 0);
					}
					comboPrefJvm.setSelectedItem(home);
					updateJvmIcon();
					javax.swing.JOptionPane.showMessageDialog(thisPanel, "Java " + JreDownloader.FEATURE_VERSION + I18n.t("launcher.is_ready_in") + home
							+ I18n.t("launcher.it_is_selected_save_the_options"), "Java " + JreDownloader.FEATURE_VERSION, javax.swing.JOptionPane.INFORMATION_MESSAGE);
				} catch (Exception e) {
					logger.error("Cannot download Java", e);
					Throwable cause = e.getCause() != null ? e.getCause() : e;
					javax.swing.JOptionPane.showMessageDialog(thisPanel, "Java " + JreDownloader.FEATURE_VERSION + I18n.t("launcher.could_not_be_downloaded") + cause.getMessage(),
							"Java " + JreDownloader.FEATURE_VERSION, javax.swing.JOptionPane.ERROR_MESSAGE);
				}
			}
		}.execute();
	}

	private void selectComboJVM(String target) {
		if(target == null) {return;}
		
		for (int i = 0; i < comboPrefJvm.getItemCount(); i++) {
			String currentComboValue = (String)comboPrefJvm.getItemAt(i);
			if (currentComboValue != null && (currentComboValue.contains(target) || target.contains(currentComboValue))) {
				comboPrefJvm.setSelectedIndex(i);
				comboPrefJvm.revalidate();
				updateJvmIcon();
				return;
			} 
		}
	}
	
	private void setGraphics() {
		
		GuiUtils.setFrameIcon(ImagesPathConfigurator.MAIN_APP_ICON, thisPanel);
		
		lblMaxWarninig.setIcon(new ImageIcon(IconsPathConfigurator.ICON_ABOUT));
		lblMaxWarninig.setVisible(true);
		lblMaxWarninig.setToolTipText(TOOLTIP_MAX_RAM_SIZE);
		lblMinWarninig.setIcon(new ImageIcon(IconsPathConfigurator.ICON_ABOUT));
		lblMinWarninig.setVisible(true);
		lblMinWarninig.setToolTipText(TOOLTIP_MIN_RAM_SIZE);
		
		lblLogLevelInfo.setIcon(new ImageIcon(IconsPathConfigurator.ICON_ABOUT));
		lblLogLevelInfo.setToolTipText(TOOLTIP_LEVEL_LOG);
		lblLogLevelInfo.setVisible(true);
		lblSTackSizeInfo.setIcon(new ImageIcon(IconsPathConfigurator.ICON_ABOUT));
		lblSTackSizeInfo.setToolTipText(TOOLTIP_STACK_SIZE);
		lblSTackSizeInfo.setVisible(true);
	}
	private boolean themed = false;

	@Override
	public void setVisible(boolean visible) {
		if (visible && !themed) {
			themed = true;
			LauncherTheme.polish(this);
			LauncherTheme.primary(btnSaveConfig);
			LauncherTheme.danger(btnExitConfiguration);
		}
		super.setVisible(visible);
	}
}
