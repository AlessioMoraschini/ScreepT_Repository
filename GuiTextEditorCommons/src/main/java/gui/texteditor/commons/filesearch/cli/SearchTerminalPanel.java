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

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;

import gui.commons.frameutils.frame.terminal.ShellLauncher;
import gui.commons.frameutils.frame.terminal.TerminalPanel;
import gui.texteditor.commons.logsearch.SearchMonitor;
import various.common.light.i18n.I18n;
import various.common.light.utility.log.SafeLogger;

/**
 * Command line mode of Search in files, inside its window: the interactive shell of ScreepT (the same terminal of the shell
 * panel of the editor: cmd, PowerShell or Git Bash on Windows, the user's shell on Linux and macOS) where {@code screept-search}
 * is a command. Each search chosen in the window is typed there and run; the shell stays open for the next ones (Up arrow
 * to change one, {@code screept-search --help} for the options). Every search run in it goes to the speed monitor.
 */
public class SearchTerminalPanel extends JPanel {
	private static final long serialVersionUID = 1L;
	private static final SafeLogger logger = new SafeLogger(SearchTerminalPanel.class);

	private static final AtomicInteger COUNTER = new AtomicInteger();
	private static File sessionDir;

	private final TerminalPanel terminal = new TerminalPanel();
	private final String[] shell = ShellLauncher.command();
	private final File statsFile;
	private final Timer statsPoll;
	private long statsRead;
	private boolean started;
	/** Folder the shell starts in: the one of the first source of the last search */
	private File workDir = new File(System.getProperty("user.home"));

	public SearchTerminalPanel() throws IOException {
		super(new BorderLayout(0, 4));
		setBorder(BorderFactory.createEmptyBorder(6, 8, 8, 8));
		File dir = sessionDir();
		statsFile = new File(dir, "stats-" + COUNTER.incrementAndGet() + ".log");
		statsFile.deleteOnExit();

		Map<String, String> env = new HashMap<>();
		String pathKey = "PATH";
		for (String key : System.getenv().keySet()) {
			if (key.equalsIgnoreCase("PATH"))
				pathKey = key;
		}
		String path = System.getenv(pathKey);
		File bin = new File(dir, isPosix(shell) ? "sh" : "win");
		env.put(pathKey, bin.getAbsolutePath() + (path == null || path.isEmpty() ? "" : File.pathSeparator + path));
		env.put(SearchCli.ENV_STATS_FILE, statsFile.getAbsolutePath());
		env.put(SearchCli.ENV_COLOR, "1");
		terminal.setExtraEnvironment(env);

		JPanel header = new JPanel(new BorderLayout(8, 0));
		JLabel caption = new JLabel(I18n.t("fsearch.terminal_caption"));
		caption.setToolTipText(I18n.t("fsearch.mode_tip"));
		JButton help = new JButton(I18n.t("fsearch.terminal_help"));
		help.setToolTipText("screept-search --help");
		help.addActionListener(e -> type("screept-search --help"));
		header.add(caption, BorderLayout.CENTER);
		header.add(help, BorderLayout.LINE_END);
		add(header, BorderLayout.NORTH);
		add(terminal, BorderLayout.CENTER);
		setPreferredSize(new Dimension(900, 420));

		statsPoll = new Timer(700, e -> readStats());
		statsPoll.start();
	}

	/**
	 * Runs this search in the shell (started the first time, in the folder of the first source).
	 * @param cliArgs the arguments of {@link SearchCli} (options, text, folders)
	 */
	public void run(List<String> cliArgs, List<File> sources) {
		try {
			File argsFile = new File(sessionDir(), "search-" + COUNTER.incrementAndGet() + ".args");
			List<String> lines = new ArrayList<>();
			lines.add("--banner");
			lines.add("--stats");
			lines.addAll(cliArgs);
			Files.write(argsFile.toPath(), lines, StandardCharsets.UTF_8);
			argsFile.deleteOnExit();
			String command = "screept-search --args-file " + quoteForShell(argsFile.getAbsolutePath(), shell);

			File first = sources == null || sources.isEmpty() ? null : sources.get(0);
			if (first != null)
				workDir = first.isDirectory() ? first : first.getAbsoluteFile().getParentFile();
			type(command);
		} catch (IOException e) {
			logger.error("Cannot run the command line search", e);
		}
	}

	/** Starts the shell, if it is not running, in the folder of the first source (or the home folder) */
	public void open(List<File> sources) {
		File first = sources == null || sources.isEmpty() ? null : sources.get(0);
		if (first != null)
			workDir = first.isDirectory() ? first : first.getAbsoluteFile().getParentFile();
		if (!started || !terminal.isAlive()) {
			terminal.setRestartAction(() -> start(workDir, null));
			start(workDir, null);
		}
	}

	/** Types a command in the shell (started if needed), replacing what is on the prompt */
	private void type(String command) {
		if (!started || !terminal.isAlive()) {
			terminal.setRestartAction(() -> start(workDir, null));
			start(workDir, command + "\r");
			return;
		}
		// Ctrl+U empties the line of a POSIX shell, Esc the one of cmd and PowerShell
		terminal.sendWhenReady((isPosix(shell) ? "\u0015" : "\u001b") + command + "\r");
		terminal.focusTerminal();
	}

	private void start(File directory, String typed) {
		try {
			terminal.start(directory.getAbsolutePath());
			started = true;
			if (typed != null)
				terminal.sendWhenReady(typed);
			terminal.focusTerminal();
		} catch (IOException e) {
			logger.error("Cannot start the shell of the command line search", e);
		}
	}

	public void focusTerminal() {
		terminal.focusTerminal();
	}

	/** Closes the shell; the panel cannot be used any more */
	public void dispose() {
		statsPoll.stop();
		readStats();
		terminal.dispose();
		statsFile.delete();
	}

	/** New lines of the stats file (one per finished search) go to the speed monitor */
	private void readStats() {
		if (!statsFile.isFile() || statsFile.length() <= statsRead)
			return;
		try (RandomAccessFile in = new RandomAccessFile(statsFile, "r")) {
			in.seek(statsRead);
			byte[] bytes = new byte[(int) (in.length() - statsRead)];
			in.readFully(bytes);
			int end = -1;
			for (int i = bytes.length - 1; i >= 0 && end < 0; i--) {
				if (bytes[i] == '\n')
					end = i;
			}
			if (end < 0)
				return; // a line still being written
			statsRead += end + 1;
			for (String line : new String(bytes, 0, end, StandardCharsets.UTF_8).split("\n"))
				record(line.trim());
		} catch (IOException | RuntimeException e) {
			logger.warn("Cannot read the statistics of the command line search: " + e.getMessage());
		}
	}

	/** "v1 nanos bytes files lines method threads regex matchCase word" (written by {@link SearchCli}) */
	static boolean record(String line) {
		String[] f = line.split(" ");
		if (f.length < 10 || !f[0].equals("v1"))
			return false;
		try {
			SearchMonitor.recordFileSearch(Long.parseLong(f[1]), Long.parseLong(f[2]), Long.parseLong(f[3]), Long.parseLong(f[4]),
					Integer.parseInt(f[5]), Integer.parseInt(f[6]), f[7].equals("1"), f[8].equals("1"), f[9].equals("1"), true);
			return true;
		} catch (NumberFormatException e) {
			return false;
		}
	}

	static boolean isPosix(String[] shell) {
		String name = new File(shell[0]).getName().toLowerCase(Locale.ROOT);
		return !(name.startsWith("cmd") || name.startsWith("powershell") || name.startsWith("pwsh"));
	}

	/** The path as one argument of the shell: single quotes for POSIX shells and PowerShell, double quotes for cmd */
	static String quoteForShell(String path, String[] shell) {
		String name = new File(shell[0]).getName().toLowerCase(Locale.ROOT);
		if (name.startsWith("cmd"))
			return "\"" + path + "\"";
		if (name.startsWith("powershell") || name.startsWith("pwsh"))
			return "'" + path.replace("'", "''") + "'";
		return "'" + path.replace("'", "'\\''") + "'";
	}

	/** Folder of this ScreepT session with the screept-search commands (win: .cmd for cmd and PowerShell, sh: for POSIX shells) */
	static synchronized File sessionDir() throws IOException {
		if (sessionDir != null && sessionDir.isDirectory())
			return sessionDir;
		String pid = java.lang.management.ManagementFactory.getRuntimeMXBean().getName().split("@")[0];
		File dir = new File(System.getProperty("java.io.tmpdir"), "ScreepT-search-" + pid);
		File win = new File(dir, "win"), sh = new File(dir, "sh");
		if (!win.isDirectory() && !win.mkdirs() || !sh.isDirectory() && !sh.mkdirs())
			throw new IOException("Cannot create " + dir);
		dir.deleteOnExit();
		win.deleteOnExit();
		sh.deleteOnExit();

		String java = new File(System.getProperty("java.home"), "bin" + File.separator + (File.separatorChar == '\\' ? "java.exe" : "java")).getAbsolutePath();
		String cp = absoluteClassPath();
		String main = SearchCli.class.getName();

		File cmd = new File(win, "screept-search.cmd");
		String nl = "\r\n";
		String cmdText = "@echo off" + nl
				+ "setlocal" + nl
				+ "set \"SS_OLDCP=\"" + nl
				+ "for /f \"tokens=2 delims=:.\" %%c in ('chcp') do set \"SS_OLDCP=%%c\"" + nl
				+ "chcp 65001 >nul" + nl
				+ "\"" + java + "\" -Dfile.encoding=UTF-8 -XX:+UseParallelGC -XX:TieredStopAtLevel=1 -cp \"" + cp + "\" " + main + " %*" + nl
				+ "set \"SS_RC=%ERRORLEVEL%\"" + nl
				+ "if defined SS_OLDCP chcp %SS_OLDCP% >nul" + nl
				+ "exit /b %SS_RC%" + nl;
		Files.write(cmd.toPath(), cmdText.getBytes(StandardCharsets.UTF_8));
		cmd.deleteOnExit();

		File script = new File(sh, "screept-search");
		String shText = "#!/bin/sh\n"
				+ "MSYS2_ARG_CONV_EXCL='*' exec '" + java.replace('\\', '/').replace("'", "'\\''") + "' -Dfile.encoding=UTF-8 -XX:+UseParallelGC -XX:TieredStopAtLevel=1 -cp '"
				+ cp.replace("'", "'\\''") + "' " + main + " \"$@\"\n";
		Files.write(script.toPath(), shText.getBytes(StandardCharsets.UTF_8));
		script.setExecutable(true, false);
		script.deleteOnExit();

		sessionDir = dir;
		return dir;
	}

	/** The class path of this JVM with absolute entries: the search runs in its own process, from another folder */
	static String absoluteClassPath() {
		String base = System.getProperty("user.dir");
		StringBuilder sb = new StringBuilder();
		for (String entry : System.getProperty("java.class.path", "").split(File.pathSeparator)) {
			if (entry.trim().isEmpty())
				continue;
			boolean wildcard = entry.endsWith("*");
			String path = wildcard ? entry.substring(0, entry.length() - 1) : entry;
			File f = new File(path.isEmpty() ? "." : path);
			String abs = (f.isAbsolute() ? f : new File(base, f.getPath())).toPath().toAbsolutePath().normalize().toString();
			if (wildcard)
				abs = abs.endsWith(File.separator) ? abs + "*" : abs + File.separator + "*";
			if (sb.length() > 0)
				sb.append(File.pathSeparator);
			sb.append(abs);
		}
		return sb.toString();
	}
}
