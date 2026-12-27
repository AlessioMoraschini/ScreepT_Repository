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
package screept.gui.speech;

import java.util.ArrayList;
import java.util.List;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;

/** The speakers and the microphones of the computer, by name */
final class AudioDevices {

	private static final int SPEAKER_RATE = 22050;

	private AudioDevices() {
	}

	static AudioFormat format(int rate) {
		return new AudioFormat(rate, 16, 1, true, false);
	}

	static List<String> outputs() {
		return names(new DataLine.Info(SourceDataLine.class, format(SPEAKER_RATE)));
	}

	static List<String> inputs(int rate) {
		return names(new DataLine.Info(TargetDataLine.class, format(rate)));
	}

	private static List<String> names(DataLine.Info line) {
		List<String> result = new ArrayList<String>();
		for (Mixer.Info info : AudioSystem.getMixerInfo()) {
			try {
				if (AudioSystem.getMixer(info).isLineSupported(line) && !result.contains(info.getName())) {
					result.add(info.getName());
				}
			} catch (RuntimeException e) {
				// a device that cannot even be asked is not one to offer
			}
		}
		return result;
	}

	/** The device chosen, or the one of the system when none is chosen or the chosen one is not plugged in */
	static SourceDataLine output(String name, int rate) throws LineUnavailableException {
		return (SourceDataLine) line(name, new DataLine.Info(SourceDataLine.class, format(rate)));
	}

	static TargetDataLine input(String name, int rate) throws LineUnavailableException {
		return (TargetDataLine) line(name, new DataLine.Info(TargetDataLine.class, format(rate)));
	}

	private static DataLine line(String name, DataLine.Info line) throws LineUnavailableException {
		if (name != null && !name.isEmpty()) {
			for (Mixer.Info info : AudioSystem.getMixerInfo()) {
				if (info.getName().equals(name) && AudioSystem.getMixer(info).isLineSupported(line)) {
					return (DataLine) AudioSystem.getMixer(info).getLine(line);
				}
			}
		}
		try {
			return (DataLine) AudioSystem.getLine(line);
		} catch (IllegalArgumentException e) {
			throw new LineUnavailableException(e.getMessage());
		}
	}
}
