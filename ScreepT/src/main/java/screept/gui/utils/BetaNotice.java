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
package screept.gui.utils;

import various.common.light.i18n.I18n;
import java.awt.Component;

import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.BoxLayout;

import initializer.configs.impl.INItializer;

/**
 * The disclaimer of the parts made of cryptography, the Crypter and the secure chat: beta, not verified by independent third parties,
 * no warranty. Shown before they are used, once for each start of ScreepT, until the user ticks "Don't show this again"
 * (saved in the configuration file, GENERIC_OPTIONS). The keys are new since 0.9.129: who had hidden the older, shorter text sees this one once.
 */
public enum BetaNotice {

	CRYPTER("crypterBetaNotice2Hidden", "beta.crypter_title", "beta.crypter_text"),
	CHAT("chatBetaNotice2Hidden", "beta.chat_title", "beta.chat_text");

	private final String key;
	private final String title;
	private final String text;
	private boolean accepted;

	BetaNotice(String key, String title, String text) {
		this.key = key;
		this.title = title;
		this.text = text;
	}

	public boolean isHidden(INItializer config) {
		try {
			return config != null && "true".equalsIgnoreCase(config.getIniFile().get(INItializer.GEN_OPT, key));
		} catch (RuntimeException e) {
			return false;
		}
	}

	/** Title and text, for who shows them elsewhere */
	public String html() {
		return "<html><body style='width:430px'>" + I18n.t(text) + "<br><br>" + I18n.t("beta.no_warranty") + "</body></html>";
	}

	/** @return true if the user has accepted, now or before; false if the notice was closed without accepting */
	public boolean accept(Component parent, INItializer config) {
		if (accepted || isHidden(config)) {
			return true;
		}
		JLabel label = new JLabel(html());
		JCheckBox dontShow = new JCheckBox(I18n.t("crypter.don_t_show_this_again"));
		JPanel content = new JPanel();
		content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
		content.setOpaque(false);
		label.setAlignmentX(Component.LEFT_ALIGNMENT);
		dontShow.setAlignmentX(Component.LEFT_ALIGNMENT);
		content.add(label);
		content.add(javax.swing.Box.createVerticalStrut(14));
		content.add(dontShow);

		String ok = I18n.t("crypter.ok_i_understand");
		accepted = JOptionPane.showOptionDialog(parent, content, I18n.t(title), JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null,
				new Object[] { ok }, ok) == 0;
		if (accepted && dontShow.isSelected() && config != null) {
			config.writeSingleValue(INItializer.GEN_OPT, key, "true");
		}
		return accepted;
	}
}
