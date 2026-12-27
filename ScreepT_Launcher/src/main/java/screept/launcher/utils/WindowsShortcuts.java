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
package screept.launcher.utils;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.apache.log4j.Logger;

import screept.launcher.utils.DesktopIntegration.Item;
import various.common.light.i18n.I18n;

/**
 * The shortcuts of ScreepT on the desktop and in the Start menu of the current user. With more copies of ScreepT on the PC
 * there is at most one for each place: this copy takes the place of the others instead of adding its own.
 */
public final class WindowsShortcuts {

	private static final Logger logger = Logger.getLogger(WindowsShortcuts.class);

	private static final String LINK_NAME = "ScreepT.lnk";
	private static final String STARTERS = "(?:ScreepT(?:_64)?\\.exe|ScreepT\\.bat|ScreepT_Launcher\\.jar)";
	private static final Pattern STARTER_PATH = Pattern.compile("(?i)(?:[a-z]:|\\\\)\\\\(?:[^\"<>|?*:]*\\\\)?" + STARTERS + "(?![^\"\\s])");

	public enum State {
		/** No ScreepT there */
		MISSING,
		/** Only this copy */
		THIS_COPY,
		/** Another copy, alone or together with this one */
		OTHER_COPY
	}

	private final File starter;
	/** PowerShell expressions */
	private final String desktop;
	private final String programs;
	private final String startup;

	WindowsShortcuts(File starter) {
		this(starter, folder("Desktop"), folder("Programs"), folder("Startup"));
	}

	WindowsShortcuts(File starter, String desktop, String programs, String startup) {
		this.starter = starter;
		this.desktop = desktop;
		this.programs = programs;
		this.startup = startup;
	}

	private static String folder(String specialFolder) {
		return "[Environment]::GetFolderPath('" + specialFolder + "')";
	}

	/** A shortcut that starts ScreepT */
	static final class Link {
		final Item place;
		final String path;
		/** Folder of the copy it starts */
		final String copy;

		Link(Item place, String path, String copy) {
			this.place = place;
			this.path = path;
			this.copy = copy;
		}
	}

	/** What is in place now */
	public static final class Found {
		private final List<Link> links;
		private final String thisCopy;

		Found(List<Link> links, String thisCopy) {
			this.links = links;
			this.thisCopy = thisCopy;
		}

		public State state(Item place) {
			if (!others(place).isEmpty()) {
				return State.OTHER_COPY;
			}
			return links.stream().anyMatch(link -> link.place == place) ? State.THIS_COPY : State.MISSING;
		}

		/** Folders of the other copies that have a shortcut there */
		public String others(Item place) {
			return links.stream().filter(link -> link.place == place && !link.copy.equalsIgnoreCase(thisCopy))
					.map(link -> link.copy).distinct().collect(Collectors.joining(", "));
		}

		List<String> paths(Item place) {
			return links.stream().filter(link -> link.place == place).map(link -> link.path).collect(Collectors.toList());
		}
	}

	/** Startup is inside the Start menu folder, but it is the automatic start: left alone */
	Found find() throws IOException {
		String printed = powerShell("$shell=New-Object -ComObject WScript.Shell\r\n"
				+ "$startup=" + startup + "\r\n"
				+ "$lines=@(Get-ChildItem -LiteralPath (" + desktop + ") -Filter *.lnk | ForEach-Object { ,@('DESKTOP_ICON',$_.FullName) })\r\n"
				+ "$lines+=@(Get-ChildItem -LiteralPath (" + programs + ") -Filter *.lnk -Recurse -ErrorAction SilentlyContinue |"
				+ " Where-Object { -not $startup -or $_.DirectoryName -ne $startup } | ForEach-Object { ,@('PANEL',$_.FullName) })\r\n"
				+ "$text=($lines | ForEach-Object { $l=$shell.CreateShortcut($_[1]);"
				+ " ($_[0],$_[1],$l.TargetPath,$l.Arguments,$l.WorkingDirectory) -join \"`t\" }) -join \"`n\"\r\n"
				// base64: the console code page would break the accents
				+ "[Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($text))\r\n");
		if (printed == null) {
			throw new IOException("Cannot read the shortcuts");
		}
		return parse(new String(Base64.getMimeDecoder().decode(printed.trim()), StandardCharsets.UTF_8), starter.getParent());
	}

	static Found parse(String text, String thisCopy) {
		List<Link> links = new ArrayList<Link>();
		for (String line : text.split("\n")) {
			String[] fields = line.split("\t", -1);
			if (fields.length < 5) {
				continue;
			}
			String copy = startedCopy(fields[2], fields[3], fields[4]);
			if (copy == null && new File(fields[1]).getName().equalsIgnoreCase(LINK_NAME)) {
				copy = fields[2]; // our name: it is the one that would be replaced
			}
			if (copy != null) {
				links.add(new Link(Item.valueOf(fields[0]), fields[1], copy));
			}
		}
		return new Found(links, thisCopy);
	}

	/** @return the main folder of the ScreepT started by a shortcut, or null when it starts something else */
	static String startedCopy(String target, String arguments, String workingFolder) {
		Matcher path = STARTER_PATH.matcher(target + " " + arguments);
		String file;
		if (path.find()) {
			file = path.group();
		} else if (arguments.toLowerCase(Locale.ROOT).contains("screept_launcher.jar") && !workingFolder.isEmpty()) {
			file = workingFolder.replaceAll("\\\\+$", "") + "\\ScreepT_Launcher.jar";
		} else {
			return null;
		}
		String folder = file.substring(0, file.lastIndexOf('\\'));
		return file.toLowerCase(Locale.ROOT).endsWith(".jar") ? folder.replaceFirst("(?i)\\\\Application$", "") : folder;
	}

	/** One shortcut for this copy; those of the other copies in the same place go */
	String create(Item place) throws IOException {
		Found before = find();
		String folder = place == Item.DESKTOP_ICON ? desktop : programs;
		File icon = new File("Resources_ScreepT/Icons/ScreepT.ico").getAbsoluteFile();
		boolean bat = starter.getName().toLowerCase(Locale.ROOT).endsWith(".bat");
		StringBuilder script = new StringBuilder("$path=Join-Path (").append(folder).append(") '").append(LINK_NAME).append("'\r\n")
				.append("$link=(New-Object -ComObject WScript.Shell).CreateShortcut($path)\r\n");
		if (bat) {
			// through cmd.exe: ScreepT.exe can be blocked on company PCs
			script.append("$link.TargetPath=$env:ComSpec\r\n")
					.append("$link.Arguments='/c \"\"").append(quote(starter.getPath())).append("\"\"'\r\n");
		} else {
			script.append("$link.TargetPath='").append(quote(starter.getPath())).append("'\r\n")
					.append("$link.Arguments=''\r\n");
		}
		script.append("$link.WorkingDirectory='").append(quote(starter.getParent())).append("'\r\n")
				.append("$link.WindowStyle=7\r\n")
				.append("$link.Description='ScreepT'\r\n");
		if (icon.isFile()) {
			script.append("$link.IconLocation='").append(quote(icon.getPath())).append("'\r\n");
		}
		script.append("$link.Save()\r\n");
		for (String path : before.paths(place)) {
			script.append("if ('").append(quote(path)).append("' -ne $path) { ").append(delete(path)).append(" }\r\n");
		}
		if (powerShell(script.toString()) == null) {
			throw new IOException(I18n.t("launcher.cannot_create_shortcut"));
		}
		String others = before.others(place);
		logger.info("Shortcut of this copy in " + place + (others.isEmpty() ? "" : ", before: " + others));
		return (others.isEmpty() ? "" : I18n.fmt("launcher.shortcut_taken", others) + "\n\n")
				+ I18n.t(place == Item.DESKTOP_ICON ? "launcher.desktop_icon_created" : "launcher.added_to_start_menu");
	}

	/** Only the shortcuts of this copy */
	String remove(Item place) throws IOException {
		String thisCopy = starter.getParent();
		StringBuilder script = new StringBuilder();
		for (Link link : find().links) {
			if (link.place == place && link.copy.equalsIgnoreCase(thisCopy)) {
				script.append(delete(link.path)).append("\r\n");
			}
		}
		if (script.length() > 0 && powerShell(script.toString()) == null) {
			throw new IOException(I18n.t("launcher.cannot_remove_shortcut"));
		}
		return I18n.t(place == Item.DESKTOP_ICON ? "launcher.desktop_icon_removed" : "launcher.removed_from_start_menu");
	}

	private static String delete(String path) {
		return "Remove-Item -LiteralPath '" + quote(path) + "'";
	}

	private static String powerShell(String script) {
		// no progress bar: with the output redirected it is printed as text
		String whole = "$ErrorActionPreference='Stop'\r\n$ProgressPreference='SilentlyContinue'\r\n" + script;
		return DesktopIntegration.run("powershell.exe", "-NoProfile", "-NonInteractive", "-EncodedCommand",
				Base64.getEncoder().encodeToString(whole.getBytes(Charset.forName("UTF-16LE"))));
	}

	/** Inside a PowerShell single quoted string a quote is doubled, and so are the curly ones, which close it too */
	private static String quote(String text) {
		return text.replaceAll("(['\u2018\u2019\u201A\u201B])", "$1$1");
	}
}
