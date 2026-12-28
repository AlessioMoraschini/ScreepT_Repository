/**
 *
 * =========================================================================================
 *  Copyright (C) 2019-2026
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

import org.apache.log4j.Logger;

import gui.commons.guistyle.laf.ScreepTDarkLaf;
import initializer.configs.impl.INItializer;
import initializer.configs.impl.om.UiSizePreset;

/**
 * One-time migration: the first time a configuration is used by a version that includes it, the look and feel is set to ScreepT Dark
 * (the new default). The fact is remembered in the configuration (GUI_OPTIONS, {@value #KEY}), so the following updates never touch the
 * look and feel again: whatever the user chooses afterwards (Nimbus, light...) is kept.
 * <p>
 * To force a new look and feel in a future release, use a new key: never reset this one.
 */
public final class DarkThemeMigration {

	private static final Logger logger = Logger.getLogger(DarkThemeMigration.class);

	/** Key written in the GUI_OPTIONS section once the migration has run */
	public static final String KEY = "darkLafForced";

	private DarkThemeMigration() {
	}

	/** Key written in the TEXT_EDITOR_OPT section once the editor theme migration has run */
	public static final String EDITOR_THEME_KEY = "screeptDarkEditorThemeForced";

	/**
	 * Moves the text editor to the ScreepT Dark theme, once: the first start after the update that introduced it.
	 * Never run again, so a theme chosen afterwards by the user is kept. Needs the theme file on disk (see
	 * EditorThemeInstaller), otherwise it waits for the next start.
	 */
	public static void applyEditorThemeOnce(INItializer config) {
		try {
			if (config == null || "true".equalsIgnoreCase(config.getIniFile().get(INItializer.TEXT_EDITOR_OPT, EDITOR_THEME_KEY))) {
				return;
			}
			String target = initializer.configs.impl.om.TextEditorOption.DEFAULT_SELECTED_THEME;
			if (!new java.io.File(target).isFile()) {
				logger.warn("ScreepT Dark editor theme not found, migration postponed: " + target);
				return;
			}
			String current = config.getTextEditorOpt().getSelectedTheme();
			if (!target.equals(current)) {
				logger.info("Editor theme changed from [" + current + "] to ScreepT Dark (one-time migration)");
				config.getTextEditorOpt().setSelectedTheme(target);
				config.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "preferredTheme", target);
			}
			config.writeSingleValue(INItializer.TEXT_EDITOR_OPT, EDITOR_THEME_KEY, "true");
		} catch (RuntimeException e) {
			logger.warn("Editor theme migration skipped", e);
		}
	}

	/** Key of the TEXT_EDITOR_OPT section: "true" where 0.9.131 replaced the font of the editor with the one of Windows Terminal */
	public static final String EDITOR_FONT_KEY = "terminalEditorFontForced";

	/** Gives back the font of the editor that 0.9.131 replaced, once: its size too, unless it was changed. Who has another font chose it, and keeps it */
	public static void restoreEditorFontOnce(INItializer config) {
		try {
			if (config == null || !"true".equalsIgnoreCase(config.getIniFile().get(INItializer.TEXT_EDITOR_OPT, EDITOR_FONT_KEY))) {
				return;
			}
			java.awt.Font now = config.getTextEditorOpt().getFont();
			java.awt.Font target = initializer.configs.impl.om.TextEditorOption.DEFAULT_FONT;
			if (now.isPlain() && java.util.Arrays.asList("Cascadia Mono", "Source Code Pro Medium", "JetBrains Mono").contains(now.getName())) {
				boolean sameSize = java.util.Arrays.asList(16, 20, 24, 28, 32).contains(now.getSize()); // 12 points, by the zoom of the screen
				java.awt.Font font = sameSize ? target : target.deriveFont((float) now.getSize());
				logger.info("Editor font changed from " + now + " back to " + font);
				config.getTextEditorOpt().setFont(font);
				config.writeSingleValue(INItializer.TEXT_EDITOR_OPT, "font", font.getName() + "-" + font.getStyle() + "-" + font.getSize());
			}
			config.writeSingleValue(INItializer.TEXT_EDITOR_OPT, EDITOR_FONT_KEY, "restored");
		} catch (RuntimeException e) {
			logger.warn("Editor font not restored", e);
		}
	}

	/** Key written in the GUI_OPTIONS section once the interface size migration has run */
	public static final String SIZE_KEY = "smallUiSizeForced";

	/**
	 * Moves the interface size to Small (the new default), once. Only from Medium, the previous default: a size chosen by
	 * the user (Mini, Big, XXL, Custom) is kept.
	 */
	public static void applySmallSizeOnce(INItializer config) {
		try {
			if (config == null || "true".equalsIgnoreCase(config.getIniFile().get(INItializer.GUI_OPT, SIZE_KEY))) {
				return;
			}
			if (config.getGuiOpt().getUiSizePreset() == UiSizePreset.MEDIUM) {
				logger.info("Interface size changed from Medium to Small (one-time migration)");
				config.getGuiOpt().applyUiSizePreset(UiSizePreset.SMALL);
				config.writeSingleValue(INItializer.GUI_OPT, "uiSizePreset", UiSizePreset.SMALL.name());
			}
			config.writeSingleValue(INItializer.GUI_OPT, SIZE_KEY, "true");
		} catch (RuntimeException e) {
			logger.warn("Interface size migration skipped", e);
		}
	}

	/** Runs the migration if it never ran for this configuration; call it right after the configuration is read */
	public static void applyOnce(INItializer config) {
		try {
			if (config == null || "true".equalsIgnoreCase(config.getIniFile().get(INItializer.GUI_OPT, KEY))) {
				return;
			}
			String style = config.getGuiOpt().getPreferredStyle();
			if (!ScreepTDarkLaf.isScreepTDark(style)) {
				logger.info("Look and feel changed from [" + style + "] to ScreepT Dark (one-time migration)");
				config.getGuiOpt().setPreferredStyle(ScreepTDarkLaf.CLASS_NAME);
				config.writeSingleValue(INItializer.GUI_OPT, "preferredStyle", ScreepTDarkLaf.CLASS_NAME);
			}
			config.writeSingleValue(INItializer.GUI_OPT, KEY, "true");
		} catch (RuntimeException e) {
			logger.warn("Dark theme migration skipped", e);
		}
	}
}
