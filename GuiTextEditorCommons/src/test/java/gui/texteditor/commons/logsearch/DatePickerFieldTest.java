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
package gui.texteditor.commons.logsearch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.event.MouseEvent;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.time.LocalDate;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import various.common.light.i18n.I18n;

/** The dates of the log filter, typed and picked from the calendar */
public class DatePickerFieldTest {

	private final int[] changes = new int[1];
	private DatePickerField field;
	private JTextField text;
	private String language;

	@Before
	public void build() throws Exception {
		language = I18n.getLanguage();
		field = new DatePickerField("from", "tip");
		field.setOnChange(() -> changes[0]++);
		text = (JTextField) get(field, "text");
	}

	@After
	public void restoreLanguage() {
		I18n.setLanguage(language);
	}

	private static Object get(Object owner, String name) throws Exception {
		Field f = owner.getClass().getDeclaredField(name);
		f.setAccessible(true);
		return f.get(owner);
	}

	private void type(String value) {
		text.setText(value);
		text.postActionEvent();
	}

	@Test
	public void aTypedDateIsReadInAllItsForms() {
		for (String typed : new String[] { "5/3/2026", "05/03/2026", "5-3-2026", "05.03.2026", "  5/3/2026 " }) {
			type(typed);
			assertEquals(typed, LocalDate.of(2026, 3, 5), field.getDate());
			assertEquals("05/03/2026", text.getText());
			assertEquals(-1, field.getTimeMs());
		}
		assertEquals("the same date is not a change", 1, changes[0]);
		type("5/3/2026 7:08");
		assertEquals("05/03/2026 07:08:00.000", text.getText());
		type("5/3/2026T07:08:09,5");
		assertEquals((((7 * 60) + 8) * 60 + 9) * 1000 + 500, field.getTimeMs());
		assertEquals(3, changes[0]);
	}

	@Test
	public void whatIsNotADateIsMarkedAndFiltersNothing() {
		type("5/3/2026");
		for (String typed : new String[] { "30/2/2026", "5/13/2026", "yesterday", "5/3/2026 25:00", "5/3/2026 7", "5/3/99999999999" }) {
			type(typed);
			assertTrue(typed, field.isInvalid());
			assertNull(typed, field.getDate());
			assertEquals("what was typed stays, to be corrected", typed, text.getText());
		}
		assertEquals("told once", 2, changes[0]);
		type("");
		assertFalse(field.isInvalid());
		assertEquals(3, changes[0]);
	}

	/** On Java 8 the month was a number in English, French, German, Spanish and Portuguese */
	@Test
	public void theCalendarShowsTheNameOfTheMonthAndPicksTheDay() throws Exception {
		String[][] march = { { "en", "March" }, { "fr", "mars" }, { "de", "M\u00E4rz" }, { "es", "marzo" }, { "it", "marzo" } };
		for (String[] one : march) {
			I18n.setLanguage(one[0]);
			field.setDate(LocalDate.of(2026, 3, 5));
			assertEquals(one[1], ((JLabel) get(calendar(), "monthLabel")).getText());
		}
		type("5/3/2026 10:30");
		JPanel grid = (JPanel) get(calendar(), "grid");
		// 7 names of the days, then the weeks from Monday 23 February: the 10 of March is the 16th day
		JComponent day = (JComponent) grid.getComponent(7 + 15);
		day.dispatchEvent(new MouseEvent(day, MouseEvent.MOUSE_CLICKED, 0, 0, 2, 2, 1, false, MouseEvent.BUTTON1));
		assertEquals(LocalDate.of(2026, 3, 10), field.getDate());
		assertEquals("the time typed stays", "10/03/2026 10:30:00.000", text.getText());
	}

	private Object calendar() throws Exception {
		for (Class<?> c : DatePickerField.class.getDeclaredClasses()) {
			if (c.getSimpleName().equals("CalendarPanel")) {
				Constructor<?> make = c.getDeclaredConstructor(DatePickerField.class, JPopupMenu.class);
				make.setAccessible(true);
				return make.newInstance(field, new JPopupMenu());
			}
		}
		throw new AssertionError("no calendar");
	}
}
