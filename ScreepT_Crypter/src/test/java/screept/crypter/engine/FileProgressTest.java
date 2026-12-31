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
package screept.crypter.engine;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.file.Files;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import screept.crypter.engine.FileCrypter.OutputMode;
import screept.crypter.impl.manager.CryptoMode;
import screept.crypter.impl.manager.ScreeptManagerFileOrFolder;
import screept.crypter.om.CrypterResultDTO;
import screept.crypter.util.UpdateProgressPanelCrypter;

/** "Stop process?" Yes, and the file went on to the end: every operation must stop halfway and leave nothing behind */
public class FileProgressTest {

	private static final char[] PSW = "a password with more than sixteen characters".toCharArray();
	private static final int FILE = 3_000_000;

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private File folder;
	private File file;

	@Before
	public void sources() throws Exception {
		folder = new File(tmp.newFolder(), "docs");
		new File(folder, "sub").mkdirs();
		for (String name : new String[] { "a.bin", "sub/b.bin", "sub/c.bin" }) {
			byte[] data = new byte[FILE];
			new Random(name.hashCode()).nextBytes(data);
			Files.write(new File(folder, name).toPath(), data);
		}
		file = new File(folder, "a.bin");
	}

	@After
	public void nobodyWatches() {
		FileProgress.watch(null);
	}

	private interface Operation {
		File run(File destination) throws Exception;
	}

	private static Operation encrypt(File src, OutputMode mode) {
		return dest -> FileCrypter.encrypt(src, dest, CryptoKey.of(PSW.clone()), CryptoMode.SECURE_256.profile, mode);
	}

	private static Operation decrypt(File src) {
		return dest -> FileCrypter.decrypt(src, dest, CryptoKey.of(PSW.clone()));
	}

	/** Runs to the end counting the bytes, then again stopped halfway */
	private File check(String what, Operation operation) throws Exception {
		AtomicLong seen = new AtomicLong();
		FileProgress.watch(bytes -> {
			seen.set(bytes);
			return true;
		});
		File done = operation.run(tmp.newFolder());
		assertTrue(what + " is followed: " + seen, seen.get() >= FILE);
		AtomicInteger after = new AtomicInteger();
		FileProgress.watch(bytes -> bytes < seen.get() / 2 || after.incrementAndGet() < 0);
		File stopped = tmp.newFolder();
		try {
			operation.run(stopped);
			fail(what + " was not stopped");
		} catch (java.io.IOException | CryptoException expected) {
			// as after any other error
		}
		assertTrue(what + " asked again " + after + " times", after.get() > 0 && after.get() < 5);
		assertEquals(what + " left something", 0, stopped.list().length);
		FileProgress.watch(null);
		return done;
	}

	@Test
	public void everyOperationStopsHalfwayAndLeavesNothing() throws Exception {
		File one = check("file", encrypt(file, OutputMode.SINGLE_ENCRYPTED_ARCHIVE));
		File back = check("file back", decrypt(one));
		assertArrayEquals(Files.readAllBytes(file.toPath()), Files.readAllBytes(back.toPath()));
		for (OutputMode mode : OutputMode.values()) {
			File out = check("folder " + mode, encrypt(folder, mode));
			check("folder back " + mode, decrypt(out));
		}
		assertEquals("the sources are not touched", 3L * FILE, FileCrypter.size(folder));
		assertEquals(FILE, FileCrypter.size(file));
	}

	@Test
	public void theWindowOfTheProgressStopsTheManager() throws Exception {
		Assume.assumeFalse("needs a display server", GraphicsEnvironment.isHeadless());
		UpdateProgressPanelCrypter window = new UpdateProgressPanelCrypter(true);
		try {
			ScreeptManagerFileOrFolder manager = new ScreeptManagerFileOrFolder(null, null, false);
			manager.setGeneralProgress(window);
			File encrypted = tmp.newFolder();
			CrypterResultDTO done = manager.crYpt(CryptoMode.SECURE_256, file, encrypted, PSW.clone(), null, false);
			assertTrue(done.resultOK && !done.interrupted);
			javax.swing.SwingUtilities.invokeAndWait(() -> assertEquals("read to the end", 99, window.getPb().getValue()));
			window.stopProcess.set(true); // the X, and Yes
			File stopped = tmp.newFolder();
			CrypterResultDTO result = manager.crYpt(CryptoMode.SECURE_256, file, stopped, PSW.clone(), null, false);
			assertTrue("told as a stop, not as an error", result.interrupted);
			assertFalse(result.resultOK);
			result = manager.decrYpt(CryptoMode.SECURE_256, encrypted.listFiles()[0], stopped, PSW.clone(), null, false);
			assertTrue(result.interrupted);
			assertEquals(0, stopped.list().length);
		} finally {
			window.forceClose();
		}
	}
}
