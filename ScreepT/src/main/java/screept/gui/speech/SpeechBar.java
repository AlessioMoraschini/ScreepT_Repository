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
package screept.gui.speech;

import java.awt.FontMetrics;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.HierarchyEvent;
import java.awt.RenderingHints;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.TargetDataLine;
import javax.swing.AbstractButton;
import javax.swing.JCheckBox;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JProgressBar;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.JSlider;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.JTextComponent;
import javax.swing.text.Position;

import org.apache.log4j.Logger;
import org.fife.ui.rtextarea.RTextArea;

import com.formdev.flatlaf.util.UIScale;

import gui.commons.frameutils.frame.arch.ToolStyle;
import initializer.configs.impl.INItializer;
import maingUI.AppContext;
import screept.gui.frames.GraphicPreferencesFrame;
import initializer.configs.impl.om.SpeechOption;
import multimedia.conversion.media.MediaEngine.CancelledException;
import multimedia.conversion.speech.SpeechEngine;
import multimedia.conversion.speech.SpeechEngine.Choice;
import multimedia.conversion.speech.SpeechEngine.Download;
import multimedia.conversion.speech.SpeechEngine.Task;
import multimedia.conversion.speech.SpeechEngines;
import net.miginfocom.swing.MigLayout;
import screept.gui.panels.subpanels.texteditor.toolbar.EditorIcons;
import screept.gui.panels.subpanels.texteditor.toolbar.ToolbarComponents;
import screept.gui.panels.subpanels.texteditor.toolbar.ToolbarStyle;
import various.common.light.i18n.I18n;

/**
 * Reads a text aloud or writes down what is said, in one bar that appears under the text and goes away when it is done. The first
 * time it offers to download what is missing. Any window with a text can have one; only one at a time makes or hears sounds.
 */
public class SpeechBar extends JPanel {

	private static final long serialVersionUID = 1L;
	private static final Logger logger = Logger.getLogger(SpeechBar.class);
	private static final int[] SPEEDS = { 75, 100, 125, 150, 175, 200 };
	private static final Color RECORDING = new Color(232, 84, 78);
	/** Of the icons of what is going on now */
	public static final Color ACTIVE = RECORDING;
	private static final String READING = "speechReading";
	private static final String DICTATING = "speechDictating";

	private static SpeechBar active;
	/** Stops who, outside of the bars, is making sounds */
	private static Runnable other;

	private final INItializer config;
	private final Runnable openSettings;
	/** For the narrow windows: the sentence has its own row and the choices are only in the options */
	private final boolean compact;
	private final JLabel message = new JLabel();

	/** Grows at every new job: what an old one still says is ignored */
	private volatile int job;
	private SpeechDownload download;

	private JTextComponent target;
	private List<String> pieces = Collections.emptyList();
	private List<Position[]> positions = Collections.emptyList();
	private int piece;
	private Object highlight;
	private Reader reader;
	/** Of this reading only: the next one starts with that of the options */
	private int speedNow;
	private ToolbarComponents.Button playPause;

	private Recording recording;
	private boolean toldReading;
	private boolean toldDictating;
	private LevelMeter meter;
	/** The microphone is closed and the last words are being written */
	private boolean finishing;
	/** What was understood since the dictation started */
	private final StringBuilder understood = new StringBuilder();

	/** @param openSettings shows the options of the speech, null when there is no way to */
	public SpeechBar(INItializer config, Runnable openSettings, boolean compact) {
		this.compact = compact;
		this.config = config;
		this.openSettings = openSettings;
		setBackground(ToolbarStyle.BACKGROUND);
		setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, ToolbarStyle.LINE));
		message.setForeground(ToolbarStyle.ICON);
		setVisible(false);
		// a window that is closed, or a panel that gives its place to another, leaves nothing that speaks or listens unseen
		addHierarchyListener(e -> {
			if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && !isShowing() && isVisible()) {
				close();
			}
		});
	}

	/** The bar of a chat or of the notes: narrow */
	public static SpeechBar narrow() {
		return new SpeechBar(AppContext.live().config(), GraphicPreferencesFrame::openSpeech, true);
	}

	/** False without the plugin */
	public static boolean isAvailable() {
		return SpeechEngines.get() != null;
	}

	Reader.Output speakers() {
		return new Speakers(options().output, () -> options().volume);
	}

	TargetDataLine microphone() throws LineUnavailableException {
		return AudioDevices.input(options().input, Recording.RATE);
	}

	private SpeechOption options() {
		return config.getSpeechOpt();
	}

	// ------------------------------------------------------------------ what the windows call

	/** Reads the selection, or from the sentence at the caret to the end; stops when it was already reading */
	public void toggleReading(JTextComponent text) {
		if (reader != null || !isAvailable()) {
			close();
			return;
		}
		begin();
		target = text;
		String all = text.getText();
		int start = text.getSelectionStart();
		int end = text.getSelectionEnd();
		boolean selected = end > start;
		String language = SpeechChoice.language(options(), SpeechEngines.get());
		List<int[]> cuts = SpeechText.split(selected ? all.substring(start, end) : all, java.util.Locale.forLanguageTag(language));
		int offset = selected ? start : 0;
		String from = selected ? all.substring(start, end) : all;
		pieces = new ArrayList<String>();
		positions = new ArrayList<Position[]>();
		try {
			for (int[] cut : cuts) {
				pieces.add(from.substring(cut[0], cut[1]));
				positions.add(new Position[] { text.getDocument().createPosition(offset + cut[0]), text.getDocument().createPosition(offset + cut[1]) });
			}
		} catch (BadLocationException e) {
			logger.warn("The text changed while it was being read", e);
		}
		piece = selected ? 0 : SpeechText.indexAt(cuts, text.getCaretPosition());
		read();
	}

	/** Reads a text that is not in an editor, as a message */
	public void read(String text) {
		if (!isAvailable()) {
			return;
		}
		begin();
		target = null;
		pieces = new ArrayList<String>();
		positions = Collections.emptyList();
		for (int[] cut : SpeechText.split(text, java.util.Locale.forLanguageTag(SpeechChoice.language(options(), SpeechEngines.get())))) {
			pieces.add(text.substring(cut[0], cut[1]));
		}
		piece = 0;
		read();
	}

	/** Listens and shows what it understands while the user speaks, writing it at the caret when asked to; ends when it was already on */
	public void toggleDictation(JTextComponent text) {
		if (recording != null) {
			finish();
			return;
		}
		if (finishing || !isAvailable()) {
			return;
		}
		begin();
		target = text;
		record();
	}

	public boolean isReading() {
		return reader != null;
	}

	public boolean isDictating() {
		return recording != null;
	}

	/** The button has this icon while the bar reads, or dictates, and its own the rest of the time */
	public void light(AbstractButton button, boolean reading, Icon active) {
		Icon usual = button.getIcon();
		addPropertyChangeListener(reading ? READING : DICTATING, e -> button.setIcon((Boolean) e.getNewValue() ? active : usual));
	}

	private void tellButtons() {
		boolean reading = isReading();
		boolean dictating = isDictating();
		if (reading != toldReading) {
			toldReading = reading;
			firePropertyChange(READING, !reading, reading);
		}
		if (dictating != toldDictating) {
			toldDictating = dictating;
			firePropertyChange(DICTATING, !dictating, dictating);
		}
	}

	/** Stops everything and hides the bar */
	public void close() {
		stop();
		if (active == this) {
			active = null;
		}
		setVisible(false);
	}

	@Override
	public void removeNotify() {
		stop(); // the window was closed: nobody could stop the voice any more
		super.removeNotify();
	}

	/** The bars are closed, and the first that starts stops the one that is heard now */
	static void onlyThisIsHeard(Runnable stop) {
		if (active != null) {
			active.close();
		}
		other = stop;
	}

	private void begin() {
		if (other != null) {
			other.run();
			other = null;
		}
		speedNow = options().speed;
		if (active != null && active != this) {
			active.close();
		}
		stop();
		active = this;
		SpeechEngines.get().setIdleMinutes(options().idleMinutes);
	}

	private void stop() {
		job++;
		if (download != null) {
			download.cancel();
			download = null;
		}
		if (reader != null) {
			reader.stop();
			reader = null;
		}
		if (recording != null) {
			recording.cancel();
			recording = null;
		}
		finishing = false;
		removeHighlight();
		tellButtons();
	}

	// ------------------------------------------------------------------ setup

	/** True when the engine has all it needs; otherwise it offers the download, then goes on by itself */
	private boolean ready(Task task, String choice, String what, Runnable then) {
		SpeechEngine engine = SpeechEngines.get();
		String problem = engine.problem(task, SpeechChoice.language(options(), engine));
		if (problem != null) {
			tell(problem);
			return false;
		}
		List<Download> missing = engine.missing(task, choice);
		if (missing.isEmpty()) {
			return true;
		}
		message.setText(I18n.fmt("speech.needs_download", what, SpeechDownload.size(missing)));
		message.setToolTipText(I18n.t("speech.stays_here"));
		JButton details = textButton(I18n.t("speech.details"));
		details.addActionListener(e -> {
			JPopupMenu popup = new JPopupMenu();
			popup.add(new JLabel(SpeechDownload.detailsHtml(missing)));
			popup.show(details, 0, -popup.getPreferredSize().height);
		});
		JButton start = textButton(compact ? I18n.fmt("speech.download_size", SpeechDownload.size(missing)) : I18n.t("speech.download"));
		start.setForeground(Color.WHITE);
		start.setBackground(ToolStyle.GREEN);
		start.addActionListener(e -> download(engine, missing, then));
		fill("[grow,fill][][][][]", message, start, details, voiceMenu(task), closeButton());
		return false;
	}

	private void download(SpeechEngine engine, List<Download> missing, Runnable then) {
		int mine = ++job;
		JProgressBar bar = new JProgressBar(0, 100);
		bar.setStringPainted(true);
		message.setText(I18n.fmt("speech.downloading", SpeechDownload.size(missing)));
		JButton cancel = textButton(I18n.t("common.cancel"));
		cancel.addActionListener(e -> close());
		fill("[][grow,fill][]", message, bar, cancel);
		download = SpeechDownload.start(engine, missing, fraction -> bar.setValue((int) (fraction * 100)), error -> {
			if (mine != job) {
				return;
			}
			download = null;
			if (error == null) {
				then.run();
			} else if (!(error instanceof CancelledException)) {
				failed("speech.download_failed", error);
			}
		});
	}

	private void failed(String text, Exception e) {
		logger.warn("Speech: " + text, e);
		tell(I18n.fmt(text, e.getMessage() == null ? e.toString() : e.getMessage()));
	}

	/** A sentence that stays until the user closes it */
	private void tell(String text) {
		message.setText(text);
		message.setToolTipText(text);
		fill("[grow,fill][]", message, closeButton());
	}

	// ------------------------------------------------------------------ reading

	private void read() {
		if (pieces.isEmpty()) {
			tell(I18n.t("speech.nothing_to_read"));
			return;
		}
		SpeechEngine engine = SpeechEngines.get();
		String language = SpeechChoice.language(options(), engine);
		Choice choice = SpeechChoice.voice(options(), engine, language);
		if (!ready(Task.READ, choice.id, I18n.fmt("speech.to_read", SpeechChoice.languageName(language)), this::read)) {
			return;
		}
		int mine = ++job;
		playPause = button(EditorIcons.Kind.PAUSE, "speech.pause", () -> {
			if (reader != null) {
				reader.pause(!reader.isPaused());
			}
		});
		ToolbarComponents.Button previous = button(EditorIcons.Kind.PREVIOUS, "speech.previous", () -> skip(-1));
		ToolbarComponents.Button next = button(EditorIcons.Kind.NEXT, "speech.next", () -> skip(1));
		message.setToolTipText(null);
		showPiece(true);
		fill("[][][][]8[grow,fill][][][][]", previous, playPause, next, button(EditorIcons.Kind.STOP, "speech.stop", this::close), message,
				speedMenu(), volumeMenu(), voiceMenu(Task.READ), settingsButton(), closeButton());
		Reader started = new Reader(pieces, piece, voice(engine, choice), options().pause, speakers(),
				new Reader.Listener() {
					private void later(Runnable action) {
						SwingUtilities.invokeLater(() -> {
							if (mine == job) {
								action.run();
							}
						});
					}

					@Override
					public void piece(int index) {
						later(() -> {
							piece = index;
							showPiece(false);
						});
					}

					@Override
					public void state(Reader.State state) {
						later(() -> showState(state));
					}

					@Override
					public void failed(Exception e) {
						later(() -> {
							stop();
							SpeechBar.this.failed("speech.reading_failed", e);
						});
					}
				});
		reader = started;
		started.start();
		tellButtons();
	}

	private Reader.Voice voice(SpeechEngine engine, Choice choice) {
		float speed = SpeechOption.limit(speedNow, SpeechOption.MIN_SPEED, SpeechOption.MAX_SPEED) / 100f;
		float expression = SpeechOption.limit(options().expression, 0, SpeechOption.MAX_LEVEL) / 100f;
		return text -> engine.speak(SpeechText.spoken(text), choice.id, speed, expression);
	}

	private void skip(int count) {
		if (reader != null) {
			reader.skip(count);
		}
	}

	private void showState(Reader.State state) {
		if (state == Reader.State.STOPPED) {
			close();
			return;
		}
		boolean paused = state == Reader.State.PAUSED;
		playPause.setIcon(EditorIcons.of(paused ? EditorIcons.Kind.PLAY : EditorIcons.Kind.PAUSE, ToolbarStyle.ICON_SIZE));
		playPause.setToolTipText(I18n.t(paused ? "speech.resume" : "speech.pause"));
		showPiece(state == Reader.State.PREPARING);
	}

	private void showPiece(boolean preparing) {
		message.setText(preparing ? I18n.t("speech.preparing") : I18n.fmt("speech.position", piece + 1, pieces.size()));
		removeHighlight();
		if (target == null || piece >= positions.size() || !options().follow) {
			return;
		}
		int start = positions.get(piece)[0].getOffset();
		int end = positions.get(piece)[1].getOffset();
		try {
			highlight = target.getHighlighter().addHighlight(start, end, new DefaultHighlighter.DefaultHighlightPainter(highlightColor()));
			Rectangle first = target.modelToView(start);
			Rectangle last = target.modelToView(end);
			if (first != null && last != null && !target.getVisibleRect().contains(first.x, last.y + last.height)) {
				// some lines above it stay in view, to know where one is
				int height = target.getVisibleRect().height;
				target.scrollRectToVisible(new Rectangle(0, Math.max(0, first.y - height / 3), 1, height));
			}
		} catch (BadLocationException e) {
			logger.debug("Piece no longer in the text", e);
		}
	}

	private static Color highlightColor() {
		Color accent = ToolbarStyle.accent();
		return new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 90);
	}

	private void removeHighlight() {
		if (highlight != null && target != null) {
			target.getHighlighter().removeHighlight(highlight);
		}
		highlight = null;
	}

	/** A new voice, speed or language, while reading or not */
	private void optionsChanged(Task task) {
		SpeechChoice.save(config);
		if (task == Task.DICTATE) {
			record();
			return;
		}
		SpeechEngine engine = SpeechEngines.get();
		Choice choice = SpeechChoice.voice(options(), engine, SpeechChoice.language(options(), engine));
		if (reader != null && engine.missing(Task.READ, choice.id).isEmpty()) {
			reader.change(voice(engine, choice), options().pause);
			repaintMenus();
		} else {
			int from = piece;
			stop();
			piece = from;
			read();
		}
	}

	// ------------------------------------------------------------------ dictation

	private void record() {
		if (recording != null) {
			recording.cancel();
			recording = null;
			tellButtons();
		}
		SpeechEngine engine = SpeechEngines.get();
		String language = SpeechChoice.language(options(), engine);
		Choice model = SpeechChoice.model(options(), engine);
		if (!ready(Task.DICTATE, model.id, I18n.t("speech.to_dictate"), this::record)) {
			return;
		}
		int mine = ++job;
		meter = new LevelMeter();
		message.setText(I18n.t("speech.opening_microphone"));
		message.setToolTipText(null);
		understood.setLength(0);
		JCheckBox write = new JCheckBox(I18n.t("speech.write_it"), options().write);
		write.setToolTipText(I18n.t("speech.write_it_tip"));
		write.setOpaque(false);
		write.setForeground(ToolbarStyle.ICON);
		write.setFocusable(false); // the caret stays in the text
		write.addActionListener(e -> {
			options().write = write.isSelected();
			SpeechChoice.save(config);
		});
		JButton done = textButton(I18n.t("speech.done"));
		done.setForeground(Color.WHITE);
		done.setBackground(ToolStyle.GREEN);
		done.addActionListener(e -> finish());
		fill("[]8[grow,fill][][][][]", meter, message, write, done, voiceMenu(Task.DICTATE), settingsButton());
		background(() -> {
			Recording started;
			try {
				started = Recording.start(microphone(), () -> options().gain, options().autoStop, true, new Recording.Listener() {
					@Override
					public void heard(float level, int seconds) {
						SwingUtilities.invokeLater(() -> {
							if (mine == job) {
								meter.show(level);
								if (understood.length() == 0 && message.getToolTipText() == null) {
									message.setText(I18n.fmt("speech.listening", String.format("%d:%02d", seconds / 60, seconds % 60)));
								}
							}
						});
					}

					@Override
					public void ended() {
						SwingUtilities.invokeLater(() -> {
							if (mine == job) {
								finish();
							}
						});
					}
				});
				Recording opened = started;
				SwingUtilities.invokeLater(() -> {
					if (mine == job) {
						recording = opened;
						tellButtons();
					} else {
						opened.cancel();
					}
				});
			} catch (Exception e) {
				SwingUtilities.invokeLater(() -> {
					if (mine == job) {
						failed("speech.no_microphone", e);
					}
				});
				return;
			}
			try {
				// the model is loaded while the user starts speaking
				engine.transcribe(new float[SpeechEngine.RECORDING_RATE / 5], language, model.id);
				listen(started, engine, language, model.id, mine);
			} catch (Exception e) {
				started.cancel();
				SwingUtilities.invokeLater(() -> {
					if (mine == job) {
						failed("speech.writing_failed", e);
					}
				});
			}
		});
	}

	/** Transcribes again and again the phrase being said, for the preview, and once more when it is over: that one is written */
	private void listen(Recording sound, SpeechEngine engine, String language, String model, int mine) throws Exception {
		int seen = 0;
		while (mine == job) {
			boolean over = !sound.isRunning(); // asked before taking the samples: nothing said later is lost
			float[] samples = sound.samples();
			int end = Recording.phraseEnd(samples);
			if (end < 0 && over) {
				end = samples.length;
			}
			if (end >= 0) {
				float[] phrase = Arrays.copyOf(samples, end);
				String text = Recording.hasVoice(phrase) ? SpeechText.newLines(SpeechText.phrase(heard(engine.transcribe(phrase, language, model), false)), SpeechChoice.newLine(options(), language)) : "";
				sound.forget(end);
				seen = 0;
				boolean last = over && end == samples.length;
				SwingUtilities.invokeLater(() -> {
					if (mine == job) {
						phraseOver(text, language, last);
					}
				});
				if (last) {
					return;
				}
			} else if (!Recording.hasVoice(samples)) {
				sound.forget(Math.max(0, samples.length - Recording.RATE / 2)); // the start of a word may be there already
				seen = 0;
				Thread.sleep(100);
			} else if (samples.length - seen >= Recording.RATE / 2) {
				seen = samples.length;
				String text = SpeechText.newLines(heard(engine.transcribe(samples, language, model), true).trim(), SpeechChoice.newLine(options(), language));
				SwingUtilities.invokeLater(() -> {
					if (mine == job && !finishing) {
						preview(text, language);
					}
				});
			} else {
				Thread.sleep(50);
			}
		}
	}

	private String heard(String text, boolean stillSpeaking) {
		return options().noises ? text : SpeechText.withoutNoises(text, stillSpeaking);
	}

	/** The end is what matters: a text too long for the bar loses its first words */
	private void preview(String current, String language) {
		String all = (understood + SpeechText.joined(understood.toString(), current, "", language)).replace("\n", " \u21b5 ");
		if (all.isEmpty()) {
			return;
		}
		message.setToolTipText(I18n.t("speech.write_it_tip"));
		String shown = all;
		FontMetrics metrics = message.getFontMetrics(message.getFont());
		while (message.getWidth() > 0 && metrics.stringWidth(shown) > message.getWidth() && shown.length() > 2) {
			shown = "\u2026" + shown.substring(shown.startsWith("\u2026") ? 2 : 1);
		}
		message.setText(shown);
	}

	private void phraseOver(String text, String language, boolean last) {
		if (!text.isEmpty()) {
			boolean first = understood.length() == 0;
			understood.append(SpeechText.joined(understood.toString(), text, "", language));
			if (options().write && !insert(target, text, language, first)) {
				return;
			}
		}
		if (!last) {
			preview("", language);
		} else if (understood.length() == 0) {
			tell(I18n.t("speech.heard_nothing"));
		} else {
			close();
			target.requestFocusInWindow();
		}
	}

	/** Closes the microphone: what was already said is still understood, then the bar goes away */
	private void finish() {
		if (recording == null) {
			close();
			return;
		}
		Recording ended = recording;
		recording = null;
		finishing = true;
		tellButtons();
		JProgressBar bar = new JProgressBar();
		bar.setIndeterminate(true);
		message.setText(I18n.t("speech.writing"));
		JButton cancel = textButton(I18n.t("common.cancel"));
		cancel.addActionListener(e -> {
			close();
			background(SpeechEngines.get()::close); // the only way to stop a transcription that is going on
		});
		fill("[][grow,fill][]", message, bar, cancel);
		background(ended::finish);
	}

	/** At the caret (the first time in place of the selection), as one change that one undo takes away. False when the text is no longer there: the words go to the clipboard. */
	private boolean insert(JTextComponent text, String dictated, String language, boolean replaceSelection) {
		if (!text.isDisplayable() || !text.isEditable()) {
			String all = understood.toString();
			close();
			ToolStyle.copyToClipboard(all);
			tell(I18n.t("speech.in_clipboard"));
			return false;
		}
		if (!replaceSelection) {
			text.setCaretPosition(text.getCaretPosition()); // what was selected meanwhile is not to be lost
		}
		String all = text.getText();
		int start = text.getSelectionStart();
		int end = text.getSelectionEnd();
		String joined = SpeechText.joined(all.substring(Math.max(0, start - 1), start), dictated, all.substring(end, Math.min(all.length(), end + 1)), language);
		RTextArea editor = text instanceof RTextArea ? (RTextArea) text : null;
		if (editor != null) {
			editor.beginAtomicEdit();
		}
		try {
			text.replaceSelection(joined);
		} finally {
			if (editor != null) {
				editor.endAtomicEdit();
			}
		}
		return true;
	}

	private static void background(Runnable work) {
		Thread thread = new Thread(work, "speech-bar");
		thread.setDaemon(true);
		thread.start();
	}

	// ------------------------------------------------------------------ parts of the bar

	private void fill(String columns, JComponent... parts) {
		removeAll();
		setLayout(new MigLayout("insets 3 8 3 6, gapx 4, gapy 2, fillx, novisualpadding, hidemode 3", compact ? "[grow,fill]" : columns, "[center]"));
		// a sentence too long for the window is cut, the buttons never are
		if (compact && parts.length > 2) {
			add(message, "wmin 0, wrap");
			JPanel row = new JPanel(new MigLayout("insets 0, gapx 4, novisualpadding, hidemode 3", "", "[center]"));
			row.setOpaque(false);
			for (JComponent part : parts) {
				if (part != message && !(part instanceof ToolbarComponents.MenuButton)) {
					row.add(part, part instanceof JProgressBar ? "pushx, growx, wmin 40" : "");
				}
			}
			add(row);
		} else {
			for (JComponent part : parts) {
				add(part, part == message ? compact ? "split 2, growx, pushx, wmin 0" : "wmin 0" : part instanceof JProgressBar ? "wmin 40" : compact ? "growx 0" : "");
			}
		}
		setVisible(true);
		revalidate();
		repaint();
	}

	private static ToolbarComponents.Button button(EditorIcons.Kind kind, String tip, Runnable action) {
		ToolbarComponents.Button button = new ToolbarComponents.Button(kind, I18n.t(tip));
		button.getAccessibleContext().setAccessibleName(I18n.t(tip));
		button.addActionListener(e -> action.run());
		return button;
	}

	private static JButton textButton(String text) {
		JButton button = ToolStyle.button(text, null, null);
		button.putClientProperty("JButton.buttonType", "roundRect");
		button.setForeground(ToolbarStyle.ICON); // the bar is dark in the light themes too
		button.setBackground(ToolbarStyle.LINE);
		return button;
	}

	private JComponent closeButton() {
		return button(EditorIcons.Kind.CLOSE, "common.close", this::close);
	}

	private JComponent settingsButton() {
		JComponent button = button(EditorIcons.Kind.SETTINGS, "speech.settings", () -> openSettings.run());
		button.setVisible(openSettings != null);
		return button;
	}

	private ToolbarComponents.MenuButton speedMenu;
	private ToolbarComponents.MenuButton voiceMenu;

	private void repaintMenus() {
		if (speedMenu != null) {
			speedMenu.setText(speedText(speedNow));
			speedMenu.revalidate();
		}
		if (voiceMenu != null) {
			voiceMenu.setText(voiceText(Task.READ));
			voiceMenu.revalidate();
		}
		repaint();
	}

	private static String speedText(int percent) {
		return percent % 100 == 0 ? percent / 100 + "x" : (percent % 10 == 0 ? percent / 10 / 10.0 : percent / 100.0) + "x";
	}

	private JComponent speedMenu() {
		speedMenu = new ToolbarComponents.MenuButton(EditorIcons.Kind.SPEED, speedText(speedNow), I18n.t("speech.speed"), () -> {
			JPopupMenu menu = new JPopupMenu();
			ButtonGroup group = new ButtonGroup();
			for (int speed : SPEEDS) {
				JRadioButtonMenuItem item = new JRadioButtonMenuItem(speedText(speed), speed == speedNow);
				item.addActionListener(e -> {
					speedNow = speed;
					optionsChanged(Task.READ);
				});
				group.add(item);
				menu.add(item);
			}
			return menu;
		});
		return speedMenu;
	}

	private JComponent volumeMenu() {
		return new ToolbarComponents.MenuButton(EditorIcons.Kind.SPEAK, "", I18n.t("speech.volume"), () -> {
			JPopupMenu menu = new JPopupMenu();
			JSlider slider = new JSlider(0, SpeechOption.MAX_LEVEL, SpeechOption.limit(options().volume, 0, SpeechOption.MAX_LEVEL));
			slider.setPreferredSize(new Dimension(UIScale.scale(180), slider.getPreferredSize().height));
			JLabel value = new JLabel(slider.getValue() + "%");
			value.setPreferredSize(new Dimension(new JLabel("200%").getPreferredSize().width, value.getPreferredSize().height));
			slider.addChangeListener(e -> {
				options().volume = slider.getValue(); // heard at once
				value.setText(slider.getValue() + "%");
				if (!slider.getValueIsAdjusting()) {
					SpeechChoice.save(config);
				}
			});
			JPanel panel = new JPanel(new MigLayout("insets 6 8 6 8"));
			panel.setOpaque(false);
			panel.add(slider);
			panel.add(value);
			menu.add(panel);
			return menu;
		});
	}

	private String voiceText(Task task) {
		SpeechEngine engine = SpeechEngines.get();
		String language = SpeechChoice.language(options(), engine);
		return task == Task.READ ? SpeechChoice.voice(options(), engine, language).name + " (" + language + ")" : SpeechChoice.languageName(language);
	}

	/** Reading: languages and their voices. Dictation: only the languages. */
	private JComponent voiceMenu(Task task) {
		ToolbarComponents.MenuButton button = new ToolbarComponents.MenuButton(EditorIcons.Kind.LANGUAGE, voiceText(task),
				I18n.t(task == Task.READ ? "speech.language_and_voice" : "speech.language"), () -> {
					SpeechEngine engine = SpeechEngines.get();
					String current = SpeechChoice.language(options(), engine);
					JPopupMenu menu = new JPopupMenu();
					ButtonGroup group = new ButtonGroup();
					for (String language : engine.languages()) {
						if (task == Task.DICTATE) {
							menu.add(choice(group, SpeechChoice.languageName(language), language.equals(current), () -> options().language = language, task));
							continue;
						}
						JMenu voices = new JMenu(SpeechChoice.languageName(language));
						String chosen = SpeechChoice.voice(options(), engine, language).id;
						for (Choice voice : engine.voices(language)) {
							List<Download> missing = engine.problem(task, language) != null ? Collections.<Download>emptyList() : engine.missing(task, voice.id);
							String text = SpeechChoice.describe(voice) + (missing.isEmpty() ? "" : "   (" + I18n.t("speech.download") + ": " + SpeechDownload.size(missing) + ")");
							voices.add(choice(group, text, language.equals(current) && voice.id.equals(chosen), () -> {
								options().language = language;
								options().setVoice(language, voice.id);
							}, task));
						}
						menu.add(voices);
					}
					return menu;
				});
		if (task == Task.READ) {
			voiceMenu = button;
		}
		return button;
	}

	private JMenuItem choice(ButtonGroup group, String text, boolean selected, Runnable set, Task task) {
		JRadioButtonMenuItem item = new JRadioButtonMenuItem(text, selected);
		item.addActionListener(e -> {
			set.run();
			optionsChanged(task);
		});
		group.add(item);
		return item;
	}

	/** A dot that says it is recording, and how loud the voice is */
	static final class LevelMeter extends JComponent {
		private static final long serialVersionUID = 1L;
		private static final int BARS = 14;
		private final float[] levels = new float[BARS];
		private int next;

		LevelMeter() {
			setPreferredSize(new Dimension(UIScale.scale(96), UIScale.scale(24)));
			setMinimumSize(getPreferredSize());
		}

		void show(float level) {
			levels[next] = level;
			next = (next + 1) % BARS;
			repaint();
		}

		@Override
		protected void paintComponent(Graphics g0) {
			Graphics2D g = (Graphics2D) g0.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setColor(isEnabled() ? RECORDING : ToolbarStyle.MUTED);
			int dot = UIScale.scale(10);
			g.fillOval(0, (getHeight() - dot) / 2, dot, dot);
			int left = dot + UIScale.scale(8);
			int step = (getWidth() - left) / BARS;
			for (int i = 0; i < BARS; i++) {
				// decibels: the ear and the eye agree better than with the plain value
				double loud = Math.max(0, Math.min(1, 1 + 20 * Math.log10(Math.max(1e-4, levels[(next + i) % BARS])) / 50));
				int height = Math.max(UIScale.scale(3), (int) (loud * getHeight()));
				g.setColor(levels[(next + i) % BARS] > 0.5f ? RECORDING : isEnabled() ? ToolbarStyle.ICON : ToolbarStyle.MUTED);
				g.fillRoundRect(left + i * step, (getHeight() - height) / 2, Math.max(2, step - UIScale.scale(2)), height, 3, 3);
			}
			g.dispose();
		}
	}
}
