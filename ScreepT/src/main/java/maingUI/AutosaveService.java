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

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import org.apache.log4j.Logger;

import initializer.configs.impl.INItializer;

/**
 * Autosave of the configuration (ini file) while ScreepT runs.
 * <p>
 * One daemon thread looks at the options every {@link #CHECK_PERIOD_MS}: when autosave is on and the configured interval has
 * passed since the last save, it writes the ini. Turning autosave on or off, or changing the interval, takes effect at the
 * next check: there is nothing to start or to stop.
 */
final class AutosaveService {

	private static final Logger LOGGER = Logger.getLogger(AutosaveService.class);

	/** How often the options are looked at */
	static final long CHECK_PERIOD_MS = 10_000;

	private final Supplier<INItializer> configuration;
	private final BooleanSupplier running;
	private long lastSave = System.currentTimeMillis();

	/**
	 * @param configuration the current configuration (it can be replaced while ScreepT runs)
	 * @param running       false when ScreepT is closing: the thread ends
	 */
	AutosaveService(Supplier<INItializer> configuration, BooleanSupplier running) {
		this.configuration = configuration;
		this.running = running;
	}

	/** Starts the autosave thread */
	static void start() {
		AutosaveService service = new AutosaveService(() -> MainGuiParent.currentConfiguration, () -> MainGuiParent.mainAppRunning);
		Thread thread = new Thread(service::loop, "autosave");
		thread.setDaemon(true);
		thread.start();
	}

	private void loop() {
		LOGGER.info("## AUTOSAVE started");
		while (running.getAsBoolean()) {
			try {
				Thread.sleep(CHECK_PERIOD_MS);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				break;
			}
			check(System.currentTimeMillis());
		}
		LOGGER.info("## AUTOSAVE stopped (closing ScreepT)");
	}

	/** Saves when autosave is on and the interval has passed; true if it saved */
	boolean check(long now) {
		INItializer conf = configuration.get();
		if (conf == null || !conf.getFileOpt().isFlagAutosave()) {
			lastSave = now; // the interval starts again when autosave is turned on
			return false;
		}
		if (now - lastSave < conf.getFileOpt().getAutosaveInterval()) {
			return false;
		}
		lastSave = now;
		try {
			conf.writeCurrentConfigIniFile();
			LOGGER.info("AUTOSAVE: configuration saved [" + conf.getIniFile().getFile().getAbsolutePath() + "]");
			return true;
		} catch (Exception e) {
			LOGGER.error("AUTOSAVE: cannot save the configuration", e);
			return false;
		}
	}
}
