/**
 *
 * =========================================================================================
 *  Copyright (C) 2019-2026
 *
 *  AM-Design-Development - (Alessio Moraschini)
 * =========================================================================================
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file
 * except in compliance with the License. You may obtain a copy of the License at
 *
 *	 http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the
 * License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND,
 * either express or implied. See the License for the specific language governing permissions
 * and limitations under the License.
 */
package screept.crypter.cli;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Random;

import javax.imageio.ImageIO;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** {@code scpt crypt}: round trips through the real engine, the guards and the exit codes (the password always from a file) */
public class CryptCliToolTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private File work;
	private File pw;
	private File wrongPw;

	@Before
	public void files() throws Exception {
		work = tmp.newFolder("work");
		pw = new File(tmp.getRoot(), "pw.txt");
		Files.write(pw.toPath(), "correct horse battery\r\n".getBytes(StandardCharsets.UTF_8));
		wrongPw = new File(tmp.getRoot(), "wrong.txt");
		Files.write(wrongPw.toPath(), "wrong one\n".getBytes(StandardCharsets.UTF_8));
	}

	private static final class Run {
		int code;
		String out;
		String err;
	}

	private static Run run(String... args) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ByteArrayOutputStream err = new ByteArrayOutputStream();
		Run r = new Run();
		r.code = new CryptCliTool().run(args, out, new PrintStream(err, true));
		r.out = new String(out.toByteArray(), StandardCharsets.UTF_8).trim();
		r.err = new String(err.toByteArray(), StandardCharsets.UTF_8);
		return r;
	}

	private File text(String name, String content) throws Exception {
		File f = new File(work, name);
		Files.write(f.toPath(), content.getBytes(StandardCharsets.UTF_8));
		return f;
	}

	private String[] join(String[] head, String... tail) {
		String[] all = new String[head.length + tail.length];
		System.arraycopy(head, 0, all, 0, head.length);
		System.arraycopy(tail, 0, all, head.length, tail.length);
		return all;
	}

	private String[] withPw(String... args) {
		return join(args, "--password-file", pw.getPath());
	}

	@Test
	public void fileRoundTripAndInfo() throws Exception {
		File src = text("note.txt", "secret è text");
		Run enc = run(withPw("encrypt", src.getPath(), "-p", "aes128"));
		assertEquals(enc.err, 0, enc.code);
		File scpt = new File(enc.out);
		assertTrue(scpt.getName().endsWith(".scpt"));
		assertTrue(run("info", scpt.getPath()).out.contains("AES-128"));

		File outDir = new File(tmp.getRoot(), "out");
		Run dec = run(withPw("decrypt", scpt.getPath(), "-o", outDir.getPath()));
		assertEquals(dec.err, 0, dec.code);
		assertArrayEquals(Files.readAllBytes(src.toPath()), Files.readAllBytes(new File(dec.out).toPath()));
	}

	/** A password file written by Notepad or PowerShell begins with a mark: the password is what is read, not the mark */
	@Test
	public void passwordFilesOfWindowsToolsGiveThePasswordThatIsSeen() throws Exception {
		File src = text("n.txt", "abc");
		Run enc = run(withPw("encrypt", src.getPath(), "-p", "aes128"));
		String seen = "\uFEFFcorrect horse battery\r\n";
		byte[][] files = { seen.getBytes(StandardCharsets.UTF_8), seen.getBytes(StandardCharsets.UTF_16LE), seen.getBytes(StandardCharsets.UTF_16BE) };
		for (byte[] content : files) {
			File f = tmp.newFile();
			Files.write(f.toPath(), content);
			Run dec = run("decrypt", enc.out, "--password-file", f.getPath(), "-o", tmp.newFolder().getPath());
			assertEquals(dec.err, 0, dec.code);
		}
	}

	/** Bytes that are not text would become a password that nobody can type again */
	@Test
	public void aPasswordThatIsNotUtf8IsRefusedWhenEncrypting() throws Exception {
		File src = text("n.txt", "abc");
		File f = tmp.newFile();
		Files.write(f.toPath(), "perch\u00e9 no".getBytes(StandardCharsets.ISO_8859_1));
		Run enc = run("encrypt", src.getPath(), "-p", "aes128", "--password-file", f.getPath());
		assertEquals(2, enc.code);
		assertTrue(enc.err, enc.err.contains("UTF-8"));
		assertEquals(1, work.list().length);
	}

	/** Exit code 0 only when what comes out is the whole folder */
	@Test
	public void aFolderThatIsNotCompleteIsNotASuccess() throws Exception {
		File dir = new File(work, "docs");
		assertTrue(dir.mkdirs());
		Files.write(new File(dir, "a.txt").toPath(), "a".getBytes());
		Files.write(new File(dir, "b.txt").toPath(), "b".getBytes());
		Run enc = run(withPw("encrypt", dir.getPath(), "--tree", "-p", "aes128", "-o", tmp.newFolder().getPath()));
		assertEquals(enc.err, 0, enc.code);
		assertEquals(0, run(withPw("decrypt", enc.out, "-o", tmp.newFolder().getPath())).code);

		Files.write(new File(enc.out, "plain.txt").toPath(), "never encrypted".getBytes());
		Run mixed = run(withPw("decrypt", enc.out, "-o", tmp.newFolder().getPath()));
		assertEquals(mixed.err, 1, mixed.code);
		assertTrue(mixed.err, mixed.err.contains("plain.txt"));

		assertTrue(new File(enc.out, "plain.txt").delete());
		assertTrue(new File(enc.out, "a.txt.scpt").delete());
		Run missing = run(withPw("decrypt", enc.out, "-o", tmp.newFolder().getPath()));
		assertEquals(missing.err, 1, missing.code);
		assertTrue(missing.err, missing.err.contains("Missing files: 1"));
	}

	@Test
	public void wrongPasswordFailsAndWritesNothing() throws Exception {
		File src = text("a.txt", "abc");
		File scpt = new File(run(withPw("encrypt", src.getPath(), "-p", "aes128")).out);
		File outDir = new File(tmp.getRoot(), "out2");
		Run dec = run("decrypt", scpt.getPath(), "-o", outDir.getPath(), "--password-file", wrongPw.getPath());
		assertEquals(2, dec.code);
		assertTrue(dec.err.startsWith("scpt crypt:"));
		String[] left = outDir.list();
		assertTrue(left == null || left.length == 0);
	}

	@Test
	public void neverOverwritesAndFolderIsOneArchive() throws Exception {
		File dir = new File(work, "docs");
		dir.mkdirs();
		Files.write(new File(dir, "x.txt").toPath(), "x".getBytes(StandardCharsets.UTF_8));
		Run first = run(withPw("encrypt", dir.getPath(), "-p", "aes128"));
		Run second = run(withPw("encrypt", dir.getPath(), "-p", "aes128"));
		assertEquals(0, second.code);
		assertTrue(first.out.endsWith("docs.dir.scpt"));
		assertTrue(second.out, second.out.contains("docs.dir (1).scpt") || second.out.contains("(1)"));
		assertTrue(new File(first.out).isFile() && new File(second.out).isFile());

		File outDir = new File(tmp.getRoot(), "out3");
		Run dec = run(withPw("decrypt", first.out, "-o", outDir.getPath()));
		assertEquals(dec.err, 0, dec.code);
		assertTrue(new File(outDir, "docs/x.txt").isFile());
	}

	@Test
	public void outputInsideTheSourceFolderIsRefused() throws Exception {
		File dir = new File(work, "loop");
		new File(dir, "in").mkdirs();
		Run r = run(withPw("encrypt", dir.getPath(), "-o", new File(dir, "in").getPath()));
		assertEquals(2, r.code);
		assertTrue(r.err.contains("inside"));
	}

	@Test
	public void publicKeysRoundTrip() throws Exception {
		File keys = new File(tmp.getRoot(), "me.keys");
		Run gen = run(withPw("keygen", keys.getPath()));
		assertEquals(gen.err, 0, gen.code);
		assertEquals(gen.out, run(withPw("pubkey", keys.getPath())).out);
		assertEquals(2, run(withPw("keygen", keys.getPath())).code); // never overwrites a key file

		File src = text("for-you.txt", "for your eyes");
		Run enc = run("encrypt", src.getPath(), "-p", "public", "--to", gen.out);
		assertEquals(enc.err, 0, enc.code);
		File outDir = new File(tmp.getRoot(), "out4");
		assertEquals(2, run(withPw("decrypt", enc.out, "-o", outDir.getPath())).code); // needs --identity
		Run dec = run(withPw("decrypt", enc.out, "-o", outDir.getPath(), "--identity", keys.getPath()));
		assertEquals(dec.err, 0, dec.code);
		assertArrayEquals(Files.readAllBytes(src.toPath()), Files.readAllBytes(new File(dec.out).toPath()));
	}

	@Test
	public void keyImageIsNeededToOpen() throws Exception {
		File img = new File(tmp.getRoot(), "key.png");
		BufferedImage bi = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
		Random r = new Random(7);
		for (int y = 0; y < 64; y++)
			for (int x = 0; x < 64; x++)
				bi.setRGB(x, y, r.nextInt(0xFFFFFF));
		ImageIO.write(bi, "png", img);
		File src = text("k.txt", "needs both");
		Run enc = run(withPw("encrypt", src.getPath(), "-p", "keyimage", "--key-image", img.getPath()));
		assertEquals(enc.err, 0, enc.code);
		File outDir = new File(tmp.getRoot(), "out5");
		assertEquals(2, run(withPw("decrypt", enc.out, "-o", outDir.getPath())).code);
		assertEquals(0, run(withPw("decrypt", enc.out, "-o", outDir.getPath(), "--key-image", img.getPath())).code);
		assertEquals(2, run(withPw("encrypt", src.getPath(), "-p", "keyimage")).code); // image missing
	}

	@Test
	public void hiddenInAPicture() throws Exception {
		File cover = new File(work, "cover.png");
		BufferedImage bi = new BufferedImage(300, 300, BufferedImage.TYPE_INT_RGB);
		Random r = new Random(3);
		for (int y = 0; y < 300; y++)
			for (int x = 0; x < 300; x++)
				bi.setRGB(x, y, r.nextInt(0xFFFFFF));
		ImageIO.write(bi, "png", cover);
		File src = text("hidden.txt", "in plain sight");
		File dest = new File(tmp.getRoot(), "pics");
		Run enc = run(withPw("encrypt", src.getPath(), "-p", "aes128", "--cover", cover.getPath(), "-o", dest.getPath()));
		assertEquals(enc.err, 0, enc.code);
		assertTrue(enc.out.endsWith(".png"));
		File outDir = new File(tmp.getRoot(), "out6");
		Run dec = run(withPw("decrypt", enc.out, "-o", outDir.getPath()));
		assertEquals(dec.err, 0, dec.code);
		assertArrayEquals(Files.readAllBytes(src.toPath()), Files.readAllBytes(new File(dec.out).toPath()));
	}

	@Test
	public void usageErrorsAndLegacyAreRefused() throws Exception {
		File plain = text("plain.txt", "not encrypted");
		Run legacy = run(withPw("decrypt", plain.getPath()));
		assertEquals(2, legacy.code);
		assertTrue(legacy.err.contains("Legacy"));
		assertEquals(2, run(withPw("encrypt", plain.getPath(), "-p", "nonsense")).code);
		assertEquals(2, run(withPw("encrypt", plain.getPath(), "-p", "public")).code); // no --to
		assertEquals(2, run(withPw("encrypt", new File(work, "missing").getPath())).code);
		assertEquals(2, run("encrypt", plain.getPath(), "--password-env", "SCPT_TEST_VARIABLE_NOT_SET").code);
		assertEquals(2, run("encrypt", plain.getPath(), "--password", "x").code); // never in the arguments
		assertEquals(2, run("explode", plain.getPath()).code);
		assertEquals(0, run("--help").code);
		assertFalse(new File(work, "plain.txt.scpt").exists());
	}

	@Test(timeout = 60000)
	public void relayCommandPairsTwoConnectionsAndStopsWhenInterrupted() throws Exception {
		assertEquals(2, run("relay", "--port", "x").code);
		assertEquals(2, run("relay", "--bogus").code);
		assertEquals(2, run("relay", "--port", "70000").code);
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		final int[] code = { -1 };
		Thread t = new Thread(() -> code[0] = new CryptCliTool().run(new String[] { "relay", "--port", "0", "--bind", "127.0.0.1" }, out, new PrintStream(new ByteArrayOutputStream(), true)));
		t.start();
		java.util.regex.Matcher m = null;
		for (int i = 0; i < 200 && (m == null || !m.find()); i++) {
			Thread.sleep(50);
			m = java.util.regex.Pattern.compile("port (\\d+) ").matcher(new String(out.toByteArray(), StandardCharsets.UTF_8));
		}
		assertTrue(m != null && m.find(0));
		int port = Integer.parseInt(m.group(1));
		byte[] hello = new byte[36];
		System.arraycopy("SCR1".getBytes(StandardCharsets.US_ASCII), 0, hello, 0, 4);
		hello[10] = 7;
		try (java.net.Socket a = new java.net.Socket("127.0.0.1", port); java.net.Socket b = new java.net.Socket("127.0.0.1", port)) {
			a.setSoTimeout(10000);
			b.setSoTimeout(10000);
			a.getOutputStream().write(hello);
			b.getOutputStream().write(hello);
			assertEquals(1, a.getInputStream().read());
			assertEquals(1, b.getInputStream().read());
		}
		t.interrupt();
		t.join(10000);
		assertEquals(0, code[0]);
	}
}
