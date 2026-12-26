/**
 *  Copyright (C) 2019-2026 AM-Design-Development - (Alessio Moraschini)
 *  Licensed under the Apache License, Version 2.0
 */
package screept.gui.panels.crypter;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import various.common.light.om.SecurityLevel;

public class PasswordCheckTest {

	private static boolean weak(SecurityLevel level, String password) {
		return PasswordCheck.isWeak(level, password.toCharArray());
	}

	@Test
	public void aLongPhraseIsAccepted() {
		assertFalse(weak(SecurityLevel.MID, "una frase lunga e sicura"));
		assertFalse(weak(SecurityLevel.MAX, "una frase lunga e sicura"));
	}

	@Test
	public void aFamousPasswordIsWeakWithAnyKindOfCharacters() {
		assertTrue(weak(SecurityLevel.MID, "Password1234"));
		assertTrue(weak(SecurityLevel.MID, "Qwerty!1"));
		assertTrue(weak(SecurityLevel.MID, "aaaaaaaaaaaaaaaaaaaa"));
	}

	@Test
	public void theStrictLevelAsksForMore() {
		assertFalse(weak(SecurityLevel.MID, "kT7mvQ2xLp9w"));
		assertTrue(weak(SecurityLevel.MAX, "kT7mvQ2xLp9w"));
	}

	@Test
	public void noQuestionWithoutCheckOrPassword() {
		assertFalse(weak(SecurityLevel.NO_CHECK, "a"));
		assertFalse(weak(SecurityLevel.MAX, ""));
	}
}
