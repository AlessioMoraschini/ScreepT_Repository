/**
 * Copyright (C) 2019-2020 AM-Design-Development - (Alessio Moraschini)
 * Licensed under the Apache License, Version 2.0
 */
package gui.texteditor.commons.utils;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class SequenceNumbersTest {

	@Test
	public void decimalWithStepAndRepeat() {
		assertArrayEquals(new String[] {"1", "1", "3", "3", "5"}, new SequenceNumbers(1, 2, 2, 10, false).texts(5));
	}

	@Test
	public void zeroPaddingUsesTheWidthOfTheLargestNumber() {
		assertArrayEquals(new String[] {"08", "09", "10", "11"}, new SequenceNumbers(8, 1, 1, 10, true).texts(4));
	}

	@Test
	public void hexadecimalOctalAndBinary() {
		assertArrayEquals(new String[] {"FA", "FB", "FC"}, new SequenceNumbers(250, 1, 1, 16, false).texts(3));
		assertArrayEquals(new String[] {"7", "10"}, new SequenceNumbers(7, 1, 1, 8, false).texts(2));
		assertArrayEquals(new String[] {"01", "10", "11"}, new SequenceNumbers(1, 1, 1, 2, true).texts(3));
	}

	@Test
	public void negativeNumbersKeepTheSignBeforeThePadding() {
		assertArrayEquals(new String[] {"-2", "-1", "0"}, new SequenceNumbers(-2, 1, 1, 10, false).texts(3));
		assertArrayEquals(new String[] {"-10", "-09", "-08"}, new SequenceNumbers(-10, 1, 1, 10, true).texts(3));
	}

	@Test
	public void invalidBaseAndRepeatFallBackToTheDefaults() {
		SequenceNumbers n = new SequenceNumbers(1, 1, 0, 7, false);
		assertEquals(10, n.base);
		assertEquals(1, n.repeat);
		assertEquals(0, n.texts(-3).length);
	}
}
