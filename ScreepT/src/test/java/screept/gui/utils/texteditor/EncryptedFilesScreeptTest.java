package screept.gui.utils.texteditor;

import static org.junit.Assert.assertArrayEquals;
import screept.crypter.engine.FileCrypter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import screept.crypter.engine.CryptoEngine;
import screept.crypter.engine.CryptoException;
import screept.crypter.engine.CryptoKey;
import screept.crypter.engine.CryptoProfile;

/**
 * Encrypted files in the editor: recognising them, and the wait window that appears while the key is derived (about a second):
 * it must appear on the interface thread, close by itself when the work ends and hand back the result or the failure.
 */
public class EncryptedFilesScreeptTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** Only the windows opened over {@code owner}: those of the other tests come and go meanwhile */
	private static int visibleWindows(Window owner) {
		int n = 0;
		for (Window w : owner.getOwnedWindows()) {
			if (w.isShowing()) {
				n++;
			}
		}
		return n;
	}

	@Test
	public void onlyFilesInTheCrypterFormatAreRecognised() throws Exception {
		EncryptedFilesScreepT support = new EncryptedFilesScreepT(null, () -> false);
		File plain = tmp.newFile("plain.txt");
		Files.write(plain.toPath(), "just text, long enough to be bigger than the header".getBytes(StandardCharsets.UTF_8));
		assertFalse(support.isEncrypted(plain));
		assertFalse("empty file", support.isEncrypted(tmp.newFile("empty.txt")));
		assertFalse("missing file", support.isEncrypted(new File(tmp.getRoot(), "missing.bin")));

		File secret = tmp.newFile("secret.enc");
		Files.write(secret.toPath(), CryptoEngine.encrypt("hello".getBytes(StandardCharsets.UTF_8), CryptoKey.of("password-123".toCharArray()), CryptoProfile.standard()));
		assertTrue(support.isEncrypted(secret));
	}

	/** A file made by Creept, opened and saved by the file editor, must still open with DeCreept */
	@Test
	public void aFileEditedAndSavedInTheEditorStillDecrypts() throws Exception {
		StringBuilder text = new StringBuilder("\uFEFFperch\u00e9 cos\u00ec \u20ac \u4f60\u597d \ud83d\udc08\r\n");
		while (text.length() < 3 * 1024 * 1024) {
			text.append("una riga con accenti \u00e0\u00e8\u00ec\u00f2\u00f9 numero ").append(text.length()).append("\r\n");
		}
		File src = tmp.newFile("notes.txt");
		Files.write(src.toPath(), text.toString().getBytes(StandardCharsets.UTF_8));
		CryptoKey key = CryptoKey.of("password-123".toCharArray());
		File scpt = FileCrypter.encrypt(src, tmp.newFolder("enc"), key, CryptoProfile.standard(), FileCrypter.OutputMode.values()[0]);

		byte[] onDisk = Files.readAllBytes(scpt.toPath());
		String opened = new String(CryptoEngine.decrypt(onDisk, key), StandardCharsets.UTF_8);
		assertEquals(text.toString(), opened);

		String edited = opened + "riga nuova, scritta nell'editor: \u00f1 \u00df \u65e5\u672c\r\n";
		Class<?> type = Class.forName(EncryptedFilesScreepT.class.getName() + "$CryptoBinding");
		java.lang.reflect.Constructor<?> make = type.getDeclaredConstructor(CryptoKey.class, CryptoProfile.class, java.awt.Component.class);
		make.setAccessible(true);
		gui.texteditor.commons.encrypted.EncryptedFileSupport.Binding binding = (gui.texteditor.commons.encrypted.EncryptedFileSupport.Binding) make
				.newInstance(key, CryptoEngine.readProfile(java.util.Arrays.copyOf(onDisk, 256)), null);
		binding.write(edited, scpt);

		File decrypted = FileCrypter.decrypt(scpt, tmp.newFolder("dec"), key);
		assertArrayEquals(edited.getBytes(StandardCharsets.UTF_8), Files.readAllBytes(decrypted.toPath()));
	}

	private static gui.texteditor.commons.encrypted.EncryptedFileSupport.Binding binding(String password) throws Exception {
		Class<?> type = Class.forName(EncryptedFilesScreepT.class.getName() + "$CryptoBinding");
		java.lang.reflect.Constructor<?> make = type.getDeclaredConstructor(CryptoKey.class, CryptoProfile.class, java.awt.Component.class);
		make.setAccessible(true);
		return (gui.texteditor.commons.encrypted.EncryptedFileSupport.Binding) make.newInstance(CryptoKey.of(password.toCharArray()), CryptoProfile.standard(), null);
	}

	@Test
	public void aSaveThatFailsLeavesTheOldFileAndNothingElse() throws Exception {
		File file = tmp.newFile("secret.scpt");
		binding("password-123").write("old", file);
		byte[] before = Files.readAllBytes(file.toPath());
		assertTrue(new File(tmp.getRoot(), "secret.scpt~.tmp").mkdir()); // it cannot be written
		try {
			binding("password-123").write("new", file);
			org.junit.Assert.fail();
		} catch (java.io.IOException expected) {
			assertArrayEquals(before, Files.readAllBytes(file.toPath()));
		}
		binding("password-123").write("new", file); // and the next one works
		assertEquals("new", new String(CryptoEngine.decrypt(Files.readAllBytes(file.toPath()), CryptoKey.of("password-123".toCharArray())), StandardCharsets.UTF_8));
		assertEquals(1, tmp.getRoot().list().length);
	}

	/** Linux and Mac (on Windows only with the rights to make links) */
	@Test
	public void throughALinkTheRealFileIsSaved() throws Exception {
		File real = tmp.newFile("real.scpt"), link = new File(tmp.getRoot(), "link.scpt");
		try {
			Files.createSymbolicLink(link.toPath(), real.toPath());
		} catch (java.io.IOException | UnsupportedOperationException noRights) {
			Assume.assumeNoException(noRights);
		}
		binding("password-123").write("new", link);
		assertTrue(Files.isSymbolicLink(link.toPath()));
		assertTrue(CryptoEngine.isEngineData(Files.readAllBytes(real.toPath())));
	}

	/** The header of a file for several people is long: cut, it was taken for a damaged file */
	@Test
	public void aFileForPublicKeysAsksForNoPassword() throws Exception {
		java.util.List<byte[]> people = new java.util.ArrayList<byte[]>();
		for (int i = 0; i < 5; i++) {
			people.add(screept.crypter.engine.Identity.generate().publicKey());
		}
		byte[] sealed = CryptoEngine.encrypt("hello".getBytes(StandardCharsets.UTF_8), CryptoKey.of(new char[0]).withRecipients(people), CryptoProfile.forRecipients());
		assertEquals(various.common.light.i18n.I18n.t("crypterr.for_public_keys"), EncryptedFilesScreepT.needsMoreThanAPassword(CryptoEngine.readProfile(sealed)));
		assertEquals(various.common.light.i18n.I18n.t("enc.key_image_needed"), EncryptedFilesScreepT.needsMoreThanAPassword(CryptoProfile.withKeyImage()));
		assertEquals(null, EncryptedFilesScreepT.needsMoreThanAPassword(CryptoProfile.standard()));
	}

	@Test
	public void onlyAWrongPasswordIsCalledSo() throws Exception {
		String wrong = various.common.light.i18n.I18n.t("enc.wrong_password");
		assertEquals(wrong, EncryptedFilesScreepT.reason(new screept.crypter.engine.CryptoException("x")));
		assertTrue(EncryptedFilesScreepT.reason(new java.io.IOException("in use")).contains("in use"));
		assertTrue(EncryptedFilesScreepT.reason(new IllegalStateException(new OutOfMemoryError("heap"))).contains("heap"));
		assertFalse(EncryptedFilesScreepT.reason(new java.io.IOException("in use")).contains(wrong));
	}

	@Test
	public void sessionRestoreNeverAsksForAPassword() throws Exception {
		File secret = tmp.newFile("restore.enc");
		Files.write(secret.toPath(), CryptoEngine.encrypt("hello".getBytes(StandardCharsets.UTF_8), CryptoKey.of("password-123".toCharArray()), CryptoProfile.standard()));
		assertEquals("the file just stays closed", null, new EncryptedFilesScreepT(null, () -> true).open(secret));
	}

	@Test
	public void waitWindowShowsWhileTheWorkRunsAndClosesWithItsResult() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		final JFrame frame = new JFrame("owner");
		final AtomicReference<Boolean> shownDuringWork = new AtomicReference<Boolean>(false);
		final AtomicReference<String> result = new AtomicReference<String>();
		try {
			SwingUtilities.invokeAndWait(() -> {
				try {
					result.set(EncryptedFilesScreepT.withWaitCursor(frame, () -> {
						// looked for often: the test run's dialog closer (AutoDialogCloser) answers any modal window after ~300 ms
						for (int i = 0; i < 500 && !shownDuringWork.get(); i++) {
							Thread.sleep(10);
							shownDuringWork.set(visibleWindows(frame) > 0);
						}
						return "derived";
					}));
				} catch (CryptoException e) {
					fail("unexpected " + e);
				}
			});
			assertEquals("and gone afterwards", 0, visibleWindows(frame));
		} finally {
			frame.dispose();
		}
		assertEquals("derived", result.get());
		assertTrue("the wait window was visible during the work", shownDuringWork.get());
	}

	@Test
	public void failuresOfTheWorkReachTheCallerAndStillCloseTheWindow() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		final JFrame frame = new JFrame("owner");
		final AtomicReference<Throwable> caught = new AtomicReference<Throwable>();
		SwingUtilities.invokeAndWait(() -> {
			try {
				EncryptedFilesScreepT.<String>withWaitCursor(frame, () -> {
					throw new CryptoException("wrong password");
				});
			} catch (Throwable t) {
				caught.set(t);
			}
		});
		assertTrue(String.valueOf(caught.get()), caught.get() instanceof CryptoException);
		assertEquals(0, visibleWindows(frame));
		frame.dispose();
	}

	@Test
	public void outsideTheInterfaceThreadTheWorkJustRuns() throws Exception {
		assertEquals("plain", EncryptedFilesScreepT.withWaitCursor(null, () -> "plain"));
	}
}
