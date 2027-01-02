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
package screept.gui.utils.tree.iniconfmanager;

import various.common.light.i18n.I18n;
import java.awt.Component;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;

import javax.swing.ImageIcon;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JTree;
import javax.swing.tree.TreePath;

import org.apache.log4j.Logger;
import org.ini4j.Wini;

import gui.commons.dialogutils.JOptionHelperExtended;
import gui.commons.frameutils.utils.GuiUtilsExtended;
import initializer.configs.impl.INItializer;
import maingUI.MainGUI;
import maingUI.MainGuiGeneralAppStarter;
import resources.GeneralConfig;
import resources.IconsPathConfigurator;
import screept.gui.panels.ConfigurationManagerPanel;
import screept.gui.utils.filedialog.INIfileChoosER;
import various.common.light.files.FileVarious;
import various.common.light.files.FileWorker;
import various.common.light.gui.MenuSetter;

public class TreeFileMouseListenerIni extends gui.commons.mouseutils.TreeFileMouseListenerBasic{
	
	// KeyGenPanel logger
	public static Logger logger = Logger.getLogger(TreeFileMouseListenerIni.class); 
	
	// gui elements
	private INItializer currentConfig;
	private ConfigurationManagerPanel confManagerPanel;
	
	public static JOptionHelperExtended dialogHelper = new JOptionHelperExtended(null);

	public TreeFileMouseListenerIni(Component parent) {
		super(parent);
	};
	
	// constructor
	public TreeFileMouseListenerIni(INItializer currentConf, ConfigurationManagerPanel parent, JTree treeIn) {
		currentConfig = currentConf;
		confManagerPanel = parent;
		tree = treeIn;
		tree.setComponentPopupMenu(getPopUpMenu());
		tree.addMouseListener(getMouseListener());
		dialogHelper = new JOptionHelperExtended(parent);
	}
	
	public MouseListener getMouseListener() {
	    return new MouseAdapter() {

	        @Override
	        public void mousePressed(MouseEvent arg0) {
	            if(arg0.getButton() == MouseEvent.BUTTON3){
	            
		            TreePath pathForLocation = tree.getPathForLocation(arg0.getPoint().x, arg0.getPoint().y);
		            if(pathForLocation != null){
		            	selectedNode = (File) pathForLocation.getLastPathComponent();
		            } else{
		            	selectedNode = null;
		            }
		           
		            super.mousePressed(arg0);
	            }
	        }
	    };
	}

	@Override
	public JPopupMenu getPopUpMenu() {
	    JPopupMenu menu = new JPopupMenu();
	    
	    JMenuItem previewFileItem = new JMenuItem(I18n.t("app.preview_selected_configuration"));
	    previewFileItem.setFont(GeneralConfig.DEFAULT_POP_UP_MENUS_FONT);
	    previewFileItem.addActionListener(previewSelected());
	    menu.add(previewFileItem);
	    
	    JMenuItem loadItem = new JMenuItem(I18n.t("app.load_selected_configuration"));
	    loadItem.setFont(GeneralConfig.DEFAULT_POP_UP_MENUS_FONT);
	    loadItem.addActionListener(loadSelectedConfiguration());
	    menu.add(loadItem);
	    
	    JMenuItem sysExplorerItem = new JMenuItem(I18n.t("common.view_in_system_explorer"));
	    sysExplorerItem.setFont(GeneralConfig.DEFAULT_POP_UP_MENUS_FONT);
	    sysExplorerItem.addActionListener(openInSystemExplorer());
	    menu.add(sysExplorerItem);
	    
	    // Implementation inherited From parent
	    JMenuItem addCurrentItem = new JMenuItem(I18n.t("app.add_current_configuration_to_this_list"));
	    addCurrentItem.setFont(GeneralConfig.DEFAULT_POP_UP_MENUS_FONT);
	    addCurrentItem.addActionListener(addCurrentConfig());
	    menu.add(addCurrentItem);
	    
	    JMenuItem importItem = new JMenuItem(I18n.t("app.import_configuration_file_or_directory_conte"));
	    importItem.setFont(GeneralConfig.DEFAULT_POP_UP_MENUS_FONT);
	    importItem.addActionListener(importFilesConfig());
	    menu.add(importItem);

	    JMenuItem importFromScreepTItem = new JMenuItem(I18n.t("app.import_configuration_from_other_installation"));
	    importFromScreepTItem.setFont(GeneralConfig.DEFAULT_POP_UP_MENUS_FONT);
	    importFromScreepTItem.addActionListener((e) -> {
	    	INIfileChoosER.loadDefaultsFromOtherInstallation(true);
	    });
	    menu.add(importFromScreepTItem);
	    
	    JMenuItem exportItem = new JMenuItem(I18n.t("app.export_selected_configurations"));
	    exportItem.setFont(GeneralConfig.DEFAULT_POP_UP_MENUS_FONT);
	    exportItem.addActionListener(exportSelected());
	    menu.add(exportItem);
	    
	    // Implementation inherited From parent
	    JMenuItem deleteItem = new JMenuItem(I18n.t("common.delete_selected_configuration_files"));
	    deleteItem.setFont(GeneralConfig.DEFAULT_POP_UP_MENUS_FONT);
	    deleteItem.addActionListener(getDeleteActionListener());
	    menu.add(deleteItem);
	    
	    // Implementation inherited From parent
	    JMenuItem refreshItem = new JMenuItem(I18n.t("common.refresh_tree"));
	    refreshItem.setFont(GeneralConfig.DEFAULT_POP_UP_MENUS_FONT);
	    refreshItem.addActionListener(refreshListener());
	    menu.add(refreshItem);
	    
	    // Implementation inherited From parent
	    JMenuItem propertiesItem = new JMenuItem(I18n.t("common.file_properties"));
	    propertiesItem.setFont(GeneralConfig.DEFAULT_POP_UP_MENUS_FONT);
	    propertiesItem.addActionListener(propertiesListener());
	    menu.add(propertiesItem);

	    // set menu icons
	    MenuSetter.setIconTextGap(menu, 12);
	    
	    previewFileItem.setIcon(new ImageIcon(IconsPathConfigurator.ICON_LOOK_INFO));
	    loadItem.setIcon(new ImageIcon(IconsPathConfigurator.ICON_LOAD));
	    sysExplorerItem.setIcon(new ImageIcon(IconsPathConfigurator.iconFolderPath));
	    addCurrentItem.setIcon(new ImageIcon(IconsPathConfigurator.ICON_ADD));
	    deleteItem.setIcon(new ImageIcon(IconsPathConfigurator.ICON_DELETE));
	    importFromScreepTItem.setIcon(new ImageIcon(IconsPathConfigurator.ICON_IMPORT_FROM_SCREEPT));
	    importItem.setIcon(new ImageIcon(IconsPathConfigurator.ICON_IMPORT));
	    exportItem.setIcon(new ImageIcon(IconsPathConfigurator.ICON_EXPORT_CONF));
	    refreshItem.setIcon(new ImageIcon(IconsPathConfigurator.ICON_RELOAD_CONF));
	    propertiesItem.setIcon(new ImageIcon(IconsPathConfigurator.ICON_ABOUT));
	    
	    return menu;
	}
	
	private ActionListener previewSelected() {
		 return new ActionListener() {
			
			@Override
			public void actionPerformed(ActionEvent e) {
				if (selectedNode == null) {
					return; // right click on the empty area of the tree
				}
				// update textArea with preview of content
		        confManagerPanel.textArea.setText(I18n.t("cfg.previewing") + " ["+selectedNode.getAbsolutePath()+"]\n\n");
		        FileWorker.appendFileTxtArea(selectedNode, confManagerPanel.textArea, false);
			}
		};
	}
	
	private ActionListener addCurrentConfig() {
		return new ActionListener() {
			
			@Override
			public void actionPerformed(ActionEvent e) {
				
				File currentIniFile = currentConfig.getIniFile().getFile();
				File defaultFolder = new File(GeneralConfig.DEFAULT_INI_FOLDER);
				
				String newName = "";
				newName = new JOptionHelperExtended(parent).askForString(I18n.t("cfg.name_for_configuration"));
				if (newName.trim().equals("")) {
					return;
				}
				
				newName = FileVarious.ensureValidExtension(newName, "ini");
				
				File newFile = FileVarious.uniqueJavaObjFile(new File(defaultFolder.getAbsolutePath() + "/" + newName));
				
				if (FileWorker.copyFile(currentIniFile, newFile, true) == null) {
					dialogHelper.error(I18n.t("crypter.file_not_saved_in") + newFile.getParent(), I18n.t("common.an_error_occurred"));
				}
				
				refreshTree();
			}
		};
	}

	private ActionListener loadSelectedConfiguration() {
		return new ActionListener() {
			
			@Override
			public void actionPerformed(ActionEvent e) {
				
				Object lastSelected = tree.getLastSelectedPathComponent();
				String path = lastSelected == null ? "" : lastSelected.toString();
				
				if (lastSelected != null && path.toLowerCase().endsWith(".ini") && confManagerPanel.confirmLoadingOtherConfig()) {
					loadIni(new File(path));
					MainGUI.updateGuiFromCurrConfig();
				}
			}
		};
	}
	
	private ActionListener importFilesConfig() {
		return new ActionListener() {
			
			@Override
			public void actionPerformed(ActionEvent e) {
				INIfileChoosER.importIniFileOrDir();
				refreshTree();
			}
		};
	}
	
	private ActionListener exportSelected() {
	    return new ActionListener() {

	        @Override
	        public void actionPerformed(ActionEvent arg0) {
	        	
	        	Date now = new Date();
	    		SimpleDateFormat df = new SimpleDateFormat("yyyy_MM_dd_@_HH-mm-ss");
	        	File exportDir = MainGuiGeneralAppStarter.fileDialogHelper.directoWrite(confManagerPanel.parent.getMainFrame());
	        	if(exportDir == null)
	        		return; // to avoid null pointer
	        	exportDir = new File(exportDir.getAbsolutePath()+"/"+df.format(now));
	        	exportDir.mkdirs();
	        	
	            TreePath[] treeSelArr = tree.getSelectionPaths();
            	if(treeSelArr.length!= 0){	        		
		            for(TreePath tp : treeSelArr) {
		            	
	            		String path = tp.getLastPathComponent().toString();
		            	File selectedFile = new File(path);
		            	if(selectedFile.isFile() && selectedFile.exists()) {	
		            		if (FileWorker.copyFileIntoDir(selectedFile, exportDir, false, GeneralConfig.TEMP_DIRECTORY) == null) {
		            			dialogHelper.error(I18n.t("crypter.file_not_saved_in") + exportDir + "\n" + selectedFile.getName(), I18n.t("common.an_error_occurred"));
		            		}
		            	}else {
		            		logger.warn(path + "Not a File or Not existing: out of sync");
		            	}
			        }
	            }
            	GuiUtilsExtended.openInFileSystem(exportDir);
	        }
	    };
	}
	
	/** Deletion never touches the configuration in use: the application runs with it */
	@Override
	public ActionListener getDeleteActionListener() {
		final ActionListener base = super.getDeleteActionListener();
		return new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				TreePath[] selected = tree.getSelectionPaths();
				if (selected != null) {
					for (TreePath path : selected) {
						if (path.getLastPathComponent() instanceof ConfigPool.CurrentConfigFile) {
							dialogHelper.info(I18n.t("cfg.current_cannot_be_deleted"));
							return;
						}
					}
				}
				base.actionPerformed(e);
			}
		};
	}

	// utility methods //
	
	@Override
	public void refreshTree() {
		tree.setModel(ConfigPool.modelFor(currentConfig.getIniFile().getFile()));
		ConfigPool.expandAll(tree);
	}
	
	private void loadIni(File iniFile) {
		try {
			currentConfig.setIniFile(new Wini(iniFile));
			currentConfig.setIniReadFile(new Wini(iniFile));
			currentConfig.readConfigIniFile();
			
			confManagerPanel.lblAvviso.setForeground(gui.commons.frameutils.frame.arch.ToolStyle.BLUE);
			confManagerPanel.lblAvviso.setText(I18n.t("cfg.status_loaded_new"));
			confManagerPanel.config_PATH.setText(currentConfig.getIniFile().getFile().getPath());
			confManagerPanel.textArea.setText("");
			confManagerPanel.textArea.append("chosen: "+iniFile);
			confManagerPanel.textArea.append("\n\n\n### NEW INI CONFIGURATION LOADED ###\n\n -> ");
			confManagerPanel.textArea.append( currentConfig.toStringa());
			confManagerPanel.afterLoad();
	        
		} catch (IOException e) {
			logger.error(e);
		}
	}
	
}
