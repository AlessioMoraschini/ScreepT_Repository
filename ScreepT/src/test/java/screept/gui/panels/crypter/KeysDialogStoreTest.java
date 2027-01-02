/**
 *
 * =========================================================================================
 *  Copyright (C) 2019-2020
 *
 *  AM-Design-Development - (Alessio Moraschini)
 * =========================================================================================
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file
 * except in compliance with the License. You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the
 * License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND,
 * either express or implied. See the License for the specific language governing permissions
 * and limitations under the License.
 */
package screept.gui.panels.crypter;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Properties;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import screept.crypter.engine.Identity;
import screept.crypter.impl.manager.CryptoMode;

/** The key store behind "Keys...": own key, people, selection; never the real folder of the user. */
public class KeysDialogStoreTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Before
	public void useTemporaryFolder() {
		System.setProperty(KeysDialog.FOLDER_PROPERTY, tmp.getRoot().getAbsolutePath());
	}

	@After
	public void restore() {
		System.clearProperty(KeysDialog.FOLDER_PROPERTY);
	}

	@Test(timeout = 60000)
	public void recipientsAreMeAndTheTickedPeople() throws Exception {
		Identity me = Identity.generate(), anna = Identity.generate(), bob = Identity.generate();
		me.save(KeysDialog.identityFile(), "my-password".toCharArray());
		Properties p = KeysDialog.loadStore();
		p.setProperty("my.public", me.publicKeyText());
		p.setProperty("key.Anna", anna.publicKeyText());
		p.setProperty("use.Anna", "true");
		p.setProperty("key.Bob = strange: name", bob.publicKeyText());
		p.setProperty("use.Bob = strange: name", "false");
		KeysDialog.saveStore(p);

		assertEquals(2, KeysDialog.contacts(KeysDialog.loadStore()).size());
		assertEquals(1, KeysDialog.selectedCount());
		List<byte[]> r = KeysDialog.recipients(null);
		assertEquals(2, r.size());
		assertArrayEquals(me.publicKey(), r.get(0));
		assertArrayEquals(anna.publicKey(), r.get(1));
		assertTrue(KeysDialog.identityFile().getParentFile().equals(tmp.getRoot()));
	}

	private static byte[] bytes(java.io.File file) throws Exception {
		return java.nio.file.Files.readAllBytes(file.toPath());
	}

	/** A damaged file of the people is not an empty one: new keys would have written it again without them */
	@Test(timeout = 60000)
	public void peopleThatCannotBeReadAreNotOverwritten() throws Exception {
		java.io.File people = new java.io.File(tmp.getRoot(), "contacts.properties");
		java.nio.file.Files.write(people.toPath(), "key.Anna=scpt1xyz\nkey.Bob=\\uZZZZ\n".getBytes("ISO-8859-1"));
		Identity.generate().save(KeysDialog.identityFile(), "my-password".toCharArray());
		byte[] before = bytes(people), key = bytes(KeysDialog.identityFile());
		assertTrue(KeysDialog.contacts(KeysDialog.loadStore()).isEmpty());
		try {
			KeysDialog.replaceKeys("another-password".toCharArray());
			org.junit.Assert.fail();
		} catch (java.io.IOException expected) {
			assertArrayEquals(before, bytes(people));
			assertArrayEquals(key, bytes(KeysDialog.identityFile()));
		}
	}

	/** The private key was already the one of the backup when the people could not be read: no longer a pair with the public one */
	@Test(timeout = 60000)
	public void aRestoreThatFailsChangesNothing() throws Exception {
		Identity mine = Identity.generate();
		mine.save(KeysDialog.identityFile(), "my-password".toCharArray());
		java.io.File backup = new java.io.File(tmp.newFolder("backup"), "my_private_key.scptkey");
		Identity.generate().save(backup, "other-password".toCharArray());
		java.io.File people = new java.io.File(tmp.getRoot(), "contacts.properties");
		java.nio.file.Files.write(people.toPath(), ("my.public=" + mine.publicKeyText() + "\nkey.Anna=\\u12\n").getBytes("ISO-8859-1"));
		byte[] key = bytes(KeysDialog.identityFile());
		failedRestore(backup);
		assertArrayEquals(key, bytes(KeysDialog.identityFile()));

		// readable, but it cannot be written: a folder has the name of the temporary file
		java.nio.file.Files.write(people.toPath(), ("my.public=" + mine.publicKeyText() + "\n").getBytes("ISO-8859-1"));
		tmp.newFolder("contacts.properties.tmp");
		failedRestore(backup);
		assertArrayEquals(key, bytes(KeysDialog.identityFile()));
		assertEquals(0, tmp.getRoot().listFiles((dir, name) -> name.startsWith("my_private_key_2")).length);
	}

	private static void failedRestore(java.io.File backup) throws Exception {
		try {
			KeysDialog.restore(backup, "other-password".toCharArray());
			org.junit.Assert.fail();
		} catch (java.io.IOException expected) {
			// told
		}
	}

	@Test(timeout = 60000)
	public void newKeysKeepTheOldOneAndTheirPublicKeyIsTheRightOne() throws Exception {
		KeysDialog.replaceKeys("first-password".toCharArray());
		String first = Identity.load(KeysDialog.identityFile(), "first-password".toCharArray()).publicKeyText();
		assertEquals(first, KeysDialog.loadStore().getProperty("my.public"));
		KeysDialog.replaceKeys("second-password".toCharArray());
		String second = Identity.load(KeysDialog.identityFile(), "second-password".toCharArray()).publicKeyText();
		assertEquals(second, KeysDialog.loadStore().getProperty("my.public"));
		java.io.File[] old = tmp.getRoot().listFiles((dir, name) -> name.startsWith("my_private_key_2"));
		assertEquals(1, old.length);
		assertEquals(first, Identity.load(old[0], "first-password".toCharArray()).publicKeyText());
		assertEquals("nothing else is left", 3, tmp.getRoot().list().length);
	}

	/** The public key cannot be written: the private one of before comes back, they are a pair */
	@Test(timeout = 60000)
	public void newKeysThatCannotBeCompletedLeaveTheOldPair() throws Exception {
		KeysDialog.replaceKeys("first-password".toCharArray());
		byte[] key = bytes(KeysDialog.identityFile()), people = bytes(new java.io.File(tmp.getRoot(), "contacts.properties"));
		tmp.newFolder("contacts.properties.tmp");
		try {
			KeysDialog.replaceKeys("second-password".toCharArray());
			org.junit.Assert.fail();
		} catch (java.io.IOException expected) {
			assertArrayEquals(key, bytes(KeysDialog.identityFile()));
			assertArrayEquals(people, bytes(new java.io.File(tmp.getRoot(), "contacts.properties")));
			assertEquals("the key, the people, the folder of this test", 3, tmp.getRoot().list().length);
		}
	}

	@Test
	public void legacyModesOnlyDecrypt() {
		for (CryptoMode m : CryptoMode.values()) {
			if (m.profile != null) {
				assertFalse(m + " refused", KeysDialog.refuseLegacyEncryption(null, m));
			}
		}
		assertFalse(KeysDialog.refuseLegacyEncryption(null, null));
	}

	/** In use by another program for a moment (antivirus, backup): it counted as empty, and was written again without the people in it */
	@Test(timeout = 60000)
	public void peopleInUseAreNotLostByARestore() throws Exception {
		org.junit.Assume.assumeTrue(java.io.File.separatorChar == '\\');
		Identity anna = Identity.generate();
		Properties p = KeysDialog.loadStore();
		p.setProperty("key.Anna", anna.publicKeyText());
		KeysDialog.saveStore(p);
		java.io.File backup = new java.io.File(tmp.newFolder("backup"), "my_private_key.scptkey"), people = new java.io.File(tmp.getRoot(), "contacts.properties");
		Identity.generate().save(backup, "a-password".toCharArray());
		byte[] before = bytes(people);
		try (java.nio.channels.FileChannel busy = java.nio.channels.FileChannel.open(people.toPath(), java.nio.file.StandardOpenOption.READ, java.nio.file.StandardOpenOption.WRITE);
				java.nio.channels.FileLock lock = busy.lock()) {
			KeysDialog.restore(backup, "a-password".toCharArray());
		} catch (java.io.IOException told) {
			// the user can try again
		}
		assertArrayEquals(before, bytes(people));
	}
}
