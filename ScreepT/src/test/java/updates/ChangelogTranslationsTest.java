package updates;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.Test;

import screept.gui.frames.releasenotes.ReleaseNotes;
import screept.gui.frames.releasenotes.ReleaseNotes.Release;
import various.common.light.i18n.I18n;

/** A translated version has the sections and items of the English one, and the latest release is at least in Italian */
public class ChangelogTranslationsTest {

	private static Map<String, String> shapes(String file) throws Exception {
		Map<String, String> shapes = new LinkedHashMap<>();
		for (Release release : ReleaseNotes.parse(Files.readAllLines(new File(file).toPath(), StandardCharsets.UTF_8))) {
			StringBuilder shape = new StringBuilder(release.date);
			release.getSections().forEach((title, items) -> shape.append(' ').append(title).append('=').append(items.size()));
			shapes.put(release.version, shape.toString());
		}
		return shapes;
	}

	@Test
	public void translationsFollowTheEnglishNotes() throws Exception {
		Map<String, String> english = shapes("CHANGELOG.md");
		for (I18n.Language language : I18n.LANGUAGES) {
			File translation = new File("CHANGELOG_" + language.code + ".md");
			if (!"en".equals(language.code) && translation.isFile()) {
				shapes(translation.getName()).forEach((version, shape) -> assertEquals(translation + " " + version, english.get(version), shape));
			}
		}
	}

	@Test
	public void latestReleaseIsAlsoInItalian() throws Exception {
		String latest = shapes("CHANGELOG.md").keySet().iterator().next();
		assertTrue("add " + latest + " to CHANGELOG_it.md", shapes("CHANGELOG_it.md").containsKey(latest));
	}
}
