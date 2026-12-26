/**
 *  Copyright (C) 2019-2026 AM-Design-Development - (Alessio Moraschini)
 *  Licensed under the Apache License, Version 2.0
 */
package screept.gui.panels.crypter;

import java.util.Arrays;

import javax.swing.JPasswordField;

import various.common.light.gui.dialogs.msg.JOptionHelper;
import various.common.light.i18n.I18n;
import various.common.light.om.SecurityLevel;

/**
 * Question asked before encrypting with a weak password. It judges like the line under the controls ({@link SecurityBadge}):
 * the length counts more than the kinds of characters, so a long phrase is fine.
 */
public final class PasswordCheck {

	private PasswordCheck() {
	}

	/** @return true when the password can be used: strong enough for the level chosen in the options, or accepted by the user */
	public static boolean accept(SecurityLevel level, JPasswordField field, JOptionHelper dialogs) {
		char[] password = field.getPassword();
		boolean weak = isWeak(level, password);
		Arrays.fill(password, '\0'); // never leave copies of the password around
		return !weak || dialogs.yesOrNo(I18n.t("crypter.password_weak_question"), I18n.t("crypter.password_weak_title"));
	}

	/** An empty password is not weak, it is missing: who encrypts asks for it */
	static boolean isWeak(SecurityLevel level, char[] password) {
		if (level == SecurityLevel.NO_CHECK || password.length == 0) {
			return false;
		}
		return SecurityBadge.estimateBits(password) < (level == SecurityLevel.MAX ? SecurityBadge.GOOD_BITS : SecurityBadge.FAIR_BITS);
	}
}
