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

import javax.swing.JFrame;

import gui.commons.dialogutils.JOptionHelperExtended;
import initializer.configs.impl.INItializer;
import screept.gui.panels.ConfigurationManagerPanel;
import screept.gui.panels.CrypterPanel;
import screept.gui.panels.TextEditor;

/** {@link AppContext} over the static state of {@link MainGUI} (the running application, or what a test assigned) */
enum LiveAppContext implements AppContext {

	INSTANCE;

	@Override
	public MainGUI app() {
		return MainGUI.mainAPP;
	}

	@Override
	public JFrame frame() {
		return MainGUI.mainFrameScreept;
	}

	@Override
	public INItializer config() {
		return MainGUI.currentConfiguration;
	}

	@Override
	public JOptionHelperExtended dialogs() {
		return MainGUI.dialogs();
	}

	@Override
	public MainGuiUtils navigator() {
		return MainGUI.mainGuiUtils;
	}

	@Override
	public TextEditor textEditor() {
		return MainGUI.textEditorPanel;
	}

	@Override
	public void setTextEditor(TextEditor panel) {
		MainGUI.textEditorPanel = panel;
	}

	@Override
	public CrypterPanel crypter() {
		return MainGUI.crypterPanel;
	}

	@Override
	public void setCrypter(CrypterPanel panel) {
		MainGUI.crypterPanel = panel;
	}

	@Override
	public ConfigurationManagerPanel configManager() {
		return MainGUI.configManagerPanel;
	}

	@Override
	public void setConfigManager(ConfigurationManagerPanel panel) {
		MainGUI.configManagerPanel = panel;
	}

}
