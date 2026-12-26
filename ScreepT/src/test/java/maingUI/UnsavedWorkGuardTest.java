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
package maingUI;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.Test;

public class UnsavedWorkGuardTest {

	private static final File FILE = new File("a.txt");

	/** With the temporary files turned off nobody asked: the text was lost without a word */
	@Test
	public void aNewTabWithTextIsNeverThrownAwayWithoutAsking() {
		assertTrue(UnsavedWorkGuard.mustAsk(true, null, null, true, false));
		assertFalse("kept for the next start", UnsavedWorkGuard.mustAsk(true, null, FILE, true, true));
		assertFalse("nothing to lose", UnsavedWorkGuard.mustAsk(true, null, null, false, false));
		assertFalse("already saved", UnsavedWorkGuard.mustAsk(false, null, null, true, false));
	}

	@Test
	public void aFileWithChangesIsAlwaysAsked() {
		assertTrue(UnsavedWorkGuard.mustAsk(true, FILE, null, false, true));
		assertTrue("temporary file not updated", UnsavedWorkGuard.mustAsk(true, null, FILE, false, false));
	}
}
