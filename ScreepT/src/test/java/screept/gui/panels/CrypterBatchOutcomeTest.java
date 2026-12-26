package screept.gui.panels;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.Test;

import screept.crypter.om.CrypterResultDTO;

/** A false "success" is the worst bug a crypter can have: the user deletes the originals */
public class CrypterBatchOutcomeTest {

	private static CrypterResultDTO ok() {
		return new CrypterResultDTO(true, false);
	}

	private static CrypterResultDTO ko() {
		return new CrypterResultDTO(false, false);
	}

	private final CrypterBatchOutcome outcome = new CrypterBatchOutcome();

	private void record(String name, CrypterResultDTO result) {
		outcome.record(new File(name), result);
	}

	@Test
	public void allFilesOk() {
		record("a.txt", ok());
		record("b.txt", ok());
		assertTrue(outcome.result().resultOK);
		assertEquals("", outcome.failureReport());
	}

	@Test
	public void aFailureInTheMiddleIsNotHiddenByTheLastFile() {
		record("a.txt", ok());
		record("broken.txt", ko());
		record("c.txt", ok());
		assertFalse(outcome.result().resultOK);
		assertTrue(outcome.failureReport().contains("broken.txt"));
		assertFalse(outcome.failureReport().contains("c.txt"));
	}

	@Test
	public void theReasonIsTold() {
		CrypterResultDTO wrong = ko();
		wrong.failure = "Wrong password or key image, or the file is damaged or has been modified";
		record("a.scpt", wrong);
		assertTrue(outcome.failureReport().contains(various.common.light.i18n.I18n.tr(wrong.failure)));
		record("b.scpt", ok());
		assertTrue(outcome.failureReport().contains("a.scpt: "));
	}

	@Test
	public void aFailureOnTheFirstFile() {
		record("a.txt", ko());
		record("b.txt", ok());
		assertFalse(outcome.result().resultOK);
	}

	@Test
	public void anExceptionOrAMissingFileIsAFailure() {
		record("a.txt", null);
		record("b.txt", ok());
		assertFalse(outcome.result().resultOK);
	}

	@Test
	public void interruptionIsKept() {
		record("a.txt", new CrypterResultDTO(false, true));
		assertTrue(outcome.isInterrupted());
		assertTrue(outcome.result().interrupted);
		assertFalse(outcome.result().resultOK);
	}

	@Test
	public void interruptedNeverCountsAsSuccess() {
		record("a.txt", new CrypterResultDTO(true, true));
		assertFalse(outcome.result().resultOK);
	}

	@Test
	public void noFilesIsNotASuccess() {
		assertFalse(outcome.result().resultOK);
	}

	@Test
	public void theReportIsCapped() {
		for (int i = 0; i < 40; i++) {
			record("f" + i, ko());
		}
		assertTrue(outcome.failureReport().contains("+25"));
	}

	/** Files made by the old key image modes are folders of PNG files: their mode must be selectable to open them. */
	@org.junit.Test
	public void oldFilesBringTheLegacyModesBack() {
		java.io.File fixtures = new java.io.File("../ScreepT_Crypter/src/test/resources/compat/0.9.102/encrypted");
		for (String name : new String[] { "ONLY_STEG_file/note.txt", "COMPLETE_file/note.txt" }) {
			java.io.File old = new java.io.File(fixtures, name);
			org.junit.Assert.assertTrue(old.getPath(), old.isDirectory());
			org.junit.Assert.assertTrue(name, CrypterPanel.needsLegacyModes(new java.io.File[] { old }));
		}
		java.io.File[] current = new java.io.File(fixtures, "SECURE_256_file").listFiles();
		org.junit.Assert.assertFalse(CrypterPanel.needsLegacyModes(current));
		org.junit.Assert.assertFalse(CrypterPanel.needsLegacyModes(null));
	}
}
