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
package screept.general.utils;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.util.Base64;

import org.apache.commons.io.FileUtils;

import os.commons.utils.SysUtils;
import resources.GeneralConfig;
import various.common.light.gui.GuiUtils;

/**
 * Start of ScreepT at login.
 * <p>
 * On Windows it is a real shortcut in the Startup folder of the <b>current user</b>: no administrator rights are
 * needed (the old code wrote a symbolic link in the folder of all users, which needs them) and it starts ScreepT.bat
 * through cmd.exe, because ScreepT.exe can be blocked on company PCs; the exe is used only when there is no bat.
 * On Linux it is a freedesktop entry in ~/.config/autostart and on macOS a LaunchAgent in ~/Library/LaunchAgents, both of
 * the current user, starting ScreepT.sh through sh (the old code linked it in /etc/init.d: root needed, ignored by the desktop).
 */
public final class AutostartShortcut {

	private AutostartShortcut() {
	}

	private static boolean windows() {
		return SysUtils.getOsInfoLazy().isWindows();
	}

	private static String shortcutName() {
		return GeneralConfig.APPLICATION_SHORT_NAME + ".lnk";
	}

	/** Startup folder of the current user */
	public static File userStartupFolder() {
		String appData = System.getenv("APPDATA");
		File base = appData != null && !appData.trim().isEmpty() ? new File(appData) : new File(System.getProperty("user.home"), "AppData/Roaming");
		return new File(base, "Microsoft/Windows/Start Menu/Programs/StartUp");
	}

	/** The shortcut written by the old versions, in the Startup folder of all users */
	private static File oldAllUsersEntry() {
		return new File(SysUtils.WIN_AUTOSTART_PATH, shortcutName());
	}

	/** Autostart entry of the current user on Linux (.desktop) or macOS (LaunchAgent) */
	static File unixEntry(boolean mac) {
		String home = System.getProperty("user.home");
		if (mac) {
			return new File(home, "Library/LaunchAgents/com.am-design-development.screept.plist");
		}
		String config = System.getenv("XDG_CONFIG_HOME");
		File base = config != null && config.startsWith("/") ? new File(config) : new File(home, ".config");
		return new File(base, "autostart/screept.desktop");
	}

	/** Shows the folder of the autostart entries: on Linux and macOS the one of the user, where {@link #add()} writes */
	public static void viewFolder() {
		if (windows()) {
			SysUtils.viewAutostartFolder(false);
			return;
		}
		File folder = unixEntry(SysUtils.getOsInfoLazy().isMac()).getParentFile();
		folder.mkdirs(); // a new user may not have it yet
		GuiUtils.openInFileSystem(folder);
	}

	/** Content of the Linux entry: the starter runs through sh, so it needs no execute permission */
	static String desktopEntry(File starter) {
		StringBuilder exec = new StringBuilder("\"");
		for (char c : starter.getAbsolutePath().toCharArray()) {
			if (c == '"' || c == '`' || c == '$' || c == '\\') {
				exec.append('\\');
			}
			exec.append(c);
			if (c == '%') {
				exec.append('%');
			}
		}
		exec.append('"');
		return "[Desktop Entry]\n"
				+ "Type=Application\n"
				+ "Name=" + GeneralConfig.APPLICATION_SHORT_NAME + "\n"
				+ "Exec=sh " + escapeBackslashes(exec.toString()) + "\n"
				+ "Path=" + escapeBackslashes(starter.getAbsoluteFile().getParent()) + "\n"
				+ "Terminal=false\n"
				+ "X-GNOME-Autostart-enabled=true\n";
	}

	/** In a .desktop file a backslash is an escape */
	private static String escapeBackslashes(String text) {
		return text.replace("\\", "\\\\");
	}

	/** Content of the macOS LaunchAgent */
	static String launchAgent(File starter) {
		return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
				+ "<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\" \"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">\n"
				+ "<plist version=\"1.0\">\n<dict>\n"
				+ "\t<key>Label</key>\n\t<string>com.am-design-development.screept</string>\n"
				+ "\t<key>ProgramArguments</key>\n\t<array>\n\t\t<string>/bin/sh</string>\n\t\t<string>" + xml(starter.getAbsolutePath()) + "</string>\n\t</array>\n"
				+ "\t<key>WorkingDirectory</key>\n\t<string>" + xml(starter.getAbsoluteFile().getParent()) + "</string>\n"
				+ "\t<key>RunAtLoad</key>\n\t<true/>\n</dict>\n</plist>\n";
	}

	private static String xml(String text) {
		return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	private static String[] addUnix() throws IOException {
		File starter = GeneralConfig.MAIN_APP_OS_DEPENDENT_LAUNCHER;
		if (!starter.isFile()) {
			return new String[] { "", starter.getName() + " not found in the installation folder." };
		}
		boolean mac = SysUtils.getOsInfoLazy().isMac();
		FileUtils.write(unixEntry(mac), mac ? launchAgent(starter) : desktopEntry(starter), "UTF-8");
		return new String[] { GeneralConfig.APPLICATION_SHORT_NAME + " will start at login (" + starter.getName() + ", for your user).", "" };
	}

	/** True if ScreepT starts at login (new shortcut of the user, or the old one for all users) */
	public static boolean isPresent() {
		if (!windows()) {
			return unixEntry(SysUtils.getOsInfoLazy().isMac()).exists();
		}
		return new File(userStartupFolder(), shortcutName()).exists() || oldAllUsersEntry().exists();
	}

	/** @return element 0: success message; element 1: error message (empty if success) */
	public static String[] add() throws IOException {
		if (!windows()) {
			return addUnix();
		}
		File starter = AdminStarter.chooseStarter();
		if (starter == null) {
			return new String[] { "", "Neither ScreepT.bat nor ScreepT.exe found in the installation folder." };
		}
		return createShortcut(userStartupFolder(), starter);
	}

	/** @return true if ScreepT does not start at login anymore */
	public static boolean remove() throws IOException {
		if (!windows()) {
			FileUtils.deleteQuietly(unixEntry(SysUtils.getOsInfoLazy().isMac()));
			return !isPresent();
		}
		FileUtils.deleteQuietly(new File(userStartupFolder(), shortcutName()));
		// entry of the old versions (all users): removing it needs administrator rights, failing is fine
		FileUtils.deleteQuietly(oldAllUsersEntry());
		return !isPresent();
	}

	/** Creates the shortcut in the given folder; package visible so that it can be tried in a temporary folder */
	static String[] createShortcut(File folder, File starter) throws IOException {
		String starterPath = starter.getCanonicalPath();
		String rootFolder = starter.getCanonicalFile().getParentFile().getPath();
		String icon = OpenWithContextMenu.findIconPath();
		boolean bat = starterPath.toLowerCase().endsWith(".bat");

		StringBuilder script = new StringBuilder("$ErrorActionPreference='Stop'\r\n")
				.append("New-Item -ItemType Directory -Force -Path '").append(q(folder.getPath())).append("' | Out-Null\r\n")
				.append("$link=(New-Object -ComObject WScript.Shell).CreateShortcut('").append(q(new File(folder, shortcutName()).getPath())).append("')\r\n");
		if (bat) {
			script.append("$link.TargetPath=$env:ComSpec\r\n")
					.append("$link.Arguments='/c \"\"").append(q(starterPath)).append("\"\"'\r\n");
		} else {
			script.append("$link.TargetPath='").append(q(starterPath)).append("'\r\n");
		}
		script.append("$link.WorkingDirectory='").append(q(rootFolder)).append("'\r\n")
				.append("$link.WindowStyle=7\r\n")
				.append("$link.Description='").append(q(GeneralConfig.APPLICATION_SHORT_NAME)).append("'\r\n");
		if (icon != null) {
			script.append("$link.IconLocation='").append(q(icon)).append("'\r\n");
		}
		script.append("$link.Save()\r\n");

		String encoded = Base64.getEncoder().encodeToString(script.toString().getBytes(Charset.forName("UTF-16LE")));
		Process process = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-EncodedCommand", encoded)
				.redirectErrorStream(true).start();
		StringBuilder output = new StringBuilder();
		try (InputStreamReader in = new InputStreamReader(process.getInputStream(), Charset.defaultCharset())) {
			char[] buffer = new char[1024];
			int read;
			while ((read = in.read(buffer)) > 0) {
				output.append(buffer, 0, read);
			}
		}
		try {
			if (process.waitFor() != 0) {
				return new String[] { "", "Cannot create the shortcut: " + output.toString().trim() };
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return new String[] { "", "Interrupted while creating the shortcut" };
		}
		return new String[] { GeneralConfig.APPLICATION_SHORT_NAME + " will start at login (" + starter.getName() + ", for your user).", "" };
	}

	/** Inside a PowerShell single quoted string a quote is doubled */
	private static String q(String value) {
		return value.replace("'", "''");
	}
}
