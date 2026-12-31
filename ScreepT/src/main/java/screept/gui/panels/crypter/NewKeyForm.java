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

import java.util.Arrays;
import java.util.Set;

import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import net.miginfocom.swing.MigLayout;
import screept.crypter.engine.Identity;
import screept.crypter.engine.Identity.PasswordNeed;
import various.common.light.gui.PasswordPicker;
import various.common.light.i18n.I18n;

/** The password of a new private key: what it must have and how strong it is, told while it is typed, and that nobody can recover it */
final class NewKeyForm extends JPanel {

	private static final long serialVersionUID = 1L;
	private static final int WIDTH = 400;

	private final JPasswordField first = new JPasswordField(24);
	private final JPasswordField again = new JPasswordField(24);
	private final JLabel strength = new JLabel();
	private final JLabel needs = new JLabel();
	private final JCheckBox saved = new JCheckBox(I18n.t("keys.saved"));
	private final JLabel problem = new JLabel(" ");

	NewKeyForm() {
		super(new MigLayout("insets 0, wrap 2", "[][grow, fill]"));
		first.setName("keys.password");
		again.setName("keys.again");
		saved.setName("keys.saved");
		PasswordPicker.install(first);
		PasswordPicker.install(again);
		add(new JLabel(SecurityBadge.amber(I18n.t("keys.no_recovery"), WIDTH)), "span 2, gapbottom 8");
		add(new JLabel("Password of the private key"));
		add(first);
		add(new JLabel("Again"));
		add(again);
		add(strength, "span 2, gaptop 6");
		add(needs, "span 2");
		add(saved, "span 2, gaptop 8");
		add(problem, "span 2");
		DocumentListener typed = new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				refresh();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				refresh();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				refresh();
			}
		};
		first.getDocument().addDocumentListener(typed);
		again.getDocument().addDocumentListener(typed);
		refresh();
	}

	private void refresh() {
		problem.setText(" ");
		char[] pw = first.getPassword();
		strength.setText(SecurityBadge.passwordLine(pw, WIDTH));
		Set<PasswordNeed> missing = Identity.missing(pw);
		Arrays.fill(pw, '\0');
		StringBuilder list = new StringBuilder();
		for (PasswordNeed need : PasswordNeed.values()) {
			String text = need == PasswordNeed.LENGTH ? I18n.fmt("keys.need_length", Identity.MIN_PASSWORD) : I18n.t("keys.need_" + need.name().toLowerCase(java.util.Locale.ROOT));
			list.append(list.length() == 0 ? "" : " &nbsp; ").append(SecurityBadge.check(!missing.contains(need), text));
		}
		needs.setText("<html><body style='width:" + WIDTH + "px'>" + list + "</body></html>");
	}

	/** @return false when something is missing: it is told in the form */
	boolean accepted() {
		char[] a = first.getPassword();
		char[] b = again.getPassword();
		String wrong = !Identity.missing(a).isEmpty() ? "keys.weak" : !Arrays.equals(a, b) ? "keys.differ" : !saved.isSelected() ? "keys.save_first" : null;
		Arrays.fill(a, '\0');
		Arrays.fill(b, '\0');
		problem.setText(wrong == null ? " " : SecurityBadge.red(I18n.t(wrong), WIDTH));
		return wrong == null;
	}

	char[] password() {
		return first.getPassword();
	}

	void clear() {
		first.setText("");
		again.setText("");
	}
}
