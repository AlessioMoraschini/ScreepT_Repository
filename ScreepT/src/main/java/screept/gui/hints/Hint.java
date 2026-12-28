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
package screept.gui.hints;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import gui.commons.frameutils.frame.arch.ToolIcons.Kind;
import gui.texteditor.commons.om.EditorKeymap;
import various.common.light.i18n.I18n;

/** One thing ScreepT can do. The text is "hint.&lt;id&gt;" of the language packs, "title|explanation" */
final class Hint {

	/** Also the id of the feature: once it is used the hint has done its job */
	final String id;
	/** What is drawn beside it: an icon, or a few characters */
	final Object glyph;
	/** Where it is presented the first time the user gets there, see {@link HintCenter#enter}; empty when none is about it */
	final List<String> sections;
	/** Uses of one of the triggers before it is suggested */
	final int after;
	final List<String> triggers;
	/** A key of the editor that the user can change ("@id" of {@link EditorKeymap}), a fixed one, or null */
	private final String key;

	private Hint(String id, Object glyph, String key, String sections, int after, String... triggers) {
		this.id = id;
		this.glyph = glyph;
		this.key = key;
		this.sections = sections == null ? Collections.<String>emptyList() : Arrays.asList(sections.split(","));
		this.after = after;
		this.triggers = Arrays.asList(triggers);
	}

	String title() {
		return part(0);
	}

	String text() {
		return part(1);
	}

	private String part(int index) {
		String[] parts = I18n.t("hint." + id).split("\\|", 2);
		return index < parts.length ? parts[index].trim() : "";
	}

	/** Keys as they are now, empty when it has none */
	String key() {
		if (key == null) {
			return "";
		}
		return key.startsWith("@") ? EditorKeymap.current(key.substring(1)).display() : key;
	}

	/** Where to find help, then the most useful and powerful first: it is the order in which they are presented */
	static final List<Hint> ALL = Collections.unmodifiableList(Arrays.asList(
			new Hint("guide", "?", "Alt+Shift+Q", null, 2, "options"),
			new Hint("logsearch", "LOG", "Ctrl+Alt+L", null, 1, "file.log"),
			new Hint("search.files", Kind.SEARCH, "Ctrl+Alt+F", null, 2, "find"),
			new Hint("file.editor", "</>", "Alt+Shift+T", "editor", 1, "quick.notes"),
			new Hint("cli", "$ _", null, "LogSearchFrame", 4, "search.files", "hash"),
			new Hint("chat", "P2P", null, null, 1, "network", "crypter"),
			new Hint("terminal", "> ?", "Alt+Shift+H", "home", 2, "console"),
			new Hint("image.studio", Kind.EYEDROPPER, null, "home", 1, "media.player", "media.converter"),
			new Hint("media.player", "[\u25b6]", "Alt+Shift+A", null, 1, "image.studio"),
			new Hint("symbols", "\u0192( )", "@symbols", "editor", 1, "goto", "structure"),
			new Hint("updates", Kind.ADD, "Ctrl+Alt+Shift+6", null, 1, "options"),
			new Hint("network", "IP", "Alt+Shift+N", null, 1, "system.info"),
			new Hint("quick.open", Kind.FOLDER, "Ctrl+Alt+R", "home,FileContentSearchDialog", 2, "search.files", "open"),
			new Hint("select.next", "a|a|", "@select.next", "editor", 3, "find"),
			new Hint("vault", "\u2022\u2022\u2022", "Alt+Shift+V", "GeneratePasswordFrame,crypter", 1, "password"),
			new Hint("split", "[ | ]", null, "editor", 3, "new.tab", "open"),
			new Hint("data.check", "{ }", null, "editor", 1, "file.data"),
			new Hint("macros", Kind.REFRESH, "@macro.toggle", "editor", 2, "text.transform"),
			new Hint("disk.usage", Kind.GAUGE, "Alt+Shift+G", "HwInfoFrame", 1, "system.info"),
			new Hint("media.converter", "\u25b6", "Alt+Shift+B", "MediaPlayerFrame", 1, "media.player"),
			new Hint("map", Kind.EYE, "@view.minimap", "editor", 2, "goto", "structure"),
			new Hint("text.crypt", "***", "@text.crypt", "crypter", 1, "crypter"),
			new Hint("console", ">_", "@view.console", "editor", 1, "open.cmd"),
			new Hint("change.nav", "+ \u2212", "@change.next", "editor", 4, "save"),
			new Hint("clipboard", Kind.COPY, "@view.clipboard", "editor", 6, "save"),
			new Hint("look", Kind.PALETTE, null, "GraphicPreferencesFrame", 1, "options"),
			new Hint("templates", Kind.PASTE, "@text.templates", "editor", 2, "format"),
			new Hint("quick.notes", Kind.PENCIL, "Ctrl+Alt+N", "home", 2, "new.tab"),
			new Hint("bookmarks", Kind.STAR_FILLED, "@bookmark.toggle", "editor", 3, "goto"),
			new Hint("shortcuts", "Ctrl", null, "config", 2, "templates", "macros")));
}
