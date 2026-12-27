package screept.launcher.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class JvmProfilesTest {

	@Test
	public void lowMemorySettingsOnlyForTheCollectorsThatNeedThem() {
		String g1 = JvmProfiles.memorySettings(" " + JvmProfiles.GC_G1 + " ");
		assertTrue(g1, g1.contains("-XX:GCTimeRatio=4") && g1.contains("-XX:MaxHeapFreeRatio=35") && g1.contains("-XX:ParallelGCThreads="));
		assertTrue(JvmProfiles.memorySettings(JvmProfiles.GC_SERIAL).startsWith("-XX:MinHeapFreeRatio"));
		assertEquals("chosen for speed", "", JvmProfiles.memorySettings(JvmProfiles.GC_PARALLEL));
		assertEquals("", JvmProfiles.memorySettings(null));
		assertEquals("", JvmProfiles.memorySettings("-XX:+UseZGC"));
	}

	@Test
	public void theDefaultsAreTheMediumProfile() {
		assertEquals(JvmProfiles.MEDIUM, JvmProfiles.match(IniFileManager.DEFAULT_INITIAL_MEMORY_MB, IniFileManager.DEFAULT_JVM_STACK_MB, IniFileManager.DEFAULT_JVM_GC));
	}
}
