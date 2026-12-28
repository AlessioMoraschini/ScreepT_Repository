package screept.general.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class IdleMemoryTrimTest {

	private static final long REST = IdleMemoryTrim.REST_MS;
	private static final long PAUSE = IdleMemoryTrim.PAUSE_MS;

	@Test
	public void onlyWhenTheHeapGrewAndNobodyIsWorking() {
		assertTrue(IdleMemoryTrim.isWorth(900, 60, REST, PAUSE, false));
		assertFalse("somebody is working", IdleMemoryTrim.isWorth(900, 60, REST - 1, PAUSE, false));
		assertTrue("minimized", IdleMemoryTrim.isWorth(900, 60, 0, PAUSE, true));
		assertFalse("just done", IdleMemoryTrim.isWorth(900, 60, REST, PAUSE - 1, true));
		assertFalse("nothing to gain", IdleMemoryTrim.isWorth(60 + IdleMemoryTrim.WORTH_MB - 1, 60, REST, PAUSE, true));
	}
}
