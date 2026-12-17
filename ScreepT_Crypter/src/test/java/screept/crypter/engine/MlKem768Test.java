/*******************************************************************************
 * Copyright (c) 2026 AM-Design-Development
 *******************************************************************************/
package screept.crypter.engine;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;

import org.junit.Test;

/** ML-KEM-768 against the official NIST test vectors, including modified ciphertexts and malformed public keys. */
public class MlKem768Test {

	@Test(timeout = 120000)
	public void matchesTheNistVectors() throws Exception {
		int checked = 0;
		File file = new File(System.getProperty("mlkem.vectors", "src/test/resources/mlkem768/acvp.txt"));
		for (String line : Files.readAllLines(file.toPath(), StandardCharsets.US_ASCII)) {
			if (line.isEmpty() || line.startsWith("#")) {
				continue;
			}
			String[] f = line.split(" ");
			switch (f[0]) {
			case "keygen":
				byte[] dk = MlKem768.decapsulationKey(hex(f[1]));
				assertArrayEquals(line, hex(f[2]), sha256(MlKem768.publicKey(hex(f[1]))));
				assertArrayEquals(line, hex(f[3]), sha256(dk));
				break;
			case "encaps":
				MlKem768.Encapsulation e = MlKem768.encapsulate(hex(f[1]), hex(f[2]));
				assertArrayEquals(line, hex(f[3]), sha256(e.ciphertext));
				assertArrayEquals(line, hex(f[4]), e.secret);
				break;
			case "decaps":
				assertArrayEquals(line, hex(f[3]), MlKem768.decapsulate(hex(f[1]), hex(f[2])));
				break;
			case "ekcheck":
				assertEquals(line, Boolean.parseBoolean(f[2]), MlKem768.isValidPublicKey(hex(f[1])));
				break;
			default:
				throw new IllegalArgumentException(f[0]);
			}
			checked++;
		}
		assertTrue("vectors read: " + checked, checked >= 34);
	}

	private static byte[] sha256(byte[] b) throws Exception {
		return MessageDigest.getInstance("SHA-256").digest(b);
	}

	private static byte[] hex(String s) {
		byte[] out = new byte[s.length() / 2];
		for (int i = 0; i < out.length; i++) {
			out[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
		}
		return out;
	}
}
