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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Dialog;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.awt.event.ActionEvent;
import java.beans.PropertyChangeEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.Action;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.text.JTextComponent;

import org.fife.rsta.ui.UIUtil;
import org.fife.rsta.ui.search.AbstractSearchDialog;
import org.fife.rsta.ui.search.FindReplaceButtonsEnableResult;
import org.fife.rsta.ui.search.SearchComboBox;
import org.fife.rsta.ui.search.SearchEvent;
import org.fife.rsta.ui.search.SearchListener;
import org.fife.ui.rtextarea.SearchContext;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

/** Find dialog base: direction / mark all state kept in sync with the search context, listeners, enabling of the Find button. Nothing is shown. */
public class AbstractFindReplaceForkTest {

	/** Concrete dialog exposing the protected state of the base classes */
	private static class TestDialog extends AbstractFindReplaceFork {
		private static final long serialVersionUID = 1L;

		TestDialog(Frame owner) {
			super(owner);
		}

		TestDialog(Dialog owner) {
			super(owner);
		}

		FindReplaceButtonsEnableResult toggle() {
			return handleToggleButtons();
		}

		SearchContext ctx() {
			return context;
		}

		SearchComboBox combo() {
			return findTextCombo;
		}

		JCheckBox caseBox() {
			return caseCheckBox;
		}

		JCheckBox wholeWordBox() {
			return wholeWordCheckBox;
		}

		JCheckBox regexBox() {
			return regexCheckBox;
		}

		JPanel conditions() {
			return searchConditionsPanel;
		}

		void propertyChanged(String property, Object oldValue, Object newValue) {
			handleSearchContextPropertyChanged(new PropertyChangeEvent(this, property, oldValue, newValue));
		}

		void refresh() {
			refreshUIFromContext();
		}

		void fire(String command) {
			actionPerformed(new ActionEvent(this, ActionEvent.ACTION_PERFORMED, command));
		}
	}

	private JFrame frame;
	private TestDialog dialog;

	@Before
	public void setUp() {
		Assume.assumeFalse("needs a display server (windows are never shown)", GraphicsEnvironment.isHeadless());
		frame = new JFrame();
		dialog = new TestDialog(frame);
	}

	@After
	public void tearDown() {
		if (dialog != null) {
			dialog.dispose();
		}
		if (frame != null) {
			frame.dispose();
		}
	}

	private static void typeSearchText(TestDialog dialog, String text) {
		JTextComponent tc = UIUtil.getTextComponent(dialog.combo());
		tc.setText(text);
	}

	private static class Recorder implements SearchListener {
		final List<SearchEvent> events = new ArrayList<SearchEvent>();

		@Override
		public void searchEvent(SearchEvent e) {
			events.add(e);
		}

		@Override
		public String getSelectedText() {
			return null;
		}
	}

	@Test
	public void defaultsAreSearchDownwardWithoutMarkAll() {
		assertTrue(dialog.downButton.isSelected());
		assertFalse(dialog.upButton.isSelected());
		assertFalse("nothing to look for yet", dialog.findNextButton.isEnabled());
		assertTrue(dialog.ctx().getSearchForward());
		assertEquals(AbstractSearchDialog.getString("Down"), dialog.getDownRadioButtonText());
		assertEquals(AbstractSearchDialog.getString("Up"), dialog.getUpRadioButtonText());
		assertEquals(AbstractSearchDialog.getString("Direction"), dialog.getSearchButtonsBorderText());
		assertFalse(dialog.getFindButtonText().isEmpty());
		assertFalse(dialog.getFindWhatLabelText().isEmpty());
		assertEquals((int) AbstractSearchDialog.getString("UpMnemonic").charAt(0), dialog.upButton.getMnemonic());
		assertEquals(dialog.findNextButton.getActionCommand(), SearchEvent.Type.FIND.name());
		assertSame("label points to the search field", dialog.combo(), dialog.findFieldLabel.getLabelFor());
	}

	@Test
	public void markAllCheckBoxShowsTheInitialContext() {
		assertEquals(dialog.ctx().getMarkAll(), dialog.markAllCheckBox.isSelected());
	}

	@Test
	public void canBeOwnedByADialog() {
		JDialog owner = new JDialog(frame);
		TestDialog child = new TestDialog(owner);
		try {
			assertTrue(child.downButton.isSelected());
			assertNotNull(child.dirPanel.getBorder());
		} finally {
			child.dispose();
			owner.dispose();
		}
	}

	@Test
	public void labelsCanBeRenamed() {
		dialog.setDownRadioButtonText("Giu");
		dialog.setUpRadioButtonText("Su");
		dialog.setFindButtonText("Cerca");
		dialog.setFindWhatLabelText("Trova:");
		dialog.setSearchButtonsBorderText("Direzione");

		assertEquals("Giu", dialog.getDownRadioButtonText());
		assertEquals("Su", dialog.getUpRadioButtonText());
		assertEquals("Cerca", dialog.getFindButtonText());
		assertEquals("Trova:", dialog.getFindWhatLabelText());
		assertEquals("Direzione", dialog.getSearchButtonsBorderText());
		assertNotNull(dialog.dirPanel.getBorder());
		assertEquals("Giu", dialog.downButton.getText());
	}

	@Test
	public void conditionsAndDirectionLiveInTheirPanels() {
		assertTrue(SwingUtilities.isDescendingFrom(dialog.caseBox(), dialog.conditions()));
		assertTrue(SwingUtilities.isDescendingFrom(dialog.wholeWordBox(), dialog.conditions()));
		assertTrue(SwingUtilities.isDescendingFrom(dialog.regexBox(), dialog.conditions()));
		assertTrue(SwingUtilities.isDescendingFrom(dialog.markAllCheckBox, dialog.conditions()));
		assertTrue(SwingUtilities.isDescendingFrom(dialog.upButton, dialog.dirPanel));
		assertTrue(SwingUtilities.isDescendingFrom(dialog.downButton, dialog.dirPanel));
		assertEquals("MarkAll", dialog.markAllCheckBox.getActionCommand());
		assertEquals("UpRadioButtonClicked", dialog.upButton.getActionCommand());
		assertEquals("DownRadioButtonClicked", dialog.downButton.getActionCommand());
	}

	@Test
	public void directionRadioButtonsAreMutuallyExclusive() {
		dialog.upButton.setSelected(true);
		assertFalse(dialog.downButton.isSelected());
		dialog.downButton.setSelected(true);
		assertFalse(dialog.upButton.isSelected());
	}

	@Test
	public void directionClicksUpdateTheContext() {
		dialog.upButton.setSelected(true);
		dialog.fire("UpRadioButtonClicked");
		assertFalse(dialog.ctx().getSearchForward());

		dialog.downButton.setSelected(true);
		dialog.fire("DownRadioButtonClicked");
		assertTrue(dialog.ctx().getSearchForward());
	}

	@Test
	public void markAllClickUpdatesTheContext() {
		dialog.markAllCheckBox.setSelected(true);
		dialog.fire("MarkAll");
		assertTrue(dialog.ctx().getMarkAll());

		dialog.markAllCheckBox.setSelected(false);
		dialog.fire("MarkAll");
		assertFalse(dialog.ctx().getMarkAll());
	}

	@Test
	public void conditionClicksReachTheBaseDialog() {
		dialog.caseBox().setSelected(true);
		dialog.fire("FlipMatchCase");
		assertTrue(dialog.ctx().getMatchCase());

		dialog.wholeWordBox().setSelected(true);
		dialog.fire("FlipWholeWord");
		assertTrue(dialog.ctx().getWholeWord());

		dialog.regexBox().setSelected(true);
		dialog.fire("FlipRegEx");
		assertTrue(dialog.ctx().isRegularExpression());
	}

	@Test
	public void findNotifiesEveryListenerWithTheSearchedText() {
		Recorder first = new Recorder();
		Recorder second = new Recorder();
		dialog.addSearchListener(first);
		dialog.addSearchListener(second);
		typeSearchText(dialog, "needle");

		dialog.fire(SearchEvent.Type.FIND.name());

		assertEquals(1, first.events.size());
		assertEquals(1, second.events.size());
		SearchEvent event = first.events.get(0);
		assertEquals(SearchEvent.Type.FIND, event.getType());
		assertSame(dialog, event.getSource());
		assertEquals("needle", event.getSearchContext().getSearchFor());
		assertEquals("needle", dialog.getSearchString());
		assertEquals("needle", dialog.combo().getItemAt(0));
	}

	@Test
	public void sameTextTwiceIsKeptOnceInTheHistory() {
		typeSearchText(dialog, "abc");
		dialog.fire(SearchEvent.Type.FIND.name());
		typeSearchText(dialog, "xyz");
		dialog.fire(SearchEvent.Type.FIND.name());
		typeSearchText(dialog, "abc");
		dialog.fire(SearchEvent.Type.FIND.name());

		assertEquals(2, dialog.combo().getItemCount());
		assertEquals("abc", dialog.combo().getItemAt(0));
		assertEquals("xyz", dialog.combo().getItemAt(1));
	}

	@Test
	public void removedListenerIsNotNotifiedAndNoListenerIsFine() {
		typeSearchText(dialog, "x");
		dialog.fire(SearchEvent.Type.FIND.name()); // nobody listening: nothing happens

		Recorder kept = new Recorder();
		Recorder removed = new Recorder();
		dialog.addSearchListener(kept);
		dialog.addSearchListener(removed);
		dialog.removeSearchListener(removed);
		dialog.fire(SearchEvent.Type.FIND.name());

		assertEquals(1, kept.events.size());
		assertTrue(removed.events.isEmpty());
	}

	@Test
	public void findButtonIsWiredToTheFindCommand() {
		assertTrue(java.util.Arrays.asList(dialog.findNextButton.getActionListeners()).contains(dialog));
		assertTrue(dialog.findNextButton.isDefaultCapable());
	}

	@Test
	public void cancelHidesTheDialog() {
		dialog.fire("Cancel");
		assertFalse(dialog.isVisible());
	}

	@Test
	public void contextChangesUpdateTheControls() {
		dialog.ctx().setSearchForward(false);
		assertTrue(dialog.upButton.isSelected());
		assertFalse(dialog.downButton.isSelected());

		dialog.ctx().setSearchForward(true);
		assertTrue(dialog.downButton.isSelected());

		dialog.ctx().setMarkAll(false);
		assertFalse(dialog.markAllCheckBox.isSelected());
		dialog.ctx().setMarkAll(true);
		assertTrue(dialog.markAllCheckBox.isSelected());
		dialog.ctx().setMarkAll(false);
		assertFalse(dialog.markAllCheckBox.isSelected());

		dialog.ctx().setMatchCase(true);
		assertTrue("not handled here: the base dialog does it", dialog.caseBox().isSelected());
	}

	@Test
	public void propertyChangeEventsAreRouted() {
		dialog.propertyChanged(SearchContext.PROPERTY_SEARCH_FORWARD, true, false);
		assertTrue(dialog.upButton.isSelected());
		dialog.propertyChanged(SearchContext.PROPERTY_MARK_ALL, false, true);
		assertTrue(dialog.markAllCheckBox.isSelected());
		dialog.propertyChanged(SearchContext.PROPERTY_MATCH_WHOLE_WORD, false, true);
		assertTrue(dialog.wholeWordBox().isSelected());
		dialog.propertyChanged(SearchContext.PROPERTY_SEARCH_FOR, null, "from context");
		assertEquals("from context", dialog.getSearchString());
	}

	@Test
	public void newContextIsReflectedInTheControls() {
		SearchContext other = new SearchContext();
		other.setSearchForward(false);
		other.setMarkAll(true);
		dialog.setSearchContext(other);

		assertSame(other, dialog.getSearchContext());
		assertTrue(dialog.upButton.isSelected());
		assertFalse(dialog.downButton.isSelected());
		assertTrue(dialog.markAllCheckBox.isSelected());

		SearchContext back = new SearchContext();
		back.setMarkAll(false);
		dialog.setSearchContext(back);
		assertTrue(dialog.downButton.isSelected());
		assertFalse(dialog.markAllCheckBox.isSelected());
	}

	@Test
	public void refreshFromContextFollowsTheContextState() {
		dialog.ctx().setMarkAll(true);
		dialog.markAllCheckBox.setSelected(false);
		dialog.upButton.setSelected(true);

		dialog.refresh();

		assertTrue(dialog.markAllCheckBox.isSelected());
		assertTrue(dialog.downButton.isSelected());
	}

	@Test
	public void findButtonFollowsTheSearchText() {
		FindReplaceButtonsEnableResult empty = dialog.toggle();
		assertFalse(empty.getEnable());
		assertNull(empty.getError());
		assertFalse(dialog.findNextButton.isEnabled());

		typeSearchText(dialog, "abc");
		FindReplaceButtonsEnableResult ok = dialog.toggle();
		assertTrue(ok.getEnable());
		assertTrue(dialog.findNextButton.isEnabled());
		JTextComponent tc = UIUtil.getTextComponent(dialog.combo());
		assertEquals(UIManager.getColor("TextField.foreground"), tc.getForeground());
		assertNull(tc.getToolTipText());

		typeSearchText(dialog, "");
		dialog.toggle();
		assertFalse(dialog.findNextButton.isEnabled());
	}

	@Test
	public void invalidRegexDisablesFindAndExplainsWhy() {
		dialog.regexBox().setSelected(true);
		typeSearchText(dialog, "(");

		FindReplaceButtonsEnableResult result = dialog.toggle();

		assertFalse(result.getEnable());
		assertNotNull(result.getError());
		assertFalse(dialog.findNextButton.isEnabled());
		JTextComponent tc = UIUtil.getTextComponent(dialog.combo());
		assertEquals(UIUtil.getErrorTextForeground(), tc.getForeground());
		assertTrue(tc.getToolTipText().startsWith("<html><b>"));
		assertTrue(tc.getToolTipText().contains("</b><br><pre>"));

		typeSearchText(dialog, "a(b)?");
		assertTrue(dialog.toggle().getEnable());
		assertTrue(dialog.findNextButton.isEnabled());
		assertNull("the tooltip is cleared when the pattern is fine", tc.getToolTipText());
	}

	@Test
	public void errorTooltipIsFormattedOnlyWhenMultiLine() {
		assertNull(SearchUtil.getToolTip(new FindReplaceButtonsEnableResult(true, null)));
		assertEquals("plain", SearchUtil.getToolTip(new FindReplaceButtonsEnableResult(false, "plain")));
		assertEquals("<html><b>Unclosed group near index 1</b><br><pre>(",
				SearchUtil.getToolTip(new FindReplaceButtonsEnableResult(false, "Unclosed group near index 1\n(")));
		assertEquals("<html><b>first</b><br><pre>second\nthird",
				SearchUtil.getToolTip(new FindReplaceButtonsEnableResult(false, "first\nsecond\nthird")));
	}

	@Test
	public void controlFFocusesTheDialogAndNeverFails() {
		KeyStroke ctrlF = KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F, dialog.getToolkit().getMenuShortcutKeyMask());
		Object key = dialog.getRootPane().getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).get(ctrlF);
		assertEquals("focusSearchForField", key);
		Action action = dialog.getRootPane().getActionMap().get(key);
		assertNotNull(action);
		action.actionPerformed(new ActionEvent(dialog, ActionEvent.ACTION_PERFORMED, "focus"));
	}
}
