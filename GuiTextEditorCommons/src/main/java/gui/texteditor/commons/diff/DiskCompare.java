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
package gui.texteditor.commons.diff;

import org.apache.log4j.Logger;

import gui.texteditor.commons.om.TabTextEditorObject;
import plugin.api.AbstractPluginApplicationApi;
import plugin.api.AbstractPluginApplicationApi.PluginType;
import plugin.external.arch.IPlugin;
import plugin.external.arch.IPluginParentExecutor.FunctionExecutor;
import plugin.external.arch.IPluginParentExecutor.FunctionType;

/** Compare of the text of a tab with its file on disk, in JMeld: available only when the Code Comparator plugin is installed */
public final class DiskCompare {

	private static final Logger LOGGER = Logger.getLogger(DiskCompare.class);

	/** Function of the Code Comparator plugin that opens JMeld with the file and the text of the tab */
	static final String FUNCTION = "Compare loaded text with file content";

	private DiskCompare() {
	}

	public static boolean isAvailable() {
		return find() != null;
	}

	/** Text tab with a file on disk; never an encrypted tab (its text would be written in plain form for the compare) */
	public static boolean canCompare(TabTextEditorObject tab) {
		return tab != null && tab.loadedFile != null && tab.loadedFile.isFile() && !tab.isEmbeddedViewer() && !tab.isEncrypted()
				&& isAvailable();
	}

	/** Opens JMeld: saved file on the left, text of the tab on the right; false if not possible */
	public static boolean compare(TabTextEditorObject tab) {
		FunctionExecutor executor = find();
		if (executor == null || !canCompare(tab)) {
			return false;
		}
		executor.executeSelectionDto(tab.getSelectionDto());
		return true;
	}

	private static FunctionExecutor find() {
		try {
			for (IPlugin plugin : AbstractPluginApplicationApi.getAvailablePlugins(PluginType.TEXT_EDITOR, false, true)) {
				if (plugin != null && plugin.getAvailableFunctions(plugin.getID(), FunctionType.TEXT_AREA_RIGHT_CLICK_MENU).contains(FUNCTION)) {
					return plugin.getExecutor(plugin.getID(), FunctionType.TEXT_AREA_RIGHT_CLICK_MENU, FUNCTION);
				}
			}
		} catch (RuntimeException e) {
			LOGGER.debug("Code Comparator plugin not available: " + e.getMessage());
		}
		return null;
	}
}
