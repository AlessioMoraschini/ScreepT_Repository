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

import java.util.List;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;

import javax.swing.SwingUtilities;

import gui.commons.frameutils.frame.arch.ToolStyle;
import multimedia.conversion.media.MediaEngine.CancelledException;
import multimedia.conversion.media.MediaEngine.ProgressSink;
import multimedia.conversion.speech.SpeechEngine;
import multimedia.conversion.speech.SpeechEngine.Download;
import various.common.light.i18n.I18n;

/** A download that the user asked for and can stop */
final class SpeechDownload implements ProgressSink {

	private final DoubleConsumer progress;
	private volatile boolean cancelled;
	private volatile int shown = -1;

	/** Both are called on the event thread; the end gets null when all is well, the error otherwise ({@link CancelledException} too) */
	static SpeechDownload start(SpeechEngine engine, List<Download> parts, DoubleConsumer progress, Consumer<Exception> end) {
		SpeechDownload download = new SpeechDownload(progress);
		Thread thread = new Thread(() -> {
			Exception error = null;
			try {
				engine.download(parts, download);
			} catch (Exception e) {
				error = e;
			}
			Exception outcome = error;
			SwingUtilities.invokeLater(() -> end.accept(outcome));
		}, "speech-download");
		thread.setDaemon(true);
		thread.start();
		return download;
	}

	private SpeechDownload(DoubleConsumer progress) {
		this.progress = progress;
	}

	void cancel() {
		cancelled = true;
	}

	@Override
	public void progress(double fraction) {
		int percent = (int) (fraction * 100);
		if (percent != shown) {
			shown = percent;
			SwingUtilities.invokeLater(() -> progress.accept(fraction));
		}
	}

	@Override
	public boolean isCancelled() {
		return cancelled;
	}

	static long bytes(List<Download> parts) {
		long result = 0;
		for (Download part : parts) {
			result += part.bytes;
		}
		return result;
	}

	static String size(List<Download> parts) {
		return ToolStyle.size(bytes(parts));
	}

	/** What is downloaded, from whom and with which license */
	static String detailsHtml(List<Download> parts) {
		StringBuilder html = new StringBuilder("<html><table cellpadding='4'>");
		for (Download part : parts) {
			html.append("<tr><td><b>").append(part.name).append("</b></td><td>").append(ToolStyle.size(part.bytes)).append("</td><td>")
					.append(I18n.t("speech.license")).append(": ").append(part.license).append("<br>").append(part.source).append("</td></tr>");
		}
		return html.append("</table></html>").toString();
	}
}
