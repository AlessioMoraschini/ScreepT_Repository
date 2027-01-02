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

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;

import java.awt.BorderLayout;
import java.awt.Color;
import net.miginfocom.swing.MigLayout;
import os.commons.utils.SysUtils;
import resources.GeneralConfig;
import resources.IconsPathConfigurator;
import resources.ImagesPathConfigurator;
import various.common.light.gui.GUIStyleSettings;
import various.common.light.gui.GuiUtils;
import various.common.light.network.proxy.ProxySettingsGUI;

import javax.swing.JLabel;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JToggleButton;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import javax.swing.JOptionPane;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.awt.Cursor;
import java.awt.Dialog.ModalityType;
import screept.launcher.utils.DesktopIntegration;
import screept.launcher.utils.WindowsShortcuts;
import various.common.light.gui.dialogs.msg.JOptionHelper;
import screept.launcher.gui.utils.LauncherTheme;
import screept.launcher.utils.IniFileManager;
import screept.launcher.gui.utils.LauncherBackdropPanel;

public class LauncherMainPanel extends JFrame{
	private static final long serialVersionUID = 5822120722073962394L;

	// KeyGenPanel logger
	static Logger logger = Logger.getLogger(LauncherMainPanel.class); 
	
	public static final int TOOLTIP_DELAY = 200;
			
	public static final String WindowsLookAndFeel = "com.sun.java.swing.plaf.windows.WindowsLookAndFeel";
	public static final String NimbusLookAndFeel = "com.sun.java.swing.plaf.nimbus.NimbusLookAndFeel";

	public ScreepTLauncher LAUNCHER;
	public LauncherMainPanel LAUNCHER_GUI;
	public CustomizeParametersPanel customizerPanel;
	public DependenciesManagerPanel missingDependenciesPanel;
	
	// GUI VARIABLES
	private JPanel mainPanel;
	private JButton btnStartScreept;
	private JButton btnCustomizeParameters;
	private JButton btnDependencyManager;
	private JLabel lblScreeptLauncher;
	private JLabel label;
	private JLabel lblAmDesign;
	
	private final int W = 800;
	private final int H = 634;

	/** Heights of the header and of the controls area: the pixel art icon is centered in the space between */
	private static final int HEADER_HEIGHT = 74;
	private static final int CONTROLS_HEIGHT = 220;
	private JButton btnNetworkConfig;
	private JCheckBox chkHideLauncher;
	/** "Hide launcher at start" as it was when the launcher opened */
	private boolean initialHide;
	
	public LauncherMainPanel(String frameTitle, ScreepTLauncher launcher) {
		
		logger.info(this.getClass().getName() + " Starting...");
		
		LAUNCHER_GUI = this;
		
		setGraphics();
		
		this.LAUNCHER = launcher;
		this.setTitle(frameTitle);

		GuiUtils.centerFrame(this, W, H);
		this.setResizable(false);
		this.setAlwaysOnTop(!ScreepTLauncher.settingsOnly);
		
		// animated pixel art background (teal code rain drawing the ScreepT icon, like the home page)
		mainPanel = new LauncherBackdropPanel(HEADER_HEIGHT, CONTROLS_HEIGHT);
		getContentPane().add(mainPanel, BorderLayout.CENTER);
		mainPanel.setLayout(new MigLayout("insets 0, fill", "[grow]", "[" + HEADER_HEIGHT + "!][grow,fill][" + CONTROLS_HEIGHT + "!]"));

		// header over the animation
		JPanel header = new JPanel(new MigLayout("insets 16 24 0 24, fillx", "[grow][]", "[]2[]"));
		header.setOpaque(false);

		lblScreeptLauncher = new JLabel("ScreepT Launcher");
		lblScreeptLauncher.setFont(lblScreeptLauncher.getFont().deriveFont(Font.BOLD, 24f));
		lblScreeptLauncher.setForeground(new Color(0xE8FFFC));
		header.add(lblScreeptLauncher, "cell 0 0");

		JLabel lblWelcomeToScreept = new JLabel(ScreepTLauncher.settingsOnly ? I18n.t("launcher.launcher_settings_they_apply_from_the") : I18n.t("launcher.choose_your_preferences_or_just_start"));
		lblWelcomeToScreept.setForeground(new Color(0x7FBFB8));
		header.add(lblWelcomeToScreept, "cell 0 1");

		label = new JLabel("Launcher V1.0");
		label.setForeground(new Color(0x7FBFB8));
		label.setFont(label.getFont().deriveFont(11f));
		header.add(label, "cell 1 0,alignx right,aligny top");
		// not when opened from ScreepT: the running application owns the setting and would write it back
		if (!ScreepTLauncher.settingsOnly) {
			header.add(languageCombo(), "cell 1 1,alignx right,h 22!,wmin 122");
		}
		mainPanel.add(header, "cell 0 0,growx");

		// the animation shows through here
		JPanel stage = new JPanel();
		stage.setOpaque(false);
		mainPanel.add(stage, "cell 0 1,grow");

		// controls: always visible at the bottom, Start is big
		JPanel controls = new LauncherBackdropPanel.Glass(new MigLayout("insets 16 26 10 26, fillx", "[grow,fill,sg]8[grow,fill,sg]8[grow,fill,sg]", "[]8[]12[]6[]"));

		btnCustomizeParameters = new JButton(I18n.t("launcher.customize_launch_parameters"));
		btnCustomizeParameters.setToolTipText(I18n.t("launcher.memory_java_version_log_level_and"));
		btnCustomizeParameters.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		controls.add(btnCustomizeParameters, "cell 0 0,grow,wmin 0,h 36!");

		btnDependencyManager = new JButton(I18n.t("launcher.open_dependency_manager"));
		btnDependencyManager.setToolTipText(I18n.t("launcher.check_and_install_what_screept_needs"));
		btnDependencyManager.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		controls.add(btnDependencyManager, "cell 1 0,grow,wmin 0,h 36!");

		btnNetworkConfig = new JButton(I18n.t("launcher.network_and_proxy"));
		btnNetworkConfig.setToolTipText(I18n.t("launcher.network_and_proxy_settings"));
		btnNetworkConfig.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		controls.add(btnNetworkConfig, "cell 2 0,grow,wmin 0,h 36!");

		// room for the longest text (German) in a third of the window
		for (JButton button : new JButton[] { btnCustomizeParameters, btnDependencyManager, btnNetworkConfig }) {
			button.setMargin(new java.awt.Insets(2, 4, 2, 4));
		}

		btnStartScreept = new JButton(ScreepTLauncher.settingsOnly ? I18n.t("common.close") : I18n.t("launcher.start_screept"));
		btnStartScreept.setToolTipText(ScreepTLauncher.settingsOnly ? I18n.t("launcher.close_the_launcher_settings_nothing_is") : I18n.t("launcher.start_screept_with_the_current_options"));
		btnStartScreept.setFont(btnStartScreept.getFont().deriveFont(Font.BOLD, 24f));
		btnStartScreept.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		if (DesktopIntegration.isSupported()) {
			controls.add(desktopButtons(), "cell 0 1 3 1,growx,h 36!");
		}
		controls.add(btnStartScreept, "cell 0 2 3 1,grow,h 66!");

		lblAmDesign = new JLabel("A.M. Design & Development");
		lblAmDesign.setForeground(new Color(0x6C8F8B));
		lblAmDesign.setFont(lblAmDesign.getFont().deriveFont(11f));
		initialHide = ScreepTLauncher.iniFileManager.hideNStartDirect;
		chkHideLauncher = new JCheckBox(I18n.t("common.hide_launcher_at_start"));
		chkHideLauncher.setOpaque(false);
		chkHideLauncher.setForeground(new Color(0xBFE8E3));
		chkHideLauncher.setSelected(initialHide);
		chkHideLauncher.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		chkHideLauncher.setToolTipText(I18n.t("launcher.screept_starts_directly_without_showing_this"));
		// in the settings-only window nothing is started, so the choice is saved right away
		chkHideLauncher.addActionListener(e -> {
			if (ScreepTLauncher.settingsOnly) {
				writeHideFlag(chkHideLauncher.isSelected());
			}
		});
		controls.add(chkHideLauncher, "cell 0 3 2 1,growx 0,alignx left,aligny bottom");
		controls.add(lblAmDesign, "cell 2 3,growx 0,alignx right,aligny bottom");
		mainPanel.add(controls, "cell 0 2,growx");

		addHandlers();
		
		logger.info(this.getClass().getName() + " Started");
	}
	
	/** Language of the launcher and of ScreepT: the one saved by the application is selected when the launcher opens */
	private static JComboBox<I18n.Language> languageCombo() {
		JComboBox<I18n.Language> combo = new JComboBox<>(I18n.LANGUAGES.toArray(new I18n.Language[0]));
		combo.setSelectedItem(I18n.getLanguageInfo(I18n.getLanguage()));
		// the width of a name in Latin letters: measuring the Chinese one loads its fonts and delays the window (about 300 ms)
		combo.setPrototypeDisplayValue(I18n.getLanguageInfo("pt"));
		combo.addActionListener(e -> {
			I18n.setLanguage(((I18n.Language) combo.getSelectedItem()).code);
			ScreepTLauncher.rememberInterfaceLanguage();
		});
		return combo;
	}

	/** Desktop icon, panel (Start menu on Windows) and, on Linux, "Open with" of the file manager */
	private JPanel desktopButtons() {
		boolean windows = SysUtils.getOsInfoLazy().isWindows();
		JPanel row = new JPanel(new MigLayout("insets 0, fill, gapx 8", "", "[grow]"));
		row.setOpaque(false);
		if (windows) {
			Map<DesktopIntegration.Item, JButton> buttons = new EnumMap<>(DesktopIntegration.Item.class);
			addDesktopButton(row, buttons, DesktopIntegration.Item.DESKTOP_ICON);
			addDesktopButton(row, buttons, DesktopIntegration.Item.PANEL);
			refreshDesktopButtons(buttons);
		} else {
			Map<DesktopIntegration.Item, JToggleButton> toggles = new EnumMap<>(DesktopIntegration.Item.class);
			addDesktopToggle(row, toggles, DesktopIntegration.Item.DESKTOP_ICON, "launcher.create_desktop_icon", "launcher.create_desktop_icon_tip");
			addDesktopToggle(row, toggles, DesktopIntegration.Item.PANEL, "launcher.add_to_panel", "launcher.add_to_panel_tip");
			addDesktopToggle(row, toggles, DesktopIntegration.Item.OPEN_WITH, "launcher.add_open_with", "launcher.add_open_with_tip");
			refreshDesktopToggles(toggles);
		}
		return row;
	}

	private static final String DESKTOP_TIP = "screept.desktopTip";

	private interface DesktopAction {
		String run() throws java.io.IOException;
	}

	private static final String DESKTOP_REMOVES = "screept.desktopRemoves";

	/** Windows: the button says what a click does now, see {@link #showDesktopState} */
	private void addDesktopButton(JPanel row, Map<DesktopIntegration.Item, JButton> buttons, DesktopIntegration.Item item) {
		JButton button = new JButton();
		showDesktopState(button, item, WindowsShortcuts.State.MISSING, "");
		button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		button.setEnabled(false); // until the shortcuts have been read
		button.addActionListener(e -> {
			boolean remove = Boolean.TRUE.equals(button.getClientProperty(DESKTOP_REMOVES));
			runDesktopAction(() -> DesktopIntegration.setActive(item, !remove));
			refreshDesktopButtons(buttons);
		});
		buttons.put(item, button);
		row.add(button, "grow, sg desktop, pushx");
	}

	/** Add, remove, or take the place of another copy of ScreepT */
	static void showDesktopState(JButton button, DesktopIntegration.Item item, WindowsShortcuts.State state, String others) {
		boolean icon = item == DesktopIntegration.Item.DESKTOP_ICON;
		button.putClientProperty(DESKTOP_REMOVES, state == WindowsShortcuts.State.THIS_COPY);
		switch (state) {
			case THIS_COPY:
				button.setText(I18n.t(icon ? "launcher.remove_desktop_icon" : "launcher.remove_from_start_menu"));
				button.setToolTipText(I18n.t("launcher.desktop_active_tip"));
				break;
			case OTHER_COPY:
				button.setText(I18n.t(icon ? "launcher.take_desktop_icon" : "launcher.take_start_menu"));
				button.setToolTipText(I18n.fmt("launcher.take_shortcut_tip", others));
				break;
			default:
				button.setText(I18n.t(icon ? "launcher.create_desktop_icon" : "launcher.add_to_start_menu"));
				button.setToolTipText(I18n.t(icon ? "launcher.create_desktop_icon_tip" : "launcher.add_to_start_menu_tip"));
		}
	}

	private void refreshDesktopButtons(Map<DesktopIntegration.Item, JButton> buttons) {
		buttons.values().forEach(button -> button.setEnabled(false));
		Thread reader = new Thread(() -> {
			WindowsShortcuts.Found found = null;
			try {
				found = DesktopIntegration.windowsShortcuts();
			} catch (java.io.IOException | RuntimeException ex) {
				logger.warn("Cannot read the shortcuts of ScreepT", ex);
			}
			WindowsShortcuts.Found shortcuts = found;
			SwingUtilities.invokeLater(() -> buttons.forEach((item, button) -> {
				if (shortcuts != null) {
					showDesktopState(button, item, shortcuts.state(item), shortcuts.others(item));
				}
				button.setEnabled(true);
			}));
		}, "desktop-integration-state");
		reader.setDaemon(true);
		reader.start();
	}

	/** A button shown as pressed while its item is in place: clicking it again removes the item */
	private void addDesktopToggle(JPanel row, Map<DesktopIntegration.Item, JToggleButton> toggles, DesktopIntegration.Item item,
			String textId, String tipId) {
		JToggleButton toggle = new JToggleButton(I18n.t(textId));
		toggle.putClientProperty(DESKTOP_TIP, I18n.t(tipId));
		toggle.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		toggle.setEnabled(false); // until the desktop has been read
		toggle.addActionListener(e -> {
			boolean activate = toggle.isSelected();
			runDesktopAction(() -> DesktopIntegration.setActive(item, activate));
			refreshDesktopToggles(toggles);
		});
		toggles.put(item, toggle);
		row.add(toggle, "grow, sg desktop, pushx");
	}

	/** Shows what is really in place: one item can change another, and an action can fail */
	private void refreshDesktopToggles(Map<DesktopIntegration.Item, JToggleButton> toggles) {
		Thread reader = new Thread(() -> {
			Set<DesktopIntegration.Item> active = DesktopIntegration.activeItems();
			SwingUtilities.invokeLater(() -> toggles.forEach((item, toggle) -> {
				toggle.setSelected(active.contains(item));
				toggle.setToolTipText(active.contains(item) ? I18n.t("launcher.desktop_active_tip")
						: (String) toggle.getClientProperty(DESKTOP_TIP));
				toggle.setEnabled(true);
			}));
		}, "desktop-integration-state");
		reader.setDaemon(true);
		reader.start();
	}

	// run here and not in background: it takes a moment, and what it does ends before the click is over
	private void runDesktopAction(DesktopAction action) {
		LAUNCHER_GUI.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
		try {
			String message = action.run();
			new JOptionHelper(LAUNCHER_GUI).info(message);
		} catch (java.io.IOException | RuntimeException ex) {
			logger.error("Desktop integration failed", ex);
			new JOptionHelper(LAUNCHER_GUI).error(String.valueOf(ex.getMessage()));
		} finally {
			LAUNCHER_GUI.setCursor(Cursor.getDefaultCursor());
		}
	}

	// button handler settings
	private void addHandlers() {
		
		// default close operation(same as reset) 
		LAUNCHER_GUI.addWindowListener(new java.awt.event.WindowAdapter() {
		    @Override
		    public void windowClosing(java.awt.event.WindowEvent windowEvent) {
		            
	        	logger.debug("Closing Frame: " + LAUNCHER_GUI.getClass().getName());	        	
	        	System.exit(0);
		    }
		});
		
		btnStartScreept.addActionListener(new ActionListener() {
			
			@Override
			public void actionPerformed(ActionEvent e) {
				
				if (ScreepTLauncher.settingsOnly) {
					LAUNCHER_GUI.dispatchEvent(new WindowEvent(LAUNCHER_GUI, WindowEvent.WINDOW_CLOSING));
					return;
				}
				if (!confirmHideChoice()) {
					return;
				}
				try {
					Thread.sleep(400);
				} catch (InterruptedException e1) {
				}
				String problem = ScreepTLauncher.startApplication(!ScreepTLauncher.iniFileManager.viewShellAfterStart);
				if (problem != null) {
					new JOptionHelper(LAUNCHER_GUI).error(problem);
					return;
				}
				LAUNCHER_GUI.dispatchEvent(new WindowEvent(LAUNCHER_GUI, WindowEvent.WINDOW_CLOSING));
			}
		});
		
		btnCustomizeParameters.addActionListener(new ActionListener() {
			
			@Override
			public void actionPerformed(ActionEvent e) {
				if(customizerPanel == null || !CustomizeParametersPanel.active) {
					customizerPanel = new CustomizeParametersPanel(I18n.t("launcher.customize_start_options"), LAUNCHER_GUI);
					customizerPanel.setVisible(true);
					customizerPanel.setAlwaysOnTop(true);
				}else {
					customizerPanel.setState(java.awt.Frame.NORMAL);
					customizerPanel.requestFocus();
				}
			}
		});
		
		btnDependencyManager.addActionListener(new ActionListener() {
			
			@Override
			public void actionPerformed(ActionEvent e) {
				if (DependenciesManagerPanel.active == false) {
					missingDependenciesPanel = new DependenciesManagerPanel(I18n.t("launcher.dependency_manager"), LAUNCHER_GUI);
					missingDependenciesPanel.setVisible(true);
					missingDependenciesPanel.requestFocus();
				} else {
					missingDependenciesPanel.toFront();
				}
			}
		});
		
		btnNetworkConfig.addActionListener((e) -> {
			GeneralConfig.reloadProperties();
			ProxySettingsGUI.frameIcon = new ImageIcon(IconsPathConfigurator.ICON_NETWORK);
			new ProxySettingsGUI(ModalityType.TOOLKIT_MODAL, false, GeneralConfig.DEF_PROXY_CONFIG_STRING);
		});
	}
	
	private void writeHideFlag(boolean hide) {
		ScreepTLauncher.iniFileManager.writeValueToIniConfiguration(IniFileManager.INI_APP_OPT, "flagHideNStartDirect", String.valueOf(hide));
		ScreepTLauncher.iniFileManager.hideNStartDirect = hide;
		initialHide = hide;
	}

	/**
	 * Applies the "Hide launcher at start" choice when Start is pressed. Turning it on (it was off when the launcher opened)
	 * asks for confirmation and explains how to bring the launcher back.
	 *
	 * @return false if the user cancelled the start
	 */
	private boolean confirmHideChoice() {
		boolean wantHide = chkHideLauncher.isSelected();
		if (wantHide == initialHide) {
			return true;
		}
		if (!wantHide) {
			writeHideFlag(false);
			return true;
		}
		String text = I18n.t("launcher.hide_the_launcher_from_now_on");
		Object[] options = {I18n.t("launcher.hide_and_start"), I18n.t("launcher.start_keep_showing"), I18n.t("common.cancel")};
		int choice = JOptionPane.showOptionDialog(this, text, I18n.t("common.hide_launcher_at_start"), JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
		if (choice == 0) {
			writeHideFlag(true);
			return true;
		}
		if (choice == 1) {
			chkHideLauncher.setSelected(false);
			return true;
		}
		return false;
	}

	private void setGraphics(){
		// SW window icon
		try {
			LAUNCHER_GUI.setIconImage(ImageIO.read(new File(ImagesPathConfigurator.MAIN_APP_ICON)));
			logger.debug("icon image setted to main window");
			ToolTipManager.sharedInstance().setInitialDelay(TOOLTIP_DELAY);
		} catch (IOException e1) {
			logger.error("Exception happened!", e1);
		}
		// initialize default UI
		LauncherTheme.apply();
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				GUIStyleSettings.setFocusDefaultBtn();
			}
		});
	}
	
	private boolean themed = false;

	@Override
	public void setVisible(boolean visible) {
		if (visible && !themed) {
			themed = true;
			// colors are already defined by this panel: only the main action gets the accent
			LauncherTheme.primary(btnStartScreept);
		}
		super.setVisible(visible);
	}
}
