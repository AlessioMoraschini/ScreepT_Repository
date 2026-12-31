package screept.general.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;

import various.common.light.i18n.I18n;
import various.common.light.i18n.I18n.Language;

public class ProcessRightsTest {

	private static final String STATUS = "Name:\tjava\nCapInh:\t0000000000000000\nCapEff:\t%s\nSeccomp:\t0\n";

	@After
	public void backToEnglish() {
		I18n.setLanguage("en");
	}

	@Test
	public void windowsAdministrator() {
		ProcessRights rights = ProcessRights.windows(true);
		assertTrue(rights.isElevated());
		assertFalse(rights.canBecomeAdministrator());
		assertEquals("[Administrator] ", rights.titlePrefix());
		assertTrue(rights.description().contains("running as administrator"));
	}

	@Test
	public void windowsNormal() {
		ProcessRights rights = ProcessRights.windows(false);
		assertFalse(rights.isElevated());
		assertTrue(rights.canBecomeAdministrator());
		assertEquals("", rights.titlePrefix());
		assertTrue(rights.description().contains("Restart as administrator"));
	}

	@Test
	public void unixUser() {
		ProcessRights rights = ProcessRights.unix("ann", "uid=1000(ann) gid=1000(ann) groups=1000(ann),27(sudo),12(a<b)", String.format(STATUS, "0000000000000000"));
		assertFalse(rights.isElevated());
		assertFalse(rights.canBecomeAdministrator());
		assertEquals("", rights.titlePrefix());
		String text = rights.description();
		assertTrue(text, text.contains("User: ann (uid 1000)"));
		assertTrue(text, text.contains("Groups: ann, sudo, a&lt;b"));
		assertFalse(text, text.contains("capabilities"));
	}

	@Test
	public void unixRootAndCapabilities() {
		ProcessRights root = ProcessRights.unix("root", "uid=0(root) gid=0(wheel) groups=0(wheel)", "");
		assertTrue(root.isElevated());
		assertEquals("[root] ", root.titlePrefix());
		ProcessRights special = ProcessRights.unix("ann", "uid=1000(ann) gid=1000(ann)", String.format(STATUS, "0000000000000400"));
		assertTrue(special.description(), special.description().contains("0000000000000400"));
	}

	@Test
	public void idNotAvailableIsNeverRoot() {
		ProcessRights rights = ProcessRights.unix("ann", "", "");
		assertFalse(rights.isElevated());
		assertTrue(rights.description().contains("User: ann"));
	}

	/** The title is split on "-" to change its right part */
	@Test
	public void everyLanguageIsReadyForTheTitle() {
		for (Language l : I18n.LANGUAGES) {
			I18n.setLanguage(l.code);
			assertFalse(l.code, ProcessRights.windows(true).titlePrefix().contains("-"));
			assertFalse("id without a text, " + l.code, (ProcessRights.windows(true).description() + ProcessRights.windows(false).description()
					+ ProcessRights.unix("a", "", "").description()).matches("(?s).*rights\\.[a-z].*"));
		}
	}

	@Test
	public void rightsOfThisProcessAreRead() {
		assertNotNull(ProcessRights.current().description());
	}
}
