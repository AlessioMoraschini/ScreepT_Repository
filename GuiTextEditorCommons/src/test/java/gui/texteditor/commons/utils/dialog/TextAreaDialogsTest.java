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
package gui.texteditor.commons.utils.dialog;

import static org.junit.Assert.assertEquals;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

import javax.swing.JComponent;
import javax.swing.JLabel;

import org.fife.rsta.ui.search.SearchEvent;
import org.fife.rsta.ui.search.SearchListener;
import org.fife.ui.rsyntaxtextarea.RSyntaxTextArea;
import org.fife.ui.rtextarea.SearchContext;
import org.junit.Before;
import org.junit.Test;

import various.common.light.i18n.I18n;

/** What the buttons of the find and replace windows do to the text, without the windows */
public class TextAreaDialogsTest {

	private final RSyntaxTextArea area = new RSyntaxTextArea();
	private final JLabel status = new JLabel();
	private SearchListener listener;

	@Before
	public void listener() throws Exception {
		InvocationHandler onlyTheArea = (proxy, method, args) -> method.getName().equals("getTargetTextArea") ? area : null;
		ITextAreaDialogs owner = (ITextAreaDialogs) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] { ITextAreaDialogs.class }, onlyTheArea);
		Method get = TextAreaDialogs.class.getDeclaredMethod("getSearchListener", ITextAreaDialogs.class, JComponent.class, Object.class, String.class, String.class);
		get.setAccessible(true);
		listener = (SearchListener) get.invoke(new TextAreaDialogs(owner), owner, status, null, null, null);
	}

	private static SearchContext context(String find, String replace, boolean regex, boolean forward) {
		SearchContext context = new SearchContext(find);
		context.setReplaceWith(replace);
		context.setRegularExpression(regex);
		context.setSearchForward(forward);
		context.setMarkAll(false);
		return context;
	}

	private void press(SearchEvent.Type type, SearchContext context) {
		listener.searchEvent(new SearchEvent(this, type, context));
	}

	/** It was an exception on the event thread: nothing happened and nothing was told */
	@Test
	public void aReplacementWithAMissingGroupIsExplained() {
		for (String bad : new String[] { "$5", "$", "x\\" }) {
			for (SearchEvent.Type type : new SearchEvent.Type[] { SearchEvent.Type.REPLACE, SearchEvent.Type.REPLACE_ALL }) {
				area.setText("one two");
				area.setCaretPosition(0);
				status.setText("");
				press(type, context("t(w)o", bad, true, true));
				assertEquals(bad, "one two", area.getText());
				assertEquals(bad, I18n.t("find.bad_replacement"), status.getText());
			}
		}
		area.setText("one two");
		area.setCaretPosition(0);
		press(SearchEvent.Type.REPLACE, context("t(w)o", "$1\\$", true, true));
		assertEquals("one w$", area.getText());
	}

	@Test
	public void replaceGoesOnFromTheStart() {
		area.setText("one two");
		area.setCaretPosition(area.getText().length());
		press(SearchEvent.Type.REPLACE, context("one", "1", false, true));
		assertEquals("1 two", area.getText());
	}

	@Test
	public void findUpwardsGoesOnFromTheEnd() {
		area.setText("one two");
		area.setCaretPosition(0);
		press(SearchEvent.Type.FIND, context("two", "", false, false));
		assertEquals("two", area.getSelectedText());
	}
}
