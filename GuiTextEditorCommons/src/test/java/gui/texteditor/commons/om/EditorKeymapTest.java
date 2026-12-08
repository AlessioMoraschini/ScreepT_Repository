package gui.texteditor.commons.om;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.HashMap;
import java.util.Map;

import javax.swing.JLabel;

import org.junit.After;
import org.junit.Test;

import gui.texteditor.commons.om.EditorKeymap.Entry;
import gui.texteditor.commons.om.EditorKeymap.Stroke;
import various.common.light.gui.ShortcutKeys;

public class EditorKeymapTest {

	private final JLabel source = new JLabel();

	@After
	public void reset() {
		EditorKeymap.load("");
	}

	private KeyEvent key(int id, int code, int mods) {
		return new KeyEvent(source, id, 1L, mods, code, KeyEvent.CHAR_UNDEFINED);
	}

	private static Entry entry(String id) {
		for (Entry e : EditorKeymap.entries()) {
			if (e.id.equals(id)) {
				return e;
			}
		}
		throw new AssertionError(id);
	}

	@Test
	public void changedListenerShortcutIsTranslatedAndTheOldKeyIgnored() {
		int ctrl = ShortcutKeys.MENU_DOWN_MASK;
		KeyEvent ctrlS = key(KeyEvent.KEY_RELEASED, KeyEvent.VK_S, ctrl);
		assertSame("nothing changed: same event", ctrlS, EditorKeymap.translate(ctrlS));

		EditorKeymap.load("file.save=ctrl+shift+" + KeyEvent.VK_F8);
		assertEquals("file.save=ctrl+shift+" + KeyEvent.VK_F8, EditorKeymap.serialize());
		assertNull("old key of a changed action is ignored", EditorKeymap.translate(ctrlS));

		KeyEvent translated = EditorKeymap.translate(key(KeyEvent.KEY_RELEASED, KeyEvent.VK_F8, ctrl | InputEvent.SHIFT_DOWN_MASK));
		assertEquals(KeyEvent.VK_S, translated.getKeyCode());
		assertTrue(ShortcutKeys.isCtrlDown(translated));
		assertTrue(!translated.isShiftDown() && !translated.isAltDown());

		KeyEvent other = key(KeyEvent.KEY_PRESSED, KeyEvent.VK_F, ctrl);
		assertSame("unrelated keys are untouched", other, EditorKeymap.translate(other));

		EditorKeymap.load("");
		assertEquals("", EditorKeymap.serialize());
		assertSame(ctrlS, EditorKeymap.translate(ctrlS));
	}

	@Test
	public void swappedShortcutsAreBothTranslated() {
		int ctrl = ShortcutKeys.MENU_DOWN_MASK;
		EditorKeymap.load("search.find=ctrl+" + KeyEvent.VK_R + ";search.replace=ctrl+" + KeyEvent.VK_F);
		assertEquals(KeyEvent.VK_R, EditorKeymap.translate(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_F, ctrl)).getKeyCode());
		assertEquals(KeyEvent.VK_F, EditorKeymap.translate(key(KeyEvent.KEY_PRESSED, KeyEvent.VK_R, ctrl)).getKeyCode());
	}

	@Test
	public void invalidStoredTextIsIgnored() {
		EditorKeymap.load("nope=ctrl+5;file.save=garbage;file.open=ctrl+" + KeyEvent.VK_O + ";=;");
		assertEquals("", EditorKeymap.serialize());
	}

	@Test
	public void conflictsAreRejected() {
		Map<String, Stroke> none = new HashMap<String, Stroke>();
		Entry save = entry("file.save");
		assertEquals("keys.err_modifier_only", EditorKeymap.conflict(save, new Stroke(KeyEvent.VK_CONTROL, true, false, false), none));
		assertEquals("keys.err_needs_modifier", EditorKeymap.conflict(save, new Stroke(KeyEvent.VK_A, false, false, true), none));
		assertEquals("keys.err_altgr", EditorKeymap.conflict(save, new Stroke(KeyEvent.VK_L, true, true, false), none));
		assertEquals("keys.err_reserved", EditorKeymap.conflict(save, new Stroke(KeyEvent.VK_C, true, false, false), none));
		assertEquals("keys.err_in_use", EditorKeymap.conflict(save, new Stroke(KeyEvent.VK_F, true, false, false), none));
		assertNull(EditorKeymap.conflict(save, new Stroke(KeyEvent.VK_F5, false, false, false), none));
		// the default of an action that is moved elsewhere becomes free
		Map<String, Stroke> moved = new HashMap<String, Stroke>();
		moved.put("search.find", new Stroke(KeyEvent.VK_F6, false, false, false));
		assertNull(EditorKeymap.conflict(save, new Stroke(KeyEvent.VK_F, true, false, false), moved));
	}

	@Test
	public void textAreaKeysFollowTheChanges() {
		ColumnTextArea area = new ColumnTextArea(false);
		EditorExtras.installKeys(area);
		javax.swing.InputMap im = area.getInputMap();
		javax.swing.KeyStroke f2 = javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0);
		javax.swing.KeyStroke ctrlF7 = javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_F7, ShortcutKeys.MENU_MASK);
		javax.swing.KeyStroke ctrlDel = javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, ShortcutKeys.MENU_MASK);
		assertEquals("Ctrl+Del must not delete the rest of the line (it clears the text)", "none", im.get(ctrlDel));
		assertEquals(EditorExtras.ACT_MACRO_PLAY, im.get(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_F9, 0)));
		assertEquals(org.fife.ui.rtextarea.RTextAreaEditorKit.rtaNextBookmarkAction, im.get(f2));

		EditorKeymap.load("bookmark.next=ctrl+" + KeyEvent.VK_F7);
		assertEquals("none", im.get(f2));
		assertEquals(org.fife.ui.rtextarea.RTextAreaEditorKit.rtaNextBookmarkAction, im.get(ctrlF7));

		EditorKeymap.load("");
		assertEquals(org.fife.ui.rtextarea.RTextAreaEditorKit.rtaNextBookmarkAction, im.get(f2));
		assertNull(im.get(ctrlF7));
	}
}
