package screept.gui.vault;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import gui.commons.utils.Csv;
import resources.GeneralConfig;
import screept.crypter.engine.CipherLayer;
import screept.crypter.engine.CryptoException;
import screept.crypter.engine.CryptoProfile;
import screept.crypter.engine.KdfAlgorithm;

public class VaultTest {

	private static final char[] MASTER = "correct horse battery staple".toCharArray();

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private CryptoProfile real;
	private File file;
	private Vault vault;

	@Before
	public void newVault() throws Exception {
		real = Vault.profile;
		CryptoProfile standard = CryptoProfile.standard();
		Vault.profile = CryptoProfile.of(KdfAlgorithm.PBKDF2_SHA256, 1000, standard.getLayers().toArray(new CipherLayer[0]));
		file = new File(tmp.getRoot(), "home" + Vault.EXTENSION);
		vault = Vault.create(file, MASTER);
	}

	@After
	public void restore() {
		Vault.profile = real;
	}

	private VaultEntry login(String title, String password) throws Exception {
		VaultEntry e = VaultEntry.of(VaultEntry.Type.LOGIN, title);
		e.username = "alice";
		e.password = password;
		e.url = "https://example.org";
		e.notes = "line one\nline two, with a comma and a \"quote\"";
		vault.put(e);
		vault.save();
		return e;
	}

	@Test
	public void theStrongestProfileIsTheDefault() {
		assertEquals(CryptoProfile.ultra().describe(), real.describe());
	}

	@Test
	public void theLibraryIsNotInTheApplicationFolder() {
		assertTrue(Vault.libraryDir().getAbsolutePath().startsWith(new File(GeneralConfig.USER_PRIVATE_DATA_DIR).getAbsolutePath()));
	}

	@Test
	public void whatIsSavedComesBack() throws Exception {
		login("mail", "s3cret-pass");
		List<VaultEntry> read = Vault.open(file, MASTER).entries();
		assertEquals(1, read.size());
		assertEquals("mail", read.get(0).title);
		assertEquals("s3cret-pass", read.get(0).password);
		assertEquals("alice", read.get(0).username);
	}

	@Test
	public void nothingIsReadableOnDisk() throws Exception {
		login("unmistakable-title", "unmistakable-password");
		String raw = new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1);
		for (String clear : new String[] { "unmistakable", "alice", "example.org" }) {
			assertFalse(clear, raw.contains(clear));
		}
		assertArrayEquals("no partial or backup files are left around", new String[] { file.getName() }, tmp.getRoot().list());
	}

	@Test(expected = CryptoException.class)
	public void aWrongPasswordDoesNotOpenIt() throws Exception {
		Vault.open(file, "not the password".toCharArray());
	}

	@Test
	public void anAlteredFileDoesNotOpen() throws Exception {
		login("mail", "x");
		byte[] bytes = Files.readAllBytes(file.toPath());
		bytes[bytes.length - 5] ^= 1;
		Files.write(file.toPath(), bytes);
		try {
			Vault.open(file, MASTER);
			fail();
		} catch (CryptoException expected) {
			// authenticated encryption
		}
	}

	@Test
	public void anExistingFileIsNotReplacedByANewVault() throws Exception {
		login("mail", "x");
		try {
			Vault.create(file, MASTER);
			fail();
		} catch (IOException expected) {
			assertEquals(1, Vault.open(file, MASTER).entries().size());
		}
	}

	@Test
	public void updateAndDelete() throws Exception {
		VaultEntry e = login("mail", "old");
		e.password = "new";
		vault.put(e);
		vault.save();
		assertEquals(1, vault.entries().size());
		assertEquals("new", Vault.open(file, MASTER).entries().get(0).password);
		vault.remove(e.id);
		vault.save();
		assertTrue(Vault.open(file, MASTER).entries().isEmpty());
	}

	@Test
	public void keyImagesKeepTheirBytes() throws Exception {
		VaultEntry e = VaultEntry.of(VaultEntry.Type.KEY_IMAGE, "key");
		e.fileName = "key.png";
		e.file = new byte[] { 1, 2, 3, 0, -1 };
		vault.put(e);
		vault.save();
		assertArrayEquals(new byte[] { 1, 2, 3, 0, -1 }, Vault.open(file, MASTER).entries().get(0).file);
	}

	@Test
	public void lockingForgetsEverything() throws Exception {
		login("mail", "x");
		vault.lock();
		assertTrue(vault.entries().isEmpty());
		assertFalse(vault.isMaster(MASTER));
		try {
			vault.save();
			fail("a locked vault must not overwrite its file with nothing");
		} catch (IOException expected) {
			assertEquals(1, Vault.open(file, MASTER).entries().size());
		}
	}

	@Test
	public void changingTheMasterPassword() throws Exception {
		login("mail", "x");
		char[] next = "another long master phrase".toCharArray();
		vault.changeMaster(next);
		assertEquals(1, Vault.open(file, next).entries().size());
		try {
			Vault.open(file, MASTER);
			fail();
		} catch (CryptoException expected) {
			// the old one no longer opens it
		}
	}

	@Test
	public void encryptedExportOpensWithTheSamePassword() throws Exception {
		login("mail", "x");
		File out = new File(tmp.newFolder(), "copy" + Vault.EXTENSION);
		vault.exportEncrypted(out);
		assertEquals("mail", Vault.open(out, MASTER).entries().get(0).title);
	}

	@Test
	public void decryptedExportAndImportRoundTrip() throws Exception {
		VaultEntry e = login("mail", "p,a\"ss");
		File csv = new File(tmp.newFolder(), "out.csv");
		vault.exportDecrypted(csv);
		Vault other = Vault.create(new File(tmp.newFolder(), "other" + Vault.EXTENSION), MASTER);
		assertEquals(1, other.importDecrypted(csv));
		assertEquals(e.password, other.entries().get(0).password);
		assertEquals(e.notes, other.entries().get(0).notes);
	}

	@Test
	public void aBrokenCsvImportsNothing() throws Exception {
		File csv = tmp.newFile("bad.csv");
		Files.write(csv.toPath(), "type,title,username,password,url,notes,fileName,fileBase64\nLOGIN,ok,,,,,,\nLOGIN,short\n".getBytes(StandardCharsets.UTF_8));
		try {
			vault.importDecrypted(csv);
			fail();
		} catch (IOException expected) {
			assertTrue(vault.entries().isEmpty());
		}
	}

	/** The user is told that the import failed and tries again: nothing twice */
	@Test
	public void anImportThatCannotBeWrittenAddsNothing() throws Exception {
		login("mail", "x");
		File csv = new File(tmp.newFolder(), "out.csv"), copy = new File(tmp.newFolder(), "copy" + Vault.EXTENSION), gone = tmp.newFolder();
		vault.exportDecrypted(csv);
		vault.exportEncrypted(copy);
		Vault target = Vault.create(new File(gone, "v" + Vault.EXTENSION), MASTER);
		assertTrue(target.file().delete() && gone.delete());
		for (boolean clear : new boolean[] { true, false }) {
			try {
				if (clear) {
					target.importDecrypted(csv);
				} else {
					target.importEncrypted(copy, MASTER);
				}
				fail();
			} catch (IOException expected) {
				assertTrue(target.entries().isEmpty());
			}
		}
	}

	/** "Wrong password" for a file that cannot be reached makes the user think the vault is lost */
	@Test
	public void onlyAWrongPasswordIsCalledSo() {
		String wrong = various.common.light.i18n.I18n.t("vault.wrong_password");
		assertEquals(wrong, VaultFrame.reason(new screept.crypter.engine.CryptoException("x")));
		assertEquals("in use", VaultFrame.reason(new IOException("in use")));
		assertFalse(wrong.equals(VaultFrame.reason(new OutOfMemoryError())));
	}

	@Test
	public void importingAVaultMergesByIdAndKeepsTheNewest() throws Exception {
		VaultEntry e = login("mail", "old");
		File copy = new File(tmp.newFolder(), "copy" + Vault.EXTENSION);
		vault.exportEncrypted(copy);
		assertEquals("same entries: nothing to do", 0, vault.importEncrypted(copy, MASTER));
		Thread.sleep(5);
		Vault other = Vault.open(copy, MASTER);
		VaultEntry newer = other.entries().get(0);
		newer.password = "newer";
		other.put(newer);
		other.save();
		assertEquals(1, vault.importEncrypted(copy, MASTER));
		assertEquals(1, vault.entries().size());
		assertEquals("newer", vault.entries().get(0).password);
		assertEquals(e.id, vault.entries().get(0).id);
	}

	/** Two ScreepT, or the same vault in a synced folder: the last one to save must not delete what the other added */
	@Test
	public void twoOpenCopiesOfAVaultKeepTheEntriesOfBoth() throws Exception {
		login("shared", "1");
		VaultEntry gone = login("deleted here", "2");
		Vault other = Vault.open(file, MASTER);
		VaultEntry theirs = VaultEntry.of(VaultEntry.Type.LOGIN, "theirs");
		other.put(theirs);
		other.save();
		vault.remove(gone.id);
		login("mine", "3");
		List<String> titles = new java.util.ArrayList<String>();
		for (VaultEntry e : Vault.open(file, MASTER).entries()) {
			titles.add(e.title);
		}
		assertEquals(java.util.Arrays.asList("mine", "shared", "theirs"), titles);
	}

	/** The file changed and our password does not open it any more: both copies stay, and the old password does not open the vault again */
	@Test
	public void aFileWithAnotherMasterIsNotOverwritten() throws Exception {
		login("mine", "1");
		Vault other = Vault.open(file, MASTER);
		char[] theirMaster = "another correct horse battery".toCharArray();
		other.changeMaster(theirMaster);
		login("mine too", "2");
		assertEquals(1, Vault.open(file, theirMaster).entries().size());
		File ours = new File(tmp.getRoot(), "home(1)" + Vault.EXTENSION);
		assertEquals(2, Vault.open(ours, MASTER).entries().size());
		assertEquals(file, vault.takeLeft());
		login("again", "3"); // the next ones in the same file, told once
		assertEquals(3, Vault.open(ours, MASTER).entries().size());
		assertNull(vault.takeLeft());
		assertEquals(2, Vault.library(tmp.getRoot()).size());
	}

	@Test
	public void aLockedVaultExportsNothingInsteadOfAnEmptyFile() throws Exception {
		login("mail", "1");
		vault.lock();
		File csv = new File(tmp.getRoot(), "out.csv");
		try {
			vault.exportDecrypted(csv);
			fail();
		} catch (IOException expected) {
			assertFalse(csv.exists());
		}
	}

	@Test
	public void theCsvNeverReplacesTheVaultItself() throws Exception {
		login("mail", "1");
		try {
			vault.exportDecrypted(file);
			fail();
		} catch (IOException expected) {
			assertEquals(1, Vault.open(file, MASTER).entries().size());
		}
	}

	/** Saved again by a spreadsheet: semicolons, a mark at the beginning or the old encoding, an empty line at the end */
	@Test
	public void aCsvSavedByASpreadsheetIsImported() throws Exception {
		String csv = "type;title;username;password;url;notes;fileName;fileBase64\r\nLOGIN;caff\u00e8;al;p\u00e0ss,1;;\"a;b\";;\r\n\r\n";
		File utf8 = tmp.newFile(), ansi = tmp.newFile();
		Files.write(utf8.toPath(), ("\uFEFF" + csv).getBytes(StandardCharsets.UTF_8));
		Files.write(ansi.toPath(), csv.getBytes("windows-1252"));
		for (File f : new File[] { utf8, ansi }) {
			Vault target = Vault.create(new File(tmp.newFolder(), "v" + Vault.EXTENSION), MASTER);
			assertEquals(1, target.importDecrypted(f));
			assertEquals("p\u00e0ss,1", target.entries().get(0).password);
			assertEquals("a;b", target.entries().get(0).notes);
		}
	}

	// ------------------------------------------------------------------ the window

	private static final class Frame extends VaultFrame {
		private static final long serialVersionUID = 1L;
		int answer = javax.swing.JOptionPane.CANCEL_OPTION;
		int asked;
		Runnable meanwhile = () -> { };
		final List<String> told = new java.util.ArrayList<String>();

		@Override
		void tellSavedApart(String message) {
			told.add(message);
		}

		@Override
		int askUnsaved() {
			asked++;
			meanwhile.run();
			return answer;
		}
	}

	private Frame frame() throws Exception {
		org.junit.Assume.assumeFalse(java.awt.GraphicsEnvironment.isHeadless());
		Frame[] f = new Frame[1];
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			f[0] = new Frame();
			f[0].show(vault);
		});
		return f[0];
	}

	@Test
	public void lockAsksBeforeLosingWhatWasTyped() throws Exception {
		VaultEntry e = login("mail", "old");
		Frame f = frame();
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			f.edit(e);
			f.leaveEntry(f::lock);
		});
		assertEquals("nothing typed, nothing asked", 0, f.asked);
		assertNull(f.vault);

		vault = Vault.open(file, MASTER);
		VaultEntry again = vault.entries().get(0);
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			f.show(vault);
			f.edit(again);
			f.password.setText("new");
			f.leaveEntry(f::lock); // cancel
			assertEquals(vault, f.vault);
			assertEquals("new", new String(f.password.getPassword()));
			f.answer = javax.swing.JOptionPane.YES_OPTION;
			f.leaveEntry(f::lock);
		});
		waitFor(() -> f.vault == null);
		assertEquals("new", Vault.open(file, MASTER).entries().get(0).password);
		javax.swing.SwingUtilities.invokeAndWait(f::dispose);
	}

	/** Left alone it locks itself: the saved entry stays as it was, what was being typed is kept beside it */
	@Test
	public void theLockOfAnUnattendedVaultKeepsADraft() throws Exception {
		VaultEntry e = login("mail", "old");
		Frame f = frame();
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			f.edit(e);
			f.password.setText("half typ");
			f.lockAlone();
		});
		assertNull(f.vault);
		assertEquals(0, f.asked);
		List<VaultEntry> saved = Vault.open(file, MASTER).entries();
		assertEquals(2, saved.size());
		assertEquals("old", saved.get(0).password);
		assertEquals("half typ", saved.get(1).password);
		javax.swing.SwingUtilities.invokeAndWait(f::dispose);
	}

	@Test
	public void theUserIsToldThatTheVaultIsNowInAnotherFile() throws Exception {
		VaultEntry e = login("mail", "old");
		Frame f = frame();
		Vault.open(file, MASTER).changeMaster("another correct horse battery".toCharArray());
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			f.edit(e);
			f.password.setText("new");
			f.saveEntry();
		});
		waitFor(() -> !f.told.isEmpty());
		assertEquals(1, f.told.size());
		assertTrue(f.told.get(0), f.told.get(0).contains("home(1)"));
		javax.swing.SwingUtilities.invokeAndWait(f::dispose);
	}

	/** ScreepT is closing, the question is open and the time of the lock comes: the draft is already saved, "Yes" has nothing left to do */
	@Test
	public void aLockDuringTheQuestionOfTheExitLosesNothing() throws Exception {
		VaultEntry e = login("mail", "old");
		Frame f = frame();
		java.lang.reflect.Field instance = VaultFrame.class.getDeclaredField("instance");
		instance.setAccessible(true);
		instance.set(null, f);
		try {
			javax.swing.SwingUtilities.invokeAndWait(() -> {
				f.addNotify();
				f.edit(e);
				f.password.setText("half typ");
				f.answer = javax.swing.JOptionPane.YES_OPTION;
				f.meanwhile = f::lockAlone;
				assertTrue(VaultFrame.confirmUnsavedEntry());
			});
			assertEquals(1, f.asked);
			assertEquals("half typ", Vault.open(file, MASTER).entries().get(1).password);
		} finally {
			instance.set(null, null);
			javax.swing.SwingUtilities.invokeAndWait(f::dispose);
		}
	}

	@Test
	public void theSearchDoesNotLookInsidePasswords() throws Exception {
		VaultEntry e = login("mail", "findme");
		assertTrue(e.matches("MAIL"));
		assertFalse(e.matches("findme"));
	}

	@Test
	public void thePickerOffersOnlyPasswords() throws Exception {
		login("mail", "x");
		login("empty", "");
		vault.put(VaultEntry.of(VaultEntry.Type.NOTE, "note"));
		List<VaultEntry> offered = VaultPicker.offered(vault.entries(), "");
		assertEquals(1, offered.size());
		assertEquals("mail", offered.get(0).title);
		assertTrue(VaultPicker.offered(vault.entries(), "bank").isEmpty());
	}

	/** Until the background work of the picker is over */
	private static void waitFor(java.util.concurrent.Callable<Boolean> done) throws Exception {
		long end = System.currentTimeMillis() + 15000;
		boolean[] ok = new boolean[1];
		while (!ok[0] && System.currentTimeMillis() < end) {
			Thread.sleep(30);
			javax.swing.SwingUtilities.invokeAndWait(() -> {
				try {
					ok[0] = done.call();
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
			});
		}
		assertTrue("not finished in time", ok[0]);
	}

	@Test
	public void thePickerRefusesAWrongMasterThenGivesTheChosenPassword() throws Exception {
		org.junit.Assume.assumeFalse(java.awt.GraphicsEnvironment.isHeadless());
		login("bank", "first-pass");
		login("mail", "second-pass");
		VaultPicker.Chooser[] c = new VaultPicker.Chooser[1];
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			c[0] = new VaultPicker.Chooser(null, java.util.Collections.singletonList(file));
			c[0].pack();
			assertTrue("a combo as high as a combo", c[0].names.getPreferredSize().height < 50);
			c[0].master.setText("not the password");
			c[0].unlock();
			assertFalse("one attempt at a time", c[0].unlock.isEnabled());
		});
		waitFor(() -> c[0].unlock.isEnabled());
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			assertEquals("error", c[0].master.getClientProperty("JComponent.outline"));
			assertTrue(c[0].model.isEmpty());
			c[0].master.setText(new String(MASTER));
			c[0].unlock();
		});
		waitFor(() -> c[0].model.size() == 2);
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			c[0].search.setText("nothing like this");
			assertFalse(c[0].insert.isEnabled());
			c[0].search.setText("mail");
			assertTrue(c[0].insert.isEnabled());
			c[0].insert.doClick();
		});
		assertEquals("second-pass", new String(c[0].chosen));
		assertFalse("closed", c[0].isDisplayable());
		assertTrue("nothing left behind", c[0].model.isEmpty());
	}

	@Test
	public void masterPasswordRules() {
		assertEquals("vault.master_weak", VaultFrame.masterProblem("short".toCharArray(), "short".toCharArray()));
		assertEquals("vault.master_mismatch", VaultFrame.masterProblem(MASTER, "correct horse battery stapl".toCharArray()));
		assertNull(VaultFrame.masterProblem(MASTER, MASTER.clone()));
	}

	@Test
	public void listsTheVaultFilesOfAFolder() throws Exception {
		tmp.newFile("notes.txt");
		assertEquals(Arrays.asList(file), Vault.library(tmp.getRoot()));
		assertNotNull(Vault.library(new File(tmp.getRoot(), "missing")));
	}

	@Test
	public void csvQuotingAndSeparators() {
		List<List<String>> rows = Csv.parse("a,\"b,1\",\"c\"\"d\"\r\n\"multi\nline\",,z", ',');
		assertEquals(Arrays.asList("a", "b,1", "c\"d"), rows.get(0));
		assertEquals(Arrays.asList("multi\nline", "", "z"), rows.get(1));
		assertEquals(';', Csv.guessSeparator("a;b;c\n1,2,3,4"));
		assertEquals('\t', Csv.guessSeparator("a\tb\nx"));
	}
}
