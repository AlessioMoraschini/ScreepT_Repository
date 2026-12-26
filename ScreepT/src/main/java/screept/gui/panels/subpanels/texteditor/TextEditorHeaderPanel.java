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
package screept.gui.panels.subpanels.texteditor;

import gui.commons.panel.WrapRowLayout;
import javax.swing.BorderFactory;
import java.awt.BorderLayout;
import com.formdev.flatlaf.util.UIScale;
import various.common.light.i18n.I18n;
import java.awt.Color;
import java.io.File;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.SystemColor;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.util.Arrays;

import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JSlider;
import javax.swing.JTabbedPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;

import org.apache.log4j.Logger;

import gui.commons.frameutils.utils.GuiUtilsExtended;
import gui.texteditor.commons.TextEditTooltips;
import gui.texteditor.commons.om.TabTextEditorObject;
import initializer.configs.impl.INItializer;
import resources.GeneralConfig;
import resources.IconsPathConfigurator;
import screept.crypter.engine.CryptoKey;
import screept.crypter.engine.CryptoProfile;
import screept.crypter.engine.TextCrypter;
import screept.crypter.impl.aes.AesCipher;
import screept.crypter.util.ScreeptUtils;
import gui.texteditor.commons.encrypted.EncryptedFileSupport;
import gui.texteditor.commons.om.SupportedFileTextEditor;
import maingUI.MainGuiGeneralAppStarter;
import various.common.light.files.FileVarious;
import various.common.light.utility.string.StringWorker;
import screept.gui.panels.TextEditor;
import screept.gui.utils.texteditor.EncryptedFilesScreepT;
import screept.gui.utils.texteditor.TextEditorUtils;
import various.common.light.gui.RXTextUtilities;
import various.common.light.om.SelectionDtoFull;

import javax.swing.ImageIcon;
import javax.swing.JButton;

public class TextEditorHeaderPanel extends JPanel{
	private static final long serialVersionUID = -457587326299200369L;
	
	// TextEditorHeaderPanel logger creation
	static Logger logger = Logger.getLogger(TextEditorHeaderPanel.class);
	
	public static final String AES_KEY_PLACEHOLDER = "";
	public static final char DEFAULT_PSW_CHAR = '\u25CF';
	
	public TextEditor parent;
	public TextEditorUtils parentUtils;
	public INItializer currentConfiguration;
	
	private JLabel lblVoiceSpeed;
	private JLabel lblEncState;
	public JButton btnSaveEncrypted;
	public JSlider sliderSpokenSpeed;
	public JCheckBox checkBoxInlineTabs;
	public JCheckBox chkCutWordsTo;
	
	public boolean isCrypterOn = false;
	
	private JPasswordField txtAesKey; // field containing fast crypt text user key, sinchronized from ini file as
	public JCheckBox chckbxAesShowKey;
	public JButton btnDecrypt;
	public JButton btnCrypt;

	public TextEditorHeaderPanel(TextEditor parent) {
		
		logger.info(this.getClass().getName() + " Starting...");
		
		this.parent = parent;
		this.parentUtils = parent.textEditorUtils;
		this.currentConfiguration = parent.currentConfiguration;
		
		// Slim crypto bar: what the tab in front is (plain / encrypted file), the password and the encryption of the selection.
		setLayout(new WrapRowLayout(UIScale.scale(6), UIScale.scale(3)));
		setForeground(SystemColor.menu);
		setBorder(BorderFactory.createCompoundBorder(new LineBorder(Color.BLACK, 1), BorderFactory.createEmptyBorder(4, 10, 4, 10)));
		setBackground(new Color(30,30,30));

		lblEncState = new JLabel(" ");
		lblEncState.setFont(new Font("Segoe UI", Font.PLAIN, 13));
		lblEncState.putClientProperty(WrapRowLayout.GROW, UIScale.scale(170));
		add(lblEncState);

		chckbxAesShowKey = new JCheckBox("");
		chckbxAesShowKey.setIcon(new ImageIcon(IconsPathConfigurator.ICON_INVISIBLE));
		chckbxAesShowKey.setToolTipText(various.common.light.i18n.I18n.t("ui.show_or_hide_the_password"));
		chckbxAesShowKey.setSelectedIcon(new ImageIcon(IconsPathConfigurator.ICON_VISIBLE));
		chckbxAesShowKey.setRolloverIcon(chckbxAesShowKey.getIcon());
		chckbxAesShowKey.setOpaque(false);
		chckbxAesShowKey.setForeground(Color.WHITE);
		chckbxAesShowKey.setIconTextGap(1);
		chckbxAesShowKey.setHorizontalAlignment(SwingConstants.LEFT);
		chckbxAesShowKey.setCursor(GuiUtilsExtended.CURSOR_HAND);
		chckbxAesShowKey.setFont(new Font("SansSerif", Font.BOLD, 12));
		chckbxAesShowKey.putClientProperty(WrapRowLayout.GROUP, true);
		add(chckbxAesShowKey);
		chckbxAesShowKey.setSelected(false);

		txtAesKey = new JPasswordField();
		txtAesKey.putClientProperty("JPasswordField.cutCopyAllowed",true);
		txtAesKey.setMinimumSize(new Dimension(12, 25));
		txtAesKey.setHorizontalAlignment(SwingConstants.CENTER);
		txtAesKey.setEchoChar((char) 0);
		txtAesKey.setText(AES_KEY_PLACEHOLDER);
		txtAesKey.setToolTipText(I18n.t("enc.key_field_tip"));
		txtAesKey.setPreferredSize(new Dimension(UIScale.scale(200), UIScale.scale(28)));
		add(txtAesKey);
		txtAesKey.setColumns(10);
		txtAesKey.setFont(GeneralConfig.BUTTON_DEFAULT_FONT.deriveFont(Font.PLAIN).deriveFont(15f));
		txtAesKey.setEchoChar(DEFAULT_PSW_CHAR);
		AesCipher.check(txtAesKey);
		// set default placeholder visible
		txtAesKey.setEchoChar((char) 0);

		JButton btnPasswordGenerator = new JButton(new ImageIcon(IconsPathConfigurator.ICON_KEYGEN_PSW));
		btnPasswordGenerator.setToolTipText(I18n.t("app.generate_password"));
		btnPasswordGenerator.setCursor(GuiUtilsExtended.CURSOR_HAND);
		btnPasswordGenerator.setFocusable(false);
		btnPasswordGenerator.setPreferredSize(new Dimension(UIScale.scale(34), UIScale.scale(28)));
		btnPasswordGenerator.addActionListener(e -> gui.commons.frameutils.frame.GeneratePasswordFrame
				.openForInsert(javax.swing.SwingUtilities.getWindowAncestor(this), null, this::fillKey));
		add(btnPasswordGenerator);
		add(various.common.light.gui.PasswordPicker.button(txtAesKey, chosen -> fillKey(new String(chosen))));

		btnCrypt = new JButton();
		btnCrypt.setCursor(GuiUtilsExtended.CURSOR_HAND);
		btnCrypt.setIcon(new ImageIcon(IconsPathConfigurator.ICON_CRYPT));
		btnCrypt.setToolTipText(TextEditTooltips.tooltipCrypt);
		btnCrypt.setForeground(SystemColor.inactiveCaption);
		btnCrypt.setPreferredSize(new Dimension(UIScale.scale(45), UIScale.scale(28)));
		add(btnCrypt);

		btnDecrypt = new JButton("");
		btnDecrypt.setCursor(GuiUtilsExtended.CURSOR_HAND);
		btnDecrypt.setIcon(new ImageIcon(IconsPathConfigurator.ICON_DECRYPT));
		btnDecrypt.setToolTipText(TextEditTooltips.tooltipDecrypt);
		btnDecrypt.setForeground(SystemColor.inactiveCaption);
		btnDecrypt.setPreferredSize(new Dimension(UIScale.scale(45), UIScale.scale(28)));
		add(btnDecrypt);

		btnSaveEncrypted = new JButton(I18n.t("enc.save_encrypted"));
		btnSaveEncrypted.setCursor(GuiUtilsExtended.CURSOR_HAND);
		btnSaveEncrypted.setToolTipText(I18n.t("enc.save_encrypted_tip"));
		add(btnSaveEncrypted);

		// voice speed of the speaker (toolbar): small, at the end of the bar
		lblVoiceSpeed = new JLabel(I18n.t("app.voice_rate_text_speaker_plugin"));
		lblVoiceSpeed.setFont(new Font("Segoe UI", Font.PLAIN, 12));
		lblVoiceSpeed.setForeground(Color.GRAY);
		JPanel voicePanel = new JPanel(new BorderLayout(UIScale.scale(4), 0));
		voicePanel.setOpaque(false);
		voicePanel.putClientProperty(WrapRowLayout.GROUP, true);
		voicePanel.add(lblVoiceSpeed, BorderLayout.WEST);
		add(voicePanel);

		sliderSpokenSpeed = new JSlider();
		sliderSpokenSpeed.setCursor(Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR));
		sliderSpokenSpeed.setValue(currentConfiguration.getTextEditorOpt().getVoiceRate());
		sliderSpokenSpeed.setMaximum(400);
		sliderSpokenSpeed.setOpaque(false);
		sliderSpokenSpeed.setPreferredSize(new Dimension(UIScale.scale(90), UIScale.scale(26)));
		voicePanel.add(sliderSpokenSpeed, BorderLayout.CENTER);

		checkBoxInlineTabs = new JCheckBox("Inline Tabs  ");
		checkBoxInlineTabs.setOpaque(false);
		checkBoxInlineTabs.setSelected(true);
		checkBoxInlineTabs.setToolTipText(TextEditTooltips.tooltipInlineTabs);
		checkBoxInlineTabs.setCursor(GuiUtilsExtended.CURSOR_HAND);
		checkBoxInlineTabs.setForeground(SystemColor.control);
		checkBoxInlineTabs.setBackground(Color.DARK_GRAY);
		checkBoxInlineTabs.setIconTextGap(1);
		checkBoxInlineTabs.setFont(new Font("SansSerif", Font.BOLD, 12));
		// shown in the graphic preferences: the checkbox only holds the state (and Ctrl+Shift+I still toggles it)
		
		chkCutWordsTo = new JCheckBox("Adapt Text Width  ");
		chkCutWordsTo.setOpaque(false);
		chkCutWordsTo.setCursor(GuiUtilsExtended.CURSOR_HAND);
		chkCutWordsTo.setToolTipText(TextEditTooltips.tooltipCutWordsTo);
		chkCutWordsTo.setSelected(false);
		chkCutWordsTo.setForeground(SystemColor.control);
		chkCutWordsTo.setBackground(Color.DARK_GRAY);
		chkCutWordsTo.setIconTextGap(1);
		chkCutWordsTo.setFont(new Font("SansSerif", Font.BOLD, 12));
		// shown in the graphic preferences: the checkbox only holds the state (and the shortcut still toggles it)
		
		addHandlers();
		refreshEncryptionState(null);
		
		startAesKeyCheckThread();
		
		logger.info(this.getClass().getName() + ": ready!");
	}
	
	private void startAesKeyCheckThread() {
		// this thread will check every 0.2s the value contained in the textfield
		new Thread(new Runnable() {

			@Override
			public void run() {
				while (true) {
					AesCipher.check(txtAesKey);
					try {
						Thread.sleep(400);
					} catch (InterruptedException e) {
						logger.error("ERROR in AES checker!", e);
					}
				}
			}
		}).start();
	}
	
	private void addHandlers() {
		
		// PLACEHOLDER AES KEY MANAGER
		txtAesKey.addMouseListener(new MouseListener() {
			public void mouseReleased(MouseEvent e) {
			}

			public void mousePressed(MouseEvent e) {
				if (txtAesKey.getDocument().getLength() == AES_KEY_PLACEHOLDER.length()) {
					char[] pw = txtAesKey.getPassword(); // compared and wiped: never turned into a String
					boolean placeholder = Arrays.equals(pw, AES_KEY_PLACEHOLDER.toCharArray());
					Arrays.fill(pw, ' ');
					if (placeholder) {
						txtAesKey.setText("");
						if (!chckbxAesShowKey.isSelected()) {
							txtAesKey.setEchoChar(DEFAULT_PSW_CHAR);
						}
					}
				}
			}

			public void mouseExited(MouseEvent e) {
			}

			public void mouseEntered(MouseEvent e) {
			}

			public void mouseClicked(MouseEvent e) {
			}
		});
		
		// SHOW/HIDE PASSWORD DISPLAYED
		chckbxAesShowKey.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				if (chckbxAesShowKey.isSelected()) {
					txtAesKey.setEchoChar((char) 0);
				} else {
					txtAesKey.setEchoChar(DEFAULT_PSW_CHAR);
				}
			}
		});
		
		// CRYPT TEXT
		btnCrypt.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				
				TabTextEditorObject loadedTabObj = parent.getCurrentTabEditor().loadedTabObj;

				if (!isCrypterOn && ScreeptUtils.checkPasswordStrengthDynamic(currentConfiguration.getAesOpt().getSecurityLevel(), txtAesKey, 10)) {
					loadedTabObj.textArea.setCursor(GuiUtilsExtended.CURSOR_WAIT);
					btnCrypt.setCursor(GuiUtilsExtended.CURSOR_WAIT);
					isCrypterOn = true;
					AesCipher.check(txtAesKey);
					String encoded = "";
					if (txtAesKey.getDocument().getLength() != 0) {
						// authenticated engine (SCP2, Argon2id + AES-256-GCM): the whole text in one block, line breaks kept
						CryptoKey key = CryptoKey.of(txtAesKey.getPassword());
						try {
							SelectionDtoFull dto = new SelectionDtoFull(loadedTabObj.textArea);
							String displayedSource = dto.getSelectedOrAllText();
							encoded = TextCrypter.encrypt(displayedSource, key, CryptoProfile.standard());
							// if lentgh more than admitted suggest to use screept
							if(dto.selected) {
								dto.replaceSelection(encoded, true, false);
								dto.applySelectionDTO(loadedTabObj.textArea);
							} else {
								dto.replaceAllText(encoded, true);
							}

						} catch (Throwable e) {
							parent.dialogHelper.error(I18n.t("app.something_has_gone_wrong_it_s"), "Error");
							logger.error("Exception happened!", e);
							
							txtAesKey.requestFocusInWindow();
						} finally {
							key.clear();
							parentUtils.updateCurrentUnsavedFromFileRead();
							parent.getCurrentTabEditor().revalidateFoldingPainted(loadedTabObj.textArea);
						}
					} else {
						parent.dialogHelper.warn(I18n.t("app.please_enter_a_password_empty_key"),I18n.t("app.empty_password"));
						txtAesKey.requestFocusInWindow();
					}
					isCrypterOn = false;
					loadedTabObj.textArea.setCursor(GuiUtilsExtended.CURSOR_TEXT);
					btnCrypt.setCursor(GuiUtilsExtended.CURSOR_HAND);
				}
			}
		});

		// DECRIPT TEXT
		btnDecrypt.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				
				TabTextEditorObject loadedTabObj = parent.getCurrentTabEditor().loadedTabObj;

				if (!isCrypterOn) {
					loadedTabObj.textArea.setCursor(GuiUtilsExtended.CURSOR_WAIT);
					btnDecrypt.setCursor(GuiUtilsExtended.CURSOR_WAIT);
					isCrypterOn = true;
					AesCipher.check(txtAesKey);
					String decoded = "";
					if (txtAesKey.getDocument().getLength() != 0) {
						char[] pw = txtAesKey.getPassword();
						AesCipher legacy = null;
						try {
							SelectionDtoFull dto = new SelectionDtoFull(loadedTabObj.textArea);
							String displayedSource = dto.getSelectedOrAllText();
							if (TextCrypter.containsEncrypted(displayedSource)) {
								decoded = TextCrypter.decrypt(displayedSource, CryptoKey.of(pw)); // algorithms read from each block
							} else {
								legacy = new AesCipher(pw); // texts encrypted by older versions
								decoded = legacy.decryptLines(displayedSource);
							}
							if(dto.selected) {
								dto.replaceSelection(decoded, true, false);
								dto.applySelectionDTO(loadedTabObj.textArea);
							} else {
								dto.replaceAllText(decoded, true);
							}
						} catch (Exception e) {
							parent.dialogHelper.error(I18n.t("app.something_has_gone_wrong_it_s"), "Error");

							logger.error("Exception happened!", e);
							txtAesKey.requestFocusInWindow();
						} finally {
							if (legacy != null) {
								legacy.clearSensitiveData(); // also wipes pw
							}
							Arrays.fill(pw, ' ');
							parentUtils.updateCurrentUnsavedFromFileRead();
							parent.getCurrentTabEditor().revalidateFoldingPainted(loadedTabObj.textArea);
						}
					} else {
						parent.dialogHelper.warn(I18n.t("app.please_enter_a_password_empty_key"),I18n.t("app.empty_password"));
						
						txtAesKey.requestFocusInWindow();
					}
					isCrypterOn = false;
					loadedTabObj.textArea.setCursor(GuiUtilsExtended.CURSOR_TEXT);
					btnDecrypt.setCursor(GuiUtilsExtended.CURSOR_HAND);
				}
			}
		});

		// SAVE THE TAB AS ENCRYPTED FILE (an encrypted tab: Save As, always encrypted)
		btnSaveEncrypted.addActionListener(e -> saveEncrypted());

		// SET SPEAKER'S VOICE SPEED
		sliderSpokenSpeed.addChangeListener(new ChangeListener() {
			public void stateChanged(ChangeEvent e) {
				int rate = sliderSpokenSpeed.getValue();
				currentConfiguration.getTextEditorOpt().setVoiceRate(rate);
				if (parent.subHeaderPanel.objSpeaker != null) {
					parent.subHeaderPanel.objSpeaker.voice.setDurationStretch((rate));
				}
			}
		});
		
		// CHANGE TAB VISUALIZATION MODE
		checkBoxInlineTabs.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				doInlinedCheck();
			}
		});
		
		// ADAPT TO WIDTH
		if (chkCutWordsTo.isSelected()) {
			parent.getCurrentTabEditor().loadedTabObj.textArea.setLineWrap(true);
		}
		chkCutWordsTo.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				final TabTextEditorObject loadedTabObj = parent.getCurrentTabEditor().loadedTabObj;

				if (chkCutWordsTo.isSelected()) {
					loadedTabObj.textArea.setLineWrap(true);
					currentConfiguration.getTextEditorOpt().breaklineActive = true;
				} else {
					loadedTabObj.textArea.setLineWrap(false);
					loadedTabObj.textArea.setWrapStyleWord(false);
					currentConfiguration.getTextEditorOpt().breaklineActive = false;
				}
				
				SwingUtilities.invokeLater(() -> {
					RXTextUtilities.centerLineFullInScrollPane(loadedTabObj.textArea);
				});
			}
		});
		
	}
	
	/** Shows what the tab in front is: an encrypted file (saved encrypted at every Ctrl+S) or a plain tab */
	public void refreshEncryptionState(TabTextEditorObject tab) {
		boolean encrypted = tab != null && tab.isEncrypted();
		boolean viewer = tab != null && tab.isEmbeddedViewer();
		lblEncState.setForeground(encrypted ? new Color(120, 200, 140) : Color.GRAY);
		lblEncState.setText(encrypted ? I18n.fmt("enc.status_on", tab.encrypted.describe()) : I18n.t("enc.status_off"));
		btnSaveEncrypted.setEnabled(!viewer);
		btnSaveEncrypted.setText(I18n.t(encrypted ? "enc.save_encrypted_as" : "enc.save_encrypted"));
	}

	/** Plain tab: asks the file and the password, writes the text encrypted and keeps the tab bound to that file. Encrypted tab: Save As. */
	private void saveEncrypted() {
		final TabTextEditorObject tab = parent.getCurrentTabEditor().loadedTabObj;
		if (tab == null || tab.isEmbeddedViewer()) {
			return;
		}
		if (tab.isEncrypted()) {
			parent.subHeaderPanel.saveCurrentFileAs(null);
			refreshEncryptionState(tab);
			return;
		}
		try {
			String base = tab.loadedFile != null ? tab.loadedFile.getName() : "NewFile.txt";
			File target = MainGuiGeneralAppStarter.fileDialogHelper.fileWrite(parent.parentFrame, base + ".scp2",
					FileVarious.getParent(tab.loadedFile), SupportedFileTextEditor.getMultipleFileFilter());
			if (target == null) {
				return; // cancelled by user
			}
			if (target.exists() && !parent.dialogHelper.yesOrNo(I18n.fmt("app.file_x_exists_overwrite_it", target.getName()), I18n.t("common.overwrite"))) {
				return;
			}
			EncryptedFileSupport support = parent.getCurrentTabEditor().tabEditorManager.getEncryptedFileSupport();
			EncryptedFileSupport.Binding binding = support instanceof EncryptedFilesScreepT ? ((EncryptedFilesScreepT) support).newBinding(target.getName()) : null;
			if (binding == null) {
				return; // cancelled by user
			}
			String text = StringWorker.normalizeStringToEol(tab.textArea.getText(), parent.getCurrentTabEditor().eolFor(tab));
			tab.encrypted = binding;
			if (!parent.getCurrentTabEditor().writeTabToFile(tab, text, target)) {
				tab.closeEncrypted();
				parent.dialogHelper.error(I18n.t("common.error_saving_the_selected_file"));
				return;
			}
			tab.loadedFile = target;
			tab.unsaved = false;
			parent.getCurrentTabEditor().updateSavedLabelNTab(null);
			refreshEncryptionState(tab);
		} catch (Exception e) {
			logger.error("Cannot save the tab as encrypted file", e);
			parent.dialogHelper.error(I18n.t("common.error_saving_the_selected_file"));
		}
	}

	public void doInlinedCheck() {
		if (checkBoxInlineTabs.isSelected()) {
			currentConfiguration.getTextEditorOpt().inlinedTabs = true;
			parent.getCurrentTabEditor().mainTabList.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);
		} else {
			currentConfiguration.getTextEditorOpt().inlinedTabs = false;
			parent.getCurrentTabEditor().mainTabList.setTabLayoutPolicy(JTabbedPane.WRAP_TAB_LAYOUT);
		}
		currentConfiguration.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "inlineTabs", currentConfiguration.getTextEditorOpt().inlinedTabs);
	}
	

	/** A key that comes from the generator or from the vault: it replaces the placeholder and stays masked */
	private void fillKey(String key) {
		txtAesKey.setEchoChar(chckbxAesShowKey.isSelected() ? (char) 0 : DEFAULT_PSW_CHAR);
		txtAesKey.setText(key);
	}
}
