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
package gui.texteditor.commons.diskusage;

import java.awt.Color;
import java.io.IOException;
import java.nio.file.FileStore;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;

import gui.commons.frameutils.frame.arch.ToolStyle;
import net.miginfocom.swing.MigLayout;
import various.common.light.i18n.I18n;

/**
 * Used and free space of every disk, always on top of the window, read again every few seconds. It does not touch the scan: one
 * low priority thread asks the system for two numbers per disk (nothing is listed), and a disk that does not answer (a network
 * drive that went away) is skipped while its previous question is still open, so it never stops the others or the window.
 */
final class DriveSpaceBar extends JPanel {

	private static final long serialVersionUID = 1L;
	private static final int PERIOD_SECONDS = 5, ANSWER_SECONDS = 2;
	/** Not real disks: the system lists them among the mounts */
	private static final Set<String> VIRTUAL = new HashSet<String>(Arrays.asList("tmpfs", "devtmpfs", "proc", "sysfs", "cgroup",
			"cgroup2", "overlay", "squashfs", "devpts", "securityfs", "debugfs", "pstore", "bpf", "autofs", "mqueue", "hugetlbfs",
			"tracefs", "configfs", "fusectl", "efivarfs", "binfmt_misc", "ramfs", "rpc_pipefs", "nsfs"));

	/** One disk as the thread read it */
	static final class Disk {
		final String name;
		final long total, free;

		Disk(String name, long total, long free) {
			this.name = name;
			this.total = total;
			this.free = free;
		}
	}

	private final ScheduledExecutorService sampler = Executors.newSingleThreadScheduledExecutor(r -> daemon(r, "disk-space-sampler"));
	private final ExecutorService asking = Executors.newCachedThreadPool(r -> daemon(r, "disk-space-question"));
	/** Questions not answered yet, by disk: asked again only when the old one ended */
	private final Map<String, Future<Disk>> open = new HashMap<String, Future<Disk>>();
	private final Map<String, Meter> meters = new LinkedHashMap<String, Meter>();

	DriveSpaceBar() {
		super(new MigLayout("insets 4 12 4 12, gapx 22, gapy 2, wrap 8", "[]"));
		setToolTipText(I18n.t("diskusage.drive_tip"));
	}

	private static Thread daemon(Runnable r, String name) {
		Thread t = new Thread(r, name);
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		return t;
	}

	/** Disks shown now (test) */
	int diskCount() {
		return meters.size();
	}

	void start() {
		sampler.scheduleWithFixedDelay(this::sample, 0, PERIOD_SECONDS, TimeUnit.SECONDS);
	}

	void stop() {
		sampler.shutdownNow();
		asking.shutdownNow();
	}

	private void sample() {
		if (!isShowing() && isDisplayable()) {
			return; // minimized or hidden: nothing to show
		}
		List<Disk> disks = new ArrayList<Disk>();
		for (final Path[] spot : mounts()) {
			final String name = spot[1].toString();
			Future<Disk> question = open.get(name);
			if (question == null || question.isDone()) {
				question = asking.submit(() -> ask(spot[0], name));
				open.put(name, question);
			}
			try {
				Disk disk = question.get(ANSWER_SECONDS, TimeUnit.SECONDS);
				if (disk != null) {
					disks.add(disk);
				}
			} catch (Exception unavailable) {
				// not answering (or no media): left out this time, the others are shown
			}
		}
		SwingUtilities.invokeLater(() -> show(disks));
	}

	/** {where to ask, name to show} */
	private static List<Path[]> mounts() {
		List<Path[]> found = new ArrayList<Path[]>();
		boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
		if (windows) {
			for (Path root : FileSystems.getDefault().getRootDirectories()) {
				found.add(new Path[] { root, FileSystems.getDefault().getPath(root.toString().replaceAll("[\\\\/]+$", "")) });
			}
			return found;
		}
		Set<String> seen = new HashSet<String>();
		for (FileStore store : FileSystems.getDefault().getFileStores()) {
			String text = store.toString();
			int open = text.lastIndexOf('('), close = text.lastIndexOf(')');
			String mount = open >= 0 && close > open ? text.substring(open + 1, close) : text;
			if (!VIRTUAL.contains(store.type()) && mount.startsWith("/") && seen.add(mount)) {
				found.add(new Path[] { FileSystems.getDefault().getPath(mount), FileSystems.getDefault().getPath(mount) });
			}
		}
		return found;
	}

	private static Disk ask(Path where, String name) throws IOException {
		FileStore store = Files.getFileStore(where);
		long total = store.getTotalSpace();
		return total <= 0 ? null : new Disk(name, total, Math.min(total, store.getUsableSpace()));
	}

	private void show(List<Disk> disks) {
		boolean same = disks.size() == meters.size();
		for (Disk d : disks) {
			same &= meters.containsKey(d.name);
		}
		if (!same) {
			removeAll();
			meters.clear();
			for (Disk d : disks) {
				Meter meter = new Meter();
				meters.put(d.name, meter);
				add(meter);
			}
			revalidate();
		}
		for (Disk d : disks) {
			meters.get(d.name).set(d);
		}
		setVisible(!disks.isEmpty());
	}

	/** Name, free of total, and the bar of the space in use */
	private static final class Meter extends JPanel {
		private static final long serialVersionUID = 1L;
		private final JLabel text = new JLabel(" ");
		private final JProgressBar bar = new JProgressBar(0, 1000);

		Meter() {
			super(new MigLayout("insets 0, wrap 1, gapy 1", "[110lp:pref:300lp,grow,fill]"));
			text.setFont(ToolStyle.font(-1f, java.awt.Font.PLAIN));
			bar.setBorderPainted(false);
			add(text, "wmin 0");
			add(bar, "h 6!");
		}

		void set(Disk d) {
			double used = 1.0 - (double) d.free / d.total;
			bar.setValue((int) Math.round(used * 1000));
			// the fuller, the closer to red
			bar.setForeground(used >= 0.95 ? ToolStyle.RED : used >= 0.85 ? new Color(0xE0A030) : new Color(0x3C9D5A));
			text.setText(I18n.fmt("diskusage.drive_free", d.name, ToolStyle.size(d.free), ToolStyle.size(d.total)));
			text.setToolTipText(I18n.fmt("diskusage.drive_used", String.format("%.0f", used * 100)));
		}
	}
}
