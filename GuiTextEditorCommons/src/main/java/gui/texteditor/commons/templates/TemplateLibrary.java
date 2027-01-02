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
package gui.texteditor.commons.templates;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import gui.texteditor.commons.om.SupportedFileTextEditor;
import various.common.light.files.EncodingDetector;
import various.common.light.files.FileWorker;

/**
 * The templates folder: one text file per template, the file name is the template name.
 * Keeps the most recently used names (pipe separated, in an ini value) and caches the texts by modification time.
 */
public final class TemplateLibrary {

	public static final int MAX_RECENT = 12;
	public static final String DEFAULT_EXTENSION = "txt";
	private static final String INVALID_CHARS = "\\/:*?\"<>|";

	private final File folder;
	private final Supplier<String> recentReader;
	private final Consumer<String> recentWriter;
	private final Map<File, Cached> cache = new HashMap<>();

	public TemplateLibrary(File folder, Supplier<String> recentReader, Consumer<String> recentWriter) {
		this.folder = folder;
		this.recentReader = recentReader != null ? recentReader : () -> "";
		this.recentWriter = recentWriter != null ? recentWriter : value -> { };
	}

	public File getFolder() {
		return folder;
	}

	/** One template: its file and the name shown (file name without extension) */
	public static final class Template {
		public final File file;
		public final String name;
		public final String extension;

		Template(File file) {
			this.file = file;
			String fileName = file.getName();
			int dot = fileName.lastIndexOf('.');
			this.name = dot > 0 ? fileName.substring(0, dot) : fileName;
			this.extension = dot > 0 ? fileName.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
		}

		public String fileName() {
			return file.getName();
		}

		@Override
		public String toString() {
			return fileName();
		}
	}

	private static final class Cached {
		final long modified;
		final long length;
		final String text;

		Cached(long modified, long length, String text) {
			this.modified = modified;
			this.length = length;
			this.text = text;
		}
	}

	/** Templates of the folder, sorted by name (case insensitive) */
	public List<Template> list() {
		List<Template> templates = new ArrayList<>();
		File[] files = folder.listFiles();
		if (files == null) {
			return templates;
		}
		for (File file : files) {
			if (file.isFile() && isSupported(extensionOf(file.getName()))) {
				templates.add(new Template(file));
			}
		}
		templates.sort((a, b) -> a.fileName().compareToIgnoreCase(b.fileName()));
		return templates;
	}

	public Template find(String fileName) {
		for (Template template : list()) {
			if (template.fileName().equalsIgnoreCase(fileName)) {
				return template;
			}
		}
		return null;
	}

	/** Text of the template with line feeds only (as the editor documents), without BOM */
	public synchronized String read(Template template) throws IOException {
		File file = template.file;
		Cached cached = cache.get(file);
		if (cached != null && cached.modified == file.lastModified() && cached.length == file.length()) {
			return cached.text;
		}
		String text = decode(file);
		cache.put(file, new Cached(file.lastModified(), file.length(), text));
		return text;
	}

	/** Text of the template or an empty string when it can't be read (previews) */
	public String readQuietly(Template template) {
		try {
			return read(template);
		} catch (IOException | RuntimeException e) {
			return "";
		}
	}

	/** File of a template name typed by the user (".txt" added when the extension is missing or not editable), null when the name is not valid */
	public File fileFor(String name) {
		String clean = name == null ? "" : name.trim();
		if (clean.isEmpty() || clean.startsWith(".") || clean.endsWith(".")) {
			return null;
		}
		for (char c : clean.toCharArray()) {
			if (c < 32 || INVALID_CHARS.indexOf(c) >= 0) {
				return null;
			}
		}
		if (!isSupported(extensionOf(clean))) {
			clean = clean + "." + DEFAULT_EXTENSION;
		}
		return new File(folder, clean);
	}

	/** Writes the template (UTF-8, line feeds as given), creating the folder if needed */
	public Template save(File file, String text) throws IOException {
		Files.createDirectories(folder.toPath());
		FileWorker.saveSafely(file, out -> out.write((text == null ? "" : text).getBytes(StandardCharsets.UTF_8)));
		Template template = new Template(file);
		touch(template);
		return template;
	}

	/** Copies a file into the templates, with a free name ("name (2).ext") when one with the same name exists */
	public Template importFile(File source) throws IOException {
		String text = decode(source);
		File target = fileFor(source.getName());
		if (target == null) {
			throw new IOException("Invalid template name: " + source.getName());
		}
		return save(freeName(target), text);
	}

	public Template rename(Template template, File target) throws IOException {
		boolean exists = target.exists();
		if (exists && !Files.isSameFile(target.toPath(), template.file.toPath())) {
			throw new IOException("A template named " + target.getName() + " already exists");
		}
		if (!exists) {
			Files.move(template.file.toPath(), target.toPath());
		} else if (!template.file.renameTo(target)) { // only the case changes: Files.move does nothing, it is the same file
			throw new IOException(template.fileName());
		}
		cache.remove(template.file);
		List<String> recent = recent();
		int index = indexOfIgnoreCase(recent, template.fileName());
		if (index >= 0) {
			recent.set(index, target.getName());
			writeRecent(recent);
		}
		return new Template(target);
	}

	public void delete(Template template) throws IOException {
		Files.delete(template.file.toPath());
		cache.remove(template.file);
		List<String> recent = recent();
		int index = indexOfIgnoreCase(recent, template.fileName());
		if (index >= 0) {
			recent.remove(index);
			writeRecent(recent);
		}
	}

	// ------------------------------------------------------------------ recently used

	/** Most recently used file names, newest first */
	public List<String> recent() {
		List<String> names = new ArrayList<>();
		String value = recentReader.get();
		if (value == null) {
			return names;
		}
		for (String name : value.split("\\|")) {
			String clean = name.trim();
			if (!clean.isEmpty() && indexOfIgnoreCase(names, clean) < 0) {
				names.add(clean);
			}
		}
		return names;
	}

	/** Position in the recently used list, Integer.MAX_VALUE when never used */
	public int recentRank(Template template, List<String> recent) {
		int index = indexOfIgnoreCase(recent, template.fileName());
		return index < 0 ? Integer.MAX_VALUE : index;
	}

	public void touch(Template template) {
		List<String> recent = recent();
		int index = indexOfIgnoreCase(recent, template.fileName());
		if (index >= 0) {
			recent.remove(index);
		}
		recent.add(0, template.fileName());
		writeRecent(recent);
	}

	private void writeRecent(List<String> recent) {
		List<String> kept = recent.size() > MAX_RECENT ? recent.subList(0, MAX_RECENT) : recent;
		recentWriter.accept(String.join("|", kept));
	}

	// ------------------------------------------------------------------ helpers

	/** A template written by another program can be in ANSI or UTF-16: read as UTF-8 its accents were lost */
	private static String decode(File file) throws IOException {
		byte[] bytes = Files.readAllBytes(file.toPath());
		return normalize(new String(bytes, EncodingDetector.detect(bytes, bytes.length, EncodingDetector.DEFAULT, true)));
	}

	static String normalize(String text) {
		String clean = text.startsWith("﻿") ? text.substring(1) : text;
		return clean.replace("\r\n", "\n").replace('\r', '\n');
	}

	private File freeName(File target) {
		if (!target.exists()) {
			return target;
		}
		Template parts = new Template(target);
		String suffix = parts.extension.isEmpty() ? "" : "." + parts.extension;
		for (int i = 2; ; i++) {
			File candidate = new File(folder, parts.name + " (" + i + ")" + suffix);
			if (!candidate.exists()) {
				return candidate;
			}
		}
	}

	private static String extensionOf(String fileName) {
		int dot = fileName.lastIndexOf('.');
		return dot > 0 ? fileName.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
	}

	private static boolean isSupported(String extension) {
		if (extension.isEmpty()) {
			return false;
		}
		for (String supported : SupportedFileTextEditor.getSupportedExtensions()) {
			if (supported.equalsIgnoreCase(extension)) {
				return true;
			}
		}
		return false;
	}

	private static int indexOfIgnoreCase(List<String> names, String name) {
		for (int i = 0; i < names.size(); i++) {
			if (names.get(i).equalsIgnoreCase(name)) {
				return i;
			}
		}
		return -1;
	}
}
