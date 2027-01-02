package screept.gui.panels;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.Test;

import screept.crypter.om.CrypterResultDTO;

/** A false "success" is the worst bug a crypter can have: the user deletes the originals */
public class CrypterBatchOutcomeTest {

	@Test
	public void theGoodResultsAreCountedAndTheFilesLeftOutAreListed() {
		CrypterBatchOutcome outcome = new CrypterBatchOutcome();
		CrypterResultDTO good = new CrypterResultDTO(true, false);
		good.report.skipped.add("sub/plain.txt");
		outcome.record(new java.io.File("a"), good);
		outcome.record(new java.io.File("b"), new CrypterResultDTO(false, false));
		assertEquals(1, outcome.succeeded());
		assertTrue(outcome.skippedReport(), outcome.skippedReport().contains("sub/plain.txt"));
	}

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

	/** What went wrong with a file is told in the language of the user: every message of the engine must be in the packs */
	@Test
	public void theReasonsOfTheEngineAreTranslated() throws Exception {
		java.util.List<String> internal = java.util.Arrays.asList("ChaCha20 needs", "Chunk too big", "Cipher failure", "I/O error", "Key derivation failed", "Missing key",
				"SHA-256 missing", "Shuffle failure", "Source not found", "The file is too big for this chunk", "Too short", "Unknown key derivation", "Public key files are opened",
				"Cannot extract the decrypted", "Choose 1 to", "Interrupted");
		java.util.regex.Pattern thrown = java.util.regex.Pattern.compile("new CryptoException\\(\"([^\"]+)\"(?:\\s*[,)]|(\\s*\\+))");
		String before = various.common.light.i18n.I18n.getLanguage();
		StringBuilder missing = new StringBuilder();
		int seen = 0;
		try {
			various.common.light.i18n.I18n.setLanguage("it");
			for (File source : new File("../ScreepT_Crypter/src/main/java/screept/crypter/engine").listFiles((dir, name) -> name.endsWith(".java") && !name.matches("(Noise|SecureLink).*") /* protocol of the chat */)) {
				java.util.regex.Matcher m = thrown.matcher(new String(java.nio.file.Files.readAllBytes(source.toPath()), java.nio.charset.StandardCharsets.UTF_8));
				while (m.find()) {
					String text = m.group(1);
					seen++;
					if (m.group(2) == null && various.common.light.i18n.I18n.tr(text).equals(text) && internal.stream().noneMatch(text::startsWith)) {
						missing.append("\n").append(source.getName()).append(": ").append(text);
					}
				}
			}
			assertEquals("", missing.toString());
			assertTrue("messages found: " + seen, seen > 30);
			String split = various.common.light.i18n.I18n.tr("The data is split over 3 pictures and 2 are missing or damaged (copy 1, 3): put all the copies in the same folder");
			assertTrue(split, split.startsWith("I dati sono distribuiti su 3 immagini") && split.contains("(copia 1, 3)"));
			String capacity = various.common.light.i18n.I18n.tr("The picture can hide at most 57 KB, the encrypted data is 151 KB: choose a bigger picture or less data");
			assertTrue(capacity, capacity.contains("57 KB, i dati cifrati sono 151 KB"));
		} finally {
			various.common.light.i18n.I18n.setLanguage(before);
		}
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
