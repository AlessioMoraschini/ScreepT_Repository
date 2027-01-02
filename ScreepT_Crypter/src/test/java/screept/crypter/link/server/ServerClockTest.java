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
package screept.crypter.link.server;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.sun.net.httpserver.HttpServer;

/** A PC whose clock is hours wrong can use the server all the same: a small server on 127.0.0.1 that looks only at the time */
public class ServerClockTest {

	private static final long HOUR = 3600000;

	private HttpServer server;
	private volatile long ahead;
	private volatile int refused;
	private volatile int taken;
	private long last;

	@Before
	public void start() throws IOException {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
		server.createContext("/v1", x -> {
			java.io.ByteArrayOutputStream body = new java.io.ByteArrayOutputStream();
			byte[] b = new byte[4096];
			int n;
			while ((n = x.getRequestBody().read(b)) > 0) {
				body.write(b, 0, n);
			}
			String answer = "{\"name\":\"clock\"}";
			int status = 200;
			if (body.size() > 0) {
				Map<String, Object> asked = MiniJson.parseObject(new String(body.toByteArray(), StandardCharsets.UTF_8));
				long ts = ((Number) asked.get("ts")).longValue();
				long now = System.currentTimeMillis() + ahead;
				if (Math.abs(now - ts) > 300000) {
					status = 400;
					refused++;
					answer = "{\"error\":\"clock\",\"message\":\"wrong\",\"time\":" + now / 1000 + "}";
				} else if (x.getRequestURI().getPath().endsWith("/presence") && ts <= last) {
					status = 409;
					answer = "{\"error\":\"stale\",\"message\":\"older\"}";
				} else {
					taken++;
					last = x.getRequestURI().getPath().endsWith("/presence") ? ts : last;
				}
			}
			byte[] out = answer.getBytes(StandardCharsets.UTF_8);
			x.sendResponseHeaders(status, out.length);
			x.getResponseBody().write(out);
			x.close();
		});
		server.start();
	}

	@After
	public void stop() {
		server.stop(0);
	}

	private static void hello(LinkServerClient client, ServerIdentity me) throws IOException {
		client.presence(me, "", "", "ScreepT", Collections.<String>emptyList(), Collections.<String, String>emptyMap());
	}

	@Test
	public void theTimeOfTheServerIsUsedWhenOursIsWrong() throws Exception {
		LinkServerClient client = new LinkServerClient("http://127.0.0.1:" + server.getAddress().getPort() + "/v1", "", null);
		ServerIdentity me = ServerIdentity.generate();
		hello(client, me);
		assertEquals(0, refused);
		for (long wrong : new long[] { 3 * HOUR, -5 * HOUR, 0 }) { // also when somebody puts the clock right again
			ahead = wrong;
			last = 0;
			refused = 0;
			taken = 0;
			hello(client, me);
			hello(client, me);
			client.lookup(me, "somebody");
			client.letterPut(me, LinkServerClient.dropOf(new byte[32]), new byte[10]);
			client.forget(me);
			assertEquals("learned with one refusal", 1, refused);
			assertEquals(5, taken);
			assertTrue(Math.abs(client.now() - System.currentTimeMillis() - wrong) < 5000);
		}
	}
}
