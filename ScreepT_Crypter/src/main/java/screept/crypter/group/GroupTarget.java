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
package screept.crypter.group;

import java.io.IOException;
import java.util.List;

import screept.crypter.engine.CryptoException;

/** Whatever holds the events of one group and can swap them with another holder: a member ({@link GroupNode}) or a relay's store */
public interface GroupTarget {

	/** What this holder has: 8 bytes of every event id */
	byte[] have();

	/** The events (raw) that a holder with {@code theirHave} lacks, ancestors first */
	List<byte[]> missingFor(byte[] theirHave);

	/** Takes events; returns how many were new */
	int receive(List<byte[]> blobs) throws IOException, CryptoException;
}
