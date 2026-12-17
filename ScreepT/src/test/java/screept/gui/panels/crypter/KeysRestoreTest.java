/**
 *  Copyright (C) 2019-2026 AM-Design-Development - (Alessio Moraschini)
 *  Licensed under the Apache License, Version 2.0
 */
package screept.gui.panels.crypter;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.Color;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.Properties;

import javax.swing.JPasswordField;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.CryptoEngine;
import screept.crypter.engine.CryptoKey;
import screept.crypter.engine.CryptoProfile;
import screept.crypter.engine.Identity;

public class KeysRestoreTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();
	private String previous;

	@Before
	public void useTemporaryFolder() throws Exception {
		previous = System.getProperty(KeysDialog.FOLDER_PROPERTY);
		System.setProperty(KeysDialog.FOLDER_PROPERTY, new File(tmp.getRoot(), "keys").getAbsolutePath());
	}

	@After
	public void restoreProperty() {
		if (previous == null) {
			System.clearProperty(KeysDialog.FOLDER_PROPERTY);
		} else {
			System.setProperty(KeysDialog.FOLDER_PROPERTY, previous);
		}
	}

	@Test
	public void restoreBringsBackKeyAndPeopleAndKeepsTheOtherKey() throws Exception {
		File backup = tmp.newFolder("usb");
		File key = new File(backup, "my_private_key.scptkey");
		Identity old = Identity.generate();
		old.save(key, "backup-password".toCharArray());
		Properties saved = new Properties();
		saved.setProperty("key.Marta", Identity.generate().publicKeyText());
		saved.setProperty("use.Marta", "true");
		try (OutputStream out = new FileOutputStream(new File(backup, "contacts.properties"))) {
			saved.store(out, null);
		}

		try {
			KeysDialog.restore(key, "wrong-password".toCharArray());
			fail("a wrong password must not restore anything");
		} catch (CryptoException expected) {
			assertTrue(!KeysDialog.identityFile().exists());
		}

		KeysDialog.folder().mkdirs();
		Identity.generate().save(KeysDialog.identityFile(), "other-password".toCharArray());
		KeysDialog.restore(key, "backup-password".toCharArray());

		assertArrayEquals(Files.readAllBytes(key.toPath()), Files.readAllBytes(KeysDialog.identityFile().toPath()));
		assertEquals(old.publicKeyText(), KeysDialog.loadStore().getProperty("my.public"));
		assertEquals(1, KeysDialog.selectedCount());
		assertEquals("the key that was there is kept", 2, KeysDialog.folder().list((d, n) -> n.endsWith(".scptkey")).length);
	}

	@Test
	public void addingPostQuantumKeepsTheOldFilesOpening() throws Exception {
		char[] password = "old-password".toCharArray();
		KeysDialog.folder().mkdirs();
		byte[] head = "SCREEPT-IDENTITY-1\n".getBytes("US-ASCII");
		byte[] plain = java.util.Arrays.copyOf(head, head.length + 32);
		new java.util.Random(5).nextBytes(java.util.Arrays.copyOfRange(plain, head.length, plain.length));
		plain[head.length + 3] = 77;
		Files.write(KeysDialog.identityFile().toPath(), CryptoEngine.encrypt(plain, CryptoKey.of(password), CryptoProfile.standard()));
		Identity classic = Identity.load(KeysDialog.identityFile(), password);
		assertTrue(classic.publicKeyText().startsWith("scpt1"));
		byte[] sentBefore = CryptoEngine.encrypt(new byte[9], CryptoKey.of(new char[0]).withRecipients(java.util.Collections.singletonList(classic.publicKey())),
				CryptoProfile.forRecipients());

		KeysDialog.addPostQuantum(password);

		Identity now = Identity.load(KeysDialog.identityFile(), password);
		assertTrue(now.isPostQuantum());
		assertEquals(now.publicKeyText(), KeysDialog.loadStore().getProperty("my.public"));
		assertEquals(9, CryptoEngine.decrypt(sentBefore, CryptoKey.of(new char[0]).withIdentity(now)).length);
		assertEquals("the previous file is kept", 2, KeysDialog.folder().list((d, n) -> n.endsWith(".scptkey")).length);
	}

	@Test
	public void passwordTintKeepsTheTextReadableInBothThemes() {
		for (boolean dark : new boolean[] { true, false }) {
			for (String text : new String[] { "", "short", "a-long-enough-password" }) {
				JPasswordField field = new JPasswordField(text);
				PasswordTint.apply(field, dark);
				double a = luminance(field.getForeground()), b = luminance(field.getBackground());
				assertTrue(dark + " " + text, (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05) >= 4.5);
			}
		}
	}

	private static double luminance(Color c) {
		return 0.2126 * linear(c.getRed()) + 0.7152 * linear(c.getGreen()) + 0.0722 * linear(c.getBlue());
	}

	private static double linear(int channel) {
		double v = channel / 255.0;
		return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
	}
}
