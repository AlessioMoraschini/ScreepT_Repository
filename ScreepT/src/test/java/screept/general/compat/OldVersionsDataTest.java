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
package screept.general.compat;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicReference;

import org.apache.commons.io.FileUtils;
import org.ini4j.Profile.Section;
import org.ini4j.Wini;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.commons.imagestudio.ImageSettings;
import gui.commons.imagestudio.ImageSettingsStore;
import gui.texteditor.commons.om.MacroLibrary;
import gui.texteditor.commons.templates.TemplateLibrary;
import gui.texteditor.commons.udl.UserLanguage;
import gui.texteditor.commons.udl.UserLanguages;
import initializer.configs.impl.INItializer;
import initializer.configs.impl.om.UiSizePreset;
import resources.GeneralConfig;
import screept.general.utils.DarkThemeMigration;
import screept.gui.panels.quicknotes.QuickNote;
import screept.gui.panels.quicknotes.QuickNotesStore;
import screept.gui.panels.quicknotes.QuickNotesWorkspaces;
import screept.launcher.utils.IniFileManager;
import various.common.light.files.om.FileNamed;
import various.common.light.utility.string.StringWorker.EOL;

/**
 * What the earlier versions wrote must still open, and come back the same after a save. {@code src/test/resources/oldversions/<version>} was
 * written by the code of that version, with every option changed from its default: never made again with newer code.
 */
public class OldVersionsDataTest {

	private static final String[] ALL = { "0.9.84", "0.9.118", "0.9.136" };
	private static final String[] WITH_EDITOR_FILES = { "0.9.118", "0.9.136" };
	/** Not compared: 10 pixels further at every start, a name with its capital letters, and what depends on the system and its fonts */
	private static final List<String> ADAPTED = Arrays.asList("lastKnownPositionX", "lastKnownPositionY", "locale", "font", "fSearchLastFileFilters");
	private static final List<String> WINDOWS_PATHS = Arrays.asList("lastOpenedFiles", "lastOpenedShellFiles", "lastSelectedWorkspaces",
			"favouriteWorkspaces", "fSearchLastLoadedFiles", "fNameSearchManualDir");

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private EOL eol;
	private int maxKb;

	@Before
	public void keepStatics() {
		eol = EOL.defaultEol;
		maxKb = GeneralConfig.MAX_FILE_SIZE_TXT_EDITOR_KB;
	}

	@After
	public void restoreStatics() {
		EOL.defaultEol = eol;
		GeneralConfig.MAX_FILE_SIZE_TXT_EDITOR_KB = maxKb;
		UserLanguages.setFolder(null);
	}

	/** A copy of what the version wrote */
	private File data(String version, String name) throws IOException {
		File source = new File("src/test/resources/oldversions/" + version + "/" + name);
		File copy = new File(tmp.newFolder(), source.getName());
		if (source.isDirectory()) {
			FileUtils.copyDirectory(source, copy);
		} else {
			FileUtils.copyFile(source, copy);
		}
		return copy;
	}

	private static INItializer open(File ini) throws IOException {
		INItializer config = new INItializer(INItializer.open(ini));
		config.readConfigIniFile();
		return config;
	}

	private static Map<String, String> options(File ini) throws IOException {
		Map<String, String> options = new TreeMap<String, String>();
		for (Section section : new Wini(ini).values()) {
			for (String name : section.keySet()) {
				if (!ADAPTED.contains(name) && (File.separatorChar == '\\' || !WINDOWS_PATHS.contains(name))) {
					options.put(section.getName() + "." + name, section.get(name));
				}
			}
		}
		return options;
	}

	@Test
	public void everyOptionIsTheSameAfterASave() throws IOException {
		for (String version : ALL) {
			File ini = data(version, "CONFIG.ini");
			Map<String, String> old = options(ini);
			assertTrue(version, old.size() > 100);
			open(ini).writeCurrentConfigIniFile();
			Map<String, String> now = options(ini);
			now.keySet().retainAll(old.keySet()); // the options born later
			assertEquals(version, old, now);
		}
	}

	@Test
	public void theOpenTabsComeBack() throws IOException {
		for (String version : ALL) {
			INItializer config = open(data(version, "CONFIG.ini"));
			assertEquals(version, Arrays.asList("D:\\dati\\a.txt", "D:\\dati\\b.txt"), config.getTextEditorOpt().getOpenedFileList());
			assertEquals(version, Arrays.asList("D:\\dati\\b.txt"), config.getTextEditorOpt().getPinnedFileList());
		}
	}

	@Test
	public void anEmptyListOfFilesDoesNotBecomeTheFolderOfTheApplication() throws IOException {
		File ini = data("0.9.84", "CONFIG.ini"); // it has no favourite workspaces
		Wini empty = new Wini(ini);
		empty.put(INItializer.TEXT_EDITOR_OPT, "lastOpenedFiles", "");
		empty.store();
		open(ini).writeCurrentConfigIniFile();
		INItializer again = open(ini);
		assertEquals(new ArrayList<FileNamed>(), new ArrayList<FileNamed>(again.getTextEditorOpt().favouriteWorkspaces.getList()));
		assertEquals(new ArrayList<FileNamed>(), new ArrayList<FileNamed>(again.getTextEditorOpt().getLastOpenedFiles().getList()));
	}

	/** The look is changed once by the update; what the user chooses afterwards stays, also where an older version had already changed it */
	@Test
	public void theLookIsChangedOnlyOnce() throws IOException {
		String nimbus = "com.sun.java.swing.plaf.nimbus.NimbusLookAndFeel";
		for (String version : ALL) {
			File ini = data(version, "CONFIG.ini");
			migrate(ini);
			INItializer config = open(ini);
			assertTrue(version, config.getGuiOpt().getPreferredStyle().contains("ScreepTDark"));
			config.getGuiOpt().setPreferredStyle(nimbus);
			config.getGuiOpt().applyUiSizePreset(UiSizePreset.MEDIUM);
			config.writeCurrentConfigIniFile();
			byte[] chosen = Files.readAllBytes(ini.toPath());
			migrate(ini);
			assertArrayEquals(version, chosen, Files.readAllBytes(ini.toPath()));
		}
	}

	private static void migrate(File ini) throws IOException {
		INItializer config = open(ini);
		DarkThemeMigration.applyOnce(config);
		DarkThemeMigration.applySmallSizeOnce(config);
		DarkThemeMigration.restoreEditorFontOnce(config);
	}

	@Test
	public void theSettingsOfTheLauncherStay() throws IOException {
		for (String version : ALL) {
			File ini = data(version, "Launcher_Configuration.ini");
			IniFileManager settings = new IniFileManager(ini.getPath());
			settings.initFromINIFile();
			assertEquals(version, "-Xmx3000m -Xms48m", settings.JVM_MEMORY_OPTIONS);
			assertEquals(version, "0.9.136".equals(version) ? " -Xss6m" : " -Xss4m", settings.JVM_STACK_SIZE);
			assertEquals(version, "ScreepT_" + version + ".jar", settings.MAIN_JAR_FILE);
			assertEquals(version, "1.25", settings.GUI_SCALE_ARG_VALUE);
			assertTrue(version, settings.hideNStartDirect);
			settings.writeValueToIniConfiguration(IniFileManager.INI_JVM_OPT, "memoryArgs", "-Xmx2000m -Xms128m"); // the old default, now a choice
			IniFileManager again = new IniFileManager(ini.getPath());
			again.initFromINIFile();
			assertEquals(version, "-Xmx2000m -Xms128m", again.JVM_MEMORY_OPTIONS);
		}
	}

	private static List<String> texts(QuickNotesStore store) {
		List<String> texts = new ArrayList<String>();
		for (QuickNote note : store.getNotes()) {
			texts.add((note.isDone() ? "x " : "- ") + note.getText() + " " + note.getCreated() + " " + note.getTags());
		}
		return texts;
	}

	@Test
	public void theQuickNotesStay() throws IOException {
		for (String version : ALL) {
			File file = new File(data(version, "notes"), "quick_notes.md");
			QuickNotesStore store = new QuickNotesStore(file);
			List<String> texts = texts(store);
			assertEquals(version, 11, texts.size());
			assertTrue(version, store.isCompletedCollapsed());
			assertTrue(version, texts.toString().contains("due righe\nseconda \\n non a capo C:\\new\\temp 20"));
			assertTrue(version, texts.toString().contains("fine <!-- 2020-01-01T10:00 tags=z --> 20"));
			store.changed();
			store.flush();
			assertEquals(version, texts, texts(new QuickNotesStore(file)));
		}
	}

	@Test
	public void theWorkspacesOfTheNotesStay() throws IOException {
		for (String version : WITH_EDITOR_FILES) {
			QuickNotesWorkspaces workspaces = new QuickNotesWorkspaces(data(version, "workspaces"));
			List<String> names = new ArrayList<String>();
			for (String id : workspaces.ids()) {
				names.add(workspaces.name(id));
				assertEquals(version, 1, workspaces.store(id).getNotes().size());
			}
			assertEquals(version, Arrays.asList("Principale", "Casa, \"e\" = pi\u00F9", "Altro: # !", "Terzo nuovo"), names);
			assertEquals(version, "Altro: # !", workspaces.name(workspaces.currentId()));
		}
	}

	@Test
	public void thePresetsOfTheImagesStay() throws IOException {
		for (String version : ALL) {
			File preset = new File(data(version, "image"), "p.properties");
			Properties old = new Properties();
			try (java.io.InputStream in = Files.newInputStream(preset.toPath())) {
				old.load(in);
			}
			ImageSettings settings = new ImageSettings();
			ImageSettingsStore.load(preset, settings, false);
			assertEquals("a filter of this version has no longer its name", 54, settings.filters.size());
			Properties now = ImageSettingsStore.toProperties(settings);
			now.keySet().retainAll(old.keySet());
			assertEquals(version, old, now);
		}
	}

	@Test
	public void theMacrosTheLanguagesAndTheTemplatesStay() throws IOException {
		for (String version : WITH_EDITOR_FILES) {
			File folder = data(version, "editor");

			MacroLibrary macros = new MacroLibrary(new File(folder, "Macros"));
			assertEquals(version, Arrays.asList("La mia macro"), macros.names());
			assertEquals(version, 3, macros.load("La mia macro").getMacroRecords().size());
			assertEquals(version, KeyEvent.VK_F7, macros.keys().get("La mia macro").toKeyStroke().getKeyCode());
			assertTrue(version, (macros.keys().get("La mia macro").toKeyStroke().getModifiers() & InputEvent.ALT_DOWN_MASK) != 0);

			UserLanguages.setFolder(new File(folder, "udl"));
			assertEquals(version, 2, UserLanguages.all().size());
			UserLanguage language = UserLanguages.byName("Mio, lingua = x");
			assertNotNull(version, language);
			assertEquals(version, Arrays.asList("se", "pi\u00F9", "fine:"), language.keywords);
			assertEquals(version, "\"'`\\", language.stringDelimiters);
			UserLanguages.save(language);
			assertEquals("replaced, not added: " + version, 2, new File(folder, "udl").list().length);

			AtomicReference<String> recent = new AtomicReference<String>("");
			TemplateLibrary templates = new TemplateLibrary(new File(folder, "Templates"), recent::get, recent::set);
			assertEquals(version, 2, templates.list().size());
			assertEquals(version, "class ${nome} {\n\t\u00E0\n}\n", templates.read(templates.find("Modello uno.java")));
		}
	}
}
