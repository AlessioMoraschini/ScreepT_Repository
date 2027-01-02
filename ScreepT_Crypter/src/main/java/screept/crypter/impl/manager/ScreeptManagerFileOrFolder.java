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
package screept.crypter.impl.manager;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.JComponent;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.CryptoKey;
import screept.crypter.engine.CryptoProfile;
import screept.crypter.engine.FileCrypter;
import screept.crypter.engine.FileProgress;
import screept.crypter.engine.Identity;
import screept.crypter.impl.aes.AESException;
import screept.crypter.impl.aes.AesCipher;
import screept.crypter.impl.steg.STEGException;
import screept.crypter.impl.steg.StegCipher;
import screept.crypter.om.CrypterResultDTO;
import screept.crypter.util.ScreeptUtils;
import screept.crypter.util.UpdateProgressPanelCrypter;
import various.common.light.gui.dialogs.msg.JOptionHelper;
import various.common.light.i18n.I18n;
import various.common.light.utility.log.SafeLogger;

/**
 * Encrypts and decrypts a file or a whole folder: the facade used by the crypter GUI.
 * <ul>
 * <li>Engine modes ({@link CryptoMode#profile} not null) go to {@link FileCrypter}: authenticated, the algorithms are
 * written in the file header, so decryption recognises them whatever mode is selected.</li>
 * <li>Legacy modes (AES-CBC and/or key image) go to {@link ScreeptManager}, one file at a time, walking the folders.</li>
 * </ul>
 * What happened is in {@link #getOutputStats()}: the GUI shows it after every operation.
 */
public class ScreeptManagerFileOrFolder {

	static SafeLogger logger = new SafeLogger(ScreeptManagerFileOrFolder.class);

	private static final String OK_MSG = "Operation completed succesfully :)";
	private static final String KO_MSG = "Something went wrong :(";
	private static final String NO_DEST_MSG = "No directory selected, export aborted!";
	private static final String IO_HINT = "IO error, remember that the destination cannot be inside the source";

	private String tempFolderInternalPath = null;
	private String TEMP_DECRIPTED_ROOT_PATH = defaultTempDecryptedPath();

	/** Same place as GeneralConfig.TEMP_DECRIPTED_ROOT_PATH: never the Desktop, which may be synced to a cloud */
	private static String defaultTempDecryptedPath() {
		String local = System.getenv("LOCALAPPDATA");
		File dir = local != null && !local.trim().isEmpty() ? new File(local, "ScreepT") : new File(System.getProperty("user.home"), ".screept");
		return new File(dir, "decrypted_tempFiles").getAbsolutePath();
	}

	/** Legacy manager of the last operation (null for engine modes): the GUI stops its progress updater */
	public ScreeptManager screepTManager;
	private boolean shuffle = false;
	private boolean hashed = true;

	private String opInfo = "Nothing to display";
	/** Report of the last engine operation, or of a failed legacy one; null = ask the legacy manager */
	private String engineStats = null;

	// engine options
	private CryptoProfile profileOverride = null;
	private FileCrypter.OutputMode outputMode = FileCrypter.OutputMode.SINGLE_ENCRYPTED_ARCHIVE;
	private List<byte[]> recipients;
	private File coverPicture;
	/** Picture copies already rebuilt, with the destination they went to: selecting all the copies rebuilds once. */
	private final java.util.Map<File, File> rebuiltCopies = new java.util.HashMap<File, File>();
	private File identityFile;

	/** True while a legacy operation runs */
	public boolean coderUsed = false;
	public boolean defaultProgressBarVisible = true;

	UpdateProgressPanelCrypter generalProgress;

	public JOptionHelper dialogHelper;

	/**
	 * @param generalProgress null = every operation opens its own progress window; otherwise this one is shown during
	 *            legacy operations (it must have two bars: the secondary one follows the single file)
	 * @param parent reference for the dialogs location
	 * @param advicesEnabled true = a dialog tells the outcome of every legacy operation
	 */
	public ScreeptManagerFileOrFolder(UpdateProgressPanelCrypter generalProgress, JComponent parent, boolean advicesEnabled) {
		this.dialogHelper = new JOptionHelper(parent, advicesEnabled);
		this.generalProgress = generalProgress;
		if (this.generalProgress != null) {
			this.generalProgress.getDialog().setVisible(false);
		}
		this.defaultProgressBarVisible = generalProgress == null;
	}

	// ======================================================================= operations

	/**
	 * Encrypts {@code srcFile} (file or folder) into {@code destinationDir}.
	 *
	 * @param srcKeyImageFile key image, for the modes that use one
	 * @param shuffle legacy modes only: shuffle the encrypted bytes
	 */
	public CrypterResultDTO crYpt(CryptoMode mode, File srcFile, File destinationDir, char[] aesKey, File srcKeyImageFile, boolean shuffle)
			throws Exception {
		engineStats = null;
		if (mode.profile != null) {
			return engineCrypt(profileOverride != null ? profileOverride : mode.profile, srcFile, destinationDir, aesKey, srcKeyImageFile);
		}
		if (generalProgress != null) {
			generalProgress.getDialog().setVisible(true);
		} else {
			generalProgress = new UpdateProgressPanelCrypter(true);
		}
		return runLegacy(true, mode, srcFile, destinationDir, aesKey, srcKeyImageFile, shuffle);
	}

	/**
	 * Decrypts {@code srcFile} into {@code destinationDir}. Engine files and pictures are recognised by themselves;
	 * {@code mode} only matters for legacy files.
	 */
	public CrypterResultDTO decrYpt(CryptoMode mode, File srcFile, File destinationDir, char[] aesKey, File srcKeyImageFile, boolean shuffle)
			throws Exception {
		engineStats = null;
		if (FileCrypter.isEngineInput(srcFile) || (mode.profile != null && (FileCrypter.isPicture(srcFile) || FileCrypter.isPictureFolder(srcFile)))) {
			return engineDecrypt(srcFile, destinationDir, aesKey, srcKeyImageFile);
		}
		if (generalProgress != null) {
			generalProgress.getDialog().setVisible(true);
		}
		return runLegacy(false, mode, srcFile, destinationDir, aesKey, srcKeyImageFile, shuffle);
	}

	// ======================================================================= authenticated engine

	private CrypterResultDTO engineCrypt(CryptoProfile profile, File src, File destinationDir, char[] password, File keyImage) {
		CrypterResultDTO result = new CrypterResultDTO();
		CryptoKey key = null;
		try {
			followBytes(src);
			makeDirs(destinationDir);
			key = CryptoKey.of(password, profile.needsKeyImage() ? keyImage : null);
			if (!profile.kdf.passwordBased()) {
				if (recipients == null || recipients.isEmpty()) {
					throw new CryptoException("No public key chosen (Keys...)");
				}
				key = key.withRecipients(recipients);
			}
			File out = coverPicture != null ? FileCrypter.encryptIntoPictures(src, coverPicture, destinationDir, key, profile, this::reportCopy)
					: FileCrypter.encrypt(src, destinationDir, key, profile, outputMode);
			engineStats = "Encrypted " + src.getName() + " -> " + out.getName() + "  [" + profile.describe() + "]\n";
			result.resultOK = true;
		} catch (CryptoException | IOException | RuntimeException e) {
			result.interrupted = stopAsked();
			result.failure = e.getMessage();
			engineStats = "Encryption failed: " + e.getMessage() + "\n";
			logger.error("Encryption failed: " + e.getMessage());
		} catch (OutOfMemoryError e) { // for example a cover picture too big for the memory
			result.failure = I18n.t("err.out_of_memory");
			engineStats = "Encryption failed: " + result.failure + "\n";
			logger.error("Encryption failed: out of memory");
		} finally {
			FileProgress.watch(null);
			if (key != null) {
				key.clear();
			}
		}
		opInfo = engineStats;
		return result;
	}

	private CrypterResultDTO engineDecrypt(File src, File destinationDir, char[] password, File keyImage) {
		CrypterResultDTO result = new CrypterResultDTO();
		CryptoKey key = null;
		try {
			followBytes(src);
			makeDirs(destinationDir);
			CryptoProfile found = FileCrypter.inspect(src);
			key = CryptoKey.of(password, keyImage);
			if (found != null && !found.kdf.passwordBased()) {
				// public key file: the password opens the private key file of the user
				if (identityFile == null || !identityFile.isFile()) {
					throw new CryptoException("This file was encrypted for public keys: create or restore your keys first (Keys...)");
				}
				Identity id = Identity.load(identityFile, password);
				try {
					key = key.withIdentity(id);
				} finally {
					id.clear();
				}
			}
			File out;
			if (found == null && FileCrypter.isPicture(src)) {
				if (destinationDir.equals(rebuiltCopies.get(src.getAbsoluteFile()))) {
					engineStats = src.getName() + ": already rebuilt together with the other copies\n";
					opInfo = engineStats;
					result.resultOK = true;
					return result;
				}
				java.util.Set<File> used = new java.util.HashSet<File>();
				out = FileCrypter.decryptPicture(src, destinationDir, key, used);
				for (File copy : used) {
					rebuiltCopies.put(copy, destinationDir);
				}
			} else {
				out = FileCrypter.decrypt(src, destinationDir, key, result.report);
			}
			engineStats = "Decrypted " + src.getName() + " -> " + out.getName() + (found != null ? "  [" + found.describe() + "]" : "") + "\n";
			result.resultOK = true;
		} catch (CryptoException | IOException | RuntimeException e) {
			result.interrupted = stopAsked();
			result.failure = e.getMessage();
			engineStats = "Decryption failed: " + e.getMessage() + "\n";
			logger.error("Decryption failed: " + e.getMessage());
		} catch (OutOfMemoryError e) {
			result.failure = I18n.t("err.out_of_memory");
			engineStats = "Decryption failed: " + result.failure + "\n";
			logger.error("Decryption failed: out of memory");
		} finally {
			FileProgress.watch(null);
			if (key != null) {
				key.clear();
			}
		}
		opInfo = engineStats;
		return result;
	}

	private boolean stopAsked() {
		return generalProgress != null && generalProgress.stopProcess.get();
	}

	/** The second bar shows how much of the source was read; closing the progress window stops the operation. */
	private void followBytes(File src) {
		final UpdateProgressPanelCrypter window = generalProgress;
		if (window == null) {
			return;
		}
		final long total = FileCrypter.size(src);
		final int[] shown = { -1 };
		FileProgress.watch(bytes -> {
			int percent = total <= 0 ? 0 : (int) Math.min(99, bytes * 100 / total);
			if (percent != shown[0]) {
				shown[0] = percent;
				javax.swing.SwingUtilities.invokeLater(() -> window.getPb().setValue(percent));
			}
			return !window.stopProcess.get();
		});
	}

	/** Progress of the picture copies; closing the progress window stops the operation. */
	private boolean reportCopy(int index, int total) {
		if (generalProgress == null) {
			return true;
		}
		if (index == 1) {
			generalProgress.getDialog().setVisible(true);
		}
		generalProgress.update("Picture copy " + index + "/" + total, (index - 1) * 100 / total);
		return !generalProgress.stopProcess.get();
	}

	private static void makeDirs(File dir) {
		if (dir != null && !dir.exists()) {
			dir.mkdirs();
		}
	}

	// ======================================================================= legacy modes

	/** One legacy operation: walk the source, report the outcome, always release the coders */
	private CrypterResultDTO runLegacy(boolean encrypt, CryptoMode mode, File src, File destinationDir, char[] aesKey, File keyImage,
			boolean shuffle) {
		CrypterResultDTO result = new CrypterResultDTO();
		this.shuffle = shuffle;
		screepTManager = null;
		coderUsed = true;
		try {
			if (src != null && src.exists() && destinationDir != null) {
				makeDirs(destinationDir);
				screepTManager = newLegacyManager(encrypt, mode, aesKey, keyImage);
				if (encrypt) {
					result.resultOK = walk(src, destinationDir, true);
				} else if (!mode.STEG) {
					result.resultOK = walk(src, destinationDir, false);
				} else if (src.isDirectory()) {
					// key image modes write a folder of pictures for every file
					result.resultOK = walkPictureFolders(src, destinationDir);
				} else {
					result.resultOK = failed("Not a folder of pictures", new IOException(src.getPath()));
				}
			} else if (destinationDir != null) {
				result.resultOK = failed("Source not found", new java.io.FileNotFoundException(String.valueOf(src)));
			}
		} catch (InterruptedException e) {
			result.resultOK = failed("Interrupted", e);
			result.interrupted = true;
		} catch (IOException e) {
			result.resultOK = failed(IO_HINT, e);
		} catch (Exception e) {
			result.resultOK = failed(e.getClass().getSimpleName(), e);
		} finally {
			coderUsed = false;
			if (screepTManager != null) {
				screepTManager.disableProgressUpdater();
				if (screepTManager.getAesCoder() != null) {
					screepTManager.getAesCoder().clearSensitiveData();
				}
			}
		}

		if (result.resultOK) {
			dialogHelper.info(OK_MSG, "SUCCESS!");
			logger.info(OK_MSG);
		} else if (destinationDir != null) {
			dialogHelper.error(KO_MSG, encrypt ? "ERROR encrypting source!" : "Error decrypting source");
			logger.error(KO_MSG);
		} else {
			dialogHelper.warn(NO_DEST_MSG, "No directory selected");
			logger.warn(NO_DEST_MSG);
		}

		if (screepTManager != null) {
			opInfo = screepTManager.getOutputStats();
			screepTManager.killOpenStreams();
		}
		return result;
	}

	/** Logs the failure and keeps its reason for {@link #getOutputStats()} */
	private boolean failed(String reason, Exception e) {
		logger.error(reason, e);
		String legacy = screepTManager != null ? screepTManager.getOutputStats() : "";
		engineStats = (legacy == null ? "" : legacy) + "Failed: " + reason + (e.getMessage() != null ? " (" + e.getMessage() + ")" : "") + "\n";
		return false;
	}

	private ScreeptManager newLegacyManager(boolean encrypt, CryptoMode mode, char[] aesKey, File keyImage) throws Exception {
		if (mode.STEG && keyImage == null) {
			throw new STEGException("Missing key image");
		}
		// legacy AES pads the password with '0': an empty one would encrypt with a known key
		if (mode.AES && (encrypt || mode.STEG) && (aesKey == null || aesKey.length == 0)) {
			throw new AESException("Missing AES key");
		}
		AesCipher aes = mode.AES ? new AesCipher(aesKey) : null;
		StegCipher steg = mode.STEG ? new StegCipher(keyImage) : null;
		ScreeptManager manager = aes != null && steg != null ? new ScreeptManager(steg, aes)
				: aes != null ? new ScreeptManager(aes) : new ScreeptManager(steg);
		manager.setProgressBarVisible(new AtomicBoolean(defaultProgressBarVisible));
		manager.setShuffleResult(shuffle);
		manager.setHashed(hashed);
		if (tempFolderInternalPath != null) {
			manager.TEMP_PATH = tempFolderInternalPath;
		}
		return manager;
	}

	/**
	 * Encrypts or decrypts {@code src} into {@code destinationDir}: a folder becomes a folder with the same name (a
	 * free name if it exists already) and every file inside it is processed, even after a failure.
	 *
	 * @return true only if every file succeeded (an empty folder counts as success)
	 */
	private boolean walk(File src, File destinationDir, boolean encrypt) throws Exception {
		if (src.isFile()) {
			return processFile(src, destinationDir, encrypt);
		}
		if (!src.isDirectory()) {
			return true;
		}
		File target = childFolder(src, destinationDir);
		target.mkdir();
		boolean ok = true;
		for (File child : listChildren(src)) {
			ok &= walk(child, target, encrypt);
		}
		return ok;
	}

	/**
	 * Key image modes encrypt a file into a folder of pictures: a folder that holds files is one encrypted file, a
	 * folder that holds folders is a plain folder to walk.
	 */
	private boolean walkPictureFolders(File src, File destinationDir) throws Exception {
		File target = childFolder(src, destinationDir);
		boolean ok = true;
		for (File child : listChildren(src)) {
			if (!child.isDirectory()) {
				// src itself is an encrypted file
				return ok & processFile(src, destinationDir, false);
			}
			target.mkdir();
			ok &= hasSubFolders(child) ? walkPictureFolders(child, target) : processFile(child, target, false);
		}
		return ok;
	}

	private boolean processFile(File src, File destinationDir, boolean encrypt) throws Exception {
		makeDirs(destinationDir);
		screepTManager.setOutPath(destinationDir.getCanonicalPath());
		return encrypt ? screepTManager.crypt(src, generalProgress) : screepTManager.deCrypt(src, generalProgress);
	}

	/** Free path for the copy of {@code srcFolder} inside {@code destinationDir} (not created) */
	private static File childFolder(File srcFolder, File destinationDir) throws IOException {
		if (ScreeptUtils.checkIfContainedInDir(destinationDir, srcFolder, logger)) {
			throw new IOException("Destination directory cannot be inside source directory, to avoid infinite loop");
		}
		return ScreeptUtils.renameJavaObjFile(new File(destinationDir.getCanonicalPath(), srcFolder.getName()));
	}

	private static File[] listChildren(File folder) throws IOException {
		File[] children = folder.listFiles();
		if (children == null) {
			throw new IOException("Cannot read folder " + folder);
		}
		return children;
	}

	private static boolean hasSubFolders(File folder) {
		File[] folders = folder.listFiles(File::isDirectory);
		return folders != null && folders.length > 0;
	}

	// ======================================================================= options and results

	/** Public keys for the "Public keys" mode. */
	public void setRecipients(List<byte[]> recipients) {
		this.recipients = recipients;
	}

	/** Not null: hide the encrypted data in a copy of this picture (steganography). */
	public void setCoverPicture(File cover) {
		this.coverPicture = cover;
	}

	/** Private key file (protected by the password) used to open public key files. */
	public void setIdentityFile(File identityFile) {
		this.identityFile = identityFile;
	}

	/** Profile used instead of the one of the selected engine mode (custom protection); null = use the mode's own. */
	public void setProfileOverride(CryptoProfile profile) {
		this.profileOverride = profile;
	}

	public FileCrypter.OutputMode getOutputMode() {
		return outputMode;
	}

	/** How folders are exported by the engine modes (default: one encrypted archive per folder). */
	public void setOutputMode(FileCrypter.OutputMode outputMode) {
		this.outputMode = outputMode;
	}

	/** What the last operation did (or why it failed) */
	public String getOutputStats() {
		if (engineStats != null) {
			return engineStats;
		}
		return screepTManager != null ? screepTManager.getOutputStats() : "";
	}

	/** Like {@link #getOutputStats()}, then forgets them */
	public String pollOutputStats() {
		if (engineStats != null) {
			String stats = engineStats;
			engineStats = null;
			if (screepTManager != null) {
				screepTManager.pollOutputStats(); // already included
			}
			return stats;
		}
		return screepTManager != null ? screepTManager.pollOutputStats() : "";
	}

	public boolean isDefaultProgressBarVisible() {
		return defaultProgressBarVisible;
	}

	public void setDefaultProgressBarVisible(boolean defaultProgressBarVisible) {
		this.defaultProgressBarVisible = defaultProgressBarVisible;
	}

	public void setAdvicesEnabled(boolean enabled) {
		this.dialogHelper.setAdvicesEnabled(enabled);
	}

	public boolean isShuffle() {
		return shuffle;
	}

	public void setShuffle(boolean shuffle) {
		this.shuffle = shuffle;
	}

	public String getOpInfo() {
		return opInfo;
	}

	public boolean isHashed() {
		return hashed;
	}

	public void setHashed(boolean hashed) {
		this.hashed = hashed;
	}

	public UpdateProgressPanelCrypter getGeneralProgress() {
		return generalProgress;
	}

	public void setGeneralProgress(UpdateProgressPanelCrypter generalProgress) {
		this.generalProgress = generalProgress;
	}

	public boolean isLoggerEnabled() {
		return logger.isLoggerEnabled();
	}

	public void setLoggerEnabled(boolean loggerEnabled) {
		logger.setLoggerEnabled(loggerEnabled);
	}

	public String getTempFolderInternalPath() {
		return screepTManager != null ? screepTManager.TEMP_PATH : tempFolderInternalPath;
	}

	public void setTempFolderInternalPath(String tempFolderInternalPath) {
		this.tempFolderInternalPath = tempFolderInternalPath;
	}

	public String getTEMP_DECRIPTED_ROOT_PATH() {
		return TEMP_DECRIPTED_ROOT_PATH;
	}

	public void setTEMP_DECRIPTED_ROOT_PATH(String tEMP_DECRIPTED_ROOT_PATH) {
		TEMP_DECRIPTED_ROOT_PATH = tEMP_DECRIPTED_ROOT_PATH;
	}
}
