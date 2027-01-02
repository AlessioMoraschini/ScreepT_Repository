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
package screept.gui.panels;

import static org.junit.Assert.assertEquals;

import java.awt.EventQueue;
import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import org.junit.Before;
import org.junit.Test;

/** The import of a workspace opens the folder when it is decrypted: that folder, and not the one of a later operation */
public class CrypterAfterCompleteTest {

	private final File workspace = new File("work.dir.scpt");
	private final File other = new File("private.zip");
	private CrypterPanel panel;
	private int opened;

	@Before
	public void withoutItsWindow() throws Exception {
		Field unsafe = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
		unsafe.setAccessible(true);
		panel = (CrypterPanel) ((sun.misc.Unsafe) unsafe.get(null)).allocateInstance(CrypterPanel.class);
		panel.setAfterCompleteRunnable(workspace, () -> opened++);
	}

	@Test
	public void theImportOpensItsFolder() throws Exception {
		operation(true, other, workspace.getAbsoluteFile());
		assertEquals(1, opened);
		operation(true, workspace);
		assertEquals("once", 1, opened);
	}

	@Test
	public void afterACancelNothingOpens() throws Exception {
		operation(false, workspace);
		operation(true, workspace);
		assertEquals(0, opened);
	}

	/** The pool was emptied, and filled with something else */
	@Test
	public void anOperationOnOtherFilesDoesNotOpenThem() throws Exception {
		operation(true, other);
		assertEquals(0, opened);
		operation(true, workspace);
		assertEquals("gone with the first one", 0, opened);
	}

	/** As the two runners do: the action is taken before, and used after */
	private void operation(boolean ok, File... sources) throws Exception {
		Method take = CrypterPanel.class.getDeclaredMethod("takeAfterComplete", File[].class);
		Method end = CrypterPanel.class.getDeclaredMethod("runRunnableImpExp", boolean.class, File.class, Runnable.class);
		take.setAccessible(true);
		end.setAccessible(true);
		end.invoke(panel, ok, new File("out"), take.invoke(panel, (Object) sources));
		EventQueue.invokeAndWait(() -> { });
	}
}
