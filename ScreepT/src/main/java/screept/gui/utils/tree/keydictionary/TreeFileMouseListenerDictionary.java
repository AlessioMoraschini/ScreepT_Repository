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
package screept.gui.utils.tree.keydictionary;

import various.common.light.i18n.I18n;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JTextArea;
import javax.swing.JTree;
import javax.swing.tree.TreePath;

import org.apache.commons.io.FilenameUtils;
import org.apache.log4j.Logger;

import gui.commons.dialogutils.NativeFileChooser;
import gui.commons.dialogutils.JOptionHelperExtended;
import initializer.configs.impl.INItializer;
import resources.GeneralConfig;
import resources.IconsPathConfigurator;
import screept.gui.frames.KeyDictionaryFrame;
import screept.gui.frames.KeyGenFrame;
import various.common.light.files.FileWorker;
import various.common.light.gui.MenuSetter;
import various.common.light.gui.UpdateProgressPanel;
import various.common.light.utility.manipulation.ConversionUtils;

public class TreeFileMouseListenerDictionary {
	
	// KeyGenPanel logger
	static Logger logger = Logger.getLogger(TreeFileMouseListenerDictionary.class); 
	
	// gui elements
	private JTree tree;
	private File selectedNode;
	private JTextArea TEXT_LOG = new JTextArea();
	private INItializer currentConfig;
	
	private JOptionHelperExtended dialogHelper;
	
	// object that display wait dialog
	private volatile UpdateProgressPanel progUpdater;

	// constructor
	public TreeFileMouseListenerDictionary(INItializer currentConf, JFrame parent, JTree treeIn, JTextArea log, JTextArea mainTxtArea) {
		currentConfig = currentConf;
		TEXT_LOG = log;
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

	            }
	            super.mousePressed(arg0);
	        }
	    };
	}

	private JPopupMenu getPopUpMenu() {
	    JPopupMenu menu = new JPopupMenu();
	    
	    JMenuItem itemReadKey = new JMenuItem(I18n.t("app.read_image_details"));
	    itemReadKey.setFont(GeneralConfig.DEFAULT_POP_UP_MENUS_FONT);
	    itemReadKey.addActionListener(getInfoActionListener());
	    menu.add(itemReadKey);
	    
	    JMenuItem itemAddKey = new JMenuItem(I18n.t("app.add_key_image_to_dictionary"));
	    itemAddKey.setFont(GeneralConfig.DEFAULT_POP_UP_MENUS_FONT);
	    itemAddKey.addActionListener(addKeyActionListener());
	    menu.add(itemAddKey);
	    
	    JMenuItem itemExport = new JMenuItem(I18n.t("app.export_selected_key_images"));
	    itemExport.setFont(GeneralConfig.DEFAULT_POP_UP_MENUS_FONT);
	    itemExport.addActionListener(exportKeyActionListener());
	    menu.add(itemExport);
	    
	    JMenuItem itemDelete = new JMenuItem(I18n.t("app.delete_selected_key_images"));
	    itemDelete.setFont(GeneralConfig.DEFAULT_POP_UP_MENUS_FONT);
	    itemDelete.addActionListener(getDeleteActionListener());
	    menu.add(itemDelete);

	    // set menu icons
	    MenuSetter.setIconTextGap(menu, 12);
	    
	    itemReadKey.setIcon(new ImageIcon(IconsPathConfigurator.ICON_LOOK_INFO));
	    itemAddKey.setIcon(new ImageIcon(IconsPathConfigurator.ICON_IMPORT));
	    itemExport.setIcon(new ImageIcon(IconsPathConfigurator.ICON_EXPORT_CONF));
	    itemDelete.setIcon(new ImageIcon(IconsPathConfigurator.ICON_DELETE));
	    
	    return menu;
	}

	private ActionListener getInfoActionListener() {
	    return new ActionListener() {

	        @Override
	        public void actionPerformed(ActionEvent arg0) {
	            if(selectedNode != null){
					File thisFile = (File)tree.getLastSelectedPathComponent();
					try {
						BufferedImage img = ImageIO.read(thisFile);
						if(img == null ) {
							throw new IOException();
						}
						String msg = "\n\n### Image values ###\n\n Width: "+img.getWidth()+" Px\n Height: "+img.getHeight()+" Px\n\n=> File Size: "
									+ConversionUtils.coolFileSize(thisFile)+"\n\n => ImgType: "+img.toString();
						logger.debug(msg);
						TEXT_LOG.setText(msg);
					} catch (IOException e1) {
						String msg = I18n.t("msg.error_reading_image");
						logger.debug(msg);
						TEXT_LOG.setText(msg);
					}
	            }
	        }
	    };
	}

	private ActionListener getDeleteActionListener() {
	    return new ActionListener() {

	        @Override
	        public void actionPerformed(ActionEvent arg0) {

	            TreePath[] treeSelArr = tree.getSelectionPaths();
            	if(treeSelArr != null && dialogHelper.confirmDelete(I18n.fmt("msg.key_image_delete_question", treeSelArr.length), I18n.t("msg.delete_title"))){	        		
		            java.util.List<File> files = new java.util.ArrayList<File>();
		            for(TreePath tp : treeSelArr) {
//		            	String path = tp.toString().replaceAll("\\]| |\\[|", "").replaceAll(",", File.separator);
		            	String path = tp.getLastPathComponent().toString();
		            	File selectedFile = new File(path);
						if (selectedFile.isFile()) {
							files.add(selectedFile);
						}		        		
			        }
		            java.util.List<String> notDeleted = KeyDictionaryFrame.deleteKeys(files);
		            if (!notDeleted.isEmpty()) {
		            	String failed = I18n.fmt("diskusage.not_deleted", String.join(", ", notDeleted));
		            	TEXT_LOG.setText(failed);
		            	dialogHelper.warn(failed);
		            	return;
		            }
		            String msg = I18n.t("msg.files_deleted");
	            	logger.debug(msg+Arrays.toString(treeSelArr));
	            	TEXT_LOG.setText("\n\n ### Completed ###\n\n  "+msg);

	            }else {
	            	String msg = I18n.t("msg.skipped_by_user");
	            	// cancelled by user: no message needed
			    	logger.debug(msg);
	            }

	        }
	    };
	}
	
	private ActionListener addKeyActionListener() {
		return new ActionListener() {

	        @Override
	        public void actionPerformed(ActionEvent arg0) {

				// show input dialog to select the file(gives null in case of no file selected)
				File selected = fileRead(TEXT_LOG);
				if (selected!=null) {
					if (FileWorker.copyFile(selected, new File(KeyGenFrame.KEY_DICTIONARY + selected.getName()),currentConfig.getFileOpt().isFlagOverwrite()) != null) {
						dialogHelper.info(I18n.fmt("msg.file_saved_in", KeyGenFrame.KEY_DICTIONARY), I18n.t("msg.file_added_to_dictionary"));
						logger.debug("File :" + selected.getName() + " added in the dictionary -> " + KeyGenFrame.KEY_DICTIONARY);
					} else {
						dialogHelper.error(I18n.fmt("msg.file_not_saved_in", KeyGenFrame.KEY_DICTIONARY), I18n.t("common.an_error_occurred"));
						logger.error("File not saved, some error occurred :( ");
					}
				}

	        }
	    };
	}
	
	private ActionListener exportKeyActionListener() {
		return new ActionListener() {

	        @Override
	        public void actionPerformed(ActionEvent arg0) {

	        	// show input dialog to select the file(gives null in case of no file selected)
				File selected = directoWrite(TEXT_LOG);
	        	
	        	new Thread(new Runnable() {
					
					@Override
					public void run() {
						
			    		if (selected!= null) {
								
							if (!selected.exists()) {
								selected.mkdirs();
							}
							TreePath[] treeSelArr = tree.getSelectionPaths();
							int i = 0, exported = 0;
							StringBuilder failed = new StringBuilder();
							if (treeSelArr != null && treeSelArr.length != 0) {
								try {
									progUpdater = new UpdateProgressPanel(false);
									progUpdater.getPb().setValue(5);
									for (TreePath tp : treeSelArr) {
										i++;
										progUpdater.getPb().setValue((int)((float)i/(float)treeSelArr.length));
										
										String path = tp.getLastPathComponent().toString();
										File selectedFile = new File(path);
										if (selectedFile.isFile() && ++exported > 0 && FileWorker.copyFile(selectedFile, new File(selected, selectedFile.getName()), false) == null) {
											failed.append('\n').append(selectedFile.getName());
										}
									}
									UpdateProgressPanel.forceDisposeSafe(progUpdater); // or it stays over the message
									if (failed.length() > 0) {
										dialogHelper.error(I18n.t("crypter.file_not_saved_in") + selected + failed, I18n.t("common.an_error_occurred"));
										return;
									}
									if (exported == 0) { // only folders selected
										dialogHelper.warn(I18n.fmt("msg.directory_not_exported", "0 png"));
										return;
									}
									String msg = I18n.t("msg.files_exported");
									logger.debug(msg + Arrays.toString(treeSelArr));
									TEXT_LOG.setText("\n\n ### Completed ###\n\n  " + msg);
									dialogHelper.info(msg, I18n.t("msg.files_exported"));
								
								} catch (Exception e) {
									logger.error("There was an Exception", e);
								} finally {
									UpdateProgressPanel.forceDisposeSafe(progUpdater);
								}

							} else {
								dialogHelper.warn(I18n.fmt("msg.directory_not_exported", "0 png")); // nothing selected
							}
						}
					}
				}).start();
	        }
	    };
	}
	
	/**
	 * this method select a file from the user (only png files),if nothing is selected returns null
	 */
	private File fileRead(JComponent parent) {

		
		JFileChooser fileChooser = new NativeFileChooser();		
		fileChooser.setDialogTitle("Load .png File");
		File correctFile = null;
		
		int returnVal = fileChooser.showOpenDialog(parent);
        if (returnVal == JFileChooser.APPROVE_OPTION) {
            
        	File selectedFile = fileChooser.getSelectedFile();
        	String givenExtension = FilenameUtils.getExtension(selectedFile.getName());
        	
        	if(selectedFile==null || !givenExtension.equalsIgnoreCase("png")) {
        		dialogHelper.error(I18n.t("app.please_select_a_valid_png_file"), "Wrong File format");
        	}else {
        		correctFile = selectedFile;

        	}
        }else {
        	// cancelled by user: no message needed
        }
        
        return correctFile;
	}
	
	/**
	 * this method select a directory from the user (only directories)to write a copy of current
	 * dictionary, if nothing is selected returns null
	 */
	private File directoWrite(JComponent parent) {

		
		JFileChooser fileChooser = new NativeFileChooser();
		fileChooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		fileChooser.setCurrentDirectory(new File(currentConfig.getFileOpt().getLastDstFolderPath()));		
		File correctFile = null;
		
		int returnVal = fileChooser.showSaveDialog(parent);
        if (returnVal == JFileChooser.APPROVE_OPTION) {
            
        	File selectedFile = fileChooser.getSelectedFile();
        	if(selectedFile==null||!selectedFile.isDirectory()) {
        		dialogHelper.error(I18n.t("common.please_select_a_directory"), "Select a directory, please");
        	}else {
        		correctFile = selectedFile;
        		currentConfig.getFileOpt().setLastDstFolderPath(correctFile.getAbsolutePath());
        	}
        }else {
        	// cancelled by user: no message needed
        }
        return correctFile;
	}
	
}
