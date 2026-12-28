package screept.general.utils;

import static org.junit.Assert.assertEquals;

import java.awt.Font;
import java.io.File;

import org.ini4j.Wini;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import initializer.configs.impl.INItializer;
import initializer.configs.impl.om.TextEditorOption;

public class EditorFontMigrationTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private INItializer config(Font font) throws Exception {
		INItializer config = new INItializer(new Wini(folder.newFile()));
		config.getTextEditorOpt().setFont(font);
		return config;
	}

	@Test
	public void onlyTheOldDefaultsMoveAndOnlyOnce() throws Exception {
		String target = TextEditorOption.DEFAULT_FONT.getName();
		Assume.assumeFalse("Consolas".equals(target));
		INItializer config = config(new Font("Consolas", Font.PLAIN, 20));
		DarkThemeMigration.applyEditorFontOnce(config);
		assertEquals(target, config.getTextEditorOpt().getFont().getName());
		assertEquals(TextEditorOption.DEFAULT_FONT.getSize(), config.getTextEditorOpt().getFont().getSize());

		INItializer bigger = config(new Font("Consolas", Font.PLAIN, 27));
		DarkThemeMigration.applyEditorFontOnce(bigger);
		assertEquals("a size chosen by the user stays", 27, bigger.getTextEditorOpt().getFont().getSize());

		Font back = new Font("Consolas", Font.PLAIN, 20);
		config.getTextEditorOpt().setFont(back);
		DarkThemeMigration.applyEditorFontOnce(config);
		assertEquals("chosen again by the user", back, config.getTextEditorOpt().getFont());

		Font own = new Font("Courier New", Font.PLAIN, 15);
		INItializer other = config(own);
		DarkThemeMigration.applyEditorFontOnce(other);
		assertEquals(own, other.getTextEditorOpt().getFont());
	}
}
