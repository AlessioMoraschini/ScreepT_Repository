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
package maingUI;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The rule of the user name: the same when it is asked and at every start */
public class StartupDialogsTest {

	@Test
	public void aNameAcceptedOnceIsNotAskedAgain() {
		assertTrue(StartupDialogs.isValidName("Al"));
		assertTrue("21 to 26 characters were accepted, then asked again at every start", StartupDialogs.isValidName("Maria Antonietta Rossi"));
		assertTrue(StartupDialogs.isValidName("abcdefghijklmnopqrstuvwxyz"));
	}

	@Test
	public void missingBlankOrTooLongNamesAreAsked() {
		assertFalse(StartupDialogs.isValidName(null));
		assertFalse(StartupDialogs.isValidName(""));
		assertFalse(StartupDialogs.isValidName("   "));
		assertFalse(StartupDialogs.isValidName("abcdefghijklmnopqrstuvwxyz1"));
	}
}
