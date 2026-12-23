# 弹棋 Physics Chess · Java 桌面版（JavaFX + Glavo m3fx）

> 期末作业 / PC 客户端：用 **Java 17 + JavaFX 21 + [Glavo/m3fx](https://github.com/Glavo/m3fx)**（Material 3 Expressive 组件库，底层是 [MonetFX](https://github.com/Glavo/MonetFX) 动态配色）重写的《弹棋》（Physics Chess）。
> 界面已按 **Android 版** 适配（首页模式卡、难度/胜负 chip、底部动作栏、对局里的大棋盘 + 顶部双方比分条 + 回合徽章 + 结算印章 + 底部横滑条）。

玩法与 Android 版、Kotlin 桌面版完全一致：8×8 棋盘上全是圆形刚体棋子，按住自己的子朝目标方向拖、松手把它甩出去；棋子互相碰撞**不会碎**，被撞出棋盘才出局。先把对方的王撞出去（擒王）或吃光对方所有棋子（全歼）就赢。

![主页（中文 · 跟随系统深色）](docs/img/java_home_auto.png)

## 这个版本有什么

- **三种对局**：人机（轻松 / 标准 / 凶狠）、同屏双人（本地热座）、**局域网联机**。
- **两种胜负条件**：擒王 `KILL_KING` / 全歼 `KILL_EM_ALL`，可选先后手（下方先出 / 上方先出）。
- **局域网自动发现**：同一 Wi-Fi / 交换机的另一台设备开出房间后，几秒内自动出现在「附近房间」列表里，点一下即加入；也支持手动填 IP 直连（跨网段 / 广播被拦时用）。
- **中 / English 全界面双语**：主页、联机大厅、对局中、结算面板、错误提示全部走 `I18n`，右上角一键切换（按钮上显示当前语言的原生名称：中 / EN），立即生效。
- **外观跟随系统深浅色**：`M3Theme.fromColorScheme(...)` 由 m3fx / MonetFX 生成 Material 3 整套色板；「跟随系统」在 Windows 上读注册表 `HKCU\Software\Microsoft\Windows\CurrentVersion\Themes\Personalize\AppsUseLightTheme`。
- **m3fx 官方控件**：`M3Button`（Filled / Tonal / Outlined / Text）、`M3IconButton`、`M3FilterChip`、`M3Text`、`M3TextField` + `M3TextInputLayout`、`M3Card`、`M3Dialog`（经 `M3OverlayPane`）、`M3SVGIcon`、`M3ScrollPane` 等；不再有自绘的 Swing 组件。
- **对局体验**：拖拽时棋子原地不动、只画瞄准环与力度；出手后棋子物理滑行、碰撞；出局有翻落动效；停不稳会自动判停；AI 有思考延迟；可暂停、认输、再来一局；比分板实时显示双方存活子力点数。
- **音效（与 Android 版同一套素材与触发点）**：出手 `whoosh`（下方 / 上方略变调）、判定胜负 `plum4`、结算欢呼 `crowd`。用 JDK 自带的 Java Sound（`javax.sound.sampled.Clip`）播放内嵌在 jar 里的 WAV，不需要额外安装或联网；机器没有可用音频设备时自动静默，不影响对局。
- **偏好持久化**：模式 / 难度 / 胜负条件 / 先后手 / 语言 / 昵称，存到 `%APPDATA%\PhysicsChess\prefs.properties`。

## 运行

### 方式一：直接用发布包（推荐，Windows x64）

```
dist\run.bat
```

`dist\` 里是：

| 文件 | 说明 |
| --- | --- |
| `run.bat` | 启动脚本：优先用 `runtime\bin\javaw.exe`（已 jlink 进 JavaFX / m3fx 模块），没有就退回 PATH 里的 `javaw` + `lib\` |
| `physics-chess-java.jar` | 可执行 jar（约 488 KB：本项目的类 + `sounds/` 下 3 个 WAV 音效，约 406 KB） |
| `lib\` | JavaFX 21（base / graphics / controls）、m3fx（1e49bb5）、MonetFX 0.4.0、JetBrains annotations 26.1.0 的 jar |
| `runtime\` | `jlink` 裁出来的 Windows x64 精简运行时（约 52 MB，含 `java.base`、`java.desktop`、`java.logging`、JavaFX 与 m3fx / MonetFX 模块） |

### 方式二：有 Java 17+

```bat
java --module-path dist\lib ^
     --add-modules javafx.controls,javafx.graphics,org.glavo.m3fx,org.glavo.monetfx ^
     -cp dist\physics-chess-java.jar dev.whale.physicschess.Main
```

（`Main` 不是 `Application` 子类，入口类是 `dev.whale.physicschess.Main`；`java -jar` 不能直接带模块路径参数，所以用上面的 `-cp` 形式。）

> 运行时的 jar 来自 Glavo/m3fx 仓库本地构建的 `m3fx-1e49bb5.jar`，以及其发布依赖 `MonetFX-0.4.0.jar`、OpenJFX 21 的 `*-win.jar`、JetBrains annotations。`runtime\` 是 Windows x64 二进制，已在 `.gitignore` 里忽略；它包含在发布压缩包 `PhysicsChess-Java-edition.zip` 里。

## 截图

| | |
| --- | --- |
| ![英文联机大厅](docs/img/java_lan_en.png) 英文界面 · 联机面板（自动发现 + 手动 IP） | ![英文对局](docs/img/java_game_en.png) 对局中（人机） |

## 目录结构

```
java-edition/
├─ dist/                         运行所需的产物（run.bat / jar / lib / runtime）
├─ docs/
│  ├─ img/                       界面截图
│  └─ REPORT.md                  期末报告：需求、设计、实现、测试、问题
├─ lib/                          编译期依赖（JavaFX 21 / m3fx / MonetFX）
├─ src/main/java/dev/whale/physicschess/
│  ├─ Main.java                  入口（Application.launch(AppFrame.class)）
│  ├─ AppFrame.java              主窗口（Stage/Scene）+ 页面切换 + 主题与语言
│  ├─ Match.java                 一局对局的参数（模式、难度、胜负条件、先后手）
│  ├─ Prefs.java                 偏好读写（Properties）
│  ├─ SoundFx.java               音效：用 javax.sound.sampled.Clip 播放内嵌 WAV（whoosh / plum4 / crowd）
│  ├─ LayoutDump.java            调试用：把当前页面控件矩形打到 out/layout.txt
│  ├─ core/                      纯 Java 游戏核心，不依赖 UI 框架
│  │  ├─ GameEngine.java         物理 + 回合 + 计分 + 胜负 + AI 出手
│  │  ├─ Piece.java / PieceType.java / Side.java
│  │  ├─ Rules.java              全部手感常量
│  │  ├─ Difficulty.java / GameMode.java / WinCondition.java
│  │  └─ FallFx.java / KillFx.java   动效时间戳
│  ├─ i18n/I18n.java             中英词典 + 当前语言
│  ├─ net/
│  │  ├─ Json.java               手写 JSON 解析/序列化（无第三方库）
│  │  ├─ LanMeta.java            房间元信息（胜负条件、先后手、房主昵称）
│  │  ├─ LanSession.java         TCP 47800 行式 JSON 协议，房主/客人两角色
│  │  ├─ LanDiscovery.java       UDP 47801 广播：LanAdvertiser 广告 / LanFinder 发现
│  │  ├─ LanEvent.java / LanListener.java   网络事件回调
│  └─ ui/                        JavaFX + m3fx 界面
│     ├─ HomeView.java           主页（对齐 Android HomeScreen）：模式卡、chip、语言
│     ├─ GameView.java           对局页：比分条、棋盘、底部横滑条、暂停/结算、联机同步
│     ├─ BoardView.java          棋盘 Canvas 绘制与拖拽输入（对齐 Android BoardView）
│     ├─ Tokens.java             由 M3Theme 色板派生的应用色 / 棋子配色（对齐 Android Theme.kt）
│     ├─ Icons.java              矢量图标（M3SVGIcon，Material 路径）
│     └─ Ui.java                 通用小工具（标签样式、M3Button 构造等）
├─ src/main/resources/sounds/    whoosh.wav / plum4.wav / crowd.wav（与 Android res/raw 同一套音效，转成 PCM WAV）
└─ src/test/java/dev/whale/physicschess/
   ├─ core/EngineSmokeTest.java  引擎自测（19 项）
   └─ net/LanDiscoveryTest.java  UDP 自动发现自测（14 项）
```

## 玩法与数值（三端一致）

| 项 | 值 |
| --- | --- |
| 棋盘 | 8×8 格，y 轴向下，棋子半径 0.44 格 |
| 出手 | 速度 = 拖拽位移（格）/ 秒；拖小于 0.22 格视为误触；上限 5.5 格 |
| 停稳 | 全场存活棋子速度都 ≤ 0.35 格/秒（`SETTLE_SPEED`）才可出手；低于 0.025 格/秒直接归零；低速持续 0.45 秒的兜底会强制清零，防止棋子挤在一起永远等不到「停稳」 |
| 碰撞 | 圆-圆弹性碰撞，恢复系数 0.5，每帧最多 6 个子步防穿模 |
| 出局 | 棋子中心滑出棋盘即出局（不是刚碰边就死） |
| 计分 | 出局子的点数记给对面：兵 5 / 车 30 / 马 25 / 象 20 / 后 50 / 王 100 |
| 质量（kg） | 兵 0.8 / 马 1.8 / 象 1.5 / 车 2.0 / 后 2.2 / 王 3.0 |
| 线阻尼 | 普通子 1.2，王 6.0（每死一个己方子还会再削一点王的阻尼） |
| AI 难度 | 轻松：偏角 ±14°、力度 ×0.82；标准 ±5° ×0.95；凶狠 ±1.5° ×1.06 |
| AI 出手 | 默认用己方最强子去撞对方最强子；18% 概率换成次强子去打对方王；自家王贴边危险时王亲自上；力度按「到目标距离 + 目标身后到边线的距离」配上阻尼反推。思考延迟 0.85 秒 |

## 从源码构建

需要 JDK 17+（本机用的是 `C:\Users\Lenovo\AppData\Local\AndroidDev\jdk-17.0.20.1+1`）与 `lib/` 下的依赖 jar。

```bat
cd crazychess\java-edition
dir /s /b src\main\java\*.java > out\sources.txt

javac -encoding UTF-8 -d out\classes --module-path lib ^
      --add-modules javafx.controls,javafx.graphics,org.glavo.m3fx,org.glavo.monetfx ^
      "@out\sources.txt"

xcopy /Y /I src\main\resources\sounds\*.wav out\classes\sounds\

jar --create --file dist\physics-chess-java.jar ^
    --main-class dev.whale.physicschess.Main -C out\classes .

rem 可选：打包一个自带精简运行时（Windows x64 产物）
jlink --module-path "<JDK>\jmods;lib" ^
      --add-modules java.base,java.desktop,java.logging,javafx.controls,javafx.graphics,org.glavo.m3fx,org.glavo.monetfx ^
      --strip-debug --no-header-files --no-man-pages --compress=2 --output dist\runtime
```

> 编译注意：源文件必须是无 BOM 的 UTF-8。Windows PowerShell 5 的 `Set-Content -Encoding UTF8` 会加 BOM，`javac` 会报「非法字符: '\ufeff'」。
> 运行时模块：`m3fx` 模块名为 `org.glavo.m3fx`，MonetFX 为 `org.glavo.monetfx`（自动传递依赖 `javafx.controls` / `javafx.graphics`）。
> 首次启动如果打不开窗口，可加 `-Dpc.trace=true` 看 `System.err` 的输入轨迹日志（`[trace] press … hit=…`）。

## 自测

```bat
javac -encoding UTF-8 -cp out\classes -d out\test-classes ^
      src\test\java\dev\whale\physicschess\core\EngineSmokeTest.java ^
      src\test\java\dev\whale\physicschess\net\LanDiscoveryTest.java

java -cp "out\classes;out\test-classes" dev.whale.physicschess.core.EngineSmokeTest
java -cp "out\classes;out\test-classes" dev.whale.physicschess.net.LanDiscoveryTest
```

- `EngineSmokeTest`（19 项）：开局 32 子、先手、出手与换手、过短不出手、未停稳不能再出手、物理 112 步停稳、`exportState` → `applyState` 往返一致、坏串被拒。
- `LanDiscoveryTest`（14 项）：同机广告 → 发现，房间名 / 规则 / 端口一致，`onChange` 回调，停广告后 TTL 过期消失，重启后能再次被发现。
- 音效（2026-12-23）：用 4 个 `Clip`（下方/上方出手 ×2 变调、判胜、欢呼）实测打开 / 重播 / 释放；应用内实测日志 `[trace] sound whoosh-bottom` → AI `whoosh-top`，终局 `decide` + `cheer` ×2（第二次在 1.6 秒后，对应结算弹窗前的两段欢呼）。

界面手工冒烟（本次实测）：首页中/英切换、三张模式卡、难度/胜负 chip、进入人机对局、拖拽出手（`[trace] handleShot PAWN … ok=true`）→ AI 回击 → 回合交还玩家、暂停/继续、LAN 建房（UDP offer 被 Node 探针收到）、用 `work\node-guest.mjs` 以 TCP 客人身份加入 → hello 握手 → 客人 bye → 主机判定获胜并弹出 m3fx 结算对话框、返回菜单。

后续 UI 调整的实测（2026-12-23）：

- 首页在 1040×840（scene 1026×803）下为两栏布局（左栏 430 宽、右栏 430 宽），窗口拉到 880×1040 时自动回到单列 560 滚动，再拉回即恢复。
- 同屏双人开局：底部的「下方」比分条带「出手」徽章；拖一个底部兵松手后，下方比分条文本变为「上方」并高亮、上方条变为「下方」；截图逐格取色验证棋盘旋转 180°（底排由紫色换为粉色、顶排反过来）。
- 平移验证：拖动底部横滑条向右 120 px 后，棋盘区域截图与拖前整块区域平移 120 px 的逐像素匹配率为 1.000（棋子与底板同步移动，错位已修）。

## 局域网联机

### 一、广播自动发现

走的是「客人广播 probe、房主单播应答 offer」：

1. 房主点「创建房间」→ 先 `LanSession.hostAndWait(...)` 监听 TCP **47800**，再开 `LanAdvertiser` 绑定 UDP **47801** 等 probe。
2. 客人大厅里一直开着 `LanFinder`：每 **1.2 秒**向广播地址（`255.255.255.255` 与各网卡的定向广播地址都发，某个网卡发不出去不影响其它网卡）的 47801 端口发一条：
   `{"t":"probe","v":1,"reply":<本端临时端口>}`
   客人用**临时端口**收应答（不用固定端口，同一台机器开两个实例也不会互抢）。
3. 房主收到 probe → 按来源地址单播回 offer：
   `{"t":"offer","v":1,"id":"<房间短码>","name":"<房主昵称>","port":47800,"kk":1,"bf":1}`
   （`kk` = 擒王 / `bf` = 下方先出）
4. 客人收到 offer → 按来源 IP 收进「附近房间」列表；超过 **5 秒**没再听到就自动移除。点一条即 `connect(host, 47800)` 进对局；点「刷新」会清空当前列表重新等。

### 二、手动 IP 直连

联机面板展开「手动连接」小面板，填 `192.168.x.x`（可带 `:端口`，默认 47800），点连接。适用于广播被路由器 / 防火墙挡掉或跨网段的情况。

### 三、对局同步：谁出手谁权威

1. 出手方本地 `shoot()` → 立即把 `{t:"shot", id, dx, dy}` 发给对方；对方本地也推演同一杆（锁输入，「同步中…」）。
2. 出手方这边等物理停稳（或有人认输 / 结束）→ 把完整状态 `exportState()` 发过去（`{"t":"state","s":"1|<分数1>|<分数2>|<b或t>|<over>|<winner>|..."}`, 一局约 400 字节）。
3. 对方 `applyState()` 覆盖整盘并解锁输入；有 6 秒兜底：等不到 `state` 也解锁（未到时无法继续出手，避免两边状态不一致）。

其它消息：`hello`（入座时互报昵称、胜负条件与先后手）、`resign`、`rematch`、`bye`。所有消息都是一行一个 JSON 对象，读线程按行拆。

### 四、可玩性提示

- 两台设备需在同一网段，且系统防火墙放行 `java.exe`（首次运行会弹窗，允许「专用网络」即可）。
- 自动发现依赖 UDP 广播；有些公司 Wi-Fi 开了 AP 隔离或屏蔽广播 → 用「以 IP 直连」。
- Android 版、Kotlin 桌面版与本 Java 版用的是同一套 TCP 协议与端口，可以互相联机。

## 界面设计说明

- 视觉完全按 Android 版：顶部品牌（王冠徽章 + 弹棋 / Physics Chess + 语言）、三张模式卡（人机对战 / 同屏双人 / 联机对战，选中态用容器色高亮，右侧有单选圆点）、说明文本、选项面板（难度、胜利条件、棋子颜色 · 决定先后手的 `M3FilterChip` 行）、底部主按钮「开始对局」。
- **首页自适应横屏**：窗口宽 > 高时自动切成两栏——左栏放品牌 + 说明 + 模式卡，右栏（圆角容器）放选项面板 + 开始按钮；窄高窗口（竖屏）仍保持原来的单列 560 居中滚动。拖动窗口改尺寸时会即时在两种布局间切换。
- 对局页：横屏时两栏（左：上下横滑条 + 1:1 棋盘；右：双方比分条 + 回合徽章 + 暂停），竖屏时单列；当前行动方高亮。棋盘为 `BoardView extends Region` + `Canvas`。
- **同屏双人自动转棋盘（带过渡动画）**：轮到上方玩家时棋盘整体旋转 180°（棋子坐标翻转、颜色对调），下方/上方的比分条与横滑条也跟着对调，所以坐着不动就能打自己这一方；轮到下方玩家时再转回来。切换时不是瞬间翻转，而是绕棋盘中心用 360 ms 的 easeInOutCubic 缓动转过去（BoardView.setFlipped → currentFlipAngle()，底板/格线/悬崖用 Canvas 变换旋转，棋子位置按角度走、字形保持正立）；旋转途中不接受点击/拖拽，半路再次切换会从当前角度接着转。联机模式仍按「自己执哪方」朝下显示。
- **平移不错位**：拖动横滑条（`PanBar`，±3.5/8 屏宽）时，棋盘底板与棋子用同一个平移量（`originX() + panPx()` / `toScreen`）一起移动，不再出现「板移一次、子移两次」的错位。
- `Tokens` 从 m3fx 的 `M3Theme.colorScheme()` 取色并派生棋盘配色（`board`、`boardEdge`、`grid`、`wall`、`aim`、`selection`、双方棋子 `face/rim/ink`），与 Android `Theme.kt` 的 `boardColors` 一致；深浅色自动跟随。
- 图标用 `M3SVGIcon` 的 Material 路径（`Icons.java`），缩放不失真。
- 双语通过 `I18n.t(key)` 查表；切语言时 `AppFrame.rebuildCurrent()` 重建当前页面（对局中不重建）。
- **普通文字颜色由 `Tokens` 决定，不再被 Modena 覆盖**：JavaFX 自带的 `.label { -fx-text-fill: -fx-text-background-color }` 会盖掉代码里的 `setTextFill()`；首页滚动容器为透明底设了 `-fx-background: transparent`，这个 ladder 颜色因此算成白色，浅色主题下全部文字会白到看不见。现在普通 `Label` 统一经 `Ui.plain()` 创建（去掉默认的 `label` 样式类、换成 `pc-label`），深浅色下的文字色都正常了。

## 已知限制

- 自动发现只在同一局域网（广播域）内有效；UDP 47801 被防火墙拦时只能手动 IP。
- **外观只跟随系统深浅色**：新 UI 不再提供首页的手动三态切换按钮（`AppFrame.cycleTheme()` 还留着，但界面没有入口）。
- 昵称最多 10 个字符；输入框会截断/拒绝超长输入。
- 音效没有单独的开关或音量滑杆（与 Android 版一致，跟随系统音量）；没有音频设备时静默。
- 一局只有一方能连（房主只接受第 1 个客人）；客人退出后需重新建房。
- 中文文字使用系统字体（Windows 上通常落到「微软雅黑」），没有内嵌字体文件。
- 偏好文件保存在 `%APPDATA%\PhysicsChess\prefs.properties`；写不进去时静默忽略（本次在受限沙箱里测试时就写不进去）。

## 相关文档

- 期末报告：[docs/REPORT.md](docs/REPORT.md)
- 上游 Android / Kotlin 桌面版：[../README.md](../README.md)
- m3fx：<https://github.com/Glavo/m3fx> · MonetFX：<https://github.com/Glavo/MonetFX>
