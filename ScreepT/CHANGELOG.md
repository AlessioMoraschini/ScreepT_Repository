# ScreepT - What's new

<!--
  Release notes shown in the app (Help > What's new) and once after every update.
  Format: "## <version> - <date>", "> highlight", "### New | Improved | Fixed", "- item".
  Newest version first. The raw git history stays in changelog.log.
-->

## 0.9.137 - 2027-01-02

> Nothing gets lost, second part: unsaved texts, chats, notes and updates

### Improved
- **After a crash or a forced close, the tabs come back**: also the ones of saved files, with the same one in front.
- **Update:** if it is interrupted (power cut, PC switched off) ScreepT goes back to the old version or completes the new one. In the last instant of the change it can still stop with the link to download it again: your data stay.
- Saving over an existing file now asks first also for PDF, logs, notes and recordings, and ScreepT tells you when a file was changed by another program.
- Quicker opening, saving, formatting and replacing on big files; less memory kept by closed tabs, logs and windows.

### Fixed
- **Texts never saved** in a new tab could be deleted at the next start, without a question, if another copy of ScreepT was opened in between, if another settings file was in use, or if the settings could not be written.
- **Secure chat:** messages that arrived while you closed the chat could be lost although the other person saw them as delivered; more than 200 waiting messages were not all kept; messages could be out of order when the chat was opened again.
- **Secure chat, privacy:** the profile picture could carry the place where it was taken. The one you already chose is cleaned too.
- **Shell panel:** pressing Run again without clicking in the text could launch the command without its last letter. The answers to a program that asks something now reach it, once.
- **Key images:** making one again with "overwrite" deleted the old one before the new one was ready.
- **Safety of the updates:** a file that could not be read passed the check of its fingerprint, and the start could load other program files left in the folder. Now only the verified ones are used.
- **Settings:** ScreepT did not start with a missing or damaged settings file, or after importing the settings of another version. Two open copies no longer delete each other's vault entries and notes.
- **Format** could change the text in some languages (strings on more lines, yml, SQL, JSP...). When in doubt it now leaves the text as it is.
- **Base64** lost emoji and accents; encrypting or decoding a text took away blanks at its beginning and end.
- **LogSearch:** `"-Xmx"` in quotes hid the lines instead of finding them; some expressions with square brackets missed lines.
- **File tree:** Delete in the right-click menu could act on the file selected before.
- **Quick notes, Markdown, macros, calculator:** several cases in which a text was lost or a result was wrong.
- **Images:** batch conversion and metadata cleaning could replace other originals; TIFF with more pages and transparent PSD files.
- "Generate random" from a word often did nothing. With foreign keyboards AltGr and a letter could open a tool while you were writing.
- The end of a file written on a single very long line no longer stops the editor. Opening one of 1 MB is still slow.

## 0.9.136 - 2027-01-01

> Secure chat: replies, reactions, photos made ready, and nobody has to be online together

### New
- **Secure chat: reply to a message and react with an emoji.** Right-click a message. They work with the Android app too; older versions see them as plain text.
- **Secure chat: photos and videos are made ready before they leave**: smaller if you want, and without the place, the date and the camera written in them.
- **Secure chat: files and invites wait for who is not online** and leave by themselves, also after ScreepT was closed. You can stop a file or a message that waits.
- **As administrator (Windows), files dropped from Explorer are accepted**, and the searches by name and by content and the filter of the tree are quicker on big NTFS disks.
- The title and a shield at the top right show the rights ScreepT runs with.

### Improved
- Code Comparator works on Java 17 and later.
- Secure chat: many messages together no longer stop the window, and the files of a saved chat are read only when they are needed: less memory.
- Secure chat: the old addresses of a contact that changes network often no longer pile up, so connecting is quicker.

### Fixed
- **Secure chat, privacy:** HEIC, WebP, AVIF, TIFF and RAW photos could leave with the place where they were taken. Now they are cleaned, or ScreepT says that it cannot. Cleaning is always on again for the next files.
- **Secure chat:** a file was lost if you closed the chat while it was leaving; files arrived in another order; a long link made the whole message unreadable; a waiting message left even after you had deleted it.
- **Secure chat:** "Delete for everyone" could take away another message with the same words; a reaction could move to another message; a reply lost its quote when you looked at another chat.
- **Secure chat:** a damaged saved chat is repaired instead of losing what comes after.
- **Restart, then Cancel** on the unsaved files restarted ScreepT anyway. If you say No to the administrator rights, ScreepT comes back as it was.
- **Texts recovered after a crash** no longer cover a file that was changed in the meantime: they open in a tab of their own.
- Image Studio: a damaged JPEG could be said to be clean while it still had its metadata.
- LogSearch: it says when a UTF-16 log is shown only in part because the disk is full, and deletes the temporary copies left by a crash.

## 0.9.135 - 2026-12-31

> Nothing gets lost: unsaved texts, chats, names and accents

### New
- **File editor: texts not saved come back after a crash.** Every 30 seconds they are copied aside, in the ScreepT data folder of your user (plain text, never the encrypted tabs); a normal exit deletes the copies. It follows the option Autosave temp files.
- **LogSearch reads UTF-16 logs** (PowerShell, SQL Server...), also while they grow. Search in files finds texts in UTF-16 files too.
- A double click on a PDF opens it in its viewer, when the PDF viewer and Tesseract are installed.
- CreepT: key properties of the file format now have a machine-checked proof in Lean 4 (the design, not the code). See the research paper in the guide.

### Improved
- **Secure chat: new chats are saved on this PC from the start**, encrypted, and what you receive is written at once. If a chat that is not saved would lose messages, ScreepT asks before closing.
- Many more texts translated in all the languages, and clearer error messages: when the internet is missing, the chat and the plugins say it.
- Texts that were hard or impossible to read on the light theme, Chinese and Japanese characters shown as squares, names cut with a zoom of 125% or more.
- Dangerous questions (files deleted for good, key images) have No as the ready answer.

### Fixed
- **Save as** changed the name you wrote (`app.properties` became `app.txt`), and the editor added a line end that was not there.
- **File editor:** very slow typing with the map open; a window that never appeared when a file of the last session could not be read; names with a comma lost from the recent files; the same file back in two tabs.
- **CreepT:** "Interrupt" did not stop the modern modes; on Linux and Mac nothing happened from the second time on; the import of an encrypted workspace did not work.
- **With a language other than English, data could be shown translated:** cells of a sheet, names of files, results of commands.
- **Calculator:** wrong results in chains such as 8-3-2, in the equations and in the difference between two dates.
- **Image Studio:** memory errors with the photos of a phone, a filter that was always black.
- **Load configuration** accepted any file and reset every option.
- **Console:** accents broken in names and errors; Stop left the program running.
- LogSearch: while you typed, every letter jumped to the next result.
- Secure chat: the name of the Windows account was proposed, and sent to the groups, as your name.
- Markdown Viewer and Code Comparator (update the plugins): saving a file in the old Windows encoding ruined its accents.

## 0.9.134 - 2026-12-30

> A new home for the chat, notes together, Google Drive found again

### New
- **Quick notes, workspaces inside workspaces.** Up to four levels, like folders, chosen from a tree, with the favourites and the last ones used on top.
- **Quick notes, shared workspaces.** More people write in the same notes through a folder that all of them see (Google Drive, OneDrive, Dropbox, a network disk), with no account to give to ScreepT. It works without connection too and joins everything later; if two people change the same note both texts stay. The notes are plain text in that folder: whoever sees it can read them.
- File editor: favourite workspaces, on top of the workspace menu.
- Secure chat: backup and restore of keys, contacts, groups and saved chats in one encrypted file, the same on PC and Android.
- Secure chat: read receipts, that can be turned off.
- Secure chat: how much of the traffic of the day is used on the server, in the settings and before sending a file. Privacy policy one click away.

### Improved
- **Secure chat, new and much faster server:** `https://chat.am-design-development.com/v1`, open to everybody, with [open source code](https://github.com/AlessioMoraschini/scpt-link-relay). Who had the server of ScreepT moves there by itself, any other address stays. **You and your contacts must use the same server: they have to update too** (0.6.7 or newer on Android).
- Secure chat: delete for everybody works with files and groups too. A new key asks for a password of at least 16 characters and shows how strong it is.
- The credits thank Agostino Buttarelli, friend and first real tester of ScreepT.

### Fixed
- **Google Drive and other disks that arrive late.** If the disk is not ready when ScreepT starts, the workspace, the recent ones and the open files are no longer lost: they open by themselves when it is there, also when its letter or the path of a shared folder changed.
- Secure chat: a file sent in the very moment in which the other side gave back the line could get lost.
- File editor: the block paste works again with Java 9 and newer.

## 0.9.133 - 2026-12-29

> Room for many more people on the same server

### Improved
- **Secure Chat, lines only when they are needed.** A chat that passes through the server takes a line only while you write, send a file or a group has news, and gives it back after about three minutes of silence. Before, every pair of contacts with ScreepT open kept one, even without saying a word. You go on seeing who is there, the first message after a silence may take a second or two more, and a file waits for the line by itself.
- **Groups.** News also reach the members who have no line at that moment, through a common friend too.
- **Delete for everybody** works without a line as well.
- It works with the older versions: the line is given back only between two devices that both have this one (0.6.4 on Android).

## 0.9.132 - 2026-12-28

> Always in touch

### New
- Secure chat: write to who is away. If the chat may use the server, your messages wait there, sealed (it cannot read them), and your contact finds them a moment after opening ScreepT, even if your PC is off by then. They are deleted from the server as soon as they arrive, after 30 days at most. Both need this version (0.6.2 on Android), the server allowed for that chat, and to have been online together once since the update. Files and groups still need both online, or the relay of the group.

### Improved
- File editor: the default font is Consolas again. Who was moved to the new one by 0.9.131 gets it back; any other font stays.
- Secure chat: every message says where it is (not sent yet, on the server, arrived), and a chat with messages that wait says why and what to do, with a button.
- The relay started from ScreepT explains in its window what it is, how to use it and who can use it, and shows how many chats pass through it. It also has limits for each address, so one person cannot fill it.
- Secure chat: nothing to reconnect by hand any more. Opening the chat, choosing a contact or waking up the PC finds the lines that only look alive and makes them again in a few seconds, even when the other one changed network or address. Left alone, it notices by itself in about half a minute (both need this version, and server 0.1.4).
- Secure chat: when the server lets in only who has its access code (it is still in development) ScreepT says so, where to write the code and what to do without it. When the server is busy the chat waits instead of falling.
- Secure chat: the relay started on this PC shows the addresses to send, for the same network and from outside, each with its Copy button. With UPnP on, it also asks the router to open the port.
- The home page has a button for the secure chat too.

### Fixed
- Secure chat: two contacts whose line fell at the wrong moment could look for each other at the server without ever meeting.

## 0.9.131 - 2026-12-28

> Find your way at a glance

### New
- Secure chat: new chats and invites work away from home too, mobile data included. You connect directly first; when that fails the chat goes through the SCPT Link Server by itself, which never sees what you write. To never use it, untick one box in Settings > Server. Chats you already had stay as you set them. And who has a user name on the same server can be invited by name, with nothing to copy. User names keep their capital letters.
- Secure chat, Settings > Connection: one button starts a relay on this PC, in a window of its own. It stays on until you close that window, even without ScreepT, and there is never more than one.
- Secure chat: when a connection fails it says why (chat closed, another network, nobody answers, invite no longer good, not recognised) and what to do. It also tells you when a device of your network keeps calling without being in your contacts.
- Secure chat: Settings > Connection shows whether the firewall of this PC lets the chat in, and opens it (or removes the rules) with one button, on Windows and Linux (ufw, firewalld). Nothing changes unless you ask.
- File editor, structure panel (Alt+O): classes, functions and titles of the file always beside the text, with a filter; it follows the cursor. JSON, XML and HTML files have it too.
- JSON and XML: the first error is underlined while you write, with line, column and reason. In the Text menu: check, format and squeeze into one line.
- ScreepT guides you from the first minute: a welcome with its best features, then a small card the first time you open each section or tool. The arrows go through all of them, from the most useful. You can turn it off from the card or in General options.
- Help, Teach me something new about ScreepT: all the features worth knowing in order of importance, with previous and next, ready to try.
- New theme ScreepT Neon, cyberpunk but easy on the eyes: in UI preferences, with its own editor theme (screept-neon).

### Improved
- Less memory while you work: after a big file or a long search, ScreepT gives the memory back to the system when you pause or minimize it.
- Help menu in order: guide, license and news together, then updates, and the logs in a menu of their own. Home page, restart and exit are now in File.
- Go to symbol: it knows TypeScript better and no longer lists an "if" as a function.
- Opening a file from the right click menu of Windows is faster, and with the launcher hidden there is only one loading window instead of two.
- File editor: a new default font, a little fuller and softer (Source Code Pro when the PC has it), as big as the text of Windows Terminal. Who used the old default moves to it once; any other font stays.
- File editor: the zoom keeps still the text under the mouse; with the mouse elsewhere, the line of the cursor.
- Smaller icons on the right of the menu bar.
- Several files opened together from Windows while ScreepT is closed go in one window.

### Fixed
- Windows: files with a % in their name open from the right click menu too.
- Go to symbol: the names of the file are no longer translated.
- File editor: a closed tab frees its memory; before, its text stayed in memory until exit.
- File editor: the line numbers no longer change size after a zoom.
- Word, Excel and OpenDocument viewer: readable with the dark themes too, and the colors follow the theme when you change it.
- First start: the welcome could fail to appear.
- ScreepT Light: the main button of the dialogs had white text on white.
- Updates: the licenses of libraries no longer used are removed, so the list matches the installed version.

## 0.9.130 - 2026-12-28

> Bookmarks and changes at your fingertips

### New
- File editor, bookmarks: Ctrl+Shift+F2 removes them all, the right click in the gutter opens the list with a preview of every line, and resting the mouse on a flag shows its position and the keys.
- File editor: F7 and Shift+F7 move to the next and previous change since the last save. All these keys can be changed in Text, Keyboard shortcuts.
- Document map: it shows the changed lines with the same colors of the editor, updated while you type, and the bookmarks. The strip beside it sums up the whole file: click it to jump.

### Fixed
- Bookmarks stay on their lines when a file is read again from the disk; before they all ended up on the first line.
- Linux: opening folders, files and web pages also works on desktops without Java integration, the network panel finds the gateway without netstat, the button of the autostart folder opens the right one, and the restart as administrator, only for Windows, can no longer leave ScreepT half closed.

## 0.9.129 - 2026-12-28

> Voice and dictation, all on your PC, and clearer words about what is still beta

### New
- Dictation: speak and ScreepT writes, with punctuation, in the file editor, in the quick notes and in the secure chat (Ctrl+Alt+Shift+Space).
- Read aloud with natural voices in seven languages, 17 to choose from: the sentence is highlighted, with pause, skip, speed and volume in a bar under the text.
- Voices and speech models are downloaded only when you ask, then work without internet: no text and no recording ever leaves the PC. It needs version 2 of the TextToSpeech plugin.
- Customize UI and Tools, Voice and dictation: voice, speakers, microphone, volumes, tests and advanced options.
- Speech studio (Plugins, Speech Plugin): turn a text into an audio file, choosing voice, speed and format, or recordings and videos into text or subtitles (.srt), even many files in a row. It always shows how far it is and how long it takes, and what is already written is never lost.

### Improved
- Preferences menu: the launcher settings have an icon of their own.
- File editor toolbar: the Base64 button is as big as the others and opens a menu to encode or decode.
- Clipboard panel: the text uses the font and the size of the interface, instead of its own bigger one.
- Less memory: about 80 MB less at rest, and much less after opening and closing many files. Closed tabs, the map of the editor and the search of files by name now give back all they used.
- A faster start, above all when ScreepT opens in the file editor.
- New default initial memory, 48 MB instead of 128: it grows only when needed. A value you chose yourself is not touched.
- Crypter and secure chat say more clearly, before you use them and in the license, that they are beta, not verified by independent experts and without warranty; the code is open on GitHub.
- The Creepter icon in the menu is easy to see on the dark themes too.
- Launcher: the buttons are now in even, symmetric rows, and the network and proxy settings have a button with its name.
- Launcher: the desktop icon and Start menu buttons say what they do. They create or remove the shortcut, and when it belongs to another copy of ScreepT they move it to this one, so there is never more than one (Windows).
- Generic options and Customize UI and Tools have a tree of the sections on the left; the search filters the tree and the page while you type.
- "Customize graphics" is now called "Customize UI and Tools", in the menu and in its window: it holds the options of the editor and of the voice too. Your settings do not change.
- Dictation: noises such as (keyboard clicking) are no longer written, unless you ask for them in the options. The reading speed of the options is the one every reading starts with.
- Dictation: say "newline" to start a new line; the words can be changed for each language in the options. The speaker and microphone icons are red while they are at work.

### Fixed
- A plugin installed or updated with the launcher hidden disappeared after the restart: the application now always starts with the plugins that are really installed.
- Files opened and closed in the editor stayed in memory until ScreepT was closed, and each one left a system thread and its folder in use.
- Search files by name: closing the window now stops the reading of the folder.

## 0.9.128 - 2026-12-27

> New icons, new sounds and a better Italian spell checker, safer links and names, and no unsaved tab is ever dropped in silence

### New
- Icons redrawn across the whole app, from the free Tabler set.
- Puppynoid has new graphics, music and sounds; Snake and the calculator have new images, the app new sounds.

### Improved
- Home page: the buttons are at the top and always there. The assistant opens at the bottom, grows up to the buttons and then scrolls (mouse wheel, PgUp, PgDn).
- Italian spell checker: a much richer dictionary, and words with an apostrophe (l'amico, dell'acqua) are recognized.
- Links in documents open pages, mails and documents only, never programs or network folders.
- Names received in the secure chat are cleaned before they are shown; the relay has memory limits and pairs reconnections correctly.
- Updates and restart use the Java that ScreepT is running with: no need for one installed on the PC.
- Full guide in Italian; complete list of the libraries and their licenses.

### Fixed
- Closing ScreepT could drop a new tab, never saved, without asking.
- Calculator: with the dark theme the error messages could not be read; their texts are clearer too.
- Puppynoid: the window was drawn cut, and the sound could look on while it was off.
- The proxy password is given to the proxy only.
- XML: formatting keeps mixed text and spaces, and a file can no longer read other files.
- Paths with double spaces, and scripts, links and terminal on Linux and macOS.
- Your own languages: C++ and C# no longer share the same file.

## 0.9.127 - 2026-12-26

> Windows open much faster, a light theme joins the dark one, and several ways of losing a note or picking the wrong files are gone

### New
- **ScreepT Light**: the light twin of ScreepT Dark, in Preferences > Customize Graphics > GUI style. The default does not change.
- Secure chat: who invites chooses how long the invite lasts, from 10 minutes to 24 hours.

### Improved
- The windows open much faster the first time: the file editor, Creept, the preferences, Image Studio, Disk usage. Minimized, ScreepT uses almost no processor.
- Search in files: a clearer window (what, where, options). File name search answers while the folder is still being read, and says when nothing is found.
- "Save as" goes on with the new file: the next saves go there, and the first file stays as it was. A file open in another tab is not overwritten.
- Delete by extension ignores upper and lower case: jpg also means JPG.
- Media converter and bottom bar of the editor are easier to read; window titles and many texts that were still in English are translated.

### Fixed
- Quick notes: a note with certain characters pasted from the web disappeared at the next start; a notes file that cannot be read is put aside instead of being overwritten.
- Clipboard tool: a text that could not be saved was lost when changing file.
- Search in files: the filters could include or skip the wrong files (a dot was any character, exclusions after a comma and a space were ignored).
- Export of a workspace: with a workspace that no longer exists, the one chosen before was exported.
- Zip files: a file that could not be read was skipped without a word.
- Secure chat: who invites through a relay remembers it too, so the two meet again after the line drops.

## 0.9.126 - 2026-12-26

> Faster to start and easier from the first minute: the home page starts what you need, menus and options speak plainly, and wrong passwords are explained

### New
- Home page: six buttons to write, open a file, search in files, encrypt, open your passwords and read the guide.
- File menu: new file, open, save and save as (Ctrl+O works from every page). The configuration entries moved to Preferences > Configuration (advanced).
- Password vault: with no vault yet, the window explains what it is and how to create the first one.

### Improved
- ScreepT and its launcher start much faster: on our test PC the window is ready in about half the time.
- Launcher: the start options show only the ones that matter, the others are under "Advanced options"; the requirements window says plainly if something is missing.
- Creept: before decrypting you choose between a folder and "only until ScreepT closes"; when it fails the message tells why (wrong password, for instance), and no empty folder is left behind.
- Creept: long phrases are accepted as good passwords; "Password1234" no longer looks strong.
- Options: clearer names (Apply, Password check, Tell me about errors).
- Text editor: new files start as plain text; the empty password field is no longer red.

### Fixed
- Changes made to files decrypted "until ScreepT closes" were lost at the exit without a warning.
- Text editor: the password was readable on screen when the field was reached with the keyboard.
- Messages of more than one line lost their line breaks.
- The speed of the text reader went back to 100 at every start.
- Plugins: a download could fail when the PC was busy.
- Launcher: a confirmation could open behind its window; "Reset" did not restore the garbage collector.
- Opening a file could put back, in the configuration file, the options as they were when ScreepT started.
- Text editor: a file that cannot be read (locked by another program, for instance) is reported, instead of opening as an empty tab.
- Pasting files in the tree asks before replacing the ones already there; a copy that is not complete is reported.
- Image Studio: saving a smaller image over a bigger one left remains of the old one; images not saved are asked about at the exit.
- Opening a file while ScreepT is running brings its window to the front, and ScreepT opens again normally after a crash.
- Launcher: files with accents or % in the name open; the Java chosen by hand and the proxy are remembered.
- Updates: when a file is in use you can try again, instead of getting an incomplete update.

## 0.9.125 - 2026-12-26

> Files are safer: saving, renaming and deleting can no longer lose data, and OneDrive no longer triggers false "file modified" questions

### Improved
- Password vault: the window opened by the yellow Vault buttons is redone: clear fields, progress while it unlocks, title and user of each entry, search with arrows and Enter.
- Text editor: saving a text with characters that the encoding of the file cannot hold now asks whether to use UTF-8, instead of writing "?".
- Secondary texts are easier to read in every window, with dark and light themes; texts cut in some windows (metadata cleaner, file properties, color schemes) now show in full.
- Deleting files from the tree tells which ones could not be deleted.

### Fixed
- Text editor: with OneDrive and similar programs the question "file modified, reload?" came back even if the content had not changed.
- Text editor: a save that failed (full disk, for instance) could lose the file and be reported as done. The old content is now kept until the new one is completely written.
- Renaming a file by changing only upper or lower case could delete it on Windows.
- Delete by extension: an empty item in the list deleted every file; cancelling gave an error.
- Deleting a folder no longer follows links and junctions into other folders.
- Text editor: applying the options turned the spell checker off, and the words added to the dictionary were lost at every exit.
- Closing the application after a failed "save all" no longer loses the unsaved text silently.
- After a few errors the application stopped showing the next ones.

## 0.9.124 - 2026-12-24

> Secure chat redone: one simple window for people and groups, delete a chat, unread messages kept, and chats that survive a change of address

### New
- Secure chat: right-click a chat to delete it, with everything it has on this PC; for a group it means leaving it. A confirmation says what is lost.
- Secure chat: unread messages are bold with a number in the list, also after closing and opening the chat again; the window shows when a person was last seen.
- Secure chat: at every access a notice says where the data are on this PC and warns that the same folder holds your private key too. "What is inside?" explains file by file what must never be deleted.
- Secure chat: the settings can export a copy of your private key, after a warning that explains how to keep it safe. The copy stays protected by its password.
- Secure chat: up to 6 people or groups can stay on top of the list, with a star. Right-click a chat > Add to favourites.
- Secure chat: the notices about who cannot be reached say when there is nothing to do and when a new invite is needed, by name and for groups too. With a server or a relay they never ask for an invite.
- Secure chat: the guide is in Italian too, and the messages that came in English now follow the language of the application, also when it is changed with the chat open.
- Secure chat: when the address of this PC changes you are told, and your contacts learn the new one by themselves. A new invite to somebody you already know continues the same chat, recognised by their key.

### Improved
- Secure chat: people and groups are in one window and one list, with clear buttons; a single place accepts every kind of invite and windows open big enough to show everything. What few people need is under Advanced options.
- Secure chat: requests to join and votes of the groups stay visible at the top until you answer; a group always says what it is waiting for.
- Secure chat: a message lost with a broken connection is sent again, never twice.
- Secure chat: the guide is rewritten, short and step by step, with what to do when something does not work.
- The guide opened from a window has a Maximize button (F11) and is larger; its pictures of the secure chat are bigger and sharper.

### Fixed
- Group chats: requests to join and to read the earlier messages did not always reach the others, and through a relay the votes did not add up.
- Group chats: who left and came back could stay unable to read old and new messages.
- Text editor: after opening a result of the file content search, the line found could stay floating over the tabs and the rest of the window.
- Text editor: with a very long string on one line, as in many JSON files, a selection or a search result could draw the text over the file tree.

## 0.9.123 - 2026-12-21

> New: PDF merge can write the file name on each page and take whole folders; animated how-to for the secure chat

### New
- PDF editor, Merge: optionally writes the name of the source file on every page of the result, at the top or the bottom and left, centered or right (Word-like icons in the merge window).
- PDF editor, Merge: Add... also accepts folders and takes every PDF found in them, with an option to include the subfolders. A PDF already in the list is never added twice.

### Improved
- Secure chat: the guide opens by itself the first time you open the chat, and its section now starts with four animated how-tos made of real screenshots (single contact, group, relay, SCPT Link Server).
- The guide viewer now plays animated GIF images.

## 0.9.122 - 2026-12-21

> Fixed: start freeze on Linux and macOS when an update was available

### Fixed
- The start no longer freezes on the loader (98-99%) on Linux and macOS when an update for ScreepT or for a plugin is available, or the update server cannot be reached: the check at start no longer blocks the window thread.

## 0.9.121 - 2026-12-20

> New: optional SCPT Link Server for the chat (you choose for each chat), a privacy section, and messages that wait for offline contacts

### New
- Secure chat, SCPT Link Server (optional): for each chat you choose between “Direct only (peer to peer)”, the default, and “Also through the SCPT Link Server”. The choice has a plain explanation of what it means in practice (when it works, what the server sees, how long data stays) and a warning icon when the server is on. The server of this website is already filled in under Settings; nothing is sent to it until a chat uses it. The server routes encrypted messages and never reads them; your network address is stored only sealed, readable by the people you allow, and forgotten after about 10 minutes.
- Secure chat: an optional user name (3-24 characters, first come first served) lets allowed contacts find you through the server. The name is checked with the server as soon as you save the settings.
- Secure chat: a message to a contact who is offline waits on this PC, is shown faded with an orange stripe and “Not sent yet”, and is kept (encrypted) even if you close ScreepT; it leaves when the contact is online.
- Help > Privacy policy opens the policy of the website, and the guide has a new section, “Privacy: what leaves your PC”.

### Improved
- Secure chat: the window title shows your public name, and the status bar tells you when a contact changes theirs. A new name is also updated at once on the server.
- Secure chat: received files count as unread, and so do messages for the open chat while the window is behind others.
- Secure chat: saved conversations are written to disk every 30 seconds, so a crash loses almost nothing.

## 0.9.120 - 2026-12-19

> New: name and picture in the chat, notifications, deleting messages, several plugins at once

### New
- Secure chat, My profile: choose the name and the picture your contacts see. The picture can be up to 1 MB; a bigger one is compressed to JPEG by itself and the compressed one is used. Your contacts update by themselves, unless you renamed them (leave the name empty in their Details to follow theirs again).
- Secure chat, notifications: when the window is not in front the taskbar button flashes and a small pop-up shows who wrote; a red dot on the icon marks unread messages. They can be turned off in Settings.
- Secure chat: an “Always on top” checkbox keeps the window above the others.
- Secure chat: you can delete your own messages, for you only or for everyone (for texts, and only while the contact is online).
- Plugin manager: a checkbox on every row and “Apply selected” install, update and remove several plugins at once. Each plugin is done on its own: one that fails is reported with a warning and the others go on. The changes take effect at the next start.

## 0.9.119 - 2026-12-19

> New: group chat, a chat that explains itself and looks like ScreepT, an emergency kill, a quicker and sturdier start

### New
- Secure chat, groups (beta): up to 8 people, end to end, with no server in between. The Groups... button of the chat creates a group, invites by text or QR code, and joins through any member. Every change of the group (who joins, who leaves, key changes) is a signed event, so every member sees the same group. Who joins can ask for the earlier messages: half of the members must agree; later requests need up to 4 approvals. Whoever unticks "Keep this chat" leaves the group and loses the messages, and coming back needs half of the members. A group can use a relay (Details > relay) to reach members who are never online together: it keeps only signed events, never keys, but it is plain TCP, so it sees who talks to it.
- Group signatures are post-quantum: ECDSA P-256 and ML-DSA-65 (FIPS 204) together, both must be valid. ML-DSA is written inside ScreepT, with no new library, and checked against the official NIST test vectors; it has not been reviewed by anyone else.
- A "?" button in the chat opens the new guide section "Secure chat: how the encryption works and how to use it", also in the guide and in README.
- Emergency kill: hold Ctrl+Shift+Alt and press F4 four times within 3 seconds to ask ScreepT to terminate. A small separate watcher shows the question in the app's own style and ends the process if you confirm.

### Improved
- The chat has its own look, closer to the home page: flat cards with a stripe on the side of who wrote, mint accent, rounded squares for avatars, less like a messenger.
- Messages like "must be online to receive files" appear as a coloured band at the bottom (red for errors, amber for warnings, green for done) that goes away by itself or with its cross, with colours mixed into the theme so it reads in every look.
- Attachments: if the contact is not online, ScreepT says so before the file chooser opens, not after you have chosen a file.
- Chat contacts: a right-click menu with Details and Remove contact, hand cursors on buttons and text cursors in fields, and a contact that changes IP reconnects by itself.
- The tool you chose for the start (File Editor and so on) loads before the home page appears; windows no longer show unstyled for an instant when they open.
- Start on Linux and Mac is sturdier: a failing accessory check never blocks the start any more.
- LogSearch: the date fields show the format with hours, minutes and seconds, and the filter honours them.
- File Editor: tabs with PDF or images reload when the file changes on disk, and the editor is faster with many files open.

### Fixed
- The "loading" cursor could stay on screen after opening the Crypter.

## 0.9.118 - 2026-12-18

> New: secure peer-to-peer chat (post-quantum), Image Studio animation shapes and speeds, a Crypter with six modes

### New
- Secure chat (beta), in Various: two people talk directly, end to end, with no server in between. The first contact is an invite (text or QR code) and a safety number to compare; after that the contact is remembered and reconnects by itself. The handshake combines X25519 and ML-KEM-768 (post-quantum). Texts can have **bold**, *italic* and `code`, and a text written while the other side is offline is sent when it comes back. It works on the same network, over IPv6, through UPnP, or through a relay of your own (`scpt crypt relay`) and an optional SOCKS5 proxy. The contacts are kept sealed under your key in the keys folder; conversations stay in memory only. It has not been independently reviewed.
- CreepT > Keys... opens the window of your key pair and contacts on its own, not only from the Crypter.

### Improved
- Six modes to choose from: Secure AES-256, Secure AES-128, Maximum, Ultra, Public keys and Custom. The key image is now an option of the password modes ("With a key image"), and the Legacy modes appear only when there is an old file to open. They only open old files, and say so when chosen.
- Encrypted files carry a key commitment: a file opens with one key only, and a wrong password is refused before anything is decrypted. Files encrypted by this version do not open in 0.9.117 or older; files made by older versions keep opening.
- Folders encrypted file by file, and zips of encrypted files, remember names and number of files: renamed or swapped files come back under their original name, missing and foreign files are reported.
- Encrypting a folder warns when it holds links that lead outside of it: what they point to would be encrypted too.
- Program files that are not the signed ones, or that are unsigned, stop ScreepT at start and stop the installation of an update, with no "continue anyway". The author's own builds start with the environment variable SCREEPT_DEV.
- Public keys mode is now post-quantum: new key pairs combine X25519 with ML-KEM-768 (the NIST post-quantum standard, FIPS 203), then AES-256-GCM and ChaCha20-Poly1305 as before. Where: Crypter, mode Public keys, button Keys... New keys are hybrid on their own. Keys made by older versions show "Post-quantum protection: off" and an Add post-quantum protection button: it creates a new public key to give to the people who send you files; files already received keep opening and a dated copy of the old key file stays in the same folder. A file is hybrid only if all its recipients have a post-quantum key (the window says so before encrypting). Files and keys with the post-quantum part do not open in 0.9.117 or older. The password modes need nothing: they only use symmetric cryptography.
- Image Studio, animations: every section can have its own shape (cosine, sine, linear, steps, hyperbola, root, square, sawtooth) and speed (from x 1/4 to x 4), with a small graph of how the effect moves along the cycle. In Psychedelia the shape is the speed of the turn.
- Image Studio, export: next to Export a list chooses Image or Animation. The animation window shows one box per section, ticked where something is set, with the estimated size of the file. The Export animation button is gone: an animation no longer has to be on to export it.
- Image Studio, Psychedelia: the old Strength slider is now called Opacity, and a new Distortion slider reduces every distortion (shape, curvature, twist, waves, zoom, RGB split) from its maximum: at 10% they have a tenth of their size.
- Image Studio, preview: a Fast / Balanced / Sharp list sets how soon and how coarse the first look is. With big pictures every change shows a quick draft at once and the full picture after it; the file size is estimated only when the picture is ready.

### Fixed
- An interrupted encryption could leave a truncated file that looked encrypted. The output now gets its name only when it is complete.
- Data hidden in a picture left marks that showed up when several pictures made with the same password were compared. Pictures made by older versions still open.
- In Image Studio the animation froze when the picture was shown full screen. It keeps moving now.

## 0.9.117 - 2026-12-16

> Fixes: release notes after an update, plugins in the authenticity check, the Vault button in its place

### Improved
- The Vault button is next to the password field, beside the Password Generator, in the Crypter and in the File Editor. It is no longer inside the generator.
- When the plugin list is refused because it is not signed, the message says so.

### Fixed
- The release notes of a new version were not shown after an update. They now appear once, after the update check at startup.
- Libraries installed by plugins made Help > Verify this copy is authentic report the application as altered. They are now listed separately.

## 0.9.116 - 2026-12-16

> New: a password vault, an office viewer, a richer media player and signed updates

### New
- Password vault (Tools > Password vault, Alt+Shift+V): logins, passwords, notes and key images in an encrypted vault opened with a master passphrase, with export and import. Password fields have a Vault button to fill them from it.
- Office viewer (Tools, Alt+Shift+F, or as an editor tab): read docx, odt, xlsx and ods files, edit csv and tsv. Word wrap for documents.
- Media player: queue, repeat, playback speed, full screen controls, volume with the mouse wheel, and export of a section of a file chosen with a range slider.
- Automatic updates are installed only if they are signed by the author of ScreepT.
- Help > Verify this copy is authentic: checks the program files against the list signed by the author, to notice files that were altered or corrupted.

### Improved
- The Password Generator opened from the vault, the File Editor or the Crypter has an Insert button that fills the field.
- Crypter: temporary decrypted files are kept in your private data folder instead of the Desktop, and are overwritten before they are deleted.
- New shortcuts for the tools: Media player Alt+Shift+A, Media converter Alt+Shift+B, Disk usage Alt+Shift+G. New icons for LogSearch, Password vault and Key Image Vault.

### Fixed
- Crypter: an operation on several files could be reported as successful even if some of them failed. The failed files are now listed.
- Importing a key image that was not a PNG did not work.
- The release notes could be shown again for a version older than the last one seen.

## 0.9.115 - 2026-12-16

> New: a security rating for every Crypter mode, the output files at hand, and a disk usage view that updates by itself

### New
- Crypter: every mode has a security rating from 1 to 10 (cipher layers, password hashing, key image, hiding in a picture). Modes are listed from the strongest to the weakest, a weak password lowers the rating, and the Guide tab explains the scale.
- Crypter: new Output files tab with the folders created by Creept and DeCreept in this session. Right click to open a decrypted file in ScreepT or its folder as a workspace, or to open a password protected .scpt decrypted in the File Editor (saving encrypts it again). Files can be dragged from there into the two lists.
- Disk usage: files and folders created or deleted are detected while the window is open, and a bar at the top shows used and free space of every disk.
- A button next to the password field, in the Crypter and in the File Editor, opens the Password Generator.

### Improved
- Crypter: separate lists for the files to encrypt (left) and to decrypt (right); guide, output, image dictionary, preview and log are tabs in the middle.
- Crypter: results are shown in ScreepT when an operation ends, without opening the file manager. Creept remembers the last destination folder, DeCreept never does. No more message for every file added.
- Disk usage: clearer scan progress and clearer folder percentages.

### Fixed
- Opening a file dialog could leave the dark theme half applied.
- Editing an encrypted file with Windows line endings in the File Editor could split its lines on save.

## 0.9.114 - 2026-12-16

> Improved: a compact question before installing an update

### Improved
- The question asking whether to back up the current installation before an update is now compact and on several lines, instead of one line as wide as the screen.

## 0.9.113 - 2026-12-15

> Fixed: updates and plugin downloads no longer stop at 100%

### Improved
- Download windows show the real progress: a "Downloading..." text and a bar that follows the bytes received, never 100% before the file is complete.
- Connections to the update server give up after 30 seconds instead of waiting for ever (VPN, proxy).

### Fixed
- Updating ScreepT or a plugin sometimes stopped at 100% until the progress window was closed by hand.
- A failed or interrupted download is reported as an error and the partial file is deleted, instead of looking completed.
- Installing a plugin whose checksum cannot be verified: "No" now cancels the installation and "Yes" installs it (it was the opposite).
- A plugin file just checked could stay locked on Windows and could not be replaced by an update.
- The messages "server unreachable" and "updates not available" are shown again when downloading an update.

## 0.9.112 - 2026-12-13

> New: animate your images and export them as GIF or video

### New
- Image Studio: Animate in Crop, Adjustments, Effects, Filters, Psychedelia, Rotate & flip and Border & text, with a live preview.
- Image Studio: Export animation saves a GIF, or a video (MP4, MKV, MOV, WebM, AVI) with the Media formats plugin and FFmpeg. Choose the animations, length, frame rate and size, and see the estimated file size.
- Image Studio: drag the side panel to make it wider, fold it into a thin strip and open it again.

### Improved
- Saving or exporting onto an existing file offers to overwrite it, to use a new numbered name, or to cancel.
- Plugin warnings are shown before a plugin is downloaded or updated.

### Fixed
- Media player: large videos no longer stay on a still picture while the sound plays (update the Media formats plugin to 1.0.1).
- Image Studio: lists and fields are no longer cut off in the side panel.
- Image Studio: export and save no longer answer "file not found" for a new file name.
- Dark mode: texts no longer turn dark after opening an HTML view.

## 0.9.111 - 2026-12-13

> New: a media player and a batch media converter

### New
- Media player (Tools > Media player, or as a tab of the file editor): play, pause, seek, volume, full screen, drag and drop.
- Media converter (Tools > Media converter): one file or many to another format, with progress and cancel; originals are never overwritten.
- Built in: the formats Java knows (WAV, AIFF, AU, MIDI, animated GIF and the common pictures).
- MP4, MKV, WebM, AVI, MOV, MP3, FLAC and more come with the Media formats plugin (FFmpeg), published separately.

## 0.9.110 - 2026-12-13

> Psychedelia and undo/redo in Image Studio, a toolbar that follows the tab in front, and OCR working again

### New
- Image Studio: Psychedelia section (Classic and Nerd modes): kaleidoscope, endless mandala, tunnel, vortex, liquid, glass bubbles and fractal folds, with live controls, Animate and Surprise me.
- Image Studio: undo and redo of the edits (Ctrl+Z, Ctrl+Y or Ctrl+Shift+Z, and two buttons).

### Improved
- File editor: the toolbar follows the tab in front: viewer tabs keep only the functions that work on them, and Image to text and PDF to text start from the file shown.
- Image Studio: faster filters.

### Fixed
- Image to text and PDF to text (OCR) did not work.
- Plugins menu: it is filled before it opens.
- Viewer tabs no longer show the line number strip.

## 0.9.109 - 2026-12-13

> Search and Replace in one tool with matches at a glance on the map and a history of result tabs, a tidier CreepT, a richer LogSearch and folder sizes only in Disk usage

### New
- Disk usage: "Folder sizes only", just the tree with the size of every folder and sub folder.
- Disk usage: a folder that contains already scanned ones reuses their sizes; a folder already included is shown in the tree.
- File editor: Search and Replace in Current File, one tool: every match is highlighted in the document map, which opens by itself. Lines with a match are colored in the map, and the marks beside it show where they are in the whole file: click one to go there.
- File editor: "Show results in panel" lists the matches of the current document or of all the open ones, grouped by file under the editor; a click goes to the match. It replaces the Find all window.
- LogSearch: free text selection with the mouse (part of a line or several lines, double click for a word), on top of the highlighted lines; Ctrl+C copies the selected text.
- LogSearch: right click on the selection to search it, exclude the lines that contain it or give it a color label (6 colors, in both views).
- LogSearch: copy the lines with their numbers.
- LogSearch: recent searches with the down arrow or a click on the lens.
- File editor: each search shown in the results panel stays as a tab: pin, rename or close it to keep several results at hand. The history lasts while ScreepT runs: its temporary files are deleted on exit, and results found in decrypted documents are never written to disk.

### Improved
- Updated third party libraries with known security issues (jsoup, Rhino).
- CreepT: clearer and more compact panel: titled sections, Creept on the left and DeCreept on the right with what is still missing for each, side panels as cards, colors that follow the chosen look and feel.
- File editor: the document map opened by a search closes with the search window or the results panel; a map you opened yourself stays.

## 0.9.108 - 2026-12-11

> Disk usage shows in seconds what fills your disks, ScreepT speaks your language, and the editor fits any window width

### New
- Disk usage (Tools > Disk usage): the heaviest files of the chosen folders or whole drives while the scan runs, the space taken by each type of file, the folders by size, search by name and permanent delete of the selected files. Folders can be added by drag and drop.
- Disk usage speeds: Base, Balanced, Fast and Ultra. With administrator rights Ultra reads whole NTFS drives straight from the MFT: a full C: in about 6 seconds, even with a cold disk. Scan speed now, last, average and top, in files/s or bytes/s.
- Hide in a picture: data too big for the picture can be spread, after confirmation, over several copies of it (all of them are needed to get it back).
- Language selector in the launcher: it starts with the language chosen in ScreepT and the choice applies to both.
- The license and terms of use are shown in the chosen language (the English text prevails), with the language choice on the acceptance window.
- Release notes in the chosen language, from version 0.9.98.
- File tree toolbar: workspace, order and view menus, lock and filter. Files are ordered newest first by default.
- Ctrl +, Ctrl - and Ctrl 0 zoom the editor.

### Improved
- The File Editor adapts to the window width: toolbars wrap to a new line instead of being cut.
- In narrow windows the memory and Java details of the menu bar hide, and come back as soon as they fit.
- Many more texts of the interface and of the launcher are translated.
- The interface size is Small by default, also for those still on Medium. Mini, Big, XXL and Custom are kept.
- "Remove spaces" moved to Ctrl+Alt+-.

### Fixed
- Chinese texts no longer show a stray backslash.
- Launcher options: buttons no longer overlap in the longer languages.
- File tree: open folders and selection are restored correctly.
- No mark on files without a final line break, nor on the BOM line.

## 0.9.107 - 2026-12-10
> Help where you are: a "?" that opens just the right page of the guide, a how-to for every scpt command, and clearer public keys

### New
- A blue "?" beside the pin (or F1) opens the part of the guide about the page you are on; the tool windows have their own. Esc closes it.
- Command line how-to: one page for each scpt command, with options and examples you can copy; from Help > Command line (scpt) or the "?" of the Shell.
- Public keys: "Restore from backup..." puts a backed up private key back in place, "Open in file system" shows its folder, and a box explains how to keep it safe.

### Improved
- CreepT: choose the mode first, then only what it needs appears: "Keys..." with Public keys, no password for the key image alone, "Key password" to open files sent to you.
- The Keys window is in three steps and says who will be able to open the next file; several people can be ticked.
- Password field of CreepT readable with the dark and the light theme; the strength line speaks like the Password Generator, Mr. Robot included.
- Italian translation of the Password Generator, the Hash Checker, the CreepT status lines and the Keys messages.
- Key Image Generator: readable image types, clearer texts. Image Studio: "Before" is now "Original". The command line buttons say what they change in the PATH.

### Fixed
- Shell header: "Interactive" no longer overlaps the list, and in interactive mode the buttons stay together on the left.
- Search in files: its labels follow the language of ScreepT, not the one of Java.
- Texts cut in Image Studio, in the Hash Checker and on the CreepT buttons.
- scpt hash -c reads checksum files saved by PowerShell (UTF-16); the example of scpt log --help has its arguments in the right order.

## 0.9.106 - 2026-12-08
> The editor grows up: multiple carets, named macros, printing, your own languages, bookmarks and shortcuts you can change

### New
- Multiple carets: Ctrl+Shift+click adds a caret; typing, paste, Backspace, Delete, Enter and the arrows work on all of them, Esc goes back to one. Alt+N selects the next occurrence of the selected word, so you can type on all of them at once (one Ctrl+Z undoes it).
- Named macros: Ctrl+F9 records, F9 plays the last one; Text > Macros... saves them with a name, plays one N times (a single Ctrl+Z undoes it), gives it a key or deletes it.
- Text > Insert numbers...: 1, 2, 3... (first number, step, lines per number, base 10/16/8/2, leading zeros) on a column selection (Alt+drag), on the carets or on the selected lines.
- Print: Ctrl+P (or Text > Print...) prints to a printer or to PDF, black on white with the colors of the language, also with the dark theme.
- User languages: Text > User languages... defines your own language (extensions, two groups of keywords, line and block comments, strings); files with those extensions open with it, Apply to this tab uses it on the current text.
- Bookmarks: click in the gutter or Ctrl+F2 marks a line with a blue flag, F2 / Shift+F2 jump to the next / previous one.
- Find all: the Find window lists every match with its line; double click or Enter goes there. Go to symbol: Ctrl+Shift+O lists functions, classes and titles of the file.
- Text > Keyboard shortcuts...: change the keys of the editor actions; they stay after a restart.

### Fixed
- File types: .asm opened as 6502 assembler, .json as JSON with comments and .yml as Dockerfile; now 6502 is .a65, JSON with comments is .jsonc and Dockerfile is .dockerfile (or the file named Dockerfile)
- Ctrl+Del (clear text) also deleted the rest of the line in the editor
- Copy and paste: when another program kept the clipboard busy, the copy could fail with an error; now it retries for a moment

## 0.9.105 - 2026-12-07
> A command line for ScreepT: scpt <tool> searches files and logs, encrypts, edits pictures and makes passwords from any terminal; start at login now works on Linux and macOS

### New
- Command line: scpt <tool> [options] runs the tools of ScreepT from any terminal, without opening the window. scpt --help lists the tools, scpt <tool> --help explains one. Tools so far: scpt search (search in files, the engine of Search in files), scpt log (search in a huge log file by words, level and days, the engine of LogSearch), scpt pass (random passwords and password strength), scpt crypt (encrypt and decrypt with the engine of the Crypter: password typed at a hidden prompt, never in the command; public keys, key image, hide in a picture), scpt image (edit, convert and clean pictures with the engine of Image Studio: resize, filters, metadata removal without quality loss), scpt hash (md5, sha1, sha256, sha512 in the format of sha256sum, with check), scpt text (case and identifier conversions, base64), scpt path. Guide: 2.18.
- Add scpt to the PATH from the shell: the new console button in the header of the shell window (and of the shell panel) opens the Command line window with Add to PATH, Update PATH, Remove from PATH and the guide. Same from a terminal: scpt path add|remove|status. Windows: user PATH (no administrator rights); Linux and macOS: ~/.local/bin/scpt. The terminals of ScreepT have scpt already.

### Improved
- screept-search is now scpt search (the launchers screept-search.bat and screept-search.sh are replaced by bin/scpt.bat and bin/scpt).

### Fixed
- Start at login on Linux and macOS: ScreepT now starts through its own ScreepT.sh with an entry of your user (autostart folder or LaunchAgent), no administrator rights needed; before it tried to write in /etc/init.d, which does nothing on a desktop
- Zipping a folder (updater tools, release): an empty folder left the zip file locked on Windows, and the progress window could block the tool now and then

## 0.9.104 - 2026-12-06
> Templates at your fingertips: Ctrl+T opens a searchable panel at the caret, Ctrl+Shift+T saves the selection as a template

### New
- Templates panel: [Ctrl + T], the Templates button or right click > Insert template opens a panel at the caret. Type to filter (name, initials or text), arrows to move, Enter or click to insert. A preview shows the template, the most recently used come first.
- [Ctrl + Shift + T] or right click > Save selection as template: type a name, press Enter. Rename (F2), delete, edit in a tab, import a file and open the folder from the same panel, without dialogs.
- Template variables: ${cursor} places the caret, ${selection} wraps the selected text, plus ${clipboard}, ${date}, ${time}, ${datetime}, ${file} and ${user}. Inserted lines keep the indentation of the line.
- Shortcut words: type for example "html", press [Ctrl + T] and Enter replaces the word with the matching template.

### Improved
- The old Templates manager window is replaced by the new panel.
- The Italian guide is up to date with the English one.
- Faster logging and lighter internals: unused code removed from the common libraries, interface translation split into smaller, fully tested parts.

### Fixed
- Esc handling of small popup windows: any key released closed them, now only Esc does.
- The CRLF preview popup of the editor could close by itself while moving the mouse, and left listeners behind at every opening.
- Duplicate line on the last line of a file produced "abcabc"; duplicating several selected lines upwards inserted them inside the selection.
- Transparent icons turned black in some dialogs.
- Dragging the update progress window ignored the second monitor.
- File watchers: new files reported several times, deletions in the Key Image Vault folder ignored, crash when the watched folder is missing.
- File name search stopped on unreadable folders; commented settings files lost newly added keys when saved.
- Hardware info: GPU memory with decimals shown wrong; x86_64 systems detected as 32 bit.
- Log file of the standalone updater written with the system charset instead of UTF-8; messages lost when the logger failed.
- Option help: moving from an option with an open card to another could leave the new card closed.
- File properties: hash of some files was truncated, huge images overflowed the size, future dates showed "now".
- Find dialog: the "Mark All" box did not show the real initial state.
- Syntax colors: bold/italic chosen for a style without its own font were silently lost.
- Column (rectangular) selection: replacing an ordinary selection removed the wrong text, and nothing selected raised an error.
- Plugin manager: closing the window while a plugin was being installed closed it anyway (the question came after); the "Description" column was titled "DeScreepTion"; the table header could fail when the list was rebuilt on the same table.

## 0.9.103 - 2026-12-05
> Alt+F4 three times closes ScreepT even when it hangs, the main window appears only when it is ready, and the line change marks are exact on Windows files

### New
- Emergency close: [Alt + F4] three times in a row closes ScreepT even when it does not respond anymore (also on the "Not responding" window of Windows): the decrypted temporary files are deleted first. When ScreepT responds, the usual close question is shown.
- A hidden way to hear a brand new startup theme on the home page (see the easter egg list).

### Improved
- Start: the main window appears maximized only when it is ready, with a short fade-in, instead of a small or white window during the loading.
- Line change marks: after a save the marks of the saved changes stay visible, faded, until the next edit.
- Over 140 messages of the dialogs (Image Studio, Quick Notes, plugin manager, file trees, file monitor, configuration and more) are now translated in every language.
- Main window, menu and start split into smaller parts with their own tests: same features, fewer hidden dependencies.

### Fixed
- File editor: on files with Windows line ends, a space typed at the end of a line marked the next line as new and could add an empty line when saving.
- Line change marks: a change between two equal lines was shown as a new line, one line off.
- File search: in the file name only * and ? are wildcards now; dots, brackets and other symbols are matched as they are.
- "Replace spaces with tabs" no longer adds a line at the end of the text.
- Color picker: the HSB field slightly shifted the color (rounded values, and a decimal comma with some languages).
- The right part of the window title gathered extra spaces and failed with short titles.

## 0.9.102 - 2026-12-05
> The file editor shows what changed since the last save next to the line numbers, compares the text with the saved file in JMeld and formats code in every common language with one key

### New
- File editor: the line number column marks the lines changed since the last save: blue for modified lines, green for new lines, a red mark where lines were removed. It works on every text tab (not on encrypted files, viewers, tail mode and files over 8 MB) and runs in the background.
- File editor: "Compare with saved file" in the right click menu and in the toolbar opens JMeld with the file on disk and the text of the tab (shown when the Code Comparator plugin is installed).
- File editor: Format button in the toolbar and Ctrl+Shift+F format the selected lines, or the whole text, with one undo: JSON, XML and HTML, SQL and PL/SQL, Java, JavaScript, C, C#, CSS and the other languages with braces, Lua, Bash, Batch, Visual Basic and Delphi; Python, YAML and Markdown get a clean up of spaces and blank lines.
- A short startup sound, generated anew at every start (General Options > Startup sound, volume from the general volume). All the other sounds of the application were removed.

### Improved
- Main window, start and file editor rewritten in smaller, documented parts: same features, fewer threads (one autosave thread instead of two) and menu entries that never stay locked after an error.
- Dialogs: Esc and focus fixes are now active in every ScreepT dialog; information messages no longer show an error icon.
- Crypter: a whole folder is reported as failed when any of its files fails (before, only the last file counted); the specific reason of an error is kept and shown.
- Puppynoid: sounds no longer lag the game, and the sound setting no longer switches itself at every new level.

### Fixed
- File editor: "Close all" after a "Cancel" did not close anymore; with two panels the save question could save the tab in front and close the modified one, losing its changes.
- File editor: a failed opening could bind the file to the tab in front, so a later save wrote over the wrong file; the file icon never showed on the first tab; the tail mode eye was copied on every tab.
- File editor: "Save as" with overwrite refused showed an error instead of cancelling; the syntax preference was saved with the previous value.
- Configuration: "Save current configuration as default", when cancelled, still moved the configuration to the default file; reload and reset of the configuration went on after a read error; the default autosave interval was 5 milliseconds instead of 5 minutes; a configuration file with broken line ends could not be loaded.
- Crypter: names of files without extension got a final dot, and folders with a dot in their path got wrong names; legacy AES accepted an empty password and encrypted with a fixed key: an empty password is now refused when encrypting (old files still open).

## 0.9.101 - 2026-12-05
> LogSearch is up to 15 times faster, with a new regular expression engine and a Speed choice from Base to Ultra: 2 to 6 times faster than klogg on every search we measured

### New
- LogSearch: Speed combo in the header (Base, Balanced, Fast, Ultra) to choose how much of the PC a search uses; Ultra uses every thread, up to 128, for very big processors.
- Search in files: in Terminal mode the window has the maximize button in its title bar, and the terminal fills the screen.

### Improved
- LogSearch engine: text is found on the whole block read, 8 bytes at a time, and only the lines that contain it are checked; regular expressions without a fixed part run on a new engine that reads every byte once, and alternatives like ERROR|WARN look for each word. Measured on a 2 GB log: 4 to 5 GB/s for text (1.6 to 2.3 times faster than before), 2 to 5 GB/s for regular expressions (up to 15 times faster), 2 to 6 times faster than klogg; the results are the same as before.
- LogSearch: the threads are reused between searches and the reading buffers are limited to one eighth of the memory, so very big processors do not run out of memory.

### Fixed
- ScreepT froze when Search files by name (or a file opened from a search) started while the file editor was not loaded yet.

## 0.9.100 - 2026-12-04
> Search in files is faster than ripgrep on many files and on huge files, with a terminal mode inside the window, progress and Stop everywhere and speed statistics

### New
- Search in files: "Results in: Window | Terminal". Terminal opens the interactive shell of ScreepT inside the window (it grows, and shrinks back on Window) and runs the search there with screept-search; the shell stays open for the next searches (Up arrow changes the last one, Help shows every option).
- Search in files: progress bar and Stop also in the terminal; on a console screept-search shows a progress line at the bottom, and Ctrl+C prints what was found and the percentage reached.
- Search in files: speed statistics like LogSearch (average, median, best, worst, by type, terminal searches included) with an HTML report to share.
- Calculator: Compound Interest mode (Mode > Accessories) with four levels, chart, year by year table and sensitivity.

### Improved
- Search in files engine: a big file is split in parts searched by every thread at once, faster scanning and line counting, regular expressions run only on the lines that contain their fixed part. Measured on 2 GB: one huge file 1.4x faster than ripgrep from the command line; 120,000 small files 1.9x faster.
- Search in files: the progress goes by the data read (smooth also inside a big file); a stopped search says where it stopped ("Interrupted at 47% with ...").
- screept-search: help with sections and examples, --args-file, --no-progress, colours only on a real console, faster start.

### Fixed
- screept-search: huge files with very many matching lines could run out of memory and be left out without any error; now the results come out in pieces and every problem is reported (exit code 2).
- Speed statistics opened behind the Search in files window.
- Search files by name failed when the file editor was not loaded yet.
- Calculator: base and unit conversions with big numbers, decimals with a comma, dark text on the dark theme.

## 0.9.99 - 2026-11-28
> ScreepT is open source (Apache License 2.0), and Search in files runs from the command line at full speed

### New
- ScreepT is open source under the Apache License 2.0: you can use, study, modify and share it. The texts are in LICENSE.txt and NOTICE.txt in the ScreepT folder; the name and the logo stay with the author.
- Terms of use: at the first start of this version you accept the new "License and Terms of Use" (Help > License shows them again).
- Search in files from the command line: screept-search.bat (Linux and macOS: screept-search.sh) in the ScreepT folder searches with every core and no limit on the results, printing file:line:column:text; -i, -w, -e (regular expression), -g (file filter), -c, -l, --sort and --stats, see --help.
- Search in files: Run in terminal runs the same search from the command line in a terminal of ScreepT, with colours and the totals at the end; Enter runs it again.

### Improved
- The terminal can run a program in place of the shell, with its live output and colours.

## 0.9.98 - 2026-11-27
> Crypter: public keys, hide in a picture, Ultra mode and Argon2id everywhere

### New
- Crypter: "Ultra" mode. The password becomes the key with Argon2id (256 MB of memory, the modern standard) and the data is protected by two ciphers of different families, AES-256-GCM and ChaCha20-Poly1305, each with its own key.
- Crypter: ChaCha20-Poly1305 layer and Argon2id key derivation in Options... (Custom).
- Crypter: "Public keys" mode to share files without sharing a password. Keys... creates your key pair (the private key is kept in a file protected by your password) and keeps the public keys of the people you send files to; each of them opens the file with their own password.
- Crypter: hide the encrypted data in a picture ("Hide in a picture" and "Picture..." under the controls, remembered). The result is a normal looking PNG; without the password nobody can find the data. Decrypting the PNG recognises it by itself.
- File editor: text encryption uses the authenticated engine (Argon2id + AES-256-GCM): the whole password counts, wrong passwords and changes are detected, line breaks are kept, and the encrypted block can be pasted anywhere. Texts encrypted by older versions are still decrypted.

### Improved
- Crypter: two lines under the controls tell what Crypt and Decrypt need right now (files, password, key image, picture, keys), with what is still missing; for decryption they read the selected files, so they say which file needs the key image or your private key.
- Crypter: the Legacy modes only decrypt old files now (encrypting with them is refused, with the reason).
- Crypter: the Secure modes use Argon2id (64 MB) instead of PBKDF2: much harder to attack, and files open faster. Older files open as before.
- Crypter: passwords and keys are wiped from memory much more thoroughly (own SHA-2/HMAC/PBKDF2 with wipeable buffers, no more copies of the password left by the password fields).
- Password generator: suggests 20 characters; only the Legacy modes are limited to 16.

### Fixed
- Crypter: "Zip of encrypted files" now keeps empty folders.
- Crypter: a damaged folder archive (.dir.scpt) shows the real error and never leaves files behind.
- Crypter: on a new installation (no key image dictionary folder yet) an error was written to the log every second.

## 0.9.97 - 2026-11-27
> PDF viewer: edit mode (texts, images, pages), merge and extract

### New
- PDF viewer: "Edit" mode. Drag lines of text and images, change the text of a line, delete elements, add text and images, resize images.
- PDF viewer: rotate, reorder, delete and insert pages; "Extract..." writes the pages you choose in a new file; "Merge..." joins several PDF files.
- PDF viewer: Save, Undo and Redo of the file editor toolbar (and Ctrl+S, Ctrl+Z, Ctrl+Y) work on the PDF changes; a changed tab is marked and asks before closing.

### Improved
- PDF edit mode: while dragging, a grid appears and the element snaps to the edges and centers of the others and of the page (hold Alt to move freely).
- File editor: Save as and "Reload from disk" of the toolbar work on the PDF viewer too.
- File editor: "Reload from disk" and the start of ScreepT open each file with the viewer now associated to it in Graphic preferences.
- File tree: a PDF saved with another name, extracted or merged into a folder of the tree appears at once.
- File editor: every viewer tab shows the icon of its viewer (some showed the text file icon).
- PDF viewer: the pages seen last stay in memory (48 MB, or 20% of the maximum memory above 700 MB), so they are not lost when Java frees memory.
- PDF plugin: it now includes Apache PDFBox, needed by the editing functions. Update the plugin to use them.

## 0.9.96 - 2026-11-27
> Linux: full screen and immersive mode fixed, ScreepT opens maximized, and the launcher buttons turn the desktop integration on and off

### Improved
- Linux launcher: "Desktop icon", "Pin to panel" and "Add Open with" look pressed when they are already in place, and a second click removes them. Pinning to the panel alone no longer adds ScreepT to "Open with".

### Fixed
- Linux: with full screen or immersive mode the window disappeared and did not come back.
- Linux: ScreepT now opens maximized.

## 0.9.95 - 2026-11-27
> A smoother home page, desktop icon and Start menu or panel buttons in the launcher, and a better ScreepT on Linux

### New
- Launcher: "Desktop icon" and "Add to Start menu" (Windows) or "Pin to panel" (Linux: Cinnamon and GNOME; other desktops get the menu entry).
- Linux launcher: "Add Open with" puts ScreepT among the applications that open your files, and in the right click menu of Nemo.

### Improved
- Home page: each frame is composed in memory and drawn in one shot, at the full resolution of the screen.
- Linux: smoother animations (graphics pipeline chosen for them), monospaced font when Consolas is missing.
- ScreepT.sh shows a window while it downloads Java, and shows its errors also on KDE and macOS.

### Fixed
- Feo and Nano no longer make the screen flicker while they visit the home page.
- Linux: the interactive shell did not start because a library was missing.
- Linux and macOS: file names with special characters could be run as commands when ScreepT was started with them.

## 0.9.94 - 2026-11-27
> Change the encoding of a file from the footer, line endings that stay as they were, and fixes for the start on Linux

### New
- File editor: click the encoding in the footer, or right click > Encoding, to reopen the file with another encoding or to convert it (written when you save). The choice belongs to that tab, the encoding of the preferences does not change, and you are warned if the file would be read wrong the next time.
- Generic Options > Keep original line endings (on by default): every file is saved with the line endings it already has, and the default EOL is used only for new files.

### Improved
- The footer shows the line ending of the file in front, not the default one.

### Fixed
- Linux: the launcher no longer hangs while looking for the installed Java versions when there is more than one.
- Linux: fixed the generated start script (Java command, class path, folders with spaces); its output is kept in a ".out" file beside it.
- Linux: Java 8 installed from the distribution packages is recognised.
- Saving all files and "Save as" now apply the line ending and the encoding of the file, like a normal save.
- The list of encodings no longer repeats its entries.
- Crypter: the progress window could stay frozen on "Completed!" at the end of an operation.

## 0.9.93 - 2026-11-25
> Reorder Quick notes by drag and drop, the right encoding for every file, plugins that become the viewer of their files, and Markdown viewer 1.6 (find and replace, document check, colored code, emoji)

### New
- Quick notes: drag a note by the dots on its left to reorder it. The pointer changes, a copy of the note follows it and a bar shows where it would be dropped; the list scrolls by itself near the edges.
- File editor: each file is read with the encoding it really has (byte order mark, valid UTF-8, else Windows-1252) and saved with the same one, so accents stay right. It can be switched off in Graphic preferences > File editor, where the fixed encoding now lives.
- A plugin you download becomes the viewer of its file types (for example .md for the Markdown viewer) at the first start after the installation. The choices you made yourself are not touched.
- Plugins that need a newer ScreepT are recognised: the plugin manager warns and asks before installing them, and the automatic update check does not offer them but lists them, advising Help > Check for software updates.
- Markdown viewer plugin 1.6.0 (needs ScreepT 0.9.87 or newer): find and replace (also in the preview), document check (broken links, images and #anchors, headings, code fences, tables), colored code, GitHub alerts, clickable task boxes, front matter, emoji picker with search and recent ones, heading level combo, table sort and paste from a spreadsheet, image paste and copy as rich text.

### Improved
- Generic Options: the window no longer grows wider than the screen with long texts (Italian): check boxes in one column until there is room for more, and combo boxes and text fields have a maximum width.
- Encoding of the files moved from Generic Options to Graphic preferences > File editor, together with the new detection switch.

### Fixed
- Help > Check for software updates: the check could stay blocked after the progress window, without any answer and with the menu item disabled for good. Now it always answers and the item comes back.
- Editor: wrong upper and lower case after a full stop when a selection was active; first tab opened without its shortcuts.

## 0.9.92 - 2026-11-24
> Fast start with many tabs (only the tab in front is loaded, the others when shown) and full screen that really works for PDF, Markdown and LogSearch

### New
- Lazy tab loading: at start only the tab in front is read; the other tabs of the last session (text, logs, PDF, Markdown, images...) load when you first select them. Dozens of open files no longer slow down or weigh on the start. Option in Graphic preferences > File editor > Editing (on by default).

### Fixed
- Full screen of PDF and Markdown: [F11] did nothing (the key was never delivered) and the button was easy to miss. Now every viewer has its own full screen button and [F11] works while the viewer has the focus.

### Improved
- PDF viewer in a tab: only the PDF is shown (no text extraction area and buttons), the full screen button sits in the status bar next to the page counter and the PDF has its own scroll bar only.
- Images of a restored tab open in the viewer panel and no longer in the separate image window.
- PDF reader, Markdown viewer and LogSearch: full screen button in their own toolbar, both as a window and as a tab. The round X in the corner shows up when the mouse gets close, so it never covers the toolbar buttons.
- Markdown viewer plugin 1.5.0 (full screen); it needs ScreepT 0.9.92 or newer for this feature, older versions simply ignore the button.

## 0.9.91 - 2026-11-24
> Encrypted text tabs, full screen for PDF and Markdown, case conversions in the editor menu, stronger Crypter defaults and more than 1200 automated tests

### New
- File editor: files encrypted with the Crypter Secure modes (.scpt) open in a normal tab after asking the password; Save re-encrypts on the same file. New "Save encrypted..." button and a status bar above the text.
- PDF and Markdown viewers: full screen button and [F11]; [Esc] or the round X leaves it, on the monitor where the application is.
- Editor right click menu: shortcuts shown next to the commands, lowercase, sentence case, inverted case, camelCase, PascalCase, snake_case, kebab-case and CONSTANT_CASE.

### Improved
- Crypter: scrypt default raised to 2^17; the cost accepted from a file header is capped (PBKDF2 at 5 million rounds); folders (.dir.scpt) are extracted through a temporary folder, so an error does not leave partial files.
- Quick notes: hint for empty tags. File tree filter: bigger funnel icon.
- A very large automated test suite (functional tests of plugin manager, updater, FTP, assistant, calculators, Markdown, configuration) now guards the application.

### Fixed
- Unit converter: wrong factors for nanometer/micron, milligram/tonne, Kelvin offsets, square inch/square mile (negative result) and katha/bigha.
- Editor: text transformations applied to the selection only when one exists, the whole text otherwise.
- Update window: the progress dialog no longer blocks the download, and a missing graphics context no longer raises an error.

## 0.9.90 - 2026-11-22
> Menus open on hover, Crypter that follows the monitor, theme and font in both editor panels, Italian guide up to date, hardened Crypter and a large new test suite

### New
- The menus of the main menu bar (and the sub menus inside them, at any level) open as soon as the mouse is over them, without a click.

### Improved
- File editor: with two panels, the font (slider and font chooser) and the theme apply to both panels, not only to the active one.
- Crypter: the panel no longer has size limits tied to the first monitor, so it fills the window also when moved to a bigger screen.
- The Italian guide is aligned with the English one (Crypter Secure modes, Tools menu, Search in files, Quick notes, second panel, LogSearch).

### Fixed
- Crypter: a damaged or hostile file asking for a huge scrypt memory cost now gives a clear error instead of an out-of-memory crash; reading the profile of an empty input no longer fails with a null error.
- Crypter (legacy key image modes): the pixel sampling of the key image read outside the image for some sizes (for example 100x100 or 40x40) and made the operation fail; files already created are not affected.
- Crypter: cancelling the file chooser when adding a source file logged a spurious error.
- Several small corrections found by the new automated tests in text, file and conversion helpers, LogSearch, search in files, PSD reading and metadata cleaning.

## 0.9.89 - 2026-11-22
> Second panel in the file editor (drag a tab to the right), pinned tabs in their own row, viewer icons on tabs, Esc cancels the close question

### New
- File editor: drag a tab onto the right part of the text and it opens in a second panel beside the first one; the area where it would land lights up while you drag, the move cursor shows during the drag and Esc cancels it. With two panels, drag a tab onto the other one to move it. Toolbar, shortcuts, file tree and mouse wheel follow the panel you click, and at the next start both panels come back with their own files.
- File editor: pinned tabs have their own row above the other tabs, with the same pin, menu, drag and mouse wheel as the tabs; the Various menu is now called Tools.
- Tabs of viewers (image studio, LogSearch, HTML, Markdown, PDF) show the icon of their viewer.

### Improved
- Escape or the X on the "save the changes?" question now cancels it (before it closed the tab without saving).

### Fixed
- The cross cursor of the rectangular selection and the scroll mode could stay active after releasing Alt or the scroll keys (also after leaving the window with Alt+Tab).

## 0.9.88 - 2026-11-20
> Crypter with authenticated AES-256/128-GCM, combinable layers and key image as second key; faster spell checker with language menu

### New
- Crypter: Secure modes (AES-256-GCM, AES-128-GCM, Maximum, Secure + key image, Custom). Wrong passwords, damaged or modified files are always detected, the whole password counts and decryption recognises the algorithms by itself.
- Crypter: combinable layers (AES-128, AES-256, StegaCREEPT key image, Shuffle) and key derivation PBKDF2-SHA256/512 or scrypt, from the Options... button. A line under the controls shows how the choice protects the data and the password strength.
- Crypter: folders become one encrypted archive by default (names hidden too); file by file and zip of encrypted files are available. Decrypting also opens zips.
- Spell checker: language menu when it is turned on (any word list in the SpellChecker folder).

### Improved
- Spell checker: dictionaries load in the background and checking follows the visible text while you scroll, also in big files.
- Crypter: the instructions are a rendered page in the selected language (tab Guide); the choice made in the last encryption is remembered; Options... starts from the selected mode.
- Launcher: in the start options the Java selection (label, list and Get Java button) is one line above the Java details, which now use the whole width of the window.

### Fixed
- Crypter: the options bar was squeezed and unreadable; it now adapts to the window.
- Key images added to the vault from the generator now appear immediately in the Crypter tree.
- Legacy AES decryption with shuffle off returned 16 extra bytes at the start of every block of the file.

## 0.9.87 - 2026-11-20
> Plugins can open as tabs of the file editor (PDF viewer, Markdown viewer), tabs come back as they were at the next start, pin a tab with Alt+Shift+J, quick notes you can move and resize, faster searches with filters and regular expressions

### New
- Plugins in panel mode: a plugin can also work as a tab of the file editor. The PDF viewer and the Markdown viewer plugin (1.3.0) are listed in Graphic preferences > File editor > Viewers, where you can choose them as the viewer of an extension (for example .md or .pdf), and in "Open with". Plugins installed while ScreepT runs show up too.
- Tabs that host a viewer (images, LogSearch, HTML, plugins) are reopened as viewer tabs at the next start, not in a separate window.
- Pin or unpin the current tab with Alt+Shift+J (also in the tab menu).
- Shift+click on a tab closes it, like its close button.
- HTML tab: View source / View page switch.
- Quick notes: drag the title to move the panel, drag its left or right edge to change the width. Width and distance from the right edge are remembered.

### Improved
- Search in files with file filters is up to 7 times faster on big folders (38,000 files: 13 s to 1.8 s), and regular expressions that contain a fixed text are up to 14 times faster (37 s to 2.7 s on the same folder).
- Search in files: no "N results found" popup at the end, the results window comes to the front by itself (a message only appears when the results were cut). Cancelling a search shows no popup either.
- File editor toolbar: while a tab with a viewer is selected, the functions that work on text (search, replace, Base64, undo, font...) are disabled, and they come back on text tabs.
- Changing the text size changes every open tab at once, so the text no longer resizes when you switch tab.
- The code map and the clipboard panel open at a fixed width from the right edge, they keep it when the window or the file tree change size, and they no longer jump when you switch tab.
- "ScreepT has been updated" is shown once per version (it came back at every start when the preferences could not be saved), never at the very first start and never over another dialog. The welcome question keeps the focus while the application finishes loading.

## 0.9.86 - 2026-11-20
> Search in files is much faster, with a speed selector, a results filter and lazy highlights; LogSearch can search only on demand; the interactive shell no longer glitches

### New
- Search in files: Speed combo (Gentle, Balanced, Fast, Maximum). The presets scale with the cores of the PC and the choice is remembered.
- Search in files: a filter bar on the results (Ignore case, Whole word, Wildcard) with the count of lines and files.
- Search in files: the files of the results open by themselves while you scroll and close when they go out of view; the ones opened or closed by hand stay as they are. Matches are highlighted.
- Opacity slider (35% to 100%) in Search in files, Find and Replace.
- LogSearch: "Search while typing" check box. When it is off, the search starts with the Search button or Enter; on a file over 5 GB a message offers to turn it off.
- LogSearch: the date filter accepts a time too (dd/MM/yyyy hh:mm:ss.fff).
- File editor toolbar: the eye follows the file as it grows, on or off for the current tab (it was in the Tools menu).

### Improved
- Search in files is several times faster: it reads big blocks with several threads, looks for the rarest bytes of the text first, decodes only the lines that match and skips binary files quickly. On a 2 GB set of files a search takes about 0.3 s (measured on the author's PC, files in the system cache).
- LogSearch: the map on the right is computed in the background; the status bar shrinks with the window and the file details are more compact.
- Interactive shell: the Interactive switch and the magnifier stay side by side on the left of the header.

### Fixed
- Interactive shell: switching Interactive on and off several times corrupted the panel (the terminal was left empty). It now works every time.
- Search in files: the X of the progress bar could freeze the search; the progress is updated at most every 200 ms and a single message follows a stop.
- Search in files: the dialog could be cut off at the edges of its window.

## 0.9.85 - 2026-11-18
> Quick notes with tags, workspaces and export; the file tree filter and the notes search are pop-up bars with wildcards; the recent workspaces are one click away in the file tree

### New
- Quick notes: the + next to the tag row creates tags before any note uses them; they stay in the workspace. The tags of a note are chips on its row: hover one to see Remove, click it to remove the tag. The # opens a combo right under the tags with the existing ones: picking one adds it. A note with many tags shows them one per line when you press +N.
- Quick notes: tags on every note. The # button that appears on hover edits them (comma separated, shown under the note). The search finds the tags too.
- Quick notes: workspaces, separate lists of notes, each one in its own file. Choose one from the combo at the top of the drawer; create, rename or delete them from the menu. A deleted workspace is not erased: its file is moved to the QuickNotes/deleted folder.
- Quick notes: export the notes of a workspace to a Markdown file, and import a file as a new workspace. The import that replaces the current notes is still there.
- File tree filter rules: a "Filters on" switch turns all the rules off and on without losing them, and "Select all" enables or disables every rule at once.
- Interactive terminal: in interactive mode the toolbar and the Live cmd row go away, and the terminal takes the space. The Interactive switch, the search and the pin stay in the header, in their usual place.
- File tree: the filter is a pop-up bar, opened with the magnifier in the tree toolbar. Closing it (or Esc with the field empty) clears the filter too.
- File tree filter: wildcards. * is any text and ? is one character; a text with them must match the whole file name (*.pdf, test?.txt).
- Quick notes: the search is a pop-up bar, opened with Ctrl+F or the magnifier in the header; Esc clears it and then closes it. Wildcards work in the text and in the tags.
- File tree toolbar: the down arrow lists the last workspaces. Picking one loads its folder, unless it is the one already loaded; a folder that no longer exists is removed from the list.
- Quick notes: the tag row under the header never wraps. Click tags to filter by several at once: a note with any of the chosen tags is shown. The row keeps every tag that fits, side by side and adapting to the width, and the arrow at the end opens the full list with the counts and a Clear filter. With many tags the row shows as many as fit, and the tags of a note are cut with an ellipsis (the full list is in the tooltip).
- Quick notes: To do and Done check boxes next to the search show or hide open and completed notes, independently of each other and of the search.
- Quick notes: deleting a note shows Undo in the footer for six seconds, and puts the note back where it was, even after a workspace switch.
- Quick notes: Clear completed notes... in the menu removes the completed notes of the workspace, after a confirmation.
- LogSearch: the status bar shows the speed and time of the last search with a gauge icon (green, blue, orange or red by speed), and the average speed and time of the searches of the same type. Click it for the last 100 searches (duration, bytes scanned, speed, lines, matches), grouped by type of search (text, several terms, regex, with match case and whole word), average, median, best and worst speed per type, a chart and the computer they ran on (CPU, memory, Java, disk); the tables fit their content and scroll sideways if the window is narrow; Reset forgets them and Export report saves a self-contained web page to share. It holds only timings and system data, never the searched text or file names.
- Clipboard panel (Alt+A and the Clipboard tool): same look as the rest of the app, in light and dark themes. Rename and delete clipboards (the main one stays), copy the selection or all the text, paste the system clipboard, empty it, and see characters, words and lines. A badge says Saved or Unsaved.

### Improved
- LogSearch is about twice as fast on big files: the file is read by several threads at once and the text search skips faster along each line. On a 2 GB log (22 million lines) a search takes about 0.65 s instead of 1.2 s, and the index is built in about 0.6 s instead of 1.5 s (measured on the author's PC, file in the system cache; a cold disk is limited by the disk itself). Matches, line numbers and the index are identical to before.
- Clipboard panel: changes are saved by themselves a moment after you stop typing, when you switch clipboard, when the panel is hidden and when the text loses the focus; the "saved!" pop-up is gone. The list updates when you open it, and a clipboard changed outside ScreepT is reloaded when there is nothing unsaved.
- Launcher, Customize parameters: a long JVM name in the combo is cut after its first 15 characters with "...", and the end of the name fills the rest of the space (the whole name when it fits). The window fits all its content, the JVM info wraps instead of running off, and the window is no longer resizable (no maximize).
- File tree filter: the funnel button is faded while the rules are switched off.
- Open with: only the editors that can open the selected files are listed. The text editor is offered only for text files (no binary bytes), and an HTML or image viewer only for the files it can show.
- Open in a window: LogSearch is listed only for text files.

### Fixed
- Text editor: Shift + click selects from the caret to the mouse also after a selection made with the keyboard (Shift + arrows, Ctrl + Shift + arrows). It used to select from a point left over from the last mouse click.

## 0.9.84 - 2026-11-18
> A file tree filter that answers while you type, a Key Image Vault with previews and links, a password strength checker, and a safer Configuration Manager

### New
- Key Image Vault (formerly Key Dictionary): the window and the menu use the new name. Select a key to see its thumbnail and details, and use the Delete button to remove the selected key images after confirmation.
- Key Image Generator and Key Image Vault: a link at the top right opens the other window.
- Key Image Generator: a Stop button stops the generation. No image is produced, as if it had never been generated.
- Password generator: seven strength levels, from "Hacker's birthday gift" to "Now even FBI can't hack you :)". Every password is judged, including the ones derived from a word, with its estimated bits and the tips to make it stronger.
- Password generator: a "Password strength" field checks any password while you type, with a meter and what is missing to reach the next level.
- Configuration Manager: the configuration in use is the first entry of the list, even when it is outside the INI_FILES folder.
- Configuration Manager: before loading another configuration, ScreepT asks whether to save the unsaved changes.
- Configuration Manager: tooltips on the actions.
- File tree filter: the funnel button opens the filter rules. Folders and files to skip (by default .git, .svn, .hg, node_modules, .idea, .gradle, __pycache__ and target), each with a name or wildcard (*.java, TEST*.rar...), the kind it applies to (folder, file, symbolic link, any) and an on/off switch. Add, remove or restore the defaults; the rules are saved.

### Improved
- Password generator, Key Image Generator, Key Image Vault and Configuration Manager use the look of the other tool windows: readable in light and dark themes and with bigger fonts, and the windows fit their content.
- Key Image Vault refreshes by itself when the files in its folder change.
- Key Image Generator: the preview keeps the proportions of the image and fits its card.
- Configuration Manager: the configuration text is read-only, since the changes typed there were never saved.
- File tree filter: the names under the folder are read once in the background into a compact index, and then every letter you type searches memory (a few milliseconds, also with hundreds of thousands of files; a longer text refines the previous result). The question about folders over 5000 elements and the refusal over 200000 are gone. The index is refreshed in the background when the tree is reloaded and released after five minutes without filtering.
- File tree filter: only the folders that lead to the matches are opened, and the result is prepared in the background, so the tree no longer freezes on big results. Changing tab or folder while filtering never shows the result of the previous one.
- Memory card of the menu bar: labels in bold and values in plain text, and the entries now add up to the total shown (heap reserved, JVM internals, thread stacks, direct buffers, and the native code and libraries calculated by difference).
- Launcher settings: a Profile combo (Light, Medium, Fast) sets the initial memory and the garbage collector at once; the Garbage collector combo shows what each one means and how much memory it costs. Choosing a value by hand turns the profile into Custom. Saved in the launcher ini
- Launcher: the default thread stack is 6 MB, the default initial memory is 128 MB (lower than before) and the default garbage collector is G1. Installed launchers get the stack and memory values once after the update (lower values are kept); the collector follows the default unless one was chosen in the launcher

### Fixed
- Key Image Generator: the window could freeze at 100% after generating a key (deadlock with the progress dialog). The progress is now shown in the window.
- Key Image Generator: after 11 saved keys the recent list raised an error even though the file was saved.
- Key Image Generator and Key Image Vault: cancelling a file dialog showed an error popup.
- Password generator: random passwords come from a cryptographically strong source.
- Configuration Manager: Export changed the configuration in memory, so a later Save could write default values to disk.
- Configuration Manager: the configuration in use cannot be deleted from the list.
- Launcher: the loading screen was updated from a background thread, which the interface library reports as a warning at every start: now it is updated on the interface thread
- Launcher: an ini without the stack size produced an invalid "-Xssnullm" argument: now it falls back to the default
- File Editor cleanup (broom in the top right corner): an empty untitled tab no longer stops the cleanup, and when the editor is kept because of unsaved work the message says so

## 0.9.83 - 2026-11-17
> A new File editor toolbar: one tidy row of icons that scrolls when the window is small, and new text tools

### New
- File editor toolbar: the two crowded rows of buttons are now a single row of groups (File, Edit, Find, Text, Panels, Current file, then Tools and View), separated by thin lines. When the window is too narrow the toolbar scrolls sideways: use the thin bar under the buttons or the mouse wheel over the toolbar. The language and theme boxes stay on the right.
- File editor toolbar: all the icons were redrawn in the same line style (sharp at every interface size, they follow hover, pressed, selected and disabled states). The buttons no longer take the keyboard focus away from the text.
- Text menu of the toolbar: sort lines A-Z / Z-A, remove duplicate lines, remove empty lines, trim spaces at the end of the lines, UPPERCASE / lowercase / Title Case. They work on the selection or, when nothing is selected, on the whole text, and can be undone.
- Tools menu of the toolbar: calculator, color sampler, image to text (OCR), PDF to text, read aloud, follow file (tail), encrypted workspace and open in ScreepT, now with their name next to the icon.
- View menu of the toolbar: word wrap, show spaces and tabs, show line ends, show the tab grid, tab size (2, 3, 4, 6, 8) and zoom in / out / reset.
- New button "Copy path" in the toolbar: copies the full path of the current file.

### Improved
- File editor toolbar: the panel buttons (file tree, map, clipboard, console, quick notes, spell checker) show clearly when they are on. Remove spaces, remove content, replace escape sequences and clear text moved to the Text menu; their shortcuts do not change.

## 0.9.82 - 2026-11-17
> Tabs you can pin and move, the hosts file with its own colors, and the real memory of ScreepT in the menu bar

### New
- File editor tabs: right click a tab > Pin tab, or [Ctrl+click] on the tab ([Cmd+click] on macOS). A pinned tab goes to the left, after the other pinned ones, and shows a pin instead of the close button; click the pin, [Ctrl+click] again or right click > Unpin tab to release it. Pinned tabs are remembered: at the next start they are reopened and pinned again. Closing a pinned tab with [Ctrl+W] still works.
- File editor tabs: drag a tab with the mouse to move it before or after the others (a line shows where it will be dropped). Pinned tabs move only among the pinned ones, the others among the not pinned.

### Improved
- File editor: files without extension that are well known by name, like the hosts file and Dockerfile, are recognized: they open with their own syntax coloring and without the "type of file not supported" question.
- Memory in the menu bar: the label shows the total memory used by ScreepT (the working set, the RAM really used, as in the Task Manager) instead of the Java heap only; rest the mouse on the ScreepT part (not on the PC part) to open a card with where it goes: heap (used, reserved, maximum), non-heap with metaspace and code cache, thread stacks and direct buffers. The card updates every second, takes the focus when the mouse enters it (scroll with the wheel, resize from the edges) and closes with Esc, a click outside it or when the mouse leaves.

### Fixed
- System information window: on PCs where the Windows performance counters are broken (error 0xC0000BBD) it stayed on "Loading..." forever. Now it opens, the processor data show as not available, and if the window cannot be opened an error message is shown.
- PDF viewer: opening it from the menu without a selected file (for example from a new tab) raised an error. Now the empty viewer opens.
- File editor: closing the first tab deleted the backup copy of the tab that became the first instead of the closed one.

## 0.9.81 - 2026-11-17
> A quicker and cleaner File editor: slimmer tabs, a filter for the file tree and a calendar where the year can be typed

### New
- Easter egg leaderboard: Snake, Puppynoid, Bug Squasher, Cipher Breaker, Code Typist and Shortcut Trivia save the score at the end of every run, and the ten best of each game are kept on this installation (nothing is sent anywhere). The "Leaderboard" entry on the top right of every game window opens it, with a list of the games and a button to clear one of them. Only the games you have already played (or the one you are in) show their name: the others stay "???" until you find them. Records saved by older versions are kept.
- Puppynoid: 25 levels (they were 4) with a measured, growing difficulty: faster ball, narrower paddle, fewer bonuses, more bricks and bricks that need up to 5 hits (blue and purple). From level 2 a level never starts with your last life. The level counter shows "Level 7/25".
- File tree: filter bar above the tree. Type part of a name and only the matching files and the folders that lead to them stay (case insensitive); the x button or Esc clears it and the folders open as they were. On very big folders (over 5000 elements) it asks before going on, because it can take long.
- Calendar of the date fields (LogSearch): click the year to type it, no more months to scroll by hand.

### Improved
- File properties window, redesigned: it opens at once and fills in while it reads. Type, MIME, owner, attributes and volume space; image size without decoding the image; for text files encoding, lines and line endings; for folders number of files and total size; checksums MD5, SHA-1, SHA-256 and CRC-32 in a single pass with progress and a Stop button (files over 256 MB wait for Calculate); paste a hash in Compare to check the file. It follows the look and feel in use.
- File editor tabs: flatter and more compact, with an accent bar on the selected one, a thin divider between the others and colors taken from the look and feel (light or dark). The custom icons are the same.
- File tree: much faster. Folders are read once instead of on every paint, icons are no longer loaded from disk for each row, and switching tab no longer rebuilds the tree when nothing changed on disk. Folders are now listed before files.
- The last "Text-Editor" texts are now "File Editor".
- Guide, index: the "Index" button on the top left shows or hides the index with a sliding animation (the choice is remembered). The index is no longer a floating panel over the text: it opens at the side and the text stays next to it, on a narrow window it covers the text until closed.
- Guide: updated for the File editor (file tree filter, tabs, calendar), and ready for more languages: when a translated ReadMe_<code>.html is present, the guide opens in the language of the application and shows a language selector.
- System information window, redesigned: live CPU, memory and ScreepT usage with history graphs and a bar for every logical core, system and Java, processor, motherboard, battery, network speed, disks with read and write speed, volumes with free space and monitors and graphics cards (name, driver, video memory; on NVIDIA also load, memory, temperature and power with "Live NVIDIA data", off by default because on laptops it can keep the GPU awake). It is written for Windows, Linux and macOS too (lspci and system_profiler for the graphics cards, pseudo volumes hidden): only Windows was tried. The "Copy report" button copies every value as text, "Pause" stops the refresh, "Always on top" can be turned off. It fits its content (scroll bars when the screen is not enough), follows the theme and the language, and the refresh no longer touches the window from a background thread.
- Every window, plugins included, now opens on the monitor of the main window.

### Fixed
- PDF reader window: it opens sized to its content (toolbar and buttons were cut on the right) and grows up to the monitor limit, with scroll bars only when the screen is too small.
- PDF viewer on Java 19 and 21: text and part of the page content were not drawn (a Java 19 change broke the bundled ICEpdf reader). Fixed with a small compatible patch, checked rendering on Java 8, 17, 19 and 21; Java 8 and older versions work as before.
- System information (hardware plugin) works again on Java 17, 19 and 21: an old limit disabled it above Java 9 even if it runs fine (checked on Java 8, 17, 19 and 21). The limit is now the supported range, also for installations updated from old versions.

## 0.9.80 - 2026-11-16
> A faster and smarter LogSearch (monitor, date filter, more log formats), Image Studio full screen, "Open with" in the file tree, update all plugins at once, and the Text editor is now the File editor

### New
- LogSearch date filter: from / to (both optional, both days included), typed as dd/MM/yyyy or picked from a small calendar in your language. It appears when the lines have a date in one of the usual formats (ISO, dd/MM/yyyy, Apache / nginx, syslog, java.util.logging, Unix time, JSON). A date typed or picked turns it on; the check box turns it off without clearing the dates and the cross removes them. Finding the limits reads a few blocks, so it is instant on huge files.
- File tree: right click on a file > Open in a window: opens it in LogSearch, in the Image Studio window (images) or in the File Hash checker, the tools of the Various menu that read a file; only the ones that can read that type of file are listed.
- LogSearch monitor (on by default): the file is watched, and what other programs write to it (new lines, a log that keeps growing) appears by itself in the lines and in the search results, following the end when the view was at the end; a file that is rewritten or replaced (log rotation) is indexed again. With the monitor off a warning tells that the file changed on disk and the Refresh button reads it again. The file is no longer kept open, so other programs can rotate, rename or delete it while it is shown.
- Image Studio full screen (button or F11, in the window and in the tab): the image fills the screen with zoom (wheel, drag to move) and a menu at the top center with zoom, fit, 100% and rotation (view only). The menu hides 5 seconds after the mouse left it and comes back when the mouse passes over its place; the pin keeps it always visible, and the X at the top right (or Esc) is always there to exit.
- File tree: right click on a file > Open with: opens it once in the file editor or in an integrated viewer (image studio, LogSearch, HTML...), the default viewer of the type is marked and the associations do not change.
- Plugins > Update all plugins: looks for newer versions of the installed plugins and prepares all their updates in one go (installed at the next start, with the offer to restart).
- Auto-check plugin updates (General Options, on by default): at startup ScreepT checks the installed plugins like it does for the software. Both update questions now explain where to turn the check off and have a "Don't show this again" box that turns it off.
- Search in files: opacity slider (from 20% to 100%) and the window always stays above every other window.
- Markdown Viewer plugin 1.2.0 (update it from Install plugins): Enter continues lists, task lists and quotes and an empty item ends the list; Tab / Shift+Tab indent list items and number them again; Backspace after a marker goes up one level; Ctrl+B / Ctrl+I / Alt+S / Ctrl+M toggle bold, italic, strikethrough and math on the selection or the word at the caret; Ctrl+Shift+] / [ heading level; Alt+C task boxes; Shift+Alt+F table formatter (alignment kept); Ctrl+Shift+T table of contents between <!-- TOC --> markers, updated on every save (<!-- omit in toc --> leaves a heading out, GitHub anchors with -1, -2 for duplicates); suggestions of headings and files after "](#" and "]("; a url pasted on a selection makes a link; $math$ and $$blocks$$ in the preview; HTML export with images embedded, links fixed and formulas rendered by KaTeX; F1 lists every shortcut.

### Improved
- LogSearch recognizes the levels of more log systems: Serilog [INF] [WRN] [ERR], .NET fail: / warn:, glog, Android logcat, java.util.logging FINE / FINER / FINEST, syslog NOTICE / ALERT / EMERG, JSON "level". Indexing speed is unchanged.
- LogSearch header is more compact: name, path, warnings and controls on one line, file details in the status bar, level and date filters on one line under the search.
- LogSearch in a file editor tab (.log files, or the extensions chosen in Graphic preferences > File editor > Viewers) is bound to its file: no Open file button and dropping another file does not replace it; the window opened from Various > LogSearch keeps both.
- "Text editor" is now "File editor" everywhere: menus, window titles, options, guide and all languages.
- Interface texts use stable ids shared by every language pack (English is a pack like the others): Crypter, Batch, Metadata cleaner, Hardware info, Key generator, Configuration manager, Plugin manager, LogSearch, launcher, memory dialog, network info, file search and the exit dialog are translated; the launcher also speaks the language chosen in ScreepT.
- Every window opens 10% bigger than its content, so longer texts of other languages do not overlap; Network info is bigger too and scrolls when it does not fit.
- Color picker redesigned: rounded look, big sample with its HEX code, one click copy of every format, contrast of white and black text, recent colors of the session; it now always stays on top of every window, pinned or not.

### Fixed
- Image Studio opened from "Edit in Image Studio" now always comes in front: it is above everything for the first 2 seconds, then it is a normal window again. The question "Keep tab / Close tab" is gone: the tab stays open.
- File editor: with the focus on the file tree, Enter now opens the selected file also when it was chosen with the arrow keys, and after the tab opens the focus comes back to the tree on the same node.
- Search in files and Find / Replace did not open in languages other than English.
- Hash checker: long hashes (SHA-512) no longer widen the window and hide the copy buttons; the full value is in the tooltip.

## 0.9.79 - 2026-11-15
> The whole application speaks 7 languages, a new Theme Editor, live crop in Image Studio, a much faster LogSearch and a clearer text editor footer

### New
- Languages: English, Italian, Spanish, French, German, Portuguese and Chinese (Simplified). New world icon in the top bar (between the cleanup and the pin): choose the language and the whole interface changes at once; it is also remembered in General Options. The packs are embedded in the application (about 50 KB); a text that is not translated yet stays in English.
- Theme Editor, completely redesigned: searchable list of 60+ elements in groups (editor, highlights, gutter and folding, options, embedded languages, syntax tokens), color chips (click to change, right click to copy / paste a hex color or remove it), bold / italic, click on the code of the preview to jump to its element, unsaved changes marker, Ctrl+S, default themes can be edited too (Save as keeps your version).
- Image Studio, Crop: with the Crop section open the whole image is shown with the crop on it; drag the corners, the sides or the whole rectangle (thirds and size shown) and the sliders follow in real time.
- Search files by name: the files of the folder are read once in the background and kept for 5 minutes, so typing is instant; names are matched ignoring case, with * and ? wildcards, and the ones that start with the text come first.
- Quick notes backup: the new menu button of the drawer saves or updates a backup of all the notes in a folder you choose, and imports them back from a backup file; before replacing the current notes it warns you and offers to back them up first.
- Text editor footer: the information is grouped in blocks on one row (file, text, caret, selection), names are darker than values, and it shows the size of the file on disk in readable units (KB, MB, GB).
- LogSearch opened from the Various menu now starts empty: the Open file... button at the top chooses the file, and once loaded the header shows its details (path, size, modified and created dates, lines, read-only). There is only one LogSearch window and one file at a time; opening a file from the text editor still loads it directly.

### Improved
- LogSearch is much faster: a 2 GB log (24 million lines) is indexed in about 1.5 seconds and a search takes about 1.5 seconds, plain text and regular expressions alike (they used to take 10 to 35 seconds). The file is read in big pieces by several threads, text searches run directly on the bytes, regular expressions look for their fixed parts first, and memory no longer grows with the number of matches.
- Switching text editor tab is immediate: theme, options, folding and file checks run when you stop switching. A new tab or a file opened in a new tab already has the theme of the editor (no more white flash).
- "Show Tabs" explains what it does and now really draws the tab guide lines.
- The tab size field is wider.

### Fixed
- Configuration manager: the text of the buttons is always fully visible, whatever the font and the interface size.
- Copy and cut in the text editor no longer scroll to the line and no longer leave characters selected after a cut.
- The dark / light switch button of the text editor (Ctrl+B) is removed.

## 0.9.78 - 2026-11-12
> Image Studio goes pro (54 filters, crop, metadata cleaning, PSD and Camera Raw import), launcher settings from the app, 1.5 GB default memory

### New
- Image Studio filters: 54 in all, in six groups (Color, Looks, Tone, Detail, Art, Wild). New: Noir, Vivid, Cyanotype, Dusk, Infrared, Lomo, Bleach, Golden hour, Night, Film, Cross, Cinematic, Matte, Glow, Soft focus, Film grain, Sharpen +, Clarity, HDR, Denoise, Sketch, Cartoon, Oil paint, Solarize, Glitch. Each filter is a card with a preview of the filter applied to your own image.
- Image Studio: a "Strength" slider lowers the effect of the filters (0 to 100%, the rest is the image before them).
- Image Studio, Crop: cut the sides in percent and/or take the biggest centered area with a ratio (1:1, 4:3, 3:2, 16:9, 5:4, 4:5, 9:16, 2:1), with the resulting size shown.
- Image Studio, Adjustments: exposure, shadows, highlights, vibrance and tint; "Auto enhance" button.
- Image Studio, Effects: sharpness (unsharp mask), blur with radius, vignette and film grain with an amount each.
- Image Studio, Rotate & flip: fine "Straighten" of -45 to 45 degrees that enlarges the image just enough to leave no empty corner.
- Image Studio, Border & text (Nerd): frame with color, rounded corners, and a text watermark (position, size, opacity, color).
- Image Studio, Resize: quick sizes (Full HD, 4K, square, story, icons...).
- Image Studio: "Before" button (key B) shows the image without the pending edits. All the new options are saved in the presets and used by Batch.
- The viewer in the editor tab asks, after "Edit in Image Studio", whether to close the tab (default: keep it).
- Image Studio, metadata: remove EXIF, GPS location, XMP, IPTC, comments, thumbnails and data hidden after the image end from JPEG, PNG, WebP and GIF without re-encoding (no quality loss; the color profile and the orientation can be kept, or only the location removed). From the Metadata button of any image (save a clean copy, or clean the file itself after a confirmation) and from the new "Clean metadata..." tool of the Image Studio window: files and folders (with sub-folders and filters) by buttons or drag and drop, clean copies in a folder (default, with the folder structure and a name pattern) or replacing the originals (never the default, with confirmation and optional backup), keep the file date, progress, cancel and a result for each file.
- Image Studio, import: Camera Raw / Lightroom presets (.xmp, .lrtemplate) are translated to Image Studio settings (exposure, contrast, highlights, shadows, whites, blacks, saturation, vibrance, temperature, tint, clarity, sharpening, vignette, grain, black and white, crop, straighten); what has no equivalent (curves, HSL, masks, lens corrections) is listed in a report. Available in the Presets section and in the Batch window; the accepted types are shown as hint.
- Image Studio, Photoshop files: .psd (and .psb) open in the viewer, the editor tab and the Batch (merged picture, small preview when the merged picture is missing, or a clear "not supported" message for 32 bit files, damaged files or files too big for the memory), with their information in Metadata and a button to read the Camera Raw settings stored inside.
- The image viewer is associated also to .jfif, .jpe, .dib, .tif, .tiff, .psd and .psb.
- Batch: click an image of the list to preview the settings on it (the built-in sample is used when the list is empty), the first image added is shown, the list no longer overflows the sample panel, and "Import settings..." applies a Camera Raw / Lightroom preset to the whole batch.
- New pencil icon next to the memory shown in the menu bar: change the maximum memory of ScreepT between the minimum set in the launcher and what the PC can give now; it is saved in the launcher settings and asks whether to restart now.

### Improved
- The default maximum memory of ScreepT is now 1.5 GB (it was 400 MB). At the first start after this update the launcher sets it once to 1.5 GB, or to the most the PC can give (80% of its memory) if that is less; a marker in the launcher settings makes sure later updates never reset it, so a value you choose afterwards (also with the new pencil in the menu bar) is kept.
- Text editor file tree: it now shows its levels (a thin guide line runs along the children of each folder, the one of the folder that holds the selected row is lit), full row highlight on selection and hover, a wider indentation, and soft colors taken from the theme (its accent, tuned for the tree background) so every theme, light or dark, reads well; the rows of the level that holds the selection are barely tinted.
- Feo and Nano on the home page never go over the text of the prompt or of the console: they stay beside it, and now and then one walks up, touches it with a paw and goes away. They also have new moves that happen at random: rolling, backflips, naps with a stretch when they wake up, zoomies, spinning, sitting.
- Image Studio: 12 wild filters (Rainbow, Acid, Neon edges, Thermal, Pop art, Kaleido, Swirl, Ripple, Bulge, Melt, Mirror, Dream), 54 filters in all, in a new "Wild" group; a Metadata section in the side panel with the same tools as the header (see, save a clean copy, remove, cleaning tool); "Edit in Image Studio" brings the window to the front.
- Windows now fit their content and have vertical and horizontal scroll bars when the content does not fit the screen (Clean metadata, Batch, memory); in the Batch window the border between the file list and the preview can be dragged and the two never overlap.
- Launcher: "Hide launcher at start" is now also in the launcher window. If it was off when the launcher opened and you turn it on and press Start, it asks for confirmation and explains how to bring the launcher back (Preferences > Launcher Settings, Preferences > General Options, or Help > Restart).
- New menu entry Preferences > Launcher Settings: opens the launcher in "settings only" mode, with the same options but no Start button (it only changes the settings, applied from the next start), so the launch options can be changed without leaving ScreepT.
- Loading window: only Nano plays, and keeps moving while the application loads (the animation no longer runs on the thread that is busy loading).
- Images opened in a text editor tab are now a read-only viewer (zoom, pan, details, histogram, view options, copy) with an "Edit in Image Studio" button. The full tool (edits, filters, resize, export, batch) is the Image Studio window.
- Image Studio side panel redesigned: one section open at a time so everything fits without scroll bars, a badge on each header with what is set inside (format, resized size, adjustments, filters, rotation), compact sliders with the value on the same row, a full width Export button and Apply / Undo / Revert that turn on only when they have something to do.
- Image Studio adapts to the window: nothing slips under the right edge, the toolbar gives way to the window size, the canvas shrinks freely.
- Image Studio starts in Nerd mode (complete): all the extra tools above are in the window only, never in the editor tab.

## 0.9.77 - 2026-11-08
> Animated guide header, quicker cats

### Improved
- User Guide: the two static logos at the top are replaced by an animated header in the ScreepT style (teal pixel rain, a light sweeping over the title, blinking cursor, typed tagline), in dark and light theme.
- The cats visit the home page after 10 seconds of quiet (it was 30).

## 0.9.76 - 2026-11-08
> Launcher Java list with details, ScreepT Dark in the editor

### New
- Launcher > Customize: the list of installed Javas shows readable names ("jdk Oracle 21 Java SE", with a progressive number when the same name appears more than once) and, under the list, a box with the path, version, vendor, type (JDK or JRE), architecture, the launch parameters in use, compatibility with ScreepT and links to the documentation.
- Pixel art cats (Feo and Nano) play on the launcher: they run on the loading image, sit on the edge of the controls over the animated backdrop, and visit the ScreepT home after 30 seconds of quiet (a small overlay of the ScreepT window, hidden when ScreepT is not the active window).

### Improved
- Network Info: the speed test now measures the real upload speed too, with an HTTP upload to a public server (with a fallback server).
- Launcher buttons in a pixel art style (8-bit bevel, pixel arrow, monospaced capitals) and a loader with a block progress bar.
- Quick, medium and full automated test levels (run_tests.cmd|.sh, see TESTING.md).
- The text editor moves to the ScreepT Dark theme the first time you start after the update (only once: a theme you choose afterwards is kept).

## 0.9.75 - 2026-11-08
> Image Studio with batch and tabs, viewers integrated in the editor tabs, new LogSearch and terminal search

### New
- Image Studio (replaces Image Viewer and Image Converter, now a single Various > Image Studio entry, Alt+Shift+O; the separate converter window and Alt+Shift+I are gone): several images in tabs, conversion options in an accordion on the right that grows with the mode (Basic: convert and resize; Classic: + adjustments, filters, rotate, flip, copy, paste; Nerd: + histogram, gamma, hue, temperature, resampling choice, pixel grid, metadata). 17 ready made filters (black and white, sepia, vintage, warm, cool, vignette, sharpen, blur, emboss, edges, posterize, pixelate...), live preview, undo, estimated size of the exported file, export to every format of your Java (PNG, JPG with quality, BMP, GIF, TIFF where available).
- Batch processing in Image Studio: choose the settings on a built-in sample or on one of your photos, then apply convert, resize and every edit to a list of images or a whole folder, with name pattern ({name}, {n}, {date}), counter, digits, collision policy and target folder.
- Integrated viewers in the editor tabs, like an IDE: images open in Image Studio, .log files in LogSearch and .html pages in a simple HTML viewer, instead of separate windows. Graphic preferences > Text editor > Viewers chooses the viewer of each extension (filter as you type); only your differences from the defaults are saved in the ini file.
- LogSearch redesigned in the ScreepT Dark style, quicker to use: it searches while you type, with a log-oriented syntax (all the words in any order, "exact phrase", -excluded word) besides regular expression, match case and whole word. Recognises the level of every line (ERROR, WARN, INFO, DEBUG, TRACE; a stack trace follows its entry): coloured stripe in the gutter, errors and warnings on the map beside the scroll bar, level chips with the line counts that filter the matches, F8 / Shift+F8 jump between errors. The matches list shows the context lines you choose (0 to 8) and can be exported to a file. Bookmarks (Ctrl+B, gutter click, F2 / Shift+F2), go to line (Ctrl+G) and zoom (Ctrl +/-/0).
- Interactive terminal: search bar docked above the screen (magnifier button, Ctrl+Shift+H, Cmd+Shift+H on macOS). Highlights every match in the whole history, with match case, regular expression and whole word options, match counter, previous/next buttons (Enter / Shift+Enter) and Esc to close. It also works after the process has ended.
- Interactive terminal: Shift+PageUp / PageDown / Home / End scroll the history from the keyboard. History grown from 5,000 to 10,000 lines.

### Improved
- License window (launcher and app) redesigned: sidebar with ScreepT license, libraries and reports with a filter, find in the text (Ctrl+F, F3, Shift+F3), zoom (Ctrl +/-/0), colors that follow the theme, clear Accept / Decline. Accepting no longer shows an extra confirmation popup.
- Network Info redesigned: cards for interface, addressing and name servers with a copy button per value and "Copy all" (Ctrl+Shift+C), speed test with large readings, F5 to reload the adapters, resizable window. It now lists only physical adapters with their IPv4 address; virtual machines, VPNs, containers, tunnels, IPv6 and link-local addresses appear with the new "Deep search" checkbox (off by default).
- Hash Checker rewritten: several algorithms in a single pass, progress with Stop, drag and drop of files, expected hash with match/mismatch result, copy one or all.
- ScreepT Dark is the default look and feel. The first time you update to this version your look and feel is switched to ScreepT Dark; from the following updates on, whatever you choose in Graphics preferences (Nimbus, light...) is kept and never changed again.
- LogSearch: with the ScreepT Dark theme the window uses its own soft dark palette (light gray text in the search field, a medium gray list of matches that stands out from the file view, the same scroll bars as the rest of the application) and follows the theme even when it is opened before the theme is applied; the other themes are unchanged. Header, toolbar and status bar stand out from the file view, and the map beside the scroll bar shows how dense the matches are.
- Crypter: a warning shown when the module is opened says that it is in beta (experimental, not extensively tested), with a "Don't show this again" option. The user guide says the same, with a notice at the top, and the statements about the security of the Crypter are now plain and objective.
- Every window now has an icon: the ones that had none get an icon that fits (LogSearch, restart, what's new, search, scale, font chooser) or the one of ScreepT, in the application and in the launcher.
- Interactive terminal: with the focus in it, the terminal owns the keyboard: the shortcuts of the menus and of the other panels (including the global ones, Esc to leave full screen, easter eggs) no longer fire while you type in it. Its own shortcuts are not used by any other function.
- Interactive terminal: while you read the history the view stays on the same lines when new output arrives (it used to slide), and typing brings you back to the bottom. Resizing the window or opening the search bar gives back the lines of the history that fit again.
- Full screen programs in the terminal (editors, pagers, TUI tools) receive the mouse wheel as they ask for it (mouse reports) or as arrow keys, instead of ignoring it.
- User guide: a "Why ScreepT?" section at the top sums up what ScreepT does best (huge files, integrated terminal, editor, portability, everyday tools, keyboard and dark mode) for who does not know it yet.
- User guide: new look (dark and light theme, reading progress, back to top), collapsible chapters, a side index that appears while you scroll and fades after 4 seconds of rest, and a search that filters the sections (match case, whole word, regular expression, all words) with highlighted matches and previous/next that wraps around. The guide no longer depends on the application folder, so it also works from the website.


## 0.9.74 - 2026-11-04
> Cleaner Plugin Manager

### Improved
- Plugin Manager: new look in the ScreepT Dark theme. Header with the counters (plugins, installed, to update), filter with search icon, a colored tile for every plugin, status with icon (installed, update available with the versions, not installed), compact Install / Update / Uninstall buttons with icons and tooltips, warnings with an icon. The buttons react only when clicked, Esc closes the window. Same functions as before.

### Fixed
- The "ScreepT Dark" text editor theme was missing from the theme list of the editor: it is now listed (first) for everyone, and picking "dark.xml" no longer selects it by mistake.
- The "ScreepT Dark" text editor theme is now guaranteed on every installation: besides the update package, the app restores it at startup from a copy inside the jar if the file is missing (an existing file is never overwritten).
- Plugin Manager: the Install/Uninstall button now reacts to the first click after opening the window (the clickable area was wrong), and a right click no longer starts the action.
- Code Compare plugin 1.1.1: it opened with an error on Java 9 and newer (JAXB, used by JMeld to read its settings, is no longer part of Java). The libraries now travel with the plugin; it keeps working on Java 8.

## 0.9.73 - 2026-11-04
> Restart with the launcher, and a new Markdown viewer

### New
- Restart and Restart as administrator (Help menu, Alt+F5 / Alt+F6): when "Hide launcher at start" is on, a dialog asks if the launcher must be shown on this restart. "Keep as default" turns "Hide launcher at start" off in the launcher configuration (the same property as Generic Options); without it the launcher is shown just this time. When the launcher is not hidden, the restart goes through it without questions. Restarts for updates or plugins waiting to be installed work as before.
- Markdown viewer plugin 1.1.0: markdown editor with live preview (tables, task lists, strikethrough, autolinks, table of contents), outline of the headings, formatting toolbar with icons and tooltips, HTML source tab, text zoom (Ctrl + mouse wheel), export to a standalone HTML page, copy HTML, open in the browser. Esc closes the window and asks what to do with unsaved changes.
- Launcher: new look with the ScreepT Dark theme and an animated pixel art background in the style of the home page (code rain that draws the ScreepT icon). The window is bigger and the Start button is large and always visible.

### Fixed
- After installing or updating plugins, ScreepT restarted the launcher again every time it was closed. The files of a plugin that has just been installed are no longer left in the "delete at next start" list, old entries of installed plugins are ignored, and the launcher waits a few seconds for the previous run to release the files it has to delete.
- Launcher, Plugin Manager, progress bars and dialogs now always open on the monitor where the main ScreepT window opens (they could open on the other one).

## 0.9.72 - 2026-11-04
> Code Compare text zoom, PDF reader fixed, shortcuts also for Mac and Linux

### New
- Code Compare plugin 1.1.0: text size zoom with Ctrl + mouse wheel (Cmd + wheel on Mac), Ctrl/Cmd and + / - / 0, or the new "Text size" control in the top toolbar (minus, slider, plus, percentage; click the percentage to reset). The zoom is remembered.
- Code Compare plugin: new "Blank" toolbar button, compares two empty documents (type or paste text on both sides). JMeld "New" only compares existing files. The temporary files are deleted when the last Code Compare window is closed.
- Keyboard shortcuts now work with Cmd on macOS wherever they used Ctrl (menus, text editor, tree, shell, find windows); Ctrl keeps working. Nothing changes on Windows and Linux.

### Improved
- Code Compare plugin: updated to JMeld 3.4 (still runs on Java 8 up to 21).
- Code Compare plugin: readable on dark themes (diff colors and the side map follow the look of the window), and the zoom keeps the line you are reading.
- Code Compare plugin: closing with unsaved changes now offers "Save selected", "Don't save" (close without saving anything) and "Cancel"; Esc closes the window (Esc inside a search box still only closes the search).
- PDF and image readers: every button now has a tooltip explaining what it does.

### Fixed
- Plugins no longer change the look of the application: Code Compare used to install its own look and feel (JGoodies) in the whole program, causing odd graphics in other windows. It now inherits the look of the main window. Checked all plugins: only Code Compare did it.
- PDF reader: graphic glitches, freezes and unreadable pages while scrolling. The viewer was placed inside a second scroll area; it now uses the whole window and its own scrolling.

## 0.9.71 - 2026-11-02
> Start at login without the exe, and .log files ask where to open

### Improved
- Log files (.log) are now a recognised type of the text editor, and opening one (also with "Open With ScreepT") asks whether to open it in the ScreepT Text Editor or with LogSearch. Big files still get the existing big file question.

### Fixed
- "Start at login" (autostart): it no longer writes a symbolic link to ScreepT.exe in the Startup folder of all users, which needed administrator rights and failed when the exe was blocked. It now creates a real shortcut in the Startup folder of your user that starts ScreepT.bat through cmd.exe (the exe only when there is no bat), with the ScreepT icon and a minimized window. The old entry for all users is still recognised and removed when possible.

## 0.9.70 - 2026-11-02
> Right click menu and "Restart as administrator" work without ScreepT.exe

### Fixed
- "Restart as administrator" no longer relaunches ScreepT.exe (blocked on some company PCs): it asks Windows to start ScreepT.bat as administrator through cmd.exe, and uses the exe only when there is no ScreepT.bat. It checks that a starter exists before closing ScreepT.
- "Add to Windows context menu after right click on file" no longer relaunches ScreepT.exe as administrator, so it works when the exe is blocked (company PCs) and needs no administrator rights. It is written directly for your user, with the ScreepT icon (shipped in Resources_ScreepT/Icons, so it is always there), and you choose what it starts: ScreepT.bat (works everywhere) or ScreepT.exe. The result is checked and reported, instead of always saying "Done!".
- "Remove from Windows file right click context menu" removes the entry and says clearly if an old entry created for all users is left, because removing it needs administrator rights.

## 0.9.69 - 2026-11-02
> The Java 21 downloaded by ScreepT is now really used

### Improved
- Guide: new section 1.4 "If the exe is blocked" for company PCs: how to start ScreepT with ScreepT.bat, ScreepT.sh or the jar when ScreepT.exe is blocked, and how to create a shortcut with the ScreepT icon (included in Readme/Images/ScreepT.ico) and pin it to the taskbar.

### Fixed
- Launcher: choosing the Java 21 downloaded with "Get Java 21" (or any Java in a folder not named after its version, such as "jre") and saving the options silently replaced it with the Java 8 found automatically, so ScreepT kept starting with Java 8. The version is now read from the "release" file of the Java, not from the folder name.
- Launcher: the preferred Java is now matched by folder, so differences in upper/lower case or in the form of the path no longer make it be ignored.

## 0.9.68 - 2026-11-02
> A faster start, a restyled Crypter and a "Get Java 21" button

### New
- Launcher: new "Get Java 21" button next to the Preferred JVM list (Customize launch parameters). It downloads the latest Eclipse Temurin 21 JRE (checksum verified) into the "jre" folder of ScreepT and selects it. Nothing is installed system wide and no administrator rights are needed.
- Launcher: the "jre" folder next to ScreepT is now searched for Java, so the Java you download (or put there) is found automatically.

### Improved
- Faster start: with "hide launcher at start" the launcher now reuses the starter file (LauncherBatch.bat / LauncherBash.sh) of the last clean launch instead of building itself again, and the application starts about a second sooner. The launcher panel still opens when that file is missing, outdated, the Java it points to is gone or the application does not come up, and always when "hide launcher at start" is off.
- Faster start: the CPU and RAM indicator in the menu bar loads in background, so the main window opens sooner. The launcher splash no longer waits for a decorative animation.
- Crypter restyled with the ScreepT Dark palette: flat panels with thin separators, a highlighted Creept button, readable tabs, key list and selected files, and a dashed drop zone. Behaviour is unchanged.
- Java detection is more complete: besides Oracle and OpenJDK it now finds Eclipse Adoptium (Temurin), Amazon Corretto, Microsoft, Azul Zulu, BellSoft Liberica, IBM Semeru, JAVA_HOME, the PATH, and on Linux and macOS the usual system folders, SDKMAN, IntelliJ and Homebrew.
- The Java version is now read from the "release" file of each Java instead of the folder name, so folders with unusual names (like "jre") are recognised correctly.

### Fixed
- Crypter: when the key dictionary folder (IMG/KEY_DICTIONARY) was missing, a background thread looped without pause and wrote hundreds of thousands of error lines in the log.
- Launcher: a Java located manually was rejected when its "release" file did not start with the version line (Temurin, for example).
- Launcher: the Java the launcher itself runs on could be listed twice because of upper/lower case in the path.

## 0.9.67 - 2026-11-02
> The Java chosen in the launcher is really used

### New
- Help > Check for software updates: when ScreepT is already up to date it now offers to reinstall the current version from the server. It replaces the application files with a clean copy (useful if something got broken), your settings and personal data are kept.

### Fixed
- Launcher: choosing a newer Java (for example 17, 19 or 21) in the launcher settings no longer ends up starting ScreepT with Java 8. Installations created by older versions kept in their launcher ini the old limit "max Java 12", so any newer Java was refused and replaced by Java 8: that limit is now ignored when lower than the newest supported Java (21).
- Launcher: the "restore defaults" button in the launcher settings looked only for Java 8, now it considers every supported Java.
- Text Editor: on Java 17 and newer it did not open (an internal error while styling its buttons) and the home page kept the busy mouse pointer. The style code now skips the protected fields of the Java classes.
- Updates: updating to the very same version already installed no longer deletes the new main jar (ScreepT would not start afterwards).

## 0.9.66 - 2026-11-02
> Java 21 ready, a new built-in guide viewer, no more JavaFX

### New
- ScreepT now runs on Java 8 and on newer Java up to 21 (LTS): the old Java 8 limit is gone. Plugins loading, the JavaScript code formatter and the file dialogs work on both.
- The guide (Help > Tutorial) has a new viewer written only in Swing, themed like the application (dark or light): table of contents on the side, search with highlighted results (Ctrl+F, Enter / Shift+Enter, F3), zoom (Ctrl + wheel, Ctrl + / -, Ctrl+0), selectable and copyable text, external links open in the browser.
- A small label with the Java version in use is shown in the top bar, next to the ScreepT resources. Hover it for a popup with the Java path, version, vendor, VM and JVM arguments: the text is selectable and a button copies it all.

### Improved
- When no Java is found, the starters (ScreepT.exe, ScreepT_64.exe, ScreepT.bat, ScreepT.sh) now offer to download Eclipse Temurin 21 JRE (about 50 MB, SHA-256 checked) into the "jre" folder. On a 32 bit Windows, where Temurin 21 does not exist, Amazon Corretto 8 is used.
- JavaFX is no longer needed: it is gone from the application.

## 0.9.65 - 2026-11-02
> Starters that fetch Java when it is missing

### New
- Starters (ScreepT.exe, ScreepT_64.exe, ScreepT.bat, ScreepT.sh): when no Java 8 or newer is found (local jre, JAVA_HOME, PATH, registry) they offer to download Amazon Corretto 8 (checksum verified) into the "jre" folder next to the starter, then start ScreepT. Nothing is installed system wide and no administrator rights are needed. Whoever already has Java is not asked anything.

### Improved
- ScreepT.exe and ScreepT_64.exe are rewritten: small plain launchers (no packer), with version info and the ScreepT icon, to avoid antivirus false positives. Source and build script in ScreepT_Launcher/native.

## 0.9.64 - 2026-11-02
> The About window talks back

### New
- About: the terminal line is now an ironic assistant, with movie quotes (Star Wars, The Lord of the Rings, The Godfather, Old School, Scary Movie...) and true information about ScreepT that fits what you say. Angry face when you swear, thinking face in every other case.
- About: it hints at the easter eggs every two or three answers and says "acqua", "fuochino" or "fuoco" depending on how close your sentence is to waking one up.
- About: naming an easter egg unlocks just that one (the padlock opens a little); the egg list shows the others locked, with a teaser of what each one does. The master phrase still opens everything: the padlock opens completely and an egg hatches next to the title, with Feo and Nano inside.

### Improved
- About: the window grows, never beyond the monitor, to fit the answers and the egg.
## 0.9.63 - 2026-11-02
> LogSearch for huge files, a real terminal in the shell and option descriptions

### New
- LogSearch (Various > LogSearch, Ctrl+Alt+L): opens a huge text file read-only, a portion at a time, so memory stays low whatever the size. Search as text or regular expression, case sensitive or not; matching lines are tinted, listed below and marked on a map beside the scrollbar. F3 / Shift+F3 jump between matches.
- Opening in the editor a file over the size limit now proposes LogSearch (or loading it anyway, or cancelling).
- Graphic preferences > Text editor: "Max file size (MB)" sets the size above which a file is not loaded in the editor directly.
- Shell (System Console and editor panel): new Interactive checkbox. On, the panel is a real terminal with a real shell (Git Bash on Windows when installed, else PowerShell; your own shell on Linux and macOS): colors, history, line editing and full-screen programs work, Claude Code included. Off, it works as before in text mode. The choice is saved in the configuration file when ScreepT closes.
- Graphic preferences and Generic options: rest the mouse on any option to see a description card. It closes with Esc, a click outside or moving the mouse away, scrolls when focused and can be resized (default about a quarter of the monitor).
- Home assistant: answers now also list the related keyboard shortcuts, when the guide has some.
- Home assistant: ask for a section by name ("text editor", "calculator", "home page"...) and it tells how to open it, with the menu path and the shortcut read from the real menus. It understands Italian and small typos, and says so (with a smile) when it does not understand.

### Improved
- Margin, font size, inline tabs and adapt text width moved from the text editor toolbar to the graphic preferences (Text editor section). Shortcuts are unchanged.
- Graphic preferences: margin and interline now share one compact row, each with a slider and a spinner.
- About stays above every window, also of other applications, for as long as it is open.
- Shell terminal: bold, dim, 256 colors and true colors, block characters drawn exactly (logos and bars), symbol font for missing glyphs.

## 0.9.62 - 2026-10-28
> Six new easter eggs

### New
- Six new easter eggs: Bug Squasher, Cipher Breaker, Code Typist, Shortcut Trivia (questions from the guide), a fortune cookie and a glitch effect. Hidden behind a letter typed three times on the home page (B, C, W, T, F, G), or summoned by name from the home terminal.
- About: the terminal line accepts text, and some words get an answer. Tell ScreepT how you feel and find out. The egg picker keeps the About window above every other window, also of other applications.
- Home terminal: new commands bugs, cipher, typing, trivia, fortune and glitch.

## 0.9.61 - 2026-10-28
> A home page you can talk to, and a lot of polish

### New
- Home page assistant: type on the home page and a terminal wakes up. Ask about any ScreepT function in English or Italian, fully offline (it reads the guide and this changelog). Commands: help, news, shortcuts, topics, eggs. The home image dims while you type and comes back when idle. It keeps working while you use other sections, and history and answers are there when you come back.
- ScreepT Dark editor theme: soft, deep and matte, matching the dark interface, for every language. Default for new installations.
- Quick notes button in the text editor toolbar (right of the spell checker), same as Ctrl+Alt+N.
- Help > Open current installation folder.
- Puppynoid shows a how-to-play guide with the keys, in the start window and on top of the game.

### Improved
- Calculator: works from the keyboard on any layout (numpad, Enter, Backspace, + - * / ^ ( )) and every mode is readable with the dark theme.
- Quick notes and release notes follow the colors of the selected theme, also with Nimbus.
- Network info opens without freezing the loader.
- Dialogs, easter eggs and the first-start name request open on the monitor you used last.

### Fixed
- Progress windows (and other frames) switched the whole application to Nimbus.
- Shortcuts and easter eggs stopped working on the home page after switching section with a shortcut.
- Updater: the update question no longer fails with an error when the updater runs without any open window.

## 0.9.60 - 2026-10-27
> Quick notes at your fingertips and a brand new "What's new"

### New
- Quick notes: a to-do drawer on the right side of the window (Various > Quick notes, or Ctrl+Alt+N). Round checkboxes, inline editing, instant search with highlights, completed notes grouped at the bottom.
- Quick notes are saved automatically at every change, in a readable Markdown file (Resources_ScreepT/QuickNotes/quick_notes.md) with a backup copy.
- Release notes viewer: every version as a card with New / Improved / Fixed sections, searchable, with the installed version highlighted.
- "What's new" window, shown once after each update.

### Improved
- Launcher and main window reopen on the monitor you used last, falling back to the primary one when it is disconnected.
- The text editor follows the window on monitors of any size and always fits the frame, without outer scrollbars.

### Fixed
- Calculator: content no longer cut and the Mode / Help menu is visible again with the dark theme and any interface size.

## 0.9.59 - 2026-10-27
> Animated home, redesigned options and About, rectangular selection

### New
- Animated home page: a code rain draws the ScreepT logo glyph by glyph. Double click to replay it.
- Rectangular selection rewritten, Notepad++ style (Alt+drag): type on a column of carets, Backspace and Delete per row, cut / copy / paste of blocks.
- CPU and RAM indicator in the menu bar.
- A new easter egg in the home page. Hint: cats.

### Improved
- Graphic Preferences and General Options redesigned, with collapsible and searchable sections (Ctrl+F). The editor font is set there and applied live.
- About window redesigned.
- Help guide updated and searchable.
- Secondary windows stay on top only when pinned.
- Dark theme is now the default style.

### Fixed
- Puppynoid no longer switches the whole application to the light Nimbus theme.
- The color picker no longer blocks Alt+Tab.

## 0.9.58 - 2026-10-25
> Native file dialogs, ScreepT Dark theme, interface size

### New
- ScreepT Dark theme, with a dark title bar.
- Interface size presets (from Mini to XXL, or Custom) to scale fonts and controls.
- Native Windows file dialogs everywhere.

### Improved
- ESC closes any secondary window, like the title bar X. Games keep ESC for themselves.
- No more "operation cancelled" popups after you cancel an action.

### Fixed
- Configuration not loaded when the saved window position was missing.
- Error when the main window was moved during startup.

## 0.9.57.2 - 2026-03-05
> Multi-monitor dialog fixes

### Fixed
- Dialog fixes on multi-monitor setups.

## 0.9.57 - 2026-02-28
> Window position memory

### Improved
- The main window position is remembered across restarts, also on multi-monitor setups.

### Fixed
- Multi-monitor fixes.

## 0.9.56 - 2026-02-28
> Multi-monitor fixes

### Fixed
- Close dialogs behave correctly on multi-monitor setups.

## 0.9.55 - 2025-03-12
> Updated libraries and network information fixes

### Improved
- Updated libraries, including RSyntaxTextArea 3.5.4 and HttpClient 4.5.14.

### Fixed
- Network information window fixes.
- Random freeze of the window while checking for updates.
