/**
 *  Copyright (C) 2019-2026 AM-Design-Development - (Alessio Moraschini)
 *  Licensed under the Apache License, Version 2.0
 */
package screept.gui.panels.crypter;

import java.awt.Color;

import javax.swing.JPasswordField;

import gui.commons.guistyle.laf.DarkColorAdapter;
import various.common.light.i18n.I18n;

/**
 * State of the password as a soft tint of the field, with its own text colour for each theme, so that what is typed stays
 * readable: nothing while empty, amber while short, green from 12 characters.
 */
public final class PasswordTint {

	private PasswordTint() {
	}

	public static void apply(JPasswordField field, boolean dark) {
		// the length from the document: getPassword() would leave a copy of the password in memory at every check
		int n = field.getDocument().getLength();
		field.putClientProperty(DarkColorAdapter.EXCLUDE_PROPERTY, Boolean.TRUE);
		Color back;
		String tip;
		if (n == 0) {
			back = dark ? new Color(0x1E1F22) : Color.WHITE;
			tip = I18n.t("crypter.password_is_empty_fill_password_text");
		} else if (n < 12) {
			back = dark ? new Color(0x4A3A12) : new Color(0xFFF0C2);
			tip = "A longer password is much safer: 12 characters or more. The whole password is used.";
		} else {
			back = dark ? new Color(0x1E4429) : new Color(0xD9F2DC);
			tip = "Good length: the whole password is used (the old Legacy modes use only the first 16 characters).";
		}
		Color text = dark ? new Color(0xF2F2F2) : new Color(0x1E1F22);
		field.setBackground(back);
		field.setForeground(text);
		field.setCaretColor(text);
		field.setToolTipText(tip);
	}
}
