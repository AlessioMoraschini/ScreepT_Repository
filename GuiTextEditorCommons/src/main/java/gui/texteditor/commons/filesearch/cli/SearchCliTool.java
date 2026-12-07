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
 *	 http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the
 * License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND,
 * either express or implied. See the License for the specific language governing permissions
 * and limitations under the License.
 */
package gui.texteditor.commons.filesearch.cli;

import java.io.OutputStream;
import java.io.PrintStream;

import various.common.light.cli.CliTool;

/** {@code scpt search}: search in files from the command line (see {@link SearchCli}) */
public class SearchCliTool implements CliTool {

	@Override
	public String name() {
		return "search";
	}

	@Override
	public String summary() {
		return "search text in files at full speed (the engine of Search in files)";
	}

	@Override
	public int run(String[] args, OutputStream out, PrintStream err) {
		return SearchCli.run(args, out, err);
	}
}
