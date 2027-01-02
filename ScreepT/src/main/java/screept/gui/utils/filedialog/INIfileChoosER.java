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

import maingUI.AppContext;
import various.common.light.i18n.I18n;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.filechooser.FileNameExtensionFilter;

import org.apache.commons.io.FilenameUtils;
import org.apache.log4j.Logger;
import org.ini4j.Wini;

import gui.commons.dialogutils.ExtensionFileFilter;
import gui.commons.dialogutils.GenericFileChooserDialog;
import gui.commons.dialogutils.JOptionHelperExtended;
import initializer.configs.impl.INItializer;
import main.MainStandAloneUpdater;
import main.om.PropertiesDTO;
import maingUI.MainGUI;
import maingUI.MainGuiGeneralAppStarter;
import resources.GeneralConfig;
import various.common.light.files.FileVarious;
import various.common.light.files.FileWorker;
import various.common.light.files.search.FileNameSearchAdvanced;
import various.common.light.gui.dialogs.msg.JOptionHelper;
import various.common.light.utility.properties.PropertiesManager;

import java.io.File;
import java.io.IOException;
import java.util.List;

public class INIfileChoosER {

	/** Application state; tests may swap it for a fake */
	public static AppContext ctx = AppContext.live();

	// INItializer logger creation		
	static Logger logger = Logger.getLogger(INIfileChoosER.class); 
	
	private static JOptionHelperExtended dialogHelper = new JOptionHelperExtended(ctx.app() != null ? ctx.app().getMainFrame() : null);
	
	/**
	 * Read file INI updating textArea and label
	 * */
	public static void readNloadIniWithTextAreaOutput(INItializer fileINI, JTextArea textA, JLabel lblAvviso) {
		
		final INItializer backupINI = fileINI;
    	GenericFileChooserDialog chooserDialogHelper = new GenericFileChooserDialog(ctx.config());
    	chooserDialogHelper.defaultDirectory = new File("./INI_FILES");
    	File iniRead = chooserDialogHelper.fileRead(ctx.app().getMainFrame(), new FileNameExtensionFilter("Configuration file (.ini)", "ini"));
		
		dialogHelper = new JOptionHelperExtended(ctx.app().getMainFrame());
		
        if (iniRead != null) {
        	String fileExtension = FilenameUtils.getExtension(iniRead.getName());
           
        	if(fileExtension.equalsIgnoreCase("ini")) {
            	if (!loadIniIntoTarget(fileINI, iniRead)) {
            		dialogHelper.error(I18n.fmt("cfg.not_a_configuration", iniRead.getName()));
            		return;
            	}
            	lblAvviso.setText(I18n.t("cfg.status_loaded_new"));
    	    	textA.setText("");
    	    	textA.append("chosen: " + iniRead.getAbsolutePath());
    	    	textA.append("\n\n\n### NEW INI CONFIGURATION LOADED ###\n\n -> ");
    			textA.append( fileINI.toStringa());
    	        
			} else {
				dialogHelper.error(I18n.t("cfg.error_extension")+ backupINI.getIniFile().getFile().getName());
				fileINI = backupINI;
			}
            
        }else {
        	textA.setText("");
	    	textA.append("=> No File selected! ");
	    	textA.append("\n\n\n=> Same INI CONFIGURATION maintained \n\n -> ");
			textA.append( fileINI.toStringa());
		}
    }
	
	/**
	 * Read file INI
	 * */
	public static void readNLoadIniFile(INItializer fileINI, String defDir) {
		
		final INItializer backupINI = fileINI;
		
    	GenericFileChooserDialog chooserDialogHelper = new GenericFileChooserDialog(ctx.config());
    	chooserDialogHelper.defaultDirectory = new File(defDir);
    	File iniRead = chooserDialogHelper.fileRead(ctx.app().getMainFrame(), new FileNameExtensionFilter("Configuration file (.ini)", "ini"));
		
		dialogHelper = new JOptionHelperExtended(ctx.app().getMainFrame());
		
        if (iniRead != null) {
        	String fileExtension = FilenameUtils.getExtension(iniRead.getName());
            if(fileExtension.equalsIgnoreCase("ini")) {
            	if (!loadIniIntoTarget(fileINI, iniRead)) {
            		dialogHelper.error(I18n.fmt("cfg.not_a_configuration", iniRead.getName()));
            		return;
            	}
    	    	logger.debug("chosen: " + iniRead.getAbsolutePath());
    	    	logger.debug("\n\n\n### NEW INI CONFIGURATION LOADED ###\n\n -> "+fileINI.toStringa());
    	    	dialogHelper.info(I18n.t("app.configuration_loaded"));
    	        
			} else {
				dialogHelper.error(I18n.t("cfg.error_extension")+ backupINI.getIniFile().getFile().getName());
			}
            
        }else {
        	logger.debug("=> No File selected! ");
        	logger.debug("\n\n\n=> INI CONFIGURATION maintained \n\n -> ");
		}
    }
	
	/**
	 * Import from other installation directory: search CONFIG.ini and copy to current + copy into INI_FILES
	 * @param fileINI
	 */
	public static boolean loadDefaultsFromOtherInstallation(boolean importCopy) {
		
		GenericFileChooserDialog chooserDialogHelper = new GenericFileChooserDialog(ctx.config());
    	chooserDialogHelper.defaultDirectory = GeneralConfig.USER_DESKTOP_FILE;
    	File sourceFolder = chooserDialogHelper.directoRead(ctx.app().getMainFrame(), I18n.t("cfg.other_installation_folder"));
		
    	if (sourceFolder == null) {
			return false; // cancelled by user
		}
		File defaultIni = new File(GeneralConfig.DEFAULT_INI);
		for (File resourcesFolder : foldersNamed(sourceFolder, defaultIni.getParentFile().getName())) {
			File ini = fileNamed(resourcesFolder, defaultIni.getName());
			if (ini == null) {
				continue;
			}
			if (!MainGuiGeneralAppStarter.dialogHelper.yesOrNo(I18n.fmt("cfg.import_question", ini), I18n.t("app.overwrite_config"))) {
				return false; // cancelled by user
			}
			if (!copyNloadIniAsDefault(ini)) {
				break;
			}
			updateFromExternalGeneralConfig(resourcesFolder.getParentFile());
			importLauncherConfiguration(sourceFolder);
			if (importCopy) {
				keepCopy(ini);
			}
			MainGuiGeneralAppStarter.dialogHelper.info(I18n.fmt("cfg.import_done", ini), I18n.t("app.configuration_loaded"));
			return true;
		}
		MainGuiGeneralAppStarter.dialogHelper.warn(I18n.fmt("msg.import_skipped_invalid", sourceFolder));
		return false;
	}

	/** Among the saved configurations, beside the ones with the same name */
	static void keepCopy(File ini) {
		if (FileWorker.copyFile(ini, new File(GeneralConfig.DEFAULT_INI_FOLDER, ini.getName()), false) != null) {
			logger.info("Configuration imported from another installation: " + ini);
		} else {
			logger.error("Cannot import configuration's copy from " + ini);
		}
	}

	private static void importLauncherConfiguration(File sourceFolder) {
		File launcherIni = new File(GeneralConfig.DEFAULT_LAUNCHER_INI_PATH);
		for (File launcherFolder : foldersNamed(sourceFolder, launcherIni.getParentFile().getName())) {
			File found = fileNamed(launcherFolder, launcherIni.getName());
			if (found != null) {
				try {
					adoptLauncherConfiguration(found, launcherIni);
				} catch (IOException e) {
					logger.error("Can't copy configuration from " + found + " to " + launcherIni.getParentFile(), e);
				}
				return;
			}
		}
	}

	/** The options of another installation, but this one goes on starting its own jar: the one of another version is not here, ScreepT would not start any more */
	public static void adoptLauncherConfiguration(File found, File mine) throws IOException {
		Wini adopted = new Wini(found);
		String jar = mine.isFile() ? new Wini(mine).get(LAUNCHER_APP_OPT, LAUNCHER_JAR) : null;
		if (jar == null) {
			throw new IOException("Which jar to start is not known: " + mine);
		}
		adopted.put(LAUNCHER_APP_OPT, LAUNCHER_JAR, jar);
		FileWorker.saveSafely(mine, adopted::store);
	}

	private static final String LAUNCHER_APP_OPT = "APPLICATION_OPTIONS", LAUNCHER_JAR = "jarToLaunch";

	private static List<File> foldersNamed(File root, String name) {
		return FileNameSearchAdvanced.findOnlyFoldersByMatch(root, name, true, true, false, false, Long.MAX_VALUE);
	}

	private static File fileNamed(File folder, String name) {
		List<File> found = FileNameSearchAdvanced.findOnlyFilesByMatch(folder, name, true, true, false, false, Long.MAX_VALUE);
		return found.isEmpty() ? null : found.get(0);
	}
	
	public static boolean loadIniIntoTarget(INItializer fileINI, File iniRead) {
		try {
			Wini read = new Wini(iniRead);
			if (!read.containsKey(INItializer.GEN_OPT) && !read.containsKey(INItializer.GUI_OPT) && !read.containsKey(INItializer.TEXT_EDITOR_OPT)) {
				logger.error("Not a configuration of ScreepT: " + iniRead); // every option would go back to its default
				return false;
			}
			fileINI.setIniFile(read);
			fileINI.setIniReadFile(new Wini(iniRead));
			fileINI.readConfigIniFile();
			
			logger.info(iniRead + " -> configuration loaded!");
			return true;
		} catch (Exception e) {
			logger.error("Cannot load ini file: " + iniRead);
			return false;
		}
	}

	public static boolean loadIniAsDefault(File iniRead) {
		try {
			ctx.config().setIniFile(new Wini(iniRead));
			ctx.config().setIniReadFile(new Wini(iniRead));
			ctx.config().readConfigIniFile();
			MainGUI.updateGuiFromCurrConfig();
		
			logger.info(iniRead + " -> configuration loaded!");
			return true;
		} catch (Exception e) {
			logger.error("Cannot load ini file: " + iniRead);
			return false;
		}
	}
        
	public static boolean copyNloadIniAsDefault(INItializer iniFileToLoad) {
		try {
			FileWorker.copyAndReplace(iniFileToLoad.getIniFile().getFile(), ctx.config().getIniFile().getFile());
			ctx.config().readConfigIniFile();
			MainGUI.updateGuiFromCurrConfig();
			
			logger.info(iniFileToLoad.getIniFile().getFile() + " -> configuration copied and loaded as default!");
		} catch (IOException e) {
			logger.error("Cannot load external ini file: " + iniFileToLoad.getIniFile().getFile(), e);
			return false;
		}
		
		return true;
	}

	public static boolean copyNloadIniAsDefault(File iniFileToLoad) {
		try {
			String defaultIniPath = ctx.config().getIniFile().getFile().getAbsolutePath();
			
			FileWorker.copyAndReplace(iniFileToLoad, ctx.config().getIniFile().getFile());
			ctx.config().setIniFile(new Wini(new File(defaultIniPath)));
			ctx.config().setIniReadFile(new Wini(new File(defaultIniPath)));
			ctx.config().readConfigIniFile();
			MainGUI.updateGuiFromCurrConfig();
		
			logger.info(iniFileToLoad + " -> configuration copied and loaded as default!");
		} catch (Exception e) {
			logger.error("Cannot load external ini file: " + iniFileToLoad, e);
			return false;
		}
		
		return true;
	}
	
	/**
	 * Export file INI updating label (use null for label if you don't want to use it)
	 */
    public static void exportIniFile(INItializer fileINI, JLabel lblAvviso) {
    	GenericFileChooserDialog chooserDialogHelper = new GenericFileChooserDialog(ctx.config());
    	File selectedFile = chooserDialogHelper.fileWrite(ctx.app().getMainFrame(), "Config_Export.ini", new File("./INI_FILES"), new ExtensionFileFilter[] {new ExtensionFileFilter(new String[] {"ini"}, "Configuration file (.ini)")});
		dialogHelper = new JOptionHelperExtended(ctx.app().getMainFrame());
        if (selectedFile != null) {
            try {
            	selectedFile = FileVarious.withExtension(selectedFile, ".ini");
            	boolean write = true;
            	if (selectedFile.exists()) {
            		write = dialogHelper.yesOrNo(I18n.t("cfg.file_2") + selectedFile.getName() + " " + I18n.t("cfg.export_file_exists"));
            	}
            	if (write) {
            		// the file in use is copied as it is on disk: the configuration in memory is not touched
            		FileWorker.copyAndReplace(fileINI.getIniFile().getFile(), selectedFile);
            		dialogHelper.info(I18n.t("cfg.file_2") + selectedFile.getName() + " " + I18n.t("cfg.export_file_created"));
            		if (lblAvviso != null) lblAvviso.setText(I18n.t("cfg.status_exported"));
            	}
			} catch (IOException e) {
				logger.error("Configuration not exported to " + selectedFile, e);
				dialogHelper.error(I18n.fmt("msg.directory_not_exported", e.getMessage()), I18n.t("common.an_error_occurred"));
			}
        }
    }

    /** The proxy is the only choice of the user in that file; a version without it leaves the one of here */
    public static void adoptProxy(File other, String mine) {
    	PropertiesDTO taken = MainStandAloneUpdater.getPropertiesToKeep(new PropertiesManager(other.getPath()));
    	if (taken.proxyConfString != null && !taken.proxyConfString.isEmpty()) {
    		MainStandAloneUpdater.restorePropertiesToKeep(taken, mine);
    	}
    }

    public static void updateFromExternalGeneralConfig(File generalConfigRootSearch) {
    	
    	List<File> matchedGeneralConf = FileNameSearchAdvanced.findOnlyFilesByMatch(generalConfigRootSearch, GeneralConfig.resourcesMappingDefPath, true, true, false, false, Long.MAX_VALUE);
    	
    	if (!matchedGeneralConf.isEmpty()) {
    		
    		try {
    			adoptProxy(matchedGeneralConf.get(0), GeneralConfig.resourcesMappingDefPath);
    			GeneralConfig.reloadProperties();
    			logger.info("General config file imported and reloaded from " + matchedGeneralConf.get(0));
    		} catch (Exception e) {
    			logger.error("Cannot import general config file from " + matchedGeneralConf.get(0));
    		}
    	} else {
    		logger.warn(GeneralConfig.resourcesMappingDefPath +	" not found into given root: " + generalConfigRootSearch);
    	}
    }

    public static void copyGeneralConfig(File generalConfigRootSearch) {
    	
		List<File> matchedGeneralConf = FileNameSearchAdvanced.findOnlyFilesByMatch(generalConfigRootSearch, GeneralConfig.resourcesMappingDefPath, true, true, false, false, Long.MAX_VALUE);
		
		if (!matchedGeneralConf.isEmpty()) {
			
			try {
				FileWorker.copyAndReplace(matchedGeneralConf.get(0), new File(GeneralConfig.resourcesMappingDefPath));
				GeneralConfig.reloadProperties();
				logger.info("General config file imported and reloaded from " + matchedGeneralConf.get(0));
			} catch (IOException e) {
				logger.error("Cannot import general config file from " + matchedGeneralConf.get(0));
			}
		} else {
			logger.warn(GeneralConfig.resourcesMappingDefPath +	" not found into given root: " + generalConfigRootSearch);
		}
		
    }

	public static void importIniFileOrDir() {
		File selectedImportDir = MainGuiGeneralAppStarter.fileDialogHelper.fileAndDirRead(ctx.app().getMainFrame());
		if (selectedImportDir!=null && selectedImportDir.isDirectory()) {
			try {
				if (FileWorker.copyDirectoryContents(selectedImportDir, new File(GeneralConfig.DEFAULT_INI_FOLDER), false, "ini") == 0) {
					MainGuiGeneralAppStarter.dialogHelper.warn(I18n.fmt("msg.import_skipped_invalid", selectedImportDir));
					return;
				}
				MainGuiGeneralAppStarter.dialogHelper.info(I18n.fmt("msg.directory_added_to_configs", selectedImportDir.getName(), GeneralConfig.DEFAULT_INI_FOLDER), I18n.t("msg.directory_added_title"));
				logger.debug("Directory :" + selectedImportDir.getName() + " added to the configurations -> " + GeneralConfig.DEFAULT_INI_FOLDER);
			} catch (IOException e1) {
				MainGuiGeneralAppStarter.dialogHelper.error(I18n.fmt("msg.directory_not_imported", GeneralConfig.DEFAULT_INI_FOLDER),	I18n.t("common.an_error_occurred"));
				logger.error("Directory not imported, some error occurred :( ");
			} 
		}else if(selectedImportDir!=null && selectedImportDir.isFile() && selectedImportDir.getName().toLowerCase().endsWith(".ini")) {
			// a configuration with the same name stays, as when a whole folder is imported
			if (FileWorker.copyFile(selectedImportDir, new File(GeneralConfig.DEFAULT_INI_FOLDER, selectedImportDir.getName()), false) != null) {
				logger.debug("File :" + selectedImportDir.getName() + " added to the configurations -> " + GeneralConfig.DEFAULT_INI_FOLDER);
			} else {
				MainGuiGeneralAppStarter.dialogHelper.error(I18n.t("msg.import_error"), I18n.t("common.an_error_occurred"));
			}
		}
	}

	/** After a save: an error message when the file could not be written. @return true if it is on disk */
	public static boolean checkStored(INItializer configuration, JOptionHelper dialogs) {
		if (!configuration.isStored()) {
			dialogs.error(I18n.fmt("msg.file_not_saved_in", configuration.getIniFile().getFile().getAbsolutePath()), I18n.t("common.an_error_occurred"));
		}
		return configuration.isStored();
	}

	public static boolean saveCurrentConf(INItializer configuration, JFrame parent) {
		JOptionHelperExtended dialogHelper = new JOptionHelperExtended(parent);
		if(dialogHelper.yesOrNo(I18n.t("app.are_you_sure_to_overwrite_current"), "Overwrite current Config?")) {
			configuration.writeCurrentConfigIniFile();
			if (!checkStored(configuration, dialogHelper)) {
				return false;
			}
			dialogHelper.info(configuration.getIniFile().getFile().getAbsolutePath() + " -> Saved", "Configuration saved");
			return true;
		}
		return false; 
	}

}
