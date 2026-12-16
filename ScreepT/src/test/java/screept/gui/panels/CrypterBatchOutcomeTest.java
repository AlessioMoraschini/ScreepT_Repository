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
}
