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
package gui.texteditor.commons.udl;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

import org.apache.log4j.Logger;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rsyntaxtextarea.TokenMaker;
import org.fife.ui.rsyntaxtextarea.TokenMakerFactory;

import gui.texteditor.commons.om.MacroLibrary;
import various.common.light.files.FileWorker;

/**
 * The languages defined by the user (one {@code .udl} file each in the user folder): list, save, delete, and the link with the
 * text areas. A language gets the syntax style {@code text/udl-<name>}; the token maker factory of the text areas is replaced
 * once by one that also knows these styles.
 */
public final class UserLanguages {

	private static final Logger logger = Logger.getLogger(UserLanguages.class);

	public static final String EXTENSION = ".udl";
	public static final String STYLE_PREFIX = "text/udl-";

	private static volatile Map<String, UserLanguage> languages = new LinkedHashMap<String, UserLanguage>();
	private static volatile File folder;
	private static boolean installed;

	private UserLanguages() {
	}

	public static File folder() {
		File f = folder;
		return f != null ? f : new File(MacroLibrary.resourcesFolder(), "UserLanguages");
	}

	/** For tests: where the languages are stored and read from */
	public static void setFolder(File newFolder) {
		folder = newFolder;
		reload();
	}

	/** Makes the text areas created from now on know the user languages (once), and reads them */
	public static synchronized void install() {
		if (!installed) {
			installed = true;
			if (!(TokenMakerFactory.getDefaultInstance() instanceof Factory)) {
				TokenMakerFactory.setDefaultInstance(new Factory(TokenMakerFactory.getDefaultInstance()));
			}
			reload();
		}
	}

	/** Reads the folder again */
	public static void reload() {
		Map<String, UserLanguage> loaded = new LinkedHashMap<String, UserLanguage>();
		File[] files = folder().listFiles();
		if (files != null) {
			List<File> sorted = new ArrayList<File>();
			for (File f : files) {
				if (f.isFile() && f.getName().toLowerCase(Locale.ROOT).endsWith(EXTENSION)) {
					sorted.add(f);
				}
			}
			Collections.sort(sorted);
			for (File f : sorted) {
				UserLanguage language = read(f);
				if (language != null) {
					loaded.put(language.name.toLowerCase(Locale.ROOT), language);
				}
			}
		}
		languages = loaded;
	}

	public static List<UserLanguage> all() {
		return new ArrayList<UserLanguage>(languages.values());
	}

	public static UserLanguage byName(String name) {
		return name == null ? null : languages.get(name.trim().toLowerCase(Locale.ROOT));
	}

	public static String styleOf(UserLanguage language) {
		return STYLE_PREFIX + language.name.toLowerCase(Locale.ROOT);
	}

	public static UserLanguage byStyle(String style) {
		return style != null && style.startsWith(STYLE_PREFIX) ? languages.get(style.substring(STYLE_PREFIX.length())) : null;
	}

	/** Language that has the extension of the file (the first one when several have it), or null */
	public static UserLanguage forFile(File file) {
		if (file == null) {
			return null;
		}
		String name = file.getName();
		int dot = name.lastIndexOf('.');
		if (dot < 0 || dot == name.length() - 1) {
			return null;
		}
		String extension = name.substring(dot + 1);
		for (UserLanguage l : languages.values()) {
			if (l.hasExtension(extension)) {
				return l;
			}
		}
		return null;
	}

	/** Gives the text area the language of the file when it is one of the user's. Returns true when it did */
	public static boolean applyIfMatches(RSyntaxTextArea area, File file) {
		UserLanguage language = forFile(file);
		if (language == null) {
			return false;
		}
		String style = styleOf(language);
		if (!style.equals(area.getSyntaxEditingStyle())) {
			area.setSyntaxEditingStyle(style);
		}
		return true;
	}

	/** Writes the language (replacing the one with the same name) and reads the folder again */
	public static void save(UserLanguage language) throws IOException {
		Files.createDirectories(folder().toPath());
		File file = fileOf(language);
		FileWorker.saveSafely(file, out -> language.toProperties().store(new OutputStreamWriter(out, StandardCharsets.UTF_8), null)); // store flushes it
		reload();
	}

	/** Same, for a language that had another name: the old one goes away, once the new one is written */
	public static void rename(UserLanguage old, UserLanguage language) throws IOException {
		save(language);
		if (!old.name.equalsIgnoreCase(language.name)) {
			delete(old);
		}
	}

	public static void delete(UserLanguage language) throws IOException {
		Files.deleteIfExists(fileOf(language).toPath());
		reload();
	}

	/** The file that already has the language, else a free one: "C++" and "C#" give the same file name, and one would replace the other */
	private static File fileOf(UserLanguage language) {
		File[] files = folder().listFiles();
		if (files != null) {
			for (File f : files) {
				if (f.isFile() && f.getName().toLowerCase(Locale.ROOT).endsWith(EXTENSION)) {
					UserLanguage stored = read(f);
					if (stored != null && stored.name.equalsIgnoreCase(language.name)) {
						return f;
					}
				}
			}
		}
		File free = new File(folder(), language.fileBaseName() + EXTENSION);
		for (int i = 2; free.exists(); i++) {
			free = new File(folder(), language.fileBaseName() + "_" + i + EXTENSION);
		}
		return free;
	}

	private static UserLanguage read(File f) {
		Properties p = new Properties();
		try (InputStream in = new FileInputStream(f)) {
			p.load(new java.io.InputStreamReader(in, StandardCharsets.UTF_8));
			return UserLanguage.fromProperties(p);
		} catch (IOException | RuntimeException e) {
			logger.warn("Cannot read the user language " + f.getName(), e);
			return null;
		}
	}

	/** The factory of the text areas, with the user languages added to the ones of the library */
	private static final class Factory extends TokenMakerFactory {

		private final TokenMakerFactory library;

		Factory(TokenMakerFactory library) {
			this.library = library;
		}

		@Override
		protected TokenMaker getTokenMakerImpl(String key) {
			UserLanguage language = byStyle(key);
			return language != null ? new UdlTokenMaker(language) : library.getTokenMaker(key);
		}

		@Override
		public Set<String> keySet() {
			Set<String> keys = new HashSet<String>(library.keySet());
			for (UserLanguage l : languages.values()) {
				keys.add(styleOf(l));
			}
			return keys;
		}
	}
}
