package dev.whale.physicschess.i18n;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 界面语言与中英词典（Java 版）。
 *
 * <p>翻译的做法：<b>用中文原文当 key</b>，查不到就原样返回，新增文案永远不会炸。</p>
 *
 * <p>这个类的词典由构建脚本从 Android/Kotlin 版的 I18n.kt 生成，保证两端文案一致；
 * 运行时用 {@link #setLang(Lang)} 切换，通过 {@link #onChange(Runnable)} 注册的监听器会收到通知。</p>
 */
public final class I18n {

    /** 支持的语言。 */
    public enum Lang {
        ZH("zh", "中文"),
        EN("en", "English");

        private final String code;
        private final String nativeName;

        Lang(String code, String nativeName) {
            this.code = code;
            this.nativeName = nativeName;
        }

        public String code() {
            return code;
        }

        public String nativeName() {
            return nativeName;
        }

        public static Lang fromCode(String code) {
            for (Lang l : values()) {
                if (l.code.equalsIgnoreCase(code == null ? "" : code)) {
                    return l;
                }
            }
            return ZH;
        }

        /** 系统语言是英文就用英文，其余一律中文。 */
        public static Lang fromLocale(String languageTag) {
            String l = languageTag == null ? "" : languageTag.toLowerCase();
            return l.startsWith("en") ? EN : ZH;
        }
    }

    private static volatile Lang lang = Lang.ZH;
    private static final List<Runnable> LISTENERS = new CopyOnWriteArrayList<>();
    private static final Map<String, String> EN = buildEn();

    private I18n() {
    }

    public static Lang lang() {
        return lang;
    }

    public static boolean isEn() {
        return lang == Lang.EN;
    }

    public static void setLang(Lang next) {
        if (next == null || next == lang) {
            return;
        }
        lang = next;
        for (Runnable r : LISTENERS) {
            try {
                r.run();
            } catch (RuntimeException ignored) {
                // 单个监听器出错不影响其它监听器
            }
        }
    }

    public static void toggle() {
        setLang(lang == Lang.EN ? Lang.ZH : Lang.EN);
    }

    public static void onChange(Runnable listener) {
        LISTENERS.add(listener);
    }

    public static void removeOnChange(Runnable listener) {
        LISTENERS.remove(listener);
    }

    /** 中文原文 → 当前语言。查不到就原样返回。 */
    public static String t(String zh) {
        if (zh == null || lang != Lang.EN) {
            return zh;
        }
        String en = EN.get(zh);
        return en == null ? zh : en;
    }

    // ---------------- 需要拼参数的句子 ----------------

    /** 引擎状态：轮到某方出手。side 已经过翻译。 */
    public static String turnOf(String side) {
        return isEn() ? side + " to move" : "轮到" + side + "出手";
    }

    public static String turnIsNow(String side) {
        return isEn() ? "It is " + side + "'s turn" : "现在轮到" + side;
    }

    public static String sideWins(String side) {
        return isEn() ? side + " wins" : side + "获胜";
    }

    /** 计分板上的「还剩几子」。 */
    public static String aliveLeft(int n) {
        return isEn() ? n + " left" : n + " 子";
    }

    public static String scoreLine(int a, int b) {
        return isEn() ? "Score  " + a + " : " + b : "比分  " + a + " : " + b;
    }

    /** 暂停弹窗里的三行统计。 */
    public static String pauseInfo(int score1, int score2, String winCondition, int out) {
        if (isEn()) {
            return "Score  " + score1 + " : " + score2 + "\n"
                    + "Win condition  " + winCondition + "\n"
                    + "Pieces out  " + out;
        }
        return "本局比分  " + score1 + " : " + score2 + "\n"
                + "胜利条件  " + winCondition + "\n"
                + "已出局  " + out + " 子";
    }

    public static String peerGone(String reason) {
        return isEn() ? reason + "\nThis match is over." : reason + "\n这局到此为止。";
    }

    public static String hostFailed(String detail) {
        return isEn() ? "Could not host: " + detail : "开房间失败：" + detail;
    }

    public static String joinFailed(String ip, String detail) {
        return isEn() ? "Cannot reach " + ip + ": " + detail : "连不上 " + ip + "：" + detail;
    }

    public static String nickLabel(int len, int max) {
        return isEn() ? "Your name  " + len + "/" + max : "你的昵称 " + len + "/" + max;
    }

    public static String localIpText(String ip) {
        if (isEn()) {
            return "This device  " + (ip == null ? "no network" : ip);
        }
        return "本机地址  " + (ip == null ? "没连上 Wi-Fi" : ip);
    }

    /** 自动发现到的房间条目：房主名 · 房间号。 */
    public static String roomTitle(String name, String code) {
        return name + " · " + code;
    }

    public static String roomDetail(boolean killKing, String ip) {
        String cond = t(killKing ? "擒王" : "全歼");
        return cond + " · " + ip;
    }

    public static String searchingHint() {
        return isEn() ? "Searching for rooms on your network…" : "正在搜索同一网络里的房间…";
    }

    public static String noRoomHint() {
        return isEn()
                ? "No rooms found. Ask the other side to tap “Create room”, and make sure both devices are on the same network."
                : "没找到房间：让对面点「创建房间」，并确认两台设备在同一个 Wi-Fi。";
    }

    public static String discoveredCount(int n) {
        return isEn() ? n + " room(s) found" : "找到 " + n + " 个房间";
    }

    // ---------------- 词典（由 I18n.kt 的 EN map 生成） ----------------

    private static Map<String, String> buildEn() {
        Map<String, String> m = new LinkedHashMap<>(194);
        m.put("下方", "Bottom");
        m.put("上方", "Top");
        m.put("兵", "Pawn");
        m.put("车", "Rook");
        m.put("马", "Knight");
        m.put("象", "Bishop");
        m.put("后", "Queen");
        m.put("王", "King");
        m.put("擒王", "Kill king");
        m.put("全歼", "Annihilate");
        m.put("人机对战", "vs AI");
        m.put("双人对战", "Two players");
        m.put("局域网对战", "LAN game");
        m.put("轻松", "Easy");
        m.put("标准", "Normal");
        m.put("凶狠", "Fierce");
        m.put("AI 正在瞄准…", "AI is aiming…");
        m.put("对手正在瞄准…", "Opponent is aiming…");
        m.put("平局", "Draw");
        m.put("本局结束", "Game over");
        m.put("房主", "Host");
        m.put("客人", "Guest");
        m.put("你", "You");
        m.put("对手", "Opponent");
        m.put("已断开", "Disconnected");
        m.put("连接已断开", "Connection lost");
        m.put("对手断开了连接", "Opponent disconnected");
        m.put("对手退出了对局", "Opponent left the match");
        m.put("写入失败", "Write failed");
        m.put("读取失败", "Read failed");
        m.put("对手认输了", "Opponent resigned");
        m.put("你认输了", "You resigned");
        m.put("本局已经结束", "This game is over");
        m.put("等棋子停稳再出手", "Wait until the pieces settle");
        m.put("按住自己的棋子拖动", "Drag one of your own pieces");
        m.put("你赢了", "You win");
        m.put("对手获胜", "Opponent wins");
        m.put("同步中…", "Syncing…");
        m.put("等对手出手…", "Waiting for opponent…");
        m.put("轮到你出手", "Your move");
        m.put("暂停", "Paused");
        m.put("认输", "Resign");
        m.put("继续", "Resume");
        m.put("退出对局", "Quit game");
        m.put("对手已离开", "Opponent left");
        m.put("返回菜单", "Back to menu");
        m.put("拖动己方棋子瞄准，松手甩出 · 拖横条可左右挪棋盘", "Drag your piece to aim, release to shoot · drag the bar to pan the board");
        m.put("出手", "Move");
        m.put("已碎", "Out");
        m.put("同归于尽", "Mutual destruction");
        m.put("AI 获胜", "AI wins");
        m.put("下方获胜", "Bottom wins");
        m.put("上方获胜", "Top wins");
        m.put("离开", "left");
        m.put("擒王模式：王被撞出棋盘即落败", "Kill king: shove the enemy king off the board to win");
        m.put("全歼模式：吃光对方所有棋子", "Annihilate: knock every enemy piece out");
        m.put("再来一局", "Play again");
        m.put("弹棋", "Physics Chess");
        m.put("Physics Chess", "Kill the king, keep your own");
        m.put("按住自己的棋子朝目标方向拖，松手把它甩出去：撞开挡路的子，把对方的王挤出棋盘。\n棋子互相碰撞不会碎，整个滑出棋盘才算出局。", "Drag one of your pieces toward the target and let go: knock the blockers away and shove the enemy king off the board.\nPieces never break on impact — only sliding off the board takes one out.");
        m.put("AI 会挑最强的子去撞你的王", "The AI picks its strongest piece and charges your king");
        m.put("同一台手机轮流甩子", "Take turns on one device");
        m.put("同一 Wi-Fi，两台手机各执一方", "Two devices on the same network, one side each");
        m.put("AI 强度", "AI strength");
        m.put("胜利条件", "Win condition");
        m.put("棋子颜色 · 决定先后手", "Piece color · decides who moves first");
        m.put("我方先出", "I move first");
        m.put("执此色", "plays this color");
        m.put("对方先出", "Opponent first");
        m.put("自动开局 · 房主执下方，客人执上方", "Auto start · host is bottom, guest is top");
        m.put("同一台电脑轮流甩子", "Take turns on one device");
        m.put("同一网络，两台设备各执一方", "Two devices on the same network, one side each");
        m.put("配色固定 · 与手机版同一套规则与物理", "Fixed palette · same rules and physics as the phone version");
        m.put("分值", "Score");
        m.put("点「创建房间」后，同一网络里的设备会自动看到它；找不到就展开「以 IP 直连」。", "Tap “Create room”; other devices on this network will see it automatically. If not, open “Connect by IP”.");
        m.put("房主点「创建房间」，对面在下面的列表里点一下就能加入；找不到再展开「以 IP 直连」。", "Tap “Create room” here; the other device just taps your room in the list below. If it is missing, open “Connect by IP”.");
        m.put("开始对局", "Start game");
        m.put("配色随系统壁纸变化 · Material 3 Expressive", "Colors follow your wallpaper · Material 3 Expressive");
        m.put("同一 Wi-Fi 下联机", "LAN game on the same network");
        m.put("房主点「创建房间」并把这串地址念给对面，对面填地址点「加入房间」。", "Tap “Create room” on one device; the other device finds it automatically below.");
        m.put("留空就是「房主 / 客人」", "Leave empty for Host / Guest");
        m.put("等待对手加入…", "Waiting for a player…");
        m.put("创建房间", "Create room");
        m.put("取消等待", "Cancel wait");
        m.put("房主地址，例如 192.168.1.12", "Host address, e.g. 192.168.1.12");
        m.put("正在连接…", "Connecting…");
        m.put("加入房间", "Join");
        m.put("取消连接", "Cancel");
        m.put("自动发现", "Auto-discover");
        m.put("刷新", "Refresh");
        m.put("以 IP 直连", "Connect by IP");
        m.put("隐藏 IP 输入", "Hide IP input");
        m.put("正在搜索…", "Searching…");
        m.put("点一下直接加入", "Tap to join");
        m.put("没有发现在线房间", "No rooms found");
        m.put("两台设备都要在同一个局域网，且允许访问网络。", "Both devices must be on the same network and allowed to use it.");
        m.put("语言", "Language");
        // ---- Java 桌面版新增的界面文案（Android 版没有这些控件） ----
        m.put("浅色", "Light");
        m.put("深色", "Dark");
        m.put("跟随系统", "Follow system");
        m.put("外观", "Appearance");
        m.put("切换外观（跟随系统 / 浅色 / 深色）", "Appearance (follow system / light / dark)");
        m.put("下方先出", "Bottom moves first");
        m.put("上方先出", "Top moves first");
        m.put("请先填房主的 IP 地址", "Enter the host's IP address first");
        m.put("确认两台设备在同一个网络、且房主已开房间", "Make sure both devices are on the same network and the host has created a room");
        m.put("暂停对局", "Pause");
        m.put("同一 Wi-Fi，两台设备各执一方", "Same Wi-Fi, one side each");
        m.put("配色随主题变化 · Material 3 Expressive", "Colors follow the theme · Material 3 Expressive");
        m.put("对方不是弹棋的房主", "That device is not a Physics Chess host");
        return Collections.unmodifiableMap(m);
    }
}
