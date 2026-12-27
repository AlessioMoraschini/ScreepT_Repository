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

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JSplitPane;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;

import org.apache.log4j.Logger;

import com.formdev.flatlaf.util.UIScale;

import gui.commons.frameutils.frame.arch.ToolStyle;
import gui.commons.help.GuideHelp;
import initializer.configs.impl.om.SpeechOption;
import multimedia.conversion.media.MediaEngine;
import multimedia.conversion.media.MediaEngine.CancelledException;
import multimedia.conversion.media.MediaEngines;
import multimedia.conversion.speech.SpeechEngine;
import multimedia.conversion.speech.SpeechEngine.Download;
import multimedia.conversion.speech.SpeechEngine.Task;
import multimedia.conversion.speech.SpeechEngines;
import net.miginfocom.swing.MigLayout;
import screept.gui.speech.SpeechSettings.Item;
import various.common.light.i18n.I18n;

/** What the two pages of the studio have in common: settings of their own at the left, the work at the right, what is going on below */
abstract class StudioPanel extends JPanel {

	private static final long serialVersionUID = 1L;
	private static final Logger logger = Logger.getLogger(StudioPanel.class);

	protected final transient SpeechStudioFrame.Host host;
	/** A copy: what is chosen here does not change the options of the application */
	protected final transient SpeechOption options = new SpeechOption();
	/** Of this page only: it can be stopped without stopping who dictates or listens elsewhere */
	protected final transient SpeechEngine engine = SpeechEngines.another();
	protected final Task task;
	protected final JComboBox<Item> language = new JComboBox<Item>();
	protected final JButton download = new JButton();
	protected final WorkStrip strip;
	protected final JPanel settings = new Settings();
	protected volatile boolean cancelled;
	protected boolean updating;
	private boolean working;
	private transient SpeechDownload downloading;

	StudioPanel(SpeechStudioFrame.Host host, SpeechOption defaults, Task task, Consumer<String> title, JButton... buttons) {
		super(new MigLayout("insets 10 12 10 12, fill, gapy 8", "[grow,fill]", "[][grow,fill][]"));
		this.host = host;
		this.task = task;
		options.copyFrom(defaults);
		options.language = SpeechChoice.language(options, engine);
		strip = new WorkStrip(title, buttons);
		List<String> codes = engine.languages();
		Item[] items = new Item[codes.size()];
		for (int i = 0; i < items.length; i++) {
			items[i] = new Item(codes.get(i), SpeechChoice.languageName(codes.get(i)));
		}
		SpeechSettings.fill(language, options.language, items);
		language.addActionListener(e -> {
			options.language = SpeechSettings.id(language);
			refresh();
		});
		download.addActionListener(e -> download());
	}

	protected void build(String description, String guideAnchor, JComponent work) {
		JPanel top = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill,0:0][]"));
		top.setOpaque(false);
		top.add(ToolStyle.mutedLabel(description), "wmin 0, w 400");
		top.add(GuideHelp.button(guideAnchor));
		add(top, "wrap");
		JScrollPane left = new JScrollPane(settings, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
		left.setBorder(null);
		left.setMinimumSize(new Dimension(UIScale.scale(270), 0));
		left.setPreferredSize(new Dimension(UIScale.scale(320), settings.getPreferredSize().height));
		JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, work);
		split.setBorder(null);
		split.setContinuousLayout(true);
		add(split, "wrap");
		add(strip);
	}

	protected void row(String label, JComponent control) {
		settings.add(ToolStyle.caption(label), "gaptop 6");
		settings.add(control);
	}

	protected JPanel slider(int min, int max, int value, IntConsumer set) {
		JSlider slider = new JSlider(min, max, SpeechOption.limit(value, min, max));
		JLabel text = new JLabel(slider.getValue() + "%");
		slider.addChangeListener(e -> {
			text.setText(slider.getValue() + "%");
			set.accept(slider.getValue());
		});
		JPanel panel = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill][40!]"));
		panel.add(slider, "wmin 60");
		panel.add(text);
		return panel;
	}

	protected static boolean isFfmpegThere() {
		for (MediaEngine media : MediaEngines.all()) {
			if (media.id().equals("ffmpeg")) {
				return true;
			}
		}
		return false;
	}

	protected Locale locale() {
		return Locale.forLanguageTag(options.language);
	}

	/** Id of the chosen voice or model */
	protected abstract String choice();

	/** The combos and buttons as the options and the downloads want them now */
	protected abstract void refresh();

	/** Everything that must not change while it works */
	protected abstract void enableSettings(boolean enabled);

	/** What the page says while it waits */
	protected abstract String hint();

	/** True when the engine has all it needs; the button to download the rest is shown otherwise */
	protected boolean refreshDownload() {
		String problem = engine.problem(task, options.language);
		List<Download> missing = problem != null ? Collections.<Download>emptyList() : engine.missing(task, choice());
		if (!isWorking()) {
			download.setVisible(!missing.isEmpty());
			download.setText(I18n.fmt("speech.download_size", SpeechDownload.size(missing)));
			download.setToolTipText(SpeechDownload.detailsHtml(missing));
			ToolStyle.accent(download, ToolStyle.GREEN);
			if (problem != null) {
				strip.problem(problem);
			} else if (!missing.isEmpty()) {
				strip.idle(I18n.fmt("speech.needs_download", I18n.fmt(task == Task.READ ? "speech.to_read" : "speech.to_dictate", SpeechChoice.languageName(options.language)),
						SpeechDownload.size(missing)));
			}
		}
		return problem == null && missing.isEmpty();
	}

	/** As wide as the space there is: only its height can need a scroll bar */
	private static final class Settings extends JPanel implements Scrollable {
		private static final long serialVersionUID = 1L;

		Settings() {
			super(new MigLayout("insets 0 0 0 10, fillx, wrap 1, gapy 3, hidemode 3", "[grow,fill,0:0]"));
		}

		@Override
		public Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
			return UIScale.scale(16);
		}

		@Override
		public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
			return visible.height;
		}

		@Override
		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight() {
			return false;
		}
	}

	private void download() {
		List<Download> missing = engine.missing(task, choice());
		String text = I18n.fmt("speech.downloading", SpeechDownload.size(missing));
		begin(text);
		downloading = SpeechDownload.start(engine, missing, fraction -> strip.phase(text, fraction), error -> {
			downloading = null;
			end();
			refresh();
			if (error instanceof CancelledException) {
				strip.idle(I18n.t("speech_studio.cancelled"));
			} else if (error != null) {
				failed("speech.download_failed", error);
			} else {
				strip.done(I18n.t("speech_studio.downloaded"), null);
			}
		});
	}

	protected void begin(String text) {
		working = true;
		cancelled = false;
		enableSettings(false);
		strip.start(text);
	}

	protected void end() {
		working = false;
		enableSettings(true);
	}

	protected void failed(String text, Exception e) {
		logger.warn("Speech studio: " + text, e);
		strip.problem(I18n.fmt(text, reason(e)));
	}

	protected static String reason(Exception e) {
		return e.getMessage() == null ? e.toString() : e.getMessage();
	}

	boolean isWorking() {
		return working;
	}

	/** The window is active again: something may have been downloaded, installed or deleted elsewhere */
	void installationsMayHaveChanged() {
		if (!strip.isWorking() && download.isVisible() == engine.missing(task, choice()).isEmpty()) {
			refresh();
		}
	}

	/** Answers at once, whatever the engine is doing; the end arrives by the usual way */
	void stop() {
		if (!working || cancelled) {
			return;
		}
		cancelled = true;
		strip.phase(I18n.t("speech_studio.stopping"), -1);
		if (downloading != null) {
			downloading.cancel();
		} else {
			freeEngine();
		}
	}

	/** Not on the event thread: it may have to wait for the engine */
	protected void freeEngine() {
		background(engine::close);
	}

	/** The window is closed */
	void release() {
		stop();
		freeEngine();
	}

	protected static void background(Runnable work) {
		Thread thread = new Thread(work, "speech-studio");
		thread.setDaemon(true);
		thread.start();
	}

	protected static void later(Runnable work) {
		SwingUtilities.invokeLater(work);
	}

	protected static void enable(boolean enabled, Component... parts) {
		for (Component part : parts) {
			part.setEnabled(enabled);
		}
	}
}
