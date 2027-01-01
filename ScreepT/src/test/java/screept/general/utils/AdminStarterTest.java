package screept.general.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** What is run after ScreepT has closed, to open it again. */
public class AdminStarterTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** "No" to the question of Windows: it has to come back anyway */
	@Test
	public void refusedRightsStillBringScreepTBack() throws Exception {
		for (String name : new String[] { "ScreepT.exe", "it's 100%s ScreepT.bat" }) {
			File starter = tmp.newFile(name);
			String normal = AdminStarter.buildScript(starter, false);
			String admin = AdminStarter.buildScript(starter, true);
			assertFalse(normal.contains("RunAs") || normal.contains("catch"));
			String plain = normal.substring(normal.indexOf("Start-Process")).trim();
			assertTrue(plain, plain.contains(name.replace("'", "''")));
			int refused = admin.indexOf("} catch { ");
			assertTrue(admin.substring(0, refused).contains(" -Verb RunAs"));
			assertEquals(plain + " }", admin.substring(refused + 10).trim());
		}
	}
}
