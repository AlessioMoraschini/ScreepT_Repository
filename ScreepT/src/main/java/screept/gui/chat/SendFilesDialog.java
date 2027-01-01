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
package screept.gui.chat;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import gui.commons.imagestudio.DialogFit;
import gui.commons.imagestudio.ImageStudioPanel;
import net.miginfocom.swing.MigLayout;
import screept.crypter.link.LinkFiles;
import various.common.light.i18n.I18n;

/** Before the files leave: which ones, and for the pictures the size, the quality, the editor and what the camera wrote in them. */
final class SendFilesDialog {

	private final JDialog d;
	private final List<OutgoingFile> files = new ArrayList<OutgoingFile>();
	private final EmojiPicker.Memory memory;
	private final JPanel rows = new JPanel(new MigLayout("insets 0, wrap 1, gapy 6", "[grow, fill]"));
	private final JComboBox<String> size = new JComboBox<String>();
	private final JComboBox<String> quality = new JComboBox<String>();
	private final JCheckBox clean = new JCheckBox(I18n.t("chat.send_clean"));
	private final JPanel options = new JPanel(new MigLayout("insets 0, gap 10 6, hidemode 3", "[][grow, fill][][grow, fill]"));
	private final JLabel total = new JLabel(" ");
	private final JButton send;
	private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "chat-prepare");
		t.setDaemon(true);
		return t;
	});
	private volatile int asked;
	private boolean accepted;

	/** @return the files to send, as the user wants them; empty when he changed his mind */
	static List<OutgoingFile> ask(Window owner, String contact, List<File> chosen, EmojiPicker.Memory memory) {
		SendFilesDialog s = new SendFilesDialog(owner, contact, chosen, memory);
		DialogFit.apply(s.d, owner);
		s.d.setVisible(true);
		return s.accepted ? s.files : new ArrayList<OutgoingFile>();
	}

	SendFilesDialog(Window owner, String contact, List<File> chosen, EmojiPicker.Memory memory) {
		this.memory = memory;
		for (File f : chosen) {
			if (f.isFile()) {
				files.add(new OutgoingFile(f));
			}
		}
		d = new JDialog(owner, I18n.t("chat.send_files_title"), java.awt.Dialog.ModalityType.APPLICATION_MODAL);
		d.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
		for (String id : new String[] { "chat.send_original", "chat.send_large", "chat.send_medium", "chat.send_small" }) {
			size.addItem(I18n.t(id) + (size.getItemCount() == 0 ? "" : " (" + OutgoingFile.SIDES[size.getItemCount()] + " px)"));
		}
		for (int q : OutgoingFile.QUALITIES) {
			quality.addItem(q == 0 ? I18n.t("chat.send_original") : q + "%");
		}
		size.setSelectedIndex(remembered("photoSize"));
		quality.setSelectedIndex(remembered("photoQuality"));
		clean.setSelected(true); // every time: taken off for one file, it must not stay off for the next ones
		clean.setToolTipText(I18n.t("chat.send_clean_note"));
		size.addActionListener(e -> changed());
		quality.addActionListener(e -> changed());
		clean.addActionListener(e -> changed());
		options.add(new JLabel(I18n.t("chat.send_size")));
		options.add(size);
		options.add(new JLabel(I18n.t("chat.send_quality")));
		options.add(quality, "wrap");
		options.add(clean, "span 4, wrap");
		options.add(ChatParts.hint(I18n.t("chat.send_clean_note"), 440), "span 4");

		JPanel all = new JPanel(new MigLayout("insets 14, wrap 1, gapy 10, hidemode 3", "[grow, fill]"));
		all.add(ChatParts.wrapped(I18n.fmt("chat.send_files_text", ChatParts.plainHtml(contact)), 440));
		all.add(rows);
		all.add(options);
		all.add(total);
		send = ChatParts.primary("chat.send", () -> {
			accepted = true;
			memory.set("photoSize", String.valueOf(size.getSelectedIndex()));
			memory.set("photoQuality", String.valueOf(quality.getSelectedIndex()));
			d.dispose();
		});
		JPanel buttons = new JPanel(new MigLayout("insets 0, gap 8", "push[][]"));
		buttons.add(ChatParts.button("chat.cancel", d::dispose));
		buttons.add(send);
		all.add(buttons);
		d.setContentPane(all);
		d.getRootPane().setDefaultButton(send);
		d.addWindowListener(new java.awt.event.WindowAdapter() {
			@Override
			public void windowClosed(java.awt.event.WindowEvent e) {
				worker.shutdownNow();
			}
		});
		changed(); // the choices first: nothing is made without them
		showRows();
	}

	JDialog dialog() {
		return d;
	}

	List<OutgoingFile> files() {
		return files;
	}

	private int remembered(String name) {
		String v = memory.get(name);
		return v.matches("[0-3]") ? Integer.parseInt(v) : 0;
	}

	private void showRows() {
		rows.removeAll();
		boolean pictures = false;
		boolean others = false;
		for (final OutgoingFile f : files) {
			pictures |= f.kind == OutgoingFile.Kind.PICTURE;
			others |= f.kind == OutgoingFile.Kind.VIDEO || f.kind == OutgoingFile.Kind.PHOTO;
			JPanel row = new JPanel(new MigLayout("insets 0, gap 8", "[64!, center][grow, fill][][]", "[48!]"));
			final JLabel small = new JLabel(ChatStyle.icon(ChatStyle.Glyph.FILE, 24, ChatStyle.muted()));
			row.add(small);
			row.add(I18n.userContent(new JLabel(f.file.getName())), "wmin 80, wmax 300");
			if (f.kind == OutgoingFile.Kind.PICTURE) {
				row.add(ChatParts.button("chat.send_edit", () -> edit(f)));
				worker.execute(() -> thumb(f, small));
			} else {
				row.add(new JLabel(ChatStyle.size(f.file.length())));
			}
			JButton remove = new JButton();
			ChatParts.flat(remove, ChatStyle.Glyph.CLOSE, 14, ChatStyle.muted(), I18n.t("chat.send_remove"));
			remove.addActionListener(e -> {
				files.remove(f);
				if (files.isEmpty()) {
					d.dispose();
				} else {
					showRows();
					changed();
				}
			});
			row.add(remove);
			rows.add(row);
		}
		options.setVisible(pictures || others);
		size.setEnabled(pictures);
		quality.setEnabled(pictures);
		rows.revalidate();
		rows.repaint();
	}

	private void thumb(OutgoingFile f, final JLabel on) {
		try {
			BufferedImage image = ChatImages.decode(f.ready().data);
			if (image != null) {
				final ImageIcon icon = new ImageIcon(ChatImages.fit(image, 64, 48));
				SwingUtilities.invokeLater(() -> on.setIcon(icon));
			}
		} catch (java.io.IOException e) {
			// told when it is measured
		}
	}

	/** How big all will be: made for real, so that it is true, and what was made is what leaves */
	private void changed() {
		final int mine = ++asked;
		final List<OutgoingFile> now = new ArrayList<OutgoingFile>(files);
		final int side = OutgoingFile.SIDES[size.getSelectedIndex()];
		final int q = OutgoingFile.QUALITIES[quality.getSelectedIndex()];
		final boolean without = clean.isSelected();
		total.setForeground(ChatStyle.text());
		total.setText("...");
		for (OutgoingFile f : now) {
			f.choose(side, q, without); // at once: who presses Send without waiting gets what he sees
		}
		worker.execute(() -> {
			long before = 0;
			long after = 0;
			String problem = null;
			for (OutgoingFile f : now) {
				if (mine != asked) {
					return;
				}
				before += f.file.length();
				if (f.kind == OutgoingFile.Kind.OTHER || f.kind == OutgoingFile.Kind.VIDEO && f.file.length() > LinkFiles.MAX_FILE_BYTES) {
					after += f.file.length();
					problem = f.file.length() > LinkFiles.MAX_FILE_BYTES ? I18n.fmt("chat.file_too_big", f.file.getName()) : problem;
					continue;
				}
				try {
					long n = f.ready().data.length;
					after += n;
					problem = n > LinkFiles.MAX_FILE_BYTES ? I18n.fmt("chat.file_too_big", f.file.getName()) : problem;
				} catch (OutgoingFile.NotCleaned e) {
					problem = I18n.fmt("chat.send_not_cleaned", f.file.getName());
				} catch (java.io.IOException e) {
					problem = f.file.getName() + ": " + e.getMessage();
				}
			}
			final String text = problem != null ? problem : before == after ? ChatStyle.size(after) : ChatStyle.size(before) + "  \u2192  " + ChatStyle.size(after);
			final boolean wrong = problem != null;
			SwingUtilities.invokeLater(() -> {
				if (mine == asked) {
					total.setForeground(wrong ? NoticeBar.colorOf(NoticeBar.Level.WARN) : ChatStyle.text());
					total.setText(ChatParts.wrap(ChatParts.plainHtml(text), 440));
				}
			});
		});
	}

	/** The whole Image Studio on that picture; the file on the disk is not touched */
	private void edit(OutgoingFile f) {
		editor(f).setVisible(true);
	}

	JDialog editor(final OutgoingFile f) {
		final ImageStudioPanel studio = new ImageStudioPanel(f.file);
		final JDialog e = new JDialog(d, f.file.getName(), true);
		e.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
		JPanel buttons = new JPanel(new MigLayout("insets 8, gap 8", "push[][]"));
		buttons.add(ChatParts.button("chat.cancel", e::dispose));
		buttons.add(ChatParts.primary("chat.send_use", () -> {
			if (studio.isModified()) {
				BufferedImage result = studio.currentResult();
				if (result == null) {
					return; // still loading
				}
				f.edited(result);
				changed();
				showRows();
			}
			e.dispose();
		}));
		JPanel all = new JPanel(new BorderLayout());
		all.add(studio, BorderLayout.CENTER);
		all.add(buttons, BorderLayout.SOUTH);
		e.setContentPane(all);
		java.awt.Rectangle screen = d.getGraphicsConfiguration().getBounds();
		e.setSize(new Dimension(Math.min(1200, screen.width * 9 / 10), Math.min(800, screen.height * 85 / 100)));
		e.setLocationRelativeTo(d);
		e.addWindowListener(new java.awt.event.WindowAdapter() {
			@Override
			public void windowClosed(java.awt.event.WindowEvent x) {
				studio.dispose();
			}
		});
		return e;
	}
}
