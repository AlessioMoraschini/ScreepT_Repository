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

/** Plain-field {@link AppContext} for tests: no static state of MainGUI is read or written */
public class FakeAppContext implements AppContext {

	public MainGUI app;
	public JFrame frame;
	public INItializer config;
	public JOptionHelperExtended dialogs = new JOptionHelperExtended(null);
	public MainGuiUtils navigator;
	public TextEditor textEditor;
	public CrypterPanel crypter;
	public ConfigurationManagerPanel configManager;

	@Override
	public MainGUI app() {
		return app;
	}

	@Override
	public JFrame frame() {
		return frame;
	}

	@Override
	public INItializer config() {
		return config;
	}

	@Override
	public JOptionHelperExtended dialogs() {
		return dialogs;
	}

	@Override
	public MainGuiUtils navigator() {
		return navigator;
	}

	@Override
	public TextEditor textEditor() {
		return textEditor;
	}

	@Override
	public void setTextEditor(TextEditor panel) {
		textEditor = panel;
	}

	@Override
	public CrypterPanel crypter() {
		return crypter;
	}

	@Override
	public void setCrypter(CrypterPanel panel) {
		crypter = panel;
	}

	@Override
	public ConfigurationManagerPanel configManager() {
		return configManager;
	}

	@Override
	public void setConfigManager(ConfigurationManagerPanel panel) {
		configManager = panel;
	}
}
