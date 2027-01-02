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
package screept.crypter.engine;

import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.io.RandomAccessFile;
import java.io.SequenceInputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.security.SecureRandom;
import java.util.List;
import java.util.ArrayList;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.SecureRandom;
import java.util.List;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import javax.imageio.ImageIO;

/**
 * Files and folders on top of {@link CryptoEngine}, without any GUI.
 * <ul>
 * <li>file {@code a.txt} -> {@code a.txt.scpt}</li>
 * <li>folder {@code d}: by default ONE encrypted archive {@code d.dir.scpt} (names and structure are hidden too);
 * {@link OutputMode#PER_FILE_TREE}: same tree with every file encrypted; {@link OutputMode#ZIP_OF_ENCRYPTED_FILES}:
 * that tree packed in a plain {@code d.zip}</li>
 * <li>decryption recognises everything by itself: engine files, {@code .dir.scpt} archives, folders of encrypted
 * files and zips of them; the algorithms are read from each file header, only the password is needed.</li>
 * </ul>
 * Plaintext never touches the disk except in the final destination. Passwords are never stored or logged.
 */
public final class FileCrypter {

	public static final String EXT = ".scpt";
	public static final String DIR_EXT = ".dir.scpt";

	public enum OutputMode {
		/** Folder -> one encrypted archive (default). */
		SINGLE_ENCRYPTED_ARCHIVE,
		/** Folder -> same tree, every file encrypted. */
		PER_FILE_TREE,
		/** Folder or file -> plain zip that contains the encrypted files. */
		ZIP_OF_ENCRYPTED_FILES
	}

	private FileCrypter() {
	}

	// ---------------------------------------------------------------- encrypt

	public static File encrypt(File src, File destDir, char[] password, CryptoProfile profile, OutputMode mode)
			throws CryptoException, IOException {
		return encrypt(src, destDir, CryptoKey.of(password), profile, mode);
	}

	public static File decrypt(File src, File destDir, char[] password) throws CryptoException, IOException {
		return decrypt(src, destDir, CryptoKey.of(password));
	}

	/** @return the produced file or folder */
	public static File encrypt(File src, File destDir, CryptoKey password, CryptoProfile profile, OutputMode mode)
			throws CryptoException, IOException {
		if (src == null || !src.exists()) {
			throw new CryptoException("Source not found");
		}
		requireOutside(src, destDir);
		if (!destDir.isDirectory() && !destDir.mkdirs()) {
			throw new CryptoException("Cannot create the destination folder");
		}
		if (mode == OutputMode.ZIP_OF_ENCRYPTED_FILES) {
			return encryptToZip(src, destDir, password, profile);
		}
		if (src.isFile()) {
			File out = free(new File(destDir, src.getName() + EXT));
			encryptFile(src, out, password, profile);
			return out;
		}
		if (mode == OutputMode.PER_FILE_TREE) {
			File root = free(new File(destDir, src.getName()));
			encryptTree(src, root, password, profile);
			return root;
		}
		File out = free(new File(destDir, src.getName() + DIR_EXT));
		encryptFolderToArchive(src, out, password, profile);
		return out;
	}

	private static void encryptFile(File in, File out, CryptoKey password, CryptoProfile profile)
			throws CryptoException, IOException {
		encryptFile(in, out, password, profile, null);
	}

	private static void encryptFile(File in, File out, CryptoKey password, CryptoProfile profile, KdfSession session)
			throws CryptoException, IOException {
		// written aside and renamed only when complete: a killed process never leaves a truncated file that looks encrypted
		File part = partFor(out);
		try {
			try (InputStream is = new BufferedInputStream(FileProgress.open(in));
					OutputStream os = new BufferedOutputStream(new FileOutputStream(part))) {
				CryptoEngine.encrypt(is, os, password, profile, session);
			}
			publish(part, out);
		} finally {
			part.delete(); // still there only if something failed
		}
	}

	private static File partFor(File out) throws IOException {
		return File.createTempFile(".screept-", ".part", out.getAbsoluteFile().getParentFile());
	}

	private static void publish(File part, File out) throws IOException {
		try {
			Files.move(part.toPath(), out.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE);
		} catch (java.nio.file.AtomicMoveNotSupportedException e) {
			Files.move(part.toPath(), out.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		}
	}

	/** Lists a folder before encrypting it: every encrypted file records how many files its set has. */
	private static void listTree(File dir, String prefix, FolderBranch branch, List<String> dirs, List<String> files)
			throws IOException {
		branch.enter(dir);
		for (File child : childrenOf(dir)) {
			if (child.isDirectory()) {
				dirs.add(prefix + child.getName());
				listTree(child, prefix + child.getName() + "/", branch, dirs, files);
			} else {
				files.add(prefix + child.getName());
			}
		}
		branch.leave();
	}

	/** Bytes of a file or of all the files of a folder; 0 when they cannot be listed (the operation itself will tell why) */
	public static long size(File src) {
		if (!src.isDirectory()) {
			return src.length();
		}
		List<String> files = new ArrayList<String>();
		try {
			listTree(src, "", new FolderBranch(), new ArrayList<String>(), files);
		} catch (IOException e) {
			return 0;
		}
		long total = 0;
		for (String path : files) {
			total += new File(src, path).length();
		}
		return total;
	}

	private static byte[] newSetId() {
		byte[] id = new byte[SetEntry.ID_BYTES];
		new SecureRandom().nextBytes(id);
		return id;
	}

	private static void encryptTree(File srcDir, File destDir, CryptoKey password, CryptoProfile profile)
			throws CryptoException, IOException {
		List<String> dirs = new ArrayList<String>(), files = new ArrayList<String>();
		listTree(srcDir, "", new FolderBranch(), dirs, files);
		File staging = new File(destDir.getAbsoluteFile().getParentFile(), ".screept-" + System.nanoTime() + ".part");
		if (!staging.mkdirs()) {
			throw new IOException("Cannot create " + destDir.getName());
		}
		KdfSession session = new KdfSession();
		byte[] setId = newSetId();
		try {
			for (String dir : dirs) {
				if (!new File(staging, dir).mkdirs()) {
					throw new IOException("Cannot create " + dir);
				}
			}
			for (String path : files) {
				try (InputStream is = new BufferedInputStream(FileProgress.open(new File(srcDir, path)));
						OutputStream os = new BufferedOutputStream(new FileOutputStream(new File(staging, path + EXT)))) {
					CryptoEngine.encrypt(is, os, password, profile, session, new SetEntry(setId, files.size(), path));
				}
			}
			// a tree that stopped halfway would look like a complete one: it gets its name only now
			Files.move(staging.toPath(), destDir.toPath());
		} finally {
			session.clear();
			deleteRecursive(staging);
		}
	}

	private static File encryptToZip(File src, File destDir, CryptoKey password, CryptoProfile profile)
			throws CryptoException, IOException {
		File out = free(new File(destDir, stripExt(src.getName()) + ".zip"));
		File part = partFor(out);
		KdfSession session = new KdfSession();
		try {
			try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(part)))) {
				zip.setLevel(0); // encrypted data does not compress
				if (src.isFile()) {
					zipEncryptedEntry(zip, src, src.getName() + EXT, password, profile, session, null);
				} else {
					List<String> dirs = new ArrayList<String>(), files = new ArrayList<String>();
					listTree(src, "", new FolderBranch(), dirs, files);
					String top = src.getName() + "/";
					zip.putNextEntry(new ZipEntry(top));
					zip.closeEntry();
					for (String dir : dirs) {
						zip.putNextEntry(new ZipEntry(top + dir + "/")); // folder entry: empty folders survive too
						zip.closeEntry();
					}
					byte[] setId = newSetId();
					for (String path : files) {
						zipEncryptedEntry(zip, new File(src, path), top + path + EXT, password, profile, session,
								new SetEntry(setId, files.size(), path));
					}
				}
			}
			publish(part, out);
		} finally {
			session.clear();
			part.delete();
		}
		return out;
	}

	private static void zipEncryptedEntry(ZipOutputStream zip, File file, String entryName, CryptoKey password,
			CryptoProfile profile, KdfSession session, SetEntry entry) throws CryptoException, IOException {
		zip.putNextEntry(new ZipEntry(entryName));
		try (InputStream is = new BufferedInputStream(FileProgress.open(file))) {
			CryptoEngine.encrypt(is, new NoCloseOutputStream(zip), password, profile, session, entry);
		}
		zip.closeEntry();
	}

	private static void encryptFolderToArchive(final File srcDir, File out, CryptoKey password, CryptoProfile profile)
			throws CryptoException, IOException {
		final PipedOutputStream pipeOut = new PipedOutputStream();
		PipedInputStream pipeIn = new PipedInputStream(pipeOut, 1 << 16);
		final AtomicReference<Throwable> zipError = new AtomicReference<Throwable>();
		Thread zipper = new Thread(new Runnable() {
			@Override
			public void run() {
				try (ZipOutputStream zip = new ZipOutputStream(pipeOut)) {
					zipTree(zip, srcDir, srcDir.getName() + "/", new FolderBranch());
				} catch (Throwable t) {
					zipError.set(t);
					try {
						pipeOut.close();
					} catch (IOException ignored) {
						// nothing to do
					}
				}
			}
		}, "Crypter-zipper");
		zipper.setDaemon(true);
		zipper.start();

		File part = partFor(out);
		try (OutputStream os = new BufferedOutputStream(new FileOutputStream(part))) {
			CryptoEngine.encrypt(pipeIn, os, password, profile);
			zipper.join();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			part.delete();
			throw new CryptoException("Interrupted");
		} catch (CryptoException | IOException | RuntimeException | Error e) { // Error: out of memory
			part.delete();
			throw e;
		} finally {
			pipeIn.close();
		}
		if (zipError.get() == null) {
			try {
				publish(part, out);
			} finally {
				part.delete();
			}
		} else {
			part.delete();
			if (zipError.get() instanceof FolderBranch.LinkLoopException) {
				throw (IOException) zipError.get();
			}
			throw new IOException("Cannot read the folder to encrypt", zipError.get());
		}
	}

	private static void zipTree(ZipOutputStream zip, File dir, String prefix, FolderBranch branch) throws IOException {
		branch.enter(dir);
		zip.putNextEntry(new ZipEntry(prefix));
		zip.closeEntry();
		byte[] buf = new byte[1 << 16];
		for (File child : childrenOf(dir)) {
			if (child.isDirectory()) {
				zipTree(zip, child, prefix + child.getName() + "/", branch);
			} else {
				zip.putNextEntry(new ZipEntry(prefix + child.getName()));
				try (InputStream is = FileProgress.open(child)) {
					int n;
					while ((n = is.read(buf)) > 0) {
						zip.write(buf, 0, n);
					}
				}
				zip.closeEntry();
			}
		}
		branch.leave();
	}

	// ---------------------------------------------------------------- decrypt

	/**
	 * Decrypts a file, a {@code .dir.scpt} archive, a folder of encrypted files or a zip of them.
	 * @return the produced file or folder
	 */
	public static File decrypt(File src, File destDir, CryptoKey password) throws CryptoException, IOException {
		return decrypt(src, destDir, password, new FolderReport());
	}

	/** @param report filled with what does not match in a folder encrypted file by file (missing, renamed, foreign files) */
	public static File decrypt(File src, File destDir, CryptoKey password, FolderReport report)
			throws CryptoException, IOException {
		if (src == null || !src.exists()) {
			throw new CryptoException("Source not found");
		}
		if (!isPictureFolder(src)) {
			requireOutside(src, destDir);
		}
		if (!destDir.isDirectory() && !destDir.mkdirs()) {
			throw new CryptoException("Cannot create the destination folder");
		}
		if (isPictureFolder(src)) {
			return decryptPictureFolder(src, destDir, password, report);
		}
		if (src.isDirectory()) {
			return decryptTree(src, destDir, password, report);
		}
		if (isPlainZip(src)) {
			decryptZip(src, destDir, password, report); // entries already carry their top folder name
			return destDir;
		}
		if (src.getName().endsWith(DIR_EXT)) {
			File root = free(new File(destDir, src.getName().substring(0, src.getName().length() - DIR_EXT.length())));
			decryptArchiveToFolder(src, destDir, password);
			return root.exists() ? root : destDir;
		}
		if (isPicture(src) && inspect(src) == null) {
			return decryptPicture(src, destDir, password, new HashSet<File>());
		}
		return decryptSingle(src, destDir, password, report);
	}

	// ---------------------------------------------------------------- steganography

	/** Lossless pictures that may hide data (a JPEG would have destroyed it). */
	public static boolean isPicture(File f) {
		String n = f == null ? "" : f.getName().toLowerCase();
		return f != null && f.isFile() && (n.endsWith(".png") || n.endsWith(".bmp"));
	}

	/** Reports the picture copy being written (1-based); returning false stops and removes what was written. */
	public interface CopyListener {
		boolean copy(int index, int total);
	}

	/** Most copies of the cover that one hidden item can be split into. */
	public static final int MAX_COPIES = 9999;
	private static final byte SPLIT_FLAG = 2;
	/** flag, set id (8), index (4), count (4) */
	private static final int SPLIT_HEADER = 17;

	/**
	 * Encrypts a file or a folder (one archive) and hides the result in a copy of {@code cover}: the output is a normal
	 * looking PNG named like the cover. Needs a password profile: the hiding places come from the password.
	 * The written picture is read back and checked before returning. Fails if one picture is not enough.
	 */
	public static File encryptIntoPicture(File src, File cover, File destDir, CryptoKey password, CryptoProfile profile)
			throws CryptoException, IOException {
		return hideInCover(src, cover, destDir, password, profile, false, null);
	}

	/**
	 * Like {@link #encryptIntoPicture}, but data too big for one picture is spread over several copies of the cover,
	 * all written in a new folder {@code <cover>_hidden}. Every copy is needed to get the data back.
	 *
	 * @return the picture, or the folder of the copies
	 */
	public static File encryptIntoPictures(File src, File cover, File destDir, CryptoKey password, CryptoProfile profile,
			CopyListener listener) throws CryptoException, IOException {
		return hideInCover(src, cover, destDir, password, profile, true, listener);
	}

	/** Upper bound of the bytes to hide for a file or folder (a folder is compressed, so it may need much less). */
	public static long estimateHiddenSize(File src) throws IOException {
		final long[] total = { 4096 };
		Files.walkFileTree(src.toPath(), new SimpleFileVisitor<Path>() {
			@Override
			public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
				total[0] += attrs.size() + attrs.size() / 1000 + 200;
				return FileVisitResult.CONTINUE;
			}

			@Override
			public FileVisitResult visitFileFailed(Path file, IOException e) {
				return FileVisitResult.CONTINUE;
			}
		});
		return total[0];
	}

	/** Copies of a picture of the given capacity needed to hide that many bytes. */
	public static long copiesFor(long bytes, long capacity) {
		if (bytes <= capacity) {
			return 1;
		}
		long chunk = capacity - SPLIT_HEADER;
		return chunk <= 0 ? Long.MAX_VALUE : (bytes + chunk - 1) / chunk;
	}

	private static File hideInCover(File src, File cover, File destDir, CryptoKey password, CryptoProfile profile,
			boolean split, CopyListener listener) throws CryptoException, IOException {
		if (src == null || !src.exists()) {
			throw new CryptoException("Source not found");
		}
		requireOutside(src, destDir);
		if (!profile.kdf.passwordBased()) {
			throw new CryptoException("Hiding in a picture needs a password mode (public key files cannot be hidden)");
		}
		BufferedImage img = cover == null || !cover.isFile() ? null : ImageIO.read(cover);
		if (img == null) {
			throw new CryptoException("The cover picture cannot be read");
		}
		if (!destDir.isDirectory() && !destDir.mkdirs()) {
			throw new CryptoException("Cannot create the destination folder");
		}
		File tmp = File.createTempFile("scpt_hide", ".tmp", destDir);
		try {
			boolean folder = src.isDirectory();
			if (folder) {
				tmp.delete();
				encryptFolderToArchive(src, tmp, password, profile);
			} else {
				encryptFile(src, tmp, password, profile);
			}
			long cap = StegoPicture.capacity(img.getWidth(), img.getHeight());
			byte[] name = src.getName().getBytes(StandardCharsets.UTF_8);
			byte[] head = new byte[3 + name.length];
			head[0] = (byte) (folder ? 1 : 0);
			head[1] = (byte) (name.length >>> 8);
			head[2] = (byte) name.length;
			System.arraycopy(name, 0, head, 3, name.length);
			long total = head.length + tmp.length();

			if (total > cap && !split) {
				throw new CryptoException("The picture can hide at most " + (cap / 1024) + " KB, the encrypted data is "
						+ ((tmp.length() + 1023) / 1024) + " KB: choose a bigger picture or less data");
			}
			try (DataInputStream data = new DataInputStream(new SequenceInputStream(new ByteArrayInputStream(head),
					new BufferedInputStream(new FileInputStream(tmp))))) {
				if (total <= cap) {
					byte[] payload = new byte[(int) total];
					data.readFully(payload);
					File out = free(new File(destDir, stripExt(cover.getName()) + ".png"));
					writePicture(img, payload, out, password);
					return out;
				}
				return writeCopies(img, data, total, cap, stripExt(cover.getName()), destDir, password, listener);
			}
		} finally {
			tmp.delete();
		}
	}

	private static File writeCopies(BufferedImage img, DataInputStream data, long total, long cap, String base, File destDir,
			CryptoKey password, CopyListener listener) throws CryptoException, IOException {
		long count = copiesFor(total, cap);
		if (count > MAX_COPIES) {
			throw new CryptoException("Too much data for this picture: it would need more than " + MAX_COPIES + " copies");
		}
		File dir = free(new File(destDir, base + "_hidden"));
		if (!dir.mkdirs()) {
			throw new IOException("Cannot create the folder of the picture copies");
		}
		byte[] setId = new byte[8];
		new SecureRandom().nextBytes(setId);
		long chunk = cap - SPLIT_HEADER;
		boolean done = false;
		try {
			for (int i = 0; i < count; i++) {
				if (listener != null && !listener.copy(i + 1, (int) count)) {
					throw new CryptoException("Stopped by the user");
				}
				int len = (int) Math.min(chunk, total - i * chunk);
				byte[] payload = new byte[SPLIT_HEADER + len];
				ByteBuffer.wrap(payload).put(SPLIT_FLAG).put(setId).putInt(i).putInt((int) count);
				data.readFully(payload, SPLIT_HEADER, len);
				File out = new File(dir, String.format("%s_%04d.png", base, i + 1));
				writePicture(img, payload, out, password);
				if (i == 0 && out.length() * (count - 1) > dir.getUsableSpace()) {
					throw new CryptoException("Not enough disk space for " + count + " copies of the picture");
				}
			}
			done = true;
			return dir;
		} finally {
			if (!done) {
				deleteRecursive(dir);
			}
		}
	}

	private static void writePicture(BufferedImage cover, byte[] payload, File out, CryptoKey password)
			throws CryptoException, IOException {
		BufferedImage stego = StegoPicture.hide(cover, payload, password.password());
		boolean done = false;
		try {
			if (!ImageIO.write(stego, "png", out)) {
				throw new IOException("PNG writer missing");
			}
			// reliability: what was written must give back exactly what was hidden
			if (!Arrays.equals(payload, StegoPicture.reveal(ImageIO.read(out), password.password()))) {
				throw new CryptoException("The picture could not be verified after writing");
			}
			done = true;
		} finally {
			if (!done) {
				out.delete();
			}
		}
	}

	/** A folder holding only pictures (like the one written by {@link #encryptIntoPictures}). */
	public static boolean isPictureFolder(File dir) {
		File[] children = dir == null ? null : dir.listFiles();
		if (children == null || children.length == 0) {
			return false;
		}
		for (File c : children) {
			if (!isPicture(c)) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Gets back what a picture hides. If it is one copy of a split item, the other copies are looked for in the same
	 * folder (by what they hide, names do not matter).
	 *
	 * @param used receives every picture that was consumed
	 */
	public static File decryptPicture(File picture, File destDir, CryptoKey password, Set<File> used)
			throws CryptoException, IOException {
		if (password == null || password.password() == null) {
			throw new CryptoException("The password is empty");
		}
		if (!destDir.isDirectory() && !destDir.mkdirs()) {
			throw new CryptoException("Cannot create the destination folder");
		}
		BufferedImage img = ImageIO.read(picture);
		byte[] payload = StegoPicture.reveal(img, password.password());
		used.add(picture.getAbsoluteFile());
		if (payload.length > 0 && payload[0] == SPLIT_FLAG) {
			return rebuild(picture, img, payload, destDir, password, used);
		}
		return restore(new ByteArrayInputStream(payload), destDir, password);
	}

	private static File decryptPictureFolder(File dir, File destDir, CryptoKey password, FolderReport report)
			throws CryptoException, IOException {
		File[] pictures = dir.listFiles();
		Arrays.sort(pictures);
		Set<File> used = new HashSet<File>();
		File result = null;
		CryptoException nothing = null;
		for (File p : pictures) {
			if (used.contains(p.getAbsoluteFile())) {
				continue;
			}
			try {
				File out = decryptPicture(p, destDir, password, used);
				result = result == null ? out : destDir;
			} catch (CryptoException e) {
				if (used.contains(p.getAbsoluteFile())) {
					throw e; // it hides something that cannot be given back
				}
				nothing = e;
				report.skip(p.getName());
			}
		}
		if (result == null) {
			throw nothing != null ? nothing : new CryptoException("No hidden data found");
		}
		return result;
	}

	private static File rebuild(File first, BufferedImage firstImage, byte[] firstPayload, File destDir, CryptoKey password,
			Set<File> used) throws CryptoException, IOException {
		if (firstPayload.length < SPLIT_HEADER) {
			throw new CryptoException("The hidden data is damaged");
		}
		ByteBuffer head = ByteBuffer.wrap(firstPayload, 1, SPLIT_HEADER - 1);
		long setId = head.getLong();
		head.getInt();
		int count = head.getInt();
		if (count < 2 || count > MAX_COPIES) {
			throw new CryptoException("The hidden data is damaged");
		}
		long chunk = StegoPicture.capacity(firstImage.getWidth(), firstImage.getHeight()) - SPLIT_HEADER;
		BitSet found = new BitSet(count);
		File joined = File.createTempFile("scpt_join", ".tmp", destDir);
		try {
			try (RandomAccessFile out = new RandomAccessFile(joined, "rw")) {
				addCopy(out, firstPayload, setId, count, chunk, found);
				File[] others = first.getAbsoluteFile().getParentFile().listFiles();
				for (File other : others == null ? new File[0] : others) {
					if (found.cardinality() == count) {
						break;
					}
					if (!isPicture(other) || used.contains(other.getAbsoluteFile())) {
						continue;
					}
					try {
						BufferedImage img = ImageIO.read(other);
						if (img != null && img.getWidth() == firstImage.getWidth() && img.getHeight() == firstImage.getHeight()
								&& addCopy(out, StegoPicture.reveal(img, password.password()), setId, count, chunk, found)) {
							used.add(other.getAbsoluteFile());
						}
					} catch (CryptoException | IOException notACopy) {
						// an unrelated or damaged picture: it is reported below if a copy is missing
					}
				}
			}
			if (found.cardinality() < count) {
				StringBuilder missing = new StringBuilder();
				int listed = 0;
				for (int i = found.nextClearBit(0); i < count && listed < 10; i = found.nextClearBit(i + 1), listed++) {
					missing.append(listed == 0 ? "" : ", ").append(i + 1);
				}
				throw new CryptoException("The data is split over " + count + " pictures and " + (count - found.cardinality())
						+ " are missing or damaged (copy " + missing + "): put all the copies in the same folder");
			}
			try (InputStream in = new BufferedInputStream(new FileInputStream(joined))) {
				return restore(in, destDir, password);
			}
		} finally {
			joined.delete();
		}
	}

	/** Writes a copy of the set at its place; false if the payload belongs to something else. */
	private static boolean addCopy(RandomAccessFile out, byte[] payload, long setId, int count, long chunk, BitSet found)
			throws IOException {
		if (payload.length < SPLIT_HEADER || payload[0] != SPLIT_FLAG) {
			return false;
		}
		ByteBuffer head = ByteBuffer.wrap(payload, 1, SPLIT_HEADER - 1);
		long id = head.getLong();
		int index = head.getInt();
		if (id != setId || head.getInt() != count || index < 0 || index >= count || found.get(index)) {
			return false;
		}
		out.seek(index * chunk);
		out.write(payload, SPLIT_HEADER, payload.length - SPLIT_HEADER);
		found.set(index);
		return true;
	}

	/** Decrypts the hidden stream: [folder flag][name length][name][encrypted data]. */
	private static File restore(InputStream hidden, File destDir, CryptoKey password) throws CryptoException, IOException {
		DataInputStream in = new DataInputStream(hidden);
		int flag;
		byte[] nameBytes;
		try {
			flag = in.readUnsignedByte();
			nameBytes = new byte[in.readUnsignedShort()];
			in.readFully(nameBytes);
		} catch (EOFException e) {
			throw new CryptoException("The hidden data is damaged");
		}
		String name = new String(nameBytes, StandardCharsets.UTF_8);
		if (flag > 1 || name.isEmpty() || name.contains("/") || name.contains("\\") || (File.separatorChar == '\\' && name.contains(":")) || name.equals("..") || name.equals(".")) {
			throw new CryptoException("The hidden data is damaged");
		}
		File tmpDir = new File(destDir, ".scpt_reveal_" + System.nanoTime());
		if (!tmpDir.mkdirs()) {
			throw new IOException("Cannot create a temporary folder in the destination");
		}
		try {
			File enc = new File(tmpDir, name + (flag == 1 ? DIR_EXT : EXT));
			Files.copy(in, enc.toPath());
			return decrypt(enc, destDir, password);
		} finally {
			deleteRecursive(tmpDir);
		}
	}

	/** Describes how a file is protected, from its header only (no password). Null if it is not an engine file. */
	public static CryptoProfile inspect(File file) {
		if (file == null || !file.isFile()) {
			return null;
		}
		byte[] head = new byte[CryptoEngine.MAX_HEADER_BYTES];
		try (InputStream is = new FileInputStream(file)) {
			int n = 0;
			for (int r; n < head.length && (r = is.read(head, n, head.length - n)) > 0;) {
				n += r;
			}
			if (n < 4 || !CryptoEngine.isEngineData(head)) {
				return null;
			}
			return CryptoEngine.readProfile(java.util.Arrays.copyOf(head, n));
		} catch (IOException | CryptoException e) {
			return null;
		}
	}

	/** True if the source is something this engine produced (engine file, folder of them, or zip of them). */
	public static boolean isEngineInput(File src) {
		return isEngineInput(src, 0);
	}

	private static boolean isEngineInput(File src, int depth) {
		if (src == null || !src.exists() || depth > FolderBranch.MAX_FOLDERS) {
			return false;
		}
		if (src.isFile()) {
			if (inspect(src) != null) {
				return true;
			}
			if (!isPlainZip(src)) {
				return false;
			}
			try (java.util.zip.ZipFile z = new java.util.zip.ZipFile(src)) {
				java.util.Enumeration<? extends ZipEntry> en = z.entries();
				while (en.hasMoreElements()) {
					if (en.nextElement().getName().endsWith(EXT)) {
						return true;
					}
				}
			} catch (IOException e) {
				return false;
			}
			return false;
		}
		File[] children = src.listFiles();
		if (children != null) {
			for (File c : children) {
				if (isEngineInput(c, depth + 1)) {
					return true;
				}
			}
		}
		return false;
	}

	/** A file of a set decrypted on its own gets its authenticated name back, whatever the file is called now. */
	private static File decryptSingle(File in, File destDir, CryptoKey password, FolderReport report)
			throws CryptoException, IOException {
		File out = free(new File(destDir, originalName(in.getName())));
		// written aside and renamed only when complete: a killed process never leaves a truncated file under the real name
		File part = partFor(out);
		try {
			SetEntry entry = decryptTo(in, part, password, null);
			if (entry != null) {
				String name = entry.path.substring(entry.path.lastIndexOf('/') + 1);
				if (name.isEmpty() || name.equals("..") || name.equals(".") || name.contains("\\")
						|| (File.separatorChar == '\\' && name.contains(":"))) {
					throw new CryptoException("Invalid or damaged file entry");
				}
				if (!name.equals(out.getName()) && !name.equals(originalName(in.getName()))) {
					out = free(new File(destDir, name));
					report.renamed++;
				}
			}
			publish(part, out);
			return out;
		} finally {
			part.delete();
		}
	}

	private static SetEntry decryptTo(File in, File out, CryptoKey password, KdfSession session)
			throws CryptoException, IOException {
		SetEntry[] found = new SetEntry[1];
		try (InputStream is = new BufferedInputStream(FileProgress.open(in));
				OutputStream os = new BufferedOutputStream(new FileOutputStream(out))) {
			CryptoEngine.decrypt(is, os, password, session, found);
		}
		return found[0];
	}

	/**
	 * Decrypts into a temporary folder and gives every file the place recorded inside it. The folder gets its real name
	 * only when everything worked.
	 */
	private static File decryptTree(File srcDir, File destDir, CryptoKey password, FolderReport report)
			throws CryptoException, IOException {
		File tmp = newExtractionFolder(destDir);
		KdfSession session = new KdfSession();
		try {
			List<String> dirs = new ArrayList<String>(), files = new ArrayList<String>();
			listTree(srcDir, "", new FolderBranch(), dirs, files);
			SetReceiver receiver = new SetReceiver(tmp);
			for (String dir : dirs) {
				receiver.folder(dir);
			}
			Map<String, File> archives = new LinkedHashMap<String, File>();
			for (String path : files) {
				if (path.endsWith(EXT)) {
					File staged = receiver.newFile();
					SetEntry entry = decryptTo(new File(srcDir, path), staged, password, session);
					if (entry == null && path.endsWith(DIR_EXT) && startsAsZip(staged)) {
						File content = new File(tmp, "archive" + archives.size());
						content.mkdirs();
						try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(new FileInputStream(staged)))) {
							extract(zip, content);
						}
						staged.delete();
						archives.put(path, content);
						continue;
					}
					receiver.add(path.substring(0, path.length() - EXT.length()), staged, entry);
				} else {
					report.skip(path);
				}
			}
			File tree = receiver.assemble(report);
			for (Map.Entry<String, File> a : archives.entrySet()) { // a folder encrypted as one file comes back as a folder
				File place = new File(tree, a.getKey()).getParentFile();
				place.mkdirs();
				moveContents(a.getValue(), place);
			}
			File root = free(new File(destDir, srcDir.getName()));
			Files.move(tree.toPath(), root.toPath());
			return root;
		} finally {
			session.clear();
			deleteRecursive(tmp);
		}
	}

	/**
	 * Extracts into a temporary folder first and moves the result next to what is already there: a wrong password
	 * or a damaged zip never touches the files of the destination, and nothing is overwritten.
	 */
	private static void decryptZip(File zipFile, File destDir, CryptoKey password, FolderReport report)
			throws CryptoException, IOException {
		File tmp = newExtractionFolder(destDir);
		KdfSession session = new KdfSession();
		try {
			SetReceiver receiver = new SetReceiver(tmp);
			try (ZipInputStream zip = new ZipInputStream(new BufferedInputStream(FileProgress.open(zipFile)))) {
				ZipEntry e;
				while ((e = zip.getNextEntry()) != null) {
					if (e.isDirectory()) {
						receiver.folder(e.getName());
						continue;
					}
					File staged = receiver.newFile();
					SetEntry[] found = new SetEntry[1];
					try (OutputStream os = new BufferedOutputStream(new FileOutputStream(staged))) {
						CryptoEngine.decrypt(new NoCloseInputStream(zip), os, password, session, found);
					}
					receiver.add(originalName(e.getName()), staged, found[0]);
				}
			}
			moveContents(receiver.assemble(report), destDir);
		} finally {
			session.clear();
			deleteRecursive(tmp);
		}
	}

	/** Extracts into a temporary folder first: a damaged or truncated archive leaves nothing behind. */
	private static void decryptArchiveToFolder(File archive, File destDir, CryptoKey password)
			throws CryptoException, IOException {
		File tmp = newExtractionFolder(destDir);
		try {
			decryptArchiveInto(archive, tmp, password);
			moveContents(tmp, destDir);
		} finally {
			deleteRecursive(tmp);
		}
	}

	private static File newExtractionFolder(File destDir) throws IOException {
		File tmp = new File(destDir, ".scpt_extract_" + System.nanoTime());
		if (!tmp.mkdirs()) {
			throw new IOException("Cannot create a temporary folder in the destination");
		}
		return tmp;
	}

	private static void moveContents(File from, File destDir) throws IOException {
		for (File f : childrenOf(from)) {
			if (!f.renameTo(free(new File(destDir, f.getName())))) {
				throw new IOException("Cannot move " + f.getName());
			}
		}
	}

	private static void deleteRecursive(File f) {
		File[] children = f.listFiles();
		if (children != null) {
			for (File c : children) {
				deleteRecursive(c);
			}
		}
		f.delete();
	}

	private static void extract(ZipInputStream zip, File dest) throws IOException {
		ZipEntry e;
		while ((e = zip.getNextEntry()) != null) {
			File target = safeTarget(dest, e.getName());
			if (e.isDirectory()) {
				target.mkdirs();
				continue;
			}
			target.getParentFile().mkdirs();
			target = free(target);
			try (OutputStream os = new BufferedOutputStream(new FileOutputStream(target))) {
				byte[] buf = new byte[1 << 16];
				int n;
				while ((n = zip.read(buf)) > 0) {
					os.write(buf, 0, n);
				}
			}
		}
	}

	private static void decryptArchiveInto(final File archive, File destDir, CryptoKey password)
			throws CryptoException, IOException {
		final PipedInputStream pipeIn = new PipedInputStream(1 << 16);
		final PipedOutputStream pipeOut = new PipedOutputStream(pipeIn);
		final AtomicReference<Throwable> unzipError = new AtomicReference<Throwable>();
		final File dest = destDir;
		Thread unzipper = new Thread(new Runnable() {
			@Override
			public void run() {
				try (ZipInputStream zip = new ZipInputStream(pipeIn)) {
					extract(zip, dest);
					// drain what is left (zip trailer) so the producer never blocks
					byte[] sink = new byte[1 << 12];
					while (pipeIn.read(sink) >= 0) {
						// discard
					}
				} catch (Throwable t) {
					unzipError.set(t);
					try {
						pipeIn.close();
					} catch (IOException ignored) {
						// nothing to do
					}
				}
			}
		}, "Crypter-unzipper");
		unzipper.setDaemon(true);
		unzipper.start();

		try (InputStream is = new BufferedInputStream(FileProgress.open(archive))) {
			CryptoEngine.decrypt(is, pipeOut, password);
		} catch (IOException e) {
			if (unzipError.get() == null) {
				throw e;
			} // else the unzipper closed the pipe: report its error below
		} finally {
			pipeOut.close();
			// always wait: the caller deletes the temporary folder and nothing must be written into it afterwards
			try {
				unzipper.join();
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new CryptoException("Interrupted");
			}
		}
		if (unzipError.get() != null) {
			Throwable t = unzipError.get();
			if (t instanceof IOException && !(t instanceof java.util.zip.ZipException)) {
				throw (IOException) t; // a full disk, as for a single file
			}
			throw new CryptoException("Cannot extract the decrypted folder: " + t.getClass().getSimpleName());
		}
	}

	// ---------------------------------------------------------------- helpers

	/** An unreadable folder must stop the run: skipping it would give a result that looks complete and is not. */
	/** Most links listed to the user */
	private static final int LINKS_LISTED = 8;

	/**
	 * Links (symbolic links, junctions) inside the folders that lead outside of them. Encrypting follows them, so what
	 * they point to is encrypted as if it were part of the folder, and it comes back as plain files, not as links.
	 *
	 * @return "folder/link -> target", at most a few; empty if there is none
	 */
	public static List<String> linksOutside(File... sources) {
		List<String> found = new ArrayList<String>();
		for (File src : sources == null ? new File[0] : sources) {
			if (src != null && src.isDirectory()) {
				try {
					Path root = src.toPath().toRealPath();
					scanLinks(root, root, src.getName(), found);
				} catch (IOException e) {
					// unreadable folder: the encryption reports it
				}
			}
		}
		return found;
	}

	private static void scanLinks(Path root, Path dir, String shown, List<String> found) {
		File[] children = dir.toFile().listFiles();
		for (File child : children == null ? new File[0] : children) {
			if (found.size() >= LINKS_LISTED) {
				return;
			}
			try {
				Path real = child.toPath().toRealPath();
				if (!real.equals(dir.resolve(child.getName()))) { // reached through a link
					if (!real.startsWith(root)) {
						found.add(shown + "/" + child.getName() + " -> " + real);
					}
				} else if (child.isDirectory()) {
					scanLinks(root, real, shown + "/" + child.getName(), found);
				}
			} catch (IOException e) {
				// unreadable entry: the encryption reports it
			}
		}
	}

	private static File[] childrenOf(File dir) throws IOException {
		File[] children = dir.listFiles();
		if (children == null) {
			throw new IOException("Cannot read the folder " + dir.getName());
		}
		return children;
	}

	/** A folder written into itself would read its own output and grow until the disk is full. */
	private static void requireOutside(File src, File destDir) throws CryptoException, IOException {
		if (src.isDirectory() && (destDir.getCanonicalFile().toPath()).startsWith(src.getCanonicalFile().toPath())) {
			throw new CryptoException("The destination cannot be inside the folder to process: choose another folder");
		}
	}

	private static boolean isPlainZip(File f) {
		if (!f.getName().toLowerCase().endsWith(".zip")) {
			return false;
		}
		return startsAsZip(f);
	}

	private static boolean startsAsZip(File f) {
		byte[] head = new byte[4];
		try (InputStream is = new FileInputStream(f)) {
			return is.read(head) == 4 && head[0] == 'P' && head[1] == 'K';
		} catch (IOException e) {
			return false;
		}
	}

	private static String originalName(String name) {
		String n = name.endsWith(EXT) ? name.substring(0, name.length() - EXT.length()) : name + ".decrypted";
		return n.isEmpty() ? "decrypted" : n;
	}

	private static String stripExt(String name) {
		int dot = name.lastIndexOf('.');
		return dot > 0 ? name.substring(0, dot) : name;
	}

	/** Zip-slip protection: the entry must stay inside the destination. */
	static File safeTarget(File root, String entryName) throws IOException {
		File target = new File(root, entryName);
		String rootPath = root.getCanonicalPath() + File.separator;
		if (!(target.getCanonicalPath() + File.separator).startsWith(rootPath)) {
			throw new IOException("Unsafe path in archive");
		}
		return target;
	}

	/** Never overwrite: name, name (1), name (2)... */
	static File free(File f) {
		if (!f.exists()) {
			return f;
		}
		String name = f.getName();
		int dot = f.isDirectory() ? -1 : name.indexOf('.'); // the folder "v1.5" has no extension
		String base = dot > 0 ? name.substring(0, dot) : name;
		String ext = dot > 0 ? name.substring(dot) : "";
		for (int i = 1;; i++) {
			File c = new File(f.getParentFile(), base + " (" + i + ")" + ext);
			if (!c.exists()) {
				return c;
			}
		}
	}

	private static final class NoCloseOutputStream extends java.io.FilterOutputStream {
		NoCloseOutputStream(OutputStream out) {
			super(out);
		}

		@Override
		public void write(byte[] b, int off, int len) throws IOException {
			out.write(b, off, len);
		}

		@Override
		public void close() throws IOException {
			flush();
		}
	}

	private static final class NoCloseInputStream extends java.io.FilterInputStream {
		NoCloseInputStream(InputStream in) {
			super(in);
		}

		@Override
		public void close() {
			// the zip entry stream is closed by the caller
		}
	}

}
