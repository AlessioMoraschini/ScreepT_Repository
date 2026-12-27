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

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;

import gui.commons.dialogutils.JOptionHelperExtended;
import gui.commons.frameutils.frame.arch.ToolStyle;
import gui.commons.imagestudio.DialogFit;
import initializer.configs.impl.om.SpeechOption;
import multimedia.conversion.media.MediaEngines;
import various.common.light.i18n.I18n;

/** A text into a sound file and a recording, or a video, into a text or subtitles; needs the speech plugin */
public class SpeechStudioFrame extends JFrame {

	private static final long serialVersionUID = 1L;

	/** What the studio asks to the application */
	public interface Host {
		/** The selection of the file editor, or all its text; null when there is none */
		String editorText();

		void openInEditor(String text);

		/** The window where the plugins can be installed */
		void openPlugins();
	}

	private static SpeechStudioFrame opened;

	final TextToAudioPanel toAudio;
	final AudioToTextPanel toText;

	/** Opens the window, or brings to front the one already there: it may be working */
	public static void open(Component owner, Host host, SpeechOption defaults) {
		if (!SpeechBar.isAvailable()) {
			return;
		}
		if (opened == null) {
			MediaEngines.refresh();
			opened = new SpeechStudioFrame(host, defaults);
			Window window = owner == null ? null : owner instanceof Window ? (Window) owner : SwingUtilities.getWindowAncestor(owner);
			DialogFit.apply(opened, window, 1040, 730);
			opened.setVisible(true);
		} else {
			DialogFit.bringToFront(opened);
		}
	}

	/** True while a voice or a model is in use here */
	static boolean isBusy() {
		return opened != null && opened.isWorking();
	}

	/** The files of the engine are about to be deleted */
	static void freeEngines() {
		if (opened != null) {
			opened.toAudio.engine.close();
			opened.toText.engine.close();
		}
	}

	SpeechStudioFrame(Host host, SpeechOption defaults) {
		super(I18n.t("speech_studio.title"));
		setName("SpeechStudioFrame");
		setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
		String[] progress = new String[2];
		toAudio = new TextToAudioPanel(host, defaults, percent -> progress(progress, 0, percent));
		toText = new AudioToTextPanel(host, defaults, percent -> progress(progress, 1, percent));
		JTabbedPane tabs = new JTabbedPane();
		tabs.addTab(I18n.t("speech_studio.to_audio"), toAudio);
		tabs.addTab(I18n.t("speech_studio.to_text"), toText);
		JPanel content = new JPanel(new BorderLayout());
		content.add(tabs);
		// what is written while it works must not make the page wider than the window
		content.setPreferredSize(content.getPreferredSize());
		setContentPane(content);
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				if (!isWorking() || new JOptionHelperExtended(SpeechStudioFrame.this).yesOrNo(I18n.t("speech_studio.close_question"), I18n.t("speech_studio.title"))) {
					dispose();
				}
			}

			@Override
			public void windowActivated(WindowEvent e) {
				if (!StudioPanel.isFfmpegThere()) {
					MediaEngines.refresh();
				}
				toAudio.installationsMayHaveChanged();
				toText.installationsMayHaveChanged();
			}
		});
	}

	/** Two pages can work together: the title has both */
	private void progress(String[] all, int page, String percent) {
		all[page] = percent;
		String first = all[0] == null ? "" : all[0] + " ";
		String second = all[1] == null ? "" : all[1] + " ";
		String title = first + second + (first.isEmpty() && second.isEmpty() ? "" : "- ") + I18n.t("speech_studio.title");
		if (!title.equals(getTitle())) {
			setTitle(title);
		}
	}

	boolean isWorking() {
		return toAudio.isWorking() || toText.isWorking();
	}

	@Override
	public void dispose() {
		if (opened == this) {
			opened = null;
		}
		toAudio.release();
		toText.release();
		super.dispose();
	}

	/** What to do in an empty list or page, in its middle */
	static void paintHint(JComponent where, Graphics graphics, String hint) {
		Graphics2D g = (Graphics2D) graphics.create();
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setColor(ToolStyle.muted());
		g.setFont(ToolStyle.font(1f, java.awt.Font.PLAIN));
		FontMetrics metrics = g.getFontMetrics();
		String[] lines = hint.split("\n");
		int y = Math.max(metrics.getHeight() * 2, (where.getVisibleRect().height - lines.length * metrics.getHeight()) / 2);
		for (String line : lines) {
			g.drawString(line, Math.max(8, (where.getWidth() - metrics.stringWidth(line)) / 2), y);
			y += metrics.getHeight();
		}
		g.dispose();
	}
}
