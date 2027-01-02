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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.event.ActionListener;
import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.ini4j.Wini;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import initializer.configs.impl.INItializer;

/** The parts of the main window with their own logic: menu entries that do not enter twice, autosave cadence */
public class MainGuiCollaboratorsTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** Without internet the plugin manager said only "an error occurred" */
	@Test
	public void withoutNetworkTheServerIsSaidToBeAway() {
		assertTrue(MenuActions.isServerAway(new java.net.UnknownHostException("www.example.com")));
		assertTrue(MenuActions.isServerAway(new java.net.ConnectException("refused")));
		assertTrue(MenuActions.isServerAway(new java.net.SocketTimeoutException()));
		assertTrue(MenuActions.isServerAway(new java.util.concurrent.TimeoutException()));
		assertFalse("a real error", MenuActions.isServerAway(new java.io.FileNotFoundException("plugins.properties")));
	}

	/** A company PC can forbid PowerShell: the restart closed the work and then nothing started, without a word */
	@Test
	public void theRestartTriesAnotherWayWhenTheSystemRefusesTheFirst() {
		AtomicInteger started = new AtomicInteger();
		MainGuiManager.Start refused = () -> {
			throw new java.io.IOException("blocked by the administrator");
		};
		assertTrue(MainGuiManager.startWithOneOf(refused, started::incrementAndGet, started::incrementAndGet));
		assertEquals("only one is started", 1, started.get());
		assertFalse("the user has to be told", MainGuiManager.startWithOneOf(refused, refused));
	}

	// ------------------------------------------------------------------ MenuActions.once

	@Test
	public void entryDoesNotStartAgainWhileRunning() {
		AtomicInteger runs = new AtomicInteger();
		ActionListener[] self = new ActionListener[1];
		self[0] = MenuActions.once(() -> {
			runs.incrementAndGet();
			self[0].actionPerformed(null); // a second click while a dialog of the first one is open
		});
		self[0].actionPerformed(null);
		assertEquals(1, runs.get());

		self[0].actionPerformed(null);
		assertEquals("free again once finished", 2, runs.get());
	}

	@Test
	public void entryIsFreeAgainAfterAnError() {
		AtomicInteger runs = new AtomicInteger();
		ActionListener entry = MenuActions.once(() -> {
			runs.incrementAndGet();
			throw new IllegalStateException("boom");
		});
		for (int i = 0; i < 2; i++) {
			try {
				entry.actionPerformed(null);
			} catch (IllegalStateException expected) {
				// the error goes on to the AWT handler
			}
		}
		assertEquals("an error must not lock the entry forever", 2, runs.get());
	}

	@Test
	public void sharedGuardBlocksTheOtherEntry() {
		AtomicBoolean restarting = new AtomicBoolean();
		AtomicInteger runs = new AtomicInteger();
		ActionListener[] asAdmin = new ActionListener[1];
		asAdmin[0] = MenuActions.once(restarting, runs::incrementAndGet);
		ActionListener restart = MenuActions.once(restarting, () -> {
			runs.incrementAndGet();
			asAdmin[0].actionPerformed(null);
		});
		restart.actionPerformed(null);
		assertEquals(1, runs.get());
	}

	// ------------------------------------------------------------------ AutosaveService

	private final AtomicInteger saves = new AtomicInteger();

	private INItializer conf(boolean autosave, int interval) throws Exception {
		File ini = tmp.newFile("autosave.ini");
		INItializer conf = new INItializer() {
			@Override
			public void writeCurrentConfigIniFile() {
				saves.incrementAndGet();
			}
		};
		conf.setIniFile(new Wini(ini));
		conf.getFileOpt().setFlagAutosave(autosave);
		conf.getFileOpt().setAutosaveInterval(interval);
		return conf;
	}

	@Test
	public void savesOnlyWhenTheIntervalHasPassed() throws Exception {
		INItializer conf = conf(true, 60_000);
		AutosaveService service = new AutosaveService(() -> conf, () -> true);
		long start = System.currentTimeMillis();

		assertFalse(service.check(start + 30_000));
		assertTrue(service.check(start + 60_000));
		assertFalse("the interval starts again after a save", service.check(start + 90_000));
		assertTrue(service.check(start + 120_000));
		assertEquals(2, saves.get());
	}

	@Test
	public void autosaveOffNeverSavesAndRestartsTheIntervalWhenTurnedOn() throws Exception {
		INItializer conf = conf(false, 60_000);
		AutosaveService service = new AutosaveService(() -> conf, () -> true);
		long start = System.currentTimeMillis();

		assertFalse(service.check(start + 120_000));
		conf.getFileOpt().setFlagAutosave(true);
		assertFalse("a full interval after turning it on", service.check(start + 150_000));
		assertTrue(service.check(start + 180_000));
		assertEquals(1, saves.get());
	}

	@Test
	public void noConfigurationYetIsNotAnError() {
		AutosaveService service = new AutosaveService(() -> null, () -> true);
		assertFalse(service.check(System.currentTimeMillis() + 1_000_000));
	}
}
