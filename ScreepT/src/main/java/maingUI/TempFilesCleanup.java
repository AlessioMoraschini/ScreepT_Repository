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

import java.io.File;
import org.apache.commons.io.FileUtils;
import resources.GeneralConfig;
import various.common.light.files.FileWorker;
import various.common.light.utility.log.SafeLogger;

/**
 * Shutdown tasks that erase decrypted and temporary files.
 */
public final class TempFilesCleanup {

	private static final SafeLogger logger = new SafeLogger(TempFilesCleanup.class);

	private TempFilesCleanup() {
	}

	public static Runnable tempDecryptedEraser() {
		return new Runnable() {

			@Override
			public void run() {
				File[] decryptedList = GeneralConfig.TEMP_DECRIPTED_ROOT.listFiles();
				if (decryptedList!= null && decryptedList.length!=0) {
					// while there are temp decripted delete them
					for (File temp : decryptedList) {
						logger.info("Deleting current temp file: " + temp);
						FileUtils.deleteQuietly(temp);
					}
				} else {
					logger.info("Nothing to delete!");
				}
				// now delete temp folder, and retry if something has not been deleted
				FileWorker.deleteDirContentInclRoot(GeneralConfig.TEMP_DECRIPTED_ROOT);
			}
		};
	}

	public static Runnable tempFilesEraser() {
		return new Runnable() {

			@Override
			public void run() {
				File[] tempFilesList = GeneralConfig.TEMP_DIRECTORY_FILE.listFiles();
				if (tempFilesList!= null && tempFilesList.length!=0) {
					// while there are temp decripted delete them
					for (File temp : tempFilesList) {
						logger.info("Deleting current temp file: " + temp);
						FileUtils.deleteQuietly(temp);
					}
				} else {
					logger.info("Nothing to delete!");
				}
				// now delete temp folder, and retry if something has not been deleted
				FileWorker.deleteDirContentRecursive(GeneralConfig.TEMP_DIRECTORY_FILE);
			}
		};
	}
}
