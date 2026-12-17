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

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import javax.swing.Icon;

import gui.commons.frameutils.frame.arch.ToolStyle;
import screept.crypter.engine.CryptoProfile;
import screept.crypter.engine.SecurityRating;
import screept.crypter.impl.manager.CryptoMode;
import various.common.light.i18n.I18n;

/** The 1 to 10 rating of the modes for the screen: which mode, how it is explained, how it is drawn. */
public final class CrypterScore {

	private CrypterScore() {
	}

	/** Rating of a mode with the choices made now (Custom is calculated on its layers); null if the combination is not valid. */
	public static SecurityRating of(CryptoMode mode, CrypterSettings settings, boolean pictureChosen) {
		if (mode.profile == null) {
			return SecurityRating.legacy(mode.isAES(), mode.isSTEG());
		}
		try {
			CryptoProfile profile = settings.profileFor(mode);
			return SecurityRating.of(profile, pictureChosen && mode != CryptoMode.SECURE_PUBLIC);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	/**
	 * The modes offered to encrypt, from the strongest to the weakest ready made one, Custom last. The key image is an
	 * option of these modes, and the legacy modes only appear when there is something old to open.
	 */
	public static List<CryptoMode> sortedModes() {
		List<CryptoMode> modes = new ArrayList<CryptoMode>();
		for (CryptoMode m : CryptoMode.values()) {
			if (m.profile != null && m != CryptoMode.SECURE_KEYIMAGE) {
				modes.add(m);
			}
		}
		final CrypterSettings none = new CrypterSettings();
		Collections.sort(modes, new Comparator<CryptoMode>() {
			@Override
			public int compare(CryptoMode a, CryptoMode b) {
				return Double.compare(order(b, none), order(a, none));
			}
		});
		return modes;
	}

	private static double order(CryptoMode m, CrypterSettings none) {
		if (m == CryptoMode.CUSTOM) {
			return 4.5; // between the Secure and the Legacy modes
		}
		SecurityRating r = of(m, none, false);
		return r == null ? 0 : r.score;
	}

	/** Light green for the strong, amber and red going down; darker tones on a light theme */
	public static Color color(int score) {
		boolean dark = ToolStyle.isDark();
		if (score >= 8) {
			return dark ? new Color(0x6bd96b) : new Color(0x1f7a3d);
		} else if (score >= 6) {
			return dark ? new Color(0xb5dc64) : new Color(0x5b7d12);
		} else if (score >= 4) {
			return dark ? new Color(0xffb347) : new Color(0x9a5b00);
		}
		return dark ? new Color(0xff7a6b) : new Color(0xb3261e);
	}

	public static String hex(Color c) {
		return String.format("#%06x", c.getRGB() & 0xFFFFFF);
	}

	/** Title of the rating with the limit of a weak password, as one text line */
	public static String title(SecurityRating rating, int limited) {
		String text = I18n.fmt("crypter.score_title", rating.score);
		return limited < rating.score ? text + " - " + I18n.fmt("crypter.score_limited", limited) : text;
	}

	/** What gave the points, one line each, as HTML (tooltips and guide) */
	public static String explainHtml(SecurityRating r) {
		StringBuilder sb = new StringBuilder("<b>").append(I18n.fmt("crypter.score_title", r.score)).append("</b>");
		sb.append(" <span style='color:").append(hex(ToolStyle.muted())).append("'>(").append(I18n.t("crypter.score_scale")).append(")</span><br>");
		for (SecurityRating.Item i : r.items) {
			sb.append("&nbsp;&nbsp;+").append(i.points).append("&nbsp; ").append(line(i)).append("<br>");
		}
		return sb.append("<b>").append(r.raw > SecurityRating.MAX ? I18n.fmt("crypter.score_total_cut", r.score, r.raw) : I18n.fmt("crypter.score_total", r.score))
				.append("</b>").toString();
	}

	private static String line(SecurityRating.Item i) {
		switch (i.factor) {
		case CIPHER:
			return I18n.fmt("crypter.score_cipher", i.detail);
		case SECOND_FAMILY:
			return I18n.fmt("crypter.score_second_family", i.detail);
		case EXTRA_LAYER:
			return I18n.fmt("crypter.score_extra_layer", i.detail);
		case KEY_IMAGE:
			return I18n.fmt("crypter.score_key_image", i.detail);
		case PASSWORD_HASHING:
			return I18n.fmt("crypter.score_hashing", i.detail);
		case PICTURE:
			return I18n.t("crypter.score_picture");
		default:
			return I18n.fmt("crypter.score_legacy", i.detail);
		}
	}

	/** Ten small squares, the first ones filled with the colour of the rating */
	public static final class MeterIcon implements Icon {
		private static final int CELL = 6, GAP = 2, HEIGHT = 10;
		private final int score;

		public MeterIcon(int score) {
			this.score = score;
		}

		@Override
		public int getIconWidth() {
			return 10 * CELL + 9 * GAP;
		}

		@Override
		public int getIconHeight() {
			return HEIGHT;
		}

		@Override
		public void paintIcon(Component c, Graphics g, int x, int y) {
			Color on = color(score);
			Color off = new Color(on.getRed(), on.getGreen(), on.getBlue(), 55);
			for (int i = 0; i < 10; i++) {
				g.setColor(i < score ? on : off);
				g.fillRect(x + i * (CELL + GAP), y, CELL, HEIGHT);
			}
		}
	}

	/** The same squares as HTML (a table of coloured cells: the HTML of Swing has no better way) */
	public static String meterHtml(int score) {
		Color on = color(score);
		Color off = ToolStyle.isDark() ? new Color(0x4a4d52) : new Color(0xcfd2d6);
		StringBuilder sb = new StringBuilder("<table cellspacing='2' cellpadding='0'><tr>");
		for (int i = 0; i < 10; i++) {
			sb.append("<td width='9' height='9' bgcolor='").append(hex(i < score ? on : off)).append("'></td>");
		}
		return sb.append("</tr></table>").toString();
	}
}
