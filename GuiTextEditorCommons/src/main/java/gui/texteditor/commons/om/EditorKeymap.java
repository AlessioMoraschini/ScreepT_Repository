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
package gui.texteditor.commons.om;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

import javax.swing.InputMap;
import javax.swing.KeyStroke;

import org.fife.ui.rsyntaxtextarea.RSyntaxTextAreaEditorKit;
import org.fife.ui.rtextarea.RTextAreaEditorKit;

import various.common.light.gui.ShortcutKeys;

/**
 * Keyboard shortcuts of the editor that the user can change. Two kinds of actions:
 * <ul>
 * <li>actions of the text area (bookmarks, move line, macros...): the key is rebound in the input map of every text area;</li>
 * <li>actions of the key listener of the editor (save, find, go to line...): the pressed key is translated into the default one
 * before the listener sees it, so the listener itself stays untouched.</li>
 * </ul>
 * "Ctrl" always means the platform menu key (Cmd on macOS). Only the changes are stored: {@code id=ctrl+shift+120;id2=alt+37}.
 */
public final class EditorKeymap {

	/** A key with its modifiers */
	public static final class Stroke {
		public final int code;
		public final boolean ctrl;
		public final boolean alt;
		public final boolean shift;

		public Stroke(int code, boolean ctrl, boolean alt, boolean shift) {
			this.code = code;
			this.ctrl = ctrl;
			this.alt = alt;
			this.shift = shift;
		}

		public static Stroke of(KeyEvent e) {
			return new Stroke(e.getKeyCode(), ShortcutKeys.isCtrlDown(e), e.isAltDown(), e.isShiftDown());
		}

		public KeyStroke toKeyStroke() {
			int mods = (ctrl ? ShortcutKeys.MENU_MASK : 0) | (alt ? InputEvent.ALT_MASK : 0) | (shift ? InputEvent.SHIFT_MASK : 0);
			return KeyStroke.getKeyStroke(code, mods);
		}

		/** Text for the user, e.g. "Ctrl+Shift+F9" */
		public String display() {
			StringBuilder sb = new StringBuilder();
			if (ctrl) {
				sb.append(ShortcutKeys.IS_MAC ? "Cmd+" : "Ctrl+");
			}
			if (alt) {
				sb.append("Alt+");
			}
			if (shift) {
				sb.append("Shift+");
			}
			return sb.append(KeyEvent.getKeyText(code)).toString();
		}

		String serialize() {
			return (ctrl ? "ctrl+" : "") + (alt ? "alt+" : "") + (shift ? "shift+" : "") + code;
		}

		static Stroke parse(String text) {
			try {
				boolean c = false, a = false, s = false;
				String rest = text.trim();
				while (true) {
					if (rest.startsWith("ctrl+")) {
						c = true;
						rest = rest.substring(5);
					} else if (rest.startsWith("alt+")) {
						a = true;
						rest = rest.substring(4);
					} else if (rest.startsWith("shift+")) {
						s = true;
						rest = rest.substring(6);
					} else {
						break;
					}
				}
				return new Stroke(Integer.parseInt(rest), c, a, s);
			} catch (NumberFormatException e) {
				return null;
			}
		}

		@Override
		public boolean equals(Object o) {
			if (!(o instanceof Stroke)) {
				return false;
			}
			Stroke other = (Stroke) o;
			return code == other.code && ctrl == other.ctrl && alt == other.alt && shift == other.shift;
		}

		@Override
		public int hashCode() {
			return code * 8 + (ctrl ? 4 : 0) + (alt ? 2 : 0) + (shift ? 1 : 0);
		}
	}

	/** An action whose key can be changed */
	public static final class Entry {
		public final String id;
		/** English name, translated when shown */
		public final String label;
		public final Stroke def;
		/** Name of the action in the input map of the text area, or null for the actions of the key listener */
		final String inputAction;

		Entry(String id, String label, Stroke def, String inputAction) {
			this.id = id;
			this.label = label;
			this.def = def;
			this.inputAction = inputAction;
		}
	}

	private static final List<Entry> ENTRIES = new ArrayList<Entry>();
	/** Changed shortcuts: action id -> new key */
	private static final Map<String, Stroke> CUSTOM = new ConcurrentHashMap<String, Stroke>();
	/** Keys bound by the last apply, to unbind them when changed again */
	private static final Map<String, KeyStroke> APPLIED = new HashMap<String, KeyStroke>();
	private static final Set<ColumnTextArea> AREAS = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<ColumnTextArea, Boolean>()));

	private static void inputAction(String id, String label, int code, boolean ctrl, boolean alt, boolean shift, String action) {
		ENTRIES.add(new Entry(id, label, new Stroke(code, ctrl, alt, shift), action));
	}

	private static void listenerAction(String id, String label, int code, boolean ctrl, boolean alt, boolean shift) {
		ENTRIES.add(new Entry(id, label, new Stroke(code, ctrl, alt, shift), null));
	}

	static {
		inputAction("macro.toggle", "Record / stop macro", KeyEvent.VK_F9, true, false, false, EditorExtras.ACT_MACRO_TOGGLE);
		inputAction("macro.play", "Play macro", KeyEvent.VK_F9, false, false, false, EditorExtras.ACT_MACRO_PLAY);
		inputAction("symbols", "Go to symbol", KeyEvent.VK_O, true, false, true, EditorExtras.ACT_SYMBOLS);
		inputAction("bookmark.toggle", "Toggle bookmark", KeyEvent.VK_F2, true, false, false, RTextAreaEditorKit.rtaToggleBookmarkAction);
		inputAction("bookmark.next", "Next bookmark", KeyEvent.VK_F2, false, false, false, RTextAreaEditorKit.rtaNextBookmarkAction);
		inputAction("bookmark.prev", "Previous bookmark", KeyEvent.VK_F2, false, false, true, RTextAreaEditorKit.rtaPrevBookmarkAction);
		inputAction("bookmark.clear", "Remove all bookmarks", KeyEvent.VK_F2, true, false, true, EditorExtras.ACT_CLEAR_BOOKMARKS);
		inputAction("change.next", "Next change", KeyEvent.VK_F7, false, false, false, EditorExtras.ACT_NEXT_CHANGE);
		inputAction("change.prev", "Previous change", KeyEvent.VK_F7, false, false, true, EditorExtras.ACT_PREV_CHANGE);
		inputAction("line.delete", "Delete line", KeyEvent.VK_D, true, false, false, RTextAreaEditorKit.rtaDeleteLineAction);
		inputAction("line.join", "Join lines", KeyEvent.VK_J, true, false, false, RTextAreaEditorKit.rtaJoinLinesAction);
		inputAction("line.up", "Move line up", KeyEvent.VK_UP, false, true, false, RTextAreaEditorKit.rtaLineUpAction);
		inputAction("line.down", "Move line down", KeyEvent.VK_DOWN, false, true, false, RTextAreaEditorKit.rtaLineDownAction);
		inputAction("comment", "Toggle comment", KeyEvent.VK_K, true, false, true, RSyntaxTextAreaEditorKit.rstaToggleCommentAction);
		inputAction("select.next", "Select next occurrence", KeyEvent.VK_N, false, true, false, EditorExtras.ACT_SELECT_NEXT);
		inputAction("file.print", "Print", KeyEvent.VK_P, true, false, false, EditorExtras.ACT_PRINT);

		listenerAction("file.save", "Save", KeyEvent.VK_S, true, false, false);
		listenerAction("file.saveas", "Save as", KeyEvent.VK_S, true, false, true);
		listenerAction("file.open", "Open file", KeyEvent.VK_O, true, false, false);
		listenerAction("file.reload", "Reload from disk", KeyEvent.VK_R, true, false, true);
		listenerAction("text.clear", "Clear text", KeyEvent.VK_DELETE, true, false, false);
		listenerAction("text.crypt", "Encrypt", KeyEvent.VK_C, true, false, true);
		listenerAction("text.decrypt", "Decrypt", KeyEvent.VK_D, true, false, true);
		listenerAction("text.base64enc", "Base64 encode", KeyEvent.VK_4, false, true, false);
		listenerAction("text.base64dec", "Base64 decode", KeyEvent.VK_4, true, false, false);
		listenerAction("text.templates", "Templates", KeyEvent.VK_T, true, false, false);
		listenerAction("text.escapes", "Replace escape sequences", KeyEvent.VK_E, true, false, false);
		listenerAction("text.removespaces", "Remove spaces", KeyEvent.VK_MINUS, true, true, false);
		listenerAction("text.format", "Format code", KeyEvent.VK_F, true, false, true);
		listenerAction("search.find", "Find", KeyEvent.VK_F, true, false, false);
		listenerAction("search.replace", "Replace", KeyEvent.VK_R, true, false, false);
		listenerAction("search.goto", "Go to line", KeyEvent.VK_L, true, false, false);
		listenerAction("view.grid", "Show tab grid", KeyEvent.VK_G, true, false, false);
		listenerAction("view.minimap", "Show / hide minimap", KeyEvent.VK_W, false, true, false);
		listenerAction("view.structure", "Show / hide structure", KeyEvent.VK_O, false, true, false);
		listenerAction("view.console", "Show / hide console", KeyEvent.VK_S, false, true, false);
		listenerAction("view.clipboard", "Clipboard history", KeyEvent.VK_A, false, true, false);
		listenerAction("line.dupup", "Duplicate line up", KeyEvent.VK_UP, true, true, false);
		listenerAction("line.dupdown", "Duplicate line down", KeyEvent.VK_DOWN, true, true, false);
		listenerAction("speak", "Read text aloud", KeyEvent.VK_SPACE, true, true, false);
		listenerAction("dictate", "Dictate text", KeyEvent.VK_SPACE, true, true, true);
	}

	private EditorKeymap() {
	}

	public static List<Entry> entries() {
		return Collections.unmodifiableList(ENTRIES);
	}

	public static Stroke current(Entry entry) {
		Stroke custom = CUSTOM.get(entry.id);
		return custom != null ? custom : entry.def;
	}

	/** Key an action has now */
	public static Stroke current(String id) {
		return current(byId(id));
	}

	/** Text area to which the changed keys are applied (called once for each text area) */
	static void register(ColumnTextArea area) {
		AREAS.add(area);
		apply(area);
	}

	/** Replaces the changed shortcuts with the stored ones ({@link #serialize()}) and applies them to the open text areas */
	public static void load(String stored) {
		Map<String, Stroke> parsed = new LinkedHashMap<String, Stroke>();
		if (stored != null) {
			for (String part : stored.split(";")) {
				int eq = part.indexOf('=');
				if (eq > 0) {
					Stroke s = Stroke.parse(part.substring(eq + 1));
					Entry e = byId(part.substring(0, eq).trim());
					if (s != null && e != null && !s.equals(e.def)) {
						parsed.put(e.id, s);
					}
				}
			}
		}
		replaceAll(parsed);
	}

	/** Sets the changed shortcuts (id -> key, only the ones different from the default) and applies them */
	public static void replaceAll(Map<String, Stroke> changed) {
		CUSTOM.clear();
		for (Map.Entry<String, Stroke> c : changed.entrySet()) {
			Entry e = byId(c.getKey());
			if (e != null && c.getValue() != null && !c.getValue().equals(e.def)) {
				CUSTOM.put(e.id, c.getValue());
			}
		}
		synchronized (AREAS) {
			for (ColumnTextArea area : new ArrayList<ColumnTextArea>(AREAS)) {
				apply(area);
			}
		}
		for (Entry e : ENTRIES) {
			if (e.inputAction != null) {
				APPLIED.put(e.id, current(e).toKeyStroke());
			}
		}
	}

	public static String serialize() {
		StringBuilder sb = new StringBuilder();
		for (Entry e : ENTRIES) {
			Stroke s = CUSTOM.get(e.id);
			if (s != null) {
				sb.append(sb.length() > 0 ? ";" : "").append(e.id).append('=').append(s.serialize());
			}
		}
		return sb.toString();
	}

	private static Entry byId(String id) {
		for (Entry e : ENTRIES) {
			if (e.id.equals(id)) {
				return e;
			}
		}
		return null;
	}

	private static boolean isMacro(Object action) {
		return action != null && action.toString().startsWith(MacroLibrary.ACTION_PREFIX);
	}

	private static void apply(ColumnTextArea area) {
		InputMap im = area.getInputMap();
		// three passes, so that two actions can swap their keys: unbind the old custom keys, restore or shadow the defaults, bind the new keys
		for (Entry e : ENTRIES) {
			KeyStroke before = APPLIED.get(e.id);
			if (e.inputAction != null && before != null && !before.equals(current(e).toKeyStroke()) && !isMacro(im.get(before))) {
				im.remove(before);
			}
		}
		for (Entry e : ENTRIES) {
			if (e.inputAction == null) {
				continue;
			}
			// a key the user already gave to a macro or to another action stays theirs, also when a new version makes it a default
			if (!isMacro(im.get(e.def.toKeyStroke()))) {
				im.put(e.def.toKeyStroke(), CUSTOM.containsKey(e.id) || CUSTOM.containsValue(e.def) ? "none" : e.inputAction);
			}
		}
		for (Entry e : ENTRIES) {
			if (e.inputAction != null && CUSTOM.containsKey(e.id)) {
				im.put(current(e).toKeyStroke(), e.inputAction);
			}
		}
	}

	/**
	 * Key of the event as the listener of the editor knows it: the changed shortcuts are translated into the default ones,
	 * the default keys of a changed action are ignored.
	 * @return the event to process (the same one when nothing changes), or null when the key must be ignored
	 */
	public static KeyEvent translate(KeyEvent e) {
		if (CUSTOM.isEmpty() || e.getComponent() == null) {
			return e;
		}
		int id = e.getID();
		if (id != KeyEvent.KEY_PRESSED && id != KeyEvent.KEY_RELEASED) {
			return e;
		}
		Stroke pressed = Stroke.of(e);
		for (Entry entry : ENTRIES) {
			if (entry.inputAction == null && pressed.equals(CUSTOM.get(entry.id))) {
				int mods = (entry.def.ctrl ? ShortcutKeys.MENU_DOWN_MASK : 0) | (entry.def.alt ? InputEvent.ALT_DOWN_MASK : 0)
						| (entry.def.shift ? InputEvent.SHIFT_DOWN_MASK : 0);
				return new KeyEvent(e.getComponent(), id, e.getWhen(), mods, entry.def.code, KeyEvent.CHAR_UNDEFINED, e.getKeyLocation());
			}
		}
		for (Entry entry : ENTRIES) {
			if (entry.inputAction == null && CUSTOM.containsKey(entry.id) && pressed.equals(entry.def)) {
				return null;
			}
		}
		return e;
	}

	/**
	 * Why the key cannot be used for the action, as an id of the language pack, or null when it is fine.
	 * @param assigned keys that the dialog is going to save (id -> key), to compare with the other actions
	 */
	public static String conflict(Entry target, Stroke s, Map<String, Stroke> assigned) {
		String basic = basicConflict(s);
		if (basic != null) {
			return basic;
		}
		for (Entry other : ENTRIES) {
			if (other == target) {
				continue;
			}
			Stroke used = assigned.containsKey(other.id) ? assigned.get(other.id) : other.def;
			if (s.equals(used)) {
				return "keys.err_in_use";
			}
		}
		return null;
	}

	/** True when one of the actions of the editor uses the key now */
	public static boolean usedByAction(Stroke s) {
		for (Entry other : ENTRIES) {
			if (s.equals(current(other))) {
				return true;
			}
		}
		return false;
	}

	/** Why the key can never be used for an action (not a real shortcut, AltGr, reserved), as an id of the language pack, or null */
	public static String basicConflict(Stroke s) {
		int code = s.code;
		boolean modifierOnly = code == KeyEvent.VK_CONTROL || code == KeyEvent.VK_SHIFT || code == KeyEvent.VK_ALT || code == KeyEvent.VK_META
				|| code == KeyEvent.VK_ALT_GRAPH;
		if (modifierOnly) {
			return "keys.err_modifier_only";
		}
		boolean functionKey = code >= KeyEvent.VK_F1 && code <= KeyEvent.VK_F12;
		if (!s.ctrl && !s.alt && !functionKey) {
			return "keys.err_needs_modifier";
		}
		// Ctrl+Alt+letter is how AltGr types characters (euro, @, brackets) on many keyboards
		if (s.ctrl && s.alt && Character.isLetterOrDigit(code)) {
			return "keys.err_altgr";
		}
		if (s.ctrl && !s.alt && (code == KeyEvent.VK_C || code == KeyEvent.VK_V || code == KeyEvent.VK_X || code == KeyEvent.VK_Z
				|| code == KeyEvent.VK_Y || code == KeyEvent.VK_A || code == KeyEvent.VK_INSERT)) {
			return "keys.err_reserved";
		}
		return null;
	}
}
