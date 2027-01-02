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
package screept.gui.frames;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.geom.Path2D;
import java.io.File;
import java.util.List;
import java.util.concurrent.ExecutionException;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import gui.commons.imagestudio.DialogFit;
import updater.signing.AppIntegrity;
import updater.signing.AppIntegrity.Report;
import updater.signing.AppIntegrity.Status;
import various.common.light.i18n.I18n;

/** Help > "Is this copy authentic?": checks the program files against the list signed by the author */
public final class AuthenticityDialog extends JDialog {

	private static final long serialVersionUID = 1L;

	private static AuthenticityDialog opened;

	private final JLabel headline = new JLabel(I18n.t("auth.checking"));
	private final JTextArea details = new JTextArea(9, 46);
	private final Shield shield = new Shield();

	public static void open(Component parent) {
		if (opened != null && opened.isDisplayable()) {
			opened.toFront();
			return;
		}
		AuthenticityDialog dialog = opened = new AuthenticityDialog(parent == null ? null : parent instanceof Window ? (Window) parent : SwingUtilities.getWindowAncestor(parent));
		// the program runs from its Application folder: the class path is relative to it
		dialog.check(new File("").getAbsoluteFile());
		dialog.setVisible(true);
	}

	private AuthenticityDialog(Window owner) {
		super(owner, I18n.t("auth.title"), Dialog.ModalityType.MODELESS);
		setName("AuthenticityDialog");
		setDefaultCloseOperation(DISPOSE_ON_CLOSE);
		JPanel root = new JPanel(new BorderLayout(0, 12));
		root.setBorder(BorderFactory.createEmptyBorder(18, 20, 12, 20));
		headline.setIcon(shield);
		headline.setIconTextGap(14);
		headline.setFont(headline.getFont().deriveFont(Font.BOLD, 17f));
		root.add(headline, BorderLayout.NORTH);
		details.setEditable(false);
		details.setLineWrap(true);
		details.setWrapStyleWord(true);
		details.setOpaque(false);
		JScrollPane scroll = new JScrollPane(details);
		scroll.setBorder(null);
		scroll.setOpaque(false);
		scroll.getViewport().setOpaque(false);
		root.add(scroll, BorderLayout.CENTER);
		JButton close = new JButton(I18n.t("auth.close"));
		close.addActionListener(e -> dispose());
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
		buttons.add(close);
		root.add(buttons, BorderLayout.SOUTH);
		setContentPane(root);
		DialogFit.apply(this, owner, 540, 340);
	}

	private void check(final File appDir) {
		new SwingWorker<Report, Void>() {
			@Override
			protected Report doInBackground() throws Exception {
				return AppIntegrity.verify(appDir);
			}

			@Override
			protected void done() {
				try {
					show(get());
				} catch (ExecutionException e) {
					headline.setText(I18n.t("auth.error"));
					details.setText(String.valueOf(e.getCause()));
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			}
		}.execute();
	}

	private void show(Report report) {
		shield.status = report.status;
		StringBuilder text = new StringBuilder();
		switch (report.status) {
		case AUTHENTIC:
			headline.setText(I18n.t("auth.authentic"));
			text.append(I18n.fmt("auth.authentic_detail", report.version, report.files));
			if (!report.unchecked.isEmpty()) {
				text.append("\n\n");
				list(text, "auth.unchecked", report.unchecked);
			}
			break;
		case UNSIGNED:
			headline.setText(I18n.t("auth.unsigned"));
			text.append(I18n.t("auth.unsigned_detail"));
			break;
		case BAD_SIGNATURE:
			headline.setText(I18n.t("auth.bad_signature"));
			text.append(I18n.t("auth.bad_signature_detail"));
			break;
		default:
			headline.setText(I18n.t("auth.altered"));
			list(text, "auth.modified", report.modified);
			list(text, "auth.missing", report.missing);
			list(text, "auth.added", report.added);
			list(text, "auth.unchecked", report.unchecked);
		}
		text.append("\n\n").append(I18n.t("auth.limits"));
		details.setText(text.toString());
		details.setCaretPosition(0);
		repaint();
	}

	private static void list(StringBuilder text, String id, List<String> files) {
		if (!files.isEmpty()) {
			text.append(I18n.t(id)).append('\n');
			for (String file : files) {
				text.append("   ").append(file).append('\n');
			}
		}
	}

	/** Green with a check, grey with a question mark, red with a cross */
	private static final class Shield implements Icon {
		Status status;

		@Override
		public int getIconWidth() {
			return 56;
		}

		@Override
		public int getIconHeight() {
			return 62;
		}

		@Override
		public void paintIcon(Component c, Graphics g0, int x, int y) {
			Graphics2D g = (Graphics2D) g0.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.translate(x, y);
			Path2D shape = new Path2D.Double();
			shape.moveTo(28, 1);
			shape.lineTo(53, 10);
			shape.curveTo(54, 37, 46, 52, 28, 61);
			shape.curveTo(10, 52, 2, 37, 3, 10);
			shape.closePath();
			boolean ok = status == Status.AUTHENTIC;
			boolean bad = status == Status.ALTERED || status == Status.BAD_SIGNATURE;
			g.setColor(ok ? new Color(46, 160, 67) : bad ? new Color(207, 62, 54) : new Color(125, 133, 144));
			g.fill(shape);
			g.setColor(Color.WHITE);
			g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			if (ok) {
				g.drawPolyline(new int[] { 17, 25, 40 }, new int[] { 30, 39, 22 }, 3);
			} else if (bad) {
				g.drawLine(19, 20, 37, 38);
				g.drawLine(37, 20, 19, 38);
			} else {
				g.setFont(c.getFont().deriveFont(Font.BOLD, 32f));
				g.drawString("?", 28 - g.getFontMetrics().stringWidth("?") / 2, 42);
			}
			g.dispose();
		}
	}
}
