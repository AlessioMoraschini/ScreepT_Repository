/**
 *
 * =========================================================================================
 *  Copyright (C) 2019-2026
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
package screept.launcher.gui.utils;

import static org.junit.Assert.assertArrayEquals;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;
import java.util.Random;

import org.junit.Test;

/** The squares of the launcher animation are blended by hand, much faster than Graphics: the picture must be the same */
public class LauncherBackdropPanelTest {

	private static int[] pixels(BufferedImage image) {
		return ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
	}

	@Test
	public void theInkGivesTheSamePixelsAsGraphics() {
		BufferedImage expected = new BufferedImage(97, 61, BufferedImage.TYPE_INT_RGB);
		Random random = new Random(3);
		for (int i = 0; i < pixels(expected).length; i++) {
			pixels(expected)[i] = random.nextInt(0x1000000);
		}
		int[] painted = pixels(expected).clone();
		Graphics2D g = expected.createGraphics();
		for (int i = 0; i < 3000; i++) {
			Color color = new Color(random.nextInt(256), random.nextInt(256), random.nextInt(256), i % 5 == 0 ? 255 : random.nextInt(256));
			int x = random.nextInt(110) - 6, y = random.nextInt(75) - 6, w = 1 + random.nextInt(6), h = 1 + random.nextInt(6);
			g.setColor(color);
			g.fillRect(x, y, w, h);
			new LauncherBackdropPanel.Ink(color).fill(painted, 97, x, y, w, h);
		}
		g.dispose();
		// only the colors: the first byte is not used
		assertArrayEquals(Arrays.stream(pixels(expected)).map(p -> p & 0xFFFFFF).toArray(), Arrays.stream(painted).map(p -> p & 0xFFFFFF).toArray());
	}
}
