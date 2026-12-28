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
package gui.texteditor.commons.om;

import java.util.function.Consumer;

/** Tells the application which feature of the editor was used, by its id. Nothing happens if nobody listens */
public final class FeatureUse {

	private static volatile Consumer<String> listener;

	private FeatureUse() {
	}

	public static void setListener(Consumer<String> newListener) {
		listener = newListener;
	}

	public static void report(String feature) {
		Consumer<String> current = listener;
		if (current != null) {
			current.accept(feature);
		}
	}
}
