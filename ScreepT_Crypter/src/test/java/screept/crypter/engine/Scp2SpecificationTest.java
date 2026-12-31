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
package screept.crypter.engine;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** What the written specification of the SCP2 format promises, checked on the bytes of real files. */
public class Scp2SpecificationTest {

	/** magic, version, kdf, cost, chunk, number of layers, one layer id */
	private static final int SALT_AT = 13;
	private static final int PREFIX_AT = SALT_AT + 16;
	private static final int FLAGS_AT = PREFIX_AT + 8;

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final CryptoProfile profile = new CryptoProfile(KdfAlgorithm.PBKDF2_SHA256, 1000, 10,
			Arrays.<CipherLayer>asList(CipherAlgorithm.AES_256_GCM));
	private final CryptoKey key = CryptoKey.of("specification".toCharArray());

	private static void refused(String what, byte[] file, CryptoKey key) {
		try {
			CryptoEngine.decrypt(file, key);
		} catch (CryptoException expected) {
			return;
		}
		fail(what + " was accepted");
	}

	/** Version 1 has no commitment: taking it away must not make a version 2 file an acceptable version 1 file. */
	@Test(timeout = 60000)
	public void aVersion2FileCannotBeTurnedIntoVersion1() throws Exception {
		byte[] v2 = CryptoEngine.encrypt("to be downgraded".getBytes("UTF-8"), key, profile);
		int commitmentAt = FLAGS_AT + 1;
		byte[] v1 = Recipients.concat(Arrays.copyOf(v2, FLAGS_AT),
				Arrays.copyOfRange(v2, commitmentAt + CryptoEngine.COMMITMENT_BYTES, v2.length));
		v1[4] = 1;
		assertEquals("the header is a valid version 1 one", KdfAlgorithm.PBKDF2_SHA256, CryptoEngine.readProfile(v1).kdf);
		refused("downgraded file", v1, key);
		byte[] onlyTheNumber = v2.clone();
		onlyTheNumber[4] = 1;
		refused("file with another version number", onlyTheNumber, key);
	}

	/** The files of a folder share salt and so the keys: their nonces must differ, or AES-GCM is broken. */
	@Test(timeout = 60000)
	public void filesOfOneFolderShareTheSaltAndNeverTheNonces() throws Exception {
		File src = tmp.newFolder("many");
		int files = 300;
		for (int i = 0; i < files; i++) {
			Files.write(new File(src, "f" + i).toPath(), new byte[] { 1 });
		}
		File out = FileCrypter.encrypt(src, tmp.newFolder("enc"), key, profile, FileCrypter.OutputMode.PER_FILE_TREE);
		Set<String> salts = new HashSet<String>(), prefixes = new HashSet<String>();
		for (File f : out.listFiles()) {
			byte[] b = Files.readAllBytes(f.toPath());
			salts.add(Arrays.toString(Arrays.copyOfRange(b, SALT_AT, PREFIX_AT)));
			prefixes.add(Arrays.toString(Arrays.copyOfRange(b, PREFIX_AT, FLAGS_AT)));
		}
		assertEquals(1, salts.size());
		assertEquals(files, prefixes.size());
	}

	/** A sender cannot give two recipients two different file keys: the commitment fits one only. */
	@Test(timeout = 60000)
	public void twoRecipientsCannotBeGivenDifferentKeys() throws Exception {
		Identity alice = Identity.generateClassic(), bob = Identity.generateClassic();
		byte[] file = CryptoEngine.encrypt("same for both".getBytes("UTF-8"),
				CryptoKey.of(new char[0]).withRecipients(Arrays.asList(alice.publicKey(), bob.publicKey())), CryptoProfile.forRecipients());
		int layers = CryptoProfile.forRecipients().getLayers().size();
		int saltAt = SALT_AT - 1 + layers;
		int bobAt = saltAt + 16 + 8 + 1 + Recipients.STANZA_BYTES;
		byte[] salt = Arrays.copyOfRange(file, saltAt, saltAt + 16);
		byte[] other = Recipients.seal(new byte[Recipients.FILE_KEY_BYTES], bob.publicKey(), salt, KdfAlgorithm.X25519);
		System.arraycopy(other, 0, file, bobAt, other.length);
		// Bob's envelope opens, and still he gets nothing
		assertArrayEquals(new byte[Recipients.FILE_KEY_BYTES], Recipients.open(new byte[][] { other }, bob.privateKey(), salt, KdfAlgorithm.X25519));
		try {
			CryptoEngine.decrypt(file, CryptoKey.of(new char[0]).withIdentity(bob));
			fail("a second key was accepted");
		} catch (CryptoException e) {
			assertTrue(e.getMessage(), e.getMessage().startsWith("Wrong password"));
		}
		refused("changed envelope for the other recipient", file, CryptoKey.of(new char[0]).withIdentity(alice));
	}
}
