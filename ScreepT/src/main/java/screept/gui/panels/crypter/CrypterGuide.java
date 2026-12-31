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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import gui.commons.frameutils.frame.arch.ToolStyle;
import screept.crypter.engine.SecurityRating;
import screept.crypter.impl.manager.CryptoMode;
import various.common.light.i18n.I18n;

/**
 * The page of the "Guide" tab of the Crypter: the text of the language pack (crypter.guide_html), set in cards with numbered
 * steps, and at the bottom the security scale of the modes, built from the same rating the list of the modes uses.
 */
public final class CrypterGuide {

	private static final Pattern STEP = Pattern.compile("<li>(.*?)</li>", Pattern.DOTALL);
	private static final Pattern LIST = Pattern.compile("<ol>(.*?)</ol>", Pattern.DOTALL);

	private CrypterGuide() {
	}

	/** Colours of the theme in use */
	public static final class Palette {
		public Color text, muted, link, content, accent;
	}

	public static String html(Palette p) {
		String raw = I18n.t("crypter.guide_html");
		String[] parts = raw.split("(?i)<h3>");
		StringBuilder page = new StringBuilder(banner(parts[0], p));
		Color card = ToolStyle.blend(p.content, p.text, 0.06f);
		for (int i = 1; i < parts.length; i++) {
			int end = parts[i].toLowerCase().indexOf("</h3>");
			page.append(card(parts[i].substring(0, end), steps(parts[i].substring(end + 5), p), p.accent, card, p));
		}
		page.append(securityCard(p, card));
		return page.toString();
	}

	private static String banner(String intro, Palette p) {
		Matcher title = Pattern.compile("<h2>(.*?)</h2>", Pattern.DOTALL).matcher(intro);
		String heading = title.find() ? title.group(1) : "Creept";
		String lead = intro.replaceAll("(?s)<h2>.*?</h2>", "").replaceAll("</?p>", "");
		Color band = ToolStyle.blend(p.content, p.accent, 0.35f);
		return "<table width='100%' cellspacing='0' cellpadding='14'><tr><td bgcolor='" + CrypterScore.hex(band) + "'>"
				+ "<font size='6' color='" + CrypterScore.hex(p.text) + "'><b>" + heading + "</b></font><br><font color='"
				+ CrypterScore.hex(ToolStyle.blend(p.text, band, 0.12f)) + "'>" + lead + "</font></td></tr></table>";
	}

	/** A section: a coloured edge, the title, the content */
	private static String card(String title, String body, Color edge, Color background, Palette p) {
		return "<table width='100%' cellspacing='0' cellpadding='0'><tr><td height='10'></td></tr></table>"
				+ "<table width='100%' cellspacing='0' cellpadding='0'><tr><td width='6' bgcolor='" + CrypterScore.hex(edge) + "'></td>"
				+ "<td bgcolor='" + CrypterScore.hex(background) + "'><table width='100%' cellspacing='0' cellpadding='12'><tr><td>"
				+ "<font size='4' color='" + CrypterScore.hex(p.link) + "'><b>" + title + "</b></font><br>"
				+ "<font color='" + CrypterScore.hex(p.text) + "'>" + body + "</font></td></tr></table></td></tr></table>";
	}

	/** Numbered lists become rows with a number in a coloured square */
	private static String steps(String body, Palette p) {
		Matcher lists = LIST.matcher(body);
		StringBuffer out = new StringBuffer();
		while (lists.find()) {
			StringBuilder rows = new StringBuilder("<table width='100%' cellspacing='4' cellpadding='5'>");
			Matcher item = STEP.matcher(lists.group(1));
			int n = 0;
			while (item.find()) {
				rows.append("<tr><td width='26' align='center' valign='top' bgcolor='").append(CrypterScore.hex(p.accent)).append("'><font color='#ffffff'><b>")
						.append(++n).append("</b></font></td><td valign='top'><font color='").append(CrypterScore.hex(p.text)).append("'>")
						.append(item.group(1)).append("</font></td></tr>");
			}
			lists.appendReplacement(out, Matcher.quoteReplacement(rows.append("</table>").toString()));
		}
		lists.appendTail(out);
		return out.toString();
	}

	private static String securityCard(Palette p, Color card) {
		Color head = ToolStyle.blend(card, p.text, 0.14f);
		Color edge = CrypterScore.color(8);
		StringBuilder sb = new StringBuilder();
		sb.append("<font color='").append(CrypterScore.hex(p.text)).append("'>").append(I18n.t("crypter.guide_sec_intro")).append("</font><br><br>");
		sb.append("<table width='100%' cellspacing='2' cellpadding='6'><tr bgcolor='").append(CrypterScore.hex(head)).append("'>")
				.append(cell("<b>" + I18n.t("crypter.guide_col_mode") + "</b>", "22%", p)).append(cell("<b>" + I18n.t("crypter.guide_col_score") + "</b>", "20%", p))
				.append(cell("<b>" + I18n.t("crypter.guide_col_layers") + "</b>", "22%", p)).append(cell("<b>" + I18n.t("crypter.guide_col_does") + "</b>", "36%", p))
				.append("</tr>");
		CrypterSettings none = new CrypterSettings();
		for (CryptoMode m : CrypterScore.sortedModes()) {
			SecurityRating r = CrypterScore.of(m, none, false);
			String score;
			String layers;
			if (m == CryptoMode.CUSTOM || r == null) {
				score = "<font color='" + CrypterScore.hex(p.muted) + "'>1 - 10</font>";
				layers = "<font color='" + CrypterScore.hex(p.muted) + "'>Options...</font>";
			} else {
				score = CrypterScore.meterHtml(r.score) + "<font color='" + CrypterScore.hex(CrypterScore.color(r.score)) + "'><b>" + r.score + "/10</b></font>";
				layers = "<font color='" + CrypterScore.hex(p.muted) + "'>" + (m.profile != null ? m.profile.describe() : r.items.get(0).detail) + "</font>";
			}
			sb.append("<tr bgcolor='").append(CrypterScore.hex(ToolStyle.blend(card, p.text, 0.03f))).append("'>")
					.append(cell("<b>" + I18n.tr(m.toString()) + "</b>", null, p)).append(cell(score, null, p)).append(cell(layers, null, p))
					.append(cell(I18n.t("crypter.note_" + m.name().toLowerCase(java.util.Locale.ROOT)), null, p)).append("</tr>");
		}
		sb.append("</table><br><font color='").append(CrypterScore.hex(p.text)).append("'><b>").append(I18n.t("crypter.guide_sec_rules_title")).append("</b></font>")
				.append("<font color='").append(CrypterScore.hex(p.text)).append("'>").append(I18n.t("crypter.guide_sec_rules")).append("</font>")
				.append("<br>").append("<font color='").append(CrypterScore.hex(p.text)).append("'>").append(I18n.t("crypter.guide_sec_notes")).append("</font>");
		return card(I18n.t("crypter.guide_sec_title"), sb.toString(), edge, card, p);
	}

	private static String cell(String content, String width, Palette p) {
		return "<td valign='middle'" + (width == null ? "" : " width='" + width + "'") + "><font color='" + CrypterScore.hex(p.text) + "'>" + content + "</font></td>";
	}
}
