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
package screept.gui.panels.crypter;

import java.util.List;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSeparator;

import gui.commons.frameutils.frame.arch.ToolStyle;
import gui.commons.panel.WrapRowLayout;
import net.miginfocom.swing.MigLayout;
import various.common.light.i18n.I18n;

/** Section titles and requirement pills of the Crypter; colors are the ones of the look and feel in use */
public final class CrypterUi {

	private CrypterUi() {
	}

	/** The name of a section, followed by a rule up to the end of the line */
	public static JComponent sectionTitle(String text) {
		JPanel title = new JPanel(new MigLayout("insets 0, gapx 10", "[][grow,fill]"));
		title.setOpaque(false);
		JLabel label = new JLabel(text);
		label.setFont(ToolStyle.font(2f, java.awt.Font.BOLD));
		title.add(label);
		title.add(new JSeparator(), "aligny center, wmin 0");
		return title;
	}

	/** Like {@link #sectionTitle}, mirrored: the rule first and the name aligned to the right */
	public static JComponent sectionTitleRight(String text) {
		JPanel title = new JPanel(new MigLayout("insets 0, gapx 10", "[grow,fill][]"));
		title.setOpaque(false);
		JLabel label = new JLabel(text, javax.swing.SwingConstants.RIGHT);
		label.setFont(ToolStyle.font(2f, java.awt.Font.BOLD));
		title.add(new JSeparator(), "aligny center, wmin 0");
		title.add(label);
		return title;
	}

	/** A row of pills that wraps when the window is narrow */
	public static JPanel pills(boolean alignRight) {
		JPanel pills = new JPanel(new WrapRowLayout(4, 3, alignRight));
		pills.setOpaque(false);
		return pills;
	}

	/** "Ready", or what is missing first, then what is there and what is not needed */
	public static void show(JPanel pills, List<CrypterChecklist.Item> items) {
		pills.removeAll();
		boolean ready = true;
		for (CrypterChecklist.Item item : items) {
			if (item.isMissing()) {
				ready = false;
				pill(pills, "\u2717 " + item.text, ToolStyle.ORANGE);
			}
		}
		if (ready) {
			pill(pills, "\u2713 " + I18n.t("crypter.ready"), ToolStyle.GREEN);
		}
		for (CrypterChecklist.Item item : items) {
			if (item.isOk()) {
				pill(pills, "\u2713 " + item.text, null).setForeground(ToolStyle.isDark() ? new java.awt.Color(0x6BD96B) : new java.awt.Color(0x1F7A3D));
			}
		}
		for (CrypterChecklist.Item item : items) {
			if (!item.isMissing() && !item.isOk()) {
				pill(pills, item.text, null);
			}
		}
		pills.revalidate();
		pills.repaint();
	}

	private static JLabel pill(JPanel pills, String text, java.awt.Color color) {
		ToolStyle.Badge badge = ToolStyle.badge();
		badge.setStatus(text, null, color);
		badge.setFont(ToolStyle.font(0f, color != null ? java.awt.Font.BOLD : java.awt.Font.PLAIN)); // only what stands out is bold
		badge.setToolTipText(text);
		pills.add(badge);
		return badge;
	}
}
