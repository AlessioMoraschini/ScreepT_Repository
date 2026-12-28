package network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Arrays;

import org.junit.Test;

/** Default gateway from the text of /proc/net/route */
public class LinuxGatewayTest {

	private static final String HEAD = "Iface\tDestination\tGateway \tFlags\tRefCnt\tUse\tMetric\tMask\t\tMTU\tWindow\tIRTT";

	@Test
	public void readsTheDefaultRoute() {
		assertEquals("192.168.1.254", NetworkUtils.gatewayOf(Arrays.asList(HEAD,
				"eth0\t0001A8C0\t00000000\t0001\t0\t0\t100\t00FFFFFF\t0\t0\t0",
				"eth0\t00000000\tFE01A8C0\t0003\t0\t0\t100\t00000000\t0\t0\t0")));
	}

	@Test
	public void noDefaultRouteIsNull() {
		assertNull(NetworkUtils.gatewayOf(Arrays.asList(HEAD, "eth0\t0001A8C0\t00000000\t0001\t0\t0\t100\t00FFFFFF\t0\t0\t0", "")));
	}
}
