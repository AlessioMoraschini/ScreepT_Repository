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
package screept.gui.utils;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

import javax.imageio.ImageIO;

import org.apache.log4j.Logger;

import screept.gui.frames.KeyGenFrame;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import various.common.light.files.FileVarious;
import various.common.light.files.FileWorker;
import various.common.light.gui.dialogs.msg.JOptionHelper;
import various.common.light.i18n.I18n;

public class ImageWorkerScreepT {

	// ImageWorker logger creation
	static Logger loGGer = Logger.getLogger(ImageWorkerScreepT.class);

	//////////////////////
	// FIELDS //
	//////////////////////
	public final static int ORIZ_OPTION = 0; 
	public final static int VERT_OPTION = 1; 
	
	public final static String[] SUPPORTED_EXTENSIONS = ImageIO.getWriterFileSuffixes();
	
	private final static int MAX_INT = Integer.MAX_VALUE;
	SecureRandom rand;

	public final static int MAX_WIDTH_GEN = 4000;
	public final static int MAX_HEIGHT_GEN = 4000;

	private BufferedImage image;
	private File imageFile;

	//////////////////////
	// CONSTRUCTOR // NB il file sorgente deve esistere, altrimenti lancia
	////////////////////// eccezione!
	//////////////////////

	public ImageWorkerScreepT(String imgPath) throws IOException {
		imageFile = new File(imgPath);
		image = ImageIO.read(imageFile);
	}

	public ImageWorkerScreepT(File imgFile) throws IOException {
		imageFile = imgFile;
		image = ImageIO.read(imgFile);
	}

	public ImageWorkerScreepT(BufferedImage img) {
		image = img;
	}

	//////////////////////
	// METHODS //
	//////////////////////

	
	/**
	 * metodo che crea un'immagine casuale di i*j pixel e aggiorna la progress bar
	 * passata come parametro
	 * 
	 * @param progressBar
	 *            this is the bar to update
	 * 
	 * @return BufferedImage keyImage
	 */
	/**
	 * Random key image. progress gets the percentage of the rows done; when cancel becomes true the work stops
	 * and null is returned: no image at all.
	 */
	public static synchronized BufferedImage generateKeyImage(int width, int height, int imgType, IntConsumer progress, AtomicBoolean cancel) {
		// use secure random for more entrophy on the key
		SecureRandom random;
		
		try {
			SecureRandom.getInstanceStrong();
		} catch (NoSuchAlgorithmException e) {
		}
		random = new SecureRandom();

		if (width > MAX_WIDTH_GEN) {
			width = MAX_WIDTH_GEN;
		}
		if (height > MAX_HEIGHT_GEN) {
			height = MAX_HEIGHT_GEN;
		}
				
		BufferedImage generatedKeyimg = new BufferedImage(width, height, imgType);

		int pixelRGBValue = 0;

		for (int i = 0; i < height; i++) {
			if (cancel != null && cancel.get()) {
				loGGer.info("Key generation stopped by user");
				return null;
			}
			// for each row report the progress in %
			if (progress != null) {
				progress.accept((int) (i / (float) height * 100));
			}
			
			for (int j = 0; j < width; j++) {
				// per ogni colonna
				pixelRGBValue = random.nextInt(MAX_INT)-random.nextInt(MAX_INT);
				generatedKeyimg.setRGB(j, i, pixelRGBValue);
			}
		}
	   	loGGer.info("Key generated!");
		return generatedKeyimg;
	}
	
	/**
	 * Adds the key to the dictionary folder: see {@link #addKeyImage}. The user is asked about a name already used.
	 */
	public static File addKeyImgToDictionary(String imageName, BufferedImage img, KeyGenFrame parent) throws IOException {
		try {
			return addKeyImage(new File(KeyGenFrame.KEY_DICTIONARY), imageName, img,
					file -> new JOptionHelper(parent).yesOrNo("File " + file.getName() + " exists, overwrite it?"));
		} finally {
			parent.getBtnGenerateKey().setEnabled(true);
			parent.getBtnExport().setEnabled(true);
		}
	}

	/** @return the file written: a new name if the one chosen is used and must stay. An exception means that nothing was added or replaced */
	static File addKeyImage(File folder, String imageName, BufferedImage img, Predicate<File> overwrite) throws IOException {
		if (imageName.trim().isEmpty() || imageName.matches(".*[\\\\/:*?\"<>|].*")) {
			throw new IOException(I18n.t("tpl.invalid_name"));
		}
		File file = FileVarious.withExtension(new File(folder, imageName.trim()), ".png");
		if (file.exists() && !overwrite.test(file)) {
			file = FileVarious.uniqueJavaObjFile(file);
		}
		saveKeyImage(img, file);
		return file;
	}

	/** The old image goes only when the new one is complete: without it the files encrypted with it are lost */
	public static void saveKeyImage(BufferedImage img, File file) throws IOException {
		File folder = file.getAbsoluteFile().getParentFile();
		folder.mkdirs();
		File complete = File.createTempFile("key", ".tmp", folder); // beside it: the key must not touch another disk
		try {
			if (!ImageIO.write(img, "png", complete)) {
				throw new IOException("This image cannot be written as png");
			}
			FileWorker.copyAndReplace(complete, file);
			loGGer.info("Image written: " + file.getAbsolutePath());
		} finally {
			complete.delete();
		}
	}
	
	/////////////////////
	// GETTERS & SETTERS /
	//////////////////////

	public File getImageFile() {
		return imageFile;
	}

	public void setImageFile(File imageFile) {
		this.imageFile = imageFile;
	}

	public BufferedImage getImage() {
		return image;
	}

	public void setImage(BufferedImage image) {
		this.image = image;
	}

}
