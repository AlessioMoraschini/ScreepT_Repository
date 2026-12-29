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

import gui.commons.frameutils.frame.arch.ToolStyle;
import gui.commons.utils.PasswordStrength;
import various.common.light.i18n.I18n;
import javax.swing.JLabel;

import screept.crypter.engine.CryptoProfile;
import screept.crypter.engine.SecurityRating;

/**
 * One line under the crypter controls that tells, in plain words, how the current choice protects the data and how
 * good the password is. It only looks at the length and character classes of the password (never stores it as text).
 */
public final class SecurityBadge extends JLabel {

	/** Bits of a fair password, of a good and of a strong one: below the first it is weak */
	static final int FAIR_BITS = 40;
	static final int GOOD_BITS = 60;
	static final int STRONG_BITS = 80;

	private static final long serialVersionUID = 1L;
	private static final String GREEN = "#6bd96b";
	private static final String AMBER = "#ffb347";
	private static final String RED = "#ff7a6b";
	private static final String GREY = "#a0a8b0";

	private String last = "";

	public SecurityBadge() {
		setFont(getFont().deriveFont(13f));
	}

	/**
	 * @param profile  null for the legacy modes
	 * @param password null if the mode uses none
	 * @param keyImageMissing true if the selected protection needs a key image that has not been chosen yet
	 */
	public void refresh(CryptoProfile profile, char[] password, boolean keyImageMissing) {
		refresh(profile, password, keyImageMissing, null);
	}

	/** @param rating the 1 to 10 rating of the choice, shown first with the limit that the password gives (null: not shown) */
	public void refresh(CryptoProfile profile, char[] password, boolean keyImageMissing, SecurityRating rating) {
		String text = "";
		if (rating != null) {
			int bits = password == null || password.length == 0 ? -1 : estimateBits(password);
			int limited = rating.limitedBy(bits);
			text = scorePart(rating, limited) + "<br>";
		}
		if (profile == null) {
			text += line(AMBER, "Legacy mode", password != null ? "no tampering detection and the password counts only up to 16 characters. Prefer a Secure mode." : "no tampering detection. Prefer a Secure mode.");
		} else {
			text += line(GREEN, "Protected", I18n.fmt("{0}: wrong passwords and any change to the file are detected.", profile.describe()));
		}
		// one line for each thing: protection, password, key image
		text += (password == null ? "" : "<br>" + passwordPart(password)) + (keyImageMissing ? "<br>" + line(AMBER, "Key image", "choose it to continue.") : "");
		text = forTheme(text);
		if (!text.equals(last)) {
			last = text;
			setText("<html>" + text + "</html>");
		}
	}

	/** The colors here are for dark backgrounds */
	private static String forTheme(String text) {
		return ToolStyle.isDark() ? text : text.replace(GREEN, "#1f7a3d").replace(AMBER, "#9a5b00").replace(RED, "#b3261e").replace(GREY, "#5f6670");
	}

	private static String page(String text, int width) {
		return "<html><body style='width:" + width + "px'>" + forTheme(text) + "</body></html>";
	}

	/** Only the line about the password, for who chooses a new one */
	static String passwordLine(char[] password, int width) {
		return page(passwordPart(password), width);
	}

	static String amber(String text, int width) {
		return page("<span style='color:" + AMBER + "'>" + text + "</span>", width);
	}

	static String red(String text, int width) {
		return page("<span style='color:" + RED + "'>" + text + "</span>", width);
	}

	/** One thing asked for, done or not yet */
	static String check(boolean done, String text) {
		return forTheme("<span style='color:" + (done ? GREEN : GREY) + "'>" + (done ? "&#10003; " : "&#9675; ") + text + "</span>");
	}

	/** "Security 8/10", ten squares and, when the password is the weak point, what it allows */
	private static String scorePart(SecurityRating rating, int limited) {
		String color = CrypterScore.hex(CrypterScore.color(limited));
		StringBuilder squares = new StringBuilder();
		for (int i = 0; i < SecurityRating.MAX; i++) {
			squares.append(i < limited ? "<span style='color:" + color + "'>&#9632;</span>" : "<span style='color:" + GREY + "'>&#9633;</span>");
		}
		String head = "<b style='color:" + CrypterScore.hex(CrypterScore.color(rating.score)) + "'>" + I18n.fmt("crypter.score_title", rating.score) + "</b>";
		String limit = limited < rating.score ? " <b style='color:" + color + "'>" + I18n.fmt("crypter.score_limited", limited) + "</b>" : "";
		return head + " " + squares + limit;
	}

	private static String passwordPart(char[] password) {
		if (password == null || password.length == 0) {
			return line(GREY, "Password", "not entered yet.");
		}
		int bits = estimateBits(password);
		// the joke of the level, the same of the Password Generator
		String joke = I18n.tr(PasswordStrength.levelFor(bits).getTitle());
		if (bits < FAIR_BITS) {
			return line(RED, "Password weak", joke + ": " + I18n.tr("use a longer one, with different kinds of characters."));
		} else if (bits < GOOD_BITS) {
			return line(AMBER, "Password fair", joke + ": " + I18n.tr("a few more characters would help."));
		} else if (bits < STRONG_BITS) {
			return line(GREEN, "Password good", joke);
		}
		return line(GREEN, "Password strong", joke);
	}

	private static String line(String color, String head, String tail) {
		head = I18n.tr(head);
		tail = tail.isEmpty() ? tail : I18n.tr(tail);
		return "<b style='color:" + color + "'>&#9679; " + head + "</b>" + (tail.isEmpty() ? "" : " <span style='color:" + GREY + "'>" + tail + "</span>");
	}

	/** Rough estimate: length times the size of the alphabet used, reduced for repeated characters and for the passwords everybody tries first */
	static int estimateBits(char[] pw) {
		boolean lower = false;
		boolean upper = false;
		boolean digit = false;
		boolean other = false;
		java.util.Set<Character> distinct = new java.util.HashSet<Character>();
		for (char c : pw) {
			distinct.add(c);
			if (Character.isLowerCase(c)) {
				lower = true;
			} else if (Character.isUpperCase(c)) {
				upper = true;
			} else if (Character.isDigit(c)) {
				digit = true;
			} else {
				other = true;
			}
		}
		int pool = (lower ? 26 : 0) + (upper ? 26 : 0) + (digit ? 10 : 0) + (other ? 33 : 0);
		double perChar = Math.log(Math.max(pool, 2)) / Math.log(2);
		double effectiveLength = Math.min(pw.length - PasswordStrength.famousChars(pw), distinct.size() * 1.5);
		return (int) (effectiveLength * perChar * 0.8);
	}
}
