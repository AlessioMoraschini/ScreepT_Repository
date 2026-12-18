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

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * The Noise core against the official vectors (cacophony and snow, noise-vectors.txt): the classical part of SCPT-Link
 * must match them byte for byte, so that only the hybrid tokens are new code.
 */
public class NoiseVectorsTest {

	@Test(timeout = 120000)
	public void matchesTheOfficialVectors() throws Exception {
		File file = new File(System.getProperty("noise.vectors", "src/test/resources/noise/noise-vectors.txt"));
		List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.US_ASCII);
		List<String> block = new ArrayList<String>();
		int checked = 0;
		for (String line : lines) {
			if (line.isEmpty()) {
				if (!block.isEmpty()) {
					check(block);
					checked++;
					block.clear();
				}
			} else {
				block.add(line);
			}
		}
		if (!block.isEmpty()) {
			check(block);
			checked++;
		}
		assertEquals(6, checked);
	}

	private static void check(List<String> block) throws Exception {
		String name = null;
		byte[] prologue = null, iStatic = null, iEphemeral = null, iRemote = null, rStatic = null, rEphemeral = null,
				hash = null;
		List<byte[]> iPsks = new ArrayList<byte[]>(), rPsks = new ArrayList<byte[]>();
		List<String[]> messages = new ArrayList<String[]>();
		for (String line : block) {
			int eq = line.indexOf('=');
			String key = line.substring(0, eq), value = line.substring(eq + 1);
			switch (key) {
			case "name":
				name = value;
				break;
			case "init_prologue":
				prologue = hex(value);
				break;
			case "init_static":
				iStatic = hex(value);
				break;
			case "init_ephemeral":
				iEphemeral = hex(value);
				break;
			case "init_remote_static":
				iRemote = hex(value);
				break;
			case "resp_static":
				rStatic = hex(value);
				break;
			case "resp_ephemeral":
				rEphemeral = hex(value);
				break;
			case "init_psk":
				iPsks.add(hex(value));
				break;
			case "resp_psk":
				rPsks.add(hex(value));
				break;
			case "handshake_hash":
				hash = hex(value);
				break;
			case "msg":
				messages.add(value.split("\\|", -1));
				break;
			default:
				break;
			}
		}
		Noise.Handshake init = new Noise.Handshake(name, true, prologue, iStatic, iRemote, iPsks, iEphemeral);
		Noise.Handshake resp = new Noise.Handshake(name, false, prologue, rStatic, null, rPsks, rEphemeral);
		Noise.CipherState initSend = null, initReceive = null, respSend = null, respReceive = null;
		for (int i = 0; i < messages.size(); i++) {
			byte[] payload = hex(messages.get(i)[0]), expected = hex(messages.get(i)[1]);
			boolean fromInitiator = i % 2 == 0;
			if (i < init.messageCount()) {
				Noise.Handshake writer = fromInitiator ? init : resp, reader = fromInitiator ? resp : init;
				byte[] wire = writer.write(payload);
				assertArrayEquals(name + " message " + i, expected, wire);
				assertArrayEquals(name + " payload " + i, payload, reader.read(wire));
				if (i == init.messageCount() - 1) {
					assertTrue(init.finished() && resp.finished());
					if (hash != null) {
						assertArrayEquals(name + " handshake hash", hash, init.handshakeHash());
						assertArrayEquals(name + " handshake hash (responder)", hash, resp.handshakeHash());
					}
					initSend = init.sendCipher();
					initReceive = init.receiveCipher();
					respSend = resp.sendCipher();
					respReceive = resp.receiveCipher();
				}
			} else {
				Noise.CipherState send = fromInitiator ? initSend : respSend, receive = fromInitiator ? respReceive : initReceive;
				byte[] wire = send.encrypt(new byte[0], payload);
				assertArrayEquals(name + " transport " + i, expected, wire);
				assertArrayEquals(name + " transport payload " + i, payload, receive.decrypt(new byte[0], wire));
			}
		}
	}

	static byte[] hex(String s) {
		byte[] out = new byte[s.length() / 2];
		for (int i = 0; i < out.length; i++) {
			out[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
		}
		return out;
	}
}
