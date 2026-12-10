## 0.9.108 - 2026-12-11

> 磁盘占用几秒内显示是什么占满了磁盘，ScreepT 说你的语言，编辑器适应任何窗口宽度

### New
- 磁盘占用（工具 > 磁盘占用）：扫描进行时即显示所选文件夹或整个磁盘中最大的文件、各类文件占用的空间、按大小排列的文件夹，支持按名称搜索和永久删除所选文件。也可以拖放添加文件夹。
- 磁盘占用的速度：基础、均衡、快速和极速。拥有管理员权限时，极速模式直接从 MFT 读取整个 NTFS 磁盘：整个 C: 约 6 秒，即使磁盘是冷的。扫描速度显示当前、上次、平均和最高，单位为文件/秒或字节/秒。
- 隐藏到图片中：图片放不下的数据可在确认后分散到它的多个副本中（恢复时需要全部副本）。
- 启动器新增语言选择：以 ScreepT 中选择的语言打开，所选语言对两者都生效。
- 许可证与使用条款以所选语言显示（以英文原文为准），接受窗口上可选择语言。
- 自 0.9.98 版起，更新说明以所选语言显示。
- 文件树工具栏：工作区、排序和视图菜单，锁定与筛选。默认最新的文件排在最前。
- Ctrl +、Ctrl - 和 Ctrl 0 缩放编辑器。

### Improved
- File Editor 适应窗口宽度：工具栏会换行而不是被截断。
- 窗口较窄时，菜单栏中的内存和 Java 信息会隐藏，空间足够时立即恢复。
- 界面和启动器的更多文字已翻译。
- 界面大小默认为 Small，原先仍为 Medium 的用户也会切换。Mini、Big、XXL 和 Custom 保持不变。
- “Remove spaces”改为 Ctrl+Alt+-。

### Fixed
- 中文文字不再出现多余的反斜杠。
- 启动器选项：在较长的语言中按钮不再重叠。
- 文件树：已展开的文件夹和选中项能正确恢复。
- 没有末尾换行符的文件以及 BOM 行不再显示标记。

## 0.9.107 - 2026-12-10
> 帮助就在你所在之处：一个“?”直接打开指南中对应的页面，每个 scpt 命令都有操作说明，公钥也更清晰易懂

### New
- 图钉旁的蓝色“?”（或 F1）会打开指南中与当前页面相关的部分；各工具窗口也有自己的“?”。按 Esc 关闭。
- 命令行操作说明：每个 scpt 命令一页，附有选项和可复制的示例；可从 Help > Command line (scpt) 或 Shell 的“?”打开。
- 公钥：“从备份恢复...”将备份的私钥放回原位，“在文件系统中打开”显示其所在文件夹，另有一个说明框解释如何妥善保管。

### Improved
- CreepT：先选择模式，然后只显示该模式需要的内容：Public keys 模式下显示“Keys...”，仅使用 key image 时无需密码，打开别人发给你的文件时显示“Key password”。
- Keys 窗口分为三步，并说明谁能打开下一个文件；可以勾选多个人。
- CreepT 的密码框在深色和浅色主题下都清晰可读；密码强度行的措辞与 Password Generator 一致，包括 Mr. Robot。
- Password Generator、Hash Checker、CreepT 状态行和 Keys 消息已有意大利语翻译。
- Key Image Generator：图片类型清晰可读，文字更明了。Image Studio：“Before”现在改为“Original”。命令行按钮会说明它们对 PATH 做了什么更改。

### Fixed
- Shell 标题栏：“交互式”不再与列表重叠，交互模式下按钮整齐地排在左侧。
- Search in files：其标签现在跟随 ScreepT 的语言，而不是 Java 的语言。
- 修复 Image Studio、Hash Checker 和 CreepT 按钮上文字被截断的问题。
- scpt hash -c 可以读取由 PowerShell 保存的校验和文件（UTF-16）；scpt log --help 示例中的参数顺序已更正。

## 0.9.106 - 2026-12-08
> 编辑器长大了：多光标、命名宏、打印、自定义语言、书签，以及可修改的快捷键

### New
- 多光标：Ctrl+Shift+click 即可添加一个光标；输入、粘贴、Backspace、Delete、Enter 和方向键对所有光标生效，按 Esc 回到单光标。Alt+N 选中所选单词的下一处匹配，让你同时在所有位置输入（一次 Ctrl+Z 即可撤销）。
- 命名宏：Ctrl+F9 录制，F9 播放最后一个；Text > Macros... 可命名保存宏、将某个宏播放 N 次（一次 Ctrl+Z 即可撤销）、为它指定按键或删除它。
- Text > Insert numbers...：插入 1, 2, 3...（起始数字、步长、每个数字占几行、10/16/8/2 进制、前导零），可用于列选择（Alt+drag）、多个光标或选中的行。
- 打印：Ctrl+P（或 Text > Print...）打印到打印机或 PDF，白底黑字并带有语言的配色，深色主题下同样如此。
- 用户自定义语言：Text > User languages... 可定义你自己的语言（扩展名、两组关键字、行注释和块注释、字符串）；带这些扩展名的文件会用它打开，Apply to this tab 将它用于当前文本。
- 书签：单击行号栏边缘或按 Ctrl+F2 用蓝色小旗标记一行，F2 / Shift+F2 跳到下一个 / 上一个。
- 查找全部：Find 窗口列出每个匹配项及其所在行；双击或按 Enter 跳转过去。转到符号：Ctrl+Shift+O 列出文件中的函数、类和标题。
- Text > Keyboard shortcuts...：修改编辑器操作的按键；重启后依然保留。

### Fixed
- 文件类型：.asm 曾以 6502 汇编打开，.json 以带注释的 JSON 打开，.yml 以 Dockerfile 打开；现在 6502 对应 .a65，带注释的 JSON 对应 .jsonc，Dockerfile 对应 .dockerfile（或名为 Dockerfile 的文件）
- Ctrl+Del（清空文本）在编辑器中还会删除该行的剩余部分
- 复制和粘贴：当其他程序占用剪贴板时，复制可能报错失败；现在会稍作重试

## 0.9.105 - 2026-12-07
> ScreepT 有了命令行：scpt <tool> 可在任意终端中搜索文件和日志、加密、编辑图片和生成密码；登录时启动现在可在 Linux 和 macOS 上使用

### New
- 命令行：scpt <tool> [options] 可在任意终端中运行 ScreepT 的工具，无需打开窗口。scpt --help 列出所有工具，scpt <tool> --help 说明某个工具。目前的工具：scpt search（在文件中搜索，即 Search in files 的引擎）、scpt log（按单词、级别和日期搜索超大日志文件，即 LogSearch 的引擎）、scpt pass（随机密码和密码强度）、scpt crypt（用 Crypter 的引擎加密和解密：密码在隐藏的提示符处输入，绝不写在命令中；公钥、key image、隐藏到图片中）、scpt image（用 Image Studio 的引擎编辑、转换和清理图片：调整大小、滤镜、无损画质地删除元数据）、scpt hash（md5、sha1、sha256、sha512，采用 sha256sum 的格式，支持校验）、scpt text（大小写和标识符转换、base64）、scpt path。指南：2.18。
- 从 shell 将 scpt 添加到 PATH：shell 窗口（以及 shell 面板）标题栏中新增的控制台按钮会打开 Command line 窗口，内有 Add to PATH、Update PATH、Remove from PATH 和指南。在终端中同样可以：scpt path add|remove|status。Windows：用户 PATH（无需管理员权限）；Linux 和 macOS：~/.local/bin/scpt。ScreepT 的终端已自带 scpt。

### Improved
- screept-search 现在改为 scpt search（启动脚本 screept-search.bat 和 screept-search.sh 由 bin/scpt.bat 和 bin/scpt 取代）。

### Fixed
- Linux 和 macOS 上的登录时启动：ScreepT 现在通过自带的 ScreepT.sh 启动，使用属于你用户的启动项（autostart 文件夹或 LaunchAgent），无需管理员权限；此前它尝试写入 /etc/init.d，这在桌面系统上不起任何作用
- 将文件夹压缩为 zip（更新工具、发布）：空文件夹会导致 zip 文件在 Windows 上一直被锁定，进度窗口偶尔会卡住工具

## 0.9.104 - 2026-12-06
> 模板触手可及：Ctrl+T 在光标处打开可搜索的面板，Ctrl+Shift+T 将选中内容保存为模板

### New
- 模板面板：[Ctrl + T]、Templates 按钮或右键 > Insert template 会在光标处打开面板。输入即可筛选（名称、首字母或内容），方向键移动，Enter 或单击插入。预览会显示模板内容，最近使用的排在最前。
- [Ctrl + Shift + T] 或右键 > Save selection as template：输入名称，按 Enter。重命名（F2）、删除、在标签页中编辑、导入文件和打开文件夹都在同一面板中完成，无需对话框。
- 模板变量：${cursor} 放置光标，${selection} 包裹选中的文本，另有 ${clipboard}、${date}、${time}、${datetime}、${file} 和 ${user}。插入的行保持当前行的缩进。
- 快捷词：例如输入“html”，按 [Ctrl + T]，再按 Enter 即用匹配的模板替换该单词。

### Improved
- 旧的模板管理窗口已由新面板取代。
- 意大利语指南已与英语版同步。
- 日志记录更快、内部更轻量：从公共库中移除未使用的代码，界面翻译拆分为更小且经过完整测试的部分。

### Fixed
- 小型弹出窗口的 Esc 处理：此前松开任意键都会关闭它们，现在只有 Esc 会关闭。
- 编辑器的 CRLF 预览弹窗在移动鼠标时可能自行关闭，并且每次打开都会遗留监听器。
- 在文件最后一行复制行会得到“abcabc”；向上复制多个选中行时会插入到选区内部。
- 透明图标在某些对话框中变成黑色。
- 拖动更新进度窗口时忽略了第二台显示器。
- 文件监视：新文件被重复报告、Key Image Vault 文件夹中的删除操作被忽略、监视的文件夹缺失时崩溃。
- 按文件名搜索遇到无法读取的文件夹时会中止；带注释的设置文件在保存时丢失新添加的键。
- 硬件信息：带小数的 GPU 显存显示错误；x86_64 系统被识别为 32 位。
- 独立更新程序的日志文件使用系统字符集而非 UTF-8 写入；记录器出错时消息丢失。
- 选项帮助：从一个已打开说明卡片的选项移到另一个选项时，新卡片可能保持关闭。
- 文件属性：某些文件的哈希值被截断，超大图片导致尺寸数值溢出，未来的日期显示为“now”。
- Find 对话框：“Mark All”复选框未显示真实的初始状态。
- 语法颜色：为没有自带字体的样式选择的粗体/斜体会悄无声息地丢失。
- 列（矩形）选择：替换普通选区时删除了错误的文本，未选中任何内容时会报错。
- 插件管理器：在插件安装过程中关闭窗口，窗口仍会被关闭（询问在关闭之后才出现）；“Description”列的标题写成了“DeScreepTion”；在同一表格上重建列表时表头可能出错。

## 0.9.103 - 2026-12-05
> 连按三次 Alt+F4 即使 ScreepT 卡死也能将其关闭，主窗口准备就绪后才显示，Windows 文件的行更改标记准确无误

### New
- 紧急关闭：连续三次按 [Alt + F4]，即使 ScreepT 已无响应也能将其关闭（在 Windows 的“未响应”窗口上同样有效）：已解密的临时文件会先被删除。当 ScreepT 正常响应时，则显示通常的关闭确认。
- 一个隐藏方式，可在主页上听到全新的启动主题曲（见彩蛋列表）。

### Improved
- 启动：主窗口准备就绪后才以最大化方式短暂淡入显示，加载期间不再出现小窗口或白色窗口。
- 行更改标记：保存后，已保存更改的标记会以淡色继续显示，直到下一次编辑。
- 对话框中的 140 多条消息（Image Studio、Quick Notes、插件管理器、文件树、文件监视器、配置等）现在已翻译成所有语言。
- 主窗口、菜单和启动流程拆分为更小的部分并各自带有测试：功能不变，隐藏依赖更少。

### Fixed
- 文件编辑器：对于使用 Windows 换行符的文件，在行尾输入空格会把下一行标记为新行，保存时还可能增加一个空行。
- 行更改标记：两个相同行之间的更改被显示为新行，且偏移了一行。
- 文件搜索：文件名中现在只有 * 和 ? 是通配符；点、括号和其他符号按原样匹配。
- “Replace spaces with tabs”不再在文本末尾添加一行。
- 取色器：HSB 字段会使颜色略有偏移（数值被舍入，某些语言下还使用逗号作小数点）。
- 窗口标题右侧部分会不断累积多余空格，并在标题较短时出错。

## 0.9.102 - 2026-12-05
> 文件编辑器在行号旁显示自上次保存以来的更改，在 JMeld 中将文本与已保存的文件进行比较，并能一键格式化各种常见语言的代码

### New
- 文件编辑器：行号栏会标记自上次保存以来更改的行：蓝色表示修改的行，绿色表示新增的行，红色标记表示此处删除过行。适用于所有文本标签页（加密文件、查看器、tail 模式和超过 8 MB 的文件除外），并在后台运行。
- 文件编辑器：右键菜单和工具栏中的“Compare with saved file”会用 JMeld 打开磁盘上的文件和标签页中的文本（安装了 Code Comparator 插件时显示）。
- 文件编辑器：工具栏中的 Format 按钮和 Ctrl+Shift+F 可格式化选中的行或全部文本，一次撤销即可还原：JSON、XML 和 HTML、SQL 和 PL/SQL、Java、JavaScript、C、C#、CSS 以及其他使用花括号的语言、Lua、Bash、Batch、Visual Basic 和 Delphi；Python、YAML 和 Markdown 则清理空格和空行。
- 一段简短的启动音效，每次启动时重新生成（General Options > Startup sound，音量取自总音量）。应用中的其他所有声音已移除。

### Improved
- 主窗口、启动流程和文件编辑器以更小、有文档说明的部分重写：功能不变，线程更少（一个自动保存线程而非两个），菜单项在出错后也不会一直处于锁定状态。
- 对话框：Esc 和焦点的修复现已在 ScreepT 的所有对话框中生效；提示信息不再显示错误图标。
- Crypter：只要文件夹中任一文件失败，整个文件夹就报告为失败（此前只看最后一个文件）；错误的具体原因会被保留并显示。
- Puppynoid：声音不再拖慢游戏，声音设置也不再在每个新关卡自行切换。

### Fixed
- 文件编辑器：点过“取消”之后“全部关闭”不再能关闭标签页；使用两个面板时，保存询问可能保存了前台标签页却关闭了已修改的那个，导致其更改丢失。
- 文件编辑器：打开失败可能会把文件绑定到前台标签页，使之后的保存覆盖了错误的文件；第一个标签页从不显示文件图标；tail 模式的眼睛图标被复制到每个标签页。
- 文件编辑器：在“另存为”中拒绝覆盖时会显示错误而不是取消；语法首选项保存的是之前的值。
- 配置：取消“Save current configuration as default”时，配置仍被移到默认文件；发生读取错误后，配置的重新加载和重置仍继续进行；默认自动保存间隔是 5 毫秒而不是 5 分钟；换行符损坏的配置文件无法加载。
- Crypter：无扩展名文件的名称末尾多出一个点，路径中带点的文件夹得到错误的名称；旧版（legacy）AES 接受空密码并使用固定密钥加密：现在加密时会拒绝空密码（旧文件仍可打开）。

## 0.9.101 - 2026-12-05
> LogSearch 最高提速 15 倍，配备全新的正则表达式引擎和从 Base 到 Ultra 的 Speed 选项：在我们测量过的每一种搜索中都比 klogg 快 2 到 6 倍

### New
- LogSearch：标题栏中新增 Speed 下拉框（Base、Balanced、Fast、Ultra），用于选择一次搜索使用多少 PC 资源；Ultra 使用所有线程，最多 128 个，适合超大型处理器。
- Search in files：在 Terminal 模式下，窗口标题栏中有最大化按钮，终端可铺满屏幕。

### Improved
- LogSearch 引擎：在读取的整个数据块上查找文本，每次 8 字节，只检查包含该文本的行；没有固定部分的正则表达式在新引擎上运行，每个字节只读一次；ERROR|WARN 这样的多选项会分别查找每个单词。在 2 GB 日志上实测：文本 4 到 5 GB/s（比以前快 1.6 到 2.3 倍），正则表达式 2 到 5 GB/s（最高快 15 倍），比 klogg 快 2 到 6 倍；结果与以前相同。
- LogSearch：线程在多次搜索间重复使用，读取缓冲区限制为内存的八分之一，因此超大型处理器不会耗尽内存。

### Fixed
- 当文件编辑器尚未加载时启动 Search files by name（或打开搜索结果中的文件），ScreepT 会卡死。

## 0.9.100 - 2026-12-04
> Search in files 在大量文件和超大文件上都比 ripgrep 快，窗口内置终端模式，处处都有进度和 Stop，还有速度统计

### New
- Search in files：“Results in: Window | Terminal”。Terminal 在窗口内打开 ScreepT 的交互式 shell（窗口随之变大，切回 Window 时缩小），并在其中用 screept-search 运行搜索；shell 保持打开以供后续搜索（向上方向键可修改上一条，Help 显示所有选项）。
- Search in files：终端中也有进度条和 Stop；在控制台上，screept-search 在底部显示进度行，按 Ctrl+C 会输出已找到的内容和已完成的百分比。
- Search in files：像 LogSearch 一样的速度统计（平均值、中位数、最佳、最差、按类型，包含终端搜索），并可生成 HTML 报告用于分享。
- Calculator：Compound Interest（复利）模式（Mode > Accessories），包含四个级别、图表、逐年表格和敏感性分析。

### Improved
- Search in files 引擎：大文件被分成多个部分，由所有线程同时搜索；扫描和行计数更快；正则表达式只在包含其固定部分的行上运行。在 2 GB 数据上实测：单个超大文件比命令行下的 ripgrep 快 1.4 倍；120,000 个小文件快 1.9 倍。
- Search in files：进度按已读取的数据量计算（在大文件内部也能平滑前进）；停止的搜索会说明停在何处（“Interrupted at 47% with ...”）。
- screept-search：分章节并带示例的帮助、--args-file、--no-progress、仅在真正的控制台上显示颜色、启动更快。

### Fixed
- screept-search：匹配行极多的超大文件可能耗尽内存，并在没有任何错误提示的情况下被遗漏；现在结果分批输出，每个问题都会报告（退出码 2）。
- 速度统计窗口在 Search in files 窗口后面打开。
- 文件编辑器尚未加载时，Search files by name 会失败。
- Calculator：大数的进制和单位换算、带逗号的小数、深色主题上的深色文字。

## 0.9.99 - 2026-11-28
> ScreepT 现已开源（Apache License 2.0），Search in files 可在命令行中全速运行

### New
- ScreepT 以 Apache License 2.0 开源：你可以使用、研究、修改和分享它。许可文本见 ScreepT 文件夹中的 LICENSE.txt 和 NOTICE.txt；名称和徽标仍归作者所有。
- 使用条款：首次启动此版本时，你需接受新的“License and Terms of Use”（可通过 Help > License 再次查看）。
- 在命令行中使用 Search in files：ScreepT 文件夹中的 screept-search.bat（Linux 和 macOS：screept-search.sh）使用所有核心搜索且结果数量无上限，输出 file:line:column:text；支持 -i、-w、-e（正则表达式）、-g（文件过滤）、-c、-l、--sort 和 --stats，参见 --help。
- Search in files：Run in terminal 在 ScreepT 的终端中以命令行方式运行同一搜索，带颜色并在末尾显示总计；按 Enter 再次运行。

### Improved
- 终端可以运行某个程序来代替 shell，并显示其实时输出和颜色。

## 0.9.98 - 2026-11-27
> Crypter：公钥、隐藏到图片中、Ultra 模式，Argon2id 全面启用

### New
- Crypter：“极速”模式。密码通过 Argon2id（256 MB 内存，现代标准）转换为密钥，数据由两种不同家族的密码算法 AES-256-GCM 和 ChaCha20-Poly1305 保护，两者各用自己的密钥。
- Crypter：Options... (Custom) 中提供 ChaCha20-Poly1305 加密层和 Argon2id 密钥派生。
- Crypter：“公钥”模式，无需共享密码即可分享文件。Keys... 创建你的密钥对（私钥保存在受你密码保护的文件中），并保存你发送文件对象的公钥；他们每个人都用自己的密码打开文件。
- Crypter：将加密数据隐藏到图片中（控件下方的“隐藏到图片中”和“Picture...”，会记住设置）。结果是一张外观正常的 PNG；没有密码，任何人都无法找到其中的数据。解密时会自动识别该 PNG。
- 文件编辑器：文本加密使用带认证的引擎（Argon2id + AES-256-GCM）：整个密码都起作用，错误的密码和改动都能被检测出来，换行得以保留，加密块可粘贴到任何地方。旧版本加密的文本仍可解密。

### Improved
- Crypter：控件下方的两行文字说明 Crypt 和 Decrypt 当前需要什么（文件、密码、key image、图片、密钥）以及还缺什么；解密时它们会读取选中的文件，因此能指出哪个文件需要 key image 或你的私钥。
- Crypter：Legacy 模式现在只能解密旧文件（用它们加密会被拒绝，并说明原因）。
- Crypter：Secure 模式使用 Argon2id（64 MB）代替 PBKDF2：攻击难度大得多，文件打开也更快。旧文件仍照常打开。
- Crypter：密码和密钥从内存中擦除得彻底得多（自有的 SHA-2/HMAC/PBKDF2 实现，使用可擦除的缓冲区，密码框不再遗留密码副本）。
- 密码生成器：建议使用 20 个字符；只有 Legacy 模式限制为 16 个。

### Fixed
- Crypter：“Zip of encrypted files”现在会保留空文件夹。
- Crypter：损坏的文件夹归档（.dir.scpt）会显示真实错误，且绝不遗留文件。
- Crypter：在全新安装时（尚无 key image 字典文件夹），日志中每秒都会写入一条错误。
