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

import java.io.BufferedReader;
import java.io.Console;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintStream;
import java.io.PushbackInputStream;
import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import screept.crypter.engine.CryptoException;
import screept.crypter.engine.CryptoKey;
import screept.crypter.engine.CryptoProfile;
import screept.crypter.engine.FileCrypter;
import screept.crypter.engine.FolderReport;
import screept.crypter.engine.Identity;
import various.common.light.cli.CliTool;

/**
 * {@code scpt crypt}: the authenticated engine of the Crypter (the one of the modes Secure, Maximum, Ultra, key image, public keys,
 * hidden in a picture) from the command line. The password never comes from the arguments: hidden prompt, an environment variable,
 * a file or the first line of the standard input. Nothing is ever overwritten (a free name is used) and the old Legacy formats
 * are not handled here: they are opened from the Crypter window.
 */
public class CryptCliTool implements CliTool {

	static final String USAGE = String.join(System.lineSeparator(),
			"scpt crypt - encrypt and decrypt files and folders with the engine of the Crypter",
			"",
			"USAGE",
			"  scpt crypt encrypt [options] PATH      file -> NAME.scpt, folder -> NAME.dir.scpt (names and structure hidden too)",
			"  scpt crypt decrypt [options] PATH      file, .dir.scpt, folder of encrypted files, zip of them or picture with hidden data",
			"  scpt crypt info FILE                   how a file is protected, read from its header (no password)",
			"  scpt crypt keygen FILE                 new key pair: the private key is saved in FILE (protected by a password),",
			"                                         the public key is printed to give to who will encrypt for you",
			"  scpt crypt pubkey FILE                 prints the public key of a key file (asks its password)",
			"  scpt crypt relay [--port N] [--bind ADDR]   meeting point for chat contacts that cannot reach each other (default port 47651);",
			"                                         it pairs two connections and copies bytes: it sees addresses and volume, never the content. Ctrl+C stops it",
			"",
			"BETA: the cryptography has not been verified by independent third parties. No warranty: keep a copy of your files and keys.",
			"",
			"PASSWORD (never typed in the command: other programs and the shell history could see it)",
			"  (default)                  you type it when asked, nothing is shown (twice to encrypt). This is the normal way.",
			"      --password-env NAME    for scripts: read it from the environment variable NAME",
			"      --password-file FILE   for scripts: read it from the first line of FILE (keep the file private)",
			"  Without a console (a pipe) the first line of the standard input is the password: echo secret | scpt crypt decrypt FILE",
			"",
			"ENCRYPT",
			"  -p, --profile NAME         standard (default: AES-256-GCM, Argon2id 64 MiB), aes128, maximum (AES-128+256, scrypt),",
			"                             ultra (AES-256+ChaCha20, Argon2id 256 MiB), public (needs --to)",
			"      --key-image IMG        optional, any password profile: password and image are both needed to open (also for decrypt)",
			"      --to KEY               profile public: public key of a recipient (repeatable); no password, the file opens with the private key",
			"      --cover PNG            hide the result in a copy of this lossless picture (PNG/BMP); the output is a normal looking PNG",
			"      --tree                 folder: same tree with every file encrypted (instead of one archive)",
			"      --zip                  folder or file: a plain zip that contains the encrypted files",
			"",
			"DECRYPT",
			"      --identity FILE        key file that opens the files encrypted for your public key (its password is the password)",
			"",
			"COMMON",
			"  -o, --output DIR           where to write (default: the folder of PATH). Nothing is overwritten: name (1), name (2)...",
			"  -h, --help                 this help",
			"",
			"EXAMPLES",
			"  scpt crypt encrypt report.pdf                         asks the password, writes report.pdf.scpt",
			"  scpt crypt encrypt -p ultra -o D:/safe photos",
			"  scpt crypt decrypt --password-env SCPT_PW report.pdf.scpt -o C:/out",
			"  scpt crypt keygen me.keys     then give the printed key:   scpt crypt encrypt -p public --to KEY notes.txt",
			"",
			"EXIT CODE",
			"  0 done, 1 decrypted but something does not match (files missing, not encrypted or foreign in a folder: listed in the errors),",
			"  2 error (wrong password, damaged file, wrong usage)",
			"");

	@Override
	public String name() {
		return "crypt";
	}

	@Override
	public String summary() {
		return "encrypt and decrypt files and folders (the engine of the Crypter)";
	}

	@Override
	public int run(String[] args, OutputStream rawOut, PrintStream err) {
		PrintStream out;
		try {
			out = new PrintStream(rawOut, false, "UTF-8");
		} catch (UnsupportedEncodingException e) {
			out = new PrintStream(rawOut, false);
		}
		try {
			return execute(args, out, err);
		} finally {
			out.flush();
		}
	}

	/** The options of a call */
	private static final class Options {
		String command;
		String profile = "standard", output, keyImage, cover, identity, passwordEnv, passwordFile;
		boolean tree, zip;
		final List<String> recipients = new ArrayList<String>();
		final List<String> paths = new ArrayList<String>();
	}

	private static int execute(String[] args, PrintStream out, PrintStream err) {
		if (args.length > 0 && "relay".equals(args[0])) {
			return relay(args, out, err);
		}
		Options o = new Options();
		try {
			for (int i = 0; i < args.length; i++) {
				String a = args[i];
				if ("-h".equals(a) || "--help".equals(a)) {
					out.print(USAGE);
					return 0;
				} else if ("-p".equals(a) || "--profile".equals(a)) {
					o.profile = value(args, ++i, a).toLowerCase(Locale.ROOT);
				} else if ("-o".equals(a) || "--output".equals(a)) {
					o.output = value(args, ++i, a);
				} else if ("--key-image".equals(a)) {
					o.keyImage = value(args, ++i, a);
				} else if ("--cover".equals(a)) {
					o.cover = value(args, ++i, a);
				} else if ("--identity".equals(a)) {
					o.identity = value(args, ++i, a);
				} else if ("--to".equals(a)) {
					o.recipients.add(value(args, ++i, a));
				} else if ("--password-env".equals(a)) {
					o.passwordEnv = value(args, ++i, a);
				} else if ("--password-file".equals(a)) {
					o.passwordFile = value(args, ++i, a);
				} else if ("--tree".equals(a)) {
					o.tree = true;
				} else if ("--zip".equals(a)) {
					o.zip = true;
				} else if (a.length() > 1 && a.startsWith("-")) {
					return fail(err, "unknown option " + a);
				} else if (o.command == null) {
					o.command = a.toLowerCase(Locale.ROOT);
				} else {
					o.paths.add(a);
				}
			}
		} catch (IllegalArgumentException e) {
			return fail(err, e.getMessage());
		}
		if (o.command == null)
			return fail(err, "what to do? encrypt, decrypt, info, keygen or pubkey");
		if (o.paths.size() != 1)
			return fail(err, "give exactly one " + ("keygen".equals(o.command) || "pubkey".equals(o.command) ? "key file" : "path"));
		File path = new File(o.paths.get(0));
		try {
			switch (o.command) {
			case "encrypt":
			case "enc":
				return encrypt(o, path, out, err);
			case "decrypt":
			case "dec":
				return decrypt(o, path, out, err);
			case "info":
				return info(path, out, err);
			case "keygen":
				return keygen(o, path, out, err);
			case "pubkey":
				return pubkey(o, path, out, err);
			default:
				return fail(err, "unknown command \"" + o.command + "\" (encrypt, decrypt, info, keygen, pubkey)");
			}
		} catch (CryptoException | IOException | RuntimeException e) {
			err.println("scpt crypt: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
			return 2;
		}
	}

	// ---------------------------------------------------------------- commands

	/** {@code scpt crypt relay}: runs a chat relay until the process is stopped. */
	private static int relay(String[] args, PrintStream out, PrintStream err) {
		int port = 47651;
		String bind = null;
		try {
			for (int i = 1; i < args.length; i++) {
				if ("--port".equals(args[i]) && i + 1 < args.length) {
					port = Integer.parseInt(args[++i]);
				} else if ("--bind".equals(args[i]) && i + 1 < args.length) {
					bind = args[++i];
				} else if ("-h".equals(args[i]) || "--help".equals(args[i])) {
					out.print(USAGE);
					return 0;
				} else {
					return fail(err, "relay: unknown option \"" + args[i] + "\" (--port N, --bind ADDR)");
				}
			}
			if (port < 0 || port > 65535) {
				return fail(err, "relay: the port must be 0..65535");
			}
			screept.crypter.link.LinkRelay relay = new screept.crypter.link.LinkRelay(bind, port).start();
			out.println("scpt relay listening on " + (bind == null ? "all interfaces" : bind) + " port " + relay.port()
					+ " (Ctrl+C to stop). Put host:port in the chat Settings.");
			out.flush();
			try {
				Thread.currentThread().join();
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			relay.close();
			return 0;
		} catch (NumberFormatException e) {
			return fail(err, "relay: the port must be a number");
		} catch (IOException e) {
			err.println("scpt crypt: relay: " + e.getMessage());
			return 2;
		}
	}

	private static int encrypt(Options o, File src, PrintStream out, PrintStream err) throws CryptoException, IOException {
		if (!src.exists())
			return fail(err, src + ": no such file or folder");
		CryptoProfile profile = profileOf(o.profile);
		if (profile == null)
			return fail(err, "unknown profile \"" + o.profile + "\" (standard, aes128, maximum, ultra, keyimage, public)");
		File keyImage = o.keyImage == null ? null : new File(o.keyImage);
		if (profile.needsKeyImage() && (keyImage == null || !keyImage.isFile()))
			return fail(err, "this profile needs --key-image IMAGE");
		if (keyImage != null && !profile.kdf.passwordBased())
			return fail(err, "--key-image needs a password profile");
		if (keyImage != null)
			profile = profile.withKeyImageLayer();
		if (o.tree && o.zip)
			return fail(err, "choose --tree or --zip, not both");
		if (o.cover != null && (o.tree || o.zip || !profile.kdf.passwordBased()))
			return fail(err, "--cover needs a password profile and one archive (no --tree, --zip)");
		File dest = o.output == null ? parentOf(src) : new File(o.output);
		if (insideOf(dest, src))
			return fail(err, "the output folder is inside the folder to encrypt");

		char[] password = null;
		CryptoKey key = null;
		try {
			if (profile.kdf.passwordBased()) {
				password = readPassword(o, true, err);
				if (password == null)
					return 2;
				key = CryptoKey.of(password, keyImage);
			} else {
				if (o.recipients.isEmpty())
					return fail(err, "the profile public needs at least one --to KEY");
				List<byte[]> keys = new ArrayList<byte[]>();
				for (String text : o.recipients)
					keys.add(Identity.parsePublicKey(text));
				key = CryptoKey.of(new char[0]).withRecipients(keys);
			}
			File result;
			if (o.cover != null) {
				result = FileCrypter.encryptIntoPicture(src, new File(o.cover), dest, key, profile);
			} else {
				FileCrypter.OutputMode mode = o.zip ? FileCrypter.OutputMode.ZIP_OF_ENCRYPTED_FILES
						: o.tree ? FileCrypter.OutputMode.PER_FILE_TREE : FileCrypter.OutputMode.SINGLE_ENCRYPTED_ARCHIVE;
				result = FileCrypter.encrypt(src, dest, key, profile, mode);
			}
			out.println(result.getPath());
			err.println("scpt crypt: encrypted [" + profile.describe() + "]");
			return 0;
		} finally {
			if (key != null)
				key.clear();
			wipe(password);
		}
	}

	private static int decrypt(Options o, File src, PrintStream out, PrintStream err) throws CryptoException, IOException {
		if (!src.exists())
			return fail(err, src + ": no such file or folder");
		if (!FileCrypter.isEngineInput(src) && !FileCrypter.isPicture(src) && !FileCrypter.isPictureFolder(src))
			return fail(err, src.getName() + ": not a file of the new engine. Old (Legacy) formats are opened from the Crypter window");
		File keyImage = o.keyImage == null ? null : new File(o.keyImage);
		if (keyImage != null && !keyImage.isFile())
			return fail(err, o.keyImage + ": not a file");
		File dest = o.output == null ? parentOf(src) : new File(o.output);
		CryptoProfile found = FileCrypter.inspect(src);
		boolean publicKeys = found != null && !found.kdf.passwordBased();
		if (publicKeys && (o.identity == null || !new File(o.identity).isFile()))
			return fail(err, "this file was encrypted for a public key: give your key file with --identity FILE");

		char[] password = readPassword(o, false, err);
		if (password == null)
			return 2;
		CryptoKey key = null;
		try {
			key = CryptoKey.of(password, keyImage);
			if (publicKeys) {
				Identity id = Identity.load(new File(o.identity), password);
				try {
					key = key.withIdentity(id);
				} finally {
					id.clear();
				}
			}
			FolderReport report = new FolderReport();
			File result = FileCrypter.decrypt(src, dest, key, report);
			out.println(result.getPath());
			err.println("scpt crypt: decrypted" + (found != null ? " [" + found.describe() + "]" : ""));
			if (!report.clean()) {
				err.println("scpt crypt: warning: it is not the folder as it was encrypted. Missing files: " + report.missing
						+ ", renamed or moved (restored under their original name): " + report.renamed + ", foreign: " + report.foreign);
			}
			for (String path : report.skipped) {
				err.println("scpt crypt: warning: left out, not encrypted or nothing hidden in it: " + path);
			}
			return report.clean() && report.skipped.isEmpty() ? 0 : 1;
		} finally {
			if (key != null)
				key.clear();
			wipe(password);
		}
	}

	private static int info(File file, PrintStream out, PrintStream err) {
		if (!file.isFile())
			return fail(err, file + ": not a file");
		CryptoProfile profile = FileCrypter.inspect(file);
		if (profile == null) {
			out.println(FileCrypter.isPicture(file) ? "picture: it may hide data (decrypt tries it with the password)" : "not a file of the new engine (Legacy format or not encrypted)");
			return 2;
		}
		out.println(profile.describe());
		out.println(profile.kdf.passwordBased() ? "opens with: the password" + (profile.needsKeyImage() ? " and the key image" : "") : "opens with: the private key of a recipient (--identity)");
		return 0;
	}

	private static int keygen(Options o, File file, PrintStream out, PrintStream err) throws CryptoException, IOException {
		if (file.exists())
			return fail(err, file + " exists already: it is never overwritten");
		char[] password = readPassword(o, true, err);
		if (password == null)
			return 2;
		Identity id = Identity.generate();
		try {
			id.save(file, password);
			out.println(id.publicKeyText());
			err.println("scpt crypt: private key saved in " + file + " - without it and its password nobody can open the files made for this key");
			return 0;
		} finally {
			id.clear();
			wipe(password);
		}
	}

	private static int pubkey(Options o, File file, PrintStream out, PrintStream err) throws CryptoException, IOException {
		if (!file.isFile())
			return fail(err, file + ": not a file");
		char[] password = readPassword(o, false, err);
		if (password == null)
			return 2;
		Identity id = Identity.load(file, password);
		try {
			out.println(id.publicKeyText());
			return 0;
		} finally {
			id.clear();
			wipe(password);
		}
	}

	// ---------------------------------------------------------------- helpers

	static CryptoProfile profileOf(String name) {
		switch (name) {
		case "standard":
			return CryptoProfile.standard();
		case "aes128":
			return CryptoProfile.aes128();
		case "maximum":
			return CryptoProfile.maximum();
		case "ultra":
			return CryptoProfile.ultra();
		case "keyimage":
			return CryptoProfile.withKeyImage();
		case "public":
			return CryptoProfile.forRecipients();
		default:
			return null;
		}
	}

	/** Password from the chosen source; null (message printed) when there is none or the two typed ones differ */
	private static char[] readPassword(Options o, boolean confirm, PrintStream err) throws IOException {
		char[] password;
		if (o.passwordEnv != null) {
			String value = System.getenv(o.passwordEnv);
			if (value == null) {
				err.println("scpt crypt: the environment variable " + o.passwordEnv + " is not set");
				return null;
			}
			password = value.toCharArray();
		} else if (o.passwordFile != null) {
			File f = new File(o.passwordFile);
			if (!f.isFile()) {
				err.println("scpt crypt: " + o.passwordFile + ": not a file");
				return null;
			}
			password = firstLine(new FileInputStream(f));
		} else {
			Console console = System.console();
			if (console != null) {
				password = console.readPassword("Password: ");
				if (password != null && confirm) {
					char[] again = console.readPassword("Repeat the password: ");
					boolean same = again != null && Arrays.equals(password, again);
					wipe(again);
					if (!same) {
						wipe(password);
						err.println("scpt crypt: the two passwords are different");
						return null;
					}
				}
			} else {
				password = firstLine(System.in);
			}
		}
		if (confirm && password != null && new String(password).indexOf('\uFFFD') >= 0) {
			// for example an accent piped by the Windows console: the file would open only with the same wrong bytes
			wipe(password);
			err.println("scpt crypt: the password received is not valid UTF-8 text: type it at the prompt, or put it in a UTF-8 file (--password-file)");
			return null;
		}
		if (password == null || password.length == 0) {
			err.println("scpt crypt: no password (an empty one is never accepted). Type it at the prompt, or use --password-env / --password-file, or pipe it in");
			return null;
		}
		return password;
	}

	/** The first line, UTF-8 unless it begins with the mark of UTF-16 (Notepad, PowerShell); the mark is never part of the password */
	private static char[] firstLine(InputStream source) throws IOException {
		try (PushbackInputStream in = new PushbackInputStream(source, 2)) {
			int a = in.read(), b = in.read();
			boolean utf16 = a == 0xFF && b == 0xFE || a == 0xFE && b == 0xFF;
			if (b >= 0) {
				in.unread(b);
			}
			if (a >= 0) {
				in.unread(a);
			}
			String line = new BufferedReader(new InputStreamReader(in, utf16 ? "UTF-16" : "UTF-8")).readLine();
			return line == null ? null : (line.startsWith("\uFEFF") ? line.substring(1) : line).toCharArray();
		}
	}

	private static void wipe(char[] chars) {
		if (chars != null)
			Arrays.fill(chars, '\0');
	}

	private static File parentOf(File src) {
		File parent = src.getAbsoluteFile().getParentFile();
		return parent == null ? new File(".") : parent;
	}

	/** True when dest is the folder src or in it (a folder encrypted into itself would never end) */
	private static boolean insideOf(File dest, File src) {
		if (!src.isDirectory())
			return false;
		try {
			String s = src.getCanonicalPath() + File.separator;
			return (dest.getCanonicalPath() + File.separator).startsWith(s);
		} catch (IOException e) {
			return false;
		}
	}

	private static String value(String[] args, int index, String option) {
		if (index >= args.length)
			throw new IllegalArgumentException(option + " needs a value");
		return args[index];
	}

	private static int fail(PrintStream err, String message) {
		err.println("scpt crypt: " + message);
		err.println("Try scpt crypt --help");
		return 2;
	}
}
