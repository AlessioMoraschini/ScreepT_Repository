
import java.io.IOException;

import org.junit.Test;

import network.NetworkUtils;
import os.commons.utils.SysUtils;
import test.util.utils.TestUtils;

public class NetworkUtilsTest {
	
	@Test
	public void testOutputConsole() throws IOException {
		Process result = Runtime.getRuntime().exec("netstat -rn");
		TestUtils.print(SysUtils.readProcessOutput(result.getInputStream()));
	}
}
