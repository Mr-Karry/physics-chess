# 弹棋 Physics Chess · Java 桌面版

> 期末作业 / PC 客户端：用 **Java 17 + Swing + Java2D** 重写的《弹棋》（Physics Chess）。
> 零第三方依赖，`dist\run.bat` 双击即玩（自带裁剪过的 Java 运行时，不用装 JDK）。

玩法与 Android 版、Kotlin 桌面版完全一致：8×8 棋盘上全是圆形刚体棋子，按住自己的子朝目标方向拖、松手把它甩出去；棋子互相碰撞**不会碎**，被撞出棋盘才出局。先把对方的王撞出去（擒王）或吃光对方所有棋子（全歼）就赢。

![主页（中文 · 深色）](docs/img/java_home_auto.png)

## 这个版本有什么

- **三种对局**：人机（轻松 / 标准 / 凶狠）、同屏双人（本地热座）、**局域网联机**。
- **两种胜负条件**：擒王 `KILL_KING` / 全歼 `KILL_EM_ALL`，可选先后手（下方先出 / 上方先出）。
- **局域网自动发现**：同一 Wi-Fi / 交换机的另一台设备开出房间后，几秒内自动出现在「附近房间」列表里，点一下即加入；也支持手动填 IP 直连（跨网段 / 广播被拦时用）。
- **中 / English 全界面双语**：主页、联机大厅、对局中、结算面板、错误提示全部走 `I18n`，右上角一键切换，立即生效。
- **三态外观**：跟随系统 / 浅色 / 深色。主题色由自绘的 `Tokens` 提供，参照 Material 3 Expressive 的语言（大圆角、药丸按钮、chip、底部 Sheet、矢量图标）。
- **对局体验**：拖拽时棋子原地不动、只画瞄准环与力度；出手后棋子物理滑行、碰撞；出局有翻落动效；停不稳会自动判停；AI 有思考延迟；可暂停、认输、再来一局；比分板实时显示双方存活子力点数。
- **偏好持久化**：模式 / 难度 / 胜负条件 / 先后手 / 语言 / 主题 / 昵称，存到 `%APPDATA%\PhysicsChess\prefs.properties`。

## 运行

### 方式一：直接用发布包（推荐，Windows）

```
dist\run.bat
```

`dist\` 里是：

| 文件 | 说明 |
| --- | --- |
| `run.bat` | 启动脚本：优先用 `runtime\bin\javaw.exe`，没有就退回 PATH 里的 `javaw` |
| `physics-chess-java.jar` | 可执行 jar（约 145 KB） |
| `runtime\` | `jlink` 裁出来的精简运行时（只含 `java.desktop`，约 44 MB） |

> 运行时是拿 JDK 17 生成的 Windows x64 运行时；macOS / Linux 上请用「方式二」自备 JDK 17+ 运行同一个 jar。
> 仓库里不收录 `runtime\`（44 MB 的二进制，已在 `.gitignore` 里忽略）：它包含在发布压缩包
> `PhysicsChess-Java-edition.zip` 里；从仓库源码跑时请用「方式二」，或按「从源码构建」一节用 `jlink` 自己生成。

### 方式二：有 Java 17 及以上

```
java -jar dist\physics-chess-java.jar
```

界面完全自绘（系统 LookAndFeel 只是兜底），Windows / macOS / Linux 都能跑。

## 截图

| | |
| --- | --- |
| ![英文主页与联机大厅](docs/img/java_lan_en.png) 英文界面 · 联机大厅（自动发现 + 手动 IP） | ![浅色主题](docs/img/java_light.png) 浅色主题 |
| ![对局](docs/img/java_game_en.png) 对局中（人机） | ![拖拽后的棋盘](docs/img/java_game_after_drag.png) 拖出一子后的棋盘 |

## 目录结构

```
java-edition/
├─ dist/                         运行所需的产物（run.bat / jar / runtime）
├─ docs/
│  ├─ img/                       界面截图
│  └─ REPORT.md                  期末报告：需求、设计、实现、测试、问题
├─ src/main/java/dev/whale/physicschess/
│  ├─ Main.java                  入口
│  ├─ AppFrame.java              主窗口 + 页面切换（主页 / 大厅 / 对局）+ 主题与语言
│  ├─ Match.java                 一局对局的参数（模式、难度、胜负条件、先后手）
│  ├─ Prefs.java                 偏好读写（Properties）
│  ├─ LayoutDump.java            调试用：把当前页面控件矩形打到 stdout
│  ├─ core/                      纯 Java 游戏核心，不依赖 Swing
│  │  ├─ GameEngine.java         物理 + 回合 + 计分 + 胜负 + AI 出手
│  │  ├─ Piece.java / PieceType.java / Side.java
│  │  ├─ Rules.java              全部手感常量
│  │  ├─ Difficulty.java / GameMode.java / WinCondition.java
│  │  └─ FallFx.java / KillFx.java   动效时间戳
│  ├─ i18n/I18n.java             中英词典（约 120 条）+ 当前语言
│  ├─ net/
│  │  ├─ Json.java               手写 JSON 解析/序列化（无第三方库）
│  │  ├─ LanMeta.java            房间元信息（胜负条件、先后手、房主昵称）
│  │  ├─ LanSession.java         TCP 47800 行式 JSON 协议，房主/客人两角色
│  │  ├─ LanDiscovery.java       UDP 47801 广播：LanAdvertiser 广告 / LanFinder 发现
│  │  ├─ LanEvent.java / LanListener.java   网络事件回调
│  └─ ui/                        Swing 自绘组件
│     ├─ HomeView.java           主页：模式卡、难度/胜负/先后手 chip、开始按钮
│     ├─ LanView.java            大厅：昵称、建房、附近房间、手动 IP
│     ├─ GameView.java           对局页：棋盘、比分板、暂停、结算、联机同步
│     ├─ BoardView.java          棋盘绘制与拖拽输入
│     ├─ Tokens.java             颜色 / 圆角 / 字体 / 深色浅色
│     ├─ M3Button.java / M3Chip.java / M3Field.java / IconButton.java
│     ├─ ModeCard.java / Sheet.java / Wrap.java / TLabel.java
│     ├─ Icons.java / Icon.java  自绘矢量图标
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

需要 JDK 17+（本机用的是 `C:\Users\Lenovo\AppData\Local\AndroidDev\jdk-17.0.20.1+1`）。

```bat
cd crazychess\java-edition
dir /s /b src\main\java\*.java > out\sources.txt
javac -encoding UTF-8 -d out\classes "@out\sources.txt"

jar --create --file dist\physics-chess-java.jar ^
    --main-class dev.whale.physicschess.Main -C out\classes .

rem 可选：打包一个自带精简运行时（Windows x64 产物）
jlink --add-modules java.desktop --strip-debug --no-header-files --no-man-pages ^
      --compress=2 --output dist\runtime
```

> 编译注意：源文件必须是无 BOM 的 UTF-8。Windows PowerShell 5 的 `Set-Content -Encoding UTF8` 会加 BOM，`javac` 会报「非法字符: '\ufeff'」。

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

## 局域网联机

### 一、广播自动发现（新增）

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

大厅里展开「以 IP 直连」小面板，填 `192.168.x.x`（可带 `:端口`，默认 47800），点连接。适用于广播被路由器 / 防火墙挡掉或跨网段的情况。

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

- 视觉参照 Material 3 Expressive：`Tokens` 定义背景 / 表面 / 前景 / 主色 / 描边 / 错误等一套语义色，浅色与深色各一套；三态主题（跟随系统 / 浅色 / 深色）由 `AppFrame.applyTheme()` 选择，「跟随系统」在 Windows 上读注册表 `HKCU\Software\Microsoft\Windows\CurrentVersion\Themes\Personalize\AppsUseLightTheme`（拿不到时按浅色处理）。
- `M3Button`（Filled / Tonal / Outlined / Text / Danger 五种语气，药丸形）、`M3Chip`（选中态有底与对勾）、`M3Field`（圆角输入框）、`IconButton`（40px 热区）、`Sheet`（底部弹出的半透明遮罩 + 圆角面板），都是 `JComponent` 自绘，支持 hover / press / focus。
- 图标全部是 `Graphics2D` 路径绘制（播放、暂停、返回、刷新、复制、Wi-Fi、地球、太阳/月亮等），不依赖图片资源，缩放不失真。
- 双语通过 `I18n.t(key)` 查表；切语言时 `AppFrame.rebuildCurrent()` 重设文字并重排（不重建对局）。

## 已知限制

- 自动发现只在同一局域网（广播域）内有效；UDP 47801 被防火墙拦时只能手动 IP。
- 昵称最多 10 个字符；输入框会截断/拒绝超长输入。
- 一局只有一方能连（房主只接受第 1 个客人）；客人退出后需重新建房。
- 中文文字使用系统字体（Windows 上通常落到「微软雅黑」），没有内嵌字体文件。
- 偏好文件保存在 `%APPDATA%\PhysicsChess\prefs.properties`；写不进去时静默忽略（本次在受限沙箱里测试时就写不进去）。

## 相关文档

- 期末报告：[docs/REPORT.md](docs/REPORT.md)
- 上游 Android / Kotlin 桌面版：[../README.md](../README.md)
