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
package screept.gui.chat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Constructor;

import org.junit.Assume;
import org.junit.Test;

import screept.gui.chat.ChatFirewall.Answer;
import screept.gui.chat.ChatFirewall.Kind;
import screept.gui.chat.ChatFirewall.Outcome;

/** Nothing here changes the firewall of the PC: the scripts are only read */
public class ChatFirewallTest {

	private static final String EXE = "C:\\Users\\D'Anna\\jre\\bin\\javaw.exe";
	private static final String ASKED = "TCP Query User{58F2}" + EXE + "\tv2.10|Action=%s|Active=%s|Dir=In|Protocol=%s|Profile=Public|App=" + EXE + "|Name=Java|\r\n";
	private static final String OURS = "{AB-1}\tv2.33|Action=Allow|Active=TRUE|Dir=In|Protocol=6|LPort=47650|App=" + EXE + "|Name=ScreepT chat|\r\n";

	private static ChatFirewall linux(Kind kind) throws Exception {
		Constructor<ChatFirewall> c = ChatFirewall.class.getDeclaredConstructor(Kind.class, String.class);
		c.setAccessible(true);
		return c.newInstance(kind, null);
	}

	@Test
	public void windowsRules() throws Exception {
		assertEquals(Answer.CLOSED, ChatFirewall.parseWindows(EXE + "\r\n").answer(47650));
		ChatFirewall open = ChatFirewall.parseWindows(EXE + "\r\n" + OURS + String.format(ASKED, "Block", "FALSE", "6") + String.format(ASKED, "Block", "TRUE", "17"));
		assertEquals(Answer.OPEN, open.answer(47650));
		assertEquals("the port was changed", Answer.CLOSED, open.answer(4000));
		ChatFirewall blocked = ChatFirewall.parseWindows(EXE + "\r\n" + OURS + String.format(ASKED, "Block", "TRUE", "6"));
		assertEquals("a block wins", Answer.BLOCKED, blocked.answer(47650));
		String asked = String.format(ASKED, "Allow", "TRUE", "6");
		ChatFirewall allowed = ChatFirewall.parseWindows(EXE + "\r\nnetworks=Public\r\n" + asked);
		assertEquals("the first question of Windows was answered Allow", Answer.OPEN, allowed.answer(4000));
		assertFalse("nothing of ours to remove", allowed.hasOwnRules());
		assertEquals("allowed on another type of network", Answer.CLOSED, ChatFirewall.parseWindows(EXE + "\r\nnetworks=Private\r\n" + asked).answer(47650));
		assertEquals("ours is about every network", Answer.OPEN, ChatFirewall.parseWindows(EXE + "\r\nnetworks=Private\r\n" + OURS).answer(47650));
		String script = blocked.windowsChange(true, 47650);
		assertTrue(script, script.contains("Disable-NetFirewallRule -Name 'TCP Query User{58F2}C:\\Users\\D''Anna"));
		assertTrue(script, script.contains("-Program 'C:\\Users\\D''Anna\\jre\\bin\\javaw.exe' -Direction Inbound -LocalPort 47650"));
		assertTrue(script, script.contains("-Direction Outbound"));
		String closing = blocked.windowsChange(false, 47650);
		assertTrue(closing, closing.contains("Remove-NetFirewallRule"));
		assertFalse(closing, closing.contains("New-NetFirewallRule") || closing.contains("Disable-"));
	}

	@Test
	public void linuxCommands() throws Exception {
		assertEquals("ufw allow in 47650/tcp comment 'ScreepT chat' && ufw allow out 47650/tcp comment 'ScreepT chat'", linux(Kind.UFW).linuxChange(true, 47650));
		assertEquals("sudo ufw delete allow in 47650/tcp && sudo ufw delete allow out 47650/tcp", linux(Kind.UFW).command(false, 47650));
		assertEquals("firewall-cmd --add-port=47650/tcp && firewall-cmd --permanent --add-port=47650/tcp", linux(Kind.FIREWALLD).linuxChange(true, 47650));
		assertTrue(ChatFirewall.isUfwOn("# /etc/ufw/ufw.conf\n\nENABLED=yes\nLOGLEVEL=low\n"));
		assertFalse(ChatFirewall.isUfwOn("# set ENABLED=yes to start\nENABLED=no\n"));
	}

	@Test
	public void refusingIsNotAFailure() {
		assertEquals(Outcome.DONE, ChatFirewall.outcome(0));
		assertEquals(Outcome.CANCELLED, ChatFirewall.outcome(1223));
		assertEquals(Outcome.CANCELLED, ChatFirewall.outcome(126));
		assertEquals(Outcome.FAILED, ChatFirewall.outcome(1));
	}

	@Test
	public void theRulesOfThisPcCanBeRead() throws Exception {
		Assume.assumeTrue(System.getProperty("os.name").startsWith("Windows"));
		ChatFirewall now = ChatFirewall.read();
		assertEquals(Kind.WINDOWS, now.kind);
		assertTrue(now.windowsChange(true, 1), now.windowsChange(true, 1).matches("(?s).*-Program '[^']*java[w]?\\.exe'.*"));
	}

	@Test
	public void theRowOffersWhatCanBeDone() throws Exception {
		Assume.assumeTrue(System.getProperty("os.name").startsWith("Windows"));
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			try {
				FirewallRow row = new FirewallRow(() -> 47650);
				ChatFirewall firewall = ChatFirewall.parseWindows(EXE + "\r\n" + OURS);
				row.show(firewall, Answer.CLOSED, null, null, 47650);
				assertTrue(row.canOpen() && !row.canClose());
				row.show(firewall, Answer.OPEN, Outcome.DONE, true, 47650);
				assertTrue(row.canClose() && !row.canOpen());
				assertTrue(row.stateText(), row.stateText().contains("47650"));
				row.show(linux(Kind.UFW), Answer.UNKNOWN, null, null, 47650);
				assertTrue(row.canClose() && row.canOpen());
				row.show(linux(Kind.NONE), Answer.UNKNOWN, null, null, 47650);
				assertFalse(row.canClose() || row.canOpen());
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		});
	}
}
