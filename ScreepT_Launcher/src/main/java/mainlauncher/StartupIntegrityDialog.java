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
package mainlauncher;

import java.awt.Desktop;
import java.io.File;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Future;

import javax.swing.JLabel;
import javax.swing.JOptionPane;

import resources.GeneralConfig;
import updater.signing.SecurityPolicy;
import updater.signing.AppIntegrity;
import updater.signing.StartupCheck;
import various.common.light.i18n.I18n;
import various.common.light.utility.log.SafeLogger;

/**
 * Before anything of ScreepT is started: if the program files are not the signed ones, stop and point to a clean download.
 * Before the first official release the user may also go on; after it, only by switching the checks off.
 */
final class StartupIntegrityDialog {

	private static final SafeLogger logger = new SafeLogger(StartupIntegrityDialog.class);

	private static Future<AppIntegrity.Report> started;

	private StartupIntegrityDialog() {
	}

	/** Starts reading the program files; {@link #checkOrExit} waits for the result */
	static void begin() {
		started = StartupCheck.verifyInBackground(new File("").getAbsoluteFile());
	}

	/**
	 * Returns if ScreepT may start, ends the program only for a real finding. A failure of the check itself (unreadable
	 * file, unusual file system, no display for the dialog...) is logged and never stops the start: the check must not be
	 * the reason why ScreepT does not run, on any operating system.
	 */
	static void checkOrExit() {
		try {
			check();
		} catch (Throwable e) {
			logger.error("Program files check could not run: starting anyway", e);
		}
	}

	private static void check() {
		File appDir = new File("").getAbsoluteFile();
		if (SecurityPolicy.isSkipped(appDir)) {
			logger.warn("Security checks are switched off by the user: program files not verified");
			return;
		}
		String version = SecurityPolicy.stricter(StartupIntegrityDialog.class.getPackage().getImplementationVersion(), GeneralConfig.APP_VERSION);
		String problem = StartupCheck.problem(appDir, version, System.getenv("SCREEPT_DEV") != null, ScreepTLauncher.iniFileManager.configuredJar(), started);
		if (problem == null) {
			return;
		}
		try {
			String newJar = StartupCheck.jarOfCutUpdate(appDir, ScreepTLauncher.iniFileManager.configuredJar());
			if (newJar != null) {
				ScreepTLauncher.iniFileManager.setConfiguredJar(newJar);
				logger.warn("The last update was interrupted after its files: completed, " + newJar + " is started");
				return;
			}
		} catch (java.io.IOException | RuntimeException e) { // refused below
			logger.error("Cannot complete the interrupted update", e);
		}
		logger.error("Program files check failed: " + problem);
		if (java.awt.GraphicsEnvironment.isHeadless()) {
			// nobody can answer a dialog: say it where it can be read and stop on a real finding
			System.err.println("ScreepT: program files check failed: " + problem.replace("<br>", "; ") + " - download: " + SecurityPolicy.DOWNLOAD_PAGE);
			if (SecurityPolicy.isOfficial(SecurityPolicy.stricter(StartupIntegrityDialog.class.getPackage().getImplementationVersion(), GeneralConfig.APP_VERSION))) {
				System.exit(1);
			}
			return;
		}

		boolean official = SecurityPolicy.isOfficial(version);
		String download = I18n.t("sec.btn_download"), close = I18n.t("sec.btn_close");
		String other = I18n.t(official ? "sec.btn_skip" : "sec.btn_continue");
		List<String> options = new ArrayList<String>();
		options.add(download);
		options.add(close);
		options.add(other);
		String message = I18n.fmt("sec.startup_message", problem, I18n.t("app.load_configuration_from_other_installation"), SecurityPolicy.DOWNLOAD_PAGE);
		while (true) {
			int choice = JOptionPane.showOptionDialog(null, new JLabel(message), I18n.t("sec.title"), JOptionPane.DEFAULT_OPTION,
					JOptionPane.WARNING_MESSAGE, null, options.toArray(), download);
			if (choice == 0) {
				openDownloadPage();
				System.exit(0);
			} else if (choice == 2) {
				if (!official) {
					return;
				}
				Object[] answers = { I18n.t("sec.btn_close"), I18n.t("sec.btn_skip") };
				int sure = JOptionPane.showOptionDialog(null, new JLabel(I18n.t("sec.skip_confirm")), I18n.t("sec.title"), JOptionPane.DEFAULT_OPTION,
						JOptionPane.WARNING_MESSAGE, null, answers, answers[0]);
				if (sure == 1) {
					try {
						SecurityPolicy.setSkipped(appDir, true);
					} catch (Exception e) {
						logger.error("Cannot save the choice: it is asked again at the next start", e);
					}
					return;
				}
			} else {
				System.exit(0);
			}
		}
	}

	private static void openDownloadPage() {
		try {
			Desktop.getDesktop().browse(new URI(SecurityPolicy.DOWNLOAD_PAGE));
		} catch (Exception e) {
			logger.error("Cannot open the browser", e);
			JOptionPane.showMessageDialog(null, SecurityPolicy.DOWNLOAD_PAGE);
		}
	}
}
