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
package screept.launcher.utils;

import java.io.File;
import java.io.IOException;

import org.apache.log4j.Level;
import org.apache.log4j.Logger;
import org.ini4j.InvalidFileFormatException;
import org.ini4j.Wini;

import screept.launcher.gui.utils.LauncherLoggerUtils;
import various.common.light.files.FileWorker;
import various.common.light.utility.string.StringWorker;

public class IniFileManager {
	
	// ConfigurationManager logger
	static Logger logger = Logger.getLogger(IniFileManager.class); 
	
	// INI SECTIONS
	public static final String INI_JVM_OPT = "JVM_OPTIONS";
	public static final String INI_APP_OPT = "APPLICATION_OPTIONS";
	
	// INI FIELDS
	public boolean viewShellAfterStart = false;
	public String DEFAULT_INI_PATH = "Launcher_Configuration.ini"; 
	
	public String preferredJvmVersionIfNotSpecified = "1.8"; // default selected if no user preferred is specified
	public String preferredJvm = "";
	public String manualPathJvm = "";
	public static String MIN_JRE_VERSION = "1.8"; // default included MIN
	/** Newest Java (excluded) this ScreepT supports: an older limit written in a launcher ini by previous versions (12) is ignored */
	public static final String SUPPORTED_MAX_JRE_VERSION = "22";
	public static String MAX_JRE_VERSION = "22"; // default excluded MAX
	public static String MAX_JRE_VERSION_FULL_COMPATIBILITY = "22"; // default excluded MAX
	public String GUI_SCALE_ARG_VALUE = "1";
	/** Default maximum memory of ScreepT, in MB (1.5 GB) */
	public static final long DEFAULT_MAX_MEMORY_MB = 1536;
	/** Default initial heap, in MB: the JVM grows the heap as needed, so a low start saves memory at launch */
	public static final long DEFAULT_INITIAL_MEMORY_MB = 48;
	/** The default up to 0.9.128, see migrateInitialMemory */
	private static final long OLD_INITIAL_MEMORY_MB = 128;
	/** Default thread stack size, in MB (per thread: a small value is enough for ScreepT, see ROADMAP) */
	public static final int DEFAULT_JVM_STACK_MB = 6;
	/** Default garbage collector: one flag, or "" for the JVM default */
	public static final String DEFAULT_JVM_GC = "-XX:+UseG1GC";
	public String JVM_MEMORY_OPTIONS = "-Xmx" + DEFAULT_MAX_MEMORY_MB + "m -Xms" + DEFAULT_INITIAL_MEMORY_MB + "m"; // default memory options
	public String JVM_STACK_SIZE = " -Xss" + DEFAULT_JVM_STACK_MB + "m"; // default stack size
	public String JVM_GC_OPTIONS = DEFAULT_JVM_GC; // garbage collector flag
	// main application path default
	public String MAIN_JAR_FILE = "MainAppToLaunch.jar";
	
	public Level logLevel = Level.INFO;
	
	public boolean showInstallOptions = true;
	public boolean hideNStartDirect = false;
	/** Set (once per run) when the application asked to see the launcher at this start only: see flagShowLauncherOnce */
	public static boolean showLauncherOnce = false;
	
	public Wini iniConfigFile;
	
	public IniFileManager(String INI_PATH) {
		// INIt for null safe
		iniConfigFile = new Wini();
		DEFAULT_INI_PATH = INI_PATH;
	}

	/** The jar a start would launch, read without loading (or migrating) the rest of the configuration */
	public String configuredJar() {
		try {
			String jar = new Wini(new File(DEFAULT_INI_PATH)).get(INI_APP_OPT, "jarToLaunch");
			return jar != null ? jar : MAIN_JAR_FILE;
		} catch (IOException e) {
			return MAIN_JAR_FILE;
		}
	}

	/** Changes only the jar to launch, in the file: to be called before it is loaded */
	public void setConfiguredJar(String jar) throws IOException {
		Wini ini = new Wini(new File(DEFAULT_INI_PATH));
		ini.put(INI_APP_OPT, "jarToLaunch", jar);
		FileWorker.saveSafely(ini.getFile(), ini::store);
	}

	private static String atLeastSupportedMax(String fromIni) {
		try {
			return StringWorker.compareVersions(fromIni, SUPPORTED_MAX_JRE_VERSION) < 0 ? SUPPORTED_MAX_JRE_VERSION : fromIni;
		} catch (RuntimeException e) {
			return SUPPORTED_MAX_JRE_VERSION;
		}
	}

	// read configuration from ini file with null-value check
	public void initFromINIFile(){
		try {
			logger.info("Loading INI launcher_configuration file...");
			
			iniConfigFile = new Wini(new File(DEFAULT_INI_PATH));
			
			// JVM OPTIONS WITH NULL CHECK
			String MAX_JVERSION_INI = iniConfigFile.get(INI_JVM_OPT, "maxJvmVersion");
			MAX_JRE_VERSION = (MAX_JVERSION_INI != null)? MAX_JVERSION_INI : MAX_JRE_VERSION;
			String MAX_JVERSION_FULL_COMP_INI = iniConfigFile.get(INI_JVM_OPT, "maxJvmVersionFullCompatibility");
			MAX_JRE_VERSION_FULL_COMPATIBILITY = (MAX_JVERSION_FULL_COMP_INI != null)? MAX_JVERSION_FULL_COMP_INI : MAX_JRE_VERSION_FULL_COMPATIBILITY;
			MAX_JRE_VERSION = atLeastSupportedMax(MAX_JRE_VERSION);
			MAX_JRE_VERSION_FULL_COMPATIBILITY = atLeastSupportedMax(MAX_JRE_VERSION_FULL_COMPATIBILITY);
			String MIN_JVERSION_INI = iniConfigFile.get(INI_JVM_OPT, "minJvmVersion");
			MIN_JRE_VERSION = (MIN_JVERSION_INI != null)? MIN_JVERSION_INI : MIN_JRE_VERSION;
			String MEM_JOPTIONS_INI = iniConfigFile.get(INI_JVM_OPT, "memoryArgs");
			JVM_MEMORY_OPTIONS = (MEM_JOPTIONS_INI != null)? MEM_JOPTIONS_INI : JVM_MEMORY_OPTIONS;
			migrateMemoryDefault();
				migrateJvmDefaults();
				migrateInitialMemory();
			String stackIni = iniConfigFile.get(INI_JVM_OPT, "stackSizeArgs"); // null-safe: a missing key must not become "-Xssnullm"
			JVM_STACK_SIZE = (stackIni != null && stackIni.trim().matches("\\d+"))? " -Xss" + stackIni.trim() + "m" : JVM_STACK_SIZE;
				String gcIni = iniConfigFile.get(INI_JVM_OPT, "gcArgs");
				JVM_GC_OPTIONS = (gcIni != null)? gcIni.trim() : JVM_GC_OPTIONS;
			
			// APPLICATION OPTIONS WITH NULL CHECK
			String guiScaleIni = iniConfigFile.get(INI_APP_OPT, "scaleGuiPerc");
			String GUI_SCALE = guiScaleIni == null ? null : guiScaleIni.replace(",", "."); // a missing key must not stop the launcher
			GUI_SCALE_ARG_VALUE = (GUI_SCALE == null || GUI_SCALE.equals(""))? GUI_SCALE_ARG_VALUE : GUI_SCALE;
			String viewShell = iniConfigFile.get(INI_APP_OPT, "viewCmdConsole");
			viewShellAfterStart = (!"".equals(viewShell) && Boolean.parseBoolean(viewShell))? true : false;
			String MAIN_JAR_INI = iniConfigFile.get(INI_APP_OPT, "jarToLaunch");
			MAIN_JAR_FILE = (MAIN_JAR_INI != null)? MAIN_JAR_INI : MAIN_JAR_FILE;
			String autoInstallerOpt = iniConfigFile.get(INI_APP_OPT, "autoShowInstallOpt");
			showInstallOptions = (autoInstallerOpt!=null && autoInstallerOpt.equalsIgnoreCase("false"))? false : true;
			String hideNStart = iniConfigFile.get(INI_APP_OPT, "flagHideNStartDirect");
			hideNStartDirect = (hideNStart!=null && hideNStart.equalsIgnoreCase("true"))? true : false;
			// one-time request written by the application (restart with launcher): consumed here, so it applies to this start only
			String showOnce = iniConfigFile.get(INI_APP_OPT, "flagShowLauncherOnce");
			if (showOnce != null && showOnce.equalsIgnoreCase("true")) {
				showLauncherOnce = true;
				iniConfigFile.put(INI_APP_OPT, "flagShowLauncherOnce", "false");
				save();
			}
			preferredJvm = StringWorker.trimToEmpty(iniConfigFile.get(IniFileManager.INI_JVM_OPT, "preferredJvm"));
			preferredJvmVersionIfNotSpecified = StringWorker.trimToEmpty(iniConfigFile.get(IniFileManager.INI_JVM_OPT, "preferredJvmVersionIfNotSpecified"));
			manualPathJvm = StringWorker.trimToEmpty(iniConfigFile.get(IniFileManager.INI_JVM_OPT, "manualPathJvm"));
			
			String logLevelStr = iniConfigFile.get(IniFileManager.INI_APP_OPT, "logLevelSetting");
			logLevel = LauncherLoggerUtils.getLogLevelFromString(logLevelStr != null ? logLevelStr : "INFO");
			
			logger.info("Launcher_configuration file loaded!");
		} catch (InvalidFileFormatException e) {
			logger.error("Invalid format detected while trying to read " + DEFAULT_INI_PATH, e);
		} catch (IOException e) {
			logger.error("IO error while trying to read " + DEFAULT_INI_PATH, e);
		}
	}
	
	/**
	 * One time only, at the first start after the update that made 1.5 GB the default: the maximum memory becomes 1.5 GB, or
	 * the most the PC can give (80% of its memory) if that is less. A marker in the launcher settings makes sure the following
	 * updates never reset it again, so a value chosen afterwards (for instance with the pencil in the menu bar) is kept.
	 */
	private void migrateMemoryDefault() {
		try {
			String done = iniConfigFile.get(INI_JVM_OPT, "memoryDefaultMigrated");
			if (done != null && done.trim().equalsIgnoreCase("true")) {
				return;
			}
			long targetMb = DEFAULT_MAX_MEMORY_MB;
			java.lang.management.OperatingSystemMXBean os = java.lang.management.ManagementFactory.getOperatingSystemMXBean();
			if (os instanceof com.sun.management.OperatingSystemMXBean) {
				long totalMb = ((com.sun.management.OperatingSystemMXBean) os).getTotalPhysicalMemorySize() / (1024L * 1024L);
				if (totalMb > 0) {
					targetMb = Math.min(targetMb, Math.max(256, totalMb * 80 / 100));
				}
			}
			String args = JVM_MEMORY_OPTIONS == null ? "" : JVM_MEMORY_OPTIONS;
			java.util.regex.Matcher max = java.util.regex.Pattern.compile("-Xmx\\d+[mMgG]").matcher(args);
			args = max.find() ? max.replaceFirst("-Xmx" + targetMb + "m") : ("-Xmx" + targetMb + "m " + args).trim();
			java.util.regex.Matcher initial = java.util.regex.Pattern.compile("-Xms(\\d+)([mMgG])").matcher(args);
			if (initial.find()) {
				long initialMb = Long.parseLong(initial.group(1)) * (initial.group(2).equalsIgnoreCase("g") ? 1024 : 1);
				if (initialMb > targetMb) {
					args = initial.replaceFirst("-Xms" + targetMb + "m");
				}
			}
			JVM_MEMORY_OPTIONS = args;
			iniConfigFile.put(INI_JVM_OPT, "memoryArgs", args);
			iniConfigFile.put(INI_JVM_OPT, "memoryDefaultMigrated", "true");
			save();
			logger.info("Maximum memory set once to " + targetMb + " MB: " + args);
		} catch (Exception e) {
			logger.error("Cannot apply the default memory", e);
		}
	}

	/**
	 * One time only, at the first start after the update that changed the JVM defaults: initial heap at most 128 MB, stack at most
	 * 6 MB (lower values are kept). The marker "jvmDefaultsMigrated" is never reset, so later choices made in the launcher stay.
	 */
	private void migrateJvmDefaults() {
		try {
			String done = iniConfigFile.get(INI_JVM_OPT, "jvmDefaultsMigrated");
			if (done != null && done.trim().equalsIgnoreCase("true")) {
				return;
			}
			String args = JVM_MEMORY_OPTIONS == null ? "" : JVM_MEMORY_OPTIONS;
			java.util.regex.Matcher initial = java.util.regex.Pattern.compile("-Xms(\\d+)([mMgG])").matcher(args);
			if (initial.find()) {
				long initialMb = Long.parseLong(initial.group(1)) * (initial.group(2).equalsIgnoreCase("g") ? 1024 : 1);
				if (initialMb > DEFAULT_INITIAL_MEMORY_MB) {
					args = initial.replaceFirst("-Xms" + DEFAULT_INITIAL_MEMORY_MB + "m");
				}
			}
			String stack = iniConfigFile.get(INI_JVM_OPT, "stackSizeArgs");
			int stackMb = (stack != null && stack.trim().matches("\\d+")) ? Integer.parseInt(stack.trim()) : Integer.MAX_VALUE;
			JVM_MEMORY_OPTIONS = args;
			iniConfigFile.put(INI_JVM_OPT, "memoryArgs", args);
			iniConfigFile.put(INI_JVM_OPT, "stackSizeArgs", String.valueOf(Math.min(stackMb, DEFAULT_JVM_STACK_MB)));
			iniConfigFile.put(INI_JVM_OPT, "jvmDefaultsMigrated", "true");
			save();
			logger.info("JVM defaults applied once: " + args + ", stack " + Math.min(stackMb, DEFAULT_JVM_STACK_MB) + " MB");
		} catch (Exception e) {
			logger.error("Cannot apply the JVM defaults", e);
		}
	}

	/**
	 * One time only, at the first start after the update that lowered the initial heap: who still has exactly the old default gets
	 * the new one. Any other value, or a collector chosen for speed, is a choice of the user and stays.
	 */
	private void migrateInitialMemory() {
		try {
			String done = iniConfigFile.get(INI_JVM_OPT, "initialMemoryMigrated");
			if (done != null && done.trim().equalsIgnoreCase("true")) {
				return;
			}
			String args = JVM_MEMORY_OPTIONS == null ? "" : JVM_MEMORY_OPTIONS;
			String gc = iniConfigFile.get(INI_JVM_OPT, "gcArgs");
			if (gc == null || !JvmProfiles.memorySettings(gc).isEmpty()) {
				args = args.replaceFirst("-Xms" + OLD_INITIAL_MEMORY_MB + "[mM](?=\\s|$)", "-Xms" + DEFAULT_INITIAL_MEMORY_MB + "m");
			}
			JVM_MEMORY_OPTIONS = args;
			iniConfigFile.put(INI_JVM_OPT, "memoryArgs", args);
			iniConfigFile.put(INI_JVM_OPT, "initialMemoryMigrated", "true");
			save();
		} catch (Exception e) {
			logger.error("Cannot apply the initial memory", e);
		}
	}

	/** Never leaves the file cut (full disk): without "jarToLaunch" ScreepT would not start any more */
	private void save() throws IOException {
		FileWorker.saveSafely(iniConfigFile.getFile(), iniConfigFile::store);
	}

	/** True when the launcher must not be shown at this start: hidden by configuration and not asked once by the application */
	public boolean isHiddenForThisStart() {
		return hideNStartDirect && !showLauncherOnce;
	}

	/**
	 * use this function to write a single value to launcher configuration file
	 * @param OPT_SECTION
	 * @param OPT_VAR
	 * @param OPT_VALUE
	 * @return
	 */
	public synchronized boolean writeValueToIniConfiguration(String OPT_SECTION, String OPT_VAR, String OPT_VALUE ) {
		boolean OK = false;
		
		if (iniConfigFile != null && iniConfigFile.getFile().exists()) {
			try {
				iniConfigFile.load(); // ScreepT can have changed the other values since this launcher was opened
				iniConfigFile.put(OPT_SECTION, OPT_VAR, OPT_VALUE);
				save();
				OK = true;
			} catch (IOException e) {
				OK = false;
				logger.error("Exception happened writing value to LAUNCHER ini configuration file!\n\n", e);
			} 
		}
		return OK;
	}
	
	public static String[] getLogLevelsList() {
		String[] levelArray = {"ALL","INFO","DEBUG","WARN","ERROR","FATAL","OFF"};
		return levelArray;
	}
}
