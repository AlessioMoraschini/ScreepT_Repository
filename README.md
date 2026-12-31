<div align="center">

# ScreepT

**A smart crypter... and much more.** A free, portable desktop toolbox for people who live in text files: editor, crypter, huge-log viewer, quick notes, calculator, plugins, and an offline assistant that knows its own manual.

[![Download](https://img.shields.io/badge/Download-ScreepT-ff7a1a?style=for-the-badge)](https://www.am-design-development.com/ScreepT/Release/ScreepT_Download.html)

![Version](https://img.shields.io/github/v/tag/AlessioMoraschini/ScreepT_Repository?label=version&sort=semver) ![Java](https://img.shields.io/badge/Java-8%20to%2021-orange) ![Platform](https://img.shields.io/badge/platform-Windows%20%7C%20Linux%20%7C%20macOS-lightgrey) ![Offline](https://img.shields.io/badge/works-100%25%20offline-brightgreen)

<img src="https://www.am-design-development.com/Static/IMAGES/articoli/0.9.67/screept-home-assistant.gif" alt="ScreepT home assistant answering questions about the application" width="760">

*Ask the home terminal how to do something: it answers from the real guide, offline, in English or Italian.*

</div>

## Why ScreepT

ScreepT started as a crypter and grew into the small toolbox I wanted open all day: one portable app, no installer, no admin rights, no cloud, no telemetry. It is not trying to replace your IDE or Notepad++; it is the tool you reach for when you need to **edit, hide, search, calculate or jot down something right now**.

- **Portable and private**: unzip and run. Nothing is installed system-wide, nothing leaves your PC, no account, no keys.
- **Actually useful for technical work**: encrypt text and files, open a 3 GB log without freezing, compare code, hash files, pick colors, take quick notes.
- **Runs on Java 8 to 21**. If no Java is found, the starters offer to download Eclipse Temurin 21 (checksum verified) next to the app.
- **Self-updating**: *Help > Check for software updates* installs new versions (and can reinstall a clean copy if something breaks).
- **Has a personality**: a dark theme made with care, a talking About window and ten hidden easter eggs.

## See it in action

### LogSearch: huge files, small memory

Opens multi-gigabyte logs read-only, a portion at a time (`Ctrl+Alt+L`). Text or regex search, matching lines tinted, listed and drawn on a map beside the scrollbar, `F3` to jump between matches. The editor offers it by itself when you open a file over the size limit.

<img src="https://www.am-design-development.com/Static/IMAGES/articoli/0.9.67/screept-logsearch.gif" alt="LogSearch running a regex search on a 400,000-line log" width="760">

### ScreepT Dark: app and editor

A dark look and feel with a dark title bar, interface size presets (Mini to XXL), and a matching editor theme for every supported language.

<img src="https://www.am-design-development.com/Static/IMAGES/articoli/0.9.67/screept-editor-theme-java.png" alt="ScreepT Dark editor theme with Java code" width="760">

### More

| Quick notes (`Ctrl+Alt+N`) | Built-in guide viewer |
|---|---|
| <img src="https://www.am-design-development.com/Static/IMAGES/articoli/0.9.67/screept-quick-notes-dark.png" alt="Quick notes drawer" width="380"> | <img src="https://www.am-design-development.com/Static/IMAGES/articoli/0.9.67/screept-guide-viewer.png" alt="Guide viewer with index and search" width="380"> |
| An auto-saving to-do drawer, stored as plain Markdown. | Searchable guide, themed like the app. |

## What's inside

- **File editor**: slim tabs you can pin (Ctrl+click) and drag, a file tree with a live name filter, syntax highlighting for many languages, rectangular selection (Alt+drag), search/replace, text transformations, spell checker, auto-completion, minimap, tail -f mode and automatic temp saves.
- **Changes at a glance**: marks next to the line numbers show what changed since the last save (modified, new, removed lines); *Compare with saved file* opens the two versions side by side; `Ctrl+Shift+F` formats JSON, XML, HTML, SQL, Java, JavaScript, C-like languages and more.
- **Search in files**: fast content search with filters, also from the command line with `scpt search` (see below).
- **Crypter (beta)**: files, folders and text with AES-256-GCM and ChaCha20-Poly1305, keys derived with Argon2id, an optional *key image* as second factor, public keys (X25519 + the post-quantum ML-KEM-768) to send files without sharing a password, and data hidden inside a picture. **Its cryptography has not been verified by independent third parties**: do not use it as the only protection of important data, and keep a copy of your files and keys. The [research paper in the guide](ScreepT/ROOT_DIR_APP_FILES/Readme/ReadMe.html) lists what was measured and the known limits. Key properties of the file format have a [machine-checked proof in Lean 4](ScreepT_Crypter/formal/README.md) (the design, not the code).
- **Secure chat (beta)**: talk PC to PC with no account, one to one or in groups of up to 8. When the direct way fails, new chats go through the SCPT Link Server, which carries only encrypted data (one switch turns it off). The link mixes X25519 and ML-KEM-768 (post-quantum), messages use ChaCha20-Poly1305, and group events are signed with ECDSA and ML-DSA-65 together. Files and pictures, conversations kept encrypted on your PC, a safety number to check who you talk to, and an optional relay (a separate background process that only stores data it cannot read) so group members who are never online together still receive everything. The **?** button of the chat window explains how it works and how to use it. **Its cryptography has not been verified by independent third parties**: do not rely on it for anything critical.
- **LogSearch**: read-only viewer and searcher for huge files.
- **Password vault**: logins, notes and key images in an encrypted file, one click away from every password field.
- **Disk usage**: the heaviest files and folders while the scan runs; whole NTFS drives read from the Master File Table when run as administrator.
- **Office viewer** (docx, odt, xlsx, ods, csv) and **PDF viewer** with editing, merge and extract.
- **Media player and converter**: common audio and pictures out of the box, video and more formats with the FFmpeg plugin.
- **Quick notes**: auto-saving to-do drawer in Markdown.
- **Image Studio**: viewer and editor with 54 filters, batch conversion, Photoshop/Lightroom presets, PSD reading and a metadata cleaner that does not re-encode the image.
- **Terminal** (Windows): an interactive terminal inside the app, with search.
- **Utilities**: file hasher, password generator, color picker, calculator (keyboard friendly), clipboard history, code comparator, Markdown viewer, media converters, network info.
- **Home assistant**: offline terminal that answers questions about ScreepT from its own guide and changelog.
- **Seven languages**: English, Italian, German, Spanish, French, Portuguese and Chinese (the full guide is in English and Italian).
- **Plugins** and an **in-app updater** that installs only what the author signed.
- **Safety net**: `Alt+F4` three times closes ScreepT even when it hangs, after deleting the decrypted temporary files.
- Easter eggs, because why not.

## Get it

1. **[Download ScreepT](https://www.am-design-development.com/ScreepT/Release/ScreepT_Download.html)** and unzip it anywhere.
2. Run `ScreepT.exe` (or `ScreepT_64.exe`) on Windows, `ScreepT.sh` on Linux and macOS. Accept the terms of use on first start.
3. Not sure where to start? Type a question on the home page, or open *Help > Tutorial*.

**If `ScreepT.exe` is blocked** (company PCs, antivirus false positives), you don't need it: run `ScreepT.bat` on Windows or `ScreepT.sh` on Linux and macOS (`chmod +x ScreepT.sh` first), or from the `Application` folder `java -jar ScreepT_Launcher.jar`. To get a desktop shortcut with the ScreepT icon (`Readme/Images/ScreepT.ico`) that you can pin to the taskbar, paste this in PowerShell, setting `$app` to your ScreepT folder:

```powershell
$app = "C:\ScreepT"
$shell = New-Object -ComObject WScript.Shell
$link = $shell.CreateShortcut("$([Environment]::GetFolderPath('Desktop'))\ScreepT.lnk")
$link.TargetPath = "$env:WINDIR\System32\cmd.exe"
$link.Arguments = "/c `"`"$app\ScreepT.bat`"`""
$link.WorkingDirectory = $app
$link.IconLocation = "$app\Readme\Images\ScreepT.ico"
$link.WindowStyle = 7
$link.Save()
```

The full guide (section 1.4, also in *Help > Tutorial*) explains how to pin it to the taskbar.

### Is my copy authentic?

**Help > Verify this copy is authentic.** ScreepT hashes its program files and checks them against the list signed by the author, whose public keys are built into the app:

- **Green**: every program file is exactly the one the author signed.
- **Grey**: the copy is not signed (your own build, or a version older than this check).
- **Red**: the signature is not the author's, or some program files were modified, removed or added. They are listed.

Settings, your data and plugins are not part of the check. A heavily tampered program could also lie about itself: if in doubt, download it again from the official site.

### Command line: `scpt`

ScreepT runs its main tools from any terminal, without opening the window: `scpt <tool> [options]` (`scpt --help` lists the tools, `scpt <tool> --help` explains one).

```
scpt search -i -g "*.java" TODO repository C:\projects     search in files at full speed (the engine of Search in files)
scpt log -l error --from 2026-11-20 app.log                errors of a huge log (and their stack traces), by words, level, days
scpt crypt encrypt -p ultra photos                         encrypt with the engine of the Crypter (the password is typed at a hidden prompt, never in the command)
scpt image edit --resize 1920x --format jpg photo.png      the engine of Image Studio; scpt image strip removes EXIF/GPS without quality loss
scpt pass --copy -l 24                                     a random password in the clipboard; scpt pass --check judges one
scpt hash -a sha512 setup.zip                              checksums in the format of sha256sum; scpt hash -c sums.txt checks them
scpt text snake "Payment Gateway Timeout"                  case conversions and base64
scpt path add                                              put scpt in the PATH of your user (also: the console button of the Shell window)
```

Output goes to stdout and messages to stderr; exit code 0 done, 1 nothing found, 2 error. `scpt search` prints `path:line:column:text`, like ripgrep (`-i`, `-w`, `-e`, `-g`, `-c`, `-l`, `--sort`, `--stats`). The launchers are `bin/scpt.bat` and `bin/scpt` in the ScreepT folder. In the *Search in files* window, **Results in: Terminal** runs the same search in a terminal of ScreepT.

Release notes: [`ScreepT/CHANGELOG.md`](ScreepT/CHANGELOG.md), also shown in the app under *Help > What's new*. News and articles: [am-design-development.com](https://www.am-design-development.com).

## Project status

This is a **personal side project**, built purely out of love for software made for technical people. It has no commercial goal and no roadmap promised to anyone: things get done when I have time and desire. It runs on Windows, Linux and macOS (anywhere Java does); a few features are Windows-only, such as native file dialogs and the interactive terminal. Bug reports and ideas are welcome (see [Contributing](#contributing-and-pull-requests)).

---

# For developers

## Requirements

| Tool | Version | Notes |
|------|---------|-------|
| JDK | **8** (e.g. Oracle 8u162) | Always Java 8 to build. To run, ScreepT supports Java 8 up to 21 (LTS); the starters download Temurin 21 when no Java is found. |
| Maven | **3.8.x** | Maven 3.9 fails: the unversioned antrun plugin resolves to a release that rejects `<tasks>`. |
| Git | any | |
| OS | Windows, Linux, macOS | Windows gets native file dialogs (JNA/IFileDialog) and the interactive terminal; other systems use the Java ones. |

## Workspace layout

The two repositories must sit **side by side** in the same root folder (no spaces in folder names):

```
Root_DIR
├── ScreepT_Repository   <- this repo: ScreepT (main app), GuiTextEditorCommons, NetworkCommons, ScreepT_Crypter, ScreepT_Launcher
├── ScreepT-public       <- common libraries and plugins (CommonParentGlobal, ScreepT_Parent, GuiCommons, ...)
└── ScreepT_Build        <- created by the builds (application, update data). Not a git repo.
```

```
git clone https://github.com/AlessioMoraschini/ScreepT_Repository.git
git clone https://github.com/AlessioMoraschini/ScreepT-public.git
```

Both repositories use the `master` branch. The application version is defined in one place: `screept.version` in `ScreepT-public/CommonParentGlobal/pom.xml`.

## Build

Put the JDK 8 first in `PATH` (the launcher starts the app with the `java` found in `PATH`), then, from `ScreepT-public/ScreepT_Parent`:

```bat
set JAVA_HOME=C:\Program Files\Java\jdk1.8.0_162
set PATH=%JAVA_HOME%\bin;<maven-3.8.x>\bin;%PATH%
set MAVEN_OPTS=-Dfile.encoding=UTF-8

mvn clean install -Dskip=true -Dproject.build.sourceEncoding=UTF-8
```

- This also runs the whole test suite (about 8 minutes, see [Testing a change](#testing-a-change)); add `-DskipTests` for a quick build.
- Add `-o` to work offline when dependencies are already in `~/.m2`.
- Add `-P defaultAndEmbeddedPlugins` to also build the embedded plugins.
- Outside Eclipse the two encoding flags are needed, because the poms use a custom `sourceEncoding` property.
- `-Dskip=true` skips the changelog generation step (`generate_ChangeLogLauncher.bat`), which only works in the maintainer's environment.
- Some plugins are not version-pinned (antrun, the license plugin): avoid building online unless needed.

Output goes to `ScreepT_Build`:

- `ScreepT_V<version>/Application`: the runnable application
- `LATEST_UPDATES_DATA`: files for the in-app updater
- `LATEST_PLUGINS_DATA`: plugins, when built with plugins enabled

## Run

```bat
cd ScreepT_Build\ScreepT_V<version>\Application
javaw -jar ScreepT_Launcher.jar
```

`<version>` is the current `screept.version`. Check the folder and the jar date: older version folders may still be around. See also `ScreepT.bat`.

Your own builds are not signed, and a copy without a valid signature refuses to start ("not signed"). Start it, and every test instance of it, with the environment variable `SCREEPT_DEV` set (any value, e.g. `SET SCREEPT_DEV=1` in cmd or `$env:SCREEPT_DEV='1'` in PowerShell). Released copies never need it.

The starters in `ScreepT/ROOT_DIR_APP_FILES` (`ScreepT.exe`, `ScreepT_64.exe`, `ScreepT.bat`, `ScreepT.sh`) offer to download Eclipse Temurin 21 JRE into `jre/` when no Java 8+ is found. The two exe are built from `ScreepT_Launcher/native/ScreepT.cs` with `build_exe.bat` (C# compiler included in Windows): this is NOT part of the Maven build, rebuild and commit them only when the source changes. To test the download without removing Java: set `SCREEPT_FORCE_NO_JAVA=1` and delete `jre/`.

## Working on the code

### Modules

| Where | Module | Purpose |
|-------|--------|---------|
| `ScreepT_Repository` | `ScreepT` | Main application (`maingUI.MainGuiGeneralAppStarter`) and its resources |
| | `GuiTextEditorCommons` | Editor components (RSyntaxTextArea, themes, rectangular selection) |
| | `ScreepT_Crypter` | Crypter |
| | `ScreepT_Launcher` | Launcher that picks up updates and starts the app |
| | `NetworkCommons` | Network helpers |
| `ScreepT-public` | `CommonParentGlobal`, `ScreepT_Parent` | Versions and build reactor |
| | `GuiCommons`, `VariousCommonsLight`, `Initializer_Configs`, `OsCommons`, `GeneralResources`, `HardwareCommons` | Shared libraries (GUI, config `.ini`, OS, resources) |
| | `UpdaterModule`, `PluginsParent` + plugins | Updater and plugin system |

### Where things are

- **Configuration**: `INItializer` reads the `.ini` (`getGuiOpt()`, `getFileOpt()`, `getTextEditorOpt()`). Personal settings are in `ScreepT/Resources_ScreepT/CONFIG.ini` and are not committed; defaults for new installs are in `ScreepT/ROOT_VANILLA_FILES_EXPORT`.
- **Editor themes**: XML files in `ScreepT/Resources_ScreepT/themes/default` are shipped with every build and update; users' own go in `themes/custom`.
- **Main window**: `maingUI.MainGUI` builds the window, `MainMenuBar` the menu, `MenuActions` what the entries do; the shared state (frame, configuration, editor, dialogs) is reached through `maingUI.AppContext`, so a class can be tested with a fake context. Start-up helpers have their own classes (`UpdateChecker`, `StartupDialogs`, `SignalFileListener`, `TempFilesCleanup`, `UnsavedWorkGuard`).
- **Texts**: every text shown to the user is an id in the language packs (`VariousCommonsLight/src/main/java/i18n/<lang>.properties`, English is the master), read with `I18n.t(id)`: a new text needs its id in all the packs (a test checks that every id used exists).
- **Look and feel**: LAF list in `GUIStyleSettingsExtended`; the dark theme is `gui.commons.guistyle.laf.ScreepTDarkLaf` (FlatLaf, palette in `ScreepTDarkLaf.properties`).
- **File dialogs**: always `NativeFileChooser` (via `GenericFileChooserDialog`), never `JFileChooser`.
- **Release notes**: write `ScreepT/CHANGELOG.md` by hand for every version (`## <ver> - <date>`, `> highlight`, `### New|Improved|Fixed`, `- item`).
- **Documentation is data**: the home assistant (`screept.gui.panels.home`) indexes `ScreepT/ROOT_DIR_APP_FILES/Readme/ReadMe.html` (one section per heading, one line per list item) and `CHANGELOG.md`. Every user-facing change must update both, with a short "how to use it" line in the guide: that is all the assistant knows.

### Conventions

- **Java 8** source level; no APIs above Java 8.
- Files use **CRLF** line endings and **tabs**; keep the copyright header; logging is **log4j 1.2**. Beware that `sed -i` converts to LF (use `perl` or `unix2dos`).
- Clean, tidy code with descriptive names. Match the style of the surrounding code, including comment density.
- Don't commit generated or personal files: `buildNumber.properties`, `changelog.log`, `manifest.properties`, `test.ini`, license lists, `.classpath`, `CONFIG.ini` with your personal settings.
- Never commit credentials. Release/upload tooling (`FTP.properties`) is maintainer-only.

### Testing a change

About 2,900 JUnit 4 tests run with the normal build (`mvn clean install` without `-DskipTests`, about 8 minutes). Some open real windows, so they need a desktop session: don't use the PC while they run. The tiers for quick and scheduled runs (`run_tests.cmd quick | medium | full`) are described in [ScreepT-public/TESTING.md](https://github.com/AlessioMoraschini/ScreepT-public/blob/master/TESTING.md). A release is made only when the whole suite is green.

Then start the app from `ScreepT_Build` and try the feature by hand, with the Dark theme and a light LAF. New logic should come with a test; for classes that use the main window, pass a fake `AppContext`.

## Signing a release

Updates are accepted by ScreepT only if their manifest is signed with one of the two keys whose public halves are in `UpdateTrust.java` (ECDSA P-256). Building and testing never need a key. A fork that publishes its own updates generates its own keys and puts its own public keys there.

Private keys are `*.screept-key` files in `~/.screept-signing` (override: `-Dscreept.signing.dir=<folder>`). They never belong in the repository. All commands run with `java -cp updater.jar` and ask for the passphrase in a dialog.

| What | Command |
|---|---|
| Create work + reserve key, once | `updater.signing.SigningKeyTool` |
| Set or change their passphrases | `updater.signing.SigningKeyTool passphrase` |
| Sign the program files of a build (before zipping the release) | `updater.signing.SigningKeyTool app <Application folder> <version>` |
| Sign a manifest published by hand (e.g. the plugin list), then upload the `.sig` next to it | `updater.signing.SigningKeyTool sign <manifest.properties>` |

Deploy, in order:

1. Full build with tests. It also refreshes the `updater.jar` used to publish.
2. Publish the release with `updater.jar` as usual. Before zipping anything it asks for the passphrase, signs the program files (`ScreepT_authenticity.txt` + `.sig`), puts the same files and signature into the updates folder and signs the manifest. Without a key matching the last published release it stops and nothing is sent.
3. Publish the updates. They are sent only if their program files still match that signature (rebuilt after signing: publish the release step again). The manifest is signed here too.
4. Plugin list changed: `SigningKeyTool sign` on its manifest and upload the `.sig` beside it. Clients refuse an unsigned plugin list.

The `app` command above is only needed to sign a build by hand, outside a release.

To check a key and its passphrase without publishing anything, run `sign` on any throwaway file. To rotate keys, first ship a release that trusts the new public keys, still signed with an old one.

## Contributing and pull requests

> **Pull requests are treated as suggestions.**

ScreepT is a hobby: no deadlines, no commercial purpose, no support obligations. In practice:

- Feel free to open an issue or a pull request with an idea, a fix or a different approach. I read them with interest.
- **There is no guarantee that a PR will be merged, reviewed within a given time, or merged as it is.** I may take the idea and reimplement it my own way, adapt it, or simply leave it open. Please don't take it personally.
- Please don't invest a lot of work before talking to me: open an issue first for anything big.
- Keep PRs small and focused (one topic each), against `master`, and follow the conventions above. Describe *what* changes and *why*, and how you tried it.
- Don't mix in unrelated reformatting or generated files.
- By submitting a PR you agree that your contribution may be used, modified or rewritten within the project, under the project license.

Bug reports are welcome too: please include the ScreepT version (*Help > About*), OS and Java versions, steps to reproduce and the relevant part of the log (`LOG` folder).

## License

ScreepT is open source under the [Apache License 2.0](LICENSE) (attributions in [`NOTICE`](NOTICE)); the common modules in [ScreepT-public](https://github.com/AlessioMoraschini/ScreepT-public) use the same license. The name "ScreepT" and its logo are not covered by the license: a modified version must use a different name.

The software is provided "as is", without warranty, and you use it at your own risk: see the terms of use shown at the first start ([`ScreepT/ROOT_DIR_APP_FILES/License_ScreepT.html`](ScreepT/ROOT_DIR_APP_FILES/License_ScreepT.html)). Third-party libraries keep their own licenses (see `ScreepT/ROOT_DIR_APP_FILES/Libraries_licenses` in the application).

## Thanks

To [Agostino Buttarelli](https://github.com/Agobut), friend and first real tester of ScreepT, for the great help since the very first versions.

## Author

Alessio Moraschini, AM-Design-Development: [am-design-development.com](https://www.am-design-development.com)
