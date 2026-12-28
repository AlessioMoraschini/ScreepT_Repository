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
package screept.gui.chat;

import java.io.File;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * The firewall of this PC and the port of the chat: Windows Defender Firewall, ufw or firewalld. Nothing is changed unless
 * the user asks for it, and the system asks for the administrator password every time. Never on the EDT: it runs programs.
 */
final class ChatFirewall {

	static final String RULE = "ScreepT chat";

	enum Kind {
		WINDOWS, UFW, FIREWALLD,
		/** Linux without a known firewall turned on */
		NONE,
		/** Another system: nothing is offered */
		UNSUPPORTED
	}

	enum Answer {
		OPEN, CLOSED,
		/** A rule of the system blocks this Java: it wins over any rule that allows */
		BLOCKED, UNKNOWN
	}

	enum Outcome {
		DONE, CANCELLED, FAILED
	}

	final Kind kind;
	/** The running Java, the only program the Windows rules are about */
	private final String program;
	/** Ports of our rule, and whether the system already lets this Java in on every port (the "Allow" of its first question) */
	private final List<String> openPorts = new ArrayList<String>();
	private boolean programAllowed;
	private final List<String> blocking = new ArrayList<String>();

	private ChatFirewall(Kind kind, String program) {
		this.kind = kind;
		this.program = program;
	}

	// ------------------------------------------------------------------ how it is now (no administrator rights needed)

	static ChatFirewall read() throws IOException {
		String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
		if (os.contains("win")) {
			return parseWindows(run(20, powershell(windowsQuery(pid()))).text);
		}
		if (!os.contains("linux")) {
			return new ChatFirewall(Kind.UNSUPPORTED, null);
		}
		if (find("firewall-cmd") != null && run(10, "firewall-cmd", "--state").exit == 0) {
			return new ChatFirewall(Kind.FIREWALLD, null);
		}
		File ufw = new File("/etc/ufw/ufw.conf");
		boolean on = find("ufw") != null && ufw.canRead() && isUfwOn(new String(Files.readAllBytes(ufw.toPath()), StandardCharsets.UTF_8));
		return new ChatFirewall(on ? Kind.UFW : Kind.NONE, null);
	}

	/** The rules of ufw can only be read by the administrator */
	Answer answer(int port) throws IOException {
		switch (kind) {
		case WINDOWS:
			return !blocking.isEmpty() ? Answer.BLOCKED : programAllowed || openPorts.contains(String.valueOf(port)) ? Answer.OPEN : Answer.CLOSED;
		case FIREWALLD:
			return run(10, "firewall-cmd", "--query-port=" + port + "/tcp").exit == 0 ? Answer.OPEN : Answer.CLOSED;
		default:
			return Answer.UNKNOWN;
		}
	}

	/** There is something of ours to take away, as far as it can be known */
	boolean hasOwnRules() {
		return kind != Kind.WINDOWS || !openPorts.isEmpty();
	}

	static boolean isUfwOn(String conf) {
		return conf.matches("(?is)(.*\\n)?\\s*ENABLED\\s*=\\s*\"?yes\\b.*");
	}

	private static String pid() {
		return ManagementFactory.getRuntimeMXBean().getName().split("@")[0];
	}

	/** The path of this Java, the types of the networks in use, then "id TAB rule" for each rule about it. From the registry: any user can read it, in any language */
	static String windowsQuery(String pid) {
		return "$ErrorActionPreference='Stop'\n$ProgressPreference='SilentlyContinue'\n[Console]::OutputEncoding=New-Object Text.UTF8Encoding $false\n"
				+ "$exe=(Get-Process -Id " + Long.parseLong(pid) + ").Path\n$exe\n"
				+ "'networks='+((Get-NetConnectionProfile -ErrorAction SilentlyContinue | ForEach-Object {[string]$_.NetworkCategory}) -join ',')\n"
				+ "$key=Get-Item 'HKLM:\\SYSTEM\\CurrentControlSet\\Services\\SharedAccess\\Parameters\\FirewallPolicy\\FirewallRules'\n"
				+ "foreach($id in $key.GetValueNames()){$rule=[string]$key.GetValue($id)\n"
				+ "if($rule.IndexOf('|App='+$exe+'|',[StringComparison]::OrdinalIgnoreCase) -ge 0){\"$id`t$rule\"}}\n";
	}

	static ChatFirewall parseWindows(String text) throws IOException {
		String[] lines = text.trim().split("\\r?\\n");
		if (!lines[0].toLowerCase(Locale.ROOT).endsWith(".exe")) {
			throw new IOException("Firewall not readable: " + lines[0]);
		}
		ChatFirewall out = new ChatFirewall(Kind.WINDOWS, lines[0]);
		String[] networks = lines.length > 1 && lines[1].startsWith("networks=") ? lines[1].substring("networks=".length()).split(",") : new String[0];
		for (int i = 1; i < lines.length; i++) {
			int tab = lines[i].indexOf('\t');
			String rule = lines[i].substring(tab + 1);
			boolean tcp = !rule.contains("|Protocol=") || rule.contains("|Protocol=6|");
			if (tab < 0 || !tcp || !rule.contains("|Active=TRUE|") || !rule.contains("|Dir=In|") || !isAbout(rule, networks)) {
				continue;
			}
			if (rule.contains("|Action=Block|")) {
				out.blocking.add(lines[i].substring(0, tab));
			} else if (!rule.contains("|LPort") && !rule.contains("|RA")) {
				out.programAllowed = true;
			} else if (rule.contains("|Name=" + RULE + "|")) {
				for (String part : rule.split("\\|")) {
					if (part.startsWith("LPort=")) {
						out.openPorts.add(part.substring("LPort=".length()));
					}
				}
			}
		}
		return out;
	}

	/** A rule without profiles is about every network; "DomainAuthenticated" is the profile Domain */
	private static boolean isAbout(String rule, String[] networks) {
		boolean known = false;
		for (String network : networks) {
			known |= !network.isEmpty();
			if (rule.contains("|Profile=" + network.replace("Authenticated", "") + "|")) {
				return true;
			}
		}
		return !known || !rule.contains("|Profile=");
	}

	// ------------------------------------------------------------------ changes, with administrator rights

	/** Opens the port (closing the one opened before) or takes the rules away. It waits for the answer of the user to the system */
	Outcome change(boolean open, int port) throws IOException {
		if (kind == Kind.WINDOWS) {
			return outcome(run(0, powershell(elevated(windowsChange(open, port)))).exit);
		}
		return find("pkexec") == null ? Outcome.FAILED : outcome(run(0, "pkexec", "sh", "-c", linuxChange(open, port)).exit);
	}

	/** 1223: "No" to Windows; 126 and 127: the same for pkexec */
	static Outcome outcome(int exit) {
		return exit == 0 ? Outcome.DONE : exit == 1223 || exit == 126 || exit == 127 ? Outcome.CANCELLED : Outcome.FAILED;
	}

	String windowsChange(boolean open, int port) {
		StringBuilder s = new StringBuilder("$ErrorActionPreference='Stop'\ntry{\n");
		s.append("Get-NetFirewallRule -DisplayName '" + RULE + "' -ErrorAction SilentlyContinue | Remove-NetFirewallRule\n");
		if (open) {
			for (String id : blocking) {
				s.append("Disable-NetFirewallRule -Name '" + quote(id) + "'\n");
			}
			String rule = "New-NetFirewallRule -DisplayName '" + RULE + "' -Action Allow -Profile Any -Protocol TCP -Program '" + quote(program) + "'";
			s.append(rule + " -Direction Inbound -LocalPort " + port + " | Out-Null\n");
			s.append(rule + " -Direction Outbound | Out-Null\n");
		}
		return s.append("exit 0}catch{exit 1}\n").toString();
	}

	/** Friends listen on the same port unless they changed it. firewalld does not filter what goes out */
	String linuxChange(boolean open, int port) {
		String target = port + "/tcp";
		if (kind == Kind.FIREWALLD) {
			String action = (open ? "--add-port=" : "--remove-port=") + target;
			return "firewall-cmd " + action + " && firewall-cmd --permanent " + action;
		}
		String comment = open ? " comment '" + RULE + "'" : "";
		String ufw = "ufw " + (open ? "allow " : "delete allow ");
		return ufw + "in " + target + comment + " && " + ufw + "out " + target + comment;
	}

	/** What to type when the system has no window to ask for the password */
	String command(boolean open, int port) {
		return linuxChange(open, port).replaceAll("(^|&& )", "$1sudo ");
	}

	static boolean canAsk() {
		return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win") || find("pkexec") != null;
	}

	/** Starts the script as administrator (UAC prompt), waits for it and ends with its exit code */
	static String elevated(String script) {
		return "$ErrorActionPreference='Stop'\ntry{$p=Start-Process -FilePath 'powershell.exe' -ArgumentList '-NoProfile -NonInteractive -EncodedCommand " + encode(script)
				+ "' -Verb RunAs -WindowStyle Hidden -Wait -PassThru}catch{exit 1223}\nexit $p.ExitCode\n";
	}

	/** Encoded, so quotes and spaces in paths cannot be mangled by the command line */
	private static String[] powershell(String script) {
		return new String[] { "powershell.exe", "-NoProfile", "-NonInteractive", "-EncodedCommand", encode(script) };
	}

	private static String encode(String script) {
		return Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
	}

	private static String quote(String value) {
		return value.replace("'", "''");
	}

	private static File find(String program) {
		for (String dir : ("/usr/sbin:/usr/bin:/sbin:/bin:" + System.getenv("PATH")).split(File.pathSeparator)) {
			File file = new File(dir, program);
			if (file.canExecute()) {
				return file;
			}
		}
		return null;
	}

	private static final class Result {
		int exit;
		String text;
	}

	/** @param seconds after which it is stopped, 0 to wait for the user */
	private static Result run(int seconds, String... command) throws IOException {
		File out = File.createTempFile("screept_fw", ".txt");
		try {
			Process process = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(out).start();
			process.getOutputStream().close();
			if (seconds == 0) {
				process.waitFor();
			} else if (!process.waitFor(seconds, TimeUnit.SECONDS)) {
				process.destroyForcibly();
				throw new IOException(command[0] + " does not answer");
			}
			Result result = new Result();
			result.exit = process.exitValue();
			result.text = new String(Files.readAllBytes(out.toPath()), StandardCharsets.UTF_8);
			return result;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException(e);
		} finally {
			out.delete();
		}
	}
}
