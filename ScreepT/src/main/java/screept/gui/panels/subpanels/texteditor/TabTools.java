/*
 * =============================================================================
 *
 *   Copyright (c) 2019, AM-Design-Development (Alessio Moraschini)
 *
 * =============================================================================
 */
package screept.gui.panels.subpanels.texteditor;

import java.io.File;
import java.util.Locale;

import javax.imageio.ImageIO;

import gui.commons.tabs.TabContent;
import gui.texteditor.commons.om.TabTextEditorObject;

/** What the toolbar and its menus can do on the tab in front: the only place that decides it */
public final class TabTools {

	/** A normal text tab */
	public static final TabTools TEXT = new TabTools(true, true, true, false, false);

	/** Search, replace, Base64, font, transformations... */
	public final boolean text;
	/** Undo and redo */
	public final boolean history;
	/** Go to line */
	public final boolean lineNumbers;
	/** Image to text (OCR) on the file of the tab */
	public final boolean imageToText;
	/** PDF to text on the file of the tab */
	public final boolean pdfToText;

	private TabTools(boolean text, boolean history, boolean lineNumbers, boolean imageToText, boolean pdfToText) {
		this.text = text;
		this.history = history;
		this.lineNumbers = lineNumbers;
		this.imageToText = imageToText;
		this.pdfToText = pdfToText;
	}

	public static TabTools of(TabTextEditorObject tab) {
		return tab == null || !tab.isEmbeddedViewer() ? TEXT : of(tab.viewer);
	}

	public static TabTools of(TabContent viewer) {
		File file = viewer.getFile();
		String name = file == null ? "" : file.getName().toLowerCase(Locale.ROOT);
		String extension = name.substring(name.lastIndexOf('.') + 1);
		boolean image = false;
		for (String suffix : ImageIO.getReaderFileSuffixes()) {
			image |= !suffix.isEmpty() && suffix.equalsIgnoreCase(extension);
		}
		return new TabTools(viewer.supportsTextTools(), viewer.supportsEditHistory(), viewer.supportsLineNumbers(), image, "pdf".equals(extension));
	}
}
