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
		            	renamed(dialog, errors);
            		}
            	}//END FILE
            	else if(selectedFile.isDirectory()) {
            		if(dialog.yesOrNo("Are you sure to rename folder: '" + selectedFile.getAbsolutePath() + "' and all files/directory in it?")) {
            			defaultVisualizedDir = selectedFile.getAbsolutePath();
		            	errors=FileVarious.upperCaseSubFolder(selectedFile);
		            	renamed(dialog, errors);
            		}	
            	}// END DIRECTORY
            	else {
            		dialog.warn("File does not exist! \nChoose an existing File or Directory ;)", "Cannot do it");
            	}
            }catch(Exception exc) {
				dialog.error("Renaming interrupted by an error.", "Cannot do it");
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
			
			if(!MainGUI.dialogHelper.yesOrNo(dirToMake + " will be created, continue?", "Continue?")) {
				skippedAdvice();
				return;
			}
			
			File givenDir = new File(dirToMake);
			
			if(!FileVarious.isPathRootValid(dirToMake)) {
				dialog.warn(dirToMake, "Invalid Path");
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
			
			if(!askConfirmation("Are you sure to delete all content of [" + selected.getAbsolutePath() + "] ?", null)) {
				skippedAdvice();
				return;
			}
			
			boolean res = FileWorker.deleteDirContentRecursive(selected);
			if (res) {
				dialog.info("Completed, content deleted :)", "Completed, content deleted");
			} else {
				dialog.error("Some error occurred, some files could be still present :(", I18n.t("common.an_error_occurred"));
			} 
		} // else cancelled by user
	}
	
	public static void deleteOnlyFilesInFolder(JFrame parent,INItializer currentConf) {
		JOptionHelperExtended dialog = new JOptionHelperExtended(parent);

		File selected = MainGuiGeneralAppStarter.fileDialogHelper.directoRead(parent, "Delete All directory's content (Files only)");
		if (selected != null) {
			
			if(!askConfirmation("Are you sure to empty all folders contained in [" + selected.getAbsolutePath() + "] ?", null)) {
				skippedAdvice();
				return;
			}
			
			boolean res = FileWorker.emptyDirContentFolderOnly(selected);
			if (res) {
				dialog.info("Completed, folders content deleted :)", "Completed, folders content deleted");
			} else {
				dialog.error("Some error occurred, some files should be still present :(", I18n.t("common.an_error_occurred"));
			} 
		} // else cancelled by user
	}
	
	public static void deleteContentByExtension(JFrame parent,INItializer currentConf) {
		JOptionHelperExtended dialog = new JOptionHelperExtended(parent);

		File selected = MainGuiGeneralAppStarter.fileDialogHelper.directoRead(parent, "Delete directory content by Extension");
		DeleteFilesByExtensionDTO response;
		String notFoundExtensions = "";

		if (selected != null) {
			String deleteExtensionMatch = dialog.askForStringNullable("Specify which extensions you want to delete, separated by a comma (ex. 'jpg, txt, png')", "Specify extensions to delete");
			
			if (deleteExtensionMatch == null) {
				return; // cancelled by user
			}
			if(deleteExtensionMatch.trim().equals("") && !askConfirmation("No extension specified: are you sure to delete all files in [" + selected.getAbsolutePath() + "] ?", null)) {
				skippedAdvice();
				return;
			
			} else if (!deleteExtensionMatch.trim().equals("") && !askConfirmation("Are you sure to delete all matches ["+ deleteExtensionMatch +"] in [" + selected.getAbsolutePath() + "] ?", null)) {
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
			
		} // else cancelled by user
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
			} // else cancelled by user
		} // else cancelled by user
	}
	
	private static void renamed(JOptionHelperExtended dialog, int errors) {
		if (errors == 0) {
			dialog.info(I18n.t("files.renaming_done"));
		} else {
			dialog.warn(I18n.fmt("files.renaming_errors", errors), I18n.t("common.an_error_occurred"));
		}
	}

	private static void skippedAdvice() {
		// cancelled by user: no message needed
	}

	private static void noSelectionAdvice(String title) {
		title = title == null || title.isEmpty() ? "Empty selection" : title;
		MainGUI.dialogHelper.warn(I18n.t("app.nothing_selected_exiting"), title);
	}
	
	/** Files are deleted for good, not sent to the bin: Enter alone answers no */
	private static boolean askConfirmation(String msg, String title) {
		title = title == null || title.isEmpty() ? "Continue?" : title;
		return Boolean.TRUE.equals(MainGUI.dialogHelper.showYNOrNullDialogWarn(msg, title));
	}
}
