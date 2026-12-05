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
package screept.general.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

public class EmergencyKillCounterTest {

	private static final long MAX_MS = 600;

	private EmergencyKillCounter counter;

	@Before
	public void setUp() {
		counter = new EmergencyKillCounter(3, MAX_MS);
	}

	@Test
	public void threePressesInTimeTrigger() {
		assertFalse(counter.onAltF4Down(1000, true));
		assertFalse(counter.onAltF4Down(1300, true));
		assertTrue(counter.onAltF4Down(1600, true));
	}

	@Test
	public void tooSlowDoesNotTrigger() {
		assertFalse(counter.onAltF4Down(1000, true));
		assertFalse(counter.onAltF4Down(1300, true));
		// pause equal to the max interval breaks the series
		assertFalse(counter.onAltF4Down(1300 + MAX_MS, true));
		assertFalse(counter.onAltF4Down(5000, true));
	}

	@Test
	public void slowPressStartsNewSeries() {
		assertFalse(counter.onAltF4Down(1000, true));
		assertFalse(counter.onAltF4Down(3000, true));
		assertFalse(counter.onAltF4Down(3200, true));
		assertTrue(counter.onAltF4Down(3400, true));
	}

	@Test
	public void otherWindowInForegroundDoesNotTrigger() {
		assertFalse(counter.onAltF4Down(1000, false));
		assertFalse(counter.onAltF4Down(1100, false));
		assertFalse(counter.onAltF4Down(1200, false));
	}

	@Test
	public void otherWindowBreaksTheSeries() {
		assertFalse(counter.onAltF4Down(1000, true));
		assertFalse(counter.onAltF4Down(1100, true));
		assertFalse(counter.onAltF4Down(1200, false));
		assertFalse(counter.onAltF4Down(1300, true));
		assertFalse(counter.onAltF4Down(1400, true));
		assertTrue(counter.onAltF4Down(1500, true));
	}

	@Test
	public void counterResetsAfterTrigger() {
		assertFalse(counter.onAltF4Down(1000, true));
		assertFalse(counter.onAltF4Down(1100, true));
		assertTrue(counter.onAltF4Down(1200, true));
		// the next press starts from zero: two more are not enough
		assertFalse(counter.onAltF4Down(1300, true));
		assertFalse(counter.onAltF4Down(1400, true));
		assertTrue(counter.onAltF4Down(1500, true));
	}
}
