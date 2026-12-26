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
package screept.gui.frames;

import maingUI.AppContext;
import various.common.light.i18n.I18n;
import gui.commons.frameutils.frame.arch.ParentFrame;
import gui.commons.frameutils.utils.GuiUtilsExtended;
import initializer.configs.impl.om.TextEditorOption;
import net.miginfocom.swing.MigLayout;
import screept.gui.panels.CrypterPanel;
import screept.gui.panels.TextEditor;
import various.common.light.files.om.FileNamed;
import various.common.light.gui.GuiUtils;

import java.awt.Color;
import java.awt.Dimension;

import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.JLabel;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.io.IOException;

import javax.swing.border.LineBorder;
import javax.swing.JComboBox;
import javax.swing.JButton;
import javax.swing.JSeparator;

public class ImportExportWorkspcCryptFrame extends ParentFrame {
	private static final long serialVersionUID = -8119237171970529701L;
	
	public static ImportExportWorkspcCryptFrame singletonInstance = null;
	
	protected TextEditorOption textOptions;
	protected TextEditor textEditor;
	
	protected JButton btnImport;
	protected JButton btnExport;
	
	protected JLabel lblSelectedForExport;
	protected JComboBox<FileNamed> comboBoxExport;
	private JButton btnSelectImport;
	private JLabel labelToImportDyn;
	
	private File selectedForImport;
	private File selectedForExport;
	private JSeparator separator;

	/**
	 * Text editor option and texteditor are nullable
	 * @param txtOptions
	 * @param textEditor
	 */
	private final AppContext ctx;

	public ImportExportWorkspcCryptFrame(TextEditorOption txtOptions, TextEditor textEditor) {
		this(txtOptions, textEditor, AppContext.live());
	}

	/** With an explicit application context (tests can pass a fake) */
	public ImportExportWorkspcCryptFrame(TextEditorOption txtOptions, TextEditor textEditor, AppContext ctx) {
		super();
		
		dialogHelper.setAdvicesEnabled(false);
		
		singletonInstance = this;
		
		getContentPane().setBackground(Color.DARK_GRAY);
		
		setTitle("Import/Export crypted Workspace");
		
		GuiUtilsExtended.centerComponent(this, WIDTH, HEIGHT);
		
		logger.info("Opening frame: " + getClass().getName());
		
		if(textEditor == null) {
			ctx.navigator().startTextEditor(true);
			this.textEditor = ctx.textEditor();
		} else {
			this.textEditor = textEditor;
		}
		
		this.textOptions = (txtOptions != null) ? txtOptions : ctx.config().getTextEditorOpt();
		
		getContentPane().setLayout(new MigLayout("", "[168.00][grow][][100px][:100px:140px][]", "[:40px:40px,grow][grow][][grow]"));
		
		JPanel panel = new JPanel();
		panel.setBorder(new LineBorder(Color.GRAY));
		panel.setBackground(Color.BLACK);
		getContentPane().add(panel, "cell 0 0 6 1,grow");
		panel.setLayout(new MigLayout("", "[579px,grow]", "[40px]"));
		
		JLabel lblImportexportCryptedWorkspace = new JLabel(I18n.t("app.import_export_crypted_workspace"));
		lblImportexportCryptedWorkspace.setForeground(Color.WHITE);
		lblImportexportCryptedWorkspace.setFont(new Font("Segoe UI Semibold", Font.BOLD, 18));
		panel.add(lblImportexportCryptedWorkspace, "cell 0 0,alignx center,growy");
		
		JLabel lblMode = new JLabel("Selected for import:");
		lblMode.setForeground(new Color(210, 180, 140));
		lblMode.setFont(new Font("Segoe UI", Font.PLAIN, 16));
		getContentPane().add(lblMode, "cell 0 1,alignx center,aligny center");
		
		labelToImportDyn = new JLabel("- No workspace selected to import -");
		labelToImportDyn.setForeground(Color.LIGHT_GRAY);
		getContentPane().add(labelToImportDyn, "cell 1 1 2 1,alignx center");
		
		btnSelectImport = new JButton("Select new to import");
		btnSelectImport.setFont(new Font("Segoe UI", Font.PLAIN, 14));
		btnSelectImport.setBackground(new Color(210, 180, 140));
		btnSelectImport.setCursor(GuiUtilsExtended.CURSOR_HAND);
		getContentPane().add(btnSelectImport, "cell 3 1,growx,aligny center");
		
		btnImport = new JButton("Import Selected");
		btnImport.setForeground(Color.BLACK);
		btnImport.setFont(new Font("Segoe UI", Font.BOLD, 14));
		btnImport.setBackground(new Color(205, 133, 63));
		btnImport.setCursor(GuiUtilsExtended.CURSOR_HAND);
		getContentPane().add(btnImport, "cell 4 1 2 1,growx,aligny center");
		
		separator = new JSeparator();
		separator.setForeground(Color.GRAY);
		separator.setBackground(Color.GRAY);
		getContentPane().add(separator, "cell 0 2 6 1,growx");
		
		lblSelectedForExport = new JLabel("Selected for export:");
		lblSelectedForExport.setForeground(new Color(176, 196, 222));
		lblSelectedForExport.setFont(new Font("Segoe UI", Font.PLAIN, 16));
		getContentPane().add(lblSelectedForExport, "cell 0 3,alignx center");
		
		comboBoxExport = new JComboBox<FileNamed>(txtOptions.lastSelectedWorkspaces.getList());
		comboBoxExport.setFont(new Font("Segoe UI", Font.PLAIN, 14));
		comboBoxExport.setCursor(GuiUtilsExtended.CURSOR_HAND);
//		comboBoxExport = new JComboBox<FileNamed>();
		getContentPane().add(comboBoxExport, "cell 1 3 3 1,growx,aligny center");
		
		btnExport = new JButton("Export Selected");
		btnExport.setForeground(Color.BLACK);
		btnExport.setFont(new Font("Segoe UI", Font.BOLD, 14));
		btnExport.setBackground(new Color(119, 136, 153));
		btnExport.setCursor(GuiUtilsExtended.CURSOR_HAND);
		getContentPane().add(btnExport, "cell 4 3 2 1,growx,aligny center");
		
		addListeners();
		
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				updateToExport();
				dialogHelper.setAdvicesEnabled(true);
				setVisible(true);
				setAlwaysOnTop(true);
			}
		});
		
		logger.info("Frame loaded: " + getClass().getName());
		this.ctx = ctx;
	}
	
	public void syncWithCurrentWOrkspace() {
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				String lastWorkspaceName = new File(textOptions.defaultWorkspacePath).getName();
				
				int match = GuiUtils.getFirstIndexMatchFromFileNamedCombo(comboBoxExport, lastWorkspaceName);
				comboBoxExport.setSelectedIndex(match);
				comboBoxExport.repaint();
			}
		});
	}
	
	protected void addListeners() {
		
		addWindowListener(new java.awt.event.WindowAdapter() {
		    @Override
		    public void windowClosing(java.awt.event.WindowEvent windowEvent) {
		            
		    	singletonInstance = null;
		    	
	        	logger.debug("Closing Frame: " + getClass().getName());	        	
	        	isActive.set(false);
	        	
	        	dispose();
		    }
		});
		
		btnSelectImport.addActionListener(new ActionListener() {
			
			@Override
			public void actionPerformed(ActionEvent e) {
				File selectedToImport = fileChooser.directoRead(ctx.app().getMainFrame(), "Select crypted workspace to import");
				
				updateToImport(selectedToImport);
			}
		});

		comboBoxExport.addActionListener(new ActionListener() {
			
			@Override
			public void actionPerformed(ActionEvent e) {
				updateToExport();
			}
		});

		btnExport.addActionListener(new ActionListener() {
			
			@Override
			public void actionPerformed(ActionEvent e) {
				try {
					if (selectedForExport != null && selectedForExport.exists() && selectedForExport.isDirectory()) {
						while (textEditor == null || textEditor.textEditorUtils == null) {
							Thread.sleep(250);
							textEditor = ctx.textEditor();
						}
						textEditor.textEditorUtils.openFileInScreeptWithReturnAction(selectedForExport, getAfterExportRunnable());
					} else {
						dialogHelper.error(I18n.t("app.please_select_a_workspace_before_to"), "Invalid selection");
					}
				} catch (Exception e1) {
					String errorMessage = I18n.t("msg.cannot_export");
					logger.error(errorMessage, e1);
					dialogHelper.error(errorMessage, I18n.t("common.an_error_occurred"));
				}
			}
		});

		btnImport.addActionListener(new ActionListener() {
			
			@Override
			public void actionPerformed(ActionEvent e) {
				try {
					if (selectedForImport != null && selectedForImport.exists() && selectedForImport.isDirectory()) {
						textEditor.textEditorUtils.openFileInScreeptWithReturnAction(selectedForImport, getAfterImportRunnable(selectedForImport));
					} else {
						dialogHelper.error(I18n.t("app.please_select_a_workspace_before_to_2"), "Invalid selection");
					}
				} catch (Exception e1) {
					String errorMessage = I18n.t("msg.cannot_import");
					logger.error(errorMessage, e1);
					dialogHelper.error(errorMessage, I18n.t("common.an_error_occurred"));
				}
			}
		});
	}
	
	public Runnable getAfterExportRunnable() {
		return new Runnable() {
			
			@Override
			public void run() {
				try {
					CrypterPanel cipherPanel = ctx.app().getPanelCrypter();
					File completed = new File(cipherPanel.getCompletedDirectoryImportExport().getCanonicalPath() + File.separator + selectedForExport.getName());
					if(completed != null && completed.exists() && completed.isDirectory()) {
						ctx.navigator().startTextEditor(false);
						
						resetCrypterActions();
					}
				} catch(Exception e) {
					logger.error("Cannot do after export action!", e);
				}
			}
		};
	}
	
	public Runnable getAfterImportRunnable(final File selectedForImport) {
		return new Runnable() {
			
			@Override
			public void run() {
				try {
					final CrypterPanel cipherPanel = ctx.app().getPanelCrypter();
					if(cipherPanel != null) {
						File completed = new File(cipherPanel.getCompletedDirectoryImportExport().getCanonicalPath() + File.separator + selectedForImport.getName());
						if(completed != null && completed.exists() && completed.isDirectory()) {
							try {
								textEditor.setWorkspace(completed);
								textOptions.addFileToTopLimitedList(completed, textOptions.lastSelectedWorkspaces, "lastSelectedWorkspaces");
								ctx.app().menu.updateLastOpenedWorkspaces(textOptions.lastSelectedWorkspaces);
								textEditor.textEditorUtils.refreshTreeFromWorkspace(completed);
								
								ctx.navigator().startTextEditor(true);
								
								resetCrypterActions();
							} catch (Exception e) {
								logger.error("Cannot set imported workspace: ", e);
							}
						}
					}
				} catch (IOException e1) {
					logger.error("Cannot do action after import!", e1);
				}
			}
		};
	}
	
	private void resetCrypterActions() {
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				final CrypterPanel cipherPanel = ctx.app().getPanelCrypter();
				cipherPanel.setAfterCompleteRunnable(null);
				cipherPanel.setCompletedDirectoryImportExport(null);
			}
		});
	}
	
	public void updateToImport(File toImport) {
		
		if (toImport != null) {
			try {
				if (toImport.exists() && toImport.isDirectory()) {
					selectedForImport = toImport;
					labelToImportDyn.setText(toImport.getCanonicalPath());
				} else {
					dialogHelper.error(I18n.t("app.invalid_selection"), "Invalid selction");
				}
			} catch (Exception e) {
				String errorMessage = I18n.t("msg.cannot_update_import_file");
				logger.error(errorMessage, e);
				dialogHelper.error(errorMessage, I18n.t("common.an_error_occurred"));
			} 
		}
	}
	
	public void updateToExport() {
		
		try {
			File toExport = ((FileNamed) comboBoxExport.getSelectedItem()).mFile;
			
			if (toExport.exists() && toExport.isDirectory()) {
				selectedForExport = toExport;
			} else {
				selectedForExport = null; // never the one selected before: the list shows another name
				dialogHelper.error(I18n.t("app.invalid_selection"), "Invalid selction");
			}
		} catch (Exception e) {
			String errorMessage = I18n.t("msg.cannot_update_export_file");
			logger.error(errorMessage, e);
		} 
	}
	
	@Override
	public Dimension getDefaultDimension() {
		return new Dimension(820, 190);
	}
	
	public static ImportExportWorkspcCryptFrame getInstance(TextEditorOption txtOptions, TextEditor textEditor) {
		return singletonInstance == null ? new ImportExportWorkspcCryptFrame(txtOptions, textEditor) : singletonInstance;
	}
}
