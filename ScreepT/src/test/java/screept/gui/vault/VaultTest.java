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
