package screept.gui.frames.releasenotes;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WhatsNewSeenTest {

	@Test
	public void sameVersionIsSeen() {
		assertTrue(WhatsNewDialog.covers("0.9.115", "0.9.115"));
	}

	@Test
	public void anOlderCopyDoesNotShowAgainAfterANewerOneWasSeen() {
		assertTrue(WhatsNewDialog.covers("0.9.116", "0.9.115"));
		assertTrue(WhatsNewDialog.covers("1.0", "0.9.999"));
	}

	@Test
	public void aNewVersionIsShown() {
		assertFalse(WhatsNewDialog.covers("0.9.115", "0.9.116"));
		assertFalse(WhatsNewDialog.covers("0.9.99", "0.9.100"));
	}

	@Test
	public void nothingSeenOrUnreadableValues() {
		assertFalse(WhatsNewDialog.covers(null, "0.9.116"));
		assertFalse(WhatsNewDialog.covers("", "0.9.116"));
		assertFalse(WhatsNewDialog.covers("garbage", "0.9.116"));
		assertFalse(WhatsNewDialog.covers("0.9.116", "Unknown Version"));
	}
}
