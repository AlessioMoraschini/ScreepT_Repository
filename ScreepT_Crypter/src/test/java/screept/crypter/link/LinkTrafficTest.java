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
package screept.crypter.link;

import static org.junit.Assert.assertEquals;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

import screept.crypter.link.server.LinkServerClient.Traffic;

/** The traffic of the day at the server: the limit that comes first is the one to show. */
public class LinkTrafficTest {

	private static Map<String, Object> part(long used, long limit) {
		Map<String, Object> m = new HashMap<String, Object>();
		m.put("used", used);
		m.put("limit", limit);
		return m;
	}

	private static Traffic traffic(Map<String, Object> chat, Map<String, Object> address) {
		Map<String, Object> m = new HashMap<String, Object>();
		m.put("chat", chat);
		m.put("address", address);
		return new Traffic(m);
	}

	@Test
	public void theNearestLimitIsShown() {
		Traffic t = traffic(part(30, 300), part(100, 500));
		assertEquals("the network", 20, t.percent(0));
		assertEquals(500, t.limit(0));
		assertEquals("with a big file the chat comes first", 110, t.percent(300));
		assertEquals(300, t.limit(300));
	}

	@Test
	public void aServerThatCountsLessOrNothingIsUnderstood() {
		assertEquals(50, traffic(null, part(250, 500)).percent(0));
		assertEquals(0, traffic(null, null).percent(1000));
		assertEquals(0, traffic(null, null).limit(0));
		assertEquals("never a number too long to show", 999, traffic(part(1, 1), null).percent(1L << 40));
	}
}
