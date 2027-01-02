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

import java.awt.Graphics;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SpinnerNumberModel;
import javax.swing.table.AbstractTableModel;
import javax.swing.text.DefaultCaret;

import org.apache.log4j.Logger;

import gui.commons.dialogutils.NativeFileChooser;
import gui.commons.dialogutils.SaveTarget;
import gui.commons.frameutils.frame.arch.ToolIcons;
import gui.commons.frameutils.frame.arch.ToolStyle;
import gui.commons.help.GuideAnchors;
import initializer.configs.impl.om.SpeechOption;
import multimedia.conversion.media.MediaEngine;
import multimedia.conversion.media.MediaEngine.CancelledException;
import multimedia.conversion.media.MediaEngines;
import multimedia.conversion.media.ui.FileDrop;
import multimedia.conversion.speech.SpeechEngine.Choice;
import multimedia.conversion.speech.SpeechEngine.Task;
import net.miginfocom.swing.MigLayout;
import screept.gui.speech.SpeechSettings.Item;
import various.common.light.i18n.I18n;

/** Writes down what is said in recordings and videos, one after the other, as a text or as subtitles */
class AudioToTextPanel extends StudioPanel {

	private static final long serialVersionUID = 1L;
	private static final Logger logger = Logger.getLogger(AudioToTextPanel.class);
	private static final String PARTIAL = ".partial";

	/** What the user has to do: it only sets the other choices */
	enum Purpose {
		NOTE, LONG, SUBTITLES
	}

	private enum State {
		WAITING, WORKING, DONE, FAILED, CANCELLED
	}

	private static final class Row {
		final File file;
		State state = State.WAITING;
		String status = I18n.t("speech_studio.waiting");
		Transcript transcript;
		final Map<String, File> targets = new LinkedHashMap<String, File>();

		Row(File file) {
			this.file = file;
		}
	}

	private final transient List<Row> rows = new ArrayList<Row>();
	private final Model model = new Model();
	private final JTable table = new JTable(model) {
		private static final long serialVersionUID = 1L;

		@Override
		protected void paintComponent(Graphics g) {
			super.paintComponent(g);
			if (getRowCount() == 0) {
				SpeechStudioFrame.paintHint(this, g, I18n.t("speech_studio.files_hint"));
			}
		}
	};
	final JTextArea text = new JTextArea();
	final JScrollPane textScroll = new JScrollPane(text);
	final JComboBox<Item> purpose = new JComboBox<Item>();
	private final JLabel purposeHelp = ToolStyle.mutedLabel(" ");
	private final JComboBox<Item> precision = new JComboBox<Item>();
	private final JCheckBox paragraphs = new JCheckBox(I18n.t("speech_studio.paragraphs"));
	private final JCheckBox noises = new JCheckBox(I18n.t("speech.noises"));
	private final JCheckBox newLines = new JCheckBox(I18n.t("speech_studio.new_line_words"));
	final JCheckBox saveText = new JCheckBox(I18n.t("speech_studio.save_txt"));
	final JCheckBox saveSubtitles = new JCheckBox(I18n.t("speech_studio.save_srt"));
	private final JSpinner lineLength = new JSpinner(new SpinnerNumberModel(42, 20, 80, 1));
	private final JSpinner lines = new JSpinner(new SpinnerNumberModel(2, 1, 3, 1));
	private final JButton add = ToolStyle.button(I18n.t("media.add"), ToolIcons.Kind.ADD, null);
	private final JButton remove = ToolStyle.button(I18n.t("media.remove"), ToolIcons.Kind.TRASH, null);
	private final JButton toEditor = ToolStyle.button(I18n.t("speech_studio.to_editor"), ToolIcons.Kind.PENCIL, null);
	private final JButton copy = ToolStyle.button(I18n.t("common.copy"), ToolIcons.Kind.COPY, null);
	private final JButton saveAs = ToolStyle.button(I18n.t("speech_studio.save_as"), ToolIcons.Kind.SAVE, I18n.t("speech_studio.save_as_tip"));
	final JButton start;
	private File folder;

	AudioToTextPanel(SpeechStudioFrame.Host host, SpeechOption defaults, Consumer<String> title) {
		this(host, defaults, title, new JButton());
	}

	private AudioToTextPanel(SpeechStudioFrame.Host host, SpeechOption defaults, Consumer<String> title, JButton start) {
		super(host, defaults, Task.DICTATE, title, start);
		this.start = start;
		SpeechSettings.fill(purpose, Purpose.NOTE.name(), new Item(Purpose.NOTE.name(), I18n.t("speech_studio.purpose_note")),
				new Item(Purpose.LONG.name(), I18n.t("speech_studio.purpose_long")), new Item(Purpose.SUBTITLES.name(), I18n.t("speech_studio.purpose_subtitles")));
		noises.setSelected(options.noises);
		newLines.setToolTipText(I18n.t("speech_studio.new_line_words_tip"));
		paragraphs.setToolTipText(I18n.t("speech_studio.paragraphs_tip"));
		noises.setToolTipText(I18n.t("speech.noises_tip"));

		row(I18n.t("speech_studio.purpose"), purpose);
		settings.add(purposeHelp);
		row(I18n.t("speech_studio.language"), language);
		row(I18n.t("speech.model"), precision);
		settings.add(download);
		settings.add(paragraphs, "gaptop 6");
		settings.add(noises);
		settings.add(newLines);
		settings.add(ToolStyle.caption(I18n.t("speech_studio.save_beside")), "gaptop 6");
		settings.add(saveText);
		settings.add(saveSubtitles);
		JPanel shape = new JPanel(new MigLayout("insets 0", "[][]12[][]"));
		shape.add(new JLabel(I18n.t("speech_studio.line_length")));
		shape.add(lineLength);
		shape.add(new JLabel(I18n.t("speech_studio.lines")));
		shape.add(lines);
		settings.add(ToolStyle.caption(I18n.t("speech_studio.subtitle_shape")), "gaptop 6");
		settings.add(shape);

		JPanel fileButtons = new JPanel(new MigLayout("insets 0", "[][]"));
		fileButtons.add(add);
		fileButtons.add(remove);
		table.setFillsViewportHeight(true);
		table.getColumnModel().getColumn(0).setPreferredWidth(300);
		table.getColumnModel().getColumn(1).setPreferredWidth(260);
		JPanel files = new JPanel(new MigLayout("insets 0 6 4 0, fill, gapy 6", "[grow,fill]", "[][grow,fill]"));
		files.add(fileButtons, "wrap");
		JScrollPane tableScroll = new JScrollPane(table);
		files.add(tableScroll, "wmin 200, hmin 80, w 500, h 130");

		text.setEditable(false);
		((DefaultCaret) text.getCaret()).setUpdatePolicy(DefaultCaret.NEVER_UPDATE); // who reads or selects is not moved by the new words
		text.setLineWrap(true);
		text.setWrapStyleWord(true);
		text.setFont(ToolStyle.font(2f, java.awt.Font.PLAIN));
		text.setMargin(new java.awt.Insets(8, 8, 8, 8));
		JPanel textButtons = new JPanel(new MigLayout("insets 0", "[][][]"));
		textButtons.add(toEditor);
		textButtons.add(copy);
		textButtons.add(saveAs);
		JPanel written = new JPanel(new MigLayout("insets 4 6 0 0, fill, gapy 6", "[grow,fill]", "[grow,fill][]"));
		written.add(textScroll, "wmin 200, hmin 100, w 500, h 220, wrap");
		written.add(textButtons);
		JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, files, written);
		split.setBorder(null);
		split.setContinuousLayout(true);
		split.setResizeWeight(0.3);
		build(I18n.t("speech_studio.to_text_description"), GuideAnchors.SPEECH_TO_TEXT, split);

		FileDrop drop = new FileDrop(this::addFiles);
		setTransferHandler(drop);
		table.setTransferHandler(drop);
		tableScroll.setTransferHandler(drop);
		table.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "studio.remove");
		table.getActionMap().put("studio.remove", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(java.awt.event.ActionEvent e) {
				removeSelected();
			}
		});
		table.getSelectionModel().addListSelectionListener(e -> {
			if (!e.getValueIsAdjusting()) {
				showSelected();
			}
		});
		purpose.addActionListener(e -> applyPurpose());
		precision.addActionListener(e -> {
			if (!updating) {
				options.model = SpeechSettings.id(precision);
				refresh();
			}
		});
		saveSubtitles.addActionListener(e -> buttons());
		add.addActionListener(e -> chooseFiles());
		remove.addActionListener(e -> removeSelected());
		toEditor.addActionListener(e -> host.openInEditor(text.getText()));
		copy.addActionListener(e -> ToolStyle.copyToClipboard(text.getText()));
		saveAs.addActionListener(e -> saveAs());
		start.addActionListener(e -> {
			if (isWorking()) {
				stop();
			} else {
				transcribe();
			}
		});
		strip.idle(hint());
		applyPurpose();
	}

	private void applyPurpose() {
		Purpose chosen = Purpose.valueOf(SpeechSettings.id(purpose));
		purposeHelp.setText("<html><body style='width: 250'>" + I18n.t(chosen == Purpose.NOTE ? "speech_studio.purpose_note_tip" : chosen == Purpose.LONG ? "speech_studio.purpose_long_tip" : "speech_studio.purpose_subtitles_tip") + "</body></html>");
		options.model = model(chosen == Purpose.LONG ? "base" : "small");
		paragraphs.setSelected(chosen == Purpose.LONG);
		newLines.setSelected(false);
		saveText.setSelected(chosen == Purpose.LONG);
		saveSubtitles.setSelected(chosen == Purpose.SUBTITLES);
		refresh();
	}

	/** The one advised for the purpose, or one already downloaded: nobody is sent to download what he can do without */
	private String model(String advised) {
		if (!engine.missing(Task.DICTATE, advised).isEmpty()) {
			for (Choice choice : engine.models()) {
				if (engine.missing(Task.DICTATE, choice.id).isEmpty()) {
					return choice.id;
				}
			}
		}
		return advised;
	}

	@Override
	protected String choice() {
		return SpeechChoice.model(options, engine).id;
	}

	@Override
	protected String hint() {
		return I18n.t(rows.isEmpty() ? "speech_studio.to_text_empty" : "speech_studio.to_text_ready");
	}

	@Override
	protected void refresh() {
		updating = true;
		SpeechSettings.fill(precision, choice(), SpeechSettings.items(engine.models()));
		updating = false;
		if (refreshDownload() && !isWorking()) {
			strip.idle(hint());
		}
		buttons();
	}

	private void buttons() {
		boolean working = isWorking();
		boolean ready = engine.problem(task, options.language) == null && engine.missing(task, choice()).isEmpty();
		start.setText(I18n.t(working ? "common.cancel" : "speech_studio.transcribe"));
		ToolStyle.accent(start, working ? ToolStyle.RED : ToolStyle.GREEN);
		start.setEnabled(working || ready && !rows.isEmpty());
		remove.setEnabled(!working && table.getSelectedRow() >= 0);
		boolean something = text.getDocument().getLength() > 0;
		enable(something, toEditor, copy, saveAs);
	}

	@Override
	protected void enableSettings(boolean enabled) {
		enable(enabled, purpose, language, precision, download, paragraphs, noises, newLines, saveText, saveSubtitles, lineLength, lines, add);
		buttons();
	}

	// ------------------------------------------------------------------ the files

	private void chooseFiles() {
		NativeFileChooser chooser = new NativeFileChooser();
		chooser.setMultiSelectionEnabled(true);
		if (folder != null) {
			chooser.setCurrentDirectory(folder);
		}
		if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
			addFiles(Arrays.asList(chooser.getSelectedFiles()));
		}
	}

	void addFiles(List<File> files) {
		if (isWorking()) {
			return;
		}
		Set<MediaEngine> refused = new HashSet<MediaEngine>();
		List<String> unknown = new ArrayList<String>();
		for (File file : files) {
			boolean skip = !file.isFile();
			for (Row row : rows) {
				skip |= row.file.equals(file);
			}
			if (skip) {
				continue;
			}
			folder = file.getAbsoluteFile().getParentFile();
			boolean good = SoundSource.canOpen(file);
			if (good) {
				MediaEngine media = MediaEngines.forFile(file);
				// ffmpeg is offered once, not for each file
				if (!refused.contains(media) && !MediaEngines.ensureReady(this, file)) {
					refused.add(media);
				}
				good = !refused.contains(media);
			}
			if (good) {
				rows.add(new Row(file));
			} else {
				unknown.add(file.getName());
			}
		}
		model.fireTableDataChanged();
		if (table.getSelectedRow() < 0 && !rows.isEmpty()) {
			table.setRowSelectionInterval(rows.size() - 1, rows.size() - 1);
		}
		refresh();
		if (!unknown.isEmpty()) {
			strip.problem(I18n.fmt(isFfmpegThere() ? "speech_studio.unsupported" : "speech_studio.needs_ffmpeg", String.join(", ", unknown)));
			if (!isFfmpegThere() && askPlugin()) {
				host.openPlugins();
			}
		}
	}

	boolean askPlugin() {
		return JOptionPane.showConfirmDialog(this, I18n.t("speech_studio.ask_ffmpeg"), I18n.t("speech_studio.title"), JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
	}

	private void removeSelected() {
		if (isWorking()) {
			return;
		}
		int[] selected = table.getSelectedRows();
		for (int i = selected.length - 1; i >= 0; i--) {
			rows.remove(selected[i]);
		}
		model.fireTableDataChanged();
		if (!rows.isEmpty()) {
			table.setRowSelectionInterval(0, 0);
		}
		showSelected();
		refresh();
	}

	private Row selected() {
		int index = table.getSelectedRow();
		return index < 0 || index >= rows.size() ? null : rows.get(index);
	}

	private void showSelected() {
		Row row = selected();
		text.setText(row == null || row.transcript == null ? "" : row.transcript.text());
		buttons();
	}

	private void status(Row row, State state, String status) {
		row.state = state;
		row.status = status;
		int index = rows.indexOf(row);
		if (index >= 0) {
			model.fireTableRowsUpdated(index, index);
		}
	}

	// ------------------------------------------------------------------ the work

	/** Yes = replace them, no = write beside them with another name, null = do nothing. Asked once, before starting: later nobody may be there. */
	Boolean askReplace(List<File> existing) {
		StringBuilder names = new StringBuilder();
		for (File file : existing.subList(0, Math.min(8, existing.size()))) {
			names.append("\n    ").append(file.getName());
		}
		names.append(existing.size() > 8 ? "\n    ..." : "");
		Object[] answers = { I18n.t("speech_studio.replace"), I18n.t("speech_studio.keep_both"), I18n.t("common.cancel") };
		int answer = JOptionPane.showOptionDialog(this, I18n.t("speech_studio.exists_already") + names, I18n.t("speech_studio.title"), JOptionPane.DEFAULT_OPTION,
				JOptionPane.QUESTION_MESSAGE, null, answers, answers[1]);
		return answer == 0 ? Boolean.TRUE : answer == 1 ? Boolean.FALSE : null;
	}

	private static File beside(File file, String extension) {
		return new File(file.getAbsoluteFile().getParentFile(), file.getName().replaceFirst("(?<=.)\\.[^.]*$", "") + extension);
	}

	/** Those not done yet; all of them again when there is nothing else to do: the settings may have changed */
	private List<Row> toDo() {
		List<Row> result = new ArrayList<Row>();
		for (Row row : rows) {
			if (row.state != State.DONE) {
				result.add(row);
			}
		}
		return result.isEmpty() ? new ArrayList<Row>(rows) : result;
	}

	void transcribe() {
		List<Row> queue = toDo();
		List<String> extensions = new ArrayList<String>();
		if (saveText.isSelected()) {
			extensions.add(".txt");
		}
		if (saveSubtitles.isSelected()) {
			extensions.add(".srt");
		}
		List<File> existing = new ArrayList<File>();
		for (Row row : queue) {
			for (String extension : extensions) {
				File target = beside(row.file, extension);
				if (target.exists()) {
					existing.add(target);
				}
			}
		}
		Boolean replace = existing.isEmpty() ? Boolean.FALSE : askReplace(existing);
		if (replace == null) {
			return;
		}
		Set<File> taken = new HashSet<File>();
		for (Row row : queue) {
			row.targets.clear();
			row.transcript = null;
			for (String extension : extensions) {
				File target = beside(row.file, extension);
				for (int i = 1; taken.contains(target) || target.exists() && !replace; i++) {
					target = beside(row.file, " (" + i + ")" + extension);
				}
				taken.add(target);
				row.targets.put(extension, target);
			}
			status(row, State.WAITING, I18n.t("speech_studio.waiting"));
		}
		showSelected();

		FileTranscriber.Options how = new FileTranscriber.Options();
		how.language = options.language;
		how.model = choice();
		how.noises = noises.isSelected();
		how.paragraphs = paragraphs.isSelected();
		how.newLine = newLines.isSelected() ? SpeechChoice.newLine(options, options.language) : "";
		how.subtitles = saveSubtitles.isSelected();
		int width = (Integer) lineLength.getValue();
		int height = (Integer) lines.getValue();
		begin(I18n.t("speech_studio.starting"));
		background(() -> {
			int done = 0;
			File last = null;
			for (int i = 0; i < queue.size() && !cancelled; i++) {
				File written = one(queue.get(i), i, queue.size(), how, width, height);
				if (queue.get(i).state == State.DONE) {
					done++;
					last = written == null ? last : written;
				}
			}
			int good = done;
			File toShow = last;
			later(() -> finished(queue, good, toShow));
		});
	}

	private void finished(List<Row> queue, int good, File written) {
		boolean stopped = cancelled;
		end();
		refresh();
		for (Row row : queue) {
			if (row.state == State.WAITING && stopped) {
				status(row, State.CANCELLED, I18n.t("speech_studio.waiting"));
			}
		}
		buttons();
		if (stopped) {
			strip.idle(I18n.t("speech_studio.transcription_cancelled"));
		} else if (good < queue.size()) {
			strip.problem(queue.size() == 1 ? queue.get(0).status : I18n.fmt("speech_studio.some_failed", queue.size() - good, queue.size()));
		} else if (queue.size() == 1 && queue.get(0).transcript != null && queue.get(0).transcript.isEmpty()) {
			strip.idle(queue.get(0).status);
		} else {
			strip.done(written == null ? I18n.t("speech_studio.transcribed") : I18n.fmt("speech_studio.transcribed_in", written.getName()), written);
		}
	}

	/** Not on the event thread. One that fails does not stop those after it. Returns a file it wrote, or null. */
	private File one(Row row, int index, int count, FileTranscriber.Options how, int width, int height) {
		Transcript transcript = new Transcript(how.language, how.paragraphs);
		String which = count == 1 ? "" : (index + 1) + "/" + count + "  ";
		WorkClock[] clock = new WorkClock[1];
		row.state = State.WORKING;
		later(() -> {
			row.transcript = transcript;
			int at = rows.indexOf(row);
			if (at >= 0) {
				table.setRowSelectionInterval(at, at);
				table.scrollRectToVisible(table.getCellRect(at, 0, true));
			}
			showSelected();
		});
		State outcome;
		String status;
		File written = null;
		try {
			new FileTranscriber(engine, how, new FileTranscriber.Listener() {
				private long lastTold;

				@Override
				public void extracting(double fraction) {
					long now = System.currentTimeMillis();
					if (now - lastTold > 100) { // ffmpeg and Java tell it far more often than anybody can see
						lastTold = now;
						tell(row, which + I18n.fmt("speech_studio.extracting", row.file.getName()), I18n.t("speech_studio.extracting_short"), fraction, null);
					}
				}

				@Override
				public void loadingModel() {
					tell(row, which + I18n.t("speech_studio.loading_model"), I18n.t("speech_studio.loading_model"), -1, null);
				}

				@Override
				public void position(long done, long until, long total) {
					long now = System.currentTimeMillis();
					if (clock[0] == null) {
						clock[0] = new WorkClock(now);
					}
					String where = total < 0 ? I18n.fmt("speech_studio.position_unknown", WorkClock.text(done)) : I18n.fmt("speech_studio.position", WorkClock.text(done), WorkClock.text(total));
					later(() -> {
						clock[0].update(done, until, total, now);
						if (isWorking() && !cancelled) {
							strip.phase(which + where, clock[0]);
							status(row, State.WORKING, where);
						}
					});
				}

				@Override
				public void added(String more) {
					write(row, transcript, width, height, true);
					later(() -> append(row));
				}
			}, () -> cancelled).run(row.file, transcript);
			outcome = State.DONE;
			if (transcript.isEmpty()) {
				status = I18n.t("speech_studio.no_words");
			} else {
				IOException failure = write(row, transcript, width, height, false);
				if (failure != null) {
					throw new IOException(I18n.fmt("speech_studio.not_saved", reason(failure)), failure);
				}
				List<String> names = new ArrayList<String>();
				for (File target : row.targets.values()) {
					names.add(target.getName());
					written = target;
				}
				status = names.isEmpty() ? I18n.t("speech_studio.row_done") : I18n.fmt("media.done", String.join(", ", names));
			}
		} catch (CancelledException e) {
			outcome = State.CANCELLED;
			status = I18n.t(transcript.isEmpty() ? "speech_studio.cancelled" : "speech_studio.cancelled_partial");
		} catch (Exception e) {
			logger.warn("Speech studio: " + MediaEngines.extensionOf(row.file), e);
			outcome = State.FAILED;
			status = I18n.fmt("media.failed", reason(e));
		}
		row.state = outcome;
		State finalOutcome = outcome;
		String finalStatus = status;
		later(() -> status(row, finalOutcome, finalStatus));
		return written;
	}

	private void tell(Row row, String text, String status, double fraction, WorkClock clock) {
		later(() -> {
			if (isWorking() && !cancelled) {
				strip.phase(text, fraction);
				status(row, State.WORKING, status);
			}
		});
	}

	/** The view follows the new words only when the user was already looking at the last ones */
	private void append(Row row) {
		if (row != selected()) {
			return;
		}
		JScrollBar bar = textScroll.getVerticalScrollBar();
		boolean atTheEnd = bar.getValue() + bar.getVisibleAmount() >= bar.getMaximum() - 40;
		String all = row.transcript.text();
		int shown = text.getDocument().getLength();
		if (all.length() > shown) {
			text.append(all.substring(shown));
		}
		if (atTheEnd) {
			text.setCaretPosition(text.getDocument().getLength());
		}
		buttons();
	}

	/**
	 * While the work goes on the text is in a file with another name: not even a power cut takes it away, and a file with the right
	 * name is always complete.
	 */
	private static IOException write(Row row, Transcript transcript, int width, int height, boolean partial) {
		IOException failure = null;
		for (Map.Entry<String, File> entry : row.targets.entrySet()) {
			File target = entry.getValue();
			File draft = new File(target.getPath().replaceFirst("(\\.[^.]*)$", PARTIAL + "$1"));
			try {
				Files.write(draft.toPath(), content(transcript, entry.getKey(), width, height).getBytes(StandardCharsets.UTF_8));
				if (!partial) {
					Files.move(draft.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
				}
			} catch (IOException e) {
				failure = e;
			}
		}
		return failure;
	}

	private static String content(Transcript transcript, String extension, int width, int height) {
		return extension.equals(".srt") ? transcript.subtitles(width, height) : transcript.text().replace("\n", System.lineSeparator()) + System.lineSeparator();
	}

	private void saveAs() {
		Row row = selected();
		if (row == null || row.transcript == null) {
			return;
		}
		NativeFileChooser chooser = new NativeFileChooser();
		chooser.setCurrentDirectory(row.file.getAbsoluteFile().getParentFile());
		chooser.setSelectedFile(beside(row.file, saveSubtitles.isSelected() ? ".srt" : ".txt"));
		if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		File target = SaveTarget.confirm(this, chooser.getSelectedFile());
		if (target == null) {
			return; // cancelled by user
		}
		String extension = MediaEngines.extensionOf(target).equals("srt") ? ".srt" : ".txt";
		try {
			Files.write(target.toPath(), content(row.transcript, extension, (Integer) lineLength.getValue(), (Integer) lines.getValue()).getBytes(StandardCharsets.UTF_8));
			if (!isWorking()) {
				strip.done(I18n.fmt("media.done", target.getName()), target);
			}
		} catch (IOException e) {
			failed("speech_studio.not_saved", e);
		}
	}

	String statusOf(int row) {
		return rows.get(row).status;
	}

	private final class Model extends AbstractTableModel {
		private static final long serialVersionUID = 1L;

		@Override
		public int getRowCount() {
			return rows.size();
		}

		@Override
		public int getColumnCount() {
			return 2;
		}

		@Override
		public String getColumnName(int column) {
			return I18n.t(column == 0 ? "media.file" : "media.status");
		}

		@Override
		public Object getValueAt(int row, int column) {
			return column == 0 ? rows.get(row).file.getName() : rows.get(row).status;
		}
	}
}
