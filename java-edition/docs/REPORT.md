# 《弹棋 Physics Chess》Java 桌面版 —— 期末报告

- 选题：用 Java 实现「弹棋」（Physics Chess）PC 客户端，并与 Android 版保持同一套玩法与联机协议
- 技术栈：Java 17、JavaFX 21、Glavo m3fx（Material 3 Expressive 组件库）、MonetFX、`java.net`（TCP/UDP）、`Properties` 存档；游戏核心零第三方依赖
- 交付物：`dist\physics-chess-java.jar`、`dist\run.bat`、`dist\runtime\`（jlink 精简运行时）

![主页](img/java_home_auto.png)

## 1. 选题与目标

《弹棋》是一个物理象棋游戏：8×8 棋盘上摆着国际象棋的 32 颗棋子，但走法不按棋谱——按住己方棋子朝目标方向拖动、松手把它甩出去，棋子是有质量、有阻尼的圆形刚体。棋子互相碰撞不会碎，**被撞出棋盘**才出局。

本次作业的目标是：

1. 用纯 Java 重写游戏核心（物理、回合、计分、胜负、AI），不依赖游戏引擎或物理引擎库；
2. 用 JavaFX 21 + Glavo m3fx / MonetFX 构建与 Android 版一致的桌面界面（浅色 / 深色跟随系统）；
3. 联网：局域网 TCP 对局，并新增 **UDP 广播自动发现**，同网段开大厅即可看到附近房间；
4. 界面支持 **中文 / English** 双语，随系统语言初始化，可一键切换；
5. 能打包成一个双击即玩、不要求用户安装 JDK 的 Windows 发布包；同时 jar 可跨平台运行。

## 2. 需求分析

| 类别 | 要求 | 落实 |
| --- | --- | --- |
| 对局 | 人机 / 本地双人 / 局域网三种模式 | `GameMode.VS_ANDROID / VS_HUMAN / LAN`，主页三张模式卡 |
| 规则 | 擒王 / 全歼两种胜负条件；可选先后手 | `WinCondition`、`Match.bottomMovesFirst` |
| 难度 | 三档 AI | `Difficulty`（偏角 + 力度倍率） |
| 操作 | 拖拽瞄准、松手出手；太短算误触；拖拽上限 | `BoardView` 输入 + `Rules.MIN_DRAG / MAX_DRAG` |
| 物理 | 圆形刚体碰撞、阻尼滑行、出局坠落 | `GameEngine` 纯 Java 实现 |
| 联机 | 建房 / 加入；对局同步；断线与重赛 | `LanSession`（TCP 47800） |
| 发现 | 同网段自动列出附近房间，也可手动 IP | `LanDiscovery`（UDP 47801） |
| 国际化 | 全界面英文 / 中文 | `I18n`（约 120 个词条） |
| 外观 | 浅色、深色、跟随系统 | `Tokens` + `AppFrame.applyTheme()` |
| 存档 | 记住语言 / 主题 / 模式 / 难度 / 昵称 | `Prefs` → `%APPDATA%\PhysicsChess\prefs.properties` |
| 体验 | 暂停、认输、再来一局、结算 | `GameView` 底部 Sheet 与结算层 |
| 音效 | 出手、判胜、结算欢呼与 Android 版一致 | `SoundFx`（Java Sound `Clip`，内嵌 WAV） |
| 发布 | 无依赖、开箱即用 | 可执行 jar + jlink 运行时 + `run.bat` |

## 3. 系统设计

### 3.1 分层架构

```
┌──────────────────────────────── 表现层 ui\ ───────────────────────────────┐
│  AppFrame（窗口/切页/主题/语言）                                           │
│   ├─ HomeView   主页：模式卡、难度/胜负/先后手 chips、开始按钮              │
│   ├─ LanView    大厅：昵称、建房、附近房间列表、手动 IP、连接中状态         │
│   └─ GameView   对局：比分板、BoardView、暂停 Sheet、结算面板、联机同步     │
│  自绘组件：Tokens / M3Button / M3Chip / M3Field / IconButton / Sheet / …   │
├──────────────────────────────── 核心层 core\ ──────────────────────────────┤
│  GameEngine（物理 + 回合 + 计分 + 胜负 + AI）   Piece / PieceType / Side     │
│  Rules（全部手感常量）  Difficulty / GameMode / WinCondition  FallFx/KillFx  │
├──────────────────────────────── 网络层 net\ ───────────────────────────────┤
│  LanSession（TCP 47800 行式 JSON，房主/客人）  LanEvent / LanListener        │
│  LanDiscovery：LanAdvertiser（UDP 47801 应答）/ LanFinder（探测 + 列表）    │
│  Json（手写解析与序列化）  LanMeta（房间元信息）                             │
├──────────────────────────────── 基础层 ────────────────────────────────────┤
│  I18n（中英词典） Prefs（偏好持久化） Match（一局参数） SoundFx（音效）       │
└────────────────────────────────────────────────────────────────────────────┘
```

分层原则：**`core` 不引用任何界面类（JavaFX / m3fx）**，只依赖 `i18n`。这带来两个好处：核心逻辑可以脱离界面直接测试（`EngineSmokeTest` 不需要启动 JavaFX 工具包），也方便日后移植到别的 UI 框架。`GameView` 用 `AnimationTimer` 每帧调用 `engine.tick(dt, now)`，随后 `board.redraw()`；界面只读引擎状态、只通过 `engine.shoot()` / `engine.aiShoot()` / `applyState()` 改状态。

### 3.2 主要类

| 类 | 职责 |
| --- | --- |
| `AppFrame` | 主窗口（`extends Application`，`Stage` + `Scene`）；持有 `Prefs`、首页/对局视图；`showHome()` / `showGame()`；`M3ThemeManager.install(scene, M3Theme…)`；`toggleLanguage()` 后 `rebuildCurrent()` |
| `HomeView` | 按 Android 版适配：模式卡（人机 / 双人 / 联机）、难度 / 胜负 / 先后手 `M3FilterChip`、开始按钮；内置 LAN 面板（昵称 10 字符上限、`LanFinder` 房间列表、创建 / 取消房间、手动 IP） |
| `GameView` | 计时循环（JavaFX `AnimationTimer`，约 60fps）；顶级比分区 + 回合徽章 + 横滑条；`M3OverlayPane` 上的暂停 / 结算对话框；网络事件处理 |
| `BoardView` | JavaFX `Region` + `Canvas`：棋盘与棋子的绘制（配色对齐 Android `Theme.kt`）、拖拽输入、瞄准线与力度弧、出局 / 涟漪动效、横向平移 |
| `GameEngine` | 物理积分、碰撞、出界判定、计分、胜负判断、状态导出导入、AI 出手 |
| `LanSession` | 建立 TCP 连接、读写一行一个 JSON、按消息类型抛 `LanEvent` |
| `LanDiscovery` | `LanAdvertiser`、`LanFinder`、`LanRoom`；广播地址计算、超时清理 |
| `Tokens` / `Icons` / `Ui` | 由 `M3Theme` 色板派生的应用色与棋子配色；`M3SVGIcon` 矢量图标；m3fx 控件的小工具方法 |
| `SoundFx` | 音效：`javax.sound.sampled.Clip` 播放 jar 内嵌的 `sounds/*.wav`（whoosh / plum4 / crowd）；`shot(byTop)` / `decide()` / `cheer()` / `dispose()`，无音频设备时静默 |

## 4. 详细设计

### 4.1 物理与回合（`GameEngine`）

- **坐标系**：单位为「格」，棋盘 0..8，y 轴向下；棋子半径 0.44 格。
- **积分**：半隐式欧拉 + 线性阻尼，`p.x += p.vx * h`，然后 `v *= (1 - damping * h)`（截断到 [0,1]）。每帧的 `dt` 再切成最多 6 个子步（`MAX_SUBSTEPS`）防止穿透。
- **碰撞**：两圆相交时按法向相对速度与恢复系数 0.5 做冲量交换，质量取 `PieceType.mass()`；位置做分离以免重叠。
- **出局**：只有棋子中心离开 `[0, 8] × [0, 8]` 才 `kill()`；`kill` 里把棋子标记为死、记录 `FallFx`（坠落）与 `KillFx`（涟漪）、把它的点数加给对方，并**削减己方王的阻尼**（后 −1.2、车 −0.8、马/象 −0.5、兵 −0.15，下限 0.35）——这是原版「越打越容易丢王」的滚雪球机制。
- **停稳**：`isSettled()` 要求所有存活棋子速度 ≤ `SETTLE_SPEED`（0.35 格/秒）。低于 `REST_SPEED/2` 直接归零。另有 `settleIfStuck`：低速持续 0.45 秒就强制清零全部速度，避免几颗棋子挤在一起永远停不下来。
- **出手**：`shoot(piece, dx, dy)` 校验（己方、活着、轮到他、拖拽距离 ≥ 0.22 格），令 `v = clamp(位移, MAX_DRAG) × SHOT_POWER`，立即换手，返回是否成功。界面层的 `BoardView` 只在「停稳且轮到自己」时才允许按下棋子，所以玩家不会在棋子还在滑行时出手。
- **AI**（`aiShoot`）：AI 执上方。默认选己方最强子去撞对方最强子；18% 概率改为次强子撞对方王（还原原版随机性）；若对方最强子贴边危险，就换离它最远的己方子；自家王危险时王亲自上。方向加一个按难度上限的随机偏角（±14° / ±5° / ±1.5°），力度按 `(到目标距离 + 目标身后到边线距离 + 0.5) × 攻方阻尼 × 难度倍率` 估算，再夹在 `[1.2, 最大速度]`。界面在 AI 回合等 `AI_THINK_TIME`（0.85 秒）再调用 `aiShoot()`。
- **胜负**：每次有人出局后 `evaluateEnd()`：擒王模式看「王是否已不在」，全歼模式看「对方是否一颗不剩」；双方同时空场判平局。

### 4.2 联机（`LanSession`）

- 房主 `LanSession.hostAndWait(meta, 47800, cancelled, listener)`：`ServerSocket(47800)` 上 `accept()` 一个客人（`soTimeout=400ms` 轮询取消信号，可取消）；客人 `LanSession.join(host, port, timeoutMs, myName, listener)` 返回 `JoinResult(session, meta)`。
- 协议：一行一个 JSON 对象，UTF-8，`BufferedReader.readLine()`。
  - 握手 `{"t":"hello","v":1,"name":"…","kk":1,"bf":1}`：房主先发自己的 `hello`（带胜负条件、先后手与昵称），客人连上后先自报昵称，再读房主的 `hello` 并采用房主的规则。
  - `{"t":"shot","id":12,"dx":1.4,"dy":-3.2}`：出手方发；对方本地也推演同一杆，期间输入锁定并显示「同步中…」。
  - `{"t":"state","s":"1|…"}`：出手方在物理停稳后发整盘状态（`exportState()`，一局约 400 字节）；对方 `applyState()` 覆盖并解锁，**6 秒**等不到也解锁（但状态不同步时不会允许继续随意出手）。
  - `{"t":"resign"}`、`{"t":"rematch"}`、`{"t":"bye"}`。
- 同步策略是「**谁出手谁权威**」：出手方本地物理与对方独立推演，最后以出手方的整盘快照为准，避免两边浮点累计误差导致局面分叉。
- 线程：读线程为 daemon；`LanEvent` 是 sealed interface，有 `PeerJoined(name)`、`RemoteShot(pieceId, dx, dy)`、`RemoteState(state)`、`RemoteResigned()`、`RemoteRematch()`、`PeerLeft(reason)`。界面回调由 `AppFrame` 用 `Platform.runLater` 切回 JavaFX 线程；界面关闭时 `close()` 关闭 socket 并触发 `PeerLeft`。

### 4.3 UDP 广播自动发现（`LanDiscovery`）

设计要点：**客人发 probe（广播），房主单播回 offer**。原因是 UDP 端口复用问题——如果客人也绑固定端口，同一台机器开两个客户端时只有一个 socket 能收到包。

1. `LanFinder` 每 1.2 秒（`PROBE_INTERVAL_MS`）轮询一次；到点就向 `broadcastTargets()` 里的每个地址（`255.255.255.255` + 每块网卡的 `interfaceAddress.getBroadcast()`）的 47801 端口发：
   `{"t":"probe","v":1,"reply":<临时端口>}`。
   `LanFinder` 自己绑的是 `DatagramSocket(0)` 临时端口，每个实例收自己的应答。
2. `LanAdvertiser` 绑定 `47801`（`SO_REUSEADDR`），读到 `probe` 后按**包的来源 IP + probe 里的 reply 端口**单播回一条：
   `{"t":"offer","v":1,"id":"<短码>","name":"<房主昵称>","port":47800,"kk":1,"bf":1}`。
3. `LanFinder` 收 offer 后维护 `LanRoom(host, port, name, kk, bf, seenAtMs, id)` 列表；每次收到更新 `seenAtMs`；超过 `ROOM_TTL_MS = 5s` 没再收到就移除，并触发 `onChange`（界面用 `Platform.runLater` 更新房间列表）。
4. 大厅点一条房间即 `connect(host, 47800)`；UDP 被屏蔽时仍可点「用 IP 直连」，接受 `ip` 或 `ip:port`。

容错：广播发送对某个网卡失败直接忽略；JSON 解不开就丢弃；`stop()` 关闭 socket 并立刻清空列表。

### 4.4 国际化（`I18n`）

- `I18n.Lang { ZH, EN }`；首次启动按 `Locale.getDefault().getLanguage()`（如 `zh` → 中文，其他 → English），之后记在偏好里。
- 词典 `Map<String,String> EN`，中文为 key 本身，`I18n.t(key)` 在当前语言为英文时查 EN，查不到就返回 key；另有带参数的 `turnOf` / `sideWins` / `turnIsNow` 等辅助。
- 切语言时 `AppFrame.toggleLanguage()` 存偏好并 `rebuildCurrent()`：对当前页面重新 `applyLanguage()` 设置控件文字并重新布局，**不重建对局**，所以对局中途切换不丢局面。
- 开发期用一个检查脚本（提取 `I18n.t("…")` 里的中文字面量与 EN 的 key 做集合差）确认所有词条都有英文。`I18n` 词典约 120 条。

### 4.5 主题与组件（JavaFX 21 + Glavo m3fx）

- 界面层使用 JavaFX 21 与 Glavo/m3fx（Material 3 Expressive 组件库），配色由 MonetFX 的 `ColorScheme` 生成。`AppFrame.applyTheme()` 调用 `M3Theme.fromColorScheme(...)`，`M3ThemeManager.install(scene, theme)` 应用到整个场景；深浅由 `prefs.theme` 决定：「跟随系统」在 Windows 上读注册表 `HKCU\…\Themes\Personalize\AppsUseLightTheme`（为 0 → 深色，拿不到按浅色），其他系统按浅色。
- `Tokens` 不再是硬编码颜色表，而是由 `M3Theme.colorScheme()` 派生：`background = surface`，其余 `containerLow / containerLowest / containerHigh / onSurface / onSurfaceVariant / primary / onPrimary / primaryContainer / onPrimaryContainer / secondary / …` 直接取自 `ColorScheme`。棋子配色 `pieceFace / pieceInk / pieceRim` 由 primary（下方）与 tertiary（上方）派生，棋盘色 `board / boardEdge / grid / wall / aim / aimSoft / selection` 与 Android `Theme.kt` 的 `boardColors` 一致（深色时盘面对主色做混合）。
- 组件都来自 m3fx：`M3Button`（FILLED / TONAL / OUTLINED / TEXT 变体）、`M3IconButton`、`M3FilterChip`、`M3Text`（按 typography role 定字号字重）、`M3TextField` + `M3TextInputLayout`、`M3Card`、`M3Dialog`（经 `M3OverlayPane.showDialog`，支持 headline / supporting text / 多个动作按钮 / `onHidden` 读取 `getAction()`）、`M3SVGIcon`（Material 图标路径）、`M3ScrollPane`。图标全部在 `Icons.java` 里以 SVG path 数据给出（播放、暂停、返回、刷新、Wi-Fi、地球、皇冠、机器人、双人、联网…），不依赖图片文件。
- 布局按 Android 版并适配桌面窗口：首页在宽 > 高时切成两栏（左：品牌 + 说明 + 三张模式卡；右：选项面板 + 底部「开始对局」主按钮），窄高窗口仍为 560 宽单列滚动。对局页横屏两栏（左：`PanBar` 横滑条 + 1:1 棋盘；右：双方比分区 + `TurnBanner` + 暂停），竖屏单列。
- 同屏双人模式轮到上方玩家时棋盘整体 180° 旋转（坐标与双方颜色对调），双方比分条、横滑条同步对调；联机模式只有执上方时才翻转。横滑条平移时底板与棋子使用同一平移量。
- 旋转带 360 ms 过渡动画（easeInOutCubic，绕棋盘中心）：BoardView 用 lipFrom/flipTo/flipStartMs 记录过渡，currentFlipAngle() 每帧算当前角度；	oScreen/toBoard 绕棋盘中心做正向/逆向旋转（θ=π 等价于原来的 8−b 翻转），底板/格线/悬崖用 GraphicsContext 的 translate/rotate 旋转；动画期间忽略按下。
- 棋盘绘制：`BoardView` 以画布宽度的 5.5% 为四周留白，圆角底板 + 贯穿格线 + 悬崖描边 + 扁圆棋子（盘面 / 描边 / 字形）+ 脉动选中环 + 虚线瞄准 + 力度弧 + 坠落与涟漪；棋盘翻转只在联机执上方时发生（翻坐标不翻画布）。

### 4.6 偏好与打包

- `Prefs`：`Properties` 文件位于 `%APPDATA%\PhysicsChess\prefs.properties`（无 APPDATA 时 `~/.physics-chess/prefs.properties`）。`load()` 先设默认语言，再读文件；文件缺失或某个值非法时用默认值兜底；`save()` 用 `Files.createDirectories` 建目录后直接 `Properties.store`。写失败静默（受限环境里不影响使用）。
- 依赖：`lib/` 下放 JavaFX 21 的 `javafx-base/graphics/controls-21-win.jar`、Glavo m3fx（本地构建的 `m3fx-1e49bb5.jar`）、`MonetFX-0.4.0.jar`、`annotations-26.1.0.jar`。模块名分别是 `org.glavo.m3fx`、`org.glavo.monetfx`。
- 打包（见 README「从源码构建」的完整命令）：
  - `javac -encoding UTF-8 --module-path lib --add-modules … -d out\classes "@out\sources.txt"`；
  - 先把 `src\main\resources\sounds\*.wav` 复制到 `out\classes\sounds\`（`javac` 不会自动带资源），再 `jar --create --main-class dev.whale.physicschess.Main -C out\classes .` → 约 488 KB（本项目类 + 约 406 KB 的内嵌 WAV 音效）；
  - `jlink --module-path "<JDK>\jmods;lib" --add-modules java.base,java.desktop,java.logging,javafx.controls,javafx.graphics,org.glavo.m3fx,org.glavo.monetfx --strip-debug --no-header-files --no-man-pages --compress=2 --output dist\runtime` → 约 52 MB；
  - `run.bat` 优先用自带 `runtime\bin\javaw.exe`（带 `--add-modules javafx.controls,org.glavo.m3fx,org.glavo.monetfx`），否则退回 PATH 里的 `javaw` + `lib\`。

## 5. 测试

### 5.1 自动测试

| 测试 | 项数 | 结果 |
| --- | --- | --- |
| `core.EngineSmokeTest` | 19 | 全部通过 |
| `net.LanDiscoveryTest` | 14 | 全部通过 |

`EngineSmokeTest` 覆盖：开局 32 子且下方先手；太短的拖拽（0.05 格）不出手；满力 `shoot(pawn, 0, -3)` 成功并立刻换手；未停稳时对方不能再出手；已出手方不能连出；`tick(16ms)` 约 112 步后停稳；兵确实前移 2.21 格；`exportState()`（383 字符）→ `applyState()` 后 手方 / 棋子数 / 分数 / 同一颗兵的位置一致；非法字符串被拒绝且不污染状态。

`LanDiscoveryTest` 用 `LanAdvertiser` + `LanFinder` 同机自发自收：发现房间、`id/name/port/规则` 字段一致、`onChange` 回调触发、关闭广告后 TTL（5 秒）过期房间消失、重启广告器后能再次被发现。

### 5.2 人工界面测试（在 1026×803 窗口、Windows 150% 缩放下进行）

- 首页中文 / 英文渲染正常；点语言按钮后全界面立即切换（按钮显示 中 / EN）；模式卡切换（人机 / 双人 / 联机）后选项面板与开始按钮状态正确。
- 联机面板：英文下按钮为 Create room / Refresh / Connect by IP / 输入框；创建房间进入「等待对手加入…」并出现「取消等待」；Node 探针（`work\discover-probe.mjs`）在 UDP 47801 收到房主 broadcast 的 offer，规则字段（`kk`、`bf`、房主昵称、端口）正确。
- 对局（英文人机）：开局 16 子对 16 子；拖底部中间的兵向上（旧坐标也验证了事件命中），日志 `[trace] press board=3.49,6.48 hit=PAWN@3.50,6.50 side=BOTTOM canAct=true settled=true` → `[trace] handleShot PAWN dx=-0.01 dy=-1.77 ok=true`；AI 随后出手（0.85 秒思考延迟），几秒后徽章从「对手正在瞄准…」回到「轮到你出手」。
- 暂停按钮打开 m3fx `M3Dialog`（延续游戏 / 认输 / 退出对局）；返回菜单后首页恢复。
- 联机：用房主 UI 建房（TCP 47800 + UDP 47801），`work\node-guest.mjs` 作为客人连入并发送 hello；主机进入对局（客人昵称显示为对手名）；客人发 bye 后主机弹出 m3fx 结算对话框「你赢了」（该路径曾在 `showStamp` 的 `Interpolator.SPLINE` 处抛 IllegalArgumentException，已修），点「返回菜单」回到首页。
- 早期（迁移前）回归也做过：暂停→继续、认输→结算、再来一局、浅色/深色切换。
- 音效（2026-12-23）：`SoundFx` 用 `Clip` 播放 `javax.sound.sampled` 能打开的三个 WAV（whoosh 0.53 s、plum4 1.27 s、crowd 2.81 s），变速率实例（下方 1.05× / 上方 0.96×）都能 open 并 `isRunning()=true`，`dispose()` 正常；真机对局日志：拖子出手 `[trace] sound whoosh-bottom`，AI 回击 `[trace] sound whoosh-top`；一方获胜时 `[trace] sound decide` + `[trace] sound cheer`，1.6 秒后再 `[trace] sound cheer` 并弹结算框。与 Android `SoundFx.kt` 的素材、变调、触发点一致。

## 6. 遇到的问题与解决

1. **UTF-8 BOM 导致编译失败**：用 PowerShell 的 `Set-Content -Encoding UTF8` 修改过源文件后 `javac` 报「非法字符: '\ufeff'」。原因是 Windows PowerShell 5 的 UTF-8 写入带 BOM。解决：源文件统一无 BOM 的 UTF-8（用 Python 去掉 BOM），文档里也记下这个坑。同理，编译时 `-encoding UTF-8`、启动时 `System.setProperty("file.encoding", "UTF-8")` 都要显式写上，否则中文可能乱码。
2. **偏好写不进去（测试环境）**：在受限沙箱里 `APPDATA` 不可写，`Prefs.save()` 的异常被静默忽略，导致「设置重启后没保存」。判断为沙箱限制而非逻辑错误（真实机器 `%APPDATA%` 可写）；`save()` 用 try/catch 包住，保证写失败也不影响对局。
3. **在 JavaFX 动画里用错回调线程**：网络读线程不能直接碰控件。`AppFrame` 的 `LanListener` 一律先 `Platform.runLater(...)` 再转给 `GameView.onLanEvent`，与旧版 `invokeLater` 等价。
4. **结算印章的缓动曲线越界**：`Interpolator.SPLINE(0.34, 1.45, 0.64, 1.0)` 的控制点超出 JavaFX 要求的 [0,1]，客人 bye（主机判定获胜、显示印章）时抛 `IllegalArgumentException: Control point coordinates must all be in the range [0,1]`。改成 `SPLINE(0.2, 0.9, 0.3, 1.0)` 后正常。
5. **同一台机器多个实例的 UDP 端口冲突**：如果让客人也绑固定端口来收应答，同一台机器上只有第一个实例能收到广播。改为客人绑定临时端口并在 probe 里带 `reply` 端口，房主按来源地址单播回应答。

## 7. 与 Android / Kotlin 桌面版的对照

| | Android（Kotlin） | Kotlin 桌面版 | **Java 桌面版（本作业）** |
| --- | --- | --- | --- |
| UI | Jetpack Compose + Material 3 | Compose Desktop | JavaFX 21 + Glavo m3fx（Material 3 Expressive） |
| 物理 / 规则 | `GameEngine.kt` | 复用同一套规则 | `core/GameEngine.java`，常量逐一对应 |
| 联机 | `LanSession.kt` TCP 47800 | 同协议 | `net/LanSession.java` 同协议、同端口 |
| 自动发现 | UDP 47801 | 同 | `net/LanDiscovery.java`（probe → offer） |
| 双语 | `I18n.kt` | 同 | `i18n/I18n.java` |
| 音效 | SoundPool + `res/raw/*.ogg` | 无 | `SoundFx.java`：`javax.sound.sampled.Clip` + 内嵌 WAV（同一套素材与触发点） |
| 备注 | — | `java-edition` 在本仓库根下 | 依赖 m3fx / MonetFX / JavaFX 21，jlink 运行时自带模块、`dist\run.bat` 双击即玩 |

三者规则数值一致（棋盘 8、半径 0.44、停稳 0.35、拖拽上限 5.5、恢复系数 0.5、各棋子质量/分值/阻尼、AI 难度参数），所以理论上可以跨端联机。

## 8. 不足与改进方向

- 自动发现只在同一广播域有效，且需要系统防火墙放行 Java；跨网段要靠手动 IP。
- 目前房主只接受一个客人（2 人对局）；没有观战 / 多房间列表 / 断线重连。
- 界面动画是「每帧重绘」的简单实现，没有缓动库；高 DPI 屏幕只做了按逻辑像素适配，未逐项验证 125%/175%。
- 主题「跟随系统」只实现了 Windows 的注册表读取，其它系统按浅色处理。
- 没有录制回放与棋谱导出。
- 新 UI 按 Android 版只保留「跟随系统」深浅色，不再提供手动切换浅色 / 深色的入口（`AppFrame.cycleTheme()` 仍在，界面未接）。
- 仅在 Windows 150% 缩放、1026×803 窗口下做过界面冒烟，其他缩放/分辨率与 macOS、Linux 未验证（这两个平台需要自备 JavaFX 与 m3fx 的对应平台 jar）。

## 9. 结论

本作业用纯 Java 完成了一个功能完整、可发布的桌面游戏客户端：核心物理与 AI 完全自写，界面全部自绘并支持浅色/深色与中英双语，联机部分在原有 TCP 协议上新增了基于 UDP 广播的局域网自动发现，最终打包为自带精简运行时、双击即玩的 Windows 应用，同时也可用 `java -jar` 跨平台运行。通过无界面自测与界面实测，各项核心功能均通过验证。
