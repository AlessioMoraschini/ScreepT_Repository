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
package screept.watchdog;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class KillChordTest {

	@Test
	public void fourPressesInThreeSecondsTrigger() {
		KillChord chord = new KillChord(4, 3000);
		assertFalse(chord.onF4Down(0, true));
		assertFalse(chord.onF4Down(500, true));
		assertFalse(chord.onF4Down(1000, true));
		assertTrue(chord.onF4Down(2900, true));
	}

	@Test
	public void tooSlowDoesNotTriggerAndRestarts() {
		KillChord chord = new KillChord(4, 3000);
		chord.onF4Down(0, true);
		chord.onF4Down(1000, true);
		chord.onF4Down(2000, true);
		assertFalse(chord.onF4Down(3000, true)); // the first press is 3 s old: out
		assertTrue(chord.onF4Down(3100, true)); // 1000, 2000, 3000, 3100 are within 3 s
	}

	@Test
	public void releasingTheModifiersBreaksTheSeries() {
		KillChord chord = new KillChord(4, 3000);
		chord.onF4Down(0, true);
		chord.onF4Down(100, true);
		assertFalse(chord.onF4Down(200, false));
		assertFalse(chord.onF4Down(300, true));
		assertFalse(chord.onF4Down(400, true));
		assertFalse(chord.onF4Down(500, true));
		assertTrue(chord.onF4Down(600, true));
	}

	@Test
	public void startsFromZeroAfterTriggering() {
		KillChord chord = new KillChord(2, 1000);
		chord.onF4Down(0, true);
		assertTrue(chord.onF4Down(10, true));
		assertFalse(chord.onF4Down(20, true));
	}

	@Test
	public void ownProcessIsAlive() throws Exception {
		long own = ProcessControl.ownPid();
		assertTrue(own > 0);
		assertTrue(ProcessControl.isAlive(own));
	}
}
