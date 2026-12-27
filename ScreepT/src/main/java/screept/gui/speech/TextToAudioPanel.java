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
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import gui.commons.dialogutils.JOptionHelperExtended;
import gui.commons.dialogutils.NativeFileChooser;
import gui.commons.frameutils.frame.arch.ToolIcons;
import gui.commons.frameutils.frame.arch.ToolStyle;
import gui.commons.help.GuideAnchors;
import initializer.configs.impl.om.SpeechOption;
import multimedia.conversion.media.InstallableEngine;
import multimedia.conversion.media.MediaEngine;
import multimedia.conversion.media.MediaEngine.CancelledException;
import multimedia.conversion.media.MediaEngines;
import multimedia.conversion.speech.SpeechEngine.Task;
import net.miginfocom.swing.MigLayout;
import screept.gui.speech.SpeechSettings.Item;
import various.common.light.i18n.I18n;

/** Reads a text in a sound file, with a voice and settings chosen only for it */
class TextToAudioPanel extends StudioPanel {

	private static final long serialVersionUID = 1L;
	private static final int MAX_FILE = 20 << 20;
	/** Of a voice at its natural speed, for the estimate */
	private static final int LETTERS_A_SECOND = 15;

	final JTextArea text = new JTextArea() {
		private static final long serialVersionUID = 1L;

		@Override
		protected void paintComponent(Graphics g) {
			super.paintComponent(g);
			if (getDocument().getLength() == 0) {
				SpeechStudioFrame.paintHint(this, g, I18n.t("speech_studio.text_hint"));
			}
		}
	};
	private final JComboBox<Item> voice = new JComboBox<Item>();
	final JComboBox<Item> format = new JComboBox<Item>();
	private final JComponent moreFormats;
	private final JSpinner pause;
	private final JPanel speed;
	private final JPanel expression;
	private final JButton fromEditor = ToolStyle.button(I18n.t("speech_studio.from_editor"), ToolIcons.Kind.PASTE, I18n.t("speech_studio.from_editor_tip"));
	private final JButton open = ToolStyle.button(I18n.t("app.open_file"), ToolIcons.Kind.FOLDER, null);
	private final JButton clear = ToolStyle.button(I18n.t("ui.clear"), ToolIcons.Kind.CLEAR, null);
	private final JLabel count = ToolStyle.mutedLabel(" ");
	final JButton listen;
	final JButton export;
	private final JOptionHelperExtended dialogs = new JOptionHelperExtended(this);
	private transient Reader reader;
	private File folder;
	private String name = "audio";

	TextToAudioPanel(SpeechStudioFrame.Host host, SpeechOption defaults, Consumer<String> title) {
		this(host, defaults, title, new JButton(I18n.t("speech_studio.listen")), new JButton());
	}

	private TextToAudioPanel(SpeechStudioFrame.Host host, SpeechOption defaults, Consumer<String> title, JButton listen, JButton export) {
		super(host, defaults, Task.READ, title, listen, export);
		this.listen = listen;
		this.export = export;
		moreFormats = ToolStyle.link(I18n.t("speech_studio.more_formats"), () -> host.openPlugins());
		listen.setToolTipText(I18n.t("speech_studio.listen_tip"));
		pause = new JSpinner(new SpinnerNumberModel(SpeechOption.limit(options.pause, 0, SpeechOption.MAX_PAUSE), 0, SpeechOption.MAX_PAUSE, 50));
		pause.addChangeListener(e -> options.pause = (Integer) pause.getValue());
		speed = slider(SpeechOption.MIN_SPEED, SpeechOption.MAX_SPEED, options.speed, value -> {
			options.speed = value;
			count();
		});
		expression = slider(0, SpeechOption.MAX_LEVEL, options.expression, value -> options.expression = value);

		row(I18n.t("speech_studio.language"), language);
		row(I18n.t("speech.voice"), voice);
		settings.add(download);
		row(I18n.t("speech_studio.speed"), speed);
		row(I18n.t("speech.expression"), expression);
		row(I18n.t("speech.pause_between"), pause);
		row(I18n.t("speech_studio.format"), format);
		settings.add(moreFormats);
		formats();

		JPanel buttons = new JPanel(new MigLayout("insets 0", "[][][]"));
		buttons.add(fromEditor);
		buttons.add(open);
		buttons.add(clear);
		text.setLineWrap(true);
		text.setWrapStyleWord(true);
		text.setFont(ToolStyle.font(2f, java.awt.Font.PLAIN));
		text.setMargin(new java.awt.Insets(8, 8, 8, 8));
		JPanel work = new JPanel(new MigLayout("insets 0 6 0 0, fill, gapy 6", "[grow,fill]", "[][grow,fill][]"));
		work.add(buttons, "wrap");
		work.add(new JScrollPane(text), "wmin 200, hmin 160, w 520, h 380, wrap");
		work.add(count, "wmin 0");
		build(I18n.t("speech_studio.to_audio_description"), GuideAnchors.SPEECH_TO_AUDIO, work);

		voice.addActionListener(e -> {
			if (!updating) {
				options.setVoice(options.language, SpeechSettings.id(voice));
				refresh();
			}
		});
		fromEditor.addActionListener(e -> {
			String found = host.editorText();
			if (found == null || found.trim().isEmpty()) {
				strip.idle(I18n.t("speech_studio.editor_empty"));
			} else {
				show(found, "audio");
			}
		});
		open.addActionListener(e -> chooseText());
		clear.addActionListener(e -> text.setText(""));
		listen.addActionListener(e -> listen());
		export.addActionListener(e -> {
			if (isWorking()) {
				stop();
			} else {
				chooseTarget();
			}
		});
		text.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				count();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				count();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// only the look
			}
		});
		strip.idle(hint());
		refresh();
		count();
	}

	/** The FFmpeg plugin may be installed while the window is open */
	private void formats() {
		boolean ffmpeg = isFfmpegThere();
		if (format.getItemCount() == 0 || moreFormats.isVisible() == ffmpeg) {
			List<Item> formats = new ArrayList<Item>();
			formats.add(new Item("wav", "WAV"));
			if (ffmpeg) {
				formats.add(new Item("mp3", "MP3"));
				formats.add(new Item("m4a", "M4A (AAC)"));
				formats.add(new Item("ogg", "Ogg Vorbis"));
				formats.add(new Item("flac", "FLAC"));
			}
			SpeechSettings.fill(format, "wav", formats.toArray(new Item[0]));
			moreFormats.setVisible(!ffmpeg);
		}
	}

	@Override
	void installationsMayHaveChanged() {
		if (!isWorking()) {
			formats();
		}
		super.installationsMayHaveChanged();
	}

	private void show(String content, String newName) {
		text.setText(content);
		text.setCaretPosition(0);
		name = newName;
		refresh();
	}

	private void count() {
		int letters = text.getDocument().getLength();
		count.setText(letters == 0 ? " " : I18n.fmt("speech_studio.letters", String.format("%,d", letters), WorkClock.text(letters * 100_000L / LETTERS_A_SECOND / options.speed)));
		buttons();
	}

	private void buttons() {
		boolean ready = engine.problem(task, options.language) == null && engine.missing(task, choice()).isEmpty();
		boolean something = text.getDocument().getLength() > 0;
		boolean reading = reader != null;
		listen.setText(I18n.t(reading ? "speech.stop" : "speech_studio.listen"));
		listen.setEnabled(reading || ready && something && !isWorking());
		export.setText(I18n.t(isWorking() ? "common.cancel" : "speech_studio.export"));
		ToolStyle.accent(export, isWorking() ? ToolStyle.RED : ToolStyle.GREEN);
		export.setEnabled(isWorking() || ready && something && !reading);
	}

	@Override
	protected String choice() {
		return SpeechChoice.voice(options, engine, options.language).id;
	}

	@Override
	protected String hint() {
		return I18n.t("speech_studio.to_audio_ready");
	}

	@Override
	protected void refresh() {
		updating = true;
		SpeechSettings.fill(voice, choice(), SpeechSettings.items(engine.voices(options.language)));
		updating = false;
		if (refreshDownload() && !isWorking() && reader == null) {
			strip.idle(hint());
		}
		buttons();
	}

	@Override
	protected void enableSettings(boolean enabled) {
		enable(enabled, language, voice, format, pause, download, fromEditor, open, clear, speed.getComponent(0), expression.getComponent(0));
		text.setEditable(enabled);
		buttons();
	}

	// ------------------------------------------------------------------ the text

	private void chooseText() {
		NativeFileChooser chooser = new NativeFileChooser();
		if (folder != null) {
			chooser.setCurrentDirectory(folder);
		}
		if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
			File file = chooser.getSelectedFile();
			folder = file.getParentFile();
			try {
				if (file.length() > MAX_FILE) {
					throw new IOException(ToolStyle.size(file.length()));
				}
				show(read(file), file.getName().replaceFirst("\\.[^.]*$", ""));
			} catch (IOException e) {
				failed("speech_studio.text_not_read", e);
			}
		}
	}

	/** UTF-8, or the old encoding of Windows when it cannot be */
	static String read(File file) throws IOException {
		byte[] bytes = Files.readAllBytes(file.toPath());
		String content;
		try {
			content = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
		} catch (CharacterCodingException e) {
			content = new String(bytes, Charset.forName("windows-1252"));
		}
		if (content.indexOf('\0') >= 0) {
			throw new IOException(I18n.t("speech_studio.not_a_text"));
		}
		return (content.startsWith("\ufeff") ? content.substring(1) : content).replace("\r\n", "\n");
	}

	private Reader.Voice voice() {
		String chosen = choice();
		float chosenSpeed = options.speed / 100f;
		float chosenExpression = options.expression / 100f;
		return sentence -> engine.speak(SpeechText.spoken(sentence), chosen, chosenSpeed, chosenExpression);
	}

	// ------------------------------------------------------------------ listening

	Reader.Output speakers() {
		return new Speakers(options.output, () -> options.volume);
	}

	/** The selection, or from the caret on */
	private void listen() {
		if (reader != null) {
			stopListening();
			return;
		}
		String all = text.getText();
		boolean selected = text.getSelectionEnd() > text.getSelectionStart();
		String wanted = selected ? text.getSelectedText() : all;
		List<int[]> cuts = SpeechText.split(wanted, locale());
		if (cuts.isEmpty()) {
			strip.idle(I18n.t("speech.nothing_to_read"));
			return;
		}
		List<String> pieces = new ArrayList<String>();
		for (int[] cut : cuts) {
			pieces.add(wanted.substring(cut[0], cut[1]));
		}
		SpeechBar.onlyThisIsHeard(this::stopListening);
		Reader[] mine = new Reader[1];
		mine[0] = new Reader(pieces, selected ? 0 : SpeechText.indexAt(cuts, text.getCaretPosition()), voice(), options.pause, speakers(), new Reader.Listener() {
			private void now(Runnable action) {
				later(() -> {
					if (reader == mine[0]) {
						action.run();
					}
				});
			}

			@Override
			public void piece(int index) {
				now(() -> strip.phase(I18n.fmt("speech_studio.listening", index + 1, pieces.size()), (double) index / pieces.size()));
			}

			@Override
			public void state(Reader.State state) {
				if (state == Reader.State.STOPPED) {
					now(() -> {
						reader = null;
						refresh();
					});
				}
			}

			@Override
			public void failed(Exception e) {
				now(() -> {
					reader = null;
					refresh();
					TextToAudioPanel.this.failed("speech.reading_failed", e);
				});
			}
		});
		reader = mine[0];
		strip.start(I18n.t("speech.preparing"));
		mine[0].start();
		buttons();
	}

	private void stopListening() {
		if (reader != null) {
			reader.stop();
			reader = null;
			refresh();
		}
	}

	@Override
	void release() {
		stopListening();
		super.release();
	}

	// ------------------------------------------------------------------ export

	private void chooseTarget() {
		String extension = SpeechSettings.id(format);
		if (!extension.equals("wav")) {
			for (MediaEngine media : MediaEngines.all()) {
				if (media.id().equals("ffmpeg") && media instanceof InstallableEngine && !((InstallableEngine) media).isReady() && !((InstallableEngine) media).install(this)) {
					return;
				}
			}
		}
		NativeFileChooser chooser = new NativeFileChooser();
		if (folder != null) {
			chooser.setCurrentDirectory(folder);
		}
		chooser.setSelectedFile(new File(folder, name + "." + extension));
		if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		File target = chooser.getSelectedFile().getAbsoluteFile();
		if (!target.getName().toLowerCase(Locale.ROOT).endsWith("." + extension)) {
			target = new File(target.getPath() + "." + extension);
			if (target.exists() && !dialogs.yesOrNo(I18n.fmt("media.export_overwrite", target.getName()))) {
				return;
			}
		}
		folder = target.getParentFile();
		export(target);
	}

	void export(File target) {
		String content = text.getText();
		if (SpeechText.split(content, locale()).isEmpty()) {
			strip.idle(I18n.t("speech.nothing_to_read"));
			return;
		}
		begin(I18n.t("speech.preparing"));
		Reader.Voice chosen = voice();
		Locale chosenLocale = locale();
		int chosenPause = options.pause;
		background(() -> {
			WorkClock[] clock = new WorkClock[1];
			long millis = 0;
			Exception error = null;
			try {
				millis = SpeechExport.run(content, chosenLocale, chosen, chosenPause, target, new SpeechExport.Listener() {
					@Override
					public void loadingVoice() {
						clock[0] = new WorkClock(System.currentTimeMillis());
						tell(() -> strip.phase(I18n.t("speech.preparing"), -1));
					}

					@Override
					public void sentence(int index, int sentences, int done, int until, int total, long soundMillis) {
						tell(() -> {
							clock[0].update(done, until, total, System.currentTimeMillis());
							strip.phase(I18n.fmt("speech_studio.reading", index, sentences, WorkClock.text(soundMillis)), clock[0]);
						});
					}

					@Override
					public void converting(double fraction) {
						tell(() -> strip.phase(I18n.fmt("speech_studio.converting", MediaEngines.extensionOf(target).toUpperCase(Locale.ROOT)), fraction));
					}
				}, () -> cancelled);
			} catch (Exception e) {
				error = e;
			}
			long length = millis;
			Exception outcome = error;
			later(() -> {
				end();
				refresh();
				if (outcome instanceof CancelledException) {
					strip.idle(I18n.t("speech_studio.export_cancelled"));
				} else if (outcome != null) {
					failed("speech_studio.export_failed", outcome);
				} else {
					strip.done(I18n.fmt("speech_studio.exported", target.getName(), WorkClock.text(length), ToolStyle.size(target.length())), target);
				}
			});
		});
	}

	/** Nothing covers the words "stopping" */
	private void tell(Runnable news) {
		later(() -> {
			if (isWorking() && !cancelled) {
				news.run();
			}
		});
	}
}
