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
