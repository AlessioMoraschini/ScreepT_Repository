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
package gui.texteditor.commons.om;

import java.awt.event.ActionEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.WeakHashMap;

import javax.swing.AbstractAction;
import javax.swing.InputMap;
import javax.swing.KeyStroke;

import org.apache.log4j.Logger;
import org.fife.ui.rtextarea.Macro;
import org.fife.ui.rtextarea.RTextArea;

import gui.texteditor.commons.om.EditorKeymap.Stroke;
import resources.GeneralConfig;
import various.common.light.files.FileWorker;
import various.common.light.files.UserProperties;

/**
 * Macros saved with a name, one file each in a folder (the format of the text area), and the key that plays each of them.
 * The keys are bound in the input map of every registered text area and follow the changes at once.
 */
public final class MacroLibrary {

	private static final Logger logger = Logger.getLogger(MacroLibrary.class);

	public static final String EXTENSION = ".macro";
	public static final int MAX_REPEAT = 10000;
	static final String ACTION_PREFIX = "screept.macro:";
	private static final String KEYS_FILE = "shortcuts.properties";
	private static final String INVALID_CHARS = "\\/:*?\"<>|";

	private static MacroLibrary shared;

	private final File folder;
	private final Set<ColumnTextArea> areas = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<ColumnTextArea, Boolean>()));
	/** Keys bound by the last refresh, to unbind them when something changes */
	private final Map<String, KeyStroke> applied = new HashMap<String, KeyStroke>();

	public MacroLibrary(File folder) {
		this.folder = folder;
	}

	/** The library of the application, next to the templates */
	public static synchronized MacroLibrary shared() {
		if (shared == null) {
			shared = new MacroLibrary(new File(resourcesFolder(), "Macros"));
		}
		return shared;
	}

	/** Folder of the user data of the application (the one with the templates), also used for the user languages */
	public static File resourcesFolder() {
		String templates = GeneralConfig.TEMPLATES_FOLDER;
		File base = templates == null ? null : new File(templates).getParentFile();
		return base != null ? base : new File("Resources_ScreepT");
	}

	public File getFolder() {
		return folder;
	}

	/** Name to use for a file, or null when it is empty or has characters that a file name cannot have */
	public static String cleanName(String name) {
		String clean = name == null ? "" : name.trim();
		if (clean.isEmpty() || clean.length() > 60 || clean.startsWith(".") || clean.endsWith(".")) {
			return null;
		}
		for (char c : clean.toCharArray()) {
			if (c < 32 || INVALID_CHARS.indexOf(c) >= 0) {
				return null;
			}
		}
		return clean;
	}

	private File fileOf(String name) {
		return new File(folder, name + EXTENSION);
	}

	/** Names of the saved macros, sorted (case insensitive) */
	public List<String> names() {
		List<String> names = new ArrayList<String>();
		File[] files = folder.listFiles();
		if (files != null) {
			for (File f : files) {
				if (f.isFile() && f.getName().toLowerCase(Locale.ROOT).endsWith(EXTENSION)) {
					names.add(f.getName().substring(0, f.getName().length() - EXTENSION.length()));
				}
			}
		}
		Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
		return names;
	}

	public boolean exists(String name) {
		String clean = cleanName(name);
		return clean != null && fileOf(clean).isFile();
	}

	/** Saves the macro under the name (replacing the one with the same name). Returns false when the name or the macro is not valid */
	public boolean save(String name, Macro macro) throws IOException {
		String clean = cleanName(name);
		if (clean == null || macro == null || macro.getMacroRecords().isEmpty()) {
			return false;
		}
		Files.createDirectories(folder.toPath());
		macro.setName(clean);
		File written = File.createTempFile("macro", ".xml"); // the library only writes to a file, in place
		try {
			macro.saveToFile(written);
			FileWorker.saveSafely(fileOf(clean), out -> Files.copy(written.toPath(), out));
		} finally {
			written.delete();
		}
		return true;
	}

	public Macro load(String name) throws IOException {
		return new Macro(fileOf(name));
	}

	public void delete(String name) throws IOException {
		Map<String, Stroke> keys = readKeys(); // read before the file goes: only the keys of existing macros are listed
		Files.deleteIfExists(fileOf(name).toPath());
		if (keys.remove(name) != null) {
			storeKeys(keys);
			refresh();
		}
	}

	/** Key assigned to each macro (only the ones that have one, and still exist) */
	public Map<String, Stroke> keys() {
		try {
			return readKeys();
		} catch (IOException e) {
			logger.warn("Cannot read the macro keys", e);
			return new LinkedHashMap<String, Stroke>();
		}
	}

	private Map<String, Stroke> readKeys() throws IOException {
		Map<String, Stroke> keys = new LinkedHashMap<String, Stroke>();
		Properties p = UserProperties.read(new File(folder, KEYS_FILE));
		if (p == null) {
			logger.warn("The file of the macro keys is damaged");
		} else {
			List<String> names = new ArrayList<String>(p.stringPropertyNames());
			Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
			for (String name : names) {
				Stroke s = Stroke.parse(p.getProperty(name));
				if (s != null && fileOf(name).isFile()) {
					keys.put(name, s);
				}
			}
		}
		return keys;
	}

	/** Assigns the key to the macro (null removes it). The key must be free: see {@link #conflict} */
	public void setKey(String name, Stroke stroke) throws IOException {
		Map<String, Stroke> keys = readKeys(); // if it cannot be read now nothing is written: the other keys would be lost
		if (stroke == null) {
			keys.remove(name);
		} else {
			keys.put(name, stroke);
		}
		storeKeys(keys);
		refresh();
	}

	private void storeKeys(Map<String, Stroke> keys) throws IOException {
		Files.createDirectories(folder.toPath());
		Properties p = new Properties();
		for (Map.Entry<String, Stroke> e : keys.entrySet()) {
			p.setProperty(e.getKey(), e.getValue().serialize());
		}
		UserProperties.save(new File(folder, KEYS_FILE), p, null);
	}

	/**
	 * Why the key cannot be used for the macro, as an id of the language pack, or null when it is free.
	 * @param area text area whose input map is checked too (the defaults of the text area), or null
	 */
	public String conflict(String name, Stroke s, ColumnTextArea area) {
		String basic = EditorKeymap.basicConflict(s);
		if (basic != null) {
			return basic;
		}
		if (EditorKeymap.usedByAction(s)) {
			return "keys.err_in_use";
		}
		for (Map.Entry<String, Stroke> other : keys().entrySet()) {
			if (!other.getKey().equals(name) && other.getValue().equals(s)) {
				return "keys.err_in_use";
			}
		}
		if (area != null) {
			Object bound = area.getInputMap().get(s.toKeyStroke());
			if (bound != null && !"none".equals(bound.toString()) && !bound.toString().startsWith(ACTION_PREFIX)) {
				return "keys.err_in_use";
			}
		}
		return null;
	}

	/** Text area on which the keys of the macros work (called once for each text area) */
	public void register(ColumnTextArea area) {
		areas.add(area);
		Map<String, Stroke> keys = keys();
		bind(area, keys);
		if (applied.isEmpty()) {
			remember(keys);
		}
	}

	private void remember(Map<String, Stroke> keys) {
		applied.clear();
		for (Map.Entry<String, Stroke> e : keys.entrySet()) {
			applied.put(e.getKey(), e.getValue().toKeyStroke());
		}
	}

	/** Binds again the keys of the macros in all the text areas, after a change */
	public void refresh() {
		Map<String, Stroke> keys = keys();
		synchronized (areas) {
			for (ColumnTextArea area : new ArrayList<ColumnTextArea>(areas)) {
				bind(area, keys);
			}
		}
		remember(keys);
	}

	private void bind(final ColumnTextArea area, Map<String, Stroke> keys) {
		InputMap im = area.getInputMap();
		for (Map.Entry<String, KeyStroke> old : applied.entrySet()) {
			im.remove(old.getValue());
			area.getActionMap().remove(ACTION_PREFIX + old.getKey());
		}
		for (final Map.Entry<String, Stroke> e : keys.entrySet()) {
			im.put(e.getValue().toKeyStroke(), ACTION_PREFIX + e.getKey());
			area.getActionMap().put(ACTION_PREFIX + e.getKey(), new AbstractAction() {
				@Override
				public void actionPerformed(ActionEvent ev) {
					play(area, e.getKey(), 1);
				}
			});
		}
	}

	/**
	 * Plays the saved macro on the text area, one or more times: all of it is one step for undo.
	 * It does nothing (false) while another macro is being recorded, or when the macro cannot be read.
	 */
	public boolean play(ColumnTextArea area, String name, int times) {
		if (RTextArea.isRecordingMacro()) {
			return false;
		}
		Macro macro;
		try {
			macro = load(name);
		} catch (IOException | RuntimeException e) {
			logger.warn("Cannot load the macro " + name, e);
			return false;
		}
		if (macro.getMacroRecords().isEmpty()) {
			return false;
		}
		Macro recorded = RTextArea.getCurrentMacro(); // the one just recorded stays ready to be played or saved
		RTextArea.loadMacro(macro);
		int count = Math.max(1, Math.min(MAX_REPEAT, times));
		area.beginAtomicEdit();
		try {
			for (int i = 0; i < count; i++) {
				area.playbackLastMacro();
			}
		} finally {
			area.endAtomicEdit();
			RTextArea.loadMacro(recorded);
		}
		return true;
	}
}
