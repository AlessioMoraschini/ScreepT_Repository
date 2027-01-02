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
package screept.gui.utils.texteditor;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.ini4j.Wini;

import initializer.configs.impl.INItializer;
import resources.GeneralConfig;
import various.common.light.files.EncodingDetector;
import various.common.light.files.FileVarious;
import various.common.light.utility.log.SafeLogger;
import various.common.light.om.QuotedList;

/**
 * The texts never saved in a file, put aside at the exit for the next start. All the ScreepT of the user (other versions, USB sticks,
 * two open together) keep them in the same folder: who finds one that it does not know leaves it there, however old it looks.
 */
public final class DraftFiles {

	private static final SafeLogger logger = new SafeLogger(DraftFiles.class);

	private static final String KEY = "loadedTempFilesAtStart";
	/** The second one is of the versions up to 0.9.136, that empty it at every start: nothing is written there any more */
	private static final String[] FOLDERS = { "COMMON_DATA/DRAFTS", "COMMON_DATA/TXT" };
	private static final String LOCK = "COMMON_DATA/drafts.lock";
	private static final long LOCK_WAIT_MS = 2000;

	private DraftFiles() {
	}

	/**
	 * Writes which drafts the next start opens, in the settings that it reads (others can be in use now). The ones already in the list that
	 * are of no tab stay: they did not open, or another ScreepT open now put them there.
	 *
	 * @param drafts to open again
	 * @param ofTabs every draft of the tabs, also the ones not to open any more
	 * @return false if the list could not be written: the next start will not know of them
	 */
	public static boolean remember(INItializer config, List<File> drafts, Collection<File> ofTabs) {
		try (RandomAccessFile lock = lock()) {
			return write(config, drafts, ofTabs);
		} catch (IOException e) { // from the close: the list is written, or it would be false
			logger.warn("Cannot close the lock of the drafts", e);
			return true;
		}
	}

	/**
	 * Two ScreepT that close together would each write the list without the drafts of the other. The system frees the lock of a program
	 * that ended, in any way; who waits too long goes on without it.
	 *
	 * @return to be closed; null without the lock
	 */
	private static RandomAccessFile lock() {
		RandomAccessFile file = null;
		try {
			File path = new File(GeneralConfig.USER_PERSONAL_DIR_SCREEPT_ROOT_FOLDER, LOCK);
			Files.createDirectories(path.getParentFile().toPath());
			file = new RandomAccessFile(path, "rw");
			long end = System.nanoTime() + LOCK_WAIT_MS * 1000000;
			while (!isLocked(file)) {
				if (System.nanoTime() > end) {
					logger.warn("The list of the drafts is in use by another ScreepT, written anyway");
					break;
				}
				Thread.sleep(20);
			}
		} catch (IOException | RuntimeException e) {
			logger.warn("The list of the drafts is written without a lock", e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		return file;
	}

	private static boolean isLocked(RandomAccessFile file) throws IOException {
		try {
			return file.getChannel().tryLock() != null;
		} catch (OverlappingFileLockException e) { // another thread of this program
			return false;
		}
	}

	private static boolean write(INItializer config, List<File> drafts, Collection<File> ofTabs) {
		Set<File> list = new LinkedHashSet<>(listed());
		list.removeAll(canonical(ofTabs));
		list.addAll(canonical(drafts));
		String value = config.listToString(FileVarious.filesToPathList(new ArrayList<>(list)));
		File atStart = new File(GeneralConfig.DEFAULT_INI);
		if (canonical(config.getIniFile().getFile()).equals(canonical(atStart))) {
			return config.writeSingleValue(INItializer.TEXT_EDITOR_OPT, KEY, value);
		}
		try {
			Wini settings = INItializer.open(atStart);
			settings.put(INItializer.TEXT_EDITOR_OPT, KEY, value);
			INItializer.save(settings);
			return true;
		} catch (IOException | RuntimeException e) {
			logger.error("Cannot write the list of the drafts in " + atStart, e);
			return false;
		}
	}

	/** The drafts of the list that are still on the disk */
	private static List<File> listed() {
		List<File> files = new ArrayList<>();
		try {
			String list = INItializer.open(new File(GeneralConfig.DEFAULT_INI)).get(INItializer.TEXT_EDITOR_OPT, KEY);
			for (String path : QuotedList.split(list == null ? "" : list, ",")) {
				if (new File(path).isFile()) { // an empty path is the folder in use
					files.add(canonical(new File(path)));
				}
			}
		} catch (IOException | RuntimeException e) {
			logger.error("Cannot read the list of the drafts", e);
		}
		return files;
	}

	/**
	 * The text of a draft. This version writes UTF-8, the old ones used the encoding of the preferences: all the bytes are looked at, an
	 * accent can be after the sample of {@link EncodingDetector}.
	 */
	public static String read(File draft) throws IOException {
		byte[] bytes = Files.readAllBytes(draft.toPath());
		boolean plain = true; // the same in UTF-8 and in every single byte encoding; with zeros it can be UTF-16
		for (int i = 0; i < bytes.length && plain; i++) {
			plain = bytes[i] > 0;
		}
		return new String(bytes, plain ? "UTF-8" : EncodingDetector.detect(bytes, bytes.length, System.getProperty("file.encoding"), true));
	}

	/**
	 * Tells in the log how many drafts are of no tab and not in the list. They are never deleted: the list of another ScreepT can have them,
	 * and their date depends on the clock.
	 */
	public static void logUnknown(Collection<File> ofTabs) {
		Set<File> known = canonical(ofTabs);
		known.addAll(listed());
		for (String name : FOLDERS) {
			File folder = new File(GeneralConfig.USER_PERSONAL_DIR_SCREEPT_ROOT_FOLDER, name);
			File[] found = folder.listFiles(File::isFile);
			int unknown = 0;
			for (File draft : found == null ? new File[0] : found) {
				unknown += known.contains(canonical(draft)) ? 0 : 1;
			}
			if (unknown > 0) {
				logger.warn(unknown + " drafts not in the list of this ScreepT (another one, or an old version, left them) in " + folder);
			}
		}
	}

	private static File canonical(File file) {
		return FileVarious.getCanonicalFileSafe(file.getPath());
	}

	private static Set<File> canonical(Collection<File> files) {
		Set<File> all = new HashSet<>();
		for (File file : files) {
			all.add(canonical(file));
		}
		return all;
	}
}
