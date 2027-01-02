package updates;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.sun.net.httpserver.HttpServer;

import various.common.light.network.utils.DownloadUtils;
import various.common.light.utility.hash.ChecksumHasher;
import various.common.light.utility.hash.HashingFunction;

/** The license on the site is compared with the one of the application (here the site is a server on this computer) */
public class LicenseCheckerTest {

	private static final File LICENSE_FILE = new File("./TEST_FILES/License_ScreepT.html");

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void theSameLicenseIsRecognized() throws Throwable {
		assertTrue(sameAsOurs(Files.readAllBytes(LICENSE_FILE.toPath())));
	}

	@Test
	public void aNewLicenseIsNoticed() throws Throwable {
		assertFalse(sameAsOurs("<html>new license</html>".getBytes(StandardCharsets.UTF_8)));
	}

	private boolean sameAsOurs(byte[] online) throws Throwable {
		HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
		server.createContext("/", exchange -> {
			exchange.sendResponseHeaders(200, online.length);
			exchange.getResponseBody().write(online);
			exchange.close();
		});
		server.start();
		try {
			URL url = new URL("http://127.0.0.1:" + server.getAddress().getPort() + "/license.html");
			File downloaded = DownloadUtils.downloadFile(true, url, new File(tmp.getRoot(), "license.html").getPath(), null);
			return ChecksumHasher.equalsFilesChecksum(downloaded, LICENSE_FILE, HashingFunction.SHA512);
		} finally {
			server.stop(0);
		}
	}
}
