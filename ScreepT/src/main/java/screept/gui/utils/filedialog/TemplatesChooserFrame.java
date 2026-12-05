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
package screept.gui.utils.filedialog;

import various.common.light.i18n.I18n;
import javax.swing.JFrame;
import javax.swing.JTextArea;

import java.awt.Color;
import java.awt.Dimension;

import javax.swing.JPanel;
import javax.swing.border.LineBorder;

import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.apache.log4j.Logger;

import gui.commons.frameutils.frame.arch.ParentFrame;
import gui.commons.frameutils.utils.GuiUtilsExtended;
import gui.texteditor.commons.om.SupportedFileTextEditor;
import maingUI.MainGuiGeneralAppStarter;

import java.awt.SystemColor;
import net.miginfocom.swing.MigLayout;
import resources.GeneralConfig;
import resources.IconsPathConfigurator;
import resources.ImagesPathConfigurator;
import various.common.light.files.FileVarious;
import various.common.light.files.FileWorker;
import various.common.light.gui.selection.AbstractSelector;
import various.common.light.utility.string.TextAreaStringEditor;

import javax.swing.JLabel;

import java.awt.Font;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.JComboBox;
import javax.swing.DefaultComboBoxModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import java.awt.event.ActionListener;
import java.io.File;
import java.io.FilenameFilter;
import java.io.IOException;
import java.util.Arrays;
import java.awt.event.ActionEvent;

public class TemplatesChooserFrame extends ParentFrame {
	private static final long serialVersionUID = 6657650710605549352L;

	// KeyGenPanel logger
	static Logger logger = Logger.getLogger(TemplatesChooserFrame.class);
		
	private final static String TEMPLATES_FOLDER_NAME = GeneralConfig.RESOURCES_DIR  + "Templates/";
	private final static File TEMPLATES_FOLDER = new File(TEMPLATES_FOLDER_NAME);

	public static boolean active = false;
	
	private JLabel lblTemplates;
	private JPanel panel;
	private JComboBox<String> comboTemplateSelector;
	private JButton btnInject;
	private JButton btnAddSelectionToTemplates;
	private JButton addCustomFromFile;
	private JButton buttonInvoker;
	private JButton btnOpenInFilesystem;
	private JButton btnReloadTemplates;
	public JTextArea outputTextArea;
	private AbstractSelector<String> iSelector;
	
	// MAIN CONSTRUCTOR //
	public TemplatesChooserFrame(JFrame parent, JTextArea outputText, JButton buttonInvoke) {
		super(parent, null);
		active = true;
		
		// Default null safe impl - the custom one can be setted from caller
		iSelector = AbstractSelector.getDefaultSelector(comboTemplateSelector);
		
		outputTextArea = outputText;
		buttonInvoker = buttonInvoke;
		GuiUtilsExtended.showOnSameScreen(this, parent);
		GuiUtilsExtended.setFrameIcon(ImagesPathConfigurator.MAIN_APP_ICON, this);
		this.setResizable(false);
		
		getContentPane().setBackground(Color.DARK_GRAY);
		getContentPane().setLayout(new MigLayout(
				GeneralConfig.DEBUG_GRAPHICS+"insets 2, fill",
				"[100px,grow][70px]",
				"[45px][35px,grow][30px,grow]"));
		
		panel = new JPanel();
		panel.setForeground(Color.WHITE);
		panel.setBorder(new LineBorder(Color.GRAY, 2));
		panel.setBackground(Color.BLACK);
		getContentPane().add(panel, "cell 0 0 2 1,growx,aligny top");
		panel.setLayout(new MigLayout("insets 2, fill", "[][][][grow][][]", "[40px]"));
		
		lblTemplates = new JLabel(" Templates Manager");
		lblTemplates.setHorizontalAlignment(SwingConstants.CENTER);
		lblTemplates.setForeground(Color.LIGHT_GRAY);
		lblTemplates.setFont(new Font("Segoe UI", Font.BOLD, 15));
		lblTemplates.setBackground(SystemColor.activeCaptionBorder);
		panel.add(lblTemplates, "cell 0 0,alignx center");
		
		btnOpenInFilesystem = new JButton("");
		panel.add(btnOpenInFilesystem, "cell 5 0,grow");
		btnOpenInFilesystem.setToolTipText(I18n.t("app.open_templates_folder_with_os_file"));
		btnOpenInFilesystem.setPreferredSize(new Dimension(20, 20));
		btnOpenInFilesystem.setMinimumSize(new Dimension(20, 9));
		btnOpenInFilesystem.setMaximumSize(new Dimension(20, 20));
		btnOpenInFilesystem.setCursor(GuiUtilsExtended.CURSOR_HAND);
		GuiUtilsExtended.makeTransparentJButton(btnOpenInFilesystem);
		btnOpenInFilesystem.setIcon(new ImageIcon(IconsPathConfigurator.iconFolderPath));
		btnOpenInFilesystem.setForeground(Color.BLACK);
		
		btnReloadTemplates = new JButton("");
		panel.add(btnReloadTemplates, "cell 4 0,grow");
		btnReloadTemplates.setToolTipText(I18n.t("app.reload_templates_list"));
		btnReloadTemplates.setPreferredSize(new Dimension(20, 20));
		btnReloadTemplates.setMinimumSize(new Dimension(20, 9));
		btnReloadTemplates.setMaximumSize(new Dimension(20, 20));
		btnReloadTemplates.setCursor(GuiUtilsExtended.CURSOR_HAND);
		GuiUtilsExtended.makeTransparentJButton(btnReloadTemplates);
		btnReloadTemplates.setIcon(new ImageIcon(IconsPathConfigurator.ICON_RELOAD4));
		btnReloadTemplates.setForeground(Color.BLACK);
		
		comboTemplateSelector = new JComboBox<String>(retrieveTemplatesFilesFromDir(TEMPLATES_FOLDER));
		comboTemplateSelector.setMinimumSize(new Dimension(33, 35));
		comboTemplateSelector.setCursor(GuiUtilsExtended.CURSOR_HAND);
		getContentPane().add(comboTemplateSelector, "cell 0 1,growx");
		
		addCustomFromFile = new JButton(I18n.t("app.add_custom_template"));
		addCustomFromFile.setMinimumSize(new Dimension(185, 35));
		addCustomFromFile.setCursor(GuiUtilsExtended.CURSOR_HAND);
		getContentPane().add(addCustomFromFile, "cell 1 1,growx");
		
		btnInject = new JButton(I18n.t("app.inject_template"));
		btnInject.setMinimumSize(new Dimension(108, 35));
		btnInject.setCursor(GuiUtilsExtended.CURSOR_HAND);
		btnInject.setFont(new Font("Segoe UI", Font.BOLD, 13));
		btnInject.setBackground(Color.GRAY);
		getContentPane().add(btnInject, "cell 0 2,growx");
		
		btnAddSelectionToTemplates = new JButton(I18n.t("app.add_selection_to_templates"));
		btnAddSelectionToTemplates.setMinimumSize(new Dimension(185, 35));
		btnAddSelectionToTemplates.setCursor(GuiUtilsExtended.CURSOR_HAND);
		getContentPane().add(btnAddSelectionToTemplates, "cell 1 2,growx");
		
		addHandlers();
		
	}
	
	private void addHandlers() {
		
		// DEFAULT CLOSE ACTIONS 
		addWindowListener(new java.awt.event.WindowAdapter() {
		    @Override
		    public void windowClosing(java.awt.event.WindowEvent windowEvent) {
	        	active = false;
	        	buttonInvoker.setEnabled(true);
	        	
				logger.debug("Closing "+getClass().getName()+" - Configuration resetted.\n");
	        	dispose();
		    }
		});
		
		comboTemplateSelector.addActionListener((e) -> {
			SwingUtilities.invokeLater(() -> {
				AbstractSelector.nullSafeSetLastSelected(
						iSelector, (String)comboTemplateSelector.getSelectedItem());
			});
		});
		
		// append template into text area at current selection
		btnInject.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				String selectedTemplate = "";
				File selectedFile = retrieveTemplateByName((String)comboTemplateSelector.getSelectedItem());
				try {
					selectedTemplate = (FileWorker.readFileAsString(selectedFile));
				} catch (IOException e1) {
					dialogHelper.error(I18n.fmt("msg.template_read_error", selectedFile.getAbsolutePath()), I18n.t("msg.template_read_error_title"));
					logger.error("An error occurred reading template from file "+selectedFile.getAbsolutePath(), e1);
				}
				TextAreaStringEditor.replaceTextAreaSelectionOrInsert(outputTextArea, selectedTemplate, null);

			}
		});

		// add custom template from file
		addCustomFromFile.addActionListener(new ActionListener() {
			
			@Override
			public void actionPerformed(ActionEvent e) {
				File selected = MainGuiGeneralAppStarter.fileDialogHelper.fileRead(parentFrame);
				if(selected != null) {
					String selName = selected.getName();
					String ext = FilenameUtils.getExtension(selName);
					if (selected.exists() && SupportedFileTextEditor.getSupportedExtensions().contains(ext)) {
						File outputFile = retrieveTemplateByName(selName);
						boolean choose = true;
						
						if(outputFile.exists()) {
							choose = dialogHelper.yesOrNo(I18n.t("app.this_name_already_exists_wanna_overwrite"), "Name already existing");
						}
						
						if(choose) {
							try {
								FileUtils.copyFile(selected, outputFile);
								reloadTemplates();
							} catch (IOException e1) {
								logger.error("An error occurred copying template from file "+selected.getAbsolutePath(), e1);
								dialogHelper.error(I18n.fmt("msg.copy_error", selected.getAbsolutePath()), I18n.t("common.an_error_occurred"));
							}
							dialogHelper.info(I18n.t("app.file_added_to_templates"), "File added to templates!");
						}
					}else {
						dialogHelper.warn(I18n.fmt("msg.file_missing_or_unsupported", Arrays.toString(SupportedFileTextEditor.values())), I18n.t("msg.file_missing_or_unsupported_title"));
					}
				}
			}
		});
		
		// add selection to templates
		btnAddSelectionToTemplates.addActionListener(new ActionListener() {
			
			@Override
			public void actionPerformed(ActionEvent e) {
				String selected = outputTextArea.getSelectedText();
				if(selected != null && !selected.equals("")) {
					String inputTemplateName = dialogHelper.askForStringNullable(I18n.t("app.please_specify_a_name_for_the"), "New Template.txt",  "New Template.txt");
					boolean cancel = (inputTemplateName == null)? true : false;
					inputTemplateName = (!cancel && inputTemplateName.equals("")) ? "New Template.txt" : inputTemplateName;

					if (!cancel) {
						File templateFile = retrieveTemplateByName(inputTemplateName);
						String ext = FilenameUtils.getExtension(inputTemplateName);
						if (!SupportedFileTextEditor.getSupportedExtensions().contains(ext)) {
							templateFile = FileVarious.changeExtension(templateFile, ".txt");
						}
						boolean choose = true;
						if (templateFile.exists()) {
							choose = dialogHelper.yesOrNo(I18n.t("app.this_name_already_exists_wanna_overwrite"), "Name already existing");
						}
						if (choose) {
							try {
								boolean result = FileWorker.writeStringToFile(selected, templateFile, true);
								logger.info("Template written with esit: " + result);
								dialogHelper.info(I18n.t("app.template_added_to_collection"), "Template Added");
								reloadTemplates();
							} catch (IOException e1) {
								dialogHelper.info(I18n.fmt("msg.template_write_error", templateFile.getAbsolutePath()), I18n.t("common.an_error_occurred"));
								logger.error("An error occurred writing template to file: " + templateFile.getAbsolutePath(), e1);
							}
						} 
					} else {
						logger.debug("Template addition canceled by user");
					}
					
				}else {
					dialogHelper.warn(I18n.t("app.no_text_is_selected"), "NO TEXT SELECTED");
				}
				
			}
		});
		
		// OPEN CURRENT IN SYSTEM EXPLORER
		btnOpenInFilesystem.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				new Thread(new Runnable() {
					public void run() {
						GuiUtilsExtended.openInFileSystem(new File(GeneralConfig.TEMPLATES_FOLDER));
					}
				}).start();
			}
		});

		// RELOAD TEMPLATES
		btnReloadTemplates.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						reloadTemplates();
					}
				});
			}
		});
		
	}
	
	// USEFUL METHODS //
	
	private String[] retrieveTemplatesFilesFromDir(File sourceDir){
		
		return sourceDir.list(new FilenameFilter() {
			
			@Override
			public boolean accept(File dir, String name) {
				String ext = FilenameUtils.getExtension(name);
				File current = new File(TEMPLATES_FOLDER_NAME+name);
				
				if(current.exists() && current.isFile() && SupportedFileTextEditor.getSupportedExtensions().contains(ext)) {
					return true;
				}else {
					return false;
				}
			}
		});
	}
	
	private File retrieveTemplateByName(String name) {
		return new File(TEMPLATES_FOLDER_NAME+name);
	}
	
	@Override
	public Dimension getDefaultDimension() {
		return new Dimension(600, 165);
	}
	
	public AbstractSelector<String> getiSelector() {
		return iSelector;
	}

	public void setiSelector(AbstractSelector<String> iSelector, boolean updateComboSelection) {
		this.iSelector = iSelector;
		if(updateComboSelection)
			AbstractSelector.updateStringComboSelection(iSelector, comboTemplateSelector);
	}

	private void reloadTemplates() {
		comboTemplateSelector.removeAllItems();
		DefaultComboBoxModel<String> model = new DefaultComboBoxModel<String>( retrieveTemplatesFilesFromDir(TEMPLATES_FOLDER) );
		comboTemplateSelector.setModel( model );
		//comboTemplateSelector = new JComboBox<String>(retrieveTemplatesFilesFromDir(TEMPLATES_FOLDER));
		comboTemplateSelector.revalidate();
		AbstractSelector.updateStringComboSelection(iSelector, comboTemplateSelector);
		comboTemplateSelector.repaint();
	}
	
}
