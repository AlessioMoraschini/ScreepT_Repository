package screept.general.utils;

import static org.junit.Assert.assertEquals;

import java.awt.Font;

import org.ini4j.Wini;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import initializer.configs.impl.INItializer;
import initializer.configs.impl.om.TextEditorOption;

public class EditorFontMigrationTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private INItializer config(String name, int size, boolean moved) throws Exception {
		INItializer config = new INItializer(new Wini(folder.newFile()));
		config.getTextEditorOpt().setFont(new Font(name, Font.PLAIN, size));
		if (moved) {
			config.writeSingleValue(INItializer.TEXT_EDITOR_OPT, DarkThemeMigration.EDITOR_FONT_KEY, "true");
		}
		return config;
	}

	private static void check(INItializer config, String name, int size) {
		DarkThemeMigration.restoreEditorFontOnce(config);
		assertEquals(name, config.getTextEditorOpt().getFont().getName());
		assertEquals(size, config.getTextEditorOpt().getFont().getSize());
	}

	@Test
	public void theReplacedFontComesBackOnce() throws Exception {
		String before = TextEditorOption.DEFAULT_FONT.getName();
		INItializer moved = config("Source Code Pro Medium", 16, true);
		check(moved, before, 20);
		check(config("Cascadia Mono", 27, true), before, 27); // a size chosen by the user stays

		moved.getTextEditorOpt().setFont(new Font("Source Code Pro Medium", Font.PLAIN, 16));
		check(moved, "Source Code Pro Medium", 16); // chosen again by the user
	}

	@Test
	public void whoWasNotMovedKeepsTheirs() throws Exception {
		check(config("Source Code Pro Medium", 16, false), "Source Code Pro Medium", 16);
		check(config("Consolas", 20, false), "Consolas", 20);
		check(config("Arial", 18, true), "Arial", 18);
	}
}
