package maingUI;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.JButton;
import javax.swing.SwingUtilities;

import org.ini4j.Wini;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.texteditor.commons.om.FeatureUse;
import initializer.configs.impl.INItializer;
import screept.gui.hints.HintCenter;

/** The uses are counted, from the menus and from the editor library, and saved */
public class HintCenterTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	@Test
	public void usesAreCountedAndSaved() throws Exception {
		File ini = folder.newFile("CONFIG.ini");
		SwingUtilities.invokeAndWait(() -> {
			try {
				FakeAppContext ctx = new FakeAppContext();
				ctx.config = new INItializer(new Wini(ini));
				HintCenter.install(ctx);
				AtomicInteger pressed = new AtomicInteger();
				JButton find = new JButton();
				find.addActionListener(e -> pressed.incrementAndGet());
				HintCenter.watch("find", find);
				find.doClick(0);
				find.doClick(0);
				FeatureUse.report("macros");
				assertEquals(2, pressed.get());
				assertEquals("find:2,macros:1", ctx.config.getGenOpt().featureUses);
			} catch (java.io.IOException e) {
				throw new IllegalStateException(e);
			} finally {
				FeatureUse.setListener(null);
			}
		});
		assertTrue(new Wini(ini).get(INItializer.GEN_OPT, "featureUses").contains("find:2"));
	}
}
