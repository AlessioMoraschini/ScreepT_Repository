package updates;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

import various.common.light.i18n.I18n;

/** The translated licenses follow the English one: same sections, paragraphs, items and links */
public class LicenseTranslationsTest {

	private static final String FOLDER = "ROOT_DIR_APP_FILES/";

	private static String structure(File file) throws Exception {
		String html = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
		Matcher m = Pattern.compile("<(h3|p|ul|li)\\b|href=\"[^\"]*\"").matcher(html);
		StringBuilder found = new StringBuilder();
		while (m.find()) {
			found.append(m.group()).append(' ');
		}
		return found.toString();
	}

	@Test
	public void everyLanguageHasTheWholeLicense() throws Exception {
		String english = structure(new File(FOLDER + "License_ScreepT.html"));
		for (I18n.Language language : I18n.LANGUAGES) {
			if (!"en".equals(language.code)) {
				File translated = new File(FOLDER + "License_ScreepT_" + language.code + ".html");
				assertTrue(translated.getName(), translated.isFile());
				assertEquals(translated.getName(), english, structure(translated));
			}
		}
	}
}
