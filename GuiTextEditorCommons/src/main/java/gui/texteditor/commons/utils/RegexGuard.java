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
package gui.texteditor.commons.utils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.JTextArea;

import org.fife.ui.rtextarea.SearchContext;

import gui.texteditor.commons.findresults.TextFinder;

/**
 * The searches of the editor run on the event thread and cannot be stopped: an expression like (a*)*b would freeze ScreepT for ever.
 * The same work is done here first, with a time limit.
 */
public final class RegexGuard {

	/** The longest wait with the window blocked */
	static long limitMillis = 3000;

	private RegexGuard() {
	}

	/**
	 * @param all every match is going to be looked for (mark all, replace all), not only the next one
	 * @return false when the expression is too slow, or goes too deep, on this text: it must not be given to the editor
	 */
	public static boolean canRun(JTextArea area, SearchContext context, boolean all) {
		Pattern pattern = context.isRegularExpression() ? TextFinder.toPattern(context) : null;
		if (pattern == null) {
			return true; // plain text, or not valid: nothing runs
		}
		String text = area.getText();
		CharSequence limited = StoppableText.limited(text, limitMillis);
		try {
			Matcher matcher = pattern.matcher(limited);
			while (matcher.find() && (all || context.getMarkAll())) {
				// only the time counts
			}
			if (!all) { // the next match: from the selection on, or every match before it
				if (context.getSearchForward()) {
					pattern.matcher(limited).region(Math.min(text.length(), area.getSelectionEnd()), text.length()).find();
				} else {
					matcher = pattern.matcher(limited).region(0, Math.min(text.length(), area.getSelectionStart()));
					while (matcher.find()) {
						// only the time counts
					}
				}
			}
			return true;
		} catch (StoppableText.Stopped | StackOverflowError e) {
			return false;
		}
	}
}
