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

import java.awt.Dimension;
import java.awt.event.HierarchyEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import org.apache.log4j.Logger;

import com.formdev.flatlaf.util.UIScale;

import gui.commons.dialogutils.JOptionHelperExtended;
import gui.commons.frameutils.frame.arch.ToolStyle;
import gui.commons.panel.options.OptionSection;
import gui.commons.panel.options.OptionsPanel;
import initializer.configs.impl.INItializer;
import initializer.configs.impl.om.SpeechOption;
import multimedia.conversion.media.MediaEngine.CancelledException;
import multimedia.conversion.speech.SpeechEngine;
import multimedia.conversion.speech.SpeechEngine.Choice;
import multimedia.conversion.speech.SpeechEngine.Download;
import multimedia.conversion.speech.SpeechEngine.Task;
import multimedia.conversion.speech.SpeechEngines;
import net.miginfocom.swing.MigLayout;
import various.common.light.i18n.I18n;

/** The "Voice and dictation" section of the graphic preferences: always there, usable only with the plugin installed */
public final class SpeechSettings {

	private static final Logger logger = Logger.getLogger(SpeechSettings.class);

	private final INItializer config;
	/** Null without the plugin */
	private final SpeechEngine engine = SpeechEngines.get();
	private final JOptionHelperExtended dialogs;
	private final Runnable openPlugins;

	private final JComboBox<Item> language = new JComboBox<Item>();
	private final JComboBox<Item> voice = new JComboBox<Item>();
	private final JButton tryVoice = new JButton();
	private final JComboBox<Item> output = new JComboBox<Item>();
	private final JComboBox<Item> input = new JComboBox<Item>();
	private final JButton tryInput = new JButton();
	private final SpeechBar.LevelMeter meter = new SpeechBar.LevelMeter();
	private final JComboBox<Item> model = new JComboBox<Item>();
	private final JButton getModel = new JButton();
	private final JCheckBox follow = new JCheckBox(I18n.t("speech.follow"));
	private final JCheckBox noises = new JCheckBox(I18n.t("speech.noises"));
	private final JTextField newLine = new JTextField();
	private final JLabel space = new JLabel();
	private final JButton delete = new JButton(I18n.t("speech.delete_downloads"));
	private final List<Runnable> refreshers = new ArrayList<Runnable>();

	private boolean updating;
	private Reader sample;
	private Recording test;
	private SpeechDownload download;

	/** An entry of a combo: what is stored and what is read */
	static final class Item {
		final String id;
		final String text;

		Item(String id, String text) {
			this.id = id;
			this.text = text;
		}

		@Override
		public String toString() {
			return text;
		}
	}

	/** @param openPlugins shows the window where the plugin can be installed */
	public SpeechSettings(INItializer config, JOptionHelperExtended dialogs, Runnable openPlugins) {
		this.config = config;
		this.dialogs = dialogs;
		this.openPlugins = openPlugins;
	}

	private SpeechOption options() {
		return config.getSpeechOpt();
	}

	/** The explanations shown when the mouse rests on an option, by its label */
	public static void describe(Map<String, String> help) {
		for (String id : new String[] { "language", "voice", "default_speed", "noises", "new_line", "expression", "pause_between", "speakers", "volume", "follow", "microphone",
				"input_volume", "model", "auto_stop", "idle", "downloads" }) {
			help.put(I18n.t("speech." + id), I18n.t("speech." + id + "_tip"));
		}
	}

	public OptionSection addTo(OptionsPanel panel) {
		OptionSection section = panel.addSection(I18n.t("speech.section"), I18n.t("speech.section_description"));
		List<JComponent> controls = new ArrayList<JComponent>();
		if (engine == null) {
			JButton install = new JButton(I18n.t("speech.install_plugin"));
			install.addActionListener(e -> openPlugins.run());
			section.addRow(I18n.t("speech.plugin_missing"), install);
		}
		JPanel speed = slider(SpeechOption.MIN_SPEED, SpeechOption.MAX_SPEED, () -> options().speed, value -> options().speed = value, controls);
		JPanel expression = slider(0, SpeechOption.MAX_LEVEL, () -> options().expression, value -> options().expression = value, controls);
		JPanel volume = slider(0, SpeechOption.MAX_LEVEL, () -> options().volume, value -> options().volume = value, controls);
		JPanel gain = slider(0, SpeechOption.MAX_GAIN, () -> options().gain, value -> options().gain = value, controls);
		JSpinner pause = spinner(0, SpeechOption.MAX_PAUSE, 50, () -> options().pause, value -> options().pause = value);
		JSpinner autoStop = spinner(0, SpeechOption.MAX_AUTO_STOP, 1, () -> options().autoStop, value -> options().autoStop = value);
		JSpinner idle = spinner(1, SpeechOption.MAX_IDLE_MINUTES, 1, () -> options().idleMinutes, value -> {
			options().idleMinutes = value;
			if (engine != null) {
				engine.setIdleMinutes(value);
			}
		});
		section.addRow(I18n.t("speech.language"), language);
		section.addSubsection(I18n.t("speech.reading"), I18n.t("speech.reading_description"))
				.addRow(I18n.t("speech.voice"), voice, tryVoice)
				.addRow(I18n.t("speech.default_speed"), speed)
				.addRow(I18n.t("speech.speakers"), output)
				.addRow(I18n.t("speech.volume"), volume)
				.addRow(I18n.t("speech.pause_between"), pause)
				.addRow(I18n.t("speech.expression"), expression)
				.addCheckBoxes(follow);
		section.addSubsection(I18n.t("speech.dictation"), I18n.t("speech.dictation_description"))
				.addRow(I18n.t("speech.microphone"), input, tryInput, meter)
				.addRow(I18n.t("speech.input_volume"), gain)
				.addRow(I18n.t("speech.model"), model, getModel)
				.addRow(I18n.t("speech.new_line"), newLine)
				.addRow(I18n.t("speech.auto_stop"), autoStop)
				.addCheckBoxes(noises);
		section.addSubsection(I18n.t("speech.advanced"), null)
				.addRow(I18n.t("speech.idle"), idle)
				.addRow(I18n.t("speech.downloads"), space, delete);
		Collections.addAll(controls, language, voice, tryVoice, output, input, tryInput, meter, model, getModel, newLine, follow, noises, delete, pause, autoStop, idle);
		meter.setEnabled(false);
		if (engine == null) {
			for (JComponent control : controls) {
				control.setEnabled(false);
			}
		} else {
			listen();
		}
		// the voice being tried and the microphone never outlive the window
		language.addHierarchyListener(e -> {
			if ((e.getChangeFlags() & HierarchyEvent.DISPLAYABILITY_CHANGED) != 0 && !language.isDisplayable()) {
				release();
			}
		});
		refresh();
		return section;
	}

	private void listen() {
		language.addActionListener(e -> changed(() -> options().language = id(language), true));
		voice.addActionListener(e -> changed(() -> options().setVoice(SpeechChoice.language(options(), engine), id(voice)), true));
		output.addActionListener(e -> changed(() -> options().output = id(output), false));
		input.addActionListener(e -> changed(() -> {
			options().input = id(input);
			if (test != null) {
				stopTest();
				startTest();
			}
		}, false));
		model.addActionListener(e -> changed(() -> options().model = id(model), true));
		follow.addActionListener(e -> options().follow = follow.isSelected());
		noises.addActionListener(e -> options().noises = noises.isSelected());
		newLine.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				changed(() -> {
					String code = SpeechChoice.language(options(), engine);
					String words = newLine.getText().trim();
					options().setNewLine(code, words.equals(SpeechChoice.defaultNewLine(code)) ? null : words);
				}, false);
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				insertUpdate(e);
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// only the look
			}
		});
		tryVoice.addActionListener(e -> tryVoice());
		tryInput.addActionListener(e -> {
			if (test != null) {
				stopTest();
			} else {
				startTest();
			}
		});
		getModel.addActionListener(e -> download(getModel, engine.missing(Task.DICTATE, SpeechChoice.model(options(), engine).id), null));
		delete.addActionListener(e -> deleteDownloads());
	}

	static String id(JComboBox<Item> combo) {
		return combo.getSelectedItem() == null ? "" : ((Item) combo.getSelectedItem()).id;
	}

	private void changed(Runnable store, boolean redraw) {
		if (!updating) {
			store.run();
			if (redraw) {
				refresh();
			}
		}
	}

	/** Shows the options as they are now */
	public void refresh() {
		updating = true;
		try {
			fill(language, options().language, new Item("", I18n.fmt("speech.as_application", SpeechChoice.languageName(I18n.getLanguage()))));
			follow.setSelected(options().follow);
			noises.setSelected(options().noises);
			for (Runnable refresher : refreshers) {
				refresher.run();
			}
			if (engine == null) {
				fill(output, "", new Item("", I18n.t("speech.system_device")));
				fill(input, "", new Item("", I18n.t("speech.system_device")));
				tryVoice.setText(I18n.t("speech.try"));
				tryInput.setText(I18n.t("speech.try"));
				getModel.setVisible(false);
				newLine.setText(SpeechChoice.newLine(options(), I18n.getLanguage()));
				return;
			}
			List<Item> languages = new ArrayList<Item>();
			languages.add(language.getItemAt(0));
			for (String code : engine.languages()) {
				languages.add(new Item(code, SpeechChoice.languageName(code)));
			}
			fill(language, options().language, languages.toArray(new Item[0]));
			String code = SpeechChoice.language(options(), engine);
			String words = SpeechChoice.newLine(options(), code);
			if (!newLine.getText().trim().equals(words)) { // the caret stays where it is
				newLine.setText(words);
			}
			Choice chosenVoice = SpeechChoice.voice(options(), engine, code);
			Choice chosenModel = SpeechChoice.model(options(), engine);
			fill(voice, chosenVoice.id, items(engine.voices(code)));
			fill(model, chosenModel.id, items(engine.models()));
			fill(output, options().output, devices(AudioDevices.outputs(), options().output));
			fill(input, options().input, devices(AudioDevices.inputs(SpeechEngine.RECORDING_RATE), options().input));
			String problem = engine.problem(Task.READ, code);
			List<Download> voiceParts = problem != null ? Collections.<Download>emptyList() : engine.missing(Task.READ, chosenVoice.id);
			if (download == null) {
				tryVoice.setText(sample != null ? I18n.t("speech.stop") : voiceParts.isEmpty() ? I18n.t("speech.try") : I18n.fmt("speech.download_size", SpeechDownload.size(voiceParts)));
				tryVoice.setToolTipText(problem != null ? problem : voiceParts.isEmpty() ? null : SpeechDownload.detailsHtml(voiceParts));
				tryVoice.setEnabled(problem == null);
				boolean noPlatform = engine.problem(Task.DICTATE, code) != null;
				List<Download> modelParts = noPlatform ? Collections.<Download>emptyList() : engine.missing(Task.DICTATE, chosenModel.id);
				getModel.setVisible(!modelParts.isEmpty());
				getModel.setText(I18n.fmt("speech.download_size", SpeechDownload.size(modelParts)));
				getModel.setToolTipText(SpeechDownload.detailsHtml(modelParts));
				getModel.setEnabled(true);
			}
			tryInput.setText(I18n.t(test != null ? "speech.stop" : "speech.try"));
			long bytes = engine.diskSpace();
			space.setText(ToolStyle.size(bytes));
			delete.setEnabled(bytes > 0 && download == null);
		} finally {
			updating = false;
		}
	}

	static void fill(JComboBox<Item> combo, String chosen, Item... items) {
		combo.setModel(new DefaultComboBoxModel<Item>(items));
		for (Item item : items) {
			if (item.id.equals(chosen)) {
				combo.setSelectedItem(item);
			}
		}
	}

	static Item[] items(List<Choice> choices) {
		Item[] result = new Item[choices.size()];
		for (int i = 0; i < result.length; i++) {
			result[i] = new Item(choices.get(i).id, SpeechChoice.describe(choices.get(i)));
		}
		return result;
	}

	/** A chosen device that is not plugged in now stays in the list: it is not forgotten */
	private static Item[] devices(List<String> names, String chosen) {
		List<Item> result = new ArrayList<Item>();
		result.add(new Item("", I18n.t("speech.system_device")));
		for (String name : names) {
			result.add(new Item(name, name));
		}
		if (!chosen.isEmpty() && !names.contains(chosen)) {
			result.add(new Item(chosen, I18n.fmt("speech.not_connected", chosen)));
		}
		return result.toArray(new Item[0]);
	}

	private JPanel slider(int min, int max, Supplier<Integer> get, IntConsumer set, List<JComponent> controls) {
		JSlider slider = new JSlider(min, max);
		slider.setOpaque(false);
		JLabel value = new JLabel();
		value.setPreferredSize(new Dimension(UIScale.scale(52), value.getFontMetrics(value.getFont()).getHeight()));
		slider.addChangeListener(e -> {
			value.setText(slider.getValue() + "%");
			if (!updating) {
				set.accept(slider.getValue());
			}
		});
		refreshers.add(() -> {
			slider.setValue(SpeechOption.limit(get.get(), min, max));
			value.setText(slider.getValue() + "%");
		});
		JPanel panel = new JPanel(new MigLayout("insets 0, gap 8", "[120:220:260][]"));
		panel.setOpaque(false);
		panel.add(slider, "growx");
		panel.add(value);
		controls.add(slider);
		return panel;
	}

	private JSpinner spinner(int min, int max, int step, Supplier<Integer> get, IntConsumer set) {
		JSpinner spinner = new JSpinner(new SpinnerNumberModel(min, min, max, step));
		spinner.addChangeListener(e -> {
			if (!updating) {
				set.accept((Integer) spinner.getValue());
			}
		});
		refreshers.add(() -> spinner.setValue(SpeechOption.limit(get.get(), min, max)));
		return spinner;
	}

	// ------------------------------------------------------------------ try, download, delete

	private void tryVoice() {
		if (sample != null) {
			sample.stop();
			return;
		}
		String code = SpeechChoice.language(options(), engine);
		Choice chosen = SpeechChoice.voice(options(), engine, code);
		List<Download> missing = engine.missing(Task.READ, chosen.id);
		if (!missing.isEmpty()) {
			download(tryVoice, missing, this::tryVoice);
			return;
		}
		float speed = options().speed / 100f;
		float expression = options().expression / 100f;
		Reader reader = new Reader(Collections.singletonList(I18n.t("speech.sample_" + code)), 0, text -> engine.speak(text, chosen.id, speed, expression), 0,
				new Speakers(options().output, () -> options().volume), new Reader.Listener() {
					@Override
					public void piece(int index) {
						// one only
					}

					@Override
					public void state(Reader.State state) {
						if (state == Reader.State.STOPPED) {
							SwingUtilities.invokeLater(() -> {
								sample = null;
								refresh();
							});
						}
					}

					@Override
					public void failed(Exception e) {
						SwingUtilities.invokeLater(() -> error("speech.reading_failed", e));
					}
				});
		sample = reader;
		reader.start();
		refresh();
	}

	private void startTest() {
		SpeechOption chosen = options();
		new Thread(() -> {
			try {
				Recording started = Recording.start(AudioDevices.input(chosen.input, Recording.RATE), () -> chosen.gain, 0, false, new Recording.Listener() {
					@Override
					public void heard(float level, int seconds) {
						SwingUtilities.invokeLater(() -> meter.show(level));
					}

					@Override
					public void ended() {
						SwingUtilities.invokeLater(SpeechSettings.this::stopTest);
					}
				});
				SwingUtilities.invokeLater(() -> {
					if (test != null || !language.isDisplayable()) {
						started.cancel();
						return;
					}
					test = started;
					meter.setEnabled(true);
					refresh();
				});
			} catch (Exception e) {
				SwingUtilities.invokeLater(() -> error("speech.no_microphone", e));
			}
		}, "speech-test").start();
	}

	private void stopTest() {
		if (test != null) {
			test.cancel();
			test = null;
			meter.setEnabled(false);
			refresh();
		}
	}

	/** The button becomes the progress, and stops the download when it is pressed again */
	private void download(JButton button, List<Download> missing, Runnable then) {
		if (download != null) {
			download.cancel();
			return;
		}
		for (JButton other : new JButton[] { tryVoice, getModel, delete }) {
			other.setEnabled(other == button);
		}
		button.setText(I18n.fmt("speech.cancel_percent", 0));
		download = SpeechDownload.start(engine, missing, fraction -> button.setText(I18n.fmt("speech.cancel_percent", (int) (fraction * 100))), error -> {
			download = null;
			refresh();
			if (error != null && !(error instanceof CancelledException)) {
				error("speech.download_failed", error);
			} else if (error == null && then != null && button.isShowing()) {
				then.run();
			}
		});
	}

	private void deleteDownloads() {
		if (SpeechStudioFrame.isBusy()) {
			dialogs.error(I18n.t("speech_studio.busy_delete"), I18n.t("speech.section"));
			return;
		}
		if (!dialogs.yesOrNo(I18n.fmt("speech.delete_question", ToolStyle.size(engine.diskSpace())))) {
			return;
		}
		release();
		delete.setEnabled(false);
		new Thread(() -> {
			Exception failure = null;
			try {
				SpeechStudioFrame.freeEngines();
				engine.deleteDownloads();
			} catch (Exception e) {
				failure = e;
			}
			Exception outcome = failure;
			SwingUtilities.invokeLater(() -> {
				refresh();
				if (outcome != null) {
					error("speech.delete_failed", outcome);
				}
			});
		}, "speech-delete").start();
	}

	private void error(String text, Exception e) {
		logger.warn("Speech: " + text, e);
		if (language.isShowing()) {
			dialogs.error(I18n.fmt(text, e.getMessage() == null ? e.toString() : e.getMessage()), I18n.t("speech.section"));
		}
	}

	private void release() {
		if (sample != null) {
			sample.stop();
			sample = null;
		}
		if (download != null) {
			download.cancel();
		}
		if (test != null) {
			test.cancel();
			test = null;
		}
	}
}
