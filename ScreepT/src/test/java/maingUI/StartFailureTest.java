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

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.commons.dialogutils.JOptionHelperExtended;
import screept.launcher.gui.utils.LauncherLoaderFrame;

public class StartFailureTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** Without its picture the loader has no bar to colour: that error took the place of the one that stopped the start */
	@Test
	public void theRealErrorIsShownAlsoWithoutThePictureOfTheLoader() throws Throwable {
		Assume.assumeFalse("needs a display server (windows are never shown)", GraphicsEnvironment.isHeadless());
		Field unsafe = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
		unsafe.setAccessible(true);
		LauncherLoaderFrame withoutPicture = (LauncherLoaderFrame) ((sun.misc.Unsafe) unsafe.get(null)).allocateInstance(LauncherLoaderFrame.class);
		Throwable real = new Error("the real one");
		assertSame(real, shownFor(withoutPicture, real));
	}

	/** Without settings every error ended the program without a word, and the one that stopped their reading was in no window */
	@Test
	public void anErrorBeforeTheSettingsAreReadIsShown() throws Throwable {
		Assume.assumeFalse("needs a display server (windows are never shown)", GraphicsEnvironment.isHeadless());
		Field settings = MainGuiGeneralAppStarter.class.getDeclaredField("currentConfiguration");
		settings.setAccessible(true);
		Object old = settings.get(null);
		settings.set(null, null);
		LauncherLoaderFrame loader = null;
		try {
			loader = loaderOf(new byte[0]);
			Throwable real = new java.io.FileNotFoundException("CONFIG.ini (access denied)");
			assertSame(real, shownFor(loader, real));
		} finally {
			settings.set(null, old);
			if (loader != null) {
				loader.dispose();
			}
		}
	}

	@Test
	public void aDamagedPictureDoesNotStopTheStart() throws Exception {
		Assume.assumeFalse("needs a display server (windows are never shown)", GraphicsEnvironment.isHeadless());
		LauncherLoaderFrame loader = loaderOf("not a picture".getBytes("UTF-8"));
		try {
			assertNull(loader.loader);
			loader.update("Loading", 10);
			loader.indeterminate(true);
		} finally {
			loader.dispose();
		}
	}

	private LauncherLoaderFrame loaderOf(byte[] picture) throws Exception {
		File file = tmp.newFile("loader.jpg");
		Files.write(file.toPath(), picture);
		return new LauncherLoaderFrame("test", file.getPath(), null);
	}

	private static Throwable shownFor(LauncherLoaderFrame loader, Throwable real) throws Throwable {
		Throwable[] shown = new Throwable[1];
		LauncherLoaderFrame oldLoader = MainGuiGeneralAppStarter.loaderGraphics;
		JOptionHelperExtended oldDialogs = MainGuiGeneralAppStarter.dialogHelper;
		MainGuiGeneralAppStarter.loaderGraphics = loader;
		MainGuiGeneralAppStarter.dialogHelper = new JOptionHelperExtended((Component) null) {
			@Override
			public Object errorScroll(String msg, String title, Throwable e, Object[] options, int msgOption) {
				shown[0] = e;
				return null; // go on
			}

			@Override
			public Object warnScroll(String msg, String title, Throwable e, Object[] options, int msgOption) {
				shown[0] = e;
				return null; // go on
			}
		};
		try {
			Method report = MainGuiGeneralAppStarter.class.getDeclaredMethod("reportStartFailure", Throwable.class);
			report.setAccessible(true);
			report.invoke(null, real);
		} catch (InvocationTargetException e) {
			throw e.getCause();
		} finally {
			MainGuiGeneralAppStarter.loaderGraphics = oldLoader;
			MainGuiGeneralAppStarter.dialogHelper = oldDialogs;
		}
		return shown[0];
	}
}
