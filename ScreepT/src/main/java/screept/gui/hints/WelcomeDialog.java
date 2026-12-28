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
package screept.gui.hints;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Window;
import java.awt.event.KeyEvent;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;

import com.formdev.flatlaf.util.UIScale;

import gui.commons.frameutils.frame.arch.ToolStyle;
import gui.commons.imagestudio.DialogFit;
import various.common.light.i18n.I18n;

/** The first thing a new user sees: the best features one at a time, the guide, or straight to work */
@SuppressWarnings("serial")
public final class WelcomeDialog extends JDialog {

	public enum Choice {
		FEATURES, GUIDE, NOTHING
	}

	private Choice choice = Choice.NOTHING;

	private WelcomeDialog(Window owner, String userName) {
		super(owner, I18n.t("app.first_welcome_title"), ModalityType.APPLICATION_MODAL);
		setDefaultCloseOperation(DISPOSE_ON_CLOSE);

		JPanel banner = new JPanel(new BorderLayout()) {
			@Override
			protected void paintComponent(Graphics g0) {
				Graphics2D g = HintView.smooth(g0);
				g.setPaint(HintView.gradient(getWidth(), getHeight()));
				g.fillRect(0, 0, getWidth(), getHeight());
				g.setColor(new Color(255, 255, 255, 18));
				int size = getHeight() * 2;
				g.fillOval(getWidth() - size * 2 / 3, -size / 3, size, size);
				g.fillOval(getWidth() - size / 3, getHeight() / 5, size, size);
				g.dispose();
			}
		};
		banner.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(24), UIScale.scale(26), UIScale.scale(22), UIScale.scale(26)));
		JLabel title = new JLabel(I18n.t("app.first_welcome_title"));
		title.putClientProperty("html.disable", Boolean.TRUE);
		title.setFont(ToolStyle.font(12, Font.BOLD));
		title.setForeground(Color.WHITE);
		banner.add(title, BorderLayout.CENTER);

		String name = userName == null ? "" : userName.replace("&", "&amp;").replace("<", "&lt;");
		JLabel text = new JLabel("<html><body style='width:400px'>" + I18n.fmt("hints.welcome", name).replace("\n", "<br>") + "</body></html>");
		text.setFont(ToolStyle.font(1.5f, Font.PLAIN));
		text.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(20), UIScale.scale(26), UIScale.scale(8), UIScale.scale(26)));

		JButton features = HintView.pill(I18n.t("hints.tour"), () -> close(Choice.FEATURES));
		JButton guide = new JButton(I18n.t("hints.open_guide"));
		guide.addActionListener(e -> close(Choice.GUIDE));
		JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, UIScale.scale(10), 0));
		left.add(features);
		left.add(guide);
		JButton later = HintCard.flat(I18n.t("hints.later"), () -> close(Choice.NOTHING));
		later.setFont(ToolStyle.font(0, Font.PLAIN));
		later.setFocusable(true);
		JPanel buttons = new JPanel(new BorderLayout(UIScale.scale(20), 0));
		buttons.setBorder(BorderFactory.createEmptyBorder(UIScale.scale(12), UIScale.scale(16), UIScale.scale(18), UIScale.scale(20)));
		buttons.add(left, BorderLayout.WEST);
		buttons.add(later, BorderLayout.EAST);

		JPanel content = new JPanel(new BorderLayout());
		content.add(banner, BorderLayout.NORTH);
		content.add(text, BorderLayout.CENTER);
		content.add(buttons, BorderLayout.SOUTH);
		setContentPane(content);
		getRootPane().setDefaultButton(features);
		ToolStyle.bindKey(this, KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close", this::dispose);
		banner.setPreferredSize(new Dimension(banner.getPreferredSize().width, banner.getPreferredSize().height + UIScale.scale(10)));
		DialogFit.apply(this, owner);
		features.requestFocusInWindow();
	}

	private void close(Choice made) {
		choice = made;
		dispose();
	}

	/** On the EDT; returns when the window is closed */
	public static Choice ask(Window owner, String userName) {
		WelcomeDialog dialog = new WelcomeDialog(owner, userName);
		dialog.setVisible(true);
		return dialog.choice;
	}
}
