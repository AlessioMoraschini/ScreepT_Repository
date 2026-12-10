package screept.general.utils;

import static org.junit.Assert.assertEquals;

import java.io.File;

import org.ini4j.Wini;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import initializer.configs.impl.INItializer;
import initializer.configs.impl.om.UiSizePreset;

/** The move to the Small interface size runs once, and only from the previous default */
public class SmallSizeMigrationTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private UiSizePreset migrated(UiSizePreset before) throws Exception {
		File ini = tmp.newFile(before.name() + ".ini");
		INItializer config = new INItializer(new Wini(ini));
		config.getGuiOpt().applyUiSizePreset(before);
		config.writeCurrentConfigIniFile();
		DarkThemeMigration.applySmallSizeOnce(config);
		return config.getGuiOpt().getUiSizePreset();
	}

	@Test
	public void mediumBecomesSmallAndAChosenSizeStays() throws Exception {
		assertEquals(UiSizePreset.SMALL, migrated(UiSizePreset.MEDIUM));
		assertEquals(UiSizePreset.BIG, migrated(UiSizePreset.BIG));
	}

	@Test
	public void itNeverRunsTwice() throws Exception {
		INItializer config = new INItializer(new Wini(tmp.newFile("twice.ini")));
		config.writeCurrentConfigIniFile();
		DarkThemeMigration.applySmallSizeOnce(config);
		config.getGuiOpt().applyUiSizePreset(UiSizePreset.MEDIUM);
		DarkThemeMigration.applySmallSizeOnce(config);
		assertEquals(UiSizePreset.MEDIUM, config.getGuiOpt().getUiSizePreset());
	}
}
