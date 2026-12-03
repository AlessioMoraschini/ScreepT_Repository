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
 *	 http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the
 * License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND,
 * either express or implied. See the License for the specific language governing permissions
 * and limitations under the License.
 */
package gui.texteditor.commons.logsearch;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import gui.commons.frameutils.frame.arch.ToolIcons;
import gui.commons.frameutils.frame.arch.ToolStyle;
import various.common.light.i18n.I18n;

/**
 * Speed monitor of Search in files, the same one of LogSearch: finished searches are recorded (numbers only, never the text
 * nor the paths), a chip shows the last one and opens the window with the statistics and the HTML report.
 */
public final class SearchMonitor {

	/** How the files were searched (more or less work per byte) */
	public static final int METHOD_BYTES = SearchStats.MODE_BYTES, METHOD_PREFILTER = SearchStats.MODE_PREFILTER, METHOD_DECODE = SearchStats.MODE_DECODE;

	private SearchMonitor() {
	}

	/**
	 * Records a finished Search in files (not the stopped or cut ones: their speed would mean nothing).
	 * @param terminal true when it ran from the command line in a terminal of ScreepT
	 */
	public static void recordFileSearch(long nanos, long bytes, long files, long matchingLines, int method, int threads,
			boolean regex, boolean matchCase, boolean wholeWord, boolean terminal) {
		int kind = (regex ? SearchStats.KIND_REGEX : SearchStats.KIND_TEXT) | (matchCase ? SearchStats.KIND_CASE : 0)
				| (wholeWord ? SearchStats.KIND_WORD : 0) | (terminal ? SearchStats.KIND_TERMINAL : 0);
		SearchStats.record(new SearchStats.Sample(SearchStats.Source.FILES, System.currentTimeMillis(), nanos, bytes, files,
				(int) Math.min(Integer.MAX_VALUE, Math.max(0, matchingLines)), method, threads, kind));
	}

	/** Opens the statistics of Search in files ({@code disk}: a searched file or folder, only to describe its disk) */
	public static void showFileSearchStats(Window owner, File disk) {
		SearchPerformanceDialog.show(frameOf(owner), disk, SearchStats.Source.FILES);
	}

	/** Chip with the speed of the last Search in files; a click opens the statistics */
	public static JLabel fileSearchChip(Supplier<File> disk) {
		return new SpeedChip(SearchStats.Source.FILES, disk);
	}

	private static JFrame frameOf(Window window) {
		for (Window w = window; w != null; w = w.getOwner()) {
			if (w instanceof JFrame) {
				return (JFrame) w;
			}
		}
		return null;
	}

	/** Gauge icon colored by speed tier, speed and time of the last search and the average of the same kind; listens only while shown */
	static final class SpeedChip extends JLabel {
		private static final long serialVersionUID = 1L;
		private final SearchStats.Source source;
		private final Runnable listener = this::update;

		SpeedChip(SearchStats.Source source, final Supplier<File> disk) {
			this.source = source;
			setFont(getFont().deriveFont(Font.PLAIN, 12f));
			setIconTextGap(5);
			setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			addMouseListener(new MouseAdapter() {
				@Override
				public void mouseClicked(MouseEvent e) {
					Window window = SwingUtilities.getWindowAncestor(SpeedChip.this);
					SearchPerformanceDialog.show(frameOf(window), disk != null ? disk.get() : null, SpeedChip.this.source,
							window != null && window.isAlwaysOnTop());
				}
			});
			update();
		}

		@Override
		public void addNotify() {
			super.addNotify();
			SearchStats.addListener(listener);
			update();
		}

		@Override
		public void removeNotify() {
			SearchStats.removeListener(listener);
			super.removeNotify();
		}

		void update() {
			try {
				SearchStats.Sample last = SearchStats.last(source);
				int tier = last == null ? SearchStats.TIER_NONE : last.tier();
				Color color = tier < 0 ? ToolStyle.muted() : SearchPerformanceDialog.tierColor(tier);
				setForeground(ToolStyle.muted());
				setIcon(ToolIcons.of(ToolIcons.Kind.GAUGE, 16, color));
				if (last == null) {
					setText(I18n.t("fsearch.perf_chip_stats"));
					setToolTipText(I18n.t("log.perf_chip_none"));
					return;
				}
				List<SearchStats.Sample> same = SearchStats.filter(SearchStats.snapshot(source), last.kind);
				SearchStats.Summary avg = SearchStats.summarize(same);
				String shown = last.speed() >= 0 ? SearchStats.formatSpeed(last.speed()) + "  ·  " + SearchStats.formatDuration(last.seconds())
						: SearchStats.formatDuration(last.seconds());
				if (avg.average >= 0 && same.size() > 1) {
					shown += "   " + I18n.fmt("log.perf_chip_avg", SearchStats.formatSpeed(avg.average), SearchStats.formatDuration(avg.averageSeconds));
				}
				setText(shown);
				setToolTipText(I18n.fmt("log.perf_chip_tip", SearchStats.kindName(last.kind, false), same.size(), SearchStats.formatDuration(last.seconds()),
						ToolStyle.size(last.bytes), SearchStats.formatSpeed(last.speed())));
			} catch (Throwable e) {
				setText(" ");
			}
		}
	}
}
