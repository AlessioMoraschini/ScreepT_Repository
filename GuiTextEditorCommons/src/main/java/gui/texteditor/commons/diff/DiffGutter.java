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
package gui.texteditor.commons.diff;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.HierarchyEvent;
import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;

import org.apache.log4j.Logger;
import org.fife.ui.rtextarea.Gutter;
import org.fife.ui.rtextarea.RTextArea;

import gui.texteditor.commons.om.TabTextEditorObject;

/**
 * Marks in the line number column the lines changed since the file was saved: blue modified, green added,
 * red triangle where lines were removed. The saved text is read from disk (only when the file changes), the diff
 * runs off the EDT and only while the tab is visible.
 * <p>
 * When the editor saves the tab ({@link #saved()}) the marks that were shown stay, painted faded (same colours, half
 * opacity), until the first edit or until the file is read again ({@link #refresh()}).
 */
public final class DiffGutter {

	private static final Logger LOGGER = Logger.getLogger(DiffGutter.class);

	static final long MAX_FILE_BYTES = 8L * 1024 * 1024;
	static final int MAX_LINES = 150_000;
	private static final int TICK_MS = 600;
	private static final int STRIPE = 4;

	public static final Color ADDED = new Color(0x59A869);
	public static final Color MODIFIED = new Color(0x4C8DDB);
	public static final Color REMOVED = new Color(0xE05252);

	private static final int FADED_ALPHA = 128;
	private static final Color FADED_ADDED = withAlpha(ADDED, FADED_ALPHA);
	private static final Color FADED_MODIFIED = withAlpha(MODIFIED, FADED_ALPHA);
	private static final Color FADED_REMOVED = withAlpha(REMOVED, FADED_ALPHA);

	private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
		Thread thread = new Thread(r, "diff-gutter");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY);
		return thread;
	});

	private final TabTextEditorObject tab;
	private final RTextArea textArea;
	private final Gutter gutter;
	private final Timer timer;
	private final AtomicBoolean busy = new AtomicBoolean();
	private volatile boolean textChanged = true;
	private volatile LineDiff.Result result;
	/** Marks shown when the tab was saved, drawn faded until the next edit or reload (written on the EDT, or by a document edit) */
	private volatile LineDiff.Result faded;
	/** Bumped by every save: a diff computed before it compares with the old file and is thrown away */
	private volatile int generation;
	/** File stamp of the last diff, null = to compute */
	private String lastStamp;
	/** Saved text read from disk, valid for {@link #savedStamp} (used only by the worker) */
	private String savedText;
	private String savedStamp;

	private final DocumentListener docListener = new DocumentListener() {
		@Override
		public void insertUpdate(DocumentEvent e) {
			textChanged = true;
			dropFaded();
		}

		@Override
		public void removeUpdate(DocumentEvent e) {
			textChanged = true;
			dropFaded();
		}

		@Override
		public void changedUpdate(DocumentEvent e) {
			// attributes only
		}
	};

	private DiffGutter(TabTextEditorObject tab, Gutter gutter) {
		this.tab = tab;
		this.textArea = tab.textArea;
		this.gutter = gutter;

		Color line = gutter.getBorderColor();
		StripeBorder border = new StripeBorder();
		border.setColor(line);
		gutter.setBorder(border);

		textArea.getDocument().addDocumentListener(docListener);
		textArea.addPropertyChangeListener("document", e -> {
			if (e.getOldValue() instanceof Document) {
				((Document) e.getOldValue()).removeDocumentListener(docListener);
			}
			if (e.getNewValue() instanceof Document) {
				((Document) e.getNewValue()).addDocumentListener(docListener);
			}
			textChanged = true;
		});

		timer = new Timer(TICK_MS, e -> tick());
		timer.setInitialDelay(150);
		// runs only while the tab is on screen: a closed tab stops it and can be collected
		gutter.addHierarchyListener(e -> {
			if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
				if (gutter.isShowing()) {
					timer.restart();
				} else {
					timer.stop();
				}
			}
		});
	}

	public static DiffGutter install(TabTextEditorObject tab, Gutter gutter) {
		return new DiffGutter(tab, gutter);
	}

	/** Compares again now, reading the file again, even if the tab is not on screen (after a reload, an encoding change...) */
	public void refresh() {
		dropFaded();
		lastStamp = null;
		compare(true);
	}

	/**
	 * To call after the editor wrote the text of the tab over its file: the marks shown until now stay, faded, until the
	 * first edit or {@link #refresh()}. A save with no marks shown keeps the faded ones of the previous save.
	 */
	public void saved() {
		if (!SwingUtilities.isEventDispatchThread()) {
			SwingUtilities.invokeLater(this::saved);
			return;
		}
		generation++;
		LineDiff.Result shown = result;
		if (shown != null) {
			faded = shown;
			show(null); // the text is the saved one now
		}
	}

	/** Current marks, null when the text is the same as the saved one or the tab is not compared */
	public LineDiff.Result getResult() {
		return result;
	}

	/** Marks of the last save, painted faded while the text is still the saved one; null when none */
	public LineDiff.Result getFaded() {
		return faded;
	}

	private void dropFaded() {
		if (faded != null) {
			faded = null;
			gutter.repaint();
		}
	}

	private static Color withAlpha(Color c, int alpha) {
		return new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha);
	}

	private void tick() {
		if (gutter.isShowing()) {
			compare(false);
		}
	}

	/** Starts a comparison in the worker when the text or the file changed (always when forced) */
	private void compare(boolean force) {
		if (busy.get()) {
			return;
		}
		File file = tab.loadedFile;
		if (!isComparable(file)) {
			lastStamp = null;
			show(null);
			return;
		}
		String encoding = tab.encoding != null ? tab.encoding : System.getProperty("file.encoding");
		String stamp = file.getAbsolutePath() + '|' + file.lastModified() + '|' + file.length() + '|' + encoding;
		if (!force && !textChanged && stamp.equals(lastStamp)) {
			return;
		}
		textChanged = false;
		lastStamp = stamp;
		String text = textArea.getText();
		final int gen = generation;
		busy.set(true);
		WORKER.execute(() -> {
			try {
				LineDiff.Result diff = compute(file, stamp, encoding, text);
				SwingUtilities.invokeLater(() -> {
					if (gen == generation) {
						show(diff);
					}
				});
			} catch (Exception | OutOfMemoryError ex) {
				LOGGER.debug("Diff with the saved file not available: " + ex.getMessage());
				SwingUtilities.invokeLater(() -> show(null));
			} finally {
				busy.set(false);
			}
		});
	}

	private boolean isComparable(File file) {
		return file != null && !tab.isEmbeddedViewer() && !tab.isEncrypted() && !tab.isLazyPending()
				&& !tab.getTailMode().get() && file.isFile() && file.length() <= MAX_FILE_BYTES
				&& textArea.getLineCount() <= MAX_LINES;
	}

	private LineDiff.Result compute(File file, String stamp, String encoding, String text) throws Exception {
		if (!stamp.equals(savedStamp)) {
			savedText = new String(Files.readAllBytes(file.toPath()), Charset.forName(encoding));
			savedStamp = stamp;
		}
		String[] savedLines = LineDiff.lines(comparableSaved(savedText, text));
		if (savedLines.length > MAX_LINES) {
			return null;
		}
		// lines of the document are split by \n only: a \r is a character of its line there
		LineDiff.Result diff = LineDiff.diff(savedLines, LineDiff.lines(withoutBom(text).replace("\r", "")));
		return diff.isClean() ? null : diff;
	}

	/**
	 * The loader ends every line with a line break, the last one too: a file without a final one gets it here when the
	 * editor text has it. Not always: after a save the text is exactly what is on disk.
	 */
	private static String comparableSaved(String saved, String text) {
		boolean addEol = text.endsWith("\n") && !saved.isEmpty() && !saved.endsWith("\n") && !saved.endsWith("\r");
		return withoutBom(addEol ? saved + "\n" : saved);
	}

	private static String withoutBom(String s) {
		return !s.isEmpty() && s.charAt(0) == '\uFEFF' ? s.substring(1) : s;
	}

	private void show(LineDiff.Result diff) {
		if (result != diff) {
			result = diff;
			gutter.repaint();
		}
	}

	private int lineAt(int y) {
		try {
			return textArea.getLineOfOffset(textArea.viewToModel(new Point(0, y)));
		} catch (BadLocationException e) {
			return 0;
		}
	}

	/** Top of a line in the gutter (same coordinates as the text area), -1 if hidden by a fold */
	private int top(int line) {
		try {
			return textArea.yForLine(line);
		} catch (BadLocationException e) {
			return -1;
		}
	}

	/** The gutter border with the stripe of the marks between the line numbers and its separator line */
	private final class StripeBorder extends Gutter.GutterBorder {

		StripeBorder() {
			super(0, 0, 0, 1);
			setEdges(0, 0, 0, 1);
		}

		/** The gutter sets its edges again when the orientation changes: the stripe stays on the text side (left to right only) */
		@Override
		public void setEdges(int top, int left, int bottom, int right) {
			super.setEdges(top, left, bottom, left == 0 ? right + STRIPE : right);
		}

		@Override
		public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
			super.paintBorder(c, g, x, y, width, height);
			LineDiff.Result diff = result;
			boolean fade = diff == null;
			if (fade) {
				diff = faded;
			}
			if (diff == null || right <= 1) {
				return;
			}
			Rectangle clip = g.getClipBounds();
			if (clip == null) {
				clip = ((JComponent) c).getVisibleRect();
			}
			Graphics2D g2 = (Graphics2D) g.create();
			try {
				g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				int x0 = width - right;
				int w = right - 1;
				int lineCount = textArea.getLineCount();
				int first = lineAt(clip.y);
				int last = Math.min(lineAt(clip.y + clip.height) + 1, lineCount);
				int lineHeight = textArea.getLineHeight();
				for (int line = first; line <= last; line++) {
					int top = line < lineCount ? top(line) : -1;
					if (line < lineCount && top < 0) {
						continue; // folded
					}
					if (line < lineCount && line < diff.marks.length && diff.marks[line] != LineDiff.NONE) {
						int next = line + 1 < lineCount ? top(line + 1) : -1;
						int h = next > top ? next - top : lineHeight;
						g2.setColor(diff.marks[line] == LineDiff.ADDED ? (fade ? FADED_ADDED : ADDED) : (fade ? FADED_MODIFIED : MODIFIED));
						g2.fillRect(x0, top, w, h);
					}
					if (line < diff.removedBefore.length && diff.removedBefore[line]) {
						int edge = line < lineCount ? top : top(lineCount - 1) + lineHeight;
						int half = Math.max(3, w);
						g2.setColor(fade ? FADED_REMOVED : REMOVED);
						g2.fillPolygon(new int[] {x0, x0 + w, x0}, new int[] {edge - half, edge, edge + half}, 3);
					}
				}
			} finally {
				g2.dispose();
			}
		}
	}
}
