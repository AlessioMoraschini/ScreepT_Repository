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

import java.awt.Color;
import java.io.File;
import java.util.function.Consumer;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.Timer;

import gui.commons.frameutils.frame.arch.ToolIcons;
import gui.commons.frameutils.frame.arch.ToolStyle;
import net.miginfocom.swing.MigLayout;
import various.common.light.gui.GuiUtils;
import various.common.light.i18n.I18n;

/** What is going on in a window: always one sentence, and while it works a bar and the time that passes, so that nobody wonders if it is stuck */
final class WorkStrip extends JPanel {

	private static final long serialVersionUID = 1L;
	private static final int STEPS = 1000;
	/** Without news for so long, it says that it is still at work */
	private static final long QUIET = 20_000;

	private final JLabel message = new JLabel(" ");
	private final JLabel time = new JLabel(" ");
	private final JProgressBar bar = new JProgressBar(0, STEPS);
	private final JButton show = ToolStyle.button(I18n.t("speech_studio.show_file"), ToolIcons.Kind.FOLDER, null);
	private final Consumer<String> title;
	private final Timer timer = new Timer(250, e -> tick());

	private String phase = "";
	private double fraction;
	private transient WorkClock clock;
	private long started;
	private long phaseStarted;
	private transient File written;

	/** @param title told how far the work is ("34%"), null when there is none: a window that is minimized shows it too */
	WorkStrip(Consumer<String> title, JButton... buttons) {
		super(new MigLayout("insets 0, fillx, wrap 1, gapy 4", "[grow,fill]"));
		this.title = title;
		setOpaque(false);
		JPanel words = new JPanel(new MigLayout("insets 0, fillx", "[grow,fill]12[]"));
		words.setOpaque(false);
		words.add(message, "wmin 0, w 100");
		words.add(time);
		add(words);
		JPanel row = new JPanel(new MigLayout("insets 0, fillx, hidemode 3", "[grow,fill][][][][]"));
		row.setOpaque(false);
		row.add(bar, "wmin 60, h 10!");
		row.add(show);
		for (JButton button : buttons) {
			row.add(button);
		}
		add(row);
		time.setForeground(ToolStyle.muted());
		show.addActionListener(e -> GuiUtils.openInFileSystem(written));
		show.setVisible(false);
	}

	private void rest(String text, Color color, File file) {
		timer.stop();
		clock = null;
		bar.setIndeterminate(false);
		bar.setValue(0);
		time.setText(" ");
		say(text, color);
		written = file;
		show.setVisible(file != null);
		title.accept(null);
	}

	private void say(String text, Color color) {
		message.setText(text);
		message.setToolTipText(text);
		message.setForeground(color);
	}

	void idle(String text) {
		rest(text, ToolStyle.muted(), null);
	}

	void problem(String text) {
		rest(text, ToolStyle.errorText(), null);
	}

	/** @param file shown in its folder when the user wants to, may be null */
	void done(String text, File file) {
		rest(text, getForeground(), file);
		bar.setValue(STEPS);
	}

	void start(String text) {
		started = System.currentTimeMillis();
		written = null;
		show.setVisible(false);
		phase(text, -1);
		timer.start();
	}

	/** @param done from 0 to 1, negative if unknown */
	void phase(String text, double done) {
		if (!text.equals(phase) || clock != null) {
			phaseStarted = System.currentTimeMillis();
		}
		phase = text;
		fraction = done;
		clock = null;
		tick();
	}

	/** From now on the clock says how far it is */
	void phase(String text, WorkClock workClock) {
		phase = text;
		clock = workClock;
		tick();
	}

	double fraction() {
		return clock != null ? clock.fraction(System.currentTimeMillis()) : fraction;
	}

	String text() {
		return message.getText();
	}

	boolean isWorking() {
		return timer.isRunning();
	}

	private void tick() {
		long now = System.currentTimeMillis();
		double done = fraction();
		long left = clock == null ? -1 : clock.remaining(now);
		long quiet = clock == null ? done < 0 ? now - phaseStarted : 0 : clock.quiet(now);
		String percent = done < 0 ? "" : (int) (done * 100) + "%";
		say(phase + (percent.isEmpty() ? "" : "  " + percent) + (quiet > QUIET ? "  -  " + I18n.t("speech_studio.still_working") : ""), getForeground());
		time.setText(left < 0 ? WorkClock.text(now - started) : I18n.fmt("speech_studio.time_left", WorkClock.text(now - started), WorkClock.text(left)));
		bar.setIndeterminate(done < 0);
		if (done >= 0) {
			bar.setValue((int) (done * STEPS));
		}
		title.accept(percent.isEmpty() ? "..." : percent);
	}

	@Override
	public void removeNotify() {
		timer.stop();
		super.removeNotify();
	}
}
