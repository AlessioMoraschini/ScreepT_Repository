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
package screept.gui.panels;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import screept.crypter.om.CrypterResultDTO;
import various.common.light.i18n.I18n;

/** Outcome of a Creept or DeCreept run on several files: it succeeded only if every one of them did. */
final class CrypterBatchOutcome {

	private static final int MAX_LISTED = 15;

	private final List<String> failed = new ArrayList<>();
	private int total;
	private boolean interrupted;

	/** @param result null when the file could not even be tried */
	/** Missing, renamed or foreign files, summed over the folders and zips of this run. */
	final screept.crypter.engine.FolderReport report = new screept.crypter.engine.FolderReport();

	void record(File file, CrypterResultDTO result) {
		total++;
		if (result != null) {
			report.add(result.report);
		}
		if (result != null && result.interrupted) {
			interrupted = true;
		}
		if (result == null || !result.resultOK || result.interrupted) {
			failed.add(file.getName());
		}
	}

	boolean isInterrupted() {
		return interrupted;
	}

	CrypterResultDTO result() {
		return new CrypterResultDTO(total > 0 && failed.isEmpty(), interrupted);
	}

	/** Names of the files that failed, to append to the error message; empty when there is nothing to add */
	String failureReport() {
		if (failed.isEmpty() || total < 2) {
			return "";
		}
		StringBuilder out = new StringBuilder("\n\n").append(I18n.fmt("crypter.batch_failed", failed.size(), total));
		for (int i = 0; i < Math.min(failed.size(), MAX_LISTED); i++) {
			out.append("\n  - ").append(failed.get(i));
		}
		if (failed.size() > MAX_LISTED) {
			out.append("\n  ... +").append(failed.size() - MAX_LISTED);
		}
		return out.toString();
	}
}
