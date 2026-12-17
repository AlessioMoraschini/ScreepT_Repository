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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.SequenceInputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;


/**
 * Streaming authenticated encryption (container "SCP2").
 *
 * <pre>
 * header: "SCP2" | version | kdfId | kdfCost(4) | chunkLog2 | nLayers | layerIds... | salt(16) | noncePrefix(8)
 *         | flags | recipient stanzas (public keys only) | commitment(32)
 *         Version 1 (up to ScreepT 0.9.117) has no flags and no commitment: it is still read, never written.
 *         The commitment binds the header to the final layer keys: a file opens with one key only, and a wrong
 *         password or key image is refused before any chunk is touched. Flag 1: the plaintext starts with a {@link SetEntry}.
 * body  : chunks of 2^chunkLog2 plaintext bytes; each chunk goes through every layer (AES-GCM, 16 byte tag per layer).
 *         The last chunk is always shorter than the others (possibly empty), so truncation is detected.
 * </pre>
 * Every layer has its own key, derived from the password-derived master key (HMAC-SHA256 with the layer index).
 * The header and the "last chunk" flag are authenticated, nonces are unique per chunk.
 * Decryption reads the header and needs only the password. Nothing here logs or stores passwords or keys.
 */
public final class CryptoEngine {

	public static final byte[] MAGIC = { 'S', 'C', 'P', '2' };
	private static final int VERSION = 2;
	private static final int VERSION_NO_COMMITMENT = 1;
	static final int COMMITMENT_BYTES = 32;
	/** The plaintext starts with the place of the file in a folder encrypted file by file (see {@link SetEntry}). */
	static final int FLAG_SET_ENTRY = 1;
	private static final int SALT_BYTES = 16;
	private static final int PREFIX_BYTES = 8;
	private static final int MASTER_BYTES = 64;
	private static final SecureRandom RANDOM = new SecureRandom();

	private CryptoEngine() {
	}

	// ---------------------------------------------------------------- public API

	public static byte[] encrypt(byte[] plain, char[] password, CryptoProfile profile) throws CryptoException {
		return encrypt(plain, CryptoKey.of(password), profile);
	}

	public static byte[] decrypt(byte[] encrypted, char[] password) throws CryptoException {
		return decrypt(encrypted, CryptoKey.of(password));
	}

	public static void encrypt(InputStream in, OutputStream out, char[] password, CryptoProfile profile)
			throws CryptoException, IOException {
		encrypt(in, out, CryptoKey.of(password), profile);
	}

	public static CryptoProfile decrypt(InputStream in, OutputStream out, char[] password)
			throws CryptoException, IOException {
		return decrypt(in, out, CryptoKey.of(password));
	}

	public static byte[] encrypt(byte[] plain, CryptoKey password, CryptoProfile profile) throws CryptoException {
		ByteArrayOutputStream out = new ByteArrayOutputStream(plain.length + 128);
		try {
			encrypt(new ByteArrayInputStream(plain), out, password, profile);
		} catch (IOException e) {
			throw new CryptoException("I/O error", e);
		}
		return out.toByteArray();
	}

	public static byte[] decrypt(byte[] encrypted, CryptoKey password) throws CryptoException {
		ByteArrayOutputStream out = new ByteArrayOutputStream(encrypted.length);
		try {
			decrypt(new ByteArrayInputStream(encrypted), out, password);
		} catch (IOException e) {
			throw new CryptoException("I/O error", e);
		}
		return out.toByteArray();
	}

	/** Longest possible header: what {@link #readProfile} may need. */
	public static final int MAX_HEADER_BYTES = 13 + CryptoProfile.MAX_LAYERS + SALT_BYTES + PREFIX_BYTES + COMMITMENT_BYTES
			+ KdfAlgorithm.MAX_RECIPIENTS * Recipients.HYBRID_STANZA_BYTES;

	/** True if the data starts with the engine magic (a cheap check, no password needed). */
	public static boolean isEngineData(byte[] head) {
		return head != null && head.length >= MAGIC.length && Arrays.equals(Arrays.copyOf(head, MAGIC.length), MAGIC);
	}

	/** Reads the profile from the first bytes of the data (no password needed). */
	public static CryptoProfile readProfile(byte[] head) throws CryptoException {
		if (head == null) {
			throw new CryptoException("Not a ScreepT encrypted file");
		}
		try {
			return Header.read(new ByteArrayInputStream(head)).profile;
		} catch (IOException e) {
			throw new CryptoException("Not a ScreepT encrypted file", e);
		}
	}

	public static void encrypt(InputStream in, OutputStream out, CryptoKey password, CryptoProfile profile)
			throws CryptoException, IOException {
		encrypt(in, out, password, profile, null);
	}

	/** @param session shares the password hashing with the other files of the same run, null for a file on its own */
	static void encrypt(InputStream in, OutputStream out, CryptoKey password, CryptoProfile profile, KdfSession session)
			throws CryptoException, IOException {
		encrypt(in, out, password, profile, session, null);
	}

	/** @param entry place of the file in its set, written encrypted before the data; null for a file on its own */
	static void encrypt(InputStream in, OutputStream out, CryptoKey password, CryptoProfile profile, KdfSession session,
			SetEntry entry) throws CryptoException, IOException {
		int flags = 0;
		if (entry != null) {
			flags = FLAG_SET_ENTRY;
			in = new SequenceInputStream(new ByteArrayInputStream(entry.encode()), in);
		}
		byte[] salt;
		byte[] prefix;
		byte[] master;
		Header header;
		if (profile.kdf.passwordBased()) {
			requirePassword(password);
			salt = session == null ? random(SALT_BYTES) : session.salt();
			prefix = session == null ? random(PREFIX_BYTES) : session.newPrefix();
			header = new Header(VERSION, profile, salt, prefix, flags, null);
			master = master(profile, salt, password, session);
		} else {
			salt = random(SALT_BYTES);
			prefix = random(PREFIX_BYTES);
			List<byte[]> to = password == null ? null : password.recipients();
			if (to == null || to.isEmpty() || to.size() > KdfAlgorithm.MAX_RECIPIENTS) {
				throw new CryptoException("Choose 1 to " + KdfAlgorithm.MAX_RECIPIENTS + " public keys to encrypt for");
			}
			master = random(MASTER_BYTES); // the file key, sealed for every recipient in the header
			KdfAlgorithm sealing = Recipients.kdfFor(to);
			byte[][] stanzas = new byte[to.size()][];
			for (int i = 0; i < stanzas.length; i++) {
				stanzas[i] = Recipients.seal(master, to.get(i), salt, sealing);
			}
			header = new Header(VERSION, new CryptoProfile(sealing, to.size(), profile.chunkLog2, profile.getLayers()), salt, prefix, flags, stanzas);
		}
		byte[][] keys = layerKeys(master, password, header);
		header.commit(commitment(keys, header));
		int chunk = profile.chunkSize();
		int parallel = chunksAtOnce(chunk);
		byte[] buf = new byte[chunk];
		try {
			out.write(header.raw);
			long counter = 0;
			boolean last = false;
			while (!last) {
				List<byte[]> batch = new ArrayList<byte[]>();
				while (batch.size() < parallel && !last) {
					int n = readFully(in, buf);
					last = n < chunk;
					batch.add(Arrays.copyOf(buf, n));
				}
				for (Future<byte[]> done : transform(batch, true, last, counter, keys, header)) {
					out.write(result(done));
				}
				counter += batch.size();
			}
		} finally {
			wipe(keys);
			Arrays.fill(buf, (byte) 0);
		}
		out.flush();
	}

	public static CryptoProfile decrypt(InputStream in, OutputStream out, CryptoKey password)
			throws CryptoException, IOException {
		return decrypt(in, out, password, null);
	}

	static CryptoProfile decrypt(InputStream in, OutputStream out, CryptoKey password, KdfSession session)
			throws CryptoException, IOException {
		return decrypt(in, out, password, session, null);
	}

	/** @param found receives the place of the file in its set (element 0), if the file has one; may be null */
	static CryptoProfile decrypt(InputStream in, OutputStream out, CryptoKey password, KdfSession session, SetEntry[] found)
			throws CryptoException, IOException {
		Header header = Header.read(in);
		SetEntry.Stripper stripper = null;
		if ((header.flags & FLAG_SET_ENTRY) != 0) {
			out = stripper = new SetEntry.Stripper(out);
		}
		CryptoProfile profile = header.profile;
		byte[] master;
		if (profile.kdf.passwordBased()) {
			requirePassword(password);
			master = master(profile, header.salt, password, session);
		} else {
			if (password == null || password.identity() == null) {
				throw new CryptoException("This file was encrypted for public keys: open it with your private key (Keys...)");
			}
			master = Recipients.open(header.stanzas, password.identity(), header.salt, profile.kdf);
		}
		byte[][] keys = layerKeys(master, password, header);
		if (header.commitment != null && !MessageDigest.isEqual(header.commitment, commitment(keys, header))) {
			wipe(keys);
			throw new CryptoException("Wrong password or key image, or the file is damaged or has been modified");
		}
		int overhead = profile.overheadPerChunk();
		int parallel = chunksAtOnce(profile.chunkSize());
		byte[] frame = new byte[profile.chunkSize() + overhead];
		try {
			long counter = 0;
			boolean last = false;
			while (!last) {
				List<byte[]> batch = new ArrayList<byte[]>();
				boolean truncated = false;
				while (batch.size() < parallel && !last) {
					int n = readFully(in, frame);
					last = n < frame.length;
					if (n < overhead) {
						truncated = true;
						break;
					}
					batch.add(Arrays.copyOf(frame, n));
				}
				// written in order, and only up to the first chunk that does not authenticate
				List<Future<byte[]>> opened = transform(batch, false, last && !truncated, counter, keys, header);
				try {
					for (Future<byte[]> done : opened) {
						out.write(result(done));
					}
				} finally {
					wipeResults(opened); // also the chunks that were opened but not written, after a failure
				}
				if (truncated) {
					throw new CryptoException("The file is truncated or damaged");
				}
				counter += batch.size();
			}
		} finally {
			wipe(keys);
			Arrays.fill(frame, (byte) 0);
		}
		out.flush();
		if (stripper != null) {
			SetEntry entry = stripper.entry();
			if (found != null) {
				found[0] = entry;
			}
		}
		return profile;
	}

	// ---------------------------------------------------------------- internals

	private static byte[] master(CryptoProfile profile, byte[] salt, CryptoKey password, KdfSession session)
			throws CryptoException {
		return session == null ? profile.kdf.derive(password.password(), salt, profile.kdfCost, MASTER_BYTES)
				: session.master(profile, salt, password, MASTER_BYTES);
	}

	/** Chunks worked on at the same time: they are independent, so they spread over the cores (at most 32 MiB in flight). */
	private static int chunksAtOnce(int chunkSize) {
		int cores = Math.min(8, Runtime.getRuntime().availableProcessors());
		return Math.max(1, Math.min(cores, (32 << 20) / chunkSize));
	}

	/**
	 * Shared, idle threads leave after 10 seconds. Not named "Crypter-*" on purpose: that prefix is for the threads of one
	 * operation, which the tests require to be gone when it ends. Layers run on these threads, so they must be thread safe.
	 */
	private static final ExecutorService WORKERS = newWorkers();

	private static ExecutorService newWorkers() {
		int n = Math.min(8, Runtime.getRuntime().availableProcessors());
		ThreadPoolExecutor pool = new ThreadPoolExecutor(n, n, 10, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>(),
				new ThreadFactory() {
					@Override
					public Thread newThread(Runnable r) {
						Thread t = new Thread(r, "ScreepT-crypto-pool");
						t.setDaemon(true);
						return t;
					}
				});
		pool.allowCoreThreadTimeOut(true);
		return pool;
	}

	/** Every chunk through all the layers, in parallel when there is more than one. The results keep the order. */
	private static List<Future<byte[]>> transform(List<byte[]> batch, final boolean encrypting, boolean endsFile,
			long firstCounter, final byte[][] keys, final Header header) throws CryptoException {
		List<Callable<byte[]>> jobs = new ArrayList<Callable<byte[]>>();
		for (int j = 0; j < batch.size(); j++) {
			final byte[] input = batch.get(j);
			final long counter = firstCounter + j;
			final boolean last = endsFile && j == batch.size() - 1;
			jobs.add(new Callable<byte[]>() {
				@Override
				public byte[] call() throws CryptoException {
					List<CipherLayer> layers = header.profile.getLayers();
					byte[] data = input;
					try {
						if (encrypting) {
							for (int i = 0; i < keys.length; i++) {
								data = layers.get(i).encrypt(keys[i], nonce(header.noncePrefix, counter), aad(header, last, i), data);
							}
						} else {
							for (int i = keys.length - 1; i >= 0; i--) {
								data = layers.get(i).decrypt(keys[i], nonce(header.noncePrefix, counter), aad(header, last, i), data);
							}
						}
						return data;
					} finally {
						if (encrypting) {
							Arrays.fill(input, (byte) 0);
						}
					}
				}
			});
		}
		List<Future<byte[]>> done = new ArrayList<Future<byte[]>>();
		if (jobs.size() == 1) {
			FutureTask<byte[]> task = new FutureTask<byte[]>(jobs.get(0));
			task.run();
			done.add(task);
		} else if (!jobs.isEmpty()) {
			try {
				done.addAll(WORKERS.invokeAll(jobs));
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new CryptoException("Interrupted");
			}
		}
		return done;
	}

	private static void wipeResults(List<Future<byte[]>> results) {
		for (Future<byte[]> f : results) {
			try {
				Arrays.fill(f.get(), (byte) 0);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			} catch (ExecutionException e) {
				// that chunk produced nothing
			}
		}
	}

	private static byte[] result(Future<byte[]> done) throws CryptoException {
		try {
			return done.get();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new CryptoException("Interrupted");
		} catch (ExecutionException e) {
			Throwable t = e.getCause();
			if (t instanceof CryptoException) {
				throw (CryptoException) t;
			}
			throw new CryptoException("Cipher failure", t);
		}
	}

	private static void requirePassword(CryptoKey key) throws CryptoException {
		if (key == null || key.password() == null || key.password().length == 0) {
			throw new CryptoException("The password is empty");
		}
	}

	private static byte[] random(int n) {
		byte[] b = new byte[n];
		RANDOM.nextBytes(b);
		return b;
	}

	private static int readFully(InputStream in, byte[] buf) throws IOException {
		int total = 0;
		while (total < buf.length) {
			int r = in.read(buf, total, buf.length - total);
			if (r < 0) {
				break;
			}
			total += r;
		}
		return total;
	}

	private static byte[] nonce(byte[] prefix, long counter) throws CryptoException {
		if (counter > 0xFFFFFFFFL) {
			throw new CryptoException("The file is too big for this chunk size");
		}
		byte[] n = new byte[CipherAlgorithm.NONCE_BYTES];
		System.arraycopy(prefix, 0, n, 0, PREFIX_BYTES);
		n[8] = (byte) (counter >>> 24);
		n[9] = (byte) (counter >>> 16);
		n[10] = (byte) (counter >>> 8);
		n[11] = (byte) counter;
		return n;
	}

	private static byte[] aad(Header header, boolean last, int layerIndex) {
		byte[] a = Arrays.copyOf(header.raw, header.raw.length + 2);
		a[a.length - 2] = (byte) (last ? 1 : 0);
		a[a.length - 1] = (byte) layerIndex;
		return a;
	}

	/** One key per layer from the master key, which is wiped. */
	private static byte[][] layerKeys(byte[] master, CryptoKey password, Header header) throws CryptoException {
		List<CipherLayer> layers = header.profile.getLayers();
		byte[][] keys = new byte[layers.size()][];
		Pbkdf2.Hmac mac = new Pbkdf2.Hmac(false, master); // HMAC-SHA256, wiped below (the JDK Mac keeps key copies)
		try {
			byte[] full = new byte[mac.length()];
			for (int i = 0; i < keys.length; i++) {
				byte[] label = ("SCP2/layer/" + i + "/" + layers.get(i).id()).getBytes(java.nio.charset.StandardCharsets.UTF_8);
				mac.mac(label, label.length, full);
				keys[i] = layers.get(i).deriveKey(full, password);
			}
			Arrays.fill(full, (byte) 0);
		} catch (CryptoException e) {
			wipe(keys);
			throw e;
		} finally {
			mac.wipe();
			Arrays.fill(master, (byte) 0);
		}
		return keys;
	}

	/** HMAC of the header under a key made of all the layer keys, so the key image is committed too. */
	private static byte[] commitment(byte[][] keys, Header header) throws CryptoException {
		byte[] key = null;
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			md.update("SCP2/v2/commitment-key".getBytes(StandardCharsets.US_ASCII));
			for (byte[] k : keys) {
				md.update((byte) (k.length >>> 8));
				md.update((byte) k.length);
				md.update(k);
			}
			key = md.digest();
		} catch (NoSuchAlgorithmException e) {
			throw new CryptoException("SHA-256 missing", e);
		}
		Pbkdf2.Hmac mac = new Pbkdf2.Hmac(false, key);
		try {
			byte[] out = new byte[mac.length()];
			mac.mac(header.base, header.base.length, out);
			return out;
		} finally {
			mac.wipe();
			Arrays.fill(key, (byte) 0);
		}
	}

	private static void wipe(byte[][] keys) {
		for (byte[] k : keys) {
			if (k != null) {
				Arrays.fill(k, (byte) 0);
			}
		}
	}

	/** Parsed or freshly built header; {@code raw} is exactly what is written to the file. */
	private static final class Header {
		final CryptoProfile profile;
		final byte[] salt;
		final byte[] noncePrefix;
		final int flags;
		/** Sealed file keys of a public key file, null for password files. */
		final byte[][] stanzas;
		/** Everything before the commitment: what the commitment covers. */
		final byte[] base;
		/** Null in version 1 files. */
		byte[] commitment;
		byte[] raw;

		Header(int version, CryptoProfile profile, byte[] salt, byte[] noncePrefix, int flags, byte[][] stanzas) {
			this.profile = profile;
			this.salt = salt;
			this.noncePrefix = noncePrefix;
			this.flags = flags;
			this.stanzas = stanzas;
			ByteArrayOutputStream b = new ByteArrayOutputStream();
			b.write(MAGIC, 0, MAGIC.length);
			b.write(version);
			b.write(profile.kdf.id);
			int cost = profile.kdfCost;
			b.write(cost >>> 24);
			b.write(cost >>> 16);
			b.write(cost >>> 8);
			b.write(cost);
			b.write(profile.chunkLog2);
			b.write(profile.getLayers().size());
			for (CipherLayer c : profile.getLayers()) {
				b.write(c.id());
			}
			b.write(salt, 0, salt.length);
			b.write(noncePrefix, 0, noncePrefix.length);
			if (version != VERSION_NO_COMMITMENT) {
				b.write(flags);
			}
			if (stanzas != null) {
				for (byte[] s : stanzas) {
					b.write(s, 0, s.length);
				}
			}
			this.base = b.toByteArray();
			this.raw = base;
		}

		void commit(byte[] value) {
			commitment = value;
			raw = Arrays.copyOf(base, base.length + value.length);
			System.arraycopy(value, 0, raw, base.length, value.length);
		}

		static Header read(InputStream in) throws IOException, CryptoException {
			byte[] fixed = new byte[MAGIC.length + 1 + 1 + 4 + 1 + 1];
			if (readFully(in, fixed) < fixed.length || !isEngineData(fixed)) {
				throw new CryptoException("Not a ScreepT encrypted file");
			}
			int version = fixed[4] & 0xff;
			if (version != VERSION && version != VERSION_NO_COMMITMENT) {
				throw new CryptoException("Unsupported file version " + version);
			}
			KdfAlgorithm kdf = KdfAlgorithm.fromId(fixed[5] & 0xff);
			int cost = ((fixed[6] & 0xff) << 24) | ((fixed[7] & 0xff) << 16) | ((fixed[8] & 0xff) << 8) | (fixed[9] & 0xff);
			int chunkLog2 = fixed[10] & 0xff;
			int n = fixed[11] & 0xff;
			if (!kdf.isCostAcceptable(cost) || chunkLog2 < 10 || chunkLog2 > 26 || n < 1 || n > CryptoProfile.MAX_LAYERS) {
				throw new CryptoException("Invalid or damaged file header");
			}
			byte[] ids = new byte[n];
			byte[] salt = new byte[SALT_BYTES];
			byte[] prefix = new byte[PREFIX_BYTES];
			if (readFully(in, ids) < n || readFully(in, salt) < SALT_BYTES || readFully(in, prefix) < PREFIX_BYTES) {
				throw new CryptoException("Invalid or damaged file header");
			}
			int flags = 0;
			if (version != VERSION_NO_COMMITMENT) {
				flags = in.read();
				if (flags < 0 || (flags & ~FLAG_SET_ENTRY) != 0) {
					throw new CryptoException("Invalid or damaged file header");
				}
			}
			List<CipherLayer> layers = new ArrayList<CipherLayer>();
			for (byte id : ids) {
				layers.add(CipherAlgorithm.fromId(id & 0xff));
			}
			byte[][] stanzas = null;
			if (!kdf.passwordBased()) {
				stanzas = new byte[cost][Recipients.stanzaBytes(kdf)];
				for (byte[] s : stanzas) {
					if (readFully(in, s) < s.length) {
						throw new CryptoException("Invalid or damaged file header");
					}
				}
			}
			Header header;
			try {
				header = new Header(version, new CryptoProfile(kdf, cost, chunkLog2, layers), salt, prefix, flags, stanzas);
			} catch (IllegalArgumentException e) { // for example no authenticated layer: never a valid file
				throw new CryptoException("Invalid or damaged file header", e);
			}
			if (version != VERSION_NO_COMMITMENT) {
				byte[] commitment = new byte[COMMITMENT_BYTES];
				if (readFully(in, commitment) < COMMITMENT_BYTES) {
					throw new CryptoException("Invalid or damaged file header");
				}
				header.commit(commitment);
			}
			return header;
		}
	}
}
