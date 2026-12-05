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

/**
 * What a collaborator of the main window needs from the application: frame, configuration, panels, dialogs.
 * Collaborators receive it instead of reading the static fields of {@link MainGUI}, so they can be tested
 * with a fake. {@link #live()} reads and writes the current application state.
 */
public interface AppContext {

	/** The context backed by the running application (the static state of {@link MainGUI}) */
	static AppContext live() {
		return LiveAppContext.INSTANCE;
	}

	MainGUI app();

	JFrame frame();

	INItializer config();

	JOptionHelperExtended dialogs();

	/** Panel navigation and main panel management */
	MainGuiUtils navigator();

	TextEditor textEditor();

	void setTextEditor(TextEditor panel);

	CrypterPanel crypter();

	void setCrypter(CrypterPanel panel);

	ConfigurationManagerPanel configManager();

	void setConfigManager(ConfigurationManagerPanel panel);

}
