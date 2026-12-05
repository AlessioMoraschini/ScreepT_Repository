package screept.plugins;

import maingUI.AppContext;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.JMenu;

import maingUI.MainGUI;
import maingUI.MainGuiUtils;
import plugin.api.AbstractPluginApplicationApi;
import plugin.api.PluginJMenuCreator;
import plugin.api.PluginJMenuCreator.ObjectRetriever;
import plugin.external.arch.IPlugin;
import plugin.external.arch.IPluginCrypter;
import plugin.external.arch.IPluginParentExecutor.FunctionType;
import plugin.external.arch.IPluginTextEditor;
import plugin.external.arch.PluginAbstractParent;
import resources.GeneralConfig;
import various.common.light.files.FileVarious;
import various.common.light.gui.MenuSetter;
import various.common.light.utility.string.StringWorker;

public class ScreepTApplicationApi extends AbstractPluginApplicationApi {

	@SuppressWarnings("unused")
	private MainGUI maingui;
	private MainGuiUtils utils;

	public ScreepTApplicationApi() {
		this.maingui = AppContext.live().app();
		this.utils = AppContext.live().navigator();
	}

	public static JMenu getPluginsMenu(FunctionType type, ObjectRetriever retriever, IPlugin plugin) {
		JMenu newOccurrence = new PluginJMenuCreator()
				.getPluginMenu(retriever, type, plugin, false);

		newOccurrence.setFont(GeneralConfig.DEFAULT_POP_UP_MENUS_FONT);
		MenuSetter.setFont(newOccurrence, GeneralConfig.DEFAULT_POP_UP_MENUS_FONT);
		if(!StringWorker.isEmpty(plugin.getTooltip()))
			newOccurrence.setToolTipText(plugin.getTooltip());

		return newOccurrence;
	}

	@Override
	public String loadText(String text) {
		return null;
	}

	@Override
	public String loadFiles(List<File> files) {
		utils.openFilesInTextEditor(files.toArray(new File[0]), ()->{});
		return null;
	}

	@Override
	public String getPluginFolderPath(Class<? extends IPlugin> plugin) {
		return GeneralConfig.EXTERNAL_PLUGINS;
	}

	@Override
	public String[] getFilesToLoad(IPlugin plugin) {
		List<String> fileList = new ArrayList<>();

		if(utils.isTextEditorActive(false) && plugin instanceof IPluginTextEditor) {
			fileList.add(FileVarious.getCanonicalPathSafe(
					AppContext.live().textEditor().getCurrentTabEditor().loadedTabObj.loadedFile));
		} else if(utils.isCrypterActive(false) && plugin instanceof IPluginCrypter) {
			fileList = FileVarious.getStringListFromFiles(Arrays.asList(AppContext.live().crypter().panelVDragNDropPane.getTreeNodes()));
		}

		return fileList.toArray(new String[0]);
	}

	@Override
	public void launchJar(String[] args, String minJavaVersion, String maxJavaVersion) {
		// TODO
	}

	@Override
	public File saveTempFileInApplicationFolder(String name, boolean persistent, String subPath) {
		String tempDir = persistent
				? GeneralConfig.USER_PERSONAL_DIR_SCREEPT_ROOT_FOLDER
				: GeneralConfig.TEMP_DIRECTORY;

		return PluginAbstractParent.createTempFile(name, tempDir + subPath);
	}

	@Override
	public File getTempApplicationFolder(boolean persistent, String subPath) {
		String tempDir = persistent
				? GeneralConfig.USER_PERSONAL_DIR_SCREEPT_ROOT_FOLDER
				: GeneralConfig.TEMP_DIRECTORY;

		File dir = FileVarious.getCanonicalFileSafe(tempDir + subPath);
		if(dir.isDirectory())
			dir.mkdirs();
		else
			dir.getParentFile().mkdirs();

		return dir;
	}

}
