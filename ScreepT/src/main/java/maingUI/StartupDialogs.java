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
package maingUI;

import various.common.light.i18n.I18n;
import javax.swing.JFrame;
import gui.commons.dialogutils.JOptionHelperExtended;
import gui.commons.frameutils.utils.GuiUtilsExtended;
import initializer.configs.impl.INItializer;
import initializer.configs.impl.om.GenericOption;
import resources.GeneralConfig;
import various.common.light.utility.string.StringWorker;
import various.common.light.utility.string.StringWorker.EOL;
import various.common.light.utility.log.SafeLogger;

/**
 * Dialogs shown at startup: user name, first-run welcome, Java version compatibility.
 */
public final class StartupDialogs {

	private static final SafeLogger logger = new SafeLogger(StartupDialogs.class);

	/** Highest JVM (included) on which the plugins based on native libraries (hardware info...) are enabled: 21 is the last supported */
	private static final String MIN_JVM_LIMIT = "21.99.0";

	/** Longest user name: it goes in the window title */
	static final int MAX_NAME_LENGTH = 26;

	/** Application state; package tests may swap it for a fake */
	static AppContext ctx = AppContext.live();

	private StartupDialogs() {
	}

	public static void askNameAtStartIfNotDefined(JFrame parent) {
		INItializer currentConfiguration = MainGUI.getCurrentConfInterface().getInitializer();
		GenericOption genOpt = currentConfiguration.getGenOpt();
		if (!isValidName(genOpt.getUserName())) {
			logger.info("Current user input initialization: missing or too long user name!");
			genOpt.setUserName(askUsername(parent));
			currentConfiguration.writeSingleValue(INItializer.GEN_OPT, "userName", genOpt.getUserName());
			logger.info("Current userName: " + genOpt.getUserName());
		}
	}

	public static void welcomeMethodFirstTime() {

		EOL.defaultEol = EOL.getOsBasedEOL();
		ctx.config().getTextEditorOpt().setEol(EOL.defaultEol);

		GuiUtilsExtended.launchThreadSafeSwing(new Runnable() {
			@Override
			public void run() {

				// ASK FOR USERNAME IF NULL OR FIRST TIME
				INItializer currentConfiguration = MainGUI.getCurrentConfInterface().getInitializer();
				GenericOption genOpt = currentConfiguration.getGenOpt();
				if (genOpt.isFirstAccess()) {
					try {
						Thread.sleep(1400);
					} catch (InterruptedException e) {
						e.printStackTrace();
					}

					String msg = I18n.fmt("app.first_welcome", genOpt.getUserName());
					if (ctx.dialogs().showYNDialog(msg, I18n.t("app.first_welcome_title"), JOptionHelperExtended.QUESTION)) {
						ctx.app().windowCreator.newTutorialFrame(true);
					}
				}
				currentConfiguration.writeSingleValue(INItializer.GEN_OPT, "firstAccess", false);

			}
		});
	}

	public static String askUsername(JFrame parent) {
		INItializer currentConfiguration = MainGUI.getCurrentConfInterface().getInitializer();
		boolean end = false;
		String input = "";
		do {
			input = new JOptionHelperExtended(parent).askForStringNullable(I18n.t("app.please_insert_your_name"), I18n.t("app.name_title"), "",
					new Object[] { I18n.t("app.name_confirm") });
			input = input == null ? "U-Sir" : input.trim();
			if (!isValidName(input)) {
				MainGUI.dialogHelper.warn(I18n.t("app.username_must_be_between_1_26"), I18n.t("app.name_title"));
				logger.warn("User name not valid, asked again");
			} else {
				currentConfiguration.writeSingleValue(INItializer.GEN_OPT, "userName", input);
				currentConfiguration.getGenOpt().setUserName(input);
				end = true;
			}
		} while (!end);
		logger.info("Name selected and saved username: "+input);
		return input;
	}

	/** The same rule when the name is asked and at every start: a name accepted once is never asked again */
	static boolean isValidName(String name) {
		return name != null && !name.trim().isEmpty() && name.length() <= MAX_NAME_LENGTH;
	}

	public static boolean checkJavaVersionMaxCompatibility() {
		MainGUI.currentJvmVersion = System.getProperty("java.version");

		String tempCompareJvmCurrent = StringWorker.keepOnlyDotsAndDigits(MainGUI.currentJvmVersion);
		// installations updated from old versions keep an old limit (1.9.0) in their mappings file: never go below the supported range (8..21)
		String limit = GeneralConfig.MAX_JVM_COMPLETE_COMPATIBILITY;
		try {
			if (limit == null || StringWorker.compareVersions(limit, MIN_JVM_LIMIT) < 0) {
				limit = MIN_JVM_LIMIT;
			}
		} catch (IllegalArgumentException e) {
			limit = MIN_JVM_LIMIT;
		}
		int compareRes = StringWorker.compareVersions(tempCompareJvmCurrent, limit);

		return compareRes != 1;
	}
}
