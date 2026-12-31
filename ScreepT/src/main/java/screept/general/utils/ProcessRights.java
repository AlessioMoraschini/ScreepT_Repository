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

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.log4j.Logger;

import gui.commons.handlers.ElevatedFileDrop;
import various.common.light.i18n.I18n;

/**
 * Rights ScreepT runs with: administrator or not on Windows; user, groups and capabilities on Linux and macOS.
 * They cannot change while the process lives, so they are read once.
 */
public final class ProcessRights {

	private static final Logger logger = Logger.getLogger(ProcessRights.class);

	private static final int ID_TIMEOUT_SECONDS = 3;
	private static final Pattern ID = Pattern.compile("uid=(\\d+)(?:\\(([^)]*)\\))?.*?(?: groups=(.*))?");
	private static final Pattern CAPABILITIES = Pattern.compile("(?m)^CapEff:\\s*([0-9a-fA-F]+)");

	private static final class Holder {
		static final ProcessRights CURRENT = read();
	}

	private final boolean windows;
	/** Administrator on Windows, root elsewhere */
	private final boolean elevated;
	private final String user;
	private final String groups;
	/** Linux only: rights given to a process that is not root, null = none */
	private final String capabilities;

	private ProcessRights(boolean windows, boolean elevated, String user, String groups, String capabilities) {
		this.windows = windows;
		this.elevated = elevated;
		this.user = user;
		this.groups = groups;
		this.capabilities = capabilities;
	}

	/** The first call can take a moment (it starts a command on Linux and macOS): not on the EDT */
	public static ProcessRights current() {
		return Holder.CURRENT;
	}

	private static ProcessRights read() {
		String user = System.getProperty("user.name", "");
		boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
		try {
			return windows ? windows(ElevatedFileDrop.isElevated()) : unix(user, idCommand(), processStatus());
		} catch (Throwable e) { // only information: never a reason to stop
			logger.warn("Rights of the process not available", e);
			return new ProcessRights(windows, false, user, "", null);
		}
	}

	static ProcessRights windows(boolean administrator) {
		return new ProcessRights(true, administrator, "", "", null);
	}

	/**
	 * @param id output of the id command, in English
	 * @param status content of /proc/self/status, empty where there is none
	 */
	static ProcessRights unix(String userName, String id, String status) {
		Matcher m = ID.matcher(id.trim());
		boolean known = m.matches();
		boolean root = known && "0".equals(m.group(1));
		String user = known ? (m.group(2) == null ? userName : m.group(2)) + " (uid " + m.group(1) + ")" : userName;
		String groups = known && m.group(3) != null ? m.group(3).replaceAll("\\d+\\(([^)]*)\\)", "$1").replace(",", ", ") : "";
		Matcher c = CAPABILITIES.matcher(status);
		boolean special = !root && c.find() && !c.group(1).matches("0+");
		return new ProcessRights(false, root, user, groups, special ? c.group(1) : null);
	}

	private static String idCommand() throws IOException, InterruptedException {
		ProcessBuilder builder = new ProcessBuilder("id").redirectErrorStream(true);
		builder.environment().put("LC_ALL", "C"); // the names of the fields are translated otherwise
		Process process = builder.start();
		try {
			if (!process.waitFor(ID_TIMEOUT_SECONDS, TimeUnit.SECONDS)) { // one line: it cannot fill the pipe
				return "";
			}
			try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), Charset.defaultCharset()))) {
				String line = reader.readLine();
				return line == null ? "" : line;
			}
		} finally {
			process.destroy();
		}
	}

	private static String processStatus() throws IOException {
		File status = new File("/proc/self/status");
		return status.canRead() ? new String(Files.readAllBytes(Paths.get(status.getPath())), Charset.defaultCharset()) : "";
	}

	public boolean isElevated() {
		return elevated;
	}

	/** Windows, and not administrator yet */
	public boolean canBecomeAdministrator() {
		return windows && !elevated;
	}

	/** To be put before the title of the main window; no "-", that separates the parts of the title */
	public String titlePrefix() {
		return !elevated ? "" : "[" + (windows ? I18n.t("rights.administrator") : "root") + "] ";
	}

	/** Html, in the current language */
	public String description() {
		StringBuilder html = new StringBuilder("<html><body style='width:330px'>");
		if (windows) {
			html.append("<b>").append(I18n.t(elevated ? "rights.admin_head" : "rights.normal_head")).append("</b><br>");
			html.append(I18n.t(elevated ? "rights.admin_off" : "rights.admin_on")).append("<br><br><b>").append(I18n.t("rights.differences")).append("</b>");
			for (String id : new String[] { "rights.diff_files", "rights.diff_search", "rights.diff_programs", "rights.diff_drives",
					"rights.diff_drag", "rights.diff_care" }) {
				html.append("<br>&bull; ").append(I18n.t(id));
			}
		} else {
			html.append("<b>").append(I18n.t("rights.process_head")).append("</b><br>");
			html.append(I18n.t(elevated ? "rights.root" : "rights.normal_user")).append("<br>");
			row(html, "rights.user", user);
			row(html, "rights.groups", groups);
			row(html, "rights.capabilities", capabilities);
		}
		return html.append("</body></html>").toString();
	}

	private static void row(StringBuilder html, String label, String value) {
		if (value != null && !value.isEmpty()) {
			html.append("<br>").append(I18n.t(label)).append(": ").append(value.replace("&", "&amp;").replace("<", "&lt;"));
		}
	}
}
