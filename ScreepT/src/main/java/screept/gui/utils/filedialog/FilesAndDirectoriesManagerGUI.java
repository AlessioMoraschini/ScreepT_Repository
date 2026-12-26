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
import java.awt.Component;
import java.io.File;
import java.io.IOException;

import javax.swing.JFileChooser;
import javax.swing.JFrame;

import org.apache.log4j.Logger;

import gui.commons.dialogutils.NativeFileChooser;
import gui.commons.dialogutils.JOptionHelperExtended;
import initializer.configs.impl.INItializer;
import maingUI.MainGUI;
import maingUI.MainGuiGeneralAppStarter;
import various.common.light.files.FileVarious;
import various.common.light.files.FileWorker;
import various.common.light.files.om.DeleteFilesByExtensionDTO;

public class FilesAndDirectoriesManagerGUI {
	
	// KeyGenPanel logger
	static Logger logger = Logger.getLogger(FilesAndDirectoriesManagerGUI.class); 
			
	public static String renameFirstLetterDirNames(Component parent, String defaultVisualizedDir) {
		JOptionHelperExtended dialog = new JOptionHelperExtended(parent);

		int errors=0;
		File selectedFile;
		JFileChooser fileChooser = new NativeFileChooser();
		fileChooser.setDialogTitle("Select source dir/file to make uppercase");
		fileChooser.setCurrentDirectory(new File(defaultVisualizedDir));
		fileChooser.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
		int returnVal = fileChooser.showOpenDialog(parent);
		if (returnVal == JFileChooser.APPROVE_OPTION && fileChooser.getSelectedFile()!=null) {
            try {
            	selectedFile = fileChooser.getSelectedFile();
            	if(selectedFile.isFile()) {
            		if(dialog.yesOrNo("Are you sure to rename file: '"+selectedFile.getName()+ "'?")) {
            			defaultVisualizedDir = selectedFile.getParentFile().getAbsolutePath();
		            	errors=FileVarious.upperCaseSubFolder(selectedFile);
		            	dialog.info("Renaming completed! \n\nCompleted with: "+errors+" Errors.", (String)null);
            		}
            	}//END FILE
            	else if(selectedFile.isDirectory()) {
            		if(dialog.yesOrNo("Are you sure to rename folder: '" + selectedFile.getName() + "' and all files/directory in it?")) {
            			defaultVisualizedDir = selectedFile.getAbsolutePath();
		            	errors=FileVarious.upperCaseSubFolder(selectedFile);
		            	dialog.info("Renaming completed! \n\nCompleted with: "+errors+" Errors.", (String)null);
            		}	
            	}// END DIRECTORY
            	if(!selectedFile.exists()) {
            		dialog.warn("File does not exist! \nChoose an existing File or Directory ;)", "Error Executin' requested Action");
            	}
            }catch(Exception exc) {
				dialog.error("Renaming cancelled! \n An error occurred.", "Error Executin' requested Action");
				logger.error("Exception happened!", exc);
            }
		}else {
			skippedAdvice();
		}
		
		return defaultVisualizedDir;
	}
	
	public static void makeDirsFromPath(JFrame parent,INItializer currentConf) {
		JOptionHelperExtended dialog = new JOptionHelperExtended(parent);

		String dirToMake = dialog.askForStringNullable("Insert the complete Path of the directories to create (accepted separators=['\\','/'])", "specify path for folder to create");
		if(dirToMake == null) {
			return;
			
		}else if (!dirToMake.equals("")) {
			
			if(!askConfirmation(dirToMake + " will be created, continue?", null)) {
				skippedAdvice();
				return;
			}
			
			File givenDir = new File(dirToMake);
			
			if(!FileVarious.isPathRootValid(dirToMake)) {
				return;
			}
			
			boolean res = givenDir.mkdirs();
			if (res) {
				dialog.info("Completed, Directories created!", "Directories created!");
			} else {
				dialog.error("Some error occurred creating folders :(", I18n.t("common.an_error_occurred"));
			} 
		}else {
			noSelectionAdvice("Invalid Path");
		}
	}
	
	public static void deleteAllContent(JFrame parent,INItializer currentConf) {
		JOptionHelperExtended dialog = new JOptionHelperExtended(parent);

		File selected = MainGuiGeneralAppStarter.fileDialogHelper.directoRead(parent, "Delete All content of directory");
		if (selected!=null) {
			
			if(!askConfirmation("Are you sure to delete all content of [" + selected.getName() + "] ?", null)) {
				skippedAdvice();
				return;
			}
			
			boolean res = FileWorker.deleteDirContentRecursive(selected);
			if (res) {
				dialog.info("Completed, content deleted :)", "Completed, content deleted");
			} else {
				dialog.error("Some error occurred, some files could be still present :(", I18n.t("common.an_error_occurred"));
			} 
		}else {
			noSelectionAdvice(null);
		}
	}
	
	public static void deleteOnlyFilesInFolder(JFrame parent,INItializer currentConf) {
		JOptionHelperExtended dialog = new JOptionHelperExtended(parent);

		File selected = MainGuiGeneralAppStarter.fileDialogHelper.directoRead(parent, "Delete All directory's content (Files only)");
		if (selected != null) {
			
			if(!askConfirmation("Are you sure to empty all folders contained in [" + selected.getName() + "] ?", null)) {
				skippedAdvice();
				return;
			}
			
			boolean res = FileWorker.emptyDirContentFolderOnly(selected);
			if (res) {
				dialog.info("Completed, folders content deleted :)", "Completed, folders content deleted");
			} else {
				dialog.error("Some error occurred, some files should be still present :(", I18n.t("common.an_error_occurred"));
			} 
		}else {
			noSelectionAdvice(null);
		}
	}
	
	public static void deleteContentByExtension(JFrame parent,INItializer currentConf) {
		JOptionHelperExtended dialog = new JOptionHelperExtended(parent);

		File selected = MainGuiGeneralAppStarter.fileDialogHelper.directoRead(parent, "Delete directory content by Extension");
		DeleteFilesByExtensionDTO response;
		String notFoundExtensions = "";

		if (selected != null) {
			String deleteExtensionMatch = dialog.askForStringNullable("Specify wich extensions you want to delete, separated by a comma (ex. 'jpg, txt, png')", "Specify extensions to delete");
			
			if (deleteExtensionMatch == null) {
				return; // cancelled by user
			}
			if(deleteExtensionMatch.trim().equals("") && !askConfirmation("No extension specified: are you sure to delete all files in [" + selected.getName() + "] ?", null)) {
				skippedAdvice();
				return;
			
			} else if (!deleteExtensionMatch.trim().equals("") && !askConfirmation("Are you sure to delete all matches ["+ deleteExtensionMatch +"] in [" + selected.getName() + "] ?", null)) {
				skippedAdvice();
				return;
			}

			response = FileWorker.emptyDirContentByExt(selected, deleteExtensionMatch);
			
			if (response.getNotFoundExtensionResult().size() != 0) {
				notFoundExtensions = " These extensions have 0 matches: " + response.getNotFoundExtensionResult();
			}
			if (response.isEsit() && !response.isNothingFound()) {
				dialog.info("Completed, folders content deleted :)" + notFoundExtensions, "Completed, folders content deleted");
			} else if(response.isNothingFound()){
				dialog.warn("Nothing found!" + notFoundExtensions, "Nothing found!");
			} else {
				dialog.error("Some error occurred, some files could be still present :(" + notFoundExtensions, I18n.t("common.an_error_occurred"));
			}
			
		}else {
			noSelectionAdvice(null);
		}
	}
	
	public static void copyDirStructure(JFrame parent,INItializer currentConf) {

		File selected = MainGuiGeneralAppStarter.fileDialogHelper.directoRead(parent, "Copy Directory structure");
		if (selected != null) {
			File destination = MainGuiGeneralAppStarter.fileDialogHelper.directoWrite(parent);
			if (destination != null) {
				boolean res = false;
				try {
					res = FileWorker.copyDirStructure(selected, destination, true);
				} catch (IOException e) {
					logger.error(e);
					MainGUI.dialogHelper.error(I18n.t("msg.dest_inside_source"),
							I18n.t("msg.dest_inside_source_title"));
					return;
				}
				if (res) {
					MainGUI.dialogHelper.info(I18n.t("msg.folders_copied"),
							I18n.t("msg.folders_copied_title"));
				} else {
					MainGUI.dialogHelper.warn(I18n.t("msg.some_folders_missing"),
							I18n.t("common.an_error_occurred"));
				} 
			}else {
				noSelectionAdvice("Destination directory missing");
			}
		}else {
			noSelectionAdvice("Source selection is empty");
		}
	}
	
	private static void skippedAdvice() {
		// cancelled by user: no message needed
	}

	private static void noSelectionAdvice(String title) {
		title = title == null || title.isEmpty() ? "Empty selection" : title;
		MainGUI.dialogHelper.warn(I18n.t("app.nothing_selected_exiting"), title);
	}
	
	private static boolean askConfirmation(String msg, String title) {
		title = title == null || title.isEmpty() ? "Continue?" : title;
		return MainGUI.dialogHelper.yesOrNo(msg, title);
	}
}
